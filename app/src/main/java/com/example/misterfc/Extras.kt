package com.example.misterfc

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.misterfc.engine.Game

/** Rival histórico, récord en clásicos y recuerdos. */
@Composable
fun RivalryPage(g: Game) {
    val rv = g.rival()
    Panel {
        Text("🔥 Tu rival histórico", fontWeight = FontWeight.Black, fontSize = 17.sp)
        if (rv == null) Text("Aún no tienes rival.", color = C.Dim)
        else {
            Text(rv.name, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = C.Gold)
            Text("${g.divName(rv.tier)} · prestigio ${rv.reputation} · media del once ${g.avgXI(rv)}", color = C.Dim, fontSize = 13.sp)
            val co = g.coachOf(rv)
            Text("🧑‍💼 DT: ${co.name}, ${co.age} años · ${co.trait} · estilo ${rv.style.label}", fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
        }
        Spacer(Modifier.height(8.dp))
        Text("En el clásico hay más público (+18%), taquilla +20%, un premio extra de la afición por ganar y el ánimo del vestuario sube o baja el doble.", color = C.Dim, fontSize = 12.sp)
    }
    Panel {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) { Text("${g.classicW}", fontSize = 28.sp, fontWeight = FontWeight.Black, color = C.Accent); Text("Victorias", color = C.Dim) }
            Column(horizontalAlignment = Alignment.CenterHorizontally) { Text("${g.classicD}", fontSize = 28.sp, fontWeight = FontWeight.Black); Text("Empates", color = C.Dim) }
            Column(horizontalAlignment = Alignment.CenterHorizontally) { Text("${g.classicL}", fontSize = 28.sp, fontWeight = FontWeight.Black, color = C.Red); Text("Derrotas", color = C.Dim) }
        }
    }
    SectionTitle("Historial de clásicos")
    if (g.classicLog().isEmpty()) Text("Aún no has jugado ningún clásico.", color = C.Dim)
    for (l in g.classicLog()) Panel { Text(l, fontSize = 13.sp) }
}

