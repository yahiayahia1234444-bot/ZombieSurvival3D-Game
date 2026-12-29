package com.example.ui.screens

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.data.WorldMetaStore
import com.example.game.model.AppLanguage
import com.example.game.model.GraphicsTier
import com.example.game.model.PlayerProfile
import com.example.game.model.ShelterRoom
import com.example.game.model.SurvivorGender
import com.example.game.model.WorldMetaCatalog
import com.example.game.model.ZoneId
import com.example.ui.components.HomeAnimatedBackdrop
import com.example.ui.theme.CashGold
import com.example.ui.theme.EmeraldBio
import com.example.ui.theme.GemPurple
import com.example.ui.theme.HazardAmber
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.SignalCyan
import com.example.viewmodel.MainTab

@Composable
fun HomeScreen(
    profile: PlayerProfile,
    canClaimDaily: Boolean,
    offlineMode: Boolean = false,
    animatedBgEnabled: Boolean = true,
    graphicsTier: GraphicsTier = GraphicsTier.STANDARD,
    onClaimDaily: () -> Unit,
    onPlayCurrentStage: () -> Unit,
    onEnterLastDawn: () -> Unit = {},
    onNavigateTab: (MainTab) -> Unit
) {
    val lang = profile.languageEnum()
    val isAr = lang == AppLanguage.AR
    val currentStage = profile.highestStage.toInt()
    val nextZone = ZoneId.forStage(currentStage)
    val avatarRes = if (profile.genderEnum() == SurvivorGender.BOY) R.drawable.img_char_boy_1797803489348 else R.drawable.img_char_girl_1797803488613
    val context = LocalContext.current
    val metaStore = remember(context) { WorldMetaStore(context) }
    var shelterState by remember(profile.userId) { mutableStateOf(metaStore.load(profile.userId)) }
    var showWorldDialog by remember { mutableStateOf(false) }
    val activeEvent = remember { WorldMetaCatalog.activeEvent() }
    val totalEarnedPts = (profile.clearedStages.size + (profile.totalKills.toInt() / 25)).coerceAtLeast(1)
    val spentPts = ShelterRoom.entries.sumOf { shelterState.levelOf(it) - 1 }
    val availablePts = (totalEarnedPts - spentPts).coerceAtLeast(0)

    if (showWorldDialog) {
        WorldMetaDialog(
            isAr = isAr,
            highestStage = currentStage,
            activeEventTitle = if (isAr) activeEvent.titleAr else activeEvent.titleEn,
            activeEventDesc = if (isAr) activeEvent.descAr else activeEvent.descEn,
            activeEventMult = activeEvent.rewardMultiplier,
            activeEventZone = if (isAr) activeEvent.targetZone.nameAr else activeEvent.targetZone.nameEn,
            shelterState = shelterState,
            availablePoints = availablePts,
            onUpgradeRoom = { room ->
                val lvl = shelterState.levelOf(room)
                if (lvl < room.maxLevel && availablePts >= 1) {
                    val updated = shelterState.copy(
                        roomLevels = shelterState.roomLevels.toMutableMap().apply { put(room, lvl + 1) }
                    )
                    shelterState = updated
                    metaStore.save(profile.userId, updated)
                }
            },
            onDismiss = { showWorldDialog = false }
        )
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianNight)
            .padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Left/Main Column: Hero Banner + Daily Reward
        Column(
            modifier = Modifier.weight(1.2f),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
            ) {
                HomeAnimatedBackdrop(
                    enabled = animatedBgEnabled,
                    graphicsTier = graphicsTier,
                    modifier = Modifier.fillMaxSize()
                )
                Column(
                    modifier = Modifier.align(Alignment.BottomStart).padding(16.dp).fillMaxWidth()
                ) {
                    Text(
                        text = "ZOMBIE SURVIVAL 3D",
                        style = MaterialTheme.typography.headlineLarge,
                        color = Color.White
                    )
                    Text(
                        text = if (isAr) {
                            "المرحلة $currentStage/400 • ${nextZone.nameAr}" + if (offlineMode) " • بدون إنترنت" else ""
                        } else {
                            "Stage $currentStage/400 • ${nextZone.nameEn}" + if (offlineMode) " • Offline" else ""
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = HazardAmber
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onPlayCurrentStage,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldBio, contentColor = ObsidianNight),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(50.dp).testTag("play_stage_button")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isAr) "الطور الأصلي ($currentStage)" else "Classic ($currentStage)",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1
                            )
                        }
                        Button(
                            onClick = onEnterLastDawn,
                            colors = ButtonDefaults.buttonColors(containerColor = HazardAmber, contentColor = ObsidianNight),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1.1f).height(50.dp).testTag("enter_last_dawn_button")
                        ) {
                            Icon(Icons.Default.Public, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isAr) "THE LAST DAWN • عالم مفتوح" else "THE LAST DAWN • Open World",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (canClaimDaily) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
                    .clickable(enabled = canClaimDaily, onClick = onClaimDaily)
                    .testTag("daily_reward_card")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier.size(40.dp).clip(CircleShape).background(HazardAmber.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.CardGiftcard, contentDescription = null, tint = HazardAmber)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isAr) "المكافأة اليومية (${profile.dailyStreak} أيام)" else "Daily Reward (${profile.dailyStreak}d)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (canClaimDaily) {
                                if (isAr) "اضغط لاستلام النقود والجواهر!" else "Tap to claim cash & gems!"
                            } else {
                                if (isAr) "تم استلامها اليوم" else "Claimed today"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (canClaimDaily) {
                        Surface(color = HazardAmber, shape = RoundedCornerShape(10.dp)) {
                            Text(
                                text = if (isAr) "استلام" else "Claim",
                                style = MaterialTheme.typography.labelMedium,
                                color = ObsidianNight,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, SignalCyan.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                    .clickable { showWorldDialog = true }
                    .testTag("world_shelter_card")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.Public, contentDescription = null, tint = SignalCyan, modifier = Modifier.size(22.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isAr) "الحدث: ${activeEvent.titleAr} (${activeEvent.rewardMultiplier})"
                            else "Event: ${activeEvent.titleEn} (${activeEvent.rewardMultiplier})",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            maxLines = 1
                        )
                        Text(
                            text = if (isAr) "الملجأ ${shelterState.totalLevel()}/${shelterState.maxTotalLevel()} • نقاط متاحة: $availablePts"
                            else "Shelter ${shelterState.totalLevel()}/${shelterState.maxTotalLevel()} • Pts: $availablePts",
                            style = MaterialTheme.typography.bodySmall,
                            color = EmeraldBio,
                            maxLines = 1
                        )
                    }
                    Text(
                        text = if (isAr) "فتح" else "Open",
                        style = MaterialTheme.typography.labelMedium,
                        color = SignalCyan
                    )
                }
            }
        }

        // Right/Secondary Column: Currency + Survivor Card + 2x2 Quick Grid
        Column(
            modifier = Modifier.weight(0.95f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CurrencyPill(Icons.Default.MonetizationOn, "${profile.cash}", CashGold, Modifier.weight(1f))
                CurrencyPill(Icons.Default.Diamond, "${profile.gems}", GemPurple, Modifier.weight(1f))
                CurrencyPill(Icons.Default.Map, if (isAr) "م $currentStage" else "STG $currentStage", EmeraldBio, Modifier.weight(1f))
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().clickable { onNavigateTab(MainTab.STAGES) }
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Image(
                        painter = painterResource(avatarRes),
                        contentDescription = "Selected character portrait",
                        modifier = Modifier.size(54.dp).clip(RoundedCornerShape(12.dp)).border(1.5.dp, EmeraldBio, RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Crop
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "${profile.genderEnum().label(lang)} • ${profile.weaponEnum().title(lang)}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val used = profile.usedBackpackSlots()
                        val cap = profile.backpack().capacity
                        Text(
                            text = if (isAr) "الحقيبة: $used/$cap • القتلى: ${profile.totalKills}" else "Bag: $used/$cap • Kills: ${profile.totalKills}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LinearProgressIndicator(
                            progress = { (used.toFloat() / cap.coerceAtLeast(1)).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(4.dp)),
                            color = EmeraldBio,
                            trackColor = ObsidianNight
                        )
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickTile(
                    title = if (isAr) "المتجر والتطوير" else "Shop & Upgrades",
                    subtitle = if (isAr) "10 أسلحة" else "10 Weapons",
                    icon = Icons.Default.Storefront,
                    accent = HazardAmber,
                    modifier = Modifier.weight(1f).testTag("home_shop_tile")
                ) { onNavigateTab(MainTab.SHOP) }

                QuickTile(
                    title = if (isAr) "الحقيبة والتصنيع" else "Bag & Craft",
                    subtitle = if (isAr) "ذخيرة وعلاج" else "Ammo & Meds",
                    icon = Icons.Default.Backpack,
                    accent = SignalCyan,
                    modifier = Modifier.weight(1f).testTag("home_inventory_tile")
                ) { onNavigateTab(MainTab.INVENTORY) }
            }
            Row(modifier = Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickTile(
                    title = if (isAr) "أونلاين" else "Online",
                    subtitle = if (isAr) "Co-op & PvP" else "Co-op & PvP",
                    icon = Icons.Default.Groups,
                    accent = EmeraldBio,
                    modifier = Modifier.weight(1f).testTag("home_online_tile")
                ) { onNavigateTab(MainTab.ONLINE) }

                QuickTile(
                    title = if (isAr) "الإنجازات" else "Achievements",
                    subtitle = "${profile.achievements.size}/${com.example.game.model.GameCatalog.achievements.size}",
                    icon = Icons.Default.Verified,
                    accent = GemPurple,
                    modifier = Modifier.weight(1f).testTag("home_settings_tile")
                ) { onNavigateTab(MainTab.SETTINGS) }
            }
        }
    }
}

