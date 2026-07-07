# CI Policy Gate Implementation Plan

> **For agentic workers:** 依 task 順序逐一執行，每個 checkbox step 完成後勾選。TDD：紅燈先行。

**Goal:** 把 paulsha-conventions policy check 與 Android JVM unit tests 接進 GitHub Actions，讓每個 PR 自動把關（issue #8），不再依賴手動 `python3 -m policy_check`。

**Architecture:** 兩個獨立 workflow：`.github/workflows/policy.yml` 作為 `hamanpaul/paulsha-conventions` reusable workflow 的 caller（caller 釘 tag `v1.0.12`，policy engine 釘 v1.0.8 的 commit SHA），在 PR 事件上自動跑全套 policy 規則；`.github/workflows/android-ci.yml` 在 `ubuntu-latest` 上以 temurin JDK 17 + Gradle cache 跑 `:app:testDebugUnitTest` 與 `:app:assembleDebug`。無 app 程式碼變更、無 Room/schema 變更、無 openspec change（CI chore）。

**Tech Stack:** GitHub Actions（`actions/checkout@v4`、`actions/setup-java@v4`、`gradle/actions/setup-gradle@v4`）、`hamanpaul/paulsha-conventions` 的 `reusable-policy-check.yml`（`workflow_call`）、Gradle 8.11.1 / AGP 8.9.1 / Kotlin 2.0.20、policy_check（Python，本機已裝 1.0.4）。

## Global Constraints

- 工作目錄：git worktree。建立指令：`git -C /home/paul_chen/prj_pri/health-integrator fetch origin && git -C /home/paul_chen/prj_pri/health-integrator worktree add <WT> -b feature/<slug> origin/main`。本 plan 指定值：`<WT>` = `/home/paul_chen/.claude/jobs/f626be19/tmp/wt-ci-policy-gate`、`<slug>` = `ci-policy-gate`（分支 `feature/ci-policy-gate`）。所有後續指令在 `<WT>` 內執行。
- 本 plan 檔位於 `/home/paul_chen/prj_pri/health-integrator/docs/superpowers/plans/2026-07-07-ci-policy-gate.md`（main 工作樹、尚未 commit）。第一個 task 的第一步：`cp` 本 plan 檔到 `<WT>/docs/superpowers/plans/` 並 `git add` + commit（`docs(plan): ...`）。
- Gradle 前先 `source ~/android-dev/env.sh`；驗證指令 `./gradlew :app:testDebugUnitTest` 與 `:app:assembleDebug`（instrumented 測試寫好並確保 `:app:assembleDebugAndroidTest` 可編譯即可，不需啟模擬器——orchestrator 會在 review 時跑）。本 plan 不新增任何測試檔，僅沿用既有 26 個 JVM test 檔作為 CI 驗證對象。
- `CHANGELOG.md [Unreleased]` 必須有對應 entry（R-09；`**/*.md` 也算 code path，`.github/**` 亦然——本 plan 新增的 workflow 檔會觸發 R-09）。
- PR：title 走 `^(feat|fix|docs|refactor|test|build|ci|chore)(\(scope小寫\))?: subject`；body 用 `.github/pull_request_template.md` 七個 checkbox 全勾（附勾選理由）；提及 issue 一律用 `Closes #N`（R-17）；結尾加「🤖 Generated with GitHub Copilot CLI」。開 PR 後停手，不 merge（orchestrator 負責 review 與 merge）。
- 政策紅線：不得動 `policy_version`、`.paul-project.yml`、`AGENTS.md`/`GEMINI.md`/`.github/copilot-instructions.md` 的政策段、`CLAUDE.md` 政策段；不得直接 commit main；`python3 -m policy_check --repo .` 必須 fail: 0。
- openspec CLI 可用（1.4.1）。需要 openspec change 的 plan：建 `openspec/changes/<change-id>/`（proposal.md、tasks.md、specs/<capability>/spec.md delta），`openspec validate <change-id> --strict` 必須過；實作完成後在同一 branch 執行 `openspec archive <change-id> --yes`（P4 慣例：archive 併在同一 PR）。參考結構：`openspec/changes/archive/2026-06-29-2026-06-30-training-list-polish/`。**本 plan 為 CI chore，不需 openspec change**——不建 `openspec/changes/`、不執行 archive。
- workflow 檔無法本地執行。驗證採三層：(1) YAML 自查 `python3 -c "import yaml; yaml.safe_load(open('<檔>'))"`；(2) `python3 -m policy_check --repo .` 本地 fail: 0（本機引擎 1.0.4 含 R-15 workflow pinning 與 R-20 policy_version 同步規則，會實際掃描 `.github/workflows/`）；(3) 其餘由 PR 上實際 checks 驗證（orchestrator 觀察）。
- R-15：workflow 內所有 `uses: ...@<ref>` 的 `<ref>` 只能是 tag（如 `v4`、`v1.0.12`）或 40 字元 commit SHA；禁 `@main`/`@master` 等 branch ref。
- R-20：workflow 檔內出現的 `policy_version:` semver 字面值必須等於 `.paul-project.yml` 的 `1.0.0`。注意：R-20 的 regex 要求該行在版本字串後直接結束——**`policy_version: "1.0.0"` 該行不得掛行尾註解**，註解寫在上一行。
- policy engine 釘 v1.0.8 的 commit `8337bea081422302707a39d2b03fb4eded132dda`（已用 `git rev-parse 'v1.0.8^{commit}'` 對 `hamanpaul/paulsha-conventions` 驗證）：v1.0.9 起 R-09 改驗 `changelog.d/` fragment，本 repo 用 `CHANGELOG.md [Unreleased]` 條目流程，釘 ≥v1.0.9 會讓每個 code PR fail R-09。caller 的 `uses:` 釘 tag `@v1.0.12`（reusable workflow 的 caller contract 自 v1.0.8 起不變，且 v1.0.10 起 workflow 才含 R-22 所需的 universal-ctags 安裝 step），engine 與 workflow 分開釘。
- 禁止：在 `.paul-project.yml` 加 `conventions_engine` key（會啟動 R-23 且與 policy_version 1.0.0 打架）；發明白名單以外的 `policy-exempt:*` label。
- `policy_engine_ref` 必須是 40 字元小寫 hex 完整 commit SHA——reusable workflow 的第一個 step 會用 regex `^[0-9a-f]{40}$` 驗證，tag / short SHA 會直接 fail。

