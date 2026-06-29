# MoHot 重訓 list 操作邏輯 — 分析與拆解（給 redesign brainstorm）

> 產出日期：2026-06-29。來源：對真實 MoHot `fit.mohot.andriodapp` v1.18.51（模擬器 emulator-5554、真實帳號）逐畫面實機探索的 17 張截圖 + 第一手觀察紀錄（`/tmp/mohot_explore/OBSERVATIONS.md`），經 4 視角 workflow 分析（流程狀態機 / 資料模型 / 互動與計算 / 與我們現有實作落差）並對截圖**逐條對抗式核實**（4 視角共 1 條未獲證據支持已標記）後彙整。
> 本文件僅為分析 + 拆解，不提實作方案。**§6 是給 brainstorm 的待決策清單。** 所有 inference（推論 vs 直接觀察）皆保留標記。

---

## 1. 畫面清單（Screen inventory）

| MoHot 畫面 | Activity | 用途 | 對應我們現有畫面？ |
|---|---|---|---|
| S1 月曆首頁 | `.ui.MainActivity` | 月視圖、每日彩色 chip、`Total Hours`、進入任一天 | **無。** 我們是扁平 session 清單 `HomeScreen.kt`（無月曆、無總計） |
| S2 當日視圖 | `.ui.Curriculum.NewCurriculumByDayActivity` | 單日 agenda、空狀態「press to add」、週列、`+` FAB | **部分。** 最接近 `NewSessionScreen.kt`，但無選日 — 日期寫死 `LocalDate.now()` |
| S3 建立/編輯課表 | `.ui.Curriculum.CurriculumActivity` | 定義 workout：subject/type/datetime/notes/color | **部分。** `NewSessionScreen.kt`（地點+部位 chip + 自動命名）；無 notes/type/color/datetime |
| S4 課表詳情/動作清單 | `.ui.ActionGroup.ActionGroupActivity` | 「重訓 list」核心：統計列、動作卡、組數表、加動作 hub | **有（忠實）。** `SessionDetailScreen.kt` + `ExerciseCard.kt` |
| S5 動作搜尋 | `.ui.ActionGroup.SearchAction.SearchActionActivity` | 依名稱/肌群找加動作；多加 `+N` 計數、停留清單 | **部分。** `ExercisePicker.kt`（名稱搜、單加、去重、返回詳情） |
| S6 逐組編輯 Edit Value | `.ui.ActionGroup.EditActionActivity` | 編輯單組（reps/kg/lb/rest/RPE）radio 選欄 + 共用 −/+；`Save and start stopwatch` | **無。** 我們在 `SetTableRow.kt` 內就地文字輸入 |
| S7 RM 計算器 | `.ui.Calculator.CalculatorActivity` | est-1RM/RM 工具（KG + RM 步進） | **無互動畫面。** Epley 數學在核心（`OneRepMax.kt`）但無計算器 Screen |
| S8 分類瀏覽 | `.ui.ActionGroup.FabAction4Activity` | 動作型態瀏覽（PUSH/PULL/LOWER LIMB/TRUNK + Core/Stabilizers）含示範圖 | **無。** `ExercisePicker.kt` 依 7 部位系分組、純文字 |
| —（S4 內）speed-dial | 非 Activity | FAB↔X；5 入口：Search / Apply Template / Stretches·Aerobics / Multi-Functional / Isolation | **無。** 我們是單純 `＋ 動作` |
| —（S4 內）就地組數表 | 非 Activity | 卡片 chevron 就地展開組數表 + `Apply historical actions` | **有。** `ExerciseCard.kt` 展開 → `reps｜kg｜休息｜疲勞度` |

---

## 2. 端到端流程（End-to-end flow）

