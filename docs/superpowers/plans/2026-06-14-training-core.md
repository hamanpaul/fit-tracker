# MOHOT 重訓核心 (M2) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 一個離線的重訓記錄核心:內建 free-exercise-db 動作庫,記錄訓練 session(每動作 sets × 重量 × 次數 + 可選休息),呈現訓練量趨勢(tonnage / est-1RM / PR),並支援 kg↔lb 換算。

**Architecture:** 沿用 M1 的 clean-core/adapter 分層 — 純 Kotlin `training/`(模型 + 計算 + 單位換算 + JSON 解析,JVM 單元測試 TDD 核心)、`data/`(Room entities/DAO/DB/seeder/repository,模擬器 instrumented)、`ui/training/`(Compose)。完全本地,無帳號/權限/網路依賴。

**Tech Stack:** Kotlin、Room(KSP)、kotlinx.serialization、Jetpack Compose、DataStore(設定)。沿用既有工具鏈(`source ~/android-dev/env.sh`)。

**Prerequisite:** 在 `feature/m2-training-core` 分支(建於 M1 scaffold)。JVM 測試 `./gradlew :app:testDebugUnitTest`;Room instrumented `./gradlew :app:connectedDebugAndroidTest`(模擬器 `test34` 已建,啟動見 memory)。

**Package base:** `com.hamanpaul.healthintegrator`

---

## File Structure

```
training/model/WeightUnit.kt            kg↔lb enum + 換算
training/model/Exercise.kt              動作 domain
training/model/Workout.kt               session domain
training/model/WorkoutSet.kt            單組 domain
training/calc/Tonnage.kt                Σ weightKg×reps
training/calc/OneRepMax.kt              Epley est-1RM
training/calc/PersonalRecord.kt         PR(max weight / max 1RM)
training/calc/RestCountdown.kt          倒數剩餘秒數
training/data/ExerciseJson.kt           free-exercise-db JSON model + parser
data/db/Converters.kt                   List<String> TypeConverter
data/db/ExerciseEntity.kt WorkoutEntity.kt WorkoutSetEntity.kt
data/db/ExerciseDao.kt WorkoutDao.kt
data/db/AppDatabase.kt
data/ExerciseSeeder.kt                  首啟 seed
data/TrainingRepository.kt              DAO↔domain
settings/TrainingPrefs.kt               單位 + 自動倒數設定(DataStore)
ui/training/ExerciseLibraryScreen.kt SessionScreen.kt TrendsScreen.kt
app/src/main/assets/exercises.json      free-exercise-db 快照
```

純核心(`training/model` + `training/calc` + `training/data/ExerciseJson`)無 Android 依賴 → `testDebugUnitTest`。

---

## Task 0: Room + KSP 依賴

**Files:** Modify `gradle/libs.versions.toml`, `app/build.gradle.kts`

- [ ] **Step 1: catalog 加 Room/KSP**

`gradle/libs.versions.toml`:
```toml
# [versions] 追加
room = "2.6.1"
ksp = "2.0.20-1.0.25"

# [libraries] 追加
androidx-room-runtime = { module = "androidx.room:room-runtime", version.ref = "room" }
androidx-room-ktx = { module = "androidx.room:room-ktx", version.ref = "room" }
androidx-room-compiler = { module = "androidx.room:room-compiler", version.ref = "room" }

# [plugins] 追加
ksp = { id = "com.google.devtools.ksp", version.ref = "ksp" }
```

- [ ] **Step 2: root `build.gradle.kts` 加 ksp plugin(apply false)**

```kotlin
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
}
```

- [ ] **Step 3: `app/build.gradle.kts` 套 ksp + 加 Room 依賴**

plugins 區塊加 `alias(libs.plugins.ksp)`;dependencies 追加:
```kotlin
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
```

- [ ] **Step 4: 驗證 build** — Run: `./gradlew :app:assembleDebug` → Expected: BUILD SUCCESSFUL

- [ ] **Step 5: Commit** — `git commit -am "build(m2): add Room + KSP"`

---

