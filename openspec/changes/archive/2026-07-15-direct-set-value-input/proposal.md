## Why

目前每組的次數、重量與休息只能反覆點擊 `+/-` 調整，輸入實際訓練數值時效率低且容易誤操作。需要在保留既有步進器的同時，讓使用者能直接用數字鍵盤輸入，並明確處理輸入中的空字串與無效草稿。

## What Changes

- 將 `EditValue` 的 reps、顯示單位 weight、rest 中央值改為可直接編輯的數字欄位，保留 `+/-` 按鈕並共用同一份草稿狀態。
- 以純 Kotlin 草稿/解析邏輯驗證 reps/rest 為非負整數、weight 為非負小數；暫態空白或無效內容不 crash、顯示錯誤且禁止確認。
- 定義 rest 清空儲存為 `null`、輸入 `0` 儲存為零；lb 僅在確認時換算回 kg 一次。
- 新增純邏輯、Compose 互動與既有 repository persistence 回歸測試。

## Capabilities

### New Capabilities

無。

### Modified Capabilities

- `training-core`: 擴充 per-set EditValue editor，使數值可直接輸入並具備安全的草稿驗證與明確的 nullable rest 語意。

## Impact

- 主要影響 `ui/training/EditValue.kt`，新增一個不依賴 Android 的 training input 草稿/解析元件與對應 JVM tests。
- 視 Compose interaction coverage 所需，最小增補 Compose UI test dependencies 與 `androidTest`。
- 沿用 `TrainingRoot -> TrainingRepository.updateSet -> WorkoutDao.updateSetValues` 寫入鏈；不變更 Room schema、navigation/ViewModel、picker、CRUD delete 或 `VERSION`。
