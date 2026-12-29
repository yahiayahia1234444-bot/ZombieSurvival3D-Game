package com.example.game.tutorial

import com.example.game.model.PlayerProfile

/** Balanced one-time completion reward for new players (zero on replay). */
object TutorialRewards {
    const val REWARD_CASH = 500
    const val REWARD_GEMS = 10

    const val MARKER_DONE = "TUT:DONE"
    const val MARKER_SKIP = "TUT:SKIP"
    const val MARKER_REWARD = "TUT:REWARD_CLAIMED"
    const val MARKER_STEP_PREFIX = "TUT:STEP:"
}

enum class TutorialStage(
    val number: Int,
    val titleAr: String,
    val titleEn: String
) {
    WELCOME_HOME(1, "التعرّف على اللعبة", "Meet the Game"),
    CONTROLS_MOVEMENT(2, "التحكم والحركة", "Controls & Movement"),
    WEAPONS_COMBAT(3, "الأسلحة والقتال", "Weapons & Combat"),
    BACKPACK_INVENTORY(4, "الحقيبة والمخزون", "Backpack & Inventory"),
    SHOP_ECONOMY(5, "المتجر والاقتصاد", "Shop & Economy"),
    ZOMBIES_SURVIVAL(6, "الزومبي والبقاء", "Zombies & Survival"),
    FRIENDS_MULTIPLAYER(7, "الأصدقاء واللعب الجماعي", "Friends & Multiplayer")
}

enum class TutorialContext {
    HOME,
    IN_GAME,
    INVENTORY,
    SHOP,
    ONLINE,
    SETTINGS
}

enum class TutorialTargetKind {
    LOOT,
    WEAPON,
    ZOMBIE,
    OBJECTIVE
}

/** Real 3D world navigation target driven by live GameSimulation entities. */
data class TutorialWorldTarget(
    val x: Float,
    val z: Float,
    val kind: TutorialTargetKind,
    val labelAr: String,
    val labelEn: String
)

enum class TutorialActionType {
    CONFIRM_INTRO,
    MOVE_DISTANCE,
    TURN_CAMERA,
    SPRINT_OR_JUMP,
    FIRE_WEAPON,
    RELOAD_WEAPON,
    OPEN_BACKPACK,
    BAG_OR_LOOT_ACTION,
    KILL_ZOMBIE,
    OPEN_SHOP,
    OPEN_ONLINE
}

data class TutorialStepDef(
    val id: String,
    val index: Int,
    val stage: TutorialStage,
    val context: TutorialContext,
    val actionType: TutorialActionType,
    val highlightTag: String,
    val titleAr: String,
    val titleEn: String,
    val instructionAr: String,
    val instructionEn: String,
    val voiceAr: String,
    val voiceEn: String,
    val hintAr: String,
    val hintEn: String,
    val ctaAr: String? = null,
    val ctaEn: String? = null,
    val targetThreshold: Float = 1f,
    val navKind: TutorialTargetKind? = null
)

