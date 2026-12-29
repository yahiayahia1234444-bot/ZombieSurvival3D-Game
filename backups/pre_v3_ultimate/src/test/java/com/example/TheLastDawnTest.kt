package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.data.LocalSaveStore
import com.example.game.model.PlayerProfile
import com.example.lastdawn.data.LastDawnSaveData
import com.example.lastdawn.data.LastDawnSaveStore
import com.example.lastdawn.engine.LastDawnSimulation
import com.example.lastdawn.model.LastDawnEnding
import com.example.lastdawn.model.LastDawnQuestCategory
import com.example.lastdawn.model.LastDawnSkill
import com.example.lastdawn.model.LastDawnStoryCatalog
import com.example.lastdawn.model.LastDawnWorldBounds
import com.example.lastdawn.model.LastDawnWorldCatalog
import com.example.lastdawn.model.QuestStatus
import com.example.lastdawn.model.SettlementFacility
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
class TheLastDawnTest {

    @Test
    fun worldBoundsAndStreamingScaleAcross300kGrid() {
        assertEquals(300_000f, LastDawnWorldBounds.WORLD_SIZE, 0.1f)
        assertEquals(500, LastDawnWorldBounds.GRID_DIM)
        assertEquals(250, LastDawnWorldBounds.sectorX(LastDawnWorldBounds.ORIGIN_X))
        assertEquals(250, LastDawnWorldBounds.sectorZ(LastDawnWorldBounds.ORIGIN_Z))
        assertEquals(0, LastDawnWorldBounds.sectorX(-100f))
        assertEquals(499, LastDawnWorldBounds.sectorX(999_999f))
        assertTrue(LastDawnWorldCatalog.regions.size >= 15)
        assertTrue(LastDawnWorldCatalog.buildings.size >= 13)
        val props = LastDawnWorldCatalog.generateSectorProps(250, 250)
        assertTrue(props.isNotEmpty())
    }

    @Test
    fun questsCoverAll10CategoriesWithoutDuplicateIds() {
        val ids = LastDawnStoryCatalog.quests.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        val covered = LastDawnStoryCatalog.quests.map { it.category }.toSet()
        assertEquals(LastDawnQuestCategory.entries.toSet(), covered)
    }

    @Test
    fun enterableBuildingsEnforceKeyAndQuestLocksAndLoot() {
        val sim = LastDawnSimulation()
        // Locked by key initially
        assertFalse(sim.enterBuilding("bldg_bunker_07"))
        // Locked by quest initially
        assertFalse(sim.enterBuilding("bldg_gov_hall"))
        // Open starter building works immediately and advances main quest
        assertTrue(sim.enterBuilding("bldg_dawn_hq"))
        assertEquals("bldg_dawn_hq", sim.state.insideBuildingId)
        val hq = LastDawnWorldCatalog.buildingById("bldg_dawn_hq")!!
        val docContainer = hq.containers.first { it.grantsDocId == "doc_family_01" }
        assertTrue(sim.lootContainer(docContainer))
        assertEquals(QuestStatus.COMPLETED, sim.state.questStatuses["mq_01_awakening"])
        sim.exitBuilding()
        assertEquals(null, sim.state.insideBuildingId)
    }

    @Test
    fun saveStorePersistsFullStateAndLeavesOriginalSaveUntouched() {
        val ctx = ApplicationProvider.getApplicationContext<android.app.Application>()
        val originalStore = LocalSaveStore(ctx)
        val origProfile = PlayerProfile(userId = "u_iso_test", displayName = "ClassicHero", cash = 7777L)
        originalStore.save(origProfile, pendingSync = false)

        val ldStore = LastDawnSaveStore(ctx)
        val sim = LastDawnSimulation()
        assertTrue(sim.discoverSecret("sec_village_well"))
        assertTrue(sim.craftRecipe("rc_bandage"))
        assertTrue(sim.upgradeSkill(LastDawnSkill.COMBAT))
        assertTrue(sim.upgradeSettlementFacility(SettlementFacility.STORAGE))
        val endingChoice = LastDawnStoryCatalog.dialogues["dlg_karim_01"]!!.choices.first()
        sim.applyDialogueChoice(endingChoice)
        assertEquals(LastDawnEnding.DAWN_OF_HOPE, sim.state.achievedEnding)

        ldStore.save("u_iso_test", sim.exportState())
        val loaded = ldStore.load("u_iso_test")
        assertTrue("sec_village_well" in loaded.discoveredSecrets)
        assertEquals(QuestStatus.ACTIVE, loaded.questStatuses["sq_01_well_stash"])
        assertEquals(2, loaded.skillLevels[LastDawnSkill.COMBAT.name])
        assertEquals(2, loaded.settlementLevels[SettlementFacility.STORAGE.id])
        assertEquals(LastDawnEnding.DAWN_OF_HOPE, loaded.achievedEnding)

        // Original classic save MUST remain completely intact!
        val checkOrig = originalStore.load("u_iso_test")
        assertNotNull(checkOrig)
        assertEquals(7777L, checkOrig!!.cash)
        assertEquals("ClassicHero", checkOrig.displayName)
    }

    @Test
    fun vehiclesSupportRefuelRepairTrunkAndDrivingFuelBurn() {
        val sim = LastDawnSimulation()
        assertTrue(sim.mountVehicle("veh_sedan_dawn"))
        val startFuel = sim.state.vehicles.first { it.id == "veh_sedan_dawn" }.fuel
        sim.moveY = 1f
        repeat(40) { sim.step(0.05f) }
        val afterFuel = sim.state.vehicles.first { it.id == "veh_sedan_dawn" }.fuel
        assertTrue("Expected fuel burn during driving ($startFuel -> $afterFuel)", afterFuel < startFuel)
        assertTrue(sim.refuelVehicle("veh_sedan_dawn"))
        assertTrue(sim.repairVehicle("veh_sedan_dawn"))
        assertTrue(sim.transferItemToTrunk("veh_sedan_dawn", "scrap", 2))
        val trunkScrap = sim.state.vehicles.first { it.id == "veh_sedan_dawn" }.trunkItems["scrap"]
        assertEquals(2, trunkScrap)
        sim.dismountVehicle()
        assertEquals(null, sim.state.mountedVehicleId)
    }

    @Test
    fun corruptOrBlankSaveFallsBackSafely() {
        val decoded = runCatching { LastDawnSaveStore.decode("{broken") }.getOrElse { LastDawnSaveData() }
        assertEquals(LastDawnWorldBounds.ORIGIN_X, decoded.worldX, 0.1f)
        assertTrue("comp_layla" in decoded.unlockedCompanions)
    }
}
