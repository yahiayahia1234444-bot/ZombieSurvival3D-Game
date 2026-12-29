package com.example.game.model

import androidx.annotation.Keep

@Keep
enum class WeaponRarity(val nameAr: String, val nameEn: String, val colorHex: Long) {
    COMMON("عادي", "Common", 0xFFB0BEC5),
    UNCOMMON("غير شائع", "Uncommon", 0xFF66BB6A),
    RARE("نادر", "Rare", 0xFF42A5F5),
    EPIC("ملحمي", "Epic", 0xFFAB47BC),
    LEGENDARY("أسطوري", "Legendary", 0xFFFFA726);

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.AR) nameAr else nameEn
}

@Keep
enum class WeaponCategory(val nameAr: String, val nameEn: String) {
    PISTOL("مسدس", "Pistol"),
    SMG("رشاش خفيف", "SMG"),
    SHOTGUN("شوت جن", "Shotgun"),
    ASSAULT_RIFLE("بندقية هجومية", "Assault Rifle"),
    MACHINE_GUN("رشاش ثقيل", "Machine Gun"),
    SNIPER("قناصة", "Sniper"),
    HEAVY("سلاح ثقيل", "Heavy"),
    SPECIAL("سلاح خاص", "Special");

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.AR) nameAr else nameEn
}

@Keep
enum class StageObjectiveType(val nameAr: String, val nameEn: String) {
    ELIMINATE("القضاء على الزومبي", "Eliminate Zombies"),
    SCAVENGE("جمع الموارد", "Scavenge Supplies"),
    DEFEND("الدفاع عن الموقع", "Defend Position"),
    RESCUE("إنقاذ ناجٍ", "Rescue Survivor"),
    ACTIVATE("تفعيل الأجهزة", "Activate Terminals"),
    ESCAPE("الهروب", "Escape Zone"),
    PROTECT("حماية الهدف", "Protect Asset"),
    REACH("الوصول لنقطة الإخلاء", "Reach Extraction"),
    BOSS_FIGHT("مواجهة زعيم", "Boss Encounter");

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.AR) nameAr else nameEn
}

