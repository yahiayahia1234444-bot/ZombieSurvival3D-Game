package com.example.game.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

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
    val equippedWeapon: String = WeaponId.RED9.name,
    val primaryWeaponSlot: String = WeaponId.RED9.name,
    val secondaryWeaponSlot: String = "",
    val activeSlot: Int = 1,
    val weaponUpgrades: Map<String, Map<String, Long>> = mapOf(
        WeaponId.RED9.name to defaultStatMap()
    ),
    val backpackTier: Long = 1L,
    val medkits: Long = 3L,
    val grenades: Long = 2L,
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
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val language: String = AppLanguage.AR.name,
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

    fun upgradeLevel(w: WeaponId, stat: UpgradeStat): Int {
        val raw = weaponUpgrades[w.name]?.get(stat.name) ?: 1L
        return raw.toInt().coerceIn(1, UpgradeStat.MAX_LEVEL)
    }

    fun ammoFor(w: WeaponId): Int = (ammoReserve[w.name] ?: 0L).toInt().coerceAtLeast(0)

    fun treasureCount(t: TreasureId): Int = (treasures[t.name] ?: 0L).toInt().coerceAtLeast(0)

    fun backpack(): BackpackTier = BackpackTier.fromTier(backpackTier.toInt())

    fun usedBackpackSlots(): Int {
        val ammoSlots = ammoReserve.values.sumOf { ((it + 11L) / 12L).coerceAtLeast(0L) }.toInt()
        val treasureSlots = treasures.values.sum().toInt()
        return ownedWeapons.size * 2 +
            medkits.toInt() +
            grenades.toInt() +
            ammoSlots +
            (scrap + gunpowder + herbs + electronics + rareParts).toInt() / 3 +
            treasureSlots
    }

    fun remainingBackpackSlots(): Int = (backpack().capacity - usedBackpackSlots()).coerceAtLeast(0)

    fun isBackpackOverCapacity(): Boolean = usedBackpackSlots() > backpack().capacity

    fun slotWeapon(slot: Int): WeaponId? {
        val raw = if (slot == 1) primaryWeaponSlot.ifBlank { equippedWeapon } else secondaryWeaponSlot
        if (raw.isBlank()) return null
        val w = enumValues<WeaponId>().firstOrNull { it.name == raw } ?: return null
        return if (ownsWeapon(w)) w else null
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
