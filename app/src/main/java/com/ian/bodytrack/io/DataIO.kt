package com.ian.bodytrack.io

import com.ian.bodytrack.data.Backup
import com.ian.bodytrack.data.BodyComp
import com.ian.bodytrack.data.FrameProfile
import com.ian.bodytrack.data.MeasureField
import com.ian.bodytrack.data.Measurement
import com.ian.bodytrack.data.CustomExercise
import com.ian.bodytrack.data.ExercisePhoto
import com.ian.bodytrack.data.Skinfold
import com.ian.bodytrack.data.InBodyField
import com.ian.bodytrack.data.InBodyRecord
import com.ian.bodytrack.data.ProgressPhoto
import com.ian.bodytrack.data.SkinfoldSite
import com.ian.bodytrack.data.WorkoutSet
import com.ian.bodytrack.workout.ExerciseCatalog
import com.ian.bodytrack.analysis.Analysis
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

val TAIPEI: ZoneId = ZoneId.of("Asia/Taipei")
private val OMRON_FMT = DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm")
private val OUT_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

val json = Json {
    prettyPrint = true
    ignoreUnknownKeys = true
    encodeDefaults = true
}

/** 解析一行簡單 CSV（支援雙引號欄位）。 */
private fun splitCsvLine(line: String): List<String> {
    val out = mutableListOf<String>()
    val sb = StringBuilder()
    var inQuotes = false
    var i = 0
    while (i < line.length) {
        val c = line[i]
        when {
            c == '"' && inQuotes && i + 1 < line.length && line[i + 1] == '"' -> { sb.append('"'); i++ }
            c == '"' -> inQuotes = !inQuotes
            c == ',' && !inQuotes -> { out.add(sb.toString()); sb.setLength(0) }
            else -> sb.append(c)
        }
        i++
    }
    out.add(sb.toString())
    return out.map { it.trim() }
}

/** 把欄位名稱正規化：去 BOM、全形括號轉半形、去空白、轉小寫。 */
private fun norm(s: String): String =
    s.replace("﻿", "")
        .replace('（', '(').replace('）', ')')
        .replace(" ", "")
        .lowercase(Locale.ROOT)

object OmronCsv {
    /** 回傳 (成功匯入的資料, 略過的列數)。 */
    fun parse(text: String): Pair<List<BodyComp>, Int> {
        val lines = text.lines().filter { it.isNotBlank() }
        if (lines.isEmpty()) return emptyList<BodyComp>() to 0
        val header = splitCsvLine(lines.first()).map(::norm)
        fun idx(name: String) = header.indexOf(norm(name))

        val iDate = idx("Measurement Date")
        val iWeight = idx("Weight(kg)")
        require(iDate >= 0 && iWeight >= 0) { "找不到 Measurement Date 或 Weight(kg) 欄位，請確認是 Omron 匯出的 CSV" }

        val cols = mapOf(
            "bf" to idx("Body Fat(%)"),
            "fat" to idx("Body fat mass(kg)"),
            "vis" to idx("Visceral Fat"),
            "rmr" to idx("Resting Metabolism(kcal)"),
            "smp" to idx("Skeletal Muscle(%)"),
            "smk" to idx("Skeletal muscle mass(kg)"),
            "sma" to idx("Skeletal Muscle(ARMS)(%)"),
            "smt" to idx("Skeletal Muscle(TRUNK)(%)"),
            "sml" to idx("Skeletal Muscle(LEGS)(%)"),
            "sc" to idx("Subcutaneous fat(%)"),
            "sca" to idx("Subcutaneous fat(ARMS)(%)"),
            "sct" to idx("Subcutaneous fat(TRUNK)(%)"),
            "scl" to idx("Subcutaneous fat(LEGS)(%)"),
            "bmi" to idx("BMI"),
        )

        var skipped = 0
        val result = mutableListOf<BodyComp>()
        for (line in lines.drop(1)) {
            val f = splitCsvLine(line)
            fun d(key: String): Double? = cols[key]?.takeIf { it >= 0 && it < f.size }?.let { f[it].toDoubleOrNull() }
            try {
                val ts = LocalDateTime.parse(f[iDate], OMRON_FMT).atZone(TAIPEI).toInstant().toEpochMilli()
                val w = f[iWeight].toDoubleOrNull()
                if (w == null) {
                    skipped++
                    continue
                }
                result += BodyComp(
                    timestamp = ts, weight = w,
                    bodyFatPct = d("bf"), fatMass = d("fat"), visceral = d("vis"), rmr = d("rmr"),
                    smPct = d("smp"), smKg = d("smk"), smArms = d("sma"), smTrunk = d("smt"), smLegs = d("sml"),
                    subcutPct = d("sc"), subcutArms = d("sca"), subcutTrunk = d("sct"), subcutLegs = d("scl"),
                    bmi = d("bmi"),
                )
            } catch (e: Exception) {
                skipped++
            }
        }
        return result to skipped
    }
}

private fun Double?.csv(): String = this?.let { String.format(Locale.US, "%.2f", it) } ?: ""

