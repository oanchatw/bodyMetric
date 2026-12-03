package com.ian.bodytrack.analysis

import com.ian.bodytrack.data.BodyComp
import com.ian.bodytrack.data.FrameProfile
import com.ian.bodytrack.data.Measurement
import com.ian.bodytrack.data.Skinfold
import com.ian.bodytrack.io.TAIPEI
import java.time.Instant
import java.time.LocalDate
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sqrt

/** 時間序列的一個點：x = epochDay（可含小數）。 */
data class Pt(val x: Double, val y: Double)

data class Slope(val perWeek: Double, val se: Double, val n: Int)

object Analysis {

    // ---------- 時間序列工具 ----------

    /** 過去 N 個有效值的移動平均（不是固定時間窗）。 */
    fun movingAverage(points: List<Pt>, n: Int): List<Pt> =
        points.mapIndexed { i, p ->
            val from = (i - n + 1).coerceAtLeast(0)
            Pt(p.x, points.subList(from, i + 1).map { it.y }.average())
        }

    /** 線性回歸斜率（每週）與標準誤。 */
    fun slope(points: List<Pt>): Slope? {
        if (points.size < 3) return null
        val xm = points.map { it.x }.average()
        val ym = points.map { it.y }.average()
        val sxx = points.sumOf { (it.x - xm).pow(2) }
        if (sxx == 0.0) return null
        val b = points.sumOf { (it.x - xm) * (it.y - ym) } / sxx
        val a = ym - b * xm
        val rss = points.sumOf { (it.y - (a + b * it.x)).pow(2) }
        val se = sqrt(rss / (points.size - 2) / sxx)
        return Slope(b * 7, se * 7, points.size)
    }

    fun bodyCompDay(b: BodyComp): Double =
        Instant.ofEpochMilli(b.timestamp).atZone(TAIPEI).let {
            it.toLocalDate().toEpochDay() + it.hour / 24.0 + it.minute / 1440.0
        }

    /** 依日期彙整 Omron（同一天取平均）；morningOnly 只取 10 點前。 */
    fun dailyBodyComp(list: List<BodyComp>, morningOnly: Boolean, pick: (BodyComp) -> Double?): List<Pt> =
        list.filter {
            !morningOnly || Instant.ofEpochMilli(it.timestamp).atZone(TAIPEI).hour < 10
        }.groupBy {
            Instant.ofEpochMilli(it.timestamp).atZone(TAIPEI).toLocalDate().toEpochDay()
        }.mapNotNull { (day, items) ->
            val vals = items.mapNotNull(pick)
            if (vals.isEmpty()) null else Pt(day.toDouble(), vals.average())
        }.sortedBy { it.x }

    fun measurementSeries(list: List<Measurement>, pick: (Measurement) -> Double?): List<Pt> =
        list.mapNotNull { m -> pick(m)?.let { Pt(m.epochDay.toDouble(), it) } }

    /** 各欄位最近一次有值的量測。 */
    fun latest(list: List<Measurement>, pick: (Measurement) -> Double?): Pair<LocalDate, Double>? =
        list.lastOrNull { pick(it) != null }?.let { LocalDate.ofEpochDay(it.epochDay) to pick(it)!! }

    fun first(list: List<Measurement>, pick: (Measurement) -> Double?): Pair<LocalDate, Double>? =
        list.firstOrNull { pick(it) != null }?.let { LocalDate.ofEpochDay(it.epochDay) to pick(it)!! }

    /** 最近 7 天（以最後一天為基準）的早上平均體組成。 */
    fun recentMean(list: List<BodyComp>, pick: (BodyComp) -> Double?, days: Int = 7): Double? {
        val pts = dailyBodyComp(list, true, pick).ifEmpty { dailyBodyComp(list, false, pick) }
        if (pts.isEmpty()) return null
        val end = pts.last().x
        return pts.filter { it.x > end - days }.map { it.y }.average()
    }

    // ---------- 骨架與潛力 ----------

