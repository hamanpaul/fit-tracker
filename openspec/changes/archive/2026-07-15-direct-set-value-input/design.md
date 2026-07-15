## Context

`EditValue` 目前以 `Int`/`Double` Compose state 顯示不可聚焦的 `Text`，因此沒有「輸入中」狀態，無法安全表示空白、孤立小數點、負數、溢位等暫態內容。確認後的既有資料流已完整連到 `TrainingRepository.updateSet` 與 Room，這次只需擴充輸入模型與 UI。

## Goals / Non-Goals

**Goals:**

- reps、顯示單位 weight、rest 皆可直接輸入，並保留 `+/-`。
- 任何暫態空白或無效草稿都不丟例外；只有完整有效資料可確認。
- 明確區分 rest 空白（`null`）與 `0`，並維持 kg/lb 儲存契約。
- 用純 JVM tests 鎖定解析/步進/單位語意，Compose tests 鎖定使用者互動。

**Non-Goals:**

- 不改 Room schema、DAO/repository API、navigation/ViewModel、picker、刪除行為或版本號。
- 不導入通用表單框架，也不重構其他畫面。

## Decisions

### 使用字串草稿作單一狀態來源

新增純 Kotlin `SetValueDraft`，保存 `repsText`、`weightText`、`restText`。Text field 與 `+/-` 都更新同一個 draft，避免 primitive state 與文字 state 雙向同步。替代方案是在 Composable 內各自 `toIntOrNull`，但會讓驗證、步進 fallback 與單位轉換難以做純測試。

### 僅在確認邊界產生 typed value

`SetValueDraft.confirmed(unit)` 在全部欄位有效時回傳 typed value；否則回傳 `null`。reps/rest 僅接受非負十進位整數且拒絕溢位；weight 僅接受有限、非負十進位。rest 空白是唯一合法空白值並轉成 `null`，字面 `0` 保留為零。

### 顯示單位只在初始化與確認時跨界

初始化以 `unit.displayFromKg(initialWeightKg)` 產生 weight draft；編輯與步進全程維持顯示單位；確認時只呼叫一次 `unit.toKg`。不在每次 keystroke 轉 kg，避免 lb 值被重複換算或累積 rounding。

### UI 保留既有 layout 與 callbacks

只將中央 `Text` 換成單行 `OutlinedTextField`，使用 numeric keyboard、欄位錯誤狀態及穩定 test tags。確認按鈕以 draft validity 控制 enabled；取消直接呼叫既有 callback，不產生 confirmed value。

## Risks / Trade-offs

- [窄螢幕上三個 stepper row 可能擁擠] → 使用固定但足夠的輸入寬度、單行輸入並於 emulator 實看。
- [軟鍵盤與貼上仍可能送入非數字內容] → 不依賴 keyboard filter，純 parser 統一拒絕並顯示 error。
- [Double 可接受 `NaN`/`Infinity`] → grammar 限制十進位格式且檢查 `isFinite()`。
- [Compose instrumented tests 增加依賴] → 僅新增官方 Compose BOM 對應的 `ui-test-junit4` 與 debug manifest。

## Migration Plan

無資料 migration；升級後既有 set 值直接轉為初始字串。若需回退，只回退 UI/純邏輯檔案與測試依賴，不影響 Room 資料。

## Open Questions

無。
