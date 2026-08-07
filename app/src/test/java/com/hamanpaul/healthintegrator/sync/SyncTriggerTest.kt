package com.hamanpaul.healthintegrator.sync

import com.hamanpaul.healthintegrator.settings.SmbSettings
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncTriggerTest {

    @Test
    fun evaluateSyncTrigger_whenSettingsNull_returnsSmbNotConfiguredAndDoesNotSync() = runTest {
        var syncCalled = false
        val result = evaluateSyncTrigger(
            loadSettings = { null },
            onSyncNow = { syncCalled = true },
        )

        assertEquals(SyncTriggerResult.SmbNotConfigured, result)
        assertFalse(syncCalled)
        assertEquals("請先完成 SMB 設定", result.getToastMessage())
    }

    @Test
    fun evaluateSyncTrigger_whenSettingsPresent_returnsSyncTriggeredAndCallsSync() = runTest {
        var syncCalled = false
        val fakeSettings = SmbSettings(
            host = "192.168.1.1",
            share = "share",
            dropDir = "dir",
            user = "user",
            password = "pwd",
        )
        val result = evaluateSyncTrigger(
            loadSettings = { fakeSettings },
            onSyncNow = { syncCalled = true },
        )

        assertEquals(SyncTriggerResult.SyncTriggered, result)
        assertTrue(syncCalled)
        assertEquals("已觸發重新同步", result.getToastMessage())
    }
}