## Task 1: WeightUnit 換算（TDD）

**Files:** Create `training/model/WeightUnit.kt`; Test `app/src/test/.../training/model/WeightUnitTest.kt`

- [ ] **Step 1: 失敗測試**
```kotlin
package com.hamanpaul.healthintegrator.training.model

import org.junit.Assert.assertEquals
import org.junit.Test

class WeightUnitTest {
    @Test fun kg_lb_round_trip_and_display() {
        assertEquals(100.0, WeightUnit.LB.fromKg(45.359237), 0.05) // 45.36kg ≈ 100lb
        assertEquals(45.36, WeightUnit.LB.toKg(100.0), 0.01)
        assertEquals(72.5, WeightUnit.KG.fromKg(72.5), 0.0)
        assertEquals(72.5, WeightUnit.KG.toKg(72.5), 0.0)
        assertEquals(159.8, WeightUnit.LB.displayFromKg(72.5), 0.0) // 72.5kg→159.83→四捨五入0.1
    }
}
```

- [ ] **Step 2: 跑測試確認失敗** — `./gradlew :app:testDebugUnitTest --tests "*WeightUnitTest*"` → FAIL

- [ ] **Step 3: 實作**
```kotlin
package com.hamanpaul.healthintegrator.training.model

import kotlin.math.roundToLong

enum class WeightUnit(val label: String) {
    KG("kg"), LB("lb");

    private val perKg get() = if (this == KG) 1.0 else 2.2046226218

    /** 由 kg 換成本單位的數值。 */
    fun fromKg(kg: Double): Double = kg * perKg
    /** 由本單位數值換回 kg。 */
    fun toKg(value: Double): Double = value / perKg
    /** 顯示用:由 kg 換成本單位並四捨五入到 0.1。 */
    fun displayFromKg(kg: Double): Double = (fromKg(kg) * 10).roundToLong() / 10.0
}
```

- [ ] **Step 4: 跑測試確認通過** — Expected: PASS

- [ ] **Step 5: Commit** — `git add app/src/main/java/com/hamanpaul/healthintegrator/training/model/WeightUnit.kt app/src/test/java/com/hamanpaul/healthintegrator/training/model/WeightUnitTest.kt && git commit -m "feat(training): kg<->lb unit conversion"`

---

## Task 2: Domain 模型

**Files:** Create `training/model/Exercise.kt`, `Workout.kt`, `WorkoutSet.kt`

- [ ] **Step 1: 實作（純 data class，無行為,經 calc/Room 測試覆蓋）**
```kotlin
// Exercise.kt
package com.hamanpaul.healthintegrator.training.model

data class Exercise(
    val id: String,
    val name: String,
    val category: String?,
    val primaryMuscles: List<String>,
    val secondaryMuscles: List<String>,
    val equipment: String?,
    val mechanic: String?,
    val level: String?,
    val force: String?,
    val instructions: List<String>,
)
```
```kotlin
// WorkoutSet.kt
package com.hamanpaul.healthintegrator.training.model

data class WorkoutSet(
    val exerciseId: String,
    val setIndex: Int,
    val weightKg: Double,
    val reps: Int,
    val restSeconds: Int? = null,
    val completedAt: Long = 0L,
)
```
```kotlin
// Workout.kt
package com.hamanpaul.healthintegrator.training.model

data class Workout(
    val id: Long = 0L,
    val startedAt: Long,
    val finishedAt: Long? = null,
    val note: String? = null,
    val sets: List<WorkoutSet> = emptyList(),
)
```

- [ ] **Step 2: Commit** — `git add ...training/model/{Exercise,Workout,WorkoutSet}.kt && git commit -m "feat(training): domain models"`

---

## Task 3: Tonnage（TDD）

**Files:** Create `training/calc/Tonnage.kt`; Test `.../training/calc/TonnageTest.kt`

