package com.example.ui

import androidx.annotation.DrawableRes
import com.example.R
import com.example.game.model.CharacterPreset
import com.example.game.model.WeaponId

/**
 * Central mapping of game weapons, items, and characters to crisp UI drawable assets.
 * Note: 3D gameplay always renders real OpenGL ES 2.0 3D meshes — these drawables are
 * strictly used for UI icons (Free Fire weapon bar, Shop, Inventory, Character picker).
 */
object AssetIcons {
    @DrawableRes
    fun weapon(id: WeaponId): Int = when (id) {
        WeaponId.RED9 -> R.drawable.ic_wpn_red9
        WeaponId.SMG -> R.drawable.ic_wpn_smg
        WeaponId.SHOTGUN -> R.drawable.ic_wpn_shotgun
        WeaponId.MAGNUM -> R.drawable.ic_wpn_magnum
        WeaponId.ASSAULT_RIFLE -> R.drawable.ic_wpn_rifle
        WeaponId.TACTICAL_SHOTGUN -> R.drawable.ic_wpn_tactical_shotgun
        WeaponId.MACHINE_GUN -> R.drawable.ic_wpn_machine_gun
        WeaponId.SNIPER -> R.drawable.ic_wpn_sniper
        WeaponId.PLASMA_RIFLE -> R.drawable.ic_wpn_plasma
        WeaponId.BAZOOKA -> R.drawable.ic_wpn_bazooka
        WeaponId.DESERT_EAGLE -> R.drawable.ic_wpn_magnum
        WeaponId.GRENADE_LAUNCHER -> R.drawable.ic_wpn_bazooka
        WeaponId.MINIGUN_X, WeaponId.PKM_HEAVY, WeaponId.M249_SAW -> R.drawable.ic_wpn_machine_gun
        else -> when (id.category) {
            com.example.game.model.WeaponCategory.PISTOL -> R.drawable.ic_wpn_red9
            com.example.game.model.WeaponCategory.SMG -> R.drawable.ic_wpn_smg
            com.example.game.model.WeaponCategory.ASSAULT_RIFLE -> R.drawable.ic_wpn_rifle
            com.example.game.model.WeaponCategory.SHOTGUN -> R.drawable.ic_wpn_tactical_shotgun
            com.example.game.model.WeaponCategory.SNIPER -> R.drawable.ic_wpn_sniper
            com.example.game.model.WeaponCategory.HEAVY -> R.drawable.ic_wpn_machine_gun
            com.example.game.model.WeaponCategory.MACHINE_GUN -> R.drawable.ic_wpn_machine_gun
            com.example.game.model.WeaponCategory.SPECIAL -> R.drawable.ic_wpn_plasma
        }
    }

    /**
     * Never returns equipment icons (`ic_item_*`) for characters.
     * Characters are rendered via live 3D `CharacterPreviewSurface` and human `CharacterAvatarBadge`.
     */
    @DrawableRes
    fun characterPortrait(preset: CharacterPreset): Int = when (preset.gender) {
        com.example.game.model.SurvivorGender.GIRL -> R.drawable.img_char_girl_1797803488613
        com.example.game.model.SurvivorGender.BOY -> R.drawable.img_char_boy_1797803489348
    }

    @DrawableRes
    fun equipment(id: com.example.game.model.EquipmentId): Int = when (id.category) {
        com.example.game.model.EquipmentCategory.HELMET -> R.drawable.ic_item_helmet
        com.example.game.model.EquipmentCategory.ARMOR -> R.drawable.ic_item_armor_vest
        com.example.game.model.EquipmentCategory.BACKPACK -> R.drawable.ic_item_backpack
        com.example.game.model.EquipmentCategory.BOOTS -> R.drawable.ic_item_toolbox
        com.example.game.model.EquipmentCategory.MEDKIT -> R.drawable.ic_item_medkit
        com.example.game.model.EquipmentCategory.SURVIVAL -> R.drawable.ic_item_toolbox
        com.example.game.model.EquipmentCategory.EXPLORATION -> R.drawable.ic_item_radio
        com.example.game.model.EquipmentCategory.UTILITY -> R.drawable.ic_item_rare_parts
        com.example.game.model.EquipmentCategory.MISSION -> R.drawable.ic_item_radio
    }
}
