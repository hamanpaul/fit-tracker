package com.hamanpaul.healthintegrator.training.input

import com.hamanpaul.healthintegrator.training.model.WeightUnit
import java.math.BigDecimal

data class ConfirmedSetValue(
    val reps: Int,
    val weightKg: Double,
    val restSeconds: Int?,
)

/** String-backed per-set input state so transient user drafts never require eager parsing. */
data class SetValueDraft(
    val repsText: String,
    val weightText: String,
    val restText: String,
) {
    private val parsedReps: Int? get() = parseNonNegativeInt(repsText)
    private val parsedWeight: Double? get() = parseNonNegativeDecimal(weightText)
    private val parsedRest: Int? get() = parseNonNegativeInt(restText)

    val repsError: Boolean get() = parsedReps == null
    val weightError: Boolean get() = parsedWeight == null
    val restError: Boolean get() = restText.isNotEmpty() && parsedRest == null
    val isValid: Boolean get() = !repsError && !weightError && !restError

    fun confirmed(unit: WeightUnit): ConfirmedSetValue? {
        val reps = parsedReps ?: return null
        val displayWeight = parsedWeight ?: return null
        val rest = if (restText.isEmpty()) null else parsedRest ?: return null
        return ConfirmedSetValue(
            reps = reps,
            weightKg = unit.toKg(displayWeight),
            restSeconds = rest,
        )
    }

    fun stepReps(delta: Int): SetValueDraft =
        copy(repsText = stepInt(repsText, delta).toString())

    fun stepWeight(delta: Double): SetValueDraft {
        val base = parsedWeight ?: 0.0
        val stepped = (base + delta).coerceAtLeast(0.0).let { if (it.isFinite()) it else base }
        return copy(weightText = formatDecimal(stepped))
    }

    fun stepRest(delta: Int): SetValueDraft =
        copy(restText = stepInt(restText, delta).toString())

    /** Re-express a valid display weight without resetting unrelated or invalid draft text. */
    fun reexpressWeight(from: WeightUnit, to: WeightUnit): SetValueDraft {
        if (from == to) return this
        val displayWeight = parsedWeight ?: return this
        return copy(weightText = formatDecimal(to.displayFromKg(from.toKg(displayWeight))))
    }

    companion object {
        private val DECIMAL = Regex("(?:\\d+(?:\\.\\d*)?|\\.\\d+)")

        fun fromInitial(
            initialReps: Int,
            initialWeightKg: Double,
            initialRest: Int?,
            unit: WeightUnit,
        ): SetValueDraft = SetValueDraft(
            repsText = initialReps.toString(),
            weightText = formatDecimal(unit.displayFromKg(initialWeightKg)),
            restText = initialRest?.toString().orEmpty(),
        )

        private fun parseNonNegativeInt(text: String): Int? =
            text.takeIf { it.isNotEmpty() && it.all(Char::isDigit) }?.toIntOrNull()

        private fun parseNonNegativeDecimal(text: String): Double? =
            text.takeIf(DECIMAL::matches)
                ?.toDoubleOrNull()
                ?.takeIf { it >= 0.0 && it.isFinite() }

        private fun stepInt(text: String, delta: Int): Int {
            val base = parseNonNegativeInt(text) ?: 0
            return (base.toLong() + delta).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
        }

        private fun formatDecimal(value: Double): String =
            if (value.isFinite()) BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()
            else value.toString()
    }
}
