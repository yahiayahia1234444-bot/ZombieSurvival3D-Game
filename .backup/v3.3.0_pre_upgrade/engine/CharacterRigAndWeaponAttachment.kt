package com.example.engine

import com.example.game.model.CharacterPreset
import com.example.game.model.WeaponCategory
import com.example.game.model.WeaponId
import kotlin.math.cos
import kotlin.math.sin

/**
 * Calibrated skeletal hand-bone grip & posture profile for every weapon in the 50-weapon arsenal.
 */
data class WeaponHoldCalibration(
    val category: WeaponCategory,
    val holdScale: Float,
    /** Local offset from the right-hand palm bone (X=right, Y=up, Z=forward along weapon barrel). */
    val gripOffsetX: Float,
    val gripOffsetY: Float,
    val gripOffsetZ: Float,
    /** Base pitch of the right arm around shoulder +X (negative raises arm forward toward +Z). */
    val armReadyPitchDeg: Float,
    val armAimPitchDeg: Float,
    /** Left arm support posture for two-handed weapons. */
    val twoHanded: Boolean,
    val leftArmPitchOffsetDeg: Float,
    val leftArmYawInwardDeg: Float,
    val recoilKickBack: Float,
    val recoilRiseDeg: Float,
    val reloadDipDeg: Float,
    val muzzleForwardZ: Float
)

/**
 * World-space result of the hierarchical skeleton chain:
 * Root -> Spine/Torso -> Shoulder_R -> Hand_R Socket -> Weapon Grip -> Muzzle Tip.
 */
data class AttachedWeaponPose(
    val handWorldX: Float,
    val handWorldY: Float,
    val handWorldZ: Float,
    val weaponWorldX: Float,
    val weaponWorldY: Float,
    val weaponWorldZ: Float,
    val weaponYawDeg: Float,
    val weaponPitchDeg: Float,
    val weaponScale: Float,
    val armRightPitchDeg: Float,
    val armLeftPitchDeg: Float,
    val armLeftYawInwardDeg: Float,
    val muzzleWorldX: Float,
    val muzzleWorldY: Float,
    val muzzleWorldZ: Float,
    val distanceFromHandToGrip: Float
)

enum class CharacterHeadgear {
    TACTICAL_HELMET,
    CAP_VISOR,
    BERET,
    SNIPER_HOOD,
    ARCTIC_FUR_HOOD,
    PILOT_HELMET,
    HAZMAT_DOME,
    ENGINEER_GOGGLES,
    LAB_VISOR,
    STEALTH_MASK,
    DESERT_SHEMAGH,
    HEAVY_SHIELD_HELM
}

enum class CharacterBackProp {
    TACTICAL_PACK,
    MED_CROSS_PACK,
    RADIO_ANTENNA_PACK,
    OXYGEN_CANISTER,
    AMMO_DRUM_PACK,
    CAPE_DRAPE,
    JET_THRUSTER_PACK,
    SHIELD_RIG,
    QUIVER_CASE,
    BIO_TANK
}

/**
 * Distinct 3D silhouette & material detail spec for ALL 20 playable characters
 * (prevents the 20 characters from looking like simple RGB recolors).
 */
data class CharacterDetailSpec(
    val preset: CharacterPreset,
    val headgear: CharacterHeadgear,
    val backProp: CharacterBackProp,
    val hasShoulderPauldrons: Boolean,
    val hasScarfOrCollar: Boolean,
    val hasChestRig: Boolean,
    val hasKneePads: Boolean,
    val hasGlowingVisor: Boolean,
    val accentR: Float,
    val accentG: Float,
    val accentB: Float,
    val gearR: Float,
    val gearG: Float,
    val gearB: Float,
    val skinR: Float,
    val skinG: Float,
    val skinB: Float,
    val hairR: Float,
    val hairG: Float,
    val hairB: Float
)

/**
 * Pure-JVM skeletal rig & bone-attachment math engine mirroring [ZombieGlRenderer]'s exact
 * OpenGL matrix multiplication order so character pose, arm elevation, hand-socket weapon grip,
 * recoil kickback, and muzzle tip remain locked together with zero floating or detachment.
 */
object CharacterRigAndWeaponAttachment {

