# MoHot Training-List Redesign (training-core v3) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace the flat-list training UI with MoHot's month-calendar + create-on-day + 3-level `Workout → WorkoutExercise(Action) → Set` model, in three pipeline-staged increments (P1 data foundation → P2 calendar+create → P3 add-exercise+set-logging).

**Architecture:** Single-module Android (Kotlin/Compose/Room 2.6.1, KSP). No ViewModel / no androidx.navigation — UI state lives in `TrainingRoot` via `remember`/`mutableStateOf`. Room uses `fallbackToDestructiveMigration()` and `exportSchema=false`; the app is pre-release (v0.0.0) with **no production data**, so schema changes bump the DB version destructively — **no hand-written data-preserving migration is required**.

**Tech Stack:** Kotlin 2.0.20, Compose BOM 2024.09.02, Room 2.6.1 (KSP), kotlinx.serialization, JUnit4 (`org.junit.Assert.*`) for JVM unit, AndroidJUnit4 + in-memory Room for instrumented.

## Global Constraints

- compileSdk `36`, minSdk `26`, targetSdk `34` — copy verbatim, do not change.
- Build env not in repo: every gradle command must be preceded by `source ~/android-dev/env.sh`.
- JVM unit tests: `./gradlew :app:testDebugUnitTest`. Instrumented: `./gradlew :app:connectedDebugAndroidTest` (emulator AVD `test34` / `mohot_play` must be booted).
- JVM test style: plain Kotlin class, no `@RunWith`, `@Test` from `org.junit.Test`, assertions `org.junit.Assert.assertEquals(expected, actual, delta?)`.
- Instrumented Room test style: `@RunWith(AndroidJUnit4::class)`, `Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java).allowMainThreadQueries().build()` in `@Before`, `db.close()` in `@After`, ctx via `ApplicationProvider.getApplicationContext()`.
- DAO methods are synchronous (blocking), NOT suspend / NOT Flow — follow that convention.
- CHANGELOG.md `[Unreleased]` must be updated in the same PR (repo policy). Branch must be `feature/<slug>`, never commit to `main`.
- **P1 is ADDITIVE**: all new entity columns are nullable; the existing `WorkoutSetEntity.workoutId`/`exerciseId` path and the current UI must keep compiling and working. The UI does not adopt the new `WorkoutExercise` layer until P3.

---

# STAGE P1 — Data-model foundation (THIS pipeline run)

Deliverable: the `WorkoutExercise` (Action) middle layer + workout scheduling/label fields + carry-previous default logic, all additive, build green, existing app unchanged. New layer fully covered by tests.

### Task P1.1: `WorkoutExercise` domain model + `NewSetDefaults` carry-previous logic (pure JVM)

**Files:**
- Create: `app/src/main/java/com/hamanpaul/healthintegrator/training/model/WorkoutExercise.kt`
- Create: `app/src/main/java/com/hamanpaul/healthintegrator/training/calc/NewSetDefaults.kt`
- Test: `app/src/test/java/com/hamanpaul/healthintegrator/training/calc/NewSetDefaultsTest.kt`

**Interfaces:**
- Produces: `data class WorkoutExercise(val id: Long = 0L, val workoutId: Long, val exerciseId: String, val actionIndex: Int, val sets: List<WorkoutSet> = emptyList())`
- Produces: `data class SetDraft(val reps: Int, val weightKg: Double, val restSeconds: Int?, val fatigue: Fatigue?)` and `object NewSetDefaults { fun forNextSet(existing: List<WorkoutSet>): SetDraft }` — first set → `SetDraft(10, 0.0, 30, Fatigue.WARMUP)`; otherwise carries the last set's `reps/weightKg/restSeconds/fatigue`.

