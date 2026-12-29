package com.example.game.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
enum class AgeGroup(
    val labelAr: String,
    val labelEn: String,
    val labelFr: String
) {
    TEEN_13_15("13 - 15 سنة", "13 - 15 yrs", "13 - 15 ans"),
    YOUNG_16_17("16 - 17 سنة", "16 - 17 yrs", "16 - 17 ans"),
    ADULT_18_PLUS("18 سنة فأكثر", "18+ yrs", "18 ans et +"),
    PREFER_NOT_TO_SAY("أفضّل عدم الإفصاح", "Prefer not to say", "Ne pas préciser");

    fun label(lang: AppLanguage): String = when (lang) {
        AppLanguage.AR -> labelAr
        AppLanguage.FR -> labelFr
        AppLanguage.EN -> labelEn
    }

    companion object {
        fun fromName(raw: String?): AgeGroup? =
            entries.firstOrNull { it.name == raw }
    }
}

@Keep
@IgnoreExtraProperties
data class PlayerProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val playerId: String = "",
    val displayName: String = "Survivor",
    val photoUrl: String = "",
    val facebookId: String = "",
    val authProviders: List<String> = emptyList(),
    val selectedGender: String = SurvivorGender.BOY.name,
    val selectedCharacter: String = CharacterPreset.FARES_TACTICAL.name,
    val cash: Long = 600L,
    val gems: Long = 8L,
    val highestStage: Long = 1L,
    val clearedStages: List<Long> = emptyList(),
    val bossDefeatedStages: List<Long> = emptyList(),
    val ownedWeapons: List<String> = listOf(WeaponId.RED9.name),
    val ownedEquipment: List<String> = emptyList(),
    val equippedHelmet: String = "",
    val equippedArmor: String = "",
    val equippedUtility: String = "",
    val equippedWeapon: String = WeaponId.RED9.name,
    val primaryWeaponSlot: String = WeaponId.RED9.name,
    val secondaryWeaponSlot: String = "",
    val activeSlot: Int = 1,
    val weaponBagOrder: List<String> = emptyList(),
    val loadoutModifiedAt: Long = 0L,
    val weaponUpgrades: Map<String, Map<String, Long>> = mapOf(
        WeaponId.RED9.name to defaultStatMap()
    ),
    val backpackTier: Long = 1L,
    val medkits: Long = 3L,
    val grenades: Long = 2L,
    val foodRations: Long = 3L,
    val waterBottles: Long = 3L,
    val ammoReserve: Map<String, Long> = mapOf(WeaponId.RED9.name to 84L),
    val scrap: Long = 8L,
    val gunpowder: Long = 6L,
    val herbs: Long = 5L,
    val electronics: Long = 3L,
    val rareParts: Long = 0L,
    val treasures: Map<String, Long> = emptyMap(),
    val achievements: List<String> = emptyList(),
    val dailyStreak: Long = 0L,
    val lastDailyClaimDay: Long = 0L,
    val totalKills: Long = 0L,
    val bossesDefeated: Long = 0L,
    val pvpWins: Long = 0L,
    val pvpScore: Long = 0L,
    val graphicsQuality: String = GraphicsQuality.MEDIUM.name,
    val graphicsTier: String = GraphicsTier.STANDARD.name,
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val language: String = AppLanguage.AR.name,
    /** Private player age bracket — NEVER sent to rooms, friends, or other players. */
    val ageGroup: String = "",
    val profileCompleted: Boolean = false,
    val saveVersion: Long = CURRENT_SAVE_VERSION,
    val operationLog: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun genderEnum(): SurvivorGender =
        enumValues<SurvivorGender>().firstOrNull { it.name == selectedGender } ?: SurvivorGender.BOY

    fun characterPreset(): CharacterPreset =
        CharacterPreset.fromName(selectedCharacter, genderEnum())

    fun weaponEnum(): WeaponId =
        enumValues<WeaponId>().firstOrNull { it.name == equippedWeapon } ?: WeaponId.RED9

    fun graphicsEnum(): GraphicsQuality =
        enumValues<GraphicsQuality>().firstOrNull { it.name == graphicsQuality } ?: GraphicsQuality.MEDIUM

    fun languageEnum(): AppLanguage =
        enumValues<AppLanguage>().firstOrNull { it.name == language } ?: AppLanguage.AR

    fun ownsWeapon(w: WeaponId): Boolean = ownedWeapons.contains(w.name)

    fun ownsEquipment(e: EquipmentId): Boolean = ownedEquipment.contains(e.name)

    fun helmetEnum(): EquipmentId? = EquipmentId.fromName(equippedHelmet)?.takeIf { ownsEquipment(it) }

    fun armorEnum(): EquipmentId? = EquipmentId.fromName(equippedArmor)?.takeIf { ownsEquipment(it) }

    fun utilityEnum(): EquipmentId? = EquipmentId.fromName(equippedUtility)?.takeIf { ownsEquipment(it) }

    /** Combined active equipment list: equipped helmet/armor/utility plus passive owned gear. */
    private fun activeEquipmentBonuses(): List<EquipmentId> {
        val list = mutableListOf<EquipmentId>()
        helmetEnum()?.let { list.add(it) }
        armorEnum()?.let { list.add(it) }
        utilityEnum()?.let { list.add(it) }
        ownedEquipment.mapNotNull { EquipmentId.fromName(it) }.forEach { eq ->
            if (eq.category != EquipmentCategory.HELMET &&
                eq.category != EquipmentCategory.ARMOR &&
                eq.category != EquipmentCategory.UTILITY
            ) {
                list.add(eq)
            }
        }
        return list.distinct()
    }

    fun equipmentMaxHpBonus(): Float = activeEquipmentBonuses().sumOf { it.maxHpBonus.toDouble() }.toFloat()

    fun equipmentDamageReduction(): Float =
        activeEquipmentBonuses().sumOf { it.damageReductionPct.toDouble() }.toFloat().coerceIn(0f, 0.55f)

    fun equipmentSpeedBonus(): Float =
        activeEquipmentBonuses().sumOf { it.speedBonusPct.toDouble() }.toFloat().coerceIn(0f, 0.30f)

    fun equipmentReloadBonus(): Float =
        activeEquipmentBonuses().sumOf { it.reloadBonusPct.toDouble() }.toFloat().coerceIn(0f, 0.40f)

    fun equipmentBagBonus(): Int =
        ownedEquipment.mapNotNull { EquipmentId.fromName(it) }.sumOf { it.bagBonus }

    fun effectiveBackpackCapacity(): Int = backpack().capacity + equipmentBagBonus()

    fun upgradeLevel(w: WeaponId, stat: UpgradeStat): Int {
        val raw = weaponUpgrades[w.name]?.get(stat.name) ?: 1L
        return raw.toInt().coerceIn(1, UpgradeStat.MAX_LEVEL)
    }

    fun ammoFor(w: WeaponId): Int = (ammoReserve[w.name] ?: 0L).toInt().coerceAtLeast(0)

    fun ammoSlotsFor(w: WeaponId): Int {
        val count = ammoFor(w).toLong()
        if (count <= 0L) return 0
        return ((count + 59L) / 60L).toInt().coerceAtLeast(0)
    }

    fun ammoWeightFor(w: WeaponId): Float = ammoFor(w) * w.ammoWeight

    fun ammoByCategory(): Map<WeaponCategory, Int> {
        val out = linkedMapOf<WeaponCategory, Int>()
        ammoReserve.forEach { (k, v) ->
            val count = v.toInt().coerceAtLeast(0)
            if (count > 0) {
                val w = enumValues<WeaponId>().firstOrNull { it.name == k } ?: return@forEach
                out[w.category] = (out[w.category] ?: 0) + count
            }
        }
        return out
    }

    fun treasureCount(t: TreasureId): Int = (treasures[t.name] ?: 0L).toInt().coerceAtLeast(0)

    fun backpack(): BackpackTier = BackpackTier.fromTier(backpackTier.toInt())

    fun weaponUsedSlots(): Int = ownedWeapons.distinct().size * 2

    fun ammoUsedSlots(): Int = ammoReserve.values.sumOf {
        val v = it.coerceAtLeast(0L)
        if (v == 0L) 0L else (v + 59L) / 60L
    }.toInt()

    fun consumableUsedSlots(): Int {
        val medSlots = if (medkits <= 0L) 0L else (medkits + 4L) / 5L
        val grenSlots = if (grenades <= 0L) 0L else (grenades + 4L) / 5L
        val foodSlots = if (foodRations <= 0L) 0L else (foodRations + 5L) / 6L
        val waterSlots = if (waterBottles <= 0L) 0L else (waterBottles + 5L) / 6L
        return (medSlots + grenSlots + foodSlots + waterSlots).toInt()
    }

    fun materialUsedSlots(): Int {
        val total = (scrap + gunpowder + herbs + electronics + rareParts).coerceAtLeast(0L)
        return if (total <= 0L) 0 else ((total + 24L) / 25L).toInt()
    }

    fun treasureUsedSlots(): Int = treasures.values.sum().coerceAtLeast(0L).toInt()

    /** Cash & gems are strictly tracked outside inventory capacity and ALWAYS consume 0 slots / 0 kg. */
    fun usedBackpackSlots(): Int =
        weaponUsedSlots() +
            consumableUsedSlots() +
            ammoUsedSlots() +
            materialUsedSlots() +
            treasureUsedSlots()

    fun remainingBackpackSlots(): Int = (effectiveBackpackCapacity() - usedBackpackSlots()).coerceAtLeast(0)

    fun isBackpackOverCapacity(): Boolean = usedBackpackSlots() > effectiveBackpackCapacity()

    fun totalAmmoWeightKg(): Float = ammoReserve.entries.sumOf { (k, v) ->
        val w = enumValues<WeaponId>().firstOrNull { it.name == k } ?: return@sumOf 0.0
        (v.coerceAtLeast(0L) * w.ammoWeight).toDouble()
    }.toFloat()

    fun totalBagWeightKg(): Float =
        ownedWeapons.distinct().size * 2.0f +
            totalAmmoWeightKg() +
            medkits.coerceAtLeast(0L) * 0.25f +
            grenades.coerceAtLeast(0L) * 0.35f +
            foodRations.coerceAtLeast(0L) * 0.20f +
            waterBottles.coerceAtLeast(0L) * 0.30f +
            (scrap + gunpowder + herbs + electronics + rareParts).coerceAtLeast(0L) * 0.05f +
            treasures.values.sum().coerceAtLeast(0L) * 0.50f

    fun ageGroupEnum(): AgeGroup? = AgeGroup.fromName(ageGroup)

    /** True only for brand-new accounts with no existing progression or saved profile setup. */
    fun needsFirstTimeProfileSetup(): Boolean =
        !profileCompleted &&
            clearedStages.isEmpty() &&
            bossDefeatedStages.isEmpty() &&
            highestStage <= 1L &&
            ownedWeapons.distinct().size <= 1 &&
            totalKills == 0L

    fun withOperation(entry: String): PlayerProfile {
        val clean = entry.trim().take(120)
        if (clean.isEmpty()) return this
        val stamped = "${System.currentTimeMillis()}|$clean"
        return copy(
            saveVersion = CURRENT_SAVE_VERSION,
            operationLog = (operationLog + stamped).takeLast(MAX_OPERATION_LOG_ENTRIES)
        )
    }

    fun slotWeapon(slot: Int): WeaponId? {
        val raw = if (slot == 1) primaryWeaponSlot.ifBlank { equippedWeapon } else secondaryWeaponSlot
        if (raw.isBlank()) return null
        val w = enumValues<WeaponId>().firstOrNull { it.name == raw } ?: return null
        return if (ownsWeapon(w)) w else null
    }

    /** Owned weapons ordered deterministically by persisted [weaponBagOrder] with zero duplicates or losses. */
    fun orderedOwnedWeapons(): List<WeaponId> {
        val ownedSet = ownedWeapons.toSet()
        val orderedNames = buildList {
            weaponBagOrder.forEach { if (it in ownedSet && !contains(it)) add(it) }
            ownedWeapons.forEach { if (it in ownedSet && !contains(it)) add(it) }
        }
        return orderedNames.mapNotNull { name -> enumValues<WeaponId>().firstOrNull { it.name == name } }
    }

    /** Strict 2-weapon loadout enforced during combat (no 3rd slot allowed). */
    fun loadoutWeapons(): List<WeaponId> {
        val s1 = slotWeapon(1) ?: weaponEnum()
        val s2 = slotWeapon(2)?.takeIf { it != s1 }
        return listOfNotNull(s1, s2)
    }

    fun isWeaponInLoadout(w: WeaponId): Boolean = loadoutWeapons().contains(w)

    fun isStageBossBlocked(stage: Int): Boolean {
        val requiredBossStage = ((stage - 1) / 5) * 5
        return requiredBossStage >= 5 && !bossDefeatedStages.contains(requiredBossStage.toLong())
    }

    fun isStageUnlocked(stage: Int): Boolean {
        if (stage <= 1) return true
        if (stage > CampaignCatalog.TOTAL_STAGES) return false
        return stage <= highestStage.toInt() && !isStageBossBlocked(stage)
    }

    fun isStageCleared(stage: Int): Boolean = clearedStages.contains(stage.toLong())

    companion object {
        const val CURRENT_SAVE_VERSION = 3L
        const val MAX_OPERATION_LOG_ENTRIES = 40

        fun defaultStatMap(): Map<String, Long> = mapOf(
            UpgradeStat.DAMAGE.name to 1L,
            UpgradeStat.FIRE_RATE.name to 1L,
            UpgradeStat.MAG_SIZE.name to 1L,
            UpgradeStat.RELOAD_SPEED.name to 1L
        )
    }
}

