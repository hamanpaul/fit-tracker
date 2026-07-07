# Exercise Demo Images Implementation Plan

> **For agentic workers:** 依 task 順序逐一執行，每個 checkbox step 完成後勾選。TDD：紅燈先行。

**Goal:** 為動作庫 873 個動作提供示範圖（issue #17）：APK 打包 256px WebP 離線縮圖（picker 列表 48dp、動作卡展開區 96dp），點動作卡縮圖開全螢幕 dialog 以 Coil 線上載入全尺寸 0.jpg/1.jpg 並顯示 instructions 步驟文字。

**Architecture:** 純邏輯 `ExerciseImages`（`training/data`，JVM 可測）由動作 id 推導 asset 路徑與 GitHub raw URL——不動 Room schema、不動 `exercises.json`（free-exercise-db 873 筆圖片路徑已驗證 100% 為 `<id>/0.jpg`、`<id>/1.jpg`，可由 id 推導）。一次性 Python 工具下載＋縮圖產出 873 張 `assets/exercise_images/<id>.webp`（約 4.4 MB binary assets，入 repo）。UI 層以 Coil 讀 `file:///android_asset/` 縮圖與線上全圖（placeholder / 離線 error fallback = 打包縮圖）。

**Tech Stack:** Kotlin 2.0.20 / Jetpack Compose（BOM 2024.09.02）/ Coil `io.coil-kt:coil-compose:2.7.0`（新依賴，與 Kotlin 2.0.20 相容）/ Python 3 + Pillow + requests（本機已裝：Pillow 12.2.0、requests 2.31.0）/ JUnit4（JVM unit + instrumented）/ OpenSpec CLI 1.4.1。

## Global Constraints

- 本 plan 專用值：`<WT>` = `/home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-images`；`<slug>` = `exercise-demo-images`；分支 = `feature/exercise-demo-images`；openspec change-id = `2026-07-07-exercise-demo-images`。
- 工作目錄：git worktree，指令：`git -C /home/paul_chen/prj_pri/health-integrator fetch origin && git -C /home/paul_chen/prj_pri/health-integrator worktree add <WT> -b feature/<slug> origin/main`（`<WT>` 與 `<slug>` 用本 plan 指定值）。所有後續指令在 `<WT>` 內執行。
- 本 plan 檔在 `/home/paul_chen/prj_pri/health-integrator/docs/superpowers/plans/`（main 工作樹、尚未 commit）。第一個 task 的第一步：cp 本 plan 檔到 `<WT>/docs/superpowers/plans/` 並 git add + commit（`docs(plan): ...`）。
- Gradle 前先 `source ~/android-dev/env.sh`；驗證指令 `./gradlew :app:testDebugUnitTest` 與 `:app:assembleDebug`（instrumented 測試寫好並確保 `:app:assembleDebugAndroidTest` 可編譯即可，不需啟模擬器——orchestrator 會在 review 時跑）。
- `CHANGELOG.md [Unreleased]` 必須有對應 entry（R-09；`**/*.md` 也算 code path）。
- PR：title 走 `^(feat|fix|docs|refactor|test|build|ci|chore)(\(scope小寫\))?: subject`；body 用 `.github/pull_request_template.md` 七個 checkbox 全勾（附勾選理由）；提及 issue 一律用 `Closes #N`（R-17）；結尾加「🤖 Generated with GitHub Copilot CLI」。開 PR 後停手，不 merge（orchestrator 負責 review 與 merge）。
- 政策紅線：不得動 `policy_version`、`.paul-project.yml`、`AGENTS.md`/`GEMINI.md`/`.github/copilot-instructions.md` 的政策段、`CLAUDE.md` 政策段；不得直接 commit main；`python3 -m policy_check --repo .` 必須 fail: 0。
- openspec CLI 可用（1.4.1）。需要 openspec change 的 plan：建 `openspec/changes/<change-id>/`（proposal.md、tasks.md、specs/<capability>/spec.md delta），`openspec validate <change-id> --strict` 必須過；實作完成後在同一 branch 執行 `openspec archive <change-id> --yes`（P4 慣例：archive 併在同一 PR）。參考結構：`openspec/changes/archive/2026-06-29-2026-06-30-training-list-polish/`。
- 873 個 `.webp` 是 binary assets，必須 `git add app/src/main/assets/exercise_images/` 全部入 repo（~4.4 MB）。
- 每個 Bash step 各自獨立執行（不可依賴前一步的 shell state）；所有指令用絕對路徑或先 `cd <WT>`。

---

### Task 1: Worktree 建立、plan 檔就位、基線驗證

**Files:**
- Create: `<WT>`（git worktree，分支 `feature/exercise-demo-images`）
- Create: `<WT>/docs/superpowers/plans/2026-07-07-exercise-demo-images.md`（cp 自 main 工作樹）

**Interfaces:**
- Produces: worktree `<WT>`，之後所有 task 都在此目錄工作。

Steps:

- [ ] 建 worktree（從 origin/main 開新分支）：
  ```bash
  mkdir -p /home/paul_chen/.claude/jobs/f626be19/tmp
  git -C /home/paul_chen/prj_pri/health-integrator fetch origin
  git -C /home/paul_chen/prj_pri/health-integrator worktree add /home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-images -b feature/exercise-demo-images origin/main
  ```
  預期輸出含 `Preparing worktree (new branch 'feature/exercise-demo-images')`。
- [ ] 確認分支正確（必須非 main）：
  ```bash
  git -C /home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-images branch --show-current
  ```
  預期輸出：`feature/exercise-demo-images`。
- [ ] 複製本 plan 檔進 worktree 並 commit：
  ```bash
  cp /home/paul_chen/prj_pri/health-integrator/docs/superpowers/plans/2026-07-07-exercise-demo-images.md /home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-images/docs/superpowers/plans/
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-images
  git add docs/superpowers/plans/2026-07-07-exercise-demo-images.md
  git commit -m "docs(plan): exercise demo images implementation plan (bundled thumbnails + online full-size)"
  ```
