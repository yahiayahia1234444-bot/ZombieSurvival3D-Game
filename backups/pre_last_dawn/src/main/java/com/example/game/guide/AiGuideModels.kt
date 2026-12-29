package com.example.game.guide

import com.example.engine.HudSnapshot
import com.example.game.model.AppLanguage
import com.example.game.model.BackpackTier
import com.example.game.model.BossArchetype
import com.example.game.model.CampaignCatalog
import com.example.game.model.PlayerProfile
import com.example.game.model.WeaponId
import com.example.game.tutorial.TutorialStepDef
import java.util.UUID

/** Emotional and activity states driving the animated AI Guide character expressions. */
enum class AiGuideMood {
    IDLE,
    THINKING,
    SPEAKING,
    HAPPY,
    ALERT,
    TIP
}

/** Language preference specifically persisted for the AI Guide. */
enum class AiGuideLang(val code: String) {
    AUTO("AUTO"),
    AR("AR"),
    FR("FR"),
    EN("EN");

    fun label(isAr: Boolean): String = label(if (isAr) "AR" else "EN")

    fun label(langCode: String): String = when (this) {
        AUTO -> when (langCode.uppercase()) {
            "AR" -> "تلقائي"
            "FR" -> "Auto"
            else -> "Auto"
        }
        AR -> "العربية"
        FR -> "Français"
        EN -> "English"
    }

    fun next(): AiGuideLang = when (this) {
        AUTO -> AR
        AR -> FR
        FR -> EN
        EN -> AUTO
    }

    companion object {
        fun fromCode(raw: String?): AiGuideLang =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: AUTO
    }
}

/** Origin of a reply so the UI transparently labels offline vs online AI. */
enum class AiGuideSource {
    OFFLINE,
    ONLINE_AI,
    ONLINE_UNAVAILABLE,
    SYSTEM
}

/** Persisted AI Guide configuration (non-intrusive defaults: autoTipsEnabled = false). */
data class AiGuideSettings(
    val preferredLang: AiGuideLang = AiGuideLang.AUTO,
    val voiceOutputEnabled: Boolean = true,
    val speechRate: Float = 1.0f,
    val onlineAiPreferred: Boolean = false,
    val autoTipsEnabled: Boolean = false,
    val showFloatingOrb: Boolean = true
)

data class AiGuideChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val mood: AiGuideMood = AiGuideMood.SPEAKING,
    val source: AiGuideSource = AiGuideSource.OFFLINE,
    val timestampMs: Long = System.currentTimeMillis()
)

data class AiGuideQuickTopic(
    val id: String,
    val labelAr: String,
    val labelEn: String,
    val queryAr: String,
    val queryEn: String,
    val urgent: Boolean = false
)

data class AiGuideReply(
    val text: String,
    val mood: AiGuideMood,
    val source: AiGuideSource = AiGuideSource.OFFLINE,
    val suggestedTopics: List<AiGuideQuickTopic> = emptyList(),
    val noticeAr: String? = null,
    val noticeEn: String? = null
)

/**
 * Clean pluggable remote AI interface.
 * Cloud Gemini calls require Firebase AI Logic provisioning (no hardcoded API keys).
 */
interface AiGuideRemoteProvider {
    val isAvailable: Boolean
    suspend fun ask(query: String, context: AiGuideLiveContext, isAr: Boolean): AiGuideReply?
}

/** Honest default offline provider when Firebase AI Logic has not been provisioned. */
object UnavailableRemoteProvider : AiGuideRemoteProvider {
    override val isAvailable: Boolean = false
    override suspend fun ask(query: String, context: AiGuideLiveContext, isAr: Boolean): AiGuideReply? = null
}

