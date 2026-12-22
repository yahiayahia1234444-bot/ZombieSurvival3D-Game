package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.model.AppLanguage
import com.example.game.model.CraftRecipeId
import com.example.game.model.EquipmentCategory
import com.example.game.model.EquipmentId
import com.example.game.model.PlayerProfile
import com.example.game.model.TreasureId
import com.example.game.model.WeaponId
import com.example.ui.AssetIcons
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.EmeraldBio
import com.example.ui.theme.GemPurple
import com.example.ui.theme.HazardAmber
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.SignalCyan

@Composable
fun InventoryAndCraftScreen(
    profile: PlayerProfile,
    onCraft: (CraftRecipeId) -> Unit,
    onEquipWeaponInSlot: (WeaponId, Int) -> Unit = { _, _ -> },
    onSwapWeaponSlot: () -> Unit = {},
    onDiscardItem: (String, Int) -> Unit = { _, _ -> },
    onEquipEquipment: (EquipmentId) -> Unit = {}
) {
    val lang = profile.languageEnum()
    val isAr = lang == AppLanguage.AR
    val used = profile.usedBackpackSlots()
    val cap = profile.effectiveBackpackCapacity()
    val isOverCapacity = profile.isBackpackOverCapacity()
    val ratio = (used.toFloat() / cap.coerceAtLeast(1)).coerceIn(0f, 1f)
    val ownedTreasures = TreasureId.entries.filter { profile.treasureCount(it) > 0 }
    val slot1 = profile.slotWeapon(1)
    val slot2 = profile.slotWeapon(2)

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianNight)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Left column: Backpack Capacity + Contents + Weapons & Ammo + Materials + Treasures
        LazyColumn(
            modifier = Modifier
                .weight(1.05f)
                .fillMaxHeight(),
            contentPadding = PaddingValues(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Text(
                    if (isAr) "الحقيبة والمحتويات" else "Inventory",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Image(painterResource(R.drawable.ic_item_backpack), null, modifier = Modifier.size(30.dp).clip(RoundedCornerShape(6.dp)), contentScale = ContentScale.Fit)
                                Text(profile.backpack().title(lang), style = MaterialTheme.typography.titleSmall, color = Color.White)
                            }
                            Text(
                                "$used / $cap",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (ratio > 0.85f) AlertCrimson else EmeraldBio
                            )
                        }
                        LinearProgressIndicator(
                            progress = { ratio },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = if (isOverCapacity || ratio > 0.85f) AlertCrimson else EmeraldBio,
                            trackColor = ObsidianNight
                        )
                    }
                }
            }

            if (isOverCapacity) {
                item {
                    Surface(
                        color = AlertCrimson.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.5.dp, AlertCrimson, RoundedCornerShape(12.dp))
                            .testTag("backpack_overflow_warning")
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = AlertCrimson)
                            Text(
                                if (isAr) "تحذير: الحقيبة تجاوزت السعة ($used/$cap)! لن يتم حذف أي عنصر تلقائياً. تخلص من بعض العناصر أو رقِّ الحقيبة لجمع غنائم جديدة."
                                else "Warning: Backpack over capacity ($used/$cap)! No items are auto-deleted. Discard items or upgrade your bag before looting more.",
                                color = Color.White,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }

            // Strict 2-Weapon Loadout Panel
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, SignalCyan.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    if (isAr) "سلاحا القتال (خانتان فقط)" else "Combat Loadout (2 Slots Max)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = SignalCyan,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    if (isAr) "لا يمكن تجهيز سلاح ثالث في نفس الوقت" else "Cannot equip a 3rd weapon simultaneously",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            OutlinedButton(
                                onClick = onSwapWeaponSlot,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier.height(48.dp).testTag("swap_weapon_slot_button")
                            ) {
                                Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isAr) "تبديل" else "Swap", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LoadoutSlotBox(
                                slotNumber = 1,
                                weapon = slot1,
                                active = profile.activeSlot == 1,
                                lang = lang,
                                modifier = Modifier.weight(1f)
                            )
                            LoadoutSlotBox(
                                slotNumber = 2,
                                weapon = slot2,
                                active = profile.activeSlot == 2,
                                lang = lang,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatChip(if (isAr) "العلاج" else "Medkits", "${profile.medkits}", EmeraldBio, Modifier.weight(1f), R.drawable.ic_item_medkit)
                    StatChip(if (isAr) "القنابل" else "Grenades", "${profile.grenades}", HazardAmber, Modifier.weight(1f), R.drawable.ic_item_grenade)
                    StatChip(if (isAr) "الجواهر" else "Gems", "${profile.gems}", GemPurple, Modifier.weight(1f), R.drawable.ic_item_treasure)
                }
            }

            item {
                val ownedGear = EquipmentId.entries.filter { profile.ownsEquipment(it) }
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, EmeraldBio.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            if (isAr) "المعدات والدروع المفعّلة" else "Active Gear & Armor Bonuses",
                            style = MaterialTheme.typography.titleSmall,
                            color = EmeraldBio,
                            fontWeight = FontWeight.Bold
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatChip("HP+", "${profile.equipmentMaxHpBonus().toInt()}", EmeraldBio, Modifier.weight(1f))
                            StatChip(if (isAr) "حماية" else "DR%", "${(profile.equipmentDamageReduction() * 100).toInt()}%", HazardAmber, Modifier.weight(1f))
                            StatChip(if (isAr) "سرعة" else "SPD%", "${(profile.equipmentSpeedBonus() * 100).toInt()}%", SignalCyan, Modifier.weight(1f))
                            StatChip(if (isAr) "تلقيم" else "RLD%", "${(profile.equipmentReloadBonus() * 100).toInt()}%", GemPurple, Modifier.weight(1f))
                        }
                        if (ownedGear.isEmpty()) {
                            Text(
                                if (isAr) "اشترِ الخوذ والدروع والمعدات من المتجر لتعزيز النجاة." else "Buy helmets, armor & gear in Shop to boost survival.",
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
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "${eq.title(lang)} • ${eq.category.label(lang)}",
                                        color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (active) {
                                        Text(if (isAr) "نشط" else "Active", color = EmeraldBio, style = MaterialTheme.typography.labelSmall)
                                    } else if (isSlot) {
                                        OutlinedButton(
                                            onClick = { onEquipEquipment(eq) },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Text(if (isAr) "تجهيز" else "Equip", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            if (isAr) "الأسلحة المملوكة والتجهيز" else "Owned Weapons & Loadout",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        WeaponId.entries.filter { profile.ownsWeapon(it) }.forEach { w ->
                            val inSlot1 = slot1 == w
                            val inSlot2 = slot2 == w
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Image(
                                        painterResource(AssetIcons.weapon(w)),
                                        w.title(lang),
                                        modifier = Modifier.size(width = 36.dp, height = 22.dp),
                                        contentScale = ContentScale.Fit
                                    )
                                    Column {
                                        Text(w.title(lang), color = Color.White, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                                        Text(
                                            "${w.rarity.label(lang)} • ${profile.ammoFor(w)} ${if (isAr) "طلقة" else "rds"}",
                                            color = Color(w.rarity.colorHex),
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Button(
                                        onClick = { onEquipWeaponInSlot(w, 1) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (inSlot1) EmeraldBio else MaterialTheme.colorScheme.surfaceContainerHigh,
                                            contentColor = if (inSlot1) ObsidianNight else Color.White
                                        ),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                        modifier = Modifier.height(48.dp).testTag("equip_${w.name.lowercase()}_slot1")
                                    ) {
                                        Text(if (isAr) "خ1" else "S1", style = MaterialTheme.typography.labelSmall)
                                    }
                                    Button(
                                        onClick = { onEquipWeaponInSlot(w, 2) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (inSlot2) SignalCyan else MaterialTheme.colorScheme.surfaceContainerHigh,
                                            contentColor = if (inSlot2) ObsidianNight else Color.White
                                        ),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                        modifier = Modifier.height(48.dp).testTag("equip_${w.name.lowercase()}_slot2")
                                    ) {
                                        Text(if (isAr) "خ2" else "S2", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    if (isAr) "قطع التصنيع (اضغط -1 للتخلص)" else "Materials & Discard (-1)",
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(5.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatChip(if (isAr) "خردة" else "Scrap", "${profile.scrap}", Color.LightGray, Modifier.weight(1f), R.drawable.ic_item_scrap)
                    StatChip(if (isAr) "بارود" else "Powder", "${profile.gunpowder}", HazardAmber, Modifier.weight(1f), R.drawable.ic_item_ammo)
                    StatChip(if (isAr) "أعشاب" else "Herbs", "${profile.herbs}", EmeraldBio, Modifier.weight(1f), R.drawable.ic_item_medkit)
                    StatChip(if (isAr) "إلكترونيات" else "Tech", "${profile.electronics}", SignalCyan, Modifier.weight(1f), R.drawable.ic_item_rare_parts)
                }
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DiscardMiniButton(if (isAr) "علاج" else "Med", "MEDKIT", profile.medkits > 0, Modifier.weight(1f), onDiscardItem)
                    DiscardMiniButton(if (isAr) "قنبلة" else "Gren", "GRENADE", profile.grenades > 0, Modifier.weight(1f), onDiscardItem)
                    DiscardMiniButton(if (isAr) "خردة" else "Scrap", "SCRAP", profile.scrap > 0, Modifier.weight(1f), onDiscardItem)
                    DiscardMiniButton(if (isAr) "بارود" else "Powd", "GUNPOWDER", profile.gunpowder > 0, Modifier.weight(1f), onDiscardItem)
                    DiscardMiniButton(if (isAr) "أعشاب" else "Herb", "HERBS", profile.herbs > 0, Modifier.weight(1f), onDiscardItem)
                    DiscardMiniButton(if (isAr) "تقنية" else "Tech", "ELECTRONICS", profile.electronics > 0, Modifier.weight(1f), onDiscardItem)
                }
            }

            if (ownedTreasures.isNotEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(if (isAr) "الكنوز النادرة" else "Rare Treasures", style = MaterialTheme.typography.titleSmall, color = HazardAmber)
                            ownedTreasures.forEach { t ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(t.title(lang), color = Color.White, style = MaterialTheme.typography.bodySmall)
                                    Text("x${profile.treasureCount(t)}", color = HazardAmber, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Right column: Crafting Bench Recipes
        LazyColumn(
            modifier = Modifier
                .weight(0.95f)
                .fillMaxHeight(),
            contentPadding = PaddingValues(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Text(
                    if (isAr) "طاولة التصنيع" else "Crafting Bench",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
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
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(recipe.title(lang), style = MaterialTheme.typography.titleSmall, color = Color.White)
                            Text(recipe.reward(lang), style = MaterialTheme.typography.bodySmall, color = EmeraldBio)
                            Text(
                                buildString {
                                    if (recipe.scrapCost > 0) append("${if (isAr) "خردة" else "Scrap"}:${recipe.scrapCost} ")
                                    if (recipe.gunpowderCost > 0) append("${if (isAr) "بارود" else "Powder"}:${recipe.gunpowderCost} ")
                                    if (recipe.herbCost > 0) append("${if (isAr) "أعشاب" else "Herbs"}:${recipe.herbCost} ")
                                    if (recipe.electronicsCost > 0) append("${if (isAr) "تقنية" else "Tech"}:${recipe.electronicsCost}")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = { onCraft(recipe) },
                            enabled = canCraft,
                            colors = ButtonDefaults.buttonColors(containerColor = SignalCyan, contentColor = ObsidianNight),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier.height(48.dp).testTag("craft_${recipe.name.lowercase()}")
                        ) {
                            Icon(Icons.Default.Build, null)
                            Text(if (isAr) "اصنع" else "Craft")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatChip(label: String, value: String, color: Color, modifier: Modifier = Modifier, iconRes: Int? = null) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier.border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
    ) {
        Column(
            modifier = Modifier.padding(6.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (iconRes != null) {
                Image(
                    painter = painterResource(iconRes),
                    contentDescription = label,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(22.dp).clip(RoundedCornerShape(4.dp))
                )
            }
            Text(value, style = MaterialTheme.typography.titleSmall, color = color, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
private fun LoadoutSlotBox(
    slotNumber: Int,
    weapon: WeaponId?,
    active: Boolean,
    lang: AppLanguage,
    modifier: Modifier = Modifier
) {
    val isAr = lang == AppLanguage.AR
    Surface(
        color = if (active) EmeraldBio.copy(alpha = 0.16f) else ObsidianNight.copy(alpha = 0.65f),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier.border(
            width = if (active) 2.dp else 1.dp,
            color = if (active) EmeraldBio else MaterialTheme.colorScheme.outline,
            shape = RoundedCornerShape(10.dp)
        )
    ) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                if (isAr) "الخانة $slotNumber" + (if (active) " (نشط)" else "") else "Slot $slotNumber" + (if (active) " (Active)" else ""),
                style = MaterialTheme.typography.labelSmall,
                color = if (active) EmeraldBio else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            if (weapon != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Image(
                        painterResource(AssetIcons.weapon(weapon)),
                        weapon.title(lang),
                        modifier = Modifier.size(width = 34.dp, height = 20.dp),
                        contentScale = ContentScale.Fit
                    )
                    Text(
                        weapon.title(lang),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White,
                        maxLines = 1
                    )
                }
            } else {
                Text(
                    if (isAr) "فارغة" else "Empty",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun DiscardMiniButton(
    label: String,
    key: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onDiscard: (String, Int) -> Unit
) {
    OutlinedButton(
        onClick = { onDiscard(key, 1) },
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = 2.dp, vertical = 0.dp),
        modifier = modifier.height(48.dp).testTag("discard_${key.lowercase()}")
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Default.DeleteOutline, contentDescription = label, modifier = Modifier.size(14.dp), tint = if (enabled) AlertCrimson else Color.Gray)
            Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
    }
}