    /** Matches `drawGlbPartAroundPivot` transform order exactly (Y yaw -> Z roll -> pivot -> X pitch). */
    fun computeAttachedWeaponPose(
        rootX: Float,
        rootY: Float,
        rootZ: Float,
        bodyYawDeg: Float,
        bodyRollDeg: Float,
        aimPitchDeg: Float,
        shoulderPivotX: Float,
        shoulderPivotY: Float,
        shoulderPivotZ: Float,
        localArmLength: Float,
        localHandForwardBias: Float,
        weapon: WeaponId,
        isAiming: Boolean,
        isSprinting: Boolean,
        isCrouching: Boolean,
        recoil: Float,
        reloadProgress: Float,
        walkPhase: Float
    ): AttachedWeaponPose {
        val cal = calibrationFor(weapon)
        val clampedAim = aimPitchDeg.coerceIn(-38f, 34f)
        val reloadWave = if (reloadProgress > 0f) sin(reloadProgress * Math.PI).toFloat() else 0f
        val walkArmBob = if (isSprinting) sin(walkPhase * 2.0).toFloat() * 4.5f else sin(walkPhase.toDouble()).toFloat() * 1.8f

        // Base arm pitch: negative rotates the hanging (0, -L, 0) arm forward to +Z!
        val sprintDrop = if (isSprinting && !isAiming) 18f else 0f
        val crouchRaise = if (isCrouching) -4f else 0f
        val baseArmPitch = if (isAiming) cal.armAimPitchDeg else cal.armReadyPitchDeg
        val armRightPitchDeg = (baseArmPitch - clampedAim * 0.92f + sprintDrop + crouchRaise + reloadWave * cal.reloadDipDeg - recoil * cal.recoilRiseDeg + walkArmBob)
            .coerceIn(-128f, -35f)

        // Exact local vector from shoulder pivot down to the palm bone along the hanging arm
        val armRad = Math.toRadians(armRightPitchDeg.toDouble())
        val localPalmY0 = -localArmLength
        val localPalmZ0 = localHandForwardBias
        val rotPalmY = (localPalmY0 * cos(armRad) - localPalmZ0 * sin(armRad)).toFloat()
        val rotPalmZ = (localPalmY0 * sin(armRad) + localPalmZ0 * cos(armRad)).toFloat()

        // Apply slight recoil pull-back in shoulder-local space (toward -Z)
        val kick = recoil * cal.recoilKickBack
        val modelPalmX = shoulderPivotX
        val modelPalmY = shoulderPivotY + rotPalmY
        val modelPalmZ = shoulderPivotZ + rotPalmZ - kick

        // Transform palm from character model space to world space (matches Y yaw -> Z roll -> T root)
        val rollRad = Math.toRadians(bodyRollDeg.toDouble())
        val rPalmX = (modelPalmX * cos(rollRad) - modelPalmY * sin(rollRad)).toFloat()
        val rPalmY = (modelPalmX * sin(rollRad) + modelPalmY * cos(rollRad)).toFloat()
        val rPalmZ = modelPalmZ

        val yawRad = Math.toRadians(bodyYawDeg.toDouble())
        val cosY = cos(yawRad).toFloat()
        val sinY = sin(yawRad).toFloat()
        val handWorldX = rootX + rPalmX * cosY + rPalmZ * sinY
        val handWorldY = rootY + rPalmY
        val handWorldZ = rootZ - rPalmX * sinY + rPalmZ * cosY

        // Weapon aims forward along +Z with exact aim pitch + recoil rise + reload dip
        val weaponPitchDeg = (-clampedAim + reloadWave * (cal.reloadDipDeg * 0.85f) - recoil * cal.recoilRiseDeg + sprintDrop * 0.45f)
            .coerceIn(-44f, 44f)
        val weaponYawDeg = bodyYawDeg

        // Apply calibrated grip anchor offset in weapon local space (keeps grip locked inside the palm)
        val wpRad = Math.toRadians(weaponPitchDeg.toDouble())
        val gX = cal.gripOffsetX
        val gY = (cal.gripOffsetY * cos(wpRad) - cal.gripOffsetZ * sin(wpRad)).toFloat()
        val gZ = (cal.gripOffsetY * sin(wpRad) + cal.gripOffsetZ * cos(wpRad)).toFloat()
        val weaponWorldX = handWorldX + gX * cosY + gZ * sinY
        val weaponWorldY = handWorldY + gY
        val weaponWorldZ = handWorldZ - gX * sinY + gZ * cosY

        val dist = kotlin.math.sqrt(
            (weaponWorldX - handWorldX) * (weaponWorldX - handWorldX) +
                (weaponWorldY - handWorldY) * (weaponWorldY - handWorldY) +
                (weaponWorldZ - handWorldZ) * (weaponWorldZ - handWorldZ)
        )

        // Exact world-space barrel muzzle tip for flash & bullet tracer origin
        val mLocal = cal.muzzleForwardZ * cal.holdScale
        val mY = (-mLocal * sin(wpRad)).toFloat()
        val mZ = (mLocal * cos(wpRad)).toFloat()
        val muzzleWorldX = weaponWorldX + mZ * sinY
        val muzzleWorldY = weaponWorldY + mY
        val muzzleWorldZ = weaponWorldZ + mZ * cosY

        val armLeftPitchDeg = if (cal.twoHanded) {
            (armRightPitchDeg + cal.leftArmPitchOffsetDeg + reloadWave * 14f).coerceIn(-132f, -35f)
        } else {
            (armRightPitchDeg + 34f + reloadWave * 10f).coerceIn(-110f, 18f)
        }

        return AttachedWeaponPose(
            handWorldX = handWorldX,
            handWorldY = handWorldY,
            handWorldZ = handWorldZ,
            weaponWorldX = weaponWorldX,
            weaponWorldY = weaponWorldY,
            weaponWorldZ = weaponWorldZ,
            weaponYawDeg = weaponYawDeg,
            weaponPitchDeg = weaponPitchDeg,
            weaponScale = cal.holdScale,
            armRightPitchDeg = armRightPitchDeg,
            armLeftPitchDeg = armLeftPitchDeg,
            armLeftYawInwardDeg = if (cal.twoHanded) cal.leftArmYawInwardDeg else 0f,
            muzzleWorldX = muzzleWorldX,
            muzzleWorldY = muzzleWorldY,
            muzzleWorldZ = muzzleWorldZ,
            distanceFromHandToGrip = dist
        )
    }

