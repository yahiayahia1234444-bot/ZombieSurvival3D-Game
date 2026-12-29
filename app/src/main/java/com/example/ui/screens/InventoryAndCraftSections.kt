package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.model.AppLanguage
import com.example.game.model.PlayerProfile
import com.example.game.model.UpgradeStat
import com.example.game.model.WeaponId
import com.example.ui.AssetIcons
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.EmeraldBio
import com.example.ui.theme.GemPurple
import com.example.ui.theme.HazardAmber
import com.example.ui.theme.ObsidianNight
import com.example.game.inventory.InventorySnapshot
import com.example.ui.theme.SignalCyan
import java.util.Locale

@Composable
internal fun BackpackCapacityCard(
    profile: PlayerProfile,
    inv: InventorySnapshot,
    lang: AppLanguage,
    ratio: Float
) {
    val wSlots = inv.weaponSlots
    val aSlots = inv.ammoSlots
    val cSlots = inv.consumableSlots
    val mSlots = inv.materialSlots
    val tSlots = inv.treasureSlots
    val used = inv.usedSlots
    val cap = inv.maxSlots.coerceAtLeast(1)
    val remaining = inv.remainingSlots
    val isOverCapacity = inv.isOverCapacity
    val denom = maxOf(used, cap, 1).toFloat()
    val weightUsed = String.format(Locale.US, "%.1f", inv.usedWeightKg)
    val weightMax = String.format(Locale.US, "%.0f", inv.maxWeightKg)
    val weightRatio = (inv.usedWeightKg / inv.maxWeightKg.coerceAtLeast(1f)).coerceIn(0f, 1f)

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().border(1.dp, if (isOverCapacity) AlertCrimson else SignalCyan.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Image(
                        painterResource(R.drawable.ic_item_backpack),
                        null,
                        modifier = Modifier.size(30.dp).clip(RoundedCornerShape(6.dp)),
                        contentScale = ContentScale.Fit
                    )
                    Column {
                        Text(inv.backpackTier.title(lang), style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.Bold)
                        Text(
                            bagTxt(
                                lang,
                                "المتبقي: $remaining خانة • الوزن: ${weightUsed}/${weightMax}kg",
                                "Free: $remaining slots • Weight: ${weightUsed}/${weightMax}kg",
                                "Libre : $remaining • Poids : ${weightUsed}/${weightMax}kg"
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (remaining == 0 || isOverCapacity) AlertCrimson else EmeraldBio
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        "$used / $cap",
                        style = MaterialTheme.typography.titleSmall,
                        color = if (inv.isOverSlots || ratio > 0.85f) AlertCrimson else EmeraldBio,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag("backpack_capacity_text")
                    )
                    Text(
                        "${weightUsed}/${weightMax} kg",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (inv.isOverWeight || weightRatio > 0.85f) AlertCrimson else HazardAmber,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.testTag("backpack_weight_text")
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(ObsidianNight)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .weight(weightRatio.coerceAtLeast(0.01f))
                        .background(if (inv.isOverWeight) AlertCrimson else if (weightRatio > 0.8f) HazardAmber else SignalCyan)
                )
                val emptyW = (1f - weightRatio).coerceAtLeast(0f)
                if (emptyW > 0f) Box(Modifier.fillMaxHeight().weight(emptyW))
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(ObsidianNight)
            ) {
                if (wSlots > 0) Box(Modifier.fillMaxHeight().weight(wSlots / denom).background(SignalCyan))
                if (aSlots > 0) Box(Modifier.fillMaxHeight().weight(aSlots / denom).background(HazardAmber))
                if (cSlots > 0) Box(Modifier.fillMaxHeight().weight(cSlots / denom).background(EmeraldBio))
                if (mSlots > 0) Box(Modifier.fillMaxHeight().weight(mSlots / denom).background(Color(0xFF60A5FA)))
                if (tSlots > 0) Box(Modifier.fillMaxHeight().weight(tSlots / denom).background(GemPurple))
                val empty = (cap - used).coerceAtLeast(0)
                if (empty > 0) Box(Modifier.fillMaxHeight().weight(empty / denom).background(ObsidianNight))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(bagTxt(lang, "أسلحة:$wSlots", "Wpn:$wSlots", "Arm:$wSlots"), style = MaterialTheme.typography.labelSmall, color = SignalCyan)
                Text(bagTxt(lang, "ذخيرة:$aSlots", "Ammo:$aSlots", "Mun:$aSlots"), style = MaterialTheme.typography.labelSmall, color = HazardAmber)
                Text(bagTxt(lang, "مؤن:$cSlots", "Use:$cSlots", "Soin:$cSlots"), style = MaterialTheme.typography.labelSmall, color = EmeraldBio)
                Text(bagTxt(lang, "مواد:$mSlots", "Mat:$mSlots", "Mat:$mSlots"), style = MaterialTheme.typography.labelSmall, color = Color(0xFF60A5FA))
                Text(bagTxt(lang, "كنز:$tSlots", "Rel:$tSlots", "Tr:$tSlots"), style = MaterialTheme.typography.labelSmall, color = GemPurple)
            }
            Text(
                bagTxt(
                    lang,
                    "النقود والجواهر: 0 خانات • 0 كجم (لا تستهلك سعة الحقيبة)",
                    "Cash & Gems: 0 slots • 0 kg (never fill backpack)",
                    "Argent & gemmes : 0 case • 0 kg"
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun CombatLoadoutCard(
    profile: PlayerProfile,
    lang: AppLanguage,
    slot1: WeaponId?,
    slot2: WeaponId?,
    hoveredSlot: Int,
    onSwapEquippedSlots: () -> Unit,
    onSwapWeaponSlot: () -> Unit,
    onSlot1Bounds: (Rect) -> Unit,
    onSlot2Bounds: (Rect) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().border(1.dp, SignalCyan.copy(alpha = 0.50f), RoundedCornerShape(14.dp))
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        bagTxt(lang, "سلاحا القتال (خانتان)", "Combat Loadout (2 Slots)", "Équipement (2 empl.)"),
                        style = MaterialTheme.typography.titleSmall,
                        color = SignalCyan,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        bagTxt(lang, "اضغط مطولاً واسحب أي سلاح أو استخدم خ1/خ2", "Long-press drag any weapon here or tap S1/S2", "Glissez une arme ici ou appuyez sur E1/E2"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = onSwapEquippedSlots,
                        enabled = slot1 != null && slot2 != null,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier.height(48.dp).testTag("swap_equipped_positions_button")
                    ) {
                        Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("1↔2", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = onSwapWeaponSlot,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier.height(48.dp).testTag("swap_weapon_slot_button")
                    ) {
                        Text(bagTxt(lang, "نشط", "Switch", "Actif"), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LoadoutSlotBox(
                    slotNumber = 1,
                    weapon = slot1,
                    active = profile.activeSlot == 1,
                    dropHighlight = hoveredSlot == 1,
                    profile = profile,
                    lang = lang,
                    modifier = Modifier.weight(1f).onGloballyPositioned { onSlot1Bounds(it.boundsInRoot()) }
                )
                LoadoutSlotBox(
                    slotNumber = 2,
                    weapon = slot2,
                    active = profile.activeSlot == 2,
                    dropHighlight = hoveredSlot == 2,
                    profile = profile,
                    lang = lang,
                    modifier = Modifier.weight(1f).onGloballyPositioned { onSlot2Bounds(it.boundsInRoot()) }
                )
            }
        }
    }
}

@Composable
internal fun WeaponBagRow(
    weapon: WeaponId,
    idx: Int,
    lastIdx: Int,
    profile: PlayerProfile,
    lang: AppLanguage,
    inSlot1: Boolean,
    inSlot2: Boolean,
    isDragging: Boolean,
    slot1Bounds: Rect?,
    slot2Bounds: Rect?,
    onDragStart: (Offset) -> Unit,
    onDragMove: (Offset) -> Unit,
    onDragEnd: (Int) -> Unit,
    onDragCancel: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onEquipSlot: (Int) -> Unit
) {
    val magSize = weapon.effectiveMagSize(profile.upgradeLevel(weapon, UpgradeStat.MAG_SIZE))
    val totalAmmo = profile.ammoFor(weapon)
    val magShown = minOf(magSize, totalAmmo)
    val resShown = (totalAmmo - magShown).coerceAtLeast(0)
    var itemOrigin by remember { mutableStateOf(Offset.Zero) }
    var lastRoot by remember { mutableStateOf(Offset.Zero) }

    Surface(
        color = if (isDragging) SignalCyan.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                when {
                    inSlot1 -> EmeraldBio
                    inSlot2 -> SignalCyan
                    else -> Color(weapon.rarity.colorHex).copy(alpha = 0.45f)
                },
                RoundedCornerShape(10.dp)
            )
            .onGloballyPositioned { itemOrigin = it.boundsInRoot().topLeft }
            .pointerInput(weapon, slot1Bounds, slot2Bounds) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { startLocal ->
                        lastRoot = itemOrigin + startLocal
                        onDragStart(lastRoot)
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        lastRoot = itemOrigin + change.position
                        onDragMove(lastRoot)
                    },
                    onDragEnd = {
                        val target = when {
                            slot1Bounds?.contains(lastRoot) == true -> 1
                            slot2Bounds?.contains(lastRoot) == true -> 2
                            else -> 0
                        }
                        onDragEnd(target)
                    },
                    onDragCancel = onDragCancel
                )
            }
            .testTag("bag_weapon_row_${weapon.name.lowercase()}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                Icons.Default.DragIndicator,
                contentDescription = bagTxt(lang, "اسحب للتجهيز", "Drag to equip", "Glisser"),
                tint = Color(weapon.rarity.colorHex),
                modifier = Modifier.size(18.dp)
            )
            Image(
                painterResource(AssetIcons.weapon(weapon)),
                weapon.title(lang),
                modifier = Modifier.size(width = 36.dp, height = 22.dp),
                contentScale = ContentScale.Fit
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(weapon.title(lang), color = Color.White, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${weapon.category.label(lang)} • $magShown/$resShown", color = Color(weapon.rarity.colorHex), style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
            IconButton(onClick = onMoveUp, enabled = idx > 0, modifier = Modifier.testTag("move_up_${weapon.name.lowercase()}")) {
                Icon(Icons.Default.ArrowUpward, contentDescription = bagTxt(lang, "لأعلى", "Move up", "Monter"), modifier = Modifier.size(18.dp), tint = if (idx > 0) Color.White else Color.DarkGray)
            }
            IconButton(onClick = onMoveDown, enabled = idx < lastIdx, modifier = Modifier.testTag("move_down_${weapon.name.lowercase()}")) {
                Icon(Icons.Default.ArrowDownward, contentDescription = bagTxt(lang, "لأسفل", "Move down", "Descendre"), modifier = Modifier.size(18.dp), tint = if (idx < lastIdx) Color.White else Color.DarkGray)
            }
            Button(
                onClick = { onEquipSlot(1) },
                colors = ButtonDefaults.buttonColors(containerColor = if (inSlot1) EmeraldBio else ObsidianNight, contentColor = if (inSlot1) ObsidianNight else Color.White),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                modifier = Modifier.height(48.dp).testTag("equip_${weapon.name.lowercase()}_slot1")
            ) { Text(bagTxt(lang, "خ1", "S1", "E1"), style = MaterialTheme.typography.labelSmall) }
            Button(
                onClick = { onEquipSlot(2) },
                colors = ButtonDefaults.buttonColors(containerColor = if (inSlot2) SignalCyan else ObsidianNight, contentColor = if (inSlot2) ObsidianNight else Color.White),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                modifier = Modifier.height(48.dp).testTag("equip_${weapon.name.lowercase()}_slot2")
            ) { Text(bagTxt(lang, "خ2", "S2", "E2"), style = MaterialTheme.typography.labelSmall) }
        }
    }
}

@Composable
internal fun SupplyItemCard(
    title: String,
    subtitle: String,
    count: Int,
    accent: Color,
    iconRes: Int?,
    fallbackIcon: ImageVector? = null,
    tagPrefix: String,
    lang: AppLanguage,
    showUse: Boolean,
    onUse: () -> Unit,
    onSplit: () -> Unit,
    onDrop: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(color = accent.copy(alpha = 0.16f), shape = RoundedCornerShape(10.dp), modifier = Modifier.size(46.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        if (iconRes != null) {
                            Image(painterResource(iconRes), title, modifier = Modifier.size(30.dp), contentScale = ContentScale.Fit)
                        } else if (fallbackIcon != null) {
                            Icon(fallbackIcon, title, tint = accent, modifier = Modifier.size(26.dp))
                        }
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, color = Color.White, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                }
                Surface(color = accent.copy(alpha = 0.2f), shape = RoundedCornerShape(8.dp)) {
                    Text("x$count", modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), color = accent, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (showUse) {
                    Button(
                        onClick = onUse,
                        enabled = count > 0,
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = ObsidianNight),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("use_$tagPrefix")
                    ) {
                        Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(3.dp))
                        Text(bagTxt(lang, "استخدام", "Use", "Utiliser"), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                }
                OutlinedButton(
                    onClick = onSplit,
                    enabled = count >= 2,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("split_$tagPrefix")
                ) {
                    Icon(Icons.Default.CallSplit, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(3.dp))
                    Text(bagTxt(lang, "تقسيم", "Split", "Diviser"), style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(
                    onClick = onDrop,
                    enabled = count > 0,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("discard_$tagPrefix")
                ) {
                    Icon(Icons.Default.DeleteOutline, null, modifier = Modifier.size(16.dp), tint = if (count > 0) AlertCrimson else Color.Gray)
                    Spacer(Modifier.width(3.dp))
                    Text(bagTxt(lang, "إسقاط", "Drop", "Jeter"), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
internal fun LoadoutSlotBox(
    slotNumber: Int,
    weapon: WeaponId?,
    active: Boolean,
    dropHighlight: Boolean,
    profile: PlayerProfile,
    lang: AppLanguage,
    modifier: Modifier = Modifier
) {
    val borderColor = when {
        dropHighlight -> HazardAmber
        active -> EmeraldBio
        else -> MaterialTheme.colorScheme.outline
    }
    Surface(
        color = when {
            dropHighlight -> HazardAmber.copy(alpha = 0.24f)
            active -> EmeraldBio.copy(alpha = 0.16f)
            else -> ObsidianNight.copy(alpha = 0.65f)
        },
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
            .border(width = if (active || dropHighlight) 2.dp else 1.dp, color = borderColor, shape = RoundedCornerShape(10.dp))
            .testTag("loadout_slot_$slotNumber")
    ) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                bagTxt(lang, "الخانة $slotNumber" + (if (active) " (نشط)" else ""), "Slot $slotNumber" + (if (active) " (Active)" else ""), "Empl. $slotNumber" + (if (active) " (Actif)" else "")),
                style = MaterialTheme.typography.labelSmall,
                color = if (dropHighlight) HazardAmber else if (active) EmeraldBio else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            if (weapon != null) {
                val magMax = weapon.effectiveMagSize(profile.upgradeLevel(weapon, UpgradeStat.MAG_SIZE))
                val total = profile.ammoFor(weapon)
                val magNow = minOf(magMax, total)
                val resNow = (total - magNow).coerceAtLeast(0)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Image(painterResource(AssetIcons.weapon(weapon)), weapon.title(lang), modifier = Modifier.size(width = 34.dp, height = 20.dp), contentScale = ContentScale.Fit)
                    Column {
                        Text(weapon.title(lang), style = MaterialTheme.typography.bodySmall, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("$magNow / $resNow", style = MaterialTheme.typography.labelSmall, color = HazardAmber, maxLines = 1)
                    }
                }
            } else {
                Text(bagTxt(lang, "فارغة", "Empty", "Vide"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

@Composable
internal fun StatChip(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Card(
        colors = CardDefaults.cardColors(containerColor = ObsidianNight.copy(alpha = 0.65f)),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier.border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
    ) {
        Column(modifier = Modifier.padding(6.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleSmall, color = color, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}
