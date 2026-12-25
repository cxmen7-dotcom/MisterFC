package com.example.misterfc.engine

/** Posición concreta sobre el campo. `line` es la línea (POR/DEF/MED/DEL) que usa el simulador. */
enum class Spot(val label: String, val full: String, val line: Pos) {
    POR("POR", "Portero", Pos.GK),
    LTI("LTI", "Lateral izquierdo", Pos.DEF),
    DFC("DFC", "Defensa central", Pos.DEF),
    LTD("LTD", "Lateral derecho", Pos.DEF),
    MCD("MCD", "Mediocentro defensivo", Pos.MID),
    MI("MI", "Mediocentro izquierdo", Pos.MID),
    MC("MC", "Mediocentro", Pos.MID),
    MD("MD", "Mediocentro derecho", Pos.MID),
    MCO("MCO", "Mediocentro ofensivo", Pos.MID),
    EI("EI", "Extremo izquierdo", Pos.FWD),
    ED("ED", "Extremo derecho", Pos.FWD),
    DC("DC", "Delantero centro", Pos.FWD);
}

/** Los 11 puestos de cada esquema, en el mismo orden que Formation.slots(): POR, DEF.., MED.., DEL.. */
fun Formation.spots(): List<Spot> = when (this) {
    Formation.F442 -> listOf(Spot.POR, Spot.LTI, Spot.DFC, Spot.DFC, Spot.LTD, Spot.MI, Spot.MC, Spot.MC, Spot.MD, Spot.DC, Spot.DC)
    Formation.F433 -> listOf(Spot.POR, Spot.LTI, Spot.DFC, Spot.DFC, Spot.LTD, Spot.MC, Spot.MCD, Spot.MC, Spot.EI, Spot.DC, Spot.ED)
    Formation.F352 -> listOf(Spot.POR, Spot.DFC, Spot.DFC, Spot.DFC, Spot.MI, Spot.MC, Spot.MCD, Spot.MC, Spot.MD, Spot.DC, Spot.DC)
    Formation.F532 -> listOf(Spot.POR, Spot.LTI, Spot.DFC, Spot.DFC, Spot.DFC, Spot.LTD, Spot.MC, Spot.MCD, Spot.MC, Spot.DC, Spot.DC)
    Formation.F451 -> listOf(Spot.POR, Spot.LTI, Spot.DFC, Spot.DFC, Spot.LTD, Spot.MI, Spot.MC, Spot.MCD, Spot.MC, Spot.MD, Spot.DC)
    Formation.F4231 -> listOf(Spot.POR, Spot.LTI, Spot.DFC, Spot.DFC, Spot.LTD, Spot.MCD, Spot.MCD, Spot.MI, Spot.MCO, Spot.MD, Spot.DC)
    Formation.F343 -> listOf(Spot.POR, Spot.DFC, Spot.DFC, Spot.DFC, Spot.MI, Spot.MC, Spot.MC, Spot.MD, Spot.EI, Spot.DC, Spot.ED)
    Formation.F541 -> listOf(Spot.POR, Spot.LTI, Spot.DFC, Spot.DFC, Spot.DFC, Spot.LTD, Spot.MI, Spot.MC, Spot.MC, Spot.MD, Spot.DC)
    Formation.F4141 -> listOf(Spot.POR, Spot.LTI, Spot.DFC, Spot.DFC, Spot.LTD, Spot.MCD, Spot.MI, Spot.MC, Spot.MC, Spot.MD, Spot.DC)
    Formation.F3412 -> listOf(Spot.POR, Spot.DFC, Spot.DFC, Spot.DFC, Spot.MI, Spot.MC, Spot.MC, Spot.MD, Spot.MCO, Spot.DC, Spot.DC)
    Formation.F4222 -> listOf(Spot.POR, Spot.LTI, Spot.DFC, Spot.DFC, Spot.LTD, Spot.MCD, Spot.MCD, Spot.MCO, Spot.MCO, Spot.DC, Spot.DC)
    Formation.F4321 -> listOf(Spot.POR, Spot.LTI, Spot.DFC, Spot.DFC, Spot.LTD, Spot.MC, Spot.MCD, Spot.MC, Spot.MCO, Spot.MCO, Spot.DC)
    Formation.F3421 -> listOf(Spot.POR, Spot.DFC, Spot.DFC, Spot.DFC, Spot.MI, Spot.MC, Spot.MC, Spot.MD, Spot.MCO, Spot.MCO, Spot.DC)
}

/**
 * Posición principal y posiciones secundarias de cada jugador. No se guardan: salen siempre del mismo
 * cálculo a partir de su id, así que funcionan igual en partidas viejas y nuevas.
 */
