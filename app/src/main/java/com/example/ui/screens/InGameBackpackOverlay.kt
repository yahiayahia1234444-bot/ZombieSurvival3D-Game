package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.engine.GameSimulation
import com.example.engine.HudSnapshot
import com.example.engine.LootKind
import com.example.game.inventory.InventoryGridCategory
import com.example.game.inventory.InventoryManager
import com.example.game.inventory.InventorySortMode
import com.example.game.model.AppLanguage
import com.example.game.model.WeaponId
import com.example.ui.AssetIcons
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.BunkerCard
import com.example.ui.theme.BunkerCardHigh
import com.example.ui.theme.BunkerSurface
import com.example.ui.theme.EmeraldBio
import com.example.ui.theme.GemPurple
import com.example.ui.theme.HazardAmber
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.TextMuted
import java.util.Locale

private data class LiveBagEntry(
    val id: String,
    val category: InventoryGridCategory,
    val nameAr: String,
    val nameEn: String,
    val descAr: String,
    val descEn: String,
    val qty: Int,
    val unitWeightKg: Float,
    val slotLabel: String,
    val accentColor: Color,
    val lootKind: LootKind? = null,
    val weaponId: WeaponId? = null,
    val equipped: Boolean = false,
    val usable: Boolean = false,
    val droppable: Boolean = false,
    val rarityRank: Int = 1,
    val drawableRes: Int? = null
)

/**
 * Custom Free Fire-inspired survival backpack overlay rendered directly inside the match HUD.
 * Uses strictly dark themed surfaces (zero AlertDialog white background risk) with:
 * - Framed slot grid + icons + quantities + rarity accents
 * - Category tabs + Auto-Sort cycling
 * - Item details & actions pane (Use / Equip / Split Qty / Drop real 3D mesh to world)
 */
