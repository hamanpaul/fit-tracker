<!-- managed-by: hamanpaul/paulsha-conventions@v1.0.19 -->
<!-- 若修改此檔，同步更新 CLAUDE.md / AGENTS.md / GEMINI.md / .github/copilot-instructions.md 四份 -->
policy_version: 1.0.19

# Agent Policy Checklist

本 repo 受 hamanpaul project policy v1.0.19 管轄。
所有 agent 進入 session 時，必須依下列 checklist 行動。

## 本 repo 的 profile
- policy_profile: `stage-driven` （見 `.project-policy.yml`）
- policy_version: `1.0.19`

## 動工前
- [ ] 確認當前分支不是 `main`
  - 若在 `main`，先開 `feature/<slug>` 分支
  - 若在 `feature/*`，可直接工作，或再開 `wt/<feature>/<subtask>`
- [ ] 若本任務跨多個子項，先建議用 `git worktree` 拆開

## 改 code 時
- [ ] 同一 PR 必須同步更新 `CHANGELOG.md [Unreleased]`
- [ ] 除非可明確標示為 docs-only / test-only / chore，否則不得省略 CHANGELOG
- [ ] code_paths 涵蓋的檔案變動皆視為 code change

## 改版號時（release 觸發時）
- [ ] 嚴格遵循 `<MAJOR>.<MINOR>.<PATCH>[-fix.N]`
- [ ] PATCH bump 對應 profile：
  - `stage-driven`: 一個 stage 落地
  - `flat`: 一個 feature batch 完成
- [ ] MINOR bump 需滿足：feature 群組全 landed + 7 天無 hotfix
- [ ] MAJOR bump 需使用者明確核可

## 完成任務（claim done）前
- [ ] `CHANGELOG.md [Unreleased]` 有對應 entry（或 PR 標 `skip-changelog` + 理由）
- [ ] `VERSION` 內容與意圖一致（release label PR 才可偏離 latest tag）
- [ ] `.github/pull_request_template.md` checklist 全勾
- [ ] `python3 -m policy_check --repo .` 無任何 failure
- [ ] 若本 repo 有額外測試 / lint / build 指令，需一併通過
- [ ] 若跳過任何檢查，PR 必須帶對應豁免 label + 理由

## 禁止
- 直接 commit 到 `main`
- 建立不符合命名規則的分支（必須 `feature/<slug>` 或 `wt/<feature>/<subtask>`）
- 發明新 `policy-exempt:*` label（**只能用 policy 列舉的白名單**）
- 修改本檔而不同步其他三份 agent convention 檔
- 測試 APK 嚴禁建立 GitHub Releases；必須放至 `test-apks` 分支（命名為 `fit-tracker-YYYY-MM-DD.apk`）

## Exemption Labels 白名單
僅允許使用以下 labels 豁免對應規則（其他一律視同未豁免）：
- `policy-exempt:readme-sections` — R-02 README 必備段落
- `policy-exempt:changelog-format` — R-04 CHANGELOG 格式
- `policy-exempt:pr-title` — R-10 PR title conventional-commit 格式
- `policy-exempt:branch-name` — R-12 分支來源規則
- `policy-exempt:agent-files` — R-13 agent convention files 存在
- `policy-exempt:cli-help` — R-16 CLI help 同步
- `skip-changelog` — R-09 code 變動要求 CHANGELOG entry（特殊用途，需附理由）
- `wip` — R-11 自動通過 PR body checkbox 未全勾（work in progress）

---

<!-- 以下為 fit-tracker 專案進度追蹤；非 paulsha-conventions 政策內容（政策 checklist 見上、含 policy_version）。 -->

# 專案追蹤 (Project Tracker)

> 更新：2026-12-25。只做重訓記錄的離線 Android App（復刻 MOHOT 重訓核心）；原名 health-integrator。

## 架構

