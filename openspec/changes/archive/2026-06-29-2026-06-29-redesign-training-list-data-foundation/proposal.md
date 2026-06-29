## Why

MoHot 重訓列表 UI 重設計 — P1 資料層基礎（data foundation）。

真實 MoHot 實機分析（2026-06-29 探索，17 截圖）顯示：MoHot 的重訓記錄是三層結構 `Workout → WorkoutExercise(動作卡 Action) → Set`，同一動作可多次出現為獨立 Action 卡，卡內 set 有明確排序。現有 training-core 資料模型為二層（`Workout → WorkoutSet`，set 直接帶 `exerciseId`），無法正確表達「同動作多卡」與「卡內 set 排序」的語義，也缺少 Workout 層級的排程欄位（subject / colorLabel / scheduledDate）。

P1 僅建立資料模型、DAO 與 Repository 基礎；現有 UI 全數不變（additive only）。

完整設計見 `docs/superpowers/specs/2026-06-29-mohot-training-list-redesign-design.md`。

> P2（月曆首頁 + 建立 session 流程）與 P3（加動作 picker + set 記錄 UI 重做、RPE 段強度、KCAL 移除）為後續獨立 change，不在本案範圍。

## What Changes

- **三層資料模型**：新增 Room entity `WorkoutExerciseEntity`（`workout_exercises` 表：`id`、`workoutId` FK→`workouts` CASCADE、`exerciseId`、`actionIndex`），作為 `Workout` 與 `WorkoutSet` 之間的中間層（Action 卡）。
- **`WorkoutSet` FK 擴充**：`WorkoutSetEntity` 新增 nullable `workoutExerciseId` FK→`workout_exercises` CASCADE（向下相容，pre-release）。
- **`Workout` 排程欄位**：`WorkoutEntity` 新增 nullable `subject`、`colorLabel`、`scheduledDate`（向下相容）。
- **Room DB v2→v3**：透過既有 `fallbackToDestructiveMigration()`（pre-release，無 production data，`exportSchema=false`）。
- **DAO 新方法**：`WorkoutDao` 加 `insertWorkoutExercise`、`exercisesForWorkout`、`setsForWorkoutExercise`。
- **Repository 新方法**：`TrainingRepository` 加 `createWorkout`、`addAction`、`addSetToAction`、`actionsForWorkout`。
- **Domain model**：`WorkoutExercise` domain model、`SetDraft`。
- **Carry-previous 新組預設**：pure-JVM `NewSetDefaults.forNextSet`：同一動作卡第一組預設 10 reps / 0 kg / 30 sec / WARMUP；後續組帶入上一組值（reps/weightKg/restSeconds/fatigue）。

## Out of Scope

- P2：月曆首頁、建立 session 流程（`scheduledDate`/`subject`/`colorLabel` 的 UI）。
- P3：加動作 picker 多加 +N、set 記錄 UI 重做、RPE 段強度（取代現有疲勞度 chip）、KCAL 計算移除。
- 現有 UI 任何視覺變更。
- Garmin 推送契約（`garmin-strength/v1`）或 homeclaw-builder 消費端。
- Health Connect 授權 bug（#4，另案）。

## Capabilities

### Modified Capabilities
- `training-core`：Workout session logging 資料模型由二層（Workout→Set）升三層（Workout→WorkoutExercise→Set），支援同動作多卡（同 exerciseId 可有多個 WorkoutExercise）、卡內 actionIndex 排序；Workout 加 nullable 排程欄位（subject / colorLabel / scheduledDate）；carry-previous 新組預設由「帶上組值」延伸至「第一組標準預設（10 reps / 0 kg / 30 sec / WARMUP）」。

### New Capabilities
（無；皆為 `training-core` 既有 Workout session logging 之資料層擴充，additive only。）