- [ ] **Step 1: 失敗測試**
```kotlin
package com.hamanpaul.healthintegrator.training.calc

import com.hamanpaul.healthintegrator.training.model.WorkoutSet
import org.junit.Assert.assertEquals
import org.junit.Test

class TonnageTest {
    @Test fun sums_weight_times_reps() {
        val sets = listOf(
            WorkoutSet("squat", 1, 100.0, 5),
            WorkoutSet("squat", 2, 100.0, 5),
            WorkoutSet("bench", 1, 60.0, 8),
        )
        assertEquals(100.0 * 5 + 100.0 * 5 + 60.0 * 8, Tonnage.session(sets), 0.0)
    }
    @Test fun empty_is_zero() = assertEquals(0.0, Tonnage.session(emptyList()), 0.0)
}
```

- [ ] **Step 2: 跑測試確認失敗** — FAIL

- [ ] **Step 3: 實作**
```kotlin
package com.hamanpaul.healthintegrator.training.calc

import com.hamanpaul.healthintegrator.training.model.WorkoutSet

object Tonnage {
    fun session(sets: List<WorkoutSet>): Double = sets.sumOf { it.weightKg * it.reps }
}
```

- [ ] **Step 4: 跑測試確認通過** — PASS
- [ ] **Step 5: Commit** — `git commit -m "feat(training): session tonnage"`

---

## Task 4: est-1RM Epley（TDD）

**Files:** Create `training/calc/OneRepMax.kt`; Test `.../OneRepMaxTest.kt`

- [ ] **Step 1: 失敗測試**
```kotlin
package com.hamanpaul.healthintegrator.training.calc

import org.junit.Assert.assertEquals
import org.junit.Test

class OneRepMaxTest {
    @Test fun epley_formula() {
        assertEquals(100.0, OneRepMax.epley(100.0, 1), 0.0)          // 1 rep = 自身
        assertEquals(100.0 * (1 + 5.0 / 30), OneRepMax.epley(100.0, 5), 1e-9)
    }
    @Test fun zero_reps_is_zero() = assertEquals(0.0, OneRepMax.epley(100.0, 0), 0.0)
}
```

- [ ] **Step 2: 跑測試確認失敗** — FAIL

- [ ] **Step 3: 實作**
```kotlin
package com.hamanpaul.healthintegrator.training.calc

object OneRepMax {
    /** Epley:1RM = w × (1 + reps/30);reps<=0 回 0。 */
    fun epley(weightKg: Double, reps: Int): Double =
        if (reps <= 0) 0.0 else weightKg * (1 + reps / 30.0)
}
```

- [ ] **Step 4: 跑測試確認通過** — PASS
- [ ] **Step 5: Commit** — `git commit -m "feat(training): Epley est-1RM"`

---

## Task 5: PersonalRecord（TDD）

**Files:** Create `training/calc/PersonalRecord.kt`; Test `.../PersonalRecordTest.kt`

- [ ] **Step 1: 失敗測試**
```kotlin
package com.hamanpaul.healthintegrator.training.calc

import com.hamanpaul.healthintegrator.training.model.WorkoutSet
import org.junit.Assert.assertEquals
import org.junit.Test

class PersonalRecordTest {
    @Test fun max_weight_and_max_est_1rm() {
        val sets = listOf(
            WorkoutSet("squat", 1, 100.0, 5),  // 1RM≈116.7
            WorkoutSet("squat", 2, 120.0, 1),  // 1RM=120, maxWeight=120
            WorkoutSet("squat", 3, 110.0, 3),  // 1RM=121
        )
        val pr = personalRecordFromSets(sets)
        assertEquals(120.0, pr.maxWeightKg, 0.0)
        assertEquals(110.0 * (1 + 3.0 / 30), pr.maxOneRmKg, 1e-9)
    }
    @Test fun empty_is_zero() {
        val pr = personalRecordFromSets(emptyList())
        assertEquals(0.0, pr.maxWeightKg, 0.0); assertEquals(0.0, pr.maxOneRmKg, 0.0)
    }
}
```

- [ ] **Step 2: 跑測試確認失敗** — FAIL

