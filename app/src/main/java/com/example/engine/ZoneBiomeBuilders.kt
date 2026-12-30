package com.example.engine

import com.example.game.model.BiomeFamily
import com.example.game.model.ZoneId
import kotlin.math.cos
import kotlin.math.sin

/**
 * Dedicated architectural 3D builders and animated landmark meshes for all 8 open-world biomes.
 * Keeps MeshBuilder.kt compact while giving every zone unmistakable landmarks, explorable spaces,
 * vehicles, flora, props, and biome-authentic silhouettes inspired by the concept art.
 */
object ZoneBiomeBuilders {

    /** Iconic glowing 3D double-helix DNA spiral rotating inside the Secret Lab central tank. */
    val dnaHelix: SimpleMesh by lazy {
        MeshBuilder(4096).apply {
            val steps = 26
            val height = 7.4f
            val radius = 1.15f
            for (i in 0 until steps) {
                val t0 = i.toFloat() / steps
                val t1 = (i + 1).toFloat() / steps
                val a0 = t0 * Math.PI.toFloat() * 4.5f
                val a1 = t1 * Math.PI.toFloat() * 4.5f
                val y0 = t0 * height
                val y1 = t1 * height
                val x0a = cos(a0) * radius; val z0a = sin(a0) * radius
                val x1a = cos(a1) * radius; val z1a = sin(a1) * radius
                val x0b = -x0a; val z0b = -z0a
                val x1b = -x1a; val z1b = -z1a
                // Twin glowing cyan strands
                addOrientedSegment(x0a, y0, z0a, x1a, y1, z1a, 0.14f, 0.14f, 6, 0.25f, 0.96f, 1.0f)
                addOrientedSegment(x0b, y0, z0b, x1b, y1, z1b, 0.14f, 0.14f, 6, 0.18f, 0.78f, 1.0f)
                // Base-pair glowing horizontal rungs
                if (i % 2 == 0) {
                    addOrientedSegment(x0a, y0, z0a, x0b, y0, z0b, 0.06f, 0.06f, 5, 0.72f, 0.98f, 1.0f)
                }
            }
        }.build()
    }

    /** Rotating 4-blade timber/canvas windmill rotor for Infected Village. */
    val windmillBlades: SimpleMesh by lazy {
        MeshBuilder(1024).apply {
            addWheelX(0f, 0f, 0f, 0.65f, 0.5f, 8, 0.28f, 0.20f, 0.14f)
            // 4 blades radiating in X-Y plane (rotates around Z axis)
            for (k in 0 until 4) {
                val a = (k * Math.PI * 0.5).toFloat()
                val ex = cos(a) * 6.8f
                val ey = sin(a) * 6.8f
                addOrientedSegment(0f, 0f, 0f, ex, ey, 0f, 0.16f, 0.08f, 5, 0.34f, 0.24f, 0.16f)
                // Slatted wooden/canvas vane fin along blade
                val nx = -sin(a) * 0.78f
                val ny = cos(a) * 0.78f
                val bx = cos(a) * 1.9f
                val by = sin(a) * 1.9f
                val sx = cos(a) * 6.5f
                val sy = sin(a) * 6.5f
                addQuad(
                    bx, by, 0.04f, 0f, 0f,
                    sx, sy, 0.04f, 1f, 0f,
                    sx + nx, sy + ny, 0.04f, 1f, 1f,
                    bx + nx, by + ny, 0.04f, 0f, 1f,
                    0f, 0f, 1f, 0.76f, 0.68f, 0.56f
                )
                addQuad(
                    bx + nx, by + ny, -0.04f, 0f, 1f,
                    sx + nx, sy + ny, -0.04f, 1f, 1f,
                    sx, sy, -0.04f, 1f, 0f,
                    bx, by, -0.04f, 0f, 0f,
                    0f, 0f, -1f, 0.68f, 0.60f, 0.48f
                )
            }
        }.build()
    }

    /** Soft luminous full moon sphere for Dark Forest & Restricted Area skies. */
    val moonDisc: SimpleMesh by lazy {
        MeshBuilder(1024).apply {
            addEllipsoid(0f, 0f, 0f, 12f, 12f, 12f, 8, 12, 0.96f, 0.97f, 1.0f)
        }.build()
    }

    /** Simple soft sphere puff for animated industrial smokestack plumes. */
    val smokePuff: SimpleMesh by lazy {
        MeshBuilder(512).apply {
            addEllipsoid(0f, 0f, 0f, 2.2f, 1.4f, 2.2f, 5, 7, 0.22f, 0.21f, 0.22f)
        }.build()
    }

    /** Shared helper: add lush climbing moss/ivy patches onto concrete ruined walls (City/Hospital/Village). */
    private fun addWallIvy(
        foliage: MeshBuilder,
        bx: Float, bz: Float, w: Float, d: Float, h: Float, seed: Int
    ) {
        val side = if (seed % 2 == 0) 1f else -1f
        val baseX = bx + (if (seed % 3 == 0) -w * 0.25f else w * 0.2f)
        val faceZ = bz + side * (d * 0.5f + 0.24f)
        foliage.addEllipsoid(baseX, h * 0.35f, faceZ, 2.1f, h * 0.26f, 0.38f, 4, 6, 0.14f, 0.34f, 0.13f)
        foliage.addEllipsoid(baseX + 1.2f, h * 0.18f, faceZ, 1.6f, 1.4f, 0.36f, 3, 5, 0.18f, 0.40f, 0.15f)
        foliage.addEllipsoid(bx + side * (w * 0.5f + 0.24f), h * 0.28f, bz, 0.38f, h * 0.22f, 2.2f, 4, 6, 0.12f, 0.30f, 0.12f)
    }

    /** Shared helper: detailed wooden supply crate stack or oil barrel cluster. */
    private fun addCrateStack(bark: MeshBuilder, metal: MeshBuilder, x: Float, z: Float, count: Int) {
        bark.addBox(x, 0.55f, z, 1.25f, 1.1f, 1.25f, 0.54f, 0.38f, 0.22f, 0.6f)
        metal.addBox(x, 0.55f, z, 1.30f, 0.12f, 1.30f, 0.28f, 0.24f, 0.20f)
        if (count >= 2) {
            bark.addBox(x + 1.35f, 0.48f, z - 0.15f, 1.05f, 0.96f, 1.05f, 0.48f, 0.34f, 0.20f, 0.6f)
        }
        if (count >= 3) {
            bark.addBox(x + 0.55f, 1.48f, z, 0.92f, 0.85f, 0.92f, 0.58f, 0.42f, 0.24f, 0.6f)
        }
    }

    /** Shared helper: yellow/red/blue corrugated shipping container. */
    private fun addShippingContainer(
        metal: MeshBuilder, cx: Float, cz: Float, y: Float,
        alongX: Boolean, r: Float, g: Float, b: Float
    ) {
        val sx = if (alongX) 8.4f else 2.8f
        val sz = if (alongX) 2.8f else 8.4f
        metal.addBox(cx, y + 1.45f, cz, sx, 2.9f, sz, r, g, b, 0.4f)
        // Ribbed roof framing + corner castings
        val ribCount = 5
        for (i in -2..2) {
            if (alongX) {
                metal.addBox(cx + i * (sx / ribCount), y + 1.45f, cz, 0.18f, 2.98f, sz + 0.10f, r * 0.78f, g * 0.78f, b * 0.78f)
            } else {
                metal.addBox(cx, y + 1.45f, cz + i * (sz / ribCount), sx + 0.10f, 2.98f, 0.18f, r * 0.78f, g * 0.78f, b * 0.78f)
            }
        }
    }

    /** Shared helper: open cross-braced lattice tower (for watchtowers, cranes, radio masts, windmills). */
    private fun addLatticeTower(
        mesh: MeshBuilder, cx: Float, cz: Float,
        baseHalf: Float, topHalf: Float, height: Float, levels: Int,
        r: Float, g: Float, b: Float, legRad: Float = 0.18f
    ) {
        val corners = listOf(-1f to -1f, 1f to -1f, 1f to 1f, -1f to 1f)
        for ((sx, sz) in corners) {
            mesh.addOrientedSegment(
                cx + sx * baseHalf, 0f, cz + sz * baseHalf,
                cx + sx * topHalf, height, cz + sz * topHalf,
                legRad, legRad * 0.65f, 5, r, g, b
            )
        }
        for (lv in 0 until levels) {
            val t0 = lv.toFloat() / levels
            val t1 = (lv + 1).toFloat() / levels
            val y0 = t0 * height; val y1 = t1 * height
            val h0 = baseHalf + (topHalf - baseHalf) * t0
            val h1 = baseHalf + (topHalf - baseHalf) * t1
            for (c in 0 until 4) {
                val (sx0, sz0) = corners[c]
                val (sx1, sz1) = corners[(c + 1) % 4]
                mesh.addOrientedSegment(cx + sx0 * h0, y0, cz + sz0 * h0, cx + sx1 * h1, y1, cz + sz1 * h1, legRad * 0.45f, legRad * 0.45f, 4, r * 0.9f, g * 0.9f, b * 0.9f)
                mesh.addOrientedSegment(cx + sx0 * h1, y1, cz + sz0 * h1, cx + sx1 * h1, y1, cz + sz1 * h1, legRad * 0.5f, legRad * 0.5f, 4, r, g, b)
            }
        }
    }

    /** Shared helper: bright burning barrel or car fire flame cluster. */
    private fun addFireCluster(metal: MeshBuilder, emissive: MeshBuilder, x: Float, z: Float, scale: Float, withBarrel: Boolean) {
        if (withBarrel) {
            metal.addTaperedCylinderY(x, 0f, z, 0.52f * scale, 0.50f * scale, 1.25f * scale, 8, 0.28f, 0.18f, 0.14f)
        }
        val baseY = if (withBarrel) 1.38f * scale else 0.72f * scale
        emissive.addEllipsoid(x, baseY, z, 0.48f * scale, 0.68f * scale, 0.48f * scale, 4, 6, 1.0f, 0.44f, 0.08f)
        emissive.addEllipsoid(x + 0.16f * scale, baseY + 0.34f * scale, z - 0.10f * scale, 0.28f * scale, 0.52f * scale, 0.28f * scale, 3, 5, 1.0f, 0.86f, 0.20f)
    }

    /** Shared helper: detailed vehicle (police/ambulance/Humvee/bus/sedan/truck). */
    private fun addVehicle(
        metal: MeshBuilder, emissive: MeshBuilder,
        cx: Float, cz: Float,
        bodyR: Float, bodyG: Float, bodyB: Float,
        isTruck: Boolean = false,
        hasLightbar: Boolean = false,
        isBus: Boolean = false,
        isAmbulance: Boolean = false,
        isHumvee: Boolean = false
    ) {
        val len = when {
            isBus -> 10.6f
            isTruck -> 6.0f
            isAmbulance -> 5.6f
            isHumvee -> 4.9f
            else -> 4.5f
        }
        val wid = when {
            isBus -> 2.65f
            isHumvee -> 2.4f
            isTruck || isAmbulance -> 2.28f
            else -> 1.96f
        }
        val bodyH = if (isBus) 2.2f else if (isAmbulance) 1.85f else if (isHumvee) 1.05f else 0.78f
        val bodyY = if (isBus) 1.6f else if (isAmbulance) 1.45f else 0.78f

        // Chassis + steel bumpers + grille
        metal.addBox(cx, bodyY, cz, wid, bodyH, len, bodyR, bodyG, bodyB, 0.5f)
        metal.addBox(cx, 0.48f, cz + len * 0.5f + 0.09f, wid * 0.96f, 0.26f, 0.24f, 0.18f, 0.20f, 0.22f)
        metal.addBox(cx, 0.48f, cz - len * 0.5f - 0.09f, wid * 0.96f, 0.26f, 0.24f, 0.18f, 0.20f, 0.22f)
        metal.addBox(cx, 0.80f, cz + len * 0.5f + 0.03f, wid * 0.52f, 0.28f, 0.06f, 0.08f, 0.09f, 0.10f)

        if (isBus) {
            // Side window ribbon + roof AC pods
            for (k in -3..3) {
                metal.addBox(cx + wid * 0.5f + 0.03f, 2.02f, cz + k * 1.25f, 0.06f, 0.78f, 0.95f, 0.10f, 0.20f, 0.28f)
                metal.addBox(cx - wid * 0.5f - 0.03f, 2.02f, cz + k * 1.25f, 0.06f, 0.78f, 0.95f, 0.10f, 0.20f, 0.28f)
            }
            metal.addBox(cx, 2.86f, cz - 1.2f, 1.4f, 0.35f, 2.2f, 0.72f, 0.74f, 0.74f)
            metal.addBox(cx, 2.86f, cz + 2.2f, 1.4f, 0.35f, 1.8f, 0.72f, 0.74f, 0.74f)
            metal.addBox(cx, 2.0f, cz + len * 0.5f + 0.03f, wid * 0.86f, 0.92f, 0.06f, 0.10f, 0.22f, 0.30f)
        } else {
            val cabLen = if (isAmbulance) 4.4f else if (isHumvee) 2.9f else if (isTruck) 2.1f else 2.3f
            val cabZ = if (isTruck) cz + 1.25f else cz - 0.12f
            val cabH = if (isAmbulance) 0.85f else if (isHumvee) 0.72f else 0.74f
            val cabY = if (isAmbulance) 2.15f else 1.44f
            if (!isAmbulance) {
                metal.addBox(cx, cabY, cabZ, wid * 0.88f, cabH, cabLen, bodyR * 0.88f, bodyG * 0.88f, bodyB * 0.88f, 0.5f)
                metal.addBox(cx, cabY + cabH * 0.5f + 0.04f, cabZ, wid * 0.85f, 0.09f, cabLen * 0.95f, bodyR * 0.95f, bodyG * 0.95f, bodyB * 0.95f)
                metal.addBox(cx, cabY + 0.04f, cabZ + cabLen * 0.5f + 0.02f, wid * 0.78f, 0.44f, 0.06f, 0.11f, 0.22f, 0.30f)
                metal.addBox(cx, cabY + 0.04f, cabZ - cabLen * 0.5f - 0.02f, wid * 0.78f, 0.42f, 0.06f, 0.11f, 0.22f, 0.30f)
                metal.addBox(cx + wid * 0.44f + 0.02f, cabY + 0.04f, cabZ, 0.06f, 0.40f, cabLen * 0.76f, 0.10f, 0.20f, 0.28f)
                metal.addBox(cx - wid * 0.44f - 0.02f, cabY + 0.04f, cabZ, 0.06f, 0.40f, cabLen * 0.76f, 0.10f, 0.20f, 0.28f)
            } else {
                // Ambulance red stripe + side red crosses + front windshield
                emissive.addBox(cx + wid * 0.5f + 0.03f, 1.35f, cz, 0.06f, 0.22f, len * 0.94f, 0.92f, 0.14f, 0.14f)
                emissive.addBox(cx - wid * 0.5f - 0.03f, 1.35f, cz, 0.06f, 0.22f, len * 0.94f, 0.92f, 0.14f, 0.14f)
                emissive.addBox(cx + wid * 0.5f + 0.04f, 1.92f, cz - 0.6f, 0.06f, 0.72f, 0.24f, 0.96f, 0.14f, 0.14f)
                emissive.addBox(cx + wid * 0.5f + 0.04f, 1.92f, cz - 0.6f, 0.06f, 0.24f, 0.72f, 0.96f, 0.14f, 0.14f)
                emissive.addBox(cx - wid * 0.5f - 0.04f, 1.92f, cz - 0.6f, 0.06f, 0.72f, 0.24f, 0.96f, 0.14f, 0.14f)
                emissive.addBox(cx - wid * 0.5f - 0.04f, 1.92f, cz - 0.6f, 0.06f, 0.24f, 0.72f, 0.96f, 0.14f, 0.14f)
                metal.addBox(cx, 1.85f, cz + len * 0.5f + 0.03f, wid * 0.76f, 0.58f, 0.06f, 0.10f, 0.22f, 0.30f)
            }
            if (isHumvee) {
                // Roof turret ring
                metal.addTaperedCylinderY(cx, 1.84f, cz - 0.2f, 0.55f, 0.52f, 0.36f, 8, 0.28f, 0.30f, 0.20f)
                metal.addBox(cx, 2.08f, cz + 0.55f, 0.14f, 0.14f, 1.25f, 0.16f, 0.17f, 0.18f)
            }
            if (isTruck) {
                metal.addBox(cx - wid * 0.45f, 1.28f, cz - 1.3f, 0.14f, 0.60f, 2.8f, bodyR * 0.76f, bodyG * 0.76f, bodyB * 0.76f)
                metal.addBox(cx + wid * 0.45f, 1.28f, cz - 1.3f, 0.14f, 0.60f, 2.8f, bodyR * 0.76f, bodyG * 0.76f, bodyB * 0.76f)
                metal.addBox(cx, 1.28f, cz - 2.68f, wid * 0.92f, 0.58f, 0.14f, bodyR * 0.72f, bodyG * 0.72f, bodyB * 0.72f)
            }
        }
        if (hasLightbar) {
            val ly = if (isAmbulance) 2.48f else 1.96f
            val lz = if (isAmbulance) cz + 1.6f else cz - 0.12f
            emissive.addBox(cx - 0.38f, ly, lz, 0.52f, 0.16f, 0.28f, 0.98f, 0.16f, 0.14f)
            emissive.addBox(cx + 0.38f, ly, lz, 0.52f, 0.16f, 0.28f, 0.14f, 0.60f, 1.0f)
        }
        // Cylindrical wheels + metallic rims
        val wheelZs = if (isBus) listOf(-3.4f, 3.4f) else listOf(-len * 0.34f, len * 0.34f)
        val wRad = if (isBus || isHumvee) 0.48f else 0.39f
        for (wzOff in wheelZs) {
            for (sx in listOf(-1f, 1f)) {
                val wx = cx + sx * (wid * 0.48f)
                metal.addWheelX(wx, wRad, cz + wzOff, wRad, 0.32f, 10, 0.08f, 0.09f, 0.10f)
                metal.addWheelX(wx, wRad, cz + wzOff, wRad * 0.54f, 0.35f, 8, 0.58f, 0.60f, 0.64f)
            }
        }
        // Headlights + taillights
        emissive.addBox(cx - wid * 0.34f, 0.80f, cz + len * 0.5f + 0.04f, 0.32f, 0.18f, 0.06f, 0.98f, 0.92f, 0.68f)
        emissive.addBox(cx + wid * 0.34f, 0.80f, cz + len * 0.5f + 0.04f, 0.32f, 0.18f, 0.06f, 0.98f, 0.92f, 0.68f)
        emissive.addBox(cx - wid * 0.34f, 0.82f, cz - len * 0.5f - 0.04f, 0.30f, 0.16f, 0.06f, 0.96f, 0.16f, 0.14f)
        emissive.addBox(cx + wid * 0.34f, 0.82f, cz - len * 0.5f - 0.04f, 0.30f, 0.16f, 0.06f, 0.96f, 0.16f, 0.14f)
    }

