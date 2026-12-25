package com.example.misterfc.engine

import java.io.Serializable
import java.util.Random
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Decisión que aparece de vez en cuando durante la temporada. */
class LegendEvent(val id: Int, val title: String, val text: String, val options: List<String>) : Serializable {
    companion object { private const val serialVersionUID = 1L }
}

/** Jugada clave de un partido importante. */
class LegendMoment(val minute: Int, val title: String, val text: String, val options: List<String>, val pcts: List<Int>, val kind: Int) : Serializable {
    companion object { private const val serialVersionUID = 1L }
}

/** Estado de un partido importante a medias. */
class LegendBig(
    val gf: Int, val ga: Int, val minutes: Int, val home: Boolean, val rival: String, val label: String, val kinds: IntArray
) : Serializable {
    var wc = false
    var idx = 0
    var extraG = 0
    var extraA = 0
    var extraTeamG = 0
    var concede = 0
    var ratingAdj = 0.0
    val notes = ArrayList<String>()
    companion object { private const val serialVersionUID = 1L }
}

/** Mundial con tu selección: grupos (3 partidos) y eliminatorias (octavos, cuartos, semifinal y final). */
class LegendWC(val nation: String, val flag: String, val str: Int, val year: Int) : Serializable {
    var played = 0
    var pts = 0
    var done = false
    var champion = false
    var result = ""
    var rSum = 0.0
    var rN = 0
    val log = ArrayList<String>()
    fun stageLabel(): String = when { played < 3 -> "Grupos · jornada ${played + 1}"; played == 3 -> "Octavos de final"; played == 4 -> "Cuartos de final"; played == 5 -> "Semifinal"; else -> "Final" }
    companion object { private const val serialVersionUID = 1L }
}

/** Oferta de contrato al final de la temporada (la primera es siempre la de tu club actual). */
class LegendOffer(
    val clubName: String, val countryId: Int, val tier: Int, val strength: Int, val wage: Int, val years: Int, val current: Boolean
) : Serializable {
    companion object { private const val serialVersionUID = 1L }
}

/**
 * Modo leyenda: la carrera de un futbolista desde los 17 años hasta el retiro.
 * Es independiente de tu club de mánager. Todo es inventado.
 */
class Legend(val name: String, val countryId: Int, val pos: Pos, seed: Long) : Serializable {
    companion object {
        private const val serialVersionUID = 1L
        const val MATCHES = 38
        private val partnerNames = listOf("Valeria", "Camila", "Lucía", "Mariana", "Sofía", "Daniela", "Andrea", "Paula", "Gabriel", "Nicolás", "Mateo", "Santiago")
        private val brands = listOf("Rayo Sport", "Titán Boots", "Kinetic", "Aurora Wear", "Volta Energy", "Nimbus", "Zenit Botines")
        const val FOCUS_REST = 5

        fun attrNames(pos: Pos): List<String> =
            if (pos == Pos.GK) listOf("Reflejos", "Saque", "Salida", "Colocación", "Físico")
            else listOf("Ritmo", "Disparo", "Pase", "Defensa", "Físico")

        fun weights(pos: Pos): DoubleArray = when (pos) {
            Pos.FWD -> doubleArrayOf(0.25, 0.35, 0.15, 0.05, 0.20)
            Pos.MID -> doubleArrayOf(0.15, 0.15, 0.35, 0.15, 0.20)
            Pos.DEF -> doubleArrayOf(0.15, 0.05, 0.15, 0.40, 0.25)
            Pos.GK -> doubleArrayOf(0.30, 0.05, 0.15, 0.40, 0.10)
        }

        fun fmt(v: Long): String {
            val x = v * Economy.UNIT
            val a = Math.abs(x)
            val s = when {
                a >= 1_000_000_000 -> String.format("%.2fB", a / 1_000_000_000.0)
                a >= 1_000_000 -> String.format("%.2fM", a / 1_000_000.0)
                a >= 10_000 -> String.format("%.1fk", a / 1000.0)
                else -> a.toString()
            }
            return (if (x < 0) "-" else "") + "€" + s
        }
    }

    private val rnd = Random(seed)
    var age = 17; private set
    var season = 1; private set
    val attr = IntArray(5)
    val train = IntArray(5)
    var pot = 80; private set
    var focus = 3
    var fame = 5; private set
    var morale = 70; private set
    var form = 60; private set
    var energy = 100; private set
    var injured = 0; private set

    var clubName = ""; private set
    var clubCountry = countryId; private set
    var tier = 3; private set
    var clubStr = 50; private set
    var wage = 0; private set
    var contract = 3; private set

    /** 0 = jugando la temporada, 1 = fin de temporada (elegir contrato), 2 = retirado. */
    var phase = 0; private set
    var matchNo = 0; private set
    var sApps = 0; private set
    var sGoals = 0; private set
    var sAssists = 0; private set
    var sRating = 0.0; private set
    var sPts = 0; private set
    var sW = 0; private set
    var sD = 0; private set
    var sL = 0; private set

    var apps = 0; private set
    var goals = 0; private set
    var assists = 0; private set
    var caps = 0; private set
    var leagues = 0; private set
    var cups = 0; private set
    var contTitles = 0; private set
    var intlTitles = 0; private set
    var balones = 0; private set
    var botas = 0; private set
    var mvps = 0; private set
    var money = 0L; private set
    var qualified = false; private set

    val log = ArrayList<String>()
    val history = ArrayList<String>()
    val trophies = ArrayList<String>()
    val summary = ArrayList<String>()
    val offers = ArrayList<LegendOffer>()
    var event: LegendEvent? = null; private set
    var lastMatch = ""; private set

