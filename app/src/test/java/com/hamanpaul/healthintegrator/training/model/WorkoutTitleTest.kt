package com.hamanpaul.healthintegrator.training.model

import org.junit.Assert.assertEquals
import org.junit.Test

class WorkoutTitleTest {
    private fun title(subject: String?, name: String?) = Workout(startedAt = 1L, subject = subject, name = name).title

    @Test fun subject_wins_then_name() {
        assertEquals("腿日", title("腿日", "舊名"))
        assertEquals("舊名", title(null, "舊名"))
    }

    @Test fun blank_counts_as_untitled() {
        assertEquals("(未命名)", title("", ""))
        assertEquals("(未命名)", title(null, null))
    }
}
