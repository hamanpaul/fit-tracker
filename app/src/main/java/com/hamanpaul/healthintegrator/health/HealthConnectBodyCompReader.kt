package com.hamanpaul.healthintegrator.health

import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.LeanBodyMassRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.hamanpaul.healthintegrator.bodycomp.BodyCompReading
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

class HealthConnectBodyCompReader(
    private val client: HealthConnectClient,
    private val zone: ZoneId,
    private val lookback: Duration = Duration.ofDays(7),
) : BodyCompReader {

    override suspend fun latest(): BodyCompReading? {
        val now = Instant.now()
        val range = TimeRangeFilter.between(now.minus(lookback), now)

        val weight = client.readRecords(ReadRecordsRequest(WeightRecord::class, range))
            .records.maxByOrNull { it.time }
        val fat = client.readRecords(ReadRecordsRequest(BodyFatRecord::class, range))
            .records.maxByOrNull { it.time }
        val lean = client.readRecords(ReadRecordsRequest(LeanBodyMassRecord::class, range))
            .records.maxByOrNull { it.time }

        if (weight == null && fat == null) return null
        // capturedAt = weight/fat 兩者較新的時間（lean 不計）。注意：weight 與 fat 若來自不同次量測，
        // 可能把較舊的 fat 以較新日期送出（符合 spec「各取最新」；裝置體脂計通常一次寫入兩者）。I4
        val capturedAt = listOfNotNull(weight?.time, fat?.time).max()

        return BodyCompReading(
            capturedAt = capturedAt,
            zone = zone,
            weightKg = weight?.weight?.inKilograms,
            bodyFatPercent = fat?.percentage?.value,
            leanMassKg = lean?.mass?.inKilograms,
            sourceApp = weight?.metadata?.dataOrigin?.packageName
                ?: fat?.metadata?.dataOrigin?.packageName,
        )
    }
}