object Exporter {
    fun measurementsCsv(list: List<Measurement>): String = buildString {
        append("date,")
        append(MeasureField.entries.joinToString(",") { it.key })
        append(",note\n")
        for (m in list) {
            append(LocalDate.ofEpochDay(m.epochDay).toString()).append(',')
            append(MeasureField.entries.joinToString(",") { it.get(m).csv() })
            append(',').append("\"").append((m.note ?: "").replace("\"", "\"\"")).append("\"\n")
        }
    }

    fun bodyCompCsv(list: List<BodyComp>): String = buildString {
        append("datetime,weight_kg,body_fat_pct,fat_mass_kg,ffm_kg,visceral,rmr_kcal,sm_pct,sm_kg,sm_arms_pct,sm_trunk_pct,sm_legs_pct,subcut_pct,subcut_arms_pct,subcut_trunk_pct,subcut_legs_pct,bmi,source\n")
        for (b in list) {
            val dt = LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(b.timestamp), TAIPEI).format(OUT_FMT)
            append(listOf(
                dt, b.weight.csv(), b.bodyFatPct.csv(), b.fatMass.csv(), b.ffm.csv(), b.visceral.csv(), b.rmr.csv(),
                b.smPct.csv(), b.smKg.csv(), b.smArms.csv(), b.smTrunk.csv(), b.smLegs.csv(),
                b.subcutPct.csv(), b.subcutArms.csv(), b.subcutTrunk.csv(), b.subcutLegs.csv(), b.bmi.csv(),
                b.source ?: "omron_csv",
            ).joinToString(","))
            append('\n')
        }
    }

    /** 脂肪夾 CSV（cm），附上 JP3 / JP7 體脂。 */
    fun skinfoldCsv(list: List<Skinfold>, birthYear: Int?): String = buildString {
        append("date,")
        append(SkinfoldSite.entries.joinToString(",") { it.key + "_cm" })
        append(",sum3_cm,jp3_bf_pct,sum7_cm,jp7_bf_pct,note\n")
        for (s in list) {
            val age = birthYear?.let { LocalDate.ofEpochDay(s.epochDay).year - it }
            append(LocalDate.ofEpochDay(s.epochDay).toString()).append(',')
            append(SkinfoldSite.entries.joinToString(",") { it.get(s).csv() })
            append(',').append(Analysis.sum3(s).csv())
            append(',').append(age?.let { Analysis.jp3(s, it) }.csv())
            append(',').append(Analysis.sum7(s).csv())
            append(',').append(age?.let { Analysis.jp7(s, it) }.csv())
            append(',').append("\"").append((s.note ?: "").replace("\"", "\"\"")).append("\"\n")
        }
    }

    /** 重訓 CSV：每組一列，附推估 1RM（Epley）。 */
    fun workoutCsv(sets: List<WorkoutSet>, custom: List<CustomExercise>): String = buildString {
        append("date,exercise_id,name_zh,name_en,muscle_group,equipment,set_no,weight_kg,reps,rir,warmup,est_1rm_kg,volume_kg,note\n")
        sets.groupBy { it.epochDay to it.exerciseId }.forEach { (key, group) ->
            val ex = ExerciseCatalog.find(key.second, custom)
            group.sortedBy { it.createdAt }.forEachIndexed { i, w ->
                append(listOf(
                    LocalDate.ofEpochDay(w.epochDay).toString(), w.exerciseId,
                    "\"${ex?.zh ?: ""}\"", "\"${ex?.en ?: ""}\"", ex?.group?.zh ?: "", ex?.equip?.zh ?: "",
                    (i + 1).toString(), w.weightKg.csv(), w.reps.toString(), w.rir?.toString() ?: "",
                    if (w.warmup) "1" else "0", Analysis.e1rm(w.weightKg, w.reps).csv(), (w.weightKg * w.reps).csv(),
                    "\"${(w.note ?: "").replace("\"", "\"\"")}\"",
                ).joinToString(","))
                append('\n')
            }
        }
    }

    fun inbodyCsv(list: List<InBodyRecord>): String = buildString {
        append("date,")
        append(InBodyField.entries.joinToString(",") { it.key })
        append(",note\n")
        for (r in list) {
            append(LocalDate.ofEpochDay(r.epochDay).toString()).append(',')
            append(InBodyField.entries.joinToString(",") { it.get(r).csv() })
            append(',').append("\"").append((r.note ?: "").replace("\"", "\"\"")).append("\"\n")
        }
    }

    fun backupJson(
        frame: FrameProfile?, m: List<Measurement>, b: List<BodyComp>,
        skinfolds: List<Skinfold>, sets: List<WorkoutSet>, custom: List<CustomExercise>, photos: List<ExercisePhoto>,
        progress: List<ProgressPhoto>, inbody: List<InBodyRecord>,
    ): String =
        json.encodeToString(
            Backup.serializer(),
            Backup(
                exportedAt = LocalDateTime.now(TAIPEI).format(OUT_FMT), frame = frame, measurements = m, bodyComp = b,
                skinfolds = skinfolds, workoutSets = sets, customExercises = custom, exercisePhotos = photos,
                progressPhotos = progress, inbody = inbody,
            ),
        )

    fun parseBackup(text: String): Backup = json.decodeFromString(Backup.serializer(), text)
}
