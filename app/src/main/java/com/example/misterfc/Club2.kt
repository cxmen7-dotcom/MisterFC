package com.example.misterfc

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.misterfc.engine.Game
import com.example.misterfc.engine.Kits
import com.example.misterfc.engine.Player
import com.example.misterfc.engine.Pos

// ================================================================ AVATARES (caras dibujadas con código, inventadas)

private val TONES = listOf(0xFFF3D5B8, 0xFFE6B993, 0xFFCF9468, 0xFFAE6E43, 0xFF80502F, 0xFF583722).map { Color(it) }
private val HAIRS = listOf(0xFF1C1A1A, 0xFF3A2416, 0xFF6B4423, 0xFFC9A24A, 0xFFA2472A, 0xFF1C1A1A).map { Color(it) }

private fun toneRange(nat: Int): IntRange = when (nat) {
    1 -> 1..4; 2 -> 1..3; 3 -> 0..2; 4 -> 2..5; 5 -> 0..2; 6 -> 0..3; else -> 0..5
}

private fun DrawScope.fx(v: Float) = v * size.minDimension / 100f
private fun DrawScope.o(x: Float, y: Float) = Offset(fx(x), fx(y))

private fun DrawScope.drawFace(p: Player, kit: Kits.Kit) {
    val h = (p.id.toLong() * 2654435761L) and 0xFFFFFFFFL
    fun pick(shift: Int, n: Int) = (((h ushr shift) and 0xFFFF) % n).toInt()
    val tr = toneRange(p.nat)
    val skin = TONES[tr.first + pick(0, tr.last - tr.first + 1)]
    val skinDark = Color(skin.red * 0.82f, skin.green * 0.78f, skin.blue * 0.75f)
    val style = pick(4, 6)
    var hair = HAIRS[pick(8, 5)]
    if (p.age >= 34) hair = Color(0xFF9A9A9A)
    val beard = pick(12, 5) == 0 || (p.age >= 30 && pick(12, 5) == 1)
    val c1 = Color(kit.c1); val c2 = Color(kit.c2)
    val shirt = if (p.pos == Pos.GK) Color(0xFFE9C21C) else c1
    // fondo
    drawRect(Brush.verticalGradient(listOf(Color(0xFF2B3245), Color(0xFF171B27))))
    // pelo largo (detrás)
    if (style == 4) drawRoundRect(hair, o(27f, 24f), Size(fx(46f), fx(46f)), CornerRadius(fx(18f)))
    // camiseta
    drawRoundRect(shirt, o(8f, 78f), Size(fx(84f), fx(46f)), CornerRadius(fx(24f)))
    drawRoundRect(c2.copy(alpha = 0.9f), o(8f, 90f), Size(fx(84f), fx(5f)), CornerRadius(fx(2f)))
    // cuello
    drawRect(skinDark, o(43f, 62f), Size(fx(14f), fx(18f)))
    val collar = Path().apply { moveTo(fx(40f), fx(77f)); lineTo(fx(60f), fx(77f)); lineTo(fx(50f), fx(90f)); close() }
    drawPath(collar, skin)
    drawPath(collar, c2, style = Stroke(fx(2.4f)))
    // orejas y cabeza
    drawCircle(skinDark, fx(5f), o(29.5f, 49f)); drawCircle(skinDark, fx(5f), o(70.5f, 49f))
    drawOval(Brush.verticalGradient(listOf(skin, skinDark), fx(22f), fx(72f)), o(30f, 22f), Size(fx(40f), fx(50f)))
    // pelo
    when (style) {
        1 -> Path().apply { moveTo(fx(30f), fx(42f)); cubicTo(fx(28f), fx(14f), fx(72f), fx(14f), fx(70f), fx(42f)); lineTo(fx(66f), fx(33f)); cubicTo(fx(58f), fx(26f), fx(42f), fx(26f), fx(34f), fx(33f)); close() }.also { drawPath(it, hair) }
        2 -> Path().apply { moveTo(fx(29f), fx(46f)); cubicTo(fx(24f), fx(10f), fx(76f), fx(10f), fx(71f), fx(46f)); lineTo(fx(67f), fx(34f)); cubicTo(fx(52f), fx(32f), fx(40f), fx(26f), fx(36f), fx(36f)); close() }.also { drawPath(it, hair) }
        3 -> for (i in 0..6) {
            val a = Math.PI * (0.95 + i * 0.85 / 6.0)
            drawCircle(hair, fx(8.5f), o(50f + 22f * Math.cos(a).toFloat(), 40f + 21f * Math.sin(a).toFloat()))
        }
        4 -> Path().apply { moveTo(fx(29f), fx(48f)); cubicTo(fx(24f), fx(10f), fx(76f), fx(10f), fx(71f), fx(48f)); lineTo(fx(66f), fx(32f)); cubicTo(fx(52f), fx(28f), fx(42f), fx(28f), fx(34f), fx(34f)); close() }.also { drawPath(it, hair) }
        5 -> drawRoundRect(hair, o(44f, 8f), Size(fx(12f), fx(26f)), CornerRadius(fx(6f)))
        else -> drawOval(Color.White.copy(alpha = 0.10f), o(38f, 24f), Size(fx(16f), fx(8f)))
    }
    // barba
    if (beard) {
        val b = Path().apply {
            moveTo(fx(31f), fx(52f)); cubicTo(fx(34f), fx(80f), fx(66f), fx(80f), fx(69f), fx(52f))
            lineTo(fx(64f), fx(58f)); cubicTo(fx(58f), fx(64f), fx(42f), fx(64f), fx(36f), fx(58f)); close()
        }
        drawPath(b, hair.copy(alpha = 0.78f))
    }
    // cara
    drawCircle(Color.White, fx(3.6f), o(41f, 47f)); drawCircle(Color.White, fx(3.6f), o(59f, 47f))
    drawCircle(Color(0xFF1B1B1B), fx(2.1f), o(41.5f, 47.3f)); drawCircle(Color(0xFF1B1B1B), fx(2.1f), o(59.5f, 47.3f))
    drawLine(hair, o(35f, 40.5f), o(46f, 39.5f), fx(2.2f), StrokeCap.Round)
    drawLine(hair, o(54f, 39.5f), o(65f, 40.5f), fx(2.2f), StrokeCap.Round)
    drawLine(skinDark, o(50f, 48f), o(48.5f, 56f), fx(1.8f), StrokeCap.Round)
    drawLine(skinDark, o(48.5f, 56f), o(52f, 56.5f), fx(1.8f), StrokeCap.Round)
    val mouth = Path().apply { moveTo(fx(43f), fx(63f)); quadraticBezierTo(fx(50f), fx(68.5f), fx(57f), fx(63f)) }
    drawPath(mouth, Color(0xFF3B1F1A), style = Stroke(fx(1.9f), cap = StrokeCap.Round))
}