object TutorialCatalog {
    val steps: List<TutorialStepDef> = listOf(
        TutorialStepDef(
            id = "s1_home_overview",
            index = 0,
            stage = TutorialStage.WELCOME_HOME,
            context = TutorialContext.HOME,
            actionType = TutorialActionType.CONFIRM_INTRO,
            highlightTag = "play_button",
            titleAr = "أهلاً بك في منطقة النجاة!",
            titleEn = "Welcome to the Survival Zone!",
            instructionAr = "من هنا ترى زر اللعب، رصيد المال والجواهر، معرّف اللاعب (Player ID)، والقوائم الجانبية. اضغط التالي أو ابدأ التدريب لدخول ساحة المعركة!",
            instructionEn = "Here you see Play, your Cash & Gems, Player ID, and side tabs. Tap Next or Start Training to enter the battlefield!",
            voiceAr = "مرحباً بك في زومبي سيرفايفل ثري دي. أنا مرشدك الذكي وسأساعدك خطوة بخطوة لتصبح ناجياً محترفاً.",
            voiceEn = "Welcome to Zombie Survival 3D. I am your smart guide, and I will train you step by step to survive.",
            hintAr = "احفظ معرّف اللاعب (Player ID) دائماً — فهو يربط حسابك وتقدمك بأمان.",
            hintEn = "Always keep your Player ID handy — it links your account and progress safely.",
            ctaAr = "ادخل ساحة التدريب",
            ctaEn = "Enter Training"
        ),
        TutorialStepDef(
            id = "s2_move",
            index = 1,
            stage = TutorialStage.CONTROLS_MOVEMENT,
            context = TutorialContext.IN_GAME,
            actionType = TutorialActionType.MOVE_DISTANCE,
            highlightTag = "hud_joystick",
            titleAr = "التحرك نحو الهدف",
            titleEn = "Move Toward the Target",
            instructionAr = "استخدم عصا الحركة في اليسار للتحرك باتجاه السهم المضيء ثلاثي الأبعاد على الأرض.",
            instructionEn = "Use the left joystick to move along the glowing 3D arrow path on the ground.",
            voiceAr = "استخدم عصا الحركة في اليسار واتبع الأسهم المضيئة للوصول إلى الصندوق.",
            voiceEn = "Use the left joystick and follow the glowing ground arrows toward the crate.",
            hintAr = "دفع العصا للأمام بقوة يفعّل الركض السريع تلقائياً.",
            hintEn = "Pushing the joystick fully forward triggers automatic sprint.",
            targetThreshold = 2.4f,
            navKind = TutorialTargetKind.LOOT
        ),
        TutorialStepDef(
            id = "s2_look",
            index = 2,
            stage = TutorialStage.CONTROLS_MOVEMENT,
            context = TutorialContext.IN_GAME,
            actionType = TutorialActionType.TURN_CAMERA,
            highlightTag = "camera_drag",
            titleAr = "التحكم بالكاميرا",
            titleEn = "Look Around & Aim",
            instructionAr = "اسحب بإصبعك في المنطقة الحرة من الشاشة لتدوير الكاميرا ومسح محيطك.",
            instructionEn = "Drag across the open screen area to rotate the camera and scan your surroundings.",
            voiceAr = "اسحب إصبعك في الشاشة لتدوير الكاميرا ومراقبة الزومبي من حولك.",
            voiceEn = "Swipe on the screen to rotate your camera and spot nearby zombies.",
            hintAr = "يمكنك تعديل حساسية الكاميرا من الإعدادات في أي وقت.",
            hintEn = "You can adjust camera sensitivity anytime in Settings.",
            targetThreshold = 28f
        ),
        TutorialStepDef(
            id = "s2_sprint_jump",
            index = 3,
            stage = TutorialStage.CONTROLS_MOVEMENT,
            context = TutorialContext.IN_GAME,
            actionType = TutorialActionType.SPRINT_OR_JUMP,
            highlightTag = "hud_jump_button",
            titleAr = "الركض والقفز",
            titleEn = "Sprint & Jump",
            instructionAr = "جرّب الضغط على زر الركض أو القفز لتفادي الهجمات السريعة.",
            instructionEn = "Tap Sprint or Jump to dodge fast zombie attacks.",
            voiceAr = "ممتاز! الآن اضغط على زر الركض أو القفز للتنقل بسرعة.",
            voiceEn = "Great! Now tap Sprint or Jump to move quickly.",
            hintAr = "القفز أثناء الركض يمنحك مسافة هروب أفضل.",
            hintEn = "Jumping while sprinting gives you better escape distance."
        ),
        TutorialStepDef(
            id = "s3_fire",
            index = 4,
            stage = TutorialStage.WEAPONS_COMBAT,
            context = TutorialContext.IN_GAME,
            actionType = TutorialActionType.FIRE_WEAPON,
            highlightTag = "hud_fire_button",
            titleAr = "إطلاق النار والقتال",
            titleEn = "Aim & Fire",
            instructionAr = "وجّه التصويب نحو الزومبي المعلّم بحلقة حمراء مضيئة ثم اضغط زر الإطلاق.",
            instructionEn = "Aim toward the zombie marked by the glowing red beacon, then press Fire.",
            voiceAr = "الآن وجّه سلاحك نحو الزومبي المضيء واضغط زر إطلاق النار.",
            voiceEn = "Now aim at the highlighted zombie and press the fire button.",
            hintAr = "إصابات الرأس (Headshots) تسبب ضرراً مضاعفاً!",
            hintEn = "Headshots deal bonus critical damage!",
            navKind = TutorialTargetKind.ZOMBIE
        ),
        TutorialStepDef(
            id = "s3_reload",
            index = 5,
            stage = TutorialStage.WEAPONS_COMBAT,
            context = TutorialContext.IN_GAME,
            actionType = TutorialActionType.RELOAD_WEAPON,
            highlightTag = "hud_reload_button",
            titleAr = "إعادة التعبئة والذخيرة",
            titleEn = "Reload & Ammo",
            instructionAr = "اضغط زر إعادة التعبئة لتعبئة مخزن سلاحك قبل أن ينفد في وسط القتال.",
            instructionEn = "Tap the Reload button to refill your magazine before running dry mid-fight.",
            voiceAr = "اضغط زر إعادة التعبئة دائماً بعد الاشتباكات لتكون جاهزاً للقتال.",
            voiceEn = "Always tap Reload after skirmishes so you stay ready for combat.",
            hintAr = "يمكنك تبديل السلاح بسرعة من خانتَي الأسلحة في الأسفل.",
            hintEn = "Quickly swap weapons using the two weapon slots at the bottom."
        ),
        TutorialStepDef(
            id = "s4_open_bag",
            index = 6,
            stage = TutorialStage.BACKPACK_INVENTORY,
            context = TutorialContext.IN_GAME,
            actionType = TutorialActionType.OPEN_BACKPACK,
            highlightTag = "hud_bag_button",
            titleAr = "فتح الحقيبة التكتيكية",
            titleEn = "Open Your Backpack",
            instructionAr = "اضغط على أيقونة الحقيبة لاستعراض السلاح والذخيرة والأدوية والطعام والسعة المتاحة.",
            instructionEn = "Tap the Backpack icon to inspect weapons, ammo, medkits, food, and capacity.",
            voiceAr = "افتح حقيبتك الآن لتتعرف على تنظيم العناصر والسعة المتاحة.",
            voiceEn = "Open your backpack now to check items, stacking, and capacity.",
            hintAr = "ترقية الحقيبة تزيد السعة وتغيّر شكلها ثلاثي الأبعاد على ظهر شخصيتك!",
            hintEn = "Upgrading your backpack expands capacity and changes the 3D pack on your back!",
            ctaAr = "افتح الحقيبة",
            ctaEn = "Open Bag"
        ),
        TutorialStepDef(
            id = "s4_bag_action",
            index = 7,
            stage = TutorialStage.BACKPACK_INVENTORY,
            context = TutorialContext.INVENTORY,
            actionType = TutorialActionType.BAG_OR_LOOT_ACTION,
            highlightTag = "sort_inventory_button",
            titleAr = "تنظيم واستخدام العناصر",
            titleEn = "Organize & Use Items",
            instructionAr = "اضغط زر الترتيب التلقائي أو استخدم علاجاً/طعاماً أو اجمع صندوق موارد من الخريطة.",
            instructionEn = "Tap Auto-Sort, use a medkit/food item, or collect a loot crate on the map.",
            voiceAr = "رتّب حقيبتك تلقائياً أو استخدم أحد الموارد لتبقى جاهزاً دائماً.",
            voiceEn = "Auto-sort your inventory or use a supply item to stay survival-ready.",
            hintAr = "تكديس العناصر المتشابهة يحافظ على الخانات للأسلحة والموارد النادرة.",
            hintEn = "Stacking similar items saves slots for rare gear and weapons."
        ),
        TutorialStepDef(
            id = "s5_open_shop",
            index = 8,
            stage = TutorialStage.SHOP_ECONOMY,
            context = TutorialContext.SHOP,
            actionType = TutorialActionType.OPEN_SHOP,
            highlightTag = "tab_shop",
            titleAr = "المتجر والأسلحة والترقيات",
            titleEn = "Shop, Weapons & Upgrades",
            instructionAr = "انتقل إلى تبويب المتجر لاستعراض الأسلحة والدروع والحقائب وأسعارها بالمال والجواهر.",
            instructionEn = "Open the Shop tab to explore weapons, armor, backpacks, and Cash/Gem prices.",
            voiceAr = "افتح المتجر لتتعرّف على الأسلحة والترقيات وكيفية إنفاق المال والجواهر.",
            voiceEn = "Open the Shop to browse weapons, upgrades, and Cash or Gem pricing.",
            hintAr = "إكمال المراحل والقتال يمنحك المال والجواهر لفتح معدات أقوى.",
            hintEn = "Clearing stages earns Cash and Gems to unlock stronger gear.",
            ctaAr = "افتح المتجر",
            ctaEn = "Open Shop"
        ),
        TutorialStepDef(
            id = "s6_defeat_zombie",
            index = 9,
            stage = TutorialStage.ZOMBIES_SURVIVAL,
            context = TutorialContext.IN_GAME,
            actionType = TutorialActionType.KILL_ZOMBIE,
            highlightTag = "hud_fire_button",
            titleAr = "اقضِ على زومبي!",
            titleEn = "Eliminate a Zombie!",
            instructionAr = "اقضِ على زومبي واحد في الساحة لإتقان البقاء ومراقبة صحتك وهدف المرحلة.",
            instructionEn = "Defeat one zombie in the arena to master survival, health, and stage objectives.",
            voiceAr = "حان وقت الاختبار الحقيقي! اقضِ على زومبي واحد مع مراقبة صحتك.",
            voiceEn = "Time for the real test! Take down one zombie while watching your health.",
            hintAr = "انتبه لمؤشر الصحة والماء والطعام أعلى الشاشة واستخدم الإسعافات عند الحاجة.",
            hintEn = "Watch your health, thirst, and hunger bars and use medkits when low.",
            navKind = TutorialTargetKind.ZOMBIE
        ),
        TutorialStepDef(
            id = "s7_open_online",
            index = 10,
            stage = TutorialStage.FRIENDS_MULTIPLAYER,
            context = TutorialContext.ONLINE,
            actionType = TutorialActionType.OPEN_ONLINE,
            highlightTag = "tab_online",
            titleAr = "الأصدقاء واللعب الجماعي",
            titleEn = "Friends & Multiplayer",
            instructionAr = "افتح تبويب الأونلاين للبحث عن اللاعبين، إضافة الأصدقاء، إرسال الدعوات، ولعب التعاوني أو PvP.",
            instructionEn = "Open the Online tab to search players, manage friends, send invites, and play Co-op or PvP.",
            voiceAr = "الخطوة الأخيرة! افتح قسم الأونلاين للعب مع أصدقائك أو منافسة لاعبين آخرين.",
            voiceEn = "Final step! Open the Online tab to team up with friends or battle other survivors.",
            hintAr = "مكافأتك الترحيبية بانتظارك فور إنهاء هذه الخطوة!",
            hintEn = "Your welcome reward is waiting right after you finish this step!",
            ctaAr = "افتح الأونلاين",
            ctaEn = "Open Online"
        )
    )