- [ ] 基線驗證（既有測試全綠才動工）：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-images
  source ~/android-dev/env.sh && ./gradlew :app:testDebugUnitTest :app:assembleDebug
  ```
  預期：`BUILD SUCCESSFUL`。若紅，停手回報，不得繼續。

---

### Task 2: OpenSpec change `2026-07-07-exercise-demo-images`

**Files:**
- Create: `<WT>/openspec/changes/2026-07-07-exercise-demo-images/proposal.md`
- Create: `<WT>/openspec/changes/2026-07-07-exercise-demo-images/tasks.md`
- Create: `<WT>/openspec/changes/2026-07-07-exercise-demo-images/specs/training-core/spec.md`

**Interfaces:**
- Produces: openspec change delta（ADDED requirement「Exercise demo images」到 `training-core`），Task 8 archive 用同一 change-id。

Steps:

- [ ] 建目錄並寫 `proposal.md`：
  ```bash
  mkdir -p /home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-images/openspec/changes/2026-07-07-exercise-demo-images/specs/training-core
  ```
  `openspec/changes/2026-07-07-exercise-demo-images/proposal.md` 完整內容：
  ```markdown
  ## Why

  Issue #17：實機使用回饋——動作 picker 只有文字名稱，建議加動作圖片比較好理解。free-exercise-db dataset 沒有火柴人/線條圖素材，但每動作附 2 張真人照片示範圖（`<id>/0.jpg` 起始、`<id>/1.jpg` 結束姿勢，The Unlicense / public domain），且 873 筆圖片路徑 100% 可由動作 id 推導。

  全套原圖約 100 MB 不可打包；256px WebP q70 縮圖（僅 0.jpg）全套約 4.4 MB 可打包 → 採混合方案：離線打包縮圖 + 線上全尺寸圖。

  ## What Changes

  - 新 `tools/fetch_exercise_images.py`：讀 `tools/exercises.src.json` 的 id 清單，下載每動作 `0.jpg` → 縮至長邊 256px WebP q70 → `app/src/main/assets/exercise_images/<id>.webp`（873 張、約 4.4 MB；續傳 + 緩速重試 + 缺漏報告）。
  - 純邏輯 `ExerciseImages`（`training/data`，JVM TDD）：`assetPath` / `assetUri` / `remoteUrl` 由動作 id 推導路徑。
  - 新依賴 `io.coil-kt:coil-compose:2.7.0`。
  - UI：`ExercisePickRow` 前端 48dp 離線縮圖（缺圖 fallback 占位圖示）；`ExerciseCard` 展開區頂部 96dp 縮圖；點縮圖開全螢幕 dialog（Coil 線上載 0.jpg/1.jpg 全尺寸，placeholder 與離線 error fallback = 打包縮圖；顯示既有 `instructions` 步驟文字）。
  - 無 Room schema 變更（圖片路徑由 id 推導，不進 DB）；APK 淨增約 4.4 MB。

  ## Out of Scope

  - 火柴人/線條圖風格素材（dataset 不存在；以真人照片示範圖替代）。
  - 圖片欄位進 Room / `ExerciseEntity`（不需要）。
  - 全尺寸圖打包、預先快取整個動作庫。
  - `1.jpg` 縮圖打包（僅打包 `0.jpg` 縮圖；`1.jpg` 只在 dialog 線上載）。

  ## Capabilities

  ### Modified Capabilities
  - `training-core`：新增動作示範圖 requirement（離線打包縮圖 + 線上全尺寸圖，路徑由 id 推導）。
  ```
- [ ] 寫 `openspec/changes/2026-07-07-exercise-demo-images/tasks.md` 完整內容：
  ```markdown
  ## 1. 純邏輯與資產

  - [ ] 1.1 `ExerciseImages` 路徑推導（`assetPath`/`assetUri`/`remoteUrl`），JVM TDD 紅燈先行
  - [ ] 1.2 `tools/fetch_exercise_images.py`：下載 873 張 0.jpg → 256px WebP q70 → `assets/exercise_images/`（續傳 + 緩速重試 + 缺漏報告）
  - [ ] 1.3 873 張縮圖產出並 commit；`ExerciseImageAssetsTest` pin asset 完整性

  ## 2. 依賴與 UI

  - [ ] 2.1 `io.coil-kt:coil-compose:2.7.0` 依賴（libs.versions.toml + app/build.gradle.kts）
  - [ ] 2.2 `ExerciseThumb` / `ExerciseImageDialog` 共用元件（Coil asset URI + remote URL，fallback 打包縮圖）
  - [ ] 2.3 `ExercisePickRow` 前端 48dp 縮圖
  - [ ] 2.4 `ExerciseCard` 展開區 96dp 縮圖 + 點開全圖 dialog（0.jpg/1.jpg + instructions）；instrumented asset 解碼測試

  ## 3. 文件與驗證

  - [ ] 3.1 `README.md` 資料來源敘述更新（縮圖已打包）+ `tools/README.md` 工具說明
  - [ ] 3.2 `:app:testDebugUnitTest` / `:app:assembleDebug` / `:app:assembleDebugAndroidTest` 全綠
  - [ ] 3.3 CHANGELOG entry + policy_check + PR（Closes #17）
  ```
- [ ] 寫 `openspec/changes/2026-07-07-exercise-demo-images/specs/training-core/spec.md`（delta）完整內容：
  ```markdown
  ## ADDED Requirements

  ### Requirement: Exercise demo images (bundled thumbnails + online full-size)
  App SHALL 為動作庫每一動作提供示範圖：離線可用的打包縮圖（APK assets 內 256px WebP，每動作 1 張，來源 free-exercise-db `<id>/0.jpg`，The Unlicense / public domain 真人照片），與線上載入的全尺寸示範圖（`<id>/0.jpg` 起始、`<id>/1.jpg` 結束姿勢）；圖片路徑一律由動作 id 以純邏輯推導，不進資料庫 schema。

  #### Scenario: picker 列表離線縮圖
  - **WHEN** 使用者在 ExercisePicker 任一瀏覽模式（搜尋/系/型態）檢視動作列表
  - **THEN** 每列前端顯示該動作的打包縮圖（48dp）
  - **AND** 縮圖缺漏時顯示占位圖示，不影響列表操作

  #### Scenario: 動作卡展開縮圖
  - **WHEN** 使用者在 session 明細展開動作卡
  - **THEN** set 表上方顯示該動作的打包縮圖（96dp）

  #### Scenario: 點縮圖看全尺寸圖與動作說明
  - **WHEN** 使用者點動作卡展開區的縮圖
  - **THEN** 開啟全螢幕 dialog，以線上 URL 載入 0.jpg 與 1.jpg 全尺寸示範圖（載入中 placeholder 與離線 error fallback 均為打包縮圖）
  - **AND** dialog 內顯示該動作 `instructions` 步驟文字

  #### Scenario: 路徑由 id 推導
  - **WHEN** 需要任一動作的縮圖 asset 路徑或線上全圖 URL
  - **THEN** 由純邏輯 `ExerciseImages` 以動作 id 推導（`exercise_images/<id>.webp`；`https://raw.githubusercontent.com/yuhonas/free-exercise-db/main/exercises/<id>/<index>.jpg`），無資料庫欄位、無 schema 變更
  ```
- [ ] 驗證 openspec change：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-images
  openspec validate 2026-07-07-exercise-demo-images --strict
  ```
  預期輸出含 `is valid`（無 error）。有 error 就修到過為止。
