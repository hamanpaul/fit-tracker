# bodycomp-sync Specification

## Purpose
TBD - created by archiving change 2026-06-14-add-bodycomp-sync-app. Update Purpose after archive.
## Requirements
### Requirement: Read latest body composition from Health Connect
App SHALL 從 Google Health Connect 讀取最新的體重與體脂（可選 lean mass），並以該讀數的在地日期作為記錄日期。

#### Scenario: 取最新體重體脂
- **WHEN** App 執行一次同步且 Health Connect 有體重與體脂讀數
- **THEN** 取各自 `time` 最新的 `WeightRecord` 與 `BodyFatRecord`（若有則含 `LeanBodyMassRecord`）
- **AND** 以該讀數的在地日期作為 `local_date`

#### Scenario: 缺讀數不偽造日期
- **WHEN** 同步當下 Health Connect 沒有任何新的體重/體脂讀數
- **THEN** App 送出目前可得的最新讀數並以其真實日期為 `local_date`，不以同步當日日期偽造

### Requirement: Structured drop payload with stable id
App SHALL 將讀數打包成 `health-bodycomp/v1` 結構化 JSON，帶穩定 `record_uid` 供 consumer 去重。

#### Scenario: payload 必備欄位
- **WHEN** App 產生一筆 drop payload
- **THEN** 至少含 `schema`、`record_uid`、`captured_at`（ISO-8601 with offset）、`local_date`、`source`
- **AND** `weight_kg` 與 `body_fat_percent` 至少一項有值
- **AND** `record_uid` 對同一在地日期、同一來源為穩定值（預設 `bodycomp-<local_date>`）

### Requirement: Atomic SMB drop to NAS volume
App SHALL 以 SMB（SMB2/3）將 payload 原子寫入 NAS `/volume4` 的 inbox，避免 consumer 讀到半寫檔。

#### Scenario: tmp 後 rename 的原子落地
- **WHEN** App 寫一筆 payload 到 SMB drop 目錄
- **THEN** 先寫 `<id>.json.tmp`，完成後 rename 成 `<id>.json`
- **AND** consumer 端只會看到完整的 `*.json`

#### Scenario: 連不上時可重試不遺失
- **WHEN** SMB 不可達（不在家 / NAS 離線）
- **THEN** 該次同步標記為失敗並可被排程重試，不阻塞 UI、不遺失待送讀數

### Requirement: Once-per-day scheduled sync
App SHALL 每個日曆日成功同步一次，預設時間 21:30，連不上時當天補送，且不重複。

#### Scenario: 每日 21:30 同步
- **WHEN** 到達在地時間 21:30 且 SMB 可達
- **THEN** App 執行一次同步並記錄 `last_synced_local_date`

#### Scenario: 連不上則當天補送一次
- **WHEN** 21:30 當下 SMB 不可達，稍後當天連線恢復
- **THEN** App 補送一次；若當日已成功同步過則不再送（每日去重閘）

#### Scenario: 手動鈕強制重送
- **WHEN** 使用者按下「重新同步」
- **THEN** App 略過每日去重閘強制送出，去重交由 consumer 端 `record_uid` 保證

### Requirement: SMB credentials never committed
SMB 帳密 SHALL 只存在 App 設定 / 本地安全儲存，絕不進 repo。

#### Scenario: repo 不含 SMB secret
- **WHEN** repo 被 commit
- **THEN** SMB 帳密經 `secrets.properties` 或平台安全儲存提供，且該路徑已被 `.gitignore`
- **AND** committed 檔案不含帳密值