    /** Multi-story realistic architectural building (shared for City/Military/Hospital/Restricted). */
    private fun addBuilding(
        concrete: MeshBuilder, metal: MeshBuilder, bark: MeshBuilder, emissive: MeshBuilder,
        bx: Float, bz: Float, w: Float, d: Float, h: Float,
        baseR: Float, baseG: Float, baseB: Float,
        ac: FloatArray, detail: Float, seed: Int,
        withAwning: Boolean = true, withRooftopGear: Boolean = true
    ) {
        concrete.addBox(bx, 0.85f, bz, w + 0.45f, 1.7f, d + 0.45f, baseR * 0.68f, baseG * 0.68f, baseB * 0.70f, 0.35f)
        concrete.addBox(bx, h * 0.5f, bz, w, h, d, baseR, baseG, baseB, 0.24f)
        val pw = 0.85f
        for ((sx, sz) in listOf(-1f to -1f, 1f to -1f, -1f to 1f, 1f to 1f)) {
            concrete.addBox(bx + sx * (w * 0.5f), h * 0.5f, bz + sz * (d * 0.5f), pw, h + 0.2f, pw, baseR * 0.80f, baseG * 0.80f, baseB * 0.82f, 0.4f)
        }
        concrete.addBox(bx, h + 0.35f, bz, w + 0.9f, 0.72f, d + 0.9f, baseR * 0.66f, baseG * 0.66f, baseB * 0.68f, 0.35f)
        concrete.addBox(bx, h + 1.05f, bz + d * 0.5f - 0.2f, w + 0.2f, 0.95f, 0.45f, baseR * 0.74f, baseG * 0.74f, baseB * 0.76f, 0.4f)
        concrete.addBox(bx, h + 1.05f, bz - d * 0.5f + 0.2f, w + 0.2f, 0.95f, 0.45f, baseR * 0.74f, baseG * 0.74f, baseB * 0.76f, 0.4f)
        concrete.addBox(bx + w * 0.5f - 0.2f, h + 1.05f, bz, 0.45f, 0.95f, d + 0.2f, baseR * 0.74f, baseG * 0.74f, baseB * 0.76f, 0.4f)
        concrete.addBox(bx - w * 0.5f + 0.2f, h + 1.05f, bz, 0.45f, 0.95f, d + 0.2f, baseR * 0.74f, baseG * 0.74f, baseB * 0.76f, 0.4f)

        val doorSide = if (bz < 0f) 1f else -1f
        val doorZ = bz + doorSide * (d * 0.5f + 0.08f)
        metal.addBox(bx, 1.45f, doorZ, 2.5f, 2.9f, 0.18f, 0.09f, 0.10f, 0.12f)
        if (withAwning) {
            metal.addBox(bx, 3.15f, bz + doorSide * (d * 0.5f + 0.85f), w * 0.62f, 0.28f, 1.75f, if (seed % 2 == 0) 0.52f else 0.22f, if (seed % 2 == 0) 0.18f else 0.34f, 0.18f)
        }

        var fy = 4.6f
        val colsX = ((w - 2.6f) / 2.8f).toInt().coerceIn(2, 5)
        val colsZ = ((d - 2.6f) / 2.8f).toInt().coerceIn(2, 5)
        var floorIdx = 0
        while (fy < h - 1.6f) {
            if (detail >= 0.55f) {
                concrete.addBox(bx, fy - 1.3f, bz, w + 0.38f, 0.24f, d + 0.38f, baseR * 0.72f, baseG * 0.72f, baseB * 0.74f, 0.4f)
                for (c in 0 until colsX) {
                    val wx = bx - w * 0.5f + 1.8f + c * ((w - 3.6f) / (colsX - 1).coerceAtLeast(1))
                    val lit = ((c * 3 + floorIdx * 5 + seed) % 6 == 0)
                    (if (lit) emissive else metal).addBox(wx, fy, bz + d * 0.5f + 0.07f, 1.35f, 1.75f, 0.12f, if (lit) (0.96f * 0.72f + ac[0] * 0.28f) else 0.09f, if (lit) (0.76f * 0.72f + ac[1] * 0.28f) else 0.14f, if (lit) (0.42f * 0.72f + ac[2] * 0.28f) else 0.20f)
                    concrete.addBox(wx, fy - 0.94f, bz + d * 0.5f + 0.14f, 1.55f, 0.16f, 0.22f, baseR * 0.65f, baseG * 0.65f, baseB * 0.67f)
                    val litB = ((c * 7 + floorIdx * 3 + seed) % 7 == 0)
                    (if (litB) emissive else metal).addBox(wx, fy, bz - d * 0.5f - 0.07f, 1.35f, 1.75f, 0.12f, if (litB) ac[0] else 0.09f, if (litB) ac[1] else 0.14f, if (litB) ac[2] else 0.20f)
                }
                for (c in 0 until colsZ) {
                    val wz = bz - d * 0.5f + 1.8f + c * ((d - 3.6f) / (colsZ - 1).coerceAtLeast(1))
                    val litS = ((c * 5 + floorIdx * 2 + seed) % 6 == 0)
                    (if (litS) emissive else metal).addBox(bx + w * 0.5f + 0.07f, fy, wz, 0.12f, 1.75f, 1.35f, if (litS) 0.92f else 0.09f, if (litS) 0.72f else 0.14f, if (litS) 0.36f else 0.20f)
                    (if (litS) emissive else metal).addBox(bx - w * 0.5f - 0.07f, fy, wz, 0.12f, 1.75f, 1.35f, if (litS) 0.92f else 0.09f, if (litS) 0.72f else 0.14f, if (litS) 0.36f else 0.20f)
                }
            } else {
                emissive.addBox(bx, fy, bz + d * 0.5f + 0.08f, w * 0.62f, 1.25f, 0.12f, ac[0], ac[1], ac[2])
            }
            fy += 3.6f
            floorIdx++
        }
        if (withRooftopGear) {
            concrete.addBox(bx - w * 0.18f, h + 1.9f, bz - d * 0.16f, 3.2f, 2.4f, 3.0f, baseR * 0.80f, baseG * 0.80f, baseB * 0.82f)
            metal.addBox(bx + w * 0.24f, h + 1.3f, bz + d * 0.14f, 2.1f, 1.2f, 1.8f, 0.44f, 0.46f, 0.48f)
            if (detail >= 0.7f) {
                if (seed % 2 == 0) {
                    val tx = bx + w * 0.22f; val tz = bz - d * 0.22f
                    addLatticeTower(metal, tx, tz, 0.95f, 0.65f, 2.8f, 2, 0.24f, 0.24f, 0.26f, 0.09f)
                    bark.addTaperedCylinderY(tx, h + 2.8f, tz, 1.35f, 1.35f, 2.5f, 9, 0.36f, 0.26f, 0.18f)
                    metal.addPyramid(tx, h + 5.3f, tz, 1.5f, 1.2f, 9, 0.28f, 0.28f, 0.30f)
                } else {
                    metal.addTaperedCylinderY(bx - w * 0.18f, h + 3.1f, bz - d * 0.16f, 0.14f, 0.04f, 6.4f, 5, 0.35f, 0.37f, 0.40f)
                    emissive.addEllipsoid(bx - w * 0.18f, h + 9.6f, bz - d * 0.16f, 0.26f, 0.26f, 0.26f, 3, 5, 1.0f, 0.18f, 0.16f)
                }
            }
        }
    }

    /** Multi-tier conifer pine or branching broadleaf tree. */
    fun addTree(bark: MeshBuilder, foliage: MeshBuilder, tx: Float, tz: Float, scale: Float, pine: Boolean, seed: Int) {
        bark.addTaperedCylinderY(tx, 0f, tz, 0.56f * scale, 0.22f * scale, 5.2f * scale, 8, 0.28f, 0.19f, 0.12f)
        val gTint = 0.24f + (seed % 4) * 0.045f
        if (pine) {
            foliage.addPyramid(tx, 2.8f * scale, tz, 3.8f * scale, 4.9f * scale, 8, 0.07f, gTint, 0.10f)
            foliage.addPyramid(tx, 5.5f * scale, tz, 3.0f * scale, 4.4f * scale, 8, 0.09f, gTint + 0.05f, 0.12f)
            foliage.addPyramid(tx, 8.0f * scale, tz, 2.1f * scale, 3.8f * scale, 7, 0.11f, gTint + 0.09f, 0.14f)
            foliage.addPyramid(tx, 10.2f * scale, tz, 1.2f * scale, 2.8f * scale, 6, 0.14f, gTint + 0.11f, 0.16f)
        } else {
            bark.addOrientedSegment(tx, 3.1f * scale, tz, tx + 1.4f * scale, 4.9f * scale, tz + 0.7f * scale, 0.20f * scale, 0.09f * scale, 5, 0.28f, 0.20f, 0.12f)
            bark.addOrientedSegment(tx, 3.4f * scale, tz, tx - 1.3f * scale, 5.0f * scale, tz - 0.6f * scale, 0.18f * scale, 0.08f * scale, 5, 0.28f, 0.20f, 0.12f)
            foliage.addEllipsoid(tx, 5.6f * scale, tz, 2.9f * scale, 2.2f * scale, 2.9f * scale, 5, 8, 0.14f, gTint + 0.06f, 0.13f)
            foliage.addEllipsoid(tx + 1.45f * scale, 5.0f * scale, tz + 0.7f * scale, 1.9f * scale, 1.6f * scale, 1.9f * scale, 4, 7, 0.17f, gTint + 0.10f, 0.14f)
            foliage.addEllipsoid(tx - 1.35f * scale, 5.1f * scale, tz - 0.65f * scale, 1.8f * scale, 1.5f * scale, 1.8f * scale, 4, 7, 0.12f, gTint + 0.04f, 0.11f)
        }
    }

