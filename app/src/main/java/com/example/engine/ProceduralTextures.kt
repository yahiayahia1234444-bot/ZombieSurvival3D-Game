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
 * Loads all 57 bundled PBR PNG textures (19 Albedo + 19 Normal + 19 ORM maps:
 * 13 core materials at 1024x1024 albedo/normal + 512x512 ORM, and 6 extra materials
 * at 512x512) from `app/src/main/assets/textures/pbr/` using `inSampleSize` decoding
 * so ONLY the active GraphicsTier resolution is allocated in RAM and GPU memory.
 */
data class PbrTexPair(
    val albedo: Int,
    val normal: Int,
    val avgLum: Float = 0.5f,
    val orm: Int = 0
)

class ProceduralTextures {
    var whiteTex: Int = 0
    var flatNormalTex: Int = 0
    var defaultOrmTex: Int = 0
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
    private var glAnisoMax: Float = 0f
    private var glMaxTexSize: Int = 2048

    val loadedPbrTextureCount: Int get() = pbrPairs.size * 2

    private fun queryGlCapabilities() {
        val maxArr = IntArray(1)
        runCatching {
            GLES20.glGetIntegerv(GLES20.GL_MAX_TEXTURE_SIZE, maxArr, 0)
            if (maxArr[0] >= 256) glMaxTexSize = maxArr[0]
        }
        val exts = runCatching { GLES20.glGetString(GLES20.GL_EXTENSIONS) ?: "" }.getOrDefault("")
        if (exts.contains("GL_EXT_texture_filter_anisotropic")) {
            val fArr = FloatArray(1)
            runCatching {
                GLES20.glGetFloatv(GL_MAX_TEXTURE_MAX_ANISOTROPY_EXT, fArr, 0)
                glAnisoMax = fArr[0].coerceAtLeast(0f)
            }
        } else {
            glAnisoMax = 0f
        }
    }

