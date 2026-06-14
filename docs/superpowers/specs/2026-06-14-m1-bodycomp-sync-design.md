# 設計：health-integrator M1 — Health Connect 體重體脂 → NAS notes（SMB drop）

- 日期：2026-06-14
- 狀態：Design（待 implementation plan）
- 專案：`health-integrator`（Android-first，health-tracker 生態的延伸）
- 里程碑：**M1**（共 3 個里程碑，見 §1.2）

## 1. 背景與目標

### 1.1 專案總覽

`health-integrator` 是一個以 Android 為主的新專案，目的有二：

1. 把 Google Health Connect 的體重/體脂資料，sync 進 openclaw 的 health-tracker（canonical Obsidian notes）。
2. 復刻 MOHOT 的重訓記錄核心（動作記錄、組數、休息計時、長期訓練量趨勢），並加入體重體脂自動校正（from Health Connect）、把重訓重量/組數對齊寫回 Garmin Connect。

整個專案做成**單一 Android App**（讀一次 Health Connect 同時餵兩個目標），分 3 個里程碑：

- **M1 — 體重體脂 sync**：Health Connect 體重/體脂 → NAS notes。（本文件）
- **M2 — MOHOT 重訓核心**：動作庫、組數記錄、休息計時、訓練量趨勢。
- **M3 — Garmin + 體脂校正**：重訓重量/組數寫回 Garmin Connect；App 內顯示自動校正的體重體脂。

關鍵架構洞察：NAS 上 `garmin-sync-twice-daily` 已把 Garmin 資料寫進 canonical notes，所以 **M3 的重訓只要推上 Garmin 就會自動流回 notes**；**M1 處理的是 Garmin 沒有的體脂資料**（來自非 Garmin 體脂計，只在 Health Connect）。

### 1.2 M1 在現況中的位置

- 接收端是 **NAS（`192.168.10.10` / SMB 名 `PaulPrivate`）上 OpenClaw container** 那條 flow，由 `homeclaw-builder` repo 管理 services / cron。
- 舊的 `custom-claw-tools/health-tracker` repo 即將封存；canonical 寫入改走 homeclaw-builder 的 registry service。
- M1 要補的，是現況完全沒有的「從手機把體脂收進 notes」這一段。

### 1.3 M1 目標 / 非目標

**目標**
- Android App 每天一次，把 Health Connect 最新的體重/體脂寫進 canonical notes 的 `body_composition`，格式與 garmin-sync 完全一致。
- 傳輸走 **SMB drop 到 `/volume4`**；接收端是**確定性**（不經 LLM）的 homeclaw-builder registry service。
- 可去重、idempotent；同一天重送不重複、壞檔不阻塞。

**非目標（M1 不做）**
- MOHOT 重訓 UI / 動作庫 / 組數記錄（M2）。
- 寫回 Garmin Connect、App 內體脂校正顯示（M3）。
- 即時自動觸發 sync（採每日排程，見 §6）。
- 改動 Obsidian vault 的同步機制（由既有 `obsidian-sync` 管）。
- 體脂計 app → Health Connect 那一段（前置條件，由使用者裝置端負責）。

## 2. 架構與資料流

```
[Android App · Kotlin / Jetpack Compose]
  讀 Health Connect: WeightRecord / BodyFatRecord / (選)LeanBodyMassRecord
        │  每日 21:30 排程（連不上則當天補送一次）+ 手動「重新同步」鈕
        ▼  SMBJ(SMB2/3) 寫結構化 JSON：<id>.json.tmp → rename <id>.json（原子落地）
[SMB \\PaulPrivate\1T-CLAW\clawed\inbox\health-bodycomp\
   = /volume4/1T-CLAW/clawed/inbox/health-bodycomp/ ]            （家裡 wifi 可達）
        │
        ▼  container 內 cron 每 15 分鐘 drain
[homeclaw-builder service: health-bodycomp-ingest（確定性，不經 LLM）]
  JSON schema 驗證 → 複用 health-tracker 的 note_writer 寫 daily/raw
                   → report_builder 刷新受影響 reports
                   → 檔案移到 processed/（壞檔移到 failed/）
        │
        ▼
[canonical Obsidian health notes（與 garmin-sync 同一套 raw/daily/reports）]
        │  可選
        ▼  經 OpenClaw gateway 發 Telegram 確認（僅在 notes 實際變更時）
```

設計原則沿用 health-tracker：raw 證據先存、merge 不覆寫較強證據、確定性數值不交給 LLM、缺資料明講。

## 3. Android App 端（M1 最小可用）

