package com.hamanpaul.healthintegrator.training.calc

import org.junit.Assert.assertEquals
import org.junit.Test

class OneRepMaxTest {
    @Test fun epley_formula() {
        assertEquals(100.0, OneRepMax.epley(100.0, 1), 0.0) // 1 rep = 自身
        assertEquals(100.0 * (1 + 5.0 / 30), OneRepMax.epley(100.0, 5), 1e-9)
    }

    @Test fun zero_reps_is_zero() = assertEquals(0.0, OneRepMax.epley(100.0, 0), 0.0)
}
