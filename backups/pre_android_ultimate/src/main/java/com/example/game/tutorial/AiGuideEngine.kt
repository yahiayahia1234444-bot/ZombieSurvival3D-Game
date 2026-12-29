package com.example.game.tutorial

/**
 * Offline, zero-cost, context-aware Smart AI Guide engine.
 * Answers gameplay, weapons, backpack, shop, economy, zombies, multiplayer,
 * graphics, and account questions in Arabic & English with zero API keys.
 */
data class AiGuideMessage(
    val isUser: Boolean,
    val text: String
)

data class AiGuideQuickTopic(
    val id: String,
    val labelAr: String,
    val labelEn: String,
    val queryAr: String,
    val queryEn: String
)

object AiGuideEngine {
    val personaNameAr = "المرشد التكتيكي"
    val personaNameEn = "Tactical AI Guide"

    fun quickTopicsForStage(stage: TutorialStage): List<AiGuideQuickTopic> = when (stage) {
        TutorialStage.WELCOME_HOME -> listOf(
            AiGuideQuickTopic("goal", "فكرة اللعبة", "Game Goal", "ما هي فكرة اللعبة؟", "What is the goal?"),
            AiGuideQuickTopic("id", "Player ID", "Player ID", "ما أهمية Player ID؟", "Why is Player ID important?"),
            AiGuideQuickTopic("reward", "مكافأة التدريب", "Training Reward", "ما مكافأة التدريب؟", "What is the training reward?")
        )
        TutorialStage.CONTROLS_MOVEMENT -> listOf(
            AiGuideQuickTopic("move", "كيف أتحرك؟", "How to Move", "كيف أتحرك وأركض؟", "How do I move and sprint?"),
            AiGuideQuickTopic("cam", "الكاميرا", "Camera", "كيف أتحكم بالكاميرا؟", "How do I move the camera?")
        )
        TutorialStage.WEAPONS_COMBAT -> listOf(
            AiGuideQuickTopic("aim", "التصويب", "Aiming", "كيف أصيب الرأس؟", "How do I hit headshots?"),
            AiGuideQuickTopic("reload", "الذخيرة", "Ammo", "أين أجد الذخيرة؟", "Where do I get ammo?")
        )
        TutorialStage.BACKPACK_INVENTORY -> listOf(
            AiGuideQuickTopic("bag", "الحقيبة", "Backpack", "كيف أطوّر الحقيبة؟", "How do I upgrade my backpack?"),
            AiGuideQuickTopic("sort", "الترتيب والتكديس", "Sort & Stack", "كيف أرتّب وأكدّس العناصر؟", "How do sorting and stacking work?")
        )
        TutorialStage.SHOP_ECONOMY -> listOf(
            AiGuideQuickTopic("cash", "المال والجواهر", "Cash & Gems", "كيف أكسب المال والجواهر؟", "How do I earn Cash and Gems?"),
            AiGuideQuickTopic("buy", "شراء الأسلحة", "Buy Weapons", "ما أفضل سلاح أبدأ به؟", "What weapon should I buy first?")
        )
        TutorialStage.ZOMBIES_SURVIVAL -> listOf(
            AiGuideQuickTopic("zombie", "أنواع الزومبي", "Zombie Types", "ما أنواع الزومبي؟", "What zombie types exist?"),
            AiGuideQuickTopic("heal", "الصحة والطعام", "Health & Food", "كيف أعالج نفسي؟", "How do I heal and survive?")
        )
        TutorialStage.FRIENDS_MULTIPLAYER -> listOf(
            AiGuideQuickTopic("online", "الأصدقاء", "Friends", "كيف أضيف صديقاً؟", "How do I add a friend?"),
            AiGuideQuickTopic("pvp", "التعاوني و PvP", "Co-op & PvP", "كيف ألعب مع أصدقائي؟", "How do I play Co-op or PvP?")
        )
    }