    /** Per-weapon grip & posture calibration covering ALL 50 weapons in [WeaponId]. */
    fun calibrationFor(weapon: WeaponId): WeaponHoldCalibration = when (weapon.category) {
        WeaponCategory.PISTOL -> WeaponHoldCalibration(
            category = WeaponCategory.PISTOL,
            holdScale = 1.18f,
            gripOffsetX = 0.0f,
            gripOffsetY = 0.055f,
            gripOffsetZ = 0.04f,
            armReadyPitchDeg = -76f,
            armAimPitchDeg = -90f,
            twoHanded = weapon == WeaponId.DUAL_HAWK || weapon == WeaponId.DESERT_EAGLE || weapon == WeaponId.MAGNUM,
            leftArmPitchOffsetDeg = 4f,
            leftArmYawInwardDeg = 22f,
            recoilKickBack = 0.06f,
            recoilRiseDeg = 9f,
            reloadDipDeg = 32f,
            muzzleForwardZ = 0.34f
        )
        WeaponCategory.SMG -> WeaponHoldCalibration(
            category = WeaponCategory.SMG,
            holdScale = 1.12f,
            gripOffsetX = -0.01f,
            gripOffsetY = 0.045f,
            gripOffsetZ = 0.08f,
            armReadyPitchDeg = -74f,
            armAimPitchDeg = -88f,
            twoHanded = true,
            leftArmPitchOffsetDeg = 6f,
            leftArmYawInwardDeg = 24f,
            recoilKickBack = 0.055f,
            recoilRiseDeg = 6f,
            reloadDipDeg = 30f,
            muzzleForwardZ = 0.48f
        )
        WeaponCategory.SHOTGUN -> WeaponHoldCalibration(
            category = WeaponCategory.SHOTGUN,
            holdScale = 1.16f,
            gripOffsetX = -0.015f,
            gripOffsetY = 0.04f,
            gripOffsetZ = 0.11f,
            armReadyPitchDeg = -72f,
            armAimPitchDeg = -86f,
            twoHanded = true,
            leftArmPitchOffsetDeg = 8f,
            leftArmYawInwardDeg = 26f,
            recoilKickBack = 0.12f,
            recoilRiseDeg = 12f,
            reloadDipDeg = 34f,
            muzzleForwardZ = 0.66f
        )
        WeaponCategory.ASSAULT_RIFLE -> WeaponHoldCalibration(
            category = WeaponCategory.ASSAULT_RIFLE,
            holdScale = 1.14f,
            gripOffsetX = -0.015f,
            gripOffsetY = 0.045f,
            gripOffsetZ = 0.10f,
            armReadyPitchDeg = -74f,
            armAimPitchDeg = -88f,
            twoHanded = true,
            leftArmPitchOffsetDeg = 7f,
            leftArmYawInwardDeg = 26f,
            recoilKickBack = 0.075f,
            recoilRiseDeg = 7f,
            reloadDipDeg = 34f,
            muzzleForwardZ = 0.72f
        )
        WeaponCategory.SNIPER -> WeaponHoldCalibration(
            category = WeaponCategory.SNIPER,
            holdScale = 1.16f,
            gripOffsetX = -0.015f,
            gripOffsetY = 0.04f,
            gripOffsetZ = 0.12f,
            armReadyPitchDeg = -75f,
            armAimPitchDeg = -90f,
            twoHanded = true,
            leftArmPitchOffsetDeg = 8f,
            leftArmYawInwardDeg = 28f,
            recoilKickBack = 0.13f,
            recoilRiseDeg = 13f,
            reloadDipDeg = 36f,
            muzzleForwardZ = 0.96f
        )
        WeaponCategory.MACHINE_GUN -> WeaponHoldCalibration(
            category = WeaponCategory.MACHINE_GUN,
            holdScale = 1.14f,
            gripOffsetX = -0.01f,
            gripOffsetY = 0.03f,
            gripOffsetZ = 0.11f,
            armReadyPitchDeg = -70f,
            armAimPitchDeg = -84f,
            twoHanded = true,
            leftArmPitchOffsetDeg = 7f,
            leftArmYawInwardDeg = 27f,
            recoilKickBack = 0.095f,
            recoilRiseDeg = 8.5f,
            reloadDipDeg = 32f,
            muzzleForwardZ = 0.80f
        )
        WeaponCategory.HEAVY -> WeaponHoldCalibration(
            category = WeaponCategory.HEAVY,
            holdScale = 1.12f,
            gripOffsetX = 0.0f,
            gripOffsetY = if (weapon == WeaponId.BAZOOKA || weapon == WeaponId.GRENADE_LAUNCHER) 0.14f else 0.02f,
            gripOffsetZ = 0.10f,
            armReadyPitchDeg = if (weapon == WeaponId.BAZOOKA) -86f else -68f,
            armAimPitchDeg = if (weapon == WeaponId.BAZOOKA) -94f else -80f,
            twoHanded = true,
            leftArmPitchOffsetDeg = 6f,
            leftArmYawInwardDeg = 28f,
            recoilKickBack = 0.14f,
            recoilRiseDeg = 10f,
            reloadDipDeg = 28f,
            muzzleForwardZ = if (weapon == WeaponId.MINIGUN_X) 0.88f else 0.68f
        )
        WeaponCategory.SPECIAL -> WeaponHoldCalibration(
            category = WeaponCategory.SPECIAL,
            holdScale = 1.16f,
            gripOffsetX = -0.01f,
            gripOffsetY = 0.045f,
            gripOffsetZ = 0.10f,
            armReadyPitchDeg = -76f,
            armAimPitchDeg = -90f,
            twoHanded = true,
            leftArmPitchOffsetDeg = 6f,
            leftArmYawInwardDeg = 25f,
            recoilKickBack = 0.06f,
            recoilRiseDeg = 6.5f,
            reloadDipDeg = 30f,
            muzzleForwardZ = 0.68f
        )
    }

