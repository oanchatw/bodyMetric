package com.ian.bodytrack.workout

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.cos
import kotlin.math.sin

/**
 * 動作示意圖的姿勢（以角度描述的簡化人體）。
 * 座標系：0–100 的方框，y 向上；角度 0° = 向右，90° = 向上。
 * side view：單側肢體；front view：左右對稱（以軀幹為中線鏡像）。
 */
data class Pose(
    val hipX: Float, val hipY: Float,
    val torso: Float,
    val upperArm: Float, val foreArm: Float,
    val thigh: Float, val shin: Float,
    /** 手掌方向（腕屈／腕伸動作才需要） */
    val hand: Float? = null,
    /** 腳掌方向（預設水平） */
    val foot: Float = 0f,
    /** 第二隻腿（側面圖的弓步、走路） */
    val thigh2: Float? = null, val shin2: Float? = null,
    /** 聳肩：肩膀上移量 */
    val lift: Float = 0f,
)

/** 固定器材與附著在身體上的器材。 */
sealed class Equip {
    data class Line(val x1: Float, val y1: Float, val x2: Float, val y2: Float, val width: Float = 2.5f) : Equip()
    data class Box(val x: Float, val y: Float, val w: Float, val h: Float) : Equip()
    data class Floor(val y: Float) : Equip()
    /** 槓鈴（側面看是槓片） */
    object Barbell : Equip()
    object Dumbbell : Equip()
    object Handle : Equip()
    /** 從錨點連到手的纜繩 */
    data class Cable(val ax: Float, val ay: Float) : Equip()
    /** 從錨點連到兩手中點的纜繩（正面下拉） */
    data class CenterCable(val ax: Float, val ay: Float) : Equip()
    /** 兩手之間的橫槓（正面） */
    object BarAcross : Equip()
    /** 機械臂：從轉軸連到手 */
    data class Lever(val px: Float, val py: Float) : Equip()
    /** 腳踝滾筒（腿伸、腿彎舉） */
    data class AnkleRoller(val px: Float, val py: Float) : Equip()
    /** 腳踏板（腿推），angle 為板面方向 */
    data class FootPlate(val angle: Float, val len: Float = 16f) : Equip()
    /** 背在肩上的槓鈴（深蹲） */
    object BarOnBack : Equip()
    /** 放在髖部的槓鈴（臀推） */
    object BarOnHip : Equip()
}

class Figure(val front: Boolean, val a: Pose, val b: Pose, val equips: List<Equip>)

private const val L_TORSO = 30f
private const val L_NECK = 5f
private const val R_HEAD = 5.5f
private const val L_UA = 15f
private const val L_FA = 14f
private const val L_TH = 21f
private const val L_SH = 20f
private const val L_FOOT = 6f
private const val L_HAND = 4.5f
private const val SHOULDER_HALF = 9f
private const val HIP_HALF = 5f

private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t
private fun lerpN(a: Float?, b: Float?, t: Float): Float? = if (a != null && b != null) lerp(a, b, t) else a ?: b

fun Pose.lerpTo(o: Pose, t: Float) = Pose(
    hipX = lerp(hipX, o.hipX, t), hipY = lerp(hipY, o.hipY, t),
    torso = lerp(torso, o.torso, t),
    upperArm = lerp(upperArm, o.upperArm, t), foreArm = lerp(foreArm, o.foreArm, t),
    thigh = lerp(thigh, o.thigh, t), shin = lerp(shin, o.shin, t),
    hand = lerpN(hand, o.hand, t), foot = lerp(foot, o.foot, t),
    thigh2 = lerpN(thigh2, o.thigh2, t), shin2 = lerpN(shin2, o.shin2, t),
    lift = lerp(lift, o.lift, t),
)

private fun dir(deg: Float, len: Float): Offset {
    val r = Math.toRadians(deg.toDouble())
    return Offset((cos(r) * len).toFloat(), (sin(r) * len).toFloat())
}

private class Joints(
    val hip: Offset, val neck: Offset, val head: Offset,
    val shoulders: List<Offset>, val elbows: List<Offset>, val wrists: List<Offset>, val hands: List<Offset?>,
    val hips: List<Offset>, val knees: List<Offset>, val ankles: List<Offset>, val toes: List<Offset>,
    val knee2: Offset?, val ankle2: Offset?,
)

