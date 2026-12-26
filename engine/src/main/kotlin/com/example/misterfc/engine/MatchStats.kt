package com.example.misterfc.engine

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Estadísticas derivadas de un partido ya jugado (siempre iguales para el mismo resultado). */
object MatchStats {
    class Extra(
        val onTargetH: Int, val onTargetA: Int,
        val cornersH: Int, val cornersA: Int,
        val foulsH: Int, val foulsA: Int
    )

    private fun seed(r: MatchResult): Long =
        ((r.homeGoals * 31L + r.awayGoals) * 131L + r.homeShots) * 977L + r.awayShots * 13L + r.homePossession

    fun extra(r: MatchResult): Extra {
        val rnd = java.util.Random(seed(r))
        fun onT(shots: Int, goals: Int) = max(goals, min(shots, (shots * (0.34 + rnd.nextDouble() * 0.14)).roundToInt()))
        fun corners(shots: Int, poss: Int) = max(0, (shots * 0.45 + poss / 25.0 + rnd.nextGaussian() * 1.2).roundToInt())
        fun fouls(poss: Int) = max(3, (11.0 + (50 - poss) / 8.0 + rnd.nextGaussian() * 2.5).roundToInt())
        return Extra(
            onT(r.homeShots, r.homeGoals), onT(r.awayShots, r.awayGoals),
            corners(r.homeShots, r.homePossession), corners(r.awayShots, 100 - r.homePossession),
            fouls(r.homePossession), fouls(100 - r.homePossession)
        )
    }

    class Rated(val player: Player, val rating: Double, val minutes: Int, val goals: Int, val assists: Int, val yellow: Boolean, val red: Boolean)

    /** Notas (3,5–10) de los jugadores de un equipo que jugaron. */
    fun ratings(r: MatchResult, home: Boolean, players: List<Player>): List<Rated> {
        val conceded = if (home) r.awayGoals else r.homeGoals
        val won = if (home) r.homeWon else r.awayWon
        val lost = if (home) r.awayWon else r.homeWon
        val out = ArrayList<Rated>()
        for (p in players) {
            val min = r.minutes[p.id] ?: 0
            if (min <= 0) continue
            val g = r.goals.count { it.scorerId == p.id && it.home == home }
            val a = r.goals.count { it.assistId == p.id && it.home == home }
            val y = p.id in r.yellowIds; val red = p.id in r.redIds
            val noise = java.util.Random(seed(r) + p.id * 7L).nextGaussian() * 0.3
            var s = 6.0 + g * 1.0 + a * 0.6 + (if (won) 0.4 else if (lost) -0.3 else 0.0) + noise
            if (p.pos == Pos.GK || p.pos == Pos.DEF) s += if (conceded == 0) 0.6 else -0.25 * min(conceded, 4)
            if (p.pos == Pos.MID && conceded == 0) s += 0.2
            if (y) s -= 0.2
            if (red) s -= 1.5
            val w = (min / 60.0).coerceAtMost(1.0)
            s = 6.0 + (s - 6.0) * (0.5 + 0.5 * w)
            out.add(Rated(p, s.coerceIn(3.5, 10.0), min, g, a, y, red))
        }
        return out.sortedByDescending { it.rating }
    }
}
