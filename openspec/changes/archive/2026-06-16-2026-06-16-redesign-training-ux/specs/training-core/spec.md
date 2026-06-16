## MODIFIED Requirements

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
App SHALL 讓使用者記錄訓練 session：session 具名稱、每動作多組、每組記重量/次數/休息/疲勞度，並持久化於本地。

#### Scenario: 記錄並存檔一個 session
- **WHEN** 使用者開始 workout、加入動作、逐組輸入重量與次數、結束
- **THEN** session（含 `name`）與其所有 set（含 `exerciseId`、`setIndex`、`weightKg`、`reps`、`restSeconds`、`fatigue`、`completedAt`）被寫入本地 DB
- **AND** 重新開啟 App 後該 session 與 sets 可被讀回

#### Scenario: 重量一律以 kg 儲存
- **WHEN** 任一組被寫入
- **THEN** `weightKg` 以公斤儲存，與目前顯示單位無關

#### Scenario: 加組帶入上一組值
- **WHEN** 使用者於同一動作按「加組」
- **THEN** 新組預設帶入該動作上一組的重量/次數/休息（可改）

## ADDED Requirements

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
