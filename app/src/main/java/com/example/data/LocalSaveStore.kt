package com.example.data

import android.content.Context
import com.example.game.inventory.InventoryManager
import com.example.game.model.PlayerProfile
import com.example.game.tutorial.TutorialCatalog
import com.example.game.tutorial.TutorialProgressState
import com.example.game.tutorial.TutorialRewards
import org.json.JSONArray
import org.json.JSONObject

/**
 * Fully offline local persistence for Solo Offline mode and crash-safe cloud merging.
 * Never deletes player progress when offline; reconciles cleared stages via set union so
 * economic stage rewards are never double-claimed on reconnect.
 */
class LocalSaveStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun save(rawProfile: PlayerProfile, pendingSync: Boolean = false) {
        val profile = InventoryManager.sanitize(rawProfile)
        val obj = JSONObject().apply {
            put("userId", profile.userId)
            put("playerId", profile.playerId)
            put("displayName", profile.displayName)
            put("photoUrl", profile.photoUrl)
            put("facebookId", profile.facebookId)
            put("authProviders", JSONArray(profile.authProviders))
            put("selectedGender", profile.selectedGender)
            put("selectedCharacter", profile.selectedCharacter)
            put("cash", profile.cash)
            put("gems", profile.gems)
            put("highestStage", profile.highestStage)
            put("clearedStages", JSONArray(profile.clearedStages))
            put("bossDefeatedStages", JSONArray(profile.bossDefeatedStages))
            put("ownedWeapons", JSONArray(profile.ownedWeapons))
            put("ownedEquipment", JSONArray(profile.ownedEquipment))
            put("equippedHelmet", profile.equippedHelmet)
            put("equippedArmor", profile.equippedArmor)
            put("equippedUtility", profile.equippedUtility)
            put("equippedWeapon", profile.equippedWeapon)
            put("primaryWeaponSlot", profile.primaryWeaponSlot)
            put("secondaryWeaponSlot", profile.secondaryWeaponSlot)
            put("activeSlot", profile.activeSlot)
            put("weaponBagOrder", JSONArray(profile.weaponBagOrder))
            put("loadoutModifiedAt", profile.loadoutModifiedAt)
            put("weaponUpgrades", JSONObject().apply {
                profile.weaponUpgrades.forEach { (w, stats) ->
                    put(w, JSONObject().apply { stats.forEach { (s, v) -> put(s, v) } })
                }
            })
            put("backpackTier", profile.backpackTier)
            put("medkits", profile.medkits)
            put("grenades", profile.grenades)
            put("foodRations", profile.foodRations)
            put("waterBottles", profile.waterBottles)
            put("ammoReserve", JSONObject().apply { profile.ammoReserve.forEach { (k, v) -> put(k, v) } })
            put("scrap", profile.scrap)
            put("gunpowder", profile.gunpowder)
            put("herbs", profile.herbs)
            put("electronics", profile.electronics)
            put("rareParts", profile.rareParts)
            put("treasures", JSONObject().apply { profile.treasures.forEach { (k, v) -> put(k, v) } })
            put("achievements", JSONArray(profile.achievements))
            put("dailyStreak", profile.dailyStreak)
            put("lastDailyClaimDay", profile.lastDailyClaimDay)
            put("totalKills", profile.totalKills)
            put("bossesDefeated", profile.bossesDefeated)
            put("pvpWins", profile.pvpWins)
            put("pvpScore", profile.pvpScore)
            put("graphicsQuality", profile.graphicsQuality)
            put("graphicsTier", profile.graphicsTier)
            put("soundEnabled", profile.soundEnabled)
            put("vibrationEnabled", profile.vibrationEnabled)
            put("language", profile.language)
            put("ageGroup", profile.ageGroup)
            put("profileCompleted", profile.profileCompleted)
            put("saveVersion", maxOf(profile.saveVersion, PlayerProfile.CURRENT_SAVE_VERSION))
            put("operationLog", JSONArray(profile.operationLog.takeLast(PlayerProfile.MAX_OPERATION_LOG_ENTRIES)))
            put("savedAt", System.currentTimeMillis())
            put("pendingSync", pendingSync)
        }
        val key = KEY_PREFIX + profile.userId
        val backupKey = BACKUP_PREFIX + profile.userId
        val existing = prefs.getString(key, null)?.let { raw -> runCatching { decodeProfile(JSONObject(raw)) }.getOrNull() }
        // Anti-wipe guard: never overwrite an established player save with an empty starter profile
        if (existing != null && isEstablishedProfile(existing) && isStarterEmptyProfile(profile)) {
            return
        }
        val editor = prefs.edit()
        if (existing != null) {
            // Preserve last known good snapshot before writing the new state
            val prevRaw = prefs.getString(key, null)
            if (!prevRaw.isNullOrBlank()) {
                editor.putString(backupKey, prevRaw)
            }
        }
        editor.putString(key, obj.toString()).commit()
    }

    fun load(userId: String): PlayerProfile? {
        val raw = prefs.getString(KEY_PREFIX + userId, null)
        val primary = raw?.let { runCatching { decodeProfile(JSONObject(it)) }.getOrNull() }
        if (primary != null) return InventoryManager.sanitize(migrateIfNeeded(primary))
        // Automatic recovery from last-known-good backup if primary JSON is corrupt or missing
        val backupRaw = prefs.getString(BACKUP_PREFIX + userId, null) ?: return null
        val recovered = runCatching { decodeProfile(JSONObject(backupRaw)) }.getOrNull() ?: return null
        val migrated = InventoryManager.sanitize(migrateIfNeeded(recovered))
        prefs.edit().putString(KEY_PREFIX + userId, backupRaw).commit()
        return migrated
    }

    fun hasBackup(userId: String): Boolean = !prefs.getString(BACKUP_PREFIX + userId, null).isNullOrBlank()

    fun hasPendingSync(userId: String): Boolean {
        val raw = prefs.getString(KEY_PREFIX + userId, null) ?: return false
        return runCatching { JSONObject(raw).optBoolean("pendingSync", false) }.getOrDefault(false)
    }

    fun getLocalRevision(userId: String): Long =
        prefs.getLong(REV_PREFIX + userId, 0L)

    fun bumpLocalRevision(userId: String): Long {
        val next = getLocalRevision(userId) + 1L
        prefs.edit().putLong(REV_PREFIX + userId, next).commit()
        return next
    }

    fun markSynced(userId: String) {
        val raw = prefs.getString(KEY_PREFIX + userId, null) ?: return
        runCatching {
            val obj = JSONObject(raw)
            obj.put("pendingSync", false)
            prefs.edit()
                .putString(KEY_PREFIX + userId, obj.toString())
                .putLong(SYNCED_REV_PREFIX + userId, getLocalRevision(userId))
                .commit()
        }
    }

    fun markSyncedIfRevision(userId: String, uploadedRevision: Long) {
        if (uploadedRevision < getLocalRevision(userId)) return
        markSynced(userId)
    }

    fun hasUnsyncedRevision(userId: String): Boolean {
        val cur = getLocalRevision(userId)
        val synced = prefs.getLong(SYNCED_REV_PREFIX + userId, 0L)
        return cur > synced || hasPendingSync(userId)
    }

    fun saveTutorialState(userId: String, state: TutorialProgressState) {
        val obj = JSONObject().apply {
            put("step", state.currentStepIndex.coerceIn(0, TutorialCatalog.steps.lastIndex))
            put("completed", state.completed)
            put("skipped", state.skipped)
            put("rewardClaimed", state.rewardClaimed)
            put("voiceEnabled", state.voiceEnabled)
        }
        prefs.edit().putString(TUT_PREFIX + userId, obj.toString()).commit()
    }

    fun loadTutorialState(userId: String): TutorialProgressState? {
        val raw = prefs.getString(TUT_PREFIX + userId, null) ?: return null
        return runCatching {
            val o = JSONObject(raw)
            TutorialProgressState(
                currentStepIndex = o.optInt("step", 0).coerceIn(0, TutorialCatalog.steps.lastIndex),
                completed = o.optBoolean("completed", false),
                skipped = o.optBoolean("skipped", false),
                rewardClaimed = o.optBoolean("rewardClaimed", false),
                voiceEnabled = o.optBoolean("voiceEnabled", true)
            )
        }.getOrNull()
    }

    private fun migrateIfNeeded(p: PlayerProfile): PlayerProfile {
        if (p.saveVersion >= PlayerProfile.CURRENT_SAVE_VERSION) return p
        val inferredCompleted = p.profileCompleted || isEstablishedProfile(p)
        val inferredOrder = p.weaponBagOrder.ifEmpty { p.ownedWeapons.distinct() }
        val migrated = p.copy(
            profileCompleted = inferredCompleted,
            weaponBagOrder = inferredOrder,
            saveVersion = PlayerProfile.CURRENT_SAVE_VERSION,
            operationLog = (p.operationLog + "${System.currentTimeMillis()}|MIGRATE:v${p.saveVersion}->v${PlayerProfile.CURRENT_SAVE_VERSION}")
                .takeLast(PlayerProfile.MAX_OPERATION_LOG_ENTRIES)
        )
        return migrated
    }

    private fun decodeProfile(o: JSONObject): PlayerProfile {
        val providers = o.optJSONArray("authProviders").toStringList()
        val cleared = o.optJSONArray("clearedStages").toLongList()
        val bosses = o.optJSONArray("bossDefeatedStages").toLongList()
        val owned = o.optJSONArray("ownedWeapons").toStringList().ifEmpty { listOf("RED9") }
        val ownedEq = o.optJSONArray("ownedEquipment").toStringList()
        val achievements = o.optJSONArray("achievements").toStringList()
        val upgrades = mutableMapOf<String, Map<String, Long>>()
        o.optJSONObject("weaponUpgrades")?.let { wObj ->
            wObj.keys().forEach { w ->
                val sObj = wObj.optJSONObject(w) ?: return@forEach
                val map = mutableMapOf<String, Long>()
                sObj.keys().forEach { s -> map[s] = sObj.optLong(s, 1L) }
                upgrades[w] = map
            }
        }
        val ammo = mutableMapOf<String, Long>()
        o.optJSONObject("ammoReserve")?.let { aObj ->
            aObj.keys().forEach { k -> ammo[k] = aObj.optLong(k, 0L) }
        }
        val treasures = mutableMapOf<String, Long>()
        o.optJSONObject("treasures")?.let { tObj ->
            tObj.keys().forEach { k -> treasures[k] = tObj.optLong(k, 0L) }
        }
        val eq = o.optString("equippedWeapon", "RED9").ifBlank { "RED9" }
        return PlayerProfile(
            userId = o.optString("userId", OFFLINE_USER_ID),
            playerId = o.optString("playerId", ""),
            displayName = o.optString("displayName", "Survivor"),
            photoUrl = o.optString("photoUrl", ""),
            facebookId = o.optString("facebookId", ""),
            authProviders = providers,
            selectedGender = o.optString("selectedGender", "BOY"),
            selectedCharacter = o.optString("selectedCharacter", "FARES_TACTICAL"),
            cash = o.optLong("cash", 600L).coerceAtLeast(0L),
            gems = o.optLong("gems", 8L).coerceAtLeast(0L),
            highestStage = o.optLong("highestStage", 1L).coerceIn(1L, 400L),
            clearedStages = cleared,
            bossDefeatedStages = bosses,
            ownedWeapons = owned,
            ownedEquipment = ownedEq,
            equippedHelmet = o.optString("equippedHelmet", ""),
            equippedArmor = o.optString("equippedArmor", ""),
            equippedUtility = o.optString("equippedUtility", ""),
            equippedWeapon = eq,
            primaryWeaponSlot = o.optString("primaryWeaponSlot", eq).ifBlank { eq },
            secondaryWeaponSlot = o.optString("secondaryWeaponSlot", ""),
            activeSlot = o.optInt("activeSlot", 1).coerceIn(1, 2),
            weaponBagOrder = o.optJSONArray("weaponBagOrder").toStringList(),
            loadoutModifiedAt = o.optLong("loadoutModifiedAt", 0L).coerceAtLeast(0L),
            weaponUpgrades = if (upgrades.isEmpty()) mapOf("RED9" to PlayerProfile.defaultStatMap()) else upgrades,
            backpackTier = o.optLong("backpackTier", 1L).coerceIn(1L, 6L),
            medkits = o.optLong("medkits", 3L).coerceAtLeast(0L),
            grenades = o.optLong("grenades", 2L).coerceAtLeast(0L),
            foodRations = o.optLong("foodRations", 3L).coerceAtLeast(0L),
            waterBottles = o.optLong("waterBottles", 3L).coerceAtLeast(0L),
            ammoReserve = if (ammo.isEmpty()) mapOf("RED9" to 84L) else ammo,
            scrap = o.optLong("scrap", 8L).coerceAtLeast(0L),
            gunpowder = o.optLong("gunpowder", 6L).coerceAtLeast(0L),
            herbs = o.optLong("herbs", 5L).coerceAtLeast(0L),
            electronics = o.optLong("electronics", 3L).coerceAtLeast(0L),
            rareParts = o.optLong("rareParts", 0L).coerceAtLeast(0L),
            treasures = treasures,
            achievements = achievements,
            dailyStreak = o.optLong("dailyStreak", 0L),
            lastDailyClaimDay = o.optLong("lastDailyClaimDay", 0L),
            totalKills = o.optLong("totalKills", 0L),
            bossesDefeated = o.optLong("bossesDefeated", 0L),
            pvpWins = o.optLong("pvpWins", 0L),
            pvpScore = o.optLong("pvpScore", 0L),
            graphicsQuality = o.optString("graphicsQuality", "MEDIUM"),
            graphicsTier = o.optString("graphicsTier", "STANDARD"),
            soundEnabled = o.optBoolean("soundEnabled", true),
            vibrationEnabled = o.optBoolean("vibrationEnabled", true),
            language = o.optString("language", "AR"),
            ageGroup = o.optString("ageGroup", ""),
            profileCompleted = o.optBoolean("profileCompleted", false),
            saveVersion = o.optLong("saveVersion", 1L).coerceAtLeast(1L),
            operationLog = o.optJSONArray("operationLog").toStringList().takeLast(PlayerProfile.MAX_OPERATION_LOG_ENTRIES)
        )
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return (0 until length()).mapNotNull { optString(it).takeIf(String::isNotBlank) }
    }

    private fun JSONArray?.toLongList(): List<Long> {
        if (this == null) return emptyList()
        return (0 until length()).map { optLong(it) }.filter { it > 0L }
    }

    companion object {
        private const val PREFS_NAME = "zs3d_offline_save"
        private const val KEY_PREFIX = "profile_"
        private const val BACKUP_PREFIX = "backup_profile_"
        private const val REV_PREFIX = "local_rev_"
        private const val SYNCED_REV_PREFIX = "synced_rev_"
        private const val TUT_PREFIX = "tut_state_"
        const val OFFLINE_USER_ID = "offline_local_survivor"

        fun isEstablishedProfile(p: PlayerProfile): Boolean =
            p.ownedWeapons.distinct().size > 1 ||
                p.clearedStages.isNotEmpty() ||
                p.bossDefeatedStages.isNotEmpty() ||
                p.highestStage > 1L ||
                p.totalKills > 0L ||
                p.ownedEquipment.isNotEmpty() ||
                p.backpackTier > 1L

        fun isStarterEmptyProfile(p: PlayerProfile): Boolean =
            p.ownedWeapons.distinct().size <= 1 &&
                p.clearedStages.isEmpty() &&
                p.bossDefeatedStages.isEmpty() &&
                p.highestStage <= 1L &&
                p.totalKills == 0L &&
                p.ownedEquipment.isEmpty() &&
                p.backpackTier <= 1L &&
                !p.profileCompleted

        /**
         * Safely reconciles an offline local save with a cloud/server save:
         * - Immutable playerId preserved from cloud if set.
         * - Stage completions and boss defeats are unioned so rewards are never claimed twice.
         * - Owned weapons, equipment, upgrades, ammo, materials, and treasures are merged without losing unlocks.
         * - When [preferLocalBalances] is true (pending local purchases not yet synced), local cash/gems/consumables win
         *   so stale cloud snapshots never wipe purchases or resurrect already-spent currency.
         * - When [authoritativeCloud] is true (no pending local mutations and cloud/server snapshot is authoritative),
         *   cloud balances win directly so authoritative spends never resurrect stale local currency.
         */
        fun mergeOfflineAndCloud(
            local: PlayerProfile,
            cloud: PlayerProfile,
            preferLocalBalances: Boolean = false,
            authoritativeCloud: Boolean = false
        ): PlayerProfile {
            val mergedCleared = (cloud.clearedStages + local.clearedStages).distinct().sorted()
            val mergedBosses = (cloud.bossDefeatedStages + local.bossDefeatedStages).distinct().sorted()
            val mergedWeapons = (cloud.ownedWeapons + local.ownedWeapons).distinct()
            val mergedEquipment = (cloud.ownedEquipment + local.ownedEquipment).distinct()
            val mergedAchievements = (cloud.achievements + local.achievements).distinct()
            val mergedUpgrades = cloud.weaponUpgrades.toMutableMap()
            local.weaponUpgrades.forEach { (w, localStats) ->
                val cur = mergedUpgrades[w]?.toMutableMap() ?: mutableMapOf()
                localStats.forEach { (stat, lvl) ->
                    cur[stat] = maxOf(cur[stat] ?: 1L, lvl)
                }
                mergedUpgrades[w] = cur
            }
            val mergedAmmo = cloud.ammoReserve.toMutableMap()
            if (!authoritativeCloud || preferLocalBalances) {
                local.ammoReserve.forEach { (w, localCount) ->
                    mergedAmmo[w] = if (preferLocalBalances) {
                        localCount.coerceAtLeast(0L)
                    } else {
                        maxOf(mergedAmmo[w] ?: 0L, localCount)
                    }
                }
            }
            val mergedTreasures = cloud.treasures.toMutableMap()
            if (!authoritativeCloud || preferLocalBalances) {
                local.treasures.forEach { (k, localCount) ->
                    mergedTreasures[k] = if (preferLocalBalances) localCount else maxOf(mergedTreasures[k] ?: 0L, localCount)
                }
            }
            val localLoadoutIsNewer = local.loadoutModifiedAt > cloud.loadoutModifiedAt ||
                (preferLocalBalances && local.loadoutModifiedAt >= cloud.loadoutModifiedAt)
            val chosenEquippedWeapon = when {
                localLoadoutIsNewer && local.equippedWeapon.isNotBlank() && local.equippedWeapon in mergedWeapons -> local.equippedWeapon
                cloud.equippedWeapon.isNotBlank() && cloud.equippedWeapon in mergedWeapons -> cloud.equippedWeapon
                local.equippedWeapon.isNotBlank() && local.equippedWeapon in mergedWeapons -> local.equippedWeapon
                else -> "RED9"
            }
            val chosenPrimarySlot = when {
                localLoadoutIsNewer && local.primaryWeaponSlot.isNotBlank() && local.primaryWeaponSlot in mergedWeapons -> local.primaryWeaponSlot
                cloud.primaryWeaponSlot.isNotBlank() && cloud.primaryWeaponSlot in mergedWeapons -> cloud.primaryWeaponSlot
                local.primaryWeaponSlot.isNotBlank() && local.primaryWeaponSlot in mergedWeapons -> local.primaryWeaponSlot
                else -> chosenEquippedWeapon
            }
            val chosenSecondarySlot = when {
                localLoadoutIsNewer -> local.secondaryWeaponSlot.takeIf { it.isNotBlank() && it in mergedWeapons && it != chosenPrimarySlot }.orEmpty()
                cloud.secondaryWeaponSlot.isNotBlank() && cloud.secondaryWeaponSlot in mergedWeapons && cloud.secondaryWeaponSlot != chosenPrimarySlot -> cloud.secondaryWeaponSlot
                local.secondaryWeaponSlot.isNotBlank() && local.secondaryWeaponSlot in mergedWeapons && local.secondaryWeaponSlot != chosenPrimarySlot -> local.secondaryWeaponSlot
                else -> ""
            }
            val chosenActiveSlot = if (localLoadoutIsNewer) {
                if (local.activeSlot == 2 && chosenSecondarySlot.isNotBlank()) 2 else 1
            } else {
                if (cloud.activeSlot == 2 && chosenSecondarySlot.isNotBlank()) 2 else 1
            }
            val baseOrder = if (localLoadoutIsNewer) local.weaponBagOrder else cloud.weaponBagOrder
            val fallbackOrder = if (localLoadoutIsNewer) cloud.weaponBagOrder else local.weaponBagOrder
            val chosenBagOrder = (baseOrder + fallbackOrder + mergedWeapons)
                .filter { it in mergedWeapons }
                .distinct()
            val chosenLoadoutTs = maxOf(local.loadoutModifiedAt, cloud.loadoutModifiedAt)
            val chosenHelmet = if (preferLocalBalances && local.equippedHelmet.isNotBlank()) local.equippedHelmet else cloud.equippedHelmet.ifBlank { local.equippedHelmet }
            val chosenArmor = if (preferLocalBalances && local.equippedArmor.isNotBlank()) local.equippedArmor else cloud.equippedArmor.ifBlank { local.equippedArmor }
            val chosenUtility = if (preferLocalBalances && local.equippedUtility.isNotBlank()) local.equippedUtility else cloud.equippedUtility.ifBlank { local.equippedUtility }
            val combinedLogs = (cloud.operationLog + local.operationLog).distinct()
            val stickyTut = combinedLogs.filter {
                it == TutorialRewards.MARKER_DONE ||
                    it == TutorialRewards.MARKER_SKIP ||
                    it == TutorialRewards.MARKER_REWARD
            }
            val mergedLogs = (combinedLogs.filterNot { it in stickyTut } + stickyTut)
                .takeLast(PlayerProfile.MAX_OPERATION_LOG_ENTRIES)
            val chosenName = when {
                cloud.profileCompleted && cloud.displayName.isNotBlank() && cloud.displayName != "Survivor" -> cloud.displayName
                local.profileCompleted && local.displayName.isNotBlank() && local.displayName != "Survivor" -> local.displayName
                local.displayName.isNotBlank() && local.displayName != "Survivor" -> local.displayName
                else -> cloud.displayName.ifBlank { local.displayName }
            }
            return InventoryManager.sanitize(
                cloud.copy(
                    playerId = cloud.playerId.ifBlank { local.playerId },
                    displayName = chosenName,
                    photoUrl = cloud.photoUrl.ifBlank { local.photoUrl },
                    facebookId = cloud.facebookId.ifBlank { local.facebookId },
                    authProviders = (cloud.authProviders + local.authProviders).filter { it.isNotBlank() }.distinct().take(6),
                    ageGroup = cloud.ageGroup.ifBlank { local.ageGroup },
                    profileCompleted = cloud.profileCompleted || local.profileCompleted || isEstablishedProfile(cloud) || isEstablishedProfile(local),
                    saveVersion = maxOf(cloud.saveVersion, local.saveVersion, PlayerProfile.CURRENT_SAVE_VERSION),
                    operationLog = mergedLogs,
                    graphicsTier = if (preferLocalBalances) local.graphicsTier.ifBlank { cloud.graphicsTier } else cloud.graphicsTier.ifBlank { local.graphicsTier },
                    highestStage = maxOf(cloud.highestStage, local.highestStage).coerceIn(1L, 400L),
                    clearedStages = mergedCleared,
                    bossDefeatedStages = mergedBosses,
                    ownedWeapons = mergedWeapons,
                    ownedEquipment = mergedEquipment,
                    equippedHelmet = chosenHelmet,
                    equippedArmor = chosenArmor,
                    equippedUtility = chosenUtility,
                    equippedWeapon = chosenEquippedWeapon,
                    primaryWeaponSlot = chosenPrimarySlot,
                    secondaryWeaponSlot = chosenSecondarySlot,
                    activeSlot = chosenActiveSlot,
                    weaponBagOrder = chosenBagOrder,
                    loadoutModifiedAt = chosenLoadoutTs,
                    weaponUpgrades = mergedUpgrades,
                    achievements = mergedAchievements,
                    totalKills = maxOf(cloud.totalKills, local.totalKills),
                    bossesDefeated = maxOf(cloud.bossesDefeated, local.bossesDefeated),
                    dailyStreak = when {
                        local.lastDailyClaimDay > cloud.lastDailyClaimDay -> local.dailyStreak
                        cloud.lastDailyClaimDay > local.lastDailyClaimDay -> cloud.dailyStreak
                        else -> maxOf(cloud.dailyStreak, local.dailyStreak)
                    },
                    lastDailyClaimDay = maxOf(cloud.lastDailyClaimDay, local.lastDailyClaimDay),
                    cash = when {
                        preferLocalBalances -> local.cash.coerceAtLeast(0L)
                        authoritativeCloud -> cloud.cash.coerceAtLeast(0L)
                        local.lastDailyClaimDay > cloud.lastDailyClaimDay -> local.cash.coerceAtLeast(0L)
                        cloud.lastDailyClaimDay > local.lastDailyClaimDay -> cloud.cash.coerceAtLeast(0L)
                        else -> maxOf(cloud.cash, local.cash).coerceAtLeast(0L)
                    },
                    gems = when {
                        preferLocalBalances -> local.gems.coerceAtLeast(0L)
                        authoritativeCloud -> cloud.gems.coerceAtLeast(0L)
                        local.lastDailyClaimDay > cloud.lastDailyClaimDay -> local.gems.coerceAtLeast(0L)
                        cloud.lastDailyClaimDay > local.lastDailyClaimDay -> cloud.gems.coerceAtLeast(0L)
                        else -> maxOf(cloud.gems, local.gems).coerceAtLeast(0L)
                    },
                    backpackTier = maxOf(cloud.backpackTier, local.backpackTier).coerceIn(1L, 6L),
                    medkits = when {
                        preferLocalBalances -> local.medkits.coerceAtLeast(0L)
                        authoritativeCloud -> cloud.medkits.coerceAtLeast(0L)
                        else -> maxOf(cloud.medkits, local.medkits).coerceAtLeast(0L)
                    },
                    grenades = when {
                        preferLocalBalances -> local.grenades.coerceAtLeast(0L)
                        authoritativeCloud -> cloud.grenades.coerceAtLeast(0L)
                        else -> maxOf(cloud.grenades, local.grenades).coerceAtLeast(0L)
                    },
                    foodRations = when {
                        preferLocalBalances -> local.foodRations.coerceAtLeast(0L)
                        authoritativeCloud -> cloud.foodRations.coerceAtLeast(0L)
                        else -> maxOf(cloud.foodRations, local.foodRations).coerceAtLeast(0L)
                    },
                    waterBottles = when {
                        preferLocalBalances -> local.waterBottles.coerceAtLeast(0L)
                        authoritativeCloud -> cloud.waterBottles.coerceAtLeast(0L)
                        else -> maxOf(cloud.waterBottles, local.waterBottles).coerceAtLeast(0L)
                    },
                    ammoReserve = mergedAmmo,
                    scrap = when {
                        preferLocalBalances -> local.scrap.coerceAtLeast(0L)
                        authoritativeCloud -> cloud.scrap.coerceAtLeast(0L)
                        local.lastDailyClaimDay > cloud.lastDailyClaimDay -> local.scrap.coerceAtLeast(0L)
                        cloud.lastDailyClaimDay > local.lastDailyClaimDay -> cloud.scrap.coerceAtLeast(0L)
                        else -> maxOf(cloud.scrap, local.scrap).coerceAtLeast(0L)
                    },
                    gunpowder = when {
                        preferLocalBalances -> local.gunpowder.coerceAtLeast(0L)
                        authoritativeCloud -> cloud.gunpowder.coerceAtLeast(0L)
                        else -> maxOf(cloud.gunpowder, local.gunpowder).coerceAtLeast(0L)
                    },
                    herbs = when {
                        preferLocalBalances -> local.herbs.coerceAtLeast(0L)
                        authoritativeCloud -> cloud.herbs.coerceAtLeast(0L)
                        else -> maxOf(cloud.herbs, local.herbs).coerceAtLeast(0L)
                    },
                    electronics = when {
                        preferLocalBalances -> local.electronics.coerceAtLeast(0L)
                        authoritativeCloud -> cloud.electronics.coerceAtLeast(0L)
                        else -> maxOf(cloud.electronics, local.electronics).coerceAtLeast(0L)
                    },
                    rareParts = when {
                        preferLocalBalances -> local.rareParts.coerceAtLeast(0L)
                        authoritativeCloud -> cloud.rareParts.coerceAtLeast(0L)
                        else -> maxOf(cloud.rareParts, local.rareParts).coerceAtLeast(0L)
                    },
                    treasures = mergedTreasures
                )
            )
        }
    }
}
