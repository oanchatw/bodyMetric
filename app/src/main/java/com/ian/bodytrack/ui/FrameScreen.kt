package com.ian.bodytrack.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ian.bodytrack.MainViewModel
import com.ian.bodytrack.analysis.Analysis
import com.ian.bodytrack.analysis.f1
import com.ian.bodytrack.analysis.f2
import com.ian.bodytrack.analysis.signed
import com.ian.bodytrack.data.FrameProfile
import com.ian.bodytrack.data.MeasureField

@Composable
fun FrameScreen(vm: MainViewModel, modifier: Modifier = Modifier) {
    val frame by vm.frame.collectAsStateWithLifecycle()
    val m by vm.measurements.collectAsStateWithLifecycle()
    val b by vm.bodyComp.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf(false) }

    val f = frame ?: FrameProfile()
    val h = f.heightCm

    // 最近 7 天的體組成
    val weight = Analysis.recentMean(b, { it.weight })
    val fat = Analysis.recentMean(b, { it.fatMass })
    val ffm = Analysis.recentMean(b, { it.ffm })
    val bf = Analysis.recentMean(b, { it.bodyFatPct })

    fun latest(field: MeasureField) = Analysis.latest(m, field.get)?.second

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row {
            Text("骨架分析", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            OutlinedButton(onClick = { editing = true }) { Text("編輯骨架與目標") }
        }

        // ---------- 身形示意圖 ----------
        SectionCard("身形示意圖（正面）") {
            val first = Analysis.firstSilhouette(m)
            val now = Analysis.silhouetteFrom(m)
            val target = Analysis.targetSilhouette(frame)
            val layers = buildList {
                if (m.size > 1) add(Triple("第一次量測", first.toOutline(), Color(0xFF868E96).copy(alpha = 0.99f)))
                add(Triple("目前", now.toOutline(), Color(0xFF1C7ED6)))
                if (target.waist != null) add(Triple("目標 A", target.toOutline(), Color(0xFF2F9E44).copy(alpha = 0.99f)))
            }
            BodySilhouette(
                layers = layers,
                biacromial = f.biacromialCm,
                pelvis = f.pelvisCm?.takeIf { Analysis.pelvisPlausible(it) },
            )
            Hint("寬度由圍度推算（肩圍×0.395、胸圍×0.33、腰臀×0.36），有量三角肌寬時肩寬直接用實測值。灰色橫線是骨架（肩峰、骨盆），不會隨減脂改變。虛線＝第一次量測或目標。")
        }

        // ---------- 骨架判讀 ----------
        SectionCard("骨架判讀（固定值）") {
            Kv("身高", h?.let { "${it.f1()} cm" })
            Kv("手腕／腳踝", "${f.wristCm?.f1() ?: "—"} / ${f.ankleCm?.f1() ?: "—"} cm")
            if (h != null && f.wristCm != null) {
                val (r, label) = Analysis.frameClass(h, f.wristCm)
                Kv("身高÷手腕", "${r.f2()} → $label（美國標準，對高個子偏嚴）")
            }
            if (h != null && f.elbowCm != null) {
                val (mid, label) = Analysis.elbowFrame(h, f.elbowCm)
                Kv("肘寬", "${f.elbowCm.f1()} cm → $label（此身高中骨架 ${mid.start.f1()}–${mid.endInclusive.f1()} cm）")
            } else {
                Kv("肘寬", "未量（量骨頭寬度，比手腕更準）")
            }
            Kv("膝寬", f.kneeCm?.let { k -> "${k.f1()} cm" + (h?.let { "（÷身高 ${(k / it * 100).f1()}%；僅記錄，沒有可靠的分級表）" } ?: "") } ?: "未量")
            f.biacromialCm?.let { bi ->
                Kv("肩峰寬", "${bi.f1()} cm")
                h?.let { Kv("肩峰寬÷身高", "${(bi / it).f2()}（男性常見 0.22–0.23）") }
                val pel = f.pelvisCm
                if (pel == null) {
                    Kv("肩峰÷骨盆", "骨盆寬未量")
                } else if (!Analysis.pelvisPlausible(pel)) {
                    Kv("肩峰÷骨盆", "骨盆寬 ${pel.f1()} cm 不像骨骼寬度（正常約 28–32 cm），疑似量到軟組織，請重量")
                } else {
                    val r = bi / pel
                    Kv("肩峰÷骨盆", "${r.f2()} → ${Analysis.shoulderPelvisLabel(r)}")
                }
                latest(MeasureField.BIDELTOID)?.let { bd -> Kv("三角肌寬 − 肩峰寬", "${(bd - bi).f1()} cm（一般 8–10 cm，多出的是肌肉＋脂肪）") }
            }
        }

        // ---------- 體組成與比例 ----------
        SectionCard("體組成與比例（Omron 近 7 天早上平均）") {
            Kv("體重", weight?.let { "${it.f1()} kg" })
            Kv("體脂率／脂肪", "${bf?.f1() ?: "—"} % / ${fat?.f1() ?: "—"} kg")
            Kv("去脂體重", ffm?.let { "${it.f1()} kg" })
            if (ffm != null && h != null) {
                Kv("FFMI", "${Analysis.ffmi(ffm, h).f1()}（校正身高 ${Analysis.ffmiNormalized(ffm, h).f1()}）")
            }
            val waist = latest(MeasureField.WAIST_NAVEL)
            val neck = latest(MeasureField.NECK)
            if (waist != null && neck != null && h != null) {
                Analysis.navyBodyFat(waist, neck, h)?.let { Kv("Navy 公式體脂", "${it.f1()} %（用最近一次腰圍、頸圍）") }
            }
            if (waist != null && h != null) {
                Kv("腰圍÷身高", "${(waist / h).f2()}（目標 < 0.50）")
            }
            val sc = latest(MeasureField.SHOULDER)
            if (sc != null && waist != null) {
                val r = sc / waist
                Kv("肩腰比", "${r.f2()} → ${Analysis.shoulderWaistLabel(r)}")
            }
            val chest = latest(MeasureField.CHEST)
            if (chest != null && waist != null) {
                Kv("腰圍 − 胸圍", "${(waist - chest).signed()} cm（≤0 時穿衣像壯熊）")
            }
        }

        // ---------- 潛力與目標差距 ----------
        SectionCard("潛力上限（Casey Butt）與目標 A 差距") {
            if (h == null || f.wristCm == null || f.ankleCm == null) {
                Hint("請先填身高、手腕、腳踝。")
            } else {
                val p = Analysis.butt(h, f.wristCm, f.ankleCm)
                GapHeader()
                GapRow("去脂體重 kg", ffm, f.tFfm, p.lbm15, p.lbm10)
                GapRow("上臂（用力）", latest(MeasureField.ARM_FLEXED), f.tArm, p.arm)
                GapRow("前臂", latest(MeasureField.FOREARM), f.tForearm, p.forearm)
                GapRow("胸圍", latest(MeasureField.CHEST), f.tChest, p.chest)
                GapRow("頸圍", latest(MeasureField.NECK), null, p.neck)
                GapRow("大腿", latest(MeasureField.THIGH), null, p.thigh)
                GapRow("小腿", latest(MeasureField.CALF), null, p.calf)
                GapRow("腰圍（肚臍）", latest(MeasureField.WAIST_NAVEL), f.tWaist, null)
                GapRow("肩圍", latest(MeasureField.SHOULDER), f.tShoulderCirc, null)
                GapRow("體重 kg", weight, f.tWeight, null)
                Hint("潛力是精瘦（10–15% 體脂）時的自然上限；目前的圍度含脂肪，減脂後手臂、胸圍會先變小，所以實際肌肉差距比表上更大。")
            }
        }

        // ---------- 變化 ----------
        SectionCard("量測變化（第一次 → 最近一次）") {
            MeasureField.entries.forEach { field ->
                val a = Analysis.first(m, field.get)
                val z = Analysis.latest(m, field.get)
                if (a != null && z != null && a.first != z.first) {
                    Kv(field.label, "${a.second.f1()} → ${z.second.f1()}（${(z.second - a.second).signed()}，${a.first}～${z.first}）")
                }
            }
            val wa = Analysis.first(m, MeasureField.WAIST_NAVEL.get)
            val wz = Analysis.latest(m, MeasureField.WAIST_NAVEL.get)
            val ca = Analysis.first(m, MeasureField.CHEST.get)
            val cz = Analysis.latest(m, MeasureField.CHEST.get)
            if (wa != null && wz != null && ca != null && cz != null && wz.second != wa.second) {
                val ratio = (cz.second - ca.second) / (wz.second - wa.second)
                Hint("胸圍下降 ÷ 腰圍下降 = ${ratio.f2()}。低於 0.5 代表減的主要是腹部脂肪、胸部肌肉有守住。")
            }
        }
    }

    if (editing) {
        FrameEditDialog(f, onDismiss = { editing = false }) {
            vm.saveFrame(it)
            editing = false
        }
    }
}

