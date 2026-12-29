package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.Hardware
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.engine.CharacterPreviewSurface
import com.example.engine.PreviewAnimState
import com.example.game.inventory.InventoryManager
import com.example.game.inventory.InventorySortMode
import com.example.game.model.AppLanguage
import com.example.game.model.BackpackTier
import com.example.game.model.CraftRecipeId
import com.example.game.model.EquipmentCategory
import com.example.game.model.EquipmentId
import com.example.game.model.PlayerProfile
import com.example.game.model.TreasureId
import com.example.game.model.UpgradeStat
import com.example.game.model.WeaponId
import com.example.ui.AssetIcons
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.EmeraldBio
import com.example.ui.theme.GemPurple
import com.example.ui.theme.HazardAmber
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.SignalCyan
import java.util.Locale
import kotlin.math.roundToInt

/**
 * The 7 real Free Fire-style Backpack categories in Zombie Survival 3D v2.3.0.
 */
enum class BackpackSectionTab(val tag: String, val ar: String, val en: String, val fr: String) {
    WEAPONS("weapons", "الأسلحة", "Weapons", "Armes"),
    AMMO("ammo", "الذخيرة", "Ammo", "Munitions"),
    GRENADES("grenades", "القنابل", "Grenades", "Grenades"),
    FOOD_WATER("food_water", "الطعام والماء", "Food & Water", "Vivres"),
    TOOLS_GEAR("tools_gear", "الأدوات والمعدات", "Tools & Gear", "Équipement"),
    MATERIALS("materials", "الموارد والمواد", "Materials", "Matériaux"),
    MEDICAL("medical", "العناصر الطبية", "Medical", "Médical");

    fun label(lang: AppLanguage): String = when (lang) {
        AppLanguage.AR -> ar
        AppLanguage.FR -> fr
        AppLanguage.EN -> en
    }
}

internal fun bagTxt(lang: AppLanguage, ar: String, en: String, fr: String): String = when (lang) {
    AppLanguage.AR -> ar
    AppLanguage.FR -> fr
    AppLanguage.EN -> en
}

