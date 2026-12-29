package com.example

import com.example.engine.CharacterRigAndWeaponAttachment
import com.example.engine.Math3D
import com.example.game.model.BackpackTier
import com.example.game.model.CharacterPreset
import com.example.game.model.WeaponId
import com.example.lastdawn.data.LastDawnSaveData
import com.example.lastdawn.data.LastDawnSaveStore
import com.example.lastdawn.engine.LastDawnSimulation
import com.example.lastdawn.engine.RuntimeZombie
import com.example.lastdawn.model.LastDawnWeaponBridge
import com.example.lastdawn.model.LastDawnWorldBounds
import com.example.lastdawn.model.LastDawnWorldCatalog
import com.example.lastdawn.model.LastDawnZombieType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

class TheLastDawnV28Test {

    @Test
    fun playerSelectedCharacterAndWeaponsPropagateWithoutCorruptingSave() {
        val sim = LastDawnSimulation(LastDawnSaveData(cash = 777, zombiesKilled = 12))
        sim.applyClassicPlayerPreferences(
            preset = CharacterPreset.SALMA_SURVIVOR,
            backpackTier = BackpackTier.MILITARY,
            primaryWeapon = WeaponId.AWM_ARCTIC,
            secondaryWeapon = WeaponId.DESERT_EAGLE,
            cameraSensitivity = 1.25f,
            buttonScale = 1.15f
        )
        assertEquals(CharacterPreset.SALMA_SURVIVOR, sim.activeCharacterPreset)
        assertEquals(BackpackTier.MILITARY, sim.activeBackpackTier)
        assertEquals(WeaponId.AWM_ARCTIC, sim.primaryClassicWeapon)
        assertEquals(WeaponId.DESERT_EAGLE, sim.secondaryClassicWeapon)
        assertEquals("w_awm", sim.state.equippedWeaponId)
        assertEquals("w_red9", sim.state.secondaryWeaponId)
        assertEquals(777, sim.state.cash)
        assertEquals(12, sim.state.zombiesKilled)
        assertEquals("the_last_dawn_save_v1", LastDawnSaveStore.PREFS_NAME)
    }

    @Test
    fun classicYawConversionMatchesBothForwardAndRightVectorsExactly() {
        for (simYaw in listOf(0f, 35f, 90f, 135f, 180f, 270f, 325f)) {
            val rad = Math.toRadians(simYaw.toDouble()).toFloat()
            val simFwdX = sin(rad)
            val simFwdZ = -cos(rad)
            val simRightX = cos(rad)
            val simRightZ = sin(rad)

            val classicYaw = LastDawnWeaponBridge.toClassicYawDeg(simYaw)
            assertEquals("fwdX at $simYaw", simFwdX, Math3D.forwardX(classicYaw), 1e-4f)
            assertEquals("fwdZ at $simYaw", simFwdZ, Math3D.forwardZ(classicYaw), 1e-4f)
            assertEquals("rightX at $simYaw", simRightX, Math3D.rightX(classicYaw), 1e-4f)
            assertEquals("rightZ at $simYaw", simRightZ, Math3D.rightZ(classicYaw), 1e-4f)
        }
    }

    @Test
    fun weaponRemainsLockedToRightHandSocketWithForwardMuzzleAcrossWeapons() {
        val weapons = listOf(WeaponId.RED9, WeaponId.MP5_K, WeaponId.AK_47, WeaponId.TACTICAL_SHOTGUN, WeaponId.AWM_ARCTIC, WeaponId.PLASMA_RIFLE, WeaponId.MINIGUN_X)
        val simYaw = 0f
        val classicYaw = LastDawnWeaponBridge.toClassicYawDeg(simYaw)
        for (w in weapons) {
            val pose = CharacterRigAndWeaponAttachment.computeAttachedWeaponPose(
                rootX = 0f, rootY = 0f, rootZ = 0f,
                bodyYawDeg = classicYaw, bodyRollDeg = 0f, aimPitchDeg = 6f,
                shoulderPivotX = 0.28f, shoulderPivotY = 1.40f, shoulderPivotZ = 0f,
                localArmLength = 0.54f, localHandForwardBias = 0.055f,
                weapon = w, isAiming = true, isSprinting = false, isCrouching = false,
                recoil = 0f, reloadProgress = 0f, walkPhase = 0f
            )
            assertTrue("Weapon $w grip drifted too far from palm: ${pose.distanceFromHandToGrip}", pose.distanceFromHandToGrip < 0.28f)
            assertTrue("Weapon $w muzzle should point ahead (-Z at simYaw=0)", pose.muzzleWorldZ < pose.weaponWorldZ)
            assertTrue("Weapon $w right arm should raise forward", pose.armRightPitchDeg < -60f)
        }
    }

