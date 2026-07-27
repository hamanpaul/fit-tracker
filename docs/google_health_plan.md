# Plan：Google Health (Health Connect) 整合與 API / SDK 遷移規格說明

- 日期：2026-07-27
- 狀態：Draft / Approved
- 專案：`health-integrator` (Android / Jetpack Compose / Health Connect)
- Issue：#42 ([Health Connect] 已改成 Google Health 需重新 Plan 與 UI/文案/規格同步)

---

## 1. 背景與動機

Google 官方將原「Health Connect」品牌與健康生態系整合擴充為 **Google Health (Health Connect)** 平台架構。
在 Android 14+ (API Level 34) 起，Health Connect 已直接納入 Android 系統模組（System Framework Component），並作為 Google 生態系中統一的健康與體適能資料數據樞紐。

`health-integrator` 專案原於 M1 里程碑中設計並實作了 Health Connect 體重/體脂讀取與 NAS 同步 (SMB Drop) 流程。為因應 Google 官方生態系規範與用戶介面文字一致性，本 Issue 完成以下事項：
1. 重寫並更新整合架構與未來 SDK / API 遷移規劃。
2. 同步全 app UI 介面、設定頁與輔助說明文案至「Google Health (Health Connect)」。
3. 擴充 `HealthPermissions` 物件，提供標準化文案與權限狀態輔助函式。
4. 建立 `HealthPermissionsTest` 單元測試，確保文案規範 100% 符合期待。

---

## 2. 架構與 API / SDK 遷移規劃

### 2.1 目前架構 (M1 現況)

```
[Android Device (Android 14+ / SDK 34+)]
   │
   ├─ Google Health (Health Connect) System Framework
   │     │  Record types: WeightRecord, BodyFatRecord, LeanBodyMassRecord
   │     ▼
   ├─ HealthConnectClient (androidx.health.connect.client)
   │     │
   │     ├─ HealthPermissions (READ permissions set & UI constants)
   │     ├─ HealthConnectBodyCompReader (read latest weight & fat %)
   │     └─ AppUi / SettingsScreen (UI rendering & permission grant flow)
   │
   └─ DailySyncScheduler / BodyCompSyncWorker
         │  (Daily 21:30 schedule)
         ▼  SMB drop
   [NAS Inbox: clawed/inbox/health-bodycomp]
```

### 2.2 Google Health Platform 遷移藍圖 (Future Roadmap)

1. **SDK / API Level 升級策略**
   - **現行 SDK**: `androidx.health.connect:connect-client:1.1.0-alpha11`
   - **Android 14+ 系統整合**: 使用 `HealthConnectClient.getSdkStatus(context)` 辨識系統可否直接存取。在 Android 14 (API 34) 以上無需安裝獨立 App，即為 `SDK_AVAILABLE`；舊版 Android (API 28~33) 則透過 APK / Google Play Services 提供相容層。
   - **權限與宣告**:
     - `AndroidManifest.xml` 中保留 `<queries><package android:name="com.google.android.apps.healthdata" /></queries>` 確保套件可見性（修復 Issue #39 經驗收之機制）。
     - `ViewPermissionUsageActivity` intent alias 確保使用者可在 Android 設定中點選權限說明頁。

2. **資料模型與擴充規劃**
   - 目前支援紀錄型態：
     - `WeightRecord`（體重）
     - `BodyFatRecord`（體脂率）
     - `LeanBodyMassRecord`（去脂體重，預留）
   - 未來擴充型態（M3 / Garmin + 體脂校正）：
     - `ExerciseSessionRecord`（訓練紀錄雙向同步）
     - `HeartRateRecord`（訓練心率）
     - `ActiveCaloriesBurnedRecord`（動態熱量）

3. **錯誤處理與防禦機制**
   - 無權限存取時保持 UI 輔助提示：「Google Health (Health Connect) 權限：未授權」。
   - 未安裝 / SDK 不可用時提示：「此裝置未提供 Google Health (Health Connect)（請安裝或更新 Google Health (Health Connect)）。」

---

## 3. UI 與文案同步規範

所有面向使用者的介面、按鈕、提示文字與權限說明，統一使用 `Google Health (Health Connect)`：

| 位置 / 角色 | 原文案 | 更新後規範文案 |
| :--- | :--- | :--- |
| `StatusScreen` SDK 未提供提示 | 此裝置未提供 Health Connect（請安裝或更新 Health Connect）。 | 此裝置未提供 Google Health (Health Connect)（請安裝或更新 Google Health (Health Connect)）。 |
| `StatusScreen` 權限狀態提示 | Health Connect 權限：已授權 / 未授權 | Google Health (Health Connect) 權限：已授權 / 未授權 |
| `StatusScreen` 授權按鈕 | 授權 Health Connect | 授權 Google Health (Health Connect) |
| `SettingsScreen` (Training) 說明 | 手填摘要（算 KCAL 用；日後可由 Health Connect 撈） | 手填摘要（算 KCAL 用；日後可由 Google Health (Health Connect) 撈） |

---

## 4. 單元測試與驗證計畫 (TDD)

1. **單元測試**: `app/src/test/java/com/hamanpaul/healthintegrator/health/HealthPermissionsTest.kt`
   - 驗證 `HealthPermissions.READ` 包含 3 項必要讀取權限。
   - 驗證 `HealthPermissions` 提供之品牌名稱、狀態提示、未提供提示、授權按鈕文字與設定頁提示文字皆符合 `Google Health (Health Connect)` 規範。
2. **建置驗證**: 執行 `./gradlew testDebugUnitTest` 確保 100% 通過。
3. **Policy 檢查**: 執行 `python3 -m policy_check --repo .` 確保無任何條規違反。
