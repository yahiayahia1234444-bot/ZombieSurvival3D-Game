package com.example.lastdawn.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.game.model.GraphicsTier
import com.example.lastdawn.data.LastDawnSaveData
import com.example.lastdawn.model.DialogueChoiceDef
import com.example.lastdawn.model.LastDawnQuestCategory
import com.example.lastdawn.model.LastDawnSkill
import com.example.lastdawn.model.LastDawnStoryCatalog
import com.example.lastdawn.model.LastDawnSurvivalCatalog
import com.example.lastdawn.model.LastDawnWeather
import com.example.lastdawn.model.LastDawnWorldBounds
import com.example.lastdawn.model.LastDawnWorldCatalog
import com.example.lastdawn.model.NpcDef
import com.example.lastdawn.model.QuestStatus
import com.example.lastdawn.model.SettlementFacility
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.BunkerCard
import com.example.ui.theme.BunkerOutline
import com.example.ui.theme.EmeraldBio
import com.example.ui.theme.GemPurple
import com.example.ui.theme.HazardAmber
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.SignalCyan

@Composable
fun LastDawnModalShell(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            color = ObsidianNight.copy(alpha = 0.96f),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.88f)
                .border(1.dp, BunkerOutline, RoundedCornerShape(18.dp))
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = HazardAmber,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("ld_panel_close")) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) { content() }
            }
        }
    }
}