    fun answer(query: String, currentStep: TutorialStepDef, isAr: Boolean): String {
        val q = query.trim().lowercase()
        if (q.isEmpty()) {
            return if (isAr) {
                "اسألني عن التحكم، الأسلحة، الحقيبة، المتجر، الزومبي، الأصدقاء، أو الرسومات!"
            } else {
                "Ask me about controls, weapons, backpack, shop, zombies, friends, or graphics!"
            }
        }

        fun hasAny(vararg words: String) = words.any { q.contains(it) }

        return when {
            hasAny("player id", "معرف", "معرّف", "حساب", "ربط", "account", "login", "link", "تسجيل") ->
                if (isAr) "معرّف اللاعب (Player ID) يضمن حفظ أموالك وجواهرك وحقيبتك ومراحل لعبك عند تسجيل الدخول أو ربط حساب Google أو Facebook أو Apple أو الانتقال لجهاز آخر."
                else "Your Player ID keeps your Cash, Gems, backpack, and stage progress safely synced across logins, Google/Facebook/Apple links, and device transfers."

            hasAny("مكافأ", "مكافا", "هدية", "reward", "bonus", "prize") ->
                if (isAr) "عند إكمال التدريب لأول مرة تحصل على +${TutorialRewards.REWARD_CASH}$ و +${TutorialRewards.REWARD_GEMS} جواهر مرة واحدة فقط. إعادة التدريب من الإعدادات للتعلم فقط بدون مكافأة مكررة."
                else "Completing onboarding for the first time awards +$${TutorialRewards.REWARD_CASH} Cash and +${TutorialRewards.REWARD_GEMS} Gems once. Replaying from Settings gives zero duplicate rewards."

            hasAny("حركة", "اتحرك", "أتحرك", "ركض", "قفز", "عصا", "move", "sprint", "jump", "joystick", "control", "تحكم") ->
                if (isAr) "استخدم عصا اليسار للتحرك، وادفعها بالكامل للأمام للركض التلقائي. زر القفز في اليمين يساعدك على تفادي هجمات الزومبي، ويمكنك تخصيص مواقع جميع الأزرار من أيقونة التعديل أثناء اللعب."
                else "Use the left joystick to move and push fully forward to auto-sprint. The right-side Jump button helps dodge attacks, and you can customize every HUD button layout in-game."

            hasAny("كاميرا", "تصويب", "رأس", "راس", "هيدشوت", "camera", "aim", "headshot", "shoot", "fire", "اطلاق", "إطلاق") ->
                if (isAr) "اسحب بإصبعك في المنطقة الفارغة من الشاشة لتدوير الكاميرا. وجّه المؤشر نحو رأس الزومبي لإصابة حرجة (Headshot) تسبب ضرراً أعلى وتظهر لك علامة ذهبية."
                else "Swipe anywhere in the open screen space to turn the camera. Aim at a zombie's head for bonus headshot damage and a golden hit marker."

            hasAny("ذخيرة", "تعبئة", "سلاح", "أسلحة", "اسلحة", "reload", "ammo", "weapon", "gun") ->
                if (isAr) "اضغط زر إعادة التعبئة لإعادة ملء المخزن. يمكنك جمع الذخيرة من الصناديق المضيئة أو تصنيعها في الحقيبة أو شرائها من المتجر. ابدأ بسلاح موثوق مثل Shotgun أو AK-47 عند جمع مال كافٍ."
                else "Tap Reload to refill your magazine. Loot ammo from glowing crates, craft it from materials, or buy it in the Shop. Upgrading early to a Shotgun or AK-47 boosts survival strongly."

            hasAny("حقيبة", "شنطة", "مخزون", "ترتيب", "تكديس", "سعة", "وزن", "backpack", "bag", "inventory", "sort", "stack", "weight") ->
                if (isAr) "افتح الحقيبة لإدارة الأسلحة والذخيرة والأدوية والطعام. يدعم النظام الترتيب التلقائي وتكديس العناصر وتقسيم الكميات والسحب والإفلات. ترقية مستوى الحقيبة تزيد السعة وتغيّر شكلها ثلاثي الأبعاد على ظهرك!"
                else "Open your Backpack to manage weapons, ammo, medkits, and food. It supports auto-sort, stacking, splitting, and drag-and-drop. Upgrading backpack tier expands capacity and updates the 3D pack on your back!"

            hasAny("متجر", "شراء", "سعر", "مال", "جواهر", "كاش", "اقتصاد", "shop", "buy", "cash", "gem", "money", "price", "upgrade", "ترقية") ->
                if (isAr) "اكسب المال والجواهر من قتل الزومبي وإنهاء المراحل والمكافأة اليومية وإكمال هذا التدريب. في المتجر يمكنك شراء أسلحة ودروع وحقائب جديدة وترقية معداتك."
                else "Earn Cash and Gems from defeating zombies, clearing stages, daily bonuses, and finishing this tutorial. Spend them in the Shop on stronger weapons, armor, and backpacks."

            hasAny("زومبي", "وحش", "بوس", "زعيم", "صحة", "علاج", "طعام", "ماء", "بقاء", "zombie", "boss", "health", "heal", "medkit", "food", "water", "survival") ->
                if (isAr) "تواجه أنواعاً متعددة مثل الزومبي العادي والسريع والعملاق والزعماء (Bosses). راقب شريط الصحة والطعام والماء باستمرار، واستخدم حقيبة الإسعافات أو حصص الطعام عند انخفاضها."
                else "You'll face walkers, runners, brutes, and stage Bosses. Keep an eye on your health, hunger, and thirst bars, and tap medkits or rations whenever they run low."

            hasAny("صديق", "أصدقاء", "اصدقاء", "أونلاين", "اونلاين", "دعوة", "تعاوني", "متعدد", "friend", "online", "invite", "coop", "co-op", "pvp", "multiplayer") ->
                if (isAr) "في تبويب الأونلاين يمكنك البحث عن اللاعبين بالاسم أو Player ID، إرسال وقبول طلبات الصداقة، دعوة أصدقائك لغرف التعاون (Co-op)، أو الدخول لمباريات PvP التنافسية."
                else "In the Online tab, search players by name or Player ID, manage friend requests, invite friends to Co-op rooms, or jump into competitive PvP matches."

            hasAny("جرافيكس", "رسوم", "أداء", "فريمات", "لاگ", "تقطيع", "ظلال", "انعكاس", "graphics", "fps", "lag", "shadow", "reflection", "ultra", "low") ->
                if (isAr) "من الإعدادات يمكنك اختيار الجودة: تلقائي، منخفضة، متوسطة، عالية، أو فائقة (Ultra)، مع التحكم المستقل في الظلال، الخامات، الإضاءة، الانعكاسات، الضباب، وتنعيم الحواف."
                else "In Settings, choose Auto, Low, Medium, High, or Ultra graphics, and fine-tune shadows, textures, lighting, reflections, fog, draw distance, and anti-aliasing independently."

            hasAny("اعادة", "إعادة", "تعليم", "تدريب", "مرشد", "replay", "tutorial", "guide", "skip", "تخطي") ->
                if (isAr) "التدريب يظهر تلقائياً للاعبين الجدد فقط ويختفي تماماً بعد الإكمال أو التخطي. يمكنك إعادته في أي وقت من الإعدادات عبر زر إعادة التدريب (بدون مكافأة مكررة)."
                else "The tutorial auto-starts only for new players and vanishes completely after completion or skip. You can replay it anytime from Settings (with zero extra reward)."

            else ->
                if (isAr) "في خطوتك الحالية (${currentStep.titleAr}): ${currentStep.instructionAr} — نصيحة: ${currentStep.hintAr}"
                else "For your current step (${currentStep.titleEn}): ${currentStep.instructionEn} — Tip: ${currentStep.hintEn}"
        }
    }
}
