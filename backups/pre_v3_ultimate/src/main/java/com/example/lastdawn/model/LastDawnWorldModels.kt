package com.example.lastdawn.model

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot

/**
 * Scalable 300,000 × 300,000 world coordinate system for THE LAST DAWN.
 * Divided into 500 × 500 streaming sectors of 600 × 600 units each.
 * Only a 3×3 neighborhood of sectors is ever loaded in memory at runtime.
 */
object LastDawnWorldBounds {
    const val WORLD_SIZE: Float = 300_000f
    const val HALF_WORLD: Float = WORLD_SIZE / 2f
    const val SECTOR_SIZE: Float = 600f
    const val GRID_DIM: Int = 500 // 500 * 600 = 300,000

    /** Starting hub near center (150,000, 150,000) so players can expand in every direction. */
    const val ORIGIN_X: Float = 150_000f
    const val ORIGIN_Z: Float = 150_000f

    fun sectorX(worldX: Float): Int = floor(worldX / SECTOR_SIZE).toInt().coerceIn(0, GRID_DIM - 1)
    fun sectorZ(worldZ: Float): Int = floor(worldZ / SECTOR_SIZE).toInt().coerceIn(0, GRID_DIM - 1)
    fun sectorKey(sx: Int, sz: Int): String = "${sx}_${sz}"

    fun clampWorld(v: Float): Float = v.coerceIn(20f, WORLD_SIZE - 20f)
}

enum class LastDawnBiome(
    val pbrGround: String,
    val pbrRoad: String,
    val groundR: Float,
    val groundG: Float,
    val groundB: Float,
    val fogR: Float,
    val fogG: Float,
    val fogB: Float
) {
    CITY("concrete", "asphalt", 0.34f, 0.35f, 0.37f, 0.38f, 0.43f, 0.48f),
    RESIDENTIAL("forest_moss", "asphalt", 0.28f, 0.36f, 0.25f, 0.45f, 0.52f, 0.56f),
    VILLAGE("forest_moss", "desert_sand", 0.32f, 0.40f, 0.24f, 0.50f, 0.56f, 0.54f),
    FOREST("forest_moss", "bark", 0.20f, 0.34f, 0.19f, 0.32f, 0.42f, 0.36f),
    MOUNTAIN("snow", "concrete", 0.62f, 0.66f, 0.72f, 0.56f, 0.64f, 0.72f),
    RIVER("desert_sand", "asphalt", 0.24f, 0.38f, 0.46f, 0.40f, 0.52f, 0.60f),
    INDUSTRIAL("industrial_hazard", "airport_tarmac", 0.30f, 0.28f, 0.26f, 0.42f, 0.38f, 0.34f),
    HOSPITAL("hospital_tile", "asphalt", 0.52f, 0.56f, 0.58f, 0.44f, 0.52f, 0.55f),
    AIRPORT("airport_tarmac", "asphalt", 0.36f, 0.37f, 0.38f, 0.48f, 0.52f, 0.58f),
    MILITARY("desert_sand", "airport_tarmac", 0.44f, 0.40f, 0.32f, 0.52f, 0.48f, 0.40f),
    BUNKER("concrete", "metal_rusted", 0.24f, 0.26f, 0.29f, 0.18f, 0.22f, 0.26f),
    LAB("hospital_tile", "metal_rusted", 0.40f, 0.46f, 0.50f, 0.24f, 0.34f, 0.38f),
    SETTLEMENT("wood_crate", "desert_sand", 0.34f, 0.40f, 0.28f, 0.46f, 0.54f, 0.50f)
}

enum class LastDawnWeather(val labelAr: String, val labelEn: String) {
    CLEAR("صحو", "Clear"),
    CLOUDY("غائم", "Cloudy"),
    RAIN("مطر", "Rain"),
    FOG("ضباب", "Fog"),
    STORM("عاصفة", "Storm")
}

enum class RegionCategory {
    SETTLEMENT, VILLAGE, CITY, RESIDENTIAL, FOREST, MOUNTAIN, RIVER,
    INDUSTRIAL, HOSPITAL, SCHOOL, MALL, FUEL, AIRPORT, BUNKER, LAB, MILITARY,
    POLICE, UNIVERSITY, APARTMENTS, RESTAURANT, BRIDGE, DOCKS
}

data class LastDawnRegionDef(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val descAr: String,
    val descEn: String,
    val category: RegionCategory,
    val biome: LastDawnBiome,
    val centerX: Float,
    val centerZ: Float,
    val radius: Float,
    val dangerLevel: Int, // 1..5
    val zombieDensity: Int, // max active in local streaming ring
    val discoveredAtStart: Boolean = false,
    val factionId: String? = null,
    val secretHintAr: String = "",
    val secretHintEn: String = ""
)

enum class BuildingKind(val labelAr: String, val labelEn: String, val pbrWall: String, val pbrFloor: String) {
    HOUSE("منزل", "House", "concrete", "wood_crate"),
    HOSPITAL("مستشفى", "Hospital", "concrete", "hospital_tile"),
    SHOP("متجر", "Store", "concrete", "asphalt"),
    MALL("مركز تجاري", "Mall", "concrete", "hospital_tile"),
    HOTEL("فندق", "Hotel", "concrete", "wood_crate"),
    SCHOOL("مدرسة", "School", "concrete", "hospital_tile"),
    GOVERNMENT("مبنى حكومي", "Gov Building", "concrete", "airport_tarmac"),
    LAB("مختبر سري", "Secret Lab", "metal_rusted", "hospital_tile"),
    FUEL_STATION("محطة وقود", "Fuel Station", "industrial_hazard", "asphalt"),
    BUNKER("ملجأ/نفق", "Tunnel Bunker", "concrete", "metal_rusted"),
    WAREHOUSE("مستودع", "Warehouse", "metal_rusted", "concrete"),
    BARRACKS("ثكنة", "Barracks", "desert_sand", "concrete"),
    POLICE("مركز شرطة", "Police Station", "concrete", "airport_tarmac"),
    UNIVERSITY("جامعة", "University", "concrete", "hospital_tile"),
    APARTMENT("عمارة سكنية", "Apartments", "concrete", "wood_crate"),
    RESTAURANT("مطعم", "Restaurant", "wood_crate", "hospital_tile"),
    TERMINAL("صالة مطار", "Airport Terminal", "metal_rusted", "airport_tarmac")
}

data class WaterBodyDef(val id: String, val centerX: Float, val centerZ: Float, val width: Float, val depth: Float, val isRiver: Boolean = false)
data class BridgeDef(val id: String, val x1: Float, val z1: Float, val x2: Float, val z2: Float, val width: Float = 11f)
data class TunnelArchDef(val id: String, val worldX: Float, val worldZ: Float, val yaw: Float = 0f, val width: Float = 12f)
data class SmokeFireEmitter(val worldX: Float, val worldZ: Float, val kind: String) // "CAMPFIRE", "SMOKE", "FIRE"

enum class DoorLockType {
    OPEN,
    LOCKED_KEY,
    LOCKED_QUEST
}

data class InteriorRoomDef(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val floor: Int,
    val relX: Float,
    val relZ: Float,
    val width: Float,
    val depth: Float,
    val furnitureKind: String, // "BED", "DESK", "SHELF", "MED_TABLE", "CONSOLE", "LOCKER", "COUNTER"
    val isSecretRoom: Boolean = false
)

data class LootContainerDef(
    val id: String,
    val labelAr: String,
    val labelEn: String,
    val floor: Int,
    val relX: Float,
    val relZ: Float,
    val items: Map<String, Int>,
    val cashReward: Int = 0,
    val grantsKeyId: String? = null,
    val grantsDocId: String? = null,
    val unlocksSecretId: String? = null
)

data class EnterableBuildingDef(
    val id: String,
    val regionId: String,
    val nameAr: String,
    val nameEn: String,
    val kind: BuildingKind,
    val worldX: Float,
    val worldZ: Float,
    val width: Float,
    val depth: Float,
    val floors: Int,
    val doorSide: String = "SOUTH", // SOUTH / NORTH / EAST / WEST
    val lockType: DoorLockType = DoorLockType.OPEN,
    val requiredKeyId: String? = null,
    val requiredQuestId: String? = null,
    val wallR: Float = 0.62f,
    val wallG: Float = 0.60f,
    val wallB: Float = 0.56f,
    val rooms: List<InteriorRoomDef>,
    val containers: List<LootContainerDef>,
    val hasStairs: Boolean = floors > 1,
    val indoorZombies: Int = 0
)

