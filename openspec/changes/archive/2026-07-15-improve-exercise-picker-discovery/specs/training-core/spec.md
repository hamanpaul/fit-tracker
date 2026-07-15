## MODIFIED Requirements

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
