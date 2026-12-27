package com.example.misterfc.engine

import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.random.Random

enum class EventType { GOAL, YELLOW, RED, INJURY, SUB, SHOOTOUT, PENALTY }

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
    var formation: Formation,
    var style: Style,
    val autoSubs: Boolean,
    val injuryFactor: Double,
    val boost: Double = 1.0,
    /** Puesto concreto de cada hueco (paralelo a `slots`). */
    val spots: MutableList<Spot> = ArrayList(),
    /** Tiradores [penal, tiro libre, córner]; -1 = el mejor del once. */
    val setPieces: IntArray = intArrayOf(-1, -1, -1),
    /** Instrucciones individuales: id → 1 ofensivo / 2 defensivo. */
    val instr: Map<Int, Int> = emptyMap()
) {
    /** Clima y árbitro (solo se rellena en partidos de liga y copa del país). */
    var env: MatchEnv? = null
}

/** Condiciones del partido: clima, árbitro y ánimo de la afición local. */
class MatchEnv(val weather: Int, val wmod: Double, val refName: String, val strict: Double, val bias: Double, val homeMul: Double) {
    val weatherName: String get() = listOf("Despejado", "Nublado", "Lluvia", "Calor", "Viento")[weather.coerceIn(0, 4)]
    val weatherIcon: String get() = listOf("☀", "☁", "🌧", "🥵", "💨")[weather.coerceIn(0, 4)]
    val text: String get() = "$weatherIcon $weatherName · 👨‍⚖️ ${refName} (${if (strict >= 1.15) "estricto" else if (strict <= 0.85) "permisivo" else "normal"}${if (bias >= 0.5) ", favorece al local" else if (bias <= -0.5) ", favorece al visitante" else ""})"
}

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

    fun eff(p: Player, slot: Pos, fitness: Double, spot: Spot? = null): Double =
        p.ovr * (if (spot != null && spot.line == slot) Spots.fit(p, spot) else posFactor(p.pos, slot)) * fitFactor(fitness)

    fun rate(s: TeamSheet, minute: Int, missing: Int): TeamRatings {
        var gk = -1.0
        var d = 0.0; var m = 0.0; var f = 0.0
        var nd = 0; var nm = 0; var nf = 0
        for (i in s.xi.indices) {
            val slot = s.slots[i]
            val p = s.xi[i]
            val e = eff(p, slot, p.fitness - 0.22 * minute, s.spots.getOrNull(i))
            when (slot) {
                Pos.GK -> gk = e
                Pos.DEF -> { d += e; nd++ }
                Pos.MID -> { m += e; nm++ }
                Pos.FWD -> { f += e; nf++ }
            }
        }
        var net = 0.0
        if (s.instr.isNotEmpty()) for (i in s.xi.indices) {
            val v = s.instr[s.xi[i].id] ?: 0
            if (v == 0 || s.slots[i] == Pos.GK) continue
            net += (if (v == 1) 1.0 else -1.0) * when (s.slots[i]) { Pos.FWD -> 1.0; Pos.MID -> 0.8; else -> 0.6 }
        }
        net = net.coerceIn(-8.0, 8.0)
        val avgD = if (nd > 0) d / nd else 40.0
        val avgM = if (nm > 0) m / nm else 40.0
        val avgF = if (nf > 0) f / nf else 40.0
        if (gk < 0) gk = 30.0
        val pen = 1.0 - 0.06 * missing
        val b = s.boost
        val att = (0.6 * avgF + 0.4 * avgM) * s.formation.attBonus * s.style.att * pen * b * (1.0 + 0.006 * net)
        val mid = avgM * s.formation.midBonus * pen * b
        val def = (0.75 * avgD + 0.25 * avgM) * s.formation.defBonus * s.style.def * pen * b * (1.0 - 0.006 * net)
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

    fun play(h: TeamSheet, a: TeamSheet, rng: Random, needWinner: Boolean): MatchResult =
        LiveMatch(h, a, rng, needWinner).finish()

    /**
     * Momento clave que espera una decisión del usuario.
     * kind 1 = penal (takers/pct = pateadores y su probabilidad de gol), kind 2 = decisión táctica (options/styles).
     */
    class Moment(
        val kind: Int, val minute: Int, val text: String, val side: Int,
        val takers: List<Player> = emptyList(), val pct: List<Int> = emptyList(),
        val options: List<String> = emptyList(), val styles: List<Style?> = emptyList()
    )

    /** Partido por tramos: permite parar (p. ej. en el descanso), cambiar jugadores/táctica y seguir. */
    class LiveMatch(val h: TeamSheet, val a: TeamSheet, private val rng: Random, private val needWinner: Boolean) {
        private val sides = arrayOf(Side(h, true), Side(a, false))
        private val ev = ArrayList<MatchEvent>()
        private val goals = ArrayList<GoalRec>()
        private val yellowIds = ArrayList<Int>()
        private val redIds = ArrayList<Int>()
        private val injuries = ArrayList<Pair<Int, Int>>()
        private val enter = HashMap<Int, Int>()
        private val exit = HashMap<Int, Int>()
        private val score = intArrayOf(0, 0)
        private val shots = intArrayOf(0, 0)
        private val ctl = intArrayOf(0, 0)
        private var end = 90
        var minute = 1
            private set
        private var finished = false
        private var result: MatchResult? = null

        /** 0 = el usuario es local, 1 = visitante, -1 = nadie decide (partido automático). */
        var interactiveSide = -1
        var pending: Moment? = null
            private set
        private var tacticDone = false

        init { for (s in sides) for (p in s.sheet.xi) enter[p.id] = 0 }

        val homeGoals: Int get() = score[0]
        val awayGoals: Int get() = score[1]
        val events: List<MatchEvent> get() = ev
        fun subsUsed(home: Boolean) = sides[if (home) 0 else 1].subs
        fun sheetOf(home: Boolean) = if (home) h else a

        private fun substitute(side: Side, idx: Int, minute: Int, reason: String): Boolean {
            val s = side.sheet
            val slot = s.slots[idx]
            val cand = s.bench
                .filter { it.available && it.fitness > 40 && (slot == Pos.GK) == (it.pos == Pos.GK) }
                .maxByOrNull { eff(it, slot, it.fitness.toDouble(), s.spots.getOrNull(idx)) } ?: return false
            return swap(side, idx, cand, minute, reason)
        }

        private fun swap(side: Side, idx: Int, cand: Player, minute: Int, reason: String): Boolean {
            val s = side.sheet
            val out = s.xi[idx]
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

        /** Cambio manual (el técnico). Máximo 5 en total. Devuelve un mensaje de error o null si salió bien. */
        fun manualSub(home: Boolean, xiIndex: Int, inPlayer: Player): String? {
            val side = sides[if (home) 0 else 1]
            val s = side.sheet
            if (finished) return "El partido ya terminó."
            if (side.subs >= 5) return "Ya hiciste los 5 cambios."
            if (xiIndex !in s.xi.indices) return "Jugador no válido."
            if (!s.bench.contains(inPlayer)) return "Ese jugador no está en el banquillo."
            val slot = s.slots[xiIndex]
            if ((slot == Pos.GK) != (inPlayer.pos == Pos.GK) && s.xi[xiIndex].pos == Pos.GK) return "El portero solo se cambia por otro portero."
            swap(side, xiIndex, inPlayer, maxOf(minute - 1, 1), " (decisión del técnico)")
            return null
        }

        /** Cambia el esquema: los jugadores que siguen en el campo se recolocan por línea. */
        fun changeFormation(home: Boolean, f: Formation) {
            val side = sides[if (home) 0 else 1]
            val s = side.sheet
            if (s.formation == f) return
            val order = listOf(Pos.GK, Pos.DEF, Pos.MID, Pos.FWD)
            val players = s.xi.withIndex().sortedWith(compareBy({ order.indexOf(s.slots[it.index]) }, { it.index })).map { it.value }
            val newSlots = f.slots()
            val newSpots = f.spots().toMutableList()
            while (newSlots.size > players.size) { newSlots.removeAt(newSlots.size - 1); newSpots.removeAt(newSpots.size - 1) }
            // dentro de cada línea, cada jugador al puesto que mejor le encaja
            val placed = ArrayList<Player>()
            var a = 0
            while (a < newSlots.size) {
                var b = a; while (b < newSlots.size && newSlots[b] == newSlots[a]) b++
                placed.addAll(Spots.assign(players.subList(a, b), newSpots.subList(a, b)))
                a = b
            }
            s.xi.clear(); s.xi.addAll(placed)
            s.slots.clear(); s.slots.addAll(newSlots)
            s.spots.clear(); s.spots.addAll(newSpots)
            s.formation = f
            side.ratings = null
        }

        fun changeStyle(home: Boolean, st: Style) {
            val side = sides[if (home) 0 else 1]
            side.sheet.style = st
            side.ratings = null
        }

        /** Juega hasta el minuto indicado (inclusive). */
        fun runTo(until: Int) {
            while (minute <= end && minute <= until && pending == null) { step(minute); minute++ }
        }

        private fun takerOf(s: TeamSheet, kind: Int): Player? {
            val id = s.setPieces.getOrElse(kind) { -1 }
            s.xi.indices.firstOrNull { s.xi[it].id == id && s.slots[it] != Pos.GK }?.let { return s.xi[it] }
            return SetPieces.best(s.xi, kind)
        }

        private fun penaltyPct(taker: Player, ai: Int): Int {
            val gk = sides[1 - ai].ratings?.gk ?: 60.0
            return (100 * (0.74 + (SetPieces.skill(taker, SetPieces.PEN) - 65) * 0.004 - (gk - 65) * 0.002).coerceIn(0.55, 0.92)).roundToInt()
        }

        private fun awardPenalty(ai: Int, m: Int) {
            val s = sides[ai].sheet
            val takers = s.xi.indices.filter { s.slots[it] != Pos.GK }.map { s.xi[it] }
                .sortedByDescending { SetPieces.skill(it, SetPieces.PEN) + (if (it.id == s.setPieces[SetPieces.PEN]) 100 else 0) }.take(5)
            if (takers.isEmpty()) return
            if (ai == interactiveSide && pending == null) {
                pending = Moment(1, m, "¡PENAL a favor de ${s.club.name}! ¿Quién lo patea?", ai, takers, takers.map { penaltyPct(it, ai) })
            } else penaltyOutcome(ai, m, takers[0])
        }

        private fun penaltyOutcome(ai: Int, m: Int, taker: Player) {
            val s = sides[ai].sheet
            val pr = penaltyPct(taker, ai) / 100.0
            if (rng.nextDouble() < pr) {
                score[ai]++
                goals.add(GoalRec(taker.id, -1, ai == 0))
                ev.add(MatchEvent(m, EventType.GOAL, ai == 0, "¡GOL de penal de ${s.club.name}! ${taker.name} — ${score[0]}-${score[1]}"))
            } else {
                ev.add(MatchEvent(m, EventType.PENALTY, ai == 0, "Penal fallado por ${taker.name} (${s.club.name})"))
            }
        }

        /** Resuelve el momento clave pendiente con la opción elegida (0 = la primera / seguir igual). */
        fun decide(choice: Int) {
            val mo = pending ?: return
            pending = null
            when (mo.kind) {
                1 -> penaltyOutcome(mo.side, mo.minute, mo.takers.getOrElse(choice) { mo.takers[0] })
                2 -> mo.styles.getOrNull(choice)?.let { changeStyle(mo.side == 0, it) }
            }
        }

        private fun step(m: Int) {
            if (m == 75 && interactiveSide >= 0 && !tacticDone && pending == null && end == 90) {
                tacticDone = true
                val us = interactiveSide
                val diff = score[us] - score[1 - us]
                val opts = ArrayList<String>(); val sts = ArrayList<Style?>()
                opts.add("Seguir igual"); sts.add(null)
                val txt: String
                if (diff < 0) { txt = "Minuto 75: vais perdiendo ${score[0]}-${score[1]}. ¿Qué haces?"; opts.add("Todo al ataque"); sts.add(Style.ATTACKING) }
                else if (diff == 0) { txt = "Minuto 75: el partido sigue ${score[0]}-${score[1]}. ¿Qué haces?"; opts.add("Buscar el gol"); sts.add(Style.ATTACKING); opts.add("Cerrar el empate"); sts.add(Style.DEFENSIVE) }
                else { txt = "Minuto 75: vais ganando ${score[0]}-${score[1]}. ¿Qué haces?"; opts.add("Cerrar el partido"); sts.add(Style.DEFENSIVE) }
                pending = Moment(2, m, txt.replace("vais", "vas"), us, options = opts, styles = sts)
            }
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

            val env = h.env
            val mh = rh.mid * 1.045 * (env?.homeMul ?: 1.0)
            val pH = mh.pow(2.0) / (mh.pow(2.0) + ra.mid.pow(2.0))
            val ai = if (rng.nextDouble() < pH) 0 else 1
            ctl[ai]++
            val att = if (ai == 0) rh else ra
            val dfn = if (ai == 0) ra else rh
            val mul = if (ai == 0) 1.06 else 1.0
            val pChance = (0.105 * (att.att * mul / dfn.def).pow(2.0) * (env?.wmod ?: 1.0)).coerceIn(0.02, 0.40)
            if (rng.nextDouble() < pChance) {
                shots[ai]++
                val penP = 0.03 * (1.0 + 0.35 * (env?.bias ?: 0.0) * (if (ai == 0) 1.0 else -1.0))
                if (rng.nextDouble() < penP && sides[ai].sheet.xi.size >= 8) awardPenalty(ai, m) else {
                val pGoal = (0.245 / 0.955 * (att.att * mul / dfn.gk).pow(1.1)).coerceIn(0.05, 0.60)
                if (rng.nextDouble() < pGoal) {
                  if (rng.nextDouble() < 0.045) {
                    val vs = sides[ai].sheet
                    val who = vs.xi.filter { x -> x.pos != Pos.GK }.randomOrNull(rng)
                    ev.add(MatchEvent(m, EventType.SUB, ai == 0, "📺 VAR: gol anulado a ${vs.club.name}${who?.let { " (${it.name})" } ?: ""} por fuera de juego"))
                  } else {
                    val s = sides[ai].sheet
                    val w = DoubleArray(s.xi.size) { i ->
                        val base = when (s.slots[i]) { Pos.FWD -> 5.0; Pos.MID -> 2.2; Pos.DEF -> 0.7; Pos.GK -> 0.0 }
                        val ins = when (s.instr[s.xi[i].id] ?: 0) { 1 -> 1.3; 2 -> 0.7; else -> 1.0 }
                        base * (s.xi[i].ovr / 60.0).pow(2) * ins
                    }
                    val si = weighted(w, rng)
                    var scorer = s.xi[si]
                    var assist: Player? = null
                    if (rng.nextDouble() < 0.75 && s.xi.size > 1) {
                        val aw = DoubleArray(s.xi.size) { i ->
                            if (i == si) 0.0 else when (s.slots[i]) {
                                Pos.MID -> 3.0; Pos.FWD -> 2.2; Pos.DEF -> 1.0; Pos.GK -> 0.1
                            }
                        }
                        assist = s.xi[weighted(aw, rng)]
                    }
                    // balón parado: parte de los goles sale de tiro libre o de córner y se atribuye a los tiradores elegidos
                    var how = ""
                    val sp = rng.nextDouble()
                    if (sp < 0.07) {
                        val fk = takerOf(s, SetPieces.FK)
                        if (fk != null) { scorer = fk; assist = null; how = " de tiro libre" }
                    } else if (sp < 0.17) {
                        val ck = takerOf(s, SetPieces.CORNER)
                        if (ck != null) {
                            val aw2 = DoubleArray(s.xi.size) { i ->
                                val q = s.xi[i]
                                if (q.id == ck.id) 0.0 else when (s.slots[i]) { Pos.DEF -> 2.0; Pos.FWD -> 2.0; Pos.MID -> 0.8; Pos.GK -> 0.0 } * (q.ovr / 60.0).pow(2)
                            }
                            scorer = s.xi[weighted(aw2, rng)]; assist = ck; how = " de córner"
                        }
                    }
                    score[ai]++
                    goals.add(GoalRec(scorer.id, assist?.id ?: -1, ai == 0))
                    ev.add(MatchEvent(m, EventType.GOAL, ai == 0,
                        "¡GOL${how} de ${s.club.name}! ${scorer.name}" +
                            (if (assist != null) " (asistencia de ${assist.name})" else "") +
                            " — ${score[0]}-${score[1]}"))
                  }
                }
                }
            }

            for (si in 0..1) {
                val side = sides[si]
                val s = side.sheet
                if (s.xi.size < 8) continue
                if (rng.nextDouble() < 0.011 * (env?.strict ?: 1.0)) {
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
        }

        private fun removePlayer(side: Side, idx: Int, minute: Int) {
            val p = side.sheet.xi[idx]
            exit[p.id] = minute
            side.sheet.xi.removeAt(idx)
            side.sheet.slots.removeAt(idx)
            if (idx < side.sheet.spots.size) side.sheet.spots.removeAt(idx)
            side.missing++
            side.ratings = null
        }

        fun finish(): MatchResult {
            result?.let { return it }
            while (true) {
                runTo(Int.MAX_VALUE)
                val mo = pending ?: break
                if (mo.kind == 1) decide(0) else pending = null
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
            finished = true
            val r = MatchResult(
                score[0], score[1], ev, goals, yellowIds, redIds, injuries, minutes,
                shots[0], shots[1], poss, penH, penA, end > 90
            )
            result = r
            return r
        }
    }
}
