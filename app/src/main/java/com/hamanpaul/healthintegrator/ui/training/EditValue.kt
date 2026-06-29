package com.hamanpaul.healthintegrator.ui.training

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hamanpaul.healthintegrator.training.model.Fatigue
import com.hamanpaul.healthintegrator.training.model.WeightUnit
import com.hamanpaul.healthintegrator.ui.training.components.FatigueChips

private fun fmt(d: Double): String = if (d == d.toLong().toDouble()) d.toLong().toString() else d.toString()

/**
 * Per-set stepper editor. Edits reps / weight (displayed in [unit]) / rest seconds / RPE ([Fatigue]).
 * Weight is edited in the display unit; [onConfirm] receives weight converted back to kg.
 * Not wired into navigation until P3.6.
 */
@Composable
fun EditValue(
    initialReps: Int,
    initialWeightKg: Double,
    initialRest: Int?,
    initialFatigue: Fatigue?,
    unit: WeightUnit,
    onConfirm: (reps: Int, weightKg: Double, rest: Int?, fatigue: Fatigue?) -> Unit,
    onCancel: () -> Unit,
) {
    // Weight state kept in display units for stepper arithmetic; converted to kg on confirm.
    var reps by remember(initialReps) { mutableIntStateOf(initialReps) }
    var displayWeight by remember(initialWeightKg, unit) {
        mutableDoubleStateOf(unit.displayFromKg(initialWeightKg))
    }
    var rest by remember(initialRest) { mutableIntStateOf(initialRest ?: 0) }
    var restTouched by remember(initialRest) { mutableStateOf(false) }
    var fatigue by remember(initialFatigue) { mutableStateOf(initialFatigue) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
    ) {
        // ── Reps row ───────────────────────────────────────────────────────────
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("次數 reps", modifier = Modifier.weight(1f))
            TextButton(onClick = { if (reps > 0) reps-- }) { Text("−") }
            Text(
                text = reps.toString(),
                modifier = Modifier.width(40.dp),
            )
            TextButton(onClick = { reps++ }) { Text("＋") }
        }

        Spacer(Modifier.height(8.dp))

        // ── Weight row ─────────────────────────────────────────────────────────
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("重量 (${unit.label})", modifier = Modifier.weight(1f))
            TextButton(onClick = { if (displayWeight > 0.0) displayWeight = (displayWeight - 1.0).coerceAtLeast(0.0) }) { Text("−") }
            Text(
                text = fmt(displayWeight),
                modifier = Modifier.width(56.dp),
            )
            TextButton(onClick = { displayWeight += 1.0 }) { Text("＋") }
        }

        Spacer(Modifier.height(8.dp))

        // ── Rest row ───────────────────────────────────────────────────────────
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("休息 (秒)", modifier = Modifier.weight(1f))
            TextButton(onClick = { rest = (rest - 5).coerceAtLeast(0); restTouched = true }) { Text("−") }
            Text(
                text = rest.toString(),
                modifier = Modifier.width(48.dp),
            )
            TextButton(onClick = { rest += 5; restTouched = true }) { Text("＋") }
        }

        Spacer(Modifier.height(8.dp))

        // ── RPE chips ─────────────────────────────────────────────────────────
        FatigueChips(selected = fatigue, onSelect = { fatigue = it })

        Spacer(Modifier.height(16.dp))

        // ── Action buttons ────────────────────────────────────────────────────
        Button(
            onClick = {
                val restOut = if (!restTouched && initialRest == null) null else rest
                onConfirm(reps, unit.toKg(displayWeight), restOut, fatigue)
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("確定")
        }
        TextButton(
            onClick = onCancel,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("取消")
        }
    }
}
