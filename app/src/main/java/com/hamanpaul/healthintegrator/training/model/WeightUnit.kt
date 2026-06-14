package com.hamanpaul.healthintegrator.training.model

import kotlin.math.roundToLong

enum class WeightUnit(val label: String) {
    KG("kg"), LB("lb");

    private val perKg get() = if (this == KG) 1.0 else 2.2046226218

    /** 由 kg 換成本單位的數值。 */
    fun fromKg(kg: Double): Double = kg * perKg

    /** 由本單位數值換回 kg。 */
    fun toKg(value: Double): Double = value / perKg

    /** 顯示用：由 kg 換成本單位並四捨五入到 0.1。 */
    fun displayFromKg(kg: Double): Double = (fromKg(kg) * 10).roundToLong() / 10.0
}
