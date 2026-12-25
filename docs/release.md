# 正式版簽章與發行

## 簽章金鑰

Android 只接受同一把金鑰簽的更新，所以每個正式版都用同一把。它的指紋（公開資訊）寫在 `scripts/android-release.py` 的 `SIGNER_SHA256`。

金鑰與密碼放在 repo 外的 `~/.config/fit-tracker/`，不可提交：

- `release.keystore`：金鑰。
- `signing.properties`：`storeFile`（相對於本檔）、`storePassword`、`keyAlias`、`keyPassword`。

要在另一台電腦發行，就把整個資料夾複製過去。**金鑰遺失後無法重建**，使用者只能先匯出紀錄、移除重裝，因此要另存一份備份。

沒有 `signing.properties` 時，`:app:assembleRelease` 只產出裝不上去的未簽章 APK，不會改用別把金鑰。

## 發行步驟

1. 以 release PR 更新 `VERSION` 與 `CHANGELOG.md`，合併到 `main`。`versionCode` 由 `VERSION` 換算（0.0.5 → 500、0.0.5-fix.1 → 501），每段最多 99。
2. 在合併後的乾淨 `main` 上建置：

   ```bash
   python3 scripts/android-release.py build <輸出目錄>
   ```

   程式會檢查原始碼已提交、版號比所有已發行的 tag 新，再檢查簽章、套件名稱、版號、非 debug 版與沒有網路權限，全部符合才輸出 `fit-tracker-<版本>.apk`、`SHA256SUMS.txt` 與 `SOURCE.txt`。
3. 用這個 APK 覆蓋安裝上一版，確認紀錄仍在。
4. 建立 annotated tag `v<版本>` 並推送，再以三個檔案建立 GitHub Release。
5. 下載公開的 APK 核對：

   ```bash
   python3 scripts/android-release.py verify fit-tracker-<版本>.apk
   ```

測試用 APK 不放 GitHub Release。
