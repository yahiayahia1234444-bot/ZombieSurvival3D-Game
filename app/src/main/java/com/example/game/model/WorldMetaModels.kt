package com.example.game.model

/**
 * Global meta-progression models: rotating World Events, upgradeable Shelter rooms,
 * rescued Survivors linked to cleared campaign stages, and Exploration Intel entries.
 */
data class WorldEventSpec(
    val id: String,
    val titleAr: String,
    val titleEn: String,
    val descAr: String,
    val descEn: String,
    val targetZone: ZoneId,
    val rewardMultiplier: String
)

enum class ShelterRoom(
    val titleAr: String,
    val titleEn: String,
    val effectAr: String,
    val effectEn: String,
    val maxLevel: Int = 5
) {
    ARMORY(
        titleAr = "مستودع الأسلحة",
        titleEn = "Armory",
        effectAr = "يزيد مكافأة الذخيرة في الغنائم +6% لكل مستوى",
        effectEn = "+6% ammo scavenge efficiency per level"
    ),
    MED_BAY(
        titleAr = "العيادة الطبية",
        titleEn = "Med Bay",
        effectAr = "يرفع كفاءة الإسعاف الأولي +5 لكل مستوى",
        effectEn = "+5 HP medkit recovery per level"
    ),
    WATCHTOWER(
        titleAr = "برج المراقبة",
        titleEn = "Watchtower",
        effectAr = "يوسع نطاق كشف الزومبي والصناديق على الرادار",
        effectEn = "Extends zombie & crate radar awareness"
    ),
    GENERATOR(
        titleAr = "مولد الطاقة",
        titleEn = "Generator",
        effectAr = "يشغل إضاءة الملجأ ويزيد موارد الاستكشاف +5%",
        effectEn = "Powers shelter lights & +5% salvage bonus"
    );

    fun upgradeCostScrap(currentLevel: Int): Int = 2 + currentLevel * 3
    fun upgradeCostCash(currentLevel: Int): Int = 80 + currentLevel * 120
}

data class ShelterState(
    val roomLevels: Map<ShelterRoom, Int> = ShelterRoom.entries.associateWith { 1 },
    val shelterSupplies: Int = 0
) {
    fun levelOf(room: ShelterRoom): Int = (roomLevels[room] ?: 1).coerceIn(1, room.maxLevel)
    fun totalLevel(): Int = ShelterRoom.entries.sumOf { levelOf(it) }
    fun maxTotalLevel(): Int = ShelterRoom.entries.sumOf { it.maxLevel }
}

data class SurvivorAlly(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val roleAr: String,
    val roleEn: String,
    val unlockStage: Int
)

data class IntelEntry(
    val id: String,
    val titleAr: String,
    val titleEn: String,
    val bodyAr: String,
    val bodyEn: String,
    val unlockStage: Int
)

object WorldMetaCatalog {
    val events: List<WorldEventSpec> = listOf(
        WorldEventSpec(
            id = "ev_supply_drop",
            titleAr = "إسقاط إمدادات جوي",
            titleEn = "Air Supply Drop",
            descAr = "صناديق إضافية تظهر في المدينة المهجورة والقاعدة العسكرية.",
            descEn = "Extra supply crates active across City & Military zones.",
            targetZone = ZoneId.ABANDONED_CITY,
            rewardMultiplier = "x1.5"
        ),
        WorldEventSpec(
            id = "ev_blood_moon",
            titleAr = "قمر الدم",
            titleEn = "Blood Moon Surge",
            descAr = "موجات ليلية أشد في المنطقة المحظورة مع مكافآت جواهر مضاعفة.",
            descEn = "Intense nocturnal waves in the Restricted Area with bonus gems.",
            targetZone = ZoneId.RESTRICTED_AREA,
            rewardMultiplier = "x2.0"
        ),
        WorldEventSpec(
            id = "ev_snow_outpost",
            titleAr = "استغاثة البانكر B1",
            titleEn = "Bunker B1 Distress",
            descAr = "إشارة لاسلكية من المنطقة الثلجية — احصل على قطع إلكترونية نادرة.",
            descEn = "Radio beacon from the Snow Bunker — recover rare electronics.",
            targetZone = ZoneId.SNOW_MOUNTAINS,
            rewardMultiplier = "x1.6"
        ),
        WorldEventSpec(
            id = "ev_port_convoy",
            titleAr = "قافلة الميناء البحري",
            titleEn = "Seaport Convoy",
            descAr = "سفينة شحن محاصرة في الميناء تحتوي على خردة وذخيرة ثقيلة.",
            descEn = "Stranded cargo vessel packed with scrap and heavy ammo.",
            targetZone = ZoneId.COASTAL_DOCKS,
            rewardMultiplier = "x1.4"
        )
    )

