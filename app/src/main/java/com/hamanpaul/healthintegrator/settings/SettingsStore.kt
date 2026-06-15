package com.hamanpaul.healthintegrator.settings

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.flow.first

private val Context.dataStore by preferencesDataStore(name = "smb_settings")

class SettingsStore(private val context: Context) {
    private val kHost = stringPreferencesKey("host")
    private val kShare = stringPreferencesKey("share")
    private val kDir = stringPreferencesKey("dropDir")
    private val kDomain = stringPreferencesKey("domain")
    private val kUser = stringPreferencesKey("user")

    private val securePrefs by lazy {
        val master = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
        EncryptedSharedPreferences.create(
            context, "smb_secure", master,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    suspend fun load(): SmbSettings? {
        val p = context.dataStore.data.first()
        val host = p[kHost] ?: return null
        val pwd = securePrefs.getString("password", null) ?: return null
        return SmbSettings(
            host = host,
            share = p[kShare] ?: "1T-CLAW",
            dropDir = p[kDir] ?: "clawed/inbox/health-bodycomp",
            domain = p[kDomain] ?: "",
            user = p[kUser] ?: "",
            password = pwd,
        )
    }

    suspend fun save(s: SmbSettings) {
        context.dataStore.edit {
            it[kHost] = s.host; it[kShare] = s.share; it[kDir] = s.dropDir
            it[kDomain] = s.domain; it[kUser] = s.user
        }
        securePrefs.edit().putString("password", s.password).apply()
    }
}
