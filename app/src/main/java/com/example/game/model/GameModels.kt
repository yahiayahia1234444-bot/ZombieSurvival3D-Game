package com.example.game.model

import androidx.annotation.Keep

@Keep
enum class AppLanguage {
    AR, EN, FR
}

@Keep
enum class GraphicsQuality(val maxActiveZombies: Int, val chunkRadius: Int, val fogDensity: Float) {
    LOW(maxActiveZombies = 9, chunkRadius = 1, fogDensity = 0.017f),
    MEDIUM(maxActiveZombies = 16, chunkRadius = 2, fogDensity = 0.011f)
}

@Keep
enum class SurvivorGender(val nameAr: String, val nameEn: String) {
    BOY("فارس", "Fares"),
    GIRL("سلمى", "Salma");

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.AR) nameAr else nameEn
}

@Keep
enum class CharacterPreset(
    val gender: SurvivorGender,
    val nameAr: String,
    val nameEn: String,
    val roleAr: String,
    val roleEn: String,
    val isMilitary: Boolean,
    val outfitColorHex: Long
) {
    FARES_TACTICAL(SurvivorGender.BOY, "فارس", "Fares", "جندي محترف", "Pro Soldier", true, 0xFF435362),
    KAREEM_SWAT(SurvivorGender.BOY, "كريم", "Kareem", "قائد فريق", "Squad Leader", true, 0xFF3E4A36),
    OMAR_SCOUT(SurvivorGender.BOY, "عمر", "Omar", "مقاتل خاص", "Special Ops", true, 0xFF1F1F24),
    TARIQ_MEDIC(SurvivorGender.BOY, "طارق", "Tariq", "مسعف ميداني", "Field Medic", true, 0xFFB8C4CE),
    YOUSSEF_ENGINEER(SurvivorGender.BOY, "يوسف", "Youssef", "مهندس قتالي", "Combat Engineer", true, 0xFFB5722A),
    RAMI_SNIPER(SurvivorGender.BOY, "رامي", "Rami", "قناص صحراوي", "Desert Sniper", true, 0xFF8C7352),
    ZAYD_HEAVY(SurvivorGender.BOY, "زيد", "Zayd", "مدرّع ثقيل", "Juggernaut", true, 0xFF38424D),
    HASSAN_DESERT(SurvivorGender.BOY, "حسن", "Hassan", "مغير الرمال", "Dune Raider", false, 0xFF7D4B32),
    SALMA_SURVIVOR(SurvivorGender.GIRL, "سلمى", "Salma", "مستكشفة", "Explorer", false, 0xFF6B7B5C),
    NADA_RECON(SurvivorGender.GIRL, "ندى", "Nada", "جندية هجومية", "Assault Soldier", true, 0xFF4C5944),
    CYBER_VANGUARD(SurvivorGender.GIRL, "ليلى", "Layla", "خبيرة أسلحة", "Weapons Expert", false, 0xFF8C2F5A),
    AMIRA_SCIENTIST(SurvivorGender.GIRL, "أميرة", "Amira", "باحثة فيروسات", "Bio Scientist", false, 0xFF287D7B),
    RIMA_WINTER(SurvivorGender.GIRL, "ريما", "Rima", "قناصة الجليد", "Arctic Ranger", true, 0xFF6A8FA8),
    DANA_SHADOW(SurvivorGender.GIRL, "دانا", "Dana", "متسللة الظل", "Shadow Stealth", true, 0xFF36244A),
    YASMIN_CAPTAIN(SurvivorGender.GIRL, "ياسمين", "Yasmin", "قائدة النخبة", "Elite Captain", true, 0xFF7A2632),
    BILAL_PILOT(SurvivorGender.BOY, "بلال", "Bilal", "طيار المطار", "Airfield Pilot", true, 0xFF4D6147),
    FARAH_BIOCHEM(SurvivorGender.GIRL, "فرح", "Farah", "خبيرة مختبر", "Lab Specialist", false, 0xFFB3C7D1),
    ADEL_BREACHER(SurvivorGender.BOY, "عادل", "Adel", "مقتحم ثقيل", "Heavy Breacher", true, 0xFF2E3338),
    NOUR_SHARPSHOOTER(SurvivorGender.GIRL, "نور", "Nour", "قناصة استطلاع", "Recon Marksman", true, 0xFF9E8561),
    SAMI_HAZMAT(SurvivorGender.BOY, "سامي", "Sami", "وحدة العزل", "Quarantine Unit", true, 0xFFD6B824);

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.AR) nameAr else nameEn
    fun role(lang: AppLanguage): String = if (lang == AppLanguage.AR) roleAr else roleEn

    companion object {
        fun fromName(raw: String?, fallbackGender: SurvivorGender): CharacterPreset =
            entries.firstOrNull { it.name == raw }
                ?: if (fallbackGender == SurvivorGender.GIRL) SALMA_SURVIVOR else FARES_TACTICAL
    }
}

@Keep
enum class ZoneWeather {
    CLEAR, RAIN, SNOW, SANDSTORM, FOG, SPORES, ASH
}

@Keep
enum class BiomeFamily {
    CITY, FOREST, LAB, MILITARY, HOSPITAL, INDUSTRIAL, VILLAGE, RESTRICTED, SNOW, DESERT, COAST, MOUNTAIN, HIGHWAY
}