    fun ensureBuilt(size: Int, useMipmaps: Boolean, context: Context? = null) {
        queryGlCapabilities()
        val safeMax = glMaxTexSize.coerceIn(256, 1024)
        val requested = size.coerceIn(128, safeMax)
        if (builtSize == requested && builtMip == useMipmaps && groundTex != 0) return
        val candidates = listOf(requested, 512, 256, 128).filter { it <= requested }.distinct()
        for (candidate in candidates) {
            try {
                release()
                val mip = useMipmaps && candidate >= 256
                whiteTex = uploadBitmap(createSolidColor(Color.WHITE), false)
                flatNormalTex = uploadBitmap(createSolidColor(Color.rgb(128, 128, 255)), false)
                defaultOrmTex = uploadBitmap(createSolidColor(Color.rgb(255, 184, 0)), false) // AO=1.0, Rough=0.72, Metal=0.0
                neutralFallbackTex = uploadBitmap(createSolidColor(Color.rgb(184, 189, 194)), false)
                shadowTex = uploadBitmap(createSoftShadowBitmap(candidate.coerceAtMost(256)), false, clampEdge = true)

                if (context != null) {
                    val ormTarget = candidate.coerceAtMost(512)
                    for (name in PBR_MATERIAL_NAMES) {
                        val (albedoId, avgLum) = loadAssetPngWithLum(context, "textures/pbr/${name}_albedo.png", candidate, mip)
                        val (normalId, _) = loadAssetPngWithLum(context, "textures/pbr/${name}_normal.png", candidate, mip, computeLum = false)
                        val (ormId, _) = loadAssetPngWithLum(context, "textures/pbr/${name}_orm.png", ormTarget, mip, computeLum = false)
                        if (albedoId != 0 && normalId != 0) {
                            pbrPairs[name] = PbrTexPair(
                                albedo = albedoId,
                                normal = normalId,
                                avgLum = avgLum.coerceIn(0.18f, 1.0f),
                                orm = if (ormId != 0) ormId else defaultOrmTex
                            )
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
                                albedo = if (fbA != 0) fbA else neutralFallbackTex,
                                normal = fbN,
                                avgLum = fbLum.coerceIn(0.25f, 1.0f),
                                orm = if (ormId != 0) ormId else defaultOrmTex
                            )
                        }
                    }

                    // Load the 6 extra pre-baked PBR sets from assets (instant startup, no CPU noise stall!)
                    val extraTarget = candidate.coerceAtMost(512)
                    for (name in PROCEDURAL_MATERIAL_NAMES) {
                        val (aId, lum) = loadAssetPngWithLum(context, "textures/pbr/${name}_albedo.png", extraTarget, mip)
                        val (nId, _) = loadAssetPngWithLum(context, "textures/pbr/${name}_normal.png", extraTarget, mip, computeLum = false)
                        val (oId, _) = loadAssetPngWithLum(context, "textures/pbr/${name}_orm.png", extraTarget.coerceAtMost(256), mip, computeLum = false)
                        if (aId != 0 && nId != 0) {
                            pbrPairs[name] = PbrTexPair(
                                albedo = aId,
                                normal = nId,
                                avgLum = lum.coerceIn(0.18f, 1.0f),
                                orm = if (oId != 0) oId else defaultOrmTex
                            )
                        }
                    }
                }

                // Procedural fallback only for any extra material not already loaded from assets
                val procSize = candidate.coerceAtMost(256)
                if (!pbrPairs.containsKey("water_ripple")) {
                    registerProceduralPair("water_ripple", createWaterHeightMap(procSize), procSize, mip, normalStrength = 2.4f) { h ->
                        val c = (h * 0.35f + 0.52f).coerceIn(0f, 1f)
                        Color.rgb((c * 145f).toInt(), (c * 212f).toInt(), (c * 255f).toInt())
                    }
                }
                if (!pbrPairs.containsKey("wood_floor")) {
                    registerProceduralPair("wood_floor", createWoodFloorHeight(procSize), procSize, mip, normalStrength = 2.0f) { h ->
                        val r = (132f + h * 76f).toInt().coerceIn(50, 235)
                        val g = (92f + h * 58f).toInt().coerceIn(35, 195)
                        val b = (56f + h * 40f).toInt().coerceIn(22, 145)
                        Color.rgb(r, g, b)
                    }
                }
                if (!pbrPairs.containsKey("brick_wall")) {
                    registerProceduralPair("brick_wall", createBrickHeight(procSize), procSize, mip, normalStrength = 3.2f) { h ->
                        val r = (108f + h * 88f).toInt().coerceIn(60, 215)
                        val g = (76f + h * 64f).toInt().coerceIn(50, 185)
                        val b = (66f + h * 52f).toInt().coerceIn(45, 165)
                        Color.rgb(r, g, b)
                    }
                }
                if (!pbrPairs.containsKey("plaster_wall")) {
                    registerProceduralPair("plaster_wall", createPlasterHeight(procSize), procSize, mip, normalStrength = 1.6f) { h ->
                        val lum = (165f + h * 65f).toInt().coerceIn(115, 240)
                        Color.rgb(lum, (lum * 0.96f).toInt(), (lum * 0.90f).toInt())
                    }
                }
                if (!pbrPairs.containsKey("cracked_asphalt")) {
                    registerProceduralPair("cracked_asphalt", createCrackedAsphaltHeight(procSize), procSize, mip, normalStrength = 2.2f) { h ->
                        val lum = (84f + h * 110f).toInt().coerceIn(42, 205)
                        Color.rgb(lum, (lum * 1.01f).toInt().coerceAtMost(255), (lum * 1.04f).toInt().coerceAtMost(255))
                    }
                }
                if (!pbrPairs.containsKey("desert_ripple")) {
                    registerProceduralPair("desert_ripple", createDesertRippleHeight(procSize), procSize, mip, normalStrength = 2.1f) { h ->
                        val r = (176f + h * 66f).toInt().coerceIn(120, 248)
                        val g = (140f + h * 58f).toInt().coerceIn(96, 218)
                        val b = (92f + h * 46f).toInt().coerceIn(62, 165)
                        Color.rgb(r, g, b)
                    }
                }

                groundTex = pbrPairs["asphalt"]?.albedo ?: uploadBitmap(createGroundBitmap(candidate.coerceAtMost(256)), mip)
                roadTex = pbrPairs["airport_tarmac"]?.albedo ?: uploadBitmap(createAsphaltBitmap(candidate.coerceAtMost(256)), mip)
                concreteTex = pbrPairs["concrete"]?.albedo ?: uploadBitmap(createConcreteBitmap(candidate.coerceAtMost(256)), mip)
                metalTex = pbrPairs["metal_rusted"]?.albedo ?: uploadBitmap(createMetalBitmap(candidate.coerceAtMost(256)), mip)
                barkTex = pbrPairs["bark"]?.albedo ?: uploadBitmap(createBarkBitmap(candidate.coerceAtMost(256)), mip)
                foliageTex = pbrPairs["foliage"]?.albedo ?: uploadBitmap(createFoliageBitmap(candidate.coerceAtMost(256)), mip)
                fabricTex = pbrPairs["tactical_fabric"]?.albedo ?: uploadBitmap(createFabricBitmap(candidate.coerceAtMost(256)), mip)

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
        return PbrTexPair(safeTex, flatNormalTex, avgLum = 0.72f, orm = defaultOrmTex)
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
        whiteTex = 0; flatNormalTex = 0; defaultOrmTex = 0; shadowTex = 0; neutralFallbackTex = 0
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
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.assets.open(assetPath).use { BitmapFactory.decodeStream(it, null, boundsOpts) }
            val srcMax = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
            var sample = 1
            if (srcMax > targetSize) {
                while (srcMax / (sample * 2) >= targetSize) {
                    sample *= 2
                }
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = context.assets.open(assetPath).use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: return 0 to 0.5f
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
        if (mipmap && glAnisoMax >= 2f && !clampEdge) {
            val targetAniso = if (bmp.width >= 1024) 8f else if (bmp.width >= 512) 4f else 2f
            runCatching {
                GLES20.glTexParameterf(
                    GLES20.GL_TEXTURE_2D,
                    GL_TEXTURE_MAX_ANISOTROPY_EXT,
                    targetAniso.coerceAtMost(glAnisoMax)
                )
            }
        }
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

    private fun registerProceduralPair(
        name: String,
        heights: FloatArray,
        size: Int,
        mipmap: Boolean,
        normalStrength: Float,
        colorizer: (Float) -> Int
    ) {
        val albedoBmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val normalBmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val aPx = IntArray(size * size)
        val nPx = IntArray(size * size)
        var lumSum = 0.0
        var lumCount = 0
        for (y in 0 until size) {
            val ym = (y - 1 + size) % size
            val yp = (y + 1) % size
            for (x in 0 until size) {
                val xm = (x - 1 + size) % size
                val xp = (x + 1) % size
                val h = heights[y * size + x].coerceIn(0f, 1f)
                val col = colorizer(h)
                aPx[y * size + x] = col
                if ((x and 7) == 0 && (y and 7) == 0) {
                    lumSum += PbrShadingMath.luminance(Color.red(col) / 255f, Color.green(col) / 255f, Color.blue(col) / 255f)
                    lumCount++
                }
                val dx = (heights[y * size + xp] - heights[y * size + xm]) * normalStrength
                val dy = (heights[yp * size + x] - heights[ym * size + x]) * normalStrength
                val dz = 1f
                val invLen = 1f / sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.0001f)
                val nx = ((-dx * invLen) * 0.5f + 0.5f).coerceIn(0f, 1f)
                val ny = ((-dy * invLen) * 0.5f + 0.5f).coerceIn(0f, 1f)
                val nz = ((dz * invLen) * 0.5f + 0.5f).coerceIn(0.5f, 1f)
                nPx[y * size + x] = Color.rgb((nx * 255f).toInt(), (ny * 255f).toInt(), (nz * 255f).toInt())
            }
        }
        albedoBmp.setPixels(aPx, 0, size, 0, 0, size, size)
        normalBmp.setPixels(nPx, 0, size, 0, 0, size, size)
        val avgLum = if (lumCount > 0) (lumSum / lumCount).toFloat().coerceIn(0.20f, 0.98f) else 0.55f
        val aId = uploadBitmap(albedoBmp, mipmap)
        val nId = uploadBitmap(normalBmp, mipmap)
        if (aId != 0) {
            pbrPairs[name] = PbrTexPair(aId, if (nId != 0) nId else flatNormalTex, avgLum)
        }
    }

    private fun createWaterHeightMap(size: Int): FloatArray {
        val out = FloatArray(size * size)
        val tau = (Math.PI * 2.0).toFloat()
        for (y in 0 until size) {
            val v = y.toFloat() / size
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val w1 = sin((u * 3f + v * 2f) * tau) * 0.30f
                val w2 = cos((u * 5f - v * 4f) * tau) * 0.22f
                val w3 = sin((u * 9f + v * 7f) * tau) * 0.12f
                val n = fbm(u, v, 211) * 0.36f
                out[y * size + x] = (0.5f + (w1 + w2 + w3) * 0.48f + (n - 0.5f) * 0.55f).coerceIn(0f, 1f)
            }
        }
        return out
    }

    private fun createWoodFloorHeight(size: Int): FloatArray {
        val out = FloatArray(size * size)
        val planks = 8
        for (y in 0 until size) {
            val v = y.toFloat() / size
            val row = (v * planks).toInt()
            val rowF = (v * planks) - row
            val seamY = if (rowF < 0.045f || rowF > 0.955f) -0.45f else 0f
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val stagger = (row % 2) * 0.5f
                val colF = ((u * 2f + stagger) % 1f)
                val seamX = if (colF < 0.018f || colF > 0.982f) -0.42f else 0f
                val grain = sin((v * 82f + fbm(u, v, 307 + row * 11) * 5.2f).toDouble()).toFloat() * 0.14f
                val plankTone = hash2(row, ((u * 2f + stagger).toInt() % 4), 401) * 0.24f - 0.12f
                out[y * size + x] = (0.58f + grain + plankTone + seamY + seamX).coerceIn(0f, 1f)
            }
        }
        return out
    }

