@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.misterfc

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import com.example.misterfc.engine.Auction
import com.example.misterfc.engine.Economy
import com.example.misterfc.engine.Formation
import com.example.misterfc.engine.Kits
import com.example.misterfc.engine.Game
import com.example.misterfc.engine.Intensity
import com.example.misterfc.engine.Player
import com.example.misterfc.engine.Pos
import com.example.misterfc.engine.SessionResult
import com.example.misterfc.engine.Sim
import com.example.misterfc.engine.Style
import com.example.misterfc.engine.spots

// ---------------------------------------------------------------- utilidades

fun countdownText(ms: Long): String {
    val m = ms / 60_000L
    return when {
        ms <= 0 -> "terminada"
        m >= 60 -> "${m / 60}h ${m % 60}m"
        else -> "${maxOf(m, 1)} min"
    }
}

@Composable
fun SubHeader(title: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Surface(onClick = onBack, shape = androidx.compose.foundation.shape.CircleShape, color = C.CardHi, border = androidx.compose.foundation.BorderStroke(1.dp, C.Line)) {
            Text("‹", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = C.Accent, modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))
        }
        Spacer(Modifier.width(12.dp))
        Text(title, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = C.Text, fontFamily = Display)
    }
}

@Composable
fun SmallBar(fraction: Float, color: Color, modifier: Modifier = Modifier, height: Int = 6) {
    // la barra "crece" al aparecer y cada vez que cambia
    val shown = remember { androidx.compose.animation.core.Animatable(0f) }
    val target = fraction.coerceIn(0f, 1f)
    LaunchedEffect(target) { shown.animateTo(target, androidx.compose.animation.core.tween(650, easing = androidx.compose.animation.core.FastOutSlowInEasing)) }
    Box(modifier.height(height.dp).clip(RoundedCornerShape(3.dp)).background(C.Line)) {
        Box(Modifier.fillMaxWidth(shown.value.coerceIn(0f, 1f)).fillMaxHeight().background(color))
    }
}

@Composable
fun SkillRadar(values: IntArray, color: Color, modifier: Modifier = Modifier, ghost: IntArray? = null) {
    Canvas(modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = minOf(cx, cy) * 0.9f
        val n = values.size
        fun pt(i: Int, f: Float): Offset {
            val a = (-Math.PI / 2 + 2 * Math.PI * i / n).toFloat()
            return Offset(cx + r * f * kotlin.math.cos(a), cy + r * f * kotlin.math.sin(a))
        }
        for (ring in listOf(0.33f, 0.66f, 1f)) {
            val path = Path()
            for (i in 0 until n) {
                val o = pt(i, ring)
                if (i == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y)
            }
            path.close()
            drawPath(path, C.Line, style = Stroke(width = 2f))
        }
        if (ghost != null && ghost.size == n) {
            val gp = Path()
            for (i in 0 until n) { val o = pt(i, ghost[i] / 100f); if (i == 0) gp.moveTo(o.x, o.y) else gp.lineTo(o.x, o.y) }
            gp.close()
            drawPath(gp, Color.White.copy(alpha = 0.55f), style = Stroke(width = 3f, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(10f, 8f))))
        }
        val poly = Path()
        for (i in 0 until n) {
            val o = pt(i, values[i] / 100f)
            if (i == 0) poly.moveTo(o.x, o.y) else poly.lineTo(o.x, o.y)
        }
        poly.close()
        drawPath(poly, color.copy(alpha = 0.30f))
        drawPath(poly, color, style = Stroke(width = 4f))
    }
}

// ---------------------------------------------------------------- cabecera de plantilla

@Composable
fun SquadHeader(g: Game) {
    val c = g.userClub
    val lines = g.lineStrengths(c)
    Panel {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            HeaderStat("${g.avgXI(c)}", "Media XI")
            HeaderStat(g.money(g.squadValue(c)), "Valor", C.Gold)
            HeaderStat("%.1f".format(g.avgAge(c)), "Edad media")
            HeaderStat("${c.players.size}/30", "Plantilla")
        }
        Spacer(Modifier.height(10.dp))
        Text("Fuerza por líneas", color = C.Dim, fontSize = 12.sp)
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Column(Modifier.weight(1f)) {
                LineBar("ATQ", lines[0], Color(0xFFEF4444))
                Spacer(Modifier.height(6.dp))
                LineBar("DEF", lines[2], Color(0xFF3B82F6))
            }
            Column(Modifier.weight(1f)) {
                LineBar("MED", lines[1], Color(0xFF22C55E))
                Spacer(Modifier.height(6.dp))
                LineBar("POR", lines[3], Color(0xFFF59E0B))
            }
        }
    }
}