- [ ] **Step 1: Write the failing test**
```kotlin
package com.hamanpaul.healthintegrator.training.calc

import com.hamanpaul.healthintegrator.training.model.Fatigue
import com.hamanpaul.healthintegrator.training.model.WorkoutSet
import org.junit.Assert.assertEquals
import org.junit.Test

class NewSetDefaultsTest {
    @Test fun first_set_uses_fixed_defaults() {
        val d = NewSetDefaults.forNextSet(emptyList())
        assertEquals(10, d.reps)
        assertEquals(0.0, d.weightKg, 0.0)
        assertEquals(30, d.restSeconds)
        assertEquals(Fatigue.WARMUP, d.fatigue)
    }

    @Test fun later_set_carries_previous() {
        val prev = listOf(
            WorkoutSet("squat", 1, 60.0, 8, restSeconds = 90, fatigue = Fatigue.NORMAL),
            WorkoutSet("squat", 2, 65.0, 6, restSeconds = 120, fatigue = Fatigue.TIRED),
        )
        val d = NewSetDefaults.forNextSet(prev)
        assertEquals(6, d.reps)
        assertEquals(65.0, d.weightKg, 0.0)
        assertEquals(120, d.restSeconds)
        assertEquals(Fatigue.TIRED, d.fatigue)
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `source ~/android-dev/env.sh && ./gradlew :app:testDebugUnitTest --tests "com.hamanpaul.healthintegrator.training.calc.NewSetDefaultsTest"`
Expected: FAIL (unresolved `NewSetDefaults` / `SetDraft`).

- [ ] **Step 3: Write minimal implementation**

`WorkoutExercise.kt`:
```kotlin
package com.hamanpaul.healthintegrator.training.model

data class WorkoutExercise(
    val id: Long = 0L,
    val workoutId: Long,
    val exerciseId: String,
    val actionIndex: Int,
    val sets: List<WorkoutSet> = emptyList(),
)
```

`NewSetDefaults.kt`:
```kotlin
package com.hamanpaul.healthintegrator.training.calc

import com.hamanpaul.healthintegrator.training.model.Fatigue
import com.hamanpaul.healthintegrator.training.model.WorkoutSet

data class SetDraft(
    val reps: Int,
    val weightKg: Double,
    val restSeconds: Int?,
    val fatigue: Fatigue?,
)

/** 新組預設：首組固定 10/0/30/WARMUP；之後沿用前一組（carry-previous）。 */
object NewSetDefaults {
    fun forNextSet(existing: List<WorkoutSet>): SetDraft {
        val last = existing.maxByOrNull { it.setIndex }
        return if (last == null) {
            SetDraft(reps = 10, weightKg = 0.0, restSeconds = 30, fatigue = Fatigue.WARMUP)
        } else {
            SetDraft(last.reps, last.weightKg, last.restSeconds, last.fatigue)
        }
    }
}
```

- [ ] **Step 4: Run test to verify it passes**

Run: `source ~/android-dev/env.sh && ./gradlew :app:testDebugUnitTest --tests "com.hamanpaul.healthintegrator.training.calc.NewSetDefaultsTest"`
Expected: PASS.

- [ ] **Step 5: Commit**
```bash
git add app/src/main/java/com/hamanpaul/healthintegrator/training/model/WorkoutExercise.kt \
        app/src/main/java/com/hamanpaul/healthintegrator/training/calc/NewSetDefaults.kt \
        app/src/test/java/com/hamanpaul/healthintegrator/training/calc/NewSetDefaultsTest.kt