/** Real-time snapshot of live game state passed to the AI Guide so answers reflect actual player data. */
data class AiGuideLiveContext(
    val playerName: String = "Survivor",
    val playerId: String = "",
    val offlineMode: Boolean = false,
    val inMatch: Boolean = false,
    val stage: Int = 1,
    val zoneNameAr: String = "المدينة المهجورة",
    val zoneNameEn: String = "Abandoned City",
    val chapterTitleAr: String = "بداية العدوى",
    val chapterTitleEn: String = "The Outbreak",
    val stageObjectiveAr: String = "",
    val stageObjectiveEn: String = "",
    val isBossStage: Boolean = false,
    val isStageBossBlocked: Boolean = false,
    val requiredBossStage: Int = 0,
    val hp: Int = 100,
    val maxHp: Int = 100,
    val hunger: Int = 100,
    val thirst: Int = 100,
    val wave: Int = 1,
    val totalWaves: Int = 3,
    val zombiesRemaining: Int = 0,
    val bossActive: Boolean = false,
    val bossNameAr: String = "",
    val bossNameEn: String = "",
    val bossHp: Int = 0,
    val bossMaxHp: Int = 1,
    val equippedWeapon: WeaponId = WeaponId.RED9,
    val ammoInMag: Int = 12,
    val ammoMaxMag: Int = 12,
    val ammoReserve: Int = 84,
    val ownedWeaponsCount: Int = 1,
    val ownedWeaponNamesAr: List<String> = listOf("ريد 9"),
    val ownedWeaponNamesEn: List<String> = listOf("Red9"),
    val cash: Long = 600L,
    val gems: Long = 8L,
    val medkits: Int = 3,
    val grenades: Int = 2,
    val foodRations: Int = 3,
    val waterBottles: Int = 3,
    val scrap: Int = 8,
    val gunpowder: Int = 6,
    val herbs: Int = 5,
    val electronics: Int = 3,
    val bagTier: Int = 1,
    val bagTierNameAr: String = "حقيبة بداية",
    val bagTierNameEn: String = "Starter Pack",
    val bagUsedSlots: Int = 0,
    val bagCapacity: Int = 35,
    val bagWeightKg: Float = 0f,
    val bagMaxWeightKg: Float = 28f,
    val totalKills: Long = 0L,
    val sessionKills: Int = 0,
    val bossesDefeated: Long = 0L,
    val clearedStagesCount: Int = 0,
    val activeQuestsCount: Int = 0,
    val completedQuestsCount: Int = 0,
    val nextAffordableWeapon: WeaponId? = null,
    val nextBackpackTier: BackpackTier? = null,
    val canAffordNextBackpack: Boolean = false,
    val currentTutorialStepTitleAr: String? = null,
    val currentTutorialStepTitleEn: String? = null,
    val currentTutorialHintAr: String? = null,
    val currentTutorialHintEn: String? = null
) {
    val hpPercent: Int get() = if (maxHp <= 0) 0 else ((hp * 100) / maxHp).coerceIn(0, 100)
    val bagFillPercent: Int get() = if (bagCapacity <= 0) 0 else ((bagUsedSlots * 100) / bagCapacity).coerceIn(0, 100)
    val isLowHp: Boolean get() = hpPercent <= 35
    val isLowAmmo: Boolean get() = inMatch && ammoInMag == 0 && ammoReserve == 0
    val isBagNearlyFull: Boolean get() = bagFillPercent >= 85
    val hasUrgentAlert: Boolean get() = (inMatch && (isLowHp || isLowAmmo || bossActive)) || isBagNearlyFull

    companion object {
        fun fromGameState(
            profile: PlayerProfile?,
            hud: HudSnapshot?,
            offlineMode: Boolean = false,
            tutorialStep: TutorialStepDef? = null
        ): AiGuideLiveContext {
            val stageNum = (hud?.stage ?: profile?.highestStage?.toInt() ?: 1).coerceIn(1, CampaignCatalog.TOTAL_STAGES)
            val stageDef = CampaignCatalog.stage(stageNum)
            val chapter = stageDef.chapter
            val zone = hud?.zone ?: stageDef.zone
            val equipped = hud?.equippedWeapon ?: profile?.weaponEnum() ?: WeaponId.RED9
            val ownedEnums = profile?.orderedOwnedWeapons()
                ?: hud?.ownedWeapons
                ?: listOf(equipped)

            val bagTierObj = hud?.bagTier ?: profile?.backpack() ?: BackpackTier.STARTER
            val nextBag = BackpackTier.entries.firstOrNull { it.tier == bagTierObj.tier + 1 }
            val cashNow = profile?.cash ?: hud?.cashSession?.toLong() ?: 0L
            val gemsNow = profile?.gems ?: 0L
            val canAffordBag = nextBag != null && cashNow >= nextBag.price && gemsNow >= 0L

            val ownedSet = ownedEnums.toSet()
            val affordableWeapon = WeaponId.entries
                .filter { it !in ownedSet && it.price > 0 && it.price <= cashNow }
                .minByOrNull { it.price }

            val reqBoss = ((stageNum - 1) / 5) * 5
            val bossBlocked = profile?.isStageBossBlocked(stageNum) ?: false
            val maxHpVal = hud?.maxHp ?: (100f + (profile?.equipmentMaxHpBonus() ?: 0f)).toInt()
            val hpVal = hud?.hp ?: maxHpVal

            val bagUsed = hud?.bagUsedSlots ?: profile?.usedBackpackSlots() ?: 0
            val bagCap = hud?.bagCapacity ?: profile?.effectiveBackpackCapacity() ?: bagTierObj.capacity
            val bagWeight = hud?.bagWeightKg ?: profile?.totalBagWeightKg() ?: 0f
            val bagMaxWeight = hud?.bagMaxWeightKg ?: (28f + bagTierObj.tier * 8f)

            return AiGuideLiveContext(
                playerName = profile?.displayName?.ifBlank { "Survivor" } ?: "Survivor",
                playerId = profile?.playerId.orEmpty(),
                offlineMode = offlineMode,
                inMatch = hud != null,
                stage = stageNum,
                zoneNameAr = zone.nameAr,
                zoneNameEn = zone.nameEn,
                chapterTitleAr = chapter.titleAr,
                chapterTitleEn = chapter.titleEn,
                stageObjectiveAr = stageDef.objectiveDescAr.ifBlank { stageDef.objectiveType.nameAr },
                stageObjectiveEn = stageDef.objectiveDescEn.ifBlank { stageDef.objectiveType.nameEn },
                isBossStage = stageDef.isBossStage,
                isStageBossBlocked = bossBlocked,
                requiredBossStage = reqBoss,
                hp = hpVal,
                maxHp = maxHpVal,
                hunger = (hud?.hunger ?: 100f).toInt().coerceIn(0, 100),
                thirst = (hud?.thirst ?: 100f).toInt().coerceIn(0, 100),
                wave = hud?.wave ?: 1,
                totalWaves = hud?.totalWaves ?: 3,
                zombiesRemaining = hud?.zombiesRemaining ?: 0,
                bossActive = hud?.bossActive ?: false,
                bossNameAr = hud?.bossNameAr.orEmpty().ifBlank { BossArchetype.forBossStage(stageNum).nameAr },
                bossNameEn = hud?.bossNameEn.orEmpty().ifBlank { BossArchetype.forBossStage(stageNum).nameEn },
                bossHp = (hud?.bossHp ?: 0f).toInt().coerceAtLeast(0),
                bossMaxHp = (hud?.bossMaxHp ?: 1f).toInt().coerceAtLeast(1),
                equippedWeapon = equipped,
                ammoInMag = hud?.ammoInMag ?: equipped.baseMagSize,
                ammoMaxMag = hud?.ammoMaxMag ?: equipped.baseMagSize,
                ammoReserve = hud?.ammoReserve ?: profile?.ammoFor(equipped) ?: equipped.startingReserve,
                ownedWeaponsCount = ownedEnums.size,
                ownedWeaponNamesAr = ownedEnums.map { it.nameAr },
                ownedWeaponNamesEn = ownedEnums.map { it.nameEn },
                cash = cashNow,
                gems = gemsNow,
                medkits = hud?.medkits ?: profile?.medkits?.toInt() ?: 0,
                grenades = hud?.grenades ?: profile?.grenades?.toInt() ?: 0,
                foodRations = hud?.foodRations ?: profile?.foodRations?.toInt() ?: 0,
                waterBottles = hud?.waterBottles ?: profile?.waterBottles?.toInt() ?: 0,
                scrap = hud?.scrapInBag ?: profile?.scrap?.toInt() ?: 0,
                gunpowder = profile?.gunpowder?.toInt() ?: 0,
                herbs = profile?.herbs?.toInt() ?: 0,
                electronics = profile?.electronics?.toInt() ?: 0,
                bagTier = bagTierObj.tier,
                bagTierNameAr = bagTierObj.title(AppLanguage.AR),
                bagTierNameEn = bagTierObj.title(AppLanguage.EN),
                bagUsedSlots = bagUsed,
                bagCapacity = bagCap,
                bagWeightKg = bagWeight,
                bagMaxWeightKg = bagMaxWeight,
                totalKills = profile?.totalKills ?: 0L,
                sessionKills = hud?.kills ?: 0,
                bossesDefeated = profile?.bossesDefeated ?: 0L,
                clearedStagesCount = profile?.clearedStages?.size ?: 0,
                activeQuestsCount = hud?.activeQuestsCount ?: 0,
                completedQuestsCount = hud?.completedQuestsCount ?: 0,
                nextAffordableWeapon = affordableWeapon,
                nextBackpackTier = nextBag,
                canAffordNextBackpack = canAffordBag,
                currentTutorialStepTitleAr = tutorialStep?.titleAr,
                currentTutorialStepTitleEn = tutorialStep?.titleEn,
                currentTutorialHintAr = tutorialStep?.hintAr,
                currentTutorialHintEn = tutorialStep?.hintEn
            )
        }
    }
}