- [ ] Commit：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-images
  git add openspec/changes/2026-07-07-exercise-demo-images/
  git commit -m "docs(openspec): add 2026-07-07-exercise-demo-images change (training-core delta)"
  ```

---

### Task 3: 純邏輯 `ExerciseImages`（JVM TDD）

**Files:**
- Test: `<WT>/app/src/test/java/com/hamanpaul/healthintegrator/training/data/ExerciseImagesTest.kt`（Create）
- Create: `<WT>/app/src/main/java/com/hamanpaul/healthintegrator/training/data/ExerciseImages.kt`

**Interfaces:**
- Produces（後續 Task 4/6 依賴這些簽名）:
  - `object ExerciseImages`（package `com.hamanpaul.healthintegrator.training.data`）
  - `fun assetPath(id: String): String` → `"exercise_images/$id.webp"`
  - `fun assetUri(id: String): String` → `"file:///android_asset/exercise_images/$id.webp"`
  - `fun remoteUrl(id: String, index: Int): String` → `"https://raw.githubusercontent.com/yuhonas/free-exercise-db/main/exercises/$id/$index.jpg"`

Steps:

- [ ] 寫失敗測試 `app/src/test/java/com/hamanpaul/healthintegrator/training/data/ExerciseImagesTest.kt`（完整內容）：
  ```kotlin
  package com.hamanpaul.healthintegrator.training.data

  import org.junit.Assert.assertEquals
  import org.junit.Test

  class ExerciseImagesTest {
      @Test fun asset_path_is_webp_under_exercise_images() {
          assertEquals("exercise_images/3_4_Sit-Up.webp", ExerciseImages.assetPath("3_4_Sit-Up"))
      }

      @Test fun asset_uri_uses_android_asset_scheme() {
          assertEquals(
              "file:///android_asset/exercise_images/Barbell_Squat.webp",
              ExerciseImages.assetUri("Barbell_Squat"),
          )
      }

      @Test fun remote_url_points_to_free_exercise_db_raw() {
          assertEquals(
              "https://raw.githubusercontent.com/yuhonas/free-exercise-db/main/exercises/Barbell_Squat/0.jpg",
              ExerciseImages.remoteUrl("Barbell_Squat", 0),
          )
          assertEquals(
              "https://raw.githubusercontent.com/yuhonas/free-exercise-db/main/exercises/Barbell_Squat/1.jpg",
              ExerciseImages.remoteUrl("Barbell_Squat", 1),
          )
      }
  }
  ```
- [ ] 跑測試確認紅燈：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-images
  source ~/android-dev/env.sh && ./gradlew :app:testDebugUnitTest --tests "com.hamanpaul.healthintegrator.training.data.ExerciseImagesTest"
  ```
  預期：`:app:compileDebugUnitTestKotlin FAILED`，錯誤含 `Unresolved reference 'ExerciseImages'`（紅燈 = 編譯失敗即可）。
- [ ] 最小實作 `app/src/main/java/com/hamanpaul/healthintegrator/training/data/ExerciseImages.kt`（完整內容）：
  ```kotlin
  package com.hamanpaul.healthintegrator.training.data

  /**
   * 動作示範圖路徑推導。free-exercise-db 873 筆的 images 欄位 100% 為
   * `<id>/0.jpg`、`<id>/1.jpg`，故 asset 路徑與線上 URL 皆可由動作 id 推導，
   * 不需 DB 欄位、不需改 exercises.json。
   */
  object ExerciseImages {
      /** 打包縮圖（256px WebP）在 APK assets 內的相對路徑。 */
      fun assetPath(id: String): String = "exercise_images/$id.webp"

      /** Coil / Compose 可直接載入的 android_asset URI。 */
      fun assetUri(id: String): String = "file:///android_asset/${assetPath(id)}"

      /** 線上全尺寸原圖 URL（index 0 = 起始姿勢、1 = 結束姿勢）。 */
      fun remoteUrl(id: String, index: Int): String =
          "https://raw.githubusercontent.com/yuhonas/free-exercise-db/main/exercises/$id/$index.jpg"
  }
  ```