enum class LastDawnZombieType(
    val labelAr: String,
    val labelEn: String,
    val glbAsset: String,
    val maxHp: Int,
    val damage: Int,
    val speed: Float,
    val aggroRange: Float,
    val hearingRange: Float,
    val xpReward: Int,
    val scale: Float,
    val armorFactor: Float = 1.0f,
    val isRanged: Boolean = false,
    val isBoss: Boolean = false
) {
    WALKER("زومبي عادي", "Walker", "zombie_walker.glb", 70, 10, 2.3f, 22f, 26f, 18, 1.0f),
    RUNNER("زومبي سريع", "Runner", "zombie_hazmat_runner.glb", 58, 13, 4.4f, 28f, 32f, 26, 0.96f),
    BRUTE("زومبي ضخم", "Brute", "zombie_brute_giant.glb", 210, 24, 2.0f, 24f, 28f, 55, 1.28f),
    ARMORED("زومبي مدرّع", "Armored", "zombie_armored_guard.glb", 160, 16, 2.4f, 25f, 30f, 48, 1.08f, armorFactor = 0.62f),
    MUTANT("زومبي متحوّل", "Mutant", "zombie_spitter_mutant.glb", 125, 18, 2.9f, 30f, 34f, 45, 1.06f, isRanged = true),
    BOSS_TYRANT("الزعيم الطاغية", "Tyrant Boss", "zombie_boss_tyrant.glb", 780, 34, 2.6f, 38f, 44f, 240, 1.52f, armorFactor = 0.78f, isBoss = true),
    BOSS_COLOSSUS("الزعيم العملاق", "Bio-Colossus", "zombie_boss_colossus.glb", 1150, 42, 2.4f, 42f, 50f, 380, 1.72f, armorFactor = 0.72f, isRanged = true, isBoss = true)
}

enum class ZombieAiState {
    IDLE_PATROL,
    INVESTIGATE_NOISE,
    CHASE,
    SEARCH_LAST_SEEN,
    ATTACK
}

data class RoadSegment(
    val x1: Float,
    val z1: Float,
    val x2: Float,
    val z2: Float,
    val width: Float = 9f,
    val label: String = ""
)

data class WildlifeDef(
    val id: String,
    val kind: String, // DEER, WOLF, BIRD
    val x: Float,
    val z: Float,
    val vx: Float,
    val vz: Float
)

data class WorldPropInstance(
    val x: Float,
    val z: Float,
    val kind: String, // TREE, PINE, LAMP, ROCK, CAR_WRECK, BARRICADE, CRATE
    val scale: Float,
    val yaw: Float
)

/**
 * Hand-crafted connected world geography inside the 300,000 × 300,000 coordinate grid.
 * Regions around ORIGIN_X/ORIGIN_Z (150,000, 150,000) form the immediately playable connected
 * valley with real walkable/driveable roads linking every biome, while streaming coordinates
 * scale seamlessly across all 500 × 500 sectors.
 */
object LastDawnWorldCatalog {
    private const val OX = LastDawnWorldBounds.ORIGIN_X
    private const val OZ = LastDawnWorldBounds.ORIGIN_Z

    val regions: List<LastDawnRegionDef> = listOf(
        LastDawnRegionDef(
            id = "new_dawn", nameAr = "مستوطنة الفجر الجديد", nameEn = "New Dawn Settlement",
            descAr = "ملاذك الآمن الأول ونقطة البداية التي يمكنك تطويرها واستقبال الناجين فيها.",
            descEn = "Your starting survivor haven that grows as you rescue people and upgrade facilities.",
            category = RegionCategory.SETTLEMENT, biome = LastDawnBiome.SETTLEMENT,
            centerX = OX, centerZ = OZ, radius = 90f, dangerLevel = 1, zombieDensity = 2,
            discoveredAtStart = true, factionId = "dawnkeepers"
        ),
        LastDawnRegionDef(
            id = "greenbrook_village", nameAr = "قرية الوادي الأخضر", nameEn = "Greenbrook Village",
            descAr = "قرية ريفية هادئة تعرضت لهجوم مفاجئ؛ إنقاذها يحوّلها إلى مستوطنة حليفة.",
            descEn = "A rural village struck by the outbreak; rescuing it transforms it into an allied outpost.",
            category = RegionCategory.VILLAGE, biome = LastDawnBiome.VILLAGE,
            centerX = OX + 125f, centerZ = OZ - 25f, radius = 95f, dangerLevel = 1, zombieDensity = 5,
            discoveredAtStart = true, factionId = "dawnkeepers",
            secretHintAr = "بئر قديم خلف بيت العمدة", secretHintEn = "Old well behind the mayor's house"
        ),
        LastDawnRegionDef(
            id = "fuel_outpost", nameAr = "محطة الوقود الشرقية", nameEn = "Eastside Fuel Station",
            descAr = "نقطة التزود بالوقود وتصليح المركبات على الطريق السريع.",
            descEn = "Highway gas station with fuel drums, repair parts, and a stranded pickup truck.",
            category = RegionCategory.FUEL, biome = LastDawnBiome.CITY,
            centerX = OX + 65f, centerZ = OZ + 85f, radius = 65f, dangerLevel = 1, zombieDensity = 4,
            discoveredAtStart = false
        ),
        LastDawnRegionDef(
            id = "oakwood_suburbs", nameAr = "أحياء البلوط السكنية", nameEn = "Oakwood Suburbs",
            descAr = "شوارع سكنية مليئة بالبيوت القابلة للدخول ومذكرات العائلة المفقودة.",
            descEn = "Residential streets packed with enterable houses and clues to your missing family.",
            category = RegionCategory.RESIDENTIAL, biome = LastDawnBiome.RESIDENTIAL,
            centerX = OX - 125f, centerZ = OZ - 10f, radius = 105f, dangerLevel = 2, zombieDensity = 7,
            discoveredAtStart = false
        ),
        LastDawnRegionDef(
            id = "metro_city", nameAr = "المدينة الرئيسية", nameEn = "Central Metro City",
            descAr = "قلب الحضارة المنهارة بأبراجه وشوارعه وفنادقه ومبناه الحكومي.",
            descEn = "Collapsed urban core featuring towers, streets, hotels, and the government hall.",
            category = RegionCategory.CITY, biome = LastDawnBiome.CITY,
            centerX = OX - 15f, centerZ = OZ - 165f, radius = 135f, dangerLevel = 3, zombieDensity = 12,
            discoveredAtStart = false, factionId = "iron_syndicate"
        ),
        LastDawnRegionDef(
            id = "mercy_hospital", nameAr = "مستشفى الرحمة المركزي", nameEn = "Mercy Central Hospital",
            descAr = "مركز طبي متعدد الغرف يحتوي على أدوية ومفاتيح المختبر السري.",
            descEn = "Multi-room medical complex holding vital supplies and hints to the hidden bio-lab.",
            category = RegionCategory.HOSPITAL, biome = LastDawnBiome.HOSPITAL,
            centerX = OX + 135f, centerZ = OZ - 175f, radius = 90f, dangerLevel = 3, zombieDensity = 9,
            discoveredAtStart = false, secretHintAr = "أرشيف الطابق العلوي خلف الباب المغلق", secretHintEn = "Upper-floor archive behind the locked door"
        ),
        LastDawnRegionDef(
            id = "horizon_mall", nameAr = "المركز التجاري الكبير", nameEn = "Grand Horizon Mall",
            descAr = "مول ضخم يضم متاجر أسلحة وموارد وحصار زومبي سريع.",
            descEn = "Sprawling mall packed with supply shops, loot lockers, and fast runners.",
            category = RegionCategory.MALL, biome = LastDawnBiome.CITY,
            centerX = OX - 175f, centerZ = OZ - 155f, radius = 95f, dangerLevel = 3, zombieDensity = 10,
            discoveredAtStart = false
        ),
        LastDawnRegionDef(
            id = "north_school", nameAr = "مدرسة الفجر الثانوية", nameEn = "Dawn High School",
            descAr = "تحولت إلى مأوى مؤقت للناجين قبل سقوطها؛ تحوي أدلة إجلاء.",
            descEn = "Former evacuation shelter containing classrooms, lockers, and missing-family logs.",
            category = RegionCategory.SCHOOL, biome = LastDawnBiome.RESIDENTIAL,
            centerX = OX - 140f, centerZ = OZ + 125f, radius = 85f, dangerLevel = 2, zombieDensity = 6,
            discoveredAtStart = false
        ),
        LastDawnRegionDef(
            id = "whisper_river", nameAr = "نهر الهمس وبحيراته", nameEn = "Whisper River & Lakes",
            descAr = "ضفاف مائية توفر مياهاً عذبة وأسماكاً وطريقاً مختصراً للمستوطنات.",
            descEn = "Riverbanks and lakes providing fresh water, wildlife, and backroad crossings.",
            category = RegionCategory.RIVER, biome = LastDawnBiome.RIVER,
            centerX = OX + 215f, centerZ = OZ + 95f, radius = 105f, dangerLevel = 2, zombieDensity = 5,
            discoveredAtStart = false
        ),
        LastDawnRegionDef(
            id = "pine_peaks", nameAr = "غابات الصنوبر والجبال", nameEn = "Pinewood & Frost Peaks",
            descAr = "غابات كثيفة تمتد نحو القمم الباردة مع حيوانات برية ومخابئ مخفية.",
            descEn = "Dense pine forests climbing toward snowy ridges with wildlife and hidden stashes.",
            category = RegionCategory.FOREST, biome = LastDawnBiome.FOREST,
            centerX = OX + 295f, centerZ = OZ - 135f, radius = 140f, dangerLevel = 3, zombieDensity = 8,
            discoveredAtStart = false, secretHintAr = "كوخ صياد مخفي شمال البحيرة", secretHintEn = "Hidden ranger cabin north of the ridge"
        ),
        LastDawnRegionDef(
            id = "frost_ridge", nameAr = "قمم الصقيع", nameEn = "Frost Ridge Mountains",
            descAr = "منطقة جبلية باردة تطل على الوادي كله وتضم برج راديو مهجوراً.",
            descEn = "High alpine ridge overlooking the valley with an abandoned relay tower.",
            category = RegionCategory.MOUNTAIN, biome = LastDawnBiome.MOUNTAIN,
            centerX = OX + 240f, centerZ = OZ - 320f, radius = 130f, dangerLevel = 4, zombieDensity = 7,
            discoveredAtStart = false
        ),
        LastDawnRegionDef(
            id = "rust_industrial", nameAr = "المنطقة الصناعية الثقيلة", nameEn = "Rustworks Industrial",
            descAr = "مصانع ومستودعات غنية بالخردة وقطع تصليح السيارات مع زومبي مدرّعين.",
            descEn = "Factories and warehouses rich in scrap and vehicle parts guarded by armored dead.",
            category = RegionCategory.INDUSTRIAL, biome = LastDawnBiome.INDUSTRIAL,
            centerX = OX - 25f, centerZ = OZ + 235f, radius = 120f, dangerLevel = 3, zombieDensity = 10,
            discoveredAtStart = false, factionId = "red_horizon"
        ),
        LastDawnRegionDef(
            id = "skyline_airport", nameAr = "المطار الدولي المهجور", nameEn = "Skyline Intl Airport",
            descAr = "مدرجات واسعة ومبنى مسافرين ونهاية محتملة للإجلاء الجوي.",
            descEn = "Wide runways and terminal complex offering a possible aerial evacuation route.",
            category = RegionCategory.AIRPORT, biome = LastDawnBiome.AIRPORT,
            centerX = OX + 225f, centerZ = OZ + 280f, radius = 135f, dangerLevel = 4, zombieDensity = 12,
            discoveredAtStart = false
        ),
        LastDawnRegionDef(
            id = "metro_bunker", nameAr = "أنفاق المترو والملجأ 07", nameEn = "Metro Tunnel & Bunker 07",
            descAr = "ملجأ أرضي محصن يربط المدينة بالمختبر عبر أنفاق مظلمة.",
            descEn = "Reinforced underground shelter connecting the metro core to secret tunnels.",
            category = RegionCategory.BUNKER, biome = LastDawnBiome.BUNKER,
            centerX = OX - 260f, centerZ = OZ + 25f, radius = 95f, dangerLevel = 4, zombieDensity = 10,
            discoveredAtStart = false, secretHintAr = "بوابة الصيانة الجانبية برمز التردد", secretHintEn = "Side maintenance hatch linked to the radio code"
        ),
        LastDawnRegionDef(
            id = "iron_base", nameAr = "القاعدة العسكرية المهجورة", nameEn = "Fort Iron Military Base",
            descAr = "قاعدة محصنة فيها أسلحة ثقيلة وجيب تكتيكي وحارس عملاق.",
            descEn = "Fortified military base guarding heavy weapons, a tactical jeep, and a tyrant boss.",
            category = RegionCategory.MILITARY, biome = LastDawnBiome.MILITARY,
            centerX = OX - 275f, centerZ = OZ - 295f, radius = 125f, dangerLevel = 5, zombieDensity = 13,
            discoveredAtStart = false, factionId = "iron_syndicate"
        ),
        LastDawnRegionDef(
            id = "helix_lab", nameAr = "المختبر السري HELIX", nameEn = "Secret HELIX Bio-Lab",
            descAr = "مصدر الوباء الحقيقي حيث تنكشف كل الخيانات وتُحسم نهاية القصة.",
            descEn = "Ground zero of the outbreak where betrayals surface and the ending is decided.",
            category = RegionCategory.LAB, biome = LastDawnBiome.LAB,
            centerX = OX - 55f, centerZ = OZ - 365f, radius = 105f, dangerLevel = 5, zombieDensity = 14,
            discoveredAtStart = false, factionId = "lab_remnants",
            secretHintAr = "غرفة البيانات الحمراء تحت الأرض", secretHintEn = "Crimson data vault beneath the lab wing"
        )
    )

