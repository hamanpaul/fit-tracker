# garmin-strength-export Specification

## Purpose
TBD - created by archiving change 2026-06-15-add-garmin-strength-export. Update Purpose after archive.
## Requirements
### Requirement: Auto-export finished workout for Garmin correction
App SHALL 於 workout 結束時自動把該 session 的準確 set 資料匯出成 `garmin-strength/v1` JSON，並經 SMB 寫入 NAS drop，供下游 Garmin 校正使用。

#### Scenario: 結束 workout 自動匯出
- **WHEN** 使用者結束一個有記錄 set 的 workout
- **THEN** App 產生 `garmin-strength/v1` payload（含 `started_at`、`finished_at`、以及每組的 `exercise_id`、`set_index`、`weight_kg`、`reps`）
- **AND** 以原子方式（`tmp → rename`）寫入 SMB drop 目錄

#### Scenario: 穩定 record_uid 可去重
- **WHEN** 同一 workout 被重複匯出
- **THEN** payload 的 `record_uid` 對該 workout 穩定（`workout-<id>-<startedAt>`），下游可據以去重/覆蓋

#### Scenario: SMB 不可達不阻塞
- **WHEN** 匯出當下 SMB 不可達
- **THEN** 該 workout 標記為待匯出且可重試，結束 workout 的動作不被阻塞

### Requirement: Garmin push is downstream and out of app scope
App SHALL 以 kg 匯出重量，且 MUST NOT 直接連 Garmin 或持有 Garmin 憑證；實際的 Garmin activity set 校正由下游 NAS service 負責。

#### Scenario: 匯出以 kg、不碰 Garmin
- **WHEN** App 匯出一筆 workout
- **THEN** `weight_kg` 以公斤匯出（與顯示單位無關）
- **AND** App 不發起任何 Garmin Connect 連線或認證

