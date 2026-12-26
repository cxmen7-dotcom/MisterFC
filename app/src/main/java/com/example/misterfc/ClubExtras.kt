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
