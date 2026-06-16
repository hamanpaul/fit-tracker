package com.hamanpaul.healthintegrator.ui.training

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.hamanpaul.healthintegrator.data.ExerciseSeeder
import com.hamanpaul.healthintegrator.data.TrainingRepository
import com.hamanpaul.healthintegrator.data.db.DatabaseProvider
import com.hamanpaul.healthintegrator.settings.TrainingPrefs
import com.hamanpaul.healthintegrator.training.model.Exercise
import com.hamanpaul.healthintegrator.training.model.WeightUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private sealed interface Screen {
    data object Home : Screen
    data object New : Screen
    data object Detail : Screen
    data object Picker : Screen
    data class History(val exercise: Exercise) : Screen
    data object Settings : Screen
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrainingRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember {
        val db = DatabaseProvider.get(context)
        TrainingRepository(db.exerciseDao(), db.workoutDao())
    }
    val prefs = remember { TrainingPrefs(context) }

    var unit by remember { mutableStateOf(WeightUnit.KG) }
    var autoCountdown by remember { mutableStateOf(false) }
    var defaultRest by remember { mutableStateOf(90) }
    var screen by remember { mutableStateOf<Screen>(Screen.Home) }

    var workoutId by remember { mutableStateOf<Long?>(null) }
    var startedAt by remember { mutableStateOf(0L) }
    var finishedAt by remember { mutableStateOf<Long?>(null) }
    var sessionName by remember { mutableStateOf("") }
    var sessionExercises by remember { mutableStateOf<List<Exercise>>(emptyList()) }
    var editable by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            ExerciseSeeder(context, DatabaseProvider.get(context).exerciseDao()).seedIfEmpty()
        }
        unit = prefs.weightUnit()
        autoCountdown = prefs.autoRestCountdownEnabled()
        defaultRest = prefs.defaultRestSeconds()
    }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text(if (screen is Screen.Home) "重訓" else sessionName.ifEmpty { "重訓" }) },
            navigationIcon = {
                if (screen !is Screen.Home) {
                    TextButton(onClick = {
                        screen = when (screen) {
                            is Screen.Picker, is Screen.History -> Screen.Detail
                            is Screen.Settings -> if (workoutId != null) Screen.Detail else Screen.Home
                            else -> Screen.Home
                        }
                    }) { Text("←") }
                }
            },
            actions = { TextButton(onClick = { screen = Screen.Settings }) { Text("⚙") } },
        )
    }) { pad ->
        Box(Modifier.fillMaxSize().padding(pad)) {
            when (val s = screen) {
                Screen.Home -> HomeScreen(
                    repo = repo,
                    unit = unit,
                    onNew = { screen = Screen.New },
                    onOpen = { id ->
                        scope.launch {
                            val w = withContext(Dispatchers.IO) { repo.workoutById(id) }
                            if (w != null) {
                                val sets = withContext(Dispatchers.IO) { repo.setsFor(id) }
                                val ids = sets.map { it.exerciseId }.distinct()
                                val exs = withContext(Dispatchers.IO) { repo.exercisesByIds(ids) }
                                workoutId = id
                                startedAt = w.startedAt
                                finishedAt = w.finishedAt
                                sessionName = w.name ?: "(未命名)"
                                sessionExercises = ids.mapNotNull { eid -> exs.find { it.id == eid } }
                                editable = w.finishedAt == null
                                screen = Screen.Detail
                            }
                        }
                    },
                )
                Screen.New -> NewSessionScreen(prefs) { nm ->
                    scope.launch {
                        val now = System.currentTimeMillis()
                        val id = withContext(Dispatchers.IO) { repo.startWorkout(now, nm) }
                        workoutId = id
                        startedAt = now
                        finishedAt = null
                        sessionName = nm
                        sessionExercises = emptyList()
                        editable = true
                        screen = Screen.Detail
                    }
                }
                Screen.Detail -> {
                    val id = workoutId
                    if (id == null) {
                        screen = Screen.Home
                    } else {
                        SessionDetailScreen(
                            repo = repo,
                            prefs = prefs,
                            unit = unit,
                            autoCountdown = autoCountdown,
                            defaultRest = defaultRest,
                            workoutId = id,
                            startedAt = startedAt,
                            finishedAt = finishedAt,
                            name = sessionName,
                            exercises = sessionExercises,
                            editable = editable,
                            onPickExercise = { screen = Screen.Picker },
                            onHistory = { ex -> screen = Screen.History(ex) },
                            onFinish = { workoutId = null; screen = Screen.Home },
                        )
                    }
                }
                Screen.Picker -> ExercisePicker(repo) { ex ->
                    if (sessionExercises.none { it.id == ex.id }) sessionExercises = sessionExercises + ex
                    screen = Screen.Detail
                }
                is Screen.History -> ExerciseHistoryScreen(repo, unit, s.exercise)
                Screen.Settings -> SettingsScreen(
                    prefs = prefs,
                    unit = unit,
                    onUnit = { unit = it },
                    autoCountdown = autoCountdown,
                    onAutoCountdown = { autoCountdown = it },
                )
            }
        }
    }
}