    /** Populate the unique 3D architecture, landmarks, vehicles, props, and collisions for any ZoneId. */
    fun populateZone(
        zone: ZoneId,
        cx: Float, cz: Float,
        detail: Float, veg: Float,
        ground: MeshBuilder, road: MeshBuilder, concrete: MeshBuilder,
        metal: MeshBuilder, bark: MeshBuilder, foliage: MeshBuilder, emissive: MeshBuilder,
        obstacles: MutableList<AabbObstacle>
    ) {
        val gc = zone.groundColor
        val rc = zone.roadColor
        val ac = zone.accentColor

        // Ground foundation (120x120m)
        ground.addTiledGround(cx, 0f, cz, 120f, 120f, 14f, 14f, gc[0] * 1.18f, gc[1] * 1.18f, gc[2] * 1.18f)

        // Roads tailored to indoor vs outdoor vs village vs forest
        when (zone) {
            ZoneId.SECRET_LAB -> {
                // Reflective tiled sci-fi lab floor with yellow/black hazard center ring
                road.addTiledGround(cx, 0.03f, cz, 92f, 92f, 18f, 18f, rc[0] * 1.35f, rc[1] * 1.35f, rc[2] * 1.35f)
                // Central caution stripes around DNA pedestal
                for (i in 0 until 8) {
                    val ang = i * (Math.PI.toFloat() * 0.25f)
                    val sx = cx + cos(ang) * 7.6f
                    val sz = cz - 14f + sin(ang) * 7.6f
                    emissive.addBox(sx, 0.06f, sz, 2.2f, 0.05f, 0.45f, 0.96f, 0.78f, 0.10f)
                }
            }
            ZoneId.DARK_FOREST -> {
                // Winding dirt trail + reflective forest stream running horizontally behind spawn
                road.addTiledGround(cx, 0.03f, cz, 11.5f, 120f, 2f, 16f, rc[0] * 1.18f, rc[1] * 1.18f, rc[2] * 1.18f)
                // Shimmering creek across z = cz - 16f
                metal.addTiledGround(cx, 0.035f, cz - 16f, 118f, 6.2f, 12f, 2f, 0.10f, 0.26f, 0.36f)
            }
            else -> {
                // Standard avenue + cross-street + sidewalks + zebra crosswalks
                road.addTiledGround(cx, 0.03f, cz, 120f, 12.6f, 14f, 2f, rc[0] * 1.25f, rc[1] * 1.25f, rc[2] * 1.25f)
                road.addTiledGround(cx, 0.03f, cz, 12.6f, 120f, 2f, 14f, rc[0] * 1.25f, rc[1] * 1.25f, rc[2] * 1.25f)
                if (detail >= 0.55f) {
                    val swColor = if (zone == ZoneId.INFECTED_VILLAGE) Triple(0.46f, 0.40f, 0.30f) else Triple(0.39f, 0.41f, 0.42f)
                    concrete.addBox(cx - 33f, 0.11f, cz - 7.6f, 54f, 0.22f, 2.8f, swColor.first, swColor.second, swColor.third, 0.35f)
                    concrete.addBox(cx + 33f, 0.11f, cz - 7.6f, 54f, 0.22f, 2.8f, swColor.first, swColor.second, swColor.third, 0.35f)
                    concrete.addBox(cx - 33f, 0.11f, cz + 7.6f, 54f, 0.22f, 2.8f, swColor.first, swColor.second, swColor.third, 0.35f)
                    concrete.addBox(cx + 33f, 0.11f, cz + 7.6f, 54f, 0.22f, 2.8f, swColor.first, swColor.second, swColor.third, 0.35f)
                    if (zone != ZoneId.INFECTED_VILLAGE) {
                        for (s in -4..4 step 2) {
                            concrete.addTiledGround(cx + s * 1.1f, 0.055f, cz - 7.2f, 0.65f, 2.6f, 1f, 1f, 0.74f, 0.74f, 0.72f)
                            concrete.addTiledGround(cx + s * 1.1f, 0.055f, cz + 7.2f, 0.65f, 2.6f, 1f, 1f, 0.74f, 0.74f, 0.72f)
                            concrete.addTiledGround(cx - 7.2f, 0.055f, cz + s * 1.1f, 2.6f, 0.65f, 1f, 1f, 0.74f, 0.74f, 0.72f)
                            concrete.addTiledGround(cx + 7.2f, 0.055f, cz + s * 1.1f, 2.6f, 0.65f, 1f, 1f, 0.74f, 0.74f, 0.72f)
                        }
                    }
                }
                for (d in -52..52 step 12) {
                    if (kotlin.math.abs(d) < 10) continue
                    emissive.addTiledGround(cx + d, 0.052f, cz, 4.4f, 0.34f, 1f, 1f, ac[0] * 0.78f, ac[1] * 0.78f, ac[2] * 0.78f)
                    emissive.addTiledGround(cx, 0.052f, cz + d, 0.34f, 4.4f, 1f, 1f, ac[0] * 0.78f, ac[1] * 0.78f, ac[2] * 0.78f)
                }
            }
        }

        // Zone-specific rich architecture & explorable landmarks (30 Open World Zones)
        when (zone.biomeFamily) {
            BiomeFamily.CITY -> buildAbandonedCity(cx, cz, ac, detail, veg, concrete, metal, bark, foliage, emissive, obstacles)
            BiomeFamily.FOREST -> buildDarkForest(cx, cz, veg, concrete, metal, bark, foliage, emissive, obstacles)
            BiomeFamily.LAB -> buildSecretLab(cx, cz, ac, detail, concrete, metal, emissive, obstacles)
            BiomeFamily.MILITARY -> buildMilitaryBase(cx, cz, ac, detail, concrete, metal, bark, emissive, obstacles)
            BiomeFamily.HOSPITAL -> buildAbandonedHospital(cx, cz, ac, detail, veg, concrete, metal, bark, foliage, emissive, obstacles)
            BiomeFamily.INDUSTRIAL -> buildIndustrialZone(cx, cz, ac, detail, concrete, metal, bark, emissive, obstacles)
            BiomeFamily.VILLAGE -> buildInfectedVillage(cx, cz, detail, veg, concrete, metal, bark, foliage, emissive, obstacles)
            BiomeFamily.RESTRICTED -> buildRestrictedArea(cx, cz, ac, detail, concrete, metal, bark, emissive, obstacles)
            BiomeFamily.SNOW -> buildSnowMountains(cx, cz, veg, concrete, metal, bark, foliage, emissive, obstacles)
            BiomeFamily.DESERT -> buildScorchedDesert(cx, cz, ac, veg, concrete, metal, bark, foliage, emissive, obstacles)
            BiomeFamily.COAST -> buildCoastZone(cx, cz, ac, veg, concrete, metal, bark, foliage, emissive, obstacles)
            BiomeFamily.MOUNTAIN -> buildMountainPass(cx, cz, ac, veg, concrete, metal, bark, foliage, emissive, obstacles)
            BiomeFamily.HIGHWAY -> buildHighwayUrban(cx, cz, ac, veg, concrete, metal, bark, foliage, emissive, obstacles)
        }
        // Subtle deterministic landmark variation for secondary zones so every zone feels distinct
        if (zone.index >= 10) {
            val side = if (zone.index % 2 == 0) -1f else 1f
            val bx = cx + side * (16f + (zone.index % 5) * 2.5f)
            val bz = cz + (if (zone.index % 3 == 0) -18f else 18f)
            concrete.addBox(bx, 4.0f, bz, 6.2f, 8.0f, 5.2f, gc[0] * 0.6f + 0.25f, gc[1] * 0.6f + 0.24f, gc[2] * 0.6f + 0.22f)
            emissive.addBox(bx, 8.2f, bz, 2.4f, 0.4f, 2.4f, ac[0], ac[1], ac[2])
            obstacles.add(AabbObstacle(bx - 3.1f, bx + 3.1f, bz - 2.6f, bz + 2.6f, 8.0f))
        }
        // Night-city neon signage accents (magenta/cyan glowing storefronts & towers) for Abandoned Mall / Night City vibe
        if (zone == ZoneId.ABANDONED_MALL) {
            listOf(-18f to -14f, 18f to -14f, -18f to 16f, 18f to 16f).forEachIndexed { idx, (nx, nz) ->
                val isCyan = idx % 2 == 0
                val r = if (isCyan) 0.14f else 0.96f
                val g = if (isCyan) 0.92f else 0.18f
                val b = if (isCyan) 1.0f else 0.78f
                metal.addBox(cx + nx, 4.5f, cz + nz, 0.4f, 9.0f, 0.4f, 0.16f, 0.18f, 0.24f)
                emissive.addBox(cx + nx, 8.2f, cz + nz + 0.3f, 4.8f, 1.15f, 0.22f, r, g, b)
                emissive.addBox(cx + nx, 5.4f, cz + nz + 0.3f, 2.8f, 0.45f, 0.18f, b, g, r)
            }
        }

        // Perimeter streetlamps + roadblocks (skip Secret Lab which has overhead interior lights & Dark Forest which has campfire)
        if (zone != ZoneId.SECRET_LAB && zone != ZoneId.DARK_FOREST) {
            val lamps = listOf(-14f to -9.5f, 14f to -9.5f, -14f to 9.5f, 14f to 9.5f)
            lamps.forEach { (lx, lz) ->
                val armDir = if (lz < 0f) 1f else -1f
                metal.addTaperedCylinderY(cx + lx, 0f, cz + lz, 0.24f, 0.14f, 6.8f, 6, 0.26f, 0.30f, 0.32f)
                metal.addOrientedSegment(cx + lx, 6.6f, cz + lz, cx + lx, 6.95f, cz + lz + armDir * 2.1f, 0.10f, 0.08f, 5, 0.28f, 0.31f, 0.34f)
                emissive.addBox(cx + lx, 6.8f, cz + lz + armDir * 2.2f, 0.95f, 0.26f, 1.35f, ac[0] * 0.9f + 0.1f, ac[1] * 0.9f + 0.1f, ac[2] * 0.9f + 0.1f)
                obstacles.add(AabbObstacle.fromCenter(cx + lx, cz + lz, 0.52f, 0.52f, 6.8f))
            }
        }

        // Lush grass clusters (skip interior Secret Lab)
        if (zone != ZoneId.SECRET_LAB) {
            val baseGrass = when (zone) {
                ZoneId.DARK_FOREST -> 108
                ZoneId.INFECTED_VILLAGE -> 86
                ZoneId.ABANDONED_CITY, ZoneId.ABANDONED_HOSPITAL -> 56
                else -> 36
            }
            val grassCount = (veg * baseGrass).toInt()
            for (i in 0 until grassCount) {
                val ang = i * 2.39996f
                val rad = 11f + kotlin.math.sqrt(i.toFloat() / grassCount.coerceAtLeast(1)) * 45f
                val gx = cx + cos(ang) * rad
                val gz = cz + sin(ang) * rad
                if (kotlin.math.abs(gx - cx) < 8.5f || kotlin.math.abs(gz - cz) < 8.5f) continue
                val gScale = 0.78f + (i % 4) * 0.24f
                foliage.addGrassCluster(gx, gz, gScale, gc[0] * 1.15f + 0.08f, gc[1] * 1.55f + 0.12f, gc[2] * 0.95f)
            }
        }
    }

    /** 1. المدينة المهجورة: Skyscrapers, ruined storefronts w/ moss & crimson signs, yellow bus, police car, burning wreck & barrels. */
    private fun buildAbandonedCity(
        cx: Float, cz: Float, ac: FloatArray, detail: Float, veg: Float,
        concrete: MeshBuilder, metal: MeshBuilder, bark: MeshBuilder, foliage: MeshBuilder, emissive: MeshBuilder,
        obstacles: MutableList<AabbObstacle>
    ) {
        val offsets = listOf(
            -26f to -28f, 26f to -28f, -26f to 28f, 26f to 28f,
            -44f to -18f, 44f to 18f, -18f to 44f, 18f to -44f
        )
        val palettes = listOf(
            Triple(0.42f, 0.41f, 0.40f),
            Triple(0.38f, 0.34f, 0.31f),
            Triple(0.34f, 0.39f, 0.44f),
            Triple(0.46f, 0.40f, 0.36f)
        )
        offsets.forEachIndexed { idx, (ox, oz) ->
            val bx = cx + ox; val bz = cz + oz
            val w = if (idx < 4) 15.0f else 10.5f
            val d = if (idx < 4) 14.5f else 11.0f
            val h = if (idx < 4) 20f + (idx % 3) * 8.5f else 11f + (idx % 2) * 5.5f
            val p = palettes[idx % palettes.size]
            addBuilding(concrete, metal, bark, emissive, bx, bz, w, d, h, p.first, p.second, p.third, ac, detail, idx)
            if (veg > 0.4f) addWallIvy(foliage, bx, bz, w, d, h, idx)
            obstacles.add(AabbObstacle(bx - w * 0.5f, bx + w * 0.5f, bz - d * 0.5f, bz + d * 0.5f, h))
        }
        // Iconic crimson street signboard facing player avenue
        metal.addBox(cx + 18.2f, 7.6f, cz - 24f, 0.5f, 4.4f, 6.2f, 0.68f, 0.12f, 0.12f)
        emissive.addBox(cx + 17.9f, 7.6f, cz - 24f, 0.15f, 3.6f, 5.4f, 0.96f, 0.18f, 0.16f)

        // Towering background skyline silhouettes along North edge (-Z)
        listOf(-42f to -54f to 42f, -14f to -56f to 52f, 16f to -55f to 46f, 44f to -54f to 38f).forEachIndexed { i, (pos, h) ->
            val bx = cx + pos.first; val bz = cz + pos.second
            concrete.addBox(bx, h * 0.5f, bz, 12f, h, 10f, 0.30f + i * 0.02f, 0.34f + i * 0.02f, 0.42f, 0.18f)
            emissive.addBox(bx, h * 0.65f, bz + 5.1f, 8.2f, 1.4f, 0.15f, 0.92f, 0.72f, 0.38f)
            emissive.addBox(bx, h + 1.0f, bz, 0.5f, 1.8f, 0.5f, 1.0f, 0.18f, 0.14f)
            obstacles.add(AabbObstacle(bx - 6f, bx + 6f, bz - 5f, bz + 5f, h))
        }

        // Yellow city bus, police cruiser w/ lightbar, burning red sedan & cargo truck
        addVehicle(metal, emissive, cx + 11.5f, cz - 19f, 0.84f, 0.68f, 0.18f, isBus = true)
        obstacles.add(AabbObstacle(cx + 10.1f, cx + 12.9f, cz - 24.4f, cz - 13.6f, 2.8f))

        addVehicle(metal, emissive, cx - 10.5f, cz - 12f, 0.62f, 0.14f, 0.12f)
        addFireCluster(metal, emissive, cx - 10.5f, cz - 10.2f, 1.15f, withBarrel = false)
        obstacles.add(AabbObstacle(cx - 11.8f, cx - 9.2f, cz - 14.3f, cz - 9.7f, 1.9f))

        addVehicle(metal, emissive, cx - 18f, cz + 11f, 0.22f, 0.26f, 0.34f, hasLightbar = true)
        obstacles.add(AabbObstacle(cx - 19.2f, cx - 16.8f, cz + 8.7f, cz + 13.3f, 1.9f))

        addVehicle(metal, emissive, cx + 18f, cz + 10f, 0.44f, 0.42f, 0.34f, isTruck = true)
        obstacles.add(AabbObstacle(cx + 16.8f, cx + 19.2f, cz + 7.0f, cz + 13.0f, 2.1f))

        // Abandoned weathered yellow van & overgrown sandbag barricade (matches overgrown city reference)
        addVehicle(metal, emissive, cx - 13.5f, cz - 19.5f, 0.78f, 0.58f, 0.16f, isAmbulance = false, isTruck = true)
        obstacles.add(AabbObstacle(cx - 14.8f, cx - 12.2f, cz - 22.6f, cz - 16.4f, 2.0f))
        listOf(10.5f to 15.5f, -9.5f to -26f).forEach { (sx, sz) ->
            for (r in 0..1) {
                concrete.addBox(cx + sx, 0.34f + r * 0.38f, cz + sz, 4.2f, 0.36f, 1.05f, 0.44f, 0.46f, 0.38f, 0.55f)
            }
            obstacles.add(AabbObstacle(cx + sx - 2.1f, cx + sx + 2.1f, cz + sz - 0.6f, cz + sz + 0.6f, 1.1f))
        }

        // Concrete Jersey barriers & burning barrels
        listOf(-5.2f to -20f, 5.2f to -25f, -20f to 6.5f).forEach { (bx, bz) ->
            concrete.addBox(cx + bx, 0.58f, cz + bz, 3.6f, 1.15f, 0.72f, 0.56f, 0.52f, 0.46f, 0.5f)
            emissive.addBox(cx + bx, 1.02f, cz + bz, 3.2f, 0.18f, 0.78f, 0.96f, 0.28f, 0.14f)
            obstacles.add(AabbObstacle(cx + bx - 1.8f, cx + bx + 1.8f, cz + bz - 0.5f, cz + bz + 0.5f, 1.2f))
        }
        listOf(-12.5f to 15f, 15.5f to -11f, -15f to -24f).forEach { (fx, fz) ->
            addFireCluster(metal, emissive, cx + fx, cz + fz, 1.0f, withBarrel = true)
            obstacles.add(AabbObstacle.fromCenter(cx + fx, cz + fz, 1.05f, 1.05f, 1.3f))
        }
        if (veg > 0.3f) {
            addTree(bark, foliage, cx - 16f, cz + 22f, 1.0f, false, 1)
            obstacles.add(AabbObstacle.fromCenter(cx - 16f, cz + 22f, 1.15f, 1.15f, 5.2f))
            addTree(bark, foliage, cx + 16f, cz + 22f, 0.95f, false, 2)
            obstacles.add(AabbObstacle.fromCenter(cx + 16f, cz + 22f, 1.10f, 1.10f, 5.0f))
        }
    }

