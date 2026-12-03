package com.ian.bodytrack.ui

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.ian.bodytrack.analysis.Pt
import java.time.LocalDate
import kotlin.math.max
import kotlin.math.min

/**
 * 簡單折線圖：原始點 + 移動平均線 + 目標水平線。
 * x 為 epochDay（可含小數）。
 */
@Composable
fun LineChart(
    raw: List<Pt>,
    smooth: List<Pt>,
    target: Double?,
    modifier: Modifier = Modifier,
    unit: String = "",
) {
    val primary = MaterialTheme.colorScheme.primary
    val outline = MaterialTheme.colorScheme.outlineVariant
    val onSurface = MaterialTheme.colorScheme.onSurfaceVariant
    val targetColor = Color(0xFF2F9E44)

    Canvas(modifier = modifier.fillMaxWidth().height(260.dp)) {
        if (raw.isEmpty()) return@Canvas
        val left = 48.dp.toPx()
        val right = 12.dp.toPx()
        val top = 12.dp.toPx()
        val bottom = 28.dp.toPx()
        val w = size.width - left - right
        val h = size.height - top - bottom

        val xs = raw.map { it.x }
        var xMin = xs.min()
        var xMax = xs.max()
        if (xMax - xMin < 1.0) { xMin -= 1; xMax += 1 }
        val ys = raw.map { it.y } + smooth.map { it.y } + listOfNotNull(target)
        var yMin = ys.min()
        var yMax = ys.max()
        val pad = max((yMax - yMin) * 0.08, 0.5)
        yMin -= pad; yMax += pad

        fun px(x: Double) = left + ((x - xMin) / (xMax - xMin) * w).toFloat()
        fun py(y: Double) = top + ((yMax - y) / (yMax - yMin) * h).toFloat()

        val textPaint = Paint().apply {
            color = onSurface.toArgb()
            textSize = 10.dp.toPx()
            isAntiAlias = true
        }

        // 水平格線與 y 軸標籤
        val ticks = 5
        for (i in 0..ticks) {
            val v = yMin + (yMax - yMin) * i / ticks
            val y = py(v)
            drawLine(outline, Offset(left, y), Offset(left + w, y), strokeWidth = 1f)
            drawContext.canvas.nativeCanvas.drawText(
                String.format(java.util.Locale.US, if (yMax - yMin < 10) "%.1f" else "%.0f", v),
                4.dp.toPx(), y + 4.dp.toPx(), textPaint,
            )
        }
        // x 軸日期（起、中、迄）
        listOf(xMin, (xMin + xMax) / 2, xMax).forEachIndexed { i, x ->
            val d = LocalDate.ofEpochDay(x.toLong())
            val label = "${d.year % 100}/${d.monthValue}/${d.dayOfMonth}"
            val tw = textPaint.measureText(label)
            val tx = when (i) { 0 -> px(x); 2 -> px(x) - tw; else -> px(x) - tw / 2 }
            drawContext.canvas.nativeCanvas.drawText(label, tx, size.height - 8.dp.toPx(), textPaint)
        }

        // 目標線
        target?.let {
            val y = py(it)
            drawLine(
                targetColor, Offset(left, y), Offset(left + w, y), strokeWidth = 2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f)),
            )
            drawContext.canvas.nativeCanvas.drawText(
                "目標 ${String.format(java.util.Locale.US, "%.1f", it)}$unit",
                left + 4.dp.toPx(), y - 4.dp.toPx(),
                Paint(textPaint).apply { color = targetColor.toArgb() },
            )
        }

        // 原始點
        raw.forEach { drawCircle(primary.copy(alpha = 0.35f), radius = 3.dp.toPx(), center = Offset(px(it.x), py(it.y))) }

        // 平滑線
        if (smooth.size >= 2) {
            val path = Path()
            smooth.forEachIndexed { i, p -> if (i == 0) path.moveTo(px(p.x), py(p.y)) else path.lineTo(px(p.x), py(p.y)) }
            drawPath(path, primary, style = Stroke(width = 2.5.dp.toPx()))
        } else if (raw.size >= 2) {
            val path = Path()
            raw.forEachIndexed { i, p -> if (i == 0) path.moveTo(px(p.x), py(p.y)) else path.lineTo(px(p.x), py(p.y)) }
            drawPath(path, primary, style = Stroke(width = 2.dp.toPx()))
        }
    }
}

