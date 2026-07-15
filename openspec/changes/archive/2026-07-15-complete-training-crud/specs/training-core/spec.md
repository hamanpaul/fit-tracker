## ADDED Requirements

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
- **THEN** weight unit、bodyweight、MET、locations 與 online-full-images 的 stored values 被移除並讀回既有 defaults
- **AND** 當前 `exercise_library_version` 保持原值，不觸發不必要的 exercise reseed

#### Scenario: 取消 training preferences reset
- **WHEN** 使用者取消或 dismiss reset confirmation
- **THEN** DataStore 與目前 UI values 均不改變

### Requirement: Resettable SMB configuration and scheduling
App SHALL 提供 SMB reset，清除全部 SMB metadata 與 encrypted password、取消 daily/forced SMB work；settings 為 null 的 worker MUST success 結束且不得重排，儲存新設定才重新啟用排程。

#### Scenario: reset SMB configuration
- **WHEN** 使用者確認 SMB reset
- **THEN** encrypted password 的 checked commit 與 DataStore metadata clear 都成功後，`SettingsStore.load()` 才回傳 null且 UI才顯示成功/清空欄位
- **AND** daily unique work 與所有 tagged forced SMB work 被取消，設定 UI 欄位清空

#### Scenario: encrypted password clear commit 失敗
- **WHEN** encrypted password editor `commit()` 回傳 false或後續 metadata clear失敗
- **THEN** reset回報 failure，UI不得清空欄位或宣告成功
- **AND** 使用者可安全重試，任何 password value不得寫入 log/error UI

#### Scenario: reset 後 running worker 不 re-arm
- **WHEN** worker 起始讀到 null settings，或 non-forced worker完成 sync後在 re-arm前發現 settings已被 reset為 null
- **THEN** worker回傳 success且不呼叫 `scheduleNext`；起始即 null時也不讀 Health Connect或寫 SMB
- **AND** clear與cancellation settle後沒有 ENQUEUED daily/forced SMB successor work

#### Scenario: 儲存新 SMB settings 才重新排程
- **WHEN** 使用者 reset 後儲存一組完整 SMB settings
- **THEN** settings 與 encrypted password 被保存並明確 enqueue 下一次 daily work

#### Scenario: 取消 SMB reset
- **WHEN** 使用者取消或 dismiss SMB reset confirmation
- **THEN** settings、encrypted password 與既有 work requests 均不改變

### Requirement: Evidence-backed CRUD scope matrix
App release evidence MUST 列出 user-owned resources 的 CRUD 結果與 intentionally N/A resources，不得以未測試推論宣稱 CRUD complete。

#### Scenario: user-owned matrix complete
- **WHEN** issues #26/#30 準備關閉
- **THEN** evidence matrix 覆蓋 Workout create/read/update/delete、Action create/read/delete、Set create/read/update/delete、Locations create/read/update/delete、training prefs reset、SMB settings save/read/reset
- **AND** 每列連結自動測試或 manual smoke 結果

#### Scenario: system-owned resources 標示 N/A
- **WHEN** matrix 列出 exercise catalog、Health Connect readings/sync state
- **THEN** user CRUD 標示 intentionally N/A 並說明其 system/external ownership

## MODIFIED Requirements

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
