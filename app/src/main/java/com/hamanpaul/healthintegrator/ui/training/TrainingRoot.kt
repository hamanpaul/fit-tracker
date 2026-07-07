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
import com.hamanpaul.healthintegrator.training.library.ExerciseLibrary
import com.hamanpaul.healthintegrator.training.model.Exercise
import com.hamanpaul.healthintegrator.training.model.WeightUnit
import com.hamanpaul.healthintegrator.training.model.WorkoutSet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth

private sealed interface Screen {
    data object Calendar : Screen
    data class Day(val date: LocalDate) : Screen
    data class Create(val date: LocalDate) : Screen
    data object Detail : Screen
    data object Picker : Screen
    data class History(val exercise: Exercise) : Screen
    data object Settings : Screen
    data object Edit : Screen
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
    var screen by remember { mutableStateOf<Screen>(Screen.Calendar) }
    var month by remember { mutableStateOf(YearMonth.now()) }

    var workoutId by remember { mutableStateOf<Long?>(null) }
    var startedAt by remember { mutableStateOf(0L) }
    var finishedAt by remember { mutableStateOf<Long?>(null) }
    var sessionName by remember { mutableStateOf("") }
    var editable by remember { mutableStateOf(true) }
    var editingSet by remember { mutableStateOf<WorkoutSet?>(null) }
    var expandedAction by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(Unit) {
        val stored = prefs.exerciseLibraryVersion()
        val reseed = ExerciseLibrary.shouldReseed(current = ExerciseLibrary.VERSION, stored = stored)
        withContext(Dispatchers.IO) {
            val seeder = ExerciseSeeder(context, DatabaseProvider.get(context).exerciseDao())
            if (reseed) seeder.upsertAll() else seeder.seedIfEmpty()
        }
        if (reseed) prefs.setExerciseLibraryVersion(ExerciseLibrary.VERSION)
        unit = prefs.weightUnit()
    }

    fun openWorkout(id: Long) {
        scope.launch {
            val w = withContext(Dispatchers.IO) { repo.workoutById(id) }
            if (w != null) {
                workoutId = id
                startedAt = w.startedAt
                finishedAt = w.finishedAt
                sessionName = w.name ?: w.subject ?: "(未命名)"
                editable = w.finishedAt == null
                screen = Screen.Detail
            }
        }
    }

    Scaffold(topBar = {
        TopAppBar(
            title = {
                Text(
                    when (val s = screen) {
                        is Screen.Calendar -> "重訓"
                        is Screen.Day -> s.date.toString()
                        is Screen.Create -> s.date.toString()
                        else -> sessionName.ifEmpty { "重訓" }
                    }
                )
            },
            navigationIcon = {
                if (screen !is Screen.Calendar) {
                    TextButton(onClick = {
                        screen = when (val s = screen) {
                            is Screen.Day -> Screen.Calendar
                            is Screen.Create -> Screen.Day(s.date)
                            is Screen.Picker, is Screen.History, is Screen.Edit -> Screen.Detail
                            is Screen.Settings -> if (workoutId != null) Screen.Detail else Screen.Calendar
                            else -> Screen.Calendar
                        }
                    }) { Text("←") }
                }
            },
            actions = { TextButton(onClick = { screen = Screen.Settings }) { Text("⚙") } },
        )
    }) { pad ->
        Box(Modifier.fillMaxSize().padding(pad)) {
            when (val s = screen) {
                Screen.Calendar -> CalendarHome(
                    repo = repo,
                    month = month,
                    onPrevMonth = { month = month.minusMonths(1) },
                    onNextMonth = { month = month.plusMonths(1) },
                    onDay = { d -> screen = Screen.Day(d) },
                )
                is Screen.Day -> DayView(
                    repo = repo,
                    date = s.date,
                    onCreate = { d -> screen = Screen.Create(d) },
                    onOpen = { id -> openWorkout(id) },
                )
                is Screen.Create -> CreateWorkout(s.date) { subject, color, date ->
                    scope.launch {
                        val now = System.currentTimeMillis()
                        val id = withContext(Dispatchers.IO) {
                            repo.createWorkout(
                                startedAt = now,
                                scheduledDate = date.toString(),
                                subject = subject,
                                colorLabel = color.key,
                            )
                        }
                        workoutId = id
                        startedAt = now
                        finishedAt = null
                        sessionName = subject
                        editable = true
                        screen = Screen.Detail
                    }
                }
                Screen.Detail -> {
                    val id = workoutId
                    if (id == null) {
                        screen = Screen.Calendar
                    } else {
                        SessionDetailScreen(
                            repo = repo,
                            unit = unit,
                            workoutId = id,
                            startedAt = startedAt,
                            finishedAt = finishedAt,
                            name = sessionName,
                            editable = editable,
                            expanded = expandedAction,
                            onToggle = { aid -> expandedAction = if (expandedAction == aid) null else aid },
                            onPickExercise = { screen = Screen.Picker },
                            onHistory = { ex -> screen = Screen.History(ex) },
                            onFinish = { workoutId = null; screen = Screen.Calendar },
                            onEditSet = { _, set -> editingSet = set; screen = Screen.Edit },
                        )
                    }
                }
                Screen.Picker -> {
                    val id = workoutId
                    if (id == null) {
                        screen = Screen.Calendar
                    } else {
                        ExercisePicker(
                            repo = repo,
                            workoutId = id,
                            unit = unit,
                            onAdd = { ex ->
                                scope.launch {
                                    withContext(Dispatchers.IO) { repo.addAction(id, ex.id) }
                                }
                            },
                            onDone = { screen = Screen.Detail },
                        )
                    }
                }
                is Screen.History -> ExerciseHistoryScreen(repo, unit, s.exercise)
                Screen.Settings -> SettingsScreen(
                    prefs = prefs,
                    unit = unit,
                    onUnit = { unit = it },
                )
                Screen.Edit -> {
                    val es = editingSet
                    if (es != null) {
                        EditValue(
                            initialReps = es.reps,
                            initialWeightKg = es.weightKg,
                            initialRest = es.restSeconds,
                            initialFatigue = es.fatigue,
                            unit = unit,
                            onConfirm = { reps, w, rest, fat ->
                                scope.launch {
                                    withContext(Dispatchers.IO) {
                                        repo.updateSet(es.id, reps, w, rest, fat)
                                    }
                                    screen = Screen.Detail
                                }
                            },
                            onCancel = { screen = Screen.Detail },
                        )
                    } else {
                        LaunchedEffect(Unit) { screen = Screen.Detail }
                    }
                }
            }
        }
    }
}