    val roads: List<RoadSegment> = listOf(
        // East-West highway through New Dawn
        RoadSegment(OX - 260f, OZ, OX + 220f, OZ, 10f, "Highway East-West"),
        // North-South spine connecting Lab -> City -> New Dawn -> Industrial
        RoadSegment(OX, OZ - 365f, OX, OZ + 240f, 10f, "Central Spine"),
        // City ring & Hospital / Mall links
        RoadSegment(OX - 175f, OZ - 160f, OX + 135f, OZ - 170f, 8.5f, "Metro Avenue"),
        // Hospital -> Pinewood -> Frost Ridge
        RoadSegment(OX + 135f, OZ - 175f, OX + 295f, OZ - 135f, 7.5f, "Mountain Trail"),
        RoadSegment(OX + 295f, OZ - 135f, OX + 240f, OZ - 320f, 6.5f, "Frost Pass"),
        // Industrial -> Airport
        RoadSegment(OX - 25f, OZ + 235f, OX + 225f, OZ + 280f, 9f, "Airport Link"),
        // New Dawn -> Fuel Station -> River -> Airport
        RoadSegment(OX, OZ, OX + 65f, OZ + 85f, 8f, "Fuel Spur"),
        RoadSegment(OX + 65f, OZ + 85f, OX + 215f, OZ + 95f, 7.5f, "River Road"),
        RoadSegment(OX + 215f, OZ + 95f, OX + 225f, OZ + 280f, 7.5f, "Coast Highway"),
        // Suburbs -> School -> Industrial
        RoadSegment(OX - 125f, OZ - 10f, OX - 140f, OZ + 125f, 8f, "School Lane"),
        RoadSegment(OX - 140f, OZ + 125f, OX - 25f, OZ + 235f, 8f, "Factory Cutoff"),
        // Suburbs -> Bunker
        RoadSegment(OX - 125f, OZ - 10f, OX - 260f, OZ + 25f, 7f, "Tunnel Access"),
        // Mall -> Iron Military Base -> Helix Lab
        RoadSegment(OX - 175f, OZ - 155f, OX - 275f, OZ - 295f, 8.5f, "Military Convoy Rd"),
        RoadSegment(OX - 275f, OZ - 295f, OX - 55f, OZ - 365f, 8f, "Quarantine Perimeter"),
        // Phase 2 Region Links (Police, University, Apartments, Diner, Bridge, Docks)
        RoadSegment(OX - 125f, OZ - 10f, OX - 82f, OZ - 95f, 7.5f, "Precinct Blvd"),
        RoadSegment(OX - 82f, OZ - 95f, OX + 68f, OZ - 102f, 8f, "Campus Avenue"),
        RoadSegment(OX + 68f, OZ - 102f, OX + 135f, OZ - 175f, 7.5f, "Medical Campus Link"),
        RoadSegment(OX + 125f, OZ - 25f, OX + 178f, OZ + 42f, 7f, "Lakeside Drive"),
        RoadSegment(OX + 65f, OZ + 85f, OX + 45f, OZ + 148f, 7.5f, "Diner Strip"),
        RoadSegment(OX + 45f, OZ + 148f, OX - 25f, OZ + 235f, 7.5f, "South Factory Rd"),
        RoadSegment(OX + 215f, OZ + 95f, OX + 278f, OZ + 158f, 8f, "Harbor Access Rd")
    )

