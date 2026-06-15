package com.hamanpaul.healthintegrator.smb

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

/**
 * 通用 atomic SMB 落檔：寫 `<dir>/<fileName>.tmp` 再 rename 成 `<dir>/<fileName>`。
 * rename 開檔用 DELETE + FILE_READ_ATTRIBUTES（GENERIC_ALL 會被 Samba 回 STATUS_ACCESS_DENIED）。
 */
class SmbFileDropper(private val settings: SmbSettings) {
    suspend fun drop(dir: String, fileName: String, bytes: ByteArray) = withContext(Dispatchers.IO) {
        val tmpPath = "$dir/$fileName.tmp"
        val finalPath = "$dir/$fileName"
        SMBClient().use { client ->
            client.connect(settings.host).use { conn ->
                val ac = AuthenticationContext(settings.user, settings.password.toCharArray(), settings.domain)
                (conn.authenticate(ac).connectShare(settings.share) as DiskShare).use { share ->
                    ensureDir(share, dir)
                    share.openFile(
                        tmpPath, EnumSet.of(AccessMask.GENERIC_WRITE), null,
                        SMB2ShareAccess.ALL, SMB2CreateDisposition.FILE_OVERWRITE_IF, null,
                    ).use { it.write(bytes, 0L) }
                    share.openFile(
                        tmpPath, EnumSet.of(AccessMask.DELETE, AccessMask.FILE_READ_ATTRIBUTES), null,
                        SMB2ShareAccess.ALL, SMB2CreateDisposition.FILE_OPEN, null,
                    ).use { it.rename(finalPath, true) }
                }
            }
        }
        Unit
    }

    private fun ensureDir(share: DiskShare, dir: String) {
        var acc = ""
        for (p in dir.split('/').filter { it.isNotEmpty() }) {
            acc = if (acc.isEmpty()) p else "$acc/$p"
            if (!share.folderExists(acc)) share.mkdir(acc)
        }
    }
}
