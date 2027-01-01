package com.example.misterfc

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.Canvas
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.misterfc.engine.Club
import com.example.misterfc.engine.Game
import com.example.misterfc.engine.Kits

// ================================================================ CAMISETAS (dibujadas, sin imágenes con licencia)

private fun shirtPath(w: Float, h: Float): Path = Path().apply {
    fun p(x: Float, y: Float) = Offset(x * w, y * h)
    moveTo(p(0.30f, 0.05f).x, p(0.30f, 0.05f).y)
    lineTo(p(0.40f, 0.05f).x, p(0.40f, 0.05f).y)
    quadraticTo(p(0.5f, 0.17f).x, p(0.5f, 0.17f).y, p(0.60f, 0.05f).x, p(0.60f, 0.05f).y)
    lineTo(p(0.70f, 0.05f).x, p(0.70f, 0.05f).y)
    lineTo(p(0.98f, 0.24f).x, p(0.98f, 0.24f).y)
    lineTo(p(0.86f, 0.44f).x, p(0.86f, 0.44f).y)
    lineTo(p(0.76f, 0.35f).x, p(0.76f, 0.35f).y)
    lineTo(p(0.76f, 0.96f).x, p(0.76f, 0.96f).y)
    lineTo(p(0.24f, 0.96f).x, p(0.24f, 0.96f).y)
    lineTo(p(0.24f, 0.35f).x, p(0.24f, 0.35f).y)
    lineTo(p(0.14f, 0.44f).x, p(0.14f, 0.44f).y)
    lineTo(p(0.02f, 0.24f).x, p(0.02f, 0.24f).y)
    close()
}

private fun DrawScope.drawKit(k: Kits.Kit) {
    val w = size.width; val h = size.height
    val c1 = Color(k.c1); val c2 = Color(k.c2)
    val path = shirtPath(w, h)
    clipPath(path) {
        drawRect(c1, Offset.Zero, size)
        when (k.pattern) {
            1 -> for (i in 0 until 7 step 2) drawRect(c2, Offset(w * (0.02f + i * 0.14f), 0f), Size(w * 0.14f, h))
            2 -> drawRect(c2, Offset(w * 0.5f, 0f), Size(w * 0.5f, h))
            3 -> for (r in 0 until 8) for (c in 0 until 8) if ((r + c) % 2 == 0)
                drawRect(c2, Offset(w * c / 8f, h * r / 8f), Size(w / 8f, h / 8f))
            4 -> drawRect(c2, Offset(w * 0.40f, 0f), Size(w * 0.20f, h))
            5 -> { drawRect(c2, Offset(0f, 0f), Size(w, h * 0.28f)); drawRect(c2, Offset(0f, 0f), Size(w * 0.24f, h)); drawRect(c2, Offset(w * 0.76f, 0f), Size(w * 0.24f, h)) }
            6 -> for (i in 0 until 6 step 2) drawRect(c2, Offset(0f, h * (0.1f + i * 0.15f)), Size(w, h * 0.15f))
            7 -> { drawRect(c2, Offset(w * 0.42f, 0f), Size(w * 0.16f, h)); drawRect(c2, Offset(0f, h * 0.40f), Size(w, h * 0.14f)) }
            8 -> drawRect(c2, Offset(0f, h * 0.38f), Size(w, h * 0.17f))
            9 -> Path().apply {
                moveTo(w * 0.15f, 0f); lineTo(w * 0.45f, 0f); lineTo(w * 0.95f, h); lineTo(w * 0.65f, h); close()
            }.let { drawPath(it, c2) }
        }
    }
    // cuello y contorno
    drawPath(path, Color.Black.copy(alpha = 0.35f), style = Stroke(width = w * 0.015f))
    Path().apply {
        moveTo(w * 0.40f, h * 0.05f); quadraticTo(w * 0.5f, h * 0.17f, w * 0.60f, h * 0.05f)
    }.let { drawPath(it, c2, style = Stroke(width = w * 0.035f)) }
}

@Composable
fun Jersey(club: Club, size: Dp = 64.dp) {
    val k = remember(club.kitPattern, club.kitC1, club.kitC2, club.id) { Kits.of(club) }
    Canvas(Modifier.size(size)) { drawKit(k) }
}

@Composable
fun JerseyKit(k: Kits.Kit, size: Dp) {
    Canvas(Modifier.size(size)) { drawKit(k) }
}

// ================================================================ ESTILO DEL CLUB (diseñador)

