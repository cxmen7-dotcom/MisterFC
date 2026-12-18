package com.example.misterfc.engine

import kotlin.math.max
import kotlin.math.min

/** Evento programado desde la consola (fechas en milisegundos UTC). */
class GameEvent(
    val id: String,
    val type: String,
    val title: String,
    val message: String,
    val multiplier: Double,
    val start: Long,
    val end: Long,
    /** Solo para regalos de dinero: cantidad. */
    val amount: Long = 0L,
    /** Solo para regalos: código del jugador que lo recibe (vacío = todos). */
    val target: String = "",
    /** Solo para regalos de jugador: datos del jugador especial. */
    val pname: String = "",
    val nat: Int = 0,
    val age: Int = 0,
    val ovr: Int = 0,
    val pot: Int = 0,
    val pos: String = ""
) {
    fun activeAt(t: Long): Boolean = t in start until end
}

/** Multiplicadores activos en un momento dado (solo afectan al club del usuario). */
class Boosts(
    val trainingXp: Double = 1.0,
    val gate: Double = 1.0,
    val prize: Double = 1.0,
    val transferPrice: Double = 1.0
) {
    val any: Boolean get() = trainingXp != 1.0 || gate != 1.0 || prize != 1.0 || transferPrice != 1.0

    companion object { val NONE = Boosts() }
}

object Events {
    const val TRAINING_XP = "training_xp"
    const val GATE = "gate_income"
    const val PRIZE = "prize_money"
    const val TRANSFER = "transfer_discount"
    const val ANNOUNCEMENT = "announcement"
    const val GIFT = "gift_money"
    const val GIFT_PLAYER = "gift_player"
    const val MAX_GIFT = 10_000_000L

    /** Varios eventos del mismo tipo no se suman: gana el mejor. Los valores se limitan para evitar errores de tipeo. */
    fun boostsAt(events: List<GameEvent>, t: Long): Boosts {
        var xp = 1.0; var gate = 1.0; var prize = 1.0; var tr = 1.0
        for (e in events) {
            if (!e.activeAt(t)) continue
            when (e.type) {
                TRAINING_XP -> xp = max(xp, e.multiplier.coerceIn(1.0, 5.0))
                GATE -> gate = max(gate, e.multiplier.coerceIn(1.0, 5.0))
                PRIZE -> prize = max(prize, e.multiplier.coerceIn(1.0, 5.0))
                TRANSFER -> tr = min(tr, e.multiplier.coerceIn(0.3, 1.0))
            }
        }
        return Boosts(xp, gate, prize, tr)
    }

    private fun fmt(x: Double): String = if (x == Math.floor(x)) x.toInt().toString() else "%.1f".format(x)

    fun effectText(e: GameEvent): String = when (e.type) {
        TRAINING_XP -> "Entrenamiento ×${fmt(e.multiplier.coerceIn(1.0, 5.0))}"
        GATE -> "Taquilla ×${fmt(e.multiplier.coerceIn(1.0, 5.0))}"
        PRIZE -> "Premios ×${fmt(e.multiplier.coerceIn(1.0, 5.0))}"
        TRANSFER -> "Fichajes -${((1.0 - e.multiplier.coerceIn(0.3, 1.0)) * 100).toInt()}%"
        GIFT -> "Regalo de dinero"
        else -> ""
    }
}
