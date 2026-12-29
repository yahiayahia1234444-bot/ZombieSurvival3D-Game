package com.example.lastdawn.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.model.WeaponId
import com.example.lastdawn.engine.LastDawnHudSnapshot
import com.example.lastdawn.model.LastDawnStoryCatalog
import com.example.lastdawn.model.LastDawnWorldCatalog
import com.example.ui.AssetIcons
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

val RefGlassDark = Color(0xFF0E1418)
val RefCyan = Color(0xFF2CE6FF)
val RefEmerald = Color(0xFF19E67E)
val RefAmber = Color(0xFFFFC133)
val RefCrimson = Color(0xFFFF333D)

/** Reference-matched circular D-Pad Joystick with 4 cyan directional arrows and glowing cyan thumbstick knob. */
@Composable
fun RefJoystick(
    scale: Float,
    opacity: Float,
    modifier: Modifier = Modifier,
    onMove: (Float, Float) -> Unit
) {
    var knob by remember { mutableStateOf(Offset.Zero) }
    val outerDp = (122f * scale.coerceIn(0.75f, 1.35f)).dp
    val maxR = with(LocalDensity.current) { (outerDp * 0.34f).toPx() }
    Box(
        modifier = modifier
            .alpha(opacity.coerceIn(0.45f, 1.0f))
            .size(outerDp)
            .clip(CircleShape)
            .background(RefGlassDark.copy(alpha = 0.56f))
            .border(1.8.dp, Color.White.copy(alpha = 0.72f), CircleShape)
            .pointerInput(maxR) {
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
            }
            .testTag("ld_joystick"),
        contentAlignment = Alignment.Center
    ) {
        // 4 cyan directional chevron triangles (Up, Down, Left, Right)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val off = size.minDimension * 0.38f
            val tri = size.minDimension * 0.06f

            fun arrow(px: Float, py: Float, dx: Float, dy: Float) {
                val p = Path().apply {
                    moveTo(px + dx * tri, py + dy * tri)
                    lineTo(px - dy * tri * 0.9f - dx * tri * 0.6f, py + dx * tri * 0.9f - dy * tri * 0.6f)
                    lineTo(px + dy * tri * 0.9f - dx * tri * 0.6f, py - dx * tri * 0.9f - dy * tri * 0.6f)
                    close()
                }
                drawPath(p, color = RefCyan.copy(alpha = 0.95f))
            }
            arrow(cx, cy - off, 0f, -1f)
            arrow(cx, cy + off, 0f, 1f)
            arrow(cx - off, cy, -1f, 0f)
            arrow(cx + off, cy, 1f, 0f)

            drawCircle(
                color = Color.White.copy(alpha = 0.16f),
                radius = size.minDimension * 0.25f,
                center = Offset(cx, cy),
                style = Stroke(width = 1.5f)
            )
        }
        // Glowing cyan thumbstick knob with bright white core
        Box(
            modifier = Modifier
                .offset { IntOffset(knob.x.roundToInt(), knob.y.roundToInt()) }
                .size(outerDp * 0.38f)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(Color.White, RefCyan, Color(0xFF008FB3))
                    )
                )
                .border(1.5.dp, Color.White.copy(alpha = 0.92f), CircleShape)
        )
    }
}

