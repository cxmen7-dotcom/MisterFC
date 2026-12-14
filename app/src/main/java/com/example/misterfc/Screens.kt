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
import com.example.misterfc.engine.Club
import com.example.misterfc.engine.Cup
import com.example.misterfc.engine.Economy
import com.example.misterfc.engine.Events
import com.example.misterfc.engine.GameEvent
import com.example.misterfc.engine.Facility
import com.example.misterfc.engine.Formation
import com.example.misterfc.engine.Game
import com.example.misterfc.engine.Intensity
import com.example.misterfc.engine.Player
import com.example.misterfc.engine.Pos
import com.example.misterfc.engine.Sim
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

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Text("Temp. ${g.season} · ${g.currentSlotLabel()}", color = C.Dim, fontSize = 14.sp,
            modifier = Modifier.padding(top = 14.dp, bottom = 8.dp))

        // Tarjeta del club
        Box(
            Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(RoundedCornerShape(28.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF3B1E26), C.Card))).padding(18.dp)
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ClubBadge(c.name, c.id, 68.dp, vm.crest)
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text(c.name, fontSize = 24.sp, fontWeight = FontWeight.Black)
                        Text("DT ${g.managerName} · División ${c.tier}", color = C.Dim)
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill("💰 ${g.money(c.money)}", C.Gold)
                    Pill("🤝 ${g.boardConfidence}%", C.Accent)
                }
                Spacer(Modifier.height(8.dp))
                Pill("🏆 ${rank}º en División ${c.tier}")
                Spacer(Modifier.height(8.dp))
                Text("Objetivo: ${g.objectiveText()}", color = C.Dim, fontSize = 13.sp)
            }
        }

        // Eventos activos y próximos (programados desde la consola)
        val clock by produceState(System.currentTimeMillis()) { while (true) { delay(30_000); value = System.currentTimeMillis() } }
        for (e in vm.events.filter { it.activeAt(clock) }) EventBanner(e, clock, false)
        for (e in vm.events.filter { it.start > clock && it.start - clock < 48 * 3_600_000L }.sortedBy { it.start }.take(2))
            EventBanner(e, clock, true)

        // Próximo partido
        Box(
            Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(RoundedCornerShape(28.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF3B1E26), Color(0xFF123B2B)))).padding(18.dp)
        ) {
            Column {
                val where = if (next != null && next.opponentId >= 0) (if (next.home) " · Local" else " · Visitante") else ""
                Text("Próximo · ${g.currentSlotLabel()}$where", color = C.Dim, fontSize = 14.sp)
                Spacer(Modifier.height(14.dp))
                if (next != null && next.playing && next.opponentId >= 0) {
                    val o = g.clubs[next.opponentId]
                    val oRank = table.indexOfFirst { it.clubId == o.id } + 1
                    val oPts = table.firstOrNull { it.clubId == o.id }?.points ?: 0
                    val myPts = table.firstOrNull { it.clubId == c.id }?.points ?: 0
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically) {
                        TeamCol(c, rank, myPts, vm.crest)
                        Text("VS", fontSize = 22.sp, fontWeight = FontWeight.Black, color = C.Dim)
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
                        colors = ButtonDefaults.buttonColors(containerColor = C.Text, contentColor = C.Bg)
                    ) { Text("Ver previa", fontWeight = FontWeight.Bold) }
                    Button(
                        onClick = { go(1) }, modifier = Modifier.weight(1f).height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = C.CardHi, contentColor = C.Text)
                    ) { Text("Táctica", fontWeight = FontWeight.Bold) }
                }
                Spacer(Modifier.height(10.dp))
                if (g.autoMode) {
                    OutlinedButton(onClick = { vm.play() }, modifier = Modifier.fillMaxWidth().height(50.dp)) {
                        Text("Adelantar partido (jugar ahora)", fontWeight = FontWeight.Bold)
                    }
                    Text("Los partidos se juegan solos a su hora, incluso si la app estaba cerrada: al abrirla se ponen al día.",
                        color = C.Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                } else {
                    Button(onClick = { vm.play() }, modifier = Modifier.fillMaxWidth().height(54.dp)) {
                        Text(if (next?.playing == false) "Simular ronda" else "Jugar", fontWeight = FontWeight.Black, fontSize = 17.sp)
                    }
                }
                val left = (g.adEvery - g.matchesSinceAd).coerceAtLeast(0)
                Text(
                    if (left == 0) "Anuncio tras el próximo partido" else "Próximo anuncio en $left partido(s)",
                    color = C.Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)
                )
            }
        }

        // Siguiente paso
        val unavailable = c.players.count { !it.available }
        val expiring = c.players.count { it.contract <= 1 }
        val step: Triple<String, String, Int> = when {
            g.offers.isNotEmpty() -> Triple("💰", "Responde a las ${g.offers.size} oferta(s) que esperan por tus jugadores", 2)
            c.sponsor == null -> Triple("🤝", "Elige un patrocinador para tu club", 4)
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

        SectionTitle("Noticias")
        for (n in g.news.take(8)) Text("• $n", fontSize = 13.sp, color = C.Dim, modifier = Modifier.padding(vertical = 2.dp))
        Spacer(Modifier.height(20.dp))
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
        ClubBadge(club.name, club.id, 64.dp, crest)
        Spacer(Modifier.height(6.dp))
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
fun SquadScreen(vm: GameViewModel, g: Game) {
    val c = g.userClub
    var showTactics by remember { mutableStateOf(false) }
    var openPlayer by remember { mutableIntStateOf(-1) }
    var pickSlot by remember { mutableIntStateOf(-1) }
    val xi = g.resolveLineup(c)
    val xiIds = xi.map { it.id }.toSet()
    val slots = c.formation.slots()

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                ScreenTitle("Equipo")
                Button(
                    onClick = { showTactics = !showTactics },
                    colors = ButtonDefaults.buttonColors(containerColor = if (showTactics) C.Accent else C.CardHi,
                        contentColor = if (showTactics) Color(0xFF05120C) else C.Text)
                ) { Text("Táctica ${c.formation.label}") }
            }
        }
        if (showTactics) item {
            Panel {
                Text("Formación", color = C.Dim, fontSize = 13.sp)
                ChipRow(Formation.values().toList(), c.formation, { it.label }) { f -> vm.act { it.setFormation(f) } }
                Spacer(Modifier.height(8.dp))
                Text("Estilo de juego", color = C.Dim, fontSize = 13.sp)
                ChipRow(Style.values().toList(), c.style, { it.label }) { s -> vm.act { it.setStyle(s) } }
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Cambios automáticos por cansancio")
                    Switch(checked = c.autoSubs, onCheckedChange = { b -> vm.act { it.setAutoSubs(b) } })
                }
                SectionTitle("Once inicial (toca un puesto para cambiarlo)")
                for (i in xi.indices) {
                    val p = xi[i]
                    Row(Modifier.fillMaxWidth().clickable { pickSlot = i }.padding(vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        PosChip(slots[i])
                        Spacer(Modifier.width(10.dp))
                        Text(p.name, Modifier.weight(1f), fontWeight = if (p.pos == slots[i]) FontWeight.Normal else FontWeight.Bold)
                        Text(if (p.available) "" else "🩹 ", fontSize = 13.sp)
                        RatingBadge(p.ovr, 34.dp)
                    }
                    HorizontalDivider(color = C.Line)
                }
                TextButton(onClick = { vm.act { it.resetLineup() } }) { Text("Alineación automática") }
            }
        }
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
    }

    if (pickSlot >= 0) {
        val slot = slots[pickSlot]
        val cands = c.players.sortedWith(compareBy({ !it.available }, { -Sim.eff(it, slot, it.fitness.toDouble()) }))
        AlertDialog(
            onDismissRequest = { pickSlot = -1 },
            confirmButton = { TextButton(onClick = { pickSlot = -1 }) { Text("Cerrar") } },
            title = { Text("Puesto: ${slot.label}") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    for (p in cands) Row(
                        Modifier.fillMaxWidth().clickable {
                            val id = p.id; val s = pickSlot
                            vm.act { it.setLineupSlot(s, id) }; pickSlot = -1
                        }.padding(vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PosChip(p.pos)
                        Spacer(Modifier.width(10.dp))
                        Text(p.name, Modifier.weight(1f))
                        Text(if (p.available) "" else "🩹 ", fontSize = 13.sp)
                        RatingBadge(p.ovr, 32.dp)
                    }
                }
            }
        )
    }
    if (openPlayer >= 0) PlayerDialog(vm, g, openPlayer) { openPlayer = -1 }
}

