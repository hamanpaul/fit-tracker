# 設計：health-integrator 重訓 UX 重做（training-core v2，MOHOT 忠實復刻）

- 日期：2026-06-16
- 狀態：Design（待 implementation plan）
- 專案：`health-integrator`（Android-first）
- 能力：`training-core`（M2 已 merge；本案為其 v2 重做）
- 觸發：真機試用 APK 後的回饋（動作庫空白、動作全英文、介面不像 MOHOT、HC 授權無反應）

## 1. 背景與問題

M2 重訓核心已可離線運作（free-exercise-db 873 動作、session 組數、kg↔lb、tonnage / est-1RM / PR、休息倒數、結束自動匯出 `garmin-strength/v1`）。但真機試用暴露四個問題：

1. **動作庫空白**：動作庫是「搜尋框」，初始清單空（seed 與 search 有 race，空查詢未必回全部）。
2. **動作全英文**：free-exercise-db 是英文，使用者要 zh-tw。
3. **介面不像 MOHOT**：現況是 3 個底部分頁（動作庫/訓練/趨勢）+ 直排輸入框；MOHOT 是「session → 動作卡 → set 表格」的資訊架構，本質不同。
4. **Health Connect 授權無反應**：屬 M1 體脂同步路徑的獨立 bug。

本設計處理 1–3（重訓 UX 重做）。**#4 為獨立 debugging 案**，不在本 spec 範圍（需使用者裝置資訊：Android 版本、是否裝 HC app）。

## 2. 目標 / 非目標

**目標**
- 動作庫保留 free-exercise-db 全部 873 動作，全部翻成 zh-tw，並歸入 7 大系（部位）。
- 重訓畫面忠實復刻 MOHOT 核心：session 明細（統計列 + 動作卡 + 可展開 set 表格 + 每組疲勞度）、按系分組的動作 picker、參數回顧（單一動作歷史）、趨勢。
- session 命名用「選的最快」：`{地點}-{部位}-{日期}`，地點清單可增改刪。
- 每組記疲勞度（MOHOT 五級，對應 RIR）。
- 總消耗量 KCAL 由手填摘要（體重 + MET）算出。

**非目標（本案不做）**
- HC 授權 bug（#4）— 另案。
- MOHOT 的教練/學員、行事曆、課程範本、留言板、相片、評估等平台功能。
- 動作示範圖（沿用既有 deferred）。
- 雲端同步。

## 3. 動作庫：保留 873 + 全中譯 + 歸 7 系

- **不丟** free-exercise-db。重新產出 `app/src/main/assets/exercises.json`：每筆**保留既有 `id`**（穩定 slug，亦即 `garmin-strength/v1` 的 `exercise_id` 與未來 Garmin 映射表 key），新增 `nameZh`、`family`。
- **7 大系**（部位）：`腿`、`胸`、`背`、`肩`、`臂`、`核心`、`其他`。
- **歸系規則**（依 `primaryMuscles`，純函式可測；多肌群取第一個命中的系）：
  - 腿：quadriceps, hamstrings, glutes, calves, abductors, adductors
  - 胸：chest
  - 背：lats, middle back, lower back, traps, neck
  - 肩：shoulders
  - 臂：biceps, triceps, forearms
  - 核心：abdominals
  - 其他：以上皆未命中 → fallback（奧林匹克/有氧/全身等）
- **中譯策略**：全部 873 翻 zh-tw。使用者常做的（M3 §6 ~33 動作）手工精修成 `器材-動作(變體)` 命名 + 英文動作型態副標（如 *Deadlift*/*Row*/*Chest Press*）；長尾盡力翻，英文原名保留於副標供辨識。
- 產出的中譯庫 commit 進 repo（generated asset，由既有 free-exercise-db 來源 + 歸系規則 + 中譯對照產生）。

## 4. 資料模型

- **`Fatigue`（新 enum，疲勞度）**：有序，中文標籤照 MOHOT，各帶 RIR：
  - `WARMUP` 暖身 (rir 4)、`NORMAL` 普通 (rir 3)、`RESERVE` 保留次數 (rir 2)、`TIRED` 疲累 (rir 1)、`SPENT` 嫑嫑 (rir 0)
- **`WorkoutSet`**：加 `fatigue: Fatigue?`（per-set，可空）。
- **`Exercise` / `ExerciseEntity` / `ExerciseJson`**：加 `nameZh: String`、`family: String`（保留既有欄位）。
- **`Workout`**：加 `name: String`（由命名規則組成，可手改）。
- **Room**：schema 變動 → 版本 bump。pre-release、`exportSchema=false`，採 destructive migration（`fallbackToDestructiveMigration`）。
- **地點清單**：可增改刪，存 DataStore（JSON list）。種子預設：`稻妻`、`新竹家`、`基隆家`、`基隆公設`、`健身房`。
- **手填摘要**：存 DataStore — 體重(kg)、MET（預設 5.0）。

## 5. 命名規則