@Composable
fun FaceAvatar(p: Player, kit: Kits.Kit, size: Dp = 48.dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size).clip(CircleShape)) { drawFace(p, kit) }
}

// ================================================================ PARTE MÉDICO

@Composable
fun MedicalPage(vm: GameViewModel, g: Game) {
    val c = g.userClub
    val hurt = c.players.filter { it.injured > 0 }.sortedByDescending { it.injured }
    Panel {
        Text("🏥 Parte médico", fontWeight = FontWeight.Black, fontSize = 17.sp)
        Text("${hurt.size} lesionados · caja ${g.money(c.money)} · fisio nivel ${c.staffPhysio}", color = C.Dim, fontSize = 13.sp)
        Text("Un tratamiento acorta la lesión (desde 2 semanas). La operación (desde 5 semanas) la reduce a un tercio, pero tiene un 10% de complicaciones. Solo una vez por lesión.", color = C.Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
    }
    SectionTitle("Plan médico del club")
    Panel {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (i in 0..2) {
                val on = g.medPlan == i
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(if (on) C.Accent else C.CardHi).clickable { vm.doAction { it.setMedPlan(i) } }.padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(Game.MED_PLAN_NAMES[i], fontWeight = FontWeight.Bold, color = if (on) C.Bg else C.Text, fontSize = 13.sp)
                    Text(if (i == 0) "gratis" else "${g.money(g.medPlanCost(i))}/sem", color = if (on) C.Bg else C.Dim, fontSize = 11.sp)
                    Text(when (i) { 1 -> "-15% lesiones"; 2 -> "-30% y cura +rápido"; else -> "sin cambios" }, color = if (on) C.Bg else C.Dim, fontSize = 10.sp)
                }
            }
        }
    }
    SectionTitle("Lesionados")
    if (hurt.isEmpty()) Text("No hay lesionados. ¡Plantilla sana!", color = C.Dim)
    for (p in hurt) Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FaceAvatar(p, Kits.of(c), 46.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("${flagOf(p.nat)} ${p.name}", fontWeight = FontWeight.Bold)
                Text("${com.example.misterfc.engine.Spots.primary(p).label} · ${p.ovr} · ${g.injuryName(p)}", color = C.Dim, fontSize = 12.sp)
                Text("🩹 ${p.injured} semana(s)${if (p.treated) " · ya tratado" else ""}", color = C.Red, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(g.injuryAdvice(p), color = C.Dim, fontSize = 11.sp)
            }
        }
        if (g.canTreat(p) || g.canSurgery(p)) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
            if (g.canTreat(p)) Button(onClick = { vm.doAction { it.treatInjury(p.id) } }) { Text("💉 Tratar ${g.money(g.treatCost(p))}", fontSize = 12.sp) }
            if (g.canSurgery(p)) OutlinedButton(onClick = { vm.doAction { it.surgery(p.id) } }) { Text("🔪 Operar ${g.money(g.surgeryCost(p))}", fontSize = 12.sp) }
        }
    }
    val recovering = c.players.filter { g.canRehab(it) }.sortedByDescending { it.recov }
    if (recovering.isNotEmpty()) {
        SectionTitle("Recuperándose (riesgo de recaída)")
        for (p in recovering) Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${flagOf(p.nat)} ${p.name}", fontWeight = FontWeight.Bold)
                    Text(g.injuryAdvice(p), color = C.Gold, fontSize = 12.sp)
                }
                Button(onClick = { vm.doAction { it.rehab(p.id) } }) { Text("Rehabilitar ${g.money(g.rehabCost(p))}", fontSize = 11.sp) }
            }
        }
    }
    SectionTitle("Riesgo de lesión")
    val risky = c.players.filter { it.injured == 0 && g.injuryRisk(it) >= 1 }.sortedByDescending { g.injuryRisk(it) * 100 + (100 - it.fitness) }.take(8)
    if (risky.isEmpty()) Text("Nadie con riesgo especial.", color = C.Dim)
    for (p in risky) Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("${flagOf(p.nat)} ${p.name}", fontWeight = FontWeight.Bold)
                Text("Forma ${p.fitness}%${if (p.age >= 32) " · ${p.age} años" else ""}${if (p.injCount >= 3) " · ${p.injCount} lesiones" else ""}", color = C.Dim, fontSize = 12.sp)
            }
            Text(if (g.injuryRisk(p) >= 2) "ALTO" else "MEDIO", color = if (g.injuryRisk(p) >= 2) C.Red else C.Gold, fontWeight = FontWeight.Black, fontSize = 13.sp)
        }
    }
}