    val buildings: List<EnterableBuildingDef> = listOf(
        // 1. New Dawn Command House
        EnterableBuildingDef(
            id = "bldg_dawn_hq", regionId = "new_dawn",
            nameAr = "مركز قيادة الفجر", nameEn = "Dawn Command House",
            kind = BuildingKind.HOUSE, worldX = OX - 18f, worldZ = OZ - 16f,
            width = 16f, depth = 13f, floors = 2, lockType = DoorLockType.OPEN,
            wallR = 0.56f, wallG = 0.50f, wallB = 0.42f,
            rooms = listOf(
                InteriorRoomDef("r_hq_1", "غرفة التخطيط", "War Room", 0, -3.5f, 0f, 7f, 11f, "DESK"),
                InteriorRoomDef("r_hq_2", "المخزن الأولي", "Starter Store", 0, 4f, -1f, 6.5f, 9f, "SHELF"),
                InteriorRoomDef("r_hq_3", "غرفة المراقبة العلوية", "Upper Watchroom", 1, 0f, 0f, 13f, 9f, "CONSOLE")
            ),
            containers = listOf(
                LootContainerDef("cnt_hq_med", "خزانة الإسعافات", "First Aid Cabinet", 0, 5.2f, -3.2f, mapOf("medkit" to 2, "bandage" to 3, "water" to 2), cashReward = 120),
                LootContainerDef("cnt_hq_doc", "ملف العائلة", "Family Photo Log", 1, -2.5f, 2f, mapOf("ammo" to 18), grantsDocId = "doc_family_01")
            )
        ),
        // 2. Greenbrook Mayor House
        EnterableBuildingDef(
            id = "bldg_village_mayor", regionId = "greenbrook_village",
            nameAr = "بيت عمدة القرية", nameEn = "Mayor's House",
            kind = BuildingKind.HOUSE, worldX = OX + 118f, worldZ = OZ - 28f,
            width = 15f, depth = 12f, floors = 2, lockType = DoorLockType.OPEN,
            wallR = 0.64f, wallG = 0.58f, wallB = 0.48f, indoorZombies = 2,
            rooms = listOf(
                InteriorRoomDef("r_vm_1", "الصالة", "Living Room", 0, -3f, 0f, 7f, 10f, "BED"),
                InteriorRoomDef("r_vm_2", "المكتب السري", "Back Study", 1, 3.5f, 0f, 6f, 9f, "DESK", isSecretRoom = true)
            ),
            containers = listOf(
                LootContainerDef("cnt_vm_1", "صندوق المؤونة", "Pantry Crate", 0, -4f, -3f, mapOf("food" to 4, "water" to 3, "wood" to 5), cashReward = 140),
                LootContainerDef("cnt_vm_key", "خزنة العمدة", "Mayor's Safe", 1, 4f, 1f, mapOf("scrap" to 6), grantsKeyId = "key_hospital_archive", grantsDocId = "doc_village_evac", unlocksSecretId = "sec_village_well")
            )
        ),
        // 3. Greenbrook Village Clinic Shop
        EnterableBuildingDef(
            id = "bldg_village_shop", regionId = "greenbrook_village",
            nameAr = "متجر القرية الصغير", nameEn = "Village General Store",
            kind = BuildingKind.SHOP, worldX = OX + 140f, worldZ = OZ - 14f,
            width = 14f, depth = 11f, floors = 1, lockType = DoorLockType.OPEN,
            wallR = 0.54f, wallG = 0.62f, wallB = 0.54f, indoorZombies = 1,
            rooms = listOf(
                InteriorRoomDef("r_vs_1", "الرفوف الأمامية", "Front Aisles", 0, 0f, 1f, 12f, 5f, "COUNTER"),
                InteriorRoomDef("r_vs_2", "المخزن الخلفي", "Storage Room", 0, 0f, -3f, 11f, 4f, "SHELF")
            ),
            containers = listOf(
                LootContainerDef("cnt_vs_1", "رفوف الطعام", "Food Shelf", 0, -3.5f, -3.2f, mapOf("food" to 3, "water" to 4, "herbs" to 3), cashReward = 90)
            )
        ),
        // 4. Eastside Fuel Station Office
        EnterableBuildingDef(
            id = "bldg_fuel_office", regionId = "fuel_outpost",
            nameAr = "مكتب محطة الوقود", nameEn = "Fuel Station Depot",
            kind = BuildingKind.FUEL_STATION, worldX = OX + 72f, worldZ = OZ + 82f,
            width = 14f, depth = 10f, floors = 1, lockType = DoorLockType.OPEN,
            wallR = 0.68f, wallG = 0.54f, wallB = 0.30f, indoorZombies = 2,
            rooms = listOf(
                InteriorRoomDef("r_fu_1", "غرفة الدفع والوقود", "Service Desk", 0, -2.5f, 0f, 7f, 8f, "COUNTER"),
                InteriorRoomDef("r_fu_2", "ورشة الإصلاح", "Garage Bay", 0, 4f, 0f, 5f, 8f, "LOCKER")
            ),
            containers = listOf(
                LootContainerDef("cnt_fu_1", "براميل الوقود", "Fuel Drums", 0, 4.5f, -2.2f, mapOf("fuel" to 4, "scrap" to 8, "repair_kit" to 2), cashReward = 110)
            )
        ),
        // 5. Oakwood Family House
        EnterableBuildingDef(
            id = "bldg_oak_home", regionId = "oakwood_suburbs",
            nameAr = "منزل عائلتك القديم", nameEn = "Old Family Residence",
            kind = BuildingKind.HOUSE, worldX = OX - 122f, worldZ = OZ - 14f,
            width = 15f, depth = 13f, floors = 2, lockType = DoorLockType.OPEN,
            wallR = 0.60f, wallG = 0.52f, wallB = 0.48f, indoorZombies = 2,
            rooms = listOf(
                InteriorRoomDef("r_oh_1", "غرفة المعيشة", "Family Room", 0, -3f, 0f, 7f, 10f, "BED"),
                InteriorRoomDef("r_oh_2", "الممر العلوي وغرفة النوم", "Upper Bedroom", 1, 2.5f, 0f, 8f, 10f, "DESK")
            ),
            containers = listOf(
                LootContainerDef("cnt_oh_1", "مفكرة الأم المفقودة", "Mother's Journal", 1, 3f, -2f, mapOf("medkit" to 1, "ammo" to 20, "electronics" to 2), cashReward = 180, grantsDocId = "doc_family_02", grantsKeyId = "key_school_roof")
            )
        ),
        // 6. Central Metro Hotel
        EnterableBuildingDef(
            id = "bldg_metro_hotel", regionId = "metro_city",
            nameAr = "فندق الغروب الكبير", nameEn = "Grand Sunset Hotel",
            kind = BuildingKind.HOTEL, worldX = OX - 28f, worldZ = OZ - 155f,
            width = 20f, depth = 16f, floors = 2, lockType = DoorLockType.OPEN,
            wallR = 0.48f, wallG = 0.50f, wallB = 0.56f, indoorZombies = 4,
            rooms = listOf(
                InteriorRoomDef("r_ht_1", "بهو الاستقبال", "Lobby", 0, 0f, 3f, 16f, 6f, "COUNTER"),
                InteriorRoomDef("r_ht_2", "ممر الغرف", "Guest Corridor", 1, -4f, -2f, 9f, 10f, "BED"),
                InteriorRoomDef("r_ht_3", "جناح القائد الغامض", "Penthouse Suite", 1, 5f, -2f, 8f, 10f, "DESK", isSecretRoom = true)
            ),
            containers = listOf(
                LootContainerDef("cnt_ht_1", "خزائن الفندق", "Hotel Lockers", 0, -6f, 3f, mapOf("food" to 3, "ammo" to 28, "electronics" to 3), cashReward = 260),
                LootContainerDef("cnt_ht_2", "تسجيل الخيانة", "Betrayal Tape", 1, 5.5f, -3f, mapOf("scrap" to 6), grantsDocId = "doc_betrayal_01", unlocksSecretId = "sec_hotel_penthouse")
            )
        ),
        // 7. Government Hall (Quest-Locked!)
        EnterableBuildingDef(
            id = "bldg_gov_hall", regionId = "metro_city",
            nameAr = "المبنى الحكومي المركزي", nameEn = "Central Government Hall",
            kind = BuildingKind.GOVERNMENT, worldX = OX + 10f, worldZ = OZ - 182f,
            width = 22f, depth = 16f, floors = 2, lockType = DoorLockType.LOCKED_QUEST,
            requiredQuestId = "mq_03_city_signal",
            wallR = 0.58f, wallG = 0.58f, wallB = 0.62f, indoorZombies = 4,
            rooms = listOf(
                InteriorRoomDef("r_gv_1", "قاعة المجلس", "Council Hall", 0, 0f, 0f, 18f, 12f, "DESK"),
                InteriorRoomDef("r_gv_2", "أرشيف الطوارئ", "Emergency Archive", 1, 4f, -2f, 10f, 10f, "CONSOLE")
            ),
            containers = listOf(
                LootContainerDef("cnt_gv_1", "خزنة الإخلاء", "Evacuation Vault", 1, 5f, -2f, mapOf("electronics" to 5, "ammo" to 40, "medkit" to 2), cashReward = 450, grantsKeyId = "key_helix_alpha", grantsDocId = "doc_gov_order")
            )
        ),
        // 8. Mercy Central Hospital
        EnterableBuildingDef(
            id = "bldg_mercy_hosp", regionId = "mercy_hospital",
            nameAr = "مستشفى الرحمة", nameEn = "Mercy Hospital Wing",
            kind = BuildingKind.HOSPITAL, worldX = OX + 135f, worldZ = OZ - 172f,
            width = 24f, depth = 18f, floors = 2, lockType = DoorLockType.OPEN,
            wallR = 0.72f, wallG = 0.76f, wallB = 0.78f, indoorZombies = 4,
            rooms = listOf(
                InteriorRoomDef("r_hp_1", "قسم الطوارئ", "ER Triage", 0, -5f, 2f, 10f, 11f, "MED_TABLE"),
                InteriorRoomDef("r_hp_2", "الصيدلية", "Pharmacy", 0, 6f, 2f, 9f, 10f, "SHELF"),
                InteriorRoomDef("r_hp_3", "أرشيف الفيروس المغلق", "Locked Archive", 1, 0f, -2f, 16f, 10f, "CONSOLE", isSecretRoom = true)
            ),
            containers = listOf(
                LootContainerDef("cnt_hp_1", "خزانة الأدوية", "Medical Vault", 0, 7f, 2f, mapOf("medkit" to 4, "bandage" to 6, "herbs" to 5), cashReward = 220),
                LootContainerDef("cnt_hp_2", "عينة المريض صفر", "Patient Zero Report", 1, 2f, -3f, mapOf("electronics" to 4), grantsDocId = "doc_patient_zero", grantsKeyId = "key_bunker_07", unlocksSecretId = "sec_hospital_archive")
            )
        ),
        // 9. Horizon Mall
        EnterableBuildingDef(
            id = "bldg_horizon_mall", regionId = "horizon_mall",
            nameAr = "متجر الأفق التجاري", nameEn = "Horizon Mall Plaza",
            kind = BuildingKind.MALL, worldX = OX - 174f, worldZ = OZ - 152f,
            width = 24f, depth = 17f, floors = 2, lockType = DoorLockType.OPEN,
            wallR = 0.56f, wallG = 0.54f, wallB = 0.52f, indoorZombies = 5,
            rooms = listOf(
                InteriorRoomDef("r_ml_1", "سوق الإمدادات", "Supply Wing", 0, -5f, 0f, 10f, 13f, "COUNTER"),
                InteriorRoomDef("r_ml_2", "مستودع الأسلحة", "Sporting Goods", 1, 5f, 0f, 10f, 13f, "LOCKER")
            ),
            containers = listOf(
                LootContainerDef("cnt_ml_1", "صناديق النجاة", "Survival Crates", 0, -5f, -3f, mapOf("food" to 5, "water" to 5, "wood" to 8), cashReward = 240),
                LootContainerDef("cnt_ml_2", "خزنة المعدات", "Gear Locker", 1, 6f, -3f, mapOf("ammo" to 45, "scrap" to 12, "gunpowder" to 6), cashReward = 300)
            )
        ),
        // 10. Dawn High School
        EnterableBuildingDef(
            id = "bldg_dawn_school", regionId = "north_school",
            nameAr = "مدرسة الفجر", nameEn = "Dawn High School",
            kind = BuildingKind.SCHOOL, worldX = OX - 140f, worldZ = OZ + 122f,
            width = 22f, depth = 16f, floors = 2, lockType = DoorLockType.LOCKED_KEY,
            requiredKeyId = "key_school_roof",
            wallR = 0.66f, wallG = 0.60f, wallB = 0.48f, indoorZombies = 3,
            rooms = listOf(
                InteriorRoomDef("r_sc_1", "الفصول الدراسية", "Classrooms", 0, -4f, 0f, 11f, 12f, "DESK"),
                InteriorRoomDef("r_sc_2", "مخبأ السطح", "Rooftop Shelter", 1, 4f, 0f, 10f, 11f, "LOCKER")
            ),
            containers = listOf(
                LootContainerDef("cnt_sc_1", "خزائن الطلاب", "School Lockers", 0, -5f, -2f, mapOf("medkit" to 2, "food" to 3, "water" to 3), cashReward = 190),
                LootContainerDef("cnt_sc_2", "سجل إجلاء الأطفال", "Evac Roster", 1, 4.5f, 1f, mapOf("ammo" to 25, "fuel" to 2), grantsDocId = "doc_school_evac")
            )
        ),
        // 11. Rustworks Warehouse
        EnterableBuildingDef(
            id = "bldg_industrial_wh", regionId = "rust_industrial",
            nameAr = "مصنع الحديد المهجور", nameEn = "Ironworks Factory",
            kind = BuildingKind.WAREHOUSE, worldX = OX - 24f, worldZ = OZ + 232f,
            width = 22f, depth = 16f, floors = 1, lockType = DoorLockType.OPEN,
            wallR = 0.46f, wallG = 0.36f, wallB = 0.30f, indoorZombies = 4,
            rooms = listOf(
                InteriorRoomDef("r_iw_1", "خط التجميع", "Assembly Floor", 0, 0f, 0f, 18f, 12f, "LOCKER")
            ),
            containers = listOf(
                LootContainerDef("cnt_iw_1", "صناديق الخردة الثقيلة", "Industrial Scrap", 0, 5f, -3f, mapOf("scrap" to 18, "fuel" to 4, "repair_kit" to 3, "gunpowder" to 8), cashReward = 310)
            )
        ),
        // 12. Metro Bunker 07 (Key-locked!)
        EnterableBuildingDef(
            id = "bldg_bunker_07", regionId = "metro_bunker",
            nameAr = "الملجأ الأرضي 07", nameEn = "Underground Bunker 07",
            kind = BuildingKind.BUNKER, worldX = OX - 258f, worldZ = OZ + 22f,
            width = 18f, depth = 16f, floors = 1, lockType = DoorLockType.LOCKED_KEY,
            requiredKeyId = "key_bunker_07",
            wallR = 0.32f, wallG = 0.34f, wallB = 0.36f, indoorZombies = 4,
            rooms = listOf(
                InteriorRoomDef("r_bk_1", "ممر النفق المظلم", "Metro Tunnel", 0, -4f, 0f, 7f, 12f, "LOCKER"),
                InteriorRoomDef("r_bk_2", "غرفة الفك والتشفير", "Cipher Vault", 0, 4f, 0f, 7f, 12f, "CONSOLE", isSecretRoom = true)
            ),
            containers = listOf(
                LootContainerDef("cnt_bk_1", "رمز دخول HELIX", "HELIX Cipher Drive", 0, 4.5f, -2f, mapOf("electronics" to 6, "ammo" to 50), cashReward = 400, grantsDocId = "doc_bunker_code", unlocksSecretId = "sec_bunker_07")
            )
        ),
        // 13. Secret HELIX Bio-Lab (Key-locked final dungeon!)
        EnterableBuildingDef(
            id = "bldg_helix_lab", regionId = "helix_lab",
            nameAr = "مختبر HELIX السري", nameEn = "HELIX Secret Bio-Lab",
            kind = BuildingKind.LAB, worldX = OX - 55f, worldZ = OZ - 365f,
            width = 24f, depth = 20f, floors = 2, lockType = DoorLockType.LOCKED_KEY,
            requiredKeyId = "key_helix_alpha",
            wallR = 0.44f, wallG = 0.54f, wallB = 0.58f, indoorZombies = 6,
            rooms = listOf(
                InteriorRoomDef("r_lx_1", "قاعة التعقيم", "Airlock Hall", 0, -5f, 2f, 10f, 12f, "CONSOLE"),
                InteriorRoomDef("r_lx_2", "حاضنات الفيروس", "Bio-Containment", 0, 6f, 2f, 10f, 12f, "MED_TABLE"),
                InteriorRoomDef("r_lx_3", "غرفة البيانات الحمراء", "Crimson Data Vault", 1, 0f, -2f, 16f, 12f, "CONSOLE", isSecretRoom = true)
            ),
            containers = listOf(
                LootContainerDef("cnt_lx_cure", "مصل الفجر النهائي", "Project Dawn Serum", 1, 0f, -4f, mapOf("medkit" to 5, "electronics" to 8), cashReward = 1200, grantsDocId = "doc_helix_truth", unlocksSecretId = "sec_helix_core")
            )
        ),
        // 14. Police Precinct (Key-locked armory loot inside!)
        EnterableBuildingDef(
            id = "bldg_police_hq", regionId = "west_police",
            nameAr = "مركز شرطة القطاع الغربي", nameEn = "West Police Precinct",
            kind = BuildingKind.POLICE, worldX = OX - 82f, worldZ = OZ - 95f,
            width = 20f, depth = 15f, floors = 2, lockType = DoorLockType.OPEN,
            wallR = 0.42f, wallG = 0.48f, wallB = 0.58f, indoorZombies = 3,
            rooms = listOf(
                InteriorRoomDef("r_pl_1", "مكتب الاستقبال", "Booking Desk", 0, -4f, 2f, 9f, 9f, "COUNTER"),
                InteriorRoomDef("r_pl_2", "الزنازين", "Holding Cells", 0, 5f, -2f, 8f, 9f, "LOCKER"),
                InteriorRoomDef("r_pl_3", "ترسانة السلاح", "Police Armory", 1, 3f, -1f, 9f, 10f, "LOCKER", isSecretRoom = true)
            ),
            containers = listOf(
                LootContainerDef("cnt_pl_1", "خزائن الشرطة", "Evidence Locker", 0, 5f, -3f, mapOf("ammo" to 35, "scrap" to 8), cashReward = 210, grantsKeyId = "key_police_armory"),
                LootContainerDef("cnt_pl_2", "صندوق الترسانة", "Armory Case", 1, 4f, -2f, mapOf("ammo" to 65, "gunpowder" to 8), cashReward = 340, grantsDocId = "doc_police_log")
            )
        ),
        // 15. State University
        EnterableBuildingDef(
            id = "bldg_state_uni", regionId = "state_university",
            nameAr = "جامعة الفجر الحكومية", nameEn = "Dawn State University",
            kind = BuildingKind.UNIVERSITY, worldX = OX + 68f, worldZ = OZ - 102f,
            width = 24f, depth = 18f, floors = 2, lockType = DoorLockType.OPEN,
            wallR = 0.62f, wallG = 0.56f, wallB = 0.50f, indoorZombies = 3,
            rooms = listOf(
                InteriorRoomDef("r_un_1", "المكتبة المركزية", "Central Library", 0, -5f, 0f, 10f, 13f, "SHELF"),
                InteriorRoomDef("r_un_2", "مختبر الأحياء", "Biology Lab", 1, 5f, 0f, 10f, 12f, "MED_TABLE")
            ),
            containers = listOf(
                LootContainerDef("cnt_un_1", "أبحاث المناعة", "Immunology Notes", 1, 5f, -2f, mapOf("herbs" to 6, "electronics" to 4, "medkit" to 1), cashReward = 260, grantsDocId = "doc_uni_research")
            )
        ),
        // 16. Lakeside Apartments
        EnterableBuildingDef(
            id = "bldg_lakeside_apt", regionId = "lakeside_apartments",
            nameAr = "شقق البحيرة", nameEn = "Lakeside Apartments",
            kind = BuildingKind.APARTMENT, worldX = OX + 178f, worldZ = OZ + 42f,
            width = 18f, depth = 16f, floors = 2, lockType = DoorLockType.OPEN,
            wallR = 0.58f, wallG = 0.54f, wallB = 0.48f, indoorZombies = 2,
            rooms = listOf(
                InteriorRoomDef("r_ap_1", "شقة 101", "Suite 101", 0, -3.5f, -2f, 8f, 9f, "BED"),
                InteriorRoomDef("r_ap_2", "شقة 204", "Suite 204", 1, 3.5f, 0f, 8f, 9f, "BED")
            ),
            containers = listOf(
                LootContainerDef("cnt_ap_1", "مؤونة السكان", "Apartment Stash", 1, 4f, -2f, mapOf("food" to 4, "water" to 4, "bandage" to 3), cashReward = 175)
            )
        ),
        // 17. Whisper Diner & Kitchen
        EnterableBuildingDef(
            id = "bldg_whisper_diner", regionId = "whisper_diner",
            nameAr = "مطعم واستراحة الهمس", nameEn = "Whisper Diner & Kitchen",
            kind = BuildingKind.RESTAURANT, worldX = OX + 45f, worldZ = OZ + 148f,
            width = 16f, depth = 12f, floors = 1, lockType = DoorLockType.OPEN,
            wallR = 0.66f, wallG = 0.48f, wallB = 0.36f, indoorZombies = 2,
            rooms = listOf(
                InteriorRoomDef("r_dn_1", "صالة الطعام", "Dining Floor", 0, -3f, 1f, 8f, 8f, "COUNTER"),
                InteriorRoomDef("r_dn_2", "المطبخ والمخزن", "Kitchen Pantry", 0, 4f, -1f, 7f, 8f, "SHELF")
            ),
            containers = listOf(
                LootContainerDef("cnt_dn_1", "ثلاجة المطعم", "Kitchen Pantry", 0, 4.5f, -2f, mapOf("food" to 6, "water" to 5), cashReward = 135)
            )
        ),
        // 18. Skyline Airport Terminal
        EnterableBuildingDef(
            id = "bldg_airport_term", regionId = "skyline_airport",
            nameAr = "صالة المسافرين الدولية", nameEn = "Skyline Terminal",
            kind = BuildingKind.TERMINAL, worldX = OX + 226f, worldZ = OZ + 278f,
            width = 26f, depth = 18f, floors = 2, lockType = DoorLockType.OPEN,
            wallR = 0.48f, wallG = 0.54f, wallB = 0.58f, indoorZombies = 5,
            rooms = listOf(
                InteriorRoomDef("r_tm_1", "بوابة الإقلاع", "Departure Gate", 0, -6f, 0f, 11f, 13f, "COUNTER"),
                InteriorRoomDef("r_tm_2", "برج المراقبة", "Control Tower", 1, 6f, -2f, 10f, 10f, "CONSOLE", isSecretRoom = true)
            ),
            containers = listOf(
                LootContainerDef("cnt_tm_1", "خزنة الطيار", "Flight Manifest", 1, 6f, -3f, mapOf("fuel" to 4, "electronics" to 5, "ammo" to 30), cashReward = 460, grantsDocId = "doc_flight_plan")
            )
        ),
        // 19. Harbor Docks Warehouse
        EnterableBuildingDef(
            id = "bldg_docks_shed", regionId = "harbor_docks",
            nameAr = "مستودع الميناء الجنوبي", nameEn = "South Harbor Depot",
            kind = BuildingKind.WAREHOUSE, worldX = OX + 278f, worldZ = OZ + 158f,
            width = 20f, depth = 14f, floors = 1, lockType = DoorLockType.OPEN,
            wallR = 0.36f, wallG = 0.44f, wallB = 0.50f, indoorZombies = 3,
            rooms = listOf(
                InteriorRoomDef("r_dk_1", "رصيف الشحن", "Cargo Bay", 0, 0f, 0f, 16f, 10f, "LOCKER")
            ),
            containers = listOf(
                LootContainerDef("cnt_dk_1", "حاويات الشحن", "Shipping Cargo", 0, 5f, -2f, mapOf("scrap" to 14, "wood" to 12, "fuel" to 3, "repair_kit" to 2), cashReward = 320)
            )
        )
    )

