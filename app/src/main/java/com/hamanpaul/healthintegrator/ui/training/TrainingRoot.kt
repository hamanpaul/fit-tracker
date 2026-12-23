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
import com.hamanpaul.healthintegrator.data.TrainingMutationResult.Applied
import com.hamanpaul.healthintegrator.data.TrainingRepository
import com.hamanpaul.healthintegrator.data.WorkoutMetadataUpdate
import com.hamanpaul.healthintegrator.data.db.DatabaseProvider
import com.hamanpaul.healthintegrator.settings.TrainingPrefs
import com.hamanpaul.healthintegrator.settings.deleteRemovedFeatureSettings
import com.hamanpaul.healthintegrator.training.calendar.CalendarWorkout
import com.hamanpaul.healthintegrator.training.calendar.localDate
import com.hamanpaul.healthintegrator.training.library.ExerciseLibrary
import com.hamanpaul.healthintegrator.training.model.Exercise
import com.hamanpaul.healthintegrator.training.model.WeightUnit
import com.hamanpaul.healthintegrator.training.model.Workout
import com.hamanpaul.healthintegrator.training.model.WorkoutColor
import com.hamanpaul.healthintegrator.training.model.WorkoutSet
import com.hamanpaul.healthintegrator.training.model.title
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

internal sealed interface Screen {
    data object Calendar : Screen
    data class Day(val date: LocalDate) : Screen
    data class Create(val date: LocalDate) : Screen
    data object Detail : Screen
    data object Picker : Screen
    data class History(val exercise: Exercise) : Screen
    data object Settings : Screen
    data class Edit(val actionId: Long, val set: WorkoutSet) : Screen
}

internal sealed interface Prompt {
    data object EditWorkout : Prompt
    data object DeleteWorkout : Prompt
    data class DeleteAction(val actionId: Long) : Prompt
    data class DeleteSet(val actionId: Long, val setId: Long) : Prompt
}

