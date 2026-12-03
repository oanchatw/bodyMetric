package com.ian.bodytrack.ui

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import android.util.Log
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import java.util.Locale

/**
 * 用系統內建 TTS 念英文／日文（離線可用，不需額外套件），一律選成年男聲。
 * 初始化完成前點的字會在就緒後補念。
 */
class Speaker(context: Context) : TextToSpeech.OnInitListener {
    private val appContext = context.applicationContext
    private val tts = TextToSpeech(appContext, this)
    private var ready = false
    private var pending: Pair<String, Locale>? = null
    private val voiceCache = mutableMapOf<String, Voice?>()

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) return
        tts.setSpeechRate(0.85f)
        ready = true
        pending?.let { (t, l) -> speak(t, l) }
        pending = null
    }

    /**
     * 選該語言的男聲：Google TTS 的代號 en-US 為 iom／iol／tpd，ja-JP 為 jac／jad。
     * 只用已下載的離線聲音；沒有男聲就用該語言任一已安裝聲音。
     */
    private fun voiceFor(locale: Locale): Voice? = voiceCache.getOrPut(locale.toLanguageTag()) {
        val voices = runCatching { tts.voices }.getOrNull().orEmpty().filter {
            it.locale.language == locale.language && it.locale.country == locale.country &&
                !it.isNetworkConnectionRequired && TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty()
        }
        val ids = MALE_VOICE_IDS[locale.language].orEmpty()
        val male = ids.firstNotNullOfOrNull { id -> voices.firstOrNull { it.name.contains("-x-$id-") } }
        Log.i("Speaker", "${locale.toLanguageTag()} voices: ${voices.map { it.name }}, picked: ${male?.name}")
        male ?: voices.firstOrNull()
    }

    fun speak(text: String, locale: Locale = Locale.US) {
        val t = text.replace("/", ", ")
        if (!ready) {
            pending = t to locale
            return
        }
        val voice = voiceFor(locale)
        if (voice != null) {
            tts.voice = voice
        } else {
            val r = tts.setLanguage(locale)
            if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
                Toast.makeText(appContext, "手機沒有${locale.displayLanguage}語音：請到 設定 → 系統 → 語言 → 文字轉語音 下載", Toast.LENGTH_LONG).show()
                return
            }
        }
        tts.speak(t, TextToSpeech.QUEUE_FLUSH, null, t)
    }

    fun shutdown() = tts.shutdown()

    private companion object {
        val MALE_VOICE_IDS = mapOf(
            "en" to listOf("iom", "iol", "tpd"),
            "ja" to listOf("jac", "jad"),
        )
    }
}

@Composable
fun rememberSpeaker(): Speaker {
    val context = LocalContext.current
    val speaker = remember { Speaker(context) }
    DisposableEffect(speaker) { onDispose { speaker.shutdown() } }
    return speaker
}

/** 把「胸大肌 Pectoralis major」拆成中文與英文；沒有英文時第二項為 null。 */
fun splitZhEn(s: String): Pair<String, String?> {
    val i = s.indexOfFirst { it in 'A'..'Z' || it in 'a'..'z' }
    return if (i < 0) s to null else s.substring(0, i).trim() to s.substring(i).trim()
}
