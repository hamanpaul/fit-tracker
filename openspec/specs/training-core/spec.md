# training-core Specification

## Purpose
TBD - created by archiving change 2026-06-14-add-training-core. Update Purpose after archive.
## Requirements
### Requirement: Offline exercise library seeded from bundled dataset
App SHALL 內建 free-exercise-db 動作庫（保留全部動作，繁體中文名稱），於首次啟動 seed 進本地 DB，離線可瀏覽/搜尋；每動作歸入 7 大部位系之一。空 query 的 family catalog SHALL 讓全部 bundled 動作依固定 discovery sections 可達，且每動作在單一 family 內只出現一次。

#### Scenario: 首啟 seed 一次
- **WHEN** App 首次啟動（或 DB 版本升級）
- **THEN** 解析 bundled `assets/exercises.json` 並批次寫入動作庫
- **AND** 後續啟動不重複 seed（以 DB 版本 / seeded flag 控制）

#### Scenario: 繁中名稱顯示
- **WHEN** 在動作庫或 session 顯示任一動作
- **THEN** 以 `nameZh`（繁體中文）為主顯示名，英文原名作副標

#### Scenario: 依 7 大系分組瀏覽
- **WHEN** 使用者以空 query 瀏覽動作 picker
- **THEN** 預設顯示 `family`（腿/胸/背/肩/臂/核心/其他）7 系，展開任一系後依「最近練的 5 個 distinct → 建議動作 → barbell → dumbbell → cable → machine → body only → 其他」順序呈現非空 sections
- **AND** 同一動作只出現在第一個命中的 section，未識別或未列出的 equipment 落入「其他」
- **AND** 873 筆 bundled 動作皆可由其 family section 或搜尋找到

#### Scenario: 建議動作來源可驗證
- **WHEN** catalog 建立「建議動作」section
- **THEN** 使用 M3 設計 §6 curated 常用動作對應的 stable exercise IDs
- **AND** 每個 curated ID 必須存在於 bundled asset 且歸屬宣告的 family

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

#### Scenario: 空卡首組 fallback carry（同 workout 同動作前卡 → 跨 workout 歷史）
- **WHEN** 使用者為尚無任何 set 的 Action 卡按「加組」
- **THEN** 新組預設依序 fallback：(a) 同 workout 內其他同 exerciseId 卡的全部 sets 中 `completedAt` 最大的一組（tie-break：`setIndex` 較大者）；(b) 若 (a) 為空，該 exerciseId 跨 workout 歷史 sets 中 `completedAt` 最大的一組
- **AND** 帶入欄位為 weightKg/reps/restSeconds/fatigue（可改）

#### Scenario: 全新動作無任何歷史時的標準預設
- **WHEN** 使用者為尚無任何 set 的 Action 卡按「加組」，且同 workout 無其他同 exerciseId 的 sets、該 exerciseId 亦無任何跨 workout 歷史 sets
- **THEN** 新組帶入標準預設：10 reps / 0 kg / 30 sec / WARMUP 疲勞度（可改）

### Requirement: Manual rest entry with optional auto-countdown default off
App SHALL 讓每組休息秒數以 EditValue 步進器手動輸入並存於該組。auto-countdown 功能已從代碼中完全移除：`TrainingPrefs.autoRestCountdownEnabled` / `defaultRestSeconds` 存取器、`SettingsScreen` 倒數切換開關、`TrainingRoot` 相關狀態均已於 P4.2 刪除，不再提供任何倒數或自動觸發。

#### Scenario: 手動輸入休息秒數
- **WHEN** 使用者記完一組並欲記下休息時長
- **THEN** 以 EditValue 步進器手動輸入秒數，存於該組記錄；不觸發任何倒數或 stopwatch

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
App SHALL 讓每組可選記強度，採 MoHot 6 段 RPE 量表（取代原 RIR 五級）；強度只存本地，不影響 garmin payload。

#### Scenario: 記錄 RPE 段
- **WHEN** 使用者於一組選擇強度
- **THEN** 以 MoHot 6 段之一存入該組 `fatigue`：Warm-Up / 1–3 Easy / 4–6 Moderate / 7–8 Hard / 9 Very Hard / 10 Maximal

