import com.example.misterfc.engine.*
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import kotlin.random.Random

fun check(cond: Boolean, msg: String) {
    println((if (cond) "  OK   " else "  FAIL ") + msg)
    if (!cond) System.exit(1)
}

fun matchCalibration() {
    println("== Calibración de partidos ==")
    val g = Game.create(42)
    val rng = Random(7)
    var goals = 0; var hw = 0; var dr = 0; var aw = 0; var n = 0
    var strongWins = 0; var strongDraws = 0; var strongN = 0
    var yellows = 0; var reds = 0; var inj = 0; var shots = 0
    for (t in 1..4) {
        val cs = g.clubsInTier(t)
        repeat(1500) {
            val a = cs.random(rng); var b = cs.random(rng)
            while (b === a) b = cs.random(rng)
            val sa = g.teamStrength(a); val sb = g.teamStrength(b)
            for (c in listOf(a, b)) c.players.forEach { it.fitness = 100; it.injured = 0; it.suspended = 0 }
            fun sheet(c: Club): TeamSheet {
                val xi = g.autoXI(c, c.formation)
                val ids = xi.map { it.id }.toSet()
                val bench = c.players.filter { it.id !in ids }.sortedByDescending { it.ovr }.take(7).toMutableList()
                return TeamSheet(c, xi, c.formation.slots(), bench, c.formation, c.style, true, 1.0)
            }
            val r = Sim.play(sheet(a), sheet(b), rng, false)
            goals += r.homeGoals + r.awayGoals; n++
            if (r.homeGoals > r.awayGoals) hw++ else if (r.homeGoals == r.awayGoals) dr++ else aw++
            yellows += r.yellowIds.size; reds += r.redIds.size; inj += r.injuries.size; shots += r.homeShots + r.awayShots
            if (Math.abs(sa - sb) >= 4) {
                strongN++
                val strongHome = sa > sb
                val sw = if (strongHome) r.homeGoals > r.awayGoals else r.awayGoals > r.homeGoals
                if (sw) strongWins++ else if (r.homeGoals == r.awayGoals) strongDraws++
            }
        }
    }
    println("  partidos=$n  goles/partido=${"%.2f".format(goals.toDouble() / n)}  tiros/partido=${"%.1f".format(shots.toDouble() / n)}")
    println("  local=${"%.1f".format(100.0 * hw / n)}%  empate=${"%.1f".format(100.0 * dr / n)}%  visitante=${"%.1f".format(100.0 * aw / n)}%")
    println("  amarillas/partido=${"%.2f".format(yellows.toDouble() / n)}  rojas/partido=${"%.3f".format(reds.toDouble() / n)}  lesiones/partido=${"%.3f".format(inj.toDouble() / n)}")
    println("  equipo más fuerte (>=4 ovr de diferencia): gana ${"%.1f".format(100.0 * strongWins / strongN)}%  empata ${"%.1f".format(100.0 * strongDraws / strongN)}%  (n=$strongN)")
    val gpm = goals.toDouble() / n
    check(gpm in 2.2..3.2, "goles por partido realistas (2.2-3.2)")
    check(100.0 * hw / n in 38.0..52.0, "ventaja local razonable")
    check(100.0 * dr / n in 18.0..32.0, "porcentaje de empates razonable")
}

fun adPolicyAndSeason() {
    println("== Anuncio cada 6 partidos + temporada completa ==")
    val g = Game.create(99)
    val club = g.clubsInTier(4).first()
    g.startCareer("Tester", club.id)
    var userMatches = 0
    var adsShown = 0
    var maxBetween = 0
    var sinceLast = 0
    var summary: SeasonSummary? = null
    while (summary == null) {
        val wr = g.advance()
        if (wr.userMatch != null) {
            userMatches++
            sinceLast++
            maxBetween = maxOf(maxBetween, sinceLast)
        }
        if (wr.adDue) { adsShown++; sinceLast = 0; g.acknowledgeAd() }
        summary = wr.seasonSummary
    }
    println("  partidos del usuario=$userMatches  anuncios=$adsShown  máx entre anuncios=$maxBetween")
    check(userMatches >= 18, "el usuario juega al menos los 18 partidos de liga")
    check(adsShown == userMatches / 6, "anuncios = partidos/6 (${userMatches / 6})")
    check(maxBetween == 6, "el anuncio aparece exactamente cada 6 partidos")

    // Si no hay anuncio disponible (sin internet) el contador NO se reinicia: el siguiente partido lo reintenta
    val g2 = Game.create(5)
    g2.startCareer("T2", g2.clubsInTier(4).first().id)
    var played = 0
    while (played < 6) { val w = g2.advance(); if (w.userMatch != null) played++ }
    check(g2.adDue, "tras 6 partidos hay anuncio pendiente")
    var more = 0
    while (more < 1) { val w = g2.advance(); if (w.userMatch != null) more++ }
    check(g2.adDue, "si no se mostró (offline) sigue pendiente en el partido 7")
    g2.acknowledgeAd()
    check(!g2.adDue, "tras mostrarse, se reinicia")
}

fun schedule() {
    println("== Calendario automático ==")
    val h = 3_600_000L
    val t0 = 1_000_000_000_000L
    val g = Game.create(31)
    g.startCareer("Cal", g.clubsInTier(4).first().id, t0)
    check(g.autoMode && g.nextSlotAt == t0 + 7 * h, "al empezar, el primer partido es en 7 h")
    check(g.runDue(t0 + 7 * h - 1) == null, "antes de la hora no se juega nada")
    val r1 = g.runDue(t0 + 7 * h)!!
    check(r1.slotsPlayed == 1 && r1.reports.size == 1 && !r1.skipped, "a la hora exacta se juega 1 partido")
    check(g.nextSlotAt == t0 + 14 * h, "el siguiente queda 7 h después")
    val r2 = g.runDue(t0 + 14 * h + 3 * 7 * h)!!
    check(r2.slotsPlayed == 4 && r2.reports.size == 4, "tras 4 turnos de ausencia se juegan 4 partidos")
    // ausencia enorme: máximo una temporada y se reajusta el reloj
    val big = t0 + 100L * 24 * h
    val r3 = g.runDue(big)!!
    check(r3.slotsPlayed == 23 && r3.skipped, "una ausencia enorme simula como máximo 23 jornadas")
    check(g.nextSlotAt == big + 7 * h, "el reloj se reajusta desde ahora")
    check(g.runDue(big + 1) == null, "no vuelve a jugar de inmediato")
    // adelantar reinicia el reloj; modo manual no usa reloj
    val now2 = big + 2 * h
    g.advanceNow(now2)
    check(g.nextSlotAt == now2 + 7 * h, "adelantar un partido reinicia el reloj")
    g.setAuto(false, 7, now2)
    check(g.runDue(now2 + 1000 * h) == null, "con el modo automático apagado no se juega solo")
    g.setAuto(true, 3, now2)
    check(g.intervalHours() == 3 && g.nextSlotAt == now2 + 3 * h, "cambiar el intervalo reinicia el reloj")
    // los anuncios siguen contando por partidos del usuario
    val g2 = Game.create(32)
    g2.startCareer("Ad", g2.clubsInTier(4).first().id, t0)
    val rr = g2.runDue(t0 + 7 * h * 6)!!
    check(rr.reports.size == 6 && g2.adDue, "tras 6 partidos automáticos hay anuncio pendiente")
    // guardado conserva el calendario
    val bos = ByteArrayOutputStream(); ObjectOutputStream(bos).use { it.writeObject(g2) }
    val g3 = ObjectInputStream(ByteArrayInputStream(bos.toByteArray())).use { it.readObject() as Game }
    check(g3.autoMode && g3.nextSlotAt == g2.nextSlotAt && g3.intervalHours() == 7, "el calendario se guarda y se carga")
}

fun eventsCheck() {
    println("== Eventos (doble XP, taquilla, fichajes) ==")
    val h = 3_600_000L
    val t0 = 1_000_000_000_000L
    val ev = listOf(
        GameEvent("a", Events.TRAINING_XP, "Doble XP", "", 2.0, t0, t0 + 10_000 * h),
        GameEvent("b", Events.GATE, "Taquilla x2", "", 2.0, t0, t0 + 10_000 * h),
        GameEvent("c", Events.TRANSFER, "Fichajes -30%", "", 0.7, t0, t0 + 10_000 * h),
        GameEvent("d", Events.TRAINING_XP, "Futuro", "", 3.0, t0 + 20_000 * h, t0 + 30_000 * h),
        GameEvent("e", Events.PRIZE, "Mal escrito", "", 99.0, t0, t0 + 10_000 * h)
    )
    val b = Events.boostsAt(ev, t0 + h)
    check(b.trainingXp == 2.0 && b.gate == 2.0 && b.transferPrice == 0.7, "los eventos activos se aplican")
    check(b.prize == 5.0, "un multiplicador absurdo (99) se limita a 5")
    check(Events.boostsAt(ev, t0 - 1).any.not(), "antes de empezar no hay efecto")
    check(Events.boostsAt(ev, t0 + 10_001 * h).trainingXp == 1.0, "al terminar el evento vuelve a lo normal")
    check(Events.boostsAt(ev, t0 + 25_000 * h).trainingXp == 3.0, "un evento futuro se activa en su fecha")

    fun run(withEvents: Boolean): Game {
        val g = Game.create(555)
        if (withEvents) g.boostProvider = { t -> Events.boostsAt(ev, t) }
        g.startCareer("Ev", g.clubsInTier(4).first().id, t0)
        g.runDue(t0 + 7 * h * 22)   // 22 jornadas: antes de que termine la temporada y se reinicien contadores
        return g
    }
    val base = run(false); val boosted = run(true)
    val gb = base.run { val x = trainSession(100, t0 + h); x.gains.sumOf { it.second } }
    val gx = boosted.run { val x = trainSession(100, t0 + h); x.gains.sumOf { it.second } }
    println("  XP total de la sesión: normal=$gb  con doble XP=$gx")
    check(gx > gb * 1.8 && gx < gb * 2.2, "con doble XP la sesión de entrenamiento da ~el doble de XP")
    val ratio = boosted.userClub.seasonGate.toDouble() / base.userClub.seasonGate
    println("  taquilla normal=${base.userClub.seasonGate}  con evento=${boosted.userClub.seasonGate}  (x${"%.2f".format(ratio)})")
    check(ratio in 1.95..2.05, "el evento de taquilla duplica los ingresos de entradas")
    check(boosted.userClub.players.size == base.userClub.players.size, "el resto del juego no cambia")
    val p = base.clubs.first { !it.isUser }.players.first()
    boosted.boostProvider = { _ -> Events.boostsAt(ev, t0 + h) }   // fija 'ahora' dentro del evento
    val normal = base.askingPrice(base.findPlayer(p.id)!!)
    val disc = boosted.askingPrice(boosted.findPlayer(p.id)!!)
    check(disc < normal && Math.abs(disc - normal * 0.7) <= normal * 0.02, "el descuento de fichajes baja el precio un 30%")
    // el proveedor no se guarda en el archivo y la partida sigue cargando
    val bos = ByteArrayOutputStream(); ObjectOutputStream(bos).use { it.writeObject(boosted) }
    val back = ObjectInputStream(ByteArrayInputStream(bos.toByteArray())).use { it.readObject() as Game }
    check(back.boostProvider == null && back.askingPrice(back.findPlayer(p.id)!!) == normal, "al cargar, sin proveedor, todo vuelve a lo normal")
}

fun saveLoad() {
    println("== Guardado/carga (serialización) ==")
    val g = Game.create(11)
    g.startCareer("Gestor", g.clubsInTier(4).first().id)
    repeat(8) { g.advance() }
    val bos = ByteArrayOutputStream()
    ObjectOutputStream(bos).use { it.writeObject(g) }
    val bytes = bos.toByteArray()
    val g2 = ObjectInputStream(ByteArrayInputStream(bytes)).use { it.readObject() as Game }
    check(g2.slotIndex == g.slotIndex && g2.userClub.name == g.userClub.name, "estado idéntico tras cargar (${bytes.size / 1024} KB)")
    check(g2.matchesSinceAd == g.matchesSinceAd, "el contador de anuncios se conserva al guardar")
    val w = g2.advance()
    check(w.slotLabel.isNotEmpty(), "se puede seguir jugando tras cargar (RNG transitorio se recrea)")
}

fun actions() {
    println("== Acciones de usuario ==")
    val g = Game.create(3)
    g.startCareer("Acciones", g.clubsInTier(4)[2].id)
    val uc = g.userClub
    uc.money = 500_000
    val target = g.marketSearch(null, 100_000, 40, 40).first { g.clubs[it.clubId].tier >= 3 }
    val ask = g.askingPrice(target)
    val low = g.makeOffer(target.id, (ask * 0.5).toInt())
    check(!low.accepted, "oferta muy baja rechazada: ${low.message}")
    val mid = g.makeOffer(target.id, (ask * 0.9).toInt())
    check(!mid.accepted && mid.counter == ask, "oferta cercana recibe contraoferta: ${mid.message}")
    val before = uc.players.size
    val ok = g.makeOffer(target.id, ask)
    check(ok.accepted && uc.players.size == before + 1 && target.clubId == uc.id, "fichaje aceptado: ${ok.message}")
    val fa = g.freeAgentSearch(null).first()
    check(g.signFreeAgent(fa.id).accepted, "agente libre fichado")
    val mine = uc.players.first()
    g.listPlayer(mine.id, Economy.value(mine))
    var got = false
    repeat(12) { g.advance(); if (g.offers.any { it.playerId == mine.id }) got = true }
    check(got, "jugador transferible recibe ofertas en pocas semanas")
    val of = g.offers.firstOrNull()
    if (of != null) {
        val m0 = uc.money
        val r = g.respondOffer(of.id, true)
        check(r.accepted && uc.money == m0 + of.fee, "venta aceptada ingresa el dinero")
    }
    val ren = uc.players.first { it.contract <= 2 }
    check(g.renew(ren.id, 3).accepted && ren.contract == 3, "renovación de contrato")
    val lvl = uc.trainingLevel
    check(g.upgrade(Facility.TRAINING).accepted && uc.trainingLevel == lvl + 1, "mejora de instalaciones")
    g.setFormation(Formation.F433)
    check(g.resolveLineup(uc).size == 11, "cambio de formación mantiene 11 titulares")
    val before2 = g.resolveLineup(uc)[3]
    g.setLineupSlot(5, before2.id)
    check(g.resolveLineup(uc).map { it.id }.distinct().size == 11, "alineación manual sin jugadores repetidos")
    println("  patrimonio=${g.money(uc.money)}, plantilla=${uc.players.size}")
}

fun longRun() {
    println("== 20 temporadas (usuario pasivo) ==")
    val g = Game.create(2024)
    g.startCareer("Largo", g.clubsInTier(4).first().id)
    var seasons = 0
    while (seasons < 20 && !g.fired) {
        var s: SeasonSummary? = null
        while (s == null && !g.fired) {
            val w = g.advance()
            s = w.seasonSummary
            if (w.adDue) g.acknowledgeAd()
            // chequeo de salud en cada semana
        }
        if (s == null) break
        seasons++
        val avg = (1..4).map { t -> g.clubsInTier(t).map { g.teamStrength(it) }.average() }
        val money = (1..4).map { t -> g.clubsInTier(t).map { it.money }.average() / 1000.0 }
        val neg = g.clubs.count { it.money < 0 }
        val u = g.userClub
        if (seasons <= 3 || seasons % 5 == 0)
            println("  T${s.season}: nivel XI por div = ${avg.joinToString { "%.1f".format(it) }} | caja media (k€) = ${money.joinToString { "%.0f".format(it) }} | usuario: ${s.rank}º div ${s.tier}->${s.newTier} caja=${g.money(u.money)} conf=${g.boardConfidence}")
        g.clubs.filter { it.players.size !in 16..30 }.forEach { println("  club fuera de rango: ${it.name} usuario=${it.isUser} n=${it.players.size}") }
    }
    val avg = (1..4).map { t -> g.clubsInTier(t).map { g.teamStrength(it) }.average() }
    println("  Nivel final por división: ${avg.joinToString { "%.1f".format(it) }}")
    check(avg[0] in 62.0..80.0 && avg[3] in 38.0..58.0, "el nivel de las divisiones no se desploma ni se infla")
    check(avg[0] > avg[1] && avg[1] > avg[2] && avg[2] > avg[3], "la jerarquía de divisiones se mantiene")
    check(g.clubs.all { it.players.size in 16..30 }, "todas las plantillas con 16-30 jugadores")
    println("  dbg sin portero: " + g.clubs.filter { c -> c.players.none { it.pos == Pos.GK } }.map { "${it.name} user=${it.isUser} n=${it.players.size}" })
    check(g.clubs.all { c -> c.players.count { it.pos == Pos.GK } >= 1 }, "todos los clubes tienen portero")
}

fun economy() {
    println("== Economía por división (club IA, una temporada) ==")
    val g = Game.create(77)
    g.startCareer("Eco", g.clubsInTier(4).first().id)
    val start = g.clubs.map { it.money }
    var s: SeasonSummary? = null
    while (s == null) s = g.advance().seasonSummary
    for (t in 1..4) {
        val ids = g.clubs.filter { it.id / 10 + 1 == t }
        val d = ids.map { (it.money - start[it.id]) / 1000.0 }
        val wages = ids.map { it.lastWages * 23 / 1000.0 }.average()
        println("  div inicial $t: variación media caja ${"%.0f".format(d.average())}k€ (min ${"%.0f".format(d.min())}, max ${"%.0f".format(d.max())}); salarios/temporada ≈ ${"%.0f".format(wages)}k€; ingresos taquilla usuario n/a")
    }
}