@Keep
enum class ZoneId(
    val index: Int,
    val nameAr: String,
    val nameEn: String,
    val descAr: String,
    val descEn: String,
    val centerX: Float,
    val centerZ: Float,
    val skyColor: FloatArray,
    val groundColor: FloatArray,
    val roadColor: FloatArray,
    val accentColor: FloatArray,
    val fogColor: FloatArray,
    val biomeEnemyAr: String,
    val biomeEnemyEn: String,
    val skyZenithColor: FloatArray,
    val lightColor: FloatArray,
    val hasMoon: Boolean = false
) {
    ABANDONED_CITY(
        index = 0,
        nameAr = "المدينة المهجورة",
        nameEn = "Abandoned City",
        descAr = "ناطحات سحاب متداعية وشوارع مبللة وحافلات وسيارات محترقة ومروحية دورية",
        descEn = "Crumbling skyscrapers, wet avenues, burning wrecks, patrol chopper",
        centerX = 0f, centerZ = 0f,
        skyColor = floatArrayOf(0.46f, 0.56f, 0.72f),
        groundColor = floatArrayOf(0.24f, 0.27f, 0.28f),
        roadColor = floatArrayOf(0.14f, 0.16f, 0.19f),
        accentColor = floatArrayOf(0.96f, 0.58f, 0.12f),
        fogColor = floatArrayOf(0.32f, 0.40f, 0.50f),
        biomeEnemyAr = "متسكع الشوارع",
        biomeEnemyEn = "Street Stalker",
        skyZenithColor = floatArrayOf(0.14f, 0.22f, 0.36f),
        lightColor = floatArrayOf(0.96f, 0.92f, 0.86f)
    ),
    DARK_FOREST(
        index = 1,
        nameAr = "الغابات المظلمة",
        nameEn = "Dark Forest",
        descAr = "صنوبر كثيف وبرج مراقبة خشبي وكوخ مضاء وجسر فوق جدول ماء تحت القمر",
        descEn = "Dense pine canopy, wooden watchtower, glowing cabin, moonlit creek",
        centerX = 120f, centerZ = 0f,
        skyColor = floatArrayOf(0.14f, 0.26f, 0.38f),
        groundColor = floatArrayOf(0.11f, 0.22f, 0.13f),
        roadColor = floatArrayOf(0.26f, 0.20f, 0.14f),
        accentColor = floatArrayOf(0.98f, 0.62f, 0.20f),
        fogColor = floatArrayOf(0.08f, 0.16f, 0.22f),
        biomeEnemyAr = "صياد الغابة",
        biomeEnemyEn = "Forest Hunter",
        skyZenithColor = floatArrayOf(0.03f, 0.07f, 0.16f),
        lightColor = floatArrayOf(0.68f, 0.80f, 0.98f),
        hasMoon = true
    ),
    SECRET_LAB(
        index = 2,
        nameAr = "المختبرات السرية",
        nameEn = "Secret Lab",
        descAr = "قاعة أبحاث داخلية بحاضنة DNA زرقاء دوّارة ومنصات تحكم وممرات علوية",
        descEn = "Interior bio-lab with rotating cyan DNA tank, consoles, catwalks",
        centerX = -120f, centerZ = 0f,
        skyColor = floatArrayOf(0.05f, 0.18f, 0.28f),
        groundColor = floatArrayOf(0.16f, 0.22f, 0.28f),
        roadColor = floatArrayOf(0.10f, 0.15f, 0.20f),
        accentColor = floatArrayOf(0.10f, 0.86f, 1.0f),
        fogColor = floatArrayOf(0.04f, 0.12f, 0.20f),
        biomeEnemyAr = "متحول المختبر",
        biomeEnemyEn = "Lab Subject",
        skyZenithColor = floatArrayOf(0.02f, 0.06f, 0.11f),
        lightColor = floatArrayOf(0.56f, 0.88f, 1.0f)
    ),
    MILITARY_BASE(
        index = 3,
        nameAr = "القاعدة العسكرية",
        nameEn = "Military Base",
        descAr = "أسوار محصّنة وأبراج حراسة وهنغر طائرات مفتوح وهامفي ومتاريس رملية",
        descEn = "Fortified gate, watchtowers, walk-in hangar, armored Humvees",
        centerX = 0f, centerZ = 120f,
        skyColor = floatArrayOf(0.54f, 0.60f, 0.68f),
        groundColor = floatArrayOf(0.32f, 0.29f, 0.22f),
        roadColor = floatArrayOf(0.19f, 0.19f, 0.18f),
        accentColor = floatArrayOf(0.95f, 0.74f, 0.18f),
        fogColor = floatArrayOf(0.38f, 0.40f, 0.42f),
        biomeEnemyAr = "حارس مدرّع",
        biomeEnemyEn = "Armored Guard",
        skyZenithColor = floatArrayOf(0.20f, 0.30f, 0.48f),
        lightColor = floatArrayOf(1.0f, 0.94f, 0.82f)
    ),
    ABANDONED_HOSPITAL(
        index = 4,
        nameAr = "المستشفى المهجور",
        nameEn = "Abandoned Hospital",
        descAr = "مبنى مستشفى ضخم بصليب أحمر ومظلة دخول وسيارات إسعاف وخيمة فرز",
        descEn = "Concrete hospital, glowing red cross, ambulances, triage tent",
        centerX = 0f, centerZ = -120f,
        skyColor = floatArrayOf(0.52f, 0.60f, 0.66f),
        groundColor = floatArrayOf(0.26f, 0.29f, 0.30f),
        roadColor = floatArrayOf(0.18f, 0.20f, 0.22f),
        accentColor = floatArrayOf(0.96f, 0.20f, 0.22f),
        fogColor = floatArrayOf(0.36f, 0.42f, 0.46f),
        biomeEnemyAr = "مصاب الأجنحة",
        biomeEnemyEn = "Ward Infected",
        skyZenithColor = floatArrayOf(0.22f, 0.30f, 0.42f),
        lightColor = floatArrayOf(0.94f, 0.96f, 1.0f)
    ),
    INDUSTRIAL_ZONE(
        index = 5,
        nameAr = "المنطقة الصناعية",
        nameEn = "Industrial Zone",
        descAr = "مداخن شاهقة بدخان متصاعد وخزانات نفط ورافعة وحاويات ورافعة شوكية",
        descEn = "Smoking stacks, oil silos, gantry crane, containers, forklift",
        centerX = 120f, centerZ = 120f,
        skyColor = floatArrayOf(0.86f, 0.54f, 0.28f),
        groundColor = floatArrayOf(0.25f, 0.21f, 0.18f),
        roadColor = floatArrayOf(0.16f, 0.14f, 0.13f),
        accentColor = floatArrayOf(0.98f, 0.54f, 0.12f),
        fogColor = floatArrayOf(0.42f, 0.30f, 0.22f),
        biomeEnemyAr = "عامل الحديد",
        biomeEnemyEn = "Iron Bruiser",
        skyZenithColor = floatArrayOf(0.22f, 0.26f, 0.40f),
        lightColor = floatArrayOf(1.0f, 0.80f, 0.58f)
    ),
    INFECTED_VILLAGE(
        index = 6,
        nameAr = "القرية المصابة",
        nameEn = "Infected Village",
        descAr = "منازل قرميدية وكنيسة ذات برج وطاحونة هواء دوّارة وأكشاك سوق عند الغروب",
        descEn = "Terracotta cottages, church steeple, rotating windmill, market stalls",
        centerX = -120f, centerZ = 120f,
        skyColor = floatArrayOf(0.96f, 0.62f, 0.30f),
        groundColor = floatArrayOf(0.28f, 0.27f, 0.17f),
        roadColor = floatArrayOf(0.34f, 0.27f, 0.19f),
        accentColor = floatArrayOf(0.96f, 0.72f, 0.26f),
        fogColor = floatArrayOf(0.48f, 0.34f, 0.22f),
        biomeEnemyAr = "طواف القرية",
        biomeEnemyEn = "Village Crawler",
        skyZenithColor = floatArrayOf(0.24f, 0.26f, 0.46f),
        lightColor = floatArrayOf(1.0f, 0.84f, 0.60f)
    ),
    RESTRICTED_AREA(
        index = 7,
        nameAr = "المنطقة المحظورة",
        nameEn = "Restricted Area",
        descAr = "سماء حمراء سامة وبوابة إشعاعية وصفارات إنذار وبرج إرسال عملاق",
        descEn = "Blood-red sky, hazard gate, flashing sirens, crimson radio tower",
        centerX = -120f, centerZ = -120f,
        skyColor = floatArrayOf(0.84f, 0.18f, 0.20f),
        groundColor = floatArrayOf(0.20f, 0.14f, 0.15f),
        roadColor = floatArrayOf(0.12f, 0.10f, 0.12f),
        accentColor = floatArrayOf(1.0f, 0.22f, 0.22f),
        fogColor = floatArrayOf(0.32f, 0.08f, 0.11f),
        biomeEnemyAr = "حارس المنطقة",
        biomeEnemyEn = "Hazard Warden",
        skyZenithColor = floatArrayOf(0.12f, 0.04f, 0.09f),
        lightColor = floatArrayOf(1.0f, 0.56f, 0.56f),
        hasMoon = true
    ),
    SNOW_MOUNTAINS(
        index = 8,
        nameAr = "المنطقة الثلجية",
        nameEn = "Snow Mountains",
        descAr = "قمم متجمدة وأشجار صنوبر مكسوة بالثلج وكوخ دافئ وبرج مراقبة جليدي",
        descEn = "Frozen peaks, snow-capped pines, glowing cabin, icy watchtower",
        centerX = 120f, centerZ = -120f,
        skyColor = floatArrayOf(0.68f, 0.80f, 0.92f),
        groundColor = floatArrayOf(0.76f, 0.83f, 0.90f),
        roadColor = floatArrayOf(0.42f, 0.48f, 0.56f),
        accentColor = floatArrayOf(0.32f, 0.82f, 1.0f),
        fogColor = floatArrayOf(0.66f, 0.76f, 0.86f),
        biomeEnemyAr = "متجمد الجبل",
        biomeEnemyEn = "Frost Stalker",
        skyZenithColor = floatArrayOf(0.24f, 0.38f, 0.62f),
        lightColor = floatArrayOf(0.92f, 0.96f, 1.0f)
    ),
    SCORCHED_DESERT(
        index = 9,
        nameAr = "الصحراء الحارقة",
        nameEn = "Scorched Desert",
        descAr = "كثبان رملية ذهبية وصخور وادي وموقع استطلاع مهجور ومركبات صدئة",
        descEn = "Golden dunes, canyon arches, abandoned outpost, rusted convoy",
        centerX = 240f, centerZ = 0f,
        skyColor = floatArrayOf(0.96f, 0.76f, 0.46f),
        groundColor = floatArrayOf(0.68f, 0.54f, 0.34f),
        roadColor = floatArrayOf(0.44f, 0.34f, 0.22f),
        accentColor = floatArrayOf(0.98f, 0.64f, 0.16f),
        fogColor = floatArrayOf(0.74f, 0.58f, 0.36f),
        biomeEnemyAr = "هائم الرمال",
        biomeEnemyEn = "Dune Raider",
        skyZenithColor = floatArrayOf(0.36f, 0.44f, 0.64f),
        lightColor = floatArrayOf(1.0f, 0.90f, 0.68f)
    ),
    SUBURBAN_RUINS(
        index = 10, nameAr = "الضاحية المهجورة", nameEn = "Suburban Ruins",
        descAr = "منازل سكنية متناثرة وحدائق مهملة وشوارع جانبية", descEn = "Abandoned suburban homes, overgrown yards, side streets",
        centerX = -240f, centerZ = 0f,
        skyColor = floatArrayOf(0.50f, 0.57f, 0.67f), groundColor = floatArrayOf(0.24f, 0.30f, 0.20f),
        roadColor = floatArrayOf(0.18f, 0.19f, 0.21f), accentColor = floatArrayOf(0.92f, 0.66f, 0.24f),
        fogColor = floatArrayOf(0.35f, 0.42f, 0.48f), biomeEnemyAr = "ساكن الضاحية", biomeEnemyEn = "Suburb Crawler",
        skyZenithColor = floatArrayOf(0.18f, 0.26f, 0.40f), lightColor = floatArrayOf(0.94f, 0.90f, 0.82f)
    ),
    DOWNTOWN_HIGHWAY(
        index = 11, nameAr = "الطريق السريع", nameEn = "Downtown Highway",
        descAr = "طريق سريع متعدد المسارات وسيارات متوقفة وجسور مشاة", descEn = "Multi-lane highway, stalled convoy, concrete overpasses",
        centerX = 360f, centerZ = 0f,
        skyColor = floatArrayOf(0.56f, 0.60f, 0.66f), groundColor = floatArrayOf(0.22f, 0.23f, 0.24f),
        roadColor = floatArrayOf(0.13f, 0.14f, 0.16f), accentColor = floatArrayOf(0.98f, 0.72f, 0.18f),
        fogColor = floatArrayOf(0.38f, 0.41f, 0.46f), biomeEnemyAr = "قاطع الطريق", biomeEnemyEn = "Road Stalker",
        skyZenithColor = floatArrayOf(0.16f, 0.20f, 0.32f), lightColor = floatArrayOf(0.96f, 0.88f, 0.76f)
    ),
    ABANDONED_MALL(
        index = 12, nameAr = "المركز التجاري المهجور", nameEn = "Abandoned Mall",
        descAr = "مبنى تجاري واسع بمتاجر داخلية ومواقف سيارات", descEn = "Expansive abandoned mall with walk-in storefronts and plaza",
        centerX = -240f, centerZ = 120f,
        skyColor = floatArrayOf(0.42f, 0.50f, 0.62f), groundColor = floatArrayOf(0.28f, 0.28f, 0.30f),
        roadColor = floatArrayOf(0.16f, 0.17f, 0.19f), accentColor = floatArrayOf(0.22f, 0.84f, 0.96f),
        fogColor = floatArrayOf(0.28f, 0.34f, 0.44f), biomeEnemyAr = "حارس المول", biomeEnemyEn = "Mall Runner",
        skyZenithColor = floatArrayOf(0.12f, 0.18f, 0.30f), lightColor = floatArrayOf(0.90f, 0.92f, 1.0f)
    ),
    HARBOR_VILLAGE(
        index = 13, nameAr = "قرية الميناء", nameEn = "Harbor Village",
        descAr = "أكواخ خشبية ساحلية وقوارب وممرات حجرية قرب البحر", descEn = "Coastal cottages, wooden piers, boats and stone lanes",
        centerX = 240f, centerZ = 120f,
        skyColor = floatArrayOf(0.48f, 0.66f, 0.82f), groundColor = floatArrayOf(0.32f, 0.30f, 0.24f),
        roadColor = floatArrayOf(0.24f, 0.22f, 0.20f), accentColor = floatArrayOf(0.18f, 0.78f, 0.92f),
        fogColor = floatArrayOf(0.40f, 0.54f, 0.66f), biomeEnemyAr = "بحّار مصاب", biomeEnemyEn = "Harbor Infected",
        skyZenithColor = floatArrayOf(0.14f, 0.30f, 0.52f), lightColor = floatArrayOf(0.92f, 0.96f, 1.0f)
    ),
    MOUNTAIN_HAMLET(
        index = 14, nameAr = "قرية الجبل", nameEn = "Mountain Hamlet",
        descAr = "منازل حجرية عالية بين الصخور وأشجار السرو والضباب", descEn = "Highland stone hamlet nestled among cliffs and misty pines",
        centerX = 360f, centerZ = 120f,
        skyColor = floatArrayOf(0.58f, 0.64f, 0.72f), groundColor = floatArrayOf(0.26f, 0.28f, 0.24f),
        roadColor = floatArrayOf(0.32f, 0.28f, 0.22f), accentColor = floatArrayOf(0.95f, 0.62f, 0.26f),
        fogColor = floatArrayOf(0.46f, 0.52f, 0.58f), biomeEnemyAr = "مهاجم المرتفعات", biomeEnemyEn = "Ridge Brute",
        skyZenithColor = floatArrayOf(0.20f, 0.28f, 0.44f), lightColor = floatArrayOf(0.94f, 0.94f, 0.90f)
    ),
    FARMSTEAD_VALLEY(
        index = 15, nameAr = "وادي المزارع", nameEn = "Farmstead Valley",
        descAr = "حظائر حمراء وصوامع حبوب وطواحين وحقول واسعة", descEn = "Red barns, grain silos, windmills and wide farmlands",
        centerX = -240f, centerZ = -120f,
        skyColor = floatArrayOf(0.76f, 0.64f, 0.42f), groundColor = floatArrayOf(0.34f, 0.32f, 0.16f),
        roadColor = floatArrayOf(0.38f, 0.30f, 0.20f), accentColor = floatArrayOf(0.96f, 0.56f, 0.16f),
        fogColor = floatArrayOf(0.54f, 0.44f, 0.28f), biomeEnemyAr = "مصاب الحقول", biomeEnemyEn = "Field Walker",
        skyZenithColor = floatArrayOf(0.28f, 0.32f, 0.46f), lightColor = floatArrayOf(1.0f, 0.88f, 0.64f)
    ),
    SWAMP_WOODLANDS(
        index = 16, nameAr = "غابة المستنقعات", nameEn = "Swamp Woodlands",
        descAr = "أشجار متشابكة وبرك ماء ضحلة وضباب أخضر كثيف", descEn = "Dense swamp trees, shallow pools and thick emerald mist",
        centerX = 240f, centerZ = -120f,
        skyColor = floatArrayOf(0.18f, 0.30f, 0.24f), groundColor = floatArrayOf(0.12f, 0.20f, 0.14f),
        roadColor = floatArrayOf(0.20f, 0.18f, 0.12f), accentColor = floatArrayOf(0.32f, 0.94f, 0.46f),
        fogColor = floatArrayOf(0.14f, 0.24f, 0.18f), biomeEnemyAr = "متحول المستنقع", biomeEnemyEn = "Bog Mutant",
        skyZenithColor = floatArrayOf(0.05f, 0.10f, 0.08f), lightColor = floatArrayOf(0.72f, 0.92f, 0.76f), hasMoon = true
    ),
    REDWOOD_CANYON(
        index = 17, nameAr = "وادي السكويا", nameEn = "Redwood Canyon",
        descAr = "أشجار عملاقة وجدران صخرية عالية ومسارات خشبية", descEn = "Towering redwoods, canyon cliffs and timber trails",
        centerX = 360f, centerZ = -120f,
        skyColor = floatArrayOf(0.38f, 0.48f, 0.56f), groundColor = floatArrayOf(0.20f, 0.22f, 0.13f),
        roadColor = floatArrayOf(0.28f, 0.20f, 0.14f), accentColor = floatArrayOf(0.94f, 0.48f, 0.22f),
        fogColor = floatArrayOf(0.26f, 0.34f, 0.38f), biomeEnemyAr = "ظل الغابة", biomeEnemyEn = "Canopy Hunter",
        skyZenithColor = floatArrayOf(0.12f, 0.18f, 0.30f), lightColor = floatArrayOf(0.92f, 0.84f, 0.74f)
    ),
    ROCKY_GORGE(
        index = 18, nameAr = "المضيق الصخري", nameEn = "Rocky Gorge",
        descAr = "ممر جبلي وعر تحيط به الصخور والأنقاض والجسور", descEn = "Rugged canyon gorge with cliffs, rubble and crossings",
        centerX = -240f, centerZ = 240f,
        skyColor = floatArrayOf(0.62f, 0.52f, 0.44f), groundColor = floatArrayOf(0.36f, 0.28f, 0.22f),
        roadColor = floatArrayOf(0.26f, 0.21f, 0.18f), accentColor = floatArrayOf(0.98f, 0.46f, 0.18f),
        fogColor = floatArrayOf(0.46f, 0.36f, 0.30f), biomeEnemyAr = "كاسر الصخور", biomeEnemyEn = "Gorge Titan",
        skyZenithColor = floatArrayOf(0.24f, 0.20f, 0.28f), lightColor = floatArrayOf(1.0f, 0.82f, 0.68f)
    ),
    HIGHLAND_PASS(
        index = 19, nameAr = "ممر المرتفعات", nameEn = "Highland Pass",
        descAr = "طريق جبلي مرتفع بنقاط تفتيش وصخور حادة", descEn = "High-altitude pass with checkpoints and jagged ridges",
        centerX = -120f, centerZ = 240f,
        skyColor = floatArrayOf(0.50f, 0.58f, 0.70f), groundColor = floatArrayOf(0.30f, 0.32f, 0.30f),
        roadColor = floatArrayOf(0.22f, 0.22f, 0.24f), accentColor = floatArrayOf(0.44f, 0.82f, 0.98f),
        fogColor = floatArrayOf(0.40f, 0.48f, 0.56f), biomeEnemyAr = "حارس الممر", biomeEnemyEn = "Pass Warden",
        skyZenithColor = floatArrayOf(0.16f, 0.24f, 0.42f), lightColor = floatArrayOf(0.90f, 0.94f, 1.0f)
    ),
    OASIS_OUTPOST(
        index = 20, nameAr = "واحة الصحراء", nameEn = "Oasis Outpost",
        descAr = "نخيل وبركة ماء زرقاء وسط الكثبان ونقطة إمداد", descEn = "Palm oasis, desert spring, and fortified supply camp",
        centerX = 0f, centerZ = 240f,
        skyColor = floatArrayOf(0.92f, 0.78f, 0.52f), groundColor = floatArrayOf(0.72f, 0.58f, 0.36f),
        roadColor = floatArrayOf(0.46f, 0.38f, 0.24f), accentColor = floatArrayOf(0.16f, 0.84f, 0.72f),
        fogColor = floatArrayOf(0.68f, 0.58f, 0.40f), biomeEnemyAr = "مغير الواحة", biomeEnemyEn = "Oasis Raider",
        skyZenithColor = floatArrayOf(0.22f, 0.42f, 0.68f), lightColor = floatArrayOf(1.0f, 0.94f, 0.74f)
    ),
    CANYON_HIGHWAY(
        index = 21, nameAr = "طريق الوادي الصحراوي", nameEn = "Canyon Highway",
        descAr = "طريق سريع عبر الوديان الحمراء وقافلة مهجورة", descEn = "Desert highway winding through red mesas and wrecks",
        centerX = 120f, centerZ = 240f,
        skyColor = floatArrayOf(0.94f, 0.64f, 0.36f), groundColor = floatArrayOf(0.60f, 0.38f, 0.24f),
        roadColor = floatArrayOf(0.20f, 0.18f, 0.18f), accentColor = floatArrayOf(0.98f, 0.58f, 0.14f),
        fogColor = floatArrayOf(0.68f, 0.46f, 0.28f), biomeEnemyAr = "مفترس الوادي", biomeEnemyEn = "Mesa Runner",
        skyZenithColor = floatArrayOf(0.32f, 0.24f, 0.36f), lightColor = floatArrayOf(1.0f, 0.84f, 0.60f)
    ),
    FROZEN_LAKE(
        index = 22, nameAr = "البحيرة المتجمدة", nameEn = "Frozen Lake",
        descAr = "سطح جليدي متلألئ وكوخ صيد وصنوبر ثلجي", descEn = "Icy lake surface, cabin outposts and frosted pines",
        centerX = 240f, centerZ = 240f,
        skyColor = floatArrayOf(0.62f, 0.76f, 0.90f), groundColor = floatArrayOf(0.70f, 0.82f, 0.94f),
        roadColor = floatArrayOf(0.46f, 0.58f, 0.70f), accentColor = floatArrayOf(0.26f, 0.86f, 1.0f),
        fogColor = floatArrayOf(0.58f, 0.72f, 0.86f), biomeEnemyAr = "زومبي الجليد", biomeEnemyEn = "Ice Fiend",
        skyZenithColor = floatArrayOf(0.18f, 0.32f, 0.58f), lightColor = floatArrayOf(0.88f, 0.96f, 1.0f)
    ),
    GLACIER_BUNKER(
        index = 23, nameAr = "مخبأ الجليد", nameEn = "Glacier Bunker",
        descAr = "مخبأ أبحاث خرساني داخل الثلوج الكثيفة", descEn = "Reinforced research bunker buried in alpine snow",
        centerX = 360f, centerZ = 240f,
        skyColor = floatArrayOf(0.54f, 0.68f, 0.84f), groundColor = floatArrayOf(0.78f, 0.84f, 0.92f),
        roadColor = floatArrayOf(0.32f, 0.38f, 0.46f), accentColor = floatArrayOf(0.98f, 0.68f, 0.16f),
        fogColor = floatArrayOf(0.52f, 0.66f, 0.80f), biomeEnemyAr = "مدرّع القطب", biomeEnemyEn = "Glacier Guard",
        skyZenithColor = floatArrayOf(0.14f, 0.24f, 0.46f), lightColor = floatArrayOf(0.90f, 0.95f, 1.0f)
    ),
    SUNSET_BEACH(
        index = 24, nameAr = "شاطئ الغروب", nameEn = "Sunset Beach",
        descAr = "رمال ساحلية وأمواج زرقاء ومظلات شاطئية ومباني منتجع", descEn = "Golden shoreline, surfboards, cabanas and coastal boardwalk",
        centerX = -240f, centerZ = -240f,
        skyColor = floatArrayOf(0.96f, 0.58f, 0.38f), groundColor = floatArrayOf(0.74f, 0.64f, 0.44f),
        roadColor = floatArrayOf(0.24f, 0.46f, 0.62f), accentColor = floatArrayOf(0.98f, 0.42f, 0.26f),
        fogColor = floatArrayOf(0.70f, 0.48f, 0.38f), biomeEnemyAr = "طواف الشاطئ", biomeEnemyEn = "Shore Walker",
        skyZenithColor = floatArrayOf(0.26f, 0.26f, 0.52f), lightColor = floatArrayOf(1.0f, 0.82f, 0.64f)
    ),
    COASTAL_DOCKS(
        index = 25, nameAr = "أرصفة الساحل", nameEn = "Coastal Docks",
        descAr = "حاويات شحن بحرية ورافعات وأرصفة خشبية على البحر", descEn = "Shipping docks, cargo containers and sea cranes",
        centerX = -120f, centerZ = -240f,
        skyColor = floatArrayOf(0.44f, 0.58f, 0.70f), groundColor = floatArrayOf(0.26f, 0.28f, 0.30f),
        roadColor = floatArrayOf(0.14f, 0.28f, 0.38f), accentColor = floatArrayOf(0.96f, 0.68f, 0.14f),
        fogColor = floatArrayOf(0.34f, 0.46f, 0.56f), biomeEnemyAr = "حارس الرصيف", biomeEnemyEn = "Dock Bruiser",
        skyZenithColor = floatArrayOf(0.12f, 0.22f, 0.36f), lightColor = floatArrayOf(0.92f, 0.94f, 0.96f)
    ),
    LIGHTHOUSE_COVE(
        index = 26, nameAr = "خليج المنارة", nameEn = "Lighthouse Cove",
        descAr = "منارة ساحلية مضاءة ومنحدرات بحرية تحت الغيوم", descEn = "Beacon lighthouse on rocky coastal cliffs under storm clouds",
        centerX = 0f, centerZ = -240f,
        skyColor = floatArrayOf(0.28f, 0.40f, 0.54f), groundColor = floatArrayOf(0.24f, 0.28f, 0.26f),
        roadColor = floatArrayOf(0.12f, 0.24f, 0.34f), accentColor = floatArrayOf(0.98f, 0.90f, 0.34f),
        fogColor = floatArrayOf(0.24f, 0.34f, 0.46f), biomeEnemyAr = "مصاب المنارة", biomeEnemyEn = "Cove Stalker",
        skyZenithColor = floatArrayOf(0.08f, 0.14f, 0.26f), lightColor = floatArrayOf(0.82f, 0.90f, 1.0f), hasMoon = true
    ),
    RAIL_DEPOT(
        index = 27, nameAr = "مستودع القطارات", nameEn = "Rail Depot",
        descAr = "سكك حديدية وعربات قطار مهجورة ومستودعات صناعية", descEn = "Rail yards, derelict train cars and brick warehouses",
        centerX = 120f, centerZ = -240f,
        skyColor = floatArrayOf(0.58f, 0.48f, 0.38f), groundColor = floatArrayOf(0.26f, 0.22f, 0.19f),
        roadColor = floatArrayOf(0.18f, 0.16f, 0.16f), accentColor = floatArrayOf(0.98f, 0.52f, 0.14f),
        fogColor = floatArrayOf(0.42f, 0.34f, 0.28f), biomeEnemyAr = "مهندس مصاب", biomeEnemyEn = "Rail Brute",
        skyZenithColor = floatArrayOf(0.20f, 0.22f, 0.34f), lightColor = floatArrayOf(0.98f, 0.84f, 0.66f)
    ),
    POWER_PLANT(
        index = 28, nameAr = "محطة الطاقة", nameEn = "Power Plant",
        descAr = "أبراج تبريد ضخمة ومولدات كهرباء وأسلاك عالية الجهد", descEn = "Cooling towers, substations and glowing energy conduits",
        centerX = 240f, centerZ = -240f,
        skyColor = floatArrayOf(0.32f, 0.38f, 0.44f), groundColor = floatArrayOf(0.20f, 0.22f, 0.24f),
        roadColor = floatArrayOf(0.14f, 0.15f, 0.17f), accentColor = floatArrayOf(0.36f, 0.96f, 0.44f),
        fogColor = floatArrayOf(0.22f, 0.30f, 0.32f), biomeEnemyAr = "متحول الطاقة", biomeEnemyEn = "Reactor Mutant",
        skyZenithColor = floatArrayOf(0.08f, 0.12f, 0.20f), lightColor = floatArrayOf(0.84f, 0.98f, 0.88f)
    ),
    AIRFIELD_DELTA(
        index = 29, nameAr = "القاعدة الجوية دلتا", nameEn = "Airfield Delta",
        descAr = "مدرج طائرات عسكري خيالي وهناغر وحظائر دفاعية", descEn = "Fictional tactical runway, hangars and armored checkpoints",
        centerX = 360f, centerZ = -240f,
        skyColor = floatArrayOf(0.46f, 0.56f, 0.68f), groundColor = floatArrayOf(0.30f, 0.28f, 0.22f),
        roadColor = floatArrayOf(0.16f, 0.17f, 0.19f), accentColor = floatArrayOf(0.96f, 0.78f, 0.20f),
        fogColor = floatArrayOf(0.34f, 0.42f, 0.50f), biomeEnemyAr = "حارس المدرج", biomeEnemyEn = "Delta Trooper",
        skyZenithColor = floatArrayOf(0.14f, 0.22f, 0.38f), lightColor = floatArrayOf(0.96f, 0.92f, 0.84f)
    );

    val biomeFamily: BiomeFamily
        get() = when (this) {
            ABANDONED_CITY, SUBURBAN_RUINS -> BiomeFamily.CITY
            DARK_FOREST, SWAMP_WOODLANDS, REDWOOD_CANYON -> BiomeFamily.FOREST
            SECRET_LAB -> BiomeFamily.LAB
            MILITARY_BASE, AIRFIELD_DELTA -> BiomeFamily.MILITARY
            ABANDONED_HOSPITAL, ABANDONED_MALL -> BiomeFamily.HOSPITAL
            INDUSTRIAL_ZONE, RAIL_DEPOT, POWER_PLANT -> BiomeFamily.INDUSTRIAL
            INFECTED_VILLAGE, HARBOR_VILLAGE, MOUNTAIN_HAMLET, FARMSTEAD_VALLEY -> BiomeFamily.VILLAGE
            RESTRICTED_AREA -> BiomeFamily.RESTRICTED
            SNOW_MOUNTAINS, FROZEN_LAKE, GLACIER_BUNKER -> BiomeFamily.SNOW
            SCORCHED_DESERT, OASIS_OUTPOST, CANYON_HIGHWAY -> BiomeFamily.DESERT
            SUNSET_BEACH, COASTAL_DOCKS, LIGHTHOUSE_COVE -> BiomeFamily.COAST
            ROCKY_GORGE, HIGHLAND_PASS -> BiomeFamily.MOUNTAIN
            DOWNTOWN_HIGHWAY -> BiomeFamily.HIGHWAY
        }

    val weather: ZoneWeather
        get() = when (this) {
            SNOW_MOUNTAINS, FROZEN_LAKE, GLACIER_BUNKER -> ZoneWeather.SNOW
            SCORCHED_DESERT, OASIS_OUTPOST, CANYON_HIGHWAY -> ZoneWeather.SANDSTORM
            ABANDONED_CITY, COASTAL_DOCKS, LIGHTHOUSE_COVE, DOWNTOWN_HIGHWAY, ABANDONED_MALL -> ZoneWeather.RAIN
            DARK_FOREST, SWAMP_WOODLANDS, REDWOOD_CANYON -> ZoneWeather.SPORES
            INDUSTRIAL_ZONE, RESTRICTED_AREA, RAIL_DEPOT, POWER_PLANT -> ZoneWeather.ASH
            ROCKY_GORGE, HIGHLAND_PASS, MOUNTAIN_HAMLET -> ZoneWeather.FOG
            else -> ZoneWeather.CLEAR
        }

    fun title(lang: AppLanguage): String = if (lang == AppLanguage.AR) nameAr else nameEn
    fun description(lang: AppLanguage): String = if (lang == AppLanguage.AR) descAr else descEn
    fun biomeEnemyName(lang: AppLanguage): String = if (lang == AppLanguage.AR) biomeEnemyAr else biomeEnemyEn

    companion object {
        fun forStage(stage: Int): ZoneId {
            return CampaignCatalog.stage(stage).zone
        }

        fun nearestTo(x: Float, z: Float): ZoneId {
            return entries.minByOrNull {
                val dx = x - it.centerX
                val dz = z - it.centerZ
                dx * dx + dz * dz
            } ?: ABANDONED_CITY
        }
    }
}

