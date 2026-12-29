package com.example

import com.example.data.ANDROID_DEBUG_KEY_HASH_HINT
import com.example.data.AuthErrorMapper
import com.example.data.FacebookAuthBridge
import com.example.data.LocalSaveStore
import com.example.data.facebookMissingConfigKeys
import com.example.data.generateStablePlayerId
import com.example.data.isFacebookConfigured
import com.example.game.model.PlayerProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class V290AuthFixTest {

    @Test
    fun facebookConfigReportsMissingKeysHonestly() {
        val ctx = RuntimeEnvironment.getApplication()
        val missing = facebookMissingConfigKeys(ctx)
        assertFalse(isFacebookConfigured(ctx))
        assertTrue(missing.contains("facebook_app_id"))
        assertTrue(missing.contains("facebook_client_token"))
        assertTrue(missing.contains("fb_login_protocol_scheme"))
    }

    @Test
    fun facebookAuthBridgeRejectsExpiredFallbackTokenAndClearsProperly() {
        FacebookAuthBridge.clear()
        assertEquals("", FacebookAuthBridge.currentActiveToken(nowMs = 1_000L))

        FacebookAuthBridge.storeVerifiedToken("valid_fallback_token", expiresAtMs = 10_000L)
        assertEquals("valid_fallback_token", FacebookAuthBridge.currentActiveToken(nowMs = 5_000L))

        // At/after expiry token must be cleared and never returned
        assertEquals("", FacebookAuthBridge.currentActiveToken(nowMs = 10_000L))
        assertEquals("", FacebookAuthBridge.lastAccessToken)
        assertEquals(0L, FacebookAuthBridge.lastAccessTokenExpiresAtMs)
    }

    @Test
    fun authErrorMapperHandlesFacebookAndAppleAndFirebaseErrorsActionably() {
        val fbKeyHash = AuthErrorMapper.map("facebook", null, "Invalid key hash abc does not match")
        assertFalse(fbKeyHash.cancelled)
        assertEquals("FB_KEY_HASH_MISMATCH", fbKeyHash.code)
        assertTrue(fbKeyHash.message.contains(ANDROID_DEBUG_KEY_HASH_HINT))

        val fbNotEnabled = AuthErrorMapper.map("facebook", "ERROR_OPERATION_NOT_ALLOWED", null)
        assertFalse(fbNotEnabled.cancelled)
        assertTrue(fbNotEnabled.message.contains("firebaseapp.com/__/auth/handler"))

        val fbCollision = AuthErrorMapper.map("facebook", "ERROR_CREDENTIAL_ALREADY_IN_USE", null, linkToCurrentUser = true)
        assertFalse(fbCollision.cancelled)
        assertEquals("ERROR_CREDENTIAL_ALREADY_IN_USE", fbCollision.code)
        assertTrue(fbCollision.message.contains("مكررة"))

        val fbAlreadyLinked = AuthErrorMapper.map("facebook", "ERROR_PROVIDER_ALREADY_LINKED", null)
        assertEquals("ERROR_PROVIDER_ALREADY_LINKED", fbAlreadyLinked.code)

        val appleNotEnabled = AuthErrorMapper.map("apple", "ERROR_OPERATION_NOT_ALLOWED", null)
        assertFalse(appleNotEnabled.cancelled)
        assertTrue(appleNotEnabled.message.contains("Apple"))
        assertTrue(appleNotEnabled.message.contains(".p8"))

        val appleCollision = AuthErrorMapper.map("apple", "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL", null)
        assertEquals("ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL", appleCollision.code)
        assertTrue(appleCollision.message.contains("Player ID"))

        val appleCancel = AuthErrorMapper.map("apple", "ERROR_WEB_CONTEXT_CANCELED", "Canceled by user")
        assertTrue(appleCancel.cancelled)

        val netErr = AuthErrorMapper.map("google", "ERROR_NETWORK_REQUEST_FAILED", "network error", isArabic = false)
        assertFalse(netErr.cancelled)
        assertTrue(netErr.message.contains("Network"))
    }

    @Test
    fun stablePlayerIdIsDeterministicAndMatchesFormat() {
        val pid1 = generateStablePlayerId("firebase_uid_alpha_123")
        val pid2 = generateStablePlayerId("firebase_uid_alpha_123")
        val pid3 = generateStablePlayerId("firebase_uid_beta_456")
        assertEquals(pid1, pid2)
        assertTrue(pid1.matches(Regex("^ZS-[A-Z2-9]{8}$")))
        assertFalse(pid1 == pid3)
    }

    @Test
    fun mergeOfflineAndCloudPreservesPlayerIdProvidersCashGemsBackpackAndStages() {
        val localGuest = PlayerProfile(
            userId = "offline_guest",
            playerId = "ZS-LOCAL123",
            displayName = "FaresGuest",
            cash = 2_400L,
            gems = 25L,
            highestStage = 5L,
            clearedStages = listOf(1L, 2L, 3L, 4L),
            ownedWeapons = listOf("RED9", "SMG", "AK_47"),
            backpackTier = 3L,
            authProviders = listOf("google.com")
        )
        val cloudAccount = PlayerProfile(
            userId = "uid_cloud_99",
            playerId = "ZS-CLOUD999",
            displayName = "Survivor",
            photoUrl = "https://example.com/avatar.png",
            facebookId = "9988776655",
            cash = 1_800L,
            gems = 40L,
            highestStage = 3L,
            clearedStages = listOf(1L, 2L),
            ownedWeapons = listOf("RED9", "SHOTGUN"),
            backpackTier = 2L,
            authProviders = listOf("facebook.com", "apple.com")
        )

        val merged = LocalSaveStore.mergeOfflineAndCloud(
            local = localGuest,
            cloud = cloudAccount,
            preferLocalBalances = false
        )
        assertEquals("ZS-CLOUD999", merged.playerId)
        assertEquals("FaresGuest", merged.displayName)
        assertEquals("9988776655", merged.facebookId)
        assertEquals("https://example.com/avatar.png", merged.photoUrl)
        assertTrue(merged.authProviders.containsAll(listOf("facebook.com", "apple.com", "google.com")))
        assertEquals(merged.authProviders.size, merged.authProviders.distinct().size)
        assertEquals(2_400L, merged.cash)
        assertEquals(40L, merged.gems)
        assertEquals(5L, merged.highestStage)
        assertEquals(3L, merged.backpackTier)
        assertEquals(listOf(1L, 2L, 3L, 4L), merged.clearedStages)
        assertTrue(merged.ownedWeapons.containsAll(listOf("RED9", "SMG", "AK_47", "SHOTGUN")))
    }
}