/** Real Fog-of-War interactive map covering the connected valley inside 300,000 × 300,000 coordinates. */
@Composable
fun LastDawnMapPanel(
    save: LastDawnSaveData,
    isAr: Boolean,
    onReturnHome: () -> Unit,
    onDismiss: () -> Unit
) {
    LastDawnModalShell(
        title = if (isAr) "خريطة العالم المفتوح (300,000×300,000 — ${save.discoveredRegions.size}/${LastDawnWorldCatalog.allRegions.size} مكتشف)"
        else "Open World Map (300,000×300,000 — ${save.discoveredRegions.size}/${LastDawnWorldCatalog.allRegions.size} Discovered)",
        onDismiss = onDismiss
    ) {
        Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier
                    .weight(1.35f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF0A1214))
                    .border(1.dp, BunkerOutline, RoundedCornerShape(14.dp))
            ) {
                Canvas(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                    val ox = LastDawnWorldBounds.ORIGIN_X
                    val oz = LastDawnWorldBounds.ORIGIN_Z
                    val span = 840f
                    fun toScreen(wx: Float, wz: Float): Offset {
                        val sx = ((wx - ox) / span + 0.5f) * size.width
                        val sy = ((wz - oz) / span + 0.5f) * size.height
                        return Offset(sx.coerceIn(0f, size.width), sy.coerceIn(0f, size.height))
                    }
                    // Water bodies (river & Crystal Lake)
                    LastDawnWorldCatalog.waterBodies.forEach { wb ->
                        val tl = toScreen(wb.centerX - wb.width * 0.5f, wb.centerZ - wb.depth * 0.5f)
                        val br = toScreen(wb.centerX + wb.width * 0.5f, wb.centerZ + wb.depth * 0.5f)
                        drawRect(
                            color = Color(0xFF1A6A8C).copy(alpha = 0.52f),
                            topLeft = tl,
                            size = androidx.compose.ui.geometry.Size((br.x - tl.x).coerceAtLeast(6f), (br.y - tl.y).coerceAtLeast(6f))
                        )
                    }
                    // Roads
                    LastDawnWorldCatalog.roads.forEach { rd ->
                        drawLine(Color(0xFF546368), toScreen(rd.x1, rd.z1), toScreen(rd.x2, rd.z2), strokeWidth = 5f)
                    }
                    // Bridges
                    LastDawnWorldCatalog.bridges.forEach { br ->
                        drawLine(HazardAmber, toScreen(br.x1, br.z1), toScreen(br.x2, br.z2), strokeWidth = 7f)
                    }
                    // Tunnels
                    LastDawnWorldCatalog.tunnels.forEach { tn ->
                        drawCircle(SignalCyan, 5f, toScreen(tn.worldX, tn.worldZ))
                    }
                    // All 22 Regions (fog-of-war veiled if undiscovered!)
                    LastDawnWorldCatalog.allRegions.forEach { reg ->
                        val c = toScreen(reg.centerX, reg.centerZ)
                        val rPx = (reg.radius / span) * size.minDimension
                        val found = reg.id in save.discoveredRegions
                        drawCircle(
                            color = if (!found) Color(0xFF1F262A).copy(alpha = 0.85f)
                            else when (reg.dangerLevel) {
                                1 -> EmeraldBio.copy(alpha = 0.30f)
                                2 -> SignalCyan.copy(alpha = 0.30f)
                                3 -> HazardAmber.copy(alpha = 0.32f)
                                else -> AlertCrimson.copy(alpha = 0.35f)
                            },
                            radius = rPx.coerceAtLeast(18f),
                            center = c
                        )
                        drawCircle(
                            color = if (found) Color.White.copy(alpha = 0.85f) else Color.Gray.copy(alpha = 0.45f),
                            radius = 5f,
                            center = c
                        )
                    }
                    // Enterable buildings
                    LastDawnWorldCatalog.buildings.forEach { b ->
                        val found = b.regionId in save.discoveredRegions
                        if (found) {
                            drawCircle(Color(0xFF34D399), 3.5f, toScreen(b.worldX, b.worldZ))
                        }
                    }
                    // Active Event
                    save.activeEvent?.let { ev ->
                        drawCircle(HazardAmber, 9f, toScreen(ev.worldX, ev.worldZ))
                    }
                    // Secrets (only once discovered!)
                    LastDawnStoryCatalog.secrets.filter { it.id in save.discoveredSecrets }.forEach { sec ->
                        drawCircle(GemPurple, 6f, toScreen(sec.worldX, sec.worldZ))
                    }
                    // Player marker
                    drawCircle(Color.Cyan, 8.5f, toScreen(save.worldX, save.worldZ))
                }
                Text(
                    text = if (isAr) "القطاع ${LastDawnWorldBounds.sectorX(save.worldX)},${LastDawnWorldBounds.sectorZ(save.worldZ)} • X:${save.worldX.toInt()} Z:${save.worldZ.toInt()}"
                    else "Sector ${LastDawnWorldBounds.sectorX(save.worldX)},${LastDawnWorldBounds.sectorZ(save.worldZ)} • X:${save.worldX.toInt()} Z:${save.worldZ.toInt()}",
                    color = SignalCyan,
                    fontSize = 11.sp,
                    modifier = Modifier.align(Alignment.BottomStart).padding(10.dp)
                )
            }

            Column(modifier = Modifier.weight(0.95f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(LastDawnWorldCatalog.allRegions) { r ->
                        val found = r.id in save.discoveredRegions
                        val ownerId = save.territoryControl[r.id]
                        val ownerName = ownerId?.let { id -> LastDawnStoryCatalog.factionById(id)?.let { if (isAr) it.nameAr else it.nameEn } }
                        Card(colors = CardDefaults.cardColors(containerColor = BunkerCard)) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = if (found) (if (isAr) r.nameAr else r.nameEn) else (if (isAr) "منطقة غير مكتشفة" else "Undiscovered Region"),
                                        color = if (found) Color.White else Color.Gray,
                                        style = MaterialTheme.typography.labelLarge,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text("Lv.${r.dangerLevel}", color = if (r.dangerLevel >= 4) AlertCrimson else HazardAmber, fontSize = 11.sp)
                                }
                                if (found) {
                                    if (ownerName != null) {
                                        Text(if (isAr) "السيطرة: $ownerName" else "Control: $ownerName", color = SignalCyan, fontSize = 10.sp)
                                    }
                                    Text(if (isAr) r.descAr else r.descEn, color = Color.LightGray, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
                Button(
                    onClick = { onReturnHome(); onDismiss() },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldBio, contentColor = ObsidianNight),
                    modifier = Modifier.fillMaxWidth().testTag("ld_fast_travel_home")
                ) {
                    Text(if (isAr) "العودة لمستوطنة الفجر الجديد" else "Return to New Dawn Settlement")
                }
            }
        }
    }
}

