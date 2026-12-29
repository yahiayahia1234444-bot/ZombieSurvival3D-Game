package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.LocalSaveStore
import com.example.engine.GameSimulation
import com.example.engine.LootKind
import com.example.engine.SimMatchSummary
import com.example.engine.SoundEngine
import com.example.game.inventory.InventoryErrorCode
import com.example.game.inventory.InventoryGridCategory
import com.example.game.inventory.InventoryManager
import com.example.game.inventory.InventoryResult
import com.example.game.inventory.InventorySortMode
import com.example.game.model.BackpackTier
import com.example.game.model.PlayerProfile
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
class V250FreeFireBagAndDropTest {

    private fun newSim(): GameSimulation {
        val sound = SoundEngine().apply { enabled = false }
        return GameSimulation(sound) {}
    }

    private fun walkOntoAndTick(sim: GameSimulation, targetX: Float, targetZ: Float, waitSeconds: Float = 2.0f) {
        var t = 0f
        while (t < waitSeconds) {
            sim.step(0.05f)
            t += 0.05f
        }
        sim.playerX = targetX
        sim.playerZ = targetZ
        repeat(6) { sim.step(0.05f) }
    }

    @Test
    fun scenario1_and_2_buyWeaponAndAmmoSurviveColdRestartWithSingleDeduction() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val store = LocalSaveStore(ctx)
        val initial = PlayerProfile(userId = "u_v250_1", cash = 5000L, backpackTier = 2L)

        val buyWpn = InventoryManager.applyOnce(initial, "tx-wpn-001") {
            InventoryManager.buyWeapon(it, WeaponId.GLOCK_19)
        }
        assertTrue(buyWpn is InventoryResult.Success)
        val afterWpn = (buyWpn as InventoryResult.Success).profile
        assertEquals(5000L - WeaponId.GLOCK_19.price, afterWpn.cash)
        assertTrue(afterWpn.ownsWeapon(WeaponId.GLOCK_19))

        // Re-running same txId must be rejected cleanly with zero extra charge
        val dupWpn = InventoryManager.applyOnce(afterWpn, "tx-wpn-001") {
            InventoryManager.buyWeapon(it, WeaponId.GLOCK_19)
        }
        assertTrue(dupWpn is InventoryResult.Error)
        assertEquals(InventoryErrorCode.DUPLICATE_TX, (dupWpn as InventoryResult.Error).code)

        val ammoBefore = afterWpn.ammoFor(WeaponId.GLOCK_19)
        val buyAmmo = InventoryManager.applyOnce(afterWpn, "tx-ammo-001") {
            InventoryManager.buyAmmoBundle(it, WeaponId.GLOCK_19)
        }
        assertTrue(buyAmmo is InventoryResult.Success)
        val afterAmmo = (buyAmmo as InventoryResult.Success).profile
        assertEquals(ammoBefore + 24, afterAmmo.ammoFor(WeaponId.GLOCK_19))

        val dupAmmo = InventoryManager.applyOnce(afterAmmo, "tx-ammo-001") {
            InventoryManager.buyAmmoBundle(it, WeaponId.GLOCK_19)
        }
        assertTrue(dupAmmo is InventoryResult.Error)
        assertEquals(InventoryErrorCode.DUPLICATE_TX, (dupAmmo as InventoryResult.Error).code)

