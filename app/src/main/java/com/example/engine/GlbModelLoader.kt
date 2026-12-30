package com.example.engine

import android.content.Context
import android.graphics.BitmapFactory
import android.opengl.GLES20
import android.opengl.GLUtils
import org.json.JSONObject
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

/**
 * A single named mesh part extracted from a multi-mesh glTF 2.0 (.glb) file.
 * Preserves exact node/mesh name, PBR baseColorFactor, bounding pivot, and emissive flag
 * so characters, zombies, weapons, and treasure chests can animate each real GLB limb.
 */
data class ParsedGlbPart(
    val name: String,
    val mesh: SimpleMesh,
    val baseR: Float,
    val baseG: Float,
    val baseB: Float,
    val minX: Float,
    val maxX: Float,
    val minY: Float,
    val maxY: Float,
    val minZ: Float,
    val maxZ: Float,
    val isEmissive: Boolean,
    val metallicFactor: Float = 0.0f,
    val roughnessFactor: Float = 0.72f
) {
    val centerX: Float get() = (minX + maxX) * 0.5f
    val centerY: Float get() = (minY + maxY) * 0.5f
    val centerZ: Float get() = (minZ + maxZ) * 0.5f
}

data class ParsedGlbModel(
    val mesh: SimpleMesh,
    val embeddedTextureBytes: ByteArray? = null,
    val nodeName: String = "mesh",
    val parts: List<ParsedGlbPart> = emptyList(),
    val muzzleForwardZ: Float = 0.65f
)

/**
 * Multi-mesh Binary glTF 2.0 (.glb) model loader for OpenGL ES 2.0.
 *
 * Parses ALL meshes/primitives in a GLB v2 container (not only meshes[0]) including
 * POSITION, NORMAL, TEXCOORD_0 (with triplanar/box-projected UV fallback for untextured
 * GLB assets so PBR albedo/normal textures wrap cleanly), COLOR_0, indices (u8/u16/u32),
 * PBR baseColorFactor, emissive detection, and embedded PNG/JPEG baseColor textures.
 */
object GlbModelLoader {
    private const val GLB_MAGIC = 0x46546C67   // "glTF"
    private const val CHUNK_JSON = 0x4E4F534A  // "JSON"
    private const val CHUNK_BIN = 0x004E4942   // "BIN\0"

    private const val COMP_UNSIGNED_BYTE = 5121
    private const val COMP_UNSIGNED_SHORT = 5123
    private const val COMP_UNSIGNED_INT = 5125
    private const val COMP_FLOAT = 5126

    data class LoadedGlbAsset(
        val mesh: SimpleMesh,
        val parts: List<ParsedGlbPart>,
        val textureId: Int = 0,
        val muzzleForwardZ: Float = 0.65f
    ) {
        fun partNamed(name: String): ParsedGlbPart? =
            parts.firstOrNull { it.name.equals(name, ignoreCase = true) }
    }

    private val assetCache = mutableMapOf<String, LoadedGlbAsset?>()

    /**
     * Loads a multi-part GLB asset from `assets/models/<fileName>` on the GL thread.
     * Returns null cleanly if missing or invalid so the renderer can fall back safely.
     */
    fun loadMultiFromAssets(context: Context, assetPath: String): LoadedGlbAsset? {
        val cleanPath = if (assetPath.startsWith("models/")) assetPath else "models/$assetPath"
        if (assetCache.containsKey(cleanPath)) return assetCache[cleanPath]
        val loaded = try {
            val bytes = context.assets.open(cleanPath).use { it.readBytes() }
            val parsed = parseGlb(bytes) ?: return null
            val texId = parsed.embeddedTextureBytes?.let { uploadTextureBytes(it) } ?: 0
            LoadedGlbAsset(parsed.mesh, parsed.parts, texId, parsed.muzzleForwardZ)
        } catch (_: Throwable) {
            null
        }
        assetCache[cleanPath] = loaded
        return loaded
    }

