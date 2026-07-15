## Context

Read-only audit at base `7042ecf` confirms the gaps described in issues #26/#30:

- `WorkoutDao` has insert/read/update-set queries but no guarded child mutation or delete APIs. Room already has workout→Action and workout/Action→Set `ON DELETE CASCADE`, so this change needs no entity/schema/version change.
- `TrainingRepository.addAction`、`addSetToAction`、`updateSet` directly call unguarded DAO APIs. `SessionDetailScreen` hides add/finish for finished workouts, but every set row remains wrapped in a clickable modifier even when `editable=false`.
- `CalendarHome`/`DayView` load only when month/date changes; returning after a mutation does not create an explicit reload key.
- `Locations.rename` and its JVM test exist, but training settings expose only add/delete. `TrainingPrefs` has no user reset, and its library seed version shares the same DataStore.
- `SettingsStore.load()` depends on both DataStore host metadata and encrypted password, but there is no clear API. `BodyCompSyncWorker` currently schedules the next daily work even when settings are null, which would re-arm after a reset.
- Garmin strength export is an external SMB drop with no recall protocol or local export ledger.

The contract must close user-visible CRUD without expanding into a Room migration, navigation/ViewModel rewrite, picker/Health Connect work, or remote recall design.

## Goals / Non-Goals

**Goals:**

- Make every child mutation transactionally lifecycle-safe and return an explicit result.
- Complete workout metadata/delete and Action/Set delete with deterministic compaction and cascade behavior.
- Prevent finished child writes at both UI and DAO boundaries while still allowing whole-workout delete.
- Make refresh explicit after successful mutations.
- Complete location rename and two reset paths without losing the exercise seed sentinel or leaving SMB work armed.
- Define RED tests, manual CRUD coverage, and non-overlapping worker ownership before implementation.

**Non-Goals:**

- No Room entity/schema/version/migration changes.
- No Action reorder/replace, exercise catalog CRUD, picker behavior, Health Connect reading/sync-data CRUD, or remote SMB/Garmin recall.
- No Flow/ViewModel/navigation rewrite; synchronous DAO calls remain dispatched off the main thread by existing coroutine boundaries.
- No export-history column, export-success inference, or secret logging.

## Decisions

### 1. One public mutation result shape

Add `com.hamanpaul.healthintegrator.data.TrainingMutationResult` with this exact source contract:

```kotlin
sealed interface TrainingMutationResult<out T> {
    data class Applied<T>(val value: T) : TrainingMutationResult<T>
    data object NotFound : TrainingMutationResult<Nothing>
    data object FinishedWorkout : TrainingMutationResult<Nothing>
    data class Failed(val cause: Throwable) : TrainingMutationResult<Nothing>
}

data class WorkoutMetadataUpdate(
    val subject: String,
    val colorLabel: String,
    val scheduledDate: String,
)
```

Repository mutation APIs become:

```kotlin
fun updateWorkoutMetadata(workoutId: Long, update: WorkoutMetadataUpdate): TrainingMutationResult<Unit>
fun deleteWorkout(workoutId: Long): TrainingMutationResult<Unit>
fun addAction(workoutId: Long, exerciseId: String): TrainingMutationResult<Long>
fun addSetToAction(workoutId: Long, actionId: Long, set: WorkoutSet): TrainingMutationResult<Long>
fun updateSet(workoutId: Long, actionId: Long, setId: Long, reps: Int, weightKg: Double,
              restSeconds: Int?, fatigue: Fatigue?): TrainingMutationResult<Unit>
fun deleteAction(workoutId: Long, actionId: Long): TrainingMutationResult<Unit>
fun deleteSet(workoutId: Long, actionId: Long, setId: Long): TrainingMutationResult<Unit>
fun finishWorkout(workoutId: Long, finishedAt: Long, note: String? = null): TrainingMutationResult<Unit>
```

`Applied.value` carries generated IDs for creates and `Unit` otherwise. `NotFound` covers a missing workout or a child not owned by the supplied parent IDs. `FinishedWorkout` covers all child create/update/delete attempts after finish, including stale UI. Repository boundaries map unexpected DAO exceptions to `Failed(cause)`; UI shows a generic failure message and never renders/logs credential material or raw exception details.

Workout metadata update and whole-workout delete are valid for active and finished workouts. Finished immutability applies to child Action/Set create/update/delete. Finishing an already-finished workout returns `FinishedWorkout`; a missing workout returns `NotFound`.

Metadata update uses one targeted SQL statement that sets both `name = subject` and `subject = subject`, plus `colorLabel` and `scheduledDate`. It MUST preserve `id`、`startedAt`、`finishedAt`、`note` and all child rows. Writing both display fields prevents the current `name ?: subject` fallback from leaving Calendar/Detail on different labels.

The Data worker must remain buildable before the UI worker lands. It therefore keeps lifecycle-safe compatibility adapters for the current call shapes:

```kotlin
@Deprecated("Use owner-explicit overload")
fun addSetToAction(actionId: Long, workoutId: Long, exerciseId: String,
                   set: WorkoutSet): TrainingMutationResult<Long>
@Deprecated("Use owner-explicit overload")
fun updateSet(setId: Long, reps: Int, weightKg: Double,
              restSeconds: Int?, fatigue: Fatigue?): TrainingMutationResult<Unit>
@Deprecated("Use owner-explicit overload")
fun finishWorkout(workoutId: Long, startedAt: Long, finishedAt: Long,
                  note: String? = null): TrainingMutationResult<Unit>
```

These adapters delegate to guarded DAO paths: add-set ignores both caller `exerciseId` values and derives workout/exercise ownership from the verified Action; update-set resolves Action/workout from the Set before applying the same finished guard; finish ignores legacy `startedAt` and updates only the existing row. The unreferenced legacy `addSet(workoutId, set)` path is removed. UI integration migrates all production callers to owner-explicit overloads; no direct unguarded insert/update path may remain.

Alternative considered: return affected-row `Int`. Rejected because it cannot distinguish missing ownership from finished lifecycle and makes each UI caller reconstruct policy.

### 2. DAO transactions own lifecycle and compaction

`WorkoutDao` exposes `@Transaction` wrapper methods for each child mutation. Every wrapper performs, in this order:

1. load `workoutById(workoutId)`;
2. return `NotFound` if absent;
3. return `FinishedWorkout` if `finishedAt != null`;
4. verify Action/Set ownership using queries constrained by `workoutId`, `actionId`, and `setId`;
5. perform the write;
6. for delete, compact surviving sibling indexes in the same transaction;
7. return `Applied` only after all steps complete.

`deleteAction` relies on the existing Action→Set cascade, then runs one ordered compaction pass assigning `actionIndex = 1..N`. `deleteSet` deletes only a set owned by the named Action/workout, then compacts that Action's sets to `setIndex = 1..N`. Workout delete uses a direct row delete; existing FK cascade removes descendants. Tests must seed an unrelated workout with overlapping exercise IDs and prove its rows and indexes are unchanged.

Add-set loads the Action by `actionId + workoutId` and constructs `WorkoutSetEntity` with the verified Action's `workoutId` and `exerciseId`; neither `WorkoutSet.exerciseId` nor the compatibility adapter's `exerciseId` is trusted. A cross-link attempt using an Action from W1 with supplied W2 returns `NotFound`; a matching owner with a malformed exercise claim is normalized to the Action's exercise ID. RED tests snapshot unrelated rows around both cases.

The guarded DAO implementation may use internal affected-row queries, but public repository callers only see `TrainingMutationResult`. No `runInTransaction` is placed in UI code.

Alternative considered: check `editable` only in Compose. Rejected because stale screens, tests, or future callers can bypass UI state.

### 3. Explicit refresh revision, not reactive-architecture expansion

`TrainingRoot` owns `var refreshRevision by remember { mutableIntStateOf(0) }`. A single `onMutationApplied` callback increments it only for `Applied`; cancellation, `NotFound`, `FinishedWorkout`, and `Failed` do not advance it.

- `CalendarHome` loads with `LaunchedEffect(month, refreshRevision)`.
- `DayView` loads with `LaunchedEffect(date, refreshRevision)`.
- `SessionDetailScreen` loads actions/stats with `LaunchedEffect(workoutId, refreshRevision)` and receives the same revision after add/update/delete.
- Picker `+N` and history remain pull-based and therefore read current repository state each time they are opened; after mutation navigation does not reuse a stale seeded count.
- Workout metadata success updates the root's displayed metadata and advances the revision. Workout delete success clears `workoutId`, `editingSet`, and `expandedAction`, advances the revision, then returns to the day/calendar surface.

Alternative considered: convert DAO reads to Flow and introduce ViewModels. Rejected as an unrelated architecture rewrite that increases overlap with picker and issue #27 work.

### 4. Destructive UI contracts and finished immutability

Workout, Action, and Set deletes each require a confirmation dialog. Cancel dismisses the dialog and performs no repository call. The workout dialog always includes: `刪除只影響本機；先前已匯出的 SMB/Garmin 資料不會被召回。` This warning is unconditional because no local export ledger exists.

For finished workouts:

- whole-workout edit/delete remains reachable;
- add Action, add Set, edit Set, delete Action, and delete Set are hidden/disabled;
- the outer set-row click modifier uses `clickable(enabled = editable)` (or is omitted), so `onEditSet` cannot fire;
- DAO lifecycle guards remain authoritative.

Metadata edit reuses the create form's user-visible fields: nonblank trimmed `subject`, one existing `WorkoutColor.key`, and ISO `scheduledDate`. The targeted update synchronizes both display fields (`name = subject` and `subject = subject`) while preserving `note`, timestamps, lifecycle state, and children, so Calendar/Detail no longer diverge through the old fallback.

### 5. User-preference reset preserves only the seed sentinel

`TrainingPrefs.resetUserPreferences()` performs one DataStore edit that removes `weight_unit`, `bodyweight_kg`, `met`, `locations`, and `online_full_images` while preserving the current `exercise_library_version` value. Reading after reset therefore yields existing defaults and does not trigger an 873-row exercise reseed.