git commit -m "feat(training): WorkoutExercise model + carry-previous NewSetDefaults (P1)"
```

### Task P1.2: `WorkoutExerciseEntity` + additive columns + DB v3

**Files:**
- Create: `app/src/main/java/com/hamanpaul/healthintegrator/data/db/WorkoutExerciseEntity.kt`
- Modify: `app/src/main/java/com/hamanpaul/healthintegrator/data/db/WorkoutEntity.kt` (add 3 nullable columns)
- Modify: `app/src/main/java/com/hamanpaul/healthintegrator/data/db/WorkoutSetEntity.kt` (add nullable `workoutExerciseId` + index)
- Modify: `app/src/main/java/com/hamanpaul/healthintegrator/data/db/AppDatabase.kt` (add entity, version 2→3)
- Test: `app/src/androidTest/java/com/hamanpaul/healthintegrator/data/WorkoutExerciseDaoTest.kt` (created in P1.3; entity verified there)

**Interfaces:**
- Produces table `workout_exercises`: `id`(auto PK), `workoutId`(FK→workouts CASCADE, indexed), `exerciseId`(String), `actionIndex`(Int).
- Produces `WorkoutEntity` additional nullable cols: `subject: String? = null`, `colorLabel: String? = null`, `scheduledDate: String? = null` (ISO yyyy-MM-dd).
- Produces `WorkoutSetEntity` additional nullable col: `workoutExerciseId: Long? = null` (FK→workout_exercises CASCADE, indexed). Existing `workoutId`/`exerciseId`/`setIndex` unchanged.

- [ ] **Step 1: Write `WorkoutExerciseEntity.kt`**
```kotlin
package com.hamanpaul.healthintegrator.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "workout_exercises",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutEntity::class,
            parentColumns = ["id"],
            childColumns = ["workoutId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("workoutId")],
)
data class WorkoutExerciseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val workoutId: Long,
    val exerciseId: String,
    val actionIndex: Int,
)
```

- [ ] **Step 2: Add nullable columns to `WorkoutEntity`** (final form)
```kotlin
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
```

- [ ] **Step 3: Add nullable FK column + index to `WorkoutSetEntity`** (final form: add to `indices` list and the data class)
```kotlin
@Entity(
    tableName = "workout_sets",
    foreignKeys = [
        ForeignKey(entity = WorkoutEntity::class, parentColumns = ["id"], childColumns = ["workoutId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = WorkoutExerciseEntity::class, parentColumns = ["id"], childColumns = ["workoutExerciseId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("workoutId"), Index("exerciseId"), Index("workoutExerciseId")],
)
data class WorkoutSetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val workoutId: Long,
    val exerciseId: String,
    val setIndex: Int,
    val weightKg: Double,
    val reps: Int,
    val restSeconds: Int?,
    val fatigue: String? = null,
    val completedAt: Long,
    val workoutExerciseId: Long? = null,
)
```

- [ ] **Step 4: Update `AppDatabase`** — add entity + bump version
```kotlin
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
```
(DatabaseProvider keeps `.fallbackToDestructiveMigration()` — no change; destructive bump is intended.)

- [ ] **Step 5: Verify it compiles (Room schema regen)**

Run: `source ~/android-dev/env.sh && ./gradlew :app:assembleDebug`
Expected: BUILD SUCCESSFUL (KSP regenerates schema for v3; existing unit tests unaffected).

- [ ] **Step 6: Commit**
```bash
git add app/src/main/java/com/hamanpaul/healthintegrator/data/db/
git commit -m "feat(training): add workout_exercises entity + schedule/label cols, DB v3 (P1)"
```

### Task P1.3: `WorkoutExercise` DAO methods + instrumented round-trip/cascade test

**Files:**
- Modify: `app/src/main/java/com/hamanpaul/healthintegrator/data/db/WorkoutDao.kt` (add methods)
- Test: `app/src/androidTest/java/com/hamanpaul/healthintegrator/data/WorkoutExerciseDaoTest.kt`

**Interfaces (add to `WorkoutDao`):**
- `@Insert fun insertWorkoutExercise(we: WorkoutExerciseEntity): Long`
- `@Query("SELECT * FROM workout_exercises WHERE workoutId = :id ORDER BY actionIndex") fun exercisesForWorkout(id: Long): List<WorkoutExerciseEntity>`
- `@Query("SELECT * FROM workout_sets WHERE workoutExerciseId = :weId ORDER BY setIndex") fun setsForWorkoutExercise(weId: Long): List<WorkoutSetEntity>`

- [ ] **Step 1: Write the failing instrumented test**
```kotlin
package com.hamanpaul.healthintegrator.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hamanpaul.healthintegrator.data.db.AppDatabase
import com.hamanpaul.healthintegrator.data.db.WorkoutEntity
import com.hamanpaul.healthintegrator.data.db.WorkoutExerciseEntity
import com.hamanpaul.healthintegrator.data.db.WorkoutSetEntity
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WorkoutExerciseDaoTest {
    private lateinit var db: AppDatabase
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    @Before fun setup() {
        db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java).allowMainThreadQueries().build()
    }

    @After fun close() = db.close()

    @Test fun action_and_sets_round_trip_ordered() {
        val dao = db.workoutDao()
        val wid = dao.insertWorkout(WorkoutEntity(startedAt = 1000, finishedAt = null, note = null, subject = "TEST", scheduledDate = "2026-06-13"))
        val a2 = dao.insertWorkoutExercise(WorkoutExerciseEntity(workoutId = wid, exerciseId = "squat", actionIndex = 2))
        val a1 = dao.insertWorkoutExercise(WorkoutExerciseEntity(workoutId = wid, exerciseId = "bench", actionIndex = 1))
        dao.insertSet(WorkoutSetEntity(workoutId = wid, exerciseId = "squat", setIndex = 1, weightKg = 60.0, reps = 8, restSeconds = 90, completedAt = 1100, workoutExerciseId = a2))
        val actions = dao.exercisesForWorkout(wid)
        assertEquals(2, actions.size)
        assertEquals(1, actions[0].actionIndex) // ordered by actionIndex
        assertEquals("bench", actions[0].exerciseId)
        assertEquals(1, dao.setsForWorkoutExercise(a2).size)
    }

    @Test fun deleting_workout_cascades_to_actions_and_sets() {
        val dao = db.workoutDao()
        val wid = dao.insertWorkout(WorkoutEntity(startedAt = 1000, finishedAt = null, note = null))
        val aId = dao.insertWorkoutExercise(WorkoutExerciseEntity(workoutId = wid, exerciseId = "squat", actionIndex = 1))
        dao.insertSet(WorkoutSetEntity(workoutId = wid, exerciseId = "squat", setIndex = 1, weightKg = 0.0, reps = 10, restSeconds = 30, completedAt = 1, workoutExerciseId = aId))
        // delete via raw: reuse existing cascade by deleting the workout row
        db.compileStatement("DELETE FROM workouts WHERE id = $wid").executeUpdateDelete()
        assertEquals(0, dao.exercisesForWorkout(wid).size)
        assertEquals(0, dao.setsForWorkoutExercise(aId).size)
    }
}
```

- [ ] **Step 2: Run to verify it fails**

Run: `source ~/android-dev/env.sh && ./gradlew :app:connectedDebugAndroidTest --tests "com.hamanpaul.healthintegrator.data.WorkoutExerciseDaoTest"`
Expected: FAIL (DAO methods unresolved → compile error).

- [ ] **Step 3: Add the three DAO methods to `WorkoutDao.kt`** (insert the methods; keep existing ones)
```kotlin
@Insert fun insertWorkoutExercise(we: WorkoutExerciseEntity): Long

