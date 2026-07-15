package com.hamanpaul.healthintegrator.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface ExerciseDao {
    @Insert fun insertAll(items: List<ExerciseEntity>)

    /** 全量 upsert（INSERT OR REPLACE）：動作庫版本升級 re-seed 用。exercises 未被任何 FK 參照，REPLACE 安全。 */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun upsertAll(items: List<ExerciseEntity>)

    @Query("SELECT COUNT(*) FROM exercises")
    fun count(): Int

    @Query("SELECT * FROM exercises WHERE name LIKE '%' || :q || '%' ORDER BY name LIMIT 200")
    fun search(q: String): List<ExerciseEntity>

    @Query("SELECT * FROM exercises WHERE nameZh LIKE '%' || TRIM(:q) || '%' OR name LIKE '%' || TRIM(:q) || '%' ORDER BY nameZh LIMIT 200")
    fun searchZh(q: String): List<ExerciseEntity>

    @Query("SELECT * FROM exercises WHERE family = :family ORDER BY nameZh")
    fun byFamily(family: String): List<ExerciseEntity>

    @Query("SELECT * FROM exercises WHERE primaryMuscles LIKE '%' || :muscle || '%' ORDER BY name")
    fun byMuscle(muscle: String): List<ExerciseEntity>

    @Query("SELECT * FROM exercises WHERE id IN (:ids)")
    fun byIds(ids: List<String>): List<ExerciseEntity>

    @Query("SELECT * FROM exercises ORDER BY nameZh")
    fun all(): List<ExerciseEntity>
}