---

### Task 1: 建立 worktree 並落地 plan 檔

**Files:**
- Create: `/home/paul_chen/.claude/jobs/f626be19/tmp/wt-ci-policy-gate/`（git worktree，分支 `feature/ci-policy-gate`，基於 `origin/main`）
- Create: `/home/paul_chen/.claude/jobs/f626be19/tmp/wt-ci-policy-gate/docs/superpowers/plans/2026-07-07-ci-policy-gate.md`（從 main 工作樹複製）
- Test: 無（環境準備 task；以指令輸出驗證）

**Interfaces:**
- Consumes: `origin/main`（HEAD 應為 `6a6cf91` Merge PR #18 或其後繼）；本 plan 檔於 main 工作樹的路徑（見 Global Constraints）。
- Produces: 可工作的 worktree `<WT>`＋分支 `feature/ci-policy-gate`——後續所有 task 的執行目錄；plan 檔已 commit 進分支。

**Steps:**

- [ ] 建立 worktree（分支自 `origin/main`）：
  ```bash
  mkdir -p /home/paul_chen/.claude/jobs/f626be19/tmp
  git -C /home/paul_chen/prj_pri/health-integrator fetch origin
  git -C /home/paul_chen/prj_pri/health-integrator worktree add /home/paul_chen/.claude/jobs/f626be19/tmp/wt-ci-policy-gate -b feature/ci-policy-gate origin/main
  ```
  預期輸出含：`Preparing worktree (new branch 'feature/ci-policy-gate')`。
- [ ] 確認分支與起點：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-ci-policy-gate
  git branch --show-current
  git log --oneline -1
  ```
  預期：`feature/ci-policy-gate`；log 第一行為 `origin/main` 的 HEAD（如 `6a6cf91 Merge pull request #18 ...`）。
