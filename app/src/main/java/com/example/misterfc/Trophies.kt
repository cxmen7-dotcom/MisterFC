package com.example.misterfc

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.misterfc.engine.Game
import com.example.misterfc.engine.TrophyWin
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// ---------------------------------------------------------------- diseño de los trofeos (dibujados con código, sin imágenes externas)

private class Metal(val light: Color, val mid: Color, val dark: Color)

private val GOLD = Metal(Color(0xFFFFE680), Color(0xFFF5B83D), Color(0xFFA8640A))
private val SILVER = Metal(Color(0xFFF7F9FC), Color(0xFFB9C1CE), Color(0xFF626C7D))
private val BRONZE = Metal(Color(0xFFF2B98A), Color(0xFFCD7F32), Color(0xFF6E3F14))

private val PLATINUM = Metal(Color(0xFFEAF2FF), Color(0xFF8FB4F5), Color(0xFF2B4F9E))
private val VIOLET = Metal(Color(0xFFE9D9FF), Color(0xFF9B6BFF), Color(0xFF3B1E8F))
private val EMERALD = Metal(Color(0xFFC4F7DE), Color(0xFF2FBF86), Color(0xFF0C5E40))

private fun metalOf(kind: Int) = when (kind) {
    6 -> PLATINUM
    7 -> EMERALD
    9 -> VIOLET
    0, 2, 5, 8 -> GOLD
    1, 4 -> SILVER
    else -> BRONZE
}

fun trophyName(kind: Int) = when (kind) {
    0 -> "Copa de la Liga"; 1 -> "Trofeo de división"; 2 -> "Copa del país"
    3 -> "Balón de Bronce"; 4 -> "Balón de Plata"; 5 -> "Balón de Oro"
    6 -> "Copa Élite Legend"; 8 -> "Premio individual"; 9 -> "Copa Mundial de Campeones"; else -> "Copa Desafío Legend"
}

private fun DrawScope.u(v: Float) = v * size.minDimension / 100f
private fun DrawScope.pt(x: Float, y: Float) = Offset(u(x), u(y))

