package com.hamanpaul.healthintegrator.training.session

import org.junit.Assert.assertEquals
import org.junit.Test

class SessionNamingTest {
    @Test fun composes_location_parts_date() {
        assertEquals("稻妻-腿胸背-2026-06-16",
            SessionNaming.compose("稻妻", listOf("腿", "胸", "背"), "2026-06-16"))
        assertEquals("健身房-肩臂-2026-06-16",
            SessionNaming.compose("健身房", listOf("肩", "臂"), "2026-06-16"))
        assertEquals("稻妻-腿-2026-06-16",
            SessionNaming.compose("稻妻", listOf("腿"), "2026-06-16"))
    }
    @Test fun no_parts_omits_middle_segment() {
        assertEquals("稻妻-2026-06-16", SessionNaming.compose("稻妻", emptyList(), "2026-06-16"))
    }
}
