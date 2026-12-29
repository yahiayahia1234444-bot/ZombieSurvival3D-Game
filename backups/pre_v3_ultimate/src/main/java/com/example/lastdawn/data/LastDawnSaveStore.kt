package com.example.lastdawn.data

import android.content.Context
import com.example.lastdawn.model.DynamicWorldEvent
import com.example.lastdawn.model.LastDawnEnding
import com.example.lastdawn.model.LastDawnSkill
import com.example.lastdawn.model.LastDawnStoryCatalog
import com.example.lastdawn.model.LastDawnSurvivalCatalog
import com.example.lastdawn.model.LastDawnVehicleKind
import com.example.lastdawn.model.LastDawnVehicleState
import com.example.lastdawn.model.LastDawnWeather
import com.example.lastdawn.model.LastDawnWorldBounds
import com.example.lastdawn.model.QuestStatus
import com.example.lastdawn.model.SettlementFacility
import org.json.JSONArray
import org.json.JSONObject

/**
 * Completely isolated save state for THE LAST DAWN – OPEN WORLD SURVIVAL.
 * Stored in its own SharedPreferences file ("the_last_dawn_save_v1"), never touching
 * the original game's PlayerProfile, LocalSaveStore, or Firestore documents.
 */
data class LastDawnSaveData(
    val version: Int = 1,
    val worldX: Float = LastDawnWorldBounds.ORIGIN_X,
    val worldZ: Float = LastDawnWorldBounds.ORIGIN_Z,
    val yaw: Float = 0f,
    val insideBuildingId: String? = null,
    val currentFloor: Int = 0,
    val hp: Float = 100f,
    val maxHp: Float = 100f,
    val stamina: Float = 100f,
    val hunger: Float = 100f,
    val thirst: Float = 100f,
    val cash: Int = 350,
    val level: Int = 1,
    val xp: Int = 0,
    val skillPoints: Int = 1,
    val skillLevels: Map<String, Int> = LastDawnSkill.entries.associate { it.name to 1 },
    val bagCapacity: Int = 32,
    val inventory: Map<String, Int> = mapOf(
        "ammo" to 60,
        "medkit" to 2,
        "bandage" to 4,
        "food" to 4,
        "water" to 4,
        "fuel" to 2,
        "scrap" to 10,
        "wood" to 14,
        "herbs" to 4,
        "gunpowder" to 4,
        "electronics" to 2,
        "repair_kit" to 1,
        "grenade" to 4
    ),
    val ownedWeapons: Set<String> = setOf("w_knife", "w_red9", "w_ak47"),
    val equippedWeaponId: String = "w_ak47",
    val secondaryWeaponId: String = "w_red9",
    val weaponUpgrades: Map<String, Int> = mapOf("w_red9" to 1, "w_ak47" to 1),
    val keysOwned: Set<String> = emptySet(),
    val documentsOwned: Set<String> = emptySet(),
    val unlockedDoors: Set<String> = emptySet(),
    val lootedContainers: Set<String> = emptySet(),
    val discoveredRegions: Set<String> = setOf("new_dawn", "greenbrook_village"),
    val discoveredSecrets: Set<String> = emptySet(),
    val factionReps: Map<String, Int> = LastDawnStoryCatalog.factions.associate { it.id to it.initialReputation },
    val unlockedCompanions: Set<String> = setOf("comp_layla"),
    val activeCompanionId: String? = "comp_layla",
    val companionTrust: Map<String, Int> = mapOf("comp_layla" to 25, "comp_tariq" to 15, "comp_nadia" to 10),
    val rescuedNpcs: Set<String> = emptySet(),
    val questStatuses: Map<String, QuestStatus> = mapOf(
        "mq_01_awakening" to QuestStatus.ACTIVE,
        "rs_01_village_rescue" to QuestStatus.AVAILABLE,
        "ex_01_fuel_route" to QuestStatus.AVAILABLE,
        "rg_01_scrap_haul" to QuestStatus.AVAILABLE
    ),
    val questProgress: Map<String, Int> = emptyMap(), // key: "questId:objId"
    val choiceFlags: Set<String> = emptySet(),
    val livingWorldFlags: Set<String> = emptySet(),
    val livingWorldLog: List<String> = listOf("Started survival in New Dawn Settlement."),
    val achievedEnding: LastDawnEnding? = null,
    val settlementLevels: Map<String, Int> = SettlementFacility.entries.associate { it.id to 1 },
    val settlementRescuedCount: Int = 2,
    val vehicles: List<LastDawnVehicleState> = LastDawnSurvivalCatalog.initialVehicles(),
    val mountedVehicleId: String? = null,
    val timeOfDayHours: Float = 17.6f,
    val dayNumber: Int = 1,
    val weather: LastDawnWeather = LastDawnWeather.CLEAR,
    val activeEvent: DynamicWorldEvent? = null,
    val zombiesKilled: Int = 0,
    val bossesKilled: Int = 0,
    val introSeen: Boolean = false,
    val companionOrder: String = "FOLLOW",
    val territoryControl: Map<String, String> = LastDawnStoryCatalog.initialTerritoryControl,
    val cameraDistance: Float = 4.6f,
    val cameraSensitivity: Float = 0.24f,
    val headlightsOn: Boolean = false,
    val hudButtonScale: Float = 1.0f,
    val hudOpacity: Float = 0.90f,
    val hudJoystickScale: Float = 1.0f,
    val cameraAngleMode: Int = 0,
    val qualityPreset: String = "MEDIUM",
    val musicVolume: Float = 0.55f,
    val sfxVolume: Float = 0.85f,
    val ambientVolume: Float = 0.65f,
    val savedAtMs: Long = System.currentTimeMillis()
)

class LastDawnSaveStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun save(userId: String, data: LastDawnSaveData) {
        val safeKey = keyFor(userId)
        val json = encode(data.copy(savedAtMs = System.currentTimeMillis()))
        prefs.edit().putString(safeKey, json).apply()
    }

    fun load(userId: String): LastDawnSaveData {
        val raw = prefs.getString(keyFor(userId), null) ?: return LastDawnSaveData()
        return runCatching { decode(raw) }.getOrElse { LastDawnSaveData() }
    }

    fun hasSave(userId: String): Boolean = prefs.contains(keyFor(userId))

    fun deleteSave(userId: String) {
        prefs.edit().remove(keyFor(userId)).apply()
    }

    private fun keyFor(userId: String): String =
        "save_${userId.ifBlank { "local" }.replace(Regex("[^a-zA-Z0-9_-]"), "_")}"

    companion object {
        const val PREFS_NAME = "the_last_dawn_save_v1"

        fun encode(d: LastDawnSaveData): String {
            val root = JSONObject()
            root.put("version", d.version)
            root.put("worldX", d.worldX.toDouble())
            root.put("worldZ", d.worldZ.toDouble())
            root.put("yaw", d.yaw.toDouble())
            if (d.insideBuildingId != null) root.put("insideBuildingId", d.insideBuildingId)
            root.put("currentFloor", d.currentFloor)
            root.put("hp", d.hp.toDouble())
            root.put("maxHp", d.maxHp.toDouble())
            root.put("stamina", d.stamina.toDouble())
            root.put("hunger", d.hunger.toDouble())
            root.put("thirst", d.thirst.toDouble())
            root.put("cash", d.cash)
            root.put("level", d.level)
            root.put("xp", d.xp)
            root.put("skillPoints", d.skillPoints)
            root.put("skillLevels", mapIntToJson(d.skillLevels))
            root.put("bagCapacity", d.bagCapacity)
            root.put("inventory", mapIntToJson(d.inventory))
            root.put("ownedWeapons", setToJson(d.ownedWeapons))
            root.put("equippedWeaponId", d.equippedWeaponId)
            root.put("secondaryWeaponId", d.secondaryWeaponId)
            root.put("weaponUpgrades", mapIntToJson(d.weaponUpgrades))
            root.put("keysOwned", setToJson(d.keysOwned))
            root.put("documentsOwned", setToJson(d.documentsOwned))
            root.put("unlockedDoors", setToJson(d.unlockedDoors))
            root.put("lootedContainers", setToJson(d.lootedContainers))
            root.put("discoveredRegions", setToJson(d.discoveredRegions))
            root.put("discoveredSecrets", setToJson(d.discoveredSecrets))
            root.put("factionReps", mapIntToJson(d.factionReps))
            root.put("unlockedCompanions", setToJson(d.unlockedCompanions))
            if (d.activeCompanionId != null) root.put("activeCompanionId", d.activeCompanionId)
            root.put("companionTrust", mapIntToJson(d.companionTrust))
            root.put("rescuedNpcs", setToJson(d.rescuedNpcs))
            val qs = JSONObject()
            d.questStatuses.forEach { (k, v) -> qs.put(k, v.name) }
            root.put("questStatuses", qs)
            root.put("questProgress", mapIntToJson(d.questProgress))
            root.put("choiceFlags", setToJson(d.choiceFlags))
            root.put("livingWorldFlags", setToJson(d.livingWorldFlags))
            val logArr = JSONArray()
            d.livingWorldLog.takeLast(40).forEach { logArr.put(it) }
            root.put("livingWorldLog", logArr)
            if (d.achievedEnding != null) root.put("achievedEnding", d.achievedEnding.name)
            root.put("settlementLevels", mapIntToJson(d.settlementLevels))
            root.put("settlementRescuedCount", d.settlementRescuedCount)
            val vArr = JSONArray()
            d.vehicles.forEach { v ->
                vArr.put(
                    JSONObject()
                        .put("id", v.id)
                        .put("kind", v.kind.name)
                        .put("worldX", v.worldX.toDouble())
                        .put("worldZ", v.worldZ.toDouble())
                        .put("yaw", v.yaw.toDouble())
                        .put("fuel", v.fuel.toDouble())
                        .put("durability", v.durability.toDouble())
                        .put("engineOn", v.engineOn)
                        .put("unlocked", v.unlocked)
                        .put("trunkItems", mapIntToJson(v.trunkItems))
                )
            }
            root.put("vehicles", vArr)
            if (d.mountedVehicleId != null) root.put("mountedVehicleId", d.mountedVehicleId)
            root.put("timeOfDayHours", d.timeOfDayHours.toDouble())
            root.put("dayNumber", d.dayNumber)
            root.put("weather", d.weather.name)
            root.put("zombiesKilled", d.zombiesKilled)
            root.put("bossesKilled", d.bossesKilled)
            root.put("introSeen", d.introSeen)
            root.put("companionOrder", d.companionOrder)
            val tcObj = JSONObject()
            d.territoryControl.forEach { (k, v) -> tcObj.put(k, v) }
            root.put("territoryControl", tcObj)
            root.put("cameraDistance", d.cameraDistance.toDouble())
            root.put("cameraSensitivity", d.cameraSensitivity.toDouble())
            root.put("headlightsOn", d.headlightsOn)
            root.put("hudButtonScale", d.hudButtonScale.toDouble())
            root.put("hudOpacity", d.hudOpacity.toDouble())
            root.put("hudJoystickScale", d.hudJoystickScale.toDouble())
            root.put("cameraAngleMode", d.cameraAngleMode)
            root.put("qualityPreset", d.qualityPreset)
            root.put("musicVolume", d.musicVolume.toDouble())
            root.put("sfxVolume", d.sfxVolume.toDouble())
            root.put("ambientVolume", d.ambientVolume.toDouble())
            root.put("savedAtMs", d.savedAtMs)
            return root.toString()
        }

        fun decode(raw: String): LastDawnSaveData {
            val r = JSONObject(raw)
            val default = LastDawnSaveData()
            val qsObj = r.optJSONObject("questStatuses")
            val qMap = mutableMapOf<String, QuestStatus>()
            if (qsObj != null) {
                qsObj.keys().forEach { k ->
                    qMap[k] = runCatching { QuestStatus.valueOf(qsObj.optString(k)) }.getOrDefault(QuestStatus.AVAILABLE)
                }
            } else {
                qMap.putAll(default.questStatuses)
            }
            val logArr = r.optJSONArray("livingWorldLog")
            val logs = if (logArr != null) {
                (0 until logArr.length()).mapNotNull { logArr.optString(it).takeIf { s -> s.isNotBlank() } }
            } else default.livingWorldLog

            val vArr = r.optJSONArray("vehicles")
            val vehicles = if (vArr != null && vArr.length() > 0) {
                (0 until vArr.length()).mapNotNull { i ->
                    val vo = vArr.optJSONObject(i) ?: return@mapNotNull null
                    val kind = runCatching { LastDawnVehicleKind.valueOf(vo.optString("kind")) }.getOrNull() ?: return@mapNotNull null
                    LastDawnVehicleState(
                        id = vo.optString("id"),
                        kind = kind,
                        worldX = vo.optDouble("worldX", LastDawnWorldBounds.ORIGIN_X.toDouble()).toFloat(),
                        worldZ = vo.optDouble("worldZ", LastDawnWorldBounds.ORIGIN_Z.toDouble()).toFloat(),
                        yaw = vo.optDouble("yaw", 0.0).toFloat(),
                        fuel = vo.optDouble("fuel", kind.maxFuel * 0.5).toFloat().coerceIn(0f, kind.maxFuel),
                        durability = vo.optDouble("durability", kind.maxDurability.toDouble()).toFloat().coerceIn(0f, kind.maxDurability),
                        engineOn = vo.optBoolean("engineOn", false),
                        unlocked = vo.optBoolean("unlocked", true),
                        trunkItems = jsonToMapInt(vo.optJSONObject("trunkItems"))
                    )
                }
            } else default.vehicles

            val endingRaw = r.optString("achievedEnding", "")
            val ending = endingRaw.takeIf { it.isNotBlank() }?.let { runCatching { LastDawnEnding.valueOf(it) }.getOrNull() }
            val weather = runCatching { LastDawnWeather.valueOf(r.optString("weather", "CLEAR")) }.getOrDefault(LastDawnWeather.CLEAR)

            return LastDawnSaveData(
                version = r.optInt("version", 1),
                worldX = LastDawnWorldBounds.clampWorld(r.optDouble("worldX", default.worldX.toDouble()).toFloat()),
                worldZ = LastDawnWorldBounds.clampWorld(r.optDouble("worldZ", default.worldZ.toDouble()).toFloat()),
                yaw = r.optDouble("yaw", 0.0).toFloat(),
                insideBuildingId = r.optString("insideBuildingId", "").takeIf { it.isNotBlank() },
                currentFloor = r.optInt("currentFloor", 0).coerceIn(0, 1),
                hp = r.optDouble("hp", 100.0).toFloat().coerceIn(1f, 300f),
                maxHp = r.optDouble("maxHp", 100.0).toFloat().coerceIn(100f, 300f),
                stamina = r.optDouble("stamina", 100.0).toFloat().coerceIn(0f, 100f),
                hunger = r.optDouble("hunger", 100.0).toFloat().coerceIn(0f, 100f),
                thirst = r.optDouble("thirst", 100.0).toFloat().coerceIn(0f, 100f),
                cash = r.optInt("cash", default.cash).coerceAtLeast(0),
                level = r.optInt("level", 1).coerceAtLeast(1),
                xp = r.optInt("xp", 0).coerceAtLeast(0),
                skillPoints = r.optInt("skillPoints", 1).coerceAtLeast(0),
                skillLevels = jsonToMapInt(r.optJSONObject("skillLevels")).ifEmpty { default.skillLevels },
                bagCapacity = r.optInt("bagCapacity", 32).coerceAtLeast(20),
                inventory = jsonToMapInt(r.optJSONObject("inventory")).ifEmpty { default.inventory },
                ownedWeapons = jsonToSet(r.optJSONArray("ownedWeapons")).ifEmpty { default.ownedWeapons },
                equippedWeaponId = r.optString("equippedWeaponId", default.equippedWeaponId),
                secondaryWeaponId = r.optString("secondaryWeaponId", default.secondaryWeaponId),
                weaponUpgrades = jsonToMapInt(r.optJSONObject("weaponUpgrades")).ifEmpty { default.weaponUpgrades },
                keysOwned = jsonToSet(r.optJSONArray("keysOwned")),
                documentsOwned = jsonToSet(r.optJSONArray("documentsOwned")),
                unlockedDoors = jsonToSet(r.optJSONArray("unlockedDoors")),
                lootedContainers = jsonToSet(r.optJSONArray("lootedContainers")),
                discoveredRegions = jsonToSet(r.optJSONArray("discoveredRegions")).ifEmpty { default.discoveredRegions },
                discoveredSecrets = jsonToSet(r.optJSONArray("discoveredSecrets")),
                factionReps = jsonToMapInt(r.optJSONObject("factionReps")).ifEmpty { default.factionReps },
                unlockedCompanions = jsonToSet(r.optJSONArray("unlockedCompanions")).ifEmpty { default.unlockedCompanions },
                activeCompanionId = r.optString("activeCompanionId", "").takeIf { it.isNotBlank() },
                companionTrust = jsonToMapInt(r.optJSONObject("companionTrust")).ifEmpty { default.companionTrust },
                rescuedNpcs = jsonToSet(r.optJSONArray("rescuedNpcs")),
                questStatuses = qMap,
                questProgress = jsonToMapInt(r.optJSONObject("questProgress")),
                choiceFlags = jsonToSet(r.optJSONArray("choiceFlags")),
                livingWorldFlags = jsonToSet(r.optJSONArray("livingWorldFlags")),
                livingWorldLog = logs,
                achievedEnding = ending,
                settlementLevels = jsonToMapInt(r.optJSONObject("settlementLevels")).ifEmpty { default.settlementLevels },
                settlementRescuedCount = r.optInt("settlementRescuedCount", 2).coerceAtLeast(0),
                vehicles = vehicles,
                mountedVehicleId = r.optString("mountedVehicleId", "").takeIf { it.isNotBlank() },
                timeOfDayHours = r.optDouble("timeOfDayHours", 8.5).toFloat().coerceIn(0f, 23.99f),
                dayNumber = r.optInt("dayNumber", 1).coerceAtLeast(1),
                weather = weather,
                zombiesKilled = r.optInt("zombiesKilled", 0).coerceAtLeast(0),
                bossesKilled = r.optInt("bossesKilled", 0).coerceAtLeast(0),
                introSeen = r.optBoolean("introSeen", false),
                companionOrder = r.optString("companionOrder", "FOLLOW").ifBlank { "FOLLOW" },
                territoryControl = r.optJSONObject("territoryControl")?.let { obj ->
                    buildMap { obj.keys().forEach { k -> put(k, obj.optString(k, "neutral")) } }
                }?.ifEmpty { default.territoryControl } ?: default.territoryControl,
                cameraDistance = r.optDouble("cameraDistance", default.cameraDistance.toDouble()).toFloat().coerceIn(3.2f, 14.5f),
                cameraSensitivity = r.optDouble("cameraSensitivity", 0.24).toFloat().coerceIn(0.08f, 0.55f),
                headlightsOn = r.optBoolean("headlightsOn", false),
                hudButtonScale = r.optDouble("hudButtonScale", 1.0).toFloat().coerceIn(0.75f, 1.35f),
                hudOpacity = r.optDouble("hudOpacity", 0.90).toFloat().coerceIn(0.45f, 1.0f),
                hudJoystickScale = r.optDouble("hudJoystickScale", 1.0).toFloat().coerceIn(0.75f, 1.35f),
                cameraAngleMode = r.optInt("cameraAngleMode", 0).coerceIn(0, 2),
                qualityPreset = r.optString("qualityPreset", "MEDIUM").ifBlank { "MEDIUM" },
                musicVolume = r.optDouble("musicVolume", 0.55).toFloat().coerceIn(0f, 1f),
                sfxVolume = r.optDouble("sfxVolume", 0.85).toFloat().coerceIn(0f, 1f),
                ambientVolume = r.optDouble("ambientVolume", 0.65).toFloat().coerceIn(0f, 1f),
                savedAtMs = r.optLong("savedAtMs", System.currentTimeMillis())
            )
        }

        private fun mapIntToJson(map: Map<String, Int>): JSONObject = JSONObject().apply {
            map.forEach { (k, v) -> put(k, v) }
        }

        private fun jsonToMapInt(obj: JSONObject?): Map<String, Int> {
            if (obj == null) return emptyMap()
            val out = mutableMapOf<String, Int>()
            obj.keys().forEach { k -> out[k] = obj.optInt(k, 0) }
            return out
        }

        private fun setToJson(set: Set<String>): JSONArray = JSONArray().apply {
            set.forEach { put(it) }
        }

        private fun jsonToSet(arr: JSONArray?): Set<String> {
            if (arr == null) return emptySet()
            return (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }.toSet()
        }
    }
}
