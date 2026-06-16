package com.hamanpaul.healthintegrator.training.library

/** 依 primaryMuscles 將動作歸入 7 大系。有序：腿→胸→背→肩→臂→核心，皆未命中→其他。 */
object FamilyClassifier {
    const val OTHER = "其他"
    val ALL = listOf("腿", "胸", "背", "肩", "臂", "核心", OTHER)

    private val ORDERED: List<Pair<String, Set<String>>> = listOf(
        "腿" to setOf("quadriceps", "hamstrings", "glutes", "calves", "adductors", "abductors"),
        "胸" to setOf("chest"),
        "背" to setOf("lats", "middle back", "lower back", "traps", "neck"),
        "肩" to setOf("shoulders"),
        "臂" to setOf("biceps", "triceps", "forearms"),
        "核心" to setOf("abdominals"),
    )

    fun classify(primaryMuscles: List<String>): String {
        val muscles = primaryMuscles.map { it.lowercase() }.toSet()
        for ((family, set) in ORDERED) if (muscles.any { it in set }) return family
        return OTHER
    }
}
