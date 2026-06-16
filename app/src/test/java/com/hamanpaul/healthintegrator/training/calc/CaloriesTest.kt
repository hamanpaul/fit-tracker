package com.hamanpaul.healthintegrator.training.calc

import org.junit.Assert.assertEquals
import org.junit.Test

class CaloriesTest {
    private val H = 3_600_000L
    @Test fun met_times_weight_times_hours() {
        assertEquals(400.0, Calories.estimate(5.0, 80.0, 0L, H), 0.0001)
        assertEquals(200.0, Calories.estimate(5.0, 80.0, 0L, H / 2), 0.0001)
    }
    @Test fun zero_or_negative_duration_is_zero() {
        assertEquals(0.0, Calories.estimate(5.0, 80.0, 1000L, 1000L), 0.0)
        assertEquals(0.0, Calories.estimate(5.0, 80.0, 2000L, 1000L), 0.0)
    }
}
