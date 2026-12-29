package com.example.lastdawn.model

/**
 * Survival, Vehicles, Weapons, Crafting, Skills, Settlement Facilities, and Dynamic World Events
 * for THE LAST DAWN – OPEN WORLD SURVIVAL.
 */
enum class LastDawnVehicleKind(
    val labelAr: String,
    val labelEn: String,
    val maxSpeed: Float,
    val accel: Float,
    val fuelBurnRate: Float,
    val maxFuel: Float,
    val maxDurability: Float,
    val trunkCapacity: Int,
    val bodyR: Float,
    val bodyG: Float,
    val bodyB: Float,
    val length: Float,
    val width: Float,
    val height: Float
) {
    SEDAN("سيارة مدنية", "Sedan", 24f, 15f, 0.70f, 100f, 100f, 12, 0.28f, 0.42f, 0.56f, 4.4f, 1.95f, 1.4f),
    PICKUP("شاحنة بيك أب", "Pickup Truck", 21f, 12f, 0.92f, 130f, 145f, 24, 0.58f, 0.30f, 0.22f, 5.2f, 2.15f, 1.75f),
    JEEP("جيب تكتيكي", "Tactical Jeep", 25f, 16f, 1.0f, 120f, 180f, 18, 0.34f, 0.40f, 0.28f, 4.6f, 2.10f, 1.85f),
    BIKE("دراجة نارية", "Dirt Bike", 31f, 22f, 0.42f, 65f, 70f, 6, 0.78f, 0.54f, 0.18f, 2.5f, 0.92f, 1.25f),
    SUV_4X4("دفع رباعي 4×4", "4×4 SUV", 23f, 14f, 0.88f, 125f, 155f, 22, 0.22f, 0.34f, 0.30f, 4.9f, 2.15f, 1.90f),
    ARMORED_TRUCK("شاحنة مصفّحة", "Armored Truck", 19f, 10f, 1.15f, 160f, 260f, 36, 0.36f, 0.38f, 0.40f, 6.0f, 2.35f, 2.25f),
    BUS("حافلة إخلاء صفراء", "Evac School Bus", 17f, 8f, 1.25f, 180f, 230f, 40, 0.88f, 0.66f, 0.14f, 8.2f, 2.48f, 2.75f)
}

data class LastDawnVehicleState(
    val id: String,
    val kind: LastDawnVehicleKind,
    val worldX: Float,
    val worldZ: Float,
    val yaw: Float = 0f,
    val fuel: Float = kind.maxFuel * 0.72f,
    val durability: Float = kind.maxDurability,
    val engineOn: Boolean = false,
    val unlocked: Boolean = true,
    val trunkItems: Map<String, Int> = emptyMap()
)

data class LastDawnWeaponDef(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val glbAsset: String,
    val damage: Int,
    val fireRateSec: Float,
    val magSize: Int,
    val range: Float,
    val noiseRadius: Float,
    val unlockCost: Int,
    val isMelee: Boolean = false
)

enum class LastDawnSkill(val labelAr: String, val labelEn: String, val descAr: String, val descEn: String) {
    COMBAT("القتال", "Combat", "+8% ضرر أسلحة لكل مستوى", "+8% weapon damage per level"),
    SCAVENGING("البحث والغنائم", "Scavenging", "+12% موارد ونقود إضافية", "+12% bonus loot & cash"),
    STEALTH("التخفي", "Stealth", "-14% ضوضاء واكتشاف الزومبي", "-14% zombie noise detection"),
    CRAFTING("التصنيع", "Crafting", "توفير موارد في الوصفات", "Higher crafting efficiency"),
    LEADERSHIP("القيادة", "Leadership", "+12% إنتاج المستوطنة وقوة الرفاق", "+12% settlement & companion boost"),
    DRIVING("القيادة الآلية", "Driving", "-12% استهلاك وقود المركبات", "-12% vehicle fuel consumption")
}

data class LastDawnCraftRecipe(
    val id: String,
    val labelAr: String,
    val labelEn: String,
    val inputs: Map<String, Int>,
    val outputItemId: String,
    val outputQty: Int,
    val category: String // "MED", "AMMO", "SURVIVAL", "VEHICLE", "GEAR"
)