    // vida personal, patrocinio y Mundial (campos nuevos: valores por defecto seguros para partidas antiguas)
    var partner: String? = null; private set
    /** 0 soltero, 1 pareja, 2 casado. */
    var rel = 0; private set
    var kids = 0; private set
    var bond = 0; private set
    var sponsor: String? = null; private set
    var sponsorPay = 0; private set
    var sponsorLeft = 0; private set
    var charity = 0; private set
    var wcPlayed = 0; private set
    var wcGoals = 0; private set
    var wc: LegendWC? = null; private set
    private var pendingName: String? = null
    private var lastRank = 0
    private var pendingMove = 0

    init {
        val target = 51 + rnd.nextInt(7)
        val w = weights(pos)
        for (i in 0 until 5) attr[i] = (target + (w[i] - 0.2) * 40 + rnd.nextInt(5) - 2).roundToInt().coerceIn(35, 80)
        pot = (76 + rnd.nextInt(15)).coerceAtLeast(ovr() + 8)
        pickClub(3, countryId)
        wage = baseWage()
        contract = 3
        note("Empiezas tu carrera en $clubName. ¡A por la leyenda!")
    }

    // ------------------------------------------------------------------ cálculos

    fun ovr(): Int {
        val w = weights(pos)
        var s = 0.0
        for (i in 0 until 5) s += attr[i] * w[i]
        return s.roundToInt().coerceIn(30, 99)
    }

    fun potStars(): Int = ((pot - 60) / 6).coerceIn(1, 6)

    fun avgRating(): Double = if (sApps == 0) 0.0 else sRating / sApps

    fun role(strength: Int = clubStr): String {
        val rel = ovr() - strength
        return when { rel >= 4 -> "Estrella"; rel >= -1 -> "Titular"; rel >= -6 -> "Rotación"; else -> "Suplente" }
    }

    private fun value(): Long {
        val pw = Economy.potentialWeight(age)
        val eff = ovr() + pw * max(0, pot - ovr())
        val ageF = if (age <= 25) 1.0 else if (age <= 29) 1.0 - 0.035 * (age - 25) else max(0.08, 0.86 - 0.16 * (age - 29))
        return max(2000L, (4000.0 * exp(0.105 * (eff - 40.0)) * ageF).toLong())
    }

    private fun baseWage(): Int = max(40, (value() * 0.012 / 10.0).roundToInt() * 10)

    fun marketValue(): Long = value()

    private fun note(s: String) { log.add(0, s); while (log.size > 40) log.removeAt(log.size - 1) }

    private fun <T> List<T>.pick(): T = this[rnd.nextInt(size)]

    private fun poisson(l: Double): Int {
        val lim = exp(-l); var k = 0; var p = 1.0
        do { k++; p *= rnd.nextDouble() } while (p > lim && k < 12)
        return k - 1
    }

    private fun pickClub(t: Int, country: Int) {
        val c = Countries.get(country) ?: Countries.all.first()
        clubCountry = c.id
        clubName = Countries.clubName(c, c.places.pick(), c.prefixes.pick())
        tier = t
        clubStr = (Economy.tierMean[t - 1] + rnd.nextGaussian() * 3.0).roundToInt()
    }

    // ------------------------------------------------------------------ temporada

    fun chooseFocus(f: Int) { focus = f.coerceIn(0, FOCUS_REST) }

    // ------------------------------------------------------------------ partidos importantes con jugadas clave

    /** Jugada decisiva de un partido importante: eliges cómo resolverla y cada opción tiene su probabilidad de éxito. */
    var moment: LegendMoment? = null; private set
    private var big: LegendBig? = null

    private fun bigLabelOf(n: Int): String? = when (n) { 12 -> "Clásico"; 24 -> "Duelo directo"; 38 -> "Última jornada"; else -> null }

    /** Etiqueta del próximo partido si es importante (para avisarte antes de jugarlo). */
    fun nextBigLabel(): String? = if (phase == 0 && matchNo < MATCHES) bigLabelOf(matchNo + 1) else null

    /** Título de la jugada pendiente: partido, rival y marcador provisional. */
    fun bigTitle(): String = big?.let { if (it.wc) "${it.label} · ${wc?.flag ?: ""} ${wc?.nation ?: ""} vs ${it.rival}" else "${it.label} · J$matchNo · ${if (it.home) "$clubName vs ${it.rival}" else "${it.rival} vs $clubName"}" } ?: ""

    fun bigScore(): String = big?.let { if (it.home) "${it.gf + it.extraTeamG}-${it.ga + it.concede}" else "${it.ga + it.concede}-${it.gf + it.extraTeamG}" } ?: ""

    private fun pct(x: Double): Int = x.roundToInt().coerceIn(8, 92)

