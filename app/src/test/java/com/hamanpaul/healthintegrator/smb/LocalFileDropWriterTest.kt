package com.hamanpaul.healthintegrator.smb

import com.hamanpaul.healthintegrator.bodycomp.DropPayload
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LocalFileDropWriterTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun payload() = DropPayload(
        recordUid = "bodycomp-2026-06-14",
        capturedAt = "2026-06-14T21:30:05+08:00",
        localDate = "2026-06-14",
        weightKg = 72.5,
    )

    @Test fun writes_only_final_json_no_tmp_left() = runTest {
        val dir = tmp.newFolder("inbox")
        LocalFileDropWriter(dir.toPath()).write(payload())
        val names = dir.list()!!.toList()
        assertTrue(names.contains("bodycomp-2026-06-14.json"))
        assertTrue(names.none { it.endsWith(".tmp") })
    }

    @Test fun resend_same_day_overwrites_not_duplicates() = runTest {
        val dir = tmp.newFolder("inbox")
        val w = LocalFileDropWriter(dir.toPath())
        w.write(payload()); w.write(payload())
        assertEquals(1, dir.list()!!.count { it == "bodycomp-2026-06-14.json" })
    }
}
