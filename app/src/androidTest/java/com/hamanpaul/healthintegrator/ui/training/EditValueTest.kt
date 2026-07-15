package com.hamanpaul.healthintegrator.ui.training

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import com.hamanpaul.healthintegrator.training.model.Fatigue
import com.hamanpaul.healthintegrator.training.model.WeightUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class EditValueTest {
    @get:Rule val composeRule = createComposeRule()

    private data class Saved(
        val reps: Int,
        val weightKg: Double,
        val rest: Int?,
        val fatigue: Fatigue?,
    )

    @Test fun direct_input_and_clear_rest_confirm_typed_values() {
        var saved: Saved? = null
        setEditor(onConfirm = { reps, weight, rest, fatigue -> saved = Saved(reps, weight, rest, fatigue) })

        composeRule.onNodeWithTag(REPS).performTextReplacement("12")
        composeRule.onNodeWithTag(WEIGHT).performTextReplacement("22.5")
        composeRule.onNodeWithTag(REST).performTextReplacement("")
        composeRule.onNodeWithTag(CONFIRM).assertIsEnabled().performClick()

        assertEquals(12, saved!!.reps)
        assertEquals(22.5, saved!!.weightKg, 0.0)
        assertNull(saved!!.rest)
    }

    @Test fun invalid_or_empty_required_draft_shows_error_and_blocks_confirm() {
        setEditor(onConfirm = { _, _, _, _ -> error("confirm must stay blocked") })

        composeRule.onNodeWithTag(REPS).performTextReplacement("")
        composeRule.onNodeWithTag(CONFIRM).assertIsNotEnabled()
        composeRule.onNodeWithText("請輸入非負整數").assertExists()

        composeRule.onNodeWithTag(REPS).performTextReplacement("8")
        composeRule.onNodeWithTag(WEIGHT).performTextReplacement("-1")
        composeRule.onNodeWithTag(CONFIRM).assertIsNotEnabled()
        composeRule.onNodeWithText("請輸入非負小數").assertExists()
    }

    @Test fun literal_zero_rest_is_not_treated_as_null() {
        var saved: Saved? = null
        setEditor(onConfirm = { reps, weight, rest, fatigue -> saved = Saved(reps, weight, rest, fatigue) })

        composeRule.onNodeWithTag(REST).performTextReplacement("0")
        composeRule.onNodeWithTag(CONFIRM).performClick()

        assertEquals(0, saved!!.rest)
    }

    @Test fun lb_input_converts_to_kg_once() {
        var saved: Saved? = null
        setEditor(
            unit = WeightUnit.LB,
            onConfirm = { reps, weight, rest, fatigue -> saved = Saved(reps, weight, rest, fatigue) },
        )

        composeRule.onNodeWithTag(WEIGHT).performTextReplacement("100")
        composeRule.onNodeWithTag(CONFIRM).performClick()

        assertEquals(45.359237, saved!!.weightKg, 0.000001)
    }

    @Test fun plus_minus_update_the_same_text_draft() {
        setEditor(onConfirm = { _, _, _, _ -> })

        composeRule.onNodeWithTag(REPS).performTextReplacement("")
        composeRule.onNodeWithTag(REPS_INCREMENT).performClick()
        composeRule.onNodeWithTag(REPS).assertTextEquals("1")
        composeRule.onNodeWithTag(REST).performTextReplacement("")
        composeRule.onNodeWithTag(REST_INCREMENT).performClick()
        composeRule.onNodeWithTag(REST).assertTextEquals("5")
    }

    @Test fun cancel_never_invokes_confirm() {
        var confirmed = false
        var cancelled = false
        setEditor(
            onConfirm = { _, _, _, _ -> confirmed = true },
            onCancel = { cancelled = true },
        )

        composeRule.onNodeWithTag(REPS).performTextReplacement("99")
        composeRule.onNodeWithTag(CANCEL).performClick()

        assertFalse(confirmed)
        assertTrue(cancelled)
    }

    @Test fun editor_is_scrollable_for_ime_reachability() {
        setEditor(onConfirm = { _, _, _, _ -> })

        composeRule.onNodeWithTag(EDITOR).assert(hasScrollAction())
    }

    @Test fun changing_unit_preserves_reps_and_rest_edits() {
        val unit = mutableStateOf(WeightUnit.KG)
        composeRule.setContent {
            MaterialTheme {
                EditValue(
                    initialReps = 8,
                    initialWeightKg = 20.0,
                    initialRest = 30,
                    initialFatigue = Fatigue.MODERATE,
                    unit = unit.value,
                    onConfirm = { _, _, _, _ -> },
                    onCancel = {},
                )
            }
        }
        composeRule.onNodeWithTag(REPS).performTextReplacement("12")
        composeRule.onNodeWithTag(WEIGHT).performTextReplacement("22")
        composeRule.onNodeWithTag(REST).performTextReplacement("45")

        composeRule.runOnIdle { unit.value = WeightUnit.LB }

        composeRule.onNodeWithTag(REPS).assertTextEquals("12")
        composeRule.onNodeWithTag(WEIGHT).assertTextEquals("48.5")
        composeRule.onNodeWithTag(REST).assertTextEquals("45")
    }

    private fun setEditor(
        unit: WeightUnit = WeightUnit.KG,
        onConfirm: (Int, Double, Int?, Fatigue?) -> Unit,
        onCancel: () -> Unit = {},
    ) {
        composeRule.setContent {
            MaterialTheme {
                EditValue(
                    initialReps = 8,
                    initialWeightKg = 20.0,
                    initialRest = 30,
                    initialFatigue = Fatigue.MODERATE,
                    unit = unit,
                    onConfirm = onConfirm,
                    onCancel = onCancel,
                )
            }
        }
    }

    private companion object {
        const val REPS = "edit-value-reps"
        const val WEIGHT = "edit-value-weight"
        const val REST = "edit-value-rest"
        const val CONFIRM = "edit-value-confirm"
        const val CANCEL = "edit-value-cancel"
        const val REPS_INCREMENT = "edit-value-reps-increment"
        const val REST_INCREMENT = "edit-value-rest-increment"
        const val EDITOR = "edit-value-scroll"
    }
}
