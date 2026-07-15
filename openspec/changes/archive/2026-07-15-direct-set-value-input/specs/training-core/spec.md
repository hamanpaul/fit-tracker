## MODIFIED Requirements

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