@Composable
private fun HeaderStat(v: String, label: String, color: Color = C.Text) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(v, fontSize = 20.sp, fontWeight = FontWeight.Black, color = color)
        Text(label, fontSize = 11.sp, color = C.Dim)
    }
}

@Composable
private fun LineBar(label: String, v: Int, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 12.sp, color = C.Dim, modifier = Modifier.width(34.dp))
        SmallBar(v / 100f, color, Modifier.weight(1f))
        Text("$v", fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(30.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
    }
}

@Composable
fun ShortcutRow(items: List<Pair<String, () -> Unit>>) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        for ((label, act) in items) Surface(onClick = act, shape = RoundedCornerShape(16.dp), color = C.Card) {
            Text(label, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp))
        }
    }
}

// ---------------------------------------------------------------- táctica

@Composable
fun TacticsScreen(vm: GameViewModel, g: Game, onBack: () -> Unit) {
    val c = g.userClub
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(1000) } }
    val locked = g.isLocked(now)
    var pickSlot by remember { mutableIntStateOf(-1) }
    val xi = g.resolveLineup(c)
    val slots = c.formation.slots()
    val spots = c.formation.spots()
    val next = g.nextInfo()
    val ref = g.referee()

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 20.dp)) {
        item { SubHeader("Táctica", onBack) }
        item {
            Panel {
                Text(g.currentSlotLabel(), fontWeight = FontWeight.Bold)
                if (next != null && next.opponentId >= 0)
                    Text("vs ${g.clubs[next.opponentId].name} · ${if (next.home) "Local" else "Visitante"}", color = C.Dim, fontSize = 13.sp)
                Text("Árbitro: ${ref.name} · ${ref.strictness}", color = C.Dim, fontSize = 13.sp)
                Spacer(Modifier.height(6.dp))
                if (g.autoMode && g.nextSlotAt > now) {
                    val left = g.nextSlotAt - now
                    if (locked) Tag("🔒 Alineación cerrada: el partido está por empezar", Color(0x33E5484D), C.Red)
                    else Text("Se cierra 2 min antes del partido (faltan ${countdownText(left)}).", color = C.Dim, fontSize = 12.sp)
                }
            }
        }
        item {
            Panel {
                Text("Charla antes del partido", fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                val opts = listOf(
                    Triple(0, "Ninguna", "Sin efecto"),
                    Triple(1, "Tranquila", "Sube un poco la moral"),
                    Triple(2, "Motivadora", "Moral +2 y algo más de rendimiento"),
                    Triple(3, "Exigente", "Más rendimiento, pero baja la moral de los desanimados")
                )
                for ((id, name, desc) in opts) ChoiceRow(c.talk == id, name, desc, enabled = !locked) { vm.act { it.setTalk(id) } }
            }
        }
        item {
            Panel {
                Text("Prima por partido", fontWeight = FontWeight.Bold)
                Text("Se paga al jugar si hay caja. Sube moral y rendimiento.", color = C.Dim, fontSize = 12.sp)
                Spacer(Modifier.height(6.dp))
                val names = listOf("Ninguna", "Pequeña", "Buena", "Grande")
                val desc = listOf("Sin gasto", "Moral +1", "Moral +3", "Moral +5 y mejor rendimiento")
                for (i in 0..3) ChoiceRow(c.bonus == i, names[i], desc[i] + if (i > 0) " · ${g.money(g.bonusCostFor(i))}" else "", enabled = !locked) {
                    vm.act { it.setBonus(i) }
                }
            }
        }
        item {
            Panel {
                Text("Formación", color = C.Dim, fontSize = 13.sp)
                ChipRow(Formation.values().toList(), c.formation, { it.label }) { f -> if (!locked) vm.act { it.setFormation(f) } }
                Spacer(Modifier.height(8.dp))
                Text("Estilo de juego", color = C.Dim, fontSize = 13.sp)
                ChipRow(Style.values().toList(), c.style, { it.label }) { s -> if (!locked) vm.act { it.setStyle(s) } }
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Cambios automáticos por cansancio")
                    Switch(checked = c.autoSubs, onCheckedChange = { b -> if (!locked) vm.act { it.setAutoSubs(b) } })
                }
            }
        }
        item { SectionTitle("Once inicial"); Text("Toca a un jugador para cambiarlo", color = C.Dim, fontSize = 13.sp, modifier = Modifier.padding(bottom = 6.dp)) }
        item {
            TacticPitch(g, xi, spots, !locked) { i -> pickSlot = i }
            Text("Borde verde: en su posición · amarillo: en una posición secundaria · rojo: fuera de posición o lesionado. El % es lo que rinde en ese puesto.",
                color = C.Dim, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
        }
        item { Spacer(Modifier.height(10.dp)); SetPiecesPanel(vm, g, locked) }
        item { InstructionsPanel(vm, g, xi, locked) }
        item {
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { if (!locked) vm.act { it.resetLineup() } }, modifier = Modifier.weight(1f)) { Text("Automática") }
                Button(onClick = { vm.act { it.resolveLineup(it.userClub) }; vm.toast = "Alineación guardada ✅" }, modifier = Modifier.weight(1f)) {
                    Text("Guardar alineación")
                }
            }
        }
    }

    if (pickSlot >= 0 && pickSlot < slots.size) {
        val slot = slots[pickSlot]
        val spot = spots[pickSlot]
        val cands = c.players.sortedWith(compareBy({ !it.available }, { -Sim.eff(it, slot, it.fitness.toDouble(), spot) }))
        AlertDialog(
            onDismissRequest = { pickSlot = -1 },
            confirmButton = { TextButton(onClick = { pickSlot = -1 }) { Text("Cerrar") } },
            title = { Text("Puesto: ${spot.full}") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    for (p in cands) {
                        val fit = com.example.misterfc.engine.Spots.fit(p, spot)
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                val id = p.id; val s = pickSlot
                                vm.act { it.setLineupSlot(s, id) }; pickSlot = -1
                            }.padding(vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SpotChip(p)
                            Spacer(Modifier.width(10.dp))
                            Text(p.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(if (p.statusTag.isEmpty()) "" else p.statusTag + " ", fontSize = 11.sp, color = C.Red)
                            Text("${(fit * 100).toInt()}%", color = if (fit >= 0.995) C.Accent else if (fit >= 0.955) C.Gold else C.Red, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(6.dp))
                            RatingBadge(p.ovr, 32.dp)
                        }
                    }
                }
            }
        )
    }
}

