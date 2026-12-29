package com.example

import com.example.data.LocalSaveStore
import com.example.data.generateStablePlayerId
import com.example.game.inventory.InventoryManager
import com.example.game.inventory.InventoryResult
import com.example.game.model.AppLanguage
import com.example.game.model.PlayerProfile
import com.example.game.model.WeaponId
import com.example.ui.components.classifyFeedbackToast
import com.example.viewmodel.FeedbackSeverity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V270CompatAndFeedbackTest {

    @Test
    fun feedbackClassifier_assignsErrorSeverityTitleAndRetry_forPurchaseFailure() {
        var retried = false
        val toast = classifyFeedbackToast(
            message = "الرصيد غير كافٍ على الخادم",
            isError = true,
            language = AppLanguage.AR,
            retryAction = { retried = true }
        )
        assertEquals(FeedbackSeverity.ERROR, toast.severity)
        assertTrue(toast.isError)
        assertEquals("رصيد غير كافٍ", toast.title)
        assertNotNull(toast.retryAction)
        toast.retryAction?.invoke()
        assertTrue(retried)
    }

    @Test
    fun feedbackClassifier_marksVerifyingAsInfo_notFalseSuccess() {
        val toast = classifyFeedbackToast(
            message = "جارٍ التحقق من شراء السلاح على الخادم...",
            isError = false,
            language = AppLanguage.AR
        )
        assertEquals(FeedbackSeverity.INFO, toast.severity)
        assertFalse(toast.isError)
        assertEquals("جارٍ التحقق", toast.title)
    }

    @Test
    fun feedbackClassifier_handlesCapacityAndSaveInEnglish() {
        val full = classifyFeedbackToast(
            message = "Backpack capacity is full",
            isError = true,
            language = AppLanguage.EN
        )
        assertEquals(FeedbackSeverity.ERROR, full.severity)
        assertEquals("Backpack Capacity", full.title)

        val saved = classifyFeedbackToast(
            message = "Saved locally (cloud sync pending)",
            isError = false,
            language = AppLanguage.EN
        )
        assertEquals(FeedbackSeverity.INFO, saved.severity)
        assertFalse(saved.isError)
    }

    @Test
    fun atomicPurchase_insufficientFunds_neverDeductsOrGrantsWeapon() {
        val profile = PlayerProfile(
            userId = "u1",
            playerId = generateStablePlayerId("u1"),
            cash = 100L,
            ownedWeapons = listOf("RED9")
        )
        val res = InventoryManager.buyWeapon(profile, WeaponId.SMG, specialOffer = false)
        assertTrue(res is InventoryResult.Error)
        assertEquals(100L, profile.cash)
        assertEquals(listOf("RED9"), profile.ownedWeapons)
    }

    @Test
    fun atomicPurchase_duplicateWeapon_isRejectedWithoutCharging() {
        val profile = PlayerProfile(
            userId = "u2",
            playerId = generateStablePlayerId("u2"),
            cash = 5000L,
            ownedWeapons = listOf("RED9", "SMG")
        )
        val res = InventoryManager.buyWeapon(profile, WeaponId.SMG, specialOffer = false)
        assertTrue(res is InventoryResult.Error)
        assertEquals(5000L, profile.cash)
    }

    @Test
    fun playerId_isDeterministicAndStableAcrossSessions() {
        val id1 = generateStablePlayerId("firebase-uid-12345")
        val id2 = generateStablePlayerId("firebase-uid-12345")
        assertEquals(id1, id2)
        assertTrue(id1.startsWith("ZS-"))
        assertEquals(11, id1.length)
    }

    @Test
    fun guestToCloudMerge_preservesAllOwnedWeaponsWithoutDuplicates() {
        val guest = PlayerProfile(
            userId = LocalSaveStore.OFFLINE_USER_ID,
            playerId = generateStablePlayerId(LocalSaveStore.OFFLINE_USER_ID),
            cash = 900L,
            highestStage = 5L,
            clearedStages = listOf(1L, 2L, 3L, 4L),
            ownedWeapons = listOf("RED9", "SHOTGUN")
        )
        val cloud = PlayerProfile(
            userId = "cloud-u1",
            playerId = generateStablePlayerId("cloud-u1"),
            cash = 1500L,
            highestStage = 3L,
            clearedStages = listOf(1L, 2L),
            ownedWeapons = listOf("RED9", "SMG")
        )
        val merged = LocalSaveStore.mergeOfflineAndCloud(
            local = guest.copy(userId = cloud.userId, playerId = cloud.playerId),
            cloud = cloud,
            preferLocalBalances = false
        )
        assertEquals(cloud.playerId, merged.playerId)
        assertTrue(merged.ownedWeapons.contains("RED9"))
        assertTrue(merged.ownedWeapons.contains("SMG"))
        assertTrue(merged.ownedWeapons.contains("SHOTGUN"))
        assertEquals(merged.ownedWeapons.size, merged.ownedWeapons.distinct().size)
        assertEquals(5L, merged.highestStage)
        assertTrue(merged.clearedStages.containsAll(listOf(1L, 2L, 3L, 4L)))
    }

    @Test
    fun clearedStageCheck_preventsDuplicateFirstClearRewards() {
        val profile = PlayerProfile(
            userId = "u3",
            playerId = generateStablePlayerId("u3"),
            clearedStages = listOf(1L, 2L)
        )
        assertTrue(profile.isStageCleared(2))
        assertFalse(profile.isStageCleared(3))
    }
}