private fun Analysis.Silhouette.toOutline() = Outline(shoulder, chest, waist, hip)

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

@Composable
private fun Kv(k: String, v: String?) {
    Row {
        Text(k, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(0.42f))
        Text(v ?: "—", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(0.58f))
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun GapHeader() {
    Row {
        listOf("項目" to 0.3f, "目前" to 0.17f, "目標A" to 0.17f, "差距" to 0.16f, "潛力" to 0.2f).forEach { (t, w) ->
            Text(t, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(w))
        }
    }
}

@Composable
private fun GapRow(name: String, now: Double?, target: Double?, potential: Double?, potential2: Double? = null) {
    Row {
        Text(name, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(0.3f))
        Text(now?.f1() ?: "—", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(0.17f))
        Text(target?.f1() ?: "—", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(0.17f))
        val gap = if (now != null && target != null) (target - now).signed() else "—"
        Text(gap, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(0.16f))
        val pot = when {
            potential != null && potential2 != null -> "${potential.f1()}–${potential2.f1()}"
            potential != null -> potential.f1()
            else -> "—"
        }
        Text(pot, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(0.2f))
    }
}

@Composable
private fun FrameEditDialog(f: FrameProfile, onDismiss: () -> Unit, onSave: (FrameProfile) -> Unit) {
    val fields: List<Triple<String, String, Double?>> = listOf(
        Triple("height", "身高 cm", f.heightCm),
        Triple("wrist", "手腕 cm", f.wristCm),
        Triple("ankle", "腳踝 cm", f.ankleCm),
        Triple("biacromial", "肩峰寬 cm", f.biacromialCm),
        Triple("pelvis", "骨盆寬（髂嵴骨骼）cm", f.pelvisCm),
        Triple("elbow", "肘寬（肱骨內外上髁）cm", f.elbowCm),
        Triple("knee", "膝寬（股骨內外髁）cm", f.kneeCm),
        Triple("birthYear", "出生年（西元，脂肪夾公式用）", f.birthYear?.toDouble()),
        Triple("tWeight", "目標 體重 kg", f.tWeight),
        Triple("tBodyFat", "目標 體脂 %", f.tBodyFat),
        Triple("tFfm", "目標 去脂體重 kg", f.tFfm),
        Triple("tWaist", "目標 腰圍 cm", f.tWaist),
        Triple("tChest", "目標 胸圍 cm", f.tChest),
        Triple("tShoulder", "目標 肩圍 cm", f.tShoulderCirc),
        Triple("tHip", "目標 臀圍 cm", f.tHip),
        Triple("tArm", "目標 上臂（用力）cm", f.tArm),
        Triple("tForearm", "目標 前臂 cm", f.tForearm),
    )
    val values = remember { mutableStateMapOf<String, String>().apply { fields.forEach { put(it.first, it.third?.let { d -> if (it.first == "birthYear") d.toInt().toString() else d.toString() } ?: "") } } }
    fun v(k: String) = values[k]?.toDoubleOrNull()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("骨架固定值與目標") },
        text = {
            Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                fields.forEach { (key, label, _) ->
                    OutlinedTextField(
                        value = values[key] ?: "",
                        onValueChange = { s -> values[key] = s.filter { it.isDigit() || it == '.' } },
                        label = { Text(label) }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    f.copy(
                        heightCm = v("height"), wristCm = v("wrist"), ankleCm = v("ankle"),
                        biacromialCm = v("biacromial"), pelvisCm = v("pelvis"), elbowCm = v("elbow"), kneeCm = v("knee"),
                        birthYear = v("birthYear")?.toInt(),
                        tWeight = v("tWeight"), tBodyFat = v("tBodyFat"), tFfm = v("tFfm"), tWaist = v("tWaist"),
                        tChest = v("tChest"), tShoulderCirc = v("tShoulder"), tHip = v("tHip"), tArm = v("tArm"),
                        tForearm = v("tForearm"),
                    )
                )
            }) { Text("儲存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}