    /** 2. الغابة المظلمة: Dense moonlit pines, creek + wooden footbridge, tall watchtower, glowing log cabin & crackling campfire. */
    private fun buildDarkForest(
        cx: Float, cz: Float, veg: Float,
        concrete: MeshBuilder, metal: MeshBuilder, bark: MeshBuilder, foliage: MeshBuilder, emissive: MeshBuilder,
        obstacles: MutableList<AabbObstacle>
    ) {
        // Walkable wooden footbridge across the creek at x = cx, z = cz - 16f
        val bz = cz - 16f
        bark.addBox(cx, 0.38f, bz, 6.2f, 0.26f, 8.2f, 0.38f, 0.26f, 0.16f, 0.5f)
        for (sx in listOf(-2.9f, 2.9f)) {
            for (pz in listOf(-3.6f, -1.2f, 1.2f, 3.6f)) {
                bark.addBox(cx + sx, 1.05f, bz + pz, 0.22f, 1.35f, 0.22f, 0.30f, 0.20f, 0.12f)
            }
            bark.addBox(cx + sx, 1.68f, bz, 0.20f, 0.18f, 7.6f, 0.34f, 0.22f, 0.13f)
        }

        // Tall wooden Ranger Watchtower ahead-left (open walk-under base!)
        val tx = cx - 16.5f; val tz = cz - 26f
        addLatticeTower(bark, tx, tz, 3.1f, 2.3f, 11.2f, 4, 0.42f, 0.29f, 0.18f, 0.28f)
        bark.addBox(tx, 11.4f, tz, 6.2f, 0.35f, 6.2f, 0.40f, 0.26f, 0.16f)
        // Guard railings + cabin + glowing lantern + pitched roof
        bark.addBox(tx, 12.6f, tz + 2.9f, 6.0f, 0.18f, 0.18f, 0.36f, 0.24f, 0.14f)
        bark.addBox(tx, 12.6f, tz - 2.9f, 6.0f, 0.18f, 0.18f, 0.36f, 0.24f, 0.14f)
        bark.addBox(tx, 13.4f, tz, 4.4f, 3.2f, 4.4f, 0.36f, 0.25f, 0.15f)
        emissive.addBox(tx, 13.6f, tz + 2.25f, 2.4f, 1.1f, 0.15f, 1.0f, 0.72f, 0.28f)
        bark.addPyramid(tx, 15.0f, tz, 4.3f, 2.4f, 4, 0.26f, 0.18f, 0.12f)
        // Only small corner leg collision so player can walk around underneath!
        obstacles.add(AabbObstacle(tx - 3.2f, tx - 2.4f, tz - 3.2f, tz - 2.4f, 6f))
        obstacles.add(AabbObstacle(tx + 2.4f, tx + 3.2f, tz - 3.2f, tz - 2.4f, 6f))
        obstacles.add(AabbObstacle(tx - 3.2f, tx - 2.4f, tz + 2.4f, tz + 3.2f, 6f))
        obstacles.add(AabbObstacle(tx + 2.4f, tx + 3.2f, tz + 2.4f, tz + 3.2f, 6f))

        // Cozy Wooden Log Cabin ahead-right with glowing amber windows & porch + chimney
        val kx = cx + 16.5f; val kz = cz - 26f
        bark.addBox(kx, 2.5f, kz, 9.2f, 5.0f, 7.6f, 0.42f, 0.26f, 0.15f, 0.4f)
        bark.addPyramid(kx, 5.0f, kz, 7.6f, 4.2f, 4, 0.24f, 0.16f, 0.11f)
        concrete.addBox(kx + 2.8f, 6.2f, kz - 1.5f, 1.1f, 3.8f, 1.1f, 0.40f, 0.38f, 0.36f)
        // Glowing warm cabin windows & front door
        bark.addBox(kx, 1.35f, kz + 3.86f, 1.8f, 2.7f, 0.18f, 0.24f, 0.14f, 0.08f)
        emissive.addBox(kx - 2.6f, 2.6f, kz + 3.86f, 1.7f, 1.4f, 0.14f, 1.0f, 0.70f, 0.24f)
        emissive.addBox(kx + 2.6f, 2.6f, kz + 3.86f, 1.7f, 1.4f, 0.14f, 1.0f, 0.70f, 0.24f)
        bark.addBox(kx, 3.55f, kz + 4.9f, 7.6f, 0.22f, 2.4f, 0.34f, 0.22f, 0.13f) // porch roof
        obstacles.add(AabbObstacle(kx - 4.7f, kx + 4.7f, kz - 3.9f, kz + 3.9f, 5.5f))

        // Crackling Campfire in clearing in front of cabin
        val fx = cx + 10.2f; val fz = cz - 9.2f
        for (i in 0 until 8) {
            val a = i * (Math.PI.toFloat() * 0.25f)
            concrete.addEllipsoid(fx + cos(a) * 1.1f, 0.22f, fz + sin(a) * 1.1f, 0.34f, 0.24f, 0.34f, 3, 5, 0.36f, 0.36f, 0.38f)
        }
        bark.addOrientedSegment(fx - 0.7f, 0.12f, fz, fx + 0.7f, 0.45f, fz, 0.14f, 0.12f, 5, 0.26f, 0.16f, 0.09f)
        bark.addOrientedSegment(fx, 0.12f, fz - 0.7f, fx, 0.45f, fz + 0.7f, 0.14f, 0.12f, 5, 0.26f, 0.16f, 0.09f)
        addFireCluster(metal, emissive, fx, fz, 1.25f, withBarrel = false)

        // Mossy forest boulders
        listOf(-12f to -8f, 19f to -8f, -24f to 14f, 22f to 16f, -8f to 26f).forEachIndexed { idx, (rx, rz) ->
            val sc = 1.1f + (idx % 3) * 0.45f
            concrete.addEllipsoid(cx + rx, sc * 0.65f, cz + rz, sc * 1.8f, sc * 1.1f, sc * 1.5f, 4, 6, 0.26f, 0.28f, 0.28f)
            obstacles.add(AabbObstacle(cx + rx - sc * 1.4f, cx + rx + sc * 1.4f, cz + rz - sc * 1.2f, cz + rz + sc * 1.2f, 2f))
        }

        // Dense tall conifer pine forest encircling clearing
        val treeCount = (22 + (veg * 22).toInt()).coerceIn(22, 44)
        for (i in 0 until treeCount) {
            val angle = i * 0.73f
            val rad = 20f + (i % 6) * 6.5f
            val px = cx + cos(angle) * rad
            val pz = cz + sin(angle) * rad
            if (kotlin.math.abs(px - cx) < 8.5f && pz > cz - 36f && pz < cz + 36f) continue
            if (kotlin.math.abs(pz - (cz - 16f)) < 4.5f) continue // keep creek clear
            if (kotlin.math.abs(px - tx) < 6.5f && kotlin.math.abs(pz - tz) < 6.5f) continue
            if (kotlin.math.abs(px - kx) < 7.5f && kotlin.math.abs(pz - kz) < 7.0f) continue
            val scale = 0.92f + (i % 4) * 0.22f
            addTree(bark, foliage, px, pz, scale, pine = (i % 5 != 0), seed = i)
            obstacles.add(AabbObstacle(px - 0.95f * scale, px + 0.95f * scale, pz - 0.95f * scale, pz + 0.95f * scale, 6f))
        }
    }

    /** 3. المختبر السري: Enclosed interior sci-fi lab hall, central DNA containment tube, specimen pods, catwalks & blue consoles. */
    private fun buildSecretLab(
        cx: Float, cz: Float, ac: FloatArray, detail: Float,
        concrete: MeshBuilder, metal: MeshBuilder, emissive: MeshBuilder,
        obstacles: MutableList<AabbObstacle>
    ) {
        val hallHalf = 42f
        val hallH = 16.5f
        // Interior reinforced lab walls + cyan light ribbons
        val wallCol = Triple(0.20f, 0.26f, 0.34f)
        concrete.addBox(cx, hallH * 0.5f, cz - hallHalf, hallHalf * 2f, hallH, 2.0f, wallCol.first, wallCol.second, wallCol.third, 0.25f)
        concrete.addBox(cx, hallH * 0.5f, cz + hallHalf, hallHalf * 2f, hallH, 2.0f, wallCol.first, wallCol.second, wallCol.third, 0.25f)
        concrete.addBox(cx - hallHalf, hallH * 0.5f, cz, 2.0f, hallH, hallHalf * 2f, wallCol.first, wallCol.second, wallCol.third, 0.25f)
        concrete.addBox(cx + hallHalf, hallH * 0.5f, cz, 2.0f, hallH, hallHalf * 2f, wallCol.first, wallCol.second, wallCol.third, 0.25f)
        // Wall cyan trim bars + hazard stripes
        emissive.addBox(cx, 5.2f, cz - hallHalf + 1.15f, hallHalf * 1.85f, 0.35f, 0.2f, ac[0], ac[1], ac[2])
        emissive.addBox(cx - hallHalf + 1.15f, 5.2f, cz, 0.2f, 0.35f, hallHalf * 1.85f, ac[0], ac[1], ac[2])
        emissive.addBox(cx + hallHalf - 1.15f, 5.2f, cz, 0.2f, 0.35f, hallHalf * 1.85f, ac[0], ac[1], ac[2])
        // Overhead steel ceiling beams + bright overhead LED panels
        for (zOff in listOf(-28f, -14f, 0f, 14f, 28f)) {
            metal.addBox(cx, hallH - 0.6f, cz + zOff, hallHalf * 1.96f, 0.9f, 1.1f, 0.16f, 0.20f, 0.26f)
            emissive.addBox(cx - 14f, hallH - 1.2f, cz + zOff, 6.2f, 0.24f, 1.4f, 0.62f, 0.94f, 1.0f)
            emissive.addBox(cx + 14f, hallH - 1.2f, cz + zOff, 6.2f, 0.24f, 1.4f, 0.62f, 0.94f, 1.0f)
        }
        // Wall collision bounds
        obstacles.add(AabbObstacle(cx - hallHalf, cx + hallHalf, cz - hallHalf - 1f, cz - hallHalf + 1.4f, hallH))
        obstacles.add(AabbObstacle(cx - hallHalf, cx + hallHalf, cz + hallHalf - 1.4f, cz + hallHalf + 1f, hallH))
        obstacles.add(AabbObstacle(cx - hallHalf - 1f, cx - hallHalf + 1.4f, cz - hallHalf, cz + hallHalf, hallH))
        obstacles.add(AabbObstacle(cx + hallHalf - 1.4f, cx + hallHalf + 1f, cz - hallHalf, cz + hallHalf, hallH))

        // Iconic central glowing DNA Bio-Containment Tank at (cx, cz - 14f)
        val tankX = cx; val tankZ = cz - 14f
        metal.addTaperedCylinderY(tankX, 0f, tankZ, 4.4f, 4.0f, 1.2f, 14, 0.22f, 0.28f, 0.34f)
        emissive.addTaperedCylinderY(tankX, 1.18f, tankZ, 3.1f, 3.1f, 0.35f, 14, 0.12f, 0.86f, 1.0f)
        emissive.addTaperedCylinderY(tankX, 9.2f, tankZ, 3.1f, 3.1f, 0.45f, 14, 0.12f, 0.86f, 1.0f)
        metal.addTaperedCylinderY(tankX, 9.6f, tankZ, 3.9f, 3.5f, 1.8f, 14, 0.20f, 0.26f, 0.32f)
        // Overhead conduit pipes radiating from tank cap to ceiling
        for (i in 0 until 4) {
            val a = i * (Math.PI.toFloat() * 0.5f) + 0.78f
            metal.addOrientedSegment(tankX + cos(a) * 2.8f, 11.2f, tankZ + sin(a) * 2.8f, tankX + cos(a) * 3.8f, hallH, tankZ + sin(a) * 3.8f, 0.38f, 0.38f, 6, 0.24f, 0.30f, 0.38f)
        }
        // Thin vertical steel containment ribs (leaves clear view of live rotating DNA helix!)
        for (i in 0 until 6) {
            val a = i * (Math.PI.toFloat() / 3f)
            metal.addTaperedCylinderY(tankX + cos(a) * 2.95f, 1.2f, tankZ + sin(a) * 2.95f, 0.12f, 0.12f, 8.2f, 5, 0.34f, 0.44f, 0.52f)
        }
        obstacles.add(AabbObstacle(tankX - 3.9f, tankX + 3.9f, tankZ - 3.9f, tankZ + 3.9f, 10f))

        // Flanking specimen containment pods with silhouetted specimen bodies suspended inside
        listOf(-15f to -14f, 15f to -14f).forEach { (pxOff, pzOff) ->
            val px = cx + pxOff; val pz = cz + pzOff
            metal.addTaperedCylinderY(px, 0f, pz, 2.3f, 2.1f, 0.9f, 10, 0.20f, 0.26f, 0.32f)
            emissive.addTaperedCylinderY(px, 0.9f, pz, 1.6f, 1.6f, 0.25f, 10, 0.10f, 0.82f, 1.0f)
            emissive.addTaperedCylinderY(px, 6.2f, pz, 1.6f, 1.6f, 0.30f, 10, 0.10f, 0.82f, 1.0f)
            metal.addTaperedCylinderY(px, 6.5f, pz, 2.1f, 1.9f, 1.2f, 10, 0.20f, 0.26f, 0.32f)
            // Floating dark specimen silhouette inside pod
            concrete.addEllipsoid(px, 3.6f, pz, 0.48f, 1.15f, 0.36f, 5, 7, 0.08f, 0.18f, 0.26f)
            concrete.addEllipsoid(px, 5.05f, pz, 0.30f, 0.34f, 0.30f, 4, 6, 0.08f, 0.18f, 0.26f)
            obstacles.add(AabbObstacle(px - 2.3f, px + 2.3f, pz - 2.3f, pz + 2.3f, 7f))
        }

        // Elevated perimeter catwalk mezzanine with yellow safety railings
        val catY = 6.2f
        listOf(-30f, 30f).forEach { sxOff ->
            val sx = cx + sxOff
            metal.addBox(sx, catY, cz - 14f, 6.2f, 0.35f, 34f, 0.22f, 0.26f, 0.30f)
            emissive.addBox(sx - (if (sxOff > 0) 2.95f else -2.95f), catY + 0.95f, cz - 14f, 0.18f, 0.14f, 34f, 0.96f, 0.80f, 0.14f)
            for (pzOff in listOf(-28f, -14f, 0f)) {
                metal.addTaperedCylinderY(sx, 0f, cz + pzOff, 0.45f, 0.45f, catY, 6, 0.26f, 0.32f, 0.38f)
                obstacles.add(AabbObstacle(sx - 0.6f, sx + 0.6f, cz + pzOff - 0.6f, cz + pzOff + 0.6f, catY))
            }
        }

        // 6 glowing cyan computer consoles around lab floor
        val consoles = listOf(
            -11f to -4f, 11f to -4f,
            -21f to -6f, 21f to -6f,
            -13f to 16f, 13f to 16f
        )
        consoles.take(if (detail >= 0.55f) 6 else 4).forEach { (ox, oz) ->
            val bx = cx + ox; val bz = cz + oz
            metal.addBox(bx, 0.72f, bz, 3.6f, 1.44f, 1.5f, 0.22f, 0.28f, 0.34f)
            emissive.addBox(bx - 0.8f, 2.0f, bz - 0.2f, 1.5f, 1.05f, 0.14f, 0.12f, 0.82f, 1.0f)
            emissive.addBox(bx + 0.8f, 2.0f, bz - 0.2f, 1.5f, 1.05f, 0.14f, 0.10f, 0.65f, 1.0f)
            obstacles.add(AabbObstacle(bx - 1.8f, bx + 1.8f, bz - 0.8f, bz + 0.8f, 2.4f))
        }
    }

