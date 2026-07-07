# Exercise NameZh Completion Implementation Plan

> **For agentic workers:** 依 task 順序逐一執行，每個 checkbox step 完成後勾選。TDD：紅燈先行。

**Goal:** 補完動作庫 873 筆的 `nameZh` 繁中翻譯（現況 130 筆全英 + 319 筆半翻，issue #16），並加上動作庫版本 re-seed 機制讓已安裝裝置也拿到新譯名。

**Architecture:** 譯名在 build-time 由 `tools/build_exercise_library.py` 從 `tools/exercises.src.json`（free-exercise-db 英文快照）產生 `app/src/main/assets/exercises.json`，app 首啟由 `ExerciseSeeder` seed 進 Room `exercises` 表。本次把 translate() 重寫為 token/片語級組合翻譯（glossary 42→約 400 條、OVERRIDE 25→97 筆）、工具加 fail-on-untranslated 硬閘，並新增 `ExerciseLibrary.VERSION` + `TrainingPrefs.exerciseLibraryVersion` 版本機制：版本落後時以 `INSERT OR REPLACE` 全量 upsert 刷新（`workout_sets` 以 `exerciseId` 字串參照、無 FK 指向 `exercises`，upsert 不影響既有訓練記錄）。無 DB schema/版本變更、無 migration、無 openspec change（實作既有 training-core v2「873 全翻 zh-tw」requirement 的缺陷修復）。

**Tech Stack:** Python 3（build 工具）、Kotlin + JUnit4（JVM unit test 直接讀 assets）、Room（`OnConflictStrategy.REPLACE` upsert）、DataStore Preferences（版本持久化）、Jetpack Compose（`TrainingRoot` 啟動接線）、Gradle 8.11.1 / AGP 8.9.1。

## Global Constraints

- 工作目錄：git worktree。建立指令：`git -C /home/paul_chen/prj_pri/health-integrator fetch origin && git -C /home/paul_chen/prj_pri/health-integrator worktree add /home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-namezh -b feature/exercise-namezh-completion origin/main`。**所有後續指令在 `/home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-namezh`（下稱 `<WT>`）內執行。**
- 本 plan 檔位於 `/home/paul_chen/prj_pri/health-integrator/docs/superpowers/plans/2026-07-07-exercise-namezh-completion.md`（main 工作樹、尚未 commit）。**第一個 task 的第一步：cp 本 plan 檔到 `<WT>/docs/superpowers/plans/` 並 git add + commit（`docs(plan): ...`）。**
- Gradle 指令前先 `source ~/android-dev/env.sh`。驗證指令：`./gradlew :app:testDebugUnitTest` 與 `./gradlew :app:assembleDebug`。instrumented 測試寫好並確保 `./gradlew :app:assembleDebugAndroidTest` 可編譯即可，**不需啟模擬器**——orchestrator 會在 review 時跑。
- `CHANGELOG.md [Unreleased]` 必須有對應 entry（R-09；`**/*.md` 也算 code path）。
- PR：title 走 `^(feat|fix|docs|refactor|test|build|ci|chore)(\(scope小寫\))?: subject`；body 用 `.github/pull_request_template.md` 七個 checkbox 全勾（附勾選理由）；提及 issue 一律用 `Closes #N`（R-17）；結尾加「🤖 Generated with GitHub Copilot CLI」。**開 PR 後停手，不 merge**（orchestrator 負責 review 與 merge）。
- 政策紅線：不得動 `policy_version`、`.paul-project.yml`、`AGENTS.md`/`GEMINI.md`/`.github/copilot-instructions.md` 的政策段、`CLAUDE.md` 政策段；不得直接 commit main；`python3 -m policy_check --repo .` 必須 fail: 0。
- openspec CLI 可用（1.4.1）。需要 openspec change 的 plan：建 `openspec/changes/<change-id>/`（proposal.md、tasks.md、specs/<capability>/spec.md delta），`openspec validate <change-id> --strict` 必須過；實作完成後在同一 branch 執行 `openspec archive <change-id> --yes`（P4 慣例：archive 併在同一 PR）。參考結構：`openspec/changes/archive/2026-06-29-2026-06-30-training-list-polish/`。**本 plan 不需要 openspec change**（缺陷修復，實作 `openspec/specs/training-core/spec.md` 既有「873 動作全數提供繁中名稱」requirement，非新能力/行為變更），故無 proposal 亦無 archive 步驟。
- TDD：每個有邏輯的變更先寫失敗測試、跑出紅燈、最小實作、綠燈、才 commit。
- 譯名品質標準（OVERRIDE / glossary 一體適用）：(1) zh-tw 健身慣用語（上膊/抓舉/挺舉/臥推/硬舉/提踵/伏地挺身…）；(2) 格式 `{器材前綴}-{動作本體}({修飾})`，無器材前綴則省略 `-`；(3) 除白名單縮寫（EZ/TRX/BOSU/RDL/JM）外不得殘留任何 `[A-Za-z]{2,}` token；(4) 單字母 V/T/Y/L/W/X/I 允許（如 V槓、T槓、W字伸展）；(5) 人名用慣用譯名（阿諾/澤奇/傑佛遜/佐特曼…）。

---

### Task 1: Worktree 建立與 plan 檔入庫

**Files:**
- Create: `<WT>`（git worktree，分支 `feature/exercise-namezh-completion`）
- Create: `<WT>/docs/superpowers/plans/2026-07-07-exercise-namezh-completion.md`（從 main 工作樹複製）

**Interfaces:**
- Produces: worktree 路徑 `<WT> = /home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-namezh`，之後所有 task 的工作目錄。

- [ ] 建立 worktree：
  ```bash
  git -C /home/paul_chen/prj_pri/health-integrator fetch origin && \
  git -C /home/paul_chen/prj_pri/health-integrator worktree add \
    /home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-namezh \
    -b feature/exercise-namezh-completion origin/main
  ```
  預期輸出結尾：`HEAD is now at <sha> ...`（branch `feature/exercise-namezh-completion` 建立成功）。
- [ ] 複製本 plan 檔進 worktree：
  ```bash
  cp /home/paul_chen/prj_pri/health-integrator/docs/superpowers/plans/2026-07-07-exercise-namezh-completion.md \
     /home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-namezh/docs/superpowers/plans/
  ```
- [ ] Commit plan 檔：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-namezh && \
  git add docs/superpowers/plans/2026-07-07-exercise-namezh-completion.md && \
  git commit -m "docs(plan): add exercise nameZh completion implementation plan (issue #16)"
  ```

---

### Task 2: 防回歸 JVM 測試（紅燈）— ExerciseNameZhTest

直接驗證 `app/src/main/assets/exercises.json` 最終產物（防「改了工具忘了重生 JSON」與手改 asset）。JVM unit test（`:app:testDebugUnitTest`）的工作目錄是 app module 目錄，`File("src/main/assets/exercises.json")` 相對路徑可讀（已驗證）。

**Files:**
- Test (Create): `<WT>/app/src/test/java/com/hamanpaul/healthintegrator/training/data/ExerciseNameZhTest.kt`

**Interfaces:**
- Consumes: `ExerciseJson.parse(text: String): List<Exercise>`（既有，`app/src/main/java/com/hamanpaul/healthintegrator/training/data/ExerciseJson.kt:27`；`Exercise` 有 `id: String`、`name: String`、`nameZh: String` 欄位）。
- Produces: 測試白名單 `setOf("EZ", "TRX", "BOSU", "RDL", "JM")`——與 Task 3 工具內 `WHITELIST` 同一組（大小寫不敏感比對）。

- [ ] 寫入完整測試檔 `app/src/test/java/com/hamanpaul/healthintegrator/training/data/ExerciseNameZhTest.kt`：
  ```kotlin
  package com.hamanpaul.healthintegrator.training.data

  import org.junit.Assert.assertEquals
  import org.junit.Assert.assertTrue
  import org.junit.Test
  import java.io.File

  /**
   * 防回歸：直接驗證 app/src/main/assets/exercises.json 的 nameZh 翻譯完整性（issue #16）。
   * JVM unit test 的工作目錄是 app module 目錄，故可用相對路徑讀 assets。
   */
  class ExerciseNameZhTest {
      /** 允許殘留的英文縮寫（品牌/器材縮寫），與 tools/build_exercise_library.py 的 WHITELIST 同步。 */
      private val whitelist = setOf("EZ", "TRX", "BOSU", "RDL", "JM")
      private val latinToken = Regex("[A-Za-z][A-Za-z']+")
      private val cjk = Regex("[\\u4e00-\\u9fff]")

      private fun load() = ExerciseJson.parse(File("src/main/assets/exercises.json").readText())

      @Test fun has_873_entries_and_every_nameZh_contains_chinese() {
          val list = load()
          assertEquals(873, list.size)
          val noCjk = list.filter { !cjk.containsMatchIn(it.nameZh) }
          assertEquals("這些 nameZh 完全沒有中文: ${noCjk.map { it.id }}", 0, noCjk.size)
      }

      @Test fun no_english_tokens_outside_whitelist() {
          val offenders = load().filter { ex ->
              latinToken.findAll(ex.nameZh).any { it.value.uppercase() !in whitelist }
          }
          assertEquals(
              "這些 nameZh 殘留非白名單英文: ${offenders.map { "${it.id}=${it.nameZh}" }}",
              0, offenders.size,
          )
      }

      @Test fun whitelisted_latin_entries_stay_bounded() {
          val wlEntries = load().filter { ex ->
              val tokens = latinToken.findAll(ex.nameZh).toList()
              tokens.isNotEmpty() && tokens.all { it.value.uppercase() in whitelist }
          }
          assertTrue("白名單縮寫筆數異常增加: ${wlEntries.size}", wlEntries.size <= 20)
      }
  }
  ```
- [ ] 跑測試確認紅燈：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-namezh && \
  source ~/android-dev/env.sh && \
  ./gradlew :app:testDebugUnitTest --tests "com.hamanpaul.healthintegrator.training.data.ExerciseNameZhTest"
  ```
  預期紅燈：`3 tests completed, 2 failed`——
  - `has_873_entries_and_every_nameZh_contains_chinese` FAILED（現況 130 筆 nameZh 無任何中文）
  - `no_english_tokens_outside_whitelist` FAILED（現況 449 筆殘留非白名單英文 token）
  - `whitelisted_latin_entries_stay_bounded` 通過（現況 8 筆 ≤ 20）
  若紅燈數字對不上（不是 130/449），停下檢查 `exercises.json` 是否已被動過，不要硬改測試。
