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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
    onCraft: (CraftRecipeId) -> Unit
) {
    val lang = profile.languageEnum()
    val isAr = lang == AppLanguage.AR
    val used = profile.usedBackpackSlots()
    val cap = profile.backpack().capacity
    val ratio = (used.toFloat() / cap.coerceAtLeast(1)).coerceIn(0f, 1f)
    val ownedTreasures = TreasureId.entries.filter { profile.treasureCount(it) > 0 }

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
                            color = if (ratio > 0.85f) AlertCrimson else EmeraldBio,
                            trackColor = ObsidianNight
                        )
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
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            if (isAr) "الأسلحة والذخيرة" else "Weapons & Ammo",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        WeaponId.entries.filter { profile.ownsWeapon(it) }.forEach { w ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Image(painterResource(AssetIcons.weapon(w)), w.title(lang), modifier = Modifier.size(width = 40.dp, height = 24.dp), contentScale = ContentScale.Fit)
                                    Text(w.title(lang), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                                }
                                Text(
                                    "${profile.ammoFor(w)} ${if (isAr) "طلقة" else "rds"}",
                                    color = SignalCyan,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    if (isAr) "قطع التصنيع" else "Crafting Materials",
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
