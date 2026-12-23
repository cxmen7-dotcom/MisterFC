@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.misterfc

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.example.misterfc.engine.Auction
import com.example.misterfc.engine.Club
import com.example.misterfc.engine.Cup
import com.example.misterfc.engine.Economy
import com.example.misterfc.engine.Events
import com.example.misterfc.engine.GameEvent
import com.example.misterfc.engine.Facility
import com.example.misterfc.engine.Formation
import com.example.misterfc.engine.Game
import com.example.misterfc.engine.Intensity
import com.example.misterfc.engine.Kits
import com.example.misterfc.engine.Player
import com.example.misterfc.engine.Pos
import com.example.misterfc.engine.Sim
import com.example.misterfc.engine.Spot
import com.example.misterfc.engine.Spots
import com.example.misterfc.engine.Style

private val posTitles = mapOf(
    Pos.GK to "Porteros", Pos.DEF to "Defensas", Pos.MID to "Mediocampistas", Pos.FWD to "Delanteros"
)

private fun formLetters(c: Club): String =
    if (c.form.isEmpty()) "—" else c.form.takeLast(5).joinToString(" ") {
        when (it) { 'W' -> "G"; 'D' -> "E"; else -> "P" }
    }

// ================================================================ INICIO

@Composable
fun HomeScreen(vm: GameViewModel, g: Game, go: (Int) -> Unit) {
    val c = g.userClub
    val next = g.nextInfo()
    val table = remember(vm.tick) { g.standings(c.tier) }
    val rank = table.indexOfFirst { it.clubId == c.id } + 1
    var preview by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
    Box(Modifier.fillMaxWidth().height(260.dp).background(Brush.verticalGradient(listOf(C.Glow.copy(alpha = 0.55f), Color.Transparent))))
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Text("Temp. ${g.season} · ${g.currentSlotLabel()}", color = C.Dim, fontSize = 14.sp,
            modifier = Modifier.padding(top = 14.dp, bottom = 8.dp))

        // Tarjeta del club
        Box(
            Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(RoundedCornerShape(28.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF1A2A4A), Color(0xFF10203A)))).border(1.dp, Color(0xFF2C3A57), RoundedCornerShape(28.dp)).padding(18.dp)
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ClubBadge(c.name, c.id, 68.dp, vm.crest)
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text(c.name, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, fontFamily = Display)
                        Text("DT ${g.managerName} · ${g.leagueName()} · ${g.divName(c.tier)}", color = C.Dim)
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill("💰 ${g.money(animatedMoney(c.money))}", C.Gold)
                    Pill("🤝 ${g.boardConfidence}%", C.Accent)
                }
                Spacer(Modifier.height(8.dp))
                Pill("🏆 ${rank}º en ${g.divName(c.tier)}")
                Spacer(Modifier.height(8.dp))
                Text("Objetivo: ${g.objectiveText()}", color = C.Dim, fontSize = 13.sp)
                for (o in g.extraObjectives()) Text(
                    "${if (o.status == 1) "✅" else if (o.status == 2) "❌" else o.icon} ${o.text} · ${o.progress}",
                    color = if (o.status == 1) C.Accent else if (o.status == 2) C.Red else C.Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp)
                )
            }
        }

        // Eventos activos y próximos (programados desde la consola)
        val clock by produceState(System.currentTimeMillis()) { while (true) { delay(30_000); value = System.currentTimeMillis() } }
        for (e in vm.events.filter { it.activeAt(clock) && it.type != Events.GIFT }) EventBanner(e, clock, false)
        for (e in vm.events.filter { it.type != Events.GIFT && it.start > clock && it.start - clock < 48 * 3_600_000L }.sortedBy { it.start }.take(2))
            EventBanner(e, clock, true)

        if (g.preseasonAvailable()) Panel {
            Text("🌍 Gira de pretemporada disponible", fontWeight = FontWeight.Black)
            Text("Juega 3 amistosos antes del primer partido. Más → Club → Gira de pretemporada.", color = C.Dim, fontSize = 12.sp)
        }
        if (g.skillPoints() > 0) Panel {
            Text("🧠 Tienes ${g.skillPoints()} punto${if (g.skillPoints() > 1) "s" else ""} de técnico", fontWeight = FontWeight.Black)
            Text("Gástalos en Más → Club → Árbol del técnico.", color = C.Dim, fontSize = 12.sp)
        }

        // Próximo partido
        Box(
            Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(RoundedCornerShape(28.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF1A2A4A), Color(0xFF0F2D2A)))).border(1.dp, Color(0xFF2C3A57), RoundedCornerShape(28.dp)).padding(18.dp)
        ) {
            Column {
                val where = if (next != null && next.opponentId >= 0) (if (next.home) " · Local" else " · Visitante") else ""
                Text("Próximo · ${g.currentSlotLabel()}$where", color = C.Dim, fontSize = 14.sp)
                if (next != null && next.opponentId >= 0 && g.isClassic(next.opponentId))
                    Text("🔥 ¡CLÁSICO! Más público, más premio y más presión", color = C.Gold, fontWeight = FontWeight.Black, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                Spacer(Modifier.height(14.dp))
                if (next != null && next.playing && next.opponentId >= 0) {
                    val o = g.clubs[next.opponentId]
                    val oRank = table.indexOfFirst { it.clubId == o.id } + 1
                    val oPts = table.firstOrNull { it.clubId == o.id }?.points ?: 0
                    val myPts = table.firstOrNull { it.clubId == c.id }?.points ?: 0
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically) {
                        TeamCol(c, rank, myPts, vm.crest)
                        Text("VS", fontSize = 34.sp, fontWeight = FontWeight.ExtraBold, fontFamily = Display, color = C.Dim)
                        TeamCol(o, oRank, oPts, null)
                    }
                } else if (next != null && !next.playing) {
                    Text("Tu equipo ya fue eliminado de la copa. Esta ronda se simula sin ti.")
                } else {
                    Text("Sorteo de copa: tu rival se define al jugar.")
                }
                if (g.autoMode && g.nextSlotAt > 0) {
                    Spacer(Modifier.height(12.dp))
                    KickoffInfo(g.nextSlotAt)
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { preview = true }, enabled = next != null && next.opponentId >= 0,
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(14.dp), border = androidx.compose.foundation.BorderStroke(1.5.dp, Color(0xFF3A4A6B)),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = C.Text)
                    ) { Text("Ver previa", fontWeight = FontWeight.Bold) }
                    Button(
                        onClick = { go(1) }, modifier = Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = C.CardHi, contentColor = C.Text)
                    ) { Text("Táctica", fontWeight = FontWeight.Bold) }
                }
                Spacer(Modifier.height(10.dp))
                if (g.autoMode) {
                    Button(onClick = { vm.play() }, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(14.dp)) {
                        Text("Jugar ahora (adelantar partido)", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                    }
                    Text("Los partidos se juegan solos a su hora, incluso si la app estaba cerrada: al abrirla se ponen al día.",
                        color = C.Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                } else {
                    Button(onClick = { vm.play() }, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(14.dp)) {
                        Text(if (next?.playing == false) "Simular ronda" else "Jugar", fontWeight = FontWeight.Black, fontSize = 17.sp)
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("⏸ Pausa en el descanso y momentos clave", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text("Al jugar con la app abierta, el partido se detiene en el descanso (cambios y táctica) y en momentos clave: tus penales (eliges al pateador) y el minuto 75 (decides cómo cerrar el partido).", color = C.Dim, fontSize = 11.sp)
                    }
                    Switch(checked = vm.liveHalftime, onCheckedChange = { vm.toggleLiveHalftime(it) })
                }
                val left = (g.adEvery - g.matchesSinceAd).coerceAtLeast(0)
                Text(
                    if (left == 0) "Anuncio tras el próximo partido" else "Próximo anuncio en $left partido(s)",
                    color = C.Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)
                )
            }
        }

        // Fichas rápidas del equipo
        run {
            val xi = remember(vm.tick) { g.avgXI(c) }
            val chem = remember(vm.tick) { g.chemistry() }
            val mor = remember(vm.tick) { if (c.players.isEmpty()) 0 else c.players.map { it.moral }.average().toInt() }
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("MEDIA DEL XI", "$xi", xi / 100f, C.Accent, Modifier.weight(1f))
                StatTile("QUÍMICA", "$chem", chem / 100f, C.Blue, Modifier.weight(1f))
                StatTile("MORAL", "$mor%", mor / 100f, C.Gold, Modifier.weight(1f))
            }
        }

        // Siguiente paso
        val unavailable = c.players.count { !it.available }
        val expiring = c.players.count { it.contract <= 1 }
        val step: Triple<String, String, Int> = when {
            g.offers.isNotEmpty() -> Triple("💰", "Responde a las ${g.offers.size} oferta(s) que esperan por tus jugadores", 2)
            g.myAuctions().any { it.outbid } -> Triple("🔨", "Te superaron en una puja: ve a Mercado → Mis pujas", 2)
            !g.trainedToday(vm.today()) -> Triple("🏋️", "Entrena hoy: tus jugadores ganan XP y mantienes la racha", 1)
            g.missions().any { it.done && !it.claimed } -> Triple("🎁", "Tienes misiones cumplidas: reclama tus premios", 0)
            g.lockerEvent() != null -> Triple("🗣", "Hay un suceso en el vestuario esperando tu decisión (Más → Vestuario y capitán)", 4)
            g.pressQuestion() != null -> Triple("🎤", "Los periodistas esperan tu respuesta en la rueda de prensa (Más → Prensa e hinchada)", 4)
            g.achClaimableCount() > 0 -> Triple("🏅", "Tienes ${g.achClaimableCount()} premio(s) de logros por reclamar (Más → Logros)", 4)
            c.sponsor == null -> Triple("🤝", "Elige un patrocinador para tu club", 4)
            g.tournCanStart(vm.today()) && g.tournament()?.let { it.round < 3 } != true -> Triple("⚡", "Hay un torneo especial disponible hoy: juega Bronce, Plata u Oro", 0)
            g.tournament()?.let { it.round < 3 } == true -> Triple("⚡", "Tu torneo especial sigue en marcha: juega la siguiente ronda", 0)
            !g.passesSold() && g.userClub.capacity >= 1500 -> Triple("🎟", "Vende abonos de temporada para cobrar ingresos de golpe (Más → Estadio)", 4)
            unavailable > 0 -> Triple("🩹", "Tienes $unavailable baja(s): revisa tu alineación", 1)
            expiring > 0 -> Triple("📄", "$expiring contrato(s) terminan esta temporada: renueva o negocia", 1)
            else -> Triple("⚽", "Todo en orden: ¡a jugar la próxima jornada!", 0)
        }
        Panel(onClick = { go(step.third) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF173B2D)),
                    contentAlignment = Alignment.Center) { Text(step.first, fontSize = 24.sp) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Tu siguiente paso", color = C.Accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(step.second, fontWeight = FontWeight.Bold)
                }
                Text("›", fontSize = 28.sp, color = C.Accent)
            }
        }

        MiniTable(vm, g) { go(3) }
        TeamStatsPanel(g)
        MissionsPanel(vm, g)
        FunPanels(vm, g)

        SectionTitle("Noticias")
        for (n in g.news.take(8)) Text("• $n", fontSize = 13.sp, color = C.Dim, modifier = Modifier.padding(vertical = 2.dp))
        Spacer(Modifier.height(20.dp))
    }
    }

    if (preview && next != null && next.opponentId >= 0) {
        PreviewDialog(g, g.clubs[next.opponentId], table.indexOfFirst { it.clubId == next.opponentId } + 1, rank) { preview = false }
    }
}

