package com.example.engine

import android.graphics.Bitmap
import android.graphics.Color
import android.opengl.GLES20
import android.opengl.GLUtils
import com.example.data.CrashDiagnostics
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Generates crisp procedural OpenGL ES 2.0 textures directly on device at the active
 * GraphicsTier's resolution (64 / 128 / 256 / 512 px) with optional mipmaps.
 * Zero network downloads and automatic VRAM cleanup when switching tiers.
 */
class ProceduralTextures {
    var whiteTex: Int = 0
    var groundTex: Int = 0
    var roadTex: Int = 0
    var concreteTex: Int = 0
    var metalTex: Int = 0
    var barkTex: Int = 0
    var foliageTex: Int = 0
    var fabricTex: Int = 0
    var shadowTex: Int = 0
    private var builtSize: Int = -1
    private var builtMip: Boolean = false

    fun ensureBuilt(size: Int, useMipmaps: Boolean) {
        val requested = size.coerceIn(128, 1024)
        if (builtSize == requested && builtMip == useMipmaps && groundTex != 0) return
        val candidates = listOf(requested, 512, 256, 128).filter { it <= requested }.distinct()
        for (candidate in candidates) {
            try {
                release()
                val mip = useMipmaps && candidate >= 256
                whiteTex = uploadBitmap(createSolidWhite(), false)
                shadowTex = uploadBitmap(createSoftShadowBitmap(candidate.coerceAtMost(256)), false, clampEdge = true)
                groundTex = uploadBitmap(createGroundBitmap(candidate), mip)
                roadTex = uploadBitmap(createAsphaltBitmap(candidate), mip)
                concreteTex = uploadBitmap(createConcreteBitmap(candidate), mip)
                metalTex = uploadBitmap(createMetalBitmap(candidate), mip)
                barkTex = uploadBitmap(createBarkBitmap(candidate), mip)
                foliageTex = uploadBitmap(createFoliageBitmap(candidate), mip)
                fabricTex = uploadBitmap(createFabricBitmap(candidate.coerceAtMost(512)), mip)
                builtSize = requested
                builtMip = useMipmaps
                return
            } catch (oom: OutOfMemoryError) {
                CrashDiagnostics.recordError("TEXTURE_OOM", oom, "Fallback from ${candidate}px")
                release()
                System.gc()
            } catch (t: Throwable) {
                CrashDiagnostics.recordError("TEXTURE_BUILD", t, "size=${candidate}px")
                release()
            }
        }
    }

    fun release() {
        val ids = intArrayOf(whiteTex, groundTex, roadTex, concreteTex, metalTex, barkTex, foliageTex, fabricTex, shadowTex)
        ids.forEach { id ->
            if (id != 0) GLES20.glDeleteTextures(1, intArrayOf(id), 0)
        }
        whiteTex = 0; groundTex = 0; roadTex = 0; concreteTex = 0
        metalTex = 0; barkTex = 0; foliageTex = 0; fabricTex = 0; shadowTex = 0
        builtSize = -1
    }

