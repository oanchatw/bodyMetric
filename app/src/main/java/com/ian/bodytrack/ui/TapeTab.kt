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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ian.bodytrack.MainViewModel
import com.ian.bodytrack.analysis.f1
import com.ian.bodytrack.data.MeasureField
import com.ian.bodytrack.data.Measurement
import com.ian.bodytrack.data.withValues
import java.time.LocalDate

@Composable
fun TapeTab(vm: MainViewModel, modifier: Modifier = Modifier) {
    val list by vm.measurements.collectAsStateWithLifecycle()

    var editingId by remember { mutableStateOf<Long?>(null) }
    var dateText by remember { mutableStateOf(LocalDate.now().toString()) }
    var note by remember { mutableStateOf("") }
    val inputs = remember { mutableStateMapOf<MeasureField, String>() }

    fun reset() {
        editingId = null
        dateText = LocalDate.now().toString()
        note = ""
        inputs.clear()
    }

    fun load(m: Measurement) {
        editingId = m.id
        dateText = LocalDate.ofEpochDay(m.epochDay).toString()
        note = m.note ?: ""
        inputs.clear()
        MeasureField.entries.forEach { f -> f.get(m)?.let { inputs[f] = it.toString() } }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Spacer(Modifier.padding(top = 8.dp))
            Text(
                if (editingId == null) "新增皮尺量測" else "編輯皮尺量測",
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
            )
            Text(
                "只填有量的項目即可。建議每 2 週量一次：早上起床、空腹、站姿；腰圍在肚臍高度、吐氣後量。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item {
            OutlinedTextField(
                value = dateText, onValueChange = { dateText = it },
                label = { Text("日期（YYYY-MM-DD）") }, singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        MeasureField.entries.groupBy { it.group }.forEach { (group, fields) ->
            item { Text(group, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp)) }
            items(pairForForm(fields) { it.label }) { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { f ->
                        OutlinedTextField(
                            value = inputs[f] ?: "",
                            onValueChange = { v -> inputs[f] = v.filter { it.isDigit() || it == '.' } },
                            label = { Text(f.label, maxLines = 1) },
                            suffix = { Text("cm") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
        item {
            OutlinedTextField(
                value = note, onValueChange = { note = it },
                label = { Text("備註") }, modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    val date = runCatching { LocalDate.parse(dateText.trim()) }.getOrNull() ?: LocalDate.now()
                    val values = MeasureField.entries.associateWith { inputs[it]?.toDoubleOrNull() }
                    if (values.values.any { it != null }) {
                        val base = Measurement(id = editingId ?: 0, epochDay = date.toEpochDay(), note = note.ifBlank { null })
                        vm.saveMeasurement(base.withValues(values))
                        reset()
                    }
                }) { Text(if (editingId == null) "儲存" else "更新") }
                OutlinedButton(onClick = { reset() }) { Text("清空") }
            }
        }

        item {
            HorizontalDivider(Modifier.padding(vertical = 12.dp))
            Text("歷史紀錄（點一下可編輯）", style = MaterialTheme.typography.titleMedium)
        }
        items(list.reversed(), key = { it.id }) { m ->
            Card(Modifier.fillMaxWidth().clickable { load(m) }) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(LocalDate.ofEpochDay(m.epochDay).toString(), fontWeight = FontWeight.Bold)
                        val parts = MeasureField.entries.mapNotNull { f -> f.get(m)?.let { "${f.label} ${it.f1()}" } }
                        Text(parts.joinToString("、"), style = MaterialTheme.typography.bodySmall)
                        m.note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    Spacer(Modifier.width(8.dp))
                    IconButton(onClick = { vm.deleteMeasurement(m) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "刪除")
                    }
                }
            }
        }
        item { Spacer(Modifier.padding(bottom = 24.dp)) }
    }
}

/** 兩欄排版，維持原順序；標籤超過 [maxLen] 字的欄位自己佔一整列，避免標籤被截斷。落單的欄位也佔滿整列。 */
internal fun <T> pairForForm(fields: List<T>, maxLen: Int = 7, label: (T) -> String): List<List<T>> {
    val rows = mutableListOf<List<T>>()
    var pending: T? = null
    for (f in fields) {
        if (label(f).length > maxLen) {
            pending?.let { rows.add(listOf(it)) }
            pending = null
            rows.add(listOf(f))
        } else if (pending == null) {
            pending = f
        } else {
            rows.add(listOf(pending, f))
            pending = null
        }
    }
    pending?.let { rows.add(listOf(it)) }
    return rows
}
