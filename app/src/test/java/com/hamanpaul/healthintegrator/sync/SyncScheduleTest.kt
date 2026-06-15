package com.hamanpaul.healthintegrator.sync

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class SyncScheduleTest {
    private val tpe = ZoneId.of("Asia/Taipei")

    @Test fun before_2130_runs_same_day() {
        val now = LocalDateTime.of(2026, 6, 14, 20, 0).atZone(tpe)
        val delay = SyncSchedule.nextRunDelayMillis(now)
        assertEquals(90L * 60 * 1000, delay)
    }

    @Test fun after_2130_runs_next_day() {
        val now = LocalDateTime.of(2026, 6, 14, 22, 0).atZone(tpe)
        val delay = SyncSchedule.nextRunDelayMillis(now)
        assertEquals((23L * 60 + 30) * 60 * 1000, delay)
    }
}