- [ ] **本 task 不 commit**（紅燈測試與 Task 3 的實作＋重生 JSON 一起 commit，避免留下紅燈 commit 破壞 bisect）。

---

### Task 3: 重寫 build 工具（token 級組合翻譯 + fail-on-untranslated）並重生 exercises.json（綠燈）

**Files:**
- Modify: `<WT>/tools/build_exercise_library.py`（全檔覆寫，原檔 78 行 → 新檔 452 行；下方給出完整內容）
- Modify: `<WT>/tools/README.md`（全檔覆寫，9 行小檔；下方給出完整內容）
- Regenerate: `<WT>/app/src/main/assets/exercises.json`（由工具重生，勿手改）
- Test: Task 2 的 `ExerciseNameZhTest`（由紅轉綠）

**Interfaces:**
- Consumes: `tools/exercises.src.json`（873 筆 free-exercise-db 快照，欄位 `id`/`name`/`equipment`/…，無 nameZh）。
- Produces: `python3 tools/build_exercise_library.py` → 寫出 `app/src/main/assets/exercises.json`（873 筆全帶 `nameZh`）；殘留非白名單英文 token 時 **exit 1** 並在 stderr 列出 `id | name | nameZh | tokens` 清單。
- 工具內部函式（後續 task 不依賴，但便於除錯）：`translate(name: str, equipment) -> str`、`residual_latin(zh: str) -> list[str]`、`norm_tokens(name: str) -> list[str]`。

翻譯演算法（新 translate()）：
1. `OVERRIDE[id]` 命中 → 直接用精修名（97 筆：原 25 筆 v2 精修全保留 + 72 筆長尾/冗餘精修）。
2. 否則 name 正規化（小寫、`/` `-` 視為空白）成 token 序列，逐位置由長到短（最長 4-gram）貪婪比對：
   - `EQUIP_WORDS`（器材字）：譯名與 equipment 前綴相同 → 吞掉（避免「壺鈴-壺鈴擺盪」）；不同 → inline 翻譯（如 equipment=barbell 但 name 含 kettlebell）。
   - `MODS`（修飾詞）：收進尾端 `(…)`，dict.fromkeys 去重。
   - `PHRASE`（動作/部位/器物片語與單字）：翻譯串進本體。
   - `DROP`（冠詞/介係詞等填充字）：丟棄。
   - `KEEP`（專有名詞）：縮寫留英文（EZ/TRX/BOSU/RDL/JM/單字母），人名用慣用譯名。
   - 都沒中 → token 原樣留下，交給 fail-on-untranslated 攔截（**不會靜默照抄整串英文**——這是舊版的根因缺陷）。
3. 組裝 `{器材前綴}-{本體}{(修飾)}`，無前綴則省 `-`。
4. main() 全量掃描 `residual_latin`（`[A-Za-z][A-Za-z']+` 且不在 WHITELIST）→ 非空即列清單 exit 1；再驗 873 筆數與 5 個 spot-check 後才寫檔。

- [ ] 用以下完整內容**整檔覆寫** `tools/build_exercise_library.py`（此內容已對 `exercises.src.json` 實測通過：0 殘留、14 筆僅含白名單縮寫、5 個 spot-check 全過）：

