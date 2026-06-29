# MoHot Training-List Redesign — Stage P3 (add-exercise + set-logging re-clone) Plan

> REQUIRED SUB-SKILL: superpowers:subagent-driven-development. Steps use `- [ ]`.

**Goal:** Wire the training UI to the P1 Action model and finish the MoHot operation-logic clone: SessionDetail renders `WorkoutExercise(Action)` cards (duplicate exercises allowed, ordered), exercise picker multi-adds with a `+N` counter + movement-pattern browse, a dedicated EditValue stepper edits a set, effort uses MoHot RPE bands, and the KCAL stat + rest stopwatch are removed.

**Architecture:** Compose, state in `TrainingRoot` (no ViewModel/nav-lib). Builds on P1 (`WorkoutExercise`/`addAction`/`addSetToAction`/`actionsForWorkout`) and P2 (calendar nav). Pure logic JVM-tested; UI build + emulator-screenshot verified.

## Global Constraints
- compileSdk 36 / minSdk 26 / targetSdk 34. Before gradle/adb: `source ~/android-dev/env.sh && cd /home/paul_chen/prj_pri/health-integrator`. Emulator `emulator-5554` booted.
- JVM: `./gradlew :app:testDebugUnitTest`. Instrumented: `./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=<FQCN>` (NOT `--tests`).
- Branch `feature/mohot-training-list-p3`, never `main`. Update `CHANGELOG.md [Unreleased]`.
- `Fatigue` is LOCAL-only (NOT in garmin export — verified). Renaming its entries is safe; repo parses with `runCatching { Fatigue.valueOf(it) }.getOrNull()` so old stored names degrade to null (pre-release, no real data).
- Keep `garmin-strength/v1` / `health-bodycomp/v1` contracts unchanged.

---

### Task P3.1: `Fatigue` enum → MoHot RPE bands (pure + auto-adapting UI)

**Files:**
- Modify: `app/src/main/java/com/hamanpaul/healthintegrator/training/model/Fatigue.kt`
- Modify: `app/src/main/java/com/hamanpaul/healthintegrator/training/calc/NewSetDefaults.kt` (one ref: `Fatigue.WARMUP` → `Fatigue.WARM_UP`)
- Test: `app/src/test/java/com/hamanpaul/healthintegrator/training/model/FatigueRpeTest.kt`

**Interfaces (Produces):** `Fatigue` keeps its type name (the per-set effort field) but its entries become the 6 MoHot RPE bands. `FatigueChips` (iterates `Fatigue.entries`) and `SetTableRow` (uses `.label`) auto-adapt. `rir` retained for continuity (nominal; not exported).

- [ ] **Step 1: failing test** `FatigueRpeTest.kt`:
```kotlin
package com.hamanpaul.healthintegrator.training.model

import org.junit.Assert.assertEquals
import org.junit.Test

class FatigueRpeTest {
    @Test fun six_rpe_bands_in_order_with_labels() {
        val e = Fatigue.entries
        assertEquals(6, e.size)
        assertEquals(listOf("Warm-Up", "1–3 Easy", "4–6 Moderate", "7–8 Hard", "9 Very Hard", "10 Maximal"), e.map { it.label })
        assertEquals(Fatigue.WARM_UP, e.first())
        assertEquals(Fatigue.MAXIMAL, e.last())
    }
}
```
- [ ] **Step 2:** run `./gradlew :app:testDebugUnitTest --tests "com.hamanpaul.healthintegrator.training.model.FatigueRpeTest"` → FAIL.
- [ ] **Step 3:** implement `Fatigue.kt`:
```kotlin
package com.hamanpaul.healthintegrator.training.model

/** MoHot RPE 強度量表（6 段）。只存本地，不進 garmin-strength。rir 為粗略對應（未匯出）。 */
enum class Fatigue(val label: String, val rir: Int) {
    WARM_UP("Warm-Up", 5),
    EASY("1–3 Easy", 4),
    MODERATE("4–6 Moderate", 3),
    HARD("7–8 Hard", 2),
    VERY_HARD("9 Very Hard", 1),
    MAXIMAL("10 Maximal", 0),
}
```
Then in `NewSetDefaults.kt` change `Fatigue.WARMUP` → `Fatigue.WARM_UP`.
- [ ] **Step 4:** run the test → PASS. Then `./gradlew :app:assembleDebug` → BUILD SUCCESSFUL (FatigueChips/SetTableRow compile against the new entries). Also run `./gradlew :app:testDebugUnitTest` (NewSetDefaultsTest still green — it asserts `Fatigue.WARM_UP` now; if that test hard-codes `WARMUP` it will fail to compile → it lives in plan P1, update the reference there too: the test asserts `Fatigue.WARM_UP`).
- [ ] **Step 5: commit** — `feat(training): MoHot RPE bands replace RIR fatigue scale (P3)`.

