package com.hamanpaul.healthintegrator.training.history

import com.hamanpaul.healthintegrator.training.calc.SetSummary
import com.hamanpaul.healthintegrator.training.model.WeightUnit
import com.hamanpaul.healthintegrator.training.model.WorkoutExercise
import com.hamanpaul.healthintegrator.training.model.WorkoutSet
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** picker「歷史」維度的一列：動作 × 最近使用日 × 該日 MoHot 摘要。 */
data class UsedExercise(
    val exerciseId: String,
    val lastUsedDate: LocalDate,
    val lastSummary: String,
)

object ExerciseUsageAgg {
    /** 取得同動作最後一組（completedAt / setIndex 最大者）。 */
    fun lastSet(sets: List<WorkoutSet>): WorkoutSet? =
        sets.maxWithOrNull(compareBy({ it.completedAt }, { it.setIndex }))

    /**
     * 已完課 sets → 每動作一列（最近使用日 + 該日 SetSummary.line 摘要），新到舊。
     * 排序：lastSet completedAt DESC，tie-break exerciseId ASC（決定性）。
     */
    fun recentFirst(sets: List<WorkoutSet>, unit: WeightUnit, zone: ZoneId): List<UsedExercise> =
        sets.groupBy { it.exerciseId }
            .mapNotNull { (exerciseId, exSets) ->
                val last = lastSet(exSets) ?: return@mapNotNull null
                val lastDate = toDate(last.completedAt, zone)
                val lastDaySets = exSets.filter { toDate(it.completedAt, zone) == lastDate }
                Entry(UsedExercise(exerciseId, lastDate, SetSummary.line(lastDaySets, unit)), last.completedAt)
            }
            .sortedWith(compareByDescending<Entry> { it.lastAt }.thenBy { it.used.exerciseId })
            .map { it.used }

    /** 當前 workout 既有 action 卡 → exerciseId → 卡數（picker +N badge seed）。 */
    fun actionCountsByExercise(actions: List<WorkoutExercise>): Map<String, Int> =
        actions.groupingBy { it.exerciseId }.eachCount()

    private data class Entry(val used: UsedExercise, val lastAt: Long)

    private fun toDate(epochMilli: Long, zone: ZoneId): LocalDate =
        Instant.ofEpochMilli(epochMilli).atZone(zone).toLocalDate()

    /**
     * picker「+N」顯示值：DB seed 與本地尚未回讀的點擊增量分開持有、顯示相加。
     * 遲到的 seed 只會更新 seed 側，結構上不可能覆寫使用者的本地點擊（adversarial review 修正）。
     */
    fun mergedCounts(seed: Map<String, Int>, localAdds: Map<String, Int>): Map<String, Int> =
        (seed.keys + localAdds.keys).associateWith { (seed[it] ?: 0) + (localAdds[it] ?: 0) }
}