@Keep
enum class WeaponId(
    val nameAr: String,
    val nameEn: String,
    val descAr: String,
    val descEn: String,
    val price: Int,
    val baseDamage: Float,
    val baseFireRate: Float, // shots per second
    val baseMagSize: Int,
    val baseReloadSec: Float,
    val upgradeBaseCost: Int,
    val range: Float,
    val pellets: Int = 1,
    val spread: Float = 0.015f,
    val explosiveRadius: Float = 0f,
    val piercing: Boolean = false,
    val colorRgb: FloatArray,
    val startingReserve: Int,
    val ammoWeight: Float,
    val recoilPitch: Float = 1.6f,
    val recoilKick: Float = 0.45f,
    val isEnergy: Boolean = false,
    val rarity: WeaponRarity = WeaponRarity.COMMON,
    val category: WeaponCategory = WeaponCategory.PISTOL
) {
    RED9(
        nameAr = "ريد 9", nameEn = "Red9",
        descAr = "مسدس كلاسيكي متوازن ودقيق بمقبض خشبي",
        descEn = "Balanced classic pistol with crisp accuracy",
        price = 0, baseDamage = 26f, baseFireRate = 3.2f, baseMagSize = 12,
        baseReloadSec = 1.4f, upgradeBaseCost = 140, range = 55f,
        colorRgb = floatArrayOf(0.55f, 0.34f, 0.18f), startingReserve = 84, ammoWeight = 0.15f,
        recoilPitch = 1.25f, recoilKick = 0.40f,
        rarity = WeaponRarity.COMMON, category = WeaponCategory.PISTOL
    ),
    SMG(
        nameAr = "رشاش خفيف", nameEn = "SMG MP-X",
        descAr = "سريع جداً ومناسب للاشتباك القريب بارتداد خفيف",
        descEn = "Ultra-fast CQC submachine gun with low recoil",
        price = 750, baseDamage = 17f, baseFireRate = 10.5f, baseMagSize = 32,
        baseReloadSec = 1.65f, upgradeBaseCost = 220, range = 42f, spread = 0.055f,
        colorRgb = floatArrayOf(0.24f, 0.27f, 0.32f), startingReserve = 160, ammoWeight = 0.10f,
        recoilPitch = 0.90f, recoilKick = 0.30f,
        rarity = WeaponRarity.UNCOMMON, category = WeaponCategory.SMG
    ),
    SHOTGUN(
        nameAr = "شوت جن", nameEn = "Shotgun",
        descAr = "بندقية رش مدمرة للمسافات القريبة ضد الحشود",
        descEn = "Devastating close-range spread against hordes",
        price = 950, baseDamage = 21f, baseFireRate = 1.25f, baseMagSize = 6,
        baseReloadSec = 2.0f, upgradeBaseCost = 260, range = 28f, pellets = 5, spread = 0.14f,
        colorRgb = floatArrayOf(0.32f, 0.35f, 0.38f), startingReserve = 36, ammoWeight = 0.35f,
        recoilPitch = 3.4f, recoilKick = 0.92f,
        rarity = WeaponRarity.UNCOMMON, category = WeaponCategory.SHOTGUN
    ),
    MAGNUM(
        nameAr = "ماجنوم", nameEn = "Magnum",
        descAr = "ريفولفر ثقيل برصاص خارق للمدرّعين والعمالقة",
        descEn = "Heavy revolver delivering armor-cracking impact",
        price = 1200, baseDamage = 78f, baseFireRate = 1.4f, baseMagSize = 6,
        baseReloadSec = 1.9f, upgradeBaseCost = 300, range = 65f, spread = 0.01f,
        colorRgb = floatArrayOf(0.75f, 0.78f, 0.82f), startingReserve = 36, ammoWeight = 0.3f,
        recoilPitch = 2.8f, recoilKick = 0.72f,
        rarity = WeaponRarity.RARE, category = WeaponCategory.PISTOL
    ),
    ASSAULT_RIFLE(
        nameAr = "بندقية M4", nameEn = "M4 Rifle",
        descAr = "بندقية هجومية متوازنة بدقة عالية ومناظير",
        descEn = "Accurate tactical rifle built for every zone",
        price = 1550, baseDamage = 31f, baseFireRate = 6.8f, baseMagSize = 30,
        baseReloadSec = 1.95f, upgradeBaseCost = 340, range = 72f, spread = 0.025f,
        colorRgb = floatArrayOf(0.22f, 0.25f, 0.27f), startingReserve = 120, ammoWeight = 0.14f,
        recoilPitch = 1.35f, recoilKick = 0.45f,
        rarity = WeaponRarity.RARE, category = WeaponCategory.ASSAULT_RIFLE
    ),
    TACTICAL_SHOTGUN(
        nameAr = "شوت جن تكتيكي", nameEn = "Tac Shotgun",
        descAr = "إطلاق شبه آلي سريع وانتشار مركّز قوي",
        descEn = "Semi-auto tactical shotgun with tighter spread",
        price = 1750, baseDamage = 25f, baseFireRate = 2.35f, baseMagSize = 8,
        baseReloadSec = 1.9f, upgradeBaseCost = 360, range = 34f, pellets = 6, spread = 0.10f,
        colorRgb = floatArrayOf(0.20f, 0.22f, 0.26f), startingReserve = 48, ammoWeight = 0.32f,
        recoilPitch = 2.9f, recoilKick = 0.80f,
        rarity = WeaponRarity.RARE, category = WeaponCategory.SHOTGUN
    ),
    MACHINE_GUN(
        nameAr = "رشاش ثقيل", nameEn = "Machine Gun",
        descAr = "إطلاق آلي سريع ومخزن واسع للسيطرة على الموجات",
        descEn = "Rapid full-auto suppression for large waves",
        price = 1850, baseDamage = 20f, baseFireRate = 8.5f, baseMagSize = 36,
        baseReloadSec = 2.3f, upgradeBaseCost = 390, range = 60f, spread = 0.045f,
        colorRgb = floatArrayOf(0.24f, 0.28f, 0.25f), startingReserve = 144, ammoWeight = 0.12f,
        recoilPitch = 1.15f, recoilKick = 0.42f,
        rarity = WeaponRarity.EPIC, category = WeaponCategory.HEAVY
    ),
    SNIPER(
        nameAr = "قناصة", nameEn = "Sniper",
        descAr = "بندقية دقيقة بعيدة المدى تخترق الأهداف المتتالية",
        descEn = "Long-range precision rifle that pierces targets",
        price = 2400, baseDamage = 135f, baseFireRate = 0.85f, baseMagSize = 5,
        baseReloadSec = 2.5f, upgradeBaseCost = 500, range = 110f, spread = 0.002f, piercing = true,
        colorRgb = floatArrayOf(0.18f, 0.32f, 0.24f), startingReserve = 25, ammoWeight = 0.45f,
        recoilPitch = 3.0f, recoilKick = 0.85f,
        rarity = WeaponRarity.EPIC, category = WeaponCategory.SNIPER
    ),
    PLASMA_RIFLE(
        nameAr = "بندقية بلازما", nameEn = "Plasma Rifle",
        descAr = "سلاح طاقة متطور يخترق الزومبي بأشعة زرقاء",
        descEn = "Advanced piercing plasma beam rifle",
        price = 3400, baseDamage = 64f, baseFireRate = 3.6f, baseMagSize = 18,
        baseReloadSec = 2.1f, upgradeBaseCost = 620, range = 88f, spread = 0.008f, piercing = true,
        colorRgb = floatArrayOf(0.12f, 0.78f, 0.98f), startingReserve = 72, ammoWeight = 0.22f,
        recoilPitch = 1.0f, recoilKick = 0.36f, isEnergy = true,
        rarity = WeaponRarity.LEGENDARY, category = WeaponCategory.SPECIAL
    ),
    BAZOOKA(
        nameAr = "بازوكا", nameEn = "Bazooka",
        descAr = "قاذف صواريخ متفجر يبيد المجموعات والزعماء",
        descEn = "Explosive rocket launcher for swarms and bosses",
        price = 4200, baseDamage = 230f, baseFireRate = 0.48f, baseMagSize = 1,
        baseReloadSec = 3.0f, upgradeBaseCost = 760, range = 80f, explosiveRadius = 7.5f,
        colorRgb = floatArrayOf(0.32f, 0.38f, 0.20f), startingReserve = 8, ammoWeight = 1.6f,
        recoilPitch = 4.2f, recoilKick = 1.0f,
        rarity = WeaponRarity.LEGENDARY, category = WeaponCategory.HEAVY
    ),
    // --- Additional Pistols (total 8) ---
    GLOCK_19(
        "غلوك 19", "Glock 19", "مسدس خفيف سريع الإطلاق ومثالي للبداية", "Light semi-auto pistol for fast follow-up shots",
        350, 22f, 4.4f, 15, 1.25f, 160, 48f, spread = 0.024f,
        colorRgb = floatArrayOf(0.18f, 0.20f, 0.22f), startingReserve = 90, ammoWeight = 0.12f,
        recoilPitch = 1.0f, recoilKick = 0.32f, rarity = WeaponRarity.COMMON, category = WeaponCategory.PISTOL
    ),
    BERETTA_M9(
        "بيريتا M9", "Beretta M9", "مسدس عسكري موثوق بمخزن متوازن", "Reliable military sidearm with steady handling",
        520, 28f, 3.8f, 15, 1.35f, 180, 54f, spread = 0.018f,
        colorRgb = floatArrayOf(0.28f, 0.30f, 0.34f), startingReserve = 90, ammoWeight = 0.13f,
        recoilPitch = 1.15f, recoilKick = 0.36f, rarity = WeaponRarity.COMMON, category = WeaponCategory.PISTOL
    ),
    USP_TACTICAL(
        "USP تكتيكي", "USP Tactical", "مسدس كاتم صوت بدقة عالية", "Suppressed tactical sidearm with crisp precision",
        880, 34f, 3.5f, 12, 1.3f, 220, 62f, spread = 0.012f,
        colorRgb = floatArrayOf(0.20f, 0.23f, 0.26f), startingReserve = 84, ammoWeight = 0.14f,
        recoilPitch = 1.05f, recoilKick = 0.34f, rarity = WeaponRarity.UNCOMMON, category = WeaponCategory.PISTOL
    ),
    P226_VIPER(
        "بايبر P226", "P226 Viper", "مسدس تكتيكي متقدم بارتداد منخفض جداً", "Custom recoil-tamed tactical pistol",
        1100, 38f, 4.1f, 14, 1.25f, 260, 60f, spread = 0.013f,
        colorRgb = floatArrayOf(0.22f, 0.34f, 0.30f), startingReserve = 84, ammoWeight = 0.14f,
        recoilPitch = 0.95f, recoilKick = 0.32f, rarity = WeaponRarity.RARE, category = WeaponCategory.PISTOL
    ),
    DESERT_EAGLE(
        "نسر الصحراء", "Desert Eagle", "مسدس ثقيل عيار 50 بضرر خارق", "Heavy .50 cal handcannon with punishing impact",
        1650, 92f, 1.8f, 7, 1.85f, 350, 66f, spread = 0.014f,
        colorRgb = floatArrayOf(0.76f, 0.72f, 0.56f), startingReserve = 42, ammoWeight = 0.30f,
        recoilPitch = 3.1f, recoilKick = 0.80f, rarity = WeaponRarity.EPIC, category = WeaponCategory.PISTOL
    ),
    DUAL_HAWK(
        "الصقر المزدوج", "Dual Hawk", "مسدسان مزدوجان لإطلاق متزامن سريع", "Twin sidearms firing paired high-speed rounds",
        1950, 29f, 5.2f, 24, 2.0f, 380, 50f, pellets = 2, spread = 0.042f,
        colorRgb = floatArrayOf(0.62f, 0.50f, 0.24f), startingReserve = 120, ammoWeight = 0.20f,
        recoilPitch = 1.4f, recoilKick = 0.44f, rarity = WeaponRarity.EPIC, category = WeaponCategory.PISTOL
    ),
    // --- Additional SMGs (total 8) ---
    UZI_PRO(
        "أوزي برو", "Uzi Pro", "رشاش مدمج فائق السرعة في الأزقة الضيقة", "Compact rapid-fire SMG for tight hallways",
        840, 16f, 11.8f, 30, 1.55f, 230, 38f, spread = 0.068f,
        colorRgb = floatArrayOf(0.22f, 0.22f, 0.24f), startingReserve = 150, ammoWeight = 0.09f,
        recoilPitch = 0.95f, recoilKick = 0.28f, rarity = WeaponRarity.UNCOMMON, category = WeaponCategory.SMG
    ),
    MP5_K(
        "إم بي 5", "MP5-K", "رشاش قوات خاصة دقيق ومستقر", "Iconic spec-ops SMG with balanced stability",
        920, 20f, 9.6f, 30, 1.6f, 240, 46f, spread = 0.040f,
        colorRgb = floatArrayOf(0.18f, 0.21f, 0.25f), startingReserve = 150, ammoWeight = 0.10f,
        recoilPitch = 0.85f, recoilKick = 0.28f, rarity = WeaponRarity.UNCOMMON, category = WeaponCategory.SMG
    ),
    UMP_45(
        "يو إم بي 45", "UMP-45", "عيار 45 ثقيل بضرر عالٍ للرشاش الخفيف", "Hard-hitting .45 ACP tactical submachine gun",
        1150, 25f, 7.6f, 25, 1.7f, 270, 50f, spread = 0.036f,
        colorRgb = floatArrayOf(0.26f, 0.25f, 0.22f), startingReserve = 125, ammoWeight = 0.12f,
        recoilPitch = 1.05f, recoilKick = 0.34f, rarity = WeaponRarity.RARE, category = WeaponCategory.SMG
    ),
    BIZON_PP(
        "بيزون PP-19", "PP-19 Bizon", "مخزن أسطواني ضخم يتسع لـ 64 طلقة", "Helical 64-round drum SMG built for hordes",
        1340, 19f, 9.2f, 64, 2.15f, 290, 44f, spread = 0.052f,
        colorRgb = floatArrayOf(0.25f, 0.24f, 0.20f), startingReserve = 192, ammoWeight = 0.10f,
        recoilPitch = 0.90f, recoilKick = 0.30f, rarity = WeaponRarity.RARE, category = WeaponCategory.SMG
    ),
    P90_CORPS(
        "بي 90", "P90 Corps", "رشاش بولبوب خارق بدرع خفيف ومخزن 50", "Bullpup PDW with 50-round top-mounted magazine",
        1480, 22f, 10.8f, 50, 1.95f, 320, 52f, spread = 0.038f,
        colorRgb = floatArrayOf(0.32f, 0.34f, 0.30f), startingReserve = 180, ammoWeight = 0.11f,
        recoilPitch = 0.78f, recoilKick = 0.26f, rarity = WeaponRarity.RARE, category = WeaponCategory.SMG
    ),
    SCORPION_EVO(
        "سكوربيون EVO", "Scorpion EVO", "إطلاق ناري كثيف وتحكم سلس للغاية", "Modern polymer SMG tuned for aggressive rushes",
        1620, 23f, 11.4f, 35, 1.55f, 340, 48f, spread = 0.044f,
        colorRgb = floatArrayOf(0.46f, 0.42f, 0.32f), startingReserve = 175, ammoWeight = 0.10f,
        recoilPitch = 0.88f, recoilKick = 0.30f, rarity = WeaponRarity.RARE, category = WeaponCategory.SMG
    ),
    VECTOR_45(
        "فيكتور 45", "Vector .45", "أسرع رشاش تكتيكي مع نظام تثبيت ارتداد", "Super-V recoil-mitigated shredder SMG",
        1820, 24f, 13.5f, 28, 1.5f, 380, 46f, spread = 0.042f,
        colorRgb = floatArrayOf(0.24f, 0.28f, 0.34f), startingReserve = 168, ammoWeight = 0.11f,
        recoilPitch = 0.65f, recoilKick = 0.24f, rarity = WeaponRarity.EPIC, category = WeaponCategory.SMG
    ),
    // --- Additional Assault Rifles (total 10) ---
    AK_47(
        "إيه كيه 47", "AK-47", "بندقية أسطورية بقوة اختراق عالية ومقبض خشبي", "Legendary heavy-punch rifle with wooden stock",
        1450, 39f, 5.8f, 30, 2.05f, 320, 70f, spread = 0.036f,
        colorRgb = floatArrayOf(0.48f, 0.28f, 0.14f), startingReserve = 120, ammoWeight = 0.16f,
        recoilPitch = 1.75f, recoilKick = 0.56f, rarity = WeaponRarity.UNCOMMON, category = WeaponCategory.ASSAULT_RIFLE
    ),
    FAMAS_G2(
        "فاماس G2", "FAMAS G2", "بندقية بولبوب فرنسية بمعدل إطلاق سريع", "High-ROF French bullpup assault rifle",
        1680, 30f, 8.6f, 25, 1.85f, 350, 68f, spread = 0.030f,
        colorRgb = floatArrayOf(0.22f, 0.24f, 0.26f), startingReserve = 125, ammoWeight = 0.14f,
        recoilPitch = 1.25f, recoilKick = 0.42f, rarity = WeaponRarity.RARE, category = WeaponCategory.ASSAULT_RIFLE
    ),
    AK_74M(
        "إيه كيه 74M", "AK-74M", "نسخة حديثة من AK بارتداد أقل ودقة أعلى", "Modernized polymer AK with smoother recoil",
        1780, 36f, 6.6f, 30, 1.9f, 360, 74f, spread = 0.028f,
        colorRgb = floatArrayOf(0.24f, 0.26f, 0.28f), startingReserve = 120, ammoWeight = 0.15f,
        recoilPitch = 1.40f, recoilKick = 0.48f, rarity = WeaponRarity.RARE, category = WeaponCategory.ASSAULT_RIFLE
    ),
    GALIL_ACE(
        "جاليل ACE", "Galil ACE", "بندقية متعددة الاستخدام بمخزن 35 طلقة", "Versatile steel-frame rifle with 35-round mag",
        1850, 34f, 6.9f, 35, 2.0f, 380, 72f, spread = 0.028f,
        colorRgb = floatArrayOf(0.28f, 0.26f, 0.22f), startingReserve = 140, ammoWeight = 0.15f,
        recoilPitch = 1.38f, recoilKick = 0.46f, rarity = WeaponRarity.RARE, category = WeaponCategory.ASSAULT_RIFLE
    ),
    AUG_A3(
        "أوغ A3", "AUG A3", "بندقية بولبوب بمنظار مدمج ودقة عالية", "Scoped bullpup carbine engineered for precision",
        1920, 35f, 6.4f, 30, 1.95f, 390, 82f, spread = 0.018f,
        colorRgb = floatArrayOf(0.24f, 0.34f, 0.24f), startingReserve = 120, ammoWeight = 0.15f,
        recoilPitch = 1.20f, recoilKick = 0.42f, rarity = WeaponRarity.RARE, category = WeaponCategory.ASSAULT_RIFLE
    ),
    G36_COMBAT(
        "جي 36", "G36 Combat", "بندقية ألمانية بمقبض حمل ومنظار نهاري", "Composite combat rifle with elevated optic rail",
        2050, 37f, 6.8f, 30, 1.85f, 410, 76f, spread = 0.022f,
        colorRgb = floatArrayOf(0.20f, 0.22f, 0.25f), startingReserve = 120, ammoWeight = 0.15f,
        recoilPitch = 1.28f, recoilKick = 0.44f, rarity = WeaponRarity.EPIC, category = WeaponCategory.ASSAULT_RIFLE
    ),
    HK_416(
        "إتش كيه 416", "HK416", "بندقية نخبة دقيقة وسريعة التلقيم", "Elite piston-driven carbine with razor accuracy",
        2100, 38f, 7.2f, 30, 1.75f, 430, 78f, spread = 0.019f,
        colorRgb = floatArrayOf(0.32f, 0.30f, 0.26f), startingReserve = 120, ammoWeight = 0.14f,
        recoilPitch = 1.18f, recoilKick = 0.40f, rarity = WeaponRarity.EPIC, category = WeaponCategory.ASSAULT_RIFLE
    ),
    SCAR_H(
        "سكار H", "SCAR-H", "بندقية قتالية ثقيلة برصاص مدمر للزعماء", "Heavy 7.62 battle rifle built to shred brutes",
        2250, 46f, 5.4f, 25, 2.0f, 450, 82f, spread = 0.021f,
        colorRgb = floatArrayOf(0.64f, 0.56f, 0.38f), startingReserve = 100, ammoWeight = 0.18f,
        recoilPitch = 1.65f, recoilKick = 0.54f, rarity = WeaponRarity.EPIC, category = WeaponCategory.ASSAULT_RIFLE
    ),
    GROZA_X(
        "غروزا X", "Groza X", "بندقية هجومية أسطورية كاتمة وخارقة", "Suppressed bullpup powerhouse with elite DPS",
        2850, 52f, 7.6f, 32, 1.85f, 520, 80f, spread = 0.020f, piercing = true,
        colorRgb = floatArrayOf(0.30f, 0.22f, 0.20f), startingReserve = 128, ammoWeight = 0.16f,
        recoilPitch = 1.32f, recoilKick = 0.46f, rarity = WeaponRarity.LEGENDARY, category = WeaponCategory.ASSAULT_RIFLE
    ),
    // --- Additional Sniper Rifles (total 6) ---
    KAR98K(
        "كار 98", "Kar98k", "قناصة خشبية كلاسيكية بطلقة حاسمة", "Classic bolt-action marksman rifle",
        1850, 118f, 0.92f, 5, 2.25f, 380, 102f, spread = 0.004f, piercing = true,
        colorRgb = floatArrayOf(0.48f, 0.30f, 0.16f), startingReserve = 30, ammoWeight = 0.40f,
        recoilPitch = 2.8f, recoilKick = 0.80f, rarity = WeaponRarity.RARE, category = WeaponCategory.SNIPER
    ),
    DRAGUNOV_SVD(
        "دراغونوف SVD", "Dragunov SVD", "قناصة نصف آلية سريعة للاشتباك المتوسط والبعيد", "Fast semi-auto marksman sniper rifle",
        2200, 96f, 1.95f, 10, 2.1f, 440, 104f, spread = 0.006f, piercing = true,
        colorRgb = floatArrayOf(0.38f, 0.26f, 0.16f), startingReserve = 40, ammoWeight = 0.34f,
        recoilPitch = 2.2f, recoilKick = 0.68f, rarity = WeaponRarity.RARE, category = WeaponCategory.SNIPER
    ),
    VSS_VINTOREZ(
        "قناصة صامتة VSS", "VSS Vintorez", "قناصة كاتمة صوت سريعة ودقيقة", "Integrally suppressed rapid marksman rifle",
        2650, 82f, 3.2f, 12, 1.85f, 490, 94f, spread = 0.005f, piercing = true,
        colorRgb = floatArrayOf(0.28f, 0.26f, 0.22f), startingReserve = 48, ammoWeight = 0.28f,
        recoilPitch = 1.6f, recoilKick = 0.50f, rarity = WeaponRarity.EPIC, category = WeaponCategory.SNIPER
    ),
    AWM_ARCTIC(
        "قناصة AWM", "AWM Arctic", "قناصة النخبة الخارقة للمدرعات والزعماء", "High-caliber bolt-action titan stopper",
        3600, 185f, 0.72f, 5, 2.65f, 600, 125f, spread = 0.001f, piercing = true,
        colorRgb = floatArrayOf(0.34f, 0.42f, 0.34f), startingReserve = 25, ammoWeight = 0.50f,
        recoilPitch = 3.6f, recoilKick = 0.94f, rarity = WeaponRarity.LEGENDARY, category = WeaponCategory.SNIPER
    ),
    BARRETT_M82(
        "باريت M82", "Barrett M82", "بندقية مضادة للدروع بإطلاق نصف آلي", ".50 BMG semi-auto anti-materiel sniper",
        4400, 220f, 0.95f, 8, 2.95f, 700, 130f, spread = 0.002f, piercing = true,
        colorRgb = floatArrayOf(0.24f, 0.26f, 0.28f), startingReserve = 24, ammoWeight = 0.65f,
        recoilPitch = 4.0f, recoilKick = 1.0f, rarity = WeaponRarity.LEGENDARY, category = WeaponCategory.SNIPER
    ),
    // --- Additional Shotguns (total 6) ---
    DOUBLE_BARREL(
        "شوت جن مزدوج", "Double Barrel", "ماسورتان تطلقان جحيماً فورياً من طلقتين", "Twin-barrel break-action horde clearer",
        1250, 30f, 2.1f, 2, 1.85f, 280, 26f, pellets = 7, spread = 0.16f,
        colorRgb = floatArrayOf(0.42f, 0.26f, 0.14f), startingReserve = 30, ammoWeight = 0.36f,
        recoilPitch = 3.8f, recoilKick = 0.98f, rarity = WeaponRarity.UNCOMMON, category = WeaponCategory.SHOTGUN
    ),
    BENELLI_M4(
        "بينيلي M4", "Benelli M4", "شوت جن عسكري نصف آلي دقيق وسريع", "Military semi-auto combat shotgun",
        1980, 27f, 2.5f, 8, 1.95f, 390, 34f, pellets = 6, spread = 0.095f,
        colorRgb = floatArrayOf(0.22f, 0.24f, 0.27f), startingReserve = 48, ammoWeight = 0.32f,
        recoilPitch = 2.7f, recoilKick = 0.78f, rarity = WeaponRarity.EPIC, category = WeaponCategory.SHOTGUN
    ),
    SPAS_12(
        "سباس 12", "SPAS-12", "شوت جن ثقيل بدرع حرارة وأداء مدمر", "Heavy tactical shotgun with heat shroud",
        2150, 30f, 2.15f, 8, 2.1f, 420, 32f, pellets = 7, spread = 0.115f,
        colorRgb = floatArrayOf(0.20f, 0.22f, 0.24f), startingReserve = 48, ammoWeight = 0.34f,
        recoilPitch = 3.2f, recoilKick = 0.86f, rarity = WeaponRarity.EPIC, category = WeaponCategory.SHOTGUN
    ),
    AA_12(
        "إيه إيه 12", "AA-12 Auto", "شوت جن آلي كامل بمخزن أسطواني 20 طلقة", "Full-auto drum-fed combat shotgun",
        2950, 22f, 4.6f, 20, 2.4f, 520, 32f, pellets = 5, spread = 0.125f,
        colorRgb = floatArrayOf(0.26f, 0.28f, 0.30f), startingReserve = 80, ammoWeight = 0.28f,
        recoilPitch = 2.1f, recoilKick = 0.64f, rarity = WeaponRarity.LEGENDARY, category = WeaponCategory.SHOTGUN
    ),
    // --- Additional Heavy Weapons (total 6) ---
    PKM_HEAVY(
        "بي كيه إم", "PKM Heavy", "رشاش دعم ثقيل بقوة نيران مستمرة", "Sustained-fire heavy support machine gun",
        2900, 32f, 8.2f, 65, 2.75f, 510, 68f, spread = 0.048f,
        colorRgb = floatArrayOf(0.32f, 0.26f, 0.18f), startingReserve = 195, ammoWeight = 0.16f,
        recoilPitch = 1.45f, recoilKick = 0.52f, rarity = WeaponRarity.EPIC, category = WeaponCategory.HEAVY
    ),
    M249_SAW(
        "إم 249", "M249 SAW", "رشاش فرقة بحزام ذخيرة 80 طلقة", "Squad automatic belt-fed 80-round LMG",
        3100, 29f, 9.8f, 80, 2.85f, 540, 66f, spread = 0.052f,
        colorRgb = floatArrayOf(0.24f, 0.28f, 0.24f), startingReserve = 240, ammoWeight = 0.15f,
        recoilPitch = 1.35f, recoilKick = 0.48f, rarity = WeaponRarity.EPIC, category = WeaponCategory.HEAVY
    ),
    GRENADE_LAUNCHER(
        "قاذف قنابل MGL", "MGL-6 Launcher", "قاذف أسطواني بـ 6 قنابل متفجرة متتالية", "6-chamber rotating explosive grenade launcher",
        3850, 165f, 1.35f, 6, 3.1f, 660, 65f, explosiveRadius = 6.2f,
        colorRgb = floatArrayOf(0.28f, 0.30f, 0.26f), startingReserve = 18, ammoWeight = 0.90f,
        recoilPitch = 3.5f, recoilKick = 0.92f, rarity = WeaponRarity.LEGENDARY, category = WeaponCategory.HEAVY
    ),
    MINIGUN_X(
        "ميني جن X", "Minigun X", "مدفع دوّار متعدد المواسير يبيد الموجات", "Rotary multi-barrel storm shredder",
        5200, 26f, 15.5f, 120, 3.4f, 820, 64f, spread = 0.068f,
        colorRgb = floatArrayOf(0.20f, 0.22f, 0.26f), startingReserve = 360, ammoWeight = 0.12f,
        recoilPitch = 1.15f, recoilKick = 0.44f, rarity = WeaponRarity.LEGENDARY, category = WeaponCategory.HEAVY
    ),
    // --- Additional Special Weapons (total 6) ---
    CROSSBOW_TACTICAL(
        "قوس تكتيكي", "Tac Crossbow", "سهام صامتة خارقة للأعداء المتتاليين", "Silent compound crossbow with piercing bolts",
        2100, 112f, 1.25f, 4, 1.9f, 400, 74f, spread = 0.005f, piercing = true,
        colorRgb = floatArrayOf(0.24f, 0.32f, 0.22f), startingReserve = 32, ammoWeight = 0.28f,
        recoilPitch = 1.0f, recoilKick = 0.30f, rarity = WeaponRarity.RARE, category = WeaponCategory.SPECIAL
    ),
    CRYO_BLASTER(
        "مدفع جليدي", "Cryo Blaster", "أشعة طاقة جليدية تخترق الصفوف بدقة", "Piercing cryo-plasma energy lance",
        3650, 72f, 3.2f, 16, 2.05f, 640, 82f, spread = 0.010f, piercing = true,
        colorRgb = floatArrayOf(0.32f, 0.84f, 1.0f), startingReserve = 64, ammoWeight = 0.22f,
        recoilPitch = 0.9f, recoilKick = 0.32f, isEnergy = true, rarity = WeaponRarity.EPIC, category = WeaponCategory.SPECIAL
    ),
    FLAME_PULSE(
        "نابض حراري", "Thermal Cannon", "طلقات حرارية متفجرة لحرق المجموعات", "Incendiary thermal launcher with area blast",
        3900, 128f, 1.85f, 8, 2.4f, 670, 48f, explosiveRadius = 4.2f,
        colorRgb = floatArrayOf(0.95f, 0.44f, 0.14f), startingReserve = 32, ammoWeight = 0.45f,
        recoilPitch = 2.2f, recoilKick = 0.68f, isEnergy = true, rarity = WeaponRarity.EPIC, category = WeaponCategory.SPECIAL
    ),
    TESLA_CARBINE(
        "تيسلا كارباين", "Tesla Carbine", "بندقية برق سريعة تخترق الدروع", "Rapid electromagnetic arc rifle",
        4100, 58f, 5.4f, 24, 2.0f, 700, 76f, spread = 0.014f, piercing = true,
        colorRgb = floatArrayOf(0.38f, 0.56f, 0.98f), startingReserve = 96, ammoWeight = 0.20f,
        recoilPitch = 0.85f, recoilKick = 0.30f, isEnergy = true, rarity = WeaponRarity.LEGENDARY, category = WeaponCategory.SPECIAL
    ),
    RAILGUN_MK2(
        "ريل جن MK2", "Railgun MK2", "مدفع كهرومغناطيسي خارق للزعماء والأرتال", "Hyper-velocity electromagnetic rail cannon",
        5600, 260f, 0.85f, 4, 2.8f, 900, 135f, spread = 0.001f, piercing = true,
        colorRgb = floatArrayOf(0.18f, 0.92f, 0.84f), startingReserve = 24, ammoWeight = 0.55f,
        recoilPitch = 3.2f, recoilKick = 0.92f, isEnergy = true, rarity = WeaponRarity.LEGENDARY, category = WeaponCategory.SPECIAL
    );

    fun title(lang: AppLanguage): String = if (lang == AppLanguage.AR) nameAr else nameEn
    fun description(lang: AppLanguage): String = if (lang == AppLanguage.AR) descAr else descEn

    fun effectiveDamage(level: Int): Float = baseDamage * (1f + (level - 1) * 0.22f)
    fun effectiveFireRate(level: Int): Float = baseFireRate * (1f + (level - 1) * 0.12f)
    fun effectiveMagSize(level: Int): Int = baseMagSize + ((level - 1) * maxOf(1, (baseMagSize * 0.22f).toInt()))
    fun effectiveReloadSec(level: Int): Float = (baseReloadSec * (1f - (level - 1) * 0.08f)).coerceAtLeast(0.55f)

    fun upgradeCost(currentLevel: Int): Int {
        return (upgradeBaseCost * Math.pow(1.48, (currentLevel - 1).coerceAtLeast(0).toDouble())).toInt()
    }
}