- [ ] **Step 3: 實作**
```kotlin
package com.hamanpaul.healthintegrator.training.calc

import com.hamanpaul.healthintegrator.training.model.WorkoutSet

data class PersonalRecord(val maxWeightKg: Double, val maxOneRmKg: Double)

fun personalRecordFromSets(sets: List<WorkoutSet>): PersonalRecord = PersonalRecord(
    maxWeightKg = sets.maxOfOrNull { it.weightKg } ?: 0.0,
    maxOneRmKg = sets.maxOfOrNull { OneRepMax.epley(it.weightKg, it.reps) } ?: 0.0,
)
```
> 註:用 data class `PersonalRecord` + top-level 函式 `personalRecordFromSets`(避免 class/object 同名)。

- [ ] **Step 4: 跑測試確認通過** — PASS
- [ ] **Step 5: Commit** — `git commit -m "feat(training): personal records (max weight / est-1RM)"`

---

## Task 6: RestCountdown（TDD）

**Files:** Create `training/calc/RestCountdown.kt`; Test `.../RestCountdownTest.kt`

- [ ] **Step 1: 失敗測試**
```kotlin
package com.hamanpaul.healthintegrator.training.calc

import org.junit.Assert.assertEquals
import org.junit.Test

class RestCountdownTest {
    @Test fun remaining_seconds() {
        // 開始於 t=1000s,共 90s,現在 t=1030s → 剩 60s
        assertEquals(60, RestCountdown.remainingSeconds(startedAtMillis = 1_000_000, totalSeconds = 90, nowMillis = 1_030_000))
        // 已超時 → 0(不為負)
        assertEquals(0, RestCountdown.remainingSeconds(1_000_000, 90, 1_200_000))
        // 剛開始 → 全額
        assertEquals(90, RestCountdown.remainingSeconds(1_000_000, 90, 1_000_000))
    }
}
```

- [ ] **Step 2: 跑測試確認失敗** — FAIL

- [ ] **Step 3: 實作**
```kotlin
package com.hamanpaul.healthintegrator.training.calc

object RestCountdown {
    fun remainingSeconds(startedAtMillis: Long, totalSeconds: Int, nowMillis: Long): Int {
        val elapsed = ((nowMillis - startedAtMillis) / 1000).toInt()
        return (totalSeconds - elapsed).coerceAtLeast(0)
    }
}
```

- [ ] **Step 4: 跑測試確認通過** — PASS
- [ ] **Step 5: Commit** — `git commit -m "feat(training): rest countdown calc"`

---

## Task 7: free-exercise-db JSON 解析（TDD）

**Files:** Create `training/data/ExerciseJson.kt`; Test `.../training/data/ExerciseJsonTest.kt`

- [ ] **Step 1: 失敗測試**
```kotlin
package com.hamanpaul.healthintegrator.training.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ExerciseJsonTest {
    private val sample = """
      [{"id":"Bench_Press","name":"Bench Press","force":"push","level":"beginner",
        "mechanic":"compound","equipment":"barbell","primaryMuscles":["chest"],
        "secondaryMuscles":["triceps","shoulders"],"instructions":["lie down","press"],
        "category":"strength","images":["a.jpg"]},
       {"id":"X","name":"X","primaryMuscles":[],"secondaryMuscles":[],"instructions":[],"category":"strength"}]
    """.trimIndent()

    @Test fun parses_array_maps_to_domain_drops_images() {
        val list = ExerciseJson.parse(sample)
        assertEquals(2, list.size)
        val b = list[0]
        assertEquals("Bench_Press", b.id)
        assertEquals(listOf("chest"), b.primaryMuscles)
        assertEquals(listOf("triceps", "shoulders"), b.secondaryMuscles)
        assertEquals("barbell", b.equipment)
        assertEquals(2, b.instructions.size)
        // 缺欄位容錯
        assertEquals(null, list[1].equipment)
    }
}
```

- [ ] **Step 2: 跑測試確認失敗** — FAIL

