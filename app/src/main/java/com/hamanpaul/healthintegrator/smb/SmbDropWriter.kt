package com.hamanpaul.healthintegrator.smb

import com.hamanpaul.healthintegrator.bodycomp.BodyCompJson
import com.hamanpaul.healthintegrator.bodycomp.DropPayload
import com.hamanpaul.healthintegrator.settings.SmbSettings
import com.hierynomus.msdtyp.AccessMask
import com.hierynomus.mssmb2.SMB2CreateDisposition
import com.hierynomus.mssmb2.SMB2ShareAccess
import com.hierynomus.smbj.SMBClient
import com.hierynomus.smbj.auth.AuthenticationContext
import com.hierynomus.smbj.share.DiskShare
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.EnumSet

class SmbDropWriter(private val settings: SmbSettings) : DropWriter {
    override suspend fun write(payload: DropPayload) = withContext(Dispatchers.IO) {
        val bytes = BodyCompJson.bytes(payload)
        val tmpPath = "${settings.dropDir}/${AtomicDrop.tmpName(payload)}"
        val finalPath = "${settings.dropDir}/${AtomicDrop.finalName(payload)}"
        SMBClient().use { client ->
            client.connect(settings.host).use { conn ->
                val ac = AuthenticationContext(
                    settings.user, settings.password.toCharArray(), settings.domain,
                )
                val session = conn.authenticate(ac)
                (session.connectShare(settings.share) as DiskShare).use { share ->
                    ensureDir(share, settings.dropDir)
                    // payload 為 <1KB JSON，單次寫入 offset 0；非通用大檔 writer（I2）。
                    share.openFile(
                        tmpPath,
                        EnumSet.of(AccessMask.GENERIC_WRITE),
                        null,
                        SMB2ShareAccess.ALL,
                        SMB2CreateDisposition.FILE_OVERWRITE_IF,
                        null,
                    ).use { f -> f.write(bytes, 0L) }
                    // 直接 rename(replaceIfExists=true)（伺服器端原子替換），不先 rm，
                    // 以免 consumer 的 *.json glob 撞上「舊檔已刪、新檔未到」空窗（I1）。
                    // 依賴 SMB FILE_RENAME_INFORMATION 的 ReplaceIfExists；待 Synology e2e 確認。
                    share.openFile(
                        tmpPath,
                        EnumSet.of(AccessMask.GENERIC_ALL),
                        null,
                        SMB2ShareAccess.ALL,
                        SMB2CreateDisposition.FILE_OPEN,
                        null,
                    ).use { f -> f.rename(finalPath, true) }
                }
            }
        }
        Unit
    }

    private fun ensureDir(share: DiskShare, dir: String) {
        val parts = dir.split('/').filter { it.isNotEmpty() }
        var acc = ""
        for (p in parts) {
            acc = if (acc.isEmpty()) p else "$acc/$p"
            if (!share.folderExists(acc)) share.mkdir(acc)
        }
    }
}
