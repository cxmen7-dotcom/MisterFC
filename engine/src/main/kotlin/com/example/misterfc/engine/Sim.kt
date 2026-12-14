package com.example.misterfc.engine

import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.random.Random

enum class EventType { GOAL, YELLOW, RED, INJURY, SUB, SHOOTOUT }

class MatchEvent(val minute: Int, val type: EventType, val home: Boolean, val text: String)
class GoalRec(val scorerId: Int, val assistId: Int, val home: Boolean)

class MatchResult(
    val homeGoals: Int, val awayGoals: Int,
    val events: List<MatchEvent>, val goals: List<GoalRec>,
    val yellowIds: List<Int>, val redIds: List<Int>,
    val injuries: List<Pair<Int, Int>>,
    val minutes: Map<Int, Int>,
    val homeShots: Int, val awayShots: Int, val homePossession: Int,
    val penHome: Int, val penAway: Int, val extraTime: Boolean
) {
    val homeWon: Boolean get() = homeGoals > awayGoals || (homeGoals == awayGoals && penHome > penAway)
    val awayWon: Boolean get() = awayGoals > homeGoals || (homeGoals == awayGoals && penAway > penHome)
    val isDraw: Boolean get() = !homeWon && !awayWon
}

class TeamSheet(
    val club: Club,
    val xi: MutableList<Player>,
    val slots: MutableList<Pos>,
    val bench: MutableList<Player>,
    val formation: Formation,
    val style: Style,
    val autoSubs: Boolean,
    val injuryFactor: Double,
    val boost: Double = 1.0
)

class TeamRatings(val att: Double, val mid: Double, val def: Double, val gk: Double)

object Sim {
    fun posFactor(p: Pos, slot: Pos): Double = when {
        p == slot -> 1.0
        slot == Pos.GK -> 0.45
        p == Pos.GK -> 0.55
        (p == Pos.DEF && slot == Pos.FWD) || (p == Pos.FWD && slot == Pos.DEF) -> 0.78
        else -> 0.88
    }

    fun fitFactor(fitness: Double): Double = 0.85 + 0.15 * (fitness.coerceIn(0.0, 100.0) / 100.0)

    fun eff(p: Player, slot: Pos, fitness: Double): Double = p.ovr * posFactor(p.pos, slot) * fitFactor(fitness)

    fun rate(s: TeamSheet, minute: Int, missing: Int): TeamRatings {
        var gk = -1.0
        var d = 0.0; var m = 0.0; var f = 0.0
        var nd = 0; var nm = 0; var nf = 0
        for (i in s.xi.indices) {
            val slot = s.slots[i]
            val p = s.xi[i]
            val e = eff(p, slot, p.fitness - 0.22 * minute)
            when (slot) {
                Pos.GK -> gk = e
                Pos.DEF -> { d += e; nd++ }
                Pos.MID -> { m += e; nm++ }
                Pos.FWD -> { f += e; nf++ }
            }
        }
        val avgD = if (nd > 0) d / nd else 40.0
        val avgM = if (nm > 0) m / nm else 40.0
        val avgF = if (nf > 0) f / nf else 40.0
        if (gk < 0) gk = 30.0
        val pen = 1.0 - 0.06 * missing
        val b = s.boost
        val att = (0.6 * avgF + 0.4 * avgM) * s.formation.attBonus * s.style.att * pen * b
        val mid = avgM * s.formation.midBonus * pen * b
        val def = (0.75 * avgD + 0.25 * avgM) * s.formation.defBonus * s.style.def * pen * b
        return TeamRatings(att, mid, def, gk * b)
    }

    private class Side(val sheet: TeamSheet, val home: Boolean) {
        var missing = 0
        var subs = 0
        var ratings: TeamRatings? = null
        val yellowed = HashSet<Int>()
    }

    private fun weighted(weights: DoubleArray, rng: Random): Int {
        val total = weights.sum()
        if (total <= 0.0) return rng.nextInt(weights.size)
        var x = rng.nextDouble() * total
        for (i in weights.indices) {
            x -= weights[i]
            if (x <= 0) return i
        }
        return weights.size - 1
    }

