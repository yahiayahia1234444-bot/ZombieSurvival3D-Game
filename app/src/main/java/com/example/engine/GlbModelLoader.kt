package com.example.engine

import android.content.Context
import android.graphics.BitmapFactory
import android.opengl.GLES20
import android.opengl.GLUtils
import org.json.JSONObject
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

/**
 * Real lightweight Binary glTF 2.0 (.glb) model loader for OpenGL ES 2.0.
 *
 * Parses standard GLB v2 containers (JSON + BIN chunks) including POSITION, NORMAL,
 * TEXCOORD_0, COLOR_0, indices (uint8/uint16/uint32), PBR baseColorFactor, and embedded
 * PNG/JPEG baseColor textures with zero heavy external engine dependencies.
 *
 * Drop any `.glb` file into `app/src/main/assets/models/` (e.g. `fares.glb`, `salma.glb`,
 * `zombie_normal.glb`, `zombie_boss.glb`) and the renderer loads it automatically while
 * falling back to our sculpted procedural meshes whenever an external `.glb` is absent.
 */
data class ParsedGlbModel(
    val mesh: SimpleMesh,
    val embeddedTextureBytes: ByteArray? = null,
    val nodeName: String = "mesh"
)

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
        val textureId: Int = 0
    )

    private val assetCache = mutableMapOf<String, LoadedGlbAsset?>()

    /**
     * Loads a GLB asset from Android assets (`assets/models/<fileName>`) on the GL thread.
     * Returns null cleanly if no `.glb` asset is bundled with that name.
     */
    fun loadFromAssets(context: Context, fileName: String): LoadedGlbAsset? {
        if (assetCache.containsKey(fileName)) return assetCache[fileName]
        val loaded = try {
            val bytes = context.assets.open("models/$fileName").use { it.readBytes() }
            val parsed = parseGlb(bytes) ?: return null
            val texId = parsed.embeddedTextureBytes?.let { uploadTextureBytes(it) } ?: 0
            LoadedGlbAsset(parsed.mesh, texId)
        } catch (_: Throwable) {
            null
        }
        assetCache[fileName] = loaded
        return loaded
    }

    fun clearCache() {
        assetCache.clear()
    }

    /**
     * Pure-JVM testable GLB v2 binary parser returning a GPU-ready [SimpleMesh].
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

        val meshObj = meshes.getJSONObject(0)
        val meshName = meshObj.optString("name", "glb_mesh")
        val primitives = meshObj.optJSONArray("primitives") ?: return null
        if (primitives.length() == 0) return null

        val materials = root.optJSONArray("materials")
        val textures = root.optJSONArray("textures")
        val images = root.optJSONArray("images")

        var embeddedTex: ByteArray? = null
        val builder = MeshBuilder(4096)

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
            val matIdx = prim.optInt("material", -1)
            if (matIdx >= 0 && materials != null && matIdx < materials.length()) {
                val pbr = materials.getJSONObject(matIdx).optJSONObject("pbrMetallicRoughness")
                pbr?.optJSONArray("baseColorFactor")?.let { f ->
                    if (f.length() >= 3) {
                        baseR = f.getDouble(0).toFloat()
                        baseG = f.getDouble(1).toFloat()
                        baseB = f.getDouble(2).toFloat()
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

                val x0 = positions[i0 * 3]; val y0 = positions[i0 * 3 + 1]; val z0 = positions[i0 * 3 + 2]
                val x1 = positions[i1 * 3]; val y1 = positions[i1 * 3 + 1]; val z1 = positions[i1 * 3 + 2]
                val x2 = positions[i2 * 3]; val y2 = positions[i2 * 3 + 1]; val z2 = positions[i2 * 3 + 2]

                // Compute geometric fallback normal when NORMAL attribute is absent
                val e1x = x1 - x0; val e1y = y1 - y0; val e1z = z1 - z0
                val e2x = x2 - x0; val e2y = y2 - y0; val e2z = z2 - z0
                var fnx = e1y * e2z - e1z * e2y
                var fny = e1z * e2x - e1x * e2z
                var fnz = e1x * e2y - e1y * e2x
                val fnLen = sqrt(fnx * fnx + fny * fny + fnz * fnz).coerceAtLeast(1e-6f)
                fnx /= fnLen; fny /= fnLen; fnz /= fnLen

                fun emitVertex(vi: Int, px: Float, py: Float, pz: Float) {
                    val nx = if (normals != null && vi * 3 + 2 < normals.size) normals[vi * 3] else fnx
                    val ny = if (normals != null && vi * 3 + 2 < normals.size) normals[vi * 3 + 1] else fny
                    val nz = if (normals != null && vi * 3 + 2 < normals.size) normals[vi * 3 + 2] else fnz
                    val u = if (uvs != null && vi * 2 + 1 < uvs.size) uvs[vi * 2] else 0f
                    val v = if (uvs != null && vi * 2 + 1 < uvs.size) uvs[vi * 2 + 1] else 0f
                    val r = baseR * (if (colors != null && vi * 3 + 2 < colors.size) colors[vi * 3] else 1f)
                    val g = baseG * (if (colors != null && vi * 3 + 2 < colors.size) colors[vi * 3 + 1] else 1f)
                    val b = baseB * (if (colors != null && vi * 3 + 2 < colors.size) colors[vi * 3 + 2] else 1f)
                    builder.vertex(px, py, pz, nx, ny, nz, u, v, r, g, b)
                }

                emitVertex(i0, x0, y0, z0)
                emitVertex(i1, x1, y1, z1)
                emitVertex(i2, x2, y2, z2)
            }
        }

        val built = builder.build()
        return if (built.vertexCount > 0) ParsedGlbModel(built, embeddedTex, meshName) else null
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
        val bmp = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size) ?: return 0
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, ids[0])
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_REPEAT)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_REPEAT)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
        GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
        bmp.recycle()
        return ids[0]
    }
}