- **App**：Kotlin + Android 內建 View，沒有 UI 函式庫。純邏輯（`training/`）可 JVM 單元測試；`data/`（Room）、`settings/`（DataStore）、`ui/training/` 以 instrumented tests 驗。
- **畫面**：`MainActivity` → `TrainingRoot`（導覽、寫入結果）→ `CalendarScreens`／`WorkoutScreens`／`ExercisePicker`／`Editors`／`SettingsScreen`。
- **資料**：`TrainingRepository` 是唯一入口。讀取結果有記憶體快取，新的寫入一律走 `mutation`／`workoutMutation`，不要直接呼叫 DAO 寫入（`RepositoryCacheTest`）。
- **畫面元件**：`Kit.kt` 是共用元件（按鈕、標籤、輸入欄、對話框、清單）；UI 測試一律透過 `ViewRule`。
- **記憶體**：每多一個全螢幕緩衝區約 10 MB，冷啟動要維持只畫一個 frame（`adb shell dumpsys gfxinfo com.hamanpaul.healthintegrator` 的 `Total frames rendered`）。會在啟動後觸發重繪的東西都要避免，例如一開始就建立 `RippleDrawable`，或加入 EmojiCompat。縮圖是硬體點陣圖，GC 回收得慢，所以沒有任何列使用時由 `recycleIfUnused` 立刻回收；改動清單或快取時要跑 `ExerciseThumbTest`，回收到顯示中的圖會閃退。
- **備份**：`Backup` 是匯出檔格式，直接序列化三個 Entity。舊檔必須一直讀得進來：`BackupFormatTest` 的第 1 版字串不可修改，欄位有不相容的更動時提高 `FORMAT` 並保留舊格式的讀取。匯入在單一交易內整份取代。
- **離線**：沒有網路權限，不要加回來。

## 不可更動（改了會讓手機上的訓練紀錄消失）

- 正式版的 `applicationId` 與 `namespace` = `com.hamanpaul.healthintegrator`；debug 版加上 `.debug`，是獨立的 App，裝置測試才碰不到正式版的紀錄，不要拿掉。改名只改顯示名稱、APK 檔名與 repo 名。
- 資料庫檔名 `health-integrator.db`、DataStore 名稱 `training_prefs`。
- Room schema（version 3，identity hash `841232ff05ed8f812038ccaf1413c535`）：`DatabaseProvider` 使用 destructive fallback，欄位、索引或外鍵要改必須先寫 Migration。
- 正式版的簽章金鑰：指紋寫在 `scripts/android-release.py` 的 `SIGNER_SHA256`，金鑰在 repo 外的 `~/.config/fit-tracker/`。不可更換，也不可提交；詳見 `docs/release.md`。

## 建置與測試

- `./tools/android-gradle :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease`；JDK 17、Android SDK 36。沒有正式金鑰時，release 只會產出未簽章的 APK。
- 發行：版號只改 `VERSION`（`versionCode` 由它換算，每版必須變大），成品一律由 `scripts/android-release.py` 產出，附在 GitHub Release。
- 裝置測試：`:app:connectedDebugAndroidTest` 會在所有已連線裝置上執行，結束後解除安裝測試版（`.debug`）；仍以 `ANDROID_SERIAL` 指定測試裝置，避免在日常手機上執行。v0.0.4 以前的 commit 沒有 `.debug`，在那些版本上跑測試會刪掉手機上的正式版與紀錄。
- 版本基線：AGP 9.5.3（內建 Kotlin 支援）/ Kotlin 2.4.21 / Gradle 9.9.4 / Room 2.8.5 / compileSdk 36 / targetSdk 34 / minSdk 26。

## 文件索引

- 規格：`openspec/specs/{training-core, android-ci}/`；封存 change：`openspec/changes/archive/`。
- 設計與實作計畫（歷史紀錄）：`docs/superpowers/`。
- 體脂同步、SMB 與 Garmin 匯出已於 2026-12-23 移除；最後一個包含它們的 commit 是 `e36195a`。