    val extraPhase2Regions: List<LastDawnRegionDef> = listOf(
        LastDawnRegionDef("west_police", "مركز شرطة القطاع الغربي", "West Police Precinct", "مقر شرطة مهجور غني بالذخيرة ومعدات الحماية.", "Abandoned precinct packed with ammo lockers and tactical armory.", RegionCategory.POLICE, LastDawnBiome.CITY, OX - 82f, OZ - 95f, 75f, 2, 7, false, "iron_syndicate"),
        LastDawnRegionDef("state_university", "جامعة الفجر الحكومية", "Dawn State University", "حرم جامعي ومكتبة ومختبرات أحياء تحتوي على أبحاث المناعة.", "University campus holding library archives and immunology research.", RegionCategory.UNIVERSITY, LastDawnBiome.RESIDENTIAL, OX + 68f, OZ - 102f, 82f, 2, 6, false, "dawnkeepers"),
        LastDawnRegionDef("lakeside_apartments", "شقق البحيرة السكنية", "Lakeside Apartments", "مجمع سكني يطل على نهر الهمس وبحيراته.", "Apartment block overlooking Whisper River and Crystal Lake.", RegionCategory.APARTMENTS, LastDawnBiome.RESIDENTIAL, OX + 178f, OZ + 42f, 72f, 2, 5, false),
        LastDawnRegionDef("whisper_diner", "مطعم واستراحة الهمس", "Whisper Diner Strip", "استراحة طريق تحتوي على مخزون طعام وماء وموقف شاحنات.", "Roadside diner stocked with food, water, and parking.", RegionCategory.RESTAURANT, LastDawnBiome.VILLAGE, OX + 45f, OZ + 148f, 65f, 1, 4, false, "red_horizon"),
        LastDawnRegionDef("iron_bridge", "جسر الحديد الكبير", "Iron River Bridge", "معبر رئيسي يربط الشرق بالضفة الغربية للنهر.", "Major steel bridge spanning Whisper River.", RegionCategory.BRIDGE, LastDawnBiome.RIVER, OX + 188f, OZ + 92f, 58f, 2, 5, false),
        LastDawnRegionDef("harbor_docks", "ميناء الشحن الجنوبي", "South Harbor Docks", "أرصفة بحرية وحاويات شحن مليئة بالخردة والوقود.", "Cargo docks filled with shipping crates, scrap, and fuel.", RegionCategory.DOCKS, LastDawnBiome.INDUSTRIAL, OX + 278f, OZ + 158f, 92f, 3, 9, false, "red_horizon")
    )

