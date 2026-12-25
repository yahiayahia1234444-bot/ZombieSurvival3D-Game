package com.example.engine

import com.example.game.model.CharacterPreset
import com.example.game.model.SurvivorGender
import com.example.game.model.ZombieType

/**
 * Reference-faithful sculpted, anatomical, articulated 3D character & zombie mesh library
 * (High & Low LOD) with optional metallic overlay meshes for spikes, buckles, and hardware.
 *
 * Orientation convention in local space:
 * - +Z = forward (face, chest gear, weapon, toes)
 * - +Y = up (feet at y = 0, hip pivot y = 0.82, shoulder pivot y = 1.48)
 * - +X = character's right side (weapon hand, thigh holster, Salma's knee pad)
 * - -X = character's left side (radio antenna, bandolier upper anchor, Boss boot)
 */
data class HumanoidMeshSet(
    val torso: SimpleMesh,
    val head: SimpleMesh,
    val legLeft: SimpleMesh,
    val legRight: SimpleMesh,
    val armRight: SimpleMesh,
    val armLeft: SimpleMesh,
    val torsoMetal: SimpleMesh? = null,
    val armRightMetal: SimpleMesh? = null,
    val armLeftMetal: SimpleMesh? = null,
    val shoulderOffsetX: Float = 0.34f,
    val shoulderOffsetY: Float = 1.48f,
    val hipOffsetX: Float = 0.14f,
    val hipOffsetY: Float = 0.82f,
    val headOffsetY: Float = 0f,
    val headOffsetZ: Float = 0f
)

object CharacterMeshLibrary {

    // -------------------------------------------------------------------------
    // 1. MALE SURVIVOR (Fares) — Reference Image 1
    // Dark snow-speckled knit beanie, slate-grey speckled tactical hooded jacket,
    // coyote-tan chest rig with 4 mag pouches + shoulder radio, muddy khaki cargo
    // pants, tan right-thigh holster, armored coyote gloves, olive-brown boots.
    // -------------------------------------------------------------------------
    private fun buildMaleSurvivor(highLod: Boolean): HumanoidMeshSet {
        val seg = if (highLod) 10 else 6
        val lat = if (highLod) 6 else 4
        val lon = if (highLod) 9 else 6

        val jR = 0.27f; val jG = 0.29f; val jB = 0.32f          // Slate-grey hooded jacket
        val fleckR = 0.72f; val fleckG = 0.74f; val fleckB = 0.77f // Snow/dust speckles
        val tanR = 0.56f; val tanG = 0.48f; val tanB = 0.37f     // Coyote tan rig & pouches
        val tanDkR = 0.40f; val tanDkG = 0.34f; val tanDkB = 0.26f
        val pantsR = 0.55f; val pantsG = 0.48f; val pantsB = 0.37f // Khaki cargo pants
        val mudR = 0.33f; val mudG = 0.29f; val mudB = 0.22f     // Muddy lower trousers
        val gloveR = 0.60f; val gloveG = 0.52f; val gloveB = 0.41f
        val bootR = 0.29f; val bootG = 0.27f; val bootB = 0.22f
        val soleR = 0.14f; val soleG = 0.13f; val soleB = 0.12f
        val skinR = 0.80f; val skinG = 0.62f; val skinB = 0.50f
        val beanieR = 0.12f; val beanieG = 0.13f; val beanieB = 0.15f

        val torso = MeshBuilder(3072).apply {
            // Pelvis / cargo pants seat + rugged belt
            addTaperedCylinderY(0f, 0.77f, 0f, 0.30f, 0.29f, 0.23f, seg, pantsR, pantsG, pantsB, 1.15f, 0.82f)
            addBox(0f, 0.97f, 0f, 0.65f, 0.085f, 0.46f, tanDkR, tanDkG, tanDkB, 1f)
            // Side belt utility pouches
            addBox(-0.33f, 0.92f, 0.02f, 0.10f, 0.17f, 0.16f, tanR, tanG, tanB, 1f)
            addBox(0.32f, 0.93f, -0.04f, 0.09f, 0.15f, 0.14f, tanR, tanG, tanB, 1f)

            // Slate-grey tactical hooded jacket torso
            addTaperedCylinderY(0f, 0.98f, 0f, 0.29f, 0.39f, 0.62f, seg, jR, jG, jB, 1.12f, 0.74f)
            // Raised dark hood collar folded around back of neck
            addTaperedCylinderY(0f, 1.54f, -0.03f, 0.22f, 0.19f, 0.15f, seg, jR * 0.90f, jG * 0.90f, jB * 0.90f, 1.12f, 0.95f)
            addEllipsoid(0f, 1.58f, -0.17f, 0.22f, 0.13f, 0.12f, 4, 7, jR * 0.86f, jG * 0.86f, jB * 0.88f)

            // Coyote-tan plate carrier front & back + shoulder straps
            addBox(0f, 1.29f, 0.17f, 0.54f, 0.44f, 0.13f, tanR * 0.88f, tanG * 0.88f, tanB * 0.88f, 1f)
            addBox(0f, 1.29f, -0.16f, 0.52f, 0.43f, 0.12f, tanR * 0.86f, tanG * 0.86f, tanB * 0.86f, 1f)
            addOrientedSegment(-0.20f, 1.48f, 0.18f, -0.21f, 1.61f, -0.14f, 0.06f, 0.06f, 6, tanR, tanG, tanB)
            addOrientedSegment(0.20f, 1.48f, 0.18f, 0.21f, 1.61f, -0.14f, 0.06f, 0.06f, 6, tanR, tanG, tanB)

            // Signature 4 vertical front rifle mag pouches + horizontal chest strap
            for (px in listOf(-0.19f, -0.065f, 0.065f, 0.19f)) {
                addBox(px, 1.16f, 0.26f, 0.105f, 0.21f, 0.095f, tanR, tanG, tanB, 1f)
                if (highLod) {
                    addBox(px, 1.24f, 0.28f, 0.105f, 0.055f, 0.07f, tanDkR, tanDkG, tanDkB, 1f)
                }
            }
            addBox(0f, 1.38f, 0.24f, 0.52f, 0.055f, 0.04f, tanDkR, tanDkG, tanDkB, 1f)

            // Walkie-talkie radio pouch on left rib/chest (+X in right-handed local space)
            addBox(0.28f, 1.18f, 0.20f, 0.10f, 0.20f, 0.10f, tanR * 0.92f, tanG * 0.92f, tanB * 0.92f, 1f)
            // Radio mic clipped to left shoulder strap
            addBox(0.20f, 1.48f, 0.23f, 0.075f, 0.09f, 0.055f, 0.18f, 0.19f, 0.20f, 1f)

            // Subtle snow/frost flecks on shoulders & chest for authentic weathered jacket look
            if (highLod) {
                val flecks = listOf(
                    Triple(-0.34f, 1.46f, 0.14f), Triple(0.32f, 1.49f, 0.12f),
                    Triple(-0.16f, 1.56f, 0.14f), Triple(0.26f, 1.34f, 0.22f),
                    Triple(-0.29f, 1.36f, 0.19f), Triple(0.10f, 1.46f, 0.21f)
                )
                for ((fx, fy, fz) in flecks) {
                    addEllipsoid(fx, fy, fz, 0.024f, 0.014f, 0.016f, 2, 4, fleckR, fleckG, fleckB)
                }
            }

            // Compact tactical daypack on back (fits survivor silhouette cleanly)
            addBox(0f, 1.30f, -0.30f, 0.42f, 0.46f, 0.18f, tanDkR, tanDkG, tanDkB, 0.8f)
            if (highLod) {
                addBox(0f, 1.20f, -0.40f, 0.28f, 0.22f, 0.08f, tanR * 0.85f, tanG * 0.85f, tanB * 0.85f, 1f)
            }
            // Rugged neck
            addTaperedCylinderY(0f, 1.60f, 0.01f, 0.105f, 0.095f, 0.16f, seg, skinR, skinG, skinB)
        }.build()

        val torsoMetal = if (highLod) {
            MeshBuilder(512).apply {
                // Radio antenna rising off left shoulder (+X)
                addOrientedSegment(0.28f, 1.28f, 0.20f, 0.25f, 1.63f, 0.16f, 0.013f, 0.008f, 5, 0.16f, 0.17f, 0.19f)
                // Chest rig sternum buckle & clips
                addBox(0f, 1.38f, 0.27f, 0.07f, 0.06f, 0.025f, 0.30f, 0.32f, 0.34f, 1f)
                addBox(0.20f, 1.50f, 0.26f, 0.03f, 0.03f, 0.02f, 0.65f, 0.68f, 0.72f, 1f)
                // Belt buckle
                addBox(0f, 0.97f, 0.24f, 0.10f, 0.07f, 0.03f, 0.42f, 0.44f, 0.46f, 1f)
            }.build()
        } else null

        val head = MeshBuilder(2048).apply {
            addEllipsoid(0f, 1.93f, 0f, 0.175f, 0.215f, 0.195f, lat, lon, skinR, skinG, skinB)
            // Square masculine jaw with subtle stubble tint
            addTaperedCylinderY(0f, 1.72f, 0.03f, 0.10f, 0.15f, 0.15f, seg, skinR * 0.84f, skinG * 0.80f, skinB * 0.78f, 1.05f, 1.08f)
            if (highLod) {
                addBox(0f, 1.91f, 0.195f, 0.048f, 0.085f, 0.055f, skinR * 0.93f, skinG * 0.88f, skinB * 0.84f, 1f)
                addEllipsoid(-0.175f, 1.91f, -0.01f, 0.032f, 0.058f, 0.04f, 3, 5, skinR * 0.90f, skinG * 0.85f, skinB * 0.82f)
                addEllipsoid(0.175f, 1.91f, -0.01f, 0.032f, 0.058f, 0.04f, 3, 5, skinR * 0.90f, skinG * 0.85f, skinB * 0.82f)
                // Stern brow, dark eyes, mouth
                addBox(-0.068f, 1.95f, 0.175f, 0.048f, 0.024f, 0.02f, 0.14f, 0.15f, 0.16f)
                addBox(0.068f, 1.95f, 0.175f, 0.048f, 0.024f, 0.02f, 0.14f, 0.15f, 0.16f)
                addBox(-0.068f, 1.99f, 0.18f, 0.068f, 0.02f, 0.025f, 0.22f, 0.18f, 0.15f)
                addBox(0.068f, 1.99f, 0.18f, 0.068f, 0.02f, 0.025f, 0.22f, 0.18f, 0.15f)
                addBox(0f, 1.81f, 0.175f, 0.085f, 0.018f, 0.02f, 0.52f, 0.34f, 0.30f)
            }
            // Signature dark knit beanie with folded ribbed cuff & slight snow flecks
            addEllipsoid(0f, 2.04f, -0.015f, 0.195f, 0.165f, 0.21f, lat, lon, beanieR, beanieG, beanieB)
            addTaperedCylinderY(0f, 1.98f, -0.01f, 0.195f, 0.198f, 0.095f, seg, beanieR * 1.25f, beanieG * 1.25f, beanieB * 1.28f, 1.0f, 1.06f)
            if (highLod) {
                addEllipsoid(-0.08f, 2.13f, 0.10f, 0.018f, 0.012f, 0.012f, 2, 4, fleckR, fleckG, fleckB)
                addEllipsoid(0.11f, 2.08f, 0.12f, 0.016f, 0.012f, 0.012f, 2, 4, fleckR, fleckG, fleckB)
            }
        }.build()

        // Cargo pants legs; xSign = +1 is RIGHT leg (carries tan drop-leg pistol holster!)
        fun buildLeg(isRight: Boolean): SimpleMesh = MeshBuilder(1280).apply {
            val side = if (isRight) 1f else -1f
            // Khaki cargo thigh
            addTaperedCylinderY(0f, -0.40f, 0f, 0.105f, 0.138f, 0.42f, seg, pantsR, pantsG, pantsB)
            // Side cargo pocket
            addBox(side * 0.13f, -0.27f, 0.02f, 0.065f, 0.20f, 0.16f, pantsR * 0.90f, pantsG * 0.90f, pantsB * 0.90f, 1f)
            // Right-thigh tan pistol holster + leg strap (matching Image 1!)
            if (isRight) {
                addBox(0.165f, -0.16f, 0.03f, 0.085f, 0.28f, 0.13f, tanR, tanG, tanB, 1f)
                addTaperedCylinderY(0f, -0.22f, 0f, 0.126f, 0.126f, 0.045f, seg, tanDkR, tanDkG, tanDkB)
                if (highLod) {
                    addBox(0.16f, -0.02f, 0.02f, 0.06f, 0.09f, 0.09f, 0.18f, 0.19f, 0.20f, 1f) // pistol grip inside holster
                }
            }
            // Muddy knees & lower trouser legs
            addEllipsoid(0f, -0.41f, 0.055f, 0.098f, 0.08f, 0.075f, 3, 6, mudR * 1.15f, mudG * 1.15f, mudB * 1.15f)
            addTaperedCylinderY(0f, -0.71f, 0f, 0.088f, 0.106f, 0.34f, seg, mudR * 1.2f, mudG * 1.2f, mudB * 1.2f)
            // Rugged olive-brown combat boot + chunky sole
            addBox(0f, -0.76f, 0.055f, 0.175f, 0.135f, 0.29f, bootR, bootG, bootB)
            addBox(0f, -0.815f, 0.06f, 0.185f, 0.04f, 0.305f, soleR, soleG, soleB)
            if (highLod) {
                addBox(0f, -0.66f, 0f, 0.165f, 0.12f, 0.165f, bootR * 1.08f, bootG * 1.08f, bootB * 1.08f)
            }
        }.build()

        // Slate-grey jacket sleeves + coyote-tan tactical armored gloves
        fun buildArm(isRight: Boolean): SimpleMesh = MeshBuilder(1024).apply {
            addEllipsoid(0f, 0f, 0f, 0.118f, 0.118f, 0.118f, 4, 7, jR, jG, jB)
            if (highLod && isRight) {
                // Dark tactical sleeve patch on right shoulder
                addBox(0.11f, -0.02f, 0.02f, 0.025f, 0.09f, 0.09f, 0.14f, 0.14f, 0.15f)
            }
            val steps = if (highLod) 3 else 2
            for (s in 0 until steps) {
                val t = s.toFloat() / steps
                addEllipsoid(0f, -0.06f * t, 0.12f * t + 0.06f, 0.09f, 0.09f, 0.105f, 3, 6, jR, jG, jB)
            }
            val endX = if (isRight) 0f else -0.18f
            // Darker sleeve cuff before glove
            addEllipsoid(endX * 0.45f, -0.08f, 0.27f, 0.078f, 0.078f, 0.11f, 3, 6, jR * 0.85f, jG * 0.85f, jB * 0.85f)
            // Coyote-tan tactical glove
            addEllipsoid(endX, -0.08f, 0.41f, 0.072f, 0.066f, 0.085f, 3, 6, gloveR, gloveG, gloveB)
        }.build()

        return HumanoidMeshSet(
            torso = torso,
            head = head,
            legLeft = buildLeg(false),
            legRight = buildLeg(true),
            armRight = buildArm(true),
            armLeft = buildArm(false),
            torsoMetal = torsoMetal
        )
    }

