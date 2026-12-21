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
    }

    @DrawableRes
    fun characterPortrait(preset: CharacterPreset): Int = when (preset) {
        CharacterPreset.FARES_TACTICAL -> R.drawable.img_char_boy_1797803489348
        CharacterPreset.SALMA_SURVIVOR -> R.drawable.img_char_girl_1797803488613
        CharacterPreset.KAREEM_SWAT -> R.drawable.ic_item_helmet
        CharacterPreset.NADA_RECON -> R.drawable.ic_item_armor_vest
        CharacterPreset.OMAR_SCOUT -> R.drawable.ic_item_radio
        CharacterPreset.CYBER_VANGUARD -> R.drawable.ic_item_rare_parts
    }
}
