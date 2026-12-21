package com.example.engine

import com.example.game.model.WeaponId

data class DetailedWeaponMesh(
    val body: SimpleMesh,
    val metal: SimpleMesh,
    val emissive: SimpleMesh?,
    val muzzleForwardZ: Float
)

/**
 * Multi-part sculpted 3D weapons built with rounded cylindrical barrels, muzzle brakes,
 * ergonomic grips, magazines, scopes, rails, and glowing optics.
 *
 * Local coordinate convention: +Z = forward (barrel direction), +Y = up, +X = right.
 */
object WeaponMeshLibrary {
    private val cache = mutableMapOf<WeaponId, DetailedWeaponMesh>()

    fun forWeapon(id: WeaponId): DetailedWeaponMesh = cache.getOrPut(id) { build(id) }

    private fun build(id: WeaponId): DetailedWeaponMesh {
        val body = MeshBuilder(1024)
        val metal = MeshBuilder(1024)
        val glow = MeshBuilder(128)

        val muzzleZ = when (id) {
            WeaponId.RED9 -> {
                // Iconic Mauser-style wood grip + frame + cylindrical barrel + front iron sight
                body.addBox(0f, -0.105f, -0.055f, 0.068f, 0.21f, 0.105f, 0.50f, 0.30f, 0.14f)
                body.addBox(0f, -0.01f, 0.115f, 0.072f, 0.068f, 0.135f, 0.44f, 0.26f, 0.13f) // magazine housing
                metal.addBox(0f, 0.03f, 0.055f, 0.088f, 0.108f, 0.28f, 0.30f, 0.33f, 0.36f)
                metal.addOrientedSegment(0f, 0.038f, 0.15f, 0f, 0.038f, 0.43f, 0.032f, 0.028f, 8, 0.22f, 0.24f, 0.27f)
                metal.addBox(0f, 0.085f, 0.405f, 0.026f, 0.048f, 0.032f, 0.72f, 0.74f, 0.76f)
                glow.addBox(0f, 0.095f, 0.41f, 0.020f, 0.020f, 0.018f, 1.0f, 0.85f, 0.25f)
                0.46f
            }
            WeaponId.MAGNUM -> {
                // Heavy revolver with contoured rubber grip, fluted cylindrical drum, ventilated rib & long barrel
                body.addBox(0f, -0.115f, -0.085f, 0.075f, 0.22f, 0.115f, 0.22f, 0.16f, 0.12f)
                metal.addBox(0f, 0.028f, 0.025f, 0.095f, 0.125f, 0.19f, 0.68f, 0.72f, 0.76f)
                metal.addOrientedSegment(0f, 0.025f, -0.03f, 0f, 0.025f, 0.12f, 0.068f, 0.068f, 10, 0.54f, 0.58f, 0.62f)
                metal.addOrientedSegment(0f, 0.048f, 0.11f, 0f, 0.048f, 0.62f, 0.038f, 0.036f, 8, 0.80f, 0.83f, 0.88f)
                metal.addBox(0f, 0.01f, 0.34f, 0.046f, 0.042f, 0.46f, 0.58f, 0.62f, 0.66f) // underlug
                metal.addBox(0f, 0.11f, -0.04f, 0.036f, 0.072f, 0.06f, 0.42f, 0.45f, 0.48f) // hammer
                glow.addBox(0f, 0.10f, 0.59f, 0.024f, 0.024f, 0.022f, 1.0f, 0.30f, 0.18f)
                0.66f
            }
            WeaponId.SHOTGUN -> {
                // Wooden combat stock, steel receiver, twin cylindrical barrels, pump forend
                body.addBox(0f, -0.03f, -0.34f, 0.095f, 0.145f, 0.42f, 0.48f, 0.28f, 0.13f)
                body.addBox(0f, -0.055f, 0.36f, 0.125f, 0.092f, 0.26f, 0.52f, 0.31f, 0.14f) // pump grip
                body.addBox(0f, -0.11f, -0.07f, 0.072f, 0.14f, 0.09f, 0.38f, 0.22f, 0.11f)
                metal.addBox(0f, 0.02f, 0.02f, 0.125f, 0.135f, 0.32f, 0.24f, 0.26f, 0.28f)
                metal.addOrientedSegment(-0.036f, 0.048f, 0.14f, -0.036f, 0.048f, 0.84f, 0.032f, 0.030f, 8, 0.34f, 0.38f, 0.42f)
                metal.addOrientedSegment(0.036f, 0.048f, 0.14f, 0.036f, 0.048f, 0.84f, 0.032f, 0.030f, 8, 0.34f, 0.38f, 0.42f)
                metal.addOrientedSegment(0f, -0.01f, 0.16f, 0f, -0.01f, 0.72f, 0.026f, 0.026f, 8, 0.20f, 0.22f, 0.24f) // mag tube
                metal.addBox(0f, 0.02f, 0.76f, 0.125f, 0.09f, 0.048f, 0.18f, 0.20f, 0.22f) // barrel clamp
                0.88f
            }
            WeaponId.MACHINE_GUN -> {
                // Tactical assault rifle / LMG with ribbed polymer stock, drum mag, handguard, red-dot optic & muzzle brake
                body.addBox(0f, -0.015f, -0.36f, 0.11f, 0.145f, 0.34f, 0.18f, 0.21f, 0.19f)
                body.addBox(0f, -0.115f, -0.08f, 0.07f, 0.18f, 0.095f, 0.16f, 0.18f, 0.17f)
                body.addBox(0f, 0.025f, 0.31f, 0.125f, 0.13f, 0.30f, 0.22f, 0.25f, 0.23f) // vented handguard
                metal.addBox(0f, 0.02f, 0.04f, 0.135f, 0.145f, 0.46f, 0.26f, 0.29f, 0.31f)
                metal.addOrientedSegment(0f, -0.15f, 0.08f, 0f, -0.15f, 0.19f, 0.105f, 0.105f, 10, 0.18f, 0.20f, 0.22f) // drum mag
                metal.addOrientedSegment(0f, 0.032f, 0.44f, 0f, 0.032f, 0.86f, 0.032f, 0.030f, 8, 0.40f, 0.44f, 0.48f)
                metal.addOrientedSegment(0f, 0.032f, 0.84f, 0f, 0.032f, 0.94f, 0.042f, 0.040f, 8, 0.20f, 0.22f, 0.24f) // muzzle brake
                metal.addBox(0f, 0.125f, 0.08f, 0.068f, 0.042f, 0.28f, 0.22f, 0.24f, 0.26f) // picatinny rail
                metal.addOrientedSegment(0f, 0.168f, -0.02f, 0f, 0.168f, 0.16f, 0.048f, 0.048f, 8, 0.16f, 0.18f, 0.20f) // optic housing
                glow.addBox(0f, 0.168f, 0.165f, 0.032f, 0.032f, 0.015f, 0.20f, 0.95f, 0.55f)
                0.96f
            }
            WeaponId.SNIPER -> {
                // Long-range precision rifle with olive chassis, long fluted barrel, suppressor, scope & bipod
                body.addBox(0f, -0.025f, -0.40f, 0.095f, 0.145f, 0.44f, 0.22f, 0.34f, 0.25f)
                body.addBox(0f, 0.008f, 0.10f, 0.108f, 0.122f, 0.56f, 0.20f, 0.30f, 0.22f)
                body.addBox(0f, -0.105f, 0.04f, 0.068f, 0.17f, 0.14f, 0.18f, 0.20f, 0.22f) // detachable mag
                metal.addOrientedSegment(0f, 0.035f, 0.34f, 0f, 0.035f, 1.12f, 0.028f, 0.024f, 8, 0.24f, 0.26f, 0.29f)
                metal.addOrientedSegment(0f, 0.035f, 1.08f, 0f, 0.035f, 1.24f, 0.044f, 0.044f, 8, 0.14f, 0.16f, 0.18f) // suppressor
                metal.addOrientedSegment(0f, 0.155f, -0.10f, 0f, 0.155f, 0.34f, 0.048f, 0.056f, 10, 0.15f, 0.17f, 0.20f) // scope tube
                metal.addBox(0f, 0.102f, -0.02f, 0.055f, 0.055f, 0.06f, 0.22f, 0.24f, 0.26f)
                metal.addBox(0f, 0.102f, 0.20f, 0.055f, 0.055f, 0.06f, 0.22f, 0.24f, 0.26f)
                // Folded/deployed front bipod
                metal.addOrientedSegment(-0.04f, -0.04f, 0.56f, -0.10f, -0.25f, 0.64f, 0.015f, 0.013f, 5, 0.18f, 0.20f, 0.22f)
                metal.addOrientedSegment(0.04f, -0.04f, 0.56f, 0.10f, -0.25f, 0.64f, 0.015f, 0.013f, 5, 0.18f, 0.20f, 0.22f)
                glow.addBox(0f, 0.155f, 0.35f, 0.056f, 0.056f, 0.018f, 0.18f, 0.90f, 1.0f)
                1.26f
            }
            WeaponId.BAZOOKA -> {
                // Heavy cylindrical RPG launcher tube, flared exhaust bell, warhead cone, twin grips & sight
                body.addOrientedSegment(0f, 0.04f, -0.58f, 0f, 0.04f, 0.72f, 0.115f, 0.115f, 12, 0.30f, 0.38f, 0.19f)
                body.addOrientedSegment(0f, 0.04f, -0.74f, 0f, 0.04f, -0.56f, 0.175f, 0.118f, 12, 0.20f, 0.24f, 0.14f) // exhaust flare
                body.addBox(0f, -0.135f, 0.18f, 0.075f, 0.19f, 0.095f, 0.20f, 0.16f, 0.12f)
                body.addBox(0f, -0.125f, 0.48f, 0.068f, 0.16f, 0.085f, 0.20f, 0.16f, 0.12f)
                // Warhead loaded at front
                metal.addOrientedSegment(0f, 0.04f, 0.72f, 0f, 0.04f, 1.04f, 0.118f, 0.032f, 10, 0.86f, 0.24f, 0.18f)
                metal.addOrientedSegment(0f, 0.04f, 0.0f, 0f, 0.04f, 0.08f, 0.13f, 0.13f, 12, 0.86f, 0.70f, 0.20f) // collar band
                metal.addBox(0f, 0.185f, 0.16f, 0.068f, 0.092f, 0.22f, 0.86f, 0.68f, 0.20f) // sight rail
                glow.addBox(0f, 0.21f, 0.275f, 0.038f, 0.038f, 0.02f, 1.0f, 0.75f, 0.18f)
                1.08f
            }
            WeaponId.SMG -> {
                // Compact MP-X style tactical submachine gun with folding stock, curved mag, rail & red-dot optic
                body.addBox(0f, -0.02f, -0.26f, 0.085f, 0.11f, 0.26f, 0.18f, 0.20f, 0.23f)
                body.addBox(0f, -0.105f, -0.06f, 0.062f, 0.165f, 0.088f, 0.15f, 0.17f, 0.19f)
                body.addBox(0f, -0.15f, 0.10f, 0.056f, 0.23f, 0.08f, 0.22f, 0.24f, 0.27f) // extended SMG magazine
                metal.addBox(0f, 0.025f, 0.05f, 0.105f, 0.125f, 0.34f, 0.24f, 0.27f, 0.31f)
                metal.addOrientedSegment(0f, 0.03f, 0.20f, 0f, 0.03f, 0.56f, 0.028f, 0.026f, 8, 0.30f, 0.33f, 0.38f)
                metal.addOrientedSegment(0f, 0.03f, 0.52f, 0f, 0.03f, 0.66f, 0.036f, 0.036f, 8, 0.16f, 0.18f, 0.21f) // suppressor
                metal.addBox(0f, 0.11f, 0.04f, 0.058f, 0.035f, 0.20f, 0.20f, 0.22f, 0.26f)
                glow.addBox(0f, 0.138f, 0.08f, 0.028f, 0.028f, 0.015f, 1.0f, 0.36f, 0.20f)
                0.68f
            }
            WeaponId.ASSAULT_RIFLE -> {
                // Modular M4 tactical carbine with collapsible stock, angled foregrip, curved mag, rail & holographic sight
                body.addBox(0f, -0.018f, -0.34f, 0.092f, 0.13f, 0.30f, 0.20f, 0.22f, 0.24f)
                body.addBox(0f, -0.115f, -0.08f, 0.065f, 0.17f, 0.09f, 0.17f, 0.19f, 0.21f)
                body.addBox(0f, 0.024f, 0.28f, 0.108f, 0.112f, 0.34f, 0.23f, 0.26f, 0.28f) // quad rail handguard
                body.addBox(0f, -0.09f, 0.30f, 0.058f, 0.12f, 0.068f, 0.18f, 0.20f, 0.22f) // vertical foregrip
                metal.addBox(0f, 0.022f, 0.03f, 0.118f, 0.13f, 0.36f, 0.27f, 0.30f, 0.34f)
                metal.addOrientedSegment(0f, -0.14f, 0.10f, 0f, -0.24f, 0.14f, 0.038f, 0.034f, 6, 0.20f, 0.22f, 0.25f) // curved mag
                metal.addOrientedSegment(0f, 0.032f, 0.42f, 0f, 0.032f, 0.88f, 0.028f, 0.026f, 8, 0.36f, 0.39f, 0.44f)
                metal.addOrientedSegment(0f, 0.032f, 0.84f, 0f, 0.032f, 0.92f, 0.036f, 0.034f, 8, 0.20f, 0.22f, 0.25f)
                metal.addBox(0f, 0.115f, 0.06f, 0.062f, 0.038f, 0.28f, 0.20f, 0.22f, 0.25f)
                metal.addBox(0f, 0.155f, 0.02f, 0.072f, 0.068f, 0.11f, 0.16f, 0.18f, 0.20f) // holo optic
                glow.addBox(0f, 0.158f, 0.078f, 0.036f, 0.028f, 0.015f, 0.26f, 0.96f, 0.56f)
                0.94f
            }
            WeaponId.TACTICAL_SHOTGUN -> {
                // Modern black semi-auto tactical shotgun with pistol grip, heat shield, side saddle & reflex sight
                body.addBox(0f, -0.025f, -0.34f, 0.095f, 0.145f, 0.36f, 0.16f, 0.18f, 0.20f)
                body.addBox(0f, -0.115f, -0.09f, 0.072f, 0.17f, 0.095f, 0.14f, 0.16f, 0.18f)
                body.addBox(0f, -0.052f, 0.34f, 0.128f, 0.095f, 0.28f, 0.20f, 0.22f, 0.25f)
                metal.addBox(0f, 0.025f, 0.02f, 0.132f, 0.14f, 0.36f, 0.22f, 0.24f, 0.28f)
                metal.addOrientedSegment(0f, 0.048f, 0.14f, 0f, 0.048f, 0.86f, 0.038f, 0.036f, 10, 0.28f, 0.31f, 0.36f) // heavy barrel
                metal.addOrientedSegment(0f, -0.015f, 0.16f, 0f, -0.015f, 0.78f, 0.030f, 0.030f, 8, 0.18f, 0.20f, 0.22f) // extended mag tube
                metal.addBox(0f, 0.118f, 0.08f, 0.068f, 0.038f, 0.26f, 0.24f, 0.26f, 0.30f) // rail
                metal.addBox(0f, 0.02f, 0.72f, 0.13f, 0.105f, 0.05f, 0.30f, 0.32f, 0.36f)
                glow.addBox(0f, 0.148f, 0.12f, 0.030f, 0.028f, 0.016f, 1.0f, 0.56f, 0.16f)
                0.88f
            }
            WeaponId.PLASMA_RIFLE -> {
                // Futuristic heavy alloy rifle with glowing cyan plasma core tube & carry handle rail
                body.addBox(0f, -0.02f, -0.34f, 0.108f, 0.155f, 0.34f, 0.24f, 0.27f, 0.32f)
                body.addBox(0f, -0.12f, -0.08f, 0.070f, 0.18f, 0.098f, 0.18f, 0.21f, 0.25f)
                body.addBox(0f, -0.06f, 0.30f, 0.088f, 0.12f, 0.28f, 0.22f, 0.25f, 0.30f)
                metal.addBox(0f, 0.028f, 0.08f, 0.145f, 0.155f, 0.56f, 0.34f, 0.39f, 0.46f)
                metal.addBox(0f, 0.155f, 0.08f, 0.088f, 0.055f, 0.38f, 0.28f, 0.32f, 0.38f) // carry handle bridge
                metal.addOrientedSegment(0f, 0.035f, 0.34f, 0f, 0.035f, 0.88f, 0.054f, 0.048f, 10, 0.30f, 0.36f, 0.44f)
                // Signature glowing cyan plasma coil core running along sides & barrel tip
                glow.addOrientedSegment(0f, 0.038f, -0.08f, 0f, 0.038f, 0.32f, 0.082f, 0.082f, 10, 0.16f, 0.90f, 1.0f)
                glow.addOrientedSegment(0f, 0.038f, 0.40f, 0f, 0.038f, 0.84f, 0.044f, 0.040f, 8, 0.22f, 0.95f, 1.0f)
                glow.addBox(0f, 0.16f, 0.28f, 0.048f, 0.032f, 0.025f, 0.25f, 0.98f, 1.0f)
                0.92f
            }
        }

        return DetailedWeaponMesh(
            body = body.build(),
            metal = metal.build(),
            emissive = if (glow.isEmpty) null else glow.build(),
            muzzleForwardZ = muzzleZ
        )
    }
}