private fun solve(p: Pose, front: Boolean): Joints {
    val hip = Offset(p.hipX, p.hipY)
    val neck = hip + dir(p.torso, L_TORSO)
    val head = neck + dir(p.torso, L_NECK + R_HEAD)
    // 鏡像：side = +1 為觀看者右側，-1 為左側（角度以 180 - a 鏡像）
    val sides = if (front) listOf(1, -1) else listOf(1)
    fun mirror(a: Float, s: Int) = if (s == 1) a else 180f - a
    val shoulders = sides.map { s -> if (front) neck + Offset(s * SHOULDER_HALF, -2f + p.lift) else neck + Offset(0f, p.lift) }
    val elbows = sides.mapIndexed { i, s -> shoulders[i] + dir(mirror(p.upperArm, s), L_UA) }
    val wrists = sides.mapIndexed { i, s -> elbows[i] + dir(mirror(p.foreArm, s), L_FA) }
    val hands = sides.mapIndexed { i, s -> p.hand?.let { wrists[i] + dir(mirror(it, s), L_HAND) } }
    val hips = sides.map { s -> if (front) hip + Offset(s * HIP_HALF, 0f) else hip }
    val knees = sides.mapIndexed { i, s -> hips[i] + dir(mirror(p.thigh, s), L_TH) }
    val ankles = sides.mapIndexed { i, s -> knees[i] + dir(mirror(p.shin, s), L_SH) }
    val toes = sides.mapIndexed { i, s ->
        if (front) ankles[i] + Offset(s * 3f, 0f) else ankles[i] + dir(p.foot, L_FOOT)
    }
    val knee2 = p.thigh2?.let { hip + dir(it, L_TH) }
    val ankle2 = if (knee2 != null && p.shin2 != null) knee2 + dir(p.shin2, L_SH) else null
    return Joints(hip, neck, head, shoulders, elbows, wrists, hands, hips, knees, ankles, toes, knee2, ankle2)
}

/** 會動的動作示意圖：在起始與結束姿勢之間來回。animate = false 時只畫起始姿勢。 */
@Composable
fun ExerciseFigure(figure: Figure, modifier: Modifier = Modifier, animate: Boolean = true) {
    val body = MaterialTheme.colorScheme.primary
    val equipColor = MaterialTheme.colorScheme.onSurfaceVariant
    val t = if (animate) {
        val transition = rememberInfiniteTransition(label = "figure")
        val v by transition.animateFloat(
            initialValue = 0f, targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "t",
        )
        v
    } else 0f
    Canvas(modifier) {
        drawFigure(figure, figure.a.lerpTo(figure.b, t), body, equipColor)
    }
}

