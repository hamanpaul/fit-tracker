# training-core Specification

## Purpose
定義 fit-tracker 的全部功能：離線動作庫、月曆首頁、訓練與組數記錄、歷史回顧、單位與偏好設定。App 沒有網路權限，所有資料只存本機。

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
- **THEN** 動作 `id`（slug）維持不變，既有訓練紀錄以它參照動作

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
App SHALL 讓每組可選記強度，採 MoHot 6 段 RPE 量表（取代原 RIR 五級）；強度只存本地。

#### Scenario: 記錄 RPE 段
- **WHEN** 使用者於一組選擇強度
- **THEN** 以 MoHot 6 段之一存入該組 `fatigue`：Warm-Up / 1–3 Easy / 4–6 Moderate / 7–8 Hard / 9 Very Hard / 10 Maximal

#### Scenario: 強度可不填
- **WHEN** 使用者未選強度
- **THEN** 該組 `fatigue` 為空，不影響存檔

### Requirement: Session naming from location, body parts, and date
App SHALL 以 `{地點}-{部位}-{日期}` 組成 session 名稱，全部用選的，組後可手改。

#### Scenario: 選擇式組名
- **WHEN** 使用者開新 session、選一個地點、選一或多個部位（7 大系）
- **THEN** `name` 自動組為 `{地點}-{部位串接}-{YYYY-MM-DD}`（如 `稻妻-腿胸背-2026-06-16`）

#### Scenario: 手動覆寫
- **WHEN** 使用者編輯自動組成的名稱
- **THEN** 以使用者輸入為準存檔

### Requirement: Editable training location list
App SHALL 維護可增/改/刪的地點清單，持久化於本地，供 session 命名選用；add/rename 必須 trim，blank 或 duplicate 不得寫入。

#### Scenario: 預設地點
- **WHEN** 首次使用命名或 user preferences reset 後讀取地點
- **THEN** 提供預設地點：稻妻、新竹家、基隆家、基隆公設、健身房

#### Scenario: 新增地點
- **WHEN** 使用者輸入非空白且不重複的新地點
- **THEN** trimmed 名稱被加入、持久化並立即顯示

#### Scenario: 改名地點
- **WHEN** 使用者確認將既有地點改為非空白且不重複的新名稱
- **THEN** 原位置以 trimmed 新名稱取代、持久化並立即顯示

#### Scenario: 無效新增或改名
- **WHEN** normalized 名稱為空白或與既有其他地點重複
- **THEN** 地點清單與持久化資料不變

#### Scenario: 刪除地點
- **WHEN** 使用者確認刪除既有地點
- **THEN** 該地點被移除、持久化並立即從後續命名選項消失

### Requirement: Per-exercise history review
App SHALL 提供單一動作的歷史檢視（參數回顧）：按日期列出歷次該動作的組數摘要。

#### Scenario: 參數回顧
- **WHEN** 使用者於某動作開啟參數回顧
- **THEN** 依日期（新到舊）列出歷次 session 中該動作的 `N sets/ X~Y kg/ A~B reps/ r W~V sec` 摘要

### Requirement: Calendar-first training home with monthly grid
App SHALL 以月曆為首頁，呈現 Sunday-first 月格與每日彩色 workout 標記，並支援上/下月導覽；啟動 App 後的第一個畫面 MUST 就是月曆。

#### Scenario: Sunday-first 月格
- **WHEN** 使用者開啟訓練首頁
- **THEN** 以月份為單位呈現 7×N 週格（週日為第一欄），當月每日可見

#### Scenario: 每日彩色 workout 標記
- **WHEN** 某日有 ≥1 個 workout（已排程 `scheduledDate` 或已進行 `startedAt` 歸此日）
- **THEN** 該日格顯示對應 WorkoutColor 的彩色標記（≥1 個 colored bar）

#### Scenario: 月份導覽
- **WHEN** 使用者點上/下月箭頭
- **THEN** 月格切換至前/後月，已有 workout 的日期標記隨之更新

#### Scenario: 啟動直接進入重訓
- **WHEN** 使用者從桌面開啟 App
- **THEN** 第一個畫面是重訓月曆，不需先選擇分頁

#### Scenario: 拖曳改期
- **WHEN** 使用者開啟拖曳後長按某個 workout 標籤並拖到另一天放開
- **THEN** workout 的 `scheduledDate` 改為放開時手指所在的日期；放在原日期或月格外則不變

#### Scenario: 第一個 frame 就是完整月曆
- **WHEN** App 冷啟動
- **THEN** 第一個繪製的 frame 即包含當月所有 workout 標記，不先顯示空月曆再補上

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

