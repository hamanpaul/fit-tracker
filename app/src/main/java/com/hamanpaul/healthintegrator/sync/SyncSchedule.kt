package com.hamanpaul.healthintegrator.sync

import java.time.Duration
import java.time.LocalTime
import java.time.ZonedDateTime

object SyncSchedule {
    val SYNC_TIME: LocalTime = LocalTime.of(21, 30)

    fun nextRunDelayMillis(now: ZonedDateTime, at: LocalTime = SYNC_TIME): Long {
        var next = now.toLocalDate().atTime(at).atZone(now.zone)
        if (!next.isAfter(now)) next = next.plusDays(1)
        return Duration.between(now, next).toMillis()
    }
}
