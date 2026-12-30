package com.example

import com.example.engine.EnterableBuildingSystem
import com.example.engine.GlbModelLoader
import com.example.engine.WorldDetailsAndNatureBuilder
import com.example.engine.ZoneBiomeBuilders
import com.example.game.model.CampaignCatalog
import com.example.game.model.ChapterId
import com.example.game.model.CharacterPreset
import com.example.game.model.ControlAndGraphicsSettings
import com.example.game.model.GraphicsTier
import com.example.game.model.WeaponId
import com.example.game.model.ZombieType
import com.example.game.model.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

@RunWith(RobolectricTestRunner::class)
class V330GraphicsAndCollisionTest {

    private fun readPngDimensions(file: File): Pair<Int, Int> {
        val bytes = file.readBytes()
        assertTrue("PNG too small: ${file.path}", bytes.size > 24)
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)
        assertEquals("Invalid PNG signature for ${file.path}", 0x89504E47.toInt(), bb.getInt(0))
        val width = bb.getInt(16)
        val height = bb.getInt(20)
        return width to height
    }

    private fun resolveAssetsDir(subPath: String): File {
        val candidates = listOf(
            File("src/main/assets/$subPath"),
            File("app/src/main/assets/$subPath")
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("Could not locate assets/$subPath from cwd=${File(".").absolutePath}")
    }

    @Test
    fun graphicsPresetsEliminateBlurAndScaleCleanly() {
        assertEquals(1.0f, GraphicsTier.HIGH.renderScale, 0.001f)
        assertEquals(1.0f, GraphicsTier.ULTRA.renderScale, 0.001f)
        assertEquals(128, GraphicsTier.SMOOTH.textureSize)
        assertEquals(256, GraphicsTier.STANDARD.textureSize)
        assertEquals(512, GraphicsTier.HIGH.textureSize)
        assertEquals(1024, GraphicsTier.ULTRA.textureSize)
        assertTrue(GraphicsTier.SMOOTH.drawDistance < GraphicsTier.STANDARD.drawDistance)
        assertTrue(GraphicsTier.STANDARD.drawDistance < GraphicsTier.HIGH.drawDistance)
        assertTrue(GraphicsTier.HIGH.drawDistance < GraphicsTier.ULTRA.drawDistance)
        assertTrue(GraphicsTier.ULTRA.fogDensity < GraphicsTier.HIGH.fogDensity)
        assertTrue(GraphicsTier.HIGH.fogDensity < GraphicsTier.STANDARD.fogDensity)
        assertTrue(GraphicsTier.STANDARD.fogDensity < GraphicsTier.SMOOTH.fogDensity)

        val highFog = ControlAndGraphicsSettings(graphicsTier = GraphicsTier.HIGH, fogQualityOverride = 2)
            .effectiveFogDensity(0.01f)
        val lowFog = ControlAndGraphicsSettings(graphicsTier = GraphicsTier.SMOOTH, fogQualityOverride = 0)
            .effectiveFogDensity(0.01f)
        assertTrue(highFog < lowFog)
    }

    @Test
    fun bundledHighResPbrTexturesExistAndMatchExpectedDimensions() {
        val pbrDir = resolveAssetsDir("textures/pbr")
        val coreMaterials = listOf(
            "asphalt", "airport_tarmac", "concrete", "bark", "desert_sand",
            "foliage", "forest_moss", "hospital_tile", "industrial_hazard",
            "metal_rusted", "snow", "tactical_fabric", "wood_crate"
        )
        val extraMaterials = listOf(
            "water_ripple", "wood_floor", "brick_wall",
            "plaster_wall", "cracked_asphalt", "desert_ripple"
        )
        coreMaterials.forEach { mat ->
            val albedo = File(pbrDir, "${mat}_albedo.png")
            val normal = File(pbrDir, "${mat}_normal.png")
            val orm = File(pbrDir, "${mat}_orm.png")
            assertTrue("Missing $albedo", albedo.isFile)
            assertTrue("Missing $normal", normal.isFile)
            assertTrue("Missing $orm", orm.isFile)
            assertEquals("Albedo $mat should be 1024x1024", 1024 to 1024, readPngDimensions(albedo))
            assertEquals("Normal $mat should be 1024x1024", 1024 to 1024, readPngDimensions(normal))
            assertEquals("ORM $mat should be 512x512", 512 to 512, readPngDimensions(orm))
        }
        extraMaterials.forEach { mat ->
            val albedo = File(pbrDir, "${mat}_albedo.png")
            val normal = File(pbrDir, "${mat}_normal.png")
            val orm = File(pbrDir, "${mat}_orm.png")
            assertTrue("Missing $albedo", albedo.isFile)
            assertTrue("Missing $normal", normal.isFile)
            assertTrue("Missing $orm", orm.isFile)
            assertEquals("Extra albedo $mat should be 512x512", 512 to 512, readPngDimensions(albedo))
            assertEquals("Extra normal $mat should be 512x512", 512 to 512, readPngDimensions(normal))
            assertEquals("Extra ORM $mat should be 512x512", 512 to 512, readPngDimensions(orm))
        }
    }

    @Test
    fun allGlbModelsParseWithValidPbrFactorsAndGeometry() {
        val modelsDir = resolveAssetsDir("models")
        val glbFiles = modelsDir.walkTopDown().filter { it.isFile && it.extension.equals("glb", true) }.toList()
        assertTrue("Expected at least 20 GLB assets, found ${glbFiles.size}", glbFiles.size >= 20)
        glbFiles.forEach { file ->
            val parsed = GlbModelLoader.parseGlb(file.readBytes())
            assertNotNull("Failed to parse GLB: ${file.name}", parsed)
            assertTrue("Empty GLB mesh: ${file.name}", parsed!!.mesh.vertexCount > 0)
            parsed.parts.forEach { part ->
                assertTrue("Metallic out of range in ${file.name}/${part.name}", part.metallicFactor in 0f..1f)
                assertTrue("Roughness out of range in ${file.name}/${part.name}", part.roughnessFactor in 0f..1f)
            }
        }
    }

    @Test
    fun worldDetailsGenerateCollidersForPropsAcrossBiomes() {
        val urban = WorldDetailsAndNatureBuilder.buildForZone(ZoneId.ABANDONED_CITY, GraphicsTier.HIGH)
        val desert = WorldDetailsAndNatureBuilder.buildForZone(ZoneId.SCORCHED_DESERT, GraphicsTier.HIGH)
        val forest = WorldDetailsAndNatureBuilder.buildForZone(ZoneId.DARK_FOREST, GraphicsTier.HIGH)
        // Urban has vehicles (3) + containers (2) + barrel clusters (2) + streetlamps + gantry + rocks (10) + trees (14)
        assertTrue("Urban extraObstacles too few: ${urban.extraObstacles.size}", urban.extraObstacles.size >= 35)
        // Desert has pickup (1) + cacti (10) + camp frame (1) + rural lanterns (4) + rocks (10) + dead trees (6)
        assertTrue("Desert extraObstacles too few: ${desert.extraObstacles.size}", desert.extraObstacles.size >= 30)
        // Forest has pickup (1) + rural lanterns (4) + rocks (10) + trees (14)
        assertTrue("Forest extraObstacles too few: ${forest.extraObstacles.size}", forest.extraObstacles.size >= 25)

        // Ensure ZoneBiomeBuilders also registers solid colliders for city perimeter lamps/trees/barrels
        val obs = mutableListOf<com.example.engine.AabbObstacle>()
        ZoneBiomeBuilders.populateZone(
            ZoneId.ABANDONED_CITY, 0f, 0f, 0.9f, 0.8f,
            com.example.engine.MeshBuilder(64), com.example.engine.MeshBuilder(64),
            com.example.engine.MeshBuilder(64), com.example.engine.MeshBuilder(64),
            com.example.engine.MeshBuilder(64), com.example.engine.MeshBuilder(64),
            com.example.engine.MeshBuilder(64), obs
        )
        assertTrue("City biome obstacles should include lamps/trees/barrels", obs.size >= 28)
    }

    @Test
    fun enterableBuildingRaycastStopsAtWallsAndClosedDoorsButPassesOpenDoors() {
        val zone = ZoneId.ABANDONED_CITY
        val data = EnterableBuildingSystem.getOrCreate(zone, GraphicsTier.HIGH)
        val house = data.buildings.first()
        val frontDoor = house.doors.first()
        val (doorX, doorZ) = frontDoor.closedCenterXZ()
        val rayY = frontDoor.hingeY + 1.1f

        // Closed door blocks ray fired from just outside toward interior (-Z)
        frontDoor.isOpen = false
        frontDoor.openProgress = 0f
        val hitClosed = EnterableBuildingSystem.nearestHitDistance(
            zone, doorX, rayY, doorZ + 3.0f, 0f, 0f, -1f, 20f
        )
        assertTrue("Closed door should block bullet ray (got $hitClosed)", hitClosed < 3.5f)

        // Fully open door lets bullet ray travel past doorway into building
        frontDoor.isOpen = true
        frontDoor.openProgress = 1f
        val hitOpen = EnterableBuildingSystem.nearestHitDistance(
            zone, doorX, rayY, doorZ + 3.0f, 0f, 0f, -1f, 20f
        )
        assertTrue("Open door should let bullet ray travel further inside (open=$hitOpen, closed=$hitClosed)", hitOpen > hitClosed + 1.0f)

        // Exterior side wall blocks bullets strictly outside-to-inside
        val sideWall = house.walls.first()
        val wallX = (sideWall.minX + sideWall.maxX) * 0.5f
        val wallZ = (sideWall.minZ + sideWall.maxZ) * 0.5f
        val hitWall = EnterableBuildingSystem.nearestHitDistance(
            zone, wallX, 1.5f, sideWall.maxZ + 4.0f, 0f, 0f, -1f, 20f
        )
        assertTrue("Solid exterior wall should block bullet ray (got $hitWall)", hitWall < 4.5f)
        assertTrue("Wall center Z sanity", wallZ.isFinite())
    }

    @Test
    fun coreGameCatalogRemainsIntact() {
        assertEquals(8, ChapterId.entries.size)
        assertEquals(400, CampaignCatalog.TOTAL_STAGES)
        assertEquals(30, ZoneId.entries.size)
        assertEquals(20, CharacterPreset.entries.size)
        assertEquals(50, WeaponId.entries.size)
        assertEquals(13, ZombieType.entries.size)
    }
}