    val survivors: List<SurvivorAlly> = listOf(
        SurvivorAlly("srv_tariq", "طارق", "Tariq", "مهندس صيانة", "Field Mechanic", 1),
        SurvivorAlly("srv_nadia", "نادية", "Nadia", "مسعفة ميدانية", "Combat Medic", 5),
        SurvivorAlly("srv_khaled", "خالد", "Khaled", "كشاف استطلاع", "Recon Scout", 15),
        SurvivorAlly("srv_salma", "سلمى", "Salma", "خبيرة ذخيرة", "Ammo Specialist", 30),
        SurvivorAlly("srv_yousef", "يوسف", "Yousef", "فني اتصالات", "Radio Operator", 60),
        SurvivorAlly("srv_lina", "لينا", "Lina", "قناصة حراسة", "Watchtower Sniper", 100)
    )

    val intelEntries: List<IntelEntry> = listOf(
        IntelEntry(
            "int_01",
            "تسجيل اليوم الأول",
            "Day 1 Audio Log",
            "انقطعت الاتصالات عن المدينة بعد تفشي الفيروس في المختبر الشمالي.",
            "Communications collapsed after the northern lab containment breach.",
            1
        ),
        IntelEntry(
            "int_02",
            "تقرير القرية الريفية",
            "Village Outpost Note",
            "الناجون استخدموا السياج الخشبي والجرار لسد الطريق الرئيسي.",
            "Survivors barricaded the main road using timber fences and tractors.",
            10
        ),
        IntelEntry(
            "int_03",
            "ملف البانكر B1",
            "Bunker B1 Dossier",
            "البوابة الخرسانية في الجبال الثلجية صمدت رغم العاصفة وانقطاع الطاقة.",
            "The concrete bunker gate held steady despite blizzards and blackouts.",
            25
        ),
        IntelEntry(
            "int_04",
            "مانيفست سفينة الميناء",
            "Cargo Manifest",
            "حاويات الشحن تحمل معدات طبية وقطع تطوير أسلحة متقدمة.",
            "Dock containers hold medical supplies and high-grade weapon parts.",
            50
        ),
        IntelEntry(
            "int_05",
            "إحداثيات المنطقة المحظورة",
            "Restricted Zone Map",
            "تم رصد مصدر الإشارة الأخيرة قرب برج الهوائي المركزي.",
            "Final beacon originates near the central communications tower.",
            100
        )
    )

    /** Deterministically selects the active world event based on a 6-hour global rotation window. */
    fun activeEvent(nowEpochMs: Long = System.currentTimeMillis()): WorldEventSpec {
        val windowIndex = (nowEpochMs / (6L * 60L * 60L * 1000L)).toInt().let { if (it < 0) -it else it }
        return events[windowIndex % events.size]
    }

    fun unlockedSurvivors(highestStage: Int): List<SurvivorAlly> =
        survivors.filter { highestStage >= it.unlockStage }

    fun unlockedIntel(highestStage: Int): List<IntelEntry> =
        intelEntries.filter { highestStage >= it.unlockStage }
}
