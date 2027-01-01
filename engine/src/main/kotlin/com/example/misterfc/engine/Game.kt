package com.example.misterfc.engine

import java.io.Serializable
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random

class NextInfo(val label: String, val opponentId: Int, val home: Boolean, val playing: Boolean)

/**
 * Estado completo del juego. Todo funciona sin internet: es una simulación local
 * que se guarda con serialización de Java.
 */
class Game(seed: Long) : Serializable {

    @Transient private var rngField: Random? = Random(seed)
    private val rnd: Random
        get() {
            var x = rngField
            if (x == null) { x = Random(System.nanoTime()); rngField = x }
            return x
        }

    val clubs = ArrayList<Club>()
    val freeAgents = ArrayList<Player>()
    private var nextPlayerId = 1
    var userClubId = -1
        private set
    var managerName = ""
        private set
    var season = 1
        private set
    var slotIndex = 0
        private set
    val calendar: List<Slot> = buildCalendar()
    val fixtures = HashMap<Int, List<List<Fixture>>>()
    var cup = Cup()
        private set
    val news = ArrayList<String>()
    val offers = ArrayList<Offer>()
    private var nextOfferId = 1
    var matchesSinceAd = 0
        private set
    val adEvery = 6
    var boardConfidence = 60
        private set
    var objectiveRank = 8
        private set
    var fired = false
        private set
    /** 1 si la directiva ya te dio la última oportunidad. */
    var boardWarned = 0
        private set
    val history = ArrayList<SeasonSummary>()
    var sponsorOffers = ArrayList<Sponsor>()
        private set
    var totalUserMatches = 0
        private set

    /** País de la liga (0 = liga genérica de partidas antiguas). */
    var country = 0
        private set
    fun countryInfo(): Country? = Countries.get(country)
    private var leagueF: String? = null
    private var divsF: Array<String>? = null
    private var divLogosF: IntArray? = null
    /** Id del logo de competición del paquete para una división (0 = ninguno). */
    fun divLogo(tier: Int): Int = divLogosF?.getOrNull(tier - 1) ?: 0
    fun leagueName(): String = leagueF ?: countryInfo()?.league ?: "Liga Legend"
    fun divName(tier: Int): String = divsF?.getOrNull(tier - 1)?.takeIf { it.isNotBlank() } ?: countryInfo()?.divisions?.getOrNull(tier - 1) ?: "División $tier"

    // Calendario automático: cada `intervalMs` se juega una jornada (liga o copa) sin tocar nada.
    // Al abrir la app se juegan las que ya tocaron según el reloj del teléfono.
    var autoMode = false
        private set
    var intervalMs = 7 * 3_600_000L
        private set
    var nextSlotAt = 0L
        private set

    fun intervalHours(): Int = if (intervalMs <= 0) 7 else (intervalMs / 3_600_000L).toInt()

    fun setAuto(enabled: Boolean, hours: Int, now: Long = System.currentTimeMillis()) {
        autoMode = enabled
        intervalMs = hours.coerceIn(1, 48) * 3_600_000L
        if (enabled) nextSlotAt = now + intervalMs
    }

    /** Juega los partidos que ya tocaron. Máximo una temporada (23 jornadas); si faltó más, se reajusta el reloj. */
    fun runDue(now: Long = System.currentTimeMillis(), maxSlots: Int = 23, startLive: Boolean = false): CatchUp? {
        if (!careerStarted || fired || !autoMode || intervalMs <= 0 || nextSlotAt <= 0L || now < nextSlotAt) return null
        val reports = ArrayList<MatchReport>()
        var summary: SeasonSummary? = null
        var n = 0
        while (!fired && now >= nextSlotAt && n < maxSlots) {
            applyBoosts(nextSlotAt)
            // con una sola jornada pendiente se puede jugar en vivo (pausa en el descanso)
            val w = advance(startLive && now < nextSlotAt + intervalMs)
            if (w.liveStarted) return CatchUp(reports, summary, n, false)
            w.userMatch?.let { reports.add(it) }
            if (w.seasonSummary != null) summary = w.seasonSummary
            nextSlotAt += intervalMs
            n++
        }
        var skipped = false
        if (now >= nextSlotAt) { skipped = true; nextSlotAt = now + intervalMs }
        return CatchUp(reports, summary, n, skipped)
    }

    /** Jugar ahora (adelantar). En modo automático el reloj del siguiente partido se reinicia. */
    fun advanceNow(now: Long = System.currentTimeMillis(), startLive: Boolean = false): WeekReport {
        applyBoosts(now)
        val w = advance(startLive)
        if (autoMode && !w.liveStarted) nextSlotAt = now + intervalMs
        return w
    }

    /** Lo conecta la app: devuelve los multiplicadores de eventos activos en un momento dado. No se guarda. */
    @Transient var boostProvider: ((Long) -> Boosts)? = null
    @Transient private var boostsField: Boosts? = null
    private val boosts: Boosts get() = boostsField ?: Boosts.NONE
    private fun applyBoosts(t: Long) { boostsField = boostProvider?.invoke(t) }

    val userClub: Club get() = clubs[userClubId]
    val careerStarted: Boolean get() = userClubId >= 0

    /** true cuando ya se jugaron 6 partidos desde el último anuncio mostrado. */
    val adDue: Boolean get() = matchesSinceAd >= adEvery

    /** La app llama esto SOLO cuando de verdad se mostró un anuncio. */
    fun acknowledgeAd() { matchesSinceAd = 0 }

    companion object {
        val TRAIT_NAMES = listOf("", "Líder", "Conflictivo", "Jugador de equipo", "Profesional", "Imán de camisetas", "Ambicioso")
        val TRAIT_INFO = listOf("", "Mejora el vestuario y puede ser capitán.", "Se pelea más y a veces baja la moral del grupo.", "Su moral se recupera sola.", "Se recupera antes de las lesiones.", "Vende más camisetas si juega.", "Pide aumentos y minutos con más frecuencia.")
        val SKILLS = listOf(
            SkillDef("🔭", "Ojeo", "Informes de jugadores más baratos.", "−8% al coste de ojear por nivel"),
            SkillDef("🌱", "Cantera", "Mejores promesas en tu academia.", "+1 de potencial a los juveniles nuevos por nivel"),
            SkillDef("🤝", "Negociación", "Renovaciones y primas más baratas.", "−2% al sueldo que piden y −10% al coste de convencer por nivel"),
            SkillDef("📋", "Táctica", "Tu equipo rinde un poco más en el campo.", "+0,2% de rendimiento por nivel"),
            SkillDef("💪", "Preparación física", "Menos lesiones y más cortas.", "−6% de lesiones por nivel; desde el nivel 3, una semana menos en las graves"),
            SkillDef("💰", "Finanzas", "Más ingresos por entradas y mejor gestión.", "+3% de ingresos de taquilla por nivel")
        )
        val COACH_TRAITS = listOf("Táctico", "Motivador", "Pragmático", "Amante de la cantera", "Conservador")
        val INJ_NAMES = listOf("Golpe", "Sobrecarga muscular", "Esguince de tobillo", "Desgarro muscular", "Lesión de rodilla", "Rotura de ligamentos", "Fractura", "Rotura de cruzado y menisco")
        val MED_PLAN_NAMES = listOf("Sin plan", "Preventivo", "Intensivo")
        private val TOUR_LEVELS = listOf("Bronce", "Plata", "Oro")
        private val TOUR_NAMES = listOf("Copa Relámpago", "Torneo Estrella", "Supercopa Legend", "Copa del Barrio", "Trofeo Centenario")
        private val ACHS: List<Ach> = listOf(
            Ach(0, "⚽", "Debutante", "Juega tu primer partido", 1, 1) { it.totMatches },
            Ach(1, "✅", "Primera victoria", "Gana un partido", 1, 1) { it.totWins },
            Ach(2, "🔟", "Diez victorias", "Gana 10 partidos", 10, 2) { it.totWins },
            Ach(3, "💯", "Cincuenta victorias", "Gana 50 partidos", 50, 6) { it.totWins },
            Ach(4, "🎯", "Goleador", "Marca 25 goles", 25, 2) { it.totGoals },
            Ach(5, "🔥", "Máquina de goles", "Marca 100 goles", 100, 5) { it.totGoals },
            Ach(6, "💥", "Goleada", "Gana por 4 goles de diferencia", 4, 2) { it.biggestWin },
            Ach(7, "🚀", "Racha de fuego", "Encadena 5 victorias seguidas", 5, 3) { it.bestWinStreak },
            Ach(8, "🤝", "Primer fichaje", "Ficha a un jugador", 1, 1) { it.signCount },
            Ach(9, "🧳", "Mercader", "Ficha a 10 jugadores", 10, 3) { it.signCount },
            Ach(10, "💸", "Buen vendedor", "Vende 5 jugadores", 5, 2) { it.saleCount },
            Ach(11, "🔨", "Cazador de subastas", "Gana 3 subastas", 3, 2) { it.auctionWins },
            Ach(12, "🏋️", "Constancia", "Entrena 7 veces", 7, 1) { it.trainCount },
            Ach(13, "💪", "Atleta", "Entrena 50 veces", 50, 4) { it.trainCount },
            Ach(14, "🏆", "Campeón", "Gana una liga", 1, 8) { it.userClub.titles },
            Ach(15, "👑", "Tricampeón", "Gana 3 ligas", 3, 20) { it.userClub.titles },
            Ach(16, "🥇", "Copero", "Gana una copa", 1, 6) { it.userClub.cups },
            Ach(17, "⬆️", "Ascenso", "Asciende de división", 1, 4) { g -> g.history.count { it.promoted } },
            Ach(18, "⭐", "Llegar a la élite", "Juega en la primera división", 1, 10) { if (it.userClub.tier == 1) 1 else 0 },
            Ach(19, "🌱", "Semillero", "Crea 3 juveniles", 3, 2) { it.userClub.youthCreated },
            Ach(20, "🧑‍🏫", "Cuerpo técnico", "Sube los 4 roles al nivel 3", 1, 3) { g -> val c = g.userClub; if (minOf(c.staffCoach, c.staffPhysio, c.staffAnalyst, c.staffYouth) >= 3) 1 else 0 },
            Ach(21, "🥂", "Negocio redondo", "VIP, tienda y gastronomía al nivel 3", 1, 4) { g -> val c = g.userClub; if (minOf(c.vipLevel, c.shopLevel, c.foodLevel) >= 3) 1 else 0 },
            Ach(22, "🏟", "Estadio mayor", "Estadio al nivel 5", 5, 4) { it.userClub.stadiumLevel },
            Ach(23, "🤑", "Tres patrocinadores", "Ten los 3 huecos de patrocinio ocupados", 1, 2) { g -> val c = g.userClub; if (c.sponsor != null && c.sponsor2 != null && c.sponsor3 != null) 1 else 0 },
            Ach(24, "💰", "Millonario", "Ten 500.000 en caja", 500_000, 3) { g -> g.userClub.money.coerceAtMost(Int.MAX_VALUE.toLong()).toInt() },
            Ach(25, "🏦", "Multimillonario", "Ten 5.000.000 en caja", 5_000_000, 8) { g -> g.userClub.money.coerceAtMost(Int.MAX_VALUE.toLong()).toInt() },
            Ach(26, "📆", "Racha diaria", "Entra 7 días seguidos", 7, 3) { it.loginStreak },
            Ach(27, "🌟", "Plantilla estelar", "Media del once de 75", 75, 6) { g -> g.avgXI(g.userClub) },
            Ach(28, "💎", "Tengo una joya", "Ten un jugador de media 80", 80, 4) { g -> g.userClub.players.maxOfOrNull { it.ovr } ?: 0 },
            Ach(29, "📜", "Veterano", "Completa 5 temporadas", 5, 5) { it.history.size },
            Ach(30, "⚡", "Campeón relámpago", "Gana un torneo especial", 1, 5) { it.tournTitles },
            Ach(31, "🎖", "Rey de torneos", "Gana 5 torneos especiales", 5, 15) { it.tournTitles },
            Ach(32, "🌐", "Campeón internacional", "Gana una copa internacional de clubes", 1, 12) { it.intlTitles },
            Ach(33, "🌍", "Leyenda mundial", "Gana 3 copas internacionales", 3, 30) { it.intlTitles },
            Ach(37, "🏆", "Rey del mundo", "Gana la Copa Mundial de Campeones", 1, 40) { it.worldTitles },
            Ach(34, "🔥", "Rey del clásico", "Gana 3 clásicos", 3, 6) { it.classicW },
            Ach(35, "🏙", "Dueño de la ciudad", "Gana 10 clásicos", 10, 20) { it.classicW },
            Ach(36, "🔁", "Buen ojo", "Haz 3 cesiones (enviadas o recibidas)", 3, 4) { it.loanTotal },
        )
        private val ZONE_NAMES = listOf("Césped híbrido", "Cubierta del estadio", "Pantallas y sonido", "Museo y tours")
        private val ZONE_INFO = listOf("Menos lesiones en los partidos (−5% por nivel)", "Más público (+2% de llenado por nivel)", "Más ingresos por entradas (+2,5% por nivel)", "Ingreso semanal por visitas al museo")
        private val COMM_NAMES = listOf("Palcos VIP", "Tienda del club", "Gastronomía")
        private val COMM_INFO = listOf("Asientos VIP: ingresan 5 veces el precio de la entrada en cada partido en casa", "Ingreso fijo cada semana según el prestigio del club", "Venta de comida y bebida a cada asistente en casa")
        private const val USER_SPONSOR_MULT = 2.2
        private val DAILY_MULT = doubleArrayOf(1.0, 1.5, 2.0, 2.5, 3.0, 4.0, 6.0)
        private val STAFF_ROLES = listOf("Entrenador", "Preparador físico", "Analista táctico", "Director de cantera")
        private val STAFF_EFFECTS = listOf("+6% de XP por nivel", "Recuperación más rápida y lesiones más cortas", "+0,3% de rendimiento en partidos por nivel", "Mejores promesas en la cantera")
        private val SLOT_NAMES = listOf("Pecho", "Mangas", "Estadio")
        private val ROULETTE_MULT = intArrayOf(1, 2, 1, 3, 1, 5, 2, 10)
        private val ROULETTE_W = doubleArrayOf(20.0, 18.0, 20.0, 14.0, 12.0, 6.0, 8.0, 2.0)
        private const val serialVersionUID = 1L
        const val TEAMS = 10

        fun create(seed: Long): Game {
            val g = Game(seed)
            g.generateWorld()
            return g
        }

        private fun buildCalendar(): List<Slot> {
            val l = ArrayList<Slot>()
            val cupAfter = mapOf(3 to 0, 6 to 1, 9 to 2, 12 to 3, 15 to 4)
            for (r in 1..18) {
                l.add(Slot(false, r - 1))
                val c = cupAfter[r]
                if (c != null) l.add(Slot(true, c))
            }
            return l
        }
    }

    private fun log(s: String) {
        news.add(0, s)
        while (news.size > 40) news.removeAt(news.size - 1)
    }

    private fun gauss(): Double {
        val u1 = max(1e-9, rnd.nextDouble())
        val u2 = rnd.nextDouble()
        return sqrt(-2.0 * ln(u1)) * cos(2.0 * PI * u2)
    }

    private fun weighted(w: DoubleArray): Int {
        var x = rnd.nextDouble() * w.sum()
        for (i in w.indices) { x -= w[i]; if (x <= 0) return i }
        return w.size - 1
    }

    // ------------------------------------------------------------------ generación del mundo

    @Transient private var packTmp: List<List<PackClub>>? = null
    /** Clubes reales del paquete de datos para las ligas de otros países. */
    private var worldPackF: HashMap<Int, List<List<PackClub>>>? = null

    internal fun generateWorld() {
        val ci = countryInfo()
        val places = (ci?.places ?: Names.places).shuffled(rnd)
        for (id in 0 until TEAMS * 4) {
            val tier = id / TEAMS + 1
            val cname = if (ci != null) Countries.clubName(ci, places[id], ci.prefixes.random(rnd))
                        else Names.prefixes.random(rnd) + " " + places[id]
            val c = Club(id, cname, tier)
            packTmp?.getOrNull(tier - 1)?.getOrNull(id % TEAMS)?.let { pc -> c.name = pc.name; c.stadium = pc.stadium; c.logo = pc.id }
            c.reputation = (Economy.rep[tier - 1] + gauss() * 6).roundToInt().coerceIn(3, 95)
            c.capacity = ((Economy.baseCap[tier - 1] * (0.85 + rnd.nextDouble() * 0.3)).toInt() / 50) * 50
            c.ticketPrice = Economy.price[tier - 1]
            c.money = (Economy.startMoney[tier - 1] * (0.7 + rnd.nextDouble() * 0.6)).toLong()
            c.trainingLevel = max(1, 4 - tier)
            c.formation = Formation.values().random(rnd)
            c.style = Style.values().random(rnd)
            genSquad(c)
            clubs.add(c)
        }
        repeat(40) { freeAgents.add(genFreeAgent()) }
        setupSeason()
    }

    private fun genPot(ovr: Int, age: Int): Int {
        val add = when {
            age <= 18 -> rnd.nextInt(10, 30)
            age <= 21 -> rnd.nextInt(6, 22)
            age <= 24 -> rnd.nextInt(2, 12)
            age <= 28 -> rnd.nextInt(0, 4)
            else -> rnd.nextInt(0, 2)
        }
        return min(95, ovr + add)
    }

    private fun genPlayer(pos: Pos, ovrTarget: Double, clubId: Int, forceAge: Int = -1): Player {
        val age = if (forceAge > 0) forceAge else (26.5 + gauss() * 4.2).roundToInt().coerceIn(17, 36)
        val ovr = ovrTarget.roundToInt().coerceIn(25, 92)
        val pot = genPot(ovr, age)
        val nat = newNat()
        val p = Player(nextPlayerId++, genName(nat), age, pos, ovr, pot, 0, 1 + rnd.nextInt(3), clubId)
        p.nat = nat
        p.wage = Economy.wageFor(p)
        return p
    }

    /** 88% del país de la liga, 12% extranjeros. */
    private fun newNat(): Int {
        if (country == 0) return 0
        // mercado internacional: ~45 % del país elegido y el resto de todo el mundo
        return if (rnd.nextDouble() < 0.42) country else Countries.all.random(rnd).id
    }

    private fun genName(nat: Int): String {
        val c = Countries.get(nat)
        return if (c == null) Names.first.random(rnd) + " " + Names.last.random(rnd)
        else c.first.random(rnd) + " " + c.last.random(rnd)
    }

    private fun genSquad(c: Club) {
        val mean = Economy.tierMean[c.tier - 1] + gauss() * 3.5
        val plan = listOf(Pos.GK to 3, Pos.DEF to 7, Pos.MID to 7, Pos.FWD to 5)
        val starters = mapOf(Pos.GK to 1, Pos.DEF to 4, Pos.MID to 4, Pos.FWD to 2)
        for ((pos, n) in plan) for (i in 0 until n) {
            val bonus = if (i < starters[pos]!!) 2.5 else -4.5
            c.players.add(genPlayer(pos, mean + bonus + gauss() * 4.5, c.id))
        }
    }

    private fun genFreeAgent(): Player {
        val pos = Pos.values()[weighted(doubleArrayOf(2.2, 3.0, 3.0, 2.0))]
        val ovr = 38.0 + rnd.nextDouble() * 26.0 + gauss() * 3
        val p = genPlayer(pos, ovr, -1, rnd.nextInt(19, 35))
        p.contract = 0
        return p
    }

    // ------------------------------------------------------------------ temporada

    private fun roundRobin(ids: List<Int>): List<List<Fixture>> {
        val n = ids.size
        val arr = ids.shuffled(rnd).toMutableList()
        val first = ArrayList<List<Fixture>>()
        for (r in 0 until n - 1) {
            val l = ArrayList<Fixture>()
            for (i in 0 until n / 2) {
                val a = arr[i]
                val b = arr[n - 1 - i]
                l.add(if ((r + i) % 2 == 0) Fixture(a, b) else Fixture(b, a))
            }
            first.add(l)
            arr.add(1, arr.removeAt(n - 1))
        }
        val second = first.map { rd -> rd.map { Fixture(it.away, it.home) } }
        return first + second
    }

    private fun drawCup() {
        val chosen = ArrayList<Int>()
        if (userClubId >= 0) chosen.add(userClubId)
        val pool = clubs.filter { it.id !in chosen }.toMutableList()
        while (chosen.size < 32 && pool.isNotEmpty()) {
            val w = DoubleArray(pool.size) { (5 - pool[it].tier).toDouble() }
            chosen.add(pool.removeAt(weighted(w)).id)
        }
        cup = Cup()
        cup.alive = ArrayList(chosen)
        makeCupDraw()
    }

    /** Sortea la siguiente ronda de copa y la deja guardada para mostrarla antes de jugarla. */
    private fun makeCupDraw() {
        if (cup.alive.size < 2 || cup.winnerId >= 0) { cup.drawn = null; return }
        val alive = ArrayList(cup.alive); alive.shuffle(rnd)
        val l = ArrayList<Fixture>()
        var i = 0
        while (i + 1 < alive.size) { l.add(Fixture(alive[i], alive[i + 1])); i += 2 }
        cup.drawn = l
        cup.drawSeen = userClubId < 0 || userClubId !in cup.alive
    }

    /** Sorteo pendiente de ver por el usuario (solo si su equipo sigue en la copa). */
    fun cupDrawPending(): CupDraw? {
        val d = cup.drawn ?: return null
        if (cup.drawSeen || userClubId !in cup.alive) return null
        val idx = d.indexOfFirst { it.home == userClubId || it.away == userClubId }
        if (idx < 0) return null
        return CupDraw(Cup.roundNames.getOrElse(cup.history.size) { "Copa" }, d.map { intArrayOf(it.home, it.away) }, idx)
    }
    fun cupDrawSeen() { cup.drawSeen = true }

    /** Tu camino en la copa: una línea por ronda jugada y el próximo rival si ya está sorteado. */
    fun cupPath(): List<String> {
        val out = ArrayList<String>()
        for ((i, rd) in cup.history.withIndex()) {
            val f = rd.firstOrNull { it.home == userClubId || it.away == userClubId } ?: continue
            val home = f.home == userClubId
            val opp = clubs[if (home) f.away else f.home].name
            val a = if (home) f.homeGoals else f.awayGoals; val b = if (home) f.awayGoals else f.homeGoals
            val pen = if (f.penHome >= 0) " (pen. ${if (home) f.penHome else f.penAway}-${if (home) f.penAway else f.penHome})" else ""
            out.add("${Cup.roundNames[i]}: ${if (f.winner == userClubId) "✅" else "❌"} $a-$b vs $opp$pen")
        }
        cup.drawn?.firstOrNull { it.home == userClubId || it.away == userClubId }?.let { f ->
            val home = f.home == userClubId
            out.add("${Cup.roundNames.getOrElse(cup.history.size) { "Copa" }}: ⏳ ${if (home) "en casa" else "de visitante"} vs ${clubs[if (home) f.away else f.home].name}")
        }
        return out
    }


    private fun setupSeason() {
        fixtures.clear()
        for (t in 1..4) fixtures[t] = roundRobin(clubs.filter { it.tier == t }.map { it.id })
        drawCup()
        for (c in clubs) {
            c.seasonGate = 0; c.seasonPrize = 0; c.seasonBonus = 0
            c.form.clear()
            if (!c.isUser) {
                c.trainingLevel = max(1, 4 - c.tier)
                c.ticketPrice = Economy.price[c.tier - 1]
                c.capacity = max(c.capacity, (Economy.baseCap[c.tier - 1] * 0.85).toInt())
                if (c.sponsor == null) c.sponsor = sponsorOffersFor(c)[1]
            }
        }
        if (userClubId >= 0) computeObjective()
    }

    fun teamStrength(c: Club): Double = autoXI(c, c.formation).map { it.ovr }.average()

    private fun computeObjective() {
        val uc = userClub
        val rank = clubs.filter { it.tier == uc.tier }.sortedByDescending { teamStrength(it) }.indexOfFirst { it.id == uc.id } + 1
        objectiveRank = if (rank <= 2) 2 else min(8, rank + 1)
    }

    fun objectiveText(): String =
        if (objectiveRank <= 2 && userClub.tier > 1) "Ascender: terminar entre los 2 primeros"
        else "Terminar entre los $objectiveRank primeros"

    /** Nombre de club sugerido para un país (sin repetir clubes reales). */
    fun suggestClubName(countryId: Int): String {
        val c = Countries.get(countryId) ?: return "Club " + Names.places.random(rnd)
        return Countries.clubName(c, c.places.random(rnd), c.prefixes.random(rnd))
    }

    /**
     * Crea el mundo del país elegido y a tu club propio en la última división,
     * con una plantilla aleatoria de jugadores de ese país.
     */
    fun startOwnClub(manager: String, countryId: Int, clubName: String, now: Long = System.currentTimeMillis(), pack: List<List<PackClub>>? = null, comps: List<String>? = null, world: Map<Int, List<List<PackClub>>>? = null, compLogos: List<Int>? = null) {
        check(!careerStarted) { "La carrera ya empezó" }
        packTmp = pack
        worldPackF = world?.let { HashMap(it) }
        divLogosF = compLogos?.takeIf { l -> l.any { it != 0 } }?.let { l -> IntArray(4) { l.getOrNull(it) ?: 0 } }
        leagueF = comps?.getOrNull(0)?.takeIf { it.isNotBlank() }
        divsF = comps?.let { l -> Array(4) { l.getOrNull(it + 1) ?: "" } }
        require(Countries.get(countryId) != null) { "País desconocido" }
        country = countryId
        clubs.clear(); freeAgents.clear(); news.clear(); history.clear(); offers.clear()
        nextPlayerId = 1
        generateWorld()
        packTmp = null
        val pool4 = clubs.filter { it.tier == 4 }
        val mine = pool4.filter { it.logo == 0 }.ifEmpty { pool4 }.random(rnd)
        mine.logo = 0; mine.stadium = null
        val nm = clubName.trim().take(26)
        if (nm.isNotEmpty()) {
            // evita nombres repetidos dentro de la liga
            clubs.firstOrNull { it !== mine && it.name.equals(nm, ignoreCase = true) }?.let { it.name = it.name + " B" }
            mine.name = nm
        }
        mine.players.clear()
        genSquad(mine)
        // tu plantilla inicial es sobre todo del país elegido; el mercado es internacional
        for (p in mine.players) if (p.nat != country && rnd.nextDouble() < 0.85) { p.nat = country; p.name = genName(country) }
        startCareer(manager, mine.id, now)
        seedAcademy()
    }

    fun startCareer(manager: String, clubId: Int, now: Long = System.currentTimeMillis()) {
        require(clubs[clubId].tier == 4) { "Debes empezar en la última división" }
        userClubId = clubId
        autoMode = true
        nextSlotAt = now + intervalMs
        managerName = manager.ifBlank { "Mister" }
        val c = clubs[clubId]
        c.isUser = true
        c.trainingLevel = 1
        c.formation = Formation.F442
        c.style = Style.BALANCED
        drawCup()
        computeObjective()
        resolveLineup(c)
        log("${managerName} llega a ${c.name}. ¡Empieza la aventura!")
    }

    fun clubsInTier(t: Int): List<Club> = clubs.filter { it.tier == t }

    fun standings(tier: Int): List<Standing> {
        val map = LinkedHashMap<Int, Standing>()
        for (c in clubs) if (c.tier == tier) map[c.id] = Standing(c.id)
        for (round in fixtures[tier] ?: emptyList()) for (f in round) if (f.played) {
            val h = map[f.home] ?: continue
            val a = map[f.away] ?: continue
            h.played++; a.played++
            h.gf += f.homeGoals; h.ga += f.awayGoals
            a.gf += f.awayGoals; a.ga += f.homeGoals
            if (f.homeGoals > f.awayGoals) { h.won++; a.lost++ }
            else if (f.homeGoals < f.awayGoals) { a.won++; h.lost++ }
            else { h.drawn++; a.drawn++ }
        }
        return map.values.sortedWith(
            compareByDescending<Standing> { it.points }.thenByDescending { it.gd }
                .thenByDescending { it.gf }.thenBy { clubs[it.clubId].name }
        )
    }

    fun slotLabel(s: Slot): String = if (s.isCup) Countries.cupName(country) + " · " + Cup.roundNames[s.round] else "Liga · Jornada ${s.round + 1}"

    fun currentSlotLabel(): String = if (slotIndex < calendar.size) slotLabel(calendar[slotIndex]) else "Fin de temporada"

    fun nextInfo(): NextInfo? {
        if (!careerStarted || slotIndex >= calendar.size) return null
        val s = calendar[slotIndex]
        val u = userClubId
        if (!s.isCup) {
            val fx = fixtures[userClub.tier]!![s.round].first { it.home == u || it.away == u }
            val home = fx.home == u
            return NextInfo(slotLabel(s), if (home) fx.away else fx.home, home, true)
        }
        return NextInfo(slotLabel(s), -1, true, u in cup.alive)
    }

    // ------------------------------------------------------------------ alineaciones

    private fun lineScore(p: Player, slot: Pos, spot: Spot? = null) = Sim.eff(p, slot, p.fitness.toDouble(), spot)

    fun autoXI(club: Club, formation: Formation): MutableList<Player> {
        val slots = formation.slots()
        val spots = formation.spots()
        val avail = club.players.filter { it.available }
        val pool = (if (avail.size >= 11) avail else club.players.sortedBy { if (it.available) 0 else 1 }).toMutableList()
        val chosen = arrayOfNulls<Player>(11)
        for (pos in listOf(Pos.GK, Pos.FWD, Pos.MID, Pos.DEF)) {
            // primero los puestos más específicos (laterales, extremos), luego los centrales
            val idxs = slots.indices.filter { slots[it] == pos }.sortedBy { if (spots[it] == Spot.DFC || spots[it] == Spot.MC) 1 else 0 }
            for (i in idxs) {
                val best = pool.filter { it.pos == pos }.maxByOrNull { lineScore(it, pos, spots[i]) } ?: continue
                chosen[i] = best; pool.remove(best)
            }
        }
        for (i in 0 until 11) if (chosen[i] == null) {
            val best = pool.maxByOrNull { lineScore(it, slots[i], spots[i]) }
            if (best != null) { chosen[i] = best; pool.remove(best) }
        }
        return chosen.filterNotNull().toMutableList()
    }
    fun resolveLineup(club: Club): MutableList<Player> {
        if (!club.isUser) return autoXI(club, club.formation)
        ensureNumbers(club)
        val slots = club.formation.slots()
        val spots = club.formation.spots()
        val used = HashSet<Int>()
        val chosen = arrayOfNulls<Player>(11)
        for (i in 0 until 11) {
            val p = club.players.firstOrNull { it.id == club.lineup[i] }
            if (p != null && p.available && used.add(p.id)) chosen[i] = p
        }
        val rest = club.players.filter { it.available && it.id !in used }.toMutableList()
        for (i in 0 until 11) if (chosen[i] == null) {
            val best = rest.maxByOrNull { lineScore(it, slots[i], spots[i]) }
                ?: club.players.firstOrNull { it.id !in used } ?: continue
            chosen[i] = best; rest.remove(best); used.add(best.id)
        }
        val res = chosen.filterNotNull().toMutableList()
        for (i in 0 until 11) {
            val orig = club.lineup[i]
            // un titular lesionado o sancionado se reemplaza solo para ese partido: tu once no se toca y él vuelve cuando se recupere
            val keep = orig >= 0 && i < res.size && res[i].id != orig && club.players.any { it.id == orig && !it.available }
            if (!keep) club.lineup[i] = if (i < res.size) res[i].id else -1
        }
        return res
    }

    private fun benchFor(club: Club, xi: List<Player>): MutableList<Player> {
        val ids = xi.map { it.id }.toSet()
        val cands = club.players.filter { it.available && it.id !in ids }.sortedByDescending { it.ovr }
        val bench = ArrayList<Player>()
        cands.firstOrNull { it.pos == Pos.GK }?.let { bench.add(it) }
        for (p in cands) { if (bench.size >= 7) break; if (p !in bench) bench.add(p) }
        return bench
    }

    /** Solo para pruebas. */
    fun sheetForTest(c: Club): TeamSheet = sheet(c)
    fun fixturesForTest(tier: Int): List<List<Fixture>> = fixtures[tier] ?: emptyList()

    private fun sheet(c: Club): TeamSheet {
        val xi = resolveLineup(c)
        val slots = c.formation.slots()
        while (slots.size > xi.size) slots.removeAt(slots.size - 1)
        val spots = c.formation.spots().toMutableList()
        while (spots.size > xi.size) spots.removeAt(spots.size - 1)
        val sp = IntArray(3) { k -> pieceTaker(c, k, xi)?.id ?: -1 }
        val ins: Map<Int, Int> = if (c.isUser) (c.instrMap ?: emptyMap()) else emptyMap()
        return TeamSheet(c, xi, slots, benchFor(c, xi), c.formation, c.style, c.autoSubs, c.intensity.injury * (1.0 - 0.05 * zoneLevel(0, c)), prematchBoost(c, xi), spots, sp, ins)
    }

    // ------------------------------------------------------------------ balón parado e instrucciones

    /** Tirador efectivo: el elegido si está en el once, si no el mejor del once. */
    private fun pieceTaker(c: Club, kind: Int, xi: List<Player>): Player? {
        val id = c.setPieceIds?.getOrNull(kind) ?: -1
        xi.firstOrNull { it.id == id && it.pos != Pos.GK }?.let { return it }
        return SetPieces.best(xi, kind)
    }

    /** Tirador mostrado al usuario: el elegido (aunque esté lesionado) o el mejor disponible. */
    fun setPieceTaker(kind: Int): Player? {
        val c = userClub
        val id = c.setPieceIds?.getOrNull(kind) ?: -1
        c.players.firstOrNull { it.id == id }?.let { return it }
        return SetPieces.best(c.players.filter { it.available }, kind)
    }

    fun isSetPieceChosen(kind: Int): Boolean = (userClub.setPieceIds?.getOrNull(kind) ?: -1) >= 0

    /** Elige el tirador de penales (0), tiros libres (1) o córners (2). `playerId` = -1 vuelve al automático. */
    fun setSetPiece(kind: Int, playerId: Int) {
        if (kind !in 0..2) return
        val c = userClub
        val arr = c.setPieceIds ?: IntArray(3) { -1 }.also { c.setPieceIds = it }
        arr[kind] = if (playerId >= 0 && c.players.any { it.id == playerId && it.pos != Pos.GK }) playerId else -1
    }

    fun instruction(playerId: Int): Int = userClub.instrMap?.get(playerId) ?: 0

    fun setInstruction(playerId: Int, v: Int) {
        val c = userClub
        val m = c.instrMap ?: HashMap<Int, Int>().also { c.instrMap = it }
        if (v == 1 || v == 2) m[playerId] = v else m.remove(playerId)
    }

    /** Efecto pequeño de tener buenos tiradores (±1,2 %). */
    private fun setPieceFactor(c: Club, xi: List<Player>): Double {
        val ks = (0..2).mapNotNull { k -> pieceTaker(c, k, xi)?.let { SetPieces.skill(it, k) } }
        if (ks.isEmpty()) return 1.0
        return (1.0 + (ks.average() - 65.0) * 0.0004).coerceIn(0.988, 1.012)
    }

    /** Charla, prima y moral del once del usuario. Se llama una vez por partido y aplica sus efectos. */
    private fun prematchBoost(c: Club, xi: List<Player>): Double {
        if (!c.isUser) return coachBoost(c)
        if (xi.isEmpty()) return 1.0
        var f = 1.0
        val avg = xi.map { it.moral }.average()
        f *= (1.0 + (avg - 70.0) * 0.0006).coerceIn(0.985, 1.012)
        f *= 1.0 + 0.003 * c.staffAnalyst
        f *= chemistryFactor() * captainFactor(xi) * setPieceFactor(c, xi)
        f *= 1.0 + 0.002 * skillLevel(3)
        if (preSharp > 0) { f *= 1.006; preSharp-- }
        when (c.talk) {
            1 -> for (p in xi) p.mood = (p.mood + 1).coerceIn(-50, 30)
            2 -> { f *= 1.006; for (p in xi) p.mood = (p.mood + 2).coerceIn(-50, 30) }
            3 -> {
                f *= 1.012
                for (p in xi) p.mood = (p.mood + (if (p.moral >= 60) 1 else -3)).coerceIn(-50, 30)
            }
        }
        val cost = bonusCost(c)
        if (c.bonus > 0 && cost > 0 && c.money >= cost) {
            c.money -= cost
            f *= doubleArrayOf(1.0, 1.002, 1.005, 1.010)[c.bonus]
            val d = intArrayOf(0, 1, 3, 5)[c.bonus]
            for (p in xi) p.mood = (p.mood + d).coerceIn(-50, 30)
        }
        return f
    }

    fun bonusCostFor(level: Int): Int =
        (userClub.players.sumOf { it.wage } * doubleArrayOf(0.0, 0.05, 0.12, 0.25)[level.coerceIn(0, 3)]).toInt()

    fun bonusCost(c: Club): Int {
        if (c.bonus <= 0) return 0
        val wages = c.players.sumOf { it.wage }
        return (wages * doubleArrayOf(0.0, 0.05, 0.12, 0.25)[c.bonus.coerceIn(0, 3)]).toInt()
    }

    fun setFormation(f: Formation) {
        dTactic = 1
        val c = userClub
        // Al cambiar de esquema cada titular se queda en su puesto si el nuevo esquema lo tiene; solo los huecos nuevos se rellenan solos.
        val oldSlots = c.formation.slots(); val oldSpots = c.formation.spots()
        val oldLineup = c.lineup.copyOf()
        val newSlots = f.slots(); val newSpots = f.spots()
        val res = IntArray(11) { -1 }
        val leftover = ArrayList<Int>()   // indices viejos sin puesto igual en el esquema nuevo
        val taken = BooleanArray(11)
        for (o in 0 until 11) {
            val id = oldLineup.getOrElse(o) { -1 }
            if (id < 0) continue
            val n = (0 until 11).firstOrNull { !taken[it] && newSpots[it] == oldSpots[o] }
            if (n != null) { res[n] = id; taken[n] = true } else leftover.add(o)
        }
        for (o in leftover) {
            val id = oldLineup[o]
            val n = (0 until 11).firstOrNull { !taken[it] && newSlots[it] == oldSlots[o] }
            if (n != null) { res[n] = id; taken[n] = true }
        }
        c.formation = f
        c.lineup = res
        resolveLineup(c)
    }

    fun setStyle(s: Style) { dTactic = 1; userClub.style = s }

    fun setLineupSlot(slot: Int, playerId: Int) {
        dTactic = 1
        val c = userClub
        val prev = c.lineup.indexOf(playerId)
        if (prev >= 0) c.lineup[prev] = c.lineup[slot]
        c.lineup[slot] = playerId
    }

    fun resetLineup() {
        dTactic = 1
        userClub.lineup = IntArray(11) { -1 }
        resolveLineup(userClub)
    }

    // ------------------------------------------------------------------ partidos

    fun attendance(c: Club): Int {
        val ref = Economy.price[c.tier - 1].toDouble()
        val base = 0.30 + c.reputation / 130.0
        val fs = if (c.form.isEmpty()) 0.5 else c.form.takeLast(5).map {
            when (it) { 'W' -> 1.0; 'D' -> 0.4; else -> 0.0 }
        }.average()
        val priceEff = ((c.ticketPrice / ref) - 1.0).coerceIn(-0.5, 1.5) * 0.45
        val fill = ((base + (fs - 0.5) * 0.2 - priceEff + (if (c.isUser) hypeDev.coerceIn(-50, 50) / 1000.0 else 0.0)) * (1.0 + 0.02 * zoneLevel(1, c))).coerceIn(0.12, 1.0)
        return max((c.capacity * fill).toInt(), passesActive(c).coerceAtMost(c.capacity))
    }

    /** Clima, árbitro y ambiente del partido: se decide de forma determinista por partido. */
    fun envFor(fx: Fixture): MatchEnv {
        val home = clubs[fx.home]
        val h = Math.floorMod((season * 131L + slotIndex * 17L + fx.home * 7L + fx.away * 3L) * 2654435761L ushr 7, 1_000_000L).toInt()
        val w = h % 100
        val weather = when { w < 52 -> 0; w < 68 -> 1; w < 83 -> 2; w < 91 -> 3; else -> 4 }
        val z = zoneLevel(0, home)
        val wmod = when (weather) { 2 -> 1.0 - 0.07 * (1.0 - 0.15 * z); 3 -> 0.97; 4 -> 0.96; else -> 1.0 }
        val strict = 0.7 + ((h / 100) % 7) * 0.1
        val bias = (((h / 700) % 9) - 4) / 4.0
        val ref = Names.first[(h / 6300) % Names.first.size] + " " + Names.last[(h / 6300 / 7) % Names.last.size]
        val hm = if (home.isUser) 1.0 + (hype() - 50) / 50.0 * 0.012 else 1.0
        return MatchEnv(weather, wmod, ref, strict, bias, hm)
    }

    private fun playFixture(fx: Fixture, cup: Boolean, comp: String, roundName: String, lm: Sim.LiveMatch? = null): MatchReport? {
        val home = clubs[fx.home]
        val away = clubs[fx.away]
        val hs = lm?.h ?: sheet(home)
        val aw = lm?.a ?: sheet(away)
        if (hs.env == null) hs.env = envFor(fx)
        for (c in listOf(home, away)) for (p in c.players) if (p.suspended > 0) p.suspended--
        val res = lm?.finish() ?: Sim.play(hs, aw, rnd, cup)
        if (home.isUser || away.isUser) userPlayedF = true
        fx.homeGoals = res.homeGoals
        fx.awayGoals = res.awayGoals
        fx.penHome = res.penHome
        fx.penAway = res.penAway
        fx.winner = when {
            res.homeWon -> home.id
            res.awayWon -> away.id
            else -> -1
        }

        val byId = HashMap<Int, Player>()
        for (c in listOf(home, away)) for (p in c.players) byId[p.id] = p
        for ((pid, mins) in res.minutes) {
            val p = byId[pid] ?: continue
            if (mins > 0 || hs.xi.contains(p) || aw.xi.contains(p)) p.apps++
            p.fitness = max(0, (p.fitness - mins * 0.26).roundToInt())
        }
        for (g in res.goals) {
            byId[g.scorerId]?.let { it.goals++ }
            if (g.assistId >= 0) byId[g.assistId]?.let { it.assists++ }
        }
        for (side in 0..1) {
            val sc = if (side == 0) home else away
            val conceded = if (side == 0) res.awayGoals else res.homeGoals
            for (p in sc.players) if (p.pos == Pos.GK && (res.minutes[p.id] ?: 0) >= 45) { p.conc += conceded; if (conceded == 0) p.cs++ }
        }
        for (id in res.yellowIds) byId[id]?.let { it.yellows++; if (it.yellows % 4 == 0) it.suspended += 1 }
        for (id in res.redIds) byId[id]?.let { it.suspended += 1 + rnd.nextInt(3) }
        for ((id, weeks) in res.injuries) byId[id]?.let { hurt(it, weeks + 1) }
        for (p in byId.values) if (p.clubId == userClubId && p.injured == 0 && (res.minutes[p.id] ?: 0) > 0) {
            val r = (if (p.recov > 0) 0.10 else 0.0) + (if (p.injCount >= 3) 0.012 else 0.0)
            if (r > 0 && rnd.nextDouble() < r * (1.0 - 0.12 * userClub.staffPhysio).coerceAtLeast(0.4) * (if (medPlan >= 1) 0.8 else 1.0)) {
                val was = p.recov > 0
                hurt(p, 2 + rnd.nextInt(3))
                if (p.injured > 0 && was) pushMsg(0, "🔁", "Recaída de ${p.name}", "Volvió demasiado pronto y se lesionó otra vez (${injuryName(p)}, ${p.injured} sem). Con rehabilitación o descansando en las primeras semanas se evita.")
            }
        }

        fun mark(c: Club, ch: Char) { c.form.add(ch); if (c.form.size > 10) c.form.removeAt(0) }
        when {
            res.homeWon -> { mark(home, 'W'); mark(away, 'L') }
            res.awayWon -> { mark(away, 'W'); mark(home, 'L') }
            else -> { mark(home, 'D'); mark(away, 'D') }
        }
        if (res.homeWon) for (s in listOf(home.sponsor, home.sponsor2, home.sponsor3)) s?.let { home.money += it.winBonus; home.seasonBonus += it.winBonus }
        if (res.awayWon) for (s in listOf(away.sponsor, away.sponsor2, away.sponsor3)) s?.let { away.money += it.winBonus; away.seasonBonus += it.winBonus }

        val classic = (home.isUser || away.isUser) && isClassic(if (home.isUser) away.id else home.id)
        var att = attendance(home)
        if (classic) att = min(home.capacity, (att * 1.18).toInt())
        val gate = (gateIncome(home, att) * (if (home.isUser) boosts.gate else 1.0) * (if (classic) 1.2 else 1.0)).toInt()
        home.money += gate
        home.seasonGate += gate

        if (!home.isUser && !away.isUser) return null
        run {
            val uc = if (home.isUser) home else away
            val bc = (Economy.tv[uc.tier - 1] * 0.8).toInt()
            uc.money += bc; uc.seasonBonus += bc
            val won = if (home.isUser) res.homeWon else res.awayWon
            val lost = if (home.isUser) res.awayWon else res.homeWon
            if (won) wWins++
            ensureObj()
            recordStats(res, home.isUser, cup, won, lost)
            addCoachXp(if (won) 10 else if (lost) 1 else 4)
            if (!cup && comp == "Liga" && home.isUser && lost) objHomeLoss++
            run {
                val gf = if (home.isUser) res.homeGoals else res.awayGoals
                val ga = if (home.isUser) res.awayGoals else res.homeGoals
                totMatches++; totGoals += gf
                if (won) { totWins++; curWinStreak++; bestWinStreak = max(bestWinStreak, curWinStreak); biggestWin = max(biggestWin, gf - ga) }
                else curWinStreak = 0
            }
            val d = if (won) 2 else if (lost) -2 else 0
            val xiIds = (if (home.isUser) hs else aw).xi.map { it.id }.toSet()
            for (p in uc.players) {
                var x = d
                if (p.id in xiIds) x += if (lost) -1 else 1
                p.mood = (p.mood + x).coerceIn(-50, 30)
            }
        }
        matchesSinceAd++
        totalUserMatches++
        val names = HashMap<Int, String>()
        for (p in byId.values) names[p.id] = p.name
        val rep = MatchReport(comp, roundName, home.name, away.name, home.isUser, res, att, gate, names, home.id, away.id)
        rep.envText = hs.env?.text ?: ""
        if (res.events.any { it.text.startsWith("📺") }) {
            val e = res.events.first { it.text.startsWith("📺") }
            pushPress("📺", "Polémica con el VAR", "${home.name} - ${away.name}: ${e.text.removePrefix("📺 ")}. ${hs.env?.refName?.let { "Árbitro: $it." } ?: ""}")
        }
        rep.classic = classic
        if (classic) classicStats(home, away, res, att)
        val score = "${res.homeGoals}-${res.awayGoals}" + (if (res.penHome >= 0) " (pen. ${res.penHome}-${res.penAway})" else "")
        log("$roundName: ${home.name} $score ${away.name}")
        return rep
    }

    // ------------------------------------------------------------------ partido en vivo (pausa en el descanso)

    class LiveSession(
        val slot: Int, val fx: Fixture, val cup: Boolean, val comp: String, val round: String,
        val match: Sim.LiveMatch, val userHome: Boolean, val drawn: List<Fixture>?
    ) { var second = false }

    class LiveInfo(
        val minute: Int, val comp: String, val round: String, val homeName: String, val awayName: String,
        val homeGoals: Int, val awayGoals: Int, val userHome: Boolean, val events: List<MatchEvent>,
        val xi: List<Player>, val slots: List<Pos>, val bench: List<Player>, val subsLeft: Int,
        val formation: Formation, val style: Style,
        val spots: List<Spot> = emptyList()
    )

    /** Se guarda solo en memoria: si la app se cierra en el descanso, el partido se juega entero la próxima vez. */
    @Transient var live: LiveSession? = null

    fun liveActive(): Boolean = live != null && live!!.slot == slotIndex

    fun liveInfo(): LiveInfo? {
        val s = live ?: return null
        if (s.slot != slotIndex) return null
        val sh = s.match.sheetOf(s.userHome)
        return LiveInfo(
            45, s.comp, s.round, clubs[s.fx.home].name, clubs[s.fx.away].name,
            s.match.homeGoals, s.match.awayGoals, s.userHome, ArrayList(s.match.events),
            ArrayList(sh.xi), ArrayList(sh.slots), ArrayList(sh.bench), 5 - s.match.subsUsed(s.userHome),
            sh.formation, sh.style, ArrayList(sh.spots)
        )
    }

    /** Cambio manual en el descanso. Devuelve un mensaje de error o null. */
    fun liveSub(xiIndex: Int, inPlayerId: Int): String? {
        val s = live ?: return "No hay partido en curso."
        val sh = s.match.sheetOf(s.userHome)
        val p = sh.bench.firstOrNull { it.id == inPlayerId } ?: return "Ese jugador no está en el banquillo."
        return s.match.manualSub(s.userHome, xiIndex, p)
    }
    /** Momento clave (penal o decisión táctica) que espera al usuario, o null. */
    fun liveMoment(): Sim.Moment? = live?.takeIf { it.slot == slotIndex }?.match?.pending
    fun liveInSecond(): Boolean = live?.second ?: false
    fun liveSecondHalf() { live?.second = true }
    /** Juega hasta el siguiente momento clave (o hasta el descanso / el final). True si hay un momento esperando. */
    fun liveRun(): Boolean {
        val s = live ?: return false
        s.match.runTo(if (s.second) Int.MAX_VALUE else 45)
        return s.match.pending != null
    }
    fun liveDecide(choice: Int) { live?.match?.decide(choice) }
    fun liveFormation(f: Formation) { live?.let { it.match.changeFormation(it.userHome, f) } }
    fun liveStyle(st: Style) { live?.let { it.match.changeStyle(it.userHome, st) } }

    private fun beginLive(slotNo: Int, fx: Fixture, cup: Boolean, comp: String, label: String, drawn: List<Fixture>?) {
        val hsl = sheet(clubs[fx.home]); hsl.env = envFor(fx)
        val m = Sim.LiveMatch(hsl, sheet(clubs[fx.away]), rnd, cup)
        m.interactiveSide = if (clubs[fx.home].isUser) 0 else 1
        m.runTo(45)
        live = LiveSession(slotNo, fx, cup, comp, label, m, clubs[fx.home].isUser, drawn)
    }

    /** Si startLive y tu equipo juega esta jornada, el partido se detiene en el descanso (devuelve liveStarted). */
    fun advance(startLive: Boolean = false): WeekReport {
        check(careerStarted) { "Carrera no iniciada" }
        check(!fired) { "Has sido despedido" }
        val slot = calendar[slotIndex]
        val label = slotLabel(slot)
        var userReport: MatchReport? = null
        val ls = live?.takeIf { it.slot == slotIndex }
        live = null
        if (!slot.isCup) {
            val list = ArrayList<Fixture>()
            for (t in 1..4) list.addAll(fixtures[t]!![slot.round])
            if (startLive && ls == null) {
                val ufx = list.firstOrNull { clubs[it.home].isUser || clubs[it.away].isUser }
                if (ufx != null) {
                    beginLive(slotIndex, ufx, false, "Liga", label, null)
                    return WeekReport(label, null, null, adDue, true)
                }
            }
            for (fx in list) {
                val rep = playFixture(fx, false, "Liga", label, if (ls != null && ls.fx === fx) ls.match else null)
                if (rep != null) userReport = rep
            }
        } else {
            val fxs = ArrayList<Fixture>()
            if (ls?.drawn != null) fxs.addAll(ls.drawn)
            else if (cup.drawn != null) fxs.addAll(cup.drawn!!)
            else {
                val alive = ArrayList(cup.alive)
                alive.shuffle(rnd)
                var i = 0
                while (i + 1 < alive.size) { fxs.add(Fixture(alive[i], alive[i + 1])); i += 2 }
            }
            if (startLive && ls == null) {
                val ufx = fxs.firstOrNull { clubs[it.home].isUser || clubs[it.away].isUser }
                if (ufx != null) {
                    beginLive(slotIndex, ufx, true, "Copa", label, fxs)
                    return WeekReport(label, null, null, adDue, true)
                }
            }
            val winners = ArrayList<Int>()
            for (fx in fxs) {
                val rep = playFixture(fx, true, "Copa", label, if (ls != null && ls.fx === fx) ls.match else null)
                if (rep != null) userReport = rep
                winners.add(fx.winner)
                val w = clubs[fx.winner]
                val cp = (Economy.cupPrize[slot.round] * (if (w.isUser) boosts.prize else 1.0)).toInt()
                w.money += cp
                w.seasonPrize += cp
            }
            cup.history.add(fxs)
            cup.alive = winners
            cup.drawn = null
            if (slot.round == 4 && winners.size == 1) {
                cup.winnerId = winners[0]
                clubs[winners[0]].cups++
                log("${clubs[winners[0]].name} gana la Copa")
                if (winners[0] == userClubId) {
                    userClub.money += 10_000; cupBonusSeason = season
                    val fin = (Economy.cupPrize[4] * boosts.prize).toLong() + 10_000L
                    awardTrophy(TrophyWin(2, "Campeón de Copa", "Premio de la final + bonus de la directiva", season, fin))
                }
            }
            if (cup.winnerId < 0 && cup.alive.size > 1) makeCupDraw()
        }
        if (!slot.isCup) resolveForecast(slot.round)
        checkAchievements()
        weeklyUpdate()
        if (userReport != null) {
            pressAfterMatch(userReport)
            val oid = if (userReport.userIsHome) userReport.awayId else userReport.homeId
            clubs.getOrNull(oid)?.let { youthMatch(it) }
        }
        pressWeek(userReport)
        slotIndex++
        var summary: SeasonSummary? = null
        if (slotIndex >= calendar.size) { playNations(); playIntl(); summary = endSeason() }
        return WeekReport(label, userReport, summary, adDue)
    }

    // ------------------------------------------------------------------ semana: finanzas, entrenamiento, mercado

    private fun weeklyUpdate() {
        unrestWeek()
        if (careerStarted && medPlan > 0) { val mc = medPlanCost(); userClub.money -= mc }
        if (careerStarted) {
            val le = lockerF
            if (le != null && slotIndex - le.weekCreated > 8) { lockerF = null }
            else if (le == null && slotIndex % 4 == 1 && rnd.nextDouble() < (if (chemistry() < 65) 0.7 else 0.35)) genLocker()
            inboxWeekly()
            scoutTripWeekly()
            financeWeekly()
            bondsWeekly()
            mentorsWeekly()
            if (slotIndex > 8 && jobsF != null) jobsF = null
        }
        namingF?.let { d -> d.weeksLeft--; if (d.weeksLeft <= 0) { log("🏟 Terminó el patrocinio del nombre del estadio con ${d.brand}."); namingF = null } }
        refreshFreeAgents()
        if (careerStarted && slotIndex % 3 == 0) genLoanOffers()
        for (c in clubs) {
            val sponsorIncome = if (c.isUser && !userPlayedF) 0 else (c.sponsor?.weekly ?: 0) + (c.sponsor2?.weekly ?: 0) + (c.sponsor3?.weekly ?: 0)
            val income = sponsorIncome + Economy.tv[c.tier - 1] + shopWeekly(c) + museumWeekly(c) + (if (c.isUser) namingWeekly() + ambassadorWeekly() + heroWeekly() else 0)
            val wages = c.players.sumOf { it.wage }
            val upkeep = Economy.upkeep(c) + staffWages(c) + commercialUpkeep(c)
            c.money += (income - wages - upkeep).toLong()
            c.lastIncome = income; c.lastWages = wages; c.lastUpkeep = upkeep
            if (c.isUser && c.shopLevel > 0) kitsF += kitsWeekly(c)

            val sp = c.sponsor
            if (sp != null) {
                if (!(c.isUser && sp.seasonsLeft > 0)) sp.weeksLeft--
                if (sp.weeksLeft <= 0) {
                    if (c.isUser) {
                        c.sponsor = null
                        sponsorOffers = ArrayList(sponsorOffersFor(c))
                        log("Tu patrocinador terminó el contrato. Elige uno nuevo en Club > Patrocinio.")
                    } else c.sponsor = sponsorOffersFor(c)[1]
                }
            }
            for (p in c.players) {
                p.fitness = min(100, p.fitness + c.intensity.recovery + c.staffPhysio)
                if (p.injured == 0 && p.recov > 0) p.recov--
                if (p.injured > 0) {
                    p.injured--
                    if (p.injured > 0 && c.staffPhysio > 0 && rnd.nextDouble() < 0.12 * c.staffPhysio) p.injured--
                    if (p.injured > 0 && c.isUser && medPlan >= 2 && rnd.nextDouble() < 0.15) p.injured--
                    if (p.injured == 0) { p.treated = false; p.recov = if (p.injType >= 5) 4 else if (p.injType >= 3) 3 else 2; p.injType = 0 }
                }
            }
            for (sp2 in listOf(c.sponsor2, c.sponsor3)) {
                if (sp2 != null) {
                    if (!(c.isUser && sp2.seasonsLeft > 0)) sp2.weeksLeft--
                    if (sp2.weeksLeft <= 0) {
                        if (c.sponsor2 === sp2) c.sponsor2 = null else c.sponsor3 = null
                        if (c.isUser) log("Terminó el contrato de ${sp2.name}. Puedes firmar otro en Más > Patrocinador.")
                    }
                }
            }
            train(c)
            if (c.isUser) { userMoodWeek(c); learningWeek(c) }
            if (!c.isUser) {
                maintainSquad(c)
                if (c.money < 0) c.money = 0
            }
        }
        userPlayedF = false
        marketWeek()
        if (slotIndex == calendar.size - 5 && careerStarted) {
            val ending = userClub.players.filter { it.contract <= 1 }
            if (ending.isNotEmpty())
                log("Contratos que terminan esta temporada: " + ending.joinToString { it.name } + ". Renueva o se irán.")
        }
    }

    private fun train(c: Club) {
        for (p in c.players) {
            if (p.ovr >= p.pot || p.age > 28) continue
            val rate = when {
                p.age <= 20 -> 0.20
                p.age <= 23 -> 0.13
                p.age <= 26 -> 0.065
                else -> 0.022
            }
            var g = rate * (0.5 + rnd.nextDouble()) * (1 + 0.12 * (c.trainingLevel - 1)) * c.intensity.growth
            if (c.focus == p.pos) g *= 1.25
            if (c.isUser) { g *= 0.35; g *= mentorMul(p) * heroMul(p) }
            p.progress += g
            if (p.progress >= 1.0) { p.progress -= 1.0; p.ovr += 1 }
        }
    }

    private fun maintainSquad(c: Club) {
        while (c.players.size > 26) {
            val worst = c.players.minByOrNull { Economy.value(it) }!!
            c.players.remove(worst)
            worst.clubId = -1
            freeAgents.add(worst)
        }
        val minPos = mapOf(Pos.GK to 2, Pos.DEF to 6, Pos.MID to 6, Pos.FWD to 4)
        val ideal = mapOf(Pos.GK to 3, Pos.DEF to 7, Pos.MID to 7, Pos.FWD to 5)
        var guard = 0
        while (guard++ < 14) {
            val counts = Pos.values().associateWith { pp -> c.players.count { it.pos == pp } }
            var need: Pos? = Pos.values().firstOrNull { counts[it]!! < minPos[it]!! }
            if (need == null && c.players.size < 20) need = Pos.values().maxByOrNull { ideal[it]!! - counts[it]!! }
            if (need == null) break
            val mean = Economy.tierMean[c.tier - 1]
            val fa = freeAgents.filter { it.pos == need && it.ovr >= mean - 10 }.maxByOrNull { it.ovr }
            if (fa != null) {
                freeAgents.remove(fa)
                fa.clubId = c.id; fa.contract = 2; fa.wage = Economy.wageFor(fa)
                c.players.add(fa)
            } else {
                c.players.add(genPlayer(need, mean - 13 + gauss() * 3, c.id, rnd.nextInt(17, 20)))
            }
        }
    }

    private var worldMovesF: ArrayList<WorldMove>? = null
    /** Últimos fichajes entre clubes de la IA (el más reciente primero). */
    fun worldMoves(): List<WorldMove> = worldMovesF ?: emptyList()

    /** Estrellas de otros clubes a las que se les acaba el contrato: candidatas a salir libres o a fichar por ti. */
    fun expiringStars(n: Int = 8): List<Player> =
        clubs.filter { !it.isUser }.flatMap { c -> c.players.filter { it.contract <= 1 } }.sortedByDescending { it.ovr }.take(n)

    /** Mercado de la IA: cada semana cambian de club algunos jugadores y los grandes fichajes salen en las noticias. */
    private fun worldMarketWeek() {
        val n = if (rnd.nextDouble() < 0.6) 1 + rnd.nextInt(2) else 0
        if (n == 0) return
        val locked = HashSet<Int>()
        loans().forEach { locked.add(it.playerId) }
        auctions.forEach { locked.add(it.playerId) }
        val ais = clubs.filter { !it.isUser }
        repeat(n) {
            val buyer = ais.filter { it.players.size in 18..26 }.randomOrNull(rnd) ?: return@repeat
            val seller = ais.filter { it.id != buyer.id && it.players.size > 20 }.randomOrNull(rnd) ?: return@repeat
            val gks = seller.players.count { it.pos == Pos.GK }
            val mean = Economy.tierMean[buyer.tier - 1]
            val cands = seller.players.filter { p ->
                p.id !in locked && p.age in 18..31 && !(p.pos == Pos.GK && gks <= 2) &&
                    Economy.value(p) * 1.05 <= buyer.money && p.ovr >= mean - 6 && p.ovr <= mean + 12 &&
                    (buyer.players.filter { it.pos == p.pos }.sortedByDescending { it.ovr }.getOrNull(2)?.ovr ?: 0) < p.ovr + 2
            }.sortedByDescending { it.ovr }.take(5)
            val p = cands.randomOrNull(rnd) ?: return@repeat
            val fee = (Economy.value(p) * (0.95 + rnd.nextDouble() * 0.25)).toInt()
            seller.players.remove(p)
            for (i in 0 until 11) if (seller.lineup[i] == p.id) seller.lineup[i] = -1
            p.clubId = buyer.id; p.listedPrice = 0
            p.contract = 2 + rnd.nextInt(3); p.wage = Economy.wageFor(p)
            buyer.players.add(p)
            seller.money += fee; buyer.money -= fee
            val big = fee >= 150_000
            val l = ArrayList(worldMoves()); l.add(0, WorldMove(season, slotIndex, p.name, p.ovr, p.age, p.pot, seller.name, buyer.name, fee, big, p.pos))
            while (l.size > 80) l.removeAt(l.size - 1)
            worldMovesF = l
            if (big) log("💥 ${p.name} (${p.ovr}) pasa de ${seller.name} a ${buyer.name} por ${money(fee)}")
        }
    }

    private fun marketWeek() {
        if (!careerStarted) return
        worldMarketWeek()
        val uc = userClub
        val iter = offers.iterator()
        while (iter.hasNext()) {
            val o = iter.next()
            o.weeksLeft--
            if (o.weeksLeft <= 0 || uc.players.none { it.id == o.playerId }) iter.remove()
        }
        clauseTriggers(uc)
        if (offers.size >= 6) return
        swapProposal(uc)
        for (p in uc.players.toList()) {
            if (offers.any { it.playerId == p.id }) continue
            val v = Economy.value(p)
            var prob = 0.012
            var fee = (v * (1.1 + rnd.nextDouble() * 0.3)).toInt()
            if (p.listedPrice > 0) {
                val ratio = p.listedPrice.toDouble() / v
                prob = when {
                    ratio <= 1.0 -> 0.55
                    ratio <= 1.2 -> 0.30
                    ratio <= 1.5 -> 0.12
                    else -> 0.03
                }
                fee = (p.listedPrice * (0.88 + rnd.nextDouble() * 0.12)).toInt()
            }
            if (rnd.nextDouble() < prob) {
                val buyers = clubs.filter { !it.isUser && it.money >= fee && it.players.size < 27 }
                if (buyers.isNotEmpty()) {
                    val b = buyers.random(rnd)
                    offers.add(Offer(nextOfferId++, p.id, b.id, fee, 2))
                    log("${b.name} ofrece ${money(fee)} por ${p.name}")
                }
            }
        }
    }

    /** Un club de la IA propone un intercambio: uno de sus jugadores (+ dinero si hace falta) por uno tuyo. */
    private fun swapProposal(uc: Club) {
        if (rnd.nextDouble() > 0.10 || offers.size >= 5) return
        val mine = uc.players.filter { p -> offers.none { it.playerId == p.id } && p.ovr >= 45 }
        if (mine.isEmpty()) return
        val p = mine[rnd.nextInt(mine.size)]
        val v = Economy.value(p)
        val buyers = clubs.filter { !it.isUser && it.players.size >= 18 }.shuffled(rnd)
        for (b in buyers.take(8)) {
            val cands = b.players.filter { s ->
                val sv = Economy.value(s)
                sv in (v * 0.45).toInt()..(v * 0.92).toInt() && offers.none { it.swapRef == s.id + 1 } &&
                    (s.pos == p.pos || rnd.nextDouble() < 0.3)
            }
            if (cands.isEmpty()) continue
            val s = cands[rnd.nextInt(cands.size)]
            val cash = max(0, (v * 1.06 - Economy.value(s)).toInt())
            if (b.money < cash) continue
            val o = Offer(nextOfferId++, p.id, b.id, cash, 3)
            o.swapRef = s.id + 1
            offers.add(o)
            log("🔄 ${b.name} propone un intercambio: ${s.name} (${s.ovr})" + (if (cash > 0) " + ${money(cash)}" else "") + " por ${p.name}")
            return
        }
    }

    /** Jugador que el club ofrece a cambio (null si la oferta es solo en dinero o ya no está). */
    fun offerSwapPlayer(o: Offer): Player? = if (o.swapRef > 0) clubs.getOrNull(o.fromClubId)?.players?.firstOrNull { it.id == o.swapRef - 1 } else null

    /** Tope de lo que el comprador pagaría de más en efectivo. */
    private fun offerCap(o: Offer, p: Player): Int {
        if (o.cap > 0) return o.cap
        val v = Economy.value(p)
        o.cap = if (o.swapRef > 0) o.fee + (v * (0.06 + (o.id % 10) * 0.01)).toInt()
                else max(o.fee, (max(v, o.fee) * (1.06 + (o.id % 14) * 0.01)).toInt())
        return o.cap
    }

    /** Contraoferta del usuario a una oferta recibida: el club acepta, sube un poco o se retira (máx. 2 rondas). */
    fun counterOffer(offerId: Int, newFee: Int): OfferResult {
        val o = offers.firstOrNull { it.id == offerId } ?: return OfferResult(false, "La oferta ya no está vigente")
        val p = userClub.players.firstOrNull { it.id == o.playerId } ?: run { offers.remove(o); return OfferResult(false, "El jugador ya no está") }
        val buyer = clubs[o.fromClubId]
        if (newFee <= o.fee) return OfferResult(false, "Tu contraoferta debe superar la oferta actual (${money(o.fee)}).")
        val cap = min(offerCap(o, p).toLong(), buyer.money).toInt()
        if (newFee <= cap) {
            o.fee = newFee; o.weeksLeft = max(o.weeksLeft, 2)
            return OfferResult(true, "${buyer.name} acepta tu contraoferta de ${money(newFee)}. Confirma la venta con Aceptar.", newFee)
        }
        if (o.rounds >= 1 || cap <= o.fee) {
            offers.remove(o)
            log("${buyer.name} se retira de la negociación por ${p.name}.")
            return OfferResult(false, "${buyer.name} se retira: pedías demasiado.")
        }
        o.rounds++
        val mid = (o.fee + (cap - o.fee) * 0.6).toInt().coerceIn(o.fee + 1, cap)
        o.fee = mid; o.weeksLeft = max(o.weeksLeft, 2)
        return OfferResult(false, "${buyer.name} no llega a tanto, pero sube su oferta a ${money(mid)}. Última oportunidad para contraofertar.", mid)
    }

    /** Valor que la IA da a un jugador tuyo en un intercambio (algo menos que su valor de mercado). */
    fun swapValue(p: Player): Int = (Economy.value(p) * 0.9).toInt()

    /** Intercambio propuesto por el usuario: su jugador + dinero por un jugador de otro club. */
    fun makeSwapOffer(targetId: Int, myPlayerId: Int, cash: Int): OfferResult {
        windowGuard()?.let { return it }
        val t = findPlayer(targetId) ?: return OfferResult(false, "Jugador no encontrado")
        if (t.clubId < 0 || t.clubId == userClubId) return OfferResult(false, "No disponible para intercambio")
        val uc = userClub
        val mine = uc.players.firstOrNull { it.id == myPlayerId } ?: return OfferResult(false, "Elige un jugador tuyo")
        val seller = clubs[t.clubId]
        if (cash < 0 || uc.money < cash) return OfferResult(false, "No tienes fondos suficientes.")
        if (uc.reputation + 30 < seller.reputation) return OfferResult(false, "${t.name} rechaza: prefiere un club de más prestigio.")
        val ask = askingPrice(t)
        val total = swapValue(mine) + cash
        return when {
            total >= ask -> {
                transfer(t, uc, cash, 3)
                transfer(mine, seller, 0, 3)
                log("🔄 Intercambio: ${mine.name} (${mine.ovr}) + ${money(cash)} por ${t.name} (${t.ovr}) con ${seller.name}.")
                OfferResult(true, "¡Intercambio cerrado! ${t.name} llega a tu club.")
            }
            total >= ask * 0.85 -> OfferResult(false, "${seller.name} pide ${money(ask - swapValue(mine))} en efectivo junto a ${mine.name}.", ask - swapValue(mine))
            else -> OfferResult(false, "${seller.name} rechaza el intercambio: ${mine.name} vale muy poco para ellos.")
        }
    }

    // ------------------------------------------------------------------ mercado (acciones del usuario)

    fun money(v: Number): String {
        val x = v.toLong() * Economy.UNIT
        val a = Math.abs(x)
        val s = when {
            a >= 1_000_000_000 -> String.format("%.2fB", a / 1_000_000_000.0)
            a >= 1_000_000 -> String.format("%.2fM", a / 1_000_000.0)
            a >= 10_000 -> String.format("%.1fk", a / 1000.0)
            else -> a.toString()
        }
        return (if (x < 0) "-" else "") + "€" + s
    }

    fun findPlayer(id: Int): Player? {
        for (c in clubs) for (p in c.players) if (p.id == id) return p
        return freeAgents.firstOrNull { it.id == id }
    }

    fun askingPrice(p: Player): Int {
        val f = boostProvider?.invoke(System.currentTimeMillis())?.transferPrice ?: 1.0
        return (Economy.value(p) * (1.05 + (p.id % 7) * 0.03) * f).toInt()
    }

    fun scoutedPotential(p: Player): IntRange {
        if (p.clubId == userClubId || p.id in scoutedSet()) return p.pot..p.pot
        val err = max(0, 12 - 3 * userClub.scoutLevel)
        if (err == 0) return p.pot..p.pot
        val off = ((p.id * 37) % (err + 1)) - err / 2
        val c = p.pot + off
        return max(p.ovr, c - err)..min(99, c + err)
    }

    fun marketSearch(pos: Pos?, maxPrice: Int, minOvr: Int, maxAge: Int, spot: Spot? = null): List<Player> {
        val l = ArrayList<Player>()
        for (c in clubs) if (!c.isUser) for (p in c.players)
            if ((pos == null || p.pos == pos) && (spot == null || Spots.canPlay(p, spot)) && p.ovr >= minOvr && p.age <= maxAge && askingPrice(p) <= maxPrice) l.add(p)
        return l.sortedByDescending { it.ovr }.take(80)
    }

    fun freeAgentSearch(pos: Pos?, spot: Spot? = null): List<Player> =
        freeAgents.filter { (pos == null || it.pos == pos) && (spot == null || Spots.canPlay(it, spot)) }.sortedByDescending { it.ovr }.take(60)
    fun freeAgentSearch(pos: Pos?, minOvr: Int, maxAge: Int, promisesOnly: Boolean): List<Player> =
        freeAgents.filter { (pos == null || it.pos == pos) && it.ovr >= minOvr && it.age <= maxAge && (!promisesOnly || isPromising(it)) }
            .sortedByDescending { it.ovr + (if (promisesOnly) it.pot / 2 else 0) }.take(60)

    private fun careerAdd(p: Player, line: String) {
        val l = (p.career?.split("\n")?.filter { it.isNotEmpty() } ?: emptyList()) + line
        p.career = l.takeLast(16).joinToString("\n")
    }

    /** Trayectoria guardada del jugador (temporadas en tu club y traspasos). */
    fun playerCareer(p: Player): List<String> = p.career?.split("\n")?.filter { it.isNotEmpty() } ?: emptyList()

    private fun transfer(p: Player, to: Club, fee: Int, contract: Int) {
        val from = if (p.clubId >= 0) clubs[p.clubId] else null
        if (to.isUser || from?.isUser == true) careerAdd(p, "T|$season|${from?.name ?: "Agente libre"} → ${to.name} · ${if (fee > 0) money(fee) else "traspaso libre"}")
        if (from != null) {
            from.players.remove(p)
            from.money += fee
            for (i in 0 until 11) if (from.lineup[i] == p.id) from.lineup[i] = -1
        }
        freeAgents.remove(p)
        to.money -= fee
        if (from != null && !from.isUser) settleSellOn(p, from, fee)
        p.clubId = to.id
        p.listedPrice = 0
        p.contract = contract
        p.wage = Economy.wageFor(p)
        to.players.add(p)
        offers.removeAll { it.playerId == p.id }
        if (to.isUser || from?.isUser == true) {
            val tl = transferLogList()
            if (to.isUser) signCount++ else saleCount++
            tl.add(0, if (to.isUser) "T$season · ➡ Fichaje: ${p.name} (${p.ovr}) por ${money(fee)}" + (if (from != null) " · desde ${from.name}" else "")
                      else "T$season · ⬅ Venta: ${p.name} (${p.ovr}) por ${money(fee)} · a ${to.name}")
            while (tl.size > 60) tl.removeAt(tl.size - 1)
        }
        if (to.isUser && from?.isUser != true) { wSign++; dBid = 1 }
    }

    fun makeOffer(playerId: Int, fee: Int): OfferResult {
        windowGuard()?.let { return it }
        val p = findPlayer(playerId) ?: return OfferResult(false, "Jugador no encontrado")
        val buyer = userClub
        if (p.clubId < 0) return OfferResult(false, "Es agente libre: ficha directamente")
        val seller = clubs[p.clubId]
        if (buyer.players.size >= 30) return OfferResult(false, "Plantilla llena (máx. 30). Vende o libera a alguien.")
        if (buyer.money - fee < 0) return OfferResult(false, "No tienes fondos suficientes.")
        if (seller.players.size <= 17) return OfferResult(false, "${seller.name} no quiere vender: se quedaría sin plantilla.")
        if (p.pos == Pos.GK && seller.players.count { it.pos == Pos.GK } <= 2)
            return OfferResult(false, "${seller.name} no puede quedarse sin porteros.")
        if (buyer.reputation + 30 < seller.reputation)
            return OfferResult(false, "${p.name} rechaza: prefiere un club de más prestigio.")
        val ask = askingPrice(p)
        return when {
            fee >= ask -> {
                transfer(p, buyer, fee, 3)
                log("Fichaste a ${p.name} por ${money(fee)}")
                OfferResult(true, "¡Fichaje cerrado! ${p.name} es nuevo jugador de tu club.")
            }
            fee >= ask * 0.85 -> OfferResult(false, "Oferta insuficiente. ${seller.name} aceptaría ${money(ask)}.", ask)
            else -> OfferResult(false, "${seller.name} rechaza la oferta por ser muy baja.")
        }
    }

    fun signFreeAgent(playerId: Int, years: Int = 2): OfferResult {
        val p = freeAgents.firstOrNull { it.id == playerId } ?: return OfferResult(false, "Ya no está disponible")
        val uc = userClub
        if (uc.players.size >= 30) return OfferResult(false, "Plantilla llena (máx. 30).")
        freeAgents.remove(p)
        careerAdd(p, "T|$season|Agente libre → ${uc.name} · gratis")
        val yrs = years.coerceIn(1, 3)
        p.clubId = uc.id; p.contract = yrs
        p.wage = (Economy.wageFor(p) * (when (yrs) { 1 -> 1.10; 3 -> 0.92; else -> 1.0 })).toInt()
        uc.players.add(p)
        wSign++; dBid = 1
        log("Fichaste al agente libre ${p.name}")
        return OfferResult(true, "${p.name} firma por $yrs temporada(s) (sueldo ${money(p.wage)}/sem).")
    }

    fun listPlayer(playerId: Int, price: Int) { findPlayer(playerId)?.let { if (it.clubId == userClubId) it.listedPrice = max(0, price) } }

    /** clause: 0 sin cláusula, 1 recompra (el club paga 8% menos), 2 20% de la futura venta (paga 5% menos). */
    fun respondOffer(offerId: Int, accept: Boolean, clause: Int = 0): OfferResult {
        val o = offers.firstOrNull { it.id == offerId } ?: return OfferResult(false, "La oferta ya no está vigente")
        if (!accept) { offers.remove(o); return OfferResult(true, "Oferta rechazada") }
        val uc = userClub
        val p = uc.players.firstOrNull { it.id == o.playerId } ?: run { offers.remove(o); return OfferResult(false, "El jugador ya no está") }
        if (uc.players.size <= 16) return OfferResult(false, "No puedes quedarte con menos de 16 jugadores.")
        val buyer = clubs[o.fromClubId]
        val cl = clause.coerceIn(0, 2)
        val fee = (o.fee * clauseDiscount(cl)).toInt()
        if (buyer.money < fee) { offers.remove(o); return OfferResult(false, "El comprador ya no tiene fondos") }
        if (o.swapRef > 0) {
            val s = offerSwapPlayer(o) ?: run { offers.remove(o); return OfferResult(false, "El jugador ofrecido ya no está en ${buyer.name}") }
            if (uc.players.size >= 31) return OfferResult(false, "Plantilla llena.")
            transfer(p, buyer, o.fee, 3)
            transfer(s, uc, 0, 3)
            log("🔄 Intercambiaste a ${p.name} por ${s.name} (${s.ovr})" + (if (o.fee > 0) " + ${money(o.fee)}" else "") + " con ${buyer.name}")
            return OfferResult(true, "Intercambio cerrado: ${s.name} llega a tu club" + (if (o.fee > 0) " y cobras ${money(o.fee)}." else "."))
        }
        transfer(p, buyer, fee, 3)
        if (cl > 0) clauseList().add(SaleClause(p.id, buyer.id, fee, cl, season + (if (cl == 1) 2 else 4), season))
        log("Vendiste a ${p.name} a ${buyer.name} por ${money(fee)}" + (when (cl) { 1 -> " con cláusula de recompra"; 2 -> " con 20% de la futura venta"; else -> "" }))
        return OfferResult(true, "Vendido por ${money(fee)}" + (when (cl) { 1 -> ". Puedes recomprarlo por ${money((fee * 1.3).toInt())} durante 2 temporadas."; 2 -> ". Cobrarás el 20% de la ganancia si lo vuelven a vender."; else -> "" }))
    }

    fun sellNowValue(p: Player): Int = (Economy.value(p) * 0.6).toInt()

    fun sellNow(playerId: Int): OfferResult {
        val uc = userClub
        val p = uc.players.firstOrNull { it.id == playerId } ?: return OfferResult(false, "Jugador no encontrado")
        if (uc.players.size <= 16) return OfferResult(false, "No puedes quedarte con menos de 16 jugadores.")
        val fee = sellNowValue(p)
        uc.players.remove(p)
        uc.money += fee
        for (i in 0 until 11) if (uc.lineup[i] == p.id) uc.lineup[i] = -1
        p.clubId = -1; p.listedPrice = 0; p.contract = 0
        freeAgents.add(p)
        offers.removeAll { it.playerId == p.id }
        log("Vendiste a ${p.name} al mercado por ${money(fee)}")
        return OfferResult(true, "Vendido por ${money(fee)}")
    }

    fun releaseCost(p: Player): Int = (p.wage * 23 * p.contract * 0.5).toInt()

    fun release(playerId: Int): OfferResult {
        val uc = userClub
        val p = uc.players.firstOrNull { it.id == playerId } ?: return OfferResult(false, "Jugador no encontrado")
        if (uc.players.size <= 16) return OfferResult(false, "No puedes quedarte con menos de 16 jugadores.")
        val cost = releaseCost(p)
        uc.money -= cost
        uc.players.remove(p)
        for (i in 0 until 11) if (uc.lineup[i] == p.id) uc.lineup[i] = -1
        p.clubId = -1; p.listedPrice = 0; p.contract = 0
        freeAgents.add(p)
        offers.removeAll { it.playerId == p.id }
        log("Liberaste a ${p.name} (indemnización ${money(cost)})")
        return OfferResult(true, "Liberado. Indemnización: ${money(cost)}")
    }

    fun renewalWage(p: Player): Int = (max(p.wage, Economy.wageFor(p)) * 1.05).toInt()

    fun renew(playerId: Int, years: Int): OfferResult {
        val p = userClub.players.firstOrNull { it.id == playerId } ?: return OfferResult(false, "Jugador no encontrado")
        if (p.contract > 2) return OfferResult(false, "Solo puedes renovar cuando le quedan 2 temporadas o menos.")
        p.wage = renewalWage(p)
        p.contract = years.coerceIn(1, 4)
        return OfferResult(true, "${p.name} renueva ${p.contract} temporadas (${money(p.wage)}/sem).")
    }

    // ------------------------------------------------------------------ renovación automática

    /** Años con los que se renueva solo al acabar la temporada (0 = desactivado). */
    var autoRenewYears = 0; private set
    fun setAutoRenew(years: Int) { autoRenewYears = years.coerceIn(0, 4) }

    /** Jugadores a los que se les acaba el contrato (último año) y que aceptarían renovar: no piden salir y no están por retirarse. */
    fun renewCandidates(skipOld: Boolean = true): List<Player> =
        userClub.players.filter { it.contract <= 1 && !it.wantsOut && (!skipOld || it.age < 33) }.sortedByDescending { it.ovr }

    /** Aumento semanal total de sueldos si se renovaran todos con esos años. */
    fun renewAllCost(years: Int, skipOld: Boolean = true): Int = renewCandidates(skipOld).sumOf { max(0, contractDemand(it, years) - it.wage) }

    /** Renueva de golpe a todos los candidatos pagando lo que piden (sin regatear). */
    fun renewAll(years: Int, skipOld: Boolean = true): OfferResult {
        val list = renewCandidates(skipOld)
        if (list.isEmpty()) return OfferResult(false, "Nadie necesita renovar ahora (solo cuenta a quienes les queda 1 año o menos).")
        val y = years.coerceIn(1, 4)
        var up = 0
        for (p in list) {
            val w = contractDemand(p, y)
            up += w - p.wage
            p.wage = w; p.contract = y
            p.mood = (p.mood + 2).coerceIn(-50, 30)
        }
        log("✍️ Renovaste a ${list.size} jugadores por $y temporada${if (y > 1) "s" else ""}.")
        return OfferResult(true, "Renovados ${list.size} jugadores por $y temporada${if (y > 1) "s" else ""}. Sueldos semanales: ${if (up >= 0) "+" else "−"}${money(Math.abs(up))}.")
    }

    // ------------------------------------------------------------------ renovaciones con negociación

    private fun negStamp() = season * 1000 + slotIndex

    /** Sueldo semanal que exige para firmar `years` años. */
    fun contractDemand(p: Player, years: Int): Int {
        var d = renewalWage(p).toDouble()
        d *= when { p.moral < 50 -> 1.15; p.moral < 70 -> 1.05; p.moral >= 85 -> 0.95; else -> 1.0 }
        val y = years.coerceIn(1, 4)
        d *= if (p.age <= 24) when (y) { 1 -> 1.08; 2 -> 1.03; 3 -> 1.0; else -> 0.94 }
             else if (p.age >= 31) when (y) { 1 -> 0.95; 2 -> 1.0; 3 -> 1.06; else -> 1.12 }
             else 1.0
        if (userClub.players.sortedByDescending { it.ovr }.take(3).contains(p)) d *= 1.08
        d *= 1.0 - 0.02 * skillLevel(2)
        return d.toInt()
    }

    /** Rango orientativo que se le adivina antes de negociar. */
    fun demandRange(p: Player, years: Int): Pair<Int, Int> { val d = contractDemand(p, years); return (d * 0.9).toInt() to (d * 1.1).toInt() }

    fun contractMood(p: Player): String = when {
        p.wantsOut -> "😠 Quiere irse del club"
        p.moral >= 85 -> "😄 Muy contento: negocia fácil"
        p.moral >= 65 -> "🙂 Contento"
        p.moral >= 45 -> "😐 Algo molesto: pedirá más"
        else -> "😠 Descontento: pedirá mucho más"
    }

    fun negotiate(playerId: Int, years: Int, wage: Int): NegResult {
        val p = userClub.players.firstOrNull { it.id == playerId } ?: return NegResult(3, "Jugador no encontrado")
        if (p.contract > 2) return NegResult(3, "Solo se renueva cuando le quedan 2 temporadas o menos.")
        if (p.wantsOut) return NegResult(3, "${p.name} quiere salir del club y no quiere hablar de renovar. Convéncelo primero o véndelo.")
        if (p.negStamp != negStamp()) { p.negStamp = negStamp(); p.negTries = 0 }
        if (p.negTries >= 3) return NegResult(3, "${p.name} está cansado de negociar. Vuelve la próxima semana.")
        val demand = contractDemand(p, years)
        val r = wage.toDouble() / max(1, demand)
        p.negTries++
        if (r >= 1.0) {
            p.wage = wage; p.contract = years.coerceIn(1, 4)
            p.mood = (p.mood + 4).coerceIn(-50, 30)
            log("✍️ ${p.name} renueva ${p.contract} temporadas por ${money(wage)}/sem.")
            return NegResult(2, "¡Trato hecho! ${p.name} firma ${p.contract} temporada${if (p.contract > 1) "s" else ""} por ${money(wage)}/sem.")
        }
        if (r >= 0.92) return NegResult(1, "${p.name}: \"Estamos cerca. Por ${money(demand)}/sem firmo.\"", demand)
        p.mood = (p.mood - (if (r < 0.75) 3 else 1)).coerceIn(-50, 30)
        return NegResult(0, if (r < 0.75) "${p.name} se ofendió con la oferta." else "${p.name} rechaza la oferta: pide bastante más.")
    }

    /** Cuánto cuesta convencer a un jugador que quiere irse (primas y promesas). */
    fun persuadeCost(p: Player): Long = (p.wage * 8L * (1.0 - 0.1 * skillLevel(2))).toLong()

    fun persuade(playerId: Int): OfferResult {
        val p = userClub.players.firstOrNull { it.id == playerId } ?: return OfferResult(false, "Jugador no encontrado")
        if (!p.wantsOut) return OfferResult(false, "No ha pedido salir.")
        val cost = persuadeCost(p)
        if (userClub.money < cost) return OfferResult(false, "Necesitas ${money(cost)} para convencerlo.")
        userClub.money -= cost
        p.wantsOut = false; p.mood = (p.mood + 25).coerceIn(-50, 30)
        return OfferResult(true, "${p.name} acepta quedarse tras recibir ${money(cost)} en primas.")
    }

    /** Jugadores descontentos piden salir (máx. uno por semana); se calman si vuelve la moral. */
    private fun unrestWeek() {
        if (!careerStarted) return
        for (p in userClub.players) if (p.wantsOut && p.moral >= 55) p.wantsOut = false
        if (userClub.players.count { it.wantsOut } >= 2) return
        val c = userClub.players.filter { !it.wantsOut && it.moral <= 38 && it.id != captain()?.id }.maxByOrNull { it.ovr } ?: return
        if (rnd.nextDouble() < 0.3) {
            c.wantsOut = true
            pushPress("😠", "${c.name} pide salir", "Está descontento y quiere cambiar de aires. Puedes convencerlo con primas, venderlo o ignorarlo.")
            log("😠 ${c.name} ha pedido salir del club.")
        }
    }

    // ------------------------------------------------------------------ club: instalaciones, finanzas

    fun canUpgrade(f: Facility): Boolean = Economy.level(userClub, f) < f.maxLevel

    fun upgrade(f: Facility): OfferResult {
        val c = userClub
        if (!canUpgrade(f)) return OfferResult(false, "Ya está al nivel máximo.")
        val cost = Economy.upgradeCost(c, f)
        if (c.money < cost) return OfferResult(false, "No tienes fondos (${money(cost)}).")
        c.money -= cost
        when (f) {
            Facility.STADIUM -> { c.stadiumLevel++; c.capacity = (c.capacity * 1.35).toInt() / 50 * 50 }
            Facility.TRAINING -> c.trainingLevel++
            Facility.YOUTH -> c.youthLevel++
            Facility.SCOUT -> c.scoutLevel++
        }
        log("Mejora completada: ${f.label}")
        return OfferResult(true, "${f.label} mejorado al nivel ${Economy.level(c, f)}.")
    }

    fun setTicketPrice(p: Int) { userClub.ticketPrice = p.coerceIn(1, 80) }
    fun setTraining(i: Intensity, focus: Pos?) { userClub.intensity = i; userClub.focus = focus }
    fun setAutoSubs(b: Boolean) { userClub.autoSubs = b }

    private fun sponsorOffersFor(c: Club): List<Sponsor> {
        val base = Economy.sponsorBase[c.tier - 1] * (0.7 + c.reputation / 125.0) * (if (c.isUser) USER_SPONSOR_MULT else 1.0)
        val names = Names.sponsors.shuffled(rnd)
        if (c.isUser) return userSponsorOffers(pickBrands(c, 3), base, 0.6, 0.25) + listOfNotNull(globalDeal(c, base))
        return listOf(
            Sponsor(names[0], (base * 1.15).toInt(), 12, (base * 0.6).toInt()),
            Sponsor(names[1], base.toInt(), 23, (base * 0.25).toInt()),
            Sponsor(names[2], (base * 0.9).toInt(), 46, 0)
        )
    }

    /** Ofertas del usuario: contratos de 1, 2 y 3 temporadas; pagan por cada partido jugado (los cortos pagan más y dan bono). */
    private fun userSponsorOffers(brands: List<Names.Brand>, base: Double, bonus1: Double, bonus2: Double): List<Sponsor> {
        fun mk(b: Names.Brand, k: Double, seasons: Int, bn: Double) = Sponsor(b.name, (base * k * brandMult(b.tier)).toInt(), 999, (base * bn * brandMult(b.tier)).toInt()).also { it.seasonsLeft = seasons; it.cat1 = b.cat + 1; it.tierB = b.tier }
        val ks = listOf(1.9 to bonus1, 1.7 to bonus2, 1.5 to 0.0)
        return brands.take(3).mapIndexed { i, b -> mk(b, ks[i].first, i + 1, ks[i].second) }
    }

    private fun brandMult(tier: Int) = when (tier) { 2 -> 1.35; 3 -> 1.8; else -> 1.0 }
    fun brandTierName(t: Int) = when (t) { 3 -> "Marca global"; 2 -> "Marca nacional"; else -> "Marca local" }
    fun sponsorTag(s: Sponsor): String? = if (s.exclusive) "👑 SOCIO GLOBAL · exclusividad total (pecho + mangas + estadio)" else if (s.tierB >= 2) "${brandTierName(s.tierB)} · ${brandCatName(s)}" else if (s.cat1 > 0) "${brandTierName(s.tierB.coerceAtLeast(1))} · ${brandCatName(s)}" else null
    fun brandCatName(s: Sponsor): String = Names.CAT_NAMES.getOrNull(s.cat1 - 1) ?: ""

    /** Marcas para las ofertas del usuario: más prestigio atrae marcas más grandes, y no se repite categoría con tus otros patrocinadores. */
    private fun pickBrands(c: Club, n: Int): List<Names.Brand> {
        val taken = listOfNotNull(c.sponsor, c.sponsor2, c.sponsor3).map { it.name }.toSet() + (namingF?.brand?.let { setOf(it) } ?: emptySet())
        val takenCats = (listOfNotNull(c.sponsor, c.sponsor2, c.sponsor3).map { it.cat1 - 1 } + listOfNotNull(namingF?.brand).mapNotNull { b -> Names.brands.firstOrNull { it.name == b }?.cat }).toSet()
        val rep = c.reputation
        val wt = when { rep >= 65 -> doubleArrayOf(0.15, 0.40, 0.45); rep >= 40 -> doubleArrayOf(0.55, 0.45, 0.0); else -> doubleArrayOf(1.0, 0.0, 0.0) }
        val pool = Names.brands.filter { it.name !in taken && it.cat !in takenCats }.toMutableList()
        val out = ArrayList<Names.Brand>()
        repeat(n) {
            val usedCats = out.map { b -> b.cat }.toSet()
            val cand = pool.filter { it.cat !in usedCats && wt[it.tier - 1] > 0 }.ifEmpty { pool.filter { wt[it.tier - 1] > 0 } }.ifEmpty { pool }
            if (cand.isEmpty()) return out
            val tot = cand.sumOf { wt[it.tier - 1].coerceAtLeast(0.01) }
            var r = rnd.nextDouble() * tot
            var pick = cand.last()
            for (b in cand) { r -= wt[b.tier - 1].coerceAtLeast(0.01); if (r <= 0) { pick = b; break } }
            out.add(pick); pool.remove(pick)
        }
        return out
    }

    /** Oferta de socio global (marca grande, exclusividad total): paga más que tres patrocinadores separados. */
    private fun globalDeal(c: Club, base: Double): Sponsor? {
        if (c.reputation < 62 || c.sponsor2 != null || c.sponsor3 != null || namingF != null) return null
        val taken = listOfNotNull(c.sponsor, c.sponsor2, c.sponsor3).map { it.name }.toSet()
        val b = Names.brands.filter { it.tier == 3 && it.name !in taken }.randomOrNull(rnd) ?: return null
        return Sponsor(b.name, (base * 4.6 * brandMult(3)).toInt(), 999, (base * 1.2 * brandMult(3)).toInt()).also { it.seasonsLeft = 3; it.cat1 = b.cat + 1; it.tierB = 3; it.exclusive = true }
    }

    fun sponsorContract(s: Sponsor): String = if (s.seasonsLeft > 0) (if (s.seasonsLeft == 1) "1 temporada" else "${s.seasonsLeft} temporadas") else "${s.weeksLeft} sem."

    fun sponsorOffersForTest(): List<Sponsor> { sponsorOffers = ArrayList(sponsorOffersFor(userClub)); return sponsorOffers }

    fun chooseSponsor(index: Int): OfferResult {
        if (sponsorOffers.isEmpty() || userClub.sponsor != null) return OfferResult(false, "No hay ofertas pendientes")
        val s = sponsorOffers[index.coerceIn(0, sponsorOffers.size - 1)]
        if (s.exclusive && (userClub.sponsor2 != null || userClub.sponsor3 != null || namingF != null)) return OfferResult(false, "El socio global exige exclusividad: primero deben acabar tus otros patrocinios y el del estadio.")
        userClub.sponsor = s
        sponsorOffers = ArrayList()
        return OfferResult(true, "Firmaste con ${s.name}")
    }

    fun topScorers(tier: Int, n: Int = 10): List<Player> =
        clubs.filter { it.tier == tier }.flatMap { it.players }.filter { it.goals > 0 }
            .sortedWith(compareByDescending<Player> { it.goals }.thenByDescending { it.assists }).take(n)

    // ------------------------------------------------------------------ fin de temporada

    private fun cupResultOfUser(): String {
        val u = userClubId
        var last = -1
        for ((i, rd) in cup.history.withIndex()) if (rd.any { it.home == u || it.away == u }) last = i
        if (last < 0) return "No participó"
        if (cup.winnerId == u) return "¡Campeón de Copa!"
        return "Eliminado en " + Cup.roundNames[last]
    }

    private fun endSeason(): SeasonSummary? {
        val notes = ArrayList<String>()
        heroRecord(notes)
        natPoolEndSeason()
        val tables = HashMap<Int, List<Standing>>()
        for (t in 1..4) tables[t] = standings(t)
        val uc = userClub
        val oldTier = uc.tier
        var userRank = 0
        var userPoints = 0
        var userPrize = 0
        val newTier = HashMap<Int, Int>()
        for (t in 1..4) {
            val tab = tables[t]!!
            tab.forEachIndexed { i, st ->
                val c = clubs[st.clubId]
                val rank = i + 1
                val prize = (Economy.prize[t - 1] * (11 - rank) / 10.0 * (if (c.isUser) boosts.prize else 1.0)).toInt()
                c.money += prize
                c.seasonPrize += prize
                var rd = when { rank <= 2 -> 3; rank <= 5 -> 1; rank <= 8 -> -1; else -> -3 }
                rd += ((Economy.rep[t - 1] - c.reputation) * 0.1).toInt()
                if (t > 1 && rank <= 2) rd += 4
                if (t < 4 && rank >= TEAMS - 1) rd -= 4
                c.reputation = (c.reputation + rd).coerceIn(1, 100)
                var nt = t
                if (t > 1 && rank <= 2) nt = t - 1
                if (t < 4 && rank >= TEAMS - 1) nt = t + 1
                newTier[c.id] = nt
                if (rank == 1 && t == 1) c.titles++
                if (c.isUser) { userRank = rank; userPoints = st.points; userPrize = prize }
            }
        }
        val champion = clubs[tables[oldTier]!!.first().clubId].name
        if (userRank == 1) awardTrophy(trophyOfLeague(oldTier, season, userPrize.toLong()))
        val promoted = (newTier[uc.id] ?: oldTier) < oldTier
        val relegated = (newTier[uc.id] ?: oldTier) > oldTier
        val met = userRank <= objectiveRank
        var delta = if (met) 10 else -(8 + (3 * (userRank - objectiveRank)) / 2)
        if (promoted) delta += 8
        if (relegated) delta -= 10
        if (uc.money < 0) {
            delta -= 10
            notes.add("Las finanzas están en números rojos: la directiva está preocupada.")
        }
        delta = delta.coerceIn(-35, 25)
        boardConfidence = (boardConfidence + delta).coerceIn(0, 100)
        if (boardConfidence >= 70) boardWarned = 0
        evalObjectives(tables[oldTier]!!, notes)
        val cupRes = cupResultOfUser()
        if (cupRes.startsWith("¡Campeón")) {
            if (cupBonusSeason != season) { uc.money += 10_000; cupBonusSeason = season }
            notes.add("Bonus de la directiva por ganar la copa: ${money(10_000)}")
        }

        computeAwards(tables, oldTier, notes)
        intlNoteF?.let { notes.add("🌐 Copas internacionales: $it"); intlNoteF = null }
        settleLoans(notes)
        clausesEndSeason(notes)

        for (p in uc.players) careerAdd(p, "S|$season|${p.age}|${p.ovr}|${p.goals}|${p.assists}|${p.apps}")
        hofUpdate(notes)

        // envejecimiento, progresión, contratos y retiros
        val allPlayers = ArrayList<Player>()
        for (c in clubs) allPlayers.addAll(c.players)
        allPlayers.addAll(freeAgents)
        for (p in allPlayers) {
            p.age++
            val d = when {
                p.age <= 29 -> 0
                p.age <= 31 -> rnd.nextInt(0, 2)
                p.age <= 33 -> rnd.nextInt(1, 3)
                else -> rnd.nextInt(2, 5)
            }
            p.ovr = max(20, p.ovr - d)
            if (p.age >= 27) p.pot = max(p.ovr, min(p.pot, p.ovr + 2))
            if (p.age >= 30) p.pot = p.ovr
            p.progress = 0.0; p.goals = 0; p.assists = 0; p.apps = 0; p.yellows = 0; p.cs = 0; p.conc = 0
            p.fitness = 100; p.injured = 0; p.suspended = 0; p.treated = false; p.injType = 0
            p.role = 0
        }
        for (c in clubs) {
            val it = c.players.iterator()
            while (it.hasNext()) {
                val p = it.next()
                var leave = false
                if (p.age >= 35 && rnd.nextDouble() < min(0.9, (p.age - 34) * 0.3)) {
                    leave = true
                    if (heroIdF != 0 && p.id == heroIdF - 1 && !heroRetired) heroRetire(p, notes)
                    if (c.isUser) { notes.add("${p.name} (${p.age}) se retira del fútbol."); retireTribute(p, notes) }
                } else {
                    p.contract--
                    if (p.contract <= 0) {
                        if (c.isUser) {
                            // se decide después, para no dejar la plantilla demasiado corta
                        } else if (rnd.nextDouble() < 0.75) {
                            p.contract = 1 + rnd.nextInt(3)
                            p.wage = Economy.wageFor(p)
                        } else {
                            leave = true
                            p.clubId = -1
                            freeAgents.add(p)
                        }
                    } else if (!c.isUser) p.wage = Economy.wageFor(p)
                }
                if (leave) it.remove()
            }
            for (i in 0 until 11) c.lineup[i] = if (c.players.any { p -> p.id == c.lineup[i] }) c.lineup[i] else -1
        }
        freeAgents.removeAll { it.age >= 35 }

        // contratos del usuario: se van los que terminan, salvo que la plantilla quede demasiado corta
        run {
            val exp = uc.players.filter { it.contract <= 0 }.sortedByDescending { it.ovr }
            var size = uc.players.size - exp.size
            var gks = uc.players.count { it.pos == Pos.GK && it.contract > 0 }
            for (p in exp) {
                if (autoRenewYears > 0 && !p.wantsOut && p.age < 33) {
                    p.contract = autoRenewYears
                    p.wage = contractDemand(p, autoRenewYears)
                    size++
                    notes.add("✍️ ${p.name} renovó ${autoRenewYears} temporada${if (autoRenewYears > 1) "s" else ""} automáticamente (${money(p.wage)}/sem).")
                    continue
                }
                val keep = size < 18 || (p.pos == Pos.GK && gks < 2)
                if (keep) {
                    p.contract = 1
                    p.wage = renewalWage(p)
                    size++
                    if (p.pos == Pos.GK) gks++
                    notes.add("${p.name} renovó 1 año automáticamente (plantilla corta).")
                } else {
                    uc.players.remove(p)
                    for (i in 0 until 11) if (uc.lineup[i] == p.id) uc.lineup[i] = -1
                    p.clubId = -1; p.listedPrice = 0
                    freeAgents.add(p)
                    notes.add("${p.name} terminó contrato y se marcha como agente libre.")
                }
            }
        }

        // nunca sin portero: si el club se queda sin ninguno, sube uno de la cantera o ficha un libre
        if (uc.players.none { it.pos == Pos.GK }) {
            val gk = acad().filter { it.pos == Pos.GK }.maxByOrNull { it.ovr }?.also { promoteYouth(it.id) }
                ?: freeAgents.filter { it.pos == Pos.GK }.maxByOrNull { it.ovr }?.also { freeAgents.remove(it); it.clubId = uc.id; it.contract = 2; it.wage = Economy.wageFor(it); uc.players.add(it) }
                ?: genPlayer(Pos.GK, Economy.tierMean[uc.tier - 1] - 6.0, uc.id).also { it.contract = 2; uc.players.add(it) }
            notes.add("Te quedaste sin portero: ${gk.name} llega para defender tu arco.")
        }

        // cantera: equipo juvenil propio
        academyEndSeason(notes)
        mentorsEndSeason(notes)
        pushPress("🏁", "Fin de la temporada $season", "Se cierra el curso. Revisa el resumen y planifica la próxima campaña.")
        for (c in clubs) if (!c.isUser) {
            repeat(2) {
                val pos = Pos.values()[weighted(doubleArrayOf(0.6, 2.0, 2.0, 1.6))]
                c.players.add(genPlayer(pos, Economy.tierMean[c.tier - 1] - 15 + gauss() * 3, c.id, rnd.nextInt(16, 19)))
            }
        }

        // agentes libres: renovar el mercado
        freeAgents.sortByDescending { it.ovr }
        while (freeAgents.size > 14) freeAgents.removeAt(freeAgents.size - 1)
        repeat(26) { freeAgents.add(genFreeAgent()) }
        repeat(3) {
            val p = genPlayer(Pos.values().random(rnd), Economy.tierMean[1] + gauss() * 3, -1, rnd.nextInt(21, 31))
            p.contract = 0
            freeAgents.add(p)
        }

        // ascensos y descensos
        for (c in clubs) c.tier = newTier[c.id] ?: c.tier
        rival()
        if (promoted) notes.add("¡Ascenso a la división ${uc.tier}!")
        if (relegated) notes.add("Descenso a la división ${uc.tier}.")

        val summary = SeasonSummary(
            season, oldTier, userRank, userPoints, champion, promoted, relegated, objectiveRank, met,
            delta, userPrize, cupRes, uc.tier, notes
        )
        history.add(summary)
        log("Temporada $season terminada: ${userRank}º en división $oldTier")

        for (c in clubs) if (!c.isUser) maintainSquad(c)
        rival()?.let { r -> if ((season + 1) / 3 != season / 3) { val nc = coachOf(r, season + 1); pushPress("👔", "${nc.name} es el nuevo DT de ${r.name}", "Tu rival cambia de entrenador: ${nc.trait.lowercase()}, estilo ${r.style.label.lowercase()}.") } }
        run {
            val u = userClub
            for (slot in 0..2) {
                val sp = sponsorOf(slot) ?: continue
                if (sp.seasonsLeft <= 0) continue
                sp.seasonsLeft--
                if (sp.seasonsLeft <= 0) {
                    when (slot) { 0 -> u.sponsor = null; 1 -> u.sponsor2 = null; else -> u.sponsor3 = null }
                    if (slot == 0) { sponsorOffers = ArrayList(sponsorOffersFor(u)); log("Terminó tu contrato con ${sp.name}. Elige patrocinador principal en Más > Patrocinadores.") }
                    else log("Terminó el contrato de ${sp.name}. Puedes firmar otro en Más > Patrocinadores.")
                }
            }
        }
        season++
        slotIndex = 0
        offers.clear()
        if (boardConfidence <= 0 && boardWarned == 0) {
            // última oportunidad: la directiva no despide a la primera
            boardWarned = 1; boardConfidence = 35
            log("⚠ La directiva te da una última oportunidad.")
            notes.add("⚠ La directiva estaba a punto de despedirte: te da una última oportunidad (confianza 35).")
            setupSeason()
        } else if (boardConfidence <= 0) {
            fired = true
            log("La directiva te ha despedido.")
        } else { setupSeason(); genJobOffers(notes) }
        return summary
    }

    // ------------------------------------------------------------------ entrenamiento diario con XP

    /** Número de día local (para "una sesión por día" y la racha). */
    fun dayOf(now: Long, tzOffsetMs: Long): Long = Math.floorDiv(now + tzOffsetMs, 86_400_000L)

    fun trainedToday(day: Long): Boolean = userClub.lastTrainDay == day

    /** Racha vigente (si ayer o hoy se entrenó). */
    fun currentStreak(day: Long): Int {
        val c = userClub
        return if (c.lastTrainDay == day || c.lastTrainDay == day - 1) c.trainStreak else 0
    }

    private fun baseXp(p: Player): Double = when {
        p.ovr >= p.pot -> 0.0
        p.age <= 20 -> 30.0
        p.age <= 23 -> 22.0
        p.age <= 26 -> 14.0
        p.age <= 29 -> 8.0
        else -> 4.0
    }

    private fun intensityXp(i: Intensity) = when (i) { Intensity.LIGHT -> 0.5; Intensity.NORMAL -> 1.0; Intensity.INTENSE -> 1.7 }

    /** XP esperado de la sesión de hoy para un jugador (sin azar), con todos los bonos. */
    fun xpExpected(p: Player, day: Long = 0L, now: Long = System.currentTimeMillis()): Double {
        val c = userClub
        var x = baseXp(p) * intensityXp(c.intensity)
        x *= 1.0 + 0.10 * (c.trainingLevel - 1)
        x *= 1.0 + 0.06 * c.staffCoach
        if (c.focus == p.pos) x *= 1.25
        x *= boostProvider?.invoke(now)?.trainingXp ?: 1.0
        x *= 1.0 + 0.01 * min(30, if (day > 0) currentStreak(day) else c.trainStreak)
        if (p.injured > 0) x *= 0.3
        return x
    }

    fun trainingBonusText(): String {
        val c = userClub
        val parts = ArrayList<String>()
        if (c.trainingLevel > 1) parts.add("Centro de entreno +${(c.trainingLevel - 1) * 10}%")
        c.focus?.let { parts.add("Foco ${it.label} +25%") }
        return parts.joinToString(" · ")
    }

    fun sessionPreviewCount(): Int = userClub.players.count { xpExpected(it) >= 1.0 }

    fun trainSession(day: Long, now: Long = System.currentTimeMillis()): SessionResult {
        if (!careerStarted || fired) return SessionResult(false, "No hay carrera activa")
        val c = userClub
        if (c.lastTrainDay == day) return SessionResult(false, "Ya entrenaste hoy. Vuelve mañana.")
        touchDay(day)
        dTrain = 1; wTrain++; trainCount++
        val streak = if (c.lastTrainDay == day - 1) c.trainStreak + 1 else 1
        c.trainStreak = streak
        c.bestStreak = max(c.bestStreak, streak)
        c.lastTrainDay = day
        val gains = ArrayList<Triple<Player, Int, Boolean>>()
        for (p in c.players) {
            val raw = xpExpected(p, day, now) // la racha ya se actualizó: cuenta
            val x = if (raw <= 0.0) 0 else max(1, (raw * (0.85 + rnd.nextDouble() * 0.3)).roundToInt())
            p.lastXp = x
            var up = false
            if (x > 0) {
                p.xp += x
                while (p.xp >= 100 && p.ovr < p.pot) { p.xp -= 100; p.ovr += 1; up = true }
                if (p.ovr >= p.pot && p.xp > 99) p.xp = 99
            }
            when (c.intensity) {
                Intensity.LIGHT -> p.fitness = min(100, p.fitness + 12)
                Intensity.NORMAL -> p.fitness = max(40, p.fitness - 2)
                Intensity.INTENSE -> p.fitness = max(35, p.fitness - 10)
            }
            val risk = when (c.intensity) { Intensity.LIGHT -> 0.0; Intensity.NORMAL -> 0.004; Intensity.INTENSE -> 0.02 }
            if (p.injured == 0 && rnd.nextDouble() < risk) { hurt(p, 1 + rnd.nextInt(2)); if (p.injured > 0) log("${p.name} se lesionó entrenando (${injuryName(p)}).") }
            gains.add(Triple(p, x, up))
        }
        val ups = gains.count { it.third }
        log("Entrenamiento (${c.intensity.label}): ${gains.count { it.second > 0 }} sumaron XP, $ups subieron de media")
        gains.sortByDescending { it.second }
        return SessionResult(true, "Sesión completada · racha de $streak días", gains, streak)
    }

    // ------------------------------------------------------------------ moral, roles, charla y prima

    private fun userMoodWeek(c: Club) {
        val xi = c.lineup.toSet()
        for (p in c.players) {
            val starter = p.id in xi
            var d = 0
            if (p.role == 1 && !starter && p.available) d -= 5
            if (p.role == 2) d += 0
            if (p.role == 0 && !starter && p.available && p.ovr >= teamStrength(c)) d -= 1
            // vuelve poco a poco hacia 70
            if (d == 0) d = if (p.mood > 0) -1 else if (p.mood < 0) 1 else 0
            p.mood = (p.mood + d).coerceIn(-50, 30)
        }
    }

    fun setTalk(v: Int) { dTactic = 1; userClub.talk = v.coerceIn(0, 3) }
    fun setBonus(v: Int) { dTactic = 1; userClub.bonus = v.coerceIn(0, 3) }

    fun promiseRole(playerId: Int, role: Int): OfferResult {
        val p = userClub.players.firstOrNull { it.id == playerId } ?: return OfferResult(false, "Jugador no encontrado")
        if (p.roleSeason == season && p.role != 0 && role != p.role) return OfferResult(false, "Ya hiciste una promesa a ${p.name} esta temporada.")
        if (role == p.role) return OfferResult(true, "Sin cambios")
        p.role = role.coerceIn(0, 2)
        if (p.role != 0) { p.roleSeason = season; p.mood = (p.mood + 6).coerceIn(-50, 30) }
        return OfferResult(true, if (role == 1) "${p.name} se siente importante: promesa de titular." else if (role == 2) "${p.name} acepta la rotación." else "Promesa retirada.")
    }

    fun roleLabel(p: Player) = when (p.role) { 1 -> "Titular"; 2 -> "Rotación"; else -> "Sin promesa" }

    /** Cerrado: falta menos de 2 minutos para el partido, ya no se puede tocar la alineación. */
    fun isLocked(now: Long): Boolean = careerStarted && autoMode && nextSlotAt > 0 && nextSlotAt - now in 0..120_000

    class Referee(val name: String, val strictness: String)

    fun referee(): Referee {
        val h = (season * 31 + slotIndex * 17 + userClubId * 7).let { Math.abs(it) }
        val fl = countryInfo()?.first ?: Names.first
        val ll = countryInfo()?.last ?: Names.last
        val name = fl[h % fl.size].first() + ". " + ll[(h / 7) % ll.size]
        return Referee(name, listOf("Permisivo", "Normal", "Estricto")[(h / 3) % 3])
    }

    // ------------------------------------------------------------------ plantilla: datos derivados

    /** ATQ, MED, DEF, POR de la alineación actual. */
    fun lineStrengths(c: Club): IntArray {
        val xi = resolveLineup(c)
        val slots = c.formation.slots()
        val sum = DoubleArray(4); val n = IntArray(4)
        for (i in xi.indices) {
            val k = when (slots[i]) { Pos.FWD -> 0; Pos.MID -> 1; Pos.DEF -> 2; Pos.GK -> 3 }
            sum[k] += xi[i].ovr; n[k]++
        }
        return IntArray(4) { if (n[it] == 0) 0 else (sum[it] / n[it]).roundToInt() }
    }

    fun squadValue(c: Club): Long = c.players.sumOf { Economy.value(it).toLong() }
    fun avgAge(c: Club): Double = if (c.players.isEmpty()) 0.0 else c.players.map { it.age }.average()
    fun avgXI(c: Club): Int = resolveLineup(c).map { it.ovr }.average().let { if (it.isNaN()) 0 else it.roundToInt() }

    fun skillNames(p: Player): List<String> =
        if (p.pos == Pos.GK) listOf("Reflejos", "Manos", "Salida", "Saque", "Colocación", "Físico")
        else listOf("Ritmo", "Disparo", "Pase", "Regate", "Defensa", "Físico")

    fun skills(p: Player): IntArray {
        val off = when (p.pos) {
            Pos.GK -> intArrayOf(4, 5, -2, -6, 3, -3)
            Pos.DEF -> intArrayOf(-3, -14, -4, -10, 8, 6)
            Pos.MID -> intArrayOf(-1, -2, 7, 4, -4, -2)
            Pos.FWD -> intArrayOf(6, 8, -4, 5, -18, 0)
        }
        return IntArray(6) { i ->
            val h = ((p.id * 2654435761L + i * 40503L) ushr 3).toInt()
            (p.ovr + off[i] + (Math.abs(h) % 9) - 4).coerceIn(15, 99)
        }
    }

    fun specialty(p: Player): String {
        val l = when (p.pos) {
            Pos.GK -> listOf("Manos seguras", "Reflejos felinos", "Dueño del área")
            Pos.DEF -> listOf("Muro defensivo", "Anticipación", "Líder del vestuario")
            Pos.MID -> listOf("Pase milimétrico", "Motor infatigable", "Disparo lejano")
            Pos.FWD -> listOf("Goleador nato", "Velocista", "Rematador de cabeza")
        }
        return l[Math.abs(p.id * 7919) % 3]
    }

    fun xpToNext(p: Player): Int = if (p.ovr >= p.pot) 0 else 100 - p.xp

    // ------------------------------------------------------------------ subastas

    private var auctionsF: ArrayList<Auction>? = null
    private var nextAuctionId = 0
    private var auctionsShortened = false
    private var econV2 = false
    private var worldMixF = false

    val auctions: List<Auction> get() = auctionsF ?: ArrayList()

    private fun auctionList(): ArrayList<Auction> {
        var l = auctionsF
        if (l == null) { l = ArrayList(); auctionsF = l }
        return l
    }

    fun auctionPlayer(a: Auction): Player? = clubs.getOrNull(a.sellerId)?.players?.firstOrNull { it.id == a.playerId }

    /** Dinero del usuario comprometido en pujas en las que va ganando. */
    fun blockedMoney(): Long = auctions.filter { it.bidderId == userClubId && it.bidderId >= 0 }.sumOf { it.bid.toLong() }

    fun minNextBid(a: Auction): Int = if (a.bidderId < 0) a.bid else max(a.bid + 500, ((a.bid * 1.03) / 500.0).roundToInt() * 500 + 500)

    fun auctionPressure(a: Auction): Int {
        val p = auctionPlayer(a) ?: return 0
        val v = Economy.value(p).toDouble()
        return (a.bid / v * 100).roundToInt()
    }

    fun isPromising(p: Player) = p.age <= 21 && p.pot >= p.ovr + 8 && p.pot >= 65
    fun isProdigy(p: Player) = p.age <= 19 && p.pot >= 85

    private fun newAuction(now: Long, first: Boolean) {
        val taken = auctionList().map { it.playerId }.toSet()
        val pool = ArrayList<Player>()
        for (c in clubs) if (!c.isUser && c.players.size > 19) for (p in c.players) {
            if (p.id in taken || p.ovr < 40) continue
            pool.add(p)
        }
        if (pool.isEmpty()) return
        val gemPool = pool.filter { it.age <= 21 && it.pot >= it.ovr + 10 && it.pot >= 70 }
            .ifEmpty { pool.filter { it.age <= 22 && it.pot >= it.ovr + 8 && it.pot >= 66 } }
        val promPool = pool.filter { it.age <= 21 && it.pot >= it.ovr + 8 && it.pot >= 65 }
        val activeGems = auctionList().count { it.gem }
        val activeProms = auctionList().count { !it.gem && auctionPlayer(it)?.let { q -> isPromising(q) } == true }
        val gem = gemPool.isNotEmpty() && (activeGems < 3 || rnd.nextDouble() < 0.22)
        val prom = !gem && promPool.isNotEmpty() && (activeProms < 4 || rnd.nextDouble() < 0.28)
        val p = if (gem) gemPool.random(rnd) else if (prom) promPool.random(rnd) else {
            // reparto equilibrado: se favorecen los puestos con pocas subastas activas (porteros incluidos)
            val cnt = HashMap<Spot, Int>()
            for (au in auctionList()) auctionPlayer(au)?.let { q -> val sp = Spots.primary(q); cnt[sp] = (cnt[sp] ?: 0) + 1 }
            val w = DoubleArray(pool.size) {
                val q = pool[it]
                Math.pow(q.ovr / 50.0, 3.0) * (1.0 + 3.0 / (1 + (cnt[Spots.primary(q)] ?: 0))) * (if (q.pos == Pos.GK) 1.5 else 1.0)
            }
            pool[weighted(w)]
        }
        val v = Economy.value(p)
        val start = (((v * (0.72 + rnd.nextDouble() * 0.28)) / 500.0).roundToInt() * 500).coerceAtLeast(1000)
        // Subastas cortas: de 1 a 8 horas (las de joyas hasta 10); al crear el mundo, algunas cierran en minutos.
        val durMin = if (first) 10 + rnd.nextInt(350) else if (gem) 120 + rnd.nextInt(480) else 60 + rnd.nextInt(420)
        val end = now + durMin * 60_000L
        auctionList().add(Auction(++nextAuctionId, p.id, p.clubId, start, -1, end, now + (10 + rnd.nextInt(90)) * 60_000L, gem))
        if (!first && gem) log("💎 ¡Nueva joya única en subasta! ${p.name} (${p.pos.label}, ${p.ovr}, pot ${p.pot})")
        if (!first && alerts().any { it.matches(p) }) log("🔔 Alerta de mercado: ${p.name} (${p.pos.label}, ${p.ovr}, ${p.age} años) está en subasta.")
    }

    private fun aiBidder(a: Auction, newBid: Int): Club? {
        val cands = clubs.filter { !it.isUser && it.id != a.sellerId && it.id != a.bidderId && it.players.size < 27 && it.money >= newBid * 1.05 }
        if (cands.isEmpty()) return null
        val p = auctionPlayer(a)
        val w = DoubleArray(cands.size) { i ->
            val c = cands[i]
            val d = if (p == null) 0.0 else Math.abs(c.tier - (if (p.ovr >= 62) 1 else if (p.ovr >= 54) 2 else if (p.ovr >= 47) 3 else 4)).toDouble()
            1.0 / (1.0 + d)
        }
        return cands[weighted(w)]
    }

    /** Hace avanzar las subastas hasta `now`: pujas de la IA, cierres, reposición. */
    fun auctionTick(now: Long = System.currentTimeMillis()) {
        if (!careerStarted || fired) return
        val list = auctionList()
        var guard = 0
        if (!auctionsShortened) {
            auctionsShortened = true
            for (a in list) if (a.endsAt - now > 8 * 3_600_000L) a.endsAt = now + (30 + rnd.nextInt(450)) * 60_000L
        }
        if (!worldMixF) {
            worldMixF = true
            // partidas antiguas: casi todos eran del país elegido; se reparte la mitad por el mundo (con nombre acorde)
            if (country != 0) {
                val others = Countries.all.filter { it.id != country }
                fun mix(p: Player) {
                    if (p.nat != country || others.isEmpty() || rnd.nextDouble() >= 0.55) return
                    val n = others.random(rnd).id
                    p.nat = n; p.name = genName(n)
                }
                for (c in clubs) if (!c.isUser) for (p in c.players) mix(p)
                for (p in freeAgents) mix(p)
            }
        }
        if (!econV2) {
            econV2 = true
            val u = userClub
            u.capacity = (u.capacity * 1.5).toInt() / 50 * 50
            u.sponsor?.let { u.sponsor = Sponsor(it.name, (it.weekly * USER_SPONSOR_MULT).toInt(), it.weeksLeft, (it.winBonus * USER_SPONSOR_MULT).toInt()) }
            if (sponsorOffers.isNotEmpty()) sponsorOffers = ArrayList(sponsorOffersFor(u))
        }
        if (list.size < 30) { var n = 0; while (list.size < 30 && n++ < 40) newAuction(now, list.isEmpty() || list.size < 14) }
        val done = ArrayList<Auction>()
        for (a in list) {
            val p = auctionPlayer(a)
            if (p == null) { done.add(a); continue }
            // pujas de la IA hasta el momento actual o el cierre
            val limit = min(now, a.endsAt)
            while (a.nextAiAt <= limit && guard++ < 400) {
                val t = a.nextAiAt
                a.nextAiAt += (25 + rnd.nextInt(120)) * 60_000L
                val v = Economy.value(p).toDouble()
                val ratio = a.bid / v
                val pBid = when {
                    a.bidderId < 0 && ratio < 1.0 -> 0.55
                    ratio < 0.95 -> 0.6
                    ratio < 1.1 -> 0.35
                    ratio < 1.3 -> 0.12
                    else -> 0.03
                }
                if (rnd.nextDouble() >= pBid) continue
                val nb = if (a.bidderId < 0) a.bid else ((a.bid * (1.04 + rnd.nextDouble() * 0.05)) / 500.0).roundToInt() * 500 + 500
                val b = aiBidder(a, nb) ?: continue
                if (a.bidderId == userClubId) {
                    a.outbid = true
                    log("Te superaron en la puja por ${p.name}: ${money(nb)}")
                }
                a.bid = nb; a.bidderId = b.id
                if (t < 0) break
            }
            if (now >= a.endsAt) done.add(a)
        }
        for (a in done) { list.remove(a); settle(a) }
        // un fichaje puede dejar sin jugador a otra subasta (recorte de plantilla): se limpian antes de reponer
        list.removeAll { auctionPlayer(it) == null }
        var n = 0
        while (list.size < 30 && n++ < 40) newAuction(now, false)
    }

    private fun settle(a: Auction) {
        val p = auctionPlayer(a) ?: return
        if (a.bidderId < 0) return
        val seller = clubs[a.sellerId]
        val buyer = clubs[a.bidderId]
        if (seller.players.size <= 17 || (p.pos == Pos.GK && seller.players.count { it.pos == Pos.GK } <= 2)) {
            if (buyer.isUser) log("La subasta por ${p.name} se canceló (el vendedor no puede desprenderse de él).")
            return
        }
        var fee = a.bid
        if (buyer.isUser) {
            fee = (fee * (boostProvider?.invoke(a.endsAt)?.transferPrice ?: 1.0)).toInt()
            if (buyer.money < fee) { log("Perdiste la subasta por ${p.name}: no tenías fondos al cerrar."); return }
            if (buyer.players.size >= 30) { log("Ganaste la puja por ${p.name}, pero tu plantilla estaba llena."); return }
            transfer(p, buyer, fee, 3)
            auctionWins++
            log("¡Ganaste la subasta! ${p.name} es tuyo por ${money(fee)}")
        } else {
            if (buyer.money < fee) return
            transfer(p, buyer, fee, 2)
            if (a.userBid) log("${buyer.name} se llevó a ${p.name} por ${money(fee)}")
        }
    }

    fun placeBid(auctionId: Int, amount: Int, now: Long = System.currentTimeMillis()): OfferResult {
        windowGuard()?.let { return it }
        auctionTick(now)
        val a = auctions.firstOrNull { it.id == auctionId } ?: return OfferResult(false, "La subasta ya terminó")
        val p = auctionPlayer(a) ?: return OfferResult(false, "Jugador no disponible")
        val uc = userClub
        if (now >= a.endsAt) return OfferResult(false, "La subasta ya terminó")
        if (amount < minNextBid(a)) return OfferResult(false, "La puja mínima es ${money(minNextBid(a))}")
        val blocked = blockedMoney() - (if (a.bidderId == userClubId) a.bid else 0)
        if (uc.money - blocked < amount) return OfferResult(false, "No tienes fondos libres (${money(uc.money - blocked)}).")
        if (uc.players.size >= 30) return OfferResult(false, "Plantilla llena (máx. 30).")
        a.bid = amount; a.bidderId = userClubId; a.outbid = false; a.userBid = true
        dBid = 1
        return OfferResult(true, "Vas ganando la puja por ${p.name}: ${money(amount)}")
    }

    fun myAuctions(): List<Auction> = auctions.filter { it.userBid && (it.bidderId == userClubId || it.outbid) }.sortedBy { it.endsAt }

    // ------------------------------------------------------------------ cláusulas

    fun clauseOf(p: Player): Int =
        if (p.clause > 0) p.clause else (((Economy.value(p) * 2.4) / 500.0).roundToInt() * 500)

    fun setClause(playerId: Int, amount: Int): OfferResult {
        val p = userClub.players.firstOrNull { it.id == playerId } ?: return OfferResult(false, "Jugador no encontrado")
        val v = Economy.value(p)
        val a = amount.coerceIn((v * 1.5).toInt(), v * 6)
        p.clause = a
        return OfferResult(true, "Cláusula de ${p.name}: ${money(a)}")
    }

    fun payClause(playerId: Int): OfferResult {
        val p = findPlayer(playerId) ?: return OfferResult(false, "Jugador no encontrado")
        val uc = userClub
        if (p.clubId < 0 || p.clubId == uc.id) return OfferResult(false, "No se puede pagar la cláusula de este jugador.")
        val seller = clubs[p.clubId]
        val fee = (clauseOf(p) * (boostProvider?.invoke(System.currentTimeMillis())?.transferPrice ?: 1.0)).toInt()
        if (uc.players.size >= 30) return OfferResult(false, "Plantilla llena (máx. 30).")
        if (uc.money - blockedMoney() < fee) return OfferResult(false, "No tienes fondos libres (${money(fee)}).")
        if (seller.players.size <= 17 || (p.pos == Pos.GK && seller.players.count { it.pos == Pos.GK } <= 2))
            return OfferResult(false, "${seller.name} no puede quedarse sin ese jugador.")
        auctions.firstOrNull { it.playerId == p.id }?.let { auctionList().remove(it) }
        transfer(p, uc, fee, 3)
        log("Pagaste la cláusula de ${p.name}: ${money(fee)}")
        return OfferResult(true, "¡Rescindido! ${p.name} es tuyo por ${money(fee)}")
    }

    private fun clauseTriggers(uc: Club) {
        if (uc.players.size <= 17) return
        for (p in uc.players.toList()) {
            if (uc.players.size <= 17) return
            if (p.pos == Pos.GK && uc.players.count { it.pos == Pos.GK } <= 2) continue
            val cl = clauseOf(p)
            val v = Economy.value(p)
            if (cl > v * 3.2 || p.ovr < 50) continue
            if (rnd.nextDouble() > 0.006) continue
            val b = clubs.filter { !it.isUser && it.money >= cl && it.players.size < 27 }.randomOrNull(rnd) ?: continue
            transfer(p, b, cl, 3)
            log("${b.name} pagó la cláusula de ${p.name}: ${money(cl)}")
        }
    }

    // ------------------------------------------------------------------ crear juvenil

    private fun normCdf(z: Double): Double {
        val t = 1.0 / (1.0 + 0.2316419 * Math.abs(z))
        val d = 0.3989423 * Math.exp(-z * z / 2.0)
        val p = d * t * (0.3193815 + t * (-0.3565638 + t * (1.781478 + t * (-1.821256 + t * 1.330274))))
        return if (z > 0) 1.0 - p else p
    }

    fun youthMean(level: Int): Double = 44.0 + level * 4.5 + userClub.staffYouth * 1.5

    fun youthBuckets(): List<IntRange> = listOf(35..49, 50..59, 60..69, 70..79, 80..89, 90..95)

    /** Probabilidad (0..1) de cada rango de potencial para el nivel de cantera actual. */
    fun youthOdds(level: Int = userClub.youthLevel): List<Pair<IntRange, Double>> {
        val mu = youthMean(level); val sd = 11.0
        val bs = youthBuckets()
        return bs.mapIndexed { i, r ->
            val lo = if (i == 0) -99.0 else r.first - 0.5
            val hi = if (i == bs.size - 1) 99.0 else r.last + 0.5
            r to (normCdf((hi - mu) / sd) - normCdf((lo - mu) / sd)).coerceAtLeast(0.0)
        }
    }

    fun youthTypical(level: Int = userClub.youthLevel): IntRange {
        val mu = youthMean(level)
        return (mu - 9).roundToInt()..(mu + 9).roundToInt()
    }

    fun youthJewelProb(level: Int = userClub.youthLevel): Double = youthOdds(level).filter { it.first.first >= 80 }.sumOf { it.second }

    fun youthCreatedThisSeason(): Int = if (userClub.youthSeason == season) userClub.youthCreated else 0
    fun youthMaxPerSeason() = 3
    fun youthCost(): Int {
        val n = youthCreatedThisSeason()
        return if (n == 0) 0 else (8000 * Economy.scale[userClub.tier - 1] * n).toInt()
    }

    fun createYouth(pos: Pos, name: String): YouthResult {
        val uc = userClub
        if (uc.youthSeason != season) { uc.youthSeason = season; uc.youthCreated = 0 }
        if (uc.youthCreated >= youthMaxPerSeason()) return YouthResult(false, "Ya creaste ${youthMaxPerSeason()} juveniles esta temporada.")
        if (acad().size >= academyCap()) return YouthResult(false, "Cantera llena (${acad().size}/${academyCap()}). Asciende o libera a alguien.")
        val cost = youthCost()
        if (uc.money - blockedMoney() < cost) return YouthResult(false, "No tienes fondos (${money(cost)}).")
        val nm = name.trim().take(24).ifBlank { null }
        val p = newProspect(16 + rnd.nextInt(2), nm, pos)
        p.nat = if (country == 0) 0 else country
        uc.money -= cost
        acad().add(p)
        uc.youthCreated++
        log("Cantera: nuevo juvenil ${p.name} (${pos.label}, ${p.ovr})")
        return YouthResult(true, "¡${p.name} llega a la cantera! Ascéndelo al primer equipo cuando esté listo (Más → Cantera).", p)
    }

    // ------------------------------------------------------------------ cantera: equipo juvenil y su liga

    private var academyF: ArrayList<Player>? = null
    private var youthLogF: ArrayList<String>? = null
    var youthW = 0; private set
    var youthD = 0; private set
    var youthL = 0; private set
    var youthGF = 0; private set
    var youthGA = 0; private set
    var youthPromoted = 0; private set

    private fun acad(): ArrayList<Player> { var a = academyF; if (a == null) { a = ArrayList(); academyF = a }; return a }
    fun academy(): List<Player> = (academyF ?: ArrayList<Player>()).sortedWith(compareByDescending<Player> { it.ovr }.thenByDescending { it.pot })
    fun academyCap(): Int = 8 + userClub.youthLevel * 2 + filialLevel * 2
    fun youthLog(): List<String> = youthLogF ?: emptyList()
    fun academyStrength(): Double {
        val xi = acad().filter { it.youthLoan == 0 }.sortedByDescending { it.ovr }.take(11)
        if (xi.isEmpty()) return 0.0
        return (xi.sumOf { it.ovr } + (11 - xi.size) * 25) / 11.0
    }

    private fun newProspect(age: Int, forcedName: String? = null, forcedPos: Pos? = null): Player {
        val pos = forcedPos ?: Pos.values()[weighted(doubleArrayOf(0.6, 2.0, 2.0, 1.6))]
        val mu = youthMean(userClub.youthLevel)
        val pot = (mu + gauss() * 11.0).roundToInt().coerceIn(35, 95)
        val ovr = (pot * 0.5 + 6 + (age - 15) * 2 + rnd.nextInt(-3, 4)).roundToInt().coerceIn(24, pot)
        val nat = newNat()
        val p = Player(nextPlayerId++, forcedName ?: genName(nat), age, pos, ovr, pot, 0, 3, -2)
        p.nat = nat
        p.youth = true
        p.wage = Economy.wageFor(p)
        return p
    }

    /** Ascender un juvenil al primer equipo (máx. 30 jugadores). */
    fun promoteYouth(id: Int): OfferResult {
        val a = acad(); val p = a.firstOrNull { it.id == id } ?: return OfferResult(false, "Juvenil no encontrado.")
        if (p.youthLoan != 0) return OfferResult(false, "${p.name} está cedido esta temporada. Llámalo de vuelta primero.")
        val uc = userClub
        if (uc.players.size >= 30) return OfferResult(false, "Plantilla llena (máx. 30).")
        a.remove(p)
        p.clubId = uc.id; p.contract = 3; p.youth = true; p.mood = 6; p.fitness = 100
        p.wage = Economy.wageFor(p)
        uc.players.add(p)
        youthPromoted++
        pushPress("🌱", "${p.name} debuta en el primer equipo", "La joya de la cantera (${p.age} años, ${p.pos.label}) firma por 3 temporadas. La afición lo recibe con ilusión.")
        hypeDev = (hypeDev + 2).coerceIn(-50, 50)
        log("Cantera: ${p.name} asciende al primer equipo")
        return OfferResult(true, "¡${p.name} asciende al primer equipo!")
    }

    fun releaseYouth(id: Int): OfferResult {
        val a = acad(); val p = a.firstOrNull { it.id == id } ?: return OfferResult(false, "Juvenil no encontrado.")
        if (p.youthLoan != 0) return OfferResult(false, "${p.name} está cedido esta temporada.")
        if (heroIdF != 0 && p.id == heroIdF - 1) return OfferResult(false, "${p.name} es tu leyenda: no puedes echarlo de la cantera.")
        a.remove(p)
        return OfferResult(true, "${p.name} deja la cantera.")
    }

    /** Cede un juvenil a otro club por la temporada: no juega en tu Sub-20 pero crece más rápido. */
    fun loanYouth(id: Int): OfferResult {
        val a = acad(); val p = a.firstOrNull { it.id == id } ?: return OfferResult(false, "Juvenil no encontrado.")
        if (p.youthLoan != 0) return OfferResult(false, "${p.name} ya está cedido.")
        if (p.pot - p.ovr < 4) return OfferResult(false, "${p.name} ya casi no tiene margen: no le sirve la cesión.")
        if (p.age >= 19) return OfferResult(false, "A los 19 ya es tarde para ceder; asciéndelo o déjalo en la cantera.")
        if (a.count { it.youthLoan != 0 } >= 3) return OfferResult(false, "Máximo 3 juveniles cedidos a la vez.")
        p.youthLoan = max(1, season)
        log("Cantera: ${p.name} cedido por la temporada")
        return OfferResult(true, "${p.name} se va cedido; volverá al terminar la temporada con más nivel.")
    }

    fun recallYouth(id: Int): OfferResult {
        val p = acad().firstOrNull { it.id == id } ?: return OfferResult(false, "Juvenil no encontrado.")
        if (p.youthLoan == 0) return OfferResult(false, "${p.name} no está cedido.")
        p.youthLoan = 0
        return OfferResult(true, "${p.name} vuelve a la cantera (sin el empujón de la cesión).")
    }

    /** Un partido juvenil por cada partido del primer equipo. */
    private fun youthMatch(opp: Club) {
        if (academyF == null) seedAcademy()
        val ac = acad().filter { it.youthLoan == 0 }; if (ac.isEmpty()) return
        val xi = ac.sortedByDescending { it.ovr }.take(11)
        val mine = academyStrength()
        val theirs = teamStrength(opp) - 13.0 + gauss() * 2.0
        fun pois(l: Double): Int { val e = exp(-l); var k = 0; var pr = 1.0; do { k++; pr *= rnd.nextDouble() } while (pr > e && k < 9); return k - 1 }
        val gf = pois((1.25 * exp((mine - theirs) / 26.0)).coerceIn(0.2, 4.2))
        val ga = pois((1.25 * exp((theirs - mine) / 26.0)).coerceIn(0.2, 4.2))
        for (p in xi) p.apps++
        val wts = xi.map { when (it.pos) { Pos.FWD -> 3.0; Pos.MID -> 1.5; Pos.DEF -> 0.4; else -> 0.0 } }
        val sc = ArrayList<String>()
        repeat(gf) {
            val tot = wts.sum(); if (tot <= 0) return@repeat
            var x = rnd.nextDouble() * tot; var i = 0
            while (i < wts.size - 1 && x > wts[i]) { x -= wts[i]; i++ }
            xi[i].goals++; sc.add(xi[i].name.substringAfterLast(' '))
        }
        when { gf > ga -> youthW++; gf == ga -> youthD++; else -> youthL++ }
        youthGF += gf; youthGA += ga
        val lg = youthLogF ?: ArrayList<String>().also { youthLogF = it }
        lg.add(0, "Sub-20 $gf-$ga ${opp.name}" + (if (sc.isNotEmpty()) " · " + sc.joinToString() else ""))
        while (lg.size > 20) lg.removeAt(lg.size - 1)
        val lvl = userClub.youthLevel; val staff = userClub.staffYouth
        for (p in ac) {
            val gap = p.pot - p.ovr
            if (gap <= 0) continue
            val g = (0.20 + lvl * 0.03 + staff * 0.03 + (if (p in xi) 0.06 else 0.0)) * (if (p.age >= 18) 0.75 else 1.0) * min(1.0, gap / 6.0 + 0.2)
            p.progress += g * mentorMul(p) * heroMul(p)
            if (p.progress >= 1.0) { p.progress -= 1.0; p.ovr = min(p.pot, p.ovr + 1) }
        }
    }

    // ------------------------------------------------------------------ ojeadores por país
    private var tripF: ScoutTrip? = null
    fun scoutTrip(): ScoutTrip? = tripF
    fun scoutTripCost(countryId: Int): Int = (7000 * Economy.scale[userClub.tier - 1] * (if (countryId == country) 0.6 else 1.0) * (1.0 - 0.08 * skillLevel(0))).toInt()
    fun scoutTripWeeks(): Int = (4 - userClub.scoutLevel / 2).coerceIn(2, 4)

    fun startScoutTrip(countryId: Int): OfferResult {
        val t = tripF
        if (t != null && !t.done) return OfferResult(false, "Tus ojeadores ya están de viaje.")
        if (t != null && t.found.isNotEmpty()) return OfferResult(false, "Primero decide qué hacer con los jóvenes del último informe (o descártalos).")
        if (Countries.get(countryId) == null) return OfferResult(false, "País no válido.")
        val cost = scoutTripCost(countryId)
        if (userClub.money - blockedMoney() < cost) return OfferResult(false, "No tienes fondos (${money(cost)}).")
        userClub.money -= cost
        tripF = ScoutTrip(countryId, slotIndex, slotIndex + scoutTripWeeks())
        log("Ojeadores: viaje a ${Countries.get(countryId)?.name}")
        return OfferResult(true, "Tus ojeadores viajan a ${Countries.get(countryId)?.name}. Volverán en ${scoutTripWeeks()} semanas.")
    }

    private fun scoutTripWeekly() {
        val t = tripF ?: return
        if (t.done || slotIndex < t.readySlot) return
        t.done = true
        val n = (3 + userClub.scoutLevel / 2).coerceAtMost(6)
        val mu = youthMean(userClub.youthLevel) + 4 + userClub.scoutLevel * 2
        repeat(n) {
            val age = rnd.nextInt(15, 19)
            val pos = Pos.values()[weighted(doubleArrayOf(0.6, 2.0, 2.0, 1.6))]
            val pot = (mu + gauss() * 9.0).roundToInt().coerceIn(40, 95)
            val ovr = (pot * 0.5 + 6 + (age - 15) * 2 + rnd.nextInt(-3, 4)).roundToInt().coerceIn(24, pot)
            val p = Player(nextPlayerId++, genName(t.country), age, pos, ovr, pot, 0, 3, -2)
            p.nat = t.country; p.youth = true; p.wage = Economy.wageFor(p)
            t.found.add(p); t.fees.add(((pot - 38).coerceAtLeast(4) * 700 * Economy.scale[userClub.tier - 1]).toInt())
        }
        log("Ojeadores: informe de ${Countries.get(t.country)?.name} listo")
        pushMsg(0, "🔭", "Informe de tus ojeadores", "Volvieron de ${Countries.get(t.country)?.name} con ${t.found.size} jóvenes. Míralos en Más → Ojeadores.")
    }

    fun signProspect(index: Int): OfferResult {
        val t = tripF ?: return OfferResult(false, "No hay informe.")
        val p = t.found.getOrNull(index) ?: return OfferResult(false, "Jugador no disponible.")
        if (acad().size >= academyCap()) return OfferResult(false, "La cantera está llena (${academyCap()}). Libera o asciende a alguien.")
        val fee = t.fees[index]
        if (userClub.money - blockedMoney() < fee) return OfferResult(false, "No tienes fondos (${money(fee)}).")
        userClub.money -= fee
        acad().add(p)
        t.found.removeAt(index); t.fees.removeAt(index)
        log("Cantera: ficha a ${p.name} (${Countries.get(p.nat)?.name}) por ${money(fee)}")
        return OfferResult(true, "${p.name} (${p.ovr}/${p.pot}) se une a la cantera.")
    }

    fun discardScoutReport() { tripF = tripF?.takeIf { !it.done } }

    // ------------------------------------------------------------------ créditos bancarios y cantera filial
    private var bankLoansF: ArrayList<BankLoan>? = null
    private var bankLoanSeq = 0
    var missedPayments = 0; private set
    var filialCountry = 0; private set
    var filialLevel = 0; private set

    fun bankLoans(): List<BankLoan> = bankLoansF ?: emptyList()
    fun bankDebt(): Int = bankLoans().sumOf { it.remaining }
    /** Máximo de deuda total según el tamaño del club y la confianza de la junta. */
    fun loanLimit(): Int = (45000 * Economy.scale[userClub.tier - 1] * (0.5 + boardConfidence / 100.0)).toInt()
    fun loanAvailable(): Int = (loanLimit() - bankDebt()).coerceAtLeast(0)
    /** Interés por temporada: sube si la junta desconfía o el club está en rojo. */
    fun loanRate(): Double = (0.06 + (100 - boardConfidence) * 0.0012 + (if (userClub.money < 0) 0.04 else 0.0)).coerceIn(0.06, 0.20)
    fun loanQuote(amount: Int, seasons: Int): Pair<Int, Int> {
        val weeks = 23 * seasons
        val total = (amount * (1.0 + loanRate() * seasons)).toInt()
        return Pair(total, (total + weeks - 1) / weeks)
    }

    fun takeLoan(amount: Int, seasons: Int): OfferResult {
        if (seasons !in 1..3) return OfferResult(false, "Plazo no válido.")
        if (amount <= 0) return OfferResult(false, "Monto no válido.")
        if (bankLoans().size >= 3) return OfferResult(false, "Máximo 3 créditos a la vez.")
        if (amount > loanAvailable()) return OfferResult(false, "El banco solo te presta hasta ${money(loanAvailable())} ahora.")
        val (total, pay) = loanQuote(amount, seasons)
        val l = bankLoansF ?: ArrayList<BankLoan>().also { bankLoansF = it }
        l.add(BankLoan(++bankLoanSeq, amount, 23 * seasons, loanRate(), total, pay, 23 * seasons))
        userClub.money += amount
        log("Banco: crédito de ${money(amount)} a $seasons temporada(s)")
        return OfferResult(true, "El banco te presta ${money(amount)}. Pagarás ${money(pay)} por semana (total ${money(total)}).")
    }

    fun loanPayoffCost(l: BankLoan): Int {
        val princLeft = (l.principal.toLong() * l.weeksLeft / l.weeks).toInt().coerceAtMost(l.remaining)
        return princLeft + (l.remaining - princLeft) / 2
    }

    fun repayLoan(id: Int): OfferResult {
        val l = bankLoans().firstOrNull { it.id == id } ?: return OfferResult(false, "Crédito no encontrado.")
        val cost = loanPayoffCost(l)
        if (userClub.money - blockedMoney() < cost) return OfferResult(false, "No tienes fondos (${money(cost)}).")
        userClub.money -= cost
        bankLoansF?.remove(l)
        log("Banco: crédito saldado por ${money(cost)}")
        return OfferResult(true, "Saldas el crédito por ${money(cost)} (el banco perdona la mitad de los intereses que faltaban).")
    }

    private fun financeWeekly() {
        val l = bankLoansF
        if (l != null && l.isNotEmpty()) {
            for (x in ArrayList(l)) {
                val pay = min(x.weeklyPay, x.remaining)
                userClub.money -= pay
                x.remaining -= pay; x.weeksLeft--
                if (x.remaining <= 0 || x.weeksLeft <= 0) {
                    if (x.remaining > 0) userClub.money -= x.remaining
                    l.remove(x)
                    pushMsg(0, "🏦", "Crédito pagado", "Terminaste de pagar tu crédito. El banco te felicita.")
                }
            }
            if (userClub.money < 0) {
                missedPayments++
                boardConfidence = (boardConfidence - 1).coerceAtLeast(0)
                if (missedPayments % 5 == 1) pushMsg(0, "⚠️", "El banco aprieta", "Las cuotas te dejaron en números rojos. La junta no está contenta: vende jugadores o salda deuda.")
            }
        }
        if (filialCountry != 0) {
            userClub.money -= filialUpkeep()
        }
    }

    fun filialUpkeep(): Int = (80 * filialLevel * Economy.scale[userClub.tier - 1]).toInt()
    fun filialOpenCost(): Int = (25000 * Economy.scale[userClub.tier - 1]).toInt()
    fun filialUpgradeCost(): Int = (20000 * (filialLevel + 1) * Economy.scale[userClub.tier - 1]).toInt()

    fun openFilial(countryId: Int): OfferResult {
        if (filialCountry != 0) return OfferResult(false, "Ya tienes una filial en ${Countries.get(filialCountry)?.name}.")
        if (countryId == country) return OfferResult(false, "La filial debe estar en otro país.")
        if (Countries.get(countryId) == null) return OfferResult(false, "País no válido.")
        val cost = filialOpenCost()
        if (userClub.money - blockedMoney() < cost) return OfferResult(false, "No tienes fondos (${money(cost)}).")
        userClub.money -= cost
        filialCountry = countryId; filialLevel = 1
        log("Cantera filial abierta en ${Countries.get(countryId)?.name}")
        return OfferResult(true, "Abres una cantera filial en ${Countries.get(countryId)?.name}. Cada temporada enviará jóvenes de allí.")
    }

    fun upgradeFilial(): OfferResult {
        if (filialCountry == 0) return OfferResult(false, "No tienes filial.")
        if (filialLevel >= 3) return OfferResult(false, "La filial ya está al máximo.")
        val cost = filialUpgradeCost()
        if (userClub.money - blockedMoney() < cost) return OfferResult(false, "No tienes fondos (${money(cost)}).")
        userClub.money -= cost; filialLevel++
        return OfferResult(true, "Filial mejorada al nivel $filialLevel.")
    }

    fun closeFilial(): OfferResult {
        if (filialCountry == 0) return OfferResult(false, "No tienes filial.")
        filialCountry = 0; filialLevel = 0
        return OfferResult(true, "Cierras la cantera filial.")
    }

    private fun filialProspect(): Player {
        val age = rnd.nextInt(15, 18)
        val pos = Pos.values()[weighted(doubleArrayOf(0.6, 2.0, 2.0, 1.6))]
        val mu = youthMean(userClub.youthLevel) + filialLevel * 3
        val pot = (mu + gauss() * 10.0).roundToInt().coerceIn(38, 95)
        val ovr = (pot * 0.5 + 6 + (age - 15) * 2 + rnd.nextInt(-3, 4)).roundToInt().coerceIn(24, pot)
        val p = Player(nextPlayerId++, genName(filialCountry), age, pos, ovr, pot, 0, 3, -2)
        p.nat = filialCountry; p.youth = true; p.wage = Economy.wageFor(p)
        return p
    }

    /** Primera hornada de la cantera (carreras nuevas y partidas viejas sin cantera). */
    private fun seedAcademy() {
        if (academyF != null) return
        val a = acad()
        repeat(4) { a.add(newProspect(rnd.nextInt(15, 18))) }
    }

    private fun academyEndSeason(notes: MutableList<String>) {
        val ac = acad()
        val line = "Temporada $season: ${youthW}G ${youthD}E ${youthL}P · goles $youthGF-$youthGA"
        if (youthW + youthD + youthL > 0) {
            val lg = youthLogF ?: ArrayList<String>().also { youthLogF = it }
            lg.add(0, "🏁 $line")
            val tops = ac.sortedByDescending { it.goals }.firstOrNull { it.goals > 0 }
            notes.add("Sub-20: $line" + (tops?.let { " · goleador ${it.name} (${it.goals})" } ?: ""))
        }
        youthW = 0; youthD = 0; youthL = 0; youthGF = 0; youthGA = 0
        for (p in ArrayList(ac)) {
            if (p.youthLoan != 0) {
                val gap = p.pot - p.ovr
                val up = min(gap, 1 + rnd.nextInt(0, 3) + (if (p.age < 18) 1 else 0) + (if (gap >= 15) 1 else 0))
                if (up > 0) { p.ovr += up; notes.add("Cesión: ${p.name} vuelve más maduro (+$up, ahora ${p.ovr}/${p.pot}).") }
                p.youthLoan = 0
            }
            p.age++; p.goals = 0; p.apps = 0
            if (p.age >= 20 && heroIdF != 0 && p.id == heroIdF - 1) { ac.remove(p); p.clubId = userClub.id; p.contract = 4; p.youth = false; p.mood = 6; p.fitness = 100; p.wage = Economy.wageFor(p); userClub.players.add(p); notes.add("🌟 ${p.name}, tu leyenda, sube al primer equipo (${p.ovr}/${p.pot}).") }
            else if (p.age >= 20) { ac.remove(p); notes.add("${p.name} (${p.ovr}/${p.pot}) dejó la cantera por edad; asciéndelos antes de los 20.") }
            else if (p.age >= 19 && p.pot - p.ovr > 0) p.ovr = min(p.pot, p.ovr + 1 + rnd.nextInt(0, 3))
        }
        // plantilla corta: la cantera sube a los mejores para que el club pueda competir
        while (userClub.players.size < 18 && ac.isNotEmpty()) {
            val best = ac.filter { it.youthLoan == 0 }.maxByOrNull { it.ovr } ?: break
            if (promoteYouth(best.id).accepted) notes.add("Plantilla corta: ${best.name} asciende desde la cantera.") else break
        }
        val n = 3 + (if (userClub.youthLevel >= 3) 1 else 0) + (if (userClub.youthLevel >= 5) 1 else 0)
        val newOnes = ArrayList<String>()
        repeat(n) {
            if (ac.size >= academyCap()) return@repeat
            val p = newProspect(rnd.nextInt(15, 18)); p.pot = min(99, p.pot + skillLevel(1)); ac.add(p)
            newOnes.add("${p.name} (${p.pos.label}, ${p.ovr})")
        }
        if (filialCountry != 0) {
            val fn = ArrayList<String>()
            repeat(filialLevel) {
                if (ac.size >= academyCap()) return@repeat
                val p = filialProspect(); ac.add(p); fn.add("${p.name} (${p.pos.label}, ${p.ovr}/${p.pot})")
            }
            if (fn.isNotEmpty()) notes.add("Filial de ${Countries.get(filialCountry)?.name}: " + fn.joinToString())
        }
        notes.add(if (newOnes.isEmpty()) "Cantera llena: sube de nivel las instalaciones para más cupos." else "Cantera: " + newOnes.joinToString())
    }

    // ------------------------------------------------------------------ prensa, hinchada y ruedas de prensa

    private var pressF: ArrayList<PressItem>? = null
    private var pressQF: PressQ? = null
    /** Ilusión de la hinchada respecto a 50 (se guarda como desviación para que las partidas viejas queden en 50). */
    var hypeDev = 0; private set
    fun press(): List<PressItem> = pressF ?: emptyList()
    fun pressQuestion(): PressQ? = pressQF
    fun hype(): Int = (50 + hypeDev).coerceIn(0, 100)

    private fun pushPress(icon: String, title: String, body: String) {
        val l = pressF ?: ArrayList<PressItem>().also { pressF = it }
        l.add(0, PressItem(season, slotIndex + 1, icon, title, body))
        while (l.size > 60) l.removeAt(l.size - 1)
    }

    private fun <T> pick(vararg v: T): T = v[rnd.nextInt(v.size)]

    private fun pressAfterMatch(r: MatchReport) {
        val me = userClub.name
        val uG = if (r.userIsHome) r.result.homeGoals else r.result.awayGoals
        val oG = if (r.userIsHome) r.result.awayGoals else r.result.homeGoals
        val opp = if (r.userIsHome) r.awayName else r.homeName
        val won = if (r.userIsHome) r.result.homeWon else r.result.awayWon
        val lost = if (r.userIsHome) r.result.awayWon else r.result.homeWon
        val star = r.result.goals.filter { it.home == r.userIsHome }.groupBy { it.scorerId }.maxByOrNull { it.value.size }
        val starName = star?.let { r.playerNames[it.key] }
        val hat = if (star != null && star.value.size >= 3) starName else null
        hypeDev = (hypeDev + when { won -> if (r.classic) 4 else 2; lost -> if (r.classic) -4 else -2; else -> 0 }).coerceIn(-50, 50)
        val sc = "$uG-$oG"
        val e = when {
            hat != null -> Triple("🎩", "¡Triplete de $hat!", "$me se impone a $opp ($sc) con tres goles de $hat. La prensa ya habla de su futuro.")
            r.classic && won -> Triple("🔥", "Clásico para $me ($sc)", pick("La hinchada celebra hasta la madrugada la victoria ante $opp.", "El vestuario no esconde la alegría: ganar a $opp vale doble."))
            r.classic && lost -> Triple("💢", "Derrota en el clásico ($sc)", "$opp se lleva el duelo y la afición exige reacción. Se espera una semana caliente.")
            r.classic -> Triple("⚔", "Clásico sin vencedor ($sc)", "$me y $opp se reparten los puntos en un partido muy disputado.")
            won && uG - oG >= 3 -> Triple("💥", pick("Goleada de $me ($sc)", "¡Paliza a $opp!"), (starName?.let { "$it fue el más destacado. " } ?: "") + "$opp no encontró respuestas.")
            won && uG - oG == 1 && oG > 0 -> Triple("😅", "$me gana sufriendo ($sc)", "Triunfo ajustado ante $opp que mantiene la racha. Se vio un equipo con carácter.")
            won -> Triple("✅", "Victoria ante $opp ($sc)", (starName?.let { "$it marcó diferencias. " } ?: "") + "Los tres puntos dejan buen sabor en la hinchada.")
            lost && oG - uG >= 3 -> Triple("🚨", "Sonrojante derrota ($sc)", "$opp golea a $me y empiezan las críticas al entrenador.")
            lost -> Triple("❌", "Cae $me ante $opp ($sc)", pick("La hinchada espera una reacción inmediata.", "El equipo no estuvo fino y paga caro sus errores."))
            else -> Triple("🤝", "Reparto de puntos con $opp ($sc)", "Empate sin que ninguno haga mucho más para ganar.")
        }
        pushPress(e.first, e.second, e.third)
    }

    private fun pressWeek(userReport: MatchReport?) {
        if (!careerStarted) return
        val uc = userClub
        // rumores
        if (slotIndex % 3 == 1 && rnd.nextDouble() < 0.6) {
            val top = uc.players.sortedByDescending { it.ovr }.take(6)
            val buyers = clubs.filter { !it.isUser && it.tier <= uc.tier }
            if (top.isNotEmpty() && buyers.isNotEmpty()) {
                val p = top[rnd.nextInt(top.size)]; val b = buyers[rnd.nextInt(buyers.size)]
                pushPress("🕵", "Rumor: ${b.name} sigue a ${p.name}", pick("Fuentes cercanas aseguran que preparan una oferta por el ${p.pos.label} de ${p.age} años.", "Se le vio a un enviado de ${b.name} en tu estadio. ¿Habrá oferta?"))
            }
        }
        // tabla
        if (slotIndex % 5 == 4) {
            val tb = standings(uc.tier); val rank = tb.indexOfFirst { it.clubId == uc.id } + 1
            if (rank > 0) {
                val e = when {
                    rank == 1 -> Triple("👑", "${uc.name}, líder de la liga", "La afición sueña con el título: ${hype()}% de ilusión.")
                    rank <= 3 -> Triple("📈", "${uc.name} pelea arriba (puesto $rank)", "El equipo está en zona alta. ¿Se atreverá a soñar?")
                    rank >= tb.size - 2 -> Triple("📉", "${uc.name} en zona de descenso", "La presión sube y la hinchada pide soluciones.")
                    else -> Triple("📰", "${uc.name} en el puesto $rank", "Mitad de tabla: toca decidir si se mira arriba o abajo.")
                }
                pushPress(e.first, e.second, e.third)
            }
        }
        // rueda de prensa
        if (pressQF == null && slotIndex % 5 == 2 && rnd.nextDouble() < 0.7) {
            val last = uc.form.lastOrNull()
            val q = when {
                userReport != null && userReport.classic -> PressQ(3, slotIndex, "Periodistas: ¿qué significa el clásico para usted?", listOf("Les ganaremos siempre", "Respeto a un gran rival", "Es un partido más"))
                last == 'W' -> PressQ(0, slotIndex, "Periodistas: ¿cuál es el secreto de este gran momento?", listOf("Humildad: aún falta mucho", "Vamos a por el título", "El mérito es de los jugadores"))
                last == 'L' -> PressQ(1, slotIndex, "Periodistas: ¿qué pasó en el último partido?", listOf("Es culpa mía", "El árbitro nos perjudicó", "A trabajar y levantar la cabeza"))
                else -> PressQ(2, slotIndex, "Periodistas: ¿habrá refuerzos en el mercado?", listOf("Sí, vendrán refuerzos", "Confío en mi plantilla", "No hablo de mercado"))
            }
            pressQF = q
        } else if (pressQF != null && slotIndex - pressQF!!.week > 6) pressQF = null
    }

    fun answerPress(opt: Int): OfferResult {
        val q = pressQF ?: return OfferResult(false, "No hay rueda de prensa pendiente.")
        if (opt !in q.opts.indices) return OfferResult(false, "Respuesta no válida.")
        // efecto: (ánimo de la plantilla, ilusión de la hinchada)
        val fx = when (q.kind) {
            0 -> arrayOf(1 to 1, 0 to 4, 3 to 1)
            1 -> arrayOf(2 to -1, 0 to 2, 1 to 1)
            2 -> arrayOf(-1 to 3, 2 to 0, 0 to 0)
            else -> arrayOf(0 to 4, 1 to 1, 0 to 0)
        }[opt]
        val risky = (q.kind == 0 && opt == 1) || (q.kind == 1 && opt == 1) || (q.kind == 3 && opt == 0)
        var mood = fx.first; var hype = fx.second
        if (risky && rnd.nextDouble() < 0.3) { mood = -2; hype = -2 }
        for (p in userClub.players) p.mood = (p.mood + mood).coerceIn(-30, 30)
        hypeDev = (hypeDev + hype).coerceIn(-50, 50)
        pressQF = null
        pushPress("🎤", "\"${q.opts[opt]}\"", if (risky && (mood < 0)) "Las palabras del entrenador no cayeron bien en el vestuario ni en la grada." else "Declaraciones del entrenador tras la rueda de prensa. La afición toma nota.")
        val msg = (if (mood != 0) "Ánimo del vestuario ${if (mood > 0) "+" else ""}$mood. " else "") + (if (hype != 0) "Ilusión de la hinchada ${if (hype > 0) "+" else ""}$hype." else "Sin cambios en la hinchada.")
        return OfferResult(true, msg.trim())
    }

    // ------------------------------------------------------------------ seleccionador: convocatoria de tu país

    private var callUpF: ArrayList<Int>? = null
    private var natFormF = 0
    private var natStyleF = 0
    fun callUpLimit(pos: Pos) = when (pos) { Pos.GK -> 3; Pos.DEF -> 7; Pos.MID -> 7; Pos.FWD -> 5 }
    fun callUpIds(): List<Int> = callUpF ?: emptyList()
    // --- elegir qué selección diriges
    private var natCountryF = 0
    private var natJobSeasonF = 0
    private var natPoolF: ArrayList<Player>? = null
    private var natPoolSeq = 0
    /** País de la selección que diriges (por defecto, el de tu club). */
    fun natCountry(): Int = if (natCountryF != 0 && Countries.get(natCountryF) != null) natCountryF else country
    fun natIsOwn(): Boolean = natCountry() == country
    fun natPool(): List<Player> = natPoolF ?: emptyList()
    private fun ownHomeLevel(): Double = clubs.flatMap { it.players }.filter { it.nat == country }.sortedByDescending { it.ovr }.take(11).map { it.ovr }.average().let { if (it.isNaN()) 60.0 else it }
    /** Nivel aproximado de la selección de un país. */
    fun natLevel(id: Int): Double = if (id == country) ownHomeLevel() else ownHomeLevel() + java.util.Random(id * 7919L).nextGaussian() * 2.5 - 2.0
    fun natRealPlayers(id: Int): Int = clubs.sumOf { c -> c.players.count { it.nat == id } }
    fun natCanSwitch(): Boolean = natJobSeasonF != season

    private fun natPlayer(nc: Int, pos: Pos, level: Double, young: Boolean): Player {
        val age = if (young) 19 + rnd.nextInt(4) else 22 + rnd.nextInt(13)
        val ovr = (level + gauss() * 4.0).roundToInt().coerceIn(35, 92)
        val pot = if (age < 25) min(95, ovr + 2 + rnd.nextInt(7)) else ovr
        val c = Countries.get(nc)
        val nm = c?.let { it.first[rnd.nextInt(it.first.size)] + " " + it.last[rnd.nextInt(it.last.size)] } ?: "Jugador"
        val p = Player(-1_000_000 - (++natPoolSeq), nm, age, pos, ovr, pot, 0, 1, -1 - nc)
        p.nat = nc
        return p
    }

    private fun fillNatPool(nc: Int) {
        val l = natPoolF ?: ArrayList<Player>().also { natPoolF = it }
        val plan = listOf(Pos.GK to 3, Pos.DEF to 8, Pos.MID to 8, Pos.FWD to 5)
        val level = natLevel(nc)
        for ((pos, n) in plan) repeat(n - l.count { it.pos == pos }) { l.add(natPlayer(nc, pos, level, false)) }
    }

    private fun natPoolEndSeason() {
        val l = natPoolF ?: return
        val it = l.iterator()
        while (it.hasNext()) {
            val p = it.next()
            p.age++
            when {
                p.age < 25 -> p.ovr = min(p.pot, p.ovr + rnd.nextInt(0, 4))
                p.age >= 32 -> p.ovr = max(30, p.ovr - rnd.nextInt(0, 3))
            }
            if (p.age >= 37 || (p.age >= 34 && rnd.nextDouble() < 0.4)) it.remove()
        }
        val nc = natCountryF
        if (nc != 0) {
            val plan = listOf(Pos.GK to 3, Pos.DEF to 8, Pos.MID to 8, Pos.FWD to 5)
            for ((pos, n) in plan) repeat(n - l.count { it.pos == pos }) { l.add(natPlayer(nc, pos, natLevel(nc), true)) }
        }
    }

    fun setNatCountry(id: Int): OfferResult {
        val c = Countries.get(id) ?: return OfferResult(false, "País no válido.")
        if (id == natCountry()) return OfferResult(false, "Ya diriges a ${c.name}.")
        if (!natCanSwitch()) return OfferResult(false, "Solo puedes cambiar de selección una vez por temporada.")
        natCountryF = if (id == country) 0 else id
        natJobSeasonF = season
        natPoolF = null
        if (natCountryF != 0) fillNatPool(id)
        callUpF = ArrayList(); natFormF = 0; natStyleF = 0
        autoCallUp()
        log("🎽 Nuevo cargo: seleccionador de ${c.name}")
        return OfferResult(true, "Ahora diriges a la selección de ${c.name} ${c.flag}. Convocatoria armada automáticamente: ajústala a tu gusto.")
    }

    fun callUpPool(): List<Player> { val nc = natCountry(); return (clubs.flatMap { it.players }.filter { it.nat == nc && nc != 0 } + (if (nc != country) natPool() else emptyList())).sortedByDescending { it.ovr } }
    fun callUpPlayers(): List<Player> { val ids = callUpIds().toHashSet(); return callUpPool().filter { it.id in ids } }
    fun natFormation(): Formation = if (natFormF > 0) Formation.values()[(natFormF - 1).coerceIn(0, Formation.values().size - 1)] else Formation.F442
    fun natStyle(): Style = if (natStyleF > 0) Style.values()[(natStyleF - 1).coerceIn(0, Style.values().size - 1)] else Style.BALANCED
    fun changeNatFormation(f: Formation) { natFormF = f.ordinal + 1 }
    fun changeNatStyle(s: Style) { natStyleF = s.ordinal + 1 }
    fun hasNatTactics() = natFormF > 0

    fun toggleCallUp(id: Int): OfferResult {
        val p = callUpPool().firstOrNull { it.id == id } ?: return OfferResult(false, "Jugador no disponible para tu selección.")
        val l = callUpF ?: ArrayList<Int>().also { callUpF = it }
        if (l.remove(id)) return OfferResult(true, "${p.name} sale de la convocatoria.")
        val have = callUpPlayers().count { it.pos == p.pos }
        if (have >= callUpLimit(p.pos)) return OfferResult(false, "Ya tienes ${callUpLimit(p.pos)} ${p.pos.label} convocados.")
        l.add(id)
        return OfferResult(true, "${p.name} convocado.")
    }

    fun autoCallUp() {
        val l = ArrayList<Int>()
        val pool = callUpPool()
        for (pos in Pos.values()) l.addAll(pool.filter { it.pos == pos }.take(callUpLimit(pos)).map { it.id })
        callUpF = l
    }

    fun clearCallUp() { callUpF = ArrayList() }
    fun callUpSize() = callUpPlayers().size


    // ------------------------------------------------------------------ aprender posiciones

    fun learnLimit() = 2 + userClub.staffCoach / 2
    fun learningPlayers(): List<Player> = userClub.players.filter { it.learnSpot > 0 }
    fun learnCost(p: Player): Int = p.wage * 3 + (1500 * Economy.scale[userClub.tier - 1]).toInt()
    fun learnOptions(p: Player): List<Spot> = if (p.learnSpot > 0) emptyList() else Spots.learnable(p)
    fun learnWeeksEstimate(p: Player): Int {
        val rate = learnRate(p)
        return kotlin.math.ceil((100 - p.learnProg) / rate).toInt()
    }
    private fun learnRate(p: Player): Double =
        (7.0 + userClub.staffCoach * 2.0) * (if (p.age <= 24) 1.2 else if (p.age <= 29) 1.0 else 0.7)

    fun startLearning(playerId: Int, spotIndex: Int): OfferResult {
        val p = userClub.players.firstOrNull { it.id == playerId } ?: return OfferResult(false, "Jugador no encontrado.")
        val spot = Spot.values().getOrNull(spotIndex) ?: return OfferResult(false, "Posición no válida.")
        if (p.learnSpot > 0) return OfferResult(false, "${p.name} ya está aprendiendo una posición.")
        if (spot !in Spots.learnable(p)) return OfferResult(false, "${p.name} no puede aprender de ${spot.full}.")
        if (learningPlayers().size >= learnLimit()) return OfferResult(false, "Ya hay ${learnLimit()} jugadores aprendiendo (sube el nivel del entrenador para más).")
        val cost = learnCost(p)
        if (userClub.money - blockedMoney() < cost) return OfferResult(false, "No tienes fondos (${money(cost)}).")
        userClub.money -= cost
        p.learnSpot = spot.ordinal + 1; p.learnProg = 0
        return OfferResult(true, "${p.name} empieza a aprender de ${spot.full} (~${learnWeeksEstimate(p)} semanas, ${money(cost)}).")
    }

    fun cancelLearning(playerId: Int): OfferResult {
        val p = userClub.players.firstOrNull { it.id == playerId } ?: return OfferResult(false, "Jugador no encontrado.")
        if (p.learnSpot == 0) return OfferResult(false, "No está aprendiendo nada.")
        p.learnSpot = 0; p.learnProg = 0
        return OfferResult(true, "${p.name} deja el aprendizaje (no se devuelve el dinero).")
    }

    private fun learningWeek(c: Club) {
        for (p in c.players) {
            if (p.learnSpot <= 0) continue
            if (p.injured > 0) continue
            p.learnProg += learnRate(p).roundToInt()
            if (p.learnProg >= 100) {
                val spot = Spot.values().getOrNull(p.learnSpot - 1)
                p.learnSpot = 0; p.learnProg = 0
                if (spot != null && Spots.alts(p).size < 5) {
                    p.learnedMask = p.learnedMask or (1 shl spot.ordinal)
                    Spots.invalidate(p)
                    log("📚 ${p.name} aprendió a jugar de ${spot.full}")
                    pushPress("📚", "${p.name} ya juega de ${spot.label}", "Tras semanas de trabajo, ${p.name} domina una nueva posición: ${spot.full}. Más opciones para el entrenador.")
                }
            }
        }
    }

    // ------------------------------------------------------------------ entrenadores rivales

    class Coach(val name: String, val age: Int, val trait: String, val traitId: Int) : Serializable

    /** Entrenador de un club de la IA: se calcula siempre igual a partir del club y de la época (cambia cada 3 temporadas). */
    fun coachOf(c: Club, s: Int = season): Coach {
        val r = java.util.Random(c.id * 7727L + (s / 3) * 131L + 17L)
        val ct = Countries.get(country)
        val nm = if (ct != null) ct.first[r.nextInt(ct.first.size)] + " " + ct.last[r.nextInt(ct.last.size)]
        else Names.first[r.nextInt(Names.first.size)] + " " + Names.last[r.nextInt(Names.last.size)]
        val traitId = r.nextInt(5)
        return Coach(nm, 38 + r.nextInt(27), COACH_TRAITS[traitId], traitId)
    }

    private fun coachBoost(c: Club): Double = when (coachOf(c).traitId) { 0 -> 1.008; 1 -> 1.005; else -> 1.0 }


    // ------------------------------------------------------------------ rehabilitación, vicecapitán e informe del rival
    fun rehabCost(p: Player): Int = p.wage * 3 + 1500
    fun canRehab(p: Player) = p.clubId == userClubId && p.injured == 0 && p.recov > 0
    fun rehab(id: Int): OfferResult {
        val p = userClub.players.firstOrNull { it.id == id } ?: return OfferResult(false, "Jugador no encontrado.")
        if (!canRehab(p)) return OfferResult(false, "${p.name} no necesita rehabilitación.")
        val c = rehabCost(p)
        if (userClub.money - blockedMoney() < c) return OfferResult(false, "No tienes fondos (${money(c)}).")
        userClub.money -= c; p.recov = 0
        return OfferResult(true, "${p.name} completa su rehabilitación y ya no tiene riesgo de recaída.")
    }
    fun injuryAdvice(p: Player): String = when {
        p.injured > 0 -> "Baja ${p.injured} semana(s); después tendrá ${if (p.injType >= 5) 4 else if (p.injType >= 3) 3 else 2} semanas de riesgo de recaída."
        p.recov > 0 -> "Recuperándose: ${p.recov} semana(s) con riesgo de recaída si juega. Mejor rehabilitarlo o darle descanso."
        p.injCount >= 3 -> "Propenso a lesiones (${p.injCount} en tu club)."
        else -> ""
    }

    private var viceIdF = 0
    fun vice(): Player? {
        val uc = userClub; val cap = captain()
        uc.players.firstOrNull { it.id == viceIdF - 1 && it.id != cap?.id }?.let { return it }
        val xi = uc.lineup.toSet()
        return uc.players.filter { it.id != cap?.id }.maxByOrNull { leadership(it) + (if (it.id in xi) 15 else 0) }
    }
    fun viceChosen(): Boolean = userClub.players.any { it.id == viceIdF - 1 }
    fun setVice(playerId: Int): OfferResult {
        val p = userClub.players.firstOrNull { it.id == playerId } ?: return OfferResult(false, "Jugador no encontrado")
        if (p.id == captain()?.id) return OfferResult(false, "${p.name} ya es el capitán.")
        viceIdF = p.id + 1
        return OfferResult(true, "${p.name} es el nuevo vicecapitán (liderazgo ${leadership(p)}).")
    }
    fun clearVice() { viceIdF = 0 }

    /** Resumen del próximo rival de liga para decidir la táctica. */
    fun rivalReport(): List<String> {
        val ni = nextInfo() ?: return emptyList()
        if (ni.opponentId < 0) return listOf("Partido de copa: el rival se define en el sorteo.")
        val opp = clubs.getOrNull(ni.opponentId) ?: return emptyList()
        val me = userClub
        val out = ArrayList<String>()
        val tab = standings(me.tier)
        val rank = tab.indexOfFirst { it.clubId == opp.id } + 1
        val st = tab.firstOrNull { it.clubId == opp.id }
        out.add("🆚 ${opp.name} · ${if (ni.home) "juegas en casa" else "juegas de visita"}")
        if (rank > 0 && st != null) out.add("📊 Va ${rank}º con ${st.points} pts (${st.won}G ${st.drawn}E ${st.lost}P, goles ${st.gf}-${st.ga})")
        val form = opp.form.takeLast(5).joinToString(" ") { when (it) { 'W' -> "🟢"; 'D' -> "🟡"; else -> "🔴" } }
        out.add("📈 Últimos 5: ${if (form.isEmpty()) "sin partidos" else form}")
        val mine = teamStrength(me); val theirs = teamStrength(opp)
        val diff = mine - theirs
        out.add("⚖ Fuerza: tú ${"%.1f".format(mine)} · ellos ${"%.1f".format(theirs)} → ${when { diff > 4 -> "eres claro favorito"; diff > 1 -> "eres ligero favorito"; diff > -1 -> "partido parejo"; diff > -4 -> "ellos son ligeros favoritos"; else -> "ellos son claros favoritos" }}")
        val ok = opp.players.filter { it.available }
        val star = opp.players.maxByOrNull { it.ovr }
        if (star != null) out.add("⭐ Su mejor jugador: ${star.name} (${Spots.primary(star).label}, ${star.ovr})${if (!star.available) " · ${star.statusTag}" else ""}")
        val sc = opp.players.maxByOrNull { it.goals }
        if (sc != null && sc.goals > 0) out.add("⚽ Goleador: ${sc.name} con ${sc.goals}")
        val out2 = opp.players.count { !it.available }
        if (out2 > 0) out.add("🩹 Bajas del rival: $out2 (${opp.players.filter { !it.available }.sortedByDescending { it.ovr }.take(3).joinToString { it.name }})")
        fun line(c: Club, pos: Pos, n: Int) = c.players.filter { it.pos == pos }.sortedByDescending { it.ovr }.take(n).map { it.ovr }.average().let { if (it.isNaN()) 0.0 else it }
        val lines = listOf(Triple("defensa", line(me, Pos.DEF, 4), line(opp, Pos.DEF, 4)), Triple("medio campo", line(me, Pos.MID, 3), line(opp, Pos.MID, 3)), Triple("ataque", line(me, Pos.FWD, 3), line(opp, Pos.FWD, 3)))
        val best = lines.maxByOrNull { it.second - it.third }!!; val worst = lines.minByOrNull { it.second - it.third }!!
        if (best.second - best.third >= 2) out.add("✅ Ventaja en ${best.first} (${best.second.toInt()} vs ${best.third.toInt()}): explótala.")
        if (worst.second - worst.third <= -2) out.add("⚠ Desventaja en ${worst.first} (${worst.second.toInt()} vs ${worst.third.toInt()}): refuérzala o cuídate.")
        val conc = st?.let { if (it.won + it.drawn + it.lost > 0) it.ga.toDouble() / (it.won + it.drawn + it.lost) else 1.3 } ?: 1.3
        val sco = st?.let { if (it.won + it.drawn + it.lost > 0) it.gf.toDouble() / (it.won + it.drawn + it.lost) else 1.3 } ?: 1.3
        out.add("💡 " + when { conc >= 1.7 -> "Defiende mal (${"%.1f".format(conc)} goles en contra por partido): ataca con decisión."; sco >= 1.9 -> "Marca mucho (${"%.1f".format(sco)} por partido): no te descuides atrás."; ok.size < 11 -> "Llega con pocos jugadores disponibles."; else -> "Sin puntos débiles claros: mantén tu plan." })
        return out
    }

    // ------------------------------------------------------------------ retiros con homenaje

    private var legendsF: ArrayList<String>? = null
    fun legends(): List<String> = legendsF ?: emptyList()

    // ------------------------------------------------------------------ mentores, relaciones y leyendas retiradas
    private var mentorsF: HashMap<Int, Int>? = null
    private var bondsF: ArrayList<Bond>? = null
    private var bondSeq = 0
    private var starsF: ArrayList<RetiredStar>? = null

    fun mentorPairs(): Map<Int, Int> = mentorsF ?: emptyMap()
    fun mentorOf(menteeId: Int): Player? { val mid = mentorsF?.get(menteeId) ?: return null; return userClub.players.firstOrNull { it.id == mid } }
    fun isMentor(p: Player): Boolean = mentorsF?.containsValue(p.id) == true
    fun mentorCandidates(): List<Player> = userClub.players.filter { it.age >= 27 && leadership(it) >= 55 && traitOf(it) != 2 && !isMentor(it) }.sortedByDescending { leadership(it) }
    fun menteeCandidates(): List<Player> = (userClub.players.filter { it.age <= 22 && it.ovr < it.pot } + academy().filter { it.youthLoan == 0 && it.ovr < it.pot }).filter { mentorsF?.containsKey(it.id) != true }.sortedByDescending { it.pot }
    fun mentorMul(p: Player): Double {
        val m = mentorOf(p.id) ?: return 1.0
        return if (traitOf(m) == 1 || traitOf(m) == 4) 1.5 else 1.3
    }

    fun assignMentor(menteeId: Int, mentorId: Int = 0): OfferResult {
        val mp = mentorsF ?: HashMap<Int, Int>().also { mentorsF = it }
        if (mp.size >= 2 + skillLevel(1) / 2) return OfferResult(false, "Máximo ${2 + skillLevel(1) / 2} parejas de mentoría a la vez.")
        val mentee = menteeCandidates().firstOrNull { it.id == menteeId } ?: return OfferResult(false, "Joven no disponible.")
        val mentor = (if (mentorId == 0) mentorCandidates().firstOrNull { it.id != menteeId } else mentorCandidates().firstOrNull { it.id == mentorId })
            ?: return OfferResult(false, "No tienes veteranos con liderazgo suficiente (27+ años y liderazgo 55+) sin ocupar.")
        mp[mentee.id] = mentor.id
        mentor.mood = (mentor.mood + 2).coerceIn(-50, 30)
        log("Mentoría: ${mentor.name} apadrina a ${mentee.name}")
        return OfferResult(true, "${mentor.name} apadrina a ${mentee.name}: crecerá ${if (mentorMul(mentee) >= 1.5) "50" else "30"}% más rápido.")
    }

    fun endMentor(menteeId: Int): OfferResult {
        if (mentorsF?.remove(menteeId) == null) return OfferResult(false, "No hay mentoría.")
        return OfferResult(true, "Mentoría terminada.")
    }

    fun bonds(): List<Bond> = bondsF?.filter { !it.broken } ?: emptyList()
    fun bondsOf(p: Player): List<Bond> = bonds().filter { it.a == p.id || it.b == p.id }
    fun bondName(b: Bond, meId: Int): String { val o = if (b.a == meId) b.b else b.a; return userClub.players.firstOrNull { it.id == o }?.name ?: "?" }

    /** Ajuste a la química: amigos juntos en el once suman, rivales juntos restan. */
    fun bondChemistry(): Double {
        val xi = userClub.lineup.toSet()
        var s = 0.0
        for (b in bonds()) if (b.a in xi && b.b in xi) s += if (b.kind == 1) 1.2 else -1.8
        return s.coerceIn(-6.0, 6.0)
    }

    private fun mentorsWeekly() {
        val mp = mentorsF ?: return
        val acadIds = academy().map { it.id }.toSet()
        val inClub = userClub.players.map { it.id }.toSet()
        for ((mentee, mentor) in HashMap(mp)) if (mentor !in inClub || (mentee !in inClub && mentee !in acadIds)) mp.remove(mentee)
    }

    private fun mentorsEndSeason(notes: MutableList<String>) {
        val mp = mentorsF ?: return
        for ((menteeId, mentorId) in HashMap(mp)) {
            val mentee = userClub.players.firstOrNull { it.id == menteeId } ?: academy().firstOrNull { it.id == menteeId }
            val mentor = userClub.players.firstOrNull { it.id == mentorId }
            if (mentee == null || mentor == null) { mp.remove(menteeId); continue }
            if (mentee.ovr < mentee.pot && rnd.nextDouble() < 0.25) { mentee.pot = min(99, mentee.pot + 1); notes.add("Mentoría: ${mentor.name} le transmitió su oficio a ${mentee.name} (+1 de potencial, ahora ${mentee.pot}).") }
            if (mentee.age >= 23 || mentee.ovr >= mentee.pot) { mp.remove(menteeId); notes.add("Mentoría terminada: ${mentee.name} ya no necesita padrino.") }
        }
    }

    private fun bondsWeekly() {
        val uc = userClub; val pl = uc.players
        val list = bondsF ?: ArrayList<Bond>().also { bondsF = it }
        // vínculos rotos: si un amigo se va, el otro lo extraña
        for (b in list) {
            if (b.broken) continue
            val pa = pl.firstOrNull { it.id == b.a }; val pb = pl.firstOrNull { it.id == b.b }
            if (pa != null && pb != null) continue
            b.broken = true
            val left = pa ?: pb
            if (b.kind == 1 && left != null) { left.mood = (left.mood - 4).coerceIn(-50, 30); pushMsg(0, "💔", "${left.name} extraña a un amigo", "Su amigo dejó el club y anda desanimado (moral −4).") }
        }
        while (list.size > 40) list.removeAt(0)
        if (pl.size < 10 || slotIndex % 3 != 2) return
        repeat(3) {
        val active = list.filter { !it.broken }
        if (active.size < 10 && rnd.nextDouble() < 0.6) {
            val a = pl[rnd.nextInt(pl.size)]; val b = pl[rnd.nextInt(pl.size)]
            if (a.id != b.id && active.none { (it.a == a.id && it.b == b.id) || (it.a == b.id && it.b == a.id) } && active.count { it.a == a.id || it.b == a.id } < 2 && active.count { it.a == b.id || it.b == b.id } < 2) {
                val friendly = (a.nat == b.nat && a.nat != 0 && rnd.nextDouble() < 0.5) || traitOf(a) == 3 || traitOf(b) == 3
                val rivalry = a.pos == b.pos && min(a.ovr, b.ovr) >= 60 && (traitOf(a) == 2 || traitOf(b) == 2 || traitOf(a) == 6 || traitOf(b) == 6 || rnd.nextDouble() < 0.25)
                val kind = when { rivalry && !friendly -> 2; friendly && a.pos != b.pos -> 1; friendly -> 1; else -> 0 }
                if (kind != 0) list.add(Bond(++bondSeq, a.id, b.id, kind, season))
            }
        }
        }
        // roces entre rivales
        val riv = list.filter { !it.broken && it.kind == 2 }
        if (riv.isNotEmpty() && rnd.nextDouble() < 0.12) {
            val r = riv[rnd.nextInt(riv.size)]
            val pa = pl.first { it.id == r.a }; val pb = pl.first { it.id == r.b }
            if (inboxF?.none { it.kind == 7 && !it.answered } != false)
                pushMsg(7, "⚔️", "Roce entre ${pa.name} y ${pb.name}", "Compiten por el mismo puesto y el ambiente en el vestuario se calienta. ¿Qué haces?", r.id, listOf("Reunirlos y mediar", "Que compitan: el mejor juega", "Ignorarlo"))
        }
    }

    private fun answerRivalry(m: InboxMsg, choice: Int): String {
        val b = bondsF?.firstOrNull { it.id == m.playerId && !it.broken } ?: return "Ya se habían arreglado solos."
        val pa = userClub.players.firstOrNull { it.id == b.a }; val pb = userClub.players.firstOrNull { it.id == b.b }
        if (pa == null || pb == null) return "Uno de los dos ya no está en el club."
        fun mood(d: Int) { pa.mood = (pa.mood + d).coerceIn(-50, 30); pb.mood = (pb.mood + d).coerceIn(-50, 30) }
        return when (choice) {
            0 -> if (rnd.nextDouble() < 0.6 + leadership(captain() ?: pa) / 400.0) { b.kind = 1; mood(4); "Hablaron, se dieron la mano y ahora se llevan bien. ¡Rivalidad convertida en amistad!" } else { mood(-2); "La charla no funcionó: siguen enfrentados." }
            1 -> { pa.xp += 6; pb.xp += 6; mood(-1); "Ambos se motivan para ganarse el puesto (+XP), aunque la tensión sigue." }
            else -> { mood(-4); "Ignoraste el problema: los dos están más enojados (moral −4)." }
        }
    }

    fun retiredStars(): List<RetiredStar> = starsF ?: emptyList()
    fun retiredNumbers(): Set<Int> = starsF?.filter { it.jerseyRetired }?.map { it.number }?.toSet() ?: emptySet()
    fun ambassadors(): List<RetiredStar> = starsF?.filter { it.ambassador } ?: emptyList()
    fun ambassadorWeekly(): Int = (ambassadors().size * 18 * Economy.scale[userClub.tier - 1]).toInt()

    private fun answerStar(m: InboxMsg, choice: Int): String {
        val s = starsF?.firstOrNull { it.id == m.playerId } ?: return "Hecho."
        return when (choice) {
            0 -> {
                s.jerseyRetired = true
                userClub.players.filter { it.number == s.number }.forEach { it.number = 0 }
                ensureNumbers(userClub)
                hypeDev = (hypeDev + 4).coerceIn(-50, 50)
                pushPress("👕", "El ${s.number} de ${s.name} ya no se usará más", "El club retira la camiseta de ${s.name}. La emoción desborda la grada.")
                "La camiseta ${s.number} queda retirada para siempre en honor a ${s.name}."
            }
            1 -> if (ambassadors().size >= 3) "Ya tienes 3 embajadores." else {
                s.ambassador = true; hypeDev = (hypeDev + 2).coerceIn(-50, 50)
                "${s.name} será embajador del club: trae ${money(ambassadorWeekly().toLong() / ambassadors().size)} por semana en eventos y patrocinios."
            }
            else -> "Se queda en un homenaje sencillo."
        }
    }

    fun debugRetireForTest(p: Player) { retireTribute(p, ArrayList()) }

    // ------------------------------------------------------------------ tu leyenda: un crack creado por ti dentro de tu club
    private var heroIdF = 0            // id + 1 (0 = sin leyenda)
    var heroFocus = 0; private set     // 0 equilibrado, 1 entrenamiento, 2 imagen
    var heroFame = 0; private set
    var heroLoyal = 0; private set
    var heroRetired = false; private set
    var heroName = ""; private set
    private var heroSeasonsF: ArrayList<IntArray>? = null

    fun heroActive(): Boolean = heroIdF != 0
    fun hero(): Player? {
        if (heroIdF == 0) return null
        val id = heroIdF - 1
        userClub.players.firstOrNull { it.id == id }?.let { return it }
        academy().firstOrNull { it.id == id }?.let { return it }
        for (c in clubs) c.players.firstOrNull { it.id == id }?.let { return it }
        return freeAgents.firstOrNull { it.id == id }
    }
    fun heroSeasons(): List<IntArray> = heroSeasonsF ?: emptyList()
    fun heroMul(p: Player): Double = if (heroIdF != 0 && p.id == heroIdF - 1) 1.2 + (if (heroFocus == 1) 0.25 else 0.0) else 1.0
    fun heroClubName(): String { val h = hero() ?: return "—"; return if (h.clubId in clubs.indices) clubs[h.clubId].name else if (academy().any { it.id == h.id }) "${userClub.name} (cantera)" else "Sin club" }
    fun heroAwards(): Int = awardHistory().sumOf { s -> s.entries.count { it.pid == heroIdF - 1 && heroIdF != 0 } }
    fun heroTotals(): IntArray { val s = heroSeasons(); return intArrayOf(s.sumOf { it[3] }, s.sumOf { it[4] }, s.sumOf { it[5] }) }
    fun heroLegacy(): Int { val t = heroTotals(); return t[1] * 2 + t[2] + t[0] / 5 + heroFame / 2 + heroAwards() * 40 + heroLoyal * 10 }
    fun heroLegacyTitle(): String { val l = heroLegacy(); return when { l >= 600 -> "Mito eterno"; l >= 350 -> "Leyenda"; l >= 180 -> "Ídolo"; l >= 80 -> "Estrella"; else -> "Promesa" } }
    fun heroWeekly(): Int { val h = hero() ?: return 0; if (h.clubId != userClubId) return 0; return (heroFame * 0.4 * (if (heroFocus == 2) 1.5 else 1.0) * Economy.scale[userClub.tier - 1]).toInt() }

    fun createHero(name: String, pos: Pos): OfferResult {
        if (heroIdF != 0) return OfferResult(false, "Ya tienes una leyenda en marcha.")
        val nm = name.trim().take(24)
        if (nm.length < 3) return OfferResult(false, "Ponle un nombre de al menos 3 letras.")
        if (academyF == null) seedAcademy()
        if (acad().size >= academyCap()) return OfferResult(false, "La cantera está llena. Libera o asciende a alguien primero.")
        val pot = 90 + rnd.nextInt(0, 7)
        val p = Player(nextPlayerId++, nm, 16, pos, 44 + rnd.nextInt(0, 6), pot, 0, 3, -2)
        p.nat = country; p.youth = true; p.wage = Economy.wageFor(p)
        acad().add(p)
        heroIdF = p.id + 1; heroName = nm; heroFocus = 0; heroFame = 5; heroLoyal = 0; heroRetired = false
        heroSeasonsF = ArrayList()
        pushPress("🌟", "Nace una promesa: $nm", "La cantera de ${userClub.name} presenta a $nm (16 años, ${pos.label}). Dicen que puede ser el mejor de su generación.")
        log("Tu leyenda: $nm entra en la cantera")
        return OfferResult(true, "$nm (16 años) entra en tu cantera. Cuídalo: su potencial es enorme.")
    }

    fun setHeroFocus(f: Int): OfferResult { if (heroIdF == 0) return OfferResult(false, "No tienes leyenda."); heroFocus = f.coerceIn(0, 2); return OfferResult(true, "Enfoque cambiado.") }

    private fun heroRecord(notes: MutableList<String>) {
        val h = hero() ?: return
        val s = heroSeasonsF ?: ArrayList<IntArray>().also { heroSeasonsF = it }
        s.add(intArrayOf(season, h.age, h.ovr, h.apps, h.goals, h.assists, h.clubId))
        val gain = (h.goals * 2 + h.assists + max(0, h.ovr - Economy.tierMean[userClub.tier - 1].toInt()) / 2) * (if (heroFocus == 2) 2 else 1)
        heroFame = (heroFame + gain + 2).coerceIn(0, 300)
        notes.add("🌟 ${h.name}: ${h.apps} partidos, ${h.goals} goles, ${h.assists} asistencias · media ${h.ovr}/${h.pot} · fama $heroFame")
        // eventos de carrera (solo si está en tu club)
        if (h.clubId == userClubId && h.age >= 18) {
            if (h.ovr >= Economy.tierMean[userClub.tier - 1].toInt() + 8 && rnd.nextDouble() < 0.6)
                pushMsg(8, "🌟", "${h.name} tiene una oferta de un gigante", "Un club enorme quiere llevarse a tu leyenda. ¿Qué haces?", h.id, listOf("Pedirle que se quede (proyecto deportivo)", "Subirle el sueldo 30% por lealtad", "Dejarlo marchar (traspaso millonario)"))
            else if (rnd.nextDouble() < 0.5)
                pushMsg(9, "🎙", "Presión mediática sobre ${h.name}", "Todos hablan de él. ¿Lo proteges o aprovechas su imagen?", h.id, listOf("Protegerlo de la prensa", "Aprovechar su imagen (patrocinios y entrevistas)"))
        }
    }

    private fun answerHeroOffer(m: InboxMsg, choice: Int): String {
        val h = hero() ?: return "Tu leyenda ya no está."
        if (h.clubId != userClubId) return "Ya no está en tu club."
        return when (choice) {
            0 -> { heroLoyal++; h.mood = (h.mood + 3).coerceIn(-50, 30); hypeDev = (hypeDev + 3).coerceIn(-50, 50); "${h.name} se queda: \"Aquí construyo mi historia\". La afición lo adora (+lealtad)." }
            1 -> { h.wage = (h.wage * 1.3).toInt(); heroLoyal++; h.mood = (h.mood + 6).coerceIn(-50, 30); "Sueldo subido a ${money(h.wage)}. ${h.name} firma su lealtad." }
            else -> {
                val fee = (Economy.value(h) * 1.6).toInt()
                userClub.players.remove(h)
                val dest = clubs.filter { !it.isUser && it.tier == 1 }.maxByOrNull { it.reputation } ?: clubs.first { !it.isUser }
                h.clubId = dest.id; h.contract = 4; dest.players.add(h)
                userClub.money += fee
                hypeDev = (hypeDev - 6).coerceIn(-50, 50)
                pushPress("✈️", "${h.name} se marcha a ${dest.name}", "La leyenda deja ${userClub.name} por ${money(fee.toLong())}. Seguirás viendo sus números desde tu panel.")
                "${h.name} se va a ${dest.name} y el club ingresa ${money(fee.toLong())}. Podrás seguir su carrera."
            }
        }
    }

    private fun answerHeroMedia(m: InboxMsg, choice: Int): String {
        val h = hero() ?: return "Tu leyenda ya no está."
        return if (choice == 0) { h.mood = (h.mood + 5).coerceIn(-50, 30); "Lo proteges: ${h.name} rinde tranquilo (+moral)." }
        else { val inc = (heroFame * 12 * Economy.scale[userClub.tier - 1]).toInt(); userClub.money += inc; heroFame = (heroFame + 6).coerceAtMost(300); h.mood = (h.mood - 2).coerceIn(-50, 30); "Entrevistas y anuncios: ingresas ${money(inc.toLong())} y sube su fama, aunque está algo cansado." }
    }

    private fun heroRetire(p: Player, notes: MutableList<String>) {
        heroRetired = true
        notes.add("🌟 ¡${p.name}, tu leyenda, se retira a los ${p.age}! Legado: ${heroLegacyTitle()} (${heroLegacy()} puntos).")
        pushPress("🌟", "Se retira ${p.name}", "Fin de una era: tu leyenda cuelga las botas como «${heroLegacyTitle()}».")
        if (p.clubId == userClubId) {
            val sl = starsF ?: ArrayList<RetiredStar>().also { starsF = it }
            val st = RetiredStar(sl.size + 1, p.name, p.number, Spots.primary(p).label, p.ovr, season)
            st.jerseyRetired = p.number > 0; st.ambassador = true
            sl.add(st)
            hypeDev = (hypeDev + 6).coerceIn(-50, 50)
        }
    }

    fun debugHeroRetireForTest() { hero()?.let { heroRetire(it, ArrayList()); it.age = 99 } }

    private fun retireTribute(p: Player, notes: MutableList<String>) {
        if (p.ovr < 62 && p.caps == 0 && p.age < 37) return
        val uc = userClub
        val gate = (uc.capacity * 0.6 * uc.ticketPrice * 1.5).toInt()
        uc.money += gate; uc.seasonGate += gate
        hypeDev = (hypeDev + 3).coerceIn(-50, 50)
        val l = legendsF ?: ArrayList<String>().also { legendsF = it }
        l.add(0, "${p.name} · ${Spots.primary(p).label} · media ${p.ovr} · se retiró a los ${p.age} (T$season)")
        notes.add("🎖 Homenaje a ${p.name}: partido de despedida con taquilla de ${money(gate.toLong())}.")
        pushPress("🎖", "Adiós a una leyenda: ${p.name}", "La afición llena el estadio para despedir a ${p.name} (${p.age} años). Su nombre entra en el salón de leyendas del club.")
        val sl = starsF ?: ArrayList<RetiredStar>().also { starsF = it }
        val star = RetiredStar(sl.size + 1, p.name, p.number, Spots.primary(p).label, p.ovr, season)
        sl.add(star)
        if (p.number > 0 && p.ovr >= 70) pushMsg(6, "🎖", "Homenaje a ${p.name}", "${p.name} (dorsal ${p.number}) cuelga las botas. ¿Cómo lo despide el club?", star.id, listOf("Retirar su camiseta (${p.number})", "Nombrarlo embajador del club", "Solo el homenaje"))
    }

    // ------------------------------------------------------------------ favoritos, ojeadores, dorsales

    private var favsF: HashSet<Int>? = null
    private var scoutedF: HashSet<Int>? = null
    private var finds: ArrayList<Int>? = null
    var lastScoutDay = 0L
        private set

    private fun favSet(): HashSet<Int> { var s = favsF; if (s == null) { s = HashSet(); favsF = s }; return s }
    private fun scoutedSet(): HashSet<Int> { var s = scoutedF; if (s == null) { s = HashSet(); scoutedF = s }; return s }

    fun isFav(id: Int) = id in favSet()
    fun toggleFav(id: Int) { val s = favSet(); if (!s.remove(id)) s.add(id) }
    fun favoritePlayers(): List<Player> = favSet().mapNotNull { findPlayer(it) }.sortedByDescending { it.ovr }
    fun isScouted(p: Player) = p.clubId == userClubId || p.id in scoutedSet()
    fun scoutCost(): Int = (3000 * Economy.scale[userClub.tier - 1] * (1.0 - 0.08 * skillLevel(0))).toInt()
    fun recentFinds(): List<Player> = (finds ?: ArrayList<Int>()).mapNotNull { findPlayer(it) }
    fun scoutedCount() = scoutedSet().size

    fun scout(playerId: Int): OfferResult {
        val p = findPlayer(playerId) ?: return OfferResult(false, "Jugador no encontrado")
        if (isScouted(p)) return OfferResult(true, "Ya conoces su potencial real: ${p.pot}")
        val cost = scoutCost()
        if (userClub.money - blockedMoney() < cost) return OfferResult(false, "No tienes fondos (${money(cost)}).")
        userClub.money -= cost
        scoutedSet().add(p.id)
        return OfferResult(true, "Informe listo: potencial real de ${p.name} = ${p.pot}")
    }

    /** Ojeo masivo: revela el potencial real de varios jugadores a la vez (a mitad de precio cada uno). */
    fun scoutManyCost(ids: List<Int>): Int =
        (scoutCost() * 0.5 * ids.distinct().take(30).mapNotNull { findPlayer(it) }.count { !isScouted(it) }).toInt()

    fun scoutMany(ids: List<Int>): OfferResult {
        val ps = ids.distinct().take(30).mapNotNull { findPlayer(it) }.filter { !isScouted(it) }
        if (ps.isEmpty()) return OfferResult(true, "Ya conoces el potencial de todos.")
        val cost = (scoutCost() * 0.5 * ps.size).toInt()
        if (userClub.money - blockedMoney() < cost) return OfferResult(false, "No tienes fondos (${money(cost)}).")
        userClub.money -= cost
        for (p in ps) scoutedSet().add(p.id)
        return OfferResult(true, "Informe listo: potencial real de ${ps.size} jugadores (${money(cost)}).")
    }

    /** Ojeo gratuito diario: descubre jóvenes con potencial. */
    fun dailyScout(day: Long): OfferResult {
        if (lastScoutDay == day) return OfferResult(false, "Tus ojeadores ya trabajaron hoy. Vuelve mañana.")
        val n = 1 + userClub.scoutLevel
        val pool = clubs.filter { !it.isUser }.flatMap { it.players }
            .filter { it.age <= 23 && it.pot >= 60 && it.id !in scoutedSet() }
        if (pool.isEmpty()) return OfferResult(false, "No hay nuevos talentos por descubrir.")
        val w = DoubleArray(pool.size) { Math.pow(1.0 + (pool[it].pot - 55).coerceAtLeast(1), 1.5) }
        val found = ArrayList<Player>()
        val left = pool.toMutableList(); val lw = w.toMutableList()
        repeat(minOf(n, left.size)) {
            var x = rnd.nextDouble() * lw.sum()
            var i = 0
            while (i < lw.size - 1) { x -= lw[i]; if (x <= 0) break; i++ }
            found.add(left.removeAt(i)); lw.removeAt(i)
        }
        lastScoutDay = day
        finds = ArrayList(found.map { it.id })
        for (p in found) { scoutedSet().add(p.id); favSet().add(p.id) }
        return OfferResult(true, "Tus ojeadores descubrieron ${found.size} talento(s) y los añadieron a Favoritos.")
    }

    fun ensureNumbers(c: Club) {
        val used = HashSet<Int>()
        if (c.isUser) used.addAll(retiredNumbers())
        for (p in c.players) if (p.number > 0 && !used.add(p.number)) p.number = 0
        val pref = mapOf(Pos.GK to listOf(1, 13, 25, 12), Pos.DEF to listOf(2, 3, 4, 5, 15, 16, 22, 23), Pos.MID to listOf(6, 8, 10, 14, 18, 20, 21), Pos.FWD to listOf(7, 9, 11, 17, 19, 24))
        for (p in c.players.sortedByDescending { it.ovr }) if (p.number == 0) {
            var n = pref[p.pos]!!.firstOrNull { it !in used } ?: 0
            if (n == 0) { n = 26; while (n in used) n++ }
            p.number = n; used.add(n)
        }
    }

    fun setNumber(playerId: Int, n: Int): OfferResult {
        val c = userClub
        val p = c.players.firstOrNull { it.id == playerId } ?: return OfferResult(false, "Jugador no encontrado")
        if (n !in 1..99) return OfferResult(false, "El dorsal debe estar entre 1 y 99.")
        if (n in retiredNumbers()) return OfferResult(false, "El ${n} está retirado en honor a una leyenda del club.")
        ensureNumbers(c)
        val other = c.players.firstOrNull { it.number == n && it.id != p.id }
        if (other != null) other.number = p.number
        p.number = n
        return OfferResult(true, "${p.name} lleva el ${n}" + (if (other != null) " (${other.name} pasa al ${other.number})" else ""))
    }

    // ------------------------------------------------------------------ misiones, racha y cofre

    var curDay = 0L
        private set
    private var missionDay = 0L
    private var weekStartDay = 0L
    private var dTrain = 0
    private var dTactic = 0
    private var dBid = 0
    private var wWins = 0
    private var wTrain = 0
    private var wSign = 0
    private var dClaimed = 0
    private var wClaimed = 0
    private var claimedToday = 0
    private var chestDay = 0L
    var loginStreak = 0
        private set
    var lastLoginDay = 0L
        private set

    /** La app avisa el día local actual: reinicia misiones diarias/semanales cuando cambia. */
    fun touchDay(day: Long) {
        if (day == curDay) return
        curDay = day
        if (missionDay != day) { missionDay = day; dTrain = 0; dTactic = 0; dBid = 0; dClaimed = 0; claimedToday = 0 }
        if (weekStartDay == 0L || day - weekStartDay >= 7) { weekStartDay = day; wWins = 0; wTrain = 0; wSign = 0; wClaimed = 0 }
    }

    fun weekDaysLeft(): Int = (7 - (curDay - weekStartDay)).toInt().coerceIn(0, 7)

    private fun rewardBase(weekly: Boolean): Int = ((if (weekly) 4000 else 1500) * Economy.scale[userClub.tier - 1]).toInt()

    fun missions(): List<Mission> {
        val d = rewardBase(false); val w = rewardBase(true)
        return listOf(
            Mission(0, "Completa el entrenamiento de hoy", dTrain, 1, d, dClaimed and 1 != 0, false),
            Mission(1, "Ajusta la táctica al próximo rival", dTactic, 1, d, dClaimed and 2 != 0, false),
            Mission(2, "Puja por un jugador o ficha a uno", dBid, 1, d * 2, dClaimed and 4 != 0, false),
            Mission(3, "Gana 3 partidos esta semana", wWins, 3, w, wClaimed and 1 != 0, true),
            Mission(4, "Entrena 5 días esta semana", wTrain, 5, w, wClaimed and 2 != 0, true),
            Mission(5, "Ficha a 2 jugadores esta semana", wSign, 2, w, wClaimed and 4 != 0, true)
        )
    }

    fun claimMission(id: Int): OfferResult {
        val m = missions().firstOrNull { it.id == id } ?: return OfferResult(false, "Misión no encontrada")
        if (m.claimed) return OfferResult(false, "Ya reclamaste esta misión.")
        if (!m.done) return OfferResult(false, "Aún no la completas.")
        if (m.weekly) wClaimed = wClaimed or (1 shl (id - 3)) else dClaimed = dClaimed or (1 shl id)
        claimedToday++
        userClub.money += m.reward
        return OfferResult(true, "Misión cumplida: +${money(m.reward)}")
    }

    fun chestProgress(): Int = claimedToday.coerceAtMost(3)
    fun chestOpened(): Boolean = chestDay == curDay && curDay != 0L
    fun canOpenChest(): Boolean = chestProgress() >= 3 && !chestOpened()

    fun openChest(): OfferResult {
        if (!canOpenChest()) return OfferResult(false, "Reclama 3 misiones hoy para abrir el cofre.")
        chestDay = curDay
        val r = (rewardBase(false) * (3 + rnd.nextInt(0, 6))).coerceAtLeast(1)
        userClub.money += r
        return OfferResult(true, "¡Cofre abierto! +${money(r)}")
    }

    val dailyMultipliers: DoubleArray get() = DAILY_MULT

    fun dailyClaimable(day: Long): Boolean = lastLoginDay != day
    fun streakAfterClaim(day: Long): Int = if (lastLoginDay == day) loginStreak else if (lastLoginDay == day - 1) loginStreak + 1 else 1
    fun dailyReward(streak: Int): Int = (rewardBase(false) * dailyMultipliers[(streak - 1).coerceAtLeast(0) % 7]).toInt()

    fun claimDaily(day: Long): OfferResult {
        if (lastLoginDay == day) return OfferResult(false, "Ya reclamaste el premio de hoy.")
        loginStreak = streakAfterClaim(day)
        lastLoginDay = day
        betTick(day)
        val r = dailyReward(loginStreak)
        userClub.money += r
        return OfferResult(true, "Racha de $loginStreak día(s): +${money(r)}")
    }

    // ------------------------------------------------------------------ regalos desde la consola

    private var giftsF: HashSet<String>? = null

    /**
     * Aplica los regalos de dinero activos que apuntan a todos o a este código de jugador.
     * Cada regalo se cobra una sola vez por partida (se guarda el id).
     */
    private var giftWarnF: HashSet<String>? = null

    fun claimGifts(events: List<GameEvent>, code: String, now: Long): List<String> {
        if (!careerStarted || fired) return emptyList()
        var set = giftsF
        if (set == null) { set = HashSet(); giftsF = set }
        val out = ArrayList<String>()
        for (e in events) {
            if (e.type == Events.GIFT_PLAYER && e.activeAt(now) && e.id !in set &&
                (e.target.isEmpty() || e.target.equals(code, ignoreCase = true))) {
                val uc = userClub
                if (uc.players.size >= 30) {
                    var w = giftWarnF; if (w == null) { w = HashSet(); giftWarnF = w }
                    if (w.add(e.id)) out.add("🎁 Te regalan a ${e.pname.ifBlank { "un jugador especial" }}, pero tu plantilla está llena: libera un hueco y se unirá solo.")
                    continue
                }
                val spot = Spot.values().firstOrNull { it.name.equals(e.pos.trim(), true) }
                val pos = spot?.line ?: Pos.values().firstOrNull { it.name.equals(e.pos, true) || it.label.equals(e.pos, true) } ?: Pos.MID
                val ovr = e.ovr.coerceIn(20, 99)
                val pot = e.pot.coerceIn(ovr, 99)
                val nat = if (Countries.get(e.nat) != null) e.nat else country
                val nm = e.pname.trim().take(24).ifBlank { genName(nat) }
                val p = Player(nextPlayerId++, nm, e.age.coerceIn(15, 42), pos, ovr, pot, 0, 3, uc.id)
                p.nat = nat
                if (spot != null) p.spotPref = spot.ordinal + 1
                p.wage = Economy.wageFor(p)
                uc.players.add(p)
                set.add(e.id)
                val msg = "🎁 ¡Jugador especial! ${p.name} (${Spots.primary(p).label}, media ${p.ovr}, pot ${p.pot}, ${p.age} años) se une a tu club."
                log(msg); out.add(msg)
                continue
            }
            if (e.type != Events.GIFT || !e.activeAt(now) || e.id in set) continue
            if (e.target.isNotEmpty() && !e.target.equals(code, ignoreCase = true)) continue
            val amt = e.amount.coerceIn(1L, Events.MAX_GIFT)
            userClub.money += amt
            set.add(e.id)
            val msg = "🎁 Regalo recibido: +${money(amt)}" + (if (e.title.isNotBlank()) " · ${e.title}" else "")
            log(msg)
            out.add(msg)
        }
        return out
    }

    // ------------------------------------------------------------------ historial de fichajes y equipación

    private var transferLogF: ArrayList<String>? = null
    private fun transferLogList(): ArrayList<String> { var l = transferLogF; if (l == null) { l = ArrayList(); transferLogF = l }; return l }
    fun transferHistory(): List<String> = transferLogF ?: emptyList()

    fun setKit(pattern: Int, c1: Int, c2: Int) {
        val c = userClub
        c.kitPattern = pattern.coerceIn(0, Kits.patterns.size - 1)
        c.kitC1 = c1.coerceIn(1, Kits.colors.size)
        c.kitC2 = if (c2 == c1) (c2 % Kits.colors.size) + 1 else c2.coerceIn(1, Kits.colors.size)
    }

    fun renameClub(name: String): OfferResult {
        val n = name.trim().take(26)
        if (n.length < 3) return OfferResult(false, "El nombre es muy corto.")
        if (clubs.any { it !== userClub && it.name.equals(n, true) }) return OfferResult(false, "Ya existe un club con ese nombre.")
        userClub.name = n
        return OfferResult(true, "Tu club ahora se llama $n")
    }

    // ------------------------------------------------------------------ ruleta, pronóstico y apuesta de racha

    var lastSpinDay = 0L
        private set
    /** Índice del último giro + 1 (0 = ninguno); así las partidas viejas quedan en "ninguno". */
    private var lastSpinIdx1 = 0
    val lastSpinIndex: Int get() = lastSpinIdx1 - 1
    // OJO: no guardar arrays como campos de instancia: las partidas viejas los cargan como null.
    val rouletteMultipliers: IntArray get() = ROULETTE_MULT

    fun canSpin(day: Long) = lastSpinDay != day

    fun spinRoulette(day: Long): OfferResult {
        if (lastSpinDay == day) return OfferResult(false, "Ya giraste la ruleta hoy.")
        val i = weighted(ROULETTE_W)
        lastSpinDay = day; lastSpinIdx1 = i + 1
        val r = rewardBase(false) * ROULETTE_MULT[i]
        userClub.money += r
        return OfferResult(true, "🎡 La ruleta cayó en ×${ROULETTE_MULT[i]}: +${money(r)}")
    }

    private var fcKey = 0
    private var fcPicks: IntArray? = null
    private var fcResolved = false
    private var fcCorrect = 0
    private var fcClaimed = false

    /** Partidos de la próxima jornada de tu liga (si la próxima fecha es de liga). */
    fun forecastFixtures(): List<Fixture> {
        if (!careerStarted || slotIndex >= calendar.size) return emptyList()
        val s = calendar[slotIndex]
        if (s.isCup) return emptyList()
        return fixtures[userClub.tier]!![s.round].filter { it.home != userClubId && it.away != userClubId }
    }

    fun forecastKey() = season * 100 + slotIndex + 1
    fun forecastSaved(): IntArray? = if (fcKey == forecastKey() && !fcResolved) fcPicks else null
    fun forecastPendingClaim(): Boolean = fcResolved && !fcClaimed && fcKey != 0
    fun forecastCorrect(): Int = fcCorrect
    fun forecastTotal(): Int = fcPicks?.size ?: 0
    fun forecastReward(correct: Int, total: Int): Int {
        val b = rewardBase(false)
        return when { total > 0 && correct == total -> b * 8; correct >= total - 1 && total >= 4 -> b * 3; correct >= 3 -> b; else -> 0 }
    }

    fun setForecast(picks: IntArray): OfferResult {
        val fx = forecastFixtures()
        if (fx.isEmpty()) return OfferResult(false, "Hoy no hay jornada de liga para pronosticar.")
        if (picks.size != fx.size || picks.any { it !in 0..2 }) return OfferResult(false, "Elige un resultado para cada partido.")
        if (fcResolved && !fcClaimed && fcKey != forecastKey()) return OfferResult(false, "Reclama primero tu premio anterior.")
        fcKey = forecastKey(); fcPicks = picks.copyOf(); fcResolved = false; fcClaimed = false; fcCorrect = 0
        return OfferResult(true, "Pronóstico guardado. Se resuelve cuando se juegue la jornada.")
    }

    private fun resolveForecast(slotRound: Int) {
        val picks = fcPicks ?: return
        if (fcKey != forecastKey() || fcResolved) return
        val fx = fixtures[userClub.tier]!![slotRound].filter { it.home != userClubId && it.away != userClubId }
        if (fx.size != picks.size) return
        var ok = 0
        for (i in fx.indices) {
            val f = fx[i]
            val r = if (f.homeGoals > f.awayGoals) 0 else if (f.homeGoals == f.awayGoals) 1 else 2
            if (r == picks[i]) ok++
        }
        fcCorrect = ok; fcResolved = true; fcClaimed = false
        log("🔮 Pronóstico: acertaste $ok de ${fx.size}")
    }

    fun claimForecast(): OfferResult {
        if (!forecastPendingClaim()) return OfferResult(false, "No hay premio por reclamar.")
        val total = fcPicks?.size ?: 0
        val r = forecastReward(fcCorrect, total)
        fcClaimed = true
        if (r > 0) userClub.money += r
        return OfferResult(true, if (r > 0) "🔮 Acertaste $fcCorrect de $total: +${money(r)}" else "Acertaste $fcCorrect de $total. Sin premio esta vez.")
    }

    private var betAmount = 0
    private var betDays = 0
    private var betLastDay = 0L
    var betLost = false
        private set

    fun betActive() = betAmount > 0
    fun betProgress() = betDays
    fun betPayout() = betAmount * 2
    fun betStake() = betAmount
    fun betOptions(): List<Int> = listOf(1, 3, 8).map { rewardBase(false) * it }

    fun placeStreakBet(day: Long, amount: Int): OfferResult {
        if (betAmount > 0) return OfferResult(false, "Ya tienes una apuesta en curso.")
        if (lastLoginDay != day) return OfferResult(false, "Primero reclama tu premio diario de hoy.")
        if (userClub.money < amount) return OfferResult(false, "No tienes fondos.")
        userClub.money -= amount
        betAmount = amount; betDays = 0; betLastDay = day; betLost = false
        return OfferResult(true, "Apuesta de ${money(amount)}: entra 7 días seguidos y cobra ${money(amount * 2)}.")
    }

    /** Se llama al reclamar el premio diario: avanza o pierde la apuesta. */
    private fun betTick(day: Long) {
        if (betAmount <= 0 || day == betLastDay) return
        if (day == betLastDay + 1) {
            betDays++; betLastDay = day
            if (betDays >= 7) {
                val p = betAmount * 2
                userClub.money += p
                log("🎯 ¡Ganaste la apuesta de racha! +${money(p)}")
                betAmount = 0; betDays = 0
            }
        } else {
            log("🎯 Perdiste la apuesta de racha: faltaste un día.")
            betAmount = 0; betDays = 0; betLost = true
        }
    }

    // ------------------------------------------------------------------ cuerpo técnico

    val staffRoles: List<String> get() = STAFF_ROLES
    val staffEffects: List<String> get() = STAFF_EFFECTS
    fun staffMax() = 5
    fun staffLevel(role: Int): Int = when (role) { 0 -> userClub.staffCoach; 1 -> userClub.staffPhysio; 2 -> userClub.staffAnalyst; else -> userClub.staffYouth }
    fun staffWages(c: Club): Int = ((c.staffCoach + c.staffPhysio + c.staffAnalyst + c.staffYouth) * 180 * Economy.scale[c.tier - 1]).toInt()
    fun staffCost(role: Int): Int { val n = staffLevel(role) + 1; return (9000 * Economy.scale[userClub.tier - 1] * n * n).toInt() }

    fun upgradeStaff(role: Int): OfferResult {
        val c = userClub
        if (role !in 0..3) return OfferResult(false, "Rol inválido")
        if (staffLevel(role) >= staffMax()) return OfferResult(false, "Ya es nivel máximo.")
        val cost = staffCost(role)
        if (c.money < cost) return OfferResult(false, "No tienes fondos (${money(cost)}).")
        c.money -= cost
        when (role) { 0 -> c.staffCoach++; 1 -> c.staffPhysio++; 2 -> c.staffAnalyst++; else -> c.staffYouth++ }
        return OfferResult(true, "${staffRoles[role]} sube a nivel ${staffLevel(role)}")
    }

    // ------------------------------------------------------------------ patrocinadores extra

    val extraSlotNames: List<String> get() = SLOT_NAMES
    private var userPlayedF = false
    private var extraOffersF: ArrayList<Sponsor>? = null
    private var extraOffersSlotF = 0
    fun extraOffers(): List<Sponsor> = extraOffersF ?: emptyList()
    fun extraOffersSlot(): Int = extraOffersSlotF
    fun sponsorOf(slot: Int): Sponsor? = when (slot) { 0 -> userClub.sponsor; 1 -> userClub.sponsor2; else -> userClub.sponsor3 }
    /** Reputación mínima para abrir el hueco: mangas 30, estadio 45. */
    fun slotRep(slot: Int) = if (slot == 1) 30 else 45
    fun slotUnlocked(slot: Int) = slot == 0 || userClub.reputation >= slotRep(slot)

    fun requestExtraOffers(slot: Int): OfferResult {
        if (slot !in 1..2) return OfferResult(false, "Hueco inválido")
        if (!slotUnlocked(slot)) return OfferResult(false, "Necesitas prestigio ${slotRep(slot)} (tienes ${userClub.reputation}).")
        if (sponsorOf(slot) != null) return OfferResult(false, "Ese hueco ya está ocupado.")
        val c = userClub
        val k = if (slot == 1) 0.45 else 0.35
        val base = Economy.sponsorBase[c.tier - 1] * (0.7 + c.reputation / 125.0) * k * USER_SPONSOR_MULT
        if (c.sponsor?.exclusive == true) return OfferResult(false, "${c.sponsor!!.name} tiene la exclusividad total: no puedes firmar otros patrocinadores.")
        extraOffersF = ArrayList(userSponsorOffers(pickBrands(c, 3), base, 0.5, 0.2))
        extraOffersSlotF = slot
        return OfferResult(true, "Tienes 3 ofertas para ${extraSlotNames[slot]}.")
    }

    fun chooseExtraSponsor(index: Int): OfferResult {
        val offers = extraOffers()
        if (offers.isEmpty()) return OfferResult(false, "No hay ofertas.")
        val slot = extraOffersSlotF
        if (sponsorOf(slot) != null) return OfferResult(false, "Ese hueco ya está ocupado.")
        val s = offers[index.coerceIn(0, offers.size - 1)]
        if (slot == 1) userClub.sponsor2 = s else userClub.sponsor3 = s
        extraOffersF = ArrayList()
        return OfferResult(true, "Firmaste con ${s.name} (${extraSlotNames[slot]})")
    }

    // ------------------------------------------------------------------ alertas de mercado

    private var alertsF: ArrayList<MarketAlert>? = null
    private var nextAlertId = 0
    fun alerts(): List<MarketAlert> = alertsF ?: emptyList()
    fun addAlert(pos: Int, minOvr: Int, maxAge: Int): OfferResult {
        val l = alertsF ?: ArrayList<MarketAlert>().also { alertsF = it }
        if (l.size >= 5) return OfferResult(false, "Máximo 5 alertas.")
        l.add(MarketAlert(++nextAlertId, pos, minOvr, maxAge))
        return OfferResult(true, "Alerta creada. Te avisaré en las noticias cuando salga un jugador así en subasta.")
    }
    fun removeAlert(id: Int) { alertsF?.removeAll { it.id == id } }

    /** Jugadores que cumplen alguna alerta: subastas activas y agentes libres. */
    fun alertMatches(now: Long): List<Pair<Player, Auction?>> {
        val al = alerts(); if (al.isEmpty()) return emptyList()
        val out = ArrayList<Pair<Player, Auction?>>()
        for (a in auctions) { if (a.endsAt <= now) continue; val p = auctionPlayer(a) ?: continue; if (al.any { it.matches(p) }) out.add(p to a) }
        for (p in freeAgents) if (al.any { it.matches(p) }) out.add(p to null)
        return out
    }

    // ------------------------------------------------------------------ negocio del estadio: VIP, tienda, gastronomía

    val commercialNames: List<String> get() = COMM_NAMES
    val commercialInfo: List<String> get() = COMM_INFO
    fun commercialMax() = 5
    fun commercialLevel(kind: Int, c: Club = userClub) = when (kind) { 0 -> c.vipLevel; 1 -> c.shopLevel; else -> c.foodLevel }
    fun vipSeats(c: Club): Int = if (c.vipLevel == 0) 0 else max(10, (c.capacity * 0.03 * c.vipLevel).toInt())
    fun vipMultOf(c: Club): Int = if (c.vipMult == 0) 5 else c.vipMult
    fun vipPriceOf(c: Club): Int = c.ticketPrice * vipMultOf(c)
    fun setVipMult(m: Int) { userClub.vipMult = m.coerceIn(2, 10) }
    fun vipIncome(c: Club, att: Int): Int {
        val seats = vipSeats(c); if (seats == 0) return 0
        // más caro = menos palcos ocupados (a ×5 es lo normal)
        val priceF = Math.pow(5.0 / vipMultOf(c), 0.9).coerceIn(0.35, 1.5)
        val fill = ((att / max(1.0, c.capacity.toDouble())).coerceIn(0.2, 1.0) * 0.9 * priceF).coerceAtMost(1.0)
        return (seats * vipPriceOf(c) * fill).toInt()
    }
    fun foodIncome(c: Club, att: Int): Int = (att * c.ticketPrice * 0.10 * c.foodLevel).toInt()
    fun passesActive(c: Club): Int = if (c.passSeason == season) c.passHolders else 0
    fun gateIncome(c: Club, att: Int): Int = ((max(0, att - passesActive(c)) * c.ticketPrice + vipIncome(c, att) + foodIncome(c, att)) * (if (c.isUser) 1.0 + 0.03 * skillLevel(5) + 0.025 * zoneLevel(2, c) else 1.0)).toInt()
    fun homeGames(c: Club): Int = max(1, clubs.count { it.tier == c.tier } - 1)
    fun passPrice(c: Club, discount: Int): Int = (c.ticketPrice * homeGames(c) * (1.0 - discount / 100.0)).toInt()
    fun passHoldersFor(c: Club, discount: Int): Int =
        (c.capacity * (0.08 + c.reputation / 400.0) * (1.0 + discount / 40.0)).toInt().coerceIn(0, (c.capacity * 0.6).toInt())
    fun passesSold(c: Club = userClub) = c.passSeason == season
    fun sellPasses(discount: Int): OfferResult {
        val c = userClub
        if (passesSold(c)) return OfferResult(false, "Ya vendiste los abonos de esta temporada.")
        val d = discount.coerceIn(0, 40)
        val n = passHoldersFor(c, d)
        if (n <= 0) return OfferResult(false, "No hay demanda de abonos.")
        val income = n.toLong() * passPrice(c, d)
        c.money += income; c.seasonGate += income.toInt()
        c.passSeason = season; c.passHolders = n; c.passDiscount = d
        return OfferResult(true, "🎟 Vendiste $n abonos: +${money(income)}")
    }
    /** Nombre del estadio: si vendes los derechos al patrocinador del hueco Estadio, lleva su marca. */
    fun stadiumName(c: Club = userClub): String =
        if (c.isUser) (namingF?.let { "${it.brand} Arena" } ?: stadiumNameF ?: c.sponsor?.takeIf { it.exclusive }?.let { "${it.name} Arena" } ?: c.sponsor3?.let { "${it.name} Arena" } ?: "Estadio ${c.name}")
        else (c.sponsor3?.let { "${it.name} Arena" } ?: c.stadium ?: "Estadio ${c.name}")
    fun expectedGate(c: Club = userClub): Int = gateIncome(c, attendance(c))
    fun shopWeekly(c: Club): Int = if (c.shopLevel == 0) 0 else (c.shopLevel * Economy.tv[c.tier - 1] * 0.3 * (0.6 + c.reputation / 100.0) * kitFactor(c)).toInt()
    /** Las camisetas se venden más con una estrella en el once y con buena racha (solo tu club; el resto no cambia). */
    fun kitFactor(c: Club): Double {
        if (!c.isUser) return 1.0
        val star = (kitStar(c)?.ovr ?: 0) - Economy.tierMean[c.tier - 1]
        val form = if (c.form.isEmpty()) 0.5 else c.form.takeLast(5).map { when (it) { 'W' -> 1.0; 'D' -> 0.4; else -> 0.0 } }.average()
        val xi = c.lineup.toSet()
        val imanes = c.players.count { it.id in xi && traitOf(it) == 5 }.coerceAtMost(3) * 0.05
        return (1.0 + star / 80.0 + (form - 0.5) * 0.3 + imanes).coerceIn(0.8, 1.6)
    }
    fun kitStar(c: Club = userClub): Player? = c.players.maxByOrNull { it.ovr * 2 + (if (it.age <= 29) 3 else 0) }
    fun kitsWeekly(c: Club): Int = (shopWeekly(c) / (3.0 * Economy.scale[c.tier - 1].coerceAtLeast(0.2))).toInt().coerceAtLeast(1)
    private var kitsF = 0L

    // ------------------------------------------------------------------ salón de la fama
    private var hofF: ArrayList<HofEntry>? = null
    fun hallOfFame(): List<HofEntry> = (hofF ?: emptyList<HofEntry>()).sortedByDescending { it.score }
    /** Tras cerrar la temporada: registra a las leyendas del club (a partir de su trayectoria guardada). */
    private fun hofUpdate(notes: MutableList<String>) {
        val l = hofF ?: ArrayList<HofEntry>().also { hofF = it }
        val ids = userClub.players.map { it.id }.toHashSet()
        val top = userClub.players.sortedByDescending { it.ovr }.take(5).map { it.id }.toHashSet()
        for (e in l) if (e.id !in ids) e.status = 1
        for (p in userClub.players) {
            var seasons = 0; var goals = 0; var assists = 0; var apps = 0; var best = 0; var first = Int.MAX_VALUE; var peak = p.ovr
            for (ln in playerCareer(p)) {
                val s = ln.split("|"); if (s.size < 7 || s[0] != "S") continue
                seasons++; goals += s[4].toIntOrNull() ?: 0; assists += s[5].toIntOrNull() ?: 0; apps += s[6].toIntOrNull() ?: 0
                best = max(best, s[4].toIntOrNull() ?: 0); peak = max(peak, s[3].toIntOrNull() ?: 0); first = min(first, s[1].toIntOrNull() ?: season)
            }
            val worthy = (seasons >= 3 && (p.id in top || goals >= 20) && (peak >= Economy.tierMean[userClub.tier - 1].toInt() + 10 || goals >= 20 || apps >= 74)) || (peak >= Economy.tierMean[userClub.tier - 1].toInt() + 22 && seasons >= 2) || p.awards >= 2
            val e = l.firstOrNull { it.id == p.id } ?: if (worthy) HofEntry(p.id, p.name, p.pos.label).also { l.add(it); notes.add("🏛 ${p.name} entra al Salón de la fama del club.") } else null
            if (e != null) {
                e.name = p.name; e.peak = max(e.peak, peak); e.goals = goals; e.assists = assists; e.apps = apps; e.seasons = seasons
                e.bestSeasonGoals = max(e.bestSeasonGoals, best); e.first = if (first == Int.MAX_VALUE) season else first; e.last = season; e.status = 0; e.awards = p.awards
            }
        }
    }
    /** Récords del club en frases. */
    fun clubRecords(): List<String> {
        val out = ArrayList<String>()
        out.add("🏆 Títulos: ${userClub.titles} de liga · ${userClub.cups} de copa · ${trophies().size} trofeos en la vitrina")
        val bestFin = history.filter { it.rank > 0 }.minWithOrNull(compareBy<SeasonSummary>({ it.tier }, { it.rank }))
        if (bestFin != null) out.add("📈 Mejor final: ${bestFin.rank}º en ${divName(bestFin.tier)} (temporada ${bestFin.season})")
        out.add("🔥 Mejor racha: $bestWinStreak victorias seguidas")
        if (biggestWin > 0) out.add("💥 Mayor goleada: +$biggestWin goles de diferencia")
        out.add("⚽ $totGoals goles en $totMatches partidos · $totWins victorias")
        val sc = hallOfFame().maxByOrNull { it.bestSeasonGoals }
        if (sc != null && sc.bestSeasonGoals > 0) out.add("🥇 Máximo goleador en una temporada: ${sc.name} (${sc.bestSeasonGoals})")
        val ap = hallOfFame().maxByOrNull { it.apps }
        if (ap != null && ap.apps > 0) out.add("🧱 Más partidos: ${ap.name} (${ap.apps})")
        return out
    }
    fun kitsSold(): Long = kitsF

    // zonas del estadio
    val zoneNames: List<String> get() = ZONE_NAMES
    val zoneInfo: List<String> get() = ZONE_INFO
    fun zoneMax() = 5
    fun zoneLevel(z: Int, c: Club = userClub): Int = c.zones?.getOrNull(z) ?: 0
    fun zoneCost(z: Int): Int {
        val n = zoneLevel(z) + 1
        val base = doubleArrayOf(7000.0, 8000.0, 6000.0, 5000.0)[z]
        return (base * Economy.scale[userClub.tier - 1] * Math.pow(n.toDouble(), 1.5)).toInt()
    }
    fun museumWeekly(c: Club): Int = if (zoneLevel(3, c) == 0) 0 else (zoneLevel(3, c) * Economy.tv[c.tier - 1] * 0.12 * (0.6 + c.reputation / 100.0)).toInt()
    fun zoneUpkeep(c: Club): Int = ((c.zones?.sum() ?: 0) * 20 * Economy.scale[c.tier - 1]).toInt()
    fun upgradeZone(z: Int): OfferResult {
        val c = userClub
        if (z !in 0..3) return OfferResult(false, "Opción inválida")
        if (zoneLevel(z) >= zoneMax()) return OfferResult(false, "Ya está al nivel máximo.")
        val cost = zoneCost(z)
        if (c.money < cost) return OfferResult(false, "No tienes fondos (${money(cost)}).")
        c.money -= cost
        val a = c.zones ?: IntArray(4).also { c.zones = it }
        a[z]++
        log("Estadio: ${zoneNames[z]} sube al nivel ${a[z]}")
        return OfferResult(true, "${zoneNames[z]} sube al nivel ${a[z]}")
    }
    fun commercialUpkeep(c: Club): Int = ((c.vipLevel + c.shopLevel + c.foodLevel) * 25 * Economy.scale[c.tier - 1]).toInt() + zoneUpkeep(c)
    fun commercialCost(kind: Int): Int {
        val n = commercialLevel(kind) + 1
        val base = doubleArrayOf(9000.0, 5000.0, 6000.0)[kind]
        return (base * Economy.scale[userClub.tier - 1] * Math.pow(n.toDouble(), 1.5)).toInt()
    }
    fun upgradeCommercial(kind: Int): OfferResult {
        val c = userClub
        if (kind !in 0..2) return OfferResult(false, "Opción inválida")
        if (commercialLevel(kind) >= commercialMax()) return OfferResult(false, "Ya está al nivel máximo.")
        val cost = commercialCost(kind)
        if (c.money < cost) return OfferResult(false, "No tienes fondos (${money(cost)}).")
        c.money -= cost
        when (kind) { 0 -> c.vipLevel++; 1 -> c.shopLevel++; else -> c.foodLevel++ }
        log("Mejora completada: ${COMM_NAMES[kind]}")
        return OfferResult(true, "${COMM_NAMES[kind]} sube al nivel ${commercialLevel(kind)}")
    }

    // ------------------------------------------------------------------ logros

    var totMatches = 0; private set
    var totWins = 0; private set
    var totGoals = 0; private set
    var signCount = 0; private set
    var saleCount = 0; private set
    var auctionWins = 0; private set
    var trainCount = 0; private set
    var curWinStreak = 0; private set
    var bestWinStreak = 0; private set
    var biggestWin = 0; private set
    private var achUnlocked = 0L
    private var achClaimed = 0L

    class Ach(val id: Int, val icon: String, val title: String, val desc: String, val target: Int, val mult: Int, val value: (Game) -> Int)

    fun achList(): List<Ach> = ACHS
    fun achDone(id: Int) = achUnlocked and (1L shl id) != 0L
    fun achClaimedFlag(id: Int) = achClaimed and (1L shl id) != 0L
    fun achProgress(a: Ach) = min(a.value(this), a.target)
    fun achReward(a: Ach): Int = rewardBase(false) * a.mult
    fun achClaimableCount(): Int = ACHS.count { achDone(it.id) && !achClaimedFlag(it.id) }
    fun achUnlockedCount(): Int = ACHS.count { achDone(it.id) }

    /** Revisa los logros y avisa en las noticias de los nuevos. */
    fun checkAchievements() {
        if (!careerStarted) return
        for (a in ACHS) {
            if (achDone(a.id)) continue
            if (a.value(this) >= a.target) {
                achUnlocked = achUnlocked or (1L shl a.id)
                log("🏅 Logro desbloqueado: ${a.title}. Reclama tu premio en Más > Logros.")
            }
        }
    }

    fun claimAchievement(id: Int): OfferResult {
        val a = ACHS.firstOrNull { it.id == id } ?: return OfferResult(false, "Logro inválido")
        checkAchievements()
        if (!achDone(id)) return OfferResult(false, "Aún no lo has conseguido.")
        if (achClaimedFlag(id)) return OfferResult(false, "Ya reclamaste este premio.")
        achClaimed = achClaimed or (1L shl id)
        val r = achReward(a)
        userClub.money += r
        return OfferResult(true, "🏅 ${a.title}: +${money(r)}")
    }

    fun claimAllAchievements(): OfferResult {
        checkAchievements()
        var total = 0L; var n = 0
        for (a in ACHS) if (achDone(a.id) && !achClaimedFlag(a.id)) { achClaimed = achClaimed or (1L shl a.id); total += achReward(a); n++ }
        if (n == 0) return OfferResult(false, "No hay premios por reclamar.")
        userClub.money += total
        return OfferResult(true, "🏅 $n premios reclamados: +${money(total)}")
    }

    // ------------------------------------------------------------------ torneos especiales

    val tourLevels: List<String> get() = TOUR_LEVELS
    private var tournF: Tournament? = null
    var tourDay = 0L; private set
    var tournTitles = 0; private set
    var loanTotal = 0; private set
    var tournPlayed = 0; private set
    fun tournament(): Tournament? = tournF
    fun tournCanStart(day: Long) = (tournF == null || tournF!!.round >= 3) && tourDay != day

    fun tournFee(level: Int) = (rewardBase(false) * doubleArrayOf(0.4, 1.0, 2.0)[level]).toInt()
    fun tournPrize(level: Int, round: Int): Int {
        val b = rewardBase(false)
        val t = arrayOf(doubleArrayOf(1.2, 3.0, 9.0), doubleArrayOf(2.4, 6.0, 16.0), doubleArrayOf(5.0, 12.0, 35.0))
        return (b * t[level][round]).toInt()
    }
    fun tournRoundName(round: Int) = when (round) { 0 -> "Cuartos de final"; 1 -> "Semifinal"; 2 -> "Final"; else -> "Terminado" }

    fun startTournament(level: Int, day: Long): OfferResult {
        if (!careerStarted || fired) return OfferResult(false, "No hay carrera activa")
        if (level !in 0..2) return OfferResult(false, "Nivel inválido")
        if (!tournCanStart(day)) return OfferResult(false, if (tourDay == day) "Hoy ya jugaste un torneo. Vuelve mañana." else "Termina el torneo actual.")
        val c = userClub
        val fee = tournFee(level)
        if (c.money < fee) return OfferResult(false, "No tienes fondos para la inscripción (${money(fee)}).")
        val lo: Int; val hi: Int
        when (level) {
            0 -> { lo = c.tier; hi = 4 }
            1 -> { lo = max(1, c.tier - 1); hi = c.tier }
            else -> { lo = max(1, c.tier - 2); hi = max(1, c.tier - 1) }
        }
        var pool = clubs.filter { !it.isUser && it.tier in min(lo, hi)..max(lo, hi) }.shuffled(rnd)
        // Bronce: rivales de los más flojos de su zona, para que sea un torneo accesible
        if (level == 0) {
            val mine = teamStrength(c)
            val easy = pool.filter { teamStrength(it) <= mine + 3.0 }
            pool = (if (easy.size >= 7) easy else pool.sortedBy { teamStrength(it) }.take(7)).shuffled(rnd)
        }
        if (pool.size < 7) pool = clubs.filter { !it.isUser }.shuffled(rnd)
        val ids = ArrayList<Int>(); ids.add(userClubId); pool.take(7).forEach { ids.add(it.id) }
        ids.shuffle(rnd)
        c.money -= fee
        val t = Tournament(TOUR_NAMES[rnd.nextInt(TOUR_NAMES.size)] + " " + TOUR_LEVELS[level], level, day, ids)
        t.fee = fee
        tournF = t; tourDay = day
        return OfferResult(true, "Te inscribiste en ${t.name}. ¡Suerte!")
    }

    private fun simAi(a: Int, b: Int): Int {
        val r = Sim.play(sheet(clubs[a]), sheet(clubs[b]), rnd, true)
        return if (r.homeWon) a else b
    }

    /** Juega la siguiente ronda: tu partido con informe completo y el resto del cuadro. */
    fun playTournamentRound(): MatchReport? {
        val t = tournF ?: return null
        if (t.round >= 3 || !t.alive) return null
        val me = userClubId
        val next = ArrayList<Int>()
        var report: MatchReport? = null
        val cur = t.current
        for (i in 0 until cur.size step 2) {
            val a = cur[i]; val b = cur[i + 1]
            if (a == me || b == me) {
                val opp = if (a == me) b else a
                val home = userClub; val away = clubs[opp]
                val hs = sheet(home); val aw = sheet(away)
                val res = Sim.play(hs, aw, rnd, true)
                val byId = HashMap<Int, Player>()
                for (c in listOf(home, away)) for (p in c.players) byId[p.id] = p
                for ((pid, mins) in res.minutes) byId[pid]?.let { p -> if (home.players.contains(p)) p.fitness = max(0, (p.fitness - mins * 0.13).roundToInt()) }
                val names = HashMap<Int, String>(); for (p in byId.values) names[p.id] = p.name
                report = MatchReport(t.name, tournRoundName(t.round), home.name, away.name, true, res, attendance(home), 0, names, home.id, away.id)
                val won = res.homeWon
                t.results.add("${tournRoundName(t.round)}: ${home.name} ${res.homeGoals}-${res.awayGoals} ${away.name}" + (if (res.penHome >= 0) " (pen. ${res.penHome}-${res.penAway})" else ""))
                if (won) {
                    val prize = tournPrize(t.level, t.round)
                    home.money += prize; t.won += prize
                    next.add(me)
                } else { t.alive = false; next.add(opp) }
                tournPlayed++
            } else {
                val w = simAi(a, b)
                t.results.add("${tournRoundName(t.round)}: ${clubs[a].name} vs ${clubs[b].name} → ${clubs[w].name}")
                next.add(w)
            }
        }
        t.current = next
        t.round++
        // si te eliminaron, el resto del torneo se resuelve solo
        while (t.round < 3 && !t.alive) {
            val n2 = ArrayList<Int>()
            for (i in 0 until t.current.size step 2) {
                val a = t.current[i]; val b = t.current[i + 1]; val w = simAi(a, b)
                t.results.add("${tournRoundName(t.round)}: ${clubs[a].name} vs ${clubs[b].name} → ${clubs[w].name}")
                n2.add(w)
            }
            t.current = n2; t.round++
        }
        if (t.round >= 3) {
            t.champion = t.current[0]
            if (t.champion == me) {
                tournTitles++
                awardTrophy(TrophyWin(3 + t.level, "Campeón de ${t.name}", "Torneo especial", season, t.won))
            } else log("Torneo ${t.name} terminado. Campeón: ${clubs[t.champion].name}.")
        }
        return report
    }

    // ------------------------------------------------------------------ lesiones y médicos

    var medPlan = 0; private set       // 0 ninguno, 1 preventivo, 2 intensivo

    fun injuryName(p: Player): String = if (p.injured <= 0) "" else INJ_NAMES[(p.injType - 1).coerceIn(0, INJ_NAMES.size - 1).let { if (p.injType == 0) 1 else it }]

    /** Aplica una lesión (si es más larga que la actual). El plan médico del usuario puede evitarla. */
    private fun hurt(p: Player, weeks: Int) {
        if (weeks <= p.injured) return
        if (p.clubId == userClubId && medPlan > 0 && rnd.nextDouble() < (if (medPlan == 1) 0.15 else 0.30)) return
        if (p.clubId == userClubId && rnd.nextDouble() < 0.06 * skillLevel(4)) return
        val w = min(if (p.clubId == userClubId && skillLevel(4) >= 3 && weeks >= 4) weeks - 1 else weeks, 12)
        val lo: Int; val hi: Int
        when { w <= 1 -> { lo = 0; hi = 1 }; w <= 3 -> { lo = 1; hi = 3 }; w <= 5 -> { lo = 2; hi = 4 }; else -> { lo = 4; hi = 6 } }
        p.injType = lo + rnd.nextInt(hi - lo + 1) + 1
        p.injured = w
        p.treated = false
        if (p.clubId == userClubId) p.injCount++
        // lesión grave: rara, larga y deja secuelas (baja la media y el potencial)
        if (w >= 6) {
            val risk = if (p.clubId == userClubId) (if (medPlan >= 2) 0.08 else if (medPlan == 1) 0.12 else 0.16) else 0.12
            if (rnd.nextDouble() < risk) {
                p.injType = 8
                p.injured = 14 + rnd.nextInt(17)
                val loss = 1 + rnd.nextInt(3)
                p.ovr = max(25, p.ovr - loss)
                p.pot = max(p.ovr, p.pot - rnd.nextInt(0, 5))
                if (p.clubId == userClubId) {
                    pushPress("🚑", "Lesión gravísima de ${p.name}", "Rotura de cruzado: estará de baja unas ${p.injured} semanas y puede tener secuelas (media −$loss). La afición está consternada.")
                    log("🚑 Lesión grave de ${p.name}: ${p.injured} semanas fuera, media −$loss")
                }
            }
        }
    }

    fun medPlanCost(plan: Int = medPlan): Int =
        (userClub.players.sumOf { it.wage } * doubleArrayOf(0.0, 0.006, 0.015)[plan.coerceIn(0, 2)]).toInt()

    fun setMedPlan(plan: Int): OfferResult {
        medPlan = plan.coerceIn(0, 2)
        return OfferResult(true, if (medPlan == 0) "Plan médico desactivado." else "Plan ${MED_PLAN_NAMES[medPlan]}: ${money(medPlanCost())}/sem, ${if (medPlan == 1) "15%" else "30%"} menos de lesiones.")
    }

    fun treatWeeks(p: Player): Int = max(1, kotlin.math.ceil(p.injured * 0.35).toInt())
    fun treatCost(p: Player): Int = (p.wage * 2 + 800) * treatWeeks(p)
    fun surgeryCost(p: Player): Int = p.wage * 8 + 6000
    fun canTreat(p: Player) = p.clubId == userClubId && p.injured >= 2 && !p.treated
    fun canSurgery(p: Player) = p.clubId == userClubId && p.injured >= 5 && !p.treated

    fun treatInjury(playerId: Int): OfferResult {
        val p = userClub.players.firstOrNull { it.id == playerId } ?: return OfferResult(false, "Jugador no encontrado")
        if (!canTreat(p)) return OfferResult(false, "No necesita tratamiento (o ya lo recibió).")
        val cost = treatCost(p)
        if (userClub.money < cost) return OfferResult(false, "No tienes ${money(cost)} para el tratamiento.")
        val w = treatWeeks(p)
        userClub.money -= cost
        p.injured = max(1, p.injured - w); p.treated = true
        return OfferResult(true, "Tratamiento intensivo: ${p.name} se recupera ${w} semana(s) antes (${money(cost)}).")
    }

    fun surgery(playerId: Int): OfferResult {
        val p = userClub.players.firstOrNull { it.id == playerId } ?: return OfferResult(false, "Jugador no encontrado")
        if (!canSurgery(p)) return OfferResult(false, "No se puede operar ahora.")
        val cost = surgeryCost(p)
        if (userClub.money < cost) return OfferResult(false, "No tienes ${money(cost)} para la operación.")
        userClub.money -= cost
        p.treated = true
        return if (rnd.nextDouble() < 0.10) {
            p.injured += 2; p.mood = (p.mood - 3).coerceIn(-50, 30)
            OfferResult(false, "Complicación en la operación de ${p.name}: tardará 2 semanas más (${money(cost)}).")
        } else {
            val before = p.injured
            p.injured = max(2, p.injured / 3)
            OfferResult(true, "Operación exitosa: ${p.name} pasa de $before a ${p.injured} semanas (${money(cost)}).")
        }
    }

    /** 0 bajo, 1 medio, 2 alto. */
    fun injuryRisk(p: Player): Int {
        var r = 0
        if (p.fitness < 70) r++
        if (p.fitness < 50) r++
        if (p.injCount >= 3) r++
        if (p.age >= 32) r++
        return min(r, 2)
    }

    // ------------------------------------------------------------------ vestuario y capitán

    private var captainIdF = 0         // id del capitán + 1 (0 = automático)
    private var lockerF: LockerEvent? = null
    fun lockerEvent(): LockerEvent? = lockerF

    fun leadership(p: Player): Int =
        (35 + (p.age - 21).coerceIn(-3, 16) * 2.2 + ((p.id.toLong() * 2654435761L) ushr 7) % 25 + min(p.caps, 20) * 0.6 + min(p.apps, 30) * 0.2 + (if (traitOf(p) == 1) 18 else 0)).toInt().coerceIn(10, 99)

    fun captain(): Player? {
        val uc = userClub
        val chosen = uc.players.firstOrNull { it.id == captainIdF - 1 }
        if (chosen != null) return chosen
        val xi = uc.lineup.toSet()
        return uc.players.maxByOrNull { leadership(it) + (if (it.id in xi) 15 else 0) }
    }
    fun captainChosen(): Boolean = userClub.players.any { it.id == captainIdF - 1 }
    fun setCaptain(playerId: Int): OfferResult {
        val p = userClub.players.firstOrNull { it.id == playerId } ?: return OfferResult(false, "Jugador no encontrado")
        captainIdF = p.id + 1
        return OfferResult(true, "${p.name} es el nuevo capitán (liderazgo ${leadership(p)}).")
    }
    fun clearCaptain() { captainIdF = 0 }

    fun captainFactor(xi: List<Player>): Double {
        val cap = captain() ?: return 1.0
        if (xi.none { it.id == cap.id }) {
            val v = vice() ?: return 1.0
            if (xi.none { it.id == v.id }) return 1.0
            return 1.0 + (leadership(v) - 50) / 50.0 * 0.002 - (if (v.moral < 45) 0.0015 else 0.0)
        }
        var f = 1.0 + (leadership(cap) - 50) / 50.0 * 0.004
        if (cap.moral < 45) f -= 0.003
        return f
    }

    /** Química del vestuario 0..100. */
    fun chemistry(): Int {
        val pl = userClub.players
        if (pl.isEmpty()) return 60
        val avgMoral = pl.map { it.moral }.average()
        val leaders = pl.map { leadership(it) }.sortedDescending().take(3).average()
        val topNat = pl.groupBy { it.nat }.maxOf { it.value.size } / pl.size.toDouble()
        val cohesion = 40 + topNat * 60
        val stability = pl.count { it.contract >= 2 } * 100.0 / pl.size
        return (0.45 * avgMoral + 0.2 * leaders + 0.15 * cohesion + 0.2 * stability + bondChemistry()).roundToInt().coerceIn(0, 100)
    }
    fun chemistryFactor(): Double = (1.0 + (chemistry() - 60) / 40.0 * 0.008).coerceIn(0.985, 1.012)

    // ------------------------------------------------------------------ ventanas de fichajes
    private var windowsOffF = false
    fun windowsDisabledForTest(off: Boolean) { windowsOffF = off }
    /** 0 cerrada, 1 ventana de verano, 2 ventana de invierno. Fuera de ventana solo se ficha a agentes libres. */
    fun transferWindow(): Int = if (!careerStarted || windowsOffF) 1 else when { slotIndex <= 6 -> 1; slotIndex in 11..15 -> 2; else -> 0 }
    fun windowText(): String = when (transferWindow()) {
        1 -> "☀ Ventana de verano abierta · quedan ${7 - slotIndex} turnos"
        2 -> "❄ Ventana de invierno abierta · quedan ${16 - slotIndex} turnos"
        else -> "🔒 Mercado cerrado · abre la ventana de ${if (slotIndex < 11) "invierno" else "verano"} en ${if (slotIndex < 11) 11 - slotIndex else calendar.size - slotIndex} turnos"
    }
    private fun windowGuard(): OfferResult? = if (transferWindow() == 0) OfferResult(false, "Mercado cerrado. " + windowText().removePrefix("🔒 ") + ". Solo puedes fichar agentes libres.") else null

    // ------------------------------------------------------------------ rasgos de jugador
    fun traitOf(p: Player): Int {
        val h = Math.floorMod(((p.id.toLong() * 40503L + 11L) * 2654435761L) ushr 9, 100L).toInt()
        return when { h < 40 -> 0; h < 50 -> 1; h < 58 -> 2; h < 68 -> 3; h < 78 -> 4; h < 86 -> 5; else -> 6 }
    }
    fun traitName(p: Player): String? = TRAIT_NAMES.getOrNull(traitOf(p))?.takeIf { it.isNotEmpty() }
    fun traitInfo(p: Player): String = TRAIT_INFO.getOrNull(traitOf(p)) ?: ""

    // ------------------------------------------------------------------ ofertas de trabajo
    private var jobsF: ArrayList<JobOffer>? = null
    fun jobOffers(): List<JobOffer> = jobsF ?: emptyList()
    private fun genJobOffers(notes: MutableList<String>) {
        jobsF = null
        if (boardConfidence < 62 || fired) return
        val u = userClub
        val cands = clubs.filter { !it.isUser }
        val up = if (u.tier > 1) cands.filter { it.tier == u.tier - 1 }.shuffled(rnd).take(2) else emptyList()
        val same = cands.filter { it.tier == u.tier && it.reputation >= u.reputation + 8 }.shuffled(rnd).take(if (up.isEmpty()) 2 else 1)
        val l = ArrayList<JobOffer>()
        for (c in up + same) {
            val avg = if (c.players.isEmpty()) 0 else c.players.sortedByDescending { it.ovr }.take(11).map { it.ovr }.average().toInt()
            l.add(JobOffer(c.id, "${c.name} · ${divName(c.tier)} · plantilla media $avg · caja ${money(c.money)}"))
        }
        if (l.isEmpty()) return
        jobsF = l
        notes.add("📩 Otros clubes quieren ficharte como entrenador. Míralos en Más → Directiva y vestuario.")
        pushMsg(0, "📩", "Ofertas para ser su entrenador", "Tu trabajo ha llamado la atención: ${l.size} clubes te quieren. Tienes unos turnos para decidir (Más → Directiva y vestuario).")
    }
    fun debugJobOffers() { boardConfidence = 80; genJobOffers(ArrayList()) }
    fun declineJobs() { jobsF = null }
    /** Aceptar una oferta: pasas a dirigir ese club (se conserva tu cantera y tu árbol de entrenador). */
    fun acceptJob(clubId: Int): OfferResult {
        val o = jobOffers().firstOrNull { it.clubId == clubId } ?: return OfferResult(false, "La oferta ya no está disponible.")
        if (fired || slotIndex > 8) return OfferResult(false, "La oferta ya caducó.")
        val old = userClub
        val nw = clubs[o.clubId]
        old.isUser = false
        nw.isUser = true
        userClubId = nw.id
        for (a in auctions) { a.userBid = false; a.outbid = false }
        nw.trainingLevel = max(nw.trainingLevel, 1)
        boardConfidence = 55; boardWarned = 0
        captainIdF = 0
        jobsF = null
        inboxF?.forEach { if (!it.answered && it.opts.isNotEmpty()) { it.answered = true; it.result = "Ya no eres su entrenador." } }
        idleF = null; promiseF = null
        resolveLineup(nw)
        drawCup()
        computeObjective()
        log("${managerName} deja ${old.name} y firma por ${nw.name}")
        pushMsg(0, "🆕", "Nuevo club: ${nw.name}", "Aceptaste la oferta. La junta de ${nw.name} espera resultados: confianza inicial 55.")
        return OfferResult(true, "¡Ahora diriges a ${nw.name}!")
    }

    // ------------------------------------------------------------------ buzón: junta directiva y vestuario
    private var inboxF: ArrayList<InboxMsg>? = null
    private var inboxSeq = 0
    private var idleF: HashMap<Int, IntArray>? = null
    private var promiseF: HashMap<Int, IntArray>? = null
    private var askedF: HashMap<Int, Int>? = null
    private var boardMsgF = 0

    fun inbox(): List<InboxMsg> = (inboxF ?: emptyList<InboxMsg>()).sortedByDescending { it.id }
    /** Mensajes sin responder o sin leer. */
    fun inboxPending(): Int = inboxF?.count { !it.answered && (it.opts.isNotEmpty() || !it.read) } ?: 0
    fun readMsg(id: Int) { inboxF?.firstOrNull { it.id == id }?.let { if (it.opts.isEmpty()) it.read = true } }
    fun readAllInfo() { inboxF?.forEach { if (it.opts.isEmpty()) it.read = true } }

    private fun pushMsg(kind: Int, icon: String, title: String, text: String, playerId: Int = -1, opts: List<String> = emptyList()) {
        val l = inboxF ?: ArrayList<InboxMsg>().also { inboxF = it }
        l.add(InboxMsg(++inboxSeq, kind, icon, title, text, playerId, ArrayList(opts), season, slotIndex))
        while (l.size > 40) { val old = l.firstOrNull { it.answered || (it.opts.isEmpty() && it.read) } ?: l.first(); l.remove(old) }
    }

    private fun inboxWeekly() {
        val uc = userClub
        val idle = idleF ?: HashMap<Int, IntArray>().also { idleF = it }
        val asked = askedF ?: HashMap<Int, Int>().also { askedF = it }
        for (p in uc.players) {
            val st = idle.getOrPut(p.id) { intArrayOf(p.apps, 0) }
            if (p.apps > st[0] && p.injured == 0) st[1] = 0 else if (p.injured == 0) st[1]++
            st[0] = p.apps
            when (traitOf(p)) {
                2 -> if (rnd.nextDouble() < 0.15) p.mood = (p.mood - 2).coerceIn(-50, 30)
                3 -> if (p.mood < 5) p.mood = (p.mood + 1).coerceIn(-50, 30)
                4 -> if (p.injured > 0 && rnd.nextDouble() < 0.2) p.injured--
            }
        }
        idle.keys.retainAll(uc.players.map { it.id }.toSet())
        // promesas de minutos
        val pr = promiseF
        if (pr != null) {
            for ((pid, st) in pr.entries.toList()) {
                val p = uc.players.firstOrNull { it.id == pid }
                if (p == null) { pr.remove(pid); continue }
                st[1]--
                if (st[1] <= 0) {
                    pr.remove(pid)
                    val got = (p.apps - st[0]).coerceAtLeast(0)
                    if (got >= 3) { p.mood = (p.mood + 4).coerceIn(-50, 30); pushMsg(0, "🤝", "${p.name} agradece que cumplas", "Has contado con él en $got partidos desde tu promesa. Está más contento.") }
                    else { p.mood = (p.mood - 12).coerceIn(-50, 30); pushMsg(0, "😤", "${p.name} se siente engañado", "Le prometiste minutos y solo jugó $got partidos. Su moral cae.") }
                }
            }
        }
        // junta
        val bc = boardConfidence
        if (bc <= 30 && (boardMsgF and 2) == 0) { boardMsgF = boardMsgF or 2; pushMsg(0, "📉", "La junta pide resultados", "La confianza de la directiva ha bajado a $bc. Si no mejoran los resultados, tu puesto corre peligro.") }
        if (bc >= 50) boardMsgF = boardMsgF and 2.inv()
        if (bc >= 85 && (boardMsgF and 1) == 0) { boardMsgF = boardMsgF or 1; pushMsg(3, "🌟", "La junta está encantada contigo", "La confianza de la directiva es de $bc. Te ofrecen un premio por el trabajo bien hecho.", opts = listOf("Pedir dinero para fichajes (${money(boardBonus())})", "Agradecer y seguir")) }
        if (bc < 70) boardMsgF = boardMsgF and 1.inv()
        // afición: protestas y peñas
        val fanOpen = inboxF?.any { !it.answered && it.kind in 4..5 } ?: false
        if (!fanOpen) {
            if (hype() < 30 && rnd.nextDouble() < 0.25) {
                pushMsg(5, "📣", "La afición protesta", "La hinchada está descontenta (ilusión ${hype()}/100) y pide cambios en las gradas y en el equipo.", opts = listOf("Bajar las entradas (menos ingresos, más ilusión)", "Prometer refuerzos", "Ignorarlos"))
                return
            }
            if (hype() >= 45 && rnd.nextDouble() < 0.06) {
                val cost = (2000 * Economy.scale[uc.tier - 1]).toInt()
                pushMsg(4, "🎺", "Los ultras preparan un tifo", "La peña quiere un gran tifo para el próximo partido en casa. Cuesta ${money(cost)}.", opts = listOf("Apoyar el tifo (${money(cost)})", "Rechazarlo"))
                return
            }
        }
        // peticiones de jugadores
        val open = inboxF?.count { !it.answered && it.opts.isNotEmpty() && it.kind in 1..2 } ?: 0
        if (open >= 3 || rnd.nextDouble() > 0.5) return
        val top = uc.players.sortedByDescending { it.ovr }.take(9)
        val bench = top.filter { (idle[it.id]?.get(1) ?: 0) >= 3 && !it.wantsOut && it.injured == 0 && (asked[it.id] ?: -99) < slotIndex - 16 }
        if (bench.isNotEmpty() && rnd.nextDouble() < 0.6) {
            val p = bench.random(rnd); asked[p.id] = slotIndex
            pushMsg(1, "🪑", "${p.name} quiere jugar más", "${p.name} (${p.ovr}) lleva ${idle[p.id]!![1]} semanas sin jugar y pide minutos.", p.id,
                listOf("Prometerle minutos (5 partidos)", "Que se los gane", "Decirle que puede irse"))
            return
        }
        val raiseAll = top.take(6).filter { it.contract >= 1 && it.moral >= 55 && !it.wantsOut && (asked[it.id] ?: -99) < slotIndex - 30 }
        val amb = raiseAll.filter { traitOf(it) == 6 }
        val raise = if (amb.isNotEmpty() && rnd.nextDouble() < 0.6) amb else raiseAll
        if (raise.isNotEmpty() && rnd.nextDouble() < (if (amb.isNotEmpty()) 0.45 else 0.25)) {
            val p = raise.random(rnd); asked[p.id] = slotIndex
            val nw = (p.wage * 1.2).toInt()
            pushMsg(2, "💰", "${p.name} pide un aumento", "Cree que rinde por encima de su sueldo. Pide ${money(nw)} por semana (ahora ${money(p.wage)}).", p.id,
                listOf("Subirle el sueldo 20%", "Negarse", "Hablarlo a final de temporada"))
        }
    }

    private fun boardBonus(): Int = (6000 * Economy.scale[userClub.tier - 1]).toInt()

    fun answerMsg(id: Int, choice: Int): OfferResult {
        val m = inboxF?.firstOrNull { it.id == id } ?: return OfferResult(false, "Mensaje no encontrado.")
        if (m.answered || m.opts.isEmpty()) return OfferResult(false, "Este mensaje ya está resuelto.")
        if (choice !in m.opts.indices) return OfferResult(false, "Opción inválida.")
        val p = userClub.players.firstOrNull { it.id == m.playerId }
        fun mood(d: Int) { p?.let { it.mood = (it.mood + d).coerceIn(-50, 30) } }
        val res: String
        when (m.kind) {
            1 -> {
                if (p == null) { m.answered = true; m.result = "El jugador ya no está en el club."; return OfferResult(false, m.result) }
                when (choice) {
                    0 -> { mood(8); (promiseF ?: HashMap<Int, IntArray>().also { promiseF = it })[p.id] = intArrayOf(p.apps, 5); res = "Le prometiste minutos: tendrás que alinearlo en 3 de los próximos 5 partidos." }
                    1 -> { mood(-2); res = "${p.name} acepta ganarse el puesto, aunque no le gustó." }
                    else -> { mood(-6); p.wantsOut = true; res = "${p.name} ahora quiere irse. Puedes venderlo desde su ficha." }
                }
            }
            2 -> {
                if (p == null) { m.answered = true; m.result = "El jugador ya no está en el club."; return OfferResult(false, m.result) }
                when (choice) {
                    0 -> { p.wage = (p.wage * 1.2).toInt(); mood(10); res = "Sueldo subido a ${money(p.wage)} por semana. ${p.name} está feliz." }
                    1 -> { mood(-6); res = "${p.name} se queja de tu decisión." }
                    else -> { mood(-1); res = "${p.name} esperará a final de temporada." }
                }
            }
            4 -> if (choice == 0) { val cost = (2000 * Economy.scale[userClub.tier - 1]).toInt(); if (userClub.money < cost) return OfferResult(false, "No tienes fondos (${money(cost)})."); userClub.money -= cost; hypeDev = (hypeDev + 5).coerceIn(-50, 50); res = "¡Tifo espectacular! La ilusión de la hinchada sube." } else { hypeDev = (hypeDev - 2).coerceIn(-50, 50); res = "La peña se lo toma a mal." }
            5 -> when (choice) {
                0 -> { userClub.ticketPrice = max(1, userClub.ticketPrice - 1); hypeDev = (hypeDev + 6).coerceIn(-50, 50); res = "Entradas más baratas: la grada lo agradece (precio ${userClub.ticketPrice})." }
                1 -> { hypeDev = (hypeDev + 3).coerceIn(-50, 50); boardConfidence = (boardConfidence - 2).coerceAtLeast(0); res = "Prometiste refuerzos: la afición espera, y la junta toma nota." }
                else -> { hypeDev = (hypeDev - 4).coerceIn(-50, 50); res = "Ignoraste a la hinchada: el ambiente se enfría." }
            }
            3 -> if (choice == 0) { userClub.money += boardBonus(); res = "La junta ingresa ${money(boardBonus())} para fichajes." } else { boardConfidence = (boardConfidence + 2).coerceAtMost(100); res = "La junta valora tu gesto (+2 de confianza)." }
            6 -> res = answerStar(m, choice)
            8 -> res = answerHeroOffer(m, choice)
            9 -> res = answerHeroMedia(m, choice)
            7 -> res = answerRivalry(m, choice)
            else -> res = "Hecho."
        }
        m.answered = true; m.read = true; m.result = res
        return OfferResult(true, res)
    }

    private fun genLocker() {
        val uc = userClub
        val pl = uc.players
        if (pl.size < 8) return
        val roll = rnd.nextInt(100)
        val cap = captain()
        if (roll < 45) {
            val trouble = pl.filter { traitOf(it) == 2 }
            val a = if (trouble.isNotEmpty() && rnd.nextDouble() < 0.5) trouble.random(rnd) else pl[rnd.nextInt(pl.size)]
            val b = pl.filter { it.id != a.id && it.pos == a.pos }.ifEmpty { pl.filter { it.id != a.id } }.random(rnd)
            lockerF = LockerEvent(0, a.id, b.id, "⚡ ${a.name} y ${b.name} discutieron fuerte en el entrenamiento.",
                arrayListOf("🤝 Mediar${cap?.let { " (capitán ${it.name})" } ?: ""}", "💸 Multar a los dos", "🙈 Ignorarlo"), 0, slotIndex)
        } else if (roll < 75) {
            val cost = (pl.sumOf { it.wage } * 0.25).toInt()
            lockerF = LockerEvent(1, -1, -1, "🍽 El plantel propone una cena de equipo para unirse más. Costaría ${money(cost)}.",
                arrayListOf("Pagar la cena (${money(cost)})", "No, ahora no"), cost, slotIndex)
        } else {
            val a = pl[rnd.nextInt(pl.size)]
            lockerF = LockerEvent(2, a.id, -1, "🌙 ${a.name} llegó tarde al entrenamiento tras una salida nocturna.",
                arrayListOf("😇 Perdonarlo", "📋 Sancionarlo (multa de una semana de sueldo)"), 0, slotIndex)
        }
    }

    fun resolveLocker(choice: Int): OfferResult {
        val e = lockerF ?: return OfferResult(false, "No hay nada pendiente en el vestuario.")
        val uc = userClub
        val a = uc.players.firstOrNull { it.id == e.aId }
        val b = uc.players.firstOrNull { it.id == e.bId }
        fun mood(p: Player?, d: Int) { p?.let { it.mood = (it.mood + d).coerceIn(-50, 30) } }
        var msg = ""
        when (e.kind) {
            0 -> when (choice) {
                0 -> {
                    val chance = 40 + (captain()?.let { leadership(it) } ?: 50) / 2
                    if (rnd.nextInt(100) < chance) { mood(a, 3); mood(b, 3); msg = "La mediación funcionó: ${a?.name} y ${b?.name} hicieron las paces. 🤝" }
                    else { mood(a, -2); mood(b, -2); msg = "La mediación no sirvió: siguen enfadados." }
                }
                1 -> { mood(a, -3); mood(b, -3); for (p in uc.players) if (p.id != e.aId && p.id != e.bId) mood(p, 1); msg = "Los multaste: el resto del vestuario respeta la disciplina." }
                else -> if (rnd.nextBoolean()) { mood(a, -4); mood(b, -4); msg = "Ignoraste la pelea y creció el mal ambiente." } else msg = "La pelea se olvidó sola."
            }
            1 -> if (choice == 0) {
                if (uc.money < e.cost) return OfferResult(false, "No tienes ${money(e.cost)} para la cena.")
                uc.money -= e.cost
                for (p in uc.players) mood(p, 4)
                msg = "Gran cena de equipo: el ánimo sube en todo el vestuario. 🍽"
            } else msg = "Sin cena. El plantel lo entiende."
            else -> if (choice == 0) { mood(a, 2); for (p in uc.players) if (p.id != e.aId) mood(p, -1); msg = "Lo perdonaste, pero otros lo vieron mal." }
                else { val fine = a?.wage ?: 0; uc.money += fine; mood(a, -2); for (p in uc.players) if (p.id != e.aId) mood(p, 1); msg = "Sanción aplicada (+${money(fine)}). El grupo valora la disciplina." }
        }
        lockerF = null
        log("🗣 Vestuario: $msg")
        return OfferResult(true, msg)
    }

    // ------------------------------------------------------------------ cláusulas de venta

    private var clausesF: ArrayList<SaleClause>? = null
    fun saleClauses(): List<SaleClause> = clausesF ?: emptyList()
    private fun clauseList(): ArrayList<SaleClause> { var l = clausesF; if (l == null) { l = ArrayList(); clausesF = l }; return l }
    fun clauseDiscount(type: Int) = when (type) { 1 -> 0.92; 2 -> 0.95; else -> 1.0 }
    fun buyBackPrice(c: SaleClause): Int = (c.saleFee * 1.30).toInt()

    fun exerciseBuyBack(playerId: Int): OfferResult {
        val c = saleClauses().firstOrNull { it.playerId == playerId && it.type == 1 } ?: return OfferResult(false, "No tienes recompra de ese jugador.")
        val p = findPlayer(playerId) ?: return OfferResult(false, "Jugador no encontrado")
        val uc = userClub
        if (c.untilSeason < season) { clauseList().remove(c); return OfferResult(false, "La recompra caducó.") }
        if (p.clubId != c.holderId) return OfferResult(false, "${p.name} ya no está en ese club.")
        val price = buyBackPrice(c)
        if (uc.players.size >= 30) return OfferResult(false, "Plantilla llena (máx. 30).")
        if (uc.money < price) return OfferResult(false, "Necesitas ${money(price)}.")
        val holder = clubs[c.holderId]
        if (holder.players.size <= 17) return OfferResult(false, "${holder.name} se quedaría sin plantilla.")
        transfer(p, uc, price, 3)
        clauseList().remove(c)
        log("🔙 Ejerciste la recompra de ${p.name} por ${money(price)}.")
        return OfferResult(true, "¡${p.name} vuelve a tu club por ${money(price)}!")
    }

    private fun settleSellOn(p: Player, from: Club, fee: Int) {
        val c = saleClauses().firstOrNull { it.playerId == p.id && it.type == 2 && it.holderId == from.id } ?: return
        val profit = fee - c.saleFee
        clauseList().remove(c)
        if (profit > 0) {
            val share = (profit * 0.20).toInt()
            userClub.money += share
            val tl = transferLogList()
            tl.add(0, "T$season · 💶 Cláusula de futura venta: ${p.name} se traspasó por ${money(fee)} · recibes ${money(share)}")
            log("💶 Cláusula de futura venta de ${p.name}: +${money(share)}.")
        }
    }

    private fun clausesEndSeason(notes: MutableList<String>) {
        clauseList().removeAll { it.untilSeason < season || findPlayer(it.playerId) == null }
        for (c in ArrayList(saleClauses().filter { it.type == 2 })) {
            val p = findPlayer(c.playerId) ?: continue
            val holder = clubs[c.holderId]
            if (p.clubId != holder.id || holder.players.size <= 17) continue
            val price = askingPrice(p)
            if (price < c.saleFee * 1.10 || rnd.nextDouble() > 0.5) continue
            val buyer = clubs.filter { !it.isUser && it.id != holder.id && it.players.size < 29 && it.money >= price }.randomOrNull(rnd) ?: continue
            transfer(p, buyer, price, 3)
            notes.add("💶 ${p.name} fue vendido por ${holder.name} a ${buyer.name} por ${money(price)}: cobras tu parte por la cláusula.")
        }
    }

    // ------------------------------------------------------------------ clásicos y rivalidad

    private var rivalIdF = 0                 // id del rival + 1 (0 = sin asignar; así las partidas viejas funcionan)
    var classicW = 0; private set
    var classicD = 0; private set
    var classicL = 0; private set
    private var classicLogF: ArrayList<String>? = null
    fun classicLog(): List<String> = classicLogF ?: emptyList()

    /** Rival histórico: un club de tu división con fuerza parecida. Se reasigna si deja de ser de tu nivel. */
    fun rival(): Club? {
        if (!careerStarted) return null
        val cur = clubs.getOrNull(rivalIdF - 1)
        if (cur != null && !cur.isUser && kotlin.math.abs(cur.tier - userClub.tier) <= 1) return cur
        val me = userClub
        val r = java.util.Random(userClubId * 7919L + season * 31L + clubs.size)
        val cands = clubs.filter { !it.isUser && it.tier == me.tier }
        if (cands.isEmpty()) return null
        val mine = teamStrength(me)
        val pick = cands.minByOrNull { kotlin.math.abs(teamStrength(it) - mine) + r.nextDouble() * 3.0 } ?: return null
        rivalIdF = pick.id + 1
        return pick
    }
    fun isClassic(opponentId: Int): Boolean = opponentId >= 0 && rival()?.id == opponentId

    private fun classicStats(home: Club, away: Club, res: MatchResult, att: Int) {
        val uc = if (home.isUser) home else away
        val won = if (home.isUser) res.homeWon else res.awayWon
        val lost = if (home.isUser) res.awayWon else res.homeWon
        val gf = if (home.isUser) res.homeGoals else res.awayGoals
        val ga = if (home.isUser) res.awayGoals else res.homeGoals
        val opp = if (home.isUser) away else home
        var line = "T$season · ${if (home.isUser) "Local" else "Visitante"} $gf-$ga vs ${opp.name}"
        if (won) {
            ensureObj(); objClassic++
            classicW++
            val prize = (rewardBase(false) * 1.5 * boosts.prize).toLong()
            uc.money += prize; uc.seasonBonus += prize.toInt()
            for (p in uc.players) p.mood = (p.mood + 2).coerceIn(-50, 30)
            line += " ✅ +${money(prize)}"
            log("🔥 ¡Ganaste el clásico contra ${opp.name}! Premio extra de la afición: ${money(prize)}.")
        } else if (lost) {
            classicL++
            for (p in uc.players) p.mood = (p.mood - 2).coerceIn(-50, 30)
            line += " ❌"
            log("🔥 Perdiste el clásico contra ${opp.name}. La afición está dolida.")
        } else {
            classicD++
            line += " 🤝"
            log("🔥 Clásico contra ${opp.name}: empate.")
        }
        val l = classicLogF ?: ArrayList<String>().also { classicLogF = it }
        l.add(0, line); while (l.size > 30) l.removeAt(l.size - 1)
    }

    // ------------------------------------------------------------------ cesiones y mercado de libres

    private var loansF: ArrayList<Loan>? = null
    private var loanOffersF: ArrayList<LoanOffer>? = null
    fun loans(): List<Loan> = loansF ?: emptyList()
    fun loanOffers(): List<LoanOffer> = (loanOffersF ?: ArrayList<LoanOffer>()).filter { o ->
        val p = findPlayer(o.playerId); p != null && p.clubId == o.clubId && clubs.getOrNull(o.clubId)?.isUser == false
    }
    fun loanFeeOut(p: Player): Long = max(1000L, (Economy.value(p) * 0.06 / 500.0).roundToInt() * 500L)
    private fun loanList(): ArrayList<Loan> { var l = loansF; if (l == null) { l = ArrayList(); loansF = l }; return l }

    fun loanCount(inbound: Boolean) = loans().count { it.inbound == inbound }

    fun canLoanOut(p: Player): String? {
        val uc = userClub
        if (p.clubId != uc.id) return "No es de tu plantilla."
        if (loanCount(false) >= 3) return "Máximo 3 jugadores cedidos a la vez."
        if (uc.players.size <= 16) return "No puedes quedarte con menos de 16 jugadores."
        if (p.injured > 0) return "Está lesionado."
        return null
    }

    fun loanOut(playerId: Int): OfferResult {
        val p = userClub.players.firstOrNull { it.id == playerId } ?: return OfferResult(false, "Jugador no encontrado")
        canLoanOut(p)?.let { return OfferResult(false, it) }
        val uc = userClub
        val cands = clubs.filter { !it.isUser && it.players.size < 28 }
        val pool = cands.filter { it.tier >= uc.tier }.ifEmpty { cands }
        if (pool.isEmpty()) return OfferResult(false, "Ningún club puede recibirlo ahora.")
        val dest = pool[rnd.nextInt(pool.size)]
        val fee = loanFeeOut(p)
        uc.players.remove(p)
        for (i in 0 until 11) if (uc.lineup[i] == p.id) uc.lineup[i] = -1
        dest.players.add(p)
        p.clubId = dest.id; p.listedPrice = 0
        offers.removeAll { it.playerId == p.id }
        uc.money += fee
        loanList().add(Loan(p.id, dest.id, false, fee, 0L, season)); loanTotal++
        log("🔁 ${p.name} se va cedido a ${dest.name} hasta fin de temporada (+${money(fee)}).")
        return OfferResult(true, "${p.name} jugará en ${dest.name} hasta final de temporada. Cobras ${money(fee)}.")
    }

    /** Termina una cesión (vuelta anticipada o fin de temporada). */
    private fun endLoan(l: Loan, notes: MutableList<String>?) {
        val p = findPlayer(l.playerId)
        val uc = userClub
        val other = clubs.getOrNull(l.otherClubId)
        if (p != null && other != null) {
            if (!l.inbound) {
                other.players.remove(p)
                for (i in 0 until 11) if (other.lineup[i] == p.id) other.lineup[i] = -1
                uc.players.add(p); p.clubId = uc.id
                var bonus = 0
                if (p.age <= 24 && p.pot > p.ovr) {
                    bonus = if (p.apps >= 8) 2 else 1
                    bonus = min(bonus, p.pot - p.ovr)
                    p.ovr += bonus
                }
                notes?.add("${p.name} vuelve de su cesión en ${other.name}" + (if (bonus > 0) " y mejora +$bonus de media tras jugar (${p.apps} partidos)." else "."))
            } else {
                uc.players.remove(p)
                for (i in 0 until 11) if (uc.lineup[i] == p.id) uc.lineup[i] = -1
                other.players.add(p); p.clubId = other.id
                notes?.add("${p.name} termina su cesión y vuelve a ${other.name}.")
            }
        }
        loanList().remove(l)
    }

    fun recallLoan(playerId: Int): OfferResult {
        val l = loans().firstOrNull { it.playerId == playerId } ?: return OfferResult(false, "No hay cesión de ese jugador.")
        val uc = userClub
        if (!l.inbound) {
            if (uc.money < l.fee) return OfferResult(false, "Para recuperarlo debes devolver ${money(l.fee)}.")
            uc.money -= l.fee
        }
        val nm = findPlayer(l.playerId)?.name ?: "El jugador"
        endLoan(l, null)
        return OfferResult(true, if (l.inbound) "$nm vuelve a su club." else "$nm vuelve a tu plantilla (devolviste ${money(l.fee)}).")
    }

    private fun settleLoans(notes: MutableList<String>) {
        for (l in ArrayList(loans())) endLoan(l, notes)
    }

    fun genLoanOffers() {
        if (!careerStarted) return
        val uc = userClub
        val ref = avgXI(uc)
        val taken = loans().map { it.playerId }.toSet()
        val pool = ArrayList<Pair<Player, Club>>()
        for (c in clubs) if (!c.isUser && c.tier in max(1, uc.tier - 1)..min(4, uc.tier + 1) && c.players.size >= 20)
            for (p in c.players) if (p.ovr in (ref - 4)..(ref + 7) && p.age <= 31 && p.id !in taken && p.injured == 0) pool.add(p to c)
        pool.shuffle(rnd)
        val out = ArrayList<LoanOffer>()
        val clubsUsed = HashSet<Int>()
        for ((p, c) in pool) {
            if (out.size >= 6) break
            if (!clubsUsed.add(c.id)) continue
            val v = Economy.value(p).toDouble()
            out.add(LoanOffer(p.id, c.id, max(1500L, (v * 0.08 / 500.0).roundToInt() * 500L), (v * 1.10 / 500.0).roundToInt() * 500L))
        }
        loanOffersF = out
    }

    fun loanIn(playerId: Int): OfferResult {
        windowGuard()?.let { return it }
        val o = loanOffers().firstOrNull { it.playerId == playerId } ?: return OfferResult(false, "La oferta ya no está disponible.")
        val uc = userClub
        if (loanCount(true) >= 3) return OfferResult(false, "Máximo 3 cedidos recibidos a la vez.")
        if (uc.players.size >= 30) return OfferResult(false, "Plantilla llena (máx. 30).")
        if (uc.money < o.fee) return OfferResult(false, "No tienes ${money(o.fee)} para la cesión.")
        val p = findPlayer(o.playerId) ?: return OfferResult(false, "Jugador no encontrado")
        val from = clubs[o.clubId]
        from.players.remove(p)
        for (i in 0 until 11) if (from.lineup[i] == p.id) from.lineup[i] = -1
        uc.money -= o.fee; from.money += o.fee
        p.clubId = uc.id; p.listedPrice = 0
        uc.players.add(p)
        loanList().add(Loan(p.id, from.id, true, o.fee, o.buyPrice, season)); loanTotal++
        loanOffersF = ArrayList(loanOffers().filter { it.playerId != p.id })
        log("🔁 Llega cedido ${p.name} (${p.ovr}) desde ${from.name} hasta fin de temporada.")
        return OfferResult(true, "${p.name} llega cedido. Puedes ficharlo por ${money(o.buyPrice)} antes de que acabe la temporada.")
    }

    /** El usuario pide una cuota de cesión más baja: el club acepta, rebaja un poco o retira la cesión (1 intento de rebaja). */
    fun counterLoan(playerId: Int, newFee: Long): OfferResult {
        val o = loanOffers().firstOrNull { it.playerId == playerId } ?: return OfferResult(false, "La oferta ya no está disponible.")
        val club = clubs[o.clubId]
        if (newFee >= o.fee) return OfferResult(false, "Pide una cuota menor que ${money(o.fee)}.")
        if (o.floorFee == 0L) o.floorFee = min(max(500L, (o.fee * (0.72 + (playerId % 9) * 0.01) / 500.0).roundToInt() * 500L), max(500L, o.fee - 500L))
        if (newFee >= o.floorFee) { o.fee = max(500L, newFee); return OfferResult(true, "${club.name} acepta una cuota de ${money(o.fee)}. Ya puedes pedir el cedido.", o.fee.toInt()) }
        if (o.tried >= 1) {
            loanOffersF = ArrayList(loanOffers().filter { it !== o })
            return OfferResult(false, "${club.name} retira la oferta de cesión: no hay acuerdo.")
        }
        o.tried++
        o.fee = max(o.floorFee, min(o.fee - 500L, ((o.fee + o.floorFee) / 2 / 500L) * 500L))
        return OfferResult(false, "${club.name} rebaja la cuota a ${money(o.fee)}. No hay más margen.", o.fee.toInt())
    }

    fun buyLoan(playerId: Int): OfferResult {
        windowGuard()?.let { return it }
        val l = loans().firstOrNull { it.playerId == playerId && it.inbound } ?: return OfferResult(false, "No es un cedido tuyo.")
        val uc = userClub
        if (uc.money < l.buyPrice) return OfferResult(false, "Necesitas ${money(l.buyPrice)}.")
        val p = findPlayer(playerId) ?: return OfferResult(false, "Jugador no encontrado")
        uc.money -= l.buyPrice; clubs[l.otherClubId].money += l.buyPrice
        p.contract = 3; p.wage = Economy.wageFor(p)
        loanList().remove(l)
        signCount++
        val tl = transferLogList()
        tl.add(0, "T$season · ➡ Fichaje (opción de compra): ${p.name} (${p.ovr}) por ${money(l.buyPrice)} · desde ${clubs[l.otherClubId].name}")
        log("Ejerciste la opción de compra de ${p.name}.")
        return OfferResult(true, "${p.name} es tuyo: contrato de 3 temporadas.")
    }

    private fun genFreeProspect(): Player {
        val pos = Pos.values()[weighted(doubleArrayOf(1.6, 2.5, 3.0, 2.5))]
        val p = genPlayer(pos, 38.0 + rnd.nextDouble() * 12.0, -1, rnd.nextInt(17, 21))
        p.pot = max(p.pot, 68 + rnd.nextInt(0, 18)).coerceAtMost(92)
        p.contract = 0
        return p
    }

    /** Cada semana llegan libres nuevos (a veces una joven promesa) y salen los peores. */
    private fun refreshFreeAgents() {
        freeAgents.add(genFreeAgent())
        if (rnd.nextDouble() < 0.65) freeAgents.add(genFreeAgent())
        if (rnd.nextDouble() < 0.25) freeAgents.add(genFreeProspect())
        if (freeAgents.size > 100) { freeAgents.sortByDescending { it.ovr + (if (it.age <= 21) 6 else 0) }; while (freeAgents.size > 90) freeAgents.removeAt(freeAgents.size - 1) }
    }

    // ------------------------------------------------------------------ nombre del estadio y patrocinio

    private var stadiumNameF: String? = null
    private var namingF: NamingDeal? = null
    private var namingOffersF: ArrayList<NamingDeal>? = null
    fun namingDeal(): NamingDeal? = namingF
    fun namingOffers(): List<NamingDeal> = namingOffersF ?: emptyList()
    fun namingUnlocked() = userClub.capacity >= 2500
    fun namingWeekly(): Int = namingF?.weekly ?: 0
    fun customStadiumName(): String = stadiumNameF ?: ""

    fun renameStadium(name: String): OfferResult {
        val n = name.trim().take(26)
        if (n.isNotEmpty() && n.length < 3) return OfferResult(false, "El nombre es muy corto.")
        stadiumNameF = n.ifEmpty { null }
        return OfferResult(true, if (n.isEmpty()) "Vuelve el nombre original." else "Tu estadio ahora se llama $n.")
    }

    fun requestNamingOffers(): OfferResult {
        if (userClub.sponsor?.exclusive == true) return OfferResult(false, "${userClub.sponsor!!.name} tiene la exclusividad total: ya da nombre al estadio.")
        if (!namingUnlocked()) return OfferResult(false, "Necesitas un estadio de al menos 2.500 de aforo.")
        if (namingF != null) return OfferResult(false, "Ya tienes un patrocinador del estadio.")
        val c = userClub
        val base = Economy.sponsorBase[c.tier - 1] * (0.7 + c.reputation / 125.0) * USER_SPONSOR_MULT * kotlin.math.sqrt(c.capacity / Economy.baseCap[c.tier - 1].toDouble()) * 0.7
        val bs = pickBrands(c, 3)
        namingOffersF = ArrayList(bs.mapIndexed { i, b -> NamingDeal(b.name, (base * listOf(1.2, 1.0, 0.9)[i] * brandMult(b.tier)).toInt(), listOf(23, 46, 69)[i]) })
        return OfferResult(true, "Tienes 3 ofertas por el nombre del estadio.")
    }

    fun chooseNaming(index: Int): OfferResult {
        val o = namingOffers()
        if (o.isEmpty()) return OfferResult(false, "No hay ofertas.")
        if (namingF != null) return OfferResult(false, "Ya tienes un patrocinador del estadio.")
        val d = o[index.coerceIn(0, o.size - 1)]
        namingF = NamingDeal(d.brand, d.weekly, d.weeksLeft)
        namingOffersF = ArrayList()
        log("🏟 Tu estadio pasa a llamarse ${stadiumName()} (${money(d.weekly)}/sem).")
        return OfferResult(true, "Tu estadio se llamará ${stadiumName()}.")
    }

    // ------------------------------------------------------------------ trofeos

    private var trophiesF: ArrayList<TrophyWin>? = null
    private var trophyQueueF: ArrayList<TrophyWin>? = null
    private var cupBonusSeason = 0

    /** Vitrina: trofeos ganados. En partidas antiguas se reconstruye una vez desde el historial. */
    fun trophies(): List<TrophyWin> {
        if (trophiesF == null) {
            val l = ArrayList<TrophyWin>()
            for (s in history) {
                if (s.champion == userClub.name) l.add(trophyOfLeague(s.tier, s.season, s.prize.toLong()))
                if (s.cupResult.startsWith("¡Campe")) l.add(TrophyWin(2, "Campeón de Copa", Countries.cupName(country), s.season, 0L))
            }
            trophiesF = l
        }
        return trophiesF!!
    }
    fun pendingTrophy(): TrophyWin? = trophyQueueF?.firstOrNull()
    fun popTrophy() { trophyQueueF?.let { if (it.isNotEmpty()) it.removeAt(0) } }

    private fun trophyOfLeague(tier: Int, season: Int, prize: Long) =
        TrophyWin(if (tier == 1) 0 else 1, "Campeón de ${divName(tier)}", "Liga · división $tier", season, prize)

    private fun awardTrophy(t: TrophyWin) {
        trophies() // asegura la lista
        (trophiesF!!).add(t)
        val q = trophyQueueF ?: ArrayList<TrophyWin>().also { trophyQueueF = it }
        q.add(t)
        addCoachXp(if (t.kind <= 2) 150 else 60)
        log("🏆 ¡${t.title}! Premio: ${money(t.prize)}.")
    }

    // ------------------------------------------------------------------ ligas de otros países

    private var foreignF: ArrayList<ForeignLeague>? = null

    /** Jornadas de liga ya jugadas esta temporada. */
    private fun leagueRoundsPlayed(): Int = if (!careerStarted) 0 else calendar.take(slotIndex).count { !it.isCup }

    fun foreignCountries(): List<Country> = Countries.all.filter { it.id != country }

    /** Liga de otro país, puesta al día con la jornada actual. */
    fun foreignLeague(countryId: Int, fullSeason: Boolean = false): ForeignLeague? {
        if (countryId == country || Countries.get(countryId) == null) return null
        val list = foreignF ?: ArrayList<ForeignLeague>().also { foreignF = it }
        val fl = list.firstOrNull { it.countryId == countryId } ?: ForeignLeague(countryId, season, worldPackF?.get(countryId)).also { list.add(it) }
        fl.sync(season, if (fullSeason) ForeignLeague.ROUNDS else leagueRoundsPlayed())
        return fl
    }

    // ------------------------------------------------------------------ copas internacionales de clubes

    private var intlF: ArrayList<IntlCup>? = null
    private var intlNoteF: String? = null
    var intlTitles = 0; private set
    fun intlCups(): List<IntlCup> = intlF ?: emptyList()

    /** Estimación con la tabla actual: 0 = Copa Élite (top 4 de la 1ª división), 1 = Copa Desafío (invitado). */
    fun intlProjected(): Int {
        if (!careerStarted || fired) return 1
        if (userClub.tier != 1) return 1
        val rank = standings(1).indexOfFirst { it.clubId == userClubId }
        return if (rank in 0..3) 0 else 1
    }

    private class IT(val club: Club, val flag: String) {
        var pts = 0; var gf = 0; var ga = 0
        val gd get() = gf - ga
    }

    private fun intlClub(nat: Int, idx: Int, level: Double, r: java.util.Random, used: HashSet<String>, forcedName: String? = null, forcedLogo: Int = 0): Club {
        val c = Countries.get(nat)
        var name: String
        var tries = 0
        do {
            name = if (c != null) Countries.clubName(c, c.places[r.nextInt(c.places.size)], c.prefixes[r.nextInt(c.prefixes.size)]) else "Club ${r.nextInt(900)}"
            tries++
        } while (name in used && tries < 30)
        if (forcedName != null) name = forcedName
        used.add(name)
        val club = Club(-10_000 - idx, name, 1)
        club.logo = forcedLogo
        val plan = listOf(Pos.GK to 3, Pos.DEF to 7, Pos.MID to 7, Pos.FWD to 5)
        var vid = -100_000 - idx * 100
        for ((pos, n) in plan) repeat(n) {
            val ovr = (level + r.nextGaussian() * 3.2).roundToInt().coerceIn(30, 92)
            val nm = c?.let { cc -> cc.first[r.nextInt(cc.first.size)] + " " + cc.last[r.nextInt(cc.last.size)] } ?: "Jugador"
            val p = Player(vid--, nm, 21 + r.nextInt(13), pos, ovr, ovr, 0, 1, club.id)
            p.nat = nat
            club.players.add(p)
        }
        club.formation = Formation.values()[r.nextInt(Formation.values().size)]
        if (nat == country && natFormF > 0) { club.formation = natFormation(); club.style = natStyle() }
        return club
    }

    fun playIntl() {
        if (!careerStarted) return
        for (k in 0..1) playIntlCup(k)
        playWorldCup()
    }

    // ------------------------------------------------------------------ Copa Mundial de Campeones

    var worldTitles = 0; private set

    /** ¿Con la tabla de hoy serías campeón de liga (clasificado directo a la Copa Mundial de Campeones)? */
    fun worldProjected(): Boolean {
        if (!careerStarted || fired || userClub.tier != 1) return false
        return standings(1).firstOrNull()?.clubId == userClubId
    }

    fun worldCups(): List<IntlCup> = intlCups().filter { it.kind == 2 }

    /** Sorteo pendiente de mostrar (solo si juegas la copa). */
    fun worldDrawPending(): IntlCup? = intlCups().lastOrNull { it.kind == 2 && it.userIn && !it.drawSeen }
    fun worldDrawSeen() { intlCups().filter { it.kind == 2 }.forEach { it.drawSeen = true } }

    /** Cruce de octavos del usuario: [rival, "casa"/"fuera"]; null si no juega. */
    fun worldUserPair(cup: IntlCup): Pair<String, String>? {
        val me = userClub.name
        for (s in cup.teams) {
            val a = s.substringBefore("|"); val b = s.substringAfter("|")
            if (a.endsWith(" $me")) return b to "casa"
            if (b.endsWith(" $me")) return a to "fuera"
        }
        return null
    }

    /** Copa Mundial de Campeones: 14 campeones de liga (el tuyo, real) + campeones de la Élite y del Desafío. Eliminatoria directa desde octavos. */
    private fun playWorldCup() {
        val cup = IntlCup(2, season)
        val r = java.util.Random(season * 130363L + clubs.size * 31L)
        val flagHome = Countries.flag(country)
        val me = userClub
        val t1 = standings(1).map { clubs[it.clubId] }
        val champ = t1.first()
        val viaElite = intlCups().lastOrNull { it.kind == 0 && it.season == season }?.userFinish == "Campeón"
        val viaChal = intlCups().lastOrNull { it.kind == 1 && it.season == season }?.userFinish == "Campeón"
        val base = t1.take(4).map { teamStrength(it) }.average().let { if (it.isNaN()) Economy.tierMean[0] else it }
        val used = HashSet<String>(clubs.map { it.name })
        val teams = ArrayList<IT>()
        teams.add(IT(champ, flagHome))
        val others = Countries.all.filter { it.id != country }.shuffled(java.util.Random(season * 104729L + country)).take(13)
        for ((i, c) in others.withIndex()) {
            val offset = java.util.Random(c.id * 7919L + 2).nextGaussian() * 2.0
            val fl = foreignLeague(c.id, true)
            val ch = fl?.table(1)?.firstOrNull()
            // el campeón de la liga de ese país es el que juega (con su nombre y su nivel)
            teams.add(IT(intlClub(c.id, 40 + i, if (fl != null && ch != null) fl.str[ch] + 1.5 + base - Economy.tierMean[0] else base + 1.0 + offset + r.nextGaussian() * 1.5, r, used, fl?.names?.getOrNull(ch ?: -1), fl?.logo(ch ?: -1) ?: 0), Countries.flag(c.id)))
        }
        var wild = 0
        fun wildcard(userIn: Boolean) {
            if (userIn && !champ.isUser && teams.none { it.club.isUser }) teams.add(IT(me, flagHome))
            else {
                val c = others[r.nextInt(others.size)]
                teams.add(IT(intlClub(c.id, 60 + wild, base - 0.5 + r.nextGaussian() * 1.5, r, used), Countries.flag(c.id)))
            }
            wild++
        }
        wildcard(viaElite); wildcard(viaChal)
        cup.userIn = teams.any { it.club.isUser }

        val byStr = teams.sortedByDescending { teamStrength(it.club) }
        val seeds = byStr.take(8).shuffled(r); val rest = byStr.drop(8).shuffled(r)
        val r16 = List(8) { seeds[it] to rest[it] }
        fun nm(t: IT) = t.club.name
        for ((a, c) in r16) cup.teams.add("${a.flag} ${nm(a)}|${c.flag} ${nm(c)}")

        val scorers = HashMap<String, Int>()
        val myIds = me.players.map { it.id }.toSet()
        val b = rewardBase(false)
        var stage = 0; var prize = 0.0
        if (cup.userIn) prize += b * 1.0
        fun match(a: IT, c: IT, tag: String): IT {
            val res = Sim.play(sheet(a.club), sheet(c.club), rnd, true)
            if (a.club.isUser || c.club.isUser) userPlayedF = true
            val all = HashMap<Int, Player>(); for (p in a.club.players + c.club.players) all[p.id] = p
            for ((pid, mins) in res.minutes) if (mins > 0 && pid in myIds) all[pid]?.let { p ->
                p.xp += 6
                if (p.xp >= 100 && p.ovr < p.pot) { p.xp -= 100; p.ovr += 1 }
                if (p.ovr >= p.pot) p.xp = min(p.xp, 99)
            }
            for (gl in res.goals) all[gl.scorerId]?.let { p -> val key = "${p.name} (${if (p.clubId == a.club.id) nm(a) else nm(c)})"; scorers[key] = (scorers[key] ?: 0) + 1 }
            val pen = if (res.penHome >= 0) " (pen. ${res.penHome}-${res.penAway})" else ""
            cup.lines.add("$tag: ${a.flag} ${nm(a)} ${res.homeGoals}-${res.awayGoals} ${nm(c)} ${c.flag}$pen")
            if (a.club.isUser || c.club.isUser) cup.userMatches++
            return if (res.homeWon) a else c
        }
        val w16 = r16.map { (a, c) -> match(a, c, "Octavos") }
        if (w16.any { it.club.isUser }) { stage = 1; prize += b * 2.0 }
        val wq = List(4) { match(w16[it * 2], w16[it * 2 + 1], "Cuartos") }
        if (wq.any { it.club.isUser }) { stage = 2; prize += b * 4.0 }
        val s1 = match(wq[0], wq[1], "Semifinal"); val s2 = match(wq[2], wq[3], "Semifinal")
        if (s1.club.isUser || s2.club.isUser) { stage = 3; prize += b * 6.0 }
        val fin = match(s1, s2, "Final")
        val runner = if (fin === s1) s2 else s1
        if (fin.club.isUser) { stage = 4; prize += b * 20.0 }
        cup.champion = "${fin.flag} ${nm(fin)}"; cup.runnerUp = "${runner.flag} ${nm(runner)}"
        cup.tables.add("Octavos: " + r16.joinToString(" · ") { "${nm(it.first)}-${nm(it.second)}" })
        cup.scorers.addAll(scorers.entries.sortedByDescending { it.value }.take(6).map { "${it.key}: ${it.value}" })
        cup.userFinish = if (!cup.userIn) "No participó" else when (stage) {
            4 -> "Campeón"; 3 -> "Finalista"; 2 -> "Semifinales"; 1 -> "Cuartos de final"; else -> "Octavos de final"
        }
        if (cup.userIn) {
            val total = (prize * boosts.prize).toLong()
            cup.prize = total
            me.money += total; me.seasonPrize += total.toInt()
            addCoachXp(20 + stage * 15)
            if (stage == 4) {
                worldTitles++
                awardTrophy(TrophyWin(9, "Campeón de la Copa Mundial de Campeones", "Los mejores clubes del planeta", season, total))
            }
        }
        val lst = ArrayList(intlCups()); lst.add(cup); while (lst.size > 24) lst.removeAt(0)
        intlF = lst
        log("🌍 ${cup.title}: campeón ${cup.champion}." + (if (cup.userIn) " Tu club: ${cup.userFinish} (+${money(cup.prize)})." else ""))
        if (cup.userIn) intlNoteF = (intlNoteF?.let { "$it · " } ?: "") + "${cup.title}: ${cup.userFinish} (+${money(cup.prize)})"
    }

    private fun playIntlCup(kind: Int) {
        val cup = IntlCup(kind, season)
        val r = java.util.Random(season * 104729L + kind * 977L + clubs.size)
        val flagHome = Countries.flag(country)
        val me = userClub
        // clasificados del país (clubes reales)
        val t1 = standings(1).map { clubs[it.clubId] }
        val elite = t1.take(4)
        val userInElite = elite.any { it.isUser }
        val dom = ArrayList<Club>()
        if (kind == 0) dom.addAll(elite)
        else {
            val lower = ArrayList<Club>()
            val tabs = (2..4).map { t -> standings(t).map { clubs[it.clubId] } }
            for (i in 0 until 3) for (tb in tabs) tb.getOrNull(i)?.let { if (!it.isUser) lower.add(it) }
            if (!userInElite) dom.add(me)
            // mezcla de 2º a 4º nivel: 2 por división primero, luego el resto del orden
            val first = ArrayList<Club>(); val second = ArrayList<Club>()
            for (tb in tabs) { tb.filter { !it.isUser }.take(2).forEach { first.add(it) }; tb.filter { !it.isUser }.drop(2).take(1).forEach { second.add(it) } }
            for (x in first + second) if (dom.size < 6 && x !in dom) dom.add(x)
            if (dom.size < 6) for (x in lower) if (dom.size < 6 && x !in dom) dom.add(x)
        }
        cup.userIn = dom.any { it.isUser }
        val domRef = dom.filter { !it.isUser }.ifEmpty { dom }
        val base = domRef.map { teamStrength(it) }.average().let { if (it.isNaN()) Economy.tierMean[if (kind == 0) 0 else 2] else it }
        // clubes extranjeros (virtuales) de los otros países
        val others = Countries.all.filter { it.id != country }.shuffled(r)
        val nForeign = 16 - dom.size
        val used = HashSet<String>(clubs.map { it.name })
        val teams = ArrayList<IT>()
        for (c in dom) teams.add(IT(c, flagHome))
        for (i in 0 until nForeign) {
            val nat = others[i % others.size].id
            val offset = java.util.Random(nat * 7919L + kind).nextGaussian() * 2.0
            val club = intlClub(nat, kind * 20 + i, base - 1.5 + offset + r.nextGaussian() * 1.5, r, used)
            teams.add(IT(club, Countries.flag(nat)))
        }
        // sorteo por bombos de fuerza
        val pots = teams.sortedByDescending { teamStrength(it.club) }.chunked(4).map { it.shuffled(rnd) }
        val groups = List(4) { gi -> pots.map { it[gi] } }
        for ((gi, g) in groups.withIndex()) g.forEach { cup.teams.add("Grupo ${'A' + gi}: ${it.flag} ${it.club.name}") }

        val scorers = HashMap<String, Int>()
        val myIds = me.players.map { it.id }.toSet()
        val b = rewardBase(false)
        val m = if (kind == 0) doubleArrayOf(1.0, 0.4, 2.0, 4.0, 8.0, 20.0) else doubleArrayOf(0.5, 0.2, 1.0, 2.0, 4.0, 10.0)
        var stage = 0
        var prize = 0.0
        fun nm(t: IT) = t.club.name

        fun match(a: IT, c: IT, ko: Boolean, tag: String): IT? {
            val res = Sim.play(sheet(a.club), sheet(c.club), rnd, ko)
            if (a.club.isUser || c.club.isUser) userPlayedF = true
            val all = HashMap<Int, Player>(); for (p in a.club.players + c.club.players) all[p.id] = p
            for ((pid, mins) in res.minutes) if (mins > 0 && pid in myIds) all[pid]?.let { p ->
                p.xp += 5
                if (p.xp >= 100 && p.ovr < p.pot) { p.xp -= 100; p.ovr += 1 }
                if (p.ovr >= p.pot) p.xp = min(p.xp, 99)
            }
            for (gl in res.goals) all[gl.scorerId]?.let { p -> val key = "${p.name} (${if (p.clubId == a.club.id) nm(a) else nm(c)})"; scorers[key] = (scorers[key] ?: 0) + 1 }
            a.gf += res.homeGoals; a.ga += res.awayGoals; c.gf += res.awayGoals; c.ga += res.homeGoals
            val pen = if (res.penHome >= 0) " (pen. ${res.penHome}-${res.penAway})" else ""
            cup.lines.add("$tag: ${a.flag} ${nm(a)} ${res.homeGoals}-${res.awayGoals} ${nm(c)} ${c.flag}$pen")
            if (a.club.isUser || c.club.isUser) cup.userMatches++
            return when { res.homeWon -> a; res.awayWon -> c; else -> null }
        }

        val sorted = ArrayList<List<IT>>()
        for ((gi, g) in groups.withIndex()) {
            val name = "${'A' + gi}"
            for (i in 0 until 4) for (j in i + 1 until 4) {
                val a = g[i]; val c = g[j]
                val w = match(a, c, false, "Grupo $name")
                if (w == null) { a.pts++; c.pts++; if (a.club.isUser || c.club.isUser) prize += b * m[1] }
                else { w.pts += 3; if (w.club.isUser) prize += b * m[0] }
            }
            val s = g.sortedWith(compareByDescending<IT> { it.pts }.thenByDescending { it.gd }.thenByDescending { it.gf }.thenBy { rnd.nextInt() })
            cup.tables.add("Grupo $name: " + s.joinToString(" · ") { "${it.flag} ${nm(it)} ${it.pts} pts" })
            sorted.add(s)
        }
        val qf = listOf(sorted[0][0] to sorted[1][1], sorted[2][0] to sorted[3][1], sorted[1][0] to sorted[0][1], sorted[3][0] to sorted[2][1])
        if (qf.any { it.first.club.isUser || it.second.club.isUser }) { stage = 1; prize += b * m[2] }
        val qw = qf.map { match(it.first, it.second, true, "Cuartos")!! }
        if (qw.any { it.club.isUser }) { stage = 2; prize += b * m[3] }
        val s1 = match(qw[0], qw[1], true, "Semifinal")!!
        val s2 = match(qw[2], qw[3], true, "Semifinal")!!
        if (s1.club.isUser || s2.club.isUser) { stage = 3; prize += b * m[4] }
        val fin = match(s1, s2, true, "Final")!!
        val runner = if (fin === s1) s2 else s1
        if (fin.club.isUser) { stage = 4; prize += b * m[5] }
        cup.champion = "${fin.flag} ${nm(fin)}"; cup.runnerUp = "${runner.flag} ${nm(runner)}"
        cup.scorers.addAll(scorers.entries.sortedByDescending { it.value }.take(6).map { "${it.key}: ${it.value}" })
        cup.userFinish = if (!cup.userIn) "No participó" else when (stage) {
            4 -> "Campeón"; 3 -> "Finalista"; 2 -> "Semifinales"; 1 -> "Cuartos de final"; else -> "Fase de grupos"
        }
        if (cup.userIn) {
            val total = (prize * boosts.prize).toLong()
            cup.prize = total
            me.money += total; me.seasonPrize += total.toInt()
            if (stage == 4) {
                intlTitles++
                awardTrophy(TrophyWin(6 + kind, "Campeón de la ${cup.title}", "Copa internacional de clubes", season, total))
            }
        }
        val lst = ArrayList(intlCups()); lst.add(cup); while (lst.size > 24) lst.removeAt(0)
        intlF = lst
        log("🌐 ${cup.title}: campeón ${cup.champion}." + (if (cup.userIn) " Tu club: ${cup.userFinish} (+${money(cup.prize)})." else ""))
        if (cup.userIn) intlNoteF = (intlNoteF?.let { "$it · " } ?: "") + "${cup.title}: ${cup.userFinish} (+${money(cup.prize)})"
    }

    // ------------------------------------------------------------------ copas de selecciones

    private var nationsF: ArrayList<NationsCup>? = null
    fun nationsCups(): List<NationsCup> = nationsF ?: emptyList()
    fun nationsActive() = country != 0
    /** Temporada de la próxima copa y si es Mundial (cada 4 temporadas). */
    fun nextNationsIsWorld() = season % 4 == 0
    private fun natPos(c: Club) = c.players

    /** Convocatoria: los mejores de cada puesto con esa nacionalidad (todas las divisiones); si faltan, se completa con jugadores virtuales. */
    private fun nationalClub(nat: Int, homeLevel: Double, r: java.util.Random): Club {
        val club = Club(-1 - nat, Countries.get(nat)?.name ?: "Selección", 1)
        val nc = natCountry()
        val pool = clubs.flatMap { it.players }.filter { it.nat == nat }
        val offset = java.util.Random(nat * 7919L).nextGaussian() * 2.5
        val level = if (nat == nc) homeLevel else homeLevel + offset - 2.0
        val plan = listOf(Pos.GK to 3, Pos.DEF to 7, Pos.MID to 7, Pos.FWD to 5)
        var vid = -1000 * (nat + 1)
        val squad = ArrayList<Player>()
        for ((pos, n) in plan) {
            val called = if (nat == nc) callUpPlayers().filter { it.pos == pos }.take(n) else emptyList()
            val rest = pool.filter { it.pos == pos && it !in called && (nat == nc || it.ovr >= level - 6) }.sortedByDescending { it.ovr }
            val real = called + rest.take(n - called.size)
            squad.addAll(real)
            repeat(n - real.size) {
                val ovr = (level + r.nextGaussian() * 3.5).roundToInt().coerceIn(35, 92)
                val nm = Countries.get(nat)?.let { c -> c.first[r.nextInt(c.first.size)] + " " + c.last[r.nextInt(c.last.size)] } ?: "Jugador"
                val p = Player(vid--, nm, 22 + r.nextInt(12), pos, ovr, ovr, 0, 1, club.id)
                p.nat = nat
                squad.add(p)
            }
        }
        club.players.addAll(squad)
        club.formation = if (nat == nc && hasNatTactics()) natFormation() else Formation.values()[r.nextInt(Formation.values().size)]
        if (nat == nc && natStyleF > 0) club.style = natStyle()
        return club
    }

    fun playNations() {
        if (!nationsActive() || !careerStarted) return
        val kinds = ArrayList<Int>(); kinds.add(0); if (season % 4 == 0) kinds.add(1)
        for (k in kinds) playNationsCup(k)
    }

    private class NT(val nat: Int, val club: Club) { var pts = 0; var gf = 0; var ga = 0; var w = 0; var d = 0; var l = 0
        val gd get() = gf - ga }

    private fun playNationsCup(kind: Int) {
        val cup = NationsCup(kind, season)
        val rs = java.util.Random(season * 7919L + kind * 53L + country)
        val nTeams = if (kind == 1) 12 else 6
        val nc = natCountry()
        cup.managedNat = nc
        val ids = listOf(nc) + Countries.all.map { it.id }.filter { it != nc }.shuffled(rs).take(nTeams - 1)
        val topXI = (if (nc == country) clubs.flatMap { it.players }.filter { it.nat == country } else callUpPool()).sortedByDescending { it.ovr }.take(11)
        val homeLevel = if (topXI.isEmpty()) natLevel(nc) else topXI.map { it.ovr }.average()
        val r = java.util.Random(season * 1009L + kind * 31L + clubs.size)
        val teams = ids.map { NT(it, nationalClub(it, homeLevel, r)) }.shuffled(rnd)
        val gCount = nTeams / 3
        val grp = (0 until gCount).map { teams.subList(it * 3, it * 3 + 3) }
        cup.groups = grp.map { g -> g.map { it.nat } }
        val scorers = HashMap<String, Int>()
        val played = HashMap<Int, Int>()          // jugador real -> partidos
        val tg = HashMap<Int, Int>(); val ta = HashMap<Int, Int>(); val tm = HashMap<Int, Int>(); val tcs = HashMap<Int, Int>()
        val pobj = HashMap<Int, Player>()
        fun nm(t: NT) = t.club.name
        fun fl(t: NT) = Countries.flag(t.nat)

        fun match(a: NT, b: NT, ko: Boolean, tag: String): NT? {
            val res = Sim.play(sheet(a.club), sheet(b.club), rnd, ko)
            val all = HashMap<Int, Player>(); for (p in a.club.players + b.club.players) all[p.id] = p
            for ((pid, mins) in res.minutes) {
                val p = all[pid] ?: continue
                if (mins > 0) {
                    tm[pid] = (tm[pid] ?: 0) + 1; pobj[pid] = p
                    if (p.pos == Pos.GK && mins >= 45) {
                        val conceded = if (a.club.players.contains(p)) res.awayGoals else res.homeGoals
                        if (conceded == 0) tcs[pid] = (tcs[pid] ?: 0) + 1
                    }
                }
                if (mins > 0 && p.clubId >= 0 && pid >= 0) {
                    played[pid] = (played[pid] ?: 0) + 1
                    p.caps++
                    p.fitness = max(0, (p.fitness - mins * 0.18).roundToInt())
                }
            }
            for ((pid, weeks) in res.injuries) all[pid]?.let { if (pid >= 0 && weeks + 1 > it.injured) it.injured = min(weeks + 1, 8) }
            for (gl in res.goals) {
                all[gl.scorerId]?.let { p -> pobj[p.id] = p; tg[p.id] = (tg[p.id] ?: 0) + 1
                    val key = "${p.name} (${Countries.get(p.nat)?.name ?: ""})"; scorers[key] = (scorers[key] ?: 0) + 1 }
                if (gl.assistId >= 0) all[gl.assistId]?.let { p -> pobj[p.id] = p; ta[p.id] = (ta[p.id] ?: 0) + 1 }
            }
            a.gf += res.homeGoals; a.ga += res.awayGoals; b.gf += res.awayGoals; b.ga += res.homeGoals
            val pen = if (res.penHome >= 0) " (pen. ${res.penHome}-${res.penAway})" else ""
            cup.lines.add("$tag: ${fl(a)} ${nm(a)} ${res.homeGoals}-${res.awayGoals} ${nm(b)} ${fl(b)}$pen")
            return when { res.homeWon -> a; res.awayWon -> b; else -> null }
        }

        fun group(g: List<NT>, name: String): List<NT> {
            for (i in 0 until 3) for (j in i + 1 until 3) {
                val a = g[i]; val b = g[j]
                val w = match(a, b, false, "Grupo $name")
                if (w == null) { a.pts++; b.pts++; a.d++; b.d++ } else { w.pts += 3; w.w++; (if (w === a) b else a).l++ }
            }
            val sorted = g.sortedWith(compareByDescending<NT> { it.pts }.thenByDescending { it.gd }.thenByDescending { it.gf }.thenBy { rnd.nextInt() })
            cup.tables.add("Grupo $name: " + sorted.joinToString(" · ") { "${fl(it)} ${nm(it)} ${it.pts} pts" })
            return sorted
        }
        val letters = "ABCD"
        val st = grp.mapIndexed { i, g -> group(g, letters[i].toString()) }
        val quarter = HashSet<Int>(); val semi = HashSet<Int>()
        val s1: NT; val s2: NT
        if (kind == 1) {
            for (s in st) { quarter.add(s[0].nat); quarter.add(s[1].nat) }
            val q1 = match(st[0][0], st[1][1], true, "Cuartos")!!
            val q2 = match(st[1][0], st[0][1], true, "Cuartos")!!
            val q3 = match(st[2][0], st[3][1], true, "Cuartos")!!
            val q4 = match(st[3][0], st[2][1], true, "Cuartos")!!
            for (q in listOf(q1, q2, q3, q4)) semi.add(q.nat)
            s1 = match(q1, q3, true, "Semifinal")!!
            s2 = match(q2, q4, true, "Semifinal")!!
        } else {
            for (s in st) { semi.add(s[0].nat); semi.add(s[1].nat) }
            s1 = match(st[0][0], st[1][1], true, "Semifinal")!!
            s2 = match(st[1][0], st[0][1], true, "Semifinal")!!
        }
        val fin = match(s1, s2, true, "Final")!!
        val runner = if (fin === s1) s2 else s1
        cup.champion = fin.nat; cup.runnerUp = runner.nat
        cup.userNationFinish = when {
            fin.nat == nc -> "Campeón"
            runner.nat == nc -> "Finalista"
            semi.contains(nc) -> "Semifinales"
            quarter.contains(nc) -> "Cuartos"
            else -> "Fase de grupos"
        }
        cup.scorers.addAll(scorers.entries.sortedByDescending { it.value }.take(6).map { "${it.key}: ${it.value}" })
        natAwards(cup, pobj, tg, ta, tm, tcs, fin.nat, runner.nat, semi)

        // efectos en los jugadores reales de tu club
        val b = rewardBase(false)
        val champNat = cup.champion
        var bonus = 0L
        for (p in userClub.players) {
            val n = played[p.id] ?: continue
            cup.myCallups.add(intArrayOf(p.id, p.nat, n)); cup.myNames.add(p.name)
            val xpGain = 20 * n + (if (p.nat == champNat) 60 else 0)
            p.xp += xpGain
            while (p.xp >= 100 && p.ovr < p.pot) { p.xp -= 100; p.ovr += 1 }
            if (p.ovr >= p.pot) p.xp = min(p.xp, 99)
            p.mood = (p.mood + 3 + (if (p.nat == champNat) 6 else 0)).coerceIn(-50, 30)
            val pay = (b * 0.12 * n * (if (kind == 1) 3 else 1)).toLong()
            bonus += pay
        }
        // premio de cesión por jugador convocado
        userClub.money += bonus; cup.bonus = bonus
        // cargo de seleccionador: sueldo de la federación, experiencia y prestigio
        val fin2 = cup.userNationFinish
        val mult = when (fin2) { "Campeón" -> 1.0; "Finalista" -> 0.6; "Semifinales" -> 0.4; "Cuartos" -> 0.25; else -> 0.15 }
        val fed = (b * 0.25 * mult * (if (kind == 1) 3 else 1)).toLong()
        userClub.money += fed; cup.bonus += fed
        addCoachXp(when (fin2) { "Campeón" -> 60; "Finalista" -> 35; "Semifinales" -> 20; "Cuartos" -> 10; else -> 5 })
        if (fin2 == "Campeón") { hypeDev = (hypeDev + 3).coerceIn(-50, 50); pushMsg(0, "🏆", "¡Campeón con ${Countries.get(nc)?.name}!", "Ganaste la ${cup.title} como seleccionador de ${Countries.get(nc)?.name}. La federación te paga ${money(fed)} y tu prestigio como técnico sube.") }
        val lst = ArrayList(nationsCups()); lst.add(cup); while (lst.size > 8) lst.removeAt(0)
        nationsF = lst
        val champName = Countries.get(champNat)?.name ?: ""
        log("🌍 ${cup.title}: campeón ${Countries.flag(champNat)} $champName." +
            (if (cup.myCallups.isNotEmpty()) " Tus convocados: ${cup.myNames.joinToString(", ")} (+${money(bonus)} de cesión)." else " Ningún jugador de tu club fue convocado."))
    }

    // ------------------------------------------------------------------ árbol de habilidades del técnico

    var coachXp = 0L; private set
    private var skillsF: IntArray? = null
    private fun skills(): IntArray { var s = skillsF; if (s == null) { s = IntArray(6); skillsF = s }; return s }
    fun skillLevel(i: Int): Int = skills().getOrElse(i) { 0 }
    private fun skillSpent(): Int = skills().sumOf { it * (it + 1) / 2 }
    fun skillPoints(): Int = (coachXp / 100).toInt() - skillSpent()
    fun skillCost(i: Int): Int = skillLevel(i) + 1
    fun skillXpToNext(): Int = (100 - coachXp % 100).toInt()
    fun skillMaxed(i: Int) = skillLevel(i) >= 5
    fun addCoachXp(n: Int) { if (careerStarted) coachXp += n }
    fun upgradeSkill(i: Int): OfferResult {
        if (i !in 0..5) return OfferResult(false, "Habilidad inválida")
        if (skillMaxed(i)) return OfferResult(false, "Ya está al máximo.")
        val c = skillCost(i)
        if (skillPoints() < c) return OfferResult(false, "Necesitas $c punto${if (c > 1) "s" else ""} de técnico.")
        skills()[i]++
        return OfferResult(true, "${SKILLS[i].name} sube al nivel ${skills()[i]}.")
    }

    // ------------------------------------------------------------------ estadísticas del equipo

    private var statLogF: ArrayList<IntArray>? = null
    private fun statLog(): ArrayList<IntArray> { var l = statLogF; if (l == null) { l = ArrayList(); statLogF = l }; return l }

    private fun recordStats(res: MatchResult, userHome: Boolean, cup: Boolean, won: Boolean, lost: Boolean) {
        val gf = if (userHome) res.homeGoals else res.awayGoals; val ga = if (userHome) res.awayGoals else res.homeGoals
        val sf = if (userHome) res.homeShots else res.awayShots; val sa = if (userHome) res.awayShots else res.homeShots
        val poss = if (userHome) res.homePossession else 100 - res.homePossession
        val l = statLog()
        l.add(intArrayOf(season, if (userHome) 1 else 0, gf, ga, sf, sa, poss, if (cup) 1 else 0, if (won) 1 else if (lost) 2 else 0))
        while (l.size > 40) l.removeAt(0)
    }

    /** Promedios de tus últimos `last` partidos (home: 1 casa, 0 fuera, -1 todos). */
    fun teamStats(last: Int = 10, home: Int = -1): TeamStats? {
        val l = statLog().filter { home < 0 || it[1] == home }.takeLast(last)
        if (l.isEmpty()) return null
        val n = l.size.toDouble()
        return TeamStats(l.size, l.count { it[8] == 1 }, l.count { it[8] == 0 }, l.count { it[8] == 2 },
            l.sumOf { it[2] } / n, l.sumOf { it[3] } / n, l.sumOf { it[4] } / n, l.sumOf { it[5] } / n, l.sumOf { it[6] } / n, l.count { it[3] == 0 })
    }
    fun statMatches(): Int = statLog().size

    // ------------------------------------------------------------------ gira de pretemporada

    private var preSeason = 0
    private var preSharp = 0
    private var preLogF: ArrayList<String>? = null
    fun preseasonAvailable(): Boolean = careerStarted && !fired && preSeason != season && slotIndex == 0
    fun preseasonLog(): List<String> = preLogF ?: emptyList()
    fun preseasonSharp(): Int = preSharp

    fun preseasonOptions(): List<PreOpt> {
        val r = java.util.Random(season * 977L + userClubId)
        val nats = Countries.all.map { it.id }.shuffled(r).take(3)
        val diffs = listOf(-8, -3, 2)
        val labels = listOf("Rivales asequibles", "Rivales parejos", "Rivales duros")
        return nats.mapIndexed { i, n -> PreOpt(n, diffs[i], labels[i], (Economy.scale[userClub.tier - 1] * 3500 * (1 + i * 0.5)).toLong()) }
    }

    private fun friendlyClub(nat: Int, level: Double, r: java.util.Random, idx: Int): Club {
        val c = Countries.get(nat)!!
        val club = Club(-9000 - idx, Countries.clubName(c, c.places[r.nextInt(c.places.size)], c.prefixes[r.nextInt(c.prefixes.size)]), 1)
        var vid = -700000 - idx * 100
        for ((pos, n) in listOf(Pos.GK to 2, Pos.DEF to 6, Pos.MID to 6, Pos.FWD to 4)) repeat(n) {
            val ovr = (level + r.nextGaussian() * 3.5).roundToInt().coerceIn(35, 92)
            val p = Player(vid--, c.first[r.nextInt(c.first.size)] + " " + c.last[r.nextInt(c.last.size)], 21 + r.nextInt(12), pos, ovr, ovr, 0, 1, club.id)
            p.nat = nat
            club.players.add(p)
        }
        club.formation = Formation.values()[r.nextInt(Formation.values().size)]
        return club
    }

    fun playPreseason(idx: Int): OfferResult {
        if (!preseasonAvailable()) return OfferResult(false, "La gira solo se puede hacer antes del primer partido de la temporada.")
        val opt = preseasonOptions().getOrNull(idx) ?: return OfferResult(false, "Destino no válido")
        if (userClub.money - blockedMoney() < opt.cost) return OfferResult(false, "No tienes fondos (${money(opt.cost)}).")
        userClub.money -= opt.cost
        val level = userClub.players.sortedByDescending { it.ovr }.take(11).map { it.ovr }.average() + opt.level
        val r = java.util.Random(season * 31L + idx)
        val lines = ArrayList<String>()
        var w = 0; var d = 0; var income = 0L
        for (k in 0 until 3) {
            val opp = friendlyClub(opt.nat, level, r, k)
            val res = Sim.play(sheet(userClub), sheet(opp), rnd, false)
            val won = res.homeWon; val draw = res.isDraw
            if (won) w++ else if (draw) d++
            lines.add("${Countries.flag(opt.nat)} ${opp.name}: ${res.homeGoals}-${res.awayGoals}" + if (won) " ✅" else if (draw) " 🤝" else " ❌")
            for ((pid, mins) in res.minutes) userClub.players.firstOrNull { it.id == pid }?.let { p ->
                if (mins > 0) {
                    p.xp += 12
                    while (p.xp >= 100 && p.ovr < p.pot) { p.xp -= 100; p.ovr += 1 }
                    if (p.ovr >= p.pot) p.xp = min(p.xp, 99)
                    p.mood = (p.mood + (if (won) 4 else if (draw) 2 else 0)).coerceIn(-50, 30)
                }
            }
            for ((pid, weeks) in res.injuries) userClub.players.firstOrNull { it.id == pid }?.let { if (rnd.nextDouble() < 0.5) hurt(it, min(3, weeks + 1)) }
            income += (expectedGate() * 0.6).toLong()
        }
        userClub.money += income
        preSeason = season
        preSharp = (w * 2 + d).coerceAtMost(6)
        val log = ArrayList<String>(lines)
        log.add("Balance: $w G ${d} E ${3 - w - d} P · gastos ${money(opt.cost)}, taquilla ${money(income)}")
        preLogF = log
        log("🌍 Gira de pretemporada por ${Countries.get(opt.nat)?.name}: $w G $d E ${3 - w - d} P")
        addCoachXp(10 + w * 5)
        return OfferResult(true, "Gira terminada: $w victorias, $d empates." + if (preSharp > 0) " Tu equipo llega afinado a los primeros $preSharp partidos." else "")
    }

    // ------------------------------------------------------------------ objetivos extra de la directiva

    private var objSeason = 0
    private var objA = 0
    private var objB = 0
    private var objHomeLoss = 0
    private var objClassic = 0
    private var objYouth0 = 0
    private var objMoney0 = 0L

    private fun ensureObj() {
        if (objSeason == season || userClubId < 0 || !careerStarted) return
        val r = java.util.Random(season * 131L + objectiveRank * 17L + userClubId)
        val types = ArrayList<Int>(listOf(0, 1, 3, 4, 5, 6)); if (rival() != null) types.add(2)
        types.shuffle(r)
        objA = types[0]; objB = types[1]
        objSeason = season; objHomeLoss = 0; objClassic = 0; objYouth0 = youthPromoted; objMoney0 = userClub.money
    }

    private fun objLimit() = if (objectiveRank <= 3) 0 else if (objectiveRank <= 6) 1 else 2
    private fun objYouthN() = if (objectiveRank <= 3) 1 else 2
    private fun objGoals() = (18 * (1.55 - 0.09 * objectiveRank)).roundToInt()
    private fun objConc() = (18 * (0.7 + 0.09 * objectiveRank)).roundToInt()
    private fun objWins() = (18 * (0.62 - 0.045 * objectiveRank)).roundToInt()
    private fun objReward(): Long = awardBase() * 2

    private fun objState(type: Int, st: Standing?, final: Boolean): ExtraObj {
        val rw = "+${money(objReward())} y +4 de confianza"
        return when (type) {
            0 -> { val l = objLimit()
                ExtraObj("🏠", if (l == 0) "No perder ningún partido de liga en casa" else "Perder como máximo $l partidos de liga en casa",
                    "$objHomeLoss derrota${if (objHomeLoss == 1) "" else "s"} en casa", if (objHomeLoss > l) 2 else if (final) 1 else 0, rw) }
            1 -> { val n = objYouthN(); val d = youthPromoted - objYouth0
                ExtraObj("🌱", "Subir $n juvenil${if (n > 1) "es" else ""} de la cantera al primer equipo", "$d de $n", if (d >= n) 1 else if (final) 2 else 0, rw) }
            2 -> ExtraObj("🔥", "Ganar el clásico", if (objClassic > 0) "¡Ganado!" else "Pendiente", if (objClassic > 0) 1 else if (final) 2 else 0, rw)
            3 -> { val t = objGoals(); val v = st?.gf ?: 0
                ExtraObj("⚽", "Marcar al menos $t goles en la liga", "$v de $t", if (v >= t) 1 else if (final) 2 else 0, rw) }
            4 -> { val t = objConc(); val v = st?.ga ?: 0
                ExtraObj("🧱", "Encajar como máximo $t goles en la liga", "$v de $t", if (v > t) 2 else if (final) 1 else 0, rw) }
            5 -> { val t = objWins(); val v = st?.won ?: 0
                ExtraObj("✅", "Ganar al menos $t partidos de liga", "$v de $t", if (v >= t) 1 else if (final) 2 else 0, rw) }
            else -> { val d = userClub.money - objMoney0
                ExtraObj("💰", "Terminar la temporada con más caja que al empezar", (if (d >= 0) "+" else "") + money(d), if (final) (if (d >= 0) 1 else 2) else 0, rw) }
        }
    }

    /** Objetivos extra de esta temporada (la directiva los fija al empezar). */
    fun extraObjectives(): List<ExtraObj> {
        ensureObj()
        if (objSeason != season) return emptyList()
        val st = standings(userClub.tier).firstOrNull { it.clubId == userClubId }
        return listOf(objState(objA, st, false), objState(objB, st, false))
    }

    private fun evalObjectives(tab: List<Standing>, notes: MutableList<String>) {
        ensureObj()
        if (objSeason != season) return
        val st = tab.firstOrNull { it.clubId == userClubId }
        for (t in listOf(objA, objB)) {
            val o = objState(t, st, true)
            if (o.status == 1) {
                userClub.money += objReward(); userClub.seasonBonus += objReward().toInt()
                if (boardConfidence > 0) boardConfidence = (boardConfidence + 4).coerceIn(0, 100)
                notes.add("🎯 Objetivo cumplido: ${o.text} · +${money(objReward())}")
                addCoachXp(60)
            } else notes.add("❌ Objetivo no cumplido: ${o.text}")
        }
    }

    // ------------------------------------------------------------------ premios individuales

    private var awardsF: ArrayList<SeasonAwards>? = null
    private var natBoostF: HashMap<Int, Double>? = null
    /** Premios individuales que han ganado jugadores de tu club. */
    var awardCount = 0; private set
    fun awardHistory(): List<SeasonAwards> = awardsF ?: emptyList()

    private class Cand(val p: Player, val club: String, val mine: Boolean, val bonus: Double, val f: Double) {
        val score: Double get() = (perf(p) + bonus) * f
        val goalsW: Double get() = p.goals * f
        companion object {
            fun perf(p: Player): Double = p.goals * 2.2 + p.assists * 1.4 +
                (if (p.pos == Pos.GK) p.cs * 2.2 - p.conc * 0.35 else 0.0) + (p.ovr - 60) * 0.5
        }
    }

    private fun entryOf(kind: Int, icon: String, title: String, scope: String, c: Cand, stat: String) =
        AwardEntry(kind, icon, title, scope, c.p.name, c.club, c.p.nat, stat, c.p.id, c.mine)

    private fun natAwards(cup: NationsCup, pobj: Map<Int, Player>, tg: Map<Int, Int>, ta: Map<Int, Int>, tm: Map<Int, Int>,
                          tcs: Map<Int, Int>, champ: Int, runner: Int, semi: Set<Int>) {
        val out = ArrayList<AwardEntry>()
        val scope = "${cup.title} T${cup.season}"
        val mineIds = userClub.players.map { it.id }.toSet()
        fun club(p: Player) = (Countries.get(p.nat)?.name ?: "Selección")
        fun add(icon: String, title: String, p: Player, stat: String) =
            out.add(AwardEntry(0, icon, title, scope, p.name, club(p), p.nat, stat, p.id, mineIds.contains(p.id)))
        val ps = pobj.values.filter { (tm[it.id] ?: 0) >= 2 }
        val top = ps.filter { (tg[it.id] ?: 0) > 0 }.sortedWith(compareByDescending<Player> { tg[it.id] ?: 0 }.thenByDescending { ta[it.id] ?: 0 }.thenBy { tm[it.id] ?: 9 }).firstOrNull()
        if (top != null) add("👟", "Bota de Oro del torneo", top, "${tg[top.id]} goles")
        fun tscore(p: Player): Double {
            val team = when { p.nat == champ -> 10.0; p.nat == runner -> 6.0; semi.contains(p.nat) -> 3.0; else -> 0.0 }
            return (tg[p.id] ?: 0) * 3.0 + (ta[p.id] ?: 0) * 2.0 + (if (p.pos == Pos.GK) (tcs[p.id] ?: 0) * 2.5 else 0.0) + p.ovr * 0.25 + team
        }
        val mvp = ps.maxByOrNull { tscore(it) }
        if (mvp != null) add("⭐", "Mejor jugador del torneo", mvp, "${tg[mvp.id] ?: 0} goles · ${ta[mvp.id] ?: 0} asist.")
        val gk = ps.filter { it.pos == Pos.GK }.maxByOrNull { (tcs[it.id] ?: 0) * 3.0 + it.ovr * 0.2 + (if (it.nat == champ) 4.0 else 0.0) }
        if (gk != null) add("🧤", "Mejor portero del torneo", gk, "${tcs[gk.id] ?: 0} porterías a cero")
        val yg = ps.filter { it.age <= 21 }.maxByOrNull { tscore(it) }
        if (yg != null) add("🌱", "Mejor joven del torneo", yg, "${yg.age} años")
        cup.awards = out
        val w = if (cup.kind == 1) 1.5 else 1.0
        val nb = natBoostF ?: HashMap<Int, Double>().also { natBoostF = it }
        for (p in pobj.values) if (p.id >= 0) {
            var x = 0.0
            if (p.nat == champ) x += 3.0
            if (mvp != null && p.id == mvp.id) x += 6.0
            if (top != null && p.id == top.id) x += 3.0
            if (x > 0) nb[p.id] = (nb[p.id] ?: 0.0) + x * w
        }
    }

    private fun awardBase(): Long = (Economy.prize[userClub.tier - 1] / 10.0).toLong()

    /** Efectos de un premio ganado por un jugador de tu club. */
    private fun rewardAward(e: AwardEntry, level: Int, notes: MutableList<String>) {
        val p = userClub.players.firstOrNull { it.id == e.pid } ?: return
        val base = awardBase()
        val prize = when (level) { 3 -> base * 3; 2 -> base * 3 / 2; 1 -> base / 2; else -> base / 5 }
        userClub.money += prize; userClub.seasonPrize += prize.toInt()
        p.awards++
        p.mood = (p.mood + (if (level >= 2) 15 else 8)).coerceIn(-50, 30)
        p.xp += if (level >= 2) 50 else 25
        while (p.xp >= 100 && p.ovr < p.pot) { p.xp -= 100; p.ovr += 1 }
        if (p.ovr >= p.pot) p.xp = min(p.xp, 99)
        if (level >= 2) userClub.reputation = (userClub.reputation + (if (level == 3) 2 else 1)).coerceIn(1, 100)
        awardCount++
        addCoachXp(if (level >= 2) 40 else 15)
        notes.add("🏅 ${p.name}: ${e.title} (${e.scope}) · +${money(prize)}")
        pushPress("🏅", "${p.name}: ${e.title}", "${e.scope}. ${e.stat}. Premio para el club: ${money(prize)}.")
        if (level == 3) awardTrophy(TrophyWin(8, "${e.title}: ${p.name}", e.scope, season, prize))
    }

    private fun computeAwards(tables: Map<Int, List<Standing>>, userTier: Int, notes: MutableList<String>) {
        if (awardsF?.any { it.season == season } == true) return
        val sa = SeasonAwards(season)
        val rankOf = HashMap<Int, Int>()
        for ((_, tab) in tables) tab.forEachIndexed { i, st -> rankOf[st.clubId] = i + 1 }
        val fTier = doubleArrayOf(1.0, 0.88, 0.76, 0.64)
        val minApps = 6
        fun cands(c: Club) = c.players.filter { it.apps >= minApps }.map {
            Cand(it, c.name, c.isUser, (TEAMS - (rankOf[c.id] ?: TEAMS)) * 0.9, fTier[c.tier - 1]) }
        val boost = natBoostF ?: HashMap()
        val mine = ArrayList<Pair<AwardEntry, Int>>()
        fun put(level: Int, e: AwardEntry) { sa.entries.add(e); if (e.mine) mine.add(e to level) }

        // ---- mundo
        val real = clubs.flatMap { cands(it) }
        val top1 = real.filter { it.f == 1.0 }
        val topG = max(12, top1.maxOfOrNull { it.p.goals } ?: 12)
        val topA = max(8, top1.maxOfOrNull { it.p.assists } ?: 8)
        val virt = ArrayList<Cand>()
        var vid = -900000
        for (c in Countries.all) {
            if (c.id == country) continue
            for ((pos, n) in listOf(Pos.GK to 1, Pos.DEF to 2, Pos.MID to 2, Pos.FWD to 2)) repeat(n) {
                val ovr = (Economy.tierMean[0] + 6 + gauss() * 4.5).roundToInt().coerceIn(55, 92)
                val age = if (rnd.nextDouble() < 0.18) 19 + rnd.nextInt(3) else 23 + rnd.nextInt(10)
                val p = Player(vid--, c.first[rnd.nextInt(c.first.size)] + " " + c.last[rnd.nextInt(c.last.size)], age, pos, ovr, ovr, 0, 1, -1)
                p.nat = c.id; p.apps = 14 + rnd.nextInt(5)
                when (pos) {
                    Pos.FWD -> { p.goals = (topG * (0.55 + rnd.nextDouble() * 0.6)).toInt(); p.assists = (topA * (0.3 + rnd.nextDouble() * 0.5)).toInt() }
                    Pos.MID -> { p.goals = (topG * (0.15 + rnd.nextDouble() * 0.35)).toInt(); p.assists = (topA * (0.5 + rnd.nextDouble() * 0.6)).toInt() }
                    Pos.DEF -> { p.goals = rnd.nextInt(4); p.assists = rnd.nextInt(5) }
                    else -> { p.cs = 4 + rnd.nextInt(8); p.conc = 8 + rnd.nextInt(12) }
                }
                val club = Countries.clubName(c, c.places[rnd.nextInt(c.places.size)], c.prefixes[rnd.nextInt(c.prefixes.size)])
                virt.add(Cand(p, club, false, rnd.nextDouble() * 8.0, 1.0))
            }
        }
        val world = real + virt
        fun wscore(c: Cand) = c.score + (boost[c.p.id] ?: 0.0)
        fun natTag(c: Cand) = Countries.flag(c.p.nat)
        val bo = world.maxByOrNull { wscore(it) }
        if (bo != null) put(3, entryOf(0, "🏆", "Balón de Oro", "Mundo", bo, "${bo.p.goals} goles · ${bo.p.assists} asist."))
        val bota = world.filter { it.p.goals > 0 }.maxWithOrNull(compareBy<Cand> { it.goalsW }.thenBy { it.p.assists }.thenBy { -it.p.apps })
        if (bota != null) put(3, entryOf(0, "👟", "Bota de Oro (máximo goleador)", "Mundo", bota, "${bota.p.goals} goles"))
        val glove = world.filter { it.p.pos == Pos.GK }.maxByOrNull { wscore(it) }
        if (glove != null) put(3, entryOf(0, "🧤", "Guante de Oro (mejor portero)", "Mundo", glove, "${glove.p.cs} porterías a cero"))
        val asi = world.filter { it.p.assists > 0 }.maxWithOrNull(compareBy<Cand> { it.p.assists * it.f }.thenBy { it.p.goals })
        if (asi != null) put(2, entryOf(0, "🎯", "Máximo asistente", "Mundo", asi, "${asi.p.assists} asistencias"))
        val kop = world.filter { it.p.age <= 21 }.maxByOrNull { wscore(it) }
        if (kop != null) put(2, entryOf(0, "🌱", "Mejor joven", "Mundo", kop, "${kop.p.age} años"))
        // equipo ideal 4-3-3
        val used = HashSet<Int>()
        for ((pos, n, lbl) in listOf(Triple(Pos.GK, 1, "POR"), Triple(Pos.DEF, 4, "DEF"), Triple(Pos.MID, 3, "MED"), Triple(Pos.FWD, 3, "DEL")))
            for (c in world.filter { it.p.pos == pos }.sortedByDescending { wscore(it) }.take(n))
                if (used.add(c.p.id)) put(0, entryOf(1, lbl, "Equipo ideal del año", "Mundo", c, "${c.p.ovr} de media"))

        // ---- ligas
        val tiers = if (userTier == 1) listOf(1) else listOf(1, userTier)
        for (t in tiers) {
            val scope = divName(t)
            val cs = clubs.filter { it.tier == t }.flatMap { cands(it) }
            if (cs.isEmpty()) continue
            val lv = if (t == 1) 1 else 1
            cs.filter { it.p.goals > 0 }.maxWithOrNull(compareBy<Cand> { it.p.goals }.thenBy { it.p.assists }.thenBy { -it.p.apps })
                ?.let { put(lv, entryOf(0, "👟", "Pichichi (máximo goleador)", scope, it, "${it.p.goals} goles")) }
            cs.filter { it.p.assists > 0 }.maxWithOrNull(compareBy<Cand> { it.p.assists }.thenBy { it.p.goals })
                ?.let { put(lv, entryOf(0, "🎯", "Máximo asistente", scope, it, "${it.p.assists} asistencias")) }
            cs.filter { it.p.pos == Pos.GK }.maxByOrNull { it.score }
                ?.let { put(lv, entryOf(0, "🧤", "Mejor portero", scope, it, "${it.p.cs} porterías a cero · ${it.p.conc} goles en contra")) }
            cs.maxByOrNull { it.score }
                ?.let { put(lv, entryOf(0, "⭐", "Mejor jugador de la liga", scope, it, "${it.p.goals} goles · ${it.p.assists} asist.")) }
            cs.filter { it.p.age <= 21 }.maxByOrNull { it.score }
                ?.let { put(lv, entryOf(0, "🌱", "Mejor joven", scope, it, "${it.p.age} años")) }
            val u = HashSet<Int>()
            for ((pos, n, lbl) in listOf(Triple(Pos.GK, 1, "POR"), Triple(Pos.DEF, 4, "DEF"), Triple(Pos.MID, 3, "MED"), Triple(Pos.FWD, 3, "DEL")))
                for (c in cs.filter { it.p.pos == pos }.sortedByDescending { it.score }.take(n))
                    if (u.add(c.p.id)) put(0, entryOf(1, lbl, "Equipo de la temporada", scope, c, "${c.p.ovr} de media"))
        }
        // ---- selecciones
        for (cup in nationsCups()) if (cup.season == season) cup.awards?.forEach { e -> put(if (cup.kind == 1) 2 else 1, e) }

        // efectos en jugadores reales (los de la IA solo suman el premio a su ficha)
        val winners = sa.entries.filter { it.kind == 0 && it.pid >= 0 && !it.mine }
        for (e in winners) clubs.firstNotNullOfOrNull { cl -> cl.players.firstOrNull { it.id == e.pid } }?.let { it.awards++ }
        for ((e, lvl) in mine) rewardAward(e, lvl, notes)
        val bt = sa.entries.firstOrNull { it.title == "Balón de Oro" }
        val bg = sa.entries.firstOrNull { it.title.startsWith("Bota de Oro (") }
        val gl = sa.entries.firstOrNull { it.title.startsWith("Guante de Oro") }
        if (bt != null) pushPress("🌍", "Balón de Oro $season: ${bt.winner}", "${Countries.flag(bt.nat)} ${bt.winner} (${bt.club}) es el mejor jugador del mundo." +
            (bg?.let { " Bota de Oro: ${it.winner} (${it.stat})." } ?: "") + (gl?.let { " Guante de Oro: ${it.winner}." } ?: ""))
        if (bt != null) notes.add("🌍 Balón de Oro $season: ${bt.winner} (${bt.club})" + (if (bt.mine) " — ¡de tu club!" else ""))
        val lst = awardsF ?: ArrayList<SeasonAwards>().also { awardsF = it }
        lst.add(sa); while (lst.size > 24) lst.removeAt(0)
        natBoostF = null
    }
}
