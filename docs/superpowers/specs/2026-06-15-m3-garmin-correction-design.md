# 設計：health-integrator M3 — 推送校正 Garmin Connect

- 日期：2026-06-15
- 狀態：Design（待 implementation plan）
- 專案：`health-integrator`（Android-first）
- 里程碑：**M3**（M1 體脂 sync、M2 重訓核心已 merge 進 main）

## 1. 背景與目標

使用者戴 Garmin 錶做重訓，錶會**自動記錄一筆 strength activity**，但它偵測的重量/組數**不一定正確**；而 M2 app 有**準確**的重量/次數/組。M3 把準確資料**推去校正 Garmin**，並一併把 Health Connect 的體脂推上 Garmin 體組成。校正後，現有 `garmin-sync-twice-daily`（GarminDB）會把 Garmin 讀回 canonical notes，自動閉環。

**目標**
- **A. 重訓 set 校正**：找到錶記的對應 strength activity → 用 app 的準確 重量/次數/組 **更新修正**它（非新增重複 activity）。
- **B. 體組成校正**：把 HC 的體重/體脂 **推上 Garmin Connect 體組成**。
- 伺服器端執行（NAS，複用 M1 傳輸 + 現有 Garmin 憑證），憑證不進 app。

**非目標**
- 不新增重複的 Garmin activity（只修正既有）。
- 不做 in-app 體脂顯示（本里程碑只推 Garmin）。
- 不在 app 端持有 Garmin 憑證。

## 2. 架構（producer / consumer，複用 M1 + NAS Garmin 憑證）

```
[App·health-integrator] workout 結束 → 自動匯出準確資料
    → SMB drop /volume4/1T-CLAW/clawed/inbox/garmin-strength/<id>.json
[App] 體脂沿用 M1 既有 body-comp drop（同一筆 → M1 寫 notes、M3 推 Garmin）
        │
        ▼  NAS 新 homeclaw-builder service: garmin-corrector
  A. 依時間配對錶記的 strength activity → python-garminconnect 改其 set（重量/次數/動作）
  B. python-garminconnect add_body_composition（HC 體脂 → Garmin 體組成）
        │
        ▼  現有 garmin-sync-twice-daily（GarminDB）把 Garmin 讀回 notes（自動閉環）
```

憑證留 NAS（沿用 GarminDB 的 `GarminConnectConfig.json` / `password_file`）。

## 3. A — 重訓 set 校正（主體，含風險）

- **配對**：strength drop 帶 workout 的 `startedAt`/`finishedAt`；service 查當日 Garmin strength activities，選與該時間窗**重疊**者。
- **編輯**：用 `python-garminconnect` 的 edit-exercise-sets 能力，改該 activity 的 set（重量/次數/動作）為 app 的準確值。
- **動作映射**：app 的 free-exercise-db 動作 → Garmin 動作分類法（`exercise_category` + `exercise_name`）。映到 Garmin 最接近的名稱；Garmin 無區分的變體（如握法/站坐/單雙手）collapse 到最近項。必備覆蓋見 §6。
- **找不到配對**（那次沒戴錶 / 查無重疊 activity）：**跳過 + 回報**，不新增。可設定。
- **冪等**：同一 workout 重送 → 以 drop 的 `record_uid` + 目標 activityId 去重，重複校正為等效覆蓋。

⚠️ **前置 feasibility spike（M3 最大不確定性）**：先讀 `python-garminconnect` 原始碼確認確切 edit-sets 方法與參數，並**對使用者真實 Garmin 帳號實測一次**（找 activity → 改一組 set → 驗證 Garmin 顯示）。spike 通過才展開 A 的完整實作；未過則先只做 B 並重新評估 A。

## 4. B — 體組成校正（小、確定）

- 用 `python-garminconnect.add_body_composition`（已知方法）把 HC 體重/體脂推上 Garmin。
- 沿用 M1 app 已 drop 的 body-comp 資料（同一筆：M1 ingester → notes；M3 garmin-corrector → Garmin）。
- 注意：推上 Garmin 後 GarminDB 也會把體脂讀回 notes（與 M1 直送 notes 部分重疊，靠日期 idempotent，無害）。
- B 不依賴 A 的 spike，可獨立先落地。

## 5. App 端改動（health-integrator）