private fun DrawScope.drawFigure(f: Figure, pose: Pose, body: Color, equipColor: Color) {
    // 視窗 -8..108，保持等比例
    val span = 116f
    val s = minOf(size.width, size.height) / span
    val ox = (size.width - span * s) / 2f
    val oy = (size.height - span * s) / 2f
    fun map(p: Offset) = Offset(ox + (p.x + 8f) * s, oy + (108f - p.y) * s)
    fun map(x: Float, y: Float) = map(Offset(x, y))

    val j = solve(pose, f.front)
    val limb = 3.2f * s
    val thin = 2.2f * s
    val plate = Color(0xFF495057)

    // ---- 固定器材 ----
    f.equips.forEach { e ->
        when (e) {
            is Equip.Floor -> drawLine(equipColor.copy(alpha = 0.5f), map(-8f, e.y), map(108f, e.y), strokeWidth = 1.5f * s)
            is Equip.Line -> drawLine(equipColor, map(e.x1, e.y1), map(e.x2, e.y2), strokeWidth = e.width * s, cap = StrokeCap.Round)
            is Equip.Box -> {
                val tl = map(e.x, e.y + e.h)
                drawRect(equipColor.copy(alpha = 0.6f), topLeft = tl, size = Size(e.w * s, e.h * s))
            }
            else -> Unit
        }
    }
    // ---- 纜繩／機械臂（畫在身體後面）----
    f.equips.forEach { e ->
        when (e) {
            is Equip.Cable -> j.wrists.forEachIndexed { i, w ->
                val ax = if (i == 0) e.ax else 100f - e.ax
                drawLine(equipColor, map(ax, e.ay), map(w), strokeWidth = 1.2f * s)
                drawCircle(equipColor, 2.2f * s, map(ax, e.ay))
            }
            is Equip.CenterCable -> {
                val mid = Offset((j.wrists.first().x + j.wrists.last().x) / 2, (j.wrists.first().y + j.wrists.last().y) / 2)
                drawLine(equipColor, map(e.ax, e.ay), map(mid), strokeWidth = 1.2f * s)
            }
            is Equip.Lever -> j.wrists.forEachIndexed { i, w ->
                val px = if (i == 0) e.px else 100f - e.px
                drawLine(equipColor, map(px, e.py), map(w), strokeWidth = 2.4f * s, cap = StrokeCap.Round)
                drawCircle(equipColor, 2f * s, map(px, e.py))
            }
            is Equip.AnkleRoller -> j.ankles.forEach { a ->
                drawLine(equipColor, map(e.px, e.py), map(a), strokeWidth = 2.4f * s, cap = StrokeCap.Round)
                drawCircle(equipColor, 2f * s, map(e.px, e.py))
            }
            else -> Unit
        }
    }

    // ---- 身體 ----
    fun seg(a: Offset, b: Offset, w: Float = limb, c: Color = body) =
        drawLine(c, map(a), map(b), strokeWidth = w, cap = StrokeCap.Round)

    // 第二隻腿（較淡）
    if (j.knee2 != null && j.ankle2 != null) {
        seg(j.hip, j.knee2, c = body.copy(alpha = 0.45f))
        seg(j.knee2, j.ankle2, c = body.copy(alpha = 0.45f))
        seg(j.ankle2, j.ankle2 + dir(0f, L_FOOT), thin, body.copy(alpha = 0.45f))
    }
    // 腿
    j.hips.indices.forEach { i ->
        seg(j.hips[i], j.knees[i]); seg(j.knees[i], j.ankles[i]); seg(j.ankles[i], j.toes[i], thin)
    }
    // 軀幹
    if (f.front) {
        seg(j.hips.first(), j.hips.last())
        j.shoulders.indices.forEach { i -> seg(j.shoulders[i], j.hips[i]) }
        seg(j.shoulders.first(), j.shoulders.last())
    } else {
        seg(j.hip, j.neck, 4.2f * s)
    }
    // 頭
    drawCircle(body, R_HEAD * s, map(j.head))
    seg(j.neck, j.head - dir(pose.torso, R_HEAD), thin)
    // 手臂
    j.shoulders.indices.forEach { i ->
        seg(j.shoulders[i], j.elbows[i]); seg(j.elbows[i], j.wrists[i])
        j.hands[i]?.let { h -> seg(j.wrists[i], h, thin) }
    }

    // ---- 手持器材 ----
    val grip = j.wrists.mapIndexed { i, w -> j.hands[i] ?: w }
    f.equips.forEach { e ->
        when (e) {
            Equip.Barbell -> if (f.front) {
                val l = grip.first(); val r = grip.last()
                drawLine(plate, map(r.x - 12f, r.y), map(l.x + 12f, l.y), strokeWidth = 1.6f * s)
                drawCircle(plate, 3.2f * s, map(l.x + 12f, l.y)); drawCircle(plate, 3.2f * s, map(r.x - 12f, r.y))
            } else grip.forEach { drawCircle(plate, 6.5f * s, map(it)); drawCircle(Color.LightGray, 1.2f * s, map(it)) }
            Equip.Dumbbell -> grip.forEach { drawCircle(plate, 3.4f * s, map(it)) }
            Equip.Handle -> grip.forEach { drawCircle(equipColor, 2f * s, map(it)) }
            Equip.BarAcross -> {
                val l = grip.first(); val r = grip.last()
                drawLine(plate, map(r.x - 8f, r.y), map(l.x + 8f, l.y), strokeWidth = 1.8f * s)
            }
            Equip.BarOnBack -> drawCircle(plate, 6.5f * s, map(j.neck + Offset(-2f, -2f)))
            Equip.BarOnHip -> drawCircle(plate, 6.5f * s, map(j.hip + Offset(0f, 4f)))
            is Equip.FootPlate -> j.ankles.forEach { a ->
                val d = dir(e.angle, e.len / 2)
                drawLine(equipColor, map(a + d + dir(e.angle - 90f, 2f)), map(a - d + dir(e.angle - 90f, 2f)), strokeWidth = 2.4f * s)
            }
            else -> Unit
        }
    }
}
