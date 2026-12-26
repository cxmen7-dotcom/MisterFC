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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.clipPath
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
    o >= 80 -> Color(0xFFC98A10)
    o >= 70 -> Color(0xFF18A06A)
    o >= 58 -> Color(0xFF2F6FDB)
    o >= 46 -> Color(0xFF6A47C9)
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
    Row(Modifier.padding(top = 16.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(4.dp).height(20.dp).clip(RoundedCornerShape(2.dp)).background(C.Accent))
        Spacer(Modifier.width(8.dp))
        Text(text, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = C.Text, fontFamily = Display)
    }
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
    val scroll = labels.size > 4   // con muchas pestañas se desliza en horizontal para que quepan en el celular
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(Modifier.then(if (scroll) Modifier.horizontalScroll(rememberScrollState()) else Modifier)) {
            labels.forEachIndexed { i, l ->
                val on = i == selected
                Column(
                    Modifier.then(if (scroll) Modifier else Modifier.weight(1f)).clickable { onSelect(i) }.padding(horizontal = if (scroll) 14.dp else 0.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(l, textAlign = TextAlign.Center, fontSize = 14.sp, maxLines = 1,
                        fontWeight = if (on) FontWeight.ExtraBold else FontWeight.Medium,
                        color = if (on) C.Accent else C.Dim, modifier = Modifier.padding(vertical = 10.dp))
                    Box(Modifier.height(3.dp).fillMaxWidth().clip(RoundedCornerShape(2.dp)).background(if (on) C.Accent else Color.Transparent))
                }
            }
        }
        HorizontalDivider(color = C.Line)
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

/** Escudo de cada club, dibujado por código: forma, colores, diseño y símbolo distintos según el club. */
@Composable
fun ClubBadge(name: String, id: Int, size: Dp = 56.dp, crest: ImageBitmap? = null, logo: ImageBitmap? = null) {
    if (crest == null && logo != null) {
        Image(bitmap = logo, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.size(size))
        return
    }
    if (crest != null) {
        Image(bitmap = crest, contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier.size(size).clip(CircleShape))
        return
    }
    androidx.compose.foundation.Canvas(Modifier.size(size)) { drawClubCrest(id, name) }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawClubCrest(id: Int, name: String) {
    val r = kotlin.random.Random(id * 7919L + name.hashCode())
    val hue = r.nextInt(360).toFloat()
    val c1 = Color.hsv(hue, 0.70f, 0.55f)
    val c2 = if (r.nextBoolean()) Color.hsv((hue + 180f + r.nextInt(40)) % 360f, 0.22f, 0.97f)
             else Color.hsv((hue + 30f + r.nextInt(40)) % 360f, 0.80f, 0.95f)
    val shape = r.nextInt(4); val pat = r.nextInt(6); val sym = r.nextInt(5)
    val w = size.width; val h = size.height
    val sp = androidx.compose.ui.graphics.Path().apply {
        when (shape) {
            0 -> { moveTo(.08f * w, .06f * h); lineTo(.92f * w, .06f * h); lineTo(.92f * w, .52f * h)
                cubicTo(.92f * w, .78f * h, .62f * w, .92f * h, .5f * w, .98f * h)
                cubicTo(.38f * w, .92f * h, .08f * w, .78f * h, .08f * w, .52f * h); close() }
            1 -> addOval(androidx.compose.ui.geometry.Rect(.04f * w, .04f * h, .96f * w, .96f * h))
            2 -> { moveTo(.1f * w, .05f * h); lineTo(.9f * w, .05f * h); lineTo(.9f * w, .6f * h); lineTo(.5f * w, .98f * h); lineTo(.1f * w, .6f * h); close() }
            else -> addRoundRect(androidx.compose.ui.geometry.RoundRect(.06f * w, .06f * h, .94f * w, .94f * h, .22f * w, .22f * w))
        }
    }
    drawPath(sp, c1)
    clipPath(sp) {
        when (pat) {
            1 -> drawRect(c2, Offset(w * .5f, 0f), androidx.compose.ui.geometry.Size(w * .5f, h))
            2 -> for (i in 0..2) drawRect(c2, Offset(w * (i * .4f), 0f), androidx.compose.ui.geometry.Size(w * .2f, h))
            3 -> drawRect(c2, Offset(0f, h * .38f), androidx.compose.ui.geometry.Size(w, h * .24f))
            4 -> drawPath(androidx.compose.ui.graphics.Path().apply {
                moveTo(0f, .2f * h); lineTo(.2f * w, 0f); lineTo(w, .8f * h); lineTo(.8f * w, h); close() }, c2)
            5 -> { drawRect(c2, Offset(w * .42f, 0f), androidx.compose.ui.geometry.Size(w * .16f, h))
                   drawRect(c2, Offset(0f, h * .42f), androidx.compose.ui.geometry.Size(w, h * .16f)) }
            else -> {}
        }
    }
    drawPath(sp, Color(0xFFF5F0E0), style = androidx.compose.ui.graphics.drawscope.Stroke(width = w * 0.055f))
    val cx = w * .5f; val cy = h * .47f; val u = w * .2f
    drawCircle(Color(0x990A0F1C), radius = u * 1.3f, center = Offset(cx, cy))
    val sc = Color(0xFFFFE08A)
    when (sym) {
        0 -> drawPath(androidx.compose.ui.graphics.Path().apply {
            for (i in 0 until 10) {
                val a = Math.toRadians(-90.0 + i * 36.0); val rad = if (i % 2 == 0) u else u * .45f
                val x = cx + (rad * Math.cos(a)).toFloat(); val y = cy + (rad * Math.sin(a)).toFloat()
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }; close() }, sc)
        1 -> drawPath(androidx.compose.ui.graphics.Path().apply {
            moveTo(cx + .2f * u, cy - u); lineTo(cx - .55f * u, cy + .1f * u); lineTo(cx - .05f * u, cy + .1f * u)
            lineTo(cx - .25f * u, cy + u); lineTo(cx + .6f * u, cy - .15f * u); lineTo(cx + .08f * u, cy - .15f * u); close() }, sc)
        2 -> drawPath(androidx.compose.ui.graphics.Path().apply {
            moveTo(cx - u, cy + .6f * u); lineTo(cx - u, cy - .5f * u); lineTo(cx - .5f * u, cy); lineTo(cx, cy - .8f * u)
            lineTo(cx + .5f * u, cy); lineTo(cx + u, cy - .5f * u); lineTo(cx + u, cy + .6f * u); close() }, sc)
        3 -> drawPath(androidx.compose.ui.graphics.Path().apply {
            moveTo(cx, cy - u); lineTo(cx + .8f * u, cy); lineTo(cx, cy + u); lineTo(cx - .8f * u, cy); close() }, sc)
        else -> { drawCircle(sc, radius = u * .85f, center = Offset(cx, cy), style = androidx.compose.ui.graphics.drawscope.Stroke(u * .18f))
                  drawCircle(sc, radius = u * .35f, center = Offset(cx, cy)) }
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
        if (vm.report == null && g.liveActive()) {
            val mo = g.liveMoment()
            if (mo != null) key(System.identityHashCode(mo)) { MomentDialog(vm, g, mo) }
            else if (!g.liveInSecond()) HalftimeDialog(vm, g)
        }
        if (vm.report == null && !g.liveActive()) vm.catchUp?.let { CatchUpDialog(it, onContinueAfterMatch) }
        val trophy = if (vm.report == null && vm.catchUp == null) g.pendingTrophy() else null
        if (trophy != null) key(System.identityHashCode(trophy)) { TrophyDialog(trophy, g) { vm.closeTrophy() } }
        if (vm.report == null && vm.catchUp == null && trophy == null && vm.summary == null && !g.liveActive()) {
            val dr = g.cupDrawPending()
            if (dr != null) key(g.season * 10 + g.cup.history.size) { CupDrawDialog(vm, g, dr) { vm.act { it.cupDrawSeen() } } }
            else g.worldDrawPending()?.let { wc -> key(wc.season) { WorldDrawDialog(g, wc) { vm.act { it.worldDrawSeen() } } } }
        }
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
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().height(320.dp).background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(C.Glow.copy(alpha = 0.6f), Color.Transparent))))
        Column(Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp)) {
            Image(
                painter = androidx.compose.ui.res.painterResource(R.drawable.logo), contentDescription = null,
                modifier = Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(24.dp))
                    .border(1.dp, Color(0xFF2C3A57), RoundedCornerShape(24.dp)),
                contentScale = ContentScale.Crop
            )
            Spacer(Modifier.height(14.dp))
            Text("CREA TU CLUB", fontSize = 38.sp, fontWeight = FontWeight.ExtraBold, fontFamily = Display, color = C.Text)
            Text("Empiezas en la última división de la liga que elijas, con una plantilla aleatoria de jugadores de ese país. Sin internet.", color = C.Dim, fontSize = 14.sp)
            Spacer(Modifier.height(12.dp))
            RestoreBackupButton(vm)
            Spacer(Modifier.height(18.dp))
            StepHeader(1, "Tu nombre de entrenador")
            OutlinedTextField(name, { name = it.take(24) }, placeholder = { Text("Cómo te llamas") }, singleLine = true,
                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp))
            Spacer(Modifier.height(18.dp))
            StepHeader(2, "Elige el país de tu liga")
            for (c in com.example.misterfc.engine.Countries.all) {
                val on = country == c.id
                Surface(
                    onClick = { country = c.id }, shape = RoundedCornerShape(18.dp),
                    color = if (on) Color(0xFF123B2E) else C.Card,
                    border = BorderStroke(if (on) 1.5.dp else 1.dp, if (on) C.Accent else C.Line),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(C.CardHi), contentAlignment = Alignment.Center) {
                            Text(c.flag, fontSize = 30.sp)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(c.name, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, fontFamily = Display)
                            Text(c.league, color = if (on) C.Accent else C.Dim, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text(c.tagline + " · " + c.divisions.joinToString(" › "), color = C.Dim, fontSize = 11.sp, maxLines = 2)
                        }
                        if (on) Box(Modifier.size(26.dp).clip(CircleShape).background(C.Accent), contentAlignment = Alignment.Center) {
                            Text("✓", color = Color(0xFF04130C), fontWeight = FontWeight.Black)
                        }
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            StepHeader(3, "Nombre de tu club")
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(club, { club = it.take(26) }, placeholder = { Text("Nombre del club") }, singleLine = true,
                    modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp))
                Spacer(Modifier.width(8.dp))
                Box(
                    Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)).background(C.CardHi).border(1.dp, C.Line, RoundedCornerShape(14.dp))
                        .clickable { club = g.suggestClubName(if (country == 0) 1 else country) },
                    contentAlignment = Alignment.Center
                ) { Text("🎲", fontSize = 22.sp) }
            }
            Text("Usa un nombre inventado. Tu escudo propio lo eliges después en Más → Escudo del club.", color = C.Dim, fontSize = 12.sp,
                modifier = Modifier.padding(top = 6.dp))
            Spacer(Modifier.height(12.dp))
            DataPackCard()
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = { vm.startOwnClub(name, country, club) },
                enabled = country != 0 && club.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(58.dp), shape = RoundedCornerShape(16.dp)
            ) { Text(if (sel == null) "Elige un país" else "Crear mi club en ${sel.name}", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp) }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun StepHeader(n: Int, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 8.dp)) {
        Box(Modifier.size(28.dp).clip(CircleShape).background(C.Accent), contentAlignment = Alignment.Center) {
            Text("$n", color = Color(0xFF04130C), fontWeight = FontWeight.Black, fontSize = 14.sp)
        }
        Spacer(Modifier.width(10.dp))
        Text(text, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, fontFamily = Display)
    }
}

@Composable
fun FiredScreen(vm: GameViewModel, g: Game) {
    Column(Modifier.fillMaxSize().systemBarsPadding().padding(24.dp), verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally) {
        Text("HAS SIDO DESPEDIDO", fontSize = 36.sp, fontWeight = FontWeight.ExtraBold, fontFamily = Display)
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