@Composable
fun InGameBackpackOverlay(
    visible: Boolean,
    hud: HudSnapshot,
    language: AppLanguage,
    simulation: GameSimulation,
    onDismiss: () -> Unit
) {
    val isAr = language == AppLanguage.AR

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.94f, animationSpec = tween(200)),
        exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.95f, animationSpec = tween(160))
    ) {
        var selectedCategory by remember { mutableStateOf(InventoryGridCategory.ALL) }
        var sortMode by remember { mutableStateOf(InventorySortMode.CATEGORY) }
        var selectedId by remember { mutableStateOf<String?>(null) }
        var dropQty by remember { mutableIntStateOf(1) }
        var actionFeedback by remember { mutableStateOf("") }

        val entries = remember(hud, sortMode, selectedCategory) {
            buildLiveEntries(hud, sortMode, selectedCategory)
        }
        val selectedEntry = remember(entries, selectedId) {
            entries.firstOrNull { it.id == selectedId } ?: entries.firstOrNull()
        }

        val slotRatio = (hud.bagUsedSlots.toFloat() / hud.bagCapacity.coerceAtLeast(1)).coerceIn(0f, 1f)
        val weightRatio = (hud.bagWeightKg / hud.bagMaxWeightKg.coerceAtLeast(1f)).coerceIn(0f, 1f)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianNight.copy(alpha = 0.88f))
                .clickable(enabled = true, onClick = onDismiss)
                .displayCutoutPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .testTag("in_game_bag_overlay"),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                color = BunkerSurface,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .border(
                        1.5.dp,
                        Brush.horizontalGradient(listOf(SignalCyan.copy(alpha = 0.65f), EmeraldBio.copy(alpha = 0.55f), HazardAmber.copy(alpha = 0.55f))),
                        RoundedCornerShape(16.dp)
                    )
                    .clickable(enabled = true, onClick = {}) // absorb inner taps
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Header: Tier + Capacity & Weight bars + Auto-Sort + Close
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = BunkerCardHigh,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.size(44.dp).border(1.dp, HazardAmber.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Backpack, contentDescription = null, tint = HazardAmber, modifier = Modifier.size(24.dp))
                            }
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "${if (isAr) "الحقيبة" else "Backpack"} • ${hud.bagTier.title(language)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(
                                        "${hud.bagUsedSlots}/${hud.bagCapacity}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (hud.bagUsedSlots >= hud.bagCapacity) AlertCrimson else EmeraldBio,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        "${String.format(Locale.US, "%.1f", hud.bagWeightKg)}/${String.format(Locale.US, "%.0f", hud.bagMaxWeightKg)}kg",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (hud.bagWeightKg >= hud.bagMaxWeightKg) AlertCrimson else SignalCyan,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                BagProgressBar(
                                    ratio = slotRatio,
                                    color = if (slotRatio >= 0.95f) AlertCrimson else EmeraldBio,
                                    modifier = Modifier.weight(1f).height(6.dp)
                                )
                                BagProgressBar(
                                    ratio = weightRatio,
                                    color = if (weightRatio >= 0.95f) AlertCrimson else SignalCyan,
                                    modifier = Modifier.weight(1f).height(6.dp)
                                )
                            }
                        }

                        // Auto-Sort Button
                        OutlinedButton(
                            onClick = {
                                sortMode = sortMode.next()
                                actionFeedback = if (isAr) "تم الترتيب: ${sortMode.label(language)}" else "Sorted: ${sortMode.label(language)}"
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier.height(48.dp).testTag("bag_sort_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = null, tint = HazardAmber, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(sortMode.label(language), style = MaterialTheme.typography.labelSmall, color = Color.White, maxLines = 1)
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(AlertCrimson.copy(alpha = 0.2f))
                                .border(1.dp, AlertCrimson.copy(alpha = 0.6f), CircleShape)
                                .testTag("bag_close_button")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                        }
                    }

                    // Category Filter Strip
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val cats = InventoryGridCategory.entries.filter { it != InventoryGridCategory.GEAR }
                        items(cats) { cat ->
                            val active = selectedCategory == cat
                            Surface(
                                color = if (active) SignalCyan else BunkerCard,
                                shape = RoundedCornerShape(9.dp),
                                onClick = {
                                    selectedCategory = cat
                                    selectedId = null
                                },
                                modifier = Modifier
                                    .height(48.dp)
                                    .border(1.dp, if (active) Color.White else SignalCyan.copy(alpha = 0.30f), RoundedCornerShape(9.dp))
                                    .testTag("in_game_bag_tab_${cat.tag}")
                            ) {
                                Box(modifier = Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                                    Text(
                                        cat.label(language),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (active) ObsidianNight else Color.White,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    if (actionFeedback.isNotBlank() || hud.droppedLootCount > 0) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                actionFeedback.ifBlank {
                                    if (isAr) "عناصر على الأرض يمكن استرجاعها: ${hud.droppedLootCount}"
                                    else "Items dropped on ground: ${hud.droppedLootCount}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldBio
                            )
                            if (hud.isReplay) {
                                Text(
                                    if (isAr) "وضع إعادة • عناصرك المسقطة قابلة للاسترجاع" else "Replay • Your dropped items stay recoverable",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = HazardAmber
                                )
                            }
                        }
                    }

                    // Main Split Body: Slot Grid (left) + Selected Item Inspector & Actions (right)
                    Row(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Framed Slot Grid
                        Surface(
                            color = ObsidianNight,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1.35f)
                                .fillMaxHeight()
                                .border(1.dp, SignalCyan.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                        ) {
                            if (entries.isEmpty()) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text(
                                        if (isAr) "لا توجد عناصر في هذه الفئة" else "No items in this category",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextMuted
                                    )
                                }
                            } else {
                                LazyVerticalGrid(
                                    columns = GridCells.Adaptive(minSize = 86.dp),
                                    contentPadding = PaddingValues(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(7.dp),
                                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    items(entries, key = { it.id }) { entry ->
                                        val isSelected = selectedEntry?.id == entry.id
                                        LiveSlotTile(
                                            entry = entry,
                                            isAr = isAr,
                                            selected = isSelected,
                                            onClick = {
                                                selectedId = entry.id
                                                dropQty = if (entry.qty > 1) (entry.qty / 2).coerceAtLeast(1) else 1
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        // Inspector / Actions Pane
                        Surface(
                            color = BunkerCard,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(0.95f)
                                .fillMaxHeight()
                                .border(1.dp, selectedEntry?.accentColor?.copy(alpha = 0.55f) ?: Color.White.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
                        ) {
                            if (selectedEntry == null) {
                                Box(modifier = Modifier.fillMaxSize().padding(12.dp), contentAlignment = Alignment.Center) {
                                    Text(
                                        if (isAr) "اختر عنصراً لعرض تفاصيله" else "Tap a slot to inspect & act",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextMuted,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            } else {
                                val maxDrop = selectedEntry.qty.coerceAtLeast(1)
                                val clampedDrop = dropQty.coerceIn(1, maxDrop)
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState())
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Surface(
                                            color = ObsidianNight,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.size(52.dp).border(1.5.dp, selectedEntry.accentColor, RoundedCornerShape(10.dp))
                                        ) {
                                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(4.dp)) {
                                                LiveEntryIcon(selectedEntry, sizeDp = 34)
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                if (isAr) selectedEntry.nameAr else selectedEntry.nameEn,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                "${selectedEntry.category.label(language)} • ×${selectedEntry.qty}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = selectedEntry.accentColor,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                "${String.format(Locale.US, "%.2f", selectedEntry.qty * selectedEntry.unitWeightKg)} kg",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextMuted
                                            )
                                        }
                                    }

                                    Text(
                                        if (isAr) selectedEntry.descAr else selectedEntry.descEn,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.85f)
                                    )

                                    // Quick Use / Equip Action
                                    if (selectedEntry.usable) {
                                        val btnTag = when (selectedEntry.lootKind) {
                                            LootKind.MEDKIT -> "bag_use_medkit_button"
                                            LootKind.FOOD -> "bag_use_food_button"
                                            LootKind.WATER -> "bag_use_water_button"
                                            else -> "bag_use_item_button"
                                        }
                                        val canUse = when (selectedEntry.lootKind) {
                                            LootKind.MEDKIT -> hud.medkits > 0 && hud.hp < hud.maxHp
                                            LootKind.FOOD -> hud.foodRations > 0
                                            LootKind.WATER -> hud.waterBottles > 0
                                            else -> selectedEntry.weaponId != null && !selectedEntry.equipped
                                        }
                                        Button(
                                            onClick = {
                                                when {
                                                    selectedEntry.weaponId != null -> {
                                                        simulation.switchWeapon(selectedEntry.weaponId)
                                                        actionFeedback = if (isAr) "تم تجهيز ${selectedEntry.nameAr}" else "Equipped ${selectedEntry.nameEn}"
                                                        onDismiss()
                                                    }
                                                    selectedEntry.lootKind == LootKind.MEDKIT -> {
                                                        simulation.useMedkit()
                                                        actionFeedback = if (isAr) "تم استخدام حقيبة علاج" else "Used Medkit"
                                                    }
                                                    selectedEntry.lootKind == LootKind.FOOD -> {
                                                        if (simulation.consumeFood()) {
                                                            actionFeedback = if (isAr) "تم تناول طعام" else "Consumed Food"
                                                        }
                                                    }
                                                    selectedEntry.lootKind == LootKind.WATER -> {
                                                        if (simulation.consumeWater()) {
                                                            actionFeedback = if (isAr) "تم شرب ماء" else "Consumed Water"
                                                        }
                                                    }
                                                }
                                            },
                                            enabled = canUse,
                                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldBio, contentColor = ObsidianNight),
                                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag(btnTag)
                                        ) {
                                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                if (selectedEntry.weaponId != null) {
                                                    if (selectedEntry.equipped) (if (isAr) "مجهّز الآن" else "Equipped")
                                                    else (if (isAr) "تجهيز السلاح" else "Equip Weapon")
                                                } else (if (isAr) "استخدام" else "Use"),
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }

                                    // Split Quantity & Drop real 3D mesh to world ground
                                    if (selectedEntry.droppable && selectedEntry.lootKind != null) {
                                        Surface(
                                            color = BunkerCardHigh,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.fillMaxWidth().border(1.dp, HazardAmber.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    if (isAr) "إسقاط إلى الأرض (مجسم 3D قابل للاسترجاع)" else "Drop to Ground (3D Pickup)",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = HazardAmber,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    IconButton(
                                                        onClick = { dropQty = (clampedDrop - 1).coerceAtLeast(1) },
                                                        modifier = Modifier.size(48.dp).background(ObsidianNight, RoundedCornerShape(8.dp))
                                                    ) {
                                                        Icon(Icons.Default.Remove, contentDescription = "-", tint = Color.White)
                                                    }
                                                    Text(
                                                        "$clampedDrop / $maxDrop",
                                                        style = MaterialTheme.typography.titleSmall,
                                                        color = Color.White,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    IconButton(
                                                        onClick = { dropQty = (clampedDrop + 1).coerceAtMost(maxDrop) },
                                                        modifier = Modifier.size(48.dp).background(ObsidianNight, RoundedCornerShape(8.dp))
                                                    ) {
                                                        Icon(Icons.Default.Add, contentDescription = "+", tint = Color.White)
                                                    }
                                                }
                                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    OutlinedButton(
                                                        onClick = { dropQty = (maxDrop / 2).coerceAtLeast(1) },
                                                        contentPadding = PaddingValues(0.dp),
                                                        modifier = Modifier.weight(1f).height(48.dp)
                                                    ) { Text("50%", style = MaterialTheme.typography.labelSmall, color = Color.White) }
                                                    OutlinedButton(
                                                        onClick = { dropQty = maxDrop },
                                                        contentPadding = PaddingValues(0.dp),
                                                        modifier = Modifier.weight(1f).height(48.dp)
                                                    ) { Text(if (isAr) "الكل" else "MAX", style = MaterialTheme.typography.labelSmall, color = Color.White) }
                                                }
                                                Button(
                                                    onClick = {
                                                        val ok = simulation.dropItem(
                                                            kind = selectedEntry.lootKind,
                                                            amount = clampedDrop,
                                                            weaponId = selectedEntry.weaponId
                                                        )
                                                        actionFeedback = if (ok) {
                                                            if (isAr) "تم إسقاط $clampedDrop × ${selectedEntry.nameAr} أمامك"
                                                            else "Dropped $clampedDrop × ${selectedEntry.nameEn} ahead"
                                                        } else {
                                                            if (isAr) "تعذر الإسقاط" else "Drop failed"
                                                        }
                                                        dropQty = 1
                                                    },
                                                    colors = ButtonDefaults.buttonColors(containerColor = AlertCrimson, contentColor = Color.White),
                                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("bag_drop_confirm_button")
                                                ) {
                                                    Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text(
                                                        if (isAr) "إسقاط ($clampedDrop)" else "Drop ($clampedDrop)",
                                                        fontWeight = FontWeight.Bold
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
            }
        }
    }
}

@Composable
private fun BagProgressBar(ratio: Float, color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(ObsidianNight)
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(4.dp))
    ) {
        if (ratio > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(ratio.coerceIn(0.02f, 1f))
                    .background(color)
            )
        }
    }
}

@Composable
private fun LiveSlotTile(
    entry: LiveBagEntry,
    isAr: Boolean,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) BunkerCardHigh else BunkerCard,
        shape = RoundedCornerShape(10.dp),
        onClick = onClick,
        modifier = Modifier
            .aspectRatio(0.95f)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) Color.White else entry.accentColor.copy(alpha = 0.55f),
                shape = RoundedCornerShape(10.dp)
            )
            .testTag("bag_slot_${entry.id}")
    ) {
        Box(modifier = Modifier.fillMaxSize().padding(5.dp)) {
            if (entry.equipped) {
                Surface(
                    color = EmeraldBio,
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier.align(Alignment.TopStart)
                ) {
                    Text(
                        if (isAr) "نشط" else "EQ",
                        color = ObsidianNight,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }
            Surface(
                color = ObsidianNight.copy(alpha = 0.85f),
                shape = RoundedCornerShape(5.dp),
                modifier = Modifier.align(Alignment.TopEnd)
            ) {
                Text(
                    "×${entry.qty}",
                    color = entry.accentColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
            Column(
                modifier = Modifier.align(Alignment.Center).padding(top = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                LiveEntryIcon(entry, sizeDp = 34)
                Text(
                    if (isAr) entry.nameAr else entry.nameEn,
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun LiveEntryIcon(entry: LiveBagEntry, sizeDp: Int) {
    val res = entry.drawableRes
    when {
        res != null -> Image(
            painter = painterResource(res),
            contentDescription = entry.nameEn,
            modifier = Modifier.size(sizeDp.dp),
            contentScale = ContentScale.Fit
        )
        entry.lootKind == LootKind.FOOD -> Icon(Icons.Default.Fastfood, null, tint = HazardAmber, modifier = Modifier.size(sizeDp.dp))
        entry.lootKind == LootKind.WATER -> Icon(Icons.Default.WaterDrop, null, tint = SignalCyan, modifier = Modifier.size(sizeDp.dp))
        entry.lootKind == LootKind.GUNPOWDER -> Icon(Icons.Default.LocalFireDepartment, null, tint = Color(0xFFFF7043), modifier = Modifier.size(sizeDp.dp))
        entry.lootKind == LootKind.HERBS -> Icon(Icons.Default.LocalHospital, null, tint = EmeraldBio, modifier = Modifier.size(sizeDp.dp))
        entry.lootKind == LootKind.ELECTRONICS -> Icon(Icons.Default.ElectricBolt, null, tint = SignalCyan, modifier = Modifier.size(sizeDp.dp))
        else -> Icon(Icons.Default.Science, null, tint = entry.accentColor, modifier = Modifier.size(sizeDp.dp))
    }
}

private fun buildLiveEntries(
    hud: HudSnapshot,
    sortMode: InventorySortMode,
    filter: InventoryGridCategory
): List<LiveBagEntry> {
    val out = mutableListOf<LiveBagEntry>()

    // Weapons
    hud.ownedWeapons.forEachIndexed { idx, w ->
        val pair = hud.weaponAmmoPairs[w]
        out.add(
            LiveBagEntry(
                id = "wpn_${w.name}",
                category = InventoryGridCategory.WEAPONS,
                nameAr = w.nameAr,
                nameEn = w.nameEn,
                descAr = "${w.descAr} • المخزن: ${pair?.first ?: 0}/${pair?.second ?: 0}",
                descEn = "${w.descEn} • Mag/Res: ${pair?.first ?: 0}/${pair?.second ?: 0}",
                qty = 1,
                unitWeightKg = InventoryManager.WEAPON_WEIGHT_KG,
                slotLabel = "S${idx + 1}",
                accentColor = Color(w.rarity.colorHex),
                weaponId = w,
                equipped = w == hud.equippedWeapon,
                usable = true,
                droppable = false,
                rarityRank = w.rarity.ordinal + 1,
                drawableRes = AssetIcons.weapon(w)
            )
        )
    }

    // Ammo
    hud.ownedWeapons.forEach { w ->
        val res = hud.weaponAmmoPairs[w]?.second ?: 0
        if (res > 0) {
            out.add(
                LiveBagEntry(
                    id = "ammo_${w.name}",
                    category = InventoryGridCategory.AMMO,
                    nameAr = "ذخيرة ${w.nameAr}",
                    nameEn = "${w.nameEn} Ammo",
                    descAr = "الطلقات الاحتياطية لسلاح ${w.nameAr}. يمكنك إسقاط الكمية التي تريدها والتقاطها مجدداً.",
                    descEn = "Reserve ammo for ${w.nameEn}. Drop exact quantity to the 3D ground and pick back up anytime.",
                    qty = res,
                    unitWeightKg = w.ammoWeight,
                    slotLabel = "",
                    accentColor = HazardAmber,
                    lootKind = LootKind.AMMO,
                    weaponId = w,
                    usable = false,
                    droppable = true,
                    rarityRank = 2,
                    drawableRes = R.drawable.ic_item_ammo
                )
            )
        }
    }

    if (hud.medkits > 0) {
        out.add(
            LiveBagEntry(
                id = "medkit",
                category = InventoryGridCategory.MEDICAL,
                nameAr = "حقيبة علاج",
                nameEn = "Medkit",
                descAr = "تستعيد صحتك أثناء المعركة أو يمكن إسقاطها على الأرض.",
                descEn = "Restores HP in battle or can be dropped as a 3D pickup.",
                qty = hud.medkits,
                unitWeightKg = InventoryManager.MEDKIT_WEIGHT_KG,
                slotLabel = "",
                accentColor = EmeraldBio,
                lootKind = LootKind.MEDKIT,
                usable = true,
                droppable = true,
                rarityRank = 3,
                drawableRes = R.drawable.ic_item_medkit
            )
        )
    }
    if (hud.grenades > 0) {
        out.add(
            LiveBagEntry(
                id = "grenade",
                category = InventoryGridCategory.GRENADES,
                nameAr = "قنبلة يدوية",
                nameEn = "Grenade",
                descAr = "متفجرات ضد حشود الزومبي. قابلة للإسقاط والاسترجاع.",
                descEn = "High-explosive frag grenade. Droppable & recoverable.",
                qty = hud.grenades,
                unitWeightKg = InventoryManager.GRENADE_WEIGHT_KG,
                slotLabel = "",
                accentColor = AlertCrimson,
                lootKind = LootKind.GRENADE,
                usable = false,
                droppable = true,
                rarityRank = 3,
                drawableRes = R.drawable.ic_item_grenade
            )
        )
    }
    if (hud.foodRations > 0) {
        out.add(
            LiveBagEntry(
                id = "food",
                category = InventoryGridCategory.FOOD_WATER,
                nameAr = "حصة طعام",
                nameEn = "Food Ration",
                descAr = "يرفع الجوع والطاقة القتالية.",
                descEn = "Restores hunger and combat energy.",
                qty = hud.foodRations,
                unitWeightKg = InventoryManager.FOOD_WEIGHT_KG,
                slotLabel = "",
                accentColor = HazardAmber,
                lootKind = LootKind.FOOD,
                usable = true,
                droppable = true,
                rarityRank = 1
            )
        )
    }
    if (hud.waterBottles > 0) {
        out.add(
            LiveBagEntry(
                id = "water",
                category = InventoryGridCategory.FOOD_WATER,
                nameAr = "زجاجة ماء",
                nameEn = "Water Bottle",
                descAr = "يروي العطش ويعيد اللياقة.",
                descEn = "Restores thirst and stamina.",
                qty = hud.waterBottles,
                unitWeightKg = InventoryManager.WATER_WEIGHT_KG,
                slotLabel = "",
                accentColor = SignalCyan,
                lootKind = LootKind.WATER,
                usable = true,
                droppable = true,
                rarityRank = 1
            )
        )
    }

    // Resources (exact live totals including player drops!)
    val resources = listOf(
        Triple("scrap", LootKind.SCRAP, Triple(hud.scrapInBag, "خردة", "Scrap")),
        Triple("gunpowder", LootKind.GUNPOWDER, Triple(hud.gunpowderInBag, "بارود", "Gunpowder")),
        Triple("herbs", LootKind.HERBS, Triple(hud.herbsInBag, "أعشاب", "Herbs")),
        Triple("electronics", LootKind.ELECTRONICS, Triple(hud.electronicsInBag, "إلكترونيات", "Electronics")),
        Triple("rare_parts", LootKind.RARE_PARTS, Triple(hud.rarePartsInBag, "قطع نادرة", "Rare Parts"))
    )
    resources.forEach { (id, kind, meta) ->
        val qty = meta.first
        if (qty > 0) {
            val accent = when (kind) {
                LootKind.RARE_PARTS -> GemPurple
                LootKind.ELECTRONICS -> SignalCyan
                LootKind.GUNPOWDER -> Color(0xFFFF7043)
                LootKind.HERBS -> EmeraldBio
                else -> Color(0xFF90CAF9)
            }
            val resIcon = when (kind) {
                LootKind.SCRAP -> R.drawable.ic_item_scrap
                LootKind.RARE_PARTS -> R.drawable.ic_item_rare_parts
                else -> null
            }
            out.add(
                LiveBagEntry(
                    id = id,
                    category = InventoryGridCategory.RESOURCES,
                    nameAr = meta.second,
                    nameEn = meta.third,
                    descAr = "مادة تصنيع في الحقيبة. يمكنك إسقاطها والتقاطها حتى في وضع الإعادة.",
                    descEn = "Stored crafting resource. Droppable & recoverable even in replay stages.",
                    qty = qty,
                    unitWeightKg = InventoryManager.MATERIAL_WEIGHT_KG,
                    slotLabel = "",
                    accentColor = accent,
                    lootKind = kind,
                    usable = false,
                    droppable = true,
                    rarityRank = if (kind == LootKind.RARE_PARTS) 4 else 2,
                    drawableRes = resIcon
                )
            )
        }
    }

    val filtered = if (filter == InventoryGridCategory.ALL) out else out.filter { it.category == filter }
    return when (sortMode) {
        InventorySortMode.CATEGORY -> filtered.sortedWith(compareBy({ it.category.ordinal }, { -it.rarityRank }, { it.nameEn }))
        InventorySortMode.NAME -> filtered.sortedBy { it.nameEn.lowercase() }
        InventorySortMode.QUANTITY_DESC -> filtered.sortedWith(compareByDescending<LiveBagEntry> { it.qty }.thenBy { it.nameEn })
        InventorySortMode.RARITY_DESC -> filtered.sortedWith(compareByDescending<LiveBagEntry> { it.rarityRank }.thenBy { it.nameEn })
        InventorySortMode.WEIGHT_DESC -> filtered.sortedWith(compareByDescending<LiveBagEntry> { it.qty * it.unitWeightKg }.thenBy { it.nameEn })
    }
}
