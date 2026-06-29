## REMOVED Requirements

### Requirement: Per-session estimated calories from bodyweight and MET
P4.2 dead-code removal 中 `Calories` class（含 unit tests）完全刪除。此需求在 P3 已從 UI 移除顯示，P4 連程式碼基建一併清除，requirement 不再存在於系統中。

## MODIFIED Requirements

### Requirement: Manual rest entry with optional auto-countdown default off
App SHALL 讓每組休息秒數以 EditValue 步進器手動輸入並存於該組。auto-countdown 功能已從代碼中完全移除：`TrainingPrefs.autoRestCountdownEnabled` / `defaultRestSeconds` 存取器、`SettingsScreen` 倒數切換開關、`TrainingRoot` 相關狀態均已於 P4.2 刪除，不再提供任何倒數或自動觸發。

#### Scenario: 手動輸入休息秒數
- **WHEN** 使用者記完一組並欲記下休息時長
- **THEN** 以 EditValue 步進器手動輸入秒數，存於該組記錄；不觸發任何倒數或 stopwatch
