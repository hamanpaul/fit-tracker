## ADDED Requirements

### Requirement: Multi-add exercise picker with movement-pattern browse
App SHALL 提供多加動作 picker：可用 `+N` 計數器重複選同一動作（允許重複，停留清單），按「完成」才返回；並提供「動作型態」movement-pattern（推/拉/下肢/核心/其他）瀏覽分頁，與搜尋 + 系-family 並列。

#### Scenario: 多加 +N 計數器
- **WHEN** 使用者在 ExercisePicker 連續點同一動作
- **THEN** 該動作 `+N` 計數器累加（N ≥ 1），picker 停留清單不自動返回

#### Scenario: 完成才返回
- **WHEN** 使用者按「完成」
- **THEN** 所有選中動作（含重複數量）一次傳回呼叫方，picker 關閉

#### Scenario: movement-pattern 瀏覽
- **WHEN** 使用者切換至「動作型態」分頁
- **THEN** 依 MovementPattern（推/拉/下肢/核心/其他）分組呈現動作清單，可搭配搜尋

### Requirement: Per-set EditValue stepper editor
App SHALL 提供 per-set 步進編輯畫面（EditValue）：reps / weight（kg↔lb）/ rest / RPE 各自可步進調整，結果存回 `repo.updateSet`。

#### Scenario: 點組開 EditValue
- **WHEN** 使用者在 SessionDetail 點某一組
- **THEN** 開啟 EditValue 畫面，顯示該組的 reps/weight/rest/RPE 當前值

#### Scenario: 步進編輯存回 DB
- **WHEN** 使用者在 EditValue 調整值並確認
- **THEN** 呼叫 `repo.updateSet`，更新 DB 中對應 WorkoutSet，SessionDetail 隨後反映最新值

#### Scenario: 重量單位連動
- **WHEN** 使用者目前單位設為 lb
- **THEN** EditValue weight 步進器顯示 lb 換算值，儲存時轉回 kg

### Requirement: Action-model session detail with duplicate cards
App SHALL 在 SessionDetail 為每個 WorkoutExercise（Action）渲染獨立動作卡；同一 session 重複加入的相同動作產生多張獨立卡，依 actionIndex 排序。

#### Scenario: 一 Action 一卡
- **WHEN** session 有 N 個 WorkoutExercise
- **THEN** SessionDetail 呈現 N 張動作卡，每卡顯示其 exerciseId 對應動作名稱與各組記錄

#### Scenario: 重複動作獨立卡
- **WHEN** session 中同一 exerciseId 被加入兩次
- **THEN** 產生兩張獨立動作卡，各自記錄 sets，互不干擾，依 actionIndex 排序顯示

## MODIFIED Requirements

### Requirement: Per-set effort rating using MoHot RPE bands (replaces RIR scale)
App SHALL 讓每組可選記疲勞度，採 MoHot 6 段 RPE 量表；疲勞度只存本地，不影響 garmin payload。

**（此需求取代原「Per-set fatigue rating mapped to RIR」）**

#### Scenario: 記錄 RPE 段
- **WHEN** 使用者於一組選擇疲勞度
- **THEN** 以 MoHot 6 段之一存入該組 `fatigue`：Warm-Up / 1–3 Easy / 4–6 Moderate / 7–8 Hard / 9 Very Hard / 10 Maximal

#### Scenario: 疲勞度可不填
- **WHEN** 使用者未選疲勞度
- **THEN** 該組 `fatigue` 為空，不影響存檔

#### Scenario: 疲勞度不外送
- **WHEN** session 結束匯出 `garmin-strength/v1`
- **THEN** payload 不含疲勞度（僅 `exercise_id`/`set_index`/`weight_kg`/`reps`）

### Requirement: Session stats — action count and tonnage only (drop KCAL and rest stopwatch)
App SHALL 在 SessionDetail 統計列僅顯示 動作數 + 訓練量KG；KCAL 欄位與休息 stopwatch 移除。

**（此需求修改原「Per-session estimated calories from bodyweight and MET」及 stopwatch 相關 requirement）**

#### Scenario: 統計列顯示
- **WHEN** 使用者在 SessionDetail 查看統計
- **THEN** 僅顯示 動作數（WorkoutExercise 數量）與 訓練量KG（Σ weightKg × reps）；不顯示 KCAL

#### Scenario: 無休息 stopwatch
- **WHEN** 使用者記完一組
- **THEN** 不觸發任何 stopwatch 或倒數（不論自動倒數設定狀態）