### Happy path：空日建立 → 加動作 → 記組
1. **S1 月曆** — 點某**日格** → S2。（左上 `Add Workout` 為推論的另一入口 → S3）
2. **S2 當日視圖** — 空日顯示「No workouts today, press to add」。點橘 **`+` FAB** → S3。（中央文字點擊新增為推論）
3. **S3 建立表單** — 日期自動帶入所點日；填 **Subject**、選填 **Notes**、選 **color**（黃預設）、Type=`Personal` 固定。按 **Create** → S4。
4. **S4 課表詳情** — 空：「No action today yet, press + to add」。統計列 `Actions｜Kg Volume｜KCAL Burned`。點 **`+` FAB** → speed-dial（FAB→X）。
5. **S5 搜尋**（speed-dial → Search）— 打 `squat` → 過濾列（name × equipment）。點 **Add**，按鈕變橘 **`+1`**、**停留清單**（多加；再點 → `+2…` 推論）。按返回 → S4，已出現動作卡。
6. **S4 卡片** — 新動作自動帶**一組：10 reps / 0 kg / 30 s rest / RPE Warm-Up**。點 **chevron** → 組數表就地展開（`reps｜kg｜Rest time｜RPE Scale`），含 `Apply historical actions` 連結 + 方框 `+` 加組。
7. **S6 Edit Value**（點某組 cell）— 5 radio 列（Number of times / kg / lb / Rest Time / RPE）；kg radio 選取；共用一個大 **−/+**。可選 **`Calculator`** → S7。**`Confirm`** 或 **`Save and start the stopwatch`**（存 + 啟動休息倒數）→ 回 S4。統計即時重算（無另存步驟）。
8. **終點：** S4 底欄 **Finish（完課）** 完成 session。（本次刻意不執行；TEST 草稿維持未完成 = `finishedAt = null` 類比。）

### 分支路徑
- **S4 speed-dial → Isolation Training** → **S8 分類瀏覽**（已確認）。Stretches·Aerobics / Multi-Functional → 同 `FabAction4Activity` class、不同分類 payload（推論）。Apply Template → 範本選擇器（推論，未執行）。
- **S6 → S7 Calculator → 返回** → S6。
- **`Apply historical actions`** → 從過往 session 預填組數的選擇器（依標籤推論，目的地未截）。
- **返回導覽：** S4→S2→S1；S3 返回 = 捨棄。

> S5/S6 與 S4 之間**無「存 workout」步驟** — 每次加/改即時持久化、統計列立即重算。唯二就地展開（speed-dial、組數表）皆非 Activity。

---

## 3. 目標資料模型 & 與我們 Room schema 的 delta

### MoHot 三層、我們兩層
`Curriculum(workout) → Action(動作 = name+equipment) → Set` vs 我們 `WorkoutEntity → WorkoutSetEntity`（set 帶 `exerciseId` FK → `ExerciseEntity`）。**中間 `Action` 層在我們 schema 沒有對應 row** — 被折疊成「依 `exerciseId` 分組的 set 列」。這是最大結構分歧。

### 我們現有 schema（baseline）
- `WorkoutEntity(workouts)`：`id`、`startedAt`、`finishedAt?`、`note?`、`name? = null`。
- `WorkoutSetEntity(workout_sets, FK workoutId CASCADE)`：`id`、`workoutId`、`exerciseId`、`setIndex`、`weightKg`、`reps`、`restSeconds?`、`fatigue?(Fatigue enum)`、`completedAt`。
- `ExerciseEntity(exercises)`：`id`、`name`、`nameZh`、`family`、`category?`、`primaryMuscles`/`secondaryMuscles`、`equipment?`、`mechanic`/`level`/`force?`、`instructions`。
- `Fatigue` enum：`WARMUP(暖身,rir4)…SPENT(嫑嫑,0)`。

