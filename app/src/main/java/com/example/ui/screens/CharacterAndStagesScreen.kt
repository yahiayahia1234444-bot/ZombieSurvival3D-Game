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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import com.example.game.model.CampaignCatalog
import com.example.game.model.ChapterId
import com.example.game.model.CharacterPreset
import com.example.game.model.PlayerProfile
import com.example.game.model.StageObjectiveType
import com.example.game.model.ZoneId
import com.example.ui.AssetIcons
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.EmeraldBio
import com.example.ui.theme.HazardAmber
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.SignalCyan

@Composable
fun CharacterAndStagesScreen(
    profile: PlayerProfile,
    onSelectCharacter: (CharacterPreset) -> Unit,
    onStartStage: (Int) -> Unit
) {
    val lang = profile.languageEnum()
    val isAr = lang == AppLanguage.AR
    var selectedChapter by remember {
        mutableStateOf(ChapterId.forStage(profile.highestStage.toInt()))
    }
    val chapterStages = remember(selectedChapter) {
        CampaignCatalog.stagesInChapter(selectedChapter)
    }
    val clearedInChapter = chapterStages.count { profile.isStageCleared(it.stageNumber) }
    val zoneCount = ZoneId.entries.size

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianNight)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Left column: World Panorama + Boy/Girl Selection + 8 Open-World Zones
        LazyColumn(
            modifier = Modifier
                .weight(0.95f)
                .fillMaxHeight(),
            contentPadding = PaddingValues(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp)
                        .clip(RoundedCornerShape(14.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_world_banner_1797803492159),
                        contentDescription = "Open world zones panorama",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0x990A0F0E))
                            .padding(10.dp),
                        contentAlignment = Alignment.BottomStart
                    ) {
                        Column {
                            Text(
                                if (isAr) "8 فصول • 400 مرحلة • $zoneCount منطقة" else "8 Chapters • 400 Stages • $zoneCount Zones",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                if (isAr) "زعيم كل 5 مراحل + زعيم فصل • إعادة اللعب = 0 مكافآت" else "Boss every 5 stages + Chapter boss • Replay = 0 rewards",
                                style = MaterialTheme.typography.bodySmall,
                                color = HazardAmber,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            item {
                Text(
                    if (isAr) "اختر شخصيتك (عسكري / مدني)" else "Choose Survivor (Military / Civilian)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(6.dp))
                val activePreset = profile.characterPreset()
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(CharacterPreset.entries) { preset ->
                        CharacterPresetCard(
                            preset = preset,
                            selected = activePreset == preset,
                            lang = lang,
                            modifier = Modifier.testTag("select_char_${preset.name.lowercase()}")
                        ) { onSelectCharacter(preset) }
                    }
                }
            }

            item {
                Text(
                    if (isAr) "مناطق العالم المفتوح ($zoneCount)" else "Open World Zones ($zoneCount)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ZoneId.entries) { zone ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .size(width = 168.dp, height = 88.dp)
                                .border(
                                    1.dp,
                                    Color(zone.accentColor[0], zone.accentColor[1], zone.accentColor[2], 0.55f),
                                    RoundedCornerShape(12.dp)
                                )
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize().padding(9.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    zone.title(lang),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                                Text(
                                    zone.description(lang),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                                Text(
                                    if (isAr) "عدو: ${zone.biomeEnemyName(lang)}" else "Enemy: ${zone.biomeEnemyName(lang)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(zone.accentColor[0], zone.accentColor[1], zone.accentColor[2]),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // Right column: 8-Chapter Selector + 50-Stage List per Chapter (400 total)
        LazyColumn(
            modifier = Modifier
                .weight(1.1f)
                .fillMaxHeight(),
            contentPadding = PaddingValues(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        if (isAr) "الفصول (8 فصول • 400 مرحلة)" else "Chapters (8 Chapters • 400 Stages)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(ChapterId.entries) { ch ->
                            val chCleared = CampaignCatalog.stagesInChapter(ch).count { profile.isStageCleared(it.stageNumber) }
                            FilterChip(
                                selected = selectedChapter == ch,
                                onClick = { selectedChapter = ch },
                                modifier = Modifier.testTag("chapter_chip_${ch.number}"),
                                label = {
                                    Text(
                                        if (isAr) "ف${ch.number} ($chCleared/50)" else "Ch.${ch.number} ($chCleared/50)",
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                }
                            )
                        }
                    }
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, SignalCyan.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    if (isAr) "الفصل ${selectedChapter.number}: ${selectedChapter.titleAr}"
                                    else "Chapter ${selectedChapter.number}: ${selectedChapter.titleEn}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = SignalCyan,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                                Text(
                                    "$clearedInChapter / 50",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldBio,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                selectedChapter.story(lang),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2
                            )
                            Text(
                                if (isAr) "زعيم الفصل (${selectedChapter.endStage}): ${selectedChapter.boss.nameAr} • المراحل ${selectedChapter.startStage}-${selectedChapter.endStage}"
                                else "Chapter Boss (${selectedChapter.endStage}): ${selectedChapter.boss.nameEn} • Stages ${selectedChapter.startStage}-${selectedChapter.endStage}",
                                style = MaterialTheme.typography.labelSmall,
                                color = AlertCrimson,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            items(chapterStages, key = { it.stageNumber }) { st ->
                val stage = st.stageNumber
                val unlocked = profile.isStageUnlocked(stage)
                val cleared = profile.isStageCleared(stage)
                val isBoss = st.isBossStage
                val boss = st.bossArchetype
                val badgeColor = when {
                    st.isChapterBoss -> AlertCrimson
                    st.isMidBoss -> HazardAmber
                    st.objectiveType == StageObjectiveType.RESCUE || st.objectiveType == StageObjectiveType.PROTECT -> SignalCyan
                    else -> EmeraldBio
                }

                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = when {
                            st.isChapterBoss && unlocked -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                            isBoss && unlocked -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
                            unlocked -> MaterialTheme.colorScheme.surfaceVariant
                            else -> MaterialTheme.colorScheme.surface
                        }
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            if (isBoss) badgeColor.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outline,
                            RoundedCornerShape(12.dp)
                        )
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = if (isBoss) badgeColor else if (cleared) EmeraldBio else MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(9.dp),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    "$stage",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (cleared || isBoss) ObsidianNight else Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    st.title(lang),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (isBoss) badgeColor else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                                if (cleared) Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = EmeraldBio,
                                    modifier = Modifier.size(15.dp)
                                )
                                if (isBoss && !cleared) Icon(
                                    Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = HazardAmber,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            Text(
                                "${st.objectiveDesc(lang)} • ${st.zone.title(lang)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                            Text(
                                if (cleared) {
                                    if (isAr) "إعادة - 0 مكافآت" else "Replay - 0 rewards"
                                } else {
                                    val rewardSuffix = if (st.rewardGems > 0) " • +${st.rewardGems} 💎" else ""
                                    val bossTag = if (boss != null) (if (isAr) " • زعيم" else " • Boss") else ""
                                    "+${st.rewardCash}$ $rewardSuffix$bossTag"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (cleared) MaterialTheme.colorScheme.onSurfaceVariant else HazardAmber,
                                maxLines = 1
                            )
                        }
                        if (unlocked) {
                            Button(
                                onClick = { onStartStage(stage) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (cleared) MaterialTheme.colorScheme.secondaryContainer else EmeraldBio,
                                    contentColor = if (cleared) HazardAmber else ObsidianNight
                                ),
                                shape = RoundedCornerShape(9.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                modifier = Modifier.height(48.dp).testTag("stage_${stage}_play")
                            ) {
                                Icon(
                                    if (cleared) Icons.Default.Replay else Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    if (cleared) (if (isAr) "إعادة" else "Replay") else (if (isAr) "العب" else "Play"),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        } else {
                            Icon(
                                Icons.Default.Lock,
                                contentDescription = "Locked",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(end = 8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CharacterPresetCard(
    preset: CharacterPreset,
    selected: Boolean,
    lang: AppLanguage,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val isAr = lang == AppLanguage.AR
    val roleTint = if (preset.isMilitary) HazardAmber else Color(0xFF7CD4B2)
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
            .size(width = 118.dp, height = 148.dp)
            .border(
                if (selected) 2.5.dp else 1.dp,
                if (selected) EmeraldBio else MaterialTheme.colorScheme.outline,
                RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize().padding(7.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(78.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(preset.outfitColorHex).copy(alpha = 0.35f)),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(AssetIcons.characterPortrait(preset)),
                    contentDescription = preset.label(lang),
                    modifier = Modifier.fillMaxSize(),
                    contentScale = if (preset == CharacterPreset.FARES_TACTICAL || preset == CharacterPreset.SALMA_SURVIVOR) ContentScale.Crop else ContentScale.Fit
                )
            }
            Text(
                text = preset.label(lang),
                style = MaterialTheme.typography.titleSmall,
                color = if (selected) EmeraldBio else MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Surface(
                color = roleTint.copy(alpha = 0.18f),
                shape = RoundedCornerShape(6.dp)
            ) {
                Text(
                    text = preset.role(lang),
                    style = MaterialTheme.typography.labelSmall,
                    color = roleTint,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
            Text(
                text = if (selected) (if (isAr) "مختار" else "Active") else (if (isAr) "اختيار" else "Pick"),
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) EmeraldBio else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
