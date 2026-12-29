package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.LocalSaveStore
import com.example.engine.SimMatchSummary
import com.example.game.inventory.InventoryErrorCode
import com.example.game.inventory.InventoryManager
import com.example.game.inventory.InventoryResult
import com.example.game.model.BackpackTier
import com.example.game.model.CraftRecipeId
import com.example.game.model.PlayerProfile
import com.example.game.model.TreasureId
import com.example.game.model.WeaponId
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
class V240InventoryManagerTest {

    @Test
    fun backpackTiers_visualSpecsAndCapacitiesScaleStrictlyFromT1ToT4() {
        val t1 = InventoryManager.visualSpecFor(BackpackTier.STARTER)
        val t2 = InventoryManager.visualSpecFor(BackpackTier.TACTICAL)
        val t3 = InventoryManager.visualSpecFor(BackpackTier.MILITARY)
        val t4 = InventoryManager.visualSpecFor(BackpackTier.VAULT)

        assertTrue(t2.width > t1.width && t3.width > t2.width && t4.width > t3.width)
        assertTrue(t2.height > t1.height && t3.height > t2.height && t4.height > t3.height)
        assertTrue(t2.depth > t1.depth && t3.depth > t2.depth && t4.depth > t3.depth)

        assertTrue(BackpackTier.TACTICAL.capacity > BackpackTier.STARTER.capacity)
        assertTrue(BackpackTier.MILITARY.capacity > BackpackTier.TACTICAL.capacity)
        assertTrue(BackpackTier.VAULT.capacity > BackpackTier.MILITARY.capacity)

        assertTrue(BackpackTier.TACTICAL.maxWeightKg > BackpackTier.STARTER.maxWeightKg)
        assertTrue(BackpackTier.MILITARY.maxWeightKg > BackpackTier.TACTICAL.maxWeightKg)
        assertTrue(BackpackTier.VAULT.maxWeightKg > BackpackTier.MILITARY.maxWeightKg)

        // Progressive 3D attachments
        assertFalse(t1.hasSidePouches)
        assertTrue(t2.hasSidePouches && !t2.hasTopBedroll)
        assertTrue(t3.hasSidePouches && t3.hasTopBedroll && t3.hasRadioAntenna && !t3.hasExoFrame)
        assertTrue(t4.hasSidePouches && t4.hasTopBedroll && t4.hasRadioAntenna && t4.hasExoFrame && t4.hasSideCanisters && t4.hasGlowStrip)
    }

    @Test
    fun purchaseLimits_enforceCashSlotsAndWeightAndUpgradeUnlocksSpace() {
        val heavyProfile = PlayerProfile(
            userId = "inv_weight_test",
            cash = 50_000L,
            backpackTier = 1L,
            medkits = 80L,
            grenades = 80L,
            scrap = 100L,
            gunpowder = 100L,
            herbs = 100L,
            electronics = 100L,
            rareParts = 80L
        )
        val snapBefore = InventoryManager.snapshot(heavyProfile)
        assertTrue("Expected starter pack to hit weight or slot limit", snapBefore.usedWeightKg > 45f)

        // Buying a heavy weapon while near T1 limit should be blocked
        val blocked = InventoryManager.buyWeapon(heavyProfile, WeaponId.BAZOOKA)
        assertTrue(
            "Expected OVERWEIGHT or FULL_SLOTS error, got $blocked",
            blocked is InventoryResult.Error && (
                blocked.code == InventoryErrorCode.BACKPACK_OVERWEIGHT ||
                    blocked.code == InventoryErrorCode.BACKPACK_FULL_SLOTS
                )
        )

        // Upgrading to VAULT (T4) increases both capacity and maxWeightKg and updates 3D visual spec
        val upgraded = InventoryManager.buyBackpack(heavyProfile, BackpackTier.VAULT)
        assertTrue(upgraded is InventoryResult.Success)
        val afterProfile = (upgraded as InventoryResult.Success).profile
        val afterSnap = InventoryManager.snapshot(afterProfile)
        assertEquals(BackpackTier.VAULT, afterSnap.backpackTier)
        assertEquals(BackpackTier.VAULT, afterSnap.visualSpec.tier)
        assertEquals(300, afterSnap.maxSlots)
        assertEquals(190f, afterSnap.maxWeightKg, 0.01f)

        // Now purchase succeeds cleanly
        val bought = InventoryManager.buyWeapon(afterProfile, WeaponId.BAZOOKA)
        assertTrue("Expected buyWeapon to succeed after T4 upgrade, got $bought", bought is InventoryResult.Success)
        val boughtProfile = (bought as InventoryResult.Success).profile
        assertTrue(boughtProfile.ownsWeapon(WeaponId.BAZOOKA))
        assertEquals(afterProfile.cash - WeaponId.BAZOOKA.price, boughtProfile.cash)
    }

