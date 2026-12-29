package com.example.lastdawn.model

/**
 * Original story, factions, companions, branching dialogues, quests (all 10 categories),
 * LIVING WORLD reactions, and WORLD SECRETS for THE LAST DAWN – OPEN WORLD SURVIVAL.
 */
enum class LastDawnQuestCategory(val labelAr: String, val labelEn: String) {
    MAIN_STORY("قصة رئيسية", "Main Story"),
    SIDE("جانبية", "Side"),
    RESCUE("إنقاذ", "Rescue"),
    EXPLORATION("استكشاف", "Exploration"),
    RESOURCE("جمع موارد", "Resources"),
    SETTLEMENT_DEFENSE("حماية المستوطنة", "Defense"),
    INVESTIGATION("بحث وتحقيق", "Investigation"),
    BOSS_HUNT("مواجهة الزعماء", "Boss Hunt"),
    FACTION("فصائل", "Faction"),
    SECRET("مهمة سرية", "Secret")
}

enum class QuestStatus {
    LOCKED,
    AVAILABLE,
    ACTIVE,
    COMPLETED,
    FAILED
}

data class QuestObjectiveDef(
    val id: String,
    val labelAr: String,
    val labelEn: String,
    val kind: String, // "REACH_REGION", "ENTER_BUILDING", "LOOT_DOC", "KILL_ZOMBIE", "KILL_BOSS", "COLLECT_ITEM", "RESCUE_NPC", "UPGRADE_FACILITY", "UNLOCK_SECRET", "MAKE_CHOICE"
    val targetId: String,
    val requiredCount: Int = 1
)

data class LastDawnQuestDef(
    val id: String,
    val category: LastDawnQuestCategory,
    val titleAr: String,
    val titleEn: String,
    val descAr: String,
    val descEn: String,
    val objectives: List<QuestObjectiveDef>,
    val rewardXp: Int,
    val rewardCash: Int,
    val rewardItems: Map<String, Int> = emptyMap(),
    val rewardFactionId: String? = null,
    val rewardReputation: Int = 0,
    val prereqQuestId: String? = null,
    val requiredSecretId: String? = null,
    val unlocksRegionId: String? = null,
    val unlocksCompanionId: String? = null,
    val livingWorldFlag: String? = null
)

data class FactionDef(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val emblemSymbol: String,
    val leaderAr: String,
    val leaderEn: String,
    val baseRegionId: String,
    val ideologyAr: String,
    val ideologyEn: String,
    val rivalFactionId: String,
    val initialReputation: Int
)

data class CompanionDef(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val roleAr: String,
    val roleEn: String,
    val backstoryAr: String,
    val backstoryEn: String,
    val glbAsset: String,
    val unlockQuestId: String?,
    val baseDamage: Int,
    val healCooldownSec: Float
)

enum class CompanionOrder(val labelAr: String, val labelEn: String) {
    FOLLOW("اتبعني", "Follow"),
    HOLD("اثبت", "Hold"),
    ATTACK("هجوم", "Attack"),
    SCAVENGE("جمع موارد", "Scavenge")
}

data class DialogueChoiceDef(
    val id: String,
    val textAr: String,
    val textEn: String,
    val factionId: String? = null,
    val repDelta: Int = 0,
    val companionId: String? = null,
    val trustDelta: Int = 0,
    val setsChoiceFlag: String? = null,
    val nextNodeId: String? = null,
    val startsQuestId: String? = null,
    val rescuesNpcId: String? = null
)

data class DialogueNodeDef(
    val id: String,
    val speakerAr: String,
    val speakerEn: String,
    val textAr: String,
    val textEn: String,
    val choices: List<DialogueChoiceDef>
)

data class NpcDef(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val roleAr: String,
    val roleEn: String,
    val regionId: String,
    val worldX: Float,
    val worldZ: Float,
    val factionId: String?,
    val glbAsset: String,
    val startDialogueId: String
)

data class WorldSecretDef(
    val id: String,
    val titleAr: String,
    val titleEn: String,
    val loreAr: String,
    val loreEn: String,
    val regionId: String,
    val worldX: Float,
    val worldZ: Float,
    val unlocksQuestId: String?
)

enum class LastDawnEnding(val titleAr: String, val titleEn: String, val summaryAr: String, val summaryEn: String) {
    DAWN_OF_HOPE(
        "فجر الأمل المشترك",
        "Dawn of Shared Hope",
        "حافظت على ثقة الناجين، كشفت حقيقة مختبر HELIX، وبنيت علاجاً يبدأ عصراً جديداً للإنسانية.",
        "You preserved survivor unity, exposed HELIX, and began synthesizing a cure for a new era."
    ),
    IRON_ORDER(
        "نظام الحديد الصارم",
        "The Iron Order",
        "تحالفت مع النقابة الحديدية للسيطرة على المصل وحماية المدينة بقوة السلاح.",
        "You aligned with the Iron Syndicate, securing the serum and enforcing order by force."
    ),
    SHADOW_SURVIVOR(
        "الناجي في الظل",
        "Shadow Survivor",
        "كشفت الخيانة وهربت عبر المطار مع عائلتك ورفاقك نحو أرض غير ملوثة.",
        "You uncovered the betrayal and escaped by air with your family and trusted companions."
    )
}

object LastDawnStoryCatalog {
    private const val OX = LastDawnWorldBounds.ORIGIN_X
    private const val OZ = LastDawnWorldBounds.ORIGIN_Z

    val factions: List<FactionDef> = listOf(
        FactionDef(
            id = "dawnkeepers", nameAr = "حراس الفجر", nameEn = "Dawnkeepers", emblemSymbol = "☀",
            leaderAr = "القائد سليم", leaderEn = "Commander Salim", baseRegionId = "new_dawn",
            ideologyAr = "حماية المدنيين وبناء مستوطنات عادلة وتبادل الموارد.",
            ideologyEn = "Protect civilians, rebuild safe havens, and share vital supplies.",
            rivalFactionId = "iron_syndicate", initialReputation = 25
        ),
        FactionDef(
            id = "iron_syndicate", nameAr = "النقابة الحديدية", nameEn = "Iron Syndicate", emblemSymbol = "⚔",
            leaderAr = "العقيد كمال", leaderEn = "Colonel Kamal", baseRegionId = "iron_base",
            ideologyAr = "السيطرة العسكرية الصارمة على المدينة والمستودعات والأسلحة.",
            ideologyEn = "Strict martial control over city corridors, depots, and heavy weapons.",
            rivalFactionId = "dawnkeepers", initialReputation = -10
        ),
        FactionDef(
            id = "red_horizon", nameAr = "الأفق الأحمر", nameEn = "Red Horizon", emblemSymbol = "▲",
            leaderAr = "مايا الشريدة", leaderEn = "Maya the Nomad", baseRegionId = "rust_industrial",
            ideologyAr = "تحالف التجار والمهندسين الأحرار للبقاء خارج سيطرة الجميع.",
            ideologyEn = "Independent traders and mechanics surviving beyond faction tyranny.",
            rivalFactionId = "lab_remnants", initialReputation = 10
        ),
        FactionDef(
            id = "lab_remnants", nameAr = "بقايا المختبر", nameEn = "Lab Remnants", emblemSymbol = "BIO",
            leaderAr = "الدكتور كريم", leaderEn = "Dr. Karim", baseRegionId = "helix_lab",
            ideologyAr = "الاحتفاظ ببيانات الفيروس ومصل HELIX بأي ثمن.",
            ideologyEn = "Guard the pathogen research and HELIX serum at any cost.",
            rivalFactionId = "red_horizon", initialReputation = -20
        )
    )

