package com.hamanpaul.healthintegrator.ui.training

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.hamanpaul.healthintegrator.training.input.SetValueDraft
import com.hamanpaul.healthintegrator.training.model.Fatigue
import com.hamanpaul.healthintegrator.training.model.WeightUnit
import com.hamanpaul.healthintegrator.ui.training.components.FatigueChips

/**
 * Per-set numeric editor. Direct input and +/- share one string-backed draft so transient invalid
 * text never crashes or leaks into persistence.
 * Weight is edited in the display unit; [onConfirm] receives weight converted back to kg.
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
    var draft by remember(initialReps, initialWeightKg, initialRest) {
        mutableStateOf(SetValueDraft.fromInitial(initialReps, initialWeightKg, initialRest, unit))
    }
    var draftUnit by remember(initialReps, initialWeightKg, initialRest) { mutableStateOf(unit) }
    var fatigue by remember(initialFatigue) { mutableStateOf(initialFatigue) }

    LaunchedEffect(unit) {
        draft = draft.reexpressWeight(from = draftUnit, to = unit)
        draftUnit = unit
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("edit-value-scroll"),
    ) {
        NumericInputRow(
            label = "次數 reps",
            value = draft.repsText,
            isError = draft.repsError,
            errorText = "請輸入非負整數",
            keyboardType = KeyboardType.Number,
            inputTag = "edit-value-reps",
            decrementTag = "edit-value-reps-decrement",
            incrementTag = "edit-value-reps-increment",
            onValueChange = { draft = draft.copy(repsText = it) },
            onDecrement = { draft = draft.stepReps(-1) },
            onIncrement = { draft = draft.stepReps(1) },
        )

        Spacer(Modifier.height(8.dp))

        NumericInputRow(
            label = "重量 (${unit.label})",
            value = draft.weightText,
            isError = draft.weightError,
            errorText = "請輸入非負小數",
            keyboardType = KeyboardType.Decimal,
            inputTag = "edit-value-weight",
            decrementTag = "edit-value-weight-decrement",
            incrementTag = "edit-value-weight-increment",
            onValueChange = { draft = draft.copy(weightText = it) },
            onDecrement = { draft = draft.stepWeight(-1.0) },
            onIncrement = { draft = draft.stepWeight(1.0) },
        )

        Spacer(Modifier.height(8.dp))

        NumericInputRow(
            label = "休息 (秒)",
            value = draft.restText,
            isError = draft.restError,
            errorText = "請輸入非負整數",
            keyboardType = KeyboardType.Number,
            inputTag = "edit-value-rest",
            decrementTag = "edit-value-rest-decrement",
            incrementTag = "edit-value-rest-increment",
            onValueChange = { draft = draft.copy(restText = it) },
            onDecrement = { draft = draft.stepRest(-5) },
            onIncrement = { draft = draft.stepRest(5) },
        )

        Spacer(Modifier.height(8.dp))

        // ── RPE chips ─────────────────────────────────────────────────────────
        FatigueChips(selected = fatigue, onSelect = { fatigue = it })

        Spacer(Modifier.height(16.dp))

        // ── Action buttons ────────────────────────────────────────────────────
        Button(
            onClick = {
                draft.confirmed(unit)?.let { value ->
                    onConfirm(value.reps, value.weightKg, value.restSeconds, fatigue)
                }
            },
            enabled = draft.isValid,
            modifier = Modifier.fillMaxWidth().testTag("edit-value-confirm"),
        ) {
            Text("確定")
        }
        TextButton(
            onClick = onCancel,
            modifier = Modifier.fillMaxWidth().testTag("edit-value-cancel"),
        ) {
            Text("取消")
        }
    }
}

@Composable
private fun NumericInputRow(
    label: String,
    value: String,
    isError: Boolean,
    errorText: String,
    keyboardType: KeyboardType,
    inputTag: String,
    decrementTag: String,
    incrementTag: String,
    onValueChange: (String) -> Unit,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(label, modifier = Modifier.weight(1f))
        TextButton(onClick = onDecrement, modifier = Modifier.testTag(decrementTag)) { Text("−") }
        Column(Modifier.width(112.dp)) {
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth().testTag(inputTag),
                isError = isError,
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = keyboardType,
                    imeAction = ImeAction.Next,
                ),
            )
            if (isError) {
                Text(
                    text = errorText,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
        TextButton(onClick = onIncrement, modifier = Modifier.testTag(incrementTag)) { Text("＋") }
    }
}