- [ ] 跑測試確認綠燈：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-images
  source ~/android-dev/env.sh && ./gradlew :app:testDebugUnitTest --tests "com.hamanpaul.healthintegrator.training.data.ExerciseImagesTest"
  ```
  預期：`BUILD SUCCESSFUL`（3 tests pass）。
- [ ] Commit：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-images
  git add app/src/main/java/com/hamanpaul/healthintegrator/training/data/ExerciseImages.kt app/src/test/java/com/hamanpaul/healthintegrator/training/data/ExerciseImagesTest.kt
  git commit -m "feat(training): ExerciseImages asset/remote path derivation (TDD)"
  ```

---

### Task 4: 縮圖抓取工具 + 873 張 WebP 資產（asset 完整性測試紅燈先行）

**Files:**
- Test: `<WT>/app/src/test/java/com/hamanpaul/healthintegrator/training/data/ExerciseImageAssetsTest.kt`（Create）
- Create: `<WT>/tools/fetch_exercise_images.py`
- Create: `<WT>/app/src/main/assets/exercise_images/`（873 個 `<id>.webp`，binary，~4.4 MB）
- Modify: `<WT>/tools/README.md`（現有 9 行，末尾追加工具說明）

**Interfaces:**
- Consumes: `ExerciseImages.assetPath(id)`（Task 3）、`ExerciseJson.parse(text): List<Exercise>`（既有，`training/data/ExerciseJson.kt:27`）、`tools/exercises.src.json`（873 筆，每筆有 `id`）。
- Produces: `app/src/main/assets/exercise_images/<id>.webp` × 873（Task 6 UI 依賴）；`python3 tools/fetch_exercise_images.py`（可重跑、續傳）。

Steps:

- [ ] 寫失敗測試 `app/src/test/java/com/hamanpaul/healthintegrator/training/data/ExerciseImageAssetsTest.kt`（完整內容；pin「每動作都有打包縮圖」防資產與 JSON 脫鉤）：
  ```kotlin
  package com.hamanpaul.healthintegrator.training.data

  import org.junit.Assert.assertEquals
  import org.junit.Assert.assertTrue
  import org.junit.Test
  import java.io.File

  class ExerciseImageAssetsTest {
      // Gradle JVM unit test 的 workingDir 通常是 app/ module 目錄；防禦性處理 repo-root 情況。
      private val moduleDir: File = File(System.getProperty("user.dir")).let {
          if (File(it, "src/main/assets/exercises.json").exists()) it else File(it, "app")
      }
      private val assetsDir = File(moduleDir, "src/main/assets")

      @Test fun every_exercise_has_bundled_256px_webp_thumbnail() {
          val ids = ExerciseJson.parse(File(assetsDir, "exercises.json").readText(Charsets.UTF_8)).map { it.id }
          assertEquals(873, ids.size)
          val missing = ids.filterNot { File(assetsDir, ExerciseImages.assetPath(it)).exists() }
          assertTrue("缺縮圖 ${missing.size} 張: ${missing.take(10)}", missing.isEmpty())
      }
  }
  ```
- [ ] 跑測試確認紅燈：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-images
  source ~/android-dev/env.sh && ./gradlew :app:testDebugUnitTest --tests "com.hamanpaul.healthintegrator.training.data.ExerciseImageAssetsTest"
  ```
  預期：FAILED，assertion 訊息 `缺縮圖 873 張: [...]`。
- [ ] 寫 `tools/fetch_exercise_images.py`（完整內容）：
  ```python
  #!/usr/bin/env python3
  """下載 free-exercise-db 每動作 0.jpg，縮成長邊 256px 的 WebP q70，
  寫入 app/src/main/assets/exercise_images/<id>.webp（873 張，約 4.4 MB）。

  - 續傳：目標 .webp 已存在即跳過（可中斷重跑）。
  - 緩速：每張間隔 0.2s；HTTP 失敗指數退避重試 3 次。
  - 結束時報告缺漏 id 清單；有缺漏 exit code 1。

  用法：python3 tools/fetch_exercise_images.py
  依賴：Pillow、requests
  """
  import io
  import json
  import os
  import sys
  import time

  import requests
  from PIL import Image

  ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
  SRC = os.path.join(ROOT, "tools", "exercises.src.json")
  OUT_DIR = os.path.join(ROOT, "app", "src", "main", "assets", "exercise_images")
  BASE = "https://raw.githubusercontent.com/yuhonas/free-exercise-db/main/exercises"
  MAX_EDGE = 256
  QUALITY = 70
  DELAY_SEC = 0.2
  RETRIES = 3


  def fetch(session: requests.Session, url: str) -> bytes | None:
      for attempt in range(RETRIES):
          try:
              r = session.get(url, timeout=30)
              if r.status_code == 200:
                  return r.content
              print(f"  HTTP {r.status_code} {url}", file=sys.stderr)
          except requests.RequestException as e:
              print(f"  {type(e).__name__} {url}: {e}", file=sys.stderr)
          time.sleep(2 ** attempt)  # 1s, 2s, 4s backoff
      return None


  def to_webp(jpeg_bytes: bytes, dst: str) -> None:
      img = Image.open(io.BytesIO(jpeg_bytes)).convert("RGB")
      img.thumbnail((MAX_EDGE, MAX_EDGE))  # 長邊縮到 256，保持比例，不放大
      img.save(dst, "WEBP", quality=QUALITY, method=6)


  def main() -> int:
      ids = [x["id"] for x in json.load(open(SRC, encoding="utf-8"))]
      assert len(ids) == 873, f"src 數量異常: {len(ids)}"
      os.makedirs(OUT_DIR, exist_ok=True)
      session = requests.Session()
      session.headers["User-Agent"] = "health-integrator-thumbnail-fetch/1.0"
      done = skipped = 0
      missing: list[str] = []
      for i, ex_id in enumerate(ids, 1):
          dst = os.path.join(OUT_DIR, f"{ex_id}.webp")
          if os.path.exists(dst):
              skipped += 1
              continue
          data = fetch(session, f"{BASE}/{ex_id}/0.jpg")
          if data is None:
              missing.append(ex_id)
              continue
          to_webp(data, dst)
          done += 1
          if i % 50 == 0:
              print(f"progress: {i}/{len(ids)} (new {done}, skip {skipped})")
          time.sleep(DELAY_SEC)
      print(f"done: new {done}, skipped {skipped}, missing {len(missing)}")
      if missing:
          print("MISSING ids:\n" + "\n".join(missing), file=sys.stderr)
          return 1
      return 0


  if __name__ == "__main__":
      sys.exit(main())
  ```
- [ ] 實際執行下載（873 張，約 5–15 分鐘；中斷可直接重跑續傳）：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-images
  python3 tools/fetch_exercise_images.py
  ```
  預期最後一行：`done: new 873, skipped 0, missing 0`（重跑時 new/skipped 數字不同，但 `missing 0` 為硬性要求；若有 missing，重跑腳本直到 `missing 0`）。