    val companions: List<CompanionDef> = listOf(
        CompanionDef(
            id = "comp_layla", nameAr = "ليلى", nameEn = "Layla",
            roleAr = "مسعفة ميدانية", roleEn = "Field Medic",
            backstoryAr = "عملت في مستشفى الرحمة قبل انهياره وتبحث عن شقيقها المفقود.",
            backstoryEn = "Former Mercy Hospital paramedic searching for her missing brother.",
            glbAsset = "survivor_medic_field.glb", unlockQuestId = null,
            baseDamage = 18, healCooldownSec = 18f
        ),
        CompanionDef(
            id = "comp_tariq", nameAr = "طارق", nameEn = "Tariq",
            roleAr = "ميكانيكي وكشّاف", roleEn = "Scout & Mechanic",
            backstoryAr = "خبير سيارات وطرق سرية؛ يكشف مواقع الوقود والمخابئ المخفية.",
            backstoryEn = "Vehicle specialist who spots fuel drums, repair parts, and secret caches.",
            glbAsset = "survivor_desert_raider.glb", unlockQuestId = "rs_01_village_rescue",
            baseDamage = 26, healCooldownSec = 28f
        ),
        CompanionDef(
            id = "comp_nadia", nameAr = "نادية", nameEn = "Nadia",
            roleAr = "عالمة فيروسات سابقة", roleEn = "Ex-Lab Virologist",
            backstoryAr = "انشقت عن مشروع HELIX وتعرف من دبّر تسريب الوباء.",
            backstoryEn = "Whistleblower from HELIX who knows who authorized the outbreak leak.",
            glbAsset = "survivor_female_ranger.glb", unlockQuestId = "mq_04_hospital_truth",
            baseDamage = 22, healCooldownSec = 22f
        )
    )

    val npcs: List<NpcDef> = listOf(
        NpcDef("npc_salim", "القائد سليم", "Commander Salim", "قائد الفجر الجديد", "Settlement Leader", "new_dawn", OX + 8f, OZ - 10f, "dawnkeepers", "survivor_male_tactical.glb", "dlg_salim_01"),
        NpcDef("npc_mayor", "العم حسن", "Elder Hassan", "عمدة القرية", "Village Elder", "greenbrook_village", OX + 126f, OZ - 20f, "dawnkeepers", "survivor_heavy_juggernaut.glb", "dlg_mayor_01"),
        NpcDef("npc_maya", "مايا", "Maya", "زعيمة الأفق الأحمر", "Nomad Leader", "rust_industrial", OX - 16f, OZ + 225f, "red_horizon", "survivor_desert_raider.glb", "dlg_maya_01"),
        NpcDef("npc_kamal", "العقيد كمال", "Colonel Kamal", "قائد النقابة", "Syndicate Officer", "metro_city", OX - 10f, OZ - 150f, "iron_syndicate", "survivor_male_tactical.glb", "dlg_kamal_01"),
        NpcDef("npc_nadia", "د. نادية", "Dr. Nadia", "الباحثة المنشقة", "Lab Whistleblower", "mercy_hospital", OX + 128f, OZ - 165f, "dawnkeepers", "survivor_female_ranger.glb", "dlg_nadia_01"),
        NpcDef("npc_karim", "د. كريم", "Dr. Karim", "العقل الغامض", "HELIX Director", "helix_lab", OX - 52f, OZ - 352f, "lab_remnants", "survivor_medic_field.glb", "dlg_karim_01"),
        NpcDef("npc_trader", "سالم التاجر", "Salem the Trader", "تاجر إمدادات ومقايضة", "Hub Supply Trader", "new_dawn", OX + 12f, OZ - 2f, "red_horizon", "survivor_desert_raider.glb", "dlg_trader_01")
    )

    val initialTerritoryControl: Map<String, String> = mapOf(
        "new_dawn" to "dawnkeepers",
        "greenbrook_village" to "dawnkeepers",
        "state_university" to "dawnkeepers",
        "metro_city" to "iron_syndicate",
        "west_police" to "iron_syndicate",
        "iron_base" to "iron_syndicate",
        "rust_industrial" to "red_horizon",
        "whisper_diner" to "red_horizon",
        "harbor_docks" to "red_horizon",
        "helix_lab" to "lab_remnants"
    )