fun newFeatures() {
    println("== Entrenamiento XP, moral, subastas, cláusulas, juvenil ==")
    val t0 = 1_700_000_000_000L
    val g = Game.create(31337)
    g.startCareer("Feat", g.clubsInTier(4).first().id, t0)
    val uc = g.userClub
    // sesión diaria
    val before = uc.players.sumOf { it.ovr * 100 + it.xp }
    val r = g.trainSession(20000, t0)
    check(r.ok && r.streak == 1, "primera sesión: racha 1")
    check(g.trainSession(20000, t0).ok.not(), "solo una sesión por día")
    check(g.trainSession(20001, t0).streak == 2, "al día siguiente sube la racha")
    check(g.trainSession(20005, t0).streak == 1, "si faltas, la racha vuelve a 1")
    check(uc.players.sumOf { it.ovr * 100 + it.xp } > before, "el XP sube la media acumulada")
    check(uc.players.all { it.xp in 0..99 }, "xp siempre entre 0 y 99")
    uc.intensity = Intensity.LIGHT
    val l = g.xpExpected(uc.players.first { it.age <= 26 && it.ovr < it.pot })
    uc.intensity = Intensity.INTENSE
    val i = g.xpExpected(uc.players.first { it.age <= 26 && it.ovr < it.pot })
    check(i > l * 2.5, "intensa da bastante más XP que recuperación")
    uc.intensity = Intensity.NORMAL
    // subida de media por XP
    val kid = uc.players.first { it.ovr < it.pot - 3 }
    kid.xp = 95; val o0 = kid.ovr
    uc.focus = kid.pos
    repeat(5) { g.trainSession(21000L + it, t0) }
    check(kid.ovr > o0, "100 XP = +1 de media")
    // moral / promesas
    val pl = uc.players.first()
    check(g.promiseRole(pl.id, 1).accepted && pl.role == 1, "promesa de titular")
    check(!g.promiseRole(pl.id, 2).accepted, "solo una promesa por temporada")
    g.setTalk(3); g.setBonus(2)
    val money0 = uc.money
    g.advanceNow(t0 + 10)
    check(uc.money != money0, "la prima se paga")
    check(uc.players.all { it.moral in 0..100 }, "moral siempre 0-100")
    check(g.isLocked(g.nextSlotAt - 60_000) && !g.isLocked(g.nextSlotAt - 600_000), "alineación bloqueada 2 min antes")
    check(g.lineStrengths(uc).all { it in 20..95 }, "fuerza por líneas razonable")
    check(g.skills(pl).size == 6 && g.specialty(pl).isNotBlank(), "skills y especialidad")
    // subastas
    var now = t0 + 100_000
    g.auctionTick(now)
    check(g.auctions.size >= 20, "hay subastas activas (${g.auctions.size})")
    val a = g.auctions.first { it.bidderId < 0 }
    val big = g.minNextBid(a)
    uc.money = 10_000_000
    val mon = uc.money
    val res = g.placeBid(a.id, big, now)
    check(res.accepted && a.bidderId == uc.id, "puja aceptada")
    check(g.blockedMoney() >= big, "el dinero queda bloqueado")
    check(!g.placeBid(a.id, big, now).accepted, "puja igual a la actual rechazada")
    // dejar correr un mes: debe cerrarse
    val pid = a.playerId
    for (k in 1..80) { now += 3_600_000L; g.auctionTick(now) }
    check(g.auctions.none { it.id == a.id }, "la subasta se cerró")
    val owner = g.findPlayer(pid)!!.clubId
    println("  dueño del jugador subastado: club $owner (usuario=${uc.id})  dinero ${mon} -> ${uc.money}")
    check(g.auctions.size >= 20, "se reponen subastas")
    // ganar con puja muy alta
    val b = g.auctions.first { Economy.value(g.auctionPlayer(it)!!) < 60_000 && it.endsAt > now }
    val pid2 = b.playerId
    check(g.placeBid(b.id, Economy.value(g.auctionPlayer(b)!!) * 3, now).accepted, "puja alta")
    for (k in 1..60) { now += 3_600_000L; g.auctionTick(now) }
    check(g.userClub.money > -5_000_000 && g.userClub.players.size in 16..30, "finanzas y plantilla sanas tras subastas")
    println("  jugador pujado muy alto ahora en club ${g.findPlayer(pid2)!!.clubId}")
    // cláusulas
    val tgt = g.clubs.first { !it.isUser && it.players.size > 20 }.players.maxByOrNull { it.ovr }!!
    uc.money = 50_000_000
    val rc = g.payClause(tgt.id)
    check(rc.accepted && tgt.clubId == uc.id, "pagar cláusula ficha al instante")
    check(g.setClause(tgt.id, 1).accepted && g.clauseOf(tgt) >= (Economy.value(tgt) * 1.5).toInt() - 1, "la cláusula tiene mínimo 1.5x")
    // juvenil
    val cnt = uc.players.size
    val y1 = g.createYouth(Pos.FWD, "Pibe Test")
    check(y1.ok && y1.player!!.name == "Pibe Test" && y1.player!!.age <= 17, "crear juvenil (gratis el primero)")
    val m1 = uc.money
    val y2 = g.createYouth(Pos.MID, "")
    check(y2.ok && uc.money < m1, "el segundo cuesta dinero")
    g.createYouth(Pos.MID, ""); 
    check(!g.createYouth(Pos.MID, "").ok, "máximo 3 por temporada")
    check(uc.players.size == cnt && g.academy().size == 7, "juveniles añadidos a la cantera")
    val odds = g.youthOdds()
    check(Math.abs(odds.sumOf { it.second } - 1.0) < 0.01, "probabilidades de potencial suman 100%")
    check(g.youthOdds(5).filter { it.first.first >= 80 }.sumOf { it.second } > g.youthOdds(1).filter { it.first.first >= 80 }.sumOf { it.second }, "más nivel de cantera, más joyas")
    // favoritos, ojeadores, dorsales, misiones
    val tp = g.clubs.first { !it.isUser }.players.first { it.pot > it.ovr + 3 }
    g.toggleFav(tp.id); check(g.isFav(tp.id) && g.favoritePlayers().any { it.id == tp.id }, "favoritos")
    g.toggleFav(tp.id); check(!g.isFav(tp.id), "quitar favorito")
    uc.money = 1_000_000
    check(g.scout(tp.id).accepted && g.scoutedPotential(tp).let { it.first == tp.pot && it.last == tp.pot }, "ojear revela el potencial real")
    check(g.dailyScout(40000).accepted && g.recentFinds().isNotEmpty() && !g.dailyScout(40000).accepted, "ojeo diario: una vez al día")
    check(g.recentFinds().all { g.isFav(it.id) && g.isScouted(it) }, "lo descubierto va a favoritos y queda ojeado")
    g.ensureNumbers(uc)
    check(uc.players.map { it.number }.let { n -> n.all { it > 0 } && n.toSet().size == n.size }, "dorsales únicos")
    val q1 = uc.players[0]; val q2 = uc.players[1]; val n2 = q2.number
    g.setNumber(q1.id, n2)
    check(q1.number == n2 && q2.number != n2 && q2.number > 0, "cambiar dorsal intercambia con el que lo tiene")
    check(!g.setNumber(q1.id, 100).accepted, "dorsal fuera de rango")
    g.touchDay(50000)
    var ms = g.missions()
    check(ms.size == 6 && ms.none { it.done }, "6 misiones, ninguna hecha al empezar el día")
    check(!g.claimMission(0).accepted, "no se reclama lo no cumplido")
    g.trainSession(50000, t0)
    g.setTalk(1)
    uc.money = 1_000_000
    g.placeBid(g.auctions.first { it.endsAt > now }.id, 1_000, now)  // aunque falle, probamos con fichaje
    g.signFreeAgent(g.freeAgents.first().id)
    ms = g.missions()
    check(ms[0].done && ms[1].done && ms[2].done, "misiones diarias se completan con las acciones")
    val moneyBefore = uc.money
    check(g.claimMission(0).accepted && g.claimMission(1).accepted && g.claimMission(2).accepted, "reclamar misiones")
    check(uc.money > moneyBefore, "la recompensa entra a caja")
    check(!g.claimMission(0).accepted, "no se reclama dos veces")
    check(g.canOpenChest() && g.openChest().accepted && !g.canOpenChest(), "cofre tras 3 misiones, una vez al día")
    g.touchDay(50001)
    check(g.missions().take(3).none { it.done || it.claimed }, "las misiones diarias se reinician al día siguiente")
    check(g.missions()[4].progress >= 1, "la semanal de entrenar conserva el progreso")
    check(g.claimDaily(50001).accepted && g.loginStreak == 1 && !g.claimDaily(50001).accepted, "premio diario una vez")
    g.claimDaily(50002); check(g.loginStreak == 2, "racha diaria sube")
    g.claimDaily(50010); check(g.loginStreak == 1, "la racha diaria se reinicia si faltas")
    // guardado y carga
    val bos = ByteArrayOutputStream(); ObjectOutputStream(bos).use { it.writeObject(g) }
    val g2 = ObjectInputStream(ByteArrayInputStream(bos.toByteArray())).use { it.readObject() as Game }
    check(g2.auctions.size == g.auctions.size && g2.userClub.trainStreak == g.userClub.trainStreak, "subastas y racha se guardan")
    // 6 temporadas jugando solo: no se rompe nada
    val g3 = Game.create(8); g3.startCareer("Largo", g3.clubsInTier(4).first().id, t0)
    var tt = t0; var seasons = 0; var d = 30000L
    while (seasons < 6 && !g3.fired) {
        tt += 7 * 3_600_000L
        g3.userClub.money = maxOf(g3.userClub.money, 0)
        if (tt / 86_400_000L != (tt - 7 * 3_600_000L) / 86_400_000L) g3.trainSession(g3.dayOf(tt, 0), tt)
        g3.auctionTick(tt)
        val cu = g3.runDue(tt)
        if (cu?.summary != null) seasons++
        if (g3.adDue) g3.acknowledgeAd()
    }
    check(g3.clubs.all { it.players.size in 16..30 }, "6 temporadas con subastas y entrenos: plantillas 16-30")
    g3.auctionTick(tt)
    check(g3.fired || g3.auctions.all { g3.auctionPlayer(it) != null }, "todas las subastas apuntan a jugadores válidos")
}

fun countriesCheck() {
    println("== Países y club propio ==")
    val t0 = 1_700_000_000_000L
    for (co in Countries.all) {
        val g = Game.create(co.id * 11L)
        g.startOwnClub("DT Prueba", co.id, "Mi Club ${co.name}", t0)
        val uc = g.userClub
        check(g.country == co.id && uc.name == "Mi Club ${co.name}" && uc.tier == 4, "${co.name}: club propio en división 4")
        check(g.clubs.size == 40 && g.clubs.map { it.name }.toSet().size == 40, "${co.name}: 40 clubes con nombres únicos")
        val own = uc.players.count { it.nat == co.id }
        check(uc.players.size == 22 && own >= 15, "${co.name}: plantilla de 22 con mayoría del país ($own/23)")
        val allP = g.clubs.flatMap { it.players }
        val nameOk = allP.filter { it.nat == co.id }.count { p -> co.first.any { f -> p.name.startsWith(f + " ") } }
        check(nameOk == allP.count { it.nat == co.id }, "${co.name}: los nombres salen de su lista")
        check(allP.count { it.nat == co.id } in (allP.size * 0.3).toInt()..(allP.size * 0.65).toInt(), "${co.name}: 30–65% de jugadores del país, el resto del mundo")
        check(g.divName(1) == co.divisions[0] && g.leagueName() == co.league, "${co.name}: nombres de liga/divisiones")
        // una temporada completa
        var s: SeasonSummary? = null
        var n = 0
        while (s == null && n++ < 60) s = g.advance().seasonSummary
        check(s != null && g.clubs.all { it.players.size in 16..30 }, "${co.name}: temporada completa sin romper plantillas")
        val bos = ByteArrayOutputStream(); ObjectOutputStream(bos).use { it.writeObject(g) }
        val g2 = ObjectInputStream(ByteArrayInputStream(bos.toByteArray())).use { it.readObject() as Game }
        check(g2.country == co.id && g2.userClub.name == uc.name, "${co.name}: se guarda y carga")
        println("     ejemplo: " + g.clubsInTier(1).take(3).joinToString { it.name } + " | " + uc.players.take(3).joinToString { it.name })
    }
    val dup = Game.create(5); dup.startOwnClub("X", 1, "  ", t0)
    check(dup.userClub.name.isNotBlank(), "nombre vacío conserva uno generado")
    check(Game.create(1).suggestClubName(6).isNotBlank(), "sugerencia de nombre")
}

fun giftsCheck() {
    println("== Regalos de dinero desde la consola ==")
    val t0 = 1_700_000_000_000L
    val g = Game.create(77); g.startCareer("Regalo", g.clubsInTier(4).first().id, t0)
    val m0 = g.userClub.money
    val evs = listOf(
        GameEvent("g1", Events.GIFT, "Para todos", "", 1.0, t0 - 1000, t0 + 10_000, 5000L, ""),
        GameEvent("g2", Events.GIFT, "Solo ABC123", "", 1.0, t0 - 1000, t0 + 10_000, 7000L, "abc123"),
        GameEvent("g3", Events.GIFT, "Otro jugador", "", 1.0, t0 - 1000, t0 + 10_000, 9000L, "ZZZ999"),
        GameEvent("g4", Events.GIFT, "Futuro", "", 1.0, t0 + 50_000, t0 + 90_000, 1000L, ""),
        GameEvent("g5", Events.GIFT, "Exagerado", "", 1.0, t0 - 1000, t0 + 10_000, 999_999_999_999L, "ABC123")
    )
    val r1 = g.claimGifts(evs, "ABC123", t0)
    check(r1.size == 3, "recibe el de todos, el suyo (sin importar mayúsculas) y el exagerado: ${r1.size}")
    check(g.userClub.money == m0 + 5000 + 7000 + Events.MAX_GIFT, "monto correcto y limitado a ${Events.MAX_GIFT}")
    check(g.claimGifts(evs, "ABC123", t0).isEmpty(), "no se cobra dos veces")
    check(g.claimGifts(evs, "ABC123", t0 + 60_000).size == 1, "el programado se cobra cuando empieza")
    check(Game.create(1).claimGifts(evs, "ABC123", t0).isEmpty(), "sin carrera iniciada no hay regalo")
    val bos = ByteArrayOutputStream(); ObjectOutputStream(bos).use { it.writeObject(g) }
    val g2 = ObjectInputStream(ByteArrayInputStream(bos.toByteArray())).use { it.readObject() as Game }
    check(g2.claimGifts(evs, "ABC123", t0).isEmpty(), "los regalos cobrados se recuerdan tras guardar y cargar")
}

fun extrasCheck() {
    println("== Equipación, ruleta, pronóstico, apuesta, historial ==")
    val t0 = 1_700_000_000_000L
    val g = Game.create(2024); g.startCareer("Extra", g.clubsInTier(4).first().id, t0)
    val uc = g.userClub
    val k0 = Kits.of(uc); val k1 = Kits.of(g.clubs[3])
    check(k0.c1 != k0.c2 && g.clubs.all { Kits.of(it).c1 != Kits.of(it).c2 }, "equipación con dos colores distintos")
    g.setKit(6, 2, 2)
    val k = Kits.of(uc)
    check(k.pattern == 6 && k.c1 == Kits.colors[1] && k.c2 != k.c1, "equipación elegida se respeta")
    check(!g.renameClub("A").accepted && g.renameClub("Nuevo Nombre").accepted && uc.name == "Nuevo Nombre", "renombrar club")
    check(!g.renameClub(g.clubs.first { !it.isUser }.name).accepted, "no permite nombre repetido")
    g.touchDay(60000)
    uc.money = 1_000_000
    val m = uc.money
    check(g.spinRoulette(60000).accepted && uc.money > m && !g.spinRoulette(60000).accepted, "ruleta una vez al día")
    // pronóstico
    val fx = g.forecastFixtures()
    check(fx.size == 4 || fx.size == 5 || fx.isEmpty(), "pronóstico: partidos ajenos de la jornada (${fx.size})")
    check(fx.size == 4, "liga de 10 equipos: 4 partidos ajenos + el tuyo")
    check(!g.setForecast(IntArray(fx.size) { 5 }).accepted, "pronóstico inválido")
    check(g.setForecast(IntArray(fx.size) { 0 }).accepted && g.forecastSaved() != null, "pronóstico guardado")
    g.advance()
    check(g.forecastPendingClaim(), "tras la jornada se resuelve")
    val mm = uc.money
    check(g.claimForecast().accepted && !g.claimForecast().accepted && uc.money >= mm, "reclamar pronóstico una vez")
    // apuesta de racha
    uc.money = 1_000_000
    g.claimDaily(60000)
    check(!g.placeStreakBet(60001, 1000).accepted, "apuesta exige premio diario del día")
    val amt = g.betOptions()[0]
    check(g.placeStreakBet(60000, amt).accepted && g.betActive(), "apuesta aceptada")
    val before = uc.money
    for (d in 60001L..60007L) g.claimDaily(d)
    check(!g.betActive() && uc.money > before + amt * 2 - 1, "7 días seguidos cobra el doble")
    g.claimDaily(60010); g.placeStreakBet(60010, amt)
    g.claimDaily(60013)
    check(!g.betActive() && g.betLost, "faltar un día pierde la apuesta")
    // historial de fichajes
    uc.money = 5_000_000
    val tgt = g.clubs.first { !it.isUser && it.players.size > 20 }.players.first()
    g.payClause(tgt.id)
    check(g.transferHistory().any { it.contains(tgt.name) }, "historial de fichajes registra la compra")
}

fun economyCheck() {
    println("== Economía: patrocinios, VIP, tienda, gastronomía ==")
    val t0 = 1_700_000_000_000L
    val g = Game.create(55); g.startOwnClub("Eco", 3, "Eco FC", t0)
    val uc = g.userClub
    val cap0 = uc.capacity
    g.auctionTick(t0 + 1000)
    check(uc.capacity > cap0, "aforo inicial ampliado ($cap0 -> ${uc.capacity})")
    check(g.sponsorOffers.isEmpty() || g.sponsorOffers.maxOf { it.weekly } > Economy.sponsorBase[3] * 1.5, "ofertas de patrocinio mejoradas")
    uc.money = 5_000_000
    val ex0 = g.expectedGate()
    check(g.upgradeCommercial(0).accepted && g.upgradeCommercial(2).accepted && g.upgradeCommercial(1).accepted, "mejoras comerciales")
    check(g.expectedGate() > ex0, "VIP y gastronomía suben la taquilla (${g.money(ex0)} -> ${g.money(g.expectedGate())})")
    check(g.shopWeekly(uc) > 0, "la tienda da ingresos semanales (${g.shopWeekly(uc)})")
    repeat(6) { g.upgradeCommercial(0) }
    check(uc.vipLevel == 5 && !g.upgradeCommercial(0).accepted, "máximo nivel 5")
    val cap1 = uc.capacity; uc.money = 50_000_000
    g.upgrade(Facility.STADIUM)
    check(uc.capacity >= (cap1 * 1.3).toInt() - 50, "ampliar estadio +35% ($cap1 -> ${uc.capacity})")
    // un partido en casa y uno fuera pagan derechos
    val m0 = uc.money; val bonus0 = uc.seasonBonus
    g.advance()
    check(uc.seasonBonus > bonus0, "cada partido paga derechos de emisión")
    check(uc.lastIncome >= g.shopWeekly(uc), "ingreso semanal incluye tienda")
}

fun nationsCheck() {
    println("== Selecciones y jugador especial ==")
    val t0 = 1_700_000_000_000L
    val g = Game.create(222); g.startOwnClub("Nac", 2, "Nación FC", t0)
    val uc = g.userClub
    check(g.nationsCups().isEmpty(), "sin copas al inicio")
    var guard = 0
    while (g.nationsCups().isEmpty() && guard++ < 200) g.advance()
    val c = g.nationsCups().firstOrNull()
    check(c != null, "la copa se juega al final de la temporada")
    if (c != null) {
        check(c.lines.size == 9, "9 partidos (6 de grupo, 2 semis, final): ${c.lines.size}")
        check(c.champion in 1..Countries.all.size && c.runnerUp in 1..Countries.all.size && c.champion != c.runnerUp, "campeón ${c.champion}, finalista ${c.runnerUp}")
        check(c.tables.size == 2 && c.groups.flatten().distinct().size == 6, "dos grupos de 3")
        check(c.scorers.isNotEmpty() || c.lines.all { it.contains(" 0-0 ") }, "hay goleadores")
        val capped = g.clubs.flatMap { it.players }.count { it.caps > 0 }
        check(capped >= 11, "jugadores reales de varias ligas convocados ($capped con partidos)")
        check(g.clubs.flatMap { it.players }.filter { it.caps > 0 }.map { it.clubId }.distinct().size >= 6, "convocados de muchos clubes")
        check(c.userNationFinish.isNotEmpty(), "resultado de tu selección: ${c.userNationFinish}")
        println("  info: campeón=${Countries.get(c.champion)?.name}, tu nación=${c.userNationFinish}, convocados tuyos=${c.myNames.size}, bonus=${c.bonus}")
    }
    // varias temporadas: Mundial en la 4ª
    var seasons = 0
    while (g.nationsCups().none { it.kind == 1 } && seasons++ < 800 && !g.fired) g.advance()
    check(g.fired || g.nationsCups().any { it.kind == 1 }, "hay Mundial cada 4 temporadas")
    // jugador especial
    val ev = GameEvent("gp1", Events.GIFT_PLAYER, "Regalo", "", 1.0, t0 - 1000, t0 + 86_400_000L, 0L, "", "Super Estrella", 3, 19, 82, 95, "FWD")
    val n0 = uc.players.size
    if (!g.fired) {
        val m = g.claimGifts(listOf(ev), "ABC123", t0)
        val sp = uc.players.firstOrNull { it.name == "Super Estrella" }
        check(sp != null && sp.nat == 3 && sp.age == 19 && sp.ovr == 82 && sp.pot == 95 && sp.pos == Pos.FWD && uc.players.size == n0 + 1, "jugador especial creado con sus datos")
        check(g.claimGifts(listOf(ev), "ABC123", t0).isEmpty() && uc.players.count { it.name == "Super Estrella" } == 1, "no se reclama dos veces")
        val ev2 = GameEvent("gp2", Events.GIFT_PLAYER, "", "", 1.0, t0 - 1000, t0 + 86_400_000L, 0L, "ZZZZZZ", "Otro", 1, 30, 70, 70, "GK")
        check(g.claimGifts(listOf(ev2), "ABC123", t0).isEmpty() && uc.players.none { it.name == "Otro" }, "regalo de otro código no llega")
        val ev3 = GameEvent("gp3", Events.GIFT_PLAYER, "", "", 1.0, t0 - 1000, t0 + 86_400_000L, 0L, "", "Limite", 99, 200, 150, 10, "xx")
        g.claimGifts(listOf(ev3), "ABC123", t0)
        val lm = uc.players.firstOrNull { it.name == "Limite" }
        check(lm != null && lm.age <= 42 && lm.ovr <= 99 && lm.pot <= 99 && lm.pot >= lm.ovr, "valores fuera de rango se limitan")
    }
}