/** 一個形狀的寬度（cm），null 代表沒有資料。 */
data class Outline(val shoulder: Double?, val chest: Double?, val waist: Double?, val hip: Double?)

/**
 * 正面身形示意圖：以肩、胸、腰、臀的推估寬度畫出輪廓，
 * 並畫出骨架（肩峰寬、骨盆寬）。多個輪廓疊在一起比較。
 */
@Composable
fun BodySilhouette(
    layers: List<Triple<String, Outline, Color>>,
    biacromial: Double?,
    pelvis: Double?,
    modifier: Modifier = Modifier,
) {
    val onSurface = MaterialTheme.colorScheme.onSurfaceVariant
    val boneColor = Color(0xFF868E96)
    Canvas(modifier = modifier.fillMaxWidth().height(340.dp)) {
        val maxCm = (layers.flatMap { listOfNotNull(it.second.shoulder, it.second.chest, it.second.waist, it.second.hip) } +
            listOfNotNull(biacromial, pelvis)).maxOrNull() ?: 55.0
        val scale = size.width * 0.62f / maxCm.toFloat()
        val cx = size.width / 2
        val yHead = size.height * 0.07f
        val yShoulder = size.height * 0.20f
        val yChest = size.height * 0.34f
        val yWaist = size.height * 0.60f
        val yHip = size.height * 0.78f
        val yBottom = size.height * 0.92f

        // 頭與頸
        drawCircle(boneColor.copy(alpha = 0.4f), radius = 9.5f * scale, center = Offset(cx, yHead + 4f), style = Stroke(2f))

        layers.forEach { (_, o, color) ->
            val pts = listOf(yShoulder to o.shoulder, yChest to o.chest, yWaist to o.waist, yHip to o.hip)
                .filter { it.second != null }
            if (pts.size < 2) return@forEach
            fun side(sign: Int): Path = Path().apply {
                // 從頸部出發，依序連到肩、胸、腰、臀
                moveTo(cx + sign * 6f * scale, yShoulder - 14f)
                pts.forEach { (y, wCm) ->
                    lineTo(cx + sign * (wCm!! / 2 * scale).toFloat(), y)
                }
                val last = pts.last()
                lineTo(cx + sign * (last.second!! / 2 * scale * 0.85).toFloat(), yBottom)
            }
            val dashed = color.alpha < 1f
            val effect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(14f, 10f)) else null
            val c = color.copy(alpha = 1f)
            drawPath(side(-1), c, style = Stroke(width = 3.dp.toPx(), pathEffect = effect))
            drawPath(side(1), c, style = Stroke(width = 3.dp.toPx(), pathEffect = effect))
        }

        // 骨架：肩峰寬與骨盆寬
        val bonePaint = Paint().apply { color = boneColor.toArgb(); textSize = 10.dp.toPx(); isAntiAlias = true }
        biacromial?.let {
            val half = (it / 2 * scale).toFloat()
            drawLine(boneColor, Offset(cx - half, yShoulder + 6f), Offset(cx + half, yShoulder + 6f), strokeWidth = 5f)
            drawCircle(boneColor, 6f, Offset(cx - half, yShoulder + 6f)); drawCircle(boneColor, 6f, Offset(cx + half, yShoulder + 6f))
            drawContext.canvas.nativeCanvas.drawText("肩峰 ${it}cm", cx - half, yShoulder + 26f, bonePaint)
        }
        pelvis?.let {
            val half = (it / 2 * scale).toFloat()
            drawLine(boneColor, Offset(cx - half, yHip - 18f), Offset(cx + half, yHip - 18f), strokeWidth = 5f)
            drawContext.canvas.nativeCanvas.drawText("骨盆 ${it}cm", cx - half, yHip - 26f, bonePaint)
        }
        // 脊椎
        drawLine(boneColor.copy(alpha = 0.5f), Offset(cx, yShoulder - 8f), Offset(cx, yHip), strokeWidth = 3f)

        // 圖例
        val legendPaint = Paint().apply { textSize = 11.dp.toPx(); isAntiAlias = true }
        layers.forEachIndexed { i, (name, _, color) ->
            legendPaint.color = color.copy(alpha = 1f).toArgb()
            drawContext.canvas.nativeCanvas.drawText("■ $name", 8f, size.height - 8f - i * 14.dp.toPx(), legendPaint)
        }
        legendPaint.color = onSurface.toArgb()
    }
}

@Suppress("unused")
private fun clamp(v: Float, lo: Float, hi: Float) = max(lo, min(hi, v))