```python
#!/usr/bin/env python3
"""讀 tools/exercises.src.json，為每筆加 nameZh（token/片語級組合翻譯 + OVERRIDE 精修），
寫回 app/src/main/assets/exercises.json。family 不 bake（runtime 由 Kotlin 算）。

翻譯演算法（v2，issue #16）：
1. OVERRIDE 命中 → 直接用精修名。
2. 否則 name 正規化為小寫 token 序列（`/` `-` 視為空白），由長到短做片語比對：
   - EQUIP_WORDS：器材字。與 equipment 前綴同義 → 吞掉（避免「壺鈴-壺鈴擺盪」重複）；否則 inline 翻譯。
   - MODS：修飾詞 → 收進 `(…)` 後綴。
   - PHRASE：動作/部位/器物片語 → 翻譯進本體。
   - DROP：冠詞介係詞等填充字 → 丟棄。
   - KEEP：專有名詞/縮寫 → 保留指定寫法（品牌縮寫留英文，人名給慣用譯名）。
3. 產出後全量掃描：nameZh 含非 WHITELIST 的 [A-Za-z]{2,} token → 列出清單並 exit 1。
"""
import json, os, re, sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, "tools", "exercises.src.json")
OUT = os.path.join(ROOT, "app", "src", "main", "assets", "exercises.json")

EQUIP = {
    "barbell": "槓鈴", "dumbbell": "啞鈴", "cable": "纜繩", "machine": "機械",
    "kettlebells": "壺鈴", "kettlebell": "壺鈴", "e-z curl bar": "EZ槓", "ez bar": "EZ槓",
    "body only": "徒手", "bands": "彈力帶", "exercise ball": "抗力球", "medicine ball": "藥球",
    "smith machine": "史密斯機", "other": "", "foam roll": "滾筒", None: "",
}

# name 內的器材字：翻譯 == equipment 前綴 → 吞掉；否則 inline 翻譯
EQUIP_WORDS = {
    "kettlebell": "壺鈴", "kettlebells": "壺鈴", "dumbbell": "啞鈴", "dumbbells": "啞鈴",
    "db": "啞鈴", "barbell": "槓鈴", "cable": "纜繩", "smith machine": "史密斯機",
    "medicine ball": "藥球", "exercise ball": "抗力球", "stability ball": "抗力球",
    "swiss ball": "抗力球", "physioball": "抗力球", "band": "彈力帶", "bands": "彈力帶",
    "resistance band": "彈力帶", "foam roll": "滾筒", "foam roller": "滾筒",
    "machine": "機械", "ez bar": "EZ槓", "bodyweight": "徒手", "freehand": "徒手",
}

MODS = {
    "seated": "坐姿", "standing": "站姿", "lying": "臥姿", "incline": "上斜",
    "decline": "下斜", "one arm": "單手", "single arm": "單手", "two arm": "雙手",
    "single leg": "單腿", "one leg": "單腿", "one legged": "單腿", "two legged": "雙腿",
    "double leg": "雙腿", "cross legged": "盤腿",
    "close grip": "窄握", "wide grip": "寬握", "medium grip": "中握",
    "reverse grip": "反握", "neutral grip": "對握", "hammer grip": "錘握",
    "reverse": "反向", "alternating": "交替", "alternate": "交替",
    "bent over": "俯身", "rope": "繩索", "smith": "史密斯機",
    "prone": "俯臥", "supine": "仰臥", "kneeling": "跪姿", "flat bench": "平凳",
    "behind the neck": "頸後", "behind the head": "頸後", "behind head": "頸後",
    "straight arm": "直臂", "bent arm": "屈臂", "bent knee": "屈膝",
    "straight leg": "直腿", "stiff leg": "直腿", "stiff legged": "直腿",
    "walking": "行走", "isometric": "等長", "low pulley": "低滑輪",
    "high pulley": "高滑輪", "on stability ball": "抗力球上",
    "on exercise ball": "抗力球上", "with bands": "彈力帶", "with band": "彈力帶",
    "with chains": "附鐵鏈", "against wall": "靠牆",
    "palms up": "掌心朝上", "palms down": "掌心朝下", "palm up": "掌心朝上",
    "palm down": "掌心朝下", "head down": "頭朝下", "eyes closed": "閉眼",
    "feet elevated": "墊高腳", "elevated": "墊高", "deficit": "赤字",
    "paused": "暫停", "tempo": "節奏", "explosive": "爆發", "dynamic": "動態",
    "advanced": "進階", "intermediate": "中階", "beginner": "初階",
    "heavy": "大重量", "olympic": "奧林匹克", "narrow stance": "窄站距",
    "wide stance": "寬站距", "sumo": "相撲", "quick": "快速",
    "suspended": "懸吊", "stationary": "固定式", "extended": "延伸",
    "pronated": "正握", "supinated": "反握", "facing down": "面朝下",
    "facing up": "面朝上", "facing": "面向", "face down": "面朝下",
    "face up": "面朝上",
}

PHRASE = {
    # ---- 推類 ----
    "incline bench press": "上斜臥推", "decline bench press": "下斜臥推",
    "bench press": "臥推", "floor press": "地板臥推", "chest press": "胸推",
    "shoulder press": "肩推", "overhead press": "過頭推", "military press": "軍事推舉",
    "push press": "借力推舉", "arnold press": "阿諾推舉", "pin press": "半程臥推",
    "leg press": "腿推", "pallof press": "帕洛夫推", "press": "推舉", "presses": "推舉",
    "push up": "伏地挺身", "pushup": "伏地挺身", "push ups": "伏地挺身",
    "pushups": "伏地挺身", "handstand push up": "倒立伏地挺身",
    "dip": "撐體", "dips": "撐體", "push": "推", "pushdown": "下壓",
    # ---- 拉類 ----
    "lat pulldown": "高位下拉", "pulldown": "下拉", "pulldowns": "下拉",
    "pull up": "引體向上", "pullup": "引體向上", "pull ups": "引體向上",
    "pullups": "引體向上", "chin up": "反握引體向上", "chin ups": "反握引體向上",
    "chins": "反握引體向上", "muscle up": "暴力上槓",
    "face pull": "面拉", "upright row": "直立划船", "row": "划船", "rows": "划船",
    "inverted row": "反向划船", "renegade row": "叛逆划船",
    "rack pull": "架上硬舉", "pull in": "收腿", "pullover": "仰臥拉舉",
    "pull apart": "拉開", "pull through": "臀後拉", "high pull": "高拉",
    "pull": "拉", "pulls": "拉", "shrug": "聳肩", "shrugs": "聳肩",
    # ---- 蹲/下肢 ----
    "front squat": "頸前蹲", "split squat": "分腿蹲", "overhead squat": "過頭蹲",
    "hack squat": "哈克深蹲", "goblet squat": "高腳杯深蹲", "jump squat": "深蹲跳",
    "squat jump": "深蹲跳", "pistol squat": "單腳蹲", "box squat": "箱式深蹲",
    "squat": "深蹲", "squats": "深蹲",
    "romanian deadlift": "羅馬尼亞硬舉", "stiff legged deadlift": "直腿硬舉",
    "sumo deadlift": "相撲硬舉", "deadlift": "硬舉", "deadlifts": "硬舉",
    "dead lift": "硬舉", "leg extension": "腿屈伸", "leg extensions": "腿屈伸",
    "leg curl": "腿彎舉", "leg curls": "腿彎舉", "lunge": "弓步蹲", "lunges": "弓步蹲",
    "lunge pass": "弓步傳球", "calf raise": "提踵", "calf raises": "提踵",
    "calf press": "腿推提踵", "step up": "登階", "step ups": "登階",
    "box jump": "跳箱", "depth jump": "深跳", "broad jump": "立定跳遠",
    "long jump": "立定跳遠", "vertical jump": "垂直跳", "tuck jump": "抱膝跳",
    "split jump": "分腿跳", "jump": "跳", "jumps": "跳",
    "hip thrust": "臀推", "glute bridge": "臀橋", "bridge": "橋式", "bridges": "橋式",
    "glute kickback": "臀部後踢", "kickback": "後踢", "good morning": "早安式",
    "hip raise": "抬臀", "butt lift": "臀橋", "butt ups": "抬臀",
    "pelvic tilt": "骨盆傾斜", "wall sit": "靠牆深蹲", "sissy squat": "西西深蹲",
    # ---- 奧舉/爆發/壺鈴 ----
    "clean and jerk": "挺舉", "clean and press": "上膊推舉", "power clean": "爆發上膊",
    "hang clean": "懸垂上膊", "muscle clean": "肌力上膊", "clean pull": "上膊拉",
    "clean": "上膊", "power snatch": "爆發抓舉", "hang snatch": "懸垂抓舉",
    "snatch pull": "抓舉拉", "snatch": "抓舉", "split jerk": "分腿挺",
    "power jerk": "爆發上挺", "push jerk": "借力上挺", "jerk": "上挺",
    "from blocks": "架上", "below knees": "膝下", "hang": "懸垂", "power": "爆發",
    "kettlebell swing": "壺鈴擺盪", "swing": "擺盪", "swings": "擺盪",
    "turkish get up": "土耳其起立", "get up": "起立", "getup": "起立",
    "windmill": "風車", "thruster": "深蹲推舉", "wall ball": "牆球",
    "ball slam": "砸球", "slam": "砸球", "bottoms up": "壺底朝上",
    # ---- 肩/臂 ----
    "lateral raise": "側平舉", "front raise": "前平舉", "rear delt": "後三角",
    "deltoid raise": "三角肌平舉", "laterals": "側平舉", "scaption": "肩胛面平舉",
    "raise": "上抬", "raises": "上抬",
    "preacher curl": "牧師椅彎舉", "hammer curl": "錘式彎舉", "drag curl": "貼身彎舉",
    "concentration curl": "集中彎舉", "spider curl": "蜘蛛彎舉",
    "zottman curl": "佐特曼彎舉", "wrist curl": "腕彎舉",
    "curl": "彎舉", "curls": "彎舉",
    "triceps extension": "三頭伸展", "tricep extension": "三頭伸展",
    "skull crusher": "三頭碎顱式", "skullcrusher": "三頭碎顱式",
    "triceps": "三頭", "tricep": "三頭", "biceps": "二頭", "bicep": "二頭",
    "extension": "伸展", "extensions": "伸展",
    "fly": "飛鳥", "flye": "飛鳥", "flyes": "飛鳥", "flys": "飛鳥",
    "crossover": "交叉", "iron cross": "鐵十字", "crosses": "交叉",
    "preacher": "牧師椅", "hammer": "錘式", "concentration": "集中",
    # ---- 核心 ----
    "crunch": "捲腹", "crunches": "捲腹", "sit up": "仰臥起坐", "situp": "仰臥起坐",
    "sit ups": "仰臥起坐", "plank": "棒式", "side plank": "側棒式",
    "russian twist": "俄羅斯轉體", "twist": "轉體", "twists": "轉體",
    "leg raise": "抬腿", "leg raises": "抬腿", "knee raise": "抬膝",
    "knee raises": "抬膝", "ab roller": "健腹輪", "ab rollout": "腹肌滾輪",
    "rollout": "滾輪", "roller": "滾輪", "dead bug": "死蟲式", "bird dog": "鳥狗式",
    "mountain climber": "登山者", "mountain climbers": "登山者",
    "flutter kicks": "打水踢腿", "scissor kick": "剪刀踢",
    "heel touchers": "碰觸腳跟", "toe touchers": "觸趾捲腹", "v up": "V字起坐",
    "jackknife": "折刀捲腹", "side bend": "側彎", "bend": "彎身", "bends": "彎身",
    "woodchopper": "伐木", "wood chop": "伐木", "chop": "伐木",
    "knee tuck": "收膝", "tuck": "屈體", "tucks": "屈體", "sit out": "轉髖撐",
    "hip flexor": "髖屈肌", "rotation": "旋轉", "rotations": "旋轉",
    "external rotation": "外旋", "internal rotation": "內旋",
    "adduction": "內收", "adductions": "內收", "abduction": "外展",
    "abductions": "外展", "flexion": "屈曲", "pronation": "旋前",
    "supination": "旋後", "wipers": "雨刷式", "cocoons": "繭式捲腹",
    "crucifix": "十字支撐", "squeezes": "夾緊",
    # ---- 伸展/有氧/敏捷 ----
    "stretch": "伸展", "stretches": "伸展", "smr": "肌筋膜放鬆",
    "foam rolling": "滾筒放鬆", "circles": "繞環", "circle": "繞環",
    "arm circles": "手臂繞環", "hip circles": "髖繞環",
    "treadmill": "跑步機", "running": "跑步", "run": "跑步", "jog": "慢跑",
    "jogging": "慢跑", "sprint": "衝刺", "sprints": "衝刺",
    "bicycling": "騎自行車", "bike": "自行車", "air bike": "空中腳踏車",
    "elliptical": "橢圓機", "rowing": "划船機", "jump rope": "跳繩",
    "rope jumping": "跳繩", "skating": "滑冰", "swimming": "游泳",
    "walk": "行走", "crawl": "爬行", "bear crawl": "熊爬", "carry": "負重行走",
    "farmers walk": "農夫走路", "farmer's walk": "農夫走路",
    "suitcase carry": "單邊負重行走", "hop": "單腳跳", "hops": "單腳跳",
    "bound": "跨跳", "bounding": "跨跳", "leap": "跳躍", "skip": "跳步",
    "skipping": "跳步", "shuffle": "滑步", "slide": "滑行", "slides": "滑行",
    "drill": "訓練", "drills": "訓練", "warm up": "熱身", "warmup": "熱身",
    "butt kicks": "踢臀跑", "high knees": "高抬腿", "frog hops": "蛙跳",
    "frog": "青蛙", "carioca": "卡里奧卡步", "180's": "180度跳轉",
    "fast": "快速", "acceleration": "加速",
    # ---- 部位 ----
    "chest": "胸", "back": "背", "lats": "背闊肌", "lat": "背闊",
    "latissimus dorsi": "背闊肌", "shoulder": "肩", "shoulders": "肩",
    "trap": "斜方肌", "traps": "斜方肌", "neck": "頸", "arm": "手臂",
    "arms": "手臂", "forearm": "前臂", "forearms": "前臂",
    "wrist": "手腕", "wrists": "手腕", "elbow": "手肘", "elbows": "手肘",
    "leg": "腿", "legs": "腿", "legged": "腿", "thigh": "大腿", "thighs": "大腿",
    "hamstring": "腿後肌", "hamstrings": "腿後肌", "ham": "腿後肌",
    "quad": "股四頭肌", "quads": "股四頭肌", "quadriceps": "股四頭肌",
    "glute": "臀", "glutes": "臀", "butt": "臀", "hip": "髖", "hips": "髖",
    "calf": "小腿", "calves": "小腿", "shin": "脛", "tibialis": "脛前肌",
    "ankle": "腳踝", "ankles": "腳踝", "knee": "膝", "knees": "膝",
    "toe": "腳尖", "toes": "腳尖", "heel": "腳跟", "head": "頭", "body": "身體",
    "torso": "軀幹", "spine": "脊椎", "core": "核心", "abs": "腹肌", "ab": "腹",
    "abdominal": "腹部", "oblique": "腹斜肌", "obliques": "腹斜肌",
    "groin": "鼠蹊", "adductor": "內收肌", "adductors": "內收肌",
    "abductor": "外展肌", "abductors": "外展肌", "deltoid": "三角肌",
    "delt": "三角肌", "pectoral": "胸肌", "rhomboids": "菱形肌",
    "erectors": "豎脊肌", "flexor": "屈肌", "flexors": "屈肌",
    "rotator cuff": "旋轉肌袖", "brachialis": "肱肌", "peroneals": "腓骨肌",
    "iliotibial tract": "髂脛束", "sternum": "胸骨", "anterior": "前側",
    "posterior": "後側", "chin": "下巴", "hands": "手", "hand": "手",
    "handed": "手", "palms": "掌", "palm": "掌", "finger": "手指",
    "fingers": "手指", "foot": "足", "feet": "腳",
    # ---- 方位/形容 ----
    "side": "側", "front": "前", "rear": "後", "upper": "上", "lower": "下",
    "top": "頂部", "bottom": "底部", "middle": "中", "mid": "中位",
    "inner": "內側", "outer": "外側", "cross": "交叉", "cross body": "跨體",
    "overhead": "過頭", "behind the back": "背後", "behind": "後方",
    "above": "高於", "below": "低於", "between": "之間", "through": "穿過",
    "around": "繞", "over": "越過", "up": "向上", "ups": "向上", "down": "向下",
    "out": "向外", "downward": "向下", "upward": "向上", "linear": "直線",
    "lateral": "側向", "diagonal": "對角", "backward": "後退",
    "backwards": "後退", "forward": "前進", "vertical": "垂直",
    "double": "雙", "triple": "三次", "one": "單", "two": "雙", "three": "三",
    "half": "半程", "full": "全程", "partial": "半程", "partials": "半程",
    "single": "單邊", "multiple": "多次", "open": "打開", "close": "閉合",
    "wide": "寬", "narrow": "窄", "high": "高", "low": "低", "long": "長",
    "short": "短", "big": "大", "medium": "中等", "all fours": "四足跪姿",
    "split": "分腿", "straight": "直", "stiff": "僵直", "bent": "屈體",
    "upright": "直立", "inverted": "倒置", "hanging": "懸吊",
    "isolated": "孤立", "assisted": "輔助", "resisted": "阻力",
    "resistance": "阻力", "static": "靜態", "natural": "自然", "iso": "等長",
    "kipping": "擺盪式", "plyo": "增強式", "plyometric": "增強式",
    "weighted": "負重", "bodyweight": "徒手", "depth": "深度", "speed": "速度",
    "load": "負重", "range": "行程", "motion": "動作", "stance": "站距",
    "positions": "位置", "position": "姿勢", "part": "段", "point": "點",
    "series": "系列", "progression": "進階", "moving": "移動", "mixed": "混合",
    "stride": "跨步", "step": "踏步", "steps": "踏步",
    # ---- 器物/場地 ----
    "floor": "地板", "wall": "牆", "bench": "凳", "chair": "椅子", "box": "跳箱",
    "platform": "平台", "blocks": "架", "rack": "架", "sled": "雪橇",
    "atlas stones": "阿特拉斯石", "atlas stone": "阿特拉斯石", "stone": "石",
    "stones": "石", "tire": "輪胎", "log": "圓木", "axle": "軸槓", "keg": "酒桶",
    "yoke": "軛架", "harness": "拖曳帶", "landmine": "地雷管", "hurdle": "跨欄",
    "cone": "角錐", "ladder": "繩梯", "trainer": "訓練器",
    "balance board": "平衡板", "balance": "平衡", "ball": "球", "bar": "槓",
    "bars": "槓", "parallel bar": "雙槓", "parallel": "平行", "plate": "槓片",
    "board": "板", "chains": "鐵鏈", "chain": "鐵鏈", "ropes": "繩",
    "battling ropes": "戰繩", "straps": "助握帶", "strap": "助握帶",
    "handle": "把手", "handles": "把手", "pulley": "滑輪", "pins": "保護槓",
    "pin": "保護槓", "towel": "毛巾", "bag": "沙袋", "wheel": "輪",
    "cambered": "弧形槓", "rickshaw": "人力車架", "prowler": "雪橇",
    "sandbag": "沙袋", "jammer": "推撐架", "ring": "吊環", "rings": "吊環",
    "leverage": "槓桿式", "stairs": "階梯", "mill": "階梯機", "car": "汽車",
    "ceiling": "天花板", "world": "世界", "worlds": "世界",
    # ---- 動詞/其他 ----
    "hold": "支撐", "holds": "支撐", "lift": "上舉", "lifts": "上舉",
    "kick": "踢", "kicks": "踢", "punch": "出拳", "throw": "拋擲", "toss": "拋擲",
    "pass": "傳球", "flip": "翻轉", "drag": "拖行", "drags": "拖行",
    "drop": "下放", "catch": "接", "thrust": "推挺", "pinch": "捏握",
    "grab": "抓握", "squeeze": "夾緊", "spread": "外展", "splits": "劈腿",
    "roll": "滾動", "rolls": "滾動", "climb": "攀爬",
    "hyperextension": "背屈伸", "hyperextensions": "背屈伸",
    "pushoff": "蹬推", "push off": "蹬推", "touch": "碰觸", "touches": "碰觸",
    "reach": "延伸", "stand": "站立", "sit": "坐", "march": "踏步",
    "marching": "踏步", "hug": "環抱", "shot": "投擲", "shotput": "鉛球",
    "start": "起跑", "technique": "技術", "exercise": "運動",
    "response": "反應", "recovery": "恢復", "activation": "啟動",
    "mobility": "活動度", "release": "放開", "return": "回位",
    "delivery": "交付", "looking": "看向", "rocking": "搖擺",
    "seesaw": "蹺蹺板式", "figure": "字型", "scoop": "鏟式",
    "guillotine": "斷頭台", "judo": "柔道", "butterfly": "蝴蝶機夾胸",
    "powerlifting": "力量舉式", "anti gravity": "反重力",
    "around the worlds": "繞世界", "car drivers": "方向盤轉舉",
    "cat": "貓式", "child's pose": "嬰兒式", "circus bell": "馬戲團啞鈴",
    "clock": "時鐘", "donkey": "驢式", "gorilla": "大猩猩式",
    "groiners": "鼠蹊開跨", "inchworm": "毛毛蟲爬行",
    "frankenstein": "科學怪人式", "heaving": "借力", "muscle": "肌肉",
    "hack": "哈克", "locust": "蝗蟲式", "monster": "怪獸", "claw": "爪",
    "para": "並列", "pirate": "海盜", "ships": "船", "dead": "直膝",
    "pike": "屈體", "handstand": "倒立", "sides": "兩側", "superman": "超人式",
    "vacuum": "真空收縮", "stomach": "腹部",
}

DROP = {"the", "a", "an", "of", "with", "and", "to", "from", "on", "in", "for",
        "your", "into", "at", "or", "using", "while", "as", "by", "via",
        "against", "across", "alternative", "style", "version", "variation",
        "grip", "attachment", "off", "no", "it"}

KEEP = {"ez": "EZ", "trx": "TRX", "bosu": "BOSU", "rdl": "RDL", "jm": "JM",
        "v": "V", "t": "T", "y": "Y", "l": "L", "w": "W", "x": "X", "i": "I",
        "svend": "斯文德", "zercher": "澤奇", "jefferson": "傑佛遜",
        "arnold": "阿諾", "bradford": "布拉德福德", "cuban": "古巴",
        "romanian": "羅馬尼亞", "bulgarian": "保加利亞", "russian": "俄羅斯",
        "turkish": "土耳其", "scott": "史考特", "tate": "泰特",
        "gironda": "吉隆達", "pallof": "帕洛夫", "sots": "索茨",
        "anderson": "安德森", "zottman": "佐特曼", "zone": "區間"}

# nameZh 允許殘留的英文縮寫（比對時不分大小寫；亦為 ExerciseNameZhTest 白名單）
WHITELIST = {"ez", "trx", "bosu", "rdl", "jm"}

OVERRIDE = {
    # ---- v2 既有精修（§6 常用動作），全數保留 ----
    "Barbell_Squat": "槓鈴-深蹲", "Barbell_Full_Squat": "槓鈴-全深蹲",
    "Front_Barbell_Squat": "槓鈴-頸前蹲", "Barbell_Lunge": "槓鈴-弓步蹲",
    "Dumbbell_Lunges": "啞鈴-弓步蹲", "Leg_Press": "機械-腿推",
    "Leg_Extensions": "機械-腿屈伸", "Seated_Leg_Curl": "機械-坐姿腿彎舉",
    "Lying_Leg_Curls": "機械-臥姿腿彎舉", "Barbell_Deadlift": "槓鈴-硬舉",
    "Romanian_Deadlift": "槓鈴-羅馬尼亞硬舉(RDL)", "Bent_Over_Barbell_Row": "槓鈴-俯身划船",
    "One-Arm_Dumbbell_Row": "啞鈴-單手划船", "Chin-Up": "反握引體向上",
    "Barbell_Bench_Press_-_Medium_Grip": "槓鈴-臥推(中握)",
    "Barbell_Incline_Bench_Press_-_Medium_Grip": "槓鈴-上斜臥推(中握)",
    "Butterfly": "機械-飛鳥(蝴蝶機)", "Dumbbell_Flyes": "啞鈴-飛鳥",
    "Barbell_Shoulder_Press": "槓鈴-肩推", "Dumbbell_Shoulder_Press": "啞鈴-肩推",
    "Dumbbell_One-Arm_Shoulder_Press": "啞鈴-單手肩推", "Face_Pull": "纜繩-面拉",
    "Barbell_Curl": "槓鈴-二頭彎舉", "Triceps_Pushdown": "纜繩-三頭下壓",
    "Preacher_Curl": "牧師椅-彎舉",
    # ---- issue #16 長尾精修（規則無法組出自然譯名者）----
    "Bradford_Rocky_Presses": "槓鈴-布拉德福德推舉(頸前後交替)",
    "Conans_Wheel": "柯南之輪(負重繞行)",
    "Dancers_Stretch": "舞者伸展",
    "Iron_Crosses_stretch": "鐵十字伸展",
    "Janda_Sit-Up": "徒手-揚達仰臥起坐",
    "London_Bridges": "倫敦橋互拉",
    "Otis-Up": "仰臥起坐推舉",
    "Piriformis-SMR": "滾筒-梨狀肌肌筋膜放鬆",
    "Platform_Hamstring_Slides": "平台腿後肌滑行",
    "Plie_Dumbbell_Squat": "啞鈴-芭蕾蹲(寬站距)",
    "Power_Stairs": "力量階梯",
    "Prone_Manual_Hamstring": "俯臥同伴阻力腿後彎舉",
    "Prowler_Sprint": "雪橇衝刺",
    "Pullups": "徒手-引體向上",
    "Pushups_Close_and_Wide_Hand_Positions": "徒手-伏地挺身(窄距與寬距)",
    "Pyramid": "抗力球-金字塔式",
    "Rack_Delivery": "槓鈴-翻槓上架",
    "Rack_Pulls": "槓鈴-架上硬舉",
    "Recumbent_Bike": "機械-臥式自行車",
    "Return_Push_from_Stance": "藥球-站姿回推",
    "Ring_Dips": "吊環撐體",
    "Rocket_Jump": "徒手-火箭跳",
    "Rocking_Standing_Calf_Raise": "槓鈴-搖擺式站姿提踵",
    "Rocky_Pull-Ups_Pulldowns": "洛基引體向上(前後交替)",
    "Rope_Climb": "爬繩",
    "Round_The_World_Shoulder_Stretch": "肩部環繞伸展",
    "Runners_Stretch": "跑者伸展",
    "Sandbag_Load": "沙袋上載",
    "Scapular_Pull-Up": "肩胛引體向上",
    "Scissors_Jump": "徒手-剪刀跳",
    "Seated_Good_Mornings": "槓鈴-坐姿早安式",
    "Seated_Leg_Tucks": "徒手-坐姿收腿捲腹",
    "Seated_One-arm_Cable_Pulley_Rows": "纜繩-坐姿單手滑輪划船",
    "See-Saw_Press_Alternating_Side_Press": "啞鈴-蹺蹺板推舉(交替)",
    "Shotgun_Row": "纜繩-單手獵槍划船",
    "Single-Leg_Hop_Progression": "單腿跳進階",
    "Sledgehammer_Swings": "大錘掄擊輪胎",
    "Spell_Caster": "啞鈴-施法者轉體",
    "Spider_Crawl": "徒手-蜘蛛爬行",
    "Spinal_Stretch": "脊椎伸展",
    "Squat_with_Plate_Movers": "槓鈴-深蹲接推槓片",
    "Stairmaster": "機械-樓梯機",
    "Standing_Dumbbell_Straight-Arm_Front_Delt_Raise_Above_Head": "啞鈴-站姿直臂前平舉過頭",
    "Standing_Gastrocnemius_Calf_Stretch": "站姿腓腸肌伸展",
    "Standing_Hip_Flexors": "站姿髖屈肌伸展",
    "Standing_Soleus_And_Achilles_Stretch": "站姿比目魚肌與跟腱伸展",
    "Standing_Towel_Triceps_Extension": "徒手-站姿毛巾三頭伸展",
    "Star_Jump": "徒手-星形跳",
    "Step_Mill": "機械-階梯機",
    "Stomach_Vacuum": "徒手-腹部真空收縮",
    "Superman": "徒手-超人式",
    "Suspended_Fallout": "懸吊前倒支撐",
    "The_Straddle": "跨坐體前屈伸展",
    "Trail_Running_Walking": "越野跑走",
    "Underhand_Cable_Pulldowns": "纜繩-反握直臂下拉",
    "Upper_Back-Leg_Grab": "坐姿抱腿上背伸展",
    "Wind_Sprints": "徒手-間歇衝刺",
    "Windmills": "臥姿風車擺腿",
    "Worlds_Greatest_Stretch": "世界最佳伸展",
    "Zottman_Preacher_Curl": "啞鈴-佐特曼牧師椅彎舉",
    # ---- 器材與 name 打架的冗餘修飾精修 ----
    "Bodyweight_Flyes": "EZ槓-徒手滑動飛鳥",
    "Close-Grip_EZ_Bar_Curl": "EZ槓-彎舉(窄握)",
    "Decline_EZ_Bar_Triceps_Extension": "EZ槓-三頭伸展(下斜)",
    "Lying_Close-Grip_Barbell_Triceps_Press_To_Chin": "EZ槓-臥姿窄握三頭伸展至下巴",
    "Reverse_Barbell_Preacher_Curls": "EZ槓-反握牧師椅彎舉",
    "Hyperextensions_With_No_Hyperextension_Bench": "徒手-無凳背屈伸",
    "Lying_Bent_Leg_Groin": "臥姿屈膝鼠蹊伸展",
    "Lying_Glute": "徒手-臥姿臀部伸展",
    "Seated_Head_Harness_Neck_Resistance": "坐姿頭帶頸部訓練",
    "Barbell_Squat_To_A_Bench": "槓鈴-坐凳深蹲",
    "90_90_Hamstring": "徒手-90/90腿後肌伸展",
    "Chest_Push_with_Run_Release": "藥球-胸推放球起跑",
}

MAX_PHRASE_LEN = 4


def norm_tokens(name: str):
    low = name.lower().replace("/", " ").replace("-", " ")
    return re.findall(r"[a-z0-9']+", low)


def translate(name: str, equipment) -> str:
    equip = EQUIP.get((equipment or "").lower(), "")
    toks = norm_tokens(name)
    out, mods = [], []
    i = 0
    while i < len(toks):
        matched = False
        for length in range(min(MAX_PHRASE_LEN, len(toks) - i), 0, -1):
            ph = " ".join(toks[i:i + length])
            if ph in EQUIP_WORDS:
                if EQUIP_WORDS[ph] != equip:
                    out.append(EQUIP_WORDS[ph])
                i += length
                matched = True
                break
            if ph in MODS:
                mods.append(MODS[ph])
                i += length
                matched = True
                break
            if ph in PHRASE:
                out.append(PHRASE[ph])
                i += length
                matched = True
                break
        if not matched:
            tok = toks[i]
            if tok in DROP:
                pass
            elif tok in KEEP:
                out.append(KEEP[tok])
            else:
                out.append(tok)  # 未翻 token 原樣留下，由 fail-on-untranslated 攔
            i += 1
    body = "".join(out)
    variant = f"({''.join(dict.fromkeys(mods))})" if mods else ""
    return f"{equip}-{body}{variant}" if equip else f"{body}{variant}"


def residual_latin(zh: str):
    """nameZh 中非白名單的 [A-Za-z]{2,} token（含 ' 連字）。"""
    return [t for t in re.findall(r"[A-Za-z][A-Za-z']+", zh) if t.lower() not in WHITELIST]


def main():
    data = json.load(open(SRC, encoding="utf-8"))
    ids = {x["id"] for x in data}
    missing = [k for k in OVERRIDE if k not in ids]
    assert not missing, f"OVERRIDE key 不存在於 src（打錯字？）: {missing}"
    for x in data:
        x["nameZh"] = OVERRIDE.get(x["id"]) or translate(x["name"], x.get("equipment"))
    fails = [(x["id"], x["name"], x["nameZh"], residual_latin(x["nameZh"]))
             for x in data if residual_latin(x["nameZh"])]
    if fails:
        print(f"FAIL: {len(fails)} 筆 nameZh 殘留非白名單英文 token：", file=sys.stderr)
        for fid, name, zh, toks in fails:
            print(f"  {fid} | {name} | {zh} | {toks}", file=sys.stderr)
        sys.exit(1)
    assert all(x.get("nameZh") for x in data), "有 entry 缺 nameZh"
    assert len(data) == 873, f"數量異常: {len(data)}"
    by_id = {x["id"]: x for x in data}
    assert by_id["Barbell_Squat"]["nameZh"] == "槓鈴-深蹲"
    assert by_id["Barbell_Deadlift"]["nameZh"] == "槓鈴-硬舉"
    assert by_id["Alternating_Hang_Clean"]["nameZh"] == "壺鈴-懸垂上膊(交替)"
    assert by_id["Ab_Roller"]["nameZh"] == "健腹輪"
    assert by_id["Behind_Head_Chest_Stretch"]["nameZh"] == "胸伸展(頸後)"
    json.dump(data, open(OUT, "w", encoding="utf-8"), ensure_ascii=False, indent=1)
    print(f"OK: wrote {len(data)} exercises with nameZh -> {OUT}")


if __name__ == "__main__":
    main()
```