@Composable
private fun CurrencyPill(icon: ImageVector, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(value, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
        }
    }
}

@Composable
private fun QuickTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .border(1.dp, accent.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(26.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun WorldMetaDialog(
    isAr: Boolean,
    highestStage: Int,
    activeEventTitle: String,
    activeEventDesc: String,
    activeEventMult: String,
    activeEventZone: String,
    shelterState: com.example.game.model.ShelterState,
    availablePoints: Int,
    onUpgradeRoom: (ShelterRoom) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedSection by remember { mutableIntStateOf(0) }
    val survivors = remember(highestStage) { WorldMetaCatalog.unlockedSurvivors(highestStage) }
    val intel = remember(highestStage) { WorldMetaCatalog.unlockedIntel(highestStage) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, SignalCyan.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (isAr) "الأحداث والملجأ والناجون" else "Events, Shelter & Intel",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.height(40.dp)) {
                        Text(if (isAr) "إغلاق" else "Close", style = MaterialTheme.typography.labelSmall)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val tabs = if (isAr) listOf("الملجأ", "الحدث", "الناجون", "الأرشيف") else listOf("Shelter", "Event", "Allies", "Intel")
                    tabs.forEachIndexed { idx, label ->
                        FilterChip(
                            selected = selectedSection == idx,
                            onClick = { selectedSection = idx },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().height(190.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when (selectedSection) {
                        0 -> {
                            item {
                                Text(
                                    if (isAr) "نقاط التطوير المتاحة (من المراحل والقتلى): $availablePoints"
                                    else "Available Shelter Points (from stages & kills): $availablePoints",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = HazardAmber
                                )
                            }
                            items(ShelterRoom.entries.size) { idx ->
                                val room = ShelterRoom.entries[idx]
                                val lvl = shelterState.levelOf(room)
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                "${if (isAr) room.titleAr else room.titleEn} (Lv.$lvl/${room.maxLevel})",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = Color.White
                                            )
                                            Text(
                                                if (isAr) room.effectAr else room.effectEn,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Button(
                                            onClick = { onUpgradeRoom(room) },
                                            enabled = lvl < room.maxLevel && availablePoints >= 1,
                                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldBio, contentColor = ObsidianNight),
                                            modifier = Modifier.height(44.dp).testTag("upgrade_shelter_${room.name.lowercase()}")
                                        ) {
                                            Text(
                                                if (lvl >= room.maxLevel) "MAX" else "+1",
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        1 -> item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("$activeEventTitle ($activeEventMult)", style = MaterialTheme.typography.titleSmall, color = HazardAmber, fontWeight = FontWeight.Bold)
                                    Text(activeEventDesc, style = MaterialTheme.typography.bodySmall, color = Color.White)
                                    Text(
                                        if (isAr) "المنطقة المستهدفة: $activeEventZone (تتغير كل 6 ساعات)"
                                        else "Target Zone: $activeEventZone (rotates every 6h)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldBio
                                    )
                                }
                            }
                        }
                        2 -> items(WorldMetaCatalog.survivors.size) { idx ->
                            val s = WorldMetaCatalog.survivors[idx]
                            val rescued = survivors.contains(s)
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(if (isAr) s.nameAr else s.nameEn, color = if (rescued) EmeraldBio else Color.White, style = MaterialTheme.typography.labelLarge)
                                        Text(if (isAr) s.roleAr else s.roleEn, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                                    }
                                    Text(
                                        if (rescued) (if (isAr) "تم إنقاذه" else "Rescued")
                                        else (if (isAr) "مرحلة ${s.unlockStage}" else "Stage ${s.unlockStage}"),
                                        color = if (rescued) EmeraldBio else HazardAmber,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                        else -> items(WorldMetaCatalog.intelEntries.size) { idx ->
                            val entry = WorldMetaCatalog.intelEntries[idx]
                            val unlocked = intel.contains(entry)
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        if (unlocked) (if (isAr) entry.titleAr else entry.titleEn)
                                        else (if (isAr) "ملف سري (مرحلة ${entry.unlockStage})" else "Locked File (Stage ${entry.unlockStage})"),
                                        color = if (unlocked) SignalCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                    if (unlocked) {
                                        Text(if (isAr) entry.bodyAr else entry.bodyEn, color = Color.White, style = MaterialTheme.typography.bodySmall)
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