- [ ] **Step 3: 實作**
```kotlin
package com.hamanpaul.healthintegrator.training.data

import com.hamanpaul.healthintegrator.training.model.Exercise
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
private data class ExerciseDto(
    val id: String,
    val name: String,
    val category: String? = null,
    @SerialName("primaryMuscles") val primaryMuscles: List<String> = emptyList(),
    @SerialName("secondaryMuscles") val secondaryMuscles: List<String> = emptyList(),
    val equipment: String? = null,
    val mechanic: String? = null,
    val level: String? = null,
    val force: String? = null,
    val instructions: List<String> = emptyList(),
)

object ExerciseJson {
    private val json = Json { ignoreUnknownKeys = true }
    fun parse(text: String): List<Exercise> =
        json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(ExerciseDto.serializer()), text)
            .map {
                Exercise(
                    id = it.id, name = it.name, category = it.category,
                    primaryMuscles = it.primaryMuscles, secondaryMuscles = it.secondaryMuscles,
                    equipment = it.equipment, mechanic = it.mechanic, level = it.level,
                    force = it.force, instructions = it.instructions,
                )
            }
}
```

- [ ] **Step 4: 跑測試確認通過** — PASS
- [ ] **Step 5: Commit** — `git commit -m "feat(training): free-exercise-db JSON parser"`

---

## Task 8: 取得 free-exercise-db 快照（asset）

**Files:** Create `app/src/main/assets/exercises.json`

- [ ] **Step 1: 下載快照（釘 commit/tag,Unlicense）**

Run:
```bash
mkdir -p app/src/main/assets
curl -fsSL "https://raw.githubusercontent.com/yuhonas/free-exercise-db/main/dist/exercises.json" \
  -o app/src/main/assets/exercises.json
python3 -c "import json;d=json.load(open('app/src/main/assets/exercises.json'));print('exercises:',len(d))"
```
Expected: `exercises: ~800`(數百筆)。

- [ ] **Step 2: README 標註出處 + 授權**(free-exercise-db,The Unlicense)。

- [ ] **Step 3: Commit** — `git add app/src/main/assets/exercises.json README.md && git commit -m "feat(training): bundle free-exercise-db snapshot (Unlicense)"`

---

## Task 9: Room entities / converters / DAO / DB

**Files:** Create `data/db/Converters.kt`, `ExerciseEntity.kt`, `WorkoutEntity.kt`, `WorkoutSetEntity.kt`, `ExerciseDao.kt`, `WorkoutDao.kt`, `AppDatabase.kt`

- [ ] **Step 1: 實作 entities + converters**
```kotlin
// Converters.kt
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
```
```kotlin
// ExerciseEntity.kt
package com.hamanpaul.healthintegrator.data.db
import androidx.room.Entity
import androidx.room.PrimaryKey
@Entity(tableName = "exercises")
data class ExerciseEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String?,
    val primaryMuscles: List<String>,
    val secondaryMuscles: List<String>,
    val equipment: String?,
    val mechanic: String?,
    val level: String?,
    val force: String?,
    val instructions: List<String>,
)
```
```kotlin
// WorkoutEntity.kt
package com.hamanpaul.healthintegrator.data.db
import androidx.room.Entity
import androidx.room.PrimaryKey
@Entity(tableName = "workouts")
data class WorkoutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAt: Long,
    val finishedAt: Long?,
    val note: String?,
)
```
```kotlin
// WorkoutSetEntity.kt
package com.hamanpaul.healthintegrator.data.db
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
@Entity(
    tableName = "workout_sets",
    foreignKeys = [ForeignKey(entity = WorkoutEntity::class, parentColumns = ["id"], childColumns = ["workoutId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("workoutId"), Index("exerciseId")],
)
data class WorkoutSetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val workoutId: Long,
    val exerciseId: String,
    val setIndex: Int,
    val weightKg: Double,
    val reps: Int,
    val restSeconds: Int?,
    val completedAt: Long,
)
```