---

### Task P3.2: `MovementPattern` classifier (pure JVM)

**Files:**
- Create: `app/src/main/java/com/hamanpaul/healthintegrator/training/library/MovementPattern.kt`
- Test: `app/src/test/java/com/hamanpaul/healthintegrator/training/library/MovementPatternTest.kt`

**Interfaces (Produces):** `enum class MovementPattern(val label: String) { PUSH("推"), PULL("拉"), LOWER_LIMB("下肢"), CORE("核心"), OTHER("其他") }` + `object : fun classify(exercise: Exercise): MovementPattern`. Rules (ordered): if `force == "pull"` → PULL; if `force == "push"` → PUSH; else if any primaryMuscle in leg-set (quadriceps/hamstrings/glutes/calves/adductors/abductors) → LOWER_LIMB; else if "abdominals" → CORE; else OTHER. `val ALL = listOf(PUSH, PULL, LOWER_LIMB, CORE, OTHER)`.

- [ ] **Step 1: failing test:**
```kotlin
package com.hamanpaul.healthintegrator.training.library

import com.hamanpaul.healthintegrator.training.model.Exercise
import org.junit.Assert.assertEquals
import org.junit.Test

class MovementPatternTest {
    private fun ex(force: String?, primary: List<String>) = Exercise(
        id = "x", name = "x", nameZh = "x", family = "腿", category = null,
        primaryMuscles = primary, secondaryMuscles = emptyList(), equipment = null,
        mechanic = null, level = null, force = force, instructions = emptyList(),
    )
    @Test fun force_drives_push_pull() {
        assertEquals(MovementPattern.PUSH, MovementPattern.classify(ex("push", listOf("chest"))))
        assertEquals(MovementPattern.PULL, MovementPattern.classify(ex("pull", listOf("lats"))))
    }
    @Test fun legs_and_core_by_muscle_when_no_force() {
        assertEquals(MovementPattern.LOWER_LIMB, MovementPattern.classify(ex(null, listOf("quadriceps"))))
        assertEquals(MovementPattern.CORE, MovementPattern.classify(ex(null, listOf("abdominals"))))
        assertEquals(MovementPattern.OTHER, MovementPattern.classify(ex(null, listOf("shoulders"))))
    }
}
```
- [ ] **Step 2:** run → FAIL.
- [ ] **Step 3: implement** `MovementPattern.kt`:
```kotlin
package com.hamanpaul.healthintegrator.training.library

import com.hamanpaul.healthintegrator.training.model.Exercise

enum class MovementPattern(val label: String) {
    PUSH("推"), PULL("拉"), LOWER_LIMB("下肢"), CORE("核心"), OTHER("其他");

    companion object {
        val ALL = listOf(PUSH, PULL, LOWER_LIMB, CORE, OTHER)
        private val LEGS = setOf("quadriceps", "hamstrings", "glutes", "calves", "adductors", "abductors")

        fun classify(exercise: Exercise): MovementPattern {
            when (exercise.force?.lowercase()) {
                "pull" -> return PULL
                "push" -> return PUSH
            }
            val m = exercise.primaryMuscles.map { it.lowercase() }.toSet()
            return when {
                m.any { it in LEGS } -> LOWER_LIMB
                "abdominals" in m -> CORE
                else -> OTHER
            }
        }
    }
}
```
- [ ] **Step 4:** run → PASS.
- [ ] **Step 5: commit** — `feat(training): MovementPattern classifier for exercise browse (P3)`.

---

### Task P3.3: Repository `updateSet` + DAO (instrumented)

**Files:**
- Modify: `app/src/main/java/com/hamanpaul/healthintegrator/data/db/WorkoutDao.kt`
- Modify: `app/src/main/java/com/hamanpaul/healthintegrator/data/TrainingRepository.kt`
- Test: `app/src/androidTest/java/com/hamanpaul/healthintegrator/data/UpdateSetTest.kt`

**Interfaces (Produces):**
- DAO: `@Query("UPDATE workout_sets SET reps = :reps, weightKg = :weightKg, restSeconds = :restSeconds, fatigue = :fatigue WHERE id = :setId") fun updateSetValues(setId: Long, reps: Int, weightKg: Double, restSeconds: Int?, fatigue: String?)`
- Repo: `fun updateSet(setId: Long, reps: Int, weightKg: Double, restSeconds: Int?, fatigue: Fatigue?)` → `workoutDao.updateSetValues(setId, reps, weightKg, restSeconds, fatigue?.name)`.

