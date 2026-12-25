package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.isFacebookConfigured
import com.example.engine.GlbModelLoader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.nio.ByteBuffer
import java.nio.ByteOrder

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertTrue("Expected non-blank app_name", appName.isNotBlank())
  }

  @Test
  fun `parseGlb parses valid GLB v2 binary triangle`() {
    // 3 vertices (VEC3 float) + 3 indices (UNSIGNED_SHORT) padded to 4-byte boundary
    val binBuf = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
    // v0 (0, 0, 0), v1 (1, 0, 0), v2 (0, 1, 0)
    binBuf.putFloat(0f).putFloat(0f).putFloat(0f)
    binBuf.putFloat(1f).putFloat(0f).putFloat(0f)
    binBuf.putFloat(0f).putFloat(1f).putFloat(0f)
    // indices 0, 1, 2 (6 bytes + 2 padding bytes)
    binBuf.putShort(0).putShort(1).putShort(2).putShort(0)
    val binBytes = binBuf.array()

    val jsonRaw = """{"asset":{"version":"2.0"},"buffers":[{"byteLength":44}],"bufferViews":[{"buffer":0,"byteOffset":0,"byteLength":36},{"buffer":0,"byteOffset":36,"byteLength":6}],"accessors":[{"bufferView":0,"componentType":5126,"count":3,"type":"VEC3"},{"bufferView":1,"componentType":5123,"count":3,"type":"SCALAR"}],"materials":[{"pbrMetallicRoughness":{"baseColorFactor":[0.8,0.4,0.2,1.0]}}],"meshes":[{"name":"tri_test","primitives":[{"attributes":{"POSITION":0},"indices":1,"material":0}]}]}"""
    val jsonPadLen = (4 - (jsonRaw.toByteArray(Charsets.UTF_8).size % 4)) % 4
    val jsonBytes = (jsonRaw + " ".repeat(jsonPadLen)).toByteArray(Charsets.UTF_8)

    val totalLen = 12 + 8 + jsonBytes.size + 8 + binBytes.size
    val glb = ByteBuffer.allocate(totalLen).order(ByteOrder.LITTLE_ENDIAN)
    glb.putInt(0x46546C67) // "glTF"
    glb.putInt(2)          // version 2
    glb.putInt(totalLen)
    glb.putInt(jsonBytes.size)
    glb.putInt(0x4E4F534A) // "JSON"
    glb.put(jsonBytes)
    glb.putInt(binBytes.size)
    glb.putInt(0x004E4942) // "BIN\0"
    glb.put(binBytes)

    val parsed = GlbModelLoader.parseGlb(glb.array())
    assertNotNull("Expected valid parsed GLB model", parsed)
    assertEquals("tri_test", parsed!!.nodeName)
    assertEquals(3, parsed.mesh.vertexCount)
  }

  @Test
  fun `isFacebookConfigured returns false on blank Meta placeholders`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    assertFalse("Expected unconfigured Meta App ID / Client Token to return false safely", isFacebookConfigured(context))
  }

  @Test
  fun `localSaveStore persists purchases synchronously and merge preserves unsynced purchases`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val store1 = com.example.data.LocalSaveStore(context)
    val purchased = com.example.game.model.PlayerProfile(
      userId = "test_buyer_uid",
      playerId = "ZS-TEST9999",
      cash = 240L,
      gems = 5L,
      ownedWeapons = listOf("RED9", "SHOTGUN"),
      ownedEquipment = listOf("SWAT_HELMET"),
      equippedHelmet = "SWAT_HELMET",
      equippedWeapon = "SHOTGUN",
      primaryWeaponSlot = "SHOTGUN",
      secondaryWeaponSlot = "RED9",
      activeSlot = 1,
      weaponUpgrades = mapOf("SHOTGUN" to mapOf("DAMAGE" to 3L, "RELOAD" to 2L, "CAPACITY" to 1L, "FIRERATE" to 1L)),
      backpackTier = 2L,
      medkits = 4L,
      grenades = 3L,
      ammoReserve = mapOf("RED9" to 84L, "SHOTGUN" to 40L),
      scrap = 12L
    )
    store1.save(purchased, pendingSync = true)

    // Fresh store instance simulating app restart
    val store2 = com.example.data.LocalSaveStore(context)
    val loaded = store2.load("test_buyer_uid")
    assertNotNull(loaded)
    assertTrue(store2.hasPendingSync("test_buyer_uid"))
    assertEquals(240L, loaded!!.cash)
    assertTrue(loaded.ownedWeapons.contains("SHOTGUN"))
    assertTrue(loaded.ownedEquipment.contains("SWAT_HELMET"))
    assertEquals("SWAT_HELMET", loaded.equippedHelmet)
    assertEquals("SHOTGUN", loaded.equippedWeapon)
    assertEquals(2L, loaded.backpackTier)
    assertEquals(3L, loaded.weaponUpgrades["SHOTGUN"]?.get("DAMAGE"))
    assertEquals(40L, loaded.ammoReserve["SHOTGUN"])

    // Stale cloud snapshot arriving before sync completes MUST NOT wipe purchase or resurrect spent cash
    val staleCloud = com.example.game.model.PlayerProfile(
      userId = "test_buyer_uid",
      playerId = "ZS-TEST9999",
      cash = 990L,
      gems = 8L,
      ownedWeapons = listOf("RED9"),
      ownedEquipment = emptyList(),
      equippedWeapon = "RED9",
      primaryWeaponSlot = "RED9",
      backpackTier = 1L,
      medkits = 3L,
      ammoReserve = mapOf("RED9" to 84L)
    )
    val merged = com.example.data.LocalSaveStore.mergeOfflineAndCloud(
      local = loaded,
      cloud = staleCloud,
      preferLocalBalances = true
    )
    assertEquals("Must keep local post-purchase cash", 240L, merged.cash)
    assertTrue("Must keep purchased SHOTGUN", merged.ownedWeapons.contains("SHOTGUN"))
    assertTrue("Must keep purchased SWAT_HELMET", merged.ownedEquipment.contains("SWAT_HELMET"))
    assertEquals("SWAT_HELMET", merged.equippedHelmet)
    assertEquals("SHOTGUN", merged.equippedWeapon)
    assertEquals(2L, merged.backpackTier)
    assertEquals(40L, merged.ammoReserve["SHOTGUN"])
    assertEquals(4L, merged.medkits)
  }

  @Test
  fun `graphics tiers expose Low Medium High Ultra in ascending order`() {
    val labels = com.example.game.model.GraphicsTier.displayOrder.map { it.nameEn }
    assertEquals(listOf("Low", "Medium", "High", "Ultra"), labels)
  }

  @Test
  fun `all 10 showcase biomes build non-empty 3D landmark geometry`() {
    val zones = listOf(
      com.example.game.model.ZoneId.ABANDONED_CITY,
      com.example.game.model.ZoneId.INFECTED_VILLAGE,
      com.example.game.model.ZoneId.DARK_FOREST,
      com.example.game.model.ZoneId.MILITARY_BASE,
      com.example.game.model.ZoneId.ABANDONED_HOSPITAL,
      com.example.game.model.ZoneId.INDUSTRIAL_ZONE,
      com.example.game.model.ZoneId.SCORCHED_DESERT,
      com.example.game.model.ZoneId.COASTAL_DOCKS,
      com.example.game.model.ZoneId.SNOW_MOUNTAINS,
      com.example.game.model.ZoneId.ABANDONED_MALL
    )
    zones.forEach { zone ->
      val ground = com.example.engine.MeshBuilder(8192)
      val road = com.example.engine.MeshBuilder(8192)
      val concrete = com.example.engine.MeshBuilder(16384)
      val metal = com.example.engine.MeshBuilder(16384)
      val bark = com.example.engine.MeshBuilder(8192)
      val foliage = com.example.engine.MeshBuilder(8192)
      val emissive = com.example.engine.MeshBuilder(8192)
      val obstacles = mutableListOf<com.example.engine.AabbObstacle>()
      com.example.engine.ZoneBiomeBuilders.populateZone(
        zone = zone,
        cx = 0f,
        cz = 0f,
        detail = 1.0f,
        veg = 1.0f,
        ground = ground,
        road = road,
        concrete = concrete,
        metal = metal,
        bark = bark,
        foliage = foliage,
        emissive = emissive,
        obstacles = obstacles
      )
      assertTrue("Zone ${zone.name} ground mesh must be non-empty", ground.build().vertexCount > 0)
      val structVerts = concrete.build().vertexCount + metal.build().vertexCount + bark.build().vertexCount
      assertTrue("Zone ${zone.name} must build rich 3D structures", structVerts > 100)
      assertTrue("Zone ${zone.name} must register obstacles", obstacles.isNotEmpty())
    }
  }

  @Test
  fun `concurrent chest opening and GL render snapshotting never throws or duplicates rewards`() {
    val sound = com.example.engine.SoundEngine().apply { enabled = false }
    val sim = com.example.engine.GameSimulation(sound) {}
    val profile = com.example.game.model.PlayerProfile(userId = "u_crate", playerId = "PLR-CRATE")
    sim.startSession(profile, stage = 1, replay = false)

    // Place a single chest right next to the player
    sim.lootItems.clear()
    sim.lootItems.add(
      com.example.engine.SimLoot(
        id = 777,
        kind = com.example.engine.LootKind.TREASURE_CHEST,
        x = sim.playerX,
        z = sim.playerZ,
        amount = 1,
        treasureId = com.example.game.model.TreasureId.GOLD_WATCH
      )
    )

    val errors = java.util.concurrent.CopyOnWriteArrayList<Throwable>()
    val renderThread = Thread {
      repeat(500) {
        try {
          val frame = sim.captureRenderSnapshot()
          frame.lootItems.forEach { it.id }
          frame.zombies.forEach { it.x }
          frame.effects.forEach { it.life }
        } catch (t: Throwable) {
          errors.add(t)
        }
      }
    }
    val uiThreads = (1..4).map {
      Thread {
        repeat(100) {
          try {
            sim.interactNearest()
          } catch (t: Throwable) {
            errors.add(t)
          }
        }
      }
    }
    renderThread.start()
    uiThreads.forEach { it.start() }
    renderThread.join()
    uiThreads.forEach { it.join() }

    assertTrue("Expected zero concurrency errors, got: $errors", errors.isEmpty())
    assertEquals("Chest (90) + Stage 1 side quest (39) must grant reward exactly once", 129, sim.cashEarned)
    assertEquals("Chest must grant exactly 1 gem", 1, sim.gemsEarned)
    assertEquals("Chest must be removed from world", 0, sim.lootItems.size)
    assertTrue("Side quest must be marked completed once", sim.activeQuests.any { it.isSideQuest && it.completed && it.rewardClaimed })
  }

  @Test
  fun `all 21 bundled GLB models parse multi-mesh and all 26 PBR PNGs decode via Android AssetManager`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val modelFiles = context.assets.list("models")?.filter { it.endsWith(".glb") }?.sorted() ?: emptyList()
    assertEquals("Expected 21 bundled GLB models in APK assets", 21, modelFiles.size)
    var totalParts = 0
    for (name in modelFiles) {
      val bytes = context.assets.open("models/$name").use { it.readBytes() }
      val parsed = com.example.engine.GlbModelLoader.parseGlb(bytes)
      assertNotNull("GLB failed to parse: $name", parsed)
      assertTrue("$name should parse >=2 multi-mesh parts, got ${parsed!!.parts.size}", parsed.parts.size >= 2)
      assertTrue("$name merged mesh empty", parsed.mesh.vertexCount > 0)
      totalParts += parsed.parts.size
      if (name.startsWith("survivor_") || name.startsWith("zombie_")) {
        assertTrue("$name missing Arm_L", parsed.parts.any { it.name.equals("Arm_L", true) })
        assertTrue("$name missing Leg_L", parsed.parts.any { it.name.equals("Leg_L", true) })
      }
      if (name == "prop_treasure_chest.glb") {
        assertTrue("Treasure chest missing emissive latch", parsed.parts.any { it.isEmissive })
      }
    }
    assertTrue("Expected >=100 total GLB sub-mesh parts across 21 models, got $totalParts", totalParts >= 100)

    val pbrPaths = com.example.engine.ProceduralTextures.ALL_PBR_ASSET_PATHS
    assertEquals("Expected 26 PBR PNG paths", 26, pbrPaths.size)
    for (path in pbrPaths) {
      val bytes = context.assets.open(path).use { it.readBytes() }
      assertTrue("Empty PBR PNG: $path", bytes.size > 100)
      val bmp = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
      assertNotNull("BitmapFactory failed to decode $path", bmp)
      assertTrue("Invalid dimensions for $path", bmp.width >= 64 && bmp.height >= 64)
      bmp.recycle()
    }
  }

  @Test
  fun `CrashDiagnostics records reads counts and clears error logs safely`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    com.example.data.CrashDiagnostics.initDir(context.filesDir)
    com.example.data.CrashDiagnostics.clearLogs()
    com.example.data.CrashDiagnostics.recordAction("TEST_OPEN_CHEST", stage = 7)
    com.example.data.CrashDiagnostics.recordError("UNIT_TEST", IllegalStateException("Simulated crate glitch"))

    val logs = com.example.data.CrashDiagnostics.readRecentLogs()
    assertTrue(logs.contains("UNIT_TEST"))
    assertTrue(logs.contains("stage=7"))
    assertTrue(logs.contains("TEST_OPEN_CHEST"))
    assertTrue(com.example.data.CrashDiagnostics.logCount() >= 1)
    assertTrue(com.example.data.CrashDiagnostics.memorySummary().contains("RAM"))

    com.example.data.CrashDiagnostics.clearLogs()
    assertEquals(0, com.example.data.CrashDiagnostics.logCount())
  }

  @Test
  fun `WorldMetaStore persists shelter upgrades and WorldMetaCatalog unlocks cleanly`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val store = com.example.data.WorldMetaStore(context)
    val updated = com.example.game.model.ShelterState(
      roomLevels = mapOf(
        com.example.game.model.ShelterRoom.ARMORY to 3,
        com.example.game.model.ShelterRoom.MED_BAY to 2,
        com.example.game.model.ShelterRoom.WATCHTOWER to 1,
        com.example.game.model.ShelterRoom.GENERATOR to 4
      ),
      shelterSupplies = 12
    )
    store.save("u_meta", updated)
    val reloaded = com.example.data.WorldMetaStore(context).load("u_meta")
    assertEquals(3, reloaded.levelOf(com.example.game.model.ShelterRoom.ARMORY))
    assertEquals(2, reloaded.levelOf(com.example.game.model.ShelterRoom.MED_BAY))
    assertEquals(4, reloaded.levelOf(com.example.game.model.ShelterRoom.GENERATOR))
    assertEquals(12, reloaded.shelterSupplies)
    assertTrue(com.example.game.model.WorldMetaCatalog.unlockedSurvivors(30).size >= 4)
    assertTrue(com.example.game.model.WorldMetaCatalog.unlockedIntel(25).size >= 3)
  }
}
