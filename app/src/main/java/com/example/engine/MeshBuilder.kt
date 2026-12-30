package com.example.engine

import com.example.game.model.GraphicsTier
import com.example.game.model.ZoneId
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Interleaved 3D mesh: pos(3), normal(3), uv(2), color(3) = 11 floats per vertex.
 * Lazily uploads vertex data to a static GPU VBO keyed by GL context epoch for high
 * FPS rendering on OpenGL ES 2.0, with safe fallback to client-side vertexBuffer.
 */
class SimpleMesh(val vertexBuffer: FloatBuffer, val vertexCount: Int) {
    @Volatile var vboId: Int = 0
    @Volatile var vboContextEpoch: Int = -1
    @Volatile var vboFailed: Boolean = false

    fun ensureUploaded(contextEpoch: Int): Int {
        if (vertexCount <= 0 || vboFailed) return 0
        if (vboId != 0 && vboContextEpoch == contextEpoch) return vboId
        return try {
            val ids = IntArray(1)
            android.opengl.GLES20.glGenBuffers(1, ids, 0)
            val id = ids[0]
            if (id == 0) {
                vboFailed = true
                0
            } else {
                android.opengl.GLES20.glBindBuffer(android.opengl.GLES20.GL_ARRAY_BUFFER, id)
                vertexBuffer.position(0)
                android.opengl.GLES20.glBufferData(
                    android.opengl.GLES20.GL_ARRAY_BUFFER,
                    vertexCount * STRIDE_BYTES,
                    vertexBuffer,
                    android.opengl.GLES20.GL_STATIC_DRAW
                )
                android.opengl.GLES20.glBindBuffer(android.opengl.GLES20.GL_ARRAY_BUFFER, 0)
                vboId = id
                vboContextEpoch = contextEpoch
                id
            }
        } catch (_: Throwable) {
            vboFailed = true
            0
        }
    }

    fun releaseVbo() {
        val id = vboId
        if (id != 0) {
            runCatching { android.opengl.GLES20.glDeleteBuffers(1, intArrayOf(id), 0) }
        }
        vboId = 0
        vboContextEpoch = -1
        vboFailed = false
    }

    companion object {
        const val FLOATS_PER_VERTEX = 11
        const val STRIDE_BYTES = FLOATS_PER_VERTEX * 4
    }
}

/**
 * Material-grouped chunk meshes for each open-world zone so every surface receives
 * its own procedural PBR-style texture (ground, asphalt, concrete, metal, bark, foliage, emissive).
 */
data class ZoneChunkMeshes(
    val ground: SimpleMesh,
    val road: SimpleMesh,
    val concrete: SimpleMesh,
    val metal: SimpleMesh,
    val bark: SimpleMesh,
    val foliage: SimpleMesh,
    val emissive: SimpleMesh,
    val detailTier: GraphicsTier,
    val water: SimpleMesh = PrimitiveMeshes.emptyMesh,
    val interiorWood: SimpleMesh = PrimitiveMeshes.emptyMesh,
    val interiorWall: SimpleMesh = PrimitiveMeshes.emptyMesh
)

class MeshBuilder(initialFloats: Int = 8192) {
    private var data = FloatArray(initialFloats)
    private var cursor = 0

    val isEmpty: Boolean get() = cursor == 0

    private fun ensure(extra: Int) {
        if (cursor + extra > data.size) {
            val next = FloatArray(maxOf(data.size * 2, cursor + extra))
            System.arraycopy(data, 0, next, 0, cursor)
            data = next
        }
    }

    fun vertex(
        x: Float, y: Float, z: Float,
        nx: Float, ny: Float, nz: Float,
        u: Float, v: Float,
        r: Float, g: Float, b: Float
    ) {
        ensure(SimpleMesh.FLOATS_PER_VERTEX)
        data[cursor++] = x
        data[cursor++] = y
        data[cursor++] = z
        data[cursor++] = nx
        data[cursor++] = ny
        data[cursor++] = nz
        data[cursor++] = u
        data[cursor++] = v
        data[cursor++] = r.coerceIn(0f, 1f)
        data[cursor++] = g.coerceIn(0f, 1f)
        data[cursor++] = b.coerceIn(0f, 1f)
    }

    fun addQuad(
        x0: Float, y0: Float, z0: Float, u0: Float, v0: Float,
        x1: Float, y1: Float, z1: Float, u1: Float, v1: Float,
        x2: Float, y2: Float, z2: Float, u2: Float, v2: Float,
        x3: Float, y3: Float, z3: Float, u3: Float, v3: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float
    ) {
        vertex(x0, y0, z0, nx, ny, nz, u0, v0, r, g, b)
        vertex(x1, y1, z1, nx, ny, nz, u1, v1, r, g, b)
        vertex(x2, y2, z2, nx, ny, nz, u2, v2, r, g, b)
        vertex(x0, y0, z0, nx, ny, nz, u0, v0, r, g, b)
        vertex(x2, y2, z2, nx, ny, nz, u2, v2, r, g, b)
        vertex(x3, y3, z3, nx, ny, nz, u3, v3, r, g, b)
    }

