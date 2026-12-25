## ADDED Requirements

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
