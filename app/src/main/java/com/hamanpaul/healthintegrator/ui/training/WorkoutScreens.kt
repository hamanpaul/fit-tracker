package com.hamanpaul.healthintegrator.ui.training

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.hamanpaul.healthintegrator.data.TrainingMutationResult
import com.hamanpaul.healthintegrator.data.TrainingRepository
import com.hamanpaul.healthintegrator.training.calc.Tonnage
import com.hamanpaul.healthintegrator.training.history.DayHistory
import com.hamanpaul.healthintegrator.training.model.Exercise
import com.hamanpaul.healthintegrator.training.model.WeightUnit
import com.hamanpaul.healthintegrator.training.model.Workout
import com.hamanpaul.healthintegrator.training.model.WorkoutExercise
import com.hamanpaul.healthintegrator.training.model.WorkoutSet
import com.hamanpaul.healthintegrator.training.model.formatNumber
import com.hamanpaul.healthintegrator.training.model.title
import com.hamanpaul.healthintegrator.training.model.unknownExercise
import com.hamanpaul.healthintegrator.ui.training.components.ExerciseCard
import com.hamanpaul.healthintegrator.ui.training.components.Orange
import com.hamanpaul.healthintegrator.ui.training.components.SetColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun SessionDetailScreen(
    repo: TrainingRepository,
    unit: WeightUnit,
    workout: Workout,
    editable: Boolean,
    refreshRevision: Int,
    expanded: Long?,
    onToggle: (Long) -> Unit,
    onNavigate: (Screen) -> Unit,
    onPrompt: (Prompt) -> Unit,
    onMutationResult: (TrainingMutationResult<*>) -> Boolean,
) {
    val scope = rememberCoroutineScope()
    var actions by remember { mutableStateOf<List<WorkoutExercise>>(emptyList()) }
    var exercises by remember { mutableStateOf<Map<String, Exercise>>(emptyMap()) }
    var busy by remember { mutableStateOf(false) }
    var savingOrder by remember { mutableStateOf(false) }

    suspend fun reload() {
        val loaded = withContext(Dispatchers.IO) { repo.exercisesById() to repo.actionsForWorkout(workout.id) }
        exercises = loaded.first
        if (!savingOrder) actions = loaded.second // 排序寫入中時，畫面上的順序才是最新的
    }

    /** 同一時間只執行一個寫入，避免連點重複加組或重複結束。 */
    fun once(write: suspend () -> TrainingMutationResult<*>, onApplied: () -> Unit = {}) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                if (onMutationResult(withContext(Dispatchers.IO) { write() })) onApplied()
            } finally {
                busy = false
            }
        }
    }

    /** 上下移動一位，頭尾相接；畫面先動，寫入失敗再還原。連點時依序寫入，最後存的一定是畫面上的順序。 */
    fun move(from: Int, step: Int) {
        actions = actions.toMutableList().apply { add((from + step).mod(size), removeAt(from)) }
        if (savingOrder) return
        savingOrder = true
        scope.launch {
            var result: TrainingMutationResult<*>
            do {
                val order = actions.map { it.id }
                result = withContext(Dispatchers.IO) { repo.reorderActions(workout.id, order) }
            } while (actions.map { it.id } != order)
            savingOrder = false
            if (!onMutationResult(result)) reload()
        }
    }

    LaunchedEffect(workout.id, refreshRevision) {
        reload()
        withContext(Dispatchers.IO) { repo.usedExercises(unit) } // 先備好 picker 的歷史清單，下一步通常就是加動作
    }

    Column(Modifier.fillMaxSize().padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(workout.title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            TextButton({ onPrompt(Prompt.EditWorkout) }, Modifier.testTag("workout-edit")) { Text("編輯") }
            TextButton({ onPrompt(Prompt.DeleteWorkout) }, Modifier.testTag("workout-delete")) { Text("刪除") }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), Arrangement.SpaceEvenly) {
            StatCol("動作數", "${actions.size}")
            StatCol("訓練量KG", formatNumber(WeightUnit.KG.displayFromKg(Tonnage.session(actions.flatMap { it.sets }))))
        }
        LazyColumn(Modifier.weight(1f)) {
            itemsIndexed(actions, key = { _, action -> action.id }) { index, action ->
                val exercise = exercises[action.exerciseId] ?: unknownExercise(action.exerciseId)
                val movable = editable && actions.size > 1
                ExerciseCard(
                    exercise = exercise,
                    sets = action.sets,
                    unit = unit,
                    expanded = expanded == action.id,
                    onToggle = { onToggle(action.id) },
                    editable = editable,
                    onAddSet = { once({ repo.addNextSet(workout.id, action.id, action.exerciseId) }) },
                    onDeleteAction = { onPrompt(Prompt.DeleteAction(action.id)) },
                    onHistory = { onNavigate(Screen.History(exercise)) },
                    actionId = action.id,
                    onMoveUp = if (movable) ({ move(index, -1) }) else null,
                    onMoveDown = if (movable) ({ move(index, 1) }) else null,
                ) {
                    action.sets.forEach { set ->
                        TrainingSetRow(
                            set, unit, editable,
                            onEdit = { onNavigate(Screen.Edit(action.id, set)) },
                            onDelete = { onPrompt(Prompt.DeleteSet(action.id, set.id)) },
                        )
                    }
                }
            }
        }
        if (editable) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ onNavigate(Screen.Picker) }, Modifier.weight(1f)) { Text("＋ 動作") }
                Button({
                    once({ repo.finishWorkout(workout.id, System.currentTimeMillis()) }) { onNavigate(Screen.Calendar) }
                }, Modifier.weight(1f)) { Text("結束") }
            }
        } else {
            Text(
                if (workout.finishedAt != null) "訓練已結束" else "訓練已在其他流程結束",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
fun TrainingSetRow(set: WorkoutSet, unit: WeightUnit, editable: Boolean, onEdit: () -> Unit, onDelete: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            (if (editable) Modifier.clickable(onClick = onEdit) else Modifier)
                .weight(1f)
                .testTag("training-set-row-${set.id}"),
        ) {
            SetColumns(
                "${set.setIndex}", "${set.reps}", formatNumber(unit.displayFromKg(set.weightKg)),
                set.restSeconds?.toString() ?: "-", set.fatigue?.label ?: "-",
                modifier = Modifier.padding(vertical = 4.dp),
            )
        }
        if (editable) TextButton(onDelete, Modifier.testTag("training-set-delete-${set.id}")) { Text("刪除") }
    }
}

@Composable
private fun StatCol(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = Orange)
        Text(label)
    }
}

@Composable
fun ExerciseHistoryScreen(repo: TrainingRepository, unit: WeightUnit, exercise: Exercise) {
    val days by produceState(emptyList<DayHistory>(), exercise.id) {
        value = withContext(Dispatchers.IO) { repo.exerciseHistory(exercise.id, unit) }
    }
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text(exercise.nameZh, style = MaterialTheme.typography.titleLarge)
        Text(exercise.name, color = Orange)
        Text("參數回顧")
        LazyColumn {
            items(days) { day ->
                Column(Modifier.padding(vertical = 6.dp)) {
                    Text(day.date.toString())
                    Text(day.summary, color = Orange)
                }
            }
        }
    }
}
