@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.misterfc

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import com.example.misterfc.engine.CatchUp
import com.example.misterfc.engine.EventType
import com.example.misterfc.engine.Game
import com.example.misterfc.engine.MatchReport
import com.example.misterfc.engine.Pos
import com.example.misterfc.engine.SeasonSummary

// ---------------------------------------------------------------- colores y tema (diseño propio, oscuro)

object C {
    val Bg = Color(0xFF0A0F1C)
    val Card = Color(0xFF121A2B)
    val CardHi = Color(0xFF1A2438)
    val Line = Color(0xFF25314A)
    val Accent = Color(0xFF2EE59D)
    val Gold = Color(0xFFF5B83D)
    val Dim = Color(0xFF93A1BC)
    val Red = Color(0xFFFF5D6C)
    val Text = Color(0xFFEAF0FA)
    val Blue = Color(0xFF5AA9FF)
    val Nav = Color(0xFF0D1424)
    val Glow = Color(0xFF12385A)
}

/** Tipografía deportiva condensada para títulos y cifras (viene con Android, no hace falta descargar nada). */
val Display = androidx.compose.ui.text.font.FontFamily(android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.BOLD))

fun ratingColor(o: Int): Color = when {
    o >= 70 -> Color(0xFF8A5A2B)
    o >= 58 -> Color(0xFF6A47C9)
    o >= 46 -> Color(0xFF2F6FDB)
    else -> Color(0xFF50566A)
}

fun posColor(p: Pos): Color = when (p) {
    Pos.GK -> Color(0xFFF59E0B)
    Pos.DEF -> Color(0xFF3B82F6)
    Pos.MID -> Color(0xFF22C55E)
    Pos.FWD -> Color(0xFFEF4444)
}

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = C.Accent,
            onPrimary = Color(0xFF05120C),
            secondary = C.Gold,
            background = C.Bg,
            onBackground = C.Text,
            surface = C.Card,
            onSurface = C.Text,
            surfaceVariant = C.CardHi,
            onSurfaceVariant = C.Dim,
            outline = C.Line,
            error = C.Red
        ),
        content = content
    )
}

// ---------------------------------------------------------------- componentes reutilizables

@Composable
fun Panel(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    color: Color = C.Card,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    val m = modifier.fillMaxWidth().padding(vertical = 5.dp)
    val edge = BorderStroke(1.dp, C.Line)
    if (onClick != null) {
        val src = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
        val pressed by src.collectIsPressedAsState()
        val sc by androidx.compose.animation.core.animateFloatAsState(if (pressed) 0.975f else 1f, androidx.compose.animation.core.tween(90), label = "press")
        Surface(onClick = onClick, modifier = m.graphicsLayer { scaleX = sc; scaleY = sc }, shape = shape, color = color, border = edge, interactionSource = src) {
            Column(Modifier.padding(14.dp), content = content)
        }
    } else {
        Surface(modifier = m, shape = shape, color = color, border = edge) {
            Column(Modifier.padding(14.dp), content = content)
        }
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(text, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = C.Text, fontFamily = Display,
        modifier = Modifier.padding(top = 14.dp, bottom = 4.dp))
}

@Composable
fun ScreenTitle(text: String) {
    Text(text, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold, color = C.Text, fontFamily = Display,
        modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
}

@Composable
fun KeyValue(k: String, v: String, bold: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(k, color = C.Dim)
        Text(v, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
    }
}

@Composable
fun <T> ChipRow(items: List<T>, selected: T?, label: (T) -> String, onPick: (T) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (it in items) FilterChip(
            selected = it == selected, onClick = { onPick(it) }, label = { Text(label(it)) },
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = C.Accent, selectedLabelColor = Color(0xFF04130C)
            )
        )
    }
}

@Composable
fun SegTabs(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val scroll = labels.size > 5   // con muchas pestañas se desliza en horizontal para que quepan en el celular
    Surface(shape = RoundedCornerShape(18.dp), color = C.Card, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(Modifier.then(if (scroll) Modifier.horizontalScroll(rememberScrollState()) else Modifier).padding(5.dp)) {
            labels.forEachIndexed { i, l ->
                Surface(
                    onClick = { onSelect(i) }, shape = RoundedCornerShape(14.dp),
                    color = if (i == selected) C.CardHi else Color.Transparent,
                    modifier = if (scroll) Modifier else Modifier.weight(1f)
                ) {
                    Text(
                        l, textAlign = TextAlign.Center, fontSize = 14.sp, maxLines = 1,
                        fontWeight = if (i == selected) FontWeight.Bold else FontWeight.Normal,
                        color = if (i == selected) C.Text else C.Dim,
                        modifier = (if (scroll) Modifier.padding(vertical = 11.dp, horizontal = 14.dp) else Modifier.padding(vertical = 11.dp).fillMaxWidth())
                    )
                }
            }
        }
    }
}

