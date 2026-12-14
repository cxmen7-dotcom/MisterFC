@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.misterfc

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.misterfc.engine.Club

/** Tarjeta para elegir el escudo propio, con revisión automática de marcas/clubes conocidos. */
@Composable
fun CrestPanel(vm: GameViewModel, club: Club) {
    val ctx = LocalContext.current
    var pending by remember { mutableStateOf<Bitmap?>(null) }
    var status by remember { mutableStateOf("") }
    var checking by remember { mutableStateOf(false) }
    var passed by remember { mutableStateOf(false) }
    var declared by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            val bmp = CrestManager.decode(ctx, uri)
            if (bmp == null) {
                pending = null; passed = false; status = "No pude abrir esa imagen."
            } else {
                pending = bmp; passed = false; declared = false; checking = true
                status = "Revisando el escudo en tu teléfono…"
                CrestManager.check(bmp) { r ->
                    checking = false
                    passed = r.ok
                    status = r.message
                    if (!r.ok) pending = null
                }
            }
        }
    }

    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ClubBadge(club.name, club.id, 76.dp, pending?.asImageBitmap() ?: vm.crest)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(if (vm.crest != null) "Escudo personalizado" else "Escudo automático", fontWeight = FontWeight.Bold)
                Text("Elige una imagen de tu galería. Se recorta en círculo.", color = C.Dim, fontSize = 13.sp)
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                enabled = !checking
            ) { Text("Elegir imagen") }
            if (vm.crest != null) OutlinedButton(onClick = { vm.clearCrest(); pending = null; status = ""; passed = false }) {
                Text("Quitar")
            }
        }
        if (status.isNotEmpty()) Text(
            status, fontSize = 13.sp, color = if (checking) C.Dim else if (passed) C.Accent else C.Red,
            modifier = Modifier.padding(top = 8.dp)
        )
        val p = pending
        if (p != null && passed) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                Checkbox(checked = declared, onCheckedChange = { declared = it })
                Text("Declaro que este escudo es de mi autoría o tengo derecho a usarlo.", fontSize = 13.sp)
            }
            Button(
                onClick = { vm.setCrest(p); pending = null; passed = false; declared = false; status = "Escudo guardado." },
                enabled = declared
            ) { Text("Guardar escudo") }
        }
        Text(
            "La revisión automática (IA en tu teléfono, sin internet) lee el texto del escudo y rechaza nombres de " +
                "clubes, ligas y marcas conocidas. No detecta logos sin texto ni es garantía legal: usa solo imágenes " +
                "tuyas o con licencia.",
            fontSize = 11.sp, color = C.Dim, modifier = Modifier.padding(top = 8.dp)
        )
    }
}
