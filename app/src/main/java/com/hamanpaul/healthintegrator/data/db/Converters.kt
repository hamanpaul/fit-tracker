package com.hamanpaul.healthintegrator.data.db

import androidx.room.TypeConverter
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

class Converters {
    private val json = Json
    private val ser = ListSerializer(String.serializer())

    @TypeConverter fun toList(s: String): List<String> = json.decodeFromString(ser, s)
    @TypeConverter fun fromList(l: List<String>): String = json.encodeToString(ser, l)
}
