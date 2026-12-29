package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.engine.GameSimulation
import com.example.engine.SimZombie
import com.example.engine.SoundEngine
import com.example.game.model.ControlAndGraphicsSettings
import com.example.game.model.DeviceSettingsStore
import com.example.game.model.GraphicsTier
import com.example.game.model.HudButtonOffset
import com.example.game.model.HudButtonStyle
import com.example.game.model.HudControlId
import com.example.game.model.PlayerProfile
import com.example.game.model.ZombieType
import com.example.game.model.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.math.hypot

@RunWith(RobolectricTestRunner::class)
class V260ProUpgradeTest {

    @Test
    fun softCollisionSeparatesOverlappingZombiesAndPlayerSmoothly() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val sim = GameSimulation(SoundEngine()) {}
        sim.startSession(PlayerProfile(), stage = 1, replay = false)
        sim.zombies.clear()
        val z1 = SimZombie(id = 101, type = ZombieType.NORMAL, zone = ZoneId.ABANDONED_CITY, x = sim.playerX, z = sim.playerZ, hp = 100f, maxHp = 100f, speed = 2f, damage = 10f, radius = 0.65f, scale = 1f)
        val z2 = SimZombie(id = 102, type = ZombieType.NORMAL, zone = ZoneId.ABANDONED_CITY, x = sim.playerX, z = sim.playerZ, hp = 100f, maxHp = 100f, speed = 2f, damage = 10f, radius = 0.65f, scale = 1f)
        sim.zombies.add(z1)
        sim.zombies.add(z2)

        repeat(24) { sim.applySoftCollisions(0.033f) }

        val zzDist = hypot((z2.x - z1.x).toDouble(), (z2.z - z1.z).toDouble())
        val pz1Dist = hypot((z1.x - sim.playerX).toDouble(), (z1.z - sim.playerZ).toDouble())
        val pz2Dist = hypot((z2.x - sim.playerX).toDouble(), (z2.z - sim.playerZ).toDouble())
        assertTrue("Expected zombies to separate smoothly, got $zzDist", zzDist > 0.70)
        assertTrue("Expected zombie 1 outside player core, got $pz1Dist", pz1Dist > 0.65)
        assertTrue("Expected zombie 2 outside player core, got $pz2Dist", pz2Dist > 0.65)
    }

    @Test
    fun bossHasGreaterSoftCollisionMassThanRegularZombie() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val sim = GameSimulation(SoundEngine()) {}
        sim.startSession(PlayerProfile(), stage = 1, replay = false)
        sim.zombies.clear()
        val startBossX = sim.playerX + 10f
        val startRegX = sim.playerX + 10.2f
        val boss = SimZombie(id = 201, type = ZombieType.BOSS, zone = ZoneId.ABANDONED_CITY, x = startBossX, z = sim.playerZ, hp = 900f, maxHp = 900f, speed = 2f, damage = 20f, radius = 1.0f, scale = 1.6f)
        val regular = SimZombie(id = 202, type = ZombieType.NORMAL, zone = ZoneId.ABANDONED_CITY, x = startRegX, z = sim.playerZ, hp = 100f, maxHp = 100f, speed = 2f, damage = 10f, radius = 0.6f, scale = 1f)
        sim.zombies.add(boss)
        sim.zombies.add(regular)

        repeat(6) { sim.applySoftCollisions(0.033f) }

        val bossMoved = kotlin.math.abs(boss.x - startBossX)
        val regMoved = kotlin.math.abs(regular.x - startRegX)
        assertTrue("Regular zombie ($regMoved) should yield more than boss ($bossMoved)", regMoved > bossMoved * 2f)
    }

    @Test
    fun customGraphicsSettingsPersistAndResetCleanly() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val store = DeviceSettingsStore(ctx)
        val custom = ControlAndGraphicsSettings(
            graphicsTier = GraphicsTier.HIGH,
            targetFps = 60,
            isCustomGraphics = true,
            renderScaleOverride = 0.78f,
            aoEnabled = false,
            antiAliasingEnabled = false,
            lodScale = 1.25f,
            fogQualityOverride = 2,
            shadowQualityOverride = 3,
            textureQualityOverride = 3,
            buttonOffsets = mapOf(
                HudControlId.BAG to HudButtonOffset(24f, -18f),
                HudControlId.CROUCH to HudButtonOffset(-14f, -8f)
            ),
            buttonStyles = mapOf(
                HudControlId.FIRE to HudButtonStyle(scale = 1.32f, alpha = 0.75f, iconScale = 1.15f),
                HudControlId.BAG to HudButtonStyle(scale = 1.1f, alpha = 0.85f, iconScale = 0.9f)
            )
        )
        store.save(custom)
        val loaded = store.load()

        assertTrue(loaded.isCustomGraphics)
        assertEquals(0.78f, loaded.renderScaleOverride, 0.01f)
        assertFalse(loaded.aoEnabled)
        assertFalse(loaded.antiAliasingEnabled)
        assertEquals(1.25f, loaded.lodScale, 0.01f)
        assertEquals(2, loaded.fogQualityOverride)
        assertEquals(24f, loaded.offsetFor(HudControlId.BAG).xDp, 0.1f)
        assertEquals(-14f, loaded.offsetFor(HudControlId.CROUCH).xDp, 0.1f)
        assertEquals(1.32f, loaded.styleFor(HudControlId.FIRE).scale, 0.01f)
        assertEquals(0.75f, loaded.styleFor(HudControlId.FIRE).alpha, 0.01f)
        assertEquals(1.15f, loaded.styleFor(HudControlId.FIRE).iconScale, 0.01f)

        val fogLow = loaded.copy(fogQualityOverride = 0).effectiveFogDensity(0.01f)
        val fogHigh = loaded.copy(fogQualityOverride = 2).effectiveFogDensity(0.01f)
        assertTrue("Expected high fog quality to be clearer than low fog quality", fogHigh < fogLow)

        val reset = loaded.resetGraphicsDefaults(GraphicsTier.STANDARD, 60)
        assertFalse(reset.isCustomGraphics)
        assertEquals(-1f, reset.renderScaleOverride, 0.01f)
        assertTrue(reset.aoEnabled)
        assertTrue(reset.antiAliasingEnabled)
        assertEquals(1.0f, reset.lodScale, 0.01f)
        assertEquals(-1, reset.fogQualityOverride)
    }
}
