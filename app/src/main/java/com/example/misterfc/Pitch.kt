package com.example.misterfc

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.misterfc.engine.Formation
import com.example.misterfc.engine.Kits
import com.example.misterfc.engine.Player
import com.example.misterfc.engine.Pos
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Jugada de gol que se anima en el campo (también sirve para las repeticiones). */
class PitchGoal(val home: Boolean, val key: Int)

/** Posiciones normalizadas (0..1) de un equipo que ataca hacia la derecha, en su mitad del campo. */
private fun homeSpots(f: Formation): List<Offset> {
    val l = ArrayList<Offset>()
    l.add(Offset(0.05f, 0.5f))
    fun line(n: Int, x: Float) { for (i in 0 until n) l.add(Offset(x, (i + 1f) / (n + 1f))) }
    line(f.nDef, 0.18f); line(f.nMid, 0.31f); line(f.nFwd, 0.43f)
    return l
}

private fun DrawScope.drawField() {
    val w = size.width; val h = size.height
    val stripes = 12
    for (i in 0 until stripes) {
        drawRect(if (i % 2 == 0) Color(0xFF2E7D32) else Color(0xFF2A7030), Offset(w * i / stripes, 0f), Size(w / stripes + 1f, h))
    }
    val line = Color(0xCCFFFFFF); val st = Stroke(width = 2.2f)
    val m = 6f
    drawRect(line, Offset(m, m), Size(w - 2 * m, h - 2 * m), style = st)
    drawLine(line, Offset(w / 2, m), Offset(w / 2, h - m), 2.2f)
    drawCircle(line, h * 0.17f, Offset(w / 2, h / 2), style = st)
    drawCircle(line, 3.5f, Offset(w / 2, h / 2))
    val pw = w * 0.13f; val ph = h * 0.56f; val sw = w * 0.05f; val sh = h * 0.28f
    drawRect(line, Offset(m, (h - ph) / 2), Size(pw, ph), style = st)
    drawRect(line, Offset(w - m - pw, (h - ph) / 2), Size(pw, ph), style = st)
    drawRect(line, Offset(m, (h - sh) / 2), Size(sw, sh), style = st)
    drawRect(line, Offset(w - m - sw, (h - sh) / 2), Size(sw, sh), style = st)
    // porterías
    drawRect(Color(0xFFFFFFFF), Offset(0f, h * 0.43f), Size(m + 1f, h * 0.14f))
    drawRect(Color(0xFFFFFFFF), Offset(w - m - 1f, h * 0.43f), Size(m + 1f, h * 0.14f))
}

private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

/**
 * Campo de juego dibujado: los dos equipos en su formación, el balón en movimiento y la jugada de gol.
 * Todo es dibujo propio (sin imágenes).
 */
@Composable
fun PitchView(
    homeF: Formation, awayF: Formation, homeKit: Kits.Kit, awayKit: Kits.Kit,
    homePossession: Int, goal: PitchGoal?, modifier: Modifier = Modifier
) {
    val inf = rememberInfiniteTransition(label = "pitch")
    val phase by inf.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(6000, easing = LinearEasing)), label = "phase")
    val gp = remember { Animatable(1f) }
    var goalHome by remember { mutableStateOf(true) }
    LaunchedEffect(goal?.key) {
        if (goal != null) {
            goalHome = goal.home
            gp.snapTo(0f)
            gp.animateTo(1f, tween(1700, easing = LinearEasing))
        }
    }
    val hs = remember(homeF) { homeSpots(homeF) }
    val aw = remember(awayF) { homeSpots(awayF).map { Offset(1f - it.x, 1f - it.y) } }
    val hc = Color(homeKit.c1); val hc2 = Color(homeKit.c2)
    val ac = Color(awayKit.c1); val ac2 = Color(awayKit.c2)
    val bias = (homePossession - 50) / 50f
    Box(modifier.fillMaxWidth().aspectRatio(1.75f).clip(RoundedCornerShape(16.dp))) {
        Canvas(Modifier.fillMaxSize()) {
            drawField()
            val w = size.width; val h = size.height
            val q = gp.value
            val active = goal != null && q < 1f
            // balón
            var bx = 0.5f + 0.2f * sin(phase) + bias * 0.1f
            var by = 0.5f + 0.27f * sin(phase * 2f + 0.7f)
            if (active) {
                // recorrido: mediocampo → banda → centro → red
                val dir = if (goalHome) 1f else -1f
                fun wx(x: Float) = if (goalHome) x else 1f - x
                val pts = listOf(Offset(wx(0.42f), 0.5f), Offset(wx(0.62f), 0.22f), Offset(wx(0.8f), 0.62f), Offset(wx(0.995f), 0.5f + 0.06f * dir))
                val t = (q / 0.78f).coerceIn(0f, 1f) * (pts.size - 1)
                val i = t.toInt().coerceAtMost(pts.size - 2); val f = t - i
                bx = lerp(pts[i].x, pts[i + 1].x, f); by = lerp(pts[i].y, pts[i + 1].y, f)
                // estela
                for (k in 1..5) {
                    val tq = (q - k * 0.025f).coerceAtLeast(0f)
                    val tt = (tq / 0.78f).coerceIn(0f, 1f) * (pts.size - 1)
                    val ii = tt.toInt().coerceAtMost(pts.size - 2); val ff = tt - ii
                    drawCircle(Color.White.copy(alpha = 0.18f - k * 0.03f), w * 0.011f, Offset(lerp(pts[ii].x, pts[ii + 1].x, ff) * w, lerp(pts[ii].y, pts[ii + 1].y, ff) * h))
                }
            }
            val r = w * 0.0175f
            fun team(spots: List<Offset>, c: Color, c2: Color, isHome: Boolean) {
                for ((i, s) in spots.withIndex()) {
                    val gk = i == 0
                    var x = s.x; var y = s.y
                    if (!gk) {
                        x += (bx - 0.5f) * 0.16f + 0.012f * sin(phase * (1.2f + i * 0.13f) + i)
                        y += 0.02f * cos(phase * (1.1f + i * 0.17f) + i * 1.7f)
                        if (active && goalHome == isHome) {
                            val pull = (q * 0.35f).coerceAtMost(0.3f)
                            x = lerp(x, bx, pull * 0.6f); y = lerp(y, by, pull * 0.45f)
                        }
                    }
                    val col = if (gk) Color(0xFFF2C230) else c
                    drawCircle(Color(0x55000000), r * 1.1f, Offset(x * w + 1.5f, y * h + 2.5f))
                    drawCircle(col, r, Offset(x * w, y * h))
                    drawCircle(if (gk) Color(0xFF1B1B1B) else c2, r, Offset(x * w, y * h), style = Stroke(width = 2.4f))
                }
            }
            team(hs, hc, hc2, true)
            team(aw, ac, ac2, false)
            drawCircle(Color(0x55000000), w * 0.0115f, Offset(bx * w + 1.5f, by * h + 2.5f))
            drawCircle(Color.White, w * 0.0105f, Offset(bx * w, by * h))
            drawCircle(Color(0xFF222222), w * 0.0105f, Offset(bx * w, by * h), style = Stroke(width = 1.6f))
            if (active && q > 0.78f) {
                val a = (1f - (q - 0.78f) / 0.22f).coerceIn(0f, 1f)
                drawRect(Color(0xFFF2C230).copy(alpha = 0.22f * a), Offset.Zero, size)
            }
        }
        if (goal != null && gp.value < 1f && gp.value > 0.72f) {
            Text("⚽ ¡GOOOL!", Modifier.align(Alignment.Center), color = Color(0xFFF2C230), fontWeight = FontWeight.Black, fontSize = 26.sp, textAlign = TextAlign.Center)
        }
    }
}

