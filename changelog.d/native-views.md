---
type: perf
scope: training
---
畫面由 Jetpack Compose 改為 Android 內建 View，外觀與操作流程不變，降低記憶體用量並縮短啟動時間。月曆在第一個 frame 就畫完整；停止操作後釋放 SQLite 快取與垃圾。拖曳改期改用系統拖放，以手指放開的位置決定日期。修正訓練在別處結束後，詳情頁仍顯示修改按鈕。（OpenSpec `native-views`）