@Query("SELECT * FROM workout_exercises WHERE workoutId = :id ORDER BY actionIndex")
fun exercisesForWorkout(id: Long): List<WorkoutExerciseEntity>

@Query("SELECT * FROM workout_sets WHERE workoutExerciseId = :weId ORDER BY setIndex")
fun setsForWorkoutExercise(weId: Long): List<WorkoutSetEntity>
```
(Add `import com.hamanpaul.healthintegrator.data.db.WorkoutExerciseEntity` if needed — same package, so not required.)

- [ ] **Step 4: Run to verify it passes**

Run: `source ~/android-dev/env.sh && ./gradlew :app:connectedDebugAndroidTest --tests "com.hamanpaul.healthintegrator.data.WorkoutExerciseDaoTest"`
Expected: PASS (2 tests).

- [ ] **Step 5: Commit**
```bash
git add app/src/main/java/com/hamanpaul/healthintegrator/data/db/WorkoutDao.kt \
        app/src/androidTest/java/com/hamanpaul/healthintegrator/data/WorkoutExerciseDaoTest.kt
git commit -m "feat(training): WorkoutExercise DAO + cascade/order instrumented test (P1)"
```

### Task P1.4: Repository additive methods (Action-aware create/add)

**Files:**
- Modify: `app/src/main/java/com/hamanpaul/healthintegrator/data/TrainingRepository.kt`
- Test: `app/src/androidTest/java/com/hamanpaul/healthintegrator/data/TrainingRepositoryActionTest.kt`

**Interfaces (add to `TrainingRepository`):**
- `fun createWorkout(startedAt: Long, scheduledDate: String, subject: String?, colorLabel: String? = null): Long` — inserts `WorkoutEntity(startedAt, finishedAt=null, note=null, name=subject, subject=subject, colorLabel=colorLabel, scheduledDate=scheduledDate)`.
- `fun addAction(workoutId: Long, exerciseId: String): Long` — `actionIndex` = `workoutDao.exercisesForWorkout(workoutId).size + 1`; inserts `WorkoutExerciseEntity(workoutId, exerciseId, actionIndex)`; returns new id.
- `fun actionsForWorkout(workoutId: Long): List<WorkoutExercise>` — maps entities + their sets (via `setsForWorkoutExercise`) to domain `WorkoutExercise`.
- `fun addSetToAction(workoutExerciseId: Long, workoutId: Long, exerciseId: String, set: WorkoutSet): Long` — inserts `WorkoutSetEntity` with `workoutExerciseId` set (and legacy `workoutId`/`exerciseId` populated for back-compat), `setIndex` computed fresh from `setsForWorkoutExercise(workoutExerciseId).size + 1`.

- [ ] **Step 1: Write the failing instrumented test** (build in-memory DB + repo)
```kotlin
package com.hamanpaul.healthintegrator.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hamanpaul.healthintegrator.data.db.AppDatabase
import com.hamanpaul.healthintegrator.training.model.WorkoutSet
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TrainingRepositoryActionTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: TrainingRepository
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    @Before fun setup() {
        db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java).allowMainThreadQueries().build()
        repo = TrainingRepository(db.exerciseDao(), db.workoutDao())
    }

    @After fun close() = db.close()

    @Test fun create_add_action_and_sets() {
        val wid = repo.createWorkout(startedAt = 1000, scheduledDate = "2026-06-13", subject = "腿日")
        val a1 = repo.addAction(wid, "squat")
        val a2 = repo.addAction(wid, "lunge")
        repo.addSetToAction(a1, wid, "squat", WorkoutSet("squat", 1, 60.0, 8, restSeconds = 90, completedAt = 1100))
        repo.addSetToAction(a1, wid, "squat", WorkoutSet("squat", 0, 65.0, 6, restSeconds = 90, completedAt = 1200))
        val actions = repo.actionsForWorkout(wid)
        assertEquals(2, actions.size)
        assertEquals("squat", actions[0].exerciseId)
        assertEquals(1, actions[0].actionIndex)
        assertEquals(2, actions[0].sets.size)
        assertEquals(2, actions[0].sets[1].setIndex) // setIndex computed fresh per action
        assertEquals(0, actions[1].sets.size)
    }
}
```

- [ ] **Step 2: Run to verify it fails**

Run: `source ~/android-dev/env.sh && ./gradlew :app:connectedDebugAndroidTest --tests "com.hamanpaul.healthintegrator.data.TrainingRepositoryActionTest"`
Expected: FAIL (repo methods unresolved).

- [ ] **Step 3: Add the repository methods** (full code — append to `TrainingRepository`, add imports for `WorkoutExercise`, `WorkoutExerciseEntity`)
```kotlin
import com.hamanpaul.healthintegrator.data.db.WorkoutExerciseEntity
import com.hamanpaul.healthintegrator.training.model.WorkoutExercise
// ...