enum class SettlementFacility(
    val id: String,
    val labelAr: String,
    val labelEn: String,
    val descAr: String,
    val descEn: String,
    val maxLevel: Int,
    val baseScrap: Int,
    val baseWood: Int,
    val baseCash: Int
) {
    WALLS("walls", "الأسوار والحماية", "Defense Walls", "ترفع حماية المستوطنة وتقلل هجمات الزومبي.", "Reduces horde attack damage.", 5, 8, 10, 120),
    INFIRMARY("infirmary", "العيادة الطبية", "Infirmary", "تنتج إسعافات وتُشفي اللاعب داخل القاعدة.", "Produces medkits and heals inside base.", 5, 6, 8, 150),
    WORKSHOP("workshop", "ورشة الإصلاح", "Repair Workshop", "تنتج عدة تصليح وتُخفض تكلفة تطوير الأسلحة.", "Produces repair kits & cuts upgrade costs.", 5, 12, 6, 180),
    STORAGE("storage", "مستودع الموارد", "Storage Depot", "يرفع سعة الحقيبة ومكافأة النهب اليومي.", "Increases bag capacity & storage yield.", 5, 8, 12, 100),
    RADIO_TOWER("radio", "برج الراديو", "Radio Tower", "يكشف إشارات استغاثة ومواقع سرية جديدة.", "Picks up distress signals & secret hints.", 4, 14, 6, 220),
    FARM("farm", "مزرعة وتنقية مياه", "Farm & Water", "تنتج الطعام والماء تلقائياً للمستوطنة.", "Passively yields food & clean water.", 5, 4, 12, 110),
    BARRACKS("barracks", "مساكن الناجين", "Survivor Barracks", "تستوعب عدداً أكبر من الناجين الذين تنقذهم.", "Houses more rescued survivors.", 5, 8, 14, 140)
}

data class DynamicWorldEvent(
    val id: String,
    val kind: String, // "DISTRESS", "BROKEN_CAR", "TRADER", "HORDE", "SUPPLY_REQUEST", "SECRET_SIGNAL"
    val titleAr: String,
    val titleEn: String,
    val descAr: String,
    val descEn: String,
    val worldX: Float,
    val worldZ: Float,
    val remainingSec: Float,
    val rewardCash: Int,
    val rewardItems: Map<String, Int>,
    val resolved: Boolean = false,
    val expired: Boolean = false
)

data class LastDawnItemMeta(val id: String, val labelAr: String, val labelEn: String, val icon: String)

object LastDawnSurvivalCatalog {
    private const val OX = LastDawnWorldBounds.ORIGIN_X
    private const val OZ = LastDawnWorldBounds.ORIGIN_Z

    val weapons: List<LastDawnWeaponDef> = listOf(
        LastDawnWeaponDef("w_knife", "سكين نجاة", "Combat Knife", "wpn_pistol_red9.glb", 26, 0.45f, 999, 3.8f, 4f, 0, isMelee = true),
        LastDawnWeaponDef("w_red9", "مسدس ريد 9", "Red9 Pistol", "wpn_pistol_red9.glb", 32, 0.34f, 12, 34f, 24f, 0),
        LastDawnWeaponDef("w_mp5", "رشاش MP5", "MP5 SMG", "wpn_smg_mp5.glb", 24, 0.12f, 30, 32f, 28f, 280),
        LastDawnWeaponDef("w_shotgun", "شوتجن تكتيكي", "Tactical Shotgun", "wpn_shotgun_tactical.glb", 72, 0.68f, 8, 18f, 38f, 420),
        LastDawnWeaponDef("w_ak47", "بندقية AK-47", "AK-47 Rifle", "wpn_rifle_ak47.glb", 44, 0.16f, 30, 48f, 36f, 650),
        LastDawnWeaponDef("w_awm", "قناصة AWM", "AWM Sniper", "wpn_sniper_awm.glb", 145, 0.95f, 5, 95f, 46f, 950),
        LastDawnWeaponDef("w_plasma", "بندقية بلازما", "Plasma Rifle", "wpn_plasma_rifle.glb", 85, 0.22f, 24, 58f, 18f, 1500),
        LastDawnWeaponDef("w_bazooka", "قاذف صواريخ", "Bazooka", "wpn_heavy_bazooka.glb", 260, 1.35f, 2, 62f, 60f, 1800),
        LastDawnWeaponDef("w_minigun", "مدفع رشاش ثقيل", "Heavy Minigun", "wpn_minigun_heavy.glb", 38, 0.08f, 100, 44f, 56f, 2100)
    )

