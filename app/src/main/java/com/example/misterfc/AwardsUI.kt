package com.example.misterfc

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.misterfc.engine.AwardEntry
import com.example.misterfc.engine.Countries
import com.example.misterfc.engine.Game

/** Una fila de premio: icono, título, ganador y dato. Los de tu club se resaltan en dorado. */
@Composable
fun AwardRow(e: AwardEntry, showScope: Boolean = false) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(shape)
            .background(if (e.mine) Color(0x22F5B83D) else C.Card)
            .border(1.dp, if (e.mine) C.Gold else C.Line, shape)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(e.icon, fontSize = 26.sp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(e.title + if (showScope) " · ${e.scope}" else "", color = C.Dim, fontSize = 11.sp)
            Text("${Countries.flag(e.nat)} ${e.winner}", fontWeight = FontWeight.Black, fontSize = 15.sp)
            Text("${e.club} · ${e.stat}", color = C.Dim, fontSize = 12.sp)
        }
        if (e.mine) Tag("⭐ TU JUGADOR", Color(0x33F5B83D), C.Gold)
    }
}

@Composable
fun AwardsPage(g: Game) {
    val hist = g.awardHistory().reversed()
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🏅", fontSize = 34.sp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Premios individuales", fontWeight = FontWeight.Black, fontSize = 17.sp)
                Text("Al terminar cada temporada se reparten el Balón de Oro, la Bota de Oro, el Guante de Oro y el equipo ideal del mundo; además, los premios de cada liga y de las copas de selecciones. Si gana un jugador tuyo, el club cobra un premio y el jugador mejora.", color = C.Dim, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text("Premios ganados por jugadores de tu club: ${g.awardCount}", color = C.Gold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
    if (hist.isEmpty()) { Text("Aún no se han entregado premios. Se reparten al terminar la temporada.", color = C.Dim, modifier = Modifier.padding(8.dp)); return }
    var sel by rememberSaveable { mutableStateOf(hist.first().season) }
    if (hist.none { it.season == sel }) sel = hist.first().season
    SectionTitle("Temporada")
    ChipRow(hist.map { it.season }, sel, { "T$it" }) { sel = it }
    val sa = hist.first { it.season == sel }
    val scopes = sa.entries.map { it.scope }.distinct()
    var scope by rememberSaveable(sel) { mutableStateOf("Mundo") }
    if (scopes.none { it == scope }) scope = scopes.firstOrNull() ?: ""
    Spacer(Modifier.height(8.dp))
    ChipRow(scopes, scope, { it }) { scope = it }
    val here = sa.entries.filter { it.scope == scope }
    val prizes = here.filter { it.kind == 0 }
    val xi = here.filter { it.kind == 1 }
    SectionTitle("Premios · $scope")
    for (e in prizes) AwardRow(e)
    if (xi.isNotEmpty()) {
        SectionTitle(xi.first().title)
        for (line in listOf("POR", "DEF", "MED", "DEL")) {
            val row = xi.filter { it.icon == line }
            if (row.isEmpty()) continue
            Text(when (line) { "POR" -> "Portero"; "DEF" -> "Defensas"; "MED" -> "Mediocampistas"; else -> "Delanteros" }, color = C.Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
            for (e in row) AwardRow(AwardEntry(e.kind, line, e.title, e.scope, e.winner, e.club, e.nat, e.stat, e.pid, e.mine))
        }
    }
    Spacer(Modifier.height(20.dp))
}
