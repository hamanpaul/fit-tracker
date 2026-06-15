## 1. App scaffold

- [x] 1.1 建立 Gradle Android 專案（`app/` module，Kotlin + Jetpack Compose，JDK 17，`minSdk`
      對齊 Health Connect、`targetSdk` 最新穩定）；設定 module 結構與測試可注入的邊界
- [x] 1.2 確認 `./gradlew :app:testDebugUnitTest` 可跑（空測試亦可），作為後續 TDD red/green 基礎

## 2. Drop payload 契約（schema v1，先寫測試）

- [x] 2.1 (test) 為 `health-bodycomp/v1` 序列化寫 unit test：必填欄位、`captured_at` 為 ISO-8601
      with offset、穩定 `record_uid`（預設 `bodycomp-<local_date>`）、選填欄位處理
- [x] 2.2 實作 payload model + serializer 使測試通過；映射對齊設計 §5
      （`weight_kg` / `body_fat_percent` / `lean_mass_kg` / `bmi`）

## 3. Health Connect 讀取（先寫測試）

- [x] 3.1 (test) 以 reader 抽象 + fake 寫測試：取各自最新 `WeightRecord` + `BodyFatRecord`
      （+ 選 `LeanBodyMass`）、以讀數在地日期為 `local_date`、無讀數時不偽造當日日期
- [x] 3.2 實作 Health Connect reader（權限 request + client 抽象化以利測試）使測試通過

## 4. SMB writer（先寫測試）

- [x] 4.1 (test) 對本地測試 SMB server / SMBJ 可測介面寫 integration test：`tmp → rename`
      原子落地、只產生 `*.json`、連線失敗時拋可重試錯誤
- [x] 4.2 實作 SMBJ writer（host / share / drop path / creds 由設定提供）使測試通過

## 5. 排程與每日去重（先寫測試）

- [x] 5.1 (test) 為排程邏輯寫測試：每日 21:30 觸發、`last_synced_local_date` 去重閘、
      連不上→當天補送一次、手動鈕為強制重送
- [x] 5.2 實作 WorkManager（排到下一個 21:30 的 OneTimeWork + 連線 constraint + backoff +
      完成後排下一天）與去重持久化，使測試通過

## 6. 最小 UI

- [x] 6.1 Health Connect 授權流程畫面
- [x] 6.2 主頁：最近體重/體脂 + 其日期 + 上次成功 sync + 連線/錯誤狀態 + 手動「重新同步」鈕
- [x] 6.3 設定頁：SMB host / share / drop 路徑 / 帳密、排程時間（預設 21:30）

## 7. 端到端與防護

- [ ] 7.1 手動 e2e（device-side，待手機；未阻擋 producer code 完成）：實機量測 → 手動鈕 → 確認 `*.json` 落在 NAS inbox（payload 正確、可去重）
- [x] 7.2 secret guardrail：assert SMB 帳密不進 repo（走 `secrets.properties` / 平台安全儲存，已 gitignore）

## 8. Docs & changelog

- [x] 8.1 App `README` / module 文件反映實際 build / run
- [x] 8.2 `CHANGELOG.md [Unreleased]` entry
