## 1. 移除與改名

- [x] 1.1 移除體脂、Health Connect、SMB、WorkManager、Garmin 匯出與問題回報，以及只測試這些功能的測試
- [x] 1.2 App 名稱、APK 檔名與 Gradle 專案名稱改為 fit-tracker；啟動直接進入重訓月曆

## 2. 效能

- [x] 2.1 release build 啟用 R8 與資源壓縮
- [x] 2.2 月曆、動作庫、訓練詳情、參數回顧與歷史清單的快取與失效；搜尋改為單次掃描
- [x] 2.3 縮圖依顯示尺寸解碼並移至 GPU

## 3. 驗證

- [x] 3.1 保留功能的 JVM 與 instrumented tests 未修改且全數通過
- [x] 3.2 新增快取一致性、記憶體搜尋與 SQL 搜尋一致、拖曳改期測試
- [x] 3.3 由舊版 APK 覆蓋升級，確認 1,000 workouts／20,000 sets 保留