    // -------------------------------------------------------------------------
    // 2. FEMALE SURVIVOR (Salma) — Reference Image 2
    // Shoulder-length wavy brown/dirty-blonde hair, cropped weathered olive-brown
    // bomber jacket with pale grey faux-fur hood collar over white tank top
    // (showing narrow midriff), diagonal olive bandolier with 2 tan mag pouches,
    // distressed blue denim jeans, right drop-leg holster + tan hard knee pad,
    // fingerless olive gloves, tall laced charcoal combat boots.
    // -------------------------------------------------------------------------
    private fun buildFemaleSurvivor(highLod: Boolean): HumanoidMeshSet {
        val seg = if (highLod) 10 else 6
        val lat = if (highLod) 6 else 4
        val lon = if (highLod) 9 else 6

        val jR = 0.34f; val jG = 0.31f; val jB = 0.27f           // Cropped olive-brown jacket
        val cuffR = 0.21f; val cuffG = 0.22f; val cuffB = 0.23f   // Ribbed charcoal trim
        val furR = 0.72f; val furG = 0.73f; val furB = 0.74f      // Fluffy pale grey faux fur collar
        val tankR = 0.84f; val tankG = 0.85f; val tankB = 0.86f   // White/light-grey tank top
        val slingR = 0.36f; val slingG = 0.40f; val slingB = 0.25f // Olive bandolier sling
        val tanR = 0.62f; val tanG = 0.54f; val tanB = 0.39f      // Tan pouches & right knee pad
        val denimR = 0.35f; val denimG = 0.49f; val denimB = 0.62f // Distressed medium-blue jeans
        val denimLtR = 0.52f; val denimLtG = 0.64f; val denimLtB = 0.75f
        val skinR = 0.90f; val skinG = 0.75f; val skinB = 0.67f
        val hairR = 0.47f; val hairG = 0.38f; val hairB = 0.28f   // Medium brown/dirty-blonde hair
        val hairHiR = 0.62f; val hairHiG = 0.52f; val hairHiB = 0.39f
        val beltR = 0.36f; val beltG = 0.22f; val beltB = 0.14f
        val gloveR = 0.25f; val gloveG = 0.28f; val gloveB = 0.23f
        val bootR = 0.29f; val bootG = 0.30f; val bootB = 0.31f

        val torso = MeshBuilder(3584).apply {
            // Fitted jeans hips
            addTaperedCylinderY(0f, 0.77f, 0f, 0.27f, 0.255f, 0.22f, seg, denimR, denimG, denimB, 1.18f, 0.84f)
            // Layered brown leather belt + wide olive tactical utility belt
            addTaperedCylinderY(0f, 0.95f, 0f, 0.265f, 0.265f, 0.065f, seg, beltR, beltG, beltB, 1.19f, 0.86f)
            addTaperedCylinderY(0f, 0.91f, 0f, 0.272f, 0.272f, 0.048f, seg, slingR * 0.85f, slingG * 0.85f, slingB * 0.85f, 1.20f, 0.88f)

            // Narrow white tank top midriff hem peeking under cropped jacket
            addTaperedCylinderY(0f, 1.01f, 0f, 0.21f, 0.215f, 0.13f, seg, tankR, tankG, tankB, 1.10f, 0.76f)

            // Ribbed cropped bomber hem
            addTaperedCylinderY(0f, 1.13f, 0f, 0.22f, 0.23f, 0.075f, seg, cuffR, cuffG, cuffB, 1.12f, 0.78f)
            // Cropped olive-brown jacket shell (open slightly in front revealing tank top)
            addTaperedCylinderY(0f, 1.20f, -0.02f, 0.235f, 0.315f, 0.39f, seg, jR, jG, jB, 1.14f, 0.74f)
            // Exposed light tank top front panel
            addBox(0f, 1.37f, 0.19f, 0.16f, 0.34f, 0.07f, tankR, tankG, tankB, 1f)
            // Slight skin V-neckline above tank top
            addBox(0f, 1.54f, 0.15f, 0.14f, 0.12f, 0.07f, skinR, skinG, skinB, 1f)

            // Signature fluffy pale grey faux-fur hood collar wrapping around BOTH sides of neck
            addEllipsoid(-0.20f, 1.60f, 0.01f, 0.11f, 0.095f, 0.15f, 4, 7, furR, furG, furB)
            addEllipsoid(0.20f, 1.60f, 0.01f, 0.11f, 0.095f, 0.15f, 4, 7, furR, furG, furB)
            addEllipsoid(0f, 1.61f, -0.15f, 0.21f, 0.105f, 0.12f, 4, 7, furR * 0.96f, furG * 0.96f, furB * 0.96f)
            if (highLod) {
                addEllipsoid(-0.18f, 1.62f, 0.10f, 0.07f, 0.075f, 0.08f, 3, 6, furR * 1.04f, furG * 1.04f, furB * 1.04f)
                addEllipsoid(0.18f, 1.62f, 0.10f, 0.07f, 0.075f, 0.08f, 3, 6, furR * 1.04f, furG * 1.04f, furB * 1.04f)
            }

            // Signature diagonal olive bandolier sling from LEFT shoulder (+X) to RIGHT waist (-X)
            addOrientedSegment(0.24f, 1.58f, 0.18f, -0.25f, 1.15f, 0.22f, 0.045f, 0.045f, 6, slingR, slingG, slingB)
            addOrientedSegment(0.24f, 1.58f, -0.16f, -0.25f, 1.15f, -0.17f, 0.042f, 0.042f, 6, slingR * 0.9f, slingG * 0.9f, slingB * 0.9f)
            // Two angled tan mag pouches mounted on front RIGHT ribs (-X)
            addBox(-0.14f, 1.24f, 0.26f, 0.095f, 0.18f, 0.085f, tanR, tanG, tanB, 1f)
            addBox(-0.24f, 1.21f, 0.23f, 0.09f, 0.17f, 0.085f, tanR * 0.94f, tanG * 0.94f, tanB * 0.94f, 1f)
            if (highLod) {
                // Dark round button pin on left shoulder strap (+X)
                addEllipsoid(0.23f, 1.56f, 0.22f, 0.038f, 0.038f, 0.02f, 3, 6, 0.18f, 0.19f, 0.20f)
                // Small purple/silver flare tube tucked beside pouch
                addOrientedSegment(-0.06f, 1.18f, 0.28f, -0.04f, 1.32f, 0.28f, 0.015f, 0.015f, 5, 0.56f, 0.42f, 0.62f)
            }

            // Compact low-profile back pouch
            addBox(0f, 1.30f, -0.25f, 0.30f, 0.34f, 0.12f, tanR * 0.72f, tanG * 0.72f, tanB * 0.72f, 0.8f)
            // Slender neck
            addTaperedCylinderY(0f, 1.58f, 0.01f, 0.088f, 0.080f, 0.18f, seg, skinR, skinG, skinB)
        }.build()

        val torsoMetal = if (highLod) {
            MeshBuilder(384).apply {
                // Belt buckle + sling clip
                addBox(0f, 0.95f, 0.24f, 0.10f, 0.065f, 0.03f, 0.62f, 0.50f, 0.34f, 1f)
                addBox(-0.04f, 1.32f, 0.25f, 0.055f, 0.05f, 0.03f, 0.44f, 0.46f, 0.50f, 1f)
            }.build()
        } else null

        // Sculpted feminine head + wavy shoulder-length medium-brown/dirty-blonde hair
        val head = MeshBuilder(2560).apply {
            addEllipsoid(0f, 1.93f, 0f, 0.165f, 0.205f, 0.182f, lat, lon, skinR, skinG, skinB)
            addTaperedCylinderY(0f, 1.73f, 0.035f, 0.08f, 0.132f, 0.14f, seg, skinR * 0.97f, skinG * 0.96f, skinB * 0.96f, 1f, 1.05f)
            if (highLod) {
                addBox(0f, 1.91f, 0.182f, 0.038f, 0.072f, 0.048f, skinR * 0.95f, skinG * 0.90f, skinB * 0.88f, 1f)
                addBox(-0.062f, 1.95f, 0.162f, 0.048f, 0.025f, 0.02f, 0.16f, 0.14f, 0.12f)
                addBox(0.062f, 1.95f, 0.162f, 0.048f, 0.025f, 0.02f, 0.16f, 0.14f, 0.12f)
                addBox(-0.062f, 1.99f, 0.168f, 0.062f, 0.014f, 0.02f, hairR * 0.72f, hairG * 0.72f, hairB * 0.72f)
                addBox(0.062f, 1.99f, 0.168f, 0.062f, 0.014f, 0.02f, hairR * 0.72f, hairG * 0.72f, hairB * 0.72f)
                addBox(0f, 1.81f, 0.162f, 0.075f, 0.02f, 0.02f, 0.76f, 0.44f, 0.44f) // natural lips
            }
            // Full wavy shoulder-length crown & parted locks framing BOTH cheeks & back (matching Image 2!)
            addEllipsoid(0f, 2.04f, -0.02f, 0.195f, 0.15f, 0.205f, lat, lon, hairR, hairG, hairB)
            // Back hair sheet cascading down to shoulders
            addTaperedCylinderY(0f, 1.66f, -0.10f, 0.20f, 0.185f, 0.36f, seg, hairR * 0.94f, hairG * 0.94f, hairB * 0.94f, 1.08f, 0.60f)
            // Framing wavy side locks left & right
            addOrientedSegment(-0.155f, 2.05f, 0.06f, -0.185f, 1.72f, 0.02f, 0.068f, 0.052f, 6, hairHiR, hairHiG, hairHiB)
            addOrientedSegment(0.155f, 2.05f, 0.06f, 0.185f, 1.72f, 0.02f, 0.068f, 0.052f, 6, hairHiR, hairHiG, hairHiB)
            if (highLod) {
                // Layered parted bangs sweeping outward
                addOrientedSegment(-0.04f, 2.13f, 0.14f, -0.15f, 1.98f, 0.14f, 0.052f, 0.04f, 5, hairHiR, hairHiG, hairHiB)
                addOrientedSegment(0.03f, 2.13f, 0.14f, 0.15f, 1.96f, 0.14f, 0.052f, 0.04f, 5, hairR, hairG, hairB)
                addOrientedSegment(-0.17f, 1.90f, -0.06f, -0.16f, 1.65f, -0.08f, 0.058f, 0.04f, 5, hairR * 0.92f, hairG * 0.92f, hairB * 0.92f)
                addOrientedSegment(0.17f, 1.90f, -0.06f, 0.16f, 1.65f, -0.08f, 0.058f, 0.04f, 5, hairR * 0.92f, hairG * 0.92f, hairB * 0.92f)
            }
        }.build()

        // Distressed blue denim jeans; RIGHT leg (+X) carries drop-leg holster + tan hard-shell knee pad!
        fun buildLeg(isRight: Boolean): SimpleMesh = MeshBuilder(1280).apply {
            addTaperedCylinderY(0f, -0.40f, 0f, 0.088f, 0.122f, 0.42f, seg, denimR, denimG, denimB)
            // Lighter faded denim front thigh & ripped patch showing skin
            addEllipsoid(0f, -0.22f, 0.06f, 0.072f, 0.11f, 0.055f, 3, 5, denimLtR, denimLtG, denimLtB)
            if (highLod) {
                if (!isRight) {
                    // Distressed rip revealing skin on left thigh (Image 2!)
                    addBox(0.01f, -0.28f, 0.095f, 0.075f, 0.055f, 0.02f, skinR, skinG, skinB)
                } else {
                    addBox(-0.01f, -0.19f, 0.105f, 0.055f, 0.03f, 0.02f, skinR, skinG, skinB)
                }
            }
            if (isRight) {
                // Drop-leg holster + dual horizontal dark straps
                addBox(0.145f, -0.15f, 0.02f, 0.078f, 0.24f, 0.12f, cuffR, cuffG, cuffB, 1f)
                addTaperedCylinderY(0f, -0.12f, 0f, 0.118f, 0.118f, 0.038f, seg, cuffR, cuffG, cuffB)
                addTaperedCylinderY(0f, -0.22f, 0f, 0.110f, 0.110f, 0.038f, seg, cuffR, cuffG, cuffB)
                // Signature tan hard-shell right knee pad (Image 2!)
                addEllipsoid(0f, -0.40f, 0.075f, 0.085f, 0.082f, 0.062f, 4, 6, tanR, tanG, tanB)
                if (highLod) {
                    addBox(0f, -0.40f, 0.125f, 0.07f, 0.065f, 0.02f, tanR * 0.85f, tanG * 0.85f, tanB * 0.85f)
                }
            }
            // Tapered blue jean calf into tall laced charcoal boot
            addTaperedCylinderY(0f, -0.58f, 0f, 0.078f, 0.088f, 0.20f, seg, denimR * 0.96f, denimG * 0.96f, denimB * 0.96f)
            // Tall mid-calf laced grey-charcoal combat boot
            addTaperedCylinderY(0f, -0.74f, 0f, 0.075f, 0.090f, 0.21f, seg, bootR, bootG, bootB)
            addBox(0f, -0.77f, 0.05f, 0.155f, 0.125f, 0.265f, bootR, bootG, bootB)
            addBox(0f, -0.82f, 0.055f, 0.165f, 0.035f, 0.28f, 0.14f, 0.14f, 0.15f)
        }.build()

        // 3/4 rolled olive-brown bomber sleeves, bare forearms, fingerless dark olive gloves
        fun buildArm(isRight: Boolean): SimpleMesh = MeshBuilder(1024).apply {
            addEllipsoid(0f, 0f, 0f, 0.096f, 0.096f, 0.096f, 4, 7, jR, jG, jB)
            // Rolled bomber sleeve ending past elbow with charcoal ribbed cuff
            addEllipsoid(0f, -0.03f, 0.10f, 0.078f, 0.078f, 0.11f, 3, 6, jR, jG, jB)
            addEllipsoid(0f, -0.05f, 0.20f, 0.070f, 0.070f, 0.045f, 3, 6, cuffR, cuffG, cuffB)
            // Exposed slender forearm skin
            val endX = if (isRight) 0f else -0.16f
            addEllipsoid(endX * 0.55f, -0.07f, 0.30f, 0.056f, 0.056f, 0.11f, 3, 6, skinR, skinG, skinB)
            // Fingerless dark olive glove + pale fingers peeking out
            addEllipsoid(endX * 0.92f, -0.08f, 0.40f, 0.058f, 0.052f, 0.06f, 3, 6, gloveR, gloveG, gloveB)
            if (highLod) {
                addEllipsoid(endX, -0.08f, 0.455f, 0.048f, 0.042f, 0.035f, 2, 5, skinR, skinG, skinB)
            }
        }.build()

        return HumanoidMeshSet(
            torso = torso,
            head = head,
            legLeft = buildLeg(false),
            legRight = buildLeg(true),
            armRight = buildArm(true),
            armLeft = buildArm(false),
            torsoMetal = torsoMetal,
            shoulderOffsetX = 0.30f,
            shoulderOffsetY = 1.46f,
            hipOffsetX = 0.13f,
            hipOffsetY = 0.82f
        )
    }