    fun addBox(
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float,
        uvScale: Float = 0.25f,
        topTint: Float = 1.12f,
        sideTint: Float = 0.90f
    ) {
        val hx = sx * 0.5f
        val hy = sy * 0.5f
        val hz = sz * 0.5f
        val x0 = cx - hx; val x1 = cx + hx
        val y0 = cy - hy; val y1 = cy + hy
        val z0 = cz - hz; val z1 = cz + hz

        val tr = (r * topTint).coerceAtMost(1f)
        val tg = (g * topTint).coerceAtMost(1f)
        val tb = (b * topTint).coerceAtMost(1f)
        val sr = (r * sideTint).coerceAtMost(1f)
        val sg = (g * sideTint).coerceAtMost(1f)
        val sb = (b * sideTint).coerceAtMost(1f)

        val ux = (sx * uvScale).coerceAtLeast(0.5f)
        val uy = (sy * uvScale).coerceAtLeast(0.5f)
        val uz = (sz * uvScale).coerceAtLeast(0.5f)

        addQuad(x0, y0, z1, 0f, uy, x1, y0, z1, ux, uy, x1, y1, z1, ux, 0f, x0, y1, z1, 0f, 0f, 0f, 0f, 1f, r, g, b)
        addQuad(x1, y0, z0, 0f, uy, x0, y0, z0, ux, uy, x0, y1, z0, ux, 0f, x1, y1, z0, 0f, 0f, 0f, 0f, -1f, sr, sg, sb)
        addQuad(x1, y0, z1, 0f, uy, x1, y0, z0, uz, uy, x1, y1, z0, uz, 0f, x1, y1, z1, 0f, 0f, 1f, 0f, 0f, sr, sg, sb)
        addQuad(x0, y0, z0, 0f, uy, x0, y0, z1, uz, uy, x0, y1, z1, uz, 0f, x0, y1, z0, 0f, 0f, -1f, 0f, 0f, sr, sg, sb)
        addQuad(x0, y1, z1, 0f, uz, x1, y1, z1, ux, uz, x1, y1, z0, ux, 0f, x0, y1, z0, 0f, 0f, 0f, 1f, 0f, tr, tg, tb)
        addQuad(x0, y0, z0, 0f, 0f, x1, y0, z0, ux, 0f, x1, y0, z1, ux, uz, x0, y0, z1, 0f, uz, 0f, -1f, 0f, sr * 0.55f, sg * 0.55f, sb * 0.55f)
    }

    /** Tapered cylinder along Y axis (great for limbs, trunks, barrels, wheels, torso sculpting). */
    fun addTaperedCylinderY(
        cx: Float, y0: Float, cz: Float,
        rBottom: Float, rTop: Float, height: Float,
        segments: Int,
        r: Float, g: Float, b: Float,
        scaleX: Float = 1f,
        scaleZ: Float = 1f,
        capTop: Boolean = true,
        capBottom: Boolean = true
    ) {
        val y1 = y0 + height
        val step = (Math.PI * 2.0 / segments).toFloat()
        val slope = (rBottom - rTop) / height.coerceAtLeast(0.01f)
        for (i in 0 until segments) {
            val a0 = i * step
            val a1 = (i + 1) * step
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            val nLen = sqrt(1f + slope * slope)
            val n0x = c0 / nLen; val n0z = s0 / nLen; val ny = slope / nLen
            val n1x = c1 / nLen; val n1z = s1 / nLen
            val u0 = i.toFloat() / segments
            val u1 = (i + 1).toFloat() / segments

            val bx0 = cx + c0 * rBottom * scaleX; val bz0 = cz + s0 * rBottom * scaleZ
            val bx1 = cx + c1 * rBottom * scaleX; val bz1 = cz + s1 * rBottom * scaleZ
            val tx0 = cx + c0 * rTop * scaleX; val tz0 = cz + s0 * rTop * scaleZ
            val tx1 = cx + c1 * rTop * scaleX; val tz1 = cz + s1 * rTop * scaleZ

            vertex(bx0, y0, bz0, n0x, ny, n0z, u0, 1f, r, g, b)
            vertex(bx1, y0, bz1, n1x, ny, n1z, u1, 1f, r, g, b)
            vertex(tx1, y1, tz1, n1x, ny, n1z, u1, 0f, r, g, b)

            vertex(bx0, y0, bz0, n0x, ny, n0z, u0, 1f, r, g, b)
            vertex(tx1, y1, tz1, n1x, ny, n1z, u1, 0f, r, g, b)
            vertex(tx0, y1, tz0, n0x, ny, n0z, u0, 0f, r, g, b)

            if (capTop && rTop > 0.001f) {
                val tr = (r * 1.08f).coerceAtMost(1f); val tg = (g * 1.08f).coerceAtMost(1f); val tb = (b * 1.08f).coerceAtMost(1f)
                vertex(cx, y1, cz, 0f, 1f, 0f, 0.5f, 0.5f, tr, tg, tb)
                vertex(tx0, y1, tz0, 0f, 1f, 0f, c0 * 0.5f + 0.5f, s0 * 0.5f + 0.5f, tr, tg, tb)
                vertex(tx1, y1, tz1, 0f, 1f, 0f, c1 * 0.5f + 0.5f, s1 * 0.5f + 0.5f, tr, tg, tb)
            }
            if (capBottom && rBottom > 0.001f) {
                vertex(cx, y0, cz, 0f, -1f, 0f, 0.5f, 0.5f, r * 0.65f, g * 0.65f, b * 0.65f)
                vertex(bx1, y0, bz1, 0f, -1f, 0f, c1 * 0.5f + 0.5f, s1 * 0.5f + 0.5f, r * 0.65f, g * 0.65f, b * 0.65f)
                vertex(bx0, y0, bz0, 0f, -1f, 0f, c0 * 0.5f + 0.5f, s0 * 0.5f + 0.5f, r * 0.65f, g * 0.65f, b * 0.65f)
            }
        }
    }