    private fun buildMoment(kind: Int, minute: Int): LegendMoment {
        val a0 = attr[0]; val a1 = attr[1]; val a2 = attr[2]; val a3 = attr[3]; val a4 = attr[4]
        val fm = (form - 60) * 0.2
        val opts: List<String>; val p: List<Int>; val title: String; val text: String
        when (kind) {
            0 -> { title = "Mano a mano"; text = "Te quedas solo frente al portero. ¿Qué haces?"
                opts = listOf("Definir a ras de piso", "Regatear al portero", "Pasar al compañero"); p = listOf(pct(50 + (a1 - 60) * 0.6 + fm), pct(36 + (a0 - 60) * 0.6 + fm), pct(58 + (a2 - 60) * 0.5 + fm)) }
            1 -> { title = "¡Penal a favor!"; text = "Tomas la pelota. Todo el estadio te mira."
                opts = listOf("Esquina izquierda", "Al centro", "Cañonazo"); p = listOf(pct(72 + (a1 - 60) * 0.3), pct(66 + (a1 - 60) * 0.3), pct(78 + (a1 - 60) * 0.3 - (100 - energy) * 0.2)) }
            2 -> { title = "Tiro libre"; text = "Falta al borde del área, es tu especialidad."
                opts = listOf("Por encima de la barrera", "A ras de piso", "Pase corto al compañero"); p = listOf(pct(34 + (a1 - 60) * 0.5 + fm), pct(30 + (a1 - 60) * 0.5 + fm), pct(52 + (a2 - 60) * 0.4)) }
            3 -> { title = "Córner en contra"; text = "El rival cobra el córner y el balón viene hacia ti."
                opts = listOf("Marcar al hombre", "Defender en zona", "Salir al cruce"); p = listOf(pct(62 + (a3 - 60) * 0.5), pct(66 + (a3 - 60) * 0.4), pct(54 + (a3 - 60) * 0.7 + (a4 - 60) * 0.2)) }
            4 -> { title = "Duelo con el delantero"; text = "El delantero rival se te escapa. ¿Cómo lo paras?"
                opts = listOf("Entrada firme", "Aguantar la posición", "Anticiparte"); p = listOf(pct(56 + (a3 - 60) * 0.5 + (a4 - 60) * 0.2), pct(64 + (a3 - 60) * 0.4), pct(52 + (a3 - 60) * 0.6 + (a0 - 60) * 0.2)) }
            5 -> { title = "¡Penal en contra!"; text = "El rival patea el penal. Elige hacia dónde te lanzas."
                opts = listOf("Lanzarte a la izquierda", "Quedarte al centro", "Lanzarte a la derecha"); p = listOf(pct(30 + (a0 - 60) * 0.2), pct(24 + (a0 - 60) * 0.2), pct(30 + (a0 - 60) * 0.2)) }
            else -> { title = "Mano a mano rival"; text = "Un delantero rival se queda solo contra ti."
                opts = listOf("Achicar al delantero", "Esperar el disparo", "Salir con los pies"); p = listOf(pct(58 + (a3 - 60) * 0.4), pct(62 + (a0 - 60) * 0.4), pct(50 + (a2 - 60) * 0.5)) }
        }
        return LegendMoment(minute, title, text, opts, p, kind)
    }

    private fun momentKinds(): IntArray = when (pos) {
        Pos.FWD -> if (rnd.nextBoolean()) intArrayOf(0, 1) else intArrayOf(0, 2)
        Pos.MID -> if (rnd.nextBoolean()) intArrayOf(2, 0) else intArrayOf(1, 2)
        Pos.DEF -> intArrayOf(3, 4)
        Pos.GK -> intArrayOf(6, 5)
    }

    /** Resuelve la jugada pendiente con la opción elegida. Devuelve el texto del resultado. */
    fun answerMoment(choice: Int): String {
        val m = moment ?: return ""
        val b = big ?: run { moment = null; return "" }
        val i = choice.coerceIn(0, m.options.size - 1)
        val ok = rnd.nextInt(100) < m.pcts[i]
        val txt: String
        if (m.kind <= 2) {
            val assist = (m.kind == 0 && i == 2) || (m.kind == 2 && i == 2)
            if (ok) {
                b.extraTeamG++
                if (assist) { b.extraA++; txt = "🅰 ¡Asistencia y gol del equipo!" } else { b.extraG++; txt = "⚽ ¡GOL!" }
            } else { b.ratingAdj -= 0.3; txt = "❌ No sale: ${if (m.kind == 1) "¡falla el penal!" else "se pierde la ocasión."}" }
        } else {
            if (ok) {
                b.ratingAdj += if (m.kind == 5) 1.2 else 0.7
                val saved = b.ga + b.concede > 0
                if (saved) b.concede--
                txt = (if (m.kind == 5) "🧤 ¡PENAL PARADO!" else "🛡 ¡Lo cortas!") + (if (saved) " Evitas un gol." else "")
            }
            else { b.concede++; b.ratingAdj -= 0.9; txt = "❌ ¡Gol del rival!" }
        }
        b.notes.add("${m.minute}' ${m.title}: $txt")
        b.idx++
        moment = null
        if (b.idx < b.kinds.size) {
            moment = buildMoment(b.kinds[b.idx], 60 + rnd.nextInt(25))
        } else {
            big = null
            if (!b.wc) fame += 3
            if (b.wc) finishWcMatch(b.gf, b.ga, b.rival, b.label, b.minutes, b.extraG, b.extraA, b.extraTeamG, b.concede, b.ratingAdj, b.notes.joinToString(" · "))
            else finishMatch(b.gf, b.ga, b.home, b.rival, b.minutes, b.extraG, b.extraA, b.extraTeamG, b.concede, b.ratingAdj, b.notes.joinToString(" · "))
        }
        return txt
    }

    /** Juega el siguiente partido de liga. En los partidos importantes se detiene para que decidas jugadas. */
    fun playMatch(): String {
        if (phase != 0 || event != null || moment != null || matchNo >= MATCHES) return lastMatch
        matchNo++
        val opp = Economy.tierMean[tier - 1] + rnd.nextGaussian() * 4.0
        val home = rnd.nextBoolean()
        val diff = clubStr - opp + (if (home) 2.0 else -1.0)
        val lamF = 1.3 * exp(0.05 * diff)
        val lamA = 1.3 * exp(-0.05 * diff)
        var gf = poisson(lamF); var ga = poisson(lamA)
        val rival = "${listOf("Real", "Atlético", "Deportivo", "Unión", "Sporting", "Racing").pick()} ${Countries.get(clubCountry)?.places?.pick() ?: "Norte"}"
        var minutes = 0
        if (injured == 0) {
            val rel = ovr() - clubStr
            val startP = when { rel >= 4 -> 1.0; rel >= -1 -> 0.9; rel >= -6 -> 0.55; else -> 0.2 }
            minutes = if (morale < 25 && rnd.nextDouble() < 0.2) 0
                else if (rnd.nextDouble() < startP) 60 + rnd.nextInt(31)
                else if (rnd.nextDouble() < 0.5) 10 + rnd.nextInt(21) else 0
        }
        val label = bigLabelOf(matchNo)
        if (label != null && injured == 0 && minutes > 0) {
            val kinds = momentKinds()
            // las jugadas de ataque suman goles: se compensa para que el partido no sea más fácil que otro
            val nAtt = kinds.count { it <= 2 }
            if (nAtt > 0) gf = poisson(max(0.3, lamF - 0.3 * nAtt))
            if (kinds.contains(5)) ga = poisson(max(0.3, lamA - 0.5))
            big = LegendBig(gf, ga, minutes, home, rival, label, kinds)
            moment = buildMoment(kinds[0], 20 + rnd.nextInt(25))
            lastMatch = "⚔️ $label: ¡partido importante! Decide las jugadas clave."
            return lastMatch
        }
        return finishMatch(gf, ga, home, rival, minutes, 0, 0, 0, 0, 0.0, "")
    }

