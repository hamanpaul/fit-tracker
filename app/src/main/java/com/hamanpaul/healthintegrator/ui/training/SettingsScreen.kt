package com.hamanpaul.healthintegrator.ui.training

import android.content.Context
import android.widget.LinearLayout
import android.widget.TextView
import com.hamanpaul.healthintegrator.settings.TrainingPrefs
import com.hamanpaul.healthintegrator.training.model.WeightUnit
import com.hamanpaul.healthintegrator.training.model.formatNumber
import com.hamanpaul.healthintegrator.training.session.Locations
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

class SettingsScreen(
    context: Context, private val scope: CoroutineScope, private val prefs: TrainingPrefs,
    private var unit: WeightUnit, private val onUnit: (WeightUnit) -> Unit,
    private val resetPreferences: suspend () -> Unit = { prefs.resetUserPreferences() },
    private val onExport: () -> Unit = {}, private val onImport: () -> Unit = {},
) : LinearLayout(context) {
    private var locations = emptyList<String>()
    private lateinit var bodyweight: Field
    private lateinit var met: Field
    private lateinit var units: LinearLayout
    private lateinit var places: LinearLayout
    private lateinit var feedback: TextView

    init {
        orientation = VERTICAL
        scroll {
            pad(16, 16)
            text("手填摘要（算 KCAL 用）")
            bodyweight = number("體重(kg)", "training-settings-bodyweight", 0.0, prefs::setBodyweightKg)
            met = number("MET", "training-settings-met", TrainingPrefs.DEFAULT_MET, prefs::setMet)
            text("單位").margin(top = 12)
            units = row()
            text("地點").margin(top = 12)
            places = column()
            row {
                margin(top = 12, bottom = 12)
                val name = field("新增地點", weight = 1f) {}
                button("加", filled = true) {
                    val updated = Locations.add(locations, name.value)
                    if (updated != locations) name.value = ""
                    updateLocations(updated)
                }.margin(left = 8)
            }
            text("備份")
            row {
                margin(bottom = 12)
                button("匯出紀錄", "backup-export", filled = true, onClick = onExport).margin(right = 8)
                button("匯入紀錄", "backup-import", onClick = onImport)
            }
            button("重設訓練偏好", "training-prefs-reset", onClick = ::confirmReset)
            feedback = text("", tag = "training-settings-feedback")
        }
        showUnits()
        scope.launch { reload() }
    }

    private suspend fun reload() {
        bodyweight.value = prefs.bodyweightKg().let { if (it == 0.0) "" else formatNumber(it) }
        met.value = formatNumber(prefs.met())
        locations = prefs.locations()
        showLocations()
    }

    /** 每次輸入都更新文字；能解析成數字才存檔，清空則存回預設值 [blank]。 */
    private fun LinearLayout.number(label: String, tag: String, blank: Double, save: suspend (Double) -> Unit): Field {
        return field(label, tag = tag, type = DECIMAL, width = 280.dp) { text ->
            (if (text.isBlank()) blank else text.toDoubleOrNull()?.takeIf(Double::isFinite))?.let { scope.launch { save(it) } }
        }.apply { margin(top = 12) }
    }

    private fun showUnits() {
        units.removeAllViews()
        WeightUnit.entries.forEach { u ->
            units.button(u.label, filled = true, enabled = unit != u) {
                scope.launch { prefs.setWeightUnit(u) }
                changeUnit(u)
            }.margin(right = 8)
        }
    }

    private fun changeUnit(u: WeightUnit) { unit = u; showUnits(); onUnit(u) }

    private fun showLocations() {
        places.removeAllViews()
        locations.forEach { location ->
            places.row {
                text(location, weight = 1f)
                button("改名") {
                    context.locationRenameDialog(locations, location, {}) { dismiss(); updateLocations(it) }
                }
                button("刪除") { updateLocations(Locations.remove(locations, location)) }
            }
        }
    }

    private fun updateLocations(updated: List<String>) {
        if (updated == locations) return
        locations = updated
        showLocations()
        scope.launch { prefs.setLocations(updated) }
    }

    private fun confirmReset() {
        context.trainingPreferencesResetDialog({}) {
            scope.launch {
                val failure = runCatching { resetPreferences(); reload(); changeUnit(WeightUnit.KG) }.exceptionOrNull()
                if (failure is CancellationException) throw failure
                feedback.text = if (failure == null) "" else "重設失敗，請稍後再試。"
                dismiss()
            }
        }
    }
}