    /** 4. القاعدة العسكرية: Fortified concrete gatehouse, twin watchtowers, walk-in arched hangar, sandbags, Humvees & radio mast. */
    private fun buildMilitaryBase(
        cx: Float, cz: Float, ac: FloatArray, detail: Float,
        concrete: MeshBuilder, metal: MeshBuilder, bark: MeshBuilder, emissive: MeshBuilder,
        obstacles: MutableList<AabbObstacle>
    ) {
        // Fortified concrete perimeter gate walls flanking an open central roadway (z = cz - 24f)
        val gz = cz - 24f
        concrete.addBox(cx - 26f, 3.4f, gz, 34f, 6.8f, 2.6f, 0.42f, 0.40f, 0.34f, 0.3f)
        concrete.addBox(cx + 26f, 3.4f, gz, 34f, 6.8f, 2.6f, 0.42f, 0.40f, 0.34f, 0.3f)
        // Overhead fortified gatehouse lintel beam (high enough to walk/drive underneath!)
        concrete.addBox(cx, 7.6f, gz, 18.4f, 2.2f, 3.0f, 0.38f, 0.36f, 0.30f)
        emissive.addBox(cx, 6.8f, gz + 1.58f, 8.2f, 0.48f, 0.18f, ac[0], ac[1], ac[2])
        obstacles.add(AabbObstacle(cx - 43f, cx - 9f, gz - 1.5f, gz + 1.5f, 6.8f))
        obstacles.add(AabbObstacle(cx + 9f, cx + 43f, gz - 1.5f, gz + 1.5f, 6.8f))

        // Twin tall concrete guard watchtowers flanking gatehouse
        listOf(-11.5f to -24f, 11.5f to -24f).forEach { (ox, oz) ->
            val tx = cx + ox; val tz = cz + oz
            addLatticeTower(concrete, tx, tz, 2.4f, 2.0f, 11.0f, 3, 0.46f, 0.44f, 0.38f, 0.32f)
            concrete.addBox(tx, 12.6f, tz, 5.4f, 3.2f, 5.4f, 0.44f, 0.42f, 0.34f)
            emissive.addBox(tx, 13.0f, tz + 2.76f, 3.4f, 0.85f, 0.14f, 0.98f, 0.82f, 0.38f)
            concrete.addBox(tx, 14.5f, tz, 6.0f, 0.6f, 6.0f, 0.34f, 0.32f, 0.26f)
            obstacles.add(AabbObstacle(tx - 2.6f, tx + 2.6f, tz - 2.6f, tz + 2.6f, 14f))
        }

        // Walk-in arched corrugated steel Aircraft/Vehicle Hangar on right side (+X)
        val hx = cx + 28f; val hz = cz + 12f
        val hw = 18f; val hd = 16f
        metal.addBox(hx - hw * 0.5f, 4.2f, hz, 0.9f, 8.4f, hd, 0.38f, 0.40f, 0.34f)
        metal.addBox(hx + hw * 0.5f, 4.2f, hz, 0.9f, 8.4f, hd, 0.38f, 0.40f, 0.34f)
        metal.addBox(hx, 4.2f, hz + hd * 0.5f, hw, 8.4f, 0.9f, 0.36f, 0.38f, 0.32f)
        metal.addBox(hx, 8.6f, hz, hw + 1.2f, 0.9f, hd + 0.8f, 0.32f, 0.35f, 0.30f) // hangar roof slab
        metal.addBox(hx, 9.6f, hz, hw * 0.72f, 1.3f, hd * 0.98f, 0.30f, 0.33f, 0.28f) // arched crown
        emissive.addBox(hx, 8.2f, hz - hd * 0.5f - 0.1f, 6.4f, 0.45f, 0.2f, 0.96f, 0.72f, 0.18f)
        // Side/back walls only so player walks RIGHT INTO the hangar!
        obstacles.add(AabbObstacle(hx - hw * 0.5f - 0.5f, hx - hw * 0.5f + 0.5f, hz - hd * 0.5f, hz + hd * 0.5f, 8.4f))
        obstacles.add(AabbObstacle(hx + hw * 0.5f - 0.5f, hx + hw * 0.5f + 0.5f, hz - hd * 0.5f, hz + hd * 0.5f, 8.4f))
        obstacles.add(AabbObstacle(hx - hw * 0.5f, hx + hw * 0.5f, hz + hd * 0.5f - 0.5f, hz + hd * 0.5f + 0.5f, 8.4f))

        // Tall comms radar tower with waving red/blue flag behind hangar
        val rtx = cx + 32f; val rtz = cz - 38f
        addLatticeTower(metal, rtx, rtz, 2.2f, 0.6f, 22f, 6, 0.34f, 0.36f, 0.38f, 0.16f)
        emissive.addEllipsoid(rtx, 22.4f, rtz, 0.45f, 0.45f, 0.45f, 3, 5, 1.0f, 0.18f, 0.14f)
        metal.addBox(rtx + 1.8f, 20.5f, rtz, 3.2f, 1.6f, 0.12f, 0.78f, 0.18f, 0.18f) // military banner

        // Barracks building on left side (-X)
        addBuilding(concrete, metal, bark, emissive, cx - 28f, cz + 14f, 16f, 12f, 8.4f, 0.44f, 0.42f, 0.34f, ac, detail, 2, withAwning = true, withRooftopGear = false)
        obstacles.add(AabbObstacle(cx - 36f, cx - 20f, cz + 8f, cz + 20f, 8.4f))

        // Armored Humvees & cargo trucks
        addVehicle(metal, emissive, cx - 10.5f, cz - 11f, 0.56f, 0.52f, 0.36f, isHumvee = true)
        obstacles.add(AabbObstacle(cx - 12f, cx - 9f, cz - 13.5f, cz - 8.5f, 2.2f))
        addVehicle(metal, emissive, cx + 11f, cz - 10f, 0.34f, 0.38f, 0.24f, isHumvee = true)
        obstacles.add(AabbObstacle(cx + 9.5f, cx + 12.5f, cz - 12.5f, cz - 7.5f, 2.2f))
        addVehicle(metal, emissive, cx + 28f, cz + 11f, 0.32f, 0.36f, 0.22f, isTruck = true)
        obstacles.add(AabbObstacle(cx + 26.8f, cx + 29.2f, cz + 8f, cz + 14f, 2.1f))

        // Sandbag bunker rows framing courtyard
        listOf(-15f to -19f, 15f to -19f, -15f to 2.5f, 15f to 2.5f).forEach { (sx, sz) ->
            for (r in 0..2) {
                concrete.addBox(cx + sx, 0.35f + r * 0.42f, cz + sz, 4.6f, 0.40f, 1.15f, 0.56f, 0.50f, 0.36f, 0.6f)
            }
            obstacles.add(AabbObstacle(cx + sx - 2.3f, cx + sx + 2.3f, cz + sz - 0.7f, cz + sz + 0.7f, 1.6f))
        }
        addCrateStack(bark, metal, cx + 18f, cz + 18f, 3)
    }

    /** 5. المستشفى المهجور: Iconic HOSPITAL building w/ giant red cross, walk-under entrance canopy, 3 ambulances & triage tent. */
    private fun buildAbandonedHospital(
        cx: Float, cz: Float, ac: FloatArray, detail: Float, veg: Float,
        concrete: MeshBuilder, metal: MeshBuilder, bark: MeshBuilder, foliage: MeshBuilder, emissive: MeshBuilder,
        obstacles: MutableList<AabbObstacle>
    ) {
        // Main iconic Hospital wing straight ahead (-Z) facing the player!
        val hx = cx; val hz = cz - 28f
        val hw = 34f; val hd = 16f; val hh = 15.5f
        addBuilding(concrete, metal, bark, emissive, hx, hz, hw, hd, hh, 0.68f, 0.71f, 0.72f, ac, detail, 1, withAwning = false, withRooftopGear = true)
        // Giant glowing Red Cross emblem prominently mounted on front facade + roof sign
        emissive.addBox(hx, hh - 2.0f, hz + hd * 0.5f + 0.35f, 1.6f, 5.2f, 0.45f, 0.96f, 0.14f, 0.14f)
        emissive.addBox(hx, hh - 2.0f, hz + hd * 0.5f + 0.35f, 5.2f, 1.6f, 0.45f, 0.96f, 0.14f, 0.14f)
        emissive.addBox(hx, hh + 2.0f, hz + hd * 0.5f - 0.4f, 12.0f, 1.6f, 0.6f, 0.96f, 0.16f, 0.16f)
        if (veg > 0.35f) addWallIvy(foliage, hx, hz, hw, hd, hh, 4)
        obstacles.add(AabbObstacle(hx - hw * 0.5f, hx + hw * 0.5f, hz - hd * 0.5f, hz + hd * 0.5f, hh))

        // Walk-under Porte-Cochère ambulance entrance canopy with pillars
        val canopyZ = hz + hd * 0.5f + 4.8f
        concrete.addBox(hx, 4.8f, canopyZ, 12.4f, 1.2f, 8.6f, 0.62f, 0.66f, 0.68f, 0.3f)
        emissive.addBox(hx, 4.18f, canopyZ, 8.2f, 0.15f, 4.4f, 0.92f, 0.96f, 1.0f) // warm clinical ceiling light
        for (px in listOf(hx - 5.2f, hx + 5.2f)) {
            concrete.addBox(px, 2.4f, canopyZ + 3.2f, 0.95f, 4.8f, 0.95f, 0.58f, 0.62f, 0.64f)
            obstacles.add(AabbObstacle(px - 0.6f, px + 0.6f, canopyZ + 2.6f, canopyZ + 3.8f, 4.8f))
        }

        // Flanking Quarantine Wing buildings
        addBuilding(concrete, metal, bark, emissive, cx - 32f, cz + 14f, 14f, 14f, 11.5f, 0.62f, 0.66f, 0.66f, ac, detail, 2, withAwning = true)
        obstacles.add(AabbObstacle(cx - 39f, cx - 25f, cz + 7f, cz + 21f, 11.5f))

        // 3 White-and-Red Ambulances with flashing lightbars
        addVehicle(metal, emissive, cx - 12.5f, cz - 10f, 0.90f, 0.92f, 0.94f, hasLightbar = true, isAmbulance = true)
        obstacles.add(AabbObstacle(cx - 13.8f, cx - 11.2f, cz - 12.9f, cz - 7.1f, 2.4f))
        addVehicle(metal, emissive, cx + 11.5f, cz - 10f, 0.90f, 0.92f, 0.94f, hasLightbar = true, isAmbulance = true)
        obstacles.add(AabbObstacle(cx + 10.2f, cx + 12.8f, cz - 12.9f, cz - 7.1f, 2.4f))
        addVehicle(metal, emissive, cx + 10.5f, cz + 16f, 0.90f, 0.92f, 0.94f, hasLightbar = true, isAmbulance = true)
        obstacles.add(AabbObstacle(cx + 9.2f, cx + 11.8f, cz + 13.1f, cz + 18.9f, 2.4f))

        // Walk-in Olive Field Quarantine Triage Tent on right (+X)
        val tx = cx + 26f; val tz = cz + 14f
        foliage.addBox(tx - 4.4f, 2.0f, tz, 0.35f, 4.0f, 9.2f, 0.30f, 0.34f, 0.24f)
        foliage.addBox(tx + 4.4f, 2.0f, tz, 0.35f, 4.0f, 9.2f, 0.30f, 0.34f, 0.24f)
        foliage.addBox(tx, 2.0f, tz + 4.6f, 9.0f, 4.0f, 0.35f, 0.30f, 0.34f, 0.24f)
        foliage.addPyramid(tx, 4.0f, tz, 6.8f, 3.0f, 4, 0.34f, 0.38f, 0.26f)
        emissive.addBox(tx, 3.6f, tz - 4.65f, 1.4f, 0.4f, 0.2f, 0.96f, 0.16f, 0.16f)
        obstacles.add(AabbObstacle(tx - 4.6f, tx - 4.1f, tz - 4.6f, tz + 4.6f, 4f))
        obstacles.add(AabbObstacle(tx + 4.1f, tx + 4.6f, tz - 4.6f, tz + 4.6f, 4f))
        obstacles.add(AabbObstacle(tx - 4.6f, tx + 4.6f, tz + 4.3f, tz + 4.8f, 4f))

        addCrateStack(bark, metal, cx - 5.5f, cz - 8.5f, 3)
        addCrateStack(bark, metal, cx + 24f, cz + 16f, 2)
        if (veg > 0.3f) {
            addTree(bark, foliage, cx - 23f, cz - 14f, 1.05f, false, 3)
            obstacles.add(AabbObstacle.fromCenter(cx - 23f, cz - 14f, 1.2f, 1.2f, 5.5f))
            addTree(bark, foliage, cx + 24f, cz - 14f, 1.1f, false, 5)
            obstacles.add(AabbObstacle.fromCenter(cx + 24f, cz - 14f, 1.25f, 1.25f, 5.7f))
        }
    }