@Composable
fun Pill(text: String, color: Color = C.Text) {
    Surface(shape = RoundedCornerShape(50), color = Color(0x33000000)) {
        Text(text, color = color, fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
    }
}

@Composable
fun Tag(text: String, bg: Color, fg: Color) {
    Surface(shape = RoundedCornerShape(8.dp), color = bg) {
        Text(text, color = fg, fontSize = 11.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp))
    }
}

@Composable
fun PosChip(p: Pos) {
    Surface(shape = RoundedCornerShape(10.dp), color = posColor(p).copy(alpha = 0.22f)) {
        Text(p.label, color = posColor(p), fontWeight = FontWeight.Bold, fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
    }
}

/** Posición principal del jugador (LTI, DFC, MCO…) y, en pequeño, sus posiciones secundarias. */
@Composable
fun SpotChip(p: com.example.misterfc.engine.Player, showAlts: Boolean = true) {
    val prim = com.example.misterfc.engine.Spots.primary(p)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(shape = RoundedCornerShape(10.dp), color = posColor(p.pos).copy(alpha = 0.22f)) {
            Text(prim.label, color = posColor(p.pos), fontWeight = FontWeight.Bold, fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
        }
        val alts = com.example.misterfc.engine.Spots.alts(p)
        if (showAlts && alts.isNotEmpty()) Text("  " + alts.joinToString(" ") { it.label }, color = C.Dim, fontSize = 11.sp, maxLines = 1)
    }
}

fun com.example.misterfc.engine.Spot?.okFor(p: com.example.misterfc.engine.Player) = this == null || com.example.misterfc.engine.Spots.canPlay(p, this)

@Composable
fun RatingBadge(ovr: Int, size: Dp = 46.dp) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(14.dp)).background(ratingColor(ovr)),
        contentAlignment = Alignment.Center
    ) { Text("$ovr", color = Color.White, fontWeight = FontWeight.Black, fontSize = (size.value * 0.42f).sp) }
}

@Composable
fun FitnessBar(fitness: Int, modifier: Modifier = Modifier) {
    val f = fitness.coerceIn(0, 100) / 100f
    val col = when { fitness >= 70 -> C.Accent; fitness >= 40 -> C.Gold; else -> C.Red }
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("⚡", fontSize = 12.sp, color = col)
        Spacer(Modifier.width(6.dp))
        Box(Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(C.Line)) {
            Box(Modifier.fillMaxWidth(f).fillMaxHeight().background(col))
        }
        Spacer(Modifier.width(8.dp))
        Text("$fitness%", fontSize = 12.sp, color = col)
    }
}

/** Escudo simple generado: círculo de color según el club con sus iniciales. */
@Composable
fun ClubBadge(name: String, id: Int, size: Dp = 56.dp, crest: ImageBitmap? = null) {
    if (crest != null) {
        Image(bitmap = crest, contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier.size(size).clip(CircleShape))
        return
    }
    val col = Color.hsv(((id * 47) % 360).toFloat(), 0.55f, 0.72f)
    val ini = name.split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.take(1).uppercase() }
    Box(Modifier.size(size).clip(CircleShape).background(col), contentAlignment = Alignment.Center) {
        Text(ini, fontWeight = FontWeight.Black, fontSize = (size.value * 0.36f).sp, color = Color.White)
    }
}

@Composable
fun HSpace(w: Int = 8) = Spacer(Modifier.width(w.dp))

// ---------------------------------------------------------------- raíz

private enum class MainTab(val label: String, val icon: String) {
    HOME("Inicio", "🏠"), SQUAD("Equipo", "👕"), MARKET("Mercado", "🔁"), WORLD("Mundo", "🌍"), MORE("Más", "⚙️")
}

