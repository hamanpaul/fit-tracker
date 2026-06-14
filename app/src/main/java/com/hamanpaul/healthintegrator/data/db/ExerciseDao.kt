package com.hamanpaul.healthintegrator.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

@Dao
interface ExerciseDao {
    @Insert fun insertAll(items: List<ExerciseEntity>)

    @Query("SELECT COUNT(*) FROM exercises")
    fun count(): Int

    @Query("SELECT * FROM exercises WHERE name LIKE '%' || :q || '%' ORDER BY name LIMIT 200")
    fun search(q: String): List<ExerciseEntity>

    @Query("SELECT * FROM exercises WHERE primaryMuscles LIKE '%' || :muscle || '%' ORDER BY name")
    fun byMuscle(muscle: String): List<ExerciseEntity>
}