- [ ] 跑工具重生 asset：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-namezh && python3 tools/build_exercise_library.py
  ```
  預期輸出（exit 0）：
  ```
  OK: wrote 873 exercises with nameZh -> /home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-namezh/app/src/main/assets/exercises.json
  ```
  若 exit 1 並列出 `FAIL: N 筆 nameZh 殘留非白名單英文 token`：逐筆依「譯名品質標準」（見 Global Constraints）補進 `OVERRIDE`（key 一定要從清單第一欄的 id 原樣複製，工具會 assert key 存在於 src）或補 glossary，重跑到 exit 0。範例：`Alternating_Hang_Clean` 這種規則可組出的不需 OVERRIDE（會產出 `壺鈴-懸垂上膊(交替)`）；`Conans_Wheel` 這種專有名詞才進 OVERRIDE（`柯南之輪(負重繞行)`）。
- [ ] 抽查產物品質（不改動任何檔案；heredoc 內容含結尾 `PY` 都必須從行首開始）：

```bash
cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-namezh && python3 - << 'PY'
import json
d = {x['id']: x['nameZh'] for x in json.load(open('app/src/main/assets/exercises.json'))}
for i in ['Alternating_Hang_Clean','Clean_and_Jerk','Ab_Roller','Arnold_Dumbbell_Press','90_90_Hamstring','V-Bar_Pulldown','Barbell_Squat']:
    print(i, '->', d[i])
