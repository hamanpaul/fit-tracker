package com.hamanpaul.healthintegrator.training.calc

object RestCountdown {
    fun remainingSeconds(startedAtMillis: Long, totalSeconds: Int, nowMillis: Long): Int {
        val elapsed = ((nowMillis - startedAtMillis) / 1000).toInt()
        return (totalSeconds - elapsed).coerceAtLeast(0)
    }
}