@Composable
fun KitScreen(vm: GameViewModel, g: Game, onBack: () -> Unit) {
    val c = g.userClub
    val cur = remember { Kits.of(c) }
    var pat by rememberSaveable { mutableStateOf(cur.pattern) }
    var i1 by rememberSaveable { mutableStateOf(Kits.colors.indexOf(cur.c1).coerceAtLeast(0)) }
    var i2 by rememberSaveable { mutableStateOf(Kits.colors.indexOf(cur.c2).coerceAtLeast(0)) }
    var name by rememberSaveable { mutableStateOf(c.name) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        SubHeader("Estilo del club", onBack)
        Panel {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                JerseyKit(Kits.Kit(pat, Kits.colors[i1], Kits.colors[i2]), 150.dp)
                ClubBadge(c.name, c.id, 84.dp, vm.crest, DataPack.of(c))
            }
            Text("Camiseta de ${c.name}", color = C.Dim, fontSize = 13.sp, modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 6.dp))
        }
        SectionTitle("Diseño")
        ChipRow(Kits.patterns.indices.toList(), pat, { Kits.patterns[it] }) { pat = it }
        SectionTitle("Color principal · ${Kits.colorNames[i1]}")
        ColorRow(i1, other = i2) { i1 = it }
        SectionTitle("Color secundario · ${Kits.colorNames[i2]}")
        ColorRow(i2, other = i1) { i2 = it }
        Button(onClick = { vm.act { it.setKit(pat, i1 + 1, i2 + 1) }; vm.toast = "Equipación guardada" },
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp).height(50.dp)) { Text("Guardar equipación", fontWeight = FontWeight.Bold) }

        SectionTitle("Nombre del club")
        Panel {
            OutlinedTextField(value = name, onValueChange = { name = it.take(26) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Button(onClick = { vm.doAction { it.renameClub(name) } }, modifier = Modifier.padding(top = 8.dp)) { Text("Cambiar nombre") }
        }
        SectionTitle("Escudo")
        CrestPanel(vm, c)
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun ColorRow(sel: Int, other: Int, onPick: (Int) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Kits.colors.forEachIndexed { i, col ->
            Box(
                Modifier.size(42.dp).clip(CircleShape).background(Color(col))
                    .border(if (i == sel) 3.dp else 1.dp, if (i == sel) C.Accent else C.Line, CircleShape)
                    .clickable(enabled = i != other) { onPick(i) },
                contentAlignment = Alignment.Center
            ) { if (i == other) Text("·", color = Color.Gray) }
        }
    }
}

// ================================================================ MENÚ "MÁS"

private data class MenuItem(val icon: String, val label: String, val hint: String = "", val badge: String = "", val action: () -> Unit)

@Composable
private fun MenuGroup(title: String, items: List<MenuItem>) {
    SectionTitle(title)
    for (row in items.chunked(3)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (m in row) MenuTile(m, Modifier.weight(1f))
            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun MenuTile(m: MenuItem, modifier: Modifier) {
    val shape = RoundedCornerShape(20.dp)
    val hot = m.badge.isNotEmpty()
    Box(
        modifier.height(122.dp).clip(shape)
            .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(C.CardHi, C.Card)))
            .border(1.dp, if (hot) C.Gold.copy(alpha = 0.65f) else C.Line, shape)
            .clickable { m.action() }.padding(horizontal = 6.dp, vertical = 10.dp)
    ) {
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(C.Glow), contentAlignment = Alignment.Center) { Text(m.icon, fontSize = 22.sp) }
            Spacer(Modifier.height(6.dp))
            Text(m.label, fontWeight = FontWeight.Bold, fontSize = 12.sp, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 14.sp)
            if (m.hint.isNotEmpty()) Text(m.hint, color = C.Dim, fontSize = 9.sp, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (hot) Box(Modifier.align(Alignment.TopEnd)) { Tag(m.badge, Color(0x44F5B83D), C.Gold) }
    }
}

/** go(tab, sub): cambia de pestaña; sub >= 0 abre una sub-pantalla de Equipo. */
@Composable
fun MoreScreen(vm: GameViewModel, g: Game, go: (Int, Int) -> Unit) {
    var page by rememberSaveable { mutableStateOf("") }
    val back = { page = "" }
    val c = g.userClub
    if (page.isNotEmpty()) {
        if (page == "kit") { KitScreen(vm, g, back); return }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            SubHeader(pageTitle(page), back)
            when (page) {
                "stadium" -> {
                    StadiumView(c, g)
                    Spacer(Modifier.height(8.dp))
                    Panel {
                        Text(g.stadiumName(c), fontWeight = FontWeight.Black, fontSize = 17.sp)
                        if (c.sponsor3 == null) Text("Firma un patrocinador en el hueco Estadio para vender el nombre.", color = C.Dim, fontSize = 12.sp)
                        KeyValue("Capacidad", "${c.capacity}", true)
                        KeyValue("Precio de la entrada", "€${c.ticketPrice}")
                        KeyValue("Asistencia esperada", "${g.attendance(c)}")
                        KeyValue("Asientos VIP", "${g.vipSeats(c)}")
                        KeyValue("Ingreso por partido en casa", g.money(g.expectedGate(c)), true)
                    }
                    StadiumNamePanel(vm, g)
                    TicketsPanel(vm, g)
                    CommercialPanel(vm, g)
                    KitSalesPanel(g)
                    StadiumZonesPanel(vm, g)
                    PassesPanel(vm, g)
                }
                "museum" -> MuseumPage(g)
                "hof" -> HallOfFamePage(g)
                "inbox" -> InboxPage(vm, g)
                "scouttrip" -> ScoutTripPage(vm, g)
                "bank" -> BankPage(vm, g)
                "rival" -> RivalReportPage(g)
                "hero" -> HeroPage(vm, g)
                "lockerbonds" -> LockerBondsPage(vm, g)
                "filial" -> FilialPage(vm, g)
                "awards" -> AwardsPage(g)
                "skills" -> SkillsPage(vm, g)
                "stats" -> StatsPage(g)
                "preseason" -> PreseasonPage(vm, g)
                "rivalry" -> RivalryPage(g)
                "medical" -> MedicalPage(vm, g)
                "locker" -> LockerPage(vm, g)
                "loans" -> LoansPage(vm, g)
                "youth" -> YouthPage(vm, g)
                "press" -> PressPage(vm, g)
                "selector" -> SelectorPage(vm, g)
                "ach" -> AchievementsPage(vm, g)
                "tournament" -> TournamentPanel(vm, g)
                "history" -> HistoryPage(g)
                "finance" -> FinancePanel(vm, g)
                "facilities" -> FacilitiesPanel(vm, g)
                "sponsor" -> SponsorsPage(vm, g)
                "staff" -> StaffPage(vm, g)
                "contracts" -> ContractsPage(vm, g)
                "legend" -> LegendPage()
                "transfers" -> TransfersPage(vm, g)
                "calendar" -> CalendarPage(vm, g)
                "academy" -> AcademyPanel(vm, g)
                "training" -> TrainingSettingsPanel(vm, g)
                "guide" -> GuidePage()
                "account" -> AccountPage(vm, g)
            }
            Spacer(Modifier.height(24.dp))
        }
        return
    }
    val today = vm.today()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        ScreenTitle("Más")
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ClubBadge(c.name, c.id, 56.dp, vm.crest, DataPack.of(c))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(c.name, fontWeight = FontWeight.Black, fontSize = 18.sp)
                    Text("DT ${g.managerName} · ${g.leagueName()}", color = C.Dim, fontSize = 13.sp)
                }
                Jersey(c, 52.dp)
            }
        }
        MenuGroup("Club", listOf(
            MenuItem("🏟", "Estadio", "Capacidad ${c.capacity} · entradas €${c.ticketPrice}") { page = "stadium" },
            MenuItem("📬", "Directiva y vestuario", if (g.inboxPending() > 0) "${g.inboxPending()} mensajes nuevos" else "Junta, peticiones de jugadores") { page = "inbox" },
            MenuItem("🔭", "Ojeadores por país", "Viajes de ojeo y promesas del mundo") { page = "scouttrip" },
            MenuItem("🌟", "Tu leyenda", if (g.heroActive()) (g.hero()?.let { "${it.name} · ${g.heroLegacyTitle()}" } ?: "Seguimiento") else "Crea un crack y llévalo a la gloria") { page = "hero" },
            MenuItem("📋", "Informe del rival", "Forma, bajas y puntos débiles del próximo partido") { page = "rival" },
            MenuItem("🤝", "Vestuario: mentores y relaciones", "${g.mentorPairs().size} mentorías · ${g.bonds().size} relaciones") { page = "lockerbonds" },
            MenuItem("🏦", "Banco", if (g.bankDebt() > 0) "Deuda ${g.money(g.bankDebt())}" else "Créditos para fichar y ampliar") { page = "bank" },
            MenuItem("🌍", "Cantera filial", if (g.filialCountry != 0) "Nivel ${g.filialLevel} en ${com.example.misterfc.engine.Countries.get(g.filialCountry)?.name}" else "Academia afiliada en otro país") { page = "filial" },
            MenuItem("🏛", "Salón de la fama", "${g.hallOfFame().size} leyendas · récords del club") { page = "hof" },
            MenuItem("🏆", "Museo del club", "${c.titles} ligas · ${c.cups} copas") { page = "museum" },
            MenuItem("🏅", "Premios individuales", g.awardHistory().lastOrNull()?.entries?.firstOrNull { it.title == "Balón de Oro" }?.let { "Balón de Oro T${g.awardHistory().last().season}: ${it.winner}" } ?: "Balón de Oro, Bota, Guante y más", if (g.awardCount > 0) "${g.awardCount} tuyos" else "") { page = "awards" },
            MenuItem("🏥", "Parte médico", "${c.players.count { it.injured > 0 }} lesionados · plan ${Game.MED_PLAN_NAMES[g.medPlan]}") { page = "medical" },
            MenuItem("🗣", "Vestuario y capitán", "Química ${g.chemistry()} · © ${g.captain()?.name ?: "—"}", if (g.lockerEvent() != null) "Decidir" else "") { page = "locker" },
            MenuItem("🔥", "Rivalidad y clásicos", g.rival()?.let { "vs ${it.name} · ${g.classicW}G ${g.classicD}E ${g.classicL}P" } ?: "Tu rival histórico") { page = "rivalry" },
            MenuItem("📰", "Prensa e hinchada", "Ilusión ${g.hype()}% · ${g.press().size} titulares", if (g.pressQuestion() != null) "Rueda de prensa" else "") { page = "press" },
            MenuItem("🔁", "Cesiones", "${g.loanCount(false)} cedidos · ${g.loanCount(true)} recibidos") { page = "loans" },
            MenuItem("🏅", "Logros", "${g.achUnlockedCount()}/${g.achList().size} conseguidos", if (g.achClaimableCount() > 0) "${g.achClaimableCount()} premios" else "") { page = "ach" },
            MenuItem("📜", "Historia del club", "${g.history.size} temporadas") { page = "history" },
            MenuItem("👕", "Estilo del club", "Camiseta, escudo y nombre") { page = "kit" },
            MenuItem("🏗", "Instalaciones", "Estadio, entrenamiento, cantera, ojeo") { page = "facilities" },
            MenuItem("💰", "Finanzas", g.money(c.money)) { page = "finance" },
            MenuItem("🔁", "Mis transferencias", "${g.transferHistory().size} movimientos") { page = "transfers" },
            MenuItem("🤝", "Patrocinadores", "${listOfNotNull(c.sponsor, c.sponsor2, c.sponsor3).size}/3 huecos · ${g.money((c.sponsor?.weekly ?: 0) + (c.sponsor2?.weekly ?: 0) + (c.sponsor3?.weekly ?: 0))}/partido", if (c.sponsor == null) "Elegir" else "") { page = "sponsor" },
            MenuItem("🧑‍🏫", "Cuerpo técnico", "Entrenador, físico, analista, cantera") { page = "staff" },
            MenuItem("🧠", "Árbol del técnico", "Nivel de habilidades · ${g.skillPoints()} puntos", if (g.skillPoints() > 0) "Mejorar" else "") { page = "skills" },
            MenuItem("📊", "Estadísticas y comparador", "Tiros, posesión y comparación de jugadores") { page = "stats" },
            MenuItem("🌍", "Gira de pretemporada", if (g.preseasonAvailable()) "3 amistosos antes de la temporada" else "Ya hecha esta temporada", if (g.preseasonAvailable()) "Disponible" else "") { page = "preseason" },
        ))
        MenuGroup("Plantilla", listOf(
            MenuItem("👥", "Plantilla", "${c.players.size} jugadores") { go(1, 0) },
            MenuItem("📋", "Táctica", "${c.formation.label} · ${c.style.label}") { go(1, 1) },
            MenuItem("🏋️", "Entrenamiento", "Entrena cada día para ganar XP", if (g.trainedToday(today)) "" else "Pendiente") { go(1, 2) },
            MenuItem("⚙️", "Ajustes de entrenamiento", "Intensidad y enfoque") { page = "training" },
            MenuItem("📄", "Contratos", "${c.players.count { it.contract <= 1 }} terminan esta temporada") { page = "contracts" },
            MenuItem("🔢", "Dorsales") { go(1, 5) },
        ))
        MenuGroup("Cantera y ojeo", listOf(
            MenuItem("🌱", "Equipo juvenil Sub-20", "${g.academy().size}/${g.academyCap()} promesas · ${g.youthW}G ${g.youthD}E ${g.youthL}P") { page = "youth" },
            MenuItem("➕", "Crear juvenil", "Ficha una promesa para la cantera") { go(1, 3) },
            MenuItem("🎓", "Academia", "Nivel ${c.youthLevel}") { page = "academy" },
            MenuItem("🔭", "Ojeadores") { go(1, 4) },
            MenuItem("⭐", "Favoritos") { go(1, 6) },
        ))
        MenuGroup("Competición", listOf(
            MenuItem("📅", "Calendario", "Partidos automáticos y avisos") { page = "calendar" },
            MenuItem("🎽", "Seleccionador", "${com.example.misterfc.engine.Countries.flag(g.natCountry())} ${com.example.misterfc.engine.Countries.get(g.natCountry())?.name ?: ""} · ${g.callUpSize()}/22 convocados") { page = "selector" },
            MenuItem("⚡", "Torneos especiales", g.tournament()?.let { if (it.round < 3) "En curso: ${g.tournRoundName(it.round)}" else null } ?: "Bronce, Plata y Oro · 1 por día", if (g.tournCanStart(vm.today())) "Disponible" else "") { page = "tournament" },
            MenuItem("📊", "Clasificación y copa") { go(3, -1) },
            MenuItem("🛒", "Mercado") { go(2, -1) },
        ))
        MenuGroup("Modos de juego", listOf(
            MenuItem("🌟", "Modo leyenda", "Vive la carrera de un jugador, de los 17 al retiro") { page = "legend" },
        ))
        MenuGroup("Cuenta", listOf(
            MenuItem("📖", "Guía del mánager") { page = "guide" },
            MenuItem("🪪", "Código, copia y carrera", "Código de jugador: ${vm.playerCode}") { page = "account" },
        ))
        val ctx = androidx.compose.ui.platform.LocalContext.current
        val ver = remember { try { ctx.packageManager.getPackageInfo(ctx.packageName, 0).let { "${it.versionName} (build ${if (android.os.Build.VERSION.SDK_INT >= 28) it.longVersionCode else @Suppress("DEPRECATION") it.versionCode.toLong()})" } } catch (_: Throwable) { "?" } }
        Text("Next Legend · versión $ver", color = C.Dim, fontSize = 12.sp, modifier = Modifier.fillMaxWidth().padding(top = 14.dp), textAlign = TextAlign.Center)
        Spacer(Modifier.height(24.dp))
    }
}