PY
```

  預期輸出：
  ```
  Alternating_Hang_Clean -> 壺鈴-懸垂上膊(交替)
  Clean_and_Jerk -> 槓鈴-挺舉
  Ab_Roller -> 健腹輪
  Arnold_Dumbbell_Press -> 啞鈴-阿諾推舉
  90_90_Hamstring -> 徒手-90/90腿後肌伸展
  V-Bar_Pulldown -> 纜繩-V槓下拉
  Barbell_Squat -> 槓鈴-深蹲
  ```
- [ ] 跑 Task 2 測試確認綠燈：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-namezh && \
  source ~/android-dev/env.sh && \
  ./gradlew :app:testDebugUnitTest --tests "com.hamanpaul.healthintegrator.training.data.ExerciseNameZhTest"
  ```
  預期：`BUILD SUCCESSFUL`（3 tests 全過；綠燈後白名單縮寫筆數應為 14 ≤ 20）。
- [ ] **整檔覆寫** `tools/README.md`（同步工具行為敘述），直接執行（heredoc 內容從行首開始）：

```bash
cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-namezh && cat > tools/README.md << 'READMEEOF'
# tools

`build_exercise_library.py`：由 `exercises.src.json`（free-exercise-db 873 英文快照，Unlicense）
產生 `app/src/main/assets/exercises.json`（加 `nameZh`）。

重建：`python3 tools/build_exercise_library.py`

- 翻譯 = token/片語級組合（器材字吞掉、修飾詞入 `(…)` 後綴、片語→單字 glossary 由長到短貪婪比對），
  長尾以 OVERRIDE 精修（97 筆）；英文原名保留為 UI 副標。
- fail-on-untranslated：產出 nameZh 殘留非白名單（EZ/TRX/BOSU/RDL/JM）英文 token 時 exit 1 並列出清單。
  白名單與 `ExerciseNameZhTest`（JVM，直接驗 assets）同步。
- `family` 不在 JSON，由 app 端 `FamilyClassifier`（runtime，可單測）依 `primaryMuscles` 算。
READMEEOF
```
- [ ] 跑全量 unit suite 確認無回歸（既有 `ExerciseJsonTest` 等不受影響）：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-namezh && \
  source ~/android-dev/env.sh && ./gradlew :app:testDebugUnitTest
  ```
  預期：`BUILD SUCCESSFUL`。
- [ ] Commit（測試 + 工具 + 產物 + README 一起）：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-namezh && \
  git add tools/build_exercise_library.py tools/README.md \
          app/src/main/assets/exercises.json \
          app/src/test/java/com/hamanpaul/healthintegrator/training/data/ExerciseNameZhTest.kt && \
  git commit -m "fix(training): token-level zh-tw translation with fail-on-untranslated gate; regen 873 exercise names"
  ```

