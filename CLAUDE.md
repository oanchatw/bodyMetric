# CLAUDE.md — 體態追蹤（BodyTrack）

給之後協作的 Claude 看的專案說明。使用者：Ian（台灣，繁體中文）。回覆與 App 介面一律繁體中文。

## 專案是什麼
個人用 Android App，記錄並分析減脂與增肌進度：
- 皮尺、脂肪夾、InBody 770、進度照片
- Omron HBF-702T 體組成（CSV 匯入、Health Connect 同步）
- 重訓紀錄（內建動作庫＋動態示意圖＋三視角肌肉圖＋肌群資訊，英文可點擊發音）
- 柔術寢技對照（中文／日文／英文，男聲發音）
- 骨架分析（身形示意圖、骨架比例、Casey Butt 潛力、目標差距）
- 匯出 JSON／CSV 給 Claude 分析

使用者的手機是 Pixel 8（Android 14+，內建 Health Connect）。

## 技術棧與版本
- Kotlin 2.1.0、AGP 8.9.1、Gradle 8.11.1、JDK 17
- Jetpack Compose（BOM 2024.12.01 → material3 1.3.1）
- Room 2.6.1（KSP 2.1.0-1.0.29），kotlinx.serialization 1.7.3
- androidx.health.connect:connect-client 1.1.0
- ML Kit text-recognition-chinese 16.0.1（離線 OCR）
- minSdk 29、compileSdk 36、targetSdk 35
- 沒有其他第三方 UI/圖表函式庫：圖表、身形圖、動作示意圖都是自己用 Canvas 畫的

## 目錄結構（app/src/main/java/com/ian/bodytrack）
| 路徑 | 內容 |
|---|---|
| `MainActivity.kt` | 主題、底部 5 個分頁 |
| `MainViewModel.kt` | 所有狀態（StateFlow，Eagerly）、匯入匯出、Health Connect、OCR、初始資料 seed、文字摘要 |
| `data/Entities.kt` | Room 實體、欄位中繼資料 enum（MeasureField / SkinfoldSite / InBodyField）、Backup 結構 |
| `data/Database.kt` | DAO、`AppDatabase`、所有 Migration |
| `analysis/Analysis.kt` | 移動平均、回歸斜率、Butt 公式、Navy、FFMI、JP3/JP7、Epley 1RM、身形寬度換算 |
| `io/DataIO.kt` | Omron CSV 解析、各種 CSV／JSON 匯出 |
| `io/InBodyOcr.kt` | ML Kit 辨識 + 關鍵字規則解析 InBody 結果單 |
| `health/HealthConnectSync.kt` | 讀取體重、體脂、去脂體重、BMR |
| `workout/ExerciseCatalog.kt` | 肌肉、部位、器材 enum 與 44 個內建動作 |
| `workout/Figure.kt` | 角度式人體模型與動畫渲染（Pose / Equip / ExerciseFigure） |
| `workout/MuscleMap.kt` | 正面／背面／側面肌肉圖，主要紅、協同黃、拮抗綠＋編號 |
| `jiujitsu/Techniques.kt` | 柔術寢技（壓制技、絞技、關節技）中日英名稱與日文讀音 |
| `ui/` | 各分頁畫面：量測（皮尺、脂肪夾、InBody、照片）、重訓、圖表、骨架、資料 |

## 必須遵守的慣例
1. **單位一律公分、公斤，不做單位切換**（使用者明確要求）。脂肪夾也用公分輸入，公式內部 ×10 換成毫米。
2. **Room schema 變更**：一定要 `version + 1` 並新增 `Migration(n, n+1)`，SQL 欄位名稱、型別（REAL / INTEGER / TEXT）、NOT NULL、主鍵要與實體完全一致。**不要用 fallbackToDestructiveMigration**，使用者資料不能掉。避免用 SQL 保留字當欄位名（曾經把 `group`、`primary`、`view` 改名）。
3. 新增可匯出的資料表時，同步更新：`Backup`（給預設值以相容舊備份）、`Exporter`、`MainViewModel.exportBackup/importBackup`、`buildSummary`。
4. 新增量測欄位時，優先擴充對應的 enum（`MeasureField` 等），表單、圖表、匯出會自動跟上。
5. Kotlin 2.1：lambda 內不能用非區域的 `break/continue`（`?: continue` 只能在一般 for 迴圈裡）。
6. 器材圖片不抓網路圖（版權、離線），用 `Figure` 自己畫；使用者可附自己的照片。
7. 這個雲端環境連不到 Google Maven，**無法編譯**。改完程式要做嚴謹的靜態檢查（必要時用子代理審查），並請使用者在 Android Studio 編譯後回報錯誤。

## 使用者的目標與資料脈絡（分析匯出資料時用）
- 身高 183 cm，手腕 17 cm（尺骨莖突靠手掌側最細處；2026-12-03 重量，舊值 16 cm 量法不準）、腳踝 25 cm、肩峰寬 41 cm（骨盆寬尚待正確量測）。
- 目標 A（拿弓箭的參考對象）：體重 92–96 kg、體脂 13–17%、去脂體重 78–81 kg、上臂用力 41–43 cm、腰圍 86–90 cm、肩腰比約 1.45。目標 B 是天花板（去脂 85–90 kg，可能超出自然上限）。
- 階段目標 92 kg，之後在 88–92 kg 轉向增肌。
- 分析體組成時：Omron 只用早上 10 點前、看 7 日平均與 21 天回歸斜率（±SE），不要看單日。
- InBody 與 Omron 的去脂體重在同一天相差 < 1 kg，可互相校正；兩台機器的「骨骼肌」定義不同，不可直接比。

## 修改歷程
見 `docs/DEVLOG.md`。
