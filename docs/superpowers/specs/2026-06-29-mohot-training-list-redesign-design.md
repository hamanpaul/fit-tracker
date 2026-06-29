# 設計：複刻 MoHot 個人重訓 list 操作邏輯（training-core v3）

> 日期：2026-06-29。狀態：brainstorm 定案、待使用者 review。
> 依據：實機探索 + 4 視角 workflow 分析 + 空日操作測試，見 `2026-06-29-mohot-training-list-analysis.md`（§7 為操作測試發現）。
> 前身：M2 training-core（`openspec/specs/training-core/spec.md`）、training-ux redesign v2（`2026-06-16-training-ux-mohot-redesign-design.md`）。本設計為 **v3**，把訓練 UX 從「扁平 session 清單 + 地點/部位 chip 建立」改為 **MoHot 式月曆 + 點日建立 + Action 三層模型**。

---

## 1. 目標與範圍

**目標**：複刻 MoHot 的**個人重訓操作邏輯** —— 月曆首頁、點空日新增 workout、課表類型/標記、加動作、組數記錄的整條「如何建立」流程。

**IN**
- 月曆首頁（每日彩色 chip）、點日 → 當日視圖 → 空日建立 workout。
- 建立模型改 **MoHot 忠實型**：自由文字 subject + 可選 color label + 可選日期（取代現有地點/部位 chip 自動命名）。
- **三層資料模型** `Workout → WorkoutExercise(Action) → WorkoutSet`（新增中間 Action 層，支援同動作多卡 + 動作排序）。
- 加動作：搜尋（name × equipment、**多加 +N 停留清單**、允許重複卡）＋ **動作型態分類瀏覽**（PUSH/PULL/LOWER LIMB/TRUNK + Core/Stabilizers，**無示範圖**）。
- 組數記錄：reps / weight / rest / **強度（RPE 段）**；**新組 carry-previous**；專屬 **EditValue 步進編輯**。
- 強度標籤改採 **MoHot RPE 段**（見 §4）。

**OUT（明確不做）**
- **計算 parity**：不照抄 MoHot 的「含體重 Kg Volume」「KCAL」「RM 公式」（皆不可由觀測完全反推）；沿用我們既有 `Tonnage`（external-load）與 `OneRepMax`（Epley）。
- **休息 stopwatch / 倒數計時**（rest 只存秒數）。
- 教練平台（Me/Students、trainer、獎盃、喇叭）、社交。
- 範本（Apply Template）、照片（Add photo）、comment、Apply historical actions 的「套用」寫入。
- 統計列 **KCAL 欄**（移除）。
- **RM 計算器畫面**（Epley 數學已存在，UI 延後，列 DEFER）。

---

## 2. 架構 / 導覽

`TrainingRoot` 的 `Screen` graph 重構為：

```
CalendarHome ──tap day──▶ DayView(date) ──"+"──▶ CreateWorkout(date)
                                │                       │ Create
                                │◀──── tap workout ─────┤
                                ▼                       ▼
                          WorkoutDetail(workoutId) ◀────┘
                             ├─ "+" ▶ ExercisePicker(search × category, multi-add +N)
                             └─ tap set ▶ EditValue(setId)
```

- 取代現有 `HomeScreen`(扁平清單) 與 `NewSessionScreen`(地點/部位 chip)。
- 各畫面為獨立、單一職責的 Composable，透過 `TrainingRoot` 的 sealed `Screen` state 切換（沿用現有導覽模式）。

---

## 3. 資料模型 + Room migration

### 3.1 新增中間實體（最大結構變更）
- **`WorkoutExerciseEntity`**（= MoHot 的 Action）
  - `id`、`workoutId`(FK → workouts, CASCADE)、`exerciseId`(FK → exercises)、`actionIndex`(workout 內排序)、可選 `nameSnapshot`/`equipmentSnapshot`。
- **`WorkoutSetEntity`** 改掛 `workoutExerciseId`(FK → workout_exercises, CASCADE)，取代現有「直接掛 `workoutId` + 靠 `exerciseId` 隱式分組」。
  - 保留 `setIndex`(改為 per-Action)、`weightKg`、`reps`、`restSeconds?`、`effort`(見 §4)、`completedAt`。
- **`WorkoutEntity`** 新增 `subject`(主識別，取代 nullable `name`)、`colorLabel?`(enum，6 色)、`scheduledDate`(LocalDate，脫鉤 `LocalDate.now()`)。

### 3.2 Migration
- M2 schema → v3 一次性 Room migration：建 `workout_exercises` 表、`workout_sets` 加 `workoutExerciseId` 並從既有 `(workoutId, exerciseId)` 回填出 Action 列、workouts 加欄。
- 需 migration round-trip 測試（模擬器目前空庫，風險低；仍寫測試保險）。

### 3.3 與計算的關係
- `Tonnage` = Σ(weightKg × reps)，**不含體重**（維持，對 Garmin export 語意正確）。
- 統計列：**Actions 數 + Kg Volume(= 我們 tonnage)**；**移除 KCAL**。

