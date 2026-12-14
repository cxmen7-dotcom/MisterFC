@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.misterfc

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.misterfc.engine.Cup
import com.example.misterfc.engine.Economy
import com.example.misterfc.engine.Facility
import com.example.misterfc.engine.Formation
import com.example.misterfc.engine.Game
import com.example.misterfc.engine.Intensity
import com.example.misterfc.engine.Player
import com.example.misterfc.engine.Pos
import com.example.misterfc.engine.Sim
import com.example.misterfc.engine.Style

private fun statusText(p: Player): String = when {
    p.injured > 0 -> "🩹 ${p.injured} sem."
    p.suspended > 0 -> "🟥 sanc. ${p.suspended}"
    p.fitness < 60 -> "😮‍💨 ${p.fitness}%"
    else -> ""
}

// ================================================================ INICIO

@Composable
fun HomeScreen(vm: GameViewModel, g: Game) {
    val c = g.userClub
    val next = g.nextInfo()
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        Text(c.name, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
        Text("Temporada ${g.season} · División ${c.tier} · DT ${g.managerName}", color = Color.Gray)

        InfoCard {
            KeyValue("Caja", g.money(c.money), true)
            KeyValue("Confianza de la directiva", "${g.boardConfidence}%")
            KeyValue("Objetivo", g.objectiveText())
        }

        InfoCard {
            Text("Próximo compromiso", color = Color.Gray, fontSize = 13.sp)
            Text(g.currentSlotLabel(), fontWeight = FontWeight.Bold, fontSize = 18.sp)
            if (next != null) {
                if (!next.playing) {
                    Text("Tu equipo ya fue eliminado de la copa. Esta ronda se simula sin ti.")
                } else if (next.opponentId >= 0) {
                    val o = g.clubs[next.opponentId]
                    val oppStr = remember(vm.tick) { g.teamStrength(o) }
                    Text("${if (next.home) "Local" else "Visitante"} vs ${o.name} (nivel ${"%.1f".format(oppStr)})")
                    val myStr = remember(vm.tick) { g.teamStrength(c) }
                    Text("Tu nivel: ${"%.1f".format(myStr)}", color = Color.Gray, fontSize = 13.sp)
                } else {
                    Text("Sorteo de copa: tu rival se define al jugar.")
                }
            }
            Spacer(Modifier.height(8.dp))
            Button(onClick = { vm.play() }, modifier = Modifier.fillMaxWidth()) {
                Text(if (next?.playing == false) "Simular ronda" else "Jugar")
            }
            val left = (g.adEvery - g.matchesSinceAd).coerceAtLeast(0)
            Text(
                if (left == 0) "Anuncio pendiente tras el próximo partido" else "Próximo anuncio en $left partido(s)",
                color = Color.Gray, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (g.offers.isNotEmpty()) InfoCard {
            Text("💰 Tienes ${g.offers.size} oferta(s) por tus jugadores. Míralas en Mercado > Ofertas.")
        }
        if (c.sponsor == null) InfoCard {
            Text("⚠ No tienes patrocinador. Elige uno en la pestaña Club.", color = Color(0xFFB00020))
        }
        val hurt = c.players.filter { it.injured > 0 }
        if (hurt.isNotEmpty()) InfoCard {
            Text("🩹 Lesionados: " + hurt.joinToString { "${it.name} (${it.injured})" }, fontSize = 13.sp)
        }

        SectionTitle("Noticias")
        for (n in g.news.take(8)) Text("• $n", fontSize = 13.sp, modifier = Modifier.padding(vertical = 2.dp))
        Spacer(Modifier.height(16.dp))
        TextButton(onClick = { vm.newCareer() }) { Text("Empezar una carrera nueva", color = Color.Gray, fontSize = 12.sp) }
    }
}

// ================================================================ PLANTILLA

@Composable
fun SquadScreen(vm: GameViewModel, g: Game) {
    val c = g.userClub
    var openPlayer by remember { mutableIntStateOf(-1) }
    var pickSlot by remember { mutableIntStateOf(-1) }
    val xi = g.resolveLineup(c)
    val slots = c.formation.slots()

    LazyColumn(Modifier.fillMaxWidth()) {
        item {
            SectionTitle("Táctica")
            ChipRow(Formation.values().toList(), c.formation, { it.label }) { f -> vm.act { it.setFormation(f) } }
            Spacer(Modifier.height(6.dp))
            ChipRow(Style.values().toList(), c.style, { it.label }) { s -> vm.act { it.setStyle(s) } }
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Cambios automáticos por cansancio")
                Switch(checked = c.autoSubs, onCheckedChange = { b -> vm.act { it.setAutoSubs(b) } })
            }
            SectionTitle("Once inicial (toca para cambiar)")
        }
        items(xi.indices.toList()) { i ->
            val p = xi[i]
            Row(Modifier.fillMaxWidth().clickable { pickSlot = i }.padding(vertical = 5.dp),
                horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${slots[i].label}  ${p.name}", fontWeight = if (p.pos == slots[i]) FontWeight.Normal else FontWeight.Bold)
                Text("${p.ovr}  ${statusText(p)}")
            }
            HorizontalDivider()
        }
        item {
            TextButton(onClick = { vm.act { it.resetLineup() } }) { Text("Alineación automática") }
            SectionTitle("Plantilla completa (${c.players.size})")
        }
        items(c.players.sortedWith(compareBy({ it.pos.ordinal }, { -it.ovr }))) { p ->
            Row(Modifier.fillMaxWidth().clickable { openPlayer = p.id }.padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f)) {
                    Text("${p.pos.label}  ${p.name}")
                    Text("${p.age} años · pot ${p.pot} · contrato ${p.contract}t · ${g.money(p.wage)}/sem",
                        fontSize = 12.sp, color = Color.Gray)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("${p.ovr}", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text(statusText(p), fontSize = 12.sp)
                }
            }
            HorizontalDivider()
        }
        item { Spacer(Modifier.height(24.dp)) }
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
                        }.padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("${p.pos.label} ${p.name}")
                        Text("${p.ovr} ${statusText(p)}")
                    }
                }
            }
        )
    }
    if (openPlayer >= 0) PlayerDialog(vm, g, openPlayer) { openPlayer = -1 }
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
        title = { Text(p.name) },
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
    var section by remember { mutableIntStateOf(0) }
    var pos by remember { mutableStateOf<Pos?>(null) }
    var maxPrice by remember { mutableIntStateOf(150_000) }
    var offerFor by remember { mutableIntStateOf(-1) }

    Column(Modifier.fillMaxWidth()) {
        Spacer(Modifier.height(8.dp))
        ChipRow(listOf(0, 1, 2), section, { listOf("Comprar", "Agentes libres", "Ofertas (${g.offers.size})")[it] }) { section = it }
        Spacer(Modifier.height(6.dp))
        ChipRow(listOf<Pos?>(null) + Pos.values().toList(), pos, { it?.label ?: "Todos" }) { pos = it }
        if (section == 0) {
            Spacer(Modifier.height(6.dp))
            ChipRow(listOf(30_000, 80_000, 150_000, 500_000, 2_000_000, 50_000_000), maxPrice, { "≤ " + g.money(it) }) { maxPrice = it }
        }
        Text("Caja: ${g.money(g.userClub.money)} · Plantilla: ${g.userClub.players.size}/30",
            color = Color.Gray, fontSize = 12.sp, modifier = Modifier.padding(vertical = 6.dp))

        when (section) {
            0 -> {
                val list = remember(vm.tick, pos, maxPrice) { g.marketSearch(pos, maxPrice, 0, 45) }
                LazyColumn {
                    items(list) { p ->
                        val club = g.clubs[p.clubId]
                        val pr = g.scoutedPotential(p)
                        Row(Modifier.fillMaxWidth().clickable { offerFor = p.id }.padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) {
                                Text("${p.pos.label}  ${p.name}")
                                Text("${club.name} · ${p.age} años · pot ${pr.first}-${pr.last}", fontSize = 12.sp, color = Color.Gray)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("${p.ovr}", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                                Text(g.money(g.askingPrice(p)), fontSize = 12.sp)
                            }
                        }
                        HorizontalDivider()
                    }
                    if (list.isEmpty()) item { Text("Sin resultados con estos filtros.", color = Color.Gray) }
                }
            }
            1 -> LazyColumn {
                items(g.freeAgentSearch(pos)) { p ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${p.pos.label}  ${p.name}")
                            Text("${p.age} años · nivel ${p.ovr} · pide ${g.money(Economy.wageFor(p))}/sem", fontSize = 12.sp, color = Color.Gray)
                        }
                        Button(onClick = { vm.doAction { it.signFreeAgent(p.id) } }) { Text("Fichar") }
                    }
                    HorizontalDivider()
                }
            }
            else -> LazyColumn {
                items(g.offers.toList()) { o ->
                    val pl = g.findPlayer(o.playerId)
                    InfoCard {
                        Text("${g.clubs[o.fromClubId].name} ofrece ${g.money(o.fee)}", fontWeight = FontWeight.Bold)
                        Text("por ${pl?.name ?: "?"} (${pl?.ovr ?: 0}) · vence en ${o.weeksLeft} sem.", fontSize = 13.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                            Button(onClick = { vm.doAction { it.respondOffer(o.id, true) } }) { Text("Aceptar") }
                            OutlinedButton(onClick = { vm.doAction { it.respondOffer(o.id, false) } }) { Text("Rechazar") }
                        }
                    }
                }
                if (g.offers.isEmpty()) item {
                    Text("Sin ofertas. Pon jugadores en venta desde Plantilla para recibirlas.", color = Color.Gray)
                }
            }
        }
    }

    if (offerFor >= 0) {
        val p = g.findPlayer(offerFor)
        if (p == null) offerFor = -1 else OfferDialog(vm, g, p) { offerFor = -1 }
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
                Text("Club: ${g.clubs[p.clubId].name}", color = Color.Gray)
                Text("Precio orientativo: ${g.money(g.askingPrice(p))}", color = Color.Gray)
                OutlinedTextField(text, { text = it.filter(Char::isDigit) }, label = { Text("Tu oferta (€)") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                if (msg.isNotEmpty()) Text(msg, color = Color(0xFFB00020), modifier = Modifier.padding(top = 6.dp))
            }
        }
    )
}

