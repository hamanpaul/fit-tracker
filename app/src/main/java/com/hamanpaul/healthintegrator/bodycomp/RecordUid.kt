package com.hamanpaul.healthintegrator.bodycomp

import java.time.LocalDate

object RecordUid {
    fun forDate(localDate: LocalDate): String = "bodycomp-$localDate"
}