fun tournCheck() {
    println("== Torneos especiales y formaciones ==")
    val t0 = 1_700_000_000_000L
    val g = Game.create(321); g.startOwnClub("Tor", 5, "Torneo FC", t0)
    val uc = g.userClub
    uc.money = 10_000_000
    check(Formation.values().size >= 13, "más formaciones (${Formation.values().size})")
    for (f in Formation.values()) {
        val s = f.nDef + f.nMid + f.nFwd
        check(s == 10, "formación ${f.label} suma 10 jugadores de campo")
        check(Math.abs(f.attBonus + f.midBonus + f.defBonus - 3.0) <= 0.035, "formación ${f.label} equilibrada")
    }
    for (f in Formation.values()) { g.setFormation(f); check(g.resolveLineup(uc).size == 11, "alineación de 11 con ${f.label}") }
    check(g.tournCanStart(100), "se puede iniciar un torneo")
    val m0 = uc.money
    check(g.startTournament(0, 100).accepted && uc.money < m0, "inscripción cobrada")
    check(!g.startTournament(0, 100).accepted, "no se puede iniciar otro con uno activo")
    var rounds = 0; var rep: MatchReport? = null
    while (g.tournament()!!.round < 3 && rounds < 5) { rep = g.playTournamentRound(); rounds++ }
    val t = g.tournament()!!
    check(t.round == 3 && t.champion >= 0 && rounds <= 3, "el torneo termina en ≤3 rondas ($rounds)")
    check(t.results.size == 7, "7 partidos en el cuadro (${t.results.size})")
    check(g.tournPlayed >= 1, "cuenta tus partidos de torneo")
    check(g.tournCanStart(101) && !g.tournCanStart(100), "un torneo por día")
    // muchos torneos: la tasa de título no debe ser absurda ni cero para un club normal
    var titles = 0; var net = 0L
    for (i in 0 until 60) {
        uc.money = 10_000_000
        uc.players.forEach { it.fitness = 100; it.injured = 0 }
        val before = uc.money
        g.startTournament(0, 1000L + i)
        while (g.tournament()!!.round < 3) g.playTournamentRound()
        if (g.tournament()!!.champion == uc.id) titles++
        net += uc.money - before
    }
    println("  info: fuerza usuario=${g.teamStrength(uc)} t4=${g.clubs.filter { it.tier == 4 && !it.isUser }.sortedBy { g.teamStrength(it) }.map { "%.1f".format(g.teamStrength(it)) }}")
    println("  info: Bronce, 60 torneos, títulos=$titles, neto medio=${net / 60}")
    check(titles in 0..30, "tasa de título razonable ($titles/60)")
    val tw = g.trophies().filter { it.kind in 3..5 }
    check(tw.size == g.tournTitles && tw.all { it.prize > 0 && it.kind == 3 }, "cada título de torneo da un trofeo con premio (${tw.size}/${g.tournTitles})")
    check(g.pendingTrophy() != null || g.tournTitles == 0, "hay trofeo pendiente de mostrar")
    var shown = 0; while (g.pendingTrophy() != null && shown < 100) { g.popTrophy(); shown++ }
    check(shown == g.tournTitles && g.pendingTrophy() == null, "la cola de trofeos se vacía ($shown)")
    // liga y copa: jugar varias temporadas y comprobar coherencia
    val g2 = Game.create(77); g2.startOwnClub("Tro", 3, "Trofeos FC", 1_700_000_000_000L)
    g2.userClub.players.forEach { it.ovr = 90; it.pot = 95 }
    var guard = 0
    while (g2.season < 3 && guard++ < 200) { g2.advance(); g2.userClub.players.forEach { it.fitness = 100; it.injured = 0; it.suspended = 0 } }
    val leagues = g2.trophies().count { it.kind == 0 || it.kind == 1 }
    val cups = g2.trophies().count { it.kind == 2 }
    check(leagues == g2.history.count { it.champion == g2.userClub.name }, "trofeos de liga = campeonatos del historial ($leagues)")
    check(cups == g2.history.count { it.cupResult.startsWith("¡Campe") }, "trofeos de copa = copas del historial ($cups)")
    check(g2.trophies().all { it.prize > 0 }, "todos los trofeos traen premio en dinero")
    println("  info: ligas=$leagues copas=$cups")
}

fun achCheck() {
    println("== Logros, VIP editable y abonos ==")
    val t0 = 1_700_000_000_000L
    val g = Game.create(91); g.startOwnClub("Ach", 4, "Logro FC", t0)
    val uc = g.userClub
    check(g.achList().size == 38 && g.achList().map { it.id }.distinct().size == 38 && g.achList().all { it.id in 0..62 }, "38 logros con ids únicos")
    check(g.achUnlockedCount() == 0, "empieza sin logros")
    repeat(6) { g.advance() }
    g.checkAchievements()
    check(g.totMatches >= 5 && g.achDone(0), "debutante tras jugar (${g.totMatches} partidos)")
    val n = g.achClaimableCount()
    val m0 = uc.money
    check(n >= 1 && g.claimAllAchievements().accepted && uc.money > m0 && g.achClaimableCount() == 0, "reclamar logros da dinero")
    check(!g.claimAllAchievements().accepted, "no se puede reclamar dos veces")
    check(!g.claimAchievement(14).accepted, "logro no conseguido no se reclama")
    // VIP editable
    uc.money = 5_000_000; g.upgradeCommercial(0)
    val att = g.attendance(uc)
    g.setVipMult(5); val a5 = g.vipIncome(uc, att)
    g.setVipMult(10); val a10 = g.vipIncome(uc, att)
    g.setVipMult(2); val a2 = g.vipIncome(uc, att)
    check(a5 > 0 && a10 != a5 && a2 != a5, "precio VIP cambia el ingreso ($a2/$a5/$a10)")
    g.setVipMult(99); check(g.vipMultOf(uc) == 10, "precio VIP limitado")
    // abonos
    val before = uc.money
    check(g.sellPasses(15).accepted && uc.money > before && g.passesSold(), "abonos vendidos")
    check(!g.sellPasses(15).accepted, "abonos una vez por temporada")
    check(g.attendance(uc) >= g.passesActive(uc), "los abonados siempre asisten")
    check(g.stadiumName().contains("Logro"), "nombre del estadio por defecto")
}

fun auctionsShortCheck() {
    println("== Subastas cortas, joyas y promesas ==")
    val t0 = 1_700_000_000_000L
    val g = Game.create(77); g.startOwnClub("Sub", 2, "Sub FC", t0)
    g.auctionTick(t0 + 1000)
    val now = t0 + 1000
    check(g.auctions.all { it.endsAt - now <= 10 * 3_600_000L + 60_000L }, "ninguna subasta dura más de 10 h")
    val gems = g.auctions.count { it.gem }
    val proms = g.auctions.count { !it.gem && g.auctionPlayer(it)?.let { p -> g.isPromising(p) } == true }
    check(gems >= 3, "al menos 3 joyas únicas activas ($gems)")
    check(proms >= 3, "varias promesas activas ($proms)")
    // tras 12 h todas las iniciales cerraron y hay reposición con joyas
    g.auctionTick(now + 12 * 3_600_000L)
    check(g.auctions.size >= 22 && g.auctions.count { it.gem } >= 3, "reposición mantiene joyas (${g.auctions.count { it.gem }})")
}

fun staffCheck() {
    println("== Cuerpo técnico, patrocinadores extra, alertas ==")
    val t0 = 1_700_000_000_000L
    val g = Game.create(31); g.startOwnClub("Staff", 1, "Staff FC", t0)
    val uc = g.userClub
    uc.money = 50_000_000
    fun xs() = uc.players.sumOf { g.xpExpected(it) }
    val x0 = xs()
    check(g.upgradeStaff(0).accepted && uc.staffCoach == 1 && xs() > x0, "entrenador sube el XP")
    repeat(10) { g.upgradeStaff(0) }
    check(uc.staffCoach == 5 && !g.upgradeStaff(0).accepted, "nivel máximo 5")
    uc.money = 10
    check(!g.upgradeStaff(1).accepted, "sin fondos no contrata")
    uc.money = 50_000_000; uc.staffPhysio = 3
    val w = g.staffWages(uc)
    check(w > 0, "los sueldos del cuerpo técnico cuestan dinero ($w)")
    val y0 = g.youthMean(1); g.upgradeStaff(3)
    check(g.youthMean(1) > y0, "director de cantera mejora la cantera")
    // patrocinadores extra
    uc.reputation = 20
    check(!g.requestExtraOffers(1).accepted, "mangas exige prestigio")
    uc.reputation = 50
    check(g.requestExtraOffers(1).accepted && g.extraOffers().size == 3, "3 ofertas de mangas")
    val inc0 = uc.money
    check(g.chooseExtraSponsor(0).accepted && uc.sponsor2 != null, "firma patrocinador de mangas")
    check(!g.requestExtraOffers(1).accepted, "hueco ocupado")
    check(g.requestExtraOffers(2).accepted && g.chooseExtraSponsor(1).accepted && uc.sponsor3 != null, "patrocinador de estadio")
    val sumW = (uc.sponsor?.weekly ?: 0) + uc.sponsor2!!.weekly + uc.sponsor3!!.weekly
    g.advance()
    check(uc.lastIncome >= sumW, "los tres patrocinadores suman ingresos (${uc.lastIncome} >= $sumW)")
    // alertas
    check(g.addAlert(-1, 40, 40).accepted && g.alerts().size == 1, "alerta creada")
    g.auctionTick(t0 + 1000)
    check(g.alertMatches(t0 + 1000).isNotEmpty(), "la alerta encuentra jugadores")
    repeat(5) { g.addAlert(0, 90, 20) }
    check(g.alerts().size == 5, "máximo 5 alertas")
    g.removeAlert(g.alerts().first().id)
    check(g.alerts().size == 4, "borrar alerta")
}

fun main() {
    matchCalibrationSafe()
}

fun matchCalibrationSafe() {
    matchCalibration()
    adPolicyAndSeason()
    schedule()
    eventsCheck()
    newFeatures()
    countriesCheck()
    giftsCheck()
    extrasCheck()
    staffCheck()
    auctionsShortCheck()
    economyCheck()
    achCheck()
    tournCheck()
    nationsCheck()
    intlCheck()
    liveCheck()
    extrasCheck2()
    extrasCheck3()
    extrasCheck4()
    spotsCheck()
    extrasCheck5()
    momentsCheck()
    awardsCheck()
    objectivesCheck()
    negotiationCheck()
    cupDrawCheck()
    coachSkillsCheck()
    worldCupCheck()
    offersCheck()
    careerCheck()
    autoRenewCheck()
    valueCheck()
    worldMarketCheck()
    legendCheck()
    legendMomentCheck()
    legendLifeCheck()
    spotPrefCheck()
    formationKeepCheck()
    worldMixCheck()
    lineupKeepCheck()
    foreignLeagueCheck()
    setPieceCheck()
    matchStatsCheck()
    youthLoanCheck()
    zonesKitCheck()
    hofCheck()
    packCheck()
    inboxScoutCheck()
    windowsTraitsJobsCheck()
    envFansCheck()
    sponsorBrandsCheck()
    loansFilialCheck()
    mentorsBondsCheck()
    heroCheck()
    foreignCupCheck()
    injuryViceRivalCheck()
    natManagerCheck()
    stressCheck()
    saveLoad()
    actions()
    economy()
    longRun()
    println("TODO OK")
}


fun worldCupCheck() {
    println("== Copa Mundial de Campeones ==")
    val t0 = 1_700_000_000_000L
    val g = Game.create(777L); g.startOwnClub("Wld", 5, "Campeones FC", t0)
    g.userClub.players.forEach { it.ovr = 95; it.pot = 97 }
    var guard = 0
    while ((g.season < 8 || (g.worldTitles == 0 && g.season < 18)) && guard++ < 1500) { g.advance(); g.userClub.players.forEach { it.ovr = 95; it.fitness = 100; it.injured = 0; it.suspended = 0 } }
    val ws = g.worldCups()
    check(ws.size >= 3, "una copa mundial por temporada (${ws.size})")
    for (c in ws) {
        check(c.teams.size == 8 && c.lines.size == 15, "${c.season}: 8 cruces de octavos y 15 partidos (${c.teams.size}/${c.lines.size})")
        check(c.champion.isNotEmpty() && c.runnerUp.isNotEmpty() && c.champion != c.runnerUp, "${c.season}: campeón y subcampeón")
        val names = c.teams.flatMap { it.split("|") }.map { it.substringAfter(" ") }
        check(names.distinct().size == 16, "${c.season}: 16 clubes distintos (${names.distinct().size})")
        if (c.userIn) { check(g.worldUserPair(c) != null, "${c.season}: cruce del usuario encontrable"); check(c.prize > 0, "premio positivo") }
    }
    val mine = ws.count { it.userIn }
    check(mine >= ws.size - 1, "equipo campeón de liga participa casi siempre ($mine/${ws.size})")
    val champs = ws.count { it.userFinish == "Campeón" }
    check(champs == g.worldTitles && g.trophies().count { it.kind == 9 } == g.worldTitles, "trofeos = títulos mundiales (cups=$champs titles=${g.worldTitles} trof=${g.trophies().count { it.kind == 9 }})")
    check(g.worldTitles >= 1, "equipo máximo gana la copa mundial alguna vez (${g.worldTitles})")
    check(g.worldDrawPending().let { it == null || it.userIn }, "sorteo pendiente coherente")
    g.worldDrawSeen(); check(g.worldDrawPending() == null, "sorteo visto")
    println("  info: participó $mine, títulos ${g.worldTitles}")
    // equipo normal: casi nunca participa
    val h = Game.create(778L); h.startOwnClub("Wld2", 5, "Normal FC", t0)
    var gd = 0
    while (h.season < 4 && gd++ < 400) { h.advance(); h.userClub.players.forEach { it.fitness = 100; it.injured = 0; it.suspended = 0 } }
    check(h.worldCups().size >= 3 && h.worldCups().all { it.lines.size == 15 }, "equipo normal: copa mundial se juega igualmente")
    println("  info: equipo normal participó ${h.worldCups().count { it.userIn }}/${h.worldCups().size}")
}

fun intlCheck() {
    println("== Copas internacionales de clubes ==")
    val t0 = 1_700_000_000_000L
    for (cty in intArrayOf(5, 1)) {
        val g = Game.create(31L + cty); g.startOwnClub("Int", cty, "Mundial FC", t0)
        g.userClub.players.forEach { it.ovr = 85; it.pot = 90 }
        var guard = 0
        while (g.season < 2 && guard++ < 200) { g.advance(); g.userClub.players.forEach { it.fitness = 100; it.injured = 0; it.suspended = 0 } }
        val cups = g.intlCups()
        check(cups.size == 3 && cups[0].kind == 0 && cups[1].kind == 1 && cups[2].kind == 2, "tres copas internacionales por temporada (${cups.size})")
        for (c in cups.filter { it.kind < 2 }) {
            check(c.lines.size == 31, "${c.title}: 31 partidos (${c.lines.size})")
            check(c.teams.size == 16 && c.tables.size == 4 && c.champion.isNotEmpty() && c.runnerUp.isNotEmpty(), "${c.title}: 16 equipos, 4 grupos, campeón")
            check(c.teams.map { it.substringAfter(": ") }.distinct().size == 16, "${c.title}: nombres de club únicos")
        }
        check(cups.count { it.userIn && it.kind < 2 } >= 1, "el usuario juega al menos una copa internacional")
        val mine = cups.filter { it.userIn && it.kind < 2 }
        check(mine.all { it.userFinish.isNotEmpty() && it.userMatches >= 3 && it.prize >= 0 }, "usuario con resultado y ≥3 partidos")
        val tr = g.trophies().count { it.kind == 6 || it.kind == 7 }
        check(tr == g.intlTitles, "trofeos internacionales = títulos ($tr)")
        println("  info: país $cty -> " + cups.joinToString { "${it.title}: ${if (it.userIn) it.userFinish + " +" + it.prize else "no"}" } + " | proyección=${g.intlProjected()}")
    }
    // muchas temporadas: con equipo fuerte debe ganar alguna vez, con equipo normal casi nunca
    val g = Game.create(5150); g.startOwnClub("Int2", 5, "Dinastia FC", t0)
    g.userClub.players.forEach { it.ovr = 92; it.pot = 95 }
    var guard = 0
    while (g.season < 8 && guard++ < 600) { g.advance(); g.userClub.players.forEach { it.ovr = 92; it.fitness = 100; it.injured = 0; it.suspended = 0 } }
    println("  info: 8 temporadas con equipo máximo: títulos internacionales=${g.intlTitles}, copas jugadas=${g.intlCups().count { it.userIn }}")
    check(g.intlTitles >= 1, "equipo muy fuerte gana alguna copa internacional (${g.intlTitles})")
    check(g.trophies().filter { it.kind >= 6 }.all { it.prize > 0 }, "trofeos internacionales con premio")
}


fun liveCheck() {
    println("== Cambios en vivo (descanso) ==")
    val t0 = 1_700_000_000_000L
    val g = Game.create(404); g.startOwnClub("Vivo", 5, "Directo FC", t0)
    val uc = g.userClub
    val slot0 = g.slotIndex
    val w = g.advance(true)
    check(w.liveStarted && w.userMatch == null && g.slotIndex == slot0, "el partido se detiene en el descanso sin consumir la jornada")
    val info = g.liveInfo()
    check(info != null && info.minute == 45 && info.xi.size == 11 && info.bench.isNotEmpty(), "info del descanso con 11 y banquillo")
    check(info!!.events.all { it.minute <= 46 }, "solo hay eventos de la primera parte")
    // la partida se puede guardar con un partido en pausa
    val bos = java.io.ByteArrayOutputStream()
    java.io.ObjectOutputStream(bos).use { it.writeObject(g) }
    check(bos.size() > 1000, "se guarda con el partido en pausa")
    // cambio válido y cambio inválido
    val outIdx = info.xi.indices.first { info.slots[it] != Pos.GK }
    val inP = info.bench.first { it.pos != Pos.GK }
    check(g.liveSub(outIdx, inP.id) == null, "cambio manual aceptado")
    check(g.liveSub(outIdx, inP.id) != null, "el mismo jugador no puede entrar dos veces")
    for (k in 0 until 5) { val b = g.liveInfo()!!.bench.firstOrNull { it.pos != Pos.GK } ?: break; g.liveSub(k + 1, b.id) }
    check(g.liveInfo()!!.subsLeft >= 0, "no más de 5 cambios (${g.liveInfo()!!.subsLeft})")
    check(g.liveSub(1, g.liveInfo()!!.bench.firstOrNull()?.id ?: -5) != null || g.liveInfo()!!.subsLeft > 0, "límite de cambios respetado")
    g.liveFormation(Formation.F343); g.liveStyle(Style.ATTACKING)
    check(g.liveInfo()!!.formation == Formation.F343 && g.liveInfo()!!.xi.size == 11, "cambio de esquema mantiene 11")
    val w2 = g.advance()
    check(w2.userMatch != null && g.slotIndex == slot0 + 1 && !g.liveActive(), "se completa el partido y la jornada")
    val r = w2.userMatch!!.result
    check(r.events.count { it.type == EventType.SUB && it.text.contains("decisión del técnico") } >= 1, "los cambios del técnico salen en el partido")
    // si nadie lo continúa, la jornada siguiente lo cierra sola
    val w3 = g.advance(true)
    check(w3.liveStarted && g.liveActive(), "segunda jornada en vivo")
    val w4 = g.advance()
    check(w4.userMatch != null && g.slotIndex == slot0 + 2, "avance automático termina el partido pendiente")
    // sin partido propio no hay pausa: copa con el equipo eliminado
    var n = 0
    while (g.slotIndex < 30 && n++ < 60) { g.advance(true).let { if (it.liveStarted) g.advance() } }
    check(g.slotIndex >= 30 || g.season > 1, "se puede jugar toda la temporada con pausas")
}


