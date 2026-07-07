package com.hamanpaul.healthintegrator.training.history

import com.hamanpaul.healthintegrator.training.calc.SetSummary
import com.hamanpaul.healthintegrator.training.model.WeightUnit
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
    /**
     * 已完課 sets → 每動作一列（最近使用日 + 該日 SetSummary.line 摘要），新到舊。
     * 排序：max completedAt DESC，tie-break exerciseId ASC（決定性）。
     */
    fun recentFirst(sets: List<WorkoutSet>, unit: WeightUnit, zone: ZoneId): List<UsedExercise> =
        sets.groupBy { it.exerciseId }
            .map { (exerciseId, exSets) ->
                val lastAt = exSets.maxOf { it.completedAt }
                val lastDate = toDate(lastAt, zone)
                val lastDaySets = exSets.filter { toDate(it.completedAt, zone) == lastDate }
                Entry(UsedExercise(exerciseId, lastDate, SetSummary.line(lastDaySets, unit)), lastAt)
            }
            .sortedWith(compareByDescending<Entry> { it.lastAt }.thenBy { it.used.exerciseId })
            .map { it.used }

    private data class Entry(val used: UsedExercise, val lastAt: Long)

    private fun toDate(epochMilli: Long, zone: ZoneId): LocalDate =
        Instant.ofEpochMilli(epochMilli).atZone(zone).toLocalDate()
}