@Composable
fun AppRoot(vm: GameViewModel, onContinueAfterMatch: () -> Unit) {
    val g = vm.game
    @Suppress("UNUSED_VARIABLE") val t = vm.tick // fuerza redibujar cuando cambia el juego
    val snack = remember { SnackbarHostState() }
    var tab by rememberSaveable { mutableStateOf(0) }
    val squadSub = rememberSaveable { mutableStateOf(0) }

    // Calendario automático: revisa cada pocos segundos si ya toca jugar algún partido.
    LaunchedEffect(Unit) {
        while (true) {
            vm.checkSchedule()
            delay(5000)
        }
    }

    LaunchedEffect(vm.toast) {
        vm.toast?.let { snack.showSnackbar(it); vm.toast = null }
    }

    Surface(Modifier.fillMaxSize(), color = C.Bg) {
        if (g == null) return@Surface
        when {
            !g.careerStarted -> StartScreen(vm, g)
            g.fired -> FiredScreen(vm, g)
            else -> Scaffold(
                containerColor = C.Bg,
                snackbarHost = { SnackbarHost(snack) },
                bottomBar = {
                    Column {
                    HorizontalDivider(color = C.Line)
                    NavigationBar(containerColor = C.Nav) {
                        MainTab.values().forEachIndexed { i, tb ->
                            NavigationBarItem(
                                selected = tab == i, onClick = { if (i == 1 && tab != 1) squadSub.value = 0; tab = i },
                                colors = NavigationBarItemDefaults.colors(
                                    indicatorColor = C.Accent.copy(alpha = 0.14f), selectedIconColor = C.Accent, selectedTextColor = C.Accent,
                                    unselectedIconColor = C.Dim, unselectedTextColor = C.Dim
                                ),
                                icon = {
                                    val n = when (i) {
                                        0 -> g.missions().count { it.done && !it.claimed } + (if (g.dailyClaimable(vm.today())) 1 else 0)
                                        1 -> if (g.trainedToday(vm.today())) 0 else 1
                                        2 -> g.offers.size + g.myAuctions().count { it.outbid }
                                        4 -> g.achClaimableCount()
                                        else -> 0
                                    }
                                    if (n > 0) {
                                        BadgedBox(badge = { Badge { Text(if (i == 1) "!" else "$n") } }) {
                                            Icon(navIcon(i), null, Modifier.size(24.dp))
                                        }
                                    } else Icon(navIcon(i), null, Modifier.size(24.dp))
                                },
                                label = { Text(tb.label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                            )
                        }
                    }
                    }
                }
            ) { pad ->
                Column(Modifier.padding(pad).fillMaxSize().padding(horizontal = 14.dp)) {
                    androidx.compose.animation.Crossfade(targetState = tab, animationSpec = androidx.compose.animation.core.tween(180), label = "tabs") { tt ->
                        when (MainTab.values()[tt]) {
                            MainTab.HOME -> HomeScreen(vm, g) { tab = it }
                            MainTab.SQUAD -> SquadScreen(vm, g, squadSub)
                            MainTab.MARKET -> MarketScreen(vm, g)
                            MainTab.WORLD -> WorldScreen(vm, g)
                            MainTab.MORE -> MoreScreen(vm, g) { t, sb -> if (sb >= 0) squadSub.value = sb; tab = t }
                        }
                    }
                }
            }
        }

        vm.report?.let { MatchDialog(it, g, vm.reportStart, onContinueAfterMatch) }
        if (vm.report == null && g.liveActive()) HalftimeDialog(vm, g)
        if (vm.report == null) vm.catchUp?.let { CatchUpDialog(it, onContinueAfterMatch) }
        val trophy = if (vm.report == null && vm.catchUp == null) g.pendingTrophy() else null
        if (trophy != null) key(System.identityHashCode(trophy)) { TrophyDialog(trophy, g) { vm.closeTrophy() } }
        if (vm.report == null && vm.catchUp == null && trophy == null) vm.summary?.let { SeasonDialog(it, g) { vm.closeSummary() } }
    }
}

// ---------------------------------------------------------------- inicio de carrera / despido

@Composable
fun StartScreen(vm: GameViewModel, g: Game) {
    var name by rememberSaveable { mutableStateOf("") }
    var country by rememberSaveable { mutableStateOf(0) }
    var club by rememberSaveable { mutableStateOf("") }
    val sel = com.example.misterfc.engine.Countries.get(country)
    Column(Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Image(
            painter = androidx.compose.ui.res.painterResource(R.drawable.logo), contentDescription = null,
            modifier = Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(24.dp)),
            contentScale = ContentScale.Crop
        )
        Spacer(Modifier.height(12.dp))
        Text("Crea tu club", fontSize = 32.sp, fontWeight = FontWeight.Black, color = C.Accent)
        Text("Empiezas en la última división de la liga que elijas, con una plantilla aleatoria de jugadores de ese país. Sin internet.", color = C.Dim)
        Spacer(Modifier.height(12.dp))
        RestoreBackupButton(vm)
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(name, { name = it.take(24) }, label = { Text("Tu nombre de entrenador") }, singleLine = true,
            modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp))
        SectionTitle("1. Elige el país de tu liga")
        for (c in com.example.misterfc.engine.Countries.all) {
            val on = country == c.id
            Panel(onClick = { country = c.id }, color = if (on) Color(0xFF173B2D) else C.Card) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(c.flag, fontSize = 34.sp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(c.name + " · " + c.league, fontWeight = FontWeight.Bold)
                        Text(c.tagline + " · " + c.divisions.joinToString(" › "), color = C.Dim, fontSize = 12.sp)
                    }
                    if (on) Text("✓", color = C.Accent, fontWeight = FontWeight.Black, fontSize = 20.sp)
                }
            }
        }
        SectionTitle("2. Nombre de tu club")
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(club, { club = it.take(26) }, label = { Text("Nombre del club") }, singleLine = true,
                modifier = Modifier.weight(1f), shape = RoundedCornerShape(16.dp))
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = { club = g.suggestClubName(if (country == 0) 1 else country) }) { Text("🎲") }
        }
        Text("Usa un nombre inventado. Tu escudo propio lo eliges después en Más → Escudo del club.", color = C.Dim, fontSize = 12.sp,
            modifier = Modifier.padding(top = 4.dp))
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = { vm.startOwnClub(name, country, club) },
            enabled = country != 0 && club.isNotBlank(),
            modifier = Modifier.fillMaxWidth().height(54.dp)
        ) { Text(if (sel == null) "Elige un país" else "Crear mi club en ${sel.name}", fontWeight = FontWeight.Bold) }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun FiredScreen(vm: GameViewModel, g: Game) {
    Column(Modifier.fillMaxSize().systemBarsPadding().padding(24.dp), verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Has sido despedido", fontSize = 28.sp, fontWeight = FontWeight.Black)
        Spacer(Modifier.height(8.dp))
        Text("La directiva perdió la confianza en ti tras ${g.history.size} temporada(s).", color = C.Dim)
        Spacer(Modifier.height(20.dp))
        Button(onClick = { vm.newCareer() }) { Text("Empezar una nueva carrera") }
        Spacer(Modifier.height(10.dp))
        RestoreBackupButton(vm)
    }
}