    /** 6. المنطقة الصناعية: 4 towering smokestacks, huge oil silos + pipes, yellow gantry crane, containers & forklift. */
    private fun buildIndustrialZone(
        cx: Float, cz: Float, ac: FloatArray, detail: Float,
        concrete: MeshBuilder, metal: MeshBuilder, bark: MeshBuilder, emissive: MeshBuilder,
        obstacles: MutableList<AabbObstacle>
    ) {
        // 4 Towering Red-and-White Banded Smokestacks (animated smoke plumes rise from tops!)
        val stacks = listOf(-24f to -28f, -10f to -34f, 14f to -34f, 28f to -28f)
        stacks.forEachIndexed { idx, (ox, oz) ->
            val sx = cx + ox; val sz = cz + oz
            val sh = 24f + (idx % 2) * 5f
            metal.addTaperedCylinderY(sx, 0f, sz, 2.5f, 1.45f, sh, 12, 0.36f, 0.34f, 0.32f)
            // Signature red/white aviation warning stripes near top
            emissive.addTaperedCylinderY(sx, sh - 6.0f, sz, 1.72f, 1.62f, 1.6f, 12, 0.90f, 0.18f, 0.14f)
            emissive.addTaperedCylinderY(sx, sh - 3.0f, sz, 1.56f, 1.48f, 1.5f, 12, 0.92f, 0.92f, 0.90f)
            obstacles.add(AabbObstacle(sx - 2.6f, sx + 2.6f, sz - 2.6f, sz + 2.6f, sh))
        }

        // Giant Steel Oil & Chemical Silos connected by overhead pipelines
        listOf(-30f to -14f, -18f to -18f, 28f to 14f).forEach { (ox, oz) ->
            val tx = cx + ox; val tz = cz + oz
            metal.addTaperedCylinderY(tx, 0f, tz, 4.8f, 4.8f, 10.5f, 14, 0.46f, 0.40f, 0.34f)
            metal.addDome(tx, 10.5f, tz, 4.8f, 2.4f, 12, 0.42f, 0.36f, 0.30f)
            obstacles.add(AabbObstacle(tx - 4.9f, tx + 4.9f, tz - 4.9f, tz + 4.9f, 12f))
        }
        // Horizontal connecting steel pipes between silos
        metal.addOrientedSegment(cx - 30f, 7.6f, cz - 14f, cx - 18f, 7.6f, cz - 18f, 0.55f, 0.55f, 8, 0.52f, 0.44f, 0.36f)
        metal.addOrientedSegment(cx - 18f, 7.6f, cz - 18f, cx - 10f, 7.6f, cz - 34f, 0.50f, 0.50f, 8, 0.52f, 0.44f, 0.36f)

        // Yellow Steel Lattice Gantry Crane Frame ahead-center
        val gx = cx + 10f; val gz = cz - 16f
        addLatticeTower(metal, gx - 5f, gz, 1.3f, 0.9f, 16f, 5, 0.92f, 0.68f, 0.14f, 0.16f)
        addLatticeTower(metal, gx + 5f, gz, 1.3f, 0.9f, 16f, 5, 0.92f, 0.68f, 0.14f, 0.16f)
        metal.addBox(gx, 16.4f, gz, 14.5f, 1.2f, 1.8f, 0.92f, 0.68f, 0.14f)
        obstacles.add(AabbObstacle(gx - 6.2f, gx - 3.8f, gz - 1.3f, gz + 1.3f, 16f))
        obstacles.add(AabbObstacle(gx + 3.8f, gx + 6.2f, gz - 1.3f, gz + 1.3f, 16f))

        // Stacked Red, Blue & Orange Shipping Containers
        addShippingContainer(metal, cx + 22f, cz - 12f, 0f, false, 0.68f, 0.18f, 0.16f)
        addShippingContainer(metal, cx + 22f, cz - 12f, 2.9f, false, 0.18f, 0.36f, 0.62f)
        addShippingContainer(metal, cx - 26f, cz + 16f, 0f, true, 0.72f, 0.36f, 0.14f)
        addShippingContainer(metal, cx - 26f, cz + 19.2f, 0f, true, 0.18f, 0.38f, 0.60f)
        obstacles.add(AabbObstacle(cx + 20.5f, cx + 23.5f, cz - 16.3f, cz - 7.7f, 5.8f))
        obstacles.add(AabbObstacle(cx - 30.3f, cx - 21.7f, cz + 14.5f, cz + 20.8f, 3.0f))

        // Yellow Industrial Forklift Truck near player road
        val fx = cx - 9.5f; val fz = cz - 11f
        metal.addBox(fx, 0.72f, fz, 1.65f, 0.92f, 2.6f, 0.92f, 0.72f, 0.14f) // yellow chassis
        metal.addBox(fx, 1.65f, fz - 0.35f, 1.48f, 1.25f, 1.5f, 0.16f, 0.17f, 0.18f) // roll cage
        metal.addBox(fx - 0.42f, 1.8f, fz + 1.45f, 0.16f, 2.8f, 0.16f, 0.18f, 0.19f, 0.20f) // mast L
        metal.addBox(fx + 0.42f, 1.8f, fz + 1.45f, 0.16f, 2.8f, 0.16f, 0.18f, 0.19f, 0.20f) // mast R
        metal.addBox(fx - 0.42f, 0.42f, fz + 2.25f, 0.16f, 0.10f, 1.55f, 0.28f, 0.28f, 0.30f) // fork L
        metal.addBox(fx + 0.42f, 0.42f, fz + 2.25f, 0.16f, 0.10f, 1.55f, 0.28f, 0.28f, 0.30f) // fork R
        for (sx in listOf(-0.82f, 0.82f)) {
            metal.addWheelX(fx + sx, 0.36f, fz + 0.85f, 0.36f, 0.26f, 8, 0.08f, 0.08f, 0.09f)
            metal.addWheelX(fx + sx, 0.30f, fz - 0.95f, 0.30f, 0.22f, 8, 0.08f, 0.08f, 0.09f)
        }
        obstacles.add(AabbObstacle(fx - 1.0f, fx + 1.0f, fz - 1.5f, fz + 2.8f, 2.4f))

        // Clusters of orange/yellow industrial oil drums
        listOf(12f to 10f, 13.3f to 10.2f, 12.6f to 11.4f, -13f to 10f, -11.7f to 10.3f).forEachIndexed { idx, (ox, oz) ->
            metal.addTaperedCylinderY(cx + ox, 0f, cz + oz, 0.46f, 0.46f, 1.15f, 8, if (idx % 2 == 0) 0.82f else 0.78f, if (idx % 2 == 0) 0.34f else 0.62f, 0.14f)
            obstacles.add(AabbObstacle.fromCenter(cx + ox, cz + oz, 0.92f, 0.92f, 1.15f))
        }
        addFireCluster(metal, emissive, cx + 12f, cz + 14f, 1.0f, withBarrel = true)
        obstacles.add(AabbObstacle.fromCenter(cx + 12f, cz + 14f, 1.05f, 1.05f, 1.3f))
    }

    /** 7. القرية المصابة: Golden sunset cobblestone square, church steeple, rotating windmill, terracotta cottages & market stalls. */
    private fun buildInfectedVillage(
        cx: Float, cz: Float, detail: Float, veg: Float,
        concrete: MeshBuilder, metal: MeshBuilder, bark: MeshBuilder, foliage: MeshBuilder, emissive: MeshBuilder,
        obstacles: MutableList<AabbObstacle>
    ) {
        // Iconic Tall Stone Village Church Bell Tower straight ahead-left
        val chx = cx - 18f; val chz = cz - 28f
        concrete.addBox(chx, 5.2f, chz, 12f, 10.4f, 18f, 0.62f, 0.56f, 0.48f, 0.3f)
        bark.addPyramid(chx, 10.4f, chz, 9.6f, 4.2f, 4, 0.46f, 0.24f, 0.16f)
        // Bell tower + steep steeple spire
        concrete.addBox(chx, 14.5f, chz + 5.5f, 5.8f, 9.2f, 5.8f, 0.58f, 0.52f, 0.44f, 0.35f)
        emissive.addBox(chx, 16.5f, chz + 8.5f, 1.8f, 2.6f, 0.16f, 0.96f, 0.76f, 0.36f)
        bark.addPyramid(chx, 19.1f, chz + 5.5f, 4.6f, 8.8f, 4, 0.26f, 0.24f, 0.26f)
        obstacles.add(AabbObstacle(chx - 6.2f, chx + 6.2f, chz - 9.2f, chz + 9.2f, 20f))

        // Iconic Tall Windmill Tower ahead-right (live rotating 4-blade rotor attached in ZombieGlRenderer!)
        val wmx = cx + 18f; val wmz = cz - 28f
        addLatticeTower(bark, wmx, wmz, 3.2f, 1.15f, 15.5f, 5, 0.48f, 0.40f, 0.32f, 0.22f)
        bark.addBox(wmx, 15.8f, wmz, 2.6f, 2.2f, 2.6f, 0.38f, 0.28f, 0.20f)
        obstacles.add(AabbObstacle(wmx - 3.3f, wmx + 3.3f, wmz - 3.3f, wmz + 3.3f, 16f))

        // Charming Two-Story Terracotta-Roofed Cottages framing the village plaza
        listOf(-26f to 16f, 26f to 16f, -34f to -10f, 34f to -10f).forEachIndexed { idx, (ox, oz) ->
            val bx = cx + ox; val bz = cz + oz
            concrete.addBox(bx, 3.4f, bz, 10.6f, 6.8f, 9.6f, if (idx % 2 == 0) 0.66f else 0.60f, if (idx % 2 == 0) 0.56f else 0.49f, 0.42f, 0.32f)
            bark.addPyramid(bx, 6.8f, bz, 8.4f, 5.2f, 4, 0.56f, 0.24f, 0.16f) // terracotta pitched roof
            concrete.addBox(bx + 2.8f, 8.2f, bz - 2.2f, 1.1f, 3.6f, 1.1f, 0.46f, 0.34f, 0.26f) // brick chimney
            bark.addBox(bx, 1.4f, bz + (if (bz < cz) 4.86f else -4.86f), 2.0f, 2.8f, 0.18f, 0.26f, 0.16f, 0.10f)
            val faceSign = if (bz < cz) 1f else -1f
            emissive.addBox(bx - 2.6f, 3.2f, bz + faceSign * 4.88f, 1.5f, 1.4f, 0.14f, 1.0f, 0.72f, 0.28f)
            emissive.addBox(bx + 2.6f, 3.2f, bz + faceSign * 4.88f, 1.5f, 1.4f, 0.14f, 1.0f, 0.72f, 0.28f)
            emissive.addBox(bx, 5.2f, bz + faceSign * 4.88f, 1.5f, 1.3f, 0.14f, 0.96f, 0.68f, 0.24f)
            obstacles.add(AabbObstacle(bx - 5.4f, bx + 5.4f, bz - 4.9f, bz + 4.9f, 7f))
        }

        // Walkable striped Market Stalls along plaza edge
        listOf(-12.5f to -11f, 12.5f to -11f).forEachIndexed { idx, (ox, oz) ->
            val sx = cx + ox; val sz = cz + oz
            bark.addBox(sx - 2.4f, 1.6f, sz - 1.4f, 0.2f, 3.2f, 0.2f, 0.36f, 0.24f, 0.14f)
            bark.addBox(sx + 2.4f, 1.6f, sz - 1.4f, 0.2f, 3.2f, 0.2f, 0.36f, 0.24f, 0.14f)
            bark.addBox(sx - 2.4f, 1.6f, sz + 1.4f, 0.2f, 3.2f, 0.2f, 0.36f, 0.24f, 0.14f)
            bark.addBox(sx + 2.4f, 1.6f, sz + 1.4f, 0.2f, 3.2f, 0.2f, 0.36f, 0.24f, 0.14f)
            emissive.addBox(sx, 3.25f, sz, 5.4f, 0.26f, 3.4f, if (idx == 0) 0.78f else 0.28f, if (idx == 0) 0.26f else 0.56f, 0.20f)
            bark.addBox(sx, 0.65f, sz, 4.4f, 1.1f, 1.1f, 0.48f, 0.34f, 0.20f)
            obstacles.add(AabbObstacle(sx - 2.3f, sx + 2.3f, sz - 0.7f, sz + 0.7f, 1.3f))
        }

        // Rustic wooden pasture fence + parked red farm tractor
        val fz = cz - 19f
        for (px in listOf(-28f, -24f, -20f, -16f, 16f, 20f, 24f, 28f)) {
            bark.addBox(cx + px, 0.65f, fz, 0.24f, 1.3f, 0.24f, 0.42f, 0.28f, 0.16f)
        }
        bark.addBox(cx - 22f, 0.98f, fz, 12.6f, 0.18f, 0.16f, 0.46f, 0.32f, 0.18f)
        bark.addBox(cx - 22f, 0.50f, fz, 12.6f, 0.18f, 0.16f, 0.46f, 0.32f, 0.18f)
        bark.addBox(cx + 22f, 0.98f, fz, 12.6f, 0.18f, 0.16f, 0.46f, 0.32f, 0.18f)
        bark.addBox(cx + 22f, 0.50f, fz, 12.6f, 0.18f, 0.16f, 0.46f, 0.32f, 0.18f)
        // Farm tractor silhouette beside barn/windmill
        val trx = cx + 11.5f; val trz = cz - 23.5f
        metal.addBox(trx, 0.95f, trz, 1.85f, 1.05f, 3.2f, 0.72f, 0.18f, 0.16f)
        metal.addBox(trx, 1.95f, trz - 0.55f, 1.45f, 1.15f, 1.4f, 0.20f, 0.22f, 0.24f)
        metal.addWheelX(trx - 1.05f, 0.78f, trz - 0.7f, 0.78f, 0.42f, 10, 0.08f, 0.08f, 0.09f)
        metal.addWheelX(trx + 1.05f, 0.78f, trz - 0.7f, 0.78f, 0.42f, 10, 0.08f, 0.08f, 0.09f)
        metal.addWheelX(trx - 0.9f, 0.42f, trz + 1.15f, 0.42f, 0.28f, 8, 0.08f, 0.08f, 0.09f)
        metal.addWheelX(trx + 0.9f, 0.42f, trz + 1.15f, 0.42f, 0.28f, 8, 0.08f, 0.08f, 0.09f)
        obstacles.add(AabbObstacle(trx - 1.3f, trx + 1.3f, trz - 1.7f, trz + 1.7f, 2.5f))

        addVehicle(metal, emissive, cx - 10.5f, cz + 14f, 0.42f, 0.36f, 0.28f)
        obstacles.add(AabbObstacle(cx - 11.8f, cx - 9.2f, cz + 11.6f, cz + 16.4f, 1.9f))
        if (veg > 0.25f) {
            listOf(-18f to 22f, 18f to 22f, -32f to -28f, 32f to -28f, 0f to -34f).forEachIndexed { i, (tx, tz) ->
                val sc = 1.05f + (i % 2) * 0.2f
                addTree(bark, foliage, cx + tx, cz + tz, sc, false, i)
                obstacles.add(AabbObstacle.fromCenter(cx + tx, cz + tz, 1.15f * sc, 1.15f * sc, 5.2f * sc))
            }
        }
    }