private fun pageTitle(p: String) = when (p) {
    "stadium" -> "Estadio"; "museum" -> "Museo del club"; "hof" -> "Salón de la fama"; "inbox" -> "Directiva y vestuario"; "scouttrip" -> "Ojeadores por país"; "awards" -> "Premios individuales"; "skills" -> "Árbol del técnico"; "stats" -> "Estadísticas y comparador"; "preseason" -> "Gira de pretemporada"; "rivalry" -> "Rivalidad y clásicos"; "medical" -> "Parte médico"; "locker" -> "Vestuario y capitán"; "loans" -> "Cesiones"; "youth" -> "Equipo juvenil Sub-20"; "press" -> "Prensa e hinchada"; "selector" -> "Seleccionador"; "ach" -> "Logros"; "tournament" -> "Torneos especiales"; "history" -> "Historia del club"; "finance" -> "Finanzas"; "legend" -> "Modo leyenda"
    "facilities" -> "Instalaciones"; "sponsor" -> "Patrocinadores"; "staff" -> "Cuerpo técnico"; "contracts" -> "Contratos"; "transfers" -> "Mis transferencias"
    "calendar" -> "Calendario"; "academy" -> "Academia"; "training" -> "Entrenamiento"; "guide" -> "Guía del mánager"
    "account" -> "Código, copia y carrera"; else -> "Más"
}

@Composable
private fun MuseumPage(g: Game) {
    val c = g.userClub
    Panel {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            @Composable fun Big(icon: String, n: Int, label: String, col: Color) = Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(icon, fontSize = 34.sp); Text("$n", fontSize = 34.sp, fontWeight = FontWeight.Black, fontFamily = Display, color = col); Text(label, color = C.Dim, fontSize = 12.sp)
            }
            Big("🏆", c.titles, "Ligas", C.Gold); Big("🥇", c.cups, "Copas", C.Gold)
            Big("⬆️", g.history.count { it.promoted }, "Ascensos", C.Accent); Big("🏅", g.awardCount, "Premios", C.Blue)
        }
    }
    SectionTitle("Vitrina")
    val wins = g.trophies().reversed()
    if (wins.isEmpty()) Text("Aún no hay trofeos. ¡A por el primero!", color = C.Dim)
    for (w in wins) Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TrophyArt(w.kind, 64.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(w.title, fontWeight = FontWeight.Bold)
                Text("${trophyName(w.kind)} · Temporada ${w.season}", color = C.Dim, fontSize = 12.sp)
            }
            if (w.prize > 0) Text("+" + g.money(w.prize), color = C.Accent, fontWeight = FontWeight.Black, fontSize = 14.sp)
        }
    }
    SectionTitle("Salón de leyendas")
    val lg = g.legends()
    if (lg.isEmpty()) Text("Aquí aparecerán los jugadores que se retiren con homenaje.", color = C.Dim, fontSize = 13.sp)
    for (l in lg.reversed()) Panel { Text("🎖 $l", fontSize = 13.sp) }
    SectionTitle("Récords")
    Panel {
        KeyValue("Mejor racha de entrenamiento", "${c.bestStreak} días")
        KeyValue("Máximo goleador de la plantilla", c.players.maxByOrNull { it.goals }?.let { "${it.name} (${it.goals})" } ?: "-")
        KeyValue("Jugador más valioso", c.players.maxByOrNull { it.ovr }?.let { "${it.name} (${it.ovr})" } ?: "-")
    }
}

