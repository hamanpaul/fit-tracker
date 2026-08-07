---
type: add
scope: testpilot
---
TestPilot 模擬器 PR 驗證工具（issue #57）：建立 `scripts/testpilot.sh` 工具腳本與 Gradle `testpilot` 驗證任務，支援自動檢索已合併 PR/Commit、模擬器 (AVD) 背景啟動與偵測、執行 Android connected 測試或實機驗證，並提供 `--dry-run` 模式與測試套件 `scripts/test_testpilot.sh`。
