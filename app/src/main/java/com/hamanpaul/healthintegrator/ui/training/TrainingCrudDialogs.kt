package com.hamanpaul.healthintegrator.ui.training

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.hamanpaul.healthintegrator.data.WorkoutMetadataUpdate
import com.hamanpaul.healthintegrator.training.model.WorkoutColor
import com.hamanpaul.healthintegrator.training.session.Locations
import java.time.LocalDate

enum class TrainingDeleteTarget {
    ACTION,
    SET,
}

@Composable
fun WorkoutDeleteDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    ConfirmOnceDialog(
        title = "刪除整筆訓練？",
        body = "刪除只影響本機；先前已匯出的 SMB/Garmin 資料不會被召回。",
        confirmTag = "workout-delete-confirm",
        cancelTag = "workout-delete-cancel",
        confirmLabel = "確認刪除",
        onDismiss = onDismiss,
        onConfirm = onConfirm,
    )
}

@Composable
fun TrainingDeleteDialog(
    target: TrainingDeleteTarget,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val label = when (target) {
        TrainingDeleteTarget.ACTION -> "動作"
        TrainingDeleteTarget.SET -> "組數"
    }
    ConfirmOnceDialog(
        title = "刪除$label？",
        body = "確認後會從這筆訓練刪除$label。",
        confirmTag = "training-delete-confirm",
        cancelTag = "training-delete-cancel",
        confirmLabel = "確認刪除",
        onDismiss = onDismiss,
        onConfirm = onConfirm,
    )
}

@Composable
fun TrainingPreferencesResetDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    ConfirmOnceDialog(
        title = "重設訓練偏好？",
        body = "單位、體重、MET、地點與線上圖片會恢復預設值；動作資料庫版本不受影響。",
        confirmTag = "training-prefs-reset-confirm",
        cancelTag = "training-prefs-reset-cancel",
        confirmLabel = "確認重設",
        onDismiss = onDismiss,
        onConfirm = onConfirm,
    )
}

@Composable
private fun ConfirmOnceDialog(
    title: String,
    body: String,
    confirmTag: String,
    cancelTag: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    var submitting by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { if (!submitting) onDismiss() },
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = {
            TextButton(
                onClick = {
                    if (!submitting) {
                        submitting = true
                        onConfirm()
                    }
                },
                enabled = !submitting,
                modifier = Modifier.testTag(confirmTag),
            ) { Text(confirmLabel) }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !submitting,
                modifier = Modifier.testTag(cancelTag),
            ) { Text("取消") }
        },
    )
}

@Composable
fun WorkoutMetadataDialog(
    initialSubject: String,
    initialColor: WorkoutColor,
    initialScheduledDate: String,
    onDismiss: () -> Unit,
    onConfirm: (WorkoutMetadataUpdate) -> Unit,
) {
    var subject by remember(initialSubject) { mutableStateOf(initialSubject) }
    var color by remember(initialColor) { mutableStateOf(initialColor) }
    var scheduledDate by remember(initialScheduledDate) { mutableStateOf(initialScheduledDate) }
    var submitting by remember { mutableStateOf(false) }

    val normalizedSubject = subject.trim()
    val normalizedDate = scheduledDate.trim()
    val validDate = runCatching { LocalDate.parse(normalizedDate).toString() == normalizedDate }
        .getOrDefault(false)
    val valid = normalizedSubject.isNotEmpty() && validDate

    AlertDialog(
        onDismissRequest = { if (!submitting) onDismiss() },
        modifier = Modifier.widthIn(max = 480.dp),
        title = { Text("編輯訓練") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("主旨") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("workout-metadata-subject"),
                )
                OutlinedTextField(
                    value = scheduledDate,
                    onValueChange = { scheduledDate = it },
                    label = { Text("日期 (YYYY-MM-DD)") },
                    singleLine = true,
                    isError = normalizedDate.isNotEmpty() && !validDate,
                    modifier = Modifier.fillMaxWidth().testTag("workout-metadata-date"),
                )
                WorkoutColor.entries.chunked(3).forEach { colors ->
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        colors.forEach { choice ->
                            FilterChip(
                                selected = color == choice,
                                onClick = { color = choice },
                                label = { Text(choice.key) },
                                enabled = !submitting,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("workout-metadata-color-${choice.key}"),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (valid && !submitting) {
                        submitting = true
                        onConfirm(
                            WorkoutMetadataUpdate(
                                subject = normalizedSubject,
                                colorLabel = color.key,
                                scheduledDate = normalizedDate,
                            ),
                        )
                    }
                },
                enabled = valid && !submitting,
                modifier = Modifier.testTag("workout-metadata-confirm"),
            ) { Text("儲存") }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !submitting,
                modifier = Modifier.testTag("workout-metadata-cancel"),
            ) { Text("取消") }
        },
    )
}

@Composable
fun LocationRenameDialog(
    locations: List<String>,
    location: String,
    onDismiss: () -> Unit,
    onConfirm: (List<String>) -> Unit,
) {
    var value by remember(location) { mutableStateOf(location) }
    var submitting by remember { mutableStateOf(false) }
    val updated = Locations.rename(locations, location, value)
    val valid = updated != locations

    AlertDialog(
        onDismissRequest = { if (!submitting) onDismiss() },
        title = { Text("重新命名地點") },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                label = { Text("地點名稱") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("location-rename-value"),
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (valid && !submitting) {
                        submitting = true
                        onConfirm(updated)
                    }
                },
                enabled = valid && !submitting,
                modifier = Modifier.testTag("location-rename-confirm"),
            ) { Text("儲存") }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !submitting,
                modifier = Modifier.testTag("location-rename-cancel"),
            ) { Text("取消") }
        },
    )
}
