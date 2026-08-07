package com.hamanpaul.healthintegrator.ui

import com.hamanpaul.healthintegrator.settings.SmbSettings
import com.hamanpaul.healthintegrator.settings.isComplete
import java.net.URLEncoder

const val APP_VERSION = "0.0.1"

data class BugReportInfo(
    val version: String,
    val smbStatus: String,
    val lastSync: String,
    val permissionStatus: String,
)

fun formatSmbStatus(settings: SmbSettings?): String {
    return when {
        settings == null -> "未設定"
        settings.isComplete() -> "已設定 (${settings.host}/${settings.share})"
        else -> "設定不完整"
    }
}

fun formatPermissionStatus(granted: Boolean): String {
    return if (granted) "已授權" else "未授權"
}

fun buildBugReportBody(info: BugReportInfo): String {
    return """
        ## 系統資訊 / Debug Log
        - 版本號: ${info.version}
        - SMB 設定狀態: ${info.smbStatus}
        - 上次同步時間: ${info.lastSync}
        - Health Connect 權限: ${info.permissionStatus}

        ## 問題描述
        （請在此描述您遇到的問題）
    """.trimIndent()
}

fun buildGitHubIssueUrl(
    baseUrl: String = "https://github.com/hamanpaul/health-integrator/issues/new",
    info: BugReportInfo,
): String {
    val titleEncoded = URLEncoder.encode("[Bug Report] Health Integrator", "UTF-8").replace("+", "%20")
    val bodyEncoded = URLEncoder.encode(buildBugReportBody(info), "UTF-8").replace("+", "%20")
    return "$baseUrl?title=$titleEncoded&body=$bodyEncoded"
}
