package com.example.misterfc.engine

import java.io.Serializable
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max

/**
 * Liga de otro país: 4 divisiones de 10 clubes, simuladas de forma ligera y determinista
 * (misma semilla → mismos resultados), con ascensos y descensos, goleadores e historial.
 * Se avanza sola hasta la jornada actual cuando se consulta (`sync`).
 */
class ForeignLeague(val countryId: Int, startSeason: Int, pack: List<List<PackClub>>? = null) : Serializable {
    /** Id de escudo del paquete de datos de cada club (0 = ninguno). Nulo en partidas antiguas. */
    var logoF: IntArray? = null
    fun logo(i: Int): Int = logoF?.getOrNull(i) ?: 0
    var season = startSeason; private set
    var round = 0; private set

    val names = ArrayList<String>()
    val str = ArrayList<Double>()
    /** División (1..4) de cada club. */
    val tier = ArrayList<Int>()
    /** 3 goleadores por club: nombre. */
    val scorers = ArrayList<String>()
    val pts = IntArray(N)
    val pl = IntArray(N)
    val w = IntArray(N)
    val d = IntArray(N)
    val l = IntArray(N)
    val gf = IntArray(N)
    val ga = IntArray(N)
    val sc = IntArray(N * 3)
    /** "temporada|división|campeón|subcampeón|goleador|goles" */
    val hist = ArrayList<String>()
    /** Historial de la copa nacional: "temporada|campeón|finalista|resultado". Nulo en partidas antiguas. */
    private var cupHistF: ArrayList<String>? = null
    fun cupHist(): List<String> = cupHistF ?: emptyList()

    /** Cambios de división de la última temporada cerrada. */
    val moves = ArrayList<String>()

    init {
        val c = Countries.get(countryId)
        val r = java.util.Random(countryId * 7919L + 13)
        val off = java.util.Random(countryId * 7919L + 2).nextGaussian() * 2.0
        val used = HashSet<String>()
        val lg = IntArray(N)
        for (t in 1..4) for (i in 0 until 10) {
            val pc = pack?.getOrNull(t - 1)?.getOrNull(i)
            var name: String
            var tries = 0
            do {
                name = if (c != null) Countries.clubName(c, c.places[r.nextInt(c.places.size)], c.prefixes[r.nextInt(c.prefixes.size)]) else "Club ${r.nextInt(900)}"
                tries++
            } while (name in used && tries < 40)
            if (pc != null) { name = pc.name; lg[(t - 1) * 10 + i] = pc.id }
            used.add(name)
            names.add(name); tier.add(t)
            str.add(Economy.tierMean[t - 1] + off + r.nextGaussian() * 3.0)
            repeat(3) { scorers.add(if (c != null) c.first[r.nextInt(c.first.size)] + " " + c.last[r.nextInt(c.last.size)] else "Jugador") }
        }
        if (lg.any { it != 0 }) logoF = lg
    }

    fun members(t: Int): List<Int> = (0 until N).filter { tier[it] == t }

    /** Clasificación de una división: índices ordenados. */
    fun table(t: Int): List<Int> = members(t).sortedWith(
        compareByDescending<Int> { pts[it] }.thenByDescending { gf[it] - ga[it] }.thenByDescending { gf[it] }.thenBy { it }
    )

    /** Máximos goleadores de una división: (jugador, club, goles). */
    fun topScorers(t: Int, n: Int = 10): List<Triple<String, String, Int>> {
        val out = ArrayList<Triple<String, String, Int>>()
        for (c in members(t)) for (k in 0..2) if (sc[c * 3 + k] > 0) out.add(Triple(scorers[c * 3 + k], names[c], sc[c * 3 + k]))
        return out.sortedByDescending { it.third }.take(n)
    }

    /** Avanza hasta la jornada `rounds` de la temporada `curSeason` (cierra las temporadas anteriores). */
    fun sync(curSeason: Int, rounds: Int) {
        var guard = 0
        while (season < curSeason && guard++ < 60) { playTo(ROUNDS); closeSeason() }
        if (season == curSeason) playTo(rounds.coerceIn(0, ROUNDS))
    }

    private fun playTo(target: Int) { while (round < target) { playRound(round); round++ } }

    private fun poisson(r: java.util.Random, lambda: Double): Int {
        val lim = exp(-lambda); var k = 0; var p = 1.0
        do { k++; p *= r.nextDouble() } while (p > lim && k < 12)
        return k - 1
    }