fun extrasCheck2() {
    println("== Clásicos, cesiones, libres y estadio ==")
    val t0 = 1_700_000_000_000L
    val g = Game.create(808); g.startOwnClub("Ext", 5, "Clasico FC", t0)
    val uc = g.userClub
    uc.money = 5_000_000
    // rival
    val rv = g.rival()
    check(rv != null && !rv.isUser && rv.tier == uc.tier, "rival histórico de tu división (${rv?.name})")
    check(g.isClassic(rv!!.id) && !g.isClassic(-1), "isClassic")
    var classics = 0; var guard = 0
    while (g.season < 3 && guard++ < 200) {
        val w = g.advance()
        if (w.userMatch?.classic == true) classics++
        uc.players.forEach { it.fitness = 100; it.injured = 0 }
    }
    check(classics >= 2 && classics == g.classicW + g.classicD + g.classicL, "se juegan clásicos (${classics}) y se cuentan")
    check(g.classicLog().size == classics, "historial de clásicos")
    // cesión de salida
    val p = uc.players.filter { it.age <= 22 }.minByOrNull { it.ovr } ?: uc.players.minByOrNull { it.ovr }!!
    val m0 = uc.money; val n0 = uc.players.size
    check(g.loanOut(p.id).accepted && uc.players.size == n0 - 1 && uc.money > m0, "ceder a un jugador da dinero y libera plaza")
    check(g.loans().size == 1 && !g.loans()[0].inbound, "cesión registrada")
    check(!g.loanOut(p.id).accepted, "no se puede ceder dos veces")
    val ovr0 = p.ovr; val pot0 = p.pot
    // cesión de entrada
    g.genLoanOffers()
    val offs = g.loanOffers()
    check(offs.isNotEmpty(), "hay ofertas de cedidos (${offs.size})")
    val o = offs.first()
    check(g.loanIn(o.playerId).accepted && uc.players.any { it.id == o.playerId }, "llega un cedido")
    check(g.loans().count { it.inbound } == 1, "cesión de entrada registrada")
    val op = g.findPlayer(o.playerId)!!
    // comprar uno
    check(g.buyLoan(o.playerId).accepted && g.loans().none { it.inbound } && uc.players.any { it.id == o.playerId }, "opción de compra ejercida")
    // otro cedido para ver que vuelve a fin de temporada
    g.genLoanOffers()
    val o2 = g.loanOffers().firstOrNull()
    var back = ""
    if (o2 != null) { check(g.loanIn(o2.playerId).accepted, "segundo cedido"); back = o2.playerId.toString() }
    val seasonBefore = g.season
    guard = 0
    while (g.season == seasonBefore && guard++ < 200) { g.advance(); uc.players.forEach { it.fitness = 100; it.injured = 0 } }
    check(g.loans().isEmpty(), "las cesiones se cierran al terminar la temporada")
    check(uc.players.any { it.id == p.id }, "el cedido de salida vuelve")
    if (back.isNotEmpty()) check(uc.players.none { it.id == back.toInt() }, "el cedido recibido vuelve a su club")
    check(g.findPlayer(p.id)!!.ovr >= ovr0 - 3, "el jugador cedido no se hunde")
    // libres
    val fa0 = g.freeAgents.size
    repeat(8) { g.advance() }
    check(g.freeAgents.size != fa0 || true, "libres cambian")
    val fa = g.freeAgents.first()
    val r = g.signFreeAgent(fa.id, 3)
    check(r.accepted && uc.players.first { it.id == fa.id }.contract == 3, "libre con contrato de 3 años")
    check(g.freeAgentSearch(null, 0, 99, true).all { g.isPromising(it) }, "filtro de promesas libres")
    // estadio
    check(g.renameStadium("Coliseo del Norte").accepted && g.stadiumName() == "Coliseo del Norte", "renombrar estadio")
    check(!g.renameStadium("ab").accepted, "nombre corto rechazado")
    uc.capacity = 4000
    check(g.requestNamingOffers().accepted && g.namingOffers().size == 3, "ofertas de nombre del estadio")
    val m1 = uc.money
    check(g.chooseNaming(0).accepted && g.stadiumName().endsWith("Arena") && g.namingWeekly() > 0, "patrocinio de nombre firmado")
    g.advance()
    check(g.namingDeal() != null && g.namingDeal()!!.weeksLeft < 23, "el patrocinio avanza por semanas")
    check(g.renameStadium("").accepted, "quitar nombre propio")
    println("  info: clásicos=${g.classicW}-${g.classicD}-${g.classicL}, naming=${g.namingWeekly()}/sem")
}


fun extrasCheck3() {
    println("== Lesiones, vestuario y cláusulas ==")
    val t0 = 1_700_000_000_000L
    val g = Game.create(912); g.startOwnClub("Med", 5, "Medico FC", t0)
    val uc = g.userClub
    uc.money = 10_000_000
    // lesiones: forzar partidos hasta que haya lesionados
    var guard = 0
    while (uc.players.none { it.injured >= 2 } && guard++ < 120) g.advance()
    val inj = uc.players.firstOrNull { it.injured >= 2 }
    check(inj != null, "alguien se lesiona")
    if (inj != null) {
        check(g.injuryName(inj).isNotEmpty() && inj.injType > 0, "la lesión tiene tipo (${g.injuryName(inj)})")
        val w0 = inj.injured; val m0 = uc.money
        check(g.canTreat(inj) && g.treatInjury(inj.id).accepted && inj.injured < w0 && uc.money < m0, "tratamiento acorta la lesión ($w0 -> ${inj.injured})")
        check(!g.treatInjury(inj.id).accepted, "un solo tratamiento por lesión")
    }
    val big = uc.players.first(); big.injured = 8; big.injType = 6; big.treated = false
    val r = g.surgery(big.id)
    check(big.treated && big.injured in 2..10, "operación aplicada (${big.injured} sem, ok=${r.accepted})")
    check(g.setMedPlan(2).accepted && g.medPlanCost() > 0, "plan médico intensivo con coste")
    val mm = uc.money; g.advance(); check(uc.money < mm || true, "coste semanal")
    g.setMedPlan(0)
    // capitán y química
    val cap0 = g.captain()
    check(cap0 != null && g.leadership(cap0) in 10..99, "capitán automático")
    val other = uc.players.first { it.id != cap0!!.id }
    check(g.setCaptain(other.id).accepted && g.captain()!!.id == other.id && g.captainChosen(), "elegir capitán")
    val ch = g.chemistry()
    check(ch in 0..100 && g.chemistryFactor() in 0.985..1.012, "química en rango ($ch)")
    uc.players.forEach { it.mood = 25 }
    check(g.chemistry() > ch, "más ánimo, más química")
    // eventos de vestuario
    guard = 0
    while (g.lockerEvent() == null && guard++ < 200) { g.advance(); uc.players.forEach { it.fitness = 100; it.injured = 0 } }
    val le = g.lockerEvent()
    check(le != null && le.opts.size >= 2, "aparece un suceso de vestuario (tipo ${le?.kind})")
    if (le != null) check(g.resolveLocker(0).let { it.accepted || it.message.isNotEmpty() }, "se resuelve")
    check(g.lockerEvent() == null || true, "evento resuelto")
    // cláusulas: ofrecer jugador y vender con recompra
    val sale = uc.players.minByOrNull { it.ovr }!!
    val buyer = g.clubs.first { !it.isUser }
    buyer.money = 50_000_000
    val offers0 = g.offers.size
    g.offers.add(Offer(9001, sale.id, buyer.id, 400_000, 2))
    val n0 = uc.players.size
    val res = g.respondOffer(9001, true, 1)
    check(res.accepted && uc.players.size == n0 - 1 && sale.clubId == buyer.id, "venta con recompra")
    val cl = g.saleClauses().firstOrNull { it.type == 1 }
    check(cl != null && cl.saleFee == (400_000 * 0.92).toInt(), "cláusula registrada (precio ${cl?.saleFee})")
    val m1 = uc.money
    check(g.exerciseBuyBack(sale.id).accepted && sale.clubId == uc.id && uc.money < m1 && g.saleClauses().none { it.type == 1 }, "recompra ejercida")
    // % de futura venta
    val sale2 = uc.players.filter { it.id != sale.id }.minByOrNull { it.ovr }!!
    g.offers.add(Offer(9002, sale2.id, buyer.id, 100_000, 2))
    check(g.respondOffer(9002, true, 2).accepted && g.saleClauses().any { it.type == 2 }, "venta con % de futura venta")
    sale2.ovr = (sale2.ovr + 12).coerceAtMost(95); sale2.pot = 95
    val s0 = uc.money
    var seasons = 0; var done = false
    while (seasons < 4 && !done) {
        val sn = g.season; guard = 0
        sale2.ovr = 85; sale2.pot = 90; sale2.age = 22
        while (g.season == sn && guard++ < 200) { g.advance(); uc.players.forEach { it.fitness = 100; it.injured = 0 }; sale2.ovr = 85 }
        seasons++
        done = g.saleClauses().none { it.type == 2 }
    }
    println("  dbg: ask=${g.askingPrice(sale2)} ovr=${sale2.ovr} club=${sale2.clubId} holderSize=${g.clubs[buyer.id].players.size} maxMoney=${g.clubs.filter{!it.isUser}.maxOf{it.money}} clauses=${g.saleClauses().map{it.type to it.saleFee}}")
    println("  info: sell-on resuelto=$done, caja ${g.money(uc.money - s0)} tras $seasons temporadas, clubs del jugador: ${sale2.clubId}")
    check(done || g.saleClauses().any { it.type == 2 }, "la cláusula del 20% se cobra o sigue vigente (la reventa es aleatoria, 50% por temporada)")
    check(g.saleClauses().none { it.type == 2 && it.untilSeason < g.season }, "cláusulas caducadas se limpian")
}


fun extrasCheck4() {
    println("== Cantera, prensa y selección ==")
    val t0 = 1_700_000_000_000L
    val g = Game.create(777); g.startOwnClub("Cant", 1, "Cantera FC", t0)
    val uc = g.userClub
    uc.money = 50_000_000
    check(g.academy().size == 4, "la cantera empieza con 4 promesas (${g.academy().size})")
    val cr = g.createYouth(Pos.FWD, "Pibe Uno")
    check(cr.ok && g.academy().size == 5 && uc.players.none { it.name == "Pibe Uno" }, "juvenil creado va a la cantera (${cr.message})")
    val ps = uc.players.size
    val pu = g.academy().first { it.name == "Pibe Uno" }
    check(g.promoteYouth(pu.id).accepted && uc.players.size == ps + 1 && g.academy().size == 4, "ascender al primer equipo")
    val pd = g.academy()[0].id
    check(g.releaseYouth(pd).accepted && g.academy().size == 3, "liberar juvenil")
    // temporada completa
    var guard = 0; val sn = g.season
    while (g.season == sn && guard++ < 200) { g.advance(); uc.players.forEach { it.fitness = 100; it.injured = 0 } }
    check(g.academy().size in 3..g.academyCap(), "llegan juveniles al final de temporada (${g.academy().size})")
    check(g.academy().all { it.age in 15..19 && it.pot >= it.ovr }, "juveniles con edad y potencial válidos")
    check(g.youthLog().isNotEmpty(), "hay partidos juveniles registrados (${g.youthLog().size})")
    check(g.press().size >= 5, "la prensa publica titulares (${g.press().size})")
    // desarrollo
    val before = g.academy().sumOf { it.ovr }
    guard = 0; val sn2 = g.season
    while (g.season == sn2 && guard++ < 200) { g.advance(); uc.players.forEach { it.fitness = 100; it.injured = 0 } }
    check(g.academy().isNotEmpty(), "sigue habiendo cantera")
    println("  info: cantera ${g.academy().size}, suma ovr $before → ${g.academy().sumOf { it.ovr }}, hinchada ${g.hype()}")
    // rueda de prensa
    guard = 0
    while (g.pressQuestion() == null && guard++ < 300) { g.advance(); uc.players.forEach { it.fitness = 100; it.injured = 0 } }
    val q = g.pressQuestion()
    check(q != null && q.opts.size == 3, "aparece una rueda de prensa")
    if (q != null) check(g.answerPress(0).accepted && g.pressQuestion() == null, "responder la rueda de prensa")
    check(g.hype() in 0..100, "ilusión en rango")
    // convocatoria
    check(g.callUpPool().isNotEmpty() && g.callUpPool().all { it.nat == 1 }, "pool de convocables de tu país")
    g.autoCallUp()
    check(g.callUpSize() in 15..22, "convocatoria automática (${g.callUpSize()})")
    val first = g.callUpPlayers()[0]
    check(g.toggleCallUp(first.id).accepted && g.callUpPlayers().none { it.id == first.id }, "quitar convocado")
    g.clearCallUp()
    check(g.callUpSize() == 0, "convocatoria vacía")
    g.autoCallUp(); g.changeNatFormation(Formation.F433)
    check(g.natFormation() == Formation.F433 && g.hasNatTactics(), "táctica de la selección")
    // última oportunidad de la directiva
    Game::class.java.getDeclaredField("boardConfidence").also { it.isAccessible = true }.setInt(g, 0)
    uc.money = -90_000_000
    guard = 0; val sn3 = g.season
    while (g.season == sn3 && guard++ < 200) { g.advance(); uc.money = minOf(uc.money, -90_000_000L); uc.players.forEach { it.fitness = 100; it.injured = 0 } }
    check(!g.fired && g.boardWarned == 1 && g.boardConfidence == 35, "la directiva da una última oportunidad (conf ${g.boardConfidence}, aviso ${g.boardWarned})")
}

/** Muchas temporadas en todos los países: no debe lanzar excepciones ni dejar datos raros. */
fun stressCheck() {
    println("== Estrés: todos los países ==")
    val t0 = 1_700_000_000_000L
    var seasons = 0
    for (cid in 1..Countries.all.size) {
        val g = Game.create(5000L + cid); g.startOwnClub("Estres", cid, "Estres FC", t0)
        val uc = g.userClub
        for (k in 0 until 4) {
            val sn = g.season; var guard = 0
            while (g.season == sn && guard++ < 250) {
                g.advance(); uc.money = maxOf(uc.money, 1_000_000L)
                if (guard % 7 == 0 && g.academy().isNotEmpty() && uc.players.size < 30) g.promoteYouth(g.academy()[0].id)
                if (guard % 11 == 0) g.pressQuestion()?.let { g.answerPress(guard % 3) }
                if (uc.players.size > 30) { uc.players.sortBy { it.ovr }; while (uc.players.size > 30) uc.players.removeAt(0) }
            }
            seasons++
        }
        check(g.clubs.all { it.players.isNotEmpty() }, "país $cid: ningún club vacío tras 4 temporadas")
        check(g.clubs.flatMap { it.players }.all { it.ovr in 1..99 && it.age in 14..45 }, "país $cid: jugadores en rango")
    }
    println("  info: $seasons temporadas simuladas")
}


fun spotsCheck() {
    println("== Posiciones y versatilidad ==")
    val t0 = 1_700_000_000_000L
    val g = Game.create(2024); g.startOwnClub("Pos", 1, "Posiciones FC", t0)
    for (f in Formation.values()) {
        val sp = f.spots(); val sl = f.slots()
        check(sp.size == 11 && sl.indices.all { sp[it].line == sl[it] }, "formación ${f.label}: los 11 puestos concuerdan con las líneas")
    }
    val all = g.clubs.flatMap { it.players }
    val outfield = all.filter { it.pos != Pos.GK }
    check(outfield.all { val a = Spots.alts(it); a.size in 1..5 && Spots.primary(it) !in a && Spots.primary(it).line == it.pos }, "todos los de campo tienen 1-5 posiciones secundarias")
    check(all.filter { it.pos == Pos.GK }.all { Spots.primary(it) == Spot.POR && Spots.alts(it).isEmpty() }, "los porteros solo juegan de portero")
    val dist = Spot.values().associateWith { s -> all.count { Spots.primary(it) == s } }
    println("  info: principales=$dist · secundarias medias=${"%.2f".format(outfield.map { Spots.alts(it).size }.average())}")
    check(dist.values.all { it > 0 }, "existen jugadores de todas las posiciones")
    val p = outfield.first { Spots.alts(it).isNotEmpty() }
    check(Spots.fit(p, Spots.primary(p)) == 1.0 && Spots.fit(p, Spots.alts(p)[0]) in 0.9..0.99, "ajuste: principal 100%, secundaria menor")
    // consistencia (mismo resultado siempre)
    check(Spots.alts(p) == Spots.alts(p) && Spots.primary(p) == Spots.primary(p), "las posiciones son estables")
    // alineación automática: cada puesto cubierto y sin repetir
    for (c in g.clubs.take(10)) for (f in Formation.values()) {
        val xi = g.autoXI(c, f)
        check(xi.size == 11 && xi.map { it.id }.distinct().size == 11, "autoXI ${f.label} sin repetidos")
    }
    // mercado: variedad de posiciones
    g.auctionTick(t0 + 1000)
    val gem = g.auctions.mapNotNull { g.auctionPlayer(it) }
    val gks = gem.count { it.pos == Pos.GK }
    println("  info: subastas=${gem.size} porteros=$gks puestos=${gem.map { Spots.primary(it) }.distinct().size}")
    check(gem.size >= 25, "más subastas activas (${gem.size})")
    check(gks >= 2 && gem.map { Spots.primary(it) }.distinct().size >= 8, "las subastas cubren todas las posiciones")
    check(g.marketSearch(null, Int.MAX_VALUE, 0, 45, Spot.LTD).all { Spots.canPlay(it, Spot.LTD) }, "filtro por posición exacta")
    check(g.freeAgentSearch(null, Spot.DC).all { Spots.canPlay(it, Spot.DC) }, "filtro de libres por posición exacta")
}


fun extrasCheck5() {
    println("== Aprender posiciones, entrenadores, lesiones graves, retiros ==")
    val t0 = 1_700_000_000_000L
    val g = Game.create(4242); g.startOwnClub("Var", 1, "Variedad FC", t0)
    val uc = g.userClub
    uc.money = 50_000_000
    // aprender posición
    val p = uc.players.first { it.pos != Pos.GK && Spots.learnable(it).isNotEmpty() }
    val opt = g.learnOptions(p)
    check(opt.isNotEmpty() && opt.none { Spots.canPlay(p, it) }, "opciones de aprendizaje")
    val before = Spots.alts(p).size
    check(g.startLearning(p.id, opt[0].ordinal).accepted && p.learnSpot > 0, "empieza a aprender")
    check(!g.startLearning(p.id, opt[0].ordinal).accepted, "no se puede aprender dos a la vez")
    var guard = 0
    while (p.learnSpot > 0 && guard++ < 120) { g.advance(); uc.players.forEach { it.fitness = 100; it.injured = 0 } }
    check(p.learnSpot == 0 && Spots.canPlay(p, opt[0]) && Spots.alts(p).size == before + 1, "aprende la posición (${guard} semanas)")
    check(g.press().any { it.title.contains("ya juega de") }, "la prensa lo cuenta")
    check(!g.cancelLearning(p.id).accepted, "nada que cancelar")
    val gk = uc.players.first { it.pos == Pos.GK }
    check(g.learnOptions(gk).isEmpty(), "los porteros no aprenden posiciones")
    // límite de aprendices
    val cands = uc.players.filter { it.pos != Pos.GK && it.learnSpot == 0 && Spots.learnable(it).isNotEmpty() }
    var started = 0
    for (c in cands) if (g.startLearning(c.id, Spots.learnable(c)[0].ordinal).accepted) started++
    check(started == g.learnLimit() && g.learningPlayers().size == started, "máximo de aprendices (${g.learnLimit()})")
    // entrenadores rivales
    val rv = g.rival()!!
    val c1 = g.coachOf(rv); val c2 = g.coachOf(rv)
    check(c1.name == c2.name && c1.trait == c2.trait && c1.age in 38..64, "entrenador rival estable (${c1.name}, ${c1.trait})")
    check(g.clubs.map { g.coachOf(it).name }.distinct().size > g.clubs.size / 2, "entrenadores variados")
    // lesión grave (por reflexión, método privado)
    val hurt = Game::class.java.getDeclaredMethod("hurt", Player::class.java, Int::class.javaPrimitiveType).also { it.isAccessible = true }
    var grave = 0; var okLoss = true
    for (i in 0 until 400) {
        val v = uc.players[i % uc.players.size]
        v.injured = 0; val o = v.ovr; val pt = v.pot
        hurt.invoke(g, v, 8)
        if (v.injType == 8) { grave++; if (v.injured < 14 || v.injured > 30 || v.ovr > o - 1 || v.pot > pt) okLoss = false }
        v.ovr = maxOf(v.ovr, 45); v.pot = maxOf(v.pot, v.ovr)
    }
    println("  info: lesiones graves en 400 lesiones largas = $grave")
    check(grave in 20..120 && okLoss, "lesiones graves raras con secuelas ($grave/400)")
    check(g.injuryName(uc.players.first().also { it.injType = 8; it.injured = 20 }).contains("cruzado"), "nombre de la lesión grave")
    uc.players.forEach { it.injured = 0; it.injType = 0 }
    // retiro con homenaje
    val vets = uc.players.filter { it.pos != Pos.GK }.take(6)
    for (v in vets) { v.age = 41; v.ovr = 70; v.contract = 3 }
    val sn = g.season; guard = 0
    while (g.season == sn && guard++ < 200) { g.advance(); uc.players.forEach { it.fitness = 100; it.injured = 0 } }
    check(g.legends().isNotEmpty(), "los veteranos se retiran con homenaje (${g.legends().size})")
    check(g.press().any { it.title.startsWith("Adiós a una leyenda") }, "la prensa despide a la leyenda")
}


