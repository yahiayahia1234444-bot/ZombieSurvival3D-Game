package com.example

import com.example.lastdawn.data.LastDawnSaveData
import com.example.lastdawn.data.LastDawnSaveStore
import com.example.lastdawn.engine.LastDawnSimulation
import com.example.lastdawn.engine.RuntimeZombie
import com.example.lastdawn.model.LastDawnSurvivalCatalog
import com.example.lastdawn.model.LastDawnVehicleKind
import com.example.lastdawn.model.LastDawnZombieType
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
class TheLastDawnV27Test {

    @Test
    fun yellowEvacBusAndMolotovCatalogExist() {
        val bus = LastDawnSurvivalCatalog.initialVehicles().firstOrNull { it.kind == LastDawnVehicleKind.BUS }
        assertTrue("Expected yellow Evac School Bus in initial vehicles", bus != null)
        assertTrue(bus!!.bodyColorCheck())
        assertTrue(LastDawnSurvivalCatalog.itemMetas.containsKey("grenade"))
        assertTrue(LastDawnSurvivalCatalog.recipes.any { it.id == "rc_grenade" })
    }

    private fun com.example.lastdawn.model.LastDawnVehicleState.bodyColorCheck(): Boolean =
        kind.bodyR > 0.7f && kind.bodyG > 0.5f && kind.bodyB < 0.3f

    @Test
    fun throwGrenadeDealsAoEDamageAndSpawnsExplosion() {
        val sim = LastDawnSimulation()
        sim.zombies.clear()
        val rad = Math.toRadians(sim.state.yaw.toDouble()).toFloat()
        val tx = sim.state.worldX + kotlin.math.sin(rad) * 11f
        val tz = sim.state.worldZ - kotlin.math.cos(rad) * 11f
        val z = RuntimeZombie(777, LastDawnZombieType.WALKER, tx, tz, 0f, 80, 80)
        sim.zombies.add(z)
        val before = sim.state.inventory["grenade"] ?: 0
        assertTrue(sim.throwGrenade())
        assertEquals(before - 1, sim.state.inventory["grenade"])
        assertTrue("Expected active explosion FX after throwing Molotov", sim.explosions.isNotEmpty())
        assertTrue("Expected zombie killed by explosion AoE", sim.zombies.none { it.id == 777 })
    }

    @Test
    fun quickHealAimPauseSlotSwapAndCameraAnglesWork() {
        val sim = LastDawnSimulation(LastDawnSaveData(hp = 45f))
        assertTrue(sim.quickHeal())
        assertTrue(sim.state.hp > 45f)

        assertFalse(sim.isAiming)
        sim.toggleAim()
        assertTrue(sim.isAiming)

        val beforeSlot = sim.state.equippedWeaponId
        val afterSlot = sim.selectWeaponSlot(2)
        assertNotEquals(beforeSlot, afterSlot)

        assertEquals(1, sim.cycleCameraAngle())
        assertEquals(2, sim.cycleCameraAngle())
        assertEquals(0, sim.cycleCameraAngle())

        // Pause freezes simulation time progression cleanly
        val hourBefore = sim.state.timeOfDayHours
        sim.togglePause()
        assertTrue(sim.isPaused)
        repeat(10) { sim.step(0.05f) }
        assertEquals(hourBefore, sim.state.timeOfDayHours, 0.0001f)
        sim.togglePause()
        assertFalse(sim.isPaused)
    }

    @Test
    fun v27SaveCustomizationAndAudioFieldsRoundTrip() {
        val orig = LastDawnSaveData(
            secondaryWeaponId = "w_mp5",
            hudButtonScale = 1.22f,
            hudOpacity = 0.72f,
            hudJoystickScale = 1.15f,
            cameraAngleMode = 2,
            qualityPreset = "HIGH",
            musicVolume = 0.35f,
            sfxVolume = 0.90f,
            ambientVolume = 0.42f
        )
        val dec = LastDawnSaveStore.decode(LastDawnSaveStore.encode(orig))
        assertEquals("w_mp5", dec.secondaryWeaponId)
        assertEquals(1.22f, dec.hudButtonScale, 0.01f)
        assertEquals(0.72f, dec.hudOpacity, 0.01f)
        assertEquals(1.15f, dec.hudJoystickScale, 0.01f)
        assertEquals(2, dec.cameraAngleMode)
        assertEquals("HIGH", dec.qualityPreset)
        assertEquals(0.35f, dec.musicVolume, 0.01f)
        assertEquals(0.90f, dec.sfxVolume, 0.01f)
        assertEquals(0.42f, dec.ambientVolume, 0.01f)
    }

    @Test
    fun rendererHasSunsetSkyDomeToneMappingSoftDiscAndScreenForcesLtr() {
        val rendererSrc = listOf(
            File("src/main/java/com/example/lastdawn/engine/LastDawnGlRenderer.kt"),
            File("app/src/main/java/com/example/lastdawn/engine/LastDawnGlRenderer.kt")
        ).first { it.isFile }.readText()
        assertTrue(rendererSrc.contains("uNormalTex"))
        assertTrue(rendererSrc.contains("uSoftDisc"))
        assertTrue(rendererSrc.contains("uToneMap"))
        assertTrue(rendererSrc.contains("buildSunsetSkyDome"))
        assertTrue(rendererSrc.contains("renderWaterTower"))
        assertTrue(rendererSrc.contains("LastDawnVehicleKind.BUS"))
        assertTrue(rendererSrc.contains("drawGlbArticulated"))

        val screenSrc = listOf(
            File("src/main/java/com/example/lastdawn/ui/LastDawnScreen.kt"),
            File("app/src/main/java/com/example/lastdawn/ui/LastDawnScreen.kt")
        ).first { it.isFile }.readText()
        assertTrue("HUD must lock LayoutDirection.Ltr to prevent RTL control mirroring", screenSrc.contains("LayoutDirection.Ltr"))
        assertTrue(screenSrc.contains("RefCircularMinimap"))
        assertTrue(screenSrc.contains("RefWeaponSlotsBar"))
        assertTrue(screenSrc.contains("RefFireButton"))
        assertTrue(screenSrc.contains("RefJoystick"))
        assertTrue(screenSrc.contains("RefVehicleHud"))
    }
}
