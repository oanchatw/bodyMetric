package com.ian.bodytrack.io

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.ian.bodytrack.data.InBodyField
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * InBody 結果單拍照辨識：ML Kit 離線文字辨識（中文＋英文）＋關鍵字規則解析。
 * 解析結果只是預填，使用者確認、修改後才存檔。
 */
object InBodyOcr {

    /** 辨識圖片中的文字，回傳每一行。 */
    suspend fun recognize(context: Context, uri: Uri): List<String> {
        // 先縮小再辨識，避免高解析度照片造成記憶體不足；在背景執行緒解碼
        val image = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val src = android.graphics.ImageDecoder.createSource(context.contentResolver, uri)
            val bmp = android.graphics.ImageDecoder.decodeBitmap(src) { dec, info, _ ->
                val s = maxOf(info.size.width, info.size.height)
                if (s > 2500) dec.setTargetSampleSize((s + 2499) / 2500)
                dec.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
            }
            InputImage.fromBitmap(bmp, 0)
        }
        val recognizer = TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
        return try {
            suspendCancellableCoroutine { cont ->
                recognizer.process(image)
                    .addOnSuccessListener { text ->
                        val lines = text.textBlocks.flatMap { b -> b.lines.map { it.text } }
                        cont.resume(lines)
                    }
                    .addOnFailureListener { cont.resumeWithException(it) }
            }
        } finally {
            recognizer.close()
        }
    }

    /** 各欄位的合理範圍，超出範圍的數字視為抓錯（例如抓到標準範圍）。 */
    private val RANGE: Map<InBodyField, ClosedFloatingPointRange<Double>> = mapOf(
        InBodyField.WEIGHT to 30.0..250.0,
        InBodyField.SMM to 10.0..80.0,
        InBodyField.BFM to 1.0..120.0,
        InBodyField.PBF to 3.0..65.0,
        InBodyField.FFM to 25.0..140.0,
        InBodyField.BMI to 12.0..60.0,
        InBodyField.VFA to 5.0..400.0,
        InBodyField.BMR to 800.0..4500.0,
        InBodyField.SCORE to 20.0..120.0,
        InBodyField.TBW to 15.0..100.0,
        InBodyField.ICW to 10.0..65.0,
        InBodyField.ECW to 5.0..40.0,
        InBodyField.ECW_RATIO to 0.30..0.45,
        InBodyField.PROTEIN to 4.0..30.0,
        InBodyField.MINERAL to 1.5..10.0,
        InBodyField.PHASE to 2.0..15.0,
    )
    private val SEG_LEAN = 1.0..60.0
    private val SEG_FAT = 0.1..40.0

    private val NUM = Regex("""\d+(?:\.\d+)?""")

    private fun norm(s: String) = s.replace(" ", "").replace("　", "").lowercase()

    private fun numbersAfterKeyword(line: String, keyword: String): List<Double> {
        val idx = norm(line).indexOf(norm(keyword))
        // 粗略對應：取關鍵字之後的文字（去空白後的位置與原字串接近即可）
        val tail = if (idx >= 0) line.substring(minOf(line.length, idx + keyword.length)) else line
        return NUM.findAll(tail).mapNotNull { it.value.toDoubleOrNull() }.toList()
    }

    /** 從第 occurrence 次出現關鍵字的那行（含下兩行）找第一個落在合理範圍內的數字。 */
    private fun find(lines: List<String>, keywords: List<String>, range: ClosedFloatingPointRange<Double>, occurrence: Int = 1): Double? {
        var seen = 0
        for (i in lines.indices) {
            val kw = keywords.firstOrNull { norm(lines[i]).contains(norm(it)) } ?: continue
            seen++
            if (seen < occurrence) continue
            val candidates = numbersAfterKeyword(lines[i], kw) +
                lines.drop(i + 1).take(2).flatMap { l -> NUM.findAll(l).mapNotNull { it.value.toDoubleOrNull() }.toList() }
            return candidates.firstOrNull { it in range }
        }
        return null
    }

    fun parse(lines: List<String>): Map<InBodyField, Double?> {
        val out = mutableMapOf<InBodyField, Double?>()
        InBodyField.entries.forEach { f ->
            RANGE[f]?.let { r -> out[f] = find(lines, f.keywords, r) }
        }
        // 分段：第一次出現是肌肉量，第二次出現是脂肪量
        val segs = listOf(
            Triple(InBodyField.LEAN_RA, InBodyField.FAT_RA, InBodyField.LEAN_RA.keywords),
            Triple(InBodyField.LEAN_LA, InBodyField.FAT_LA, InBodyField.LEAN_LA.keywords),
            Triple(InBodyField.LEAN_TRUNK, InBodyField.FAT_TRUNK, InBodyField.LEAN_TRUNK.keywords),
            Triple(InBodyField.LEAN_RL, InBodyField.FAT_RL, InBodyField.LEAN_RL.keywords),
            Triple(InBodyField.LEAN_LL, InBodyField.FAT_LL, InBodyField.LEAN_LL.keywords),
        )
        segs.forEach { (lean, fat, kws) ->
            out[lean] = find(lines, kws, SEG_LEAN, 1)
            out[fat] = find(lines, kws, SEG_FAT, 2)
        }
        // 用體重 − 體脂肪量 補去脂體重
        if (out[InBodyField.FFM] == null) {
            val w = out[InBodyField.WEIGHT]; val f = out[InBodyField.BFM]
            if (w != null && f != null) out[InBodyField.FFM] = w - f
        }
        return out
    }
}
