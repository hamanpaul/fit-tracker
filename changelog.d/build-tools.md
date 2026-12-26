---
type: security
scope: build
---
升級建置工具以消除已知漏洞警示（60 → 9 筆，全部在建置工具內，不影響 APK）：Gradle 9.9.4、Android Gradle Plugin 9.5.3、Kotlin 2.4.21、KSP 2.3.16；新版程式碼產生器不支援 Room 2.6.1，一併升到 2.8.5。資料庫結構不變，可直接覆蓋安裝。