/** Alineación sobre el campo (vertical): toca a un jugador para elegirlo como el que sale. */
@Composable
fun LineupPitch(xi: List<Player>, slots: List<Pos>, kit: Kits.Kit, selected: Int, onSelect: (Int) -> Unit) {
    val c1 = Color(kit.c1); val c2 = Color(kit.c2)
    BoxWithConstraints(Modifier.fillMaxWidth().height(330.dp).clip(RoundedCornerShape(16.dp))) {
        val bw = maxWidth; val bh = maxHeight
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width; val h = size.height
            val stripes = 10
            for (i in 0 until stripes) drawRect(if (i % 2 == 0) Color(0xFF2E7D32) else Color(0xFF2A7030), Offset(0f, h * i / stripes), Size(w, h / stripes + 1f))
            val line = Color(0xCCFFFFFF); val st = Stroke(width = 2.2f)
            drawRect(line, Offset(6f, 6f), Size(w - 12f, h - 12f), style = st)
            drawLine(line, Offset(6f, h / 2), Offset(w - 6f, h / 2), 2.2f)
            drawCircle(line, w * 0.14f, Offset(w / 2, h / 2), style = st)
            drawRect(line, Offset(w * 0.22f, h - 6f - h * 0.16f), Size(w * 0.56f, h * 0.16f), style = st)
            drawRect(line, Offset(w * 0.22f, 6f), Size(w * 0.56f, h * 0.16f), style = st)
        }
        val rows = mapOf(Pos.GK to 0.9f, Pos.DEF to 0.68f, Pos.MID to 0.44f, Pos.FWD to 0.18f)
        for (pos in Pos.values()) {
            val idx = xi.indices.filter { slots.getOrNull(it) == pos }
            for ((k, i) in idx.withIndex()) {
                val p = xi[i]
                val fx = (k + 1f) / (idx.size + 1f); val fy = rows[pos] ?: 0.5f
                val on = selected == i
                Column(
                    Modifier.offset(x = bw * fx - 32.dp, y = bh * fy - 24.dp).width(64.dp).clickable { onSelect(i) },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        Modifier.size(32.dp).clip(CircleShape).background(if (on) C.Gold else if (pos == Pos.GK) Color(0xFFF2C230) else c1),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("${p.ovr}", color = if (on || pos == Pos.GK) Color(0xFF1B1B1B) else c2, fontWeight = FontWeight.Black, fontSize = 13.sp)
                    }
                    Text(
                        p.name.substringAfterLast(' ').take(9), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold,
                        maxLines = 1, textAlign = TextAlign.Center,
                        modifier = Modifier.background(Color(0x66000000), RoundedCornerShape(4.dp)).padding(horizontal = 3.dp)
                    )
                }
            }
        }
    }
}
