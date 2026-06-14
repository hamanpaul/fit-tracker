package com.hamanpaul.healthintegrator.training.calc

object OneRepMax {
    /** Epley：1RM = w × (1 + reps/30)；reps==1 回 w（實際單次即 1RM）；reps<=0 回 0。 */
    fun epley(weightKg: Double, reps: Int): Double = when {
        reps <= 0 -> 0.0
        reps == 1 -> weightKg
        else -> weightKg * (1 + reps / 30.0)
    }
}