/** Botón para restaurar una copia de seguridad (.zip) desde la pantalla de inicio. */
@Composable
fun RestoreBackupButton(vm: GameViewModel) {
    var error by remember { mutableStateOf<String?>(null) }
    val importL = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) { val err = vm.importBackup(uri); if (err == null) vm.toast = "✅ Partida restaurada" else error = err }
    }
    OutlinedButton(onClick = { importL.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp)) {
        Text("📂 Restaurar copia de seguridad", fontWeight = FontWeight.Bold)
    }
    error?.let { msg ->
        AlertDialog(
            onDismissRequest = { error = null },
            confirmButton = { TextButton(onClick = { error = null }) { Text("Entendido") } },
            title = { Text("No se pudo restaurar") },
            text = { Text(msg) }
        )
    }
}

// ---------------------------------------------------------------- diálogos

@Composable
fun MatchDialog(r: MatchReport, g: Game?, startMinute: Int = 0, onContinue: () -> Unit) = MatchCenter(r, g, startMinute, onContinue)

@Composable
fun CatchUpDialog(c: CatchUp, onContinue: () -> Unit) {
    AlertDialog(
        onDismissRequest = {},
        confirmButton = { Button(onClick = onContinue) { Text("Continuar") } },
        title = { Text("Mientras no estabas") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Se jugaron ${c.slotsPlayed} jornada(s) automáticamente.")
                if (c.skipped) Text("Estuviste fuera mucho tiempo: solo se simuló hasta una temporada.", color = C.Gold,
                    fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                for (r in c.reports) {
                    val tag = when { r.userWon -> "✅"; r.userLost -> "❌"; else -> "➖" }
                    Text("$tag ${r.round}: ${r.homeName} ${r.result.homeGoals}-${r.result.awayGoals} ${r.awayName}",
                        fontSize = 13.sp, modifier = Modifier.padding(vertical = 3.dp))
                }
                if (c.reports.isEmpty()) Text("Tu equipo no jugó en estas rondas.", color = C.Dim)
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
                KeyValue("Posición", "${s.rank}º en ${g.divName(s.tier)} (${s.points} pts)", true)
                KeyValue("Campeón", s.champion)
                KeyValue("Copa", s.cupResult)
                KeyValue("Objetivo", if (s.objectiveMet) "Cumplido ✔" else "No cumplido ✘")
                KeyValue("Confianza directiva", (if (s.confidenceDelta >= 0) "+" else "") + s.confidenceDelta)
                KeyValue("Premio de liga", g.money(s.prize))
                if (s.promoted) Text("🎉 ¡Ascenso a la ${g.divName(s.newTier)}!", fontWeight = FontWeight.Bold, color = C.Accent)
                if (s.relegated) Text("Descenso a la ${g.divName(s.newTier)}", fontWeight = FontWeight.Bold, color = C.Red)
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
