package com.example

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.example.data.LocalSaveStore
import com.example.engine.CharacterRigAndWeaponAttachment
import com.example.engine.GlbModelLoader
import com.example.engine.PbrShadingMath
import com.example.game.model.AgeGroup
import com.example.game.model.AppLanguage
import com.example.game.model.CharacterPreset
import com.example.game.model.GraphicsTier
import com.example.game.model.OnlineRoom
import com.example.game.model.PlayerProfile
import com.example.game.model.RoomPlayerState
import com.example.game.model.WeaponId
import com.example.ui.screens.BackpackSectionTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class V230ComprehensiveTest {

    @Test
    fun profileSetupAndAgePrivacy_newVsReturningAndNoLeakInMultiplayerModels() {
        val fresh = PlayerProfile(userId = "new_u_1", displayName = "Survivor", profileCompleted = false)
        assertTrue("New user should see first-time profile setup", fresh.needsFirstTimeProfileSetup())

        val returning = PlayerProfile(
            userId = "ret_u_1",
            displayName = "FaresPro",
            clearedStages = listOf(1, 2, 3),
            profileCompleted = false
        )
        assertFalse("Returning user with cleared stages must skip setup", returning.needsFirstTimeProfileSetup())

        val completed = fresh.copy(
            displayName = "SamiHero",
            ageGroup = AgeGroup.TEEN_13_15.name,
            profileCompleted = true
        )
        assertFalse(completed.needsFirstTimeProfileSetup())

        // Verify private ageGroup field is strictly absent from multiplayer Room/Player models
        val roomFields = OnlineRoom::class.java.declaredFields.map { it.name.lowercase() }
        val stateFields = RoomPlayerState::class.java.declaredFields.map { it.name.lowercase() }
        assertFalse("ageGroup must never exist in OnlineRoom", roomFields.any { it.contains("agegroup") || it == "age" })
        assertFalse("ageGroup must never exist in RoomPlayerState", stateFields.any { it.contains("agegroup") || it == "age" })
    }

    @Test
    fun savePersistence_buyWeaponStageProgressAndOperationLogSurviveRestart() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val uid = "v230_persist_buyer"
        val store1 = LocalSaveStore(ctx)
        val saved = PlayerProfile(
            userId = uid,
            displayName = "ZaydCommander",
            cash = 2_400L,
            selectedCharacter = CharacterPreset.SAMI_HAZMAT.name,
            ownedWeapons = listOf(WeaponId.RED9.name, WeaponId.AK_47.name, WeaponId.SHOTGUN.name),
            equippedWeapon = WeaponId.AK_47.name,
            primaryWeaponSlot = WeaponId.AK_47.name,
            secondaryWeaponSlot = WeaponId.SHOTGUN.name,
            activeSlot = 1,
            weaponBagOrder = listOf(WeaponId.AK_47.name, WeaponId.SHOTGUN.name, WeaponId.RED9.name),
            loadoutModifiedAt = 99_999L,
            clearedStages = listOf(1L, 2L, 3L, 4L, 5L, 10L),
            highestStage = 11L,
            foodRations = 5L,
            waterBottles = 4L,
            rareParts = 7L,
            graphicsTier = GraphicsTier.HIGH.name,
            language = AppLanguage.FR.name,
            ageGroup = AgeGroup.ADULT_18_PLUS.name,
            profileCompleted = true,
            saveVersion = PlayerProfile.CURRENT_SAVE_VERSION
        ).withOperation("BUY_WEAPON:AK_47:1200").withOperation("STAGE_CLEAR:10")

        store1.save(saved, pendingSync = true)

        val loaded = LocalSaveStore(ctx).load(uid)
        assertNotNull(loaded)
        loaded!!
        assertEquals(listOf(WeaponId.RED9.name, WeaponId.AK_47.name, WeaponId.SHOTGUN.name), loaded.ownedWeapons)
        assertEquals(listOf(1L, 2L, 3L, 4L, 5L, 10L), loaded.clearedStages)
        assertEquals(CharacterPreset.SAMI_HAZMAT.name, loaded.selectedCharacter)
        assertEquals(AppLanguage.FR, loaded.languageEnum())
        assertEquals(5L, loaded.foodRations)
        assertEquals(4L, loaded.waterBottles)
        assertEquals(7L, loaded.rareParts)
        assertEquals(GraphicsTier.HIGH.name, loaded.graphicsTier)
        assertEquals(AgeGroup.ADULT_18_PLUS.name, loaded.ageGroup)
        assertTrue(loaded.profileCompleted)
        assertEquals(PlayerProfile.CURRENT_SAVE_VERSION, loaded.saveVersion)
        assertTrue(loaded.operationLog.any { it.contains("BUY_WEAPON:AK_47:1200") })
        assertTrue(loaded.operationLog.any { it.contains("STAGE_CLEAR:10") })
    }

    @Test
    fun antiWipeGuardAndCorruptJsonBackupRecovery_protectPlayerProgress() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val uid = "v230_anti_wipe_user"
        val store = LocalSaveStore(ctx)
        val established = PlayerProfile(
            userId = uid,
            displayName = "Veteran",
            cash = 9_000L,
            ownedWeapons = listOf(WeaponId.RED9.name, WeaponId.AK_47.name, WeaponId.BAZOOKA.name),
            clearedStages = (1L..25L).toList(),
            highestStage = 26L,
            profileCompleted = true
        )
        // Save twice so backup_profile_ holds a valid snapshot
        store.save(established, pendingSync = false)
        store.save(established.copy(cash = 9_500L), pendingSync = false)

        // Attempt to wipe with an empty starter profile -> guard MUST block it!
        val starter = PlayerProfile(
            userId = uid,
            cash = 500L,
            ownedWeapons = listOf(WeaponId.RED9.name),
            clearedStages = emptyList(),
            highestStage = 1L
        )
        store.save(starter, pendingSync = false)
        val afterWipeAttempt = store.load(uid)
        assertNotNull(afterWipeAttempt)
        assertTrue("Anti-wipe must preserve weapons", afterWipeAttempt!!.ownedWeapons.contains(WeaponId.BAZOOKA.name))
        assertTrue("Anti-wipe must preserve cleared stages", afterWipeAttempt.clearedStages.size >= 25)

        // Corrupt primary SharedPreferences JSON -> loader MUST auto-recover from backup_profile_
        val prefs = ctx.getSharedPreferences("zs_local_save_v1", Context.MODE_PRIVATE)
        prefs.edit().putString("profile_$uid", "{CORRUPTED_NOT_JSON!!!").commit()
        val recovered = LocalSaveStore(ctx).load(uid)
        assertNotNull("Must recover from backup_profile_ after corrupt JSON", recovered)
        assertEquals(listOf(WeaponId.RED9.name, WeaponId.AK_47.name, WeaponId.BAZOOKA.name), recovered!!.ownedWeapons)
        assertEquals(25, recovered.clearedStages.size)
    }

    @Test
    fun all20Characters_haveDistinctSpecsAndAreAllowedInFirestoreAndServer() {
        assertEquals(20, CharacterPreset.entries.size)
        val specs = CharacterPreset.entries.map { CharacterRigAndWeaponAttachment.detailSpecFor(it) }
        assertEquals(20, specs.size)

        // Verify genuine silhouette variety (multiple headgear, back props & gear palettes)
        assertTrue(specs.map { it.headgear }.toSet().size >= 10)
        assertTrue(specs.map { it.backProp }.toSet().size >= 8)
        assertTrue(specs.map { "${it.headgear}:${it.backProp}:${it.hasShoulderPauldrons}:${it.hasScarfOrCollar}" }.toSet().size >= 15)

        // Ensure ALL 20 characters exist in firestore.rules and server/index.js
        val repoRoot = File("..").canonicalFile
        val rulesFile = File(repoRoot, "firestore.rules")
        val serverFile = File(repoRoot, "server/index.js")
        if (rulesFile.exists() && serverFile.exists()) {
            val rulesText = rulesFile.readText()
            val serverText = serverFile.readText()
            assertTrue("firestore.rules must allow FR language", rulesText.contains("'FR'"))
            CharacterPreset.entries.forEach { preset ->
                assertTrue("firestore.rules missing ${preset.name}", rulesText.contains("'${preset.name}'"))
                assertTrue("server/index.js missing ${preset.name}", serverText.contains("\"${preset.name}\""))
            }
        }
    }

    @Test
    fun all50Weapons_handBoneAttachmentIsValidWithRaisedArmsAndTightGripAcrossAllPoses() {
        assertEquals(50, WeaponId.entries.size)
        val poses = listOf(
            Triple(false, false, 0f), // idle
            Triple(true, false, 0f),  // aim
            Triple(false, true, 0f),  // sprint
            Triple(false, false, 0.5f), // reload mid
            Triple(true, false, 0.0f) // recoil check below
        )
        for (weapon in WeaponId.entries) {
            for ((aiming, sprinting, reload) in poses) {
                val pose = CharacterRigAndWeaponAttachment.computeAttachedWeaponPose(
                    rootX = 0f, rootY = 0f, rootZ = 0f,
                    bodyYawDeg = 35f, bodyRollDeg = 2f, aimPitchDeg = -8f,
                    shoulderPivotX = 0.275f, shoulderPivotY = 1.405f, shoulderPivotZ = 0.03f,
                    localArmLength = 0.60f, localHandForwardBias = 0.055f,
                    weapon = weapon, isAiming = aiming, isSprinting = sprinting, isCrouching = false,
                    recoil = if (aiming) 0.4f else 0f, reloadProgress = reload, walkPhase = 1.2f
                )
                assertTrue("${weapon.name} armRightPitchDeg must point forward (<= -35f), got ${pose.armRightPitchDeg}", pose.armRightPitchDeg <= -35f)
                assertFalse("${weapon.name} weaponWorldX NaN", pose.weaponWorldX.isNaN() || pose.weaponWorldX.isInfinite())
                assertFalse("${weapon.name} weaponWorldY NaN", pose.weaponWorldY.isNaN() || pose.weaponWorldY.isInfinite())
                assertFalse("${weapon.name} weaponWorldZ NaN", pose.weaponWorldZ.isNaN() || pose.weaponWorldZ.isInfinite())
                assertFalse("${weapon.name} muzzleWorldX NaN", pose.muzzleWorldX.isNaN() || pose.muzzleWorldX.isInfinite())
                assertTrue(
                    "${weapon.name} grip detached: distance=${pose.distanceFromHandToGrip}",
                    pose.distanceFromHandToGrip <= 0.26f
                )
            }
        }
    }

    @Test
    fun backpack7Sections_weightOverflowAndAllBundledAssetsNonBlack() {
        assertEquals(7, BackpackSectionTab.entries.size)
        val profile = PlayerProfile(
            ownedWeapons = listOf(WeaponId.RED9.name, WeaponId.AK_47.name),
            ammoReserve = mapOf(WeaponId.RED9.name to 60L, WeaponId.AK_47.name to 120L),
            grenades = 3L,
            medkits = 2L,
            foodRations = 4L,
            waterBottles = 3L,
            scrap = 5L,
            rareParts = 2L
        )
        assertTrue(profile.totalAmmoWeightKg() > 0f)
        assertTrue(profile.totalBagWeightKg() > profile.totalAmmoWeightKg())

        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val glbs = ctx.assets.list("models").orEmpty().filter { it.endsWith(".glb") }
        assertEquals(21, glbs.size)
        glbs.forEach { file ->
            val asset = GlbModelLoader.loadMultiFromAssets(ctx, "models/$file")
            assertNotNull("GLB failed to load: $file", asset)
            assertTrue("GLB empty: $file", asset!!.parts.isNotEmpty())
        }

        val texs = ctx.assets.list("textures").orEmpty().filter { it.endsWith(".png") }
        assertEquals(57, texs.size)
        texs.filter { !it.contains("_normal") && !it.contains("_orm") }.forEach { file ->
            ctx.assets.open("textures/$file").use { input ->
                val bmp = BitmapFactory.decodeStream(input)
                assertNotNull("PNG decode failed: $file", bmp)
                var lumSum = 0.0
                var samples = 0
                val stepX = (bmp!!.width / 17).coerceAtLeast(1)
                val stepY = (bmp.height / 17).coerceAtLeast(1)
                for (y in 0 until bmp.height step stepY) {
                    for (x in 0 until bmp.width step stepX) {
                        val c = bmp.getPixel(x, y)
                        lumSum += (0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)) / 255.0
                        samples++
                    }
                }
                val avgLum = (lumSum / samples.coerceAtLeast(1)).toFloat()
                assertTrue(
                    "Albedo texture too dark ($avgLum): $file",
                    avgLum >= PbrShadingMath.MIN_SAFE_AVG_LUM
                )
            }
        }
    }
}