    /** Smooth ellipsoid (great for sculpted heads, shoulders, helmets, canopies, rocks). */
    fun addEllipsoid(
        cx: Float, cy: Float, cz: Float,
        rx: Float, ry: Float, rz: Float,
        latSteps: Int, lonSteps: Int,
        r: Float, g: Float, b: Float
    ) {
        for (lat in 0 until latSteps) {
            val t0 = (Math.PI * lat / latSteps).toFloat()
            val t1 = (Math.PI * (lat + 1) / latSteps).toFloat()
            val st0 = sin(t0); val ct0 = cos(t0)
            val st1 = sin(t1); val ct1 = cos(t1)
            for (lon in 0 until lonSteps) {
                val p0 = (Math.PI * 2.0 * lon / lonSteps).toFloat()
                val p1 = (Math.PI * 2.0 * (lon + 1) / lonSteps).toFloat()
                val sp0 = sin(p0); val cp0 = cos(p0)
                val sp1 = sin(p1); val cp1 = cos(p1)

                val n00x = st0 * cp0; val n00y = ct0; val n00z = st0 * sp0
                val n10x = st1 * cp0; val n10y = ct1; val n10z = st1 * sp0
                val n11x = st1 * cp1; val n11y = ct1; val n11z = st1 * sp1
                val n01x = st0 * cp1; val n01y = ct0; val n01z = st0 * sp1

                val u0 = lon.toFloat() / lonSteps; val u1 = (lon + 1).toFloat() / lonSteps
                val v0 = lat.toFloat() / latSteps; val v1 = (lat + 1).toFloat() / latSteps
                val shade0 = 0.86f + 0.14f * ((ct0 + 1f) * 0.5f)
                val shade1 = 0.86f + 0.14f * ((ct1 + 1f) * 0.5f)

                vertex(cx + n00x * rx, cy + n00y * ry, cz + n00z * rz, n00x, n00y, n00z, u0, v0, r * shade0, g * shade0, b * shade0)
                vertex(cx + n10x * rx, cy + n10y * ry, cz + n10z * rz, n10x, n10y, n10z, u0, v1, r * shade1, g * shade1, b * shade1)
                vertex(cx + n11x * rx, cy + n11y * ry, cz + n11z * rz, n11x, n11y, n11z, u1, v1, r * shade1, g * shade1, b * shade1)

                vertex(cx + n00x * rx, cy + n00y * ry, cz + n00z * rz, n00x, n00y, n00z, u0, v0, r * shade0, g * shade0, b * shade0)
                vertex(cx + n11x * rx, cy + n11y * ry, cz + n11z * rz, n11x, n11y, n11z, u1, v1, r * shade1, g * shade1, b * shade1)
                vertex(cx + n01x * rx, cy + n01y * ry, cz + n01z * rz, n01x, n01y, n01z, u1, v0, r * shade0, g * shade0, b * shade0)
            }
        }
    }

