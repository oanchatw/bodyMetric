package com.ian.bodytrack

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ian.bodytrack.analysis.Analysis
import com.ian.bodytrack.analysis.f1
import com.ian.bodytrack.analysis.f2
import com.ian.bodytrack.analysis.signed
import com.ian.bodytrack.data.AppDatabase
import com.ian.bodytrack.data.BodyComp
import com.ian.bodytrack.data.CustomExercise
import com.ian.bodytrack.data.ExercisePhoto
import com.ian.bodytrack.data.FrameProfile
import com.ian.bodytrack.data.InBodyField
import com.ian.bodytrack.data.InBodyRecord
import com.ian.bodytrack.data.ProgressPhoto
import com.ian.bodytrack.data.MeasureField
import com.ian.bodytrack.data.Measurement
import com.ian.bodytrack.data.Skinfold
import com.ian.bodytrack.data.SkinfoldSite
import com.ian.bodytrack.data.WorkoutSet
import com.ian.bodytrack.health.HealthConnectSync
import com.ian.bodytrack.io.Exporter
import com.ian.bodytrack.io.OmronCsv
import com.ian.bodytrack.workout.ExerciseCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = AppDatabase.get(app).dao()

    val measurements: StateFlow<List<Measurement>> =
        dao.measurements().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val skinfolds: StateFlow<List<Skinfold>> =
        dao.skinfolds().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val bodyComp: StateFlow<List<BodyComp>> =
        dao.bodyComp().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val frame: StateFlow<FrameProfile?> =
        dao.frame().stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val workoutSets: StateFlow<List<WorkoutSet>> =
        dao.workoutSets().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val customExercises: StateFlow<List<CustomExercise>> =
        dao.customExercises().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val exercisePhotos: StateFlow<List<ExercisePhoto>> =
        dao.exercisePhotos().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val progressPhotos: StateFlow<List<ProgressPhoto>> =
        dao.progressPhotos().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val inbody: StateFlow<List<InBodyRecord>> =
        dao.inbody().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()
    fun clearMessage() { _message.value = null }
    fun toast(msg: String) { _message.value = msg }

    init {
        viewModelScope.launch { seedIfEmpty() }
    }

    /** 第一次啟動時，填入目前已知的骨架值、目標 A 與已量過的數據。 */
    private suspend fun seedIfEmpty() {
        val existing = dao.frameOnce()
        if (existing != null) {
            if (existing.birthYear == null) dao.upsertFrame(existing.copy(birthYear = 1986))
            return
        }
        dao.upsertFrame(
            FrameProfile(
                heightCm = 183.0, wristCm = 17.0, ankleCm = 25.0, biacromialCm = 41.0, pelvisCm = null, birthYear = 1986,
                tWeight = 94.0, tBodyFat = 15.0, tFfm = 79.5, tWaist = 88.0, tChest = 112.0,
                tShoulderCirc = 130.0, tHip = 98.0, tArm = 42.0, tForearm = 32.5,
            )
        )
        if (dao.measurementsOnce().isEmpty()) {
            dao.insertMeasurements(
                listOf(
                    Measurement(
                        epochDay = LocalDate.of(2026, 11, 11).toEpochDay(),
                        chest = 108.0, shoulderCirc = 134.0, waistNavel = 116.0, waistMin = 105.0, hip = 103.0,
                        neck = 40.0, armFlexed = 38.0, forearm = 30.5, thigh = 70.0, calf = 43.0, bideltoid = 53.0,
                        note = "初始量測",
                    ),
                    Measurement(epochDay = LocalDate.of(2026, 11, 24).toEpochDay(), suprapubicPad = 4.0, note = "拉伸狀態"),
                    Measurement(epochDay = LocalDate.of(2026, 12, 2).toEpochDay(), chest = 107.0, waistNavel = 113.0),
                )
            )
        }
    }

    // ---------- 量測 ----------

    fun saveMeasurement(m: Measurement) = viewModelScope.launch {
        dao.upsertMeasurement(m)
        _message.value = "已儲存 ${LocalDate.ofEpochDay(m.epochDay)}"
    }

    fun deleteMeasurement(m: Measurement) = viewModelScope.launch { dao.deleteMeasurement(m) }

    fun saveSkinfold(s: Skinfold) = viewModelScope.launch {
        dao.upsertSkinfold(s)
        _message.value = "已儲存脂肪夾 ${LocalDate.ofEpochDay(s.epochDay)}"
    }

    fun deleteSkinfold(s: Skinfold) = viewModelScope.launch { dao.deleteSkinfold(s) }

    fun saveFrame(f: FrameProfile) = viewModelScope.launch {
        dao.upsertFrame(f)
        _message.value = "已更新骨架與目標"
    }

    // ---------- InBody ----------

    fun saveInBody(r: InBodyRecord) = viewModelScope.launch {
        dao.upsertInBody(r)
        _message.value = "已儲存 InBody ${LocalDate.ofEpochDay(r.epochDay)}"
    }

    fun deleteInBody(r: InBodyRecord) = viewModelScope.launch { dao.deleteInBody(r) }

    /** 拍照辨識 InBody 結果單，回傳預填值。 */
    suspend fun recognizeInBody(uri: Uri): Map<InBodyField, Double?>? = try {
        val lines = com.ian.bodytrack.io.InBodyOcr.recognize(getApplication<Application>(), uri)
        com.ian.bodytrack.io.InBodyOcr.parse(lines)
    } catch (e: Exception) {
        _message.value = "辨識失敗：${e.message}"
        null
    }

    // ---------- 進度照片 ----------

    fun addProgressPhoto(day: Long, angle: String, uri: Uri) = viewModelScope.launch {
        runCatching {
            getApplication<Application>().contentResolver
                .takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val existing = dao.progressPhotosOnce().firstOrNull { it.epochDay == day && it.angle == angle }
        dao.upsertProgressPhoto(ProgressPhoto(id = existing?.id ?: 0, epochDay = day, angle = angle, uri = uri.toString()))
    }

    fun deleteProgressPhoto(p: ProgressPhoto) = viewModelScope.launch { dao.deleteProgressPhoto(p) }

    // ---------- 重訓 ----------

    fun addSet(s: WorkoutSet) = viewModelScope.launch { dao.upsertSet(s) }
    fun deleteSet(s: WorkoutSet) = viewModelScope.launch { dao.deleteSet(s) }

    fun saveCustomExercise(e: CustomExercise) = viewModelScope.launch {
        dao.upsertCustomExercise(e)
        _message.value = "已新增動作：${e.nameZh}"
    }

    fun deleteCustomExercise(e: CustomExercise) = viewModelScope.launch { dao.deleteCustomExercise(e) }

    fun setPhoto(exerciseId: String, uri: Uri) = viewModelScope.launch {
        runCatching {
            getApplication<Application>().contentResolver
                .takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        dao.upsertPhoto(ExercisePhoto(exerciseId, uri.toString()))
    }

    fun removePhoto(exerciseId: String) = viewModelScope.launch { dao.deletePhoto(exerciseId) }

    // ---------- Health Connect ----------

    /** 讀取 Health Connect，跟 Omron CSV 同一時間（±3 分鐘）的資料會略過，避免重複。 */
    fun syncHealthConnect(fullYear: Boolean) = viewModelScope.launch {
        val ctx = getApplication<Application>()
        try {
            if (!HealthConnectSync.isAvailable(ctx)) {
                _message.value = "這台手機沒有可用的 Health Connect"
                return@launch
            }
            if (!HealthConnectSync.hasPermissions(ctx)) {
                _message.value = "請先授權 Health Connect 讀取權限"
                return@launch
            }
            val since = if (fullYear) {
                Instant.now().minus(365, ChronoUnit.DAYS)
            } else {
                dao.latestHealthConnectTimestamp()?.let { Instant.ofEpochMilli(it + 1) }
                    ?: Instant.now().minus(365, ChronoUnit.DAYS)
            }
            val fetched = HealthConnectSync.read(ctx, since)
            val existing = dao.bodyCompOnce().filter { it.source == null || it.source == "omron_csv" }.map { it.timestamp }
            val window = 3 * 60 * 1000L
            val fresh = fetched.filter { hc -> existing.none { abs(it - hc.timestamp) <= window } }
            dao.insertBodyComp(fresh)
            _message.value = "Health Connect：讀到 ${fetched.size} 筆，新增 ${fresh.size} 筆"
        } catch (e: Exception) {
            _message.value = "同步失敗：${e.message}"
        }
    }

    // ---------- 匯入 / 匯出 ----------

    private suspend fun readText(uri: Uri): String = withContext(Dispatchers.IO) {
        getApplication<Application>().contentResolver.openInputStream(uri)!!.use {
            it.readBytes().toString(Charsets.UTF_8)
        }
    }

    private suspend fun writeText(uri: Uri, text: String) = withContext(Dispatchers.IO) {
        getApplication<Application>().contentResolver.openOutputStream(uri, "wt")!!.use {
            // 加 BOM，Excel 開中文不會亂碼
            it.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
            it.write(text.toByteArray(Charsets.UTF_8))
        }
    }

    private fun export(uri: Uri, label: String, build: suspend () -> String) = viewModelScope.launch {
        runCatching { writeText(uri, build()) }
            .onSuccess { _message.value = "已匯出$label" }
            .onFailure { _message.value = "匯出失敗：${it.message}" }
    }

    fun importOmron(uri: Uri) = viewModelScope.launch {
        try {
            val (rows, skipped) = OmronCsv.parse(readText(uri))
            dao.insertBodyComp(rows.map { it.copy(source = "omron_csv") })
            _message.value = "匯入 ${rows.size} 筆 Omron 資料" + if (skipped > 0) "（略過 $skipped 列）" else ""
        } catch (e: Exception) {
            _message.value = "匯入失敗：${e.message}"
        }
    }

    fun exportMeasurementsCsv(uri: Uri) = export(uri, "皮尺量測 CSV") { Exporter.measurementsCsv(dao.measurementsOnce()) }
    fun exportSkinfoldCsv(uri: Uri) = export(uri, "脂肪夾 CSV") { Exporter.skinfoldCsv(dao.skinfoldsOnce(), dao.frameOnce()?.birthYear) }
    fun exportBodyCompCsv(uri: Uri) = export(uri, "體組成 CSV") { Exporter.bodyCompCsv(dao.bodyCompOnce()) }
    fun exportInBodyCsv(uri: Uri) = export(uri, "InBody CSV") { Exporter.inbodyCsv(dao.inbodyOnce()) }
    fun exportWorkoutCsv(uri: Uri) = export(uri, "重訓紀錄 CSV") { Exporter.workoutCsv(dao.workoutSetsOnce(), dao.customExercisesOnce()) }
    fun exportBackup(uri: Uri) = export(uri, "完整備份 JSON") {
        Exporter.backupJson(
            dao.frameOnce(), dao.measurementsOnce(), dao.bodyCompOnce(),
            dao.skinfoldsOnce(), dao.workoutSetsOnce(), dao.customExercisesOnce(), dao.exercisePhotosOnce(),
            dao.progressPhotosOnce(), dao.inbodyOnce(),
        )
    }

    fun importBackup(uri: Uri) = viewModelScope.launch {
        try {
            val b = Exporter.parseBackup(readText(uri).removePrefix("﻿"))
            b.frame?.let { dao.upsertFrame(it.copy(id = 1)) }
            dao.clearMeasurements(); dao.insertMeasurements(b.measurements)
            dao.clearBodyComp(); dao.insertBodyComp(b.bodyComp)
            dao.clearSkinfolds(); dao.insertSkinfolds(b.skinfolds)
            dao.clearSets(); dao.insertSets(b.workoutSets)
            dao.clearCustomExercises(); dao.insertCustomExercises(b.customExercises)
            dao.clearPhotos(); dao.insertPhotos(b.exercisePhotos)
            dao.clearProgressPhotos(); dao.insertProgressPhotos(b.progressPhotos)
            dao.clearInBody(); dao.insertInBody(b.inbody)
            _message.value = "已還原：量測 ${b.measurements.size}、脂肪夾 ${b.skinfolds.size}、體組成 ${b.bodyComp.size}、重訓 ${b.workoutSets.size} 組"
        } catch (e: Exception) {
            _message.value = "還原失敗：${e.message}"
        }
    }

    // ---------- 給 Claude 的分析摘要 ----------

    fun buildSummary(): String {
        val m = measurements.value
        val b = bodyComp.value
        val f = frame.value
        val sk = skinfolds.value
        val sets = workoutSets.value
        val custom = customExercises.value
        return buildString {
            appendLine("【體態追蹤摘要】產生日期 ${LocalDate.now()}（單位：公分、公斤）")
            f?.let {
                appendLine("骨架：身高 ${it.heightCm}、手腕 ${it.wristCm}、腳踝 ${it.ankleCm}、肩峰寬 ${it.biacromialCm}、骨盆寬 ${it.pelvisCm ?: "未量"}、肘寬 ${it.elbowCm ?: "未量"}、膝寬 ${it.kneeCm ?: "未量"}")
            }
            if (b.isNotEmpty()) {
                val w = Analysis.recentMean(b, { it.weight })
                val fat = Analysis.recentMean(b, { it.fatMass })
                val ffm = Analysis.recentMean(b, { it.ffm })
                val sm = Analysis.recentMean(b, { it.smKg })
                appendLine("體組成（最近 7 天早上平均）：體重 ${w?.f1()}、脂肪 ${fat?.f1()}、去脂 ${ffm?.f1()}、骨骼肌 ${sm?.f1()}")
                val end = Analysis.dailyBodyComp(b, true) { it.weight }.lastOrNull()?.x
                if (end != null) {
                    fun s(pick: (BodyComp) -> Double?) =
                        Analysis.slope(Analysis.dailyBodyComp(b, true, pick).filter { it.x > end - 21 })
                    listOf<Pair<String, (BodyComp) -> Double?>>(
                        "體重" to { it.weight }, "脂肪" to { it.fatMass }, "去脂" to { it.ffm }, "骨骼肌" to { it.smKg },
                    ).forEach { (name, pick) ->
                        s(pick)?.let { sl -> appendLine("  近 21 天$name：${sl.perWeek.signed(2)} ± ${sl.se.f2()} kg/週（n=${sl.n}）") }
                    }
                }
            }
            appendLine("皮尺（最近一次 / 第一次）：")
            for (field in MeasureField.entries) {
                val last = Analysis.latest(m, field.get) ?: continue
                val first = Analysis.first(m, field.get)
                append("  ${field.label}：${last.second.f1()}（${last.first}）")
                if (first != null && first.first != last.first) {
                    append(" ← ${first.second.f1()}（${first.first}），變化 ${(last.second - first.second).signed()}")
                }
                appendLine()
            }
            sk.lastOrNull()?.let { s ->
                appendLine("脂肪夾（${LocalDate.ofEpochDay(s.epochDay)}，cm）：" +
                    SkinfoldSite.entries.mapNotNull { site -> site.get(s)?.let { "${site.label} ${it.f1()}" } }.joinToString("、"))
                val age = f?.birthYear?.let { LocalDate.ofEpochDay(s.epochDay).year - it }
                if (age != null) {
                    Analysis.jp3(s, age)?.let { appendLine("  JP3 體脂 ${it.f1()}%") }
                    Analysis.jp7(s, age)?.let { appendLine("  JP7 體脂 ${it.f1()}%") }
                }
            }
            inbody.value.lastOrNull()?.let { r ->
                appendLine("InBody（${LocalDate.ofEpochDay(r.epochDay)}）：" +
                    InBodyField.entries.mapNotNull { f -> f.get(r)?.let { "${f.label} ${it.f1()}${f.unit}" } }.joinToString("、"))
            }
            if (sets.isNotEmpty()) {
                appendLine("重訓（近 28 天，各動作最佳推估 1RM 與總組數）：")
                val cutoff = LocalDate.now().toEpochDay() - 28
                sets.filter { it.epochDay > cutoff && !it.warmup }.groupBy { it.exerciseId }.forEach { (id, list) ->
                    val ex = ExerciseCatalog.find(id, custom)
                    val best = list.maxOf { Analysis.e1rm(it.weightKg, it.reps) }
                    appendLine("  ${ex?.zh ?: id}：${list.size} 組，最佳 1RM ${best.f1()} kg")
                }
            }
            appendLine()
            appendLine("完整數據請見匯出的 CSV / JSON。")
        }
    }
}
