package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AiGuideVoiceController
import com.example.game.guide.AiGuideChatMessage
import com.example.game.guide.AiGuideLang
import com.example.game.guide.AiGuideLiveContext
import com.example.game.guide.AiGuideMood
import com.example.game.guide.AiGuideRemoteProvider
import com.example.game.guide.AiGuideSettings
import com.example.game.guide.AiGuideSource
import com.example.game.guide.SmartAiGuideEngine
import com.example.game.guide.UnavailableRemoteProvider
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.BunkerCard
import com.example.ui.theme.BunkerCardHigh
import com.example.ui.theme.BunkerOutline
import com.example.ui.theme.EmeraldBio
import com.example.ui.theme.HazardAmber
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.SignalCyan
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Animated tactical AI Guide character with live expressions:
 * blinking eyes, mood-colored visor/aura, thinking dots, alert pulse,
 * and animated equalizer mouth synchronized with speech output.
 */
@Composable
fun AiGuideCharacterAvatar(
    mood: AiGuideMood,
    isSpeaking: Boolean = false,
    isListening: Boolean = false,
    audioLevel: Float = 0f,
    sizeDp: Dp = 56.dp,
    modifier: Modifier = Modifier
) {
    val effectiveMood = when {
        isListening -> AiGuideMood.THINKING
        isSpeaking -> AiGuideMood.SPEAKING
        else -> mood
    }
    val accent = when (effectiveMood) {
        AiGuideMood.ALERT -> AlertCrimson
        AiGuideMood.HAPPY -> EmeraldBio
        AiGuideMood.TIP -> HazardAmber
        AiGuideMood.THINKING -> HazardAmber
        AiGuideMood.SPEAKING -> SignalCyan
        AiGuideMood.IDLE -> SignalCyan
    }

    val anim = rememberInfiniteTransition(label = "ai_char")
    val wavePhase by anim.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing)),
        label = "wave"
    )
    val bob by anim.animateFloat(
        initialValue = -1.6f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "bob"
    )
    val blinkCycle by anim.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3400, easing = LinearEasing)),
        label = "blink"
    )
    val orbitDeg by anim.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(6500, easing = LinearEasing)),
        label = "orbit"
    )

    val blinking = blinkCycle > 0.94f && effectiveMood != AiGuideMood.ALERT

    Box(modifier = modifier.size(sizeDp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.5f + bob * (h / 56f)
            val r = minOf(w, h) * 0.44f

            // Ambient radial glow behind character
            drawCircle(
                brush = Brush.radialGradient(listOf(accent.copy(alpha = 0.42f), Color.Transparent), center = Offset(cx, cy), radius = r * 1.3f),
                radius = r * 1.3f,
                center = Offset(cx, cy)
            )
            // Live microphone audio-level pulse ring when listening
            if (isListening) {
                val lvl = audioLevel.coerceIn(0f, 1f)
                val pulseR = r * (1.06f + lvl * 0.24f)
                drawCircle(
                    color = HazardAmber.copy(alpha = 0.25f + lvl * 0.45f),
                    radius = pulseR,
                    center = Offset(cx, cy),
                    style = Stroke(width = (w * 0.04f).coerceAtLeast(2f))
                )
            }
            // Rotating radar halo ring
            drawCircle(
                color = accent.copy(alpha = if (isSpeaking || isListening) 0.9f else 0.5f),
                radius = r * 1.04f,
                center = Offset(cx, cy),
                style = Stroke(width = (w * 0.032f).coerceAtLeast(1.8f))
            )
            val rad = Math.toRadians(orbitDeg.toDouble())
            drawCircle(
                color = if (isListening) HazardAmber else accent,
                radius = (w * 0.055f).coerceAtLeast(2.6f),
                center = Offset(cx + cos(rad).toFloat() * r * 1.04f, cy + sin(rad).toFloat() * r * 1.04f)
            )

            // Tactical antenna on top
            val antTop = Offset(cx, cy - r * 0.92f)
            drawLine(
                color = BunkerOutline,
                start = Offset(cx, cy - r * 0.62f),
                end = antTop,
                strokeWidth = (w * 0.045f).coerceAtLeast(2f),
                cap = StrokeCap.Round
            )
            drawCircle(color = accent, radius = (w * 0.06f).coerceAtLeast(2.8f), center = antTop)

            // Rounded helmet/head shell
            val headW = r * 1.48f
            val headH = r * 1.24f
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(Color(0xFF283A36), ObsidianNight), startY = cy - headH * 0.5f, endY = cy + headH * 0.5f),
                topLeft = Offset(cx - headW * 0.5f, cy - headH * 0.5f),
                size = Size(headW, headH),
                cornerRadius = CornerRadius(r * 0.36f, r * 0.36f)
            )
            drawRoundRect(
                color = accent.copy(alpha = 0.72f),
                topLeft = Offset(cx - headW * 0.5f, cy - headH * 0.5f),
                size = Size(headW, headH),
                cornerRadius = CornerRadius(r * 0.36f, r * 0.36f),
                style = Stroke(width = (w * 0.028f).coerceAtLeast(1.4f))
            )

            // Side headset ear-cups
            val earW = r * 0.17f
            val earH = r * 0.44f
            drawRoundRect(accent.copy(alpha = 0.85f), Offset(cx - headW * 0.5f - earW * 0.65f, cy - earH * 0.5f), Size(earW, earH), CornerRadius(earW * 0.5f))
            drawRoundRect(accent.copy(alpha = 0.85f), Offset(cx + headW * 0.5f - earW * 0.35f, cy - earH * 0.5f), Size(earW, earH), CornerRadius(earW * 0.5f))

            // Dark visor screen inside helmet
            val visorW = headW * 0.78f
            val visorH = headH * 0.62f
            drawRoundRect(
                color = Color(0xFF071110),
                topLeft = Offset(cx - visorW * 0.5f, cy - visorH * 0.54f),
                size = Size(visorW, visorH),
                cornerRadius = CornerRadius(r * 0.2f, r * 0.2f)
            )

            // Expressive eyes inside visor
            val eyeY = cy - visorH * 0.12f
            val eyeSpacing = visorW * 0.24f
            val eyeR = (r * 0.14f).coerceAtLeast(2.2f)
            if (blinking) {
                drawLine(accent, Offset(cx - eyeSpacing - eyeR, eyeY), Offset(cx - eyeSpacing + eyeR, eyeY), (eyeR * 0.55f).coerceAtLeast(1.8f), cap = StrokeCap.Round)
                drawLine(accent, Offset(cx + eyeSpacing - eyeR, eyeY), Offset(cx + eyeSpacing + eyeR, eyeY), (eyeR * 0.55f).coerceAtLeast(1.8f), cap = StrokeCap.Round)
            } else if (effectiveMood == AiGuideMood.HAPPY) {
                val smileL = Path().apply {
                    moveTo(cx - eyeSpacing - eyeR, eyeY + eyeR * 0.2f)
                    quadraticTo(cx - eyeSpacing, eyeY - eyeR * 0.85f, cx - eyeSpacing + eyeR, eyeY + eyeR * 0.2f)
                }
                val smileR = Path().apply {
                    moveTo(cx + eyeSpacing - eyeR, eyeY + eyeR * 0.2f)
                    quadraticTo(cx + eyeSpacing, eyeY - eyeR * 0.85f, cx + eyeSpacing + eyeR, eyeY + eyeR * 0.2f)
                }
                val sw = (eyeR * 0.55f).coerceAtLeast(1.8f)
                drawPath(smileL, accent, style = Stroke(sw, cap = StrokeCap.Round))
                drawPath(smileR, accent, style = Stroke(sw, cap = StrokeCap.Round))
            } else {
                drawCircle(accent, radius = eyeR, center = Offset(cx - eyeSpacing, eyeY))
                drawCircle(accent, radius = eyeR, center = Offset(cx + eyeSpacing, eyeY))
                drawCircle(Color.White.copy(alpha = 0.85f), radius = eyeR * 0.35f, center = Offset(cx - eyeSpacing - eyeR * 0.25f, eyeY - eyeR * 0.25f))
                drawCircle(Color.White.copy(alpha = 0.85f), radius = eyeR * 0.35f, center = Offset(cx + eyeSpacing - eyeR * 0.25f, eyeY - eyeR * 0.25f))
                if (effectiveMood == AiGuideMood.ALERT) {
                    val browSw = (eyeR * 0.45f).coerceAtLeast(1.5f)
                    drawLine(accent, Offset(cx - eyeSpacing - eyeR * 1.1f, eyeY - eyeR * 1.4f), Offset(cx - eyeSpacing + eyeR * 0.9f, eyeY - eyeR * 0.9f), browSw, cap = StrokeCap.Round)
                    drawLine(accent, Offset(cx + eyeSpacing + eyeR * 1.1f, eyeY - eyeR * 1.4f), Offset(cx + eyeSpacing - eyeR * 0.9f, eyeY - eyeR * 0.9f), browSw, cap = StrokeCap.Round)
                }
            }

            // Animated mouth / equalizer / thinking indicator
            val mouthY = cy + visorH * 0.17f
            when {
                isSpeaking -> {
                    val bars = 5
                    val barStep = visorW * 0.11f
                    val startX = cx - ((bars - 1) * barStep) * 0.5f
                    for (i in 0 until bars) {
                        val amp = 0.35f + 0.65f * abs(sin(wavePhase + i * 0.95f))
                        val bh = visorH * 0.24f * amp
                        val bx = startX + i * barStep
                        drawLine(
                            color = accent,
                            start = Offset(bx, mouthY - bh * 0.5f),
                            end = Offset(bx, mouthY + bh * 0.5f),
                            strokeWidth = (w * 0.042f).coerceAtLeast(1.8f),
                            cap = StrokeCap.Round
                        )
                    }
                }
                effectiveMood == AiGuideMood.THINKING -> {
                    for (i in -1..1) {
                        val alpha = 0.35f + 0.65f * ((sin(wavePhase + i * 1.1f) + 1f) * 0.5f)
                        drawCircle(
                            color = accent.copy(alpha = alpha),
                            radius = (r * 0.075f).coerceAtLeast(1.8f),
                            center = Offset(cx + i * visorW * 0.15f, mouthY)
                        )
                    }
                }
                effectiveMood == AiGuideMood.HAPPY -> {
                    val smile = Path().apply {
                        moveTo(cx - visorW * 0.19f, mouthY - visorH * 0.03f)
                        quadraticTo(cx, mouthY + visorH * 0.16f, cx + visorW * 0.19f, mouthY - visorH * 0.03f)
                    }
                    drawPath(smile, accent, style = Stroke((w * 0.035f).coerceAtLeast(1.8f), cap = StrokeCap.Round))
                }
                effectiveMood == AiGuideMood.ALERT -> {
                    val alertMouth = Path().apply {
                        moveTo(cx - visorW * 0.18f, mouthY + visorH * 0.06f)
                        quadraticTo(cx, mouthY - visorH * 0.08f, cx + visorW * 0.18f, mouthY + visorH * 0.06f)
                    }
                    drawPath(alertMouth, accent, style = Stroke((w * 0.038f).coerceAtLeast(1.8f), cap = StrokeCap.Round))
                }
                else -> {
                    drawLine(
                        color = accent.copy(alpha = 0.85f),
                        start = Offset(cx - visorW * 0.14f, mouthY),
                        end = Offset(cx + visorW * 0.14f, mouthY),
                        strokeWidth = (w * 0.035f).coerceAtLeast(1.6f),
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}

/**
 * Compact, non-intrusive floating orb button to open the AI Guide on demand.
 * Shows only a tiny alert dot when critical (low HP / out of ammo) — never auto-pops dialogs.
 */
@Composable
fun AiGuideFloatingButton(
    hasUrgentAlert: Boolean,
    isAr: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(modifier = modifier, contentAlignment = Alignment.TopEnd) {
        Surface(
            color = ObsidianNight.copy(alpha = 0.90f),
            shape = CircleShape,
            shadowElevation = 6.dp,
            modifier = Modifier
                .size(54.dp)
                .border(
                    width = 1.6.dp,
                    brush = Brush.linearGradient(
                        if (hasUrgentAlert) listOf(AlertCrimson, HazardAmber) else listOf(EmeraldBio, SignalCyan)
                    ),
                    shape = CircleShape
                )
                .clickable(onClick = onClick)
                .testTag("ai_guide_open_button")
        ) {
            Box(contentAlignment = Alignment.Center) {
                AiGuideCharacterAvatar(
                    mood = if (hasUrgentAlert) AiGuideMood.ALERT else AiGuideMood.IDLE,
                    sizeDp = 44.dp
                )
            }
        }
        if (hasUrgentAlert) {
            Box(
                modifier = Modifier
                    .padding(2.dp)
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(AlertCrimson)
                    .border(1.5.dp, ObsidianNight, CircleShape)
            )
        }
        // Screen-reader semantics carried safely by the clickable container below via content description chip on tooltip if needed
    }
}

/**
 * Responsive, bilingual (AR/EN RTL/LTR) Smart AI Guide drawer dialog with:
 * - Animated expressive AI character
 * - Live real-time game telemetry bar
 * - Text + Voice Input (SpeechRecognizer with runtime RECORD_AUDIO permission)
 * - Voice Output (TextToSpeech with animated talking sync, rate slider & Stop button)
 * - Persisted settings (language override, voice toggle, speech rate, auto-tips OFF by default)
 * - Explicit Open/Close controls & honest Offline-first / Online AI status
 */
@Composable
fun AiGuideDrawerDialog(
    liveContext: AiGuideLiveContext,
    gameIsAr: Boolean,
    settings: AiGuideSettings,
    onUpdateSettings: (AiGuideSettings) -> Unit,
    voiceController: AiGuideVoiceController,
    remoteProvider: AiGuideRemoteProvider = UnavailableRemoteProvider,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val isSpeaking by voiceController.isSpeaking.collectAsStateWithLifecycle()
    val isListening by voiceController.isListening.collectAsStateWithLifecycle()
    val partialTranscript by voiceController.partialTranscript.collectAsStateWithLifecycle()
    val voiceError by voiceController.voiceError.collectAsStateWithLifecycle()
    val rmsLevel by voiceController.rmsLevel.collectAsStateWithLifecycle()

    // Guarantee ZERO background listening: stop mic and TTS immediately on ON_PAUSE/ON_STOP or dispose
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, voiceController) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                voiceController.stopListening()
                voiceController.stopSpeaking()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            voiceController.stopListening()
            voiceController.stopSpeaking()
        }
    }

    val activeUiLang = SmartAiGuideEngine.resolveLangCode("", settings.preferredLang, if (gameIsAr) "AR" else "EN")
    val activeUiIsAr = activeUiLang == "AR"
    val layoutDir = if (activeUiIsAr) LayoutDirection.Rtl else LayoutDirection.Ltr

    val messages = remember { mutableStateListOf<AiGuideChatMessage>() }
    var inputText by remember { mutableStateOf("") }
    var currentMood by remember { mutableStateOf(if (liveContext.hasUrgentAlert) AiGuideMood.ALERT else AiGuideMood.IDLE) }
    var isThinking by remember { mutableStateOf(false) }
    var settingsExpanded by remember { mutableStateOf(false) }
    var quickTopics by remember { mutableStateOf(SmartAiGuideEngine.contextualQuickTopics(liveContext)) }
    var lastSpokenMsgId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        voiceController.updateSettings(settings)
        if (messages.isEmpty()) {
            val welcome = SmartAiGuideEngine.welcomeMessage(liveContext, activeUiIsAr)
            currentMood = welcome.mood
            quickTopics = welcome.suggestedTopics
            messages += AiGuideChatMessage(
                isUser = false,
                text = welcome.text,
                mood = welcome.mood,
                source = welcome.source
            )
        }
    }

    LaunchedEffect(settings) {
        voiceController.updateSettings(settings)
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    fun submitQuestion(rawQuery: String, autoSpeakReply: Boolean) {
        val q = rawQuery.trim()
        if (q.isEmpty() || isThinking) return
        voiceController.clearError()
        val replyLang = SmartAiGuideEngine.resolveLangCode(q, settings.preferredLang, if (gameIsAr) "AR" else "EN")
        val replyIsAr = replyLang == "AR"
        messages += AiGuideChatMessage(isUser = true, text = q, source = AiGuideSource.SYSTEM)
        inputText = ""
        currentMood = AiGuideMood.THINKING
        isThinking = true

        scope.launch {
            delay(220) // Brief responsive thinking beat so character animation feels alive
            val reply = if (settings.onlineAiPreferred && remoteProvider.isAvailable) {
                remoteProvider.ask(q, liveContext, replyIsAr) ?: SmartAiGuideEngine.answerTrilingual(q, liveContext, replyLang)
            } else {
                val local = SmartAiGuideEngine.answerTrilingual(q, liveContext, replyLang)
                if (settings.onlineAiPreferred && !remoteProvider.isAvailable) {
                    local.copy(source = AiGuideSource.ONLINE_UNAVAILABLE)
                } else local
            }
            isThinking = false
            currentMood = reply.mood
            quickTopics = reply.suggestedTopics
            val msg = AiGuideChatMessage(
                isUser = false,
                text = reply.text,
                mood = reply.mood,
                source = reply.source
            )
            messages += msg
            if (autoSpeakReply && settings.voiceOutputEnabled) {
                lastSpokenMsgId = msg.id
                voiceController.speak(reply.text, replyLang)
            }
        }
    }

    val autoDetectLang = settings.preferredLang == AiGuideLang.AUTO

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            voiceController.startListening(activeUiLang, autoDetectLang = autoDetectLang) { spoken ->
                submitQuestion(spoken, autoSpeakReply = true)
            }
        } else {
            // Do not crash or pester; guide displays calm message so user can type instead
            currentMood = AiGuideMood.TIP
            messages += AiGuideChatMessage(
                isUser = false,
                text = when (activeUiLang) {
                    "AR" -> "لم يتم منح صلاحية الميكروفون. يمكنك التحدث معي بالكتابة في أي وقت!"
                    "FR" -> "Autorisation du microphone refusée. Vous pouvez écrire votre question à tout moment !"
                    else -> "Microphone permission was not granted. You can type your question anytime!"
                },
                mood = AiGuideMood.TIP,
                source = AiGuideSource.SYSTEM
            )
        }
    }

    fun onMicTap() {
        if (isListening) {
            voiceController.stopListening()
            return
        }
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) {
            voiceController.startListening(activeUiLang, autoDetectLang = autoDetectLang) { spoken ->
                submitQuestion(spoken, autoSpeakReply = true)
            }
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    Dialog(
        onDismissRequest = {
            voiceController.stopListening()
            voiceController.stopSpeaking()
            onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianNight.copy(alpha = 0.72f))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                val wide = maxWidth >= 680.dp
                Card(
                    colors = CardDefaults.cardColors(containerColor = BunkerCard.copy(alpha = 0.98f)),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .widthIn(max = if (wide) 700.dp else 560.dp)
                        .fillMaxWidth(if (wide) 0.86f else 0.98f)
                        .fillMaxHeight(if (wide) 0.90f else 0.96f)
                        .border(
                            1.5.dp,
                            Brush.linearGradient(listOf(EmeraldBio.copy(alpha = 0.85f), SignalCyan.copy(alpha = 0.85f))),
                            RoundedCornerShape(20.dp)
                        )
                        .testTag("ai_guide_dialog")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // --- HEADER: Character + Title + Status + Lang + Settings + Close ---
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AiGuideCharacterAvatar(
                                mood = if (isThinking) AiGuideMood.THINKING else currentMood,
                                isSpeaking = isSpeaking,
                                isListening = isListening,
                                audioLevel = rmsLevel,
                                sizeDp = 50.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (activeUiIsAr) SmartAiGuideEngine.NAME_AR else SmartAiGuideEngine.NAME_EN,
                                    color = SignalCyan,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    val statusColor = when {
                                        isListening -> HazardAmber
                                        isSpeaking -> SignalCyan
                                        isThinking -> HazardAmber
                                        liveContext.hasUrgentAlert -> AlertCrimson
                                        else -> EmeraldBio
                                    }
                                    val statusLabel = when {
                                        isListening -> if (activeUiIsAr) "يستمع الآن..." else "Listening..."
                                        isSpeaking -> if (activeUiIsAr) "يتحدث الآن" else "Speaking"
                                        isThinking -> if (activeUiIsAr) "يحلل حالتك..." else "Analyzing..."
                                        settings.onlineAiPreferred && !remoteProvider.isAvailable ->
                                            if (activeUiIsAr) "محلي (السحابي غير مفعّل)" else "Offline (Cloud off)"
                                        else -> if (activeUiIsAr) "اضغط 🎙️ وقل مرحباً أو Hello" else "Tap 🎙️ & say Hello or مرحباً"
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(statusColor)
                                    )
                                    Text(
                                        text = statusLabel,
                                        color = statusColor,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                }
                            }

                            if (isSpeaking) {
                                Surface(
                                    color = HazardAmber,
                                    shape = RoundedCornerShape(10.dp),
                                    onClick = { voiceController.stopSpeaking() },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("ai_guide_stop_voice_header")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Default.Stop, contentDescription = "Stop Voice", tint = ObsidianNight, modifier = Modifier.size(16.dp))
                                        Text(
                                            if (activeUiIsAr) "إيقاف" else "Stop",
                                            color = ObsidianNight,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            // Language preference cycle chip (Auto -> AR -> EN)
                            Surface(
                                color = BunkerCardHigh,
                                shape = RoundedCornerShape(10.dp),
                                onClick = {
                                    val next = settings.preferredLang.next()
                                    onUpdateSettings(settings.copy(preferredLang = next))
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .border(1.dp, BunkerOutline, RoundedCornerShape(10.dp))
                                    .testTag("ai_guide_lang_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.Language, contentDescription = "Language", tint = SignalCyan, modifier = Modifier.size(16.dp))
                                    Text(
                                        settings.preferredLang.label(activeUiIsAr),
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            IconButton(
                                onClick = { settingsExpanded = !settingsExpanded },
                                modifier = Modifier.testTag("ai_guide_settings_button")
                            ) {
                                Icon(
                                    Icons.Default.Settings,
                                    contentDescription = if (activeUiIsAr) "إعدادات المرشد" else "Guide Settings",
                                    tint = if (settingsExpanded) HazardAmber else Color.White
                                )
                            }
                            IconButton(
                                onClick = {
                                    voiceController.stopListening()
                                    voiceController.stopSpeaking()
                                    onDismiss()
                                },
                                modifier = Modifier.testTag("ai_guide_close_button")
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = if (activeUiIsAr) "إغلاق المرشد" else "Close Guide",
                                    tint = AlertCrimson
                                )
                            }
                        }

                        // --- COLLAPSIBLE SETTINGS PANEL ---
                        AnimatedVisibility(visible = settingsExpanded, enter = fadeIn() + scaleIn(), exit = fadeOut()) {
                            Surface(
                                color = ObsidianNight.copy(alpha = 0.88f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, BunkerOutline, RoundedCornerShape(12.dp))
                                    .testTag("ai_guide_settings_panel")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            if (activeUiIsAr) "قراءة الردود بالصوت" else "Speak replies aloud (TTS)",
                                            color = Color.White,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        Switch(
                                            checked = settings.voiceOutputEnabled,
                                            onCheckedChange = { onUpdateSettings(settings.copy(voiceOutputEnabled = it)) },
                                            modifier = Modifier.testTag("ai_guide_voice_switch")
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            if (activeUiIsAr) "سرعة الصوت: ${"%.2f".format(settings.speechRate)}x"
                                            else "Speech rate: ${"%.2f".format(settings.speechRate)}x",
                                            color = Color.LightGray,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                        Slider(
                                            value = settings.speechRate,
                                            onValueChange = { onUpdateSettings(settings.copy(speechRate = it)) },
                                            valueRange = 0.75f..1.35f,
                                            modifier = Modifier.weight(1f).testTag("ai_guide_rate_slider")
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            if (activeUiIsAr) "إظهار زر المرشد في الزاوية" else "Show corner AI Guide button",
                                            color = Color.White,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        Switch(
                                            checked = settings.showFloatingOrb,
                                            onCheckedChange = { onUpdateSettings(settings.copy(showFloatingOrb = it)) },
                                            modifier = Modifier.testTag("ai_guide_orb_switch")
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Icon(Icons.Default.CloudOff, contentDescription = null, tint = HazardAmber, modifier = Modifier.size(15.dp))
                                            Text(
                                                if (activeUiIsAr) "تفضيل الذكاء السحابي عند تفعيله" else "Prefer Cloud AI when enabled",
                                                color = Color.White,
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        }
                                        Switch(
                                            checked = settings.onlineAiPreferred,
                                            onCheckedChange = { onUpdateSettings(settings.copy(onlineAiPreferred = it)) },
                                            modifier = Modifier.testTag("ai_guide_cloud_switch")
                                        )
                                    }
                                    if (!remoteProvider.isAvailable) {
                                        Text(
                                            if (activeUiIsAr) "ملاحظة: وضع Gemini السحابي يتطلب تفعيل Firebase AI Logic. المحرك المحلي يعمل فوراً دون إنترنت وبدقة كاملة."
                                            else "Note: Cloud Gemini requires Firebase AI Logic setup. The offline tactical engine works instantly with zero internet.",
                                            color = HazardAmber,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                            }
                        }

                        // --- LIVE GAME TELEMETRY STRIP ---
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            TelemetryPill(
                                label = if (activeUiIsAr) "مرحلة ${liveContext.stage} • ${liveContext.zoneNameAr}" else "STG ${liveContext.stage} • ${liveContext.zoneNameEn}",
                                accent = SignalCyan
                            )
                            TelemetryPill(
                                label = "HP ${liveContext.hp}/${liveContext.maxHp}",
                                accent = if (liveContext.isLowHp) AlertCrimson else EmeraldBio
                            )
                            TelemetryPill(
                                label = "${if (activeUiIsAr) liveContext.equippedWeapon.nameAr else liveContext.equippedWeapon.nameEn} ${liveContext.ammoInMag}/${liveContext.ammoReserve}",
                                accent = if (liveContext.isLowAmmo) AlertCrimson else HazardAmber
                            )
                            TelemetryPill(
                                label = "$${liveContext.cash} • 💎${liveContext.gems}",
                                accent = EmeraldBio
                            )
                            TelemetryPill(
                                label = if (activeUiIsAr) "حقيبة ${liveContext.bagUsedSlots}/${liveContext.bagCapacity}" else "Bag ${liveContext.bagUsedSlots}/${liveContext.bagCapacity}",
                                accent = if (liveContext.isBagNearlyFull) AlertCrimson else Color.LightGray
                            )
                        }

                        // --- QUICK CONTEXTUAL TOPIC CHIPS ---
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            quickTopics.forEach { topic ->
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        val q = if (activeUiIsAr) topic.queryAr else topic.queryEn
                                        submitQuestion(q, autoSpeakReply = settings.voiceOutputEnabled)
                                    },
                                    label = {
                                        Text(
                                            if (activeUiIsAr) topic.labelAr else topic.labelEn,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (topic.urgent) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = if (topic.urgent) AlertCrimson.copy(alpha = 0.25f) else BunkerCardHigh,
                                        labelColor = if (topic.urgent) HazardAmber else Color.White
                                    ),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                            if (messages.size > 1) {
                                IconButton(
                                    onClick = {
                                        voiceController.stopSpeaking()
                                        messages.clear()
                                        val w = SmartAiGuideEngine.welcomeMessage(liveContext, activeUiIsAr)
                                        currentMood = w.mood
                                        messages += AiGuideChatMessage(isUser = false, text = w.text, mood = w.mood, source = w.source)
                                    },
                                    modifier = Modifier.testTag("ai_guide_clear_button")
                                ) {
                                    Icon(
                                        Icons.Default.DeleteSweep,
                                        contentDescription = if (activeUiIsAr) "مسح المحادثة" else "Clear Chat",
                                        tint = Color.LightGray,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        // --- CHAT CONVERSATION AREA ---
                        Surface(
                            color = ObsidianNight.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .border(1.dp, BunkerOutline, RoundedCornerShape(14.dp))
                        ) {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(messages, key = { it.id }) { msg ->
                                    val msgIsAr = SmartAiGuideEngine.resolveIsAr(msg.text, AiGuideLang.AUTO, activeUiIsAr)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start
                                    ) {
                                        Surface(
                                            color = if (msg.isUser) EmeraldBio.copy(alpha = 0.22f) else BunkerCardHigh.copy(alpha = 0.95f),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .widthIn(max = if (wide) 520.dp else 400.dp)
                                                .border(
                                                    1.dp,
                                                    when {
                                                        msg.isUser -> EmeraldBio.copy(alpha = 0.5f)
                                                        msg.mood == AiGuideMood.ALERT -> AlertCrimson.copy(alpha = 0.65f)
                                                        else -> BunkerOutline
                                                    },
                                                    RoundedCornerShape(12.dp)
                                                )
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = msg.text,
                                                    color = Color.White,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    lineHeight = 18.sp
                                                )
                                                if (!msg.isUser) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        val badge = when (msg.source) {
                                                            AiGuideSource.ONLINE_AI -> if (activeUiIsAr) "سحابي • Gemini" else "Online • Gemini"
                                                            AiGuideSource.ONLINE_UNAVAILABLE -> if (activeUiIsAr) "محلي (السحابي غير متصل)" else "Offline (Cloud off)"
                                                            AiGuideSource.SYSTEM -> if (activeUiIsAr) "النظام" else "System"
                                                            AiGuideSource.OFFLINE -> if (activeUiIsAr) "محلي • مباشر" else "Offline • Live"
                                                        }
                                                        Text(
                                                            badge,
                                                            color = SignalCyan.copy(alpha = 0.78f),
                                                            style = MaterialTheme.typography.labelSmall
                                                        )
                                                        IconButton(
                                                            onClick = {
                                                                if (isSpeaking && lastSpokenMsgId == msg.id) {
                                                                    voiceController.stopSpeaking()
                                                                } else {
                                                                    lastSpokenMsgId = msg.id
                                                                    val forceSettings = if (!settings.voiceOutputEnabled) {
                                                                        settings.copy(voiceOutputEnabled = true)
                                                                    } else settings
                                                                    voiceController.updateSettings(forceSettings)
                                                                    voiceController.speak(msg.text, msgIsAr)
                                                                }
                                                            },
                                                            modifier = Modifier.testTag("ai_guide_speak_msg")
                                                        ) {
                                                            Icon(
                                                                if (isSpeaking && lastSpokenMsgId == msg.id) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                                                contentDescription = if (activeUiIsAr) "تشغيل الصوت" else "Read aloud",
                                                                tint = EmeraldBio,
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Voice error or live transcript status bar (only visible when relevant)
                        if (isListening || !voiceError.isNullOrBlank()) {
                            Surface(
                                color = if (isListening) HazardAmber.copy(alpha = 0.16f) else AlertCrimson.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (isListening) {
                                        partialTranscript.ifBlank {
                                            if (activeUiIsAr) "🎙️ تحدّث الآن... (اضغط الميكروفون للإيقاف)" else "🎙️ Speak now... (tap mic to stop)"
                                        }
                                    } else {
                                        voiceError.orEmpty()
                                    },
                                    color = if (isListening) HazardAmber else Color(0xFFFFB4AB),
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }

                        // --- BOTTOM INPUT BAR: Text + Mic + Stop/Mute + Send ---
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                color = if (isListening) AlertCrimson else BunkerCardHigh,
                                shape = CircleShape,
                                modifier = Modifier
                                    .size(48.dp)
                                    .border(1.dp, if (isListening) HazardAmber else SignalCyan.copy(alpha = 0.55f), CircleShape)
                            ) {
                                IconButton(
                                    onClick = { onMicTap() },
                                    modifier = Modifier.testTag("ai_guide_mic_button")
                                ) {
                                    Icon(
                                        if (isListening) Icons.Default.MicOff else Icons.Default.Mic,
                                        contentDescription = if (activeUiIsAr) "سؤال صوتي" else "Voice input",
                                        tint = if (isListening) Color.White else SignalCyan
                                    )
                                }
                            }

                            SafeOutlinedTextField(
                                value = inputText,
                                onValueChange = { inputText = it },
                                placeholder = {
                                    Text(
                                        if (activeUiIsAr) "اسأل عن مرحلتك، سلاحك، الزومبي، الحقيبة..."
                                        else "Ask about stage, weapon, zombies, bag...",
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1
                                    )
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                keyboardActions = KeyboardActions(onSend = {
                                    submitQuestion(inputText, autoSpeakReply = settings.voiceOutputEnabled)
                                }),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = SignalCyan,
                                    unfocusedBorderColor = BunkerOutline,
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("ai_guide_input")
                            )

                            if (isSpeaking) {
                                Surface(
                                    color = HazardAmber,
                                    shape = CircleShape,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    IconButton(
                                        onClick = { voiceController.stopSpeaking() },
                                        modifier = Modifier.testTag("ai_guide_stop_voice")
                                    ) {
                                        Icon(Icons.Default.Stop, contentDescription = "Stop voice", tint = ObsidianNight)
                                    }
                                }
                            } else {
                                Surface(
                                    color = BunkerCardHigh,
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .border(1.dp, BunkerOutline, CircleShape)
                                ) {
                                    IconButton(
                                        onClick = {
                                            onUpdateSettings(settings.copy(voiceOutputEnabled = !settings.voiceOutputEnabled))
                                        },
                                        modifier = Modifier.testTag("ai_guide_mute_toggle")
                                    ) {
                                        Icon(
                                            if (settings.voiceOutputEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                                            contentDescription = if (activeUiIsAr) "كتم الصوت" else "Toggle voice",
                                            tint = if (settings.voiceOutputEnabled) SignalCyan else Color.Gray
                                        )
                                    }
                                }
                            }

                            Surface(
                                color = EmeraldBio,
                                shape = CircleShape,
                                modifier = Modifier.size(48.dp)
                            ) {
                                IconButton(
                                    onClick = { submitQuestion(inputText, autoSpeakReply = settings.voiceOutputEnabled) },
                                    modifier = Modifier.testTag("ai_guide_send_button")
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Send,
                                        contentDescription = if (activeUiIsAr) "إرسال" else "Send",
                                        tint = ObsidianNight
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryPill(label: String, accent: Color) {
    Surface(
        color = ObsidianNight.copy(alpha = 0.85f),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
    ) {
        Text(
            text = label,
            color = accent,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}