`{地點}-{部位}-{日期}`，全用選的：
- **地點**：單選 chip，含「+ 新增地點」（CRUD：增/改/刪，未來可擴充）。
- **部位**：多選 chip，從 7 系選（可雙系如 `肩臂`、三系如 `腿胸背`）；以系順序串接。
- **日期**：自動帶當天（`YYYY-MM-DD`）。
- 組成範例：`稻妻-腿胸背-2026-06-16`。組好後仍可手動覆寫 `name`。

## 6. KCAL（總消耗量）

- 公式：`KCAL = MET × 體重kg × 時長小時`，時長由 `startedAt`/`finishedAt` 求得。
- 體重、MET 來自手填摘要頁；體重日後可由 Health Connect 撈（#4 修好後），現以手填為主。
- 純函式可測。

## 7. UI（取代現有 TrainingUi 結構）

- **首頁（session 列表）**：過去 workout（名稱 + 日期 + 摘要），`+` 開新 session。
- **開新 session**：選地點 → 選部位（多選）→ 日期自動 → 自動組 `name`（可改）→ 進 session 明細。
- **session 明細（核心畫面）**：
  - 標題列：session `name`。
  - 統計列：`總動作數 / 總訓練量KG / 總消耗量KCAL`。
  - 動作卡（每動作一張）：`nameZh` + 橘色英文副標 + 摘要 `N sets/ X~Y kg/ A~B reps/ r W~V sec`，可展開。
  - 展開 = set 表格 `reps | kg | 休息 | 疲勞度`；`+` 加組（帶上一組值為預設）；疲勞度用 5 顆 chip。
  - 浮動橘 `+`：開動作 picker（加動作到本 session）。
  - 每卡 `參數回顧` 連結 → 該動作歷史。
  - **結束**：自動匯出 `garmin-strength/v1`（契約不變）。
- **動作 picker**：按 7 系分組（可展開）+ 頂部搜尋框；點選加入當前 session。
- **設定 / 手填頁**：體重、MET、地點 CRUD、kg↔lb 切換、自動倒數（預設關）。
- **參數回顧**：單一動作按日期的歷史（sets 摘要範圍）+ PR / est-1RM。
- **趨勢**：tonnage 隨時間。

保留既有已接線功能：kg↔lb、自動倒數（預設關）、tonnage、est-1RM/PR、結束自動匯出。

## 8. 契約（不變）

- `garmin-strength/v1`：不變（`exercise_id` / `set_index` / `weight_kg` / `reps`）。**疲勞度只存本地，不進 payload**。`exercise_id` 沿用既有 slug（中譯不改 id），故下游 garmin-corrector 映射基準不變。
- `health-bodycomp/v1`：不動。

## 9. 工程方式

clean-core / adapter + TDD：

- **純核心（JVM 單元，先紅後綠）**：歸系規則（muscle → 系）、`Fatigue↔RIR`、KCAL 公式、MOHOT 摘要字串（`N sets/ X~Y kg/ A~B reps/ r W~V sec`）、`name` 組成、地點清單 CRUD 邏輯、參數回顧聚合。
- **Adapter（compile / 模擬器 instrumented）**：Room 新 schema + destructive migration、Compose（首頁/明細/卡片/set 表/picker/手填頁）、873 中譯庫產生 + seeder。

流程：spec → openspec-propose（更新 `training-core` 能力）→ writing-plans → TDD/subagent → requesting-code-review → openspec-archive → policy/commit/push/PR。feature 分支、`CHANGELOG.md [Unreleased]` 同步、`python3 -m policy_check --repo .` 通過、PR template checklist 全勾。

## 10. 待解細節（plan 階段定案）

- 873 中譯來源：手工精修清單（常用）+ 長尾翻譯如何產生與校對（generated asset 的產生步驟）。
- 歸系規則對「多 primaryMuscles」的優先序（建議：按 腿→胸→背→肩→臂→核心 順序首個命中；皆無則其他）。
- MET 預設值與是否分系（建議：單一全域預設 5.0，可手填覆寫）。
- session 明細的編輯/檢視模式切換（MOHOT 有「點擊完課/已完課」狀態；本案最小化為進行中可編輯、結束後可看）。
- Room 是否保留資料（pre-release，預設 destructive；若使用者已有真機資料則 plan 再評估匯出/重建）。

## 11. 決策紀錄

| # | 決策 | 選擇 |
|---|---|---|
| 1 | 動作庫 | 保留 873、全翻 zh-tw、歸 7 系（不丟、不只策選） |
| 2 | 7 大系 | 腿 / 胸 / 背 / 肩 / 臂 / 核心 / 其他（命名用 胸/背） |
| 3 | 中譯範圍 | 全部翻 + 常用（§6 ~33）精修 |
| 4 | 疲勞度 | MOHOT 五級（暖身/普通/保留次數/疲累/嫑嫑）對應 RIR 4→0 |
| 5 | 命名 | `{地點}-{部位}-{日期}`，全用選的；地點可增改刪 |
| 6 | KCAL | 手填摘要（體重 + MET）算；體重日後從 HC 撈 |
| 7 | 介面 | 以 MOHOT session 明細為核心全面重做（非修補 3 分頁） |
| 8 | 契約 | `garmin-strength/v1` 不變，疲勞度只存本地 |
| 9 | HC 授權 #4 | 不在本案；另開 debugging |
