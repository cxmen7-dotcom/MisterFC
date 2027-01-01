package com.example.misterfc

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.misterfc.engine.Game

/** Zonas del estadio: césped, cubierta, pantallas y museo. */
@Composable
fun StadiumZonesPanel(vm: GameViewModel, g: Game) {
    SectionTitle("Zonas del estadio")
    val icons = listOf("🌱", "🏟", "📺", "🏛")
    for (z in 0..3) {
        val lvl = g.zoneLevel(z)
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(C.CardHi), contentAlignment = Alignment.Center) {
                    Text(icons[z], fontSize = 22.sp)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("${g.zoneNames[z]} · nivel $lvl/${g.zoneMax()}", fontWeight = FontWeight.Bold)
                    Text(g.zoneInfo[z], color = C.Dim, fontSize = 12.sp)
                    if (z == 3 && lvl > 0) Text("Ahora: ${g.money(g.museumWeekly(g.userClub))} por semana", color = C.Accent, fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp))
                }
                Spacer(Modifier.width(10.dp))
                if (lvl < g.zoneMax()) Button(onClick = { vm.doAction { it.upgradeZone(z) } }) { Text(g.money(g.zoneCost(z))) }
                else Tag("MÁX", C.CardHi, C.Gold)
            }
        }
    }
    Text("Cada nivel suma un pequeño coste de mantenimiento semanal.", color = C.Dim, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 8.dp))
}

/** Camiseta del club: ventas y estrella del equipo. */
@Composable
fun KitSalesPanel(g: Game) {
    val c = g.userClub
    if (c.shopLevel == 0) return
    val star = g.kitStar(c)
    Panel {
        Text("👕 Camisetas del club", fontWeight = FontWeight.Black, fontSize = 16.sp)
        if (star != null) Text("La más vendida: la de ${star.name} (${star.ovr})", color = C.Gold, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
        KeyValue("Camisetas vendidas", "${g.kitsSold()}")
        KeyValue("Ventas esta semana", "${g.kitsWeekly(c)}")
        val f = g.kitFactor(c)
        KeyValue("Efecto estrella y racha", "×" + String.format("%.2f", f), f >= 1.0)
        Text("Una estrella en el equipo y buenos resultados disparan las ventas de la tienda.", color = C.Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
    }
}

/** Salón de la fama y récords del club. */
@Composable
fun HallOfFamePage(g: Game) {
    SectionTitle("Récords del club")
    Panel { for (r in g.clubRecords()) Text(r, fontSize = 13.sp, modifier = Modifier.padding(vertical = 3.dp)) }
    SectionTitle("Leyendas")
    val l = g.hallOfFame()
    if (l.isEmpty()) Text("Aún no hay leyendas. Entran los jugadores que pasan 3 o más temporadas en tu club siendo figuras o muy goleadores.", color = C.Dim, modifier = Modifier.padding(8.dp))
    for ((i, e) in l.withIndex()) Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (i == 0) "👑" else "🏛", fontSize = 24.sp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(e.name, fontWeight = FontWeight.Bold, maxLines = 1)
                Text("${e.pos} · T${e.first}–T${e.last} · ${e.seasons} temp. · ${e.apps} part. · ${e.goals} goles · ${e.assists} asist.", color = C.Dim, fontSize = 12.sp)
                Text(if (e.status == 0) "En el club" else "Ya no está en el club", color = if (e.status == 0) C.Accent else C.Dim, fontSize = 11.sp)
            }
            RatingBadge(e.peak, 44.dp)
        }
    }
}

