package com.example

import com.example.engine.PbrShadingMath
import com.example.game.model.PlayerProfile
import com.example.game.tutorial.AiGuideEngine
import com.example.game.tutorial.TutorialCatalog
import com.example.game.tutorial.TutorialPersistence
import com.example.game.tutorial.TutorialProgressState
import com.example.game.tutorial.TutorialRewards
import com.example.game.tutorial.TutorialStage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class V2100TutorialAndGraphicsTest {

    @Test
    fun newPlayerAutoStartsButVeteranAccountNeverAutoStarts() {
        val brandNew = PlayerProfile(
            userId = "new_u1",
            playerId = "ZS-NEW1",
            highestStage = 1L,
            clearedStages = emptyList(),
            totalKills = 0L,
            ownedWeapons = listOf("RED9"),
            ownedEquipment = emptyList(),
            backpackTier = 1L
        )
        assertFalse(TutorialPersistence.isVeteranProfile(brandNew))
        assertTrue(TutorialPersistence.shouldAutoStart(brandNew, TutorialProgressState()))

        val veteranStage = brandNew.copy(highestStage = 3L, clearedStages = listOf(1L, 2L))
        assertTrue(TutorialPersistence.isVeteranProfile(veteranStage))
        assertFalse(TutorialPersistence.shouldAutoStart(veteranStage, TutorialProgressState()))

        val veteranKills = brandNew.copy(totalKills = 12L)
        assertFalse(TutorialPersistence.shouldAutoStart(veteranKills, TutorialProgressState()))

        val veteranWeapon = brandNew.copy(ownedWeapons = listOf("RED9", "SHOTGUN"))
        assertFalse(TutorialPersistence.shouldAutoStart(veteranWeapon, TutorialProgressState()))

        val veteranPack = brandNew.copy(backpackTier = 3L)
        assertFalse(TutorialPersistence.shouldAutoStart(veteranPack, TutorialProgressState()))
    }

    @Test
    fun tutorialMarkersSurviveOperationLogCapAndLogoutLogin() {
        val baseLogs = (1..55).map { "1700000000|OLD_OP_$it" }
        val updated = TutorialPersistence.applyMarkersToOperationLog(
            existingLog = baseLogs,
            stepIndex = 4,
            completed = false,
            skipped = false,
            rewardClaimed = false
        )
        assertEquals(50, updated.size)
        assertEquals(4, TutorialPersistence.extractStepFromLog(updated))

        // Completing replaces step marker and stores permanent TUT:DONE + TUT:REWARD_CLAIMED
        val doneLogs = TutorialPersistence.applyMarkersToOperationLog(
            existingLog = updated,
            stepIndex = TutorialCatalog.steps.lastIndex,
            completed = true,
            skipped = false,
            rewardClaimed = true
        )
        assertTrue(doneLogs.size <= 50)
        assertTrue(doneLogs.contains(TutorialRewards.MARKER_DONE))
        assertTrue(doneLogs.contains(TutorialRewards.MARKER_REWARD))

        // After logout/login with empty local tutorial state, cloud markers prevent restart or double reward
        val merged = TutorialPersistence.mergeState(
            local = TutorialProgressState(),
            cloudOpLog = doneLogs
        )
        assertTrue(merged.completed)
        assertTrue(merged.rewardClaimed)
        assertFalse(merged.active)
        assertFalse(TutorialPersistence.shouldAutoStart(PlayerProfile(operationLog = doneLogs), merged))
    }

    @Test
    fun monotonicMergeResumesFromHighestStepWithoutResettingCompletion() {
        val local = TutorialProgressState(currentStepIndex = 2, completed = false, skipped = false, rewardClaimed = false)
        val merged = TutorialPersistence.mergeState(
            local = local,
            cloudOpLog = listOf("TUT:STEP:5"),
            serverStep = 6,
            serverCompleted = false,
            serverSkipped = false,
            serverRewardClaimed = false
        )
        assertEquals(6, merged.currentStepIndex)
        assertFalse(merged.completed)

        val doneMerged = TutorialPersistence.mergeState(
            local = merged,
            cloudOpLog = emptyList(),
            serverStep = 0,
            serverCompleted = true,
            serverRewardClaimed = true
        )
        assertTrue(doneMerged.completed)
        assertTrue(doneMerged.rewardClaimed)
        assertFalse(doneMerged.active)
    }

    @Test
    fun tutorialCoversAllSevenRequestedStagesAndBalancedReward() {
        val stageNums = TutorialCatalog.steps.map { it.stage.number }.toSet()
        assertEquals(setOf(1, 2, 3, 4, 5, 6, 7), stageNums)
        assertEquals(7, TutorialStage.entries.size)
        assertTrue(TutorialRewards.REWARD_CASH in 200..1000)
        assertTrue(TutorialRewards.REWARD_GEMS in 5..25)
    }

    @Test
    fun offlineAiGuideAnswersArAndEnQueriesAccurately() {
        val step = TutorialCatalog.stepAt(0)
        val arMove = AiGuideEngine.answer("كيف أتحرك وأركض؟", step, isAr = true)
        assertTrue(arMove.contains("عصا") || arMove.contains("الركض"))

        val enBag = AiGuideEngine.answer("How do I upgrade my backpack?", step, isAr = false)
        assertTrue(enBag.lowercase().contains("backpack") && enBag.contains("3D"))

        val arReward = AiGuideEngine.answer("ما مكافأة التدريب؟", step, isAr = true)
        assertTrue(arReward.contains("${TutorialRewards.REWARD_CASH}") && arReward.contains("${TutorialRewards.REWARD_GEMS}"))

        val enFriends = AiGuideEngine.answer("How do I add a friend for Co-op?", step, isAr = false)
        assertTrue(enFriends.lowercase().contains("friend") && enFriends.lowercase().contains("co-op"))

        val arGfx = AiGuideEngine.answer("كيف أعدل الجرافيكس والظلال؟", step, isAr = true)
        assertTrue(arGfx.contains("Ultra") || arGfx.contains("فائقة"))
    }

    @Test
    fun pbrShadingMathIncludesGroundBounceGiAndKeepsSafeLuminance() {
        val base = floatArrayOf(0.4f, 0.45f, 0.5f)
        val undersideNoGi = PbrShadingMath.shadeLitPixel(base, normalY = -1f, nDotL = -0.6f, lightR = 1f, lightG = 0.95f, lightB = 0.9f, aoStrength = 0.35f)
        val undersideWithGi = PbrShadingMath.shadeLitPixel(base, normalY = -1f, nDotL = -0.6f, lightR = 1f, lightG = 0.95f, lightB = 0.9f, aoStrength = 1.0f)
        assertTrue(undersideWithGi[0] > undersideNoGi[0])
        assertTrue(undersideWithGi[1] > undersideNoGi[1])
        assertTrue(undersideWithGi[2] > undersideNoGi[2])
        assertTrue(PbrShadingMath.NORMAL_MAP_STRENGTH_HIGH > PbrShadingMath.NORMAL_MAP_STRENGTH)
        assertTrue(undersideWithGi.all { it in 0f..1f })
    }
}