@Keep
@IgnoreExtraProperties
data class OnlineRoom(
    @DocumentId val id: String = "",
    val hostId: String = "",
    val hostName: String = "",
    val mode: String = "COOP",
    val pvpFormat: String = "SOLO",
    val stageNumber: Long = 1L,
    val zoneId: String = ZoneId.ABANDONED_CITY.name,
    val status: String = "WAITING",
    val memberUids: List<String> = emptyList(),
    val memberNames: Map<String, String> = emptyMap(),
    val maxPlayers: Long = 4L,
    val waveNumber: Long = 1L,
    val sharedScore: Long = 0L,
    val winnerUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RoomPlayerState(
    @DocumentId val id: String = "",
    val userId: String = "",
    val memberUids: List<String> = emptyList(),
    val displayName: String = "",
    val gender: String = SurvivorGender.BOY.name,
    val selectedCharacter: String = CharacterPreset.FARES_TACTICAL.name,
    val equippedWeapon: String = WeaponId.RED9.name,
    val team: String = "A",
    val x: Double = 0.0,
    val y: Double = 0.0,
    val z: Double = 0.0,
    val yaw: Double = 0.0,
    val hp: Long = 100L,
    val maxHp: Long = 100L,
    val score: Long = 0L,
    val kills: Long = 0L,
    val alive: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

fun isTeamPvpFormat(format: String): Boolean {
    return format == "TEAM" || format == "2V2" || format == "3V3" || format == "4V4"
}

@Keep
@IgnoreExtraProperties
data class RoomEvent(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val memberUids: List<String> = emptyList(),
    val kind: String = "PING",
    val targetId: String = "",
    val amount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)