/** Reference circular glass action button with ring border, optional badge count, and >= 48dp touch target. */
@Composable
fun RefCircleActionButton(
    icon: ImageVector,
    contentDescription: String,
    ringColor: Color,
    tint: Color = Color.White,
    badgeCount: Int? = null,
    active: Boolean = false,
    sizeDp: Dp = 54.dp,
    scale: Float = 1.0f,
    opacity: Float = 0.90f,
    tag: String,
    onClick: () -> Unit
) {
    val visualSize = (sizeDp.value * scale.coerceIn(0.75f, 1.35f)).dp.coerceAtLeast(48.dp)
    Box(
        modifier = Modifier
            .alpha(opacity.coerceIn(0.45f, 1.0f))
            .minimumInteractiveComponentSize()
            .size(visualSize + 4.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = if (active) ringColor.copy(alpha = 0.38f) else RefGlassDark.copy(alpha = 0.68f),
            shape = CircleShape,
            onClick = onClick,
            modifier = Modifier
                .size(visualSize)
                .border(if (active) 2.4.dp else 1.8.dp, if (active) ringColor else ringColor.copy(alpha = 0.85f), CircleShape)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = tint,
                    modifier = Modifier.size((visualSize.value * 0.50f).dp)
                )
            }
        }
        if (badgeCount != null && badgeCount > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(RefGlassDark.copy(alpha = 0.92f))
                    .border(1.dp, Color.White.copy(alpha = 0.8f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (badgeCount > 99) "99" else "$badgeCount",
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/** Iconic large circular RED FIRE button with white outer ring, crosshair reticle, and Free Fire drag-to-aim! */
@Composable
fun RefFireButton(
    scale: Float,
    opacity: Float,
    onFireState: (Boolean) -> Unit,
    onTapFire: () -> Unit,
    onDragLook: (Float, Float) -> Unit = { _, _ -> }
) {
    val sizeDp = (88f * scale.coerceIn(0.75f, 1.35f)).dp.coerceAtLeast(66.dp)
    Box(
        modifier = Modifier
            .alpha(opacity.coerceIn(0.55f, 1.0f))
            .size(sizeDp)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    listOf(Color(0xFFFF5252), RefCrimson, Color(0xFFB71C1C))
                )
            )
            .border(3.dp, Color.White.copy(alpha = 0.92f), CircleShape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val pid = down.id
                    var lastPos = down.position
                    onTapFire()
                    onFireState(true)
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == pid } ?: break
                            if (!change.pressed) break
                            val delta = change.position - lastPos
                            lastPos = change.position
                            if (delta.x != 0f || delta.y != 0f) {
                                onDragLook(delta.x, delta.y)
                            }
                            change.consume()
                        }
                    } finally {
                        onFireState(false)
                    }
                }
            }
            .testTag("ld_fire_btn"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(sizeDp * 0.56f)) {
            val c = Offset(size.width * 0.5f, size.height * 0.5f)
            val r = size.minDimension * 0.34f
            drawCircle(Color.White, r, c, style = Stroke(width = 4.2f))
            drawCircle(Color.White, r * 0.25f, c)
            val ext = size.minDimension * 0.5f
            drawLine(Color.White, Offset(c.x - ext, c.y), Offset(c.x - r * 0.55f, c.y), strokeWidth = 4.2f, cap = StrokeCap.Round)
            drawLine(Color.White, Offset(c.x + r * 0.55f, c.y), Offset(c.x + ext, c.y), strokeWidth = 4.2f, cap = StrokeCap.Round)
            drawLine(Color.White, Offset(c.x, c.y - ext), Offset(c.x, c.y - r * 0.55f), strokeWidth = 4.2f, cap = StrokeCap.Round)
            drawLine(Color.White, Offset(c.x, c.y + r * 0.55f), Offset(c.x, c.y + ext), strokeWidth = 4.2f, cap = StrokeCap.Round)
        }
    }
}

