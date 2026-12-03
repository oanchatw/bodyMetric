package com.ian.bodytrack.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ian.bodytrack.MainViewModel
import com.ian.bodytrack.analysis.Analysis
import com.ian.bodytrack.analysis.Pt
import com.ian.bodytrack.analysis.f1
import com.ian.bodytrack.analysis.f2
import com.ian.bodytrack.analysis.signed
import com.ian.bodytrack.data.BodyComp
import com.ian.bodytrack.data.FrameProfile
import com.ian.bodytrack.data.MeasureField
import com.ian.bodytrack.data.Measurement
import com.ian.bodytrack.data.Skinfold
import com.ian.bodytrack.data.InBodyField
import com.ian.bodytrack.data.InBodyRecord

/** 畫圖時可用的所有資料。 */
class ChartData(
    val m: List<Measurement>,
    val b: List<BodyComp>,
    val sk: List<Skinfold>,
    val ib: List<InBodyRecord>,
    val frame: FrameProfile?,
    val morning: Boolean,
)

/** 一個可畫圖的指標。 */
class Metric(
    val name: String,
    val unit: String,
    val fromOmron: Boolean,
    val series: (ChartData) -> List<Pt>,
    val target: (FrameProfile?) -> Double? = { null },
)

private fun omron(name: String, unit: String, target: (FrameProfile?) -> Double? = { null }, pick: (BodyComp) -> Double?) =
    Metric(name, unit, true, { d -> Analysis.dailyBodyComp(d.b, d.morning, pick) }, target)

private fun tape(field: MeasureField, target: (FrameProfile?) -> Double? = { null }) =
    Metric(field.label, "cm", false, { d -> Analysis.measurementSeries(d.m, field.get) }, target)

private fun skin(name: String, unit: String, pick: (Skinfold, Int?) -> Double?) =
    Metric(name, unit, false, { d ->
        d.sk.mapNotNull { s ->
            val age = d.frame?.birthYear?.let { java.time.LocalDate.ofEpochDay(s.epochDay).year - it }
            pick(s, age)?.let { Pt(s.epochDay.toDouble(), it) }
        }
    })

val METRICS: List<Metric> = listOf(
    omron("體重", "kg", { it?.tWeight }) { it.weight },
    omron("脂肪量", "kg") { it.fatMass },
    omron("體脂率", "%", { it?.tBodyFat }) { it.bodyFatPct },
    omron("去脂體重", "kg", { it?.tFfm }) { it.ffm },
    omron("骨骼肌量", "kg") { it.smKg },
    omron("內臟脂肪", "級") { it.visceral },
    omron("手臂骨骼肌率", "%") { it.smArms },
    omron("軀幹骨骼肌率", "%") { it.smTrunk },
    omron("腿部骨骼肌率", "%") { it.smLegs },
    omron("軀幹皮下脂肪率", "%") { it.subcutTrunk },
    tape(MeasureField.WAIST_NAVEL) { it?.tWaist },
    tape(MeasureField.WAIST_MIN),
    tape(MeasureField.CHEST) { it?.tChest },
    tape(MeasureField.SHOULDER) { it?.tShoulderCirc },
    tape(MeasureField.HIP) { it?.tHip },
    tape(MeasureField.NECK),
    tape(MeasureField.BIDELTOID),
    tape(MeasureField.ARM_FLEXED) { it?.tArm },
    tape(MeasureField.ARM_RELAXED),
    tape(MeasureField.FOREARM) { it?.tForearm },
    tape(MeasureField.THIGH),
    tape(MeasureField.CALF),
    tape(MeasureField.SUPRAPUBIC),
    Metric("肩腰比（肩圍÷肚臍腰圍）", "", false, { d ->
        d.m.mapNotNull { x -> if (x.shoulderCirc != null && x.waistNavel != null) Pt(x.epochDay.toDouble(), x.shoulderCirc / x.waistNavel) else null }
    }, { f -> if (f?.tShoulderCirc != null && f.tWaist != null) f.tShoulderCirc / f.tWaist else null }),
    Metric("腰圍 − 胸圍", "cm", false, { d ->
        d.m.mapNotNull { x -> if (x.chest != null && x.waistNavel != null) Pt(x.epochDay.toDouble(), x.waistNavel - x.chest) else null }
    }, { 0.0 }),
    Metric("腰圍÷身高（WHtR）", "", false, { d ->
        val h = d.frame?.heightCm
        if (h == null) emptyList() else d.m.mapNotNull { x -> x.waistNavel?.let { Pt(x.epochDay.toDouble(), it / h) } }
    }, { 0.5 }),
    tape(MeasureField.WAIST_MAX),
    skin("脂肪夾 JP3 體脂", "%") { s, age -> age?.let { Analysis.jp3(s, it) } },
    skin("脂肪夾 JP7 體脂", "%") { s, age -> age?.let { Analysis.jp7(s, it) } },
    skin("脂肪夾 三點和（胸腹腿）", "cm") { s, _ -> Analysis.sum3(s) },
    skin("脂肪夾 腹部", "cm") { s, _ -> s.abdomen },
    skin("脂肪夾 髂骨上", "cm") { s, _ -> s.suprailiac },
    skin("脂肪夾 恥骨上", "cm") { s, _ -> s.suprapubic },
) + InBodyField.entries.map { f ->
    Metric("InBody ${f.label}", f.unit, false, { d -> d.ib.mapNotNull { r -> f.get(r)?.let { Pt(r.epochDay.toDouble(), it) } } })
}

