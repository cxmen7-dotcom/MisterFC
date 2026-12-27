package com.example.misterfc

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.scale
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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
import com.example.misterfc.engine.Game
import com.example.misterfc.engine.MatchReport
import kotlinx.coroutines.delay

/** Centro de partido: marcador en vivo animado, cronología, estadísticas y jugador del partido. */
@Composable
fun MatchCenter(r: MatchReport, g: Game?, startMinute: Int = 0, onContinue: () -> Unit) {
    val res = r.result
    val lastMin = remember(r) { maxOf(if (res.extraTime) 120 else 90, (res.events.filter { it.type != EventType.SHOOTOUT }.maxOfOrNull { it.minute } ?: 0)) }
    var clock by remember(r) { mutableIntStateOf(startMinute) }
    var finished by remember(r) { mutableStateOf(false) }
    var goalAnim by remember(r) { mutableStateOf<PitchGoal?>(null) }
    var animKey by remember(r) { mutableIntStateOf(0) }
    LaunchedEffect(r) {
        while (clock < lastMin && !finished) {
            delay(65); clock++
            if (clock > startMinute && !finished) {
                // cada gol se detiene un momento para ver la jugada en el campo
                for (e in res.events) if (e.minute == clock && e.type == EventType.GOAL && !finished) {
                    animKey++; goalAnim = PitchGoal(e.home, animKey); delay(1750)
                }
            }
        }
        finished = true
    }
    val shownEvents = if (finished) res.events else res.events.filter { it.minute <= clock && it.type != EventType.SHOOTOUT }
    val hg = if (finished) res.homeGoals else shownEvents.count { it.type == EventType.GOAL && it.home }
    val ag = if (finished) res.awayGoals else shownEvents.count { it.type == EventType.GOAL && !it.home }
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val early = remember(r) { res.events.filter { it.minute <= startMinute && it.type == EventType.GOAL } }
    var lastGoals by remember(r) { mutableIntStateOf(early.size) }
    val goalsNow = shownEvents.count { it.type == EventType.GOAL }
    LaunchedEffect(goalsNow) {
        if (goalsNow > lastGoals && !finished) haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
        lastGoals = goalsNow
    }
    val mineNow = shownEvents.count { it.type == EventType.GOAL && it.home == r.userIsHome }
    val rivalNow = shownEvents.count { it.type == EventType.GOAL && it.home != r.userIsHome }
    var lastMine by remember(r) { mutableIntStateOf(early.count { it.home == r.userIsHome }) }
    var lastRival by remember(r) { mutableIntStateOf(early.count { it.home != r.userIsHome }) }
    LaunchedEffect(mineNow, rivalNow) {
        if (!finished) {
            if (mineNow > lastMine) Sound.play(Sound.Fx.GOAL) else if (rivalNow > lastRival) Sound.play(Sound.Fx.GOAL_AGAINST)
        }
        lastMine = mineNow; lastRival = rivalNow
    }
    LaunchedEffect(finished) {
        if (finished) { Sound.play(Sound.Fx.WHISTLE); delay(700); Sound.play(if (r.userWon) Sound.Fx.WIN else if (r.userLost) Sound.Fx.LOSE else Sound.Fx.CLICK) }
    }
    val home = g?.clubs?.getOrNull(r.homeId)
    val away = g?.clubs?.getOrNull(r.awayId)

    Dialog(onDismissRequest = { if (finished) onContinue() else finished = true }, properties = DialogProperties(dismissOnBackPress = true, dismissOnClickOutside = false, usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = C.Bg) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 14.dp)) {
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(r.round + (if (r.classic) "  ·  🔥 CLÁSICO" else ""), color = if (r.classic) C.Gold else C.Dim, fontSize = 13.sp, fontWeight = if (r.classic) FontWeight.Black else FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    if (!finished) {
                        val blink by rememberInfiniteTransition(label = "live").animateFloat(1f, 0.25f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "b")
                        Box(Modifier.size(8.dp).clip(CircleShape).background(C.Red.copy(alpha = blink)))
                        Text("  EN VIVO", color = C.Red, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                    }
                }
                if (r.envText.isNotEmpty()) Text(r.envText, color = C.Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
                // Marcador
                Box(Modifier.fillMaxWidth().padding(vertical = 8.dp).clip(RoundedCornerShape(26.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF1A2A4A), Color(0xFF0F2D2A)))).border(1.dp, Color(0xFF2C3A57), RoundedCornerShape(26.dp)).padding(16.dp)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            SideCol(r.homeName, home, Modifier.weight(1f))
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(110.dp)) {
                                val pulse = remember { Animatable(1f) }
                                LaunchedEffect(hg + ag) { if (hg + ag > 0) { pulse.snapTo(1.35f); pulse.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 260f)) } }
                                Text("$hg - $ag", fontSize = 52.sp, fontWeight = FontWeight.ExtraBold, fontFamily = Display, modifier = Modifier.scale(pulse.value))
                                Text(if (finished) "Final" else "${clock.coerceAtMost(lastMin)}'", color = if (finished) C.Dim else C.Accent,
                                    fontWeight = FontWeight.ExtraBold)
                            }
                            SideCol(r.awayName, away, Modifier.weight(1f))
                        }
                        if (!finished) {
                            val prog by animateFloatAsState((clock / lastMin.toFloat()).coerceIn(0f, 1f), tween(80), label = "prog")
                            BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 14.dp).height(12.dp)) {
                                val w = maxWidth
                                Box(Modifier.align(Alignment.CenterStart).fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(C.Line))
                                Box(Modifier.align(Alignment.CenterStart).fillMaxWidth(prog).height(6.dp).clip(RoundedCornerShape(3.dp)).background(C.Accent))
                                for (e in shownEvents) {
                                    val col = when (e.type) { EventType.GOAL -> C.Gold; EventType.RED -> C.Red; EventType.YELLOW -> Color(0xFFFFE066); else -> null } ?: continue
                                    Box(Modifier.align(Alignment.CenterStart).offset(x = w * (e.minute / lastMin.toFloat()).coerceIn(0f, 1f) - 5.dp).size(10.dp).clip(CircleShape).background(col).border(2.dp, Color(0xFF10203A), CircleShape))
                                }
                            }
                        }
                        if (finished && res.penHome >= 0) Text("Penales: ${res.penHome}-${res.penAway}", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
                        if (finished && res.extraTime) Text("Hubo prórroga", color = C.Dim, fontSize = 12.sp)
                    }
                }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    PitchView(
                        home?.formation ?: com.example.misterfc.engine.Formation.F442, away?.formation ?: com.example.misterfc.engine.Formation.F442,
                        if (home != null) com.example.misterfc.engine.Kits.of(home) else com.example.misterfc.engine.Kits.Kit(0, 0xFFD32F2F.toInt(), 0xFFF5F5F5.toInt()),
                        if (away != null) com.example.misterfc.engine.Kits.of(away) else com.example.misterfc.engine.Kits.Kit(0, 0xFF1E5FD8.toInt(), 0xFFF5F5F5.toInt()),
                        res.homePossession, goalAnim
                    )
                    if (!finished) Stats(r, shownEvents, (clock / lastMin.toFloat()).coerceIn(0f, 1f))
                    if (finished && res.goals.isNotEmpty()) Text("Toca un gol de la cronología para ver la repetición.", color = C.Dim, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                    if (finished) {
                        val headline = when { r.userWon -> "¡Victoria!"; r.userLost -> "Derrota"; else -> "Empate" }
                        Text(headline, fontWeight = FontWeight.Black, fontSize = 22.sp, color = if (r.userLost) C.Red else C.Accent,
                            modifier = Modifier.padding(vertical = 4.dp))
                        Button(onClick = onContinue, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(14.dp)) { Text("Continuar", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp) }
                        Stats(r, res.events, 1f)
                        Scorers(r)
                        Motm(r)
                        if (g != null) Ratings(r, g)
                        Panel { KeyValue("Asistencia", "${r.attendance}"); if (r.userIsHome) KeyValue("Taquilla", g?.money(r.gate) ?: "€${r.gate}") }
                    }
                    SectionTitle(if (finished) "Cronología" else "En vivo")
                    if (shownEvents.isEmpty()) Text(if (finished) "Partido sin incidencias." else "Rueda el balón…", color = C.Dim)
                    for (e in shownEvents.reversed()) {
                        val dotColor = when (e.type) {
                            EventType.GOAL -> C.Accent; EventType.YELLOW -> C.Gold; EventType.RED -> C.Red
                            EventType.INJURY -> C.Blue; EventType.SUB -> C.Dim; EventType.SHOOTOUT -> C.Gold; EventType.PENALTY -> C.Gold
                        }
                        val big = e.type == EventType.GOAL
                        Surface(shape = RoundedCornerShape(14.dp), color = if (big) Color(0xFF123B2E) else C.Card, border = BorderStroke(1.dp, if (big) C.Accent.copy(alpha = 0.4f) else C.Line),
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp).then(
                                if (big && finished) Modifier.clickable { animKey++; goalAnim = PitchGoal(e.home, animKey) } else Modifier
                            )) {
                            Row(Modifier.padding(horizontal = 12.dp, vertical = if (big) 10.dp else 7.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("${e.minute}'", color = C.Dim, modifier = Modifier.width(36.dp), fontSize = 13.sp)
                                Box(Modifier.size(if (big) 12.dp else 8.dp).clip(CircleShape).background(dotColor))
                                Spacer(Modifier.width(10.dp))
                                Text(e.text, fontSize = 13.sp, fontWeight = if (big) FontWeight.Bold else FontWeight.Normal)
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
                if (!finished) OutlinedButton(onClick = { finished = true }, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(14.dp)) { Text("Saltar al resultado", fontWeight = FontWeight.Bold) }
                else Button(onClick = onContinue, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(14.dp)) { Text("Continuar", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp) }
                // En el diálogo a pantalla completa la barra de navegación del teléfono tapa el borde inferior.
                Spacer(Modifier.height(64.dp))
            }
        }
    }
}

