package com.example.misterfc

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.misterfc.engine.Countries
import com.example.misterfc.engine.Economy
import com.example.misterfc.engine.Game
import com.example.misterfc.engine.Kits
import com.example.misterfc.engine.Club
import com.example.misterfc.engine.Player

// ================================================================ ÁRBOL DEL TÉCNICO

@Composable
fun SkillsPage(vm: GameViewModel, g: Game) {
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🧠", fontSize = 34.sp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("DT ${g.managerName}", fontWeight = FontWeight.Black, fontSize = 17.sp)
                Text("Ganas experiencia de técnico con victorias, trofeos, objetivos y premios. Cada 100 XP = 1 punto.", color = C.Dim, fontSize = 12.sp)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("${g.skillPoints()}", fontFamily = Display, fontWeight = FontWeight.Black, fontSize = 30.sp, color = C.Gold)
                Text("puntos", color = C.Dim, fontSize = 11.sp)
            }
        }
        Spacer(Modifier.height(8.dp))
        SmallBar(1f - g.skillXpToNext() / 100f, C.Accent)
        Text("Faltan ${g.skillXpToNext()} XP para el próximo punto", color = C.Dim, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
    }
    for ((i, s) in Game.SKILLS.withIndex()) {
        val lv = g.skillLevel(i)
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(C.CardHi), contentAlignment = Alignment.Center) { Text(s.icon, fontSize = 24.sp) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(s.name, fontWeight = FontWeight.Black, fontSize = 16.sp)
                    Text(s.desc, color = C.Dim, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                for (n in 1..5) Box(Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(4.dp)).background(if (n <= lv) C.Accent else C.Line))
            }
            Text("Nivel $lv de 5 · ${s.perLevel}", color = C.Dim, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
            Spacer(Modifier.height(6.dp))
            if (g.skillMaxed(i)) Text("✔ Al máximo", color = C.Gold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            else Button(onClick = { vm.doAction { it.upgradeSkill(i) } }, enabled = g.skillPoints() >= g.skillCost(i), modifier = Modifier.fillMaxWidth()) {
                Text("Mejorar · ${g.skillCost(i)} punto${if (g.skillCost(i) > 1) "s" else ""}", fontWeight = FontWeight.Bold)
            }
        }
    }
}

// ================================================================ ESTADÍSTICAS Y COMPARADOR