/** Hora del próximo partido y cuenta regresiva (se actualiza cada segundo). */
@Composable
private fun KickoffInfo(target: Long) {
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(1000) } }
    val left = target - now
    val whenText = remember(target) { SimpleDateFormat("EEE d MMM, h:mm a", Locale("es", "CO")).format(Date(target)) }
    val countdown = when {
        left <= 0 -> "jugándose ahora…"
        left >= 3_600_000L -> "en ${left / 3_600_000L}h ${(left / 60_000L) % 60}m"
        else -> "en ${(left / 60_000L) % 60}m ${(left / 1000L) % 60}s"
    }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(whenText, fontSize = 20.sp, fontWeight = FontWeight.Black)
        Spacer(Modifier.height(6.dp))
        Pill("⏱ $countdown", C.Gold)
    }
}

private fun durText(ms: Long): String {
    val m = ms / 60_000L
    return when {
        m >= 2880 -> "${m / 1440} días"
        m >= 60 -> "${m / 60}h ${m % 60}m"
        else -> "${maxOf(m, 0)} min"
    }
}

@Composable
private fun EventBanner(e: GameEvent, now: Long, upcoming: Boolean) {
    val icon = when (e.type) {
        Events.TRAINING_XP -> "⚡"; Events.GATE -> "🎟"; Events.PRIZE -> "🏆"; Events.TRANSFER -> "🏷"; else -> "📢"
    }
    val effect = Events.effectText(e)
    val remaining = (if (upcoming) e.start else e.end) - now
    Panel(color = if (upcoming) C.Card else Color(0xFF3A2C10)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(icon, fontSize = 26.sp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(if (upcoming) "Próximamente · " + e.title.ifBlank { "Evento" } else e.title.ifBlank { "Evento" }, fontWeight = FontWeight.Bold)
                if (effect.isNotEmpty()) Text(effect, color = C.Gold, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                if (e.message.isNotBlank()) Text(e.message, color = C.Dim, fontSize = 13.sp)
                Text((if (upcoming) "Empieza en " else "Termina en ") + durText(remaining), color = C.Dim, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun TeamCol(club: Club, rank: Int, pts: Int, crest: androidx.compose.ui.graphics.ImageBitmap?) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(112.dp)) {
        ClubBadge(club.name, club.id, 56.dp, crest)
        Spacer(Modifier.height(4.dp))
        Jersey(club, 40.dp)
        Spacer(Modifier.height(4.dp))
        Text(club.name, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text("${rank}º · $pts pts", color = C.Dim, fontSize = 13.sp)
    }
}

@Composable
private fun PreviewDialog(g: Game, opp: Club, oppRank: Int, myRank: Int, onClose: () -> Unit) {
    val me = g.userClub
    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = { TextButton(onClick = onClose) { Text("Cerrar") } },
        title = { Text("Previa del partido") },
        text = {
            Column {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(me.name, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text(opp.name, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                PreviewRow("Nivel del XI", "%.1f".format(g.teamStrength(me)), "%.1f".format(g.teamStrength(opp)))
                PreviewRow("Posición", "${myRank}º", "${oppRank}º")
                PreviewRow("Forma (últ. 5)", formLetters(me), formLetters(opp))
                PreviewRow("Formación", me.formation.label, opp.formation.label)
                PreviewRow("Estilo", me.style.label, opp.style.label)
                run {
                    val co = g.coachOf(opp)
                    Text("🧑‍💼 DT rival: ${co.name} (${co.age}) · ${co.trait}", color = C.Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                }
                val out = me.players.count { !it.available }
                if (out > 0) Text("Tienes $out baja(s) en tu plantilla.", color = C.Gold, fontSize = 13.sp,
                    modifier = Modifier.padding(top = 8.dp))
            }
        }
    )
}

@Composable
private fun PreviewRow(label: String, a: String, b: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(a, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        Text(label, color = C.Dim, fontSize = 12.sp, textAlign = TextAlign.Center)
        Text(b, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
    }
}

// ================================================================ EQUIPO

@Composable
fun SquadScreen(vm: GameViewModel, g: Game, subState: MutableState<Int>) {
    val c = g.userClub
    var sub by subState   // 0 plantilla, 1 táctica, 2 entrenamiento, 3 juvenil, 4 ojeadores, 5 dorsales, 6 favoritos
    var sort by rememberSaveable { mutableStateOf(0) }
    var openPlayer by remember { mutableIntStateOf(-1) }
    when (sub) {
        1 -> { TacticsScreen(vm, g) { sub = 0 }; return }
        2 -> { TrainingScreen(vm, g) { sub = 0 }; return }
        3 -> { YouthScreen(vm, g) { sub = 0 }; return }
        4 -> { ScoutScreen(vm, g) { sub = 0 }; return }
        5 -> { NumbersScreen(vm, g) { sub = 0 }; return }
        6 -> { FavoritesScreen(vm, g) { sub = 0 }; return }
    }
    val xiIds = g.resolveLineup(c).map { it.id }.toSet()

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                ScreenTitle("Equipo")
                Text("${c.formation.label} · ${c.style.label}", color = C.Dim, fontSize = 13.sp)
            }
        }
        item { SquadHeader(g) }
        item {
            ShortcutRow(listOf<Pair<String, () -> Unit>>(
                "📋 Táctica" to { sub = 1 },
                "🏋️ Entrenar" to { sub = 2 },
                "🎓 Crear juvenil" to { sub = 3 },
                "🔭 Ojeadores" to { sub = 4 },
                "🔢 Dorsales" to { sub = 5 },
                "⭐ Favoritos" to { sub = 6 }
            ))
        }
        item { SegTabs(listOf("Posición", "Media", "Valor", "Edad"), sort) { sort = it } }
        if (sort == 0) {
            for (pos in Pos.values()) {
                val list = c.players.filter { it.pos == pos }.sortedByDescending { it.ovr }
                item(key = "h${pos.name}") {
                    Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).clip(RoundedCornerShape(5.dp)).background(posColor(pos)))
                        Spacer(Modifier.width(10.dp))
                        Text(posTitles[pos] ?: "", Modifier.weight(1f), color = C.Dim, fontWeight = FontWeight.SemiBold)
                        Tag("${list.size}", C.CardHi, C.Text)
                    }
                }
                items(list, key = { it.id }) { p -> PlayerCard(g, p, p.id in xiIds) { openPlayer = p.id } }
            }
        } else {
            val list = when (sort) {
                1 -> c.players.sortedByDescending { it.ovr }
                2 -> c.players.sortedByDescending { Economy.value(it) }
                else -> c.players.sortedBy { it.age }
            }
            items(list, key = { it.id }) { p -> PlayerCard(g, p, p.id in xiIds) { openPlayer = p.id } }
        }
    }
    if (openPlayer >= 0) PlayerSheet(vm, g, openPlayer) { openPlayer = -1 }
}

@Composable
private fun PlayerCard(g: Game, p: Player, inXI: Boolean, onClick: () -> Unit) {
    Panel(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(66.dp)) {
                Box(Modifier.align(Alignment.BottomStart).size(58.dp).clip(CircleShape).border(2.dp, if (inXI) C.Accent else posColor(p.pos), CircleShape)) { FaceAvatar(p, Kits.of(g.userClub), 58.dp) }
                Box(Modifier.align(Alignment.TopEnd).size(28.dp).clip(CircleShape).background(ratingColor(p.ovr)).border(2.dp, C.Card, CircleShape), contentAlignment = Alignment.Center) {
                    Text("${p.ovr}", color = Color.White, fontWeight = FontWeight.Black, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${if (p.number > 0) "${p.number} · " else ""}${if (g.captain()?.id == p.id) "© " else ""}${flagOf(p.nat)} ${p.name}${if (p.caps > 0) " 🎖" else ""}", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (inXI) { Spacer(Modifier.width(6.dp)); Tag("XI", C.Text, C.Bg) }
                    if (p.listedPrice > 0) { Spacer(Modifier.width(6.dp)); Tag("EN VENTA", Color(0x33F5B83D), C.Gold) }
                }
                Spacer(Modifier.height(5.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SpotChip(p)
                    Spacer(Modifier.width(8.dp))
                    Text("${p.age} años", color = C.Dim)
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("POT ${p.pot}", color = C.Dim, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(g.money(Economy.value(p)), color = C.Accent, fontWeight = FontWeight.ExtraBold, fontFamily = Display, fontSize = 18.sp)
            }
        }
        Spacer(Modifier.height(10.dp))
        FitnessBar(p.fitness)
        if (p.ovr < p.pot) {
            Spacer(Modifier.height(5.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("XP", fontSize = 11.sp, color = C.Dim, modifier = Modifier.width(22.dp))
                SmallBar(p.xp / 100f, C.Accent, Modifier.weight(1f), 4)
                Spacer(Modifier.width(8.dp))
                Text("${p.xp}/100", fontSize = 11.sp, color = C.Dim)
            }
        }
        if (p.injured > 0 || p.suspended > 0 || p.contract <= 1) {
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (p.injured > 0) Tag("🩹 ${g.injuryName(p)} · ${p.injured} sem.", Color(0x33E5484D), C.Red)
                if (p.suspended > 0) Tag("🟥 Sancionado ${p.suspended}", Color(0x33E5484D), C.Red)
                if (p.contract <= 1) Tag("Contrato ${p.contract}t", Color(0x33F5B83D), C.Gold)
            }
        }
    }
}

// ================================================================ MERCADO

@Composable
fun MarketScreen(vm: GameViewModel, g: Game) {
    var main by remember { mutableIntStateOf(0) }
    var src by remember { mutableIntStateOf(0) }
    var pos by remember { mutableStateOf<Spot?>(null) }
    var maxPrice by remember { mutableIntStateOf(150_000) }
    var maxAgeF by remember { mutableIntStateOf(99) }
    var minOvrF by remember { mutableIntStateOf(0) }
    var sortF by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var natF by remember { mutableIntStateOf(-1) }
    var lineIdx by remember { mutableIntStateOf(0) }
    var moreF by remember { mutableStateOf(false) }
    var offerFor by remember { mutableIntStateOf(-1) }
    var openPlayer by remember { mutableIntStateOf(-1) }
    var sellId by remember { mutableIntStateOf(-1) }
    var bidFor by remember { mutableIntStateOf(-1) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(15000) } }
    val c = g.userClub
    val mine = remember(vm.tick, now) { g.myAuctions() }

    Column(Modifier.fillMaxSize()) {
        MarketHeader(g)
        SegTabs(listOf("Comprar", "Vender", "Mis pujas${if (mine.isNotEmpty() || g.offers.isNotEmpty()) " (${mine.size + g.offers.size})" else ""}", "Cláusulas"), main) { main = it }

        when (main) {
            0 -> {
                val filters: @Composable () -> Unit = {
                    Panel {
                        OutlinedTextField(
                            query, { query = it }, placeholder = { Text("Nombre del jugador…") }, singleLine = true,
                            modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)
                        )
                        if (src <= 2) {
                            Spacer(Modifier.height(10.dp))
                            val sortNames = listOf("Media", "Edad", "Valor")
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                DropField("Ordenar por", sortNames[sortF.coerceIn(0, 2)], sortNames, Modifier.weight(1f)) { sortF = it }
                                DropField("País", if (natF < 0) "Todos" else (com.example.misterfc.engine.Countries.get(natF)?.name ?: "Todos"),
                                    listOf("Todos") + com.example.misterfc.engine.Countries.all.map { it.name }, Modifier.weight(1f)) {
                                    natF = if (it == 0) -1 else com.example.misterfc.engine.Countries.all[it - 1].id
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("TODAS", "POR", "DEF", "MED", "DEL").forEachIndexed { i, l -> SegChip(l, lineIdx == i, Modifier.weight(1f)) { lineIdx = i; pos = null } }
                            }
                            Spacer(Modifier.height(8.dp))
                            if (lineIdx >= 2) {
                                val lp = when (lineIdx) { 2 -> Pos.DEF; 3 -> Pos.MID; else -> Pos.FWD }
                                ChipRow(listOf<Spot?>(null) + Spot.values().filter { it.line == lp }, pos, { it?.label ?: "Todos" }) { pos = it }
                            }
                            TextButton(onClick = { moreF = !moreF }) { Text(if (moreF) "Menos filtros ▴" else "Más filtros ▾", color = C.Accent) }
                            if (moreF) {
                                if (src == 1 && query.isBlank()) {
                                    ChipRow(listOf(30_000, 80_000, 150_000, 500_000, 2_000_000, 50_000_000), maxPrice, { "≤ " + g.money(it) }) { maxPrice = it }
                                    Spacer(Modifier.height(4.dp))
                                }
                                ChipRow(listOf(99, 21, 25, 30), maxAgeF, { if (it == 99) "Edad: todas" else "≤ $it años" }) { maxAgeF = it }
                                Spacer(Modifier.height(4.dp))
                                ChipRow(listOf(0, 55, 60, 65, 70, 75), minOvrF, { if (it == 0) "Media: todas" else "Media ≥ $it" }) { minOvrF = it }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            listOf("Subastas (${g.auctions.size})", "Clubes", "Libres (${g.freeAgents.size})").forEachIndexed { i, l ->
                                SegChip(l, src == i, Modifier.weight(1f), big = true) { src = i }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        ChipRow(listOf(3, 4), if (src >= 3) src else null, { if (it == 3) "🔔 Alertas (${g.alerts().size})" else "Historial" }) { src = if (src == it) 0 else it }
                    }
                }
                val q = query.trim().lowercase()
                fun okP(p: Player) = p.age <= maxAgeF && p.ovr >= minOvrF && (natF < 0 || p.nat == natF) &&
                    (lineIdx == 0 || p.pos == when (lineIdx) { 1 -> Pos.GK; 2 -> Pos.DEF; 3 -> Pos.MID; else -> Pos.FWD })
                fun <T> sortBy(l: List<T>, pl: (T) -> Player): List<T> = when (sortF) {
                    1 -> l.sortedBy { pl(it).age }
                    2 -> l.sortedByDescending { Economy.value(pl(it)) }
                    else -> l.sortedByDescending { pl(it).ovr }
                }
                if (src == 3) {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) { filters(); AlertsPanel(vm, g, now, { bidFor = it }, { openPlayer = it }) }
                } else if (src == 4) {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) { filters(); TransferHistoryPanel(g) }
                } else if (src == 0) {
                    val list = remember(vm.tick, pos, q, now, maxAgeF, minOvrF, sortF) {
                        g.auctions.filter { a ->
                            val p = g.auctionPlayer(a)
                            p != null && a.endsAt > now && pos.okFor(p) && (q.isEmpty() || p.name.lowercase().contains(q)) && okP(p)
                        }.let { l -> if (sortF == 0) l.sortedWith(compareByDescending<Auction> { it.gem }.thenBy { it.endsAt }) else sortBy(l) { g.auctionPlayer(it)!! } }
                    }
                    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 8.dp)) {
                        item { filters(); ScoutBoost(vm, g, list.mapNotNull { g.auctionPlayer(it) }); ResultsCount(list.size) }
                        items(list, key = { it.id }) { a -> AuctionCard(vm, g, a, now) { bidFor = a.id } }
                        if (list.isEmpty()) item { Text("No hay subastas con ese filtro.", color = C.Dim) }
                    }
                } else if (src == 1) {
                    val list = remember(vm.tick, pos, maxPrice, q, maxAgeF, minOvrF, sortF) {
                        sortBy(if (q.isEmpty()) g.marketSearch(null, maxPrice, minOvrF, maxAgeF.coerceAtMost(45), pos)
                        else g.clubs.filter { !it.isUser }.flatMap { it.players }
                            .filter { pos.okFor(it) && it.name.lowercase().contains(q) && okP(it) }
                            .sortedByDescending { it.ovr }.take(60)) { it }
                    }
                    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 8.dp)) {
                        item { filters(); ScoutBoost(vm, g, list); ResultsCount(list.size) }
                        items(list, key = { it.id }) { p ->
                            val club = g.clubs.getOrNull(p.clubId)
                            val loan = g.loanOffers().firstOrNull { it.playerId == p.id }
                            MarketPlayerCard(
                                vm, g, p, club?.name ?: "", if (club != null) Kits.of(club) else Kits.of(g.userClub),
                                g.money(g.askingPrice(p)), "Valor ${g.money(Economy.value(p))}"
                            ) {
                                CardButton("Comprar", C.Accent) { offerFor = p.id }
                                if (loan != null) CardButton("Cedido", C.Blue) { vm.doAction { it.loanIn(p.id) } }
                            }
                        }
                        if (list.isEmpty()) item { Text("Sin resultados con estos filtros.", color = C.Dim) }
                    }
                } else {
                    val list = remember(vm.tick, pos, q, maxAgeF, minOvrF, sortF) {
                        sortBy(g.freeAgentSearch(null, pos).filter { (q.isEmpty() || it.name.lowercase().contains(q)) && okP(it) }) { it }
                    }
                    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 8.dp)) {
                        item { filters(); ScoutBoost(vm, g, list); ResultsCount(list.size) }
                        items(list, key = { it.id }) { p ->
                            var yrs by remember(p.id) { mutableIntStateOf(2) }
                            val wf = when (yrs) { 1 -> 1.10; 3 -> 0.92; else -> 1.0 }
                            MarketPlayerCard(
                                vm, g, p, "Agente libre", Kits.of(g.userClub),
                                "${g.money((Economy.wageFor(p) * wf).toInt())}/sem", "Valor ${g.money(Economy.value(p))}",
                                extra = {
                                    if (g.isPromising(p)) Text("🌱 Promesa libre", color = C.Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                                        for (y in 1..3) SegChip("${y}a", yrs == y, Modifier.width(36.dp)) { yrs = y }
                                    }
                                }
                            ) {
                                CardButton("Fichar", C.Accent) { vm.doAction { it.signFreeAgent(p.id, yrs) } }
                            }
                        }
                        if (list.isEmpty()) item { Text("No hay agentes libres con ese filtro.", color = C.Dim) }
                    }
                }
            }
            1 -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 8.dp)) {
                item { Text("Tu plantilla: ${c.players.size}/30 · toca un jugador para ver su ficha", color = C.Dim, fontSize = 13.sp) }
                items(c.players.sortedByDescending { Economy.value(it) }, key = { it.id }) { p ->
                    Panel(onClick = { openPlayer = p.id }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(p.name, fontWeight = FontWeight.Bold, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    SpotChip(p); Spacer(Modifier.width(8.dp)); Text("${p.age} años", color = C.Dim)
                                }
                            }
                            RatingBadge(p.ovr)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("Valor ${g.money(Economy.value(p))}" + if (p.listedPrice > 0) " · En venta por ${g.money(p.listedPrice)}" else "",
                            color = if (p.listedPrice > 0) C.Gold else C.Dim, fontSize = 13.sp)
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    val v = Economy.value(p)
                                    vm.act { if (p.listedPrice > 0) it.listPlayer(p.id, 0) else it.listPlayer(p.id, (v * 1.1).toInt()) }
                                },
                                modifier = Modifier.weight(1f)
                            ) { Text(if (p.listedPrice > 0) "Quitar venta" else "Poner en venta", fontSize = 12.sp) }
                            Button(onClick = { sellId = p.id }, modifier = Modifier.weight(1f)) {
                                Text("Vender ya ${g.money(g.sellNowValue(p))}", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
            2 -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 8.dp)) {
                item { Text("Tus pujas activas · ${mine.size}", fontWeight = FontWeight.Bold) }
                items(mine, key = { it.id }) { a -> AuctionCard(vm, g, a, now) { bidFor = a.id } }
                if (mine.isEmpty()) item { Text("No tienes pujas activas. Ve a Comprar → Subastas.", color = C.Dim, fontSize = 13.sp) }
                item { Spacer(Modifier.height(8.dp)); Text("Ofertas directas · ${g.offers.size}", fontWeight = FontWeight.Bold) }
                items(g.offers.toList(), key = { "o" + it.id }) { o ->
                    val pl = g.findPlayer(o.playerId)
                    Panel {
                        val sw = g.offerSwapPlayer(o)
                        if (o.swapRef > 0) {
                            Text("🔄 Intercambio · ${g.clubs[o.fromClubId].name}", fontWeight = FontWeight.Bold, color = C.Gold)
                            Text(if (sw != null) "Ofrece a ${sw.name} (${sw.ovr}, ${com.example.misterfc.engine.Spots.primary(sw).label}, ${sw.age} años)" + (if (o.fee > 0) " + 💰 ${g.money(o.fee)}" else "") else "El jugador ofrecido ya no está", fontSize = 13.sp, color = C.Accent)
                        } else Text("${g.clubs[o.fromClubId].name} ofrece 💰 ${g.money(o.fee)}", fontWeight = FontWeight.Bold, color = C.Gold)
                        Text("por ${pl?.name ?: "?"} (${pl?.ovr ?: 0}) · vence en ${o.weeksLeft} sem." + (if (o.rounds > 0) " · negociando" else ""), fontSize = 13.sp, color = C.Dim)
                        Spacer(Modifier.height(8.dp))
                        var cl by remember(o.id) { mutableIntStateOf(0) }
                        if (o.swapRef == 0) Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            for ((i, t) in listOf("Sin cláusula", "🔙 Recompra", "💶 20% futuro").withIndex())
                                OutlinedButton(
                                    onClick = { cl = i }, contentPadding = PaddingValues(horizontal = 8.dp),
                                    colors = if (cl == i) ButtonDefaults.outlinedButtonColors(containerColor = C.Accent, contentColor = C.Bg) else ButtonDefaults.outlinedButtonColors()
                                ) { Text(t, fontSize = 11.sp) }
                        }
                        if (o.swapRef == 0) Text(when (cl) {
                            1 -> "Cobras ${g.money((o.fee * 0.92).toInt())} (−8%) y podrás recomprarlo por ${g.money((o.fee * 0.92 * 1.3).toInt())} durante 2 temporadas."
                            2 -> "Cobras ${g.money((o.fee * 0.95).toInt())} (−5%) y el 20% de la ganancia si el club lo revende (4 temporadas)."
                            else -> "Cobras ${g.money(o.fee)}."
                        }, color = C.Dim, fontSize = 11.sp, modifier = Modifier.padding(vertical = 4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { vm.doAction { it.respondOffer(o.id, true, cl) } }) { Text("Aceptar") }
                            var counter by remember(o.id) { mutableStateOf(false) }
                            OutlinedButton(onClick = { counter = true }) { Text("Contraofertar") }
                            OutlinedButton(onClick = { vm.doAction { it.respondOffer(o.id, false) } }) { Text("Rechazar") }
                            if (counter) CounterOfferDialog(vm, g, o) { counter = false }
                        }
                    }
                }
                if (g.offers.isEmpty()) item {
                    Text("Sin ofertas. Pon jugadores en venta desde la pestaña Vender para recibirlas.", color = C.Dim, fontSize = 13.sp)
                }
            }
            else -> {
                val q = query.trim().lowercase()
                val targets = remember(vm.tick, pos, q) {
                    g.clubs.filter { !it.isUser }.flatMap { it.players }
                        .filter { pos.okFor(it) && (q.isEmpty() || it.name.lowercase().contains(q)) }
                        .sortedByDescending { it.ovr }.take(40)
                }
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 8.dp)) {
                    item {
                        Text("Cláusula de tus jugadores", fontWeight = FontWeight.Bold)
                        Text("Si un club la paga, el jugador se va sin negociar. Ajústala en su ficha.", color = C.Dim, fontSize = 12.sp)
                    }
                    items(c.players.sortedByDescending { it.ovr }.take(8), key = { "m" + it.id }) { p ->
                        Panel(onClick = { openPlayer = p.id }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RatingBadge(p.ovr, 38.dp)
                                Spacer(Modifier.width(10.dp))
                                Text(p.name, Modifier.weight(1f), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(g.money(g.clauseOf(p)), color = C.Gold, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    item {
                        Spacer(Modifier.height(10.dp))
                        Text("Rescindir (pagar cláusula)", fontWeight = FontWeight.Bold)
                        Text("Fichaje inmediato, sin negociar. Usa el filtro de posición de Comprar.", color = C.Dim, fontSize = 12.sp)
                        ChipRow(listOf<Spot?>(null) + Spot.values().toList(), pos, { it?.label ?: "Todas" }) { pos = it }
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            query, { query = it }, placeholder = { Text("Buscar por nombre…") }, singleLine = true,
                            modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)
                        )
                    }
                    items(targets, key = { "t" + it.id }) { p ->
                        Panel {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(p.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        SpotChip(p); Spacer(Modifier.width(8.dp)); Text("${p.age} años · ${g.clubs[p.clubId].name}", color = C.Dim, fontSize = 12.sp, maxLines = 1)
                                    }
                                }
                                RatingBadge(p.ovr, 40.dp)
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Cláusula 💰 ${g.money(g.clauseOf(p))}", color = C.Gold, fontWeight = FontWeight.Bold)
                                Button(onClick = { vm.doAction { it.payClause(p.id) } }) { Text("Rescindir") }
                            }
                        }
                    }
                }
            }
        }
    }

    if (offerFor >= 0) {
        val p = g.findPlayer(offerFor)
        if (p == null) offerFor = -1 else OfferDialog(vm, g, p) { offerFor = -1 }
    }
    if (openPlayer >= 0) PlayerSheet(vm, g, openPlayer) { openPlayer = -1 }
    if (bidFor >= 0) {
        val a = g.auctions.firstOrNull { it.id == bidFor }
        if (a == null) bidFor = -1 else BidDialog(vm, g, a) { bidFor = -1 }
    }
    if (sellId >= 0) {
        val p = c.players.firstOrNull { it.id == sellId }
        if (p == null) sellId = -1 else ConfirmDialog(
            "Vender a ${p.name}", "Se vende al mercado por ${g.money(g.sellNowValue(p))}.", "Vender",
            { vm.doAction { it.sellNow(p.id) } }, { sellId = -1 }
        )
    }
}