- [ ] 驗證產出數量與體積：
  ```bash
  ls /home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-images/app/src/main/assets/exercise_images/ | wc -l
  du -sh /home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-images/app/src/main/assets/exercise_images/
  ```
  預期：`873`；體積約 4–6 MB（實測外推 ~4.4 MB）。
- [ ] 跑 asset 完整性測試確認綠燈：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-images
  source ~/android-dev/env.sh && ./gradlew :app:testDebugUnitTest --tests "com.hamanpaul.healthintegrator.training.data.ExerciseImageAssetsTest"
  ```
  預期：`BUILD SUCCESSFUL`。
- [ ] 更新 `tools/README.md`：在現有內容（`build_exercise_library.py` 段落）之後追加：
  ```markdown

  `fetch_exercise_images.py`：由 `exercises.src.json` 的 id 清單下載 free-exercise-db 每動作
  `<id>/0.jpg`（起始姿勢），縮成長邊 256px 的 WebP q70，寫入
  `app/src/main/assets/exercise_images/<id>.webp`（873 張，約 4.4 MB，打包進 APK 供離線縮圖）。

  執行：`python3 tools/fetch_exercise_images.py`（依賴 Pillow、requests）

  - 續傳：目標 `.webp` 已存在即跳過，可中斷重跑。
  - 緩速：每張間隔 0.2s；HTTP 失敗指數退避重試 3 次；結束報告缺漏 id（有缺漏 exit 1）。
  - 全尺寸原圖不打包：app 內點開 dialog 時由 GitHub raw 線上載入（`ExerciseImages.remoteUrl`）。
  ```
- [ ] Commit（binary assets 明確 git add）：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-images
  git add app/src/main/assets/exercise_images/ tools/fetch_exercise_images.py tools/README.md app/src/test/java/com/hamanpaul/healthintegrator/training/data/ExerciseImageAssetsTest.kt
  git commit -m "feat(training): bundle 873 exercise thumbnails (256px WebP, ~4.4MB) + fetch tool"
  ```
  確認 `git show --stat HEAD | tail -3` 顯示約 876 files changed（873 webp + 3 其他）。

---

### Task 5: Coil 依賴接線

**Files:**
- Modify: `<WT>/gradle/libs.versions.toml`（[versions] 區塊約 line 20 後、[libraries] 區塊約 line 45 後各加一行）
- Modify: `<WT>/app/build.gradle.kts`（dependencies 區塊，line 47 `implementation(libs.kotlinx.coroutines.android)` 之後）

**Interfaces:**
- Produces: `libs.coil.compose`（`io.coil-kt:coil-compose:2.7.0`），Task 6 的 `coil.compose.*` import 依賴它。

Steps:

- [ ] `gradle/libs.versions.toml`：在 `[versions]` 區塊 `ksp = "2.0.20-1.0.25"`（line 20）之後加：
  ```toml
  coil = "2.7.0"
  ```
  在 `[libraries]` 區塊 `androidx-room-compiler = { ... }`（line 45）之後加：
  ```toml
  coil-compose = { module = "io.coil-kt:coil-compose", version.ref = "coil" }
  ```
- [ ] `app/build.gradle.kts`：在 `implementation(libs.kotlinx.coroutines.android)`（line 47）之後加：
  ```kotlin
      implementation(libs.coil.compose)
  ```
- [ ] 驗證可編譯（依賴解析 + 綠 build）：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-images
  source ~/android-dev/env.sh && ./gradlew :app:assembleDebug
  ```
  預期：`BUILD SUCCESSFUL`。
- [ ] Commit：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-images
  git add gradle/libs.versions.toml app/build.gradle.kts
  git commit -m "build(deps): add coil-compose 2.7.0 for exercise demo images"
  ```

---

### Task 6: UI — 縮圖元件、picker 縮圖、動作卡縮圖 + 全圖 dialog、instrumented 測試

**Files:**
- Create: `<WT>/app/src/main/java/com/hamanpaul/healthintegrator/ui/training/components/ExerciseImage.kt`
- Modify: `<WT>/app/src/main/java/com/hamanpaul/healthintegrator/ui/training/ExercisePicker.kt`（import 區 line 28 後加一行；`ExercisePickRow` 函式 line 157-171 全數替換）
- Modify: `<WT>/app/src/main/java/com/hamanpaul/healthintegrator/ui/training/components/ExerciseCard.kt`（整檔替換，原 59 行）
- Test: `<WT>/app/src/androidTest/java/com/hamanpaul/healthintegrator/training/data/ExerciseImageAssetInstrumentedTest.kt`（Create）

**Interfaces:**
- Consumes: `ExerciseImages.assetUri/remoteUrl/assetPath`（Task 3）、Coil `AsyncImage`/`SubcomposeAsyncImage`/`rememberAsyncImagePainter`（Task 5）、既有 `Exercise` domain model（含 `instructions: List<String>`，`training/model/Exercise.kt:15`）。
- Produces（同 package `com.hamanpaul.healthintegrator.ui.training.components`）:
  - `@Composable fun ExerciseThumb(exerciseId: String, size: Dp, modifier: Modifier = Modifier)`
  - `@Composable fun ExerciseImageDialog(exercise: Exercise, onDismiss: () -> Unit)`

