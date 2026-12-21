package com.example.misterfc

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.misterfc.engine.EventType
import com.example.misterfc.engine.Formation
import com.example.misterfc.engine.Game
import com.example.misterfc.engine.Style

/** Descanso: marcador de la primera parte, táctica y cambios antes de jugar el segundo tiempo. */
@Composable
fun HalftimeDialog(vm: GameViewModel, g: Game) {
    val info = g.liveInfo() ?: return
    var selected by remember { mutableIntStateOf(-1) }
    var msg by remember { mutableStateOf("") }
    Dialog(onDismissRequest = {}, properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false, usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = C.Bg) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 14.dp)) {
                Text("${info.comp} · ${info.round}", color = C.Dim, fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp))
                Box(
                    Modifier.fillMaxWidth().padding(vertical = 8.dp).clip(RoundedCornerShape(26.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF1A2A4A), Color(0xFF0F2D2A)))).border(1.dp, Color(0xFF2C3A57), RoundedCornerShape(26.dp)).padding(16.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(info.homeName, Modifier.weight(1f), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(110.dp)) {
                            Text("${info.homeGoals} - ${info.awayGoals}", fontSize = 52.sp, fontWeight = FontWeight.ExtraBold, fontFamily = Display)
                            Text("DESCANSO", color = C.Gold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                        Text(info.awayName, Modifier.weight(1f), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    SectionTitle("Primera parte")
                    val first = info.events.filter { it.type != EventType.SHOOTOUT }
                    if (first.isEmpty()) Text("Sin incidencias.", color = C.Dim, fontSize = 13.sp)
                    for (e in first) Text("${e.minute}' ${when (e.type) { EventType.GOAL -> "⚽"; EventType.YELLOW -> "🟨"; EventType.RED -> "🟥"; EventType.INJURY -> "🚑"; EventType.PENALTY -> "❌"; else -> "🔁" }} ${e.text}", fontSize = 12.sp, modifier = Modifier.padding(vertical = 2.dp))

                    SectionTitle("Táctica para la segunda parte")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (st in Style.values()) Chip(st.label, st == info.style, Modifier.weight(1f)) { vm.liveStyle(st) }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (f in Formation.values()) Chip(f.label, f == info.formation) { vm.liveFormation(f); selected = -1 }
                    }
                    Text("Cambiar el esquema recoloca a tus jugadores por líneas: alguien puede quedar fuera de su puesto.", color = C.Dim, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))

                    SectionTitle("Cambios (${info.subsLeft} disponibles)")
                    Text(if (selected < 0) "Toca al jugador que sale y luego al que entra." else "Sale ${info.xi.getOrNull(selected)?.name ?: ""}: elige quién entra.", color = C.Accent, fontSize = 13.sp)
                    if (msg.isNotEmpty()) Text(msg, color = C.Red, fontSize = 12.sp)
                    Spacer(Modifier.height(6.dp))
                    if (info.spots.size == info.xi.size && info.spots.isNotEmpty())
                        TacticPitch(g, info.xi, info.spots, true, selected, 0.22 * 45) { i -> selected = if (selected == i) -1 else i; msg = "" }
                    else LineupPitch(info.xi, info.slots, com.example.misterfc.engine.Kits.of(g.userClub), selected) { i -> selected = if (selected == i) -1 else i; msg = "" }
                    Spacer(Modifier.height(6.dp))
                    Text("EN EL CAMPO", color = C.Dim, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    info.xi.forEachIndexed { i, p ->
                        val tired = (p.fitness - 0.22 * 45).toInt().coerceAtLeast(0)
                        PlayerLine(
                            com.example.misterfc.engine.Spots.primary(p).label, posColor(p.pos), "${flagOf(p.nat)} ${p.name}", "${p.ovr}", "forma $tired%",
                            selected == i, if (tired < 60) C.Red else C.Dim
                        ) { selected = if (selected == i) -1 else i; msg = "" }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("BANQUILLO", color = C.Dim, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    if (info.bench.isEmpty()) Text("No hay suplentes disponibles.", color = C.Dim, fontSize = 13.sp)
                    for (p in info.bench) {
                        PlayerLine(com.example.misterfc.engine.Spots.primary(p).label, posColor(p.pos), "${flagOf(p.nat)} ${p.name}", "${p.ovr}", "forma ${p.fitness}%", false, C.Dim) {
                            if (selected < 0) msg = "Primero elige a quién sacas."
                            else {
                                val r = vm.liveSub(selected, p.id)
                                msg = r ?: ""
                                if (r == null) selected = -1
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
                Button(onClick = { vm.finishLive() }, modifier = Modifier.fillMaxWidth().height(54.dp).padding(bottom = 4.dp)) {
                    Text("▶ Empezar la segunda parte", fontWeight = FontWeight.Black, fontSize = 16.sp)
                }
                Spacer(Modifier.height(56.dp))
            }
        }
    }
}

@Composable
private fun Chip(text: String, on: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(12.dp)).background(if (on) C.Accent else C.CardHi).clickable { onClick() }.padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) { Text(text, color = if (on) C.Bg else C.Text, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1) }
}

@Composable
private fun PlayerLine(pos: String, pc: Color, name: String, ovr: String, sub: String, sel: Boolean, subColor: Color, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(12.dp))
            .background(if (sel) C.Accent.copy(alpha = 0.18f) else C.Card)
            .border(if (sel) 1.5.dp else 0.dp, if (sel) C.Accent else Color.Transparent, RoundedCornerShape(12.dp))
            .clickable { onClick() }.padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(pos, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp,
            modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(pc).padding(horizontal = 6.dp, vertical = 2.dp))
        Spacer(Modifier.width(8.dp))
        Text(name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Text(sub, color = subColor, fontSize = 11.sp)
        Spacer(Modifier.width(8.dp))
        Text(ovr, fontWeight = FontWeight.Black, fontSize = 16.sp)
    }
}


/** Momento clave a mitad del partido: elegir pateador de penal o decidir la táctica del final. */
@Composable
fun MomentDialog(vm: GameViewModel, g: Game, mo: com.example.misterfc.engine.Sim.Moment) {
    val info = g.liveInfo()
    Dialog(onDismissRequest = {}, properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false, usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = C.Bg.copy(alpha = 0.96f)) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 14.dp)) {
                Box(
                    Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 8.dp).clip(RoundedCornerShape(26.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF1A2A4A), Color(0xFF0F2D2A)))).border(1.dp, Color(0xFF2C3A57), RoundedCornerShape(26.dp)).padding(16.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(info?.homeName ?: "", Modifier.weight(1f), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(110.dp)) {
                            Text("${info?.homeGoals ?: 0} - ${info?.awayGoals ?: 0}", fontSize = 48.sp, fontWeight = FontWeight.ExtraBold, fontFamily = Display)
                            Text("${mo.minute}'", color = C.Accent, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                        }
                        Text(info?.awayName ?: "", Modifier.weight(1f), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
                Text(if (mo.kind == 1) "MOMENTO CLAVE" else "DECISIÓN DEL ENTRENADOR", color = C.Gold, fontWeight = FontWeight.ExtraBold, fontFamily = Display, fontSize = 18.sp, modifier = Modifier.padding(top = 8.dp))
                Text(mo.text, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(vertical = 6.dp))
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    if (mo.kind == 1) {
                        Text("Elige a tu pateador. El porcentaje es su probabilidad de marcar.", color = C.Dim, fontSize = 13.sp, modifier = Modifier.padding(bottom = 6.dp))
                        val kit = com.example.misterfc.engine.Kits.of(g.userClub)
                        mo.takers.forEachIndexed { i, p ->
                            Panel(onClick = { vm.liveDecide(i) }, color = if (i == 0) Color(0xFF123B2E) else C.Card) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(54.dp).clip(CircleShape).border(2.dp, posColor(p.pos), CircleShape)) { FaceAvatar(p, kit, 54.dp) }
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(p.name, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("Media ${p.ovr} · ${flagOf(p.nat)} ${p.age} años", color = C.Dim, fontSize = 12.sp)
                                    }
                                    Text("${mo.pct[i]}%", color = C.Accent, fontWeight = FontWeight.ExtraBold, fontFamily = Display, fontSize = 28.sp)
                                }
                            }
                        }
                    } else {
                        Text("Cambiar el estilo ahora afecta a los últimos 15 minutos.", color = C.Dim, fontSize = 13.sp, modifier = Modifier.padding(bottom = 8.dp))
                        mo.options.forEachIndexed { i, label ->
                            val st = mo.styles.getOrNull(i)
                            Button(
                                onClick = { vm.liveDecide(i) }, modifier = Modifier.fillMaxWidth().height(58.dp).padding(vertical = 4.dp), shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (i == 0) C.CardHi else if (st == com.example.misterfc.engine.Style.ATTACKING) C.Accent else C.Blue,
                                    contentColor = if (i == 0) C.Text else Color(0xFF04130C)
                                )
                            ) { Text(label, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp) }
                        }
                    }
                }
                Spacer(Modifier.height(56.dp))
            }
        }
    }
}
