package com.example.misterfc.engine

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.roundToInt

/** Constantes económicas y de nivel por división (índice 0 = división 1). */
object Economy {
    /** Todo el dinero que se muestra se multiplica por esto (el juego calcula con cifras pequeñas). */
    const val UNIT = 100L
    val tierMean = doubleArrayOf(70.0, 61.0, 53.0, 46.0)
    val rep = intArrayOf(70, 50, 35, 20)
    val baseCap = intArrayOf(9000, 5000, 2800, 1500)
    val price = intArrayOf(9, 7, 5, 4)
    val tv = intArrayOf(9000, 4500, 2200, 1500)
    val sponsorBase = intArrayOf(12000, 6000, 3000, 2000)
    val startMoney = longArrayOf(1_500_000, 400_000, 120_000, 50_000)
    val prize = intArrayOf(500_000, 220_000, 90_000, 45_000)
    val scale = doubleArrayOf(12.0, 5.0, 2.2, 1.0)
    val cupPrize = intArrayOf(5_000, 8_000, 12_000, 20_000, 50_000)

    fun value(p: Player): Int {
        val eff = p.ovr + if (p.age <= 23) 0.45 * (p.pot - p.ovr) else 0.0
        var v = 4000.0 * exp(0.105 * (eff - 40.0))
        val ageF = when {
            p.age <= 25 -> 1.0
            p.age <= 29 -> 1.0 - 0.03 * (p.age - 25)
            else -> max(0.1, 0.88 - 0.15 * (p.age - 29))
        }
        v *= ageF
        return max(2000, (v / 500.0).roundToInt() * 500)
    }

    fun wageFor(p: Player): Int = max(40, ((value(p) * 0.012) / 10.0).roundToInt() * 10)

    fun upkeep(c: Club): Int =
        ((c.trainingLevel + c.youthLevel + c.scoutLevel - 3) * 40 * scale[c.tier - 1] + c.capacity * 0.05).toInt()

    fun upgradeCost(c: Club, f: Facility): Int {
        val s = scale[c.tier - 1]
        return when (f) {
            Facility.STADIUM -> (c.capacity * 0.2 * price[c.tier - 1] * 12.0).toInt()
            Facility.TRAINING -> (6000 * s * Math.pow(c.trainingLevel.toDouble(), 1.3)).toInt()
            Facility.YOUTH -> (6000 * s * Math.pow(c.youthLevel.toDouble(), 1.3)).toInt()
            Facility.SCOUT -> (4000 * s * Math.pow(c.scoutLevel.toDouble(), 1.3)).toInt()
        }
    }

    fun level(c: Club, f: Facility): Int = when (f) {
        Facility.STADIUM -> c.stadiumLevel
        Facility.TRAINING -> c.trainingLevel
        Facility.YOUTH -> c.youthLevel
        Facility.SCOUT -> c.scoutLevel
    }
}