    fun loadFromAssets(context: Context, fileName: String): LoadedGlbAsset? =
        loadMultiFromAssets(context, fileName)

    fun clearCache() {
        assetCache.clear()
    }

    /**
     * Pure-JVM testable GLB v2 binary parser that reads ALL meshes in the container
     * and returns both per-part [ParsedGlbPart]s (for articulated limb animation) and
     * a merged [SimpleMesh].
     */
    fun parseGlb(bytes: ByteArray): ParsedGlbModel? {
        if (bytes.size < 20) return null
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val magic = buf.int
        val version = buf.int
        val totalLen = buf.int
        if (magic != GLB_MAGIC || version != 2 || totalLen > bytes.size) return null

        var jsonText: String? = null
        var binStart = -1
        var binLength = 0

        while (buf.position() + 8 <= totalLen) {
            val chunkLen = buf.int
            val chunkType = buf.int
            val chunkDataPos = buf.position()
            if (chunkLen < 0 || chunkDataPos + chunkLen > bytes.size) return null
            when (chunkType) {
                CHUNK_JSON -> jsonText = String(bytes, chunkDataPos, chunkLen, Charsets.UTF_8)
                CHUNK_BIN -> {
                    binStart = chunkDataPos
                    binLength = chunkLen
                }
            }
            buf.position(chunkDataPos + chunkLen)
        }

        val jsonStr = jsonText ?: return null
        if (binStart < 0 || binLength <= 0) return null
        val root = JSONObject(jsonStr)
        val accessors = root.optJSONArray("accessors") ?: return null
        val bufferViews = root.optJSONArray("bufferViews") ?: return null
        val meshes = root.optJSONArray("meshes") ?: return null
        if (meshes.length() == 0) return null

        val materials = root.optJSONArray("materials")
        val textures = root.optJSONArray("textures")
        val images = root.optJSONArray("images")
        val nodes = root.optJSONArray("nodes")

        // Map meshIndex -> optional node translation & display name
        val meshTrans = Array(meshes.length()) { floatArrayOf(0f, 0f, 0f) }
        val meshNames = Array(meshes.length()) { i -> meshes.getJSONObject(i).optString("name", "part_$i") }
        if (nodes != null) {
            for (ni in 0 until nodes.length()) {
                val n = nodes.getJSONObject(ni)
                val mi = n.optInt("mesh", -1)
                if (mi in 0 until meshes.length()) {
                    val t = n.optJSONArray("translation")
                    if (t != null && t.length() >= 3) {
                        meshTrans[mi][0] = t.getDouble(0).toFloat()
                        meshTrans[mi][1] = t.getDouble(1).toFloat()
                        meshTrans[mi][2] = t.getDouble(2).toFloat()
                    }
                    if (meshNames[mi].isBlank()) {
                        meshNames[mi] = n.optString("name", "part_$mi")
                    }
                }
            }
        }

        var embeddedTex: ByteArray? = null
        val mergedBuilder = MeshBuilder(8192)
        val parts = mutableListOf<ParsedGlbPart>()
        var overallMaxZ = 0.45f

        for (mIdx in 0 until meshes.length()) {
            val meshObj = meshes.getJSONObject(mIdx)
            val mName = meshNames[mIdx].ifBlank { "part_$mIdx" }
            val tx = meshTrans[mIdx][0]
            val ty = meshTrans[mIdx][1]
            val tz = meshTrans[mIdx][2]
            val primitives = meshObj.optJSONArray("primitives") ?: continue

            val partBuilder = MeshBuilder(2048)
            var partR = 1f; var partG = 1f; var partB = 1f
            var partMetallic = 0.0f; var partRoughness = 0.72f
            var pMinX = Float.POSITIVE_INFINITY; var pMaxX = Float.NEGATIVE_INFINITY
            var pMinY = Float.POSITIVE_INFINITY; var pMaxY = Float.NEGATIVE_INFINITY
            var pMinZ = Float.POSITIVE_INFINITY; var pMaxZ = Float.NEGATIVE_INFINITY
            var partEmissive = mName.contains("glow", ignoreCase = true) ||
                mName.contains("visor", ignoreCase = true) ||
                mName.contains("eye", ignoreCase = true) ||
                mName.contains("latch", ignoreCase = true)

            for (pIdx in 0 until primitives.length()) {
                val prim = primitives.getJSONObject(pIdx)
                val attrs = prim.optJSONObject("attributes") ?: continue
                val posAccIdx = attrs.optInt("POSITION", -1)
                if (posAccIdx < 0) continue

                val positions = readVec3Array(bytes, binStart, accessors, bufferViews, posAccIdx) ?: continue
                val normals = attrs.optInt("NORMAL", -1).let {
                    if (it >= 0) readVec3Array(bytes, binStart, accessors, bufferViews, it) else null
                }
                val uvs = attrs.optInt("TEXCOORD_0", -1).let {
                    if (it >= 0) readVec2Array(bytes, binStart, accessors, bufferViews, it) else null
                }
                val colors = attrs.optInt("COLOR_0", -1).let {
                    if (it >= 0) readVec3ColorArray(bytes, binStart, accessors, bufferViews, it) else null
                }

                var baseR = 1f; var baseG = 1f; var baseB = 1f
                var matMetallic = 0.0f; var matRoughness = 0.72f
                val matIdx = prim.optInt("material", -1)
                if (matIdx >= 0 && materials != null && matIdx < materials.length()) {
                    val matObj = materials.getJSONObject(matIdx)
                    val pbr = matObj.optJSONObject("pbrMetallicRoughness")
                    pbr?.optJSONArray("baseColorFactor")?.let { f ->
                        if (f.length() >= 3) {
                            baseR = f.getDouble(0).toFloat()
                            baseG = f.getDouble(1).toFloat()
                            baseB = f.getDouble(2).toFloat()
                        }
                    }
                    pbr?.let {
                        if (it.has("metallicFactor")) matMetallic = it.optDouble("metallicFactor", 0.0).toFloat().coerceIn(0f, 1f)
                        if (it.has("roughnessFactor")) matRoughness = it.optDouble("roughnessFactor", 0.72).toFloat().coerceIn(0.08f, 1f)
                    }
                    matObj.optJSONArray("emissiveFactor")?.let { ef ->
                        if (ef.length() >= 3) {
                            val emSum = ef.getDouble(0) + ef.getDouble(1) + ef.getDouble(2)
                            if (emSum > 0.2) partEmissive = true
                        }
                    }
                    if (embeddedTex == null && textures != null && images != null) {
                        val texIdx = pbr?.optJSONObject("baseColorTexture")?.optInt("index", -1) ?: -1
                        if (texIdx in 0 until textures.length()) {
                            val imgIdx = textures.getJSONObject(texIdx).optInt("source", -1)
                            if (imgIdx in 0 until images.length()) {
                                val imgObj = images.getJSONObject(imgIdx)
                                val bvIdx = imgObj.optInt("bufferView", -1)
                                if (bvIdx in 0 until bufferViews.length()) {
                                    val bv = bufferViews.getJSONObject(bvIdx)
                                    val offset = binStart + bv.optInt("byteOffset", 0)
                                    val len = bv.optInt("byteLength", 0)
                                    if (len > 0 && offset + len <= bytes.size) {
                                        embeddedTex = bytes.copyOfRange(offset, offset + len)
                                    }
                                }
                            }
                        }
                    }
                }
                if (pIdx == 0) {
                    partR = baseR; partG = baseG; partB = baseB
                    partMetallic = matMetallic; partRoughness = matRoughness
                }

                val indices = prim.optInt("indices", -1).let {
                    if (it >= 0) readIndexArray(bytes, binStart, accessors, bufferViews, it)
                    else IntArray(positions.size / 3) { i -> i }
                } ?: continue

                val triCount = indices.size / 3
                for (t in 0 until triCount) {
                    val i0 = indices[t * 3]
                    val i1 = indices[t * 3 + 1]
                    val i2 = indices[t * 3 + 2]
                    if (i0 * 3 + 2 >= positions.size || i1 * 3 + 2 >= positions.size || i2 * 3 + 2 >= positions.size) continue

                    val x0 = positions[i0 * 3] + tx; val y0 = positions[i0 * 3 + 1] + ty; val z0 = positions[i0 * 3 + 2] + tz
                    val x1 = positions[i1 * 3] + tx; val y1 = positions[i1 * 3 + 1] + ty; val z1 = positions[i1 * 3 + 2] + tz
                    val x2 = positions[i2 * 3] + tx; val y2 = positions[i2 * 3 + 1] + ty; val z2 = positions[i2 * 3 + 2] + tz

                    // Track tight part bounds
                    if (x0 < pMinX) pMinX = x0; if (x0 > pMaxX) pMaxX = x0
                    if (x1 < pMinX) pMinX = x1; if (x1 > pMaxX) pMaxX = x1
                    if (x2 < pMinX) pMinX = x2; if (x2 > pMaxX) pMaxX = x2
                    if (y0 < pMinY) pMinY = y0; if (y0 > pMaxY) pMaxY = y0
                    if (y1 < pMinY) pMinY = y1; if (y1 > pMaxY) pMaxY = y1
                    if (y2 < pMinY) pMinY = y2; if (y2 > pMaxY) pMaxY = y2
                    if (z0 < pMinZ) pMinZ = z0; if (z0 > pMaxZ) pMaxZ = z0
                    if (z1 < pMinZ) pMinZ = z1; if (z1 > pMaxZ) pMaxZ = z1
                    if (z2 < pMinZ) pMinZ = z2; if (z2 > pMaxZ) pMaxZ = z2

                    // Geometric fallback normal
                    val e1x = x1 - x0; val e1y = y1 - y0; val e1z = z1 - z0
                    val e2x = x2 - x0; val e2y = y2 - y0; val e2z = z2 - z0
                    var fnx = e1y * e2z - e1z * e2y
                    var fny = e1z * e2x - e1x * e2z
                    var fnz = e1x * e2y - e1y * e2x
                    val fnLen = sqrt(fnx * fnx + fny * fny + fnz * fnz).coerceAtLeast(1e-6f)
                    fnx /= fnLen; fny /= fnLen; fnz /= fnLen

                    fun emitVertex(vi: Int, px: Float, py: Float, pz: Float) {
                        var nx = if (normals != null && vi * 3 + 2 < normals.size) normals[vi * 3] else fnx
                        var ny = if (normals != null && vi * 3 + 2 < normals.size) normals[vi * 3 + 1] else fny
                        var nz = if (normals != null && vi * 3 + 2 < normals.size) normals[vi * 3 + 2] else fnz
                        val nLen = sqrt(nx * nx + ny * ny + nz * nz)
                        if (!nLen.isFinite() || nLen < 1e-5f) {
                            nx = fnx; ny = fny; nz = fnz
                        } else {
                            nx /= nLen; ny /= nLen; nz /= nLen
                        }
                        // Real UV if present, otherwise clean box-projected UV so PBR textures wrap crisply
                        val u: Float
                        val v: Float
                        if (uvs != null && vi * 2 + 1 < uvs.size) {
                            u = uvs[vi * 2]
                            v = uvs[vi * 2 + 1]
                        } else {
                            val ax = abs(nx); val ay = abs(ny); val az = abs(nz)
                            if (ay >= ax && ay >= az) {
                                u = px * 1.4f; v = pz * 1.4f
                            } else if (ax >= az) {
                                u = pz * 1.4f; v = py * 1.4f
                            } else {
                                u = px * 1.4f; v = py * 1.4f
                            }
                        }
                        val r = baseR * (if (colors != null && vi * 3 + 2 < colors.size) colors[vi * 3] else 1f)
                        val g = baseG * (if (colors != null && vi * 3 + 2 < colors.size) colors[vi * 3 + 1] else 1f)
                        val b = baseB * (if (colors != null && vi * 3 + 2 < colors.size) colors[vi * 3 + 2] else 1f)
                        partBuilder.vertex(px, py, pz, nx, ny, nz, u, v, r, g, b)
                        mergedBuilder.vertex(px, py, pz, nx, ny, nz, u, v, r, g, b)
                    }

                    emitVertex(i0, x0, y0, z0)
                    emitVertex(i1, x1, y1, z1)
                    emitVertex(i2, x2, y2, z2)
                }
            }

            val partMesh = partBuilder.build()
            if (partMesh.vertexCount > 0) {
                overallMaxZ = max(overallMaxZ, pMaxZ)
                parts.add(
                    ParsedGlbPart(
                        name = mName,
                        mesh = partMesh,
                        baseR = partR,
                        baseG = partG,
                        baseB = partB,
                        minX = pMinX,
                        maxX = pMaxX,
                        minY = pMinY,
                        maxY = pMaxY,
                        minZ = pMinZ,
                        maxZ = pMaxZ,
                        isEmissive = partEmissive,
                        metallicFactor = partMetallic,
                        roughnessFactor = partRoughness
                    )
                )
            }
        }

        val built = mergedBuilder.build()
        return if (built.vertexCount > 0) {
            ParsedGlbModel(
                mesh = built,
                embeddedTextureBytes = embeddedTex,
                nodeName = meshNames.firstOrNull() ?: "glb_mesh",
                parts = parts,
                muzzleForwardZ = overallMaxZ.coerceIn(0.40f, 1.45f)
            )
        } else null
    }