---

### Task 4: ExerciseLibrary 版本純邏輯（TDD）

**Files:**
- Test (Create): `<WT>/app/src/test/java/com/hamanpaul/healthintegrator/training/library/ExerciseLibraryTest.kt`
- Create: `<WT>/app/src/main/java/com/hamanpaul/healthintegrator/training/library/ExerciseLibrary.kt`

**Interfaces:**
- Produces:
  - `object ExerciseLibrary`（package `com.hamanpaul.healthintegrator.training.library`）
  - `ExerciseLibrary.VERSION: Int`（`const val`，本次 = 2；語意：1 = v2 原始動作庫，2 = 本次補翻。之後每次改 `exercises.json` 內容就 +1）
  - `ExerciseLibrary.shouldReseed(current: Int, stored: Int): Boolean`——`stored < current` 時為 true；Task 5 的 `TrainingRoot` 接線與測試都用這個簽名。

- [ ] 寫入完整測試檔 `app/src/test/java/com/hamanpaul/healthintegrator/training/library/ExerciseLibraryTest.kt`：
  ```kotlin
  package com.hamanpaul.healthintegrator.training.library

  import org.junit.Assert.assertEquals
  import org.junit.Assert.assertFalse
  import org.junit.Assert.assertTrue
  import org.junit.Test

  class ExerciseLibraryTest {
      @Test fun version_is_2_after_namezh_completion() {
          assertEquals(2, ExerciseLibrary.VERSION)
      }

      @Test fun reseed_when_stored_behind_current() {
          assertTrue(ExerciseLibrary.shouldReseed(current = 2, stored = 0)) // 新安裝或舊版未記錄
          assertTrue(ExerciseLibrary.shouldReseed(current = 2, stored = 1))
      }

      @Test fun no_reseed_when_stored_at_or_ahead() {
          assertFalse(ExerciseLibrary.shouldReseed(current = 2, stored = 2))
          assertFalse(ExerciseLibrary.shouldReseed(current = 2, stored = 3)) // APK 降版不觸發
      }
  }
  ```
- [ ] 跑測試確認紅燈：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-namezh && \
  source ~/android-dev/env.sh && \
  ./gradlew :app:testDebugUnitTest --tests "com.hamanpaul.healthintegrator.training.library.ExerciseLibraryTest"
  ```
  預期紅燈：`:app:compileDebugUnitTestKotlin FAILED`，錯誤含 `Unresolved reference: ExerciseLibrary`（實作尚不存在，編譯失敗即紅燈）。
- [ ] 最小實作，寫入完整檔案 `app/src/main/java/com/hamanpaul/healthintegrator/training/library/ExerciseLibrary.kt`：
  ```kotlin
  package com.hamanpaul.healthintegrator.training.library

  /** 動作庫（assets/exercises.json）內容版本。每次改內容（如補翻 nameZh）就 +1。 */
  object ExerciseLibrary {
      /** 1 = training-core v2 原始動作庫；2 = issue #16 nameZh 補翻。 */
      const val VERSION = 2

      /** stored（已 seed 進 Room 的版本，prefs 未設定時為 0）落後 current 即需 re-seed（upsert）。 */
      fun shouldReseed(current: Int, stored: Int): Boolean = stored < current
  }
  ```
- [ ] 跑測試確認綠燈：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-namezh && \
  source ~/android-dev/env.sh && \
  ./gradlew :app:testDebugUnitTest --tests "com.hamanpaul.healthintegrator.training.library.ExerciseLibraryTest"
  ```
  預期：`BUILD SUCCESSFUL`（3 tests 全過）。
