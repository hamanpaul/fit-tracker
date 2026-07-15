package com.hamanpaul.healthintegrator.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.flow.first

private val Context.dataStore by preferencesDataStore(name = "smb_settings")

class SettingsStore private constructor(
    context: Context,
    private val securePrefsFactory: (() -> SharedPreferences)?,
) {
    private val context = context.applicationContext

    constructor(context: Context) : this(context, null)

    internal constructor(context: Context, securePrefs: SharedPreferences) : this(context, { securePrefs })

    private val kHost = stringPreferencesKey("host")
    private val kShare = stringPreferencesKey("share")
    private val kDir = stringPreferencesKey("dropDir")
    private val kDomain = stringPreferencesKey("domain")
    private val kUser = stringPreferencesKey("user")

    private val securePrefs by lazy {
        securePrefsFactory?.invoke() ?: run {
            val master = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
            EncryptedSharedPreferences.create(
                context, SECURE_FILE, master,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
            )
        }
    }

    suspend fun load(): SmbSettings? {
        val p = context.dataStore.data.first()
        val host = p[kHost] ?: return null
        val pwd = securePrefs.getString(PASSWORD_KEY, null) ?: return null
        return SmbSettings(
            host = host,
            share = p[kShare] ?: "1T-CLAW",
            dropDir = p[kDir] ?: "clawed/inbox/health-bodycomp",
            domain = p[kDomain] ?: "",
            user = p[kUser] ?: "",
            password = pwd,
        ).takeIf { it.isComplete() }
    }

    suspend fun save(s: SmbSettings) {
        require(s.isComplete()) { "Incomplete SMB settings" }
        context.dataStore.edit {
            it[kHost] = s.host; it[kShare] = s.share; it[kDir] = s.dropDir
            it[kDomain] = s.domain; it[kUser] = s.user
        }
        securePrefs.edit().putString(PASSWORD_KEY, s.password).apply()
    }

    /** 先同步清除 credential；失敗時保留 metadata，避免 UI 誤報 reset 成功。 */
    suspend fun clear() {
        val priorPassword = securePrefs.getString(PASSWORD_KEY, null)
        if (!securePrefs.edit().remove(PASSWORD_KEY).commit()) {
            // Android SharedPreferences 在 disk failure 前已更新 process-memory；先還原，避免 retry 假成功。
            if (priorPassword != null) {
                securePrefs.edit().putString(PASSWORD_KEY, priorPassword).apply()
            }
            error("Unable to clear SMB credentials")
        }
        context.dataStore.edit {
            it.remove(kHost)
            it.remove(kShare)
            it.remove(kDir)
            it.remove(kDomain)
            it.remove(kUser)
        }
    }

    private companion object {
        const val SECURE_FILE = "smb_secure"
        const val PASSWORD_KEY = "password"
    }
}

internal fun SmbSettings.isComplete(): Boolean =
    host.isNotBlank() && share.isNotBlank() && dropDir.isNotBlank() &&
        user.isNotBlank() && password.isNotBlank()
