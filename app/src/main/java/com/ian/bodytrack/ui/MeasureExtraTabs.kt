package com.ian.bodytrack.ui

import android.content.ClipData
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ian.bodytrack.MainViewModel
import com.ian.bodytrack.analysis.f1
import com.ian.bodytrack.analysis.signed
import com.ian.bodytrack.data.InBodyField
import com.ian.bodytrack.data.InBodyRecord
import com.ian.bodytrack.data.ProgressPhoto
import com.ian.bodytrack.data.withValues
import kotlinx.coroutines.launch
import java.time.LocalDate

// ======================= InBody =======================

@Composable
fun InBodyTab(vm: MainViewModel, modifier: Modifier = Modifier) {
    val list by vm.inbody.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    var editingId by remember { mutableStateOf<Long?>(null) }
    var dateText by remember { mutableStateOf(LocalDate.now().toString()) }
    var note by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var ocrInfo by remember { mutableStateOf<String?>(null) }
    val inputs = remember { mutableStateMapOf<InBodyField, String>() }
    /** OCR 預填的欄位，提示使用者核對 */
    val fromOcr = remember { mutableStateListOf<InBodyField>() }

    fun reset() {
        editingId = null; dateText = LocalDate.now().toString(); note = ""; inputs.clear(); fromOcr.clear(); ocrInfo = null
    }

    fun load(r: InBodyRecord) {
        editingId = r.id; dateText = LocalDate.ofEpochDay(r.epochDay).toString(); note = r.note ?: ""
        inputs.clear(); fromOcr.clear(); ocrInfo = null
        InBodyField.entries.forEach { f -> f.get(r)?.let { inputs[f] = it.toString() } }
    }

    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            busy = true
            scope.launch {
                val parsed = vm.recognizeInBody(uri)
                busy = false
                if (parsed != null) {
                    fromOcr.clear()
                    parsed.forEach { (f, v) ->
                        if (v != null) {
                            inputs[f] = String.format(java.util.Locale.US, if (f == InBodyField.ECW_RATIO) "%.3f" else "%.1f", v)
                            fromOcr += f
                        }
                    }
                    ocrInfo = "辨識到 ${fromOcr.size} 個欄位（標 ✎ 的請逐一核對），其餘請手動補上。"
                }
            }
        }
    }

    LazyColumn(modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Spacer(Modifier.padding(top = 8.dp))
            Text(if (editingId == null) "新增 InBody 紀錄" else "編輯 InBody 紀錄", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                "建議每 1–3 個月量一次，固定在早上、空腹、上完廁所、運動前。可以先用相機拍下結果單，再按「從照片辨識」自動填入。",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(enabled = !busy, onClick = {
                    pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }) { Text(if (busy) "辨識中…" else "從照片辨識") }
                OutlinedButton(onClick = { reset() }) { Text("清空") }
            }
            ocrInfo?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
        }
        item {
            OutlinedTextField(dateText, { dateText = it }, label = { Text("日期（YYYY-MM-DD）") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
        InBodyField.entries.groupBy { it.group }.forEach { (group, fields) ->
            item { Text(group, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp)) }
            items(fields.chunked(2)) { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { f ->
                        OutlinedTextField(
                            value = inputs[f] ?: "",
                            onValueChange = { v -> inputs[f] = v.filter { it.isDigit() || it == '.' }; fromOcr.remove(f) },
                            label = { Text((if (f in fromOcr) "✎ " else "") + f.label + if (f.unit.isNotEmpty()) " ${f.unit}" else "", maxLines = 1) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        item {
            OutlinedTextField(note, { note = it }, label = { Text("備註") }, modifier = Modifier.fillMaxWidth())
        }
        item {
            Button(onClick = {
                val date = runCatching { LocalDate.parse(dateText.trim()) }.getOrNull() ?: LocalDate.now()
                val values = InBodyField.entries.associateWith { inputs[it]?.toDoubleOrNull() }
                if (values.values.any { it != null }) {
                    vm.saveInBody(InBodyRecord(id = editingId ?: 0, epochDay = date.toEpochDay(), note = note.ifBlank { null }).withValues(values))
                    reset()
                }
            }) { Text(if (editingId == null) "儲存" else "更新") }
        }
        item {
            HorizontalDivider(Modifier.padding(vertical = 12.dp))
            Text("歷史紀錄（點一下可編輯）", style = MaterialTheme.typography.titleMedium)
        }
        items(list.reversed(), key = { it.id }) { r ->
            val prev = list.getOrNull(list.indexOf(r) - 1)
            Card(Modifier.fillMaxWidth().clickable { load(r) }) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(LocalDate.ofEpochDay(r.epochDay).toString(), fontWeight = FontWeight.Bold)
                        listOf(InBodyField.WEIGHT, InBodyField.SMM, InBodyField.BFM, InBodyField.PBF, InBodyField.VFA).forEach { f ->
                            val v = f.get(r) ?: return@forEach
                            val d = prev?.let { f.get(it) }?.let { " (${(v - it).signed()})" } ?: ""
                            Text("${f.label} ${v.f1()}${f.unit}$d", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    IconButton(onClick = { vm.deleteInBody(r) }) { Icon(Icons.Filled.Delete, "刪除") }
                }
            }
        }
        item { Spacer(Modifier.padding(bottom = 24.dp)) }
    }
}

// ======================= 進度照片 =======================

private val ANGLES = listOf("front" to "正面", "side" to "側面", "back" to "背面")

@Composable
fun PhotoTab(vm: MainViewModel, modifier: Modifier = Modifier) {
    val photos by vm.progressPhotos.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var dateText by remember { mutableStateOf(LocalDate.now().toString()) }
    var pendingAngle by remember { mutableStateOf<String?>(null) }
    val selected = remember { mutableStateListOf<Long>() }

    val day = runCatching { LocalDate.parse(dateText.trim()) }.getOrNull()?.toEpochDay() ?: LocalDate.now().toEpochDay()
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        val angle = pendingAngle
        if (uri != null && angle != null) vm.addProgressPhoto(day, angle, uri)
        pendingAngle = null
    }

    val days = photos.map { it.epochDay }.distinct().sorted()
    val first = days.firstOrNull()
    val last = days.lastOrNull()

    LazyColumn(modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Spacer(Modifier.padding(top = 8.dp))
            Text("進度照片", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                "每 2–4 週拍一次：同一個地點、同樣光線、早上空腹、手機放同一個高度（約胸口）、距離 2 公尺，正面、側面、背面各一張，姿勢放鬆不出力。",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item {
            OutlinedTextField(dateText, { dateText = it }, label = { Text("日期（YYYY-MM-DD）") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                ANGLES.forEach { (key, label) ->
                    OutlinedButton(onClick = {
                        pendingAngle = key
                        pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }, modifier = Modifier.weight(1f)) { Text("加$label") }
                }
            }
        }

        // 第一次 vs 最近一次
        if (first != null && last != null && first != last) {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("比較：${LocalDate.ofEpochDay(first)} → ${LocalDate.ofEpochDay(last)}", style = MaterialTheme.typography.titleSmall)
                        ANGLES.forEach { (key, label) ->
                            val a = photos.firstOrNull { it.epochDay == first && it.angle == key }
                            val b = photos.firstOrNull { it.epochDay == last && it.angle == key }
                            if (a != null || b != null) {
                                Text(label, style = MaterialTheme.typography.labelMedium)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    PhotoCell(a, Modifier.weight(1f))
                                    PhotoCell(b, Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("點照片可選取，再分享給 Claude", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                TextButton(enabled = selected.isNotEmpty(), onClick = {
                    val uris = ArrayList(photos.filter { it.id in selected }.map { Uri.parse(it.uri) })
                    if (uris.isNotEmpty()) {
                        val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                            type = "image/*"
                            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                            clipData = ClipData.newRawUri("photo", uris.first()).also { c -> uris.drop(1).forEach { c.addItem(ClipData.Item(it)) } }
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        try {
                            context.startActivity(Intent.createChooser(intent, "分享進度照片"))
                        } catch (e: SecurityException) {
                            vm.toast("無法分享：照片存取權限已失效，請重新加入照片")
                        }
                    }
                }) { Text("分享（${selected.size}）") }
            }
        }

        items(days.reversed()) { d ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(LocalDate.ofEpochDay(d).toString(), fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ANGLES.forEach { (key, _) ->
                        val p = photos.firstOrNull { it.epochDay == d && it.angle == key }
                        Box(Modifier.weight(1f)) {
                            PhotoCell(
                                p,
                                Modifier.fillMaxWidth()
                                    .then(if (p != null && p.id in selected) Modifier.border(3.dp, MaterialTheme.colorScheme.primary) else Modifier)
                                    .clickable(enabled = p != null) {
                                        p?.let { if (it.id in selected) selected.remove(it.id) else selected.add(it.id) }
                                    },
                            )
                        }
                    }
                }
                Row {
                    ANGLES.forEach { (key, label) ->
                        val p = photos.firstOrNull { it.epochDay == d && it.angle == key }
                        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            Text(label, style = MaterialTheme.typography.labelSmall)
                            if (p != null) {
                                Spacer(Modifier.width(2.dp))
                                IconButton(onClick = { selected.remove(p.id); vm.deleteProgressPhoto(p) }) { Icon(Icons.Filled.Delete, "刪除") }
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.padding(bottom = 24.dp)) }
    }
}

@Composable
private fun PhotoCell(p: ProgressPhoto?, modifier: Modifier = Modifier) {
    Box(modifier.aspectRatio(0.75f), contentAlignment = Alignment.Center) {
        if (p != null) UriImage(p.uri, Modifier.fillMaxSize())
        else Text("—", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
