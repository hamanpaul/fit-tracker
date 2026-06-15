## Why

`health-integrator` 的 **M1** 第一半：把 Google Health Connect 的體重/體脂送進 openclaw 的 canonical
health notes。體脂來自非 Garmin 體脂計，只存在 Health Connect，因此 NAS 上現有的
`garmin-sync-twice-daily` 永遠帶不到這筆資料 — 這是 canonical notes 的缺口。

本 change 交付 **producer 端**：一個 Android App（Kotlin + Jetpack Compose），讀 Health Connect 體重/
體脂，打包成結構化 JSON，每日經 SMB 寫到 NAS `/volume4` 的 inbox。**consumer 端**（homeclaw-builder 的
`health-bodycomp-ingest` 確定性 service）為獨立 change，依賴本 producer 的 payload 契約（`health-bodycomp/v1`）。

完整設計見 `docs/superpowers/specs/2026-06-14-m1-bodycomp-sync-design.md`。

## What Changes

- 新增 Android App（Kotlin/Compose，Android-only）骨架（Gradle、`app/` module）。
- Health Connect 讀取：`WeightRecord`、`BodyFatRecord`、（選）`LeanBodyMassRecord` 的最新讀數。
- Drop payload：`health-bodycomp/v1` 結構化 JSON，含穩定 `record_uid` 供去重。
- SMB 寫入：用 SMBJ（SMB2/3）以 `tmp → rename` 原子落地到 `\\PaulPrivate\1T-CLAW\clawed\inbox\health-bodycomp\`。
- 排程：WorkManager 每日 21:30 一次；連不上 Samba 則當天連線恢復後補送一次；每日去重；保留手動「重新同步」鈕。
- 最小 UI：Health Connect 授權頁、最近讀數/同步狀態頁、手動鈕、SMB 設定頁。
- Secret：SMB 帳密只存 App 設定/本地安全儲存，不進 repo。

## Out of Scope

- consumer 端 ingester（homeclaw-builder 另開 change，依賴本 `health-bodycomp/v1` 契約）。
- MOHOT 重訓核心（M2）、Garmin 寫回與體脂校正顯示（M3）。
- 即時自動觸發（採每日排程）。

## Capabilities

### New Capabilities
- `bodycomp-sync`: Android App 讀 Health Connect 體重/體脂、打包 `health-bodycomp/v1`、每日經 SMB
  原子寫入 NAS `/volume4` inbox，並以穩定 `record_uid` 保證每日去重。

### Modified Capabilities
（無。）
