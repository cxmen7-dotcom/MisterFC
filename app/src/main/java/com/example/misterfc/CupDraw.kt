package com.example.misterfc

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.misterfc.engine.CupDraw
import com.example.misterfc.engine.Game
import com.example.misterfc.engine.IntlCup
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

private val BALLS = listOf(Color(0xFF2EE59D), Color(0xFFF5B83D), Color(0xFF5AA9FF), Color(0xFFFF5D6C), Color(0xFFEAF0FA))

@Composable
private fun DrawPair(vm: GameViewModel, g: Game, pair: IntArray, big: Boolean) {
    val mine = pair.contains(g.userClubId)
    val shape = RoundedCornerShape(16.dp)
    val sz = if (big) 54.dp else 34.dp
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(shape)
            .background(if (mine) Color(0x22F5B83D) else C.Card)
            .border(1.dp, if (mine) C.Gold else C.Line, shape)
            .padding(horizontal = 10.dp, vertical = if (big) 12.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for ((i, id) in pair.withIndex()) {
            val c = g.clubs[id]
            if (i == 1) Text("vs", color = C.Dim, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 8.dp))
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = if (i == 0) Arrangement.Start else Arrangement.End) {
                if (i == 1) Text(c.name, fontWeight = FontWeight.Bold, fontSize = if (big) 15.sp else 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.End, modifier = Modifier.weight(1f, fill = false))
                if (i == 1) Spacer(Modifier.width(8.dp))
                ClubBadge(c.name, c.id, sz, if (c.isUser) vm.crest else null, DataPack.of(c))
                if (i == 0) Spacer(Modifier.width(8.dp))
                if (i == 0) Text(c.name, fontWeight = FontWeight.Bold, fontSize = if (big) 15.sp else 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            }
        }
    }
}

/** Sorteo de la ronda de copa: bombo animado y cruces que van saliendo uno a uno. */
@Composable
fun CupDrawDialog(vm: GameViewModel, g: Game, d: CupDraw, onClose: () -> Unit) {
    var shown by remember { mutableStateOf(0) }
    var fast by remember { mutableStateOf(false) }
    LaunchedEffect(fast) { while (shown < d.pairs.size) { delay(if (fast) 50L else 850L); shown++ } }
    val done = shown >= d.pairs.size
    val inf = rememberInfiniteTransition(label = "bombo")
    val ang by inf.animateFloat(0f, 360f, infiniteRepeatable(tween(2600, easing = LinearEasing)), label = "ang")
    Dialog(onDismissRequest = {}, properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = false, dismissOnClickOutside = false)) {
        Surface(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(10.dp), color = C.Bg, shape = RoundedCornerShape(26.dp)) {
            Column(Modifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("SORTEO DE COPA", fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 26.sp, color = C.Gold)
                Text(d.roundName, color = C.Dim, fontSize = 14.sp)
                Spacer(Modifier.height(6.dp))
                Box(Modifier.size(110.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        val r = size.minDimension / 2f
                        drawCircle(C.Glow, radius = r)
                        drawCircle(C.Accent, radius = r - 2.dp.toPx(), style = Stroke(3.dp.toPx()))
                        val orbit = r * 0.62f
                        val speed = if (done) 0f else 1f
                        for (i in 0 until 9) {
                            val a = Math.toRadians((ang * speed + i * 40.0 + i * i * 3.0))
                            drawCircle(BALLS[i % BALLS.size], radius = 9.dp.toPx(),
                                center = Offset(center.x + (orbit * cos(a)).toFloat(), center.y + (orbit * sin(a)).toFloat()))
                        }
                    }
                    Text(if (done) "✔" else "$shown/${d.pairs.size}", fontFamily = Display, fontWeight = FontWeight.Black, fontSize = 26.sp)
                }
                Spacer(Modifier.height(10.dp))
                if (shown > 0) {
                    Text(if (done) "Todos los cruces" else "Sale el cruce ${shown}", color = C.Dim, fontSize = 12.sp)
                    DrawPair(vm, g, d.pairs[shown - 1], big = true)
                }
                if (done) {
                    val p = d.pairs[d.userIndex]
                    val home = p[0] == g.userClubId
                    val opp = g.clubs[if (home) p[1] else p[0]]
                    Text("Tu rival: ${opp.name} · ${if (home) "juegas en casa" else "juegas de visitante"}", color = C.Gold, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 8.dp))
                    Button(onClick = onClose, modifier = Modifier.fillMaxWidth().height(50.dp)) { Text("Continuar", fontWeight = FontWeight.Bold) }
                } else {
                    TextButton(onClick = { fast = true }) { Text("Saltar animación") }
                }
                Spacer(Modifier.height(6.dp))
                LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                    items((shown - 2 downTo 0).toList()) { i -> DrawPair(vm, g, d.pairs[i], big = false) }
                }
            }
        }
    }
}