/** Dual weapon slots (1 primary, 2 secondary) + HP bar + current weapon ammo & slim stamina bar. */
@Composable
fun RefWeaponSlotsBar(
    hud: LastDawnHudSnapshot,
    isAr: Boolean,
    opacity: Float,
    onSelectSlot1: () -> Unit,
    onSelectSlot2: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.alpha(opacity.coerceIn(0.55f, 1.0f)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WeaponSlotCard(
                slotNumber = "1",
                weaponId = hud.equippedClassicWeapon,
                ammoText = "${hud.ammoInMag}/${hud.ammoReserve}",
                active = hud.activeWeaponSlot == 1,
                tag = "ld_slot_1",
                onClick = onSelectSlot1
            )
            WeaponSlotCard(
                slotNumber = "2",
                weaponId = hud.secondaryClassicWeapon,
                ammoText = "${hud.secondaryAmmoInMag}/${hud.secondaryAmmoReserve}",
                active = hud.activeWeaponSlot == 2,
                tag = "ld_slot_2",
                onClick = onSelectSlot2
            )
        }
        // Bottom HP + Ammo/Name + Slim Stamina bar
        Surface(
            color = RefGlassDark.copy(alpha = 0.80f),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp, vertical = 5.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(modifier = Modifier.width(142.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("HP", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text("${hud.hp.toInt()}/${hud.maxHp.toInt()}", color = RefEmerald, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    LinearProgressIndicator(
                        progress = { (hud.hp / hud.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f) },
                        color = if (hud.hp < hud.maxHp * 0.3f) RefCrimson else RefEmerald,
                        trackColor = Color(0xFF1F2B28),
                        modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp))
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    LinearProgressIndicator(
                        progress = { (hud.stamina / 100f).coerceIn(0f, 1f) },
                        color = RefCyan,
                        trackColor = Color(0xFF1A252C),
                        modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp))
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("${hud.ammoInMag} / ${hud.ammoReserve}", color = RefCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text(
                        text = if (isAr) hud.equippedWeaponNameAr else hud.equippedWeaponNameEn,
                        color = Color.LightGray,
                        fontSize = 9.sp,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun WeaponSlotCard(
    slotNumber: String,
    weaponId: WeaponId,
    ammoText: String,
    active: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        color = if (active) Color(0xFF1A242B).copy(alpha = 0.88f) else RefGlassDark.copy(alpha = 0.72f),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .size(width = 96.dp, height = 48.dp)
            .border(
                width = if (active) 2.dp else 1.dp,
                color = if (active) RefAmber else Color.White.copy(alpha = 0.40f),
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Box(modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 3.dp)) {
            Text(slotNumber, color = if (active) RefAmber else Color.LightGray, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.TopStart))
            Image(
                painter = painterResource(AssetIcons.weapon(weaponId)),
                contentDescription = weaponId.nameEn,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(width = 62.dp, height = 26.dp)
                    .alpha(if (active) 1f else 0.76f)
            )
            Text(ammoText, color = if (active) RefCyan else Color.White.copy(alpha = 0.85f), fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.BottomEnd))
        }
    }
}

/** Reference circular radar minimap with glowing emerald border, N marker, roads, cyan player arrow & red zombie dots. */
@Composable
fun RefCircularMinimap(
    playerX: Float,
    playerZ: Float,
    playerYaw: Float,
    zombies: List<Pair<Float, Float>>,
    vehicles: List<Pair<Float, Float>>,
    activeEvent: Pair<Float, Float>?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(96.dp)
            .testTag("ld_minimap"),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = Color(0xFF0A1412).copy(alpha = 0.86f),
            shape = CircleShape,
            onClick = onClick,
            modifier = Modifier
                .size(92.dp)
                .border(2.2.dp, RefEmerald, CircleShape)
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
                val range = 145f
                val cx = size.width * 0.5f
                val cy = size.height * 0.5f
                val radMax = size.minDimension * 0.48f
                fun mapPt(wx: Float, wz: Float): Offset {
                    val dx = ((wx - playerX) / range) * radMax
                    val dy = ((wz - playerZ) / range) * radMax
                    val d = hypot(dx, dy)
                    return if (d > radMax - 4f) Offset(cx + dx / d * (radMax - 4f), cy + dy / d * (radMax - 4f)) else Offset(cx + dx, cy + dy)
                }
                // Subtle radar grid rings
                drawCircle(RefEmerald.copy(alpha = 0.16f), radMax * 0.66f, Offset(cx, cy), style = Stroke(1f))
                drawCircle(RefEmerald.copy(alpha = 0.16f), radMax * 0.33f, Offset(cx, cy), style = Stroke(1f))
                // Water bodies
                LastDawnWorldCatalog.waterBodies.forEach { wb ->
                    val p = mapPt(wb.centerX, wb.centerZ)
                    if (hypot(p.x - cx, p.y - cy) < radMax) {
                        drawCircle(Color(0xFF1A6A8C).copy(alpha = 0.55f), 11f, p)
                    }
                }
                // Roads
                LastDawnWorldCatalog.roads.forEach { rd ->
                    val a = mapPt(rd.x1, rd.z1)
                    val b = mapPt(rd.x2, rd.z2)
                    drawLine(Color(0xFF6B7B7E), a, b, strokeWidth = 2.6f)
                }
                // Nearby buildings
                LastDawnWorldCatalog.buildings.forEach { b ->
                    if (hypot(b.worldX - playerX, b.worldZ - playerZ) < range) {
                        val p = mapPt(b.worldX, b.worldZ)
                        drawRect(Color(0xFF9FB2B6).copy(alpha = 0.65f), Offset(p.x - 2.5f, p.y - 2.5f), Size(5f, 5f))
                    }
                }
                // Vehicles
                vehicles.forEach { (vx, vz) ->
                    if (hypot(vx - playerX, vz - playerZ) < range) {
                        drawCircle(RefAmber, 2.5f, mapPt(vx, vz))
                    }
                }
                // Zombies (bright crimson radar blips)
                zombies.forEach { (zx, zz) ->
                    if (hypot(zx - playerX, zz - playerZ) < range) {
                        drawCircle(RefCrimson, 3.0f, mapPt(zx, zz))
                    }
                }
                // Active event
                activeEvent?.let { (ex, ez) ->
                    drawCircle(RefAmber, 4.2f, mapPt(ex, ez))
                }
                // Player cyan directional arrow triangle
                val yawR = Math.toRadians(playerYaw.toDouble()).toFloat()
                val tip = Offset(cx + sin(yawR) * 10f, cy - cos(yawR) * 10f)
                val left = Offset(cx - cos(yawR) * 6f - sin(yawR) * 5f, cy - sin(yawR) * 6f + cos(yawR) * 5f)
                val right = Offset(cx + cos(yawR) * 6f - sin(yawR) * 5f, cy + sin(yawR) * 6f + cos(yawR) * 5f)
                val tri = Path().apply { moveTo(tip.x, tip.y); lineTo(left.x, left.y); lineTo(right.x, right.y); close() }
                drawPath(tri, color = RefCyan)
            }
        }
        // North badge at top rim
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .background(RefGlassDark.copy(alpha = 0.85f), RoundedCornerShape(4.dp))
                .padding(horizontal = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text("N", color = RefAmber, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}

/** Dynamic center crosshair reticle matching classic TacticalCrosshair (tightens on ADS, amber on flash, dark outline for sunset clarity). */
@Composable
fun RefCrosshairReticle(
    isAiming: Boolean,
    flash: Boolean,
    modifier: Modifier = Modifier
) {
    val gap = if (isAiming) 5f else if (flash) 14f else 9f
    val len = if (isAiming) 9f else 7.5f
    val col = if (flash) RefAmber else if (isAiming) RefCyan else Color.White.copy(alpha = 0.92f)
    val shadow = Color.Black.copy(alpha = 0.62f)
    Canvas(modifier = modifier.size(40.dp)) {
        val c = Offset(size.width * 0.5f, size.height * 0.5f)
        drawCircle(shadow, 3.0f, c)
        drawLine(shadow, Offset(c.x - gap - len, c.y), Offset(c.x - gap, c.y), strokeWidth = 3.8f, cap = StrokeCap.Round)
        drawLine(shadow, Offset(c.x + gap, c.y), Offset(c.x + gap + len, c.y), strokeWidth = 3.8f, cap = StrokeCap.Round)
        drawLine(shadow, Offset(c.x, c.y - gap - len), Offset(c.x, c.y - gap), strokeWidth = 3.8f, cap = StrokeCap.Round)
        drawLine(shadow, Offset(c.x, c.y + gap), Offset(c.x, c.y + gap + len), strokeWidth = 3.8f, cap = StrokeCap.Round)
        drawCircle(col, 1.9f, c)
        drawLine(col, Offset(c.x - gap - len, c.y), Offset(c.x - gap, c.y), strokeWidth = 2.0f, cap = StrokeCap.Round)
        drawLine(col, Offset(c.x + gap, c.y), Offset(c.x + gap + len, c.y), strokeWidth = 2.0f, cap = StrokeCap.Round)
        drawLine(col, Offset(c.x, c.y - gap - len), Offset(c.x, c.y - gap), strokeWidth = 2.0f, cap = StrokeCap.Round)
        drawLine(col, Offset(c.x, c.y + gap), Offset(c.x, c.y + gap + len), strokeWidth = 2.0f, cap = StrokeCap.Round)
    }
}

/** Auto-switching Vehicle HUD controls (strict LTR layout). */
@Composable
fun RefVehicleHud(
    hud: LastDawnHudSnapshot,
    isAr: Boolean,
    onSteer: (Float) -> Unit,
    onThrottle: (Float) -> Unit,
    onBrake: (Boolean) -> Unit,
    onToggleLights: () -> Unit,
    onToggleEngine: () -> Unit,
    onCycleCamera: () -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize().padding(18.dp)) {
        // Bottom-Left: Steering Pedals
        Row(
            modifier = Modifier.align(Alignment.BottomStart),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TouchPedal("◀", RefGlassDark.copy(alpha = 0.78f), "ld_steer_left") { onSteer(if (it) -1f else 0f) }
            TouchPedal("▶", RefGlassDark.copy(alpha = 0.78f), "ld_steer_right") { onSteer(if (it) 1f else 0f) }
        }
        // Bottom-Right: Dashboard + Pedals
        Surface(
            color = RefGlassDark.copy(alpha = 0.84f),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .border(1.4.dp, RefCyan.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.DirectionsCar, contentDescription = null, tint = RefCyan, modifier = Modifier.size(18.dp))
                    Text(
                        "${hud.mountedVehicleSpeedKmh} km/h • ${hud.mountedVehicleFuel.toInt()}/${hud.mountedVehicleMaxFuel.toInt()}L",
                        color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TouchPedal(if (isAr) "فرامل" else "BRK", RefCrimson.copy(alpha = 0.86f), "ld_pedal_brake", onBrake)
                    TouchPedal(if (isAr) "بنزين" else "GAS", RefEmerald.copy(alpha = 0.88f), "ld_pedal_gas") { onThrottle(if (it) 1f else 0f) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RefCircleActionButton(Icons.Default.Lightbulb, "Lights", RefAmber, tint = if (hud.headlightsOn) RefAmber else Color.White, active = hud.headlightsOn, sizeDp = 48.dp, tag = "ld_veh_lights", onClick = onToggleLights)
                    RefCircleActionButton(Icons.Default.CameraAlt, "Camera", RefCyan, sizeDp = 48.dp, tag = "ld_veh_cam", onClick = onCycleCamera)
                    RefCircleActionButton(Icons.Default.PowerSettingsNew, "Engine", RefEmerald, active = hud.mountedVehicleEngineOn, sizeDp = 48.dp, tag = "ld_veh_engine", onClick = onToggleEngine)
                    Button(
                        onClick = onExit,
                        colors = ButtonDefaults.buttonColors(containerColor = RefCrimson),
                        modifier = Modifier.height(48.dp).testTag("ld_veh_exit")
                    ) { Text(if (isAr) "نزول" else "EXIT", fontWeight = FontWeight.Bold, fontSize = 11.sp) }
                }
            }
        }
    }
}

@Composable
private fun TouchPedal(
    label: String,
    color: Color,
    tag: String,
    onPressedChange: (Boolean) -> Unit
) {
    Surface(
        color = color,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .size(width = 72.dp, height = 56.dp)
            .border(1.5.dp, Color.White.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        onPressedChange(true)
                        tryAwaitRelease()
                        onPressedChange(false)
                    }
                )
            }
            .testTag(tag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
    }
}
