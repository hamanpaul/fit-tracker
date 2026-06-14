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
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.hamanpaul.healthintegrator.data.ExerciseSeeder
import com.hamanpaul.healthintegrator.data.TrainingRepository
import com.hamanpaul.healthintegrator.data.db.DatabaseProvider
import com.hamanpaul.healthintegrator.settings.TrainingPrefs
import com.hamanpaul.healthintegrator.training.calc.Tonnage
import com.hamanpaul.healthintegrator.training.model.Exercise
import com.hamanpaul.healthintegrator.training.model.WeightUnit
import com.hamanpaul.healthintegrator.training.model.WorkoutSet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class TrainingTab(val label: String) { Library("動作庫"), Session("訓練"), Trends("趨勢") }

@Composable
fun TrainingRoot() {
    val context = LocalContext.current
    val repo = remember {
        val db = DatabaseProvider.get(context)
        TrainingRepository(db.exerciseDao(), db.workoutDao())
    }
    val prefs = remember { TrainingPrefs(context) }

    var tab by remember { mutableStateOf(TrainingTab.Library) }
    var unit by remember { mutableStateOf(WeightUnit.KG) }
    var selected by remember { mutableStateOf<Exercise?>(null) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) { ExerciseSeeder(context, DatabaseProvider.get(context).exerciseDao()).seedIfEmpty() }
        unit = prefs.weightUnit()
    }

    Scaffold(bottomBar = {
        NavigationBar {
            TrainingTab.entries.forEach { t ->
                NavigationBarItem(
                    selected = tab == t,
                    onClick = { tab = t },
                    icon = {},
                    label = { Text(t.label) },
                )
            }
        }
    }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).padding(16.dp)) {
            when (tab) {
                TrainingTab.Library -> LibraryTab(repo) { selected = it; tab = TrainingTab.Session }
                TrainingTab.Session -> SessionTab(repo, prefs, unit, selected)
                TrainingTab.Trends -> TrendsTab(repo, unit, selected)
            }
        }
    }
}

@Composable
private fun LibraryTab(repo: TrainingRepository, onPick: (Exercise) -> Unit) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Exercise>>(emptyList()) }

    fun runSearch() = scope.launch {
        results = withContext(Dispatchers.IO) { repo.searchExercises(query) }
    }
    LaunchedEffect(Unit) { runSearch() }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it; runSearch() },
            label = { Text("搜尋動作") },
            modifier = Modifier.fillMaxWidth(),
        )
        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(results) { ex ->
                Button(onClick = { onPick(ex) }, modifier = Modifier.fillMaxWidth()) {
                    Text("${ex.name}  ·  ${ex.primaryMuscles.joinToString().ifEmpty { ex.category ?: "" }}")
                }
            }
        }
    }
}

@Composable
private fun SessionTab(
    repo: TrainingRepository,
    prefs: TrainingPrefs,
    unit: WeightUnit,
    selected: Exercise?,
) {
    val scope = rememberCoroutineScope()
    var workoutId by remember { mutableStateOf<Long?>(null) }
    var startedAt by remember { mutableStateOf(0L) }
    var sets by remember { mutableStateOf<List<WorkoutSet>>(emptyList()) }
    var weightText by remember { mutableStateOf("") }
    var repsText by remember { mutableStateOf("") }
    var restText by remember { mutableStateOf("") }

    fun refresh(id: Long) = scope.launch {
        sets = withContext(Dispatchers.IO) { repo.setsFor(id) }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val id = workoutId
        if (id == null) {
            Button(onClick = {
                scope.launch {
                    val now = System.currentTimeMillis()
                    val newId = withContext(Dispatchers.IO) { repo.startWorkout(now) }
                    workoutId = newId; startedAt = now; sets = emptyList()
                }
            }, modifier = Modifier.fillMaxWidth()) { Text("開始 workout") }
        } else {
            Text("進行中 workout #$id ·目前單位 ${unit.label}")
            Text("選中動作:${selected?.name ?: "（去動作庫選一個）"}")
            OutlinedTextField(weightText, { weightText = it }, label = { Text("重量(${unit.label})") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(repsText, { repsText = it }, label = { Text("次數") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(restText, { restText = it }, label = { Text("休息秒數(可空)") }, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    val ex = selected ?: return@Button
                    val w = weightText.toDoubleOrNull() ?: return@Button
                    val reps = repsText.toIntOrNull() ?: return@Button
                    scope.launch {
                        val set = WorkoutSet(
                            exerciseId = ex.id,
                            setIndex = sets.count { it.exerciseId == ex.id } + 1,
                            weightKg = unit.toKg(w),
                            reps = reps,
                            restSeconds = restText.toIntOrNull(),
                            completedAt = System.currentTimeMillis(),
                        )
                        withContext(Dispatchers.IO) { repo.addSet(id, set) }
                        weightText = ""; repsText = ""; restText = ""
                        refresh(id)
                    }
                }) { Text("加組") }
                Button(onClick = {
                    scope.launch {
                        withContext(Dispatchers.IO) { repo.finishWorkout(id, startedAt, System.currentTimeMillis()) }
                        workoutId = null; sets = emptyList()
                    }
                }) { Text("結束") }
            }
            Text("本次 tonnage:${Tonnage.session(sets)} kg")
            LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                items(sets) { s ->
                    Text("· ${s.exerciseId}  ${unit.displayFromKg(s.weightKg)}${unit.label} × ${s.reps}" + (s.restSeconds?.let { "  休息${it}s" } ?: ""))
                }
            }
        }
    }
}

@Composable
private fun TrendsTab(repo: TrainingRepository, unit: WeightUnit, selected: Exercise?) {
    val scope = rememberCoroutineScope()
    var summary by remember { mutableStateOf("選一個動作看 PR / 歷史") }

    LaunchedEffect(selected) {
        val ex = selected ?: return@LaunchedEffect
        val (pr, history) = withContext(Dispatchers.IO) {
            repo.exercisePr(ex.id) to repo.exerciseHistory(ex.id)
        }
        summary = "${ex.name}\nPR 最大重量:${unit.displayFromKg(pr.maxWeightKg)}${unit.label}\n" +
            "PR est-1RM:${unit.displayFromKg(pr.maxOneRmKg)}${unit.label}\n歷史組數:${history.size}"
    }

    Text(summary)
}