    private fun readVec3Array(
        bytes: ByteArray, binStart: Int,
        accessors: org.json.JSONArray, bufferViews: org.json.JSONArray,
        accIdx: Int
    ): FloatArray? {
        val acc = accessors.getJSONObject(accIdx)
        if (acc.optInt("componentType") != COMP_FLOAT) return null
        val bvIdx = acc.optInt("bufferView", -1)
        if (bvIdx < 0) return null
        val bv = bufferViews.getJSONObject(bvIdx)
        val count = acc.optInt("count", 0)
        val stride = bv.optInt("byteStride", 12).takeIf { it > 0 } ?: 12
        val base = binStart + bv.optInt("byteOffset", 0) + acc.optInt("byteOffset", 0)
        if (count <= 0 || base + (count - 1) * stride + 12 > bytes.size) return null
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val out = FloatArray(count * 3)
        for (i in 0 until count) {
            val pos = base + i * stride
            out[i * 3] = buf.getFloat(pos)
            out[i * 3 + 1] = buf.getFloat(pos + 4)
            out[i * 3 + 2] = buf.getFloat(pos + 8)
        }
        return out
    }

    private fun readVec2Array(
        bytes: ByteArray, binStart: Int,
        accessors: org.json.JSONArray, bufferViews: org.json.JSONArray,
        accIdx: Int
    ): FloatArray? {
        val acc = accessors.getJSONObject(accIdx)
        if (acc.optInt("componentType") != COMP_FLOAT) return null
        val bvIdx = acc.optInt("bufferView", -1)
        if (bvIdx < 0) return null
        val bv = bufferViews.getJSONObject(bvIdx)
        val count = acc.optInt("count", 0)
        val stride = bv.optInt("byteStride", 8).takeIf { it > 0 } ?: 8
        val base = binStart + bv.optInt("byteOffset", 0) + acc.optInt("byteOffset", 0)
        if (count <= 0 || base + (count - 1) * stride + 8 > bytes.size) return null
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val out = FloatArray(count * 2)
        for (i in 0 until count) {
            val pos = base + i * stride
            out[i * 2] = buf.getFloat(pos)
            out[i * 2 + 1] = buf.getFloat(pos + 4)
        }
        return out
    }