#### Scenario: 強度可不填
- **WHEN** 使用者未選強度
- **THEN** 該組 `fatigue` 為空，不影響存檔

#### Scenario: 強度不外送
- **WHEN** session 結束匯出 `garmin-strength/v1`
- **THEN** payload 不含強度（僅 `exercise_id`/`set_index`/`weight_kg`/`reps`）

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

### Requirement: Multi-add exercise picker with movement-pattern browse
App SHALL 提供多加動作 picker：可用 `+N` 計數器重複選同一動作（允許重複，停留清單），按「完成」才返回；搜尋框 SHALL 永遠可見且 query 非空時在任何 browse mode 顯示全庫中英文搜尋結果，清空後恢復原 mode；空 query 提供系-family、動作型態 movement-pattern（推/拉/下肢/核心/其他）與歷史 browse modes；歷史列出已完課（`finishedAt` 非 null）workout 中實際記過組的動作；`+N` 計數器進場時 SHALL 以當前 workout 既有 action 卡數 seed，使其跨 picker 開關持久。

#### Scenario: 搜尋框在任何 mode 皆可用
- **WHEN** 使用者位於系-family、動作型態或歷史 mode 並輸入非空 query
- **THEN** picker 立即以 global search results 取代目前清單，並同時匹配 `nameZh` 與英文 `name`
- **AND** query 前後空白不影響匹配

#### Scenario: 清空搜尋恢復原瀏覽狀態
- **WHEN** 使用者在任一 mode 搜尋後清空 query
- **THEN** picker 恢復搜尋前的 browse mode、expanded family 與 selected movement pattern

#### Scenario: 多加 +N 計數器
- **WHEN** 使用者在 ExercisePicker 連續點同一動作
- **THEN** 該動作 `+N` 計數器累加（N ≥ 1），picker 停留清單不自動返回

#### Scenario: +N 以當前 workout 既有動作 seed
- **WHEN** 使用者已在本 workout 加入某動作 2 張卡，關閉 picker 後再重新開啟
- **THEN** 該動作顯示 `+2`（由 `repo.actionsForWorkout` 經 `ExerciseUsageAgg.actionCountsByExercise` seed），再點一下顯示 `+3`

#### Scenario: 完成才返回
- **WHEN** 使用者按「完成」
- **THEN** 所有選中動作（含重複數量）一次傳回呼叫方，picker 關閉

#### Scenario: movement-pattern 瀏覽
- **WHEN** 使用者以空 query 切換至「動作型態」分頁
- **THEN** 依 MovementPattern（推/拉/下肢/核心/其他）呈現動作清單

#### Scenario: 歷史瀏覽維度
- **WHEN** 使用者以空 query 切換至「歷史」分頁
- **THEN** 列出已完課 workout 中實際記過組的動作，每列含 nameZh、英文名、第三行「最近使用日 · 該日摘要」（`SetSummary.line` MoHot 格式），依最近使用新到舊排序；進行中 workout 與 0-set action 不列入

### Requirement: Per-set EditValue stepper editor
App SHALL 提供 per-set 編輯畫面（EditValue）：reps / weight（kg↔lb）/ rest 可直接輸入非負數值並保留步進調整，RPE 可選擇，結果存回 `repo.updateSet`。輸入中的空白或無效草稿 SHALL 不造成 crash，且在修正前不得確認寫入。

#### Scenario: 點組開 EditValue
- **WHEN** 使用者在 SessionDetail 點某一組
- **THEN** 開啟 EditValue 畫面，顯示該組的 reps/weight/rest/RPE 當前值

#### Scenario: 直接輸入非負數值
- **WHEN** 使用者直接編輯 reps、weight 或 rest
- **THEN** reps/rest 僅接受可解析的非負整數，weight 僅接受可解析的有限非負小數
- **AND** `+/-` 按鈕仍可使用，並與文字輸入共用同一草稿值

#### Scenario: 暫態空白或無效草稿
- **WHEN** reps/weight 為空白，或任一欄位包含負數、格式錯誤、非有限值或超出型別範圍
- **THEN** App 不 crash，對無效欄位顯示錯誤並停用確認
- **AND** 修正為有效值後可再次確認

