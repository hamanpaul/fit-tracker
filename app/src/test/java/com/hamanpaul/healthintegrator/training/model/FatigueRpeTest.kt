package com.hamanpaul.healthintegrator.training.model

import org.junit.Assert.assertEquals
import org.junit.Test

class FatigueRpeTest {
    @Test fun six_rpe_bands_in_order_with_labels() {
        val e = Fatigue.entries
        assertEquals(6, e.size)
        assertEquals(listOf("Warm-Up", "1–3 Easy", "4–6 Moderate", "7–8 Hard", "9 Very Hard", "10 Maximal"), e.map { it.label })
        assertEquals(Fatigue.WARM_UP, e.first())
        assertEquals(Fatigue.MAXIMAL, e.last())
    }
}
