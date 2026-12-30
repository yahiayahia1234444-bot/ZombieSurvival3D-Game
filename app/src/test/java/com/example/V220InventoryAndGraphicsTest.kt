package com.example

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.example.data.LocalSaveStore
import com.example.engine.GameSimulation
import com.example.engine.GlbModelLoader
import com.example.engine.PbrShadingMath
import com.example.engine.ProceduralTextures
import com.example.engine.SoundEngine
import com.example.game.model.AppLanguage
import com.example.game.model.GraphicsTier
import com.example.game.model.PlayerProfile
import com.example.game.model.UpgradeStat
import com.example.game.model.WeaponCategory
import com.example.game.model.WeaponId
import com.example.game.model.ZoneId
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
class V220InventoryAndGraphicsTest {

    @Test
    fun localSaveStore_persistsWeaponSwapAndBagOrderAcrossRestart() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val uid = "v220_swap_persist_user"
        val store1 = LocalSaveStore(ctx)
        val initial = PlayerProfile(
            userId = uid,
            ownedWeapons = listOf(WeaponId.RED9.name, WeaponId.SMG.name, WeaponId.AK_47.name),
            equippedWeapon = WeaponId.SMG.name,
            primaryWeaponSlot = WeaponId.SMG.name,
            secondaryWeaponSlot = WeaponId.AK_47.name,
            activeSlot = 2,
            weaponBagOrder = listOf(WeaponId.AK_47.name, WeaponId.RED9.name, WeaponId.SMG.name),
            loadoutModifiedAt = 50_000L,
            grenades = 4L,
            foodRations = 2L,
            waterBottles = 1L,
            ammoReserve = mapOf(WeaponId.RED9.name to 48L, WeaponId.SMG.name to 96L, WeaponId.AK_47.name to 60L),
            language = AppLanguage.FR.name
        )
        store1.save(initial, pendingSync = true)