/** Importar (o quitar) el paquete de datos opcional con clubes, estadios y escudos del propio usuario. */
@Composable
fun DataPackCard() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var msg by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    var busy by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    var inst by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(DataPack.installed()) }
    val picker = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            busy = true; msg = "Importando… puede tardar un minuto."
            scope.launch {
                val r = withContext(kotlinx.coroutines.Dispatchers.IO) { try { DataPack.import(ctx, uri) } catch (e: Throwable) { "Falló la importación: ${e.message}" } }
                msg = r; inst = DataPack.installed(); busy = false
            }
        }
    }
    SectionTitle("Paquete de datos (opcional)")
    Panel {
        Text(if (inst) "✅ Instalado: ${DataPack.clubCount()} clubes" else "Sin paquete: el juego usa clubes inventados", fontWeight = FontWeight.Bold)
        Text("Importa un .zip propio con clubs.csv, stadiums.csv y club_logos. Se guarda solo en este teléfono, no viaja en la app. Los clubes y escudos reales se usan en las carreras NUEVAS de los 14 países (hasta 40 clubes por país; el resto sigue inventado).", color = C.Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { picker.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")) }, enabled = !busy) { Text(if (inst) "Reemplazar" else "Importar .zip") }
            if (inst) androidx.compose.material3.OutlinedButton(onClick = { DataPack.remove(); inst = false; msg = "Paquete quitado." }, enabled = !busy) { Text("Quitar") }
        }
        if (msg.isNotEmpty()) Text(msg, color = C.Accent, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
    }
}

/** Buzón: mensajes de la junta directiva y del vestuario. */
@Composable
fun InboxPage(vm: GameViewModel, g: Game) {
    androidx.compose.runtime.LaunchedEffect(Unit) { g.readAllInfo() }
    Panel {
        Text("🏢 Directiva", fontWeight = FontWeight.Black, fontSize = 16.sp)
        KeyValue("Confianza de la junta", "${g.boardConfidence}/100", g.boardConfidence >= 50)
        Text("Química del vestuario: ${g.chemistry()}/100", color = C.Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
        KeyValue("Ilusión de la afición", "${g.hype()}/100", g.hype() >= 50)
        Text("Una afición ilusionada da un pequeño empujón en casa; si se enfría, protesta.", color = C.Dim, fontSize = 11.sp)
    }
    val jobs = g.jobOffers()
    if (jobs.isNotEmpty()) {
        SectionTitle("📩 Ofertas de otros clubes")
        for (o in jobs) Panel {
            Text(o.text, fontSize = 13.sp)
            Button(onClick = { vm.doAction { it.acceptJob(o.clubId) } }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { Text("Aceptar y dirigir este club") }
        }
        Text("Si aceptas, dejas tu club actual. Conservas tu cantera y tu árbol de entrenador. Las ofertas caducan en unos turnos.", color = C.Dim, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 8.dp))
        androidx.compose.material3.TextButton(onClick = { vm.doAction { it.declineJobs(); com.example.misterfc.engine.OfferResult(true, "Ofertas rechazadas.") } }) { Text("Rechazarlas todas") }
    }
    val l = g.inbox()
    if (l.isEmpty()) Text("Sin mensajes por ahora. La junta y los jugadores te escribirán cuando haya algo importante.", color = C.Dim, modifier = Modifier.padding(8.dp))
    for (m in l) Panel {
        Row(verticalAlignment = Alignment.Top) {
            Text(m.icon, fontSize = 24.sp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(m.title, fontWeight = FontWeight.Bold)
                Text(m.text, color = C.Dim, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
                if (m.answered) Text("✔ ${m.result}", color = C.Accent, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                else if (m.opts.isNotEmpty()) {
                    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        m.opts.forEachIndexed { i, o ->
                            androidx.compose.material3.OutlinedButton(onClick = { vm.doAction { it.answerMsg(m.id, i) } }, modifier = Modifier.fillMaxWidth()) { Text(o, fontSize = 13.sp) }
                        }
                    }
                }
            }
        }
    }
}

/** Ojeadores por país: viajes de ojeo y lista de promesas. */
@Composable
fun ScoutTripPage(vm: GameViewModel, g: Game) {
    val t = g.scoutTrip()
    Panel {
        Text("🔭 Ojeadores por país", fontWeight = FontWeight.Black, fontSize = 16.sp)
        Text("Envía a tus ojeadores a otro país: tras ${g.scoutTripWeeks()} semanas traen jóvenes de 15 a 18 años de ahí. Con mejor nivel de ojeadores y cantera salen más y mejores. Los que ficha van a tu cantera.", color = C.Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
    }
    if (t != null && !t.done) {
        Panel {
            Text("✈️ De viaje a ${com.example.misterfc.engine.Countries.get(t.country)?.name}", fontWeight = FontWeight.Bold)
            val left = (t.readySlot - g.slotIndex).coerceAtLeast(0)
            Text("Vuelven en $left semana(s).", color = C.Accent, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
        }
        return
    }
    if (t != null && t.found.isNotEmpty()) {
        SectionTitle("Informe de ${com.example.misterfc.engine.Countries.get(t.country)?.name}")
        t.found.forEachIndexed { i, p ->
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${com.example.misterfc.engine.Countries.flag(p.nat)} ${p.name}", fontWeight = FontWeight.Bold, maxLines = 1)
                        Text("${p.pos.label} · ${p.age} años · media ${p.ovr} · potencial ${p.pot}${if (p.pot >= 80) " 💎" else ""}", color = if (p.pot >= 80) C.Gold else C.Dim, fontSize = 12.sp)
                    }
                    Button(onClick = { vm.doAction { it.signProspect(i) } }) { Text(g.money(t.fees[i])) }
                }
            }
        }
        androidx.compose.material3.TextButton(onClick = { vm.doAction { it.discardScoutReport(); com.example.misterfc.engine.OfferResult(true, "Informe descartado.") } }) { Text("Descartar informe y volver a enviar") }
        return
    }
    SectionTitle("Elegir destino")
    val all = com.example.misterfc.engine.Countries.all
    for (c in all) Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(c.flag, fontSize = 22.sp)
            Spacer(Modifier.width(10.dp))
            Text(c.name + if (c.id == g.country) " (tu país)" else "", Modifier.weight(1f), fontWeight = FontWeight.Medium)
            Button(onClick = { vm.doAction { it.startScoutTrip(c.id) } }) { Text(g.money(g.scoutTripCost(c.id))) }
        }
    }
}

