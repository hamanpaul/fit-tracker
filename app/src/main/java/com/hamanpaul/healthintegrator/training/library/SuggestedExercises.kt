package com.hamanpaul.healthintegrator.training.library

/**
 * 使用者常用動作的 stable IDs。
 *
 * 來源：docs/superpowers/specs/2026-06-15-m3-garmin-correction-design.md §6。
 * M3 的概念清單依 bundled asset 實際 primaryMuscles 歸入 runtime family；核心／其他在來源中無項目。
 */
object SuggestedExercises {
    val BY_FAMILY: Map<String, List<String>> = linkedMapOf(
        "腿" to listOf(
            "Barbell_Squat",
            "Front_Barbell_Squat",
            "Dumbbell_Lunges",
            "Split_Squat_with_Dumbbells",
            "Leg_Press",
            "Leg_Extensions",
            "Lying_Leg_Curls",
            "Sumo_Deadlift",
            "Romanian_Deadlift",
            "Stiff-Legged_Dumbbell_Deadlift",
        ),
        "胸" to listOf(
            "Barbell_Bench_Press_-_Medium_Grip",
            "Barbell_Incline_Bench_Press_-_Medium_Grip",
            "One_Arm_Dumbbell_Bench_Press",
            "Dumbbell_Bench_Press",
            "Pushups",
            "Butterfly",
            "Cable_Crossover",
        ),
        "背" to listOf(
            "Barbell_Deadlift",
            "Bent_Over_Barbell_Row",
            "Reverse_Grip_Bent-Over_Rows",
            "One-Arm_Dumbbell_Row",
            "Pullups",
            "Wide-Grip_Lat_Pulldown",
        ),
        "肩" to listOf(
            "Barbell_Shoulder_Press",
            "Seated_Barbell_Military_Press",
            "Dumbbell_Shoulder_Press",
            "Seated_Dumbbell_Press",
            "Dumbbell_One-Arm_Shoulder_Press",
            "Side_Lateral_Raise",
            "Reverse_Machine_Flyes",
            "Cable_Rear_Delt_Fly",
            "Face_Pull",
        ),
        "臂" to listOf(
            "Barbell_Curl",
            "Dumbbell_Bicep_Curl",
            "Lying_Dumbbell_Tricep_Extension",
            "Standing_One-Arm_Dumbbell_Triceps_Extension",
            "Standing_Biceps_Cable_Curl",
            "Triceps_Pushdown",
            "Preacher_Curl",
        ),
        "核心" to emptyList(),
        "其他" to emptyList(),
    )
}
