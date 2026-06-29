package com.hamanpaul.healthintegrator.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "workouts")
data class WorkoutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAt: Long,
    val finishedAt: Long?,
    val note: String?,
    val name: String? = null,
    val subject: String? = null,
    val colorLabel: String? = null,
    val scheduledDate: String? = null,
)