    /** Horizontal cylinder along X axis (for vehicle wheels, pipes, shoulder armor). */
    fun addWheelX(
        cx: Float, cy: Float, cz: Float,
        radius: Float, width: Float, segments: Int,
        r: Float, g: Float, b: Float
    ) {
        val x0 = cx - width * 0.5f
        val x1 = cx + width * 0.5f
        val step = (Math.PI * 2.0 / segments).toFloat()
        for (i in 0 until segments) {
            val a0 = i * step; val a1 = (i + 1) * step
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            vertex(x0, cy + s0 * radius, cz + c0 * radius, 0f, s0, c0, 0f, 0f, r, g, b)
            vertex(x1, cy + s0 * radius, cz + c0 * radius, 0f, s0, c0, 1f, 0f, r, g, b)
            vertex(x1, cy + s1 * radius, cz + c1 * radius, 0f, s1, c1, 1f, 1f, r, g, b)
            vertex(x0, cy + s0 * radius, cz + c0 * radius, 0f, s0, c0, 0f, 0f, r, g, b)
            vertex(x1, cy + s1 * radius, cz + c1 * radius, 0f, s1, c1, 1f, 1f, r, g, b)
            vertex(x0, cy + s1 * radius, cz + c1 * radius, 0f, s1, c1, 0f, 1f, r, g, b)
            // Hub caps
            vertex(x1, cy, cz, 1f, 0f, 0f, 0.5f, 0.5f, r * 1.4f, g * 1.4f, b * 1.4f)
            vertex(x1, cy + s1 * radius * 0.85f, cz + c1 * radius * 0.85f, 1f, 0f, 0f, 0f, 0f, r * 1.4f, g * 1.4f, b * 1.4f)
            vertex(x1, cy + s0 * radius * 0.85f, cz + c0 * radius * 0.85f, 1f, 0f, 0f, 1f, 0f, r * 1.4f, g * 1.4f, b * 1.4f)

            vertex(x0, cy, cz, -1f, 0f, 0f, 0.5f, 0.5f, r * 1.4f, g * 1.4f, b * 1.4f)
            vertex(x0, cy + s0 * radius * 0.85f, cz + c0 * radius * 0.85f, -1f, 0f, 0f, 1f, 0f, r * 1.4f, g * 1.4f, b * 1.4f)
            vertex(x0, cy + s1 * radius * 0.85f, cz + c1 * radius * 0.85f, -1f, 0f, 0f, 0f, 0f, r * 1.4f, g * 1.4f, b * 1.4f)
        }
    }