#### Scenario: nullable rest 輸入
- **WHEN** 使用者清空 rest 欄位後確認
- **THEN** `restSeconds` 儲存為 `null`
- **AND** 若使用者明確輸入 `0`，`restSeconds` 儲存為零而非 `null`

#### Scenario: 直接輸入存回 DB
- **WHEN** 使用者輸入有效值並確認
- **THEN** 呼叫 `repo.updateSet`，更新 DB 中對應 WorkoutSet，SessionDetail 隨後反映最新值

#### Scenario: 重量單位連動
- **WHEN** 使用者目前單位設為 lb
- **THEN** EditValue 顯示與編輯 lb 值，確認時恰好一次換算回 kg 後儲存

#### Scenario: 取消不寫入
- **WHEN** 使用者修改任一草稿後按取消
- **THEN** 不呼叫確認 callback，也不更新 repository/DB

### Requirement: Action-model session detail with duplicate cards
App SHALL 在 SessionDetail 為每個 WorkoutExercise（Action）渲染獨立動作卡；同一 session 重複加入的相同動作產生多張獨立卡，依 actionIndex 排序。

#### Scenario: 一 Action 一卡
- **WHEN** session 有 N 個 WorkoutExercise
- **THEN** SessionDetail 呈現 N 張動作卡，每卡顯示其 exerciseId 對應動作名稱與各組記錄

#### Scenario: 重複動作獨立卡
- **WHEN** session 中同一 exerciseId 被加入兩次
- **THEN** 產生兩張獨立動作卡，各自記錄 sets，互不干擾，依 actionIndex 排序顯示

### Requirement: Exercise demo images (bundled thumbnails + online full-size)
App SHALL 為動作庫每一動作提供示範圖：離線可用的打包縮圖（APK assets 內 256px WebP，每動作 1 張，來源 free-exercise-db `<id>/0.jpg`，The Unlicense / public domain 真人照片），與線上載入的全尺寸示範圖（`<id>/0.jpg` 起始、`<id>/1.jpg` 結束姿勢）；圖片路徑一律由動作 id 以純邏輯推導，不進資料庫 schema。

#### Scenario: picker 列表離線縮圖
- **WHEN** 使用者在 ExercisePicker 任一瀏覽模式（搜尋/系/型態）檢視動作列表
- **THEN** 每列前端顯示該動作的打包縮圖（48dp）
- **AND** 縮圖缺漏時顯示占位圖示，不影響列表操作

#### Scenario: 動作卡展開縮圖
- **WHEN** 使用者在 session 明細展開動作卡
- **THEN** set 表上方顯示該動作的打包縮圖（96dp）

#### Scenario: 點縮圖看示範圖與動作說明（線上載入為 opt-in）
- **WHEN** 使用者點動作卡展開區的縮圖
- **THEN** 開啟全螢幕 dialog 並顯示該動作 `instructions` 步驟文字
- **AND** 「線上高解析示範圖」設定（預設**關閉**）關閉時，dialog 僅顯示打包縮圖，不發出任何對外連線
- **AND** 該設定開啟時，以釘選 dataset commit 的線上 URL 載入 0.jpg 與 1.jpg 全尺寸示範圖（載入中 placeholder 與離線 error fallback 均為打包縮圖）

#### Scenario: 線上載入的第三方連線揭露
- **WHEN** 使用者在設定檢視「線上高解析示範圖」開關
- **THEN** 開關說明文字揭露：開啟後點開示範圖會連線 GitHub（free-exercise-db），動作 id 隨請求送出；預設關閉

#### Scenario: 路徑由 id 推導
- **WHEN** 需要任一動作的縮圖 asset 路徑或線上全圖 URL
- **THEN** 由純邏輯 `ExerciseImages` 以動作 id 推導（`exercise_images/<id>.webp`；`https://raw.githubusercontent.com/yuhonas/free-exercise-db/<DATASET_REV>/exercises/<id>/<index>.jpg`，`DATASET_REV` 為釘選的 40 字元 dataset commit SHA，不得為 branch ref），無資料庫欄位、無 schema 變更