### Requirement: Exercise demo images (offline generated pictograms)
App SHALL 為動作庫每一動作提供一張專案生成、離線可用的單色動作圖示：APK assets 內 256×256 WebP，每動作 1 張；runtime MUST NOT 打包、下載或顯示 free-exercise-db 的第三方 exercise 照片。圖片路徑一律由動作 id 以純邏輯推導，不進資料庫 schema。

#### Scenario: picker 列表離線圖示
- **WHEN** 使用者在 ExercisePicker 任一瀏覽模式檢視動作列表
- **THEN** 每列顯示該動作的本機生成圖示（48dp）
- **AND** 圖示缺漏時顯示占位圖示，不影響列表操作

#### Scenario: 不提供第三方照片載入面
- **WHEN** App 顯示任一動作或訓練設定
- **THEN** 不提供第三方全尺寸照片 URL、下載開關或照片 dialog
- **AND** 不因顯示動作圖示而發出網路請求

#### Scenario: 路徑由 id 推導
- **WHEN** 需要任一動作的圖示 asset 路徑
- **THEN** 由純邏輯 `ExerciseImages` 以動作 id 推導 `exercise_images/<id>.webp`
- **AND** 不存在對應第三方照片的 runtime URL API

#### Scenario: 全量資產與 provenance 一一對應
- **WHEN** 執行 asset manifest gate
- **THEN** `exercises.json` 的 873 個唯一 ID、WebP 檔名與 manifest entries 完全相等
- **AND** 每筆 manifest 的 WebP SHA-256、source PNG SHA-256、spec、prompt 與 audit hash 均可核對

#### Scenario: 全量單色像素不變量
- **WHEN** instrumented gate 解碼 873 個打包 WebP
- **THEN** 每張均為 256×256、近單色、高對比、前景比例有界且角落乾淨的圖示
- **AND** 任一檔案不符合即使 build 成功也判定 gate 失敗

#### Scenario: 動作語意由實際像素審核
- **WHEN** 任一圖示完成最後一次 render
- **THEN** 其 audit MUST 直接檢視 actual pixels，逐項記錄 movement identity、anatomy、joint geometry、equipment topology、perspective、load/contact、occlusion、series style、small-size legibility、artifact 與 confusion test
- **AND** audit SHA-256 MUST 對應目前 source PNG；prompt 或 renderer caption 不得代替此審核

### Requirement: Transactional workout hierarchy mutations
App SHALL 以明確結果完成 Workout metadata update/delete、Action delete 與 Set delete；Action/Set mutation 必須在同一 transaction 內檢查 parent lifecycle 與 ownership，刪除後維持連續 1-based sibling indexes，且不得改動無關 workout。

#### Scenario: 更新 workout metadata
- **WHEN** 使用者對存在的 active 或 finished workout 送出合法 subject、colorLabel、scheduledDate
- **THEN** repository 回傳 `TrainingMutationResult.Applied(Unit)`，以 targeted update 同步寫入 `name=subject`、`subject=subject`、colorLabel、scheduledDate
- **AND** 該 workout 的 startedAt、finishedAt、note、children及所有其他 workout 保持不變

#### Scenario: 刪除 workout cascade
- **WHEN** 使用者確認刪除存在的 active 或 finished workout
- **THEN** repository 回傳 `TrainingMutationResult.Applied(Unit)`，該 workout、其 Actions 與 Sets 由既有 FK cascade 一併刪除
- **AND** 其他 workout 的 rows 與 indexes 保持不變

#### Scenario: 刪除 Action 並壓縮 actionIndex
- **WHEN** 使用者刪除 active workout 中一張屬於該 workout 的 Action 卡
- **THEN** 該 Action 與其 Sets 在同一 transaction 刪除
- **AND** 剩餘 Actions 的 `actionIndex` 依原順序壓為 `1..N`

#### Scenario: 刪除 Set 並壓縮 setIndex
- **WHEN** 使用者刪除 active workout 中屬於指定 Action 的 Set
- **THEN** 僅該 Set 在 transaction 中刪除
- **AND** 同 Action 剩餘 Sets 的 `setIndex` 依原順序壓為 `1..N`，其他 Action 的 Sets 不變

#### Scenario: mutation target 不存在或 ownership 不符
- **WHEN** workout 不存在，或 Action/Set 不屬於 supplied workout/action IDs
- **THEN** repository 回傳 `TrainingMutationResult.NotFound`
- **AND** 不寫入、不壓縮任何 row