    val allRegions: List<LastDawnRegionDef> get() = regions + extraPhase2Regions

    val waterBodies: List<WaterBodyDef> = listOf(
        WaterBodyDef("wb_whisper_river", OX + 215f, OZ + 95f, 48f, 260f, isRiver = true),
        WaterBodyDef("wb_crystal_lake", OX + 152f, OZ + 66f, 62f, 44f, isRiver = false)
    )

    val bridges: List<BridgeDef> = listOf(
        BridgeDef("br_iron_main", OX + 186f, OZ + 92f, OX + 244f, OZ + 92f, 11f),
        BridgeDef("br_coast_south", OX + 190f, OZ + 188f, OX + 242f, OZ + 188f, 10f)
    )

    val tunnels: List<TunnelArchDef> = listOf(
        TunnelArchDef("tn_bunker_west", OX - 238f, OZ + 18f, 90f, 12f),
        TunnelArchDef("tn_helix_north", OX - 55f, OZ - 332f, 0f, 13f)
    )

    val smokeAndFires: List<SmokeFireEmitter> = listOf(
        SmokeFireEmitter(OX + 6f, OZ - 4f, "CAMPFIRE"),
        SmokeFireEmitter(OX - 12f, OZ + 8f, "CAMPFIRE"),
        SmokeFireEmitter(OX - 18f, OZ - 148f, "SMOKE"),
        SmokeFireEmitter(OX - 26f, OZ + 218f, "FIRE"),
        SmokeFireEmitter(OX - 260f, OZ - 275f, "SMOKE"),
        SmokeFireEmitter(OX + 124f, OZ - 14f, "CAMPFIRE")
    )