private val RANGES = listOf("30 天" to 30, "90 天" to 90, "180 天" to 180, "全部" to 0)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChartScreen(vm: MainViewModel, modifier: Modifier = Modifier) {
    val m by vm.measurements.collectAsStateWithLifecycle()
    val b by vm.bodyComp.collectAsStateWithLifecycle()
    val frame by vm.frame.collectAsStateWithLifecycle()
    val sk by vm.skinfolds.collectAsStateWithLifecycle()
    val ib by vm.inbody.collectAsStateWithLifecycle()

    var metricIndex by rememberSaveable { mutableIntStateOf(0) }
    var rangeIndex by rememberSaveable { mutableIntStateOf(1) }
    var morningOnly by rememberSaveable { mutableStateOf(true) }
    var expanded by rememberSaveable { mutableStateOf(false) }

    val metric = METRICS[metricIndex]
    val all = metric.series(ChartData(m, b, sk, ib, frame, morningOnly))
    val days = RANGES[rangeIndex].second
    val raw = if (days == 0 || all.isEmpty()) all else all.filter { it.x > all.last().x - days }
    val smooth = if (metric.fromOmron) Analysis.movingAverage(raw, 7) else emptyList()
    val target = metric.target(frame)

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
            OutlinedTextField(
                value = metric.name, onValueChange = {}, readOnly = true,
                label = { Text("指標") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable),
            )
            ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                METRICS.forEachIndexed { i, x ->
                    DropdownMenuItem(
                        text = { Text(x.name + if (x.fromOmron) "（Omron）" else "") },
                        onClick = { metricIndex = i; expanded = false },
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            RANGES.forEachIndexed { i, (label, _) ->
                FilterChip(selected = rangeIndex == i, onClick = { rangeIndex = i }, label = { Text(label) })
            }
        }
        if (metric.fromOmron) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(checked = morningOnly, onCheckedChange = { morningOnly = it })
                Text("  只用早上 10 點前的量測（建議開啟）", style = MaterialTheme.typography.bodySmall)
            }
        }

        if (raw.isEmpty()) {
            Text("這個指標還沒有資料。", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            LineChart(raw, smooth, target, unit = metric.unit)
            Text(
                if (metric.fromOmron) "點：每日數值　線：過去 7 筆移動平均　虛線：目標"
                else "點與線：每次量測　虛線：目標",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            StatsCard(raw, smooth, target, metric)
        }
    }
}

@Composable
private fun StatsCard(raw: List<Pt>, smooth: List<Pt>, target: Double?, metric: Metric) {
    val last = raw.last()
    val ref = smooth.lastOrNull()?.y ?: last.y
    val end = last.x
    val slope21 = Analysis.slope(raw.filter { it.x > end - 21 })
    val slopeAll = Analysis.slope(raw)
    val ago30 = raw.lastOrNull { it.x <= end - 28 }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("最新：${last.y.f2()} ${metric.unit}" + if (smooth.isNotEmpty()) "　7 筆平均：${ref.f2()}" else "")
            ago30?.let { Text("比 4 週前：${(ref - it.y).signed(2)} ${metric.unit}") }
            slope21?.let { Text("近 21 天趨勢：${it.perWeek.signed(2)} ± ${it.se.f2()} ${metric.unit}/週（n=${it.n}）") }
            slopeAll?.let { Text("區間趨勢：${it.perWeek.signed(2)} ± ${it.se.f2()} ${metric.unit}/週") }
            target?.let { t ->
                val gap = t - ref
                Text("距離目標：${gap.signed(1)} ${metric.unit}")
                slope21?.let { s ->
                    if (s.perWeek != 0.0 && gap / s.perWeek > 0) {
                        Text("以近 21 天速度推算約需 ${(gap / s.perWeek).f1()} 週")
                    }
                }
            }
        }
    }
}