@Composable
private fun PlayerCard(g: Game, p: Player, inXI: Boolean, onClick: () -> Unit) {
    Panel(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(p.name, fontWeight = FontWeight.Bold, fontSize = 17.sp, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (inXI) { Spacer(Modifier.width(6.dp)); Tag("XI", C.Text, C.Bg) }
                    if (p.listedPrice > 0) { Spacer(Modifier.width(6.dp)); Tag("EN VENTA", Color(0x33F5B83D), C.Gold) }
                }
                Spacer(Modifier.height(5.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PosChip(p.pos)
                    Spacer(Modifier.width(8.dp))
                    Text("${p.age} años", color = C.Dim)
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                RatingBadge(p.ovr)
                Spacer(Modifier.height(4.dp))
                Text("💰 ${g.money(Economy.value(p))}", color = C.Dim, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(10.dp))
        FitnessBar(p.fitness)
        if (p.injured > 0 || p.suspended > 0 || p.contract <= 1) {
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (p.injured > 0) Tag("🩹 Lesión ${p.injured} sem.", Color(0x33E5484D), C.Red)
                if (p.suspended > 0) Tag("🟥 Sancionado ${p.suspended}", Color(0x33E5484D), C.Red)
                if (p.contract <= 1) Tag("Contrato ${p.contract}t", Color(0x33F5B83D), C.Gold)
            }
        }
    }
}

@Composable
fun PlayerDialog(vm: GameViewModel, g: Game, id: Int, onClose: () -> Unit) {
    val p = g.userClub.players.firstOrNull { it.id == id }
    if (p == null) { onClose(); return }
    var confirm by remember { mutableStateOf("") }
    val value = Economy.value(p)
    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = { TextButton(onClick = onClose) { Text("Cerrar") } },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RatingBadge(p.ovr, 44.dp)
                Spacer(Modifier.width(12.dp))
                Text(p.name)
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                KeyValue("Posición / edad", "${p.pos.label} · ${p.age}")
                KeyValue("Nivel / potencial", "${p.ovr} / ${p.pot}")
                KeyValue("Valor", g.money(value))
                KeyValue("Sueldo", "${g.money(p.wage)}/sem")
                KeyValue("Contrato", "${p.contract} temporada(s)")
                KeyValue("Goles / asist. / partidos", "${p.goals} / ${p.assists} / ${p.apps}")
                if (p.listedPrice > 0) KeyValue("En venta por", g.money(p.listedPrice), true)
                Spacer(Modifier.height(8.dp))
                if (p.contract <= 2) OutlinedButton(onClick = {
                    vm.doAction { it.renew(id, 3) }; onClose()
                }, modifier = Modifier.fillMaxWidth()) { Text("Renovar 3 temp. (${g.money(g.renewalWage(p))}/sem)") }
                OutlinedButton(onClick = {
                    vm.act { if (p.listedPrice > 0) it.listPlayer(id, 0) else it.listPlayer(id, (value * 1.1).toInt()) }
                    onClose()
                }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (p.listedPrice > 0) "Quitar de la lista de transferibles" else "Poner en venta (${g.money((value * 1.1).toInt())})")
                }
                OutlinedButton(onClick = { confirm = "sell" }, modifier = Modifier.fillMaxWidth()) {
                    Text("Vender ya por ${g.money(g.sellNowValue(p))}")
                }
                OutlinedButton(onClick = { confirm = "release" }, modifier = Modifier.fillMaxWidth()) {
                    Text("Liberar (indemnización ${g.money(g.releaseCost(p))})")
                }
            }
        }
    )
    if (confirm == "sell") ConfirmDialog("Vender a ${p.name}", "Se vende al mercado por ${g.money(g.sellNowValue(p))}.", "Vender",
        { vm.doAction { it.sellNow(id) } }, { confirm = ""; onClose() })
    if (confirm == "release") ConfirmDialog("Liberar a ${p.name}", "Pagas ${g.money(g.releaseCost(p))} y queda libre.", "Liberar",
        { vm.doAction { it.release(id) } }, { confirm = ""; onClose() })
}

