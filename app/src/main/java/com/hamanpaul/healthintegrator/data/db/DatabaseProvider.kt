package com.hamanpaul.healthintegrator.data.db

import android.content.Context
import androidx.room.Room

/** 單例 file-backed Room DB。 */
object DatabaseProvider {
    @Volatile private var instance: AppDatabase? = null

    fun get(context: Context): AppDatabase =
        instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "health-integrator.db",
            ).fallbackToDestructiveMigration().build().also { instance = it }
        }
}
