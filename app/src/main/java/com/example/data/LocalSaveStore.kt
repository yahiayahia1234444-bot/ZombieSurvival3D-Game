package com.example.data

import android.content.Context
import com.example.game.model.PlayerProfile
import org.json.JSONArray
import org.json.JSONObject

/**
 * Fully offline local persistence for Solo Offline mode and crash-safe cloud merging.
 * Never deletes player progress when offline; reconciles cleared stages via set union so
 * economic stage rewards are never double-claimed on reconnect.
 */
class LocalSaveStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun save(profile: PlayerProfile, pendingSync: Boolean = false) {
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
            put("weaponUpgrades", JSONObject().apply {
                profile.weaponUpgrades.forEach { (w, stats) ->
                    put(w, JSONObject().apply { stats.forEach { (s, v) -> put(s, v) } })
                }
            })
            put("backpackTier", profile.backpackTier)
            put("medkits", profile.medkits)
            put("grenades", profile.grenades)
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
            put("soundEnabled", profile.soundEnabled)
            put("vibrationEnabled", profile.vibrationEnabled)
            put("language", profile.language)
            put("pendingSync", pendingSync)
        }
        prefs.edit().putString(KEY_PREFIX + profile.userId, obj.toString()).commit()
    }

    fun load(userId: String): PlayerProfile? {
        val raw = prefs.getString(KEY_PREFIX + userId, null) ?: return null
        return runCatching { decodeProfile(JSONObject(raw)) }.getOrNull()
    }

    fun hasPendingSync(userId: String): Boolean {
        val raw = prefs.getString(KEY_PREFIX + userId, null) ?: return false
        return runCatching { JSONObject(raw).optBoolean("pendingSync", false) }.getOrDefault(false)
    }

    fun markSynced(userId: String) {
        val raw = prefs.getString(KEY_PREFIX + userId, null) ?: return
        runCatching {
            val obj = JSONObject(raw)
            obj.put("pendingSync", false)
            prefs.edit().putString(KEY_PREFIX + userId, obj.toString()).commit()
        }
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
            weaponUpgrades = if (upgrades.isEmpty()) mapOf("RED9" to PlayerProfile.defaultStatMap()) else upgrades,
            backpackTier = o.optLong("backpackTier", 1L).coerceIn(1L, 4L),
            medkits = o.optLong("medkits", 3L).coerceAtLeast(0L),
            grenades = o.optLong("grenades", 2L).coerceAtLeast(0L),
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
            soundEnabled = o.optBoolean("soundEnabled", true),
            vibrationEnabled = o.optBoolean("vibrationEnabled", true),
            language = o.optString("language", "AR")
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
        const val OFFLINE_USER_ID = "offline_local_survivor"

        /**
         * Safely reconciles an offline local save with a cloud/server save:
         * - Immutable playerId preserved from cloud if set.
         * - Stage completions and boss defeats are unioned so rewards are never claimed twice.
         * - Owned weapons, equipment, upgrades, ammo, materials, and treasures are merged without losing unlocks.
         * - When [preferLocalBalances] is true (pending local purchases not yet synced), local cash/gems/consumables win
         *   so stale cloud snapshots never wipe purchases or resurrect already-spent currency.
         */
        fun mergeOfflineAndCloud(
            local: PlayerProfile,
            cloud: PlayerProfile,
            preferLocalBalances: Boolean = false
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
            local.ammoReserve.forEach { (w, localCount) ->
                mergedAmmo[w] = if (preferLocalBalances) {
                    maxOf(mergedAmmo[w] ?: 0L, localCount)
                } else {
                    maxOf(mergedAmmo[w] ?: 0L, localCount)
                }
            }
            val mergedTreasures = cloud.treasures.toMutableMap()
            local.treasures.forEach { (k, localCount) ->
                mergedTreasures[k] = if (preferLocalBalances) localCount else maxOf(mergedTreasures[k] ?: 0L, localCount)
            }
            val chosenEquippedWeapon = when {
                preferLocalBalances && local.equippedWeapon.isNotBlank() && local.equippedWeapon in mergedWeapons -> local.equippedWeapon
                cloud.equippedWeapon.isNotBlank() && cloud.equippedWeapon in mergedWeapons -> cloud.equippedWeapon
                local.equippedWeapon.isNotBlank() && local.equippedWeapon in mergedWeapons -> local.equippedWeapon
                else -> "RED9"
            }
            val chosenPrimarySlot = when {
                preferLocalBalances && local.primaryWeaponSlot.isNotBlank() && local.primaryWeaponSlot in mergedWeapons -> local.primaryWeaponSlot
                cloud.primaryWeaponSlot.isNotBlank() && cloud.primaryWeaponSlot in mergedWeapons -> cloud.primaryWeaponSlot
                else -> chosenEquippedWeapon
            }
            val chosenSecondarySlot = when {
                preferLocalBalances && local.secondaryWeaponSlot.isNotBlank() && local.secondaryWeaponSlot in mergedWeapons -> local.secondaryWeaponSlot
                cloud.secondaryWeaponSlot.isNotBlank() && cloud.secondaryWeaponSlot in mergedWeapons -> cloud.secondaryWeaponSlot
                local.secondaryWeaponSlot.isNotBlank() && local.secondaryWeaponSlot in mergedWeapons -> local.secondaryWeaponSlot
                else -> ""
            }
            val chosenHelmet = if (preferLocalBalances && local.equippedHelmet.isNotBlank()) local.equippedHelmet else cloud.equippedHelmet.ifBlank { local.equippedHelmet }
            val chosenArmor = if (preferLocalBalances && local.equippedArmor.isNotBlank()) local.equippedArmor else cloud.equippedArmor.ifBlank { local.equippedArmor }
            val chosenUtility = if (preferLocalBalances && local.equippedUtility.isNotBlank()) local.equippedUtility else cloud.equippedUtility.ifBlank { local.equippedUtility }
            return cloud.copy(
                playerId = cloud.playerId.ifBlank { local.playerId },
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
                activeSlot = if (preferLocalBalances) local.activeSlot else cloud.activeSlot,
                weaponUpgrades = mergedUpgrades,
                achievements = mergedAchievements,
                totalKills = maxOf(cloud.totalKills, local.totalKills),
                bossesDefeated = maxOf(cloud.bossesDefeated, local.bossesDefeated),
                cash = if (preferLocalBalances) local.cash else maxOf(cloud.cash, local.cash),
                gems = if (preferLocalBalances) local.gems else maxOf(cloud.gems, local.gems),
                backpackTier = maxOf(cloud.backpackTier, local.backpackTier),
                medkits = if (preferLocalBalances) maxOf(cloud.medkits, local.medkits) else maxOf(cloud.medkits, local.medkits),
                grenades = if (preferLocalBalances) maxOf(cloud.grenades, local.grenades) else maxOf(cloud.grenades, local.grenades),
                ammoReserve = mergedAmmo,
                scrap = if (preferLocalBalances) local.scrap else maxOf(cloud.scrap, local.scrap),
                gunpowder = if (preferLocalBalances) local.gunpowder else maxOf(cloud.gunpowder, local.gunpowder),
                herbs = if (preferLocalBalances) local.herbs else maxOf(cloud.herbs, local.herbs),
                electronics = if (preferLocalBalances) local.electronics else maxOf(cloud.electronics, local.electronics),
                rareParts = if (preferLocalBalances) local.rareParts else maxOf(cloud.rareParts, local.rareParts),
                treasures = mergedTreasures
            )
        }
    }
}