    // -------------------------------------------------------------------------
    // 3. NORMAL ZOMBIE (Reference Image 3) + FAST / STRONG / BIOME / GIANT
    // Normal Zombie matches Image 3 closely: gaunt bald skull-like pale head with
    // milky-white cloudy eyes & blood-stained mouth, torn brown button-up overshirt
    // over tattered beige inner shirt exposing gaunt bloody belly/ribs, shredded
    // dark charcoal cargo capris revealing bony mottled legs & BARE DECAYING FEET.
    // -------------------------------------------------------------------------
    private fun buildNormalZombie(highLod: Boolean): HumanoidMeshSet {
        val seg = if (highLod) 9 else 6
        val lat = if (highLod) 6 else 4
        val lon = if (highLod) 8 else 5

        val paleR = 0.64f; val paleG = 0.62f; val paleB = 0.56f      // Weathered olive-grey skin (reduced gore)
        val bruiseR = 0.42f; val bruiseG = 0.40f; val bruiseB = 0.36f
        val goreR = 0.32f; val goreG = 0.24f; val goreB = 0.20f      // Muted dried stain tone
        val shirtR = 0.38f; val shirtG = 0.30f; val shirtB = 0.25f   // Torn brown overshirt
        val innerR = 0.56f; val innerG = 0.50f; val innerB = 0.45f   // Tattered beige inner top
        val pantsR = 0.25f; val pantsG = 0.24f; val pantsB = 0.22f   // Shredded dark capris
        val footR = 0.46f; val footG = 0.40f; val footB = 0.36f      // Bare decaying feet

        val torso = MeshBuilder(2560).apply {
            // Shredded dark charcoal waist & belt
            addTaperedCylinderY(0f, 0.78f, 0f, 0.22f, 0.20f, 0.20f, seg, pantsR, pantsG, pantsB, 1.12f, 0.80f)
            addBox(0f, 0.96f, 0f, 0.46f, 0.055f, 0.34f, 0.15f, 0.14f, 0.13f, 1f)
            // Exposed gaunt pale abdomen with bloody streaks/ribs!
            addTaperedCylinderY(0f, 0.97f, 0.02f, 0.19f, 0.22f, 0.28f, seg, paleR * 0.94f, paleG * 0.90f, paleB * 0.86f, 1.06f, 0.74f)
            addBox(0f, 1.12f, 0.15f, 0.16f, 0.18f, 0.04f, goreR, goreG, goreB)
            // Tattered inner pale-beige crop shirt covering chest
            addTaperedCylinderY(0f, 1.24f, 0.02f, 0.22f, 0.26f, 0.30f, seg, innerR, innerG, innerB, 1.12f, 0.76f)
            // Open torn brown button-up overshirt hanging on LEFT & RIGHT sides + back
            addBox(-0.20f, 1.26f, 0.04f, 0.14f, 0.56f, 0.32f, shirtR, shirtG, shirtB, 0.8f)
            addBox(0.20f, 1.25f, 0.04f, 0.14f, 0.54f, 0.32f, shirtR, shirtG, shirtB, 0.8f)
            addBox(0f, 1.29f, -0.14f, 0.48f, 0.58f, 0.14f, shirtR * 0.92f, shirtG * 0.92f, shirtB * 0.92f, 0.8f)
            if (highLod) {
                // Shredded dangling hem strips on overshirt
                addOrientedSegment(-0.22f, 1.02f, 0.10f, -0.25f, 0.85f, 0.12f, 0.05f, 0.015f, 4, shirtR, shirtG, shirtB)
                addOrientedSegment(0.22f, 1.01f, 0.08f, 0.25f, 0.84f, 0.10f, 0.05f, 0.015f, 4, shirtR, shirtG, shirtB)
                // Dark bloody neck tendons
                addOrientedSegment(-0.04f, 1.54f, 0.10f, -0.04f, 1.72f, 0.10f, 0.018f, 0.015f, 4, goreR, goreG, goreB)
                addOrientedSegment(0.04f, 1.54f, 0.10f, 0.04f, 1.72f, 0.10f, 0.018f, 0.015f, 4, goreR, goreG, goreB)
            }
            // Thin gaunt decaying neck
            addTaperedCylinderY(0f, 1.53f, 0.03f, 0.085f, 0.075f, 0.20f, seg, paleR * 0.88f, paleG * 0.82f, paleB * 0.78f)
        }.build()

        // Completely bald pale skull-like head + hollow dark eye sockets + cloudy white eyes!
        val head = MeshBuilder(1792).apply {
            addEllipsoid(0f, 1.94f, 0.05f, 0.165f, 0.215f, 0.18f, lat, lon, paleR, paleG, paleB)
            // Gaunt cheekbones & sunken dark crimson jaw
            addBox(0f, 1.76f, 0.11f, 0.145f, 0.12f, 0.135f, bruiseR, bruiseG * 0.85f, bruiseB * 0.82f)
            if (highLod) {
                // Hollow recessed dark eye sockets
                addBox(-0.062f, 1.95f, 0.20f, 0.068f, 0.055f, 0.035f, 0.12f, 0.09f, 0.09f)
                addBox(0.062f, 1.95f, 0.20f, 0.068f, 0.055f, 0.035f, 0.12f, 0.09f, 0.09f)
                // Dark nasal cavity
                addBox(0f, 1.88f, 0.21f, 0.035f, 0.045f, 0.025f, 0.14f, 0.08f, 0.08f)
                // Open bloody rotting mouth & decayed teeth
                addBox(0f, 1.79f, 0.19f, 0.105f, 0.055f, 0.03f, 0.18f, 0.04f, 0.04f)
                addBox(0f, 1.81f, 0.20f, 0.082f, 0.018f, 0.02f, 0.78f, 0.74f, 0.62f)
            }
            // Signature milky-white cloudy zombie eyes (Image 3!)
            addBox(-0.062f, 1.95f, 0.222f, 0.040f, 0.032f, 0.02f, 0.94f, 0.95f, 0.90f)
            addBox(0.062f, 1.95f, 0.222f, 0.040f, 0.032f, 0.02f, 0.94f, 0.95f, 0.90f)
        }.build()

        // Shredded dark capris revealing bruised bony knees & BARE decaying feet
        fun buildZombieLeg(isRight: Boolean): SimpleMesh = MeshBuilder(1024).apply {
            addTaperedCylinderY(0f, -0.36f, 0f, 0.082f, 0.105f, 0.38f, seg, pantsR, pantsG, pantsB)
            // Torn fabric patches revealing bruised pale thigh skin
            addEllipsoid(0f, -0.24f, 0.06f, 0.055f, 0.08f, 0.045f, 3, 5, paleR * 0.9f, paleG * 0.86f, paleB * 0.82f)
            // Exposed bony bloody knee
            addEllipsoid(0f, -0.40f, 0.04f, 0.072f, 0.07f, 0.062f, 3, 5, goreR * 1.15f, goreG * 1.3f, goreB * 1.25f)
            if (isRight) {
                // One shin still wrapped in tattered dark cloth strip (asymmetric Image 3 look!)
                addTaperedCylinderY(0f, -0.71f, 0f, 0.064f, 0.078f, 0.31f, seg, paleR * 0.86f, paleG * 0.82f, paleB * 0.78f)
            } else {
                addTaperedCylinderY(0f, -0.58f, 0f, 0.068f, 0.078f, 0.19f, seg, pantsR, pantsG, pantsB)
                addTaperedCylinderY(0f, -0.72f, 0f, 0.062f, 0.068f, 0.16f, seg, bruiseR, bruiseG, bruiseB)
            }
            // Bare decaying foot (no boot!)
            addBox(0f, -0.78f, 0.055f, 0.135f, 0.078f, 0.24f, footR, footG, footB)
        }.build()

        // Torn short brown sleeves, thin mottled arms, long gnarled reddish clawed fingers
        fun buildZombieArm(): SimpleMesh = MeshBuilder(1024).apply {
            addEllipsoid(0f, 0f, 0f, 0.086f, 0.086f, 0.086f, 3, 6, shirtR, shirtG, shirtB)
            addEllipsoid(0f, -0.02f, 0.14f, 0.072f, 0.072f, 0.13f, 3, 6, shirtR, shirtG, shirtB)
            addEllipsoid(0f, -0.04f, 0.36f, 0.055f, 0.055f, 0.19f, 3, 6, paleR * 0.92f, paleG * 0.84f, paleB * 0.78f)
            // Clawed reddish-stained hand + curled fingers
            addEllipsoid(0f, -0.05f, 0.56f, 0.058f, 0.048f, 0.07f, 3, 5, 0.56f, 0.36f, 0.31f)
            if (highLod) {
                for (fx in listOf(-0.04f, -0.012f, 0.016f, 0.042f)) {
                    addOrientedSegment(fx, -0.05f, 0.60f, fx * 1.1f, -0.11f, 0.72f, 0.012f, 0.005f, 4, 0.50f, 0.28f, 0.24f)
                }
            }
        }.build()

        return HumanoidMeshSet(
            torso = torso,
            head = head,
            legLeft = buildZombieLeg(false),
            legRight = buildZombieLeg(true),
            armRight = buildZombieArm(),
            armLeft = buildZombieArm(),
            shoulderOffsetX = 0.28f,
            shoulderOffsetY = 1.46f,
            hipOffsetX = 0.12f,
            hipOffsetY = 0.82f,
            headOffsetZ = 0.06f
        )
    }

    // -------------------------------------------------------------------------
    // 4. BOSS & ENHANCED GIANT BRUTE (Reference Image 4)
    // Towering hunched hyper-muscular brute, tiny hairless fanged head sunk inside
    // heavy iron-brown neck collar/yoke, mottled bloody skin, pale canvas upper-back
    // drape, diagonal brown leather chest strap + double-buckled waist belt, MASSIVE
    // oversized arms wrapped in dirty-white canvas bandage cuffs bristling with
    // long jagged METALLIC BLOOD-STAINED SPIKES, shredded black leg wraps,
    // asymmetric feet (laced brown boot on left, bare clawed toes on right).
    // -------------------------------------------------------------------------
    private fun buildBruteBoss(highLod: Boolean, isBoss: Boolean): HumanoidMeshSet {
        val seg = if (highLod) 10 else 6
        val lat = if (highLod) 6 else 4
        val lon = if (highLod) 9 else 5

        val skinR = if (isBoss) 0.42f else 0.39f
        val skinG = if (isBoss) 0.38f else 0.38f
        val skinB = if (isBoss) 0.34f else 0.35f
        val goreR = 0.28f; val goreG = 0.20f; val goreB = 0.18f      // Subtle weathered battle scars
        val clothR = 0.62f; val clothG = 0.58f; val clothB = 0.52f   // Dirty-white canvas drape & cuffs
        val leatherR = 0.28f; val leatherG = 0.19f; val leatherB = 0.13f
        val wrapR = 0.14f; val wrapG = 0.14f; val wrapB = 0.16f      // Shredded black leg strips
        val bootR = 0.42f; val bootG = 0.29f; val bootB = 0.19f      // Heavy worn brown left boot
        val spikeR = 0.66f; val spikeG = 0.64f; val spikeB = 0.66f   // Jagged metallic wrist spikes

        val torso = MeshBuilder(3584).apply {
            // Thick powerful pelvis / waist + double-buckled leather belt
            addTaperedCylinderY(0f, 0.78f, 0f, 0.34f, 0.33f, 0.24f, seg, wrapR, wrapG, wrapB, 1.18f, 0.86f)
            addTaperedCylinderY(0f, 0.99f, 0f, 0.35f, 0.35f, 0.11f, seg, leatherR, leatherG, leatherB, 1.19f, 0.88f)
            // Enormous V-tapered muscular hunched torso (narrow waist -> colossal chest/traps)
            addTaperedCylinderY(0f, 1.07f, 0.05f, 0.32f, 0.56f, 0.64f, seg, skinR, skinG, skinB, 1.25f, 0.82f)
            // Massive pectoral & shoulder trap muscle masses
            addEllipsoid(-0.24f, 1.48f, 0.26f, 0.26f, 0.18f, 0.18f, 4, 7, skinR * 1.05f, skinG * 1.02f, skinB * 1.0f)
            addEllipsoid(0.24f, 1.48f, 0.26f, 0.26f, 0.18f, 0.18f, 4, 7, skinR * 1.05f, skinG * 1.02f, skinB * 1.0f)
            // Hunched bloody upper back / traps hump (signature gorilla silhouette!)
            addEllipsoid(0f, 1.68f, -0.06f, 0.54f, 0.28f, 0.38f, lat, lon, skinR * 0.96f, skinG * 0.92f, skinB * 0.90f)
            // Tattered dirty-white canvas bib/drape across upper back & shoulders (Image 4!)
            addEllipsoid(0f, 1.72f, -0.14f, 0.44f, 0.22f, 0.32f, 4, 7, clothR, clothG, clothB)
            addOrientedSegment(-0.34f, 1.66f, 0.08f, -0.28f, 1.38f, -0.36f, 0.11f, 0.09f, 5, clothR * 0.9f, clothG * 0.9f, clothB * 0.9f)
            addOrientedSegment(0.34f, 1.66f, 0.08f, 0.28f, 1.38f, -0.36f, 0.11f, 0.09f, 5, clothR * 0.9f, clothG * 0.9f, clothB * 0.9f)

            // Thick dark brown diagonal leather chest harness (+X left shoulder to -X right waist)
            addOrientedSegment(0.46f, 1.74f, 0.14f, -0.32f, 1.12f, 0.28f, 0.068f, 0.068f, 6, leatherR, leatherG, leatherB)
            addOrientedSegment(0.46f, 1.74f, -0.16f, -0.32f, 1.12f, -0.24f, 0.064f, 0.064f, 6, leatherR, leatherG, leatherB)

            // Heavy leather-iron neck collar / yoke framing tiny low-set head (Image 4!)
            addTaperedCylinderY(0f, 1.61f, 0.20f, 0.23f, 0.22f, 0.18f, seg, leatherR * 1.15f, leatherG * 1.10f, leatherB * 1.05f, 1.12f, 1.05f)

            // Bloody chest wounds & dried gore patches
            addEllipsoid(-0.14f, 1.44f, 0.42f, 0.12f, 0.09f, 0.04f, 3, 5, goreR, goreG, goreB)
            addEllipsoid(0.28f, 1.60f, 0.34f, 0.09f, 0.08f, 0.04f, 3, 5, goreR, goreG, goreB)
            if (highLod) {
                addEllipsoid(0.06f, 1.24f, 0.36f, 0.16f, 0.08f, 0.04f, 3, 5, goreR, goreG, goreB)
            }
        }.build()

        val torsoMetal = if (highLod) {
            MeshBuilder(512).apply {
                // Double metal waist belt buckles + harness ring
                addBox(0f, 1.02f, 0.33f, 0.14f, 0.06f, 0.04f, 0.56f, 0.58f, 0.62f, 1f)
                addBox(0f, 1.09f, 0.33f, 0.14f, 0.05f, 0.04f, 0.56f, 0.58f, 0.62f, 1f)
                // Neck yoke metallic rivets
                addBox(-0.19f, 1.70f, 0.35f, 0.04f, 0.04f, 0.04f, 0.52f, 0.52f, 0.54f, 1f)
                addBox(0.19f, 1.70f, 0.35f, 0.04f, 0.04f, 0.04f, 0.52f, 0.52f, 0.54f, 1f)
            }.build()
        } else null

        // Tiny scarred hairless mutated head sunk low inside neck yoke, wide snarling fanged jaw!
        val head = MeshBuilder(1792).apply {
            addEllipsoid(0f, 1.80f, 0.25f, 0.165f, 0.175f, 0.17f, lat, lon, skinR, skinG, skinB)
            // Dried blood scalp patches
            addEllipsoid(0.05f, 1.92f, 0.27f, 0.08f, 0.06f, 0.08f, 3, 5, goreR, goreG, goreB)
            // Heavy snarling protruding lower jaw
            addBox(0f, 1.69f, 0.34f, 0.17f, 0.105f, 0.12f, skinR * 0.85f, skinG * 0.78f, skinB * 0.76f)
            // Wide roaring mouth cavity + jagged yellow fangs!
            addBox(0f, 1.73f, 0.405f, 0.135f, 0.075f, 0.03f, 0.14f, 0.03f, 0.03f)
            if (highLod) {
                for (tx in listOf(-0.048f, -0.018f, 0.018f, 0.048f)) {
                    addOrientedSegment(tx, 1.69f, 0.415f, tx, 1.74f, 0.42f, 0.012f, 0.004f, 4, 0.86f, 0.78f, 0.52f)
                    addOrientedSegment(tx, 1.765f, 0.415f, tx, 1.725f, 0.42f, 0.010f, 0.004f, 4, 0.86f, 0.78f, 0.52f)
                }
            }
            // Fierce tiny glowing yellow-red eyes under furrowed scarred brow
            val er = if (isBoss) 1.0f else 0.96f
            val eg = if (isBoss) 0.42f else 0.78f
            val eb = if (isBoss) 0.18f else 0.24f
            addBox(-0.055f, 1.84f, 0.39f, 0.045f, 0.025f, 0.025f, er, eg, eb)
            addBox(0.055f, 1.84f, 0.39f, 0.045f, 0.025f, 0.025f, er, eg, eb)
        }.build()

        // Thick muscular thighs wrapped in shredded black cloth strips; asymmetric feet (Image 4!)
        fun buildBruteLeg(isRight: Boolean): SimpleMesh = MeshBuilder(1280).apply {
            addTaperedCylinderY(0f, -0.40f, 0f, 0.165f, 0.215f, 0.44f, seg, skinR, skinG, skinB)
            // Crisscrossing shredded black cloth wraps over muscular thigh
            addOrientedSegment(-0.14f, -0.10f, 0.12f, 0.15f, -0.34f, 0.10f, 0.048f, 0.040f, 5, wrapR, wrapG, wrapB)
            addOrientedSegment(0.14f, -0.06f, 0.12f, -0.15f, -0.30f, 0.10f, 0.045f, 0.038f, 5, wrapR, wrapG, wrapB)
            addOrientedSegment(-0.14f, -0.22f, -0.12f, 0.15f, -0.42f, -0.10f, 0.045f, 0.040f, 5, wrapR, wrapG, wrapB)
            addTaperedCylinderY(0f, -0.68f, 0f, 0.125f, 0.155f, 0.32f, seg, skinR * 0.90f, skinG * 0.88f, skinB * 0.86f)
            addTaperedCylinderY(0f, -0.52f, 0f, 0.148f, 0.155f, 0.075f, seg, wrapR, wrapG, wrapB)

            if (!isRight) {
                // LEFT foot (-X): Heavy laced worn brown combat boot (Image 4!)
                addTaperedCylinderY(0f, -0.74f, 0f, 0.125f, 0.140f, 0.22f, seg, bootR, bootG, bootB)
                addBox(0f, -0.77f, 0.06f, 0.25f, 0.15f, 0.36f, bootR, bootG, bootB)
                addBox(0f, -0.825f, 0.065f, 0.265f, 0.045f, 0.38f, 0.18f, 0.14f, 0.11f)
            } else {
                // RIGHT foot (+X): Torn boot ankle cuff + bare bruised clawed giant foot!
                addTaperedCylinderY(0f, -0.70f, 0f, 0.132f, 0.142f, 0.18f, seg, bootR * 0.92f, bootG * 0.92f, bootB * 0.92f)
                addBox(0f, -0.78f, 0.08f, 0.25f, 0.115f, 0.37f, skinR * 0.86f, skinG * 0.82f, skinB * 0.78f)
                if (highLod) {
                    for (tx in listOf(-0.085f, -0.028f, 0.028f, 0.085f)) {
                        addOrientedSegment(tx, -0.79f, 0.24f, tx, -0.82f, 0.33f, 0.022f, 0.01f, 4, goreR * 1.1f, goreG * 1.2f, goreB * 1.1f)
                    }
                }
            }
        }.build()

        // MASSIVE elongated gorilla-like arms + dirty-white canvas bandage cuffs + leather straps!
        fun buildBruteArm(isRight: Boolean): SimpleMesh = MeshBuilder(1792).apply {
            val side = if (isRight) 1f else -1f
            // Colossal deltoid & bicep
            addEllipsoid(0f, 0f, 0f, 0.23f, 0.22f, 0.22f, 4, 7, skinR, skinG, skinB)
            addEllipsoid(side * 0.05f, -0.05f, 0.26f, 0.18f, 0.17f, 0.28f, 4, 7, skinR * 0.96f, skinG * 0.90f, skinB * 0.88f)
            // Leather upper-arm binding band
            addOrientedSegment(side * 0.05f, -0.04f, 0.20f, side * 0.05f, -0.04f, 0.27f, 0.185f, 0.185f, 8, leatherR, leatherG, leatherB)
            // Bloody upper-arm wound
            addEllipsoid(side * 0.18f, -0.02f, 0.28f, 0.06f, 0.08f, 0.12f, 3, 5, goreR, goreG, goreB)

            // Oversized dirty-white canvas bandage gauntlet cuff around huge forearm (Image 4!)
            addOrientedSegment(side * 0.06f, -0.08f, 0.42f, side * 0.08f, -0.14f, 0.92f, 0.21f, 0.255f, seg, clothR, clothG, clothB)
            // Two heavy buckled brown leather straps cinching the bandage cuff
            addOrientedSegment(side * 0.065f, -0.09f, 0.56f, side * 0.068f, -0.10f, 0.63f, 0.245f, 0.245f, 8, leatherR, leatherG, leatherB)
            addOrientedSegment(side * 0.075f, -0.12f, 0.77f, side * 0.078f, -0.13f, 0.84f, 0.265f, 0.265f, 8, leatherR, leatherG, leatherB)

            // Massive bloody clenched fist emerging at end of cuff
            addEllipsoid(side * 0.08f, -0.15f, 0.98f, 0.165f, 0.155f, 0.17f, 4, 6, skinR * 0.88f, skinG * 0.78f, skinB * 0.76f)
            addEllipsoid(side * 0.08f, -0.18f, 1.07f, 0.13f, 0.11f, 0.09f, 3, 5, goreR * 1.1f, goreG * 1.1f, goreB * 1.1f)
        }.build()

        // Signature jagged blood-stained metallic spikes protruding from Boss forearm gauntlets!
        fun buildBruteArmSpikes(isRight: Boolean): SimpleMesh = MeshBuilder(1024).apply {
            val side = if (isRight) 1f else -1f
            // 3 long deadly downward/forward spikes from wrist gauntlet
            addOrientedSegment(side * 0.06f, -0.22f, 0.88f, side * 0.10f, -0.46f, 1.38f, 0.032f, 0.005f, 5, spikeR, spikeG, spikeB)
            addOrientedSegment(side * 0.18f, -0.16f, 0.86f, side * 0.34f, -0.32f, 1.34f, 0.028f, 0.005f, 5, spikeR * 0.94f, spikeG * 0.82f, spikeB * 0.82f)
            addOrientedSegment(-side * 0.04f, -0.16f, 0.88f, -side * 0.16f, -0.30f, 1.32f, 0.026f, 0.004f, 5, spikeR, spikeG, spikeB)
            // Outer radial cuff blades (Image 4 silhouette!)
            addOrientedSegment(side * 0.24f, -0.10f, 0.68f, side * 0.48f, -0.02f, 0.76f, 0.024f, 0.004f, 4, spikeR * 0.9f, spikeG * 0.9f, spikeB * 0.92f)
            addOrientedSegment(side * 0.08f, 0.06f, 0.72f, side * 0.12f, 0.28f, 0.84f, 0.024f, 0.004f, 4, spikeR, spikeG, spikeB)
            if (highLod) {
                addOrientedSegment(side * 0.22f, -0.22f, 0.64f, side * 0.46f, -0.36f, 0.70f, 0.020f, 0.004f, 4, goreR * 1.4f, goreG * 1.3f, goreB * 1.3f)
                // Strap buckles
                addBox(side * 0.28f, -0.10f, 0.60f, 0.05f, 0.06f, 0.06f, 0.62f, 0.62f, 0.65f, 1f)
                addBox(side * 0.30f, -0.13f, 0.80f, 0.05f, 0.06f, 0.06f, 0.62f, 0.62f, 0.65f, 1f)
            }
        }.build()

        return HumanoidMeshSet(
            torso = torso,
            head = head,
            legLeft = buildBruteLeg(false),
            legRight = buildBruteLeg(true),
            armRight = buildBruteArm(true),
            armLeft = buildBruteArm(false),
            torsoMetal = torsoMetal,
            armRightMetal = buildBruteArmSpikes(true),
            armLeftMetal = buildBruteArmSpikes(false),
            shoulderOffsetX = 0.62f,
            shoulderOffsetY = 1.62f,
            hipOffsetX = 0.21f,
            hipOffsetY = 0.84f,
            headOffsetY = -0.02f,
            headOffsetZ = 0.06f
        )
    }