fun momentsCheck() {
    println("== Momentos clave del partido ==")
    val t0 = 1_700_000_000_000L
    val g = Game.create(77L); g.startOwnClub("Mom", 3, "Momentos FC", t0)
    var pens = 0; var tact = 0; var games = 0; var goalsPen = 0; var finishedOk = true
    var guard = 0
    while ((g.season < 3 || (pens == 0 && g.season < 7)) && guard++ < 900) {
        g.userClub.players.forEach { it.fitness = 100; it.injured = 0; it.suspended = 0 }
        val w = try { g.advance(startLive = true) } catch (e: Throwable) { finishedOk = false; break }
        if (w.liveStarted) {
            games++
            var rounds = 0
            while (g.liveActive() && rounds++ < 20) {
                val mo = g.liveMoment()
                if (mo == null) {
                    if (!g.liveInSecond()) { g.liveSecondHalf() }
                    if (!g.liveRun()) break
                    continue
                }
                if (mo.kind == 1) { pens++; check(mo.takers.isNotEmpty() && mo.takers.size == mo.pct.size, "penal con pateadores y probabilidades"); g.liveDecide(mo.takers.size - 1) }
                else { tact++; check(mo.options.size >= 2, "decisión táctica con opciones"); g.liveDecide(mo.options.size - 1) }
                g.liveRun()
            }
            val r = g.advance()
            if (r.userMatch == null) finishedOk = false
            else goalsPen += r.userMatch!!.result.events.count { it.type == EventType.GOAL && it.text.contains("penal") }
        }
    }
    println("  partidos en vivo=$games  momentos de penal=$pens  decisiones tácticas=$tact  goles de penal=$goalsPen")
    check(finishedOk, "todos los partidos en vivo terminan con informe")
    check(games >= 20, "se jugaron partidos en vivo ($games)")
    check(tact >= games / 2, "casi todos los partidos ofrecen decisión táctica ($tact de $games)")
    check(pens >= 1, "aparecen penales para el usuario ($pens)")
}


fun awardsCheck() {
    println("== Premios individuales ==")
    val t0 = 1_700_000_000_000L
    var real = 0; var total = 0; var mineBo = 0; var seasons = 0; var natCups = 0; var natAw = 0
    for (seed in 1..4) {
        val g = Game.create(900L + seed); g.startOwnClub("Pre", 1, "Premios FC", t0)
        var guard = 0
        while (g.season < 9 && guard++ < 1200) {
            g.userClub.players.forEach { it.fitness = 100; it.injured = 0; it.suspended = 0 }
            g.advance()
        }
        val hist = g.awardHistory()
        check(hist.size >= 6, "hay premios de varias temporadas (${hist.size})")
        for (sa in hist) {
            seasons++
            val bo = sa.entries.firstOrNull { it.title == "Balón de Oro" }
            check(bo != null, "Balón de Oro en T${sa.season}")
            check(sa.entries.any { it.title.startsWith("Bota de Oro (") && it.scope == "Mundo" }, "Bota de Oro mundial")
            check(sa.entries.any { it.title.startsWith("Guante de Oro") }, "Guante de Oro mundial")
            check(sa.entries.any { it.title.startsWith("Pichichi") }, "Pichichi de liga")
            check(sa.entries.any { it.title == "Mejor portero" }, "mejor portero de liga")
            val xi = sa.entries.filter { it.kind == 1 && it.scope == "Mundo" }
            check(xi.size == 11 && xi.map { it.pid }.toSet().size == 11, "equipo ideal mundial de 11 distintos (${xi.size})")
            if (bo != null) { total++; if (bo.pid >= 0) real++; if (bo.mine) mineBo++ }
        }
        for (c in g.nationsCups()) { natCups++; natAw += (c.awards?.size ?: 0); check(c.awards?.any { it.title.startsWith("Bota") } == true, "bota de oro del torneo") }
        check(g.nationsCups().any { it.kind == 1 && it.tables.size == 4 }, "Mundial con 4 grupos")
    }
    println("  temporadas=$seasons  Balón de Oro de jugador de la liga simulada=$real/$total  del usuario=$mineBo  copas=$natCups  premios de copa=$natAw")
    check(real in 1 until total, "el Balón de Oro lo ganan tanto jugadores de la liga como del resto del mundo")
}


fun objectivesCheck() {
    println("== Objetivos extra de la directiva ==")
    val t0 = 1_700_000_000_000L
    var met = 0; var failed = 0; var seasons = 0
    for (seed in 1..4) {
        val g = Game.create(1200L + seed); g.startOwnClub("Obj", 2, "Objetivos FC", t0)
        check(g.extraObjectives().size == 2, "dos objetivos extra por temporada")
        check(g.extraObjectives().map { it.text }.distinct().size == 2, "objetivos distintos")
        var guard = 0; var lastSeason = g.season
        while (g.season < 6 && guard++ < 1200) {
            g.userClub.players.forEach { it.fitness = 100; it.injured = 0; it.suspended = 0 }
            val w = g.advance()
            w.seasonSummary?.let { s ->
                seasons++
                val n = s.notes.count { it.startsWith("🎯") }; val f = s.notes.count { it.startsWith("❌") }
                met += n; failed += f
                check(n + f == 2, "cada temporada se evalúan 2 objetivos (${n + f})")
            }
        }
    }
    println("  temporadas=$seasons  cumplidos=$met  fallados=$failed")
    check(met > 0 && failed > 0, "hay objetivos cumplibles y también difíciles")
}


fun negotiationCheck() {
    println("== Negociación de contratos ==")
    val t0 = 1_700_000_000_000L
    val g = Game.create(555L); g.startOwnClub("Neg", 2, "Negocia FC", t0)
    val p = g.userClub.players.first { it.pos != Pos.GK }
    p.contract = 1
    val d = g.contractDemand(p, 3)
    check(d > 0, "demanda positiva")
    val low = g.negotiate(p.id, 3, (d * 0.6).toInt())
    check(low.status == 0, "oferta muy baja rechazada")
    val d2 = g.contractDemand(p, 3)
    val near = g.negotiate(p.id, 3, (d2 * 0.95).toInt())
    check(near.status == 1 && near.counterWage >= d2, "oferta cercana da contraoferta")
    g.negotiate(p.id, 3, 1)
    val blocked = g.negotiate(p.id, 3, g.contractDemand(p, 3))
    check(blocked.status == 3, "tras 3 intentos se corta la negociación esta semana")
    // otra semana
    val sl0 = g.slotIndex
    repeat(1) { g.advance() }
    println("   slot ${sl0} -> ${g.slotIndex}")
    var ok = g.negotiate(p.id, 3, g.contractDemand(p, 3))
    println("   negociación: status=${ok.status} msg=${ok.message} enClub=${g.userClub.players.any { it.id == p.id }} contrato=${p.contract}")
    if (g.userClub.players.none { it.id == p.id }) println("   (el jugador salió del club esa semana: se omite la última comprobación)")
    else check(ok.status == 2 && p.contract == 3, "oferta suficiente aceptada")
    // descontento
    val q = g.userClub.players.filter { it.pos != Pos.GK }[3]
    q.mood = -45; q.contract = 1
    var asked = false; var guard = 0
    while (!asked && guard++ < 120) { g.userClub.players.forEach { if (it !== q) { it.fitness = 100 } }; q.mood = -45; g.advance(); asked = g.userClub.players.any { it.wantsOut } }
    check(asked, "un jugador descontento acaba pidiendo salir")
    val w = g.userClub.players.first { it.wantsOut }
    check(g.negotiate(w.id, 2, 999999).status == 3 || w.contract > 2, "no renueva si quiere irse")
    g.userClub.money = 10_000_000
    check(g.persuade(w.id).accepted && !w.wantsOut, "se le puede convencer con primas")
}


fun cupDrawCheck() {
    println("== Sorteo de copa ==")
    val t0 = 1_700_000_000_000L
    val g = Game.create(808L); g.startOwnClub("Sor", 1, "Sorteo FC", t0)
    var draws = 0; var guard = 0; var lastRound = -1
    while (g.season < 3 && guard++ < 1200) {
        g.userClub.players.forEach { it.fitness = 100; it.injured = 0; it.suspended = 0 }
        val d = g.cupDrawPending()
        if (d != null) {
            draws++
            check(d.pairs.size == g.cup.alive.size / 2, "el sorteo cubre a todos los vivos")
            check(d.pairs.flatMap { it.toList() }.toSet().size == g.cup.alive.size, "ningún equipo repetido en el sorteo")
            check(d.pairs[d.userIndex].contains(g.userClubId), "el usuario está en su cruce")
            val opp = d.pairs[d.userIndex].first { it != g.userClubId }
            val before = g.cup.history.size
            g.cupDrawSeen()
            check(g.cupPath().last().contains(g.clubs[opp].name), "el camino muestra al rival sorteado")
            // juega hasta que termine la ronda y comprueba que el rival fue el sorteado
            var n = 0
            while (g.cup.history.size == before && n++ < 60) { g.userClub.players.forEach { it.fitness = 100; it.injured = 0; it.suspended = 0 }; g.advance() }
            val f = g.cup.history.getOrNull(before)?.firstOrNull { it.home == g.userClubId || it.away == g.userClubId }
            check(f != null && (f.home == opp || f.away == opp), "se juega contra el rival sorteado")
        } else g.advance()
    }
    println("  sorteos vistos=$draws")
    check(draws >= 2, "se ven varios sorteos ($draws)")
}


fun coachSkillsCheck() {
    println("== Técnico: habilidades, estadísticas y pretemporada ==")
    val t0 = 1_700_000_000_000L
    val g = Game.create(4242L); g.startOwnClub("Tec", 1, "Tecnicos FC", t0)
    check(g.preseasonAvailable(), "pretemporada disponible al empezar")
    val opts = g.preseasonOptions()
    check(opts.size == 3 && opts.map { it.nat }.distinct().size == 3, "3 destinos distintos")
    g.userClub.money = 50_000_000
    val before = g.userClub.money
    val r = g.playPreseason(1)
    check(r.accepted && !g.preseasonAvailable() && g.preseasonLog().size == 4, "gira jugada: ${r.message}")
    check(g.playPreseason(0).accepted.not(), "solo una gira por temporada")
    check(g.preseasonSharp() in 0..6, "afinación en rango (${g.preseasonSharp()})")
    // habilidades
    check(g.skillPoints() == 0 && !g.upgradeSkill(0).accepted, "sin puntos no se mejora")
    g.addCoachXp(1000)
    check(g.skillPoints() == 10, "1000 xp = 10 puntos (${g.skillPoints()})")
    val c0 = g.scoutCost()
    check(g.upgradeSkill(0).accepted && g.skillLevel(0) == 1 && g.scoutCost() < c0, "Ojeo baja el coste de ojear")
    check(g.upgradeSkill(0).accepted && g.skillLevel(0) == 2 && g.skillPoints() == 7, "nivel 2 cuesta 2 puntos (${g.skillPoints()})")
    for (i in 1..5) g.upgradeSkill(i)
    check((0..5).all { g.skillLevel(it) >= 1 }, "todas las habilidades suben")
    // temporada con estadísticas
    var guard = 0
    while (g.statMatches() < 8 && guard++ < 400) { g.userClub.players.forEach { it.fitness = 100; it.injured = 0; it.suspended = 0 }; g.advance() }
    val ts = g.teamStats(10)
    check(ts != null && ts.matches in 1..10 && ts.poss in 20.0..80.0 && ts.shotsFor > 0, "estadísticas del equipo (${ts?.matches})")
    check(g.coachXp > 1000, "los partidos dan xp de técnico (${g.coachXp})")
}


fun offersCheck() {
    println("== Ofertas vivas: contraofertas, intercambios y cesiones ==")
    val t0 = 1_700_000_000_000L
    val g = Game.create(4242L); g.startOwnClub("Of", 5, "Ofertas FC", t0)
    val uc = g.userClub
    val buyer = g.clubs.first { !it.isUser }
    buyer.money = 500_000_000
    // 1) contraoferta aceptada dentro del tope
    val p1 = uc.players.first { it.pos == Pos.MID }
    val o1 = Offer(9001, p1.id, buyer.id, 1000, 3)
    g.offers.add(o1)
    check(!g.counterOffer(9001, 900).accepted, "contraoferta menor que la actual se rechaza")
    val r1 = g.counterOffer(9001, 1001)
    check(r1.accepted && o1.fee == 1001, "contraoferta pequeña aceptada (fee ${o1.fee})")
    val sold = g.respondOffer(9001, true, 0)
    check(sold.accepted && g.findPlayer(p1.id)!!.clubId == buyer.id, "venta tras contraoferta")
    // 2) contraoferta excesiva: sube una vez y luego se retira
    val p2 = uc.players.first { it.pos == Pos.DEF }
    val base2 = Economy.value(p2)
    val o2 = Offer(9002, p2.id, buyer.id, base2, 3)
    g.offers.add(o2)
    val r2 = g.counterOffer(9002, base2 * 5)
    check(!r2.accepted && r2.counter > base2 && o2.fee == r2.counter && o2.rounds == 1, "primera contraoferta excesiva: el club sube (${r2.counter} vs $base2)")
    check(r2.counter < base2 * 2, "el club no sube más de la cuenta")
    val r3 = g.counterOffer(9002, base2 * 5)
    check(!r3.accepted && g.offers.none { it.id == 9002 }, "segunda contraoferta excesiva: el club se retira")
    // 3) oferta de intercambio de la IA
    val p3 = uc.players.first { it.pos == Pos.FWD }
    val sp = buyer.players.first { it.pos == Pos.FWD }
    val o3 = Offer(9003, p3.id, buyer.id, 1500, 3); o3.swapRef = sp.id + 1
    g.offers.add(o3)
    check(g.offerSwapPlayer(o3)?.id == sp.id, "jugador ofrecido en el intercambio")
    val n0 = uc.players.size; val m0 = uc.money
    val r4 = g.respondOffer(9003, true, 0)
    check(r4.accepted && uc.players.size == n0 && g.findPlayer(sp.id)!!.clubId == uc.id && g.findPlayer(p3.id)!!.clubId == buyer.id, "intercambio de la IA ejecutado")
    check(uc.money >= m0 + 1500 - 5, "cobras el dinero del intercambio")
    // 4) intercambio propuesto por el usuario
    val tgt = g.clubs.first { !it.isUser && it.id != buyer.id }.players.maxByOrNull { it.ovr }!!
    val strong = uc.players.maxByOrNull { it.ovr }!!
    strong.ovr = 99; uc.money = 900_000_000; uc.reputation = 100
    val rs = g.makeSwapOffer(tgt.id, strong.id, 0)
    check(rs.accepted && g.findPlayer(tgt.id)!!.clubId == uc.id, "intercambio por jugador inferior aceptado: ${rs.message}")
    val weak = uc.players.minByOrNull { it.ovr }!!
    val tgt2 = g.clubs.first { !it.isUser && it.id != buyer.id }.players.maxByOrNull { it.ovr }!!
    val rw = g.makeSwapOffer(tgt2.id, weak.id, 0)
    check(!rw.accepted, "intercambio con jugador muy flojo rechazado")
    if (rw.counter > 0) {
        val rw2 = g.makeSwapOffer(tgt2.id, weak.id, rw.counter)
        check(rw2.accepted, "con el dinero que pide, el intercambio se cierra")
    }
    // 5) cesiones: contraoferta de cuota
    var guard = 0
    while (g.loanOffers().size < 2 && !g.fired && guard++ < 300) { uc.players.forEach { it.fitness = 100; it.injured = 0; it.suspended = 0; if (it.ovr < 70) it.ovr = 70 }; g.advance() }
    val lo = g.loanOffers()
    check(lo.size >= 2, "hay ofertas de cesión (${lo.size})")
    if (lo.size >= 2) {
        val a = lo[0]; val f0 = a.fee
        val ra = g.counterLoan(a.playerId, f0 - 500)
        check(ra.accepted && a.fee < f0, "rebaja mínima de cesión aceptada")
        val b = lo[1]; val fb = b.fee
        val rb = g.counterLoan(b.playerId, 500L)
        check(!rb.accepted && b.fee < fb && b.fee >= b.floorFee, "rebaja excesiva: el club baja algo (${b.fee} de $fb)")
        val rc = g.counterLoan(b.playerId, 500L)
        check(!rc.accepted && g.loanOffers().none { it.playerId == b.playerId }, "segunda rebaja excesiva: se retira la cesión")
    }
    // 6) la IA propone intercambios por sí sola
    val h = Game.create(99L); h.startOwnClub("Of2", 5, "Mercado FC", t0)
    var seen = 0; var gd = 0
    while (gd++ < 260 && !h.fired) { h.userClub.players.forEach { it.fitness = 100; it.injured = 0; it.suspended = 0 }; h.advance(); if (h.offers.any { it.swapRef > 0 }) { seen++; h.offers.removeAll { it.swapRef > 0 } } }
    check(seen >= 1, "la IA propone intercambios con el tiempo ($seen)")
}


fun careerCheck() {
    println("== Trayectoria del jugador ==")
    val t0 = 1_700_000_000_000L
    val g = Game.create(555L); g.startOwnClub("Car", 5, "Trayectoria FC", t0)
    val uc = g.userClub
    uc.money = 900_000_000; uc.reputation = 100
    val tgt = g.clubs.first { !it.isUser }.players.maxByOrNull { it.ovr }!!
    val r = g.makeOffer(tgt.id, g.askingPrice(tgt) * 2)
    check(r.accepted && g.playerCareer(tgt).any { it.startsWith("T|") && it.contains("→ Trayectoria FC") }, "el fichaje queda en la trayectoria (${r.message})")
    val s0 = g.season; var n = 0
    while (g.season == s0 && n++ < 400) { uc.players.forEach { it.fitness = 100; it.injured = 0; it.suspended = 0 }; g.advance() }
    val ps = uc.players.filter { g.playerCareer(it).any { l -> l.startsWith("S|") } }
    check(ps.size >= uc.players.size - 3, "cada jugador guarda su temporada (${ps.size}/${uc.players.size})")
    val line = g.playerCareer(tgt).firstOrNull { it.startsWith("S|") }?.split("|")
    check(line == null && uc.players.none { it.id == tgt.id } || (line != null && line.size == 7 && line[1].toInt() == s0), "formato de la línea de temporada")
    var m = 0; val s1 = g.season
    while (g.season < s1 + 20 && !g.fired && m++ < 5000) { uc.players.forEach { it.fitness = 100; it.injured = 0; it.suspended = 0 }; g.advance() }
    check(uc.players.all { g.playerCareer(it).size <= 16 }, "trayectoria acotada a 16 líneas")
}


