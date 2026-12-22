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
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.model.AppLanguage
import com.example.game.model.PlayerProfile
import com.example.game.model.SurvivorGender
import com.example.game.model.ZoneId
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
    onClaimDaily: () -> Unit,
    onPlayCurrentStage: () -> Unit,
    onNavigateTab: (MainTab) -> Unit
) {
    val lang = profile.languageEnum()
    val isAr = lang == AppLanguage.AR
    val currentStage = profile.highestStage.toInt()
    val nextZone = ZoneId.forStage(currentStage)
    val avatarRes = if (profile.genderEnum() == SurvivorGender.BOY) R.drawable.img_char_boy_1797803489348 else R.drawable.img_char_girl_1797803488613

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
                Image(
                    painter = painterResource(id = R.drawable.img_hero_survival_1797803489731),
                    contentDescription = "Survival Banner",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0x220A0F0E), Color(0xAA0A0F0E), Color(0xEE0A0F0E))
                            )
                        )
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
                    Button(
                        onClick = onPlayCurrentStage,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldBio, contentColor = ObsidianNight),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("play_stage_button")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isAr) "ابدأ المرحلة $currentStage (3D)" else "Play Stage $currentStage (3D)",
                            style = MaterialTheme.typography.labelLarge
                        )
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
