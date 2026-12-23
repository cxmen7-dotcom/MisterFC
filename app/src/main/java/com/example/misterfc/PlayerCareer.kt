package com.example.misterfc

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.misterfc.engine.Game
import com.example.misterfc.engine.Player

/** Evolución de la media por temporada, traspasos y estadísticas año a año. */
@Composable
fun CareerPanel(g: Game, p: Player) {
    val lines = g.playerCareer(p)
    val seasons = lines.filter { it.startsWith("S|") }.mapNotNull { l ->
        val t = l.split("|"); if (t.size < 7) null else listOf(t[1], t[2], t[3], t[4], t[5], t[6]).map { it.toIntOrNull() ?: 0 }
    }
    val moves = lines.filter { it.startsWith("T|") }.map { it.split("|", limit = 3) }.filter { it.size == 3 }
    // puntos de la gráfica: cada temporada cerrada + media actual
    val pts = seasons.map { it[2] } + p.ovr
    val lo = (minOf(pts.min(), p.ovr) - 3).coerceAtLeast(0)
    val hi = (maxOf(pts.max(), p.pot) + 3).coerceAtMost(99)
    Text("Evolución de la media (línea) y potencial (punteado ${p.pot})", color = C.Dim, fontSize = 12.sp)
    Canvas(Modifier.fillMaxWidth().height(90.dp).padding(vertical = 4.dp)) {
        val w = size.width; val h = size.height
        fun y(v: Int) = h - (v - lo) / (hi - lo).coerceAtLeast(1).toFloat() * h
        fun x(i: Int) = if (pts.size == 1) w / 2f else w * i / (pts.size - 1).toFloat()
        drawLine(C.Line, Offset(0f, h), Offset(w, h), strokeWidth = 2f)
        drawLine(Color.White.copy(alpha = 0.5f), Offset(0f, y(p.pot)), Offset(w, y(p.pot)), strokeWidth = 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))
        val path = Path()
        for (i in pts.indices) { val o = Offset(x(i), y(pts[i])); if (i == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y) }
        drawPath(path, C.Accent, style = Stroke(width = 5f))
        for (i in pts.indices) drawCircle(if (i == pts.lastIndex) C.Gold else C.Accent, if (i == pts.lastIndex) 9f else 6f, Offset(x(i), y(pts[i])))
    }
    if (seasons.isEmpty()) Text("Aún no ha cerrado ninguna temporada contigo. Aquí verás su evolución año a año.", color = C.Dim, fontSize = 12.sp)
    for (s in seasons.reversed()) Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("T${s[0]} · ${s[1]} años · media ${s[2]}", fontSize = 12.sp)
        Text("${s[3]}⚽ ${s[4]}🅰 · ${s[5]} PJ", fontSize = 12.sp, color = C.Dim)
    }
    if (moves.isNotEmpty()) {
        Text("Traspasos", fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
        for (m in moves.reversed()) Text("T${m[1]} · 🔁 ${m[2]}", fontSize = 12.sp, color = C.Dim, modifier = Modifier.padding(vertical = 1.dp))
    }
    Text("Esta temporada: ${p.goals}⚽ ${p.assists}🅰 · ${p.apps} PJ · media ${p.ovr}", fontSize = 12.sp, color = C.Accent, modifier = Modifier.padding(top = 4.dp))
}