- [ ] **Step 2: DAO**
```kotlin
// ExerciseDao.kt
package com.hamanpaul.healthintegrator.data.db
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
@Dao
interface ExerciseDao {
    @Insert fun insertAll(items: List<ExerciseEntity>)
    @Query("SELECT COUNT(*) FROM exercises") fun count(): Int
    @Query("SELECT * FROM exercises WHERE name LIKE '%' || :q || '%' ORDER BY name LIMIT 200")
    fun search(q: String): List<ExerciseEntity>
    @Query("SELECT * FROM exercises WHERE primaryMuscles LIKE '%' || :muscle || '%' ORDER BY name")
    fun byMuscle(muscle: String): List<ExerciseEntity>
}
```
```kotlin
// WorkoutDao.kt
package com.hamanpaul.healthintegrator.data.db
import androidx.room.*
@Dao
interface WorkoutDao {
    @Insert fun insertWorkout(w: WorkoutEntity): Long
    @Update fun updateWorkout(w: WorkoutEntity)
    @Insert fun insertSet(s: WorkoutSetEntity): Long
    @Query("SELECT * FROM workout_sets WHERE workoutId = :id ORDER BY setIndex") fun setsFor(id: Long): List<WorkoutSetEntity>
    @Query("SELECT * FROM workout_sets WHERE exerciseId = :exId ORDER BY completedAt") fun historyFor(exId: String): List<WorkoutSetEntity>
    @Query("SELECT * FROM workouts ORDER BY startedAt DESC") fun allWorkouts(): List<WorkoutEntity>
}
```

- [ ] **Step 3: AppDatabase**
```kotlin
package com.hamanpaul.healthintegrator.data.db
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
@Database(entities = [ExerciseEntity::class, WorkoutEntity::class, WorkoutSetEntity::class], version = 1, exportSchema = false)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun exerciseDao(): ExerciseDao
    abstract fun workoutDao(): WorkoutDao
}
```

- [ ] **Step 4: 驗證 build(Room KSP 產碼)** — `./gradlew :app:assembleDebug` → BUILD SUCCESSFUL
- [ ] **Step 5: Commit** — `git commit -m "feat(data): Room entities, DAOs, database"`

---

## Task 10: ExerciseSeeder + TrainingRepository

**Files:** Create `data/ExerciseSeeder.kt`, `data/TrainingRepository.kt`

- [ ] **Step 1: Seeder（首啟以 exercises 表為空判斷 → 解析 asset → 批次 insert）**
```kotlin
package com.hamanpaul.healthintegrator.data
import android.content.Context
import com.hamanpaul.healthintegrator.data.db.ExerciseDao
import com.hamanpaul.healthintegrator.data.db.ExerciseEntity
import com.hamanpaul.healthintegrator.training.data.ExerciseJson
class ExerciseSeeder(private val context: Context, private val dao: ExerciseDao) {
    /** 若動作表為空,讀 assets/exercises.json seed 一次。 */
    fun seedIfEmpty() {
        if (dao.count() > 0) return
        val text = context.assets.open("exercises.json").bufferedReader().use { it.readText() }
        val entities = ExerciseJson.parse(text).map {
            ExerciseEntity(it.id, it.name, it.category, it.primaryMuscles, it.secondaryMuscles,
                it.equipment, it.mechanic, it.level, it.force, it.instructions)
        }
        dao.insertAll(entities)
    }
}
```

- [ ] **Step 2: Repository（DAO ↔ domain;聚合計算用 calc）** — 完整 code:提供 `searchExercises`、`startWorkout`、`addSet`、`finishWorkout`、`sessionTonnage`、`exerciseHistory`(回 sets)等;以 `WorkoutDao`+`calc/*` 組合。(實作時依 DAO 簽名對應;純轉接,無新邏輯。)

- [ ] **Step 3: Commit** — `git commit -m "feat(data): exercise seeder + training repository"`

---

## Task 11: Room instrumented 測試（模擬器）

**Files:** Create `app/src/androidTest/.../data/TrainingDaoTest.kt`

