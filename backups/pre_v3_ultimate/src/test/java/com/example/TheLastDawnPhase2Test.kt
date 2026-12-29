package com.example

import com.example.engine.GlbModelLoader
import com.example.lastdawn.data.LastDawnSaveData
import com.example.lastdawn.data.LastDawnSaveStore
import com.example.lastdawn.engine.LastDawnSimulation
import com.example.lastdawn.engine.RuntimeZombie
import com.example.lastdawn.model.CompanionOrder
import com.example.lastdawn.model.LastDawnQuestCategory
import com.example.lastdawn.model.LastDawnStoryCatalog
import com.example.lastdawn.model.LastDawnSurvivalCatalog
import com.example.lastdawn.model.LastDawnWorldBounds
import com.example.lastdawn.model.LastDawnWorldCatalog
import com.example.lastdawn.model.LastDawnZombieType
import com.example.lastdawn.model.QuestStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TheLastDawnPhase2Test {

    @Test
    fun phase2WorldCatalogHasExpandedRegionsBuildingsWaterBridgesTunnelsAndFx() {
        assertEquals(22, LastDawnWorldCatalog.allRegions.size)
        assertEquals(LastDawnWorldCatalog.allRegions.size, LastDawnWorldCatalog.allRegions.map { it.id }.toSet().size)
        assertEquals(19, LastDawnWorldCatalog.buildings.size)
        assertTrue(LastDawnWorldCatalog.roads.size >= 21)
        assertEquals(2, LastDawnWorldCatalog.waterBodies.size)
        assertEquals(2, LastDawnWorldCatalog.bridges.size)
        assertEquals(2, LastDawnWorldCatalog.tunnels.size)
        assertEquals(6, LastDawnWorldCatalog.smokeAndFires.size)
        assertEquals(300_000f, LastDawnWorldBounds.WORLD_SIZE)
    }

    @Test
    fun phase2QuestsVehiclesWeaponsAndRecipesAreCompleteAndUnique() {
        assertEquals(40, LastDawnStoryCatalog.quests.size)
        assertEquals(40, LastDawnStoryCatalog.quests.map { it.id }.toSet().size)
        assertEquals(10, LastDawnStoryCatalog.quests.map { it.category }.toSet().size)
        assertEquals(LastDawnQuestCategory.entries.size, 10)
        assertEquals(7, LastDawnSurvivalCatalog.initialVehicles().size)
        assertEquals(9, LastDawnSurvivalCatalog.weapons.size)
        assertEquals(13, LastDawnSurvivalCatalog.recipes.size)
        assertTrue(LastDawnSurvivalCatalog.weapons.any { it.id == "w_minigun" && it.glbAsset == "wpn_minigun_heavy.glb" })
        assertTrue(LastDawnStoryCatalog.npcs.any { it.id == "npc_trader" })
    }

    @Test
    fun all21BundledGlbsAreReferencedInLastDawnAndParseCleanly() {
        val modelsDir = listOf(File("src/main/assets/models"), File("app/src/main/assets/models")).first { it.isDirectory }
        val glbs = modelsDir.listFiles { f -> f.extension == "glb" }?.sortedBy { it.name }.orEmpty()
        assertEquals("Expected 21 bundled GLB assets", 21, glbs.size)

        val rendererFile = listOf(
            File("src/main/java/com/example/lastdawn/engine/LastDawnGlRenderer.kt"),
            File("app/src/main/java/com/example/lastdawn/engine/LastDawnGlRenderer.kt")
        ).first { it.isFile }
        val rendererSrc = rendererFile.readText()
        assertTrue("Renderer must bind normal map sampler uNormalTex", rendererSrc.contains("uNormalTex"))
        assertTrue("Renderer must bind tactical_fabric PBR material", rendererSrc.contains("tactical_fabric"))
        assertTrue("Renderer must preload wpn_minigun_heavy.glb", rendererSrc.contains("wpn_minigun_heavy.glb"))

        for (glb in glbs) {
            assertTrue("GLB ${glb.name} must be referenced in LastDawnGlRenderer.kt", rendererSrc.contains(glb.name))
            val parsed = GlbModelLoader.parseGlb(glb.readBytes())
            assertTrue("GLB ${glb.name} must parse with vertices > 0", parsed != null && parsed.mesh.vertexCount > 0 && parsed.parts.isNotEmpty())
        }
    }

    @Test
    fun jumpSwapWeaponPedalsAndHeadlightsWorkInSimulation() {
        val sim = LastDawnSimulation()
        assertEquals(0f, sim.playerY, 0.001f)
        assertTrue(sim.jump())
        repeat(8) { sim.step(0.03f) }
        assertTrue("Player should be airborne after jump", sim.playerY > 0.4f)
        repeat(45) { sim.step(0.04f) }
        assertEquals("Player must land back cleanly at ground", 0f, sim.playerY, 0.001f)

        val firstW = sim.state.equippedWeaponId
        val nextW = sim.swapWeapon()
        assertNotEquals(firstW, nextW)

        // Mount sedan & drive with touch pedals + brake + headlights
        assertTrue(sim.mountVehicle("veh_sedan_dawn"))
        assertFalse(sim.state.headlightsOn)
        sim.toggleHeadlights()
        assertTrue(sim.state.headlightsOn)

        val startX = sim.state.worldX
        val startZ = sim.state.worldZ
        sim.pedalThrottle = 1f
        sim.pedalSteer = 0.25f
        repeat(30) { sim.step(0.04f) }
        val distMoved = kotlin.math.hypot(sim.state.worldX - startX, sim.state.worldZ - startZ)
        assertTrue("Vehicle should move using touch pedals (moved=$distMoved)", distMoved > 2.5f)
        sim.pedalThrottle = 0f
        sim.brakeHeld = true
        repeat(20) { sim.step(0.04f) }
        sim.brakeHeld = false
        sim.dismountVehicle()
    }

    @Test
    fun companionOrdersBossPhasesAndTraderPurchasesWork() {
        val sim = LastDawnSimulation()
        assertEquals(CompanionOrder.HOLD, sim.cycleCompanionOrder())
        val holdX = sim.companionX
        val holdZ = sim.companionZ
        sim.moveY = 1f
        repeat(15) { sim.step(0.04f) }
        sim.moveY = 0f
        assertEquals("Companion in HOLD must stay put", holdX, sim.companionX, 0.01f)
        assertEquals("Companion in HOLD must stay put", holdZ, sim.companionZ, 0.01f)
        assertEquals(CompanionOrder.ATTACK, sim.cycleCompanionOrder())
        assertEquals(CompanionOrder.SCAVENGE, sim.cycleCompanionOrder())
        assertEquals(CompanionOrder.FOLLOW, sim.cycleCompanionOrder())

        // Boss multi-phase transition: 100% -> <=65% (Phase 2) -> <=35% (Phase 3)
        sim.zombies.clear()
        val boss = RuntimeZombie(
            id = 999,
            type = LastDawnZombieType.BOSS_TYRANT,
            x = sim.state.worldX,
            z = sim.state.worldZ - 6f,
            yaw = 0f,
            hp = LastDawnZombieType.BOSS_TYRANT.maxHp,
            maxHp = LastDawnZombieType.BOSS_TYRANT.maxHp
        )
        sim.zombies.add(boss)
        sim.buyOrEquipWeapon("w_red9")
        // Drop boss just above 65% threshold then shoot
        boss.hp = (boss.maxHp * 0.64f).toInt()
        sim.tryFireWeapon()
        assertEquals(2, boss.bossPhase)
        boss.hp = (boss.maxHp * 0.33f).toInt()
        repeat(15) { sim.step(0.04f) }
        sim.tryFireWeapon()
        assertEquals(3, boss.bossPhase)

        // Trader purchase choice deducts cash and grants ammo
        val ammoBefore = sim.state.inventory["ammo"] ?: 0
        val cashBefore = sim.state.cash
        val buyAmmo = LastDawnStoryCatalog.dialogues["dlg_trader_01"]!!.choices.first { it.id == "c_tr_ammo" }
        sim.applyDialogueChoice(buyAmmo)
        assertEquals(cashBefore - 60, sim.state.cash)
        assertEquals(ammoBefore + 30, sim.state.inventory["ammo"])
    }

    @Test
    fun phase2SaveFieldsRoundTripAndStayIsolated() {
        val original = LastDawnSaveData(
            introSeen = true,
            companionOrder = "ATTACK",
            territoryControl = mapOf("new_dawn" to "dawnkeepers", "west_police" to "dawnkeepers"),
            cameraDistance = 11.4f,
            cameraSensitivity = 0.38f,
            headlightsOn = true,
            questStatuses = mapOf("in_03_police_armory" to QuestStatus.COMPLETED)
        )
        val encoded = LastDawnSaveStore.encode(original)
        val decoded = LastDawnSaveStore.decode(encoded)
        assertTrue(decoded.introSeen)
        assertEquals("ATTACK", decoded.companionOrder)
        assertEquals("dawnkeepers", decoded.territoryControl["west_police"])
        assertEquals(11.4f, decoded.cameraDistance, 0.01f)
        assertEquals(0.38f, decoded.cameraSensitivity, 0.01f)
        assertTrue(decoded.headlightsOn)
        assertEquals("the_last_dawn_save_v1", LastDawnSaveStore.PREFS_NAME)
    }
}