@Composable
fun OfferDialog(vm: GameViewModel, g: Game, p: Player, onClose: () -> Unit) {
    val unit = com.example.misterfc.engine.Economy.UNIT
    var swap by remember { mutableStateOf(false) }
    var mineId by remember { mutableIntStateOf(-1) }
    var text by remember { mutableStateOf((g.askingPrice(p).toLong() * unit).toString()) }
    var msg by remember { mutableStateOf("") }
    val pr = g.scoutedPotential(p)
    val mine = remember(swap) { g.userClub.players.sortedByDescending { it.ovr }.take(14) }
    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = {
            Button(onClick = {
                val amount = ((text.toLongOrNull() ?: 0L) / unit).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                val r = if (swap) { if (mineId < 0) null else vm.doAction { it.makeSwapOffer(p.id, mineId, amount) } } else vm.doAction { it.makeOffer(p.id, amount) }
                if (swap && mineId < 0) msg = "Elige a uno de tus jugadores para ofrecer."
                if (r != null) { if (r.accepted) onClose() else { msg = r.message; if (r.counter > 0) text = (r.counter.toLong() * unit).toString() } }
            }) { Text(if (swap) "Proponer cambio" else "Ofertar") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancelar") } },
        title = { Text(p.name) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("${com.example.misterfc.engine.Spots.primary(p).label} · ${p.age} años · nivel ${p.ovr} · pot ${pr.first}-${pr.last}")
                Text("Club: ${g.clubs[p.clubId].name}", color = C.Dim)
                Text("Precio orientativo: ${g.money(g.askingPrice(p))}", color = C.Dim)
                run {
                    val sk = g.skills(p); val skn = g.skillNames(p)
                    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        SkillRadar(sk, posColor(p.pos), Modifier.size(110.dp), ghost = IntArray(sk.size) { i -> (sk[i] + (pr.last - p.ovr)).coerceAtMost(99) })
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            for (i in sk.indices) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(skn[i], color = C.Dim, fontSize = 11.sp); Text("${sk[i]}", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            }
                        }
                    }
                    Text("Contorno punteado = potencial estimado.", color = C.Dim, fontSize = 10.sp)
                }
                if (!g.isScouted(p)) OutlinedButton(onClick = { vm.doAction { it.scout(p.id) } }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                    Text("🔍 Ojear potencial real (${g.money(g.scoutCost())})")
                }
                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { swap = false; msg = ""; text = (g.askingPrice(p).toLong() * unit).toString() },
                        colors = if (!swap) ButtonDefaults.outlinedButtonColors(containerColor = C.Accent, contentColor = C.Bg) else ButtonDefaults.outlinedButtonColors()) { Text("💰 Dinero", fontSize = 12.sp) }
                    OutlinedButton(onClick = { swap = true; msg = ""; text = "0" },
                        colors = if (swap) ButtonDefaults.outlinedButtonColors(containerColor = C.Accent, contentColor = C.Bg) else ButtonDefaults.outlinedButtonColors()) { Text("🔄 Intercambio", fontSize = 12.sp) }
                }
                if (swap) {
                    Text("Elige a quién ofreces (el club lo valora en ~90% de su precio):", color = C.Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                    for (m in mine) {
                        val sel = m.id == mineId
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 2.dp).clip(RoundedCornerShape(10.dp))
                                .background(if (sel) Color(0x332EE59D) else C.Card).clickable { mineId = m.id; msg = "" }.padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("${m.name} · ${m.ovr}", fontSize = 13.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal)
                            Text(g.money(g.swapValue(m)), fontSize = 12.sp, color = C.Gold)
                        }
                    }
                }
                OutlinedTextField(text, { text = it.filter(Char::isDigit) }, label = { Text(if (swap) "Dinero extra (€)" else "Tu oferta (€)") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                if (msg.isNotEmpty()) Text(msg, color = C.Red, modifier = Modifier.padding(top = 6.dp))
            }
        }
    )
}