    val dialogues: Map<String, DialogueNodeDef> = listOf(
        DialogueNodeDef(
            id = "dlg_salim_01", speakerAr = "القائد سليم", speakerEn = "Commander Salim",
            textAr = "وصلتنا إشارة استغاثة من قرية الوادي الأخضر… ومذكرات عائلتك شوهدت في أحياء البلوط. كيف تبدأ؟",
            textEn = "A distress signal came from Greenbrook Village… and notes about your family were spotted in Oakwood. What's your call?",
            choices = listOf(
                DialogueChoiceDef("c_s1", "سأنقذ القرية أولاً وأساعد الحراس", "Rescue Greenbrook first (+Dawnkeepers)", factionId = "dawnkeepers", repDelta = 15, companionId = "comp_layla", trustDelta = 10, setsChoiceFlag = "helped_village_first", startsQuestId = "rs_01_village_rescue"),
                DialogueChoiceDef("c_s2", "أريد التحقيق في اختفاء عائلتي فوراً", "Investigate my family immediately", companionId = "comp_layla", trustDelta = 5, setsChoiceFlag = "family_first", startsQuestId = "mq_02_oakwood_clues")
            )
        ),
        DialogueNodeDef(
            id = "dlg_mayor_01", speakerAr = "العم حسن", speakerEn = "Elder Hassan",
            textAr = "حاصرنا الزومبي داخل البيوت! إذا طهرت القرية وفتحت مخزننا سننضم إلى مستوطنة الفجر الجديد.",
            textEn = "Zombies trapped us indoors! Clear the village and we'll pledge Greenbrook to New Dawn.",
            choices = listOf(
                DialogueChoiceDef("c_m1", "اعتمد عليّ — سأحمي القرية", "Count on me — I'll secure the village", factionId = "dawnkeepers", repDelta = 20, setsChoiceFlag = "greenbrook_saved", rescuesNpcId = "npc_mayor", startsQuestId = "rs_01_village_rescue"),
                DialogueChoiceDef("c_m2", "أعطني الموارد ومفتاح المستشفى فقط", "Just hand over supplies & the hospital key", factionId = "dawnkeepers", repDelta = -10, setsChoiceFlag = "extorted_village")
            )
        ),
        DialogueNodeDef(
            id = "dlg_maya_01", speakerAr = "مايا", speakerEn = "Maya",
            textAr = "النقابة الحديدية تغلق الجسور. إن جلبت لنا قطع غيار وخردة من المصنع نفتح لك خط وقود وشاحنة.",
            textEn = "The Iron Syndicate blockades the bridges. Bring scrap from the factory and we'll unlock a fueled truck.",
            choices = listOf(
                DialogueChoiceDef("c_my1", "تحالف مع الأفق الأحمر", "Ally with Red Horizon", factionId = "red_horizon", repDelta = 25, setsChoiceFlag = "allied_red_horizon", startsQuestId = "fc_02_red_horizon_parts"),
                DialogueChoiceDef("c_my2", "أفضّل العمل وحدي", "I work alone", factionId = "red_horizon", repDelta = -5)
            )
        ),
        DialogueNodeDef(
            id = "dlg_kamal_01", speakerAr = "العقيد كمال", speakerEn = "Colonel Kamal",
            textAr = "النظام وحده ينقذ المدينة. سلّمني إحداثيات مختبر HELIX وستحصل على حماية النقابة وأسلحتها.",
            textEn = "Only strict order saves the city. Hand over HELIX coordinates and gain Iron Syndicate backing.",
            choices = listOf(
                DialogueChoiceDef("c_k1", "أوافق على التحالف الحديدي", "Accept Syndicate alliance", factionId = "iron_syndicate", repDelta = 30, setsChoiceFlag = "allied_syndicate", startsQuestId = "fc_01_iron_patrol"),
                DialogueChoiceDef("c_k2", "أرفض — المصل ملك لجميع الناجين", "Refuse — the cure belongs to everyone", factionId = "iron_syndicate", repDelta = -25, startsQuestId = "mq_03_city_signal")
            )
        ),
        DialogueNodeDef(
            id = "dlg_nadia_01", speakerAr = "د. نادية", speakerEn = "Dr. Nadia",
            textAr = "لستُ بريئة تماماً… ساعدت في بناء الفيروس قبل أن أكتشف أنه استُخدم لتصفية المدينة. سأرافقك لنوقف د. كريم.",
            textEn = "I'm not innocent… I worked on the early pathogen before realizing it was weaponized. Let me join you to stop Dr. Karim.",
            choices = listOf(
                DialogueChoiceDef("c_n1", "أثق بكِ — رافقيني إلى HELIX", "I trust you — join me to HELIX", companionId = "comp_nadia", trustDelta = 20, setsChoiceFlag = "trusted_nadia", rescuesNpcId = "npc_nadia", startsQuestId = "mq_05_bunker_cipher"),
                DialogueChoiceDef("c_n2", "سأتبعكِ بحذر دون ثقة كاملة", "Come along, but I'm watching you", companionId = "comp_nadia", trustDelta = -5, setsChoiceFlag = "doubted_nadia", rescuesNpcId = "npc_nadia")
            )
        ),
        DialogueNodeDef(
            id = "dlg_karim_01", speakerAr = "د. كريم", speakerEn = "Dr. Karim",
            textAr = "ها أنت أخيراً عند الفجر الأخير. المصل جاهز… لمن ستسلّم مستقبل البشرية؟",
            textEn = "You've reached The Last Dawn. The serum is ready… who will inherit humanity's future?",
            choices = listOf(
                DialogueChoiceDef("c_kr1", "شاركه مع حراس الفجر والجميع (نهاية الأمل)", "Share it with Dawnkeepers & all survivors", factionId = "dawnkeepers", repDelta = 40, setsChoiceFlag = "ending_hope"),
                DialogueChoiceDef("c_kr2", "سلّمه للنقابة الحديدية (نهاية النظام الحديدي)", "Hand it to the Iron Syndicate", factionId = "iron_syndicate", repDelta = 40, setsChoiceFlag = "ending_iron"),
                DialogueChoiceDef("c_kr3", "خذه واهرب بعائلتك عبر المطار (نهاية الظل)", "Take it and evacuate via the airport", factionId = "red_horizon", repDelta = 25, setsChoiceFlag = "ending_shadow")
            )
        ),
        DialogueNodeDef(
            id = "dlg_trader_01", speakerAr = "سالم التاجر", speakerEn = "Salem the Trader",
            textAr = "أهلاً أيها الناجي! لدي ذخيرة ووقود وأدوات تصليح مقابل نقودك. ماذا تحتاج اليوم؟",
            textEn = "Welcome survivor! I trade ammo, fuel cans, and repair kits for cash. What do you need?",
            choices = listOf(
                DialogueChoiceDef("c_tr_ammo", "شراء 30 طلقة ذخيرة ($60)", "Buy 30 Ammo ($60)", factionId = "red_horizon", repDelta = 3, setsChoiceFlag = "trade_buy_ammo"),
                DialogueChoiceDef("c_tr_fuel", "شراء عبوة وقود ($75)", "Buy 1 Fuel Can ($75)", factionId = "red_horizon", repDelta = 3, setsChoiceFlag = "trade_buy_fuel"),
                DialogueChoiceDef("c_tr_med", "شراء حقيبة إسعاف ($85)", "Buy 1 Medkit ($85)", factionId = "red_horizon", repDelta = 3, setsChoiceFlag = "trade_buy_medkit"),
                DialogueChoiceDef("c_tr_rep", "شراء عدة تصليح ($90)", "Buy 1 Repair Kit ($90)", factionId = "red_horizon", repDelta = 3, setsChoiceFlag = "trade_buy_repair")
            )
        )
    ).associateBy { it.id }

