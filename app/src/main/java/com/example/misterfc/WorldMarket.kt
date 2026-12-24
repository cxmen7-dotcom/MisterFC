package com.example.misterfc

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.misterfc.engine.Game
import com.example.misterfc.engine.WorldMove

@Composable
private fun MoveRow(g: Game, m: WorldMove) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        RatingBadge(m.ovr, 38.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(m.playerName, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${m.fromName} → ${m.toName}", color = C.Dim, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${m.pos.label} · ${m.age} años · pot ${m.pot} · T${m.season}", color = C.Dim, fontSize = 11.sp)
        }
        Text(g.money(m.fee), fontWeight = FontWeight.Black, color = if (m.big) C.Gold else C.Text, fontSize = 14.sp)
    }
}

/** Mundo vivo: fichajes entre clubes de la IA y estrellas con contrato por vencer. */
@Composable
fun WorldMarketPanel(g: Game) {
    val moves = g.worldMoves()
    val big = moves.filter { it.big }.take(6)
    Column {
        SectionTitle("💥 Grandes fichajes")
        Panel {
            if (big.isEmpty()) Text("Aún no hay grandes operaciones. El mercado se mueve cada semana.", color = C.Dim, fontSize = 13.sp)
            for (m in big) MoveRow(g, m)
        }
        SectionTitle("⏳ Contratos por vencer")
        Panel {
            Text("Estrellas de otros clubes a las que les queda 1 año: pueden salir libres.", color = C.Dim, fontSize = 12.sp)
            for (p in g.expiringStars(8)) Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                RatingBadge(p.ovr, 34.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(p.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${g.clubs.getOrNull(p.clubId)?.name ?: "—"} · ${p.pos.label} · ${p.age} años", color = C.Dim, fontSize = 12.sp)
                }
                Text(g.money(g.askingPrice(p)), color = C.Gold, fontSize = 13.sp)
            }
        }
        SectionTitle("🔁 Últimos fichajes")
        Panel {
            if (moves.isEmpty()) Text("Todavía no hay movimientos.", color = C.Dim, fontSize = 13.sp)
            for (m in moves.take(25)) MoveRow(g, m)
        }
    }
}