/** Contraoferta a una oferta recibida (o a un intercambio): pides más dinero y el club responde. */
@Composable
fun CounterOfferDialog(vm: GameViewModel, g: Game, o: com.example.misterfc.engine.Offer, onClose: () -> Unit) {
    val unit = com.example.misterfc.engine.Economy.UNIT
    var text by remember { mutableStateOf(((o.fee * 1.12).toLong() * unit).toString()) }
    var msg by remember { mutableStateOf("") }
    val pl = g.findPlayer(o.playerId)
    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = {
            Button(onClick = {
                val fee = ((text.toLongOrNull() ?: 0L) / unit).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                val r = vm.doAction { it.counterOffer(o.id, fee) }
                if (r != null) { if (r.accepted || g.offers.none { x -> x.id == o.id }) onClose() else { msg = r.message; if (r.counter > 0) text = (r.counter.toLong() * unit).toString() } }
            }) { Text("Contraofertar") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancelar") } },
        title = { Text("Contraoferta por ${pl?.name ?: "?"}") },
        text = {
            Column {
                Text("${g.clubs[o.fromClubId].name} " + (if (o.swapRef > 0) "ofrece dinero extra: ${g.money(o.fee)}" else "ofrece ${g.money(o.fee)}"), color = C.Dim)
                Text("Pide más, pero ojo: si te pasas se pueden retirar. Tienes ${2 - o.rounds} ronda(s).", color = C.Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                OutlinedTextField(text, { text = it.filter(Char::isDigit) }, label = { Text(if (o.swapRef > 0) "Dinero extra que pides (€)" else "Tu precio (€)") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                if (msg.isNotEmpty()) Text(msg, color = C.Gold, modifier = Modifier.padding(top = 6.dp))
            }
        }
    )
}

// ================================================================ MUNDO (liga, copa, goleadores, historial)

@Composable
fun WorldScreen(vm: GameViewModel, g: Game) {
    var tier by remember { mutableIntStateOf(g.userClub.tier) }
    var view by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        ScreenTitle("Mundo")
        Text("${g.countryInfo()?.flag ?: "🌍"} ${g.leagueName()}", color = C.Dim, fontSize = 13.sp)
        SegTabs(listOf("Tabla", "Copa", "Goles", "Historial", "Ranking", "Explorar", "Selecciones", "Internacional"), view) { view = it }
        if (view == 0 || view == 2) {
            ChipRow(listOf(1, 2, 3, 4), tier, { g.divName(it) }) { tier = it }
            Spacer(Modifier.height(6.dp))
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
            when (view) {
                0 -> item { LeagueTable(vm, g, tier) }
                1 -> {
                    item {
                        Panel {
                            if (g.cup.winnerId >= 0) Text("Campeón de copa: ${g.clubs[g.cup.winnerId].name}", fontWeight = FontWeight.Bold)
                            else Text("Equipos vivos: ${g.cup.alive.size}", fontWeight = FontWeight.Bold)
                            Text(if (g.userClubId in g.cup.alive) "Tu equipo sigue en la copa" else "Tu equipo está eliminado", color = C.Dim)
                        }
                    }
                    val path = g.cupPath()
                    if (path.isNotEmpty()) item {
                        SectionTitle("Tu camino")
                        Panel { for (l in path) Text(l, fontSize = 13.sp, modifier = Modifier.padding(vertical = 3.dp), color = if (l.contains("⏳")) C.Gold else C.Text) }
                    }
                    g.cup.history.forEachIndexed { r, round ->
                        item { SectionTitle(Cup.roundNames[r]) }
                        item {
                            Panel {
                                for (f in round) {
                                    val h = g.clubs[f.home].name; val a = g.clubs[f.away].name
                                    val pen = if (f.penHome >= 0) " (pen ${f.penHome}-${f.penAway})" else ""
                                    val mine = f.home == g.userClubId || f.away == g.userClubId
                                    Text("$h ${f.homeGoals}-${f.awayGoals} $a$pen", fontSize = 13.sp,
                                        color = if (mine) C.Accent else C.Text,
                                        fontWeight = if (mine) FontWeight.Bold else FontWeight.Normal,
                                        modifier = Modifier.padding(vertical = 3.dp))
                                }
                            }
                        }
                    }
                }
                2 -> {
                    val sc = g.topScorers(tier, 15)
                    items(sc, key = { it.id }) { p ->
                        Panel {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(p.name, fontWeight = if (p.clubId == g.userClubId) FontWeight.Bold else FontWeight.Normal,
                                        color = if (p.clubId == g.userClubId) C.Accent else C.Text)
                                    Text(g.clubs[p.clubId].name, fontSize = 12.sp, color = C.Dim)
                                }
                                Text("${p.goals} ⚽  ${p.assists} 🅰")
                            }
                        }
                    }
                    if (sc.isEmpty()) item { Text("Aún no hay goles.", color = C.Dim) }
                }
                4 -> item { RankingPanel(g) }
                5 -> item { ExplorePanel(g) }
                6 -> item { NationsPanel(g) }
                7 -> item { IntlPanel(g) }
                else -> {
                    items(g.history.reversed()) { s ->
                        Panel {
                            Text("Temporada ${s.season} · ${g.divName(s.tier)}", fontWeight = FontWeight.Bold)
                            Text("${s.rank}º con ${s.points} pts · campeón ${s.champion}", fontSize = 13.sp, color = C.Dim)
                            Text("Copa: ${s.cupResult}", fontSize = 13.sp, color = C.Dim)
                            if (s.promoted) Text("Ascenso", color = C.Accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            if (s.relegated) Text("Descenso", color = C.Red, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (g.history.isEmpty()) item { Text("Aún no has terminado ninguna temporada.", color = C.Dim) }
                }
            }
        }
    }
}

// ================================================================ MÁS (club: finanzas, instalaciones, cantera...)

@Composable
fun CodePanel(vm: GameViewModel, g: Game) {
    val c = g.userClub
    val ctx = LocalContext.current
    Column {
        Panel {
            Text("Tu código de jugador", color = C.Dim, fontSize = 12.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(vm.playerCode, fontSize = 26.sp, fontWeight = FontWeight.Black, color = C.Gold)
                OutlinedButton(onClick = {
                    val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("codigo", vm.playerCode))
                    vm.toast = "Código copiado"
                }) { Text("Copiar") }
            }
            Text("Dáselo al administrador si quiere enviarte un regalo de dinero desde la consola.", color = C.Dim, fontSize = 12.sp)
        }
    }
}

@Composable
fun FinancePanel(vm: GameViewModel, g: Game) {
    val c = g.userClub
    Column {
        Panel {
            KeyValue("Caja", g.money(c.money), true)
            KeyValue("Ingresos semanales (patrocinio + TV + tienda)", g.money(c.lastIncome))
            KeyValue("Sueldos semanales", g.money(c.lastWages))
            KeyValue("Mantenimiento semanal", g.money(c.lastUpkeep))
            KeyValue("Taquilla esta temporada", g.money(c.seasonGate))
            KeyValue("Premios esta temporada", g.money(c.seasonPrize))
            KeyValue("Bonos de patrocinador", g.money(c.seasonBonus))
        }

    }
}

@Composable
fun CalendarPanel(vm: GameViewModel, g: Game) {
    val c = g.userClub
    val ctx = LocalContext.current
    var notify by remember { mutableStateOf(Notifier.enabled(ctx)) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.refreshReminder() }
    Column {
        SectionTitle("🔔 Avisos (llegan con la app cerrada)")
        Panel {
            @Composable
            fun Opt(title: String, hint: String, on: Boolean, set: (Boolean) -> Unit) {
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text(title); Text(hint, color = C.Dim, fontSize = 12.sp) }
                    Switch(checked = on, onCheckedChange = { v ->
                        set(v)
                        if (v && Build.VERSION.SDK_INT >= 33 &&
                            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                        ) permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        vm.refreshReminder()
                    })
                }
            }
            var nAuc by remember { mutableStateOf(Notifier.aucEnabled(ctx)) }
            var nDaily by remember { mutableStateOf(Notifier.dailyEnabled(ctx)) }
            Opt("Partidos", "Con tu rival, a la hora del partido (con partidos automáticos)", notify) { notify = it; Notifier.setEnabled(ctx, it) }
            Opt("Subastas por terminar", "10 minutos antes de que acabe una puja tuya", nAuc) { nAuc = it; Notifier.setAuc(ctx, it) }
            Opt("Recordatorio diario", "A las 7 pm si falta el premio diario o el entrenamiento", nDaily) { nDaily = it; Notifier.setDaily(ctx, it) }
            Text("Solo avisan: nada se juega ni se gasta hasta que abras la app. Un aviso por ausencia.", color = C.Dim, fontSize = 11.sp)
        }
        SectionTitle("Calendario de partidos")
        Panel {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f)) {
                    Text("Partidos automáticos", fontWeight = FontWeight.Bold)
                    Text("Se juegan solos, uno cada cierto tiempo", color = C.Dim, fontSize = 13.sp)
                }
                Switch(checked = g.autoMode, onCheckedChange = { on -> vm.act { it.setAuto(on, it.intervalHours()) } })
            }
            if (g.autoMode) {
                Spacer(Modifier.height(10.dp))
                Text("Un partido cada…", color = C.Dim, fontSize = 13.sp)
                ChipRow(listOf(1, 3, 7, 12, 24), g.intervalHours(), { "$it h" }) { h -> vm.act { it.setAuto(true, h) } }
                val seasonHours = 23 * g.intervalHours()
                Text(
                    "Una temporada (23 jornadas) dura ≈ " +
                        (if (seasonHours >= 48) "${"%.1f".format(seasonHours / 24.0)} días" else "$seasonHours horas") + ".",
                    fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp)
                )
                Text(
                    "Si no abres la app, los partidos que tocaron se juegan al volver (hasta una temporada). " +
                        "Usa el reloj del teléfono y se guarda tu alineación automática.",
                    fontSize = 12.sp, color = C.Dim, modifier = Modifier.padding(top = 4.dp)
                )
            } else {
                Text("Modo manual: tú decides cuándo jugar con el botón Jugar.", fontSize = 12.sp, color = C.Dim,
                    modifier = Modifier.padding(top = 6.dp))
            }
        }

    }
}

