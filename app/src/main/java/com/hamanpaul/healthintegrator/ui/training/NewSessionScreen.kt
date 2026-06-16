package com.hamanpaul.healthintegrator.ui.training

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.unit.dp
import com.hamanpaul.healthintegrator.settings.TrainingPrefs
import com.hamanpaul.healthintegrator.training.library.FamilyClassifier
import com.hamanpaul.healthintegrator.training.session.Locations
import com.hamanpaul.healthintegrator.training.session.SessionNaming
import kotlinx.coroutines.launch
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NewSessionScreen(prefs: TrainingPrefs, onStart: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var locations by remember { mutableStateOf(Locations.DEFAULTS) }
    var location by remember { mutableStateOf("") }
    var parts by remember { mutableStateOf(setOf<String>()) }
    var nameOverride by remember { mutableStateOf<String?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var newLoc by remember { mutableStateOf("") }
    val today = remember { LocalDate.now().toString() }

    LaunchedEffect(Unit) {
        locations = prefs.locations()
        if (location.isEmpty()) location = locations.firstOrNull() ?: ""
    }

    val composed = nameOverride
        ?: SessionNaming.compose(location, FamilyClassifier.ALL.filter { it in parts }, today)

    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("地點")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            locations.forEach { loc ->
                FilterChip(
                    selected = location == loc,
                    onClick = { location = loc; nameOverride = null },
                    label = { Text(loc) },
                )
            }
            TextButton(onClick = { showAddDialog = true }) { Text("＋ 新增地點") }
        }
        Text("部位")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            FamilyClassifier.ALL.forEach { part ->
                FilterChip(
                    selected = part in parts,
                    onClick = { parts = if (part in parts) parts - part else parts + part; nameOverride = null },
                    label = { Text(part) },
                )
            }
        }
        OutlinedTextField(composed, { nameOverride = it }, label = { Text("名稱") }, modifier = Modifier.fillMaxWidth())
        Button(
            onClick = { onStart(composed) },
            modifier = Modifier.fillMaxWidth(),
            enabled = location.isNotEmpty(),
        ) { Text("開始") }
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            confirmButton = {
                TextButton(onClick = {
                    val updated = Locations.add(locations, newLoc)
                    scope.launch { prefs.setLocations(updated) }
                    locations = updated; newLoc = ""; showAddDialog = false
                }) { Text("新增") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("取消") } },
            title = { Text("新增地點") },
            text = { OutlinedTextField(newLoc, { newLoc = it }, label = { Text("地點名稱") }) },
        )
    }
}