    fun frameClass(heightCm: Double, wristCm: Double): Pair<Double, String> {
        val r = heightCm / wristCm
        val label = when {
            r > 10.4 -> "小骨架"
            r >= 9.6 -> "中骨架"
            else -> "大骨架"
        }
        return r to label
    }

    /**
     * 肘寬（肱骨內外上髁寬）判骨架：大都會人壽 1983 男性表。
     * 原表身高含 1 吋鞋跟，這裡已換成赤腳身高；回傳中骨架範圍（cm）與判定。
     */
    fun elbowFrame(heightCm: Double, elbowCm: Double): Pair<ClosedFloatingPointRange<Double>, String> {
        val inch = 2.54
        val medium = when {
            heightCm < 160.0 -> 2.5 * inch..2.875 * inch
            heightCm < 170.2 -> 2.625 * inch..2.875 * inch
            heightCm < 180.3 -> 2.75 * inch..3.0 * inch
            heightCm < 190.5 -> 2.75 * inch..3.125 * inch
            else -> 2.875 * inch..3.25 * inch
        }
        val label = when {
            elbowCm < medium.start -> "小骨架"
            elbowCm <= medium.endInclusive -> "中骨架"
            else -> "大骨架"
        }
        return medium to label
    }

    /** 骨盆寬（髂嵴骨骼）是否像骨頭而非軟組織。 */
    fun pelvisPlausible(pelvisCm: Double?): Boolean = pelvisCm != null && pelvisCm in 24.0..36.0

    fun shoulderPelvisLabel(ratio: Double): String = when {
        ratio >= 1.40 -> "男性特徵明顯（≥1.40）"
        ratio >= 1.35 -> "典型男性（1.35–1.40）"
        ratio >= 1.30 -> "偏中性（1.30–1.35）"
        else -> "接近女性範圍（<1.30）"
    }

    data class ButtPotential(
        val lbm10: Double, val lbm15: Double,
        val arm: Double, val forearm: Double, val chest: Double,
        val neck: Double, val thigh: Double, val calf: Double,
    )

    /** Casey Butt 自然增肌潛力公式（輸入 cm，輸出 cm / kg）。 */
    fun butt(heightCm: Double, wristCm: Double, ankleCm: Double): ButtPotential {
        val h = heightCm / 2.54
        val w = wristCm / 2.54
        val a = ankleCm / 2.54
        fun lbm(bf: Double) = h.pow(1.5) * (sqrt(w) / 22.6670 + sqrt(a) / 17.0104) * (bf / 224 + 1) * 0.45359237
        return ButtPotential(
            lbm10 = lbm(10.0), lbm15 = lbm(15.0),
            arm = (1.1709 * w + 0.1350 * h) * 2.54,
            forearm = (0.950 * w + 0.1041 * h) * 2.54,
            chest = (1.6817 * w + 1.3759 * a + 0.3314 * h) * 2.54,
            neck = (1.1424 * w + 0.1474 * h) * 2.54,
            thigh = (1.4597 * a + 0.1987 * h) * 2.54,
            calf = (0.9015 * a + 0.1046 * h) * 2.54,
        )
    }

    /** 美國海軍公式（男性），輸入 cm。 */
    fun navyBodyFat(waistCm: Double, neckCm: Double, heightCm: Double): Double? {
        val diff = (waistCm - neckCm) / 2.54
        if (diff <= 0) return null
        return 86.010 * log10(diff) - 70.041 * log10(heightCm / 2.54) + 36.76
    }

    fun ffmi(ffmKg: Double, heightCm: Double): Double = ffmKg / (heightCm / 100).pow(2)

    fun ffmiNormalized(ffmKg: Double, heightCm: Double): Double =
        ffmi(ffmKg, heightCm) + 6.1 * (1.8 - heightCm / 100)