    /**
     * Tapered cylinder or spike oriented between any two 3D points (x0,y0,z0) -> (x1,y1,z1).
     * Ideal for diagonal bandoliers, leather harnesses, wavy hair locks, fur collars, claws & Boss spikes.
     */
    fun addOrientedSegment(
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        r0: Float, r1: Float,
        segments: Int,
        r: Float, g: Float, b: Float,
        capEnds: Boolean = true
    ) {
        val dx = x1 - x0; val dy = y1 - y0; val dz = z1 - z0
        val len = sqrt(dx * dx + dy * dy + dz * dz)
        if (len < 0.0001f) return
        val ax = dx / len; val ay = dy / len; val az = dz / len

        // Choose orthonormal basis (u, v) perpendicular to axis a
        val rx = if (kotlin.math.abs(ay) < 0.9f) 0f else 1f
        val ry = if (kotlin.math.abs(ay) < 0.9f) 1f else 0f
        val rz = 0f
        var ux = ry * az - rz * ay
        var uy = rz * ax - rx * az
        var uz = rx * ay - ry * ax
        val uLen = sqrt(ux * ux + uy * uy + uz * uz).coerceAtLeast(0.0001f)
        ux /= uLen; uy /= uLen; uz /= uLen
        val vx = ay * uz - az * uy
        val vy = az * ux - ax * uz
        val vz = ax * uy - ay * ux

        val step = (Math.PI * 2.0 / segments).toFloat()
        for (i in 0 until segments) {
            val a0 = i * step; val a1 = (i + 1) * step
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)

            val n0x = ux * c0 + vx * s0
            val n0y = uy * c0 + vy * s0
            val n0z = uz * c0 + vz * s0
            val n1x = ux * c1 + vx * s1
            val n1y = uy * c1 + vy * s1
            val n1z = uz * c1 + vz * s1

            val p00x = x0 + n0x * r0; val p00y = y0 + n0y * r0; val p00z = z0 + n0z * r0
            val p01x = x0 + n1x * r0; val p01y = y0 + n1y * r0; val p01z = z0 + n1z * r0
            val p10x = x1 + n0x * r1; val p10y = y1 + n0y * r1; val p10z = z1 + n0z * r1
            val p11x = x1 + n1x * r1; val p11y = y1 + n1y * r1; val p11z = z1 + n1z * r1

            val uu0 = i.toFloat() / segments; val uu1 = (i + 1).toFloat() / segments
            val shade0 = 0.88f + 0.12f * ((n0y + 1f) * 0.5f)
            val shade1 = 0.88f + 0.12f * ((n1y + 1f) * 0.5f)

            vertex(p00x, p00y, p00z, n0x, n0y, n0z, uu0, 0f, r * shade0, g * shade0, b * shade0)
            vertex(p01x, p01y, p01z, n1x, n1y, n1z, uu1, 0f, r * shade1, g * shade1, b * shade1)
            vertex(p11x, p11y, p11z, n1x, n1y, n1z, uu1, 1f, r * shade1, g * shade1, b * shade1)

            vertex(p00x, p00y, p00z, n0x, n0y, n0z, uu0, 0f, r * shade0, g * shade0, b * shade0)
            vertex(p11x, p11y, p11z, n1x, n1y, n1z, uu1, 1f, r * shade1, g * shade1, b * shade1)
            vertex(p10x, p10y, p10z, n0x, n0y, n0z, uu0, 1f, r * shade0, g * shade0, b * shade0)

            if (capEnds && r0 > 0.002f) {
                vertex(x0, y0, z0, -ax, -ay, -az, 0.5f, 0.5f, r * 0.72f, g * 0.72f, b * 0.72f)
                vertex(p01x, p01y, p01z, -ax, -ay, -az, c1 * 0.5f + 0.5f, s1 * 0.5f + 0.5f, r * 0.72f, g * 0.72f, b * 0.72f)
                vertex(p00x, p00y, p00z, -ax, -ay, -az, c0 * 0.5f + 0.5f, s0 * 0.5f + 0.5f, r * 0.72f, g * 0.72f, b * 0.72f)
            }
            if (capEnds && r1 > 0.002f) {
                vertex(x1, y1, z1, ax, ay, az, 0.5f, 0.5f, r * 1.05f, g * 1.05f, b * 1.05f)
                vertex(p10x, p10y, p10z, ax, ay, az, c0 * 0.5f + 0.5f, s0 * 0.5f + 0.5f, r * 1.05f, g * 1.05f, b * 1.05f)
                vertex(p11x, p11y, p11z, ax, ay, az, c1 * 0.5f + 0.5f, s1 * 0.5f + 0.5f, r * 1.05f, g * 1.05f, b * 1.05f)
            }
        }
    }

    fun addPyramid(
        cx: Float, yBase: Float, cz: Float,
        radius: Float, height: Float, sides: Int,
        r: Float, g: Float, b: Float
    ) {
        val topY = yBase + height
        val step = (Math.PI * 2.0 / sides).toFloat()
        for (i in 0 until sides) {
            val a0 = i * step; val a1 = (i + 1) * step
            val x0 = cx + cos(a0) * radius; val z0 = cz + sin(a0) * radius
            val x1 = cx + cos(a1) * radius; val z1 = cz + sin(a1) * radius
            val mid = (a0 + a1) * 0.5f
            val nx = cos(mid) * 0.85f; val nz = sin(mid) * 0.85f; val ny = 0.52f
            val shade = 0.84f + 0.16f * ((i % 2).toFloat())
            vertex(x0, yBase, z0, nx, ny, nz, 0f, 1f, r * shade, g * shade, b * shade)
            vertex(cx, topY, cz, nx, ny, nz, 0.5f, 0f, (r * 1.15f).coerceAtMost(1f), (g * 1.15f).coerceAtMost(1f), (b * 1.15f).coerceAtMost(1f))
            vertex(x1, yBase, z1, nx, ny, nz, 1f, 1f, r * shade, g * shade, b * shade)
        }
    }

    fun addDome(
        cx: Float, yBase: Float, cz: Float,
        radius: Float, height: Float, segments: Int,
        r: Float, g: Float, b: Float
    ) {
        val step = (Math.PI * 2.0 / segments).toFloat()
        val ringY = yBase + height * 0.55f
        val ringR = radius * 0.72f
        val topY = yBase + height
        for (i in 0 until segments) {
            val a0 = i * step; val a1 = (i + 1) * step
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            val midC = cos((a0 + a1) * 0.5f); val midS = sin((a0 + a1) * 0.5f)
            addQuad(
                cx + c0 * radius, yBase, cz + s0 * radius, 0f, 1f,
                cx + c1 * radius, yBase, cz + s1 * radius, 1f, 1f,
                cx + c1 * ringR, ringY, cz + s1 * ringR, 1f, 0.3f,
                cx + c0 * ringR, ringY, cz + s0 * ringR, 0f, 0.3f,
                midC * 0.8f, 0.6f, midS * 0.8f,
                r, g, b
            )
            vertex(cx + c0 * ringR, ringY, cz + s0 * ringR, midC * 0.5f, 0.86f, midS * 0.5f, 0f, 0.3f, r, g, b)
            vertex(cx + c1 * ringR, ringY, cz + s1 * ringR, midC * 0.5f, 0.86f, midS * 0.5f, 1f, 0.3f, r, g, b)
            vertex(cx, topY, cz, 0f, 1f, 0f, 0.5f, 0f, (r * 1.2f).coerceAtMost(1f), (g * 1.2f).coerceAtMost(1f), (b * 1.2f).coerceAtMost(1f))
        }
    }

    /** Crossed grass tuft billboard cards for realistic open-world ground vegetation. */
    fun addGrassCluster(cx: Float, cz: Float, scale: Float, r: Float, g: Float, b: Float) {
        val w = 0.55f * scale
        val h = 0.72f * scale
        // Two intersecting slanted quads (double-sided)
        addQuad(cx - w, 0f, cz, 0f, 1f, cx + w, 0f, cz, 1f, 1f, cx + w * 0.65f, h, cz + 0.1f, 1f, 0f, cx - w * 0.65f, h, cz + 0.1f, 0f, 0f, 0f, 0.6f, 0.8f, r, g, b)
        addQuad(cx + w, 0f, cz, 0f, 1f, cx - w, 0f, cz, 1f, 1f, cx - w * 0.65f, h, cz + 0.1f, 1f, 0f, cx + w * 0.65f, h, cz + 0.1f, 0f, 0f, 0f, 0.6f, -0.8f, r, g, b)
        addQuad(cx, 0f, cz - w, 0f, 1f, cx, 0f, cz + w, 1f, 1f, cx + 0.1f, h, cz + w * 0.65f, 1f, 0f, cx + 0.1f, h, cz - w * 0.65f, 0f, 0f, 0.8f, 0.6f, 0f, r * 0.92f, g * 0.95f, b * 0.92f)
        addQuad(cx, 0f, cz + w, 0f, 1f, cx, 0f, cz - w, 1f, 1f, cx + 0.1f, h, cz - w * 0.65f, 1f, 0f, cx + 0.1f, h, cz + w * 0.65f, 0f, 0f, -0.8f, 0.6f, 0f, r * 0.92f, g * 0.95f, b * 0.92f)
    }

    /** Flat textured ground tile with UV repeat. */
    fun addTiledGround(cx: Float, y: Float, cz: Float, sx: Float, sz: Float, uvTilesX: Float, uvTilesZ: Float, r: Float, g: Float, b: Float) {
        val hx = sx * 0.5f; val hz = sz * 0.5f
        addQuad(
            cx - hx, y, cz - hz, 0f, 0f,
            cx - hx, y, cz + hz, 0f, uvTilesZ,
            cx + hx, y, cz + hz, uvTilesX, uvTilesZ,
            cx + hx, y, cz - hz, uvTilesX, 0f,
            0f, 1f, 0f, r, g, b
        )
    }

    fun build(): SimpleMesh {
        val bb = ByteBuffer.allocateDirect(cursor * 4).order(ByteOrder.nativeOrder())
        val fb = bb.asFloatBuffer()
        fb.put(data, 0, cursor)
        fb.position(0)
        return SimpleMesh(fb, cursor / SimpleMesh.FLOATS_PER_VERTEX)
    }
}