- [ ] 複製 plan 檔進 worktree 並 commit：
  ```bash
  cp /home/paul_chen/prj_pri/health-integrator/docs/superpowers/plans/2026-07-07-ci-policy-gate.md /home/paul_chen/.claude/jobs/f626be19/tmp/wt-ci-policy-gate/docs/superpowers/plans/
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-ci-policy-gate
  git add docs/superpowers/plans/2026-07-07-ci-policy-gate.md
  git commit -m "docs(plan): add ci-policy-gate implementation plan (issue #8)"
  ```
  預期：commit 成功，`1 file changed`。
- [ ] 紅燈基線確認（目前 repo **沒有任何 CI gate**）：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-ci-policy-gate
  ls .github/workflows
  python3 -m policy_check --repo . | grep -E 'fail:|warn:|R-20'
  ```
  預期：`ls: cannot access '.github/workflows': No such file or directory`；policy_check 輸出 `- fail: 0`、`- warn: 0`，且 R-20 訊息為 `No .github/workflows directory; R-20 not applicable.`——此即本 plan 要翻綠的「紅燈」：政策檢查目前完全沒有 CI 強制點。

---

### Task 2: `.github/workflows/policy.yml` — policy check PR gate

**Files:**
- Create: `/home/paul_chen/.claude/jobs/f626be19/tmp/wt-ci-policy-gate/.github/workflows/policy.yml`
- Test: 無自動化測試檔（workflow 無法本地執行）；驗證 = YAML parse + `policy_check` 本地掃描（R-15/R-20 會實際檢查此檔）+ PR 上實際 check（orchestrator 觀察）

**Interfaces:**
- Consumes: `hamanpaul/paulsha-conventions/.github/workflows/reusable-policy-check.yml@v1.0.12`（`workflow_call`；inputs 全為 required：`policy_profile: string`、`policy_version: string`、`policy_engine_ref: string`——40 字元小寫 hex commit SHA，workflow 內 regex `^[0-9a-f]{40}$` 驗證，tag/short SHA 被拒）。reusable workflow 內部的 `run.sh` 會驗 `policy_profile`/`policy_version` 與 caller repo `.paul-project.yml` 一致（`stage-driven` / `1.0.0`）。
- Produces: 每個 PR 上的 GitHub check `policy / check`（跑 policy 規則全套，PR title/body/labels/base/head 自動從 event payload 帶入，啟用 R-10/R-11/R-12/R-17 等 PR-context 規則）。

**Steps:**

- [ ] 建立 workflow 目錄並寫入 `policy.yml`（完整內容如下，一字不差）：
  ```bash
  mkdir -p /home/paul_chen/.claude/jobs/f626be19/tmp/wt-ci-policy-gate/.github/workflows
  ```
  寫入 `/home/paul_chen/.claude/jobs/f626be19/tmp/wt-ci-policy-gate/.github/workflows/policy.yml`：
  ```yaml
  name: policy

  # types 含 edited/labeled/unlabeled：PR title、body checkbox、豁免 label 修正後 gate 會自動重跑
  #（R-10/R-11/R-17 這類規則的輸入就是 title/body/labels）。
  on:
    pull_request:
      types: [opened, edited, reopened, synchronize, labeled, unlabeled]

  permissions:
    contents: read

  jobs:
    policy:
      # caller 釘 tag v1.0.12：reusable workflow 的 caller contract（三個 inputs）自 v1.0.8 起不變，
      # 且 v1.0.10 起 workflow 內才有 R-22 所需的 universal-ctags 安裝 step，故 workflow 與 engine 分開釘。
      uses: hamanpaul/paulsha-conventions/.github/workflows/reusable-policy-check.yml@v1.0.12
      with:
        policy_profile: stage-driven
        # 必須等於 .paul-project.yml 的 policy_version（reusable workflow 的 run.sh 會驗、R-20 也會驗）。
        policy_version: "1.0.0"
        # policy engine 釘 v1.0.8（tag v1.0.8 的 commit）：最後一版 R-09 驗 CHANGELOG.md [Unreleased]
        # bullet 的引擎。v1.0.9 起 R-09 改驗 changelog.d/<name>.md fragment——本 repo 採
        # [Unreleased] 條目流程，釘 >= v1.0.9 會讓每個 code PR 都 fail R-09。
        # 升級 engine >= v1.0.9 前，必須先把本 repo 遷移到 changelog.d/ fragment 流程。
        policy_engine_ref: 8337bea081422302707a39d2b03fb4eded132dda
  ```
- [ ] YAML 自查（紅燈檢查：語法錯會直接 exception）：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-ci-policy-gate
  python3 -c "import yaml; yaml.safe_load(open('.github/workflows/policy.yml')); print('YAML OK: policy.yml')"
  ```
  預期輸出：`YAML OK: policy.yml`。
