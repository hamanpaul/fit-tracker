package com.hamanpaul.healthintegrator.bodycomp

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class BodyCompReading(
    val capturedAt: Instant,
    val zone: ZoneId,
    val weightKg: Double?,
    val bodyFatPercent: Double?,
    val leanMassKg: Double?,
    val sourceApp: String?,
) {
    val localDate: LocalDate get() = capturedAt.atZone(zone).toLocalDate()

    fun toDropPayload(bmi: Double? = null): DropPayload = DropPayload(
        recordUid = RecordUid.forDate(localDate),
        capturedAt = capturedAt.atZone(zone).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME),
        localDate = localDate.toString(),
        sourceApp = sourceApp,
        weightKg = weightKg,
        bodyFatPercent = bodyFatPercent,
        leanMassKg = leanMassKg,
        bmi = bmi,
    )
}