    private fun finishMatch(gf0: Int, ga0: Int, home: Boolean, rival: String, minutes: Int, extraG: Int, extraA: Int, extraTeamG: Int, concede: Int, ratingAdj: Double, notes: String): String {
        val gf = gf0 + extraTeamG; val ga = ga0 + concede
        val res = if (gf > ga) 1 else if (gf == ga) 0 else -1
        sPts += if (res == 1) 3 else if (res == 0) 1 else 0
        if (res == 1) sW++ else if (res == 0) sD++ else sL++
        morale = (morale + res * 2).coerceIn(0, 100)
        val score = if (home) "$gf-$ga" else "$ga-$gf"
        var line = "J$matchNo · ${if (home) "$clubName $score $rival" else "$rival $score $clubName"}"
        if (notes.isNotEmpty()) line += " · $notes"

        if (injured > 0) {
            injured--
            line += " · 🩹 lesionado (${injured} sem. más)"
            energy = (energy + 12).coerceAtMost(100)
        } else {
            val rel = ovr() - clubStr
            if (minutes == 0) {
                line += " · no jugaste"
                morale = (morale - 2).coerceIn(0, 100)
            } else {
                val f = (1.0 + rel * 0.05).coerceIn(0.5, 2.0) * minutes / 90.0
                val sw = when (pos) { Pos.FWD -> 0.32; Pos.MID -> 0.13; Pos.DEF -> 0.04; Pos.GK -> 0.0 } * f
                val aw = when (pos) { Pos.FWD -> 0.16; Pos.MID -> 0.22; Pos.DEF -> 0.09; Pos.GK -> 0.01 } * f
                var g = extraG; var a = extraA
                repeat(gf0) { if (rnd.nextDouble() < sw) g++ else if (rnd.nextDouble() < aw) a++ }
                var r = 6.0 + g * 1.1 + a * 0.6 + res * 0.35 + rel * 0.02 + (form - 60) * 0.005 + rnd.nextGaussian() * 0.6 + ratingAdj
                if (ga == 0 && minutes >= 45) r += when (pos) { Pos.GK, Pos.DEF -> 0.8; Pos.MID -> 0.2; else -> 0.0 }
                r = r.coerceIn(3.5, 10.0)
                sApps++; sGoals += g; sAssists += a; sRating += r
                apps++; goals += g; assists += a
                form = (form * 0.8 + r * 10 * 0.2).roundToInt().coerceIn(20, 100)
                fame = (fame + ((r - 6.5) * 0.8 + g * 0.5).roundToInt()).coerceIn(0, 200)
                morale = (morale + 1).coerceIn(0, 100)
                line += " · ${minutes}' · ⭐ %.1f".format(r) + (if (g > 0) " · ⚽×$g" else "") + (if (a > 0) " · 🅰×$a" else "")
                energy = (energy - minutes / 9).coerceIn(10, 100)
                if (rnd.nextDouble() < 0.012 * (1.0 + (100 - energy) / 60.0)) {
                    injured = 2 + rnd.nextInt(10)
                    line += " · 🩹 te lesionas ($injured sem.)"
                }
                train[mainAttr()] += 1
            }
            energy = (energy + 6 + (if (focus == FOCUS_REST) 10 else 0)).coerceIn(10, 100)
            if (focus in 0..4 && injured == 0) train[focus] += if (energy >= 50) 3 else 2
        }
        money += wage
        if (sponsor != null) money += sponsorPay
        if (rel >= 1) { if (bond >= 60) morale = (morale + 1).coerceAtMost(100) else if (bond < 30) morale = (morale - 1).coerceAtLeast(0) }
        lastMatch = line
        note(line)

        if (matchNo == 25) cupRun()
        if (matchNo == 30 && qualified) continental()
        if (matchNo == MATCHES) finishSeason()
        else if (matchNo % 7 == 3 && phase == 0) event = makeEvent()
        return lastMatch
    }

    private fun mainAttr(): Int = when (pos) { Pos.FWD -> 1; Pos.MID -> 2; Pos.DEF -> 3; Pos.GK -> 3 }

    private fun cupRun() {
        var stage = 0
        val names = listOf("octavos", "cuartos", "semifinales", "la final")
        while (stage < 4) {
            val p = 1.0 / (1.0 + exp(-(0.18 * (clubStr - Economy.tierMean[0] + 4.0 - stage * 1.5) + 0.3)))
            if (rnd.nextDouble() < p) stage++ else break
        }
        if (stage == 4) { cups++; trophies.add("Copa · T$season · $clubName"); fame += 6; summary.add("🏆 ¡Campeón de copa!"); note("🏆 ¡Tu club gana la copa!") }
        else if (stage >= 1) note("🥈 Copa: tu club cae en ${names[stage]}.")
        else note("Copa: eliminados en la primera ronda.")
    }