@Composable
private fun HistoryPage(g: Game) {
    if (g.history.isEmpty()) { Panel { Text("Todavía no has terminado ninguna temporada.", color = C.Dim) }; return }
    for (s in g.history.reversed()) Panel {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Temporada ${s.season}", fontWeight = FontWeight.Black)
            Text(g.divName(s.tier), color = C.Dim, fontSize = 13.sp)
        }
        Text("${s.rank}º con ${s.points} pts · Campeón: ${s.champion}", fontSize = 13.sp)
        Text("Copa: ${s.cupResult}", fontSize = 13.sp, color = C.Dim)
        if (s.promoted) Text("⬆️ Ascenso", color = C.Accent, fontSize = 13.sp)
        if (s.relegated) Text("⬇️ Descenso", color = C.Red, fontSize = 13.sp)
        Text(if (s.objectiveMet) "✅ Objetivo cumplido" else "❌ Objetivo no cumplido", fontSize = 12.sp, color = C.Dim)
    }
}

@Composable
private fun ContractsPage(vm: GameViewModel, g: Game) {
    val list = g.userClub.players.sortedBy { it.contract }
    var years by rememberSaveable { mutableIntStateOf(if (g.autoRenewYears > 0) g.autoRenewYears else 3) }
    var skipOld by rememberSaveable { mutableStateOf(true) }
    val cand = g.renewCandidates(skipOld)
    Panel {
        Text("✍️ Renovación rápida", fontWeight = FontWeight.Black, fontSize = 17.sp)
        Text("Renueva sin regatear pagando lo que pide cada jugador. Años de contrato:", color = C.Dim, fontSize = 12.sp)
        Spacer(Modifier.height(4.dp))
        ChipRow(listOf(1, 2, 3, 4), years, { "$it ${if (it == 1) "año" else "años"}" }) { years = it }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("No renovar a mayores de 32", modifier = Modifier.weight(1f), fontSize = 13.sp)
            Switch(checked = skipOld, onCheckedChange = { skipOld = it })
        }
        Button(onClick = { vm.doAction { it.renewAll(years, skipOld) } }, enabled = cand.isNotEmpty(), modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
            Text(if (cand.isEmpty()) "Nadie en su último año" else "Renovar a los ${cand.size} que acaban (${if (g.renewAllCost(years, skipOld) >= 0) "+" else "−"}${g.money(Math.abs(g.renewAllCost(years, skipOld)))}/sem)")
        }
        Text("Solo cuenta a quienes les queda 1 año o menos; los que piden salir se quedan fuera.", color = C.Dim, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Renovar solos al acabar la temporada", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(if (g.autoRenewYears > 0) "Activado: ${g.autoRenewYears} ${if (g.autoRenewYears == 1) "año" else "años"} para quien termine contrato (menores de 33, sin pedir salida)." else "Desactivado: los que terminan se van libres.", color = C.Dim, fontSize = 12.sp)
            }
            Switch(checked = g.autoRenewYears > 0, onCheckedChange = { on -> vm.act { it.setAutoRenew(if (on) years else 0) } })
        }
        if (g.autoRenewYears > 0 && g.autoRenewYears != years) TextButton(onClick = { vm.act { it.setAutoRenew(years) } }) { Text("Usar ${years} ${if (years == 1) "año" else "años"} en la automática") }
    }
    Panel {
        Text("Ordenados por tiempo restante de contrato. Renueva desde la ficha del jugador (Equipo → toca al jugador).", color = C.Dim, fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        for (p in list) Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            RatingBadge(p.ovr, 36.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(p.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${com.example.misterfc.engine.Spots.primary(p).label} · ${p.age} años · ${g.money(p.wage)}/sem", color = C.Dim, fontSize = 12.sp)
            }
            if (p.wantsOut) { Tag("😠 Quiere salir", Color(0x33FF5A5A), C.Red); Spacer(Modifier.width(6.dp)) }
            Tag(if (p.contract <= 1) "Último año" else "${p.contract} años", if (p.contract <= 1) Color(0x33FF5A5A) else C.CardHi, if (p.contract <= 1) C.Red else C.Text)
        }
    }
}

@Composable
private fun TransfersPage(vm: GameViewModel, g: Game) {
    val h = g.transferHistory()
    ClausesPanel(vm, g)
    if (h.isEmpty()) { Panel { Text("Aún no has fichado ni vendido jugadores.", color = C.Dim) }; return }
    SectionTitle("Movimientos")
    Panel { for (t in h) Text(t, fontSize = 13.sp, modifier = Modifier.padding(vertical = 4.dp)) }
}

