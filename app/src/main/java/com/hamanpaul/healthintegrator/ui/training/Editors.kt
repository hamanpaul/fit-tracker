package com.hamanpaul.healthintegrator.ui.training

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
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
import com.hamanpaul.healthintegrator.data.WorkoutMetadataUpdate
import com.hamanpaul.healthintegrator.training.input.SetValueDraft
import com.hamanpaul.healthintegrator.training.model.Fatigue
import com.hamanpaul.healthintegrator.training.model.WeightUnit
import com.hamanpaul.healthintegrator.training.model.WorkoutColor
import com.hamanpaul.healthintegrator.training.session.Locations
import com.hamanpaul.healthintegrator.ui.training.components.FatigueChips
import java.time.LocalDate

/** 單組數值編輯：直接輸入與 +/- 共用同一份文字草稿。重量以顯示單位編輯，[onConfirm] 收到 kg。 */
@Composable
fun EditValue(
    initialReps: Int, initialWeightKg: Double, initialRest: Int?, initialFatigue: Fatigue?,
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
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp)
            .testTag("edit-value-scroll"),
    ) {
        NumericInputRow(
            "次數 reps", "edit-value-reps", draft.repsText, if (draft.repsError) "請輸入非負整數" else null,
            KeyboardType.Number, { draft = draft.copy(repsText = it) }, { draft = draft.stepReps(it) },
        )
        NumericInputRow(
            "重量 (${unit.label})", "edit-value-weight", draft.weightText,
            if (draft.weightError) "請輸入非負小數" else null, KeyboardType.Decimal,
            { draft = draft.copy(weightText = it) }, { draft = draft.stepWeight(it.toDouble()) },
        )
        NumericInputRow(
            "休息 (秒)", "edit-value-rest", draft.restText, if (draft.restError) "請輸入非負整數" else null,
            KeyboardType.Number, { draft = draft.copy(restText = it) }, { draft = draft.stepRest(it * 5) },
        )
        FatigueChips(fatigue) { fatigue = it }
        Button(
            onClick = { draft.confirmed(unit)?.let { onConfirm(it.reps, it.weightKg, it.restSeconds, fatigue) } },
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp).testTag("edit-value-confirm"),
            enabled = draft.isValid,
        ) { Text("確定") }
        TextButton(onCancel, Modifier.fillMaxWidth().testTag("edit-value-cancel")) { Text("取消") }
    }
}

@Composable
private fun NumericInputRow(
    label: String,
    tag: String,
    value: String,
    error: String?,
    keyboardType: KeyboardType,
    onValueChange: (String) -> Unit,
    onStep: (direction: Int) -> Unit,
) {
    Row(Modifier.padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        TextButton({ onStep(-1) }, Modifier.testTag("$tag-decrement")) { Text("−") }
        Column(Modifier.width(112.dp)) {
            OutlinedTextField(
                value,
                onValueChange,
                Modifier.fillMaxWidth().testTag(tag),
                isError = error != null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Next),
            )
            error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
            }
        }
        TextButton({ onStep(1) }, Modifier.testTag("$tag-increment")) { Text("＋") }
    }
}

/** 所有對話框共用的外框：確認後鎖定兩個按鈕，連點只會送出一次。 */
@Composable
private fun OnceDialog(
    title: String,
    tag: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    valid: Boolean = true,
    content: @Composable (editable: Boolean) -> Unit,
) {
    var submitting by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { if (!submitting) onDismiss() },
        modifier = Modifier.widthIn(max = 480.dp),
        title = { Text(title) },
        text = { content(!submitting) },
        confirmButton = {
            TextButton(
                onClick = {
                    if (!submitting) {
                        submitting = true
                        onConfirm()
                    }
                },
                modifier = Modifier.testTag("$tag-confirm"),
                enabled = valid && !submitting,
            ) { Text(confirmLabel) }
        },
        dismissButton = {
            TextButton(onDismiss, Modifier.testTag("$tag-cancel"), enabled = !submitting) { Text("取消") }
        },
    )
}

@Composable
private fun DialogField(value: String, onChange: (String) -> Unit, label: String, tag: String, isError: Boolean = false) {
    OutlinedTextField(
        value, onChange, Modifier.fillMaxWidth().testTag(tag),
        label = { Text(label) }, isError = isError, singleLine = true,
    )
}

@Composable
fun WorkoutDeleteDialog(onDismiss: () -> Unit, onConfirm: () -> Unit) =
    OnceDialog("刪除整筆訓練？", "workout-delete", "確認刪除", onDismiss, onConfirm) {
        Text("刪除只影響本機；先前已匯出的 SMB/Garmin 資料不會被召回。")
    }

enum class TrainingDeleteTarget(val label: String) { ACTION("動作"), SET("組數") }

@Composable
fun TrainingDeleteDialog(target: TrainingDeleteTarget, onDismiss: () -> Unit, onConfirm: () -> Unit) =
    OnceDialog("刪除${target.label}？", "training-delete", "確認刪除", onDismiss, onConfirm) {
        Text("確認後會從這筆訓練刪除${target.label}。")
    }

@Composable
fun TrainingPreferencesResetDialog(onDismiss: () -> Unit, onConfirm: () -> Unit) =
    OnceDialog("重設訓練偏好？", "training-prefs-reset", "確認重設", onDismiss, onConfirm) {
        Text("單位、體重、MET 與地點會恢復預設值；動作資料庫版本不受影響。")
    }

@Composable
fun WorkoutMetadataDialog(
    initialSubject: String, initialColor: WorkoutColor, initialScheduledDate: String,
    onDismiss: () -> Unit, onConfirm: (WorkoutMetadataUpdate) -> Unit,
) {
    var subject by remember(initialSubject) { mutableStateOf(initialSubject) }
    var color by remember(initialColor) { mutableStateOf(initialColor) }
    var date by remember(initialScheduledDate) { mutableStateOf(initialScheduledDate) }
    val update = WorkoutMetadataUpdate(subject.trim(), color.key, date.trim())
    val validDate = runCatching { LocalDate.parse(update.scheduledDate).toString() == update.scheduledDate }
        .getOrDefault(false)

    OnceDialog(
        "編輯訓練", "workout-metadata", "儲存", onDismiss, { onConfirm(update) },
        valid = update.subject.isNotEmpty() && validDate,
    ) { editable ->
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            DialogField(subject, { subject = it }, "主旨", "workout-metadata-subject")
            DialogField(
                date, { date = it }, "日期 (YYYY-MM-DD)", "workout-metadata-date",
                isError = update.scheduledDate.isNotEmpty() && !validDate,
            )
            WorkoutColor.entries.chunked(3).forEach { colors ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    colors.forEach { choice ->
                        FilterChip(
                            color == choice, { color = choice }, { Text(choice.key) },
                            Modifier.weight(1f).testTag("workout-metadata-color-${choice.key}"), editable,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LocationRenameDialog(
    locations: List<String>, location: String, onDismiss: () -> Unit, onConfirm: (List<String>) -> Unit,
) {
    var value by remember(location) { mutableStateOf(location) }
    val updated = Locations.rename(locations, location, value)
    OnceDialog(
        "重新命名地點", "location-rename", "儲存", onDismiss, { onConfirm(updated) }, valid = updated != locations,
    ) {
        DialogField(value, { value = it }, "地點名稱", "location-rename-value")
    }
}
