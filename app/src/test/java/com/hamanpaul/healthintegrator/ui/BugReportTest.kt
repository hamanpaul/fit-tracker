package com.hamanpaul.healthintegrator.ui

import com.hamanpaul.healthintegrator.settings.SmbSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BugReportTest {

    @Test
    fun formatSmbStatus_nullSettings_returnsNotConfigured() {
        assertEquals("未設定", formatSmbStatus(null))
    }

    @Test
    fun formatSmbStatus_completeSettings_returnsConfiguredWithHostAndShare() {
        val settings = SmbSettings(
            host = "192.168.1.100",
            share = "share",
            dropDir = "dir",
            user = "user",
            password = "pass",
        )
        assertEquals("已設定 (192.168.1.100/share)", formatSmbStatus(settings))
    }

    @Test
    fun formatSmbStatus_incompleteSettings_returnsIncomplete() {
        val settings = SmbSettings(
            host = "",
            share = "share",
            dropDir = "dir",
            user = "user",
            password = "pass",
        )
        assertEquals("設定不完整", formatSmbStatus(settings))
    }

    @Test
    fun formatPermissionStatus_trueAndFalse() {
        assertEquals("已授權", formatPermissionStatus(true))
        assertEquals("未授權", formatPermissionStatus(false))
    }

    @Test
    fun buildBugReportBody_formatsAllFields() {
        val info = BugReportInfo(
            version = "0.0.1",
            smbStatus = "已設定 (192.168.10.10/1T-CLAW)",
            lastSync = "2026-08-07",
            permissionStatus = "已授權",
        )
        val body = buildBugReportBody(info)
        assertTrue(body.contains("版本號: 0.0.1"))
        assertTrue(body.contains("SMB 設定狀態: 已設定 (192.168.10.10/1T-CLAW)"))
        assertTrue(body.contains("上次同步時間: 2026-08-07"))
        assertTrue(body.contains("Health Connect 權限: 已授權"))
    }

    @Test
    fun buildGitHubIssueUrl_containsBaseUrlAndEncodedParams() {
        val info = BugReportInfo(
            version = "0.0.1",
            smbStatus = "未設定",
            lastSync = "（尚未同步）",
            permissionStatus = "未授權",
        )
        val url = buildGitHubIssueUrl("https://github.com/test/repo/issues/new", info)
        assertTrue(url.startsWith("https://github.com/test/repo/issues/new?title="))
        assertTrue(url.contains("title=%5BBug%20Report%5D%20Health%20Integrator"))
        assertTrue(url.contains("body="))
    }
}