@Composable
private fun CalendarPage(vm: GameViewModel, g: Game) {
    CalendarPanel(vm, g)
    val c = g.userClub
    SectionTitle("Tus partidos de liga")
    val rounds = g.fixtures[c.tier] ?: emptyList()
    val mine = rounds.mapIndexedNotNull { r, list -> list.firstOrNull { it.home == c.id || it.away == c.id }?.let { r to it } }
    Panel {
        for ((r, f) in mine) {
            val home = f.home == c.id
            val opp = g.clubs[if (home) f.away else f.home].name
            val res = if (f.played) {
                val a = if (home) f.homeGoals else f.awayGoals; val b = if (home) f.awayGoals else f.homeGoals
                (if (a > b) "✅ " else if (a == b) "➖ " else "❌ ") + "$a-$b"
            } else "—"
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                Text("J${r + 1}", color = C.Dim, modifier = Modifier.width(34.dp), fontSize = 13.sp)
                Text((if (home) "vs " else "@ ") + opp, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp)
                Text(res, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun GuidePage() {
    val tips = listOf(
        "⚽ Partidos" to "Se juegan solos a su hora si activas el calendario. Puedes adelantarlos desde Inicio.",
        "🏋️ Entrenamiento" to "Entrena una vez al día: 100 XP = +1 de media. Intensa da más XP pero cansa y arriesga lesiones.",
        "🔨 Subastas" to "Puja por jugadores: el dinero queda bloqueado hasta que termine la subasta o te superen.",
        "📄 Contratos" to "Renueva a tus estrellas antes de que terminen. Su cláusula protege a tus jugadores clave.",
        "🌱 Cantera" to "Crea juveniles y mejora la academia: las joyas (80+) son raras pero valen oro.",
        "🎁 Misiones" to "Reclama el premio diario, completa misiones y abre el cofre. Mantén la racha 7 días.",
        "🎡 Ruleta y pronóstico" to "Gira gratis cada día y acierta los resultados de la jornada para ganar dinero.",
        "👕 Estilo" to "Diseña tu camiseta, cambia el nombre y sube tu escudo en Más → Estilo del club.",
    )
    for ((t, d) in tips) Panel { Text(t, fontWeight = FontWeight.Bold); Text(d, color = C.Dim, fontSize = 13.sp) }
}

@Composable
private fun AccountPage(vm: GameViewModel, g: Game) {
    var confirmNew by remember { mutableStateOf(false) }
    SoundPanel()
    CodePanel(vm, g)
    SectionTitle("Regalos de la consola")
    Panel {
        Text("Los regalos y eventos se descargan solos cada pocos minutos. Si acabas de enviar uno desde la consola, búscalo ahora:", color = C.Dim, fontSize = 12.sp)
        Button(onClick = { vm.checkGiftsNow() }, modifier = Modifier.padding(top = 8.dp).fillMaxWidth()) { Text("🎁 Buscar regalos ahora") }
        Text("Para que llegue, el campo «Código del jugador» de la consola debe ser exactamente ${vm.playerCode}, y tu plantilla debe tener menos de 30 jugadores.", color = C.Dim, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
    }
    BackupPanel(vm)
    DataPackCard()
    Spacer(Modifier.height(16.dp))
    TextButton(onClick = { confirmNew = true }) { Text("Empezar una carrera nueva", color = C.Dim) }
    if (confirmNew) ConfirmDialog("Carrera nueva", "Se borrará tu partida actual. ¿Seguro?", "Borrar y empezar",
        { vm.newCareer() }, { confirmNew = false })
}

// ================================================================ INICIO: clasificación, equipo, ruleta, pronóstico, apuesta

@Composable
fun MiniTable(vm: GameViewModel, g: Game, onOpen: () -> Unit) {
    val c = g.userClub
    val tab = remember(vm.tick) { g.standings(c.tier) }
    val me = tab.indexOfFirst { it.clubId == c.id }
    val show = (listOf(0, 1, 2) + listOf(me - 1, me, me + 1)).filter { it in tab.indices }.distinct().sorted()
    Panel(onClick = onOpen) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Clasificación · ${g.divName(c.tier)}", fontWeight = FontWeight.Bold)
            Text("Ver todo ›", color = C.Accent, fontSize = 13.sp)
        }
        Spacer(Modifier.height(6.dp))
        var prev = -1
        for (i in show) {
            if (prev >= 0 && i > prev + 1) Text("⋮", color = C.Dim, modifier = Modifier.padding(start = 8.dp))
            prev = i
            val s = tab[i]; val club = g.clubs[s.clubId]
            val col = if (club.isUser) C.Accent else C.Text
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${i + 1}", Modifier.width(26.dp), color = C.Dim, fontSize = 13.sp)
                Jersey(club, 22.dp)
                Spacer(Modifier.width(8.dp))
                Text(club.name, Modifier.weight(1f), color = col, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    fontWeight = if (club.isUser) FontWeight.Bold else FontWeight.Normal, fontSize = 14.sp)
                Text("${s.points} pts", color = col, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
    }
}

@Composable
fun TeamStatsPanel(g: Game) {
    val c = g.userClub
    val energy = if (c.players.isEmpty()) 0 else c.players.sumOf { it.fitness } / c.players.size
    val injured = c.players.count { it.injured > 0 }
    val moral = if (c.players.isEmpty()) 70 else c.players.sumOf { it.moral } / c.players.size
    Panel {
        Text("Tu equipo", fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            StatCol("⚡", "$energy%", "Energía", if (energy >= 80) C.Accent else if (energy >= 60) C.Gold else C.Red)
            StatCol("🩹", "$injured", "Lesionados", if (injured == 0) C.Accent else C.Red)
            StatCol("😊", "$moral", "Moral", if (moral >= 70) C.Accent else if (moral >= 55) C.Gold else C.Red)
            StatCol("📈", "${g.avgXI(c)}", "Media XI", C.Text)
        }
    }
}

@Composable
private fun StatCol(icon: String, value: String, label: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(icon, fontSize = 20.sp)
        Text(value, fontSize = 20.sp, fontWeight = FontWeight.Black, color = color)
        Text(label, color = C.Dim, fontSize = 11.sp)
    }
}

/** Ruleta diaria, pronóstico del día y apuesta de racha. */
@Composable
fun FunPanels(vm: GameViewModel, g: Game) {
    val today = vm.today()
    TournamentPanel(vm, g)
    RoulettePanel(vm, g, today)
    ForecastPanel(vm, g)
    BetPanel(vm, g, today)
}

@Composable
private fun RoulettePanel(vm: GameViewModel, g: Game, today: Long) {
    val can = g.canSpin(today)
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🎡", fontSize = 34.sp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Ruleta diaria", fontWeight = FontWeight.Bold)
                Text("Un giro gratis al día: premios de ×1 a ×10", color = C.Dim, fontSize = 12.sp)
            }
            Button(onClick = { vm.doAction { it.spinRoulette(today) } }, enabled = can) { Text(if (can) "Girar" else "Mañana") }
        }
        if (!can && g.lastSpinIndex >= 0) {
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                g.rouletteMultipliers.forEachIndexed { i, m ->
                    val hit = i == g.lastSpinIndex
                    Surface(shape = RoundedCornerShape(10.dp), color = if (hit) C.Gold else C.CardHi) {
                        Text("×$m", modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp), fontSize = 12.sp,
                            fontWeight = FontWeight.Bold, color = if (hit) C.Bg else C.Dim)
                    }
                }
            }
        }
    }
}

