package com.ian.bodytrack.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.BasalMetabolicRateRecord
import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.LeanBodyMassRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.ian.bodytrack.data.BodyComp
import java.time.Instant
import kotlin.math.abs
import kotlin.reflect.KClass

/**
 * 從 Health Connect 讀取體重、體脂、去脂體重、基礎代謝。
 * OMRON connect、Google Fit、Pixel Watch 等 App 只要有寫入 Health Connect 就能讀到。
 */
object HealthConnectSync {

    val permissions: Set<String> = setOf(
        HealthPermission.getReadPermission(WeightRecord::class),
        HealthPermission.getReadPermission(BodyFatRecord::class),
        HealthPermission.getReadPermission(LeanBodyMassRecord::class),
        HealthPermission.getReadPermission(BasalMetabolicRateRecord::class),
    )

    /** 讀取超過 30 天前的歷史資料需要的額外權限（Android 14+ 支援）。 */
    const val HISTORY_PERMISSION = "android.permission.health.READ_HEALTH_DATA_HISTORY"

    /** 實際請求的權限：必要權限＋歷史資料權限（可不給）。 */
    val requestPermissions: Set<String> = permissions + HISTORY_PERMISSION

    fun status(context: Context): Int = HealthConnectClient.getSdkStatus(context)

    fun isAvailable(context: Context): Boolean = status(context) == HealthConnectClient.SDK_AVAILABLE

    suspend fun hasPermissions(context: Context): Boolean =
        HealthConnectClient.getOrCreate(context).permissionController.getGrantedPermissions().containsAll(permissions)

    private suspend fun <T : Record> readAll(client: HealthConnectClient, type: KClass<T>, since: Instant): List<T> {
        val out = mutableListOf<T>()
        var token: String? = null
        do {
            val resp = client.readRecords(
                ReadRecordsRequest(
                    recordType = type,
                    timeRangeFilter = TimeRangeFilter.after(since),
                    pageSize = 1000,
                    pageToken = token,
                )
            )
            out += resp.records
            token = resp.pageToken
        } while (token != null)
        return out
    }

    /**
     * 讀取 since 之後的資料，把同一時間（±3 分鐘）的體重與體脂合併成一筆。
     * 只有體重的紀錄也會保留；沒有體重的體脂紀錄則略過。
     */
    suspend fun read(context: Context, since: Instant): List<BodyComp> {
        val client = HealthConnectClient.getOrCreate(context)
        val weights = readAll(client, WeightRecord::class, since)
        val fats = readAll(client, BodyFatRecord::class, since)
        val leans = readAll(client, LeanBodyMassRecord::class, since)
        val bmrs = readAll(client, BasalMetabolicRateRecord::class, since)
        val window = 3 * 60 * 1000L

        return weights.map { w ->
            val t = w.time.toEpochMilli()
            val kg = w.weight.inKilograms
            val bf = fats.filter { abs(it.time.toEpochMilli() - t) <= window }
                .minByOrNull { abs(it.time.toEpochMilli() - t) }?.percentage?.value
            val lean = leans.filter { abs(it.time.toEpochMilli() - t) <= window }
                .minByOrNull { abs(it.time.toEpochMilli() - t) }?.mass?.inKilograms
            val bmr = bmrs.filter { abs(it.time.toEpochMilli() - t) <= window }
                .minByOrNull { abs(it.time.toEpochMilli() - t) }?.basalMetabolicRate?.inKilocaloriesPerDay
            val fatMass = when {
                bf != null -> kg * bf / 100.0
                lean != null -> kg - lean
                else -> null
            }
            BodyComp(
                timestamp = t,
                weight = kg,
                bodyFatPct = bf ?: fatMass?.let { it / kg * 100.0 },
                fatMass = fatMass,
                rmr = bmr,
                source = w.metadata.dataOrigin.packageName,
            )
        }
    }
}
