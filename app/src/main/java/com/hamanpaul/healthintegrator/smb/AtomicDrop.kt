package com.hamanpaul.healthintegrator.smb

import com.hamanpaul.healthintegrator.bodycomp.DropPayload

object AtomicDrop {
    fun tmpName(p: DropPayload) = "${p.recordUid}.json.tmp"
    fun finalName(p: DropPayload) = "${p.recordUid}.json"
}
