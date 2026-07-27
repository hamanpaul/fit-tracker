package com.hamanpaul.healthintegrator.health

import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.LeanBodyMassRecord
import androidx.health.connect.client.records.WeightRecord

object HealthPermissions {
    const val PROVIDER_NAME: String = "Google Health (Health Connect)"

    val READ: Set<String> = setOf(
        HealthPermission.getReadPermission(WeightRecord::class),
        HealthPermission.getReadPermission(BodyFatRecord::class),
        HealthPermission.getReadPermission(LeanBodyMassRecord::class),
    )

    fun getPermissionStatusText(granted: Boolean): String {
        return "$PROVIDER_NAME 權限：${if (granted) "已授權" else "未授權"}"
    }

    fun getUnavailableText(): String {
        return "此裝置未提供 $PROVIDER_NAME（請安裝或更新 $PROVIDER_NAME）。"
    }

    fun getGrantButtonText(): String {
        return "授權 $PROVIDER_NAME"
    }

    fun getBodyweightSummaryDescription(): String {
        return "手填摘要（算 KCAL 用；日後可由 $PROVIDER_NAME 撈）"
    }
}