- [ ] **Step 1: failing instrumented test** `UpdateSetTest.kt` — create workout+action, addSetToAction, then updateSet, assert via setsForWorkoutExercise the new values. (Mirror `TrainingRepositoryActionTest` setup: in-memory DB + repo.)
```kotlin
package com.hamanpaul.healthintegrator.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hamanpaul.healthintegrator.data.db.AppDatabase
import com.hamanpaul.healthintegrator.training.model.Fatigue
import com.hamanpaul.healthintegrator.training.model.WorkoutSet
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class UpdateSetTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: TrainingRepository
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()
    @Before fun setup() {
        db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java).allowMainThreadQueries().build()
        repo = TrainingRepository(db.exerciseDao(), db.workoutDao())
    }
    @After fun close() = db.close()
    @Test fun update_set_changes_values() {
        val wid = repo.createWorkout(1000, "2026-06-13", "腿")
        val aid = repo.addAction(wid, "squat")
        val sid = repo.addSetToAction(aid, wid, "squat", WorkoutSet("squat", 1, 0.0, 10, restSeconds = 30, completedAt = 1))
        repo.updateSet(sid, reps = 8, weightKg = 60.0, restSeconds = 90, fatigue = Fatigue.HARD)
        val s = repo.actionsForWorkout(wid).single().sets.single()
        assertEquals(8, s.reps); assertEquals(60.0, s.weightKg, 0.0); assertEquals(90, s.restSeconds); assertEquals(Fatigue.HARD, s.fatigue)
    }
}
```
- [ ] **Step 2:** run via `-P...class=com.hamanpaul.healthintegrator.data.UpdateSetTest` → FAIL.
- [ ] **Step 3:** add the DAO query + repo method (above).
- [ ] **Step 4:** run → PASS.
- [ ] **Step 5: commit** — `feat(training): repository updateSet for per-set editing (P3)`.

---

### Task P3.4: `EditValue` screen (Compose, standalone)

**Files:**
- Create: `app/src/main/java/com/hamanpaul/healthintegrator/ui/training/EditValue.kt`

**Interface:** `@Composable fun EditValue(initialReps: Int, initialWeightKg: Double, initialRest: Int?, initialFatigue: Fatigue?, unit: WeightUnit, onConfirm: (reps: Int, weightKg: Double, rest: Int?, fatigue: Fatigue?) -> Unit, onCancel: () -> Unit)`.

**Spec:** Column(16.dp): a "次數 reps" row with a value + `−`/`+` steppers (±1, floor 0); a "重量 (${unit.label})" row showing `unit.displayFromKg(weightKg)` with `−`/`+` (±1 unit; convert via `unit.toKg`); a "休息 (秒)" row with `−`/`+` (±5, floor 0); `FatigueChips(fatigue, onSelect)` for RPE; a `Button("確定")` → `onConfirm(reps, weightKg, rest, fatigue)`; a `TextButton("取消")` → `onCancel()`. Keep state in `remember(initial...)`. Mirror existing Compose idioms. (No stopwatch button — rest stored as a number only.)

- [ ] Create `EditValue.kt` per spec. (Reuse `WeightUnit`, `Fatigue`, `FatigueChips`.)
- [ ] `./gradlew :app:assembleDebug` → SUCCESSFUL (unused until P3.6).
- [ ] commit — `feat(training-ui): EditValue per-set stepper editor (P3)`.

---

### Task P3.5: `ExercisePicker` — multi-add `+N` + movement-pattern browse

**Files:**
- Modify: `app/src/main/java/com/hamanpaul/healthintegrator/ui/training/ExercisePicker.kt`

**Spec (read the current file first — it has search + 7-family accordion + `onPick`):**
- Change the callback contract from `onPick: (Exercise) -> Unit` (single, returns) to `onAdd: (Exercise) -> Unit` that the caller wires to `repo.addAction` and that does NOT navigate away — the picker STAYS on the list. Track an in-screen `addedCount: Map<String, Int>` (exerciseId → times added this visit); each row's trailing button shows `"＋"` when 0 else `"+N"`; tapping calls `onAdd(ex)` and increments (duplicates allowed). Add a top-bar/footer `TextButton("完成")` calling a new `onDone: () -> Unit` to return to Detail.
- Add a third browse mode alongside search + family: a `MovementPattern` segmented/row selector (`MovementPattern.ALL`, label in zh) that, when chosen, lists exercises whose `MovementPattern.classify(ex)` matches. Source the full exercise list from a new `repo.allExercises()` (add it: `@Query("SELECT * FROM exercises ORDER BY nameZh") fun all(): List<ExerciseEntity>` + repo `fun allExercises(): List<Exercise>`), classify in-memory. (Search and family browse stay as-is.)
- New interface: `@Composable fun ExercisePicker(repo: TrainingRepository, onAdd: (Exercise) -> Unit, onDone: () -> Unit)`.

