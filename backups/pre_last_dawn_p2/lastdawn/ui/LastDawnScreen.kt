package com.example.lastdawn.ui

import android.app.Application
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.game.model.GraphicsTier
import com.example.lastdawn.engine.InteractPromptKind
import com.example.lastdawn.engine.LastDawnGameSurface
import com.example.lastdawn.viewmodel.LastDawnOverlayTab
import com.example.lastdawn.viewmodel.LastDawnViewModel
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.BunkerOutline
import com.example.ui.theme.EmeraldBio
import com.example.ui.theme.HazardAmber
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.SignalCyan
import kotlin.math.hypot
import kotlin.math.roundToInt

@Composable
fun LastDawnScreen(
    userId: String,
    isAr: Boolean,
    initialGraphicsTier: GraphicsTier,
    initialDayNight: Boolean,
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

    vm.simulation.isArabic = isAr

    BackHandler {
        when {
            dialogueNpc != null -> vm.dismissDialogue()
            overlay != LastDawnOverlayTab.NONE -> vm.closeOverlay()
            else -> { vm.saveNow(); onExitToMainMenu() }
        }
    }

    DisposableEffect(Unit) {
        onDispose { vm.saveNow() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianNight)
            .displayCutoutPadding()
    ) {
        // Live 3D OpenGL ES Open World Viewport
        LastDawnGameSurface(
            simulation = vm.simulation,
            graphicsTier = tier,
            dayNightEnabled = dayNight,
            onHudSnapshot = vm::onHudSnapshot,
            modifier = Modifier.fillMaxSize()
        )

        // Top Bar: Region, Time/Weather, Boss bar, Quick Menu buttons & Save+Exit
        Column(modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(color = ObsidianNight.copy(alpha = 0.78f), shape = RoundedCornerShape(12.dp), modifier = Modifier.border(1.dp, BunkerOutline, RoundedCornerShape(12.dp))) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                        Text(
                            text = if (hud.insideBuildingId != null) {
                                "${if (isAr) hud.insideBuildingNameAr else hud.insideBuildingNameEn} • F${hud.currentFloor + 1}"
                            } else {
                                if (isAr) hud.regionNameAr else hud.regionNameEn
                            },
                            color = HazardAmber, fontWeight = FontWeight.Bold, fontSize = 12.sp
                        )
                        Text(
                            text = "Day ${hud.dayNumber} • ${"%02d:00".format(hud.timeOfDayHours.toInt())} • ${if (isAr) hud.weather.labelAr else hud.weather.labelEn} • S:${hud.sectorLabel}",
                            color = SignalCyan, fontSize = 10.sp
                        )
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                // Compact icon menu bar (48dp touch targets!)
                Surface(color = ObsidianNight.copy(alpha = 0.78f), shape = RoundedCornerShape(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { vm.openTab(LastDawnOverlayTab.MAP) }, modifier = Modifier.testTag("ld_btn_map")) {
                            Icon(Icons.Default.Map, contentDescription = "Map", tint = SignalCyan)
                        }
                        IconButton(onClick = { vm.openTab(LastDawnOverlayTab.QUESTS) }, modifier = Modifier.testTag("ld_btn_quests")) {
                            Icon(Icons.Default.MenuBook, contentDescription = "Quests", tint = HazardAmber)
                        }
                        IconButton(onClick = { vm.openTab(LastDawnOverlayTab.BAG_CRAFT) }, modifier = Modifier.testTag("ld_btn_bag")) {
                            Icon(Icons.Default.Backpack, contentDescription = "Bag & Craft", tint = EmeraldBio)
                        }
                        IconButton(onClick = { vm.openTab(LastDawnOverlayTab.BASE_WORLD) }, modifier = Modifier.testTag("ld_btn_base")) {
                            Icon(Icons.Default.Home, contentDescription = "Settlement", tint = Color.White)
                        }
                        IconButton(onClick = { vm.openTab(LastDawnOverlayTab.SOCIAL_VEHICLES) }, modifier = Modifier.testTag("ld_btn_social")) {
                            Icon(Icons.Default.Groups, contentDescription = "Factions & Vehicles", tint = Color.White)
                        }
                        IconButton(onClick = { vm.openTab(LastDawnOverlayTab.SETTINGS) }, modifier = Modifier.testTag("ld_btn_settings")) {
                            Icon(Icons.Default.Settings, contentDescription = "Settings", tint = Color.LightGray)
                        }
                        IconButton(
                            onClick = { vm.saveNow(); onExitToMainMenu() },
                            modifier = Modifier.testTag("ld_btn_exit")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Save and Exit", tint = AlertCrimson)
                        }
                    }
                }
            }

            // Vitals strip (HP, Stamina, Hunger, Thirst) + Active Quest tracker
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Surface(color = ObsidianNight.copy(alpha = 0.72f), shape = RoundedCornerShape(10.dp)) {
                    Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        VitalPill("HP", hud.hp / hud.maxHp.coerceAtLeast(1f), AlertCrimson)
                        VitalPill("ST", hud.stamina / 100f, SignalCyan)
                        VitalPill(if (isAr) "طعام" else "FD", hud.hunger / 100f, HazardAmber)
                        VitalPill(if (isAr) "ماء" else "WT", hud.thirst / 100f, EmeraldBio)
                    }
                }
                if (hud.activeQuestTitleEn.isNotBlank()) {
                    Surface(color = ObsidianNight.copy(alpha = 0.72f), shape = RoundedCornerShape(10.dp)) {
                        Text(
                            text = "🎯 ${if (isAr) hud.activeQuestTitleAr else hud.activeQuestTitleEn} ${hud.activeQuestProgress}",
                            color = Color.White, fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Nearby Boss Bar
            if (hud.nearbyBossNameEn != null) {
                Surface(color = ObsidianNight.copy(alpha = 0.85f), shape = RoundedCornerShape(10.dp), modifier = Modifier.align(Alignment.CenterHorizontally).fillMaxWidth(0.5f)) {
                    Column(modifier = Modifier.padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (isAr) hud.nearbyBossNameAr.orEmpty() else hud.nearbyBossNameEn.orEmpty(), color = AlertCrimson, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        LinearProgressIndicator(
                            progress = { (hud.nearbyBossHp.toFloat() / hud.nearbyBossMaxHp.coerceAtLeast(1)).coerceIn(0f, 1f) },
                            color = AlertCrimson, modifier = Modifier.fillMaxWidth().height(6.dp)
                        )
                    }
                }
            }

            // Toast banner
            val toast = if (isAr) hud.toastAr else hud.toastEn
            if (!toast.isNullOrBlank()) {
                Surface(color = ObsidianNight.copy(alpha = 0.88f), shape = RoundedCornerShape(10.dp), modifier = Modifier.align(Alignment.CenterHorizontally).border(1.dp, EmeraldBio, RoundedCornerShape(10.dp))) {
                    Text(toast, color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                }
            }
        }

        // Bottom Left: Virtual Joystick
        VirtualJoystick(
            modifier = Modifier.align(Alignment.BottomStart).padding(18.dp),
            onMove = { x, y ->
                vm.simulation.moveX = x
                vm.simulation.moveY = y
            }
        )

        // Bottom Center: Context Interact Button (Enter Building / Door / Stairs / Loot / NPC / Vehicle / Secret / Event)
        val prompt = hud.interactPrompt
        if (prompt.kind != InteractPromptKind.NONE) {
            val isLocked = prompt.lockedReasonEn != null
            Button(
                onClick = { vm.interact() },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isLocked) HazardAmber else EmeraldBio,
                    contentColor = ObsidianNight
                ),
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 26.dp).testTag("ld_interact_btn")
            ) {
                Text(
                    text = if (isLocked) (if (isAr) prompt.lockedReasonAr else prompt.lockedReasonEn).orEmpty()
                    else (if (isAr) prompt.labelAr else prompt.labelEn),
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Bottom Right: Combat or Vehicle Controls
        if (hud.mountedVehicleId != null) {
            Surface(
                color = ObsidianNight.copy(alpha = 0.82f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp).border(1.dp, SignalCyan, RoundedCornerShape(14.dp))
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.DirectionsCar, contentDescription = null, tint = SignalCyan)
                        Text("${hud.mountedVehicleSpeedKmh} km/h • Fuel ${hud.mountedVehicleFuel.toInt()}/${hud.mountedVehicleMaxFuel.toInt()}", color = Color.White, fontSize = 11.sp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(onClick = vm::toggleEngine, colors = ButtonDefaults.buttonColors(containerColor = if (hud.mountedVehicleEngineOn) HazardAmber else EmeraldBio, contentColor = ObsidianNight)) {
                            Text(if (hud.mountedVehicleEngineOn) (if (isAr) "إيقاف" else "Stop") else (if (isAr) "تشغيل" else "Start"))
                        }
                        Button(onClick = vm::dismountVehicle, colors = ButtonDefaults.buttonColors(containerColor = AlertCrimson)) {
                            Text(if (isAr) "نزول" else "Exit")
                        }
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.End
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(color = ObsidianNight.copy(alpha = 0.78f), shape = RoundedCornerShape(10.dp)) {
                        Text("${hud.ammoInMag}/${hud.ammoReserve}", color = HazardAmber, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp))
                    }
                    Button(onClick = vm::reload, colors = ButtonDefaults.buttonColors(containerColor = SignalCyan, contentColor = ObsidianNight)) {
                        Text(if (isAr) "تلقيم" else "Reload")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = vm::toggleCrouch,
                        colors = ButtonDefaults.buttonColors(containerColor = if (hud.isCrouching) HazardAmber else Color(0xFF2B3A3D))
                    ) { Text(if (isAr) "تخفٍ" else "Crouch") }
                    Button(
                        onClick = vm::toggleSprint,
                        colors = ButtonDefaults.buttonColors(containerColor = if (hud.isSprinting) EmeraldBio else Color(0xFF2B3A3D))
                    ) { Text(if (isAr) "ركض" else "Run") }
                    Button(
                        onClick = { vm.simulation.tryFireWeapon() },
                        colors = ButtonDefaults.buttonColors(containerColor = AlertCrimson),
                        shape = CircleShape,
                        modifier = Modifier.size(66.dp).testTag("ld_fire_btn")
                    ) { Text(if (isAr) "نار" else "FIRE", fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                }
            }
        }

        // Modal Overlays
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
                tier, dayNight, isAr, vm::setGraphicsTier, vm::setDayNight, vm::setWeatherOverride, vm::resetOpenWorldSave, vm::closeOverlay
            )
            LastDawnOverlayTab.NONE -> Unit
        }

        dialogueNpc?.let { npc ->
            LastDawnDialogueDialog(npc, isAr, vm::chooseDialogue, vm::dismissDialogue)
        }
    }
}

