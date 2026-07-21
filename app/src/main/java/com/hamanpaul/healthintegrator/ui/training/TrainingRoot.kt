package com.hamanpaul.healthintegrator.ui.training

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.hamanpaul.healthintegrator.data.ExerciseSeeder
import com.hamanpaul.healthintegrator.data.TrainingMutationResult
import com.hamanpaul.healthintegrator.data.TrainingRepository
import com.hamanpaul.healthintegrator.data.WorkoutMetadataUpdate
import com.hamanpaul.healthintegrator.data.db.DatabaseProvider
import com.hamanpaul.healthintegrator.settings.TrainingPrefs
import com.hamanpaul.healthintegrator.training.library.ExerciseLibrary
import com.hamanpaul.healthintegrator.training.model.Exercise
import com.hamanpaul.healthintegrator.training.model.WeightUnit
import com.hamanpaul.healthintegrator.training.model.WorkoutColor
import com.hamanpaul.healthintegrator.training.model.WorkoutSet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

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

private data class EditingSetState(
    val actionId: Long,
    val set: WorkoutSet,
)

private data class SetOwner(
    val actionId: Long,
    val setId: Long,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrainingRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val repo = remember {
        val db = DatabaseProvider.get(context)
        TrainingRepository(db.exerciseDao(), db.workoutDao())
    }
    val prefs = remember { TrainingPrefs(context) }

    var unit by remember { mutableStateOf(WeightUnit.KG) }
    var screen by remember { mutableStateOf<Screen>(Screen.Calendar) }
    var month by remember { mutableStateOf(YearMonth.now()) }
    var refreshRevision by remember { mutableIntStateOf(0) }

    var workoutId by remember { mutableStateOf<Long?>(null) }
    var startedAt by remember { mutableStateOf(0L) }
    var finishedAt by remember { mutableStateOf<Long?>(null) }
    var sessionName by remember { mutableStateOf("") }
    var workoutColor by remember { mutableStateOf(WorkoutColor.DEFAULT) }
    var scheduledDate by remember { mutableStateOf(LocalDate.now().toString()) }
    var workoutDay by remember { mutableStateOf(LocalDate.now()) }
    var editable by remember { mutableStateOf(true) }
    var editingSet by remember { mutableStateOf<EditingSetState?>(null) }
    var expandedAction by remember { mutableStateOf<Long?>(null) }

    var showMetadataEdit by remember { mutableStateOf(false) }
    var showWorkoutDelete by remember { mutableStateOf(false) }
    var pendingActionDelete by remember { mutableStateOf<Long?>(null) }
    var pendingSetDelete by remember { mutableStateOf<SetOwner?>(null) }

    BackHandler(enabled = screen !is Screen.Calendar) {
        screen = when (val current = screen) {
            is Screen.Day -> Screen.Calendar
            is Screen.Create -> Screen.Day(current.date)
            is Screen.Picker, is Screen.History, is Screen.Edit -> Screen.Detail
            is Screen.Settings -> if (workoutId != null) Screen.Detail else Screen.Calendar
            else -> Screen.Calendar
        }
    }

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

    fun consumeMutationResult(result: TrainingMutationResult<*>): Boolean {
        var applied = false
        if (result === TrainingMutationResult.FinishedWorkout) {
            editable = false
            editingSet = null
            if (screen is Screen.Edit || screen is Screen.Picker) screen = Screen.Detail
        }
        handleTrainingMutationResult(
            result = result,
            onApplied = {
                refreshRevision += 1
                applied = true
            },
            onFeedback = { message ->
                scope.launch { snackbarHostState.showSnackbar(message) }
            },
        )
        return applied
    }

    fun clearWorkoutState() {
        workoutId = null
        editingSet = null
        expandedAction = null
        showMetadataEdit = false
        showWorkoutDelete = false
        pendingActionDelete = null
        pendingSetDelete = null
    }

    fun openWorkout(id: Long) {
        scope.launch {
            val workout = withContext(Dispatchers.IO) { repo.workoutById(id) }
            if (workout == null) {
                consumeMutationResult(TrainingMutationResult.NotFound)
                return@launch
            }
            workoutId = id
            startedAt = workout.startedAt
            finishedAt = workout.finishedAt
            sessionName = workout.subject ?: workout.name ?: "(未命名)"
            workoutColor = WorkoutColor.fromKey(workout.colorLabel)
            val fallbackDay = Instant.ofEpochMilli(workout.startedAt)
                .atZone(ZoneId.systemDefault())
                .toLocalDate()
            workoutDay = workout.scheduledDate
                ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                ?: fallbackDay
            scheduledDate = workoutDay.toString()
            editable = workout.finishedAt == null
            editingSet = null
            expandedAction = null
            screen = Screen.Detail
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        when (val current = screen) {
                            is Screen.Calendar -> "重訓"
                            is Screen.Day -> current.date.toString()
                            is Screen.Create -> current.date.toString()
                            else -> sessionName.ifEmpty { "重訓" }
                        },
                    )
                },
                navigationIcon = {
                    if (screen !is Screen.Calendar) {
                        TextButton(onClick = {
                            screen = when (val current = screen) {
                                is Screen.Day -> Screen.Calendar
                                is Screen.Create -> Screen.Day(current.date)
                                is Screen.Picker, is Screen.History, is Screen.Edit -> Screen.Detail
                                is Screen.Settings -> if (workoutId != null) Screen.Detail else Screen.Calendar
                                else -> Screen.Calendar
                            }
                        }) { Text("←") }
                    }
                },
                actions = { TextButton(onClick = { screen = Screen.Settings }) { Text("⚙") } },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (val current = screen) {
                Screen.Calendar -> CalendarHome(
                    repo = repo,
                    month = month,
                    refreshRevision = refreshRevision,
                    onPrevMonth = { month = month.minusMonths(1) },
                    onNextMonth = { month = month.plusMonths(1) },
                    onDay = { date -> screen = Screen.Day(date) },
                    onMoveWorkout = { workoutIdToMove, targetDate ->
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                val workout = repo.workoutById(workoutIdToMove)
                                if (workout != null) {
                                    repo.updateWorkoutMetadata(
                                        workoutId = workoutIdToMove,
                                        update = WorkoutMetadataUpdate(
                                            subject = workout.subject ?: workout.name ?: "",
                                            colorLabel = workout.colorLabel ?: "",
                                            scheduledDate = targetDate.toString(),
                                        )
                                    )
                                } else {
                                    TrainingMutationResult.NotFound
                                }
                            }
                            consumeMutationResult(result)
                        }
                    },
                )
                is Screen.Day -> DayView(
                    repo = repo,
                    date = current.date,
                    refreshRevision = refreshRevision,
                    onCreate = { date -> screen = Screen.Create(date) },
                    onOpen = { id -> openWorkout(id) },
                )
                is Screen.Create -> CreateWorkout(current.date) { subject, color, date ->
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
                        workoutColor = color
                        scheduledDate = date.toString()
                        workoutDay = date
                        editable = true
                        consumeMutationResult(TrainingMutationResult.Applied(id))
                        screen = Screen.Detail
                    }
                }
                Screen.Detail -> {
                    val id = workoutId
                    if (id == null) {
                        LaunchedEffect(Unit) { screen = Screen.Calendar }
                    } else {
                        SessionDetailScreen(
                            repo = repo,
                            unit = unit,
                            workoutId = id,
                            startedAt = startedAt,
                            finishedAt = finishedAt,
                            name = sessionName,
                            editable = editable,
                            refreshRevision = refreshRevision,
                            expanded = expandedAction,
                            onToggle = { actionId ->
                                expandedAction = if (expandedAction == actionId) null else actionId
                            },
                            onPickExercise = { if (editable) screen = Screen.Picker },
                            onHistory = { exercise -> screen = Screen.History(exercise) },
                            onEditWorkout = { showMetadataEdit = true },
                            onDeleteWorkout = { showWorkoutDelete = true },
                            onDeleteAction = { actionId ->
                                if (editable) pendingActionDelete = actionId
                            },
                            onDeleteSet = { actionId, setId ->
                                if (editable) pendingSetDelete = SetOwner(actionId, setId)
                            },
                            onFinish = {
                                clearWorkoutState()
                                screen = Screen.Calendar
                            },
                            onEditSet = { action, set ->
                                if (editable) {
                                    editingSet = EditingSetState(action.id, set)
                                    screen = Screen.Edit
                                }
                            },
                            onMutationResult = ::consumeMutationResult,
                        )
                    }
                }
                Screen.Picker -> {
                    val id = workoutId
                    if (id == null || !editable) {
                        LaunchedEffect(Unit) { screen = Screen.Calendar }
                    } else {
                        ExercisePicker(
                            repo = repo,
                            workoutId = id,
                            unit = unit,
                            onAdd = { exercise ->
                                scope.launch {
                                    val result = withContext(Dispatchers.IO) {
                                        repo.addAction(id, exercise.id)
                                    }
                                    consumeMutationResult(result)
                                }
                            },
                            onDone = { screen = Screen.Detail },
                        )
                    }
                }
                is Screen.History -> ExerciseHistoryScreen(repo, unit, current.exercise)
                Screen.Settings -> SettingsScreen(
                    prefs = prefs,
                    unit = unit,
                    onUnit = { unit = it },
                )
                Screen.Edit -> {
                    val owner = editingSet
                    val id = workoutId
                    if (owner != null && id != null && editable) {
                        EditValue(
                            initialReps = owner.set.reps,
                            initialWeightKg = owner.set.weightKg,
                            initialRest = owner.set.restSeconds,
                            initialFatigue = owner.set.fatigue,
                            unit = unit,
                            onConfirm = { reps, weightKg, rest, fatigue ->
                                scope.launch {
                                    val result = withContext(Dispatchers.IO) {
                                        repo.updateSet(
                                            workoutId = id,
                                            actionId = owner.actionId,
                                            setId = owner.set.id,
                                            reps = reps,
                                            weightKg = weightKg,
                                            restSeconds = rest,
                                            fatigue = fatigue,
                                        )
                                    }
                                    if (consumeMutationResult(result)) {
                                        editingSet = null
                                        screen = Screen.Detail
                                    }
                                }
                            },
                            onCancel = {
                                editingSet = null
                                screen = Screen.Detail
                            },
                        )
                    } else {
                        LaunchedEffect(Unit) {
                            editingSet = null
                            screen = Screen.Detail
                        }
                    }
                }
            }
        }
    }

    if (showMetadataEdit) {
        val id = workoutId
        if (id != null) {
            WorkoutMetadataDialog(
                initialSubject = sessionName,
                initialColor = workoutColor,
                initialScheduledDate = scheduledDate,
                onDismiss = { showMetadataEdit = false },
                onConfirm = { update: WorkoutMetadataUpdate ->
                    scope.launch {
                        val result = withContext(Dispatchers.IO) {
                            repo.updateWorkoutMetadata(id, update)
                        }
                        showMetadataEdit = false
                        if (consumeMutationResult(result)) {
                            sessionName = update.subject
                            workoutColor = WorkoutColor.fromKey(update.colorLabel)
                            scheduledDate = update.scheduledDate
                            workoutDay = LocalDate.parse(update.scheduledDate)
                        }
                    }
                },
            )
        }
    }

    if (showWorkoutDelete) {
        val id = workoutId
        if (id != null) {
            WorkoutDeleteDialog(
                onDismiss = { showWorkoutDelete = false },
                onConfirm = {
                    scope.launch {
                        val returnDay = workoutDay
                        val result = withContext(Dispatchers.IO) { repo.deleteWorkout(id) }
                        showWorkoutDelete = false
                        if (consumeMutationResult(result)) {
                            clearWorkoutState()
                            screen = Screen.Day(returnDay)
                        }
                    }
                },
            )
        }
    }

    pendingActionDelete?.let { actionId ->
        TrainingDeleteDialog(
            target = TrainingDeleteTarget.ACTION,
            onDismiss = { pendingActionDelete = null },
            onConfirm = {
                val id = workoutId
                if (id == null) {
                    pendingActionDelete = null
                } else {
                    scope.launch {
                        val result = withContext(Dispatchers.IO) {
                            repo.deleteAction(id, actionId)
                        }
                        pendingActionDelete = null
                        if (consumeMutationResult(result) && expandedAction == actionId) {
                            expandedAction = null
                        }
                    }
                }
            },
        )
    }

    pendingSetDelete?.let { owner ->
        TrainingDeleteDialog(
            target = TrainingDeleteTarget.SET,
            onDismiss = { pendingSetDelete = null },
            onConfirm = {
                val id = workoutId
                if (id == null) {
                    pendingSetDelete = null
                } else {
                    scope.launch {
                        val result = withContext(Dispatchers.IO) {
                            repo.deleteSet(id, owner.actionId, owner.setId)
                        }
                        pendingSetDelete = null
                        consumeMutationResult(result)
                    }
                }
            },
        )
    }
}
