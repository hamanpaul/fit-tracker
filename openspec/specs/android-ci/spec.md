# android-ci Specification

## Purpose

定義 Android CI 的 instrumented regression gate：在硬體加速且隔離的 emulator 上執行既有 Android tests，限制執行時間並保留診斷報告，同時以自動 contract check 防止 workflow 關鍵設定回歸。

## Requirements
### Requirement: Instrumented Android regression gate
Android CI SHALL 在每個 pull request 與 `main` push 上執行既有 debug instrumented test suite，且 SHALL 與 JVM unit/build gate 分開為可平行執行的 job。

#### Scenario: Pull request 執行 instrumented suite
- **WHEN** pull request 建立或其 head SHA 更新
- **THEN** CI 啟動獨立的 `instrumented-tests` job
- **AND** job 在 Android emulator 上執行 `:app:connectedDebugAndroidTest`

#### Scenario: Main push 執行 instrumented suite
- **WHEN** commit push 到 `main`
- **THEN** CI 在 Android emulator 上執行相同的 debug instrumented test suite

#### Scenario: Instrumented regression 阻止驗收
- **WHEN** 任一 instrumented test 失敗
- **THEN** `instrumented-tests` job MUST 失敗
- **AND** 最新 SHA 在該 job 通過前 MUST NOT 被宣告可 merge

### Requirement: Hardware-accelerated isolated emulator
Instrumented job SHALL 使用具 KVM hardware acceleration 的 Ubuntu hosted runner與乾淨的 x86_64 Android emulator，且 MUST 釘住 emulator action 的 exact正式 release tag。

#### Scenario: Emulator 環境啟動
- **WHEN** `instrumented-tests` job 開始
- **THEN** workflow 設定 `/dev/kvm` 權限
- **AND** 使用 API 29 default x86_64 image 啟動 emulator
- **AND** 不依賴既有 AVD snapshot 或跨 run 保存的 app data

### Requirement: Bounded execution and diagnostics
Instrumented job MUST 有有限 timeout，且 SHALL 在成功或失敗時保留 connected Android test reports 供診斷。

#### Scenario: Emulator 或測試卡住
- **WHEN** emulator boot 或 connected test 超過 25 分鐘仍未完成
- **THEN** GitHub Actions MUST 終止 job 並標記失敗

#### Scenario: Connected test 結束
- **WHEN** connected test 成功、失敗或中途結束
- **THEN** workflow SHALL 嘗試上傳 connected test HTML/XML outputs
- **AND** report SHALL 使用有限 retention，不永久保存

### Requirement: Workflow contract preflight
Repo SHALL 提供無需額外 Python dependency 的 contract check，驗證 instrumented job 的關鍵靜態契約，且既有 `unit-tests` job MUST 自動執行此 check。

#### Scenario: Instrumented job 契約缺漏
- **WHEN** job名稱、timeout、KVM、action pin、emulator 設定、connected task或 report upload 任一項缺漏
- **THEN** contract check MUST 以非零狀態結束並指出缺漏項目

#### Scenario: Instrumented job 契約完整
- **WHEN** 所有關鍵靜態契約均存在
- **THEN** contract check SHALL 以零狀態結束

#### Scenario: Android CI 執行 contract check
- **WHEN** `unit-tests` job 開始執行
- **THEN** job MUST 在 Gradle tests/build 前執行 workflow contract check
- **AND** contract check 失敗時 `unit-tests` job MUST 失敗