    private fun createBrickHeight(size: Int): FloatArray {
        val out = FloatArray(size * size)
        val rows = 10
        val cols = 5
        for (y in 0 until size) {
            val v = y.toFloat() / size
            val row = (v * rows).toInt()
            val rf = (v * rows) - row
            val mortarY = rf < 0.09f || rf > 0.92f
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val off = if (row % 2 == 0) 0f else 0.5f
                val cf = ((u * cols + off) % 1f)
                val mortarX = cf < 0.055f || cf > 0.945f
                val grit = fbm(u, v, 509) * 0.24f
                val varBrick = hash2(((u * cols + off).toInt() % cols), row, 521) * 0.22f
                out[y * size + x] = if (mortarX || mortarY) {
                    (0.18f + grit * 0.35f).coerceIn(0f, 1f)
                } else {
                    (0.62f + varBrick + grit * 0.65f).coerceIn(0f, 1f)
                }
            }
        }
        return out
    }

    private fun createPlasterHeight(size: Int): FloatArray {
        val out = FloatArray(size * size)
        for (y in 0 until size) {
            val v = y.toFloat() / size
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val n = fbm(u, v, 607)
                val stain = valueNoise(u, v, 6, 619) * 0.18f
                out[y * size + x] = (0.52f + (n - 0.5f) * 0.55f - stain * 0.4f).coerceIn(0f, 1f)
            }
        }
        return out
    }

    private fun createCrackedAsphaltHeight(size: Int): FloatArray {
        val out = FloatArray(size * size)
        for (y in 0 until size) {
            val v = y.toFloat() / size
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val grit = hash2(x, y, 709) * 0.16f
                val patch = valueNoise(u, v, 5, 727) * 0.24f
                val crackField = kotlin.math.abs(fbm(u, v, 739) - 0.5f)
                val crack = if (crackField < 0.018f) -0.38f else 0f
                out[y * size + x] = (0.48f + grit + patch * 0.65f + crack).coerceIn(0f, 1f)
            }
        }
        return out
    }

    private fun createDesertRippleHeight(size: Int): FloatArray {
        val out = FloatArray(size * size)
        val tau = (Math.PI * 2.0).toFloat()
        for (y in 0 until size) {
            val v = y.toFloat() / size
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val warp = fbm(u, v, 811) * 0.85f
                val wave = sin((v * 10f + u * 2f + warp) * tau) * 0.5f + 0.5f
                val grit = hash2(x, y, 829) * 0.09f
                out[y * size + x] = (0.28f + wave * 0.62f + grit).coerceIn(0f, 1f)
            }
        }
        return out
    }

    companion object {
        private const val GL_TEXTURE_MAX_ANISOTROPY_EXT = 0x84FE
        private const val GL_MAX_TEXTURE_MAX_ANISOTROPY_EXT = 0x84FF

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

        val PROCEDURAL_MATERIAL_NAMES: List<String> = listOf(
            "water_ripple",
            "wood_floor",
            "brick_wall",
            "plaster_wall",
            "cracked_asphalt",
            "desert_ripple"
        )

        val ALL_PBR_ASSET_PATHS: List<String> = PBR_MATERIAL_NAMES.flatMap { name ->
            listOf("textures/pbr/${name}_albedo.png", "textures/pbr/${name}_normal.png")
        }

        val ALL_ORM_ASSET_PATHS: List<String> = (PBR_MATERIAL_NAMES + PROCEDURAL_MATERIAL_NAMES).map { name ->
            "textures/pbr/${name}_orm.png"
        }
    }
}