fun createWorkout(startedAt: Long, scheduledDate: String, subject: String?, colorLabel: String? = null): Long =
    workoutDao.insertWorkout(
        WorkoutEntity(
            startedAt = startedAt, finishedAt = null, note = null, name = subject,
            subject = subject, colorLabel = colorLabel, scheduledDate = scheduledDate,
        ),
    )

fun addAction(workoutId: Long, exerciseId: String): Long {
    val index = workoutDao.exercisesForWorkout(workoutId).size + 1
    return workoutDao.insertWorkoutExercise(
        WorkoutExerciseEntity(workoutId = workoutId, exerciseId = exerciseId, actionIndex = index),
    )
}

fun addSetToAction(workoutExerciseId: Long, workoutId: Long, exerciseId: String, set: WorkoutSet): Long {
    val nextIndex = workoutDao.setsForWorkoutExercise(workoutExerciseId).size + 1
    return workoutDao.insertSet(
        WorkoutSetEntity(
            workoutId = workoutId, exerciseId = exerciseId, setIndex = nextIndex,
            weightKg = set.weightKg, reps = set.reps, restSeconds = set.restSeconds,
            fatigue = set.fatigue?.name, completedAt = set.completedAt,
            workoutExerciseId = workoutExerciseId,
        ),
    )
}

fun actionsForWorkout(workoutId: Long): List<WorkoutExercise> =
    workoutDao.exercisesForWorkout(workoutId).map { we ->
        WorkoutExercise(
            id = we.id, workoutId = we.workoutId, exerciseId = we.exerciseId, actionIndex = we.actionIndex,
            sets = workoutDao.setsForWorkoutExercise(we.id).map { it.toDomain() },
        )
    }
```
(Reuse existing private `WorkoutSetEntity.toDomain()` mapper in the file; `WorkoutSetEntity` import already present.)

- [ ] **Step 4: Run to verify it passes**

Run: `source ~/android-dev/env.sh && ./gradlew :app:connectedDebugAndroidTest --tests "com.hamanpaul.healthintegrator.data.TrainingRepositoryActionTest"`
Expected: PASS.

- [ ] **Step 5: Full P1 regression + commit**

Run: `source ~/android-dev/env.sh && ./gradlew :app:testDebugUnitTest :app:assembleDebug`
Expected: BUILD SUCCESSFUL, all unit tests green.
```bash
git add app/src/main/java/com/hamanpaul/healthintegrator/data/TrainingRepository.kt \
        app/src/androidTest/java/com/hamanpaul/healthintegrator/data/TrainingRepositoryActionTest.kt