// ================================================================ VESTUARIO Y CAPITÁN

@Composable
fun LockerPage(vm: GameViewModel, g: Game) {
    val c = g.userClub
    val chem = g.chemistry()
    val cap = g.captain()
    val ev = g.lockerEvent()
    Panel {
        Text("🗣 Vestuario", fontWeight = FontWeight.Black, fontSize = 17.sp)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
            Text("Química", Modifier.width(70.dp), color = C.Dim)
            SmallBar(chem / 100f, if (chem >= 70) C.Accent else if (chem >= 50) C.Gold else C.Red, Modifier.weight(1f))
            Spacer(Modifier.width(8.dp)); Text("$chem", fontWeight = FontWeight.Black)
        }
        val eff = (g.chemistryFactor() - 1.0) * 100
        Text("Efecto en el partido: ${if (eff >= 0) "+" else ""}${"%.1f".format(eff)}%", color = if (eff >= 0) C.Accent else C.Red, fontSize = 13.sp)
        Text("Depende del ánimo del plantel, los líderes, jugadores de una misma nacionalidad y contratos estables.", color = C.Dim, fontSize = 12.sp)
    }
    if (ev != null) {
        SectionTitle("⚠ Pendiente de decidir")
        Panel(color = C.CardHi) {
            Text(ev.text, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            ev.opts.forEachIndexed { i, t ->
                Button(onClick = { vm.doAction { it.resolveLocker(i) } }, modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) { Text(t, fontSize = 13.sp) }
            }
        }
    }
    SectionTitle("Capitán")
    Panel {
        if (cap != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FaceAvatar(cap, Kits.of(c), 52.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("© ${cap.name}", fontWeight = FontWeight.Black)
                    Text("Liderazgo ${g.leadership(cap)} · ánimo ${cap.moral} · ${if (g.captainChosen()) "elegido por ti" else "automático"}", color = C.Dim, fontSize = 12.sp)
                }
            }
        }
        Text("El capitán da un pequeño plus en el campo si juega (más cuanto mayor liderazgo) y ayuda a mediar en las peleas. Si está desanimado, resta.", color = C.Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        if (g.captainChosen()) TextButton(onClick = { g.clearCaptain(); vm.act { } }) { Text("Volver a capitán automático") }
    }
    SectionTitle("Vicecapitán")
    Panel {
        val vc = g.vice()
        if (vc != null) Text("V ${vc.name} · liderazgo ${g.leadership(vc)} · ${if (g.viceChosen()) "elegido por ti" else "automático"}", fontWeight = FontWeight.Bold)
        Text("Toma el brazalete (con la mitad de efecto) cuando el capitán no juega por lesión, sanción o banquillo.", color = C.Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
        if (g.viceChosen()) TextButton(onClick = { g.clearVice(); vm.act { } }) { Text("Volver a vicecapitán automático") }
    }
    SectionTitle("Líderes del plantel")
    for (p in c.players.sortedByDescending { g.leadership(it) }.take(8)) Panel(onClick = { vm.doAction { it.setCaptain(p.id) } }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FaceAvatar(p, Kits.of(c), 40.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("${if (cap?.id == p.id) "© " else ""}${flagOf(p.nat)} ${p.name}", fontWeight = FontWeight.Bold)
                Text("${com.example.misterfc.engine.Spots.primary(p).label} · ${p.ovr} · ${p.age} años · ánimo ${p.moral}", color = C.Dim, fontSize = 12.sp)
            }
            if (cap?.id != p.id) TextButton(onClick = { vm.doAction { it.setVice(p.id) } }) { Text(if (g.vice()?.id == p.id) "V ✓" else "Vice", fontSize = 12.sp) }
            Text("${g.leadership(p)}", fontWeight = FontWeight.Black, fontSize = 18.sp, color = C.Gold)
        }
    }
    Text("Toca a un jugador para nombrarlo capitán, o usa «Vice» para el vicecapitán.", color = C.Dim, fontSize = 12.sp, modifier = Modifier.padding(8.dp))
}

// ================================================================ CLÁUSULAS DE VENTA

@Composable
fun ClausesPanel(vm: GameViewModel, g: Game) {
    val cl = g.saleClauses()
    if (cl.isEmpty()) return
    SectionTitle("Cláusulas de ventas anteriores")
    for (c in cl) {
        val p = g.findPlayer(c.playerId) ?: continue
        Panel {
            Text("${if (c.type == 1) "🔙 Recompra" else "💶 20% de la futura venta"} · ${p.name} (${p.ovr})", fontWeight = FontWeight.Bold)
            Text("En ${g.clubs[c.holderId].name} · vendido por ${g.money(c.saleFee)} · vigente hasta la temporada ${c.untilSeason}", color = C.Dim, fontSize = 12.sp)
            if (c.type == 1) Button(onClick = { vm.doAction { it.exerciseBuyBack(p.id) } }, modifier = Modifier.padding(top = 4.dp)) { Text("Recomprar por ${g.money(g.buyBackPrice(c))}", fontSize = 12.sp) }
        }
    }
}