    @Test
    fun craftingAndConsumablesAndDiscard_updateSlotsAndWeightAtomically() {
        val base = PlayerProfile(
            userId = "inv_craft_test",
            cash = 2_000L,
            backpackTier = 2L,
            medkits = 2L,
            grenades = 2L,
            foodRations = 3L,
            waterBottles = 3L,
            scrap = 10L,
            gunpowder = 10L,
            herbs = 10L,
            electronics = 10L,
            rareParts = 5L
        )
        val craftRes = InventoryManager.craft(base, CraftRecipeId.CRAFT_MEDKIT)
        assertTrue(craftRes is InventoryResult.Success)
        val crafted = (craftRes as InventoryResult.Success).profile
        assertEquals(3L, crafted.medkits)
        assertEquals(base.herbs - CraftRecipeId.CRAFT_MEDKIT.herbCost, crafted.herbs)

        val snapFull = InventoryManager.snapshot(crafted)
        val foodRes = InventoryManager.useFood(crafted) as InventoryResult.Success
        val waterRes = InventoryManager.useWater(foodRes.profile) as InventoryResult.Success
        val medRes = InventoryManager.useMedkit(waterRes.profile) as InventoryResult.Success
        val dropRareRes = InventoryManager.discardItem(medRes.profile, "RARE_PARTS", 2) as InventoryResult.Success
        val snapAfter = InventoryManager.snapshot(dropRareRes.profile)

        assertEquals(2L, dropRareRes.profile.foodRations)
        assertEquals(2L, dropRareRes.profile.waterBottles)
        assertEquals(2L, dropRareRes.profile.medkits)
        assertEquals(3L, dropRareRes.profile.rareParts)
        assertTrue("Expected weight to decrease after using/dropping items", snapAfter.usedWeightKg < snapFull.usedWeightKg)

        // Insufficient materials rejected
        val poor = base.copy(scrap = 0L, gunpowder = 0L, herbs = 0L, electronics = 0L)
        val failCraft = InventoryManager.craft(poor, CraftRecipeId.CRAFT_AMMO)
        assertTrue(failCraft is InventoryResult.Error && failCraft.code == InventoryErrorCode.INSUFFICIENT_MATERIALS)
    }

    @Test
    fun slotSwapReorderAndSanitize_preventDuplicationLossOrOrphans() {
        val dirty = PlayerProfile(
            userId = "inv_dirty_test",
            ownedWeapons = listOf("RED9", "RED9", "GLOCK_19", "GLOCK_19", "BERETTA_M9"),
            weaponBagOrder = listOf("UNKNOWN_GUN", "BERETTA_M9", "BERETTA_M9", "RED9"),
            primaryWeaponSlot = "GHOST_WEAPON",
            secondaryWeaponSlot = "GHOST_WEAPON",
            equippedWeapon = "GHOST_WEAPON",
            ammoReserve = mapOf("RED9" to -15L, "GLOCK_19" to 40L),
            medkits = -5L,
            grenades = -2L,
            foodRations = -1L,
            waterBottles = -3L,
            scrap = -4L,
            rareParts = -9L
        )
        val clean = InventoryManager.sanitize(dirty)
        assertEquals(listOf("RED9", "GLOCK_19", "BERETTA_M9"), clean.ownedWeapons)
        assertEquals(clean.ownedWeapons.size, clean.weaponBagOrder.size)
        assertTrue(clean.weaponBagOrder.containsAll(clean.ownedWeapons))
        assertTrue(clean.primaryWeaponSlot in clean.ownedWeapons)
        assertTrue(clean.secondaryWeaponSlot.isBlank() || clean.secondaryWeaponSlot != clean.primaryWeaponSlot)
        assertEquals(0L, clean.medkits)
        assertEquals(0L, clean.grenades)
        assertEquals(0L, clean.foodRations)
        assertEquals(0L, clean.waterBottles)
        assertEquals(0L, clean.scrap)
        assertEquals(0L, clean.rareParts)
        assertEquals(0L, clean.ammoReserve["RED9"] ?: 0L)

        // Move and swap without duplication
        val equipped2 = (InventoryManager.equipWeaponInSlot(clean, WeaponId.BERETTA_M9, 2) as InventoryResult.Success).profile
        val swapped = (InventoryManager.swapEquippedSlots(equipped2) as InventoryResult.Success).profile
        assertEquals(equipped2.primaryWeaponSlot, swapped.secondaryWeaponSlot)
        assertEquals(equipped2.secondaryWeaponSlot, swapped.primaryWeaponSlot)
        assertEquals(3, swapped.ownedWeapons.size)

        val moved = (InventoryManager.moveWeapon(swapped, WeaponId.GLOCK_19, -1) as InventoryResult.Success).profile
        assertEquals(3, moved.weaponBagOrder.distinct().size)
        assertEquals(moved.ownedWeapons.toSet(), moved.weaponBagOrder.toSet())
    }