    private fun continental() {
        var stage = 0
        while (stage < 4) {
            val p = 1.0 / (1.0 + exp(-(0.17 * (clubStr - Economy.tierMean[0] - 2.0 - stage * 1.8) + 0.2)))
            if (rnd.nextDouble() < p) stage++ else break
        }
        if (stage == 4) { contTitles++; trophies.add("Copa continental · T$season · $clubName"); fame += 14; summary.add("🌍 ¡Campeón continental!"); note("🌍 ¡Tu club gana la copa continental!") }
        else note("Copa continental: eliminados antes de la final.")
    }

    // ------------------------------------------------------------------ decisiones

    private fun sponsorFor(): Int = max(10, (wage * (0.15 + fame * 0.003)).roundToInt())

    private fun makeEvent(): LegendEvent {
        val c = ArrayList<Int>()
        c.addAll(listOf(0, 1, 2, 3, 5))
        if (sponsor == null && fame >= 10) { c.add(4); c.add(4) }
        if (rel == 0 && age >= 19) { c.add(6); c.add(6) }
        if (rel == 1 && bond >= 50) { c.add(7); c.add(7) }
        if (rel >= 1 && kids < 4 && age >= 22 && bond >= 40) c.add(8)
        if (rel >= 1) { c.add(9); if (bond < 50) { c.add(9); c.add(9) } }
        if (fame >= 25) c.add(10)
        if (money >= wage.toLong() * 10 && charity < 3) c.add(11)
        val id = c.pick()
        return when (id) {
            0 -> LegendEvent(0, "El técnico te cita", "Dice que quieres más minutos, ¿qué le respondes?", listOf("Trabajaré más duro", "Exijo ser titular", "Me da igual"))
            1 -> LegendEvent(1, "Fiesta de cumpleaños", "Tus amigos te invitan a una gran fiesta la noche antes del partido.", listOf("Ir y disfrutar", "Quedarte descansando", "Ir un rato"))
            2 -> LegendEvent(2, "Entrevista", "Un periodista te pregunta por tu futuro en el club.", listOf("Estoy feliz aquí", "Sueño con un grande", "Sin comentarios"))
            3 -> LegendEvent(3, "Entrenamiento extra", "Un exjugador famoso se ofrece a entrenarte en privado.", listOf("Aceptar (cuesta dinero)", "Rechazar"))
            4 -> { val br = brands.pick(); pendingName = br; val pay = sponsorFor()
                LegendEvent(4, "Patrocinio personal", "$br quiere ficharte como imagen por 2 temporadas: ${fm(pay)} por partido.", listOf("Firmar", "Rechazar por centrarme en jugar")) }
            6 -> { val nm = partnerNames.pick(); pendingName = nm
                LegendEvent(6, "Alguien especial", "Conoces a $nm en una cena de amigos. Hay química.", listOf("Invitar a un café", "Concentrarte en el fútbol")) }
            7 -> LegendEvent(7, "La gran pregunta", "Tu relación con ${partner ?: "tu pareja"} va muy bien. ¿Das el paso?", listOf("Pedir matrimonio (cuesta ahorros)", "Esperar un poco más"))
            8 -> LegendEvent(8, "¡Un bebé en camino!", "${partner ?: "Tu pareja"} te da la noticia. Tu vida va a cambiar.", listOf("Compartirlo con todos", "Vivirlo en familia"))
            9 -> LegendEvent(9, "Crisis de pareja", "${partner ?: "Tu pareja"} siente que casi no estás en casa.", listOf("Dedicarle tiempo", "Seguir con tu rutina", "Hacerle un regalo caro"))
            10 -> LegendEvent(10, "Escándalo en la prensa", "Una foto tuya sale en portada y los rumores corren.", listOf("Pedir disculpas", "Contraatacar a la prensa", "Ignorarlo"))
            11 -> LegendEvent(11, "Tu fundación", "Quieres devolver algo a tu barrio. Una fundación benéfica costaría ${fm((wage * 8L).toInt())}.", listOf("Crear la fundación", "Ahora no"))
            else -> LegendEvent(5, "Rumor de traspaso", "La prensa dice que un club grande te sigue.", listOf("Alimentar el rumor", "Desmentirlo", "Ignorarlo"))
        }
    }

    private fun breakup() { rel = 0; partner = null; bond = 0; morale = (morale - 15).coerceAtLeast(0); note("💔 Tu relación se termina.") }

