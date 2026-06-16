package com.hamanpaul.healthintegrator.training.calc

import com.hamanpaul.healthintegrator.training.model.WeightUnit
import com.hamanpaul.healthintegrator.training.model.WorkoutSet

/** MOHOT 動作卡摘要：`N sets/ X~Y kg/ A~B reps/r W~V sec`。 */
object SetSummary {
    fun line(sets: List<WorkoutSet>, unit: WeightUnit): String {
        if (sets.isEmpty()) return "0 sets"
        val weights = sets.map { unit.displayFromKg(it.weightKg) }
        val reps = sets.map { it.reps }
        val rests = sets.mapNotNull { it.restSeconds }
        val sb = StringBuilder("${sets.size} sets")
        sb.append("/ ${rangeD(weights)} ${unit.label}")
        sb.append("/ ${rangeI(reps)} reps")
        if (rests.isNotEmpty()) sb.append("/r ${rangeI(rests)} sec")
        return sb.toString()
    }
    private fun rangeI(v: List<Int>): String {
        val lo = v.min()
        val hi = v.max()
        return if (lo == hi) "$lo" else "$lo ~ $hi"
    }
    private fun rangeD(v: List<Double>): String {
        val lo = v.min()
        val hi = v.max()
        return if (lo == hi) fmt(lo) else "${fmt(lo)} ~ ${fmt(hi)}"
    }
    private fun fmt(d: Double): String =
        if (d == d.toLong().toDouble()) d.toLong().toString() else d.toString()
}
