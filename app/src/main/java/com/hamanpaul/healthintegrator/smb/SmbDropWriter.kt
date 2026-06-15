package com.hamanpaul.healthintegrator.smb

import com.hamanpaul.healthintegrator.bodycomp.BodyCompJson
import com.hamanpaul.healthintegrator.bodycomp.DropPayload
import com.hamanpaul.healthintegrator.settings.SmbSettings

/** body-comp drop：委派通用 [SmbFileDropper] 做 atomic tmp→rename 落檔。 */
class SmbDropWriter(private val settings: SmbSettings) : DropWriter {
    private val dropper = SmbFileDropper(settings)

    override suspend fun write(payload: DropPayload) =
        dropper.drop(settings.dropDir, AtomicDrop.finalName(payload), BodyCompJson.bytes(payload))
}
