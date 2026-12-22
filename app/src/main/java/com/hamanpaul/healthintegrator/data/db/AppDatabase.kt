package com.hamanpaul.healthintegrator.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

class Converters {
    @TypeConverter fun toList(s: String): List<String> =
        if (s == "[]") emptyList() else Json.decodeFromString(SERIALIZER, s)
    @TypeConverter fun fromList(l: List<String>): String = Json.encodeToString(SERIALIZER, l)

    private companion object {
        val SERIALIZER = ListSerializer(String.serializer())
    }
}

@Database(
    entities = [ExerciseEntity::class, WorkoutEntity::class, WorkoutSetEntity::class, WorkoutExerciseEntity::class],
    version = 3,
    exportSchema = false,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun exerciseDao(): ExerciseDao
    abstract fun workoutDao(): WorkoutDao
}

object DatabaseProvider {
    @Volatile private var instance: AppDatabase? = null

    /** 檔名沿用改名前的 health-integrator.db：換名會讓既有訓練紀錄讀不到。 */
    fun get(context: Context): AppDatabase = instance ?: synchronized(this) {
        instance ?: Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "health-integrator.db")
            .fallbackToDestructiveMigration().build().also { instance = it }
    }
}
