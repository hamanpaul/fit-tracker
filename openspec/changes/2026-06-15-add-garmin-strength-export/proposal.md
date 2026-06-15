## Why

M3 要把 M2 的準確重訓資料推去**校正** Garmin 既有的 strength activity（錶自動記的、但重量/組數不準）。本 change 是 **health-integrator（app）端的 producer**：workout 結束時自動把準確 set 資料匯出成 SMB drop，供 NAS 上的 `garmin-corrector`（homeclaw-builder，**另案**，需 Garmin 憑證 + feasibility spike）消費。

完整設計見 `docs/superpowers/specs/2026-06-15-m3-garmin-correction-design.md`。

## What Changes

- workout finish 時**自動匯出**該 session（`exerciseId` / `setIndex` / `weightKg` / `reps` + `startedAt` / `finishedAt`）成 `garmin-strength/v1` JSON。
- 經 M1 既有 SMBJ writer 寫 SMB drop（`clawed/inbox/garmin-strength/`）。
- 最小狀態：標示「已匯出待 Garmin 校正」。

## Out of Scope

- `garmin-corrector` service 與**實際 Garmin 推送 / set 編輯**（homeclaw-builder + spike，需真實 Garmin 帳號）。
- HC 體脂推 Garmin 體組成（消費 M1 既有 body-comp drop，homeclaw-builder）。
- in-app 體脂顯示。

## Capabilities

### New Capabilities
- `garmin-strength-export`：app 於 workout 結束自動匯出準確 set 資料成 `garmin-strength/v1` → SMB drop，供下游（NAS garmin-corrector）做 Garmin 既有 activity 的 set 校正。

### Modified Capabilities
（無。）