    // Specialized distinct 3D silhouettes for FAST (sprinter) & STRONG (juggernaut) & BIOME
    private fun buildVariantZombie(type: ZombieType, highLod: Boolean): HumanoidMeshSet {
        val seg = if (highLod) 9 else 6
        val lat = if (highLod) 5 else 3
        val lon = if (highLod) 8 else 5

        val (skinR, skinG, skinB) = when (type) {
            ZombieType.FAST -> Triple(0.50f, 0.56f, 0.44f)
            ZombieType.STRONG -> Triple(0.38f, 0.40f, 0.34f)
            ZombieType.BIOME -> Triple(0.28f, 0.50f, 0.46f)
            else -> Triple(0.44f, 0.48f, 0.40f)
        }
        val (shirtR, shirtG, shirtB) = when (type) {
            ZombieType.FAST -> Triple(0.54f, 0.16f, 0.15f)
            ZombieType.STRONG -> Triple(0.24f, 0.22f, 0.19f)
            ZombieType.BIOME -> Triple(0.16f, 0.29f, 0.32f)
            else -> Triple(0.32f, 0.34f, 0.35f)
        }
        val bulk = when (type) {
            ZombieType.FAST -> 0.80f
            ZombieType.STRONG -> 1.32f
            else -> 1.0f
        }
        val headFwd = when (type) {
            ZombieType.FAST -> 0.16f
            ZombieType.STRONG -> 0.08f
            else -> 0.10f
        }

        val torso = MeshBuilder(2560).apply {
            addTaperedCylinderY(0f, 0.78f, 0f, 0.24f * bulk, 0.22f * bulk, 0.22f, seg, 0.16f, 0.18f, 0.20f, 1.1f, 0.82f)
            addTaperedCylinderY(0f, 0.96f, 0.04f, 0.23f * bulk, 0.35f * bulk, 0.62f, seg, shirtR, shirtG, shirtB, 1.15f, 0.78f)
            when (type) {
                ZombieType.FAST -> {
                    // Lean hunched sprinter spine ridge & shredded racing-jacket stripes
                    addBox(-0.14f, 1.28f, 0.12f, 0.06f, 0.44f, 0.06f, 0.86f, 0.84f, 0.78f)
                    addBox(0.14f, 1.28f, 0.12f, 0.06f, 0.44f, 0.06f, 0.86f, 0.84f, 0.78f)
                    addEllipsoid(0f, 1.50f, -0.06f, 0.22f, 0.14f, 0.18f, 4, 6, skinR, skinG, skinB)
                }
                ZombieType.STRONG -> {
                    // Heavy armored shoulder pauldrons, thick ribcage straps & battered chest plate
                    addBox(0f, 1.29f, 0.24f * bulk, 0.56f, 0.38f, 0.12f, 0.32f, 0.30f, 0.28f)
                    addEllipsoid(-0.37f * bulk, 1.56f, 0.04f, 0.22f, 0.19f, 0.22f, 4, 7, 0.28f, 0.26f, 0.24f)
                    addEllipsoid(0.37f * bulk, 1.56f, 0.04f, 0.22f, 0.19f, 0.22f, 4, 7, 0.28f, 0.26f, 0.24f)
                    addOrientedSegment(-0.26f, 1.54f, 0.18f, 0.26f, 1.08f, 0.22f, 0.05f, 0.04f, 5, 0.42f, 0.34f, 0.24f)
                }
                ZombieType.BIOME -> {
                    addTaperedCylinderY(0f, 1.48f, -0.22f, 0.09f, 0.02f, 0.40f, 5, 0.18f, 0.92f, 0.88f)
                    addTaperedCylinderY(0.12f, 1.24f, -0.24f, 0.07f, 0.02f, 0.30f, 5, 0.18f, 0.92f, 0.88f)
                    addTaperedCylinderY(-0.14f, 1.38f, -0.20f, 0.06f, 0.02f, 0.34f, 5, 0.18f, 0.92f, 0.88f)
                }
                else -> addBox(0f, 1.25f, 0.21f * bulk, 0.22f * bulk, 0.22f, 0.06f, 0.42f, 0.18f, 0.18f)
            }
            addTaperedCylinderY(0f, 1.56f, headFwd * 0.6f, 0.11f * bulk, 0.095f * bulk, 0.16f, seg, skinR, skinG, skinB)
        }.build()

        val head = MeshBuilder(1536).apply {
            addEllipsoid(0f, 1.90f, headFwd, 0.18f * bulk, 0.215f * bulk, 0.19f * bulk, lat, lon, skinR, skinG, skinB)
            addBox(0f, 1.74f, headFwd + 0.06f, 0.165f * bulk, 0.11f, 0.145f, skinR * 0.82f, skinG * 0.80f, skinB * 0.78f)
            if (highLod) {
                addBox(0f, 1.79f, headFwd + 0.14f * bulk, 0.12f * bulk, 0.055f, 0.04f, 0.14f, 0.04f, 0.04f)
                addBox(0f, 1.81f, headFwd + 0.15f * bulk, 0.095f * bulk, 0.018f, 0.03f, 0.84f, 0.80f, 0.68f)
                addBox(0f, 1.96f, headFwd + 0.13f * bulk, 0.21f * bulk, 0.04f, 0.06f, skinR * 0.78f, skinG * 0.78f, skinB * 0.76f)
            }
            val (er, eg, eb) = when (type) {
                ZombieType.FAST -> Triple(1.0f, 0.86f, 0.16f)
                ZombieType.BIOME -> Triple(0.14f, 0.96f, 0.96f)
                else -> Triple(0.96f, 0.28f, 0.16f)
            }
            addBox(-0.07f * bulk, 1.92f, headFwd + 0.155f * bulk, 0.055f * bulk, 0.035f * bulk, 0.03f, er, eg, eb)
            addBox(0.07f * bulk, 1.92f, headFwd + 0.155f * bulk, 0.055f * bulk, 0.035f * bulk, 0.03f, er, eg, eb)
        }.build()

        fun buildLeg(): SimpleMesh = MeshBuilder(640).apply {
            addTaperedCylinderY(0f, -0.42f, 0f, 0.09f * bulk, 0.115f * bulk, 0.44f, seg, 0.18f, 0.20f, 0.22f)
            if (type == ZombieType.STRONG) {
                addBox(0f, -0.42f, 0.08f, 0.19f, 0.16f, 0.10f, 0.34f, 0.34f, 0.36f) // iron knee plates
            }
            addTaperedCylinderY(0f, -0.74f, 0f, 0.07f * bulk, 0.09f * bulk, 0.34f, seg, 0.14f, 0.16f, 0.18f)
            addBox(0f, -0.78f, 0.05f, 0.155f * bulk, 0.12f, 0.25f * bulk, 0.12f, 0.11f, 0.10f)
        }.build()

        fun buildArm(): SimpleMesh = MeshBuilder(896).apply {
            addEllipsoid(0f, 0f, 0f, 0.10f * bulk, 0.10f * bulk, 0.10f * bulk, 3, 6, shirtR, shirtG, shirtB)
            addEllipsoid(0f, -0.02f, 0.22f, 0.075f * bulk, 0.075f * bulk, 0.20f, 3, 6, skinR, skinG, skinB)
            addEllipsoid(0f, -0.04f, 0.48f, 0.068f * bulk, 0.068f * bulk, 0.19f, 3, 6, skinR * 0.90f, skinG * 0.88f, skinB * 0.84f)
            if (type == ZombieType.STRONG) {
                addBox(0f, -0.04f, 0.62f, 0.18f, 0.15f, 0.16f, 0.32f, 0.32f, 0.35f) // heavy iron gauntlets
            } else if (highLod) {
                addBox(0f, -0.05f, 0.68f, 0.09f * bulk, 0.04f, 0.10f, 0.34f, 0.18f, 0.16f)
            }
        }.build()

        return HumanoidMeshSet(torso, head, buildLeg(), buildLeg(), buildArm(), buildArm(), headOffsetZ = if (type == ZombieType.FAST) 0.10f else 0.02f)
    }