    /** Returns the distinct 3D accessory, face/skin/hair, and gear specification for each of the 20 characters. */
    fun detailSpecFor(preset: CharacterPreset): CharacterDetailSpec = when (preset) {
        CharacterPreset.FARES_TACTICAL -> CharacterDetailSpec(
            preset, CharacterHeadgear.TACTICAL_HELMET, CharacterBackProp.RADIO_ANTENNA_PACK,
            true, false, true, true, true,
            0.22f, 0.86f, 0.62f, 0.28f, 0.34f, 0.40f,
            0.84f, 0.66f, 0.52f, 0.18f, 0.14f, 0.11f
        )
        CharacterPreset.KAREEM_SWAT -> CharacterDetailSpec(
            preset, CharacterHeadgear.HEAVY_SHIELD_HELM, CharacterBackProp.SHIELD_RIG,
            true, false, true, true, true,
            0.96f, 0.72f, 0.20f, 0.20f, 0.24f, 0.22f,
            0.78f, 0.60f, 0.46f, 0.14f, 0.12f, 0.10f
        )
        CharacterPreset.OMAR_SCOUT -> CharacterDetailSpec(
            preset, CharacterHeadgear.CAP_VISOR, CharacterBackProp.TACTICAL_PACK,
            false, true, true, true, false,
            0.92f, 0.32f, 0.26f, 0.16f, 0.17f, 0.20f,
            0.82f, 0.63f, 0.49f, 0.12f, 0.12f, 0.13f
        )
        CharacterPreset.TARIQ_MEDIC -> CharacterDetailSpec(
            preset, CharacterHeadgear.BERET, CharacterBackProp.MED_CROSS_PACK,
            false, false, true, false, false,
            0.95f, 0.22f, 0.22f, 0.86f, 0.90f, 0.94f,
            0.86f, 0.68f, 0.55f, 0.20f, 0.16f, 0.12f
        )
        CharacterPreset.YOUSSEF_ENGINEER -> CharacterDetailSpec(
            preset, CharacterHeadgear.ENGINEER_GOGGLES, CharacterBackProp.AMMO_DRUM_PACK,
            true, false, true, true, true,
            0.98f, 0.62f, 0.18f, 0.56f, 0.38f, 0.20f,
            0.80f, 0.62f, 0.48f, 0.22f, 0.15f, 0.10f
        )
        CharacterPreset.RAMI_SNIPER -> CharacterDetailSpec(
            preset, CharacterHeadgear.SNIPER_HOOD, CharacterBackProp.QUIVER_CASE,
            false, true, true, true, false,
            0.78f, 0.68f, 0.44f, 0.44f, 0.38f, 0.28f,
            0.76f, 0.58f, 0.44f, 0.16f, 0.13f, 0.10f
        )
        CharacterPreset.ZAYD_HEAVY -> CharacterDetailSpec(
            preset, CharacterHeadgear.HEAVY_SHIELD_HELM, CharacterBackProp.AMMO_DRUM_PACK,
            true, false, true, true, true,
            0.40f, 0.82f, 0.98f, 0.24f, 0.28f, 0.34f,
            0.74f, 0.56f, 0.43f, 0.12f, 0.11f, 0.10f
        )
        CharacterPreset.HASSAN_DESERT -> CharacterDetailSpec(
            preset, CharacterHeadgear.DESERT_SHEMAGH, CharacterBackProp.TACTICAL_PACK,
            false, true, true, false, false,
            0.94f, 0.72f, 0.36f, 0.54f, 0.36f, 0.22f,
            0.75f, 0.56f, 0.42f, 0.15f, 0.12f, 0.09f
        )
        CharacterPreset.SALMA_SURVIVOR -> CharacterDetailSpec(
            preset, CharacterHeadgear.CAP_VISOR, CharacterBackProp.TACTICAL_PACK,
            false, true, true, true, false,
            0.34f, 0.88f, 0.58f, 0.36f, 0.44f, 0.32f,
            0.88f, 0.70f, 0.58f, 0.22f, 0.15f, 0.11f
        )
        CharacterPreset.NADA_RECON -> CharacterDetailSpec(
            preset, CharacterHeadgear.TACTICAL_HELMET, CharacterBackProp.RADIO_ANTENNA_PACK,
            true, false, true, true, true,
            0.96f, 0.68f, 0.22f, 0.30f, 0.36f, 0.28f,
            0.86f, 0.68f, 0.56f, 0.18f, 0.12f, 0.09f
        )
        CharacterPreset.CYBER_VANGUARD -> CharacterDetailSpec(
            preset, CharacterHeadgear.LAB_VISOR, CharacterBackProp.JET_THRUSTER_PACK,
            true, false, true, true, true,
            0.96f, 0.30f, 0.72f, 0.34f, 0.18f, 0.30f,
            0.90f, 0.73f, 0.62f, 0.28f, 0.14f, 0.26f
        )
        CharacterPreset.AMIRA_SCIENTIST -> CharacterDetailSpec(
            preset, CharacterHeadgear.LAB_VISOR, CharacterBackProp.BIO_TANK,
            false, false, true, false, true,
            0.22f, 0.94f, 0.88f, 0.20f, 0.46f, 0.48f,
            0.89f, 0.72f, 0.60f, 0.16f, 0.12f, 0.10f
        )
        CharacterPreset.RIMA_WINTER -> CharacterDetailSpec(
            preset, CharacterHeadgear.ARCTIC_FUR_HOOD, CharacterBackProp.TACTICAL_PACK,
            false, true, true, true, false,
            0.64f, 0.88f, 1.0f, 0.44f, 0.56f, 0.68f,
            0.92f, 0.76f, 0.66f, 0.32f, 0.28f, 0.24f
        )
        CharacterPreset.DANA_SHADOW -> CharacterDetailSpec(
            preset, CharacterHeadgear.STEALTH_MASK, CharacterBackProp.CAPE_DRAPE,
            true, true, true, true, true,
            0.72f, 0.38f, 1.0f, 0.22f, 0.16f, 0.30f,
            0.86f, 0.69f, 0.58f, 0.12f, 0.10f, 0.16f
        )
        CharacterPreset.YASMIN_CAPTAIN -> CharacterDetailSpec(
            preset, CharacterHeadgear.BERET, CharacterBackProp.CAPE_DRAPE,
            true, true, true, true, false,
            0.98f, 0.80f, 0.28f, 0.50f, 0.18f, 0.22f,
            0.88f, 0.70f, 0.58f, 0.18f, 0.12f, 0.10f
        )
        CharacterPreset.BILAL_PILOT -> CharacterDetailSpec(
            preset, CharacterHeadgear.PILOT_HELMET, CharacterBackProp.JET_THRUSTER_PACK,
            false, true, true, true, true,
            0.98f, 0.78f, 0.22f, 0.32f, 0.40f, 0.30f,
            0.81f, 0.63f, 0.49f, 0.16f, 0.13f, 0.10f
        )
        CharacterPreset.FARAH_BIOCHEM -> CharacterDetailSpec(
            preset, CharacterHeadgear.HAZMAT_DOME, CharacterBackProp.BIO_TANK,
            false, false, true, false, true,
            0.34f, 0.96f, 0.72f, 0.68f, 0.78f, 0.84f,
            0.90f, 0.73f, 0.62f, 0.20f, 0.14f, 0.10f
        )
        CharacterPreset.ADEL_BREACHER -> CharacterDetailSpec(
            preset, CharacterHeadgear.HEAVY_SHIELD_HELM, CharacterBackProp.SHIELD_RIG,
            true, false, true, true, true,
            0.98f, 0.48f, 0.22f, 0.22f, 0.24f, 0.28f,
            0.79f, 0.60f, 0.46f, 0.13f, 0.11f, 0.10f
        )
        CharacterPreset.NOUR_SHARPSHOOTER -> CharacterDetailSpec(
            preset, CharacterHeadgear.SNIPER_HOOD, CharacterBackProp.QUIVER_CASE,
            false, true, true, true, true,
            0.86f, 0.76f, 0.48f, 0.56f, 0.48f, 0.36f,
            0.88f, 0.70f, 0.58f, 0.24f, 0.16f, 0.11f
        )
        CharacterPreset.SAMI_HAZMAT -> CharacterDetailSpec(
            preset, CharacterHeadgear.HAZMAT_DOME, CharacterBackProp.OXYGEN_CANISTER,
            true, false, true, true, true,
            0.96f, 0.88f, 0.20f, 0.82f, 0.70f, 0.18f,
            0.82f, 0.64f, 0.50f, 0.16f, 0.13f, 0.10f
        )
    }
}
