package com.example.data

import android.content.Context
import android.speech.tts.TextToSpeech
import android.util.Log
import java.util.Locale

/**
 * Zero-permission offline voice narrator for the Smart AI Guide using Android TextToSpeech.
 * Fails gracefully on devices/tests without TTS engines or Arabic language packs.
 */
class TutorialVoiceController(context: Context) {
    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    @Volatile private var ready = false
    @Volatile private var muted = false
    @Volatile private var pendingSpeech: Pair<String, Boolean>? = null

    init {
        try {
            tts = TextToSpeech(appContext) { status ->
                ready = status == TextToSpeech.SUCCESS
                if (ready) {
                    val queued = pendingSpeech
                    pendingSpeech = null
                    if (queued != null && !muted) {
                        speakInternal(queued.first, queued.second)
                    }
                }
            }
        } catch (t: Throwable) {
            Log.w("TutorialVoice", "TTS unavailable: ${t.message}")
            ready = false
            tts = null
        }
    }

    fun setMuted(isMuted: Boolean) {
        muted = isMuted
        if (isMuted) stop()
    }

    fun speak(text: String, isAr: Boolean) {
        if (muted || text.isBlank()) return
        if (!ready) {
            pendingSpeech = text to isAr
            return
        }
        speakInternal(text, isAr)
    }

    private fun speakInternal(text: String, isAr: Boolean) {
        val engine = tts ?: return
        try {
            val targetLocale = if (isAr) Locale("ar") else Locale.US
            val res = engine.setLanguage(targetLocale)
            if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                // Graceful fallback: don't speak garbled text if Arabic pack isn't installed.
                if (isAr) return
                engine.setLanguage(Locale.ENGLISH)
            }
            engine.setSpeechRate(if (isAr) 0.96f else 1.0f)
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "ai_guide_utterance")
        } catch (t: Throwable) {
            Log.w("TutorialVoice", "Speak failed: ${t.message}")
        }
    }

    fun stop() {
        try {
            tts?.stop()
        } catch (_: Throwable) {
        }
    }

    fun release() {
        pendingSpeech = null
        ready = false
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Throwable) {
        } finally {
            tts = null
        }
    }
}