- [ ] policy_check 本地掃描（R-15 會驗 `@v1.0.12` 為合法 tag ref；R-20 會驗 `policy_version: "1.0.0"` 字面值與 `.paul-project.yml` 一致）：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-ci-policy-gate
  python3 -m policy_check --repo . | grep -E 'fail:|warn:|R-15|R-20'
  ```
  預期：`- fail: 0`、`- warn: 0`；`R-15` 與 `R-20` 標題行均為 pass（`:white_check_mark:`）。若 R-20 fail，檢查 `policy_version: "1.0.0"` 該行是否掛了行尾註解（不允許，見 Global Constraints）。
- [ ] Commit：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-ci-policy-gate
  git add .github/workflows/policy.yml
  git commit -m "ci: add policy-check PR gate via paulsha-conventions reusable workflow"
  ```
  預期：commit 成功，`1 file changed`。

---

### Task 3: `.github/workflows/android-ci.yml` — JVM unit tests + assemble gate

**Files:**
- Create: `/home/paul_chen/.claude/jobs/f626be19/tmp/wt-ci-policy-gate/.github/workflows/android-ci.yml`
- Test: 沿用既有 26 個 JVM test 檔（`app/src/test/`）；本地以與 CI 完全相同的指令 `./gradlew :app:testDebugUnitTest :app:assembleDebug` 驗證

**Interfaces:**
- Consumes: `actions/checkout@v4`、`actions/setup-java@v4`（`distribution: temurin`、`java-version: "17"`）、`gradle/actions/setup-gradle@v4`（內建 Gradle cache）；Gradle tasks `:app:testDebugUnitTest`、`:app:assembleDebug`（repo 內已 commit gradle wrapper 8.11.1）。
- Produces: PR 與 push-main 上的 GitHub check `android-ci / unit-tests`。

**Steps:**

- [ ] 寫入 `/home/paul_chen/.claude/jobs/f626be19/tmp/wt-ci-policy-gate/.github/workflows/android-ci.yml`（完整內容如下，一字不差）：
  ```yaml
  name: android-ci

  on:
    pull_request:
    push:
      branches: [main]

  permissions:
    contents: read

  concurrency:
    group: android-ci-${{ github.ref }}
    cancel-in-progress: true

  jobs:
    unit-tests:
      runs-on: ubuntu-latest
      steps:
        - uses: actions/checkout@v4
        - uses: actions/setup-java@v4
          with:
            distribution: temurin
            java-version: "17"
        # gradle/actions/setup-gradle@v4 內建 Gradle 快取。ubuntu-latest runner 已內建
        # 授權完成的 Android SDK（/usr/local/lib/android/sdk），AGP 8.9.1 會自動補下載
        # android-36 platform/build-tools，因此不需要 android-actions/setup-android，
        # 也不需要手動接受 licence。SMB 整合測試（SmbDropWriterIntegrationTest）以
        # assumeTrue 偵測本地 Samba，CI 上無 Samba 會自動 skip、不會紅。
        - uses: gradle/actions/setup-gradle@v4
        - name: Run JVM unit tests and assemble debug APK
          run: ./gradlew :app:testDebugUnitTest :app:assembleDebug
  ```
- [ ] YAML 自查：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-ci-policy-gate
  python3 -c "import yaml; yaml.safe_load(open('.github/workflows/android-ci.yml')); print('YAML OK: android-ci.yml')"
  ```
  預期輸出：`YAML OK: android-ci.yml`。
- [ ] policy_check 本地掃描（新檔的三個 `uses:@v4` 均為合法 tag ref）：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-ci-policy-gate
  python3 -m policy_check --repo . | grep -E 'fail:|warn:|R-15|R-20'
  ```
  預期：`- fail: 0`、`- warn: 0`；R-15 / R-20 pass。