    // Dedicated EXPLOSIVE (Boomer) Zombie — volatile bloated glowing amber-orange sacs + pressure harness
    private fun buildExplosiveZombie(highLod: Boolean): HumanoidMeshSet {
        val seg = if (highLod) 10 else 6
        val lat = if (highLod) 6 else 4
        val lon = if (highLod) 9 else 5
        val skinR = 0.40f; val skinG = 0.32f; val skinB = 0.28f
        val glowR = 1.0f; val glowG = 0.46f; val glowB = 0.10f
        val coreR = 1.0f; val coreG = 0.82f; val coreB = 0.22f
        val strapR = 0.16f; val strapG = 0.15f; val strapB = 0.16f

        val torso = MeshBuilder(2560).apply {
            addTaperedCylinderY(0f, 0.78f, 0f, 0.30f, 0.29f, 0.22f, seg, 0.20f, 0.18f, 0.18f, 1.15f, 0.90f)
            // Swollen bloated volatile belly & chest
            addEllipsoid(0f, 1.24f, 0.10f, 0.44f, 0.40f, 0.38f, lat, lon, skinR, skinG, skinB)
            // Glowing magma-amber explosive sacs bulging through chest/sides
            addEllipsoid(-0.18f, 1.32f, 0.34f, 0.17f, 0.18f, 0.13f, 4, 6, glowR, glowG, glowB)
            addEllipsoid(0.18f, 1.30f, 0.34f, 0.16f, 0.17f, 0.12f, 4, 6, glowR, glowG, glowB)
            addEllipsoid(0f, 1.14f, 0.39f, 0.16f, 0.14f, 0.11f, 4, 6, coreR, coreG, coreB)
            addEllipsoid(0f, 1.34f, -0.24f, 0.26f, 0.24f, 0.16f, 4, 6, glowR * 0.9f, glowG * 0.85f, glowB * 0.8f)
            // Heavy black pressure-harness straps crisscrossing volatile body
            addOrientedSegment(-0.34f, 1.56f, 0.14f, 0.32f, 1.00f, 0.26f, 0.045f, 0.04f, 5, strapR, strapG, strapB)
            addOrientedSegment(0.34f, 1.56f, 0.14f, -0.32f, 1.00f, 0.26f, 0.045f, 0.04f, 5, strapR, strapG, strapB)
            addTaperedCylinderY(0f, 1.60f, 0.04f, 0.13f, 0.11f, 0.16f, seg, skinR, skinG, skinB)
        }.build()

        val head = MeshBuilder(1280).apply {
            addEllipsoid(0f, 1.94f, 0.06f, 0.19f, 0.20f, 0.19f, lat, lon, skinR, skinG, skinB)
            // Fiery glowing fracture veins & eyes
            addBox(-0.07f, 1.96f, 0.23f, 0.05f, 0.032f, 0.025f, coreR, coreG, coreB)
            addBox(0.07f, 1.96f, 0.23f, 0.05f, 0.032f, 0.025f, coreR, coreG, coreB)
            addBox(0f, 1.82f, 0.22f, 0.13f, 0.065f, 0.04f, glowR, glowG, glowB)
            if (highLod) {
                addBox(-0.12f, 2.04f, 0.14f, 0.05f, 0.04f, 0.04f, glowR, glowG, glowB)
            }
        }.build()

        fun buildLeg(): SimpleMesh = MeshBuilder(512).apply {
            addTaperedCylinderY(0f, -0.40f, 0f, 0.12f, 0.145f, 0.44f, seg, 0.22f, 0.19f, 0.18f)
            addTaperedCylinderY(0f, -0.72f, 0f, 0.10f, 0.115f, 0.34f, seg, skinR * 0.85f, skinG * 0.85f, skinB * 0.85f)
            addBox(0f, -0.78f, 0.05f, 0.17f, 0.11f, 0.26f, strapR, strapG, strapB)
        }.build()

        fun buildArm(): SimpleMesh = MeshBuilder(768).apply {
            addEllipsoid(0f, 0f, 0f, 0.125f, 0.125f, 0.125f, 3, 6, skinR, skinG, skinB)
            addEllipsoid(0f, -0.02f, 0.20f, 0.098f, 0.098f, 0.18f, 3, 6, skinR, skinG, skinB)
            addEllipsoid(0f, -0.04f, 0.44f, 0.088f, 0.088f, 0.16f, 3, 6, glowR * 0.85f, glowG * 0.75f, glowB * 0.6f)
        }.build()

        return HumanoidMeshSet(torso, head, buildLeg(), buildLeg(), buildArm(), buildArm(), shoulderOffsetX = 0.38f, hipOffsetX = 0.16f)
    }

    // -------------------------------------------------------------------------
    // 5. ADDITIONAL PLAYABLE CHARACTERS (SWAT, Recon, Scout)
    // -------------------------------------------------------------------------
    private fun buildSwatMale(highLod: Boolean): HumanoidMeshSet {
        val seg = if (highLod) 10 else 6
        val lat = if (highLod) 6 else 4
        val lon = if (highLod) 9 else 6
        val blkR = 0.16f; val blkG = 0.18f; val blkB = 0.22f
        val armorR = 0.26f; val armorG = 0.29f; val armorB = 0.34f
        val visorR = 0.22f; val visorG = 0.62f; val visorB = 0.86f
        val skinR = 0.78f; val skinG = 0.60f; val skinB = 0.48f

        val torso = MeshBuilder(2560).apply {
            addTaperedCylinderY(0f, 0.77f, 0f, 0.30f, 0.29f, 0.23f, seg, blkR, blkG, blkB, 1.15f, 0.82f)
            addBox(0f, 0.97f, 0f, 0.66f, 0.09f, 0.48f, armorR * 0.85f, armorG * 0.85f, armorB * 0.85f)
            addTaperedCylinderY(0f, 0.98f, 0f, 0.30f, 0.41f, 0.62f, seg, blkR, blkG, blkB, 1.14f, 0.76f)
            // Ballistic plate carrier + shoulder pauldrons
            addBox(0f, 1.29f, 0.18f, 0.56f, 0.46f, 0.15f, armorR, armorG, armorB)
            addBox(0f, 1.29f, -0.18f, 0.54f, 0.45f, 0.14f, armorR, armorG, armorB)
            addEllipsoid(-0.34f, 1.50f, 0f, 0.14f, 0.12f, 0.14f, 4, 6, armorR * 1.05f, armorG * 1.05f, armorB * 1.05f)
            addEllipsoid(0.34f, 1.50f, 0f, 0.14f, 0.12f, 0.14f, 4, 6, armorR * 1.05f, armorG * 1.05f, armorB * 1.05f)
            for (px in listOf(-0.18f, -0.06f, 0.06f, 0.18f)) {
                addBox(px, 1.16f, 0.27f, 0.10f, 0.20f, 0.09f, blkR * 1.15f, blkG * 1.15f, blkB * 1.15f)
            }
            addBox(0f, 1.30f, -0.32f, 0.42f, 0.48f, 0.18f, blkR * 0.95f, blkG * 0.95f, blkB * 0.95f)
            addTaperedCylinderY(0f, 1.60f, 0.01f, 0.11f, 0.10f, 0.16f, seg, blkR, blkG, blkB)
        }.build()

        val torsoMetal = if (highLod) MeshBuilder(384).apply {
            addBox(0f, 1.38f, 0.27f, 0.14f, 0.06f, 0.03f, 0.45f, 0.50f, 0.58f)
            addBox(0f, 0.97f, 0.25f, 0.12f, 0.08f, 0.03f, 0.52f, 0.56f, 0.62f)
            addOrientedSegment(0.28f, 1.30f, -0.22f, 0.28f, 1.72f, -0.24f, 0.014f, 0.008f, 5, 0.42f, 0.46f, 0.50f)
        }.build() else null

        val head = MeshBuilder(1792).apply {
            addEllipsoid(0f, 1.93f, 0f, 0.175f, 0.21f, 0.195f, lat, lon, skinR, skinG, skinB)
            // Balaclava lower face mask
            addTaperedCylinderY(0f, 1.72f, 0.02f, 0.14f, 0.17f, 0.16f, seg, blkR, blkG, blkB)
            // SWAT ballistic helmet + tactical visor goggles
            addEllipsoid(0f, 2.02f, -0.02f, 0.215f, 0.19f, 0.23f, lat, lon, armorR, armorG, armorB)
            addBox(0f, 1.95f, 0.19f, 0.24f, 0.095f, 0.07f, visorR, visorG, visorB)
            if (highLod) {
                addBox(-0.21f, 1.98f, 0.02f, 0.05f, 0.08f, 0.12f, 0.12f, 0.14f, 0.16f)
                addBox(0.21f, 1.98f, 0.02f, 0.05f, 0.08f, 0.12f, 0.12f, 0.14f, 0.16f)
            }
        }.build()

        fun buildLeg(isRight: Boolean): SimpleMesh = MeshBuilder(1024).apply {
            addTaperedCylinderY(0f, -0.40f, 0f, 0.108f, 0.140f, 0.42f, seg, blkR, blkG, blkB)
            addEllipsoid(0f, -0.40f, 0.07f, 0.095f, 0.09f, 0.07f, 3, 6, armorR, armorG, armorB) // hard knee guard
            if (isRight) {
                addBox(0.16f, -0.17f, 0.02f, 0.085f, 0.26f, 0.13f, armorR, armorG, armorB)
            }
            addTaperedCylinderY(0f, -0.71f, 0f, 0.092f, 0.108f, 0.34f, seg, blkR * 0.9f, blkG * 0.9f, blkB * 0.9f)
            addBox(0f, -0.77f, 0.055f, 0.18f, 0.14f, 0.30f, 0.12f, 0.13f, 0.15f)
        }.build()

        fun buildArm(isRight: Boolean): SimpleMesh = MeshBuilder(768).apply {
            addEllipsoid(0f, 0f, 0f, 0.12f, 0.12f, 0.12f, 4, 6, blkR, blkG, blkB)
            addEllipsoid(0f, -0.05f, 0.14f, 0.095f, 0.095f, 0.14f, 3, 6, armorR * 0.92f, armorG * 0.92f, armorB * 0.92f)
            val endX = if (isRight) 0f else -0.18f
            addEllipsoid(endX * 0.5f, -0.08f, 0.28f, 0.08f, 0.08f, 0.11f, 3, 6, blkR, blkG, blkB)
            addEllipsoid(endX, -0.08f, 0.42f, 0.074f, 0.068f, 0.085f, 3, 6, armorR, armorG, armorB)
        }.build()

        return HumanoidMeshSet(torso, head, buildLeg(false), buildLeg(true), buildArm(true), buildArm(false), torsoMetal)
    }

    private fun buildReconFemale(highLod: Boolean): HumanoidMeshSet {
        val seg = if (highLod) 10 else 6
        val lat = if (highLod) 6 else 4
        val lon = if (highLod) 9 else 6
        val grnR = 0.20f; val grnG = 0.36f; val grnB = 0.30f
        val vestR = 0.34f; val vestG = 0.38f; val vestB = 0.28f
        val pantsR = 0.28f; val pantsG = 0.32f; val pantsB = 0.24f
        val skinR = 0.87f; val skinG = 0.72f; val skinB = 0.62f
        val hairR = 0.18f; val hairG = 0.14f; val hairB = 0.12f

        val torso = MeshBuilder(2560).apply {
            addTaperedCylinderY(0f, 0.77f, 0f, 0.265f, 0.25f, 0.22f, seg, pantsR, pantsG, pantsB, 1.16f, 0.84f)
            addTaperedCylinderY(0f, 0.95f, 0f, 0.27f, 0.27f, 0.08f, seg, 0.20f, 0.18f, 0.15f, 1.18f, 0.86f)
            addTaperedCylinderY(0f, 1.05f, 0f, 0.22f, 0.30f, 0.54f, seg, grnR, grnG, grnB, 1.12f, 0.74f)
            // Tactical recon vest + radio pack
            addBox(0f, 1.28f, 0.17f, 0.44f, 0.40f, 0.12f, vestR, vestG, vestB)
            addBox(0f, 1.28f, -0.17f, 0.42f, 0.40f, 0.12f, vestR, vestG, vestB)
            addBox(0f, 1.30f, -0.28f, 0.34f, 0.38f, 0.14f, vestR * 0.8f, vestG * 0.8f, vestB * 0.8f)
            addTaperedCylinderY(0f, 1.58f, 0.01f, 0.088f, 0.082f, 0.18f, seg, skinR, skinG, skinB)
        }.build()

        val head = MeshBuilder(1792).apply {
            addEllipsoid(0f, 1.93f, 0f, 0.165f, 0.205f, 0.185f, lat, lon, skinR, skinG, skinB)
            addTaperedCylinderY(0f, 1.73f, 0.03f, 0.082f, 0.132f, 0.14f, seg, skinR * 0.96f, skinG * 0.94f, skinB * 0.94f)
            // Tactical cap + visor brim + dark ponytail
            addEllipsoid(0f, 2.04f, -0.02f, 0.19f, 0.14f, 0.20f, lat, lon, vestR, vestG, vestB)
            addBox(0f, 2.01f, 0.17f, 0.22f, 0.035f, 0.14f, vestR * 0.9f, vestG * 0.9f, vestB * 0.9f)
            addOrientedSegment(0f, 1.92f, -0.18f, 0f, 1.62f, -0.26f, 0.068f, 0.042f, 6, hairR, hairG, hairB)
            if (highLod) {
                // Tactical goggles resting on cap brim
                addBox(-0.08f, 2.07f, 0.16f, 0.085f, 0.055f, 0.045f, 0.20f, 0.72f, 0.78f)
                addBox(0.08f, 2.07f, 0.16f, 0.085f, 0.055f, 0.045f, 0.20f, 0.72f, 0.78f)
            }
        }.build()

        fun buildLeg(isRight: Boolean): SimpleMesh = MeshBuilder(1024).apply {
            addTaperedCylinderY(0f, -0.40f, 0f, 0.09f, 0.122f, 0.42f, seg, pantsR, pantsG, pantsB)
            if (isRight) {
                addBox(0.145f, -0.16f, 0.02f, 0.078f, 0.24f, 0.12f, 0.18f, 0.20f, 0.18f)
            }
            addEllipsoid(0f, -0.40f, 0.07f, 0.082f, 0.08f, 0.06f, 3, 6, vestR, vestG, vestB)
            addTaperedCylinderY(0f, -0.68f, 0f, 0.076f, 0.088f, 0.30f, seg, pantsR * 0.92f, pantsG * 0.92f, pantsB * 0.92f)
            addBox(0f, -0.77f, 0.05f, 0.16f, 0.13f, 0.27f, 0.20f, 0.20f, 0.19f)
        }.build()

        fun buildArm(isRight: Boolean): SimpleMesh = MeshBuilder(768).apply {
            addEllipsoid(0f, 0f, 0f, 0.098f, 0.098f, 0.098f, 4, 6, grnR, grnG, grnB)
            addEllipsoid(0f, -0.04f, 0.12f, 0.078f, 0.078f, 0.13f, 3, 6, grnR, grnG, grnB)
            val endX = if (isRight) 0f else -0.16f
            addEllipsoid(endX * 0.55f, -0.07f, 0.28f, 0.062f, 0.062f, 0.11f, 3, 6, grnR * 0.85f, grnG * 0.85f, grnB * 0.85f)
            addEllipsoid(endX, -0.08f, 0.40f, 0.060f, 0.054f, 0.068f, 3, 6, 0.22f, 0.22f, 0.20f)
        }.build()

        return HumanoidMeshSet(torso, head, buildLeg(false), buildLeg(true), buildArm(true), buildArm(false), null, null, null, 0.30f, 1.46f, 0.13f, 0.82f)
    }

