package com.hamanpaul.healthintegrator.ui.training.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.hamanpaul.healthintegrator.training.calc.SetSummary
import com.hamanpaul.healthintegrator.training.model.Exercise
import com.hamanpaul.healthintegrator.training.model.WeightUnit
import com.hamanpaul.healthintegrator.training.model.WorkoutSet

private val Orange = Color(0xFFFF9800)

/** MOHOT 動作卡：中文名 + 英文副標 + 摘要，可展開顯示 set 表與順序調整。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ExerciseCard(
    exercise: Exercise,
    sets: List<WorkoutSet>,
    unit: WeightUnit,
    expanded: Boolean,
    onToggle: () -> Unit,
    editable: Boolean,
    onAddSet: () -> Unit,
    onDeleteAction: () -> Unit,
    onHistory: () -> Unit,
    actionId: Long = 0L,
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null,
    onLongPress: (() -> Unit)? = null,
    setRows: @Composable () -> Unit,
) {
    Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = onToggle,
                    onLongClick = if (editable) {
                        { onLongPress?.invoke() ?: onMoveDown?.invoke() ?: onMoveUp?.invoke() }
                    } else null,
                )
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(exercise.nameZh)
                Text(exercise.name, color = Orange)
                Text(SetSummary.line(sets, unit), color = Orange)
            }
            if (editable) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = { onMoveUp?.invoke() },
                        enabled = onMoveUp != null,
                        modifier = Modifier.testTag("action-move-up-$actionId"),
                    ) {
                        Text("▲")
                    }
                    TextButton(
                        onClick = { onMoveDown?.invoke() },
                        enabled = onMoveDown != null,
                        modifier = Modifier.testTag("action-move-down-$actionId"),
                    ) {
                        Text("▼")
                    }
                    TextButton(
                        onClick = onDeleteAction,
                        modifier = Modifier.testTag("action-delete-header"),
                    ) {
                        Text("刪除")
                    }
                }
            }
        }
        if (expanded) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("#", Modifier.weight(0.5f))
                    Text("reps", Modifier.weight(1f))
                    Text(unit.label, Modifier.weight(1f))
                    Text("休息", Modifier.weight(1f))
                    Text("疲勞度", Modifier.weight(1f))
                }
                setRows()
                ExerciseActionControls(
                    editable = editable,
                    onAddSet = onAddSet,
                    onDeleteAction = onDeleteAction,
                    onHistory = onHistory,
                )
            }
        }
    }
}

@Composable
fun ExerciseActionControls(
    editable: Boolean,
    onAddSet: () -> Unit,
    onDeleteAction: () -> Unit,
    onHistory: () -> Unit,
) {
    Row {
        if (editable) {
            TextButton(
                onClick = onAddSet,
                modifier = Modifier.testTag("training-action-add-set"),
            ) { Text("＋ 加組") }
            TextButton(
                onClick = onDeleteAction,
                modifier = Modifier.testTag("training-action-delete"),
            ) { Text("刪除動作") }
        }
        TextButton(onClick = onHistory) { Text("參數回顧") }
    }
}
