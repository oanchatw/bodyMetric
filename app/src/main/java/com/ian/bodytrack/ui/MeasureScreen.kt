package com.ian.bodytrack.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ian.bodytrack.MainViewModel
import com.ian.bodytrack.analysis.Analysis
import com.ian.bodytrack.analysis.f1
import com.ian.bodytrack.data.Skinfold
import com.ian.bodytrack.data.SkinfoldSite
import com.ian.bodytrack.data.withValues
import java.time.LocalDate

/** 量測分頁：皮尺／脂肪夾。 */
@Composable
fun MeasureScreen(vm: MainViewModel, modifier: Modifier = Modifier) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Column(modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("皮尺") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("脂肪夾") })
            Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("InBody") })
            Tab(selected = tab == 3, onClick = { tab = 3 }, text = { Text("照片") })
        }
        when (tab) {
            0 -> TapeTab(vm, Modifier.weight(1f))
            1 -> SkinfoldTab(vm, Modifier.weight(1f))
            2 -> InBodyTab(vm, Modifier.weight(1f))
            else -> PhotoTab(vm, Modifier.weight(1f))
        }
    }
}

@Composable
fun SkinfoldTab(vm: MainViewModel, modifier: Modifier = Modifier) {
    val list by vm.skinfolds.collectAsStateWithLifecycle()
    val frame by vm.frame.collectAsStateWithLifecycle()

    var editingId by remember { mutableStateOf<Long?>(null) }
    var dateText by remember { mutableStateOf(LocalDate.now().toString()) }
    var note by remember { mutableStateOf("") }
    val inputs = remember { mutableStateMapOf<SkinfoldSite, String>() }

    fun reset() {
        editingId = null; dateText = LocalDate.now().toString(); note = ""; inputs.clear()
    }

    fun load(s: Skinfold) {
        editingId = s.id
        dateText = LocalDate.ofEpochDay(s.epochDay).toString()
        note = s.note ?: ""
        inputs.clear()
        SkinfoldSite.entries.forEach { site -> site.get(s)?.let { inputs[site] = it.toString() } }
    }

    fun ageAt(epochDay: Long): Int? = frame?.birthYear?.let { LocalDate.ofEpochDay(epochDay).year - it }

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Spacer(Modifier.padding(top = 8.dp))
            Text(if (editingId == null) "新增脂肪夾量測" else "編輯脂肪夾量測", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                "單位公分（卡尺 25 mm 請輸入 2.5）。量身體右側，捏起皮膚與脂肪、卡尺夾在手指下方 1 cm，2 秒後讀數，每處量 2–3 次取平均。" +
                    "胸、腹、大腿三處可算 JP3 體脂；七處都量可算 JP7。體脂 30% 以上時卡尺容易夾不起來或低估，建議主要看同一部位的變化趨勢。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item {
            OutlinedTextField(
                value = dateText, onValueChange = { dateText = it },
                label = { Text("日期（YYYY-MM-DD）") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            )
        }
        items(SkinfoldSite.entries) { site ->
            Column {
                OutlinedTextField(
                    value = inputs[site] ?: "",
                    onValueChange = { v -> inputs[site] = v.filter { it.isDigit() || it == '.' } },
                    label = { Text("${site.label} cm") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(site.howTo, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item {
            OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("備註") }, modifier = Modifier.fillMaxWidth())
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    val date = runCatching { LocalDate.parse(dateText.trim()) }.getOrNull() ?: LocalDate.now()
                    val values = SkinfoldSite.entries.associateWith { inputs[it]?.toDoubleOrNull() }
                    if (values.values.any { it != null }) {
                        val base = Skinfold(id = editingId ?: 0, epochDay = date.toEpochDay(), note = note.ifBlank { null })
                        vm.saveSkinfold(base.withValues(values))
                        reset()
                    }
                }) { Text(if (editingId == null) "儲存" else "更新") }
                OutlinedButton(onClick = { reset() }) { Text("清空") }
            }
        }
        item {
            HorizontalDivider(Modifier.padding(vertical = 12.dp))
            Text("歷史紀錄（點一下可編輯）", style = MaterialTheme.typography.titleMedium)
            if (frame?.birthYear == null) {
                Text("請到「骨架分析 → 編輯」填出生年，才能計算體脂。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
        items(list.reversed(), key = { it.id }) { s ->
            Card(Modifier.fillMaxWidth().clickable { load(s) }) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(LocalDate.ofEpochDay(s.epochDay).toString(), fontWeight = FontWeight.Bold)
                        Text(
                            SkinfoldSite.entries.mapNotNull { site -> site.get(s)?.let { "${site.label} ${it.f1()}" } }.joinToString("、"),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        val age = ageAt(s.epochDay)
                        val parts = buildList {
                            Analysis.sum3(s)?.let { add("三點和 ${it.f1()} cm") }
                            if (age != null) {
                                Analysis.jp3(s, age)?.let { add("JP3 ${it.f1()}%") }
                                Analysis.jp7(s, age)?.let { add("JP7 ${it.f1()}%") }
                            }
                        }
                        if (parts.isNotEmpty()) Text(parts.joinToString("　"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        s.note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    Spacer(Modifier.width(8.dp))
                    IconButton(onClick = { vm.deleteSkinfold(s) }) { Icon(Icons.Filled.Delete, contentDescription = "刪除") }
                }
            }
        }
        item { Spacer(Modifier.padding(bottom = 24.dp)) }
    }
}
