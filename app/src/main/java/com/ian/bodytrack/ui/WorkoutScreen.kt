package com.ian.bodytrack.ui

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ian.bodytrack.MainViewModel
import com.ian.bodytrack.analysis.Analysis
import com.ian.bodytrack.analysis.Pt
import com.ian.bodytrack.analysis.f1
import com.ian.bodytrack.data.CustomExercise
import com.ian.bodytrack.data.WorkoutSet
import com.ian.bodytrack.workout.EquipType
import com.ian.bodytrack.workout.Exercise
import com.ian.bodytrack.workout.ExerciseCatalog
import com.ian.bodytrack.workout.ExerciseFigure
import com.ian.bodytrack.workout.MuscleGroup
import com.ian.bodytrack.workout.MuscleMaps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.UUID

/** 每週建議組數（以主要肌群歸類），用於週訓練量提示。 */
private val WEEKLY_TARGET = mapOf(
    MuscleGroup.CHEST to (10..12), MuscleGroup.BACK to (12..16), MuscleGroup.SHOULDERS to (12..16),
    MuscleGroup.ARMS to (12..20), MuscleGroup.LEGS to (6..10), MuscleGroup.CORE to (4..8),
)

@Composable
fun WorkoutScreen(vm: MainViewModel, modifier: Modifier = Modifier) {
    var day by rememberSaveable { mutableStateOf(LocalDate.now().toEpochDay()) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var picking by rememberSaveable { mutableStateOf(false) }

    val custom by vm.customExercises.collectAsStateWithLifecycle()

    when {
        selectedId != null -> {
            val ex = ExerciseCatalog.find(selectedId!!, custom)
            BackHandler { selectedId = null }
            if (ex == null) {
                LaunchedEffect(Unit) { selectedId = null }
            } else {
                ExerciseDetail(vm, ex, day, modifier) { selectedId = null }
            }
        }
        picking -> {
            BackHandler { picking = false }
            ExercisePicker(vm, modifier, onBack = { picking = false }) { id ->
                picking = false
                selectedId = id
            }
        }
        else -> DayLog(vm, day, { day = it }, modifier, onOpen = { selectedId = it }, onAdd = { picking = true })
    }
}

@Composable
private fun DayLog(
    vm: MainViewModel, day: Long, setDay: (Long) -> Unit, modifier: Modifier,
    onOpen: (String) -> Unit, onAdd: () -> Unit,
) {
    val sets by vm.workoutSets.collectAsStateWithLifecycle()
    val custom by vm.customExercises.collectAsStateWithLifecycle()
    val todays = sets.filter { it.epochDay == day }.groupBy { it.exerciseId }

    // 近 7 天各肌群的有效組數
    val weekly = sets.filter { it.epochDay in (day - 6)..day && !it.warmup }
        .groupBy { ExerciseCatalog.find(it.exerciseId, custom)?.group ?: MuscleGroup.OTHER }
        .mapValues { it.value.size }

    LazyColumn(modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                IconButton(onClick = { setDay(day - 1) }) { Icon(Icons.Filled.ChevronLeft, "前一天") }
                Text(LocalDate.ofEpochDay(day).toString(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                IconButton(onClick = { setDay(day + 1) }) { Icon(Icons.Filled.ChevronRight, "後一天") }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { setDay(LocalDate.now().toEpochDay()) }) { Text("今天") }
            }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text("近 7 天有效組數（不含熱身）", style = MaterialTheme.typography.titleSmall)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        WEEKLY_TARGET.forEach { (g, range) ->
                            val n = weekly[g] ?: 0
                            val status = when {
                                n < range.first -> "↓"
                                n > range.last -> "↑"
                                else -> "✓"
                            }
                            AssistChip(onClick = {}, label = { Text("${g.zh} $n/${range.first}–${range.last} $status") })
                        }
                    }
                }
            }
        }
        item {
            Button(onClick = onAdd, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Add, null); Spacer(Modifier.width(6.dp)); Text("新增動作")
            }
        }
        if (todays.isEmpty()) {
            item { Text("這天還沒有紀錄。", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        items(todays.entries.toList(), key = { it.key }) { (id, list) ->
            val ex = ExerciseCatalog.find(id, custom)
            Card(Modifier.fillMaxWidth().clickable { onOpen(id) }) {
                Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    ExerciseThumb(ex, Modifier.size(64.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(ex?.zh ?: id, fontWeight = FontWeight.Bold)
                        Text(ex?.en ?: "", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            list.sortedBy { it.createdAt }.joinToString("、") { "${it.weightKg.f1()}×${it.reps}" + if (it.warmup) "(熱)" else "" },
                            style = MaterialTheme.typography.bodySmall,
                        )
                        val vol = list.filter { !it.warmup }.sumOf { it.weightKg * it.reps }
                        Text("有效 ${list.count { !it.warmup }} 組，總量 ${vol.f1()} kg", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
fun ExerciseThumb(ex: Exercise?, modifier: Modifier = Modifier, photoUri: String? = null) {
    Box(modifier, contentAlignment = Alignment.Center) {
        when {
            photoUri != null -> UriImage(photoUri, Modifier.fillMaxSize())
            ex?.figure != null -> ExerciseFigure(ex.figure, Modifier.fillMaxSize(), animate = false)
            else -> Icon(Icons.Filled.FitnessCenter, null, Modifier.size(32.dp))
        }
    }
}

@Composable
fun UriImage(uri: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(null, uri) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val u = Uri.parse(uri)
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(u)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                var sample = 1
                while (bounds.outWidth / sample > 1200 || bounds.outHeight / sample > 1200) sample *= 2
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                context.contentResolver.openInputStream(u)?.use { BitmapFactory.decodeStream(it, null, opts) }?.asImageBitmap()
            }.getOrNull()
        }
    }
    bitmap?.let { Image(it, contentDescription = null, modifier = modifier, contentScale = ContentScale.Crop) }
        ?: Icon(Icons.Filled.FitnessCenter, null, modifier)
}

@Composable
private fun ExercisePicker(vm: MainViewModel, modifier: Modifier, onBack: () -> Unit, onPick: (String) -> Unit) {
    val custom by vm.customExercises.collectAsStateWithLifecycle()
    val photos by vm.exercisePhotos.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var group by rememberSaveable { mutableStateOf<String?>(null) }
    var creating by remember { mutableStateOf(false) }

    val all = ExerciseCatalog.all(custom).filter { e ->
        (group == null || e.group.name == group) &&
            (query.isBlank() || e.zh.contains(query, true) || e.en.contains(query, true) ||
                (e.primary + e.synergists).any { it.contains(query, true) })
    }

    Column(modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") }
            Text("選擇動作", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            TextButton(onClick = { creating = true }) { Text("＋自訂") }
        }
        OutlinedTextField(
            value = query, onValueChange = { query = it }, singleLine = true,
            label = { Text("搜尋（中文、英文、肌群）") }, modifier = Modifier.fillMaxWidth(),
        )
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(selected = group == null, onClick = { group = null }, label = { Text("全部") })
            MuscleGroup.entries.forEach { g ->
                FilterChip(selected = group == g.name, onClick = { group = g.name }, label = { Text(g.zh) })
            }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(all, key = { it.id }) { e ->
                Card(Modifier.fillMaxWidth().clickable { onPick(e.id) }) {
                    Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        ExerciseThumb(e, Modifier.size(64.dp), photos.firstOrNull { it.exerciseId == e.id }?.uri)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(e.zh, fontWeight = FontWeight.Bold)
                            Text(e.en, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${e.group.zh}・${e.equip.zh}　主要：${e.primary.joinToString("、") { it.substringBefore(' ') }}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    if (creating) {
        CustomExerciseDialog(onDismiss = { creating = false }) {
            vm.saveCustomExercise(it)
            creating = false
        }
    }
}

@Composable
private fun ExerciseDetail(vm: MainViewModel, ex: Exercise, day: Long, modifier: Modifier, onBack: () -> Unit) {
    val sets by vm.workoutSets.collectAsStateWithLifecycle()
    val photos by vm.exercisePhotos.collectAsStateWithLifecycle()
    val custom by vm.customExercises.collectAsStateWithLifecycle()
    val photo = photos.firstOrNull { it.exerciseId == ex.id }?.uri
    val mine = sets.filter { it.exerciseId == ex.id }
    val today = mine.filter { it.epochDay == day }.sortedBy { it.createdAt }
    val last = mine.lastOrNull()

    var weight by remember(ex.id) { mutableStateOf(last?.weightKg?.toString() ?: "") }
    var reps by remember(ex.id) { mutableStateOf(last?.reps?.toString() ?: "") }
    var rir by remember(ex.id) { mutableStateOf("") }
    var warmup by remember(ex.id) { mutableStateOf(false) }
    var showPhoto by remember(ex.id) { mutableStateOf(photo != null) }

    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { vm.setPhoto(ex.id, it); showPhoto = true }
    }

    val speaker = rememberSpeaker()

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") }
            Column(Modifier.weight(1f)) {
                Text(ex.zh, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                if (ex.en.isNotBlank()) SpeakableEn(ex.en, speaker)
            }
        }

        // 圖示／照片
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(8.dp)) {
                Box(Modifier.fillMaxWidth().height(240.dp), contentAlignment = Alignment.Center) {
                    when {
                        showPhoto && photo != null -> UriImage(photo, Modifier.fillMaxSize())
                        ex.figure != null -> ExerciseFigure(ex.figure, Modifier.fillMaxSize())
                        else -> Text("沒有示意圖，可以附上器材照片", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                MuscleMaps(ex.primary, ex.synergists, ex.antagonists, Modifier.fillMaxWidth().padding(top = 8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (photo != null && ex.figure != null) {
                        TextButton(onClick = { showPhoto = !showPhoto }) { Text(if (showPhoto) "看示意圖" else "看照片") }
                    }
                    TextButton(onClick = { pickPhoto.launch(arrayOf("image/*")) }) { Text(if (photo == null) "附上器材照片" else "更換照片") }
                    if (photo != null) TextButton(onClick = { vm.removePhoto(ex.id); showPhoto = false }) { Text("移除照片") }
                }
                Text("${ex.group.zh} ${ex.group.en}・${ex.equip.zh} ${ex.equip.en}", style = MaterialTheme.typography.labelMedium)
            }
        }

        // Info
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Info", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                MuscleList("主要肌群 Primary movers", ex.primary, speaker)
                MuscleList("協同肌群 Synergists", ex.synergists, speaker)
                MuscleList("拮抗肌群 Antagonists", ex.antagonists, speaker)
                if (ex.cues.isNotEmpty()) {
                    Text("動作要點", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 4.dp))
                    ex.cues.forEach { Text("・$it", style = MaterialTheme.typography.bodySmall) }
                }
                if (ex.custom) {
                    val ce = custom.firstOrNull { it.id == ex.id }
                    if (ce != null) TextButton(onClick = { vm.deleteCustomExercise(ce); onBack() }) { Text("刪除這個自訂動作") }
                }
            }
        }

        // 新增一組
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("${LocalDate.ofEpochDay(day)} 新增一組", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumField("重量 kg", weight, { weight = it }, Modifier.weight(1f))
                    NumField("次數", reps, { reps = it }, Modifier.weight(1f), integer = true)
                    NumField("RIR（剩幾下）", rir, { rir = it }, Modifier.weight(1f), integer = true)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = warmup, onCheckedChange = { warmup = it })
                    Text("熱身組（不算入訓練量）")
                    Spacer(Modifier.weight(1f))
                    Button(onClick = {
                        val w = weight.toDoubleOrNull()
                        val r = reps.toIntOrNull()
                        if (w != null && r != null && r > 0) {
                            vm.addSet(WorkoutSet(epochDay = day, exerciseId = ex.id, weightKg = w, reps = r, rir = rir.toIntOrNull(), warmup = warmup))
                        } else vm.toast("請填重量與次數")
                    }) { Text("新增") }
                }
                Text("自體重動作重量填 0（或額外負重）；棒式等計時動作把秒數填在次數。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (today.isNotEmpty()) HorizontalDivider()
                today.forEachIndexed { i, s ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "第 ${i + 1} 組：${s.weightKg.f1()} kg × ${s.reps}" + (s.rir?.let { "（RIR $it）" } ?: "") + if (s.warmup) "　熱身" else "",
                            modifier = Modifier.weight(1f),
                        )
                        Text("1RM≈${Analysis.e1rm(s.weightKg, s.reps).f1()}", style = MaterialTheme.typography.labelSmall)
                        IconButton(onClick = { vm.deleteSet(s) }) { Icon(Icons.Filled.Delete, "刪除") }
                    }
                }
            }
        }

        // 進步紀錄
        val work = mine.filter { !it.warmup }
        if (work.isNotEmpty()) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("進步紀錄", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    val byDay = work.groupBy { it.epochDay }.toSortedMap()
                    val e1rmPts = byDay.map { (d, l) -> Pt(d.toDouble(), l.maxOf { Analysis.e1rm(it.weightKg, it.reps) }) }
                    val best = work.maxBy { Analysis.e1rm(it.weightKg, it.reps) }
                    Text("最佳推估 1RM：${Analysis.e1rm(best.weightKg, best.reps).f1()} kg（${best.weightKg.f1()}×${best.reps}，${LocalDate.ofEpochDay(best.epochDay)}）")
                    Text("最大重量：${work.maxOf { it.weightKg }.f1()} kg")
                    if (e1rmPts.size >= 2) {
                        Text("每次訓練的最佳推估 1RM", style = MaterialTheme.typography.labelMedium)
                        LineChart(e1rmPts, emptyList(), null, unit = "kg")
                        Analysis.slope(e1rmPts.takeLast(8))?.let {
                            Text("近期趨勢：${String.format(java.util.Locale.US, "%+.2f", it.perWeek)} kg/週", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Text("最近幾次：", style = MaterialTheme.typography.labelMedium)
                    byDay.entries.toList().takeLast(5).reversed().forEach { (d, l) ->
                        Text("${LocalDate.ofEpochDay(d)}：" + l.joinToString("、") { "${it.weightKg.f1()}×${it.reps}" }, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun MuscleList(title: String, list: List<String>, speaker: Speaker) {
    Text(title, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 4.dp))
    if (list.isEmpty()) Text("—", style = MaterialTheme.typography.bodySmall)
    list.forEach { item ->
        val (zh, en) = splitZhEn(item)
        if (en == null) {
            Text("・$item", style = MaterialTheme.typography.bodySmall)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("・$zh ", style = MaterialTheme.typography.bodySmall)
                SpeakableEn(en, speaker)
            }
        }
    }
}

/** 點一下念出英文，方便邊看邊背。 */
@Composable
private fun SpeakableEn(en: String, speaker: Speaker) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.clickable { speaker.speak(en) }.padding(vertical = 3.dp),
    ) {
        Text(en, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f, fill = false))
        Icon(Icons.AutoMirrored.Filled.VolumeUp, "發音", Modifier.padding(start = 4.dp).size(16.dp), tint = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun NumField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier, integer: Boolean = false) {
    OutlinedTextField(
        value = value,
        onValueChange = { v -> onChange(v.filter { it.isDigit() || (!integer && it == '.') }) },
        label = { Text(label, maxLines = 1) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = if (integer) KeyboardType.Number else KeyboardType.Decimal),
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomExerciseDialog(onDismiss: () -> Unit, onSave: (CustomExercise) -> Unit) {
    var zh by remember { mutableStateOf("") }
    var en by remember { mutableStateOf("") }
    var group by remember { mutableStateOf(MuscleGroup.CHEST) }
    var equip by remember { mutableStateOf(EquipType.MACHINE) }
    var primary by remember { mutableStateOf("") }
    var syn by remember { mutableStateOf("") }
    var ant by remember { mutableStateOf("") }
    var cues by remember { mutableStateOf("") }
    var groupOpen by remember { mutableStateOf(false) }
    var equipOpen by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("自訂動作") },
        text = {
            Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(zh, { zh = it }, label = { Text("中文名稱") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(en, { en = it }, label = { Text("英文名稱") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                ExposedDropdownMenuBox(expanded = groupOpen, onExpandedChange = { groupOpen = it }) {
                    OutlinedTextField(
                        value = "${group.zh} ${group.en}", onValueChange = {}, readOnly = true, label = { Text("部位") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(groupOpen) },
                        modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable),
                    )
                    ExposedDropdownMenu(expanded = groupOpen, onDismissRequest = { groupOpen = false }) {
                        MuscleGroup.entries.forEach { g -> DropdownMenuItem(text = { Text(g.zh) }, onClick = { group = g; groupOpen = false }) }
                    }
                }
                ExposedDropdownMenuBox(expanded = equipOpen, onExpandedChange = { equipOpen = it }) {
                    OutlinedTextField(
                        value = "${equip.zh} ${equip.en}", onValueChange = {}, readOnly = true, label = { Text("器材") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(equipOpen) },
                        modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable),
                    )
                    ExposedDropdownMenu(expanded = equipOpen, onDismissRequest = { equipOpen = false }) {
                        EquipType.entries.forEach { e -> DropdownMenuItem(text = { Text(e.zh) }, onClick = { equip = e; equipOpen = false }) }
                    }
                }
                OutlinedTextField(primary, { primary = it }, label = { Text("主要肌群（用、分隔）") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(syn, { syn = it }, label = { Text("協同肌群") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(ant, { ant = it }, label = { Text("拮抗肌群") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(cues, { cues = it }, label = { Text("動作要點（每行一點）") }, modifier = Modifier.fillMaxWidth())
                Text("建立後可以在動作頁附上器材照片。", style = MaterialTheme.typography.labelSmall)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (zh.isNotBlank()) {
                    onSave(
                        CustomExercise(
                            id = "custom_" + UUID.randomUUID().toString().take(8),
                            nameZh = zh.trim(), nameEn = en.trim(), muscleGroup = group.name, equipment = equip.name,
                            primaryMuscles = primary, synergists = syn, antagonists = ant, cues = cues,
                        )
                    )
                }
            }) { Text("儲存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}
