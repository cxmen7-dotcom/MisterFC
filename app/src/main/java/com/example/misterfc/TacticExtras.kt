package com.example.misterfc

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.misterfc.engine.Game
import com.example.misterfc.engine.Player
import com.example.misterfc.engine.Pos
import com.example.misterfc.engine.SetPieces

/** Tiradores de penal, tiro libre y córner. */
@Composable
fun SetPiecesPanel(vm: GameViewModel, g: Game, locked: Boolean) {
    var pick by remember { mutableIntStateOf(-1) }
    val c = g.userClub
    Panel {
        Text("Balón parado", fontWeight = FontWeight.Bold)
        Text("Elige quién lanza. Un buen tirador da goles de falta y de córner y una pequeña mejora al equipo.", color = C.Dim, fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        for (k in 0..2) {
            val t = g.setPieceTaker(k)
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp).clickable(enabled = !locked) { pick = k }, verticalAlignment = Alignment.CenterVertically) {
                Text(SetPieces.kindIcons[k], fontSize = 20.sp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(SetPieces.kindNames[k], fontWeight = FontWeight.SemiBold)
                    Text(
                        if (t == null) "—" else "${t.name}${if (g.isSetPieceChosen(k)) "" else " (automático)"}",
                        color = C.Dim, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                if (t != null) Text("${SetPieces.skill(t, k)}", fontWeight = FontWeight.Black, color = C.Gold, fontSize = 18.sp)
                Text("  ›", color = C.Dim)
            }
        }
    }
    if (pick >= 0) {
        val k = pick
        val cands = c.players.filter { it.pos != Pos.GK }.sortedByDescending { SetPieces.skill(it, k) }.take(25)
        AlertDialog(
            onDismissRequest = { pick = -1 },
            confirmButton = { TextButton(onClick = { pick = -1 }) { Text("Cerrar") } },
            title = { Text("${SetPieces.kindIcons[k]} ${SetPieces.kindNames[k]}") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Row(Modifier.fillMaxWidth().clickable { vm.act { it.setSetPiece(k, -1) }; pick = -1 }.padding(vertical = 8.dp)) {
                        Text("🔄 Automático (el mejor del once)", fontWeight = FontWeight.SemiBold)
                    }
                    for (p in cands) {
                        Row(Modifier.fillMaxWidth().clickable { val id = p.id; vm.act { it.setSetPiece(k, id) }; pick = -1 }.padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                            SpotChip(p)
                            Spacer(Modifier.width(10.dp))
                            Text(p.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (p.statusTag.isNotEmpty()) Text(p.statusTag + " ", fontSize = 11.sp, color = C.Red)
                            Text("${SetPieces.skill(p, k)}", fontWeight = FontWeight.Black, color = C.Gold)
                        }
                    }
                }
            }
        )
    }
}

/** Instrucción individual de cada titular. */
@Composable
fun InstructionsPanel(vm: GameViewModel, g: Game, xi: List<Player>, locked: Boolean) {
    Panel {
        Text("Instrucciones individuales", fontWeight = FontWeight.Bold)
        Text("Ofensivo: ataca más y marca más, pero deja huecos. Defensivo: protege, pero aporta menos arriba. Equilibrado no cambia nada.", color = C.Dim, fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        for (p in xi) {
            if (p.pos == Pos.GK) continue
            val cur = g.instruction(p.id)
            Column(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SpotChip(p)
                    Spacer(Modifier.width(8.dp))
                    Text(p.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Text(SetPieces.label(p.pos, cur), color = if (cur == 1) C.Accent else if (cur == 2) C.Gold else C.Dim, fontSize = 12.sp)
                }
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (v in listOf(2, 0, 1)) {
                        FilterChip(
                            selected = cur == v, enabled = !locked,
                            onClick = { vm.act { it.setInstruction(p.id, v) } },
                            label = { Text(when (v) { 1 -> "⬆ Ofensivo"; 2 -> "⬇ Defensivo"; else -> "Equilibrado" }, fontSize = 12.sp) }
                        )
                    }
                }
            }
        }
    }
}