        store.save(afterAmmo, pendingSync = true)
        val reloaded = store.load("u_v250_1")
        assertNotNull(reloaded)
        assertTrue(reloaded!!.ownsWeapon(WeaponId.GLOCK_19))
        assertEquals(ammoBefore + 24, reloaded.ammoFor(WeaponId.GLOCK_19))
        assertEquals(afterAmmo.cash, reloaded.cash)
    }

    @Test
    fun scenario3_4_5_dropAndPickupMedkitAmmoGrenadeIn3DWorldWithExactQty() {
        val sim = newSim()
        val p = PlayerProfile(
            userId = "u_drop_test",
            backpackTier = 3L,
            medkits = 4L,
            grenades = 3L,
            ammoReserve = mapOf(WeaponId.RED9.name to 60L)
        )
        sim.startSession(p, stage = 1, replay = false)

        val startAmmo = (sim.magAmmo[WeaponId.RED9] ?: 0) + (sim.reserveAmmo[WeaponId.RED9] ?: 0)
        assertEquals(60, startAmmo)

        // Drop 1 Medkit
        assertTrue(sim.dropItem(LootKind.MEDKIT, 1))
        assertEquals(3, sim.medkits)
        val droppedMed = sim.lootItems.lastOrNull { it.kind == LootKind.MEDKIT && it.isPlayerDropped }
        assertNotNull(droppedMed)
        assertTrue(droppedMed!!.pickupCooldown > 0f)
        walkOntoAndTick(sim, droppedMed.x, droppedMed.z)
        assertEquals(4, sim.medkits)

        // Drop exact 15 rounds of ammo
        assertTrue(sim.dropItem(LootKind.AMMO, 15, WeaponId.RED9))
        assertEquals(45, (sim.magAmmo[WeaponId.RED9] ?: 0) + (sim.reserveAmmo[WeaponId.RED9] ?: 0))
        val droppedAmmo = sim.lootItems.lastOrNull { it.kind == LootKind.AMMO && it.isPlayerDropped }
        assertNotNull(droppedAmmo)
        assertEquals(15, droppedAmmo!!.amount)
        assertEquals(WeaponId.RED9, droppedAmmo.weaponId)
        walkOntoAndTick(sim, droppedAmmo.x, droppedAmmo.z)
        assertEquals(60, (sim.magAmmo[WeaponId.RED9] ?: 0) + (sim.reserveAmmo[WeaponId.RED9] ?: 0))

        // Drop 2 Grenades
        assertTrue(sim.dropItem(LootKind.GRENADE, 2))
        assertEquals(1, sim.grenades)
        val droppedGren = sim.lootItems.lastOrNull { it.kind == LootKind.GRENADE && it.isPlayerDropped }
        assertNotNull(droppedGren)
        assertEquals(2, droppedGren!!.amount)
        walkOntoAndTick(sim, droppedGren.x, droppedGren.z)
        assertEquals(3, sim.grenades)
    }

    @Test
    fun scenario4b_bagFullNeverDeletesUnpickedWorldLoot() {
        val sim = newSim()
        // Tier 1 backpack: 35 slots / 28 kg — fill it beyond capacity with medkits
        val fullProfile = PlayerProfile(
            userId = "u_full_bag",
            backpackTier = 1L,
            medkits = 200L,
            grenades = 120L
        )
        sim.startSession(fullProfile, stage = 1, replay = false)

        val drop = sim.lootItems.run {
            val l = com.example.engine.SimLoot(
                id = 99999,
                kind = LootKind.MEDKIT,
                x = sim.playerX,
                z = sim.playerZ,
                amount = 2,
                isPlayerDropped = true,
                pickupCooldown = 0f
            )
            add(l)
            l
        }
        val medBefore = sim.medkits
        repeat(4) { sim.step(0.05f) }

        // Must NOT delete the ground item or silently lose it!
        val stillOnGround = sim.lootItems.firstOrNull { it.id == drop.id }
        assertNotNull("World loot must stay on ground when bag is full!", stillOnGround)
        assertEquals(2, stillOnGround!!.amount)
        assertEquals(medBefore, sim.medkits)
    }

    @Test
    fun scenario6_ownDroppedResourcesSurviveReplayStageWithoutBeingWiped() {
        val sim = newSim()
        val p = PlayerProfile(
            userId = "u_replay_drop",
            backpackTier = 3L,
            foodRations = 4L,
            waterBottles = 4L,
            scrap = 10L,
            clearedStages = listOf(1L),
            highestStage = 2L
        )
        sim.startSession(p, stage = 1, replay = true)

        assertTrue(sim.dropItem(LootKind.FOOD, 2))
        assertEquals(2, sim.vitals.foodRations)
        val foodLoot = sim.lootItems.last { it.kind == LootKind.FOOD && it.isPlayerDropped }
        walkOntoAndTick(sim, foodLoot.x, foodLoot.z)
        assertEquals(4, sim.vitals.foodRations)

        assertTrue(sim.dropItem(LootKind.WATER, 1))
        assertEquals(3, sim.vitals.waterBottles)
        val waterLoot = sim.lootItems.last { it.kind == LootKind.WATER && it.isPlayerDropped }
        walkOntoAndTick(sim, waterLoot.x, waterLoot.z)
        assertEquals(4, sim.vitals.waterBottles)

        // Drop 3 Scrap in a REPLAY stage and pick them back up — must NOT be eaten by !isReplay!
        assertTrue(sim.dropItem(LootKind.SCRAP, 3))
        assertEquals(-3, sim.scrapDelta)
        val scrapLoot = sim.lootItems.last { it.kind == LootKind.SCRAP && it.isPlayerDropped }
        walkOntoAndTick(sim, scrapLoot.x, scrapLoot.z)
        assertEquals(0, sim.scrapDelta)
    }

    @Test
    fun scenario7_and_8_stageCompletionPersistsAndNeverDuplicatesRewardsOnReplayOrRestart() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val store = LocalSaveStore(ctx)
        val start = PlayerProfile(userId = "u_stage_idem", cash = 100L, gems = 2L, highestStage = 1L)

        val firstClear = SimMatchSummary(
            victory = true, stage = 1, isReplay = false, isBossStage = false, bossDefeated = false,
            kills = 12, cashEarned = 250, gemsEarned = 1, scrapEarned = 4, gunpowderEarned = 2,
            herbsEarned = 1, electronicsEarned = 0, rarePartsEarned = 0,
            treasuresFound = mapOf("GOLD_WATCH" to 1),
            ammoRemaining = mapOf(WeaponId.RED9.name to 64),
            grenadesRemaining = 2, medkitsRemaining = 3, score = 550
        )
        val startScrap = start.scrap
        val afterFirst = InventoryManager.recordStageCompletion(start, firstClear)
        assertEquals(350L, afterFirst.cash)
        assertEquals(3L, afterFirst.gems)
        assertEquals(2L, afterFirst.highestStage)
        assertEquals(startScrap + 4L, afterFirst.scrap)
        assertTrue(afterFirst.clearedStages.contains(1L))
        assertEquals(1L, afterFirst.treasures["GOLD_WATCH"])

        // Persist & reload simulating logout/restart
        store.save(afterFirst, pendingSync = false)
        val reloaded = store.load("u_stage_idem")!!

        // Replay cleared stage (even if a buggy caller passes isReplay = false!)
        val dupClear = firstClear.copy(isReplay = false, cashEarned = 999, gemsEarned = 9, scrapEarned = 99)
        val afterReplay = InventoryManager.recordStageCompletion(reloaded, dupClear)
        assertEquals(350L, afterReplay.cash)
        assertEquals(3L, afterReplay.gems)
        assertEquals(startScrap + 4L, afterReplay.scrap)
        assertEquals(1L, afterReplay.treasures["GOLD_WATCH"])
        assertEquals(2L, afterReplay.highestStage)
    }

    @Test
    fun scenario9_and_10_backpackTierSyncAndOfflineCloudMergePreserveAllItems() {
        val base = PlayerProfile(userId = "u_pack_merge", cash = 6000L, backpackTier = 1L)
        val t1Spec = InventoryManager.visualSpecFor(BackpackTier.STARTER)
        val t3Res = InventoryManager.buyBackpack(base, BackpackTier.MILITARY)
        assertTrue(t3Res is InventoryResult.Success)
        val upgraded = (t3Res as InventoryResult.Success).profile
        assertEquals(3L, upgraded.backpackTier)
        assertEquals(BackpackTier.MILITARY.capacity, upgraded.effectiveBackpackCapacity())
        val t3Spec = InventoryManager.visualSpecFor(BackpackTier.MILITARY)
        assertTrue(t3Spec.width > t1Spec.width && t3Spec.hasTopBedroll && t3Spec.hasRadioAntenna)

        // Offline local purchase merged with stale cloud snapshot keeps weapon, ammo, and tier
        val localOffline = (InventoryManager.buyWeapon(upgraded, WeaponId.BERETTA_M9) as InventoryResult.Success).profile
        val staleCloud = PlayerProfile(userId = "u_pack_merge", cash = 6000L, backpackTier = 1L, ownedWeapons = listOf(WeaponId.RED9.name))
        val merged = LocalSaveStore.mergeOfflineAndCloud(localOffline, staleCloud, preferLocalBalances = true)
        assertEquals(3L, merged.backpackTier)
        assertTrue(merged.ownsWeapon(WeaponId.BERETTA_M9))
        assertEquals(localOffline.cash, merged.cash)
    }

    @Test
    fun autoSortAndStackSplitStrictlyConserveItems() {
        val split = InventoryManager.splitStack(total = 25, requestedMove = 10)
        assertEquals(25, split.keptInSource + split.movedToTarget)
        assertEquals(15, split.keptInSource)
        assertEquals(10, split.movedToTarget)

        val p = PlayerProfile(
            userId = "u_sort_test",
            ownedWeapons = listOf(WeaponId.RED9.name, WeaponId.SNIPER.name, WeaponId.BERETTA_M9.name),
            ammoReserve = mapOf(WeaponId.RED9.name to 50L, WeaponId.SNIPER.name to 12L, WeaponId.BERETTA_M9.name to 90L),
            medkits = 3L,
            grenades = 2L,
            foodRations = 4L,
            waterBottles = 5L,
            scrap = 7L
        )
        val byName = InventoryManager.buildSlotGrid(p, InventorySortMode.NAME, InventoryGridCategory.ALL)
        assertTrue(byName.isNotEmpty())
        assertTrue(byName.zipWithNext().all { (a, b) -> a.nameEn.lowercase() <= b.nameEn.lowercase() })

        val byQty = InventoryManager.buildSlotGrid(p, InventorySortMode.QUANTITY_DESC, InventoryGridCategory.ALL)
        assertTrue(byQty.zipWithNext().all { (a, b) -> a.quantity >= b.quantity })

        val sortedWpn = InventoryManager.sortWeapons(p, InventorySortMode.RARITY_DESC)
        assertTrue(sortedWpn is InventoryResult.Success)
        val afterSort = (sortedWpn as InventoryResult.Success).profile
        assertEquals(3, afterSort.weaponBagOrder.size)
    }
}