Location rename UI owns an edit draft per selected location, calls existing `Locations.rename`, and persists only when the normalized list differs. Blank names and duplicates remain no-ops by the existing pure function contract. A successful rename immediately updates the settings list; a cancelled draft writes nothing.

Alternative considered: `preferences.clear()` followed by rewriting the library version. Rejected because interruption between operations could erase the sentinel.

### 6. SMB reset is a coordinated local disable

The exact reset surface is:

```kotlin
suspend fun SettingsStore.clear()
suspend fun DailySyncScheduler.cancelAll()
```

`SettingsStore.clear()` first removes encrypted `password` with synchronous `SharedPreferences.Editor.commit()` and checks the returned boolean; `false` throws and is a reset failure. Only then does one DataStore edit remove all SMB metadata. The two stores cannot share a physical transaction, so a DataStore failure after secret removal is surfaced as failure and is safe to retry; UI must not clear fields or show success until both stages return successfully. `DailySyncScheduler` tags both daily and forced requests with `SMB_SYNC_TAG`; suspend `cancelAll()` cancels `DAILY` unique work and every request with that tag, then awaits both WorkManager operations. The SMB settings UI awaits successful store clear and cancellation before it blanks all in-memory fields and reports success.

`BodyCompSyncWorker.doWork()` changes null-settings behavior: it returns success without reading Health Connect, writing SMB, or scheduling the next daily request. After a non-null, non-forced successful sync it loads settings a second time immediately before `scheduleNext()` and re-arms only if settings are still non-null. Failures retain WorkManager retry. Saving valid settings explicitly calls `scheduleNext()` and re-enables the chain.

Reset cannot recall a remote write that an already-running worker began after its first settings read. Its acceptance boundary is local quiescence: after `clear()` and WorkManager cancellations settle, no daily/forced SMB work is ENQUEUED and a worker that completes after reset does not create a successor. A race test pauses/observes the worker between initial load and re-arm (or exercises an extracted re-arm decision seam), clears settings, then asserts no successor work.

Alternative considered: leave C2's null-settings re-arm. Rejected because explicit reset semantically disables SMB sync; an already-running worker must not recreate cancelled work.

### 7. Three implementation workers with exclusive source ownership

| Worker | Exclusive production ownership | Exclusive test ownership | Depends on |
|---|---|---|---|
| Data | `data/TrainingMutationResult.kt`, `data/TrainingRepository.kt`, `data/db/WorkoutDao.kt` | `androidTest/.../data/TrainingCrudMutationTest.kt` and modifications to data tests needed for new signatures | none |
| Settings | `settings/TrainingPrefs.kt`, `settings/SettingsStore.kt`, `sync/DailySyncScheduler.kt`, `sync/BodyCompSyncWorker.kt`, `training/session/Locations.kt`, `ui/AppUi.kt` | `androidTest/.../settings/TrainingPrefsTest.kt`, new `SettingsStoreTest.kt`, `androidTest/.../sync/SyncWorkerInstrumentedTest.kt`, `test/.../training/session/LocationsTest.kt` | none |
| UI | all `ui/training/**` source files required by the CRUD flow; no file owned by Data/Settings | new `androidTest/.../ui/training/TrainingCrudUiTest.kt` and other `ui/training` tests only | Data public API, Settings public API |

Workers must not edit another row's files. Integration alone owns `openspec/changes/complete-training-crud/**`, this implementation plan, `CHANGELOG.md`, OpenSpec archive, cross-worker merge conflict resolution, full gates, and final commit. Data and Settings can proceed independently; UI starts after their public contracts are available.

## Risks / Trade-offs

- [Repository catches broad DAO exceptions] → Keep `Failed` at the repository boundary, assert error-type mapping, and never surface raw exception text in UI.
- [Compaction loop leaves gaps under failure] → Keep delete and all index updates inside one Room transaction; assert rollback/contiguous indexes via instrumented DB tests.
- [Stale UI opens edit immediately before another path finishes workout] → DAO returns `FinishedWorkout`; UI shows a lifecycle message and refreshes from source only after the user acknowledges it.
- [A running SMB worker races reset] → Clear credentials with checked commit first, cancel tagged work second, re-check settings immediately before successful re-arm, and test the after-settle local quiescence boundary; document that an external write already in flight is not recalled.
- [Broad UI files overlap recently landed issue #27/#28/#29 changes] → Rebase/fast-forward integration first, keep worker ownership exclusive, and adapt to landed APIs without reverting their tests or behavior.
- [Unconditional export warning may be conservative for never-exported workouts] → Accept conservative wording; it avoids false certainty and any schema/export-ledger expansion.

## Migration Plan

1. Land Data and Settings worker commits onto the integration branch; run focused RED→GREEN suites for each.
2. Land UI worker against those public APIs and run Compose assembly/tests plus manual CRUD matrix.
3. Integration updates `CHANGELOG.md [Unreleased]`, marks tasks, runs full Gradle/emulator/policy/review gates, then archives OpenSpec.
4. Rollback is a code revert only. DB version remains 3 and no persisted row format changes.

## Open Questions

無；scope、API/result shape、warning 文案、worker ownership 與驗收矩陣均在本 change 鎖定。
