package com.hamanpaul.healthintegrator.smb

import com.hamanpaul.healthintegrator.bodycomp.DropPayload
import com.hamanpaul.healthintegrator.settings.SmbSettings
import com.hierynomus.msdtyp.AccessMask
import com.hierynomus.mssmb2.SMB2CreateDisposition
import com.hierynomus.mssmb2.SMB2ShareAccess
import com.hierynomus.smbj.SMBClient
import com.hierynomus.smbj.auth.AuthenticationContext
import com.hierynomus.smbj.share.DiskShare
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import java.net.InetSocketAddress
import java.net.Socket
import java.util.EnumSet

/**
 * 整合測試：對本地 Samba（127.0.0.1:445）跑真實 SMB drop，驗證原子 tmp→rename（I1）。
 * 連不上 Samba 時自動 skip（assumeTrue），不破壞一般 unit 跑。
 * 測試帳密為本地測試用 fixture（非正式 NAS 帳密）。
 */
class SmbDropWriterIntegrationTest {
    private val settings = SmbSettings(
        host = "127.0.0.1", share = "test", dropDir = "inbox/health-bodycomp",
        user = "paul_chen", password = "testpass",
    )
    private val uid = "bodycomp-2026-06-14"

    private fun reachable(): Boolean = try {
        Socket().use { it.connect(InetSocketAddress("127.0.0.1", 445), 1500) }; true
    } catch (e: Exception) { false }

    @Before fun requireSamba() = assumeTrue("需本地 Samba 127.0.0.1:445", reachable())

    private fun payload() = DropPayload(
        recordUid = uid, capturedAt = "2026-06-14T21:30:05+08:00",
        localDate = "2026-06-14", weightKg = 72.5, bodyFatPercent = 18.2,
    )

    private fun <T> onShare(block: (DiskShare) -> T): T =
        SMBClient().use { c ->
            c.connect(settings.host).use { conn ->
                val s = conn.authenticate(
                    AuthenticationContext(settings.user, settings.password.toCharArray(), ""),
                )
                (s.connectShare(settings.share) as DiskShare).use(block)
            }
        }

    private fun names(): List<String> = onShare { share ->
        share.list(settings.dropDir).map { it.fileName }.filter { it != "." && it != ".." }
    }

    private fun finalContent(): String? = onShare { share ->
        val p = "${settings.dropDir}/$uid.json"
        if (!share.fileExists(p)) null
        else share.openFile(
            p, EnumSet.of(AccessMask.GENERIC_READ), null,
            SMB2ShareAccess.ALL, SMB2CreateDisposition.FILE_OPEN, null,
        ).use { String(it.inputStream.readBytes()) }
    }

    @Test fun writes_atomic_json_no_tmp_left_and_overwrites_on_resend() = runBlocking {
        SmbDropWriter(settings).write(payload())
        val n = names()
        assertTrue("應有 $uid.json", n.contains("$uid.json"))
        assertTrue("不應留 .tmp（rename 應消耗 tmp）", n.none { it.endsWith(".tmp") })
        assertTrue("內容含 record_uid", finalContent()!!.contains(uid))

        // resend 同一 uid → atomic rename(replaceIfExists) → 仍單一檔，不重複
        SmbDropWriter(settings).write(payload())
        assertEquals(1, names().count { it == "$uid.json" })
        assertTrue(names().none { it.endsWith(".tmp") })
    }
}
