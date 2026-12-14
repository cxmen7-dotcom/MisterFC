@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.misterfc

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.misterfc.engine.EventType
import com.example.misterfc.engine.Game
import com.example.misterfc.engine.MatchReport
import com.example.misterfc.engine.SeasonSummary

private val Green = Color(0xFF1B7F4B)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Green,
            secondary = Color(0xFF8A6D00),
            background = Color(0xFFF6F8F5),
            surface = Color(0xFFFFFFFF)
        ),
        content = content
    )
}

// ---------------------------------------------------------------- piezas reutilizables

@Composable
fun SectionTitle(text: String) {
    Text(text, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
}

@Composable
fun InfoCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Card(
        modifier = modifier.fillMaxWidth().padding(vertical = 4.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) { Column(Modifier.padding(12.dp)) { content() } }
}

@Composable
fun <T> ChipRow(items: List<T>, selected: T?, label: (T) -> String, onPick: (T) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (it in items) FilterChip(selected = it == selected, onClick = { onPick(it) }, label = { Text(label(it)) })
    }
}

@Composable
fun KeyValue(k: String, v: String, bold: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(k, color = Color.Gray)
        Text(v, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
    }
}

// ---------------------------------------------------------------- raíz

private enum class Tab(val label: String, val icon: String) {
    HOME("Inicio", "🏠"), SQUAD("Plantilla", "👕"), MARKET("Mercado", "🔁"), CLUB("Club", "🏟"), LEAGUE("Liga", "🏆")
}

@Composable
fun AppRoot(vm: GameViewModel, onContinueAfterMatch: () -> Unit) {
    val g = vm.game
    @Suppress("UNUSED_VARIABLE") val t = vm.tick // fuerza redibujar cuando cambia el juego
    val snack = remember { SnackbarHostState() }
    var tab by rememberSaveable { mutableStateOf(0) }

    LaunchedEffect(vm.toast) {
        vm.toast?.let { snack.showSnackbar(it); vm.toast = null }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        if (g == null) return@Surface
        when {
            !g.careerStarted -> StartScreen(vm, g)
            g.fired -> FiredScreen(vm, g)
            else -> Scaffold(
                snackbarHost = { SnackbarHost(snack) },
                bottomBar = {
                    NavigationBar {
                        Tab.values().forEachIndexed { i, tb ->
                            NavigationBarItem(
                                selected = tab == i, onClick = { tab = i },
                                icon = { Text(tb.icon, fontSize = 20.sp) }, label = { Text(tb.label, fontSize = 11.sp) }
                            )
                        }
                    }
                }
            ) { pad ->
                Column(Modifier.padding(pad).fillMaxSize().padding(horizontal = 12.dp)) {
                    when (Tab.values()[tab]) {
                        Tab.HOME -> HomeScreen(vm, g)
                        Tab.SQUAD -> SquadScreen(vm, g)
                        Tab.MARKET -> MarketScreen(vm, g)
                        Tab.CLUB -> ClubScreen(vm, g)
                        Tab.LEAGUE -> LeagueScreen(vm, g)
                    }
                }
            }
        }

        vm.report?.let { MatchDialog(it, onContinueAfterMatch) }
        if (vm.report == null) vm.summary?.let { SeasonDialog(it, g) { vm.closeSummary() } }
    }
}

// ---------------------------------------------------------------- inicio de carrera / despido

