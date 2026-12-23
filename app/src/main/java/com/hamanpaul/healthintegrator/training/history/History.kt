package com.hamanpaul.healthintegrator.training.history

import com.hamanpaul.healthintegrator.training.calc.SetSummary
import com.hamanpaul.healthintegrator.training.calc.latest
import com.hamanpaul.healthintegrator.training.model.WeightUnit
import com.hamanpaul.healthintegrator.training.model.WorkoutExercise
import com.hamanpaul.healthintegrator.training.model.WorkoutSet
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class DayHistory(val date: LocalDate, val summary: String)

/** picker「歷史」維度的一列：動作 × 最近使用日 × 該日 MoHot 摘要。 */
data class UsedExercise(val exerciseId: String, val lastUsedDate: LocalDate, val lastSummary: String)

private fun WorkoutSet.date(zone: ZoneId): LocalDate = Instant.ofEpochMilli(completedAt).atZone(zone).toLocalDate()

/** 參數回顧：某動作的歷次 set 依日期分組，新到舊，每日一條摘要。 */
object ExerciseHistoryAgg {
    fun lastSet(sets: List<WorkoutSet>): WorkoutSet? = sets.latest()

    fun byDate(sets: List<WorkoutSet>, unit: WeightUnit, zone: ZoneId): List<DayHistory> =
        sets.groupBy { it.date(zone) }
            .toSortedMap(compareByDescending { it })
            .map { (date, daySets) -> DayHistory(date, SetSummary.line(daySets, unit)) }
}

object ExerciseUsageAgg {
    fun lastSet(sets: List<WorkoutSet>): WorkoutSet? = sets.latest()

    /** 每動作一列（最近使用日 + 該日摘要），新到舊；同時間以 exerciseId 排序。 */
    fun recentFirst(sets: List<WorkoutSet>, unit: WeightUnit, zone: ZoneId): List<UsedExercise> =
        sets.groupBy { it.exerciseId }.values
            .map { it to it.latest()!! }
            .sortedWith(compareByDescending<Pair<List<WorkoutSet>, WorkoutSet>> { it.second.completedAt }
                .thenBy { it.second.exerciseId })
            .map { (exerciseSets, last) ->
                val day = last.date(zone)
                UsedExercise(last.exerciseId, day, SetSummary.line(exerciseSets.filter { it.date(zone) == day }, unit))
            }

    /** 當前 workout 既有 action 卡 → exerciseId → 卡數（picker +N badge seed）。 */
    fun actionCountsByExercise(actions: List<WorkoutExercise>): Map<String, Int> =
        actions.groupingBy { it.exerciseId }.eachCount()

    /** picker「+N」= DB seed + 本地點擊；兩者分開持有，遲到的 seed 不會覆寫點擊。 */
    fun mergedCounts(seed: Map<String, Int>, localAdds: Map<String, Int>): Map<String, Int> =
        (seed.keys + localAdds.keys).associateWith { (seed[it] ?: 0) + (localAdds[it] ?: 0) }
}
