package com.ian.bodytrack.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ian.bodytrack.MainViewModel
import com.ian.bodytrack.health.HealthConnectSync
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun DataScreen(vm: MainViewModel, modifier: Modifier = Modifier) {
    val m by vm.measurements.collectAsStateWithLifecycle()
    val b by vm.bodyComp.collectAsStateWithLifecycle()
    val sk by vm.skinfolds.collectAsStateWithLifecycle()
    val sets by vm.workoutSets.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val today = LocalDate.now().toString().replace("-", "")

    val importOmron = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { vm.importOmron(it) } }
    val importBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { vm.importBackup(it) } }
    val exportMeasure = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri -> uri?.let { vm.exportMeasurementsCsv(it) } }
    val exportSkin = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri -> uri?.let { vm.exportSkinfoldCsv(it) } }
    val exportOmron = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri -> uri?.let { vm.exportBodyCompCsv(it) } }
    val exportInBody = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri -> uri?.let { vm.exportInBodyCsv(it) } }
    val exportWorkout = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri -> uri?.let { vm.exportWorkoutCsv(it) } }
    val exportJson = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri -> uri?.let { vm.exportBackup(it) } }

    val hcPermission = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { granted ->
        if (granted.containsAll(HealthConnectSync.permissions)) vm.syncHealthConnect(fullYear = true)
        else vm.toast("沒有取得 Health Connect 讀取權限")
    }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("資料", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text("皮尺量測：${m.size} 筆　脂肪夾：${sk.size} 筆")
                Text("體組成：${b.size} 筆（Health Connect ${b.count { it.source != null && it.source != "omron_csv" }} 筆）")
                Text("重訓：${sets.size} 組，${sets.map { it.epochDay }.distinct().size} 天")
            }
        }

        Text("自動同步（Health Connect）", style = MaterialTheme.typography.titleMedium)
        Text(
            "OMRON connect、Google Fit、Pixel Watch 等 App 若有把體重、體脂寫入 Health Connect，這裡就能讀取。" +
                "請先在 OMRON connect 的設定中開啟與 Health Connect 的連動（若你的地區版本支援）。和 Omron CSV 同一時間的資料會自動略過，避免重複。",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(onClick = {
            when (HealthConnectSync.status(context)) {
                HealthConnectClient.SDK_AVAILABLE -> scope.launch {
                    if (HealthConnectSync.hasPermissions(context)) vm.syncHealthConnect(fullYear = false)
                    else hcPermission.launch(HealthConnectSync.requestPermissions)
                }
                HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> vm.toast("請先更新 Health Connect")
                else -> vm.toast("這台手機沒有可用的 Health Connect")
            }
        }, Modifier.fillMaxWidth()) { Text("從 Health Connect 同步新資料") }
        OutlinedButton(onClick = {
            if (HealthConnectSync.isAvailable(context)) hcPermission.launch(HealthConnectSync.requestPermissions)
            else vm.toast("這台手機沒有可用的 Health Connect")
        }, Modifier.fillMaxWidth()) { Text("授權並重新讀取近一年") }

        Text("匯入", style = MaterialTheme.typography.titleMedium)
        Button(onClick = { importOmron.launch(arrayOf("text/*", "text/csv", "text/comma-separated-values", "application/octet-stream")) }, Modifier.fillMaxWidth()) {
            Text("匯入 Omron CSV（重複的時間會覆蓋）")
        }
        OutlinedButton(onClick = { importBackup.launch(arrayOf("application/json", "text/*", "application/octet-stream")) }, Modifier.fillMaxWidth()) {
            Text("從 JSON 備份還原（會取代目前資料）")
        }

        Text("匯出給 Claude 分析", style = MaterialTheme.typography.titleMedium)
        Button(onClick = { exportJson.launch("bodytrack_backup_$today.json") }, Modifier.fillMaxWidth()) { Text("匯出完整備份 JSON（建議）") }
        OutlinedButton(onClick = { exportMeasure.launch("tape_$today.csv") }, Modifier.fillMaxWidth()) { Text("匯出皮尺量測 CSV") }
        OutlinedButton(onClick = { exportSkin.launch("skinfold_$today.csv") }, Modifier.fillMaxWidth()) { Text("匯出脂肪夾 CSV") }
        OutlinedButton(onClick = { exportOmron.launch("bodycomp_$today.csv") }, Modifier.fillMaxWidth()) { Text("匯出體組成 CSV") }
        OutlinedButton(onClick = { exportInBody.launch("inbody_$today.csv") }, Modifier.fillMaxWidth()) { Text("匯出 InBody CSV") }
        OutlinedButton(onClick = { exportWorkout.launch("workout_$today.csv") }, Modifier.fillMaxWidth()) { Text("匯出重訓紀錄 CSV") }
        OutlinedButton(onClick = { clipboard.setText(AnnotatedString(vm.buildSummary())); vm.toast("已複製") }, Modifier.fillMaxWidth()) {
            Text("複製分析摘要（直接貼到對話）")
        }
        OutlinedButton(onClick = {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, vm.buildSummary())
            }
            context.startActivity(Intent.createChooser(send, "分享分析摘要"))
        }, Modifier.fillMaxWidth()) { Text("分享分析摘要") }
        Text(
            "完整備份 JSON 包含骨架、皮尺、脂肪夾、InBody、體組成、重訓紀錄、自訂動作。照片（器材、進度照片）只記錄手機上的位置，不含照片本身：要給 Claude 看照片，請在「量測 → 照片」選取後分享。",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