@Keep
enum class ChapterId(
    val number: Int,
    val startStage: Int,
    val endStage: Int,
    val titleAr: String,
    val titleEn: String,
    val storyAr: String,
    val storyEn: String,
    val boss: BossArchetype,
    val primaryZones: List<ZoneId>
) {
    CH1_OUTBREAK(
        number = 1, startStage = 1, endStage = 50,
        titleAr = "بداية العدوى", titleEn = "The Outbreak",
        storyAr = "انهيار أحياء المدينة الأولى ومحاولة النجاة من الموجة المفاجئة.",
        storyEn = "First urban districts collapse as survivors fight through the initial outbreak.",
        boss = BossArchetype.IRON_WARDEN,
        primaryZones = listOf(ZoneId.ABANDONED_CITY, ZoneId.SUBURBAN_RUINS, ZoneId.ABANDONED_HOSPITAL, ZoneId.DOWNTOWN_HIGHWAY)
    ),
    CH2_FALLEN_CITIES(
        number = 2, startStage = 51, endStage = 100,
        titleAr = "المدن المنهارة", titleEn = "Fallen Cities",
        storyAr = "استكشاف المراكز التجارية والموانئ والطرق السريعة المقطوعة.",
        storyEn = "Explore ruined malls, flooded coasts, and stalled highway convoys.",
        boss = BossArchetype.PLAGUE_DOCTOR,
        primaryZones = listOf(ZoneId.ABANDONED_MALL, ZoneId.COASTAL_DOCKS, ZoneId.SUNSET_BEACH, ZoneId.LIGHTHOUSE_COVE)
    ),
    CH3_FORESTS_VILLAGES(
        number = 3, startStage = 101, endStage = 150,
        titleAr = "الغابات والقرى", titleEn = "Forests & Villages",
        storyAr = "تتبع إشارات الاستغاثة عبر القرى المصابة والغابات والمستنقعات.",
        storyEn = "Follow distress beacons through infected hamlets, pines, and swamps.",
        boss = BossArchetype.FOREST_ALPHA,
        primaryZones = listOf(ZoneId.DARK_FOREST, ZoneId.INFECTED_VILLAGE, ZoneId.HARBOR_VILLAGE, ZoneId.FARMSTEAD_VALLEY, ZoneId.SWAMP_WOODLANDS)
    ),
    CH4_INDUSTRIAL(
        number = 4, startStage = 151, endStage = 200,
        titleAr = "المناطق الصناعية", titleEn = "Industrial Zones",
        storyAr = "تأمين محطات الطاقة ومستودعات القطارات والمصانع المهجورة.",
        storyEn = "Secure power plants, rail depots, and smoke-filled factory yards.",
        boss = BossArchetype.RUST_JUGGERNAUT,
        primaryZones = listOf(ZoneId.INDUSTRIAL_ZONE, ZoneId.RAIL_DEPOT, ZoneId.POWER_PLANT, ZoneId.REDWOOD_CANYON)
    ),
    CH5_MILITARY(
        number = 5, startStage = 201, endStage = 250,
        titleAr = "المناطق العسكرية", titleEn = "Military Sectors",
        storyAr = "اختراق القواعد المحصنة والمدارج والصحارى لاستعادة الإمدادات.",
        storyEn = "Breach fortified bases, airfields, and desert convoys for heavy gear.",
        boss = BossArchetype.SIEGE_TYRANT,
        primaryZones = listOf(ZoneId.MILITARY_BASE, ZoneId.AIRFIELD_DELTA, ZoneId.SCORCHED_DESERT, ZoneId.OASIS_OUTPOST, ZoneId.CANYON_HIGHWAY)
    ),
    CH6_LABS(
        number = 6, startStage = 251, endStage = 300,
        titleAr = "المختبرات", titleEn = "Secret Laboratories",
        storyAr = "كشف مصدر الفيروس داخل المخابئ الجليدية والمنشآت السرية.",
        storyEn = "Uncover the pathogen source inside glacier bunkers and underground labs.",
        boss = BossArchetype.BIO_COLOSSUS,
        primaryZones = listOf(ZoneId.SECRET_LAB, ZoneId.GLACIER_BUNKER, ZoneId.FROZEN_LAKE, ZoneId.SNOW_MOUNTAINS)
    ),
    CH7_EXTREME_HAZARD(
        number = 7, startStage = 301, endStage = 350,
        titleAr = "مناطق شديدة الخطورة", titleEn = "Extreme Hazard Zones",
        storyAr = "اجتياز الممرات الجبلية الموبوءة والوديان شديدة التلوث.",
        storyEn = "Push through toxic gorges and high-altitude quarantine passes.",
        boss = BossArchetype.STORM_REAVER,
        primaryZones = listOf(ZoneId.ROCKY_GORGE, ZoneId.HIGHLAND_PASS, ZoneId.MOUNTAIN_HAMLET, ZoneId.RESTRICTED_AREA)
    ),
    CH8_THE_END(
        number = 8, startStage = 351, endStage = 400,
        titleAr = "النهاية", titleEn = "The Final Stand",
        storyAr = "المواجهة الحاسمة في قلب المنطقة المحظورة لإيقاف الانتشار.",
        storyEn = "The decisive assault into the heart of the restricted zone.",
        boss = BossArchetype.APEX_OVERLORD,
        primaryZones = listOf(ZoneId.RESTRICTED_AREA, ZoneId.POWER_PLANT, ZoneId.SECRET_LAB, ZoneId.AIRFIELD_DELTA)
    );

    fun title(lang: AppLanguage): String = if (lang == AppLanguage.AR) titleAr else titleEn
    fun story(lang: AppLanguage): String = if (lang == AppLanguage.AR) storyAr else storyEn

    companion object {
        fun forStage(stage: Int): ChapterId {
            val s = stage.coerceIn(1, CampaignCatalog.TOTAL_STAGES)
            return entries.first { s in it.startStage..it.endStage }
        }
    }
}

@Keep
data class StageDefinition(
    val stageNumber: Int,
    val chapter: ChapterId,
    val zone: ZoneId,
    val objectiveType: StageObjectiveType,
    val targetCount: Int,
    val titleAr: String,
    val titleEn: String,
    val objectiveDescAr: String,
    val objectiveDescEn: String,
    val isMidBoss: Boolean,
    val isChapterBoss: Boolean,
    val bossArchetype: BossArchetype?,
    val rewardCash: Int,
    val rewardGems: Int,
    val rewardScrap: Int,
    val rewardGunpowder: Int,
    val recommendedLevel: Int
) {
    val isBossStage: Boolean get() = isMidBoss || isChapterBoss
    fun title(lang: AppLanguage): String = if (lang == AppLanguage.AR) titleAr else titleEn
    fun objectiveDesc(lang: AppLanguage): String = if (lang == AppLanguage.AR) objectiveDescAr else objectiveDescEn
}

object CampaignCatalog {
    const val TOTAL_STAGES = 400
    const val STAGES_PER_CHAPTER = 50

    private val objectiveRotation = listOf(
        StageObjectiveType.ELIMINATE,
        StageObjectiveType.SCAVENGE,
        StageObjectiveType.DEFEND,
        StageObjectiveType.RESCUE,
        StageObjectiveType.ACTIVATE,
        StageObjectiveType.PROTECT,
        StageObjectiveType.REACH,
        StageObjectiveType.ESCAPE
    )

    val allStages: List<StageDefinition> by lazy {
        (1..TOTAL_STAGES).map { buildStage(it) }
    }

    fun stage(stageNumber: Int): StageDefinition =
        allStages[(stageNumber - 1).coerceIn(0, TOTAL_STAGES - 1)]

    fun stagesInChapter(chapter: ChapterId): List<StageDefinition> =
        allStages.subList(chapter.startStage - 1, chapter.endStage)