    fun shoulderWaistLabel(r: Double): String = when {
        r < 1.2 -> "O/H 型"
        r < 1.3 -> "一般"
        r < 1.4 -> "開始有 V 型"
        r < 1.5 -> "明顯 V 型"
        r < 1.6 -> "很明顯的倒三角"
        else -> "黃金比例附近"
    }

    // ---------- 脂肪夾（輸入 cm，公式內換算成 mm） ----------

    fun sum3(s: Skinfold): Double? =
        if (s.chest != null && s.abdomen != null && s.thigh != null) s.chest + s.abdomen + s.thigh else null

    fun sum7(s: Skinfold): Double? {
        val v = listOf(s.chest, s.abdomen, s.thigh, s.triceps, s.subscapular, s.suprailiac, s.midaxillary)
        return if (v.all { it != null }) v.sumOf { it!! } else null
    }

    private fun siri(bd: Double) = 495.0 / bd - 450.0

    /** Jackson-Pollock 3 點（男性：胸、腹、大腿），回傳體脂 %。 */
    fun jp3(s: Skinfold, age: Int): Double? = sum3(s)?.let { cm ->
        val mm = cm * 10
        siri(1.10938 - 0.0008267 * mm + 0.0000016 * mm * mm - 0.0002574 * age)
    }

    /** Jackson-Pollock 7 點（男性），回傳體脂 %。 */
    fun jp7(s: Skinfold, age: Int): Double? = sum7(s)?.let { cm ->
        val mm = cm * 10
        siri(1.112 - 0.00043499 * mm + 0.00000055 * mm * mm - 0.00028826 * age)
    }

    // ---------- 重訓 ----------

    /** Epley 推估 1RM；1 下即為重量本身。 */
    fun e1rm(weight: Double, reps: Int): Double = if (reps <= 1) weight else weight * (1 + reps / 30.0)

    // ---------- 身形示意圖用的寬度換算 ----------
    // 由圍度推算正面寬度的經驗係數（成年男性近似值）
    const val K_SHOULDER = 0.395
    const val K_CHEST = 0.33
    const val K_WAIST = 0.36
    const val K_HIP = 0.36

    data class Silhouette(
        val shoulder: Double?, val chest: Double?, val waist: Double?, val hip: Double?,
    )

    fun silhouetteFrom(m: List<Measurement>, upToIndexInclusive: Int? = null): Silhouette {
        val list = if (upToIndexInclusive == null) m else m.take(upToIndexInclusive + 1)
        val bideltoid = latest(list) { it.bideltoid }?.second
        val shoulderCirc = latest(list) { it.shoulderCirc }?.second
        return Silhouette(
            shoulder = bideltoid ?: shoulderCirc?.times(K_SHOULDER),
            chest = latest(list) { it.chest }?.second?.times(K_CHEST),
            waist = latest(list) { it.waistNavel }?.second?.times(K_WAIST),
            hip = latest(list) { it.hip }?.second?.times(K_HIP),
        )
    }

    fun firstSilhouette(m: List<Measurement>): Silhouette = Silhouette(
        shoulder = first(m) { it.bideltoid }?.second ?: first(m) { it.shoulderCirc }?.second?.times(K_SHOULDER),
        chest = first(m) { it.chest }?.second?.times(K_CHEST),
        waist = first(m) { it.waistNavel }?.second?.times(K_WAIST),
        hip = first(m) { it.hip }?.second?.times(K_HIP),
    )

    fun targetSilhouette(f: FrameProfile?): Silhouette = Silhouette(
        shoulder = f?.tShoulderCirc?.times(K_SHOULDER),
        chest = f?.tChest?.times(K_CHEST),
        waist = f?.tWaist?.times(K_WAIST),
        hip = f?.tHip?.times(K_HIP),
    )
}

fun Double.f1(): String = String.format(java.util.Locale.US, "%.1f", this)
fun Double.f2(): String = String.format(java.util.Locale.US, "%.2f", this)
fun Double.signed(d: Int = 1): String = String.format(java.util.Locale.US, "%+.${d}f", this)
