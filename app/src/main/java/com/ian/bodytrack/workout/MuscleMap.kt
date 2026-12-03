package com.ian.bodytrack.workout

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 肌肉在這個動作中的角色。 */
enum class MuscleRole(val zh: String, val color: Color) {
    PRIMARY("主要", Color(0xFFE53935)),
    SYNERGIST("協同", Color(0xFFFDD835)),
    ANTAGONIST("拮抗", Color(0xFF43A047)),
}

/** 依「主要、協同、拮抗」順序列出不重複的肌肉，用來編號。 */
fun orderedMuscles(roles: Map<Muscle, MuscleRole>, primary: List<String>, synergists: List<String>, antagonists: List<String>): List<Muscle> =
    (primary + synergists + antagonists).mapNotNull { Muscle.parse(it) }.distinct().sortedBy { roles[it]?.ordinal ?: 9 }

/** 主要 > 協同 > 拮抗；同一條肌肉出現在多處時取優先者。 */
fun muscleRoles(primary: List<String>, synergists: List<String>, antagonists: List<String>): Map<Muscle, MuscleRole> {
    val out = mutableMapOf<Muscle, MuscleRole>()
    listOf(antagonists to MuscleRole.ANTAGONIST, synergists to MuscleRole.SYNERGIST, primary to MuscleRole.PRIMARY)
        .forEach { (list, role) -> list.mapNotNull { Muscle.parse(it) }.forEach { out[it] = role } }
    return out
}

// ---------------- 幾何 ----------------
// 座標：寬 60、高 120 的方框，y 向下。正面／背面以 x = 30 為中線左右鏡像。

private sealed interface Shape
private data class Ell(val cx: Float, val cy: Float, val rx: Float, val ry: Float) : Shape
private data class Poly(val pts: List<Offset>) : Shape
private data class Cap(val x1: Float, val y1: Float, val x2: Float, val y2: Float, val w: Float) : Shape

private fun poly(vararg xy: Float) = Poly(xy.toList().chunked(2) { Offset(it[0], it[1]) })

private fun Shape.mirrored(): Shape = when (this) {
    is Ell -> copy(cx = 60f - cx)
    is Poly -> Poly(pts.map { Offset(60f - it.x, it.y) })
    is Cap -> copy(x1 = 60f - x1, x2 = 60f - x2)
}

private sealed interface Item
/** 身體輪廓 */
private class Base(val shape: Shape, val mirror: Boolean = false) : Item
/** 肌肉區塊；deep = 深層肌，只在有角色時用虛線畫出 */
private class Reg(val m: Muscle, val shape: Shape, val mirror: Boolean = true, val deep: Boolean = false) : Item

private val frontBackBase = listOf(
    Base(Ell(30f, 10f, 6.3f, 7.5f)),
    Base(Cap(30f, 15f, 30f, 22f, 6.5f)),
    Base(poly(17f, 24f, 19f, 21.5f, 41f, 21.5f, 43f, 24f, 40.5f, 40f, 39f, 56f, 41f, 66f, 19f, 66f, 21f, 56f, 19.5f, 40f)),
    Base(poly(19f, 60f, 41f, 60f, 39f, 72f, 30f, 74f, 21f, 72f)),
    Base(Cap(14f, 26f, 12.5f, 48f, 7.5f), mirror = true),
    Base(Cap(12.5f, 48f, 11f, 67f, 6f), mirror = true),
    Base(Ell(10.8f, 71f, 2.6f, 3.5f), mirror = true),
    Base(Cap(24.5f, 67f, 24f, 92f, 11f), mirror = true),
    Base(Cap(24f, 92f, 24f, 112f, 7.5f), mirror = true),
    Base(Ell(23.5f, 115f, 3f, 2.2f), mirror = true),
)

