# Android Instrumented CI Implementation Plan

> **For agentic workers:** 依 task 順序逐一執行；TDD/contract RED 必須先於 workflow production change。Scope 僅 GitHub Actions、workflow contract、OpenSpec、plan與 changelog。

**Goal:** 修復 issue #20，讓每個 PR 與 `main` push 在 KVM emulator 上執行既有 25 個 Android instrumented tests，補上 persistence/WorkManager regression gate。

**Architecture:** 保留現有 `unit-tests` job，新增無 `needs` 的平行 `instrumented-tests` job。Ubuntu runner 依官方步驟啟用 KVM，以釘住 `v2.38.0` 的 `android-emulator-runner` 建立 API 29 x86_64 clean AVD，執行 `:app:connectedDebugAndroidTest`。25 分鐘 timeout 限制成本，connected reports 無論成功或失敗皆保存 7 天。純標準庫 Python contract check 提供本地 RED/GREEN，並由 `unit-tests` job 自動執行。

**Tech Stack:** GitHub Actions、JDK 17、Gradle wrapper 8.11.1、AGP 8.9.1、AndroidX Test、`reactivecircus/android-emulator-runner@v2.38.0`、`actions/upload-artifact@v4`、OpenSpec 1.4.1。

## Global Constraints

- Worktree：`/home/paul_chen/prj_pri/health-integrator-wt/issue-20-instrumented-ci`。
- Branch：`feature/issue-20-instrumented-ci`；base 必須為 `a7e967e903e2805dfdd76e442fb2033e9a92c737`。
- 禁止修改 main checkout、push、開 PR 或 merge。
- 不修改 `app/**`、Room/schema、SDK/AGP/Kotlin/Gradle/dependency 版本、`VERSION` 或 agent convention files。
- Primary-source pin evidence：GitHub Releases API 於 2026-07-15 回傳最新正式 release `v2.38.0`，published `2026-07-05T05:08:18Z`、`draft=false`、`prerelease=false`。
- 共用 `preflight-ci` 腳本不適用本 repo（其尋找 `policy-check.yml` 並跑 pytest）；此 lane 執行 Android repo-specific local gates，PR-context preflight 交由 master。

## Task 1: OpenSpec apply-ready

**Files:**

- Create: `openspec/changes/add-android-instrumented-ci/proposal.md`
- Create: `openspec/changes/add-android-instrumented-ci/design.md`
- Create: `openspec/changes/add-android-instrumented-ci/specs/android-ci/spec.md`
- Create: `openspec/changes/add-android-instrumented-ci/tasks.md`

**Steps:**

1. 依 proposal → design/spec → tasks 順序建立 artifacts。
2. 執行：

   ```bash
   openspec validate add-android-instrumented-ci --strict --no-interactive
   openspec status --change add-android-instrumented-ci --json
   ```

3. 預期 `isComplete: true`，所有 artifacts `done`。

## Task 2: Workflow contract RED

**Files:**

- Create: `tools/check_android_ci_workflow.py`
- Read: `.github/workflows/android-ci.yml`

**Steps:**

1. 先寫純標準庫 contract check，要求：`instrumented-tests`、25 分鐘 timeout、KVM udev/trigger、`@v2.38.0`、API 29、x86_64、connected task、always-upload reports、7 天 retention，以及 `unit-tests` job 自動執行 contract。
2. 在尚未修改 workflow 時執行：

   ```bash
   python3 tools/check_android_ci_workflow.py
   ```

3. 預期 exit 1，至少報 `missing instrumented-tests job`；保存完整 RED output。

## Task 3: Implement emulator job

**Files:**

- Modify: `.github/workflows/android-ci.yml`

**Steps:**

1. 在 `jobs` 下保留既有 `unit-tests` Gradle行為，增加 contract check step，並新增獨立 `instrumented-tests`。
2. job 使用 `ubuntu-latest`、`timeout-minutes: 25`、checkout/setup-java/setup-gradle 現有 refs。
3. 加 GitHub 官方 KVM udev rule、reload與 `trigger --name-match=kvm`。
4. 使用 `reactivecircus/android-emulator-runner@v2.38.0`：`api-level: 29`、`arch: x86_64`、`disable-animations: true`、connected debug task。
5. `actions/upload-artifact@v4` 以 `if: always()` 上傳 connected report/result paths，`retention-days: 7`、`if-no-files-found: warn`。

## Task 4: GREEN verification

**Steps:**

1. Contract與 YAML：

   ```bash
   python3 tools/check_android_ci_workflow.py
   python3 -c "import yaml; yaml.safe_load(open('.github/workflows/android-ci.yml')); print('YAML OK')"
   ```

2. 若 host 有 actionlint 則執行；否則以 contract＋PyYAML＋policy R-15/R-20＋PR實際 parser 補強並明確回報限制。
3. Gradle compile/unit：

   ```bash
   source /home/paul_chen/android-dev/env.sh
   ./gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest
   ```

4. 使用 clean test AVD 執行：

   ```bash
   ./gradlew :app:connectedDebugAndroidTest --stacktrace
   ```

5. 驗證 connected report XML 的 tests/failures/errors/skipped 數量。

## Task 5: Review and governance

**Files:**

- Modify: `CHANGELOG.md`
- Archive: `openspec/changes/add-android-instrumented-ci/**`
- Create: `openspec/specs/android-ci/spec.md`（official archive）

**Steps:**

1. 以 `git diff --check`、scope search與逐行 review 嘗試反駁 timeout、KVM、action pin、report paths及 contract。
2. 修正 Critical/Important findings，重跑 contract/Gradle/connected tests。
3. 在 `[Unreleased]` 新增 issue #20 entry；`VERSION` 保持 `0.0.1`。
4. 將 OpenSpec tasks 全數勾選，執行：

   ```bash
   openspec archive add-android-instrumented-ci --yes
   openspec validate --all --strict --no-interactive
   ```

5. 最終執行：

   ```bash
   python3 -m policy_check --repo .
   python3 tools/check_android_ci_workflow.py
   git diff --check
   git status --short
   ```

6. 以 conventional zh-TW commit 收尾，不 push/PR/merge。
