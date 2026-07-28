<!-- managed-by: hamanpaul/paulsha-conventions@v1.0.15 -->
<!-- 若修改此檔，同步更新 CLAUDE.md / AGENTS.md / GEMINI.md / .github/copilot-instructions.md 四份 -->
policy_version: 1.0.15

# Agent Policy Checklist

本 repo 受 hamanpaul project policy v1.0.15 管轄。
所有 agent 進入 session 時，必須依下列 checklist 行動。

## 本 repo 的 profile
- policy_profile: `stage-driven` （見 `.project-policy.yml`）
- policy_version: `1.0.15`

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
- 測試 APK 嚴禁建立 GitHub Releases；必須放至 `test-apks` 分支（命名為 `health-integrator-debug-YYYY-MM-DD.apk`）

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

<!-- 以下為 health-integrator 專案進度追蹤；非 paulsha-conventions 政策內容（政策 checklist 見上、含 policy_version）。 -->

# 專案追蹤 (Project Tracker)

> 更新：2026-07-07。Android-first 健康整合 App，`health-tracker` 生態延伸。

## 發想

1. Google Health Connect 體重/體脂 → openclaw 的 canonical health notes。
2. 復刻 MOHOT 重訓記錄核心（動作記錄、組數、休息計時、長期訓練量趨勢），加體重體脂自動校正（from Health Connect），重訓重量/組數對齊 Garmin Connect。

→ 做成**單一 Android App**，拆 3 個里程碑（M1/M2/M3），各走一輪 brainstorm → spec → openspec → plan → TDD → review → merge → archive。

## 架構

- **App**：Android（Kotlin + Jetpack Compose），clean-core / adapter 分層。純 logic（payload / 計算 / 映射）獨立可 JVM 單元測試；Android 轉接層（Room / Health Connect / SMB / WorkManager / Compose）compile + instrumented / 真機驗。
- **producer / consumer 分工**：App = **producer**，把結構化 JSON 經 **SMB drop** 寫到 NAS `/volume4`；**consumer** = `homeclaw-builder` 的 NAS service（跑在 OpenClaw container）讀 drop → 寫 canonical notes / 推 Garmin。現有 `garmin-sync-twice-daily`（GarminDB）把 Garmin 讀回 notes，形成閉環。
- **傳輸**：SMB（SMBJ，atomic `tmp→rename`，通用 `SmbFileDropper`；憑證留 app 設定 / NAS，不入 repo）。
- **跨 repo**：app 在 `health-integrator`；NAS consumer / Garmin 推送在 `homeclaw-builder`（需 NAS Garmin 憑證）。

## 開發環境（WSL，工具鏈不在 repo）

- 一次性裝在 `~/android-dev`：JDK 17（apt）、Android SDK（android-34 + 36 / build-tools / platform-tools）、Gradle 8.11.1、emulator AVD `test34`（KVM 加速）、本地 Samba `[test]` share（SMB 整合測試用）。
- 用法：`source ~/android-dev/env.sh` 後 `./gradlew :app:assembleDebug` / `:app:testDebugUnitTest` / `:app:connectedDebugAndroidTest`（模擬器）。
- 版本基線：AGP 8.9.1 / Kotlin 2.0.20 / compileSdk 36（health-connect 當前版要求）。
- 詳見 memory `health-integrator-android-build-env`。APK 安裝/測試流程：`~/notes/gym-app-install.md`。

## 里程碑進度

| 里程碑 | 狀態 | 內容 | 驗證 | PR |
|---|---|---|---|---|
| **M1** 體脂 sync | ✅ merged + archived | producer：HC 體重/體脂 → `health-bodycomp/v1` → SMB；每日 21:30 WorkManager + 去重 | 單元 + 真實 Samba SMB 整合 + 模擬器 WorkManager；e2e 抓到並修 SMB `ACCESS_DENIED` rename bug | #1, archive #3 |
| **M2** 重訓核心 | ✅ merged + archived | free-exercise-db 873 動作庫（離線 seed Room）、session 組數記錄、kg↔lb、tonnage / Epley est-1RM / PR、休息（手動 + 自動倒數選項預設關） | 純核心 TDD（Epley reps==1 bug 由紅燈抓到）+ 模擬器 Room instrumented | #2, archive #3 |
| **M3** Garmin 校正（producer） | ✅ merged + archived | producer：workout 結束自動匯出 `garmin-strength/v1` → SMB；抽出通用 `SmbFileDropper` | 純 payload/映射 TDD + Samba 回歸 | #4, archive #5 |
| **training-core v3** MoHot 重設計（P1–P4） | ✅ merged + archived | P1：三層 `Workout→WorkoutExercise(Action)→WorkoutSet` Room 模型 + `createWorkout`/`addAction`/`addSetToAction`（Room v2→v3）。P2：月曆首頁（Sunday-first 月格 + 彩色 workout 標記 + 月導覽）＋ `DayView`＋`CreateWorkout`（6 色 + subject + `scheduledDate`）。P3：6 段 RPE（MoHot）、`MovementPattern` 分類、multi-add picker（`+N`）、`EditValue` 步進器、`SessionDetail` 重接 Action 卡（統計列 動作數＋訓練量KG；KCAL + stopwatch 移除）。P4 polish：`@Transaction+MAX+1` 原子 index 指派、`@Relation` 取代 N+1 查詢、`Calories`/`RestCountdown`/`SessionNaming`/auto-countdown 設定全清、UX 小修（展開持久化、null-rest、重量格式、date title）。DB 無 schema 版本變更（P4）。 | P1 NewSetDefaultsTest+WorkoutExerciseDaoTest+TrainingRepositoryActionTest（JVM+instrumented）；P2 CalendarMonthTest+CalendarMappingTest+CreateWorkoutFieldsTest；P3 FatigueRpeTest+MovementPatternTest+UpdateSetTest；P4 全回歸（`assembleDebug` 綠） | #10 (P1), #11 (P2), #12 (P3), #13 (P4 + archive) |
| **實機回饋 wave**（2026-07-07） | ✅ merged（v0.0.1） | #14 空卡首組三層 carry fallback（同 workout 同動作前卡 → 跨 workout 歷史（排除當前）→ 固定預設，`repo.draftForNextSet`）。#16 nameZh 全翻：glossary 42→~400 條 token 級組合翻譯 + OVERRIDE 199 筆（449 補翻 + 768 筆全審 104 修正）、fail-on-untranslated 硬閘、`ExerciseLibrary.VERSION` re-seed upsert 機制。#15 picker「歷史」瀏覽維度（`setsFromFinishedWorkouts` + `ExerciseUsageAgg`）＋已加動作 +N seed（seed/local 分離防覆寫）。#17 動作示範圖：873 張 256px WebP 縮圖打包（~5.9MB）+ Coil、全圖 dialog 線上載入為 opt-in 設定（預設關、URL 釘 dataset commit）。#8 CI gates：policy check（engine 釘 v1.0.8）+ android unit-tests + changelog-guard。 | 每 PR codex 對抗式審查（4 findings 全修：R-09 不驗 diff→changelog-guard、歷史含當前 workout→排除+regression test、譯名語序錯亂→104 筆修正+spot-check pin、+N seed 覆寫 race→seed/local 分離；#23 隱私 finding→opt-in+SHA 釘選）；JVM + 模擬器 instrumented + CI 全綠 | #19 (#8), #22 (#14), #21 (#16), #24 (#15), #23 (#17) |