    /** 8. المنطقة المحظورة: Quarantine perimeter wall, massive yellow/black hazard gate, red flashing sirens & crimson radio tower. */
    private fun buildRestrictedArea(
        cx: Float, cz: Float, ac: FloatArray, detail: Float,
        concrete: MeshBuilder, metal: MeshBuilder, bark: MeshBuilder, emissive: MeshBuilder,
        obstacles: MutableList<AabbObstacle>
    ) {
        // High perimeter quarantine walls + angled barbed-wire posts
        val gz = cz - 22f
        concrete.addBox(cx - 26f, 3.6f, gz, 34f, 7.2f, 2.2f, 0.26f, 0.20f, 0.22f, 0.35f)
        concrete.addBox(cx + 26f, 3.6f, gz, 34f, 7.2f, 2.2f, 0.26f, 0.20f, 0.22f, 0.35f)
        // Massive twin reinforced gate pillars with bright yellow/black radiation hazard stripes
        for (px in listOf(cx - 8.2f, cx + 8.2f)) {
            concrete.addBox(px, 4.4f, gz, 3.6f, 8.8f, 3.6f, 0.28f, 0.22f, 0.24f)
            emissive.addBox(px, 2.2f, gz + 1.88f, 3.2f, 0.9f, 0.16f, 0.96f, 0.78f, 0.10f)
            emissive.addBox(px, 9.2f, gz, 1.1f, 1.1f, 1.1f, 1.0f, 0.16f, 0.16f) // red siren beacon top!
        }
        // Overhead steel quarantine gate gantry + RESTRICTED yellow hazard signboard
        metal.addBox(cx, 8.2f, gz, 19.6f, 1.8f, 2.2f, 0.20f, 0.16f, 0.18f)
        emissive.addBox(cx, 8.2f, gz + 1.25f, 9.8f, 1.35f, 0.18f, 0.98f, 0.78f, 0.10f)
        // Hazard steel door leaves pushed partially open (walkable central gap!)
        metal.addBox(cx - 5.2f, 3.4f, gz, 3.4f, 6.8f, 0.48f, 0.88f, 0.68f, 0.12f)
        metal.addBox(cx + 5.2f, 3.4f, gz, 3.4f, 6.8f, 0.48f, 0.88f, 0.68f, 0.12f)
        obstacles.add(AabbObstacle(cx - 43f, cx - 3.6f, gz - 1.5f, gz + 1.5f, 8.8f))
        obstacles.add(AabbObstacle(cx + 3.6f, cx + 43f, gz - 1.5f, gz + 1.5f, 8.8f))

        // Towering Central Crimson-Lit Lattice Radio/Transmission Tower straight past the gate!
        val rtx = cx; val rtz = cz - 38f
        addLatticeTower(metal, rtx, rtz, 4.4f, 0.9f, 34f, 8, 0.34f, 0.18f, 0.20f, 0.22f)
        emissive.addEllipsoid(rtx, 34.6f, rtz, 0.95f, 0.95f, 0.95f, 4, 6, 1.0f, 0.14f, 0.14f)
        emissive.addTaperedCylinderY(rtx, 18f, rtz, 2.5f, 2.3f, 0.6f, 8, 1.0f, 0.16f, 0.16f)
        obstacles.add(AabbObstacle(rtx - 4.4f, rtx + 4.4f, rtz - 4.4f, rtz + 4.4f, 34f))

        // Flanking dark fallout containment bunkers
        listOf(-26f to 16f, 26f to 16f).forEachIndexed { idx, (ox, oz) ->
            addBuilding(concrete, metal, bark, emissive, cx + ox, cz + oz, 14f, 12f, 10.5f, 0.24f, 0.18f, 0.20f, ac, detail, idx + 7, withAwning = false)
            emissive.addBox(cx + ox, 11.4f, cz + oz, 6.2f, 0.8f, 6.2f, ac[0], ac[1], ac[2])
            obstacles.add(AabbObstacle(cx + ox - 7f, cx + ox + 7f, cz + oz - 6f, cz + oz + 6f, 11f))
        }

        // Yellow radioactive warning signboard near road + toxic glowing barrels
        metal.addBox(cx + 9.5f, 1.8f, cz - 10f, 0.22f, 3.6f, 0.22f, 0.24f, 0.20f, 0.22f)
        emissive.addBox(cx + 9.5f, 2.8f, cz - 9.8f, 2.6f, 1.8f, 0.14f, 0.98f, 0.82f, 0.10f)
        listOf(-10.5f to -14f, -9.2f to -13.6f, 11.2f to -14.5f, -12.5f to 12f).forEach { (ox, oz) ->
            metal.addTaperedCylinderY(cx + ox, 0f, cz + oz, 0.48f, 0.48f, 1.2f, 8, 0.92f, 0.72f, 0.12f)
            emissive.addTaperedCylinderY(cx + ox, 1.18f, cz + oz, 0.42f, 0.42f, 0.12f, 8, 0.72f, 1.0f, 0.18f)
            obstacles.add(AabbObstacle.fromCenter(cx + ox, cz + oz, 0.96f, 0.96f, 1.25f))
        }
        addFireCluster(metal, emissive, cx - 12f, cz - 17f, 1.1f, withBarrel = true)
        obstacles.add(AabbObstacle.fromCenter(cx - 12f, cz - 17f, 1.1f, 1.1f, 1.4f))
    }

    /** 9. المنطقة الثلجية: Snow-capped pine forest, frozen watchtower, glowing hearth cabin, ice lake & rocky peaks. */
    private fun buildSnowMountains(
        cx: Float, cz: Float, veg: Float,
        concrete: MeshBuilder, metal: MeshBuilder, bark: MeshBuilder, foliage: MeshBuilder, emissive: MeshBuilder,
        obstacles: MutableList<AabbObstacle>
    ) {
        // Frozen reflective ice pond behind spawn
        metal.addTiledGround(cx, 0.04f, cz - 18f, 38f, 16f, 6f, 3f, 0.62f, 0.80f, 0.94f)
        // Walkable wooden pier across frozen pond edge
        bark.addBox(cx, 0.36f, cz - 11f, 5.2f, 0.24f, 6.2f, 0.36f, 0.26f, 0.18f)

        // Towering snowy alpine peaks framing the horizon
        listOf(-38f to -46f to 22f, -6f to -50f to 28f, 26f to -48f to 24f, 44f to -28f to 18f).forEach { (pos, h) ->
            val mx = cx + pos.first; val mz = cz + pos.second
            concrete.addPyramid(mx, 0f, mz, 14f, h, 6, 0.44f, 0.50f, 0.58f)
            concrete.addPyramid(mx, h * 0.52f, mz, 7.2f, h * 0.50f, 6, 0.90f, 0.94f, 0.98f)
            obstacles.add(AabbObstacle(mx - 10f, mx + 10f, mz - 10f, mz + 10f, h))
        }

        // Snowy wooden watchtower (walk-under legs!)
        val tx = cx - 18f; val tz = cz - 26f
        addLatticeTower(bark, tx, tz, 2.8f, 2.1f, 10.5f, 4, 0.38f, 0.28f, 0.20f, 0.26f)
        bark.addBox(tx, 10.8f, tz, 5.8f, 0.35f, 5.8f, 0.88f, 0.92f, 0.96f)
        bark.addBox(tx, 12.6f, tz, 4.2f, 3.0f, 4.2f, 0.36f, 0.24f, 0.16f)
        emissive.addBox(tx, 12.9f, tz + 2.18f, 2.2f, 1.0f, 0.14f, 1.0f, 0.80f, 0.34f)
        concrete.addPyramid(tx, 14.1f, tz, 4.0f, 2.4f, 4, 0.92f, 0.95f, 0.99f)
        obstacles.add(AabbObstacle(tx - 2.9f, tx - 2.1f, tz - 2.9f, tz - 2.1f, 5f))
        obstacles.add(AabbObstacle(tx + 2.1f, tx + 2.9f, tz - 2.9f, tz - 2.1f, 5f))
        obstacles.add(AabbObstacle(tx - 2.9f, tx - 2.1f, tz + 2.1f, tz + 2.9f, 5f))
        obstacles.add(AabbObstacle(tx + 2.1f, tx + 2.9f, tz + 2.1f, tz + 2.9f, 5f))

        // Walk-in heated Alpine Research Cabin with glowing hearth window & snow roof
        val kx = cx + 18f; val kz = cz + 14f
        val kw = 11f; val kd = 9f
        bark.addBox(kx - kw * 0.5f, 2.5f, kz, 0.7f, 5.0f, kd, 0.38f, 0.26f, 0.16f)
        bark.addBox(kx + kw * 0.5f, 2.5f, kz, 0.7f, 5.0f, kd, 0.38f, 0.26f, 0.16f)
        bark.addBox(kx, 2.5f, kz + kd * 0.5f, kw, 5.0f, 0.7f, 0.38f, 0.26f, 0.16f)
        bark.addBox(kx, 5.2f, kz, kw + 0.8f, 0.6f, kd + 0.8f, 0.92f, 0.95f, 0.99f)
        concrete.addPyramid(kx, 5.5f, kz, 8.2f, 3.6f, 4, 0.90f, 0.94f, 0.99f)
        emissive.addBox(kx, 2.6f, kz + kd * 0.5f + 0.36f, 2.2f, 1.4f, 0.14f, 1.0f, 0.74f, 0.30f)
        addFireCluster(metal, emissive, kx - 8.5f, kz - 2f, 1.15f, withBarrel = true)
        obstacles.add(AabbObstacle(kx - kw * 0.5f - 0.4f, kx - kw * 0.5f + 0.4f, kz - kd * 0.5f, kz + kd * 0.5f, 5f))
        obstacles.add(AabbObstacle(kx + kw * 0.5f - 0.4f, kx + kw * 0.5f + 0.4f, kz - kd * 0.5f, kz + kd * 0.5f, 5f))
        obstacles.add(AabbObstacle(kx - kw * 0.5f, kx + kw * 0.5f, kz + kd * 0.5f - 0.4f, kz + kd * 0.5f + 0.4f, 5f))

        // Iconic Concrete Mountain Military Bunker "B1" + perimeter wall + shipping containers (matches reference image #1!)
        val bkx = cx + 22f; val bkz = cz - 26f
        concrete.addBox(bkx, 6.2f, bkz, 18f, 12.4f, 14f, 0.56f, 0.56f, 0.58f, 0.28f)
        concrete.addBox(bkx, 12.8f, bkz, 18.8f, 1.1f, 14.8f, 0.88f, 0.92f, 0.96f) // snow roof cap
        // Red B1 bunker identification stripe + narrow horizontal observation slits
        emissive.addBox(bkx - 5.2f, 8.2f, bkz + 7.12f, 2.2f, 3.6f, 0.16f, 0.88f, 0.16f, 0.14f)
        emissive.addBox(bkx - 2.2f, 8.2f, bkz + 7.12f, 1.0f, 3.6f, 0.16f, 0.88f, 0.16f, 0.14f)
        emissive.addBox(bkx, 10.6f, bkz + 7.12f, 14.4f, 0.45f, 0.16f, 0.98f, 0.72f, 0.34f)
        // Reinforced blast wall & courtyard containers
        concrete.addBox(bkx - 10f, 2.8f, bkz + 10.5f, 22f, 5.6f, 1.6f, 0.58f, 0.58f, 0.60f, 0.32f)
        metal.addTaperedCylinderY(bkx + 5.5f, 13.3f, bkz - 3f, 0.14f, 0.05f, 7.2f, 5, 0.24f, 0.26f, 0.28f) // roof antenna
        addShippingContainer(metal, bkx - 14f, bkz + 5f, 0f, false, 0.68f, 0.18f, 0.16f)
        obstacles.add(AabbObstacle.fromCenter(bkx - 14f, bkz + 5f, 2.9f, 8.5f, 2.9f))
        obstacles.add(AabbObstacle(bkx - 9.1f, bkx + 9.1f, bkz - 7.1f, bkz + 7.1f, 13f))
        obstacles.add(AabbObstacle(bkx - 21f, bkx + 1f, bkz + 9.7f, bkz + 11.3f, 5.6f))

        // Snowdrifts & abandoned snowcat SUV
        addVehicle(metal, emissive, cx - 12f, cz + 12f, 0.86f, 0.90f, 0.94f, isHumvee = true)
        obstacles.add(AabbObstacle(cx - 13.3f, cx - 10.7f, cz + 9.5f, cz + 14.5f, 2.0f))

        val treeCount = (18 + (veg * 16).toInt()).coerceIn(18, 34)
        for (i in 0 until treeCount) {
            val angle = i * 0.91f
            val rad = 22f + (i % 5) * 6.5f
            val px = cx + cos(angle) * rad
            val pz = cz + sin(angle) * rad
            if (kotlin.math.abs(px - cx) < 9.5f || kotlin.math.abs(pz - cz) < 9.5f) continue
            if (kotlin.math.abs(px - tx) < 7f && kotlin.math.abs(pz - tz) < 7f) continue
            if (kotlin.math.abs(px - kx) < 8.5f && kotlin.math.abs(pz - kz) < 7.5f) continue
            val sc = 0.92f + (i % 3) * 0.22f
            bark.addTaperedCylinderY(px, 0f, pz, 0.48f * sc, 0.20f * sc, 4.6f * sc, 7, 0.28f, 0.22f, 0.16f)
            foliage.addPyramid(px, 2.6f * sc, pz, 3.6f * sc, 4.8f * sc, 7, 0.16f, 0.34f, 0.32f)
            concrete.addPyramid(px, 4.6f * sc, pz, 2.8f * sc, 3.6f * sc, 7, 0.88f, 0.92f, 0.97f)
            obstacles.add(AabbObstacle(px - 0.9f * sc, px + 0.9f * sc, pz - 0.9f * sc, pz + 0.9f * sc, 5f))
        }
    }

    /** 10. الصحراء الحارقة: Golden dunes, sandstone canyon arches, walk-in outpost shelter, rusted convoy & desert palms. */
    private fun buildScorchedDesert(
        cx: Float, cz: Float, ac: FloatArray, veg: Float,
        concrete: MeshBuilder, metal: MeshBuilder, bark: MeshBuilder, foliage: MeshBuilder, emissive: MeshBuilder,
        obstacles: MutableList<AabbObstacle>
    ) {
        // Towering sandstone canyon buttes & desert dunes
        listOf(-34f to -38f to 16f, 34f to -36f to 18f, -42f to 28f to 14f, 40f to 30f to 15f).forEach { (pos, h) ->
            val dx = cx + pos.first; val dz = cz + pos.second
            concrete.addTaperedCylinderY(dx, 0f, dz, 11.5f, 7.6f, h, 8, 0.72f, 0.50f, 0.30f)
            concrete.addTaperedCylinderY(dx + 4.5f, 0f, dz + 2f, 7.2f, 4.8f, h * 0.65f, 7, 0.66f, 0.44f, 0.26f)
            obstacles.add(AabbObstacle(dx - 9f, dx + 9f, dz - 9f, dz + 9f, h))
        }

        // Dramatic walkable sandstone arch spanning main north road
        val az = cz - 24f
        concrete.addBox(cx - 10f, 5.2f, az, 5.2f, 10.4f, 5.2f, 0.68f, 0.46f, 0.26f)
        concrete.addBox(cx + 10f, 5.2f, az, 5.2f, 10.4f, 5.2f, 0.68f, 0.46f, 0.26f)
        concrete.addBox(cx, 10.8f, az, 26f, 2.8f, 5.6f, 0.74f, 0.52f, 0.30f)
        obstacles.add(AabbObstacle(cx - 12.6f, cx - 7.4f, az - 2.6f, az + 2.6f, 10.4f))
        obstacles.add(AabbObstacle(cx + 7.4f, cx + 12.6f, az - 2.6f, az + 2.6f, 10.4f))

        // Walk-in abandoned concrete Desert Outpost Bunker (front open!)
        val ox = cx - 22f; val oz = cz + 14f
        val ow = 13f; val od = 10f
        concrete.addBox(ox - ow * 0.5f, 2.6f, oz, 0.8f, 5.2f, od, 0.68f, 0.58f, 0.42f)
        concrete.addBox(ox + ow * 0.5f, 2.6f, oz, 0.8f, 5.2f, od, 0.68f, 0.58f, 0.42f)
        concrete.addBox(ox, 2.6f, oz + od * 0.5f, ow, 5.2f, 0.8f, 0.68f, 0.58f, 0.42f)
        concrete.addBox(ox, 5.4f, oz, ow + 1.0f, 0.7f, od + 1.0f, 0.56f, 0.46f, 0.32f)
        metal.addBox(ox, 6.4f, oz, 4.0f, 1.4f, 3.2f, 0.48f, 0.36f, 0.24f)
        emissive.addBox(ox, 4.9f, oz - od * 0.5f - 0.1f, 4.2f, 0.35f, 0.18f, ac[0], ac[1], ac[2])
        obstacles.add(AabbObstacle(ox - ow * 0.5f - 0.4f, ox - ow * 0.5f + 0.4f, oz - od * 0.5f, oz + od * 0.5f, 5.2f))
        obstacles.add(AabbObstacle(ox + ow * 0.5f - 0.4f, ox + ow * 0.5f + 0.4f, oz - od * 0.5f, oz + od * 0.5f, 5.2f))
        obstacles.add(AabbObstacle(ox - ow * 0.5f, ox + ow * 0.5f, oz + od * 0.5f - 0.4f, oz + od * 0.5f + 0.4f, 5.2f))

        // Rusted abandoned armored convoy
        addVehicle(metal, emissive, cx + 14f, cz - 11f, 0.66f, 0.44f, 0.24f, isHumvee = true)
        addVehicle(metal, emissive, cx + 21f, cz + 14f, 0.58f, 0.34f, 0.20f, isTruck = true)
        addFireCluster(metal, emissive, cx + 14f, cz - 8.2f, 1.05f, withBarrel = false)
        obstacles.add(AabbObstacle(cx + 12.7f, cx + 15.3f, cz - 13.5f, cz - 8.5f, 2.0f))
        obstacles.add(AabbObstacle(cx + 19.7f, cx + 22.3f, cz + 11.0f, cz + 17.0f, 2.1f))
        addCrateStack(bark, metal, cx - 10f, cz - 11f, 3)

        // Shimmering desert oasis water pool beside the palm trees
        metal.addEllipsoid(cx - 19f, 0.03f, cz - 17f, 6.2f, 0.08f, 4.6f, 4, 10, 0.14f, 0.52f, 0.68f)
        concrete.addEllipsoid(cx - 19f, 0.02f, cz - 17f, 7.2f, 0.06f, 5.5f, 4, 10, 0.66f, 0.56f, 0.36f)

        // Desert palm trees near outpost oasis
        if (veg > 0.2f) {
            listOf(-12f to 16f, -32f to 12f, 16f to 24f, 28f to -14f, -14f to -18f).forEachIndexed { idx, (pxOff, pzOff) ->
                val px = cx + pxOff; val pz = cz + pzOff
                bark.addTaperedCylinderY(px, 0f, pz, 0.42f, 0.26f, 7.6f, 7, 0.48f, 0.36f, 0.22f)
                obstacles.add(AabbObstacle.fromCenter(px, pz, 0.88f, 0.88f, 7.6f))
                for (k in 0 until 5) {
                    val a = k * 1.25f + idx * 0.4f
                    foliage.addOrientedSegment(px, 7.5f, pz, px + cos(a) * 3.4f, 6.4f, pz + sin(a) * 3.4f, 0.45f, 0.14f, 5, 0.28f, 0.46f, 0.20f)
                }
            }
        }
    }