    val itemMetas: Map<String, LastDawnItemMeta> = listOf(
        LastDawnItemMeta("medkit", "حقيبة إسعاف", "Medkit", "MED"),
        LastDawnItemMeta("bandage", "ضمادة", "Bandage", "MED"),
        LastDawnItemMeta("food", "وجبة طعام", "Food Ration", "FOOD"),
        LastDawnItemMeta("water", "زجاجة ماء", "Water Bottle", "WATER"),
        LastDawnItemMeta("ammo", "ذخيرة", "Ammo", "AMMO"),
        LastDawnItemMeta("fuel", "وقود", "Fuel Can", "FUEL"),
        LastDawnItemMeta("scrap", "خردة معدنية", "Scrap Metal", "MAT"),
        LastDawnItemMeta("wood", "خشب", "Wood", "MAT"),
        LastDawnItemMeta("herbs", "أعشاب طبية", "Medicinal Herbs", "MAT"),
        LastDawnItemMeta("gunpowder", "بارود", "Gunpowder", "MAT"),
        LastDawnItemMeta("electronics", "إلكترونيات", "Electronics", "MAT"),
        LastDawnItemMeta("repair_kit", "عدة تصليح", "Repair Kit", "TOOL"),
        LastDawnItemMeta("grenade", "قنبلة حارقة", "Molotov Flame", "FIRE"),
        LastDawnItemMeta("bag_upgrade", "ترقية حقيبة", "Bag Pack", "GEAR")
    ).associateBy { it.id }

    val recipes: List<LastDawnCraftRecipe> = listOf(
        LastDawnCraftRecipe("rc_bandage", "تصنيع ضمادة", "Craft Bandage", mapOf("herbs" to 2), "bandage", 2, "MED"),
        LastDawnCraftRecipe("rc_medkit", "تصنيع حقيبة إسعاف", "Craft Medkit", mapOf("herbs" to 3, "bandage" to 2), "medkit", 1, "MED"),
        LastDawnCraftRecipe("rc_ammo", "تصنيع 24 طلقة", "Craft 24 Ammo", mapOf("scrap" to 3, "gunpowder" to 2), "ammo", 24, "AMMO"),
        LastDawnCraftRecipe("rc_repair", "عدة تصليح مركبة", "Craft Repair Kit", mapOf("scrap" to 5, "electronics" to 1), "repair_kit", 1, "VEHICLE"),
        LastDawnCraftRecipe("rc_water", "تنقية ماء", "Purify Water", mapOf("herbs" to 1, "wood" to 2), "water", 2, "SURVIVAL"),
        LastDawnCraftRecipe("rc_food", "تحضير وجبة", "Cook Ration", mapOf("wood" to 2, "water" to 1), "food", 2, "SURVIVAL"),
        LastDawnCraftRecipe("rc_bag", "توسيع الحقيبة (+10)", "Upgrade Backpack", mapOf("scrap" to 6, "wood" to 8), "bag_upgrade", 1, "GEAR"),
        LastDawnCraftRecipe("rc_fuel", "استخلاص عبوة وقود", "Distill Fuel Can", mapOf("scrap" to 2, "herbs" to 3, "wood" to 2), "fuel", 1, "VEHICLE"),
        LastDawnCraftRecipe("rc_gunpowder", "تحضير بارود", "Mix Gunpowder", mapOf("scrap" to 2, "wood" to 3), "gunpowder", 4, "AMMO"),
        LastDawnCraftRecipe("rc_electronics", "تجميع دوائر إلكترونية", "Assemble Electronics", mapOf("scrap" to 4, "gunpowder" to 2), "electronics", 2, "GEAR"),
        LastDawnCraftRecipe("rc_heavy_ammo", "صندوق ذخيرة ثقيل (+48)", "Heavy Ammo Box (+48)", mapOf("scrap" to 5, "gunpowder" to 4), "ammo", 48, "AMMO"),
        LastDawnCraftRecipe("rc_med_pack", "حقيبة طوارئ (+2 إسعاف)", "Emergency Med Pack", mapOf("herbs" to 4, "water" to 2, "bandage" to 2), "medkit", 2, "MED"),
        LastDawnCraftRecipe("rc_grenade", "قنبلة حارقة (×2)", "Craft 2 Molotovs", mapOf("fuel" to 1, "gunpowder" to 2), "grenade", 2, "AMMO")
    )

