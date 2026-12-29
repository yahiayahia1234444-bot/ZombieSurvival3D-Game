package com.example.game.guide

import com.example.game.model.CraftRecipeId
import com.example.game.model.GameCatalog
import com.example.game.model.WeaponId
import com.example.game.tutorial.TutorialRewards
import kotlin.math.roundToInt

/**
 * Rich offline-first, context-aware Smart AI Guide engine for Zombie Survival 3D.
 * Pure Kotlin (zero Android dependencies) so all intents, live context reads,
 * language auto-detection, and mood transitions are 100% JVM unit-testable.
 */
object SmartAiGuideEngine {
    const val NAME_AR = "المرشد الذكي التكتيكي"
    const val NAME_EN = "Tactical AI Guide"

    private val arabicRegex = Regex("[\\u0600-\\u06FF]")
    private val arabicDiacriticsRegex = Regex("[\\u064B-\\u065F\\u0670\\u0640]")

    /** Normalizes Arabic diacritics (e.g. مرحباً -> مرحبا), hamzas, and whitespace for reliable STT matching. */
    fun normalizeForMatch(raw: String): String = raw
        .trim()
        .lowercase()
        .replace(arabicDiacriticsRegex, "")
        .replace('أ', 'ا')
        .replace('إ', 'ا')
        .replace('آ', 'ا')
        .replace('ى', 'ي')
        .replace('ة', 'ه')
        .replace(Regex("[!?,.;:،؟]+"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()

    /** Returns true when a transcript is clearly an English greeting even if transcribed phonetically in Arabic. */
    fun isEnglishGreetingTranscript(normalized: String): Boolean {
        val enWords = setOf("hello", "hi", "hey", "hi there", "hello guide", "good morning", "good evening", "هلو", "هيلو", "هاي", "هلاو")
        return normalized in enWords ||
            normalized.startsWith("hello ") ||
            normalized.startsWith("hi ") ||
            normalized.startsWith("hey ")
    }

    /** Returns true when a transcript is a direct Arabic greeting. */
    fun isArabicGreetingTranscript(normalized: String): Boolean {
        val arWords = setOf(
            "مرحبا", "اهلا", "اهلين", "اهلا وسهلا", "هلا", "سلام", "السلام عليكم",
            "سلام عليكم", "يا مرشد", "مرشد", "صباح الخير", "مساء الخير", "مراحب", "مرحبتين"
        )
        return normalized in arWords ||
            normalized.startsWith("مرحبا ") ||
            normalized.startsWith("اهلا ") ||
            normalized.startsWith("السلام عليكم")
    }

    /** Returns true when a transcript is clearly a French greeting or question. */
    fun isFrenchTranscript(raw: String): Boolean {
        val trimmed = raw.trim().lowercase()
        if (trimmed.isEmpty()) return false
        val frMarks = charArrayOf('é', 'è', 'ê', 'ë', 'à', 'â', 'ç', 'ù', 'û', 'ô', 'î', 'ï', 'œ')
        if (trimmed.any { it in frMarks }) return true
        val norm = normalizeForMatch(trimmed)
        val frWords = setOf(
            "bonjour", "salut", "coucou", "bonsoir", "merci", "comment", "arme", "armes",
            "sac", "boutique", "salle", "salon", "amis", "mission", "missions", "aide",
            "sante", "munition", "munitions", "recharger", "meteo", "pluie", "nuit", "voiture",
            "abri", "base", "equipe", "zombie", "zombies", "boss"
        )
        val tokens = norm.split(' ')
        return tokens.any { it in frWords }
    }

    /** Resolves reply language code ("AR", "FR", "EN"): explicit pref wins; AUTO gives speaker priority over device/UI language. */
    fun resolveLangCode(query: String, langPref: AiGuideLang, fallbackLang: String = "AR"): String = when (langPref) {
        AiGuideLang.AR -> "AR"
        AiGuideLang.FR -> "FR"
        AiGuideLang.EN -> "EN"
        AiGuideLang.AUTO -> {
            val trimmed = query.trim()
            val norm = normalizeForMatch(trimmed)
            when {
                trimmed.isEmpty() -> fallbackLang.uppercase().takeIf { it in setOf("AR", "FR", "EN") } ?: "AR"
                isEnglishGreetingTranscript(norm) -> "EN"
                isArabicGreetingTranscript(norm) -> "AR"
                arabicRegex.containsMatchIn(trimmed) -> "AR"
                isFrenchTranscript(trimmed) -> "FR"
                trimmed.any { it in 'a'..'z' || it in 'A'..'Z' } -> "EN"
                else -> fallbackLang.uppercase().takeIf { it in setOf("AR", "FR", "EN") } ?: "AR"
            }
        }
    }

    /** Resolves reply language: explicit AR/EN wins; AUTO detects spoken/typed script & phonetic greetings. */
    fun resolveIsAr(query: String, langPref: AiGuideLang, gameIsAr: Boolean): Boolean =
        resolveLangCode(query, langPref, if (gameIsAr) "AR" else "EN") == "AR"

    /** Picks the most meaningful transcript among SpeechRecognizer alternative hypotheses. */
    fun selectBestTranscript(candidates: List<String>): String {
        val clean = candidates.map { it.trim() }.filter { it.isNotEmpty() }
        if (clean.isEmpty()) return ""
        clean.firstOrNull {
            val n = normalizeForMatch(it)
            isEnglishGreetingTranscript(n) || isArabicGreetingTranscript(n) || isFrenchTranscript(it)
        }?.let { return it }
        return clean.first()
    }

    /** Trilingual offline brain (AR / FR / EN) connected to real live game state telemetry. */
    fun answerTrilingual(query: String, ctx: AiGuideLiveContext, langCode: String): AiGuideReply {
        val code = langCode.uppercase()
        if (code == "AR" || code == "EN") {
            val isAr = code == "AR"
            val q = normalizeForMatch(query)
            if (q.contains("غرف") || q.contains("لوبي") || q.contains("اونلاين") || q.contains("صديق") || q.contains("دعو") || q.contains("room") || q.contains("lobby") || q.contains("invite") || q.contains("pvp")) {
                val txt = if (isAr) {
                    "🌐 افتح شاشة «أونلاين» لاستعراض الغرف العامة المباشرة، أو إنشاء غرفة PVP (1v1 حتى 4v4) أو Co-op عامة أو خاصة برمز PIN أو بدعوة فقط، وتبديل الفرق قبل بدء المباراة."
                } else {
                    "🌐 Open Online to browse live public rooms, create public/private PIN/invite-only PVP (1v1–4v4) or Co-op rooms, invite friends, and switch teams before starting."
                }
                return AiGuideReply(text = txt, mood = AiGuideMood.TIP, source = AiGuideSource.OFFLINE, suggestedTopics = contextualQuickTopics(ctx))
            }
            if (q.contains("طقس") || q.contains("مطر") || q.contains("ليل") || q.contains("نهار") || q.contains("weather") || q.contains("rain") || q.contains("storm") || q.contains("night")) {
                val txt = if (isAr) {
                    "🌦️ يمكنك ضبط الطقس (تلقائي، صافي، مطر، ضباب، عاصفة) ودورة الليل والنهار من الإعدادات، مع قنوات صوت مستقلة (SFX / Ambient / VoiceAI)."
                } else {
                    "🌦️ Configure Weather (Auto, Clear, Rain, Fog, Storm) and Day/Night in Settings, with 3 independent audio channels (SFX / Ambient / VoiceAI)."
                }
                return AiGuideReply(text = txt, mood = AiGuideMood.TIP, source = AiGuideSource.OFFLINE, suggestedTopics = contextualQuickTopics(ctx))
            }
            if (q.contains("ماوي") || q.contains("مأوى") || q.contains("قاعد") || q.contains("shelter") || q.contains("base")) {
                val txt = if (isAr) {
                    "🏠 افتح قسم المأوى/القاعدة لترقية الغرف والمستودعات والاستفادة من الموارد التي تجمعها من المراحل."
                } else {
                    "🏠 Open Shelter/Base upgrades to spend scavenged resources and boost your survival capacity across the 8 chapters."
                }
                return AiGuideReply(text = txt, mood = AiGuideMood.TIP, source = AiGuideSource.OFFLINE, suggestedTopics = contextualQuickTopics(ctx))
            }
            return answer(query, ctx, isAr)
        }

        // French offline brain connected to real live context
        val fq = normalizeForMatch(query)
        val (frText, frMood) = when {
            fq.contains("arme") || fq.contains("munition") || fq.contains("recharg") ->
                "🔫 Arme active : ${ctx.equippedWeapon.nameEn} (${ctx.ammoInMag}/${ctx.ammoMaxMag}, réserve ${ctx.ammoReserve}). Touchez la barre d'armes pour échanger avec votre arme secondaire dans le dos !" to (if (ctx.isLowAmmo) AiGuideMood.ALERT else AiGuideMood.SPEAKING)
            fq.contains("sac") || fq.contains("soin") || fq.contains("sante") || fq.contains("nourrit") || fq.contains("eau") ->
                "🎒 Sac : ${ctx.medkits} kits de soin • Faim ${ctx.hunger}% • Soif ${ctx.thirst}% • Énergie/PV ${ctx.hp}/${ctx.maxHp}. Ouvrez le sac pour utiliser vos objets ou fabriquer des munitions." to (if (ctx.isLowHp) AiGuideMood.ALERT else AiGuideMood.SPEAKING)
            fq.contains("boutique") || fq.contains("acheter") || fq.contains("argent") ->
                "🛒 Solde actuel : $${ctx.cash} et ${ctx.gems} gemmes. Ouvrez la Boutique pour débloquer et améliorer vos armes et équipements." to AiGuideMood.HAPPY
            fq.contains("salle") || fq.contains("salon") || fq.contains("lobby") || fq.contains("ami") || fq.contains("pvp") || fq.contains("coop") ->
                "🌐 Ouvrez En ligne pour parcourir les salles publiques en direct, créer une salle privée avec code PIN ou sur invitation, changer d'équipe (A/B) et jouer en PVP (1v1 à 4v4) ou Co-op." to AiGuideMood.TIP
            fq.contains("meteo") || fq.contains("pluie") || fq.contains("nuit") ->
                "🌦️ Réglez la météo (Auto, Clair, Pluie, Brouillard, Orage) et le cycle jour/nuit dans les Paramètres, ainsi que les 3 canaux audio (SFX, Ambient, VoiceAI)." to AiGuideMood.TIP
            fq.contains("boss") || fq.contains("zombie") ->
                if (ctx.bossActive) {
                    "⚠️ Alerte Boss : ${ctx.bossNameEn} (${ctx.bossHp}/${ctx.bossMaxHp} PV). Gardez vos distances, visez la tête et utilisez vos kits de soin !" to AiGuideMood.ALERT
                } else {
                    "🧟 Utilisez le mouvement continu, le tir à la tête et votre arme secondaire pour gérer les zombies normaux, rapides, lourds et à distance." to AiGuideMood.TIP
                }
            fq.contains("bonjour") || fq.contains("salut") || fq.contains("bonsoir") || fq.contains("coucou") ->
                "Bonjour ${ctx.playerName} ! Comment puis-je vous aider ? Étape ${ctx.stage} (${ctx.zoneNameEn}) • PV ${ctx.hp}/${ctx.maxHp} • $${ctx.cash}." to AiGuideMood.HAPPY
            fq.contains("merci") ->
                "Avec plaisir ! Je reste prêt à vous guider à tout moment." to AiGuideMood.HAPPY
            else ->
                "📊 Étape ${ctx.stage} (${ctx.zoneNameEn}) • PV ${ctx.hp}/${ctx.maxHp} • $${ctx.cash}. Demandez-moi des conseils sur les armes, le sac, la boutique, les salles PVP/Co-op, la météo ou les missions !" to AiGuideMood.TIP
        }
        return AiGuideReply(text = frText, mood = frMood, source = AiGuideSource.OFFLINE, suggestedTopics = contextualQuickTopics(ctx))
    }

    /** Short tactical welcome message referencing real player state (never generic filler). */
    fun welcomeMessage(ctx: AiGuideLiveContext, isAr: Boolean): AiGuideReply {
        val mood = when {
            ctx.isLowHp || ctx.isLowAmmo || ctx.bossActive -> AiGuideMood.ALERT
            else -> AiGuideMood.HAPPY
        }
        val text = if (isAr) {
            buildString {
                append("أهلاً ${ctx.playerName}! ")
                if (ctx.inMatch) {
                    append("أنت الآن في المرحلة ${ctx.stage} (${ctx.zoneNameAr}) — الموجة ${ctx.wave}/${ctx.totalWaves}. ")
                    if (ctx.bossActive) append("تحذير: الزعيم ${ctx.bossNameAr} نشط (${ctx.bossHp}/${ctx.bossMaxHp} HP)! ")
                    else if (ctx.isLowHp) append("تنبيه: صحتك منخفضة (${ctx.hp}/${ctx.maxHp})، استخدم علاجاً فوراً! ")
                    else if (ctx.isLowAmmo) append("تنبيه: ذخيرة ${ctx.equippedWeapon.nameAr} نفدت، بدّل سلاحك أو التقط ذخيرة! ")
                } else {
                    append("تقدمك الحالي: المرحلة ${ctx.stage} (${ctx.zoneNameAr}) • المال $${ctx.cash} • الجواهر ${ctx.gems}. ")
                }
                append("اسألني بالكتابة أو الصوت عن الأسلحة، الزومبي، الحقيبة، المتجر، المهام، أو استراتيجية مرحلتك.")
            }
        } else {
            buildString {
                append("Hey ${ctx.playerName}! ")
                if (ctx.inMatch) {
                    append("You're in Stage ${ctx.stage} (${ctx.zoneNameEn}) — Wave ${ctx.wave}/${ctx.totalWaves}. ")
                    if (ctx.bossActive) append("Alert: Boss ${ctx.bossNameEn} is active (${ctx.bossHp}/${ctx.bossMaxHp} HP)! ")
                    else if (ctx.isLowHp) append("Warning: HP is low (${ctx.hp}/${ctx.maxHp}), heal right away! ")
                    else if (ctx.isLowAmmo) append("Warning: ${ctx.equippedWeapon.nameEn} is out of ammo — switch weapons or loot crates! ")
                } else {
                    append("Progress: Stage ${ctx.stage} (${ctx.zoneNameEn}) • Cash $${ctx.cash} • Gems ${ctx.gems}. ")
                }
                append("Ask by typing or voice about weapons, zombies, backpack, shop, quests, or stage tactics.")
            }
        }
        return AiGuideReply(
            text = text,
            mood = mood,
            source = AiGuideSource.OFFLINE,
            suggestedTopics = contextualQuickTopics(ctx)
        )
    }

    /** Dynamic suggestion chips prioritized by the player's actual live state. */
    fun contextualQuickTopics(ctx: AiGuideLiveContext): List<AiGuideQuickTopic> {
        val list = mutableListOf<AiGuideQuickTopic>()
        if (ctx.bossActive) {
            list += AiGuideQuickTopic("boss", "خطة الزعيم", "Boss Tactics", "كيف أهزم الزعيم الحالي؟", "How do I beat the current boss?", urgent = true)
        }
        if (ctx.isLowHp) {
            list += AiGuideQuickTopic("heal_now", "علاج فوري", "Heal Now", "كيف أعالج نفسي بسرعة؟", "How do I heal quickly?", urgent = true)
        }
        if (ctx.isLowAmmo) {
            list += AiGuideQuickTopic("ammo_now", "نفاد الذخيرة", "Need Ammo", "ذخيرتي نفدت ماذا أفعل؟", "I am out of ammo, what now?", urgent = true)
        }
        if (ctx.isBagNearlyFull) {
            list += AiGuideQuickTopic("bag_full", "تنظيف الحقيبة", "Free Bag Space", "حقيبتي ممتلئة كيف أفرغها؟", "My backpack is full, how do I free space?", urgent = true)
        }
        list += AiGuideQuickTopic("status", "ملخص حالتي", "My Status", "ما هو وضعي الحالي؟", "What is my current status?")
        list += AiGuideQuickTopic("stage", "نصيحة المرحلة ${ctx.stage}", "Stage ${ctx.stage} Tip", "أعطني خطة للمرحلة ${ctx.stage}", "Give me a plan for Stage ${ctx.stage}")
        list += AiGuideQuickTopic("weapons", "سلاحي والأفضل", "My Weapon", "ما رأيك في سلاحي وماذا أشتري؟", "How is my weapon and what should I buy?")
        list += AiGuideQuickTopic("zombies", "الزومبي والزعماء", "Zombies", "ما أنواع الزومبي ونقاط ضعفهم؟", "What zombie types and weaknesses exist?")
        list += AiGuideQuickTopic("bag", "الحقيبة والصناعة", "Bag & Craft", "كيف أرتب وأصنّع في الحقيبة؟", "How do backpack sorting and crafting work?")
        list += AiGuideQuickTopic("shop", "المتجر والمال", "Shop & Cash", "ماذا يمكنني شراؤه الآن؟", "What can I afford in the shop right now?")
        list += AiGuideQuickTopic("controls", "التحكم والتصويب", "Controls", "كيف أتقن التحكم والهيدشوت؟", "How do I master controls and headshots?")
        return list.take(6)
    }

    /** Answers a player question using live game state + domain knowledge base (instant & offline). */
    fun answer(query: String, ctx: AiGuideLiveContext, isAr: Boolean): AiGuideReply {
        val q = normalizeForMatch(query)
        if (q.isEmpty()) return welcomeMessage(ctx, isAr)

        fun has(vararg terms: String): Boolean = terms.any { q.contains(normalizeForMatch(it)) }

        val reply: Pair<String, AiGuideMood> = when {
            // 1. Live Status / Summary
            has("وضعي", "حالتي", "تقرير", "ملخص", "احصائ", "إحصائ", "status", "summary", "stats", "my info", "how am i") -> {
                statusReply(ctx, isAr) to if (ctx.isLowHp || ctx.isLowAmmo) AiGuideMood.ALERT else AiGuideMood.SPEAKING
            }

            // 2. Boss fight / specific stage strategy
            has("زعيم", "بوس", "boss", "خطة", "استراتيج", "plan", "strategy", "next", "المرحلة", "مرحله", "مرحلة", "stage", "مهمه", "مهمة", "مهام", "quest", "mission", "objective", "ماذا أفعل", "ماذا افعل", "what should i do", "help") -> {
                if (has("مهم", "quest", "mission", "objective") && !ctx.bossActive) {
                    questAndStageReply(ctx, isAr) to AiGuideMood.TIP
                } else {
                    stageAndBossReply(ctx, isAr) to if (ctx.bossActive || ctx.isStageBossBlocked) AiGuideMood.ALERT else AiGuideMood.TIP
                }
            }

            // 3. Survival / HP / Medkits / Food / Water
            has("صحة", "صحتي", "علاج", "دم", "اسعاف", "إسعاف", "طعام", "أكل", "اكل", "جوع", "ماء", "عطش", "بقاء", "health", "heal", "hp", "medkit", "food", "hunger", "water", "thirst", "survive", "survival") -> {
                survivalReply(ctx, isAr) to if (ctx.isLowHp || ctx.hunger < 35 || ctx.thirst < 35) AiGuideMood.ALERT else AiGuideMood.SPEAKING
            }

            // 4. Weapons / Ammo / Upgrades
            has("سلاح", "أسلح", "اسلح", "مسدس", "رشاش", "شوت", "قناص", "بازوكا", "بلازما", "ذخير", "رصاص", "تعبئة", "تعبئه", "مخزن", "ترقية السلاح", "تطوير السلاح", "weapon", "gun", "ammo", "reload", "rifle", "shotgun", "sniper", "pistol", "smg", "bazooka", "plasma", "mag") -> {
                weaponsReply(ctx, isAr) to if (ctx.isLowAmmo) AiGuideMood.ALERT else AiGuideMood.SPEAKING
            }

            // 5. Backpack / Inventory / Sorting / Stacking / Crafting
            has("حقيبة", "حقيبه", "شنطة", "شنطه", "مخزون", "ترتيب", "تكديس", "تقسيم", "وزن", "سعة", "سعه", "صناعة", "صناعه", "تصنيع", "خردة", "بارود", "أعشاب", "ممتلئة", "ممتلئه", "افراغ", "إفراغ", "backpack", "bag", "inventory", "sort", "stack", "split", "weight", "slot", "capacity", "craft", "scrap", "gunpowder", "herb", "full") -> {
                backpackAndCraftReply(ctx, isAr) to if (ctx.isBagNearlyFull) AiGuideMood.ALERT else AiGuideMood.SPEAKING
            }

            // 6. Shop / Economy / Cash / Gems / Prices
            has("متجر", "شراء", "اشتري", "أشتري", "سعر", "أسعار", "مال", "كاش", "فلوس", "جواهر", "جوهرة", "كنز", "كنوز", "بيع", "عرض", "ترقية", "shop", "store", "buy", "afford", "cash", "money", "gem", "price", "sell", "treasure", "offer", "upgrade", "economy") -> {
                shopReply(ctx, isAr) to if (ctx.nextAffordableWeapon != null || ctx.canAffordNextBackpack) AiGuideMood.HAPPY else AiGuideMood.SPEAKING
            }

            // 7. Zombies / Enemy types / Weaknesses
            has("زومبي", "وحش", "وحوش", "عدو", "أعداء", "اعداء", "عملاق", "متفجر", "سريع", "مدرع", "قاذف", "zombie", "enemy", "enemies", "walker", "runner", "brute", "armored", "spitter", "boomer", "titan", "mutant", "weakness") -> {
                zombiesReply(ctx, isAr) to AiGuideMood.TIP
            }

            // 8. Controls / Aiming / Headshots / HUD customization
            has("تحكم", "حركة", "حركه", "اتحرك", "أتحرك", "ركض", "قفز", "انحناء", "كاميرا", "تصويب", "رأس", "راس", "هيدشوت", "أزرار", "ازرار", "قنبلة", "قنبله", "control", "move", "sprint", "jump", "crouch", "camera", "aim", "ads", "headshot", "button", "hud", "joystick", "grenade", "shoot", "fire") -> {
                controlsReply(isAr) to AiGuideMood.TIP
            }

            // 9. Online / Friends / Co-op / PvP
            has("صديق", "أصدقاء", "اصدقاء", "أونلاين", "اونلاين", "تعاوني", "متعدد", "غرفة", "غرفه", "دعوة", "فريق", "friend", "online", "coop", "co-op", "pvp", "squad", "room", "invite", "multiplayer", "team") -> {
                onlineReply(ctx, isAr) to AiGuideMood.HAPPY
            }

            // 10. Account / Player ID / Cloud Save / Offline
            has("player id", "حساب", "معرف", "معرّف", "ربط", "تسجيل", "جوجل", "فيسبوك", "آبل", "أبل", "ضيف", "حفظ", "account", "login", "link", "google", "facebook", "apple", "guest", "save", "cloud", "sync") -> {
                accountReply(ctx, isAr) to AiGuideMood.SPEAKING
            }

            // 11. Graphics / FPS / Lag / Settings
            has("جرافيكس", "رسوم", "أداء", "اداء", "فريمات", "تقطيع", "لاگ", "لاق", "بطيء", "ظلال", "إضاءة", "ضباب", "دقة", "إعدادات", "اعدادات", "graphics", "fps", "lag", "smooth", "ultra", "shadow", "lighting", "fog", "performance", "setting") -> {
                graphicsReply(isAr) to AiGuideMood.TIP
            }

            // 12. Tutorial / AI Guide / Replay
            has("تعليم", "تدريب", "اعادة", "إعادة", "مكافأ", "مكافا", "تخطي", "tutorial", "replay", "training", "reward", "skip") -> {
                tutorialReply(ctx, isAr) to AiGuideMood.SPEAKING
            }

            // 13. Natural Greetings & Thanks (concise spoken-friendly replies!)
            isEnglishGreetingTranscript(q) || isArabicGreetingTranscript(q) ||
                has("مرحبا", "اهلا", "سلام", "صباح", "مساء", "هلا", "هلو", "هيلو", "هاي", "hi", "hello", "hey", "salam", "شكرا", "ممتاز", "رائع", "thanks", "thank", "awesome", "great") -> {
                val isThanks = has("شكرا", "ممتاز", "رائع", "thanks", "thank", "awesome", "great")
                val text = if (isAr) {
                    if (isThanks) {
                        "على الرحب والسعة! أنا جاهز لمساعدتك دائماً."
                    } else if (ctx.inMatch && ctx.isLowHp) {
                        "مرحباً! كيف يمكنني مساعدتك؟ تنبيه: صحتك منخفضة (${ctx.hp}/${ctx.maxHp})."
                    } else {
                        "مرحباً! كيف يمكنني مساعدتك؟"
                    }
                } else {
                    if (isThanks) {
                        "You're welcome! I'm always here when you need help."
                    } else if (ctx.inMatch && ctx.isLowHp) {
                        "Hello! How can I help you? Alert: your HP is low (${ctx.hp}/${ctx.maxHp})."
                    } else {
                        "Hello! How can I help you?"
                    }
                }
                text to if (ctx.inMatch && ctx.isLowHp && !isThanks) AiGuideMood.ALERT else AiGuideMood.HAPPY
            }

            // 14. Context-aware smart fallback (never generic dead-end!)
            else -> {
                fallbackReply(query, ctx, isAr) to AiGuideMood.TIP
            }
        }

        return AiGuideReply(
            text = reply.first,
            mood = reply.second,
            source = AiGuideSource.OFFLINE,
            suggestedTopics = contextualQuickTopics(ctx)
        )
    }

    /** Generates a concise context-grounded system prompt ready for optional online Gemini AI. */
    fun buildOnlineSystemPrompt(ctx: AiGuideLiveContext, isAr: Boolean): String {
        val langLabel = if (isAr) "Arabic" else "English"
        return """
            You are the Tactical AI Guide inside the mobile 3D game Zombie Survival 3D.
            Reply strictly in $langLabel, concisely (2-4 sentences max), accurately tied to the player's real state below.
            Never invent features or fake prices.

            LIVE PLAYER STATE:
            - Name: ${ctx.playerName} | Player ID: ${ctx.playerId.ifBlank { "local" }}
            - Stage: ${ctx.stage} (${ctx.zoneNameEn}, Chapter: ${ctx.chapterTitleEn}) | Boss Stage: ${ctx.isBossStage}
            - In Match: ${ctx.inMatch} | Wave: ${ctx.wave}/${ctx.totalWaves} | Remaining Zombies: ${ctx.zombiesRemaining}
            - Boss Active: ${ctx.bossActive} (${ctx.bossNameEn} ${ctx.bossHp}/${ctx.bossMaxHp} HP)
            - HP: ${ctx.hp}/${ctx.maxHp} | Hunger: ${ctx.hunger}% | Thirst: ${ctx.thirst}%
            - Equipped Weapon: ${ctx.equippedWeapon.nameEn} (${ctx.ammoInMag}/${ctx.ammoReserve} ammo) | Owned: ${ctx.ownedWeaponsCount}
            - Cash: $${ctx.cash} | Gems: ${ctx.gems}
            - Backpack: Tier ${ctx.bagTier} (${ctx.bagUsedSlots}/${ctx.bagCapacity} slots, ${ctx.bagWeightKg.roundToInt()}kg)
            - Consumables: Medkits=${ctx.medkits}, Grenades=${ctx.grenades}, Food=${ctx.foodRations}, Water=${ctx.waterBottles}
            - Materials: Scrap=${ctx.scrap}, Gunpowder=${ctx.gunpowder}, Herbs=${ctx.herbs}, Electronics=${ctx.electronics}
            - Total Kills: ${ctx.totalKills} | Bosses Defeated: ${ctx.bossesDefeated} | Quests: ${ctx.completedQuestsCount}/${ctx.activeQuestsCount}
        """.trimIndent()
    }

    private fun statusReply(ctx: AiGuideLiveContext, isAr: Boolean): String = if (isAr) {
        buildString {
            append("📊 تقريرك المباشر (${ctx.playerName}):\n")
            append("• المرحلة: ${ctx.stage} — ${ctx.zoneNameAr} (${ctx.chapterTitleAr})\n")
            append("• الصحة: ${ctx.hp}/${ctx.maxHp} (${ctx.hpPercent}%) | الطعام: ${ctx.hunger}% | الماء: ${ctx.thirst}%\n")
            append("• السلاح: ${ctx.equippedWeapon.nameAr} (المخزن ${ctx.ammoInMag}/${ctx.ammoReserve} طلقة)\n")
            append("• الرصيد: $${ctx.cash} | الجواهر: ${ctx.gems}\n")
            append("• الحقيبة: مستوى ${ctx.bagTier} (${ctx.bagUsedSlots}/${ctx.bagCapacity} خانة • ${"%.1f".format(ctx.bagWeightKg)} كجم)\n")
            append("• القتلى: ${ctx.totalKills} | الزعماء المهزومون: ${ctx.bossesDefeated}")
            if (ctx.inMatch) append("\n• داخل المباراة: موجة ${ctx.wave}/${ctx.totalWaves} • متبقٍ ${ctx.zombiesRemaining} زومبي")
        }
    } else {
        buildString {
            append("📊 Live Status (${ctx.playerName}):\n")
            append("• Stage: ${ctx.stage} — ${ctx.zoneNameEn} (${ctx.chapterTitleEn})\n")
            append("• HP: ${ctx.hp}/${ctx.maxHp} (${ctx.hpPercent}%) | Food: ${ctx.hunger}% | Water: ${ctx.thirst}%\n")
            append("• Weapon: ${ctx.equippedWeapon.nameEn} (${ctx.ammoInMag}/${ctx.ammoReserve} ammo)\n")
            append("• Balance: $${ctx.cash} | Gems: ${ctx.gems}\n")
            append("• Backpack: Tier ${ctx.bagTier} (${ctx.bagUsedSlots}/${ctx.bagCapacity} slots • ${"%.1f".format(ctx.bagWeightKg)} kg)\n")
            append("• Total Kills: ${ctx.totalKills} | Bosses Defeated: ${ctx.bossesDefeated}")
            if (ctx.inMatch) append("\n• In Match: Wave ${ctx.wave}/${ctx.totalWaves} • ${ctx.zombiesRemaining} zombies left")
        }
    }

    private fun stageAndBossReply(ctx: AiGuideLiveContext, isAr: Boolean): String = if (isAr) {
        buildString {
            if (ctx.bossActive) {
                append("⚠️ مواجهة زعيم حالية: ${ctx.bossNameAr} (${ctx.bossHp}/${ctx.bossMaxHp} HP)!\n")
                append("تحرّك بشكل دائري، استخدم القنابل (${ctx.grenades} متوفرة) لكسر الزخم، وركّز التصويب على الرأس أثناء توقفه. إن انخفضت صحتك (${ctx.hp}/${ctx.maxHp}) استخدم إسعافات (${ctx.medkits}).")
            } else if (ctx.isStageBossBlocked) {
                append("🔒 المرحلة ${ctx.stage} مقفلة حتى تهزم زعيم المرحلة ${ctx.requiredBossStage}!\n")
                append("جهّز سلاحك (${ctx.equippedWeapon.nameAr}) بذخيرة إضافية وإسعافات (${ctx.medkits}) ثم اهزم الزعيم لفتح المراحل التالية.")
            } else {
                append("🎯 خطة المرحلة ${ctx.stage} (${ctx.zoneNameAr} — ${ctx.chapterTitleAr}):\n")
                if (ctx.stageObjectiveAr.isNotBlank()) append("• الهدف الأساسي: ${ctx.stageObjectiveAr}\n")
                if (ctx.isBossStage) append("• هذه مرحلة زعيم (${ctx.bossNameAr})! احمل قنابل وإسعافات كافية وتجنّب الاشتباك المباشر.\n")
                else append("• ابقَ في حركة مستمرة ولا تدع الزومبي يحاصروك، واجمع الصناديق المضيئة للذخيرة والموارد.\n")
                if (ctx.inMatch) append("• تقدمك الآن: الموجة ${ctx.wave}/${ctx.totalWaves}، متبقٍ ${ctx.zombiesRemaining} زومبي.")
                else append("• نصيحة التجهيز: لديك ${ctx.medkits} إسعاف و${ctx.grenades} قنابل و$${ctx.cash}.")
            }
        }
    } else {
        buildString {
            if (ctx.bossActive) {
                append("⚠️ Active Boss Fight: ${ctx.bossNameEn} (${ctx.bossHp}/${ctx.bossMaxHp} HP)!\n")
                append("Strafe in circles, throw grenades (${ctx.grenades} left) to stagger swarms, and aim for headshots between windups. Keep HP (${ctx.hp}/${ctx.maxHp}) topped up with medkits (${ctx.medkits}).")
            } else if (ctx.isStageBossBlocked) {
                append("🔒 Stage ${ctx.stage} is locked until you defeat the Stage ${ctx.requiredBossStage} Boss!\n")
                append("Stock ammo for ${ctx.equippedWeapon.nameEn} and bring medkits (${ctx.medkits}) to clear the boss gate.")
            } else {
                append("🎯 Stage ${ctx.stage} Plan (${ctx.zoneNameEn} — ${ctx.chapterTitleEn}):\n")
                if (ctx.stageObjectiveEn.isNotBlank()) append("• Objective: ${ctx.stageObjectiveEn}\n")
                if (ctx.isBossStage) append("• Boss stage (${ctx.bossNameEn})! Pack grenades and medkits and kite carefully.\n")
                else append("• Keep moving to avoid getting cornered and loot glowing crates for ammo and crafting parts.\n")
                if (ctx.inMatch) append("• Live progress: Wave ${ctx.wave}/${ctx.totalWaves}, ${ctx.zombiesRemaining} zombies left.")
                else append("• Loadout check: ${ctx.medkits} medkits, ${ctx.grenades} grenades, $${ctx.cash} ready.")
            }
        }
    }

    private fun questAndStageReply(ctx: AiGuideLiveContext, isAr: Boolean): String = if (isAr) {
        val questLine = if (ctx.activeQuestsCount > 0) "مهام المباراة الحالية: ${ctx.completedQuestsCount}/${ctx.activeQuestsCount} مكتملة." else "ابدأ المرحلة ${ctx.stage} لإظهار مهامها الفرعية والحصول على مكافآت إضافية."
        "📌 $questLine\nهدف المرحلة ${ctx.stage} (${ctx.zoneNameAr}): ${ctx.stageObjectiveAr.ifBlank { "القضاء على الموجات والنجاة" }}. أنهيت حتى الآن ${ctx.clearedStagesCount} مراحل و${ctx.bossesDefeated} زعماء."
    } else {
        val questLine = if (ctx.activeQuestsCount > 0) "In-match quests: ${ctx.completedQuestsCount}/${ctx.activeQuestsCount} completed." else "Enter Stage ${ctx.stage} to activate its live bonus quests."
        "📌 $questLine\nStage ${ctx.stage} (${ctx.zoneNameEn}) objective: ${ctx.stageObjectiveEn.ifBlank { "Survive waves and eliminate targets" }}. Total cleared: ${ctx.clearedStagesCount} stages, ${ctx.bossesDefeated} bosses."
    }

    private fun survivalReply(ctx: AiGuideLiveContext, isAr: Boolean): String = if (isAr) {
        buildString {
            append("❤️ حالة البقاء: صحة ${ctx.hp}/${ctx.maxHp} • طعام ${ctx.hunger}% (${ctx.foodRations}) • ماء ${ctx.thirst}% (${ctx.waterBottles}).\n")
            if (ctx.isLowHp) append("⚡ صحتك حرجة! اضغط زر القلب الأخضر (لديك ${ctx.medkits} إسعاف) أو اصنع علاجاً في الحقيبة.\n")
            else append("• لديك ${ctx.medkits} حقائب إسعاف. استخدمها عند انخفاض الصحة تحت 60%.\n")
            append("• اضغط على شريط الطعام أو الماء أعلى الشاشة عند نزولها عن 30% لتجنب إبطاء الحركة.")
        }
    } else {
        buildString {
            append("❤️ Survival Vitals: HP ${ctx.hp}/${ctx.maxHp} • Food ${ctx.hunger}% (${ctx.foodRations}) • Water ${ctx.thirst}% (${ctx.waterBottles}).\n")
            if (ctx.isLowHp) append("⚡ Critical HP! Tap the green Heart button (${ctx.medkits} medkits ready) or craft one in your Bag.\n")
            else append("• You have ${ctx.medkits} medkits. Save them for under 60% HP during big waves.\n")
            append("• Tap the Food/Water pills in the top-left HUD if either drops below 30%.")
        }
    }

    private fun weaponsReply(ctx: AiGuideLiveContext, isAr: Boolean): String = if (isAr) {
        val w = ctx.equippedWeapon
        val rec = ctx.nextAffordableWeapon
        buildString {
            append("🔫 سلاحك الحالي: ${w.nameAr} (ضرر ${w.baseDamage.toInt()} • مدى ${w.range.toInt()}م • ذخيرة ${ctx.ammoInMag}/${ctx.ammoReserve}).\n")
            append("• تمتلك ${ctx.ownedWeaponsCount} سلاح/أسلحة (${ctx.ownedWeaponNamesAr.take(4).joinToString("، ")}).\n")
            if (ctx.isLowAmmo) append("⚠️ الذخيرة منتهية! بدّل إلى سلاح آخر من الشريط السفلي، التقط صناديق الذخيرة، أو اصنع +18 طلقة (3 خردة + 2 بارود).\n")
            if (rec != null) append("💡 ترشيح بميزانيتك ($${ctx.cash}): يمكنك الآن شراء ${rec.nameAr} بسعر $${rec.price} من المتجر!")
            else append("💡 طوّر الضرر والمخزن لسلاحك الحالي في المتجر أو اجمع مالاً لـ ${WeaponId.SHOTGUN.nameAr} / ${WeaponId.ASSAULT_RIFLE.nameAr}.")
        }
    } else {
        val w = ctx.equippedWeapon
        val rec = ctx.nextAffordableWeapon
        buildString {
            append("🔫 Equipped: ${w.nameEn} (DMG ${w.baseDamage.toInt()} • Range ${w.range.toInt()}m • Ammo ${ctx.ammoInMag}/${ctx.ammoReserve}).\n")
            append("• You own ${ctx.ownedWeaponsCount} weapon(s) (${ctx.ownedWeaponNamesEn.take(4).joinToString(", ")}).\n")
            if (ctx.isLowAmmo) append("⚠️ Out of ammo! Switch weapons on the bottom bar, loot ammo crates, or craft +18 rounds (3 scrap + 2 gunpowder).\n")
            if (rec != null) append("💡 Affordable upgrade ($${ctx.cash}): You can buy ${rec.nameEn} for $${rec.price} in the Shop right now!")
            else append("💡 Upgrade damage & magazine in the Shop, or save cash for ${WeaponId.SHOTGUN.nameEn} / ${WeaponId.ASSAULT_RIFLE.nameEn}.")
        }
    }

    private fun backpackAndCraftReply(ctx: AiGuideLiveContext, isAr: Boolean): String = if (isAr) {
        val canAmmo = ctx.scrap >= CraftRecipeId.CRAFT_AMMO.scrapCost && ctx.gunpowder >= CraftRecipeId.CRAFT_AMMO.gunpowderCost
        val canMed = ctx.scrap >= CraftRecipeId.CRAFT_MEDKIT.scrapCost && ctx.herbs >= CraftRecipeId.CRAFT_MEDKIT.herbCost
        buildString {
            append("🎒 حقيبتك: ${ctx.bagTierNameAr} (مستوى ${ctx.bagTier}) — ${ctx.bagUsedSlots}/${ctx.bagCapacity} خانة (${ctx.bagFillPercent}%) • الوزن ${"%.1f".format(ctx.bagWeightKg)} كجم.\n")
            append("• تذكّر: المال والجواهر لا تستهلك أي خانة أو وزن في الحقيبة!\n")
            append("• موادك: خردة ${ctx.scrap} | بارود ${ctx.gunpowder} | أعشاب ${ctx.herbs} | إلكترونيات ${ctx.electronics}.\n")
            if (canAmmo || canMed) {
                val ready = buildList {
                    if (canAmmo) add("ذخيرة (+18)")
                    if (canMed) add("علاج (+1)")
                }.joinToString(" و")
                append("✅ يمكنك الآن تصنيع: $ready داخل تبويب الحقيبة!")
            } else {
                append("• استخدم أزرار الترتيب والتكديس وتقسيم الكميات لتنظيم الحقيبة بسرعة.")
            }
            if (ctx.canAffordNextBackpack && ctx.nextBackpackTier != null) {
                append("\n💡 متاح ترقية الحقيبة إلى ${ctx.nextBackpackTier.title(com.example.game.model.AppLanguage.AR)} بسعر $${ctx.nextBackpackTier.price}.")
            }
        }
    } else {
        val canAmmo = ctx.scrap >= CraftRecipeId.CRAFT_AMMO.scrapCost && ctx.gunpowder >= CraftRecipeId.CRAFT_AMMO.gunpowderCost
        val canMed = ctx.scrap >= CraftRecipeId.CRAFT_MEDKIT.scrapCost && ctx.herbs >= CraftRecipeId.CRAFT_MEDKIT.herbCost
        buildString {
            append("🎒 Backpack: ${ctx.bagTierNameEn} (Tier ${ctx.bagTier}) — ${ctx.bagUsedSlots}/${ctx.bagCapacity} slots (${ctx.bagFillPercent}%) • ${"%.1f".format(ctx.bagWeightKg)} kg.\n")
            append("• Remember: Cash & Gems consume 0 slots and 0 weight!\n")
            append("• Materials: Scrap ${ctx.scrap} | Gunpowder ${ctx.gunpowder} | Herbs ${ctx.herbs} | Electronics ${ctx.electronics}.\n")
            if (canAmmo || canMed) {
                val ready = buildList {
                    if (canAmmo) add("Ammo (+18)")
                    if (canMed) add("Medkit (+1)")
                }.joinToString(" & ")
                append("✅ Ready to craft now in Backpack: $ready!")
            } else {
                append("• Use Auto-Sort, Stack, and Split controls to keep slots tidy.")
            }
            if (ctx.canAffordNextBackpack && ctx.nextBackpackTier != null) {
                append("\n💡 You can afford ${ctx.nextBackpackTier.title(com.example.game.model.AppLanguage.EN)} for $${ctx.nextBackpackTier.price}.")
            }
        }
    }

    private fun shopReply(ctx: AiGuideLiveContext, isAr: Boolean): String = if (isAr) {
        buildString {
            append("🛒 رصيدك الحالي: $${ctx.cash} كاش • ${ctx.gems} جواهر.\n")
            val rec = ctx.nextAffordableWeapon
            if (rec != null) append("• يمكنك شراء سلاح ${rec.nameAr} الآن بـ $${rec.price}!\n")
            if (ctx.canAffordNextBackpack && ctx.nextBackpackTier != null) append("• ويمكنك ترقية الحقيبة إلى مستوى ${ctx.nextBackpackTier.tier} بـ $${ctx.nextBackpackTier.price}.\n")
            append("• أسعار المستلزمات: إسعاف $${GameCatalog.MEDKIT_PRICE} | قنبلة $${GameCatalog.GRENADE_PRICE} | حزمة ذخيرة $${GameCatalog.AMMO_BUNDLE_PRICE}.\n")
            append("• أكسب مالاً أسرع ببيع الكنوز من المتجر أو إنهاء المراحل الجديدة.")
        }
    } else {
        buildString {
            append("🛒 Your Balance: $${ctx.cash} Cash • ${ctx.gems} Gems.\n")
            val rec = ctx.nextAffordableWeapon
            if (rec != null) append("• You can buy ${rec.nameEn} right now for $${rec.price}!\n")
            if (ctx.canAffordNextBackpack && ctx.nextBackpackTier != null) append("• You can upgrade to Backpack Tier ${ctx.nextBackpackTier.tier} for $${ctx.nextBackpackTier.price}.\n")
            append("• Supplies: Medkit $${GameCatalog.MEDKIT_PRICE} | Grenade $${GameCatalog.GRENADE_PRICE} | Ammo $${GameCatalog.AMMO_BUNDLE_PRICE}.\n")
            append("• Earn faster by selling Treasures and clearing new stages.")
        }
    }

    private fun zombiesReply(ctx: AiGuideLiveContext, isAr: Boolean): String = if (isAr) {
        "🧟 أنواع الزومبي ونقاط القوة:\n• العادي (Walker): بطيء، اقتله بطلقة رأس (2x ضرر).\n• السريع (Runner): أولوية عالية، تراجع للخلف وأطلق.\n• المدرّع/القوي (Armored/Brute): استخدم شوت جن أو ماجنوم أو قنبلة.\n• القاذف (Spitter): تحرك جانبياً لتفادي الحمض.\n• المتفجر (Boomer): اقتله من بعيد ليُضعف من حوله.\n• الزعماء (كل 5 مراحل): حافظ على مسافة واستعمل القنابل."
    } else {
        "🧟 Zombie Types & Tactics:\n• Walker: Slow — finish fast with 2x Headshots.\n• Runner: High priority — backpedal while firing.\n• Brute/Armored: Crack with Shotgun, Magnum, or Grenades.\n• Spitter: Strafe sideways to dodge acid.\n• Boomer: Detonate from a distance to splash nearby zombies.\n• Bosses (every 5 stages): Keep moving, use grenades, dodge windups."
    }

    private fun controlsReply(isAr: Boolean): String = if (isAr) {
        "🎮 إتقان التحكم:\n• عصا اليسار: حركة + دفع كامل للأمام للركض التلقائي.\n• السحب في المساحة الفارغة: تدوير الكاميرا.\n• زر التصويب (ADS): يزيد الدقة لإصابات الرأس (2x).\n• أزرار اليمين: إطلاق، قفز، انحناء، قنبلة، إعادة تعبئة.\n• يمكنك تحريك وتغيير حجم وشفافية كل زر من أيقونة التعديل أعلى اليمين!"
    } else {
        "🎮 Mastering Controls:\n• Left Joystick: Move + push fully forward to auto-sprint.\n• Open-space swipe: Rotate camera smoothly.\n• ADS / Scope button: Tightens aim for 2x Headshots.\n• Right-side arc: Fire, Jump, Crouch, Grenade, Reload.\n• Tap the Tune icon (top-right) anytime to drag, resize, and adjust button opacity!"
    }

    private fun onlineReply(ctx: AiGuideLiveContext, isAr: Boolean): String = if (isAr) {
        "🌐 اللعب الأونلاين والأصدقاء:\n• معرّفك (Player ID): ${ctx.playerId.ifBlank { "محلي" }}.\n• من تبويب أونلاين ابحث بالاسم أو Player ID لإضافة أصدقاء.\n• أنشئ أو انضم لغرف تعاونية (Co-op) لتتبادلوا +علاج و+ذخيرة، أو نافس في PvP!"
    } else {
        "🌐 Online & Friends:\n• Your Player ID: ${ctx.playerId.ifBlank { "local" }}.\n• Use the Online tab to search players by name or Player ID.\n• Join Co-op squads to send +Heal/+Ammo gifts, or compete in PvP matches!"
    }

    private fun accountReply(ctx: AiGuideLiveContext, isAr: Boolean): String = if (isAr) {
        val mode = if (ctx.offlineMode) "محلي دون إنترنت" else "سحابي متصل"
        "🛡️ حسابك ($mode):\n• معرّف اللاعب (Player ID): ${ctx.playerId.ifBlank { "يُنشأ تلقائياً" }}.\n• يحفظ أموالك ($${ctx.cash}) وجواهرك (${ctx.gems}) وحقيبتك ومراحلك دون تكرار عند ربط Google أو Facebook أو Apple من الإعدادات."
    } else {
        val mode = if (ctx.offlineMode) "Offline local" else "Cloud connected"
        "🛡️ Account ($mode):\n• Player ID: ${ctx.playerId.ifBlank { "auto-generated" }}.\n• Preserves Cash ($${ctx.cash}), Gems (${ctx.gems}), backpack, and stages with zero duplicates when linking Google, Facebook, or Apple in Settings."
    }

    private fun graphicsReply(isAr: Boolean): String = if (isAr) {
        "⚙️ الرسومات والأداء:\n• افتح الإعدادات أو قائمة الإيقاف لاختيار: سلس، متوازن، عالي، أو فائق (Ultra).\n• إن انخفضت الفريمات (FPS)، فعّل وضع تحسين الأداء أو خفّف الظلال ودقة الرسم."
    } else {
        "⚙️ Graphics & FPS:\n• Open Settings or Pause to switch between Smooth, Standard, High, or Ultra.\n• If FPS dips, enable Performance Mode or lower Shadows and Render Scale."
    }

    private fun tutorialReply(ctx: AiGuideLiveContext, isAr: Boolean): String = if (isAr) {
        val stepExtra = ctx.currentTutorialStepTitleAr?.let { "\nخطوتك الحالية في التدريب: $it." }.orEmpty()
        "🎓 التدريب يظهر مرة واحدة للمبتدئين ويمنح +$${TutorialRewards.REWARD_CASH} و+${TutorialRewards.REWARD_GEMS} جواهر عند الإكمال الأول فقط. يمكنك إعادته بأي وقت من الإعدادات للتعلم دون مكافأة مكررة.$stepExtra"
    } else {
        val stepExtra = ctx.currentTutorialStepTitleEn?.let { "\nCurrent tutorial step: $it." }.orEmpty()
        "🎓 The tutorial awards +$${TutorialRewards.REWARD_CASH} Cash and +${TutorialRewards.REWARD_GEMS} Gems once on first completion. Replay it anytime from Settings with zero duplicate rewards.$stepExtra"
    }

    private fun fallbackReply(query: String, ctx: AiGuideLiveContext, isAr: Boolean): String = if (isAr) {
        "لم ألتقط تفاصيل سؤالك «${query.take(40)}»، لكنني مرتبط بحالتك الحالية: المرحلة ${ctx.stage} (${ctx.zoneNameAr})، الصحة ${ctx.hp}/${ctx.maxHp}، السلاح ${ctx.equippedWeapon.nameAr} (${ctx.ammoInMag}/${ctx.ammoReserve})، والمال $${ctx.cash}. جرّب أحد الأزرار السريعة أو اسألني عن: الأسلحة، الزومبي، الحقيبة، المتجر، المهام، أو التحكم."
    } else {
        "I didn't fully catch \"${query.take(40)}\", but I'm synced with your live state: Stage ${ctx.stage} (${ctx.zoneNameEn}), HP ${ctx.hp}/${ctx.maxHp}, ${ctx.equippedWeapon.nameEn} (${ctx.ammoInMag}/${ctx.ammoReserve}), Cash $${ctx.cash}. Tap a quick topic or ask about weapons, zombies, backpack, shop, quests, or controls."
    }
}