@Composable
private fun ChoiceRow(selected: Boolean, title: String, desc: String, enabled: Boolean = true, onClick: () -> Unit) {
    Surface(
        onClick = { if (enabled) onClick() }, shape = RoundedCornerShape(14.dp),
        color = if (selected) Color(0xFF173B2D) else C.CardHi,
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold, color = if (enabled) C.Text else C.Dim)
                Text(desc, color = C.Dim, fontSize = 12.sp)
            }
            if (selected) Text("✓", color = C.Accent, fontWeight = FontWeight.Black, fontSize = 18.sp)
        }
    }
}

// ---------------------------------------------------------------- entrenamiento

@Composable
fun TrainingScreen(vm: GameViewModel, g: Game, onBack: () -> Unit) {
    val c = g.userClub
    val day = vm.today()
    var result by remember { mutableStateOf<SessionResult?>(null) }
    val done = g.trainedToday(day)
    val streak = g.currentStreak(day)
    val bx = com.example.misterfc.engine.Events.boostsAt(vm.events, System.currentTimeMillis())
    val players = c.players.sortedByDescending { g.xpExpected(it, day) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 20.dp)) {
        item { SubHeader("Entrenamiento", onBack) }
        item {
            Panel {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("Sesión de hoy", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text(if (done) "Ya entrenaste hoy ✅" else "Una sesión por día", color = C.Dim, fontSize = 13.sp)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("🔥 $streak", fontWeight = FontWeight.Black, fontSize = 22.sp, color = C.Gold)
                        Text("días de racha", color = C.Dim, fontSize = 11.sp)
                    }
                }
                if (bx.trainingXp > 1.0) {
                    Spacer(Modifier.height(8.dp))
                    Tag("⚡ Evento: XP ×${if (bx.trainingXp == Math.floor(bx.trainingXp)) bx.trainingXp.toInt().toString() else "%.1f".format(bx.trainingXp)}", Color(0x33F5B83D), C.Gold)
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (i in Intensity.values()) {
                        val sel = c.intensity == i
                        Surface(
                            onClick = { if (!done) vm.act { it.setTraining(i, c.focus) } },
                            shape = RoundedCornerShape(14.dp), color = if (sel) Color(0xFF173B2D) else C.CardHi,
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(i.label, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = if (sel) C.Accent else C.Text)
                                Text(when (i) { Intensity.LIGHT -> "XP ×0.5\nrecupera forma"; Intensity.NORMAL -> "XP ×1\nligera fatiga"; Intensity.INTENSE -> "XP ×1.7\nfatiga y lesión" },
                                    fontSize = 11.sp, color = C.Dim, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Enfoque (+25% XP a una posición)", color = C.Dim, fontSize = 12.sp)
                ChipRow(listOf<Pos?>(null) + Pos.values().toList(), c.focus, { it?.label ?: "Ninguno" }) { f -> if (!done) vm.act { it.setTraining(c.intensity, f) } }
                val bonus = g.trainingBonusText()
                if (bonus.isNotEmpty()) Text(bonus, color = C.Accent, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                Text("Mejora el Centro de entrenamiento (Más → Instalaciones) para ganar más XP.", color = C.Dim, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { result = vm.trainToday() },
                    enabled = !done, modifier = Modifier.fillMaxWidth().height(50.dp)
                ) { Text(if (done) "Vuelve mañana" else "Entrenar hoy · ${g.sessionPreviewCount()} mejoran", fontWeight = FontWeight.Bold) }
            }
        }
        val res = result
        if (res != null && res.ok) {
            item {
                Panel(color = Color(0xFF173B2D)) {
                    Text(res.message, fontWeight = FontWeight.Bold)
                    val ups = res.gains.filter { it.third }
                    if (ups.isNotEmpty()) Text("⬆ Subieron de media: " + ups.joinToString { it.first.name }, fontSize = 13.sp)
                }
            }
        }
        item { SectionTitle("Plantilla · XP hacia +1 de media") }
        items(players, key = { it.id }) { p ->
            val gain = if (done) p.lastXp else g.xpExpected(p, day).toInt()
            Surface(shape = RoundedCornerShape(16.dp), color = C.Card, modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    RatingBadge(p.ovr, 38.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(p.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                            Spacer(Modifier.width(6.dp)); SpotChip(p)
                        }
                        Spacer(Modifier.height(5.dp))
                        if (p.ovr >= p.pot) Text("Máximo alcanzado", color = C.Dim, fontSize = 12.sp)
                        else Row(verticalAlignment = Alignment.CenterVertically) {
                            SmallBar(p.xp / 100f, C.Accent, Modifier.weight(1f))
                            Spacer(Modifier.width(8.dp))
                            Text("${p.xp}/100", fontSize = 11.sp, color = C.Dim)
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(if (gain > 0) "+$gain XP" else "—", color = if (gain > 0) C.Accent else C.Dim, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
        }
    }
}

// ---------------------------------------------------------------- crear juvenil

@Composable
fun YouthScreen(vm: GameViewModel, g: Game, onBack: () -> Unit) {
    val c = g.userClub
    var pos by remember { mutableStateOf(Pos.MID) }
    var name by remember { mutableStateOf("") }
    var created by remember { mutableStateOf<Player?>(null) }
    val odds = g.youthOdds()
    val typ = g.youthTypical()
    val cost = g.youthCost()
    val n = g.youthCreatedThisSeason()

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 20.dp)) {
        item { SubHeader("Crear juvenil", onBack) }
        item {
            Panel {
                Text("Ojeo de cantera · academia nivel ${c.youthLevel}", color = C.Dim, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${typ.first}–${typ.last}", fontSize = 28.sp, fontWeight = FontWeight.Black)
                        Text("Potencial típico", color = C.Dim, fontSize = 12.sp)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${"%.0f".format(g.youthJewelProb() * 100)}%", fontSize = 28.sp, fontWeight = FontWeight.Black, color = C.Gold)
                        Text("Prob. de joya (80+)", color = C.Dim, fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("Probabilidades de potencial", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(Modifier.height(4.dp))
                for ((r, p) in odds) Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${r.first}-${r.last}", fontSize = 12.sp, color = C.Dim, modifier = Modifier.width(52.dp))
                    SmallBar((p * 2.2).toFloat(), if (r.first >= 80) C.Gold else C.Accent, Modifier.weight(1f))
                    Text("${"%.1f".format(p * 100)}%", fontSize = 12.sp, modifier = Modifier.width(52.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                }
                Text("Sube el nivel de la Cantera (Más → Instalaciones) para mejorar estas cifras.", fontSize = 11.sp, color = C.Dim, modifier = Modifier.padding(top = 6.dp))
            }
        }
        item {
            Panel {
                Text("Posición natural", color = C.Dim, fontSize = 13.sp)
                ChipRow(Pos.values().toList(), pos, { it.label }) { pos = it }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(name, { name = it.take(24) }, label = { Text("Nombre (opcional)") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp))
                Text("Si lo dejas vacío, se genera uno. Mejor que no uses nombres de futbolistas reales.", color = C.Dim, fontSize = 11.sp,
                    modifier = Modifier.padding(top = 4.dp))
                Spacer(Modifier.height(8.dp))
                KeyValue("Juveniles creados esta temporada", "$n/${g.youthMaxPerSeason()}")
                KeyValue("Plazas de cantera", "${g.academy().size}/${g.academyCap()}")
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { val r = vm.createYouth(pos, name); if (r != null && r.ok) { created = r.player; name = "" } },
                    enabled = n < g.youthMaxPerSeason(), modifier = Modifier.fillMaxWidth().height(50.dp)
                ) { Text("Crear juvenil · " + (if (cost == 0) "gratis" else g.money(cost)), fontWeight = FontWeight.Bold) }
            }
        }
        val cr = created
        if (cr != null) item {
            Panel(color = Color(0xFF173B2D)) {
                Text("¡Nuevo juvenil!", fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                    RatingBadge(cr.ovr, 44.dp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(cr.name, fontWeight = FontWeight.Bold)
                        Text("${com.example.misterfc.engine.Spots.primary(cr).label} · ${cr.age} años · pot ${cr.pot}", color = C.Dim, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- ficha de jugador

@Composable
fun PlayerSheet(vm: GameViewModel, g: Game, id: Int, onClose: () -> Unit) {
    val p = g.userClub.players.firstOrNull { it.id == id }
    if (p == null) { onClose(); return }
    var confirm by remember { mutableStateOf("") }
    val value = Economy.value(p)
    val sk = g.skills(p)
    val skn = g.skillNames(p)
    val promisedNow = p.role != 0 && p.roleSeason == g.season
    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = { TextButton(onClick = onClose) { Text("Cerrar") } },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(86.dp)) {
                    Box(Modifier.align(Alignment.BottomStart).size(76.dp).clip(androidx.compose.foundation.shape.CircleShape)
                        .border(3.dp, posColor(p.pos), androidx.compose.foundation.shape.CircleShape)) { FaceAvatar(p, Kits.of(g.userClub), 76.dp) }
                    Box(Modifier.align(Alignment.TopEnd).size(36.dp).clip(androidx.compose.foundation.shape.CircleShape).background(ratingColor(p.ovr))
                        .border(2.dp, C.Card, androidx.compose.foundation.shape.CircleShape), contentAlignment = Alignment.Center) {
                        Text("${p.ovr}", color = Color.White, fontWeight = FontWeight.Black, fontSize = 16.sp)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("${if (p.number > 0) "#${p.number} " else ""}${p.name}", fontSize = 26.sp, fontFamily = Display, fontWeight = FontWeight.ExtraBold, maxLines = 2, lineHeight = 28.sp)
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                        SpotChip(p); Spacer(Modifier.width(8.dp)); Text("${flagOf(p.nat)} ${p.age} años · POT ${p.pot}", color = C.Dim, fontSize = 13.sp)
                    }
                }
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                g.traitName(p)?.let { tn ->
                    Text("⭐ Rasgo: $tn", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = C.Gold)
                    Text(g.traitInfo(p), color = C.Dim, fontSize = 12.sp, modifier = Modifier.padding(bottom = 6.dp))
                }
                run {
                    val prim = com.example.misterfc.engine.Spots.primary(p)
                    val alts = com.example.misterfc.engine.Spots.alts(p)
                    Text("Posición: ${prim.full} (${prim.label})", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    if (alts.isNotEmpty()) Text(
                        "También juega de: " + alts.joinToString(", ") { "${it.label} ${(com.example.misterfc.engine.Spots.fit(p, it) * 100).toInt()}%" },
                        color = C.Dim, fontSize = 12.sp, modifier = Modifier.padding(bottom = 6.dp)
                    ) else Text("Solo juega en su posición.", color = C.Dim, fontSize = 12.sp, modifier = Modifier.padding(bottom = 6.dp))
                }
                if (p.pos != com.example.misterfc.engine.Pos.GK) run {
                    val learnSp = com.example.misterfc.engine.Spot.values().getOrNull(p.learnSpot - 1)
                    Text("📚 Aprender posición (${g.learningPlayers().size}/${g.learnLimit()} aprendices)", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    if (learnSp != null) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                            SmallBar(p.learnProg / 100f, C.Accent, Modifier.weight(1f), 8)
                            Spacer(Modifier.width(8.dp))
                            Text("${learnSp.full} ${p.learnProg}%", fontSize = 12.sp, color = C.Dim)
                        }
                        Text("Faltan ~${g.learnWeeksEstimate(p)} semanas." + if (p.injured > 0) " (parado por lesión)" else "", color = C.Dim, fontSize = 12.sp)
                        TextButton(onClick = { vm.doAction { it.cancelLearning(p.id) } }) { Text("Cancelar aprendizaje", color = C.Red) }
                    } else {
                        val opts = g.learnOptions(p)
                        if (opts.isEmpty()) Text("Ya domina todas las posiciones que puede aprender.", color = C.Dim, fontSize = 12.sp)
                        else {
                            Text("Cuesta ${g.money(g.learnCost(p))} · ~${g.learnWeeksEstimate(p)} semanas. Toca una posición:", color = C.Dim, fontSize = 12.sp)
                            Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                for (sp in opts) Box(
                                    Modifier.clip(RoundedCornerShape(10.dp)).background(C.CardHi)
                                        .clickable { vm.doAction { it.startLearning(p.id, sp.ordinal) } }
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                ) { Text(sp.label, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Tag("★ ${g.specialty(p)}", Color(0x33F5B83D), C.Gold)
                    if (p.awards > 0) { Spacer(Modifier.width(8.dp)); Tag("🏅 ${p.awards} premio${if (p.awards > 1) "s" else ""}", Color(0x33F5B83D), C.Gold) }
                    if (p.caps > 0) { Spacer(Modifier.width(8.dp)); Tag("🎖 ${p.caps} part. con ${com.example.misterfc.engine.Countries.get(p.nat)?.name ?: "su selección"}", C.CardHi, C.Text) }
                }
                Spacer(Modifier.height(10.dp))
                KeyValue("Media / potencial", "${p.ovr} / ${p.pot}")
                if (p.ovr >= p.pot) Text("Ha alcanzado su techo", color = C.Dim, fontSize = 12.sp)
                else {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                        SmallBar(p.xp / 100f, C.Accent, Modifier.weight(1f), 8)
                        Spacer(Modifier.width(8.dp))
                        Text("${p.xp}/100 XP · faltan ${g.xpToNext(p)}", fontSize = 12.sp, color = C.Dim)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("Condición", color = C.Dim, fontSize = 12.sp)
                FitnessBar(p.fitness)
                Spacer(Modifier.height(4.dp))
                Text("Moral", color = C.Dim, fontSize = 12.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SmallBar(p.moral / 100f, if (p.moral >= 60) C.Accent else if (p.moral >= 40) C.Gold else C.Red, Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp)); Text("${p.moral}", fontSize = 12.sp)
                }
                Spacer(Modifier.height(6.dp))
                KeyValue("Contrato", "${p.contract} temporada(s) · ${g.money(p.wage)}/sem")
                KeyValue("Valor", g.money(value))
                KeyValue("Goles / asist. / partidos", "${p.goals} / ${p.assists} / ${p.apps}")
                if (p.injured > 0) Tag("🩹 ${g.injuryName(p)} · ${p.injured} sem.", Color(0x33E5484D), C.Red)
                if (p.listedPrice > 0) KeyValue("En venta por", g.money(p.listedPrice), true)

                SectionTitle("Promesa de rol")
                ChipRow(listOf(0, 1, 2), p.role, { when (it) { 1 -> "Titular"; 2 -> "Rotación"; else -> "Sin promesa" } }) { r ->
                    vm.doAction { it.promiseRole(id, r) }
                }
                Text(if (promisedNow) "Solo puedes cambiarla la próxima temporada. Si no cumples, baja su moral."
                else "Una promesa por temporada. Un titular al que no pones se enfada.", color = C.Dim, fontSize = 11.sp)

                SectionTitle("Habilidades")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SkillRadar(sk, posColor(p.pos), Modifier.size(140.dp), ghost = IntArray(sk.size) { i -> (sk[i] + (p.pot - p.ovr)).coerceAtMost(99) })
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        for (i in sk.indices) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(skn[i], color = C.Dim, fontSize = 12.sp)
                            Text("${sk[i]}", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }

                Text("Contorno punteado = potencial (${p.pot}).", color = C.Dim, fontSize = 11.sp)
                SectionTitle("Trayectoria")
                CareerPanel(g, p)

                SectionTitle("Cláusula de rescisión")
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(g.money(g.clauseOf(p)), fontWeight = FontWeight.Bold, color = C.Gold)
                    Row {
                        OutlinedButton(onClick = { vm.act { it.setClause(id, (g.clauseOf(p) * 0.8).toInt()) } }) { Text("−") }
                        HSpace()
                        OutlinedButton(onClick = { vm.act { it.setClause(id, (g.clauseOf(p) * 1.25).toInt()) } }) { Text("+") }
                    }
                }
                Text("Si alguien la paga, el jugador se va sin negociar. Súbela para protegerlo.", color = C.Dim, fontSize = 11.sp)

                Spacer(Modifier.height(10.dp))
                if (p.wantsOut) {
                    Text("😠 ${p.name} ha pedido salir del club.", color = C.Red, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    OutlinedButton(onClick = { vm.doAction { it.persuade(id) } }, modifier = Modifier.fillMaxWidth()) { Text("Convencerlo con primas (${g.money(g.persuadeCost(p))})") }
                }
                if (p.contract <= 2) OutlinedButton(onClick = { confirm = "negotiate" }, modifier = Modifier.fillMaxWidth()) { Text("Negociar renovación") }
                OutlinedButton(onClick = {
                    vm.act { if (p.listedPrice > 0) it.listPlayer(id, 0) else it.listPlayer(id, (value * 1.1).toInt()) }
                    onClose()
                }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (p.listedPrice > 0) "Quitar de transferibles" else "Poner en venta (${g.money((value * 1.1).toInt())})")
                }
                OutlinedButton(onClick = { confirm = "sell" }, modifier = Modifier.fillMaxWidth()) {
                    Text("Vender YA por ${g.money(g.sellNowValue(p))}")
                }
                OutlinedButton(onClick = { confirm = "release" }, modifier = Modifier.fillMaxWidth()) {
                    Text("Ceder gratis (indemnización ${g.money(g.releaseCost(p))})")
                }
            }
        }
    )
    if (confirm == "negotiate") NegotiationDialog(vm, g, id) { confirm = ""; onClose() }
    if (confirm == "sell") ConfirmDialog("Vender a ${p.name}", "Se vende al mercado por ${g.money(g.sellNowValue(p))}.", "Vender",
        { vm.doAction { it.sellNow(id) } }, { confirm = ""; onClose() })
    if (confirm == "release") ConfirmDialog("Ceder a ${p.name}", "Pagas ${g.money(g.releaseCost(p))} y queda libre.", "Ceder",
        { vm.doAction { it.release(id) } }, { confirm = ""; onClose() })
}

// ---------------------------------------------------------------- subastas

@Composable
fun AuctionCard(vm: GameViewModel, g: Game, a: Auction, now: Long, onBid: () -> Unit) {
    val p = g.auctionPlayer(a) ?: return
    val mine = a.bidderId == g.userClubId
    val seller = g.clubs.getOrNull(a.sellerId)
    MarketPlayerCard(
        vm, g, p, seller?.name ?: "", if (seller != null) com.example.misterfc.engine.Kits.of(seller) else com.example.misterfc.engine.Kits.of(g.userClub),
        g.money(a.bid), (if (a.bidderId < 0) "salida" else "puja actual") + " · cierra en ${countdownText(a.endsAt - now)}",
        bg = if (a.gem) Color(0xFF241F10) else C.Card,
        extra = {
            if (a.gem) Text("💎 JOYA ÚNICA", color = C.Gold, fontWeight = FontWeight.Bold, fontSize = 11.sp)
            else if (g.isProdigy(p)) Text("🌟 PRODIGIO", color = Color(0xFFB388FF), fontWeight = FontWeight.Bold, fontSize = 11.sp)
            else if (g.isPromising(p)) Text("🌱 PROMESA", color = C.Accent, fontWeight = FontWeight.Bold, fontSize = 11.sp)
            Text("Valor ${g.money(Economy.value(p))}", color = C.Dim, fontSize = 11.sp)
            if (mine) Text("Vas ganando", color = C.Accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            else if (a.outbid) Text("Te superaron", color = C.Red, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
    ) {
        CardButton(if (mine) "Subir" else "Pujar", C.Accent, onBid)
    }
}

@Composable
fun BidDialog(vm: GameViewModel, g: Game, a: Auction, onClose: () -> Unit) {
    val p = g.auctionPlayer(a)
    if (p == null) { onClose(); return }
    var text by remember { mutableStateOf((g.minNextBid(a).toLong() * com.example.misterfc.engine.Economy.UNIT).toString()) }
    var msg by remember { mutableStateOf("") }
    val free = g.userClub.money - g.blockedMoney() + (if (a.bidderId == g.userClubId) a.bid else 0)
    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = {
            Button(onClick = {
                val r = vm.doAction { it.placeBid(a.id, ((text.toLongOrNull() ?: 0L) / com.example.misterfc.engine.Economy.UNIT).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()) }
                if (r != null) { if (r.accepted) onClose() else msg = r.message }
            }) { Text("Pujar") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancelar") } },
        title = { Text(p.name) },
        text = {
            Column {
                Text("${com.example.misterfc.engine.Spots.primary(p).label} · ${p.age} años · nivel ${p.ovr}")
                Text("Puja actual: ${g.money(a.bid)} · mínima ${g.money(g.minNextBid(a))}", color = C.Dim)
                Text("Dinero libre: ${g.money(free)}", color = C.Dim)
                if (!g.isScouted(p)) OutlinedButton(onClick = { vm.doAction { it.scout(p.id) } }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                    Text("🔍 Ojear potencial real (${g.money(g.scoutCost())})")
                }
                OutlinedTextField(text, { text = it.filter(Char::isDigit) }, label = { Text("Tu puja (€)") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                Text("El dinero se bloquea mientras vas ganando. Si te superan, se libera.", color = C.Dim, fontSize = 11.sp,
                    modifier = Modifier.padding(top = 4.dp))
                if (msg.isNotEmpty()) Text(msg, color = C.Red, modifier = Modifier.padding(top = 6.dp))
            }
        }
    )
}

/** Bandera (emoji) según el id de país del jugador. */
fun flagOf(nat: Int): String = com.example.misterfc.engine.Countries.flag(nat)