@Keep
enum class UpgradeStat(val nameAr: String, val nameEn: String) {
    DAMAGE("القوة", "Power"),
    FIRE_RATE("سرعة الإطلاق", "Fire Rate"),
    MAG_SIZE("سعة المخزن", "Magazine"),
    RELOAD_SPEED("سرعة التلقيم", "Reload");

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.AR) nameAr else nameEn

    companion object {
        const val MAX_LEVEL = 8
    }
}

@Keep
enum class BackpackTier(
    val tier: Int,
    val nameAr: String,
    val nameEn: String,
    val capacity: Int,
    val price: Int,
    val unlockStage: Int,
    val maxWeightKg: Float,
    val nameFr: String,
    val packR: Float,
    val packG: Float,
    val packB: Float,
    val accentR: Float,
    val accentG: Float,
    val accentB: Float
) {
    STARTER(
        1, "حقيبة البداية الخفيفة", "Starter Scout Pack", 60, 0, 1, 50f, "Sac de base",
        0.42f, 0.36f, 0.28f, 0.72f, 0.62f, 0.44f
    ),
    TACTICAL(
        2, "حقيبة تكتيكية متوسطة", "Tactical Field Pack", 120, 750, 3, 85f, "Sac tactique",
        0.24f, 0.32f, 0.26f, 0.22f, 0.86f, 0.58f
    ),
    MILITARY(
        3, "حقيبة عسكرية ثقيلة", "Military Rucksack", 200, 1800, 6, 130f, "Sac militaire",
        0.20f, 0.26f, 0.34f, 0.96f, 0.72f, 0.22f
    ),
    VAULT(
        4, "حقيبة المستكشف المدرعة", "Expedition Vault Pack", 300, 3600, 10, 190f, "Coffre d'expédition",
        0.18f, 0.22f, 0.28f, 0.24f, 0.92f, 0.98f
    ),
    ADVANCED(
        5, "حقيبة النجاة المتقدمة", "Advanced Ops Pack", 450, 6200, 15, 270f, "Sac avancé",
        0.16f, 0.20f, 0.32f, 0.68f, 0.48f, 0.98f
    ),
    ELITE(
        6, "حقيبة النخبة الأسطورية", "Elite Vanguard Pack", 600, 9500, 20, 380f, "Sac d'élite",
        0.14f, 0.16f, 0.22f, 1.0f, 0.82f, 0.28f
    );

    fun title(lang: AppLanguage): String = when (lang) {
        AppLanguage.AR -> nameAr
        AppLanguage.FR -> nameFr
        AppLanguage.EN -> nameEn
    }

    companion object {
        fun fromTier(tier: Int): BackpackTier = entries.firstOrNull { it.tier == tier } ?: STARTER
    }
}