- [ ] Commit：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-namezh && \
  git add app/src/main/java/com/hamanpaul/healthintegrator/training/library/ExerciseLibrary.kt \
          app/src/test/java/com/hamanpaul/healthintegrator/training/library/ExerciseLibraryTest.kt && \
  git commit -m "fix(training): exercise library version gate shouldReseed (pure logic, TDD)"
  ```

---

### Task 5: 版本持久化 + upsert re-seed 接線 + instrumented 測試

已裝機的裝置 `exercises` 表非空，`seedIfEmpty()` 永遠 no-op、吃不到新譯名。本 task 接上版本機制：啟動時 `stored < VERSION` → `upsertAll()`（`INSERT OR REPLACE` 全量 873 筆）→ prefs 升版。`workout_sets` 只以 `exerciseId`（String）參照動作、`workout_sets` 的 FK 只指向 `workouts`/`workout_exercises`（見 `WorkoutSetEntity.kt:10-13`），`exercises` 表沒有被任何 FK 參照，REPLACE（delete+insert）安全。

**Files:**
- Modify: `<WT>/app/src/main/java/com/hamanpaul/healthintegrator/settings/TrainingPrefs.kt`（行 4-7 imports、行 19-22 keys、行 50 後新增兩個方法；原檔 51 行）
- Modify: `<WT>/app/src/main/java/com/hamanpaul/healthintegrator/data/db/ExerciseDao.kt`（行 3-5 imports、行 9 後新增 upsertAll；原檔 31 行）
- Modify: `<WT>/app/src/main/java/com/hamanpaul/healthintegrator/data/ExerciseSeeder.kt`（全檔覆寫，原檔 25 行）
- Modify: `<WT>/app/src/main/java/com/hamanpaul/healthintegrator/ui/training/TrainingRoot.kt`（行 23-24 import、行 67-72 LaunchedEffect；原檔約 230 行）
- Test (Create): `<WT>/app/src/androidTest/java/com/hamanpaul/healthintegrator/data/ExerciseReseedTest.kt`
- Test (Modify): `<WT>/app/src/androidTest/java/com/hamanpaul/healthintegrator/settings/TrainingPrefsTest.kt`（行 26 後追加一個測試方法；原檔 27 行）

**Interfaces:**
- Consumes: `ExerciseLibrary.VERSION` / `ExerciseLibrary.shouldReseed(current:, stored:)`（Task 4）；`ExerciseJson.parse`；`DatabaseProvider.get(context)`；既有 `WorkoutDao.insertWorkout(w: WorkoutEntity): Long`、`insertSet(s: WorkoutSetEntity): Long`、`setsFor(id: Long): List<WorkoutSetEntity>`、`ExerciseDao.count(): Int`、`byIds(ids: List<String>): List<ExerciseEntity>`、`insertAll(items: List<ExerciseEntity>)`。
- Produces:
  - `TrainingPrefs.exerciseLibraryVersion(): Int`（suspend，未設定回 0）與 `TrainingPrefs.setExerciseLibraryVersion(v: Int)`（suspend）
  - `ExerciseDao.upsertAll(items: List<ExerciseEntity>)`（`@Insert(onConflict = OnConflictStrategy.REPLACE)`）
  - `ExerciseSeeder.upsertAll()`（讀 assets → 873 entities → dao.upsertAll；`seedIfEmpty()` 保留，`TrainingDaoTest` 仍使用）

- [ ] 修改 `TrainingPrefs.kt`——(1) 行 4 `doublePreferencesKey` import 之後加一行：
  ```kotlin
  import androidx.datastore.preferences.core.intPreferencesKey
  ```
  (2) 行 22 `private val kLocations = stringPreferencesKey("locations")` 之後加一行：
  ```kotlin
  private val kLibraryVersion = intPreferencesKey("exercise_library_version")
  ```
  (3) 行 48-50 的 `setLocations` 方法之後、class 結尾 `}` 之前，加：
  ```kotlin
      /** 已 seed 進 Room 的動作庫版本；未設定回 0（首次安裝或升級自無此機制的舊版）。 */
      suspend fun exerciseLibraryVersion(): Int =
          context.trainingPrefs.data.first()[kLibraryVersion] ?: 0

      suspend fun setExerciseLibraryVersion(v: Int) {
          context.trainingPrefs.edit { it[kLibraryVersion] = v }
      }
  ```
- [ ] 修改 `ExerciseDao.kt`——(1) 行 4 `import androidx.room.Insert` 之後加一行：
  ```kotlin
  import androidx.room.OnConflictStrategy
  ```
  (2) 行 9 `@Insert fun insertAll(items: List<ExerciseEntity>)` 之後加：
  ```kotlin
      /** 全量 upsert（INSERT OR REPLACE）：動作庫版本升級 re-seed 用。exercises 未被任何 FK 參照，REPLACE 安全。 */
      @Insert(onConflict = OnConflictStrategy.REPLACE)
      fun upsertAll(items: List<ExerciseEntity>)
  ```
- [ ] 用以下完整內容**整檔覆寫** `ExerciseSeeder.kt`：
  ```kotlin
  package com.hamanpaul.healthintegrator.data

  import android.content.Context
  import com.hamanpaul.healthintegrator.data.db.ExerciseDao
  import com.hamanpaul.healthintegrator.data.db.ExerciseEntity
  import com.hamanpaul.healthintegrator.training.data.ExerciseJson

  class ExerciseSeeder(private val context: Context, private val dao: ExerciseDao) {
      /** 若動作表為空，讀 assets/exercises.json seed 一次。 */
      fun seedIfEmpty() {
          if (dao.count() > 0) return
          dao.insertAll(loadEntities())
      }

      /** 全量 upsert（INSERT OR REPLACE）：library version 升版時刷新既有裝置的 nameZh 等欄位。
       *  workout_sets 以 exerciseId 字串參照、無 FK 指向 exercises，upsert 不影響既有訓練記錄。 */
      fun upsertAll() {
          dao.upsertAll(loadEntities())
      }

      private fun loadEntities(): List<ExerciseEntity> {
          val text = context.assets.open("exercises.json").bufferedReader().use { it.readText() }
          return ExerciseJson.parse(text).map {
              ExerciseEntity(
                  id = it.id, name = it.name, nameZh = it.nameZh, family = it.family,
                  category = it.category,
                  primaryMuscles = it.primaryMuscles, secondaryMuscles = it.secondaryMuscles,
                  equipment = it.equipment, mechanic = it.mechanic, level = it.level,
                  force = it.force, instructions = it.instructions,
              )
          }
      }
  }
  ```
- [ ] 修改 `TrainingRoot.kt`——(1) 行 23 `import com.hamanpaul.healthintegrator.settings.TrainingPrefs` 之後加一行：
  ```kotlin
  import com.hamanpaul.healthintegrator.training.library.ExerciseLibrary
  ```
  (2) 把行 67-72 的整段：
  ```kotlin
      LaunchedEffect(Unit) {
          withContext(Dispatchers.IO) {
              ExerciseSeeder(context, DatabaseProvider.get(context).exerciseDao()).seedIfEmpty()
          }
          unit = prefs.weightUnit()
      }
  ```
  換成：
  ```kotlin
      LaunchedEffect(Unit) {
          val stored = prefs.exerciseLibraryVersion()
          val reseed = ExerciseLibrary.shouldReseed(current = ExerciseLibrary.VERSION, stored = stored)
          withContext(Dispatchers.IO) {
              val seeder = ExerciseSeeder(context, DatabaseProvider.get(context).exerciseDao())
              if (reseed) seeder.upsertAll() else seeder.seedIfEmpty()
          }
          if (reseed) prefs.setExerciseLibraryVersion(ExerciseLibrary.VERSION)
          unit = prefs.weightUnit()
      }
  ```
  （fresh install：stored=0 → upsertAll 即完成首次 seed；已裝機：stored=0 或 1 → upsertAll 刷新譯名；之後每次啟動 stored=2 → else 分支 no-op 的 seedIfEmpty，行為與現狀相同。）
- [ ] 寫入完整 instrumented 測試檔 `app/src/androidTest/java/com/hamanpaul/healthintegrator/data/ExerciseReseedTest.kt`（不需跑模擬器，之後以 `:app:assembleDebugAndroidTest` 驗編譯）：
  ```kotlin
  package com.hamanpaul.healthintegrator.data

  import android.content.Context
  import androidx.room.Room
  import androidx.test.core.app.ApplicationProvider
  import androidx.test.ext.junit.runners.AndroidJUnit4
  import com.hamanpaul.healthintegrator.data.db.AppDatabase
  import com.hamanpaul.healthintegrator.data.db.ExerciseEntity
  import com.hamanpaul.healthintegrator.data.db.WorkoutEntity
  import com.hamanpaul.healthintegrator.data.db.WorkoutSetEntity
  import org.junit.After
  import org.junit.Assert.assertEquals
  import org.junit.Before
  import org.junit.Test
  import org.junit.runner.RunWith

  /** Library version 升版 re-seed（upsert）：舊 nameZh 被刷新、873 全量、既有訓練記錄不受影響。 */
  @RunWith(AndroidJUnit4::class)
  class ExerciseReseedTest {
      private lateinit var db: AppDatabase
      private val ctx: Context get() = ApplicationProvider.getApplicationContext()

      @Before fun setup() {
          db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java)
              .allowMainThreadQueries().build()
      }

      @After fun close() = db.close()

      @Test fun upsert_refreshes_stale_nameZh_and_reaches_full_count() {
          val dao = db.exerciseDao()
          dao.insertAll(listOf(ExerciseEntity(
              id = "Barbell_Squat", name = "Barbell Squat", nameZh = "舊譯名", family = "腿",
              category = "strength", primaryMuscles = listOf("quadriceps"),
              secondaryMuscles = emptyList(), equipment = "barbell", mechanic = null,
              level = null, force = null, instructions = emptyList(),
          )))
          ExerciseSeeder(ctx, dao).upsertAll()
          assertEquals(873, dao.count())
          assertEquals("槓鈴-深蹲", dao.byIds(listOf("Barbell_Squat")).single().nameZh)
      }

      @Test fun upsert_keeps_existing_workout_sets_and_is_idempotent() {
          val dao = db.exerciseDao()
          val wDao = db.workoutDao()
          val wid = wDao.insertWorkout(WorkoutEntity(startedAt = 1000, finishedAt = null, note = null))
          wDao.insertSet(WorkoutSetEntity(
              workoutId = wid, exerciseId = "Barbell_Squat", setIndex = 1,
              weightKg = 100.0, reps = 5, restSeconds = 90, completedAt = 1100,
          ))
          ExerciseSeeder(ctx, dao).upsertAll()
          ExerciseSeeder(ctx, dao).upsertAll() // 重複 upsert 冪等
          assertEquals(873, dao.count())
          val sets = wDao.setsFor(wid)
          assertEquals(1, sets.size)
          assertEquals("Barbell_Squat", sets[0].exerciseId)
          assertEquals(100.0, sets[0].weightKg, 0.0)
      }
  }
  ```
- [ ] 修改 `TrainingPrefsTest.kt`——行 26（`locations_default_then_add` 方法結尾 `}`）之後、class 結尾 `}` 之前，追加：
  ```kotlin
      @Test fun exercise_library_version_round_trip() = runBlocking {
          prefs.setExerciseLibraryVersion(2)
          assertEquals(2, prefs.exerciseLibraryVersion())
      }
  ```
  （不 assert 預設 0：instrumented datastore 檔案在裝置上跨測試持久，只驗 round-trip。）
- [ ] 驗證編譯（main + androidTest 都要過）：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-namezh && \
  source ~/android-dev/env.sh && \
  ./gradlew :app:assembleDebug :app:assembleDebugAndroidTest
  ```
  預期：`BUILD SUCCESSFUL`。（instrumented 測試本身由 orchestrator 於 review 時在模擬器跑。）
