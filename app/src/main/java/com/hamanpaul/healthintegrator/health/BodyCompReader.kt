package com.hamanpaul.healthintegrator.health

import com.hamanpaul.healthintegrator.bodycomp.BodyCompReading

interface BodyCompReader {
    suspend fun latest(): BodyCompReading?
}
