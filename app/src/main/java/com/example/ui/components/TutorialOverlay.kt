package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.game.tutorial.AiGuideEngine
import com.example.game.tutorial.AiGuideMessage
import com.example.game.tutorial.TutorialCatalog
import com.example.game.tutorial.TutorialProgressState
import com.example.game.tutorial.TutorialRewards
import com.example.game.tutorial.TutorialStepDef
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.BunkerCard
import com.example.ui.theme.BunkerCardHigh
import com.example.ui.theme.EmeraldBio
import com.example.ui.theme.HazardAmber
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.SignalCyan
import kotlin.math.cos
import kotlin.math.sin

/** Glowing AI Guide orb/avatar crest matching the dark survival identity. */
@Composable
fun AiGuideAvatar(
    modifier: Modifier = Modifier,
    sizeDp: Int = 44
) {
    val pulse = rememberInfiniteTransition(label = "guide_pulse")
    val ringScale by pulse.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "ring"
    )
    val spin by pulse.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(7500, easing = LinearEasing)),
        label = "spin"
    )
    Box(
        modifier = modifier.size(sizeDp.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = size.minDimension * 0.46f * ringScale
            drawCircle(
                brush = Brush.radialGradient(listOf(SignalCyan.copy(alpha = 0.45f), Color.Transparent)),
                radius = r * 1.15f
            )
            drawCircle(
                color = EmeraldBio.copy(alpha = 0.72f),
                radius = r,
                style = Stroke(width = 2.2f)
            )
            val rad = Math.toRadians(spin.toDouble())
            val dot = Offset(center.x + cos(rad).toFloat() * r, center.y + sin(rad).toFloat() * r)
            drawCircle(color = HazardAmber, radius = 3.2f, center = dot)
        }
        Box(
            modifier = Modifier
                .size((sizeDp * 0.72f).dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(EmeraldBio, SignalCyan))),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Psychology,
                contentDescription = "AI Guide",
                tint = ObsidianNight,
                modifier = Modifier.size((sizeDp * 0.44f).dp)
            )
        }
    }
}

