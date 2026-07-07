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
import androidx.compose.ui.unit.dp
import com.hamanpaul.healthintegrator.settings.TrainingPrefs
import com.hamanpaul.healthintegrator.training.model.WeightUnit
import com.hamanpaul.healthintegrator.training.session.Locations
import kotlinx.coroutines.launch

private fun fmt(d: Double): String = if (d == d.toLong().toDouble()) d.toLong().toString() else d.toString()

@Composable
fun SettingsScreen(
    prefs: TrainingPrefs,
    unit: WeightUnit,
    onUnit: (WeightUnit) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var bw by remember { mutableStateOf("") }
    var met by remember { mutableStateOf("") }
    var locations by remember { mutableStateOf(listOf<String>()) }
    var newLoc by remember { mutableStateOf("") }
    var onlineImages by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        bw = prefs.bodyweightKg().let { if (it == 0.0) "" else fmt(it) }
        met = fmt(prefs.met())
        locations = prefs.locations()
        onlineImages = prefs.onlineFullImages()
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

        Text("手填摘要（算 KCAL 用；日後可由 Health Connect 撈）")
        OutlinedTextField(
            bw,
            { bw = it; it.toDoubleOrNull()?.let { v -> scope.launch { prefs.setBodyweightKg(v) } } },
            label = { Text("體重(kg)") },
        )
        OutlinedTextField(
            met,
            { met = it; it.toDoubleOrNull()?.let { v -> scope.launch { prefs.setMet(v) } } },
            label = { Text("MET") },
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
                TextButton(onClick = {
                    val u = Locations.remove(locations, loc); locations = u; scope.launch { prefs.setLocations(u) }
                }) { Text("刪除") }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(newLoc, { newLoc = it }, label = { Text("新增地點") }, modifier = Modifier.weight(1f))
            Button(onClick = {
                val u = Locations.add(locations, newLoc); locations = u; newLoc = ""; scope.launch { prefs.setLocations(u) }
            }) { Text("加") }
        }
    }
}
