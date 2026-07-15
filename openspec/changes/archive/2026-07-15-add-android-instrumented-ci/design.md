## Context

目前 `.github/workflows/android-ci.yml` 的 `unit-tests` job 只跑 `:app:testDebugUnitTest` 與 `:app:assembleDebug`。repo 已有 12 個 Android instrumentation test classes、共 25 個 `@Test`，涵蓋 Room、repository、DataStore、WorkManager 與 Android asset decode，但 CI 不會執行它們。Issue #20 要把既有本地 emulator 緩解措施提升為 PR 與 main push 的自動 gate。

GitHub 於 2024-04-02 宣布 2-vCPU hosted Linux runners 可使用 Android emulator hardware acceleration；`ReactiveCircus/android-emulator-runner` 的 2026-07-05 最新正式 release 為 `v2.38.0`。

## Goals / Non-Goals

**Goals:**

- 保留快速的 JVM/build job，另以平行 job 執行完整 debug instrumented suite。
- 使用 KVM 加速的乾淨 x86_64 emulator，避免 dirty app data 影響 DataStore default assertions。
- 以 timeout 限制 emulator boot/test 卡住的成本。
- 讓 workflow 關鍵契約可在 PR 前本地檢查，並保留 connected test report 供診斷。

**Non-Goals:**

- 不改 app、Room/schema、現有測試、SDK/AGP/Kotlin/Gradle/dependency 版本或 `VERSION`。
- 不做 API matrix、Managed Devices、AVD snapshot cache、retry 或真實 Health Connect e2e。

## Decisions

### 獨立平行 job，而非擴充 unit-tests job

新增 `instrumented-tests` job，與 `unit-tests` 共享 workflow trigger/concurrency，但沒有 `needs` 關係。如此可保留約 2–4 分鐘的快速 unit/build signal，emulator 下載或 boot 失敗也不會掩蓋 JVM 結果。

### Ubuntu KVM + exact-version emulator action

job 使用 `ubuntu-latest`，依 GitHub 官方方式建立 `/dev/kvm` udev rule，使用 `reactivecircus/android-emulator-runner@v2.38.0`。釘 exact release tag 可避免 major tag 漂移，且符合 repo policy R-15 的 tag/SHA 規則。

### API 29 default x86_64 image

API 29 高於 app `minSdk 26`，足以執行目前 Room/DataStore/WorkManager/asset tests；這些 tests 不需要 Google APIs 或 Health Connect provider。`x86_64` 可使用 KVM，default target 比 Google APIs image 更小。此 change 只建立單一穩定 regression gate，不做 API matrix。

### Bounded execution 與 failure artifacts

job 設 `timeout-minutes: 25`。執行 `./gradlew :app:connectedDebugAndroidTest --stacktrace`，並以 `actions/upload-artifact@v4` 的 `if: always()` 上傳 `app/build/reports/androidTests/connected/**` 與 `app/build/outputs/androidTest-results/connected/**`，保留 7 天。

### 純標準庫 workflow contract check

新增 `tools/check_android_ci_workflow.py`，以 Python 標準庫檢查 job、timeout、KVM、exact action tag、API/arch、connected task 與 report artifact 契約；既可在 PR 前本地執行，也由 `unit-tests` job 在 Gradle 前自動執行，避免 contract 成為未被執行的 dead check。它不是 GitHub Actions parser；YAML syntax/action semantics 另以 YAML parse、actionlint、policy 與 PR 上實際 workflow 補強。

## Risks / Trade-offs

- Emulator job 每個 PR/main push 增加約 10–15 分鐘與 Actions 用量 → 平行執行、25 分鐘 timeout，第一版不增加 matrix/cache。
- GitHub image或 SDK mirror 暫時失敗 → report/log 保留；不以 retry 掩蓋產品測試 flake。
- Dirty emulator data 會污染 DataStore defaults → CI action每次建立乾淨 AVD；本地驗證使用 disposable/清空 app data 的 test AVD。
- `ubuntu-latest` image 漂移 → action釘 exact tag、Gradle wrapper/依賴維持現狀，PR check 作最終權威驗證。
- Branch protection 在此 private repo 不可用 → orchestrator 必須人工確認最新 SHA 的 `instrumented-tests` 成功才 merge。

## Migration Plan

1. 在 feature worktree 加入 contract check 與 workflow job，先取得 RED 再翻綠。
2. 本地完成 compile 與 clean emulator connected suite。
3. archive OpenSpec、更新 changelog，通過本地 gates 後交由 master 開 PR。
4. PR 上觀察首次真實 Ubuntu/KVM job；失敗時以 log/report 修正並重新驗證。

Rollback 為移除 `instrumented-tests` job、contract check 與對應文件/changelog，不影響 app binary 或資料。

## Open Questions

無。API matrix、snapshot cache 與 runner duration最佳化留待有實測資料後另案處理。
