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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.misterfc.engine.Game
import com.example.misterfc.engine.Player

// ---------------------------------------------------------------- misiones, racha y cofre (Inicio)

@Composable
fun MissionsPanel(vm: GameViewModel, g: Game) {
    val day = vm.today()
    val ms = g.missions()
    val daily = ms.filter { !it.weekly }
    val weekly = ms.filter { it.weekly }
    val streakNext = g.streakAfterClaim(day)
    val canDaily = g.dailyClaimable(day)

    SectionTitle("Racha diaria")
    Panel {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("🔥 Día ${if (canDaily) streakNext else g.loginStreak} de 7", fontWeight = FontWeight.Bold)
                Text(if (canDaily) "Premio de hoy: ${g.money(g.dailyReward(streakNext))}" else "Hoy ya lo reclamaste. Vuelve mañana.", color = C.Dim, fontSize = 12.sp)
            }
            Button(onClick = { vm.doAction { it.claimDaily(day) } }, enabled = canDaily) { Text("Reclamar") }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            val cur = if (canDaily) streakNext else g.loginStreak
            for (i in 1..7) {
                val done = i < cur || (i == cur && !canDaily)
                val now = i == cur && canDaily
                Box(
                    Modifier.size(38.dp).clip(androidx.compose.foundation.shape.CircleShape)
                        .background(if (done) Color(0xFF173B2D) else if (now) C.Gold.copy(alpha = 0.25f) else C.CardHi),
                    contentAlignment = Alignment.Center
                ) { Text(if (done) "✓" else "+${g.dailyMultipliers[i - 1].let { if (it == Math.floor(it)) it.toInt().toString() else it.toString() }}×", fontSize = 11.sp,
                    color = if (done) C.Accent else if (now) C.Gold else C.Dim, fontWeight = FontWeight.Bold) }
            }
        }
    }

    SectionTitle("Misiones de hoy")
    Panel {
        for (m in daily) MissionRow(vm, g, m)
    }
    Panel {
        Text("Cofre del día", fontWeight = FontWeight.Bold)
        Text("Reclama 3 misiones hoy y ábrelo.", color = C.Dim, fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        SmallBar(g.chestProgress() / 3f, C.Gold, Modifier.fillMaxWidth(), 8)
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("${g.chestProgress()}/3", color = C.Dim)
            Button(onClick = { vm.doAction { it.openChest() } }, enabled = g.canOpenChest()) {
                Text(if (g.chestOpened()) "Abierto ✓" else "Abrir cofre")
            }
        }
    }
    SectionTitle("Misiones de la semana · ${g.weekDaysLeft()} día(s)")
    Panel {
        for (m in weekly) MissionRow(vm, g, m)
    }
}

@Composable
private fun MissionRow(vm: GameViewModel, g: Game, m: com.example.misterfc.engine.Mission) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(26.dp).clip(androidx.compose.foundation.shape.CircleShape)
            .background(if (m.claimed || m.done) Color(0xFF173B2D) else C.CardHi), contentAlignment = Alignment.Center) {
            if (m.claimed || m.done) Text("✓", color = C.Accent, fontWeight = FontWeight.Black, fontSize = 14.sp)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(m.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            if (m.target > 1) Text("${minOf(m.progress, m.target)}/${m.target}", color = C.Dim, fontSize = 12.sp)
        }
        if (m.claimed) Text("Listo", color = C.Dim, fontSize = 12.sp)
        else if (m.done) Button(onClick = { vm.doAction { it.claimMission(m.id) } }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
            Text("+${g.money(m.reward)}", fontSize = 12.sp)
        } else Text("+${g.money(m.reward)}", color = C.Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

// ---------------------------------------------------------------- ojeadores

@Composable
fun ScoutScreen(vm: GameViewModel, g: Game, onBack: () -> Unit) {
    val c = g.userClub
    val day = vm.today()
    val done = g.lastScoutDay == day
    val finds = g.recentFinds()
    var offerFor by remember { mutableIntStateOf(-1) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 20.dp)) {
        item { SubHeader("Ojeadores", onBack) }
        item {
            Panel {
                Text("Red de ojeadores · nivel ${c.scoutLevel}", fontWeight = FontWeight.Bold)
                Text("Cada día descubren ${1 + c.scoutLevel} jóvenes con potencial y revelan su potencial real. Los añaden a Favoritos.", color = C.Dim, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                KeyValue("Jugadores ojeados", "${g.scoutedCount()}")
                KeyValue("Ojeo individual", g.money(g.scoutCost()))
                Spacer(Modifier.height(8.dp))
                Button(onClick = { vm.doAction { it.dailyScout(day) } }, enabled = !done, modifier = Modifier.fillMaxWidth().height(50.dp)) {
                    Text(if (done) "Vuelve mañana" else "Enviar ojeadores · gratis", fontWeight = FontWeight.Bold)
                }
                Text("Sube el nivel de Ojeadores (Más → Instalaciones) para descubrir más cada día.", color = C.Dim, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
            }
        }
        item { SectionTitle("Últimos descubrimientos") }
        if (finds.isEmpty()) item { Text("Aún no hay informes de hoy.", color = C.Dim) }
        items(finds, key = { it.id }) { p -> ScoutRow(vm, g, p) { offerFor = p.id } }
    }
    if (offerFor >= 0) {
        val p = g.findPlayer(offerFor)
        if (p == null || p.clubId < 0) offerFor = -1 else OfferDialog(vm, g, p) { offerFor = -1 }
    }
}

@Composable
fun ScoutRow(vm: GameViewModel, g: Game, p: Player, onOffer: () -> Unit) {
    val pr = g.scoutedPotential(p)
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("${flagOf(p.nat)} ${p.name}", fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SpotChip(p); Spacer(Modifier.width(8.dp)); Text("${p.age} años", color = C.Dim)
                }
                val club = if (p.clubId >= 0) g.clubs[p.clubId].name else "Agente libre"
                Text("$club · pot ${pr.first}${if (pr.last != pr.first) "-" + pr.last else ""}", color = C.Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp))
            }
            RatingBadge(p.ovr)
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = { vm.act { it.toggleFav(p.id) } }) { Text(if (g.isFav(p.id)) "★ Favorito" else "☆ Favorito") }
            if (!g.isScouted(p)) OutlinedButton(onClick = { vm.doAction { it.scout(p.id) } }) { Text("🔍 Ojear ${g.money(g.scoutCost())}", fontSize = 12.sp) }
            Spacer(Modifier.weight(1f))
            if (p.clubId >= 0 && p.clubId != g.userClubId) Button(onClick = onOffer) { Text("Ofertar") }
            else if (p.clubId < 0) Button(onClick = { vm.doAction { it.signFreeAgent(p.id) } }) { Text("Fichar") }
        }
    }
}

