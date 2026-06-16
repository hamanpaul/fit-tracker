package com.hamanpaul.healthintegrator.training.model

import org.junit.Assert.assertEquals
import org.junit.Test

class FatigueTest {
    @Test fun five_levels_in_order_with_labels() {
        assertEquals(
            listOf("暖身", "普通", "保留次數", "疲累", "嫑嫑"),
            Fatigue.entries.map { it.label },
        )
    }
    @Test fun maps_to_rir_4_down_to_0() {
        assertEquals(4, Fatigue.WARMUP.rir)
        assertEquals(3, Fatigue.NORMAL.rir)
        assertEquals(2, Fatigue.RESERVE.rir)
        assertEquals(1, Fatigue.TIRED.rir)
        assertEquals(0, Fatigue.SPENT.rir)
    }
}
