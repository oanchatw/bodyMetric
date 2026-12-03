# bodyMetric — 體態追蹤（BodyTrack）v3

Kotlin + Jetpack Compose + Room 的 Android App。單位一律公分、公斤。

## 編譯與安裝
1. 用 Android Studio（Ladybug 2024.2 以上）開啟這個資料夾，等 Gradle Sync 完成。
2. Pixel 8 開 USB 偵錯後按 Run，或 Build > Build APK(s) 後側載。
3. 若 Gradle 提示某個函式庫需要更高的 compileSdk，把 app/build.gradle.kts 的 compileSdk 改成提示的版本（並依提示升級 AGP）。

minSdk 29、targetSdk 35；資料庫 v3（可從 v1、v2 自動升級）。

## 五個分頁
- **量測**
  - 皮尺：兩處腰圍＋腹部最突出處、胸、肩、臀、頸、三角肌寬、上臂（用力／放鬆）、前臂、大腿、小腿、恥骨上脂肪墊。
  - 脂肪夾：胸、腹、大腿、三頭、肩胛下、髂骨上、腋中線、恥骨上（公分輸入），自動算 JP3／JP7 體脂（需在骨架頁填出生年）。
  - InBody（770）：主要指標、水分與成分、分段肌肉／脂肪；可從結果單照片離線辨識（ML Kit），預填後逐欄核對再存。
  - 照片：正面／側面／背面進度照，第一次 vs 最近一次並排；可多選分享。
- **重訓**：44 個內建動作（胸、背、肩、手臂、腿臀、核心），中英文名稱、器材、動態示意圖、主要／協同／拮抗肌群與動作要點；可附器材照片、自訂動作。每組記錄重量、次數、RIR、熱身；顯示近 7 天各肌群有效組數、每個動作的推估 1RM 進步曲線。
- **圖表**：Omron／Health Connect 體組成、皮尺、脂肪夾、InBody 各指標的曲線，附趨勢與到達目標的推算。
- **骨架**：身形示意圖（第一次／目前／目標 A）、骨架判讀、FFMI、Navy 體脂、肩腰比、腰圍÷身高、Casey Butt 潛力與目標差距。
- **資料**：Health Connect 同步（OMRON connect、Google Fit、Pixel Watch 有寫入的話）、Omron CSV 匯入；匯出完整備份 JSON 與各類 CSV；複製／分享文字摘要。

## 給 Claude 分析
- 數據：匯出「完整備份 JSON」。
- 照片：JSON 只記錄照片在手機上的位置，要給 Claude 看照片，請在「量測 → 照片」多選後分享。
