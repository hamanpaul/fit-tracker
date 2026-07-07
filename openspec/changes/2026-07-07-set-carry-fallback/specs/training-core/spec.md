## MODIFIED Requirements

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
