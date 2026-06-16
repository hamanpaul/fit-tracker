package com.hamanpaul.healthintegrator.training.history

import com.hamanpaul.healthintegrator.training.calc.SetSummary
import com.hamanpaul.healthintegrator.training.model.WeightUnit
import com.hamanpaul.healthintegrator.training.model.WorkoutSet
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class DayHistory(val date: LocalDate, val summary: String)

/** 參數回顧：某動作的歷次 set 依日期分組，新到舊，每日一條 MOHOT 摘要。 */
object ExerciseHistoryAgg {
    fun byDate(sets: List<WorkoutSet>, unit: WeightUnit, zone: ZoneId): List<DayHistory> =
        sets.groupBy { Instant.ofEpochMilli(it.completedAt).atZone(zone).toLocalDate() }
            .toSortedMap(compareByDescending { it })
            .map { (date, daySets) -> DayHistory(date, SetSummary.line(daySets, unit)) }
}
