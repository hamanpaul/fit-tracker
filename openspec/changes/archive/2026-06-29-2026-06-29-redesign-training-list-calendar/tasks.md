## P2.1 純邏輯層（先寫測試）

- [x] P2.1.1 (test) `CalendarMonth` 週格 unit test：（1）Sunday-first 週格正確切 weeks；（2）`entriesByDate` 正確建 date→CalendarWorkout 對應
- [x] P2.1.2 (test) `CalendarMapping.toCalendarWorkouts` unit test：（1）有 `scheduledDate` → 歸對應日；（2）無 `scheduledDate`，fallback `startedAt`；（3）subject fallback to name；color 由 colorLabel 映射
- [x] P2.1.3 實作 `WorkoutColor`、`CalendarWorkout`、`CalendarMonth`、`CalendarMapping` 使測試通過（pure-JVM，無 Android 依賴）

## P2.2 Domain mapper 擴充

- [x] P2.2.1 `Workout` domain model 加 `subject`/`colorLabel`/`scheduledDate` 欄位
- [x] P2.2.2 `toWorkoutDomain` mapper 接通 P1 `WorkoutEntity` 的 `subject`/`colorLabel`/`scheduledDate`

## P2.3 UI — 三屏 + 導覽重接

- [x] P2.3.1 `CalendarHome` Composable：月曆格（Sunday-first 週格）+ 上/下月導覽 + 每日彩色點（`WorkoutColorUi` 色彩）
- [x] P2.3.2 `DayView` Composable：當日 workout 清單 + 空日 empty-state + ＋ FAB（帶日期跳 CreateWorkout）
- [x] P2.3.3 `CreateWorkout` Composable：subject 輸入 + 6 色 picker + date 顯示 + 呼叫 `repo.createWorkout`；`WorkoutColorUi` color map
- [x] P2.3.4 `TrainingRoot` 導覽重接：`CalendarHome` 為起始畫面；路徑 `Calendar → Day(date) → Create(date) → SessionDetail`

## P2.4 驗證

- [x] P2.4.1 `./gradlew :app:testDebugUnitTest` 全綠（CalendarMonthTest **2/2** + CalendarMappingTest **3/3** + 既有回歸）
- [x] P2.4.2 `./gradlew :app:assembleDebug` 綠
- [x] P2.4.3 模擬器 instrumented 全綠：`CreateWorkoutFieldsTest` **1/1** + 既有回歸
- [x] P2.4.4 模擬器截圖確認完整 create-on-day 流程：CalendarHome → DayView → CreateWorkout → SessionDetail
- [x] P2.4.5 `CHANGELOG.md [Unreleased]` 同步、`python3 -m policy_check --repo .` 通過、PR template 全勾
