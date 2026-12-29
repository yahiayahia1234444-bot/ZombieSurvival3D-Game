package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.opengl.GLES20
import android.opengl.GLUtils
import com.example.data.CrashDiagnostics
import com.example.game.model.BiomeFamily
import com.example.game.model.ZoneId
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Loads all 26 bundled PBR PNG textures (13 Albedo + 13 Normal maps) from
 * `app/src/main/assets/textures/pbr/` scaled to the active GraphicsTier resolution,
 * with automatic mipmaps and safe procedural fallback if any texture fails to decode.
 */
data class PbrTexPair(
    val albedo: Int,
    val normal: Int,
    val avgLum: Float = 0.5f
)

class ProceduralTextures {
    var whiteTex: Int = 0
    var flatNormalTex: Int = 0
    var shadowTex: Int = 0
    var neutralFallbackTex: Int = 0

    // Active default aliases (kept for compatibility across renderer passes)
    var groundTex: Int = 0
    var roadTex: Int = 0
    var concreteTex: Int = 0
    var metalTex: Int = 0
    var barkTex: Int = 0
    var foliageTex: Int = 0
    var fabricTex: Int = 0

    private val pbrPairs = mutableMapOf<String, PbrTexPair>()
    private val allLoadedIds = mutableListOf<Int>()
    private var builtSize: Int = -1
    private var builtMip: Boolean = false

    val loadedPbrTextureCount: Int get() = pbrPairs.size * 2