/** First-time professional welcome screen shown once only to brand-new players. */
@Composable
fun TutorialWelcomeOverlay(
    isAr: Boolean,
    onStart: () -> Unit,
    onSkip: () -> Unit,
    onToggleLanguage: () -> Unit
) {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = false, dismissOnClickOutside = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianNight.copy(alpha = 0.86f))
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = BunkerCardHigh.copy(alpha = 0.96f)),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .border(1.5.dp, Brush.linearGradient(listOf(EmeraldBio, SignalCyan, HazardAmber)), RoundedCornerShape(22.dp))
                    .testTag("tutorial_welcome_dialog")
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AiGuideAvatar(sizeDp = 48)
                            Column {
                                Text(
                                    if (isAr) AiGuideEngine.personaNameAr else AiGuideEngine.personaNameEn,
                                    color = SignalCyan,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    if (isAr) "تدريب تفاعلي • 7 مراحل" else "Interactive Training • 7 Stages",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = onToggleLanguage,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier.height(48.dp).testTag("tutorial_lang_toggle")
                        ) {
                            Text(if (isAr) "EN" else "AR", fontWeight = FontWeight.Bold)
                        }
                    }

                    Text(
                        if (isAr) "أهلاً بك في Zombie Survival 3D!" else "Welcome to Zombie Survival 3D!",
                        color = Color.White,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        if (isAr) "دعني أرشدك خطوة بخطوة بأسهم ثلاثية الأبعاد وشرح صوتي لتتقن الحركة والقتال والحقيبة والمتجر واللعب الجماعي — ثم احصل على مكافأتك الترحيبية!"
                        else "Let me guide you step by step with 3D ground arrows and voice coaching to master movement, combat, backpack, shop, and multiplayer — then claim your welcome reward!",
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )

                    Surface(
                        color = ObsidianNight.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, HazardAmber.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.EmojiEvents, null, tint = HazardAmber, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (isAr) "مكافأة الإكمال (مرة واحدة): +${TutorialRewards.REWARD_CASH}$ • +${TutorialRewards.REWARD_GEMS} جواهر"
                                else "One-time reward: +$${TutorialRewards.REWARD_CASH} Cash • +${TutorialRewards.REWARD_GEMS} Gems",
                                color = HazardAmber,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onSkip,
                            modifier = Modifier.weight(0.4f).height(48.dp).testTag("tutorial_welcome_skip")
                        ) {
                            Text(if (isAr) "تخطي" else "Skip", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Button(
                            onClick = onStart,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldBio, contentColor = ObsidianNight),
                            modifier = Modifier.weight(0.6f).height(48.dp).testTag("tutorial_welcome_start")
                        ) {
                            Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (isAr) "ابدأ التدريب" else "Start Training",
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Compact tactical AI Guide floating card shown ONLY during active tutorial.
 * Supports step progress %, voice replay/mute, contextual CTA, Next/Skip, and interactive Q&A drawer.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TutorialGuideCard(
    state: TutorialProgressState,
    isAr: Boolean,
    compactMode: Boolean = false,
    modifier: Modifier = Modifier,
    onNext: () -> Unit,
    onSkip: () -> Unit,
    onToggleVoice: () -> Unit,
    onSpeakCurrent: () -> Unit,
    onCtaAction: ((TutorialStepDef) -> Unit)? = null
) {
    if (!state.active || state.welcomeVisible || state.completionVisible) return
    val step = state.currentStep
    var qaOpen by remember { mutableStateOf(false) }
    var questionInput by remember { mutableStateOf("") }
    val messages = remember { mutableStateListOf<AiGuideMessage>() }

    val pulse = rememberInfiniteTransition(label = "tut_arrow")
    val arrowBounce by pulse.animateFloat(
        initialValue = -3f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(tween(650, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "arrow"
    )

    Column(
        modifier = modifier.widthIn(max = if (compactMode) 360.dp else 440.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        AnimatedVisibility(visible = qaOpen, enter = fadeIn() + scaleIn(), exit = fadeOut()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = ObsidianNight.copy(alpha = 0.96f)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, SignalCyan.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
                    .testTag("ai_guide_qa_panel")
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (isAr) "اسأل المرشد الذكي" else "Ask the AI Guide",
                            color = SignalCyan,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelLarge
                        )
                        IconButton(
                            onClick = { qaOpen = false },
                            modifier = Modifier.testTag("ai_guide_qa_close")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AiGuideEngine.quickTopicsForStage(step.stage).forEach { topic ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    val q = if (isAr) topic.queryAr else topic.queryEn
                                    messages.add(AiGuideMessage(true, q))
                                    messages.add(AiGuideMessage(false, AiGuideEngine.answer(q, step, isAr)))
                                },
                                label = {
                                    Text(
                                        if (isAr) topic.labelAr else topic.labelEn,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = BunkerCardHigh,
                                    labelColor = Color.White
                                )
                            )
                        }
                    }

                    if (messages.isNotEmpty()) {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 120.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(messages.takeLast(6)) { msg ->
                                Surface(
                                    color = if (msg.isUser) EmeraldBio.copy(alpha = 0.22f) else BunkerCardHigh.copy(alpha = 0.9f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        msg.text,
                                        color = Color.White,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SafeOutlinedTextField(
                            value = questionInput,
                            onValueChange = { questionInput = it },
                            placeholder = {
                                Text(
                                    if (isAr) "اكتب سؤالك..." else "Type your question...",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = SignalCyan,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            modifier = Modifier.weight(1f).testTag("ai_guide_input")
                        )
                        IconButton(
                            onClick = {
                                val q = questionInput.trim()
                                if (q.isNotEmpty()) {
                                    messages.add(AiGuideMessage(true, q))
                                    messages.add(AiGuideMessage(false, AiGuideEngine.answer(q, step, isAr)))
                                    questionInput = ""
                                }
                            },
                            modifier = Modifier.testTag("ai_guide_send")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = EmeraldBio)
                        }
                    }
                }
            }
        }

        // Main compact step guidance card
        Card(
            colors = CardDefaults.cardColors(containerColor = ObsidianNight.copy(alpha = 0.90f)),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    1.5.dp,
                    if (state.currentStepReady) EmeraldBio else SignalCyan.copy(alpha = 0.8f),
                    RoundedCornerShape(16.dp)
                )
                .testTag("tutorial_guide_card")
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AiGuideAvatar(sizeDp = if (compactMode) 36 else 42)
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                "${if (isAr) "مرحلة" else "Stage"} ${step.stage.number}/7",
                                color = HazardAmber,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text("•", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                            Text(
                                "${state.progressPercent}%",
                                color = EmeraldBio,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                            if (state.isReplayMode) {
                                Text(
                                    if (isAr) "(إعادة)" else "(Replay)",
                                    color = SignalCyan,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                        Text(
                            if (isAr) step.titleAr else step.titleEn,
                            color = Color.White,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                    IconButton(
                        onClick = onToggleVoice,
                        modifier = Modifier.testTag("tutorial_voice_toggle")
                    ) {
                        Icon(
                            if (state.voiceEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                            contentDescription = "Voice",
                            tint = if (state.voiceEnabled) SignalCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = { qaOpen = !qaOpen },
                        modifier = Modifier.testTag("tutorial_qa_toggle")
                    ) {
                        Icon(
                            Icons.Default.HelpOutline,
                            contentDescription = "Ask AI Guide",
                            tint = HazardAmber,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                LinearProgressIndicator(
                    progress = { state.progressFraction },
                    color = if (state.currentStepReady) EmeraldBio else SignalCyan,
                    trackColor = BunkerCardHigh,
                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(4.dp))
                )

                Text(
                    if (isAr) step.instructionAr else step.instructionEn,
                    color = Color.White.copy(alpha = 0.92f),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = if (compactMode) 2 else 3
                )

                if (!compactMode) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(
                            Icons.Default.AutoAwesome,
                            null,
                            tint = EmeraldBio,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            if (isAr) step.hintAr else step.hintEn,
                            color = EmeraldBio.copy(alpha = 0.9f),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 2
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onSkip,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier.height(48.dp).testTag("tutorial_skip_button")
                    ) {
                        Text(
                            if (isAr) "تخطي" else "Skip",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (step.ctaAr != null && onCtaAction != null && !state.currentStepReady) {
                            Button(
                                onClick = {
                                    onSpeakCurrent()
                                    onCtaAction(step)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = SignalCyan, contentColor = ObsidianNight),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier.height(48.dp).testTag("tutorial_cta_button")
                            ) {
                                Icon(
                                    Icons.Default.Navigation,
                                    null,
                                    modifier = Modifier.size(16.dp).offset(y = arrowBounce.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    if (isAr) step.ctaAr else (step.ctaEn ?: step.ctaAr),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        val canAdvance = state.currentStepReady || step.index == 0 || step.index == TutorialCatalog.steps.lastIndex
                        Button(
                            onClick = onNext,
                            enabled = canAdvance,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldBio,
                                contentColor = ObsidianNight,
                                disabledContainerColor = BunkerCardHigh,
                                disabledContentColor = Color.White.copy(alpha = 0.5f)
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier.height(48.dp).testTag("tutorial_next_button")
                        ) {
                            if (state.currentStepReady) {
                                Icon(Icons.Default.CheckCircle, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                            }
                            Text(
                                if (step.index == TutorialCatalog.steps.lastIndex) {
                                    if (isAr) "إنهاء" else "Finish"
                                } else {
                                    if (isAr) "التالي" else "Next"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.width(2.dp))
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, null, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }
        }
    }
}

/** Pulsing floating spotlight ring + directional arrow guiding eye toward a UI target. */
@Composable
fun TutorialSpotlightPointer(
    label: String,
    arrowDown: Boolean = true,
    modifier: Modifier = Modifier
) {
    val pulse = rememberInfiniteTransition(label = "spot_ptr")
    val shift by pulse.animateFloat(
        initialValue = 0f,
        targetValue = 8f,
        animationSpec = infiniteRepeatable(tween(600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "shift"
    )
    Column(
        modifier = modifier.offset(y = (if (arrowDown) shift else -shift).dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (!arrowDown) {
            Icon(
                Icons.Default.Navigation,
                contentDescription = null,
                tint = HazardAmber,
                modifier = Modifier.size(22.dp)
            )
        }
        Surface(
            color = HazardAmber,
            shape = RoundedCornerShape(999.dp),
            modifier = Modifier.border(1.5.dp, ObsidianNight, RoundedCornerShape(999.dp))
        ) {
            Text(
                label,
                color = ObsidianNight,
                fontWeight = FontWeight.ExtraBold,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
        if (arrowDown) {
            Icon(
                Icons.Default.Navigation,
                contentDescription = null,
                tint = HazardAmber,
                modifier = Modifier.size(22.dp).rotate(180f)
            )
        }
    }
}

/** Celebratory completion overlay with animated burst confetti + one-time reward badge. */
@Composable
fun TutorialCompletionDialog(
    isAr: Boolean,
    rewardGranted: Boolean,
    isReplay: Boolean,
    onDismiss: () -> Unit
) {
    val anim = rememberInfiniteTransition(label = "celebrate")
    val phase by anim.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing)),
        label = "confetti"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianNight.copy(alpha = 0.84f))
                .padding(18.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val colors = listOf(EmeraldBio, HazardAmber, SignalCyan, AlertCrimson)
                for (i in 0 until 28) {
                    val angle = (i / 28f) * Math.PI * 2.0 + phase * 1.4
                    val dist = ((phase * 1.3f + (i % 5) * 0.19f) % 1f) * size.minDimension * 0.48f
                    val px = center.x + cos(angle).toFloat() * dist
                    val py = center.y + sin(angle).toFloat() * dist
                    drawCircle(
                        color = colors[i % colors.size].copy(alpha = (1f - dist / (size.minDimension * 0.5f)).coerceIn(0f, 0.85f)),
                        radius = 5f + (i % 4) * 2f,
                        center = Offset(px, py)
                    )
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = BunkerCardHigh.copy(alpha = 0.98f)),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .border(2.dp, HazardAmber, RoundedCornerShape(22.dp))
                    .testTag("tutorial_completion_dialog")
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(Brush.radialGradient(listOf(HazardAmber, EmeraldBio.copy(alpha = 0.35f)))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            if (rewardGranted) Icons.Default.EmojiEvents else Icons.Default.Shield,
                            contentDescription = "Complete",
                            tint = ObsidianNight,
                            modifier = Modifier.size(40.dp)
                        )
                    }
                    Text(
                        if (isAr) "أحسنت! أتممت التدريب" else "Congratulations! Training Complete",
                        color = Color.White,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        if (rewardGranted && !isReplay) {
                            if (isAr) "تمت إضافة مكافأتك الترحيبية وحفظها بنجاح في حسابك!"
                            else "Your welcome reward has been added and saved to your account!"
                        } else {
                            if (isAr) "تمت إعادة التدريب بنجاح (المكافأة تُمنح مرة واحدة فقط للاعب الجديد)."
                            else "Tutorial replay complete (reward is granted once only for new players)."
                        },
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )

                    if (rewardGranted && !isReplay) {
                        Surface(
                            color = ObsidianNight.copy(alpha = 0.8f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.5.dp, EmeraldBio, RoundedCornerShape(14.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("+${TutorialRewards.REWARD_CASH}$", color = EmeraldBio, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
                                    Text(if (isAr) "المال" else "Cash", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("+${TutorialRewards.REWARD_GEMS}", color = HazardAmber, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
                                    Text(if (isAr) "جواهر" else "Gems", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }

                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldBio, contentColor = ObsidianNight),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("tutorial_completion_done")
                    ) {
                        Text(
                            if (isAr) "انطلق للقتال!" else "Enter the Fight!",
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}