@Composable
private fun StatBar(label: String, v: Double, max: Double, text: String, color: Color = C.Accent) {
    Column(Modifier.padding(vertical = 5.dp)) {
        Row { Text(label, color = C.Dim, fontSize = 12.sp, modifier = Modifier.weight(1f)); Text(text, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
        SmallBar((v / max).toFloat(), color)
    }
}

@Composable
fun StatsPage(g: Game) {
    var sub by rememberSaveable { mutableStateOf(0) }
    ChipRow(listOf(0, 1), sub, { if (it == 0) "Mi equipo" else "Comparar jugadores" }) { sub = it }
    Spacer(Modifier.height(8.dp))
    if (sub == 1) { ComparePage(g); return }
    var last by rememberSaveable { mutableStateOf(10) }
    var side by rememberSaveable { mutableStateOf(-1) }
    ChipRow(listOf(5, 10, 20), last, { "Últimos $it" }) { last = it }
    Spacer(Modifier.height(4.dp))
    ChipRow(listOf(-1, 1, 0), side, { when (it) { 1 -> "En casa"; 0 -> "Fuera"; else -> "Todos" } }) { side = it }
    val s = g.teamStats(last, side)
    if (s == null) { Text("Aún no hay partidos registrados. Juega unos cuantos y vuelve.", color = C.Dim, modifier = Modifier.padding(12.dp)); return }
    Panel {
        Text("${s.matches} partidos", fontWeight = FontWeight.Black, fontSize = 16.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 6.dp)) {
            Tag("${s.w} G", Color(0x332EE59D), C.Accent); Tag("${s.d} E", Color(0x33F5B83D), C.Gold); Tag("${s.l} P", Color(0x33FF5D6C), C.Red)
            Tag("${s.cleanSheets} porterías a cero", C.CardHi, C.Dim)
        }
        fun f(x: Double) = "%.1f".format(x)
        StatBar("Goles a favor por partido", s.gf, 4.0, f(s.gf))
        StatBar("Goles en contra por partido", s.ga, 4.0, f(s.ga), C.Red)
        StatBar("Tiros a favor", s.shotsFor, 25.0, f(s.shotsFor), C.Blue)
        StatBar("Tiros en contra", s.shotsAg, 25.0, f(s.shotsAg), C.Red)
        StatBar("Posesión", s.poss, 100.0, "${s.poss.toInt()}%", C.Gold)
        StatBar("Acierto de cara a gol (goles por tiro)", s.conversion, 40.0, "${f(s.conversion)}%")
    }
    Text("Se guardan tus últimos 40 partidos (liga, copa y torneos).", color = C.Dim, fontSize = 11.sp, modifier = Modifier.padding(8.dp))
}

@Composable
private fun PlayerPick(players: List<Player>, sel: Int, onPick: (Int) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (p in players) {
            val on = p.id == sel
            Box(Modifier.clip(RoundedCornerShape(12.dp)).background(if (on) C.Accent else C.CardHi).clickable { onPick(p.id) }.padding(horizontal = 10.dp, vertical = 7.dp)) {
                Text("${p.pos.label} ${p.name.substringAfterLast(' ')} ${p.ovr}", color = if (on) C.Bg else C.Text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun CmpRow(label: String, a: Double, b: Double, ta: String, tb: String, higherBetter: Boolean = true) {
    val mx = maxOf(a, b, 1.0)
    val aw = if (higherBetter) a >= b else a <= b; val bw = if (higherBetter) b >= a else b <= a
    Column(Modifier.padding(vertical = 5.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(ta, fontWeight = FontWeight.Black, color = if (aw && a != b) C.Accent else C.Text, modifier = Modifier.width(70.dp))
            Text(label, color = C.Dim, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            Text(tb, fontWeight = FontWeight.Black, color = if (bw && a != b) C.Accent else C.Text, textAlign = TextAlign.End, modifier = Modifier.width(70.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(C.Line), contentAlignment = Alignment.CenterEnd) {
                Box(Modifier.fillMaxWidth((a / mx).toFloat().coerceIn(0.02f, 1f)).height(6.dp).background(if (aw) C.Accent else C.Dim))
            }
            Box(Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(C.Line)) {
                Box(Modifier.fillMaxWidth((b / mx).toFloat().coerceIn(0.02f, 1f)).height(6.dp).background(if (bw) C.Accent else C.Dim))
            }
        }
    }
}

@Composable
private fun ComparePage(g: Game) {
    val ps = g.userClub.players.sortedByDescending { it.ovr }
    if (ps.size < 2) return
    var ia by rememberSaveable { mutableStateOf(ps[0].id) }
    var ib by rememberSaveable { mutableStateOf(ps[1].id) }
    val a = ps.firstOrNull { it.id == ia } ?: ps[0]
    val b = ps.firstOrNull { it.id == ib } ?: ps[1]
    val kit = remember { Kits.of(g.userClub) }
    Text("Jugador A", color = C.Dim, fontSize = 12.sp); PlayerPick(ps, a.id) { ia = it }
    Spacer(Modifier.height(6.dp))
    Text("Jugador B", color = C.Dim, fontSize = 12.sp); PlayerPick(ps, b.id) { ib = it }
    Spacer(Modifier.height(10.dp))
    Panel {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                FaceAvatar(a, kit, 64.dp); Text(a.name, fontWeight = FontWeight.Black, fontSize = 14.sp, textAlign = TextAlign.Center); Text("${Countries.flag(a.nat)} ${a.pos.label} · ${a.age} años", color = C.Dim, fontSize = 11.sp)
            }
            Text("VS", fontFamily = Display, fontWeight = FontWeight.Black, color = C.Gold, fontSize = 20.sp, modifier = Modifier.padding(horizontal = 8.dp))
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                FaceAvatar(b, kit, 64.dp); Text(b.name, fontWeight = FontWeight.Black, fontSize = 14.sp, textAlign = TextAlign.Center); Text("${Countries.flag(b.nat)} ${b.pos.label} · ${b.age} años", color = C.Dim, fontSize = 11.sp)
            }
        }
        Spacer(Modifier.height(8.dp))
        CmpRow("Media", a.ovr.toDouble(), b.ovr.toDouble(), "${a.ovr}", "${b.ovr}")
        CmpRow("Potencial", a.pot.toDouble(), b.pot.toDouble(), "${a.pot}", "${b.pot}")
        CmpRow("Edad (menor es mejor)", a.age.toDouble(), b.age.toDouble(), "${a.age}", "${b.age}", higherBetter = false)
        CmpRow("Partidos", a.apps.toDouble(), b.apps.toDouble(), "${a.apps}", "${b.apps}")
        CmpRow("Goles", a.goals.toDouble(), b.goals.toDouble(), "${a.goals}", "${b.goals}")
        CmpRow("Asistencias", a.assists.toDouble(), b.assists.toDouble(), "${a.assists}", "${b.assists}")
        CmpRow("Valor", Economy.value(a).toDouble(), Economy.value(b).toDouble(), g.money(Economy.value(a)), g.money(Economy.value(b)))
        CmpRow("Sueldo semanal (menor es mejor)", a.wage.toDouble(), b.wage.toDouble(), g.money(a.wage), g.money(b.wage), higherBetter = false)
        CmpRow("Contrato (años)", a.contract.toDouble(), b.contract.toDouble(), "${a.contract}", "${b.contract}")
    }
}

// ================================================================ GIRA DE PRETEMPORADA

@Composable
fun PreseasonPage(vm: GameViewModel, g: Game) {
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🌍", fontSize = 34.sp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Gira de pretemporada", fontWeight = FontWeight.Black, fontSize = 17.sp)
                Text("Antes del primer partido de la temporada puedes viajar y jugar 3 amistosos. Ganan moral y minutos de juego, y si salen bien tu equipo llega afinado a los primeros partidos. Hay riesgo de lesiones leves y la taquilla cubre parte del viaje.", color = C.Dim, fontSize = 12.sp)
            }
        }
    }
    if (g.preseasonAvailable()) {
        SectionTitle("Elige destino")
        for ((i, o) in g.preseasonOptions().withIndex()) {
            val ctry = Countries.get(o.nat)
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(Countries.flag(o.nat), fontSize = 32.sp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(ctry?.name ?: "", fontWeight = FontWeight.Black, fontSize = 16.sp)
                        Text("${o.label} · coste ${g.money(o.cost)}", color = C.Dim, fontSize = 12.sp)
                    }
                    Button(onClick = { vm.doAction { it.playPreseason(i) } }) { Text("Viajar", fontWeight = FontWeight.Bold) }
                }
            }
        }
    } else {
        Text("La gira de esta temporada ya se hizo o la temporada ya empezó. Vuelve antes del primer partido de la próxima.", color = C.Dim, fontSize = 13.sp, modifier = Modifier.padding(12.dp))
    }
    val log = g.preseasonLog()
    if (log.isNotEmpty()) {
        SectionTitle("Última gira")
        Panel { for (l in log) Text(l, fontSize = 13.sp, modifier = Modifier.padding(vertical = 3.dp)) }
        if (g.preseasonSharp() > 0) Text("⚡ Afinado: +0,6% de rendimiento en tus próximos ${g.preseasonSharp()} partidos.", color = C.Accent, fontSize = 12.sp, modifier = Modifier.padding(8.dp))
    }
}