### Delta — 要補什麼
**Workout(Curriculum) 缺口：** subject（我們是 nullable `name`，PARTIAL）、datetime 拆 date+time（MATCH lossy，我們合成一個 `startedAt`）、notes（MATCH）、finish 狀態（MATCH）、**type(Personal/Student)（MISSING）**、**color label（MISSING）**、**photos（MISSING）**、**comment 與 notes 分離（MISSING/PARTIAL）**、**trainer/owner（MISSING）**、Kg Volume/Actions/Total Hours/**KCAL**（MISSING/可導出；Kg Volume≈我們 tonnage 但 MoHot 含 bodyweight）、Apply Template/Apply historical（MISSING）。

**Action（中間實體）缺口：** name/equipment/muscles（INDIRECT，經 `exerciseId`）、category 動作型態 PUSH/PULL…（PARTIAL/MISMATCH，我們 `category` 是 free-exercise-db 分類）、**示範圖（MISSING，M2 已 defer）**、**workout 內動作排序 actionIndex（MISSING）**、**同動作兩張卡（MISSING 限制，依 `exerciseId` 隱式分組無法表示重複）**。

**Set 缺口：** reps/kg/restTime/setIndex/completedAt（MATCH，setIndex 範圍不同：我們 per-workout、MoHot per-Action 推論）、**lb（PARTIAL，我們只存 kg、UI 轉換）**、RPE band（PARTIAL/MISMATCH，我們 RIR 風 暖身→嫑嫑，MoHot RPE-effort Warm-Up/1–3 Easy，只 Warm-Up 對齊）。

**達成核心 list parity 的最小 schema 變更：** 新增 `WorkoutExercise`/`Action` join row（workoutId, exerciseId, actionIndex, 可選 per-action name/equipment 快照），讓 set 掛在 Action 之下 → 支援動作排序 + 重複動作卡。再加 per-workout `color`（type/photos/comment/owner 僅在採納對應產品決策時加 — 見 §6）。

---

## 4. 要複刻的計算 & 互動規則

### 計算（逆向；常數無法由單一資料點求解）
- **Kg Volume 含 bodyweight 估算。** 觀察：1 組 × 10 reps × **0 kg** Squat → **Kg Volume 130**。純外load tonnage 應為 0。唯一可導出：**13 kg/rep 有效負載**（130/10）。`volume = bodyweight × reps × coeff` 有兩未知（看不到使用者體重）→ **單點無法解**。我們 `Tonnage.kt = Σ(weightKg × reps)` 不含 bodyweight → **非同一指標**，勿 1:1 比較。
- **KCAL=5 且耗時為 0。** MoHot KCAL **非**時間制；我們（`Calories.kt = MET × bodyweightKg × hours`）在無耗時下近 0。單點僅得 `Kg Volume:KCAL = 130:5 = 26:1`，**勿當公式**（可能巧合）。模型不同。
- **est-1RM / RM 計算器**（S7）：僅 2 輸入 `KG=0`/`RM=1` 步進、**無輸出欄可見** → 實際公式（Epley/Brzycki/其他）**不可觀測**。概念對齊我們 `OneRepMax.kt` Epley `1RM=w×(1+reps/30)`（reps==1⇒w，reps≤0⇒0），但「是 Epley」未經證實。
- **SetSummary 字串字字相符。** 我們 `SetSummary.line` → `1 sets/ 0 kg/ 10 reps/r 30 sec` 與 MoHot 卡片摘要完全一致（同欄位序：重量在 reps 前、`/r` 在 rest 前）。強對齊。

### 互動
- **新動作預設組（DEFAULTS）：** 恰一組 **10 reps / 0 kg / 30 s rest / RPE Warm-Up**（兩處直接觀察）。0 kg = 編輯前視為 bodyweight。我們：草稿組起始**空白**；spec 說「carry previous」但 UI 未做。
- **多加 `+N` 計數：** Add 變橘 `+1`、**停留搜尋清單**（再點 +2… 推論）。我們：單加、立即返回詳情、**對同動作去重**。
- **就地 chevron 展開：** 卡片 → 組數表就地（非新 Activity）；露出 `Apply historical actions` + 欄頭 + 列 + 方框 `+` 加組。與我們一致。
- **Edit Value 步進（S6）：** radio 選欄 + 共用一個大 **−/+**；kg radio 選取（是無條件預設或跟隨點擊 cell — 無法證實）。`−/+` 改 radio 選定欄（推論）。
- **kg↔lb 雙列同時顯示**，各含值 + radio（`0 KG`/`0 LB`）；即時連動（推論，0=0 無法證）。我們 `WeightUnit.kt` 係數 2.2046226218、`displayFromKg` 取 0.1 — 對齊。
- **`Save and start the stopwatch`** = 一級、恆可用：存 + 立即啟動休息倒數（數那 30 s Rest Time — 推論）。我們 `RestCountdown.kt = (total−elapsed).coerceAtLeast(0)` 是基元，但受 `autoCountdown` 設定（預設 OFF）控、加組時觸發 — 無明確合併按鈕。
- **`Apply historical actions`：** 從過往 session 預填組（依標籤推論，目的地未截）。我們 參數回顧（`ExerciseHistoryScreen.kt`）唯讀。
- **顏色選擇器：** 6 色票，黃預設帶圓角框（黃/粉/紅/綠/teal/靛）= 月曆 chip 色。
- **RPE 分段（categorical）非 1–10。** 觀察兩標籤：`Warm-Up`（預設）與 `1–3 Easy`。**未解矛盾：** 同一剛建立的組在組數表顯示 `Warm-Up`、在 Edit Value 顯示 `1–3 Easy`。完整 band 階梯未列舉。

---

## 5. 複刻 backlog（epics → tasks）

標籤：**REUSE**（引用現有檔）/ **NEW**；**MUST** / **NICE** / **DEFER**。

**EPIC A — 月曆 & 排程**
- A1 月曆首頁（每日彩色 chip + Total Hours）。NEW · **DEFER**（mohot-redesign §2 非目標列了行事曆）。
- A2 當日視圖 + 空日建立（週列、空狀態、FAB）。NEW · **DEFER**。
- A3 **workout 日期脫鉤 `LocalDate.now()`**（允許補記/選日）。REUSE `NewSessionScreen.kt:41`。NEW(behavior) · **NICE**。

**EPIC B — 建立表單**
- B1 自由文字 Subject + Notes。REUSE `NewSessionScreen.kt`(+`WorkoutEntity.note`)。**NICE**。
- B2 per-workout color label + 儲存。NEW · **NICE**（需 `color` 欄 §3）。
- B3 Type=Personal / 教練-學生。NEW · **DEFER**（平台功能、非目標）。

**EPIC C — 課表詳情/動作清單（核心，多數已對齊）**
- C1 統計列 parity。REUSE `SessionDetailScreen.kt:106-108`。**MUST（已完成）**。
- C2 動作卡 + 就地組數表 + 摘要字串。REUSE `ExerciseCard.kt:25,38-51`、`SetSummary.kt`。**MUST（已完成）**。
- C3 **中間 `Action`/`WorkoutExercise` 實體**（動作排序、同動作重複卡）。NEW · **NICE**（最大結構缺口；真 parity 需要，但目前依 `exerciseId` 分組可用）。
- C4 新組預設 `10/0/30/Warm-Up`（取代空白草稿 / 落實「carry previous」）。REUSE `SessionDetailScreen.kt:175-181`。NEW behavior · **MUST**（明確未滿足的 spec）。
- C5 speed-dial FAB（含分類入口）。REUSE `＋ 動作`。NEW · **NICE/DEFER**（依 EPIC F）。
- C6 底欄 Comment / More / Add photo。NEW · **DEFER**（非目標）。

**EPIC D — 組數輸入 & 工具**
- D1 專屬 `Edit Value` 步進畫面（radio 列 + 共用 −/+、kg & lb）。REUSE `SetTableRow.kt`、`WeightUnit.kt`。NEW · **NICE**。
- D2 `Save and start the stopwatch` 為明確、恆可用動作。REUSE `RestCountdown.kt`、`SessionDetailScreen.kt:150-153`。NEW · **NICE**（與我們預設 OFF 的決策衝突 — 見 §6）。
- D3 互動 RM 計算器畫面（KG×RM）。REUSE `OneRepMax.kt`（Epley 核心）；在 `TrainingRoot.kt` 加 `Calculator` Screen。NEW · **NICE**。
- D4 RPE band 量表（決定 vs RIR）。REUSE `Fatigue.kt`、`FatigueChips.kt`。NEW/決策 · **NICE**（見 §6）。

**EPIC E — 動作探索**
- E1 多加 + `+N` 計數、停留清單 + 允許重複加。REUSE `ExercisePicker.kt`、`TrainingRoot.kt:148-151`（移除去重/自動返回）。NEW behavior · **NICE**。
- E2 `Apply historical actions` 從歷史預填。REUSE `ExerciseHistoryScreen.kt` + DAO `historyFor(exId)`（目前唯讀）。NEW · **NICE**。
- E3 動作型態分類瀏覽（PUSH/PULL/LOWER LIMB/TRUNK + Core/Stabilizers）。REUSE `FamilyClassifier`/`ExercisePicker.kt:47`。NEW · **DEFER**（未 spec 的分類）。
- E4 示範圖/分類插圖。NEW · **DEFER**（兩份文件明確 defer）。

**EPIC F — 範本 / 平台**
- F1 `Apply Template`（存/套用 workout 範本）。NEW · **DEFER**（非目標 課程範本）。
- F2 教練平台殼（Me/Students、trainer、獎盃/喇叭）。NEW · **DEFER**（非目標）。

**EPIC G — 計算 parity**
- G1 含 bodyweight 的容量指標（0 kg → 130）。REUSE `Tonnage.kt`。NEW · **NICE**（真分歧；需擷取體重 + 第二資料點才能定公式 — 建議先擷取）。
- G2 KCAL 模型決策（容量制 vs 我們時間制）。REUSE `Calories.kt`。NEW/決策 · **DEFER**（mohot-redesign 決策 #6 已刻意選 MET×weight×time）。

---

## 6. 給 brainstorm 的待決策（Open decisions）

> 以下是要與使用者決定的產品取捨。多項已在我們文件 defer，標出以便確認或反轉。

1. **月曆首頁 + 點日建立** — *目前 defer（mohot-redesign §2）。* 採 MoHot 月曆 + 點日建立，或維持扁平清單？(a) 維持扁平 (b) 加月曆+當日視圖 (c) 折衷：清單首頁但允許建立時**選日/補記**（脫鉤 `LocalDate.now()`）。
2. **kcal 模型** — *我們刻意選 `MET×bodyweight×time`（決策#6）。* MoHot 在零耗時下 KCAL=5（容量/逐組）。(a) 維持時間制 (b) 改容量制（需逆向，常數單點無法解）(c) 拿掉 KCAL 欄。
3. **容量是否含 bodyweight** — *真新、未 spec。* MoHot 0 kg squat → 130 含體重估算；我們 tonnage 不含。(a) 維持只算外 load（對 Garmin export 反而正確）(b) 另加含體重「volume」顯示指標 (c) 兩者並標。*註：定公式需先擷取帳號體重 + 一個非 0kg/不同 reps 的組。*
4. **RPE vs RIR** — *我們刻意選 5 級 RIR（暖身→嫑嫑，決策#4）。* MoHot 用英文 RPE band（Warm-Up、1–3 Easy…；階梯未完整觀察；Warm-Up↔WARMUP 對齊）。(a) 維持 RIR (b) 改 MoHot RPE (c) 維持 RIR 但加映射表供 ingest/比較。
5. **示範圖 / 動作型態瀏覽** — *兩份文件明確 defer（動作示範圖）。* MoHot 有示範圖 + PUSH/PULL/LOWER LIMB/TRUNK 分類。(a) 續 defer（純文字 7 系）(b) 加動作型態分類**但不放圖** (c) 分類 + 圖都加。
6. **範本（Apply Template）** — *defer（課程範本、非目標）。* 確認續 defer 或建範本？(a) defer (b) 建。
7. **教練/學生（Type=Personal）** — *defer（教練平台、非目標）。* 確認單一使用者或引入 owner/type？(a) 單使用者 (b) 之後加。
8. **雙單位 kg/lb** — *已支援*（kg 儲存、UI 轉）。MoHot 編輯器同時顯示 kg + lb 列。(a) 維持只編當前單位 (b) 採 MoHot 同時 kg+lb 列。
9. **顏色標籤** — *我們 spec 完全未提。* MoHot 有 6 色 per-workout 標籤（黃預設）= 月曆 chip 色。(a) 略過（無月曆）(b) 現在就加 color 欄為未來月曆 (c) 綁定 (1)。
10. **存檔即啟動休息計時** — *我們刻意預設 auto-countdown OFF（決策#5）。* MoHot `Save and start the stopwatch` 一級恆可用。(a) 維持 opt-in/預設關 (b) 加明確「存+啟動碼錶」按鈕（仍可選）(c) 改成 MoHot 那樣恆開為預設。
11. **多加 + 重複動作** — *真新。* MoHot 搜尋停留清單、`+N` 計數、允許重複加；我們單加、返回、去重。(a) 維持單加+去重 (b) 多加停留清單 (c) 多加**且**允許同動作重複卡（需 §3 的 `Action`/`WorkoutExercise` 中間實體 — EPIC C3）。
12. **`Apply historical actions`（預填）** — *我們 參數回顧 spec 為唯讀。* 加「用上次紀錄預填本動作組數」？(a) 維持唯讀 (b) 加預填/套用。
13. **新組預設值** — *spec 說「carry previous」但 UI 起始空白。* MoHot 固定帶 `10/0/30/Warm-Up`。(a) 落實 spec 的 carry-previous (b) 採 MoHot 固定預設 (c) carry-previous，首組 fallback 用 MoHot 預設。
14. **互動 RM 計算器畫面** — *數學已有（`OneRepMax.kt` Epley），無 UI；design §7 未 spec 計算器。* 建 KG×RM 計算器？(a) 否 (b) 是（重用 Epley）。*註：MoHot 實際公式不可觀測，我們會出 Epley、不保證相符。*

> **內部旗標（非 MoHot 缺口，但值得提）：** design §7 承諾 趨勢（tonnage-over-time）畫面，但 `TrainingRoot.kt` 的 `Screen` graph 無 Trends 狀態 — 只有 Home 上 per-session tonnage。要不要補。

---

## 7. 操作測試發現（2026-06-29，空日 TEST 草稿，全程不完課）

在 day 13 `TEST-explore-leg` 草稿上**實際操作**（非僅觀察）MoHot，取得先前只看畫面拿不到的事實：

- **RPE 量表完整階梯**（EditValue radio + 步進器列舉）：`Warm-Up`（新組預設/哨兵）→ `1–3 Easy` → `4–6 Moderate` → `7–8 Hard` → `9 Very Hard` → `10 Maximal`。步進下限為 `1–3 Easy`（`Warm-Up` 無法由步進回到，是獨立預設）。⇒ 與我們現有 RIR 5 級（暖身/WARMUP→…→嫑嫑/SPENT）**結構相近**，差在語意 RIR vs RPE-effort。
- **Kg Volume 公式（第二資料點）**：0 kg×10 reps → 130；改 5 kg×10 reps → **180**（delta +50 = 5×10）。⇒ `Kg Volume = Σ_set[ 體重分量 + externalKg×reps ]`，外 load 部分 **= 我們 `Tonnage`**；體重分量在 10 reps 下 = 130（等效 13 kg/rep；coeff 仍需帳號體重才能定）。
- **KCAL ≈ 每組 5（flat per-set）**：1 組→5、2 組→10；且 Kg Volume 130→180 改變時 KCAL 不變。⇒ KCAL **非**容量制、**非**時間制（推翻先前 26:1 猜測，當初已標巧合）。
- **新組預設 = carry-previous**：對已有 set(10/5/30) 按加組 → 新組帶 **10/5/30**（非固定 10/0/30）。**首組**才用固定 10/0/30/Warm-Up。⇒ 解決 §6#13：MoHot = 首組固定預設、後續沿用前組（與我們 spec 原意一致）。
- **kg/lb 編輯器內非即時連動**：步進 kg 0→5 時 lb 仍 0。⇒ 修正先前「即時連動」推論。
- **步進 = 1 單位/次**；**統計即時重算於 Confirm**（無另存步驟）。
- **多加 +N**：同列 Add 連點 → `+2`（停留清單、可累加）。確認先前推論。
- **顯示 quirk**：set table 顯示 `Warm-Up`、同組 EditValue 顯示 `1–3 Easy` 並存（MoHot 自身小瑕疵，非複刻目標）。

**對 brainstorm 的影響**：#4(RPE) 與 #13(新組預設) 已有實測依據；計算 parity 仍 OUT（使用者指定）；若日後想做含體重 volume，現有兩資料點 + 擷取帳號體重即可定 coeff。
測試殘留：day 13 `TEST-explore-leg` 現含 Squat/Bodyweight（2 組 10/5/30）+ Squat/Barbell-High bar ×2，皆未完課。