    // Male 3: OMAR_SCOUT — Special Ops Fighter (Black combat outfit, crimson accents, skull mask, back blade)
    private fun buildScoutMale(highLod: Boolean): HumanoidMeshSet {
        val seg = if (highLod) 10 else 6
        val lat = if (highLod) 6 else 4
        val lon = if (highLod) 9 else 6
        val blkR = 0.12f; val blkG = 0.12f; val blkB = 0.15f
        val charcoalR = 0.20f; val charcoalG = 0.20f; val charcoalB = 0.24f
        val redR = 0.78f; val redG = 0.16f; val redB = 0.18f
        val skinR = 0.82f; val skinG = 0.66f; val skinB = 0.54f
        val hairR = 0.10f; val hairG = 0.09f; val hairB = 0.10f
        val maskWhiteR = 0.90f; val maskWhiteG = 0.90f; val maskWhiteB = 0.88f

        val torso = MeshBuilder(2816).apply {
            addTaperedCylinderY(0f, 0.77f, 0f, 0.29f, 0.28f, 0.23f, seg, blkR, blkG, blkB, 1.14f, 0.82f)
            addBox(0f, 0.97f, 0f, 0.64f, 0.085f, 0.46f, charcoalR, charcoalG, charcoalB)
            addTaperedCylinderY(0f, 0.98f, 0f, 0.29f, 0.39f, 0.62f, seg, blkR, blkG, blkB, 1.14f, 0.75f)
            // Hooded black jacket with crimson chest stripes & armored vest
            addBox(0f, 1.30f, 0.18f, 0.50f, 0.42f, 0.13f, charcoalR, charcoalG, charcoalB)
            addBox(-0.19f, 1.28f, 0.25f, 0.055f, 0.36f, 0.04f, redR, redG, redB)
            addBox(0.19f, 1.28f, 0.25f, 0.055f, 0.36f, 0.04f, redR, redG, redB)
            addTaperedCylinderY(0f, 1.54f, -0.02f, 0.21f, 0.19f, 0.14f, seg, redR * 0.8f, redG * 0.8f, redB * 0.8f, 1.12f, 0.95f)
            // Tactical sheath & blade hilt strapped diagonally across back
            addOrientedSegment(-0.22f, 1.02f, -0.26f, 0.26f, 1.58f, -0.24f, 0.045f, 0.03f, 5, 0.18f, 0.18f, 0.20f)
            addTaperedCylinderY(0f, 1.60f, 0.01f, 0.105f, 0.095f, 0.16f, seg, skinR, skinG, skinB)
        }.build()

        val torsoMetal = if (highLod) MeshBuilder(384).apply {
            // Blade hilt protruding past shoulder + chest buckles
            addOrientedSegment(0.24f, 1.56f, -0.24f, 0.34f, 1.78f, -0.22f, 0.028f, 0.024f, 5, 0.65f, 0.68f, 0.72f)
            addBox(0f, 0.97f, 0.24f, 0.11f, 0.07f, 0.03f, 0.60f, 0.62f, 0.66f)
        }.build() else null

        val head = MeshBuilder(1920).apply {
            addEllipsoid(0f, 1.93f, 0f, 0.172f, 0.212f, 0.19f, lat, lon, skinR, skinG, skinB)
            // Signature black lower face mask with white skull teeth pattern
            addTaperedCylinderY(0f, 1.73f, 0.03f, 0.138f, 0.170f, 0.15f, seg, blkR, blkG, blkB, 1.06f, 1.08f)
            if (highLod) {
                for (tx in listOf(-0.075f, -0.045f, -0.015f, 0.015f, 0.045f, 0.075f)) {
                    addBox(tx, 1.80f, 0.185f, 0.020f, 0.055f, 0.025f, maskWhiteR, maskWhiteG, maskWhiteB)
                }
                // Sharp dark eyes & brows
                addBox(-0.065f, 1.95f, 0.175f, 0.048f, 0.024f, 0.02f, 0.12f, 0.12f, 0.14f)
                addBox(0.065f, 1.95f, 0.175f, 0.048f, 0.024f, 0.02f, 0.12f, 0.12f, 0.14f)
                addBox(-0.065f, 1.99f, 0.18f, 0.068f, 0.02f, 0.025f, hairR, hairG, hairB)
                addBox(0.065f, 1.99f, 0.18f, 0.068f, 0.02f, 0.025f, hairR, hairG, hairB)
            }
            // Swept-back dark textured hair
            addEllipsoid(0f, 2.06f, -0.02f, 0.19f, 0.14f, 0.205f, lat, lon, hairR, hairG, hairB)
            addBox(0f, 2.13f, 0.05f, 0.24f, 0.08f, 0.24f, hairR * 1.15f, hairG * 1.15f, hairB * 1.15f)
        }.build()

        fun buildLeg(isRight: Boolean): SimpleMesh = MeshBuilder(1024).apply {
            addTaperedCylinderY(0f, -0.40f, 0f, 0.104f, 0.136f, 0.42f, seg, blkR, blkG, blkB)
            addBox(if (isRight) 0.13f else -0.13f, -0.25f, 0.02f, 0.06f, 0.18f, 0.14f, redR * 0.85f, redG * 0.85f, redB * 0.85f)
            addEllipsoid(0f, -0.40f, 0.065f, 0.085f, 0.08f, 0.065f, 3, 6, charcoalR, charcoalG, charcoalB)
            addTaperedCylinderY(0f, -0.71f, 0f, 0.09f, 0.106f, 0.34f, seg, blkR * 0.9f, blkG * 0.9f, blkB * 0.9f)
            addBox(0f, -0.77f, 0.055f, 0.175f, 0.135f, 0.295f, charcoalR, charcoalG, charcoalB)
        }.build()

        fun buildArm(isRight: Boolean): SimpleMesh = MeshBuilder(768).apply {
            addEllipsoid(0f, 0f, 0f, 0.118f, 0.118f, 0.118f, 4, 6, blkR, blkG, blkB)
            addEllipsoid(0f, -0.05f, 0.14f, 0.09f, 0.09f, 0.13f, 3, 6, redR * 0.85f, redG * 0.85f, redB * 0.85f)
            val endX = if (isRight) 0f else -0.18f
            addEllipsoid(endX * 0.5f, -0.08f, 0.27f, 0.078f, 0.078f, 0.11f, 3, 6, charcoalR, charcoalG, charcoalB)
            addEllipsoid(endX, -0.08f, 0.41f, 0.07f, 0.064f, 0.082f, 3, 6, blkR, blkG, blkB)
        }.build()

        return HumanoidMeshSet(torso, head, buildLeg(false), buildLeg(true), buildArm(true), buildArm(false), torsoMetal = torsoMetal)
    }

    // -------------------------------------------------------------------------
    // 6. HAZARD ZOMBIE (Yellow Hazmat Suit, Cracked Mask, Glowing Green Tank)
    // -------------------------------------------------------------------------
    private fun buildHazardZombie(highLod: Boolean): HumanoidMeshSet {
        val seg = if (highLod) 9 else 6
        val lat = if (highLod) 6 else 4
        val lon = if (highLod) 8 else 5
        val suitR = 0.86f; val suitG = 0.72f; val suitB = 0.14f
        val trimR = 0.18f; val trimG = 0.20f; val trimB = 0.18f
        val toxicR = 0.28f; val toxicG = 0.98f; val toxicB = 0.34f

        val torso = MeshBuilder(2048).apply {
            addTaperedCylinderY(0f, 0.78f, 0f, 0.26f, 0.24f, 0.22f, seg, suitR * 0.88f, suitG * 0.88f, suitB * 0.88f, 1.14f, 0.84f)
            addTaperedCylinderY(0f, 0.96f, 0.02f, 0.26f, 0.36f, 0.64f, seg, suitR, suitG, suitB, 1.15f, 0.80f)
            addBox(0f, 1.00f, 0f, 0.56f, 0.08f, 0.38f, trimR, trimG, trimB) // waist seal belt
            // Biohazard twin pressurized toxic canisters on back
            addTaperedCylinderY(-0.14f, 1.08f, -0.32f, 0.11f, 0.11f, 0.52f, 8, trimR, trimG, trimB)
            addTaperedCylinderY(0.14f, 1.08f, -0.32f, 0.11f, 0.11f, 0.52f, 8, trimR, trimG, trimB)
            addTaperedCylinderY(-0.14f, 1.24f, -0.33f, 0.118f, 0.118f, 0.18f, 8, toxicR, toxicG, toxicB)
            addTaperedCylinderY(0.14f, 1.24f, -0.33f, 0.118f, 0.118f, 0.18f, 8, toxicR, toxicG, toxicB)
            addTaperedCylinderY(0f, 1.56f, 0.02f, 0.15f, 0.14f, 0.16f, seg, suitR, suitG, suitB)
        }.build()

        val head = MeshBuilder(1536).apply {
            // Hazmat hood enclosing head
            addEllipsoid(0f, 1.93f, 0.02f, 0.21f, 0.23f, 0.21f, lat, lon, suitR, suitG, suitB)
            // Cracked gas-mask face plate & glowing neon-green visor
            addBox(0f, 1.94f, 0.19f, 0.24f, 0.14f, 0.08f, toxicR * 0.92f, toxicG * 0.92f, toxicB * 0.92f)
            addTaperedCylinderY(0f, 1.76f, 0.22f, 0.075f, 0.065f, 0.10f, 8, trimR, trimG, trimB)
            if (highLod) {
                addBox(-0.08f, 1.82f, 0.23f, 0.06f, 0.06f, 0.08f, trimR, trimG, trimB)
                addBox(0.08f, 1.82f, 0.23f, 0.06f, 0.06f, 0.08f, trimR, trimG, trimB)
            }
        }.build()

        fun buildLeg(): SimpleMesh = MeshBuilder(512).apply {
            addTaperedCylinderY(0f, -0.40f, 0f, 0.10f, 0.125f, 0.44f, seg, suitR * 0.92f, suitG * 0.92f, suitB * 0.92f)
            addTaperedCylinderY(0f, -0.72f, 0f, 0.085f, 0.10f, 0.34f, seg, suitR * 0.85f, suitG * 0.85f, suitB * 0.85f)
            addBox(0f, -0.78f, 0.05f, 0.165f, 0.13f, 0.27f, trimR, trimG, trimB)
        }.build()

        fun buildArm(): SimpleMesh = MeshBuilder(768).apply {
            addEllipsoid(0f, 0f, 0f, 0.11f, 0.11f, 0.11f, 3, 6, suitR, suitG, suitB)
            addEllipsoid(0f, -0.02f, 0.20f, 0.085f, 0.085f, 0.19f, 3, 6, suitR * 0.94f, suitG * 0.94f, suitB * 0.94f)
            addEllipsoid(0f, -0.04f, 0.46f, 0.075f, 0.075f, 0.17f, 3, 6, trimR, trimG, trimB)
            addBox(0f, -0.05f, 0.64f, 0.095f, 0.05f, 0.10f, toxicR * 0.85f, toxicG * 0.85f, toxicB * 0.85f)
        }.build()

        return HumanoidMeshSet(torso, head, buildLeg(), buildLeg(), buildArm(), buildArm())
    }

    // -------------------------------------------------------------------------
    // 7. Female 3: CYBER_VANGUARD ("Layla / ليلى") — Weapons Expert
    // Feminine silhouette, black hair with magenta/pink highlighted high ponytail,
    // comms headset, cropped black/magenta tactical jacket, utility rig & holster.
    // -------------------------------------------------------------------------
    private fun buildCyberVanguard(highLod: Boolean): HumanoidMeshSet {
        val seg = if (highLod) 10 else 6
        val lat = if (highLod) 6 else 4
        val lon = if (highLod) 9 else 6
        val jR = 0.14f; val jG = 0.14f; val jB = 0.18f          // Cropped black tactical jacket
        val pinkR = 0.88f; val pinkG = 0.28f; val pinkB = 0.56f // Signature magenta-pink trim & highlights
        val tankR = 0.24f; val tankG = 0.22f; val tankB = 0.27f
        val pantsR = 0.16f; val pantsG = 0.16f; val pantsB = 0.20f
        val skinR = 0.91f; val skinG = 0.77f; val skinB = 0.70f
        val hairR = 0.11f; val hairG = 0.10f; val hairB = 0.13f

        val torso = MeshBuilder(2816).apply {
            // Sculpted feminine hips & waist utility belt
            addTaperedCylinderY(0f, 0.77f, 0f, 0.27f, 0.25f, 0.22f, seg, pantsR, pantsG, pantsB, 1.18f, 0.84f)
            addTaperedCylinderY(0f, 0.94f, 0f, 0.27f, 0.27f, 0.08f, seg, 0.26f, 0.24f, 0.28f, 1.20f, 0.86f)
            // Fitted inner top + harness straps
            addTaperedCylinderY(0f, 1.02f, 0f, 0.21f, 0.23f, 0.20f, seg, tankR, tankG, tankB, 1.10f, 0.76f)
            // Cropped black tactical jacket with pink sleeve/collar accents
            addTaperedCylinderY(0f, 1.22f, -0.02f, 0.23f, 0.31f, 0.38f, seg, jR, jG, jB, 1.14f, 0.74f)
            addBox(0f, 1.38f, 0.19f, 0.15f, 0.32f, 0.06f, tankR, tankG, tankB)
            addBox(-0.18f, 1.38f, 0.22f, 0.045f, 0.30f, 0.04f, pinkR, pinkG, pinkB)
            addBox(0.18f, 1.38f, 0.22f, 0.045f, 0.30f, 0.04f, pinkR, pinkG, pinkB)
            // Headphone band resting around neck
            addTaperedCylinderY(0f, 1.56f, 0.01f, 0.14f, 0.13f, 0.07f, seg, 0.22f, 0.22f, 0.26f, 1.15f, 1.0f)
            // Dual ammo/gadget hip pouches
            addBox(-0.29f, 0.94f, 0.04f, 0.09f, 0.16f, 0.14f, pinkR * 0.65f, pinkG * 0.65f, pinkB * 0.65f)
            addBox(0.29f, 0.94f, -0.02f, 0.09f, 0.16f, 0.14f, 0.26f, 0.26f, 0.30f)
            addTaperedCylinderY(0f, 1.58f, 0.01f, 0.085f, 0.078f, 0.18f, seg, skinR, skinG, skinB)
        }.build()

        val torsoMetal = if (highLod) MeshBuilder(384).apply {
            addBox(0f, 0.94f, 0.25f, 0.11f, 0.06f, 0.03f, 0.66f, 0.68f, 0.72f)
            addBox(-0.13f, 1.55f, 0.09f, 0.06f, 0.08f, 0.07f, 0.56f, 0.58f, 0.64f)
            addBox(0.13f, 1.55f, 0.09f, 0.06f, 0.08f, 0.07f, 0.56f, 0.58f, 0.64f)
        }.build() else null

        val head = MeshBuilder(2304).apply {
            addEllipsoid(0f, 1.93f, 0f, 0.162f, 0.205f, 0.182f, lat, lon, skinR, skinG, skinB)
            addTaperedCylinderY(0f, 1.73f, 0.035f, 0.078f, 0.128f, 0.14f, seg, skinR * 0.97f, skinG * 0.96f, skinB * 0.96f)
            if (highLod) {
                addBox(0f, 1.91f, 0.18f, 0.036f, 0.068f, 0.045f, skinR * 0.95f, skinG * 0.90f, skinB * 0.88f)
                addBox(-0.062f, 1.95f, 0.162f, 0.046f, 0.025f, 0.02f, 0.16f, 0.14f, 0.18f)
                addBox(0.062f, 1.95f, 0.162f, 0.046f, 0.025f, 0.02f, 0.16f, 0.14f, 0.18f)
                addBox(0f, 1.81f, 0.162f, 0.072f, 0.020f, 0.02f, 0.82f, 0.42f, 0.48f)
            }
            // Dark hair crown + side bangs + high ponytail with pink-magenta tips
            addEllipsoid(0f, 2.04f, -0.02f, 0.192f, 0.148f, 0.20f, lat, lon, hairR, hairG, hairB)
            addOrientedSegment(-0.14f, 2.04f, 0.08f, -0.175f, 1.76f, 0.04f, 0.055f, 0.040f, 5, hairR, hairG, hairB)
            addOrientedSegment(0.14f, 2.04f, 0.08f, 0.175f, 1.76f, 0.04f, 0.055f, 0.040f, 5, hairR, hairG, hairB)
            addOrientedSegment(0f, 2.04f, -0.18f, 0.05f, 1.80f, -0.32f, 0.072f, 0.056f, 6, hairR, hairG, hairB)
            addOrientedSegment(0.05f, 1.80f, -0.32f, 0.09f, 1.56f, -0.38f, 0.058f, 0.032f, 6, pinkR, pinkG, pinkB)
        }.build()

        fun buildLeg(isRight: Boolean): SimpleMesh = MeshBuilder(1024).apply {
            addTaperedCylinderY(0f, -0.40f, 0f, 0.088f, 0.120f, 0.42f, seg, pantsR, pantsG, pantsB)
            if (isRight) {
                addBox(0.14f, -0.16f, 0.02f, 0.075f, 0.24f, 0.12f, 0.24f, 0.24f, 0.28f)
            }
            addEllipsoid(0f, -0.40f, 0.07f, 0.078f, 0.075f, 0.055f, 3, 6, pinkR * 0.72f, pinkG * 0.72f, pinkB * 0.72f)
            addTaperedCylinderY(0f, -0.72f, 0f, 0.076f, 0.090f, 0.34f, seg, 0.14f, 0.14f, 0.18f)
            addBox(0f, -0.77f, 0.05f, 0.155f, 0.13f, 0.265f, 0.18f, 0.18f, 0.22f)
        }.build()

        fun buildArm(isRight: Boolean): SimpleMesh = MeshBuilder(768).apply {
            addEllipsoid(0f, 0f, 0f, 0.095f, 0.095f, 0.095f, 4, 6, jR, jG, jB)
            addEllipsoid(0f, -0.04f, 0.12f, 0.076f, 0.076f, 0.13f, 3, 6, jR, jG, jB)
            val endX = if (isRight) 0f else -0.16f
            addEllipsoid(endX * 0.55f, -0.07f, 0.28f, 0.056f, 0.056f, 0.11f, 3, 6, skinR, skinG, skinB)
            addEllipsoid(endX, -0.08f, 0.40f, 0.056f, 0.050f, 0.062f, 3, 6, pinkR * 0.75f, pinkG * 0.75f, pinkB * 0.75f)
        }.build()

        return HumanoidMeshSet(torso, head, buildLeg(false), buildLeg(true), buildArm(true), buildArm(false), torsoMetal = torsoMetal, shoulderOffsetX = 0.29f, shoulderOffsetY = 1.46f, hipOffsetX = 0.13f, hipOffsetY = 0.82f)
    }