@Composable
private fun ForecastPanel(vm: GameViewModel, g: Game) {
    val fx = remember(vm.tick) { g.forecastFixtures() }
    val saved = g.forecastSaved()
    val claim = g.forecastPendingClaim()
    var picks by remember(fx.size, g.forecastKey()) { mutableStateOf(saved ?: IntArray(fx.size) { -1 }) }
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🔮", fontSize = 30.sp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Pronóstico del día", fontWeight = FontWeight.Bold)
                Text("Adivina los resultados de la próxima jornada de tu liga", color = C.Dim, fontSize = 12.sp)
            }
        }
        if (claim) {
            Spacer(Modifier.height(8.dp))
            Text("Acertaste ${g.forecastCorrect()} de ${g.forecastTotal()}.", fontSize = 13.sp)
            Button(onClick = { vm.doAction { it.claimForecast() } }, modifier = Modifier.padding(top = 6.dp)) { Text("Reclamar premio") }
        } else if (fx.isEmpty()) {
            Text("Hoy no hay jornada de liga (es de copa o fin de temporada).", color = C.Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        } else {
            Spacer(Modifier.height(8.dp))
            val locked = saved != null
            fx.forEachIndexed { i, f ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(g.clubs[f.home].name, Modifier.weight(1f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    for ((k, lab) in listOf("1", "X", "2").withIndex()) {
                        val on = picks.getOrNull(i) == k
                        Surface(
                            onClick = { if (!locked) picks = picks.copyOf().also { it[i] = k } },
                            shape = RoundedCornerShape(10.dp), color = if (on) C.Accent else C.CardHi,
                            modifier = Modifier.padding(horizontal = 3.dp)
                        ) {
                            Text(lab, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), fontWeight = FontWeight.Bold,
                                color = if (on) Color(0xFF05120C) else C.Text)
                        }
                    }
                    Text(g.clubs[f.away].name, Modifier.weight(1f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.End)
                }
            }
            if (locked) Text("✅ Pronóstico guardado. Se resuelve al jugarse la jornada.", color = C.Accent, fontSize = 12.sp)
            else Button(onClick = { vm.doAction { it.setForecast(picks) } }, enabled = picks.none { it < 0 }, modifier = Modifier.padding(top = 6.dp)) { Text("Guardar pronóstico") }
            val b = g.forecastReward(fx.size, fx.size)
            Text("Premio: 3+ aciertos ${g.money(g.forecastReward(3, fx.size))} · todos ${g.money(b)}", color = C.Dim, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
private fun BetPanel(vm: GameViewModel, g: Game, today: Long) {
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🎯", fontSize = 30.sp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Apuesta de racha", fontWeight = FontWeight.Bold)
                Text("Apuesta dinero y entra 7 días seguidos: cobras el doble", color = C.Dim, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(8.dp))
        if (g.betActive()) {
            LinearProgressIndicator(progress = { g.betProgress() / 7f }, modifier = Modifier.fillMaxWidth(), color = C.Gold, trackColor = C.Line)
            Text("Día ${g.betProgress()}/7 · apostaste ${g.money(g.betStake())} → cobras ${g.money(g.betPayout())}", fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
        } else {
            if (g.betLost) Text("Perdiste la última apuesta por faltar un día.", color = C.Red, fontSize = 12.sp)
            if (g.dailyClaimable(today)) Text("Reclama primero tu premio diario para apostar.", color = C.Dim, fontSize = 12.sp)
            else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (amt in g.betOptions()) OutlinedButton(onClick = { vm.doAction { it.placeStreakBet(today, amt) } }) { Text(g.money(amt)) }
            }
        }
    }
}

// ================================================================ MUNDO: ranking y explorar

@Composable
fun RankingPanel(g: Game) {
    val all = remember(g.season, g.slotIndex) {
        g.clubs.sortedWith(compareBy<Club> { it.tier }.thenByDescending { g.teamStrength(it) })
    }
    val me = all.indexOfFirst { it.isUser } + 1
    Panel {
        Text("Tu posición: #$me de ${all.size}", fontWeight = FontWeight.Black, color = C.Accent)
        Text("Ranking por división y nivel del XI inicial", color = C.Dim, fontSize = 12.sp)
    }
    Panel {
        all.forEachIndexed { i, club ->
            val col = if (club.isUser) C.Accent else C.Text
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${i + 1}", Modifier.width(30.dp), color = C.Dim, fontSize = 13.sp)
                Jersey(club, 22.dp)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(club.name, color = col, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.sp,
                        fontWeight = if (club.isUser) FontWeight.Bold else FontWeight.Normal)
                    Text(g.divName(club.tier), color = C.Dim, fontSize = 11.sp)
                }
                Text("%.1f".format(g.teamStrength(club)), color = col, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
    }
}

@Composable
fun ExplorePanel(g: Game) {
    Text("Tu carrera se juega en un solo país. Estos son los 14 países del juego:", color = C.Dim, fontSize = 13.sp,
        modifier = Modifier.padding(vertical = 4.dp))
    for (ct in com.example.misterfc.engine.Countries.all) {
        val mine = ct.id == g.country
        Panel(color = if (mine) Color(0xFF173B2D) else C.Card) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(ct.flag, fontSize = 34.sp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(ct.name, fontWeight = FontWeight.Black)
                    Text(ct.league, color = C.Dim, fontSize = 13.sp)
                }
                if (mine) Tag("Tu liga", C.Accent, Color(0xFF05120C))
            }
            Spacer(Modifier.height(6.dp))
            Text(ct.divisions.mapIndexed { i, d -> "${i + 1}. $d" }.joinToString("  ·  "), fontSize = 12.sp, color = C.Dim)
            Text(ct.tagline, fontSize = 12.sp, color = C.Dim)
        }
    }
}

// ================================================================ PATROCINADORES Y CUERPO TÉCNICO

// ================================================================ MERCADO: filtros extra y alertas

@Composable
fun AlertsPanel(vm: GameViewModel, g: Game, now: Long, onBid: (Int) -> Unit, onOffer: (Int) -> Unit) {
    var pos by remember { mutableStateOf<com.example.misterfc.engine.Pos?>(null) }
    var minOvr by remember { mutableIntStateOf(60) }
    var maxAge by remember { mutableIntStateOf(30) }
    val matches = remember(vm.tick, now) { g.alertMatches(now) }
    LazyColumnLike {
        Panel {
            Text("Nueva alerta", fontWeight = FontWeight.Bold)
            Text("Te aviso en las noticias cuando salga en subasta un jugador así.", color = C.Dim, fontSize = 12.sp)
            Spacer(Modifier.height(6.dp))
            ChipRow(listOf<com.example.misterfc.engine.Pos?>(null) + com.example.misterfc.engine.Pos.values().toList(), pos, { it?.label ?: "Cualquiera" }) { pos = it }
            Spacer(Modifier.height(4.dp))
            ChipRow(listOf(45, 55, 60, 65, 70, 75, 80), minOvr, { "Media ≥ $it" }) { minOvr = it }
            Spacer(Modifier.height(4.dp))
            ChipRow(listOf(20, 23, 26, 30, 40), maxAge, { "≤ $it años" }) { maxAge = it }
            Button(onClick = { vm.doAction { it.addAlert(pos?.ordinal ?: -1, minOvr, maxAge) } }, modifier = Modifier.padding(top = 8.dp)) { Text("Crear alerta") }
        }
        SectionTitle("Mis alertas (${g.alerts().size}/5)")
        if (g.alerts().isEmpty()) Text("Aún no tienes alertas.", color = C.Dim)
        for (a in g.alerts()) Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("🔔 ${if (a.pos < 0) "Cualquier posición" else com.example.misterfc.engine.Pos.values()[a.pos].label} · media ≥ ${a.minOvr} · ≤ ${a.maxAge} años", Modifier.weight(1f), fontSize = 13.sp)
                TextButton(onClick = { vm.act { it.removeAlert(a.id) } }) { Text("Quitar", color = C.Red) }
            }
        }
        if (matches.isNotEmpty()) {
            SectionTitle("Coincidencias ahora (${matches.size})")
            for ((p, a) in matches.take(15)) Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RatingBadge(p.ovr, 40.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(p.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${com.example.misterfc.engine.Spots.primary(p).label} · ${p.age} años · ${if (a != null) "subasta" else "libre"}", color = C.Dim, fontSize = 12.sp)
                    }
                    if (a != null) Button(onClick = { onBid(a.id) }) { Text("Pujar") }
                    else Button(onClick = { onOffer(p.id) }) { Text("Ver") }
                }
            }
        }
    }
}

@Composable
private fun LazyColumnLike(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 8.dp), content = content)
}

@Composable
fun TransferHistoryPanel(g: Game) {
    val h = g.transferHistory()
    LazyColumnLike {
        if (h.isEmpty()) Text("Aún no has fichado ni vendido jugadores.", color = C.Dim)
        else Panel { for (t in h) Text(t, fontSize = 13.sp, modifier = Modifier.padding(vertical = 4.dp)) }
    }
}

@Composable
fun CommercialPanel(vm: GameViewModel, g: Game) {
    val c = g.userClub
    SectionTitle("Negocio del estadio")
    for (k in 0..2) {
        val lvl = g.commercialLevel(k)
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(C.CardHi), contentAlignment = Alignment.Center) {
                    Text(listOf("🥂", "🛍", "🍔")[k], fontSize = 22.sp)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("${g.commercialNames[k]} · nivel $lvl/${g.commercialMax()}", fontWeight = FontWeight.Bold)
                    Text(g.commercialInfo[k], color = C.Dim, fontSize = 12.sp)
                    val now = when (k) {
                        0 -> "Ahora: ${g.vipSeats(c)} asientos · ${g.money(g.vipIncome(c, g.attendance(c)))} por partido"
                        1 -> "Ahora: ${g.money(g.shopWeekly(c))} por semana"
                        else -> "Ahora: ${g.money(g.foodIncome(c, g.attendance(c)))} por partido"
                    }
                    Text(now, color = C.Accent, fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp))
                }
                Spacer(Modifier.width(10.dp))
                if (lvl < g.commercialMax()) Button(onClick = { vm.doAction { it.upgradeCommercial(k) } }) { Text(g.money(g.commercialCost(k))) }
                else Tag("MÁX", C.CardHi, C.Gold)
            }
        }
    }
    if (c.vipLevel > 0) Panel {
        Text("Precio VIP: ${g.vipMultOf(c)}× la entrada (€${g.vipPriceOf(c)})", fontWeight = FontWeight.Bold)
        Text("Más caro = menos palcos ocupados. Prueba y mira el ingreso por partido.", color = C.Dim, fontSize = 12.sp)
        Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = { vm.act { it.setVipMult(g.vipMultOf(c) - 1) } }) { Text("−") }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = { vm.act { it.setVipMult(g.vipMultOf(c) + 1) } }) { Text("+") }
            Spacer(Modifier.width(12.dp))
            Text("VIP: ${g.money(g.vipIncome(c, g.attendance(c)))} por partido", color = C.Accent, fontSize = 13.sp)
        }
    }
    Text("Además, cada partido que juegas paga derechos de emisión, y los patrocinadores pagan bastante más que antes.", color = C.Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
}