    fun answerEvent(choice: Int) {
        val e = event ?: return
        event = null
        when (e.id) {
            0 -> when (choice) { 0 -> { morale += 4; train[focus.coerceAtMost(4)] += 6 }; 1 -> { if (ovr() - clubStr >= 1) { morale += 6; fame += 2 } else { morale -= 12 } }; else -> morale -= 3 }
            1 -> when (choice) { 0 -> { morale += 10; energy -= 25; form -= 6 }; 1 -> { energy = 100; morale -= 2 }; else -> { morale += 4; energy -= 8 } }
            2 -> when (choice) { 0 -> { morale += 6; fame += 1 }; 1 -> { fame += 5; morale -= 8 }; else -> { } }
            3 -> if (choice == 0) { val cost = wage.toLong() * 3; if (money >= cost) { money -= cost; train[mainAttr()] += 25; for (i in 0..4) train[i] += 4 } else morale -= 2 }
            4 -> if (choice == 0) {
                val br = pendingName ?: "Rayo Sport"
                sponsor = br; sponsorPay = sponsorFor(); sponsorLeft = 2; fame += 3; morale += 2
                note("🤝 Firmas con $br: ${fm(sponsorPay)} por partido")
            } else { morale += 1 }
            6 -> if (choice == 0) { rel = 1; partner = pendingName ?: "Alex"; bond = 60; morale += 8; note("❤️ Empiezas una relación con $partner") }
            7 -> if (choice == 0) { money = max(0L, money - wage.toLong() * 5); rel = 2; bond = 80; morale += 12; fame += 3; note("💍 ¡Te casas con $partner!") } else bond -= 5
            8 -> { kids++; energy -= 6; form -= 2; if (choice == 0) { fame += 2; morale += 10 } else { bond += 8; morale += 8 }; note("👶 Tu familia crece: $kids hijo(s)") }
            9 -> when (choice) {
                0 -> { bond += 15; energy -= 10 }
                1 -> { bond -= 15; morale -= 5 }
                else -> { val cost = wage.toLong() * 2; if (money >= cost) { money -= cost; bond += 10 } else bond += 3 }
            }
            10 -> when (choice) {
                0 -> { fame -= 2; morale += 2 }
                1 -> if (rnd.nextDouble() < 0.5) { fame += 4; morale -= 4 } else { fame -= 6; morale -= 10; if (sponsor != null) { note("🤝 ${sponsor} rompe tu patrocinio"); sponsor = null; sponsorLeft = 0 } }
                else -> fame -= 4
            }
            11 -> if (choice == 0) { money = max(0L, money - wage.toLong() * 8); charity++; fame += 6; morale += 6; note("🤝 Creas tu fundación benéfica") }
            else -> when (choice) { 0 -> { fame += 5; morale -= 3 }; 1 -> { morale += 3 }; else -> { } }
        }
        bond = bond.coerceIn(0, 100)
        if (rel >= 1 && bond <= 0) breakup()
        morale = morale.coerceIn(0, 100); energy = energy.coerceIn(10, 100); fame = fame.coerceIn(0, 200); form = form.coerceIn(20, 100)
    }

    /** Juega varios partidos seguidos; se detiene ante una decisión o al acabar la temporada. */
    fun playMany(n: Int) {
        var i = 0
        while (i < n && phase == 0 && event == null && moment == null && matchNo < MATCHES) { playMatch(); i++ }
    }

    // ------------------------------------------------------------------ Mundial

    fun wcActive(): Boolean = phase == 1 && (wc?.let { !it.done } ?: false)

    /** Juega el siguiente partido del Mundial. Con minutos, decides jugadas clave. */
    fun wcPlay(): String {
        val w = wc ?: return ""
        if (!wcActive() || moment != null || event != null) return ""
        val st = w.played
        val label = w.stageLabel()
        val oppMean = when { st < 3 -> 62.0; st == 3 -> 66.0; st == 4 -> 69.0; st == 5 -> 72.0; else -> 74.0 }
        val opp = oppMean + rnd.nextGaussian() * 2.5
        val starter = ovr() >= w.str - 4
        val mine = w.str + (if (starter) (ovr() - w.str) * 0.35 else 0.0)
        val diff = mine - opp
        val lamF = 1.25 * exp(0.06 * diff)
        val lamA = 1.25 * exp(-0.06 * diff)
        val rc = Countries.all.filter { it.id != countryId }.pick()
        val rival = "${rc.flag} ${rc.name}"
        val minutes = if (starter) 65 + rnd.nextInt(26) else 10 + rnd.nextInt(25)
        val k = momentKinds()
        val kinds = if (st < 3) intArrayOf(k[0]) else k
        val gf = poisson(max(0.3, lamF - 0.3 * kinds.count { it <= 2 }))
        val ga = poisson(if (kinds.contains(5)) max(0.3, lamA - 0.5) else lamA)
        val bg = LegendBig(gf, ga, minutes, true, rival, label, kinds)
        bg.wc = true
        big = bg
        moment = buildMoment(kinds[0], 20 + rnd.nextInt(25))
        lastMatch = "🌎 $label: ¡Mundial! Decide las jugadas clave."
        return lastMatch
    }

    private fun finishWc(champion: Boolean, result: String) {
        val w = wc ?: return
        w.done = true; w.champion = champion; w.result = result
        if (champion) { intlTitles++; trophies.add("Mundial con tu selección · T$season"); fame += 25; summary.add("🌎 ¡CAMPEÓN DEL MUNDO con tu selección!") }
        else summary.add("🌎 Mundial: $result")
        if (w.rN > 0 && w.rSum / w.rN >= 7.8 && (champion || w.played >= 7)) { fame += 8; trophies.add("Mejor jugador del Mundial · T$season"); summary.add("🏅 ¡Mejor jugador del Mundial!") }
        summary.add("Mundial: $wcGoalsLine")
        note("🌎 Mundial terminado: $result")
        finishSeasonB(lastRank, pendingMove)
    }

    private val wcGoalsLine: String get() = "${wc?.rN ?: 0} partidos jugados · $wcGoals goles en total"