@Composable
fun StartScreen(vm: GameViewModel, g: Game) {
    var name by rememberSaveable { mutableStateOf("") }
    var club by rememberSaveable { mutableStateOf(-1) }
    val options = g.clubsInTier(4)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("Mister FC", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Text("Gestiona un club desde la última división hasta la gloria. Sin internet.", color = Color.Gray)
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(name, { name = it }, label = { Text("Tu nombre de entrenador") }, singleLine = true,
            modifier = Modifier.fillMaxWidth())
        SectionTitle("Elige tu club (División 4)")
        for (c in options) {
            val sel = club == c.id
            Card(
                onClick = { club = c.id },
                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (sel) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surface
                )
            ) {
                Row(Modifier.padding(12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text(c.name, fontWeight = FontWeight.Bold)
                        Text("Nivel ${"%.1f".format(g.teamStrength(c))} · Estadio ${c.capacity}", color = Color.Gray, fontSize = 13.sp)
                    }
                    Text(g.money(c.money), fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Button(onClick = { vm.startCareer(name, club) }, enabled = club >= 0, modifier = Modifier.fillMaxWidth()) {
            Text("Empezar carrera")
        }
    }
}

@Composable
fun FiredScreen(vm: GameViewModel, g: Game) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Has sido despedido", fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text("La directiva perdió la confianza en ti tras ${g.history.size} temporada(s).")
        Spacer(Modifier.height(20.dp))
        Button(onClick = { vm.newCareer() }) { Text("Empezar una nueva carrera") }
    }
}

// ---------------------------------------------------------------- diálogos

@Composable
fun MatchDialog(r: MatchReport, onContinue: () -> Unit) {
    val res = r.result
    AlertDialog(
        onDismissRequest = {},
        confirmButton = { Button(onClick = onContinue) { Text("Continuar") } },
        title = {
            Column {
                Text(r.round, fontSize = 13.sp, color = Color.Gray)
                Text("${r.homeName} ${res.homeGoals} - ${res.awayGoals} ${r.awayName}", fontWeight = FontWeight.Bold)
                if (res.penHome >= 0) Text("Penales: ${res.penHome}-${res.penAway}", fontSize = 14.sp)
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                val headline = when {
                    r.userWon -> "¡Victoria!"
                    r.userLost -> "Derrota"
                    else -> "Empate"
                }
                Text(headline, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(6.dp))
                KeyValue("Tiros", "${res.homeShots} - ${res.awayShots}")
                KeyValue("Posesión", "${res.homePossession}% - ${100 - res.homePossession}%")
                KeyValue("Asistencia", "${r.attendance} (taquilla €${r.gate})")
                if (res.extraTime) Text("Hubo prórroga", color = Color.Gray, fontSize = 13.sp)
                HorizontalDivider(Modifier.padding(vertical = 6.dp))
                for (e in res.events) {
                    val icon = when (e.type) {
                        EventType.GOAL -> "⚽"; EventType.YELLOW -> "🟨"; EventType.RED -> "🟥"
                        EventType.INJURY -> "🩹"; EventType.SUB -> "🔁"; EventType.SHOOTOUT -> "🥅"
                    }
                    Text("${e.minute}' $icon ${e.text}", fontSize = 13.sp, modifier = Modifier.padding(vertical = 2.dp))
                }
                if (res.events.isEmpty()) Text("Partido sin incidencias.", color = Color.Gray)
            }
        }
    )
}

@Composable
fun SeasonDialog(s: SeasonSummary, g: Game, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = { Button(onClick = onClose) { Text("Siguiente temporada") } },
        title = { Text("Fin de la temporada ${s.season}") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                KeyValue("Posición", "${s.rank}º en División ${s.tier} (${s.points} pts)", true)
                KeyValue("Campeón", s.champion)
                KeyValue("Copa", s.cupResult)
                KeyValue("Objetivo", if (s.objectiveMet) "Cumplido ✔" else "No cumplido ✘")
                KeyValue("Confianza directiva", (if (s.confidenceDelta >= 0) "+" else "") + s.confidenceDelta)
                KeyValue("Premio de liga", g.money(s.prize))
                if (s.promoted) Text("🎉 ¡Ascenso a la División ${s.newTier}!", fontWeight = FontWeight.Bold)
                if (s.relegated) Text("Descenso a la División ${s.newTier}", fontWeight = FontWeight.Bold, color = Color.Red)
                HorizontalDivider(Modifier.padding(vertical = 6.dp))
                for (n in s.notes) Text("• $n", fontSize = 13.sp, modifier = Modifier.padding(vertical = 2.dp))
            }
        }
    )
}

@Composable
fun ConfirmDialog(title: String, text: String, ok: String, onOk: () -> Unit, onCancel: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        confirmButton = { Button(onClick = { onOk(); onCancel() }) { Text(ok) } },
        dismissButton = { TextButton(onClick = onCancel) { Text("Cancelar") } },
        title = { Text(title) }, text = { Text(text) }
    )
}

@Composable
fun HSpace(w: Int = 8) = Spacer(Modifier.width(w.dp))
