package com.hamanpaul.healthintegrator.training.calc

import com.hamanpaul.healthintegrator.training.model.Fatigue
import com.hamanpaul.healthintegrator.training.model.WorkoutSet

data class SetDraft(
    val reps: Int,
    val weightKg: Double,
    val restSeconds: Int?,
    val fatigue: Fatigue?,
)

/**
 * 新組預設：
 * - 本卡（existing）已有組 → carry 本卡 setIndex 最大的一組（carry-previous，行為不變）。
 * - 本卡為空但 fallback 有組（由呼叫端組裝：同 workout 同動作前卡 → 跨 workout 歷史）
 *   → carry fallback 中 completedAt 最大的一組（tie-break：setIndex 較大者）。
 * - 兩者皆空 → 固定預設 10 reps / 0 kg / 30 sec / WARM_UP。
 */
object NewSetDefaults {
    fun forNextSet(existing: List<WorkoutSet>): SetDraft = forNextSet(existing, emptyList())

    fun forNextSet(existing: List<WorkoutSet>, fallback: List<WorkoutSet>): SetDraft {
        val last = existing.maxWithOrNull(compareBy({ it.completedAt }, { it.setIndex }))
            ?: fallback.maxWithOrNull(compareBy({ it.completedAt }, { it.setIndex }))
        return if (last == null) {
            SetDraft(reps = 10, weightKg = 0.0, restSeconds = 30, fatigue = Fatigue.WARM_UP)
        } else {
            SetDraft(last.reps, last.weightKg, last.restSeconds, last.fatigue)
        }
    }
}