    private fun finishWcMatch(gf0: Int, ga0: Int, rival: String, label: String, minutes: Int, extraG: Int, extraA: Int, extraTeamG: Int, concede: Int, ratingAdj: Double, notes: String): String {
        val w = wc ?: return ""
        val st = w.played
        val gf = gf0 + extraTeamG; val ga = ga0 + concede
        var win = gf > ga
        var pens = ""
        if (st >= 3 && gf == ga) {
            win = rnd.nextDouble() < (0.5 + (ovr() - 75) * 0.004).coerceIn(0.4, 0.6)
            pens = if (win) " (gana en penales)" else " (pierde en penales)"
        }
        val res = if (gf > ga) 1 else if (gf == ga) 0 else -1
        val f = (minutes / 90.0) * 1.2
        val sw = when (pos) { Pos.FWD -> 0.32; Pos.MID -> 0.13; Pos.DEF -> 0.04; Pos.GK -> 0.0 } * f
        val aw = when (pos) { Pos.FWD -> 0.16; Pos.MID -> 0.22; Pos.DEF -> 0.09; Pos.GK -> 0.01 } * f
        var g = extraG; var a = extraA
        repeat(gf0) { if (rnd.nextDouble() < sw) g++ else if (rnd.nextDouble() < aw) a++ }
        var r = 6.0 + g * 1.1 + a * 0.6 + res * 0.35 + rnd.nextGaussian() * 0.6 + ratingAdj
        if (ga == 0 && minutes >= 45) r += when (pos) { Pos.GK, Pos.DEF -> 0.8; Pos.MID -> 0.2; else -> 0.0 }
        r = r.coerceIn(3.5, 10.0)
        wcGoals += g; goals += g; assists += a; caps++; wcPlayed++
        w.rSum += r; w.rN++
        fame = (fame + ((r - 6.5) * 0.6 + g * 0.5).roundToInt()).coerceIn(0, 200)
        var line = "$label · ${w.flag} ${w.nation} $gf-$ga $rival$pens · ${minutes}' · ⭐ %.1f".format(r) + (if (g > 0) " · ⚽×$g" else "") + (if (a > 0) " · 🅰×$a" else "")
        if (notes.isNotEmpty()) line += " · $notes"
        w.played++
        if (st < 3) w.pts += if (res == 1) 3 else if (res == 0) 1 else 0
        w.log.add(line)
        lastMatch = line
        note(line)
        if (st == 2) {
            val p = when { w.pts >= 5 -> 1.0; w.pts == 4 -> 0.85; w.pts == 3 -> 0.4; else -> 0.0 }
            if (rnd.nextDouble() < p) note("✅ ¡Tu selección pasa a octavos con ${w.pts} pts!")
            else finishWc(false, "eliminados en la fase de grupos")
        } else if (st >= 3) {
            if (!win) finishWc(false, when (st) { 3 -> "eliminados en octavos"; 4 -> "eliminados en cuartos"; 5 -> "eliminados en semifinales"; else -> "subcampeones del mundo" })
            else if (st == 6) finishWc(true, "campeones del mundo")
        }
        return line
    }

    // ------------------------------------------------------------------ fin de temporada

    private fun finishSeason() {
        summary.clear()
        // clasificación: tus puntos reales contra 19 rivales simulados
        val mean = Economy.tierMean[tier - 1]
        var better = 0
        repeat(19) {
            val s = mean + rnd.nextGaussian() * 5.5
            val pts = (MATCHES * (1.3 + 0.05 * (s - mean)) + rnd.nextGaussian() * 6.0)
            if (pts > sPts) better++
        }
        val rank = better + 1
        summary.add("Liga (${Countries.get(clubCountry)?.divisions?.getOrNull(tier - 1) ?: "División $tier"}): ${rank}º con $sPts pts (${sW}G ${sD}E ${sL}P)")
        if (rank == 1) {
            leagues++; trophies.add("Liga · T$season · $clubName"); fame += 8
            summary.add("🏆 ¡Campeón de liga!")
        }
        var move = 0
        if (tier > 1 && rank <= 2) move = -1 else if (tier < 4 && rank >= 19) move = 1
        // premios individuales
        summary.add("Tu temporada: $sApps partidos · $sGoals goles · $sAssists asistencias · nota %.2f".format(avgRating()))
        if (sApps >= 20 && avgRating() >= 7.0 && rnd.nextDouble() < 0.7 + (avgRating() - 7.0) * 0.2) { mvps++; fame += 4; summary.add("⭐ MVP de tu club"); trophies.add("MVP del club · T$season") }
        val topScorer = (if (tier == 1) 21.0 else if (tier == 2) 19.0 else 17.0) + rnd.nextGaussian() * 4.0
        if (sGoals >= topScorer && sGoals >= 12) { botas++; fame += 8; summary.add("👟 ¡Máximo goleador de la liga!"); trophies.add("Bota de Oro de liga · T$season") }
        // selección: callup y torneo cada 2 temporadas
        if (age >= 19 && ovr() >= Economy.tierMean[0] - 6 && fame >= 15) {
            val matches = 6 + rnd.nextInt(5)
            caps += matches
            summary.add("🇺🇳 Convocado con tu selección: $matches partidos")
            if (season % 2 == 0) {
                if (injured > 0) summary.add("🌎 Te pierdes el Mundial por lesión")
                else {
                    val nat = Countries.get(countryId)
                    wc = LegendWC(nat?.name ?: "Selección", nat?.flag ?: "", 61 + rnd.nextInt(6), season)
                    summary.add("🌎 ¡Tu selección juega el Mundial! Juega los partidos en la pestaña Temporada.")
                }
            }
        }
        lastRank = rank; pendingMove = move
        phase = 1
        if (wcActive()) return
        finishSeasonB(rank, move)
    }

    private fun finishSeasonB(rank: Int, move: Int) {
        // balón de oro (solo si juegas en 1ª o eres figura)
        val score = (avgRating() - 6.0) * 12 + sGoals * 0.6 + sAssists * 0.4 + (if (rank == 1) 5 else 0) + (if (summary.any { it.contains("continental") }) 8 else 0) + (if (summary.any { it.contains("MUNDO") }) 10 else 0) + fame * 0.05
        val rivals = (0 until 3).maxOf { 44.0 + rnd.nextGaussian() * 9.0 }
        if (ovr() >= 83 && tier <= 2 && score > rivals) { balones++; fame += 30; summary.add("🏅 ¡BALÓN DE ORO!"); trophies.add("Balón de Oro · T$season") }
        // progresión
        progress()
        history.add("T$season · $age años · $clubName · $sApps PJ, $sGoals G, $sAssists A · nota %.1f · media ${ovr()}".format(avgRating()))
        qualified = tier == 1 && rank <= 4
        if (move != 0) {
            tier = (tier + move).coerceIn(1, 4)
            clubStr = (Economy.tierMean[tier - 1] + rnd.nextGaussian() * 3.0).roundToInt()
            summary.add(if (move < 0) "⬆ ¡Tu club asciende a ${Countries.get(clubCountry)?.divisions?.getOrNull(tier - 1)}!" else "⬇ Tu club desciende")
        }
        fame = fame.coerceIn(0, 200)
        makeOffers()
        phase = 1
        if (age >= 38 || (age >= 33 && ovr() < 52)) { summary.add("Tu cuerpo dice basta: es hora de colgar los botines."); retire() }
    }