    @Test
    fun rotateCameraMatchesClassicPitchSignAnd3DAimRayHitsCrosshairTarget() {
        val sim = LastDawnSimulation(LastDawnSaveData(worldX = LastDawnWorldBounds.ORIGIN_X, worldZ = LastDawnWorldBounds.ORIGIN_Z, yaw = 0f, ownedWeapons = setOf("w_ak47"), equippedWeaponId = "w_ak47"))
        sim.rotateCamera(dxPx = 40f, dyPx = -60f) // Drag RIGHT -> +simYaw, drag UP -> +pitchDeg
        assertTrue("Expected positive yaw after dragging right", sim.state.yaw > 0f)
        assertTrue("Expected positive pitch (look UP) after dragging up", sim.cameraPitchDeg > 0f)

        // Reset to straight ahead and verify 3D ray hits zombie directly on crosshair line
        sim.loadState(LastDawnSaveData(worldX = LastDawnWorldBounds.ORIGIN_X, worldZ = LastDawnWorldBounds.ORIGIN_Z, yaw = 0f, ownedWeapons = setOf("w_ak47"), equippedWeaponId = "w_ak47", inventory = mapOf("ammo" to 120)))
        sim.cameraPitchDeg = 0f
        sim.zombies.clear()
        val target = RuntimeZombie(999, LastDawnZombieType.WALKER, sim.state.worldX + 0.2f, sim.state.worldZ - 14f, 180f, 40, 40)
        sim.zombies.add(target)
        assertTrue(sim.tryFireWeapon())
        assertTrue("Crosshair ray should damage zombie dead ahead", target.hp < 40 || sim.zombies.none { it.id == 999 })
        assertTrue("Tracer should have been spawned", sim.tracers.isNotEmpty())
    }

    @Test
    fun denseCityEnvironmentAndRealWeaponIconsAndMultiTouchAreWired() {
        assertEquals("Keep exact 19 enterable quest buildings", 19, LastDawnWorldCatalog.buildings.size)
        assertTrue("Dense downtown city buildings", LastDawnWorldCatalog.citySceneryBuildings.size >= 14)
        assertTrue("Cycling traffic lights present", LastDawnWorldCatalog.cityTrafficLights.size >= 6)
        assertTrue("Parked city cars present", LastDawnWorldCatalog.cityParkedCars.size >= 8)
        assertTrue("City street props present", LastDawnWorldCatalog.cityStreetProps.size >= 20)

        val controlsSrc = File("src/main/java/com/example/lastdawn/ui/LastDawnControls.kt").let { if (it.exists()) it else File("app/src/main/java/com/example/lastdawn/ui/LastDawnControls.kt") }.readText()
        assertTrue("Controls must reuse real AssetIcons.weapon()", controlsSrc.contains("AssetIcons.weapon("))
        assertTrue("Fire button must support drag-to-aim", controlsSrc.contains("onDragLook"))

        val surfaceSrc = File("src/main/java/com/example/lastdawn/engine/LastDawnGameSurface.kt").let { if (it.exists()) it else File("app/src/main/java/com/example/lastdawn/engine/LastDawnGameSurface.kt") }.readText()
        assertTrue("Surface must track multi-touch pointer IDs", surfaceSrc.contains("ACTION_POINTER_DOWN") && surfaceSrc.contains("findPointerIndex"))

        val rendererSrc = File("src/main/java/com/example/lastdawn/engine/LastDawnGlRenderer.kt").let { if (it.exists()) it else File("app/src/main/java/com/example/lastdawn/engine/LastDawnGlRenderer.kt") }.readText()
        assertTrue("Renderer must use CharacterRigAndWeaponAttachment", rendererSrc.contains("CharacterRigAndWeaponAttachment.computeAttachedWeaponPose"))
        assertTrue("Renderer must use Math3D.computeCameraEye", rendererSrc.contains("Math3D.computeCameraEye"))
        assertTrue("Renderer must use WeaponMeshLibrary", rendererSrc.contains("WeaponMeshLibrary.forWeapon"))
        assertTrue("Renderer must use BundledGlbCatalog", rendererSrc.contains("BundledGlbCatalog.modelPathForCharacter"))
        assertTrue("Renderer must render downtown city", rendererSrc.contains("renderDowntownCity"))
    }
}
