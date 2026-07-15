package com.hamanpaul.healthintegrator.training.library

import com.hamanpaul.healthintegrator.training.model.Exercise

enum class ExerciseSectionKind(val label: String, val equipment: String? = null) {
    RECENT("最近練的"),
    SUGGESTED("建議動作"),
    BARBELL("槓鈴", "barbell"),
    DUMBBELL("啞鈴", "dumbbell"),
    CABLE("Cable", "cable"),
    MACHINE("器械", "machine"),
    BODY_ONLY("徒手", "body only"),
    OTHER("其他"),
}

data class ExerciseSection(
    val kind: ExerciseSectionKind,
    val exercises: List<Exercise>,
)

/** ExercisePicker family 模式的 pure ordered partition。 */
object ExercisePickerCatalog {
    const val RECENT_LIMIT = 5

    fun sectionsForFamily(
        family: String,
        exercises: List<Exercise>,
        recentExerciseIds: List<String>,
        suggestedExerciseIds: List<String>,
    ): List<ExerciseSection> {
        val remaining = exercises.filter { it.family == family }.associateBy { it.id }.toMutableMap()
        val sections = mutableListOf<ExerciseSection>()

        fun takeIds(kind: ExerciseSectionKind, ids: List<String>, limit: Int? = null) {
            val picked = ids.asSequence()
                .distinct()
                .mapNotNull { remaining[it] }
                .let { sequence -> if (limit == null) sequence else sequence.take(limit) }
                .toList()
            picked.forEach { remaining.remove(it.id) }
            if (picked.isNotEmpty()) sections += ExerciseSection(kind, picked)
        }

        fun takeEquipment(kind: ExerciseSectionKind) {
            val picked = remaining.values
                .filter { it.equipment == kind.equipment }
                .sortedWith(compareBy<Exercise>({ it.nameZh }, { it.id }))
            picked.forEach { remaining.remove(it.id) }
            if (picked.isNotEmpty()) sections += ExerciseSection(kind, picked)
        }

        takeIds(ExerciseSectionKind.RECENT, recentExerciseIds, RECENT_LIMIT)
        takeIds(ExerciseSectionKind.SUGGESTED, suggestedExerciseIds)
        listOf(
            ExerciseSectionKind.BARBELL,
            ExerciseSectionKind.DUMBBELL,
            ExerciseSectionKind.CABLE,
            ExerciseSectionKind.MACHINE,
            ExerciseSectionKind.BODY_ONLY,
        ).forEach(::takeEquipment)

        val other = remaining.values.sortedWith(compareBy<Exercise>({ it.nameZh }, { it.id }))
        if (other.isNotEmpty()) sections += ExerciseSection(ExerciseSectionKind.OTHER, other)

        val inputIds = exercises.filter { it.family == family }.map { it.id }.toSet()
        val outputIds = sections.flatMap { it.exercises }.map { it.id }
        check(outputIds.toSet() == inputIds && outputIds.distinct().size == outputIds.size) {
            "family catalog 必須完整且無重複：$family"
        }
        return sections
    }
}