// ---------------------------------------------------------------- favoritos

@Composable
fun FavoritesScreen(vm: GameViewModel, g: Game, onBack: () -> Unit) {
    val favs = g.favoritePlayers()
    var offerFor by remember { mutableIntStateOf(-1) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 20.dp)) {
        item { SubHeader("Favoritos", onBack) }
        if (favs.isEmpty()) item { Text("Toca ☆ en una subasta o un informe de ojeadores para guardar jugadores aquí.", color = C.Dim) }
        items(favs, key = { it.id }) { p -> ScoutRow(vm, g, p) { offerFor = p.id } }
    }
    if (offerFor >= 0) {
        val p = g.findPlayer(offerFor)
        if (p == null || p.clubId < 0) offerFor = -1 else OfferDialog(vm, g, p) { offerFor = -1 }
    }
}

// ---------------------------------------------------------------- dorsales

@Composable
fun NumbersScreen(vm: GameViewModel, g: Game, onBack: () -> Unit) {
    val c = g.userClub
    LaunchedEffect(Unit) { g.ensureNumbers(c); vm.act { } }
    var editId by remember { mutableIntStateOf(-1) }
    var text by remember { mutableStateOf("") }
    val list = c.players.sortedBy { if (it.number == 0) 999 else it.number }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 20.dp)) {
        item { SubHeader("Dorsales", onBack) }
        item { Text("Toca un jugador para cambiarle el número (1–99). Si está ocupado, intercambian.", color = C.Dim, fontSize = 13.sp) }
        items(list, key = { it.id }) { p ->
            Surface(onClick = { editId = p.id; text = p.number.toString() }, shape = RoundedCornerShape(16.dp), color = C.Card,
                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(C.CardHi), contentAlignment = Alignment.Center) {
                        Text("${p.number}", fontWeight = FontWeight.Black, fontSize = 20.sp)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("${flagOf(p.nat)} ${p.name}", fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${com.example.misterfc.engine.Spots.primary(p).label} · ${p.age} años", color = C.Dim, fontSize = 12.sp)
                    }
                    RatingBadge(p.ovr, 36.dp)
                }
            }
        }
    }
    if (editId >= 0) {
        val p = c.players.firstOrNull { it.id == editId }
        if (p == null) editId = -1 else AlertDialog(
            onDismissRequest = { editId = -1 },
            confirmButton = { Button(onClick = { val n = text.toIntOrNull() ?: 0; vm.doAction { it.setNumber(p.id, n) }; editId = -1 }) { Text("Asignar") } },
            dismissButton = { TextButton(onClick = { editId = -1 }) { Text("Cancelar") } },
            title = { Text(p.name) },
            text = { OutlinedTextField(text, { text = it.filter(Char::isDigit).take(2) }, label = { Text("Dorsal") }, singleLine = true) }
        )
    }
}