    val totalSteps: Int get() = steps.size

    fun stepAt(index: Int): TutorialStepDef = steps[index.coerceIn(0, steps.lastIndex)]
}

/** Persistent tutorial progress state held by GameViewModel & saved locally + server + Firestore opLog. */
data class TutorialProgressState(
    val active: Boolean = false,
    val welcomeVisible: Boolean = false,
    val completionVisible: Boolean = false,
    val completionGrantedReward: Boolean = false,
    val currentStepIndex: Int = 0,
    val completed: Boolean = false,
    val skipped: Boolean = false,
    val rewardClaimed: Boolean = false,
    val isReplayMode: Boolean = false,
    val voiceEnabled: Boolean = true,
    val currentStepProgress: Float = 0f,
    val currentStepReady: Boolean = false
) {
    val currentStep: TutorialStepDef
        get() = TutorialCatalog.stepAt(currentStepIndex)

    val progressFraction: Float
        get() = if (completed || skipped) 1f else {
            ((currentStepIndex.toFloat() + currentStepProgress.coerceIn(0f, 1f)) / TutorialCatalog.totalSteps.toFloat())
                .coerceIn(0f, 1f)
        }

    val progressPercent: Int get() = (progressFraction * 100f).toInt().coerceIn(0, 100)
}

/**
 * Pure-Kotlin persistence & gating rules so tutorial progress survives restarts,
 * logout/login, and cross-device merges WITHOUT altering deployed Firestore rules.
 *
 * Uses the already-whitelisted `operationLog` field on `/players/{userId}` with compact `TUT:*` markers.
 */
