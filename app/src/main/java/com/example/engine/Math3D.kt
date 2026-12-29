package com.example.engine

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

object Math3D {
    fun clamp(v: Float, min: Float, max: Float): Float =
        when {
            v < min -> min
            v > max -> max
            else -> v
        }

    fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * clamp(t, 0f, 1f)

    fun normalizeAngleDeg(deg: Float): Float {
        var a = deg % 360f
        if (a > 180f) a -= 360f
        if (a < -180f) a += 360f
        return a
    }

    /** Shortest-arc angular interpolation in degrees for smooth 360° rotation without wrap snapping. */
    fun lerpAngleDeg(current: Float, target: Float, t: Float): Float {
        val diff = normalizeAngleDeg(target - current)
        return normalizeAngleDeg(current + diff * clamp(t, 0f, 1f))
    }

    fun dist2D(ax: Float, az: Float, bx: Float, bz: Float): Float {
        val dx = ax - bx
        val dz = az - bz
        return sqrt(dx * dx + dz * dz)
    }

    fun dist2DSq(ax: Float, az: Float, bx: Float, bz: Float): Float {
        val dx = ax - bx
        val dz = az - bz
        return dx * dx + dz * dz
    }

    fun forwardX(yawDeg: Float): Float = sin(Math.toRadians(yawDeg.toDouble())).toFloat()
    fun forwardZ(yawDeg: Float): Float = cos(Math.toRadians(yawDeg.toDouble())).toFloat()

    /**
     * Right-handed OpenGL screen-right vector: Right = Forward x Up = (-Fz, 0, +Fx).
     * At yaw = 0 (facing +Z with +Y up), screen-right is (-1, 0, 0).
     */
    fun rightX(yawDeg: Float): Float = -cos(Math.toRadians(yawDeg.toDouble())).toFloat()
    fun rightZ(yawDeg: Float): Float = sin(Math.toRadians(yawDeg.toDouble())).toFloat()

    /**
     * Checks horizontal ray-vs-circle hit for fast 2D proximity queries.
     */
    fun rayCircleIntersectDistance(
        ox: Float, oz: Float,
        dirX: Float, dirZ: Float,
        cx: Float, cz: Float,
        radius: Float,
        maxDist: Float
    ): Float? {
        val toX = cx - ox
        val toZ = cz - oz
        val proj = toX * dirX + toZ * dirZ
        if (proj < 0f || proj > maxDist + radius) return null
        val perpSq = (toX * toX + toZ * toZ) - proj * proj
        if (perpSq > radius * radius) return null
        val thc = sqrt((radius * radius - perpSq).coerceAtLeast(0f))
        val hitDist = (proj - thc).coerceAtLeast(0f)
        return if (hitDist <= maxDist) hitDist else null
    }

    /**
     * Unit 3D aim direction vector for OpenGL right-handed shooter coordinates.
     * pitchDeg > 0 tilts aim UP (+Y); pitchDeg < 0 tilts aim DOWN (-Y).
     */
    fun aimDirX(yawDeg: Float, pitchDeg: Float): Float {
        val cp = cos(Math.toRadians(pitchDeg.toDouble())).toFloat()
        return forwardX(yawDeg) * cp
    }

    fun aimDirY(pitchDeg: Float): Float = sin(Math.toRadians(pitchDeg.toDouble())).toFloat()

    fun aimDirZ(yawDeg: Float, pitchDeg: Float): Float {
        val cp = cos(Math.toRadians(pitchDeg.toDouble())).toFloat()
        return forwardZ(yawDeg) * cp
    }

