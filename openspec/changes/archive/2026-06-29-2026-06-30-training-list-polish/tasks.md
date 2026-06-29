## P4.1 原子 index 指派 + @Relation 查詢重構

- [x] P4.1.1 `WorkoutDao.insertActionNext`：`@Transaction` + `SELECT MAX(action_index)+1` 原子 Action index 指派，取代原本的 caller-side 遞增
- [x] P4.1.2 `WorkoutDao.insertSetNext`：`@Transaction` + `SELECT MAX(set_index)+1` 原子 Set index 指派，取代原本的 caller-side 遞增
- [x] P4.1.3 `ActionWithSets` data class（`@Relation` embedded）+ `actionsWithSets` DAO 方法，取代 `actionsForWorkout` 的 N+1 組 query

## P4.2 死碼清理

- [x] P4.2.1 刪除 `Calories` class + unit tests（calories 估算死碼；UI 已於 P3 移除）
- [x] P4.2.2 刪除 `RestCountdown` class + tests（倒數計時死碼；UI 已於 P3 移除）
- [x] P4.2.3 刪除 `SessionNaming` class + tests（`{地點}-{部位}-{日期}` 命名工具；P3 起未使用）
- [x] P4.2.4 刪除 `TrainingRepository.startWorkout`（未被任何 Compose screen 呼叫）
- [x] P4.2.5 刪除 auto-countdown 設定端到端：`TrainingPrefs.autoRestCountdownEnabled`/`defaultRestSeconds` 存取器、`SettingsScreen` 倒數切換開關、`TrainingRoot` 相關狀態

## P4.3 UX polish

- [x] P4.3.1 `expandedAction` hoisted 至 `TrainingRoot`（卡片展開狀態跨 EditValue / Picker 導覽持久化）
- [x] P4.3.2 `EditValue`：`initialRest == null` 且未觸碰步進器時 `onConfirm` 傳回 `null` 而非 `0`
- [x] P4.3.3 `EditValue`：重量顯示 `fmt` 函式去除 trailing `.0`（傳給 `onConfirm` 的 kg 值精度不變）
- [x] P4.3.4 `TrainingRoot`：`now` 計算一次（取代兩次 `System.currentTimeMillis()`）；Day/Create 頂 bar 標題改顯示 `s.date.toString()`

## P4.4 驗證

- [x] P4.4.1 `./gradlew :app:testDebugUnitTest` 全綠（既有 unit + 回歸；死碼移除後原本通過的相關測試亦已隨死碼移除）
- [x] P4.4.2 `./gradlew :app:assembleDebug` 綠
- [x] P4.4.3 `openspec validate --strict 2026-06-30-training-list-polish` 通過
- [x] P4.4.4 `CHANGELOG.md [Unreleased]` 同步（### Changed + ### Removed + ### Fixed）、`python3 -m policy_check --repo .` 通過、PR template 全勾
