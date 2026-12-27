package com.example.misterfc

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.misterfc.engine.Game

@Composable
private fun Col(text: String, w: Int, color: Color = C.Dim, bold: Boolean = false, size: Int = 12) {
    Text(text, color = color, fontSize = size.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        textAlign = TextAlign.Center, maxLines = 1, modifier = Modifier.width(w.dp))
}

/** Tabla de liga: franja de color por zona, escudo, columnas fijas y tu club resaltado. */
@Composable
fun LeagueTable(vm: GameViewModel, g: Game, tier: Int) {
    val tab = g.standings(tier)
    Panel {
        DataPack.compLogo(g.divLogo(tier))?.let { lg ->
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.foundation.Image(bitmap = lg, contentDescription = null, modifier = Modifier.size(34.dp))
                Spacer(Modifier.width(10.dp))
                Text(g.divName(tier), fontWeight = FontWeight.Black, fontSize = 15.sp)
            }
        }
        Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.width(36.dp))
            Text("Club", Modifier.weight(1f), color = C.Dim, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Col("PJ", 26); Col("G", 22); Col("E", 22); Col("P", 22); Col("DG", 32); Col("PTS", 36, C.Text, true)
        }
        tab.forEachIndexed { i, s ->
            val club = g.clubs[s.clubId]
            val zone = when {
                tier == 1 && i == 0 -> C.Gold
                tier > 1 && i < 2 -> C.Accent
                tier < 4 && i >= tab.size - 2 -> C.Red
                else -> Color.Transparent
            }
            val tc = if (club.isUser) C.Accent else C.Text
            Row(
                Modifier.fillMaxWidth().padding(vertical = 2.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                    .background(if (club.isUser) Color(0x1F2EE59D) else Color.Transparent).padding(vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.width(3.dp).height(24.dp).background(zone))
                Text("${i + 1}", Modifier.width(22.dp), textAlign = TextAlign.Center, color = if (club.isUser) C.Accent else C.Dim, fontWeight = FontWeight.Black, fontSize = 13.sp)
                ClubBadge(club.name, club.id, 22.dp, if (club.isUser) vm.crest else null, DataPack.of(club))
                Spacer(Modifier.width(7.dp))
                Text(club.name, Modifier.weight(1f), color = tc, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    fontWeight = if (club.isUser) FontWeight.Bold else FontWeight.Medium, fontSize = 13.sp)
                Col("${s.played}", 26, tc); Col("${s.won}", 22, tc); Col("${s.drawn}", 22, tc); Col("${s.lost}", 22, tc)
                Col("${if (s.gd > 0) "+" else ""}${s.gd}", 32, if (s.gd > 0) C.Accent else if (s.gd < 0) C.Red else C.Dim)
                Col("${s.points}", 36, tc, true, 14)
            }
        }
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (tier == 1) LegendDot(C.Gold, "Líder")
            if (tier > 1) LegendDot(C.Accent, "Ascenso")
            if (tier < 4) LegendDot(C.Red, "Descenso")
        }
    }
}

@Composable
private fun LegendDot(c: Color, t: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(androidx.compose.foundation.shape.CircleShape).background(c))
        Spacer(Modifier.width(5.dp)); Text(t, color = C.Dim, fontSize = 11.sp)
    }
}
