## MODIFIED Requirements

### Requirement: Multi-add exercise picker with movement-pattern browse
App SHALL 提供多加動作 picker：可用 `+N` 計數器重複選同一動作（允許重複，停留清單），按「完成」才返回；提供「動作型態」movement-pattern（推/拉/下肢/核心/其他）瀏覽分頁，與搜尋 + 系-family 並列；並 SHALL 提供「歷史」瀏覽分頁，列出已完課（`finishedAt` 非 null）workout 中實際記過組的動作（每列含最近使用日與該日組數摘要，依最近使用新到舊排序）；`+N` 計數器進場時 SHALL 以當前 workout 既有 action 卡數 seed，使其跨 picker 開關持久。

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
- **WHEN** 使用者切換至「動作型態」分頁
- **THEN** 依 MovementPattern（推/拉/下肢/核心/其他）分組呈現動作清單，可搭配搜尋

#### Scenario: 歷史瀏覽維度
- **WHEN** 使用者切換至「歷史」分頁
- **THEN** 列出已完課 workout 中實際記過組的動作，每列含 nameZh、英文名、第三行「最近使用日 · 該日摘要」（`SetSummary.line` MoHot 格式），依最近使用新到舊排序；進行中 workout 與 0-set action 不列入