object TutorialPersistence {
    /**
     * Existing/veteran accounts must NEVER be forced into the new-player tutorial.
     * They can still launch Replay Tutorial manually from Settings (zero reward).
     */
    fun isVeteranProfile(profile: PlayerProfile): Boolean {
        return profile.highestStage > 1 ||
            profile.clearedStages.isNotEmpty() ||
            profile.totalKills > 0 ||
            profile.ownedWeapons.size > 1 ||
            profile.ownedEquipment.isNotEmpty() ||
            profile.backpackTier > 1
    }

    fun shouldAutoStart(profile: PlayerProfile, state: TutorialProgressState): Boolean {
        if (state.completed || state.skipped || state.rewardClaimed) return false
        if (hasDoneOrSkipMarker(profile.operationLog)) return false
        if (isVeteranProfile(profile)) return false
        return true
    }

    fun hasDoneOrSkipMarker(log: List<String>): Boolean {
        return log.any { it == TutorialRewards.MARKER_DONE || it == TutorialRewards.MARKER_SKIP || it == TutorialRewards.MARKER_REWARD }
    }

    fun hasRewardMarker(log: List<String>): Boolean {
        return log.any { it == TutorialRewards.MARKER_REWARD }
    }

    fun extractStepFromLog(log: List<String>): Int {
        var best = 0
        for (entry in log) {
            if (entry.startsWith(TutorialRewards.MARKER_STEP_PREFIX)) {
                val n = entry.removePrefix(TutorialRewards.MARKER_STEP_PREFIX).toIntOrNull()
                if (n != null && n > best) best = n
            }
        }
        return best.coerceIn(0, TutorialCatalog.steps.lastIndex)
    }