private val frontView: List<Item> = frontBackBase + listOf(
    Reg(Muscle.TRAP_UPPER, poly(27f, 18.5f, 19.5f, 23.5f, 27f, 23f)),
    Reg(Muscle.PEC, Ell(24f, 31.5f, 6f, 5f)),
    Reg(Muscle.PEC_UPPER, Ell(24.3f, 27.6f, 5.2f, 2.1f)),
    Reg(Muscle.DELT_LAT, Ell(13.8f, 27f, 2.6f, 4.8f)),
    Reg(Muscle.DELT_ANT, Ell(16.8f, 27.5f, 2.8f, 4.6f)),
    Reg(Muscle.SERRATUS, Ell(19.8f, 41f, 1.6f, 3.8f)),
    Reg(Muscle.OBLIQUES, Ell(21.8f, 51f, 2.6f, 6.5f)),
    Reg(Muscle.RECTUS_ABS, poly(26f, 37f, 34f, 37f, 34.5f, 58f, 30f, 63f, 25.5f, 58f), mirror = false),
    Reg(Muscle.TVA, Ell(30f, 53f, 8.5f, 7f), mirror = false, deep = true),
    Reg(Muscle.ILIOPSOAS, Ell(25.8f, 63f, 2.4f, 5.5f), deep = true),
    Reg(Muscle.BICEPS, Ell(13.6f, 38f, 2.5f, 6.8f)),
    Reg(Muscle.BRACHIALIS, Ell(11.4f, 45.5f, 1.3f, 2.6f)),
    Reg(Muscle.BRACHIORADIALIS, Ell(11.4f, 53f, 1.7f, 5f)),
    Reg(Muscle.WRIST_FLEX, Ell(12.9f, 58.5f, 1.5f, 6f)),
    Reg(Muscle.QUADS, Ell(24.2f, 79f, 5.2f, 12f)),
    Reg(Muscle.RECTUS_FEM, Ell(24.6f, 78f, 1.9f, 9.5f)),
    Reg(Muscle.ADDUCTORS, Ell(28f, 72f, 1.6f, 6.5f)),
    Reg(Muscle.TIB_ANT, Ell(23f, 100f, 1.5f, 8.5f)),
)

private val backView: List<Item> = frontBackBase + listOf(
    Reg(Muscle.TRAP_UPPER, poly(30f, 16.5f, 20f, 23.5f, 25f, 26f, 30f, 26f)),
    Reg(Muscle.TRAP_MID, poly(30f, 26f, 25f, 26f, 22f, 29f, 30f, 47f)),
    Reg(Muscle.RHOMBOIDS, Ell(26.5f, 33f, 2f, 4.5f)),
    Reg(Muscle.DELT_LAT, Ell(13.8f, 27f, 2.6f, 4.8f)),
    Reg(Muscle.DELT_POST, Ell(16.8f, 27.5f, 2.8f, 4.6f)),
    Reg(Muscle.ROTATOR, Ell(21.5f, 31.5f, 2.8f, 2.6f)),
    Reg(Muscle.TERES_MAJOR, Ell(19.8f, 36.5f, 2.2f, 1.6f)),
    Reg(Muscle.LATS, poly(18.5f, 37f, 22f, 35f, 28.5f, 46f, 28f, 57f, 22f, 52f, 19.5f, 45f)),
    Reg(Muscle.ERECTOR, Ell(28.2f, 52f, 1.5f, 10.5f)),
    Reg(Muscle.OBLIQUES, Ell(20.6f, 53f, 1.5f, 4f)),
    Reg(Muscle.TRICEPS, Ell(13.6f, 38f, 2.6f, 7f)),
    Reg(Muscle.WRIST_EXT, Ell(12f, 57f, 1.8f, 7f)),
    Reg(Muscle.GLUTE_MED, Ell(22.3f, 62f, 3.2f, 2.6f)),
    Reg(Muscle.GLUTE_MAX, Ell(25f, 68.5f, 5f, 5f)),
    Reg(Muscle.HAMS, Ell(24.3f, 83f, 4.3f, 9f)),
    Reg(Muscle.ADDUCTORS, Ell(27.8f, 76f, 1.5f, 5f)),
    Reg(Muscle.GASTROC, Ell(24f, 99f, 3.4f, 6f)),
    Reg(Muscle.SOLEUS, Ell(24f, 107.5f, 2.4f, 3.8f)),
)

