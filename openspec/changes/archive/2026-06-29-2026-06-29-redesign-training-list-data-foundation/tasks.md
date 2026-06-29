## P1.1 Domain model + Carry-previous（先寫測試）

- [x] P1.1.1 (test) `WorkoutExercise` domain model unit test：含 id、workoutId、exerciseId、actionIndex 欄位
- [x] P1.1.2 (test) `SetDraft` domain model unit test：新組草稿含 reps/weightKg/restSeconds/fatigue
- [x] P1.1.3 (test) `NewSetDefaults.forNextSet` unit test：（1）同動作卡第一組（無前序）→ 10 reps / 0 kg / 30 sec / WARMUP；（2）後續組 → carry 上一組值（reps/weightKg/restSeconds/fatigue）
- [x] P1.1.4 實作 `WorkoutExercise`、`SetDraft`、`NewSetDefaults` 使測試通過（pure-JVM，無 Android 依賴）

## P1.2 Entity + Room DB v3

- [x] P1.2.1 新增 `WorkoutExerciseEntity`（`workout_exercises` 表：`id` PK、`workoutId` FK→`workouts` ON DELETE CASCADE、`exerciseId`、`actionIndex`）
- [x] P1.2.2 `WorkoutSetEntity` 加 nullable `workoutExerciseId` FK→`workout_exercises` ON DELETE CASCADE
- [x] P1.2.3 `WorkoutEntity` 加 nullable `subject`、`colorLabel`、`scheduledDate`
- [x] P1.2.4 Room DB 版本 2→3（`fallbackToDestructiveMigration`，`exportSchema=false`，pre-release 無 production data）

## P1.3 DAO + instrumented test

- [x] P1.3.1 `WorkoutDao` 加 `insertWorkoutExercise`、`exercisesForWorkout`、`setsForWorkoutExercise`
- [x] P1.3.2 `WorkoutExerciseDaoTest`（instrumented，2 tests）：（1）insertWorkoutExercise + exercisesForWorkout round-trip；（2）setsForWorkoutExercise 正確依 workoutExerciseId 過濾
- [x] P1.3.3 `TrainingDaoTest` 既有 4 tests 在 DB v3 schema 全部回歸通過

## P1.4 Repository + instrumented test

- [x] P1.4.1 `TrainingRepository` 加 `createWorkout`、`addAction`、`addSetToAction`、`actionsForWorkout`
- [x] P1.4.2 `TrainingRepositoryActionTest`（instrumented，1 test）：`createWorkout → addAction → addSetToAction → actionsForWorkout` 完整 round-trip

## P1.5 驗證

- [x] P1.5.1 `./gradlew :app:testDebugUnitTest` 全綠（NewSetDefaultsTest 2/2 + 既有回歸）
- [x] P1.5.2 `./gradlew :app:assembleDebug` 綠
- [x] P1.5.3 模擬器 instrumented 全綠：WorkoutExerciseDaoTest **2/2** + TrainingRepositoryActionTest **1/1** + TrainingDaoTest **4/4** 回歸
- [x] P1.5.4 `CHANGELOG.md [Unreleased]` 同步、`python3 -m policy_check --repo .` 通過、PR template 全勾
