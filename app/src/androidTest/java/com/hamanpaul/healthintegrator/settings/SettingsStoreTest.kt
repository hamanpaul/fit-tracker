package com.hamanpaul.healthintegrator.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsStoreTest {
    private lateinit var context: Context
    private lateinit var store: SettingsStore

    @Before fun setUp() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        store = SettingsStore(context)
        store.clear()
    }

    @After fun tearDown() = runBlocking {
        SettingsStore(context).clear()
    }

    @Test fun clear_removes_metadata_and_encrypted_password() = runBlocking {
        store.save(testSettings())
        assertNotNull(store.load())
        assertTrue(encryptedPreferences().contains(PASSWORD_KEY))

        store.clear()

        assertNull(store.load())
        assertFalse(encryptedPreferences().contains(PASSWORD_KEY))
    }

    @Test fun failed_password_commit_throws_and_keeps_metadata_active() = runBlocking {
        store.save(testSettings())
        val failingStore = SettingsStore(
            context,
            FailingCommitSharedPreferences(encryptedPreferences()),
        )

        val failure = runCatching { failingStore.clear() }.exceptionOrNull()

        assertNotNull(failure)
        assertNotNull(store.load())
        assertTrue(encryptedPreferences().contains(PASSWORD_KEY))

        store.clear()
        assertNull(store.load())
        assertFalse(encryptedPreferences().contains(PASSWORD_KEY))
    }

    private fun encryptedPreferences(): SharedPreferences {
        val master = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        return EncryptedSharedPreferences.create(
            context,
            SECURE_FILE,
            master,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    private fun testSettings() = SmbSettings(
        host = "192.0.2.10",
        share = "test-share",
        dropDir = "test/drop",
        domain = "test-domain",
        user = "test-user",
        password = "test-password",
    )

    private class FailingCommitSharedPreferences(
        private val delegate: SharedPreferences,
    ) : SharedPreferences by delegate {
        override fun edit(): SharedPreferences.Editor {
            val editor = delegate.edit()
            return object : SharedPreferences.Editor by editor {
                override fun remove(key: String): SharedPreferences.Editor {
                    editor.remove(key)
                    return this
                }

                override fun commit(): Boolean {
                    editor.commit()
                    return false
                }
            }
        }
    }

    private companion object {
        const val SECURE_FILE = "smb_secure"
        const val PASSWORD_KEY = "password"
    }
}
