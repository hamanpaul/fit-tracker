package com.hamanpaul.healthintegrator.ui.training.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hamanpaul.healthintegrator.training.model.Fatigue

/** 一組的編輯/檢視列：reps | kg | 休息 | 疲勞度。 */
@Composable
fun SetTableRow(
    index: Int,
    reps: String, onReps: (String) -> Unit,
    weight: String, onWeight: (String) -> Unit,
    rest: String, onRest: (String) -> Unit,
    fatigue: Fatigue?, onFatigue: (Fatigue?) -> Unit,
    editable: Boolean,
    weightLabel: String = "kg",
) {
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        if (editable) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                OutlinedTextField(reps, onReps, label = { Text("reps") }, modifier = Modifier.weight(1f))
                OutlinedTextField(weight, onWeight, label = { Text(weightLabel) }, modifier = Modifier.weight(1f))
                OutlinedTextField(rest, onRest, label = { Text("休息") }, modifier = Modifier.weight(1f))
            }
            FatigueChips(fatigue, onFatigue)
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("$index", Modifier.weight(0.5f))
                Text(reps, Modifier.weight(1f))
                Text(weight, Modifier.weight(1f))
                Text(rest, Modifier.weight(1f))
                Text(fatigue?.label ?: "-", Modifier.weight(1f))
            }
        }
    }
}
