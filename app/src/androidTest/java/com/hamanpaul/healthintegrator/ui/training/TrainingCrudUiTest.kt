package com.hamanpaul.healthintegrator.ui.training

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.hamanpaul.healthintegrator.data.TrainingMutationResult
import com.hamanpaul.healthintegrator.data.WorkoutMetadataUpdate
import com.hamanpaul.healthintegrator.settings.TrainingPrefs
import com.hamanpaul.healthintegrator.training.model.Exercise
import com.hamanpaul.healthintegrator.training.model.WeightUnit
import com.hamanpaul.healthintegrator.training.model.WorkoutColor
import com.hamanpaul.healthintegrator.training.model.WorkoutSet
import com.hamanpaul.healthintegrator.training.session.Locations
import com.hamanpaul.healthintegrator.ui.training.components.ExerciseActionControls
import com.hamanpaul.healthintegrator.ui.training.components.ExerciseCard
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class TrainingCrudUiTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun workout_delete_warning_is_unconditional_and_confirm_is_single_shot() {
        var confirmCalls = 0
        var dismissCalls = 0
        compose.setContent {
            MaterialTheme {
                WorkoutDeleteDialog(
                    onDismiss = { dismissCalls += 1 },
                    onConfirm = { confirmCalls += 1 },
                )
            }
        }

        compose.onNodeWithText("刪除只影響本機；先前已匯出的 SMB/Garmin 資料不會被召回。")
            .assertExists()
        compose.onNodeWithTag("workout-delete-confirm").performClick()
        compose.onNodeWithTag("workout-delete-confirm").assertIsNotEnabled()

        assertEquals(1, confirmCalls)
        assertEquals(0, dismissCalls)
    }

    @Test
    fun workout_delete_cancel_never_confirms() {
        var confirmed = false
        var dismissed = false
        compose.setContent {
            MaterialTheme {
                WorkoutDeleteDialog(
                    onDismiss = { dismissed = true },
                    onConfirm = { confirmed = true },
                )
            }
        }

        compose.onNodeWithTag("workout-delete-cancel").performClick()

        assertFalse(confirmed)
        assertTrue(dismissed)
    }

    @Test
    fun action_delete_requires_confirmation_and_is_single_shot() {
        assertDeleteConfirmOnce(TrainingDeleteTarget.ACTION)
    }

    @Test
    fun set_delete_requires_confirmation_and_is_single_shot() {
        assertDeleteConfirmOnce(TrainingDeleteTarget.SET)
    }

    private fun assertDeleteConfirmOnce(target: TrainingDeleteTarget) {
        var confirmCalls = 0
        compose.setContent {
            MaterialTheme {
                TrainingDeleteDialog(
                    target = target,
                    onDismiss = {},
                    onConfirm = { confirmCalls += 1 },
                )
            }
        }
        compose.onNodeWithTag("training-delete-confirm").performClick()
        compose.onNodeWithTag("training-delete-confirm").assertIsNotEnabled()
        assertEquals(target.name, 1, confirmCalls)
    }

    @Test
    fun action_delete_cancel_makes_zero_write_calls() {
        assertDeleteCancel(TrainingDeleteTarget.ACTION)
    }

    @Test
    fun set_delete_cancel_makes_zero_write_calls() {
        assertDeleteCancel(TrainingDeleteTarget.SET)
    }

    private fun assertDeleteCancel(target: TrainingDeleteTarget) {
        var confirmCalls = 0
        var dismissCalls = 0
        compose.setContent {
            MaterialTheme {
                TrainingDeleteDialog(
                    target = target,
                    onDismiss = { dismissCalls += 1 },
                    onConfirm = { confirmCalls += 1 },
                )
            }
        }
        compose.onNodeWithTag("training-delete-cancel").performClick()
        assertEquals(target.name, 0, confirmCalls)
        assertEquals(target.name, 1, dismissCalls)
    }

    @Test
    fun finished_set_row_has_no_click_action_or_delete_control() {
        var editCalls = 0
        var deleteCalls = 0
        compose.setContent {
            MaterialTheme {
                TrainingSetRow(
                    set = workoutSet(),
                    unit = WeightUnit.KG,
                    editable = false,
                    onEdit = { editCalls += 1 },
                    onDelete = { deleteCalls += 1 },
                )
            }
        }

        compose.onNodeWithTag("training-set-row-41")
            .assert(SemanticsMatcher("has no click action") {
                !it.config.contains(SemanticsActions.OnClick)
            })
        compose.onNodeWithTag("training-set-delete-41").assertDoesNotExist()
        assertEquals(0, editCalls)
        assertEquals(0, deleteCalls)
    }

    @Test
    fun editable_set_row_exposes_edit_and_delete_controls() {
        var editCalls = 0
        var deleteCalls = 0
        compose.setContent {
            MaterialTheme {
                TrainingSetRow(
                    set = workoutSet(),
                    unit = WeightUnit.KG,
                    editable = true,
                    onEdit = { editCalls += 1 },
                    onDelete = { deleteCalls += 1 },
                )
            }
        }

        compose.onNodeWithTag("training-set-row-41").performClick()
        compose.onNodeWithTag("training-set-delete-41").performClick()
        assertEquals(1, editCalls)
        assertEquals(1, deleteCalls)
    }

    @Test
    fun finished_action_controls_hide_add_and_delete_mutations() {
        compose.setContent {
            MaterialTheme {
                ExerciseActionControls(
                    editable = false,
                    onAddSet = { error("finished workout must not add") },
                    onDeleteAction = { error("finished workout must not delete") },
                    onHistory = {},
                )
            }
        }

        compose.onNodeWithTag("training-action-add-set").assertDoesNotExist()
        compose.onNodeWithTag("training-action-delete").assertDoesNotExist()
        compose.onNodeWithText("參數回顧").assertExists()
    }

    @Test
    fun exercise_card_header_exposes_delete_control_when_editable_and_collapsed() {
        var deleteCalls = 0
        compose.setContent {
            MaterialTheme {
                ExerciseCard(
                    exercise = Exercise(
                        id = "bench_press",
                        name = "Bench Press",
                        nameZh = "臥推",
                        family = "Chest",
                        category = null,
                        primaryMuscles = emptyList(),
                        secondaryMuscles = emptyList(),
                        equipment = null,
                        mechanic = null,
                        level = null,
                        force = null,
                        instructions = emptyList(),
                    ),
                    sets = emptyList(),
                    unit = WeightUnit.KG,
                    expanded = false,
                    onToggle = {},
                    editable = true,
                    onAddSet = {},
                    onDeleteAction = { deleteCalls += 1 },
                    onHistory = {},
                    setRows = {},
                )
            }
        }

        compose.onNodeWithTag("action-delete-header").performClick()
        assertEquals(1, deleteCalls)
    }

    @Test
    fun exercise_card_header_hides_delete_control_when_not_editable() {
        compose.setContent {
            MaterialTheme {
                ExerciseCard(
                    exercise = Exercise(
                        id = "bench_press",
                        name = "Bench Press",
                        nameZh = "臥推",
                        family = "Chest",
                        category = null,
                        primaryMuscles = emptyList(),
                        secondaryMuscles = emptyList(),
                        equipment = null,
                        mechanic = null,
                        level = null,
                        force = null,
                        instructions = emptyList(),
                    ),
                    sets = emptyList(),
                    unit = WeightUnit.KG,
                    expanded = false,
                    onToggle = {},
                    editable = false,
                    onAddSet = {},
                    onDeleteAction = { error("non-editable card must not delete") },
                    onHistory = {},
                    setRows = {},
                )
            }
        }

        compose.onNodeWithTag("action-delete-header").assertDoesNotExist()
    }

    @Test
    fun exercise_card_header_exposes_move_controls_when_editable() {
        var upCalls = 0
        var downCalls = 0
        compose.setContent {
            MaterialTheme {
                ExerciseCard(
                    exercise = Exercise(
                        id = "bench_press",
                        name = "Bench Press",
                        nameZh = "臥推",
                        family = "Chest",
                        category = null,
                        primaryMuscles = emptyList(),
                        secondaryMuscles = emptyList(),
                        equipment = null,
                        mechanic = null,
                        level = null,
                        force = null,
                        instructions = emptyList(),
                    ),
                    sets = emptyList(),
                    unit = WeightUnit.KG,
                    expanded = false,
                    onToggle = {},
                    editable = true,
                    onAddSet = {},
                    onDeleteAction = {},
                    onHistory = {},
                    actionId = 101L,
                    onMoveUp = { upCalls += 1 },
                    onMoveDown = { downCalls += 1 },
                    setRows = {},
                )
            }
        }

        compose.onNodeWithTag("action-move-up-101").performClick()
        compose.onNodeWithTag("action-move-down-101").performClick()
        assertEquals(1, upCalls)
        assertEquals(1, downCalls)
    }

    @Test
    fun exercise_card_header_disables_or_hides_move_controls_when_not_editable() {
        compose.setContent {
            MaterialTheme {
                ExerciseCard(
                    exercise = Exercise(
                        id = "bench_press",
                        name = "Bench Press",
                        nameZh = "臥推",
                        family = "Chest",
                        category = null,
                        primaryMuscles = emptyList(),
                        secondaryMuscles = emptyList(),
                        equipment = null,
                        mechanic = null,
                        level = null,
                        force = null,
                        instructions = emptyList(),
                    ),
                    sets = emptyList(),
                    unit = WeightUnit.KG,
                    expanded = false,
                    onToggle = {},
                    editable = false,
                    onAddSet = {},
                    onDeleteAction = {},
                    onHistory = {},
                    actionId = 101L,
                    setRows = {},
                )
            }
        }

        compose.onNodeWithTag("action-move-up-101").assertDoesNotExist()
        compose.onNodeWithTag("action-move-down-101").assertDoesNotExist()
    }

    @Test
    fun only_applied_result_advances_refresh_and_failures_use_generic_feedback() {
        var refreshes = 0
        val feedback = mutableListOf<String>()
        fun consume(result: TrainingMutationResult<Unit>) {
            handleTrainingMutationResult(
                result = result,
                onApplied = { refreshes += 1 },
                onFeedback = { feedback += it },
            )
        }

        consume(TrainingMutationResult.Applied(Unit))
        consume(TrainingMutationResult.NotFound)
        consume(TrainingMutationResult.FinishedWorkout)
        consume(TrainingMutationResult.Failed(IllegalStateException("secret raw failure")))

        assertEquals(1, refreshes)
        assertEquals(3, feedback.size)
        assertTrue(feedback.any { "找不到" in it })
        assertTrue(feedback.any { "已結束" in it })
        assertTrue(feedback.any { "操作失敗" in it })
        assertFalse(feedback.any { "secret raw failure" in it })
    }

    @Test
    fun metadata_form_trims_subject_validates_iso_date_and_offers_six_colors() {
        var saved: WorkoutMetadataUpdate? = null
        compose.setContent {
            MaterialTheme {
                WorkoutMetadataDialog(
                    initialSubject = "舊標題",
                    initialColor = WorkoutColor.YELLOW,
                    initialScheduledDate = "2026-07-15",
                    onDismiss = {},
                    onConfirm = { saved = it },
                )
            }
        }

        WorkoutColor.entries.forEach { color ->
            compose.onNodeWithTag("workout-metadata-color-${color.key}").assertExists()
        }
        compose.onNodeWithTag("workout-metadata-subject").performTextReplacement("  新標題  ")
        compose.onNodeWithTag("workout-metadata-date").performTextReplacement("2026/07/16")
        compose.onNodeWithTag("workout-metadata-confirm").assertIsNotEnabled()
        compose.onNodeWithTag("workout-metadata-date").performTextReplacement("2026-07-16")
        compose.onNodeWithTag("workout-metadata-color-${WorkoutColor.GREEN.key}").performClick()
        compose.onNodeWithTag("workout-metadata-confirm").assertIsEnabled().performClick()

        assertEquals("新標題", saved!!.subject)
        assertEquals(WorkoutColor.GREEN.key, saved!!.colorLabel)
        assertEquals("2026-07-16", saved!!.scheduledDate)
    }

    @Test
    fun metadata_blank_subject_is_rejected() {
        compose.setContent {
            MaterialTheme {
                WorkoutMetadataDialog(
                    initialSubject = "舊標題",
                    initialColor = WorkoutColor.YELLOW,
                    initialScheduledDate = "2026-07-15",
                    onDismiss = {},
                    onConfirm = { error("blank subject must not write") },
                )
            }
        }

        compose.onNodeWithTag("workout-metadata-subject").performTextReplacement("   ")
        compose.onNodeWithTag("workout-metadata-confirm").assertIsNotEnabled()
    }

    @Test
    fun metadata_cancel_makes_zero_write_calls() {
        var writes = 0
        var dismisses = 0
        compose.setContent {
            MaterialTheme {
                WorkoutMetadataDialog(
                    initialSubject = "舊標題",
                    initialColor = WorkoutColor.YELLOW,
                    initialScheduledDate = "2026-07-15",
                    onDismiss = { dismisses += 1 },
                    onConfirm = { writes += 1 },
                )
            }
        }

        compose.onNodeWithTag("workout-metadata-subject").performTextReplacement("新標題")
        compose.onNodeWithTag("workout-metadata-cancel").performClick()
        assertEquals(0, writes)
        assertEquals(1, dismisses)
    }

    @Test
    fun location_rename_trims_unique_value() {
        var renamed: List<String>? = null
        compose.setContent {
            MaterialTheme {
                LocationRenameDialog(
                    locations = listOf("家", "公司"),
                    location = "家",
                    onDismiss = {},
                    onConfirm = { renamed = it },
                )
            }
        }
        compose.onNodeWithTag("location-rename-value").performTextReplacement("  健身房  ")
        compose.onNodeWithTag("location-rename-confirm").performClick()
        assertEquals(listOf("健身房", "公司"), renamed)
    }

    @Test
    fun location_rename_invalid_or_cancel_never_writes() {
        var invalidWrites = 0
        compose.setContent {
            MaterialTheme {
                LocationRenameDialog(
                    locations = listOf("家", "公司"),
                    location = "家",
                    onDismiss = {},
                    onConfirm = { invalidWrites += 1 },
                )
            }
        }
        compose.onNodeWithTag("location-rename-value").performTextReplacement(" 公司 ")
        compose.onNodeWithTag("location-rename-confirm").assertIsNotEnabled()
        compose.onNodeWithTag("location-rename-value").performTextReplacement("   ")
        compose.onNodeWithTag("location-rename-confirm").assertIsNotEnabled()
        compose.onNodeWithTag("location-rename-cancel").performClick()
        assertEquals(0, invalidWrites)
    }

    @Test
    fun preference_reset_confirm_is_single_shot() {
        var resetCalls = 0
        var dismissCalls = 0
        compose.setContent {
            MaterialTheme {
                TrainingPreferencesResetDialog(
                    onDismiss = { dismissCalls += 1 },
                    onConfirm = { resetCalls += 1 },
                )
            }
        }
        compose.onNodeWithTag("training-prefs-reset-confirm").performClick()
        compose.onNodeWithTag("training-prefs-reset-confirm").assertIsNotEnabled()
        compose.onNodeWithText("確認重設").assertExists()
        assertEquals(1, resetCalls)
        assertEquals(0, dismissCalls)
    }

    @Test
    fun preference_reset_cancel_is_zero_write() {
        var resetCalls = 0
        var dismissCalls = 0
        compose.setContent {
            MaterialTheme {
                TrainingPreferencesResetDialog(
                    onDismiss = { dismissCalls += 1 },
                    onConfirm = { resetCalls += 1 },
                )
            }
        }
        compose.onNodeWithTag("training-prefs-reset-cancel").performClick()
        assertEquals(0, resetCalls)
        assertEquals(1, dismissCalls)
    }

    @Test
    fun settings_reset_reloads_defaults_and_notifies_root_unit() {
        val prefs = TrainingPrefs(ApplicationProvider.getApplicationContext())
        runBlocking {
            prefs.resetUserPreferences()
            prefs.setWeightUnit(WeightUnit.LB)
            prefs.setBodyweightKg(81.5)
            prefs.setMet(7.25)
            prefs.setLocations(listOf("自訂場地"))
            prefs.setOnlineFullImages(true)
        }
        val currentUnit = mutableStateOf(WeightUnit.LB)

        try {
            compose.setContent {
                MaterialTheme {
                    SettingsScreen(
                        prefs = prefs,
                        unit = currentUnit.value,
                        onUnit = { currentUnit.value = it },
                    )
                }
            }
            compose.waitUntil(5_000) {
                editableText("training-settings-bodyweight") == "81.5"
            }

            compose.onNodeWithTag("training-prefs-reset").performScrollTo().performClick()
            compose.waitUntil(5_000) {
                compose.onAllNodesWithTag("training-prefs-reset-confirm")
                    .fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("training-prefs-reset-confirm").performClick()
            compose.waitUntil(5_000) { currentUnit.value == WeightUnit.KG }

            assertEquals("", editableText("training-settings-bodyweight"))
            assertEquals("5", editableText("training-settings-met"))
            compose.onNodeWithText("自訂場地").assertDoesNotExist()
            compose.onNodeWithText(Locations.DEFAULTS.first()).assertExists()
            runBlocking {
                assertEquals(WeightUnit.KG, prefs.weightUnit())
                assertEquals(0.0, prefs.bodyweightKg(), 0.0)
                assertEquals(5.0, prefs.met(), 0.0)
                assertEquals(Locations.DEFAULTS, prefs.locations())
                assertFalse(prefs.onlineFullImages())
            }
        } finally {
            runBlocking { prefs.resetUserPreferences() }
        }
    }

    @Test
    fun settings_reset_failure_dismisses_dialog_and_uses_generic_feedback() {
        val prefs = TrainingPrefs(ApplicationProvider.getApplicationContext())
        var unitCalls = 0
        compose.setContent {
            MaterialTheme {
                SettingsScreen(
                    prefs = prefs,
                    unit = WeightUnit.LB,
                    onUnit = { unitCalls += 1 },
                    resetPreferences = { error("secret reset failure") },
                )
            }
        }

        compose.onNodeWithTag("training-prefs-reset").performScrollTo().performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodesWithTag("training-prefs-reset-confirm")
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("training-prefs-reset-confirm").performClick()
        compose.onNodeWithText("重設失敗，請稍後再試。").assertExists()
        compose.onNodeWithText("secret reset failure").assertDoesNotExist()
        compose.onNodeWithTag("training-prefs-reset-confirm").assertDoesNotExist()
        compose.onNodeWithTag("training-prefs-reset").assertExists()
        assertEquals(0, unitCalls)
    }

    private fun workoutSet() = WorkoutSet(
        id = 41L,
        exerciseId = "squat",
        setIndex = 1,
        weightKg = 100.0,
        reps = 5,
        restSeconds = 90,
        fatigue = null,
        completedAt = 1L,
    )

    private fun editableText(tag: String): String = compose.onNodeWithTag(tag)
        .fetchSemanticsNode()
        .config[SemanticsProperties.EditableText]
        .text
}