    // -------------------------------------------------------------------------
    // 8. ARMORED ZOMBIE (Heavy riot vest & visor helmet, resists body shots)
    // -------------------------------------------------------------------------
    private fun buildArmoredZombie(highLod: Boolean): HumanoidMeshSet {
        val seg = if (highLod) 9 else 6
        val lat = if (highLod) 6 else 4
        val lon = if (highLod) 8 else 5
        val skinR = 0.48f; val skinG = 0.52f; val skinB = 0.46f
        val armorR = 0.22f; val armorG = 0.24f; val armorB = 0.27f
        val steelR = 0.48f; val steelG = 0.52f; val steelB = 0.56f

        val torso = MeshBuilder(2048).apply {
            addTaperedCylinderY(0f, 0.78f, 0f, 0.28f, 0.26f, 0.24f, seg, armorR, armorG, armorB, 1.15f, 0.85f)
            addTaperedCylinderY(0f, 0.98f, 0.02f, 0.28f, 0.40f, 0.64f, seg, armorR, armorG, armorB, 1.18f, 0.84f)
            addBox(0f, 1.32f, 0.20f, 0.58f, 0.44f, 0.16f, steelR, steelG, steelB, 0.5f)
            addBox(0f, 1.32f, -0.20f, 0.54f, 0.42f, 0.14f, steelR * 0.88f, steelG * 0.88f, steelB * 0.88f, 0.5f)
            addTaperedCylinderY(0f, 1.56f, 0.02f, 0.14f, 0.12f, 0.16f, seg, skinR, skinG, skinB)
        }.build()

        val head = MeshBuilder(1280).apply {
            addEllipsoid(0f, 1.94f, 0.03f, 0.18f, 0.21f, 0.19f, lat, lon, skinR, skinG, skinB)
            addEllipsoid(0f, 2.00f, 0.01f, 0.22f, 0.18f, 0.22f, lat, lon, armorR, armorG, armorB)
            addBox(0f, 1.94f, 0.20f, 0.24f, 0.11f, 0.06f, 0.96f, 0.34f, 0.22f) // cracked red-amber visor
        }.build()

        fun buildLeg(): SimpleMesh = MeshBuilder(512).apply {
            addTaperedCylinderY(0f, -0.40f, 0f, 0.11f, 0.135f, 0.44f, seg, armorR, armorG, armorB)
            addBox(0f, -0.40f, 0.07f, 0.16f, 0.16f, 0.10f, steelR, steelG, steelB)
            addTaperedCylinderY(0f, -0.72f, 0f, 0.095f, 0.11f, 0.34f, seg, steelR * 0.78f, steelG * 0.78f, steelB * 0.78f)
            addBox(0f, -0.78f, 0.06f, 0.18f, 0.14f, 0.29f, armorR, armorG, armorB)
        }.build()

        fun buildArm(): SimpleMesh = MeshBuilder(768).apply {
            addEllipsoid(0f, 0f, 0f, 0.13f, 0.13f, 0.13f, 3, 6, steelR, steelG, steelB)
            addEllipsoid(0f, -0.02f, 0.22f, 0.095f, 0.095f, 0.20f, 3, 6, armorR, armorG, armorB)
            addEllipsoid(0f, -0.04f, 0.46f, 0.085f, 0.085f, 0.18f, 3, 6, steelR, steelG, steelB)
        }.build()

        return HumanoidMeshSet(torso, head, buildLeg(), buildLeg(), buildArm(), buildArm(), shoulderOffsetX = 0.33f)
    }

    // -------------------------------------------------------------------------
    // 9. MUTANT ZOMBIE (Hunched emerald bio-mutant with glowing dorsal spines)
    // -------------------------------------------------------------------------
    private fun buildMutantZombie(highLod: Boolean): HumanoidMeshSet {
        val seg = if (highLod) 9 else 6
        val lat = if (highLod) 6 else 4
        val lon = if (highLod) 8 else 5
        val skinR = 0.24f; val skinG = 0.38f; val skinB = 0.28f
        val glowR = 0.26f; val glowG = 0.96f; val glowB = 0.48f

        val torso = MeshBuilder(2048).apply {
            addTaperedCylinderY(0f, 0.78f, 0f, 0.22f, 0.21f, 0.22f, seg, 0.16f, 0.18f, 0.18f, 1.1f, 0.8f)
            addTaperedCylinderY(0f, 0.98f, 0.06f, 0.22f, 0.38f, 0.62f, seg, skinR, skinG, skinB, 1.2f, 0.78f)
            // Glowing jagged bio-spines running down back
            for (i in 0 until if (highLod) 4 else 2) {
                val py = 1.12f + i * 0.15f
                addOrientedSegment(0f, py, -0.14f, 0f, py + 0.16f, -0.34f, 0.055f, 0.015f, 4, glowR, glowG, glowB)
            }
            addEllipsoid(0.24f, 1.48f, 0.04f, 0.18f, 0.16f, 0.18f, 4, 6, skinR * 1.15f, skinG * 1.15f, skinB)
        }.build()

        val head = MeshBuilder(1280).apply {
            addEllipsoid(0f, 1.88f, 0.10f, 0.17f, 0.20f, 0.19f, lat, lon, skinR, skinG, skinB)
            addBox(-0.065f, 1.92f, 0.25f, 0.045f, 0.03f, 0.025f, glowR, glowG, glowB)
            addBox(0.065f, 1.92f, 0.25f, 0.045f, 0.03f, 0.025f, glowR, glowG, glowB)
        }.build()

        fun buildLeg(): SimpleMesh = MeshBuilder(512).apply {
            addTaperedCylinderY(0f, -0.40f, 0f, 0.09f, 0.12f, 0.42f, seg, skinR, skinG, skinB)
            addTaperedCylinderY(0f, -0.72f, 0f, 0.07f, 0.09f, 0.34f, seg, skinR * 0.85f, skinG * 0.85f, skinB * 0.85f)
            addBox(0f, -0.78f, 0.06f, 0.15f, 0.09f, 0.28f, glowR * 0.55f, glowG * 0.65f, glowB * 0.55f)
        }.build()

        fun buildArm(): SimpleMesh = MeshBuilder(768).apply {
            addEllipsoid(0f, 0f, 0f, 0.11f, 0.11f, 0.11f, 3, 6, skinR, skinG, skinB)
            addEllipsoid(0f, -0.02f, 0.24f, 0.075f, 0.075f, 0.22f, 3, 6, skinR * 0.92f, skinG * 0.92f, skinB * 0.92f)
            addEllipsoid(0f, -0.04f, 0.52f, 0.08f, 0.07f, 0.18f, 3, 6, glowR * 0.8f, glowG * 0.85f, glowB * 0.7f)
        }.build()

        return HumanoidMeshSet(torso, head, buildLeg(), buildLeg(), buildArm(), buildArm(), shoulderOffsetX = 0.31f)
    }

    // -------------------------------------------------------------------------
    // 10. RANGED SPITTER ZOMBIE (Lean purple-teal silhouette with acid sac)
    // -------------------------------------------------------------------------
    private fun buildRangedZombie(highLod: Boolean): HumanoidMeshSet {
        val seg = if (highLod) 9 else 6
        val lat = if (highLod) 6 else 4
        val lon = if (highLod) 8 else 5
        val bodyR = 0.36f; val bodyG = 0.32f; val bodyB = 0.44f
        val acidR = 0.56f; val acidG = 0.98f; val acidB = 0.18f

        val torso = MeshBuilder(2048).apply {
            addTaperedCylinderY(0f, 0.78f, 0f, 0.20f, 0.20f, 0.20f, seg, bodyR * 0.8f, bodyG * 0.8f, bodyB * 0.8f)
            addTaperedCylinderY(0f, 0.96f, 0.03f, 0.21f, 0.29f, 0.58f, seg, bodyR, bodyG, bodyB)
            // Glowing translucent acid throat/chest sac
            addEllipsoid(0f, 1.38f, 0.19f, 0.18f, 0.20f, 0.14f, 4, 6, acidR, acidG, acidB)
            addTaperedCylinderY(0f, 1.54f, 0.05f, 0.10f, 0.09f, 0.18f, seg, acidR * 0.8f, acidG * 0.8f, acidB * 0.8f)
        }.build()

        val head = MeshBuilder(1280).apply {
            addEllipsoid(0f, 1.92f, 0.08f, 0.16f, 0.20f, 0.18f, lat, lon, bodyR, bodyG, bodyB)
            addBox(0f, 1.79f, 0.22f, 0.14f, 0.09f, 0.05f, acidR, acidG, acidB) // glowing spitter jaw
            addBox(-0.055f, 1.96f, 0.23f, 0.04f, 0.03f, 0.02f, acidR, acidG, acidB)
            addBox(0.055f, 1.96f, 0.23f, 0.04f, 0.03f, 0.02f, acidR, acidG, acidB)
        }.build()

        fun buildLeg(): SimpleMesh = MeshBuilder(512).apply {
            addTaperedCylinderY(0f, -0.40f, 0f, 0.075f, 0.095f, 0.42f, seg, bodyR, bodyG, bodyB)
            addTaperedCylinderY(0f, -0.72f, 0f, 0.06f, 0.075f, 0.34f, seg, bodyR * 0.85f, bodyG * 0.85f, bodyB * 0.85f)
            addBox(0f, -0.78f, 0.05f, 0.13f, 0.08f, 0.23f, bodyR * 0.7f, bodyG * 0.7f, bodyB * 0.7f)
        }.build()

        fun buildArm(): SimpleMesh = MeshBuilder(768).apply {
            addEllipsoid(0f, 0f, 0f, 0.085f, 0.085f, 0.085f, 3, 6, bodyR, bodyG, bodyB)
            addEllipsoid(0f, -0.02f, 0.20f, 0.065f, 0.065f, 0.18f, 3, 6, bodyR * 0.9f, bodyG * 0.9f, bodyB * 0.9f)
            addEllipsoid(0f, -0.04f, 0.44f, 0.055f, 0.055f, 0.15f, 3, 6, acidR * 0.7f, acidG * 0.75f, acidB * 0.5f)
        }.build()

        return HumanoidMeshSet(torso, head, buildLeg(), buildLeg(), buildArm(), buildArm(), shoulderOffsetX = 0.25f)
    }

    // -------------------------------------------------------------------------
    // 11. SPECIALIZED HEROES (9 Additional Distinct 3D Sculpted Survivors -> 15 Total)
    // Unique silhouette headgear (helm/hood/beret/goggles/mask), armor, pack & palette
    // -------------------------------------------------------------------------
    private data class HeroStyle(
        val isFemale: Boolean,
        val jacket: FloatArray,
        val vest: FloatArray,
        val accent: FloatArray,
        val pants: FloatArray,
        val skin: FloatArray,
        val hairOrHelm: FloatArray,
        val headgear: String, // HELMET, HOOD, BERET, GOGGLES, MASK, BEANIE
        val bulk: Float = 1.0f
    )

