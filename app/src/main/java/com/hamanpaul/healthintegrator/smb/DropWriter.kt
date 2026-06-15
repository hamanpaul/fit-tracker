package com.hamanpaul.healthintegrator.smb

import com.hamanpaul.healthintegrator.bodycomp.DropPayload

interface DropWriter {
    suspend fun write(payload: DropPayload)
}