/** Banco: créditos con intereses y cuotas semanales. */
@Composable
fun BankPage(vm: GameViewModel, g: Game) {
    var seasons by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(2) }
    Panel {
        Text("🏦 Banco del club", fontWeight = FontWeight.Black, fontSize = 16.sp)
        Text("Pide dinero para fichar o ampliar, y págalo en cuotas cada semana con intereses. Si te quedas en números rojos la junta pierde confianza. Si lo saldas antes, el banco perdona la mitad de los intereses que faltan.", color = C.Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
        Text("Deuda actual: ${g.money(g.bankDebt())} · Disponible: ${g.money(g.loanAvailable())} · Interés: ${"%.1f".format(g.loanRate() * 100)}% por temporada", color = C.Accent, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
    }
    SectionTitle("Tus créditos")
    if (g.bankLoans().isEmpty()) Panel { Text("No tienes créditos.", color = C.Dim) }
    for (l in g.bankLoans()) Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Crédito de ${g.money(l.principal)}", fontWeight = FontWeight.Bold)
                Text("Debes ${g.money(l.remaining)} · cuota ${g.money(l.weeklyPay)}/semana · faltan ${l.weeksLeft} semanas", color = C.Dim, fontSize = 12.sp)
            }
            Button(onClick = { vm.doAction { it.repayLoan(l.id) } }) { Text("Saldar ${g.money(g.loanPayoffCost(l))}", fontSize = 12.sp) }
        }
    }
    SectionTitle("Pedir un crédito")
    Panel {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (s in 1..3) {
                if (s == seasons) Button(onClick = { seasons = s }) { Text("$s temp.") }
                else androidx.compose.material3.OutlinedButton(onClick = { seasons = s }) { Text("$s temp.") }
            }
        }
        val avail = g.loanAvailable()
        if (avail <= 0) Text("El banco no te presta más por ahora.", color = C.Dim, modifier = Modifier.padding(top = 8.dp))
        for (pct in listOf(25, 50, 100)) {
            val amt = avail * pct / 100
            if (amt <= 0) continue
            val (total, pay) = g.loanQuote(amt, seasons)
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Pedir ${g.money(amt)}", fontWeight = FontWeight.Medium)
                    Text("Pagas ${g.money(pay)}/semana · total ${g.money(total)}", color = C.Dim, fontSize = 12.sp)
                }
                Button(onClick = { vm.doAction { it.takeLoan(amt, seasons) } }) { Text("Pedir") }
            }
        }
    }
}

