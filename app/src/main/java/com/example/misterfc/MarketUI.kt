package com.example.misterfc

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.misterfc.engine.Countries
import com.example.misterfc.engine.Game
import com.example.misterfc.engine.Kits
import com.example.misterfc.engine.Player

/** Cabecera del mercado: nombre de la liga, estado y saldo. */
@Composable
fun MarketHeader(g: Game) {
    val c = g.userClub
    Box(
        Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp).clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF1A2A4A), Color(0xFF10203A))))
            .border(1.dp, Color(0xFF2C3A57), RoundedCornerShape(24.dp)).padding(16.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("MERCADO DE FICHAJES", color = C.Dim, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text(g.leagueName(), fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, fontFamily = Display, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(g.windowText(), color = if (g.transferWindow() == 0) C.Red else C.Dim, fontSize = 12.sp)
            }
            Column(horizontalAlignment = Alignment.End) {
                Box(Modifier.clip(RoundedCornerShape(50)).background(C.Accent.copy(alpha = 0.16f)).border(1.dp, C.Accent.copy(alpha = 0.5f), RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 4.dp)) {
                    Text(if (g.transferWindow() == 0) "Cerrado" else "Abierto", color = if (g.transferWindow() == 0) C.Red else C.Accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
                Spacer(Modifier.height(6.dp))
                Text(g.money(animatedMoney(c.money)), color = C.Gold, fontWeight = FontWeight.ExtraBold, fontFamily = Display, fontSize = 24.sp)
                val bl = g.blockedMoney()
                if (bl > 0) Text("${g.money(bl)} en pujas", color = C.Dim, fontSize = 11.sp)
            }
        }
    }
}

/** Selector desplegable con el aspecto de los campos del mercado. */
@Composable
fun DropField(label: String, value: String, options: List<String>, modifier: Modifier = Modifier, onPick: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Column(modifier) {
        Text(label, color = C.Dim, fontSize = 13.sp, modifier = Modifier.padding(bottom = 4.dp))
        Box {
            Row(
                Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(14.dp)).background(C.Bg)
                    .border(1.dp, C.Line, RoundedCornerShape(14.dp)).clickable { open = true }.padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(value, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("▾", color = C.Dim)
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                options.forEachIndexed { i, o -> DropdownMenuItem(text = { Text(o) }, onClick = { open = false; onPick(i) }) }
            }
        }
    }
}

/** Botón de selección grande (posiciones, tipo de mercado). */
@Composable
fun SegChip(text: String, on: Boolean, modifier: Modifier = Modifier, big: Boolean = false, onClick: () -> Unit) {
    Box(
        modifier.height(if (big) 46.dp else 38.dp).clip(RoundedCornerShape(12.dp))
            .background(if (on) C.Accent else C.CardHi).clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = if (on) Color(0xFF04130C) else C.Text, fontWeight = if (on) FontWeight.ExtraBold else FontWeight.SemiBold, fontSize = if (big) 15.sp else 13.sp)
    }
}

/** Ojeador: revela el potencial de todos los jugadores que se ven en la lista. */
@Composable
fun ScoutBoost(vm: GameViewModel, g: Game, players: List<Player>) {
    val ids = players.map { it.id }.take(30)
    val cost = g.scoutManyCost(ids)
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(C.CardHi).border(1.dp, C.Line, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                Text("🔍", fontSize = 20.sp)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Ojeador", color = C.Blue, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
                Text(if (cost == 0) "Ya conoces el potencial de esta lista" else "Revela el potencial real de la lista", color = C.Dim, fontSize = 12.sp)
            }
            Button(
                onClick = { vm.doAction { it.scoutMany(ids) } }, enabled = cost > 0, shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = C.Blue, contentColor = Color(0xFF04101C)),
                contentPadding = PaddingValues(horizontal = 12.dp)
            ) { Text(if (cost > 0) "Ojear ${g.money(cost)}" else "Listo", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp) }
        }
    }
}

