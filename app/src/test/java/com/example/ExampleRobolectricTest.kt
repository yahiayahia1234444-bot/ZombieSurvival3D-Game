package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.isFacebookConfigured
import com.example.engine.GlbModelLoader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.nio.ByteBuffer
import java.nio.ByteOrder

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertTrue("Expected non-blank app_name", appName.isNotBlank())
  }

  @Test
  fun `parseGlb parses valid GLB v2 binary triangle`() {
    // 3 vertices (VEC3 float) + 3 indices (UNSIGNED_SHORT) padded to 4-byte boundary
    val binBuf = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
    // v0 (0, 0, 0), v1 (1, 0, 0), v2 (0, 1, 0)
    binBuf.putFloat(0f).putFloat(0f).putFloat(0f)
    binBuf.putFloat(1f).putFloat(0f).putFloat(0f)
    binBuf.putFloat(0f).putFloat(1f).putFloat(0f)
    // indices 0, 1, 2 (6 bytes + 2 padding bytes)
    binBuf.putShort(0).putShort(1).putShort(2).putShort(0)
    val binBytes = binBuf.array()

    val jsonRaw = """{"asset":{"version":"2.0"},"buffers":[{"byteLength":44}],"bufferViews":[{"buffer":0,"byteOffset":0,"byteLength":36},{"buffer":0,"byteOffset":36,"byteLength":6}],"accessors":[{"bufferView":0,"componentType":5126,"count":3,"type":"VEC3"},{"bufferView":1,"componentType":5123,"count":3,"type":"SCALAR"}],"materials":[{"pbrMetallicRoughness":{"baseColorFactor":[0.8,0.4,0.2,1.0]}}],"meshes":[{"name":"tri_test","primitives":[{"attributes":{"POSITION":0},"indices":1,"material":0}]}]}"""
    val jsonPadLen = (4 - (jsonRaw.toByteArray(Charsets.UTF_8).size % 4)) % 4
    val jsonBytes = (jsonRaw + " ".repeat(jsonPadLen)).toByteArray(Charsets.UTF_8)

    val totalLen = 12 + 8 + jsonBytes.size + 8 + binBytes.size
    val glb = ByteBuffer.allocate(totalLen).order(ByteOrder.LITTLE_ENDIAN)
    glb.putInt(0x46546C67) // "glTF"
    glb.putInt(2)          // version 2
    glb.putInt(totalLen)
    glb.putInt(jsonBytes.size)
    glb.putInt(0x4E4F534A) // "JSON"
    glb.put(jsonBytes)
    glb.putInt(binBytes.size)
    glb.putInt(0x004E4942) // "BIN\0"
    glb.put(binBytes)

    val parsed = GlbModelLoader.parseGlb(glb.array())
    assertNotNull("Expected valid parsed GLB model", parsed)
    assertEquals("tri_test", parsed!!.nodeName)
    assertEquals(3, parsed.mesh.vertexCount)
  }

  @Test
  fun `isFacebookConfigured returns false on blank Meta placeholders`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    assertFalse("Expected unconfigured Meta App ID / Client Token to return false safely", isFacebookConfigured(context))
  }
}