    @Test
    fun reconcileAfterMatchAndLocalSaveStoreRestart_persistWithoutDuplication() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val store = LocalSaveStore(ctx)

        val initial = PlayerProfile(
            userId = "inv_restart_v240",
            cash = 3_000L,
            backpackTier = 1L,
            ownedWeapons = listOf("RED9", "GLOCK_19"),
            weaponBagOrder = listOf("GLOCK_19", "RED9"),
            primaryWeaponSlot = "GLOCK_19",
            secondaryWeaponSlot = "RED9",
            equippedWeapon = "GLOCK_19",
            ammoReserve = mapOf("GLOCK_19" to 90L, "RED9" to 60L),
            medkits = 4L,
            grenades = 3L,
            foodRations = 3L,
            waterBottles = 3L,
            scrap = 5L,
            rareParts = 1L
        )

        val upgraded = (InventoryManager.buyBackpack(initial, BackpackTier.MILITARY) as InventoryResult.Success).profile
        val summary = SimMatchSummary(
            victory = true,
            stage = 2,
            isReplay = false,
            isBossStage = false,
            bossDefeated = false,
            kills = 12,
            cashEarned = 240,
            gemsEarned = 1,
            scrapEarned = 6,
            gunpowderEarned = 4,
            herbsEarned = 3,
            electronicsEarned = 2,
            rarePartsEarned = 2,
            treasuresFound = mapOf(TreasureId.GOLD_WATCH.name to 1),
            ammoRemaining = mapOf("GLOCK_19" to 52, "RED9" to 44),
            grenadesRemaining = 2,
            foodRationsRemaining = 2,
            waterBottlesRemaining = 1,
            medkitsRemaining = 3,
            score = 1850
        )

        val reconciled = InventoryManager.reconcileAfterMatch(upgraded, summary)
        store.save(reconciled)

        // Simulate cold restart by creating a new LocalSaveStore instance
        val reloaded = LocalSaveStore(ctx).load("inv_restart_v240")
        assertNotNull(reloaded)
        reloaded!!
        assertEquals(3L, reloaded.backpackTier)
        assertEquals(listOf("GLOCK_19", "RED9"), reloaded.weaponBagOrder)
        assertEquals(52L, reloaded.ammoReserve["GLOCK_19"])
        assertEquals(44L, reloaded.ammoReserve["RED9"])
        assertEquals(2L, reloaded.grenades)
        assertEquals(3L, reloaded.medkits)
        assertEquals(2L, reloaded.foodRations)
        assertEquals(1L, reloaded.waterBottles)
        assertEquals(11L, reloaded.scrap)
        assertEquals(3L, reloaded.rareParts)
        assertEquals(1L, reloaded.treasures[TreasureId.GOLD_WATCH.name])
        assertTrue(reloaded.operationLog.isNotEmpty())
        assertEquals(PlayerProfile.CURRENT_SAVE_VERSION, reloaded.saveVersion)

        // Replay must NOT duplicate loot or treasures
        val replaySummary = summary.copy(isReplay = true, rarePartsEarned = 9, treasuresFound = mapOf(TreasureId.GOLD_WATCH.name to 5))
        val afterReplay = InventoryManager.reconcileAfterMatch(reloaded, replaySummary)
        assertEquals(3L, afterReplay.rareParts)
        assertEquals(1L, afterReplay.treasures[TreasureId.GOLD_WATCH.name])
    }
}