    fun regionAt(x: Float, z: Float): LastDawnRegionDef {
        val pool = allRegions
        var best = pool.first()
        var bestDist = Float.MAX_VALUE
        for (r in pool) {
            val d = hypot(x - r.centerX, z - r.centerZ)
            if (d <= r.radius && d < bestDist) {
                bestDist = d
                best = r
            }
        }
        return if (bestDist < Float.MAX_VALUE) best else pool.minByOrNull { hypot(x - it.centerX, z - it.centerZ) } ?: pool.first()
    }

    fun buildingById(id: String): EnterableBuildingDef? = buildings.firstOrNull { it.id == id }

    /** Deterministic lightweight props per 600×600 streaming sector (zero huge global array). */
    fun generateSectorProps(sx: Int, sz: Int): List<WorldPropInstance> {
        val baseX = sx * LastDawnWorldBounds.SECTOR_SIZE
        val baseZ = sz * LastDawnWorldBounds.SECTOR_SIZE
        val out = ArrayList<WorldPropInstance>(28)
        var seed = (sx * 73856093 xor sz * 19349663) and 0x7fffffff
        fun nextF(): Float {
            seed = (seed * 1103515245 + 12345) and 0x7fffffff
            return seed.toFloat() / 2147483647f
        }
        val midX = baseX + LastDawnWorldBounds.SECTOR_SIZE * 0.5f
        val midZ = baseZ + LastDawnWorldBounds.SECTOR_SIZE * 0.5f
        val reg = regionAt(midX, midZ)
        val count = when (reg.biome) {
            LastDawnBiome.FOREST -> 34
            LastDawnBiome.CITY, LastDawnBiome.INDUSTRIAL, LastDawnBiome.MILITARY -> 20
            LastDawnBiome.MOUNTAIN -> 22
            LastDawnBiome.RIVER -> 18
            else -> 24
        }
        repeat(count) { i ->
            val x = baseX + nextF() * LastDawnWorldBounds.SECTOR_SIZE
            val z = baseZ + nextF() * LastDawnWorldBounds.SECTOR_SIZE
            // Keep clear of enterable buildings
            val nearBuilding = buildings.any {
                abs(x - it.worldX) < it.width * 0.65f + 5f && abs(z - it.worldZ) < it.depth * 0.65f + 5f
            }
            if (!nearBuilding) {
                val kind = when {
                    reg.biome == LastDawnBiome.FOREST || reg.biome == LastDawnBiome.MOUNTAIN ->
                        if (i % 5 == 0) "ROCK" else "PINE"
                    reg.biome == LastDawnBiome.CITY || reg.biome == LastDawnBiome.HOSPITAL ->
                        when (i % 5) { 0 -> "LAMP"; 1 -> "CAR_WRECK"; 2 -> "BARRICADE"; 3 -> "CRATE"; else -> "TREE" }
                    reg.biome == LastDawnBiome.INDUSTRIAL || reg.biome == LastDawnBiome.MILITARY ->
                        when (i % 4) { 0 -> "CRATE"; 1 -> "BARRICADE"; 2 -> "CAR_WRECK"; else -> "LAMP" }
                    else ->
                        when (i % 4) { 0 -> "TREE"; 1 -> "PINE"; 2 -> "ROCK"; else -> "CRATE" }
                }
                out.add(WorldPropInstance(x, z, kind, 0.85f + nextF() * 0.65f, nextF() * 360f))
            }
        }
        return out
    }

    /**
     * Multi-story visual city blocks surrounding the spawn hub and main avenues.
     * Kept separate from [buildings] so the 19 enterable quest interiors remain exact.
     */
    val citySceneryBuildings: List<CitySceneryBuilding> = listOf(
        // Looking North down Central Blvd (directly ahead of player spawn!)
        CitySceneryBuilding("cs_nw_apt1", OX - 18f, OZ - 44f, 15f, 12f, 14f, 4, 0.56f, 0.52f, 0.48f, 0.72f, 0.24f, 0.20f, hasSign = true),
        CitySceneryBuilding("cs_ne_shop1", OX + 19f, OZ - 42f, 14f, 13f, 11f, 3, 0.62f, 0.56f, 0.48f, 0.18f, 0.52f, 0.68f, hasSign = true),
        CitySceneryBuilding("cs_nw_tower", OX - 20f, OZ - 66f, 16f, 14f, 19f, 5, 0.46f, 0.48f, 0.52f, 0.26f, 0.58f, 0.34f, hasSign = false),
        CitySceneryBuilding("cs_ne_tower", OX + 20f, OZ - 68f, 15f, 14f, 16f, 4, 0.58f, 0.46f, 0.38f, 0.86f, 0.56f, 0.16f, hasSign = true),
        CitySceneryBuilding("cs_nw_far", OX - 19f, OZ - 92f, 16f, 14f, 15f, 4, 0.52f, 0.50f, 0.46f, 0.62f, 0.20f, 0.24f, hasSign = false),
        CitySceneryBuilding("cs_ne_far", OX + 20f, OZ - 94f, 14f, 12f, 13f, 3, 0.54f, 0.58f, 0.60f, 0.22f, 0.48f, 0.62f, hasSign = false),
        // East flank of Spawn Plaza & Main Ave
        CitySceneryBuilding("cs_e_cafe", OX + 22f, OZ - 14f, 13f, 11f, 9f, 2, 0.68f, 0.58f, 0.44f, 0.82f, 0.28f, 0.18f, hasSign = true),
        CitySceneryBuilding("cs_e_bank", OX + 44f, OZ - 18f, 16f, 14f, 13f, 3, 0.54f, 0.56f, 0.58f, 0.22f, 0.38f, 0.56f, hasSign = true),
        CitySceneryBuilding("cs_e_apt2", OX + 44f, OZ + 22f, 15f, 14f, 14f, 4, 0.60f, 0.50f, 0.42f, 0.24f, 0.56f, 0.42f, hasSign = false),
        CitySceneryBuilding("cs_se_garage", OX + 21f, OZ + 24f, 13f, 12f, 8.5f, 2, 0.48f, 0.50f, 0.52f, 0.90f, 0.66f, 0.14f, hasSign = true),
        // West flank of Main Ave
        CitySceneryBuilding("cs_w_clinic", OX - 42f, OZ - 18f, 15f, 13f, 12f, 3, 0.66f, 0.64f, 0.60f, 0.86f, 0.18f, 0.20f, hasSign = true),
        CitySceneryBuilding("cs_w_apt2", OX - 42f, OZ + 20f, 16f, 13f, 15f, 4, 0.56f, 0.48f, 0.44f, 0.28f, 0.52f, 0.72f, hasSign = false),
        CitySceneryBuilding("cs_sw_market", OX - 20f, OZ + 26f, 14f, 12f, 9.5f, 2, 0.62f, 0.54f, 0.44f, 0.22f, 0.62f, 0.36f, hasSign = true),
        // South avenue behind spawn
        CitySceneryBuilding("cs_sw_tall", OX - 20f, OZ + 52f, 15f, 13f, 16f, 4, 0.50f, 0.52f, 0.56f, 0.76f, 0.42f, 0.18f, hasSign = false),
        CitySceneryBuilding("cs_se_tall", OX + 20f, OZ + 52f, 15f, 13f, 14f, 4, 0.58f, 0.50f, 0.46f, 0.18f, 0.48f, 0.68f, hasSign = true),
        CitySceneryBuilding("cs_s_far_w", OX - 20f, OZ + 78f, 14f, 12f, 12f, 3, 0.52f, 0.48f, 0.44f, 0.68f, 0.22f, 0.22f, hasSign = false)
    )