- [ ] 本地以 **CI 完全相同的指令** 跑測試與組建（等效於 CI 綠燈預演；fresh worktree 首次組建約需數分鐘）：
  ```bash
  source ~/android-dev/env.sh
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-ci-policy-gate
  ./gradlew :app:testDebugUnitTest :app:assembleDebug
  ```
  預期：結尾 `BUILD SUCCESSFUL`，無 failed tests。若失敗：不是本 plan 的變更造成（本 plan 未動任何 Kotlin/Gradle 檔），先確認 worktree 基於最新 `origin/main`，再回報 orchestrator，不要自行改 app 程式碼。
- [ ] Commit：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-ci-policy-gate
  git add .github/workflows/android-ci.yml
  git commit -m "ci: add android unit-test and assemble-debug workflow"
  ```
  預期：commit 成功，`1 file changed`。

---

### Task 4: 收尾與 PR（CHANGELOG、policy check、push、gh pr create）

**Files:**
- Modify: `/home/paul_chen/.claude/jobs/f626be19/tmp/wt-ci-policy-gate/CHANGELOG.md`（行 6-9：`## [Unreleased]` 下的 `### Added` 標題行之後插入一個新 bullet，成為該節第一條；行號基於 `origin/main` `6a6cf91`）
- Test: `python3 -m policy_check --repo .` fail: 0；PR 上的 `policy` 與 `android-ci` checks 由 orchestrator 觀察

**Interfaces:**
- Consumes: `gh` CLI（已授權）；`.github/pull_request_template.md` 的七個 checkbox 原文；issue #8（`chore(policy): 把 paulsha-conventions 強制執行接進 CI（目前無 workflow gate）`）。
- Produces: PR `feature/ci-policy-gate` → `main`，title `ci: add policy-check and android unit-test gates`，body 含 `Closes #8`。**開 PR 後停手。**

**Steps:**

- [ ] 在 `CHANGELOG.md` 的 `## [Unreleased]` → `### Added` 標題行（目前為第 8 行，檔內僅此一個 `### Added`）的下一行插入以下整段作為第一個 bullet（一字不差、單行）：
  ```markdown
  - CI gates（GitHub Actions，issue #8）：新增 `.github/workflows/policy.yml`——每個 PR 呼叫 `hamanpaul/paulsha-conventions` reusable workflow 自動跑 policy 規則全套（caller 釘 tag `v1.0.12`；policy engine 釘 v1.0.8 commit `8337bea081422302707a39d2b03fb4eded132dda`，最後一版 R-09 驗 `CHANGELOG.md [Unreleased]` 的引擎——升級 engine ≥v1.0.9 前需先把 repo 遷移到 `changelog.d/` fragment 流程）；新增 `.github/workflows/android-ci.yml`——PR 與 push main 時於 `ubuntu-latest`（temurin JDK 17 + Gradle cache，runner 內建 Android SDK）跑 `./gradlew :app:testDebugUnitTest :app:assembleDebug`，同 ref 併發自動取消。policy 把關自此不再依賴手動 `python3 -m policy_check`。
  ```
- [ ] 驗證插入位置：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-ci-policy-gate
  sed -n '6,10p' CHANGELOG.md
  ```
  預期：依序看到 `## [Unreleased]`、空行、`### Added`、新 bullet（`- CI gates（GitHub Actions，issue #8）：...`）、原第一條（`- 重訓 add-exercise + set-logging 操作 UI P3...`）。
- [ ] Commit CHANGELOG：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-ci-policy-gate
  git add CHANGELOG.md
  git commit -m "docs(changelog): add CI gates entry under [Unreleased]"
  ```
  預期：commit 成功，`1 file changed`。
- [ ] 最終驗證（三項全過才能開 PR）：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-ci-policy-gate
  python3 -m policy_check --repo . | grep -E 'fail:|warn:'
  git status --short
  git log --oneline origin/main..HEAD
  ```
  預期：`- fail: 0`、`- warn: 0`；`git status --short` 無輸出（工作樹乾淨）；log 恰好 4 個 commit（plan、policy.yml、android-ci.yml、changelog）。
