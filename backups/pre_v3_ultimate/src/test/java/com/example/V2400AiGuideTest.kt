package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.data.AiGuidePrefsStore
import com.example.data.AiGuideVoiceController
import com.example.engine.HudSnapshot
import com.example.game.guide.AiGuideLang
import com.example.game.guide.AiGuideLiveContext
import com.example.game.guide.AiGuideMood
import com.example.game.guide.AiGuideSettings
import com.example.game.guide.AiGuideSource
import com.example.game.guide.SmartAiGuideEngine
import com.example.game.model.BackpackTier
import com.example.game.model.PlayerProfile
import com.example.game.model.WeaponId
import com.example.game.model.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class V2400AiGuideTest {

    private fun sampleProfile(
        cash: Long = 1000L,
        gems: Long = 12L,
        highestStage: Long = 6L,
        cleared: List<Long> = listOf(1L, 2L, 3L, 4L, 5L),
        bosses: List<Long> = listOf(5L),
        weapon: WeaponId = WeaponId.RED9,
        medkits: Long = 4L,
        scrap: Long = 6L,
        gunpowder: Long = 5L
    ) = PlayerProfile(
        userId = "u_test",
        playerId = "ZS-998877",
        displayName = "Fares",
        cash = cash,
        gems = gems,
        highestStage = highestStage,
        clearedStages = cleared,
        bossDefeatedStages = bosses,
        ownedWeapons = listOf(weapon.name),
        equippedWeapon = weapon.name,
        primaryWeaponSlot = weapon.name,
        ammoReserve = mapOf(weapon.name to 48L),
        backpackTier = 2L,
        medkits = medkits,
        grenades = 3L,
        foodRations = 2L,
        waterBottles = 2L,
        scrap = scrap,
        gunpowder = gunpowder,
        herbs = 4L,
        electronics = 2L,
        totalKills = 42L,
        bossesDefeated = bosses.size.toLong()
    )

    @Test
    fun languageResolution_autoDetectsScriptAndRespectsOverrides() {
        assertTrue(SmartAiGuideEngine.resolveIsAr("ما أفضل سلاح؟", AiGuideLang.AUTO, gameIsAr = false))
        assertFalse(SmartAiGuideEngine.resolveIsAr("What is my status?", AiGuideLang.AUTO, gameIsAr = true))
        assertTrue(SmartAiGuideEngine.resolveIsAr("hello", AiGuideLang.AR, gameIsAr = false))
        assertFalse(SmartAiGuideEngine.resolveIsAr("مرحبا", AiGuideLang.EN, gameIsAr = true))
        assertTrue(SmartAiGuideEngine.resolveIsAr("", AiGuideLang.AUTO, gameIsAr = true))
        assertFalse(SmartAiGuideEngine.resolveIsAr("", AiGuideLang.AUTO, gameIsAr = false))
    }

    @Test
    fun liveContext_readsRealProfileAndHudState() {
        val profile = sampleProfile(cash = 1200L, gems = 15L, highestStage = 5L)
        val hud = HudSnapshot(
            hp = 28,
            maxHp = 100,
            stage = 5,
            zone = ZoneId.ABANDONED_CITY,
            wave = 2,
            totalWaves = 3,
            zombiesRemaining = 4,
            equippedWeapon = WeaponId.RED9,
            ammoInMag = 0,
            ammoReserve = 0,
            bossActive = true,
            bossNameAr = "حارس الحديد",
            bossNameEn = "Iron Warden",
            bossHp = 350f,
            bossMaxHp = 1000f,
            bagTier = BackpackTier.TACTICAL,
            bagUsedSlots = 40,
            bagCapacity = 45
        )
        val ctx = AiGuideLiveContext.fromGameState(profile, hud, offlineMode = true)
        assertTrue(ctx.isLowHp)
        assertTrue(ctx.isLowAmmo)
        assertTrue(ctx.bossActive)
        assertTrue(ctx.isBagNearlyFull)
        assertTrue(ctx.hasUrgentAlert)
        assertEquals(1200L, ctx.cash)
        assertEquals(15L, ctx.gems)
        assertNotNull(ctx.nextAffordableWeapon)
    }

    @Test
    fun statusAndStageReplies_includeLiveNumbersInArAndEn() {
        val ctx = AiGuideLiveContext.fromGameState(sampleProfile(cash = 1350L, highestStage = 6L), hud = null)
        val arStatus = SmartAiGuideEngine.answer("ما هو وضعي الحالي؟", ctx, isAr = true)
        assertTrue(arStatus.text.contains("1350"))
        assertTrue(arStatus.text.contains("12"))
        assertTrue(arStatus.text.contains("6"))
        assertEquals(AiGuideSource.OFFLINE, arStatus.source)

        val enStatus = SmartAiGuideEngine.answer("Give me my status summary", ctx, isAr = false)
        assertTrue(enStatus.text.contains("$1350"))
        assertTrue(enStatus.text.contains("Stage: 6"))
        assertTrue(enStatus.text.contains("Red9"))
    }

    @Test
    fun lowHpAndActiveBoss_triggerAlertMoodAndUrgentChips() {
        val profile = sampleProfile()
        val hud = HudSnapshot(
            hp = 20, maxHp = 100, stage = 5,
            bossActive = true, bossNameAr = "حارس الحديد", bossNameEn = "Iron Warden",
            bossHp = 600f, bossMaxHp = 1000f,
            ammoInMag = 0, ammoReserve = 0
        )
        val ctx = AiGuideLiveContext.fromGameState(profile, hud)
        val chips = SmartAiGuideEngine.contextualQuickTopics(ctx)
        assertTrue(chips.any { it.id == "boss" && it.urgent })
        assertTrue(chips.any { it.id == "heal_now" && it.urgent })
        assertTrue(chips.any { it.id == "ammo_now" && it.urgent })

        val bossReply = SmartAiGuideEngine.answer("كيف أهزم الزعيم؟", ctx, isAr = true)
        assertEquals(AiGuideMood.ALERT, bossReply.mood)
        assertTrue(bossReply.text.contains("حارس الحديد"))
        assertTrue(bossReply.text.contains("600/1000"))

        val hpReply = SmartAiGuideEngine.answer("How do I heal?", ctx, isAr = false)
        assertEquals(AiGuideMood.ALERT, hpReply.mood)
        assertTrue(hpReply.text.contains("20/100"))
    }

    @Test
    fun bossBlockedStage_givesClearUnlockAdvice() {
        val profile = sampleProfile(highestStage = 6L, bosses = emptyList())
        val ctx = AiGuideLiveContext.fromGameState(profile, hud = null)
        assertTrue(ctx.isStageBossBlocked)
        val reply = SmartAiGuideEngine.answer("خطة المرحلة الحالية", ctx, isAr = true)
        assertEquals(AiGuideMood.ALERT, reply.mood)
        assertTrue(reply.text.contains("5"))
    }

    @Test
    fun weaponsCraftShopAndFallback_returnAccurateContextAwareReplies() {
        val ctx = AiGuideLiveContext.fromGameState(sampleProfile(cash = 950L, scrap = 6L, gunpowder = 5L), hud = null)
        val wReply = SmartAiGuideEngine.answer("What weapon should I buy?", ctx, isAr = false)
        assertTrue(wReply.text.contains("$950"))
        assertTrue(wReply.text.contains("Red9"))

        val bReply = SmartAiGuideEngine.answer("حقيبتي والتصنيع", ctx, isAr = true)
        assertTrue(bReply.text.contains("خردة 6"))
        assertTrue(bReply.text.contains("ذخيرة"))

        val sReply = SmartAiGuideEngine.answer("المتجر والأسعار", ctx, isAr = true)
        assertTrue(sReply.text.contains("$950"))

        val greet = SmartAiGuideEngine.answer("مرحبا", ctx, isAr = true)
        assertEquals(AiGuideMood.HAPPY, greet.mood)

        val fallback = SmartAiGuideEngine.answer("xyzzy12345", ctx, isAr = false)
        assertTrue(fallback.text.contains("Stage 6"))
        assertTrue(fallback.text.contains("Red9"))

        val sysPrompt = SmartAiGuideEngine.buildOnlineSystemPrompt(ctx, isAr = true)
        assertTrue(sysPrompt.contains("ZS-998877"))
        assertTrue(sysPrompt.contains("Arabic"))
    }

    @Test
    fun prefsStore_persistsSettingsAndDefaultsNonIntrusive() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val store = AiGuidePrefsStore(ctx)
        val defaults = store.load()
        assertFalse(defaults.autoTipsEnabled)
        assertTrue(defaults.showFloatingOrb)
        assertEquals(AiGuideLang.AUTO, defaults.preferredLang)

        val custom = AiGuideSettings(
            preferredLang = AiGuideLang.EN,
            voiceOutputEnabled = false,
            speechRate = 1.25f,
            onlineAiPreferred = true,
            autoTipsEnabled = false,
            showFloatingOrb = false
        )
        store.save(custom)
        val reloaded = AiGuidePrefsStore(ctx).load()
        assertEquals(AiGuideLang.EN, reloaded.preferredLang)
        assertFalse(reloaded.voiceOutputEnabled)
        assertEquals(1.25f, reloaded.speechRate, 0.001f)
        assertTrue(reloaded.onlineAiPreferred)
        assertFalse(reloaded.showFloatingOrb)
    }

    @Test
    fun voiceController_sanitizesSpeechAndReleasesSafely() {
        assertEquals("مرحبا أيها الناجي", AiGuideVoiceController.sanitizeForSpeech("📊 • مرحبا أيها الناجي 🔫"))
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val voice = AiGuideVoiceController(ctx)
        // Must NEVER listen automatically on creation (explicit Mic tap only)
        assertFalse(voice.isListening.value)
        assertEquals(0f, voice.rmsLevel.value, 0.001f)
        voice.updateSettings(AiGuideSettings(voiceOutputEnabled = false, speechRate = 1.15f))
        voice.speak("Test message", isAr = false)
        voice.stopSpeaking()
        voice.stopListening()
        voice.release()
        assertFalse(voice.isSpeaking.value)
        assertFalse(voice.isListening.value)
    }

    @Test
    fun voiceGreetings_autoDetectArabicEnglishAndPhoneticTranscripts() {
        val ctx = AiGuideLiveContext.fromGameState(sampleProfile(), hud = null)
        // English "Hello" spoken while game UI is Arabic
        val isArForHello = SmartAiGuideEngine.resolveIsAr("Hello", AiGuideLang.AUTO, gameIsAr = true)
        assertFalse(isArForHello)
        val helloReply = SmartAiGuideEngine.answer("Hello", ctx, isAr = isArForHello)
        assertEquals("Hello! How can I help you?", helloReply.text)
        assertEquals(AiGuideMood.HAPPY, helloReply.mood)

        // Arabic "مرحباً" (with diacritic) spoken while game UI is English
        val isArForMarhaba = SmartAiGuideEngine.resolveIsAr("مرحباً", AiGuideLang.AUTO, gameIsAr = false)
        assertTrue(isArForMarhaba)
        val marhabaReply = SmartAiGuideEngine.answer("مرحباً", ctx, isAr = isArForMarhaba)
        assertEquals("مرحباً! كيف يمكنني مساعدتك؟", marhabaReply.text)
        assertEquals(AiGuideMood.HAPPY, marhabaReply.mood)

        // Phonetic Arabic transcription of "Hello" ("هيلو" / "هلو") auto-detected as English
        assertFalse(SmartAiGuideEngine.resolveIsAr("هيلو", AiGuideLang.AUTO, gameIsAr = true))
        assertFalse(SmartAiGuideEngine.resolveIsAr("هلو", AiGuideLang.AUTO, gameIsAr = true))
        val phoneticReply = SmartAiGuideEngine.answer("هلو", ctx, isAr = false)
        assertEquals("Hello! How can I help you?", phoneticReply.text)

        // Multi-candidate STT selection picks recognized greeting cleanly
        val best = SmartAiGuideEngine.selectBestTranscript(listOf("haloo", "Hello", "hullo"))
        assertEquals("Hello", best)
    }

    @Test
    fun voiceGreeting_lowHpInMatchIncludesAlert() {
        val hud = HudSnapshot(hp = 18, maxHp = 100, stage = 2)
        val ctx = AiGuideLiveContext.fromGameState(sampleProfile(), hud = hud)
        val replyEn = SmartAiGuideEngine.answer("Hello", ctx, isAr = false)
        assertEquals(AiGuideMood.ALERT, replyEn.mood)
        assertTrue(replyEn.text.startsWith("Hello! How can I help you?"))
        assertTrue(replyEn.text.contains("18/100"))
    }
}
