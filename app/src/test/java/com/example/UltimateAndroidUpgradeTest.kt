package com.example

import com.example.data.GameServerClient
import com.example.engine.SoundEngine
import com.example.game.guide.AiGuideLang
import com.example.game.guide.AiGuideLiveContext
import com.example.game.guide.SmartAiGuideEngine
import com.example.game.model.CampaignCatalog
import com.example.game.model.ChapterId
import com.example.game.model.ControlAndGraphicsSettings
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UltimateAndroidUpgradeTest {

    @Test
    fun aiGuideLangCyclesAutoArFrEnAuto() {
        assertEquals(AiGuideLang.AR, AiGuideLang.AUTO.next())
        assertEquals(AiGuideLang.FR, AiGuideLang.AR.next())
        assertEquals(AiGuideLang.EN, AiGuideLang.FR.next())
        assertEquals(AiGuideLang.AUTO, AiGuideLang.EN.next())
        assertEquals(AiGuideLang.FR, AiGuideLang.fromCode("fr"))
        assertEquals("Français", AiGuideLang.FR.label("FR"))
    }

    @Test
    fun smartAiGuideDetectsArFrEnAndRepliesOffline() {
        val ctx = AiGuideLiveContext(
            playerName = "Nadia",
            stage = 5,
            zoneNameAr = "المدينة المهجورة",
            zoneNameEn = "Abandoned City",
            hp = 82,
            maxHp = 100,
            cash = 1250L,
            ammoInMag = 10,
            ammoMaxMag = 12,
            ammoReserve = 48
        )

        assertEquals("AR", SmartAiGuideEngine.resolveLangCode("مرحبا كيف أستخدم الحقيبة؟", AiGuideLang.AUTO, fallbackLang = "EN"))
        assertEquals("FR", SmartAiGuideEngine.resolveLangCode("Bonjour, quelle arme dois-je utiliser ?", AiGuideLang.AUTO, fallbackLang = "AR"))
        assertEquals("EN", SmartAiGuideEngine.resolveLangCode("Hello where are the public rooms?", AiGuideLang.AUTO, fallbackLang = "AR"))
        assertEquals("FR", SmartAiGuideEngine.resolveLangCode("123", AiGuideLang.FR, fallbackLang = "EN"))

        val frReply = SmartAiGuideEngine.answerTrilingual("Bonjour, parle-moi des armes", ctx, "FR")
        assertTrue(frReply.text.contains("Arme active"))
        assertTrue(frReply.text.contains("10/12"))

        val arReply = SmartAiGuideEngine.answerTrilingual("مرحبا الغرف", ctx, "AR")
        assertTrue(arReply.text.contains("غرف") || arReply.text.contains("المرحلة"))

        val enReply = SmartAiGuideEngine.answerTrilingual("weather settings", ctx, "EN")
        assertTrue(enReply.text.contains("weather", ignoreCase = true) || enReply.text.contains("Settings", ignoreCase = true))
    }

    @Test
    fun campaignCatalogRetains8ChaptersAnd400Stages() {
        assertEquals(400, CampaignCatalog.TOTAL_STAGES)
        assertEquals(8, ChapterId.entries.size)
        assertEquals(1, CampaignCatalog.stage(1).stageNumber)
        assertEquals(400, CampaignCatalog.stage(400).stageNumber)
    }

    @Test
    fun publicRoomsJsonParserHandlesPrivateAndPublicEntries() {
        val raw = """
            [
              {
                "roomId": "rm_1",
                "inviteCode": "ABC123",
                "roomName": "Cairo Squad",
                "hostName": "Omar",
                "mode": "PVP",
                "stage": 3,
                "isPublic": true,
                "joinPolicy": "OPEN",
                "hasPassword": true,
                "playerCount": 2,
                "maxPlayers": 4,
                "minPlayersToStart": 2,
                "status": "WAITING"
              }
            ]
        """.trimIndent()
        val client = GameServerClient()
        val parsed = client.parsePublicRooms(JSONArray(raw))
        assertEquals(1, parsed.size)
        assertEquals("ABC123", parsed[0].inviteCode)
        assertEquals("Cairo Squad", parsed[0].roomName)
        assertEquals("PVP", parsed[0].mode)
        assertTrue(parsed[0].hasPassword)
        assertEquals(2, parsed[0].minPlayersToStart)
        client.disconnect()
    }

    @Test
    fun soundEngineAndControlSettingsClampAudioChannels() {
        val sound = SoundEngine()
        sound.sfxVolume = 1.7f
        sound.ambientVolume = -0.5f
        sound.voiceAiVolume = 0.72f
        assertEquals(1.0f, sound.sfxVolume, 0.001f)
        assertEquals(0.0f, sound.ambientVolume, 0.001f)
        assertEquals(0.72f, sound.voiceAiVolume, 0.001f)

        val defaults = ControlAndGraphicsSettings()
        assertEquals("AUTO", defaults.weatherPreference)
        assertTrue(defaults.dayNightEnabled)
        assertTrue(defaults.sfxVolume in 0f..1f)
        assertTrue(defaults.ambientVolume in 0f..1f)
        assertTrue(defaults.voiceAiVolume in 0f..1f)
    }
}
