# training-core Specification

## Purpose
TBD - created by archiving change 2026-06-14-add-training-core. Update Purpose after archive.
## Requirements
### Requirement: Offline exercise library seeded from bundled dataset
App SHALL 內建 free-exercise-db 動作庫（保留全部動作，繁體中文名稱），於首次啟動 seed 進本地 DB，離線可瀏覽/搜尋；每動作歸入 7 大部位系之一。

#### Scenario: 首啟 seed 一次
- **WHEN** App 首次啟動（或 DB 版本升級）
- **THEN** 解析 bundled `assets/exercises.json` 並批次寫入動作庫
- **AND** 後續啟動不重複 seed（以 DB 版本 / seeded flag 控制）

#### Scenario: 繁中名稱顯示
- **WHEN** 在動作庫或 session 顯示任一動作
- **THEN** 以 `nameZh`（繁體中文）為主顯示名，英文原名作副標

#### Scenario: 依 7 大系分組瀏覽
- **WHEN** 使用者瀏覽動作 picker
- **THEN** 動作依 `family`（腿/胸/背/肩/臂/核心/其他）分組呈現，可搭配關鍵字搜尋

#### Scenario: 歸系規則
- **WHEN** 動作依 `primaryMuscles` 歸系
- **THEN** 依序 腿→胸→背→肩→臂→核心 取首個命中的系；皆未命中歸「其他」

#### Scenario: 動作 id 穩定不因中譯改變
- **WHEN** 動作被中譯與歸系
- **THEN** 動作 `id`（slug）維持不變，作為 `garmin-strength/v1` 的 `exercise_id` 與下游映射 key

### Requirement: Workout session logging persisted locally
App SHALL 讓使用者記錄訓練 session：session 具 nullable 排程欄位（subject/colorLabel/scheduledDate），session 下多個 Action 卡（WorkoutExercise），每卡對應一動作（同動作可多卡），每卡下多組（含重量/次數/休息/疲勞度），所有資料持久化於本地。

#### Scenario: 三層資料模型存檔
- **WHEN** 使用者開始 workout、為 session 加入 Action 卡（WorkoutExercise）、為每卡逐組記錄
- **THEN** Workout（含 nullable subject/colorLabel/scheduledDate）與其下 WorkoutExercise 清單（含 exerciseId、actionIndex）與每卡 WorkoutSet 清單（含 workoutExerciseId FK、weightKg、reps、restSeconds、fatigue、completedAt）被寫入本地 DB
- **AND** 重新開啟 App 後可由 `actionsForWorkout` 讀回動作卡清單及各卡的 set 清單

#### Scenario: 同動作多卡
- **WHEN** 使用者於同一 session 兩次加入相同 exerciseId 的動作
- **THEN** 產生兩個獨立的 WorkoutExercise（各有不同 actionIndex），每卡各自記錄 sets，互不干擾

#### Scenario: 動作卡排序
- **WHEN** session 內有多個 Action 卡
- **THEN** 依 actionIndex（1 起算）排序；actionIndex 由加入順序決定，穩定不重排

#### Scenario: Workout 排程欄位
- **WHEN** Workout 建立或更新時帶有 subject、colorLabel 或 scheduledDate
- **THEN** 對應欄位寫入 WorkoutEntity；未提供時欄位保持 null，不影響既有 Workout 資料

#### Scenario: 重量一律以 kg 儲存
- **WHEN** 任一組被寫入
- **THEN** `weightKg` 以公斤儲存，與目前顯示單位無關

#### Scenario: 加組帶入上一組值（carry-previous）
- **WHEN** 使用者於同一動作卡按「加組」，且該卡已有至少一組
- **THEN** 新組預設帶入該卡最後一組的 weightKg/reps/restSeconds/fatigue（可改）

#### Scenario: 新動作卡第一組預設
- **WHEN** 使用者為新加入（尚無任何 set）的 Action 卡按「加組」
- **THEN** 新組帶入標準預設：10 reps / 0 kg / 30 sec / WARMUP 疲勞度（可改）