    val secrets: List<WorldSecretDef> = listOf(
        WorldSecretDef("sec_village_well", "بئر القرية المخفي", "Hidden Village Well", "رسالة قديمة تكشف أن الإمدادات الأولى دُفنت قرب القرية.", "An old note reveals first-wave supplies buried behind the mayor's home.", "greenbrook_village", OX + 114f, OZ - 36f, "sq_01_well_stash"),
        WorldSecretDef("sec_hotel_penthouse", "شريط الخيانة", "Betrayal Tape", "تسجيل صوتي يُثبت أن مسؤولاً محلياً فتح أبواب الحجر الصحي عمداً.", "Audio tape proving a city official intentionally opened the quarantine gate.", "metro_city", OX - 24f, OZ - 158f, "sq_02_traitor_trail"),
        WorldSecretDef("sec_hospital_archive", "ملف المريض صفر", "Patient Zero Dossier", "اسم المريض الأول يحمل نفس رمز عائلتك.", "Patient Zero's dossier carries your family's old clinic code.", "mercy_hospital", OX + 135f, OZ - 172f, null),
        WorldSecretDef("sec_bunker_07", "تردد الملجأ السري", "Bunker 07 Frequency", "شيفرة تفتح أبواب مختبر HELIX السفلي.", "Cipher drive unlocking the lower HELIX laboratory airlock.", "metro_bunker", OX - 258f, OZ + 22f, "sq_03_ghost_radio"),
        WorldSecretDef("sec_ranger_cabin", "كوخ الصياد في الصنوبر", "Hidden Ranger Cabin", "سلاح صيد نادر وخريطة لمخابئ القمم.", "Rare hunter gear and a ridge map hidden in the pine woods.", "pine_peaks", OX + 305f, OZ - 142f, "sq_04_ridge_cache"),
        WorldSecretDef("sec_helix_core", "حقيقة الفجر الأخير", "Truth of The Last Dawn", "التقرير الأصلي يثبت وجود مصل مضاد كامل قابل للإنتاج.", "The original report confirms a viable counter-serum can be mass-produced.", "helix_lab", OX - 55f, OZ - 365f, null)
    )

