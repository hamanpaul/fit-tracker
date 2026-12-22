package com.hamanpaul.healthintegrator.settings

import android.content.Context
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class RemovedFeatureSettingsTest {
    @Test fun old_smb_and_sync_settings_are_deleted() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("smb_secure", Context.MODE_PRIVATE).edit().putString("password", "x").commit()
        val files = listOf(
            File(context.dataDir, "shared_prefs/smb_secure.xml"),
            context.preferencesDataStoreFile("smb_settings"),
            context.preferencesDataStoreFile("sync_state"),
        )
        files.drop(1).forEach { it.parentFile!!.mkdirs(); it.writeText("x") }
        assertTrue(files.all { it.exists() })

        deleteRemovedFeatureSettings(context)

        assertFalse(files.any { it.exists() })
    }
}