    /**
     * Compactly updates `operationLog` while strictly respecting Firestore's 50-entry cap
     * by replacing prior `TUT:STEP:*` markers in place.
     */
    fun applyMarkersToOperationLog(
        existingLog: List<String>,
        stepIndex: Int,
        completed: Boolean,
        skipped: Boolean,
        rewardClaimed: Boolean
    ): List<String> {
        val cleaned = existingLog.filterNot { it.startsWith(TutorialRewards.MARKER_STEP_PREFIX) }.toMutableList()
        if (completed) {
            if (!cleaned.contains(TutorialRewards.MARKER_DONE)) cleaned.add(TutorialRewards.MARKER_DONE)
        } else if (skipped) {
            if (!cleaned.contains(TutorialRewards.MARKER_SKIP)) cleaned.add(TutorialRewards.MARKER_SKIP)
        } else if (stepIndex > 0) {
            cleaned.add("${TutorialRewards.MARKER_STEP_PREFIX}${stepIndex.coerceIn(0, TutorialCatalog.steps.lastIndex)}")
        }
        if (rewardClaimed && !cleaned.contains(TutorialRewards.MARKER_REWARD)) {
            cleaned.add(TutorialRewards.MARKER_REWARD)
        }
        // Keep newest entries, always retaining permanent tutorial markers at the tail.
        return if (cleaned.size <= 50) cleaned else cleaned.takeLast(50)
    }

    /** Merges local, cloud opLog, and server tutorial flags monotonically (never loses completion or reward claim). */
    fun mergeState(
        local: TutorialProgressState,
        cloudOpLog: List<String>,
        serverStep: Int = 0,
        serverCompleted: Boolean = false,
        serverSkipped: Boolean = false,
        serverRewardClaimed: Boolean = false
    ): TutorialProgressState {
        val cloudDone = cloudOpLog.contains(TutorialRewards.MARKER_DONE)
        val cloudSkip = cloudOpLog.contains(TutorialRewards.MARKER_SKIP)
        val cloudReward = cloudOpLog.contains(TutorialRewards.MARKER_REWARD)
        val cloudStep = extractStepFromLog(cloudOpLog)

        val mergedCompleted = local.completed || cloudDone || serverCompleted
        val mergedSkipped = local.skipped || cloudSkip || serverSkipped
        val mergedReward = local.rewardClaimed || cloudReward || serverRewardClaimed
        val mergedStep = maxOf(local.currentStepIndex, cloudStep, serverStep)
            .coerceIn(0, TutorialCatalog.steps.lastIndex)

        val stillActive = if ((mergedCompleted || mergedSkipped) && !local.isReplayMode) false else local.active
        val showWelcome = if ((mergedCompleted || mergedSkipped) && !local.isReplayMode) false else local.welcomeVisible

        return local.copy(
            currentStepIndex = mergedStep,
            completed = mergedCompleted,
            skipped = mergedSkipped,
            rewardClaimed = mergedReward,
            active = stillActive,
            welcomeVisible = showWelcome
        )
    }
}
