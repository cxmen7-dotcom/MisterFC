package com.example.misterfc.engine

/** Balón parado e instrucciones individuales. */
object SetPieces {
    const val PEN = 0
    const val FK = 1
    const val CORNER = 2
    val kindNames = listOf("Penales", "Tiros libres", "Córners")
    val kindIcons = listOf("🥅", "🎯", "🚩")

    /** Habilidad (20–99) de un jugador para ese lanzamiento: sale de su media, su puesto y un toque propio fijo. */
    fun skill(p: Player, kind: Int): Int {
        val h = (((p.id.toLong() * (kind * 2 + 7) * 2654435761L) ushr 8) % 17).toInt() - 8
        val wide = Spots.primary(p).let { it == Spot.MI || it == Spot.MD || it == Spot.EI || it == Spot.ED }
        val bonus = when (p.pos) {
            Pos.GK -> -30
            Pos.DEF -> when (kind) { PEN -> -3; FK -> -4; else -> -3 }
            Pos.MID -> when (kind) { PEN -> 1; FK -> 4; else -> if (wide) 6 else 4 }
            Pos.FWD -> when (kind) { PEN -> 3; FK -> 2; else -> 1 }
        }
        return (p.ovr + bonus + h).coerceIn(20, 99)
    }

    fun best(players: List<Player>, kind: Int): Player? =
        players.filter { it.pos != Pos.GK }.maxByOrNull { skill(it, kind) }

    /** Nombre de la instrucción según la línea del jugador: 1 = más ofensivo, 2 = más defensivo. */
    fun label(pos: Pos, v: Int): String = when (v) {
        1 -> when (pos) { Pos.DEF -> "Subir por la banda"; Pos.MID -> "Llegar al área"; else -> "Atacar el espacio" }
        2 -> when (pos) { Pos.DEF -> "Quedarse atrás"; Pos.MID -> "Cubrir la defensa"; else -> "Bajar a ayudar" }
        else -> "Equilibrado"
    }
}
