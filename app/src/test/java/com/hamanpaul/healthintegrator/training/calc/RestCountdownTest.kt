package com.hamanpaul.healthintegrator.training.calc

import org.junit.Assert.assertEquals
import org.junit.Test

class RestCountdownTest {
    @Test fun remaining_seconds() {
        // 開始於 t=1000s,共 90s,現在 t=1030s → 剩 60s
        assertEquals(60, RestCountdown.remainingSeconds(startedAtMillis = 1_000_000, totalSeconds = 90, nowMillis = 1_030_000))
        // 已超時 → 0(不為負)
        assertEquals(0, RestCountdown.remainingSeconds(1_000_000, 90, 1_200_000))
        // 剛開始 → 全額
        assertEquals(90, RestCountdown.remainingSeconds(1_000_000, 90, 1_000_000))
    }
}