/** Cantera filial en otro país. */
@Composable
fun FilialPage(vm: GameViewModel, g: Game) {
    val fc = g.filialCountry
    Panel {
        Text("🌍 Cantera filial", fontWeight = FontWeight.Black, fontSize = 16.sp)
        Text("Abre una academia afiliada en otro país: cada temporada te envía jóvenes de esa nacionalidad (más cuanto mayor sea su nivel) y amplía los cupos de tu cantera. Tiene un costo semanal.", color = C.Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
    }
    if (fc != 0) {
        Panel {
            Text("${com.example.misterfc.engine.Countries.flag(fc)} Filial en ${com.example.misterfc.engine.Countries.get(fc)?.name} · nivel ${g.filialLevel}/3", fontWeight = FontWeight.Bold)
            Text("Envía ${g.filialLevel} joven(es) por temporada · costo ${g.money(g.filialUpkeep())}/semana · +${g.filialLevel * 2} cupos de cantera", color = C.Dim, fontSize = 12.sp)
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (g.filialLevel < 3) Button(onClick = { vm.doAction { it.upgradeFilial() } }) { Text("Mejorar ${g.money(g.filialUpgradeCost())}", fontSize = 12.sp) }
                androidx.compose.material3.OutlinedButton(onClick = { vm.doAction { it.closeFilial() } }) { Text("Cerrar", fontSize = 12.sp) }
            }
        }
        return
    }
    SectionTitle("Elegir país (${g.money(g.filialOpenCost())})")
    for (c in com.example.misterfc.engine.Countries.all) {
        if (c.id == g.country) continue
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(c.flag, fontSize = 22.sp)
                Spacer(Modifier.width(10.dp))
                Text(c.name, Modifier.weight(1f), fontWeight = FontWeight.Medium)
                Button(onClick = { vm.doAction { it.openFilial(c.id) } }) { Text("Abrir") }
            }
        }
    }
}

/** Vestuario: mentores, relaciones entre compañeros y leyendas del club. */
@Composable
fun LockerBondsPage(vm: GameViewModel, g: Game) {
    Panel {
        Text("🤝 Vestuario", fontWeight = FontWeight.Black, fontSize = 16.sp)
        Text("Los veteranos con liderazgo pueden apadrinar a un joven para que crezca más rápido. Los amigos juntos en el once mejoran la química; los rivales en la misma posición la empeoran.", color = C.Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
        Text("Química del vestuario: ${g.chemistry()}", color = C.Accent, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
    }
    SectionTitle("Mentorías")
    val pairs = g.mentorPairs()
    if (pairs.isEmpty()) Panel { Text("Sin parejas de mentoría.", color = C.Dim) }
    for ((menteeId, mentorId) in pairs) {
        val mentee = g.userClub.players.firstOrNull { it.id == menteeId } ?: g.academy().firstOrNull { it.id == menteeId }
        val mentor = g.userClub.players.firstOrNull { it.id == mentorId }
        if (mentee == null || mentor == null) continue
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${mentor.name} → ${mentee.name}", fontWeight = FontWeight.Bold, maxLines = 1)
                    Text("${mentee.age} años · ${mentee.ovr}/${mentee.pot} · crece ${((g.mentorMul(mentee) - 1) * 100).toInt()}% más rápido", color = C.Dim, fontSize = 12.sp)
                }
                androidx.compose.material3.OutlinedButton(onClick = { vm.doAction { it.endMentor(menteeId) } }) { Text("Quitar", fontSize = 12.sp) }
            }
        }
    }
    val cands = g.menteeCandidates().take(8)
    if (cands.isNotEmpty()) {
        SectionTitle("Jóvenes que pueden tener padrino")
        for (p in cands) Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(p.name, fontWeight = FontWeight.Medium, maxLines = 1)
                    Text("${p.pos.label} · ${p.age} años · ${p.ovr}/${p.pot}${if (p.youth && p.clubId != g.userClubId) " · cantera" else ""}", color = C.Dim, fontSize = 12.sp)
                }
                Button(onClick = { vm.doAction { it.assignMentor(p.id) } }) { Text("Apadrinar", fontSize = 12.sp) }
            }
        }
    }
    SectionTitle("Relaciones")
    val bonds = g.bonds()
    if (bonds.isEmpty()) Panel { Text("Todavía no hay amistades ni rivalidades marcadas.", color = C.Dim) }
    for (b in bonds) {
        val a = g.userClub.players.firstOrNull { it.id == b.a } ?: continue
        Panel { Text((if (b.kind == 1) "🤝 " else "⚔️ ") + a.name + " y " + g.bondName(b, a.id), fontSize = 14.sp, maxLines = 2) }
    }
    SectionTitle("Leyendas del club")
    val stars = g.retiredStars()
    if (stars.isEmpty()) Panel { Text("Aún no se ha retirado ninguna leyenda.", color = C.Dim) }
    for (s in stars.reversed()) Panel {
        Text(s.name + (if (s.jerseyRetired) " · 👕 camiseta ${s.number} retirada" else "") + (if (s.ambassador) " · 🎩 embajador" else ""), fontWeight = FontWeight.Medium)
        Text("${s.pos} · media ${s.ovr} · se retiró en la temporada ${s.season}", color = C.Dim, fontSize = 12.sp)
    }
}