object Spots {
    private val related = mapOf(
        Spot.LTI to listOf(Spot.LTD, Spot.DFC, Spot.MI, Spot.EI, Spot.MCD),
        Spot.LTD to listOf(Spot.LTI, Spot.DFC, Spot.MD, Spot.ED, Spot.MCD),
        Spot.DFC to listOf(Spot.MCD, Spot.LTI, Spot.LTD, Spot.MC, Spot.MI),
        Spot.MCD to listOf(Spot.DFC, Spot.MC, Spot.MI, Spot.MD, Spot.MCO),
        Spot.MC to listOf(Spot.MCD, Spot.MCO, Spot.MI, Spot.MD, Spot.DFC),
        Spot.MCO to listOf(Spot.MC, Spot.DC, Spot.EI, Spot.ED, Spot.MI),
        Spot.MI to listOf(Spot.EI, Spot.MC, Spot.LTI, Spot.MCO, Spot.MD),
        Spot.MD to listOf(Spot.ED, Spot.MC, Spot.LTD, Spot.MCO, Spot.MI),
        Spot.EI to listOf(Spot.MI, Spot.ED, Spot.DC, Spot.MCO, Spot.LTI),
        Spot.ED to listOf(Spot.MD, Spot.EI, Spot.DC, Spot.MCO, Spot.LTD),
        Spot.DC to listOf(Spot.MCO, Spot.EI, Spot.ED, Spot.MC, Spot.MI)
    )

    private fun compute(p: Player): Int {
        val r = java.util.Random(p.id * 7919L + 13L)
        val pref = if (p.spotPref > 0) Spot.values().getOrNull(p.spotPref - 1) else null
        val prim: Spot = if (pref != null && pref.line == p.pos) pref else when (p.pos) {
            Pos.GK -> Spot.POR
            Pos.DEF -> pickW(r, listOf(Spot.LTI, Spot.DFC, Spot.LTD), doubleArrayOf(22.0, 52.0, 26.0))
            Pos.MID -> pickW(r, listOf(Spot.MCD, Spot.MC, Spot.MCO, Spot.MI, Spot.MD), doubleArrayOf(22.0, 28.0, 18.0, 16.0, 16.0))
            Pos.FWD -> pickW(r, listOf(Spot.DC, Spot.EI, Spot.ED), doubleArrayOf(45.0, 27.0, 28.0))
        }
        var mask = 0
        if (prim != Spot.POR) {
            val n = 1 + pickW(r, listOf(0, 1, 2, 3, 4), doubleArrayOf(34.0, 30.0, 20.0, 10.0, 6.0))
            val cands = ArrayList(related[prim] ?: emptyList())
            val w = doubleArrayOf(5.0, 4.0, 3.0, 2.0, 2.0)
            repeat(minOf(n, cands.size)) {
                val ws = DoubleArray(cands.size) { w[it.coerceAtMost(w.size - 1)] }
                val s = pickW(r, cands.toList(), ws)
                mask = mask or (1 shl s.ordinal); cands.remove(s)
            }
        }
        if (prim != Spot.POR) mask = mask or p.learnedMask
        return (1 shl 20) or (mask shl 4) or prim.ordinal
    }

    private fun <T> pickW(r: java.util.Random, items: List<T>, w: DoubleArray): T {
        var x = r.nextDouble() * w.sum(); var i = 0
        while (i < items.size - 1 && x > w[i]) { x -= w[i]; i++ }
        return items[i]
    }

    private fun code(p: Player): Int { var c = p.spotCode; if (c == 0) { c = compute(p); p.spotCode = c }; return c }

    /** Posiciones cercanas que aún no domina y que podría aprender (máx. 5 secundarias en total). */
    fun learnable(p: Player): List<Spot> {
        val prim = primary(p)
        if (prim == Spot.POR || alts(p).size >= 5) return emptyList()
        return (related[prim] ?: emptyList()).filter { !canPlay(p, it) }
    }
    fun invalidate(p: Player) { p.spotCode = 0 }

    fun primary(p: Player): Spot = Spot.values()[code(p) and 15]
    fun altMask(p: Player): Int = (code(p) shr 4) and 0xFFFF
    fun alts(p: Player): List<Spot> { val m = altMask(p); return Spot.values().filter { (m shr it.ordinal) and 1 == 1 } }
    fun canPlay(p: Player, s: Spot) = primary(p) == s || (altMask(p) shr s.ordinal) and 1 == 1

    /** Multiplicador de rendimiento de un jugador en un puesto concreto (1.0 = en su posición). */
    fun fit(p: Player, s: Spot): Double {
        val base = Sim.posFactor(p.pos, s.line)
        return when {
            primary(p) == s -> 1.0
            p.pos == s.line -> if (canPlay(p, s)) 0.97 else 0.93
            canPlay(p, s) -> 0.96
            else -> base
        }
    }

    /** Reparte jugadores de una misma línea entre sus puestos, primero a los más específicos. */
    fun assign(players: List<Player>, spots: List<Spot>): List<Player> {
        val order = spots.indices.sortedBy { when (spots[it]) { Spot.DFC, Spot.MC -> 1; else -> 0 } }
        val left = ArrayList(players); val res = arrayOfNulls<Player>(spots.size)
        for (i in order) { val b = left.maxByOrNull { it.ovr * fit(it, spots[i]) } ?: break; res[i] = b; left.remove(b) }
        return res.filterNotNull() + left
    }
}
