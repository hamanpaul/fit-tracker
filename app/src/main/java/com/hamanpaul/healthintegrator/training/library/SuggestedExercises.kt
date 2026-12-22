package com.hamanpaul.healthintegrator.training.library

/** 使用者常用動作的 stable ID，依動作實際的 family 分組；核心／其他沒有建議項目。 */
object SuggestedExercises {
    val BY_FAMILY: Map<String, List<String>> = linkedMapOf(
        "腿" to listOf(
            "Barbell_Squat", "Front_Barbell_Squat", "Dumbbell_Lunges", "Split_Squat_with_Dumbbells", "Leg_Press",
            "Leg_Extensions", "Lying_Leg_Curls", "Sumo_Deadlift", "Romanian_Deadlift",
            "Stiff-Legged_Dumbbell_Deadlift",
        ),
        "胸" to listOf(
            "Barbell_Bench_Press_-_Medium_Grip", "Barbell_Incline_Bench_Press_-_Medium_Grip",
            "One_Arm_Dumbbell_Bench_Press", "Dumbbell_Bench_Press", "Pushups", "Butterfly", "Cable_Crossover",
        ),
        "背" to listOf(
            "Barbell_Deadlift", "Bent_Over_Barbell_Row", "Reverse_Grip_Bent-Over_Rows", "One-Arm_Dumbbell_Row",
            "Pullups", "Wide-Grip_Lat_Pulldown",
        ),
        "肩" to listOf(
            "Barbell_Shoulder_Press", "Seated_Barbell_Military_Press", "Dumbbell_Shoulder_Press",
            "Seated_Dumbbell_Press", "Dumbbell_One-Arm_Shoulder_Press", "Side_Lateral_Raise", "Reverse_Machine_Flyes",
            "Cable_Rear_Delt_Fly", "Face_Pull",
        ),
        "臂" to listOf(
            "Barbell_Curl", "Dumbbell_Bicep_Curl", "Lying_Dumbbell_Tricep_Extension",
            "Standing_One-Arm_Dumbbell_Triceps_Extension", "Standing_Biceps_Cable_Curl", "Triceps_Pushdown",
            "Preacher_Curl",
        ),
        "核心" to emptyList(),
        "其他" to emptyList(),
    )
}