@Composable
fun ResultsCount(n: Int) {
    Text("$n jugadores encontrados", color = C.Dim, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp, bottom = 2.dp))
}

/** Tarjeta de jugador del mercado: cara, media, posición, forma, precio y botones a la derecha. */
@Composable
fun MarketPlayerCard(
    vm: GameViewModel, g: Game, p: Player, clubName: String, kit: Kits.Kit,
    priceMain: String, priceSub: String,
    bg: Color = C.Card,
    extra: @Composable ColumnScope.() -> Unit = {},
    actions: @Composable ColumnScope.() -> Unit
) {
    val pr = g.scoutedPotential(p)
    val potText = if (g.isScouted(p) || pr.first == pr.last) "POT ${pr.first}" else "POT ${pr.first}-${pr.last}"
    val nation = Countries.get(p.nat)
    Panel(color = bg) {
        Row(verticalAlignment = Alignment.Top) {
            Box(Modifier.width(74.dp).height(86.dp)) {
                Box(Modifier.padding(top = 6.dp).size(64.dp).clip(CircleShape).border(2.dp, posColor(p.pos), CircleShape)) { FaceAvatar(p, kit, 64.dp) }
                Box(
                    Modifier.align(Alignment.TopEnd).size(28.dp).clip(CircleShape).background(ratingColor(p.ovr)).border(2.dp, C.Card, CircleShape),
                    contentAlignment = Alignment.Center
                ) { Text("${p.ovr}", color = Color.White, fontWeight = FontWeight.Black, fontSize = 12.sp) }
                Box(Modifier.align(Alignment.BottomStart).offset(x = 2.dp)) { SpotChip(p, false) }
            }
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (g.isFav(p.id)) "★" else "☆", color = C.Gold, fontSize = 18.sp,
                        modifier = Modifier.clickable { vm.act { it.toggleFav(p.id) } }.padding(end = 4.dp))
                    Text(p.name, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text("${p.age} años · $clubName", color = C.Dim, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${flagOf(p.nat)} ${nation?.name ?: ""}", color = C.Dim, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 3.dp)) {
                    Text("Forma", color = C.Dim, fontSize = 11.sp)
                    Spacer(Modifier.width(6.dp))
                    SmallBar((p.fitness / 100f).coerceIn(0f, 1f), if (p.fitness >= 70) C.Accent else if (p.fitness >= 40) C.Gold else C.Red, Modifier.weight(1f), 5)
                    Text(" ${p.fitness}%", color = C.Dim, fontSize = 11.sp)
                }
                Text(priceMain, color = C.Accent, fontWeight = FontWeight.ExtraBold, fontFamily = Display, fontSize = 21.sp, modifier = Modifier.padding(top = 4.dp))
                Text(priceSub, color = C.Dim, fontSize = 11.sp)
                extra()
            }
            Spacer(Modifier.width(6.dp))
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.width(88.dp)) {
                Text(potText, color = C.Dim, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                actions()
            }
        }
    }
}

/** El dinero sube o baja contando, en vez de saltar de golpe. */
@Composable
fun animatedMoney(v: Number): Long {
    val target = v.toFloat()
    val shown by androidx.compose.animation.core.animateFloatAsState(target, androidx.compose.animation.core.tween(800, easing = androidx.compose.animation.core.FastOutSlowInEasing), label = "money")
    return shown.toLong()
}

/** Botón que se encoge un poco al pulsarlo. */
@Composable
fun CardButton(text: String, color: Color, onClick: () -> Unit) {
    val src = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val sc by androidx.compose.animation.core.animateFloatAsState(if (pressed) 0.94f else 1f, androidx.compose.animation.core.tween(90), label = "press")
    Button(
        onClick = onClick, interactionSource = src,
        modifier = Modifier.fillMaxWidth().height(38.dp).graphicsLayer { scaleX = sc; scaleY = sc }, shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = Color(0xFF04130C)),
        contentPadding = PaddingValues(horizontal = 4.dp)
    ) { Text(text, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, maxLines = 1) }
    Spacer(Modifier.height(6.dp))
}
