package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Upgrade
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.model.AppLanguage
import com.example.game.model.BackpackTier
import com.example.game.model.EquipmentCategory
import com.example.game.model.EquipmentId
import com.example.game.model.GameCatalog
import com.example.game.model.PlayerProfile
import com.example.game.model.TreasureId
import com.example.game.model.UpgradeStat
import com.example.game.model.WeaponCategory
import com.example.game.model.WeaponId
import com.example.ui.AssetIcons
import com.example.ui.theme.CashGold
import com.example.ui.theme.EmeraldBio
import com.example.ui.theme.GemPurple
import com.example.ui.theme.HazardAmber
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.SignalCyan

@Composable
fun ShopAndUpgradeScreen(
    profile: PlayerProfile,
    onBuyWeapon: (WeaponId, Boolean) -> Unit,
    onEquipWeapon: (WeaponId) -> Unit,
    onUpgradeStat: (WeaponId, UpgradeStat) -> Unit,
    onBuyBackpack: (BackpackTier) -> Unit,
    onBuyMedkit: () -> Unit,
    onBuyGrenade: () -> Unit,
    onBuyAmmo: (WeaponId) -> Unit,
    onSellGem: () -> Unit,
    onSellTreasure: (TreasureId) -> Unit,
    onBuyEquipment: (EquipmentId) -> Unit = {},
    onEquipEquipment: (EquipmentId) -> Unit = {},
    purchaseInProgress: Boolean = false,
    onRestorePurchases: () -> Unit = {}
) {
    val lang = profile.languageEnum()
    val isAr = lang == AppLanguage.AR
    var selectedCategory by remember { mutableStateOf<WeaponCategory?>(null) }
    val filteredWeapons = remember(selectedCategory) {
        if (selectedCategory == null) WeaponId.entries
        else WeaponId.entries.filter { it.category == selectedCategory }
    }
    val weaponRows = filteredWeapons.chunked(2)
    val weaponCategories = remember {
        listOf(
            WeaponCategory.PISTOL,
            WeaponCategory.SMG,
            WeaponCategory.ASSAULT_RIFLE,
            WeaponCategory.SNIPER,
            WeaponCategory.SHOTGUN,
            WeaponCategory.HEAVY,
            WeaponCategory.SPECIAL
        )
    }
    val equipmentRows = remember { EquipmentId.entries.chunked(2) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianNight),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Balance Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (isAr) "المتجر وتطوير الأسلحة" else "Shop & Upgrades",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (profile.playerId.isNotBlank()) {
                        Surface(
                            color = SignalCyan.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.border(1.dp, SignalCyan.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                        ) {
                            Text(
                                "ID: ${profile.playerId}",
                                style = MaterialTheme.typography.labelSmall,
                                color = SignalCyan,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onRestorePurchases,
                        enabled = !purchaseInProgress,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.height(48.dp).testTag("restore_purchases_button")
                    ) {
                        Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            if (isAr) "استعادة المشتريات" else "Restore Purchases",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1
                        )
                    }
                    Surface(
                        color = CashGold.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.border(1.dp, CashGold.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Image(painterResource(R.drawable.ic_item_cash), null, modifier = Modifier.size(18.dp), contentScale = ContentScale.Fit)
                            Spacer(Modifier.width(4.dp))
                            Text("${profile.cash}", style = MaterialTheme.typography.labelLarge, color = CashGold)
                        }
                    }
                    Surface(
                        color = GemPurple.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.border(1.dp, GemPurple.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Diamond, null, tint = GemPurple, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("${profile.gems}", style = MaterialTheme.typography.labelLarge, color = GemPurple)
                        }
                    }
                }
            }
        }

        // Top compact horizontal row: Special Offer + Quick Supplies
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!profile.ownsWeapon(GameCatalog.specialOfferWeapon)) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1.1f)
                            .border(1.5.dp, HazardAmber, RoundedCornerShape(14.dp))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(Icons.Default.LocalOffer, null, tint = HazardAmber, modifier = Modifier.size(16.dp))
                                    Text(
                                        if (isAr) "عرض خاص محدود!" else "Special Offer!",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = HazardAmber
                                    )
                                }
                                Text(
                                    "${GameCatalog.specialOfferWeapon.title(lang)} — ${GameCatalog.SPECIAL_OFFER_DISCOUNT_PRICE}$ (${if (isAr) "بدلاً من" else "was"} ${GameCatalog.specialOfferWeapon.price}$)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White,
                                    maxLines = 1
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = { onBuyWeapon(GameCatalog.specialOfferWeapon, true) },
                                enabled = !purchaseInProgress,
                                colors = ButtonDefaults.buttonColors(containerColor = HazardAmber, contentColor = ObsidianNight),
                                modifier = Modifier.height(48.dp).testTag("buy_special_offer_button")
                            ) {
                                Text(if (isAr) "شراء" else "Buy")
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SupplyButton(
                        if (isAr) "علاج +1\n${GameCatalog.MEDKIT_PRICE}$" else "Medkit +1\n$${GameCatalog.MEDKIT_PRICE}",
                        R.drawable.ic_item_medkit,
                        EmeraldBio,
                        Modifier.weight(1f),
                        enabled = !purchaseInProgress,
                        onClick = onBuyMedkit
                    )
                    SupplyButton(
                        if (isAr) "قنبلة +1\n${GameCatalog.GRENADE_PRICE}$" else "Grenade +1\n$${GameCatalog.GRENADE_PRICE}",
                        R.drawable.ic_item_grenade,
                        HazardAmber,
                        Modifier.weight(1f),
                        enabled = !purchaseInProgress,
                        onClick = onBuyGrenade
                    )
                    SupplyButton(
                        if (isAr) "ذخيرة\n${GameCatalog.AMMO_BUNDLE_PRICE}$" else "Ammo\n$${GameCatalog.AMMO_BUNDLE_PRICE}",
                        R.drawable.ic_item_ammo,
                        SignalCyan,
                        Modifier.weight(1f),
                        enabled = !purchaseInProgress
                    ) {
                        onBuyAmmo(profile.weaponEnum())
                    }
                }
            }
        }

        // 50 Weapons with Category Filter Chips + 4 independent upgrades each
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    if (isAr) "الترسانة (${filteredWeapons.size}/${WeaponId.entries.size}) والتطوير"
                    else "Arsenal (${filteredWeapons.size}/${WeaponId.entries.size}) & Upgrades",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    item {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { selectedCategory = null },
                            label = { Text(if (isAr) "الكل (${WeaponId.entries.size})" else "All (${WeaponId.entries.size})") },
                            modifier = Modifier.testTag("weapon_filter_all")
                        )
                    }
                    items(weaponCategories) { cat ->
                        val count = WeaponId.entries.count { it.category == cat }
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text("${cat.label(lang)} ($count)") },
                            modifier = Modifier.testTag("weapon_filter_${cat.name.lowercase()}")
                        )
                    }
                }
            }
        }

        items(weaponRows, key = { pair -> pair.joinToString("_") { it.name } }) { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEach { weapon ->
                    WeaponShopCard(
                        weapon = weapon,
                        profile = profile,
                        lang = lang,
                        purchaseInProgress = purchaseInProgress,
                        modifier = Modifier.weight(1f),
                        onBuyWeapon = onBuyWeapon,
                        onEquipWeapon = onEquipWeapon,
                        onUpgradeStat = onUpgradeStat
                    )
                }
                if (pair.size == 1) {
                    Box(modifier = Modifier.weight(1f))
                }
            }
        }

        // Advanced Equipment Catalog (8 categories, real combat bonuses)
        item {
            Text(
                if (isAr) "المعدات والدروع (${EquipmentId.entries.size})" else "Gear & Armor (${EquipmentId.entries.size})",
                style = MaterialTheme.typography.titleMedium,
                color = SignalCyan,
                fontWeight = FontWeight.Bold
            )
        }

        items(equipmentRows, key = { pair -> "eq_" + pair.joinToString("_") { it.name } }) { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEach { item ->
                    EquipmentShopCard(
                        item = item,
                        profile = profile,
                        lang = lang,
                        purchaseInProgress = purchaseInProgress,
                        modifier = Modifier.weight(1f),
                        onBuy = { onBuyEquipment(item) },
                        onEquip = { onEquipEquipment(item) }
                    )
                }
                if (pair.size == 1) {
                    Box(modifier = Modifier.weight(1f))
                }
            }
        }

        // 2-column row: Backpacks (4 Tiers) & Sell Gems / Treasures
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1.1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        if (isAr) "الحقائب الأربع" else "Backpacks (4 Tiers)",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    BackpackTier.entries.chunked(2).forEach { bpRow ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            bpRow.forEach { bp ->
                                val owned = profile.backpackTier.toInt() >= bp.tier
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Image(
                                            painter = painterResource(R.drawable.ic_item_backpack),
                                            contentDescription = bp.title(lang),
                                            modifier = Modifier.size(32.dp).clip(RoundedCornerShape(6.dp)),
                                            contentScale = ContentScale.Fit
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(bp.title(lang), style = MaterialTheme.typography.labelLarge, color = Color.White, maxLines = 1)
                                            Text(
                                                if (isAr) "السعة: ${bp.capacity} • ${bp.maxWeightKg.toInt()} كجم" else "Cap: ${bp.capacity} • ${bp.maxWeightKg.toInt()} kg",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (owned) {
                                            Text(if (isAr) "مملوكة" else "Owned", color = EmeraldBio, style = MaterialTheme.typography.labelSmall)
                                        } else {
                                            Button(
                                                onClick = { onBuyBackpack(bp) },
                                                enabled = !purchaseInProgress,
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = HazardAmber, contentColor = ObsidianNight),
                                                modifier = Modifier.height(48.dp)
                                            ) {
                                                Text("${bp.price}$", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(0.9f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        if (isAr) "بيع الجواهر والكنوز" else "Sell Gems & Treasures",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    if (isAr) "جواهر نادرة (${profile.gems})" else "Rare Gems (${profile.gems})",
                                    color = Color.White,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Button(
                                    onClick = onSellGem,
                                    enabled = profile.gems > 0,
                                    colors = ButtonDefaults.buttonColors(containerColor = GemPurple, contentColor = Color.White),
                                    modifier = Modifier.height(48.dp).testTag("sell_gem_button")
                                ) {
                                    Text(if (isAr) "بيع +${GameCatalog.GEM_SELL_PRICE}$" else "Sell +$${GameCatalog.GEM_SELL_PRICE}")
                                }
                            }
                            TreasureId.entries.forEach { t ->
                                val cnt = profile.treasureCount(t)
                                if (cnt > 0) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "${t.title(lang)} (x$cnt)",
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        OutlinedButton(
                                            onClick = { onSellTreasure(t) },
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Text(if (isAr) "بيع +${t.sellPrice}$" else "Sell +$${t.sellPrice}")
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
private fun WeaponShopCard(
    weapon: WeaponId,
    profile: PlayerProfile,
    lang: AppLanguage,
    purchaseInProgress: Boolean = false,
    modifier: Modifier = Modifier,
    onBuyWeapon: (WeaponId, Boolean) -> Unit,
    onEquipWeapon: (WeaponId) -> Unit,
    onUpgradeStat: (WeaponId, UpgradeStat) -> Unit
) {
    val isAr = lang == AppLanguage.AR
    val owned = profile.ownsWeapon(weapon)
    val equipped = profile.weaponEnum() == weapon
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.border(
            if (equipped) 1.5.dp else 1.dp,
            if (equipped) EmeraldBio else MaterialTheme.colorScheme.outline,
            RoundedCornerShape(14.dp)
        )
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(AssetIcons.weapon(weapon)),
                    contentDescription = weapon.title(lang),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(width = 72.dp, height = 46.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(ObsidianNight.copy(alpha = 0.72f))
                        .padding(3.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        weapon.title(lang),
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Text(
                        weapon.description(lang),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Spacer(Modifier.height(3.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(
                            if (isAr) "ضرر:${weapon.baseDamage.toInt()}" else "DMG:${weapon.baseDamage.toInt()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = HazardAmber
                        )
                        Text(
                            if (isAr) "سرعة:${"%.1f".format(weapon.baseFireRate)}" else "ROF:${"%.1f".format(weapon.baseFireRate)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = SignalCyan
                        )
                        Text(
                            if (isAr) "ارتداد:${"%.1f".format(weapon.recoilPitch)}" else "REC:${"%.1f".format(weapon.recoilPitch)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldBio
                        )
                    }
                }
                Spacer(Modifier.width(6.dp))
                if (owned) {
                    if (equipped) {
                        Surface(
                            color = EmeraldBio.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                if (isAr) "مجهز" else "Equipped",
                                color = EmeraldBio,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                    } else {
                        OutlinedButton(
                            onClick = { onEquipWeapon(weapon) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier.height(48.dp).testTag("equip_${weapon.name.lowercase()}")
                        ) {
                            Text(if (isAr) "تجهيز" else "Equip", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                } else {
                    Button(
                        onClick = { onBuyWeapon(weapon, false) },
                        enabled = !purchaseInProgress,
                        colors = ButtonDefaults.buttonColors(containerColor = HazardAmber, contentColor = ObsidianNight),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.height(48.dp).testTag("buy_${weapon.name.lowercase()}")
                    ) {
                        Text("${weapon.price}$", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            if (owned) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    UpgradeStat.entries.forEach { stat ->
                        val lvl = profile.upgradeLevel(weapon, stat)
                        val max = lvl >= UpgradeStat.MAX_LEVEL
                        val cost = weapon.upgradeCost(lvl)
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    stat.label(lang),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                                Text("Lv.$lvl", style = MaterialTheme.typography.labelSmall, color = EmeraldBio)
                                Button(
                                    onClick = { onUpgradeStat(weapon, stat) },
                                    enabled = !max && !purchaseInProgress,
                                    contentPadding = PaddingValues(horizontal = 2.dp, vertical = 0.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldBio, contentColor = ObsidianNight),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("upgrade_${weapon.name.lowercase()}_${stat.name.lowercase()}")
                                ) {
                                    Icon(Icons.Default.Upgrade, null, modifier = Modifier.size(12.dp))
                                    Text(if (max) "MAX" else "$cost$", style = MaterialTheme.typography.labelSmall, maxLines = 1)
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
private fun SupplyButton(label: String, iconRes: Int, accent: Color, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(containerColor = accent.copy(alpha = 0.2f), contentColor = accent),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .height(54.dp)
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Image(
                painter = painterResource(iconRes),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(28.dp).clip(RoundedCornerShape(6.dp))
            )
            Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 2)
        }
    }
}

@Composable
private fun EquipmentShopCard(
    item: EquipmentId,
    profile: PlayerProfile,
    lang: AppLanguage,
    purchaseInProgress: Boolean = false,
    modifier: Modifier = Modifier,
    onBuy: () -> Unit,
    onEquip: () -> Unit
) {
    val isAr = lang == AppLanguage.AR
    val owned = profile.ownsEquipment(item)
    val isSlotItem = item.category == EquipmentCategory.HELMET ||
        item.category == EquipmentCategory.ARMOR ||
        item.category == EquipmentCategory.UTILITY
    val equipped = when (item.category) {
        EquipmentCategory.HELMET -> profile.equippedHelmet == item.name
        EquipmentCategory.ARMOR -> profile.equippedArmor == item.name
        EquipmentCategory.UTILITY -> profile.equippedUtility == item.name
        else -> owned
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.border(
            if (equipped) 1.5.dp else 1.dp,
            if (equipped) SignalCyan else MaterialTheme.colorScheme.outline,
            RoundedCornerShape(14.dp)
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Image(
                painter = painterResource(AssetIcons.equipment(item)),
                contentDescription = item.title(lang),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(ObsidianNight.copy(alpha = 0.72f))
                    .padding(4.dp)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(item.title(lang), style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(item.category.label(lang), style = MaterialTheme.typography.labelSmall, color = SignalCyan, maxLines = 1)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (item.maxHpBonus > 0f) {
                        Text("+${item.maxHpBonus.toInt()} HP", style = MaterialTheme.typography.labelSmall, color = EmeraldBio)
                    }
                    if (item.damageReductionPct > 0f) {
                        Text("-${(item.damageReductionPct * 100).toInt()}% DMG", style = MaterialTheme.typography.labelSmall, color = HazardAmber)
                    }
                    if (item.speedBonusPct > 0f) {
                        Text("+${(item.speedBonusPct * 100).toInt()}% SPD", style = MaterialTheme.typography.labelSmall, color = SignalCyan)
                    }
                    if (item.reloadBonusPct > 0f) {
                        Text("+${(item.reloadBonusPct * 100).toInt()}% RLD", style = MaterialTheme.typography.labelSmall, color = GemPurple)
                    }
                    if (item.bagBonus > 0) {
                        Text("+${item.bagBonus} BAG", style = MaterialTheme.typography.labelSmall, color = CashGold)
                    }
                }
            }
            if (!owned) {
                Button(
                    onClick = onBuy,
                    enabled = !purchaseInProgress,
                    colors = ButtonDefaults.buttonColors(containerColor = HazardAmber, contentColor = ObsidianNight),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier.height(48.dp).testTag("buy_eq_${item.name.lowercase()}")
                ) {
                    Text("${item.price}$", style = MaterialTheme.typography.labelSmall)
                }
            } else if (equipped) {
                Surface(color = SignalCyan.copy(alpha = 0.2f), shape = RoundedCornerShape(8.dp)) {
                    Text(
                        if (isAr) "نشط" else "Active",
                        color = SignalCyan,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
            } else if (isSlotItem) {
                OutlinedButton(
                    onClick = onEquip,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier.height(48.dp).testTag("equip_eq_${item.name.lowercase()}")
                ) {
                    Text(if (isAr) "تجهيز" else "Equip", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}
