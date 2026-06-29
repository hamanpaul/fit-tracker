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
import androidx.compose.ui.unit.dp
import com.hamanpaul.healthintegrator.data.TrainingRepository
import com.hamanpaul.healthintegrator.training.calc.NewSetDefaults
import com.hamanpaul.healthintegrator.training.calc.Tonnage
import com.hamanpaul.healthintegrator.training.export.GarminStrengthExport
import com.hamanpaul.healthintegrator.training.model.Exercise
import com.hamanpaul.healthintegrator.training.model.WeightUnit
import com.hamanpaul.healthintegrator.training.model.WorkoutExercise
import com.hamanpaul.healthintegrator.training.model.WorkoutSet
import com.hamanpaul.healthintegrator.ui.training.components.ExerciseCard
import com.hamanpaul.healthintegrator.ui.training.components.SetTableRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    onPickExercise: () -> Unit,
    onHistory: (Exercise) -> Unit,
    onFinish: () -> Unit,
    onEditSet: (WorkoutExercise, WorkoutSet) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var actions by remember { mutableStateOf<List<WorkoutExercise>>(emptyList()) }
    var exMeta by remember { mutableStateOf<Map<String, Exercise>>(emptyMap()) }
    var expanded by remember { mutableStateOf<Long?>(null) }
    var adding by remember { mutableStateOf(false) }

    fun reload() {
        scope.launch {
            val newActions = withContext(Dispatchers.IO) { repo.actionsForWorkout(workoutId) }
            val ids = newActions.map { it.exerciseId }.distinct()
            val exList = withContext(Dispatchers.IO) { repo.exercisesByIds(ids) }
            exMeta = exList.associateBy { it.id }
            actions = newActions
        }
    }

    LaunchedEffect(workoutId) {
        reload()
    }

    val allSets = actions.flatMap { it.sets }

    Column(Modifier.fillMaxSize().padding(12.dp)) {
        Text(name, style = MaterialTheme.typography.titleLarge)
        Row(
            Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            StatCol("動作數", "${actions.size}")
            StatCol("訓練量KG", fmt(Tonnage.session(allSets)))
        }
        LazyColumn(Modifier.weight(1f)) {
            items(actions, key = { it.id }) { action ->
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
                    onToggle = { expanded = if (expanded == action.id) null else action.id },
                    editable = editable,
                    onAddSet = {
                        if (!adding) {
                            adding = true
                            scope.launch {
                                try {
                                    val draft = NewSetDefaults.forNextSet(action.sets)
                                    withContext(Dispatchers.IO) {
                                        repo.addSetToAction(
                                            action.id,
                                            workoutId,
                                            action.exerciseId,
                                            WorkoutSet(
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
                                    reload()
                                } finally {
                                    adding = false
                                }
                            }
                        }
                    },
                    onHistory = { onHistory(exercise) },
                ) {
                    action.sets.forEach { s ->
                        Box(Modifier.fillMaxWidth().clickable { onEditSet(action, s) }) {
                            SetTableRow(
                                index = s.setIndex,
                                reps = "${s.reps}",
                                onReps = {},
                                weight = fmt(unit.displayFromKg(s.weightKg)),
                                onWeight = {},
                                rest = s.restSeconds?.toString() ?: "-",
                                onRest = {},
                                fatigue = s.fatigue,
                                onFatigue = {},
                                editable = false,
                                weightLabel = unit.label,
                            )
                        }
                    }
                }
            }
        }
        if (editable) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onPickExercise, modifier = Modifier.weight(1f)) { Text("＋ 動作") }
                Button(
                    onClick = {
                        scope.launch {
                            val end = System.currentTimeMillis()
                            withContext(Dispatchers.IO) { repo.finishWorkout(workoutId, startedAt, end) }
                            val exportSets = withContext(Dispatchers.IO) { repo.setsFor(workoutId) }
                            if (exportSets.isNotEmpty()) {
                                val payload = GarminStrengthExport.build(workoutId, startedAt, end, exportSets)
                                exportGarminStrength(context, payload)
                            }
                            onFinish()
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) { Text("結束") }
            }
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
