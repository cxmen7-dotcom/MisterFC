package com.example.misterfc

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Iconos de línea propios (en vez de emojis) para la barra inferior. */
private fun line(name: String, vararg d: String): ImageVector {
    val b = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
    for (p in d) b.addPath(
        addPathNodes(p), stroke = SolidColor(Color.Black), strokeLineWidth = 1.8f,
        strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round
    )
    return b.build()
}

private val ICONS: List<ImageVector> by lazy {
    listOf(
        line("inicio", "M3 11l9-8 9 8v9a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1z"),
        line("equipo", "M9 4.5a3.5 3.5 0 1 0 0 7a3.5 3.5 0 1 0 0-7z", "M2.5 20c0-3.6 2.9-6 6.5-6s6.5 2.4 6.5 6", "M17.5 6.5a2.5 2.5 0 1 0 0 5a2.5 2.5 0 1 0 0-5z", "M17 14c2.8 0 4.5 1.8 4.5 4.5"),
        line("mercado", "M4 8h14l-3-3", "M20 16H6l3 3"),
        line("mundo", "M12 3a9 9 0 1 0 0 18a9 9 0 1 0 0-18z", "M3 12h18", "M12 3c3 3.2 3 14.8 0 18", "M12 3c-3 3.2-3 14.8 0 18"),
        line("mas", "M4 4h6v6H4z", "M14 4h6v6h-6z", "M4 14h6v6H4z", "M14 14h6v6h-6z")
    )
}

fun navIcon(i: Int): ImageVector = ICONS[i.coerceIn(0, ICONS.size - 1)]