@Composable
private fun VitalPill(label: String, ratio: Float, color: Color) {
    Column(modifier = Modifier.width(56.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = Color.White, fontSize = 9.sp)
        LinearProgressIndicator(
            progress = { ratio.coerceIn(0f, 1f) },
            color = color,
            trackColor = Color(0xFF1F2A2A),
            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(4.dp))
        )
    }
}

@Composable
private fun VirtualJoystick(
    modifier: Modifier = Modifier,
    onMove: (Float, Float) -> Unit
) {
    var knob by remember { mutableStateOf(Offset.Zero) }
    val maxR = 110f
    Box(
        modifier = modifier
            .size(112.dp)
            .clip(CircleShape)
            .background(ObsidianNight.copy(alpha = 0.55f))
            .border(1.5.dp, Color.White.copy(alpha = 0.35f), CircleShape)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = { knob = Offset.Zero; onMove(0f, 0f) },
                    onDragCancel = { knob = Offset.Zero; onMove(0f, 0f) },
                    onDrag = { change, drag ->
                        change.consume()
                        val cand = knob + drag
                        val dist = hypot(cand.x, cand.y)
                        knob = if (dist > maxR) Offset(cand.x / dist * maxR, cand.y / dist * maxR) else cand
                        onMove((knob.x / maxR).coerceIn(-1f, 1f), (-knob.y / maxR).coerceIn(-1f, 1f))
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(knob.x.roundToInt(), knob.y.roundToInt()) }
                .size(44.dp)
                .clip(CircleShape)
                .background(EmeraldBio.copy(alpha = 0.78f))
                .border(1.5.dp, Color.White, CircleShape)
        )
    }
}