- workout 結束（`finishWorkout`）→ **自動匯出**該 session（`exerciseId` / `setIndex` / `weightKg` / `reps` / `startedAt` / `finishedAt`）成 `garmin-strength/v1` JSON → 經 M1 既有 SMBJ writer 寫 SMB drop。
- 最小狀態：在 session/趨勢顯示「已匯出待 Garmin 校正」。
- 體脂無需 app 新改動（複用 M1 的 body-comp drop）。

## 6. 動作映射:必備覆蓋

app 動作 → Garmin 動作，**必須涵蓋**以下（其餘常用項目後續補充；未對到者 fallback 通用分類，仍帶重量/次數）：

- **深蹲系**：槓鈴深蹲、槓鈴頸前蹲(front squat)、啞鈴弓步蹲(單邊)、啞鈴保加利亞分腿蹲(單邊)、腿推機、腿屈伸/腿彎舉機(上抬/下壓)
- **硬舉系**：槓鈴硬舉、相撲硬舉、羅馬尼亞硬舉(RDL)、啞鈴單腿 RDL
- **划船系**：槓鈴划船(正握 & 反握)、單手啞鈴俯身划船、單槓(引體向上)、高位下拉機、反飛鳥機、cable 反飛鳥
- **胸推系**：槓鈴臥推、槓鈴上斜臥推、單手啞鈴臥推、雙手啞鈴臥推、伏地挺身、飛鳥機(蝴蝶機)、cable 飛鳥
- **肩系**：槓鈴站/坐姿肩推、雙手啞鈴站/坐姿肩推、單手啞鈴站/坐姿肩推、側平舉、俯身反向飛鳥、cable 面拉
- **臂系**：槓/啞鈴二頭彎舉(單/雙邊)、法式彎舉(臥姿三頭伸展,單/雙)、cable 二頭/三頭、牧師凳彎舉

映射表是 curated 資料(free-exercise-db id/name → Garmin `exercise_category`/`exercise_name`)；spike 後依 Garmin 實際可用名稱定案。

## 7. Drop payload schema（strength 匯出）

```json
{
  "schema": "garmin-strength/v1",
  "record_uid": "workout-<id>-<startedAt>",
  "started_at": 1750000000000,
  "finished_at": 1750003600000,
  "sets": [
    {"exercise_id": "Barbell_Squat", "set_index": 1, "weight_kg": 100.0, "reps": 5}
  ]
}
```

## 8. 測試
- 純邏輯(JVM 單元)：app 端 workout→drop 序列化;NAS 端的「時間窗配對」「動作映射表」為純函式可測。
- garmin-corrector service → homeclaw-builder service-local 測試(假 drop + mock garminconnect client)。
- Garmin 實推 = 整合,靠 §3 spike + 對真實帳號驗(無法純離線測,類似 M1 SMB e2e)。

## 9. 落點
- App 匯出 → `health-integrator`（複用 M1 SMBJ writer）。
- `garmin-corrector` service → `homeclaw-builder/services/`（依賴 NAS Garmin 憑證 + `python-garminconnect`）。

## 10. 待解細節（plan / spike 定案）
- `python-garminconnect` edit-exercise-sets 的確切方法/參數（spike 確認）。
- Garmin `exercise_category`/`exercise_name` 實際可用清單(spike 後對照 §6 定映射表)。
- 配對時間窗門檻(start 容忍幾分鐘)與多筆重疊時的選擇規則。
- body-comp 推 Garmin 與 M1 notes 路徑是否要去重/擇一(預設都留,idempotent)。

## 11. 決策紀錄
| # | 決策 | 選擇 |
|---|---|---|
| 1 | Garmin 推送位置 | 伺服器端 NAS（複用 M1 + 現有憑證） |
| 2 | 重訓 | 更新修正既有 activity（非新增），per-set 結構化 |
| 3 | 體脂 | 也推上 Garmin 體組成（add_body_composition） |
| 4 | 風險控管 | feasibility spike 先行；B（體脂）可獨立先落地 |
| 5 | 動作映射 | §6 必備清單 + 通用 fallback |
| 6 | 找不到配對 | 跳過 + 回報，不新增 |
| 7 | App 匯出 | workout 結束自動匯出（非手動） |