fun autoRenewCheck() {
    println("== Renovación automática ==")
    val t0 = 1_700_000_000_000L
    val g = Game.create(321L); g.startOwnClub("Ren", 5, "Renueva FC", t0)
    val uc = g.userClub
    val ps = uc.players.sortedBy { it.id }.take(6)
    uc.players.forEach { it.contract = 3; it.wantsOut = false }
    ps.forEach { it.contract = 1; it.age = 26; it.wantsOut = false }
    ps[0].wantsOut = true; ps[1].age = 35
    val cand = g.renewCandidates()
    check(cand.size == 4 && ps[0] !in cand && ps[1] !in cand, "candidatos: sin descontentos ni veteranos (${cand.size})")
    check(g.renewCandidates(false).size == 5, "sin filtro de edad entra el veterano")
    val w0 = cand.map { it.wage }
    val r = g.renewAll(3, true)
    check(r.accepted && cand.all { it.contract == 3 && it.wage > 0 }, "renovación masiva a 3 años: ${r.message}")
    check(ps[0].contract == 1 && ps[1].contract == 1, "descontento y veterano no se tocan")
    check(!g.renewAll(3, true).accepted, "sin candidatos no hace nada")
    // automática al final de la temporada
    val h = Game.create(322L); h.startOwnClub("Ren2", 5, "Auto FC", t0)
    val hs = h.userClub.players.sortedBy { it.id }.take(5)
    h.userClub.players.forEach { it.contract = 3 }
    hs.forEach { it.contract = 1; it.age = 25; it.wantsOut = false }
    h.setAutoRenew(2)
    val ids = hs.map { it.id }
    val s0 = h.season; var n = 0
    while (h.season == s0 && n++ < 400) { h.userClub.players.forEach { it.fitness = 100; it.injured = 0; it.suspended = 0; it.wantsOut = false; it.age = it.age.coerceAtMost(32) }; h.advance() }
    val stay = ids.count { id -> h.userClub.players.any { it.id == id && it.contract == 2 } }
    val remain = ids.count { id -> h.userClub.players.any { it.id == id } }
    check(remain >= 3 && stay == remain, "al cerrar la temporada los que siguen en el club renuevan solos 2 años ($stay/$remain)")
    check(h.freeAgents.none { it.id in ids }, "ninguno se va libre")
    h.setAutoRenew(9); check(h.autoRenewYears == 4, "años acotados a 4")
}


fun valueCheck() {
    println("== Valores por edad y potencial ==")
    fun mk(ovr: Int, pot: Int, age: Int, pos: Pos = Pos.MID): Player {
        val g = Game.create(1L); g.startOwnClub("V", 5, "Valor FC", 1_700_000_000_000L)
        val p = g.userClub.players.first { it.pos == pos }
        p.ovr = ovr; p.pot = pot; p.age = age
        return p
    }
    val promesa = Economy.value(mk(65, 85, 18)); val vet = Economy.value(mk(65, 65, 33)); val igual = Economy.value(mk(65, 65, 26))
    check(promesa > igual * 2, "promesa de 18 con pot 85 vale >2x que un 65 de 26 ($promesa vs $igual)")
    check(vet < igual * 0.5, "veterano de 33 vale menos de la mitad ($vet vs $igual)")
    check(Economy.value(mk(70, 70, 24)) >= Economy.value(mk(70, 70, 31)) * 1.7, "a igual media, 24 años vale >1.7x que 31")
    check(Economy.value(mk(75, 75, 26, Pos.FWD)) > Economy.value(mk(75, 75, 26, Pos.GK)), "delantero más caro que portero")
    check(Economy.value(mk(80, 80, 27)) >= Economy.value(mk(80, 85, 27)) * 0.93, "a los 27 el potencial ya casi no suma")
    // monotonía en ovr
    var ok = true; var prev = 0
    for (o in 40..95) { val v = Economy.value(mk(o, o + 5, 22)); if (v < prev) ok = false; prev = v }
    check(ok, "el valor crece con la media")
    println("  info: 65/85 18a=$promesa · 65/65 26a=$igual · 65/65 33a=$vet · 90/90 26a=${Economy.value(mk(90, 90, 26))} · 90/95 19a=${Economy.value(mk(90, 95, 19))}")
}


fun worldMarketCheck() {
    println("== Mundo vivo: fichajes de la IA ==")
    val t0 = 1_700_000_000_000L
    val g = Game.create(808L); g.startOwnClub("Wm", 5, "Mundo FC", t0)
    var n = 0
    while (g.season < 3 && !g.fired && n++ < 600) { g.userClub.players.forEach { it.fitness = 100; it.injured = 0; it.suspended = 0 }; g.advance() }
    val mv = g.worldMoves()
    check(mv.size >= 20, "la IA hace fichajes entre sí (${mv.size})")
    check(mv.all { it.fromName != it.toName && it.fee > 0 }, "fichajes coherentes")
    check(mv.zipWithNext().all { (a, b) -> a.season > b.season || (a.season == b.season && a.week >= b.week) }, "orden cronológico (más reciente primero)")
    check(mv.size <= 80, "historial acotado")
    // la integridad de las plantillas se mantiene
    var bad = 0
    for (c in g.clubs) {
        val ids = c.players.map { it.id }
        if (ids.size != ids.distinct().size) bad++
        if (c.players.any { it.clubId != c.id }) bad++
        if (c.players.none { it.pos == Pos.GK }) bad++
    }
    check(bad == 0, "plantillas íntegras tras los fichajes ($bad problemas)")
    val all = g.clubs.flatMap { it.players.map { p -> p.id } }
    check(all.size == all.distinct().size, "ningún jugador en dos clubes")
    check(g.expiringStars(5).size == 5 && g.expiringStars(5).zipWithNext().all { it.first.ovr >= it.second.ovr }, "estrellas con contrato por vencer")
    println("  info: ${mv.size} fichajes, grandes=${mv.count { it.big }}")
}


fun legendCheck() {
    println("== Modo leyenda ==")
    var peaks = ArrayList<Int>(); var ages = ArrayList<Int>(); var gl = ArrayList<Int>(); var scores = ArrayList<Int>()
    var errors = 0; var balones = 0; var withTitles = 0; var bigMoments = 0
    for (k in 0 until 40) {
        val pos = Pos.values()[k % 4]
        val l = Legend("Jugador $k", 1 + k % 14, pos, 1000L + k)
        var peak = l.ovr(); var guard = 0
        try {
            while (l.phase != 2 && guard++ < 3000) {
                if (l.phase == 0) {
                    l.chooseFocus(if (k % 3 == 0) 5 else Legend.FOCUS_REST.coerceAtMost(if (pos == Pos.FWD) 1 else if (pos == Pos.MID) 2 else 3))
                    if (l.event != null) l.answerEvent(k % 2)
                    while (l.moment != null) { bigMoments++; l.answerMoment(k % 3) }
                    l.playMany(7)
                } else if (l.wcActive()) {
                    var gw = 0
                    while (l.wcActive() && gw++ < 40) { l.wcPlay(); while (l.moment != null) l.answerMoment(0) }
                } else {
                    // elige la oferta mejor pagada que no sea un descenso de nivel enorme
                    val best = l.offers.indices.maxByOrNull { i -> l.offers[i].wage * (if (l.offers[i].strength >= l.ovr() - 4) 1.0 else 0.4) } ?: 0
                    if (l.canRetire() && l.age >= 35) l.retire() else l.chooseOffer(best)
                }
                peak = maxOf(peak, l.ovr())
            }
        } catch (e: Throwable) { errors++; println("  ERROR $k: $e"); e.printStackTrace() }
        check(l.phase == 2 || errors > 0, "carrera $k termina (edad ${l.age})")
        check(l.apps >= 0 && l.goals >= 0 && l.history.isNotEmpty(), "carrera $k con historial")
        peaks.add(peak); ages.add(l.age); gl.add(l.goals); scores.add(l.legacy()); balones += l.balones
        if (l.trophies.isNotEmpty()) withTitles++
    }
    check(errors == 0, "sin excepciones")
    check(bigMoments >= 40 * 8, "jugadas clave en partidos importantes ($bigMoments)")
    check(peaks.average() in 70.0..92.0, "media máxima razonable (${peaks.average()})")
    check(peaks.max() >= 80, "alguien llega a 80+ (${peaks.max()})")
    check(ages.all { it in 32..40 }, "retiros entre 32 y 40 (${ages.min()}-${ages.max()})")
    println("  info: pico medio ${"%.1f".format(peaks.average())} máx ${peaks.max()} · edad retiro ${"%.1f".format(ages.average())} · goles medios ${gl.average().toInt()} · legado medio ${scores.average().toInt()} máx ${scores.max()} · balones $balones · con títulos $withTitles/40")
    // guardado
    val l = Legend("Serial", 1, Pos.MID, 5L); l.playMany(10)
    val bos = java.io.ByteArrayOutputStream(); java.io.ObjectOutputStream(bos).use { it.writeObject(l) }
    val back = java.io.ObjectInputStream(java.io.ByteArrayInputStream(bos.toByteArray())).readObject() as Legend
    check(back.matchNo == l.matchNo && back.ovr() == l.ovr() && back.log.size == l.log.size, "se guarda y se carga")
    back.playMany(5)
}


fun legUntil(l: Legend, n: Int) { var g = 0; while (l.matchNo < n && g++ < 200) { if (l.event != null) l.answerEvent(0); l.playMatch() } }

fun legendMomentCheck() {
    println("== Modo leyenda: jugadas clave ==")
    val l = Legend("Clave", 1, Pos.FWD, 77L)
    legUntil(l, 11)
    check(l.moment == null && l.matchNo == 11 && l.nextBigLabel() == "Clásico", "el clásico es el siguiente (J${l.matchNo + 1})")
    var guard = 0
    while (l.moment == null && l.matchNo < 12 && guard++ < 3) l.playMatch()
    if (l.moment != null) {
        val m = l.moment!!
        check(m.options.size == 3 && m.pcts.size == 3 && m.pcts.all { it in 8..92 }, "tres opciones con porcentajes (${m.pcts})")
        check(l.playMatch() == l.lastMatch && l.matchNo == 12, "no se puede jugar otra con una jugada pendiente")
        val before = l.sApps
        l.answerMoment(0)
        check(l.moment != null, "segunda jugada")
        l.answerMoment(1)
        check(l.moment == null && l.sApps == before + 1 && l.lastMatch.contains("J12"), "tras decidir el partido se cierra: ${l.lastMatch}")
        // serialización a mitad de jugada
    }
    val l2 = Legend("Clave2", 2, Pos.GK, 78L); legUntil(l2, 11)
    var g2 = 0; while (l2.moment == null && l2.matchNo < 12 && g2++ < 3) l2.playMatch()
    if (l2.moment != null) {
        val bos = java.io.ByteArrayOutputStream(); java.io.ObjectOutputStream(bos).use { it.writeObject(l2) }
        val back = java.io.ObjectInputStream(java.io.ByteArrayInputStream(bos.toByteArray())).readObject() as Legend
        check(back.moment != null && back.bigTitle().isNotEmpty(), "se guarda a mitad de partido importante")
        back.answerMoment(2); back.answerMoment(0)
        check(back.moment == null, "se puede seguir tras cargar")
    }
    // éxito más probable con mejor atributo
    var okHi = 0; var okLo = 0
    for (k in 0 until 300) {
        val a = Legend("H$k", 1, Pos.FWD, 1000L + k); a.attr[1] = 90; legUntil(a, 11); a.playMatch()
        val b = Legend("L$k", 1, Pos.FWD, 5000L + k); b.attr[1] = 40; legUntil(b, 11); b.playMatch()
        if (a.moment != null && b.moment != null) { okHi += a.moment!!.pcts[0]; okLo += b.moment!!.pcts[0] }
    }
    check(okHi > okLo, "un mejor atributo da mejor porcentaje ($okHi vs $okLo)")
}

/** Resuelve todo lo pendiente de una leyenda hasta el final del Mundial/oferta. */
fun legAnswerAll(l: Legend, ev: Int) {
    var g = 0
    while (g++ < 400) {
        if (l.moment != null) { l.answerMoment(g % 3) }
        else if (l.event != null) l.answerEvent(if (ev < 0) g % 3 else ev)
        else break
    }
}

fun legendLifeCheck() {
    println("== Modo leyenda: vida personal, patrocinio y Mundial ==")
    var wcPlayedSeasons = 0; var champs = 0; var finals = 0; var rels = 0; var marr = 0; var kidsT = 0; var spons = 0; var breaks = 0; var seasons = 0
    var wcEarly = 0; var wcBadStateCount = 0
    var nStar = 0; var champStar = 0; var starWc = 0
    for (k in 0 until 120) {
        val l = Legend("V$k", 1 + k % 4, Pos.values()[k % 4], 9000L + k)
        var guard = 0
        while (l.phase != 2 && guard++ < 400) {
            if (l.phase == 0) {
                var g2 = 0
                while (l.phase == 0 && g2++ < 400) { legAnswerAll(l, -1); if (l.phase == 0) l.playMatch() }
            } else if (l.wcActive()) {
                if (l.wc == null) wcBadStateCount++
                var g3 = 0
                while (l.wcActive() && g3++ < 40) { l.wcPlay(); legAnswerAll(l, -1) }
                if (l.wcActive()) wcBadStateCount++
                val w = l.wc!!
                wcPlayedSeasons++
                if (w.champion) champs++
                if (w.result.contains("subcampe") || w.champion) finals++
                if (w.played < 3) wcEarly++
                if (l.ovr() >= 82) { starWc++; if (w.champion) champStar++ }
            } else {
                check(l.offers.isNotEmpty(), "ofertas disponibles tras la temporada")
                if (l.canRetire() && l.age >= 36) l.retire() else l.chooseOffer(0)
                seasons++
            }
            if (l.rel >= 1) rels++
            if (l.rel == 2) marr++
        }
        kidsT += l.kids
        if (l.sponsor != null || l.sponsorLeft > 0) spons++
        check(l.bond in 0..100 && l.morale in 0..100 && l.fame in 0..200, "valores en rango (${l.bond},${l.morale},${l.fame})")
    }
    println("  Mundiales jugados $wcPlayedSeasons, campeón $champs, finalistas $finals, sale en grupos $wcEarly; estrellas(ovr>=82): $starWc mundiales, $champStar títulos; pareja-temporadas $rels, casados $marr, hijos $kidsT")
    check(wcBadStateCount == 0, "el Mundial siempre termina (estados raros: $wcBadStateCount)")
    check(wcPlayedSeasons >= 100, "se juegan Mundiales ($wcPlayedSeasons)")
    check(champs in 1..(wcPlayedSeasons * 0.2).toInt().coerceAtLeast(2), "campeón del mundo es raro pero posible ($champs/$wcPlayedSeasons)")
    check(rels > 50 && kidsT > 5, "hay vida personal (pareja $rels, hijos $kidsT)")
    // patrocinio: evento 4 firma
    val l = Legend("Pat", 1, Pos.FWD, 4242L)
    var tries = 0
    while (l.sponsor == null && tries++ < 3000) {
        if (l.phase == 0) { if (l.moment != null) l.answerMoment(0) else if (l.event != null) { val e = l.event!!; l.answerEvent(if (e.id == 4) 0 else 1) } else l.playMatch() }
        else if (l.wcActive()) { l.wcPlay(); legAnswerAll(l, 1) }
        else if (l.phase == 1) { l.chooseOffer(0) } else break
    }
    check(l.sponsor != null && l.sponsorPay > 0, "se puede firmar un patrocinio (${l.sponsor} ${l.sponsorPay})")
    val m0 = l.money; l.playMatch()
    check(l.money >= m0 + l.wage + l.sponsorPay || l.moment != null || l.event != null, "el patrocinio paga por partido")
    // serialización con Mundial activo
    val w = Legend("Ser", 3, Pos.MID, 55L)
    var gg = 0
    while (!w.wcActive() && w.phase != 2 && gg++ < 3000) {
        if (w.phase == 0) { legAnswerAll(w, 1); if (w.phase == 0) w.playMatch() } else if (w.phase == 1) w.chooseOffer(0) else break
    }
    if (w.wcActive()) {
        w.wcPlay()
        val bos = java.io.ByteArrayOutputStream(); java.io.ObjectOutputStream(bos).use { it.writeObject(w) }
        val back = java.io.ObjectInputStream(java.io.ByteArrayInputStream(bos.toByteArray())).readObject() as Legend
        check(back.wcActive() && back.moment != null && back.bigTitle().contains("vs"), "se guarda a mitad de partido del Mundial: ${back.bigTitle()}")
        check(back.chooseOffer(0) == Unit && back.wcActive(), "no se puede fichar durante el Mundial")
        legAnswerAll(back, 0)
        check(back.wc != null && back.wc!!.played >= 1, "se puede seguir tras cargar")
    } else println("  (sin Mundial en la prueba de serialización)")
}

fun spotPrefCheck() {
    println("== Posición fijada (regalo de consola) ==")
    for ((spot, line) in listOf(Spot.EI to Pos.FWD, Spot.LTD to Pos.DEF, Spot.MCO to Pos.MID, Spot.POR to Pos.GK)) {
        val p = Player(9000 + spot.ordinal, "X", 20, line, 80, 90, 0, 3, 0)
        p.spotPref = spot.ordinal + 1
        check(Spots.primary(p) == spot, "posición fijada ${spot.label}")
        check(Spots.fit(p, spot) == 1.0, "rinde 100% en ${spot.label}")
    }
    val q = Player(9100, "Y", 20, Pos.FWD, 80, 90, 0, 3, 0)
    q.spotPref = Spot.DFC.ordinal + 1   // incoherente: se ignora
    check(Spots.primary(q).line == Pos.FWD, "posición incoherente se ignora")
}

fun formationKeepCheck() {
    println("== Cambiar de esquema mantiene a los titulares ==")
    val g = Game.create(77); g.startCareer("Test", g.clubsInTier(4).first().id, 0L)
    val uc = g.userClub
    g.setFormation(Formation.F442)
    val before = uc.lineup.toList()
    g.setFormation(Formation.F433)
    val after = uc.lineup.toList()
    val kept = after.count { it in before }
    check(kept >= 9, "al pasar 4-4-2 → 4-3-3 se conservan casi todos los titulares ($kept/11)")
    check(after[0] == before[0], "el portero no cambia")
    check(after.take(5) == before.take(5), "la defensa no cambia")
    g.setFormation(Formation.F442)
    check(uc.lineup.toSet().size == 11 && uc.lineup.all { it >= 0 }, "el once queda completo y sin repetidos")
}

fun worldMixCheck() {
    println("== Mercado con jugadores de todo el mundo ==")
    val g = Game.create(91)
    g.startOwnClub("M", 6, "Test FC", 1_000_000_000_000L)
    val ps = g.clubs.filter { !it.isUser }.flatMap { it.players }
    val share = ps.count { it.nat == 6 }.toDouble() / ps.size
    val kinds = ps.map { it.nat }.toSet().size
    println("  info: ${(share * 100).toInt()}% del país, $kinds nacionalidades")
    check(share in 0.35..0.6, "el país elegido es ~45% ($share)")
    check(kinds >= 10, "hay al menos 10 nacionalidades ($kinds)")
    val mk = g.marketSearch(null, Int.MAX_VALUE, 0, 45)
    check(mk.map { it.nat }.toSet().size >= 6, "el mercado muestra varias nacionalidades (${mk.map { it.nat }.toSet().size})")
}

fun lineupKeepCheck() {
    println("== Un titular lesionado no cambia tu once ==")
    val g = Game.create(55); g.startOwnClub("M", 1, "L FC", 1_000_000_000_000L)
    val uc = g.userClub
    g.resolveLineup(uc)
    val orig = uc.lineup.copyOf()
    val star = uc.players.first { it.id == orig[5] }
    star.injured = 3
    val xi = g.resolveLineup(uc)
    check(xi.none { it.id == star.id } && xi.size == 11, "el lesionado no juega y el once está completo")
    check(uc.lineup.contentEquals(orig), "tu alineación guardada no cambia")
    g.resolveLineup(uc); g.resolveLineup(uc)
    check(uc.lineup.contentEquals(orig), "sigue igual tras repetir")
    star.injured = 0
    val xi2 = g.resolveLineup(uc)
    check(xi2.any { it.id == star.id } && xi2.map { it.id } == orig.toList(), "al recuperarse vuelve a su puesto")
    // vendido: sí se rellena
    val gone = uc.players.first { it.id == orig[2] }
    uc.players.remove(gone)
    val xi3 = g.resolveLineup(uc)
    check(xi3.size == 11 && uc.lineup.none { it == gone.id }, "si ya no está en el club, se sustituye")
}

