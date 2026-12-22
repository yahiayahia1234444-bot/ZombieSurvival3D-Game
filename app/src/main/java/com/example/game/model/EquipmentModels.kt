package com.example.game.model

import androidx.annotation.Keep

@Keep
enum class EquipmentCategory(val nameAr: String, val nameEn: String) {
    HELMET("خوذة", "Helmets"),
    ARMOR("سترة واقية", "Armor Vests"),
    BACKPACK("حقيبة", "Backpacks"),
    BOOTS("أحذية تكتيكية", "Boots"),
    MEDKIT("إسعافات", "Medkits"),
    SURVIVAL("أدوات البقاء", "Survival"),
    EXPLORATION("الاستكشاف", "Exploration"),
    UTILITY("معدات مساعدة", "Utility"),
    MISSION("أدوات المهام", "Mission Gear");

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.AR) nameAr else nameEn
}

@Keep
enum class EquipmentId(
    val nameAr: String,
    val nameEn: String,
    val descAr: String,
    val descEn: String,
    val category: EquipmentCategory,
    val price: Int,
    val maxHpBonus: Float = 0f,
    val damageReductionPct: Float = 0f,
    val speedBonusPct: Float = 0f,
    val reloadBonusPct: Float = 0f,
    val bagBonus: Int = 0
) {
    // Helmets
    SCOUT_HELMET(
        "خوذة استطلاع", "Scout Helmet", "حماية خفيفة للرأس تقلل الضرر 8%", "Light ballistic helmet (-8% dmg)",
        EquipmentCategory.HELMET, 420, maxHpBonus = 10f, damageReductionPct = 0.08f
    ),
    SWAT_HELMET(
        "خوذة SWAT", "SWAT Helmet", "خوذة تكتيكية متقدمة تقلل الضرر 14%", "Reinforced tactical helmet (-14% dmg)",
        EquipmentCategory.HELMET, 980, maxHpBonus = 18f, damageReductionPct = 0.14f
    ),
    TITAN_HELMET(
        "خوذة تايتان", "Titan Helmet", "أقوى خوذة مدرعة ضد هجمات الزعماء", "Heavy armored visor (-20% dmg)",
        EquipmentCategory.HELMET, 1950, maxHpBonus = 28f, damageReductionPct = 0.20f
    ),
    // Armor Vests
    KEVLAR_VEST(
        "سترة كيفلر", "Kevlar Vest", "درع خفيف يرفع الصحة القصوى ويخفف الضرر", "Lightweight ballistic vest (-12% dmg)",
        EquipmentCategory.ARMOR, 650, maxHpBonus = 20f, damageReductionPct = 0.12f
    ),
    MILITARY_PLATE(
        "درع عسكري", "Military Plate", "صفائح حماية عسكرية متوازنة", "Ceramic plate carrier (-20% dmg)",
        EquipmentCategory.ARMOR, 1480, maxHpBonus = 38f, damageReductionPct = 0.20f
    ),
    EXO_ARMOR(
        "درع إكسو المستقبلي", "Exo Armor", "بدلة حماية متطورة تقلل الضرر 28%", "Powered composite armor (-28% dmg)",
        EquipmentCategory.ARMOR, 2850, maxHpBonus = 60f, damageReductionPct = 0.28f
    ),
    // Backpacks (add-on pouches)
    UTILITY_POUCH(
        "حقيبة وسط تكتيكية", "Tactical Pouch", "تزيد سعة الحقيبة +12 خانة", "Adds +12 extra backpack slots",
        EquipmentCategory.BACKPACK, 480, bagBonus = 12
    ),
    FIELD_RUCKSACK(
        "حقيبة إمداد ميدانية", "Field Rucksack", "تزيد سعة الحقيبة +25 خانة", "Adds +25 extra backpack slots",
        EquipmentCategory.BACKPACK, 1250, bagBonus = 25
    ),
    // Medkits & Recovery
    TRAUMA_KIT(
        "طقم طوارئ", "Trauma Kit", "يرفع أقصى صحة +15 عند امتلاكه", "Permanent +15 max HP reserve",
        EquipmentCategory.MEDKIT, 540, maxHpBonus = 15f
    ),
    NANO_MED_RIG(
        "منظومة علاج سريعة", "Nano Med Rig", "تحسن التلقيم +6% وترفع الصحة +20", "+20 max HP & +6% reload speed",
        EquipmentCategory.MEDKIT, 1650, maxHpBonus = 20f, reloadBonusPct = 0.06f
    ),
    // Survival
    HYDRATION_PACK(
        "حقيبة مياه تكتيكية", "Hydration Pack", "تزيد سرعة الحركة +6% باستمرار", "+6% sprint & combat speed",
        EquipmentCategory.SURVIVAL, 580, speedBonusPct = 0.06f
    ),
    SURVIVAL_RATION_BELT(
        "حزام النجاة", "Survival Belt", "حركة أسرع +5% وسعة حقيبة +8", "+5% speed & +8 bag slots",
        EquipmentCategory.SURVIVAL, 890, speedBonusPct = 0.05f, bagBonus = 8
    ),
    // Exploration
    RECON_COMPASS(
        "بوصلة استطلاع", "Recon Compass", "تسرّع التنقل داخل المناطق المفتوحة +7%", "+7% open-world travel speed",
        EquipmentCategory.EXPLORATION, 720, speedBonusPct = 0.07f
    ),
    HAZARD_FILTER(
        "مرشح هواء كيميائي", "Hazard Filter", "يخفف ضرر الغازات والزومبي الكيميائي 8%", "-8% incoming hazard/combat dmg",
        EquipmentCategory.EXPLORATION, 1120, damageReductionPct = 0.08f
    ),
    // Utility
    FAST_MAG_RIG(
        "حامل مخازن سريع", "Fast-Mag Rig", "يسرّع إعادة التلقيم بنسبة 16%", "16% faster weapon reload",
        EquipmentCategory.UTILITY, 940, reloadBonusPct = 0.16f
    ),
    TACTICAL_GLOVES(
        "قفازات تكتيكية", "Tactical Gloves", "تلقيم أسرع +10% وثبات قتالي أفضل", "10% faster reload speed",
        EquipmentCategory.UTILITY, 560, reloadBonusPct = 0.10f
    ),
    // Mission Gear
    SQUAD_RADIO(
        "راديو القيادة", "Squad Radio", "تجهيز مهام الفرق (+8% تلقيم و+10 صحة)", "Mission comms (+10 HP, +8% reload)",
        EquipmentCategory.MISSION, 820, maxHpBonus = 10f, reloadBonusPct = 0.08f
    ),
    ENGINEER_TOOLKIT(
        "حقيبة مهندس", "Engineer Toolkit", "أداة تفعيل الأجهزة والمهام (+10 سعة)", "Objective toolkit (+10 bag slots)",
        EquipmentCategory.MISSION, 1180, bagBonus = 10, reloadBonusPct = 0.05f
    ),
    // Boots
    COMBAT_BOOTS(
        "أحذية قتالية", "Combat Boots", "أحذية متينة تزيد سرعة الحركة +8% وتضيف +6 صحة", "Tactical boots (+8% speed, +6 HP)",
        EquipmentCategory.BOOTS, 520, maxHpBonus = 6f, speedBonusPct = 0.08f
    ),
    ASSAULT_GREAVES(
        "أحذية الاقتحام المدرعة", "Assault Greaves", "سرعة +12% وتخفيف ضرر 5% أثناء الاشتباك", "Armored combat boots (+12% speed, -5% dmg)",
        EquipmentCategory.BOOTS, 1340, damageReductionPct = 0.05f, speedBonusPct = 0.12f
    ),
    // Protective Gear
    RIOT_SHIELD_RIG(
        "تجهيز الحماية الشامل", "Riot Protection Rig", "درع حماية جانبي يرفع الصحة +30 ويقلل الضرر 16%", "Heavy riot guard (+30 HP, -16% dmg)",
        EquipmentCategory.ARMOR, 2150, maxHpBonus = 30f, damageReductionPct = 0.16f
    );

    fun title(lang: AppLanguage): String = if (lang == AppLanguage.AR) nameAr else nameEn
    fun description(lang: AppLanguage): String = if (lang == AppLanguage.AR) descAr else descEn

    companion object {
        fun fromName(raw: String?): EquipmentId? =
            if (raw.isNullOrBlank()) null else entries.firstOrNull { it.name == raw }
    }
}