// ================================================================ CLUB

@Composable
fun ClubScreen(vm: GameViewModel, g: Game) {
    val c = g.userClub
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        SectionTitle("Finanzas")
        InfoCard {
            KeyValue("Caja", g.money(c.money), true)
            KeyValue("Ingresos semanales (patrocinio + TV)", g.money(c.lastIncome))
            KeyValue("Sueldos semanales", g.money(c.lastWages))
            KeyValue("Mantenimiento semanal", g.money(c.lastUpkeep))
            KeyValue("Taquilla esta temporada", g.money(c.seasonGate))
            KeyValue("Premios esta temporada", g.money(c.seasonPrize))
            KeyValue("Bonos de patrocinador", g.money(c.seasonBonus))
        }

        SectionTitle("Entradas")
        InfoCard {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Precio: €${c.ticketPrice}", fontWeight = FontWeight.Bold)
                Row {
                    OutlinedButton(onClick = { vm.act { it.setTicketPrice(c.ticketPrice - 1) } }) { Text("−") }
                    HSpace()
                    OutlinedButton(onClick = { vm.act { it.setTicketPrice(c.ticketPrice + 1) } }) { Text("+") }
                }
            }
            val att = g.attendance(c)
            Text("Asistencia esperada: $att de ${c.capacity} → ${g.money(att * c.ticketPrice)} por partido en casa",
                fontSize = 13.sp, color = Color.Gray)
            Text("Subir el precio da más por entrada pero llena menos el estadio.", fontSize = 12.sp, color = Color.Gray)
        }

        SectionTitle("Instalaciones")
        for (f in Facility.values()) {
            val lvl = Economy.level(c, f)
            InfoCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${f.label} · nivel $lvl/${f.maxLevel}", fontWeight = FontWeight.Bold)
                        Text(when (f) {
                            Facility.STADIUM -> "Capacidad ${c.capacity}"
                            Facility.TRAINING -> "Los jugadores mejoran más rápido"
                            Facility.YOUTH -> "Mejores promesas cada temporada"
                            Facility.SCOUT -> "Ves el potencial real de los rivales"
                        }, fontSize = 12.sp, color = Color.Gray)
                    }
                    if (g.canUpgrade(f)) Button(onClick = { vm.doAction { it.upgrade(f) } }) {
                        Text(g.money(Economy.upgradeCost(c, f)))
                    } else Text("MÁX", fontWeight = FontWeight.Bold)
                }
            }
        }

        SectionTitle("Entrenamiento")
        InfoCard {
            Text("Intensidad", color = Color.Gray, fontSize = 13.sp)
            ChipRow(Intensity.values().toList(), c.intensity, { it.label }) { i -> vm.act { it.setTraining(i, c.focus) } }
            Spacer(Modifier.height(6.dp))
            Text("Enfoque", color = Color.Gray, fontSize = 13.sp)
            ChipRow(listOf<Pos?>(null) + Pos.values().toList(), c.focus, { it?.label ?: "Ninguno" }) { f ->
                vm.act { it.setTraining(c.intensity, f) }
            }
            Text("Más intensidad: mejoran más rápido y se recuperan peor; hay más riesgo de lesión.", fontSize = 12.sp, color = Color.Gray)
        }

        SectionTitle("Patrocinio")
        val sp = c.sponsor
        if (sp != null) InfoCard {
            Text(sp.name, fontWeight = FontWeight.Bold)
            Text("${g.money(sp.weekly)}/sem · bono por victoria ${g.money(sp.winBonus)} · ${sp.weeksLeft} sem. restantes", fontSize = 13.sp)
        } else {
            if (g.sponsorOffers.isEmpty()) Text("Sin ofertas por ahora.", color = Color.Gray)
            g.sponsorOffers.forEachIndexed { i, s ->
                InfoCard {
                    Text(s.name, fontWeight = FontWeight.Bold)
                    Text("${g.money(s.weekly)}/sem · bono por victoria ${g.money(s.winBonus)} · ${s.weeksLeft} sem.", fontSize = 13.sp)
                    Button(onClick = { vm.doAction { it.chooseSponsor(i) } }, modifier = Modifier.padding(top = 6.dp)) { Text("Firmar") }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

// ================================================================ LIGA

@Composable
fun LeagueScreen(vm: GameViewModel, g: Game) {
    var tier by remember { mutableIntStateOf(g.userClub.tier) }
    var view by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxWidth()) {
        Spacer(Modifier.height(8.dp))
        ChipRow(listOf(0, 1, 2, 3), view, { listOf("Tabla", "Copa", "Goleadores", "Historial")[it] }) { view = it }
        if (view == 0 || view == 2) {
            Spacer(Modifier.height(6.dp))
            ChipRow(listOf(1, 2, 3, 4), tier, { "División $it" }) { tier = it }
        }
        Spacer(Modifier.height(6.dp))
        LazyColumn {
            when (view) {
                0 -> {
                    item {
                        Row(Modifier.fillMaxWidth()) {
                            Text("#  Club", Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Text("PJ  G  E  P   DG  Pts", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                    val tab = g.standings(tier)
                    items(tab.indices.toList()) { i ->
                        val s = tab[i]
                        val club = g.clubs[s.clubId]
                        val color = when {
                            club.isUser -> MaterialTheme.colorScheme.primary
                            tier > 1 && i < 2 -> Color(0xFF2E7D32)
                            tier < 4 && i >= tab.size - 2 -> Color(0xFFB00020)
                            else -> Color.Unspecified
                        }
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            Text("${i + 1}  ${club.name}", Modifier.weight(1f), color = color,
                                fontWeight = if (club.isUser) FontWeight.Bold else FontWeight.Normal, fontSize = 13.sp)
                            Text("${s.played}  ${s.won}  ${s.drawn}  ${s.lost}  ${if (s.gd > 0) "+" else ""}${s.gd}  ${s.points}",
                                fontSize = 13.sp, color = color, fontWeight = FontWeight.Bold)
                        }
                        HorizontalDivider()
                    }
                    item { Text("Verde: ascenso · Rojo: descenso", fontSize = 11.sp, color = Color.Gray) }
                }
                1 -> {
                    item {
                        if (g.cup.winnerId >= 0) Text("Campeón de copa: ${g.clubs[g.cup.winnerId].name}", fontWeight = FontWeight.Bold)
                        else Text("Equipos vivos: ${g.cup.alive.size}", fontWeight = FontWeight.Bold)
                        Text(if (g.userClubId in g.cup.alive) "Tu equipo sigue en la copa" else "Tu equipo está eliminado", color = Color.Gray)
                    }
                    g.cup.history.forEachIndexed { r, round ->
                        item { SectionTitle(Cup.roundNames[r]) }
                        items(round) { f ->
                            val h = g.clubs[f.home].name; val a = g.clubs[f.away].name
                            val pen = if (f.penHome >= 0) " (pen ${f.penHome}-${f.penAway})" else ""
                            val mine = f.home == g.userClubId || f.away == g.userClubId
                            Text("$h ${f.homeGoals}-${f.awayGoals} $a$pen", fontSize = 13.sp,
                                fontWeight = if (mine) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.padding(vertical = 2.dp))
                        }
                    }
                }
                2 -> {
                    val sc = g.topScorers(tier, 15)
                    items(sc) { p ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text(p.name, fontWeight = if (p.clubId == g.userClubId) FontWeight.Bold else FontWeight.Normal)
                                Text(g.clubs[p.clubId].name, fontSize = 12.sp, color = Color.Gray)
                            }
                            Text("${p.goals} ⚽  ${p.assists} 🅰")
                        }
                        HorizontalDivider()
                    }
                    if (sc.isEmpty()) item { Text("Aún no hay goles.", color = Color.Gray) }
                }
                else -> {
                    items(g.history.reversed()) { s ->
                        InfoCard {
                            Text("Temporada ${s.season} · División ${s.tier}", fontWeight = FontWeight.Bold)
                            Text("${s.rank}º con ${s.points} pts · campeón ${s.champion}", fontSize = 13.sp)
                            Text("Copa: ${s.cupResult}", fontSize = 13.sp)
                            if (s.promoted) Text("Ascenso", color = Color(0xFF2E7D32), fontSize = 13.sp)
                            if (s.relegated) Text("Descenso", color = Color(0xFFB00020), fontSize = 13.sp)
                        }
                    }
                    if (g.history.isEmpty()) item { Text("Aún no has terminado ninguna temporada.", color = Color.Gray) }
                }
            }
        }
    }
}
