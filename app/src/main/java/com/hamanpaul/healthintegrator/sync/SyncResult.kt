package com.hamanpaul.healthintegrator.sync

import com.hamanpaul.healthintegrator.bodycomp.DropPayload

sealed interface SyncResult {
    data class Synced(val payload: DropPayload) : SyncResult
    data object Skipped : SyncResult
    data object NoReading : SyncResult
}