### Requirement: Manual rest entry with optional auto-countdown default off
App SHALL 允許手動輸入每組休息秒數；自動倒數計時為設定且**預設關閉**。

#### Scenario: 手動輸入休息
- **WHEN** 使用者於一組輸入休息秒數
- **THEN** 該值存入該組 `restSeconds`

#### Scenario: 自動倒數預設關閉
- **WHEN** 自動倒數設定維持預設
- **THEN** 記完一組不自動起算倒數

#### Scenario: 開啟自動倒數
- **WHEN** 使用者開啟自動倒數設定並記完一組
- **THEN** App 以該組休息秒數或設定的預設秒數起算前景倒數

### Requirement: Training-volume trends
App SHALL 由已記錄資料計算訓練量趨勢：session tonnage、每動作 est-1RM 與 PR。

#### Scenario: session tonnage
- **WHEN** 顯示某 session 的訓練量
- **THEN** tonnage = Σ(`weightKg` × `reps`)

#### Scenario: 每動作 est-1RM 與 PR
- **WHEN** 顯示某動作的歷史
- **THEN** 以 Epley（`1RM = w × (1 + reps/30)`）計算每組 est-1RM，並回報最大 weight 與最大 est-1RM 作為 PR

### Requirement: kg/lb unit conversion (storage stays kg)
App SHALL 支援 kg↔lb 的顯示與輸入換算，內部儲存與計算一律 kg，預設單位 kg。

#### Scenario: 依單位顯示與輸入
- **WHEN** 使用者將單位設為 lb 並輸入重量
- **THEN** 輸入值換算回 kg 儲存；顯示時由 kg 換算為 lb（四捨五入到 0.1）
- **AND** 趨勢與既有資料不因切換單位而改變底層 kg 值

### Requirement: Per-set fatigue rating mapped to RIR
App SHALL 讓每組可選記疲勞度（MOHOT 五級），各級對應 RIR；疲勞度只存本地。

#### Scenario: 記錄疲勞度
- **WHEN** 使用者於一組選擇疲勞度
- **THEN** 以五級之一存入該組 `fatigue`：暖身(RIR 4)/普通(RIR 3)/保留次數(RIR 2)/疲累(RIR 1)/嫑嫑(RIR 0)

#### Scenario: 疲勞度可不填
- **WHEN** 使用者未選疲勞度
- **THEN** 該組 `fatigue` 為空，不影響存檔

#### Scenario: 疲勞度不外送
- **WHEN** session 結束匯出 `garmin-strength/v1`
- **THEN** payload 不含疲勞度（僅 `exercise_id`/`set_index`/`weight_kg`/`reps`）

### Requirement: Session naming from location, body parts, and date
App SHALL 以 `{地點}-{部位}-{日期}` 組成 session 名稱，全部用選的，組後可手改。

#### Scenario: 選擇式組名
- **WHEN** 使用者開新 session、選一個地點、選一或多個部位（7 大系）
- **THEN** `name` 自動組為 `{地點}-{部位串接}-{YYYY-MM-DD}`（如 `稻妻-腿胸背-2026-06-16`）

#### Scenario: 手動覆寫
- **WHEN** 使用者編輯自動組成的名稱
- **THEN** 以使用者輸入為準存檔

### Requirement: Editable training location list
App SHALL 維護可增/改/刪的地點清單，持久化於本地，供 session 命名選用。

#### Scenario: 預設地點
- **WHEN** 首次使用命名
- **THEN** 提供預設地點：稻妻、新竹家、基隆家、基隆公設、健身房

#### Scenario: 增改刪地點
- **WHEN** 使用者新增/改名/刪除地點
- **THEN** 變更持久化，後續命名即時反映

### Requirement: Per-session estimated calories from bodyweight and MET
App SHALL 由手填體重與 MET 估算每 session 消耗量 KCAL。

