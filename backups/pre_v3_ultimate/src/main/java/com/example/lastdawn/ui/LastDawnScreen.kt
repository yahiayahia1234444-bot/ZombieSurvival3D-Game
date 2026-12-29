package com.example.lastdawn.ui

import android.app.Application
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Dangerous
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.game.model.ControlAndGraphicsSettings
import com.example.game.model.GraphicsTier
import com.example.game.model.PlayerProfile
import com.example.lastdawn.engine.InteractPromptKind
import com.example.lastdawn.engine.LastDawnGameSurface
import com.example.lastdawn.viewmodel.LastDawnOverlayTab
import com.example.lastdawn.viewmodel.LastDawnViewModel
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.EmeraldBio
import com.example.ui.theme.HazardAmber
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.SignalCyan

@Composable
fun LastDawnScreen(
    userId: String,
    isAr: Boolean,
    initialGraphicsTier: GraphicsTier,
    initialDayNight: Boolean,
    playerProfile: PlayerProfile? = null,
    controlSettings: ControlAndGraphicsSettings? = null,
    onExitToMainMenu: () -> Unit
) {
    val context = LocalContext.current
    val vm: LastDawnViewModel = viewModel(
        key = "the_last_dawn_$userId",
        factory = viewModelFactory {
            initializer {
                LastDawnViewModel(
                    application = context.applicationContext as Application,
                    userId = userId,
                    initialGraphicsTier = initialGraphicsTier,
                    initialDayNight = initialDayNight
                )
            }
        }
    )

    val hud by vm.hud.collectAsStateWithLifecycle()
    val save by vm.saveState.collectAsStateWithLifecycle()
    val overlay by vm.overlayTab.collectAsStateWithLifecycle()
    val dialogueNpc by vm.activeDialogueNpc.collectAsStateWithLifecycle()
    val tier by vm.graphicsTier.collectAsStateWithLifecycle()
    val dayNight by vm.dayNightEnabled.collectAsStateWithLifecycle()

    LaunchedEffect(playerProfile, controlSettings) {
        vm.syncClassicProfile(playerProfile, controlSettings)
    }

    vm.simulation.isArabic = isAr

    BackHandler {
        when {
            dialogueNpc != null -> vm.dismissDialogue()
            overlay != LastDawnOverlayTab.NONE -> vm.closeOverlay()
            hud.isPaused -> vm.togglePause()
            else -> vm.togglePause()
        }
    }

    DisposableEffect(Unit) {
        onDispose { vm.saveNow() }
    }

    val btnScale = save.hudButtonScale.coerceIn(0.75f, 1.35f)
    val hudAlpha = save.hudOpacity.coerceIn(0.45f, 1.0f)
    val joyScale = save.hudJoystickScale.coerceIn(0.75f, 1.35f)

    // CRITICAL: Lock gameplay HUD to STRICT LTR so Arabic device RTL NEVER flips Joystick/FIRE/Minimap!
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianNight)
                .displayCutoutPadding()
        ) {
            // 1) Live 3D OpenGL ES Open World Viewport
            LastDawnGameSurface(
                simulation = vm.simulation,
                graphicsTier = tier,
                dayNightEnabled = dayNight,
                onHudSnapshot = vm::onHudSnapshot,
                modifier = Modifier.fillMaxSize()
            )

            // 2) Dynamic Center Crosshair Reticle (only on foot & unpaused)
            if (hud.mountedVehicleId == null && !hud.isPaused && overlay == LastDawnOverlayTab.NONE) {
                RefCrosshairReticle(
                    isAiming = hud.isAiming,
                    flash = hud.muzzleFlashActive,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            // 3) TOP-LEFT: Compact Region, Stage, Live FPS, Stats, Hunger/Thirst, Mission Card
            Column(
                modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Surface(
                    color = RefGlassDark.copy(alpha = 0.78f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(10.dp))
                ) {
                    Column(modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Apartment, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                            Text(
                                text = if (hud.insideBuildingId != null) {
                                    "${if (isAr) hud.insideBuildingNameAr else hud.insideBuildingNameEn} • F${hud.currentFloor + 1}"
                                } else {
                                    if (isAr) hud.regionNameAr else hud.regionNameEn
                                },
                                color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${hud.fps}/60 FPS",
                                color = if (hud.fps >= 40) RefEmerald else RefAmber,
                                fontWeight = FontWeight.Bold, fontSize = 10.sp
                            )
                        }
                        Text(
                            text = "${hud.stageCode}  •  D${hud.dayNumber} ${"%02d:00".format(hud.timeOfDayHours.toInt())}",
                            color = RefAmber, fontWeight = FontWeight.Bold, fontSize = 9.5.sp
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            MiniStat(Icons.Default.Dangerous, "${hud.zombiesKilled}", Color.White)
                            MiniStat(Icons.Default.AttachMoney, "${hud.cash}", RefAmber)
                            MiniStat(Icons.Default.Star, "Lv.${hud.level}", RefCyan)
                            MiniStat(Icons.Default.Backpack, "${hud.totalBagItems}/${hud.bagCapacity}", Color.LightGray)
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    SurvivalChip(Icons.Default.Restaurant, "${hud.hunger.toInt()}% (${hud.foodCount})", Color(0xFFFF5E5B))
                    SurvivalChip(Icons.Default.WaterDrop, "${hud.thirst.toInt()}% (${hud.waterCount})", Color(0xFF3FA7FF))
                }
                if (hud.activeQuestTitleEn.isNotBlank()) {
                    Surface(
                        color = RefGlassDark.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .width(195.dp)
                            .border(1.dp, RefAmber.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                            .clickable { vm.openTab(LastDawnOverlayTab.QUESTS) }
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("!", color = RefAmber, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                            Column {
                                Text(if (isAr) "المهمة الحالية:" else "Current Mission:", color = RefAmber, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    text = if (isAr) hud.activeQuestTitleAr else hud.activeQuestTitleEn,
                                    color = Color.White, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // 4) TOP-CENTER: Objective Counter Pill + Region Subtitle + Boss Bar + Toast
            Column(
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    color = RefGlassDark.copy(alpha = 0.84f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(16.dp))
                ) {
                    Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = RefAmber, modifier = Modifier.size(16.dp))
                        Text(
                            text = if (isAr) "اقتل الزومبي ${hud.zombiesKilled}/${hud.zombiesKilled + hud.zombiesRemaining}" else "Eliminate Zombies ${hud.zombiesKilled}/${hud.zombiesKilled + hud.zombiesRemaining}",
                            color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.5.sp
                        )
                    }
                }
                Surface(
                    color = RefGlassDark.copy(alpha = 0.82f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.border(1.2.dp, RefAmber.copy(alpha = 0.85f), RoundedCornerShape(14.dp))
                ) {
                    Text(
                        text = if (isAr) hud.regionNameAr else hud.regionNameEn,
                        color = RefAmber, fontWeight = FontWeight.Bold, fontSize = 10.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp)
                    )
                }
                if (hud.nearbyBossNameEn != null) {
                    Surface(color = RefGlassDark.copy(alpha = 0.88f), shape = RoundedCornerShape(10.dp), modifier = Modifier.width(240.dp)) {
                        Column(modifier = Modifier.padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            val phaseTxt = if (hud.nearbyBossPhase >= 2) " [P${hud.nearbyBossPhase}]" else ""
                            Text((if (isAr) hud.nearbyBossNameAr.orEmpty() else hud.nearbyBossNameEn.orEmpty()) + phaseTxt, color = AlertCrimson, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            LinearProgressIndicator(
                                progress = { (hud.nearbyBossHp.toFloat() / hud.nearbyBossMaxHp.coerceAtLeast(1)).coerceIn(0f, 1f) },
                                color = if (hud.nearbyBossPhase >= 3) HazardAmber else AlertCrimson,
                                modifier = Modifier.fillMaxWidth().height(5.dp)
                            )
                        }
                    }
                }
                val toast = if (isAr) hud.toastAr else hud.toastEn
                if (!toast.isNullOrBlank()) {
                    Surface(
                        color = RefGlassDark.copy(alpha = 0.90f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.border(1.dp, RefEmerald, RoundedCornerShape(10.dp))
                    ) {
                        Text(toast, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
                    }
                }
            }

            // 5) TOP-RIGHT: Circular Radar Minimap + Settings Gear + Pause Button
            Row(
                modifier = Modifier.align(Alignment.TopEnd).padding(10.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (hud.insideBuildingId == null) {
                    RefCircularMinimap(
                        playerX = hud.worldX,
                        playerZ = hud.worldZ,
                        playerYaw = hud.yaw,
                        zombies = vm.simulation.zombies.map { it.x to it.z },
                        vehicles = save.vehicles.map { it.worldX to it.worldZ },
                        activeEvent = save.activeEvent?.let { it.worldX to it.worldZ },
                        onClick = { vm.openTab(LastDawnOverlayTab.MAP) }
                    )
                }
                RefCircleActionButton(
                    icon = Icons.Default.Settings,
                    contentDescription = "Settings",
                    ringColor = Color.White.copy(alpha = 0.6f),
                    sizeDp = 48.dp,
                    scale = 0.95f,
                    opacity = hudAlpha,
                    tag = "ld_btn_settings",
                    onClick = { vm.openTab(LastDawnOverlayTab.SETTINGS) }
                )
                RefCircleActionButton(
                    icon = Icons.Default.Pause,
                    contentDescription = "Pause",
                    ringColor = Color.White.copy(alpha = 0.6f),
                    sizeDp = 48.dp,
                    scale = 0.95f,
                    opacity = hudAlpha,
                    tag = "ld_btn_pause",
                    onClick = vm::togglePause
                )
            }

            // 6) BOTTOM CONTROLS: Auto-Switch between On-Foot Combat HUD & Vehicle Driving HUD
            if (hud.mountedVehicleId != null) {
                RefVehicleHud(
                    hud = hud,
                    isAr = isAr,
                    onSteer = { vm.simulation.pedalSteer = it },
                    onThrottle = { vm.simulation.pedalThrottle = it },
                    onBrake = { vm.simulation.brakeHeld = it },
                    onToggleLights = vm::toggleHeadlights,
                    onToggleEngine = vm::toggleEngine,
                    onCycleCamera = vm::cycleCameraAngle,
                    onExit = vm::dismountVehicle
                )
            } else {
                // Bottom-Left (STRICT LTR): Heal + Sprint above Circular D-Pad Joystick
                Column(
                    modifier = Modifier.align(Alignment.BottomStart).padding(start = 18.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.Start
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        RefCircleActionButton(
                            icon = Icons.Default.Favorite,
                            contentDescription = "Quick Heal",
                            ringColor = RefEmerald,
                            tint = RefEmerald,
                            badgeCount = hud.medkitCount,
                            sizeDp = 52.dp,
                            scale = btnScale,
                            opacity = hudAlpha,
                            tag = "ld_heal_btn",
                            onClick = vm::quickHeal
                        )
                        RefCircleActionButton(
                            icon = Icons.AutoMirrored.Filled.DirectionsRun,
                            contentDescription = "Sprint",
                            ringColor = if (hud.isSprinting) RefEmerald else Color.White,
                            tint = if (hud.isSprinting) RefEmerald else Color.White,
                            active = hud.isSprinting,
                            sizeDp = 52.dp,
                            scale = btnScale,
                            opacity = hudAlpha,
                            tag = "ld_sprint_btn",
                            onClick = vm::toggleSprint
                        )
                    }
                    RefJoystick(
                        scale = joyScale,
                        opacity = hudAlpha,
                        onMove = { x, y ->
                            vm.simulation.moveX = x
                            vm.simulation.moveY = y
                        }
                    )
                }

                // Bottom-Center (STRICT LTR): Interact prompt + Dual Weapon Slots + HP/Stamina Bar
                Column(
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val prompt = hud.interactPrompt
                    if (prompt.kind != InteractPromptKind.NONE) {
                        val isLocked = prompt.lockedReasonEn != null
                        Button(
                            onClick = vm::interact,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isLocked) HazardAmber else EmeraldBio,
                                contentColor = ObsidianNight
                            ),
                            modifier = Modifier.height(48.dp).testTag("ld_interact_btn")
                        ) {
                            Text(
                                text = if (isLocked) (if (isAr) prompt.lockedReasonAr else prompt.lockedReasonEn).orEmpty()
                                else (if (isAr) prompt.labelAr else prompt.labelEn),
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }
                    RefWeaponSlotsBar(
                        hud = hud,
                        isAr = isAr,
                        opacity = hudAlpha,
                        onSelectSlot1 = { vm.selectWeaponSlot(1) },
                        onSelectSlot2 = { vm.selectWeaponSlot(2) }
                    )
                }

                // Bottom-Right (STRICT LTR): Clustered Fire/Aim/Jump/Molotov/Reload/Bag/Crouch matching Image 2!
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 14.dp, bottom = 12.dp)
                        .size(width = 248.dp, height = 228.dp)
                ) {
                    // Blue AIM/ADS button (top right)
                    Box(modifier = Modifier.align(Alignment.TopEnd).padding(top = 6.dp, end = 6.dp)) {
                        RefCircleActionButton(
                            icon = Icons.Default.MyLocation,
                            contentDescription = "Aim ADS",
                            ringColor = RefCyan,
                            tint = RefCyan,
                            active = hud.isAiming,
                            sizeDp = 54.dp,
                            scale = btnScale,
                            opacity = hudAlpha,
                            tag = "ld_aim_btn",
                            onClick = vm::toggleAim
                        )
                    }
                    // Amber Fire/Molotov Ability (upper left of Fire)
                    Box(modifier = Modifier.align(Alignment.TopCenter).padding(top = 34.dp, end = 24.dp)) {
                        RefCircleActionButton(
                            icon = Icons.Default.LocalFireDepartment,
                            contentDescription = "Molotov Fire Ability",
                            ringColor = RefAmber,
                            tint = RefAmber,
                            badgeCount = hud.grenadeCount,
                            sizeDp = 50.dp,
                            scale = btnScale,
                            opacity = hudAlpha,
                            tag = "ld_ability_btn",
                            onClick = vm::throwGrenade
                        )
                    }
                    // Jump button (middle right above Crouch)
                    Box(modifier = Modifier.align(Alignment.CenterEnd).padding(bottom = 18.dp, end = 2.dp)) {
                        RefCircleActionButton(
                            icon = Icons.Default.ArrowUpward,
                            contentDescription = "Jump",
                            ringColor = Color.White,
                            sizeDp = 50.dp,
                            scale = btnScale,
                            opacity = hudAlpha,
                            tag = "ld_jump_btn",
                            onClick = vm::jump
                        )
                    }
                    // Cyan Reload button (left of Fire)
                    Box(modifier = Modifier.align(Alignment.CenterStart).padding(top = 48.dp, start = 16.dp)) {
                        RefCircleActionButton(
                            icon = Icons.Default.Refresh,
                            contentDescription = "Reload",
                            ringColor = RefCyan,
                            tint = RefCyan,
                            sizeDp = 48.dp,
                            scale = btnScale,
                            opacity = hudAlpha,
                            tag = "ld_reload_btn",
                            onClick = vm::reload
                        )
                    }
                    // Large RED FIRE button (center-right hero with Free Fire drag-to-aim!)
                    Box(modifier = Modifier.align(Alignment.BottomEnd).padding(end = 42.dp, bottom = 30.dp)) {
                        RefFireButton(
                            scale = btnScale,
                            opacity = hudAlpha,
                            onFireState = { vm.simulation.firingHeld = it },
                            onTapFire = { vm.simulation.tryFireWeapon() },
                            onDragLook = { dx, dy -> vm.simulation.rotateCamera(dx, dy) }
                        )
                    }
                    // Amber Backpack button (lower-left of Fire)
                    Box(modifier = Modifier.align(Alignment.BottomStart).padding(start = 34.dp, bottom = 6.dp)) {
                        RefCircleActionButton(
                            icon = Icons.Default.Backpack,
                            contentDescription = "Backpack",
                            ringColor = RefAmber,
                            tint = RefAmber,
                            badgeCount = hud.totalBagItems,
                            sizeDp = 50.dp,
                            scale = btnScale,
                            opacity = hudAlpha,
                            tag = "ld_btn_bag",
                            onClick = { vm.openTab(LastDawnOverlayTab.BAG_CRAFT) }
                        )
                    }
                    // Crouch button (bottom-right corner)
                    Box(modifier = Modifier.align(Alignment.BottomEnd).padding(end = 2.dp, bottom = 2.dp)) {
                        RefCircleActionButton(
                            icon = Icons.Default.AccessibilityNew,
                            contentDescription = "Crouch",
                            ringColor = if (hud.isCrouching) RefAmber else Color.White,
                            tint = if (hud.isCrouching) RefAmber else Color.White,
                            active = hud.isCrouching,
                            sizeDp = 48.dp,
                            scale = btnScale,
                            opacity = hudAlpha,
                            tag = "ld_crouch_btn",
                            onClick = vm::toggleCrouch
                        )
                    }
                }
            }

            // 7) Pause Dialog
            if (hud.isPaused && overlay == LastDawnOverlayTab.NONE) {
                LastDawnPauseDialog(
                    isAr = isAr,
                    onResume = vm::togglePause,
                    onSave = vm::saveNow,
                    onOpenMap = { vm.openTab(LastDawnOverlayTab.MAP) },
                    onOpenQuests = { vm.openTab(LastDawnOverlayTab.QUESTS) },
                    onOpenBag = { vm.openTab(LastDawnOverlayTab.BAG_CRAFT) },
                    onOpenBase = { vm.openTab(LastDawnOverlayTab.BASE_WORLD) },
                    onOpenSocial = { vm.openTab(LastDawnOverlayTab.SOCIAL_VEHICLES) },
                    onOpenSettings = { vm.openTab(LastDawnOverlayTab.SETTINGS) },
                    onExitToMenu = { vm.saveNow(); onExitToMainMenu() }
                )
            }

            // 8) Modal Overlays
            when (overlay) {
                LastDawnOverlayTab.MAP -> LastDawnMapPanel(save, isAr, vm::fastTravelHome, vm::closeOverlay)
                LastDawnOverlayTab.QUESTS -> LastDawnQuestsPanel(save, isAr, vm::activateQuest, vm::closeOverlay)
                LastDawnOverlayTab.BAG_CRAFT -> LastDawnBagCraftPanel(
                    save, isAr, vm::useItem, vm::craft, vm::buyOrEquipWeapon, vm::upgradeWeapon, vm::upgradeSkill, vm::closeOverlay
                )
                LastDawnOverlayTab.BASE_WORLD -> LastDawnBaseAndLivingWorldPanel(save, isAr, vm::upgradeFacility, vm::closeOverlay)
                LastDawnOverlayTab.SOCIAL_VEHICLES -> LastDawnSocialAndVehiclesPanel(
                    save, isAr, vm::selectCompanion, vm::refuelVehicle, vm::repairVehicle, vm::storeInTrunk, vm::closeOverlay
                )
                LastDawnOverlayTab.SETTINGS -> LastDawnSettingsPanel(
                    tier = tier,
                    qualityPreset = save.qualityPreset,
                    dayNightEnabled = dayNight,
                    cameraDistance = save.cameraDistance,
                    cameraSensitivity = save.cameraSensitivity,
                    cameraAngleMode = save.cameraAngleMode,
                    hudButtonScale = save.hudButtonScale,
                    hudOpacity = save.hudOpacity,
                    hudJoystickScale = save.hudJoystickScale,
                    musicVolume = save.musicVolume,
                    sfxVolume = save.sfxVolume,
                    ambientVolume = save.ambientVolume,
                    isAr = isAr,
                    onTierChange = vm::setGraphicsTier,
                    onPresetChange = vm::setQualityPreset,
                    onDayNightChange = vm::setDayNight,
                    onCameraDistanceChange = vm::setCameraDistance,
                    onCameraSensitivityChange = vm::setCameraSensitivity,
                    onCycleCameraAngle = vm::cycleCameraAngle,
                    onHudButtonScaleChange = vm::setHudButtonScale,
                    onHudOpacityChange = vm::setHudOpacity,
                    onHudJoystickScaleChange = vm::setHudJoystickScale,
                    onAudioVolumesChange = vm::setAudioVolumes,
                    onWeatherOverride = vm::setWeatherOverride,
                    onResetSave = vm::resetOpenWorldSave,
                    onDismiss = vm::closeOverlay
                )
                LastDawnOverlayTab.NONE -> Unit
            }

            if (!save.introSeen && overlay == LastDawnOverlayTab.NONE && dialogueNpc == null) {
                LastDawnIntroDialog(isAr = isAr, onStart = vm::markIntroSeen)
            }

            dialogueNpc?.let { npc ->
                LastDawnDialogueDialog(npc, isAr, vm::chooseDialogue, vm::dismissDialogue)
            }
        }
    }
}

@Composable
private fun MiniStat(icon: androidx.compose.ui.graphics.vector.ImageVector, value: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(11.dp))
        Text(value, color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun SurvivalChip(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, color: Color) {
    Surface(
        color = RefGlassDark.copy(alpha = 0.78f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.border(1.dp, color.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(12.dp))
            Text(label, color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
        }
    }
}