@Composable
fun LastDawnQuestsPanel(
    save: LastDawnSaveData,
    isAr: Boolean,
    onActivateQuest: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedCat by remember { mutableStateOf<LastDawnQuestCategory?>(null) }
    val visibleQuests = LastDawnStoryCatalog.quests.filter { q ->
        val catMatch = selectedCat == null || q.category == selectedCat
        val secretOk = q.requiredSecretId == null || q.requiredSecretId in save.discoveredSecrets
        catMatch && secretOk
    }
    LastDawnModalShell(
        title = if (isAr) "سجل المهمات (10 فئات — ${save.questStatuses.count { it.value == QuestStatus.COMPLETED }}/${LastDawnStoryCatalog.quests.size} مكتمل)"
        else "Quest Journal (10 Categories — ${save.questStatuses.count { it.value == QuestStatus.COMPLETED }}/${LastDawnStoryCatalog.quests.size} Done)",
        onDismiss = onDismiss
    ) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(selected = selectedCat == null, onClick = { selectedCat = null }, label = { Text(if (isAr) "الكل" else "All") })
                }
                items(LastDawnQuestCategory.entries) { cat ->
                    FilterChip(
                        selected = selectedCat == cat,
                        onClick = { selectedCat = cat },
                        label = { Text(if (isAr) cat.labelAr else cat.labelEn) }
                    )
                }
            }
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(visibleQuests, key = { it.id }) { q ->
                    val status = save.questStatuses[q.id] ?: if (q.prereqQuestId == null) QuestStatus.AVAILABLE else QuestStatus.LOCKED
                    Card(colors = CardDefaults.cardColors(containerColor = BunkerCard)) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = if (isAr) "[${q.category.labelAr}] ${q.titleAr}" else "[${q.category.labelEn}] ${q.titleEn}",
                                    color = if (status == QuestStatus.COMPLETED) EmeraldBio else Color.White,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(status.name, color = if (status == QuestStatus.ACTIVE) HazardAmber else SignalCyan, fontSize = 11.sp)
                            }
                            Text(if (isAr) q.descAr else q.descEn, color = Color.LightGray, fontSize = 12.sp)
                            q.objectives.forEach { obj ->
                                val cur = save.questProgress["${q.id}:${obj.id}"] ?: 0
                                Text("• ${if (isAr) obj.labelAr else obj.labelEn}: $cur/${obj.requiredCount}", color = SignalCyan, fontSize = 11.sp)
                            }
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text("+${q.rewardXp} XP • $${q.rewardCash}", color = HazardAmber, fontSize = 11.sp)
                                if (status == QuestStatus.AVAILABLE) {
                                    OutlinedButton(onClick = { onActivateQuest(q.id) }) {
                                        Text(if (isAr) "تفعيل" else "Track")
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
fun LastDawnBagCraftPanel(
    save: LastDawnSaveData,
    isAr: Boolean,
    onUseItem: (String) -> Unit,
    onCraft: (String) -> Unit,
    onBuyOrEquipWeapon: (String) -> Unit,
    onUpgradeWeapon: (String) -> Unit,
    onUpgradeSkill: (LastDawnSkill) -> Unit,
    onDismiss: () -> Unit
) {
    LastDawnModalShell(
        title = if (isAr) "الحقيبة والتصنيع والأسلحة والمهارات ($${save.cash} • Lv.${save.level} • نقاط مهارة: ${save.skillPoints})"
        else "Bag, Craft, Weapons & Skills ($${save.cash} • Lv.${save.level} • Skill Pts: ${save.skillPoints})",
        onDismiss = onDismiss
    ) {
        Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                item { Text(if (isAr) "المقتنيات والمفاتيح (${save.inventory.values.sum()}/${save.bagCapacity})" else "Items & Keys (${save.inventory.values.sum()}/${save.bagCapacity})", color = SignalCyan, fontWeight = FontWeight.Bold) }
                items(LastDawnSurvivalCatalog.itemMetas.values.toList()) { meta ->
                    val qty = save.inventory[meta.id] ?: 0
                    val usable = meta.id in setOf("medkit", "bandage", "food", "water") && qty > 0
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(BunkerCard).padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${if (isAr) meta.labelAr else meta.labelEn} ×$qty", color = Color.White, modifier = Modifier.weight(1f))
                        if (usable) {
                            OutlinedButton(onClick = { onUseItem(meta.id) }) { Text(if (isAr) "استخدام" else "Use") }
                        }
                    }
                }
                if (save.keysOwned.isNotEmpty()) {
                    item {
                        Text(
                            (if (isAr) "المفاتيح: " else "Keys: ") + save.keysOwned.joinToString(", ") { k ->
                                LastDawnSurvivalCatalog.keyNames[k]?.let { if (isAr) it.first else it.second } ?: k
                            },
                            color = HazardAmber, fontSize = 11.sp
                        )
                    }
                }
                if (save.documentsOwned.isNotEmpty()) {
                    item { Text((if (isAr) "الوثائق المكتشفة: " else "Evidence Docs: ") + save.documentsOwned.size, color = GemPurple, fontSize = 11.sp) }
                }
                item { Spacer(modifier = Modifier.height(6.dp)); Text(if (isAr) "التصنيع" else "Crafting", color = EmeraldBio, fontWeight = FontWeight.Bold) }
                items(LastDawnSurvivalCatalog.recipes) { rec ->
                    Card(colors = CardDefaults.cardColors(containerColor = BunkerCard)) {
                        Row(modifier = Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(if (isAr) rec.labelAr else rec.labelEn, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                Text(rec.inputs.entries.joinToString(" • ") { "${it.key}:${it.value}" }, color = Color.LightGray, fontSize = 11.sp)
                            }
                            OutlinedButton(onClick = { onCraft(rec.id) }) { Text(if (isAr) "صناعة" else "Craft") }
                        }
                    }
                }
            }
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                item { Text(if (isAr) "الأسلحة (3D GLB)" else "Weapons (3D GLB)", color = HazardAmber, fontWeight = FontWeight.Bold) }
                items(LastDawnSurvivalCatalog.weapons) { w ->
                    val owned = w.id in save.ownedWeapons
                    val equipped = save.equippedWeaponId == w.id
                    val lvl = save.weaponUpgrades[w.id] ?: 1
                    Card(colors = CardDefaults.cardColors(containerColor = BunkerCard)) {
                        Row(modifier = Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${if (isAr) w.nameAr else w.nameEn} ${if (owned) "(Lv.$lvl)" else ""}", color = if (equipped) EmeraldBio else Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Text("DMG ${w.damage} • ${if (owned) "Owned" else "$${w.unlockCost}"}", color = Color.LightGray, fontSize = 11.sp)
                            }
                            OutlinedButton(onClick = { onBuyOrEquipWeapon(w.id) }) {
                                Text(if (equipped) (if (isAr) "مُجهّز" else "Active") else if (owned) (if (isAr) "تجهيز" else "Equip") else "$${w.unlockCost}")
                            }
                            if (owned && lvl < 5) {
                                OutlinedButton(onClick = { onUpgradeWeapon(w.id) }) { Text("+") }
                            }
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(6.dp)); Text(if (isAr) "المهارات (نقاط: ${save.skillPoints})" else "Skills (Pts: ${save.skillPoints})", color = SignalCyan, fontWeight = FontWeight.Bold) }
                items(LastDawnSkill.entries) { sk ->
                    val cur = save.skillLevels[sk.name] ?: 1
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(BunkerCard).padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${if (isAr) sk.labelAr else sk.labelEn} Lv.$cur/5", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text(if (isAr) sk.descAr else sk.descEn, color = Color.LightGray, fontSize = 10.sp)
                        }
                        if (save.skillPoints > 0 && cur < 5) {
                            OutlinedButton(onClick = { onUpgradeSkill(sk) }) { Text("+") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LastDawnBaseAndLivingWorldPanel(
    save: LastDawnSaveData,
    isAr: Boolean,
    onUpgradeFacility: (SettlementFacility) -> Unit,
    onDismiss: () -> Unit
) {
    LastDawnModalShell(
        title = if (isAr) "مستوطنة الفجر الجديد • العالم الحي • الأسرار (ناجون: ${save.settlementRescuedCount})"
        else "New Dawn Settlement • Living World • Secrets (Survivors: ${save.settlementRescuedCount})",
        onDismiss = onDismiss
    ) {
        Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LazyColumn(modifier = Modifier.weight(1.1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                item { Text(if (isAr) "تطوير مرافق المستوطنة" else "Settlement Facilities", color = EmeraldBio, fontWeight = FontWeight.Bold) }
                items(SettlementFacility.entries) { fac ->
                    val lvl = save.settlementLevels[fac.id] ?: 1
                    Card(colors = CardDefaults.cardColors(containerColor = BunkerCard)) {
                        Row(modifier = Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${if (isAr) fac.labelAr else fac.labelEn} (Lv.$lvl/${fac.maxLevel})", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                Text(if (isAr) fac.descAr else fac.descEn, color = Color.LightGray, fontSize = 11.sp)
                                if (lvl < fac.maxLevel) {
                                    Text("${fac.baseScrap * lvl} scrap • ${fac.baseWood * lvl} wood • $${fac.baseCash * lvl}", color = HazardAmber, fontSize = 10.sp)
                                }
                            }
                            if (lvl < fac.maxLevel) {
                                OutlinedButton(onClick = { onUpgradeFacility(fac) }) { Text(if (isAr) "تطوير" else "Upgrade") }
                            }
                        }
                    }
                }
            }
            LazyColumn(modifier = Modifier.weight(0.9f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                item { Text("LIVING WORLD", color = SignalCyan, fontWeight = FontWeight.Bold) }
                items(save.livingWorldLog.asReversed().take(12)) { line ->
                    Text("• $line", color = Color.LightGray, fontSize = 11.sp)
                }
                item { Spacer(modifier = Modifier.height(8.dp)); Text("WORLD SECRETS (${save.discoveredSecrets.size}/${LastDawnStoryCatalog.secrets.size})", color = GemPurple, fontWeight = FontWeight.Bold) }
                items(LastDawnStoryCatalog.secrets) { sec ->
                    val found = sec.id in save.discoveredSecrets
                    Card(colors = CardDefaults.cardColors(containerColor = BunkerCard)) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(if (found) Icons.Default.Verified else Icons.Default.Lock, contentDescription = null, tint = if (found) GemPurple else Color.Gray)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (found) (if (isAr) sec.titleAr else sec.titleEn) else (if (isAr) "سر غير مكتشف" else "Hidden Secret"), color = if (found) Color.White else Color.Gray, fontSize = 12.sp)
                            }
                            if (found) Text(if (isAr) sec.loreAr else sec.loreEn, color = Color.LightGray, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LastDawnSocialAndVehiclesPanel(
    save: LastDawnSaveData,
    isAr: Boolean,
    onSelectCompanion: (String?) -> Unit,
    onRefuel: (String) -> Unit,
    onRepair: (String) -> Unit,
    onStoreTrunk: (String, String, Int) -> Unit,
    onDismiss: () -> Unit
) {
    LastDawnModalShell(
        title = if (isAr) "الفصائل والرفاق والمركبات" else "Factions, Companions & Vehicles",
        onDismiss = onDismiss
    ) {
        Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                item { Text(if (isAr) "الفصائل والسمعة" else "Factions & Reputation", color = HazardAmber, fontWeight = FontWeight.Bold) }
                items(LastDawnStoryCatalog.factions) { fac ->
                    val rep = save.factionReps[fac.id] ?: fac.initialReputation
                    Card(colors = CardDefaults.cardColors(containerColor = BunkerCard)) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Text("${fac.emblemSymbol} ${if (isAr) fac.nameAr else fac.nameEn} ($rep)", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Text(if (isAr) fac.ideologyAr else fac.ideologyEn, color = Color.LightGray, fontSize = 10.sp)
                            LinearProgressIndicator(
                                progress = { ((rep + 100f) / 200f).coerceIn(0f, 1f) },
                                color = if (rep >= 0) EmeraldBio else AlertCrimson,
                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                            )
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(6.dp)); Text(if (isAr) "الرفاق" else "Companions", color = SignalCyan, fontWeight = FontWeight.Bold) }
                items(LastDawnStoryCatalog.companions) { c ->
                    val unlocked = c.id in save.unlockedCompanions
                    val active = save.activeCompanionId == c.id
                    val trust = save.companionTrust[c.id] ?: 0
                    Card(colors = CardDefaults.cardColors(containerColor = BunkerCard)) {
                        Row(modifier = Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${if (isAr) c.nameAr else c.nameEn} • ${if (isAr) c.roleAr else c.roleEn}", color = if (active) EmeraldBio else Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                Text("Trust: $trust/100", color = SignalCyan, fontSize = 10.sp)
                            }
                            if (unlocked) {
                                OutlinedButton(onClick = { onSelectCompanion(if (active) null else c.id) }) {
                                    Text(if (active) (if (isAr) "نشط" else "Active") else (if (isAr) "مرافقة" else "Call"))
                                }
                            }
                        }
                    }
                }
            }
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                item { Text(if (isAr) "المركبات والصناديق" else "Vehicles & Trunks", color = EmeraldBio, fontWeight = FontWeight.Bold) }
                items(save.vehicles) { v ->
                    Card(colors = CardDefaults.cardColors(containerColor = BunkerCard)) {
                        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "${if (isAr) v.kind.labelAr else v.kind.labelEn} ${if (!v.unlocked) "🔒" else ""}",
                                color = if (v.unlocked) Color.White else Color.Gray,
                                fontWeight = FontWeight.Bold
                            )
                            Text("Fuel: ${v.fuel.toInt()}/${v.kind.maxFuel.toInt()} • HP: ${v.durability.toInt()}/${v.kind.maxDurability.toInt()} • Trunk: ${v.trunkItems.values.sum()}/${v.kind.trunkCapacity}", color = Color.LightGray, fontSize = 11.sp)
                            if (v.unlocked) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(onClick = { onRefuel(v.id) }) { Text(if (isAr) "تزويد وقود" else "Refuel") }
                                    OutlinedButton(onClick = { onRepair(v.id) }) { Text(if (isAr) "إصلاح" else "Repair") }
                                    OutlinedButton(onClick = { onStoreTrunk(v.id, "scrap", 1) }) { Text(if (isAr) "+خردة" else "+Scrap") }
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
fun LastDawnSettingsPanel(
    tier: GraphicsTier,
    qualityPreset: String,
    dayNightEnabled: Boolean,
    cameraDistance: Float,
    cameraSensitivity: Float,
    cameraAngleMode: Int,
    hudButtonScale: Float,
    hudOpacity: Float,
    hudJoystickScale: Float,
    musicVolume: Float,
    sfxVolume: Float,
    ambientVolume: Float,
    isAr: Boolean,
    onTierChange: (GraphicsTier) -> Unit,
    onPresetChange: (String) -> Unit,
    onDayNightChange: (Boolean) -> Unit,
    onCameraDistanceChange: (Float) -> Unit,
    onCameraSensitivityChange: (Float) -> Unit,
    onCycleCameraAngle: () -> Unit,
    onHudButtonScaleChange: (Float) -> Unit,
    onHudOpacityChange: (Float) -> Unit,
    onHudJoystickScaleChange: (Float) -> Unit,
    onAudioVolumesChange: (Float?, Float?, Float?) -> Unit,
    onWeatherOverride: (LastDawnWeather?) -> Unit,
    onResetSave: () -> Unit,
    onDismiss: () -> Unit
) {
    LastDawnModalShell(title = if (isAr) "إعدادات العالم المفتوح — v2.7.0" else "Open World Settings — v2.7.0", onDismiss = onDismiss) {
        LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Text(if (isAr) "مستوى الرسومات (LOW / MEDIUM / HIGH)" else "Graphics Quality Preset (LOW / MEDIUM / HIGH)", color = HazardAmber, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("LOW" to (if (isAr) "منخفض (LOW)" else "LOW"), "MEDIUM" to (if (isAr) "متوسط (MEDIUM)" else "MEDIUM"), "HIGH" to (if (isAr) "عالي (HIGH)" else "HIGH")).forEach { (key, label) ->
                        FilterChip(
                            selected = qualityPreset.equals(key, ignoreCase = true),
                            onClick = { onPresetChange(key) },
                            label = { Text(label) },
                            modifier = Modifier.testTag("ld_preset_${key.lowercase()}")
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GraphicsTier.entries.forEach { t ->
                        FilterChip(selected = tier == t, onClick = { onTierChange(t) }, label = { Text(if (isAr) t.nameAr else t.nameEn) })
                    }
                }
            }
            item {
                Text(if (isAr) "تخصيص أزرار التحكم والواجهة" else "HUD & Controls Customization", color = SignalCyan, fontWeight = FontWeight.Bold)
                Text(if (isAr) "حجم الأزرار: ${(hudButtonScale * 100).toInt()}%" else "Button Size: ${(hudButtonScale * 100).toInt()}%", color = Color.LightGray, fontSize = 12.sp)
                Slider(value = hudButtonScale, onValueChange = onHudButtonScaleChange, valueRange = 0.75f..1.35f)
                Text(if (isAr) "شفافية الواجهة: ${(hudOpacity * 100).toInt()}%" else "HUD Opacity: ${(hudOpacity * 100).toInt()}%", color = Color.LightGray, fontSize = 12.sp)
                Slider(value = hudOpacity, onValueChange = onHudOpacityChange, valueRange = 0.45f..1.0f)
                Text(if (isAr) "حجم عصا التحكم: ${(hudJoystickScale * 100).toInt()}%" else "Joystick Size: ${(hudJoystickScale * 100).toInt()}%", color = Color.LightGray, fontSize = 12.sp)
                Slider(value = hudJoystickScale, onValueChange = onHudJoystickScaleChange, valueRange = 0.75f..1.35f)
            }
            item {
                Text(if (isAr) "الكاميرا" else "Camera", color = SignalCyan, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val angLabel = when (cameraAngleMode) {
                        0 -> if (isAr) "كتف سينمائي" else "Over-Shoulder"
                        1 -> if (isAr) "منظور قريب" else "Close Combat"
                        else -> if (isAr) "منظور واسع" else "Wide Tactical"
                    }
                    OutlinedButton(onClick = onCycleCameraAngle, modifier = Modifier.testTag("ld_cam_angle_btn")) {
                        Text(if (isAr) "الزاوية: $angLabel" else "Angle: $angLabel")
                    }
                    Text(if (isAr) "ليل/نهار" else "Day/Night", color = Color.White, fontSize = 12.sp)
                    Switch(checked = dayNightEnabled, onCheckedChange = onDayNightChange)
                }
                Text(if (isAr) "بُعد الكاميرا: ${"%.1f".format(cameraDistance)}m" else "Camera Zoom: ${"%.1f".format(cameraDistance)}m", color = Color.LightGray, fontSize = 12.sp)
                Slider(value = cameraDistance, onValueChange = onCameraDistanceChange, valueRange = 3.2f..14.5f)
                Text(if (isAr) "حساسية الدوران: ${"%.2f".format(cameraSensitivity)}" else "Look Sensitivity: ${"%.2f".format(cameraSensitivity)}", color = Color.LightGray, fontSize = 12.sp)
                Slider(value = cameraSensitivity, onValueChange = onCameraSensitivityChange, valueRange = 0.08f..0.55f)
            }
            item {
                Text(if (isAr) "مستويات الصوت" else "Audio Channels", color = EmeraldBio, fontWeight = FontWeight.Bold)
                Text(if (isAr) "الموسيقى: ${(musicVolume * 100).toInt()}%" else "Music: ${(musicVolume * 100).toInt()}%", color = Color.LightGray, fontSize = 12.sp)
                Slider(value = musicVolume, onValueChange = { onAudioVolumesChange(it, null, null) }, valueRange = 0f..1f)
                Text(if (isAr) "المؤثرات: ${(sfxVolume * 100).toInt()}%" else "SFX: ${(sfxVolume * 100).toInt()}%", color = Color.LightGray, fontSize = 12.sp)
                Slider(value = sfxVolume, onValueChange = { onAudioVolumesChange(null, it, null) }, valueRange = 0f..1f)
                Text(if (isAr) "صوت البيئة: ${(ambientVolume * 100).toInt()}%" else "Ambient: ${(ambientVolume * 100).toInt()}%", color = Color.LightGray, fontSize = 12.sp)
                Slider(value = ambientVolume, onValueChange = { onAudioVolumesChange(null, null, it) }, valueRange = 0f..1f)
            }
            item {
                Text(if (isAr) "الطقس" else "Weather Override", color = Color.White, fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item { FilterChip(selected = false, onClick = { onWeatherOverride(null) }, label = { Text(if (isAr) "تلقائي" else "Auto") }) }
                    items(LastDawnWeather.entries) { w ->
                        FilterChip(selected = false, onClick = { onWeatherOverride(w) }, label = { Text(if (isAr) w.labelAr else w.labelEn) })
                    }
                }
            }
            item {
                OutlinedButton(onClick = { onResetSave(); onDismiss() }, modifier = Modifier.testTag("ld_reset_save")) {
                    Text(if (isAr) "بدء حفظ جديد لهذا الطور فقط (دون مساس باللعبة الأصلية)" else "Reset Open World Save Only (Original Untouched)", color = AlertCrimson)
                }
            }
        }
    }
}

@Composable
fun LastDawnPauseDialog(
    isAr: Boolean,
    onResume: () -> Unit,
    onSave: () -> Unit,
    onOpenMap: () -> Unit,
    onOpenQuests: () -> Unit,
    onOpenBag: () -> Unit,
    onOpenBase: () -> Unit,
    onOpenSocial: () -> Unit,
    onOpenSettings: () -> Unit,
    onExitToMenu: () -> Unit
) {
    Dialog(onDismissRequest = onResume, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            color = ObsidianNight.copy(alpha = 0.95f),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth(0.56f)
                .border(1.5.dp, SignalCyan.copy(alpha = 0.8f), RoundedCornerShape(18.dp))
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (isAr) "إيقاف مؤقت — الفجر الأخير" else "PAUSED — THE LAST DAWN",
                    color = HazardAmber,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold
                )
                Button(
                    onClick = onResume,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldBio, contentColor = ObsidianNight),
                    modifier = Modifier.fillMaxWidth().testTag("ld_pause_resume")
                ) { Text(if (isAr) "متابعة اللعب" else "Resume", fontWeight = FontWeight.Bold) }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onOpenMap, modifier = Modifier.weight(1f).testTag("ld_btn_map")) {
                        Text(if (isAr) "الخريطة" else "Map")
                    }
                    OutlinedButton(onClick = onOpenQuests, modifier = Modifier.weight(1f).testTag("ld_btn_quests")) {
                        Text(if (isAr) "المهمات" else "Quests")
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onOpenBag, modifier = Modifier.weight(1f).testTag("ld_pause_bag")) {
                        Text(if (isAr) "الحقيبة" else "Bag")
                    }
                    OutlinedButton(onClick = onOpenBase, modifier = Modifier.weight(1f).testTag("ld_btn_base")) {
                        Text(if (isAr) "المستوطنة" else "Base")
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onOpenSocial, modifier = Modifier.weight(1f).testTag("ld_btn_social")) {
                        Text(if (isAr) "المركبات والفصائل" else "Social/Cars")
                    }
                    OutlinedButton(onClick = onOpenSettings, modifier = Modifier.weight(1f).testTag("ld_pause_settings")) {
                        Text(if (isAr) "الإعدادات" else "Settings")
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onSave(); onResume() }, modifier = Modifier.weight(1f).testTag("ld_pause_save")) {
                        Text(if (isAr) "حفظ الآن" else "Save")
                    }
                    Button(
                        onClick = onExitToMenu,
                        colors = ButtonDefaults.buttonColors(containerColor = AlertCrimson),
                        modifier = Modifier.weight(1f).testTag("ld_btn_exit")
                    ) { Text(if (isAr) "خروج للقائمة" else "Exit Menu", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

@Composable
fun LastDawnIntroDialog(
    isAr: Boolean,
    onStart: () -> Unit
) {
    Dialog(onDismissRequest = onStart, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            color = ObsidianNight.copy(alpha = 0.96f),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .border(1.5.dp, HazardAmber, RoundedCornerShape(18.dp))
        ) {
            Column(modifier = Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "THE LAST DAWN",
                    color = HazardAmber,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = if (isAr) "عالم مفتوح للبقاء — 300,000 × 300,000" else "OPEN WORLD SURVIVAL — 300,000 × 300,000",
                    color = SignalCyan,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (isAr) {
                        "بعد ستة أشهر من انهيار المدينة، استيقظت داخل مستوطنة الفجر الجديد. عائلتك مفقودة، والطرق مقطوعة بالزومبي والفصائل المتصارعة. استكشف 22 منطقة، ادخل المباني والطوابق، قد المركبات، وأمر رفقاءك للوصول إلى حقيقة مختبر HELIX."
                    } else {
                        "Six months after the city fell, you awaken inside New Dawn Settlement. Your family is missing and highways belong to the infected and rival factions. Explore 22 regions, breach enterable buildings, drive vehicles, and command companions to uncover the truth of HELIX Lab."
                    },
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium
                )
                Button(
                    onClick = onStart,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldBio, contentColor = ObsidianNight),
                    modifier = Modifier.fillMaxWidth(0.6f).testTag("ld_intro_start")
                ) {
                    Text(if (isAr) "ابدأ المغامرة" else "Begin Survival", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun LastDawnDialogueDialog(
    npc: NpcDef,
    isAr: Boolean,
    onChoose: (DialogueChoiceDef) -> Unit,
    onDismiss: () -> Unit
) {
    val node = LastDawnStoryCatalog.dialogues[npc.startDialogueId] ?: return
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = ObsidianNight.copy(alpha = 0.96f),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().border(1.dp, SignalCyan, RoundedCornerShape(16.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(if (isAr) node.speakerAr else node.speakerEn, color = SignalCyan, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Text(if (isAr) node.textAr else node.textEn, color = Color.White, style = MaterialTheme.typography.bodyMedium)
                node.choices.forEach { ch ->
                    Button(
                        onClick = { onChoose(ch) },
                        colors = ButtonDefaults.buttonColors(containerColor = BunkerCard, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (isAr) ch.textAr else ch.textEn)
                    }
                }
                OutlinedButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                    Text(if (isAr) "إغلاق" else "Close")
                }
            }
        }
    }
}