#### Scenario: KCAL 估算
- **WHEN** session 有開始/結束時間，且已設定體重與 MET
- **THEN** KCAL = MET × 體重kg × 時長小時（時長由 started/finished 求得）

#### Scenario: 體重來源
- **WHEN** 設定體重
- **THEN** 以手填為主；Health Connect 可用時可由 HC 撈（依賴 #4 修復）

### Requirement: Per-exercise history review
App SHALL 提供單一動作的歷史檢視（參數回顧）：按日期列出歷次該動作的組數摘要。

#### Scenario: 參數回顧
- **WHEN** 使用者於某動作開啟參數回顧
- **THEN** 依日期（新到舊）列出歷次 session 中該動作的 `N sets/ X~Y kg/ A~B reps/ r W~V sec` 摘要

### Requirement: Calendar-first training home with monthly grid
App SHALL 以月曆為首頁，呈現 Sunday-first 月格與每日彩色 workout 標記，並支援上/下月導覽。

#### Scenario: Sunday-first 月格
- **WHEN** 使用者開啟訓練首頁
- **THEN** 以月份為單位呈現 7×N 週格（週日為第一欄），當月每日可見

#### Scenario: 每日彩色 workout 標記
- **WHEN** 某日有 ≥1 個 workout（已排程 `scheduledDate` 或已進行 `startedAt` 歸此日）
- **THEN** 該日格顯示對應 WorkoutColor 的彩色標記（≥1 個 colored bar）

#### Scenario: 月份導覽
- **WHEN** 使用者點上/下月箭頭
- **THEN** 月格切換至前/後月，已有 workout 的日期標記隨之更新

### Requirement: Tap-day day-view with empty-state and create entry
App SHALL 讓使用者點日後進入該日 workout 清單；無 workout 時呈現 empty-state；可由 FAB 新建。

#### Scenario: 點日顯示當日 workouts
- **WHEN** 使用者點月曆某日
- **THEN** 進入 DayView，列出該日所有 workout（subject 或 name + 顏色）

#### Scenario: 空日 empty-state
- **WHEN** 使用者點無 workout 的日期
- **THEN** DayView 顯示空日提示（empty-state）

#### Scenario: FAB 由 DayView 建立新 workout
- **WHEN** 使用者在 DayView 點 ＋ FAB
- **THEN** 帶入當日日期跳轉至 CreateWorkout 表單

### Requirement: Create-on-day form persisting via createWorkout
App SHALL 提供「建立 session」表單：subject 輸入 + 6 色 picker + 日期 + 呼叫 `repo.createWorkout` 寫入後導 SessionDetail。

#### Scenario: 建立 session 帶 subject + color + date
- **WHEN** 使用者於 CreateWorkout 填入 subject、選擇顏色、確認日期後送出
- **THEN** 呼叫 `repo.createWorkout`（含 subject/colorLabel/scheduledDate），成功後導向 SessionDetail

#### Scenario: 6 色 picker
- **WHEN** 使用者於 CreateWorkout 選色
- **THEN** 可由 WorkoutColor 六色（RED/ORANGE/YELLOW/GREEN/BLUE/PURPLE）中擇一，選中色以 `WorkoutColorUi` 色彩呈現

### Requirement: Sunday-first calendar grid pure logic
App SHALL 以 pure-JVM 邏輯建立 Sunday-first 月格（`CalendarMonth.weeks`）、日期→workout 映射（`entriesByDate`）及 workout→CalendarWorkout 轉換（`CalendarMapping.toCalendarWorkouts`）。

#### Scenario: workout 歸日規則
- **WHEN** `CalendarMapping.toCalendarWorkouts` 轉換 workout 清單
- **THEN** 有 `scheduledDate` 者歸 scheduledDate；無則 fallback 至 `startedAt` 日；`subject` 空時 fallback 至 `name`；`color` 由 `colorLabel` 映射至 `WorkoutColor`

