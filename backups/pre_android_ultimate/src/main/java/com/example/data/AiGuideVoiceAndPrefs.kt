package com.example.data

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.game.guide.AiGuideLang
import com.example.game.guide.AiGuideSettings
import com.example.game.guide.SmartAiGuideEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

/**
 * Lightweight persisted preferences for the AI Guide system.
 * Keeps user's preferred language, voice settings, speech rate, and non-intrusive toggles across restarts.
 */
class AiGuidePrefsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): AiGuideSettings = AiGuideSettings(
        preferredLang = AiGuideLang.fromCode(prefs.getString(KEY_LANG, AiGuideLang.AUTO.code)),
        voiceOutputEnabled = prefs.getBoolean(KEY_VOICE_ENABLED, true),
        speechRate = prefs.getFloat(KEY_SPEECH_RATE, 1.0f).coerceIn(0.75f, 1.35f),
        onlineAiPreferred = prefs.getBoolean(KEY_ONLINE_AI, false),
        autoTipsEnabled = prefs.getBoolean(KEY_AUTO_TIPS, false),
        showFloatingOrb = prefs.getBoolean(KEY_SHOW_ORB, true)
    )

    fun save(settings: AiGuideSettings) {
        prefs.edit()
            .putString(KEY_LANG, settings.preferredLang.code)
            .putBoolean(KEY_VOICE_ENABLED, settings.voiceOutputEnabled)
            .putFloat(KEY_SPEECH_RATE, settings.speechRate.coerceIn(0.75f, 1.35f))
            .putBoolean(KEY_ONLINE_AI, settings.onlineAiPreferred)
            .putBoolean(KEY_AUTO_TIPS, settings.autoTipsEnabled)
            .putBoolean(KEY_SHOW_ORB, settings.showFloatingOrb)
            .apply()
    }

    companion object {
        const val PREFS_NAME = "zs3d_ai_guide_prefs"
        private const val KEY_LANG = "preferred_lang"
        private const val KEY_VOICE_ENABLED = "voice_output_enabled"
        private const val KEY_SPEECH_RATE = "speech_rate"
        private const val KEY_ONLINE_AI = "online_ai_preferred"
        private const val KEY_AUTO_TIPS = "auto_tips_enabled"
        private const val KEY_SHOW_ORB = "show_floating_orb"
    }
}

/**
 * Full Text-to-Speech (output) + SpeechRecognizer (voice input) controller for the Smart AI Guide.
 * Fails gracefully on devices, emulators, or Robolectric tests lacking speech engines or AR voice packs.
 */
