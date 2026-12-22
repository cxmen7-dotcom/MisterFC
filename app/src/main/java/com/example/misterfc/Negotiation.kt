package com.example.misterfc

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.misterfc.engine.Game
import com.example.misterfc.engine.NegResult

/** Negociación de renovación: eliges años y sueldo; el jugador acepta, contraoferta o rechaza. */
@Composable
fun NegotiationDialog(vm: GameViewModel, g: Game, id: Int, onClose: () -> Unit) {
    val p = g.userClub.players.firstOrNull { it.id == id }
    if (p == null) { onClose(); return }
    var years by rememberSaveable { mutableStateOf(3) }
    var wage by rememberSaveable { mutableStateOf(g.renewalWage(p)) }
    var reply by remember { mutableStateOf<NegResult?>(null) }
    val (lo, hi) = g.demandRange(p, years)
    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = {
            Button(onClick = {
                val r = vm.act { it.negotiate(id, years, wage) }
                reply = r
                if (r != null) { if (r.status == 1) wage = r.counterWage; if (r.status == 2) vm.toast = r.message }
                if (r?.status == 2) onClose()
            }) { Text("Ofrecer") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancelar") } },
        title = { Text("Renovar a ${p.name}", fontWeight = FontWeight.Black) },
        text = {
            Column {
                Text(g.contractMood(p), fontSize = 14.sp)
                Text("Sueldo actual: ${g.money(p.wage)}/sem · contrato: ${p.contract} año${if (p.contract == 1) "" else "s"}", color = C.Dim, fontSize = 12.sp)
                Spacer(Modifier.height(10.dp))
                Text("Años de contrato", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                ChipRow(listOf(1, 2, 3, 4), years, { "$it" }) { years = it }
                Spacer(Modifier.height(10.dp))
                Text("Tu oferta: ${g.money(wage)}/sem", fontWeight = FontWeight.Black, color = C.Gold, fontSize = 18.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { wage = (wage * 0.93).toInt().coerceAtLeast(1) }) { Text("−7%") }
                    OutlinedButton(onClick = { wage = (wage * 1.07).toInt() }) { Text("+7%") }
                }
                Spacer(Modifier.height(6.dp))
                Text("Por su perfil, esperaría entre ${g.money(lo)} y ${g.money(hi)}/sem. Cuantos más años, más seguridad para ti; los veteranos piden más por contratos largos y los jóvenes aceptan menos.", color = C.Dim, fontSize = 11.sp)
                reply?.let {
                    Spacer(Modifier.height(10.dp))
                    Text(it.message, color = when (it.status) { 2 -> C.Accent; 1 -> C.Gold; else -> C.Red }, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    )
}