Steps:

- [ ] 寫 instrumented 失敗前提測試 `app/src/androidTest/java/com/hamanpaul/healthintegrator/training/data/ExerciseImageAssetInstrumentedTest.kt`（完整內容；驗打包 WebP 在 Android 端可解碼且 ≤256px。本 task 只需編譯過，實跑由 orchestrator 於 review 時執行）：
  ```kotlin
  package com.hamanpaul.healthintegrator.training.data

  import android.graphics.BitmapFactory
  import androidx.test.ext.junit.runners.AndroidJUnit4
  import androidx.test.platform.app.InstrumentationRegistry
  import org.junit.Assert.assertNotNull
  import org.junit.Assert.assertTrue
  import org.junit.Test
  import org.junit.runner.RunWith

  @RunWith(AndroidJUnit4::class)
  class ExerciseImageAssetInstrumentedTest {
      @Test fun bundled_thumbnail_decodes_and_fits_256() {
          val ctx = InstrumentationRegistry.getInstrumentation().targetContext
          val bmp = ctx.assets.open(ExerciseImages.assetPath("Barbell_Squat")).use {
              BitmapFactory.decodeStream(it)
          }
          assertNotNull(bmp)
          assertTrue("縮圖超過 256px: ${bmp.width}x${bmp.height}", bmp.width <= 256 && bmp.height <= 256)
      }
  }
  ```
- [ ] 建共用元件 `app/src/main/java/com/hamanpaul/healthintegrator/ui/training/components/ExerciseImage.kt`（完整內容）：
  ```kotlin
  package com.hamanpaul.healthintegrator.ui.training.components

  import androidx.compose.foundation.background
  import androidx.compose.foundation.layout.Box
  import androidx.compose.foundation.layout.Column
  import androidx.compose.foundation.layout.Spacer
  import androidx.compose.foundation.layout.fillMaxSize
  import androidx.compose.foundation.layout.fillMaxWidth
  import androidx.compose.foundation.layout.height
  import androidx.compose.foundation.layout.padding
  import androidx.compose.foundation.layout.size
  import androidx.compose.foundation.rememberScrollState
  import androidx.compose.foundation.shape.RoundedCornerShape
  import androidx.compose.foundation.verticalScroll
  import androidx.compose.material3.MaterialTheme
  import androidx.compose.material3.Surface
  import androidx.compose.material3.Text
  import androidx.compose.material3.TextButton
  import androidx.compose.runtime.Composable
  import androidx.compose.ui.Alignment
  import androidx.compose.ui.Modifier
  import androidx.compose.ui.draw.clip
  import androidx.compose.ui.graphics.Color
  import androidx.compose.ui.layout.ContentScale
  import androidx.compose.ui.unit.Dp
  import androidx.compose.ui.unit.dp
  import androidx.compose.ui.window.Dialog
  import androidx.compose.ui.window.DialogProperties
  import coil.compose.AsyncImage
  import coil.compose.SubcomposeAsyncImage
  import coil.compose.rememberAsyncImagePainter
  import com.hamanpaul.healthintegrator.training.data.ExerciseImages
  import com.hamanpaul.healthintegrator.training.model.Exercise

  private val Orange = Color(0xFFFF9800)

  /** 打包縮圖（assets 內 256px WebP）；缺圖 fallback 為占位圖示。 */
  @Composable
  fun ExerciseThumb(exerciseId: String, size: Dp, modifier: Modifier = Modifier) {
      SubcomposeAsyncImage(
          model = ExerciseImages.assetUri(exerciseId),
          contentDescription = "動作示範圖",
          contentScale = ContentScale.Crop,
          modifier = modifier.size(size).clip(RoundedCornerShape(6.dp)),
          error = {
              Box(
                  Modifier.fillMaxSize().background(Color(0x1F888888)),
                  contentAlignment = Alignment.Center,
              ) { Text("🏋") }
          },
      )
  }

  /**
   * 全螢幕示範圖 dialog：Coil 線上載全尺寸 0.jpg（起始）/ 1.jpg（結束），
   * placeholder 與離線 error fallback 皆為打包縮圖；下方列 instructions 步驟。
   */
  @Composable
  fun ExerciseImageDialog(exercise: Exercise, onDismiss: () -> Unit) {
      Dialog(
          onDismissRequest = onDismiss,
          properties = DialogProperties(usePlatformDefaultWidth = false),
      ) {
          Surface(
              modifier = Modifier.fillMaxSize().padding(12.dp),
              shape = RoundedCornerShape(12.dp),
          ) {
              Column(
                  Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
              ) {
                  Text(exercise.nameZh, style = MaterialTheme.typography.titleLarge)
                  Text(exercise.name, color = Orange)
                  listOf(0, 1).forEach { idx ->
                      val thumb = rememberAsyncImagePainter(ExerciseImages.assetUri(exercise.id))
                      AsyncImage(
                          model = ExerciseImages.remoteUrl(exercise.id, idx),
                          contentDescription = "示範圖 ${idx + 1}",
                          contentScale = ContentScale.Fit,
                          placeholder = thumb,
                          error = thumb, // 離線時 fallback 打包縮圖
                          modifier = Modifier.fillMaxWidth().height(240.dp).padding(vertical = 4.dp),
                      )
                  }
                  exercise.instructions.forEachIndexed { i, line ->
                      Text("${i + 1}. $line", Modifier.padding(vertical = 2.dp))
                  }
                  Spacer(Modifier.height(4.dp))
                  TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text("關閉") }
              }
          }
      }
  }
  ```