class AiGuideVoiceController(context: Context) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private var tts: TextToSpeech? = null
    private var speechRecognizer: SpeechRecognizer? = null

    @Volatile private var ready = false
    @Volatile private var muted = false
    @Volatile private var speechRate = 1.0f
    @Volatile private var pendingSpeech: Pair<String, Boolean>? = null

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _voiceError = MutableStateFlow<String?>(null)
    val voiceError: StateFlow<String?> = _voiceError.asStateFlow()

    private val _rmsLevel = MutableStateFlow(0f)
    val rmsLevel: StateFlow<Float> = _rmsLevel.asStateFlow()

    private val _ttsAvailable = MutableStateFlow(false)
    val ttsAvailable: StateFlow<Boolean> = _ttsAvailable.asStateFlow()

    private val _usedOfflineStt = MutableStateFlow(false)
    val usedOfflineStt: StateFlow<Boolean> = _usedOfflineStt.asStateFlow()

    @Volatile private var hasRetriedOnlineStt = false

    val isRecognitionAvailable: Boolean
        get() = try {
            SpeechRecognizer.isRecognitionAvailable(appContext)
        } catch (_: Throwable) {
            false
        }

    init {
        initTts()
    }

    private fun initTts() {
        try {
            tts = TextToSpeech(appContext) { status ->
                ready = status == TextToSpeech.SUCCESS
                _ttsAvailable.value = ready
                if (ready) {
                    runCatching {
                        tts?.setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_ASSISTANT)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                .build()
                        )
                    }
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            _isSpeaking.value = true
                        }
                        override fun onDone(utteranceId: String?) {
                            _isSpeaking.value = false
                        }
                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            _isSpeaking.value = false
                        }
                        override fun onError(utteranceId: String?, errorCode: Int) {
                            _isSpeaking.value = false
                        }
                    })
                    val queued = pendingSpeech
                    pendingSpeech = null
                    if (queued != null && !muted) {
                        speakInternal(queued.first, queued.second)
                    }
                }
            }
        } catch (t: Throwable) {
            Log.w("AiGuideVoice", "TTS unavailable: ${t.message}")
            ready = false
            _ttsAvailable.value = false
            tts = null
        }
    }

    fun updateSettings(settings: AiGuideSettings) {
        muted = !settings.voiceOutputEnabled
        speechRate = settings.speechRate.coerceIn(0.75f, 1.35f)
        if (muted) stopSpeaking()
    }

    fun speak(text: String, isAr: Boolean) {
        val clean = sanitizeForSpeech(text)
        if (muted || clean.isBlank()) return
        if (!ready) {
            pendingSpeech = clean to isAr
            return
        }
        speakInternal(clean, isAr)
    }

    private fun selectBestVoice(engine: TextToSpeech, targetLang: String) {
        try {
            val matching = engine.voices
                ?.filter { it.locale?.language.equals(targetLang, ignoreCase = true) }
                .orEmpty()
            if (matching.isEmpty()) return
            // Prefer offline local voices first, then highest quality installed voice
            val best = matching.sortedWith(
                compareByDescending<android.speech.tts.Voice> { !it.isNetworkConnectionRequired }
                    .thenByDescending { it.quality }
            ).firstOrNull()
            if (best != null) {
                engine.voice = best
            }
        } catch (_: Throwable) {
        }
    }

    private fun speakInternal(text: String, isAr: Boolean) {
        val engine = tts ?: return
        try {
            val targetLocale = if (isAr) Locale("ar") else Locale.US
            val res = engine.setLanguage(targetLocale)
            if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                if (isAr) {
                    _voiceError.value = "حزمة الصوت العربية غير مثبتة على الجهاز — يظهر الرد مكتوباً."
                    _isSpeaking.value = false
                    return
                }
                engine.setLanguage(Locale.ENGLISH)
            }
            selectBestVoice(engine, if (isAr) "ar" else "en")
            _voiceError.value = null
            engine.setPitch(1.0f)
            engine.setSpeechRate((if (isAr) 0.98f else 1.0f) * speechRate)
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "zs3d_smart_guide")
        } catch (t: Throwable) {
            Log.w("AiGuideVoice", "Speak failed: ${t.message}")
            _isSpeaking.value = false
        }
    }

    fun stopSpeaking() {
        pendingSpeech = null
        _isSpeaking.value = false
        try {
            tts?.stop()
        } catch (_: Throwable) {
        }
    }

    fun clearError() {
        _voiceError.value = null
    }

    /**
     * Starts live voice recognition ONLY when explicitly invoked by the player pressing the Mic button.
     * Supports Arabic & English auto-detection (API 34+ multi-lang hints + transliteration matching)
     * and offline-first preference with graceful single retry if the offline pack isn't installed.
     */
    fun startListening(isAr: Boolean, autoDetectLang: Boolean = true, onFinalResult: (String) -> Unit) {
        stopSpeaking()
        hasRetriedOnlineStt = false
        _voiceError.value = null
        _partialTranscript.value = ""
        _rmsLevel.value = 0f
        if (!isRecognitionAvailable) {
            _voiceError.value = if (isAr) {
                "التعرّف الصوتي غير متوفر على هذا الجهاز — يمكنك الكتابة مباشرة."
            } else {
                "Voice recognition is unavailable on this device — you can type instead."
            }
            _isListening.value = false
            return
        }
        startRecognizerInternal(isAr = isAr, autoDetectLang = autoDetectLang, preferOffline = true, onFinalResult = onFinalResult)
    }

    private fun startRecognizerInternal(
        isAr: Boolean,
        autoDetectLang: Boolean,
        preferOffline: Boolean,
        onFinalResult: (String) -> Unit
    ) {
        _usedOfflineStt.value = preferOffline
        mainHandler.post {
            try {
                speechRecognizer?.destroy()
                val sr = SpeechRecognizer.createSpeechRecognizer(appContext)
                speechRecognizer = sr
                sr.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        _isListening.value = true
                    }
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {
                        // Normalize typical speech range (-2dB..10dB) into smooth 0f..1f animation driver
                        _rmsLevel.value = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    }
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() {
                        _isListening.value = false
                        _rmsLevel.value = 0f
                    }
                    override fun onError(error: Int) {
                        _rmsLevel.value = 0f
                        // If offline pack isn't installed, automatically retry once allowing online recognition
                        val offlinePackMissing = error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ||
                            error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ||
                            error == SpeechRecognizer.ERROR_SERVER_DISCONNECTED
                        if (preferOffline && !hasRetriedOnlineStt && offlinePackMissing) {
                            hasRetriedOnlineStt = true
                            startRecognizerInternal(isAr, autoDetectLang, preferOffline = false, onFinalResult = onFinalResult)
                            return
                        }
                        _isListening.value = false
                        _voiceError.value = when (error) {
                            SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                                if (isAr) "لم أسمع صوتاً واضحاً، اضغط الميكروفون وحاول مجدداً." else "Didn't catch that — tap the mic and try again."
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                                if (isAr) "يلزم منح صلاحية الميكروفون للاستماع الصوتي." else "Microphone permission is required for voice input."
                            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                                if (isAr) "التعرّف الصوتي يحتاج إنترنت أو حزمة لغة محلية منزّلة." else "Voice input needs internet or an offline speech pack."
                            else ->
                                if (isAr) "تعذّر استخدام الميكروفون حالياً — يمكنك الكتابة." else "Voice input unavailable right now — please type."
                        }
                    }
                    override fun onResults(results: Bundle?) {
                        _isListening.value = false
                        _rmsLevel.value = 0f
                        val candidates = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                        val best = SmartAiGuideEngine.selectBestTranscript(candidates)
                        _partialTranscript.value = ""
                        if (best.isNotEmpty()) onFinalResult(best)
                    }
                    override fun onPartialResults(partialResults: Bundle?) {
                        val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim().orEmpty()
                        if (partial.isNotEmpty()) _partialTranscript.value = partial
                    }
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (isAr) "ar-SA" else "en-US")
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, if (isAr) "ar-SA" else "en-US")
                    putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, false)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                    putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, preferOffline)
                    if (autoDetectLang && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        putExtra(RecognizerIntent.EXTRA_ENABLE_LANGUAGE_DETECTION, true)
                        putStringArrayListExtra(
                            RecognizerIntent.EXTRA_LANGUAGE_DETECTION_ALLOWED_LANGUAGES,
                            arrayListOf("ar-SA", "en-US")
                        )
                    }
                }
                sr.startListening(intent)
                _isListening.value = true
            } catch (t: Throwable) {
                Log.w("AiGuideVoice", "STT start failed: ${t.message}")
                _isListening.value = false
                _rmsLevel.value = 0f
                _voiceError.value = if (isAr) {
                    "تعذّر تشغيل الميكروفون — استخدم الكتابة."
                } else {
                    "Unable to start microphone — please type."
                }
            }
        }
    }

    fun stopListening() {
        _rmsLevel.value = 0f
        mainHandler.post {
            try {
                speechRecognizer?.stopListening()
                speechRecognizer?.cancel()
            } catch (_: Throwable) {
            } finally {
                _isListening.value = false
            }
        }
    }

    fun release() {
        pendingSpeech = null
        ready = false
        _isSpeaking.value = false
        _isListening.value = false
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Throwable) {
        } finally {
            tts = null
        }
        mainHandler.post {
            try {
                speechRecognizer?.destroy()
            } catch (_: Throwable) {
            } finally {
                speechRecognizer = null
            }
        }
    }

    companion object {
        /** Strips emojis and bullet glyphs so TTS reads natural sentences smoothly. */
        fun sanitizeForSpeech(raw: String): String =
            raw.replace(Regex("[📊🎯⚠️🔒📌❤️⚡🔫🎒✅💡🛒🧟🎮🌐🛡️⚙️🎓•\\uD83C-\\uDBFF\\uDC00-\\uDFFF]"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
    }
}
