package com.hamanpaul.healthintegrator.ui.training

import androidx.compose.foundation.layout.Arrangement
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
import com.hamanpaul.healthintegrator.settings.TrainingPrefs
import com.hamanpaul.healthintegrator.training.calc.Calories
import com.hamanpaul.healthintegrator.training.calc.RestCountdown
import com.hamanpaul.healthintegrator.training.calc.Tonnage
import com.hamanpaul.healthintegrator.training.export.GarminStrengthExport
import com.hamanpaul.healthintegrator.training.model.Exercise
import com.hamanpaul.healthintegrator.training.model.Fatigue
import com.hamanpaul.healthintegrator.training.model.WeightUnit
import com.hamanpaul.healthintegrator.training.model.WorkoutSet
import com.hamanpaul.healthintegrator.ui.training.components.ExerciseCard
import com.hamanpaul.healthintegrator.ui.training.components.SetTableRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val Orange = Color(0xFFFF9800)
private fun fmt(d: Double): String = if (d == d.toLong().toDouble()) d.toLong().toString() else d.toString()

@Composable
fun SessionDetailScreen(
    repo: TrainingRepository,
    prefs: TrainingPrefs,
    unit: WeightUnit,
    autoCountdown: Boolean,
    defaultRest: Int,
    workoutId: Long,
    startedAt: Long,
    finishedAt: Long?,
    name: String,
    exercises: List<Exercise>,
    editable: Boolean,
    onPickExercise: () -> Unit,
    onHistory: (Exercise) -> Unit,
    onFinish: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var setsByEx by remember { mutableStateOf<Map<String, List<WorkoutSet>>>(emptyMap()) }
    var expanded by remember { mutableStateOf<String?>(null) }
    var bodyweight by remember { mutableStateOf(0.0) }
    var met by remember { mutableStateOf(5.0) }
    var draftReps by remember { mutableStateOf(mapOf<String, String>()) }
    var draftWeight by remember { mutableStateOf(mapOf<String, String>()) }
    var draftRest by remember { mutableStateOf(mapOf<String, String>()) }
    var draftFatigue by remember { mutableStateOf(mapOf<String, Fatigue?>()) }
    var restStartAt by remember { mutableStateOf<Long?>(null) }
    var restTotal by remember { mutableStateOf(0) }
    var remaining by remember { mutableStateOf(0) }
    var adding by remember { mutableStateOf(false) }

    fun reload() {
        scope.launch {
            val all = withContext(Dispatchers.IO) { repo.setsFor(workoutId) }
            setsByEx = exercises.associate { ex -> ex.id to all.filter { it.exerciseId == ex.id } }
        }
    }

    LaunchedEffect(workoutId, exercises) {
        bodyweight = prefs.bodyweightKg()
        met = prefs.met()
        reload()
    }
    LaunchedEffect(restStartAt) {
        val start = restStartAt ?: return@LaunchedEffect
        while (true) {
            remaining = RestCountdown.remainingSeconds(start, restTotal, System.currentTimeMillis())
            if (remaining <= 0) break
            delay(500)
        }
    }

    val allSets = setsByEx.values.flatten()
    val kcalEnd = finishedAt ?: System.currentTimeMillis()
    val kcal = Calories.estimate(met, bodyweight, startedAt, kcalEnd)

    Column(Modifier.fillMaxSize().padding(12.dp)) {
        Text(name, style = MaterialTheme.typography.titleLarge)
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            StatCol("總動作數", "${exercises.size}")
            StatCol("總訓練量KG", fmt(Tonnage.session(allSets)))
            StatCol("總消耗量KCAL", fmt(kcal))
        }
        if (restStartAt != null && remaining > 0) Text("休息中：${remaining}s", color = Orange)
        LazyColumn(Modifier.weight(1f)) {
            items(exercises, key = { it.id }) { ex ->
                val sets = setsByEx[ex.id] ?: emptyList()
                ExerciseCard(
                    exercise = ex,
                    sets = sets,
                    unit = unit,
                    expanded = expanded == ex.id,
                    onToggle = { expanded = if (expanded == ex.id) null else ex.id },
                    editable = editable,
                    onAddSet = {
                        val w = draftWeight[ex.id]?.toDoubleOrNull()
                        val reps = draftReps[ex.id]?.toIntOrNull()
                        if (!adding && w != null && reps != null) {
                            val rest = draftRest[ex.id]?.toIntOrNull()
                            adding = true
                            scope.launch {
                                try {
                                    withContext(Dispatchers.IO) {
                                        // 由新鮮 DB count 算 setIndex，避免雙擊race撞號
                                        val nextIndex = repo.setsFor(workoutId).count { it.exerciseId == ex.id } + 1
                                        repo.addSet(
                                            workoutId,
                                            WorkoutSet(
                                                exerciseId = ex.id,
                                                setIndex = nextIndex,
                                                weightKg = unit.toKg(w),
                                                reps = reps,
                                                restSeconds = rest,
                                                fatigue = draftFatigue[ex.id],
                                                completedAt = System.currentTimeMillis(),
                                            ),
                                        )
                                    }
                                    draftWeight = draftWeight - ex.id
                                    draftReps = draftReps - ex.id
                                    draftRest = draftRest - ex.id
                                    draftFatigue = draftFatigue - ex.id
                                    reload()
                                    if (autoCountdown) {
                                        restTotal = rest ?: defaultRest
                                        restStartAt = System.currentTimeMillis()
                                    }
                                } finally {
                                    adding = false
                                }
                            }
                        }
                    },
                    onHistory = { onHistory(ex) },
                ) {
                    sets.forEach { s ->
                        SetTableRow(
                            index = s.setIndex,
                            reps = "${s.reps}", onReps = {},
                            weight = fmt(unit.displayFromKg(s.weightKg)), onWeight = {},
                            rest = s.restSeconds?.toString() ?: "-", onRest = {},
                            fatigue = s.fatigue, onFatigue = {},
                            editable = false,
                        )
                    }
                    if (editable) {
                        SetTableRow(
                            index = sets.size + 1,
                            reps = draftReps[ex.id] ?: "", onReps = { draftReps = draftReps + (ex.id to it) },
                            weight = draftWeight[ex.id] ?: "", onWeight = { draftWeight = draftWeight + (ex.id to it) },
                            rest = draftRest[ex.id] ?: "", onRest = { draftRest = draftRest + (ex.id to it) },
                            fatigue = draftFatigue[ex.id], onFatigue = { draftFatigue = draftFatigue + (ex.id to it) },
                            editable = true,
                            weightLabel = unit.label,
                        )
                    }
                }
            }
        }
        if (editable) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onPickExercise, modifier = Modifier.weight(1f)) { Text("＋ 動作") }
                Button(onClick = {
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
                }, modifier = Modifier.weight(1f)) { Text("結束") }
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