- [ ] 改 `ExercisePicker.kt`：(a) 在 import 區 `import com.hamanpaul.healthintegrator.training.model.Exercise`（line 28）之後加一行：
  ```kotlin
  import com.hamanpaul.healthintegrator.ui.training.components.ExerciseThumb
  ```
  (b) 將檔尾 `ExercisePickRow` 函式（原 line 157-171）整段替換為：
  ```kotlin
  @Composable
  private fun ExercisePickRow(ex: Exercise, count: Int, onAdd: () -> Unit) {
      Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
      ) {
          ExerciseThumb(ex.id, 48.dp)
          Column(Modifier.weight(1f).padding(start = 8.dp)) {
              Text(ex.nameZh)
              Text(ex.name, color = Color(0xFFFF9800))
          }
          TextButton(onClick = onAdd) {
              Text(if (count == 0) "＋" else "+$count")
          }
      }
  }
  ```
- [ ] 改 `ExerciseCard.kt`（整檔替換為以下內容；變更點：runtime state imports、展開區頂部 96dp `ExerciseThumb`、點縮圖開 `ExerciseImageDialog`；同 package 免 import 新元件）：
  ```kotlin
  package com.hamanpaul.healthintegrator.ui.training.components

  import androidx.compose.foundation.clickable
  import androidx.compose.foundation.layout.Arrangement
  import androidx.compose.foundation.layout.Column
  import androidx.compose.foundation.layout.Row
  import androidx.compose.foundation.layout.fillMaxWidth
  import androidx.compose.foundation.layout.padding
  import androidx.compose.material3.Card
  import androidx.compose.material3.Text
  import androidx.compose.material3.TextButton
  import androidx.compose.runtime.Composable
  import androidx.compose.runtime.getValue
  import androidx.compose.runtime.mutableStateOf
  import androidx.compose.runtime.remember
  import androidx.compose.runtime.setValue
  import androidx.compose.ui.Modifier
  import androidx.compose.ui.graphics.Color
  import androidx.compose.ui.unit.dp
  import com.hamanpaul.healthintegrator.training.calc.SetSummary
  import com.hamanpaul.healthintegrator.training.model.Exercise
  import com.hamanpaul.healthintegrator.training.model.WeightUnit
  import com.hamanpaul.healthintegrator.training.model.WorkoutSet

  private val Orange = Color(0xFFFF9800)

  /** MOHOT 動作卡：中文名 + 英文副標 + 摘要，可展開顯示 set 表；展開區頂部縮圖，點開全圖 dialog。 */
  @Composable
  fun ExerciseCard(
      exercise: Exercise,
      sets: List<WorkoutSet>,
      unit: WeightUnit,
      expanded: Boolean,
      onToggle: () -> Unit,
      editable: Boolean,
      onAddSet: () -> Unit,
      onHistory: () -> Unit,
      setRows: @Composable () -> Unit,
  ) {
      Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
          Column(Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(12.dp)) {
              Text(exercise.nameZh)
              Text(exercise.name, color = Orange)
              Text(SetSummary.line(sets, unit), color = Orange)
          }
          if (expanded) {
              var showImages by remember { mutableStateOf(false) }
              Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
                  ExerciseThumb(
                      exerciseId = exercise.id,
                      size = 96.dp,
                      modifier = Modifier.clickable { showImages = true },
                  )
                  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                      Text("#", Modifier.weight(0.5f))
                      Text("reps", Modifier.weight(1f))
                      Text(unit.label, Modifier.weight(1f))
                      Text("休息", Modifier.weight(1f))
                      Text("疲勞度", Modifier.weight(1f))
                  }
                  setRows()
                  Row {
                      if (editable) TextButton(onClick = onAddSet) { Text("＋ 加組") }
                      TextButton(onClick = onHistory) { Text("參數回顧") }
                  }
              }
              if (showImages) {
                  ExerciseImageDialog(exercise = exercise, onDismiss = { showImages = false })
              }
          }
      }
  }
  ```
- [ ] 全量驗證（unit 回歸 + app 編譯 + instrumented 編譯；不啟模擬器）：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-images
  source ~/android-dev/env.sh && ./gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest
  ```
  預期：`BUILD SUCCESSFUL`（全部既有 JVM 測試 + Task 3/4 新測試綠；androidTest 編譯過）。
- [ ] Commit：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-images
  git add app/src/main/java/com/hamanpaul/healthintegrator/ui/training/components/ExerciseImage.kt app/src/main/java/com/hamanpaul/healthintegrator/ui/training/components/ExerciseCard.kt app/src/main/java/com/hamanpaul/healthintegrator/ui/training/ExercisePicker.kt app/src/androidTest/java/com/hamanpaul/healthintegrator/training/data/ExerciseImageAssetInstrumentedTest.kt
  git commit -m "feat(training): picker + exercise-card thumbnails and full-size image dialog"
  ```

---

### Task 7: README 資料來源敘述更新

**Files:**
- Modify: `<WT>/README.md`（line 40，「資料來源」段的動作庫 bullet）

**Interfaces:**
- Consumes: 無（純文件）。

Steps:

- [ ] 將 `README.md` line 40 原文：
  ```markdown
  - 動作庫：[free-exercise-db](https://github.com/yuhonas/free-exercise-db)（The Unlicense / public domain）。M2 內建其 metadata 快照於 `app/src/main/assets/exercises.json`（873 動作，不含示範圖）。
  ```
  替換為：
  ```markdown
  - 動作庫：[free-exercise-db](https://github.com/yuhonas/free-exercise-db)（The Unlicense / public domain）。M2 內建其 metadata 快照於 `app/src/main/assets/exercises.json`（873 動作）；示範圖打包 256px WebP 縮圖於 `app/src/main/assets/exercise_images/`（每動作 1 張、共 873 張約 4.4 MB，`tools/fetch_exercise_images.py` 產生），點開動作卡縮圖時以線上原圖（0.jpg 起始 / 1.jpg 結束姿勢）顯示全尺寸。
  ```
- [ ] Commit：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-images
  git add README.md
  git commit -m "docs(readme): dataset section — demo thumbnails bundled"
  ```

---

### Task 8: 收尾與 PR

**Files:**
- Modify: `<WT>/CHANGELOG.md`（`## [Unreleased]` → `### Added` 區塊頂部，line 8 之後插入）
- Modify: `<WT>/openspec/changes/2026-07-07-exercise-demo-images/tasks.md`（全部勾選）
- Modify: `<WT>/openspec/`（`openspec archive` 會把 change 移到 `openspec/changes/archive/` 並將 delta 併入 `openspec/specs/training-core/spec.md` baseline）

