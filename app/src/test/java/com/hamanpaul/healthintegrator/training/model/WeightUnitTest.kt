package com.hamanpaul.healthintegrator.training.model

import org.junit.Assert.assertEquals
import org.junit.Test

class WeightUnitTest {
    @Test fun kg_lb_round_trip_and_display() {
        assertEquals(100.0, WeightUnit.LB.fromKg(45.359237), 0.05) // 45.36kg ≈ 100lb
        assertEquals(45.36, WeightUnit.LB.toKg(100.0), 0.01)
        assertEquals(72.5, WeightUnit.KG.fromKg(72.5), 0.0)
        assertEquals(72.5, WeightUnit.KG.toKg(72.5), 0.0)
        assertEquals(159.8, WeightUnit.LB.displayFromKg(72.5), 0.0) // 72.5kg→159.83→四捨五入0.1
    }
}