/** 寫入結果對應到畫面：只有成功才刷新；失敗一律給通用訊息，不外露例外內容。 */
fun <T> handleTrainingMutationResult(
    result: TrainingMutationResult<T>,
    onApplied: (T) -> Unit,
    onFeedback: (String) -> Unit,
) = when (result) {
    is Applied -> onApplied(result.value)
    TrainingMutationResult.NotFound -> onFeedback("找不到項目，請重新開啟後再試。")
    TrainingMutationResult.FinishedWorkout -> onFeedback("此訓練已結束，無法修改動作或組數。")
    is TrainingMutationResult.Failed -> onFeedback("操作失敗，請稍後再試。")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrainingRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val db = remember { DatabaseProvider.get(context) }
    val repo = remember { TrainingRepository(db.exerciseDao(), db.workoutDao()) }
    val prefs = remember { TrainingPrefs(context) }

    var unit by remember { mutableStateOf(WeightUnit.KG) }
    var screen by remember { mutableStateOf<Screen>(Screen.Calendar) }
    var prompt by remember { mutableStateOf<Prompt?>(null) }
    var month by remember { mutableStateOf(YearMonth.now()) }
    var entries by remember { mutableStateOf<Map<LocalDate, List<CalendarWorkout>>>(emptyMap()) }
    var refreshRevision by remember { mutableIntStateOf(0) }
    var libraryRevision by remember { mutableIntStateOf(0) }

    var workout by remember { mutableStateOf<Workout?>(null) }
    var editable by remember { mutableStateOf(true) }
    var expandedAction by remember { mutableStateOf<Long?>(null) }

    /** 回到月曆就放掉開啟中的訓練，之後（例如拖曳改日期）才不會再顯示舊資料。 */
    fun show(target: Screen) {
        if (target == Screen.Calendar) workout = null
        screen = target
    }

    val navigateBack = {
        show(
            when (val current = screen) {
                is Screen.Create -> Screen.Day(current.date)
                Screen.Picker, is Screen.History, is Screen.Edit -> Screen.Detail
                Screen.Settings -> if (workout != null) Screen.Detail else Screen.Calendar
                else -> Screen.Calendar
            },
        )
    }
    BackHandler(screen != Screen.Calendar, navigateBack)

    suspend fun reloadCalendar() { entries = withContext(Dispatchers.IO) { repo.workoutsByDate() } }

    LaunchedEffect(Unit) {
        reloadCalendar()
        unit = prefs.weightUnit()
        val reseed = ExerciseLibrary.shouldReseed(ExerciseLibrary.VERSION, prefs.exerciseLibraryVersion())
        withContext(Dispatchers.IO) {
            deleteRemovedFeatureSettings(context)
            ExerciseSeeder(context, db.exerciseDao()).run { if (reseed) upsertAll() else seedIfEmpty() }
        }
        if (reseed) {
            prefs.setExerciseLibraryVersion(ExerciseLibrary.VERSION)
            repo.onLibraryChanged()
            libraryRevision++
        }
    }

    fun consume(result: TrainingMutationResult<*>): Boolean {
        if (result == TrainingMutationResult.FinishedWorkout) {
            editable = false
            if (screen is Screen.Edit || screen == Screen.Picker) screen = Screen.Detail
        }
        handleTrainingMutationResult(
            result,
            onApplied = { refreshRevision++ },
            onFeedback = { scope.launch { snackbar.showSnackbar(it) } },
        )
        return result is Applied
    }

    fun mutate(write: () -> TrainingMutationResult<*>, onApplied: suspend () -> Unit = {}) {
        scope.launch {
            val result = withContext(Dispatchers.IO) { write() }
            prompt = null
            if (consume(result)) onApplied()
        }
    }

    fun openWorkout(id: Long) {
        scope.launch {
            workout = withContext(Dispatchers.IO) { repo.workoutById(id) }
            editable = workout?.finishedAt == null
            expandedAction = null
            if (workout == null) consume(TrainingMutationResult.NotFound) else screen = Screen.Detail
        }
    }

    fun createWorkout(subject: String, color: WorkoutColor, date: LocalDate) {
        scope.launch {
            val id = withContext(Dispatchers.IO) {
                repo.createWorkout(System.currentTimeMillis(), date.toString(), subject, color.key)
            }
            reloadCalendar()
            openWorkout(id)
        }
    }

    fun moveWorkout(id: Long, date: LocalDate) = mutate({
        repo.workoutById(id)?.let {
            val subject = it.subject ?: it.name ?: ""
            repo.updateWorkoutMetadata(id, WorkoutMetadataUpdate(subject, it.colorLabel ?: "", date.toString()))
        } ?: TrainingMutationResult.NotFound
    }, ::reloadCalendar)

    val title = when (val current = screen) {
        Screen.Calendar -> "重訓"
        is Screen.Day -> current.date.toString()
        is Screen.Create -> current.date.toString()
        else -> workout?.title.orEmpty().ifEmpty { "重訓" }
    }
    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = { if (screen != Screen.Calendar) TextButton(navigateBack) { Text("←") } },
                actions = { TextButton({ screen = Screen.Settings }) { Text("⚙") } },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            val open = workout
            val current = screen
            when {
                current is Screen.Day -> DayView(
                    current.date, entries[current.date].orEmpty(), { screen = Screen.Create(current.date) }, ::openWorkout,
                )
                current is Screen.Create -> CreateWorkout(current.date, ::createWorkout)
                current is Screen.History -> ExerciseHistoryScreen(repo, unit, current.exercise)
                current == Screen.Settings -> SettingsScreen(prefs, unit, { unit = it })
                current == Screen.Detail && open != null -> SessionDetailScreen(
                    repo, unit, open, editable, refreshRevision, expandedAction,
                    onToggle = { expandedAction = if (expandedAction == it) null else it },
                    onNavigate = ::show,
                    onPrompt = { prompt = it },
                    onMutationResult = ::consume,
                )
                current == Screen.Picker && open != null -> ExercisePicker(
                    repo, open.id, unit, { mutate({ repo.addAction(open.id, it.id) }) },
                    onDone = { screen = Screen.Detail }, libraryRevision,
                )
                current is Screen.Edit && open != null -> EditValue(
                    current.set.reps, current.set.weightKg, current.set.restSeconds, current.set.fatigue, unit,
                    { reps, kg, rest, fatigue ->
                        mutate({ repo.updateSet(open.id, current.actionId, current.set.id, reps, kg, rest, fatigue) }) {
                            screen = Screen.Detail
                        }
                    }, onCancel = { screen = Screen.Detail },
                )
                else -> CalendarHome(entries, month, { month = it }, { screen = Screen.Day(it) }, ::moveWorkout)
            }
        }
    }

    val open = workout ?: return
    val dismiss = { prompt = null }
    when (val asked = prompt) {
        null -> Unit
        Prompt.EditWorkout -> WorkoutMetadataDialog(
            open.title, WorkoutColor.fromKey(open.colorLabel), open.localDate(ZoneId.systemDefault()).toString(), dismiss,
        ) { update ->
            mutate({ repo.updateWorkoutMetadata(open.id, update) }) {
                workout = open.copy(
                    name = update.subject, subject = update.subject,
                    colorLabel = update.colorLabel, scheduledDate = update.scheduledDate,
                )
                reloadCalendar()
            }
        }
        Prompt.DeleteWorkout -> WorkoutDeleteDialog(dismiss) {
            mutate({ repo.deleteWorkout(open.id) }) {
                reloadCalendar()
                workout = null
                screen = Screen.Day(open.localDate(ZoneId.systemDefault()))
            }
        }
        is Prompt.DeleteAction -> TrainingDeleteDialog(TrainingDeleteTarget.ACTION, dismiss) {
            mutate({ repo.deleteAction(open.id, asked.actionId) }) {
                if (expandedAction == asked.actionId) expandedAction = null
            }
        }
        is Prompt.DeleteSet -> TrainingDeleteDialog(TrainingDeleteTarget.SET, dismiss) {
            mutate({ repo.deleteSet(open.id, asked.actionId, asked.setId) })
        }
    }
}