**Interfaces:**
- Consumes: Task 1–7 全部完成、綠燈。
- Produces: PR（`feature/exercise-demo-images` → `main`，Closes #17）。開 PR 後停手。

Steps:

- [ ] `CHANGELOG.md`：在 `### Added`（line 8）之後插入以下 bullet 作為第一條：
  ```markdown
  - 動作示範圖（training-core，混合方案）：picker 列表（48dp）與動作卡展開區（96dp）顯示離線打包縮圖——free-exercise-db 每動作 `0.jpg` 縮 256px WebP q70，873 張約 4.4 MB 進 `assets/exercise_images/`，**APK 淨增 ~4.4 MB**；圖源 The Unlicense / public domain 真人照片示範圖（dataset 無火柴人素材，以照片替代）。點動作卡縮圖開全螢幕 dialog，以 Coil（新依賴 `io.coil-kt:coil-compose:2.7.0`）線上載入 `0.jpg`/`1.jpg` 全尺寸圖（placeholder 與離線 fallback = 打包縮圖），並顯示既有 `instructions` 步驟文字。純邏輯 `ExerciseImages`（assetPath/assetUri/remoteUrl 由動作 id 推導，JVM TDD；圖片路徑不進 Room schema）；`tools/fetch_exercise_images.py`（續傳 + 緩速重試 + 缺漏報告）產縮圖；`ExerciseImageAssetsTest` pin 873 張 asset 完整性 + instrumented WebP 解碼測試（issue #17）。OpenSpec change `2026-07-07-exercise-demo-images`（`openspec validate --strict` 通過，同 PR archive）。
  ```
- [ ] 勾選 openspec tasks.md 全部項目並 archive：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-images
  sed -i 's/^- \[ \]/- [x]/' openspec/changes/2026-07-07-exercise-demo-images/tasks.md
  openspec archive 2026-07-07-exercise-demo-images --yes
  openspec validate --specs
  ```
  預期：archive 成功（change 移入 `openspec/changes/archive/`，delta 併入 `openspec/specs/training-core/spec.md`）；`openspec validate --specs` 全綠。
- [ ] 最終全量驗證：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-images
  source ~/android-dev/env.sh && ./gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest
  ```
  預期：`BUILD SUCCESSFUL`。
- [ ] Policy check：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-images
  python3 -m policy_check --repo .
  ```
  預期：0 fail（任何 failure 都要修掉才能繼續）。
- [ ] Commit 收尾變更：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-images
  git add CHANGELOG.md openspec/
  git commit -m "docs(openspec): archive 2026-07-07-exercise-demo-images + CHANGELOG entry"
  ```
- [ ] 用檔案工具（非 heredoc，避免縮排破壞 terminator）建立 PR body 檔 `/tmp/pr-body-exercise-images.md`，內容一字不差如下（七個 checkbox 全勾 + 理由；`Closes #17`；結尾標記）：
  ```markdown
  ## Summary
  - [x] Describe the user-facing or operational change. — 動作 picker 列表（48dp）與 session 動作卡展開區（96dp）新增離線示範圖縮圖（free-exercise-db 真人照片，873 張 256px WebP，APK 淨增 ~4.4 MB，The Unlicense / public domain）；點動作卡縮圖開全螢幕 dialog，線上載入 0.jpg/1.jpg 全尺寸示範圖（placeholder / 離線 fallback = 打包縮圖）並顯示 instructions 步驟文字。
  - [x] Note any deployment or rollback considerations. — 純 producer app UI/asset 變更：無 Room schema 變更、無 drop 契約（`health-bodycomp/v1`、`garmin-strength/v1`）變更；新依賴 `io.coil-kt:coil-compose:2.7.0`；rollback 直接 revert merge commit 即可。

  ## Verification
  - [x] Build / tests pass (`./gradlew test` once the app scaffold lands; pre-scaffold PRs may be docs-only). — `:app:testDebugUnitTest`（含新增 ExerciseImagesTest 3 案 + ExerciseImageAssetsTest pin 873 張 asset）、`:app:assembleDebug`、`:app:assembleDebugAndroidTest`（新增 instrumented WebP 解碼測試可編譯）全綠。
  - [x] Policy check passed via the pinned `paulsha-conventions` policy engine (`python3 -m policy_check --repo .`). — 0 failure。

  ## Policy checklist
  - [x] `CHANGELOG.md [Unreleased]` has a matching entry, or this PR has `skip-changelog` with a reason. — `### Added` 新增動作示範圖 entry（含 APK 體積與圖源授權說明）。
  - [x] `VERSION` matches the release intent. — 維持 `0.0.0`，非 release PR。
  - [x] Required agent convention files are present and aligned. — 未動任何 agent convention / policy 檔。

  ## Notes

  Closes #17

  Issue 原文建議「火柴人動作圖片」：free-exercise-db dataset 沒有火柴人/線條圖素材，本 PR 以該庫的真人照片示範圖（The Unlicense / public domain）替代——每動作打包 1 張離線縮圖（健身房離線可看），點開 dialog 線上看全尺寸 0.jpg（起始）/ 1.jpg（結束姿勢）。

  OpenSpec change `2026-07-07-exercise-demo-images` 已於同 branch archive（ADDED requirement → `training-core` baseline）。

  🤖 Generated with GitHub Copilot CLI
  ```
- [ ] Push 並開 PR（開完即停手，不 merge、不留言 issue）：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-images
  git push -u origin feature/exercise-demo-images
  gh pr create --base main --head feature/exercise-demo-images --title "feat(training): exercise demo images (bundled thumbnails + online full-size)" --body-file /tmp/pr-body-exercise-images.md
  ```
  預期輸出：PR URL。到此停手——review 與 merge 由 orchestrator 負責。