@Composable
fun PassesPanel(vm: GameViewModel, g: Game) {
    val c = g.userClub
    var disc by rememberSaveable { mutableIntStateOf(15) }
    SectionTitle("Abonos de temporada")
    Panel {
        if (g.passesSold(c)) {
            Text("🎟 ${c.passHolders} abonados esta temporada (${c.passDiscount}% de descuento)", fontWeight = FontWeight.Bold)
            Text("Los abonados siempre vienen al estadio. Podrás vender abonos otra vez la próxima temporada.", color = C.Dim, fontSize = 12.sp)
        } else {
            Text("Vende abonos al empezar la temporada: cobras todo de golpe y esos asientos siempre se llenan.", color = C.Dim, fontSize = 12.sp)
            Spacer(Modifier.height(6.dp))
            ChipRow(listOf(0, 10, 15, 25, 40), disc, { "$it% dto." }) { disc = it }
            val n = g.passHoldersFor(c, disc)
            Text("Abono: ${g.money(g.passPrice(c, disc))} (${g.homeGames(c)} partidos en casa) · se venderían ~$n", fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
            Text("Ingreso inmediato: ${g.money(n.toLong() * g.passPrice(c, disc))}", color = C.Accent, fontWeight = FontWeight.Bold)
            Button(onClick = { vm.doAction { it.sellPasses(disc) } }, modifier = Modifier.padding(top = 6.dp)) { Text("Vender abonos") }
        }
    }
}

// ================================================================ LOGROS

@Composable
fun AchievementsPage(vm: GameViewModel, g: Game) {
    val list = g.achList()
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🏅", fontSize = 34.sp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("${g.achUnlockedCount()} de ${list.size} logros", fontWeight = FontWeight.Black, fontSize = 18.sp)
                SmallBar(g.achUnlockedCount() / list.size.toFloat(), C.Gold, Modifier.fillMaxWidth().padding(top = 6.dp))
            }
        }
        if (g.achClaimableCount() > 0) Button(onClick = { vm.doAction { it.claimAllAchievements() } }, modifier = Modifier.padding(top = 8.dp).fillMaxWidth()) {
            Text("Reclamar ${g.achClaimableCount()} premios")
        }
    }
    val sorted = list.sortedWith(compareBy({ !(g.achDone(it.id) && !g.achClaimedFlag(it.id)) }, { g.achClaimedFlag(it.id) }, { it.id }))
    for (a in sorted) {
        val done = g.achDone(a.id); val claimed = g.achClaimedFlag(a.id)
        Panel(color = if (done && !claimed) Color(0xFF3A2C10) else C.Card) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(a.icon, fontSize = 28.sp, modifier = Modifier.width(44.dp))
                Column(Modifier.weight(1f)) {
                    Text(a.title, fontWeight = FontWeight.Bold, color = if (done) C.Text else C.Dim)
                    Text(a.desc, color = C.Dim, fontSize = 12.sp)
                    if (!done && a.target > 1) {
                        SmallBar(g.achProgress(a) / a.target.toFloat(), C.Accent, Modifier.fillMaxWidth().padding(top = 4.dp))
                        if (a.target <= 1000) Text("${g.achProgress(a)}/${a.target}", color = C.Dim, fontSize = 11.sp)
                    }
                }
                Spacer(Modifier.width(8.dp))
                when {
                    claimed -> Tag("✔ Reclamado", C.CardHi, C.Dim)
                    done -> Button(onClick = { vm.doAction { it.claimAchievement(a.id) } }) { Text(g.money(g.achReward(a))) }
                    else -> Text("🎁 ${g.money(g.achReward(a))}", color = C.Dim, fontSize = 12.sp)
                }
            }
        }
    }
}

// ================================================================ COPIA DE SEGURIDAD

@Composable
fun BackupPanel(vm: GameViewModel) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var pending by remember { mutableStateOf<android.net.Uri?>(null) }
    val exportL = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) vm.toast = if (vm.exportBackup(uri)) "✅ Copia guardada" else "No se pudo guardar la copia"
    }
    val importL = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) pending = uri
    }
    SectionTitle("Copia de seguridad")
    Panel {
        Text("Guarda tu partida en un archivo (por ejemplo en Drive o en tu teléfono) para no perderla si desinstalas la app o cambias de teléfono.", color = C.Dim, fontSize = 12.sp)
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { exportL.launch("NextLegend-copia.zip") }) { Text("Guardar copia") }
            OutlinedButton(onClick = { importL.launch(arrayOf("*/*")) }) { Text("Restaurar copia") }
        }
    }
    pending?.let { uri ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("Restaurar copia") },
            text = { Text("Se reemplazará tu partida actual por la de la copia. ¿Continuar?") },
            confirmButton = { TextButton(onClick = { val err = vm.importBackup(uri); vm.toast = err ?: "✅ Partida restaurada"; pending = null }) { Text("Restaurar") } },
            dismissButton = { TextButton(onClick = { pending = null }) { Text("Cancelar") } }
        )
    }
}

// ================================================================ TORNEOS ESPECIALES