git commit -m "feat(training): Action-aware repository create/addAction/addSet (P1)"
```

### Task P1.5: CHANGELOG + openspec change (P1 delta)

**Files:**
- Modify: `CHANGELOG.md` (`[Unreleased] > Added`)
- Create: `openspec/changes/2026-06-29-redesign-training-list-p1/` (proposal.md, tasks.md, specs/training-core/spec.md delta) — follow the format of existing archived changes under `openspec/changes/archive/`.

- [ ] **Step 1:** Add a CHANGELOG entry summarising P1 (WorkoutExercise layer, schedule/label cols, DB v3 destructive, carry-previous defaults; additive, UI unchanged).
- [ ] **Step 2:** Create the openspec change (proposal + tasks + `training-core` spec delta describing the new 3-level model). Run `openspec validate --strict` if available.
- [ ] **Step 3: Commit**
```bash
git add CHANGELOG.md openspec/changes/2026-06-29-redesign-training-list-p1/
git commit -m "docs(openspec): redesign-training-list P1 change + changelog"
```

---

# STAGE P2 — Calendar home + create-on-day  *(next pipeline run — detail when executed)*

Outline (each becomes bite-sized TDD when P2's pipeline runs):
- `CalendarMonth` pure logic: given a year-month + workouts (scheduledDate, colorLabel), produce a grid model (weeks × days, each day → list of (workoutId, colorLabel)). JVM-testable.
- `CalendarHome` composable: month grid + colored chips + month nav; `onDay(date)`.
- `DayView` composable: list of that day's workouts + empty-state "press to add" + FAB `onCreate(date)`.
- `CreateWorkout` composable: subject text + color picker + date(prefilled, editable) → `repo.createWorkout(...)` → Detail.
- `TrainingRoot` Screen graph: add `CalendarHome`, `DayView(date)`, `CreateWorkout(date)` states; make `CalendarHome` the start; keep `Detail` working off existing data. Replace `Home`/`New`.
- Tests: JVM for `CalendarMonth`; instrumented smoke for create→detail.

# STAGE P3 — Add-exercise + set-logging re-clone  *(next pipeline run — detail when executed)*

Outline:
- Refactor `Fatigue` enum → MoHot RPE bands (`WARM_UP, EASY_1_3, MODERATE_4_6, HARD_7_8, VERY_HARD_9, MAXIMAL_10` with display labels), keep internal RIR mapping for non-breaking garmin-export; update `FatigueChips`/`SetTableRow`.
- `SessionDetail` → use `repo.actionsForWorkout` (WorkoutExercise cards, duplicate-exercise allowed, action order); remove KCAL stat (keep Actions + Kg Volume).
- `ExercisePicker`: multi-add `+N` counter staying on list + allow duplicate adds (call `repo.addAction` each tap) + movement-pattern category browse (PUSH/PULL/LOWER LIMB/TRUNK + Core/Stabilizers via a new `MovementPattern` classifier over muscles, no images).
- `EditValue` screen: per-set stepper editor (reps/weight single-field+unit-toggle/rest/RPE) with `NewSetDefaults` carry-previous; remove rest stopwatch.
- Tests: JVM for RPE mapping + MovementPattern classifier + carry-previous wiring; instrumented for picker multi-add.

---

## Self-Review (P1)

- **Spec coverage (P1 portion):** WorkoutExercise middle entity ✓ (P1.2/1.3), action order ✓ (actionIndex), duplicate-exercise capable ✓ (separate rows), workout subject/color/scheduledDate ✓ (P1.2), carry-previous ✓ (P1.1), tonnage unchanged/KCAL-removal deferred to P3 ✓ (noted), migration = destructive (no data) ✓ (Global Constraints). RPE refactor + UI = P2/P3 (correctly deferred).
- **Placeholder scan:** P1 tasks contain full code + exact commands. P2/P3 are explicitly outlines for later pipeline runs (not placeholders within the executed stage).
- **Type consistency:** `WorkoutExerciseEntity` fields used consistently across P1.2/1.3/1.4; `addAction`/`addSetToAction`/`actionsForWorkout`/`createWorkout` signatures match between the Interfaces blocks and the implementation code; `SetDraft`/`NewSetDefaults.forNextSet` consistent in P1.1.