- [ ] Add `repo.allExercises()` + DAO `all()`.
- [ ] Rework `ExercisePicker` per spec (multi-add counter, stays on list, movement-pattern browse, 完成 button).
- [ ] `./gradlew :app:assembleDebug` → SUCCESSFUL. (TrainingRoot still references the old `ExercisePicker(repo){...}` 2-arg form — it will FAIL to compile until P3.6 updates the call site. To keep this task's build green, ALSO update the TrainingRoot `Screen.Picker ->` call site minimally in this task: `ExercisePicker(repo, onAdd = { ex -> scope.launch { withContext(Dispatchers.IO) { workoutId?.let { repo.addAction(it, ex.id) } } } }, onDone = { screen = Screen.Detail })`. This is the only TrainingRoot change here; the SessionDetail reload on return is handled in P3.6.)
- [ ] commit — `feat(training-ui): multi-add +N picker + movement-pattern browse (P3)`.

---

### Task P3.6: SessionDetail → Action model; remove KCAL/stopwatch; wire EditValue; emulator verify

**Files:**
- Modify: `app/src/main/java/com/hamanpaul/healthintegrator/ui/training/SessionDetailScreen.kt`
- Modify: `app/src/main/java/com/hamanpaul/healthintegrator/ui/training/TrainingRoot.kt`
- (Use existing `components/ExerciseCard.kt`, `SetTableRow.kt`.)

**Spec — SessionDetailScreen (read the current file first):**
- Drop the `exercises: List<Exercise>` param. Internally load the Action model:
  - state `actions: List<WorkoutExercise>`, `exMeta: Map<String, Exercise>`, `expanded: Long?` (expanded ACTION id).
  - `fun reload()` (IO): `actions = repo.actionsForWorkout(workoutId)`; `exMeta = repo.exercisesByIds(actions.map { it.exerciseId }.distinct()).associateBy { it.id }`. Call in `LaunchedEffect(workoutId)`.
- Render one `ExerciseCard` per `action` (ordered by actionIndex), titled from `exMeta[action.exerciseId]` (fallback to a stub Exercise with nameZh=exerciseId), sets = `action.sets`, `expanded = expanded == action.id`, `onToggle = { expanded = if (expanded == action.id) null else action.id }`.
- Inside the card's set table: render each existing set as a **tappable** read-only `SetTableRow` → on tap, set `editingSet = it` (a `WorkoutSet?` state) to open the EditValue screen via a callback `onEditSet(set)` hoisted to TrainingRoot (see below) — OR keep EditValue as a local overlay. SIMPLEST: hoist editing to TrainingRoot: add `onEditSet: (WorkoutExercise, WorkoutSet) -> Unit` param; tapping a set row calls it.
- "＋ 加組" per card: compute `NewSetDefaults.forNextSet(action.sets)` and `repo.addSetToAction(action.id, workoutId, action.exerciseId, WorkoutSet(action.exerciseId, 0, draft.weightKg, draft.reps, restSeconds = draft.restSeconds, fatigue = draft.fatigue, completedAt = System.currentTimeMillis()))` guarded by an `adding` boolean (set true before, false in `finally`) to avoid double-tap races; then `reload()`.
- Stats row: keep TWO StatCols only — "動作數" = `actions.size`, "訓練量KG" = `Tonnage.session(actions.flatMap { it.sets })`. **REMOVE the KCAL StatCol** and its `Calories`/`bodyweight`/`met` state.
- **Remove the rest stopwatch**: delete `restStartAt`/`restTotal`/`remaining` state, the countdown `LaunchedEffect`, and the "休息中" banner. (Rest is stored per set only.)
- Keep bottom `＋ 動作` (onPickExercise) + `結束` (finish: `repo.finishWorkout(...)` + garmin export unchanged) when `editable`.

**Spec — TrainingRoot:**
- Remove `sessionExercises` state and its uses. `openWorkout(id)`: load workout header only; set `workoutId/startedAt/finishedAt/sessionName/editable`; `screen = Detail` (SessionDetail loads its own actions). Remove the `exercisesByIds` preload.
- `Create` flow: unchanged except drop `sessionExercises = emptyList()`.
- `Screen.Picker ->` (from P3.5): `ExercisePicker(repo, onAdd = { ex -> scope.launch { withContext(Dispatchers.IO) { workoutId?.let { repo.addAction(it, ex.id) } } } }, onDone = { screen = Screen.Detail })`.
- `SessionDetailScreen(...)`: drop `exercises`; add `onEditSet = { _, set -> editingSet = set; screen = Screen.Edit }` and keep `onPickExercise/onHistory/onFinish`.
- Add `Screen` state `data object Edit : Screen` + `var editingSet by remember { mutableStateOf<WorkoutSet?>(null) }`. `Screen.Edit ->` render `EditValue(initialReps = editingSet.reps, initialWeightKg = editingSet.weightKg, initialRest = editingSet.restSeconds, initialFatigue = editingSet.fatigue, unit = unit, onConfirm = { reps, w, rest, fat -> scope.launch { withContext(Dispatchers.IO) { editingSet?.let { repo.updateSet(it.id, reps, w, rest, fat) } }; screen = Screen.Detail } }, onCancel = { screen = Screen.Detail })`. NOTE: `WorkoutSet` has no `id` field currently — add `val id: Long = 0L` to the `WorkoutSet` domain model and map it in `WorkoutSetEntity.toDomain()` (so EditValue can call `updateSet(id,...)`). This is a small additive change; include it here.
- Back nav: `Edit -> Detail`. Title for Edit/Picker = sessionName.

**Verify (emulator) — full P3 flow:**
- [ ] `./gradlew :app:assembleDebug` → SUCCESSFUL.
- [ ] `adb install -r .../app-debug.apk`; open app → 重訓 tab → tap a day → ＋ → create a workout → in SessionDetail tap `＋ 動作` → in the picker, **add the SAME exercise twice (see +1 → +2)** + add one more, tap 完成 → back in Detail confirm **two separate cards for the duplicated exercise** + the third; expand a card, `＋ 加組` twice (carry-previous), tap a set row → EditValue, change reps/weight/RPE, 確定 → confirm the set updated and "訓練量KG" stat recalculated; confirm **NO KCAL stat** and **no 休息中 banner**.
- [ ] Capture: `/tmp/sdd-mohot/p3-picker.png` (showing +N), `/tmp/sdd-mohot/p3-detail.png` (duplicate cards + 2 stats), `/tmp/sdd-mohot/p3-edit.png` (EditValue), `/tmp/sdd-mohot/p3-after.png` (updated set). Resize (`ffmpeg -vf scale=800:-1`) + READ each to confirm; report what each shows.
- [ ] commit — `feat(training-ui): SessionDetail on Action model, EditValue, remove KCAL/stopwatch (P3)`.

---

### Task P3.7: CHANGELOG + openspec change (P3) + dead-code cleanup

- [ ] Remove now-dead `ui/training/HomeScreen.kt` and `ui/training/NewSessionScreen.kt` (UI-unreferenced since P2) and the unused `repo.startWorkout` IF nothing references it (grep first; if `GarminStrengthExport` or tests use it, leave it). Build must stay green.
- [ ] `CHANGELOG.md [Unreleased] > Added` entry for P3 (RPE bands, MovementPattern browse, multi-add +N picker, EditValue, SessionDetail on Action model, KCAL/stopwatch removed, updateSet).
- [ ] Create openspec change `2026-06-29-redesign-training-list-logging` (proposal + tasks `[x]` + `training-core` delta: ADDED multi-add/duplicate-cards, movement-pattern browse, per-set EditValue, RPE bands; MODIFIED stats to drop KCAL, effort scale RIR→RPE). `openspec validate --strict`.
- [ ] commit — `docs(openspec): redesign-training-list P3 logging change + changelog`.

---

## Self-Review
- Spec coverage: RPE bands ✓(P3.1), movement-pattern browse ✓(P3.2/P3.5), per-set edit ✓(P3.3/P3.4/P3.6), multi-add +N + duplicate cards ✓(P3.5/P3.6), SessionDetail on Action model ✓(P3.6), KCAL removed ✓(P3.6), stopwatch removed ✓(P3.6), carry-previous new set ✓(P3.6 via NewSetDefaults).
- Carry-forward from P1 review: `adding` guard added in P3.6 add-set (serializes index compute); `actionsForWorkout` N+1 left as-is (tiny per-workout cardinality) — acceptable, noted.
- Types: `Fatigue` RPE entries consistent (P3.1 ↔ NewSetDefaults ↔ EditValue/FatigueChips); `repo.updateSet`/`addAction`/`addSetToAction`/`actionsForWorkout`/`allExercises` signatures consistent across tasks; `WorkoutSet.id` added (P3.6) used by EditValue; `ExercisePicker(repo, onAdd, onDone)` matches the TrainingRoot call site.
