# MoHot Training-List Redesign — P4 Polish / Hardening Plan

> REQUIRED SUB-SKILL: superpowers:subagent-driven-development. Steps use `- [ ]`.

**Goal:** Clear the non-blocking follow-up debt accumulated across P1–P3: make Action/Set index assignment atomic, kill the `actionsForWorkout` N+1, remove now-dead code (Calories / RestCountdown / SessionNaming / startWorkout / auto-countdown setting), and small UX polish (persist card expansion, EditValue null-rest + weight formatting, P2 double-`now` + day title). No new user features.

**Architecture:** Same app (Kotlin/Compose/Room 2.6.1). Pure/data changes JVM/instrumented-tested; UI polish build + emulator verified.

## Global Constraints
- compileSdk 36 / minSdk 26 / targetSdk 34. Before gradle/adb: `source ~/android-dev/env.sh && cd /home/paul_chen/prj_pri/health-integrator`. Emulator `emulator-5554` booted.
- JVM: `./gradlew :app:testDebugUnitTest`. Instrumented: `./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=<FQCN>`.
- Branch `feature/mohot-training-list-p4-polish`, never `main`. Update `CHANGELOG.md [Unreleased]`.
- No DB **schema** change (no new columns/version bump) — only DAO query/method additions.
- Every task must leave `./gradlew :app:testDebugUnitTest :app:assembleDebug` GREEN (run BOTH — a prior stage shipped a unit-test break because only assembleDebug was run).

---

### Task P4.1: Atomic index assignment + kill `actionsForWorkout` N+1

**Files:**
- Modify: `app/src/main/java/com/hamanpaul/healthintegrator/data/db/WorkoutDao.kt`
- Create: `app/src/main/java/com/hamanpaul/healthintegrator/data/db/ActionWithSets.kt`
- Modify: `app/src/main/java/com/hamanpaul/healthintegrator/data/TrainingRepository.kt`
- Test: `app/src/androidTest/java/com/hamanpaul/healthintegrator/data/AtomicIndexTest.kt`

**Interfaces (Produces):** `WorkoutDao` gains atomic `insertActionNext`/`insertSetNext` (@Transaction, MAX+1) and `actionsWithSets` (@Relation, one query). `TrainingRepository.addAction`/`addSetToAction`/`actionsForWorkout` re-route to them (signatures UNCHANGED).

- [ ] **Step 1: failing instrumented test** `AtomicIndexTest.kt` (in-memory DB + repo, like `TrainingRepositoryActionTest`):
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
class AtomicIndexTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: TrainingRepository
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()
    @Before fun setup() {
        db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java).allowMainThreadQueries().build()
        repo = TrainingRepository(db.exerciseDao(), db.workoutDao())
    }
    @After fun close() = db.close()
    @Test fun action_and_set_indices_are_sequential_via_max_plus_one() {
        val wid = repo.createWorkout(1000, "2026-06-13", "腿")
        val a1 = repo.addAction(wid, "squat")
        val a2 = repo.addAction(wid, "squat")  // duplicate exercise
        val acts = repo.actionsForWorkout(wid)
        assertEquals(listOf(1, 2), acts.map { it.actionIndex })
        repo.addSetToAction(a1, wid, "squat", WorkoutSet("squat", 0, 0.0, 10, completedAt = 1))
        repo.addSetToAction(a1, wid, "squat", WorkoutSet("squat", 0, 5.0, 8, completedAt = 2))
        val sets = repo.actionsForWorkout(wid).first { it.id == a1 }.sets
        assertEquals(listOf(1, 2), sets.map { it.setIndex })
        assertEquals(0, repo.actionsForWorkout(wid).first { it.id == a2 }.sets.size)
    }
}
```
- [ ] **Step 2:** run instrumented → PASS already? It may pass on the current `.size+1` impl. That's fine — this test PINS the contract; proceed to refactor and keep it green. (If you want a true red, temporarily is unnecessary — the refactor is behavior-preserving.) Run it once to confirm it passes against current code OR fails to compile (it references existing methods, so it should compile+pass). Either way, proceed.
- [ ] **Step 3: implement.** In `WorkoutDao.kt` add (interface default methods + `@Transaction` are supported by Room 2.6.1):
```kotlin
@Query("SELECT COALESCE(MAX(actionIndex), 0) + 1 FROM workout_exercises WHERE workoutId = :workoutId")
fun nextActionIndex(workoutId: Long): Int

