## Why

重訓 App 整天開著或放在背景，記憶體用量應盡量低。Compose 執行環境、它在背景載入的 emoji 字型，以及啟動時分好幾次繪製，讓首頁多用了數十 MB。

## What Changes

- 畫面由 Jetpack Compose 改為 Android 內建 View，外觀、文字與操作流程不變。
- 月曆資料與視窗同時載入，第一個 frame 就畫完整；漣漪效果在第一次觸碰時才建立。
- 手指離開 2 秒後釋放 SQLite 頁面快取並回收垃圾。
- 拖曳改期改用系統拖放，以手指放開的位置決定日期。
- 修正：訓練在別處結束後，停在詳情頁時會收起所有修改按鈕。

## Capabilities

### Modified Capabilities

- `training-core`：月曆首頁新增「第一個 frame 即完整」，拖曳改以手指位置為準。

## Impact

- 移除 Compose、activity-compose 與 Compose 測試套件；沒有新增任何相依套件。
- UI 測試改用 `ViewRule`，測試情境與斷言不變。
- 不變：applicationId、資料庫檔名、Room schema、DataStore 名稱與所有訓練紀錄。