private fun DrawScope.polygon(cx: Float, cy: Float, r: Float, n: Int, rot: Double = -PI / 2): Path {
    val p = Path()
    for (i in 0 until n) {
        val a = rot + i * 2 * PI / n
        val x = u(cx + r * cos(a).toFloat()); val y = u(cy + r * sin(a).toFloat())
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close(); return p
}

private fun DrawScope.star(cx: Float, cy: Float, r: Float): Path {
    val p = Path()
    for (i in 0 until 10) {
        val rr = if (i % 2 == 0) r else r * 0.42f
        val a = -PI / 2 + i * PI / 5
        val x = u(cx + rr * cos(a).toFloat()); val y = u(cy + rr * sin(a).toFloat())
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close(); return p
}

private fun DrawScope.plinth(m: Metal) {
    // pedestal: pie + placa
    val foot = Path().apply {
        moveTo(u(30f), u(92f)); lineTo(u(70f), u(92f)); lineTo(u(64f), u(82f)); lineTo(u(36f), u(82f)); close()
    }
    drawPath(foot, Brush.verticalGradient(listOf(m.mid, m.dark), u(82f), u(92f)))
    drawRoundRect(Color(0xFF1B1D26), pt(26f, 91f), Size(u(48f), u(8f)), CornerRadius(u(2f)))
    drawRoundRect(Brush.horizontalGradient(listOf(m.dark, m.light, m.dark)), pt(40f, 93.5f), Size(u(20f), u(3f)), CornerRadius(u(1.5f)))
}

private fun DrawScope.stem(m: Metal, top: Float) {
    drawRect(Brush.horizontalGradient(listOf(m.dark, m.light, m.dark), u(45f), u(55f)), pt(45f, top), Size(u(10f), u(82f - top)))
    drawCircle(Brush.verticalGradient(listOf(m.light, m.dark), u(top + 4f), u(top + 14f)), u(7f), pt(50f, top + 9f))
}

private fun DrawScope.cup(kind: Int) {
    val m = metalOf(kind)
    val lid = kind == 2
    val top = if (lid) 24f else 14f
    plinth(m)
    stem(m, 64f)
    // asas
    val big = kind == 6 || kind == 9
    val ex = if (big) 14f else 21f      // orejas grandes en la Copa Élite
    val handle = Stroke(width = u(if (big) 7f else 5.5f), cap = StrokeCap.Round)
    val hl = Path().apply { moveTo(u(25f), u(top + 6f)); cubicTo(u(ex - 14f), u(top - 4f), u(ex - 14f), u(top + 42f), u(31f), u(top + 38f)) }
    val hr = Path().apply { moveTo(u(75f), u(top + 6f)); cubicTo(u(100f - ex + 14f), u(top - 4f), u(100f - ex + 14f), u(top + 42f), u(69f), u(top + 38f)) }
    val hb = Brush.verticalGradient(listOf(m.light, m.dark), u(top), u(top + 40f))
    drawPath(hl, hb, style = handle); drawPath(hr, hb, style = handle)
    // copa
    val bowl = Path().apply {
        moveTo(u(24f), u(top)); lineTo(u(76f), u(top))
        cubicTo(u(76f), u(top + 34f), u(66f), u(top + 50f), u(50f), u(top + 52f))
        cubicTo(u(34f), u(top + 50f), u(24f), u(top + 34f), u(24f), u(top)); close()
    }
    drawPath(bowl, Brush.horizontalGradient(listOf(m.dark, m.mid, m.light, m.mid, m.dark), u(24f), u(76f)))
    // brillo
    val shine = Path().apply {
        moveTo(u(31f), u(top + 4f)); lineTo(u(37f), u(top + 4f))
        cubicTo(u(37f), u(top + 26f), u(41f), u(top + 38f), u(45f), u(top + 44f))
        cubicTo(u(36f), u(top + 38f), u(31f), u(top + 26f), u(31f), u(top + 4f)); close()
    }
    drawPath(shine, Color.White.copy(alpha = 0.45f))
    // borde
    drawOval(Brush.horizontalGradient(listOf(m.mid, m.light, m.mid), u(24f), u(76f)), pt(23f, top - 3.5f), Size(u(54f), u(8f)))
    drawOval(m.dark.copy(alpha = 0.55f), pt(27f, top - 1.5f), Size(u(46f), u(4f)))
    if (lid) {
        // tapa con perilla
        val dome = Path().apply {
            moveTo(u(30f), u(top - 3f)); cubicTo(u(30f), u(top - 18f), u(70f), u(top - 18f), u(70f), u(top - 3f)); close()
        }
        drawPath(dome, Brush.verticalGradient(listOf(m.light, m.mid, m.dark), u(top - 16f), u(top - 3f)))
        drawCircle(m.light, u(3.2f), pt(50f, top - 17f))
        // cintas rojas en las asas
        drawRoundRect(Color(0xFFE5484D), pt(12f, top + 34f), Size(u(7f), u(16f)), CornerRadius(u(2f)))
        drawRoundRect(Color(0xFFB02A2F), pt(81f, top + 34f), Size(u(7f), u(16f)), CornerRadius(u(2f)))
        drawPath(star(50f, top + 24f, 10f), Color(0xFFE5484D))
        drawPath(star(50f, top + 24f, 5.5f), Color(0xFFFFE680))
    } else if (kind == 9) {
        // globo con meridianos
        val c = pt(50f, top + 22f)
        drawCircle(m.dark, u(14f), c)
        drawCircle(Color(0xFFEAF2FF), u(12f), c)
        val ln = Stroke(width = u(1.4f))
        drawCircle(m.mid, u(12f), c, style = ln)
        drawOval(m.mid, pt(44f, top + 10f), Size(u(12f), u(24f)), style = ln)
        drawLine(m.mid, pt(38f, top + 22f), pt(62f, top + 22f), strokeWidth = u(1.4f))
        drawLine(m.mid, pt(40f, top + 15f), pt(60f, top + 15f), strokeWidth = u(1.2f))
        drawLine(m.mid, pt(40f, top + 29f), pt(60f, top + 29f), strokeWidth = u(1.2f))
        drawPath(star(50f, top - 4f, 5f), m.light)
        drawPath(star(33f, top + 37f, 3.5f), m.light); drawPath(star(67f, top + 37f, 3.5f), m.light)
    } else if (kind == 6) {
        drawPath(star(50f, top + 22f, 11f), m.dark)
        drawPath(star(50f, top + 22f, 7.5f), Color.White)
        drawPath(star(36f, top + 33f, 4.5f), m.light); drawPath(star(64f, top + 33f, 4.5f), m.light)
        drawPath(star(40f, top + 12f, 3.5f), m.light); drawPath(star(60f, top + 12f, 3.5f), m.light)
    } else if (kind == 0) {
        drawPath(star(50f, top + 24f, 12f), m.dark)
        drawPath(star(50f, top + 24f, 8.5f), Color(0xFFFFF3B8))
    } else {
        drawCircle(m.dark, u(10f), pt(50f, top + 24f))
        drawCircle(m.light, u(7.2f), pt(50f, top + 24f))
        drawCircle(m.dark, u(3f), pt(50f, top + 24f))
    }
}

private fun DrawScope.ballTrophy(kind: Int) {
    val m = metalOf(kind)
    plinth(m)
    stem(m, 54f)
    // aro orbital
    drawOval(m.mid.copy(alpha = 0.9f), pt(14f, 22f), Size(u(72f), u(22f)), style = Stroke(u(3f)))
    // balón
    val c = pt(50f, 32f); val r = u(24f)
    drawCircle(Brush.radialGradient(listOf(m.light, m.mid, m.dark), c - Offset(r * 0.3f, r * 0.35f), r * 1.5f), r, c)
    val dark = m.dark.copy(alpha = 0.95f)
    drawPath(polygon(50f, 32f, 8.5f, 5), dark)
    for (i in 0 until 5) {
        val a = -PI / 2 + i * 2 * PI / 5
        val x1 = 50f + 8.5f * cos(a).toFloat(); val y1 = 32f + 8.5f * sin(a).toFloat()
        val x2 = 50f + 22f * cos(a).toFloat(); val y2 = 32f + 22f * sin(a).toFloat()
        drawLine(dark, pt(x1, y1), pt(x2, y2), u(2.2f), StrokeCap.Round)
    }
    drawCircle(Color.White.copy(alpha = 0.35f), r * 0.22f, c + Offset(-r * 0.45f, -r * 0.5f))
    drawCircle(m.dark, r, c, style = Stroke(u(1.6f)))
    // estrellita sobre el balón
    drawPath(star(50f, 6f, 5f), m.light)
}

private fun DrawScope.shieldTrophy(kind: Int) {
    val m = metalOf(kind)
    plinth(m)
    stem(m, 58f)
    // laureles
    val lw = Stroke(width = u(3.4f), cap = StrokeCap.Round)
    val ll = Path().apply { moveTo(u(22f), u(22f)); cubicTo(u(8f), u(38f), u(14f), u(58f), u(36f), u(62f)) }
    val lr = Path().apply { moveTo(u(78f), u(22f)); cubicTo(u(92f), u(38f), u(86f), u(58f), u(64f), u(62f)) }
    drawPath(ll, m.mid, style = lw); drawPath(lr, m.mid, style = lw)
    for (i in 0 until 4) {
        val y = 28f + i * 9f
        drawCircle(m.light, u(2.6f), pt(14.5f + i * 1.2f, y + 4f)); drawCircle(m.light, u(2.6f), pt(85.5f - i * 1.2f, y + 4f))
    }
    // escudo
    val shield = Path().apply {
        moveTo(u(28f), u(8f)); lineTo(u(72f), u(8f)); lineTo(u(72f), u(36f))
        cubicTo(u(72f), u(50f), u(60f), u(58f), u(50f), u(64f))
        cubicTo(u(40f), u(58f), u(28f), u(50f), u(28f), u(36f)); close()
    }
    drawPath(shield, Brush.horizontalGradient(listOf(m.dark, m.mid, m.light, m.mid, m.dark), u(28f), u(72f)))
    drawPath(shield, m.dark, style = Stroke(u(1.8f)))
    val inner = Path().apply {
        moveTo(u(34f), u(14f)); lineTo(u(66f), u(14f)); lineTo(u(66f), u(35f))
        cubicTo(u(66f), u(45f), u(58f), u(51f), u(50f), u(56f))
        cubicTo(u(42f), u(51f), u(34f), u(45f), u(34f), u(35f)); close()
    }
    drawPath(inner, Brush.verticalGradient(listOf(m.dark, Color(0xFF083F2B)), u(14f), u(56f)))
    drawPath(star(50f, 32f, 13f), m.light)
    drawPath(star(50f, 32f, 7f), m.dark)
    drawPath(shield, Color.White.copy(alpha = 0.0f))
}

@Composable
fun TrophyArt(kind: Int, boxSize: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(boxSize)) { when (kind) { 3, 4, 5, 8 -> ballTrophy(kind); 7 -> shieldTrophy(kind); else -> cup(kind) } }
}

// ---------------------------------------------------------------- ventana de celebración

private val CONFETTI_COLORS = listOf(Color(0xFFF5B83D), Color(0xFF2EE59D), Color(0xFF5AA9FF), Color(0xFFFF5D6C), Color(0xFFEAF0FA))
private val CONFETTI: List<FloatArray> = run {
    val r = java.util.Random(11)
    List(36) { floatArrayOf(r.nextFloat(), r.nextFloat(), 0.6f + r.nextFloat() * 0.9f, r.nextInt(5).toFloat(), 4f + r.nextFloat() * 4f) }
}
private val SPARKS = listOf(
    floatArrayOf(0.10f, 0.20f, 0f), floatArrayOf(0.90f, 0.16f, 0.3f), floatArrayOf(0.04f, 0.58f, 0.6f), floatArrayOf(0.96f, 0.55f, 0.15f),
    floatArrayOf(0.22f, 0.08f, 0.45f), floatArrayOf(0.78f, 0.06f, 0.75f), floatArrayOf(0.16f, 0.82f, 0.9f), floatArrayOf(0.86f, 0.80f, 0.5f)
)

@Composable
fun TrophyDialog(t: TrophyWin, g: Game, onClose: () -> Unit) {
    val m = metalOf(t.kind)
    val pop = remember { Animatable(0.2f) }
    val count = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        Sound.play(Sound.Fx.WIN)
        pop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 180f))
    }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(500)
        count.animateTo(1f, tween(1500, easing = FastOutSlowInEasing))
        Sound.play(Sound.Fx.COIN)
    }
    val inf = rememberInfiniteTransition(label = "trophy")
    val spin by inf.animateFloat(0f, 360f, infiniteRepeatable(tween(14000, easing = LinearEasing)), label = "spin")
    val twinkle by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart), label = "tw")
    val fall by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(6000, easing = LinearEasing), RepeatMode.Restart), label = "fall")

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)) {
        Box(
            Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF05060A), Color(0xFF14110A), Color(0xFF05060A)))),
            contentAlignment = Alignment.Center
        ) {
            // rayos giratorios
            Canvas(Modifier.fillMaxWidth().aspectRatio(1f)) {
                val c = Offset(size.width / 2, size.height * 0.5f)
                rotate(spin, c) {
                    for (i in 0 until 14) {
                        val a0 = i * 2 * PI / 14; val a1 = a0 + PI / 28
                        val r = size.width * 0.95f
                        val p = Path().apply {
                            moveTo(c.x, c.y)
                            lineTo(c.x + r * cos(a0).toFloat(), c.y + r * sin(a0).toFloat())
                            lineTo(c.x + r * cos(a1).toFloat(), c.y + r * sin(a1).toFloat()); close()
                        }
                        drawPath(p, Brush.radialGradient(listOf(m.mid.copy(alpha = 0.30f), Color.Transparent), c, r))
                    }
                }
                drawCircle(Brush.radialGradient(listOf(m.mid.copy(alpha = 0.35f), Color.Transparent), c, size.width * 0.42f), size.width * 0.42f, c)
            }
            // destellos
            Canvas(Modifier.fillMaxSize()) {
                for (s in SPARKS) {
                    val ph = ((twinkle + s[2]) % 1f)
                    val a = if (ph < 0.5f) ph * 2 else (1 - ph) * 2
                    val x = size.width * s[0]; val y = size.height * s[1]
                    val r = 5.dp.toPx() + 9.dp.toPx() * a
                    val p = Path().apply {
                        moveTo(x, y - r); lineTo(x + r * 0.22f, y - r * 0.22f); lineTo(x + r, y); lineTo(x + r * 0.22f, y + r * 0.22f)
                        lineTo(x, y + r); lineTo(x - r * 0.22f, y + r * 0.22f); lineTo(x - r, y); lineTo(x - r * 0.22f, y - r * 0.22f); close()
                    }
                    drawPath(p, m.light.copy(alpha = 0.25f + 0.75f * a))
                }
            }
            // confeti que cae
            Canvas(Modifier.fillMaxSize()) {
                for (c in CONFETTI) {
                    val y = ((fall * c[2] + c[1]) % 1f) * (size.height + 40.dp.toPx()) - 20.dp.toPx()
                    val x = size.width * c[0] + sin((fall * 2 * PI * c[2] + c[1] * 10).toDouble()).toFloat() * 14.dp.toPx()
                    val col = CONFETTI_COLORS[c[3].toInt() % CONFETTI_COLORS.size]
                    val w = c[4].dp.toPx(); val h = w * 1.8f
                    rotate(((fall * 360f * c[2]) + c[1] * 360f) % 360f, Offset(x, y)) {
                        drawRect(col, Offset(x - w / 2, y - h / 2), Size(w, h))
                    }
                }
            }
            Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("¡TROFEO CONSEGUIDO!", color = m.light, fontWeight = FontWeight.Black, fontSize = 15.sp, letterSpacing = 3.sp)
                Spacer(Modifier.height(10.dp))
                TrophyArt(t.kind, 240.dp, Modifier.scale(pop.value))
                Spacer(Modifier.height(6.dp))
                Text(t.title, color = C.Text, fontWeight = FontWeight.ExtraBold, fontFamily = Display, fontSize = 36.sp, textAlign = TextAlign.Center, lineHeight = 38.sp)
                Text("${trophyName(t.kind)} · Temporada ${t.season}", color = C.Dim, fontSize = 13.sp, textAlign = TextAlign.Center)
                Text(t.detail, color = C.Dim, fontSize = 12.sp, textAlign = TextAlign.Center)
                Spacer(Modifier.height(18.dp))
                Column(
                    Modifier.clip(RoundedCornerShape(20.dp)).background(C.Card).border(1.dp, m.mid.copy(alpha = 0.5f), RoundedCornerShape(20.dp)).padding(horizontal = 30.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("PREMIO EN DINERO", color = C.Dim, fontSize = 11.sp, letterSpacing = 2.sp)
                    val shown = (t.prize * count.value).toLong()
                    Text(if (t.prize > 0) "+" + g.money(shown) else "Trofeo para la vitrina", color = m.mid, fontWeight = FontWeight.ExtraBold, fontFamily = Display, fontSize = 40.sp)
                }
                Spacer(Modifier.height(22.dp))
                Button(onClick = onClose, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(16.dp)) { Text("¡A la vitrina!", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp) }
            }
        }
    }
}