@Transaction
fun insertActionNext(workoutId: Long, exerciseId: String): Long =
    insertWorkoutExercise(
        WorkoutExerciseEntity(workoutId = workoutId, exerciseId = exerciseId, actionIndex = nextActionIndex(workoutId)),
    )

@Query("SELECT COALESCE(MAX(setIndex), 0) + 1 FROM workout_sets WHERE workoutExerciseId = :weId")
fun nextSetIndex(weId: Long): Int

@Transaction
fun insertSetNext(s: WorkoutSetEntity): Long =
    insertSet(s.copy(setIndex = nextSetIndex(s.workoutExerciseId!!)))

@androidx.room.Transaction
@Query("SELECT * FROM workout_exercises WHERE workoutId = :id ORDER BY actionIndex")
fun actionsWithSets(id: Long): List<ActionWithSets>
```
Create `ActionWithSets.kt`:
```kotlin
package com.hamanpaul.healthintegrator.data.db

import androidx.room.Embedded
import androidx.room.Relation

data class ActionWithSets(
    @Embedded val action: WorkoutExerciseEntity,
    @Relation(parentColumn = "id", entityColumn = "workoutExerciseId")
    val sets: List<WorkoutSetEntity>,
)
```
In `TrainingRepository.kt` re-route (keep signatures):
- `addAction` → `workoutDao.insertActionNext(workoutId, exerciseId)`.
- `addSetToAction` → build the `WorkoutSetEntity` (workoutExerciseId set, setIndex placeholder 0) and call `workoutDao.insertSetNext(entity)`.
- `actionsForWorkout` → `workoutDao.actionsWithSets(workoutId).map { WorkoutExercise(it.action.id, it.action.workoutId, it.action.exerciseId, it.action.actionIndex, it.sets.sortedBy { s -> s.setIndex }.map { s -> s.toDomain() }) }`.
- [ ] **Step 4:** run `AtomicIndexTest` instrumented + the existing `TrainingRepositoryActionTest` + `UpdateSetTest` (all via `-P...class=`) → PASS. Then `./gradlew :app:testDebugUnitTest :app:assembleDebug` → green.
- [ ] **Step 5: commit** — `refactor(training): atomic Action/Set index + @Relation actionsWithSets (P4)`.

---

### Task P4.2: Remove dead code (Calories / RestCountdown / SessionNaming / startWorkout / auto-countdown setting)

**Confirmed dead (grep): `Calories`, `RestCountdown`, `SessionNaming` are referenced only by their own file + test; `startWorkout` has zero callers. The auto-countdown setting (`autoRestCountdown`/`defaultRestSeconds` in TrainingPrefs, the toggle in SettingsScreen, `autoCountdown`/`defaultRest` state in TrainingRoot) is UI-inert after the stopwatch removal.**

- [ ] Delete files: `training/calc/Calories.kt`, `training/calc/CaloriesTest.kt`, `training/calc/RestCountdown.kt`, `training/calc/RestCountdownTest.kt`, `training/session/SessionNaming.kt`, `training/session/SessionNamingTest.kt`.
- [ ] Remove `fun startWorkout(...)` from `TrainingRepository.kt` (verify zero callers first with grep; if any remain, stop).
- [ ] Remove the auto-countdown setting end-to-end: in `settings/TrainingPrefs.kt` delete `autoRestCountdownEnabled`/`setAutoRestCountdown`/`defaultRestSeconds`/`setDefaultRestSeconds` (+ their keys); in `ui/training/SettingsScreen.kt` remove the auto-countdown toggle row + the `autoCountdown`/`onAutoCountdown` params; in `ui/training/TrainingRoot.kt` remove `autoCountdown`/`defaultRest` state, their `LaunchedEffect` reads, and the `SettingsScreen(... autoCountdown=..., onAutoCountdown=...)` args. Adjust `SettingsScreen`'s signature + its `TrainingRoot` call site to match.
- [ ] If `app/src/androidTest/.../settings/TrainingPrefsTest.kt` tests the removed accessors, remove those test cases (keep the rest).
- [ ] LEAVE `bodyweight`/`met` prefs + their Settings fields in place for now (out of scope; note in report). LEAVE `Locations`/location CRUD (still used).
- [ ] `./gradlew :app:testDebugUnitTest :app:assembleDebug` GREEN; also run the instrumented `TrainingPrefsTest` via `-P...class=` → PASS.
- [ ] **commit** — `chore(training): remove dead Calories/RestCountdown/SessionNaming/startWorkout + auto-countdown setting (P4)`.

---

### Task P4.3: UX polish (persist expansion; EditValue null-rest + weight fmt; P2 double-now + day title)

**Files:** `ui/training/SessionDetailScreen.kt`, `ui/training/TrainingRoot.kt`, `ui/training/EditValue.kt`.

- [ ] **Persist card expansion across navigation:** hoist `expanded: Long?` out of `SessionDetailScreen` into `TrainingRoot` (`var expandedAction by remember { mutableStateOf<Long?>(null) }`); pass `expanded = expandedAction` + `onToggle = { id -> expandedAction = if (expandedAction == id) null else id }` into SessionDetailScreen (replace its internal `expanded` state with these params). So returning from EditValue/Picker keeps the open card open.
- [ ] **EditValue null-rest:** if `initialRest == null` and the user never changes the rest stepper, pass back `null` (not 0). Implement: track the displayed rest as an `Int` seeded from `initialRest ?: 0` plus a `restTouched` flag set true on any −/+; `onConfirm` passes `if (!restTouched && initialRest == null) null else restValue`.
- [ ] **EditValue weight display:** render the weight value trimmed (drop trailing `.0`) — add a small local `fmt(d: Double) = if (d == d.toLong().toDouble()) d.toLong().toString() else d.toString()` and use it for the weight readout (value passed to `onConfirm` stays the precise kg).
- [ ] **P2 double-`now` (TrainingRoot Create):** compute `val now = System.currentTimeMillis()` once in the `Create` 建立 handler and use it for both `repo.createWorkout(startedAt = now, ...)` and the `startedAt = now` session var.
- [ ] **Day/Create title:** in TrainingRoot top-bar title, for `Screen.Day`/`Screen.Create` show the date (`s.date.toString()`) instead of the stale `sessionName`; keep `Detail/Picker/Edit/History/Settings` titles as-is (sessionName) and `Calendar` = "重訓".
- [ ] `./gradlew :app:assembleDebug` GREEN. Then emulator smoke: install, open 重訓 → create a workout → add an exercise → expand its card → tap a set → EditValue → 取消 → confirm the card is STILL expanded; capture `/tmp/sdd-mohot/p4-expanded.png`, resize + READ to confirm expansion persisted + Day title shows a date. Report what you saw.
- [ ] **commit** — `fix(training-ui): persist card expansion, EditValue null-rest+fmt, dedupe now, day-date title (P4)`.

---

### Task P4.4: CHANGELOG + openspec + CLAUDE.md tracker → v3

- [ ] `CHANGELOG.md [Unreleased] > Added` (or a new `### Changed`/`### Removed`): one entry for the P4 polish (atomic index + @Relation, dead-code removal, UX polish).
- [ ] OpenSpec change `2026-06-30-training-list-polish` modifying `training-core`: `## REMOVED Requirements` for `### Requirement: Per-session estimated calories from bodyweight and MET` (calories feature fully removed) and `### Requirement: Manual rest entry with optional auto-countdown default off` (auto-countdown removed — if rest is still manually entered per-set, instead MODIFY it to drop the auto-countdown clause; choose REMOVE only if the requirement no longer holds). Validate `openspec validate --strict`.
- [ ] Update `CLAUDE.md` "里程碑進度" / training section to reflect training-core **v3** (calendar-first home + Action model + RPE + multi-add; PRs #10–#12 + this polish). Keep it factual + concise; this is the repo project-tracker.
- [ ] **commit** — `docs: P4 polish changelog + openspec + CLAUDE.md v3 tracker`.

---

## Self-Review
- Coverage: atomicity ✓(P4.1), N+1 ✓(P4.1 @Relation), dead code ✓(P4.2), expansion-persist + EditValue + P2 nits ✓(P4.3), docs ✓(P4.4).
- Risk: P4.2 is the highest-ripple (prefs/Settings/TrainingRoot signatures) — must run BOTH unit + assemble + the instrumented TrainingPrefsTest. P4.1 default-method `@Transaction` requires Room 2.6.1 (present). No DB schema/version change anywhere.
- Types: `insertActionNext`/`insertSetNext`/`actionsWithSets`/`ActionWithSets` consistent P4.1; `expandedAction` hoist keeps `SessionDetailScreen`'s `ExerciseCard` expanded/onToggle contract; `SettingsScreen` signature change matches its only call site (TrainingRoot).