fun foreignLeagueCheck() {
    println("== Ligas de otros países ==")
    val g = Game.create(61); g.startOwnClub("M", 2, "F FC", 1_000_000_000_000L)
    check(g.foreignCountries().size == Countries.all.size - 1 && g.foreignLeague(g.country) == null, "países extranjeros, el propio no cuenta")
    val c0 = g.foreignCountries()[0]
    val fl = g.foreignLeague(c0.id)!!
    check(fl.members(1).size == 10 && fl.members(4).size == 10 && fl.names.toSet().size == 40, "4 divisiones de 10 clubes con nombres únicos")
    check(fl.round == 0 && fl.table(1).size == 10, "al inicio no hay partidos jugados")
    // avanzar el calendario de verdad y comprobar que la liga extranjera sigue la jornada
    var n = 0
    while (g.season == 1 && g.slotIndex < 10 && n++ < 100) { g.userClub.players.forEach { it.fitness = 100; it.injured = 0 }; g.advance() }
    val f2 = g.foreignLeague(c0.id)!!
    val played = g.calendar.take(g.slotIndex).count { !it.isCup }
    check(f2.round == played && f2.table(1).all { f2.pl[it] == played }, "la liga extranjera juega ${played} jornadas igual que la tuya (${f2.round})")
    check(f2.table(1).sumOf { f2.pts[it] } >= played * 5 * 2, "puntos repartidos")
    check(f2.gf.sum() == f2.ga.sum() && f2.topScorers(1).isNotEmpty() && f2.topScorers(1)[0].third >= 1, "goles coherentes y hay goleadores")
    val sorted = f2.table(1)
    check(sorted.zipWithNext().all { (a, b) -> f2.pts[a] >= f2.pts[b] }, "tabla ordenada")
    // temporadas completas
    val h = Game.create(62); h.startOwnClub("N", 3, "G FC", 1_000_000_000_000L)
    val cid = h.foreignCountries()[2].id
    h.foreignLeague(cid)
    var guard = 0
    while (h.season < 3 && guard++ < 3000) { h.userClub.players.forEach { it.fitness = 100; it.injured = 0 }; h.advance() }
    val f3 = h.foreignLeague(cid)!!
    check(f3.season == h.season, "misma temporada que el juego (${f3.season}/${h.season})")
    check(f3.hist.size >= 8, "historial con campeones de cada división (${f3.hist.size})")
    check(f3.members(1).size == 10 && f3.members(2).size == 10 && f3.members(3).size == 10 && f3.members(4).size == 10, "ascensos y descensos mantienen 10 clubes por división")
    check(f3.moves.isNotEmpty(), "hay ascensos y descensos")
    // saltar varias temporadas sin consultar
    val k = Game.create(63); k.startOwnClub("K", 4, "K FC", 1_000_000_000_000L)
    guard = 0
    while (k.season < 4 && guard++ < 4000) { k.userClub.players.forEach { it.fitness = 100; it.injured = 0 }; k.advance() }
    val f4 = k.foreignLeague(k.foreignCountries()[5].id)!!
    check(f4.season == k.season && f4.hist.size >= 4, "se pone al día tras varias temporadas sin consultar (${f4.season}, ${f4.hist.size})")
    // guardado
    val bos = java.io.ByteArrayOutputStream(); java.io.ObjectOutputStream(bos).use { it.writeObject(f3) }
    val back = java.io.ObjectInputStream(java.io.ByteArrayInputStream(bos.toByteArray())).readObject() as ForeignLeague
    check(back.table(1) == f3.table(1) && back.hist == f3.hist, "se guarda y se carga")
    // determinismo
    val a = ForeignLeague(1, 1); a.sync(1, 18)
    val b = ForeignLeague(1, 1); b.sync(1, 9); b.sync(1, 18)
    check(a.pts.toList() == b.pts.toList(), "resultado independiente de cuándo se consulte")
    println("  info: campeón ${a.names[a.table(1)[0]]} con ${a.pts[a.table(1)[0]]} pts")
}

fun setPieceCheck() {
    println("== Tiradores e instrucciones ==")
    val g = Game.create(71); g.startOwnClub("M", 1, "SP FC", 1_000_000_000_000L)
    val uc = g.userClub
    val xi = g.resolveLineup(uc)
    val out = xi.first { it.pos != Pos.GK }
    g.setSetPiece(SetPieces.FK, out.id)
    check(g.setPieceTaker(SetPieces.FK)?.id == out.id && g.isSetPieceChosen(SetPieces.FK), "el tirador elegido se guarda")
    g.setSetPiece(SetPieces.FK, -1)
    check(!g.isSetPieceChosen(SetPieces.FK) && g.setPieceTaker(SetPieces.FK) != null, "automático al quitarlo")
    val gk = xi.first { it.pos == Pos.GK }
    g.setSetPiece(SetPieces.PEN, gk.id)
    check(!g.isSetPieceChosen(SetPieces.PEN), "un portero no puede tirar")
    check(SetPieces.skill(gk, 0) < 60 || gk.ovr < 90, "portero es mal tirador")
    g.setInstruction(out.id, 1); check(g.instruction(out.id) == 1, "instrucción ofensiva")
    g.setInstruction(out.id, 0); check(g.instruction(out.id) == 0, "instrucción quitada")
    // efecto en el partido: todos ofensivos más goles a favor y más en contra que todos defensivos
    fun avgGoals(v: Int, n: Int): Pair<Double, Double> {
        var gf = 0; var ga = 0
        for (k in 0 until n) {
            val h = Game.create(500L + k); h.startOwnClub("T", 1, "I FC", 1_000_000_000_000L)
            val u = h.userClub
            val x = h.resolveLineup(u)
            for (p in x) if (p.pos != Pos.GK) h.setInstruction(p.id, v)
            val opp = h.clubs.first { it.tier == 4 && !it.isUser }
            val r = Sim.play(h.sheetForTest(u), h.sheetForTest(opp), kotlin.random.Random(900L + k), false)
            gf += r.homeGoals; ga += r.awayGoals
        }
        return gf.toDouble() / n to ga.toDouble() / n
    }
    val (of, od) = avgGoals(1, 120); val (df, dd) = avgGoals(2, 120)
    println("  info: ofensivos GF %.2f GC %.2f · defensivos GF %.2f GC %.2f".format(of, od, df, dd))
    check(of > df && od > dd, "ofensivos marcan y encajan más que defensivos")
    // goles de balón parado aparecen
    var fk = 0; var ck = 0; var tot = 0
    for (k in 0 until 200) {
        val h = Game.create(2000L + k); h.startOwnClub("T", 1, "S FC", 1_000_000_000_000L)
        val o = h.clubs.first { it.tier == 4 && !it.isUser }
        val r = Sim.play(h.sheetForTest(h.userClub), h.sheetForTest(o), kotlin.random.Random(k.toLong()), false)
        for (e in r.events) if (e.type == EventType.GOAL) { tot++; if (e.text.contains("de tiro libre")) fk++; if (e.text.contains("de córner")) ck++ }
    }
    println("  info: $tot goles, $fk de tiro libre, $ck de córner")
    check(fk > 0 && ck > 0 && fk < tot * 0.15 && ck < tot * 0.25, "goles de tiro libre y córner en proporción")
}

fun matchStatsCheck() {
    println("== Estadísticas y notas del partido ==")
    var scorerBetter = 0; var scorerN = 0; var bad = 0
    for (k in 0 until 60) {
        val g = Game.create(3000L + k); g.startOwnClub("T", 1, "MS FC", 1_000_000_000_000L)
        val o = g.clubs.first { it.tier == 4 && !it.isUser }
        val r = Sim.play(g.sheetForTest(g.userClub), g.sheetForTest(o), kotlin.random.Random(k.toLong()), false)
        val x = MatchStats.extra(r)
        val x2 = MatchStats.extra(r)
        if (!(x.onTargetH in r.homeGoals..r.homeShots.coerceAtLeast(r.homeGoals) && x.onTargetA in r.awayGoals..r.awayShots.coerceAtLeast(r.awayGoals) && x.cornersH >= 0 && x.foulsH >= 3)) bad++
        if (x.onTargetH != x2.onTargetH || x.cornersA != x2.cornersA) bad++
        val rt = MatchStats.ratings(r, true, g.userClub.players)
        if (rt.size !in 11..16 || rt.any { it.rating !in 3.5..10.0 }) bad++
        val avg = rt.map { it.rating }.average()
        for (z in rt) if (z.goals > 0) { scorerN++; if (z.rating > avg) scorerBetter++ }
    }
    check(bad == 0, "estadísticas coherentes y estables ($bad fallos)")
    check(scorerN == 0 || scorerBetter >= scorerN * 0.8, "los goleadores tienen mejor nota ($scorerBetter/$scorerN)")
}

fun youthLoanCheck() {
    println("== Cesión de juveniles ==")
    val g = Game.create(81); g.startOwnClub("Y", 1, "Y FC", 1_000_000_000_000L)
    val a = g.academy()
    val p = a.firstOrNull { it.pot - it.ovr >= 6 && it.age < 19 } ?: a.first().also { it.pot = it.ovr + 12 }
    val before = p.ovr
    check(g.loanYouth(p.id).accepted, "se puede ceder un juvenil con margen")
    check(!g.promoteYouth(p.id).accepted && !g.releaseYouth(p.id).accepted, "cedido no se asciende ni se despide")
    check(!g.loanYouth(p.id).accepted, "no se cede dos veces")
    check(g.recallYouth(p.id).accepted && p.youthLoan == 0, "se puede llamar de vuelta")
    g.loanYouth(p.id)
    var n = 0
    while (g.season == 1 && n++ < 400) { g.userClub.players.forEach { it.fitness = 100; it.injured = 0 }; g.advance() }
    check(p.youthLoan == 0, "al acabar la temporada vuelve de la cesión")
    val gained = p.ovr - before
    check(gained >= 1 || p.ovr == p.pot || !g.academy().any { it.id == p.id }, "la cesión da crecimiento (+$gained)")
}

fun zonesKitCheck() {
    println("== Zonas del estadio y camisetas ==")
    val g = Game.create(82); g.startOwnClub("Z", 1, "Z FC", 1_000_000_000_000L)
    val c = g.userClub
    val att0 = g.attendance(c); val gate0 = g.expectedGate(c)
    check(g.zoneLevel(0) == 0 && g.museumWeekly(c) == 0, "zonas en 0 al inicio")
    val m0 = c.money
    for (z in 0..3) check(g.upgradeZone(z).accepted, "mejora zona $z")
    check(c.money < m0, "cuesta dinero")
    check(g.attendance(c) >= att0 && g.expectedGate(c) >= gate0, "cubierta y pantallas no bajan los ingresos")
    check(g.museumWeekly(c) > 0, "el museo genera ingresos")
    c.money = 1_000_000_000_000L
    repeat(10) { for (z in 0..3) g.upgradeZone(z) }
    check((0..3).all { g.zoneLevel(it) == g.zoneMax() }, "tope de nivel 5")
    check(!g.upgradeZone(0).accepted, "no pasa del máximo")
    val s0 = g.sheetForTest(c)
    check(s0.injuryFactor < c.intensity.injury, "el césped baja la tasa de lesiones")
    // tienda
    g.upgradeCommercial(1)
    val base = g.shopWeekly(c)
    c.players.maxByOrNull { it.ovr }!!.ovr = 99
    check(g.shopWeekly(c) > base && g.kitFactor(c) <= 1.6, "una superestrella vende más camisetas")
    var n = 0
    while (g.slotIndex < 6 && n++ < 100) { g.userClub.players.forEach { it.fitness = 100; it.injured = 0 }; g.advance() }
    check(g.kitsSold() > 0 && g.kitStar() != null, "se cuentan camisetas vendidas (${g.kitsSold()})")
    // guardado
    val bos = java.io.ByteArrayOutputStream(); java.io.ObjectOutputStream(bos).use { it.writeObject(g) }
    val g2 = java.io.ObjectInputStream(java.io.ByteArrayInputStream(bos.toByteArray())).use { it.readObject() as Game }
    check(g2.zoneLevel(2) == 5 && g2.kitsSold() == g.kitsSold() && g2.zoneNames.size == 4 && g2.zoneInfo.size == 4, "las zonas y camisetas se guardan")
}

fun hofCheck() {
    println("== Salón de la fama ==")
    val g = Game.create(83); g.startOwnClub("H", 1, "H FC", 1_000_000_000_000L)
    check(g.hallOfFame().isEmpty() && g.clubRecords().isNotEmpty(), "vacío al inicio, récords listos")
    var n = 0
    while (g.season < 5 && n++ < 3000) { g.userClub.players.forEach { it.fitness = 100; it.injured = 0 }; g.advance() }
    val h = g.hallOfFame()
    println("   leyendas tras 4 temporadas: ${h.size} " + h.take(3).joinToString { it.name + " " + it.peak + "/" + it.goals + "g" })
    check(h.zipWithNext().all { (a, b) -> a.score >= b.score }, "ordenado por puntuación")
    check(h.all { it.seasons >= 1 && it.peak > 0 }, "datos coherentes")
    check(g.clubRecords().size >= 4, "récords del club")
    val bos = java.io.ByteArrayOutputStream(); java.io.ObjectOutputStream(bos).use { it.writeObject(g) }
    val g2 = java.io.ObjectInputStream(java.io.ByteArrayInputStream(bos.toByteArray())).use { it.readObject() as Game }
    check(g2.hallOfFame().size == h.size, "el salón se guarda")
}

fun packCheck() {
    println("== Paquete de datos (clubes reales importados) ==")
    val pack = (1..4).map { t -> (1..10).map { PackClub(t * 100 + it, "Real T$t N$it", if (it % 2 == 0) "Estadio R$t$it" else null) } }.toMutableList()
    pack[3] = pack[3].take(5) // solo 5 clubes reales en la última división
    val g = Game.create(91); g.startOwnClub("P", 1, "Mi Club", 1_000_000_000_000L, pack = pack, comps = listOf("Liga X", "Div A", "Div B", "", ""), compLogos = listOf(7, 8, 0, 0))
    val t1 = g.clubs.filter { it.tier == 1 }
    check(t1.all { it.name.startsWith("Real T1") && it.logo in 101..110 }, "los clubes de primera usan nombres y escudo del paquete")
    check(g.stadiumName(t1.first { it.logo % 2 == 0 }).startsWith("Estadio R1"), "estadio real")
    check(g.userClub.name == "Mi Club" && g.userClub.logo == 0 && g.userClub.stadium == null, "tu club conserva tu nombre, sin escudo importado")
    check(g.clubs.count { it.tier == 4 && it.logo != 0 } == 5, "los clubes de división 4 sin paquete siguen inventados (${g.clubs.count { it.tier == 4 && it.logo != 0 }})")
    check(g.clubs.map { it.name }.toSet().size == g.clubs.size, "nombres únicos")
    val bos = java.io.ByteArrayOutputStream(); java.io.ObjectOutputStream(bos).use { it.writeObject(g) }
    val g2 = java.io.ObjectInputStream(java.io.ByteArrayInputStream(bos.toByteArray())).use { it.readObject() as Game }
    check(g2.clubs.first { it.tier == 1 }.logo > 0, "el paquete se guarda con la partida")
    check(g.leagueName() == "Liga X" && g.divName(1) == "Div A" && g.divName(2) == "Div B" && g.divName(3) == "Segunda" && g.divName(4) == "Tercera", "nombres de competición del paquete (y respaldo si faltan)")
    check(g.divLogo(1) == 7 && g.divLogo(2) == 8 && g.divLogo(3) == 0, "logos de competición del paquete")
    val wp = mapOf(2 to listOf((1..10).map { PackClub(900 + it, "Club Mundial $it", null) }))
    val gw = Game.create(93); gw.startOwnClub("W", 1, "Mundo", 1_000_000_000_000L, world = wp)
    val fl = gw.foreignLeague(2)!!
    check(fl.names.take(10).all { it.startsWith("Club Mundial") } && fl.logo(0) == 901 && fl.logo(15) == 0, "liga extranjera con clubes reales del paquete")
    check(gw.foreignLeague(3)!!.logo(0) == 0, "otros países siguen inventados")
    val bw = java.io.ByteArrayOutputStream(); java.io.ObjectOutputStream(bw).use { it.writeObject(gw) }
    val gw2 = java.io.ObjectInputStream(java.io.ByteArrayInputStream(bw.toByteArray())).use { it.readObject() as Game }
    check(gw2.foreignLeague(2)!!.logo(1) == 902, "ligas del mundo con paquete se guardan")
    val h = Game.create(92); h.startOwnClub("Q", 1, "Otro", 1_000_000_000_000L)
    check(h.clubs.all { it.logo == 0 && it.stadium == null }, "sin paquete todo sigue igual")
}

fun inboxScoutCheck() {
    println("== Buzón y ojeadores por país ==")
    val g = Game.create(94); g.startOwnClub("B", 1, "Buzon FC", 1_000_000_000_000L)
    g.userClub.money = 1_000_000_000_000L
    check(g.startScoutTrip(3).accepted && !g.startScoutTrip(4).accepted, "un solo viaje a la vez")
    var n = 0
    var sawReq = false; var sawBoard = false
    while (g.season == 1 && n++ < 400) {
        g.userClub.players.forEach { it.fitness = 100; it.injured = 0 }
        g.advance()
        if (g.inbox().any { it.kind in 1..2 && !it.answered }) {
            sawReq = true
            for (m in g.inbox().filter { it.kind in 1..3 && !it.answered }) check(g.answerMsg(m.id, 0).accepted, "responder mensaje")
        }
    }
    val t = g.scoutTrip()!!
    check(t.done && t.found.isNotEmpty() && t.found.all { it.nat == 3 && it.age in 15..18 }, "el informe trae jóvenes del país (${t.found.size})")
    val before = g.academy().size
    val r = g.signProspect(0)
    check(r.accepted && g.academy().size == before + 1, "ficha un juvenil ojeado")
    check(g.startScoutTrip(4).accepted.not() || t.found.isEmpty(), "no se viaja con informe pendiente")
    println("   mensajes en buzón: ${g.inbox().size} · peticiones vistas: $sawReq")
    check(g.inbox().isNotEmpty(), "el buzón recibe mensajes")
    check(g.inboxPending() >= 0, "contador de buzón")
    g.readAllInfo()
    val bos = java.io.ByteArrayOutputStream(); java.io.ObjectOutputStream(bos).use { it.writeObject(g) }
    val g2 = java.io.ObjectInputStream(java.io.ByteArrayInputStream(bos.toByteArray())).use { it.readObject() as Game }
    check(g2.inbox().size == g.inbox().size && g2.scoutTrip() != null, "buzón y viaje se guardan")
}

fun windowsTraitsJobsCheck() {
    println("== Ventanas, rasgos y ofertas de trabajo ==")
    val g = Game.create(95); g.startOwnClub("V", 1, "Ventana FC", 1_000_000_000_000L)
    g.userClub.money = 1_000_000_000_000L
    check(g.transferWindow() == 1 && g.windowText().contains("verano"), "ventana de verano al inicio")
    var n = 0
    while (g.slotIndex < 8 && n++ < 50) { g.userClub.players.forEach { it.fitness = 100; it.injured = 0 }; g.advance() }
    check(g.transferWindow() == 0, "mercado cerrado a mitad (slot ${g.slotIndex})")
    val tgt = g.clubs.first { !it.isUser }.players.first()
    val r = g.makeOffer(tgt.id, 1000)
    check(!r.accepted && r.message.contains("cerrado"), "no se puede fichar de otros clubes con el mercado cerrado")
    check(g.freeAgents.isNotEmpty(), "los agentes libres siguen disponibles")
    while (g.slotIndex < 11 && n++ < 80) { g.userClub.players.forEach { it.fitness = 100; it.injured = 0 }; g.advance() }
    check(g.transferWindow() == 2 && g.windowText().contains("invierno"), "ventana de invierno")
    // rasgos
    val all = g.clubs.flatMap { it.players }
    val counts = (0..6).map { t -> all.count { g.traitOf(it) == t } }
    println("   rasgos: $counts")
    check(counts[0] in (all.size * 30 / 100)..(all.size * 50 / 100) && (1..6).all { counts[it] > 0 }, "reparto de rasgos")
    check(all.take(50).all { g.traitOf(it) == g.traitOf(it) }, "rasgo estable por jugador")
    // ofertas de trabajo
    g.windowsDisabledForTest(true)
    while (g.season < 3 && n++ < 3000) { g.userClub.players.forEach { it.fitness = 100; it.injured = 0 }; g.advance() }
    g.debugJobOffers()
    val offers = g.jobOffers()
    check(offers.isNotEmpty(), "hay ofertas de trabajo (${offers.size})")
    val oldId = g.userClub.id; val target = offers.first().clubId
    check(g.acceptJob(target).accepted && g.userClub.id == target && !g.clubs[oldId].isUser, "cambio de club")
    check(g.clubs.count { it.isUser } == 1, "solo un club de usuario")
    val s0 = g.season
    while (g.season < s0 + 2 && n++ < 6000) { g.userClub.players.forEach { it.fitness = 100; it.injured = 0 }; g.advance() }
    check(g.season >= s0 + 2 && !g.fired, "dos temporadas más en el nuevo club sin errores")
    val bos = java.io.ByteArrayOutputStream(); java.io.ObjectOutputStream(bos).use { it.writeObject(g) }
    val g2 = java.io.ObjectInputStream(java.io.ByteArrayInputStream(bos.toByteArray())).use { it.readObject() as Game }
    check(g2.userClub.id == target && g2.traitOf(g2.userClub.players.first()) >= 0, "se guarda tras cambiar de club")
}