object PrimitiveMeshes {
    val emptyMesh: SimpleMesh by lazy { MeshBuilder(16).build() }
    val unitBox: SimpleMesh by lazy {
        MeshBuilder(128).apply { addBox(0f, 0f, 0f, 1f, 1f, 1f, 1f, 1f, 1f, uvScale = 1f) }.build()
    }

    val shadowQuad: SimpleMesh by lazy {
        MeshBuilder(128).apply {
            addQuad(
                -0.5f, 0.045f, -0.5f, 0f, 0f,
                -0.5f, 0.045f, 0.5f, 0f, 1f,
                0.5f, 0.045f, 0.5f, 1f, 1f,
                0.5f, 0.045f, -0.5f, 1f, 0f,
                0f, 1f, 0f, 1f, 1f, 1f
            )
        }.build()
    }

    val beaconRing: SimpleMesh by lazy {
        MeshBuilder(512).apply {
            val seg = 24
            val inner = 0.80f; val outer = 1.0f
            for (i in 0 until seg) {
                val a0 = (i * Math.PI * 2.0 / seg).toFloat()
                val a1 = ((i + 1) * Math.PI * 2.0 / seg).toFloat()
                val c0 = cos(a0); val s0 = sin(a0)
                val c1 = cos(a1); val s1 = sin(a1)
                addQuad(
                    c0 * inner, 0.06f, s0 * inner, 0f, 0f,
                    c0 * outer, 0.06f, s0 * outer, 1f, 0f,
                    c1 * outer, 0.06f, s1 * outer, 1f, 1f,
                    c1 * inner, 0.06f, s1 * inner, 0f, 1f,
                    0f, 1f, 0f, 1f, 1f, 1f
                )
            }
        }.build()
    }