- [ ] **Step 1: instrumented 測試（in-memory Room + seeder）**
```kotlin
package com.hamanpaul.healthintegrator.data
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hamanpaul.healthintegrator.data.db.*
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
@RunWith(AndroidJUnit4::class)
class TrainingDaoTest {
    private lateinit var db: AppDatabase
    @Before fun setup() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java).allowMainThreadQueries().build()
    }
    @After fun close() = db.close()

    @Test fun seed_then_search() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        ExerciseSeeder(ctx, db.exerciseDao()).seedIfEmpty()
        assertTrue("seed 應 >100 筆", db.exerciseDao().count() > 100)
        assertTrue("搜尋 bench 應有結果", db.exerciseDao().search("Bench").isNotEmpty())
    }

    @Test fun workout_sets_round_trip() {
        val wDao = db.workoutDao()
        val wid = wDao.insertWorkout(WorkoutEntity(startedAt = 1000, finishedAt = null, note = null))
        wDao.insertSet(WorkoutSetEntity(workoutId = wid, exerciseId = "Bench_Press", setIndex = 1, weightKg = 60.0, reps = 8, restSeconds = 90, completedAt = 1100))
        val sets = wDao.setsFor(wid)
        assertTrue(sets.size == 1 && sets[0].weightKg == 60.0)
    }
}
```

- [ ] **Step 2: 跑** — `./gradlew :app:connectedDebugAndroidTest --tests "*TrainingDaoTest*"`(模擬器)→ PASS
- [ ] **Step 3: Commit** — `git commit -m "test(data): Room seeder + DAO instrumented"`

---

## Task 12: TrainingPrefs（單位 + 自動倒數設定）

**Files:** Create `settings/TrainingPrefs.kt`

- [ ] **Step 1: DataStore 設定（unit 預設 KG;autoCountdown 預設 false;defaultRestSeconds）** — 仿 M1 `SettingsStore` 的 DataStore 模式,提供讀寫 `WeightUnit`、`autoRestCountdownEnabled`(預設 false)、`defaultRestSeconds`。
- [ ] **Step 2: Commit** — `git commit -m "feat(settings): training prefs (unit, auto-countdown default off)"`

---

## Task 13–15: Compose UI

> UI 沿用 M1 的 Compose 模式;每個 screen 一個檔。實作時補完整 composable,本計畫給定結構與資料來源,UI 細節非單元測試重點,驗收以「能瀏覽動作庫 / 記錄 session / 看趨勢」為準(可加關鍵 instrumented)。

- [ ] **Task 13 — `ui/training/ExerciseLibraryScreen.kt`**:搜尋框 + 部位/器材篩選 + 動作清單(來自 `TrainingRepository.searchExercises`);點動作可加入目前 session。
- [ ] **Task 14 — `ui/training/SessionScreen.kt`**:開始/結束 workout;每動作逐組輸入(重量依 `TrainingPrefs` 單位換算、次數、休息秒數);自動倒數設定開啟時記完一組以 `RestCountdown` 起前景倒數。
- [ ] **Task 15 — `ui/training/TrendsScreen.kt`**:session tonnage 折線;選動作看 volume / est-1RM / PR;座標標示目前單位。
- [ ] 各 Task 末 Commit(`feat(ui): exercise library / session logging / trends`)。

---

## Task 16: 收尾

- [ ] **Step 1: 全 JVM 測試** — `./gradlew :app:testDebugUnitTest` → 全綠(Task 1,3,4,5,6,7 核心 + M1 既有)。
- [ ] **Step 2: 全 instrumented** — `./gradlew :app:connectedDebugAndroidTest` → 全綠(Room + M1 WorkManager)。
- [ ] **Step 3: README / module 文件** 反映 M2 功能。
- [ ] **Step 4: `CHANGELOG.md [Unreleased]`** 補 M2 實作完成 entry。
- [ ] **Step 5: Commit** — `git commit -m "docs(m2): training-core build/run docs + changelog"`

---

## Notes

- 純核心(Task 1–7)是 TDD 主場;Room(8–11)走模擬器 instrumented(此環境可跑);UI(13–15)compile-verified + 可選 instrumented。
- `PersonalRecord` 命名:data class `PersonalRecord` + top-level `personalRecordFromSets`(避免 class/object 同名);測試對應。
- M2 的 `WorkoutSetEntity` 即 M3 推 Garmin 來源,勿在 M2 加推送。