    private fun playRound(rd: Int) {
        for (t in 1..4) {
            val m = members(t)
            val n = m.size
            val leg = rd >= n - 1
            val rr = rd % (n - 1)
            // método del círculo: el último fijo, el resto rota
            val arr = IntArray(n) { if (it == n - 1) n - 1 else (it + rr) % (n - 1) }
            for (i in 0 until n / 2) {
                var a = m[arr[i]]; var b = m[arr[n - 1 - i]]
                if ((i + rr) % 2 == 1) { val x = a; a = b; b = x }
                if (leg) { val x = a; a = b; b = x }
                val r = java.util.Random(countryId * 1_000_003L + season * 7919L + t * 131L + rd * 17L + i)
                val diff = str[a] - str[b]
                val ha = poisson(r, 1.35 * exp(0.045 * diff) * 1.1)
                val hb = poisson(r, 1.35 * exp(-0.045 * diff) * 0.92)
                pl[a]++; pl[b]++; gf[a] += ha; ga[a] += hb; gf[b] += hb; ga[b] += ha
                if (ha > hb) { pts[a] += 3; w[a]++; l[b]++ } else if (ha < hb) { pts[b] += 3; w[b]++; l[a]++ } else { pts[a]++; pts[b]++; d[a]++; d[b]++ }
                repeat(ha) { sc[a * 3 + pick(r)]++ }
                repeat(hb) { sc[b * 3 + pick(r)]++ }
            }
        }
    }

    private fun pick(r: java.util.Random): Int { val x = r.nextDouble(); return if (x < 0.5) 0 else if (x < 0.8) 1 else 2 }

    /** Copa nacional: eliminatoria de 16 equipos (toda la 1ª división y los 6 mejores de la 2ª). */
    private fun playCup() {
        val rc = java.util.Random(countryId * 15485863L + season * 49979687L)
        var alive = ArrayList<Int>(table(1) + table(2).take(6)).also { it.shuffle(rc) }
        var finalTxt = ""; var runner = -1
        while (alive.size > 1) {
            val next = ArrayList<Int>()
            for (i in 0 until alive.size / 2) {
                val a = alive[2 * i]; val b = alive[2 * i + 1]
                val diff = str[a] - str[b]
                val ga = poisson(rc, 1.3 * exp(0.045 * diff)); val gb = poisson(rc, 1.3 * exp(-0.045 * diff))
                var pen = ""
                val win = if (ga != gb) (if (ga > gb) a else b) else { pen = " (pen.)"; if (rc.nextDouble() < 0.5 + diff * 0.004) a else b }
                next.add(win)
                if (alive.size == 2) { runner = if (win == a) b else a; finalTxt = "$ga-$gb$pen" }
            }
            alive = next
        }
        val l = cupHistF ?: ArrayList<String>().also { cupHistF = it }
        l.add("$season|${names[alive[0]]}|${names.getOrElse(runner) { "-" }}|$finalTxt")
        while (l.size > 40) l.removeAt(0)
    }

    private fun closeSeason() {
        moves.clear()
        playCup()
        for (t in 1..4) {
            val tb = table(t)
            val top = topScorers(t, 1).firstOrNull()
            hist.add("$season|$t|${names[tb[0]]}|${names[tb[1]]}|${top?.first ?: "-"}|${top?.third ?: 0}")
        }
        while (hist.size > 4 * 40) hist.removeAt(0)
        // ascensos y descensos: 2 por categoría
        val up = ArrayList<Pair<Int, Int>>() // club, nueva división
        for (t in 1..3) {
            val hi = table(t); val lo = table(t + 1)
            for (c in hi.takeLast(2)) up.add(c to t + 1)
            for (c in lo.take(2)) up.add(c to t)
        }
        val champ = table(1)[0]
        for ((c, nt) in up) {
            moves.add((if (nt < tier[c]) "⬆ " else "⬇ ") + names[c] + " → " + (Countries.get(countryId)?.divisions?.getOrNull(nt - 1) ?: "División $nt"))
            tier[c] = nt
        }
        val r = java.util.Random(countryId * 104729L + season * 31L)
        val off = java.util.Random(countryId * 7919L + 2).nextGaussian() * 2.0
        for (i in 0 until N) {
            val target = Economy.tierMean[tier[i] - 1] + off
            str[i] = str[i] + (target - str[i]) * 0.3 + r.nextGaussian() * 1.4 + (if (i == champ) 0.8 else 0.0)
        }
        for (i in 0 until N) { pts[i] = 0; pl[i] = 0; w[i] = 0; d[i] = 0; l[i] = 0; gf[i] = 0; ga[i] = 0 }
        for (i in 0 until N * 3) sc[i] = 0
        season++; round = 0
    }

    companion object {
        private const val serialVersionUID = 1L
        const val N = 40
        const val ROUNDS = 18
    }
}
