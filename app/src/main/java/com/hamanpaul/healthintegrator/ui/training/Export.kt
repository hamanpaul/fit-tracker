package com.hamanpaul.healthintegrator.ui.training

import android.content.Context
import com.hamanpaul.healthintegrator.settings.SettingsStore
import com.hamanpaul.healthintegrator.smb.SmbFileDropper
import com.hamanpaul.healthintegrator.training.export.GarminStrengthJson
import com.hamanpaul.healthintegrator.training.export.GarminStrengthPayload

/** 把 garmin-strength payload 經 SMB 落檔；成功回 true，未設定/連不上回 false（可重試）。 */
suspend fun exportGarminStrength(context: Context, payload: GarminStrengthPayload): Boolean = try {
    val smb = SettingsStore(context).load()
    if (smb == null) {
        false
    } else {
        SmbFileDropper(smb).drop(
            "clawed/inbox/garmin-strength",
            "${payload.recordUid}.json",
            GarminStrengthJson.bytes(payload),
        )
        true
    }
} catch (e: Exception) {
    android.util.Log.w("TrainingUi", "garmin-strength export failed", e)
    false
}
