## 1. 規格與 RED

- [x] 1.1 完成 OpenSpec proposal/design/android-ci delta spec 並 strict validate
- [x] 1.2 建立 Superpowers implementation plan，鎖定 worktree、scope、action pin 與驗收指令
- [x] 1.3 新增 workflow contract check，於 workflow修改前執行並保存預期非零 RED

## 2. Instrumented CI job

- [x] 2.1 在 `android-ci.yml` 新增獨立 `instrumented-tests` job、Ubuntu KVM 與 exact-tag emulator action
- [x] 2.2 設定 API 29 x86_64 clean emulator、25 分鐘 timeout 與 `:app:connectedDebugAndroidTest --stacktrace`
- [x] 2.3 以 `if: always()` 上傳 connected Android test reports，retention 設為 7 天

## 3. 驗證與 review

- [x] 3.1 workflow contract check 翻綠，並通過 YAML parse/actionlint 等價靜態檢查
- [x] 3.2 通過 JVM unit tests、debug APK、debug AndroidTest APK 組建
- [x] 3.3 在 clean emulator 執行完整 connected debug instrumented suite
- [x] 3.4 完成 self/adversarial review，修正重要 findings 後重跑相關驗證

## 4. 治理與收尾

- [x] 4.1 更新 `CHANGELOG.md [Unreleased]` 並確認 `VERSION` 不變
- [x] 4.2 標記 tasks 完成，以官方 CLI archive change，再 strict validate 全部 OpenSpec
- [x] 4.3 執行最終 policy/local gates、確認 scope diff與待提交狀態
