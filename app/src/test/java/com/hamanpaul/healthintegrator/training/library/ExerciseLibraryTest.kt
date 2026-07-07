package com.hamanpaul.healthintegrator.training.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseLibraryTest {
    @Test fun version_is_2_after_namezh_completion() {
        assertEquals(2, ExerciseLibrary.VERSION)
    }

    @Test fun reseed_when_stored_behind_current() {
        assertTrue(ExerciseLibrary.shouldReseed(current = 2, stored = 0)) // 新安裝或舊版未記錄
        assertTrue(ExerciseLibrary.shouldReseed(current = 2, stored = 1))
    }

    @Test fun no_reseed_when_stored_at_or_ahead() {
        assertFalse(ExerciseLibrary.shouldReseed(current = 2, stored = 2))
        assertFalse(ExerciseLibrary.shouldReseed(current = 2, stored = 3)) // APK 降版不觸發
    }
}