    /** Smooth sky hemisphere dome for atmospheric horizon gradients. */
    val skyDome: SimpleMesh by lazy {
        MeshBuilder(4096).apply {
            val lat = 8
            val lon = 18
            val rad = 240f
            for (i in 0 until lat) {
                val t0 = (Math.PI * 0.5 * i / lat).toFloat()
                val t1 = (Math.PI * 0.5 * (i + 1) / lat).toFloat()
                val st0 = sin(t0); val ct0 = cos(t0)
                val st1 = sin(t1); val ct1 = cos(t1)
                for (j in 0 until lon) {
                    val p0 = (Math.PI * 2.0 * j / lon).toFloat()
                    val p1 = (Math.PI * 2.0 * (j + 1) / lon).toFloat()
                    val cp0 = cos(p0); val sp0 = sin(p0)
                    val cp1 = cos(p1); val sp1 = sin(p1)
                    // Encode zenith factor (0.0 at horizon -> 1.0 at zenith) for per-biome shader gradient
                    val z0 = ct0.coerceIn(0f, 1f)
                    val z1 = ct1.coerceIn(0f, 1f)
                    val c0r = z0; val c0g = z0; val c0b = z0
                    val c1r = z1; val c1g = z1; val c1b = z1
                    // Winding faces inward
                    vertex(st0 * cp0 * rad, ct0 * rad, st0 * sp0 * rad, 0f, 1f, 0f, 0f, 0f, c0r, c0g, c0b)
                    vertex(st1 * cp1 * rad, ct1 * rad, st1 * sp1 * rad, 0f, 1f, 0f, 1f, 1f, c1r, c1g, c1b)
                    vertex(st1 * cp0 * rad, ct1 * rad, st1 * sp0 * rad, 0f, 1f, 0f, 0f, 1f, c1r, c1g, c1b)

                    vertex(st0 * cp0 * rad, ct0 * rad, st0 * sp0 * rad, 0f, 1f, 0f, 0f, 0f, c0r, c0g, c0b)
                    vertex(st0 * cp1 * rad, ct0 * rad, st0 * sp1 * rad, 0f, 1f, 0f, 1f, 0f, c0r, c0g, c0b)
                    vertex(st1 * cp1 * rad, ct1 * rad, st1 * sp1 * rad, 0f, 1f, 0f, 1f, 1f, c1r, c1g, c1b)
                }
            }
        }.build()
    }

    /** Ambient distant patrol helicopter body + tail boom + landing skids. */
    val heliBody: SimpleMesh by lazy {
        MeshBuilder(1536).apply {
            addEllipsoid(0f, 0f, 0f, 1.35f, 1.1f, 3.1f, 5, 8, 0.20f, 0.24f, 0.28f)
            // Cockpit canopy glass
            addEllipsoid(0f, 0.15f, 2.0f, 1.05f, 0.72f, 1.25f, 4, 7, 0.12f, 0.24f, 0.34f)
            // Tail boom & stabilizer fin
            addOrientedSegment(0f, 0.2f, -2.5f, 0f, 0.45f, -7.8f, 0.58f, 0.28f, 6, 0.18f, 0.22f, 0.25f)
            addBox(0f, 1.15f, -7.6f, 0.24f, 1.65f, 1.15f, 0.16f, 0.20f, 0.24f)
            addBox(0f, 0.45f, -6.2f, 2.4f, 0.14f, 0.58f, 0.16f, 0.20f, 0.24f)
            // Landing skids
            addOrientedSegment(-1.05f, -1.25f, -2.1f, -1.05f, -1.25f, 2.2f, 0.10f, 0.10f, 5, 0.14f, 0.14f, 0.16f)
            addOrientedSegment(1.05f, -1.25f, -2.1f, 1.05f, -1.25f, 2.2f, 0.10f, 0.10f, 5, 0.14f, 0.14f, 0.16f)
            addOrientedSegment(-0.85f, -0.7f, -0.8f, -1.05f, -1.25f, -0.8f, 0.08f, 0.08f, 5, 0.14f, 0.14f, 0.16f)
            addOrientedSegment(0.85f, -0.7f, -0.8f, 1.05f, -1.25f, -0.8f, 0.08f, 0.08f, 5, 0.14f, 0.14f, 0.16f)
            addOrientedSegment(-0.85f, -0.7f, 1.1f, -1.05f, -1.25f, 1.1f, 0.08f, 0.08f, 5, 0.14f, 0.14f, 0.16f)
            addOrientedSegment(0.85f, -0.7f, 1.1f, 1.05f, -1.25f, 1.1f, 0.08f, 0.08f, 5, 0.14f, 0.14f, 0.16f)
            // Rotor mast
            addTaperedCylinderY(0f, 0.9f, -0.2f, 0.22f, 0.18f, 0.72f, 6, 0.14f, 0.15f, 0.17f)
        }.build()
    }