@Composable
fun TicketsPanel(vm: GameViewModel, g: Game) {
    val c = g.userClub
    Column {
        SectionTitle("Entradas")
        Panel {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Precio: €${c.ticketPrice}", fontWeight = FontWeight.Bold)
                Row {
                    OutlinedButton(onClick = { vm.act { it.setTicketPrice(c.ticketPrice - 1) } }) { Text("−") }
                    HSpace()
                    OutlinedButton(onClick = { vm.act { it.setTicketPrice(c.ticketPrice + 1) } }) { Text("+") }
                }
            }
            val att = g.attendance(c)
            Text("Asistencia esperada: $att de ${c.capacity}", fontSize = 13.sp, color = C.Dim)
            Text("Entradas ${g.money(att * c.ticketPrice)} · VIP ${g.money(g.vipIncome(c, att))} · Gastronomía ${g.money(g.foodIncome(c, att))}", fontSize = 12.sp, color = C.Dim)
            Text("Total por partido en casa: ${g.money(g.gateIncome(c, att))}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = C.Accent)
            Text("Subir el precio da más por entrada pero llena menos el estadio.", fontSize = 12.sp, color = C.Dim)
        }

    }
}

@Composable
fun FacilitiesPanel(vm: GameViewModel, g: Game) {
    val c = g.userClub
    Column {
        SectionTitle("Instalaciones")
        for (f in Facility.values()) {
            val lvl = Economy.level(c, f)
            Panel {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${f.label} · nivel $lvl/${f.maxLevel}", fontWeight = FontWeight.Bold)
                        Text(when (f) {
                            Facility.STADIUM -> "Capacidad ${c.capacity}"
                            Facility.TRAINING -> "Los jugadores mejoran más rápido"
                            Facility.YOUTH -> "Mejores promesas cada temporada"
                            Facility.SCOUT -> "Ves el potencial real de los rivales"
                        }, fontSize = 12.sp, color = C.Dim)
                    }
                    if (g.canUpgrade(f)) Button(onClick = { vm.doAction { it.upgrade(f) } }) { Text(g.money(Economy.upgradeCost(c, f))) }
                    else Tag("MÁX", C.CardHi, C.Gold)
                }
            }
        }

    }
}

