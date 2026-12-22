package com.hamanpaul.healthintegrator.training.input

import com.hamanpaul.healthintegrator.training.model.WeightUnit
import java.math.BigDecimal

data class ConfirmedSetValue(val reps: Int, val weightKg: Double, val restSeconds: Int?)

/** 編輯中的文字草稿；輸入到一半的無效內容只標示錯誤，不會寫入。休息可留空（null），與 0 秒不同。 */
data class SetValueDraft(val repsText: String, val weightText: String, val restText: String) {
    private val reps: Int? get() = parseInt(repsText)
    private val weight: Double? get() = parseDecimal(weightText)
    private val rest: Int? get() = parseInt(restText)

    val repsError: Boolean get() = reps == null
    val weightError: Boolean get() = weight == null
    val restError: Boolean get() = restText.isNotEmpty() && rest == null
    val isValid: Boolean get() = !repsError && !weightError && !restError

    fun confirmed(unit: WeightUnit): ConfirmedSetValue? =
        if (isValid) ConfirmedSetValue(reps!!, unit.toKg(weight!!), rest) else null

    fun stepReps(delta: Int): SetValueDraft = copy(repsText = stepInt(reps, delta))
    fun stepRest(delta: Int): SetValueDraft = copy(restText = stepInt(rest, delta))

    fun stepWeight(delta: Double): SetValueDraft {
        val base = weight ?: 0.0
        return copy(weightText = format((base + delta).coerceAtLeast(0.0).takeIf { it.isFinite() } ?: base))
    }

    /** 換單位時只換算有效的重量，其餘草稿原樣保留。 */
    fun reexpressWeight(from: WeightUnit, to: WeightUnit): SetValueDraft {
        val shown = weight
        return if (from == to || shown == null) this else copy(weightText = format(to.displayFromKg(from.toKg(shown))))
    }

    companion object {
        private val DECIMAL = Regex("""\d+(\.\d*)?|\.\d+""")

        fun fromInitial(initialReps: Int, initialWeightKg: Double, initialRest: Int?, unit: WeightUnit) = SetValueDraft(
            initialReps.toString(), format(unit.displayFromKg(initialWeightKg)), initialRest?.toString().orEmpty(),
        )

        private fun parseInt(text: String): Int? = text.takeIf { it.all(Char::isDigit) }?.toIntOrNull()

        private fun parseDecimal(text: String): Double? =
            text.takeIf(DECIMAL::matches)?.toDoubleOrNull()?.takeIf { it.isFinite() }

        private fun stepInt(value: Int?, delta: Int): String =
            ((value ?: 0).toLong() + delta).coerceIn(0L, Int.MAX_VALUE.toLong()).toString()

        private fun format(value: Double): String = BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()
    }
}
