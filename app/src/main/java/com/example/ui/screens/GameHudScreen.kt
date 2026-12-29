package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import com.example.ui.AssetIcons
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.engine.GameSimulation
import com.example.engine.HudSnapshot
import com.example.engine.Math3D
import com.example.engine.ZombieGameSurface
import com.example.game.model.AppLanguage
import com.example.game.model.ControlAndGraphicsSettings
import com.example.game.model.GraphicsTier
import com.example.game.model.HudButtonOffset
import com.example.game.model.HudButtonStyle
import com.example.game.model.HudControlId
import com.example.game.tutorial.TutorialContext
import com.example.game.tutorial.TutorialProgressState
import com.example.game.tutorial.TutorialStepDef
import com.example.ui.components.TutorialGuideCard
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.EmeraldBio
import com.example.ui.theme.HazardAmber
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.SignalCyan
import kotlin.math.roundToInt
import kotlin.math.sqrt

@Composable
fun GameHudScreen(
    simulation: GameSimulation,
    hud: HudSnapshot,
    settings: ControlAndGraphicsSettings,
    language: AppLanguage,
    soundEnabled: Boolean,
    vibrationEnabled: Boolean,
    onToggleSound: (Boolean) -> Unit,
    onUpdateGraphicsTier: (GraphicsTier) -> Unit,
    onUpdatePerformanceMode: (Boolean) -> Unit,
    onUpdateCameraSensitivity: (Float) -> Unit,
    onUpdateButtonOffset: (HudControlId, HudButtonOffset) -> Unit,
    onUpdateButtonStyle: (HudControlId, HudButtonStyle) -> Unit = { _, _ -> },
    onResetSingleButton: (HudControlId) -> Unit = {},
    onUpdateButtonScale: (Float) -> Unit,
    onResetHudLayout: () -> Unit,
    onSendHealGift: () -> Unit,
    onSendAmmoGift: () -> Unit,
    onHudTick: (HudSnapshot) -> Unit,
    onTogglePause: () -> Unit,
    onExitMatch: () -> Unit,
    tutorialState: TutorialProgressState = TutorialProgressState(),
    onTutorialNext: () -> Unit = {},
    onTutorialSkip: () -> Unit = {},
    onTutorialToggleVoice: () -> Unit = {},
    onTutorialSpeak: () -> Unit = {},
    onTutorialBagOpened: () -> Unit = {},
    onTutorialCta: (TutorialStepDef) -> Unit = {},
    onOpenAiGuide: (() -> Unit)? = null
) {
    val isAr = language == AppLanguage.AR
    var editLayoutMode by remember { mutableStateOf(false) }
    var selectedControlId by remember { mutableStateOf(HudControlId.FIRE) }
    var showBagDialog by remember { mutableStateOf(false) }
    val latestSettings by rememberUpdatedState(settings)
    val latestOnOffset by rememberUpdatedState(onUpdateButtonOffset)

    BackHandler {
        when {
            showBagDialog -> showBagDialog = false
            editLayoutMode -> editLayoutMode = false
            hud.finishedSummary != null -> onExitMatch()
            else -> onTogglePause()
        }
    }

    val btnScale = settings.buttonScale.coerceIn(0.75f, 1.35f)
    val density = LocalDensity.current

    fun Modifier.customControl(id: HudControlId): Modifier {
        val off = settings.offsetFor(id)
        val st = settings.styleFor(id)
        val isSelected = editLayoutMode && selectedControlId == id
        return this
            .offset {
                IntOffset(
                    x = (off.xDp * density.density).roundToInt(),
                    y = (off.yDp * density.density).roundToInt()
                )
            }
            .alpha(if (editLayoutMode) maxOf(st.alpha, 0.55f) else st.alpha.coerceIn(0.35f, 1.0f))
            .then(
                if (editLayoutMode) {
                    Modifier
                        .border(
                            width = if (isSelected) 2.5.dp else 1.5.dp,
                            color = if (isSelected) SignalCyan else HazardAmber,
                            shape = CircleShape
                        )
                        .pointerInput(id) {
                            detectDragGestures(
                                onDragStart = { selectedControlId = id },
                                onDrag = { change, drag ->
                                    change.consume()
                                    val dxDp = drag.x / density.density
                                    val dyDp = drag.y / density.density
                                    val cur = latestSettings.offsetFor(id)
                                    latestOnOffset(
                                        id,
                                        HudButtonOffset(
                                            (cur.xDp + dxDp).coerceIn(-220f, 220f),
                                            (cur.yDp + dyDp).coerceIn(-160f, 160f)
                                        )
                                    )
                                }
                            )
                        }
                        .clickable { selectedControlId = id }
                } else Modifier
            )
    }

    fun ctrlSize(baseDp: Float, id: HudControlId): Dp =
        (baseDp * btnScale * settings.styleFor(id).scale.coerceIn(0.7f, 1.5f)).dp

    fun ctrlIconScale(id: HudControlId): Float =
        settings.styleFor(id).iconScale.coerceIn(0.7f, 1.4f)

    // Lock combat HUD layout direction to LTR so left = move joystick, right = shoot/ADS/actions
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(modifier = Modifier.fillMaxSize().background(ObsidianNight)) {
            ZombieGameSurface(
                simulation = simulation,
                targetFps = settings.targetFps,
                vibrationEnabled = vibrationEnabled,
                onHudTick = onHudTick,
                modifier = Modifier.fillMaxSize()
            )

            TacticalCrosshair(
                isAiming = hud.isAiming,
                aimBlend = hud.aimBlend,
                isFiring = hud.isFiring,
                hitMarker = hud.hitMarkerActive,
                isHeadshot = hud.hitMarkerHeadshot,
                targetLocked = hud.targetLocked,
                modifier = Modifier.align(Alignment.Center)
            )
            if (hud.headshotBannerActive) {
                Surface(
                    color = HazardAmber.copy(alpha = 0.90f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .offset(y = (-42).dp)
                ) {
                    Text(
                        if (isAr) "إصابة رأس! 2x" else "HEADSHOT! 2x",
                        style = MaterialTheme.typography.labelSmall,
                        color = ObsidianNight,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .displayCutoutPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                // --- TOP-LEFT: Zone / Wave / FPS / Tier / Telemetry / Online ---
                Column(
                    modifier = Modifier.align(Alignment.TopStart),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Surface(
                        color = ObsidianNight.copy(alpha = 0.70f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.border(1.dp, EmeraldBio.copy(alpha = 0.40f), RoundedCornerShape(10.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    hud.zone.title(language),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "STG ${hud.stage} • W${hud.wave}/${hud.totalWaves} • ☠ ${hud.zombiesRemaining}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = HazardAmber
                                )
                            }
                            Surface(color = Color.White.copy(alpha = 0.10f), shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    "${hud.fps}/${settings.targetFps} FPS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (hud.fps >= (settings.targetFps * 0.8f).toInt()) EmeraldBio else HazardAmber,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Surface(color = ObsidianNight.copy(alpha = 0.62f), shape = RoundedCornerShape(8.dp)) {
                        Text(
                            "☠ ${hud.kills}  •  $${hud.cashSession}  •  ★ ${hud.score}  •  ${settings.graphicsTier.title(language)}" +
                                if (hud.activeQuestsCount > 0) "  •  Q ${hud.completedQuestsCount}/${hud.activeQuestsCount}" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.92f),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            color = ObsidianNight.copy(alpha = 0.62f),
                            shape = RoundedCornerShape(8.dp),
                            onClick = { if (!editLayoutMode) simulation.consumeFood() },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("hud_food_button")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    "🍖 ${hud.hunger.toInt()}% (${hud.foodRations})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (hud.hunger < 30f) HazardAmber else Color.White.copy(alpha = 0.92f)
                                )
                            }
                        }
                        Surface(
                            color = ObsidianNight.copy(alpha = 0.62f),
                            shape = RoundedCornerShape(8.dp),
                            onClick = { if (!editLayoutMode) simulation.consumeWater() },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("hud_water_button")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    "💧 ${hud.thirst.toInt()}% (${hud.waterBottles})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (hud.thirst < 30f) HazardAmber else Color.White.copy(alpha = 0.92f)
                                )
                            }
                        }
                    }

                    if (hud.isOnlineRoom) {
                        Surface(
                            color = ObsidianNight.copy(alpha = 0.78f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.border(
                                1.dp,
                                if (hud.isPvpMode) AlertCrimson.copy(alpha = 0.65f) else SignalCyan.copy(alpha = 0.55f),
                                RoundedCornerShape(8.dp)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (hud.isPvpMode) {
                                    val rivals = hud.remoteHud.take(2)
                                    Text(
                                        if (rivals.isEmpty()) "PvP • ${hud.score}"
                                        else rivals.joinToString(" | ") { "${it.displayName.take(6)} ${it.hp}HP" },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = HazardAmber,
                                        maxLines = 1
                                    )
                                } else {
                                    Text(
                                        if (isAr) "فريق (${hud.remoteHud.size + 1})" else "Squad (${hud.remoteHud.size + 1})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SignalCyan
                                    )
                                    Surface(
                                        color = EmeraldBio.copy(alpha = 0.92f),
                                        shape = RoundedCornerShape(6.dp),
                                        modifier = Modifier.clickable(onClick = onSendHealGift).padding(horizontal = 8.dp, vertical = 4.dp).testTag("hud_send_heal_button")
                                    ) {
                                        Text(if (isAr) "+علاج" else "+Heal", style = MaterialTheme.typography.labelSmall, color = ObsidianNight)
                                    }
                                    Surface(
                                        color = SignalCyan.copy(alpha = 0.92f),
                                        shape = RoundedCornerShape(6.dp),
                                        modifier = Modifier.clickable(onClick = onSendAmmoGift).padding(horizontal = 8.dp, vertical = 4.dp).testTag("hud_send_ammo_button")
                                    ) {
                                        Text(if (isAr) "+ذخيرة" else "+Ammo", style = MaterialTheme.typography.labelSmall, color = ObsidianNight)
                                    }
                                }
                            }
                        }
                    }
                }

                // --- TOP-CENTER: Boss Bar / Event Banner / Layout Editor Bar ---
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .widthIn(min = 230.dp, max = 390.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (editLayoutMode) {
                        val selStyle = settings.styleFor(selectedControlId)
                        Surface(
                            color = ObsidianNight.copy(alpha = 0.94f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .border(1.5.dp, SignalCyan, RoundedCornerShape(14.dp))
                                .testTag("hud_editor_panel")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        if (isAr) "تخصيص: ${selectedControlId.label(language)} (اسحب أي زر)"
                                        else "Edit: ${selectedControlId.label(language)} (Drag any button)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = SignalCyan,
                                        fontWeight = FontWeight.Bold
                                    )
                                    OutlinedButton(
                                        onClick = { onResetSingleButton(selectedControlId) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                        modifier = Modifier.height(34.dp).testTag("hud_reset_single_button")
                                    ) {
                                        Text(if (isAr) "إرجاع الزر" else "Reset Btn", style = MaterialTheme.typography.labelSmall)
                                    }
                                    IconButton(
                                        onClick = onResetHudLayout,
                                        modifier = Modifier.size(48.dp).testTag("hud_reset_all_button")
                                    ) {
                                        Icon(Icons.Default.RestartAlt, contentDescription = "Reset All", tint = HazardAmber)
                                    }
                                    Button(
                                        onClick = { editLayoutMode = false },
                                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldBio, contentColor = ObsidianNight),
                                        modifier = Modifier.height(40.dp).testTag("hud_editor_done_button")
                                    ) {
                                        Icon(Icons.Default.Check, null, modifier = Modifier.size(16.dp))
                                        Text(if (isAr) "حفظ" else "Done", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        if (isAr) "حجم ${(selStyle.scale * 100).toInt()}%" else "Size ${(selStyle.scale * 100).toInt()}%",
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                    Slider(
                                        value = selStyle.scale,
                                        onValueChange = { onUpdateButtonStyle(selectedControlId, selStyle.copy(scale = it)) },
                                        valueRange = 0.7f..1.5f,
                                        modifier = Modifier.width(86.dp).testTag("hud_btn_scale_slider")
                                    )
                                    Text(
                                        if (isAr) "شفافية ${(selStyle.alpha * 100).toInt()}%" else "Alpha ${(selStyle.alpha * 100).toInt()}%",
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                    Slider(
                                        value = selStyle.alpha,
                                        onValueChange = { onUpdateButtonStyle(selectedControlId, selStyle.copy(alpha = it)) },
                                        valueRange = 0.35f..1.0f,
                                        modifier = Modifier.width(86.dp).testTag("hud_btn_alpha_slider")
                                    )
                                    Text(
                                        if (isAr) "أيقونة ${(selStyle.iconScale * 100).toInt()}%" else "Icon ${(selStyle.iconScale * 100).toInt()}%",
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                    Slider(
                                        value = selStyle.iconScale,
                                        onValueChange = { onUpdateButtonStyle(selectedControlId, selStyle.copy(iconScale = it)) },
                                        valueRange = 0.7f..1.4f,
                                        modifier = Modifier.width(78.dp).testTag("hud_btn_icon_slider")
                                    )
                                }
                            }
                        }
                    } else if (hud.bossActive) {
                        Surface(
                            color = Color(0xCC350B0D),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth().border(1.dp, AlertCrimson, RoundedCornerShape(10.dp))
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(
                                        if (isAr) "الزعيم: ${hud.bossNameAr}" else "BOSS: ${hud.bossNameEn}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text("${hud.bossHp.toInt()} / ${hud.bossMaxHp.toInt()}", style = MaterialTheme.typography.labelSmall, color = HazardAmber)
                                }
                                LinearProgressIndicator(
                                    progress = { (hud.bossHp / hud.bossMaxHp.coerceAtLeast(1f)).coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                                    color = AlertCrimson,
                                    trackColor = Color.Black
                                )
                            }
                        }
                    } else if (!editLayoutMode) {
                        val targetCount = hud.totalKillsTarget.coerceAtLeast(hud.kills + hud.zombiesRemaining)
                        Surface(
                            color = ObsidianNight.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.border(1.dp, HazardAmber.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = HazardAmber, modifier = Modifier.size(16.dp))
                                Text(
                                    if (isAr) "اقتل جميع الزومبي  ${hud.kills} / $targetCount"
                                    else "Kill Zombies  ${hud.kills} / $targetCount",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    val banner = if (isAr) hud.bannerMessageAr else hud.bannerMessageEn
                    if (!editLayoutMode && banner.isNotBlank()) {
                        Surface(
                            color = ObsidianNight.copy(alpha = 0.80f),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.border(1.dp, HazardAmber.copy(alpha = 0.45f), RoundedCornerShape(50))
                        ) {
                            Text(
                                banner,
                                color = HazardAmber,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                // --- TOP-RIGHT: Rotating Radar + Edit Layout + Pause ---
                Row(
                    modifier = Modifier.align(Alignment.TopEnd),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    RadarMinimap(hud = hud)
                    Surface(
                        color = ObsidianNight.copy(alpha = 0.72f),
                        shape = CircleShape,
                        modifier = Modifier.size(48.dp).border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                    ) {
                        IconButton(onClick = { editLayoutMode = !editLayoutMode }, modifier = Modifier.testTag("hud_edit_layout_button")) {
                            Icon(Icons.Default.Tune, contentDescription = "Customize HUD", tint = if (editLayoutMode) HazardAmber else Color.White)
                        }
                    }
                    Surface(
                        color = ObsidianNight.copy(alpha = 0.72f),
                        shape = CircleShape,
                        modifier = Modifier.size(48.dp).border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                    ) {
                        IconButton(onClick = onTogglePause, modifier = Modifier.testTag("hud_pause_button")) {
                            Icon(Icons.Default.Pause, contentDescription = "Pause", tint = Color.White)
                        }
                    }
                }

                // --- LEFT SIDE: Medkit mid-left edge, Sprint above-right of Joystick, Large Joystick bottom-left ---
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 2.dp, bottom = 4.dp)
                        .size(width = (224 * btnScale).dp, height = (228 * btnScale).dp)
                ) {
                    // Medkit (green heart + badge) pinned mid-left edge above Joystick
                    Box(modifier = Modifier.align(Alignment.TopStart).padding(top = 18.dp).customControl(HudControlId.HEAL)) {
                        HudActionBtn(
                            icon = Icons.Default.Favorite,
                            desc = "Heal",
                            color = Color(0xFF144234),
                            iconTint = EmeraldBio,
                            sizeDp = ctrlSize(50f, HudControlId.HEAL),
                            iconScale = ctrlIconScale(HudControlId.HEAL),
                            badge = "${hud.medkits}",
                            testTag = "hud_heal_button"
                        ) { if (!editLayoutMode) simulation.useMedkit() }
                    }
                    // Sprint (running icon) positioned diagonally above-right of Joystick
                    Box(modifier = Modifier.align(Alignment.TopEnd).padding(top = 28.dp, end = 20.dp).customControl(HudControlId.SPRINT)) {
                        HudActionBtn(
                            icon = Icons.AutoMirrored.Filled.DirectionsRun,
                            desc = "Sprint",
                            color = if (hud.isSprinting) EmeraldBio else Color(0xFF28343A),
                            iconTint = if (hud.isSprinting) ObsidianNight else Color.White,
                            sizeDp = ctrlSize(50f, HudControlId.SPRINT),
                            iconScale = ctrlIconScale(HudControlId.SPRINT),
                            testTag = "hud_sprint_button"
                        ) { if (!editLayoutMode) simulation.inputSprinting = !simulation.inputSprinting }
                    }
                    // Large Movement Joystick bottom-left
                    Box(modifier = Modifier.align(Alignment.BottomStart).padding(start = 10.dp).customControl(HudControlId.JOYSTICK)) {
                        VirtualJoystick(
                            sizeDp = ctrlSize(124f, HudControlId.JOYSTICK),
                            enabled = !editLayoutMode,
                            onMove = { x, y, autoSprint ->
                                simulation.inputMoveX = x
                                simulation.inputMoveY = y
                                if (autoSprint) simulation.inputSprinting = true
                            }
                        )
                    }
                }

                // --- BOTTOM-CENTER: Interact Button + Weapon Bar + Unified Vitals/Ammo ---
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (hud.interactPromptVisible || editLayoutMode) {
                        Box(modifier = Modifier.customControl(HudControlId.INTERACT)) {
                            Button(
                                onClick = { if (!editLayoutMode) simulation.interactNearest() },
                                colors = ButtonDefaults.buttonColors(containerColor = HazardAmber, contentColor = ObsidianNight),
                                modifier = Modifier.height(48.dp).testTag("hud_interact_button")
                            ) {
                                Icon(Icons.Default.TouchApp, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isAr) "تفاعل / كنز" else "Interact / Loot", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }

                    // Free Fire-style quick weapon bar with visible PNG icons & instant one-tap switch
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.widthIn(max = 420.dp)
                    ) {
                        itemsIndexed(hud.ownedWeapons) { idx, w ->
                            val active = w == hud.equippedWeapon
                            val ammoPair = hud.weaponAmmoPairs[w]
                            Surface(
                                color = if (active) Color(0xE6152923) else ObsidianNight.copy(alpha = 0.72f),
                                shape = RoundedCornerShape(9.dp),
                                modifier = Modifier
                                    .width(78.dp)
                                    .height(50.dp)
                                    .border(
                                        width = if (active) 2.dp else 1.dp,
                                        color = if (active) HazardAmber else Color.White.copy(alpha = 0.28f),
                                        shape = RoundedCornerShape(9.dp)
                                    )
                                    .clickable { if (!editLayoutMode) simulation.switchWeapon(w) }
                                    .testTag("hud_weapon_slot_${w.name.lowercase()}")
                            ) {
                                Box(modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 2.dp)) {
                                    Text(
                                        "${idx + 1}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (active) HazardAmber else Color.LightGray,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.align(Alignment.TopStart)
                                    )
                                    Image(
                                        painter = painterResource(AssetIcons.weapon(w)),
                                        contentDescription = w.title(language),
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(28.dp)
                                            .align(Alignment.Center)
                                            .padding(top = 1.dp, bottom = 3.dp)
                                    )
                                    if (ammoPair != null) {
                                        Text(
                                            "${ammoPair.first}/${ammoPair.second}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (active) EmeraldBio else SignalCyan,
                                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                            maxLines = 1,
                                            modifier = Modifier.align(Alignment.BottomEnd)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Surface(
                        color = ObsidianNight.copy(alpha = 0.74f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(12.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(modifier = Modifier.width(142.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("HP", style = MaterialTheme.typography.labelSmall, color = Color.LightGray)
                                    Text(
                                        "${hud.hp}/${hud.maxHp}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (hud.hp < 35) AlertCrimson else EmeraldBio,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { (hud.hp.toFloat() / hud.maxHp.coerceAtLeast(1)).coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                                    color = if (hud.hp < 35) AlertCrimson else EmeraldBio,
                                    trackColor = Color.White.copy(alpha = 0.15f)
                                )
                                LinearProgressIndicator(
                                    progress = { hud.stamina.coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)),
                                    color = HazardAmber,
                                    trackColor = Color.White.copy(alpha = 0.10f)
                                )
                            }
                            Box(modifier = Modifier.width(1.dp).height(26.dp).background(Color.White.copy(alpha = 0.18f)))
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    "${hud.ammoInMag} / ${hud.ammoReserve}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (hud.ammoInMag == 0) AlertCrimson else SignalCyan,
                                    fontWeight = FontWeight.Bold
                                )
                                if (hud.reloading) {
                                    LinearProgressIndicator(
                                        progress = { hud.reloadProgress.coerceIn(0f, 1f) },
                                        modifier = Modifier.width(68.dp).height(4.dp).clip(RoundedCornerShape(2.dp)),
                                        color = HazardAmber,
                                        trackColor = Color.DarkGray
                                    )
                                } else {
                                    Text(hud.equippedWeapon.title(language), style = MaterialTheme.typography.labelSmall, color = Color.LightGray)
                                }
                            }
                        }
                    }
                }

                // --- RIGHT SIDE: Exact 1:1 Screenshot Action Arc (Fully independently customizable) ---
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(width = (242 * btnScale).dp, height = (254 * btnScale).dp)
                ) {
                    // Aim / Scope (top-right edge directly beneath Pause button)
                    Box(modifier = Modifier.align(Alignment.TopEnd).padding(end = 6.dp, top = 0.dp).customControl(HudControlId.AIM)) {
                        HudActionBtn(
                            icon = Icons.Default.CenterFocusStrong,
                            desc = "Aim ADS",
                            color = if (hud.isAiming) SignalCyan else Color(0xFF1F3038),
                            iconTint = if (hud.isAiming) ObsidianNight else SignalCyan,
                            sizeDp = ctrlSize(50f, HudControlId.AIM),
                            iconScale = ctrlIconScale(HudControlId.AIM),
                            testTag = "hud_aim_button"
                        ) { if (!editLayoutMode) simulation.inputAiming = !simulation.inputAiming }
                    }

                    // Grenade (amber, above-left of Fire button)
                    Box(modifier = Modifier.align(Alignment.TopStart).padding(start = 52.dp, top = 56.dp).customControl(HudControlId.GRENADE)) {
                        HudActionBtn(
                            icon = Icons.Default.LocalFireDepartment,
                            desc = "Grenade",
                            color = Color(0xFF423012),
                            iconTint = HazardAmber,
                            sizeDp = ctrlSize(50f, HudControlId.GRENADE),
                            iconScale = ctrlIconScale(HudControlId.GRENADE),
                            badge = "${hud.grenades}",
                            testTag = "hud_grenade_button"
                        ) { if (!editLayoutMode) simulation.throwGrenade() }
                    }

                    // Jump (far-right edge mid-height above Crouch)
                    Box(modifier = Modifier.align(Alignment.CenterEnd).padding(end = 0.dp, bottom = 26.dp).customControl(HudControlId.JUMP)) {
                        HudActionBtn(
                            icon = Icons.Default.ArrowUpward,
                            desc = "Jump",
                            color = Color(0xFF28343A),
                            iconTint = Color.White,
                            sizeDp = ctrlSize(50f, HudControlId.JUMP),
                            iconScale = ctrlIconScale(HudControlId.JUMP),
                            testTag = "hud_jump_button"
                        ) { if (!editLayoutMode) simulation.jump() }
                    }

                    // Reload (cyan, directly left of Fire button)
                    Box(modifier = Modifier.align(Alignment.BottomStart).padding(start = 6.dp, bottom = 64.dp).customControl(HudControlId.RELOAD)) {
                        HudActionBtn(
                            icon = Icons.Default.Refresh,
                            desc = "Reload",
                            color = Color(0xFF183642),
                            iconTint = SignalCyan,
                            sizeDp = ctrlSize(50f, HudControlId.RELOAD),
                            iconScale = ctrlIconScale(HudControlId.RELOAD),
                            testTag = "hud_reload_button"
                        ) { if (!editLayoutMode) simulation.triggerReload() }
                    }

                    // Backpack (amber, bottom-left below Reload)
                    Box(modifier = Modifier.align(Alignment.BottomStart).padding(start = 34.dp, bottom = 2.dp).customControl(HudControlId.BAG)) {
                        HudActionBtn(
                            icon = Icons.Default.Backpack,
                            desc = if (isAr) "الحقيبة" else "Backpack",
                            color = Color(0xFF3A3216),
                            iconTint = HazardAmber,
                            sizeDp = ctrlSize(50f, HudControlId.BAG),
                            iconScale = ctrlIconScale(HudControlId.BAG),
                            badge = "${hud.bagUsedSlots}",
                            testTag = "hud_bag_button"
                        ) {
                            if (!editLayoutMode) {
                                showBagDialog = true
                                onTutorialBagOpened()
                            }
                        }
                    }

                    // Crouch (bottom-right corner directly below Jump)
                    Box(modifier = Modifier.align(Alignment.BottomEnd).padding(end = 0.dp, bottom = 2.dp).customControl(HudControlId.CROUCH)) {
                        HudActionBtn(
                            icon = Icons.Default.KeyboardArrowDown,
                            desc = if (isAr) "انحناء" else "Crouch",
                            color = if (hud.isCrouching) HazardAmber else Color(0xFF28343A),
                            iconTint = if (hud.isCrouching) ObsidianNight else Color.White,
                            sizeDp = ctrlSize(50f, HudControlId.CROUCH),
                            iconScale = ctrlIconScale(HudControlId.CROUCH),
                            testTag = "hud_crouch_button"
                        ) { if (!editLayoutMode) simulation.toggleCrouch() }
                    }

                    // Quick 180° Tactical Turn (bottom-right left of Crouch)
                    Surface(
                        onClick = { if (!editLayoutMode) simulation.quickTurn180() },
                        color = Color(0xCC1E2B30),
                        shape = CircleShape,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 58.dp, bottom = 2.dp)
                            .size(48.dp)
                            .border(1.dp, SignalCyan.copy(alpha = 0.65f), CircleShape)
                            .testTag("hud_turn_180_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "180°",
                                color = SignalCyan,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Black,
                                maxLines = 1
                            )
                        }
                    }

                    // Large Red Fire Trigger (press-and-hold WITH drag-to-aim tracking)
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 56.dp, bottom = 36.dp)
                            .customControl(HudControlId.FIRE)
                            .size(ctrlSize(86f, HudControlId.FIRE))
                            .clip(CircleShape)
                            .background(if (hud.isFiring) AlertCrimson else AlertCrimson.copy(alpha = 0.88f))
                            .border(
                                width = if (hud.isFiring) 3.dp else 2.dp,
                                color = if (hud.isFiring) HazardAmber else Color.White.copy(alpha = 0.85f),
                                shape = CircleShape
                            )
                            .then(
                                if (!editLayoutMode) {
                                    Modifier.pointerInput(Unit) {
                                        awaitEachGesture {
                                            val down = awaitFirstDown(requireUnconsumed = false)
                                            down.consume()
                                            simulation.inputFiring = true
                                            var prev = down.position
                                            try {
                                                while (true) {
                                                    val event = awaitPointerEvent()
                                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                                    if (!change.pressed) {
                                                        change.consume()
                                                        break
                                                    }
                                                    val cur = change.position
                                                    val delta = cur - prev
                                                    prev = cur
                                                    if (delta != Offset.Zero) {
                                                        simulation.rotateCamera(delta.x * 0.85f, delta.y * 0.85f)
                                                    }
                                                    change.consume()
                                                }
                                            } finally {
                                                simulation.inputFiring = false
                                            }
                                        }
                                    }
                                } else Modifier
                            )
                            .testTag("hud_fire_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.GpsFixed,
                            contentDescription = "Fire",
                            tint = Color.White,
                            modifier = Modifier.size((36f * btnScale * settings.styleFor(HudControlId.FIRE).scale * ctrlIconScale(HudControlId.FIRE)).dp)
                        )
                    }
                }
            }

            // Pause Modal (Audio + Graphics + Performance + Camera Sensitivity + HUD Layout)
            if (hud.paused && hud.finishedSummary == null && !editLayoutMode) {
                AlertDialog(
                    onDismissRequest = onTogglePause,
                    containerColor = com.example.ui.theme.BunkerCardHigh,
                    titleContentColor = Color.White,
                    textContentColor = Color.White,
                    title = { Text(if (isAr) "تم إيقاف اللعبة مؤقتاً" else "Game Paused") },
                    text = {
                        Column(
                            modifier = Modifier.verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                if (isAr) "المنطقة: ${hud.zone.nameAr} • القتلى: ${hud.kills}"
                                else "Zone: ${hud.zone.nameEn} • Kills: ${hud.kills}",
                                style = MaterialTheme.typography.bodySmall,
                                color = SignalCyan
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        if (soundEnabled) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                                        contentDescription = null,
                                        tint = if (soundEnabled) EmeraldBio else Color.Gray,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(if (isAr) "الصوت" else "Audio", style = MaterialTheme.typography.bodyMedium)
                                }
                                Switch(
                                    checked = soundEnabled,
                                    onCheckedChange = onToggleSound,
                                    modifier = Modifier.testTag("pause_sound_switch")
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    if (isAr) "وضع تحسين الأداء" else "Performance Mode",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Switch(
                                    checked = settings.performanceMode,
                                    onCheckedChange = onUpdatePerformanceMode,
                                    modifier = Modifier.testTag("pause_performance_switch")
                                )
                            }
                            Text(
                                if (isAr) "جودة الرسومات" else "Graphics Quality",
                                style = MaterialTheme.typography.labelMedium,
                                color = HazardAmber
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(
                                    listOf(
                                        GraphicsTier.SMOOTH,
                                        GraphicsTier.STANDARD,
                                        GraphicsTier.HIGH,
                                        GraphicsTier.ULTRA
                                    )
                                ) { tier ->
                                    FilterChip(
                                        selected = settings.graphicsTier == tier,
                                        onClick = { onUpdateGraphicsTier(tier) },
                                        label = { Text(tier.title(language), style = MaterialTheme.typography.labelSmall) },
                                        modifier = Modifier.testTag("pause_tier_${tier.name.lowercase()}")
                                    )
                                }
                            }
                            Text(
                                if (isAr) "حساسية الكاميرا: ${"%.1f".format(settings.cameraSensitivity)}x"
                                else "Camera Sensitivity: ${"%.1f".format(settings.cameraSensitivity)}x",
                                style = MaterialTheme.typography.labelMedium
                            )
                            Slider(
                                value = settings.cameraSensitivity,
                                onValueChange = onUpdateCameraSensitivity,
                                valueRange = 0.4f..2.2f,
                                modifier = Modifier.fillMaxWidth().testTag("pause_sensitivity_slider")
                            )
                            OutlinedButton(
                                onClick = {
                                    onTogglePause()
                                    editLayoutMode = true
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pause_customize_buttons")
                            ) {
                                Icon(Icons.Default.Tune, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (isAr) "تخصيص أماكن وحجم الأزرار" else "Customize Buttons")
                            }
                            if (onOpenAiGuide != null) {
                                Button(
                                    onClick = onOpenAiGuide,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = SignalCyan,
                                        contentColor = ObsidianNight
                                    ),
                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pause_ai_guide_button")
                                ) {
                                    Icon(Icons.Default.Psychology, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isAr) "افتح المرشد الذكي (AI Guide)" else "Open AI Guide", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = onTogglePause,
                            modifier = Modifier.testTag("pause_resume_button")
                        ) { Text(if (isAr) "متابعة" else "Resume") }
                    },
                    dismissButton = {
                        OutlinedButton(
                            onClick = onExitMatch,
                            modifier = Modifier.testTag("pause_exit_button")
                        ) { Text(if (isAr) "خروج للقائمة" else "Exit") }
                    }
                )
            }

            // Live Free Fire-Style In-Match Survival Backpack Overlay (dark animated grid + 3D ground drop)
            InGameBackpackOverlay(
                visible = showBagDialog && hud.finishedSummary == null,
                hud = hud,
                language = language,
                simulation = simulation,
                onDismiss = { showBagDialog = false }
            )

            // Non-blocking compact AI Guide overlay during active tutorial ONLY
            if (tutorialState.active && !tutorialState.welcomeVisible && !tutorialState.completionVisible &&
                !hud.paused && hud.finishedSummary == null && !editLayoutMode && !showBagDialog
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 56.dp, start = 12.dp, end = 12.dp)
                ) {
                    TutorialGuideCard(
                        state = tutorialState,
                        isAr = isAr,
                        compactMode = true,
                        onNext = onTutorialNext,
                        onSkip = onTutorialSkip,
                        onToggleVoice = onTutorialToggleVoice,
                        onSpeakCurrent = onTutorialSpeak,
                        onCtaAction = { step ->
                            when (step.context) {
                                TutorialContext.IN_GAME -> if (step.highlightTag == "hud_bag_button") {
                                    showBagDialog = true
                                    onTutorialBagOpened()
                                } else onTutorialCta(step)
                                else -> onTutorialCta(step)
                            }
                        }
                    )
                }
            }

            hud.finishedSummary?.let { summary ->
                AlertDialog(
                    onDismissRequest = onExitMatch,
                    containerColor = com.example.ui.theme.BunkerCardHigh,
                    titleContentColor = Color.White,
                    textContentColor = Color.White,
                    title = {
                        Text(
                            if (summary.victory) {
                                if (isAr) "انتصار! اكتملت المرحلة ${summary.stage}" else "Victory! Stage ${summary.stage} Clear"
                            } else {
                                if (isAr) "سقط الناجي" else "Defeated"
                            },
                            color = if (summary.victory) EmeraldBio else AlertCrimson
                        )
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(if (isAr) "القتلى: ${summary.kills} • النقاط: ${summary.score}" else "Kills: ${summary.kills} • Score: ${summary.score}")
                            if (summary.isReplay) {
                                Text(
                                    if (isAr) "وضع إعادة المرحلة: لا توجد مكافآت اقتصادية إضافية (0$ / 0 جواهر)." else "Replay mode: Zero extra economic rewards ($0 / 0 gems).",
                                    color = HazardAmber,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            } else {
                                Text(
                                    if (isAr) "المكافآت: +${summary.cashEarned}$ • +${summary.gemsEarned} جواهر • +${summary.scrapEarned} خردة"
                                    else "Rewards: +$${summary.cashEarned} • +${summary.gemsEarned} gems • +${summary.scrapEarned} scrap",
                                    color = EmeraldBio
                                )
                            }
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = onExitMatch,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldBio, contentColor = ObsidianNight),
                            modifier = Modifier.testTag("summary_done_button")
                        ) {
                            Text(if (isAr) "العودة" else "Continue")
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun TacticalCrosshair(
    isAiming: Boolean,
    aimBlend: Float,
    isFiring: Boolean,
    hitMarker: Boolean,
    isHeadshot: Boolean,
    targetLocked: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(56.dp)) {
        val c = center
        val baseGap = (12f - aimBlend * 6f + (if (isFiring) 7f else 0f)).coerceAtLeast(4f)
        val lineLen = if (isAiming) 10f else 12f
        val col = when {
            targetLocked -> AlertCrimson
            isAiming -> SignalCyan
            else -> Color.White.copy(alpha = 0.92f)
        }
        val strokeW = if (targetLocked || isAiming) 3.0f else 2.5f

        drawLine(col, Offset(c.x - baseGap - lineLen, c.y), Offset(c.x - baseGap, c.y), strokeW, cap = StrokeCap.Round)
        drawLine(col, Offset(c.x + baseGap, c.y), Offset(c.x + baseGap + lineLen, c.y), strokeW, cap = StrokeCap.Round)
        drawLine(col, Offset(c.x, c.y - baseGap - lineLen), Offset(c.x, c.y - baseGap), strokeW, cap = StrokeCap.Round)
        drawLine(col, Offset(c.x, c.y + baseGap), Offset(c.x, c.y + baseGap + lineLen), strokeW, cap = StrokeCap.Round)

        // Subtle outer ADS reticle ring for crisp precision feeling
        if (aimBlend > 0.35f) {
            drawCircle(
                color = col.copy(alpha = 0.32f * aimBlend),
                radius = 20f - aimBlend * 4f,
                center = c,
                style = Stroke(width = 1.6f)
            )
        }
        drawCircle(if (targetLocked) AlertCrimson else if (isAiming) SignalCyan else EmeraldBio, radius = if (targetLocked) 3.4f else 2.8f, center = c)

        if (hitMarker) {
            val h = if (isHeadshot) 13f else 10f
            val g = 4f
            val hitCol = if (isHeadshot) HazardAmber else AlertCrimson
            val sw = if (isHeadshot) 4.0f else 3.2f
            drawLine(hitCol, Offset(c.x - g - h, c.y - g - h), Offset(c.x - g, c.y - g), sw, cap = StrokeCap.Round)
            drawLine(hitCol, Offset(c.x + g, c.y - g), Offset(c.x + g + h, c.y - g - h), sw, cap = StrokeCap.Round)
            drawLine(hitCol, Offset(c.x - g - h, c.y + g + h), Offset(c.x - g, c.y + g), sw, cap = StrokeCap.Round)
            drawLine(hitCol, Offset(c.x + g, c.y + g), Offset(c.x + g + h, c.y + g + h), sw, cap = StrokeCap.Round)
            if (isHeadshot) {
                drawCircle(HazardAmber.copy(alpha = 0.65f), radius = 15f, center = c, style = Stroke(width = 2.0f))
            }
        }
    }
}

@Composable
private fun RadarMinimap(hud: HudSnapshot) {
    val sizeDp = 82.dp
    val density = LocalDensity.current
    val rPx = with(density) { (sizeDp * 0.5f).toPx() }
    val fx = Math3D.forwardX(hud.playerYaw)
    val fz = Math3D.forwardZ(hud.playerYaw)
    val rx = Math3D.rightX(hud.playerYaw)
    val rz = Math3D.rightZ(hud.playerYaw)
    // World North is -Z (playerYaw = 180° faces North)
    val northDotRight = -rz
    val northDotFwd = -fz
    val northRadiusPx = rPx - with(density) { 11.dp.toPx() }
    val northOffX = (northDotRight * northRadiusPx / density.density).roundToInt()
    val northOffY = (-northDotFwd * northRadiusPx / density.density).roundToInt()

    Box(
        modifier = Modifier
            .size(sizeDp)
            .clip(CircleShape)
            .background(ObsidianNight.copy(alpha = 0.74f))
            .border(1.5.dp, EmeraldBio.copy(alpha = 0.78f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = size.minDimension * 0.5f
            val scale = r / 44f

            fun mapRel(dx: Float, dz: Float): Offset {
                val dotRight = dx * rx + dz * rz
                val dotFwd = dx * fx + dz * fz
                return Offset(
                    (center.x + dotRight * scale).coerceIn(6f, size.width - 6f),
                    (center.y - dotFwd * scale).coerceIn(6f, size.height - 6f)
                )
            }

            drawCircle(EmeraldBio.copy(alpha = 0.22f), radius = r * 0.52f, center = center, style = Stroke(1f))
            drawLine(EmeraldBio.copy(alpha = 0.16f), Offset(center.x, 5f), Offset(center.x, size.height - 5f), 1f)
            drawLine(EmeraldBio.copy(alpha = 0.16f), Offset(5f, center.y), Offset(size.width - 5f, center.y), 1f)

            hud.radarLoot.forEach { (dx, dz) -> drawCircle(HazardAmber, radius = 3.2f, center = mapRel(dx, dz)) }
            hud.radarAllies.forEach { (dx, dz) -> drawCircle(SignalCyan, radius = 3.6f, center = mapRel(dx, dz)) }
            hud.radarZombies.forEach { (dx, dz, isBoss) ->
                drawCircle(if (isBoss) Color.Magenta else AlertCrimson, radius = if (isBoss) 5.0f else 2.8f, center = mapRel(dx, dz))
            }
            // Player forward directional arrow triangle pointing straight up
            val arrowPath = Path().apply {
                moveTo(center.x, center.y - 7.5f)
                lineTo(center.x - 5.5f, center.y + 5.5f)
                lineTo(center.x, center.y + 2.5f)
                lineTo(center.x + 5.5f, center.y + 5.5f)
                close()
            }
            drawPath(arrowPath, color = EmeraldBio)
        }
        Text(
            "N",
            style = MaterialTheme.typography.labelSmall,
            color = HazardAmber,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.offset(x = northOffX.dp, y = northOffY.dp)
        )
    }
}

@Composable
private fun VirtualJoystick(
    sizeDp: Dp,
    enabled: Boolean,
    onMove: (Float, Float, Boolean) -> Unit
) {
    var knob by remember { mutableStateOf(Offset.Zero) }
    val density = LocalDensity.current
    val maxR = with(density) { (sizeDp * 0.42f).toPx() }
    val boxCenter = with(density) { Offset((sizeDp * 0.5f).toPx(), (sizeDp * 0.5f).toPx()) }

    fun emitOffset(raw: Offset) {
        val len = sqrt(raw.x * raw.x + raw.y * raw.y)
        knob = if (len > maxR && len > 0.001f) Offset(raw.x / len * maxR, raw.y / len * maxR) else raw
        val nx = (knob.x / maxR).coerceIn(-1f, 1f)
        val ny = (-knob.y / maxR).coerceIn(-1f, 1f)
        val autoSprint = ny > 0.88f && len >= maxR * 0.92f
        if (sqrt(nx * nx + ny * ny) < 0.12f) onMove(0f, 0f, false)
        else onMove(nx, ny, autoSprint)
    }

    Box(
        modifier = Modifier
            .size(sizeDp)
            .clip(CircleShape)
            .background(ObsidianNight.copy(alpha = 0.46f))
            .border(1.5.dp, Color.White.copy(alpha = 0.34f), CircleShape)
            .then(
                if (enabled) {
                    Modifier.pointerInput(maxR, boxCenter) {
                        awaitEachGesture {
                            // Zero touch-slop + dedicated pointer ID so camera drag & fire stay independent
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            emitOffset(down.position - boxCenter)
                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) {
                                        change.consume()
                                        break
                                    }
                                    emitOffset(change.position - boxCenter)
                                    change.consume()
                                }
                            } finally {
                                knob = Offset.Zero
                                onMove(0f, 0f, false)
                            }
                        }
                    }
                } else Modifier
            )
            .testTag("hud_joystick"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val outer = size.minDimension * 0.44f
            drawCircle(Color.White.copy(alpha = 0.16f), radius = size.minDimension * 0.25f, center = center, style = Stroke(1.5f))

            // Directional indicator chevrons matching verified movement axes (Up=Fwd, Down=Back, Left=Left, Right=Right)
            val arrowColor = EmeraldBio.copy(alpha = 0.72f)
            val tip = 7f
            val wing = 5.5f
            val upPath = Path().apply {
                moveTo(center.x, center.y - outer)
                lineTo(center.x - wing, center.y - outer + tip)
                lineTo(center.x + wing, center.y - outer + tip)
                close()
            }
            val downPath = Path().apply {
                moveTo(center.x, center.y + outer)
                lineTo(center.x - wing, center.y + outer - tip)
                lineTo(center.x + wing, center.y + outer - tip)
                close()
            }
            val leftPath = Path().apply {
                moveTo(center.x - outer, center.y)
                lineTo(center.x - outer + tip, center.y - wing)
                lineTo(center.x - outer + tip, center.y + wing)
                close()
            }
            val rightPath = Path().apply {
                moveTo(center.x + outer, center.y)
                lineTo(center.x + outer - tip, center.y - wing)
                lineTo(center.x + outer - tip, center.y + wing)
                close()
            }
            drawPath(upPath, color = arrowColor)
            drawPath(downPath, color = arrowColor)
            drawPath(leftPath, color = arrowColor)
            drawPath(rightPath, color = arrowColor)

            drawCircle(
                color = SignalCyan.copy(alpha = 0.85f),
                radius = size.minDimension * 0.18f,
                center = Offset(center.x + knob.x, center.y + knob.y)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.80f),
                radius = size.minDimension * 0.058f,
                center = Offset(center.x + knob.x, center.y + knob.y)
            )
        }
    }
}

@Composable
private fun HudActionBtn(
    icon: ImageVector,
    desc: String,
    color: Color,
    iconTint: Color = Color.White,
    sizeDp: Dp = 48.dp,
    iconScale: Float = 1.0f,
    badge: String? = null,
    testTag: String = "",
    onClick: () -> Unit
) {
    Box(contentAlignment = Alignment.TopEnd) {
        Surface(
            color = color.copy(alpha = 0.86f),
            shape = CircleShape,
            modifier = Modifier
                .size(sizeDp)
                .border(1.5.dp, Color.White.copy(alpha = 0.34f), CircleShape)
        ) {
            IconButton(
                onClick = onClick,
                modifier = if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier
            ) {
                Icon(
                    icon,
                    contentDescription = desc,
                    tint = iconTint,
                    modifier = Modifier.size((sizeDp.value * 0.44f * iconScale.coerceIn(0.7f, 1.4f)).dp)
                )
            }
        }
        if (badge != null) {
            Surface(
                color = ObsidianNight,
                shape = CircleShape,
                modifier = Modifier.size(20.dp).border(1.dp, iconTint.copy(alpha = 0.7f), CircleShape)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(badge, style = MaterialTheme.typography.labelSmall, color = Color.White)
                }
            }
        }
    }
}
