package com.hamanpaul.healthintegrator.training.model

import com.hamanpaul.healthintegrator.data.db.ExerciseEntity
import com.hamanpaul.healthintegrator.data.db.WorkoutEntity
import kotlin.math.roundToLong

typealias Exercise = ExerciseEntity
typealias Workout = WorkoutEntity

/** 動作庫查不到時，以 id 充當名稱。 */
fun unknownExercise(id: String) =
    Exercise(id, id, id, "", null, emptyList(), emptyList(), null, null, null, null, emptyList())

val Workout.title: String get() = listOf(subject, name).firstOrNull { !it.isNullOrBlank() } ?: "(未命名)"

/** 訓練中的一張動作卡。 */
data class WorkoutExercise(
    val id: Long = 0L, val workoutId: Long, val exerciseId: String, val actionIndex: Int,
    val sets: List<WorkoutSet> = emptyList(),
)

data class WorkoutSet(
    val exerciseId: String, val setIndex: Int, val weightKg: Double, val reps: Int, val restSeconds: Int? = null,
    val fatigue: Fatigue? = null, val completedAt: Long = 0L, val id: Long = 0L,
)

/** MoHot RPE 強度量表（6 段）。rir 為粗略對應。 */
enum class Fatigue(val label: String, val rir: Int) {
    WARM_UP("Warm-Up", 5),
    EASY("1–3 Easy", 4),
    MODERATE("4–6 Moderate", 3),
    HARD("7–8 Hard", 2),
    VERY_HARD("9 Very Hard", 1),
    MAXIMAL("10 Maximal", 0),
}

enum class WeightUnit(val label: String, private val perKg: Double) {
    KG("kg", 1.0), LB("lb", 2.2046226218);

    fun fromKg(kg: Double): Double = kg * perKg
    fun toKg(value: Double): Double = value / perKg

    /** 顯示用：由 kg 換成本單位並四捨五入到 0.1。 */
    fun displayFromKg(kg: Double): Double = (fromKg(kg) * 10).roundToLong() / 10.0
}

enum class WorkoutColor(argb: Long) {
    RED(0xFFE53935), ORANGE(0xFFF57C00), AMBER(0xFFFFB300), YELLOW(0xFFFDD835), GREEN(0xFF4CAF50),
    TEAL(0xFF009688), BLUE(0xFF1E88E5), INDIGO(0xFF3F51B5), PURPLE(0xFF8E24AA), PINK(0xFFEC407A);

    val key: String get() = name
    val argb: Int = argb.toInt()

    companion object {
        val DEFAULT = YELLOW
        fun fromKey(key: String?): WorkoutColor = entries.firstOrNull { it.key == key } ?: DEFAULT
    }
}

/** 整數值不帶小數點：60.0 → "60"、62.5 → "62.5"。 */
fun formatNumber(d: Double): String = if (d == d.toLong().toDouble()) d.toLong().toString() else d.toString()
