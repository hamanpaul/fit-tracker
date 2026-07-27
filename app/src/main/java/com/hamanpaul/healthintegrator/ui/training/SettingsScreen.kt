package com.hamanpaul.healthintegrator.ui.training

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.hamanpaul.healthintegrator.health.HealthPermissions
import com.hamanpaul.healthintegrator.settings.TrainingPrefs
import com.hamanpaul.healthintegrator.training.model.WeightUnit
import com.hamanpaul.healthintegrator.training.session.Locations
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private fun fmt(d: Double): String = if (d == d.toLong().toDouble()) d.toLong().toString() else d.toString()

@Composable
fun SettingsScreen(
    prefs: TrainingPrefs,
    unit: WeightUnit,
    onUnit: (WeightUnit) -> Unit,
    resetPreferences: suspend () -> Unit = { prefs.resetUserPreferences() },
) {
    val scope = rememberCoroutineScope()
    var bw by remember { mutableStateOf("") }
    var met by remember { mutableStateOf("") }
    var locations by remember { mutableStateOf(listOf<String>()) }
    var newLoc by remember { mutableStateOf("") }
    var onlineImages by remember { mutableStateOf(false) }
    var renamingLocation by remember { mutableStateOf<String?>(null) }
    var showReset by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<String?>(null) }

    suspend fun reloadPreferences() {
        bw = prefs.bodyweightKg().let { if (it == 0.0) "" else fmt(it) }
        met = fmt(prefs.met())
        locations = prefs.locations()
        onlineImages = prefs.onlineFullImages()
    }

    LaunchedEffect(Unit) {
        reloadPreferences()
    }

    Column(
        Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("線上高解析示範圖")
                Text(
                    "開啟後點開示範圖會連線 GitHub（free-exercise-db，動作 ID 隨請求送出）。預設關閉，僅用內建縮圖。",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Switch(
                checked = onlineImages,
                onCheckedChange = { v -> onlineImages = v; scope.launch { prefs.setOnlineFullImages(v) } },
            )
        }

        Text(HealthPermissions.getBodyweightSummaryDescription())
        OutlinedTextField(
            bw,
            { bw = it; it.toDoubleOrNull()?.let { v -> scope.launch { prefs.setBodyweightKg(v) } } },
            label = { Text("體重(kg)") },
            modifier = Modifier.testTag("training-settings-bodyweight"),
        )
        OutlinedTextField(
            met,
            { met = it; it.toDoubleOrNull()?.let { v -> scope.launch { prefs.setMet(v) } } },
            label = { Text("MET") },
            modifier = Modifier.testTag("training-settings-met"),
        )
        Text("單位")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WeightUnit.entries.forEach { u ->
                Button(onClick = { scope.launch { prefs.setWeightUnit(u) }; onUnit(u) }, enabled = unit != u) {
                    Text(u.label)
                }
            }
        }
        Text("地點")
        locations.forEach { loc ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(loc)
                Row {
                    TextButton(onClick = { renamingLocation = loc }) { Text("改名") }
                    TextButton(onClick = {
                        val updated = Locations.remove(locations, loc)
                        if (updated != locations) {
                            locations = updated
                            scope.launch { prefs.setLocations(updated) }
                        }
                    }) { Text("刪除") }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(newLoc, { newLoc = it }, label = { Text("新增地點") }, modifier = Modifier.weight(1f))
            Button(onClick = {
                val updated = Locations.add(locations, newLoc)
                if (updated != locations) {
                    locations = updated
                    newLoc = ""
                    scope.launch { prefs.setLocations(updated) }
                }
            }) { Text("加") }
        }
        TextButton(
            onClick = { showReset = true },
            modifier = Modifier.testTag("training-prefs-reset"),
        ) { Text("重設訓練偏好") }
        feedback?.let {
            Text(it, modifier = Modifier.testTag("training-settings-feedback"))
        }
    }

    renamingLocation?.let { location ->
        LocationRenameDialog(
            locations = locations,
            location = location,
            onDismiss = { renamingLocation = null },
            onConfirm = { updated ->
                renamingLocation = null
                locations = updated
                scope.launch { prefs.setLocations(updated) }
            },
        )
    }

    if (showReset) {
        TrainingPreferencesResetDialog(
            onDismiss = { showReset = false },
            onConfirm = {
                scope.launch {
                    try {
                        resetPreferences()
                        reloadPreferences()
                        onUnit(WeightUnit.KG)
                        feedback = null
                        showReset = false
                    } catch (cause: CancellationException) {
                        throw cause
                    } catch (_: Exception) {
                        feedback = "重設失敗，請稍後再試。"
                        showReset = false
                    }
                }
            },
        )
    }
}
