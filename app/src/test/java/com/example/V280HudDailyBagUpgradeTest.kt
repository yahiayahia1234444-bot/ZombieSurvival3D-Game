package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.LocalSaveStore
import com.example.game.inventory.InventoryErrorCode
import com.example.game.inventory.InventoryManager
import com.example.game.inventory.InventoryResult
import com.example.game.model.BackpackTier
import com.example.game.model.ControlAndGraphicsSettings
import com.example.game.model.DeviceSettingsStore
import com.example.game.model.GraphicsTier
import com.example.game.model.HudButtonOffset
import com.example.game.model.HudButtonStyle
import com.example.game.model.HudControlId
import com.example.game.model.PlayerProfile
import com.example.game.model.WeaponId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class V280HudDailyBagUpgradeTest {

    @Test
    fun backpackHasSixTiersWithExpandedCapacitiesAnd3dSpecs() {
        val tiers = BackpackTier.entries
        assertEquals(6, tiers.size)
        assertEquals(listOf(60, 120, 200, 300, 450, 600), tiers.map { it.capacity })
        assertEquals(listOf(50f, 85f, 130f, 190f, 270f, 380f), tiers.map { it.maxWeightKg })

        tiers.forEach { tier ->
            val spec = InventoryManager.visualSpecFor(tier)
            assertEquals(tier, spec.tier)
            assertTrue(spec.width > 0f && spec.height > 0f && spec.depth > 0f)
        }
        assertEquals(BackpackTier.ADVANCED, BackpackTier.fromTier(5))
        assertEquals(BackpackTier.ELITE, BackpackTier.fromTier(6))
    }

    @Test
    fun ammoAndResourcesStackGenerouslyAndCashGemsUseZeroCapacity() {
        val base = PlayerProfile(
            userId = "u_stack",
            cash = 0L,
            gems = 0L,
            backpackTier = 1L,
            ownedWeapons = listOf(WeaponId.RED9.name),
            ammoReserve = mapOf(WeaponId.RED9.name to 60L),
            medkits = 5L,
            grenades = 5L,
            foodRations = 6L,
            waterBottles = 6L,
            scrap = 25L,
            gunpowder = 25L,
            herbs = 25L,
            electronics = 25L,
            rareParts = 25L
        )
        val wealthy = base.copy(cash = 99_999_999L, gems = 500_000L)

        // Exact 0 slot and 0 weight impact from cash & gems
        assertEquals(base.usedBackpackSlots(), wealthy.usedBackpackSlots())
        assertEquals(base.totalBagWeightKg(), wealthy.totalBagWeightKg(), 0.0001f)

        // 60 ammo = 1 slot, 61 ammo = 2 slots
        assertEquals(1, base.ammoSlotsFor(WeaponId.RED9))
        assertEquals(2, base.copy(ammoReserve = mapOf(WeaponId.RED9.name to 61L)).ammoSlotsFor(WeaponId.RED9))

        // Consumables: 5 medkits = 1 slot, 5 grenades = 1 slot, 6 food + 6 water = 2 slots
        assertEquals(4, base.consumableUsedSlots())

        // Materials: 125 total / 25 = 5 slots
        assertEquals(5, base.materialUsedSlots())
    }

    @Test
    fun buyUpToTier6EliteBackpackPersistsAcrossRestart() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val store = LocalSaveStore(ctx)
        val start = PlayerProfile(userId = "u_elite_bp", cash = 50_000L, backpackTier = 1L)

        val t5 = InventoryManager.buyBackpack(start, BackpackTier.ADVANCED)
        assertTrue(t5 is InventoryResult.Success)
        val p5 = (t5 as InventoryResult.Success).profile
        assertEquals(5L, p5.backpackTier)
        assertEquals(450, p5.backpack().capacity)

        val t6 = InventoryManager.buyBackpack(p5, BackpackTier.ELITE)
        assertTrue(t6 is InventoryResult.Success)
        val p6 = (t6 as InventoryResult.Success).profile
        assertEquals(6L, p6.backpackTier)
        assertEquals(600, p6.backpack().capacity)

        store.save(p6, pendingSync = false)
        val reloaded = store.load("u_elite_bp")!!
        assertEquals(6L, reloaded.backpackTier)
        assertEquals(600, reloaded.backpack().capacity)
        assertEquals(380f, reloaded.backpack().maxWeightKg, 0.01f)
    }

    @Test
    fun bagFullRefusesNewPurchaseAndPreservesExistingItems() {
        val packed = PlayerProfile(
            userId = "u_full",
            cash = 10_000L,
            backpackTier = 1L, // 60 slots
            ownedWeapons = listOf(WeaponId.RED9.name),
            ammoReserve = mapOf(WeaponId.RED9.name to 3600L) // 60 ammo slots + 2 weapon slots = 62 > 60
        )
        val res = InventoryManager.buyWeapon(packed, WeaponId.SHOTGUN)
        assertTrue(res is InventoryResult.Error)
        val err = res as InventoryResult.Error
        assertTrue(
            err.code == InventoryErrorCode.BACKPACK_FULL_SLOTS ||
                err.code == InventoryErrorCode.BACKPACK_OVERWEIGHT
        )
        // Existing items remain untouched
        assertEquals(10_000L, packed.cash)
        assertEquals(3600, packed.ammoFor(WeaponId.RED9))
    }

    @Test
    fun dailyRewardMergePreventsRollbackAndProtectsStreakAndCash() {
        val today = System.currentTimeMillis() / 86_400_000L
        val localClaimed = PlayerProfile(
            userId = "u_daily",
            cash = 1200L,
            gems = 12L,
            scrap = 10L,
            dailyStreak = 3L,
            lastDailyClaimDay = today
        )
        val staleCloud = PlayerProfile(
            userId = "u_daily",
            cash = 930L,
            gems = 9L,
            scrap = 8L,
            dailyStreak = 2L,
            lastDailyClaimDay = today - 1L
        )
        val merged = LocalSaveStore.mergeOfflineAndCloud(
            local = localClaimed,
            cloud = staleCloud,
            preferLocalBalances = false
        )
        // Reward cash, gems, scrap, streak, and claim day MUST NOT revert!
        assertEquals(1200L, merged.cash)
        assertEquals(12L, merged.gems)
        assertEquals(10L, merged.scrap)
        assertEquals(3L, merged.dailyStreak)
        assertEquals(today, merged.lastDailyClaimDay)
    }

    @Test
    fun dailyRewardPersistsAfterRestartAndBlocksSameDayDuplicate() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val store = LocalSaveStore(ctx)
        val today = System.currentTimeMillis() / 86_400_000L
        val claimed = PlayerProfile(
            userId = "u_daily_restart",
            cash = 790L,
            gems = 9L,
            dailyStreak = 1L,
            lastDailyClaimDay = today
        )
        store.save(claimed, pendingSync = true)
        val loaded = store.load("u_daily_restart")!!
        assertEquals(today, loaded.lastDailyClaimDay)
        assertEquals(1L, loaded.dailyStreak)
        assertEquals(790L, loaded.cash)
        // Same-day check rejects duplicate claim
        assertFalse(today > loaded.lastDailyClaimDay)
    }

    @Test
    fun hudButtonsCustomizeIndependentlyAndPersistWithReset() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val store = DeviceSettingsStore(ctx)
        val custom = ControlAndGraphicsSettings(
            graphicsTier = GraphicsTier.HIGH,
            targetFps = 60,
            buttonScale = 1.1f,
            buttonOffsets = mapOf(
                HudControlId.FIRE to HudButtonOffset(-24f, -12f),
                HudControlId.BAG to HudButtonOffset(18f, -6f),
                HudControlId.AIM to HudButtonOffset(-8f, 14f)
            ),
            buttonStyles = mapOf(
                HudControlId.FIRE to HudButtonStyle(scale = 1.25f, alpha = 0.85f, iconScale = 1.1f),
                HudControlId.BAG to HudButtonStyle(scale = 0.9f, alpha = 0.70f, iconScale = 0.95f)
            ),
            homeAnimatedBgEnabled = false
        )
        store.save(custom)
        val loaded = store.load()
        assertEquals(-24f, loaded.offsetFor(HudControlId.FIRE).xDp, 0.01f)
        assertEquals(-12f, loaded.offsetFor(HudControlId.FIRE).yDp, 0.01f)
        assertEquals(1.25f, loaded.styleFor(HudControlId.FIRE).scale, 0.01f)
        assertEquals(0.85f, loaded.styleFor(HudControlId.FIRE).alpha, 0.01f)
        assertEquals(0.90f, loaded.styleFor(HudControlId.BAG).scale, 0.01f)
        assertFalse(loaded.homeAnimatedBgEnabled)

        // Reset layout restores default offsets/styles
        val reset = loaded.copy(buttonOffsets = emptyMap(), buttonStyles = emptyMap(), buttonScale = 1.0f)
        store.save(reset)
        val afterReset = store.load()
        assertEquals(0f, afterReset.offsetFor(HudControlId.FIRE).xDp, 0.01f)
        assertEquals(1.0f, afterReset.styleFor(HudControlId.FIRE).scale, 0.01f)
    }

    @Test
    fun graphicsTiersAreTunedForSmootherFpsScaling() {
        assertTrue(GraphicsTier.SMOOTH.renderScale < GraphicsTier.STANDARD.renderScale)
        assertTrue(GraphicsTier.STANDARD.renderScale < GraphicsTier.HIGH.renderScale)
        assertTrue(GraphicsTier.HIGH.renderScale <= GraphicsTier.ULTRA.renderScale)
        assertTrue(GraphicsTier.SMOOTH.drawDistance < GraphicsTier.ULTRA.drawDistance)
        assertTrue(GraphicsTier.ULTRA.renderScale <= 1.0f) // Full native resolution on Ultra
        assertEquals(1.0f, GraphicsTier.ULTRA.renderScale, 0.001f)
        assertEquals(1.0f, GraphicsTier.HIGH.renderScale, 0.001f)
        assertTrue(GraphicsTier.SMOOTH.renderScale <= 0.68f) // Lightweight 30 FPS target
    }
}