// ================================================================ MERCADO

@Composable
fun MarketScreen(vm: GameViewModel, g: Game) {
    var main by remember { mutableIntStateOf(0) }
    var src by remember { mutableIntStateOf(0) }
    var pos by remember { mutableStateOf<Pos?>(null) }
    var maxPrice by remember { mutableIntStateOf(150_000) }
    var query by remember { mutableStateOf("") }
    var offerFor by remember { mutableIntStateOf(-1) }
    var openPlayer by remember { mutableIntStateOf(-1) }
    var sellId by remember { mutableIntStateOf(-1) }
    val c = g.userClub

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
            ScreenTitle("Mercado")
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(bottom = 8.dp)) {
                Text("Tu saldo", color = C.Dim, fontSize = 13.sp)
                Text("💰 ${g.money(c.money)}", color = C.Gold, fontWeight = FontWeight.Black, fontSize = 20.sp)
            }
        }
        SegTabs(listOf("Comprar", "Vender", "Ofertas (${g.offers.size})"), main) { main = it }

        when (main) {
            0 -> {
                ChipRow(listOf(0, 1), src, { if (it == 0) "En venta" else "Agentes libres (${g.freeAgents.size})" }) { src = it }
                Spacer(Modifier.height(6.dp))
                ChipRow(listOf<Pos?>(null) + Pos.values().toList(), pos, { it?.label ?: "Todas" }) { pos = it }
                if (src == 0 && query.isBlank()) {
                    Spacer(Modifier.height(6.dp))
                    ChipRow(listOf(30_000, 80_000, 150_000, 500_000, 2_000_000, 50_000_000), maxPrice, { "≤ " + g.money(it) }) { maxPrice = it }
                }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    query, { query = it }, placeholder = { Text("Buscar por nombre…") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)
                )
                val q = query.trim().lowercase()
                if (src == 0) {
                    val list = remember(vm.tick, pos, maxPrice, q) {
                        if (q.isEmpty()) g.marketSearch(pos, maxPrice, 0, 45)
                        else g.clubs.filter { !it.isUser }.flatMap { it.players }
                            .filter { (pos == null || it.pos == pos) && it.name.lowercase().contains(q) }
                            .sortedByDescending { it.ovr }.take(60)
                    }
                    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 8.dp)) {
                        items(list, key = { it.id }) { p ->
                            val pr = g.scoutedPotential(p)
                            Panel {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(p.name, fontWeight = FontWeight.Bold, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Spacer(Modifier.height(4.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            PosChip(p.pos); Spacer(Modifier.width(8.dp)); Text("${p.age} años", color = C.Dim)
                                        }
                                        Text("${g.clubs[p.clubId].name} · pot ${pr.first}-${pr.last}", color = C.Dim, fontSize = 12.sp,
                                            modifier = Modifier.padding(top = 4.dp))
                                    }
                                    RatingBadge(p.ovr)
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column {
                                        Text("💰 ${g.money(g.askingPrice(p))}", color = C.Gold, fontWeight = FontWeight.Bold)
                                        Text("Valor ${g.money(Economy.value(p))}", color = C.Dim, fontSize = 12.sp)
                                    }
                                    Button(onClick = { offerFor = p.id }) { Text("Ofertar") }
                                }
                            }
                        }
                        if (list.isEmpty()) item { Text("Sin resultados con estos filtros.", color = C.Dim) }
                    }
                } else {
                    val list = remember(vm.tick, pos, q) {
                        g.freeAgentSearch(pos).filter { q.isEmpty() || it.name.lowercase().contains(q) }
                    }
                    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 8.dp)) {
                        items(list, key = { it.id }) { p ->
                            Panel {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(p.name, fontWeight = FontWeight.Bold, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Spacer(Modifier.height(4.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            PosChip(p.pos); Spacer(Modifier.width(8.dp)); Text("${p.age} años", color = C.Dim)
                                        }
                                    }
                                    RatingBadge(p.ovr)
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column {
                                        Text("Pide ${g.money(Economy.wageFor(p))}/sem", color = C.Gold, fontWeight = FontWeight.Bold)
                                        Text("Valor ${g.money(Economy.value(p))}", color = C.Dim, fontSize = 12.sp)
                                    }
                                    Button(onClick = { vm.doAction { it.signFreeAgent(p.id) } }) { Text("Fichar") }
                                }
                            }
                        }
                        if (list.isEmpty()) item { Text("No hay agentes libres con ese filtro.", color = C.Dim) }
                    }
                }
            }
            1 -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 8.dp)) {
                item { Text("Tu plantilla: ${c.players.size}/30 · toca un jugador para más opciones", color = C.Dim, fontSize = 13.sp) }
                items(c.players.sortedByDescending { Economy.value(it) }, key = { it.id }) { p ->
                    Panel(onClick = { openPlayer = p.id }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(p.name, fontWeight = FontWeight.Bold, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    PosChip(p.pos); Spacer(Modifier.width(8.dp)); Text("${p.age} años", color = C.Dim)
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
            else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 8.dp)) {
                items(g.offers.toList(), key = { it.id }) { o ->
                    val pl = g.findPlayer(o.playerId)
                    Panel {
                        Text("${g.clubs[o.fromClubId].name} ofrece 💰 ${g.money(o.fee)}", fontWeight = FontWeight.Bold, color = C.Gold)
                        Text("por ${pl?.name ?: "?"} (${pl?.ovr ?: 0}) · vence en ${o.weeksLeft} sem.", fontSize = 13.sp, color = C.Dim)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { vm.doAction { it.respondOffer(o.id, true) } }) { Text("Aceptar") }
                            OutlinedButton(onClick = { vm.doAction { it.respondOffer(o.id, false) } }) { Text("Rechazar") }
                        }
                    }
                }
                if (g.offers.isEmpty()) item {
                    Text("Sin ofertas. Pon jugadores en venta desde la pestaña Vender para recibirlas.", color = C.Dim)
                }
            }
        }
    }

    if (offerFor >= 0) {
        val p = g.findPlayer(offerFor)
        if (p == null) offerFor = -1 else OfferDialog(vm, g, p) { offerFor = -1 }
    }
    if (openPlayer >= 0) PlayerDialog(vm, g, openPlayer) { openPlayer = -1 }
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
    var text by remember { mutableStateOf(g.askingPrice(p).toString()) }
    var msg by remember { mutableStateOf("") }
    val pr = g.scoutedPotential(p)
    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = {
            Button(onClick = {
                val fee = text.toIntOrNull() ?: 0
                val r = vm.doAction { it.makeOffer(p.id, fee) }
                if (r != null) { if (r.accepted) onClose() else { msg = r.message; if (r.counter > 0) text = r.counter.toString() } }
            }) { Text("Ofertar") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancelar") } },
        title = { Text(p.name) },
        text = {
            Column {
                Text("${p.pos.label} · ${p.age} años · nivel ${p.ovr} · pot ${pr.first}-${pr.last}")
                Text("Club: ${g.clubs[p.clubId].name}", color = C.Dim)
                Text("Precio orientativo: ${g.money(g.askingPrice(p))}", color = C.Dim)
                OutlinedTextField(text, { text = it.filter(Char::isDigit) }, label = { Text("Tu oferta (€)") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                if (msg.isNotEmpty()) Text(msg, color = C.Red, modifier = Modifier.padding(top = 6.dp))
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
        SegTabs(listOf("Tabla", "Copa", "Goles", "Historial"), view) { view = it }
        if (view == 0 || view == 2) {
            ChipRow(listOf(1, 2, 3, 4), tier, { "División $it" }) { tier = it }
            Spacer(Modifier.height(6.dp))
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
            when (view) {
                0 -> item {
                    val tab = g.standings(tier)
                    Panel {
                        Row(Modifier.fillMaxWidth()) {
                            Text("#  Club", Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 12.sp, color = C.Dim)
                            Text("PJ  G  E  P   DG  Pts", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = C.Dim)
                        }
                        HorizontalDivider(Modifier.padding(vertical = 6.dp), color = C.Line)
                        tab.forEachIndexed { i, s ->
                            val club = g.clubs[s.clubId]
                            val color = when {
                                club.isUser -> C.Accent
                                tier > 1 && i < 2 -> Color(0xFF6FD08C)
                                tier < 4 && i >= tab.size - 2 -> C.Red
                                else -> C.Text
                            }
                            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                                Text("${i + 1}  ${club.name}", Modifier.weight(1f), color = color, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    fontWeight = if (club.isUser) FontWeight.Bold else FontWeight.Normal, fontSize = 13.sp)
                                Text("${s.played}  ${s.won}  ${s.drawn}  ${s.lost}  ${if (s.gd > 0) "+" else ""}${s.gd}  ${s.points}",
                                    fontSize = 13.sp, color = color, fontWeight = FontWeight.Bold)
                            }
                        }
                        Text("Verde: ascenso · Rojo: descenso", fontSize = 11.sp, color = C.Dim, modifier = Modifier.padding(top = 6.dp))
                    }
                }
                1 -> {
                    item {
                        Panel {
                            if (g.cup.winnerId >= 0) Text("Campeón de copa: ${g.clubs[g.cup.winnerId].name}", fontWeight = FontWeight.Bold)
                            else Text("Equipos vivos: ${g.cup.alive.size}", fontWeight = FontWeight.Bold)
                            Text(if (g.userClubId in g.cup.alive) "Tu equipo sigue en la copa" else "Tu equipo está eliminado", color = C.Dim)
                        }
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
                else -> {
                    items(g.history.reversed()) { s ->
                        Panel {
                            Text("Temporada ${s.season} · División ${s.tier}", fontWeight = FontWeight.Bold)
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

/** Misma fórmula que usa el motor para generar juveniles: potencial mínimo/máximo y probabilidad de "joya" (80+). */
private fun youthOdds(level: Int): Triple<Int, Int, Double> {
    var lo = 99; var hi = 0; var n = 0; var gems = 0
    for (a in -4..6) for (b in 0..14) {
        val pot = minOf(95, 28 + 3 * level + a + 18 + 4 * level + b)
        lo = minOf(lo, pot); hi = maxOf(hi, pot); n++
        if (pot >= 80) gems++
    }
    return Triple(lo, hi, 100.0 * gems / n)
}

@Composable
fun MoreScreen(vm: GameViewModel, g: Game) {
    val c = g.userClub
    var confirmNew by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    var notify by remember { mutableStateOf(Notifier.enabled(ctx)) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.refreshReminder() }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        ScreenTitle("Club")

        Panel {
            KeyValue("Caja", g.money(c.money), true)
            KeyValue("Ingresos semanales (patrocinio + TV)", g.money(c.lastIncome))
            KeyValue("Sueldos semanales", g.money(c.lastWages))
            KeyValue("Mantenimiento semanal", g.money(c.lastUpkeep))
            KeyValue("Taquilla esta temporada", g.money(c.seasonGate))
            KeyValue("Premios esta temporada", g.money(c.seasonPrize))
            KeyValue("Bonos de patrocinador", g.money(c.seasonBonus))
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
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text("Avisarme cuando toque un partido")
                        Text("Notificación a la hora del partido (un aviso por ausencia)", color = C.Dim, fontSize = 12.sp)
                    }
                    Switch(checked = notify, onCheckedChange = { on ->
                        notify = on
                        Notifier.setEnabled(ctx, on)
                        if (on && Build.VERSION.SDK_INT >= 33 &&
                            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                        ) permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        vm.refreshReminder()
                    })
                }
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

        SectionTitle("Escudo del club")
        CrestPanel(vm, c)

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
            Text("Asistencia esperada: $att de ${c.capacity} → ${g.money(att * c.ticketPrice)} por partido en casa", fontSize = 13.sp, color = C.Dim)
            Text("Subir el precio da más por entrada pero llena menos el estadio.", fontSize = 12.sp, color = C.Dim)
        }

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

        SectionTitle("Cantera")
        val odds = youthOdds(c.youthLevel)
        Panel {
            Text("Academia nivel ${c.youthLevel} · 3 juveniles nuevos cada temporada", fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${odds.first}–${odds.second}", fontSize = 26.sp, fontWeight = FontWeight.Black)
                    Text("Potencial típico", color = C.Dim, fontSize = 12.sp)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${"%.0f".format(odds.third)}%", fontSize = 26.sp, fontWeight = FontWeight.Black, color = C.Gold)
                    Text("Prob. de joya (80+)", color = C.Dim, fontSize = 12.sp)
                }
            }
            Text("Sube el nivel de la cantera para mejorar estas cifras.", fontSize = 12.sp, color = C.Dim,
                modifier = Modifier.padding(top = 8.dp))
        }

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
            Text("Más intensidad: mejoran más rápido y se recuperan peor; hay más riesgo de lesión.", fontSize = 12.sp, color = C.Dim,
                modifier = Modifier.padding(top = 6.dp))
        }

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

        Spacer(Modifier.height(16.dp))
        TextButton(onClick = { confirmNew = true }) { Text("Empezar una carrera nueva", color = C.Dim) }
        Spacer(Modifier.height(24.dp))
    }
    if (confirmNew) ConfirmDialog("Carrera nueva", "Se borrará tu partida actual. ¿Seguro?", "Borrar y empezar",
        { vm.newCareer() }, { confirmNew = false })
}