    private fun buildCustomHero(preset: CharacterPreset, highLod: Boolean): HumanoidMeshSet {
        val st = when (preset) {
            CharacterPreset.TARIQ_MEDIC -> HeroStyle(
                false, floatArrayOf(0.84f, 0.87f, 0.90f), floatArrayOf(0.24f, 0.30f, 0.36f),
                floatArrayOf(0.86f, 0.16f, 0.18f), floatArrayOf(0.22f, 0.25f, 0.29f),
                floatArrayOf(0.82f, 0.64f, 0.52f), floatArrayOf(0.18f, 0.20f, 0.24f), "VISOR", 1.0f
            )
            CharacterPreset.YOUSSEF_ENGINEER -> HeroStyle(
                false, floatArrayOf(0.68f, 0.42f, 0.16f), floatArrayOf(0.22f, 0.22f, 0.24f),
                floatArrayOf(0.96f, 0.72f, 0.14f), floatArrayOf(0.24f, 0.25f, 0.28f),
                floatArrayOf(0.76f, 0.56f, 0.44f), floatArrayOf(0.90f, 0.62f, 0.10f), "GOGGLES", 1.06f
            )
            CharacterPreset.RAMI_SNIPER -> HeroStyle(
                false, floatArrayOf(0.56f, 0.48f, 0.34f), floatArrayOf(0.36f, 0.32f, 0.22f),
                floatArrayOf(0.28f, 0.64f, 0.48f), floatArrayOf(0.42f, 0.36f, 0.26f),
                floatArrayOf(0.78f, 0.60f, 0.48f), floatArrayOf(0.46f, 0.40f, 0.28f), "HOOD", 0.98f
            )
            CharacterPreset.ZAYD_HEAVY -> HeroStyle(
                false, floatArrayOf(0.24f, 0.28f, 0.34f), floatArrayOf(0.14f, 0.16f, 0.20f),
                floatArrayOf(0.95f, 0.52f, 0.12f), floatArrayOf(0.18f, 0.20f, 0.24f),
                floatArrayOf(0.74f, 0.54f, 0.42f), floatArrayOf(0.18f, 0.22f, 0.26f), "HELMET", 1.18f
            )
            CharacterPreset.HASSAN_DESERT -> HeroStyle(
                false, floatArrayOf(0.52f, 0.32f, 0.20f), floatArrayOf(0.68f, 0.54f, 0.36f),
                floatArrayOf(0.88f, 0.26f, 0.22f), floatArrayOf(0.38f, 0.30f, 0.22f),
                floatArrayOf(0.75f, 0.56f, 0.44f), floatArrayOf(0.82f, 0.74f, 0.62f), "HOOD", 1.02f
            )
            CharacterPreset.AMIRA_SCIENTIST -> HeroStyle(
                true, floatArrayOf(0.18f, 0.54f, 0.56f), floatArrayOf(0.86f, 0.90f, 0.92f),
                floatArrayOf(0.18f, 0.92f, 0.84f), floatArrayOf(0.22f, 0.26f, 0.30f),
                floatArrayOf(0.86f, 0.70f, 0.58f), floatArrayOf(0.22f, 0.16f, 0.12f), "MASK", 0.92f
            )
            CharacterPreset.RIMA_WINTER -> HeroStyle(
                true, floatArrayOf(0.82f, 0.88f, 0.94f), floatArrayOf(0.30f, 0.46f, 0.58f),
                floatArrayOf(0.22f, 0.84f, 0.98f), floatArrayOf(0.26f, 0.32f, 0.38f),
                floatArrayOf(0.90f, 0.76f, 0.66f), floatArrayOf(0.72f, 0.78f, 0.86f), "GOGGLES", 0.94f
            )
            CharacterPreset.DANA_SHADOW -> HeroStyle(
                true, floatArrayOf(0.12f, 0.10f, 0.16f), floatArrayOf(0.22f, 0.14f, 0.30f),
                floatArrayOf(0.74f, 0.24f, 0.98f), floatArrayOf(0.10f, 0.09f, 0.14f),
                floatArrayOf(0.84f, 0.66f, 0.58f), floatArrayOf(0.14f, 0.10f, 0.18f), "HOOD", 0.90f
            )
            CharacterPreset.BILAL_PILOT -> HeroStyle(
                false, floatArrayOf(0.28f, 0.36f, 0.26f), floatArrayOf(0.18f, 0.20f, 0.18f),
                floatArrayOf(0.95f, 0.72f, 0.18f), floatArrayOf(0.20f, 0.22f, 0.20f),
                floatArrayOf(0.80f, 0.62f, 0.48f), floatArrayOf(0.18f, 0.16f, 0.14f), "GOGGLES", 1.04f
            )
            CharacterPreset.FARAH_BIOCHEM -> HeroStyle(
                true, floatArrayOf(0.70f, 0.78f, 0.84f), floatArrayOf(0.24f, 0.50f, 0.56f),
                floatArrayOf(0.18f, 0.90f, 0.82f), floatArrayOf(0.22f, 0.26f, 0.30f),
                floatArrayOf(0.88f, 0.72f, 0.60f), floatArrayOf(0.16f, 0.14f, 0.12f), "MASK", 0.93f
            )
            CharacterPreset.ADEL_BREACHER -> HeroStyle(
                false, floatArrayOf(0.18f, 0.20f, 0.24f), floatArrayOf(0.12f, 0.13f, 0.16f),
                floatArrayOf(0.96f, 0.38f, 0.12f), floatArrayOf(0.14f, 0.16f, 0.18f),
                floatArrayOf(0.76f, 0.56f, 0.44f), floatArrayOf(0.12f, 0.12f, 0.14f), "HELMET", 1.20f
            )
            CharacterPreset.NOUR_SHARPSHOOTER -> HeroStyle(
                true, floatArrayOf(0.62f, 0.52f, 0.38f), floatArrayOf(0.36f, 0.30f, 0.22f),
                floatArrayOf(0.96f, 0.78f, 0.28f), floatArrayOf(0.30f, 0.26f, 0.20f),
                floatArrayOf(0.86f, 0.68f, 0.56f), floatArrayOf(0.28f, 0.20f, 0.14f), "HOOD", 0.94f
            )
            CharacterPreset.SAMI_HAZMAT -> HeroStyle(
                false, floatArrayOf(0.86f, 0.74f, 0.16f), floatArrayOf(0.22f, 0.24f, 0.20f),
                floatArrayOf(0.28f, 0.96f, 0.34f), floatArrayOf(0.20f, 0.22f, 0.20f),
                floatArrayOf(0.80f, 0.62f, 0.48f), floatArrayOf(0.18f, 0.20f, 0.18f), "MASK", 1.06f
            )
            else -> HeroStyle( // YASMIN_CAPTAIN
                true, floatArrayOf(0.48f, 0.14f, 0.20f), floatArrayOf(0.18f, 0.18f, 0.22f),
                floatArrayOf(0.92f, 0.76f, 0.24f), floatArrayOf(0.16f, 0.16f, 0.20f),
                floatArrayOf(0.86f, 0.66f, 0.54f), floatArrayOf(0.56f, 0.14f, 0.20f), "BERET", 0.95f
            )
        }
        val seg = if (highLod) 10 else 6
        val lat = if (highLod) 6 else 4
        val lon = if (highLod) 9 else 6
        val b = st.bulk
        val wMul = if (st.isFemale) 0.90f else 1.0f

        val torso = MeshBuilder(2816).apply {
            addTaperedCylinderY(0f, 0.77f, 0f, 0.28f * wMul * b, 0.27f * wMul * b, 0.23f, seg, st.pants[0], st.pants[1], st.pants[2], 1.14f, 0.80f)
            addBox(0f, 0.96f, 0f, 0.62f * wMul * b, 0.08f, 0.44f * b, st.vest[0] * 0.7f, st.vest[1] * 0.7f, st.vest[2] * 0.7f)
            addTaperedCylinderY(0f, 0.98f, 0f, 0.27f * wMul * b, 0.37f * wMul * b, 0.62f, seg, st.jacket[0], st.jacket[1], st.jacket[2], 1.12f, 0.76f)
            // Plate carrier front & back
            addBox(0f, 1.29f, 0.17f * b, 0.50f * wMul * b, 0.42f, 0.12f * b, st.vest[0], st.vest[1], st.vest[2])
            addBox(0f, 1.29f, -0.16f * b, 0.48f * wMul * b, 0.40f, 0.12f * b, st.vest[0] * 0.9f, st.vest[1] * 0.9f, st.vest[2] * 0.9f)
            // Signature accent stripe / cross / pauldron
            addBox(0f, 1.32f, 0.24f * b, 0.30f * wMul, 0.07f, 0.04f, st.accent[0], st.accent[1], st.accent[2])
            if (preset == CharacterPreset.TARIQ_MEDIC) {
                addBox(0f, 1.32f, 0.245f * b, 0.07f, 0.26f, 0.04f, st.accent[0], st.accent[1], st.accent[2])
            }
            // Tactical backpack tailored to hero bulk + preset-specific silhouette gear
            addBox(0f, 1.30f, -0.29f * b, 0.38f * wMul * b, 0.44f, 0.17f * b, st.vest[0] * 0.85f, st.vest[1] * 0.85f, st.vest[2] * 0.85f)
            if (highLod) {
                // 3 front tactical rifle magazine pouches on plate carrier
                for (px in listOf(-0.14f, 0f, 0.14f)) {
                    addBox(px * wMul, 1.15f, 0.24f * b, 0.095f * wMul, 0.18f, 0.075f, st.vest[0] * 0.78f, st.vest[1] * 0.78f, st.vest[2] * 0.78f)
                }
                // Rear shoulder armor / collar trim
                addBox(-0.29f * wMul * b, 1.48f, 0f, 0.13f, 0.11f, 0.20f, st.accent[0], st.accent[1], st.accent[2])
                addBox(0.29f * wMul * b, 1.48f, 0f, 0.13f, 0.11f, 0.20f, st.accent[0], st.accent[1], st.accent[2])
                // Preset-specific backpack silhouette detail
                when (preset) {
                    CharacterPreset.TARIQ_MEDIC -> {
                        addBox(0f, 1.30f, -0.39f * b, 0.24f, 0.07f, 0.05f, st.accent[0], st.accent[1], st.accent[2])
                        addBox(0f, 1.30f, -0.39f * b, 0.07f, 0.24f, 0.05f, st.accent[0], st.accent[1], st.accent[2])
                    }
                    CharacterPreset.ZAYD_HEAVY -> {
                        addBox(-0.14f * b, 1.34f, -0.40f * b, 0.16f, 0.34f, 0.12f, st.vest[0] * 0.65f, st.vest[1] * 0.65f, st.vest[2] * 0.65f)
                        addBox(0.14f * b, 1.34f, -0.40f * b, 0.16f, 0.34f, 0.12f, st.vest[0] * 0.65f, st.vest[1] * 0.65f, st.vest[2] * 0.65f)
                    }
                    CharacterPreset.AMIRA_SCIENTIST, CharacterPreset.RIMA_WINTER -> {
                        addTaperedCylinderY(0f, 1.24f, -0.39f * b, 0.09f, 0.09f, 0.32f, 6, st.accent[0], st.accent[1], st.accent[2])
                    }
                    else -> {
                        addBox(0f, 1.22f, -0.39f * b, 0.26f * wMul, 0.20f, 0.07f, st.jacket[0] * 0.85f, st.jacket[1] * 0.85f, st.jacket[2] * 0.85f)
                    }
                }
            }
            addTaperedCylinderY(0f, 1.60f, 0.01f, 0.10f * wMul, 0.09f * wMul, 0.16f, seg, st.skin[0], st.skin[1], st.skin[2])
        }.build()

        val head = MeshBuilder(1792).apply {
            addEllipsoid(0f, 1.84f, 0.02f, 0.165f * wMul, 0.195f, 0.175f, lat, lon, st.skin[0], st.skin[1], st.skin[2])
            if (highLod) {
                addBox(-0.058f * wMul, 1.86f, 0.168f, 0.042f, 0.020f, 0.018f, 0.12f, 0.13f, 0.15f)
                addBox(0.058f * wMul, 1.86f, 0.168f, 0.042f, 0.020f, 0.018f, 0.12f, 0.13f, 0.15f)
                addBox(0f, 1.81f, 0.178f, 0.036f, 0.055f, 0.035f, st.skin[0] * 0.90f, st.skin[1] * 0.86f, st.skin[2] * 0.84f)
            }
            when (st.headgear) {
                "HELMET" -> {
                    addEllipsoid(0f, 1.92f, 0.0f, 0.205f, 0.155f, 0.215f, lat, lon, st.hairOrHelm[0], st.hairOrHelm[1], st.hairOrHelm[2])
                    addBox(0f, 1.84f, 0.18f, 0.24f, 0.09f, 0.06f, st.accent[0], st.accent[1], st.accent[2])
                    if (highLod) addBox(0f, 1.95f, 0.16f, 0.10f, 0.05f, 0.05f, 0.16f, 0.18f, 0.20f)
                }
                "HOOD" -> {
                    addEllipsoid(0f, 1.90f, -0.02f, 0.215f, 0.195f, 0.225f, lat, lon, st.hairOrHelm[0], st.hairOrHelm[1], st.hairOrHelm[2])
                    addBox(0f, 1.79f, 0.16f, 0.20f, 0.08f, 0.06f, st.accent[0], st.accent[1], st.accent[2])
                }
                "BERET" -> {
                    addEllipsoid(0f, 1.96f, -0.02f, 0.19f, 0.08f, 0.19f, 4, 8, st.hairOrHelm[0], st.hairOrHelm[1], st.hairOrHelm[2])
                    addBox(0.06f, 1.96f, 0.16f, 0.07f, 0.05f, 0.02f, st.accent[0], st.accent[1], st.accent[2])
                }
                "GOGGLES" -> {
                    addEllipsoid(0f, 1.92f, -0.01f, 0.19f, 0.13f, 0.19f, lat, lon, st.hairOrHelm[0], st.hairOrHelm[1], st.hairOrHelm[2])
                    addBox(0f, 1.86f, 0.175f, 0.23f, 0.075f, 0.05f, st.accent[0], st.accent[1], st.accent[2])
                }
                "MASK" -> {
                    addEllipsoid(0f, 1.92f, -0.02f, 0.185f, 0.145f, 0.19f, lat, lon, st.hairOrHelm[0], st.hairOrHelm[1], st.hairOrHelm[2])
                    addBox(0f, 1.78f, 0.17f, 0.18f, 0.09f, 0.08f, st.accent[0], st.accent[1], st.accent[2])
                }
                else -> { // VISOR
                    addEllipsoid(0f, 1.93f, -0.01f, 0.185f, 0.12f, 0.19f, lat, lon, st.hairOrHelm[0], st.hairOrHelm[1], st.hairOrHelm[2])
                    addBox(0f, 1.86f, 0.17f, 0.22f, 0.06f, 0.05f, st.accent[0], st.accent[1], st.accent[2])
                }
            }
            if (st.isFemale && st.headgear != "HELMET") {
                addEllipsoid(0f, 1.78f, -0.17f, 0.12f, 0.19f, 0.10f, 3, 6, st.hairOrHelm[0], st.hairOrHelm[1], st.hairOrHelm[2])
            }
        }.build()

        fun buildLeg(): SimpleMesh = MeshBuilder(768).apply {
            addTaperedCylinderY(0f, -0.39f, 0f, 0.092f * b, 0.115f * b, 0.43f, seg, st.pants[0], st.pants[1], st.pants[2])
            addBox(0f, -0.40f, 0.06f, 0.12f * b, 0.12f, 0.07f, st.accent[0], st.accent[1], st.accent[2])
            if (highLod) {
                addBox(0f, -0.40f, 0.095f, 0.085f * b, 0.08f, 0.025f, st.vest[0] * 0.6f, st.vest[1] * 0.6f, st.vest[2] * 0.6f)
            }
            addTaperedCylinderY(0f, -0.71f, 0f, 0.078f * b, 0.092f * b, 0.34f, seg, st.vest[0], st.vest[1], st.vest[2])
            addBox(0f, -0.78f, 0.05f, 0.16f * b, 0.13f, 0.27f, st.vest[0] * 0.65f, st.vest[1] * 0.65f, st.vest[2] * 0.65f)
            addBox(0f, -0.825f, 0.055f, 0.172f * b, 0.036f, 0.285f, 0.12f, 0.12f, 0.13f) // chunky boot sole
        }.build()

        fun buildArm(): SimpleMesh = MeshBuilder(640).apply {
            addEllipsoid(0f, 0f, 0f, 0.095f * b, 0.095f * b, 0.095f * b, 3, 6, st.jacket[0], st.jacket[1], st.jacket[2])
            addEllipsoid(0f, -0.02f, 0.19f, 0.075f * b, 0.075f * b, 0.17f, 3, 6, st.jacket[0] * 0.92f, st.jacket[1] * 0.92f, st.jacket[2] * 0.92f)
            addEllipsoid(0f, -0.03f, 0.40f, 0.065f * b, 0.065f * b, 0.15f, 3, 6, st.vest[0], st.vest[1], st.vest[2])
            addEllipsoid(0f, -0.03f, 0.56f, 0.06f * b, 0.052f * b, 0.065f, 3, 5, st.accent[0], st.accent[1], st.accent[2])
        }.build()

        val torsoMetal = if (highLod) {
            MeshBuilder(512).apply {
                addBox(0f, 1.38f, 0.27f * b, 0.09f, 0.06f, 0.03f, 0.72f, 0.76f, 0.80f)
                addBox(-0.18f * wMul, 1.15f, 0.25f * b, 0.08f, 0.14f, 0.04f, st.accent[0], st.accent[1], st.accent[2])
                addBox(0.18f * wMul, 1.15f, 0.25f * b, 0.08f, 0.14f, 0.04f, st.accent[0], st.accent[1], st.accent[2])
                // Belt buckle + comms radio antenna on backpack
                addBox(0f, 0.96f, 0.24f * b, 0.09f, 0.065f, 0.03f, 0.55f, 0.58f, 0.62f)
                addOrientedSegment(0.18f * wMul * b, 1.44f, -0.32f * b, 0.20f * wMul * b, 1.78f, -0.34f * b, 0.012f, 0.007f, 5, 0.22f, 0.24f, 0.27f)
            }.build()
        } else null

        return HumanoidMeshSet(
            torso = torso, head = head,
            legLeft = buildLeg(), legRight = buildLeg(),
            armRight = buildArm(), armLeft = buildArm(),
            torsoMetal = torsoMetal,
            shoulderOffsetX = (if (st.isFemale) 0.29f else 0.34f) * b,
            shoulderOffsetY = 1.48f,
            hipOffsetX = (if (st.isFemale) 0.13f else 0.14f) * b,
            hipOffsetY = 0.82f
        )
    }

    private val characterHighMap = mutableMapOf<CharacterPreset, HumanoidMeshSet>()
    private val characterLowMap = mutableMapOf<CharacterPreset, HumanoidMeshSet>()

    private val zombieHighMap = mutableMapOf<ZombieType, HumanoidMeshSet>()
    private val zombieLowMap = mutableMapOf<ZombieType, HumanoidMeshSet>()

    fun character(preset: CharacterPreset, highLod: Boolean): HumanoidMeshSet {
        val map = if (highLod) characterHighMap else characterLowMap
        return map.getOrPut(preset) {
            when (preset) {
                CharacterPreset.FARES_TACTICAL -> buildMaleSurvivor(highLod)
                CharacterPreset.SALMA_SURVIVOR -> buildFemaleSurvivor(highLod)
                CharacterPreset.KAREEM_SWAT -> buildSwatMale(highLod)
                CharacterPreset.NADA_RECON -> buildReconFemale(highLod)
                CharacterPreset.OMAR_SCOUT -> buildScoutMale(highLod)
                CharacterPreset.CYBER_VANGUARD -> buildCyberVanguard(highLod)
                else -> buildCustomHero(preset, highLod)
            }
        }
    }

    fun survivor(gender: SurvivorGender, highLod: Boolean): HumanoidMeshSet =
        character(
            if (gender == SurvivorGender.GIRL) CharacterPreset.SALMA_SURVIVOR else CharacterPreset.FARES_TACTICAL,
            highLod
        )

    fun zombie(type: ZombieType, highLod: Boolean): HumanoidMeshSet {
        val map = if (highLod) zombieHighMap else zombieLowMap
        return map.getOrPut(type) {
            when (type) {
                ZombieType.NORMAL -> buildNormalZombie(highLod)
                ZombieType.BOSS, ZombieType.COLOSSUS_BOSS -> buildBruteBoss(highLod, isBoss = true)
                ZombieType.GIANT -> buildBruteBoss(highLod, isBoss = false)
                ZombieType.HAZARD, ZombieType.HAZMAT_RUNNER -> buildHazardZombie(highLod)
                ZombieType.EXPLOSIVE -> buildExplosiveZombie(highLod)
                ZombieType.ARMORED -> buildArmoredZombie(highLod)
                ZombieType.MUTANT -> buildMutantZombie(highLod)
                ZombieType.RANGED -> buildRangedZombie(highLod)
                else -> buildVariantZombie(type, highLod)
            }
        }
    }
}