    fun ensureBuilt(size: Int, useMipmaps: Boolean, context: Context? = null) {
        val requested = size.coerceIn(128, 1024)
        if (builtSize == requested && builtMip == useMipmaps && groundTex != 0) return
        val candidates = listOf(requested, 512, 256, 128).filter { it <= requested }.distinct()
        for (candidate in candidates) {
            try {
                release()
                val mip = useMipmaps && candidate >= 256
                whiteTex = uploadBitmap(createSolidColor(Color.WHITE), false)
                flatNormalTex = uploadBitmap(createSolidColor(Color.rgb(128, 128, 255)), false)
                neutralFallbackTex = uploadBitmap(createSolidColor(Color.rgb(184, 189, 194)), false)
                shadowTex = uploadBitmap(createSoftShadowBitmap(candidate.coerceAtMost(256)), false, clampEdge = true)

                if (context != null) {
                    for (name in PBR_MATERIAL_NAMES) {
                        val (albedoId, avgLum) = loadAssetPngWithLum(context, "textures/pbr/${name}_albedo.png", candidate, mip)
                        val (normalId, _) = loadAssetPngWithLum(context, "textures/pbr/${name}_normal.png", candidate, mip, computeLum = false)
                        if (albedoId != 0 && normalId != 0) {
                            pbrPairs[name] = PbrTexPair(albedoId, normalId, avgLum.coerceIn(0.18f, 1.0f))
                        } else {
                            val fbBmp = if (albedoId == 0) createProceduralFallback(name, candidate) else null
                            val fbLum = if (fbBmp != null) computeBitmapMeanLuminance(fbBmp) else avgLum
                            val fbA = if (albedoId != 0) albedoId else uploadBitmap(fbBmp!!, mip)
                            val fbN = if (normalId != 0) normalId else flatNormalTex
                            CrashDiagnostics.recordError(
                                "PBR_TEX_FALLBACK",
                                IllegalStateException("Fallback used for $name (albedo=$albedoId, normal=$normalId)")
                            )
                            pbrPairs[name] = PbrTexPair(
                                if (fbA != 0) fbA else neutralFallbackTex,
                                fbN,
                                fbLum.coerceIn(0.25f, 1.0f)
                            )
                        }
                    }
                }

                groundTex = pbrPairs["asphalt"]?.albedo ?: uploadBitmap(createGroundBitmap(candidate), mip)
                roadTex = pbrPairs["airport_tarmac"]?.albedo ?: uploadBitmap(createAsphaltBitmap(candidate), mip)
                concreteTex = pbrPairs["concrete"]?.albedo ?: uploadBitmap(createConcreteBitmap(candidate), mip)
                metalTex = pbrPairs["metal_rusted"]?.albedo ?: uploadBitmap(createMetalBitmap(candidate), mip)
                barkTex = pbrPairs["bark"]?.albedo ?: uploadBitmap(createBarkBitmap(candidate), mip)
                foliageTex = pbrPairs["foliage"]?.albedo ?: uploadBitmap(createFoliageBitmap(candidate), mip)
                fabricTex = pbrPairs["tactical_fabric"]?.albedo ?: uploadBitmap(createFabricBitmap(candidate.coerceAtMost(512)), mip)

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

    fun pair(materialName: String): PbrTexPair {
        pbrPairs[materialName]?.let { return it }
        val fallbackAlbedo = when (materialName) {
            "bark" -> barkTex
            "foliage", "forest_moss" -> foliageTex
            "metal_rusted", "industrial_hazard" -> metalTex
            "tactical_fabric" -> fabricTex
            "airport_tarmac", "asphalt" -> roadTex
            "concrete", "hospital_tile", "wood_crate" -> concreteTex
            else -> groundTex
        }
        val safeTex = when {
            fallbackAlbedo != 0 -> fallbackAlbedo
            neutralFallbackTex != 0 -> neutralFallbackTex
            else -> whiteTex
        }
        return PbrTexPair(safeTex, flatNormalTex, avgLum = 0.72f)
    }

    fun groundPairForZone(zone: ZoneId): PbrTexPair = when (zone.biomeFamily) {
        BiomeFamily.FOREST, BiomeFamily.VILLAGE -> pair("forest_moss")
        BiomeFamily.DESERT, BiomeFamily.COAST -> pair("desert_sand")
        BiomeFamily.SNOW, BiomeFamily.MOUNTAIN -> pair("snow")
        BiomeFamily.HOSPITAL, BiomeFamily.LAB -> pair("hospital_tile")
        BiomeFamily.INDUSTRIAL, BiomeFamily.RESTRICTED -> pair("industrial_hazard")
        BiomeFamily.MILITARY -> pair("airport_tarmac")
        BiomeFamily.CITY, BiomeFamily.HIGHWAY -> pair("asphalt")
    }

    fun roadPairForZone(zone: ZoneId): PbrTexPair = when (zone.biomeFamily) {
        BiomeFamily.MILITARY, BiomeFamily.INDUSTRIAL -> pair("airport_tarmac")
        BiomeFamily.DESERT, BiomeFamily.COAST -> pair("desert_sand")
        BiomeFamily.SNOW, BiomeFamily.MOUNTAIN -> pair("snow")
        BiomeFamily.HOSPITAL, BiomeFamily.LAB -> pair("concrete")
        else -> pair("asphalt")
    }

    fun concretePairForZone(zone: ZoneId): PbrTexPair = when (zone.biomeFamily) {
        BiomeFamily.HOSPITAL, BiomeFamily.LAB -> pair("hospital_tile")
        BiomeFamily.VILLAGE -> pair("wood_crate")
        BiomeFamily.INDUSTRIAL, BiomeFamily.RESTRICTED -> pair("industrial_hazard")
        else -> pair("concrete")
    }

    fun release() {
        val unique = allLoadedIds.distinct()
        unique.forEach { id ->
            if (id != 0) GLES20.glDeleteTextures(1, intArrayOf(id), 0)
        }
        allLoadedIds.clear()
        pbrPairs.clear()
        whiteTex = 0; flatNormalTex = 0; shadowTex = 0; neutralFallbackTex = 0
        groundTex = 0; roadTex = 0; concreteTex = 0
        metalTex = 0; barkTex = 0; foliageTex = 0; fabricTex = 0
        builtSize = -1
    }

    private fun computeBitmapMeanLuminance(bmp: Bitmap): Float {
        return try {
            val w = bmp.width
            val h = bmp.height
            if (w <= 0 || h <= 0) return 0.5f
            val stepX = (w / 16).coerceAtLeast(1)
            val stepY = (h / 16).coerceAtLeast(1)
            var sum = 0.0
            var count = 0
            var y = 0
            while (y < h) {
                var x = 0
                while (x < w) {
                    val px = bmp.getPixel(x, y)
                    val r = Color.red(px) / 255f
                    val g = Color.green(px) / 255f
                    val b = Color.blue(px) / 255f
                    sum += PbrShadingMath.luminance(r, g, b)
                    count++
                    x += stepX
                }
                y += stepY
            }
            if (count > 0) (sum / count).toFloat().coerceIn(0.18f, 1.0f) else 0.5f
        } catch (_: Throwable) {
            0.5f
        }
    }

    private fun loadAssetPngWithLum(
        context: Context,
        assetPath: String,
        targetSize: Int,
        mipmap: Boolean,
        computeLum: Boolean = true
    ): Pair<Int, Float> {
        return try {
            val raw = context.assets.open(assetPath).use { it.readBytes() }
            val decoded = BitmapFactory.decodeByteArray(raw, 0, raw.size) ?: return 0 to 0.5f
            val bmp = if (decoded.width > targetSize || decoded.height > targetSize) {
                Bitmap.createScaledBitmap(decoded, targetSize, targetSize, true).also {
                    if (it !== decoded) decoded.recycle()
                }
            } else {
                decoded
            }
            val lum = if (computeLum) computeBitmapMeanLuminance(bmp) else 0.5f
            val id = uploadBitmap(bmp, mipmap)
            id to lum
        } catch (t: Throwable) {
            CrashDiagnostics.recordError("PBR_TEX_LOAD", t, assetPath)
            0 to 0.5f
        }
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
        if (id != 0) allLoadedIds.add(id)
        return id
    }

    private fun createProceduralFallback(name: String, size: Int): Bitmap = when (name) {
        "asphalt", "airport_tarmac" -> createAsphaltBitmap(size)
        "concrete", "hospital_tile", "wood_crate" -> createConcreteBitmap(size)
        "metal_rusted", "industrial_hazard" -> createMetalBitmap(size)
        "bark" -> createBarkBitmap(size)
        "foliage", "forest_moss" -> createFoliageBitmap(size)
        "tactical_fabric" -> createFabricBitmap(size.coerceAtMost(512))
        else -> createGroundBitmap(size)
    }

    private fun hash2(x: Int, y: Int, seed: Int): Float {
        var n = x * 374761393 + y * 668265263 + seed * 1442695041
        n = (n xor (n shr 13)) * 1274126177
        return ((n xor (n shr 16)) and 0x7fffffff).toFloat() / 2147483647f
    }

    private fun valueNoise(u: Float, v: Float, period: Int, seed: Int): Float {
        val x = u * period; val y = v * period
        val x0 = x.toInt(); val y0 = y.toInt()
        val fx = x - x0; val fy = y - y0
        val sx = fx * fx * (3f - 2f * fx); val sy = fy * fy * (3f - 2f * fy)
        val p00 = hash2(x0 % period, y0 % period, seed)
        val p10 = hash2((x0 + 1) % period, y0 % period, seed)
        val p01 = hash2(x0 % period, (y0 + 1) % period, seed)
        val p11 = hash2((x0 + 1) % period, (y0 + 1) % period, seed)
        val nx0 = p00 + (p10 - p00) * sx
        val nx1 = p01 + (p11 - p01) * sx
        return nx0 + (nx1 - nx0) * sy
    }

    private fun fbm(u: Float, v: Float, seed: Int): Float =
        valueNoise(u, v, 4, seed) * 0.50f +
            valueNoise(u, v, 8, seed + 7) * 0.28f +
            valueNoise(u, v, 16, seed + 19) * 0.14f +
            valueNoise(u, v, 32, seed + 37) * 0.08f

    private fun gray(v: Float): Int {
        val c = (v.coerceIn(0f, 1f) * 255f).toInt()
        return Color.rgb(c, c, c)
    }

    private fun createSolidColor(color: Int): Bitmap {
        val bmp = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(color)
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
                val alpha = (1f - d).coerceIn(0f, 1f)
                px[y * size + x] = Color.argb((alpha * alpha * 0.72f * 255f).toInt(), 0, 0, 0)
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
                val lum = (0.72f + n * 0.32f).coerceIn(0.45f, 1f)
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
                val lum = (0.64f + wear + grit).coerceIn(0.28f, 1f)
                px[y * size + x] = gray(lum)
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
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val grime = fbm(u, v, 73) * 0.22f
                val lum = (0.78f + grime).coerceIn(0.36f, 1f)
                px[y * size + x] = gray(lum)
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
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val brush = valueNoise(u, v * 0.2f, 24, 61) * 0.14f
                val lum = (0.78f + brush).coerceIn(0.38f, 1f)
                px[y * size + x] = gray(lum)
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
                px[y * size + x] = gray((0.64f + ridge).coerceIn(0.30f, 1f))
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
                val sparkle = cos((u * 34f + v * 22f).toDouble()).toFloat() * 0.09f
                px[y * size + x] = gray((0.56f + leaf * 0.36f + sparkle).coerceIn(0.34f, 1f))
            }
        }
        bmp.setPixels(px, 0, size, 0, 0, size, size)
        return bmp
    }

    private fun createFabricBitmap(size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val px = IntArray(size * size)
        for (y in 0 until size) {
            for (x in 0 until size) {
                val weave = if (((x / 2) + (y / 2)) % 2 == 0) 0.07f else -0.05f
                px[y * size + x] = gray((0.82f + weave).coerceIn(0.55f, 1f))
            }
        }
        bmp.setPixels(px, 0, size, 0, 0, size, size)
        return bmp
    }

    companion object {
        val PBR_MATERIAL_NAMES: List<String> = listOf(
            "airport_tarmac",
            "asphalt",
            "bark",
            "concrete",
            "desert_sand",
            "foliage",
            "forest_moss",
            "hospital_tile",
            "industrial_hazard",
            "metal_rusted",
            "snow",
            "tactical_fabric",
            "wood_crate"
        )

        val ALL_PBR_ASSET_PATHS: List<String> = PBR_MATERIAL_NAMES.flatMap { name ->
            listOf("textures/pbr/${name}_albedo.png", "textures/pbr/${name}_normal.png")
        }
    }
}