internal data class QtyDialogRequest(
    val title: String,
    val subtitle: String,
    val maxQty: Int,
    val isSplit: Boolean,
    val onConfirm: (Int) -> Unit
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InventoryAndCraftScreen(
    profile: PlayerProfile,
    onCraft: (CraftRecipeId) -> Unit,
    onEquipWeaponInSlot: (WeaponId, Int) -> Unit = { _, _ -> },
    onSwapWeaponSlot: () -> Unit = {},
    onSwapEquippedSlots: () -> Unit = {},
    onMoveWeaponInBag: (WeaponId, Int) -> Unit = { _, _ -> },
    onDropAmmo: (WeaponId, Int) -> Unit = { _, _ -> },
    onSplitAmmo: (WeaponId, Int) -> Unit = { _, _ -> },
    onSplitGrenades: (Int) -> Unit = {},
    onDiscardItem: (String, Int) -> Unit = { _, _ -> },
    onEquipEquipment: (EquipmentId) -> Unit = {},
    onUseFood: () -> Unit = {},
    onUseWater: () -> Unit = {},
    onUseMedkit: () -> Unit = {},
    onBuyBackpack: (BackpackTier) -> Unit = {},
    onSortWeapons: (InventorySortMode) -> Unit = {}
) {
    val lang = profile.languageEnum()
    val inv = InventoryManager.snapshot(profile)
    val used = inv.usedSlots
    val cap = inv.maxSlots.coerceAtLeast(1)
    val isOverCapacity = inv.isOverCapacity
    val ratio = (used.toFloat() / cap).coerceIn(0f, 1f)
    val ownedTreasures = inv.ownedTreasures
    val slot1 = inv.slot1
    val slot2 = inv.slot2
    val orderedWeapons = inv.orderedWeapons
    val ammoByCategory = inv.ammoByCategory
    val ammoWeapons = WeaponId.entries.filter { profile.ammoFor(it) > 0 || profile.ownsWeapon(it) }
    val ownedGear = inv.ownedEquipment

    var activeTab by remember { mutableStateOf(BackpackSectionTab.WEAPONS) }
    var sortMode by remember { mutableStateOf(InventorySortMode.CATEGORY) }
    var previewTier by remember(profile.backpackTier) { mutableStateOf(profile.backpack()) }

    // Touch drag-and-drop state (Free Fire style: long-press weapon & drag to Slot 1 or Slot 2)
    var draggingWeapon by remember { mutableStateOf<WeaponId?>(null) }
    var dragPointerRoot by remember { mutableStateOf(Offset.Zero) }
    var slot1Bounds by remember { mutableStateOf<Rect?>(null) }
    var slot2Bounds by remember { mutableStateOf<Rect?>(null) }
    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    var qtyDialog by remember { mutableStateOf<QtyDialogRequest?>(null) }

    val hoveredSlot = when {
        draggingWeapon == null -> 0
        slot1Bounds?.contains(dragPointerRoot) == true -> 1
        slot2Bounds?.contains(dragPointerRoot) == true -> 2
        else -> 0
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianNight)
            .onGloballyPositioned { coords -> rootOrigin = coords.boundsInRoot().topLeft }
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Left pane: Free Fire-style Capacity + 7-Section Tabs + Active Section Content
            Column(
                modifier = Modifier
                    .weight(1.18f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BackpackCapacityCard(
                    profile = profile,
                    inv = inv,
                    lang = lang,
                    ratio = ratio
                )

                if (isOverCapacity) {
                    Surface(
                        color = AlertCrimson.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.5.dp, AlertCrimson, RoundedCornerShape(10.dp))
                            .testTag("backpack_overflow_warning")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = AlertCrimson, modifier = Modifier.size(18.dp))
                            Text(
                                bagTxt(
                                    lang,
                                    "تجاوزت السعة أو الوزن ($used/$cap • ${String.format(Locale.US, "%.1f", inv.usedWeightKg)}/${String.format(Locale.US, "%.0f", inv.maxWeightKg)}kg)! أسقط عناصر أو رقِّ الحقيبة.",
                                    "Over slots or weight ($used/$cap • ${String.format(Locale.US, "%.1f", inv.usedWeightKg)}/${String.format(Locale.US, "%.0f", inv.maxWeightKg)}kg)! Drop items or upgrade.",
                                    "Capacité ou poids dépassé ($used/$cap • ${String.format(Locale.US, "%.1f", inv.usedWeightKg)}/${String.format(Locale.US, "%.0f", inv.maxWeightKg)}kg) ! Jetez ou améliorez."
                                ),
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }

                // 7 Free Fire-Style Category Tabs
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth().testTag("backpack_section_tabs")
                ) {
                    items(BackpackSectionTab.entries) { tab ->
                        val badge = when (tab) {
                            BackpackSectionTab.WEAPONS -> orderedWeapons.size
                            BackpackSectionTab.AMMO -> ammoWeapons.count { profile.ammoFor(it) > 0 }
                            BackpackSectionTab.GRENADES -> profile.grenades.toInt()
                            BackpackSectionTab.FOOD_WATER -> (profile.foodRations + profile.waterBottles).toInt()
                            BackpackSectionTab.TOOLS_GEAR -> ownedGear.size
                            BackpackSectionTab.MATERIALS -> (profile.scrap + profile.gunpowder + profile.herbs + profile.electronics + profile.rareParts).toInt()
                            BackpackSectionTab.MEDICAL -> profile.medkits.toInt()
                        }
                        val selected = activeTab == tab
                        val accent = when (tab) {
                            BackpackSectionTab.WEAPONS -> SignalCyan
                            BackpackSectionTab.AMMO -> HazardAmber
                            BackpackSectionTab.GRENADES -> AlertCrimson
                            BackpackSectionTab.FOOD_WATER -> EmeraldBio
                            BackpackSectionTab.TOOLS_GEAR -> GemPurple
                            BackpackSectionTab.MATERIALS -> Color(0xFF90CAF9)
                            BackpackSectionTab.MEDICAL -> EmeraldBio
                        }
                        Surface(
                            color = if (selected) accent else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) Color.White else accent.copy(alpha = 0.45f),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .testTag("bag_tab_${tab.tag}"),
                            onClick = { activeTab = tab }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    tab.label(lang),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) ObsidianNight else Color.White,
                                    maxLines = 1
                                )
                                Surface(
                                    color = if (selected) ObsidianNight.copy(alpha = 0.22f) else accent.copy(alpha = 0.22f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        "$badge",
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) ObsidianNight else accent,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                // Active Category Content
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when (activeTab) {
                        BackpackSectionTab.WEAPONS -> {
                            item {
                                CombatLoadoutCard(
                                    profile = profile,
                                    lang = lang,
                                    slot1 = slot1,
                                    slot2 = slot2,
                                    hoveredSlot = hoveredSlot,
                                    onSwapEquippedSlots = onSwapEquippedSlots,
                                    onSwapWeaponSlot = onSwapWeaponSlot,
                                    onSlot1Bounds = { slot1Bounds = it },
                                    onSlot2Bounds = { slot2Bounds = it }
                                )
                            }
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        bagTxt(lang, "ترتيب الأسلحة (${orderedWeapons.size})", "Weapons (${orderedWeapons.size})", "Armes (${orderedWeapons.size})"),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = SignalCyan,
                                        fontWeight = FontWeight.Bold
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            sortMode = sortMode.next()
                                            onSortWeapons(sortMode)
                                        },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                        modifier = Modifier.height(48.dp).testTag("lobby_bag_sort_button")
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = null, tint = HazardAmber, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            bagTxt(lang, "ترتيب: ${sortMode.label(lang)}", "Sort: ${sortMode.label(lang)}", "Tri : ${sortMode.label(lang)}"),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                            items(orderedWeapons, key = { it.name }) { w ->
                                val idx = orderedWeapons.indexOf(w)
                                WeaponBagRow(
                                    weapon = w,
                                    idx = idx,
                                    lastIdx = orderedWeapons.lastIndex,
                                    profile = profile,
                                    lang = lang,
                                    inSlot1 = slot1 == w,
                                    inSlot2 = slot2 == w,
                                    isDragging = draggingWeapon == w,
                                    slot1Bounds = slot1Bounds,
                                    slot2Bounds = slot2Bounds,
                                    onDragStart = { start ->
                                        draggingWeapon = w
                                        dragPointerRoot = start
                                    },
                                    onDragMove = { pos -> dragPointerRoot = pos },
                                    onDragEnd = { target ->
                                        if (target == 1 || target == 2) onEquipWeaponInSlot(w, target)
                                        draggingWeapon = null
                                    },
                                    onDragCancel = { draggingWeapon = null },
                                    onMoveUp = { onMoveWeaponInBag(w, -1) },
                                    onMoveDown = { onMoveWeaponInBag(w, 1) },
                                    onEquipSlot = { onEquipWeaponInSlot(w, it) }
                                )
                            }
                        }

                        BackpackSectionTab.AMMO -> {
                            if (ammoByCategory.isNotEmpty()) {
                                item {
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(
                                                bagTxt(lang, "إجمالي الذخيرة حسب الفئة • الوزن ${String.format(Locale.US, "%.1f", profile.totalAmmoWeightKg())}kg", "Ammo by Class • ${String.format(Locale.US, "%.1f", profile.totalAmmoWeightKg())}kg", "Munitions par type • ${String.format(Locale.US, "%.1f", profile.totalAmmoWeightKg())}kg"),
                                                style = MaterialTheme.typography.titleSmall,
                                                color = HazardAmber,
                                                fontWeight = FontWeight.Bold
                                            )
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                ammoByCategory.forEach { (cat, qty) ->
                                                    Surface(
                                                        color = ObsidianNight.copy(alpha = 0.72f),
                                                        shape = RoundedCornerShape(8.dp),
                                                        modifier = Modifier.border(1.dp, HazardAmber.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                                                    ) {
                                                        Text(
                                                            "${cat.label(lang)}: $qty",
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = Color.White
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            items(ammoWeapons, key = { "ammo_${it.name}" }) { w ->
                                val have = profile.ammoFor(w)
                                val magMax = w.effectiveMagSize(profile.upgradeLevel(w, UpgradeStat.MAG_SIZE))
                                val magNow = minOf(magMax, have)
                                val reserveNow = (have - magNow).coerceAtLeast(0)
                                val slots = profile.ammoSlotsFor(w)
                                val weightStr = String.format(Locale.US, "%.1f", profile.ammoWeightFor(w))
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth().border(1.dp, HazardAmber.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Image(painterResource(R.drawable.ic_item_ammo), null, modifier = Modifier.size(28.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                w.title(lang),
                                                color = Color.White,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1
                                            )
                                            Text(
                                                bagTxt(lang, "مخزن: $magNow | احتياطي: $reserveNow", "Mag: $magNow | Reserve: $reserveNow", "Charg.: $magNow | Rés.: $reserveNow"),
                                                color = HazardAmber,
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1
                                            )
                                            Text(
                                                "${w.category.label(lang)} • $slots ${bagTxt(lang, "خانة", "sl", "c")} • ${weightStr}kg",
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                qtyDialog = QtyDialogRequest(
                                                    title = bagTxt(lang, "تقسيم ذخيرة ${w.nameAr}", "Split ${w.nameEn} Ammo", "Diviser ${w.nameEn}"),
                                                    subtitle = bagTxt(lang, "الكمية التي ستُفصل عن المخزون", "Rounds to split off", "Balles à séparer"),
                                                    maxQty = (have - 1).coerceAtLeast(1),
                                                    isSplit = true,
                                                    onConfirm = { qty -> onSplitAmmo(w, qty) }
                                                )
                                            },
                                            enabled = have >= 2,
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                            modifier = Modifier.height(48.dp).testTag("split_ammo_${w.name.lowercase()}")
                                        ) {
                                            Icon(Icons.Default.CallSplit, contentDescription = null, modifier = Modifier.size(16.dp))
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                qtyDialog = QtyDialogRequest(
                                                    title = bagTxt(lang, "إسقاط ذخيرة ${w.nameAr}", "Drop ${w.nameEn} Ammo", "Jeter ${w.nameEn}"),
                                                    subtitle = bagTxt(lang, "يحرّر مساحة ووزناً فوراً", "Frees space & weight immediately", "Libère espace et poids"),
                                                    maxQty = have,
                                                    isSplit = false,
                                                    onConfirm = { qty -> onDropAmmo(w, qty) }
                                                )
                                            },
                                            enabled = have > 0,
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                            modifier = Modifier.height(48.dp).testTag("drop_ammo_${w.name.lowercase()}")
                                        ) {
                                            Icon(
                                                Icons.Default.DeleteOutline,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                                tint = if (have > 0) AlertCrimson else Color.Gray
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        BackpackSectionTab.GRENADES -> {
                            item {
                                SupplyItemCard(
                                    title = bagTxt(lang, "قنبلة يدوية متفجرة (Frag)", "Frag Hand Grenade", "Grenade à fragmentation"),
                                    subtitle = bagTxt(lang, "ضرر انفجار واسع ضد حشود الزومبي والزعماء • 0.45kg/وحدة", "Area blast vs hordes & bosses • 0.45kg each", "Zone explosive • 0,45kg"),
                                    count = profile.grenades.toInt(),
                                    accent = AlertCrimson,
                                    iconRes = R.drawable.ic_item_grenade,
                                    tagPrefix = "grenade",
                                    lang = lang,
                                    showUse = false,
                                    onUse = {},
                                    onSplit = {
                                        qtyDialog = QtyDialogRequest(
                                            title = bagTxt(lang, "تقسيم القنابل", "Split Grenades", "Diviser Grenades"),
                                            subtitle = bagTxt(lang, "اختر عدد القنابل المراد فصلها", "Select grenades to split off", "Nombre à séparer"),
                                            maxQty = (profile.grenades - 1L).toInt().coerceAtLeast(1),
                                            isSplit = true,
                                            onConfirm = { onSplitGrenades(it) }
                                        )
                                    },
                                    onDrop = {
                                        qtyDialog = QtyDialogRequest(
                                            title = bagTxt(lang, "إسقاط قنابل", "Drop Grenades", "Jeter Grenades"),
                                            subtitle = bagTxt(lang, "يتم الحفظ تلقائياً", "Saved immediately", "Sauvegardé"),
                                            maxQty = profile.grenades.toInt(),
                                            isSplit = false,
                                            onConfirm = { onDiscardItem("GRENADE", it) }
                                        )
                                    }
                                )
                            }
                        }

                        BackpackSectionTab.FOOD_WATER -> {
                            item {
                                SupplyItemCard(
                                    title = bagTxt(lang, "حصة طعام ميدانية", "Field Food Ration", "Ration alimentaire"),
                                    subtitle = bagTxt(lang, "ترفع الطاقة والقدرة على التحمل • 0.35kg/وحدة", "Restores energy & stamina • 0.35kg each", "Restaure énergie • 0,35kg"),
                                    count = profile.foodRations.toInt(),
                                    accent = HazardAmber,
                                    iconRes = null,
                                    fallbackIcon = Icons.Default.Fastfood,
                                    tagPrefix = "food",
                                    lang = lang,
                                    showUse = true,
                                    onUse = onUseFood,
                                    onSplit = {
                                        qtyDialog = QtyDialogRequest(
                                            title = bagTxt(lang, "تقسيم الطعام", "Split Food", "Diviser Rations"),
                                            subtitle = bagTxt(lang, "اختر الكمية المراد فصلها", "Select rations to split off", "Quantité"),
                                            maxQty = (profile.foodRations - 1L).toInt().coerceAtLeast(1),
                                            isSplit = true,
                                            onConfirm = { onDiscardItem("FOOD", it) }
                                        )
                                    },
                                    onDrop = {
                                        qtyDialog = QtyDialogRequest(
                                            title = bagTxt(lang, "إسقاط طعام", "Drop Food", "Jeter Rations"),
                                            subtitle = bagTxt(lang, "يحرّر مساحة الحقيبة", "Frees backpack slots", "Libère le sac"),
                                            maxQty = profile.foodRations.toInt(),
                                            isSplit = false,
                                            onConfirm = { onDiscardItem("FOOD", it) }
                                        )
                                    }
                                )
                            }
                            item {
                                SupplyItemCard(
                                    title = bagTxt(lang, "زجاجة ماء نقي", "Purified Water Bottle", "Bouteille d'eau"),
                                    subtitle = bagTxt(lang, "تعوض العطش وتحافظ على الجري • 0.55kg/وحدة", "Restores hydration • 0.55kg each", "Hydratation • 0,55kg"),
                                    count = profile.waterBottles.toInt(),
                                    accent = SignalCyan,
                                    iconRes = null,
                                    fallbackIcon = Icons.Default.WaterDrop,
                                    tagPrefix = "water",
                                    lang = lang,
                                    showUse = true,
                                    onUse = onUseWater,
                                    onSplit = {
                                        qtyDialog = QtyDialogRequest(
                                            title = bagTxt(lang, "تقسيم الماء", "Split Water", "Diviser Eau"),
                                            subtitle = bagTxt(lang, "اختر الكمية المراد فصلها", "Select bottles to split off", "Quantité"),
                                            maxQty = (profile.waterBottles - 1L).toInt().coerceAtLeast(1),
                                            isSplit = true,
                                            onConfirm = { onDiscardItem("WATER", it) }
                                        )
                                    },
                                    onDrop = {
                                        qtyDialog = QtyDialogRequest(
                                            title = bagTxt(lang, "إسقاط ماء", "Drop Water", "Jeter Eau"),
                                            subtitle = bagTxt(lang, "يحرّر مساحة ووزناً فوراً", "Frees slots & weight", "Libère espace"),
                                            maxQty = profile.waterBottles.toInt(),
                                            isSplit = false,
                                            onConfirm = { onDiscardItem("WATER", it) }
                                        )
                                    }
                                )
                            }
                        }

                        BackpackSectionTab.TOOLS_GEAR -> {
                            item {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().border(1.dp, EmeraldBio.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Icon(Icons.Default.Shield, null, tint = EmeraldBio, modifier = Modifier.size(18.dp))
                                            Text(
                                                bagTxt(lang, "المعدات والدروع المفعّلة", "Active Gear & Armor Bonuses", "Équipements & Armures"),
                                                style = MaterialTheme.typography.titleSmall,
                                                color = EmeraldBio,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            StatChip("HP+", "${profile.equipmentMaxHpBonus().toInt()}", EmeraldBio, Modifier.weight(1f))
                                            StatChip(bagTxt(lang, "حماية", "DR%", "Prot%"), "${(profile.equipmentDamageReduction() * 100).toInt()}%", HazardAmber, Modifier.weight(1f))
                                            StatChip(bagTxt(lang, "سرعة", "SPD%", "Vit%"), "${(profile.equipmentSpeedBonus() * 100).toInt()}%", SignalCyan, Modifier.weight(1f))
                                            StatChip(bagTxt(lang, "تلقيم", "RLD%", "Rech%"), "${(profile.equipmentReloadBonus() * 100).toInt()}%", GemPurple, Modifier.weight(1f))
                                        }
                                        if (ownedGear.isEmpty()) {
                                            Text(
                                                bagTxt(lang, "اشترِ الخوذ والدروع والأدوات من المتجر لتظهر هنا.", "Buy helmets, armor & tactical tools in the Shop.", "Achetez casques et armures en boutique."),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        } else {
                                            ownedGear.forEach { eq ->
                                                val isSlot = eq.category == EquipmentCategory.HELMET || eq.category == EquipmentCategory.ARMOR || eq.category == EquipmentCategory.UTILITY
                                                val active = when (eq.category) {
                                                    EquipmentCategory.HELMET -> profile.equippedHelmet == eq.name
                                                    EquipmentCategory.ARMOR -> profile.equippedArmor == eq.name
                                                    EquipmentCategory.UTILITY -> profile.equippedUtility == eq.name
                                                    else -> true
                                                }
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .background(ObsidianNight.copy(alpha = 0.55f))
                                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(eq.title(lang), color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                                        Text(eq.category.label(lang), color = SignalCyan, style = MaterialTheme.typography.labelSmall)
                                                    }
                                                    if (active) {
                                                        Text(bagTxt(lang, "مُجهّز", "Active", "Actif"), color = EmeraldBio, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                                    } else if (isSlot) {
                                                        OutlinedButton(
                                                            onClick = { onEquipEquipment(eq) },
                                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                                            modifier = Modifier.height(48.dp)
                                                        ) {
                                                            Text(bagTxt(lang, "تجهيز", "Equip", "Équiper"), style = MaterialTheme.typography.labelSmall)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        BackpackSectionTab.MATERIALS -> {
                            val materials = listOf(
                                Triple("SCRAP", bagTxt(lang, "خردة معدنية", "Scrap Metal", "Ferraille"), profile.scrap.toInt() to R.drawable.ic_item_scrap),
                                Triple("GUNPOWDER", bagTxt(lang, "بارود", "Gunpowder", "Poudre"), profile.gunpowder.toInt() to R.drawable.ic_item_ammo),
                                Triple("HERBS", bagTxt(lang, "أعشاب طبية", "Herbs", "Herbes"), profile.herbs.toInt() to R.drawable.ic_item_medkit),
                                Triple("ELECTRONICS", bagTxt(lang, "قطع إلكترونية", "Electronics", "Électronique"), profile.electronics.toInt() to R.drawable.ic_item_rare_parts),
                                Triple("RARE_PARTS", bagTxt(lang, "قطع نادرة", "Rare Parts", "Pièces rares"), profile.rareParts.toInt() to R.drawable.ic_item_rare_parts)
                            )
                            items(materials, key = { it.first }) { (key, title, countAndIcon) ->
                                val qty = countAndIcon.first
                                val iconRes = countAndIcon.second
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth().border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Image(painterResource(iconRes), title, modifier = Modifier.size(28.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(title, color = Color.White, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                            Text("x$qty • ${String.format(Locale.US, "%.2f", qty * 0.15f)}kg", color = SignalCyan, style = MaterialTheme.typography.labelSmall)
                                        }
                                        OutlinedButton(
                                            onClick = { onDiscardItem(key, 1) },
                                            enabled = qty > 0,
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                            modifier = Modifier.height(48.dp).testTag("discard_${key.lowercase()}")
                                        ) {
                                            Text("-1", color = if (qty > 0) AlertCrimson else Color.Gray, style = MaterialTheme.typography.labelSmall)
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                qtyDialog = QtyDialogRequest(
                                                    title = bagTxt(lang, "إسقاط $title", "Drop $title", "Jeter $title"),
                                                    subtitle = bagTxt(lang, "اختر الكمية المراد التخلص منها", "Choose quantity to discard", "Quantité à jeter"),
                                                    maxQty = qty.coerceAtLeast(1),
                                                    isSplit = false,
                                                    onConfirm = { onDiscardItem(key, it) }
                                                )
                                            },
                                            enabled = qty > 0,
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Icon(Icons.Default.DeleteOutline, null, modifier = Modifier.size(16.dp), tint = if (qty > 0) AlertCrimson else Color.Gray)
                                        }
                                    }
                                }
                            }
                        }

                        BackpackSectionTab.MEDICAL -> {
                            item {
                                SupplyItemCard(
                                    title = bagTxt(lang, "حقيبة إسعافات أولية (Medkit)", "First Aid Medkit", "Trousse de soins"),
                                    subtitle = bagTxt(lang, "علاج فوري وحفظ تلقائي • 0.60kg/وحدة", "Instant heal item • 0.60kg each", "Soin immédiat • 0,60kg"),
                                    count = profile.medkits.toInt(),
                                    accent = EmeraldBio,
                                    iconRes = R.drawable.ic_item_medkit,
                                    tagPrefix = "medkit",
                                    lang = lang,
                                    showUse = true,
                                    onUse = onUseMedkit,
                                    onSplit = {
                                        qtyDialog = QtyDialogRequest(
                                            title = bagTxt(lang, "تقسيم الحقائب الطبية", "Split Medkits", "Diviser Trousses"),
                                            subtitle = bagTxt(lang, "اختر العدد المراد فصله", "Select quantity to split off", "Quantité"),
                                            maxQty = (profile.medkits - 1L).toInt().coerceAtLeast(1),
                                            isSplit = true,
                                            onConfirm = { onDiscardItem("MEDKIT", it) }
                                        )
                                    },
                                    onDrop = {
                                        qtyDialog = QtyDialogRequest(
                                            title = bagTxt(lang, "إسقاط حقائب طبية", "Drop Medkits", "Jeter Trousses"),
                                            subtitle = bagTxt(lang, "يتم الحفظ تلقائياً", "Saved immediately", "Sauvegardé"),
                                            maxQty = profile.medkits.toInt(),
                                            isSplit = false,
                                            onConfirm = { onDiscardItem("MEDKIT", it) }
                                        )
                                    }
                                )
                            }
                            if (ownedTreasures.isNotEmpty()) {
                                item {
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                            Text(bagTxt(lang, "الكنوز والآثار النادرة", "Rare Treasures & Relics", "Trésors Rares"), style = MaterialTheme.typography.titleSmall, color = HazardAmber, fontWeight = FontWeight.Bold)
                                            ownedTreasures.forEach { t ->
                                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                    Text(t.title(lang), color = Color.White, style = MaterialTheme.typography.bodySmall)
                                                    Text("x${profile.treasureCount(t)}", color = HazardAmber, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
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

            // Right pane: Live 3D Character + Equipped Backpack Preview, 4-Tier Switcher, and Crafting Bench
            LazyColumn(
                modifier = Modifier
                    .weight(0.82f)
                    .fillMaxHeight(),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, SignalCyan.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    bagTxt(lang, "معاينة الحقيبة 3D", "3D Backpack Preview", "Aperçu 3D du Sac"),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = SignalCyan,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    previewTier.title(lang),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = HazardAmber,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(142.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, EmeraldBio.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                            ) {
                                CharacterPreviewSurface(
                                    characterPreset = profile.characterPreset(),
                                    equippedWeapon = profile.weaponEnum(),
                                    zombieType = null,
                                    animState = PreviewAnimState.IDLE,
                                    backpackTier = previewTier,
                                    modifier = Modifier.fillMaxSize().testTag("inventory_3d_backpack_preview")
                                )
                                Surface(
                                    color = ObsidianNight.copy(alpha = 0.78f),
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier.align(Alignment.BottomStart).padding(6.dp)
                                ) {
                                    Text(
                                        "T${previewTier.tier} • ${previewTier.capacity} ${bagTxt(lang, "خانة", "slots", "cases")} • ${previewTier.maxWeightKg.toInt()}kg",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            // 6-Tier Backpack visual inspector & direct upgrade grid
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                BackpackTier.entries.chunked(3).forEach { tierRow ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        tierRow.forEach { bp ->
                                            val isEquipped = profile.backpack() == bp
                                            val isOwned = profile.backpackTier.toInt() >= bp.tier
                                            val isSelected = previewTier == bp
                                            Surface(
                                                onClick = { previewTier = bp },
                                                color = when {
                                                    isSelected -> SignalCyan.copy(alpha = 0.25f)
                                                    isEquipped -> EmeraldBio.copy(alpha = 0.16f)
                                                    else -> ObsidianNight.copy(alpha = 0.6f)
                                                },
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp)
                                                    .border(
                                                        1.dp,
                                                        when {
                                                            isSelected -> SignalCyan
                                                            isEquipped -> EmeraldBio
                                                            else -> Color.Gray.copy(alpha = 0.35f)
                                                        },
                                                        RoundedCornerShape(8.dp)
                                                    )
                                                    .testTag("backpack_tier_chip_${bp.tier}")
                                            ) {
                                                Column(
                                                    modifier = Modifier.fillMaxSize().padding(horizontal = 3.dp, vertical = 2.dp),
                                                    verticalArrangement = Arrangement.Center,
                                                    horizontalAlignment = Alignment.CenterHorizontally
                                                ) {
                                                    Text(
                                                        "T${bp.tier} • ${bp.capacity}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (isOwned) EmeraldBio else Color.White,
                                                        maxLines = 1
                                                    )
                                                    Text(
                                                        "${bp.maxWeightKg.toInt()}kg",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = HazardAmber,
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            if (previewTier.tier > profile.backpackTier.toInt()) {
                                val canAfford = profile.cash >= previewTier.price
                                Button(
                                    onClick = { onBuyBackpack(previewTier) },
                                    enabled = canAfford,
                                    colors = ButtonDefaults.buttonColors(containerColor = HazardAmber, contentColor = ObsidianNight),
                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("inventory_upgrade_backpack_button")
                                ) {
                                    Text(
                                        bagTxt(
                                            lang,
                                            "ترقية إلى ${previewTier.nameAr} (${previewTier.price}$)",
                                            "Upgrade to ${previewTier.nameEn} ($${previewTier.price})",
                                            "Améliorer vers ${previewTier.nameFr} ($${previewTier.price})"
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Hardware, null, tint = SignalCyan)
                        Text(
                            bagTxt(lang, "طاولة التصنيع", "Crafting Bench", "Atelier"),
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                items(CraftRecipeId.entries) { recipe ->
                    val canCraft = profile.scrap >= recipe.scrapCost &&
                        profile.gunpowder >= recipe.gunpowderCost &&
                        profile.herbs >= recipe.herbCost &&
                        profile.electronics >= recipe.electronicsCost
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                if (canCraft) SignalCyan.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outline,
                                RoundedCornerShape(12.dp)
                            )
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(recipe.title(lang), style = MaterialTheme.typography.bodyMedium, color = Color.White, fontWeight = FontWeight.SemiBold)
                                Text(recipe.reward(lang), style = MaterialTheme.typography.labelSmall, color = EmeraldBio)
                                Text(
                                    buildString {
                                        if (recipe.scrapCost > 0) append("${bagTxt(lang, "خردة", "Scrap", "Fer")}:${recipe.scrapCost} ")
                                        if (recipe.gunpowderCost > 0) append("${bagTxt(lang, "بارود", "Powd", "Pdr")}:${recipe.gunpowderCost} ")
                                        if (recipe.herbCost > 0) append("${bagTxt(lang, "أعشاب", "Herb", "Hrb")}:${recipe.herbCost} ")
                                        if (recipe.electronicsCost > 0) append("${bagTxt(lang, "تقنية", "Tech", "Tech")}:${recipe.electronicsCost}")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Button(
                                onClick = { onCraft(recipe) },
                                enabled = canCraft,
                                colors = ButtonDefaults.buttonColors(containerColor = SignalCyan, contentColor = ObsidianNight),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier.height(48.dp).testTag("craft_${recipe.name.lowercase()}")
                            ) {
                                Icon(Icons.Default.Build, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(3.dp))
                                Text(bagTxt(lang, "اصنع", "Craft", "Créer"), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }

        // Floating dragged weapon indicator
        val dw = draggingWeapon
        if (dw != null) {
            val localPos = dragPointerRoot - rootOrigin
            Surface(
                color = SignalCyan,
                shape = RoundedCornerShape(10.dp),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .zIndex(50f)
                    .offset { IntOffset((localPos.x - 60f).roundToInt(), (localPos.y - 36f).roundToInt()) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Image(
                        painterResource(AssetIcons.weapon(dw)),
                        dw.title(lang),
                        modifier = Modifier.size(width = 30.dp, height = 18.dp),
                        contentScale = ContentScale.Fit
                    )
                    Text(dw.title(lang), color = ObsidianNight, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        // Split / Drop Quantity Dialog
        qtyDialog?.let { req ->
            var qty by remember(req) { mutableIntStateOf((req.maxQty / 2).coerceAtLeast(1)) }
            AlertDialog(
                onDismissRequest = { qtyDialog = null },
                containerColor = com.example.ui.theme.BunkerCardHigh,
                titleContentColor = Color.White,
                textContentColor = Color.White,
                title = { Text(req.title, fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(req.subtitle, style = MaterialTheme.typography.bodySmall)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(onClick = { qty = (qty - 1).coerceAtLeast(1) }, modifier = Modifier.height(48.dp)) {
                                Icon(Icons.Default.Remove, contentDescription = "-")
                            }
                            Text("$qty / ${req.maxQty}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            OutlinedButton(onClick = { qty = (qty + 1).coerceAtMost(req.maxQty) }, modifier = Modifier.height(48.dp)) {
                                Icon(Icons.Default.Add, contentDescription = "+")
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { qty = (req.maxQty / 2).coerceAtLeast(1) }, modifier = Modifier.weight(1f).height(48.dp)) { Text("50%") }
                            OutlinedButton(onClick = { qty = req.maxQty }, modifier = Modifier.weight(1f).height(48.dp)) { Text(bagTxt(lang, "الكل", "Max", "Max")) }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            req.onConfirm(qty)
                            qtyDialog = null
                        },
                        modifier = Modifier.height(48.dp).testTag("qty_dialog_confirm")
                    ) {
                        Text(if (req.isSplit) bagTxt(lang, "تقسيم", "Split", "Diviser") else bagTxt(lang, "إسقاط", "Drop", "Jeter"))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { qtyDialog = null }, modifier = Modifier.height(48.dp)) {
                        Text(bagTxt(lang, "إلغاء", "Cancel", "Annuler"))
                    }
                }
            )
        }
    }
}