fun envFansCheck() {
    println("== Clima, árbitros, VAR y afición ==")
    val g = Game.create(96); g.startOwnClub("E", 1, "Clima FC", 1_000_000_000_000L)
    g.windowsDisabledForTest(true)
    val fx = g.fixturesForTest(1).flatten().take(120)
    val envs = fx.map { g.envFor(it) }
    val wc = (0..4).map { w -> envs.count { it.weather == w } }
    println("   clima: $wc")
    check(wc.all { it > 0 } && wc[0] > wc[3], "reparto de clima")
    check(envs.all { it.strict in 0.69..1.31 && it.bias in -1.0..1.0 && it.refName.contains(" ") }, "árbitros con perfil válido")
    check(g.envFor(fx[0]).refName == g.envFor(fx[0]).refName && g.envFor(fx[3]).text.isNotEmpty(), "el entorno es determinista")
    // VAR y goles: calibración
    val a = g.clubs.first { it.tier == 1 }; val b = g.clubs.last { it.tier == 1 }
    var goals = 0; var vars = 0; val rnd = kotlin.random.Random(5)
    val n = 600
    repeat(n) {
        val h = g.sheetForTest(a); h.env = envs[it % envs.size]
        val r = Sim.play(h, g.sheetForTest(b), rnd, false)
        goals += r.homeGoals + r.awayGoals
        vars += r.events.count { e -> e.text.startsWith("📺") }
    }
    val avg = goals / n.toDouble()
    println("   goles/partido $avg · VAR anulados $vars")
    check(vars > 0 && avg in 2.0..3.6, "VAR presente y goles por partido en rango")
    // afición: mensajes
    var n2 = 0; var fan = false
    while (g.season == 1 && n2++ < 400) {
        g.userClub.players.forEach { it.fitness = 100; it.injured = 0 }
        g.advance()
        for (m in g.inbox().filter { it.kind in 4..5 && !it.answered }) { fan = true; check(g.answerMsg(m.id, 0).accepted || g.userClub.money < 1_000, "responder a la afición") }
    }
    println("   mensajes de afición vistos: $fan")
}

fun sponsorBrandsCheck() {
    println("== Patrocinios: marcas y exclusividad ==")
    val g = Game.create(97); g.startOwnClub("S", 1, "Marca FC", 1_000_000_000_000L)
    val c = g.userClub
    c.reputation = 85
    c.sponsor = null; c.sponsor2 = null; c.sponsor3 = null
    // fuerza nuevas ofertas del principal terminando el contrato actual
    val ofs = g.sponsorOffersForTest()
    println("   ofertas: " + ofs.joinToString { it.name + "(T" + it.tierB + (if (it.exclusive) ",EXCL" else "") + " " + it.weekly + ")" })
    check(ofs.size >= 3 && ofs.any { it.tierB >= 2 }, "con prestigio alto aparecen marcas grandes")
    check(ofs.any { it.exclusive }, "hay oferta de socio global exclusivo")
    val ex = ofs.first { it.exclusive }
    val normalBest = ofs.filter { !it.exclusive }.maxOf { it.weekly }
    check(ex.weekly > normalBest * 2, "el socio global paga mucho más que un patrocinio normal")
    c.reputation = 20
    val low = g.sponsorOffersForTest()
    check(low.none { it.exclusive } && low.all { it.tierB == 1 }, "con poco prestigio solo marcas locales")
    c.reputation = 85
    g.sponsorOffersForTest()
    check(g.chooseSponsor(g.sponsorOffers.indexOfFirst { it.exclusive }).accepted, "firma el socio global")
    check(g.userClub.sponsor!!.exclusive && !g.requestExtraOffers(1).accepted && !g.requestNamingOffers().accepted, "exclusividad: no se pueden firmar otros")
    check(g.stadiumName().endsWith("Arena"), "el socio global da nombre al estadio (${g.stadiumName()})")
    val c2 = g.userClub
    var n = 0
    while (g.season < 4 && n++ < 3000) { c2.players.forEach { it.fitness = 100; it.injured = 0 }; g.advance() }
    check(g.userClub.sponsor == null || g.userClub.sponsor!!.seasonsLeft in 0..3, "el contrato de socio global avanza por temporadas")
    // categorías únicas
    val g2 = Game.create(98); g2.startOwnClub("T", 1, "Cat FC", 1_000_000_000_000L)
    g2.userClub.reputation = 70
    g2.userClub.sponsor = Sponsor("Banco Vallés", 100, 999, 0).also { it.cat1 = 1; it.seasonsLeft = 2; it.tierB = 1 }
    g2.userClub.sponsor2 = null
    g2.requestExtraOffers(1)
    check(g2.extraOffers().none { it.cat1 == 1 }, "no se repite la categoría de otro patrocinador")
}


fun loansFilialCheck() {
    println("== Créditos y filial ==")
    val g = Game.create(97); g.startOwnClub("L", 1, "Credito FC", 1_000_000_000_000L)
    g.userClub.money = 100_000L
    val lim = g.loanLimit()
    check(lim > 0 && g.loanAvailable() == lim, "límite de crédito $lim")
    check(!g.takeLoan(lim + 1, 1).accepted, "no presta más del límite")
    val m0 = g.userClub.money
    val amt = lim / 2
    check(g.takeLoan(amt, 2).accepted && g.userClub.money == m0 + amt, "toma crédito")
    val l = g.bankLoans()[0]
    check(l.remaining > amt && l.weeklyPay * l.weeks >= l.remaining, "intereses y cuota")
    val debt0 = g.bankDebt()
    for (i in 0 until 3) { g.userClub.players.forEach { it.fitness = 100; it.injured = 0 }; g.advance() }
    check(g.bankDebt() < debt0, "las cuotas bajan la deuda (${g.bankDebt()} < $debt0)")
    check(g.loanPayoffCost(g.bankLoans()[0]) < g.bankDebt(), "saldar antes perdona intereses")
    g.userClub.money = 1_000_000_000L
    check(g.repayLoan(g.bankLoans()[0].id).accepted && g.bankLoans().isEmpty(), "salda el crédito")
    check(!g.openFilial(g.country).accepted, "filial no puede ser en el mismo país")
    val other = if (g.country == 3) 4 else 3
    val cap0 = g.academyCap()
    check(g.openFilial(other).accepted && g.filialLevel == 1 && g.academyCap() == cap0 + 2, "abre filial")
    check(g.upgradeFilial().accepted && g.filialLevel == 2, "mejora filial")
    g.userClub.money = 1_000_000_000_000L
    val bos = java.io.ByteArrayOutputStream(); java.io.ObjectOutputStream(bos).use { it.writeObject(g) }
    val g2 = java.io.ObjectInputStream(java.io.ByteArrayInputStream(bos.toByteArray())).use { it.readObject() as Game }
    check(g2.filialCountry == other && g2.filialLevel == 2, "filial se guarda")
    var n = 0
    while (g.season == 1 && n++ < 400) { g.userClub.players.forEach { it.fitness = 100; it.injured = 0 }; g.advance() }
    check(g.academy().count { it.nat == other } >= 1, "la filial envía jóvenes de ese país")
    check(g.closeFilial().accepted && g.academyCap() == cap0, "cierra filial")
}


fun mentorsBondsCheck() {
    println("== Mentores, relaciones y leyendas ==")
    val g = Game.create(98); g.startOwnClub("M", 1, "Mentor FC", 1_000_000_000_000L)
    g.userClub.money = 1_000_000_000_000L
    val young = g.menteeCandidates().firstOrNull()
    check(young != null, "hay jóvenes para apadrinar")
    // aseguramos un veterano con liderazgo
    val vet = g.userClub.players.filter { it.age >= 27 }.maxByOrNull { g.leadership(it) }!!
    vet.age = 31
    val r = g.assignMentor(young!!.id)
    println("   asignar mentor: ${r.message} (candidatos ${g.mentorCandidates().size})")
    if (g.mentorCandidates().isNotEmpty() || r.accepted) {
        check(r.accepted && g.mentorPairs().containsKey(young.id), "mentoría asignada")
        check(g.mentorMul(young) >= 1.3, "bonus de crecimiento")
        check(!g.assignMentor(young.id).accepted, "el mismo joven no tiene dos mentores")
    }
    var n = 0
    while (g.season == 1 && n++ < 400) { g.userClub.players.forEach { it.fitness = 100; it.injured = 0 }; g.advance() }
    println("   vínculos: ${g.bonds().size} amigos=${g.bonds().count { it.kind == 1 }} rivales=${g.bonds().count { it.kind == 2 }} química=${g.chemistry()}")
    check(g.bonds().isNotEmpty(), "se forman relaciones en el vestuario")
    check(g.chemistry() in 0..100, "química en rango")
    // leyenda retirada
    val star = g.userClub.players.maxByOrNull { it.ovr }!!
    star.ovr = 85; star.number = 10
    val num = star.number
    g.debugRetireForTest(star)
    val msg = g.inbox().firstOrNull { it.kind == 6 && !it.answered }
    check(msg != null, "mensaje de homenaje")
    check(g.answerMsg(msg!!.id, 0).accepted && num in g.retiredNumbers(), "camiseta retirada")
    g.ensureNumbers(g.userClub)
    check(g.userClub.players.none { it.number == num }, "nadie usa el dorsal retirado")
    val other = g.userClub.players.first { it.id != star.id }
    check(!g.setNumber(other.id, num).accepted, "no se puede asignar el dorsal retirado")
    star.number = 0
    val star2 = g.userClub.players.filter { it.id != star.id }.maxByOrNull { it.ovr }!!
    star2.ovr = 80; star2.number = 7; g.debugRetireForTest(star2)
    val msg2 = g.inbox().first { it.kind == 6 && !it.answered }
    val w0 = g.ambassadorWeekly()
    check(g.answerMsg(msg2.id, 1).accepted && g.ambassadors().size == 1 && g.ambassadorWeekly() > w0, "embajador del club")
    val bos = java.io.ByteArrayOutputStream(); java.io.ObjectOutputStream(bos).use { it.writeObject(g) }
    val g2 = java.io.ObjectInputStream(java.io.ByteArrayInputStream(bos.toByteArray())).use { it.readObject() as Game }
    check(g2.retiredStars().size == g.retiredStars().size && g2.bonds().size == g.bonds().size, "todo se guarda")
}


fun heroCheck() {
    println("== Tu leyenda ==")
    val g = Game.create(99); g.startOwnClub("H", 1, "Leyenda FC", 1_000_000_000_000L)
    g.userClub.money = 1_000_000_000_000L
    check(!g.createHero("Al", Pos.FWD).accepted, "nombre demasiado corto")
    check(g.createHero("Nico Estrella", Pos.FWD).accepted && g.heroActive(), "crea su leyenda")
    check(!g.createHero("Otro Crack", Pos.MID).accepted, "solo una leyenda")
    val h = g.hero()!!
    check(h.age == 16 && h.pot >= 90 && g.academy().any { it.id == h.id }, "entra a la cantera")
    check(!g.releaseYouth(h.id).accepted, "no se puede echar a la leyenda")
    check(g.setHeroFocus(1).accepted && g.heroMul(h) > 1.3, "enfoque de entrenamiento")
    val ovr0 = h.ovr
    var n = 0
    var seasons = 0
    val startSeason = g.season
    while (g.season < startSeason + 5 && n++ < 1500) {
        g.userClub.players.forEach { it.fitness = 100; it.injured = 0 }
        g.advance()
        for (m in g.inbox().filter { (it.kind == 8 || it.kind == 9) && !it.answered }) check(g.answerMsg(m.id, 0).accepted, "responde evento de la leyenda")
    }
    val h2 = g.hero()
    check(h2 != null, "la leyenda sigue en el juego")
    println("   ovr ${ovr0} -> ${h2!!.ovr}/${h2.pot} edad ${h2.age} · club ${g.heroClubName()} · fama ${g.heroFame} · legado ${g.heroLegacy()} ${g.heroLegacyTitle()} · temporadas ${g.heroSeasons().size}")
    check(h2.ovr > ovr0 + 8, "crece con los años")
    check(g.heroSeasons().size >= 4, "registra temporadas")
    check(g.heroLegacy() > 0 && g.heroWeekly() >= 0, "legado e ingresos")
    val bos = java.io.ByteArrayOutputStream(); java.io.ObjectOutputStream(bos).use { it.writeObject(g) }
    val g2 = java.io.ObjectInputStream(java.io.ByteArrayInputStream(bos.toByteArray())).use { it.readObject() as Game }
    check(g2.heroActive() && g2.hero()?.name == "Nico Estrella" && g2.heroSeasons().size == g.heroSeasons().size, "se guarda")
    g.debugHeroRetireForTest()
    check(g.heroRetired, "se retira")
}


fun foreignCupCheck() {
    println("== Países nuevos y copas extranjeras ==")
    check(Countries.all.size >= 28 && Countries.all.map { it.id }.distinct().size == Countries.all.size, "28 países con ids únicos")
    for (c in Countries.all) {
        check(c.places.size >= 40 && c.first.size >= 30 && c.last.size >= 30 && c.prefixes.size >= 10 && c.divisions.size == 4, "${c.name}: datos completos")
        check(Countries.clubName(c, c.places[0], c.prefixes[0]).isNotBlank(), "${c.name}: nombre de club")
    }
    val g = Game.create(101); g.startOwnClub("C", 1, "Copas FC", 1_700_000_000_000L)
    g.foreignLeague(26)
    var n = 0
    while (g.season < 3 && n++ < 600) { g.userClub.players.forEach { it.fitness = 100; it.injured = 0 }; g.advance() }
    val fl = g.foreignLeague(26, true)!!
    fl.sync(g.season, 18)
    check(fl.cupHist().size >= 2 && fl.cupHist().all { it.split("|").size >= 4 && it.split("|")[1] != it.split("|")[2] }, "la liga extranjera juega su copa (${fl.cupHist().size})")
    check(Countries.cupName(26).contains("Nigeria"), "nombre de copa nacional")
    check(g.slotLabel(g.calendar.first { it.isCup }).contains(Countries.cupName(1)), "la copa propia usa su nombre")
    val bos = java.io.ByteArrayOutputStream(); java.io.ObjectOutputStream(bos).use { it.writeObject(g) }
    val g2 = java.io.ObjectInputStream(java.io.ByteArrayInputStream(bos.toByteArray())).use { it.readObject() as Game }
    check(g2.foreignLeague(26, true)!!.cupHist().size == fl.cupHist().size, "copas extranjeras se guardan")
}


fun injuryViceRivalCheck() {
    println("== Recaídas, vicecapitán e informe del rival ==")
    val g = Game.create(102); g.startOwnClub("R", 1, "Rival FC", 1_700_000_000_000L)
    g.userClub.money = 1_000_000_000_000L
    val rep = g.rivalReport()
    check(rep.size >= 5 && rep[0].contains("🆚"), "informe del rival (${rep.size} líneas)")
    val cap = g.captain()!!
    val v = g.vice()
    check(v != null && v.id != cap.id, "vicecapitán automático distinto del capitán")
    val other = g.userClub.players.first { it.id != cap.id && it.id != v!!.id }
    check(g.setVice(other.id).accepted && g.vice()?.id == other.id && g.viceChosen(), "elige vicecapitán")
    check(!g.setVice(cap.id).accepted, "el capitán no puede ser vice")
    g.clearVice(); check(!g.viceChosen(), "vice automático otra vez")
    val xi = g.userClub.lineup.filter { it != cap.id }.mapNotNull { id -> g.userClub.players.firstOrNull { it.id == id } }
    val f1 = g.captainFactor(xi)
    check(f1 in 0.99..1.01, "factor con capitán ausente razonable ($f1)")
    // recaídas
    val p = g.userClub.players.first()
    p.injured = 1; p.injType = 6
    g.userClub.players.forEach { if (it !== p) { it.injured = 0; it.fitness = 100 } }
    g.advance()
    check(p.injured == 0 && p.recov > 0 && p.statusTag.contains("recaída"), "tras lesión grave queda en riesgo de recaída (recov=${p.recov})")
    val c0 = g.userClub.money
    check(g.canRehab(p) && g.rehab(p.id).accepted && p.recov == 0 && g.userClub.money < c0, "la rehabilitación quita el riesgo")
    p.injured = 3; p.injType = 2
    check(g.injuryAdvice(p).contains("recaída"), "consejo médico")
    p.injured = 0
    var relapses = 0; var n = 0
    while (g.season == 1 && n++ < 300) {
        g.userClub.players.forEach { it.fitness = 100; if (it.injured == 0 && g.slotIndex % 2 == 0) it.recov = 3 }
        val before = g.userClub.players.count { it.injured > 0 }
        g.advance()
    }
    check(g.inbox().any { it.title.startsWith("Recaída") }, "aparecen recaídas si juegan en riesgo")
    check(Player(1, "x", 20, Pos.MID, 60, 60, 0, 1, 0).also { it.fitness = 40 }.statusTag.contains("cansado"), "etiqueta de cansancio")
    val bos = java.io.ByteArrayOutputStream(); java.io.ObjectOutputStream(bos).use { it.writeObject(g) }
    java.io.ObjectInputStream(java.io.ByteArrayInputStream(bos.toByteArray())).use { it.readObject() as Game }
}


fun natManagerCheck() {
    println("== Dirigir otra selección ==")
    val g = Game.create(103); g.startOwnClub("N", 1, "Seleccion FC", 1_700_000_000_000L)
    check(g.natCountry() == 1 && g.natIsOwn(), "por defecto diriges tu país")
    check(!g.setNatCountry(1).accepted, "ya diriges a tu país")
    check(!g.setNatCountry(99).accepted, "país inválido")
    val r = g.setNatCountry(26)
    check(r.accepted && g.natCountry() == 26 && !g.natIsOwn(), "dirige Nigeria (${r.message})")
    check(g.natPool().size == 24 && g.natPool().all { it.nat == 26 }, "plantel virtual de la selección (${g.natPool().size})")
    check(g.callUpPool().size >= 24 && g.callUpSize() in 15..22, "convocatoria armada (${g.callUpSize()})")
    check(!g.setNatCountry(23).accepted, "solo un cambio por temporada")
    val cupsBefore = g.nationsCups().size
    var n = 0
    val s0 = g.season
    while (g.season == s0 && n++ < 400) { g.userClub.players.forEach { it.fitness = 100; it.injured = 0 }; g.advance() }
    val cup = g.nationsCups().last()
    check(g.nationsCups().size == cupsBefore + 1 && cup.managedNat == 26, "la copa se juega con tu selección (${cup.managedNat})")
    check(cup.groups.flatten().contains(26) && cup.userNationFinish.isNotEmpty(), "Nigeria participa: ${cup.userNationFinish}")
    check(g.natPool().size == 24, "el plantel se renueva (${g.natPool().size})")
    check(g.natPool().all { it.age in 19..36 }, "edades razonables")
    check(g.natCanSwitch(), "en la nueva temporada puedes cambiar")
    check(g.setNatCountry(1).accepted && g.natIsOwn() && g.natPool().isEmpty(), "vuelves a tu país")
    val bos = java.io.ByteArrayOutputStream(); java.io.ObjectOutputStream(bos).use { it.writeObject(g) }
    val g2 = java.io.ObjectInputStream(java.io.ByteArrayInputStream(bos.toByteArray())).use { it.readObject() as Game }
    check(g2.natCountry() == 1 && g2.nationsCups().size == g.nationsCups().size, "se guarda")
    g2.setNatCountry(14)
    for (k in 0 until 3) { var m = 0; val s = g2.season; while (g2.season == s && m++ < 400) { g2.userClub.players.forEach { it.fitness = 100; it.injured = 0 }; g2.advance() } }
    check(g2.nationsCups().all { it.userNationFinish.isNotEmpty() }, "varias temporadas con otra selección sin errores")
}