@Composable
fun AcademyPanel(vm: GameViewModel, g: Game) {
    val c = g.userClub
    Column {
        SectionTitle("Cantera")
        val typ = g.youthTypical()
        Panel {
            Text("Academia nivel ${c.youthLevel} · llegan promesas nuevas cada temporada a tu equipo Sub-20 + las que crees tú", fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${typ.first}–${typ.last}", fontSize = 26.sp, fontWeight = FontWeight.Black)
                    Text("Potencial típico", color = C.Dim, fontSize = 12.sp)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${"%.0f".format(g.youthJewelProb() * 100)}%", fontSize = 26.sp, fontWeight = FontWeight.Black, color = C.Gold)
                    Text("Prob. de joya (80+)", color = C.Dim, fontSize = 12.sp)
                }
            }
            Text("Para crear un juvenil ve a Equipo → Crear juvenil.", fontSize = 12.sp, color = C.Dim,
                modifier = Modifier.padding(top = 8.dp))
        }

    }
}

@Composable
fun TrainingSettingsPanel(vm: GameViewModel, g: Game) {
    val c = g.userClub
    Column {
        SectionTitle("Entrenamiento")
        Panel {
            val bx = Events.boostsAt(vm.events, System.currentTimeMillis())
            if (bx.trainingXp > 1.0) {
                Tag("⚡ Evento activo: experiencia ×${if (bx.trainingXp == Math.floor(bx.trainingXp)) bx.trainingXp.toInt().toString() else "%.1f".format(bx.trainingXp)}", Color(0x33F5B83D), C.Gold)
                Spacer(Modifier.height(8.dp))
            }
            Text("Intensidad", color = C.Dim, fontSize = 13.sp)
            ChipRow(Intensity.values().toList(), c.intensity, { it.label }) { i -> vm.act { it.setTraining(i, c.focus) } }
            Spacer(Modifier.height(8.dp))
            Text("Enfoque", color = C.Dim, fontSize = 13.sp)
            ChipRow(listOf<Pos?>(null) + Pos.values().toList(), c.focus, { it?.label ?: "Ninguno" }) { f ->
                vm.act { it.setTraining(c.intensity, f) }
            }
            Text("Entrena cada día desde Equipo → Entrenar: ahí se gana el XP. Intensa da más XP pero cansa y arriesga lesiones.", fontSize = 12.sp, color = C.Dim,
                modifier = Modifier.padding(top = 6.dp))
        }

    }
}