/** 側面（面向右）。手臂畫在軀幹之後，所以分兩段。 */
private val sideView: List<Item> = listOf(
    Base(Ell(31f, 10f, 6.3f, 7.5f)),
    Base(Cap(29f, 15f, 28.5f, 22f, 6.5f)),
    Base(poly(22.5f, 22f, 31f, 21f, 36f, 24f, 38.5f, 31f, 38f, 40f, 37.5f, 47f, 38.5f, 56f, 36.5f, 64f, 34f, 69f, 25f, 71f, 21.5f, 66f, 22.5f, 56f, 23f, 46f, 22f, 36f, 21.5f, 28f)),
    Base(Cap(28.5f, 67f, 30.5f, 92f, 11f)),
    Base(Cap(30.5f, 92f, 28.5f, 112f, 7f)),
    Base(poly(25.5f, 113f, 31f, 111.5f, 38f, 115.5f, 38f, 117.5f, 25.5f, 117.5f)),
    Reg(Muscle.TRAP_UPPER, Ell(26f, 22f, 3f, 2.2f), mirror = false),
    Reg(Muscle.ERECTOR, Ell(23.6f, 50f, 1.3f, 10f), mirror = false),
    Reg(Muscle.LATS, Ell(25.3f, 42f, 2.2f, 6.5f), mirror = false),
    Reg(Muscle.SERRATUS, Ell(35f, 40f, 1.8f, 3.8f), mirror = false),
    Reg(Muscle.PEC, Ell(35.8f, 32f, 2.6f, 5f), mirror = false),
    Reg(Muscle.PEC_UPPER, Ell(35.6f, 27.8f, 2.4f, 2f), mirror = false),
    Reg(Muscle.OBLIQUES, Ell(34f, 52f, 2.4f, 6f), mirror = false),
    Reg(Muscle.RECTUS_ABS, Ell(37.2f, 50f, 1.1f, 10f), mirror = false),
    Reg(Muscle.TVA, Ell(32f, 54f, 3.5f, 6.5f), mirror = false, deep = true),
    Reg(Muscle.ILIOPSOAS, Ell(31.5f, 63f, 2.3f, 5f), mirror = false, deep = true),
    Reg(Muscle.GLUTE_MED, Ell(25.8f, 62f, 2.8f, 2.4f), mirror = false),
    Reg(Muscle.GLUTE_MAX, Ell(24.5f, 68.5f, 3.6f, 5f), mirror = false),
    Reg(Muscle.QUADS, Ell(32.3f, 80f, 3.4f, 11f), mirror = false),
    Reg(Muscle.RECTUS_FEM, Ell(33.6f, 79f, 1.4f, 9f), mirror = false),
    Reg(Muscle.HAMS, Ell(26.4f, 81f, 2.9f, 10f), mirror = false),
    Reg(Muscle.GASTROC, Ell(26.6f, 99f, 2.6f, 6f), mirror = false),
    Reg(Muscle.SOLEUS, Ell(27.2f, 107f, 1.9f, 4f), mirror = false),
    Reg(Muscle.TIB_ANT, Ell(31.6f, 101f, 1.2f, 8f), mirror = false),
    // 手臂
    Base(Cap(29f, 25f, 29f, 48f, 6.5f)),
    Base(Cap(29f, 48f, 31f, 67f, 5.5f)),
    Base(Ell(31.3f, 70.5f, 2.2f, 3.2f)),
    Reg(Muscle.DELT_POST, Ell(26.2f, 27.5f, 2.1f, 4.3f), mirror = false),
    Reg(Muscle.DELT_LAT, Ell(29f, 26.8f, 2.8f, 4.8f), mirror = false),
    Reg(Muscle.DELT_ANT, Ell(31.8f, 27.5f, 2.1f, 4.3f), mirror = false),
    Reg(Muscle.BICEPS, Ell(30.8f, 37f, 1.6f, 6.5f), mirror = false),
    Reg(Muscle.TRICEPS, Ell(27.2f, 37f, 1.7f, 7f), mirror = false),
    Reg(Muscle.BRACHIALIS, Ell(31.3f, 45f, 1.1f, 2.5f), mirror = false),
    Reg(Muscle.BRACHIORADIALIS, Ell(30.8f, 53f, 1.5f, 4.5f), mirror = false),
    Reg(Muscle.WRIST_FLEX, Ell(31.6f, 60.5f, 1.2f, 5f), mirror = false),
    Reg(Muscle.WRIST_EXT, Ell(29.3f, 59f, 1.2f, 6f), mirror = false),
)

/** 每條肌肉的編號標在哪一張圖（0 正面、1 背面、2 側面），每條只標一次。 */
private val homeView: Map<Muscle, Int> = Muscle.entries.associateWith { m ->
    when (m) {
        Muscle.TRAP_UPPER, Muscle.TRAP_MID, Muscle.RHOMBOIDS, Muscle.DELT_POST, Muscle.ROTATOR, Muscle.TERES_MAJOR,
        Muscle.LATS, Muscle.ERECTOR, Muscle.TRICEPS, Muscle.WRIST_EXT, Muscle.GLUTE_MED, Muscle.GLUTE_MAX,
        Muscle.HAMS, Muscle.GASTROC, Muscle.SOLEUS -> 1
        else -> 0
    }
}

private fun Shape.center(): Offset = when (this) {
    is Ell -> Offset(cx, cy)
    is Poly -> Offset(pts.map { it.x }.average().toFloat(), pts.map { it.y }.average().toFloat())
    is Cap -> Offset((x1 + x2) / 2, (y1 + y2) / 2)
}

// ---------------- 繪製 ----------------

private class Mapper(val s: Float, val ox: Float, val oy: Float) {
    fun pt(x: Float, y: Float) = Offset(ox + x * s, oy + y * s)
}