@Keep
enum class ZombieType(val nameAr: String, val nameEn: String) {
    NORMAL("زومبي عادي", "Walker"),
    FAST("زومبي سريع", "Runner"),
    STRONG("زومبي قوي", "Brute"),
    ARMORED("زومبي مدرع", "Armored"),
    MUTANT("زومبي متحول", "Mutant"),
    RANGED("زومبي قاذف", "Spitter"),
    BIOME("زومبي المنطقة", "Biome Infected"),
    HAZARD("زومبي كيميائي", "Hazard"),
    EXPLOSIVE("زومبي متفجر", "Boomer"),
    GIANT("زومبي عملاق", "Titan"),
    BOSS("زعيم", "Boss"),
    HAZMAT_RUNNER("عدّاء كيميائي", "Hazmat Runner"),
    COLOSSUS_BOSS("عملاق الجحيم", "Colossus Boss");

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.AR) nameAr else nameEn
}

@Keep
enum class BossArchetype(
    val nameAr: String,
    val nameEn: String,
    val primaryColor: FloatArray,
    val glowColor: FloatArray,
    val specialAr: String,
    val specialEn: String,
    val scale: Float
) {
    IRON_WARDEN("حارس الحديد", "Iron Warden", floatArrayOf(0.32f, 0.36f, 0.40f), floatArrayOf(0.95f, 0.55f, 0.12f), "موجة صدمية مدرعة", "Armored Shockwave", 2.1f),
    PLAGUE_DOCTOR("طبيب الوباء", "Plague Herald", floatArrayOf(0.36f, 0.22f, 0.26f), floatArrayOf(0.96f, 0.28f, 0.32f), "استدعاء زومبي", "Minion Summon", 2.15f),
    FOREST_ALPHA("ألفا الغابة", "Forest Alpha", floatArrayOf(0.16f, 0.34f, 0.22f), floatArrayOf(0.20f, 0.90f, 0.48f), "قفزة سريعة سامة", "Toxic Leap", 2.0f),
    RUST_JUGGERNAUT("عملاق الصدأ", "Rust Juggernaut", floatArrayOf(0.46f, 0.28f, 0.18f), floatArrayOf(1.0f, 0.46f, 0.14f), "مطرقة صناعية ثقيلة", "Forge Slam", 2.3f),
    SIEGE_TYRANT("طاغية القاعدة", "Siege Tyrant", floatArrayOf(0.42f, 0.36f, 0.24f), floatArrayOf(0.96f, 0.78f, 0.18f), "اندفاع ثقيل", "Heavy Charge", 2.35f),
    BIO_COLOSSUS("عملاق المختبر", "Bio Colossus", floatArrayOf(0.18f, 0.36f, 0.44f), floatArrayOf(0.15f, 0.88f, 0.96f), "انبعاث طاقة حيوية", "Bio Pulse", 2.25f),
    STORM_REAVER("كاسر العاصفة", "Storm Reaver", floatArrayOf(0.26f, 0.30f, 0.42f), floatArrayOf(0.42f, 0.86f, 1.0f), "عاصفة حمضية", "Acid Tempest", 2.4f),
    APEX_OVERLORD("سيد المنطقة المحظورة", "Apex Overlord", floatArrayOf(0.30f, 0.14f, 0.18f), floatArrayOf(0.98f, 0.20f, 0.30f), "زئير نووي وموجات", "Nova Roar", 2.55f);

    fun title(lang: AppLanguage): String = if (lang == AppLanguage.AR) nameAr else nameEn
    fun specialLabel(lang: AppLanguage): String = if (lang == AppLanguage.AR) specialAr else specialEn

    companion object {
        fun forBossStage(stage: Int): BossArchetype {
            val idx = ((stage / 5) - 1).coerceAtLeast(0) % entries.size
            return entries[idx]
        }
    }
}

