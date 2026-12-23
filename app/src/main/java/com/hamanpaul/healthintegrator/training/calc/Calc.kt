package com.hamanpaul.healthintegrator.training.calc

import com.hamanpaul.healthintegrator.training.model.Fatigue
import com.hamanpaul.healthintegrator.training.model.WeightUnit
import com.hamanpaul.healthintegrator.training.model.WorkoutSet
import com.hamanpaul.healthintegrator.training.model.formatNumber

/** 最後完成的一組：completedAt 最大，同時間取 setIndex 較大者。 */
fun List<WorkoutSet>.latest(): WorkoutSet? = maxWithOrNull(compareBy({ it.completedAt }, { it.setIndex }))

data class SetDraft(val reps: Int, val weightKg: Double, val restSeconds: Int?, val fatigue: Fatigue?)

/** 新組預設：沿用本卡最後一組 → fallback（同 workout 同動作卡或歷史）最後一組 → 固定預設。 */
object NewSetDefaults {
    fun forNextSet(existing: List<WorkoutSet>, fallback: List<WorkoutSet> = emptyList()): SetDraft =
        (existing.latest() ?: fallback.latest())
            ?.let { SetDraft(it.reps, it.weightKg, it.restSeconds, it.fatigue) }
            ?: SetDraft(reps = 10, weightKg = 0.0, restSeconds = 30, fatigue = Fatigue.WARM_UP)
}

object OneRepMax {
    /** Epley：1RM = w × (1 + reps/30)；reps==1 回 w；reps<=0 回 0。 */
    fun epley(weightKg: Double, reps: Int): Double =
        if (reps <= 0) 0.0 else if (reps == 1) weightKg else weightKg * (1 + reps / 30.0)
}

data class PersonalRecord(val maxWeightKg: Double, val maxOneRmKg: Double)

fun personalRecordFromSets(sets: List<WorkoutSet>): PersonalRecord = PersonalRecord(
    maxWeightKg = sets.maxOfOrNull { it.weightKg } ?: 0.0,
    maxOneRmKg = sets.maxOfOrNull { OneRepMax.epley(it.weightKg, it.reps) } ?: 0.0,
)

object Tonnage {
    fun session(sets: List<WorkoutSet>): Double = sets.sumOf { it.weightKg * it.reps }
}

/** MOHOT 動作卡摘要：`N sets/ X~Y kg/ A~B reps/r W~V sec`。 */
object SetSummary {
    fun line(sets: List<WorkoutSet>, unit: WeightUnit): String {
        if (sets.isEmpty()) return "0 sets"
        val rests = sets.mapNotNull { it.restSeconds }
        return "${sets.size} sets" +
            "/ ${range(sets.map { unit.displayFromKg(it.weightKg) }, ::formatNumber)} ${unit.label}" +
            "/ ${range(sets.map { it.reps })} reps" +
            if (rests.isEmpty()) "" else "/r ${range(rests)} sec"
    }

    private fun <T : Comparable<T>> range(values: List<T>, format: (T) -> String = { it.toString() }): String {
        val lo = values.min()
        val hi = values.max()
        return if (lo == hi) format(lo) else "${format(lo)} ~ ${format(hi)}"
    }
}
