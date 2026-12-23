package com.hamanpaul.healthintegrator.ui.training

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.hamanpaul.healthintegrator.settings.TrainingPrefs
import com.hamanpaul.healthintegrator.training.model.WeightUnit
import com.hamanpaul.healthintegrator.training.model.formatNumber
import com.hamanpaul.healthintegrator.training.session.Locations
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    prefs: TrainingPrefs,
    unit: WeightUnit,
    onUnit: (WeightUnit) -> Unit,
    resetPreferences: suspend () -> Unit = { prefs.resetUserPreferences() },
) {
    val scope = rememberCoroutineScope()
    var bodyweight by remember { mutableStateOf("") }
    var met by remember { mutableStateOf("") }
    var locations by remember { mutableStateOf(listOf<String>()) }
    var newLocation by remember { mutableStateOf("") }
    var renaming by remember { mutableStateOf<String?>(null) }
    var showReset by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<String?>(null) }

    suspend fun reload() {
        bodyweight = prefs.bodyweightKg().let { if (it == 0.0) "" else formatNumber(it) }
        met = formatNumber(prefs.met())
        locations = prefs.locations()
    }

    fun updateLocations(updated: List<String>) {
        if (updated == locations) return
        locations = updated
        scope.launch { prefs.setLocations(updated) }
    }

    LaunchedEffect(Unit) { reload() }

    Column(
        Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
        Arrangement.spacedBy(12.dp),
    ) {
        Text("手填摘要（算 KCAL 用）")
        NumberField("體重(kg)", "training-settings-bodyweight", bodyweight, 0.0, { bodyweight = it }, prefs::setBodyweightKg)
        NumberField("MET", "training-settings-met", met, TrainingPrefs.DEFAULT_MET, { met = it }, prefs::setMet)
        Text("單位")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WeightUnit.entries.forEach { u ->
                Button({ scope.launch { prefs.setWeightUnit(u) }; onUnit(u) }, enabled = unit != u) { Text(u.label) }
            }
        }
        Text("地點")
        locations.forEach { location ->
            Row {
                Text(location, Modifier.weight(1f))
                TextButton({ renaming = location }) { Text("改名") }
                TextButton({ updateLocations(Locations.remove(locations, location)) }) { Text("刪除") }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(newLocation, { newLocation = it }, Modifier.weight(1f), label = { Text("新增地點") })
            Button({
                val updated = Locations.add(locations, newLocation)
                if (updated != locations) newLocation = ""
                updateLocations(updated)
            }) { Text("加") }
        }
        TextButton({ showReset = true }, Modifier.testTag("training-prefs-reset")) { Text("重設訓練偏好") }
        feedback?.let { Text(it, Modifier.testTag("training-settings-feedback")) }
    }

    renaming?.let { location ->
        LocationRenameDialog(locations, location, onDismiss = { renaming = null }) { updated ->
            renaming = null
            updateLocations(updated)
        }
    }

    if (showReset) {
        TrainingPreferencesResetDialog(onDismiss = { showReset = false }) {
            scope.launch {
                feedback = try {
                    resetPreferences()
                    reload()
                    onUnit(WeightUnit.KG)
                    null
                } catch (cause: CancellationException) {
                    throw cause
                } catch (_: Exception) {
                    "重設失敗，請稍後再試。"
                }
                showReset = false
            }
        }
    }
}

/** 每次輸入都更新文字；能解析成數字才存檔，清空則存回預設值 [blank]。 */
@Composable
private fun NumberField(
    label: String, tag: String, value: String, blank: Double, onText: (String) -> Unit, save: suspend (Double) -> Unit,
) {
    val scope = rememberCoroutineScope()
    OutlinedTextField(
        value,
        { text ->
            onText(text)
            (if (text.isBlank()) blank else text.toDoubleOrNull())?.let { scope.launch { save(it) } }
        },
        Modifier.testTag(tag),
        label = { Text(label) },
    )
}