    val keyNames: Map<String, Pair<String, String>> = mapOf(
        "key_school_roof" to ("مفتاح مدرسة الفجر" to "Dawn School Key"),
        "key_hospital_archive" to ("مفتاح أرشيف المستشفى" to "Hospital Archive Key"),
        "key_bunker_07" to ("مفتاح الملجأ 07" to "Bunker 07 Key"),
        "key_helix_alpha" to ("بطاقة مختبر HELIX" to "HELIX Lab Keycard"),
        "key_police_armory" to ("مفتاح ترسانة الشرطة" to "Police Armory Key")
    )

    fun initialVehicles(): List<LastDawnVehicleState> = listOf(
        LastDawnVehicleState(
            id = "veh_sedan_dawn", kind = LastDawnVehicleKind.SEDAN,
            worldX = OX + 14f, worldZ = OZ + 12f, yaw = 90f,
            fuel = 78f, durability = 100f, unlocked = true,
            trunkItems = mapOf("water" to 2, "bandage" to 2)
        ),
        LastDawnVehicleState(
            id = "veh_pickup_fuel", kind = LastDawnVehicleKind.PICKUP,
            worldX = OX + 58f, worldZ = OZ + 86f, yaw = 180f,
            fuel = 55f, durability = 115f, unlocked = true,
            trunkItems = mapOf("fuel" to 1, "scrap" to 4)
        ),
        LastDawnVehicleState(
            id = "veh_bike_village", kind = LastDawnVehicleKind.BIKE,
            worldX = OX + 122f, worldZ = OZ - 8f, yaw = 0f,
            fuel = 48f, durability = 68f, unlocked = true
        ),
        LastDawnVehicleState(
            id = "veh_jeep_base", kind = LastDawnVehicleKind.JEEP,
            worldX = OX - 268f, worldZ = OZ - 285f, yaw = 45f,
            fuel = 105f, durability = 180f, unlocked = false,
            trunkItems = mapOf("ammo" to 40, "medkit" to 2)
        ),
        LastDawnVehicleState(
            id = "veh_suv_uni", kind = LastDawnVehicleKind.SUV_4X4,
            worldX = OX + 56f, worldZ = OZ - 92f, yaw = 270f,
            fuel = 92f, durability = 148f, unlocked = true,
            trunkItems = mapOf("medkit" to 1, "food" to 2)
        ),
        LastDawnVehicleState(
            id = "veh_truck_docks", kind = LastDawnVehicleKind.ARMORED_TRUCK,
            worldX = OX + 266f, worldZ = OZ + 154f, yaw = 180f,
            fuel = 110f, durability = 250f, unlocked = true,
            trunkItems = mapOf("scrap" to 8, "repair_kit" to 1)
        ),
        LastDawnVehicleState(
            id = "veh_bus_hub", kind = LastDawnVehicleKind.BUS,
            worldX = OX + 10f, worldZ = OZ - 22f, yaw = 12f,
            fuel = 128f, durability = 210f, unlocked = true,
            trunkItems = mapOf("medkit" to 2, "food" to 4, "water" to 4)
        )
    )

    fun weaponById(id: String): LastDawnWeaponDef = weapons.firstOrNull { it.id == id } ?: weapons[1]
}
