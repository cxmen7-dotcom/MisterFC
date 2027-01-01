package com.example.misterfc

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.misterfc.engine.Game
import com.example.misterfc.engine.Kits
import com.example.misterfc.engine.Player
import com.example.misterfc.engine.Spot
import com.example.misterfc.engine.Spots

/** Coordenadas (0..1) de cada puesto de un esquema sobre el campo vertical: el arco abajo, el ataque arriba. */
fun spotLayout(spots: List<Spot>): List<Pair<Float, Float>> {
    val res = arrayOfNulls<Pair<Float, Float>>(spots.size)
    val hasFwdWide = spots.any { it == Spot.EI || it == Spot.ED }
    fun rowY(s: Spot): Float = when (s) {
        Spot.POR -> 0.905f
        Spot.LTI, Spot.DFC, Spot.LTD -> 0.755f
        Spot.MCD -> 0.575f
        Spot.MI, Spot.MC, Spot.MD -> 0.455f
        Spot.MCO -> 0.34f
        Spot.EI, Spot.ED -> 0.2f
        Spot.DC -> if (hasFwdWide) 0.105f else 0.13f
    }
    val groups = spots.indices.groupBy { rowY(spots[it]) }
    for ((y, idxs) in groups) {
        val left = idxs.filter { spots[it] == Spot.LTI || spots[it] == Spot.MI || spots[it] == Spot.EI }
        val right = idxs.filter { spots[it] == Spot.LTD || spots[it] == Spot.MD || spots[it] == Spot.ED }
        val cen = idxs - left.toSet() - right.toSet()
        for (i in left) res[i] = 0.13f to y
        for (i in right) res[i] = 0.87f to y
        val wide = left.isNotEmpty() || right.isNotEmpty()
        val n = cen.size
        if (n == 1) res[cen[0]] = 0.5f to y
        else if (n > 1) {
            val span = if (wide) minOf(0.4f, 0.14f * n) else minOf(0.72f, 0.1f + 0.14f * n)
            for ((k, i) in cen.withIndex()) res[i] = (0.5f + span * (k.toFloat() / (n - 1) - 0.5f)) to y
        }
    }
    return res.map { it ?: (0.5f to 0.5f) }
}

private fun fitColor(f: Double): Color = when {
    f >= 0.995 -> Color(0xFF3DDC97)
    f >= 0.955 -> Color(0xFFF2C230)
    else -> Color(0xFFEF4444)
}

/** Campo de la táctica: cada jugador con su cara, su puesto, su media y cuánto rinde en ese puesto. */
@Composable
fun TacticPitch(g: Game, xi: List<Player>, spots: List<Spot>, enabled: Boolean, selected: Int = -1, tiredBy: Double = 0.0, onPick: (Int) -> Unit) {
    val kit = Kits.of(g.userClub)
    val pos = remember(spots) { spotLayout(spots) }
    val cap = g.captain()
    val vice = g.vice()
    BoxWithConstraints(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color(0xFF11221B))) {
        val w = maxWidth; val h = w * 1.78f
        Box(Modifier.fillMaxWidth().height(h)) {
            Canvas(Modifier.fillMaxSize()) {
                val line = Color(0x2EFFFFFF); val st = Stroke(width = 2f)
                val cw = size.width; val ch = size.height
                drawRoundRect(line, Offset(5f, 5f), Size(cw - 10f, ch - 10f), androidx.compose.ui.geometry.CornerRadius(40f, 40f), style = st)
                drawLine(line, Offset(5f, ch * 0.5f), Offset(cw - 5f, ch * 0.5f), 2f)
                drawCircle(line, cw * 0.17f, Offset(cw / 2, ch * 0.5f), style = st)
                drawRect(line, Offset(cw * 0.27f, 5f), Size(cw * 0.46f, ch * 0.13f), style = st)
                drawRect(line, Offset(cw * 0.27f, ch - 5f - ch * 0.13f), Size(cw * 0.46f, ch * 0.13f), style = st)
                drawRect(line, Offset(cw * 0.38f, 5f), Size(cw * 0.24f, ch * 0.05f), style = st)
                drawRect(line, Offset(cw * 0.38f, ch - 5f - ch * 0.05f), Size(cw * 0.24f, ch * 0.05f), style = st)
            }
            for (i in xi.indices) {
                val p = xi[i]; val sp = spots.getOrNull(i) ?: continue
                val (fx, fy) = pos.getOrElse(i) { 0.5f to 0.5f }
                val fit = Spots.fit(p, sp)
                val col = if (i == selected) Color(0xFFFFC83D) else if (!p.available) Color(0xFFEF4444) else fitColor(fit)
                val fat = (p.fitness - tiredBy).coerceIn(0.0, 100.0)
                Column(
                    Modifier.offset(x = w * fx - 46.dp, y = h * fy - 50.dp).width(92.dp).clickable(enabled = enabled) { onPick(i) },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(Modifier.clip(RoundedCornerShape(8.dp)).background(Color(0xFF2B3A34)).padding(horizontal = 8.dp, vertical = 1.dp)) {
                        Text(sp.label, color = Color(0xFFCBD5D0), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(2.dp))
                    Box {
                        Box(Modifier.size(50.dp).clip(CircleShape).border(3.dp, col, CircleShape)) { FaceAvatar(p, kit, 50.dp) }
                        Box(
                            Modifier.align(Alignment.BottomEnd).offset(x = 6.dp, y = 2.dp).size(24.dp).clip(CircleShape).background(ratingColor(p.ovr)),
                            contentAlignment = Alignment.Center
                        ) { Text("${p.ovr}", color = Color.White, fontWeight = FontWeight.Black, fontSize = 11.sp) }
                    }
                    Spacer(Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        Text(flagOf(p.nat), fontSize = 11.sp)
                        Text(
                            (if (cap?.id == p.id) "© " else if (vice?.id == p.id) "V " else "") + p.name.substringAfterLast(' '), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false).padding(start = 2.dp)
                        )
                    }
                    Text(if (p.available) "${(fit * 100).toInt()}%" + (if (p.statusTag.isNotEmpty()) " " + p.statusTag.take(2) else "") else p.statusTag, color = col, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Box(Modifier.width(56.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFF2B3A34))) {
                        val f = (fat / 100.0).toFloat().coerceIn(0f, 1f)
                        Box(Modifier.fillMaxWidth(f).fillMaxHeight().background(if (fat >= 70) Color(0xFF3DDC97) else if (fat >= 40) Color(0xFFF2C230) else Color(0xFFEF4444)))
                    }
                }
            }
            Box(
                Modifier.align(Alignment.TopStart).padding(10.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xDD0B1410)).padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text("${xi.count { it.available }}/11 · Química ${g.chemistry()}", color = C.Accent, fontWeight = FontWeight.Black, fontSize = 13.sp)
            }
        }
    }
}
