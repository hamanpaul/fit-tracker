## 1. 純輸入模型 TDD

- [x] 1.1 先新增 `SetValueDraftTest`，涵蓋非負整數/小數、暫態空白與無效值、rest null/zero、步進器與 lb 單次換算，並捕捉預期 RED。
- [x] 1.2 實作最小 `SetValueDraft` parser/validator/stepper，使純 JVM tests 全綠。

## 2. Compose 與 persistence

- [x] 2.1 以最小 Compose UI test dependencies 新增 `EditValueTest`，先證明直接輸入/invalid confirm/cancel 在舊 UI 上 RED。
- [x] 2.2 將 `EditValue` 中央數值改為 numeric text fields，保留 `+/-`、error state、confirm gating 與既有 callback/navigation 契約。
- [x] 2.3 擴充 instrumented persistence coverage，驗證直接輸入的 nullable rest、zero rest 與 lb→kg 值經 repository 正確寫回 Room。

## 3. Review 與驗證

- [x] 3.1 執行 self-review 與 adversarial review，修正 findings 後重新 review。
- [x] 3.2 執行 JVM tests、debug build、AndroidTest build、實際 emulator instrumented suite 與手動輸入 smoke。
- [x] 3.3 更新 `CHANGELOG.md [Unreleased]`，確認未修改 Room schema、navigation/ViewModel、picker、delete、`VERSION`。

## 4. 收尾

- [x] 4.1 以 strict validation 驗證 OpenSpec，將所有實作 tasks 標記完成。
- [x] 4.2 使用官方 `openspec archive` 合併 spec delta，並驗證 archived specs。
- [x] 4.3 執行 policy baseline、檢查 scope/clean status，建立 zh-TW Conventional Commit；不 push、不開 PR。
