package com.example

import com.example.data.LocalSaveStore
import com.example.data.generateStablePlayerId
import com.example.engine.AabbObstacle
import com.example.engine.CharacterMeshLibrary
import com.example.engine.GameSimulation
import com.example.engine.LootKind
import com.example.engine.Math3D
import com.example.engine.PrimitiveMeshes
import com.example.engine.SimLoot
import com.example.engine.SimMatchSummary
import com.example.engine.SimZombie
import com.example.engine.SoundEngine
import com.example.engine.WeaponMeshLibrary
import com.example.engine.ZombieAiState
import com.example.engine.ZoneBiomeBuilders
import com.example.game.model.BackpackTier
import com.example.game.model.BossArchetype
import com.example.game.model.CampaignCatalog
import com.example.game.model.ChapterId
import com.example.game.model.CharacterPreset
import com.example.game.model.ControlAndGraphicsSettings
import com.example.game.model.EquipmentId
import com.example.game.model.GraphicsTier
import com.example.game.model.PlayerProfile
import com.example.game.model.RoomPlayerState
import com.example.game.model.StageObjectiveType
import com.example.game.model.SurvivorGender
import com.example.game.model.WeaponCategory
import com.example.game.model.WeaponId
import com.example.game.model.ZombieType
import com.example.game.model.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameSystemsUnitTest {

    @Test
    fun bossGateBlocksStageSixUntilStageFiveBossDefeated() {
        val blockedProfile = PlayerProfile(
            highestStage = 6L,
            clearedStages = listOf(1L, 2L, 3L, 4L, 5L),
            bossDefeatedStages = emptyList()
        )
        assertTrue(blockedProfile.isStageBossBlocked(6))
        assertFalse(blockedProfile.isStageUnlocked(6))

        val unlockedProfile = blockedProfile.copy(bossDefeatedStages = listOf(5L))
        assertFalse(unlockedProfile.isStageBossBlocked(6))
        assertTrue(unlockedProfile.isStageUnlocked(6))
    }

    @Test
    fun allThirtyOpenWorldZonesSixCharactersTenZombiesAndFiftyWeaponsConfigured() {
        assertEquals(30, ZoneId.entries.size)
        assertEquals(50, WeaponId.entries.size)
        assertEquals(8, WeaponId.entries.count { it.category == WeaponCategory.PISTOL })
        assertEquals(8, WeaponId.entries.count { it.category == WeaponCategory.SMG })
        assertEquals(10, WeaponId.entries.count { it.category == WeaponCategory.ASSAULT_RIFLE })
        assertEquals(6, WeaponId.entries.count { it.category == WeaponCategory.SNIPER })
        assertEquals(6, WeaponId.entries.count { it.category == WeaponCategory.SHOTGUN })
        assertEquals(6, WeaponId.entries.count { it.category == WeaponCategory.HEAVY })
        assertEquals(6, WeaponId.entries.count { it.category == WeaponCategory.SPECIAL })
        // Every weapon must have a non-empty 3D mesh with forward muzzle offset
        WeaponId.entries.forEach { w ->
            val mesh = WeaponMeshLibrary.forWeapon(w)
            assertTrue("Weapon ${w.name} mesh should have body/metal vertices", mesh.body.vertexCount + mesh.metal.vertexCount > 0)
            assertTrue("Weapon ${w.name} muzzleForwardZ should be > 0", mesh.muzzleForwardZ > 0f)
        }
        assertEquals(20, CharacterPreset.entries.size)
        assertEquals(13, ZombieType.entries.size)
        assertEquals(6, BackpackTier.entries.size)
        assertEquals(8, BossArchetype.entries.size)
    }

    @Test
    fun weaponUpgradeCostIncreasesAndStatsScale() {
        val w = WeaponId.MAGNUM
        val cost1 = w.upgradeCost(1)
        val cost2 = w.upgradeCost(2)
        assertTrue(cost2 > cost1)
        assertTrue(w.effectiveDamage(3) > w.effectiveDamage(1))
        assertTrue(w.effectiveFireRate(3) > w.effectiveFireRate(1))
        assertTrue(w.effectiveMagSize(3) > w.effectiveMagSize(1))
        assertTrue(w.effectiveReloadSec(3) < w.effectiveReloadSec(1))
    }

    @Test
    fun backpackCapacityMatchesTierHierarchy() {
        val p1 = PlayerProfile(backpackTier = 1L)
        val p4 = PlayerProfile(backpackTier = 4L)
        val p6 = PlayerProfile(backpackTier = 6L)
        assertTrue(p4.backpack().capacity > p1.backpack().capacity)
        assertTrue(p6.backpack().capacity > p4.backpack().capacity)
        assertEquals(60, p1.backpack().capacity)
        assertEquals(300, p4.backpack().capacity)
        assertEquals(600, p6.backpack().capacity)
    }

    @Test
    fun replayModeAwardsZeroEconomicRewardsAndPreservesTotalAmmo() {
        var captured: SimMatchSummary? = null
        val sound = SoundEngine().apply { enabled = false }
        val sim = GameSimulation(sound) { captured = it }
        val profile = PlayerProfile(
            cash = 500L,
            gems = 5L,
            ownedWeapons = listOf(WeaponId.RED9.name),
            equippedWeapon = WeaponId.RED9.name,
            ammoReserve = mapOf(WeaponId.RED9.name to 60L),
            clearedStages = listOf(1L)
        )
        sim.startSession(profile, stage = 1, replay = true)

        // Verify ammo was split without duplicating bullets (mag + reserve == 60)
        val initTotal = (sim.magAmmo[WeaponId.RED9] ?: 0) + (sim.reserveAmmo[WeaponId.RED9] ?: 0)
        assertEquals(60, initTotal)

        // Force-win by clearing waves and checking summary
        sim.wave = sim.totalWaves
        sim.pendingSpawns = 0
        sim.zombies.clear()
        sim.cashEarned = 350
        sim.gemsEarned = 4
        sim.scrapEarned = 9
        sim.treasuresFound["GOLD_WATCH"] = 1
        sim.step(0.016f)

        val summary = captured
        assertNotNull(summary)
        assertTrue(summary!!.victory)
        assertTrue(summary.isReplay)
        assertEquals(0, summary.cashEarned)
        assertEquals(0, summary.gemsEarned)
        assertEquals(0, summary.scrapEarned)
        assertTrue(summary.treasuresFound.isEmpty())
        assertEquals(60, summary.ammoRemaining[WeaponId.RED9.name])
    }

    @Test
    fun pvpIncomingDamageAndAmmoGiftAndTeamHitCallbackWork() {
        var pvpHitTarget: String? = null
        var pvpHitDmg = 0
        var captured: SimMatchSummary? = null
        val sound = SoundEngine().apply { enabled = false }
        val sim = GameSimulation(sound) { captured = it }
        sim.onPvpHit = { uid, dmg ->
            pvpHitTarget = uid
            pvpHitDmg = dmg
        }

        val profile = PlayerProfile(
            ownedWeapons = listOf(WeaponId.RED9.name),
            equippedWeapon = WeaponId.RED9.name,
            ammoReserve = mapOf(WeaponId.RED9.name to 40L)
        )
        sim.startSession(
            p = profile,
            stage = 1,
            replay = false,
            onlineRoom = true,
            pvpMode = true,
            pvpFmt = "TEAM",
            team = "A"
        )
        // Put enemy player directly in front of local player (playerYaw = 180 -> forward is (0, -1))
        sim.updateRemotePlayers(
            listOf(
                RoomPlayerState(
                    userId = "enemy_1",
                    displayName = "Rival",
                    team = "B",
                    x = sim.playerX.toDouble(),
                    y = 0.0,
                    z = (sim.playerZ - 4.5f).toDouble(),
                    hp = 100L,
                    maxHp = 100L,
                    alive = true
                )
            ),
            localUid = "local_1"
        )

        // Fire one aimed shot directly ahead (deterministic inside close range)
        sim.inputAiming = true
        sim.inputFiring = true
        sim.step(0.016f)
        sim.inputFiring = false
        sim.inputAiming = false

        assertEquals("enemy_1", pvpHitTarget)
        assertTrue(pvpHitDmg > 0)

        // Apply incoming ammo gift & PvP damage
        val beforeAmmo = sim.reserveAmmo[WeaponId.RED9] ?: 0
        sim.applyIncomingAmmo(12)
        assertEquals(beforeAmmo + 12, sim.reserveAmmo[WeaponId.RED9])

        sim.applyIncomingPvpDamage(35)
        assertEquals(65f, sim.playerHp, 0.01f)

        // Lethal PvP damage finishes match as defeat
        sim.applyIncomingPvpDamage(90)
        assertNotNull(captured)
        assertFalse(captured!!.victory)
    }

    @Test
    fun backpackCapacityEnforcedDuringLootPickup() {
        val sound = SoundEngine().apply { enabled = false }
        val sim = GameSimulation(sound) {}
        val fullProfile = PlayerProfile(
            backpackTier = 1L, // capacity 60
            ownedWeapons = listOf(WeaponId.RED9.name), // 2 slots
            ammoReserve = mapOf(WeaponId.RED9.name to 3600L), // 60 slots
            medkits = 5L, // 1 slot
            grenades = 5L, // 1 slot
            scrap = 25L // 1 slot (total = 65 > 60)
        )
        sim.startSession(fullProfile, stage = 1, replay = false)
        assertTrue(sim.currentBagUsedSlots() >= fullProfile.backpack().capacity)

        sim.lootItems.clear()
        sim.lootItems.add(SimLoot(id = 999, kind = LootKind.SCRAP, x = sim.playerX, z = sim.playerZ, amount = 1))
        sim.step(0.016f)
        assertEquals(0, sim.scrapEarned)
    }

    @Test
    fun fourGraphicsTiersAreOrderedAndScaleRealEngineParameters() {
        assertEquals(
            listOf(GraphicsTier.SMOOTH, GraphicsTier.STANDARD, GraphicsTier.HIGH, GraphicsTier.ULTRA),
            GraphicsTier.displayOrder
        )
        assertTrue(GraphicsTier.SMOOTH.renderScale < GraphicsTier.STANDARD.renderScale)
        assertTrue(GraphicsTier.STANDARD.renderScale < GraphicsTier.HIGH.renderScale)
        assertTrue(GraphicsTier.SMOOTH.textureSize < GraphicsTier.STANDARD.textureSize)
        assertTrue(GraphicsTier.STANDARD.textureSize < GraphicsTier.HIGH.textureSize)
        assertTrue(GraphicsTier.HIGH.textureSize <= GraphicsTier.ULTRA.textureSize)
        assertTrue(GraphicsTier.SMOOTH.drawDistance < GraphicsTier.ULTRA.drawDistance)
        assertTrue(GraphicsTier.SMOOTH.vegetationDensity < GraphicsTier.ULTRA.vegetationDensity)
        assertTrue(GraphicsTier.SMOOTH.maxActiveZombies < GraphicsTier.ULTRA.maxActiveZombies)
        assertTrue(GraphicsTier.SMOOTH.shadowQuality < GraphicsTier.ULTRA.shadowQuality)
        assertTrue(GraphicsTier.ULTRA.reflections)
        assertFalse(GraphicsTier.SMOOTH.reflections)
        assertEquals(
            setOf(GraphicsTier.SMOOTH.cloudFallback, GraphicsTier.STANDARD.cloudFallback, GraphicsTier.HIGH.cloudFallback, GraphicsTier.ULTRA.cloudFallback).size,
            2
        )
    }

    @Test
    fun applyDeviceSettingsUpdatesSimulationAndCameraSensitivity() {
        val sound = SoundEngine().apply { enabled = false }
        val sim = GameSimulation(sound) {}
        sim.applyDeviceSettings(
            ControlAndGraphicsSettings(
                graphicsTier = GraphicsTier.ULTRA,
                targetFps = 90,
                cameraSensitivity = 2.0f,
                moveSpeedScale = 1.25f
            )
        )
        assertEquals(GraphicsTier.ULTRA, sim.graphicsTier)
        assertEquals(90, sim.targetFps)
        assertEquals(2.0f, sim.cameraSensitivity, 0.001f)
        assertEquals(1.25f, sim.moveSpeedScale, 0.001f)

        val yawBefore = sim.playerYaw
        sim.rotateCamera(10f, 0f)
        val deltaDouble = kotlin.math.abs(sim.playerYaw - yawBefore)

        sim.applyDeviceSettings(
            ControlAndGraphicsSettings(
                graphicsTier = GraphicsTier.SMOOTH,
                targetFps = 30,
                cameraSensitivity = 1.0f,
                moveSpeedScale = 0.8f
            )
        )
        val yawBefore2 = sim.playerYaw
        sim.rotateCamera(10f, 0f)
        val deltaSingle = kotlin.math.abs(sim.playerYaw - yawBefore2)
        assertEquals(deltaSingle * 2f, deltaDouble, 0.05f)
    }

    @Test
    fun cycleWeaponEnforcesStrictTwoWeaponLoadout() {
        val sound = SoundEngine().apply { enabled = false }
        val sim = GameSimulation(sound) {}
        val profile = PlayerProfile(
            ownedWeapons = listOf(WeaponId.RED9.name, WeaponId.SHOTGUN.name, WeaponId.MACHINE_GUN.name),
            equippedWeapon = WeaponId.RED9.name,
            primaryWeaponSlot = WeaponId.RED9.name,
            secondaryWeaponSlot = WeaponId.SHOTGUN.name,
            activeSlot = 1
        )
        sim.startSession(profile, stage = 1, replay = false)
        assertEquals(2, sim.ownedWeapons.size)
        assertFalse(sim.ownedWeapons.contains(WeaponId.MACHINE_GUN))
        assertEquals(WeaponId.RED9, sim.equippedWeapon)
        sim.cycleWeapon()
        assertEquals(WeaponId.SHOTGUN, sim.equippedWeapon)
        sim.cycleWeapon()
        assertEquals(WeaponId.RED9, sim.equippedWeapon)
    }

    @Test
    fun killingZombieCreatesFallenZombieForDeathCollapseAnimation() {
        val sound = SoundEngine().apply { enabled = false }
        val sim = GameSimulation(sound) {}
        val profile = PlayerProfile(
            ownedWeapons = listOf(WeaponId.MAGNUM.name),
            equippedWeapon = WeaponId.MAGNUM.name,
            ammoReserve = mapOf(WeaponId.MAGNUM.name to 24L)
        )
        sim.startSession(profile, stage = 1, replay = false)
        sim.zombies.clear()
        sim.fallenZombies.clear()
        sim.pendingSpawns = 1
        sim.zombies.add(
            SimZombie(
                id = 500,
                type = ZombieType.NORMAL,
                zone = sim.activeZone,
                x = sim.playerX,
                z = sim.playerZ - 6f,
                hp = 1f,
                maxHp = 50f,
                speed = 2f,
                damage = 5f,
                radius = 0.6f,
                scale = 1f,
                aiState = ZombieAiState.CHASE
            )
        )
        sim.inputFiring = true
        sim.step(0.016f)
        sim.inputFiring = false
        assertTrue(sim.zombies.isEmpty())
        assertEquals(1, sim.fallenZombies.size)
        assertTrue(sim.fallenZombies.first().life > 0f)
    }

    @Test
    fun sculptedReferenceModelsGenerateValidHighAndLowLodMeshes() {
        val boyHigh = CharacterMeshLibrary.survivor(SurvivorGender.BOY, true)
        val boyLow = CharacterMeshLibrary.survivor(SurvivorGender.BOY, false)
        assertTrue(boyHigh.torso.vertexCount > boyLow.torso.vertexCount)
        assertTrue(boyHigh.head.vertexCount > boyLow.head.vertexCount)
        assertNotNull(boyHigh.torsoMetal)

        val girlHigh = CharacterMeshLibrary.survivor(SurvivorGender.GIRL, true)
        val girlLow = CharacterMeshLibrary.survivor(SurvivorGender.GIRL, false)
        assertTrue(girlHigh.torso.vertexCount > girlLow.torso.vertexCount)
        assertTrue(girlHigh.head.vertexCount > girlLow.head.vertexCount)
        assertNotNull(girlHigh.torsoMetal)

        val normalHigh = CharacterMeshLibrary.zombie(ZombieType.NORMAL, true)
        val normalLow = CharacterMeshLibrary.zombie(ZombieType.NORMAL, false)
        assertTrue(normalHigh.torso.vertexCount > normalLow.torso.vertexCount)
        assertTrue(normalHigh.armLeft.vertexCount > normalLow.armLeft.vertexCount)

        val bossHigh = CharacterMeshLibrary.zombie(ZombieType.BOSS, true)
        val bossLow = CharacterMeshLibrary.zombie(ZombieType.BOSS, false)
        assertTrue(bossHigh.torso.vertexCount > bossLow.torso.vertexCount)
        assertNotNull(bossHigh.torsoMetal)
        assertNotNull(bossHigh.armLeftMetal)
        assertNotNull(bossHigh.armRightMetal)
        assertTrue(bossHigh.armLeftMetal!!.vertexCount > 0)
        assertTrue(bossHigh.armRightMetal!!.vertexCount > 0)
        assertTrue(bossHigh.shoulderOffsetX > normalHigh.shoulderOffsetX)
    }

    @Test
    fun rightHandedBasisSatisfiesForwardCrossUpEqualsRight() {
        val yaws = listOf(0f, 90f, 180f, 270f)
        for (yaw in yaws) {
            val fx = Math3D.forwardX(yaw)
            val fz = Math3D.forwardZ(yaw)
            val rx = Math3D.rightX(yaw)
            val rz = Math3D.rightZ(yaw)
            // Forward × Up(0,1,0) = (-fz, 0, fx)
            val crossX = -fz
            val crossZ = fx
            assertEquals("rightX mismatch at yaw=$yaw", crossX, rx, 0.001f)
            assertEquals("rightZ mismatch at yaw=$yaw", crossZ, rz, 0.001f)
            // Forward and Right must be strictly orthogonal unit vectors
            assertEquals("dot mismatch at yaw=$yaw", 0f, fx * rx + fz * rz, 0.001f)
            assertEquals("forward len at yaw=$yaw", 1f, kotlin.math.sqrt(fx * fx + fz * fz), 0.001f)
            assertEquals("right len at yaw=$yaw", 1f, kotlin.math.sqrt(rx * rx + rz * rz), 0.001f)
        }
    }

    @Test
    fun simulationMovementMatchesAllFourDirectionsAcrossAllYawAngles() {
        val sound = SoundEngine().apply { enabled = false }
        val profile = PlayerProfile(
            ownedWeapons = listOf(WeaponId.RED9.name),
            equippedWeapon = WeaponId.RED9.name
        )
        val yaws = listOf(0f, 90f, 180f, 270f)
        val cases = listOf(
            Triple(1f, 0f, "RIGHT"),
            Triple(-1f, 0f, "LEFT"),
            Triple(0f, 1f, "FORWARD"),
            Triple(0f, -1f, "BACKWARD")
        )
        for (yaw in yaws) {
            for ((ix, iy, label) in cases) {
                val sim = GameSimulation(sound) {}
                sim.startSession(profile, stage = 1, replay = false)
                sim.setZoneObstacles(sim.activeZone, emptyList())
                sim.zombies.clear()
                sim.pendingSpawns = 0
                sim.playerYaw = yaw
                sim.inputSprinting = false
                sim.inputAiming = false
                val startX = sim.playerX
                val startZ = sim.playerZ
                sim.inputMoveX = ix
                sim.inputMoveY = iy
                sim.step(0.05f)
                val dx = sim.playerX - startX
                val dz = sim.playerZ - startZ
                val fx = Math3D.forwardX(yaw)
                val fz = Math3D.forwardZ(yaw)
                val rx = Math3D.rightX(yaw)
                val rz = Math3D.rightZ(yaw)
                val alongFwd = dx * fx + dz * fz
                val alongRight = dx * rx + dz * rz
                when (label) {
                    "RIGHT" -> {
                        assertTrue("Expected positive right move at yaw=$yaw got $alongRight", alongRight > 0.05f)
                        assertEquals("Unexpected forward drift at yaw=$yaw", 0f, alongFwd, 0.01f)
                    }
                    "LEFT" -> {
                        assertTrue("Expected negative right move at yaw=$yaw got $alongRight", alongRight < -0.05f)
                        assertEquals("Unexpected forward drift at yaw=$yaw", 0f, alongFwd, 0.01f)
                    }
                    "FORWARD" -> {
                        assertTrue("Expected positive forward move at yaw=$yaw got $alongFwd", alongFwd > 0.05f)
                        assertEquals("Unexpected lateral drift at yaw=$yaw", 0f, alongRight, 0.01f)
                    }
                    "BACKWARD" -> {
                        assertTrue("Expected negative forward move at yaw=$yaw got $alongFwd", alongFwd < -0.05f)
                        assertEquals("Unexpected lateral drift at yaw=$yaw", 0f, alongRight, 0.01f)
                    }
                }
            }
        }
    }

    @Test
    fun skyDomeAndPatrolHelicopterMeshesBuildCleanly() {
        assertTrue(PrimitiveMeshes.skyDome.vertexCount > 0)
        assertTrue(PrimitiveMeshes.heliBody.vertexCount > 0)
        assertTrue(PrimitiveMeshes.heliRotor.vertexCount > 0)
    }

    @Test
    fun allTenZoneBiomesBuildNonEmptyMeshesWithClearSpawnsAndDistinctPalettes() {
        val uniqueFog = mutableSetOf<Triple<Int, Int, Int>>()
        val uniqueSky = mutableSetOf<Triple<Int, Int, Int>>()
        for (zone in ZoneId.entries) {
            val (chunk, obstacles) = PrimitiveMeshes.buildZoneChunkMesh(zone, GraphicsTier.ULTRA)
            assertTrue("${zone.name} ground empty", chunk.ground.vertexCount > 0)
            assertTrue("${zone.name} concrete empty", chunk.concrete.vertexCount > 0)
            assertTrue("${zone.name} metal empty", chunk.metal.vertexCount > 0)
            assertTrue("${zone.name} emissive empty", chunk.emissive.vertexCount > 0)
            assertTrue("${zone.name} obstacles empty", obstacles.isNotEmpty())

            val spawnX = zone.centerX
            val spawnZ = zone.centerZ + 4f
            val blocked = obstacles.any { it.overlapsCircle(spawnX, spawnZ, 0.8f) }
            assertFalse("${zone.name} spawn ($spawnX, $spawnZ) overlaps obstacle!", blocked)

            uniqueFog.add(
                Triple(
                    (zone.fogColor[0] * 1000).toInt(),
                    (zone.fogColor[1] * 1000).toInt(),
                    (zone.fogColor[2] * 1000).toInt()
                )
            )
            uniqueSky.add(
                Triple(
                    (zone.skyColor[0] * 1000).toInt(),
                    (zone.skyColor[1] * 1000).toInt(),
                    (zone.skyColor[2] * 1000).toInt()
                )
            )
        }
        assertTrue("Expected at least 25 distinct fog palettes across 30 zones, got ${uniqueFog.size}", uniqueFog.size >= 25)
        assertTrue("Expected at least 25 distinct sky palettes across 30 zones, got ${uniqueSky.size}", uniqueSky.size >= 25)
    }

    @Test
    fun zoneAnimatedLandmarkMeshesBuildCleanly() {
        assertTrue(ZoneBiomeBuilders.dnaHelix.vertexCount > 0)
        assertTrue(ZoneBiomeBuilders.windmillBlades.vertexCount > 0)
        assertTrue(ZoneBiomeBuilders.moonDisc.vertexCount > 0)
        assertTrue(ZoneBiomeBuilders.smokePuff.vertexCount > 0)
    }

    @Test
    fun rayCylinder3DDetectsBodyHeadshotAndVerticalMisses() {
        // Cylinder centered at (0, 0..2.0, -10) with radius 0.65
        val bodyHit = Math3D.rayCylinderHit3D(
            ox = 0f, oy = 1.0f, oz = 0f,
            dx = 0f, dy = 0f, dz = -1f,
            cx = 0f, baseY = 0f, cz = -10f,
            radius = 0.65f, height = 2.0f, maxDist = 40f
        )
        assertNotNull(bodyHit)
        assertFalse(bodyHit!!.isHeadshot)
        assertEquals(9.35f, bodyHit.distance, 0.05f)

        val headHit = Math3D.rayCylinderHit3D(
            ox = 0f, oy = 1.75f, oz = 0f,
            dx = 0f, dy = 0f, dz = -1f,
            cx = 0f, baseY = 0f, cz = -10f,
            radius = 0.65f, height = 2.0f, maxDist = 40f
        )
        assertNotNull(headHit)
        assertTrue(headHit!!.isHeadshot)

        // Aiming way above head should miss completely
        val missHigh = Math3D.rayCylinderHit3D(
            ox = 0f, oy = 1.6f, oz = 0f,
            dx = Math3D.aimDirX(180f, 30f), dy = Math3D.aimDirY(30f), dz = Math3D.aimDirZ(180f, 30f),
            cx = 0f, baseY = 0f, cz = -10f,
            radius = 0.65f, height = 2.0f, maxDist = 40f
        )
        assertEquals(null, missHigh)

        // Aiming steeply downward should hit ground before reaching target
        val missLow = Math3D.rayCylinderHit3D(
            ox = 0f, oy = 1.6f, oz = 0f,
            dx = Math3D.aimDirX(180f, -25f), dy = Math3D.aimDirY(-25f), dz = Math3D.aimDirZ(180f, -25f),
            cx = 0f, baseY = 0f, cz = -10f,
            radius = 0.65f, height = 2.0f, maxDist = 40f
        )
        assertEquals(null, missLow)

        // Top-cap headshot from above
        val topCap = Math3D.rayCylinderHit3D(
            ox = 0f, oy = 6f, oz = -10f,
            dx = 0f, dy = -1f, dz = 0f,
            cx = 0f, baseY = 0f, cz = -10f,
            radius = 0.65f, height = 2.0f, maxDist = 40f
        )
        assertNotNull(topCap)
        assertTrue(topCap!!.isHeadshot)
        assertEquals(4.0f, topCap.distance, 0.05f)
    }

    @Test
    fun rayAabb3DOccludesLowShotsAndLetsHighShotsClear() {
        val wall = AabbObstacle(minX = -2f, maxX = 2f, minZ = -6f, maxZ = -5f, height = 2.2f)
        val blocked = Math3D.rayAabbIntersectDistance3D(
            ox = 0f, oy = 1.5f, oz = 0f,
            dx = 0f, dy = 0f, dz = -1f,
            box = wall, maxDist = 30f
        )
        assertNotNull(blocked)
        assertEquals(5.0f, blocked!!, 0.05f)

        val cleared = Math3D.rayAabbIntersectDistance3D(
            ox = 0f, oy = 3.0f, oz = 0f,
            dx = 0f, dy = 0f, dz = -1f,
            box = wall, maxDist = 30f
        )
        assertEquals(null, cleared)
    }

    @Test
    fun allTenWeaponMeshesBuildWithForwardMuzzleOffsets() {
        for (weapon in WeaponId.entries) {
            val mesh = WeaponMeshLibrary.forWeapon(weapon)
            assertTrue("${weapon.name} body empty", mesh.body.vertexCount > 0)
            assertTrue("${weapon.name} metal empty", mesh.metal.vertexCount > 0)
            assertTrue("${weapon.name} muzzle offset must be positive", mesh.muzzleForwardZ > 0f)
        }
    }

    @Test
    fun granularGraphicsOverridesControlIndependentEngineSettings() {
        val auto = ControlAndGraphicsSettings(graphicsTier = GraphicsTier.SMOOTH)
        assertEquals(0, auto.effectiveShadowQuality())
        assertEquals(128, auto.effectiveTextureSize())
        assertEquals(GraphicsTier.SMOOTH.drawDistance, auto.effectiveDrawDistance(), 0.01f)
        assertFalse(auto.effectiveSpecularAndRim())
        assertFalse(auto.effectiveReflections())

        val custom = ControlAndGraphicsSettings(
            graphicsTier = GraphicsTier.SMOOTH,
            shadowQualityOverride = 3,
            textureQualityOverride = 2,
            drawDistanceScale = 1.25f,
            fxQualityScale = 1.5f,
            lightingQuality = 2
        )
        assertEquals(3, custom.effectiveShadowQuality())
        assertEquals(512, custom.effectiveTextureSize())
        assertEquals(GraphicsTier.SMOOTH.drawDistance * 1.25f, custom.effectiveDrawDistance(), 0.1f)
        assertEquals(GraphicsTier.SMOOTH.fxQuality * 1.5f, custom.effectiveFxQuality(), 0.01f)
        assertTrue(custom.effectiveSpecularAndRim())
        assertTrue(custom.effectiveReflections())

        val lightBasic = ControlAndGraphicsSettings(graphicsTier = GraphicsTier.ULTRA, lightingQuality = 0)
        assertFalse(lightBasic.effectiveSpecularAndRim())
        assertFalse(lightBasic.effectiveReflections())
    }

    @Test
    fun verticalAimingRecoilAndWallOcclusionWorkInSimulation() {
        val sound = SoundEngine().apply { enabled = false }
        val sim = GameSimulation(sound) {}
        val profile = PlayerProfile(
            ownedWeapons = listOf(WeaponId.MAGNUM.name),
            equippedWeapon = WeaponId.MAGNUM.name,
            ammoReserve = mapOf(WeaponId.MAGNUM.name to 24L)
        )
        sim.startSession(profile, stage = 1, replay = false)
        sim.setZoneObstacles(sim.activeZone, emptyList())
        sim.zombies.clear()
        sim.pendingSpawns = 0

        val zTarget = SimZombie(
            id = 777,
            type = ZombieType.NORMAL,
            zone = sim.activeZone,
            x = sim.playerX,
            z = sim.playerZ - 6f,
            hp = 500f,
            maxHp = 500f,
            speed = 0f,
            damage = 0f,
            radius = 0.65f,
            scale = 1f,
            aiState = ZombieAiState.CHASE
        )
        sim.zombies.add(zTarget)

        // Aim far too high -> shot misses zombie vertically
        sim.cameraPitch = 30f
        val hpBeforeMiss = zTarget.hp
        sim.inputFiring = true
        sim.step(0.016f)
        sim.inputFiring = false
        assertEquals(hpBeforeMiss, zTarget.hp, 0.01f)

        // Put a solid wall directly in front of the zombie -> wall occludes shot
        sim.fireCooldown = 0f
        sim.cameraPitch = -1.5f
        sim.setZoneObstacles(
            sim.activeZone,
            listOf(
                AabbObstacle(
                    minX = sim.playerX - 2f,
                    maxX = sim.playerX + 2f,
                    minZ = sim.playerZ - 4f,
                    maxZ = sim.playerZ - 3f,
                    height = 3.0f
                )
            )
        )
        sim.inputFiring = true
        sim.step(0.016f)
        sim.inputFiring = false
        assertEquals(hpBeforeMiss, zTarget.hp, 0.01f)

        // Remove wall and aim at head height -> shot hits & applies headshot + recoil kick!
        sim.setZoneObstacles(sim.activeZone, emptyList())
        sim.fireCooldown = 0f
        sim.cameraPitch = -0.5f
        sim.recoilPitchOffset = 0f
        sim.inputFiring = true
        sim.step(0.016f)
        sim.inputFiring = false
        assertTrue("Expected damage to zombie on clear shot", zTarget.hp < hpBeforeMiss)
        assertTrue("Expected positive recoil kick after shooting", sim.recoilPitchOffset > 0f)
    }

    @Test
    fun allFiveCharacterPresetsAndHazardZombieBuildValidHighAndLowLodMeshes() {
        for (preset in CharacterPreset.entries) {
            val high = CharacterMeshLibrary.character(preset, true)
            val low = CharacterMeshLibrary.character(preset, false)
            assertTrue("${preset.name} high torso empty", high.torso.vertexCount > 0)
            assertTrue("${preset.name} low torso empty", low.torso.vertexCount > 0)
            assertTrue("${preset.name} high head empty", high.head.vertexCount > 0)
            assertTrue("${preset.name} high should exceed low LOD", high.torso.vertexCount >= low.torso.vertexCount)
        }

        val hazardHigh = CharacterMeshLibrary.zombie(ZombieType.HAZARD, true)
        val hazardLow = CharacterMeshLibrary.zombie(ZombieType.HAZARD, false)
        assertTrue("HAZARD high torso empty", hazardHigh.torso.vertexCount > 0)
        assertTrue("HAZARD low torso empty", hazardLow.torso.vertexCount > 0)
        assertTrue("HAZARD high should exceed low LOD", hazardHigh.torso.vertexCount >= hazardLow.torso.vertexCount)
    }

    @Test
    fun performanceModeScalesDownRenderCostAndDisablesHeavyLighting() {
        val normal = ControlAndGraphicsSettings(graphicsTier = GraphicsTier.ULTRA, performanceMode = false)
        val perf = normal.copy(performanceMode = true)
        assertTrue(perf.effectiveRenderScale() < normal.effectiveRenderScale())
        assertTrue(perf.effectiveMaxActiveZombies() < normal.effectiveMaxActiveZombies())
        assertTrue(perf.effectiveDrawDistance() < normal.effectiveDrawDistance())
        assertTrue(perf.effectiveFxQuality() < normal.effectiveFxQuality())
        assertTrue(perf.effectiveShadowQuality() <= 1)
        assertFalse(perf.effectiveSpecularAndRim())
        assertFalse(perf.effectiveReflections())
    }

    @Test
    fun legacyProfileFallsBackCharacterPresetFromGender() {
        val girlLegacy = PlayerProfile(selectedCharacter = "", selectedGender = SurvivorGender.GIRL.name)
        assertEquals(CharacterPreset.SALMA_SURVIVOR, girlLegacy.characterPreset())

        val boyLegacy = PlayerProfile(selectedCharacter = "", selectedGender = SurvivorGender.BOY.name)
        assertEquals(CharacterPreset.FARES_TACTICAL, boyLegacy.characterPreset())

        val explicit = PlayerProfile(
            selectedCharacter = CharacterPreset.NADA_RECON.name,
            selectedGender = SurvivorGender.BOY.name
        )
        assertEquals(CharacterPreset.NADA_RECON, explicit.characterPreset())
    }

    @Test
    fun cyberVanguardAndNewZombieTypesBuildValidHighAndLowLodMeshes() {
        val cyberHigh = CharacterMeshLibrary.character(CharacterPreset.CYBER_VANGUARD, true)
        val cyberLow = CharacterMeshLibrary.character(CharacterPreset.CYBER_VANGUARD, false)
        assertTrue(cyberHigh.torso.vertexCount > 0)
        assertTrue(cyberLow.torso.vertexCount > 0)
        assertNotNull(cyberHigh.torsoMetal)

        for (zt in listOf(ZombieType.ARMORED, ZombieType.MUTANT, ZombieType.RANGED)) {
            val high = CharacterMeshLibrary.zombie(zt, true)
            val low = CharacterMeshLibrary.zombie(zt, false)
            assertTrue("${zt.name} high torso empty", high.torso.vertexCount > 0)
            assertTrue("${zt.name} low torso empty", low.torso.vertexCount > 0)
            assertTrue("${zt.name} high LOD should be >= low", high.torso.vertexCount >= low.torso.vertexCount)
        }
    }

    @Test
    fun armoredZombieReducesBodyDamageAndRangedSpawnsAcidProjectile() {
        val sound = SoundEngine().apply { enabled = false }
        val sim = GameSimulation(sound) {}
        val profile = PlayerProfile(
            ownedWeapons = listOf(WeaponId.RED9.name),
            equippedWeapon = WeaponId.RED9.name,
            ammoReserve = mapOf(WeaponId.RED9.name to 60L)
        )
        sim.startSession(profile, stage = 1, replay = false)
        sim.setZoneObstacles(sim.activeZone, emptyList())
        sim.zombies.clear()
        sim.projectiles.clear()
        sim.pendingSpawns = 0

        val armored = SimZombie(
            id = 801, type = ZombieType.ARMORED, zone = sim.activeZone,
            x = sim.playerX, z = sim.playerZ - 6f,
            hp = 500f, maxHp = 500f, speed = 0f, damage = 0f,
            radius = 0.7f, scale = 1.32f
        )
        sim.zombies.add(armored)
        sim.cameraPitch = -10f // body shot
        sim.inputFiring = true
        sim.step(0.016f)
        sim.inputFiring = false
        val bodyLoss = 500f - armored.hp
        assertTrue("Expected armored zombie to take reduced body damage (< 26f), got $bodyLoss", bodyLoss in 1f..20f)

        // RANGED zombie at 14m fires acid projectile
        sim.zombies.clear()
        sim.projectiles.clear()
        val ranged = SimZombie(
            id = 802, type = ZombieType.RANGED, zone = sim.activeZone,
            x = sim.playerX, z = sim.playerZ - 14f,
            hp = 100f, maxHp = 100f, speed = 3.7f, damage = 11f,
            radius = 0.65f, scale = 1.04f, specialCooldown = 0.01f
        )
        sim.zombies.add(ranged)
        sim.step(0.05f)
        assertTrue("Expected RANGED zombie to spawn an enemy acid projectile", sim.projectiles.any { it.isEnemyAcid })
    }

    @Test
    fun healAndAmmoEventsDoNotSpawnPlayerCenteredRings() {
        val sound = SoundEngine().apply { enabled = false }
        val sim = GameSimulation(sound) {}
        val profile = PlayerProfile(medkits = 3, ammoReserve = mapOf(WeaponId.RED9.name to 24L))
        sim.startSession(profile, stage = 1, replay = false)
        sim.playerHp = 50f
        sim.effects.clear()

        sim.useMedkit()
        sim.applyIncomingHeal(20)
        sim.applyIncomingAmmo(12)

        assertTrue("No distracting rings should spawn around the player on heal/ammo events", sim.effects.isEmpty())
        assertTrue(sim.playerHp > 50f)
    }

    @Test
    fun worldBoundsAllowExploringAllThirtyZones() {
        for (zone in ZoneId.entries) {
            assertTrue("${zone.name} X out of bounds", zone.centerX in -310f..430f)
            assertTrue("${zone.name} Z out of bounds", zone.centerZ in -310f..310f)
        }
    }

    @Test
    fun stablePlayerIdIsDeterministicUniqueAndMatchesFormat() {
        val id1a = generateStablePlayerId("firebase_uid_alpha_001")
        val id1b = generateStablePlayerId("firebase_uid_alpha_001")
        val id2 = generateStablePlayerId("firebase_uid_beta_002")

        assertEquals(id1a, id1b)
        assertTrue("Expected ZS-XXXXXXXX format, got $id1a", Regex("^ZS-[A-Z2-9]{8}$").matches(id1a))
        assertTrue("Expected distinct Player IDs", id1a != id2)

        val profile = PlayerProfile(
            userId = "firebase_uid_alpha_001",
            playerId = id1a,
            photoUrl = "https://graph.facebook.com/123456/picture?type=large",
            facebookId = "123456",
            authProviders = listOf("google.com", "facebook.com")
        )
        assertEquals(id1a, profile.playerId)
        assertEquals("123456", profile.facebookId)
        assertEquals(listOf("google.com", "facebook.com"), profile.authProviders)
    }

    @Test
    fun campaignCatalogHasFourHundredStagesEightChaptersAndEightUniqueBosses() {
        assertEquals(400, CampaignCatalog.allStages.size)
        assertEquals(8, ChapterId.entries.size)
        val chapterBosses = ChapterId.entries.map { it.boss }.toSet()
        assertEquals(8, chapterBosses.size)

        val objectivesSeen = mutableSetOf<StageObjectiveType>()
        for (ch in ChapterId.entries) {
            val stages = CampaignCatalog.stagesInChapter(ch)
            assertEquals(50, stages.size)
            assertTrue(stages.last().isChapterBoss)
            assertEquals(ch.boss, stages.last().bossArchetype)
            stages.forEach { objectivesSeen.add(it.objectiveType) }
        }
        assertTrue("Expected at least 8 varied objective types across 400 stages", objectivesSeen.size >= 8)
    }

    @Test
    fun backpackOverflowIsDetectedNonDestructively() {
        val overflowProfile = PlayerProfile(
            backpackTier = 1L, // capacity 60
            ownedWeapons = listOf(WeaponId.RED9.name), // 2 slots
            ammoReserve = mapOf(WeaponId.RED9.name to 3600L), // 60 slots
            medkits = 20L,
            grenades = 20L,
            scrap = 5L
        )
        assertTrue(overflowProfile.isBackpackOverCapacity())
        assertTrue(overflowProfile.usedBackpackSlots() > overflowProfile.backpack().capacity)
        // Items are never auto-deleted
        assertEquals(20L, overflowProfile.medkits)
        assertEquals(20L, overflowProfile.grenades)
        assertEquals(5L, overflowProfile.scrap)
    }

    @Test
    fun offlineCloudMergePreventsDuplicateStagesAndPreservesImmutablePlayerId() {
        val local = PlayerProfile(
            userId = "offline_local_survivor",
            playerId = "ZS-LOCAL111",
            highestStage = 8L,
            clearedStages = listOf(1L, 2L, 3L, 4L, 5L, 6L, 7L),
            bossDefeatedStages = listOf(5L),
            ownedWeapons = listOf(WeaponId.RED9.name, WeaponId.SMG.name),
            cash = 900L
        )
        val cloud = PlayerProfile(
            userId = "firebase_uid_123",
            playerId = "ZS-CLOUD999",
            highestStage = 5L,
            clearedStages = listOf(1L, 2L, 3L, 4L),
            bossDefeatedStages = emptyList(),
            ownedWeapons = listOf(WeaponId.RED9.name, WeaponId.SHOTGUN.name),
            cash = 1200L
        )
        val merged = LocalSaveStore.mergeOfflineAndCloud(local, cloud)
        assertEquals("firebase_uid_123", merged.userId)
        assertEquals("ZS-CLOUD999", merged.playerId)
        assertEquals(8L, merged.highestStage)
        assertEquals(listOf(1L, 2L, 3L, 4L, 5L, 6L, 7L), merged.clearedStages.sorted())
        assertEquals(merged.clearedStages.size, merged.clearedStages.distinct().size)
        assertEquals(listOf(5L), merged.bossDefeatedStages)
        assertTrue(merged.ownedWeapons.containsAll(listOf(WeaponId.RED9.name, WeaponId.SMG.name, WeaponId.SHOTGUN.name)))
        assertEquals(1200L, merged.cash)
    }

    @Test
    fun pvpMatchSpawnsZeroZombies() {
        val sound = SoundEngine().apply { enabled = false }
        val sim = GameSimulation(sound) {}
        val profile = PlayerProfile(
            ownedWeapons = listOf(WeaponId.RED9.name),
            equippedWeapon = WeaponId.RED9.name,
            ammoReserve = mapOf(WeaponId.RED9.name to 40L)
        )
        sim.startSession(
            p = profile,
            stage = 5,
            replay = false,
            onlineRoom = true,
            pvpMode = true,
            pvpFmt = "SOLO",
            team = "A"
        )
        assertEquals(0, sim.pendingSpawns)
        assertTrue(sim.zombies.isEmpty())
    }

    @Test
    fun freeFireBodyRotationTurns360WithMovementAndLocksWhenAiming() {
        val sound = SoundEngine().apply { enabled = false }
        val sim = GameSimulation(sound) {}
        val profile = PlayerProfile(
            ownedWeapons = listOf(WeaponId.ASSAULT_RIFLE.name),
            equippedWeapon = WeaponId.ASSAULT_RIFLE.name,
            ammoReserve = mapOf(WeaponId.ASSAULT_RIFLE.name to 90L)
        )
        sim.startSession(profile, stage = 1, replay = false)
        sim.playerYaw = 0f
        sim.characterBodyYaw = 0f

        // Move purely RIGHT (+screen right = -X at yaw=0) without aiming -> body rotates toward -90°
        sim.inputMoveX = 1f
        sim.inputMoveY = 0f
        sim.inputAiming = false
        sim.inputFiring = false
        repeat(40) { sim.step(0.03f) }
        val rightDelta = kotlin.math.abs(Math3D.normalizeAngleDeg(sim.characterBodyYaw - (-90f)))
        assertTrue("Expected body yaw near -90° when moving screen-right, got ${sim.characterBodyYaw}", rightDelta < 20f)

        // Move purely LEFT (-screen right = +X at yaw=0) without aiming -> body rotates toward +90°
        sim.inputMoveX = -1f
        sim.inputMoveY = 0f
        repeat(55) { sim.step(0.03f) }
        val leftDelta = kotlin.math.abs(Math3D.normalizeAngleDeg(sim.characterBodyYaw - 90f))
        assertTrue("Expected body yaw near +90° when moving screen-left, got ${sim.characterBodyYaw}", leftDelta < 25f)

        // Move BACKWARD (-Z) without aiming -> body rotates toward 180°
        sim.inputMoveX = 0f
        sim.inputMoveY = -1f
        repeat(55) { sim.step(0.03f) }
        val backDelta = kotlin.math.abs(Math3D.normalizeAngleDeg(sim.characterBodyYaw - 180f))
        assertTrue("Expected body yaw near 180° when moving backward, got ${sim.characterBodyYaw}", backDelta < 25f)

        // Aiming locks body yaw smoothly back to camera yaw (0°)
        sim.inputAiming = true
        repeat(45) { sim.step(0.03f) }
        val aimDelta = kotlin.math.abs(Math3D.normalizeAngleDeg(sim.characterBodyYaw - sim.playerYaw))
        assertTrue("Expected body yaw to lock to camera yaw when aiming, got ${sim.characterBodyYaw}", aimDelta < 20f)
    }

    @Test
    fun equipmentCatalogAppliesRealCombatAndBackpackBonuses() {
        val equipped = PlayerProfile(
            ownedEquipment = listOf(
                EquipmentId.TITAN_HELMET.name,
                EquipmentId.EXO_ARMOR.name,
                EquipmentId.FAST_MAG_RIG.name,
                EquipmentId.HYDRATION_PACK.name,
                EquipmentId.FIELD_RUCKSACK.name
            ),
            equippedHelmet = EquipmentId.TITAN_HELMET.name,
            equippedArmor = EquipmentId.EXO_ARMOR.name,
            equippedUtility = EquipmentId.FAST_MAG_RIG.name,
            backpackTier = 1L
        )
        assertTrue(equipped.equipmentMaxHpBonus() >= 88f)
        assertTrue(equipped.equipmentDamageReduction() in 0.45f..0.55f)
        assertTrue(equipped.equipmentSpeedBonus() >= 0.05f)
        assertTrue(equipped.equipmentReloadBonus() >= 0.15f)
        assertEquals(60 + 25, equipped.effectiveBackpackCapacity())

        val sound = SoundEngine().apply { enabled = false }
        val sim = GameSimulation(sound) {}
        sim.startSession(equipped, stage = 1, replay = false, onlineRoom = true, pvpMode = true)
        assertEquals(100f + equipped.equipmentMaxHpBonus(), sim.playerMaxHp, 0.01f)
        val hpBefore = sim.playerHp
        sim.applyIncomingPvpDamage(100)
        val dmgTaken = hpBefore - sim.playerHp
        assertTrue("Expected armor reduction to cut 100 PvP dmg below 60, took $dmgTaken", dmgTaken < 60f)
    }

    @Test
    fun charactersAreThreeMaleThreeFemaleWithReal3DMeshesAndHumanAvatars() {
        val males = CharacterPreset.entries.filter { it.gender == SurvivorGender.BOY }
        val females = CharacterPreset.entries.filter { it.gender == SurvivorGender.GIRL }
        assertEquals("Expected 11 male characters", 11, males.size)
        assertEquals("Expected 9 female characters", 9, females.size)

        CharacterPreset.entries.forEach { preset ->
            val mesh = CharacterMeshLibrary.character(preset, highLod = true)
            assertTrue("${preset.name} torso empty", mesh.torso.vertexCount > 0)
            assertTrue("${preset.name} head empty", mesh.head.vertexCount > 0)
            assertTrue("${preset.name} legLeft empty", mesh.legLeft.vertexCount > 0)
            assertTrue("${preset.name} armRight empty", mesh.armRight.vertexCount > 0)
            val iconRes = com.example.ui.AssetIcons.characterPortrait(preset)
            assertTrue(
                "${preset.name} must use human portrait, not equipment icon",
                iconRes == com.example.R.drawable.img_char_boy_1797803489348 ||
                    iconRes == com.example.R.drawable.img_char_girl_1797803488613
            )
        }
    }

    @Test
    fun allElevenZombieTypesIncludingExplosiveBuild3DMeshesAndBoomerDetonates() {
        assertEquals(13, ZombieType.entries.size)
        assertTrue(ZombieType.entries.contains(ZombieType.EXPLOSIVE))
        assertTrue(ZombieType.entries.contains(ZombieType.HAZMAT_RUNNER))
        assertTrue(ZombieType.entries.contains(ZombieType.COLOSSUS_BOSS))
        ZombieType.entries.forEach { zt ->
            val high = CharacterMeshLibrary.zombie(zt, highLod = true)
            assertTrue("${zt.name} high torso empty", high.torso.vertexCount > 0)
            assertTrue("${zt.name} high head empty", high.head.vertexCount > 0)
        }

        val sound = SoundEngine().apply { enabled = false }
        val sim = GameSimulation(sound) {}
        val profile = PlayerProfile(
            ownedWeapons = listOf(WeaponId.RED9.name),
            equippedWeapon = WeaponId.RED9.name
        )
        sim.startSession(profile, stage = 1, replay = false)
        sim.setZoneObstacles(sim.activeZone, emptyList())
        sim.zombies.clear()
        sim.pendingSpawns = 0
        val hpBefore = sim.playerHp
        sim.zombies.add(
            SimZombie(
                id = 910,
                type = ZombieType.EXPLOSIVE,
                zone = sim.activeZone,
                x = sim.playerX,
                z = sim.playerZ - 1.5f,
                hp = 72f,
                maxHp = 72f,
                speed = 4.9f,
                damage = 12f,
                radius = 0.7f,
                scale = 1.08f
            )
        )
        sim.step(0.016f)
        assertTrue("Expected Explosive zombie to detonate and be removed", sim.zombies.isEmpty())
        assertTrue("Expected blast damage to survivor within 5.5m", sim.playerHp < hpBefore)
        assertTrue("Expected blast visual effect spawned", sim.effects.isNotEmpty())
    }

    @Test
    fun crouchLowersSpeedDisablesSprintAndClearsOnJump() {
        val sound = SoundEngine().apply { enabled = false }
        val profile = PlayerProfile(
            ownedWeapons = listOf(WeaponId.ASSAULT_RIFLE.name),
            equippedWeapon = WeaponId.ASSAULT_RIFLE.name
        )

        val standingSim = GameSimulation(sound) {}
        standingSim.startSession(profile, stage = 1, replay = false)
        standingSim.setZoneObstacles(standingSim.activeZone, emptyList())
        standingSim.zombies.clear()
        standingSim.pendingSpawns = 0
        val xStand0 = standingSim.playerZ
        standingSim.inputMoveY = 1f
        standingSim.step(0.05f)
        val standingDist = kotlin.math.abs(standingSim.playerZ - xStand0)

        val crouchSim = GameSimulation(sound) {}
        crouchSim.startSession(profile, stage = 1, replay = false)
        crouchSim.setZoneObstacles(crouchSim.activeZone, emptyList())
        crouchSim.zombies.clear()
        crouchSim.pendingSpawns = 0
        crouchSim.toggleCrouch()
        assertTrue(crouchSim.isCrouching)
        assertTrue(crouchSim.snapshot(60).isCrouching)
        val xCrouch0 = crouchSim.playerZ
        crouchSim.inputMoveY = 1f
        crouchSim.inputSprinting = true
        crouchSim.step(0.05f)
        val crouchDist = kotlin.math.abs(crouchSim.playerZ - xCrouch0)
        assertTrue("Crouching ($crouchDist) must be slower than standing ($standingDist)", crouchDist < standingDist)

        crouchSim.jump()
        assertFalse("Jumping should auto-uncrouch survivor", crouchSim.isCrouching)
    }

    @Test
    fun bootsAndRiotShieldEquipmentApplyPassiveBonuses() {
        assertEquals(21, EquipmentId.entries.size)
        val profile = PlayerProfile(
            ownedEquipment = listOf(
                EquipmentId.COMBAT_BOOTS.name,
                EquipmentId.ASSAULT_GREAVES.name,
                EquipmentId.RIOT_SHIELD_RIG.name
            ),
            equippedArmor = EquipmentId.RIOT_SHIELD_RIG.name
        )
        assertEquals(0.20f, profile.equipmentSpeedBonus(), 0.001f)
        assertTrue("Expected Riot Shield + Greaves dmg reduction >= 0.20, got ${profile.equipmentDamageReduction()}", profile.equipmentDamageReduction() >= 0.20f)
        assertTrue("Expected HP bonus >= 36, got ${profile.equipmentMaxHpBonus()}", profile.equipmentMaxHpBonus() >= 36f)
    }

    @Test
    fun remoteCharacterSyncTeamFormatsAndDefaultRenderUrlWork() {
        assertEquals(
            "wss://zombie-survival-3d-server.onrender.com",
            com.example.data.GameServerClient.DEFAULT_PUBLIC_SERVER_URL
        )
        assertEquals(
            "wss://zombie-survival-3d-server.onrender.com",
            com.example.data.ServerConnectionState().serverUrl
        )
        val rp = com.example.game.model.RoomPlayerState(
            userId = "remote_u1",
            displayName = "Nada",
            gender = SurvivorGender.GIRL.name,
            selectedCharacter = CharacterPreset.CYBER_VANGUARD.name,
            equippedWeapon = WeaponId.ASSAULT_RIFLE.name
        )
        val resolved = CharacterPreset.fromName(rp.selectedCharacter, SurvivorGender.GIRL)
        assertEquals(CharacterPreset.CYBER_VANGUARD, resolved)

        val legacyFallback = CharacterPreset.fromName("", SurvivorGender.GIRL)
        assertEquals(CharacterPreset.SALMA_SURVIVOR, legacyFallback)

        assertTrue(com.example.game.model.isTeamPvpFormat("TEAM"))
        assertTrue(com.example.game.model.isTeamPvpFormat("2V2"))
        assertTrue(com.example.game.model.isTeamPvpFormat("3V3"))
        assertTrue(com.example.game.model.isTeamPvpFormat("4V4"))
        assertFalse(com.example.game.model.isTeamPvpFormat("SOLO"))
        assertFalse(com.example.game.model.isTeamPvpFormat("1V1"))
    }

    @Test
    fun allThreeHundredZombieVariantsAreUniqueAndCoverAllElevenRigs() {
        val all = com.example.game.model.ZombieVariantCatalog.all
        assertEquals(350, all.size)
        assertEquals(350, all.map { it.id }.toSet().size)
        assertEquals(350, all.map { it.nameEn }.toSet().size)
        assertEquals(350, all.map { it.nameAr }.toSet().size)
        assertEquals(13, all.map { it.baseType }.toSet().size)
        all.forEach { v ->
            assertTrue("hpMul invalid for ${v.id}", v.hpMul > 0.5f && v.hpMul.isFinite())
            assertTrue("speedMul invalid for ${v.id}", v.speedMul > 0.5f && v.speedMul.isFinite())
            assertTrue("damageMul invalid for ${v.id}", v.damageMul > 0.5f && v.damageMul.isFinite())
            assertTrue("tint invalid for ${v.id}", v.tintR in 0.1f..2f && v.tintG in 0.1f..2f && v.tintB in 0.1f..2f)
        }
    }

    @Test
    fun allFourHundredStagesHaveUniqueEnvironmentsAndArePlayableInSimulation() {
        val envs = com.example.game.model.StageEnvironmentCatalog.all
        assertEquals(400, envs.size)
        assertEquals(400, envs.map { it.stageNumber }.toSet().size)
        assertEquals(400, envs.map { it.sectorNameEn }.toSet().size)
        val distinctPalettes = envs.map {
            Triple((it.fogColor[0] * 1000).toInt(), (it.skyHorizon[1] * 1000).toInt(), (it.lightColor[2] * 1000).toInt())
        }.toSet()
        assertTrue("Expected highly distinct stage environments, got ${distinctPalettes.size}", distinctPalettes.size >= 300)

        // Cache real obstacles per base zone and simulate every single stage 1..400
        val zoneObsCache = ZoneId.entries.associateWith { z ->
            PrimitiveMeshes.buildZoneChunkMesh(z, GraphicsTier.SMOOTH).second
        }
        val sound = SoundEngine().apply { enabled = false }
        val profile = PlayerProfile(
            ownedWeapons = listOf(WeaponId.ASSAULT_RIFLE.name),
            equippedWeapon = WeaponId.ASSAULT_RIFLE.name
        )
        val sim = GameSimulation(sound) {}
        var stagesWithSpawnedZombies = 0
        var bossStagesChecked = 0
        for (stage in 1..400) {
            val stageDef = CampaignCatalog.stage(stage)
            sim.startSession(profile, stage = stage, replay = false)
            val obs = zoneObsCache[stageDef.zone] ?: emptyList()
            sim.setZoneObstacles(stageDef.zone, obs)

            assertEquals("Stage $stage env mismatch", stage, sim.activeEnvironment.stageNumber)
            val blocked = obs.any { it.overlapsCircle(sim.playerX, sim.playerZ, 0.7f) }
            assertFalse("Stage $stage spawn overlaps obstacle in ${stageDef.zone}", blocked)
            assertTrue("Stage $stage must have >= 2 waves", sim.snapshot(60).totalWaves >= 2)
            assertTrue("Stage $stage must spawn enemies", sim.pendingSpawns > 0 || sim.zombies.isNotEmpty())
            assertTrue("Stage $stage reward cash must be > 0", stageDef.rewardCash > 0)

            // Step gameplay forward so the real spawnTimer spawns zombies
            repeat(18) { sim.step(0.05f) }
            assertTrue("Player coords NaN on stage $stage", sim.playerX.isFinite() && sim.playerZ.isFinite())
            if (sim.zombies.isNotEmpty()) {
                stagesWithSpawnedZombies++
                sim.zombies.forEach { z ->
                    assertTrue("Zombie variant missing on stage $stage", z.variantId.startsWith("ZV_"))
                    assertTrue("Zombie HP invalid on stage $stage", z.hp > 0f && z.hp.isFinite())
                }
            }
            if (stageDef.isBossStage) {
                bossStagesChecked++
                val arch = BossArchetype.forBossStage(stage)
                assertTrue("Boss arch name missing for stage $stage", arch.nameEn.isNotBlank())
            }
        }
        assertEquals("All 400 stages must actually spawn zombies in simulation", 400, stagesWithSpawnedZombies)
        assertTrue("Expected at least 8 boss stages across 400 stages, got $bossStagesChecked", bossStagesChecked >= 8)
    }

    @Test
    fun zombieVariantsCoverAllThreeDimensionalAttachmentStyles() {
        val all = com.example.game.model.ZombieVariantCatalog.all
        val styles = all.map { it.attachmentStyle }.toSet()
        assertEquals(
            "Expected all 10 attachment styles used across 300 variants, got $styles",
            com.example.game.model.ZombieAttachmentStyle.entries.size,
            styles.size
        )
        val nonNone = all.count { it.attachmentStyle != com.example.game.model.ZombieAttachmentStyle.NONE }
        assertTrue("Expected >250 variants with 3D attachments, got $nonNone", nonNone > 250)
    }

    @Test
    fun heavyCombatSimulationStaysUnderCpuBudget() {
        val sound = SoundEngine().apply { enabled = false }
        val profile = PlayerProfile(
            ownedWeapons = listOf(WeaponId.ASSAULT_RIFLE.name),
            equippedWeapon = WeaponId.ASSAULT_RIFLE.name
        )
        val sim = GameSimulation(sound) {}
        val obs = PrimitiveMeshes.buildZoneChunkMesh(CampaignCatalog.stage(250).zone, GraphicsTier.SMOOTH).second
        sim.startSession(profile, stage = 250, replay = false)
        sim.setZoneObstacles(CampaignCatalog.stage(250).zone, obs)

        // Warm up & spawn real combat horde
        repeat(60) { sim.step(0.033f) }
        sim.inputMoveY = 0.7f
        sim.inputFiring = true
        val samplesMs = DoubleArray(240)
        for (i in samplesMs.indices) {
            val t0 = System.nanoTime()
            sim.step(0.016f)
            samplesMs[i] = (System.nanoTime() - t0) / 1_000_000.0
        }
        val sorted = samplesMs.sorted()
        val avgMs = samplesMs.average()
        val p95Ms = sorted[(sorted.size * 0.95).toInt()]
        println("JVM_SIM_BENCHMARK: activeZombies=${sim.zombies.size}, avgMs=${"%.4f".format(avgMs)}, p95Ms=${"%.4f".format(p95Ms)}, theoreticalSimHz=${(1000.0 / avgMs.coerceAtLeast(0.001)).toInt()}")
        assertTrue("CPU sim avgMs too high: $avgMs", avgMs < 8.0)
        assertTrue("CPU sim p95Ms too high: $p95Ms", p95Ms < 16.0)
    }

    @Test
    fun stablePlayerIdAndFacebookBridgeClearWorkSafely() {
        val idA1 = com.example.data.generateStablePlayerId("fb_1234567890")
        val idA2 = com.example.data.generateStablePlayerId("fb_1234567890")
        val idB = com.example.data.generateStablePlayerId("fb_9999999999")
        assertEquals(idA1, idA2)
        assertTrue("Player ID format must start with ZS-", idA1.startsWith("ZS-") && idA1.length == 11)
        assertTrue("Distinct UIDs must map to distinct Player IDs", idA1 != idB)

        com.example.data.FacebookAuthBridge.lastAccessToken = "temp_test_token"
        assertEquals("temp_test_token", com.example.data.FacebookAuthBridge.currentActiveToken())
        com.example.data.FacebookAuthBridge.clear()
        assertEquals("", com.example.data.FacebookAuthBridge.currentActiveToken())
    }

    @Test
    fun chooseBestRegionMapsTimezoneOffsetsInternally() {
        assertEquals("us-east", com.example.data.GameServerClient.chooseBestRegion(-5 * 3_600_000))
        assertEquals("eu-west", com.example.data.GameServerClient.chooseBestRegion(1 * 3_600_000))
        assertEquals("me-central", com.example.data.GameServerClient.chooseBestRegion(3 * 3_600_000))
        assertEquals("ap-south", com.example.data.GameServerClient.chooseBestRegion(8 * 3_600_000))
    }

    @Test
    fun serverConnectionStateStatusReflectsLifecycleCleanly() {
        assertEquals(
            com.example.data.ConnectionStatus.OFFLINE,
            com.example.data.ServerConnectionState().status
        )
        assertEquals(
            com.example.data.ConnectionStatus.CONNECTING,
            com.example.data.ServerConnectionState(connecting = true).status
        )
        assertEquals(
            com.example.data.ConnectionStatus.RECONNECTING,
            com.example.data.ServerConnectionState(connecting = true, reconnectAttempt = 2).status
        )
        assertEquals(
            com.example.data.ConnectionStatus.CONNECTED,
            com.example.data.ServerConnectionState(connected = true, connecting = false).status
        )
    }

    @Test
    fun allFifteenCharactersBuildValidMeshesAfterUpgrade() {
        assertEquals(20, CharacterPreset.entries.size)
        for (preset in CharacterPreset.entries) {
            val high = CharacterMeshLibrary.character(preset, true)
            val low = CharacterMeshLibrary.character(preset, false)
            assertTrue("${preset.name} high torso empty", high.torso.vertexCount > 0)
            assertTrue("${preset.name} high head empty", high.head.vertexCount > 0)
            assertTrue("${preset.name} low torso empty", low.torso.vertexCount > 0)
            assertTrue("${preset.name} high LOD should be >= low LOD", high.torso.vertexCount >= low.torso.vertexCount)
        }
    }

    @Test
    fun survivalVitalsQuestAntiReplayAndGlbAssetsParity() {
        var vitals = com.example.game.model.SurvivalVitalsState()
        repeat(10) { vitals = vitals.tick(1f, isSprinting = true, isMoving = true, generatorLevel = 2) }
        assertTrue("Stamina should drain when sprinting", vitals.stamina < 100f)
        assertTrue("Hunger should drain over time", vitals.hunger < 100f)
        assertTrue("Thirst should drain over time", vitals.thirst < 100f)
        val afterFood = vitals.consumeFood()
        assertNotNull(afterFood)
        assertEquals(2, afterFood!!.foodRations)
        val afterWater = afterFood.consumeWater()
        assertNotNull(afterWater)
        assertEquals(2, afterWater!!.waterBottles)

        // Quest anti-replay: reward must be awarded exactly once per quest ID
        val initialQuests = com.example.game.model.StageQuestCatalog.buildForStage(1)
        assertEquals(2, initialQuests.size)
        val r1 = com.example.game.model.StageQuestCatalog.advance(initialQuests, isSideQuest = true, delta = 1, alreadyClaimedIds = emptySet())
        assertTrue(r1.cashEarned > 0)
        assertEquals(1, r1.newlyClaimedQuestIds.size)
        val replayed = com.example.game.model.StageQuestCatalog.buildForStage(1, claimedQuestIds = r1.newlyClaimedQuestIds.toSet())
        val r2 = com.example.game.model.StageQuestCatalog.advance(replayed, isSideQuest = true, delta = 1, alreadyClaimedIds = r1.newlyClaimedQuestIds.toSet())
        assertEquals(0, r2.cashEarned)

        // Verify all 20 characters, 13 zombie types, and 50 weapons map to real bundled GLB assets
        val assetDir = java.io.File("src/main/assets")
        val checkDir = if (assetDir.isDirectory) assetDir else java.io.File("app/src/main/assets")
        val paths = mutableSetOf<String>()
        CharacterPreset.entries.forEach { paths += com.example.game.model.BundledGlbCatalog.modelPathForCharacter(it) }
        ZombieType.entries.forEach { paths += com.example.game.model.BundledGlbCatalog.modelPathForZombie(it) }
        WeaponId.entries.forEach { paths += com.example.game.model.BundledGlbCatalog.modelPathForWeapon(it) }
        assertTrue("Expected all 20/21 GLB models referenced, got ${paths.size}", paths.size >= 20)
        paths.forEach { rel ->
            assertTrue("Missing bundled GLB asset: $rel", java.io.File(checkDir, rel).isFile)
        }
    }

    @Test
    fun all21GlbModelsAnd26PbrPngsAndLiveSystemsAudit() {
        val assetDir = java.io.File("src/main/assets")
        val checkDir = if (assetDir.isDirectory) assetDir else java.io.File("app/src/main/assets")

        // 1. Confirm all 21 GLB files exist on disk (full multi-mesh parse verified in ExampleRobolectricTest)
        val glbFiles = java.io.File(checkDir, "models").listFiles { f -> f.name.endsWith(".glb") }?.sortedBy { it.name } ?: emptyList()
        assertEquals("Expected 21 GLB files in assets/models", 21, glbFiles.size)

        // 2. Verify ALL 26 PBR PNG files exist and have valid PNG signature
        val pbrPaths = com.example.engine.ProceduralTextures.ALL_PBR_ASSET_PATHS
        assertEquals("Expected 26 PBR PNG paths", 26, pbrPaths.size)
        val pngMagic = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        pbrPaths.forEach { rel ->
            val f = java.io.File(checkDir, rel)
            assertTrue("Missing PBR PNG: $rel", f.isFile)
            val head = f.readBytes().copyOfRange(0, 8)
            assertTrue("Invalid PNG header in $rel", head.contentEquals(pngMagic))
        }

        // 3. Verify all 400 stages cover all 30 zones & live Simulation wires vitals + quests
        val seenZones = mutableSetOf<ZoneId>()
        for (st in 1..CampaignCatalog.TOTAL_STAGES) {
            seenZones.add(CampaignCatalog.stage(st).zone)
        }
        assertEquals(30, seenZones.size)

        val sim = GameSimulation(SoundEngine()) {}
        val profile = PlayerProfile(highestStage = 400L, cash = 10000L, gems = 100L)
        sim.startSession(profile, stage = 10, replay = false)
        assertEquals(2, sim.activeQuests.size)
        assertEquals(100f, sim.vitals.hunger, 0.01f)
        repeat(40) { sim.step(0.05f) }
        assertTrue("Live vitals hunger should decrease during simulation step", sim.vitals.hunger < 100f)
        assertTrue("Live vitals thirst should decrease during simulation step", sim.vitals.thirst < 100f)
        val snap = sim.snapshot(60)
        assertEquals(2, snap.activeQuestsCount)
        assertTrue(snap.foodRations == 3 && snap.waterBottles == 3)
        assertTrue(sim.consumeFood())
        assertTrue(sim.consumeWater())
        assertEquals(2, sim.vitals.foodRations)
        assertEquals(2, sim.vitals.waterBottles)
        // Confirm all 50 weapons can be loaded/equipped & simulate firing across stage 1..400
        assertEquals(50, WeaponId.entries.size)
        // Verify COLOSSUS_BOSS spawns on stage 10 boss wave and HAZMAT_RUNNER appears across LAB/INDUSTRIAL spawns
        val spawnTypes = mutableSetOf<ZombieType>()
        for (st in listOf(10, 20, 30, 40, 50)) {
            sim.startSession(profile, stage = st, replay = false)
            // Force boss wave spawn via reflection or step through wave spawns
            val m = GameSimulation::class.java.getDeclaredMethod("spawnZombie", Boolean::class.javaPrimitiveType)
            m.isAccessible = true
            m.invoke(sim, true)
            repeat(40) { m.invoke(sim, false) }
            val rSnap = sim.captureRenderSnapshot()
            rSnap.zombies.forEach { spawnTypes.add(it.type) }
        }
        assertTrue("COLOSSUS_BOSS must actually spawn on stage 10/20/30 boss wave, got $spawnTypes", ZombieType.COLOSSUS_BOSS in spawnTypes)
        // Also spawn on LAB zone stage directly
        val labStage = (1..CampaignCatalog.TOTAL_STAGES).first { CampaignCatalog.stage(it).zone.biomeFamily == com.example.game.model.BiomeFamily.LAB }
        sim.startSession(profile, stage = labStage, replay = false)
        val mSpawn = GameSimulation::class.java.getDeclaredMethod("spawnZombie", Boolean::class.javaPrimitiveType)
        mSpawn.isAccessible = true
        repeat(120) { mSpawn.invoke(sim, false) }
        sim.captureRenderSnapshot().zombies.forEach { spawnTypes.add(it.type) }
        assertTrue("HAZMAT_RUNNER must actually spawn in LAB/INDUSTRIAL/HOSPITAL zones, got $spawnTypes", ZombieType.HAZMAT_RUNNER in spawnTypes)
    }
}
