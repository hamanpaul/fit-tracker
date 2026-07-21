# Consolidated Bugfixes Implementation Plan

> **For agentic workers:** 依 task 順序逐一執行，每個 checkbox step 完成後勾選。

**Goal:** 一次性修復 5 個 UI/UX 與權限相關的 Issues（Issue #35, #36, #37, #38, #39），優化月曆高亮、月曆訓練名稱標示、組數畫面縮圖移除、子畫面系統返回鍵處理，以及 Health Connect 授權可見性問題。

**Architecture:** 
1. 調整 `CalendarHome.kt`，高亮星期六、星期日，並將原本的 5.dp 純色條替換成有背景色、顯示科目名稱的 `Text` 標籤。
2. 調整 `ExerciseCard.kt`，移除展開動作時的 `ExerciseThumb` 縮圖。
3. 在 `AppUi.kt` (體脂同步) 與 `TrainingRoot.kt` (重訓) 導入 `BackHandler` 攔截 Android 系統返回鍵，避免退回到桌面。
4. 在 `AndroidManifest.xml` 加入 `<queries>` 宣告 `com.google.android.apps.healthdata`，以解決套件可見性限制導致授權沒反應之問題。

## Global Constraints
- **分支**: `feature/consolidated-bugfixes`
- **計畫檔案位置**: `/home/paul_chen/prj_pri/health-integrator/docs/superpowers/plans/2026-07-21-consolidated-bugfixes.md`
- **驗證方式**:
  - 本地單元測試驗證：`./gradlew :app:testDebugUnitTest`
  - 專案政策驗證：`python3 -m policy_check --repo .` 必須無 failure。
- **PR 規範**:
  - PR title: `fix(ux): fix calendar, navigation, photo display, and health connect issues`
  - 必須更新 `CHANGELOG.md [Unreleased]`。
  - 必須包含 `Closes #35, Closes #36, Closes #37, Closes #38, Closes #39`

---

### Task 1: 高亮月曆的星期六與星期日 (Issue #35)

**Files:**
- Modify: `app/src/main/java/com/hamanpaul/healthintegrator/ui/training/CalendarHome.kt`

**Steps:**
- [x] 導入 `java.time.DayOfWeek` 類別。
- [x] 修改星期標頭渲染邏輯，使 "日" 的文字高亮為紅色，"六" 的文字高亮為藍色。
- [x] 修改日期文字渲染邏輯，檢查 `date.dayOfWeek`，若是 `SUNDAY` 則設為紅色，若是 `SATURDAY` 則設為藍色。

---

### Task 2: 月曆訓練標示顯示科目名稱 (Issue #36)

**Files:**
- Modify: `app/src/main/java/com/hamanpaul/healthintegrator/ui/training/CalendarHome.kt`

**Steps:**
- [x] 導入 `androidx.compose.ui.text.style.TextOverflow` 及 `androidx.compose.ui.unit.sp`。
- [x] 將 `entries[date]` 迴圈內的 5.dp 純色 `Box` 替換為以 `entry.subject` 作為文字的 `Text` 元件。
- [x] 設定 `Text` 樣式：圓角背景（使用 `WorkoutColorUi.color(entry.color)`）、白字、字型大小改為 `9.sp`、置中、單行顯示並採用 `Ellipsis` 處理溢出文字。

---

### Task 3: 訓練組數畫面移除動作照片縮圖 (Issue #37)

**Files:**
- Modify: `app/src/main/java/com/hamanpaul/healthintegrator/ui/training/components/ExerciseCard.kt`

**Steps:**
- [x] 移除 `ExerciseCard` 展開區塊中的 `ExerciseThumb` 元件調用。
- [x] 移除相關的 `showImages` 狀態及 `ExerciseImageDialog` 元件渲染，精簡 UI 樹。
- [x] 確保 `ExercisePicker.kt` 挑選動作時的 `ExerciseThumb` 依舊保留。

---

### Task 4: 整合 Android 系統返回鍵 (Issue #38)

**Files:**
- Modify: `app/src/main/java/com/hamanpaul/healthintegrator/ui/AppUi.kt`
- Modify: `app/src/main/java/com/hamanpaul/healthintegrator/ui/training/TrainingRoot.kt`

**Steps:**
- [x] 在 `AppUi.kt` 的 `AppRoot` 中，引入 `androidx.activity.compose.BackHandler`，並在 `screen == Screen.Settings` 時攔截並退回至 `Screen.Status`。
- [x] 在 `TrainingRoot.kt` 的 `TrainingRoot` 中，引入 `androidx.activity.compose.BackHandler`，並在 `screen != Screen.Calendar` 時攔截，比照左上角返回箭頭邏輯設定回上一頁的 `screen` 狀態。

---

### Task 5: 宣告套件可見性以修復 Health Connect 授權無反應 (Issue #39)

**Files:**
- Modify: `app/src/main/AndroidManifest.xml`

**Steps:**
- [x] 在 `AndroidManifest.xml` 中，加入 `<queries>` 區塊，宣告 `<package android:name="com.google.android.apps.healthdata" />`。

---

### Task 6: 更新 CHANGELOG.md 及政策驗證

**Files:**
- Modify: `CHANGELOG.md`

**Steps:**
- [x] 在 `CHANGELOG.md` 的 `[Unreleased]` 區塊加入對應的新增與修正說明。
- [x] 執行本地單元測試 `./gradlew :app:testDebugUnitTest` 確保建置正常且測試通過。
- [x] 執行政策檢查 `python3 -m policy_check --repo .` 確保所有規則皆符合（fail: 0）。
- [x] 將異動 `git add` 與 `git commit`。
- [x] Push 分支並使用 `gh pr create` 建立 PR。