@Keep
enum class TreasureId(val nameAr: String, val nameEn: String, val sellPrice: Int) {
    GOLD_WATCH("ساعة ذهبية", "Gold Watch", 180),
    LAB_DRIVE("ذاكرة أبحاث سرية", "Research Drive", 320),
    ARMY_MEDAL("وسام عسكري قديم", "Military Medal", 260),
    EMERALD_RELIC("تحفة زمردية", "Emerald Relic", 540),
    CROWN_SHARD("قطعة تاج أثرية", "Crown Shard", 820);

    fun title(lang: AppLanguage): String = if (lang == AppLanguage.AR) nameAr else nameEn
}

@Keep
enum class CraftRecipeId(
    val nameAr: String,
    val nameEn: String,
    val scrapCost: Int,
    val gunpowderCost: Int,
    val herbCost: Int,
    val electronicsCost: Int,
    val rewardDescAr: String,
    val rewardDescEn: String
) {
    CRAFT_AMMO("صناعة ذخيرة", "Craft Ammo", 3, 2, 0, 0, "+18 طلقة للسلاح المجهز", "+18 equipped ammo"),
    CRAFT_GRENADE("صناعة قنبلة", "Craft Grenade", 2, 3, 0, 1, "+1 قنبلة يدوية", "+1 grenade"),
    CRAFT_MEDKIT("صناعة علاج", "Craft Medkit", 1, 0, 3, 0, "+1 حقيبة علاج", "+1 medkit");

    fun title(lang: AppLanguage): String = if (lang == AppLanguage.AR) nameAr else nameEn
    fun reward(lang: AppLanguage): String = if (lang == AppLanguage.AR) rewardDescAr else rewardDescEn
}