    private fun buildStage(stage: Int): StageDefinition {
        val chapter = ChapterId.forStage(stage)
        val localIdx = stage - chapter.startStage // 0..49
        val zone = chapter.primaryZones[localIdx % chapter.primaryZones.size]
        val isChapterBoss = stage == chapter.endStage
        val isMidBoss = !isChapterBoss && stage % 5 == 0
        val boss = when {
            isChapterBoss -> chapter.boss
            isMidBoss -> BossArchetype.forBossStage(stage)
            else -> null
        }
        val objType = when {
            boss != null -> StageObjectiveType.BOSS_FIGHT
            else -> objectiveRotation[(localIdx + chapter.number) % objectiveRotation.size]
        }
        val baseTargets = when (objType) {
            StageObjectiveType.ELIMINATE -> 10 + (stage / 8)
            StageObjectiveType.SCAVENGE -> 3 + (localIdx % 4)
            StageObjectiveType.DEFEND -> 45 + (localIdx % 3) * 15 // seconds
            StageObjectiveType.RESCUE -> 1 + (localIdx % 2)
            StageObjectiveType.ACTIVATE -> 2 + (localIdx % 3)
            StageObjectiveType.PROTECT -> 60 + (localIdx % 2) * 15
            StageObjectiveType.REACH -> 1
            StageObjectiveType.ESCAPE -> 1
            StageObjectiveType.BOSS_FIGHT -> 1
        }
        val objDescAr = when (objType) {
            StageObjectiveType.ELIMINATE -> "اقضِ على $baseTargets من الزومبي في ${zone.nameAr}"
            StageObjectiveType.SCAVENGE -> "اجمع $baseTargets صناديق موارد من المنطقة"
            StageObjectiveType.DEFEND -> "دافع عن الموقع لمدة $baseTargets ثانية"
            StageObjectiveType.RESCUE -> "أنقذ $baseTargets من الناجين المحاصرين"
            StageObjectiveType.ACTIVATE -> "فعّل $baseTargets أجهزة اتصال/مولدات"
            StageObjectiveType.PROTECT -> "احمِ الهدف لمدة $baseTargets ثانية"
            StageObjectiveType.REACH -> "اوصل إلى نقطة الإخلاء بأمان"
            StageObjectiveType.ESCAPE -> "اهرب من المنطقة المصابة"
            StageObjectiveType.BOSS_FIGHT -> if (isChapterBoss) {
                "اهزم زعيم الفصل: ${boss!!.nameAr}"
            } else {
                "اهزم الزعيم: ${boss!!.nameAr}"
            }
        }
        val objDescEn = when (objType) {
            StageObjectiveType.ELIMINATE -> "Eliminate $baseTargets zombies in ${zone.nameEn}"
            StageObjectiveType.SCAVENGE -> "Recover $baseTargets supply crates"
            StageObjectiveType.DEFEND -> "Defend the zone for ${baseTargets}s"
            StageObjectiveType.RESCUE -> "Rescue $baseTargets trapped survivor(s)"
            StageObjectiveType.ACTIVATE -> "Activate $baseTargets terminals/generators"
            StageObjectiveType.PROTECT -> "Protect the objective for ${baseTargets}s"
            StageObjectiveType.REACH -> "Reach the extraction point"
            StageObjectiveType.ESCAPE -> "Escape the infected sector"
            StageObjectiveType.BOSS_FIGHT -> if (isChapterBoss) {
                "Defeat Chapter Boss: ${boss!!.nameEn}"
            } else {
                "Defeat Boss: ${boss!!.nameEn}"
            }
        }
        val cash = 120 + stage * 22 + (if (isMidBoss) 450 else 0) + (if (isChapterBoss) 1400 else 0)
        val gems = if (isChapterBoss) 10 else if (isMidBoss) 3 else if (stage % 2 == 0) 1 else 0
        val scrap = 2 + (stage / 25) + (if (isMidBoss || isChapterBoss) 5 else 0)
        val powder = 1 + (stage / 35) + (if (isMidBoss || isChapterBoss) 4 else 0)
        val titleAr = when {
            isChapterBoss -> "نهاية الفصل ${chapter.number}: ${boss!!.nameAr}"
            isMidBoss -> "زعيم المرحلة $stage: ${boss!!.nameAr}"
            else -> "مرحلة $stage • ${objType.nameAr}"
        }
        val titleEn = when {
            isChapterBoss -> "Ch.${chapter.number} Finale: ${boss!!.nameEn}"
            isMidBoss -> "Stage $stage Boss: ${boss!!.nameEn}"
            else -> "Stage $stage • ${objType.nameEn}"
        }
        return StageDefinition(
            stageNumber = stage,
            chapter = chapter,
            zone = zone,
            objectiveType = objType,
            targetCount = baseTargets,
            titleAr = titleAr,
            titleEn = titleEn,
            objectiveDescAr = objDescAr,
            objectiveDescEn = objDescEn,
            isMidBoss = isMidBoss,
            isChapterBoss = isChapterBoss,
            bossArchetype = boss,
            rewardCash = cash,
            rewardGems = gems,
            rewardScrap = scrap,
            rewardGunpowder = powder,
            recommendedLevel = 1 + (stage / 10)
        )
    }
}