---

## 4. 強度標籤：採 MoHot RPE 段

- 每組 `effort` 改用 **MoHot RPE 段**（實測階梯）：`WARM_UP`(預設/未評) → `EASY_1_3` → `MODERATE_4_6` → `HARD_7_8` → `VERY_HARD_9` → `MAXIMAL_10`。
- 重構現有 `Fatigue` enum 為 RPE 語意（5 段 + warmup 哨兵），UI 顯示對應英文標籤；保留與舊 RIR 值的內部映射，避免破壞既有資料 / Garmin export 欄位。
- 新組首組 `effort` 預設 `WARM_UP`。

---

## 5. 畫面與互動

- **CalendarHome**：月格 + 每日彩色 chip（依 workout `colorLabel`）+ 月切換。**省略 MoHot 的 Total Hours**（無 duration 追蹤、stopwatch OUT），改顯示 per-month tonnage 摘要。點日 → DayView。
- **DayView(date)**：當日 workout 清單；空日顯示「按 ＋ 新增」空狀態 + FAB → CreateWorkout(該日期)。
- **CreateWorkout(date)**：subject 自由文字 + 可選 color + 日期(可改) → 建立空 workout → WorkoutDetail。
- **WorkoutDetail(workoutId)**：統計列(Actions + Kg Volume)、動作卡(name + equipment、就地展開組數表 reps｜weight｜rest｜強度)、＋ 加動作。
- **ExercisePicker**：
  - 搜尋(name × equipment)；**Add 變 +N 計數、停留清單**；**允許同動作重複加**(靠 Action 實體，移除現有去重/自動返回)。
  - **動作型態分類瀏覽**：PUSH / PULL / LOWER LIMB / TRUNK + Core/Stabilizers(HIP/CORE/SCAPULAR STABILITY)，**無示範圖**(沿用 `FamilyClassifier`/`ExercisePicker` 既有分組重構)。
- **EditValue(setId)**：逐組編輯；欄位 reps / **weight(單一欄 + kg↔lb 切換，reuse `WeightUnit.kt`)** / rest 秒 / 強度(RPE 段)；步進 + 直接輸入；Confirm 回 Detail，統計即時重算；**無 Save-and-start-stopwatch**。
- **新組 carry-previous**：加組帶上一組值；首組固定 10 reps / 0 kg / 30 s / WARM_UP。

---

## 6. 里程碑切分（交 writing-plans 分階段）

- **P1 資料模型骨架**：`WorkoutExerciseEntity` + migration + DAO/Repository 調整；現有 Detail 仍能跑。純邏輯 + Room instrumented TDD。
- **P2 月曆 + 點日建立**：CalendarHome、DayView、CreateWorkout(subject + color + date)。取代 HomeScreen/NewSessionScreen。
- **P3 加動作 + 組數重刻**：多加 +N、重複卡、型態分類瀏覽、EditValue 步進編輯、carry-previous、RPE 段、移除 KCAL。

每階段獨立可驗證，符合 repo stage-driven policy（一個 stage 落地 = 一次 PATCH）。

---

## 7. 測試策略（TDD，對齊 M2）

- **純邏輯 JVM unit**：Action 分組/排序、carry-previous 計算、tonnage(不含體重)、RPE 段映射、migration 回填邏輯、calendar 月份/日彙整。
- **Room instrumented**：migration round-trip、`WorkoutExercise`/`WorkoutSet` DAO、cascade 刪除。
- **模擬器 UI**：月曆點日 → 建立 → 加動作 → 記組的 happy path（沿用 connectedDebugAndroidTest）。
- 紅燈先行（如 M2 的 Epley reps==1 bug）。

---

## 8. 既有資產對應（REUSE）

- `SessionDetailScreen.kt` / `ExerciseCard.kt` / `SetSummary.kt`：WorkoutDetail + 動作卡 + 就地組數表(已忠實對齊，摘要字串字字相符)。
- `Tonnage.kt`、`OneRepMax.kt`(Epley)、`WeightUnit.kt`、`RestCountdown.kt`(僅存秒數用)、`ExercisePicker.kt`、`ExerciseHistoryScreen.kt`、`Fatigue.kt`/`FatigueChips.kt`(重構為 RPE)、`FamilyClassifier`。
- 新建：`CalendarHome`、`DayView`、`CreateWorkout`、`EditValue` Screen；`WorkoutExerciseEntity` + DAO + migration。

---

## 9. 待確認 / 延後

- **DEFER**：RM 計算器畫面、示範圖、範本、照片、comment、教練平台、社交、休息 stopwatch、KCAL、含體重 volume（若日後要做，已有兩資料點 + 需擷取帳號體重定 coeff）。
- **內部旗標**：design v2 §7 承諾的 趨勢(tonnage-over-time)畫面仍未實作 —— 是否納入 P3 待定。
- **color label 調色盤**：沿用 MoHot 6 色或另定，實作時決定。