@Keep
data class AchievementDef(
    val id: String,
    val titleAr: String,
    val titleEn: String,
    val descAr: String,
    val descEn: String,
    val rewardCash: Int,
    val rewardGems: Int
) {
    fun title(lang: AppLanguage): String = if (lang == AppLanguage.AR) titleAr else titleEn
    fun desc(lang: AppLanguage): String = if (lang == AppLanguage.AR) descAr else descEn
}

object GameCatalog {
    val achievements = listOf(
        AchievementDef("first_blood", "أول نجاة", "First Survivor", "اقضِ على أول 10 زومبي", "Defeat your first 10 zombies", 250, 2),
        AchievementDef("slayer_50", "صائد الموتى", "Undead Hunter", "اقضِ على 50 زومبي", "Defeat 50 zombies", 600, 5),
        AchievementDef("boss_1", "قاهر الزعيم", "Boss Slayer", "اهزم أول زعيم في المرحلة 5", "Defeat the Stage 5 Boss", 1200, 10),
        AchievementDef("arsenal_3", "ترسانة قوية", "Armed & Ready", "امتلك 3 أسلحة أو أكثر", "Own 3 or more weapons", 500, 4),
        AchievementDef("backpack_2", "مستعد للرحلة", "Pack Mule", "قم بترقية الحقيبة إلى المستوى 2", "Upgrade backpack to Tier 2", 350, 3),
        AchievementDef("pvp_win", "بطل المواجهة", "Arena Victor", "اربح مباراة PvP أونلاين", "Win an online PvP match", 900, 8)
    )

    val specialOfferWeapon = WeaponId.SHOTGUN
    const val SPECIAL_OFFER_DISCOUNT_PRICE = 650
    const val GEM_SELL_PRICE = 90
    const val MEDKIT_PRICE = 140
    const val GRENADE_PRICE = 110
    const val AMMO_BUNDLE_PRICE = 95
}
