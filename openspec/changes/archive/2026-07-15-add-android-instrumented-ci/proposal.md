## Why

Issue #20 指出現行 `android-ci` 只執行 JVM unit tests 與 debug APK 組建，未執行 `app/src/androidTest` 的 25 個 instrumented tests。Room DAO、repository、DataStore preferences、WorkManager 與 Android asset decode 的 regression 因此可能在 CI 綠燈時進入 `main`。

## What Changes

- 在既有 `.github/workflows/android-ci.yml` 新增獨立且可與 unit tests 平行執行的 `instrumented-tests` job。
- 於 `ubuntu-latest` 啟用 KVM，使用釘住 exact release tag 的 Android emulator action 啟動乾淨的 x86_64 emulator。
- 執行 `:app:connectedDebugAndroidTest`，以 bounded timeout 避免 emulator boot 或測試永久卡住。
- 無論成功或失敗皆上傳 connected Android test reports，供失敗診斷與驗收。
- 新增最小 workflow contract check，讓 emulator job 的關鍵契約可在 PR 前本地驗證，並由既有 `unit-tests` job 自動執行以防回歸。

## Out of Scope

- 不修改 app behavior、Room schema、production Kotlin code或既有 instrumented test cases。
- 不升級 Android SDK、AGP、Kotlin、Gradle wrapper 或任何 app dependency。
- 不引入 Gradle Managed Devices、API-level matrix、AVD snapshot cache 或 flaky-test retry。
- 不把需要 Health Connect consent 與真實裝置資料的 manual e2e 納入 CI。
- 不變更 `VERSION`，也不產出 release/test APK。

## Capabilities

### New Capabilities

- `android-ci`: Android CI 除既有 JVM/build gate 外，新增可診斷、有限時且使用 emulator 的 instrumented regression gate。