    fun play(h: TeamSheet, a: TeamSheet, rng: Random, needWinner: Boolean): MatchResult {
        val sides = arrayOf(Side(h, true), Side(a, false))
        val ev = ArrayList<MatchEvent>()
        val goals = ArrayList<GoalRec>()
        val yellowIds = ArrayList<Int>()
        val redIds = ArrayList<Int>()
        val injuries = ArrayList<Pair<Int, Int>>()
        val enter = HashMap<Int, Int>()
        val exit = HashMap<Int, Int>()
        for (s in sides) for (p in s.sheet.xi) enter[p.id] = 0
        val score = intArrayOf(0, 0)
        val shots = intArrayOf(0, 0)
        val ctl = intArrayOf(0, 0)

        fun substitute(side: Side, idx: Int, minute: Int, reason: String): Boolean {
            val s = side.sheet
            val out = s.xi[idx]
            val slot = s.slots[idx]
            val cand = s.bench
                .filter { it.available && it.fitness > 40 && (slot == Pos.GK) == (it.pos == Pos.GK) }
                .maxByOrNull { eff(it, slot, it.fitness.toDouble()) } ?: return false
            s.bench.remove(cand)
            s.xi[idx] = cand
            exit[out.id] = minute
            enter[cand.id] = minute
            side.subs++
            side.ratings = null
            ev.add(MatchEvent(minute, EventType.SUB, side.home,
                "Cambio en ${s.club.name}: entra ${cand.name} por ${out.name}$reason"))
            return true
        }

        fun removePlayer(side: Side, idx: Int, minute: Int) {
            val p = side.sheet.xi[idx]
            exit[p.id] = minute
            side.sheet.xi.removeAt(idx)
            side.sheet.slots.removeAt(idx)
            side.missing++
            side.ratings = null
        }

        var end = 90
        var m = 1
        while (m <= end) {
            if (m == 1 || m == 46 || m == 61 || m == 76 || m == 91) {
                if (m == 61 || m == 76) {
                    for (side in sides) {
                        if (!side.sheet.autoSubs) continue
                        var tries = 0
                        while (side.subs < 3 && tries < 2) {
                            tries++
                            var worst = -1
                            var wf = 58.0
                            for (i in side.sheet.xi.indices) {
                                if (side.sheet.slots[i] == Pos.GK) continue
                                val f = side.sheet.xi[i].fitness - 0.22 * m
                                if (f < wf) { wf = f; worst = i }
                            }
                            if (worst < 0 || !substitute(side, worst, m, " (cansancio)")) break
                        }
                    }
                }
                for (s in sides) s.ratings = null
            }
            for (s in sides) if (s.ratings == null) s.ratings = rate(s.sheet, m, s.missing)
            val rh = sides[0].ratings!!
            val ra = sides[1].ratings!!

            val mh = rh.mid * 1.045
            val pH = mh.pow(1.5) / (mh.pow(1.5) + ra.mid.pow(1.5))
            val ai = if (rng.nextDouble() < pH) 0 else 1
            ctl[ai]++
            val att = if (ai == 0) rh else ra
            val dfn = if (ai == 0) ra else rh
            val mul = if (ai == 0) 1.06 else 1.0
            val pChance = (0.105 * (att.att * mul / dfn.def).pow(1.4)).coerceIn(0.02, 0.40)
            if (rng.nextDouble() < pChance) {
                shots[ai]++
                val pGoal = (0.26 * (att.att * mul / dfn.gk).pow(0.9)).coerceIn(0.05, 0.60)
                if (rng.nextDouble() < pGoal) {
                    val s = sides[ai].sheet
                    val w = DoubleArray(s.xi.size) { i ->
                        val base = when (s.slots[i]) { Pos.FWD -> 5.0; Pos.MID -> 2.2; Pos.DEF -> 0.7; Pos.GK -> 0.0 }
                        base * (s.xi[i].ovr / 60.0).pow(2)
                    }
                    val si = weighted(w, rng)
                    val scorer = s.xi[si]
                    var assist: Player? = null
                    if (rng.nextDouble() < 0.75 && s.xi.size > 1) {
                        val aw = DoubleArray(s.xi.size) { i ->
                            if (i == si) 0.0 else when (s.slots[i]) {
                                Pos.MID -> 3.0; Pos.FWD -> 2.2; Pos.DEF -> 1.0; Pos.GK -> 0.1
                            }
                        }
                        assist = s.xi[weighted(aw, rng)]
                    }
                    score[ai]++
                    goals.add(GoalRec(scorer.id, assist?.id ?: -1, ai == 0))
                    ev.add(MatchEvent(m, EventType.GOAL, ai == 0,
                        "¡GOL de ${s.club.name}! ${scorer.name}" +
                            (if (assist != null) " (asistencia de ${assist.name})" else "") +
                            " — ${score[0]}-${score[1]}"))
                }
            }

            for (si in 0..1) {
                val side = sides[si]
                val s = side.sheet
                if (s.xi.size < 8) continue
                if (rng.nextDouble() < 0.011) {
                    val w = DoubleArray(s.xi.size) { i ->
                        val b = when (s.slots[i]) { Pos.DEF -> 1.3; Pos.MID -> 1.2; Pos.FWD -> 0.8; Pos.GK -> 0.1 }
                        if (side.yellowed.contains(s.xi[i].id)) b * 0.35 else b
                    }
                    val i = weighted(w, rng)
                    val p = s.xi[i]
                    if (!side.yellowed.add(p.id)) {
                        yellowIds.add(p.id)
                        redIds.add(p.id)
                        ev.add(MatchEvent(m, EventType.RED, side.home, "Segunda amarilla y expulsión de ${p.name} (${s.club.name})"))
                        removePlayer(side, i, m)
                    } else {
                        yellowIds.add(p.id)
                        ev.add(MatchEvent(m, EventType.YELLOW, side.home, "Tarjeta amarilla para ${p.name} (${s.club.name})"))
                    }
                } else if (rng.nextDouble() < 0.00025) {
                    val i = rng.nextInt(s.xi.size)
                    val p = s.xi[i]
                    redIds.add(p.id)
                    ev.add(MatchEvent(m, EventType.RED, side.home, "Tarjeta roja directa para ${p.name} (${s.club.name})"))
                    removePlayer(side, i, m)
                }
                if (s.xi.size >= 8 && rng.nextDouble() < 0.0009 * s.injuryFactor) {
                    val i = rng.nextInt(s.xi.size)
                    val p = s.xi[i]
                    val x = rng.nextDouble()
                    val weeks = if (x < 0.55) rng.nextInt(1, 3) else if (x < 0.85) rng.nextInt(3, 6) else rng.nextInt(6, 11)
                    injuries.add(Pair(p.id, weeks))
                    ev.add(MatchEvent(m, EventType.INJURY, side.home, "Lesión de ${p.name} (${s.club.name}), baja ~$weeks sem."))
                    if (side.subs >= 5 || !substitute(side, i, m, " (lesión)")) removePlayer(side, i, m)
                }
            }

            if (m == 90 && needWinner && score[0] == score[1] && end == 90) end = 120
            m++
        }

        var penH = -1
        var penA = -1
        if (needWinner && score[0] == score[1]) {
            var ph = 0
            var pa = 0
            repeat(5) {
                if (rng.nextDouble() < 0.75) ph++
                if (rng.nextDouble() < 0.75) pa++
            }
            var guard = 0
            while (ph == pa && guard < 30) {
                if (rng.nextDouble() < 0.75) ph++
                if (rng.nextDouble() < 0.75) pa++
                guard++
            }
            if (ph == pa) ph++
            penH = ph; penA = pa
            ev.add(MatchEvent(end, EventType.SHOOTOUT, ph > pa, "Tanda de penales: $ph-$pa"))
        }

        val minutes = HashMap<Int, Int>()
        for ((pid, e) in enter) minutes[pid] = max(0, (exit[pid] ?: end) - e)
        for (s in sides) for (p in s.sheet.xi) if (!minutes.containsKey(p.id)) minutes[p.id] = 0
        val tc = ctl[0] + ctl[1]
        val poss = if (tc == 0) 50 else (100.0 * ctl[0] / tc).roundToInt()
        return MatchResult(
            score[0], score[1], ev, goals, yellowIds, redIds, injuries, minutes,
            shots[0], shots[1], poss, penH, penA, end > 90
        )
    }
}
