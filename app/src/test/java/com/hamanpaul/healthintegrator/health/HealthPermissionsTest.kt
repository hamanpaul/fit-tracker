package com.hamanpaul.healthintegrator.health

import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.LeanBodyMassRecord
import androidx.health.connect.client.records.WeightRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HealthPermissionsTest {

    @Test
    fun testPermissionsReadSetContainsRequiredPermissions() {
        val permissions = HealthPermissions.READ
        assertEquals(3, permissions.size)
        assertTrue(permissions.contains(HealthPermission.getReadPermission(WeightRecord::class)))
        assertTrue(permissions.contains(HealthPermission.getReadPermission(BodyFatRecord::class)))
        assertTrue(permissions.contains(HealthPermission.getReadPermission(LeanBodyMassRecord::class)))
    }

    @Test
    fun testProviderNameMatchesGoogleHealthSpec() {
        assertEquals("Google Health (Health Connect)", HealthPermissions.PROVIDER_NAME)
    }

    @Test
    fun testPermissionStatusTextMatchesGoogleHealthSpec() {
        assertEquals(
            "Google Health (Health Connect) 權限：已授權",
            HealthPermissions.getPermissionStatusText(granted = true),
        )
        assertEquals(
            "Google Health (Health Connect) 權限：未授權",
            HealthPermissions.getPermissionStatusText(granted = false),
        )
    }

    @Test
    fun testUnavailableTextMatchesGoogleHealthSpec() {
        assertEquals(
            "此裝置未提供 Google Health (Health Connect)（請安裝或更新 Google Health (Health Connect)）。",
            HealthPermissions.getUnavailableText(),
        )
    }

    @Test
    fun testGrantButtonTextMatchesGoogleHealthSpec() {
        assertEquals(
            "授權 Google Health (Health Connect)",
            HealthPermissions.getGrantButtonText(),
        )
    }

    @Test
    fun testBodyweightSummaryDescriptionMatchesGoogleHealthSpec() {
        assertEquals(
            "手填摘要（算 KCAL 用；日後可由 Google Health (Health Connect) 撈）",
            HealthPermissions.getBodyweightSummaryDescription(),
        )
    }
}