// ================================================================ ESTADIO DIBUJADO

@Composable
fun StadiumView(c: Club, g: Game) {
    val k = remember(c.kitPattern, c.kitC1, c.kitC2, c.id) { Kits.of(c) }
    val att = g.attendance(c)
    val fill = (att.toFloat() / c.capacity.coerceAtLeast(1)).coerceIn(0.05f, 1f)
    val rings = c.stadiumLevel.coerceIn(1, 5)
    Box(Modifier.fillMaxWidth().height(210.dp).clip(RoundedCornerShape(22.dp)).border(1.dp, C.Line, RoundedCornerShape(22.dp))) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width; val h = size.height
            drawRect(Brush.verticalGradient(listOf(Color(0xFF070B14), Color(0xFF12385A))))
            val pad = 16.dp.toPx()
            val ringW = (minOf(w, h) * 0.065f)
            val c1 = Color(k.c1); val c2 = Color(k.c2)
            // gradas: anillos de fuera hacia dentro
            for (i in 0 until rings) {
                val ins = pad + i * ringW
                drawRoundRect(if (i % 2 == 0) Color(0xFF1B2538) else Color(0xFF243049), Offset(ins, ins), Size(w - 2 * ins, h - 2 * ins), CornerRadius(16.dp.toPx()))
            }
            val pIns = pad + rings * ringW + 6.dp.toPx()
            drawRoundRect(Color(0xFF1E7A3C), Offset(pIns, pIns), Size(w - 2 * pIns, h - 2 * pIns), CornerRadius(6.dp.toPx()))
            // franjas del césped y líneas
            val stripes = 8
            for (s in 0 until stripes step 2) drawRect(Color(0x1AFFFFFF), Offset(pIns + (w - 2 * pIns) / stripes * s, pIns), Size((w - 2 * pIns) / stripes, h - 2 * pIns))
            val line = Color(0xAAFFFFFF)
            drawRect(line, Offset(pIns + 4.dp.toPx(), pIns + 4.dp.toPx()), Size(w - 2 * pIns - 8.dp.toPx(), h - 2 * pIns - 8.dp.toPx()), style = Stroke(1.5f.dp.toPx()))
            drawLine(line, Offset(w / 2, pIns + 4.dp.toPx()), Offset(w / 2, h - pIns - 4.dp.toPx()), 1.5f.dp.toPx())
            drawCircle(line, radius = (h - 2 * pIns) * 0.18f, center = Offset(w / 2, h / 2), style = Stroke(1.5f.dp.toPx()))
            // público
            val rnd = java.util.Random(c.id * 31L + 7)
            val step = 6.dp.toPx()
            var y = pad + 3.dp.toPx()
            while (y < h - pad) {
                var x = pad + 3.dp.toPx()
                while (x < w - pad) {
                    val d = minOf(x - pad, w - pad - x, y - pad, h - pad - y)
                    val ring = (d / ringW).toInt()
                    if (ring < rings && rnd.nextFloat() < fill) {
                        val col = when (rnd.nextInt(5)) { 0, 1 -> c1; 2 -> c2; 3 -> Color.White; else -> Color(0xFFB8C4DD) }
                        drawCircle(col, radius = 1.9f.dp.toPx(), center = Offset(x, y))
                    }
                    x += step
                }
                y += step
            }
            // focos
            for (p in listOf(Offset(pad / 2, pad / 2), Offset(w - pad / 2, pad / 2), Offset(pad / 2, h - pad / 2), Offset(w - pad / 2, h - pad / 2))) {
                drawCircle(Color(0x33FFF3B0), radius = 12.dp.toPx(), center = p)
                drawCircle(Color(0xFFFFF3B0), radius = 3.5f.dp.toPx(), center = p)
            }
        }
        Row(Modifier.align(Alignment.BottomStart).padding(10.dp)) {
            Tag("Nivel ${c.stadiumLevel}", Color(0xCC0A0F1C), C.Gold)
            Spacer(Modifier.width(6.dp))
            Tag("${(fill * 100).toInt()}% lleno", Color(0xCC0A0F1C), C.Accent)
        }
    }
}