/** Nombre del estadio y patrocinio de nombre. */
@Composable
fun StadiumNamePanel(vm: GameViewModel, g: Game) {
    val deal = g.namingDeal()
    SectionTitle("Nombre del estadio")
    Panel {
        if (deal != null) {
            Text("🏟 ${g.stadiumName()}", fontWeight = FontWeight.Black)
            Text("${deal.brand} paga ${g.money(deal.weekly)}/sem · ${deal.weeksLeft} semanas restantes", color = C.Accent, fontSize = 13.sp)
            Text("Mientras dure el patrocinio el estadio lleva el nombre de la marca.", color = C.Dim, fontSize = 12.sp)
        } else {
            var name by rememberSaveable { mutableStateOf(g.customStadiumName()) }
            OutlinedTextField(
                value = name, onValueChange = { name = it.take(26) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                label = { Text("Nombre propio (vacío = original)") }
            )
            Button(onClick = { vm.doAction { it.renameStadium(name) } }, modifier = Modifier.padding(top = 6.dp)) { Text("Guardar nombre") }
        }
    }
    if (deal == null) {
        Panel {
            Text("💼 Vender el nombre del estadio", fontWeight = FontWeight.Bold)
            if (!g.namingUnlocked()) Text("🔒 Necesitas un estadio de al menos 2.500 de aforo (tienes ${g.userClub.capacity}).", color = C.Dim, fontSize = 13.sp)
            else if (g.namingOffers().isEmpty()) {
                Text("Una marca paga cada semana por poner su nombre al estadio (\"Marca Arena\").", color = C.Dim, fontSize = 13.sp)
                Button(onClick = { vm.doAction { it.requestNamingOffers() } }, modifier = Modifier.padding(top = 6.dp)) { Text("Pedir ofertas") }
            } else g.namingOffers().forEachIndexed { i, o ->
                Spacer(Modifier.height(6.dp))
                Text("${o.brand} Arena", fontWeight = FontWeight.Bold)
                Text("${g.money(o.weekly)}/sem · ${o.weeksLeft} semanas (${o.weeksLeft / 23} temp.) · total ${g.money(o.weekly.toLong() * o.weeksLeft)}", color = C.Dim, fontSize = 13.sp)
                Button(onClick = { vm.doAction { it.chooseNaming(i) } }, modifier = Modifier.padding(top = 4.dp)) { Text("Firmar") }
            }
        }
    }
}

/** Cesiones: tus jugadores cedidos, los que recibes y las ofertas disponibles. */
@Composable
fun LoansPage(vm: GameViewModel, g: Game) {
    val c = g.userClub
    Panel {
        Text("Cede a tus suplentes para que jueguen y mejoren (los jóvenes suben de media) y cobra una cuota. Recibe cedidos para reforzarte con opción de compra. Todo termina al acabar la temporada.", color = C.Dim, fontSize = 12.sp)
    }
    val out = g.loans().filter { !it.inbound }
    val inn = g.loans().filter { it.inbound }
    SectionTitle("Cedidos por ti (${out.size}/3)")
    if (out.isEmpty()) Text("Ningún jugador cedido.", color = C.Dim)
    for (l in out) {
        val p = g.findPlayer(l.playerId) ?: continue
        Panel {
            Text("${flagOf(p.nat)} ${p.name} · ${p.ovr} · ${p.age} años", fontWeight = FontWeight.Bold)
            Text("En ${g.clubs[l.otherClubId].name} · ${p.apps} partidos jugados · cobraste ${g.money(l.fee)}", color = C.Dim, fontSize = 12.sp)
            OutlinedButton(onClick = { vm.doAction { it.recallLoan(p.id) } }, modifier = Modifier.padding(top = 4.dp)) { Text("Recuperar (devolver ${g.money(l.fee)})", fontSize = 12.sp) }
        }
    }
    SectionTitle("Cedidos recibidos (${inn.size}/3)")
    if (inn.isEmpty()) Text("Ningún cedido recibido.", color = C.Dim)
    for (l in inn) {
        val p = g.findPlayer(l.playerId) ?: continue
        Panel {
            Text("${flagOf(p.nat)} ${p.name} · ${p.ovr} · ${com.example.misterfc.engine.Spots.primary(p).label}", fontWeight = FontWeight.Bold)
            Text("De ${g.clubs[l.otherClubId].name} · ${p.apps} partidos contigo", color = C.Dim, fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                Button(onClick = { vm.doAction { it.buyLoan(p.id) } }) { Text("Fichar ${g.money(l.buyPrice)}", fontSize = 12.sp) }
                OutlinedButton(onClick = { vm.doAction { it.recallLoan(p.id) } }) { Text("Devolver", fontSize = 12.sp) }
            }
        }
    }
    SectionTitle("Cedidos disponibles")
    val offers = g.loanOffers()
    if (offers.isEmpty()) Text("Ahora no hay ofertas. Cambian cada pocas jornadas.", color = C.Dim)
    for (o in offers) {
        val p = g.findPlayer(o.playerId) ?: continue
        Panel {
            Text("${flagOf(p.nat)} ${p.name} · ${p.ovr} (pot ${p.pot}) · ${com.example.misterfc.engine.Spots.primary(p).label} · ${p.age} años", fontWeight = FontWeight.Bold)
            Text("${g.clubs[o.clubId].name} · cuota ${g.money(o.fee)} · sueldo ${g.money(p.wage)}/sem · opción de compra ${g.money(o.buyPrice)}", color = C.Dim, fontSize = 12.sp)
            var ask by remember(o.playerId, o.fee) { mutableStateOf(false) }
            Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { vm.doAction { it.loanIn(p.id) } }) { Text("Pedir cedido") }
                OutlinedButton(onClick = { ask = true }) { Text("Pedir rebaja", fontSize = 12.sp) }
            }
            if (ask) LoanCounterDialog(vm, g, o.playerId, o.fee) { ask = false }
        }
    }
    SectionTitle("Ceder a uno de tus jugadores")
    val starters = c.lineup.toSet()
    val cands = c.players.filter { it.id !in starters && g.canLoanOut(it) == null }.sortedBy { it.ovr }.take(12)
    if (cands.isEmpty()) Text("No hay jugadores disponibles para ceder (máx. 3 cedidos y mínimo 16 en plantilla).", color = C.Dim, fontSize = 13.sp)
    for (p in cands) Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("${flagOf(p.nat)} ${p.name}", fontWeight = FontWeight.Bold)
                Text("${com.example.misterfc.engine.Spots.primary(p).label} · ${p.ovr} (pot ${p.pot}) · ${p.age} años", color = C.Dim, fontSize = 12.sp)
            }
            Button(onClick = { vm.doAction { it.loanOut(p.id) } }) { Text("+${g.money(g.loanFeeOut(p))}", fontSize = 12.sp) }
        }
    }
}


@Composable
fun LoanCounterDialog(vm: GameViewModel, g: Game, playerId: Int, fee: Long, onClose: () -> Unit) {
    val unit = com.example.misterfc.engine.Economy.UNIT
    var text by remember { mutableStateOf(((fee * 0.85).toLong() * unit).toString()) }
    var msg by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = {
            Button(onClick = {
                val v = ((text.toLongOrNull() ?: 0L) / unit)
                val r = vm.doAction { it.counterLoan(playerId, v) }
                if (r != null) { if (r.accepted || g.loanOffers().none { x -> x.playerId == playerId }) onClose() else { msg = r.message; if (r.counter > 0) text = (r.counter.toLong() * unit).toString() } }
            }) { Text("Proponer") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancelar") } },
        title = { Text("Rebaja de la cuota") },
        text = {
            Column {
                Text("Cuota actual: ${g.money(fee)}. El club puede aceptar, rebajar un poco o retirar la oferta si pides demasiado.", color = C.Dim, fontSize = 13.sp)
                OutlinedTextField(text, { text = it.filter(Char::isDigit) }, label = { Text("Cuota que propones (€)") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                if (msg.isNotEmpty()) Text(msg, color = C.Gold, modifier = Modifier.padding(top = 6.dp))
            }
        }
    )
}