### 3.1 範圍
M1 的 App 是**最小同步殼**，沒有 MOHOT UI。畫面只有：
- 權限授權頁。
- 主頁：顯示「最近一筆體重/體脂 + 其日期 + 上次成功 sync 時間 + 連線/錯誤狀態」。
- 一顆手動「重新同步」鈕。
- 設定頁：SMB host / share / drop 路徑 / 帳密、排程時間（預設 21:30）。

### 3.2 Health Connect 讀取
- 權限：`READ` `WeightRecord`、`BodyFatRecord`、（選）`LeanBodyMassRecord`。
- 讀取策略：取「最近一筆」體重與體脂（各自 `time` 最新者）；以該讀數的在地日期作為 `local_date`。
- 前置條件：使用者的體脂計 app（小米運動 / 華為 / Withings…）需已把體脂寫進 Health Connect。

### 3.3 SMB 寫入
- 用 **SMBJ（SMB2/3）**；停用 SMB1。
- host `PaulPrivate`（建議直接設 IP `192.168.10.10`，避免 NetBIOS 解析不穩）、share `1T-CLAW`、路徑 `clawed/inbox/health-bodycomp/`。
- **原子落地**：先寫 `<id>.json.tmp`，完成後 rename 為 `<id>.json`；ingester 只撿 `*.json`，避免讀到半寫檔。
- 認證：App 設定內保存 SMB 帳密（個人 app 可接受）；該帳號權限只限 drop dir 可寫。
- 連不上（不在家 / NAS 不可達）：標記失敗、進重試佇列（見 §6），不阻塞 UI。

## 4. NAS ingester service（homeclaw-builder registry service）

### 4.1 形態
- 新服務 `services/health-bodycomp-ingest/`，仿 `demo-echo` / `famiclean-skill`：`manifest.toml` + code + service-local tests。
- **cron-only**（對齊自維護 spec「第一個試點 = 簡單 cron 服務」的樣板）：經 supercronic 每 15 分鐘 drain drop dir（`*/15 * * * *`）。空跑成本極低；對 §6 的「當天補送」時機也最穩。

### 4.2 處理流程（每個 `*.json`）
1. 讀檔 + JSON schema 驗證（§5）。驗證失敗 → 移 `failed/` + 記 log/告警，不中斷其他檔。
2. 以 `record_uid` / `local_date` 做 idempotency 檢查（§7）。
3. 複用 health-tracker 的 `note_writer`：寫一筆 raw capture（`raw/YYYY/MM/DD/...`）+ merge `body_composition` 進 `daily/YYYY-MM-DD.md`。
4. 複用 `report_builder` 刷新受影響的 month / quarter / year reports。
5. 檔案移到 `processed/`。
6. 若 notes 實際變更且 runtime 設定了 Telegram，經 gateway 發精簡確認。
7. 失敗一律告警，不靜默遺失。只寫 `/volume4`（守 HARD RULE）。

### 4.3 與 health-tracker 的程式共用
ingester 需複用 health-tracker 的 `note_writer` / `report_builder`，以確保 note 格式與 garmin-sync 完全一致。實際共用機制（共享 module vs 依賴 health-tracker service 套件）取決於 health-tracker port 進 registry 的最終形狀 → 列為 §11 待解，於 plan 階段定案。

## 5. Drop payload schema 與映射

App 寫入的檔（`health-bodycomp/v1`）：

```json
{
  "schema": "health-bodycomp/v1",
  "record_uid": "bodycomp-2026-06-14",
  "captured_at": "2026-06-14T21:30:05+08:00",
  "local_date": "2026-06-14",
  "source": "health-connect",
  "source_app": "小米運動",
  "weight_kg": 72.5,
  "body_fat_percent": 18.2,
  "lean_mass_kg": 58.1,
  "bmi": 22.4
}
```

- 必填：`schema`、`record_uid`、`captured_at`(ISO 8601 with offset)、`local_date`、`source`、至少 `weight_kg` 或 `body_fat_percent` 其一。
- 選填：`source_app`、`lean_mass_kg`、`bmi`。
- 映到既有 `body_composition`：`weight`←`weight_kg`、`body_fat_percent`←`body_fat_percent`、`skeletal_muscle`←`lean_mass_kg`（標註為 lean 近似，非真 skeletal muscle）、`bmi_if_given`←`bmi`。
- `confidence` = `high`（裝置數值）；`source_type` = `connector`；`source_ref` 記 `source_app` + `record_uid`。

## 6. 同步排程（App 端）

目標：**每個日曆日恰好成功 sync 一次**。