/** Tu leyenda: un crack creado por ti que crece dentro de tu club. */
@Composable
fun HeroPage(vm: GameViewModel, g: Game) {
    var name by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    var pos by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(com.example.misterfc.engine.Pos.FWD) }
    if (!g.heroActive()) {
        Panel {
            Text("🌟 Tu leyenda", fontWeight = FontWeight.Black, fontSize = 16.sp)
            Text("Crea a un crack de 16 años con un potencial enorme y llévalo a la gloria desde tu cantera: sube al primer equipo, recibe ofertas de gigantes, atrae patrocinios y deja un legado (y su camiseta retirada). Solo puedes tener una.", color = C.Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
        }
        Panel {
            androidx.compose.material3.OutlinedTextField(value = name, onValueChange = { name = it.take(24) }, label = { Text("Nombre") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Text("Posición", color = C.Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (p in com.example.misterfc.engine.Pos.values()) {
                    if (p == pos) Button(onClick = { pos = p }) { Text(p.label, fontSize = 12.sp) }
                    else androidx.compose.material3.OutlinedButton(onClick = { pos = p }) { Text(p.label, fontSize = 12.sp) }
                }
            }
            Button(onClick = { vm.doAction { it.createHero(name, pos) } }, modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) { Text("Crear mi leyenda") }
        }
        return
    }
    val h = g.hero()
    if (h == null) { Panel { Text("Tu leyenda ya no está en el juego.", color = C.Dim) }; return }
    Panel {
        Text("🌟 ${h.name}", fontWeight = FontWeight.Black, fontSize = 18.sp)
        Text("${h.pos.label} · ${h.age} años · media ${h.ovr} / potencial ${h.pot}", color = C.Accent, fontSize = 13.sp)
        Text("Club: ${g.heroClubName()}${if (g.heroRetired) " · 🏁 retirado" else ""}", color = C.Dim, fontSize = 12.sp)
        Text("Legado: ${g.heroLegacyTitle()} (${g.heroLegacy()} pts) · fama ${g.heroFame} · lealtad ${g.heroLoyal} · premios ${g.heroAwards()}", color = C.Gold, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
        val t = g.heroTotals()
        Text("Carrera: ${t[0]} partidos · ${t[1]} goles · ${t[2]} asistencias · +${g.heroWeekly().let { g.money(it) }}/semana para el club", color = C.Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
    }
    if (!g.heroRetired) {
        SectionTitle("Enfoque")
        Panel {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val names = listOf("Equilibrado", "Entrenar", "Imagen")
                names.forEachIndexed { i, n ->
                    if (g.heroFocus == i) Button(onClick = { vm.doAction { it.setHeroFocus(i) } }) { Text(n, fontSize = 12.sp) }
                    else androidx.compose.material3.OutlinedButton(onClick = { vm.doAction { it.setHeroFocus(i) } }) { Text(n, fontSize = 12.sp) }
                }
            }
            Text("Entrenar: crece más rápido. Imagen: duplica la fama que gana y trae más ingresos, pero crece al ritmo normal.", color = C.Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        }
    }
    SectionTitle("Temporadas")
    if (g.heroSeasons().isEmpty()) Panel { Text("Aún no hay temporadas completas.", color = C.Dim) }
    for (s in g.heroSeasons().reversed()) Panel {
        Text("Temporada ${s[0]} · ${s[1]} años · media ${s[2]}", fontWeight = FontWeight.Medium)
        Text("${s[3]} partidos · ${s[4]} goles · ${s[5]} asistencias", color = C.Dim, fontSize = 12.sp)
    }
}


/** Informe completo del próximo rival. */
@Composable
fun RivalReportPage(g: Game) {
    val rr = g.rivalReport()
    Panel {
        Text("📋 Informe del rival", fontWeight = FontWeight.Black, fontSize = 16.sp)
        if (rr.isEmpty()) Text("No hay próximo partido.", color = C.Dim, modifier = Modifier.padding(top = 4.dp))
        for (line in rr) Text(line, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
    }
}
