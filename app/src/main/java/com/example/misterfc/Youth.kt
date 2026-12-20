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
import com.example.misterfc.engine.Formation
import com.example.misterfc.engine.Game
import com.example.misterfc.engine.Kits
import com.example.misterfc.engine.Pos
import com.example.misterfc.engine.Style

/** Equipo juvenil Sub-20: promesas, sus partidos y el ascenso al primer equipo. */
@Composable
fun YouthPage(vm: GameViewModel, g: Game) {
    val uc = g.userClub
    val list = g.academy()
    val kit = Kits.of(uc)
    var pendingRelease by rememberSaveable { mutableIntStateOf(-1) }
    Panel {
        Text("🌱 Equipo juvenil Sub-20", fontWeight = FontWeight.Black, fontSize = 17.sp)
        Text("Cada vez que juega tu primer equipo, la Sub-20 juega su propio partido y las promesas crecen. A los 20 años dejan la cantera: asciéndelas antes.", color = C.Dim, fontSize = 12.sp)
        Spacer(Modifier.height(8.dp))
        KeyValue("Plazas de cantera", "${list.size}/${g.academyCap()}")
        KeyValue("Fuerza de la Sub-20", if (list.isEmpty()) "—" else "%.1f".format(g.academyStrength()))
        KeyValue("Ascendidos en tu carrera", "${g.youthPromoted}")
        Text("Más plazas y mejor crecimiento: sube la Cantera en Instalaciones y contrata un técnico de cantera.", color = C.Dim, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
    }
    Panel {
        Text("Esta temporada", color = C.Dim, fontSize = 12.sp)
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceAround) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) { Text("${g.youthW}", fontSize = 26.sp, fontWeight = FontWeight.Black, color = C.Accent); Text("Victorias", color = C.Dim, fontSize = 12.sp) }
            Column(horizontalAlignment = Alignment.CenterHorizontally) { Text("${g.youthD}", fontSize = 26.sp, fontWeight = FontWeight.Black); Text("Empates", color = C.Dim, fontSize = 12.sp) }
            Column(horizontalAlignment = Alignment.CenterHorizontally) { Text("${g.youthL}", fontSize = 26.sp, fontWeight = FontWeight.Black, color = C.Red); Text("Derrotas", color = C.Dim, fontSize = 12.sp) }
            Column(horizontalAlignment = Alignment.CenterHorizontally) { Text("${g.youthGF}-${g.youthGA}", fontSize = 26.sp, fontWeight = FontWeight.Black); Text("Goles", color = C.Dim, fontSize = 12.sp) }
        }
    }
    SectionTitle("Plantel Sub-20")
    if (list.isEmpty()) Text("No hay juveniles ahora mismo. Cada fin de temporada llegan nuevas promesas.", color = C.Dim, modifier = Modifier.padding(8.dp))
    for (p in list) {
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FaceAvatar(p, kit, 52.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(p.name, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text("${com.example.misterfc.engine.Spots.primary(p).label} · ${p.age} años · ${p.apps} part. · ${p.goals} goles", color = C.Dim, fontSize = 12.sp)
                    val gap = p.pot - p.ovr
                    SmallBar((p.ovr / 99f), if (p.pot >= 80) C.Gold else C.Accent, Modifier.fillMaxWidth().padding(top = 4.dp))
                    Text(if (gap <= 0) "Ha llegado a su techo" else "Potencial ${p.pot}${if (p.pot >= 80) " 💎" else ""}", color = if (p.pot >= 80) C.Gold else C.Dim, fontSize = 11.sp)
                }
                Spacer(Modifier.width(8.dp))
                RatingBadge(p.ovr, 44.dp)
            }
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { vm.doAction { it.promoteYouth(p.id) } }, modifier = Modifier.weight(1f), enabled = uc.players.size < 30) { Text("⬆ Ascender", fontSize = 13.sp) }
                OutlinedButton(onClick = {
                    if (pendingRelease == p.id) { pendingRelease = -1; vm.doAction { it.releaseYouth(p.id) } } else pendingRelease = p.id
                }, modifier = Modifier.weight(1f)) { Text(if (pendingRelease == p.id) "¿Seguro?" else "Liberar", fontSize = 13.sp) }
            }
        }
    }
    if (uc.players.size >= 30 && list.isNotEmpty()) Text("Plantilla llena (30): libera o vende a alguien para ascender.", color = C.Red, fontSize = 12.sp, modifier = Modifier.padding(8.dp))
    SectionTitle("Últimos partidos")
    if (g.youthLog().isEmpty()) Text("Aún no ha jugado la Sub-20.", color = C.Dim, modifier = Modifier.padding(8.dp))
    for (l in g.youthLog().take(12)) Panel { Text(l, fontSize = 13.sp) }
}