#### Scenario: add Set 不信任 caller cross-link
- **WHEN** caller 以 W1 的 Action 搭配 supplied W2，或 supplied Set 宣稱不同 exerciseId
- **THEN** W1 Action + W2 ownership mismatch 回傳 `TrainingMutationResult.NotFound`，合法 owner下的 exerciseId則由 verified Action derive並正規化
- **AND** 不得以 caller 的 workoutId/exerciseId 建立 cross-linked row，所有 unrelated rows保持不變

#### Scenario: unexpected persistence failure
- **WHEN** DAO mutation 拋出非 lifecycle 的 persistence exception
- **THEN** repository 回傳 `TrainingMutationResult.Failed(cause)`
- **AND** transaction rollback，不留下部分刪除或部分 compaction

### Requirement: Finished workout child immutability
App MUST 在 UI 與 DAO 兩層禁止 finished workout 的 Action/Set create、update、delete；whole-workout metadata edit/delete 仍可用。

#### Scenario: finished child control 不可操作
- **WHEN** 使用者開啟 `finishedAt != null` 的 workout
- **THEN** UI 不提供新增/刪除 Action、新增/編輯/刪除 Set 的可操作 control
- **AND** 點 Set row 不會觸發 edit callback

#### Scenario: stale caller 嘗試修改 finished child
- **WHEN** stale UI 或其他 caller 對 finished workout 呼叫任一 Action/Set create、update、delete API
- **THEN** transaction 回傳 `TrainingMutationResult.FinishedWorkout`
- **AND** child rows 與 indexes 完全不變

#### Scenario: finished workout 可整筆維護
- **WHEN** 使用者編輯或刪除 finished workout 本身
- **THEN** metadata update 或 whole-workout delete 仍依確認流程執行

### Requirement: Confirmed destructive actions and external-export warning
App SHALL 對 Workout、Action、Set delete 要求明確確認；取消不得寫入。每個 whole-workout delete confirmation MUST 固定告知本機刪除不會召回先前 SMB/Garmin 匯出。

#### Scenario: 取消 destructive action
- **WHEN** 使用者在任一 delete confirmation 選擇取消或 dismiss
- **THEN** App 不呼叫 repository mutation API，畫面與資料不變

#### Scenario: workout deletion warning 不依賴 export state
- **WHEN** App 顯示任何 active 或 finished workout 的 delete confirmation
- **THEN** dialog 固定顯示「刪除只影響本機；先前已匯出的 SMB/Garmin 資料不會被召回」等義警告
- **AND** App 不讀取、不推測、也不建立 export-history state

### Requirement: Explicit post-mutation refresh
App SHALL 以明確 refresh revision 讓 calendar、day、detail stats、history 與 picker `+N` 在成功 mutation 後讀到 repository 最新值；未成功或取消不得偽造成功 refresh。

#### Scenario: 成功 mutation 立即反映
- **WHEN** repository 回傳 `TrainingMutationResult.Applied`
- **THEN** `TrainingRoot` 推進 refresh revision，當前或返回後的 calendar/day/detail 重新讀取
- **AND** Action 數、Set rows、tonnage、歷史與 picker `+N` 反映 mutation 後資料

#### Scenario: 非成功結果不改 optimistic state
- **WHEN** mutation 回傳 `NotFound`、`FinishedWorkout`、`Failed`，或使用者取消
- **THEN** App 不先行移除 row 或改寫統計
- **AND** 顯示適當訊息並保留可重試狀態

#### Scenario: restart 後結果一致
- **WHEN** 成功 CRUD 後關閉並重啟 App
- **THEN** calendar/day/detail/history 從 Room 讀出的內容與 mutation 後畫面一致

### Requirement: Resettable local user preferences
App SHALL 提供已確認的 user preferences reset，清除使用者可調整的重訓偏好並恢復既有 defaults，但 MUST 原子保留 `exercise_library_version`。

#### Scenario: reset training preferences
- **WHEN** 使用者確認 reset
- **THEN** weight unit、bodyweight、MET 與 locations 的 stored values 被移除並讀回既有 defaults
- **AND** 當前 `exercise_library_version` 保持原值，不觸發不必要的 exercise reseed

#### Scenario: 取消 training preferences reset
- **WHEN** 使用者取消或 dismiss reset confirmation
- **THEN** DataStore 與目前 UI values 均不改變

### Requirement: Evidence-backed CRUD scope matrix
App release evidence MUST 列出 user-owned resources 的 CRUD 結果與 intentionally N/A resources，不得以未測試推論宣稱 CRUD complete。