@Composable
private fun SideCol(name: String, club: com.example.misterfc.engine.Club?, modifier: Modifier) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
        if (club != null) Jersey(club, 56.dp)
        Spacer(Modifier.height(4.dp))
        Text(name, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis, fontSize = 13.sp)
    }
}

@Composable
private fun StatBar(label: String, a: Int, b: Int, suffix: String = "") {
    Column(Modifier.padding(vertical = 4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("$a$suffix", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text(label, color = C.Dim, fontSize = 12.sp)
            Text("$b$suffix", fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
        Row(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(C.Line)) {
            Box(Modifier.weight(a.coerceAtLeast(1).toFloat()).fillMaxHeight().background(C.Accent))
            Spacer(Modifier.width(2.dp))
            Box(Modifier.weight(b.coerceAtLeast(1).toFloat()).fillMaxHeight().background(C.Gold))
        }
    }
}

@Composable
private fun Stats(r: MatchReport, events: List<com.example.misterfc.engine.MatchEvent>, progress: Float) {
    val res = r.result
    fun cnt(t: EventType, home: Boolean) = events.count { it.type == t && it.home == home }
    Panel {
        StatBar("Tiros", Math.round(res.homeShots * progress), Math.round(res.awayShots * progress))
        StatBar("Posesión", res.homePossession, 100 - res.homePossession, "%")
        if (progress >= 0.999f) {
            val x = com.example.misterfc.engine.MatchStats.extra(res)
            StatBar("Tiros a puerta", x.onTargetH, x.onTargetA)
            StatBar("Córners", x.cornersH, x.cornersA)
            StatBar("Faltas", x.foulsH, x.foulsA)
        }
        StatBar("Amarillas", cnt(EventType.YELLOW, true), cnt(EventType.YELLOW, false))
        StatBar("Rojas", cnt(EventType.RED, true), cnt(EventType.RED, false))
    }
}

@Composable
private fun Scorers(r: MatchReport) {
    val res = r.result
    if (res.goals.isEmpty()) return
    fun line(home: Boolean): List<String> =
        res.goals.filter { it.home == home }.groupBy { it.scorerId }.map { (id, l) ->
            (r.playerNames[id] ?: "Jugador") + if (l.size > 1) " ×${l.size}" else ""
        }
    Panel {
        Text("Goleadores", fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) { for (s in line(true)) Text("⚽ $s", fontSize = 13.sp) }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) { for (s in line(false)) Text("$s ⚽", fontSize = 13.sp) }
        }
    }
}

@Composable
private fun Motm(r: MatchReport) {
    val res = r.result
    // Jugador del partido: más goles, luego más asistencias, preferencia por el equipo ganador.
    val score = HashMap<Int, Double>()
    for (gl in res.goals) {
        val win = if (res.homeWon) gl.home else if (res.awayWon) !gl.home else true
        score[gl.scorerId] = (score[gl.scorerId] ?: 0.0) + 3.0 + (if (win) 0.5 else 0.0)
        if (gl.assistId >= 0) score[gl.assistId] = (score[gl.assistId] ?: 0.0) + 1.5
    }
    val best = score.maxByOrNull { it.value }?.key ?: return
    val name = r.playerNames[best] ?: return
    Panel(color = Color(0xFF3A2C10)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("⭐", fontSize = 28.sp)
            Spacer(Modifier.width(10.dp))
            Column {
                Text("Jugador del partido", color = C.Gold, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text(name, fontWeight = FontWeight.Black, fontSize = 17.sp)
                val gs = res.goals.count { it.scorerId == best }; val asst = res.goals.count { it.assistId == best }
                Text(listOfNotNull(if (gs > 0) "$gs gol(es)" else null, if (asst > 0) "$asst asistencia(s)" else null).joinToString(" · "), color = C.Dim, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun Ratings(r: MatchReport, g: Game) {
    val uc = g.userClub
    val rated = com.example.misterfc.engine.MatchStats.ratings(r.result, r.userIsHome, uc.players)
    if (rated.isEmpty()) return
    Panel {
        Text("Notas de tus jugadores", fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        for ((i, x) in rated.withIndex()) {
            val col = when { x.rating >= 8.0 -> C.Accent; x.rating >= 6.5 -> C.Text; x.rating >= 5.5 -> C.Gold; else -> C.Red }
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("%.1f".format(x.rating), Modifier.width(40.dp), fontWeight = FontWeight.Black, color = col, fontSize = 15.sp)
                Text(x.player.pos.label.take(3).uppercase(), Modifier.width(36.dp), color = C.Dim, fontSize = 11.sp)
                Text(x.player.name, Modifier.weight(1f), fontSize = 13.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    fontWeight = if (i == 0) FontWeight.Bold else FontWeight.Normal)
                Text(buildString {
                    if (x.goals > 0) append("⚽".repeat(x.goals.coerceAtMost(4)))
                    if (x.assists > 0) append("🅰".repeat(x.assists.coerceAtMost(3)))
                    if (x.yellow) append("🟨"); if (x.red) append("🟥")
                    append(" ${x.minutes}'")
                }, fontSize = 12.sp, color = C.Dim)
            }
        }
    }
}
