package com.hamanpaul.healthintegrator.training.model

import org.junit.Assert.assertEquals
import org.junit.Test

/** Legacy RIR tests replaced by FatigueRpeTest; keep as a minimal smoke-test that entries compile. */
class FatigueTest {
    @Test fun six_entries_exist() {
        assertEquals(6, Fatigue.entries.size)
    }
    @Test fun rir_descends_from_warm_up_to_maximal() {
        assertEquals(5, Fatigue.WARM_UP.rir)
        assertEquals(4, Fatigue.EASY.rir)
        assertEquals(3, Fatigue.MODERATE.rir)
        assertEquals(2, Fatigue.HARD.rir)
        assertEquals(1, Fatigue.VERY_HARD.rir)
        assertEquals(0, Fatigue.MAXIMAL.rir)
    }
}