    val heliRotor: SimpleMesh by lazy {
        MeshBuilder(256).apply {
            addBox(0f, 0f, 0f, 11.4f, 0.08f, 0.36f, 0.12f, 0.13f, 0.15f)
            addBox(0f, 0f, 0f, 0.36f, 0.08f, 11.4f, 0.12f, 0.13f, 0.15f)
        }.build()
    }

    /** Soft multi-lobed rounded volumetric cloud cluster (replaces boxy clouds). */
    val cloudPuff: SimpleMesh by lazy {
        MeshBuilder(2048).apply {
            addEllipsoid(0f, 0.0f, 0f, 0.56f, 0.22f, 0.38f, 5, 8, 0.98f, 0.98f, 1.0f)
            addEllipsoid(-0.34f, -0.05f, 0.08f, 0.36f, 0.17f, 0.28f, 4, 7, 0.90f, 0.92f, 0.96f)
            addEllipsoid(0.32f, -0.04f, -0.06f, 0.38f, 0.18f, 0.30f, 4, 7, 0.92f, 0.93f, 0.97f)
            addEllipsoid(0.08f, 0.11f, -0.04f, 0.34f, 0.16f, 0.26f, 4, 7, 1.0f, 1.0f, 1.0f)
        }.build()
    }

    /** Crossed tapered translucent rain streak ribbon (replaces boxy rain particles). */
    val rainStreak: SimpleMesh by lazy {
        MeshBuilder(256).apply {
            addQuad(-0.5f, -0.5f, 0f, 0f, 1f, 0.5f, -0.5f, 0f, 1f, 1f, 0.2f, 0.5f, 0f, 1f, 0f, -0.2f, 0.5f, 0f, 0f, 0f, 0f, 0f, 1f, 0.85f, 0.92f, 1.0f)
            addQuad(0.5f, -0.5f, 0f, 0f, 1f, -0.5f, -0.5f, 0f, 1f, 1f, -0.2f, 0.5f, 0f, 1f, 0f, 0.2f, 0.5f, 0f, 0f, 0f, 0f, 0f, -1f, 0.85f, 0.92f, 1.0f)
            addQuad(0f, -0.5f, -0.5f, 0f, 1f, 0f, -0.5f, 0.5f, 1f, 1f, 0f, 0.5f, 0.2f, 1f, 0f, 0f, 0.5f, -0.2f, 0f, 0f, 1f, 0f, 0f, 0.85f, 0.92f, 1.0f)
        }.build()
    }

    /** Smooth low-poly diamond/octahedral mote for snow, ash, spores, dust & sandstorm particles. */
    val softParticle: SimpleMesh by lazy {
        MeshBuilder(512).apply {
            addEllipsoid(0f, 0f, 0f, 0.5f, 0.5f, 0.5f, 3, 5, 1f, 1f, 1f)
        }.build()
    }

    fun buildZoneChunkMesh(zone: ZoneId, tier: GraphicsTier): Pair<ZoneChunkMeshes, List<AabbObstacle>> {
        val ground = MeshBuilder(1024)
        val road = MeshBuilder(2048)
        val concrete = MeshBuilder(28000)
        val metal = MeshBuilder(24000)
        val bark = MeshBuilder(10000)
        val foliage = MeshBuilder(12000)
        val emissive = MeshBuilder(8000)
        val obstacles = mutableListOf<AabbObstacle>()

        ZoneBiomeBuilders.populateZone(
            zone = zone,
            cx = zone.centerX,
            cz = zone.centerZ,
            detail = tier.detailDensity,
            veg = tier.vegetationDensity,
            ground = ground,
            road = road,
            concrete = concrete,
            metal = metal,
            bark = bark,
            foliage = foliage,
            emissive = emissive,
            obstacles = obstacles
        )

        val meshes = ZoneChunkMeshes(
            ground = ground.build(),
            road = road.build(),
            concrete = concrete.build(),
            metal = metal.build(),
            bark = bark.build(),
            foliage = foliage.build(),
            emissive = emissive.build(),
            detailTier = tier
        )
        return meshes to obstacles
    }
}