/** Prensa, ilusión de la hinchada y ruedas de prensa. */
@Composable
fun PressPage(vm: GameViewModel, g: Game) {
    val h = g.hype()
    Panel {
        Text("📰 Prensa e hinchada", fontWeight = FontWeight.Black, fontSize = 17.sp)
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Ilusión de la afición", color = C.Dim, fontSize = 13.sp, modifier = Modifier.weight(1f))
            Text("$h%", fontWeight = FontWeight.Black, color = if (h >= 60) C.Accent else if (h >= 40) C.Text else C.Red)
        }
        SmallBar(h / 100f, if (h >= 60) C.Accent else if (h >= 40) C.Gold else C.Red, Modifier.fillMaxWidth().padding(vertical = 4.dp), 8)
        Text(
            "Ganar sube la ilusión y perder la baja (los clásicos pesan el doble). Una hinchada ilusionada llena más el estadio (hasta +5% de asistencia); una enfadada, menos.",
            color = C.Dim, fontSize = 12.sp
        )
    }
    val q = g.pressQuestion()
    if (q != null) {
        Panel(color = androidx.compose.ui.graphics.Color(0xFF2A2412)) {
            Text("🎤 Rueda de prensa", fontWeight = FontWeight.Black, color = C.Gold)
            Text(q.q, modifier = Modifier.padding(vertical = 6.dp))
            for ((i, o) in q.opts.withIndex()) {
                OutlinedButton(onClick = { vm.doAction { it.answerPress(i) } }, modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) { Text(o, fontSize = 13.sp) }
            }
            Text("Lo que digas afecta al ánimo del vestuario y a la hinchada. Algunas respuestas atrevidas pueden salir mal.", color = C.Dim, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
        }
    }
    SectionTitle("Titulares")
    val items = g.press()
    if (items.isEmpty()) Text("Juega tu primer partido y la prensa empezará a hablar de ti.", color = C.Dim, modifier = Modifier.padding(8.dp))
    for (it in items.take(40)) {
        Panel {
            Row(verticalAlignment = Alignment.Top) {
                Text(it.icon, fontSize = 26.sp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(it.title, fontWeight = FontWeight.Bold)
                    Text(it.body, color = C.Dim, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
                    Text("T${it.season} · semana ${it.week}", color = C.Dim, fontSize = 10.sp, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }
}

/** Seleccionador: elige los convocados de tu país y la táctica de tu selección para las copas de naciones. */
@Composable
fun SelectorPage(vm: GameViewModel, g: Game) {
    val mine = com.example.misterfc.engine.Countries.get(g.country)
    var posTab by rememberSaveable { mutableIntStateOf(0) }
    val poss = Pos.values()
    val called = g.callUpPlayers()
    val ids = called.map { it.id }.toHashSet()
    val kit = Kits.of(g.userClub)
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(mine?.flag ?: "🌍", fontSize = 34.sp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Seleccionador de ${mine?.name ?: "tu país"}", fontWeight = FontWeight.Black, fontSize = 17.sp)
                Text("Elige a los 22 convocados (de todas las divisiones de tu país) para la próxima Copa de Naciones. Los huecos sin cubrir los completa el mejor jugador disponible.", color = C.Dim, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text("Próxima: ${if (g.nextNationsIsWorld()) "🏆 Mundial Legend + Copa de Naciones" else "Copa de Naciones"} · al terminar la temporada ${g.season}", color = C.Accent, fontSize = 13.sp)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            for (p in poss) {
                val n = called.count { it.pos == p }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("$n/${g.callUpLimit(p)}", fontWeight = FontWeight.Black, fontSize = 18.sp, color = if (n == g.callUpLimit(p)) C.Accent else C.Text)
                    Text(p.label, color = C.Dim, fontSize = 12.sp)
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${called.size}/22", fontWeight = FontWeight.Black, fontSize = 18.sp, color = C.Gold)
                Text("Total", color = C.Dim, fontSize = 12.sp)
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { vm.act { it.autoCallUp() } }, modifier = Modifier.weight(1f)) { Text("Mejores 22", fontSize = 13.sp) }
            OutlinedButton(onClick = { vm.act { it.clearCallUp() } }, modifier = Modifier.weight(1f)) { Text("Vaciar", fontSize = 13.sp) }
        }
    }
    Panel {
        Text("Táctica de la selección", fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        ChipRow(Formation.values().toList(), g.natFormation(), { it.label }) { f -> vm.act { it.changeNatFormation(f) } }
        Spacer(Modifier.height(6.dp))
        ChipRow(Style.values().toList(), g.natStyle(), { it.label }) { s -> vm.act { gm -> gm.changeNatFormation(gm.natFormation()); gm.changeNatStyle(s) } }
        if (!g.hasNatTactics()) Text("Sin elegir: se usa una formación al azar.", color = C.Dim, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
    }
    SegTabs(poss.map { it.label }, posTab) { posTab = it }
    val pool = g.callUpPool().filter { it.pos == poss[posTab] }
    val shown = (pool.filter { it.id in ids } + pool.filter { it.id !in ids }.take(30))
    if (pool.isEmpty()) Text("No hay jugadores de tu país en esta posición.", color = C.Dim, modifier = Modifier.padding(8.dp))
    for (p in shown) {
        val on = p.id in ids
        Panel(onClick = { vm.doAction { it.toggleCallUp(p.id) } }, color = if (on) androidx.compose.ui.graphics.Color(0xFF173B2D) else C.Card) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FaceAvatar(p, kit, 44.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(p.name, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text("${g.clubs.getOrNull(p.clubId)?.name ?: "Libre"} · ${p.age} años${if (p.injured > 0) " · 🩹 lesionado" else ""}", color = C.Dim, fontSize = 12.sp, maxLines = 1)
                }
                Spacer(Modifier.width(8.dp))
                RatingBadge(p.ovr, 40.dp)
                Spacer(Modifier.width(8.dp))
                Text(if (on) "✅" else "＋", fontSize = 20.sp)
            }
        }
    }
    if (pool.size > shown.size) Text("Mostrando los mejores 30 no convocados de esta posición.", color = C.Dim, fontSize = 11.sp, modifier = Modifier.padding(8.dp))
}
