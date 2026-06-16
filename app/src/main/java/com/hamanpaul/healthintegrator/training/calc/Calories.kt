package com.hamanpaul.healthintegrator.training.calc

/** KCAL = MET × 體重kg × 時長小時（時長由 started/finished 求得；非正時長回 0）。 */
object Calories {
    fun estimate(met: Double, bodyweightKg: Double, startedAt: Long, finishedAt: Long): Double {
        val hours = (finishedAt - startedAt).coerceAtLeast(0L) / 3_600_000.0
        return met * bodyweightKg * hours
    }
}