    /** 11. السواحل والشواطئ: Ocean pier, glowing lighthouse tower, walk-in boathouse, shipping containers & palms. */
    private fun buildCoastZone(
        cx: Float, cz: Float, ac: FloatArray, veg: Float,
        concrete: MeshBuilder, metal: MeshBuilder, bark: MeshBuilder, foliage: MeshBuilder,
        emissive: MeshBuilder, obstacles: MutableList<AabbObstacle>
    ) {
        // Shimmering coastal water band along north edge
        metal.addBox(cx, 0.04f, cz - 36f, 118f, 0.08f, 34f, 0.12f, 0.38f, 0.56f)
        // Wooden pier extending into water
        bark.addBox(cx, 0.35f, cz - 24f, 8.2f, 0.4f, 24f, 0.46f, 0.32f, 0.18f)
        // Iconic coastal lighthouse
        val lx = cx + 22f; val lz = cz - 22f
        concrete.addTaperedCylinderY(lx, 0f, lz, 4.2f, 2.4f, 18f, 10, 0.88f, 0.88f, 0.90f)
        concrete.addTaperedCylinderY(lx, 5.5f, lz, 3.6f, 3.1f, 3.2f, 10, 0.82f, 0.22f, 0.20f)
        emissive.addTaperedCylinderY(lx, 18f, lz, 2.2f, 2.2f, 2.4f, 8, 1.0f, 0.94f, 0.52f)
        metal.addTaperedCylinderY(lx, 20.4f, lz, 2.7f, 0.2f, 2.4f, 8, 0.22f, 0.24f, 0.28f)
        obstacles.add(AabbObstacle(lx - 4.0f, lx + 4.0f, lz - 4.0f, lz + 4.0f, 22f))
        // Walk-in boathouse shed
        val bx = cx - 22f; val bz = cz + 12f
        concrete.addBox(bx - 6.5f, 2.6f, bz, 0.8f, 5.2f, 10f, 0.58f, 0.54f, 0.48f)
        concrete.addBox(bx + 6.5f, 2.6f, bz, 0.8f, 5.2f, 10f, 0.58f, 0.54f, 0.48f)
        concrete.addBox(bx, 2.6f, bz + 5f, 13.8f, 5.2f, 0.8f, 0.58f, 0.54f, 0.48f)
        concrete.addBox(bx, 5.4f, bz, 14.6f, 0.7f, 11f, 0.22f, 0.34f, 0.44f)
        obstacles.add(AabbObstacle(bx - 6.9f, bx - 6.1f, bz - 5f, bz + 5f, 5.2f))
        obstacles.add(AabbObstacle(bx + 6.1f, bx + 6.9f, bz - 5f, bz + 5f, 5.2f))
        obstacles.add(AabbObstacle(bx - 6.5f, bx + 6.5f, bz + 4.6f, bz + 5.4f, 5.2f))
        // Large docked cargo ship hull, bridge & containers + tall blue gantry port crane
        val shx = cx - 22f; val shz = cz - 34f
        metal.addBox(shx, 1.8f, shz, 28f, 3.6f, 8.2f, 0.14f, 0.18f, 0.24f) // dark steel upper hull
        metal.addBox(shx, 0.55f, shz, 27.6f, 1.1f, 8.4f, 0.72f, 0.18f, 0.16f) // red waterline hull
        concrete.addBox(shx - 10f, 6.2f, shz, 5.2f, 5.4f, 6.8f, 0.90f, 0.90f, 0.92f) // ship bridge superstructure
        emissive.addBox(shx - 7.3f, 7.6f, shz, 0.2f, 1.1f, 5.6f, 0.18f, 0.82f, 0.96f) // bridge windows
        addShippingContainer(metal, shx + 1f, shz, 3.6f, true, 0.76f, 0.22f, 0.16f)
        addShippingContainer(metal, shx + 10f, shz, 3.6f, true, 0.18f, 0.46f, 0.72f)
        // Tall blue/yellow Seaport Gantry Crane along dock edge
        val crx = cx + 10f; val crz = cz - 14f
        addLatticeTower(metal, crx - 3.6f, crz, 1.1f, 0.85f, 19f, 5, 0.20f, 0.42f, 0.68f, 0.16f)
        addLatticeTower(metal, crx + 3.6f, crz, 1.1f, 0.85f, 19f, 5, 0.20f, 0.42f, 0.68f, 0.16f)
        metal.addBox(crx, 19.2f, crz - 4.5f, 9.6f, 1.2f, 18f, 0.92f, 0.72f, 0.14f)
        obstacles.add(AabbObstacle(crx - 4.8f, crx - 2.4f, crz - 1.2f, crz + 1.2f, 19f))
        obstacles.add(AabbObstacle(crx + 2.4f, crx + 4.8f, crz - 1.2f, crz + 1.2f, 19f))

        addShippingContainer(metal, cx + 16f, cz + 16f, 0f, true, 0.16f, 0.48f, 0.72f)
        addShippingContainer(metal, cx + 16f, cz + 21f, 0f, true, ac[0], ac[1] * 0.6f, 0.20f)
        obstacles.add(AabbObstacle(cx + 12.2f, cx + 19.8f, cz + 14.5f, cz + 17.5f, 2.8f))
        obstacles.add(AabbObstacle(cx + 11.7f, cx + 20.3f, cz + 19.5f, cz + 22.5f, 2.9f))
        if (veg > 0.2f) {
            listOf(-14f to -12f, -30f to -12f, 32f to 10f).forEachIndexed { idx, (px, pz) ->
                bark.addTaperedCylinderY(cx + px, 0f, cz + pz, 0.38f, 0.24f, 7.2f, 6, 0.46f, 0.34f, 0.22f)
                obstacles.add(AabbObstacle.fromCenter(cx + px, cz + pz, 0.80f, 0.80f, 7.2f))
                for (k in 0 until 5) {
                    val a = k * 1.25f + idx
                    foliage.addOrientedSegment(cx + px, 7.1f, cz + pz, cx + px + cos(a) * 3.1f, 6.2f, cz + pz + sin(a) * 3.1f, 0.42f, 0.12f, 5, 0.22f, 0.48f, 0.22f)
                }
            }
        }
    }

    /** 12. الجبال والممرات: Steep canyon cliffs, walk-in checkpoint bunker, radar dish & supply convoy. */
    private fun buildMountainPass(
        cx: Float, cz: Float, ac: FloatArray, veg: Float,
        concrete: MeshBuilder, metal: MeshBuilder, bark: MeshBuilder, foliage: MeshBuilder,
        emissive: MeshBuilder, obstacles: MutableList<AabbObstacle>
    ) {
        val peaks = listOf(-32f to -28f to 22f, 34f to -24f to 20f, -34f to 28f to 18f, 30f to 26f to 16f)
        peaks.forEach { (pos, h) ->
            val px = cx + pos.first; val pz = cz + pos.second
            concrete.addTaperedCylinderY(px, 0f, pz, h * 0.62f, h * 0.24f, h, 7, 0.36f, 0.34f, 0.32f)
            obstacles.add(AabbObstacle(px - h * 0.38f, px + h * 0.38f, pz - h * 0.38f, pz + h * 0.38f, h))
        }
        // Walk-in rock checkpoint bunker
        val bx = cx - 18f; val bz = cz + 12f
        concrete.addBox(bx - 6f, 2.6f, bz, 0.9f, 5.2f, 9f, 0.42f, 0.40f, 0.38f)
        concrete.addBox(bx + 6f, 2.6f, bz, 0.9f, 5.2f, 9f, 0.42f, 0.40f, 0.38f)
        concrete.addBox(bx, 2.6f, bz + 4.5f, 12.8f, 5.2f, 0.9f, 0.42f, 0.40f, 0.38f)
        concrete.addBox(bx, 5.4f, bz, 13.6f, 0.7f, 10f, 0.32f, 0.32f, 0.34f)
        emissive.addBox(bx, 4.7f, bz - 4.5f, 3.4f, 0.3f, 0.2f, ac[0], ac[1], ac[2])
        obstacles.add(AabbObstacle(bx - 6.45f, bx - 5.55f, bz - 4.5f, bz + 4.5f, 5.2f))
        obstacles.add(AabbObstacle(bx + 5.55f, bx + 6.45f, bz - 4.5f, bz + 4.5f, 5.2f))
        obstacles.add(AabbObstacle(bx - 6f, bx + 6f, bz + 4.05f, bz + 4.95f, 5.2f))
        addVehicle(metal, emissive, cx + 15f, cz - 10f, 0.36f, 0.40f, 0.34f, isHumvee = true)
        obstacles.add(AabbObstacle(cx + 13.6f, cx + 16.4f, cz - 12.5f, cz - 7.5f, 2.0f))
        addCrateStack(bark, metal, cx + 12f, cz + 12f, 3)
        if (veg > 0.2f) {
            listOf(-12f to -14f, 14f to 20f).forEach { (px, pz) ->
                bark.addTaperedCylinderY(cx + px, 0f, cz + pz, 0.35f, 0.22f, 3.8f, 6, 0.32f, 0.22f, 0.14f)
                foliage.addTaperedCylinderY(cx + px, 3.2f, cz + pz, 2.2f, 0.2f, 4.6f, 6, 0.18f, 0.34f, 0.18f)
                obstacles.add(AabbObstacle.fromCenter(cx + px, cz + pz, 0.78f, 0.78f, 4.2f))
            }
        }
    }

    /** 13. الطرق السريعة: Elevated concrete highway overpass, toll booth, stalled convoy & signal gantry. */
    private fun buildHighwayUrban(
        cx: Float, cz: Float, ac: FloatArray, veg: Float,
        concrete: MeshBuilder, metal: MeshBuilder, bark: MeshBuilder, foliage: MeshBuilder,
        emissive: MeshBuilder, obstacles: MutableList<AabbObstacle>
    ) {
        // Overhead highway bridge arch across Z = -18
        concrete.addBox(cx - 22f, 5.5f, cz - 18f, 4.8f, 11f, 5.2f, 0.42f, 0.44f, 0.46f)
        concrete.addBox(cx + 22f, 5.5f, cz - 18f, 4.8f, 11f, 5.2f, 0.42f, 0.44f, 0.46f)
        concrete.addBox(cx, 10.6f, cz - 18f, 50f, 1.8f, 7.6f, 0.36f, 0.38f, 0.40f)
        emissive.addBox(cx, 12.1f, cz - 14.0f, 11f, 1.4f, 0.35f, ac[0], ac[1], ac[2])
        obstacles.add(AabbObstacle(cx - 24.4f, cx - 19.6f, cz - 20.6f, cz - 15.4f, 11f))
        obstacles.add(AabbObstacle(cx + 19.6f, cx + 24.4f, cz - 20.6f, cz - 15.4f, 11f))
        // Stalled multi-lane vehicle convoy
        addVehicle(metal, emissive, cx - 14f, cz + 12f, 0.82f, 0.62f, 0.14f, isTruck = true)
        addVehicle(metal, emissive, cx + 14f, cz + 12f, 0.28f, 0.38f, 0.56f, isHumvee = true)
        addVehicle(metal, emissive, cx + 18f, cz - 10f, 0.72f, 0.24f, 0.22f, isTruck = true)
        obstacles.add(AabbObstacle(cx - 15.4f, cx - 12.6f, cz + 9.0f, cz + 15.0f, 2.2f))
        obstacles.add(AabbObstacle(cx + 12.6f, cx + 15.4f, cz + 9.5f, cz + 14.5f, 2.1f))
        obstacles.add(AabbObstacle(cx + 16.6f, cx + 19.4f, cz - 13.0f, cz - 7.0f, 2.2f))
        addCrateStack(bark, metal, cx - 18f, cz - 10f, 3)
        // Walk-in roadside toll station
        val tx = cx - 22f; val tz = cz + 16f
        concrete.addBox(tx - 5f, 2.5f, tz, 0.7f, 5f, 7f, 0.48f, 0.50f, 0.52f)
        concrete.addBox(tx + 5f, 2.5f, tz, 0.7f, 5f, 7f, 0.48f, 0.50f, 0.52f)
        concrete.addBox(tx, 2.5f, tz + 3.5f, 10.6f, 5f, 0.7f, 0.48f, 0.50f, 0.52f)
        concrete.addBox(tx, 5.2f, tz, 11.4f, 0.6f, 8f, 0.26f, 0.28f, 0.32f)
        obstacles.add(AabbObstacle(tx - 5.35f, tx - 4.65f, tz - 3.5f, tz + 3.5f, 5f))
        obstacles.add(AabbObstacle(tx + 4.65f, tx + 5.35f, tz - 3.5f, tz + 3.5f, 5f))
        obstacles.add(AabbObstacle(tx - 5f, tx + 5f, tz + 3.15f, tz + 3.85f, 5f))
        if (veg > 0.2f) {
            foliage.addGrassCluster(cx + 28f, cz + 20f, 1.3f, 0.20f, 0.38f, 0.16f)
        }
    }
}
