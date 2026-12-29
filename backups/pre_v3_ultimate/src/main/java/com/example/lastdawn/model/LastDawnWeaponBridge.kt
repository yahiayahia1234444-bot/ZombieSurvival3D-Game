package com.example.lastdawn.model

import com.example.engine.Math3D
import com.example.game.model.WeaponCategory
import com.example.game.model.WeaponId

/**
 * Pure bridge between THE LAST DAWN open-world weapons/coordinates and the classic mode's
 * proven 3D engine (`Math3D`, `BundledGlbCatalog`, `WeaponMeshLibrary`, `AssetIcons`,
 * and `CharacterRigAndWeaponAttachment`).
 */
object LastDawnWeaponBridge {

    /** Maps a LastDawn open-world weapon ID to its closest classic [WeaponId] for 3D meshes, icons, and grip calibration. */
    fun toClassicWeaponId(lastDawnId: String): WeaponId = when (lastDawnId) {
        "w_knife" -> WeaponId.RED9
        "w_red9" -> WeaponId.RED9
        "w_mp5" -> WeaponId.MP5_K
        "w_shotgun" -> WeaponId.TACTICAL_SHOTGUN
        "w_ak47" -> WeaponId.AK_47
        "w_awm" -> WeaponId.AWM_ARCTIC
        "w_plasma" -> WeaponId.PLASMA_RIFLE
        "w_bazooka" -> WeaponId.BAZOOKA
        "w_minigun" -> WeaponId.MINIGUN_X
        else -> WeaponId.AK_47
    }

    /** Maps any classic [WeaponId] chosen by the player in the main profile to the matching LastDawn weapon stats slot. */
    fun fromClassicWeaponId(classic: WeaponId): String = when {
        classic == WeaponId.MINIGUN_X || classic == WeaponId.PKM_HEAVY || classic == WeaponId.M249_SAW -> "w_minigun"
        classic == WeaponId.BAZOOKA || classic == WeaponId.GRENADE_LAUNCHER -> "w_bazooka"
        classic == WeaponId.PLASMA_RIFLE || classic == WeaponId.CRYO_BLASTER || classic == WeaponId.TESLA_CARBINE || classic == WeaponId.FLAME_PULSE -> "w_plasma"
        classic.category == WeaponCategory.SNIPER -> "w_awm"
        classic.category == WeaponCategory.SHOTGUN -> "w_shotgun"
        classic.category == WeaponCategory.ASSAULT_RIFLE -> "w_ak47"
        classic.category == WeaponCategory.SMG -> "w_mp5"
        classic.category == WeaponCategory.HEAVY || classic.category == WeaponCategory.MACHINE_GUN -> "w_minigun"
        else -> "w_red9"
    }

    /**
     * Exact mathematical conversion from LastDawn simulation yaw (`fwd = (sin, -cos)`)
     * to classic `Math3D` / GLB / `CharacterRigAndWeaponAttachment` yaw (`fwd = (sin, +cos)`).
     *
     * At `classicYaw = 180f - simYaw`:
     * - `Math3D.forward(classicYaw) = (sin(simYaw), -cos(simYaw))` (identical!)
     * - `Math3D.right(classicYaw)   = (+cos(simYaw), +sin(simYaw))` (identical!)
     */
    fun toClassicYawDeg(simYawDeg: Float): Float = 180f - simYawDeg

    /**
     * Unit 3D aim direction vector in LastDawn world space aligned strictly with the center crosshair
     * and the `Math3D.computeCameraEye` look ray (`pitchDeg > 0` looks UP).
     */
    fun aimDirection(simYawDeg: Float, cameraPitchDeg: Float): FloatArray {
        val classicYaw = toClassicYawDeg(simYawDeg)
        return floatArrayOf(
            Math3D.aimDirX(classicYaw, cameraPitchDeg),
            Math3D.aimDirY(cameraPitchDeg),
            Math3D.aimDirZ(classicYaw, cameraPitchDeg)
        )
    }

    /** Resolves the bundled GLB filename (`models/...`) for either a classic [WeaponId] or fallback LastDawn ID. */
    fun glbPathFor(classicWeapon: WeaponId, lastDawnId: String): String =
        if (lastDawnId == "w_knife") "models/wpn_pistol_red9.glb"
        else com.example.game.model.BundledGlbCatalog.modelPathForWeapon(classicWeapon)
}
