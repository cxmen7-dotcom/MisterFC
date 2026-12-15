package com.example.misterfc.engine

/** Equipaciones de club: dibujos y colores propios (se dibujan en la app, no hay imágenes con licencia). */
object Kits {
    val patterns = listOf("Lisa", "Rayas", "Mitades", "Cuadros", "Central", "Hombros", "Bandas", "Cruz", "Pecho", "Diagonal")
    /** ARGB */
    val colors = listOf(
        0xFFD32F2F.toInt(), 0xFF1E5FD8.toInt(), 0xFF14213D.toInt(), 0xFFF5F5F5.toInt(), 0xFF1B1B1B.toInt(), 0xFF1E9E55.toInt(),
        0xFFF2C230.toInt(), 0xFFF08A24.toInt(), 0xFF7B3FC4.toInt(), 0xFF4FC3F7.toInt(), 0xFF7A1F2B.toInt(), 0xFF16A89A.toInt()
    )
    val colorNames = listOf("Rojo", "Azul", "Marino", "Blanco", "Negro", "Verde", "Amarillo", "Naranja", "Morado", "Celeste", "Granate", "Turquesa")

    class Kit(val pattern: Int, val c1: Int, val c2: Int)

    fun of(c: Club): Kit {
        val n = colors.size
        val i1 = if (c.kitC1 > 0) c.kitC1 - 1 else (c.id * 7 + 1) % n
        var i2 = if (c.kitC2 > 0) c.kitC2 - 1 else (c.id * 5 + 4) % n
        if (i2 == i1) i2 = (i2 + 3) % n
        val pat = if (c.kitC1 > 0 || c.kitPattern > 0) c.kitPattern.coerceIn(0, patterns.size - 1) else (c.id * 3) % patterns.size
        return Kit(pat, colors[i1], colors[i2])
    }
}