- [ ] Push 分支：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-ci-policy-gate
  git push -u origin feature/ci-policy-gate
  ```
  預期：`branch 'feature/ci-policy-gate' set up to track 'origin/feature/ci-policy-gate'`。
- [ ] 建立 PR（title 與 body 一字不差）。**注意：下方指令必須從行首（無縮排）複製執行，否則 heredoc 的 `EOF` 終止符會失效**：

```bash
cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-ci-policy-gate
gh pr create --base main --head feature/ci-policy-gate \
  --title "ci: add policy-check and android unit-test gates" \
  --body "$(cat <<'EOF'
## Summary
- [x] Describe the user-facing or operational change. — 新增兩條 GitHub Actions CI gates：`policy.yml`（每個 PR 自動跑 paulsha-conventions policy check，PR title/body/labels 修改也會重跑）與 `android-ci.yml`（PR 與 push main 自動跑 `./gradlew :app:testDebugUnitTest :app:assembleDebug`）。無 app 行為變更。
- [x] Note any deployment or rollback considerations. — 純 CI 設定，無部署動作；rollback 即刪除兩個 workflow 檔。gate 於本 PR 起生效（本 PR 自身即第一個受檢對象）。

## Verification
- [x] Build / tests pass (`./gradlew test` once the app scaffold lands; pre-scaffold PRs may be docs-only). — 本地以與 CI 完全相同的指令 `./gradlew :app:testDebugUnitTest :app:assembleDebug` 跑過，BUILD SUCCESSFUL。
- [x] Policy check passed via the pinned `paulsha-conventions` policy engine (`python3 -m policy_check --repo .`). — 本地 fail: 0 / warn: 0；R-15（workflow uses 釘 tag/SHA）與 R-20（workflow 內 `policy_version` 字面值 = `.paul-project.yml` 的 1.0.0）實際掃描了本 PR 新增的兩個 workflow 檔。

## Policy checklist
- [x] `CHANGELOG.md [Unreleased]` has a matching entry, or this PR has `skip-changelog` with a reason. — `[Unreleased] ### Added` 新增 CI gates entry。
- [x] `VERSION` matches the release intent. — 維持 `0.0.0`，本 PR 非 release。
- [x] Required agent convention files are present and aligned. — 未動任何 agent convention 檔與政策段。

## Engine pin 決策（為何釘 v1.0.8）

- `policy.yml` 的 `policy_engine_ref` 釘 **v1.0.8 engine**（commit `8337bea081422302707a39d2b03fb4eded132dda`，即 tag `v1.0.8` 的 commit）：這是**最後一版 R-09 驗 `CHANGELOG.md [Unreleased]` bullet** 的引擎。v1.0.9 起 R-09 改為要求 PR 新增 `changelog.d/<name>.md` fragment，本 repo 尚未採用該流程——釘 ≥v1.0.9 會讓每個 code PR 都 fail R-09。
- caller workflow 釘 tag `@v1.0.12`：reusable workflow 的 caller contract（`policy_profile`/`policy_version`/`policy_engine_ref` 三個 inputs）自 v1.0.8 起不變，而 v1.0.10 起 workflow 內才包含 R-22 所需的 universal-ctags 安裝 step，故 workflow 與 engine 分開釘。
- **升級備註**：未來要把 engine 升到 ≥v1.0.9，必須先把本 repo 遷移到 `changelog.d/` fragment 流程（並依 R-14 同步 `.paul-project.yml` 的 policy_version 與四份 agent convention 檔）。

Closes #8

🤖 Generated with GitHub Copilot CLI
EOF
)"
```

  預期輸出：PR URL（`https://github.com/hamanpaul/health-integrator/pull/<N>`）。
- [ ] 回報 PR URL 後**停手**：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-ci-policy-gate
  gh pr view --json url,title --jq '.url + " | " + .title'
  ```
  不 merge、不 enable auto-merge、不再 push。PR 上的 `policy / check` 與 `android-ci / unit-tests` 兩個 checks 由 orchestrator 觀察與 review。
