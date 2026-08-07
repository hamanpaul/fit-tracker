package com.hamanpaul.healthintegrator.sync

import com.hamanpaul.healthintegrator.settings.SmbSettings

sealed interface SyncTriggerResult {
    data object SmbNotConfigured : SyncTriggerResult
    data object SyncTriggered : SyncTriggerResult
}

suspend fun evaluateSyncTrigger(
    loadSettings: suspend () -> SmbSettings?,
    onSyncNow: () -> Unit,
): SyncTriggerResult {
    val settings = loadSettings()
    return if (settings == null) {
        SyncTriggerResult.SmbNotConfigured
    } else {
        onSyncNow()
        SyncTriggerResult.SyncTriggered
    }
}

fun SyncTriggerResult.getToastMessage(): String = when (this) {
    SyncTriggerResult.SmbNotConfigured -> "請先完成 SMB 設定"
    SyncTriggerResult.SyncTriggered -> "已觸發重新同步"
}