private fun DrawScope.drawShape(m: Mapper, sh: Shape, color: Color, stroke: Stroke? = null) {
    when (sh) {
        is Ell -> {
            val tl = m.pt(sh.cx - sh.rx, sh.cy - sh.ry)
            val sz = Size(2 * sh.rx * m.s, 2 * sh.ry * m.s)
            if (stroke == null) drawOval(color, tl, sz) else drawOval(color, tl, sz, style = stroke)
        }
        is Poly -> {
            val path = Path().apply {
                sh.pts.forEachIndexed { i, p -> val q = m.pt(p.x, p.y); if (i == 0) moveTo(q.x, q.y) else lineTo(q.x, q.y) }
                close()
            }
            if (stroke == null) drawPath(path, color) else drawPath(path, color, style = stroke)
        }
        is Cap -> drawLine(
            color, m.pt(sh.x1, sh.y1), m.pt(sh.x2, sh.y2),
            strokeWidth = if (stroke == null) sh.w * m.s else stroke.width, cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawView(
    viewIndex: Int, items: List<Item>, roles: Map<Muscle, MuscleRole>, numbers: Map<Muscle, Int>,
    skin: Color, outline: Color, measurer: TextMeasurer,
) {
    val s = minOf(size.width / 60f, size.height / 120f)
    val m = Mapper(s, (size.width - 60f * s) / 2f, (size.height - 120f * s) / 2f)
    val thin = Stroke(width = 0.35f * s)
    val dashed = Stroke(width = 0.9f * s, pathEffect = PathEffect.dashPathEffect(floatArrayOf(1.6f * s, 1.2f * s)))
    items.forEach { item ->
        when (item) {
            is Base -> {
                drawShape(m, item.shape, skin)
                if (item.mirror) drawShape(m, item.shape.mirrored(), skin)
            }
            is Reg -> {
                val shapes = if (item.mirror) listOf(item.shape, item.shape.mirrored()) else listOf(item.shape)
                val role = roles[item.m]
                shapes.forEach { sh ->
                    when {
                        role == null && item.deep -> Unit
                        role == null -> drawShape(m, sh, outline, thin)
                        item.deep -> {
                            drawShape(m, sh, role.color.copy(alpha = 0.25f))
                            drawShape(m, sh, role.color, dashed)
                        }
                        else -> drawShape(m, sh, role.color.copy(alpha = 0.9f))
                    }
                }
            }
        }
    }
    // 編號標記：放在區塊中心；跟已放的標記太近時改放鏡像那一側
    val placed = mutableListOf<Offset>()
    val done = mutableSetOf<Muscle>()
    items.filterIsInstance<Reg>().forEach { r ->
        val n = numbers[r.m] ?: return@forEach
        val role = roles[r.m] ?: return@forEach
        if (homeView[r.m] != viewIndex || !done.add(r.m)) return@forEach
        var c = r.shape.center()
        if (r.mirror && placed.any { (it - c).getDistance() < 5.5f }) c = Offset(60f - c.x, c.y)
        placed += c
        val text = measurer.measure(
            n.toString(),
            TextStyle(fontSize = 9.sp, fontWeight = FontWeight.Bold, color = if (role == MuscleRole.SYNERGIST) Color.Black else Color.White),
        )
        val p = m.pt(c.x, c.y)
        val radius = maxOf(text.size.width, text.size.height) / 2f + 1.5f
        drawCircle(Color.Black.copy(alpha = 0.55f), radius + 1.2f, p)
        drawCircle(role.color, radius, p)
        drawText(text, topLeft = Offset(p.x - text.size.width / 2f, p.y - text.size.height / 2f))
    }
}

/** 正面、背面、側面三張肌肉圖：主要＝紅、協同＝黃、拮抗＝綠。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MuscleMaps(primary: List<String>, synergists: List<String>, antagonists: List<String>, modifier: Modifier = Modifier) {
    val roles = remember(primary, synergists, antagonists) { muscleRoles(primary, synergists, antagonists) }
    val ordered = remember(roles) { orderedMuscles(roles, primary, synergists, antagonists) }
    val numbers = remember(ordered) { ordered.withIndex().associate { (i, m) -> m to i + 1 } }
    val measurer = rememberTextMeasurer()
    val skin = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.13f)
    val outline = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("正面" to frontView, "背面" to backView, "側面" to sideView).forEachIndexed { i, (name, view) ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Canvas(Modifier.fillMaxWidth().aspectRatio(0.55f)) { drawView(i, view, roles, numbers, skin, outline, measurer) }
                    Text(name, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        MuscleRole.entries.forEach { r ->
            val list = ordered.filter { roles[it] == r }
            if (list.isEmpty()) return@forEach
            Row(Modifier.fillMaxWidth().padding(top = 2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).background(r.color, CircleShape))
                    Text(" ${r.zh}  ", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    list.forEach { Text("${numbers[it]} ${it.zh}", style = MaterialTheme.typography.labelMedium, maxLines = 1) }
                }
            }
        }
        if (ordered.any { it == Muscle.TVA || it == Muscle.ILIOPSOAS }) {
            Text("虛線＝深層肌（從外面看不到）", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