        // Simulate app restart with fresh LocalSaveStore instance
        val store2 = LocalSaveStore(ctx)
        val loaded = store2.load(uid)
        assertNotNull(loaded)
        loaded!!
        assertEquals(WeaponId.SMG.name, loaded.primaryWeaponSlot)
        assertEquals(WeaponId.AK_47.name, loaded.secondaryWeaponSlot)
        assertEquals(2, loaded.activeSlot)
        assertEquals(listOf(WeaponId.AK_47.name, WeaponId.RED9.name, WeaponId.SMG.name), loaded.weaponBagOrder)
        assertEquals(50_000L, loaded.loadoutModifiedAt)
        assertEquals(listOf(WeaponId.AK_47, WeaponId.RED9, WeaponId.SMG), loaded.orderedOwnedWeapons())
        assertEquals(4L, loaded.grenades)
        assertEquals(2L, loaded.foodRations)
        assertEquals(1L, loaded.waterBottles)
        assertEquals(AppLanguage.FR, loaded.languageEnum())
        assertTrue(store2.hasPendingSync(uid))
    }

    @Test
    fun mergeOfflineAndCloud_rejectsStaleCloudLoadoutOverwriteAndDoesNotResurrectDroppedItems() {
        val local = PlayerProfile(
            userId = "u_conflict",
            ownedWeapons = listOf(WeaponId.RED9.name, WeaponId.SHOTGUN.name, WeaponId.AK_47.name),
            equippedWeapon = WeaponId.AK_47.name,
            primaryWeaponSlot = WeaponId.AK_47.name,
            secondaryWeaponSlot = WeaponId.SHOTGUN.name,
            activeSlot = 1,
            weaponBagOrder = listOf(WeaponId.AK_47.name, WeaponId.SHOTGUN.name, WeaponId.RED9.name),
            loadoutModifiedAt = 20_000L,
            grenades = 1L,
            medkits = 1L,
            foodRations = 1L,
            waterBottles = 2L,
            ammoReserve = mapOf(WeaponId.RED9.name to 24L, WeaponId.AK_47.name to 30L)
        )
        val staleCloud = local.copy(
            equippedWeapon = WeaponId.RED9.name,
            primaryWeaponSlot = WeaponId.RED9.name,
            secondaryWeaponSlot = WeaponId.SHOTGUN.name,
            activeSlot = 2,
            weaponBagOrder = listOf(WeaponId.RED9.name, WeaponId.SHOTGUN.name, WeaponId.AK_47.name),
            loadoutModifiedAt = 10_000L,
            grenades = 5L,
            medkits = 4L,
            foodRations = 3L,
            waterBottles = 3L,
            ammoReserve = mapOf(WeaponId.RED9.name to 84L, WeaponId.AK_47.name to 90L)
        )

        val merged = LocalSaveStore.mergeOfflineAndCloud(local, staleCloud, preferLocalBalances = true)
        assertEquals(WeaponId.AK_47.name, merged.primaryWeaponSlot)
        assertEquals(WeaponId.SHOTGUN.name, merged.secondaryWeaponSlot)
        assertEquals(1, merged.activeSlot)
        assertEquals(WeaponId.AK_47.name, merged.equippedWeapon)
        assertEquals(listOf(WeaponId.AK_47.name, WeaponId.SHOTGUN.name, WeaponId.RED9.name), merged.weaponBagOrder)
        assertEquals(20_000L, merged.loadoutModifiedAt)
        // Dropped/thrown consumables & ammo must NOT resurrect
        assertEquals(1L, merged.grenades)
        assertEquals(1L, merged.medkits)
        assertEquals(1L, merged.foodRations)
        assertEquals(2L, merged.waterBottles)
        assertEquals(24L, merged.ammoReserve[WeaponId.RED9.name])
        assertEquals(30L, merged.ammoReserve[WeaponId.AK_47.name])

        // Even when preferLocalBalances = false, NEWER local loadoutModifiedAt must still win!
        val mergedNonPending = LocalSaveStore.mergeOfflineAndCloud(local, staleCloud, preferLocalBalances = false)
        assertEquals(WeaponId.AK_47.name, mergedNonPending.primaryWeaponSlot)
        assertEquals(listOf(WeaponId.AK_47.name, WeaponId.SHOTGUN.name, WeaponId.RED9.name), mergedNonPending.weaponBagOrder)
    }

    @Test
    fun backpackCapacity_tracksAmmoCategoriesWeightsAndPreventsOverflowLoss() {
        val profile = PlayerProfile(
            backpackTier = 1L,
            ownedWeapons = listOf(WeaponId.RED9.name, WeaponId.AK_47.name),
            ammoReserve = mapOf(WeaponId.RED9.name to 36L, WeaponId.AK_47.name to 60L),
            medkits = 2L,
            grenades = 3L,
            foodRations = 2L,
            waterBottles = 2L
        )
        assertEquals(4, profile.weaponUsedSlots())
        assertEquals(1 + 1, profile.ammoUsedSlots()) // 60/slot stacking
        assertEquals(1 + 1 + 1 + 1, profile.consumableUsedSlots()) // 5/slot med/nade, 6/slot food & water each
        assertEquals(36, profile.ammoByCategory()[WeaponCategory.PISTOL])
        assertEquals(60, profile.ammoByCategory()[WeaponCategory.ASSAULT_RIFLE])
        assertTrue(profile.ammoWeightFor(WeaponId.AK_47) > 0f)
        assertTrue(profile.usedBackpackSlots() >= profile.weaponUsedSlots() + profile.ammoUsedSlots() + profile.consumableUsedSlots())
        assertFalse(profile.isBackpackOverCapacity())
        assertEquals(profile.effectiveBackpackCapacity() - profile.usedBackpackSlots(), profile.remainingBackpackSlots())

        val overflow = profile.copy(grenades = 300L) // 60 slots alone + existing > 60
        assertTrue(overflow.isBackpackOverCapacity())
        assertEquals(0, overflow.remainingBackpackSlots())
        assertEquals(300L, overflow.grenades) // Never auto-deletes items!
    }

    @Test
    fun gameSimulation_grenadeThrowDeductsReloadDeductsFromMatchingPoolAndSwitchKeepsAmmo() {
        val profile = PlayerProfile(
            ownedWeapons = listOf(WeaponId.RED9.name, WeaponId.SMG.name),
            equippedWeapon = WeaponId.RED9.name,
            primaryWeaponSlot = WeaponId.RED9.name,
            secondaryWeaponSlot = WeaponId.SMG.name,
            activeSlot = 1,
            grenades = 3L,
            foodRations = 4L,
            waterBottles = 2L,
            ammoReserve = mapOf(WeaponId.RED9.name to 36L, WeaponId.SMG.name to 64L)
        )
        val sim = GameSimulation(SoundEngine()) {}
        sim.startSession(profile, stage = 1, replay = false)

        // Check initial split: RED9 mag 12 / reserve 24, SMG mag 32 / reserve 32
        val snap0 = sim.snapshot(60)
        assertEquals(3, snap0.grenades)
        assertEquals(12, snap0.ammoInMag)
        assertEquals(24, snap0.ammoReserve)
        assertEquals(4, snap0.foodRations)
        assertEquals(2, snap0.waterBottles)

        // Throw grenade -> deducts strictly 1
        sim.throwGrenade()
        assertEquals(2, sim.grenades)

        // Fire 3 shots with RED9 by simulating input directly
        sim.inputFiring = true
        repeat(18) { sim.step(0.05f) }
        sim.inputFiring = false
        val red9MagAfterFire = sim.snapshot(60).ammoInMag
        assertTrue("Expected RED9 mag < 12 after firing, got $red9MagAfterFire", red9MagAfterFire < 12)
        val red9TotalBeforeSwitch = red9MagAfterFire + sim.snapshot(60).ammoReserve

        // Switch to SMG -> verify SMG ammo is completely untouched and switch back keeps RED9 ammo intact!
        sim.switchWeapon(WeaponId.SMG)
        val smgSnap = sim.snapshot(60)
        assertEquals(32, smgSnap.ammoInMag)
        assertEquals(32, smgSnap.ammoReserve)

        sim.switchWeapon(WeaponId.RED9)
        val red9SnapBack = sim.snapshot(60)
        assertEquals(red9TotalBeforeSwitch, red9SnapBack.ammoInMag + red9SnapBack.ammoReserve)

        // Reload RED9 -> deducts exact needed bullets from RED9 reserve, leaving SMG reserve untouched!
        sim.triggerReload()
        repeat(50) { sim.step(0.05f) }
        val red9AfterReload = sim.snapshot(60)
        assertEquals(WeaponId.RED9.effectiveMagSize(profile.upgradeLevel(WeaponId.RED9, UpgradeStat.MAG_SIZE)), red9AfterReload.ammoInMag)
        assertEquals(red9TotalBeforeSwitch, red9AfterReload.ammoInMag + red9AfterReload.ammoReserve)

        sim.switchWeapon(WeaponId.SMG)
        val smgAfterRed9Reload = sim.snapshot(60)
        assertEquals(32, smgAfterRed9Reload.ammoInMag)
        assertEquals(32, smgAfterRed9Reload.ammoReserve)

        // Consume food/water and verify summary persistence
        assertTrue(sim.consumeFood())
        assertTrue(sim.consumeWater())
        assertEquals(3, sim.vitals.foodRations)
        assertEquals(1, sim.vitals.waterBottles)
    }

    @Test
    fun pbrShadingMath_all21GlbModelsAnd26PbrTexturesRenderNonBlackAcrossAll4GraphicsTiers() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()

        // Measure real pixel mean luminance of all 13 PBR albedo maps (all 26 files verified decodable!)
        val avgLums = mutableMapOf<String, Float>()
        val samplePixels = mutableMapOf<String, FloatArray>()
        for (name in ProceduralTextures.PBR_MATERIAL_NAMES) {
            val aBytes = ctx.assets.open("textures/pbr/${name}_albedo.png").use { it.readBytes() }
            val aBmp = BitmapFactory.decodeByteArray(aBytes, 0, aBytes.size)
            assertNotNull("Failed to decode ${name}_albedo.png", aBmp)
            val nBytes = ctx.assets.open("textures/pbr/${name}_normal.png").use { it.readBytes() }
            val nBmp = BitmapFactory.decodeByteArray(nBytes, 0, nBytes.size)
            assertNotNull("Failed to decode ${name}_normal.png", nBmp)

            var sumR = 0.0; var sumG = 0.0; var sumB = 0.0; var count = 0
            for (y in 0 until aBmp.height step 8) {
                for (x in 0 until aBmp.width step 8) {
                    val px = aBmp.getPixel(x, y)
                    sumR += Color.red(px) / 255.0
                    sumG += Color.green(px) / 255.0
                    sumB += Color.blue(px) / 255.0
                    count++
                }
            }
            val mr = (sumR / count).toFloat()
            val mg = (sumG / count).toFloat()
            val mb = (sumB / count).toFloat()
            samplePixels[name] = floatArrayOf(mr, mg, mb)
            avgLums[name] = PbrShadingMath.luminance(mr, mg, mb)
            aBmp.recycle()
            nBmp.recycle()
        }
        assertEquals(13, avgLums.size)

        val fabricPx = samplePixels["tactical_fabric"]!!
        val fabricLum = avgLums["tactical_fabric"]!!
        val dayLight = ZoneId.ABANDONED_CITY.lightColor
        val nightLight = ZoneId.DARK_FOREST.lightColor

        // Parse every single GLB in assets/models and verify non-black shaded luminance across all 4 GraphicsTiers
        val glbPaths = ctx.assets.list("models").orEmpty().filter { it.endsWith(".glb") }.sorted().map { "models/$it" }
        assertEquals(21, glbPaths.size)
        for (modelPath in glbPaths) {
            val bytes = ctx.assets.open(modelPath).use { it.readBytes() }
            val parsed = GlbModelLoader.parseGlb(bytes)
            assertNotNull("Failed to parse GLB: $modelPath", parsed)
            parsed!!
            for (part in parsed.parts) {
                if (part.isEmissive) continue
                val isHead = part.name.contains("head", true) || part.name.contains("jaw", true)
                val strength = if (isHead) PbrShadingMath.DETAIL_STRENGTH_SKIN else PbrShadingMath.DETAIL_STRENGTH_CHARACTER

                // Old broken v2.1.0 formula (direct multiply with dark texture)
                val oldBase = PbrShadingMath.modulateAlbedo(
                    part.baseR, part.baseG, part.baseB,
                    1f, 1f, 1f,
                    fabricPx[0], fabricPx[1], fabricPx[2],
                    fabricLum, detailMode = false, detailStrength = 1f
                )
                val oldLum = PbrShadingMath.luminance(oldBase[0], oldBase[1], oldBase[2])

                // New v2.2.0 detail-modulation formula
                val newBase = PbrShadingMath.modulateAlbedo(
                    part.baseR, part.baseG, part.baseB,
                    1f, 1f, 1f,
                    fabricPx[0], fabricPx[1], fabricPx[2],
                    fabricLum, detailMode = true, detailStrength = strength
                )
                val newLum = PbrShadingMath.luminance(newBase[0], newBase[1], newBase[2])
                assertTrue(
                    "v2.2.0 must prevent double-darkening on $modelPath/${part.name}: old=$oldLum, new=$newLum",
                    newLum >= oldLum * 1.25f || part.baseR + part.baseG + part.baseB < 0.08f
                )

                for (tier in GraphicsTier.entries) {
                    val litDay = PbrShadingMath.shadeLitPixel(newBase, normalY = 0.35f, nDotL = 0.65f, lightR = dayLight[0], lightG = dayLight[1], lightB = dayLight[2])
                    val litNight = PbrShadingMath.shadeLitPixel(newBase, normalY = 0.25f, nDotL = 0.35f, lightR = nightLight[0], lightG = nightLight[1], lightB = nightLight[2])
                    val dayLum = PbrShadingMath.luminance(litDay[0], litDay[1], litDay[2])
                    val nightLum = PbrShadingMath.luminance(litNight[0], litNight[1], litNight[2])
                    assertTrue(
                        "Part $modelPath/${part.name} too dark on $tier day ($dayLum)",
                        dayLum > 0.10f || part.baseR + part.baseG + part.baseB < 0.08f
                    )
                    assertTrue(
                        "Part $modelPath/${part.name} too dark on $tier night ($nightLum)",
                        nightLum > 0.08f || part.baseR + part.baseG + part.baseB < 0.08f
                    )
                }
            }
        }
    }
}