/** Sorteo de octavos de la Copa Mundial de Campeones (se celebró al cierre de la temporada): cruces, tu camino y premio. */
@Composable
fun WorldDrawDialog(g: Game, cup: IntlCup, onClose: () -> Unit) {
    val pairs = cup.teams.map { it.substringBefore("|") to it.substringAfter("|") }
    var shown by remember { mutableStateOf(0) }
    var fast by remember { mutableStateOf(false) }
    LaunchedEffect(fast) { while (shown < pairs.size) { delay(if (fast) 50L else 700L); shown++ } }
    val done = shown >= pairs.size
    val me = g.userClub.name
    val mine = g.worldUserPair(cup)
    val inf = rememberInfiniteTransition(label = "bomboW")
    val ang by inf.animateFloat(0f, 360f, infiniteRepeatable(tween(2600, easing = LinearEasing)), label = "angW")
    @Composable
    fun Row2(p: Pair<String, String>, big: Boolean) {
        val isMine = p.first.endsWith(" $me") || p.second.endsWith(" $me")
        val shape = RoundedCornerShape(16.dp)
        Row(
            Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(shape)
                .background(if (isMine) Color(0x22F5B83D) else C.Card)
                .border(1.dp, if (isMine) C.Gold else C.Line, shape)
                .padding(horizontal = 12.dp, vertical = if (big) 14.dp else 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(p.first, fontWeight = FontWeight.Bold, fontSize = if (big) 15.sp else 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Text("vs", color = C.Dim, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 8.dp))
            Text(p.second, fontWeight = FontWeight.Bold, fontSize = if (big) 15.sp else 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
        }
    }
    Dialog(onDismissRequest = {}, properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = false, dismissOnClickOutside = false)) {
        Surface(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(10.dp), color = C.Bg, shape = RoundedCornerShape(26.dp)) {
            Column(Modifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("🌍 COPA MUNDIAL DE CAMPEONES", fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, color = C.Gold, textAlign = TextAlign.Center)
                Text("Sorteo de octavos · Temporada ${cup.season}", color = C.Dim, fontSize = 13.sp)
                Spacer(Modifier.height(6.dp))
                Box(Modifier.size(100.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        val r = size.minDimension / 2f
                        drawCircle(C.Glow, radius = r)
                        drawCircle(C.Accent, radius = r - 2.dp.toPx(), style = Stroke(3.dp.toPx()))
                        val orbit = r * 0.62f
                        for (i in 0 until 9) {
                            val a = Math.toRadians((if (done) 0.0 else ang.toDouble()) + i * 40.0 + i * i * 3.0)
                            drawCircle(BALLS[i % BALLS.size], radius = 8.dp.toPx(), center = Offset(center.x + (orbit * cos(a)).toFloat(), center.y + (orbit * sin(a)).toFloat()))
                        }
                    }
                    Text(if (done) "✔" else "$shown/${pairs.size}", fontFamily = Display, fontWeight = FontWeight.Black, fontSize = 24.sp)
                }
                Spacer(Modifier.height(8.dp))
                if (shown > 0 && !done) Row2(pairs[shown - 1], true)
                if (done) {
                    if (mine != null) Text("Tu rival en octavos: ${mine.first.substringAfter(" ")} · ${if (mine.second == "casa") "juegas en casa" else "juegas de visitante"}", color = C.Gold, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 6.dp))
                    Text("Tu torneo: ${cup.userFinish} · premio +${g.money(cup.prize)}", color = C.Accent, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(6.dp))
                    Button(onClick = onClose, modifier = Modifier.fillMaxWidth().height(50.dp)) { Text("Continuar", fontWeight = FontWeight.Bold) }
                } else TextButton(onClick = { fast = true }) { Text("Saltar animación") }
                Spacer(Modifier.height(6.dp))
                LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                    if (done) {
                        items(pairs) { p -> Row2(p, false) }
                        item { Text("Tus partidos", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp, bottom = 2.dp)) }
                        items(cup.lines.filter { it.contains(me) }) { l -> Text(l, fontSize = 12.sp, modifier = Modifier.padding(vertical = 2.dp)) }
                        item { Text("Campeón: ${cup.champion}", color = C.Gold, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp)) }
                    } else items((shown - 2 downTo 0).toList()) { i -> Row2(pairs[i], false) }
                }
            }
        }
    }
}
