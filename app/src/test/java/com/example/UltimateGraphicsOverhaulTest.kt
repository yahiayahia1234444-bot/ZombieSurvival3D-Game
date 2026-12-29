package com.example

import com.example.engine.BuildingInteraction
import com.example.engine.CharacterMeshLibrary
import com.example.engine.EnterableBuildingSystem
import com.example.engine.EnvironmentWeatherSystem
import com.example.engine.GameSimulation
import com.example.engine.RoomType
import com.example.engine.SimpleMesh
import com.example.engine.SoundEngine
import com.example.engine.WorldDetailsAndNatureBuilder
import com.example.game.model.GraphicsTier
import com.example.game.model.PlayerProfile
import com.example.game.model.StageEnvironmentCatalog
import com.example.game.model.ZombieType
import com.example.game.model.ZoneId
import com.example.game.model.ZoneWeather
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class UltimateGraphicsOverhaulTest {

    private fun assertMeshFinite(label: String, mesh: SimpleMesh) {
        assertTrue("$label vertexCount must be multiple of 3", mesh.vertexCount % 3 == 0)
        val buf = mesh.vertexBuffer
        val total = mesh.vertexCount * SimpleMesh.FLOATS_PER_VERTEX
        for (i in 0 until total) {
            val v = buf.get(i)
            assertTrue("$label float[$i] must be finite, got $v", v.isFinite())
        }
    }

    @Test
    fun enterableBuildings_haveRoomsFurnitureStairsDoorsAndValidMeshes() {
        for (zone in ZoneId.entries) {
            val data = EnterableBuildingSystem.getOrCreate(zone, GraphicsTier.STANDARD)
            assertTrue("Zone $zone should have enterable buildings", data.buildings.isNotEmpty())
            assertTrue("Zone $zone concrete mesh should be non-empty", data.meshes.concrete.vertexCount > 0)
            assertTrue("Zone $zone metal mesh should be non-empty", data.meshes.metal.vertexCount > 0)
            assertMeshFinite("$zone.concrete", data.meshes.concrete)
            assertMeshFinite("$zone.brick", data.meshes.brick)
            assertMeshFinite("$zone.wood", data.meshes.wood)
            assertMeshFinite("$zone.metal", data.meshes.metal)
            assertMeshFinite("$zone.plaster", data.meshes.plaster)
            assertMeshFinite("$zone.glass", data.meshes.glass)
            assertMeshFinite("$zone.roof", data.meshes.roof)
            assertMeshFinite("$zone.doorWood", data.meshes.doorWoodMesh)
            assertMeshFinite("$zone.doorMetal", data.meshes.doorMetalMesh)
        }

        val city = EnterableBuildingSystem.getOrCreate(ZoneId.ABANDONED_CITY, GraphicsTier.HIGH)
        val allRoomTypes = city.buildings.flatMap { it.rooms }.map { it.roomType }.toSet()
        assertTrue(allRoomTypes.contains(RoomType.LIVING_ROOM))
        assertTrue(allRoomTypes.contains(RoomType.KITCHEN))
        assertTrue(allRoomTypes.contains(RoomType.BATHROOM))
        assertTrue(allRoomTypes.contains(RoomType.BEDROOM))
        assertTrue(allRoomTypes.contains(RoomType.OFFICE))
        assertTrue(allRoomTypes.contains(RoomType.WAREHOUSE))
    }

    @Test
    fun enterableBuilding_doorsBlockWhenClosedAndAllowEntryWhenOpen() {
        val zone = ZoneId.ABANDONED_CITY
        EnterableBuildingSystem.getOrCreate(zone, GraphicsTier.STANDARD)
        EnterableBuildingSystem.resetInteractiveState(zone)
        val house = EnterableBuildingSystem.getOrCreate(zone, GraphicsTier.STANDARD).buildings.first()
        val frontDoor = house.doors.first()
        val (dcx, dcz) = frontDoor.closedCenterXZ()

        assertFalse("Front door starts closed", frontDoor.isOpen)
        assertTrue("Closed door must block circle at doorway", EnterableBuildingSystem.blocksCircle(zone, dcx, dcz, 0.1f, 0.5f))

        EnterableBuildingSystem.toggleDoor(frontDoor)
        assertTrue("Front door should be open after toggle", frontDoor.isOpen)
        repeat(40) { EnterableBuildingSystem.updateDoors(zone, 0.05f) }
        assertTrue("Door openProgress should reach ~1f", frontDoor.openProgress > 0.95f)
        assertFalse("Open door must allow entry", EnterableBuildingSystem.blocksCircle(zone, dcx, dcz, 0.1f, 0.5f))
    }

    @Test
    fun enterableBuilding_wallCollisionPreventsClippingAndStairsClimbToFloor2() {
        val zone = ZoneId.ABANDONED_CITY
        val house = EnterableBuildingSystem.getOrCreate(zone, GraphicsTier.STANDARD).buildings.first()
        // Back wall must block passage
        val backWallZ = house.minZ + 0.15f
        val midX = (house.minX + house.maxX) * 0.5f
        assertTrue(
            "Back exterior wall must block player clipping",
            EnterableBuildingSystem.blocksCircle(zone, midX, backWallZ, 0.1f, 0.6f)
        )

        // Staircase must exist and elevate floor height smoothly from ~0.10f up to 3.4f
        val stairs = house.floors.firstOrNull { it.slopeAxis == "Z_NEG" }
        assertNotNull("2-story house must contain staircase slope surface", stairs)
        val sx = (stairs!!.minX + stairs.maxX) * 0.5f
        val hBottom = stairs.heightAt(sx, stairs.maxZ)
        val hMid = stairs.heightAt(sx, (stairs.minZ + stairs.maxZ) * 0.5f)
        val hTop = stairs.heightAt(sx, stairs.minZ)
        assertTrue("Bottom stair height should be low, got $hBottom", hBottom < 0.3f)
        assertTrue("Mid stair height should rise, got $hMid", hMid in 1.2f..2.3f)
        assertTrue("Top stair height should reach Floor 2 (3.4m), got $hTop", hTop > 3.2f)
    }

    @Test
    fun simulation_interactNearestTogglesDoorAndLootsContainerOnce() {
        val sim = GameSimulation(SoundEngine()) {}
        sim.startSession(PlayerProfile(), stage = 1, replay = false)
        val zone = sim.activeZone
        val house = EnterableBuildingSystem.getOrCreate(zone, sim.graphicsTier).buildings.first()
        val frontDoor = house.doors.first()
        val (dx, dz) = frontDoor.closedCenterXZ()

        sim.playerX = dx
        sim.playerZ = dz + 1.1f
        sim.playerY = 0.1f
        val snapBefore = sim.snapshot(60)
        assertTrue("Interact prompt should show near door", snapBefore.interactPromptVisible)
        assertEquals("فتح الباب", snapBefore.interactPromptAr)

        sim.interactNearest()
        assertTrue("Door should open via interactNearest", frontDoor.isOpen)

        val fridge = house.containers.first()
        val foodBefore = sim.vitals.foodRations
        sim.playerX = fridge.x
        sim.playerZ = fridge.z + 0.8f
        sim.playerY = fridge.y
        sim.interactNearest()
        assertTrue("Container should be marked looted", fridge.looted)
        assertTrue("Looting fridge should grant food ration", sim.vitals.foodRations > foodBefore)

        // Interacting again must not duplicate loot
        val foodAfter = sim.vitals.foodRations
        sim.interactNearest()
        assertEquals("Container cannot be looted twice", foodAfter, sim.vitals.foodRations)
    }

    @Test
    fun environmentWeatherSystem_dayNightWeatherAndWaterWorkAcrossZones() {
        val env = StageEnvironmentCatalog.forStage(1)
        val noon = EnvironmentWeatherSystem.evaluateDayNight(12f, env)
        val dusk = EnvironmentWeatherSystem.evaluateDayNight(18f, env)
        val night = EnvironmentWeatherSystem.evaluateDayNight(0f, env)

        assertTrue("Noon must be brighter than night", noon.dayFactor > 0.85f && night.dayFactor < 0.25f)
        assertTrue("Stars visible at night, hidden at noon", night.starVisibility > 0.8f && noon.starVisibility < 0.05f)
        assertTrue("Dusk has elevated sunset glow", dusk.sunsetFactor > noon.sunsetFactor)
        assertTrue("Streetlamps brighter at night than noon", night.lampIntensity > noon.lampIntensity)

        val clearW = EnvironmentWeatherSystem.stepWeather(0.016f, ZoneWeather.CLEAR)
        val rainW = EnvironmentWeatherSystem.stepWeather(0.016f, ZoneWeather.RAIN)
        val sandW = EnvironmentWeatherSystem.stepWeather(0.016f, ZoneWeather.SANDSTORM)
        assertTrue("Rain makes roads wet", rainW.wetness > clearW.wetness)
        assertTrue("Sandstorm has strongest wind", sandW.windStrength > rainW.windStrength && rainW.windStrength > clearW.windStrength)

        // Trigger lightning across storm frames
        var sawLightning = false
        repeat(600) {
            if (EnvironmentWeatherSystem.stepWeather(0.02f, ZoneWeather.RAIN).lightningFlash > 0.1f) {
                sawLightning = true
            }
        }
        assertTrue("Rainstorm should eventually produce lightning flash", sawLightning)

        assertMeshFinite("starFieldMesh", EnvironmentWeatherSystem.starFieldMesh)
        assertTrue(EnvironmentWeatherSystem.starFieldMesh.vertexCount > 0)

        for (zone in ZoneId.entries) {
            val waters = EnvironmentWeatherSystem.waterBodiesFor(zone)
            assertTrue("Zone $zone should have water body or puddles", waters.isNotEmpty())
            val firstWater = waters.first()
            assertNotNull(EnvironmentWeatherSystem.isInWater(zone, firstWater.centerX, firstWater.centerZ))
            val wMesh = EnvironmentWeatherSystem.buildWaterMesh(zone)
            assertTrue("Water mesh for $zone must have vertices", wMesh.vertexCount > 0)
            assertMeshFinite("$zone.water", wMesh)
        }
    }

    @Test
    fun worldDetailsBuilder_generatesValidGeometryAcrossAllZonesAndTiers() {
        for (tier in listOf(GraphicsTier.SMOOTH, GraphicsTier.STANDARD, GraphicsTier.ULTRA)) {
            for (zone in ZoneId.entries) {
                val d = WorldDetailsAndNatureBuilder.getOrCreate(zone, tier)
                assertTrue("Mountain ring non-empty for $zone", d.mountainRing.vertexCount > 0)
                assertMeshFinite("$zone.$tier.mountains", d.mountainRing)
                assertMeshFinite("$zone.$tier.road", d.roadDetails)
                assertMeshFinite("$zone.$tier.concrete", d.concreteProps)
                assertMeshFinite("$zone.$tier.metal", d.metalProps)
                assertMeshFinite("$zone.$tier.bark", d.barkProps)
                assertMeshFinite("$zone.$tier.foliage", d.foliageSway)
                assertMeshFinite("$zone.$tier.desert", d.desertProps)
                assertMeshFinite("$zone.$tier.lamps", d.emissiveLamps)
            }
        }
    }

    @Test
    fun allZombieArchetypes_haveValidHighAndLowLodMeshes() {
        for (type in ZombieType.entries) {
            val hi = CharacterMeshLibrary.zombie(type, highLod = true)
            val lo = CharacterMeshLibrary.zombie(type, highLod = false)
            assertTrue("$type HI torso empty", hi.torso.vertexCount > 0)
            assertTrue("$type HI head empty", hi.head.vertexCount > 0)
            assertTrue("$type LO torso empty", lo.torso.vertexCount > 0)
            assertMeshFinite("$type.hi.torso", hi.torso)
            assertMeshFinite("$type.hi.head", hi.head)
            assertMeshFinite("$type.lo.torso", lo.torso)
        }
    }

    @Test
    fun hudAndSimulation_haveNoQuickTurn180ButtonLeftovers() {
        val srcRoot = File("src/main/java")
        if (srcRoot.exists()) {
            val hits = srcRoot.walkTopDown()
                .filter { it.isFile && it.extension == "kt" }
                .flatMap { f ->
                    f.readLines().mapIndexedNotNull { idx, line ->
                        if (line.contains("hud_turn_180_button") || line.contains("quickTurn180") || line.contains("TURN_180")) {
                            "${f.name}:${idx + 1}"
                        } else null
                    }
                }
                .toList()
            assertTrue("Expected zero 180° button references, found $hits", hits.isEmpty())
        }
    }
}
