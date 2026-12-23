# TestPilot — Merged PR Emulator Verification Tool

TestPilot (`scripts/testpilot.sh`) 是用於自動化取得已合併 PR 之 Commit，並在 Android 模擬器（Emulator）或實機上執行 connected 測試與驗證的工具腳本。

## 核心功能

1. **已合併 PR Commit 解析**:
   - 可自動檢索最近已合併 PR Commit (`--recent N`)。
   - 可依 PR 編號指定特定 PR Commit (`--pr PR_NUM`)。
   - 可傳入特定 Git Commit Hash (`--commit HASH`)。
2. **模擬器與裝置管理**:
   - 只自動選用已連線的模擬器。測試結束會移除 App 與其中的訓練紀錄，手機或其他裝置必須以 `ANDROID_SERIAL=<serial>` 指定。
   - 若沒有已連線的模擬器且具備 AVD 描述，自動背景啟動 AVD 模擬器 (`emulator -avd <name>`) 並等待 `sys.boot_completed`。
   - 支援 `--skip-emulator` 與 `--jvm-fallback` 選項。
3. **自動化測試與驗證**:
   - 呼叫 `./tools/android-gradle :app:connectedDebugAndroidTest` 執行模擬器整合測試。
   - 支援傳入特定測試類別 (`--test-class FQCN`)。
   - 支援 Gradle 任務 `testpilot` 整合（例如 `./tools/android-gradle testpilot -Ptestpilot.args="--dry-run"`）。

## 使用方式

### 基本命令

```bash
# 1. 預覽（Dry-run）最新已合併 PR Commit 驗證計畫
./scripts/testpilot.sh --dry-run

# 2. 指定 PR #58 Commit 並執行 Dry-run
./scripts/testpilot.sh --pr 58 --dry-run

# 3. 指定最新 1 個已合併 Commit 執行模擬器驗證；要用其他裝置時加上 ANDROID_SERIAL
./scripts/testpilot.sh --recent 1
ANDROID_SERIAL=<serial> ./scripts/testpilot.sh --recent 1

# 4. 指定 AVD 模擬器名稱與單一測試類別
./scripts/testpilot.sh --avd mohot_play --test-class com.hamanpaul.healthintegrator.data.TrainingDaoTest

# 5. 透過 Gradle Task 執行 Dry-run
./tools/android-gradle testpilot
./tools/android-gradle testpilot -Ptestpilot.args="--recent 1 --dry-run"
```

### 命令參數說明

| 參數 | 縮寫 | 說明 |
| --- | --- | --- |
| `--commit <HASH>` | `-c` | 指定特定的 Commit Hash 進行驗證 |
| `--pr <PR_NUM>` | `-p` | 指定 PR 編號取得對應之 Commit Hash |
| `--recent <N>` | `-r` | 取得最近第 N 個合併之 PR Commit（預設: 1） |
| `--avd <NAME>` | `-a` | 指定欲啟動之 AVD 模擬器名稱 |
| `--timeout <SEC>` | `-t` | 等待模擬器開機之 Timeout 秒數（預設: 300 秒） |
| `--test-class <FQCN>` | `-C` | 指定單一 Android connected 測試類別名稱 |
| `--dry-run` | `-n` | 僅解析 Commit 與裝置狀態，不實際執行 Gradle 測試 |
| `--skip-emulator` | `-s` | 若未連接模擬器則不自動啟動 AVD |
| `--jvm-fallback` | `-j` | 無連線模擬器時降級為 JVM 單元測試與 Debug APK 編譯 |
| `--help` | `-h` | 顯示命令說明與使用範例 |

## 測試腳本

已提供單元測試腳本 `scripts/test_testpilot.sh` 驗證 testpilot 工具邏輯：

```bash
./scripts/test_testpilot.sh
```