@Composable
fun SponsorPanel(vm: GameViewModel, g: Game) {
    val c = g.userClub
    Column {
        SectionTitle("Patrocinio")
        val sp = c.sponsor
        if (sp != null) Panel {
            Text(sp.name, fontWeight = FontWeight.Bold)
            Text("${g.money(sp.weekly)}/sem · bono por victoria ${g.money(sp.winBonus)} · ${sp.weeksLeft} sem. restantes", fontSize = 13.sp, color = C.Dim)
        } else {
            if (g.sponsorOffers.isEmpty()) Text("Sin ofertas por ahora.", color = C.Dim)
            g.sponsorOffers.forEachIndexed { i, s ->
                Panel {
                    Text(s.name, fontWeight = FontWeight.Bold)
                    Text("${g.money(s.weekly)}/sem · bono por victoria ${g.money(s.winBonus)} · ${s.weeksLeft} sem.", fontSize = 13.sp, color = C.Dim)
                    Button(onClick = { vm.doAction { it.chooseSponsor(i) } }, modifier = Modifier.padding(top = 6.dp)) { Text("Firmar") }
                }
            }
        }

    }
}



@Composable
private fun StatTile(label: String, value: String, fraction: Float, color: Color, modifier: Modifier = Modifier) {
    Column(modifier.clip(RoundedCornerShape(18.dp)).background(C.Card).border(1.dp, C.Line, RoundedCornerShape(18.dp)).padding(12.dp)) {
        Text(label, color = C.Dim, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        Text(value, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, fontFamily = Display)
        SmallBar(fraction.coerceIn(0f, 1f), color, Modifier.fillMaxWidth(), 5)
    }
}