    /** 26+ rich, non-duplicate quests spanning ALL 10 requested categories. */
    val quests: List<LastDawnQuestDef> = listOf(
        // === 1. MAIN STORY (6 connected chapters) ===
        LastDawnQuestDef(
            id = "mq_01_awakening", category = LastDawnQuestCategory.MAIN_STORY,
            titleAr = "بداية الفجر الأخير", titleEn = "First Light",
            descAr = "ادخل مركز قيادة الفجر، تفقد الموارد، واجمع أول دليل عن عائلتك.",
            descEn = "Enter Dawn Command House, gather starter gear, and recover your first family clue.",
            objectives = listOf(
                QuestObjectiveDef("o1", "ادخل مركز القيادة", "Enter Command House", "ENTER_BUILDING", "bldg_dawn_hq", 1),
                QuestObjectiveDef("o2", "اقرأ ملف العائلة", "Recover Family Log", "LOOT_DOC", "doc_family_01", 1)
            ), rewardXp = 120, rewardCash = 180, rewardItems = mapOf("ammo" to 24, "medkit" to 1), rewardFactionId = "dawnkeepers", rewardReputation = 10
        ),
        LastDawnQuestDef(
            id = "mq_02_oakwood_clues", category = LastDawnQuestCategory.MAIN_STORY,
            titleAr = "أثر العائلة المفقودة", titleEn = "Traces in Oakwood",
            descAr = "توجه إلى أحياء البلوط السكنية وادخل منزلك القديم للعثور على مفكرة الأم.",
            descEn = "Travel west to Oakwood Suburbs and enter your old home for your mother's journal.",
            objectives = listOf(
                QuestObjectiveDef("o1", "اكتشف أحياء البلوط", "Discover Oakwood Suburbs", "REACH_REGION", "oakwood_suburbs", 1),
                QuestObjectiveDef("o2", "ادخل منزل العائلة", "Enter Family Residence", "ENTER_BUILDING", "bldg_oak_home", 1),
                QuestObjectiveDef("o3", "اعثر على مفكرة الأم", "Find Mother's Journal", "LOOT_DOC", "doc_family_02", 1)
            ), rewardXp = 220, rewardCash = 280, rewardItems = mapOf("bandage" to 3), prereqQuestId = "mq_01_awakening"
        ),
        LastDawnQuestDef(
            id = "mq_03_city_signal", category = LastDawnQuestCategory.MAIN_STORY,
            titleAr = "إشارة وسط المدينة", titleEn = "Signal in the Core",
            descAr = "تعمق في المدينة الرئيسية واقضِ على 6 زومبي للوصول إلى أرشيف المبنى الحكومي.",
            descEn = "Push into Central Metro City and clear 6 infected to unlock Government Hall.",
            objectives = listOf(
                QuestObjectiveDef("o1", "اكتشف المدينة الرئيسية", "Reach Metro City", "REACH_REGION", "metro_city", 1),
                QuestObjectiveDef("o2", "صفّ 6 زومبي", "Eliminate 6 Zombies", "KILL_ZOMBIE", "ANY", 6)
            ), rewardXp = 320, rewardCash = 400, prereqQuestId = "mq_02_oakwood_clues", unlocksRegionId = "mercy_hospital"
        ),
        LastDawnQuestDef(
            id = "mq_04_hospital_truth", category = LastDawnQuestCategory.MAIN_STORY,
            titleAr = "حقيقة مستشفى الرحمة", titleEn = "Mercy's Secret",
            descAr = "ادخل مستشفى الرحمة، انقذ الدكتورة نادية، واعثر على تقرير المريض صفر.",
            descEn = "Enter Mercy Hospital, rescue Dr. Nadia, and retrieve Patient Zero's dossier.",
            objectives = listOf(
                QuestObjectiveDef("o1", "ادخل مستشفى الرحمة", "Enter Mercy Hospital", "ENTER_BUILDING", "bldg_mercy_hosp", 1),
                QuestObjectiveDef("o2", "اعثر على ملف المريض صفر", "Recover Patient Zero File", "LOOT_DOC", "doc_patient_zero", 1)
            ), rewardXp = 420, rewardCash = 520, rewardItems = mapOf("medkit" to 3), prereqQuestId = "mq_03_city_signal", unlocksCompanionId = "comp_nadia"
        ),
        LastDawnQuestDef(
            id = "mq_05_bunker_cipher", category = LastDawnQuestCategory.MAIN_STORY,
            titleAr = "شيفرة الملجأ 07", titleEn = "Cipher of Bunker 07",
            descAr = "استخدم مفتاح الملجأ لدخول أنفاق المترو والحصول على رمز مختبر HELIX.",
            descEn = "Use the bunker key to breach Underground Bunker 07 and extract the HELIX cipher.",
            objectives = listOf(
                QuestObjectiveDef("o1", "ادخل الملجأ 07", "Enter Bunker 07", "ENTER_BUILDING", "bldg_bunker_07", 1),
                QuestObjectiveDef("o2", "احصل على رمز التشفير", "Recover Cipher Drive", "LOOT_DOC", "doc_bunker_code", 1)
            ), rewardXp = 540, rewardCash = 700, prereqQuestId = "mq_04_hospital_truth", livingWorldFlag = "bunker_unlocked"
        ),
        LastDawnQuestDef(
            id = "mq_06_last_dawn_finale", category = LastDawnQuestCategory.MAIN_STORY,
            titleAr = "المواجهة الأخيرة: الفجر", titleEn = "Finale: The Last Dawn",
            descAr = "ادخل مختبر HELIX، اهزم العملاق البيولوجي، وحدد مصير البشرية.",
            descEn = "Breach HELIX Bio-Lab, defeat the Bio-Colossus, and decide humanity's ending.",
            objectives = listOf(
                QuestObjectiveDef("o1", "ادخل مختبر HELIX", "Enter HELIX Bio-Lab", "ENTER_BUILDING", "bldg_helix_lab", 1),
                QuestObjectiveDef("o2", "اقضِ على العملاق", "Defeat Bio-Colossus", "KILL_BOSS", "BOSS_COLOSSUS", 1),
                QuestObjectiveDef("o3", "احسم نهاية القصة", "Choose the Ending", "LOOT_DOC", "doc_helix_truth", 1)
            ), rewardXp = 1200, rewardCash = 2000, prereqQuestId = "mq_05_bunker_cipher", livingWorldFlag = "helix_exposed"
        ),

        // === 2. RESCUE ===
        LastDawnQuestDef(
            id = "rs_01_village_rescue", category = LastDawnQuestCategory.RESCUE,
            titleAr = "إنقاذ قرية الوادي الأخضر", titleEn = "Save Greenbrook",
            descAr = "اقضِ على 4 زومبي في القرية وادخل بيت العمدة لتحرير الناجين وتحويل القرية لمستوطنة.",
            descEn = "Eliminate 4 zombies and enter the Mayor's house to rescue Greenbrook villagers.",
            objectives = listOf(
                QuestObjectiveDef("o1", "ادخل بيت العمدة", "Enter Mayor's House", "ENTER_BUILDING", "bldg_village_mayor", 1),
                QuestObjectiveDef("o2", "طهّر 4 زومبي", "Clear 4 Zombies", "KILL_ZOMBIE", "ANY", 4)
            ), rewardXp = 200, rewardCash = 260, rewardFactionId = "dawnkeepers", rewardReputation = 25,
            unlocksCompanionId = "comp_tariq", livingWorldFlag = "greenbrook_allied"
        ),
        LastDawnQuestDef(
            id = "rs_02_school_evac", category = LastDawnQuestCategory.RESCUE,
            titleAr = "إجلاء مدرسة الفجر", titleEn = "Dawn High Evacuation",
            descAr = "افتح المدرسة بمفتاح العائلة واسترجع قائمة الناجين المفقودين.",
            descEn = "Unlock Dawn High School with your family key and retrieve the evacuation roster.",
            objectives = listOf(
                QuestObjectiveDef("o1", "ادخل المدرسة", "Enter Dawn High School", "ENTER_BUILDING", "bldg_dawn_school", 1),
                QuestObjectiveDef("o2", "استرجع سجل الإجلاء", "Recover Evac Roster", "LOOT_DOC", "doc_school_evac", 1)
            ), rewardXp = 260, rewardCash = 320, rewardFactionId = "dawnkeepers", rewardReputation = 15, livingWorldFlag = "school_survivors_saved"
        ),

        // === 3. EXPLORATION ===
        LastDawnQuestDef(
            id = "ex_01_fuel_route", category = LastDawnQuestCategory.EXPLORATION,
            titleAr = "طريق الوقود الشرقي", titleEn = "Eastern Fuel Line",
            descAr = "استكشف محطة الوقود الشرقية وتفقد الشاحنة المعطلة.",
            descEn = "Discover Eastside Fuel Station and inspect the stranded depot.",
            objectives = listOf(QuestObjectiveDef("o1", "زر محطة الوقود", "Visit Fuel Station", "REACH_REGION", "fuel_outpost", 1)),
            rewardXp = 100, rewardCash = 150, rewardItems = mapOf("fuel" to 2)
        ),
        LastDawnQuestDef(
            id = "ex_02_river_crossing", category = LastDawnQuestCategory.EXPLORATION,
            titleAr = "ضفاف نهر الهمس", titleEn = "Whisper River Banks",
            descAr = "اعثر على منطقة النهر والبحيرات شرق الوادي.",
            descEn = "Reach Whisper River & Lakes east of the valley.",
            objectives = listOf(QuestObjectiveDef("o1", "اكتشف النهر", "Discover Whisper River", "REACH_REGION", "whisper_river", 1)),
            rewardXp = 140, rewardCash = 160, rewardItems = mapOf("water" to 4)
        ),
        LastDawnQuestDef(
            id = "ex_03_frost_summit", category = LastDawnQuestCategory.EXPLORATION,
            titleAr = "قمة برج الراديو", titleEn = "Frost Ridge Relay",
            descAr = "تسلّق غابات الصنوبر وصولاً إلى قمم الصقيع الجليدية.",
            descEn = "Trek through Pinewood to the snowy peaks of Frost Ridge.",
            objectives = listOf(
                QuestObjectiveDef("o1", "اكتشف غابات الصنوبر", "Discover Pinewood", "REACH_REGION", "pine_peaks", 1),
                QuestObjectiveDef("o2", "صل إلى قمم الصقيع", "Reach Frost Ridge", "REACH_REGION", "frost_ridge", 1)
            ), rewardXp = 290, rewardCash = 350, livingWorldFlag = "radio_relay_lit"
        ),
        LastDawnQuestDef(
            id = "ex_04_airport_recon", category = LastDawnQuestCategory.EXPLORATION,
            titleAr = "استطلاع المطار الدولي", titleEn = "Runway Recon",
            descAr = "تحقق من سلامة مدرج مطار سكايلين للطوارئ.",
            descEn = "Recon Skyline International Airport for a potential evacuation runway.",
            objectives = listOf(QuestObjectiveDef("o1", "اكتشف المطار", "Discover Airport", "REACH_REGION", "skyline_airport", 1)),
            rewardXp = 250, rewardCash = 300, livingWorldFlag = "airport_scouted"
        ),

        // === 4. RESOURCE GATHERING ===
        LastDawnQuestDef(
            id = "rg_01_scrap_haul", category = LastDawnQuestCategory.RESOURCE,
            titleAr = "خردة الورشة", titleEn = "Workshop Scrap",
            descAr = "اجمع 10 وحدات خردة لتصليح المركبات وبناء المستوطنة.",
            descEn = "Collect 10 Scrap for vehicle repairs and base upgrades.",
            objectives = listOf(QuestObjectiveDef("o1", "اجمع خردة", "Gather Scrap", "COLLECT_ITEM", "scrap", 10)),
            rewardXp = 130, rewardCash = 190
        ),
        LastDawnQuestDef(
            id = "rg_02_medical_supply", category = LastDawnQuestCategory.RESOURCE,
            titleAr = "إمدادات العيادة", titleEn = "Infirmary Restock",
            descAr = "أحضر 4 حقائب إسعافات لدعم الناجين في الفجر الجديد.",
            descEn = "Stock 4 Medkits to reinforce New Dawn's medical bay.",
            objectives = listOf(QuestObjectiveDef("o1", "احصل على إسعافات", "Hold Medkits", "COLLECT_ITEM", "medkit", 4)),
            rewardXp = 160, rewardCash = 240, rewardFactionId = "dawnkeepers", rewardReputation = 12
        ),

        // === 5. SIDE ===
        LastDawnQuestDef(
            id = "sd_01_mall_run", category = LastDawnQuestCategory.SIDE,
            titleAr = "جولة المركز التجاري", titleEn = "Mall Supply Run",
            descAr = "ادخل المركز التجاري الكبير ونهب صناديق الإمدادات.",
            descEn = "Enter Grand Horizon Mall and raid its survival crates.",
            objectives = listOf(QuestObjectiveDef("o1", "ادخل المول", "Enter Horizon Mall", "ENTER_BUILDING", "bldg_horizon_mall", 1)),
            rewardXp = 210, rewardCash = 320, rewardItems = mapOf("food" to 4, "water" to 4)
        ),
        LastDawnQuestDef(
            id = "sd_02_village_store", category = LastDawnQuestCategory.SIDE,
            titleAr = "مؤونة المتجر الريفي", titleEn = "Store Pantry Raid",
            descAr = "ادخل متجر القرية الصغير واجمع الطعام والأعشاب.",
            descEn = "Clear and loot Greenbrook's general store.",
            objectives = listOf(QuestObjectiveDef("o1", "ادخل متجر القرية", "Enter Village Store", "ENTER_BUILDING", "bldg_village_shop", 1)),
            rewardXp = 110, rewardCash = 140
        ),

        // === 6. SETTLEMENT DEFENSE ===
        LastDawnQuestDef(
            id = "df_01_base_walls", category = LastDawnQuestCategory.SETTLEMENT_DEFENSE,
            titleAr = "تحصين أسوار الفجر", titleEn = "Fortify the Walls",
            descAr = "ارفع مستوى دفاعات المستوطنة لحماية الناجين الجدد.",
            descEn = "Upgrade the Settlement Walls to protect incoming survivors.",
            objectives = listOf(QuestObjectiveDef("o1", "طوّر الأسوار", "Upgrade Walls", "UPGRADE_FACILITY", "walls", 2)),
            rewardXp = 190, rewardCash = 260, rewardFactionId = "dawnkeepers", rewardReputation = 15
        ),
        LastDawnQuestDef(
            id = "df_02_perimeter_sweep", category = LastDawnQuestCategory.SETTLEMENT_DEFENSE,
            titleAr = "تمشيط محيط القاعدة", titleEn = "Perimeter Sweep",
            descAr = "اقضِ على 12 زومبي حول الوادي لتقليل الخطر الليلي.",
            descEn = "Eliminate 12 zombies around the valley to reduce night threats.",
            objectives = listOf(QuestObjectiveDef("o1", "اقضِ على 12 زومبي", "Kill 12 Zombies", "KILL_ZOMBIE", "ANY", 12)),
            rewardXp = 260, rewardCash = 340
        ),

        // === 7. INVESTIGATION ===
        LastDawnQuestDef(
            id = "in_01_hotel_betrayal", category = LastDawnQuestCategory.INVESTIGATION,
            titleAr = "خيانة في فندق الغروب", titleEn = "Betrayal at Sunset Hotel",
            descAr = "ادخل الفندق الكبير واعثر على تسجيل الخيانة داخل الجناح العلوي.",
            descEn = "Search Grand Sunset Hotel for the betrayal recording in the penthouse.",
            objectives = listOf(
                QuestObjectiveDef("o1", "ادخل الفندق", "Enter Sunset Hotel", "ENTER_BUILDING", "bldg_metro_hotel", 1),
                QuestObjectiveDef("o2", "التقط التسجيل", "Recover Betrayal Tape", "LOOT_DOC", "doc_betrayal_01", 1)
            ), rewardXp = 310, rewardCash = 380
        ),
        LastDawnQuestDef(
            id = "in_02_gov_audit", category = LastDawnQuestCategory.INVESTIGATION,
            titleAr = "أوامر الإخلاء السرية", titleEn = "Sealed Evacuation Order",
            descAr = "افتح المبنى الحكومي بعد إشارة المدينة واسترجع أمر الإخلاء.",
            descEn = "Enter Central Government Hall and pull the sealed evacuation order.",
            objectives = listOf(
                QuestObjectiveDef("o1", "ادخل المبنى الحكومي", "Enter Gov Hall", "ENTER_BUILDING", "bldg_gov_hall", 1),
                QuestObjectiveDef("o2", "اجمع أمر الإخلاء", "Grab Evac Order", "LOOT_DOC", "doc_gov_order", 1)
            ), rewardXp = 390, rewardCash = 520, prereqQuestId = "mq_03_city_signal"
        ),

        // === 8. BOSS HUNT ===
        LastDawnQuestDef(
            id = "bh_01_fort_tyrant", category = LastDawnQuestCategory.BOSS_HUNT,
            titleAr = "طاغية القاعدة العسكرية", titleEn = "Tyrant of Fort Iron",
            descAr = "اقضِ على الزعيم الطاغية في القاعدة العسكرية المهجورة لفتح ترسانة ثقيلة.",
            descEn = "Defeat the Tyrant Boss guarding Fort Iron Military Base.",
            objectives = listOf(
                QuestObjectiveDef("o1", "اكتشف القاعدة", "Reach Fort Iron", "REACH_REGION", "iron_base", 1),
                QuestObjectiveDef("o2", "اهزم الطاغية", "Defeat Tyrant Boss", "KILL_BOSS", "BOSS_TYRANT", 1)
            ), rewardXp = 650, rewardCash = 950, rewardItems = mapOf("ammo" to 60, "repair_kit" to 3), livingWorldFlag = "fort_iron_cleared"
        ),

        // === 9. FACTION ===
        LastDawnQuestDef(
            id = "fc_01_iron_patrol", category = LastDawnQuestCategory.FACTION,
            titleAr = "تطهير النقابة الحديدية", titleEn = "Syndicate Street Sweep",
            descAr = "نفّذ مهمة العقيد كمال بتصفية 8 زومبي لرفع سمعتك مع النقابة.",
            descEn = "Complete Colonel Kamal's sweep by neutralizing 8 infected.",
            objectives = listOf(QuestObjectiveDef("o1", "صفّ 8 زومبي", "Kill 8 Zombies", "KILL_ZOMBIE", "ANY", 8)),
            rewardXp = 240, rewardCash = 360, rewardFactionId = "iron_syndicate", rewardReputation = 28
        ),
        LastDawnQuestDef(
            id = "fc_02_red_horizon_parts", category = LastDawnQuestCategory.FACTION,
            titleAr = "شحنة الأفق الأحمر", titleEn = "Red Horizon Supply Run",
            descAr = "ادخل مصنع الحديد بالمنطقة الصناعية لفتح خط إمداد لمايا.",
            descEn = "Enter the Ironworks Factory to secure industrial parts for Maya.",
            objectives = listOf(QuestObjectiveDef("o1", "ادخل المصنع", "Enter Ironworks Factory", "ENTER_BUILDING", "bldg_industrial_wh", 1)),
            rewardXp = 230, rewardCash = 340, rewardItems = mapOf("fuel" to 3), rewardFactionId = "red_horizon", rewardReputation = 30
        ),

        // === 10. SECRET QUESTS (Unlocked ONLY after discovering world secrets!) ===
        LastDawnQuestDef(
            id = "sq_01_well_stash", category = LastDawnQuestCategory.SECRET,
            titleAr = "كنز بئر القرية", titleEn = "Secret of the Village Well",
            descAr = "مهمة سرية ظهرت بعد كشف البئر المخفي خلف بيت العمدة.",
            descEn = "Hidden quest revealed after discovering the well behind the mayor's house.",
            objectives = listOf(QuestObjectiveDef("o1", "استخرج المؤونة السرية", "Secure Hidden Cache", "UNLOCK_SECRET", "sec_village_well", 1)),
            rewardXp = 200, rewardCash = 380, rewardItems = mapOf("ammo" to 30, "medkit" to 2), requiredSecretId = "sec_village_well"
        ),
        LastDawnQuestDef(
            id = "sq_02_traitor_trail", category = LastDawnQuestCategory.SECRET,
            titleAr = "أثر الخائن المخفي", titleEn = "The Traitor's Trail",
            descAr = "اكشف هوية من فتح أبواب الحجر الصحي عبر استكشاف الملجأ.",
            descEn = "Follow the betrayal tape lead to Bunker 07.",
            objectives = listOf(QuestObjectiveDef("o1", "استكشف الملجأ", "Reach Bunker 07", "REACH_REGION", "metro_bunker", 1)),
            rewardXp = 340, rewardCash = 500, requiredSecretId = "sec_hotel_penthouse"
        ),
        LastDawnQuestDef(
            id = "sq_03_ghost_radio", category = LastDawnQuestCategory.SECRET,
            titleAr = "إذاعة الأشباح", titleEn = "Ghost Frequency",
            descAr = "ارصد بث القمم الجليدية بعد فك شيفرة الملجأ 07.",
            descEn = "Trace the mysterious alpine broadcast after decrypting Bunker 07.",
            objectives = listOf(QuestObjectiveDef("o1", "صل إلى قمم الصقيع", "Reach Frost Ridge", "REACH_REGION", "frost_ridge", 1)),
            rewardXp = 380, rewardCash = 560, requiredSecretId = "sec_bunker_07"
        ),
        LastDawnQuestDef(
            id = "sq_04_ridge_cache", category = LastDawnQuestCategory.SECRET,
            titleAr = "مخبأ الصياد السري", titleEn = "Hunter's Ridge Stash",
            descAr = "مهمة مخفية لا تظهر إلا لمن يكتشف كوخ الصياد وسط الغابة.",
            descEn = "Hidden quest unlocked only by finding the secluded ranger cabin.",
            objectives = listOf(QuestObjectiveDef("o1", "افتح الكوخ السري", "Verify Cabin Stash", "UNLOCK_SECRET", "sec_ranger_cabin", 1)),
            rewardXp = 320, rewardCash = 480, rewardItems = mapOf("ammo" to 40, "repair_kit" to 2), requiredSecretId = "sec_ranger_cabin"
        ),

        // === PHASE 2 EXPANSION (13 new distinct quests -> 40 total!) ===
        LastDawnQuestDef(
            id = "ex_05_police_precinct", category = LastDawnQuestCategory.EXPLORATION,
            titleAr = "استطلاع مركز الشرطة", titleEn = "West Precinct Recon",
            descAr = "زر مركز شرطة القطاع الغربي وابحث عن مفتاح الترسانة.",
            descEn = "Reach West Police Precinct and inspect its tactical wing.",
            objectives = listOf(QuestObjectiveDef("o1", "اكتشف مركز الشرطة", "Discover Police Precinct", "REACH_REGION", "west_police", 1)),
            rewardXp = 175, rewardCash = 240, rewardItems = mapOf("ammo" to 24)
        ),
        LastDawnQuestDef(
            id = "in_03_police_armory", category = LastDawnQuestCategory.INVESTIGATION,
            titleAr = "أسرار ترسانة الشرطة", titleEn = "Precinct Armory Logs",
            descAr = "ادخل مركز الشرطة واسترجع سجل الطوارئ من الطابق الثاني.",
            descEn = "Enter West Police Precinct and recover the emergency log upstairs.",
            objectives = listOf(
                QuestObjectiveDef("o1", "ادخل مركز الشرطة", "Enter Police HQ", "ENTER_BUILDING", "bldg_police_hq", 1),
                QuestObjectiveDef("o2", "استخرج السجل", "Grab Police Log", "LOOT_DOC", "doc_police_log", 1)
            ), rewardXp = 290, rewardCash = 360, rewardFactionId = "dawnkeepers", rewardReputation = 16, livingWorldFlag = "police_secured"
        ),
        LastDawnQuestDef(
            id = "in_04_university_research", category = LastDawnQuestCategory.INVESTIGATION,
            titleAr = "أبحاث مناعة الجامعة", titleEn = "Immunology Archives",
            descAr = "ادخل جامعة الفجر الحكومية واسترجع أبحاث المناعة في مختبر الأحياء.",
            descEn = "Enter Dawn State University and recover the immunology notes.",
            objectives = listOf(
                QuestObjectiveDef("o1", "ادخل الجامعة", "Enter University", "ENTER_BUILDING", "bldg_state_uni", 1),
                QuestObjectiveDef("o2", "اجمع ملف الأبحاث", "Collect Immunology Notes", "LOOT_DOC", "doc_uni_research", 1)
            ), rewardXp = 310, rewardCash = 410, rewardItems = mapOf("herbs" to 5, "electronics" to 3)
        ),
        LastDawnQuestDef(
            id = "rs_03_apartments_sweep", category = LastDawnQuestCategory.RESCUE,
            titleAr = "تأمين شقق البحيرة", titleEn = "Secure Lakeside Suites",
            descAr = "تفقد شقق البحيرة السكنية وتأكد من سلامة الملاجئ المطلة على النهر.",
            descEn = "Sweep Lakeside Apartments overlooking Crystal Lake and secure supplies.",
            objectives = listOf(
                QuestObjectiveDef("o1", "ادخل شقق البحيرة", "Enter Lakeside Apartments", "ENTER_BUILDING", "bldg_lakeside_apt", 1),
                QuestObjectiveDef("o2", "صفّ 5 زومبي", "Clear 5 Zombies", "KILL_ZOMBIE", "ANY", 5)
            ), rewardXp = 220, rewardCash = 290, rewardFactionId = "dawnkeepers", rewardReputation = 12
        ),
        LastDawnQuestDef(
            id = "sd_03_whisper_diner", category = LastDawnQuestCategory.SIDE,
            titleAr = "استراحة الطريق", titleEn = "Whisper Diner Pantry",
            descAr = "ادخل مطعم واستراحة الهمس واجمع ما تبقى من الطعام والماء.",
            descEn = "Raid the kitchen pantry inside Whisper Diner.",
            objectives = listOf(QuestObjectiveDef("o1", "ادخل مطعم الهمس", "Enter Whisper Diner", "ENTER_BUILDING", "bldg_whisper_diner", 1)),
            rewardXp = 140, rewardCash = 180, rewardItems = mapOf("food" to 4, "water" to 4)
        ),
        LastDawnQuestDef(
            id = "ex_06_iron_bridge", category = LastDawnQuestCategory.EXPLORATION,
            titleAr = "معبر جسر الحديد", titleEn = "Iron Bridge Crossing",
            descAr = "اعثر على جسر الحديد الرئيسي الذي يعبر نهر الهمس نحو الميناء.",
            descEn = "Discover Iron River Bridge spanning Whisper River.",
            objectives = listOf(QuestObjectiveDef("o1", "اكتشف جسر الحديد", "Discover Iron Bridge", "REACH_REGION", "iron_bridge", 1)),
            rewardXp = 185, rewardCash = 220, rewardItems = mapOf("fuel" to 2)
        ),
        LastDawnQuestDef(
            id = "ex_07_harbor_docks", category = LastDawnQuestCategory.EXPLORATION,
            titleAr = "أرصفة الميناء الجنوبي", titleEn = "South Harbor Recon",
            descAr = "استكشف ميناء الشحن الجنوبي وادخل مستودع الحاويات.",
            descEn = "Discover South Harbor Docks and enter its cargo depot.",
            objectives = listOf(
                QuestObjectiveDef("o1", "اكتشف الميناء", "Reach Harbor Docks", "REACH_REGION", "harbor_docks", 1),
                QuestObjectiveDef("o2", "ادخل مستودع الميناء", "Enter Cargo Depot", "ENTER_BUILDING", "bldg_docks_shed", 1)
            ), rewardXp = 340, rewardCash = 480, rewardItems = mapOf("repair_kit" to 2, "scrap" to 12)
        ),
        LastDawnQuestDef(
            id = "in_05_airport_manifest", category = LastDawnQuestCategory.INVESTIGATION,
            titleAr = "خطة الطيران الدولية", titleEn = "Skyline Flight Plan",
            descAr = "ادخل صالة المطار الدولي واستخرج خطة الإجلاء الجوي.",
            descEn = "Enter Skyline Terminal and extract the pilot's flight manifest.",
            objectives = listOf(
                QuestObjectiveDef("o1", "ادخل صالة المطار", "Enter Airport Terminal", "ENTER_BUILDING", "bldg_airport_term", 1),
                QuestObjectiveDef("o2", "خذ خطة الطيران", "Recover Flight Manifest", "LOOT_DOC", "doc_flight_plan", 1)
            ), rewardXp = 430, rewardCash = 590, livingWorldFlag = "evac_plan_known"
        ),
        LastDawnQuestDef(
            id = "rg_03_fuel_stockpile", category = LastDawnQuestCategory.RESOURCE,
            titleAr = "احتياطي الوقود", titleEn = "Fuel Reserve",
            descAr = "اجمع 5 عبوات وقود لتأمين تنقل القوافل والمركبات.",
            descEn = "Collect 5 Fuel Cans to keep convoy vehicles running.",
            objectives = listOf(QuestObjectiveDef("o1", "اجمع وقوداً", "Hold 5 Fuel Cans", "COLLECT_ITEM", "fuel", 5)),
            rewardXp = 210, rewardCash = 300, rewardFactionId = "red_horizon", rewardReputation = 14
        ),
        LastDawnQuestDef(
            id = "df_03_infirmary_ready", category = LastDawnQuestCategory.SETTLEMENT_DEFENSE,
            titleAr = "تجهيز العيادة الطبية", titleEn = "Upgrade the Infirmary",
            descAr = "طوّر عيادة مستوطنة الفجر الجديد إلى المستوى 2 لحماية الناجين.",
            descEn = "Upgrade New Dawn's Infirmary to Level 2.",
            objectives = listOf(QuestObjectiveDef("o1", "طوّر العيادة", "Upgrade Infirmary", "UPGRADE_FACILITY", "infirmary", 2)),
            rewardXp = 220, rewardCash = 310, rewardFactionId = "dawnkeepers", rewardReputation = 16
        ),
        LastDawnQuestDef(
            id = "fc_03_syndicate_territory", category = LastDawnQuestCategory.FACTION,
            titleAr = "السيطرة على الميناء", titleEn = "Harbor Territory Push",
            descAr = "صفّ 10 زومبي لحسم السيطرة لصالح الأفق الأحمر في منطقة الميناء.",
            descEn = "Eliminate 10 infected to reinforce Red Horizon harbor control.",
            objectives = listOf(QuestObjectiveDef("o1", "صفّ 10 زومبي", "Kill 10 Zombies", "KILL_ZOMBIE", "ANY", 10)),
            rewardXp = 310, rewardCash = 450, rewardFactionId = "red_horizon", rewardReputation = 26, livingWorldFlag = "harbor_allied"
        ),
        LastDawnQuestDef(
            id = "fc_04_dawn_expansion", category = LastDawnQuestCategory.FACTION,
            titleAr = "توسيع نفوذ الفجر", titleEn = "Dawnkeepers Expansion",
            descAr = "اكتشف 6 مناطق على الأقل لتوحيد الوادي تحت راية الفجر الجديد.",
            descEn = "Complete your valley patrol by upgrading the Radio Tower to Lv.2.",
            objectives = listOf(QuestObjectiveDef("o1", "طوّر برج الراديو", "Upgrade Radio Tower", "UPGRADE_FACILITY", "radio", 2)),
            rewardXp = 330, rewardCash = 460, rewardFactionId = "dawnkeepers", rewardReputation = 24
        ),
        LastDawnQuestDef(
            id = "bh_02_valley_purge", category = LastDawnQuestCategory.BOSS_HUNT,
            titleAr = "مجزرة الزعماء", titleEn = "Valley Purge",
            descAr = "اقضِ على 20 زومبي داخل المناطق الخطرة لإضعاف موجات الهجوم.",
            descEn = "Eliminate 20 zombies across the valley to break outbreak density.",
            objectives = listOf(QuestObjectiveDef("o1", "صفّ 20 زومبي", "Kill 20 Zombies", "KILL_ZOMBIE", "ANY", 20)),
            rewardXp = 520, rewardCash = 750, rewardItems = mapOf("ammo" to 60, "medkit" to 2)
        )
    )

    fun questById(id: String): LastDawnQuestDef? = quests.firstOrNull { it.id == id }
    fun factionById(id: String): FactionDef? = factions.firstOrNull { it.id == id }
    fun companionById(id: String): CompanionDef? = companions.firstOrNull { it.id == id }
    fun npcById(id: String): NpcDef? = npcs.firstOrNull { it.id == id }
}