    private fun uploadBitmap(bmp: Bitmap, mipmap: Boolean, clampEdge: Boolean = false): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        val id = ids[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id)
        val wrap = if (clampEdge) GLES20.GL_CLAMP_TO_EDGE else GLES20.GL_REPEAT
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, wrap)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, wrap)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(
            GLES20.GL_TEXTURE_2D,
            GLES20.GL_TEXTURE_MIN_FILTER,
            if (mipmap) GLES20.GL_LINEAR_MIPMAP_LINEAR else GLES20.GL_LINEAR
        )
        if (bmp.isRecycled) return 0
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
        if (mipmap) {
            GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
        }
        bmp.recycle()
        return id
    }

    private fun hash2(x: Int, y: Int, seed: Int): Float {
        var n = x * 374761393 + y * 668265263 + seed * 1442695041
        n = (n xor (n shr 13)) * 1274126177
        return ((n xor (n shr 16)) and 0x7fffffff).toFloat() / 2147483647f
    }

    private fun valueNoise(u: Float, v: Float, period: Int, seed: Int): Float {
        val x = u * period
        val y = v * period
        val x0 = x.toInt()
        val y0 = y.toInt()
        val fx = x - x0
        val fy = y - y0
        val sx = fx * fx * (3f - 2f * fx)
        val sy = fy * fy * (3f - 2f * fy)
        val p00 = hash2(x0 % period, y0 % period, seed)
        val p10 = hash2((x0 + 1) % period, y0 % period, seed)
        val p01 = hash2(x0 % period, (y0 + 1) % period, seed)
        val p11 = hash2((x0 + 1) % period, (y0 + 1) % period, seed)
        val nx0 = p00 + (p10 - p00) * sx
        val nx1 = p01 + (p11 - p01) * sx
        return nx0 + (nx1 - nx0) * sy
    }

    private fun fbm(u: Float, v: Float, seed: Int): Float {
        return valueNoise(u, v, 4, seed) * 0.50f +
            valueNoise(u, v, 8, seed + 7) * 0.28f +
            valueNoise(u, v, 16, seed + 19) * 0.14f +
            valueNoise(u, v, 32, seed + 37) * 0.08f
    }

    private fun gray(v: Float): Int {
        val c = (v.coerceIn(0f, 1f) * 255f).toInt()
        return Color.rgb(c, c, c)
    }

    private fun createSolidWhite(): Bitmap {
        val bmp = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.WHITE)
        return bmp
    }

    private fun createSoftShadowBitmap(size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val px = IntArray(size * size)
        val half = size * 0.5f
        for (y in 0 until size) {
            for (x in 0 until size) {
                val dx = (x + 0.5f - half) / half
                val dy = (y + 0.5f - half) / half
                val d = sqrt(dx * dx + dy * dy)
                val alpha = ((1f - d).coerceIn(0f, 1f))
                val soft = alpha * alpha * 0.72f
                px[y * size + x] = Color.argb((soft * 255f).toInt(), 0, 0, 0)
            }
        }
        bmp.setPixels(px, 0, size, 0, 0, size, size)
        return bmp
    }

    private fun createGroundBitmap(size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val px = IntArray(size * size)
        for (y in 0 until size) {
            val v = y.toFloat() / size
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val n = fbm(u, v, 11)
                val pebble = if (valueNoise(u, v, 24, 53) > 0.78f) 0.12f else 0f
                val patch = valueNoise(u, v, 6, 97)
                val lum = (0.72f + n * 0.32f + pebble - (if (patch < 0.32f) 0.08f else 0f)).coerceIn(0.45f, 1f)
                px[y * size + x] = gray(lum)
            }
        }
        bmp.setPixels(px, 0, size, 0, 0, size, size)
        return bmp
    }

    private fun createAsphaltBitmap(size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val px = IntArray(size * size)
        for (y in 0 until size) {
            val v = y.toFloat() / size
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val grit = hash2(x, y, 21) * 0.14f
                val wear = valueNoise(u, v, 8, 31) * 0.24f
                val puddle = valueNoise(u, v, 5, 77)
                val crackWave = sin((u * 12f + fbm(u, v, 44) * 3.5f).toDouble()).toFloat()
                val crack = if (kotlin.math.abs(crackWave) > 0.982f) -0.32f else 0f
                val sheen = if (puddle > 0.74f) 0.14f else 0f
                val lum = (0.64f + wear + grit + crack + sheen).coerceIn(0.28f, 1f)
                val c = (lum * 255f).toInt()
                val bBoost = if (puddle > 0.74f) (c + 14).coerceAtMost(255) else c
                px[y * size + x] = Color.rgb(c, c, bBoost)
            }
        }
        bmp.setPixels(px, 0, size, 0, 0, size, size)
        return bmp
    }

    private fun createConcreteBitmap(size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val px = IntArray(size * size)
        for (y in 0 until size) {
            val v = y.toFloat() / size
            val row = (v * 8f).toInt()
            val mortarH = ((v * 8f) - row) < 0.06f
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val colShift = if (row % 2 == 0) 0f else 0.5f
                val brickU = (u * 4f + colShift)
                val mortarV = (brickU - brickU.toInt()) < 0.05f
                val grime = fbm(u, v, 73) * 0.22f
                val drip = valueNoise(u, v * 0.35f, 12, 91)
                val stain = ((1f - v) * 0.10f) + if (drip > 0.70f && v < 0.65f) 0.10f else 0f
                val seam = if (mortarH || mortarV) -0.22f else 0f
                val moss = valueNoise(u, v, 9, 131) > 0.74f && v < 0.38f
                val lum = (0.78f + grime - stain + seam).coerceIn(0.36f, 1f)
                val r = ((lum - if (moss) 0.10f else 0f).coerceIn(0f, 1f) * 255f).toInt()
                val g = ((lum + if (moss) 0.05f else 0f).coerceIn(0f, 1f) * 255f).toInt()
                val b = ((lum - if (moss) 0.09f else 0f).coerceIn(0f, 1f) * 255f).toInt()
                px[y * size + x] = Color.rgb(r, g, b)
            }
        }
        bmp.setPixels(px, 0, size, 0, 0, size, size)
        return bmp
    }

    private fun createMetalBitmap(size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val px = IntArray(size * size)
        for (y in 0 until size) {
            val v = y.toFloat() / size
            val edgeY = (v * 4f) - (v * 4f).toInt()
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val brush = valueNoise(u, v * 0.2f, 24, 61) * 0.14f
                val panelSeam = if (edgeY < 0.04f || ((u * 4f) - (u * 4f).toInt()) < 0.04f) -0.22f else 0f
                val rivet = if (edgeY in 0.08f..0.12f && (((u * 16f) - (u * 16f).toInt()) in 0.42f..0.58f)) 0.16f else 0f
                val rust = valueNoise(u, v, 10, 88)
                val lum = (0.78f + brush + panelSeam + rivet - if (rust > 0.72f) 0.16f else 0f).coerceIn(0.38f, 1f)
                val r = (lum * 255f).toInt()
                val g = ((lum - if (rust > 0.72f) 0.08f else 0f).coerceIn(0f, 1f) * 255f).toInt()
                val b = ((lum - if (rust > 0.72f) 0.16f else 0f).coerceIn(0f, 1f) * 255f).toInt()
                px[y * size + x] = Color.rgb(r, g, b)
            }
        }
        bmp.setPixels(px, 0, size, 0, 0, size, size)
        return bmp
    }

    private fun createBarkBitmap(size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val px = IntArray(size * size)
        for (y in 0 until size) {
            val v = y.toFloat() / size
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val ridge = sin((u * 30f + fbm(u, v, 14) * 4.5f).toDouble()).toFloat() * 0.22f
                val n = valueNoise(u, v, 16, 47) * 0.20f
                val lum = (0.64f + ridge + n).coerceIn(0.30f, 1f)
                px[y * size + x] = gray(lum)
            }
        }
        bmp.setPixels(px, 0, size, 0, 0, size, size)
        return bmp
    }

    private fun createFoliageBitmap(size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val px = IntArray(size * size)
        for (y in 0 until size) {
            val v = y.toFloat() / size
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val leaf = fbm(u, v, 105)
                val cluster = valueNoise(u, v, 20, 151) * 0.22f
                val sparkle = cos((u * 34f + v * 22f).toDouble()).toFloat() * 0.09f
                val lum = (0.56f + leaf * 0.36f + cluster + sparkle).coerceIn(0.34f, 1f)
                px[y * size + x] = gray(lum)
            }
        }
        bmp.setPixels(px, 0, size, 0, 0, size, size)
        return bmp
    }

    private fun createFabricBitmap(size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val px = IntArray(size * size)
        for (y in 0 until size) {
            val v = y.toFloat() / size
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val weave = if (((x / 2) + (y / 2)) % 2 == 0) 0.07f else -0.05f
                val fold = valueNoise(u, v, 6, 33) * 0.16f
                val lum = (0.82f + weave + fold).coerceIn(0.55f, 1f)
                px[y * size + x] = gray(lum)
            }
        }
        bmp.setPixels(px, 0, size, 0, 0, size, size)
        return bmp
    }
}
