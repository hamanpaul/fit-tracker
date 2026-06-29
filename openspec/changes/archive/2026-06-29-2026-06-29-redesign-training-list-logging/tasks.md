## P3.1 RPE 量表（Fatigue enum 改版）

- [x] P3.1.1 (test) `FatigueRpeTest`：6 個 RPE 段 enum 值正確（Warm-Up / 1–3 Easy / 4–6 Moderate / 7–8 Hard / 9 Very Hard / 10 Maximal）
- [x] P3.1.2 實作 `Fatigue` enum 改版（6 RPE 段），取代 RIR 五級；`garmin-strength/v1` payload 不受影響

## P3.2 MovementPattern classifier

- [x] P3.2.1 (test) `MovementPatternTest`：推/拉/下肢/核心/其他五個分類正確回傳
- [x] P3.2.2 實作 `MovementPattern` classifier（pure-JVM，無 Android 依賴）

## P3.3 repo.updateSet + DAO

- [x] P3.3.1 (test) `UpdateSetTest`（instrumented）：`repo.updateSet` 能正確更新 DB 中對應 set 欄位
- [x] P3.3.2 `WorkoutSet.id` 欄位新增（Room entity）
- [x] P3.3.3 `WorkoutDao.updateSet` DAO 方法
- [x] P3.3.4 `TrainingRepository.updateSet` 委派

## P3.4 EditValue 步進器畫面

- [x] P3.4.1 `EditValue` Composable（reps/weight kg↔lb/rest/RPE 各自步進編輯）
- [x] P3.4.2 `SessionDetail` 點組開啟 EditValue，編輯後呼叫 `repo.updateSet` 寫回

## P3.5 ExercisePicker 全面翻新

- [x] P3.5.1 `repo.allExercises()` 新增（不篩選，供 picker 全量載入）
- [x] P3.5.2 `ExercisePicker` multi-add `+N` 計數器（重複動作允許、停留清單、按「完成」才返回）
- [x] P3.5.3 `ExercisePicker` 動作型態（movement-pattern）瀏覽分頁，與搜尋 + 系-family 並列

## P3.6 SessionDetail 重接 Action 模型

- [x] P3.6.1 每個 `WorkoutExercise` 渲染一張卡（重複動作產生獨立卡，依 actionIndex 排序）
- [x] P3.6.2 「＋ 加組」帶 carry-previous 預設（同 `NewSetDefaults.forNextSet`）
- [x] P3.6.3 統計列縮減為 動作數 + 訓練量KG（移除 KCAL 欄位）
- [x] P3.6.4 移除休息 stopwatch

## P3.7 驗證 + 清理

- [x] P3.7.1 `./gradlew :app:testDebugUnitTest` 全綠（FatigueRpeTest + MovementPatternTest + 既有回歸）
- [x] P3.7.2 UpdateSetTest instrumented 全綠
- [x] P3.7.3 完整 create→multi-add→edit flow 模擬器確認
- [x] P3.7.4 `./gradlew :app:assembleDebug` 綠
- [x] P3.7.5 `HomeScreen.kt` + `NewSessionScreen.kt` 刪除（dead-code cleanup）
- [x] P3.7.6 `CHANGELOG.md [Unreleased]` 同步、`python3 -m policy_check --repo .` 通過、PR template 全勾
