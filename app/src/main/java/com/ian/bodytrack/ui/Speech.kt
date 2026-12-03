package com.ian.bodytrack.ui

import android.content.Context
import android.speech.tts.TextToSpeech
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import java.util.Locale

/** 用系統內建 TTS 念英文（離線可用，不需額外套件）。初始化完成前點的字會在就緒後補念。 */
class Speaker(context: Context) : TextToSpeech.OnInitListener {
    private val tts = TextToSpeech(context.applicationContext, this)
    private var ready = false
    private var pending: String? = null

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) return
        tts.language = Locale.US
        tts.setSpeechRate(0.85f)
        ready = true
        pending?.let { speak(it) }
        pending = null
    }

    fun speak(text: String) {
        val t = text.replace("/", ", ")
        if (!ready) {
            pending = t
            return
        }
        tts.speak(t, TextToSpeech.QUEUE_FLUSH, null, t)
    }

    fun shutdown() = tts.shutdown()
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