- 累計測試：**28 JVM unit + 5 模擬器 instrumented**（M1–M3 core）+ training-core v3 P1–P3 追加 + 2026-07-07 wave 追加（NewSetDefaults fallback / ExerciseNameZh / ExerciseUsageAgg / ExerciseImages JVM；DraftForNextSet / ExerciseReseed / SetsFromFinishedWorkouts instrumented）；`assembleDebug` 全綠，CI（unit-tests + policy + changelog-guard）於每 PR 把關。
- spec baseline：`openspec/specs/{bodycomp-sync, training-core, garmin-strength-export}/`。
- active openspec change：無（最新三件 `set-carry-fallback`/`picker-history-badge`/`exercise-demo-images` 已隨各 PR archive）。
- release：**v0.0.1**（2026-07-07，first release；stage-driven PATCH，對應實機回饋 wave 落地）。

## 未完成 / 待完成 / Gating

- ⛔ **NAS consumers 未做**（`homeclaw-builder`，跑 NAS）：
  - `health-bodycomp-ingest`：讀 `health-bodycomp/v1` drop → 寫 canonical notes。**← M1 端到端 gating。**
  - `garmin-corrector`：讀 `garmin-strength/v1` drop → 配對 Garmin 既有 strength activity 改 set；HC 體脂 → `add_body_composition`。**← M3 端到端 gating。**
- ⛔ **Garmin feasibility spike**（gating `garmin-corrector` 的重訓校正）：確認 `python-garminconnect` edit-exercise-sets 方法/參數 + 對**真實 Garmin 帳號**實測。未過則 garmin-corrector 先只做體脂推送。
- ⛔ **動作映射表**（M3，free-exercise-db → Garmin `exercise_category`/`exercise_name`）：spike 後依 Garmin 實際名稱定案；必備清單見 `docs/superpowers/specs/2026-06-15-m3-garmin-correction-design.md` §6。
- ⏳ **真機 device e2e**（需手機）：M1 Health Connect 讀取 + 權限同意 UX、M1/M3 的 SMB drop 是否正確落 NAS inbox。重訓 UI 實機使用已開始；2026-07-07 wave 修正待實機回驗（APK 見 `test-apks`）。
- ✅ **實機回饋 issues 已全數修復關閉**（2026-07-07，PR #19–#24 + v0.0.1）：#14 carry fallback、#15 picker 歷史+badge、#16 nameZh 全翻、#17 示範圖、#8 CI gates。追蹤中 follow-up：#20（android-ci 加 instrumented emulator job）。修正後 APK 已上 `test-apks` 分支待實機驗證。
- 🔗 **依賴**：consumer 需複用 `health-tracker` 的 `note_writer`/`report_builder`，那個 `port-health-tracker-skill` 是 `homeclaw-builder` 的進行中工作。
- 📌 **deferred（刻意不做）**：in-app 體脂顯示（M3 選了「推 Garmin」而非 app 內顯示）；lb 以外單位；雲端同步。

## 契約 / drop schemas

- `health-bodycomp/v1` → SMB `\\PaulPrivate\1T-CLAW\clawed\inbox\health-bodycomp\`（M1 producer）。
- `garmin-strength/v1` → `…\inbox\garmin-strength\`（M3 producer）；`WorkoutSetEntity`（M2 Room）即其資料來源。
- SMB：host `192.168.10.10`（`PaulPrivate`）/ share `1T-CLAW` / `clawed/inbox/…`。

## 文件索引

- 設計 spec：`docs/superpowers/specs/`（M1/M2/M3）。
- 實作 plan：`docs/superpowers/plans/`。
- spec baseline（已 archive）：`openspec/specs/`；封存 change：`openspec/changes/archive/`。