- 主排程：每日 **21:30**（在地時間）觸發。
- 連線限制：需網路連線 + SMB 可達（≈ 家裡 wifi）。
- 補送：若 21:30 當下連不上 Samba，於當天稍後「網路/連線恢復」時補送一次；以 `last_synced_local_date` 為閘，**同一天絕不送第二次**。
- 全天在線：若整天可達，仍只在 21:30 送（不因早上可達就提早送）。
- 無新量測：送「最近一筆」讀數、以其**真實日期**為 key；若該日已 sync 過則為 no-op（不偽造當日資料）。
- 手動鈕：保留，供測試與臨時補送；手動觸發為**強制重送**（略過每日去重閘），ingester 端仍以 idempotency 保證不重複寫入。
- 實作：Android **WorkManager**，以「排到下一個 21:30 的 OneTimeWork + 連線 constraint + 失敗 backoff 重試 + 完成後排下一天」串接；每日去重以本地持久化的 `last_synced_local_date` 控制。

## 7. Idempotency 與去重

- `record_uid` 為穩定鍵（預設 `bodycomp-<local_date>`；若採 Health Connect record UID 亦可，惟需保證同日同源穩定）。
- 同一天重送：ingester 覆寫該 `daily` 檔的 `body_composition` 區塊（last-write-wins），不新增第二筆；只更新相關區塊與原始紀錄索引，不整份重寫（沿用 health-tracker 穩定性規則）。
- App 端 `last_synced_local_date` 閘 + ingester 端 `processed/` 記錄，雙重保險。

## 8. 路徑 / mount / secret

- Drop dir：`/volume4/1T-CLAW/clawed/inbox/health-bodycomp/`（+ `processed/`、`failed/` 同層）。屬 runtime data，**不版控**；需 bind-mount 進 container 供 ingester 讀寫。
- Canonical notes root：與 garmin-sync 寫入同一套（確切 container 路徑由 health-tracker service port 後的 config 決定，§11）。
- repo 落點：**Android app** → `health-integrator`；**ingester service** → `homeclaw-builder/services/health-bodycomp-ingest/`。
- Secret：SMB 帳密保存在 App 設定；ingester 端如需 Telegram 確認，沿用 famiclean 的 `.env.example` + 開機注入樣板（不進 repo）。

## 9. 錯誤處理與可觀測性

- App：SMB 連線/寫入失敗 → UI 顯示狀態 + 進重試佇列；不靜默。
- ingester：壞檔/驗證失敗 → `failed/` + 告警；處理例外不影響其他檔；只寫 `/volume4`。
- 確認通知僅在 notes 實際變更時發送，避免重複打擾（沿用 health-tracker 通知規則）。

## 10. 測試策略

- **ingester service-local 測試**（仿 demo-echo）：餵假 drop 檔 → 斷言 raw/daily/report 正確、`body_composition` 映射正確、同日重送去重、壞檔進 `failed/`、半寫 `.tmp` 不被撿。
- **App 測試**：Health Connect 讀取（fake/instrumented）、payload 序列化、SMBJ 寫入（對測試用 SMB / 本地 server）、WorkManager 排程與每日去重閘。
- **e2e（手動）**：實機量測 → 手動鈕 → 確認 notes 出現對應 `daily` 與 report 更新。
- **registry 不變式**：`validate-services` 通過。

## 11. 待解細節（plan 階段定案，不阻擋設計）

1. ingester 複用 health-tracker `note_writer`/`report_builder` 的確切機制（共享 module vs 依賴 service 套件），取決於 health-tracker port 的最終形狀。
2. canonical notes root 在 container 內的確切路徑（由 ported health-tracker service config 提供）。
3. `health-integrator` repo bootstrap 方式（是否從 `new-project-template` + paulsha-conventions 起手）。
4. drop dir bind-mount 進 container 的 compose 變更落點（image baseline vs /volume4 overlay）。
5. Telegram 確認是否納入 M1（可延到後續）。

## 12. 決策紀錄（brainstorm 結論）

| # | 決策 | 選擇 |
|---|---|---|
| 1 | 平台 / 技術棧 | Android-only，Kotlin + Jetpack Compose |
| 2 | 專案結構 | 單一 App，分 M1/M2/M3 三里程碑；先做 M1 |
| 3 | 接收端 | NAS OpenClaw（homeclaw-builder registry service），非舊 custom-claw-tools |
| 4 | 傳輸 | SMB drop 到 `/volume4`（`\\PaulPrivate\1T-CLAW\clawed`），非 HTTP/Telegram |
| 5 | 接收處理 | 確定性 ingester（不經 LLM），複用 health-tracker note 寫入 |
| 6 | ingester 落點 | 獨立新 service `health-bodycomp-ingest` |
| 7 | 同步排程 | 每日 21:30 一次；連不上當天補送；每日去重；無即時自動觸發；保留手動鈕 |
