package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.engine.GlbModelLoader
import com.example.lastdawn.data.LastDawnSaveStore
import com.example.lastdawn.engine.InteractPromptKind
import com.example.lastdawn.engine.LastDawnSimulation
import com.example.lastdawn.engine.RuntimeZombie
import com.example.lastdawn.model.LastDawnStoryCatalog
import com.example.lastdawn.model.LastDawnWorldBounds
import com.example.lastdawn.model.LastDawnWorldCatalog
import com.example.lastdawn.model.LastDawnZombieType
import com.example.lastdawn.model.QuestStatus
import com.example.lastdawn.model.ZombieAiState
import java.io.File
import kotlin.math.hypot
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
class TheLastDawnAuditTest {

    @Test
    fun audit01_all21BundledGlbModelsParseWithRealGeometry() {
        val dir = File("src/main/assets/models")
        val glbs = dir.listFiles { f -> f.extension == "glb" }?.sortedBy { it.name }.orEmpty()
        assertEquals("Expected 21 GLB models", 21, glbs.size)
        for (f in glbs) {
            val parsed = GlbModelLoader.parseGlb(f.readBytes())
            assertNotNull("Failed to parse ${f.name}", parsed)
            assertTrue("${f.name} has zero vertices", parsed!!.mesh.vertexCount > 0)
            assertTrue("${f.name} has zero parts", parsed.parts.isNotEmpty())
        }
    }

    @Test
    fun audit02_movementCameraCombatReloadAndZombieAi() {
        val sim = LastDawnSimulation()
        val startX = sim.state.worldX
        val startZ = sim.state.worldZ
        val startYaw = sim.state.yaw

        // Camera rotation
        sim.lookYawDelta = 45f
        sim.step(0.05f)
        assertEquals((startYaw + 45f) % 360f, sim.state.yaw, 0.5f)

        // Player movement forward + stamina sprint
        sim.moveY = 1f
        sim.sprinting = true
        repeat(20) { sim.step(0.05f) }
        val moved = hypot(sim.state.worldX - startX, sim.state.worldZ - startZ)
        assertTrue("Expected player movement > 4m, got $moved", moved > 4f)
        assertTrue("Expected stamina drain while sprinting", sim.state.stamina < 100f)

        // Zombie AI noise/chase + weapon firing + ammo decrement + reload + kill
        sim.moveY = 0f
        sim.sprinting = false
        sim.zombies.clear()
        val rad = Math.toRadians(sim.state.yaw.toDouble()).toFloat()
        val fx = kotlin.math.sin(rad)
        val fz = -kotlin.math.cos(rad)
        sim.zombies.add(
            RuntimeZombie(
                id = 9001,
                type = LastDawnZombieType.WALKER,
                x = sim.state.worldX + fx * 10f,
                z = sim.state.worldZ + fz * 10f,
                yaw = 0f,
                hp = 70,
                maxHp = 70
            )
        )
        sim.step(0.05f)
        assertEquals(ZombieAiState.CHASE, sim.zombies.first().aiState)

        val ammoBefore = sim.ammoInMag
        val killsBefore = sim.state.zombiesKilled
        assertTrue(sim.tryFireWeapon())
        assertEquals(ammoBefore - 1, sim.ammoInMag)
        // Fire enough shots to kill walker (wait cooldown between shots)
        repeat(15) {
            sim.step(0.05f)
            sim.tryFireWeapon()
        }
        assertTrue("Expected zombie kill", sim.state.zombiesKilled > killsBefore)
        sim.startReload()
        repeat(35) { sim.step(0.05f) }
        assertTrue("Expected magazine reloaded", sim.ammoInMag >= 10)
    }