    val cityTrafficLights: List<CityTrafficLight> = listOf(
        // Main hub intersection (OX, OZ - 10)
        CityTrafficLight(OX - 8.2f, OZ - 11.5f, 0f, phaseOffset = 0f),
        CityTrafficLight(OX + 8.2f, OZ - 11.5f, 180f, phaseOffset = 0f),
        CityTrafficLight(OX - 8.2f, OZ + 6.5f, 90f, phaseOffset = 4f),
        CityTrafficLight(OX + 8.2f, OZ + 6.5f, 270f, phaseOffset = 4f),
        // North boulevard intersection (OX, OZ - 54)
        CityTrafficLight(OX - 8.2f, OZ - 54f, 0f, phaseOffset = 2f),
        CityTrafficLight(OX + 8.2f, OZ - 54f, 180f, phaseOffset = 2f),
        // South boulevard intersection (OX, OZ + 38)
        CityTrafficLight(OX - 8.2f, OZ + 38f, 0f, phaseOffset = 5f),
        CityTrafficLight(OX + 8.2f, OZ + 38f, 180f, phaseOffset = 5f)
    )

    val cityParkedCars: List<CityParkedCar> = listOf(
        CityParkedCar(OX - 6.8f, OZ - 18f, 0f, 0.58f, 0.34f, 0.20f, isTruck = false),   // rusted orange sedan on left curb
        CityParkedCar(OX + 6.6f, OZ - 34f, 180f, 0.24f, 0.36f, 0.52f, isTruck = false), // navy sedan ahead right
        CityParkedCar(OX - 6.8f, OZ - 46f, 0f, 0.72f, 0.72f, 0.70f, isTruck = true),    // white pickup truck
        CityParkedCar(OX + 6.8f, OZ - 58f, 180f, 0.56f, 0.18f, 0.18f, isTruck = false), // crimson sedan
        CityParkedCar(OX - 6.8f, OZ - 74f, 0f, 0.22f, 0.44f, 0.32f, isTruck = false),   // olive sedan
        CityParkedCar(OX + 28f, OZ - 6.2f, 90f, 0.36f, 0.38f, 0.42f, isTruck = true),   // east ave pickup
        CityParkedCar(OX - 26f, OZ + 5.8f, 270f, 0.68f, 0.58f, 0.22f, isTruck = false), // west ave yellow cab
        CityParkedCar(OX - 6.8f, OZ + 18f, 0f, 0.42f, 0.26f, 0.22f, isTruck = false),   // brown wreck
        CityParkedCar(OX + 6.8f, OZ + 28f, 180f, 0.28f, 0.42f, 0.54f, isTruck = true),  // steel blue van
        CityParkedCar(OX + 6.8f, OZ - 78f, 180f, 0.64f, 0.62f, 0.58f, isTruck = false)  // silver sedan
    )

    val cityStreetProps: List<CityStreetProp> = listOf(
        // Streetlights lining Central Blvd & Main Ave
        CityStreetProp(OX - 9.0f, OZ - 24f, "STREETLIGHT", 0f),
        CityStreetProp(OX + 9.0f, OZ - 24f, "STREETLIGHT", 180f),
        CityStreetProp(OX - 9.0f, OZ - 48f, "STREETLIGHT", 0f),
        CityStreetProp(OX + 9.0f, OZ - 48f, "STREETLIGHT", 180f),
        CityStreetProp(OX - 9.0f, OZ - 74f, "STREETLIGHT", 0f),
        CityStreetProp(OX + 9.0f, OZ - 74f, "STREETLIGHT", 180f),
        CityStreetProp(OX - 9.0f, OZ + 18f, "STREETLIGHT", 0f),
        CityStreetProp(OX + 9.0f, OZ + 18f, "STREETLIGHT", 180f),
        CityStreetProp(OX + 26f, OZ - 8.8f, "STREETLIGHT", 90f),
        CityStreetProp(OX - 26f, OZ - 8.8f, "STREETLIGHT", 90f),
        // Concrete Jersey barriers with hazard stripes
        CityStreetProp(OX - 5.2f, OZ - 9.5f, "BARRIER", 14f),
        CityStreetProp(OX + 4.4f, OZ - 27f, "BARRIER", -10f),
        CityStreetProp(OX - 4.2f, OZ - 52f, "BARRIER", 8f),
        CityStreetProp(OX + 22f, OZ + 3.2f, "BARRIER", 86f),
        // Urban pine / boulevard trees for depth & skyline silhouette
        CityStreetProp(OX - 11.2f, OZ - 30f, "TREE", 12f),
        CityStreetProp(OX + 11.5f, OZ - 32f, "TREE", 44f),
        CityStreetProp(OX - 11.2f, OZ - 58f, "PINE", 18f),
        CityStreetProp(OX + 11.8f, OZ - 58f, "PINE", 65f),
        CityStreetProp(OX - 11.2f, OZ + 24f, "TREE", 110f),
        CityStreetProp(OX + 11.5f, OZ + 32f, "PINE", 90f),
        CityStreetProp(OX + 32f, OZ - 10.5f, "TREE", 30f),
        CityStreetProp(OX - 32f, OZ - 10.5f, "TREE", 160f),
        // Dumpsters & wooden supply crates along sidewalks
        CityStreetProp(OX - 10.5f, OZ - 16f, "DUMPSTER", 0f),
        CityStreetProp(OX + 11.0f, OZ - 16f, "CRATE_STACK", 15f),
        CityStreetProp(OX - 10.5f, OZ - 40f, "CRATE_STACK", 8f),
        CityStreetProp(OX + 11.2f, OZ - 44f, "DUMPSTER", 180f)
    )
}

@androidx.annotation.Keep
data class CitySceneryBuilding(
    val id: String,
    val worldX: Float,
    val worldZ: Float,
    val width: Float,
    val depth: Float,
    val height: Float,
    val floors: Int,
    val wallR: Float,
    val wallG: Float,
    val wallB: Float,
    val awningR: Float,
    val awningG: Float,
    val awningB: Float,
    val hasSign: Boolean
)

@androidx.annotation.Keep
data class CityTrafficLight(
    val worldX: Float,
    val worldZ: Float,
    val yaw: Float,
    val phaseOffset: Float
)

@androidx.annotation.Keep
data class CityParkedCar(
    val worldX: Float,
    val worldZ: Float,
    val yaw: Float,
    val r: Float,
    val g: Float,
    val b: Float,
    val isTruck: Boolean
)

@androidx.annotation.Keep
data class CityStreetProp(
    val worldX: Float,
    val worldZ: Float,
    val kind: String,
    val yaw: Float
)

