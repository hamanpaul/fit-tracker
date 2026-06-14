package com.hamanpaul.healthintegrator.smb

import com.hamanpaul.healthintegrator.bodycomp.BodyCompJson
import com.hamanpaul.healthintegrator.bodycomp.DropPayload
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

class LocalFileDropWriter(private val dir: Path) : DropWriter {
    override suspend fun write(payload: DropPayload) = withContext(Dispatchers.IO) {
        Files.createDirectories(dir)
        val tmp = dir.resolve(AtomicDrop.tmpName(payload))
        val fin = dir.resolve(AtomicDrop.finalName(payload))
        Files.write(tmp, BodyCompJson.bytes(payload))
        try {
            Files.move(tmp, fin, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } catch (e: java.nio.file.AtomicMoveNotSupportedException) {
            Files.move(tmp, fin, StandardCopyOption.REPLACE_EXISTING)
        }
        Unit
    }
}
