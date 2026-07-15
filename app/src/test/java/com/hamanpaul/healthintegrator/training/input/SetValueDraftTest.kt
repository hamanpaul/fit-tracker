package com.hamanpaul.healthintegrator.training.input

import com.hamanpaul.healthintegrator.training.model.WeightUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SetValueDraftTest {
    @Test fun initial_values_use_display_unit_and_preserve_null_rest() {
        val draft = SetValueDraft.fromInitial(
            initialReps = 8,
            initialWeightKg = 72.5,
            initialRest = null,
            unit = WeightUnit.LB,
        )

        assertEquals("8", draft.repsText)
        assertEquals("159.8", draft.weightText)
        assertEquals("", draft.restText)
        assertTrue(draft.isValid)
    }

    @Test fun confirmed_parses_non_negative_values() {
        val confirmed = SetValueDraft("12", ".5", "0").confirmed(WeightUnit.KG)!!

        assertEquals(12, confirmed.reps)
        assertEquals(0.5, confirmed.weightKg, 0.0)
        assertEquals(0, confirmed.restSeconds)
    }

    @Test fun empty_rest_is_null_but_literal_zero_stays_zero() {
        val empty = SetValueDraft("10", "20", "").confirmed(WeightUnit.KG)!!
        val zero = SetValueDraft("10", "20", "0").confirmed(WeightUnit.KG)!!

        assertNull(empty.restSeconds)
        assertEquals(0, zero.restSeconds)
    }

    @Test fun empty_required_fields_are_invalid() {
        assertFalse(SetValueDraft("", "20", "30").isValid)
        assertFalse(SetValueDraft("10", "", "30").isValid)
    }

    @Test fun reps_and_rest_reject_negative_decimal_text_and_overflow() {
        listOf("-1", "1.5", "abc", "2147483648").forEach { bad ->
            assertFalse("reps should reject $bad", SetValueDraft(bad, "20", "30").isValid)
            assertFalse("rest should reject $bad", SetValueDraft("10", "20", bad).isValid)
        }
    }

    @Test fun weight_rejects_negative_non_decimal_and_non_finite_text() {
        listOf("-0.1", ".", "1.2.3", "NaN", "Infinity", "abc").forEach { bad ->
            val draft = SetValueDraft("10", bad, "30")
            assertTrue("weight should report error for $bad", draft.weightError)
            assertNull(draft.confirmed(WeightUnit.KG))
        }
    }

    @Test fun trailing_decimal_is_a_valid_finite_weight() {
        val confirmed = SetValueDraft("10", "20.", "30").confirmed(WeightUnit.KG)!!
        assertEquals(20.0, confirmed.weightKg, 0.0)
    }

    @Test fun steppers_share_the_text_draft_and_clamp_at_zero() {
        var draft = SetValueDraft("1", "1.5", "5")
        draft = draft.stepReps(-1).stepWeight(-1.0).stepRest(-5)

        assertEquals("0", draft.repsText)
        assertEquals("0.5", draft.weightText)
        assertEquals("0", draft.restText)
        assertEquals("0", draft.stepReps(-1).repsText)
        assertEquals("0", draft.stepWeight(-1.0).weightText)
        assertEquals("0", draft.stepRest(-5).restText)
    }

    @Test fun steppers_recover_empty_or_invalid_drafts_without_crashing() {
        assertEquals("1", SetValueDraft("", "20", "30").stepReps(1).repsText)
        assertEquals("1", SetValueDraft("bad", "20", "30").stepReps(1).repsText)
        assertEquals("1", SetValueDraft("10", "bad", "30").stepWeight(1.0).weightText)
        assertEquals("5", SetValueDraft("10", "20", "").stepRest(5).restText)
    }

    @Test fun lb_input_is_converted_to_kg_exactly_at_confirm_boundary() {
        val confirmed = SetValueDraft("8", "100", "90").confirmed(WeightUnit.LB)!!

        assertEquals(45.359237, confirmed.weightKg, 0.000001)
    }

    @Test fun changing_display_unit_only_reexpresses_a_valid_weight() {
        val draft = SetValueDraft("12", "22", "45")
            .reexpressWeight(from = WeightUnit.KG, to = WeightUnit.LB)

        assertEquals("12", draft.repsText)
        assertEquals("48.5", draft.weightText)
        assertEquals("45", draft.restText)
    }

    @Test fun changing_display_unit_preserves_an_invalid_weight_draft() {
        val draft = SetValueDraft("12", ".", "45")
            .reexpressWeight(from = WeightUnit.KG, to = WeightUnit.LB)

        assertEquals(SetValueDraft("12", ".", "45"), draft)
    }
}
