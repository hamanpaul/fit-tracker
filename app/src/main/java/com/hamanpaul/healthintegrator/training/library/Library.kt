package com.hamanpaul.healthintegrator.training.library

import com.hamanpaul.healthintegrator.training.model.Exercise

/** 動作庫（assets/exercises.json）內容版本，每次改內容就 +1；stored 落後即需 re-seed。 */
object ExerciseLibrary {
    const val VERSION = 2

    fun shouldReseed(current: Int, stored: Int): Boolean = stored < current
}

private val LEGS = setOf("quadriceps", "hamstrings", "glutes", "calves", "adductors", "abductors")

private fun Collection<String>.lowercased(): Set<String> = mapTo(HashSet()) { it.lowercase() }

/** 依 primaryMuscles 將動作歸入 7 大系，依序比對，皆未命中→其他。 */
object FamilyClassifier {
    const val OTHER = "其他"
    private val ORDERED: Map<String, Set<String>> = linkedMapOf(
        "腿" to LEGS,
        "胸" to setOf("chest"),
        "背" to setOf("lats", "middle back", "lower back", "traps", "neck"),
        "肩" to setOf("shoulders"),
        "臂" to setOf("biceps", "triceps", "forearms"),
        "核心" to setOf("abdominals"),
    )
    val ALL: List<String> = ORDERED.keys.toList() + OTHER

    fun classify(primaryMuscles: List<String>): String {
        val muscles = primaryMuscles.lowercased()
        return ORDERED.entries.firstOrNull { (_, family) -> muscles.any(family::contains) }?.key ?: OTHER
    }
}

enum class MovementPattern(val label: String) {
    PUSH("推"), PULL("拉"), LOWER_LIMB("下肢"), CORE("核心"), OTHER("其他");

    companion object {
        val ALL: List<MovementPattern> = entries

        fun classify(exercise: Exercise): MovementPattern {
            val muscles = exercise.primaryMuscles.lowercased()
            return when {
                exercise.force.equals("pull", ignoreCase = true) -> PULL
                exercise.force.equals("push", ignoreCase = true) -> PUSH
                muscles.any(LEGS::contains) -> LOWER_LIMB
                "abdominals" in muscles -> CORE
                else -> OTHER
            }
        }
    }
}

/** 宣告順序即 picker 的分段順序。 */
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

data class ExerciseSection(val kind: ExerciseSectionKind, val exercises: List<Exercise>)

/** 把一個系的動作分段；每個動作只出現在第一個符合的分段。 */
object ExercisePickerCatalog {
    const val RECENT_LIMIT = 5
    private val BY_NAME = compareBy<Exercise>({ it.nameZh }, { it.id })

    fun sectionsForFamily(
        family: String,
        exercises: List<Exercise>,
        recentExerciseIds: List<String>,
        suggestedExerciseIds: List<String>,
    ): List<ExerciseSection> {
        val remaining = exercises.filter { it.family == family }.associateByTo(LinkedHashMap()) { it.id }
        return ExerciseSectionKind.entries.mapNotNull { kind ->
            val picked = when (kind) {
                ExerciseSectionKind.RECENT ->
                    recentExerciseIds.distinct().mapNotNull(remaining::get).take(RECENT_LIMIT)
                ExerciseSectionKind.SUGGESTED -> suggestedExerciseIds.distinct().mapNotNull(remaining::get)
                ExerciseSectionKind.OTHER -> remaining.values.sortedWith(BY_NAME)
                else -> remaining.values.filter { it.equipment == kind.equipment }.sortedWith(BY_NAME)
            }
            picked.forEach { remaining.remove(it.id) }
            if (picked.isEmpty()) null else ExerciseSection(kind, picked)
        }
    }
}