    /**
     * 3D Ray vs vertical cylinder (0 <= y <= height) for accurate horizontal + vertical shooting
     * including headshot detection when hitY >= height * 0.72f.
     */
    fun rayCylinderHit3D(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        cx: Float, baseY: Float, cz: Float,
        radius: Float,
        height: Float,
        maxDist: Float
    ): RayHit3D? {
        val horizLenSq = dx * dx + dz * dz
        val topY = baseY + height

        // Almost vertical ray check
        if (horizLenSq < 1e-6f) {
            val rx = ox - cx
            val rz = oz - cz
            if (rx * rx + rz * rz > radius * radius || kotlin.math.abs(dy) < 1e-6f) return null
            val tTop = (topY - oy) / dy
            val tBot = (baseY - oy) / dy
            val t = listOf(tTop, tBot).filter { it in 0f..maxDist }.minOrNull() ?: return null
            val hy = oy + dy * t
            return RayHit3D(t, ox + dx * t, hy, oz + dz * t, isHeadshot = hy >= baseY + height * 0.72f)
        }

        // Solve quadratic in XZ plane for 3D ray parameter t: |(o + t*d) - c|^2 = r^2
        val rx = ox - cx
        val rz = oz - cz
        val a = horizLenSq
        val b = 2f * (rx * dx + rz * dz)
        val c = rx * rx + rz * rz - radius * radius
        val disc = b * b - 4f * a * c
        if (disc < 0f) return null
        val sqrtDisc = sqrt(disc)
        val t0 = (-b - sqrtDisc) / (2f * a)
        val t1 = (-b + sqrtDisc) / (2f * a)

        val candidates = arrayOf(t0, t1)
        for (t in candidates) {
            if (t >= 0f && t <= maxDist) {
                val hy = oy + dy * t
                if (hy in baseY..topY) {
                    return RayHit3D(
                        distance = t,
                        hitX = ox + dx * t,
                        hitY = hy,
                        hitZ = oz + dz * t,
                        isHeadshot = hy >= baseY + height * 0.72f
                    )
                }
            }
        }

        // Check top cap (head shot from above!)
        if (dy < -1e-4f) {
            val tCap = (topY - oy) / dy
            if (tCap in 0f..maxDist) {
                val hx = ox + dx * tCap
                val hz = oz + dz * tCap
                val ex = hx - cx
                val ez = hz - cz
                if (ex * ex + ez * ez <= radius * radius) {
                    return RayHit3D(tCap, hx, topY, hz, isHeadshot = true)
                }
            }
        }
        return null
    }

    /**
     * 3D Ray vs ground-resting AABB obstacle for realistic wall/building bullet occlusion.
     */
    fun rayAabbIntersectDistance3D(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        box: AabbObstacle,
        maxDist: Float
    ): Float? {
        var tMin = 0f
        var tMax = maxDist

        fun slab(o: Float, d: Float, lo: Float, hi: Float): Boolean {
            if (kotlin.math.abs(d) < 1e-6f) return o in lo..hi
            val inv = 1f / d
            var t1 = (lo - o) * inv
            var t2 = (hi - o) * inv
            if (t1 > t2) {
                val tmp = t1; t1 = t2; t2 = tmp
            }
            tMin = maxOf(tMin, t1)
            tMax = minOf(tMax, t2)
            return tMin <= tMax
        }

        if (!slab(ox, dx, box.minX, box.maxX)) return null
        if (!slab(oy, dy, 0f, box.height)) return null
        if (!slab(oz, dz, box.minZ, box.maxZ)) return null
        return if (tMin in 0f..maxDist) tMin else null
    }

    /**
     * Shared over-the-shoulder camera eye and aim-ray target so renderer crosshair and
     * simulation bullets agree on every frame (horizontal AND vertical!).
     */
    fun computeCameraEye(
        playerX: Float, playerY: Float, playerZ: Float,
        yawDeg: Float, pitchDeg: Float, aimBlend: Float,
        camDist: Float, shoulderOffset: Float
    ): FloatArray {
        val dx = aimDirX(yawDeg, pitchDeg)
        val dy = aimDirY(pitchDeg)
        val dz = aimDirZ(yawDeg, pitchDeg)
        val rx = rightX(yawDeg)
        val rz = rightZ(yawDeg)
        val pivotY = playerY + lerp(1.78f, 1.62f, aimBlend)
        val eyeX = playerX + rx * shoulderOffset - dx * camDist
        val eyeY = maxOf(0.55f, pivotY - dy * camDist)
        val eyeZ = playerZ + rz * shoulderOffset - dz * camDist
        return floatArrayOf(eyeX, eyeY, eyeZ, dx, dy, dz, pivotY)
    }

    const val CAM_DIST_HIP = 6.2f
    const val CAM_DIST_ADS = 3.55f
    const val SHOULDER_OFFSET_HIP = 0.56f
    const val SHOULDER_OFFSET_ADS = 0.48f
}

data class RayHit3D(
    val distance: Float,
    val hitX: Float,
    val hitY: Float,
    val hitZ: Float,
    val isHeadshot: Boolean
)

data class AabbObstacle(
    val minX: Float,
    val maxX: Float,
    val minZ: Float,
    val maxZ: Float,
    val height: Float
) {
    fun overlapsCircle(cx: Float, cz: Float, r: Float): Boolean {
        val closestX = Math3D.clamp(cx, minX, maxX)
        val closestZ = Math3D.clamp(cz, minZ, maxZ)
        val dx = cx - closestX
        val dz = cz - closestZ
        return dx * dx + dz * dz < r * r
    }

    companion object {
        fun fromCenter(cx: Float, cz: Float, widthX: Float, depthZ: Float, height: Float = 2.6f): AabbObstacle =
            AabbObstacle(
                minX = cx - widthX * 0.5f,
                maxX = cx + widthX * 0.5f,
                minZ = cz - depthZ * 0.5f,
                maxZ = cz + depthZ * 0.5f,
                height = height
            )
    }
}