@Composable
fun TournamentPanel(vm: GameViewModel, g: Game) {
    val today = vm.today()
    val t = g.tournament()
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("⚡", fontSize = 32.sp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Torneos especiales", fontWeight = FontWeight.Bold)
                Text("Eliminatoria de 8 equipos aparte de la liga: cuartos, semifinal y final", color = C.Dim, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(8.dp))
        if (t != null && t.round < 3) {
            Text(t.name, fontWeight = FontWeight.Black)
            Text("Siguiente: ${g.tournRoundName(t.round)} · premio si ganas ${g.money(g.tournPrize(t.level, t.round))}", color = C.Dim, fontSize = 13.sp)
            val me = g.userClub.id
            val opp = t.current.chunked(2).firstOrNull { me in it }?.firstOrNull { it != me }
            if (opp != null) Text("Rival: ${g.clubs[opp].name}", fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
            Spacer(Modifier.height(6.dp))
            Bracket(g, t)
            Button(onClick = { vm.playTournamentRound() }, modifier = Modifier.padding(top = 8.dp).fillMaxWidth().height(48.dp)) {
                Text("Jugar ${g.tournRoundName(t.round).lowercase()}", fontWeight = FontWeight.Bold)
            }
        } else {
            if (t != null) {
                val champ = g.clubs[t.champion]
                Text(if (t.champion == g.userClub.id) "🏆 ¡Campeón de ${t.name}! Premios: ${g.money(t.won)}" else "${t.name} terminó. Campeón: ${champ.name}. Ganaste ${g.money(t.won)} en premios.",
                    fontSize = 13.sp, color = if (t.champion == g.userClub.id) C.Gold else C.Dim)
                Spacer(Modifier.height(6.dp))
            }
            if (g.tournCanStart(today)) {
                Text("Elige nivel (inscripción · premio al campeón):", color = C.Dim, fontSize = 12.sp)
                for (lv in 0..2) {
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(listOf("🥉 Bronce", "🥈 Plata", "🥇 Oro")[lv], fontWeight = FontWeight.SemiBold)
                            Text("${g.money(g.tournFee(lv))} · hasta ${g.money(g.tournPrize(lv, 0) + g.tournPrize(lv, 1) + g.tournPrize(lv, 2))}", color = C.Dim, fontSize = 12.sp)
                        }
                        Button(onClick = { vm.doAction { it.startTournament(lv, today) } }) { Text("Jugar") }
                    }
                }
                Text("Bronce: rivales de tu nivel o más flojos. Plata: rivales algo mejores. Oro: los más duros.", color = C.Dim, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
            } else Text("Hoy ya jugaste un torneo. Vuelve mañana.", color = C.Dim, fontSize = 13.sp)
        }
        if (g.tournTitles > 0) Text("Torneos ganados: ${g.tournTitles}", color = C.Gold, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun Bracket(g: Game, t: com.example.misterfc.engine.Tournament) {
    val me = g.userClub.id
    Column {
        for (pair in t.current.chunked(2)) {
            Row(Modifier.fillMaxWidth().padding(vertical = 1.dp)) {
                for ((i, id) in pair.withIndex()) {
                    Text(g.clubs[id].name, Modifier.weight(1f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = if (id == me) C.Accent else C.Text, fontWeight = if (id == me) FontWeight.Bold else FontWeight.Normal)
                    if (i == 0) Text("vs", color = C.Dim, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 6.dp))
                }
            }
        }
    }
}

// ================================================================ SONIDO

@Composable
fun SoundPanel() {
    var sfx by remember { mutableStateOf(Sound.sfxOn) }
    var mus by remember { mutableStateOf(Sound.musicOn) }
    SectionTitle("Sonido")
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🔊 Efectos (goles, premios, pitido)", Modifier.weight(1f))
            Switch(checked = sfx, onCheckedChange = { sfx = it; Sound.setSfx(it); if (it) Sound.play(Sound.Fx.COIN) })
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🎵 Música de fondo", Modifier.weight(1f))
            Switch(checked = mus, onCheckedChange = { mus = it; Sound.setMusic(it) })
        }
    }
}

// ================================================================ SELECCIONES

@Composable
fun NationsPanel(g: Game) {
    val cups = g.nationsCups().reversed()
    val mine = com.example.misterfc.engine.Countries.get(g.country)
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🌍", fontSize = 34.sp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Copas de selecciones", fontWeight = FontWeight.Black, fontSize = 17.sp)
                Text("Cada fin de temporada se juega la Copa de Naciones (6 selecciones); cada 4 temporadas, el Mundial Legend (12 selecciones, con cuartos de final). Cada torneo da Bota de Oro, mejor jugador, mejor portero y mejor joven. Se convoca a los mejores de cada país de todas las divisiones; tú eliges los de tu país en Más → Seleccionador.", color = C.Dim, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(6.dp))
        val worldNext = g.nextNationsIsWorld()
        Text("Próxima: ${if (worldNext) "🏆 Mundial Legend + Copa de Naciones" else "Copa de Naciones"} · al terminar la temporada ${g.season}", fontSize = 13.sp, color = C.Accent)
        if (mine != null) Text("Tu club: ${mine.flag} ${mine.name}", fontSize = 13.sp, color = C.Dim)
        com.example.misterfc.engine.Countries.get(g.natCountry())?.let { Text("Diriges la selección: ${it.flag} ${it.name}", fontSize = 13.sp, color = C.Accent) }
    }
    if (cups.isEmpty()) { Text("Aún no se ha jugado ninguna copa. ¡Termina la temporada!", color = C.Dim, modifier = Modifier.padding(8.dp)); return }
    val c0 = g.userClub
    for (cup in cups) {
        val champ = com.example.misterfc.engine.Countries.get(cup.champion)
        val run = com.example.misterfc.engine.Countries.get(cup.runnerUp)
        Panel {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${if (cup.kind == 1) "🏆" else "🌍"} ${cup.title} · T${cup.season}", fontWeight = FontWeight.Black)
                Tag(cup.userNationFinish, if (cup.userNationFinish == "Campeón") C.Gold else C.CardHi, if (cup.userNationFinish == "Campeón") C.Bg else C.Dim)
            }
            Text("Campeón: ${champ?.flag} ${champ?.name} · Subcampeón: ${run?.flag} ${run?.name}", fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
            if (cup.myNames.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text("🎖 Convocados de ${c0.name}: ${cup.myNames.joinToString(", ")}", fontSize = 13.sp)
                if (cup.bonus > 0) Text("Premio de cesión: +${g.money(cup.bonus)}", color = C.Accent, fontSize = 12.sp)
            } else Text("Ningún jugador de tu club fue convocado.", color = C.Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
            var open by rememberSaveable(cup.season, cup.kind) { mutableStateOf(false) }
            TextButton(onClick = { open = !open }) { Text(if (open) "Ocultar detalle" else "Ver resultados") }
            if (open) {
                for (t in cup.tables) Text(t, fontSize = 12.sp, color = C.Dim, modifier = Modifier.padding(vertical = 2.dp))
                Spacer(Modifier.height(4.dp))
                for (l in cup.lines) Text(l, fontSize = 12.sp, modifier = Modifier.padding(vertical = 2.dp))
                cup.awards?.let { aw -> if (aw.isNotEmpty()) { Spacer(Modifier.height(6.dp)); Text("Premios del torneo", fontWeight = FontWeight.Bold, fontSize = 13.sp); for (e in aw) AwardRow(e) } }
                if (cup.scorers.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp)); Text("Goleadores", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    for (s in cup.scorers) Text("⚽ $s", fontSize = 12.sp)
                }
            }
        }
    }
}


@Composable
fun IntlPanel(g: Game) {
    val cups = g.intlCups().reversed()
    val proj = g.intlProjected()
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TrophyArt(if (g.worldProjected()) 9 else if (proj == 0) 6 else 7, 64.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Copas internacionales de clubes", fontWeight = FontWeight.Black, fontSize = 17.sp)
                Text("Cada fin de temporada se juegan tres copas con clubes de otros países: la Élite (los 4 mejores de la 1ª división), el Desafío (equipos de 2ª a 4ª y tú si no entras en la Élite) y la 🌍 Copa Mundial de Campeones, para los campeones de liga de los 14 países.", color = C.Dim, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            if (g.userClub.tier == 1 && proj == 0) "Con la tabla de hoy jugarías la 🔷 Copa Élite Legend."
            else "Con la tabla de hoy jugarías la 🟢 Copa Desafío Legend" + (if (g.userClub.tier == 1) " (termina entre los 4 primeros para la Élite)." else "."),
            fontSize = 13.sp, color = C.Accent
        )
        Text("Premios: ${if (proj == 0) "hasta 20 veces" else "hasta 10 veces"} la base de tu división para el campeón, más dinero por cada victoria y ronda alcanzada.", color = C.Dim, fontSize = 12.sp)
        Spacer(Modifier.height(8.dp))
        Text(
            if (g.worldProjected()) "🌍 Con la tabla de hoy eres campeón de liga: jugarías la Copa Mundial de Campeones."
            else "🌍 Copa Mundial de Campeones: entras como campeón de tu liga o ganando la Élite o el Desafío. Octavos con sorteo, cuartos, semifinal y final; el campeón cobra 33 veces la base.",
            fontSize = 13.sp, color = if (g.worldProjected()) C.Gold else C.Dim
        )
        Text("Los partidos se simulan solos al terminar la temporada; aquí ves todos los resultados.", color = C.Dim, fontSize = 12.sp)
    }
    if (cups.isEmpty()) { Text("Aún no se ha jugado ninguna copa internacional. ¡Termina la temporada!", color = C.Dim, modifier = Modifier.padding(8.dp)); return }
    for (cup in cups) Panel {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("${when (cup.kind) { 0 -> "🔷"; 1 -> "🟢"; else -> "🌍" }} ${cup.title} · T${cup.season}", fontWeight = FontWeight.Black)
            Tag(cup.userFinish, if (cup.userFinish == "Campeón") C.Gold else C.CardHi, if (cup.userFinish == "Campeón") C.Bg else C.Dim)
        }
        Text("Campeón: ${cup.champion}", fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
        Text("Subcampeón: ${cup.runnerUp}", fontSize = 13.sp)
        if (cup.userIn) Text("Tu club: ${cup.userFinish} · ${cup.userMatches} partidos · premio +${g.money(cup.prize)}", color = C.Accent, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
        var open by rememberSaveable(cup.season, cup.kind, "i") { mutableStateOf(false) }
        TextButton(onClick = { open = !open }) { Text(if (open) "Ocultar detalle" else if (cup.kind == 2) "Ver cruces y resultados" else "Ver grupos y resultados") }
        if (open) {
            if (cup.kind == 2) { Text("Sorteo de octavos", fontWeight = FontWeight.Bold, fontSize = 13.sp); for (p in cup.teams) Text(p.replace("|", "  vs  "), fontSize = 12.sp, color = C.Dim, modifier = Modifier.padding(vertical = 1.dp)); Spacer(Modifier.height(4.dp)) }
            else for (t in cup.tables) Text(t, fontSize = 12.sp, color = C.Dim, modifier = Modifier.padding(vertical = 2.dp))
            Spacer(Modifier.height(4.dp))
            for (l in cup.lines) Text(l, fontSize = 12.sp, modifier = Modifier.padding(vertical = 2.dp))
            if (cup.scorers.isNotEmpty()) {
                Spacer(Modifier.height(6.dp)); Text("Goleadores", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                for (s in cup.scorers) Text("⚽ $s", fontSize = 12.sp)
            }
        }
    }
}
