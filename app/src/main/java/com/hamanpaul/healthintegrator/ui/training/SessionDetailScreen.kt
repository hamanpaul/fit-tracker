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
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.hamanpaul.healthintegrator.data.TrainingMutationResult
import com.hamanpaul.healthintegrator.data.TrainingRepository
import com.hamanpaul.healthintegrator.training.calc.Tonnage
import com.hamanpaul.healthintegrator.training.export.GarminStrengthExport
import com.hamanpaul.healthintegrator.training.model.Exercise
import com.hamanpaul.healthintegrator.training.model.WeightUnit
import com.hamanpaul.healthintegrator.training.model.WorkoutExercise
import com.hamanpaul.healthintegrator.training.model.WorkoutSet
import com.hamanpaul.healthintegrator.ui.training.components.ExerciseCard
import com.hamanpaul.healthintegrator.ui.training.components.SetTableRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

import androidx.compose.foundation.lazy.itemsIndexed

private val Orange = Color(0xFFFF9800)
private fun fmt(d: Double): String = if (d == d.toLong().toDouble()) d.toLong().toString() else d.toString()

@Composable
fun SessionDetailScreen(
    repo: TrainingRepository,
    unit: WeightUnit,
    workoutId: Long,
    startedAt: Long,
    finishedAt: Long?,
    name: String,
    editable: Boolean,
    refreshRevision: Int,
    expanded: Long?,
    onToggle: (Long) -> Unit,
    onPickExercise: () -> Unit,
    onHistory: (Exercise) -> Unit,
    onEditWorkout: () -> Unit,
    onDeleteWorkout: () -> Unit,
    onDeleteAction: (Long) -> Unit,
    onDeleteSet: (Long, Long) -> Unit,
    onFinish: () -> Unit,
    onEditSet: (WorkoutExercise, WorkoutSet) -> Unit,
    onMutationResult: (TrainingMutationResult<*>) -> Boolean,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var actions by remember { mutableStateOf<List<WorkoutExercise>>(emptyList()) }
    var exMeta by remember { mutableStateOf<Map<String, Exercise>>(emptyMap()) }
    var adding by remember { mutableStateOf(false) }
    var finishing by remember { mutableStateOf(false) }

    suspend fun reload() {
        val newActions = withContext(Dispatchers.IO) { repo.actionsForWorkout(workoutId) }
        val ids = newActions.map { it.exerciseId }.distinct()
        val exList = withContext(Dispatchers.IO) { repo.exercisesByIds(ids) }
        exMeta = exList.associateBy { it.id }
        actions = newActions
    }

    fun moveAction(fromIndex: Int, toIndex: Int) {
        if (fromIndex < 0 || fromIndex >= actions.size || toIndex < 0 || toIndex >= actions.size || fromIndex == toIndex) return
        val list = actions.toMutableList()
        val moved = list.removeAt(fromIndex)
        list.add(toIndex, moved)
        actions = list
        val orderedActionIds = list.map { it.id }
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                repo.reorderActions(workoutId, orderedActionIds)
            }
            if (onMutationResult(result)) {
                reload()
            }
        }
    }

    LaunchedEffect(workoutId, refreshRevision) {
        reload()
    }

    val allSets = actions.flatMap { it.sets }

    Column(Modifier.fillMaxSize().padding(12.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(name, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            TextButton(
                onClick = onEditWorkout,
                modifier = Modifier.testTag("workout-edit"),
            ) { Text("編輯") }
            TextButton(
                onClick = onDeleteWorkout,
                modifier = Modifier.testTag("workout-delete"),
            ) { Text("刪除") }
        }
        Row(
            Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            StatCol("動作數", "${actions.size}")
            StatCol("訓練量KG", fmt(Tonnage.session(allSets)))
        }
        LazyColumn(Modifier.weight(1f)) {
            itemsIndexed(actions, key = { _, action -> action.id }) { index, action ->
                val exercise = exMeta[action.exerciseId] ?: Exercise(
                    id = action.exerciseId,
                    name = action.exerciseId,
                    nameZh = action.exerciseId,
                    family = "",
                    category = null,
                    primaryMuscles = emptyList(),
                    secondaryMuscles = emptyList(),
                    equipment = null,
                    mechanic = null,
                    level = null,
                    force = null,
                    instructions = emptyList(),
                )
                ExerciseCard(
                    exercise = exercise,
                    sets = action.sets,
                    unit = unit,
                    expanded = expanded == action.id,
                    onToggle = { onToggle(action.id) },
                    editable = editable,
                    onAddSet = {
                        if (!adding) {
                            adding = true
                            scope.launch {
                                try {
                                    val result = try {
                                        val draft = withContext(Dispatchers.IO) {
                                            repo.draftForNextSet(action.id, workoutId, action.exerciseId)
                                        }
                                        withContext(Dispatchers.IO) {
                                            repo.addSetToAction(
                                                workoutId = workoutId,
                                                actionId = action.id,
                                                set = WorkoutSet(
                                                    exerciseId = action.exerciseId,
                                                    setIndex = 0,
                                                    weightKg = draft.weightKg,
                                                    reps = draft.reps,
                                                    restSeconds = draft.restSeconds,
                                                    fatigue = draft.fatigue,
                                                    completedAt = System.currentTimeMillis(),
                                                ),
                                            )
                                        }
                                    } catch (cause: CancellationException) {
                                        throw cause
                                    } catch (cause: Exception) {
                                        TrainingMutationResult.Failed(cause)
                                    }
                                    onMutationResult(result)
                                } finally {
                                    adding = false
                                }
                            }
                        }
                    },
                    onDeleteAction = { onDeleteAction(action.id) },
                    onHistory = { onHistory(exercise) },
                    actionId = action.id,
                    onMoveUp = if (editable && actions.size > 1) {
                        {
                            val target = if (index > 0) index - 1 else actions.size - 1
                            moveAction(index, target)
                        }
                    } else null,
                    onMoveDown = if (editable && actions.size > 1) {
                        {
                            val target = if (index < actions.size - 1) index + 1 else 0
                            moveAction(index, target)
                        }
                    } else null,
                    onLongPress = if (editable && actions.size > 1) {
                        {
                            val target = if (index < actions.size - 1) index + 1 else 0
                            moveAction(index, target)
                        }
                    } else null,
                ) {
                    action.sets.forEach { set ->
                        TrainingSetRow(
                            set = set,
                            unit = unit,
                            editable = editable,
                            onEdit = { onEditSet(action, set) },
                            onDelete = { onDeleteSet(action.id, set.id) },
                        )
                    }
                }
            }
        }
        if (editable) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onPickExercise, modifier = Modifier.weight(1f)) { Text("＋ 動作") }
                Button(
                    onClick = {
                        if (!finishing) {
                            finishing = true
                            scope.launch {
                                try {
                                    val end = System.currentTimeMillis()
                                    val result = withContext(Dispatchers.IO) {
                                        repo.finishWorkout(workoutId = workoutId, finishedAt = end)
                                    }
                                    if (onMutationResult(result)) {
                                        val exportSets = withContext(Dispatchers.IO) { repo.setsFor(workoutId) }
                                        if (exportSets.isNotEmpty()) {
                                            val payload = GarminStrengthExport.build(
                                                workoutId,
                                                startedAt,
                                                end,
                                                exportSets,
                                            )
                                            exportGarminStrength(context, payload)
                                        }
                                        onFinish()
                                    }
                                } finally {
                                    finishing = false
                                }
                            }
                        }
                    },
                    enabled = !finishing,
                    modifier = Modifier.weight(1f),
                ) { Text("結束") }
            }
        } else {
            Text(
                if (finishedAt != null) "訓練已結束" else "訓練已在其他流程結束",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
fun TrainingSetRow(
    set: WorkoutSet,
    unit: WeightUnit,
    editable: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        val rowModifier = if (editable) {
            Modifier.clickable(onClick = onEdit)
        } else {
            Modifier
        }
        Box(
            rowModifier
                .weight(1f)
                .testTag("training-set-row-${set.id}"),
        ) {
            SetTableRow(
                index = set.setIndex,
                reps = "${set.reps}",
                onReps = {},
                weight = fmt(unit.displayFromKg(set.weightKg)),
                onWeight = {},
                rest = set.restSeconds?.toString() ?: "-",
                onRest = {},
                fatigue = set.fatigue,
                onFatigue = {},
                editable = false,
                weightLabel = unit.label,
            )
        }
        if (editable) {
            TextButton(
                onClick = onDelete,
                modifier = Modifier.testTag("training-set-delete-${set.id}"),
            ) { Text("刪除") }
        }
    }
}

@Composable
private fun StatCol(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = Orange)
        Text(label)
    }
}
