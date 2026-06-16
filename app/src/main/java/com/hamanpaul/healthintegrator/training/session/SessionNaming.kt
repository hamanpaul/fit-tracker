package com.hamanpaul.healthintegrator.training.session

/** session 名 = {地點}-{部位串接}-{日期}；無部位則略過中段。 */
object SessionNaming {
    fun compose(location: String, parts: List<String>, date: String): String =
        if (parts.isEmpty()) "$location-$date"
        else "$location-${parts.joinToString("")}-$date"
}
