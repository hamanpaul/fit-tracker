---
type: build
scope: release
---
正式版固定用同一把金鑰簽署，並由 `scripts/android-release.py` 檢查後才產出，之後的版本都能直接覆蓋更新。`versionCode` 改由 `VERSION` 換算並逐版遞增，升級後不能直接裝回舊版。測試版改為獨立的 App（`.debug`），裝置測試不會再刪掉正式版的紀錄。
