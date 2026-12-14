package com.example.misterfc.engine

import java.io.Serializable
import kotlin.math.PI
import kotlin.math.cos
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
    val history = ArrayList<SeasonSummary>()
    var sponsorOffers = ArrayList<Sponsor>()
        private set
    var totalUserMatches = 0
        private set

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
    fun runDue(now: Long = System.currentTimeMillis(), maxSlots: Int = 23): CatchUp? {
        if (!careerStarted || fired || !autoMode || intervalMs <= 0 || nextSlotAt <= 0L || now < nextSlotAt) return null
        val reports = ArrayList<MatchReport>()
        var summary: SeasonSummary? = null
        var n = 0
        while (!fired && now >= nextSlotAt && n < maxSlots) {
            applyBoosts(nextSlotAt)
            val w = advance()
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
    fun advanceNow(now: Long = System.currentTimeMillis()): WeekReport {
        applyBoosts(now)
        val w = advance()
        if (autoMode) nextSlotAt = now + intervalMs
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

    internal fun generateWorld() {
        val places = Names.places.shuffled(rnd)
        for (id in 0 until TEAMS * 4) {
            val tier = id / TEAMS + 1
            val c = Club(id, Names.prefixes.random(rnd) + " " + places[id], tier)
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
        val name = Names.first.random(rnd) + " " + Names.last.random(rnd)
        val p = Player(nextPlayerId++, name, age, pos, ovr, pot, 0, 1 + rnd.nextInt(3), clubId)
        p.wage = Economy.wageFor(p)
        return p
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
        val pos = Pos.values()[weighted(doubleArrayOf(1.0, 3.0, 3.0, 2.0))]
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

    fun slotLabel(s: Slot): String = if (s.isCup) "Copa · " + Cup.roundNames[s.round] else "Liga · Jornada ${s.round + 1}"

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

    private fun lineScore(p: Player, slot: Pos) = Sim.eff(p, slot, p.fitness.toDouble())

    fun autoXI(club: Club, formation: Formation): MutableList<Player> {
        val slots = formation.slots()
        val avail = club.players.filter { it.available }
        val pool = (if (avail.size >= 11) avail else club.players.sortedBy { if (it.available) 0 else 1 }).toMutableList()
        val chosen = arrayOfNulls<Player>(11)
        for (pos in listOf(Pos.GK, Pos.FWD, Pos.MID, Pos.DEF)) {
            val idxs = slots.indices.filter { slots[it] == pos }
            val cands = pool.filter { it.pos == pos }.sortedByDescending { lineScore(it, pos) }
            var k = 0
            for (i in idxs) if (k < cands.size) { chosen[i] = cands[k]; pool.remove(cands[k]); k++ }
        }
        for (i in 0 until 11) if (chosen[i] == null) {
            val best = pool.maxByOrNull { lineScore(it, slots[i]) }
            if (best != null) { chosen[i] = best; pool.remove(best) }
        }
        return chosen.filterNotNull().toMutableList()
    }

    /** Alineación del usuario: respeta sus elecciones válidas y rellena huecos. */
    fun resolveLineup(club: Club): MutableList<Player> {
        if (!club.isUser) return autoXI(club, club.formation)
        val slots = club.formation.slots()
        val used = HashSet<Int>()
        val chosen = arrayOfNulls<Player>(11)
        for (i in 0 until 11) {
            val p = club.players.firstOrNull { it.id == club.lineup[i] }
            if (p != null && p.available && used.add(p.id)) chosen[i] = p
        }
        val rest = club.players.filter { it.available && it.id !in used }.toMutableList()
        for (i in 0 until 11) if (chosen[i] == null) {
            val best = rest.maxByOrNull { lineScore(it, slots[i]) }
                ?: club.players.firstOrNull { it.id !in used } ?: continue
            chosen[i] = best; rest.remove(best); used.add(best.id)
        }
        val res = chosen.filterNotNull().toMutableList()
        for (i in 0 until 11) club.lineup[i] = if (i < res.size) res[i].id else -1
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

    private fun sheet(c: Club): TeamSheet {
        val xi = resolveLineup(c)
        val slots = c.formation.slots()
        while (slots.size > xi.size) slots.removeAt(slots.size - 1)
        return TeamSheet(c, xi, slots, benchFor(c, xi), c.formation, c.style, c.autoSubs, c.intensity.injury)
    }

    fun setFormation(f: Formation) {
        val c = userClub
        c.formation = f
        c.lineup = IntArray(11) { -1 }
        resolveLineup(c)
    }

    fun setStyle(s: Style) { userClub.style = s }

    fun setLineupSlot(slot: Int, playerId: Int) {
        val c = userClub
        val prev = c.lineup.indexOf(playerId)
        if (prev >= 0) c.lineup[prev] = c.lineup[slot]
        c.lineup[slot] = playerId
    }

    fun resetLineup() {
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
        val fill = (base + (fs - 0.5) * 0.2 - priceEff).coerceIn(0.12, 1.0)
        return (c.capacity * fill).toInt()
    }

    private fun playFixture(fx: Fixture, cup: Boolean, comp: String, roundName: String): MatchReport? {
        val home = clubs[fx.home]
        val away = clubs[fx.away]
        val hs = sheet(home)
        val aw = sheet(away)
        for (c in listOf(home, away)) for (p in c.players) if (p.suspended > 0) p.suspended--
        val res = Sim.play(hs, aw, rnd, cup)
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
        for (id in res.yellowIds) byId[id]?.let { it.yellows++; if (it.yellows % 4 == 0) it.suspended += 1 }
        for (id in res.redIds) byId[id]?.let { it.suspended += 1 + rnd.nextInt(3) }
        for ((id, weeks) in res.injuries) byId[id]?.let { if (weeks + 1 > it.injured) it.injured = weeks + 1 }

        fun mark(c: Club, ch: Char) { c.form.add(ch); if (c.form.size > 10) c.form.removeAt(0) }
        when {
            res.homeWon -> { mark(home, 'W'); mark(away, 'L') }
            res.awayWon -> { mark(away, 'W'); mark(home, 'L') }
            else -> { mark(home, 'D'); mark(away, 'D') }
        }
        if (res.homeWon) home.sponsor?.let { home.money += it.winBonus; home.seasonBonus += it.winBonus }
        if (res.awayWon) away.sponsor?.let { away.money += it.winBonus; away.seasonBonus += it.winBonus }

        val att = attendance(home)
        val gate = (att * home.ticketPrice * (if (home.isUser) boosts.gate else 1.0)).toInt()
        home.money += gate
        home.seasonGate += gate

        if (!home.isUser && !away.isUser) return null
        matchesSinceAd++
        totalUserMatches++
        val names = HashMap<Int, String>()
        for (p in byId.values) names[p.id] = p.name
        val rep = MatchReport(comp, roundName, home.name, away.name, home.isUser, res, att, gate, names)
        val score = "${res.homeGoals}-${res.awayGoals}" + (if (res.penHome >= 0) " (pen. ${res.penHome}-${res.penAway})" else "")
        log("$roundName: ${home.name} $score ${away.name}")
        return rep
    }

    fun advance(): WeekReport {
        check(careerStarted) { "Carrera no iniciada" }
        check(!fired) { "Has sido despedido" }
        val slot = calendar[slotIndex]
        val label = slotLabel(slot)
        var userReport: MatchReport? = null
        if (!slot.isCup) {
            for (t in 1..4) for (fx in fixtures[t]!![slot.round]) {
                val rep = playFixture(fx, false, "Liga", label)
                if (rep != null) userReport = rep
            }
        } else {
            val alive = ArrayList(cup.alive)
            alive.shuffle(rnd)
            val fxs = ArrayList<Fixture>()
            var i = 0
            while (i + 1 < alive.size) { fxs.add(Fixture(alive[i], alive[i + 1])); i += 2 }
            val winners = ArrayList<Int>()
            for (fx in fxs) {
                val rep = playFixture(fx, true, "Copa", label)
                if (rep != null) userReport = rep
                winners.add(fx.winner)
                val w = clubs[fx.winner]
                val cp = (Economy.cupPrize[slot.round] * (if (w.isUser) boosts.prize else 1.0)).toInt()
                w.money += cp
                w.seasonPrize += cp
            }
            cup.history.add(fxs)
            cup.alive = winners
            if (slot.round == 4 && winners.size == 1) {
                cup.winnerId = winners[0]
                clubs[winners[0]].cups++
                log("${clubs[winners[0]].name} gana la Copa")
            }
        }
        weeklyUpdate()
        slotIndex++
        var summary: SeasonSummary? = null
        if (slotIndex >= calendar.size) summary = endSeason()
        return WeekReport(label, userReport, summary, adDue)
    }

    // ------------------------------------------------------------------ semana: finanzas, entrenamiento, mercado

    private fun weeklyUpdate() {
        for (c in clubs) {
            val income = (c.sponsor?.weekly ?: 0) + Economy.tv[c.tier - 1]
            val wages = c.players.sumOf { it.wage }
            val upkeep = Economy.upkeep(c)
            c.money += (income - wages - upkeep).toLong()
            c.lastIncome = income; c.lastWages = wages; c.lastUpkeep = upkeep

            val sp = c.sponsor
            if (sp != null) {
                sp.weeksLeft--
                if (sp.weeksLeft <= 0) {
                    if (c.isUser) {
                        c.sponsor = null
                        sponsorOffers = ArrayList(sponsorOffersFor(c))
                        log("Tu patrocinador terminó el contrato. Elige uno nuevo en Club > Patrocinio.")
                    } else c.sponsor = sponsorOffersFor(c)[1]
                }
            }
            for (p in c.players) {
                p.fitness = min(100, p.fitness + c.intensity.recovery)
                if (p.injured > 0) p.injured--
            }
            train(c)
            if (!c.isUser) {
                maintainSquad(c)
                if (c.money < 0) c.money = 0
            }
        }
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
            if (c.isUser) g *= boosts.trainingXp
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

    private fun marketWeek() {
        if (!careerStarted) return
        val uc = userClub
        val iter = offers.iterator()
        while (iter.hasNext()) {
            val o = iter.next()
            o.weeksLeft--
            if (o.weeksLeft <= 0 || uc.players.none { it.id == o.playerId }) iter.remove()
        }
        if (offers.size >= 6) return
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

    // ------------------------------------------------------------------ mercado (acciones del usuario)

    fun money(v: Number): String {
        val x = v.toLong()
        val a = Math.abs(x)
        val s = when {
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
        if (p.clubId == userClubId) return p.pot..p.pot
        val err = max(0, 12 - 3 * userClub.scoutLevel)
        if (err == 0) return p.pot..p.pot
        val off = ((p.id * 37) % (err + 1)) - err / 2
        val c = p.pot + off
        return max(p.ovr, c - err)..min(99, c + err)
    }

    fun marketSearch(pos: Pos?, maxPrice: Int, minOvr: Int, maxAge: Int): List<Player> {
        val l = ArrayList<Player>()
        for (c in clubs) if (!c.isUser) for (p in c.players)
            if ((pos == null || p.pos == pos) && p.ovr >= minOvr && p.age <= maxAge && askingPrice(p) <= maxPrice) l.add(p)
        return l.sortedByDescending { it.ovr }.take(80)
    }

    fun freeAgentSearch(pos: Pos?): List<Player> =
        freeAgents.filter { pos == null || it.pos == pos }.sortedByDescending { it.ovr }.take(60)

    private fun transfer(p: Player, to: Club, fee: Int, contract: Int) {
        val from = if (p.clubId >= 0) clubs[p.clubId] else null
        if (from != null) {
            from.players.remove(p)
            from.money += fee
            for (i in 0 until 11) if (from.lineup[i] == p.id) from.lineup[i] = -1
        }
        freeAgents.remove(p)
        to.money -= fee
        p.clubId = to.id
        p.listedPrice = 0
        p.contract = contract
        p.wage = Economy.wageFor(p)
        to.players.add(p)
        offers.removeAll { it.playerId == p.id }
    }

    fun makeOffer(playerId: Int, fee: Int): OfferResult {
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

    fun signFreeAgent(playerId: Int): OfferResult {
        val p = freeAgents.firstOrNull { it.id == playerId } ?: return OfferResult(false, "Ya no está disponible")
        val uc = userClub
        if (uc.players.size >= 30) return OfferResult(false, "Plantilla llena (máx. 30).")
        freeAgents.remove(p)
        p.clubId = uc.id; p.contract = 2; p.wage = Economy.wageFor(p)
        uc.players.add(p)
        log("Fichaste al agente libre ${p.name}")
        return OfferResult(true, "${p.name} firma por 2 temporadas (sueldo ${money(p.wage)}/sem).")
    }

    fun listPlayer(playerId: Int, price: Int) { findPlayer(playerId)?.let { if (it.clubId == userClubId) it.listedPrice = max(0, price) } }

    fun respondOffer(offerId: Int, accept: Boolean): OfferResult {
        val o = offers.firstOrNull { it.id == offerId } ?: return OfferResult(false, "La oferta ya no está vigente")
        if (!accept) { offers.remove(o); return OfferResult(true, "Oferta rechazada") }
        val uc = userClub
        val p = uc.players.firstOrNull { it.id == o.playerId } ?: run { offers.remove(o); return OfferResult(false, "El jugador ya no está") }
        if (uc.players.size <= 16) return OfferResult(false, "No puedes quedarte con menos de 16 jugadores.")
        val buyer = clubs[o.fromClubId]
        if (buyer.money < o.fee) { offers.remove(o); return OfferResult(false, "El comprador ya no tiene fondos") }
        transfer(p, buyer, o.fee, 3)
        log("Vendiste a ${p.name} a ${buyer.name} por ${money(o.fee)}")
        return OfferResult(true, "Vendido por ${money(o.fee)}")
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

    // ------------------------------------------------------------------ club: instalaciones, finanzas

    fun canUpgrade(f: Facility): Boolean = Economy.level(userClub, f) < f.maxLevel

    fun upgrade(f: Facility): OfferResult {
        val c = userClub
        if (!canUpgrade(f)) return OfferResult(false, "Ya está al nivel máximo.")
        val cost = Economy.upgradeCost(c, f)
        if (c.money < cost) return OfferResult(false, "No tienes fondos (${money(cost)}).")
        c.money -= cost
        when (f) {
            Facility.STADIUM -> { c.stadiumLevel++; c.capacity = (c.capacity * 1.2).toInt() }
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
        val base = Economy.sponsorBase[c.tier - 1] * (0.7 + c.reputation / 125.0)
        val names = Names.sponsors.shuffled(rnd)
        return listOf(
            Sponsor(names[0], (base * 1.15).toInt(), 12, (base * 0.6).toInt()),
            Sponsor(names[1], base.toInt(), 23, (base * 0.25).toInt()),
            Sponsor(names[2], (base * 0.9).toInt(), 46, 0)
        )
    }

    fun chooseSponsor(index: Int): OfferResult {
        if (sponsorOffers.isEmpty() || userClub.sponsor != null) return OfferResult(false, "No hay ofertas pendientes")
        val s = sponsorOffers[index.coerceIn(0, sponsorOffers.size - 1)]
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
        val promoted = (newTier[uc.id] ?: oldTier) < oldTier
        val relegated = (newTier[uc.id] ?: oldTier) > oldTier
        val met = userRank <= objectiveRank
        var delta = if (met) 10 else -(10 + 2 * (userRank - objectiveRank))
        if (promoted) delta += 8
        if (relegated) delta -= 10
        if (uc.money < 0) {
            delta -= 10
            notes.add("Las finanzas están en números rojos: la directiva está preocupada.")
        }
        delta = delta.coerceIn(-35, 25)
        boardConfidence = (boardConfidence + delta).coerceIn(0, 100)
        val cupRes = cupResultOfUser()
        if (cupRes.startsWith("¡Campeón")) { uc.money += 10_000; notes.add("Bonus de la directiva por ganar la copa: €10k") }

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
            p.progress = 0.0; p.goals = 0; p.assists = 0; p.apps = 0; p.yellows = 0
            p.fitness = 100; p.injured = 0; p.suspended = 0
        }
        for (c in clubs) {
            val it = c.players.iterator()
            while (it.hasNext()) {
                val p = it.next()
                var leave = false
                if (p.age >= 35 && rnd.nextDouble() < min(0.9, (p.age - 34) * 0.3)) {
                    leave = true
                    if (c.isUser) notes.add("${p.name} (${p.age}) se retira del fútbol.")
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

        // cantera
        val ycount = 3
        val newYouth = ArrayList<String>()
        repeat(ycount) {
            val pos = Pos.values()[weighted(doubleArrayOf(0.6, 2.0, 2.0, 1.6))]
            val ovr = 28 + uc.youthLevel * 3 + rnd.nextInt(-4, 7)
            val age = rnd.nextInt(16, 19)
            val p = Player(nextPlayerId++, Names.first.random(rnd) + " " + Names.last.random(rnd), age, pos,
                ovr, min(95, ovr + 18 + uc.youthLevel * 4 + rnd.nextInt(0, 15)), 0, 3, uc.id)
            p.wage = Economy.wageFor(p)
            p.youth = true
            uc.players.add(p)
            newYouth.add("${p.name} (${p.pos.label}, ${p.ovr})")
        }
        notes.add("Cantera: " + newYouth.joinToString())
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
        if (promoted) notes.add("¡Ascenso a la división ${uc.tier}!")
        if (relegated) notes.add("Descenso a la división ${uc.tier}.")

        val summary = SeasonSummary(
            season, oldTier, userRank, userPoints, champion, promoted, relegated, objectiveRank, met,
            delta, userPrize, cupRes, uc.tier, notes
        )
        history.add(summary)
        log("Temporada $season terminada: ${userRank}º en división $oldTier")

        for (c in clubs) if (!c.isUser) maintainSquad(c)
        season++
        slotIndex = 0
        offers.clear()
        if (boardConfidence <= 0) {
            fired = true
            log("La directiva te ha despedido.")
        } else setupSeason()
        return summary
    }
}
