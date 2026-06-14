package com.hamanpaul.healthintegrator.bodycomp

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class RecordUidTest {
    @Test fun stable_uid_per_local_date() {
        assertEquals("bodycomp-2026-06-14", RecordUid.forDate(LocalDate.of(2026, 6, 14)))
        assertEquals(
            RecordUid.forDate(LocalDate.of(2026, 6, 14)),
            RecordUid.forDate(LocalDate.of(2026, 6, 14)),
        )
    }
}