- [ ] Commit：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-namezh && \
  git add app/src/main/java/com/hamanpaul/healthintegrator/settings/TrainingPrefs.kt \
          app/src/main/java/com/hamanpaul/healthintegrator/data/db/ExerciseDao.kt \
          app/src/main/java/com/hamanpaul/healthintegrator/data/ExerciseSeeder.kt \
          app/src/main/java/com/hamanpaul/healthintegrator/ui/training/TrainingRoot.kt \
          app/src/androidTest/java/com/hamanpaul/healthintegrator/data/ExerciseReseedTest.kt \
          app/src/androidTest/java/com/hamanpaul/healthintegrator/settings/TrainingPrefsTest.kt && \
  git commit -m "fix(training): version-gated exercise library re-seed (upsert) so installed devices get corrected names"
  ```

---

### Task 6: 全量回歸驗證

**Files:**
- 無新增/修改；純驗證。

**Interfaces:**
- Consumes: Task 2-5 的所有產出。

- [ ] 全量回歸（unit + main APK + androidTest 編譯）：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-namezh && \
  source ~/android-dev/env.sh && \
  ./gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest
  ```
  預期：`BUILD SUCCESSFUL`，無任何 FAILED test。新增測試合計：JVM `ExerciseNameZhTest` 3 + `ExerciseLibraryTest` 3；instrumented（僅編譯）`ExerciseReseedTest` 2 + `TrainingPrefsTest` 追加 1。
- [ ] 確認工作樹乾淨、commit 歷史符合預期（4 個 commit：plan、翻譯修復、版本純邏輯、re-seed 接線）：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-namezh && git status --short && git log --oneline origin/main..HEAD
  ```
  預期：`git status --short` 無輸出；log 顯示 4 個 commit。

---

### Task 7: 收尾與 PR

**Files:**
- Modify: `<WT>/CHANGELOG.md`（`## [Unreleased]` 的 `### Fixed` 小節，行 49 `### Fixed` 標題正下方插入一條）

**Interfaces:**
- Consumes: 全部前置 task 的 commit。
- Produces: PR `feature/exercise-namezh-completion` → `main`，開完即停手。

- [ ] 在 `CHANGELOG.md` 的 `### Fixed` 標題（行 49，內容恰為 `### Fixed`）正下方（既有「重訓 UI P4.3 UX 小修…」條目之前）插入以下**一整條** entry（單一列表項、`-` 從行首開始無縮排、勿拆成多條）：

```markdown
- 動作庫 nameZh 補翻完成（issue #16）：`tools/build_exercise_library.py` 的 translate() 重寫為 token/片語級組合翻譯（器材字吞掉避免與前綴重複、修飾詞集中 `(…)` 後綴、片語→單字 glossary 由長到短貪婪比對、填充字丟棄、未命中 token 不再整串照抄英文），glossary 自 42 條擴充至約 400 條、OVERRIDE 精修 25→97 筆；重生 `app/src/main/assets/exercises.json`，873 筆 nameZh 全中文化（僅允許 EZ/TRX/BOSU/RDL/JM 白名單縮寫殘留，共 14 筆），修復原先 130 筆全英照抄 + 319 筆半翻中英混雜。工具加 fail-on-untranslated 硬閘（殘留非白名單英文 token 即 exit 1 並列出清單）；新增 JVM `ExerciseNameZhTest` 直接驗 assets 產物防回歸。已安裝裝置更新：新增動作庫版本機制（`ExerciseLibrary.VERSION = 2` + `TrainingPrefs.exerciseLibraryVersion`，`shouldReseed` 純邏輯可單測），版本落後時 `ExerciseSeeder.upsertAll()`（Room `INSERT OR REPLACE`）全量刷新 873 筆並升版 prefs；`workout_sets` 以 exerciseId 字串參照、`exercises` 表無被 FK 參照，既有訓練記錄不受影響（`ExerciseReseedTest` instrumented 驗證）。無 DB schema/版本變更。
```
- [ ] Commit CHANGELOG：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-namezh && \
  git add CHANGELOG.md && \
  git commit -m "docs(changelog): record issue #16 nameZh completion + library re-seed under Unreleased Fixed"
  ```
- [ ] 跑 policy check（必須無任何 failure）：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-namezh && python3 -m policy_check --repo .
  ```
  預期：輸出 fail 數為 0（不得含任何 FAIL 項）。若有 failure，逐項修復後重跑，不得用未列於白名單的 exemption label。
- [ ] Push 分支：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-namezh && \
  git push -u origin feature/exercise-namezh-completion
  ```
- [ ] 開 PR（title 走 conventional commit 格式；body 含 template 七個 checkbox 全勾 + 理由 + `Closes #16`）：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-exercise-namezh && \
  gh pr create \
    --title "fix(training): complete zh-tw exercise names (449 untranslated/partial) + library re-seed" \
    --body "$(cat <<'EOF'
## Summary
- [x] Describe the user-facing or operational change.
  - 動作庫 873 筆 nameZh 全中文化：修復 130 筆全英照抄 + 319 筆半翻中英混雜（issue #16「有些動作還是英文，看不懂」）。`tools/build_exercise_library.py` translate() 重寫為 token/片語級組合翻譯（glossary 42→約 400 條、OVERRIDE 25→97 筆），殘留英文僅限白名單縮寫 EZ/TRX/BOSU/RDL/JM（14 筆）。
  - 已安裝裝置透過動作庫版本機制（`ExerciseLibrary.VERSION=2` + prefs）自動 re-seed：`ExerciseSeeder.upsertAll()` 以 Room `INSERT OR REPLACE` 全量刷新；`workout_sets` 以 exerciseId 字串參照、`exercises` 無被 FK 參照，既有訓練記錄不受影響。
- [x] Note any deployment or rollback considerations.
  - 無 DB schema/版本變更、無 migration。rollback 直接 revert：prefs 內 `exerciseLibraryVersion` 高於舊 APK 的 VERSION 時 `shouldReseed` 為 false、不觸發 re-seed，安全。

## Verification
- [x] Build / tests pass (`./gradlew test` once the app scaffold lands; pre-scaffold PRs may be docs-only).
  - `:app:testDebugUnitTest`（含新增 `ExerciseNameZhTest` 3 案直驗 assets、`ExerciseLibraryTest` 3 案）、`:app:assembleDebug`、`:app:assembleDebugAndroidTest`（新增 `ExerciseReseedTest` 2 案 + `TrainingPrefsTest` 追加 1 案，已編譯，模擬器執行留 review）全綠；`python3 tools/build_exercise_library.py` fail-on-untranslated 硬閘通過（0 殘留）。
- [x] Policy check passed via the pinned `paulsha-conventions` policy engine (`python3 -m policy_check --repo .`).
  - 本機執行 fail: 0。

## Policy checklist
- [x] `CHANGELOG.md [Unreleased]` has a matching entry, or this PR has `skip-changelog` with a reason.
  - `### Fixed` 新增 issue #16 補翻 + re-seed 完整條目。
- [x] `VERSION` matches the release intent.
  - 未更動 `VERSION`（非 release PR，維持 latest tag）。
- [x] Required agent convention files are present and aligned.
  - 未修改任何 agent convention 檔與政策段。

Closes #16

🤖 Generated with GitHub Copilot CLI
EOF
)"
  ```
- [ ] **停手**：不 merge、不 self-approve、不動 main。回報 PR URL 給 orchestrator（review、模擬器 instrumented 執行與 merge 由 orchestrator 負責）。