    private fun progress() {
        val before = ovr()
        for (i in 0 until 5) {
            val xp = train[i]
            var d = when {
                age <= 21 -> 2.8 + xp / 60.0
                age <= 25 -> 1.2 + xp / 90.0
                age <= 29 -> 0.1 + xp / 150.0
                age <= 32 -> -1.0 + xp / 160.0
                else -> -2.0 + xp / 200.0
            }
            d += rnd.nextGaussian() * 0.8
            if (age >= 30 && (i == 0 || i == 4)) d -= 1.0
            attr[i] = (attr[i] + d.roundToInt()).coerceIn(30, 99)
            train[i] = 0
        }
        // el techo de potencial se mueve con tu rendimiento
        if (age <= 24) pot = (pot + (if (avgRating() >= 7.2) 1 else if (avgRating() < 6.2) -1 else 0)).coerceIn(ovr() + 1, 99)
        // no sobrepasar el potencial salvo los veteranos de élite
        if (ovr() > pot && age <= 28) { val ex = ovr() - pot; for (i in 0 until 5) attr[i] = max(30, attr[i] - ex) }
        val after = ovr()
        summary.add(if (after > before) "📈 Tu media sube de $before a $after" else if (after < before) "📉 Tu media baja de $before a $after" else "Tu media se mantiene en $after")
    }

    private fun makeOffers() {
        offers.clear()
        val rank = ovr()
        // 0: tu club actual (renovación o continuidad)
        offers.add(LegendOffer(clubName, clubCountry, tier, clubStr, baseWage(), 2 + rnd.nextInt(3), true))
        val n = 2 + (if (fame >= 30) 1 else 0) + (if (fame >= 80) 1 else 0)
        repeat(n) {
            val s = (rank + rnd.nextInt(15) - 8 + fame / 25).coerceIn(38, 78)
            val t = when { s >= 66 -> 1; s >= 58 -> 2; s >= 50 -> 3; else -> 4 }
            val abroad = t == 1 && rnd.nextDouble() < 0.45
            val c = if (abroad) Countries.all.pick() else (Countries.get(countryId) ?: Countries.all.first())
            val name = Countries.clubName(c, c.places.pick(), c.prefixes.pick())
            if (name == clubName || offers.any { it.clubName == name }) return@repeat
            val wageMul = 0.9 + rnd.nextDouble() * 0.5 + (if (s > rank) 0.15 else 0.0)
            offers.add(LegendOffer(name, c.id, t, s, max(40, (baseWage() * wageMul / 10.0).roundToInt() * 10), 2 + rnd.nextInt(3), false))
        }
    }

    /** Elige una oferta (0 = quedarte) y empieza la siguiente temporada. */
    fun chooseOffer(i: Int) {
        if (phase != 1 || wcActive()) return
        val o = offers.getOrNull(i) ?: return
        if (!o.current) {
            note("✍️ Fichas por ${o.clubName} (${fm(o.wage)}/sem)")
            clubName = o.clubName; clubCountry = o.countryId; tier = o.tier; clubStr = o.strength
            morale = 80
        }
        wage = o.wage; contract = o.years
        nextSeason()
    }

    private fun fm(v: Int) = fmt(v.toLong())

    private fun nextSeason() {
        age++; season++
        matchNo = 0; sApps = 0; sGoals = 0; sAssists = 0; sRating = 0.0; sPts = 0; sW = 0; sD = 0; sL = 0
        injured = max(0, injured - 6); energy = 100; form = 60
        event = null; offers.clear(); summary.clear()
        wc = null
        fame = fame.coerceIn(0, 200)
        if (sponsorLeft > 0) { sponsorLeft--; if (sponsorLeft == 0 && sponsor != null) { note("🤝 Termina tu contrato con $sponsor"); sponsor = null; sponsorPay = 0 } }
        if (rel >= 1) { bond = (bond - 3).coerceAtLeast(0); if (bond <= 0) breakup() }
        phase = 0
        note("Comienza la temporada $season · $age años · $clubName")
    }

    fun canRetire(): Boolean = phase == 1 && age >= 32 && !wcActive()

    fun retire() {
        if (phase == 2) return
        phase = 2
        offers.clear()
        history.add("Retiro a los $age años.")
    }

    // ------------------------------------------------------------------ legado

    fun legacy(): Int =
        (leagues * 25 + cups * 10 + contTitles * 45 + intlTitles * 80 + balones * 120 + botas * 25 + mvps * 8 +
            goals * 0.5 + assists * 0.3 + caps * 0.4 + fame * 0.5 + kids * 3 + charity * 4).roundToInt()

    fun legacyTitle(): String {
        val l = legacy()
        return when {
            l >= 1500 -> "Leyenda eterna"; l >= 900 -> "Leyenda"; l >= 500 -> "Ídolo"; l >= 250 -> "Figura"
            l >= 100 -> "Jugador de oficio"; else -> "Promesa que no fue"
        }
    }

    fun eventPending(): Boolean = event != null
}