#### Scenario: user-owned matrix complete
- **WHEN** issues #26/#30 準備關閉
- **THEN** evidence matrix 覆蓋 Workout create/read/update/delete、Action create/read/delete、Set create/read/update/delete、Locations create/read/update/delete、training prefs reset
- **AND** 每列連結自動測試或 manual smoke 結果

#### Scenario: system-owned resources 標示 N/A
- **WHEN** matrix 列出 exercise catalog
- **THEN** user CRUD 標示 intentionally N/A 並說明其 system/external ownership

### Requirement: In-place upgrade keeps existing records
App 改名後 MUST 沿用原本的 applicationId `com.hamanpaul.healthintegrator`、資料庫檔名 `health-integrator.db` 與 Room schema，使既有安裝直接覆蓋升級後仍讀得到全部訓練紀錄。

#### Scenario: 由 health-integrator 升級
- **WHEN** 使用者在已有訓練紀錄的 health-integrator 上，覆蓋安裝同一金鑰簽署的 fit-tracker
- **THEN** 所有 workouts、actions、sets 與重訓偏好保持不變
- **AND** Room identity hash 與升級前相同，不觸發 destructive migration

### Requirement: Cached reads never serve stale data
月曆、動作庫、訓練詳情、參數回顧與「歷史」清單 MAY 快取於記憶體，但任何成功寫入後的下一次讀取 MUST 反映資料庫最新內容。

#### Scenario: 寫入後讀取
- **WHEN** 任何 workout、動作或組數的寫入成功後，再次讀取月曆、訓練詳情、參數回顧或歷史清單
- **THEN** 結果與直接查詢資料庫一致

#### Scenario: 記憶體搜尋與 SQL 搜尋一致
- **WHEN** 使用者以中文或英文關鍵字搜尋動作
- **THEN** 結果與順序同原本的 `searchZh` 查詢

### Requirement: Export and import of all records
App SHALL 讓使用者把全部 workouts、actions、sets 與重訓偏好匯出成單一 JSON 檔，並從該檔匯入。檔案位置 MUST 由系統檔案選擇器決定，App MUST NOT 要求儲存或網路權限。任何一版匯出的檔案，之後的版本 MUST 仍能匯入。

#### Scenario: 匯出後匯入到另一台手機
- **WHEN** 使用者匯出紀錄，並在全新安裝的 App 匯入該檔
- **THEN** 所有 workouts、actions、sets（含 id、順序與未完課狀態）與重訓偏好和匯出時相同

#### Scenario: 匯入需要確認
- **WHEN** 使用者選好要匯入的檔案
- **THEN** App 顯示檔案內與手機上的訓練次數，並說明現有紀錄與設定會全部被取代
- **AND** 使用者取消時，任何紀錄與設定都不改變

#### Scenario: 檔案無效
- **WHEN** 選到的檔案不是 fit-tracker 匯出檔、內容不完整或互相矛盾，或由更新的格式匯出
- **THEN** App 顯示無法匯入，不出現確認對話框，也不改變任何紀錄

#### Scenario: 匯入中途失敗
- **WHEN** 寫入訓練或設定的任何一步失敗
- **THEN** 原有的 workouts、actions、sets 與重訓偏好全部保留，並顯示匯入失敗

#### Scenario: 匯出失敗
- **WHEN** 無法寫入使用者選擇的位置
- **THEN** App 顯示匯出失敗，且不得顯示匯出成功

#### Scenario: 匯出後讀回不符
- **WHEN** 寫入沒有回報錯誤，但讀回的內容與匯出內容不同
- **THEN** App 顯示匯出失敗

#### Scenario: 途中畫面重建
- **WHEN** 匯出或匯入寫入期間因旋轉螢幕等原因重建畫面
- **THEN** 寫入仍會完成，新畫面顯示結果訊息與最新紀錄

### Requirement: Official releases share one signing identity
正式版 APK MUST 以同一把指定金鑰簽署，且每版的 `versionCode` MUST 大於前一版。發行工具 MUST 在簽章、套件名稱或版號不符，或 APK 為 debug 版時拒絕產出。

#### Scenario: 更新正式版
- **WHEN** 使用者把新的正式版覆蓋安裝到舊的正式版上
- **THEN** 安裝成功且全部訓練紀錄保留

#### Scenario: 建置機沒有指定金鑰
- **WHEN** 在沒有指定金鑰的電腦上建置 release
- **THEN** 只產出未簽章的 APK，發行工具回報失敗

#### Scenario: 測試版不影響正式版
- **WHEN** 在裝有正式版的裝置上安裝或移除 debug 版
- **THEN** 正式版與其訓練紀錄不受影響
