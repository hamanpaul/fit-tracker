package com.hamanpaul.healthintegrator.training.calc

import com.hamanpaul.healthintegrator.training.model.Fatigue
import com.hamanpaul.healthintegrator.training.model.WorkoutSet

data class SetDraft(
    val reps: Int,
    val weightKg: Double,
    val restSeconds: Int?,
    val fatigue: Fatigue?,
)

/** 新組預設：首組固定 10/0/30/WARMUP；之後沿用前一組（carry-previous）。 */
object NewSetDefaults {
    fun forNextSet(existing: List<WorkoutSet>): SetDraft {
        val last = existing.maxByOrNull { it.setIndex }
        return if (last == null) {
            SetDraft(reps = 10, weightKg = 0.0, restSeconds = 30, fatigue = Fatigue.WARM_UP)
        } else {
            SetDraft(last.reps, last.weightKg, last.restSeconds, last.fatigue)
        }
    }
}