    @Test
    fun audit03_enterableBuildingsDoorsKeysQuestsStairsRoomsAndBounds() {
        val sim = LastDawnSimulation()

        // Locked key door rejects without key, accepts with key
        assertFalse(sim.enterBuilding("bldg_bunker_07"))
        val simWithKey = LastDawnSimulation(sim.state.copy(keysOwned = setOf("key_bunker_07")))
        assertTrue(simWithKey.enterBuilding("bldg_bunker_07"))
        simWithKey.exitBuilding()

        // Locked quest door rejects before quest, accepts after quest completed
        assertFalse(sim.enterBuilding("bldg_gov_hall"))
        val simWithQuest = LastDawnSimulation(
            sim.state.copy(questStatuses = mapOf("mq_03_city_signal" to QuestStatus.COMPLETED))
        )
        assertTrue(simWithQuest.enterBuilding("bldg_gov_hall"))
        simWithQuest.exitBuilding()

        // Multi-floor building: enter -> room bounds -> stairs -> floor 2 -> loot doc -> exit
        val hq = LastDawnWorldCatalog.buildingById("bldg_dawn_hq")!!
        assertTrue(sim.enterBuilding(hq.id))
        assertEquals(0, sim.state.currentFloor)
        // Try walking far south/north — must remain clamped inside building walls!
        sim.moveY = 1f
        repeat(60) { sim.step(0.05f) }
        assertTrue(sim.state.worldX in (hq.worldX - hq.width * 0.5f)..(hq.worldX + hq.width * 0.5f))
        assertTrue(sim.state.worldZ in (hq.worldZ - hq.depth * 0.5f)..(hq.worldZ + hq.depth * 0.5f))
        sim.moveY = 0f

        // Test stairs interact prompt at exact stair coordinates
        sim.loadState(sim.state.copy(worldX = hq.worldX - hq.width * 0.34f, worldZ = hq.worldZ + hq.depth * 0.25f))
        val stairPrompt = sim.computeInteractPrompt()
        assertEquals(InteractPromptKind.USE_STAIRS, stairPrompt.kind)
        sim.performInteract()
        assertEquals(1, sim.state.currentFloor)

        // Loot container on Floor 1
        val docBox = hq.containers.first { it.floor == 1 }
        sim.loadState(sim.state.copy(worldX = hq.worldX + docBox.relX, worldZ = hq.worldZ + docBox.relZ))
        val lootPrompt = sim.computeInteractPrompt()
        assertEquals(InteractPromptKind.LOOT_CONTAINER, lootPrompt.kind)
        sim.performInteract()
        assertTrue(docBox.id in sim.state.lootedContainers)
        assertTrue("doc_family_01" in sim.state.documentsOwned)

        // Exit prompt at south door
        sim.loadState(sim.state.copy(currentFloor = 0, worldX = hq.worldX, worldZ = hq.worldZ + hq.depth * 0.5f - 1.2f))
        val exitPrompt = sim.computeInteractPrompt()
        assertEquals(InteractPromptKind.EXIT_BUILDING, exitPrompt.kind)
        sim.performInteract()
        assertEquals(null, sim.state.insideBuildingId)
    }

    @Test
    fun audit04_vehicleDrivingDisplacementFuelRepairTrunkAndReloadSave() {
        val ctx = ApplicationProvider.getApplicationContext<android.app.Application>()
        val store = LastDawnSaveStore(ctx)
        val sim = LastDawnSimulation()

        // Locked Fort Iron jeep rejects mount
        assertFalse(sim.mountVehicle("veh_jeep_base"))

        // Unlocked Sedan mounts, drives, moves, burns fuel, toggles engine, repairs, refuels, stores trunk
        assertTrue(sim.mountVehicle("veh_sedan_dawn"))
        val startX = sim.state.worldX
        val startZ = sim.state.worldZ
        val startFuel = sim.state.vehicles.first { it.id == "veh_sedan_dawn" }.fuel
        sim.moveY = 1f
        sim.moveX = 0.25f
        repeat(60) { sim.step(0.05f) }
        val dist = hypot(sim.state.worldX - startX, sim.state.worldZ - startZ)
        val endFuel = sim.state.vehicles.first { it.id == "veh_sedan_dawn" }.fuel
        assertTrue("Expected vehicle displacement > 10m, got $dist", dist > 10f)
        assertTrue("Expected fuel drop ($startFuel -> $endFuel)", endFuel < startFuel)

        // Stop engine -> should not consume fuel while engine off
        sim.toggleVehicleEngine(false)
        val fuelStopped = sim.state.vehicles.first { it.id == "veh_sedan_dawn" }.fuel
        repeat(20) { sim.step(0.05f) }
        assertEquals(fuelStopped, sim.state.vehicles.first { it.id == "veh_sedan_dawn" }.fuel, 0.001f)

        // Refuel, repair, store item in trunk, dismount, save & reload
        assertTrue(sim.refuelVehicle("veh_sedan_dawn"))
        assertTrue(sim.repairVehicle("veh_sedan_dawn"))
        assertTrue(sim.transferItemToTrunk("veh_sedan_dawn", "ammo", 5))
        sim.dismountVehicle()

        val choice = LastDawnStoryCatalog.dialogues["dlg_salim_01"]!!.choices.first()
        sim.applyDialogueChoice(choice)
        store.save("audit_user", sim.exportState())

        val reloaded = store.load("audit_user")
        assertEquals(sim.state.worldX, reloaded.worldX, 0.05f)
        assertEquals(sim.state.worldZ, reloaded.worldZ, 0.05f)
        assertEquals(5, reloaded.vehicles.first { it.id == "veh_sedan_dawn" }.trunkItems["ammo"])
        assertEquals(QuestStatus.ACTIVE, reloaded.questStatuses["rs_01_village_rescue"])
        assertTrue("helped_village_first" in reloaded.choiceFlags)
        assertEquals(LastDawnWorldBounds.sectorX(reloaded.worldX), LastDawnWorldBounds.sectorX(sim.state.worldX))
    }
}