    private fun readVec3ColorArray(
        bytes: ByteArray, binStart: Int,
        accessors: org.json.JSONArray, bufferViews: org.json.JSONArray,
        accIdx: Int
    ): FloatArray? {
        val acc = accessors.getJSONObject(accIdx)
        if (acc.optInt("componentType") != COMP_FLOAT) return null
        val type = acc.optString("type", "VEC3")
        val elemBytes = if (type == "VEC4") 16 else 12
        val bvIdx = acc.optInt("bufferView", -1)
        if (bvIdx < 0) return null
        val bv = bufferViews.getJSONObject(bvIdx)
        val count = acc.optInt("count", 0)
        val stride = bv.optInt("byteStride", elemBytes).takeIf { it > 0 } ?: elemBytes
        val base = binStart + bv.optInt("byteOffset", 0) + acc.optInt("byteOffset", 0)
        if (count <= 0 || base + (count - 1) * stride + elemBytes > bytes.size) return null
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val out = FloatArray(count * 3)
        for (i in 0 until count) {
            val pos = base + i * stride
            out[i * 3] = buf.getFloat(pos)
            out[i * 3 + 1] = buf.getFloat(pos + 4)
            out[i * 3 + 2] = buf.getFloat(pos + 8)
        }
        return out
    }

    private fun readIndexArray(
        bytes: ByteArray, binStart: Int,
        accessors: org.json.JSONArray, bufferViews: org.json.JSONArray,
        accIdx: Int
    ): IntArray? {
        val acc = accessors.getJSONObject(accIdx)
        val comp = acc.optInt("componentType")
        val bvIdx = acc.optInt("bufferView", -1)
        if (bvIdx < 0) return null
        val bv = bufferViews.getJSONObject(bvIdx)
        val count = acc.optInt("count", 0)
        val base = binStart + bv.optInt("byteOffset", 0) + acc.optInt("byteOffset", 0)
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val out = IntArray(count)
        when (comp) {
            COMP_UNSIGNED_BYTE -> {
                if (base + count > bytes.size) return null
                for (i in 0 until count) out[i] = bytes[base + i].toInt() and 0xFF
            }
            COMP_UNSIGNED_SHORT -> {
                if (base + count * 2 > bytes.size) return null
                for (i in 0 until count) out[i] = buf.getShort(base + i * 2).toInt() and 0xFFFF
            }
            COMP_UNSIGNED_INT -> {
                if (base + count * 4 > bytes.size) return null
                for (i in 0 until count) out[i] = buf.getInt(base + i * 4)
            }
            else -> return null
        }
        return out
    }

    private fun uploadTextureBytes(imageBytes: ByteArray): Int {
        if (imageBytes.isEmpty()) return 0
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching { BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size, bounds) }
        val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
        var sample = 1
        while (maxDim / sample > 1024) sample *= 2

        var bmp: android.graphics.Bitmap? = null
        while (sample <= 8 && bmp == null) {
            try {
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
                }
                bmp = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size, opts)
            } catch (_: OutOfMemoryError) {
                sample *= 2
            } catch (_: Exception) {
                return 0
            }
        }
        val decoded = bmp ?: return 0
        return try {
            val ids = IntArray(1)
            GLES20.glGenTextures(1, ids, 0)
            if (ids[0] == 0) return 0
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, ids[0])
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_REPEAT)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_REPEAT)
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, decoded, 0)
            GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
            ids[0]
        } catch (_: Exception) {
            0
        } finally {
            if (!decoded.isRecycled) decoded.recycle()
        }
    }
}
