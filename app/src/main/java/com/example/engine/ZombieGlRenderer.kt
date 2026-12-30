package com.example.engine

import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.data.CrashDiagnostics
import com.example.game.inventory.InventoryManager
import com.example.game.model.BackpackTier
import com.example.game.model.BundledGlbCatalog
import com.example.game.model.CharacterPreset
import com.example.game.model.GraphicsTier
import com.example.game.model.StageEnvironmentSpec
import com.example.game.model.SurvivorGender
import com.example.game.model.WeaponId
import com.example.game.model.ZombieAttachmentStyle
import com.example.game.model.ZombieType
import com.example.game.model.ZoneId
import com.example.game.model.ZoneWeather
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Adaptive OpenGL ES 2.0 3D renderer supporting low-end through flagship Android devices.
 * Features:
 * - Dynamic internal render scale via offscreen FBO (keeps Compose HUD crisp at native resolution)
 * - 4 real GraphicsTier presets (textures 64..512px, mipmaps, shadows, reflections, draw distance, vegetation, FX)
 * - Independent FPS frame pacer (30 / 45 / 60 / 90 / 120)
 * - Textured Blinn-Phong specular + Fresnel rim + hemisphere lighting + sky reflection sheen (Ultra)
 * - Sculpted anatomical articulated survivors, zombies, bosses with High/Low LOD & death-fall animations
 * - Projected directional contact shadows, camera obstacle pull-in, and 3D biome weather particles
 */
class ZombieGlRenderer(
    private val sim: GameSimulation,
    private val onHudTick: (HudSnapshot) -> Unit,
    private val appContext: Context? = null
) : GLSurfaceView.Renderer {

    private var sceneProgram = 0
    private var aPos = 0
    private var aNorm = 0
    private var aUv = 0
    private var aCol = 0
    private var uMvp = 0
    private var uModel = 0
    private var uTint = 0
    private var uFogColor = 0
    private var uFogDensity = 0
    private var uLightDir = 0
    private var uLightColor = 0
    private var uSkyHorizon = 0
    private var uSkyZenith = 0
    private var uCamPos = 0
    private var uTex = 0
    private var uNormalTex = 0
    private var uOrmTex = 0
    private var uUseNormalMap = 0
    private var uUseOrmMap = 0
    private var uTexDetailMode = 0
    private var uTexAvgLum = 0
    private var uTexStrength = 0
    private var uSpecStrength = 0
    private var uRimStrength = 0
    private var uReflectStrength = 0
    private var uEmissiveMode = 0
    private var uIgnoreFog = 0
    private var uAlpha = 0
    private var uAoStrength = 0
    private var uFogQuality = 0
    private var uBloomBoost = 0
    private var uTime = 0
    private var uWindStrength = 0
    private var uWaterMode = 0
    private var uLightning = 0
    private var uMuzzleLightPos = 0
    private var uMuzzleLightIntensity = 0
    private var uShadowMap = 0
    private var uShadowMatrix = 0
    private var uUseShadowMap = 0

    // Real directional shadow map (GLES 2.0 OES_depth_texture FBO with safe fallback)
    private var shadowProgram = 0
    private var sPos = 0
    private var sMvp = 0
    private var shadowFbo = 0
    private var shadowTex = 0
    private var shadowMapSize = 0
    private var hasDepthTextureExt = false
    private var hasDepth24Ext = false
    private val lightViewMatrix = FloatArray(16)
    private val lightProjMatrix = FloatArray(16)
    private val lightVpMatrix = FloatArray(16)
    private var glContextEpoch = 0
    private var roofAlpha = 1.0f

    // Fullscreen blit shader for dynamic internal render scale
    private var blitProgram = 0
    private var bPos = 0
    private var bUv = 0
    private var bTex = 0
    private var bTexelSize = 0
    private var bAaEnabled = 0
    private var fboId = 0
    private var fboTex = 0
    private var fboDepth = 0
    private var fboW = 0
    private var fboH = 0
    private var screenW = 1280
    private var screenH = 720

    private val blitQuad: FloatBuffer by lazy {
        val verts = floatArrayOf(
            -1f, -1f, 0f, 0f,
             1f, -1f, 1f, 0f,
             1f,  1f, 1f, 1f,
            -1f, -1f, 0f, 0f,
             1f,  1f, 1f, 1f,
            -1f,  1f, 0f, 1f
        )
        ByteBuffer.allocateDirect(verts.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(verts)
            position(0)
        }
    }

    private val textures = ProceduralTextures()
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    private val loadedChunks = mutableMapOf<ZoneId, ZoneChunkMeshes>()
    private val loadedWaterMeshes = mutableMapOf<ZoneId, SimpleMesh>()
    private val loadedDetailMeshes = mutableMapOf<ZoneId, WorldDetailMeshes>()
    private val remoteWalkPhases = mutableMapOf<String, Float>()
    private val remoteLastPos = mutableMapOf<String, Pair<Float, Float>>()

    // Weather particles & preallocated sky cloud anchors (zero per-frame allocations)
    private val weatherSeeds = FloatArray(180) { i -> ((i * 73) % 997) / 997f }
    private val industrialStackX = floatArrayOf(-24f, -10f, 14f, 28f)
    private val industrialStackZ = floatArrayOf(-28f, -34f, -34f, -28f)
    private val industrialStackY = floatArrayOf(24f, 29f, 24f, 29f)
    private val cloudAngle = FloatArray(12) { i -> i * 30f + (i % 3) * 9f }
    private val cloudDist = FloatArray(12) { i -> 92f + (i % 4) * 28f }
    private val cloudHeight = FloatArray(12) { i -> 54f + (i % 3) * 14f }
    private val cloudScaleX = FloatArray(12) { i -> 18f + (i % 4) * 7f }
    private val cloudScaleZ = FloatArray(12) { i -> 11f + (i % 3) * 5f }

    private var currentFogR = 0.32f
    private var currentFogG = 0.40f
    private var currentFogB = 0.50f
    private var currentSkyHR = 0.46f
    private var currentSkyHG = 0.56f
    private var currentSkyHB = 0.72f
    private var currentSkyZR = 0.14f
    private var currentSkyZG = 0.22f
    private var currentSkyZB = 0.36f
    private var currentLightR = 0.96f
    private var currentLightG = 0.92f
    private var currentLightB = 0.86f

    private var lastFrameNs = System.nanoTime()
    private var paceStartNs = System.nanoTime()
    private var hudAccum = 0f
    private var fpsCount = 0
    private var fpsTimer = 0f
    private var currentFps = 60
    private var animTime = 0f
    private var surfaceAspect = 16f / 9f
    private var currentFov = 62f
    private var activeTierApplied: GraphicsTier? = null
    private var activeTexSizeApplied: Int = 0
    private var activeDrawDistApplied: Float = 0f
    private var activeRenderScaleApplied: Float = 1f

    // Smoothed camera state for cinematic RE2/Free Fire feel
    private var smoothCamX = 0f
    private var smoothCamY = 3.2f
    private var smoothCamZ = 10f
    private var camInitialized = false

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        glContextEpoch++
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_BACK)
        val exts = runCatching { GLES20.glGetString(GLES20.GL_EXTENSIONS) ?: "" }.getOrDefault("")
        hasDepthTextureExt = exts.contains("OES_depth_texture")
        hasDepth24Ext = exts.contains("OES_depth24")
        shadowFbo = 0; shadowTex = 0; shadowMapSize = 0
        fboId = 0; fboTex = 0; fboDepth = 0; fboW = 0; fboH = 0

        val vertSrc = """
            uniform mat4 uMvp;
            uniform mat4 uModel;
            uniform mat4 uShadowMatrix;
            uniform float uTime;
            uniform float uWindStrength;
            attribute vec3 aPos;
            attribute vec3 aNorm;
            attribute vec2 aUv;
            attribute vec3 aCol;
            varying vec3 vWorldPos;
            varying vec3 vNorm;
            varying vec2 vUv;
            varying vec3 vColor;
            varying float vDist;
            varying vec4 vShadowCoord;
            void main() {
                vec3 displaced = aPos;
                if (uWindStrength > 0.005) {
                    float hWeight = clamp((aPos.y - 0.12) * 0.25, 0.0, 1.0);
                    float phase = aPos.x * 0.35 + aPos.z * 0.28 + uTime * 2.1;
                    displaced.x += sin(phase) * uWindStrength * 0.16 * hWeight;
                    displaced.z += cos(phase * 0.82) * uWindStrength * 0.11 * hWeight;
                }
                vec4 worldPos = uModel * vec4(displaced, 1.0);
                gl_Position = uMvp * vec4(displaced, 1.0);
                vWorldPos = worldPos.xyz;
                vNorm = mat3(uModel) * aNorm;
                vUv = aUv;
                vColor = aCol;
                vDist = length(gl_Position.xyz);
                vShadowCoord = uShadowMatrix * worldPos;
            }
        """.trimIndent()

        val fragSrc = """
            precision mediump float;
            uniform sampler2D uTex;
            uniform sampler2D uNormalTex;
            uniform sampler2D uOrmTex;
            uniform sampler2D uShadowMap;
            uniform float uUseNormalMap;
            uniform float uUseOrmMap;
            uniform float uUseShadowMap;
            uniform float uTexDetailMode;
            uniform float uTexAvgLum;
            uniform float uTexStrength;
            uniform vec3 uTint;
            uniform vec3 uFogColor;
            uniform float uFogDensity;
            uniform vec3 uLightDir;
            uniform vec3 uLightColor;
            uniform vec3 uSkyHorizon;
            uniform vec3 uSkyZenith;
            uniform vec3 uCamPos;
            uniform float uSpecStrength;
            uniform float uRimStrength;
            uniform float uReflectStrength;
            uniform float uEmissiveMode;
            uniform float uIgnoreFog;
            uniform float uAlpha;
            uniform float uAoStrength;
            uniform float uFogQuality;
            uniform float uBloomBoost;
            uniform float uTime;
            uniform float uWaterMode;
            uniform float uLightning;
            uniform vec3 uMuzzleLightPos;
            uniform float uMuzzleLightIntensity;
            varying vec3 vWorldPos;
            varying vec3 vNorm;
            varying vec2 vUv;
            varying vec3 vColor;
            varying float vDist;
            varying vec4 vShadowCoord;
            vec3 acesFilm(vec3 x) {
                float a = 2.51;
                float b = 0.03;
                float c = 2.43;
                float d = 0.59;
                float e = 0.14;
                return clamp((x * (a * x + b)) / (x * (c * x + d) + e), 0.0, 1.0);
            }
            float sampleShadowPcf(vec4 sc, float ndl) {
                if (uUseShadowMap < 0.5) return 1.0;
                vec3 proj = sc.xyz / max(sc.w, 0.0001);
                vec2 uv = proj.xy * 0.5 + 0.5;
                float curZ = proj.z * 0.5 + 0.5;
                if (uv.x < 0.01 || uv.x > 0.99 || uv.y < 0.01 || uv.y > 0.99 || curZ > 0.999) return 1.0;
                float bias = max(0.0045 * (1.0 - ndl), 0.0018);
                vec2 texel = vec2(0.0009765625);
                float lit = 0.0;
                lit += (curZ - bias <= texture2D(uShadowMap, uv + vec2(-texel.x, -texel.y)).r) ? 1.0 : 0.0;
                lit += (curZ - bias <= texture2D(uShadowMap, uv + vec2( texel.x, -texel.y)).r) ? 1.0 : 0.0;
                lit += (curZ - bias <= texture2D(uShadowMap, uv + vec2(-texel.x,  texel.y)).r) ? 1.0 : 0.0;
                lit += (curZ - bias <= texture2D(uShadowMap, uv + vec2( texel.x,  texel.y)).r) ? 1.0 : 0.0;
                return mix(0.46, 1.0, lit * 0.25);
            }
            void main() {
                vec4 texCol = texture2D(uTex, vUv);
                vec3 detailTex = texCol.rgb;
                if (uTexDetailMode > 0.5) {
                    float safeLum = max(uTexAvgLum, 0.20);
                    vec3 normTex = clamp(texCol.rgb / safeLum, 0.56, 1.50);
                    detailTex = mix(vec3(1.0), normTex, clamp(uTexStrength, 0.0, 1.0));
                }
                vec3 base = vColor * uTint * detailTex;
                if (uIgnoreFog > 1.5) {
                    gl_FragColor = vec4(base, texCol.a * uAlpha);
                    return;
                }
                if (uIgnoreFog > 0.5) {
                    vec3 skyGrad = mix(uSkyHorizon, uSkyZenith, clamp(pow(vColor.r, 0.78), 0.0, 1.0));
                    vec3 skyDir = normalize(vWorldPos - uCamPos);
                    vec3 sunDirN = normalize(uLightDir);
                    float sunDot = max(dot(skyDir, sunDirN), 0.0);
                    float sunDisc = smoothstep(0.9968, 0.9991, sunDot);
                    float mieHalo = pow(sunDot, 12.0) * 0.30 + pow(sunDot, 72.0) * 0.42;
                    float horizonGlow = pow(1.0 - abs(skyDir.y), 4.0) * 0.14;
                    vec3 lightningGlow = vec3(0.75, 0.85, 1.0) * (uLightning * 0.55);
                    vec3 skyOut = skyGrad + uLightColor * (mieHalo + sunDisc * 1.2) + uSkyHorizon * horizonGlow + lightningGlow;
                    gl_FragColor = vec4(clamp(skyOut, 0.0, 1.0), 1.0);
                    return;
                }
                if (uWaterMode > 0.5) {
                    vec2 uv1 = vUv + vec2(uTime * 0.030, uTime * 0.020);
                    vec2 uv2 = vUv * 1.65 - vec2(uTime * 0.022, -uTime * 0.016);
                    vec3 n1 = texture2D(uNormalTex, uv1).xyz * 2.0 - 1.0;
                    vec3 n2 = texture2D(uNormalTex, uv2).xyz * 2.0 - 1.0;
                    vec3 wn = normalize(vec3((n1.x + n2.x) * 0.38, 1.0, (n1.y + n2.y) * 0.38));
                    vec3 vVecW = normalize(uCamPos - vWorldPos);
                    vec3 lDirW = normalize(uLightDir);
                    float fresnelW = pow(1.0 - max(dot(wn, vVecW), 0.0), 3.4);
                    vec3 reflDir = reflect(-vVecW, wn);
                    vec3 reflSky = mix(uSkyHorizon, uSkyZenith, clamp(reflDir.y * 0.85 + 0.12, 0.0, 1.0)) + vec3(uLightning * 0.45);
                    vec3 hW = normalize(lDirW + vVecW);
                    float glint = pow(max(dot(wn, hW), 0.0), 96.0) * 1.65;
                    float caustic = 0.5 + 0.5 * sin(vWorldPos.x * 1.9 + vWorldPos.z * 1.4 - uTime * 2.8);
                    vec3 deepTint = vColor * (0.46 + caustic * 0.12);
                    vec3 waterBase = mix(deepTint, reflSky, clamp(fresnelW * 0.86 + 0.14, 0.14, 0.92)) + uLightColor * glint;
                    float fogW = clamp(exp(-pow(vDist * uFogDensity, 1.85)), 0.0, 1.0);
                    gl_FragColor = vec4(mix(uFogColor, acesFilm(waterBase * 1.12), fogW), clamp(0.60 + fresnelW * 0.34, 0.56, 0.94));
                    return;
                }
                if (uEmissiveMode > 0.5) {
                    float fogE = clamp(exp(-pow(vDist * uFogDensity * 0.72, 1.85)), 0.0, 1.0);
                    vec3 glowCol = base * (1.16 + uBloomBoost * 0.22);
                    gl_FragColor = vec4(mix(uFogColor, acesFilm(glowCol * 1.15), fogE), texCol.a * uAlpha);
                    return;
                }
                float nLen = length(vNorm);
                vec3 n = nLen > 0.0001 ? (vNorm / nLen) : vec3(0.0, 1.0, 0.0);
                if (uUseNormalMap > 0.5) {
                    vec3 nm = texture2D(uNormalTex, vUv).xyz * 2.0 - 1.0;
                    vec3 upRef = abs(n.y) < 0.92 ? vec3(0.0, 1.0, 0.0) : vec3(1.0, 0.0, 0.0);
                    vec3 tRaw = cross(upRef, n);
                    float tLen = length(tRaw);
                    vec3 t = tLen > 0.0001 ? (tRaw / tLen) : vec3(1.0, 0.0, 0.0);
                    vec3 b = cross(n, t);
                    float normBoost = mix(0.46, 0.68, clamp(uFogQuality * 0.5, 0.0, 1.0));
                    vec3 perturbed = n + (t * nm.x + b * nm.y) * normBoost;
                    float pLen = length(perturbed);
                    n = pLen > 0.0001 ? (perturbed / pLen) : n;
                }
                vec3 orm = (uUseOrmMap > 0.5) ? texture2D(uOrmTex, vUv).rgb : vec3(1.0, 0.72, 0.0);
                float texAo = mix(1.0, orm.r, clamp(uAoStrength, 0.0, 1.0));
                float roughness = clamp(orm.g, 0.14, 0.98);
                float metallic = clamp(orm.b, 0.0, 0.95);

                float lLen = length(uLightDir);
                vec3 l = lLen > 0.0001 ? (uLightDir / lLen) : vec3(0.3, 0.9, 0.2);
                vec3 vVec = uCamPos - vWorldPos;
                float vLen = length(vVec);
                vec3 v = vLen > 0.0001 ? (vVec / vLen) : vec3(0.0, 0.0, 1.0);
                float ndl = max(dot(n, l), 0.0);
                float wrap = max((dot(n, l) + 0.36) / 1.36, 0.0);
                float shadowVis = sampleShadowPcf(vShadowCoord, ndl);
                float hemi = 0.50 + 0.30 * n.y;
                float giBounce = max(-n.y, 0.0) * 0.16 * clamp(uAoStrength, 0.35, 1.0);
                float groundBand = clamp(vWorldPos.y / 1.35, 0.0, 1.0);
                float geoAo = mix(1.0, 0.68 + 0.32 * mix(0.62 + 0.38 * max(n.y, 0.0), 1.0, groundBand), clamp(uAoStrength, 0.0, 1.0));
                float aoFactor = geoAo * texAo;

                vec3 hVec = l + v;
                float hLen = length(hVec);
                vec3 h = hLen > 0.0001 ? (hVec / hLen) : l;
                float shininess = mix(96.0, 14.0, roughness * roughness);
                float specScale = mix(0.18, 1.45, (1.0 - roughness) * 0.65 + metallic * 0.35);
                float specPow = pow(max(dot(n, h), 0.0), shininess) * uSpecStrength * specScale * ndl * shadowVis;
                vec3 specTint = mix(uLightColor, base * uLightColor * 1.45, metallic);
                float rim = pow(1.0 - max(dot(n, v), 0.0), 3.0) * uRimStrength;

                vec3 skyRefl = mix(uSkyHorizon * 0.88, uSkyZenith * 1.28 + vec3(0.14, 0.18, 0.24), clamp(n.y * 0.5 + 0.5, 0.0, 1.0));
                float reflMult = mix(0.30, 1.0, metallic * 0.65 + (1.0 - roughness) * 0.35);
                float fresnel = pow(1.0 - max(dot(n, v), 0.0), 2.5) * uReflectStrength * reflMult;

                // Dynamic real-time muzzle flash local point light
                vec3 localLight = vec3(0.0);
                if (uMuzzleLightIntensity > 0.01) {
                    vec3 mVec = uMuzzleLightPos - vWorldPos;
                    float mDistSq = dot(mVec, mVec);
                    float mAtten = uMuzzleLightIntensity / (1.0 + mDistSq * 0.16);
                    float mNdl = max(dot(n, normalize(mVec)), 0.0);
                    localLight = vec3(1.0, 0.68, 0.26) * (mAtten * (0.35 + 0.65 * mNdl));
                }

                vec3 giColor = mix(uSkyHorizon, uLightColor, 0.38) * giBounce;
                vec3 diffBase = base * (1.0 - metallic * 0.32);
                vec3 lit = diffBase * (hemi * aoFactor + wrap * 0.96 * uLightColor * shadowVis + localLight + vec3(uLightning * 0.48)) +
                    base * giColor + specTint * specPow +
                    mix(uSkyHorizon, vec3(0.86, 0.94, 1.0), 0.50) * rim;
                lit = mix(lit, skyRefl * mix(vec3(1.0), base * 1.35, metallic), clamp(fresnel, 0.0, 0.45));
                // Balanced ACES filmic tone map keeps crisp highlights & clear midtone detail
                lit = mix(lit, acesFilm(lit * 1.16), 0.54);

                float heightAttn = mix(1.0, clamp(1.0 - max(vWorldPos.y, 0.0) * 0.028, 0.42, 1.0), clamp(uFogQuality * 0.5, 0.0, 1.0));
                float fogFactor = clamp(exp(-pow(vDist * uFogDensity * heightAttn, 1.92)), 0.0, 1.0);
                float scatterAmt = pow(max(dot(-v, l), 0.0), 6.0) * clamp(uFogQuality * 0.14, 0.0, 0.28);
                vec3 fogTint = mix(uFogColor, uLightColor * 0.85 + uSkyHorizon * 0.24, scatterAmt);
                vec3 finalCol = mix(fogTint, lit, fogFactor);
                gl_FragColor = vec4(finalCol, texCol.a * uAlpha);
            }
        """.trimIndent()

        val fallbackFragSrc = """
            precision mediump float;
            uniform sampler2D uTex;
            uniform vec3 uTint;
            uniform float uAlpha;
            varying vec3 vColor;
            varying vec2 vUv;
            void main() {
                vec3 c = max(vColor * uTint * 1.15, vec3(0.12));
                gl_FragColor = vec4(c, texture2D(uTex, vUv).a * uAlpha);
            }
        """.trimIndent()

        sceneProgram = linkProgram(vertSrc, fragSrc)
        if (sceneProgram == 0) {
            CrashDiagnostics.recordError("GL_FALLBACK_SHADER", IllegalStateException("Primary scene shader failed; using bright unlit fallback"))
            sceneProgram = linkProgram(vertSrc, fallbackFragSrc)
        }
        aPos = GLES20.glGetAttribLocation(sceneProgram, "aPos")
        aNorm = GLES20.glGetAttribLocation(sceneProgram, "aNorm")
        aUv = GLES20.glGetAttribLocation(sceneProgram, "aUv")
        aCol = GLES20.glGetAttribLocation(sceneProgram, "aCol")
        uMvp = GLES20.glGetUniformLocation(sceneProgram, "uMvp")
        uModel = GLES20.glGetUniformLocation(sceneProgram, "uModel")
        uTint = GLES20.glGetUniformLocation(sceneProgram, "uTint")
        uFogColor = GLES20.glGetUniformLocation(sceneProgram, "uFogColor")
        uFogDensity = GLES20.glGetUniformLocation(sceneProgram, "uFogDensity")
        uLightDir = GLES20.glGetUniformLocation(sceneProgram, "uLightDir")
        uLightColor = GLES20.glGetUniformLocation(sceneProgram, "uLightColor")
        uSkyHorizon = GLES20.glGetUniformLocation(sceneProgram, "uSkyHorizon")
        uSkyZenith = GLES20.glGetUniformLocation(sceneProgram, "uSkyZenith")
        uCamPos = GLES20.glGetUniformLocation(sceneProgram, "uCamPos")
        uTex = GLES20.glGetUniformLocation(sceneProgram, "uTex")
        uNormalTex = GLES20.glGetUniformLocation(sceneProgram, "uNormalTex")
        uOrmTex = GLES20.glGetUniformLocation(sceneProgram, "uOrmTex")
        uShadowMap = GLES20.glGetUniformLocation(sceneProgram, "uShadowMap")
        uShadowMatrix = GLES20.glGetUniformLocation(sceneProgram, "uShadowMatrix")
        uUseNormalMap = GLES20.glGetUniformLocation(sceneProgram, "uUseNormalMap")
        uUseOrmMap = GLES20.glGetUniformLocation(sceneProgram, "uUseOrmMap")
        uUseShadowMap = GLES20.glGetUniformLocation(sceneProgram, "uUseShadowMap")
        uTexDetailMode = GLES20.glGetUniformLocation(sceneProgram, "uTexDetailMode")
        uTexAvgLum = GLES20.glGetUniformLocation(sceneProgram, "uTexAvgLum")
        uTexStrength = GLES20.glGetUniformLocation(sceneProgram, "uTexStrength")
        uSpecStrength = GLES20.glGetUniformLocation(sceneProgram, "uSpecStrength")
        uRimStrength = GLES20.glGetUniformLocation(sceneProgram, "uRimStrength")
        uReflectStrength = GLES20.glGetUniformLocation(sceneProgram, "uReflectStrength")
        uEmissiveMode = GLES20.glGetUniformLocation(sceneProgram, "uEmissiveMode")
        uIgnoreFog = GLES20.glGetUniformLocation(sceneProgram, "uIgnoreFog")
        uAlpha = GLES20.glGetUniformLocation(sceneProgram, "uAlpha")
        uAoStrength = GLES20.glGetUniformLocation(sceneProgram, "uAoStrength")
        uFogQuality = GLES20.glGetUniformLocation(sceneProgram, "uFogQuality")
        uBloomBoost = GLES20.glGetUniformLocation(sceneProgram, "uBloomBoost")
        uTime = GLES20.glGetUniformLocation(sceneProgram, "uTime")
        uWindStrength = GLES20.glGetUniformLocation(sceneProgram, "uWindStrength")
        uWaterMode = GLES20.glGetUniformLocation(sceneProgram, "uWaterMode")
        uLightning = GLES20.glGetUniformLocation(sceneProgram, "uLightning")
        uMuzzleLightPos = GLES20.glGetUniformLocation(sceneProgram, "uMuzzleLightPos")
        uMuzzleLightIntensity = GLES20.glGetUniformLocation(sceneProgram, "uMuzzleLightIntensity")

        // Lightweight depth-only shadow pass program
        val shadowVert = """
            uniform mat4 uMvp;
            attribute vec3 aPos;
            void main() { gl_Position = uMvp * vec4(aPos, 1.0); }
        """.trimIndent()
        val shadowFrag = "precision lowp float; void main() {}"
        shadowProgram = linkProgram(shadowVert, shadowFrag)
        sPos = if (shadowProgram != 0) GLES20.glGetAttribLocation(shadowProgram, "aPos") else -1
        sMvp = if (shadowProgram != 0) GLES20.glGetUniformLocation(shadowProgram, "uMvp") else -1

        val blitVert = """
            attribute vec2 aPos;
            attribute vec2 aUv;
            varying vec2 vUv;
            void main() {
                gl_Position = vec4(aPos, 0.0, 1.0);
                vUv = aUv;
            }
        """.trimIndent()
        // Crisp pass-through blit: NO full-screen blur or dark vignette!
        // Optional subtle FXAA-lite edge smooth runs ONLY when Anti-Aliasing is enabled.
        val blitFrag = """
            precision mediump float;
            uniform sampler2D uTex;
            uniform vec2 uTexelSize;
            uniform float uAaEnabled;
            varying vec2 vUv;
            void main() {
                vec3 c = texture2D(uTex, vUv).rgb;
                if (uAaEnabled < 0.5) {
                    gl_FragColor = vec4(c, 1.0);
                    return;
                }
                vec3 nw = texture2D(uTex, vUv + vec2(-uTexelSize.x, -uTexelSize.y)).rgb;
                vec3 ne = texture2D(uTex, vUv + vec2( uTexelSize.x, -uTexelSize.y)).rgb;
                vec3 sw = texture2D(uTex, vUv + vec2(-uTexelSize.x,  uTexelSize.y)).rgb;
                vec3 se = texture2D(uTex, vUv + vec2( uTexelSize.x,  uTexelSize.y)).rgb;
                vec3 luma = vec3(0.299, 0.587, 0.114);
                float lM = dot(c, luma);
                float lNW = dot(nw, luma); float lNE = dot(ne, luma);
                float lSW = dot(sw, luma); float lSE = dot(se, luma);
                float lMin = min(lM, min(min(lNW, lNE), min(lSW, lSE)));
                float lMax = max(lM, max(max(lNW, lNE), max(lSW, lSE)));
                float contrast = lMax - lMin;
                if (contrast < 0.08) {
                    gl_FragColor = vec4(c, 1.0);
                    return;
                }
                vec2 dir = vec2(-((lNW + lNE) - (lSW + lSE)), (lNW + lSW) - (lNE + lSE));
                float dirReduce = max((lNW + lNE + lSW + lSE) * 0.03125, 0.0078125);
                float rcpDirMin = 1.0 / (min(abs(dir.x), abs(dir.y)) + dirReduce);
                dir = clamp(dir * rcpDirMin, vec2(-2.0), vec2(2.0)) * uTexelSize;
                vec3 rgbA = 0.5 * (texture2D(uTex, vUv + dir * -0.1667).rgb + texture2D(uTex, vUv + dir * 0.1667).rgb);
                vec3 outCol = mix(c, rgbA, smoothstep(0.08, 0.28, contrast) * 0.55);
                gl_FragColor = vec4(outCol, 1.0);
            }
        """.trimIndent()
        blitProgram = linkProgram(blitVert, blitFrag)
        bPos = GLES20.glGetAttribLocation(blitProgram, "aPos")
        bUv = GLES20.glGetAttribLocation(blitProgram, "aUv")
        bTex = GLES20.glGetUniformLocation(blitProgram, "uTex")
        bTexelSize = GLES20.glGetUniformLocation(blitProgram, "uTexelSize")
        bAaEnabled = GLES20.glGetUniformLocation(blitProgram, "uAaEnabled")

        GlbModelLoader.clearCache()
        val tier = sim.graphicsTier
        val texSize = sim.effectiveTextureSize()
        textures.ensureBuilt(texSize, tier.useMipmaps, appContext)
        GLES20.glUseProgram(sceneProgram)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.flatNormalTex)
        if (uNormalTex >= 0) GLES20.glUniform1i(uNormalTex, 1)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE2)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.defaultOrmTex)
        if (uOrmTex >= 0) GLES20.glUniform1i(uOrmTex, 2)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE3)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.whiteTex)
        if (uShadowMap >= 0) GLES20.glUniform1i(uShadowMap, 3)
        if (uUseNormalMap >= 0) GLES20.glUniform1f(uUseNormalMap, 0f)
        if (uUseOrmMap >= 0) GLES20.glUniform1f(uUseOrmMap, 0f)
        if (uUseShadowMap >= 0) GLES20.glUniform1f(uUseShadowMap, 0f)
        if (uTexDetailMode >= 0) GLES20.glUniform1f(uTexDetailMode, 0f)
        if (uTexAvgLum >= 0) GLES20.glUniform1f(uTexAvgLum, 0.5f)
        if (uTexStrength >= 0) GLES20.glUniform1f(uTexStrength, 0f)
        if (uAoStrength >= 0) GLES20.glUniform1f(uAoStrength, 1f)
        if (uFogQuality >= 0) GLES20.glUniform1f(uFogQuality, 1f)
        if (uBloomBoost >= 0) GLES20.glUniform1f(uBloomBoost, 0.6f)
        if (uTime >= 0) GLES20.glUniform1f(uTime, 0f)
        if (uWindStrength >= 0) GLES20.glUniform1f(uWindStrength, 0f)
        if (uWaterMode >= 0) GLES20.glUniform1f(uWaterMode, 0f)
        if (uLightning >= 0) GLES20.glUniform1f(uLightning, 0f)
        if (uMuzzleLightIntensity >= 0) GLES20.glUniform1f(uMuzzleLightIntensity, 0f)
        Matrix.setIdentityM(lightVpMatrix, 0)
        if (uShadowMatrix >= 0) GLES20.glUniformMatrix4fv(uShadowMatrix, 1, false, lightVpMatrix, 0)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        if (uTex >= 0) GLES20.glUniform1i(uTex, 0)
        val initErr = GLES20.glGetError()
        if (initErr != GLES20.GL_NO_ERROR) {
            CrashDiagnostics.recordError("GL_INIT_ERROR", IllegalStateException("glGetError=0x${initErr.toString(16)}"))
        }
        activeTierApplied = tier
        activeTexSizeApplied = texSize
        activeDrawDistApplied = sim.effectiveDrawDistance()
        ensureChunkLoaded(sim.activeZone, tier)
        camInitialized = false
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        screenW = width.coerceAtLeast(1)
        screenH = height.coerceAtLeast(1)
        surfaceAspect = screenW.toFloat() / screenH.toFloat()
        Matrix.perspectiveM(projMatrix, 0, currentFov, surfaceAspect, 0.28f, maxOf(sim.effectiveDrawDistance() * 1.15f, 240f))
        val targetScale = sim.effectiveRenderScale()
        activeRenderScaleApplied = targetScale
        recreateFboIfNeeded(targetScale)
    }

    private fun recreateShadowMapIfNeeded(effShadow: Int) {
        val desired = when {
            !hasDepthTextureExt || shadowProgram == 0 || effShadow < 2 -> 0
            effShadow >= 3 -> 1024
            else -> 1024
        }
        if (desired == 0) {
            releaseShadowMap()
            return
        }
        if (shadowFbo != 0 && shadowMapSize == desired) return
        releaseShadowMap()
        val texIds = IntArray(1)
        GLES20.glGenTextures(1, texIds, 0)
        if (texIds[0] == 0) return
        shadowTex = texIds[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, shadowTex)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_NEAREST)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_NEAREST)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexImage2D(
            GLES20.GL_TEXTURE_2D, 0, GLES20.GL_DEPTH_COMPONENT,
            desired, desired, 0, GLES20.GL_DEPTH_COMPONENT, GLES20.GL_UNSIGNED_INT, null
        )
        val fbIds = IntArray(1)
        GLES20.glGenFramebuffers(1, fbIds, 0)
        shadowFbo = fbIds[0]
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, shadowFbo)
        GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_DEPTH_ATTACHMENT, GLES20.GL_TEXTURE_2D, shadowTex, 0)
        val status = GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER)
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        if (status != GLES20.GL_FRAMEBUFFER_COMPLETE) {
            hasDepthTextureExt = false
            releaseShadowMap()
        } else {
            shadowMapSize = desired
        }
    }

    private fun releaseShadowMap() {
        if (shadowFbo != 0) GLES20.glDeleteFramebuffers(1, intArrayOf(shadowFbo), 0)
        if (shadowTex != 0) GLES20.glDeleteTextures(1, intArrayOf(shadowTex), 0)
        shadowFbo = 0; shadowTex = 0; shadowMapSize = 0
    }

    private fun recreateFboIfNeeded(scale: Float) {
        val targetW = (screenW * scale).toInt().coerceAtLeast(320)
        val targetH = (screenH * scale).toInt().coerceAtLeast(180)
        if (scale >= 0.99f) {
            releaseFbo()
            return
        }
        if (fboId != 0 && fboW == targetW && fboH == targetH) return
        releaseFbo()
        fboW = targetW
        fboH = targetH

        val texIds = IntArray(1)
        GLES20.glGenTextures(1, texIds, 0)
        fboTex = texIds[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, fboTex)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, fboW, fboH, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null)

        val rbIds = IntArray(1)
        GLES20.glGenRenderbuffers(1, rbIds, 0)
        fboDepth = rbIds[0]
        GLES20.glBindRenderbuffer(GLES20.GL_RENDERBUFFER, fboDepth)
        val depthFmt = if (hasDepth24Ext) 0x81A6 /* GL_DEPTH_COMPONENT24_OES */ else GLES20.GL_DEPTH_COMPONENT16
        GLES20.glRenderbufferStorage(GLES20.GL_RENDERBUFFER, depthFmt, fboW, fboH)
        if (GLES20.glGetError() != GLES20.GL_NO_ERROR) {
            GLES20.glRenderbufferStorage(GLES20.GL_RENDERBUFFER, GLES20.GL_DEPTH_COMPONENT16, fboW, fboH)
        }

        val fbIds = IntArray(1)
        GLES20.glGenFramebuffers(1, fbIds, 0)
        fboId = fbIds[0]
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fboId)
        GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, fboTex, 0)
        GLES20.glFramebufferRenderbuffer(GLES20.GL_FRAMEBUFFER, GLES20.GL_DEPTH_ATTACHMENT, GLES20.GL_RENDERBUFFER, fboDepth)
        val status = GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER)
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        if (status != GLES20.GL_FRAMEBUFFER_COMPLETE) {
            releaseFbo()
        }
    }

    private fun releaseFbo() {
        if (fboId != 0) GLES20.glDeleteFramebuffers(1, intArrayOf(fboId), 0)
        if (fboTex != 0) GLES20.glDeleteTextures(1, intArrayOf(fboTex), 0)
        if (fboDepth != 0) GLES20.glDeleteRenderbuffers(1, intArrayOf(fboDepth), 0)
        fboId = 0; fboTex = 0; fboDepth = 0; fboW = 0; fboH = 0
    }

    override fun onDrawFrame(gl: GL10?) {
        // Independent FPS Frame Pacer
        val targetFps = sim.targetFps.coerceIn(30, 120)
        val targetFrameNs = 1_000_000_000L / targetFps
        val frameStart = System.nanoTime()
        val elapsedSinceLast = frameStart - paceStartNs
        if (elapsedSinceLast < targetFrameNs) {
            val sleepNs = targetFrameNs - elapsedSinceLast
            if (sleepNs > 1_800_000L) {
                try {
                    Thread.sleep((sleepNs - 1_200_000L) / 1_000_000L)
                } catch (_: InterruptedException) {
                }
            }
            while (System.nanoTime() - paceStartNs < targetFrameNs) {
                // precision spin trim
            }
        }
        paceStartNs = System.nanoTime()

        val dt = ((paceStartNs - lastFrameNs) / 1_000_000_000.0f).coerceIn(0.001f, 0.05f)
        lastFrameNs = paceStartNs
        animTime += dt

        val tier = sim.graphicsTier
        val targetTexSize = sim.effectiveTextureSize()
        val targetDrawDist = sim.effectiveDrawDistance()
        val targetScale = sim.effectiveRenderScale()
        if (activeTierApplied != tier || activeTexSizeApplied != targetTexSize || abs(activeDrawDistApplied - targetDrawDist) > 1f || abs(activeRenderScaleApplied - targetScale) > 0.01f) {
            activeTierApplied = tier
            activeTexSizeApplied = targetTexSize
            activeDrawDistApplied = targetDrawDist
            activeRenderScaleApplied = targetScale
            textures.ensureBuilt(targetTexSize, tier.useMipmaps, appContext)
            loadedChunks.clear()
            loadedWaterMeshes.clear()
            loadedDetailMeshes.clear()
            recreateFboIfNeeded(targetScale)
            Matrix.perspectiveM(projMatrix, 0, currentFov, surfaceAspect, 0.28f, maxOf(targetDrawDist * 1.15f, 240f))
        }

        sim.step(dt)
        val frame = sim.captureRenderSnapshot()

        fpsCount++
        fpsTimer += dt
        if (fpsTimer >= 0.5f) {
            currentFps = (fpsCount / fpsTimer).toInt().coerceIn(1, 144)
            fpsCount = 0
            fpsTimer = 0f
        }
        hudAccum += dt
        val hudInterval = if (tier == GraphicsTier.SMOOTH || sim.performanceMode) 0.10f else 0.055f
        if (hudAccum >= hudInterval) {
            hudAccum = 0f
            onHudTick(sim.snapshot(currentFps))
        }

        try {
            // Bind offscreen scaled FBO when renderScale < 1.0, otherwise draw directly at native resolution
        val useFbo = fboId != 0 && targetScale < 0.99f
        if (useFbo) {
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fboId)
            GLES20.glViewport(0, 0, fboW, fboH)
        } else {
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
            GLES20.glViewport(0, 0, screenW, screenH)
        }

        val zone = sim.activeZone
        val env = sim.activeEnvironment
        // Full dynamic day/night sky cycle + storm lightning & wind simulation
        val dayState = EnvironmentWeatherSystem.evaluateDayNight(sim.dayTimeHours, env)
        val weatherState = EnvironmentWeatherSystem.stepWeather(dt, env.weather)
        val blendRate = (dt * 2.4f).coerceIn(0f, 1f)
        currentFogR = Math3D.lerp(currentFogR, dayState.fogR, blendRate)
        currentFogG = Math3D.lerp(currentFogG, dayState.fogG, blendRate)
        currentFogB = Math3D.lerp(currentFogB, dayState.fogB, blendRate)
        currentSkyHR = Math3D.lerp(currentSkyHR, dayState.skyHorizonR, blendRate)
        currentSkyHG = Math3D.lerp(currentSkyHG, dayState.skyHorizonG, blendRate)
        currentSkyHB = Math3D.lerp(currentSkyHB, dayState.skyHorizonB, blendRate)
        currentSkyZR = Math3D.lerp(currentSkyZR, dayState.skyZenithR, blendRate)
        currentSkyZG = Math3D.lerp(currentSkyZG, dayState.skyZenithG, blendRate)
        currentSkyZB = Math3D.lerp(currentSkyZB, dayState.skyZenithB, blendRate)
        currentLightR = Math3D.lerp(currentLightR, dayState.lightR, blendRate)
        currentLightG = Math3D.lerp(currentLightG, dayState.lightG, blendRate)
        currentLightB = Math3D.lerp(currentLightB, dayState.lightB, blendRate)

        val dmgFlash = sim.damageFlashTimer * 1.3f
        GLES20.glClearColor(
            (currentFogR + dmgFlash).coerceAtMost(0.95f),
            (currentFogG * (1f - dmgFlash * 0.48f)).coerceAtLeast(0f),
            (currentFogB * (1f - dmgFlash * 0.48f)).coerceAtLeast(0f),
            1f
        )
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        GLES20.glUseProgram(sceneProgram)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        if (uTex >= 0) GLES20.glUniform1i(uTex, 0)
        if (uTexDetailMode >= 0) GLES20.glUniform1f(uTexDetailMode, 0f)
        if (uUseNormalMap >= 0) GLES20.glUniform1f(uUseNormalMap, 0f)
        if (uAlpha >= 0) GLES20.glUniform1f(uAlpha, 1f)
        if (uEmissiveMode >= 0) GLES20.glUniform1f(uEmissiveMode, 0f)
        if (uIgnoreFog >= 0) GLES20.glUniform1f(uIgnoreFog, 0f)

        // Spring-damped Over-the-Shoulder Third-Person Shooter Camera synced with 3D aim ray
        val aim = sim.aimBlend.coerceIn(0f, 1f)
        val targetFov = Math3D.lerp(62f, 40f, aim)
        if (abs(targetFov - currentFov) > 0.05f) {
            currentFov = Math3D.lerp(currentFov, targetFov, dt * 12f)
            Matrix.perspectiveM(projMatrix, 0, currentFov, surfaceAspect, 0.28f, maxOf(targetDrawDist * 1.15f, 240f))
        }
        val effectivePitch = (sim.cameraPitch + sim.recoilPitchOffset).coerceIn(-30f, 38f)
        var camDist = Math3D.lerp(Math3D.CAM_DIST_HIP, Math3D.CAM_DIST_ADS, aim)
        val shoulderOffset = Math3D.lerp(Math3D.SHOULDER_OFFSET_HIP, Math3D.SHOULDER_OFFSET_ADS, aim)

        // Pull camera closer if buildings, walls, closed doors, trees, rocks, vehicles or props block view
        val obsList = sim.getActiveObstacles()
        var frac = 1.0f
        val camEyeBaseY = sim.playerY - (if (sim.isCrouching) 0.52f else 0f)
        while (frac > 0.28f) {
            val testEye = Math3D.computeCameraEye(
                sim.playerX, camEyeBaseY, sim.playerZ,
                sim.playerYaw, effectivePitch, aim, camDist * frac, shoulderOffset
            )
            val blocked = obsList.any { it.overlapsCircle(testEye[0], testEye[2], 0.45f) } ||
                EnterableBuildingSystem.blocksCircle(zone, testEye[0], testEye[2], testEye[1] - 1.0f, 0.40f)
            if (!blocked) break
            frac -= 0.12f
        }
        camDist *= frac.coerceAtLeast(0.28f)

        val walkBob = if (sim.isMovingNow && sim.playerY < 0.05f) sin(sim.walkPhase * 2f) * 0.045f else 0f
        val shakeMag = sim.cameraShake * 0.18f
        val shakeX = sin(animTime * 68f) * shakeMag
        val shakeY = cos(animTime * 81f) * shakeMag * 0.65f
        val eyeData = Math3D.computeCameraEye(
            sim.playerX, camEyeBaseY, sim.playerZ,
            sim.playerYaw, effectivePitch, aim, camDist, shoulderOffset
        )
        val goalCamX = eyeData[0] + shakeX
        val goalCamY = eyeData[1] + walkBob + shakeY
        val goalCamZ = eyeData[2]
        val aimDirX = eyeData[3]
        val aimDirY = eyeData[4]
        val aimDirZ = eyeData[5]

        if (!camInitialized) {
            smoothCamX = goalCamX; smoothCamY = goalCamY; smoothCamZ = goalCamZ
            camInitialized = true
        } else {
            val follow = (dt * 18f).coerceIn(0f, 1f)
            smoothCamX = Math3D.lerp(smoothCamX, goalCamX, follow)
            smoothCamY = Math3D.lerp(smoothCamY, goalCamY, follow)
            smoothCamZ = Math3D.lerp(smoothCamZ, goalCamZ, follow)
        }

        // Look straight along the exact 3D aim ray from camera eye so crosshair matches bullets!
        val lookDist = 36f
        Matrix.setLookAtM(
            viewMatrix, 0,
            smoothCamX, smoothCamY, smoothCamZ,
            smoothCamX + aimDirX * lookDist,
            smoothCamY + aimDirY * lookDist,
            smoothCamZ + aimDirZ * lookDist,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        // Smooth roof alpha transition when entering/exiting buildings
        val targetRoofAlpha = if (EnterableBuildingSystem.isInsideBuilding(zone, sim.playerX, sim.playerZ, sim.playerY) != null) 0f else 1f
        roofAlpha = Math3D.lerp(roofAlpha, targetRoofAlpha, (dt * 7.5f).coerceIn(0f, 1f))

        // Optional real directional shadow depth pass (OES_depth_texture)
        val effShadowNow = sim.effectiveShadowQuality()
        recreateShadowMapIfNeeded(effShadowNow)
        if (shadowFbo != 0 && shadowMapSize > 0 && effShadowNow >= 2) {
            val sLen = sqrt(dayState.sunDirX * dayState.sunDirX + dayState.sunDirY * dayState.sunDirY + dayState.sunDirZ * dayState.sunDirZ).coerceAtLeast(0.01f)
            val sx = dayState.sunDirX / sLen
            val sy = dayState.sunDirY.coerceAtLeast(0.35f) / sLen
            val sz = dayState.sunDirZ / sLen
            Matrix.setLookAtM(
                lightViewMatrix, 0,
                sim.playerX + sx * 42f, sim.playerY + sy * 42f, sim.playerZ + sz * 42f,
                sim.playerX, sim.playerY, sim.playerZ,
                0f, 1f, 0f
            )
            val orthoHalf = if (effShadowNow >= 3) 40f else 32f
            Matrix.orthoM(lightProjMatrix, 0, -orthoHalf, orthoHalf, -orthoHalf, orthoHalf, 6f, 96f)
            Matrix.multiplyMM(lightVpMatrix, 0, lightProjMatrix, 0, lightViewMatrix, 0)

            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, shadowFbo)
            GLES20.glViewport(0, 0, shadowMapSize, shadowMapSize)
            GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT)
            GLES20.glUseProgram(shadowProgram)
            GLES20.glColorMask(false, false, false, false)
            GLES20.glCullFace(GLES20.GL_FRONT)
            ensureChunkLoaded(zone, tier)
            loadedChunks[zone]?.let { ch ->
                Matrix.setIdentityM(modelMatrix, 0)
                drawShadowMesh(ch.concrete)
                drawShadowMesh(ch.metal)
                drawShadowMesh(ch.bark)
            }
            val bData = EnterableBuildingSystem.getOrCreate(zone, tier)
            Matrix.setIdentityM(modelMatrix, 0)
            drawShadowMesh(bData.meshes.concrete)
            drawShadowMesh(bData.meshes.brick)
            drawShadowMesh(bData.meshes.metal)
            GLES20.glCullFace(GLES20.GL_BACK)
            GLES20.glColorMask(true, true, true, true)
            if (useFbo) {
                GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fboId)
                GLES20.glViewport(0, 0, fboW, fboH)
            } else {
                GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
                GLES20.glViewport(0, 0, screenW, screenH)
            }
            GLES20.glUseProgram(sceneProgram)
        }

        GLES20.glUniform3f(uFogColor, currentFogR, currentFogG, currentFogB)
        GLES20.glUniform1f(uFogDensity, sim.effectiveFogDensity(env.fogDensity) * weatherState.fogMultiplier)
        if (uAoStrength >= 0) GLES20.glUniform1f(uAoStrength, if (sim.effectiveAoEnabled()) 1.0f else 0.0f)
        if (uFogQuality >= 0) GLES20.glUniform1f(uFogQuality, sim.effectiveFogQuality().toFloat())
        if (uBloomBoost >= 0) GLES20.glUniform1f(uBloomBoost, (sim.effectiveFxQuality() * 0.75f).coerceIn(0.2f, 1.4f))
        if (uTime >= 0) GLES20.glUniform1f(uTime, animTime)
        if (uWindStrength >= 0) GLES20.glUniform1f(uWindStrength, 0f)
        if (uWaterMode >= 0) GLES20.glUniform1f(uWaterMode, 0f)
        if (uLightning >= 0) GLES20.glUniform1f(uLightning, weatherState.lightningFlash)
        if (uMuzzleLightIntensity >= 0) {
            val mIntensity = if (sim.muzzleFlashTimer > 0f) (sim.muzzleFlashTimer / 0.08f).coerceIn(0f, 1f) * 2.4f else 0f
            GLES20.glUniform1f(uMuzzleLightIntensity, mIntensity)
            if (mIntensity > 0.01f && uMuzzleLightPos >= 0) {
                val fx = Math3D.forwardX(sim.playerYaw)
                val fz = Math3D.forwardZ(sim.playerYaw)
                GLES20.glUniform3f(uMuzzleLightPos, sim.playerX + fx * 1.3f, sim.playerY + 1.45f, sim.playerZ + fz * 1.3f)
            }
        }
        if (uShadowMatrix >= 0) GLES20.glUniformMatrix4fv(uShadowMatrix, 1, false, lightVpMatrix, 0)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE3)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, if (shadowFbo != 0 && shadowTex != 0) shadowTex else textures.whiteTex)
        if (uShadowMap >= 0) GLES20.glUniform1i(uShadowMap, 3)
        if (uUseShadowMap >= 0) GLES20.glUniform1f(uUseShadowMap, if (shadowFbo != 0 && shadowTex != 0 && effShadowNow >= 2) 1f else 0f)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glUniform3f(uLightDir, dayState.sunDirX, dayState.sunDirY, dayState.sunDirZ)
        GLES20.glUniform3f(uLightColor, currentLightR, currentLightG, currentLightB)
        GLES20.glUniform3f(uSkyHorizon, currentSkyHR, currentSkyHG, currentSkyHB)
        GLES20.glUniform3f(uSkyZenith, currentSkyZR, currentSkyZG, currentSkyZB)
        GLES20.glUniform3f(uCamPos, smoothCamX, smoothCamY, smoothCamZ)

        // Render atmospheric per-biome sky dome, twinkling stars & full moon (no fog fade, no depth write)
        GLES20.glDepthMask(false)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        bindTexture(textures.whiteTex)
        GLES20.glUniform1f(uIgnoreFog, 1f)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, sim.playerX, -20f, sim.playerZ)
        drawMesh(PrimitiveMeshes.skyDome, 1f, 1f, 1f)
        if (dayState.starVisibility > 0.05f) {
            GLES20.glUniform1f(uIgnoreFog, 2f)
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            val twinkle = 0.80f + 0.20f * sin(animTime * 2.4f)
            GLES20.glUniform1f(uAlpha, dayState.starVisibility * twinkle)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, sim.playerX, 0f, sim.playerZ)
            drawMesh(EnvironmentWeatherSystem.starFieldMesh, 1f, 1f, 1f)
            GLES20.glUniform1f(uAlpha, 1f)
            GLES20.glDisable(GLES20.GL_BLEND)
        }
        if (zone.hasMoon || dayState.moonElevation > 0.05f) {
            GLES20.glUniform1f(uIgnoreFog, 2f)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, sim.playerX + 18f, 52f + dayState.moonElevation.coerceAtLeast(0f) * 40f, sim.playerZ - 165f)
            drawMesh(ZoneBiomeBuilders.moonDisc, if (zone == ZoneId.RESTRICTED_AREA) 1.0f else 0.94f, if (zone == ZoneId.RESTRICTED_AREA) 0.80f else 0.97f, 1.0f)
        }
        if (tier != GraphicsTier.SMOOTH && !sim.performanceMode) {
            drawAtmosphericClouds(env, tier)
        }
        GLES20.glUniform1f(uIgnoreFog, 0f)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glDepthMask(true)

        // Stream active + neighboring chunks scaled by GraphicsTier.chunkRadius & drawDistance
        val maxStreamDist = when {
            tier == GraphicsTier.ULTRA -> 255f
            tier.chunkRadius <= 1 -> 132f
            else -> 196f
        }
        val activeZones = ZoneId.entries.filter {
            Math3D.dist2D(sim.playerX, sim.playerZ, it.centerX, it.centerZ) <= maxStreamDist
        }
        if (tier.chunkRadius <= 1 && loadedChunks.size > activeZones.size + 1) {
            val activeSet = activeZones.toSet()
            loadedChunks.keys.filter { it !in activeSet && it != zone }.forEach { loadedChunks.remove(it) }
        }
        activeZones.forEach { z ->
            ensureChunkLoaded(z, tier)
            loadedChunks[z]?.let { chunk -> drawZoneChunk(chunk, tier, z) }
            drawWorldDetailsAndNature(z, tier, weatherState)
            drawEnterableBuildings(z, tier, dayState.lampIntensity)
            drawZoneWater(z, tier)
            drawZoneAnimatedLandmarks(z)
        }
        // Water splash ripple ring when player moves through shallow water / puddles
        if (sim.inWaterNow && sim.isMovingNow) {
            GLES20.glUniform1f(uEmissiveMode, 1f)
            bindTexture(textures.whiteTex)
            val splashScale = 0.65f + ((animTime * 2.8f) % 1.0f) * 1.15f
            drawBeaconRing(sim.playerX, sim.playerGroundY + 0.06f, sim.playerZ, splashScale, 0.78f, 0.92f, 1.0f)
            GLES20.glUniform1f(uEmissiveMode, 0f)
        }
        // Per-stage deterministic 3D sector props & accent beacons (driven by env.propSeed & env.accentColor)
        drawStageSectorProps(env, tier)

        // Ambient circling patrol helicopter overhead in high-tension city/military/industrial/restricted zones
        if (zone == ZoneId.ABANDONED_CITY || zone == ZoneId.MILITARY_BASE || zone == ZoneId.INDUSTRIAL_ZONE || zone == ZoneId.RESTRICTED_AREA) {
            val angle = animTime * 0.22f
            val radius = 44f
            val hx = zone.centerX + cos(angle.toDouble()).toFloat() * radius
            val hz = zone.centerZ + sin(angle.toDouble()).toFloat() * radius
            val hy = 31f + sin(animTime * 0.9f) * 1.4f
            val heliYaw = Math.toDegrees((-angle).toDouble()).toFloat()
            bindTexture(textures.metalTex)
            GLES20.glUniform1f(uSpecStrength, 0.7f)
            GLES20.glUniform1f(uRimStrength, 0.35f)
            GLES20.glUniform1f(uReflectStrength, 0.25f)
            drawMeshAt(PrimitiveMeshes.heliBody, hx, hy, hz, heliYaw, 6f, -8f, 1.35f, 1f, 1f, 1f)
            drawMeshAt(PrimitiveMeshes.heliRotor, hx, hy + 2.15f, hz, animTime * 960f, 0f, 0f, 1.35f, 1f, 1f, 1f)
            // Navigation beacon lights
            GLES20.glUniform1f(uEmissiveMode, 1f)
            bindTexture(textures.whiteTex)
            val blink = if (((animTime * 2.5f).toInt() % 2) == 0) 1f else 0.25f
            drawBox(hx, hy - 1.3f, hz, 0.45f, 0.45f, 0.45f, heliYaw, 1.0f, 0.18f * blink, 0.14f * blink)
            drawBox(hx, hy - 1.75f, hz + 0.35f, 0.65f, 0.40f, 0.65f, heliYaw, 1.0f, 0.94f, 0.68f)
            GLES20.glUniform1f(uEmissiveMode, 0f)
        }

        val effSpec = sim.effectiveSpecularAndRim()
        val effRefl = sim.effectiveReflections()
        val effShadow = sim.effectiveShadowQuality()
        val specOn = if (effSpec) 0.48f else 0f
        val rimOn = if (effSpec) 0.34f else 0f
        val reflOn = if (effRefl) 0.24f else 0f

        // Shadows pass (blended soft contact or directional projected shadows)
        if (effShadow >= 1) {
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glDepthMask(false)
            bindTexture(textures.shadowTex)
            GLES20.glUniform1f(uEmissiveMode, 1f)
            GLES20.glUniform1f(uAlpha, if (effShadow >= 2) 0.88f else 0.56f)
            drawGroundShadow(sim.playerX, sim.playerZ, 1.35f, effShadow)
            frame.zombies.forEach { z -> drawGroundShadow(z.x, z.z, 1.35f * z.scale, effShadow) }
            frame.remotePlayers.forEach { rp ->
                if (rp.alive && rp.hp > 0) drawGroundShadow(rp.x.toFloat(), rp.z.toFloat(), 1.35f, effShadow)
            }
            GLES20.glDepthMask(true)
            GLES20.glDisable(GLES20.GL_BLEND)
            GLES20.glUniform1f(uEmissiveMode, 0f)
            GLES20.glUniform1f(uAlpha, 1f)
        }

        // Draw sculpted local survivor + articulated aim pitch + recoil + reload animation + detailed 3D weapon
        val reloadFrac = if (sim.reloading && sim.reloadDuration > 0f) (1f - sim.reloadTimer / sim.reloadDuration).coerceIn(0f, 1f) else 0f
        bindTexture(textures.fabricTex)
        GLES20.glUniform1f(uSpecStrength, specOn * 0.65f)
        GLES20.glUniform1f(uRimStrength, rimOn * 1.15f)
        GLES20.glUniform1f(uReflectStrength, reflOn * 0.25f)
        val dmgTint = if (sim.damageFlashTimer > 0f) floatArrayOf(1.25f, 0.72f, 0.72f) else null
        drawSculptedSurvivor(
            x = sim.playerX, y = sim.playerY, z = sim.playerZ, yaw = sim.characterBodyYaw,
            gender = sim.playerGender, weapon = sim.equippedWeapon,
            walkPhase = sim.walkPhase, recoil = sim.recoilKick,
            muzzleFlash = sim.muzzleFlashTimer > 0f,
            highLod = tier != GraphicsTier.SMOOTH && !sim.performanceMode,
            teamTint = dmgTint,
            aimPitchDeg = effectivePitch,
            reloadProgress = reloadFrac,
            preset = sim.playerCharacter,
            crouching = sim.isCrouching,
            backpackTier = sim.equippedBackpackTier
        )

        // Draw remote online Co-op / PvP players
        val lodDistScale = sim.effectiveLodScale()
        val remoteHighLodDist = 38f * lodDistScale
        val zombieHighLodDist = 32f * lodDistScale
        frame.remotePlayers.forEach { rp ->
            val rpx = rp.x.toFloat(); val rpz = rp.z.toFloat()
            val prev = remoteLastPos[rp.userId]
            val moved = if (prev != null) Math3D.dist2D(prev.first, prev.second, rpx, rpz) else 0f
            remoteLastPos[rp.userId] = rpx to rpz
            val phase = ((remoteWalkPhases[rp.userId] ?: 0f) + moved * 3.8f).let {
                if (moved < 0.01f) Math3D.lerp(it, 0f, dt * 4f) else it
            }
            remoteWalkPhases[rp.userId] = phase
            val g = enumValues<SurvivorGender>().firstOrNull { it.name == rp.gender } ?: SurvivorGender.BOY
            val remotePreset = CharacterPreset.fromName(rp.selectedCharacter, g)
            val w = enumValues<WeaponId>().firstOrNull { it.name == rp.equippedWeapon } ?: WeaponId.RED9
            val isEnemy = sim.isPvpMode && (!com.example.game.model.isTeamPvpFormat(sim.pvpFormat) || rp.team != sim.localTeam)
            val tint = if (isEnemy) floatArrayOf(0.96f, 0.28f, 0.25f) else floatArrayOf(0.14f, 0.84f, 0.96f)
            if (rp.alive && rp.hp > 0) {
                val dist = Math3D.dist2D(sim.playerX, sim.playerZ, rpx, rpz)
                drawSculptedSurvivor(
                    x = rpx, y = rp.y.toFloat(), z = rpz, yaw = rp.yaw.toFloat(),
                    gender = g, weapon = w, walkPhase = phase, recoil = 0f,
                    muzzleFlash = false, highLod = dist < remoteHighLodDist && tier != GraphicsTier.SMOOTH,
                    teamTint = tint, preset = remotePreset
                )
                val barY = rp.y.toFloat() + 2.55f
                val hpFrac = (rp.hp.toFloat() / rp.maxHp.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                GLES20.glUniform1f(uEmissiveMode, 1f)
                bindTexture(textures.whiteTex)
                drawBox(rpx, barY, rpz, 1.04f, 0.13f, 0.10f, sim.playerYaw, 0.08f, 0.10f, 0.12f)
                drawBox(rpx, barY, rpz, 0.96f * hpFrac, 0.09f, 0.13f, sim.playerYaw, if (isEnemy) 0.96f else 0.16f, if (isEnemy) 0.25f else 0.90f, if (isEnemy) 0.22f else 0.56f)
                drawBox(rpx, barY + 0.25f, rpz, 0.20f, 0.20f, 0.20f, animTime * 90f, tint[0], tint[1], tint[2])
                GLES20.glUniform1f(uEmissiveMode, 0f)
            }
        }

        // Draw Zombies & Bosses with real LOD switching + AI animations
        bindTexture(textures.fabricTex)
        GLES20.glUniform1f(uSpecStrength, specOn * 0.45f)
        GLES20.glUniform1f(uRimStrength, rimOn * 1.1f)
        GLES20.glUniform1f(uReflectStrength, 0f)
        val aimLenXZ = sqrt(aimDirX * aimDirX + aimDirZ * aimDirZ).coerceAtLeast(0.001f)
        val fwdX = aimDirX / aimLenXZ
        val fwdZ = aimDirZ / aimLenXZ
        frame.zombies.forEach { z ->
            val dx = z.x - smoothCamX
            val dz = z.z - smoothCamZ
            val d = Math3D.dist2D(sim.playerX, sim.playerZ, z.x, z.z)
            if (d <= targetDrawDist) {
                // Frustum view-cone cull for distant zombies behind camera (always keep < 8.5m visible for melee safety)
                val inFront = d < 8.5f || (dx * fwdX + dz * fwdZ) >= -0.28f * sqrt(dx * dx + dz * dz).coerceAtLeast(0.001f)
                if (inFront) {
                    val useHigh = tier != GraphicsTier.SMOOTH && (z.type == ZombieType.BOSS || d < zombieHighLodDist)
                    drawSculptedZombie(z, useHigh)
                }
            }
        }

        // Draw fallen zombies collapsing backward onto ground
        frame.fallenZombies.forEach { fz ->
            val progress = (1f - (fz.life / fz.maxLife)).coerceIn(0f, 1f)
            val fallAngle = -progress * 88f
            val sinkY = if (progress > 0.72f) -(progress - 0.72f) * 1.2f else 0f
            drawFallenZombie(fz, fallAngle, sinkY)
        }

        // Emissive 3D sloped tracers, loot, projectiles, explosions & weather particles
        bindTexture(textures.whiteTex)
        GLES20.glUniform1f(uEmissiveMode, 1f)
        frame.tracers.forEach { tr ->
            val dx = tr.x1 - tr.x0
            val dy = tr.y1 - tr.y0
            val dz = tr.z1 - tr.z0
            val hLen = sqrt(dx * dx + dz * dz)
            val totalLen = sqrt(hLen * hLen + dy * dy)
            if (totalLen > 0.2f) {
                val yaw = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
                val pitch = -Math.toDegrees(atan2(dy.toDouble(), hLen.toDouble())).toFloat()
                val fade = (tr.life / tr.maxLife).coerceIn(0.2f, 1f)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, (tr.x0 + tr.x1) * 0.5f, (tr.y0 + tr.y1) * 0.5f, (tr.z0 + tr.z1) * 0.5f)
                Matrix.rotateM(modelMatrix, 0, yaw, 0f, 1f, 0f)
                Matrix.rotateM(modelMatrix, 0, pitch, 1f, 0f, 0f)
                Matrix.scaleM(modelMatrix, 0, 0.055f * fade, 0.055f * fade, totalLen)
                drawMesh(PrimitiveMeshes.unitBox, tr.colorR, tr.colorG, tr.colorB)
            }
        }

        GLES20.glUniform1f(uEmissiveMode, 0f)
        bindTexture(textures.metalTex)
        GLES20.glUniform1f(uSpecStrength, specOn)
        GLES20.glUniform1f(uReflectStrength, reflOn * 0.5f)
        frame.lootItems.forEach { l -> drawLoot3D(l) }

        frame.projectiles.forEach { pr ->
            val pYaw = Math.toDegrees(atan2(pr.vx.toDouble(), pr.vz.toDouble())).toFloat()
            if (pr.isEnemyAcid) {
                GLES20.glUniform1f(uEmissiveMode, 1f)
                bindTexture(textures.whiteTex)
                val pulse = 0.34f + 0.08f * sin(animTime * 22f)
                drawBox(pr.x, pr.y, pr.z, pulse, pulse, pulse * 1.4f, pYaw, 0.34f, 0.98f, 0.22f)
                drawBox(pr.x, pr.y, pr.z, pulse * 0.6f, pulse * 0.6f, pulse * 0.6f, animTime * 180f, 0.86f, 1.0f, 0.42f)
                GLES20.glUniform1f(uEmissiveMode, 0f)
                bindTexture(textures.metalTex)
            } else if (pr.isGrenade) {
                val spin = animTime * 220f
                drawBox(pr.x, pr.y, pr.z, 0.28f, 0.34f, 0.28f, spin, 0.16f, 0.58f, 0.30f)
                drawBox(pr.x, pr.y + 0.21f, pr.z, 0.12f, 0.10f, 0.12f, spin, 0.85f, 0.85f, 0.82f)
            } else {
                drawBox(pr.x, pr.y, pr.z, 0.22f, 0.22f, 0.72f, pYaw, 0.28f, 0.34f, 0.24f)
                val pfx = Math3D.forwardX(pYaw); val pfz = Math3D.forwardZ(pYaw)
                drawBox(pr.x + pfx * 0.44f, pr.y, pr.z + pfz * 0.44f, 0.24f, 0.24f, 0.26f, pYaw, 0.86f, 0.24f, 0.18f)
                GLES20.glUniform1f(uEmissiveMode, 1f)
                drawBox(pr.x - pfx * 0.50f, pr.y, pr.z - pfz * 0.50f, 0.32f, 0.32f, 0.42f, pYaw, 1.0f, 0.76f, 0.16f)
                GLES20.glUniform1f(uEmissiveMode, 0f)
            }
        }

        GLES20.glUniform1f(uEmissiveMode, 1f)
        bindTexture(textures.whiteTex)
        frame.effects.forEach { ef ->
            val progress = 1f - (ef.life / ef.maxLife).coerceIn(0f, 1f)
            val s = Math3D.lerp(0.35f, ef.maxScale, progress)
            drawBeaconRing(ef.x, ef.y, ef.z, s, ef.colorR, ef.colorG, ef.colorB)
            drawBox(ef.x, ef.y + 0.3f, ef.z, s * 0.35f, s * 0.35f, s * 0.35f, progress * 180f, ef.colorR, ef.colorG, ef.colorB)
        }

        // Per-stage Weather Particles (400-environment spec: Rain / Ash / Spores / Dust / Snow / Sandstorm / Fog)
        drawWeatherParticles(env, tier)

        // Real 3D World Navigation Tutorial arrows, beacon ring & pulsing ground chevron path (ONLY while tutorial active)
        frame.tutorialNavTarget?.let { target ->
            drawTutorial3DNavigation(target)
        }

        // Blit offscreen FBO to native fullscreen framebuffer when renderScale < 1.0
        if (useFbo) {
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
            GLES20.glViewport(0, 0, screenW, screenH)
            GLES20.glDisable(GLES20.GL_DEPTH_TEST)
            GLES20.glUseProgram(blitProgram)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, fboTex)
            GLES20.glUniform1i(bTex, 0)
            if (bTexelSize >= 0) GLES20.glUniform2f(bTexelSize, 1f / fboW.coerceAtLeast(1), 1f / fboH.coerceAtLeast(1))
            if (bAaEnabled >= 0) GLES20.glUniform1f(bAaEnabled, if (sim.effectiveAntiAliasing()) 1f else 0f)
            blitQuad.position(0)
            GLES20.glEnableVertexAttribArray(bPos)
            GLES20.glVertexAttribPointer(bPos, 2, GLES20.GL_FLOAT, false, 16, blitQuad)
            blitQuad.position(2)
            GLES20.glEnableVertexAttribArray(bUv)
            GLES20.glVertexAttribPointer(bUv, 2, GLES20.GL_FLOAT, false, 16, blitQuad)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
            GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        }
        } catch (t: Throwable) {
            com.example.data.CrashDiagnostics.recordError("GL_DRAW_FRAME", t, "stage=${sim.stageNumber}")
            runCatching { GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0) }
        }
    }

    private fun drawZoneChunk(chunk: ZoneChunkMeshes, tier: GraphicsTier, zone: ZoneId) {
        val spec = if (sim.effectiveSpecularAndRim()) 0.35f else 0f
        val refl = if (sim.effectiveReflections()) 0.25f else 0f
        val useNorm = tier != GraphicsTier.SMOOTH && !sim.performanceMode
        Matrix.setIdentityM(modelMatrix, 0)

        GLES20.glUniform1f(uEmissiveMode, 0f)
        GLES20.glUniform1f(uRimStrength, 0f)

        bindPbrPair(textures.groundPairForZone(zone), useNorm)
        GLES20.glUniform1f(uSpecStrength, 0.06f * spec)
        GLES20.glUniform1f(uReflectStrength, 0f)
        drawMesh(chunk.ground, 1f, 1f, 1f)

        bindPbrPair(textures.roadPairForZone(zone), useNorm)
        GLES20.glUniform1f(uSpecStrength, 0.65f * spec)
        GLES20.glUniform1f(uReflectStrength, refl * 0.68f) // wet asphalt sheen on Ultra!
        drawMesh(chunk.road, 1f, 1f, 1f)

        bindPbrPair(textures.concretePairForZone(zone), useNorm)
        GLES20.glUniform1f(uSpecStrength, 0.14f * spec)
        GLES20.glUniform1f(uReflectStrength, 0f)
        drawMesh(chunk.concrete, 1f, 1f, 1f)

        bindPbrPair(textures.pair("metal_rusted"), useNorm)
        GLES20.glUniform1f(uSpecStrength, 1.1f * spec)
        GLES20.glUniform1f(uReflectStrength, refl * 1.1f) // crisp sky reflections on cars, silos & lab domes!
        drawMesh(chunk.metal, 1f, 1f, 1f)

        if (chunk.bark.vertexCount > 0) {
            bindPbrPair(textures.pair("bark"), useNorm)
            GLES20.glUniform1f(uSpecStrength, 0f)
            GLES20.glUniform1f(uReflectStrength, 0f)
            drawMesh(chunk.bark, 1f, 1f, 1f)
        }
        if (chunk.foliage.vertexCount > 0) {
            bindPbrPair(textures.pair("foliage"), useNorm)
            GLES20.glUniform1f(uSpecStrength, 0.15f * spec)
            GLES20.glUniform1f(uReflectStrength, 0f)
            drawMesh(chunk.foliage, 1f, 1f, 1f)
        }
        if (chunk.emissive.vertexCount > 0) {
            bindTexture(textures.whiteTex)
            GLES20.glUniform1f(uEmissiveMode, 1f)
            drawMesh(chunk.emissive, 1f, 1f, 1f)
            GLES20.glUniform1f(uEmissiveMode, 0f)
        }
    }

    private fun drawTutorial3DNavigation(target: com.example.game.tutorial.TutorialWorldTarget) {
        val isZombie = target.kind == com.example.game.tutorial.TutorialTargetKind.ZOMBIE
        val cr = if (isZombie) 1.0f else 0.16f
        val cg = if (isZombie) 0.26f else 0.94f
        val cb = if (isZombie) 0.24f else 0.78f

        GLES20.glUniform1f(uEmissiveMode, 1f)
        bindTexture(textures.whiteTex)

        // 1) Pulsing ground halo rings around the real target
        val pulse = 1.15f + 0.25f * sin(animTime * 4.5f)
        drawBeaconRing(target.x, 0.08f, target.z, pulse, cr, cg, cb)
        drawBeaconRing(target.x, 0.14f, target.z, pulse * 0.65f, 1.0f, 0.85f, 0.25f)

        // 2) Rising glowing vertical guide beam & floating bobbing 3D arrow above real target
        val arrowY = (if (isZombie) 3.4f else 2.2f) + 0.32f * sin(animTime * 5.2f)
        drawBox(target.x, arrowY + 0.42f, target.z, 0.18f, 0.56f, 0.18f, animTime * 90f, cr, cg, cb)
        drawBox(target.x, arrowY - 0.02f, target.z, 0.52f, 0.20f, 0.52f, animTime * 90f, 1.0f, 0.86f, 0.22f)
        drawBox(target.x, arrowY - 0.26f, target.z, 0.28f, 0.22f, 0.28f, animTime * 90f, cr, cg, cb)

        // 3) Animated flowing ground chevron path from player toward the live target
        val dx = target.x - sim.playerX
        val dz = target.z - sim.playerZ
        val dist = sqrt(dx * dx + dz * dz)
        if (dist > 2.2f) {
            val yaw = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
            val dirX = dx / dist
            val dirZ = dz / dist
            val rightX = dirZ
            val rightZ = -dirX
            val count = minOf(8, (dist / 2.4f).toInt().coerceAtLeast(1))
            val flow = (animTime * 2.1f) % 1.0f
            for (i in 0 until count) {
                val t = ((i + flow) / count.toFloat()).coerceIn(0.08f, 0.94f)
                val px = sim.playerX + dx * t
                val pz = sim.playerZ + dz * t
                drawBox(px - rightX * 0.24f, 0.07f, pz - rightZ * 0.24f, 0.12f, 0.05f, 0.56f, yaw + 35f, cr, cg, cb)
                drawBox(px + rightX * 0.24f, 0.07f, pz + rightZ * 0.24f, 0.12f, 0.05f, 0.56f, yaw - 35f, cr, cg, cb)
            }
        }
        GLES20.glUniform1f(uEmissiveMode, 0f)
    }

    private fun drawGroundShadow(x: Float, z: Float, scale: Float, shadowQuality: Int) {
        val env = sim.activeEnvironment
        val dirLen = sqrt(env.sunDirX * env.sunDirX + env.sunDirZ * env.sunDirZ).coerceAtLeast(0.01f)
        val sunOppX = -env.sunDirX / dirLen
        val sunOppZ = -env.sunDirZ / dirLen
        val sunStretch = if (shadowQuality >= 2) (1.28f + (1f - env.sunDirY.coerceIn(0.25f, 0.95f)) * 0.55f) else 1.0f

        Matrix.setIdentityM(modelMatrix, 0)
        val offX = if (shadowQuality >= 2) sunOppX * 0.28f * scale else 0f
        val offZ = if (shadowQuality >= 2) sunOppZ * 0.28f * scale else 0f
        Matrix.translateM(modelMatrix, 0, x + offX, 0.01f, z + offZ)
        Matrix.scaleM(modelMatrix, 0, scale * sunStretch, 1f, scale * 1.06f)
        drawMesh(PrimitiveMeshes.shadowQuad, 1f, 1f, 1f)

        // Secondary soft penumbra shadow layer directly anchored under feet/chassis on High/Ultra
        if (shadowQuality >= 2) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, x, 0.015f, z)
            Matrix.scaleM(modelMatrix, 0, scale * 0.78f, 1f, scale * 0.78f)
            drawMesh(PrimitiveMeshes.shadowQuad, 0.9f, 0.9f, 0.9f)
        }
    }

    private fun drawSculptedSurvivor(
        x: Float, y: Float, z: Float, yaw: Float,
        gender: SurvivorGender, weapon: WeaponId,
        walkPhase: Float, recoil: Float, muzzleFlash: Boolean,
        highLod: Boolean, teamTint: FloatArray?,
        aimPitchDeg: Float = 0f,
        reloadProgress: Float = 0f,
        preset: CharacterPreset? = null,
        crouching: Boolean = false,
        backpackTier: BackpackTier = BackpackTier.STARTER
    ) {
        val resolvedPreset = preset ?: if (gender == SurvivorGender.GIRL) CharacterPreset.SALMA_SURVIVOR else CharacterPreset.FARES_TACTICAL
        val spec = CharacterRigAndWeaponAttachment.detailSpecFor(resolvedPreset)
        val set = CharacterMeshLibrary.character(resolvedPreset, highLod)
        val isLocalPlayer = teamTint == null
        val isSprinting = isLocalPlayer && sim.isSprintingFast() && !crouching
        val isAiming = isLocalPlayer && sim.inputAiming
        val isAirborne = y > 0.14f
        val legSwingDeg = when {
            isAirborne -> 22f
            else -> sin(walkPhase.toDouble()).toFloat() * (if (crouching) 16f else if (isSprinting) 44f else 28f)
        }
        val bobY = when {
            y < 0.05f && sim.isMovingNow -> abs(sin(walkPhase.toDouble())).toFloat() * (if (crouching) 0.03f else if (isSprinting) 0.08f else 0.055f)
            y < 0.05f -> sin(animTime * 2.2f) * 0.016f // subtle idle breathing bob
            else -> 0f
        }
        val crouchDrop = if (crouching) -0.28f else 0f
        val tr = teamTint?.get(0) ?: 1f
        val tg = teamTint?.get(1) ?: 1f
        val tb = teamTint?.get(2) ?: 1f

        val rx = Math3D.rightX(yaw)
        val rz = Math3D.rightZ(yaw)
        val hx = set.hipOffsetX; val hy = set.hipOffsetY
        val sx = set.shoulderOffsetX; val sy = set.shoulderOffsetY

        val sprintLean = if (isSprinting) 9.5f else 0f
        val torsoLean = (-aimPitchDeg * 0.18f).coerceIn(-7f, 7f) + (if (crouching) 14f else sprintLean) - recoil * 2.2f
        val strideRoll = if (sim.isMovingNow && !isAirborne) sin(walkPhase.toDouble()).toFloat() * (if (isSprinting) 3.4f else 1.8f) else 0f

        // Try real bundled multi-part GLB character mesh first; fall back seamlessly to procedural mesh
        val glbAsset = appContext?.let {
            GlbModelLoader.loadMultiFromAssets(it, BundledGlbCatalog.modelPathForCharacter(resolvedPreset))
        }
        val armRightPart = glbAsset?.parts?.firstOrNull { it.name.equals("Arm_R", true) }
        val headPart = glbAsset?.parts?.firstOrNull { it.name.contains("Head", true) }
        val shoulderPivotX = armRightPart?.centerX ?: sx
        val shoulderPivotY = armRightPart?.let { it.maxY - 0.06f } ?: sy
        val shoulderPivotZ = armRightPart?.centerZ ?: 0f
        val localArmLength = armRightPart?.let { ((it.maxY - 0.06f) - (it.minY + 0.06f)).coerceIn(0.35f, 0.78f) } ?: 0.56f
        val localHandForwardBias = if (armRightPart != null) 0.055f else 0.04f

        // Compute true hierarchical hand-bone socket & weapon pose so arms genuinely hold the weapon
        val pose = CharacterRigAndWeaponAttachment.computeAttachedWeaponPose(
            rootX = x,
            rootY = y + bobY + crouchDrop,
            rootZ = z,
            bodyYawDeg = yaw,
            bodyRollDeg = strideRoll * 0.5f,
            aimPitchDeg = aimPitchDeg,
            shoulderPivotX = shoulderPivotX,
            shoulderPivotY = shoulderPivotY,
            shoulderPivotZ = shoulderPivotZ,
            localArmLength = localArmLength,
            localHandForwardBias = localHandForwardBias,
            weapon = weapon,
            isAiming = isAiming,
            isSprinting = isSprinting,
            isCrouching = crouching,
            recoil = recoil,
            reloadProgress = reloadProgress,
            walkPhase = walkPhase
        )

        val useNorm = sim.graphicsTier != GraphicsTier.SMOOTH && !sim.performanceMode
        val headTopY = headPart?.maxY ?: (set.headOffsetY + 0.24f)
        val headCenterY = headPart?.centerY ?: (set.headOffsetY + 0.12f)
        val torsoCenterY = if (glbAsset != null) 1.10f else 1.02f

        if (glbAsset != null && glbAsset.parts.isNotEmpty()) {
            val fabricPair = textures.pair("tactical_fabric")
            val ptr = (tr * (0.86f + spec.gearR * 0.28f)).coerceIn(0.68f, 1.18f)
            val ptg = (tg * (0.86f + spec.gearG * 0.28f)).coerceIn(0.68f, 1.18f)
            val ptb = (tb * (0.86f + spec.gearB * 0.28f)).coerceIn(0.68f, 1.18f)
            for (part in glbAsset.parts) {
                val pName = part.name
                val pitch = when {
                    pName.equals("Arm_R", true) -> pose.armRightPitchDeg
                    pName.equals("Arm_L", true) -> pose.armLeftPitchDeg
                    pName.equals("Leg_L", true) -> legSwingDeg + (if (crouching) -26f else if (isAirborne) -18f else 0f)
                    pName.equals("Leg_R", true) -> -legSwingDeg + (if (crouching) -26f else if (isAirborne) -18f else 0f)
                    else -> torsoLean * 0.65f
                }
                val extraYaw = if (pName.equals("Arm_L", true)) pose.armLeftYawInwardDeg else 0f
                val pivotY = when {
                    pName.startsWith("Arm", true) -> part.maxY - 0.06f
                    pName.startsWith("Leg", true) -> part.maxY - 0.04f
                    else -> part.minY
                }
                val isSkinOrHead = pName.contains("head", true) || pName.contains("face", true)
                val isHair = pName.contains("hair", true)
                val isHelmetOrPack = pName.contains("helmet", true) || pName.contains("backpack", true) || pName.contains("visor", true)
                val r = when {
                    part.isEmissive -> spec.accentR.coerceAtLeast(0.55f)
                    isSkinOrHead -> spec.skinR
                    isHair -> spec.hairR
                    isHelmetOrPack -> (spec.gearR * 0.85f + spec.accentR * 0.15f).coerceIn(0.28f, 1.0f)
                    else -> ptr
                }
                val g = when {
                    part.isEmissive -> spec.accentG.coerceAtLeast(0.55f)
                    isSkinOrHead -> spec.skinG
                    isHair -> spec.hairG
                    isHelmetOrPack -> (spec.gearG * 0.85f + spec.accentG * 0.15f).coerceIn(0.28f, 1.0f)
                    else -> ptg
                }
                val b = when {
                    part.isEmissive -> spec.accentB.coerceAtLeast(0.55f)
                    isSkinOrHead -> spec.skinB
                    isHair -> spec.hairB
                    isHelmetOrPack -> (spec.gearB * 0.85f + spec.accentB * 0.15f).coerceIn(0.28f, 1.0f)
                    else -> ptb
                }
                if (part.isEmissive) {
                    GLES20.glUniform1f(uEmissiveMode, 1f)
                    bindTexture(textures.whiteTex)
                } else {
                    bindPbrPair(
                        fabricPair,
                        useNormal = useNorm && !isSkinOrHead && !isHair,
                        detailStrength = if (isSkinOrHead) PbrShadingMath.DETAIL_STRENGTH_SKIN else PbrShadingMath.DETAIL_STRENGTH_CHARACTER
                    )
                }
                drawGlbPartAroundPivot(
                    part, x, y + bobY + crouchDrop, z, yaw, pitch, strideRoll * 0.5f, 1f,
                    part.centerX, pivotY, part.centerZ, r, g, b, extraYawDeg = extraYaw
                )
                if (part.isEmissive) {
                    GLES20.glUniform1f(uEmissiveMode, 0f)
                }
            }
        } else {
            bindPbrPair(textures.pair("tactical_fabric"), useNorm, PbrShadingMath.DETAIL_STRENGTH_CHARACTER)
            drawMeshAt(set.torso, x, y + bobY + crouchDrop, z, yaw, torsoLean, strideRoll, 1f, tr, tg, tb)
            bindPbrPair(textures.pair("tactical_fabric"), false, PbrShadingMath.DETAIL_STRENGTH_SKIN)
            drawMeshAt(set.head, x, y + bobY + crouchDrop + set.headOffsetY, z, yaw, torsoLean * 0.85f, strideRoll * 0.45f, 1f, 1f, 1f, 1f)
            bindPbrPair(textures.pair("tactical_fabric"), useNorm, PbrShadingMath.DETAIL_STRENGTH_CHARACTER)

            val legBasePitch = when {
                crouching -> -26f
                isAirborne -> -18f
                else -> 0f
            }
            drawPartAt(set.legLeft, x - rx * hx, y + hy + bobY + crouchDrop, z - rz * hx, yaw, legSwingDeg + legBasePitch, 1f, 1f, 1f, 1f)
            drawPartAt(set.legRight, x + rx * hx, y + hy + bobY + crouchDrop, z + rz * hx, yaw, -legSwingDeg + legBasePitch, 1f, 1f, 1f, 1f)

            drawPartAt(set.armRight, x + rx * sx, y + sy + bobY + crouchDrop, z + rz * sx, yaw, pose.armRightPitchDeg, 1f, 1f, 1f, 1f)
            drawPartAt(set.armLeft, x - rx * (sx - 0.02f), y + (sy - 0.02f) + bobY + crouchDrop, z - rz * (sx - 0.02f), yaw, pose.armLeftPitchDeg, 1f, 1f, 1f, 1f, extraYawDeg = pose.armLeftYawInwardDeg)
            bindPbrPair(textures.pair("metal_rusted"), useNorm, PbrShadingMath.DETAIL_STRENGTH_WEAPON)
            set.torsoMetal?.let { drawMeshAt(it, x, y + bobY + crouchDrop, z, yaw, torsoLean, strideRoll, 1f, 1f, 1f, 1f) }
        }

        // Distinct 3D silhouette accessories (unique headgear, back props, pauldrons, visor/eyes, scarf, knee pads, boots)
        drawCharacterUniqueDetails(
            spec = spec,
            x = x,
            y = y + bobY + crouchDrop,
            z = z,
            yaw = yaw,
            headCenterY = headCenterY,
            headTopY = headTopY,
            torsoCenterY = torsoCenterY,
            legSwingDeg = legSwingDeg,
            useNorm = useNorm,
            backpackTier = backpackTier
        )

        // Metallic weapon pass locked directly to the right-hand palm socket!
        bindPbrPair(textures.pair("metal_rusted"), useNorm, PbrShadingMath.DETAIL_STRENGTH_WEAPON)
        drawWeapon3D(
            wx = pose.weaponWorldX,
            wy = pose.weaponWorldY,
            wz = pose.weaponWorldZ,
            yaw = pose.weaponYawDeg,
            pitchDeg = pose.weaponPitchDeg,
            weapon = weapon,
            scaleMultiplier = pose.weaponScale
        )

        if (muzzleFlash) {
            GLES20.glUniform1f(uEmissiveMode, 1f)
            bindTexture(textures.whiteTex)
            val mx = pose.muzzleWorldX
            val my = pose.muzzleWorldY
            val mz = pose.muzzleWorldZ
            drawBox(mx, my, mz, 0.34f, 0.34f, 0.34f, yaw + 45f, 1.0f, 0.90f, 0.36f)
            drawBox(mx, my, mz, 0.16f, 0.48f, 0.16f, yaw, 1.0f, 0.65f, 0.18f)
            GLES20.glUniform1f(uEmissiveMode, 0f)
        }
        bindPbrPair(textures.pair("tactical_fabric"), false, PbrShadingMath.DETAIL_STRENGTH_CHARACTER)
    }

    private fun drawCharacterUniqueDetails(
        spec: CharacterDetailSpec,
        x: Float,
        y: Float,
        z: Float,
        yaw: Float,
        headCenterY: Float,
        headTopY: Float,
        torsoCenterY: Float,
        legSwingDeg: Float,
        useNorm: Boolean,
        backpackTier: BackpackTier = BackpackTier.STARTER
    ) {
        val fx = Math3D.forwardX(yaw)
        val fz = Math3D.forwardZ(yaw)
        val rx = Math3D.rightX(yaw)
        val rz = Math3D.rightZ(yaw)
        val gr = spec.gearR.coerceIn(0.22f, 1f)
        val gg = spec.gearG.coerceIn(0.22f, 1f)
        val gb = spec.gearB.coerceIn(0.22f, 1f)
        val ar = spec.accentR.coerceIn(0.25f, 1f)
        val ag = spec.accentG.coerceIn(0.25f, 1f)
        val ab = spec.accentB.coerceIn(0.25f, 1f)

        bindPbrPair(textures.pair("tactical_fabric"), useNorm, PbrShadingMath.DETAIL_STRENGTH_CHARACTER)

        // Facial eyes (crisp readable eyes on every survivor) + glowing tactical visor when specified
        if (spec.hasGlowingVisor) {
            GLES20.glUniform1f(uEmissiveMode, 1f)
            bindTexture(textures.whiteTex)
            drawBox(x + fx * 0.135f, y + headCenterY + 0.025f, z + fz * 0.135f, 0.21f, 0.065f, 0.05f, yaw, ar, ag, ab)
            GLES20.glUniform1f(uEmissiveMode, 0f)
            bindPbrPair(textures.pair("tactical_fabric"), useNorm, PbrShadingMath.DETAIL_STRENGTH_CHARACTER)
        } else {
            bindTexture(textures.whiteTex)
            drawBox(x + fx * 0.125f - rx * 0.045f, y + headCenterY + 0.02f, z + fz * 0.125f - rz * 0.045f, 0.036f, 0.026f, 0.02f, yaw, 0.96f, 0.96f, 0.96f)
            drawBox(x + fx * 0.125f + rx * 0.045f, y + headCenterY + 0.02f, z + fz * 0.125f + rz * 0.045f, 0.036f, 0.026f, 0.02f, yaw, 0.96f, 0.96f, 0.96f)
            drawBox(x + fx * 0.134f - rx * 0.045f, y + headCenterY + 0.02f, z + fz * 0.134f - rz * 0.045f, 0.019f, 0.019f, 0.012f, yaw, 0.16f, 0.24f, 0.30f)
            drawBox(x + fx * 0.134f + rx * 0.045f, y + headCenterY + 0.02f, z + fz * 0.134f + rz * 0.045f, 0.019f, 0.019f, 0.012f, yaw, 0.16f, 0.24f, 0.30f)
            // Specular eye catchlight glints + defined brow ridge for lifelike face readability
            drawBox(x + fx * 0.140f - rx * 0.040f, y + headCenterY + 0.027f, z + fz * 0.140f - rz * 0.040f, 0.008f, 0.008f, 0.006f, yaw, 1f, 1f, 1f)
            drawBox(x + fx * 0.140f + rx * 0.050f, y + headCenterY + 0.027f, z + fz * 0.140f + rz * 0.050f, 0.008f, 0.008f, 0.006f, yaw, 1f, 1f, 1f)
            drawBox(x + fx * 0.132f - rx * 0.045f, y + headCenterY + 0.044f, z + fz * 0.132f - rz * 0.045f, 0.046f, 0.010f, 0.014f, yaw, spec.hairR, spec.hairG, spec.hairB)
            drawBox(x + fx * 0.132f + rx * 0.045f, y + headCenterY + 0.044f, z + fz * 0.132f + rz * 0.045f, 0.046f, 0.010f, 0.014f, yaw, spec.hairR, spec.hairG, spec.hairB)
        }

        // Distinct 3D headgear silhouettes
        when (spec.headgear) {
            CharacterHeadgear.CAP_VISOR -> {
                drawBox(x, y + headTopY + 0.02f, z, 0.26f, 0.10f, 0.26f, yaw, gr, gg, gb)
                drawBox(x + fx * 0.16f, y + headTopY - 0.01f, z + fz * 0.16f, 0.24f, 0.03f, 0.16f, yaw, ar, ag, ab)
            }
            CharacterHeadgear.BERET -> {
                drawBox(x - rx * 0.03f, y + headTopY + 0.035f, z - rz * 0.03f, 0.30f, 0.08f, 0.28f, yaw + 10f, ar, ag, ab)
            }
            CharacterHeadgear.SNIPER_HOOD -> {
                drawBox(x - fx * 0.02f, y + headTopY + 0.025f, z - fz * 0.02f, 0.30f, 0.14f, 0.30f, yaw, gr, gg, gb)
                drawBox(x - fx * 0.10f, y + headCenterY + 0.04f, z - fz * 0.10f, 0.28f, 0.24f, 0.12f, yaw, gr * 0.9f, gg * 0.9f, gb * 0.9f)
            }
            CharacterHeadgear.ARCTIC_FUR_HOOD -> {
                drawBox(x, y + headTopY + 0.03f, z, 0.31f, 0.16f, 0.31f, yaw, gr, gg, gb)
                drawBox(x + fx * 0.06f, y + headCenterY + 0.02f, z + fz * 0.06f, 0.33f, 0.24f, 0.08f, yaw, 0.92f, 0.94f, 0.97f)
            }
            CharacterHeadgear.PILOT_HELMET -> {
                drawBox(x, y + headTopY + 0.02f, z, 0.30f, 0.18f, 0.30f, yaw, gr, gg, gb)
                drawBox(x + fx * 0.06f, y + headTopY + 0.05f, z + fz * 0.06f, 0.06f, 0.04f, 0.24f, yaw, ar, ag, ab)
            }
            CharacterHeadgear.HAZMAT_DOME -> {
                drawBox(x, y + headCenterY + 0.04f, z, 0.34f, 0.34f, 0.34f, yaw, gr, gg, gb)
                GLES20.glUniform1f(uEmissiveMode, 1f)
                bindTexture(textures.whiteTex)
                drawBox(x + fx * 0.16f, y + headCenterY + 0.04f, z + fz * 0.16f, 0.24f, 0.18f, 0.05f, yaw, ar, ag, ab)
                GLES20.glUniform1f(uEmissiveMode, 0f)
                bindPbrPair(textures.pair("tactical_fabric"), useNorm, PbrShadingMath.DETAIL_STRENGTH_CHARACTER)
            }
            CharacterHeadgear.ENGINEER_GOGGLES -> {
                drawBox(x, y + headTopY + 0.01f, z, 0.28f, 0.09f, 0.28f, yaw, gr, gg, gb)
                drawBox(x + fx * 0.13f - rx * 0.065f, y + headTopY + 0.02f, z + fz * 0.13f - rz * 0.065f, 0.09f, 0.08f, 0.07f, yaw, ar, ag, ab)
                drawBox(x + fx * 0.13f + rx * 0.065f, y + headTopY + 0.02f, z + fz * 0.13f + rz * 0.065f, 0.09f, 0.08f, 0.07f, yaw, ar, ag, ab)
            }
            CharacterHeadgear.LAB_VISOR -> {
                drawBox(x, y + headTopY + 0.03f, z, 0.28f, 0.08f, 0.26f, yaw, ar, ag, ab)
                drawBox(x - rx * 0.16f, y + headCenterY + 0.03f, z - rz * 0.16f, 0.05f, 0.10f, 0.10f, yaw, gr, gg, gb)
            }
            CharacterHeadgear.STEALTH_MASK -> {
                drawBox(x + fx * 0.09f, y + headCenterY - 0.06f, z + fz * 0.09f, 0.22f, 0.12f, 0.12f, yaw, gr, gg, gb)
                drawBox(x - fx * 0.02f, y + headTopY + 0.015f, z - fz * 0.02f, 0.28f, 0.10f, 0.28f, yaw, ar * 0.6f, ag * 0.6f, ab * 0.6f)
            }
            CharacterHeadgear.DESERT_SHEMAGH -> {
                drawBox(x, y + headTopY + 0.02f, z, 0.30f, 0.13f, 0.30f, yaw, 0.90f, 0.80f, 0.62f)
                drawBox(x, y + headTopY + 0.035f, z, 0.29f, 0.03f, 0.29f, yaw, 0.20f, 0.18f, 0.16f)
            }
            CharacterHeadgear.HEAVY_SHIELD_HELM -> {
                drawBox(x, y + headTopY + 0.02f, z, 0.32f, 0.16f, 0.32f, yaw, gr, gg, gb)
                drawBox(x + fx * 0.16f, y + headCenterY - 0.04f, z + fz * 0.16f, 0.28f, 0.10f, 0.06f, yaw, ar, ag, ab)
            }
            CharacterHeadgear.TACTICAL_HELMET -> {
                drawBox(x, y + headTopY + 0.02f, z, 0.28f, 0.11f, 0.28f, yaw, gr, gg, gb)
                drawBox(x + fx * 0.13f, y + headTopY + 0.05f, z + fz * 0.13f, 0.08f, 0.06f, 0.08f, yaw, ar, ag, ab)
            }
        }

        // Tier-linked 3D backpack mesh driven by InventoryManager.visualSpecFor(backpackTier).
        // Changing/upgrading backpack tier visibly transforms size, pouches, bedroll, antenna, exo-frame & canisters!
        val pack = InventoryManager.visualSpecFor(backpackTier)
        val bx = x - fx * pack.offsetBack
        val by = y + torsoCenterY + pack.offsetY
        val bz = z - fz * pack.offsetBack
        // Main pack body + accent flap
        drawBox(bx, by, bz, pack.width, pack.height, pack.depth, yaw, pack.packR, pack.packG, pack.packB)
        drawBox(bx - fx * (pack.depth * 0.52f), by + pack.height * 0.16f, bz - fz * (pack.depth * 0.52f), pack.width * 0.86f, 0.06f, 0.04f, yaw, pack.accentR, pack.accentG, pack.accentB)
        // Shoulder straps wrapping torso sides
        drawBox(x - rx * 0.14f, y + torsoCenterY + 0.14f, z - rz * 0.14f, 0.05f, 0.24f, 0.34f, yaw, pack.packR * 0.8f, pack.packG * 0.8f, pack.packB * 0.8f)
        drawBox(x + rx * 0.14f, y + torsoCenterY + 0.14f, z + rz * 0.14f, 0.05f, 0.24f, 0.34f, yaw, pack.packR * 0.8f, pack.packG * 0.8f, pack.packB * 0.8f)

        if (pack.hasSidePouches) {
            val sideOff = pack.width * 0.62f
            drawBox(bx - rx * sideOff, by - 0.03f, bz - rz * sideOff, 0.09f, pack.height * 0.56f, pack.depth * 0.80f, yaw, pack.packR * 0.88f, pack.packG * 0.88f, pack.packB * 0.88f)
            drawBox(bx + rx * sideOff, by - 0.03f, bz + rz * sideOff, 0.09f, pack.height * 0.56f, pack.depth * 0.80f, yaw, pack.packR * 0.88f, pack.packG * 0.88f, pack.packB * 0.88f)
        }
        if (pack.hasTopBedroll) {
            drawBox(bx, by + pack.height * 0.58f, bz, pack.width * 0.96f, 0.10f, pack.depth * 0.88f, yaw, pack.accentR * 0.85f, pack.accentG * 0.85f, pack.accentB * 0.85f)
        }
        if (pack.hasRadioAntenna) {
            val ax = bx + rx * (pack.width * 0.40f)
            val az = bz + rz * (pack.width * 0.40f)
            drawBox(ax, by + pack.height * 0.92f, az, 0.025f, 0.44f, 0.025f, yaw, 0.25f, 0.28f, 0.32f)
            GLES20.glUniform1f(uEmissiveMode, 1f)
            bindTexture(textures.whiteTex)
            drawBox(ax, by + pack.height * 1.16f + 0.16f, az, 0.05f, 0.05f, 0.05f, yaw, pack.accentR, pack.accentG, pack.accentB)
            GLES20.glUniform1f(uEmissiveMode, 0f)
            bindPbrPair(textures.pair("tactical_fabric"), useNorm, PbrShadingMath.DETAIL_STRENGTH_CHARACTER)
        }
        if (pack.hasExoFrame) {
            bindPbrPair(textures.pair("metal_rusted"), useNorm, PbrShadingMath.DETAIL_STRENGTH_WEAPON)
            val frameOff = pack.width * 0.58f
            drawBox(bx - rx * frameOff, by + 0.05f, bz - rz * frameOff, 0.045f, pack.height * 1.18f, 0.06f, yaw, 0.72f, 0.76f, 0.80f)
            drawBox(bx + rx * frameOff, by + 0.05f, bz + rz * frameOff, 0.045f, pack.height * 1.18f, 0.06f, yaw, 0.72f, 0.76f, 0.80f)
            drawBox(bx, by + pack.height * 0.62f, bz, pack.width * 1.24f, 0.045f, 0.06f, yaw, 0.72f, 0.76f, 0.80f)
            bindPbrPair(textures.pair("tactical_fabric"), useNorm, PbrShadingMath.DETAIL_STRENGTH_CHARACTER)
        }
        if (pack.hasSideCanisters) {
            val canOff = pack.width * 0.72f
            drawBox(bx - rx * canOff, by + 0.02f, bz - rz * canOff, 0.09f, pack.height * 0.76f, 0.09f, yaw, 0.22f, 0.26f, 0.30f)
            drawBox(bx + rx * canOff, by + 0.02f, bz + rz * canOff, 0.09f, pack.height * 0.76f, 0.09f, yaw, 0.22f, 0.26f, 0.30f)
            GLES20.glUniform1f(uEmissiveMode, 1f)
            bindTexture(textures.whiteTex)
            drawBox(bx - rx * canOff - fx * 0.04f, by + 0.02f, bz - rz * canOff - fz * 0.04f, 0.04f, pack.height * 0.44f, 0.04f, yaw, pack.accentR, pack.accentG, pack.accentB)
            drawBox(bx + rx * canOff - fx * 0.04f, by + 0.02f, bz + rz * canOff - fz * 0.04f, 0.04f, pack.height * 0.44f, 0.04f, yaw, pack.accentR, pack.accentG, pack.accentB)
            GLES20.glUniform1f(uEmissiveMode, 0f)
            bindPbrPair(textures.pair("tactical_fabric"), useNorm, PbrShadingMath.DETAIL_STRENGTH_CHARACTER)
        }
        if (pack.hasGlowStrip) {
            GLES20.glUniform1f(uEmissiveMode, 1f)
            bindTexture(textures.whiteTex)
            drawBox(bx - fx * (pack.depth * 0.56f), by - pack.height * 0.14f, bz - fz * (pack.depth * 0.56f), pack.width * 0.72f, 0.045f, 0.03f, yaw, pack.accentR, pack.accentG, pack.accentB)
            GLES20.glUniform1f(uEmissiveMode, 0f)
            bindPbrPair(textures.pair("tactical_fabric"), useNorm, PbrShadingMath.DETAIL_STRENGTH_CHARACTER)
        }

        // Preserve iconic character-specific emblems layered cleanly on the tiered pack
        when (spec.backProp) {
            CharacterBackProp.MED_CROSS_PACK -> {
                GLES20.glUniform1f(uEmissiveMode, 1f)
                bindTexture(textures.whiteTex)
                val ex = bx - fx * (pack.depth * 0.58f)
                val ez = bz - fz * (pack.depth * 0.58f)
                drawBox(ex, by, ez, 0.14f, 0.045f, 0.025f, yaw, 0.96f, 0.20f, 0.20f)
                drawBox(ex, by, ez, 0.045f, 0.14f, 0.025f, yaw, 0.96f, 0.20f, 0.20f)
                GLES20.glUniform1f(uEmissiveMode, 0f)
            }
            CharacterBackProp.BIO_TANK -> {
                GLES20.glUniform1f(uEmissiveMode, 1f)
                bindTexture(textures.whiteTex)
                val ex = bx - fx * (pack.depth * 0.56f)
                val ez = bz - fz * (pack.depth * 0.56f)
                drawBox(ex, by + 0.05f, ez, 0.16f, 0.05f, 0.03f, yaw, 0.18f, 0.92f, 0.72f)
                GLES20.glUniform1f(uEmissiveMode, 0f)
            }
            CharacterBackProp.CAPE_DRAPE -> {
                drawBox(bx - fx * (pack.depth * 0.48f), y + torsoCenterY - 0.30f, bz - fz * (pack.depth * 0.48f), 0.42f, 0.56f, 0.04f, yaw, ar * 0.85f, ag * 0.85f, ab * 0.85f)
            }
            else -> Unit
        }

        // Shoulder pauldrons, chest rig, scarf/collar, knee pads
        bindPbrPair(textures.pair("metal_rusted"), useNorm, PbrShadingMath.DETAIL_STRENGTH_WEAPON)
        if (spec.hasShoulderPauldrons) {
            drawBox(x - rx * 0.29f, y + 1.38f, z - rz * 0.29f, 0.18f, 0.12f, 0.22f, yaw, gr, gg, gb)
            drawBox(x + rx * 0.29f, y + 1.38f, z + rz * 0.29f, 0.18f, 0.12f, 0.22f, yaw, gr, gg, gb)
        }
        if (spec.hasChestRig) {
            drawBox(x + fx * 0.16f, y + 1.18f, z + fz * 0.16f, 0.34f, 0.14f, 0.08f, yaw, ar * 0.85f, ag * 0.85f, ab * 0.85f)
        }
        if (spec.hasScarfOrCollar) {
            drawBox(x, y + 1.44f, z, 0.28f, 0.09f, 0.26f, yaw, ar, ag, ab)
        }
        if (spec.hasKneePads) {
            val legFwd = sin(Math.toRadians(legSwingDeg.toDouble())).toFloat() * 0.18f
            drawBox(x - rx * 0.12f + fx * (0.09f + legFwd), y + 0.44f, z - rz * 0.12f + fz * (0.09f + legFwd), 0.11f, 0.11f, 0.06f, yaw, ar, ag, ab)
            drawBox(x + rx * 0.12f + fx * (0.09f - legFwd), y + 0.44f, z + rz * 0.12f + fz * (0.09f - legFwd), 0.11f, 0.11f, 0.06f, yaw, ar, ag, ab)
        }
    }

    private fun GameSimulation.isSprintingFast(): Boolean = inputSprinting && !inputAiming && isMovingNow && stamina > 0.1f

    private fun drawSculptedZombie(z: SimZombie, highLod: Boolean) {
        val set = CharacterMeshLibrary.zombie(z.type, highLod)
        val isExplosive = z.type == ZombieType.EXPLOSIVE
        val s = z.scale * (if (isExplosive) 1f + sin(animTime * 8f) * 0.045f else 1f)
        val isBrute = z.type == ZombieType.BOSS || z.type == ZombieType.COLOSSUS_BOSS || z.type == ZombieType.GIANT
        val isNormal = z.type == ZombieType.NORMAL
        val flash = z.hitFlash * 0.65f
        val explodeGlow = if (isExplosive) (sin(animTime * 9f) * 0.5f + 0.5f) * 0.35f else 0f
        val tintR = (z.tintR + flash + explodeGlow).coerceAtMost(1.85f)
        val tintG = (z.tintG + flash * 0.4f + explodeGlow * 0.45f).coerceAtMost(1.45f)
        val tintB = (z.tintB + flash * 0.3f).coerceAtMost(1.35f)

        val isFast = z.type == ZombieType.FAST || z.type == ZombieType.HAZMAT_RUNNER || z.type == ZombieType.MUTANT
        val isArmored = z.type == ZombieType.ARMORED
        val legSwingAmp = when {
            z.aiState == ZombieAiState.SPRINT_RUSH || isFast -> 46f
            isBrute -> 20f
            isArmored -> 22f
            else -> 28f
        }
        val legSwingDeg = sin(z.walkPhase.toDouble()).toFloat() * legSwingAmp
        val swayRoll = when {
            isBrute -> sin(z.walkPhase.toDouble()).toFloat() * 7.5f
            isNormal -> sin(z.walkPhase.toDouble()).toFloat() * 4.8f + 5f // eerie asymmetric undead limp
            isFast -> sin(z.walkPhase.toDouble()).toFloat() * 3.8f
            else -> 0f
        }
        val lungeLean = when (z.aiState) {
            ZombieAiState.ATTACK_WINDUP -> if (isBrute) 28f else 24f
            ZombieAiState.STAGGER -> -18f
            ZombieAiState.SPRINT_RUSH -> 18f
            else -> when {
                isFast -> 19f
                isBrute -> 13f
                else -> 7f
            }
        }
        val armSwing = sin(z.walkPhase.toDouble()).toFloat() * (if (isBrute) 16f else if (isFast) 18f else 10f)
        val armLeftPitch = when {
            z.aiState == ZombieAiState.ATTACK_WINDUP && isBrute -> -72f // towering overhead double-arm slam windup
            z.aiState == ZombieAiState.ATTACK_WINDUP -> -48f
            isBrute -> -4f + armSwing
            isFast -> -26f + armSwing
            else -> -12f + armSwing
        }
        val armRightPitch = when {
            z.aiState == ZombieAiState.ATTACK_WINDUP && isBrute -> -66f
            z.aiState == ZombieAiState.ATTACK_WINDUP -> -40f
            isBrute -> -6f - armSwing
            isFast -> -22f - armSwing
            else -> -8f - armSwing
        }
        // Heavy stomp bob for Boss/Giant, low agile stride bob for Fast
        val bodyBob = when {
            isBrute -> abs(sin(z.walkPhase.toDouble())).toFloat() * 0.09f * s
            isFast -> abs(sin(z.walkPhase.toDouble())).toFloat() * 0.05f * s
            else -> 0f
        }

        val fx = Math3D.forwardX(z.yaw); val fz = Math3D.forwardZ(z.yaw)
        val rx = Math3D.rightX(z.yaw)
        val rz = Math3D.rightZ(z.yaw)
        val hx = set.hipOffsetX * s; val hy = set.hipOffsetY * s
        val sx = set.shoulderOffsetX * s; val sy = set.shoulderOffsetY * s

        val glbZombie = appContext?.let {
            GlbModelLoader.loadMultiFromAssets(it, BundledGlbCatalog.modelPathForZombie(z.type))
        }
        val useNormZ = sim.graphicsTier != GraphicsTier.SMOOTH && !sim.performanceMode
        if (glbZombie != null && glbZombie.parts.isNotEmpty()) {
            val zPair = if (isArmored) textures.pair("metal_rusted") else textures.pair("tactical_fabric")
            val glbScale = when (z.type) {
                ZombieType.COLOSSUS_BOSS -> (s / 2.25f).coerceIn(0.85f, 1.35f)
                ZombieType.BOSS -> (s / 1.9f).coerceIn(0.85f, 1.35f)
                ZombieType.GIANT -> (s / 1.45f).coerceIn(0.85f, 1.3f)
                else -> s
            }
            for (part in glbZombie.parts) {
                val pName = part.name
                val pitch = when {
                    pName.equals("Arm_L", true) -> armLeftPitch * 0.65f
                    pName.equals("Arm_R", true) -> armRightPitch * 0.65f
                    pName.equals("Leg_L", true) -> legSwingDeg
                    pName.equals("Leg_R", true) -> -legSwingDeg
                    else -> lungeLean * 0.55f
                }
                val pivotY = when {
                    pName.startsWith("Arm", true) -> part.maxY - 0.08f
                    pName.startsWith("Leg", true) -> part.maxY - 0.05f
                    else -> part.minY
                }
                if (part.isEmissive) {
                    GLES20.glUniform1f(uEmissiveMode, 1f)
                    bindTexture(textures.whiteTex)
                    drawGlbPartAroundPivot(part, z.x, z.y + bodyBob, z.z, z.yaw, pitch, swayRoll * 0.5f, glbScale, part.centerX, pivotY, part.centerZ, z.glowR.coerceAtLeast(0.75f), z.glowG.coerceAtLeast(0.25f), z.glowB.coerceAtLeast(0.15f))
                    GLES20.glUniform1f(uEmissiveMode, 0f)
                } else {
                    val isHead = pName.contains("head", true) || pName.contains("jaw", true)
                    bindPbrPair(
                        zPair,
                        useNormal = useNormZ && !isHead,
                        detailStrength = if (isHead) PbrShadingMath.DETAIL_STRENGTH_SKIN else PbrShadingMath.DETAIL_STRENGTH_CHARACTER
                    )
                    drawGlbPartAroundPivot(part, z.x, z.y + bodyBob, z.z, z.yaw, pitch, swayRoll * 0.5f, glbScale, part.centerX, pivotY, part.centerZ, tintR, tintG, tintB)
                }
            }
        } else {
            bindPbrPair(if (isArmored) textures.pair("metal_rusted") else textures.pair("tactical_fabric"), useNormZ, PbrShadingMath.DETAIL_STRENGTH_CHARACTER)
            drawMeshAt(set.torso, z.x, z.y + bodyBob, z.z, z.yaw, lungeLean, swayRoll, s, tintR, tintG, tintB)
            drawMeshAt(
                set.head,
                z.x + fx * set.headOffsetZ * s,
                z.y + bodyBob + set.headOffsetY * s,
                z.z + fz * set.headOffsetZ * s,
                z.yaw,
                lungeLean * 0.72f,
                if (isNormal) 8f else swayRoll * 0.5f,
                s, tintR, tintG, tintB
            )
            drawPartAt(set.legLeft, z.x - rx * hx, z.y + hy + bodyBob * 0.5f, z.z - rz * hx, z.yaw, legSwingDeg, s, tintR, tintG, tintB)
            drawPartAt(set.legRight, z.x + rx * hx, z.y + hy + bodyBob * 0.5f, z.z + rz * hx, z.yaw, -legSwingDeg, s, tintR, tintG, tintB)
            val leftArmX = z.x - rx * sx
            val leftArmZ = z.z - rz * sx
            val rightArmX = z.x + rx * sx
            val rightArmZ = z.z + rz * sx
            drawPartAt(set.armLeft, leftArmX, z.y + sy + bodyBob, leftArmZ, z.yaw, armLeftPitch, s, tintR, tintG, tintB)
            drawPartAt(set.armRight, rightArmX, z.y + sy + bodyBob, rightArmZ, z.yaw, armRightPitch, s, tintR, tintG, tintB)

            // Metallic spikes, buckles & armor plates pass (heightened gleam on ARMORED)
            if (set.torsoMetal != null || set.armLeftMetal != null || set.armRightMetal != null) {
                bindPbrPair(textures.pair("metal_rusted"), useNormZ, PbrShadingMath.DETAIL_STRENGTH_WEAPON)
                if (isArmored && sim.effectiveSpecularAndRim()) {
                    GLES20.glUniform1f(uSpecStrength, 1.0f)
                    GLES20.glUniform1f(uReflectStrength, if (sim.effectiveReflections()) 0.25f else 0f)
                }
                set.torsoMetal?.let { drawMeshAt(it, z.x, z.y + bodyBob, z.z, z.yaw, lungeLean, swayRoll, s, tintR, tintG, tintB) }
                set.armLeftMetal?.let { drawPartAt(it, leftArmX, z.y + sy + bodyBob, leftArmZ, z.yaw, armLeftPitch, s, tintR, tintG, tintB) }
                set.armRightMetal?.let { drawPartAt(it, rightArmX, z.y + sy + bodyBob, rightArmZ, z.yaw, armRightPitch, s, tintR, tintG, tintB) }
                if (isArmored && sim.effectiveSpecularAndRim()) {
                    GLES20.glUniform1f(uSpecStrength, 0.22f)
                    GLES20.glUniform1f(uReflectStrength, 0f)
                }
                bindPbrPair(textures.pair("tactical_fabric"), false, PbrShadingMath.DETAIL_STRENGTH_CHARACTER)
            }
        }

        // Per-variant 3D silhouette attachments (350 ZombieVariantCatalog variants)
        if (z.attachmentStyle != ZombieAttachmentStyle.NONE) {
            drawVariantAttachments(z, s, bodyBob, fx, fz, rx, rz, set.headOffsetY, set.shoulderOffsetX, set.shoulderOffsetY)
        }

        // Boss ground shockwave aura ring & Explosive zombie blast warning ring
        if (z.type == ZombieType.BOSS || z.type == ZombieType.COLOSSUS_BOSS) {
            val glow = if (z.type == ZombieType.COLOSSUS_BOSS) floatArrayOf(0.98f, 0.52f, 0.14f) else (z.bossArchetype?.glowColor ?: floatArrayOf(0.96f, 0.28f, 0.20f))
            GLES20.glUniform1f(uEmissiveMode, 1f)
            bindTexture(textures.whiteTex)
            val pulse = (if (z.aiState == ZombieAiState.ATTACK_WINDUP) 3.45f else 2.75f) + sin(animTime * 4f) * 0.28f
            drawBeaconRing(z.x, 0.06f, z.z, pulse, glow[0], glow[1], glow[2])
            if (z.specialCooldown < 1.0f) {
                val warn = 1.6f + (1.0f - z.specialCooldown) * 2.2f
                drawBeaconRing(z.x, 0.09f, z.z, warn, 1.0f, 0.45f, 0.16f)
            }
            GLES20.glUniform1f(uEmissiveMode, 0f)
            bindPbrPair(textures.pair("tactical_fabric"), false, PbrShadingMath.DETAIL_STRENGTH_CHARACTER)
        } else if (z.type == ZombieType.EXPLOSIVE) {
            GLES20.glUniform1f(uEmissiveMode, 1f)
            bindTexture(textures.whiteTex)
            val warnR = 1.55f + sin(animTime * 8f) * 0.38f
            drawBeaconRing(z.x, 0.07f, z.z, warnR, 1.0f, 0.44f, 0.10f)
            GLES20.glUniform1f(uEmissiveMode, 0f)
            bindPbrPair(textures.pair("tactical_fabric"), false, PbrShadingMath.DETAIL_STRENGTH_CHARACTER)
        }
    }

    private fun drawFallenZombie(fz: FallenZombie, pitchDeg: Float, sinkY: Float) {
        val s = fz.scale
        val glbZombie = appContext?.let {
            GlbModelLoader.loadMultiFromAssets(it, BundledGlbCatalog.modelPathForZombie(fz.type))
        }
        if (glbZombie != null && glbZombie.parts.isNotEmpty()) {
            val isArmored = fz.type == ZombieType.ARMORED
            val zPair = if (isArmored) textures.pair("metal_rusted") else textures.pair("tactical_fabric")
            val glbScale = when (fz.type) {
                ZombieType.COLOSSUS_BOSS -> (s / 2.25f).coerceIn(0.85f, 1.35f)
                ZombieType.BOSS -> (s / 1.9f).coerceIn(0.85f, 1.35f)
                ZombieType.GIANT -> (s / 1.45f).coerceIn(0.85f, 1.3f)
                else -> s
            }
            val useNorm = sim.graphicsTier != GraphicsTier.SMOOTH && !sim.performanceMode
            for (part in glbZombie.parts) {
                if (part.isEmissive) continue
                bindPbrPair(zPair, useNormal = useNorm && !part.name.contains("head", true), detailStrength = PbrShadingMath.DETAIL_STRENGTH_CHARACTER)
                drawGlbPartAroundPivot(
                    part = part,
                    x = fz.x,
                    y = sinkY + 0.16f,
                    z = fz.z,
                    yaw = fz.yaw,
                    pitch = pitchDeg,
                    roll = 0f,
                    scale = glbScale,
                    pivX = 0f,
                    pivY = 0.08f,
                    pivZ = 0f,
                    r = 0.72f,
                    g = 0.62f,
                    b = 0.62f
                )
            }
            return
        }
        val set = CharacterMeshLibrary.zombie(fz.type, false)
        val rad = Math.toRadians(pitchDeg.toDouble())
        val fx = Math3D.forwardX(fz.yaw); val fzDir = Math3D.forwardZ(fz.yaw)
        val rx = Math3D.rightX(fz.yaw)
        val rz = Math3D.rightZ(fz.yaw)
        val baseY = sinkY + 0.14f
        val hipY = baseY + cos(rad).toFloat() * set.hipOffsetY * s
        val hipFwd = sin(rad).toFloat() * set.hipOffsetY * s
        val hx = set.hipOffsetX * s
        drawMeshAt(set.torso, fz.x, baseY, fz.z, fz.yaw, pitchDeg, 0f, s, 0.72f, 0.62f, 0.62f)
        drawMeshAt(set.head, fz.x, baseY, fz.z, fz.yaw, pitchDeg, 0f, s, 0.72f, 0.62f, 0.62f)
        drawPartAt(set.legLeft, fz.x - rx * hx + fx * hipFwd, hipY, fz.z - rz * hx + fzDir * hipFwd, fz.yaw, pitchDeg, s, 0.68f, 0.58f, 0.58f)
        drawPartAt(set.legRight, fz.x + rx * hx + fx * hipFwd, hipY, fz.z + rz * hx + fzDir * hipFwd, fz.yaw, pitchDeg, s, 0.68f, 0.58f, 0.58f)
    }

    /** Real-time animated signature landmarks for each distinct open-world biome. */
    private fun drawZoneAnimatedLandmarks(z: ZoneId) {
        val cx = z.centerX
        val cz = z.centerZ
        when (z) {
            ZoneId.SECRET_LAB -> {
                // Iconic glowing cyan 3D double-helix DNA spiral rotating inside central tank
                GLES20.glUniform1f(uEmissiveMode, 1f)
                bindTexture(textures.whiteTex)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, cx, 1.65f, cz - 14f)
                Matrix.rotateM(modelMatrix, 0, animTime * 38f, 0f, 1f, 0f)
                drawMesh(ZoneBiomeBuilders.dnaHelix, 1f, 1f, 1f)
                GLES20.glUniform1f(uEmissiveMode, 0f)
            }
            ZoneId.INFECTED_VILLAGE -> {
                // Spinning 4-blade timber/canvas windmill rotor
                bindTexture(textures.barkTex)
                GLES20.glUniform1f(uSpecStrength, 0.08f)
                GLES20.glUniform1f(uReflectStrength, 0f)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, cx + 18f, 15.8f, cz - 26.35f)
                Matrix.rotateM(modelMatrix, 0, animTime * 28f, 0f, 0f, 1f)
                drawMesh(ZoneBiomeBuilders.windmillBlades, 1f, 1f, 1f)
            }
            ZoneId.INDUSTRIAL_ZONE -> {
                // Animated dark billowing smoke plumes rising from all 4 smokestacks (zero per-frame list allocs)
                bindTexture(textures.whiteTex)
                GLES20.glUniform1f(uEmissiveMode, 1f)
                for (idx in industrialStackX.indices) {
                    val sx0 = industrialStackX[idx]
                    val sz0 = industrialStackZ[idx]
                    val sy0 = industrialStackY[idx]
                    for (p in 0..3) {
                        val phase = ((animTime * 0.35f + p * 0.25f + idx * 0.13f) % 1f)
                        val py = sy0 + 1.0f + phase * 18f
                        val px = cx + sx0 + phase * 6.5f
                        val pz = cz + sz0 - phase * 2.5f
                        val scl = 0.8f + phase * 2.1f
                        val shade = 0.32f + phase * 0.14f
                        Matrix.setIdentityM(modelMatrix, 0)
                        Matrix.translateM(modelMatrix, 0, px, py, pz)
                        Matrix.scaleM(modelMatrix, 0, scl, scl * 0.72f, scl)
                        drawMesh(ZoneBiomeBuilders.smokePuff, shade, shade * 0.94f, shade * 0.92f)
                    }
                }
                GLES20.glUniform1f(uEmissiveMode, 0f)
            }
            ZoneId.RESTRICTED_AREA -> {
                // Flashing crimson quarantine siren beacons on gate pillars & radio mast
                val pulse = 0.45f + 0.55f * (0.5f + 0.5f * sin(animTime * 6.5f))
                GLES20.glUniform1f(uEmissiveMode, 1f)
                bindTexture(textures.whiteTex)
                drawBox(cx - 8.2f, 9.6f, cz - 22f, 1.8f * pulse + 0.6f, 1.8f * pulse + 0.6f, 1.8f * pulse + 0.6f, animTime * 110f, 1.0f, 0.14f, 0.14f)
                drawBox(cx + 8.2f, 9.6f, cz - 22f, 1.8f * pulse + 0.6f, 1.8f * pulse + 0.6f, 1.8f * pulse + 0.6f, animTime * 110f, 1.0f, 0.14f, 0.14f)
                drawBox(cx, 35.0f, cz - 38f, 2.8f * pulse + 1.0f, 2.8f * pulse + 1.0f, 2.8f * pulse + 1.0f, animTime * 90f, 1.0f, 0.12f, 0.12f)
                GLES20.glUniform1f(uEmissiveMode, 0f)
            }
            else -> Unit
        }
    }

    private fun drawVariantAttachments(
        z: SimZombie,
        s: Float,
        bodyBob: Float,
        fx: Float,
        fz: Float,
        rx: Float,
        rz: Float,
        headOffY: Float,
        shoulderOffX: Float,
        shoulderOffY: Float
    ) {
        val baseY = z.y + bodyBob
        val gr = z.glowR
        val gg = z.glowG
        val gb = z.glowB
        when (z.attachmentStyle) {
            ZombieAttachmentStyle.SHOULDER_PAULDRONS -> {
                bindTexture(textures.metalTex)
                val sx = shoulderOffX * s
                val sy = shoulderOffY * s
                drawBox(z.x - rx * sx, baseY + sy + 0.08f * s, z.z - rz * sx, 0.34f * s, 0.24f * s, 0.38f * s, z.yaw, z.tintR * 0.75f, z.tintG * 0.78f, z.tintB * 0.85f)
                drawBox(z.x + rx * sx, baseY + sy + 0.08f * s, z.z + rz * sx, 0.34f * s, 0.24f * s, 0.38f * s, z.yaw, z.tintR * 0.75f, z.tintG * 0.78f, z.tintB * 0.85f)
            }
            ZombieAttachmentStyle.SPINE_SPIKES -> {
                GLES20.glUniform1f(uEmissiveMode, 1f)
                bindTexture(textures.whiteTex)
                for (i in 0..2) {
                    val sy = baseY + (0.95f + i * 0.22f) * s
                    val back = (0.28f + i * 0.03f) * s
                    drawBox(z.x - fx * back, sy, z.z - fz * back, 0.10f * s, 0.30f * s, 0.14f * s, z.yaw, gr, gg, gb)
                }
                GLES20.glUniform1f(uEmissiveMode, 0f)
            }
            ZombieAttachmentStyle.HORNS -> {
                bindTexture(textures.metalTex)
                val hy = baseY + (headOffY + 0.32f) * s
                drawBox(z.x - rx * 0.20f * s, hy, z.z - rz * 0.20f * s, 0.09f * s, 0.38f * s, 0.09f * s, z.yaw, gr, gg, gb)
                drawBox(z.x + rx * 0.20f * s, hy, z.z + rz * 0.20f * s, 0.09f * s, 0.38f * s, 0.09f * s, z.yaw, gr, gg, gb)
            }
            ZombieAttachmentStyle.TOXIC_TANK -> {
                GLES20.glUniform1f(uEmissiveMode, 1f)
                bindTexture(textures.whiteTex)
                drawBox(z.x - fx * 0.34f * s, baseY + 1.18f * s, z.z - fz * 0.34f * s, 0.36f * s, 0.54f * s, 0.26f * s, z.yaw, gr, gg, gb)
                GLES20.glUniform1f(uEmissiveMode, 0f)
            }
            ZombieAttachmentStyle.ENERGY_CORE -> {
                GLES20.glUniform1f(uEmissiveMode, 1f)
                bindTexture(textures.whiteTex)
                val pulse = 0.20f + 0.06f * sin(animTime * 8f + z.id)
                drawBox(z.x + fx * 0.24f * s, baseY + 1.24f * s, z.z + fz * 0.24f * s, pulse * s, pulse * s, pulse * s, z.yaw + animTime * 90f, gr, gg, gb)
                GLES20.glUniform1f(uEmissiveMode, 0f)
            }
            ZombieAttachmentStyle.CREST -> {
                GLES20.glUniform1f(uEmissiveMode, 1f)
                bindTexture(textures.whiteTex)
                drawBox(z.x, baseY + (headOffY + 0.34f) * s, z.z, 0.12f * s, 0.34f * s, 0.44f * s, z.yaw, gr, gg, gb)
                GLES20.glUniform1f(uEmissiveMode, 0f)
            }
            ZombieAttachmentStyle.HAZARD_PACK -> {
                bindTexture(textures.metalTex)
                drawBox(z.x - fx * 0.32f * s, baseY + 1.20f * s, z.z - fz * 0.32f * s, 0.44f * s, 0.44f * s, 0.28f * s, z.yaw, z.tintR, z.tintG, z.tintB)
                GLES20.glUniform1f(uEmissiveMode, 1f)
                bindTexture(textures.whiteTex)
                drawBox(z.x - fx * 0.48f * s, baseY + 1.24f * s, z.z - fz * 0.48f * s, 0.16f * s, 0.16f * s, 0.10f * s, z.yaw, gr, gg, gb)
                GLES20.glUniform1f(uEmissiveMode, 0f)
            }
            ZombieAttachmentStyle.FLAME_SAC -> {
                GLES20.glUniform1f(uEmissiveMode, 1f)
                bindTexture(textures.whiteTex)
                val pulse = 0.28f + 0.08f * sin(animTime * 11f + z.id)
                drawBox(z.x + fx * 0.22f * s, baseY + 1.05f * s, z.z + fz * 0.22f * s, pulse * s, pulse * s, pulse * s, z.yaw, gr, gg, gb)
                GLES20.glUniform1f(uEmissiveMode, 0f)
            }
            ZombieAttachmentStyle.MUTANT_CRYSTALS -> {
                GLES20.glUniform1f(uEmissiveMode, 1f)
                bindTexture(textures.whiteTex)
                drawBox(z.x - rx * 0.26f * s, baseY + 1.56f * s, z.z - rz * 0.26f * s, 0.16f * s, 0.42f * s, 0.16f * s, z.yaw + 18f, gr, gg, gb)
                drawBox(z.x + rx * 0.28f * s, baseY + 1.48f * s, z.z + rz * 0.28f * s, 0.14f * s, 0.34f * s, 0.14f * s, z.yaw - 14f, gr, gg, gb)
                GLES20.glUniform1f(uEmissiveMode, 0f)
            }
            ZombieAttachmentStyle.NONE -> Unit
        }
        bindTexture(textures.fabricTex)
    }

    private fun drawAtmosphericClouds(env: StageEnvironmentSpec, tier: GraphicsTier) {
        val count = if (tier == GraphicsTier.ULTRA) cloudAngle.size else 8
        val driftDeg = animTime * (if (env.weather == ZoneWeather.SANDSTORM || env.weather == ZoneWeather.RAIN) 2.2f else 0.72f)
        val tintR = (currentSkyHR * 0.78f + currentLightR * 0.34f).coerceIn(0.20f, 1.0f)
        val tintG = (currentSkyHG * 0.78f + currentLightG * 0.34f).coerceIn(0.20f, 1.0f)
        val tintB = (currentSkyHB * 0.80f + currentLightB * 0.34f).coerceIn(0.22f, 1.0f)
        val darken = if (env.weather == ZoneWeather.RAIN) 0.72f else if (env.weather == ZoneWeather.ASH) 0.62f else 1.0f
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glUniform1f(uIgnoreFog, 2f)
        GLES20.glUniform1f(uAlpha, if (env.weather == ZoneWeather.RAIN) 0.78f else 0.64f)
        for (i in 0 until count) {
            val rad = Math.toRadians((cloudAngle[i] + driftDeg).toDouble())
            val cx = sim.playerX + cos(rad).toFloat() * cloudDist[i]
            val cz = sim.playerZ + sin(rad).toFloat() * cloudDist[i]
            val cy = cloudHeight[i]
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, cx, cy, cz)
            Matrix.rotateM(modelMatrix, 0, cloudAngle[i], 0f, 1f, 0f)
            Matrix.scaleM(modelMatrix, 0, cloudScaleX[i] * 1.15f, 10.5f, cloudScaleZ[i] * 1.15f)
            drawMesh(PrimitiveMeshes.cloudPuff, tintR * darken, tintG * darken, tintB * darken)
        }
        GLES20.glUniform1f(uAlpha, 1f)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun drawStageSectorProps(env: StageEnvironmentSpec, tier: GraphicsTier) {
        val propCount = if (tier == GraphicsTier.SMOOTH) 4 else 6
        val base = env.baseZone
        val acR = env.accentColor[0]
        val acG = env.accentColor[1]
        val acB = env.accentColor[2]
        val blink = 0.65f + 0.35f * sin(animTime * 2.6f + env.stageNumber)
        val baseR = env.fogColor[0] * 0.62f + 0.14f
        val baseG = env.fogColor[1] * 0.62f + 0.14f
        val baseB = env.fogColor[2] * 0.62f + 0.16f
        bindTexture(textures.metalTex)
        for (i in 0 until propCount) {
            val h = ((env.propSeed.toLong() + i * 2654435761L) and 0x7FFFFFFFL).toInt()
            val angle = ((h % 360) * Math.PI / 180.0).toFloat()
            val dist = 22f + (i % 3) * 14f + (h % 9)
            val px = base.centerX + cos(angle.toDouble()).toFloat() * dist
            val pz = base.centerZ + sin(angle.toDouble()).toFloat() * dist
            val rot = (h % 180).toFloat()
            when (h % 3) {
                0 -> {
                    // Silhouette 1: Grounded tactical monolith + beacon cap
                    val height = 2.6f + (h % 5) * 0.85f
                    drawBox(px, 0.25f, pz, 1.38f, 0.50f, 1.38f, rot, baseR * 0.78f, baseG * 0.78f, baseB * 0.80f)
                    drawBox(px, height * 0.5f + 0.25f, pz, 0.82f, height, 0.82f, rot, baseR, baseG, baseB)
                    GLES20.glUniform1f(uEmissiveMode, 1f)
                    bindTexture(textures.whiteTex)
                    drawBox(px, height + 0.52f, pz, 0.52f, 0.40f, 0.52f, rot + animTime * 25f, acR * blink, acG * blink, acB * blink)
                    GLES20.glUniform1f(uEmissiveMode, 0f)
                    bindTexture(textures.metalTex)
                }
                1 -> {
                    // Silhouette 2: Concrete/steel tactical barricade with dual hazard lights
                    drawBox(px, 0.65f, pz, 3.0f, 1.3f, 0.72f, rot, baseR * 0.92f, baseG * 0.92f, baseB * 0.94f)
                    drawBox(px, 1.36f, pz, 2.85f, 0.18f, 0.82f, rot, baseR * 0.65f, baseG * 0.65f, baseB * 0.68f)
                    val sideX = cos(Math.toRadians(rot.toDouble())).toFloat() * 1.15f
                    val sideZ = -sin(Math.toRadians(rot.toDouble())).toFloat() * 1.15f
                    GLES20.glUniform1f(uEmissiveMode, 1f)
                    bindTexture(textures.whiteTex)
                    drawBox(px - sideX, 1.60f, pz - sideZ, 0.26f, 0.26f, 0.26f, rot, acR * blink, acG * blink, acB * blink)
                    drawBox(px + sideX, 1.60f, pz + sideZ, 0.26f, 0.26f, 0.26f, rot, acR * blink, acG * blink, acB * blink)
                    GLES20.glUniform1f(uEmissiveMode, 0f)
                    bindTexture(textures.metalTex)
                }
                else -> {
                    // Silhouette 3: Stacked supply crate cluster with accent trim strip
                    drawBox(px, 0.65f, pz, 1.6f, 1.3f, 1.6f, rot, baseR * 1.05f, baseG * 0.96f, baseB * 0.88f)
                    drawBox(px + 0.12f, 1.68f, pz - 0.08f, 1.05f, 0.85f, 1.05f, rot + 18f, baseR * 0.84f, baseG * 0.86f, baseB * 0.92f)
                    GLES20.glUniform1f(uEmissiveMode, 1f)
                    bindTexture(textures.whiteTex)
                    drawBox(px, 1.24f, pz, 1.66f, 0.12f, 1.66f, rot, acR * 0.9f, acG * 0.9f, acB * 0.9f)
                    GLES20.glUniform1f(uEmissiveMode, 0f)
                    bindTexture(textures.metalTex)
                }
            }
        }
    }

    private fun drawWeatherParticles(env: StageEnvironmentSpec, tier: GraphicsTier) {
        val weather = env.weather
        if (weather == ZoneWeather.CLEAR) return
        val count = (sim.effectiveFxQuality() * 52f).toInt().coerceIn(0, 84)
        if (count <= 0) return
        val isRain = weather == ZoneWeather.RAIN
        val isSnow = weather == ZoneWeather.SNOW
        val isSand = weather == ZoneWeather.SANDSTORM
        val isRising = weather == ZoneWeather.SPORES || weather == ZoneWeather.ASH
        val (cr, cg, cb) = when (weather) {
            ZoneWeather.RAIN -> Triple(0.76f, 0.88f, 1.0f)
            ZoneWeather.SPORES -> Triple(0.42f, 0.96f, 0.62f)
            ZoneWeather.ASH -> Triple(1.0f, 0.50f, 0.20f)
            ZoneWeather.FOG -> Triple(0.76f, 0.84f, 0.90f)
            ZoneWeather.SNOW -> Triple(0.95f, 0.98f, 1.0f)
            ZoneWeather.SANDSTORM -> Triple(0.92f, 0.76f, 0.46f)
            ZoneWeather.CLEAR -> Triple(1f, 1f, 1f)
        }
        val sy = if (isRain) 1.35f else if (isSnow) 0.14f else if (weather == ZoneWeather.FOG) 0.28f else 0.13f
        val sx = if (isRain) 0.028f else if (isSnow) 0.14f else if (isSand) 0.22f else if (weather == ZoneWeather.FOG) 0.40f else 0.11f
        val particleMesh = if (isRain) PrimitiveMeshes.rainStreak else PrimitiveMeshes.softParticle
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDepthMask(false)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glUniform1f(uAlpha, if (isRain) 0.52f else if (weather == ZoneWeather.FOG) 0.36f else 0.78f)
        for (i in 0 until count) {
            val s0 = weatherSeeds[i % weatherSeeds.size]
            val s1 = weatherSeeds[(i * 3 + 17) % weatherSeeds.size]
            val s2 = weatherSeeds[(i * 7 + 41) % weatherSeeds.size]
            val driftX = if (isSand) ((animTime * 9.5f + s0 * 44f) % 44f) - 22f else (s0 - 0.5f) * 44f
            val px = sim.playerX + driftX
            val pz = sim.playerZ + (s1 - 0.5f) * 44f
            val speed = if (isRain) 21f else if (isSnow) 3.0f else if (isRising) 1.8f else if (weather == ZoneWeather.FOG) 1.0f else 2.6f
            val py = if (isRising) ((animTime * speed + s2 * 14f) % 12f) + 0.5f else 14f - ((animTime * speed + s2 * 14f) % 14f)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, px, py, pz)
            Matrix.rotateM(modelMatrix, 0, sim.playerYaw, 0f, 1f, 0f)
            if (isRain) Matrix.rotateM(modelMatrix, 0, 8f, 0f, 0f, 1f)
            Matrix.scaleM(modelMatrix, 0, sx, sy, sx)
            drawMesh(particleMesh, cr, cg, cb)
        }
        GLES20.glUniform1f(uAlpha, 1f)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun drawWeapon3D(
        wx: Float,
        wy: Float,
        wz: Float,
        yaw: Float,
        pitchDeg: Float,
        weapon: WeaponId,
        scaleMultiplier: Float = 1.0f
    ): Float {
        val glbWpn = appContext?.let {
            GlbModelLoader.loadMultiFromAssets(it, BundledGlbCatalog.modelPathForWeapon(weapon))
        }
        if (glbWpn != null && glbWpn.parts.isNotEmpty()) {
            val useNorm = sim.graphicsTier != GraphicsTier.SMOOTH && !sim.performanceMode
            val s = 1.05f * scaleMultiplier
            for (part in glbWpn.parts) {
                if (part.isEmissive) {
                    GLES20.glUniform1f(uEmissiveMode, 1f)
                    bindTexture(textures.whiteTex)
                } else if (part.name.contains("wood", true)) {
                    bindPbrPair(textures.pair("wood_crate"), useNorm, PbrShadingMath.DETAIL_STRENGTH_WEAPON)
                } else {
                    bindPbrPair(textures.pair("metal_rusted"), useNorm, PbrShadingMath.DETAIL_STRENGTH_WEAPON)
                }
                drawMeshAt(part.mesh, wx, wy, wz, yaw, pitchDeg, s, 1f, 1f, 1f)
                if (part.isEmissive) GLES20.glUniform1f(uEmissiveMode, 0f)
            }
            return glbWpn.muzzleForwardZ * scaleMultiplier
        }
        val mesh = WeaponMeshLibrary.forWeapon(weapon)
        bindPbrPair(textures.pair("tactical_fabric"), false, PbrShadingMath.DETAIL_STRENGTH_WEAPON)
        drawMeshAt(mesh.body, wx, wy, wz, yaw, pitchDeg, scaleMultiplier, 1f, 1f, 1f)
        bindPbrPair(textures.pair("metal_rusted"), false, PbrShadingMath.DETAIL_STRENGTH_WEAPON)
        drawMeshAt(mesh.metal, wx, wy, wz, yaw, pitchDeg, scaleMultiplier, 1f, 1f, 1f)
        mesh.emissive?.let { em ->
            GLES20.glUniform1f(uEmissiveMode, 1f)
            bindTexture(textures.whiteTex)
            drawMeshAt(em, wx, wy, wz, yaw, pitchDeg, scaleMultiplier, 1f, 1f, 1f)
            GLES20.glUniform1f(uEmissiveMode, 0f)
        }
        return mesh.muzzleForwardZ * scaleMultiplier
    }

    private fun drawLoot3D(l: SimLoot) {
        val bob = sin(l.bobPhase.toDouble()).toFloat() * 0.08f
        val spin = l.bobPhase * 32f
        when (l.kind) {
            LootKind.TREASURE_CHEST -> {
                val glbChest = appContext?.let {
                    GlbModelLoader.loadMultiFromAssets(it, "models/prop_treasure_chest.glb")
                }
                if (glbChest != null && glbChest.parts.isNotEmpty()) {
                    val useNorm = sim.graphicsTier != GraphicsTier.SMOOTH && !sim.performanceMode
                    val baseY = 0.02f
                    for (part in glbChest.parts) {
                        if (part.isEmissive) {
                            GLES20.glUniform1f(uEmissiveMode, 1f)
                            bindTexture(textures.whiteTex)
                        } else if (part.name.contains("strap", true)) {
                            bindPbrPair(textures.pair("metal_rusted"), useNorm)
                        } else {
                            bindPbrPair(textures.pair("wood_crate"), useNorm)
                        }
                        drawMeshAt(part.mesh, l.x, baseY, l.z, 0f, 0f, 1.15f, 1f, 1f, 1f)
                        if (part.isEmissive) GLES20.glUniform1f(uEmissiveMode, 0f)
                    }
                } else {
                    val baseY = 0.40f
                    drawBox(l.x, baseY, l.z, 1.42f, 0.82f, 0.98f, 0f, 0.46f, 0.28f, 0.12f)
                    drawBox(l.x, baseY + 0.48f, l.z, 1.48f, 0.24f, 1.04f, 0f, 0.62f, 0.38f, 0.14f)
                    drawBox(l.x, baseY + 0.62f, l.z, 1.32f, 0.14f, 0.86f, 0f, 0.95f, 0.74f, 0.16f)
                    drawBox(l.x, baseY + 0.18f, l.z + 0.52f, 0.24f, 0.28f, 0.10f, 0f, 0.98f, 0.84f, 0.20f)
                }
                GLES20.glUniform1f(uEmissiveMode, 1f)
                bindTexture(textures.whiteTex)
                drawBeaconRing(l.x, 0.04f, l.z, 2.0f + bob * 0.4f, 0.98f, 0.78f, 0.16f)
                GLES20.glUniform1f(uEmissiveMode, 0f)
            }
            LootKind.AMMO -> {
                drawBox(l.x, 0.24f + bob, l.z, 0.66f, 0.44f, 0.42f, spin, 0.28f, 0.36f, 0.22f)
                drawBox(l.x, 0.26f + bob, l.z, 0.70f, 0.12f, 0.46f, spin, 0.95f, 0.72f, 0.14f)
            }
            LootKind.CASH -> {
                drawBox(l.x, 0.18f + bob, l.z, 0.62f, 0.20f, 0.36f, spin, 0.16f, 0.74f, 0.34f)
                drawBox(l.x, 0.18f + bob, l.z, 0.16f, 0.24f, 0.40f, spin, 0.96f, 0.82f, 0.18f)
            }
            LootKind.GRENADE -> {
                drawBox(l.x, 0.24f + bob, l.z, 0.36f, 0.44f, 0.36f, spin, 0.18f, 0.62f, 0.32f)
                drawBox(l.x, 0.50f + bob, l.z, 0.14f, 0.12f, 0.14f, spin, 0.80f, 0.82f, 0.80f)
            }
            LootKind.MEDKIT -> {
                // Crisp survival med case with red cross emblem
                drawBox(l.x, 0.32f + bob, l.z, 0.62f, 0.38f, 0.48f, spin, 0.90f, 0.94f, 0.92f)
                drawBox(l.x, 0.52f + bob, l.z, 0.30f, 0.06f, 0.10f, spin, 0.92f, 0.18f, 0.22f)
                drawBox(l.x, 0.52f + bob, l.z, 0.10f, 0.06f, 0.30f, spin, 0.92f, 0.18f, 0.22f)
                drawBox(l.x, 0.32f + bob, l.z + 0.25f, 0.24f, 0.08f, 0.04f, spin, 0.12f, 0.82f, 0.46f)
            }
            LootKind.FOOD -> {
                // Amber military ration crate
                drawBox(l.x, 0.28f + bob, l.z, 0.56f, 0.28f, 0.42f, spin, 0.84f, 0.58f, 0.20f)
                drawBox(l.x, 0.44f + bob, l.z, 0.58f, 0.08f, 0.44f, spin, 0.58f, 0.36f, 0.14f)
                drawBox(l.x, 0.30f + bob, l.z + 0.22f, 0.28f, 0.12f, 0.04f, spin, 0.98f, 0.86f, 0.32f)
            }
            LootKind.WATER -> {
                // Cyan hydration canteen bottle
                drawBox(l.x, 0.34f + bob, l.z, 0.32f, 0.52f, 0.32f, spin, 0.12f, 0.72f, 0.92f)
                drawBox(l.x, 0.63f + bob, l.z, 0.16f, 0.12f, 0.16f, spin, 0.88f, 0.92f, 0.96f)
                drawBox(l.x, 0.36f + bob, l.z, 0.34f, 0.10f, 0.34f, spin, 0.06f, 0.40f, 0.62f)
            }
            LootKind.HERBS -> {
                drawBox(l.x, 0.36f + bob, l.z, 0.56f, 0.18f, 0.18f, spin, 0.16f, 0.92f, 0.48f)
                drawBox(l.x, 0.36f + bob, l.z, 0.18f, 0.56f, 0.18f, spin, 0.16f, 0.92f, 0.48f)
            }
            LootKind.SCRAP -> {
                drawBox(l.x, 0.32f + bob, l.z, 0.54f, 0.28f, 0.40f, spin, 0.55f, 0.58f, 0.62f)
                drawBox(l.x, 0.48f + bob, l.z, 0.32f, 0.16f, 0.26f, spin + 35f, 0.78f, 0.54f, 0.24f)
            }
            LootKind.GUNPOWDER -> {
                drawBox(l.x, 0.36f + bob, l.z, 0.44f, 0.52f, 0.44f, spin, 0.82f, 0.26f, 0.20f)
                drawBox(l.x, 0.64f + bob, l.z, 0.24f, 0.10f, 0.24f, spin, 0.96f, 0.74f, 0.18f)
            }
            LootKind.ELECTRONICS, LootKind.RARE_PARTS -> {
                drawBox(l.x, 0.38f + bob, l.z, 0.34f, 0.58f, 0.34f, spin, 0.14f, 0.86f, 0.96f)
                drawBox(l.x, 0.38f + bob, l.z, 0.52f, 0.16f, 0.16f, spin + 45f, 0.98f, 0.78f, 0.18f)
            }
        }
        if (l.isPlayerDropped && l.kind != LootKind.TREASURE_CHEST) {
            GLES20.glUniform1f(uEmissiveMode, 1f)
            bindTexture(textures.whiteTex)
            val ready = l.pickupCooldown <= 0f
            val r = if (ready) 0.14f else 0.98f
            val g = if (ready) 0.92f else 0.72f
            val b = if (ready) 1.0f else 0.18f
            drawBeaconRing(l.x, 0.05f, l.z, 1.05f + bob * 0.35f, r, g, b)
            GLES20.glUniform1f(uEmissiveMode, 0f)
        }
    }

    private fun ensureChunkLoaded(zone: ZoneId, tier: GraphicsTier) {
        val existing = loadedChunks[zone]
        if (existing == null || existing.detailTier != tier) {
            val (meshes, obs) = PrimitiveMeshes.buildZoneChunkMesh(zone, tier)
            loadedChunks[zone] = meshes
            sim.setZoneObstacles(zone, obs)
        }
        val details = loadedDetailMeshes[zone]
        if (details == null || details.tier != tier) {
            val built = WorldDetailsAndNatureBuilder.getOrCreate(zone, tier)
            loadedDetailMeshes[zone] = built
            sim.setWorldDetailObstacles(zone, built.extraObstacles)
        }
        if (loadedWaterMeshes[zone] == null) {
            loadedWaterMeshes[zone] = EnvironmentWeatherSystem.buildWaterMesh(zone)
        }
    }

    private fun drawWorldDetailsAndNature(zone: ZoneId, tier: GraphicsTier, weatherState: WeatherState) {
        val details = loadedDetailMeshes[zone] ?: return
        val useNorm = tier != GraphicsTier.SMOOTH && !sim.performanceMode
        val spec = if (sim.effectiveSpecularAndRim()) 0.42f else 0f
        val refl = if (sim.effectiveReflections()) 0.26f else 0f
        Matrix.setIdentityM(modelMatrix, 0)
        GLES20.glUniform1f(uEmissiveMode, 0f)
        GLES20.glUniform1f(uRimStrength, 0f)

        if (details.mountainRing.vertexCount > 0) {
            bindPbrPair(textures.pair("concrete"), false)
            GLES20.glUniform1f(uSpecStrength, 0f)
            GLES20.glUniform1f(uReflectStrength, 0f)
            drawMesh(details.mountainRing, 1f, 1f, 1f)
        }
        if (details.roadDetails.vertexCount > 0) {
            bindPbrPair(textures.pair("cracked_asphalt"), useNorm)
            GLES20.glUniform1f(uSpecStrength, (0.52f + weatherState.wetness * 0.45f) * spec)
            GLES20.glUniform1f(uReflectStrength, refl * (0.35f + weatherState.wetness * 0.48f))
            drawMesh(details.roadDetails, 1f, 1f, 1f)
        }
        if (details.concreteProps.vertexCount > 0) {
            bindPbrPair(textures.pair("concrete"), useNorm)
            GLES20.glUniform1f(uSpecStrength, 0.14f * spec)
            GLES20.glUniform1f(uReflectStrength, 0f)
            drawMesh(details.concreteProps, 1f, 1f, 1f)
        }
        if (details.metalProps.vertexCount > 0) {
            bindPbrPair(textures.pair("metal_rusted"), useNorm)
            GLES20.glUniform1f(uSpecStrength, 1.05f * spec)
            GLES20.glUniform1f(uReflectStrength, refl * 0.85f)
            drawMesh(details.metalProps, 1f, 1f, 1f)
        }
        if (details.desertProps.vertexCount > 0) {
            bindPbrPair(textures.pair("desert_ripple"), useNorm)
            GLES20.glUniform1f(uSpecStrength, 0.10f * spec)
            GLES20.glUniform1f(uReflectStrength, 0f)
            drawMesh(details.desertProps, 1f, 1f, 1f)
        }
        if (details.barkProps.vertexCount > 0) {
            bindPbrPair(textures.pair("bark"), useNorm)
            GLES20.glUniform1f(uSpecStrength, 0f)
            GLES20.glUniform1f(uReflectStrength, 0f)
            drawMesh(details.barkProps, 1f, 1f, 1f)
        }
        if (details.foliageSway.vertexCount > 0) {
            bindPbrPair(textures.pair("foliage"), useNorm)
            if (uWindStrength >= 0) GLES20.glUniform1f(uWindStrength, weatherState.windStrength)
            GLES20.glUniform1f(uSpecStrength, 0.12f * spec)
            drawMesh(details.foliageSway, 1f, 1f, 1f)
            if (uWindStrength >= 0) GLES20.glUniform1f(uWindStrength, 0f)
        }
        if (details.emissiveLamps.vertexCount > 0) {
            bindTexture(textures.whiteTex)
            GLES20.glUniform1f(uEmissiveMode, 1f)
            drawMesh(details.emissiveLamps, 1f, 1f, 1f)
            GLES20.glUniform1f(uEmissiveMode, 0f)
        }
    }

    private fun drawEnterableBuildings(zone: ZoneId, tier: GraphicsTier, lampIntensity: Float) {
        val data = EnterableBuildingSystem.getOrCreate(zone, tier)
        val useNorm = tier != GraphicsTier.SMOOTH && !sim.performanceMode
        val spec = if (sim.effectiveSpecularAndRim()) 0.36f else 0f
        val playerInside = EnterableBuildingSystem.isInsideBuilding(zone, sim.playerX, sim.playerZ, sim.playerY)
        val m = data.meshes

        Matrix.setIdentityM(modelMatrix, 0)
        GLES20.glUniform1f(uEmissiveMode, 0f)
        GLES20.glUniform1f(uRimStrength, 0f)

        if (m.concrete.vertexCount > 0) {
            bindPbrPair(textures.pair("concrete"), useNorm)
            GLES20.glUniform1f(uSpecStrength, 0.16f * spec)
            drawMesh(m.concrete, 1f, 1f, 1f)
        }
        if (m.brick.vertexCount > 0) {
            bindPbrPair(textures.pair("brick_wall"), useNorm)
            GLES20.glUniform1f(uSpecStrength, 0.10f * spec)
            drawMesh(m.brick, 1f, 1f, 1f)
        }
        if (m.plaster.vertexCount > 0) {
            bindPbrPair(textures.pair("plaster_wall"), useNorm)
            GLES20.glUniform1f(uSpecStrength, 0.08f * spec)
            drawMesh(m.plaster, 1f, 1f, 1f)
        }
        if (m.wood.vertexCount > 0) {
            bindPbrPair(textures.pair("wood_floor"), useNorm)
            GLES20.glUniform1f(uSpecStrength, 0.24f * spec)
            drawMesh(m.wood, 1f, 1f, 1f)
        }
        if (m.metal.vertexCount > 0) {
            bindPbrPair(textures.pair("metal_rusted"), useNorm)
            GLES20.glUniform1f(uSpecStrength, 0.92f * spec)
            drawMesh(m.metal, 1f, 1f, 1f)
        }
        // Smoothly fade exterior roof alpha when player enters/exits buildings
        val effRoofAlpha = if (playerInside != null) roofAlpha else 1f
        if (effRoofAlpha > 0.03f && m.roof.vertexCount > 0) {
            bindPbrPair(textures.pair("concrete"), useNorm)
            GLES20.glUniform1f(uSpecStrength, 0.14f * spec)
            if (effRoofAlpha < 0.99f) {
                GLES20.glEnable(GLES20.GL_BLEND)
                GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
                GLES20.glUniform1f(uAlpha, effRoofAlpha)
                drawMesh(m.roof, 1f, 1f, 1f)
                GLES20.glUniform1f(uAlpha, 1f)
                GLES20.glDisable(GLES20.GL_BLEND)
            } else {
                drawMesh(m.roof, 1f, 1f, 1f)
            }
        }
        if (m.glass.vertexCount > 0) {
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            bindTexture(textures.whiteTex)
            GLES20.glUniform1f(uAlpha, 0.42f)
            GLES20.glUniform1f(uSpecStrength, 1.1f * spec)
            drawMesh(m.glass, 1f, 1f, 1f)
            GLES20.glUniform1f(uAlpha, 1f)
            GLES20.glDisable(GLES20.GL_BLEND)
        }
        if (m.emissive.vertexCount > 0) {
            bindTexture(textures.whiteTex)
            GLES20.glUniform1f(uEmissiveMode, 1f)
            val glow = (0.70f + lampIntensity * 0.42f).coerceIn(0.65f, 1.25f)
            drawMesh(m.emissive, glow, glow, glow)
            GLES20.glUniform1f(uEmissiveMode, 0f)
        }

        // Animated hinged doors + subtle glow indicator on unlooted indoor containers
        for (b in data.buildings) {
            for (d in b.doors) {
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, d.hingeX, d.hingeY, d.hingeZ)
                Matrix.rotateM(modelMatrix, 0, d.currentYawDeg, 0f, 1f, 0f)
                Matrix.scaleM(modelMatrix, 0, d.width, d.height, 1f)
                bindPbrPair(textures.pair(if (d.isMetal) "metal_rusted" else "wood_floor"), useNorm)
                drawMesh(if (d.isMetal) m.doorMetalMesh else m.doorWoodMesh, 1f, 1f, 1f)
            }
            for (c in b.containers) {
                if (!c.looted) {
                    val bob = sin(animTime * 3.8f + c.x) * 0.08f
                    GLES20.glUniform1f(uEmissiveMode, 1f)
                    bindTexture(textures.whiteTex)
                    drawBox(c.x, c.y + 1.55f + bob, c.z, 0.22f, 0.22f, 0.22f, animTime * 75f, 1.0f, 0.84f, 0.22f)
                    GLES20.glUniform1f(uEmissiveMode, 0f)
                }
            }
        }
    }

    private fun drawZoneWater(zone: ZoneId, tier: GraphicsTier) {
        val waterMesh = loadedWaterMeshes[zone] ?: return
        if (waterMesh.vertexCount <= 0) return
        val wPair = textures.pair("water_ripple")
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDepthMask(false)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, if (wPair.normal != 0) wPair.normal else textures.flatNormalTex)
        if (uNormalTex >= 0) GLES20.glUniform1i(uNormalTex, 1)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        bindTexture(if (wPair.albedo != 0) wPair.albedo else textures.whiteTex)
        if (uWaterMode >= 0) GLES20.glUniform1f(uWaterMode, 1f)
        Matrix.setIdentityM(modelMatrix, 0)
        drawMesh(waterMesh, 1f, 1f, 1f)
        if (uWaterMode >= 0) GLES20.glUniform1f(uWaterMode, 0f)
        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun bindTexture(texId: Int) {
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, if (texId != 0) texId else textures.whiteTex)
        if (uTex >= 0) GLES20.glUniform1i(uTex, 0)
        if (uUseNormalMap >= 0) GLES20.glUniform1f(uUseNormalMap, 0f)
        if (uUseOrmMap >= 0) GLES20.glUniform1f(uUseOrmMap, 0f)
        if (uTexDetailMode >= 0) GLES20.glUniform1f(uTexDetailMode, 0f)
    }

    private fun bindPbrPair(
        pair: PbrTexPair,
        useNormal: Boolean,
        detailStrength: Float = PbrShadingMath.DETAIL_STRENGTH_WORLD
    ) {
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        val safeAlbedo = if (pair.albedo != 0) pair.albedo else textures.neutralFallbackTex.takeIf { it != 0 } ?: textures.whiteTex
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, safeAlbedo)
        if (uTex >= 0) GLES20.glUniform1i(uTex, 0)
        if (uTexDetailMode >= 0) GLES20.glUniform1f(uTexDetailMode, 1f)
        if (uTexAvgLum >= 0) GLES20.glUniform1f(uTexAvgLum, pair.avgLum.coerceAtLeast(PbrShadingMath.MIN_SAFE_AVG_LUM))
        if (uTexStrength >= 0) GLES20.glUniform1f(uTexStrength, detailStrength.coerceIn(0f, 1f))
        if (useNormal && pair.normal != 0) {
            GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, pair.normal)
            if (uNormalTex >= 0) GLES20.glUniform1i(uNormalTex, 1)
            if (uUseNormalMap >= 0) GLES20.glUniform1f(uUseNormalMap, 1f)
        } else {
            if (uUseNormalMap >= 0) GLES20.glUniform1f(uUseNormalMap, 0f)
        }
        if (pair.orm != 0) {
            GLES20.glActiveTexture(GLES20.GL_TEXTURE2)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, pair.orm)
            if (uOrmTex >= 0) GLES20.glUniform1i(uOrmTex, 2)
            if (uUseOrmMap >= 0) GLES20.glUniform1f(uUseOrmMap, 1f)
        } else {
            if (uUseOrmMap >= 0) GLES20.glUniform1f(uUseOrmMap, 0f)
        }
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
    }

    private fun drawGlbPartAroundPivot(
        part: ParsedGlbPart,
        x: Float, y: Float, z: Float,
        yaw: Float, pitch: Float, roll: Float, scale: Float,
        pivX: Float, pivY: Float, pivZ: Float,
        r: Float, g: Float, b: Float,
        extraYawDeg: Float = 0f
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.rotateM(modelMatrix, 0, yaw, 0f, 1f, 0f)
        if (roll != 0f) Matrix.rotateM(modelMatrix, 0, roll, 0f, 0f, 1f)
        if (scale != 1f) Matrix.scaleM(modelMatrix, 0, scale, scale, scale)
        Matrix.translateM(modelMatrix, 0, pivX, pivY, pivZ)
        if (extraYawDeg != 0f) Matrix.rotateM(modelMatrix, 0, extraYawDeg, 0f, 1f, 0f)
        if (pitch != 0f) Matrix.rotateM(modelMatrix, 0, pitch, 1f, 0f, 0f)
        Matrix.translateM(modelMatrix, 0, -pivX, -pivY, -pivZ)
        drawMesh(part.mesh, r, g, b)
    }

    private fun drawMeshAt(
        mesh: SimpleMesh, x: Float, y: Float, z: Float,
        yaw: Float, pitch: Float, roll: Float, scale: Float,
        r: Float, g: Float, b: Float
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.rotateM(modelMatrix, 0, yaw, 0f, 1f, 0f)
        if (pitch != 0f) Matrix.rotateM(modelMatrix, 0, pitch, 1f, 0f, 0f)
        if (roll != 0f) Matrix.rotateM(modelMatrix, 0, roll, 0f, 0f, 1f)
        if (scale != 1f) Matrix.scaleM(modelMatrix, 0, scale, scale, scale)
        drawMesh(mesh, r, g, b)
    }

    private fun drawMeshAt(mesh: SimpleMesh, x: Float, y: Float, z: Float, yaw: Float, pitch: Float, scale: Float, r: Float, g: Float, b: Float) {
        drawMeshAt(mesh, x, y, z, yaw, pitch, 0f, scale, r, g, b)
    }

    private fun drawPartAt(
        mesh: SimpleMesh, px: Float, py: Float, pz: Float,
        yaw: Float, pitch: Float, scale: Float, r: Float, g: Float, b: Float,
        extraYawDeg: Float = 0f
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, px, py, pz)
        Matrix.rotateM(modelMatrix, 0, yaw + extraYawDeg, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, pitch, 1f, 0f, 0f)
        if (scale != 1f) Matrix.scaleM(modelMatrix, 0, scale, scale, scale)
        drawMesh(mesh, r, g, b)
    }

    private fun drawBox(x: Float, y: Float, z: Float, sx: Float, sy: Float, sz: Float, yawDeg: Float, r: Float, g: Float, b: Float) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        drawMesh(PrimitiveMeshes.unitBox, r, g, b)
    }

    private fun drawBeaconRing(x: Float, y: Float, z: Float, scale: Float, r: Float, g: Float, b: Float) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.scaleM(modelMatrix, 0, scale, 1f, scale)
        drawMesh(PrimitiveMeshes.beaconRing, r, g, b)
    }

    private fun drawShadowMesh(mesh: SimpleMesh) {
        if (mesh.vertexCount <= 0 || sPos < 0 || sMvp < 0) return
        Matrix.multiplyMM(mvpMatrix, 0, lightVpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(sMvp, 1, false, mvpMatrix, 0)
        val stride = SimpleMesh.STRIDE_BYTES
        val vbo = mesh.ensureUploaded(glContextEpoch)
        if (vbo != 0) {
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo)
            GLES20.glEnableVertexAttribArray(sPos)
            GLES20.glVertexAttribPointer(sPos, 3, GLES20.GL_FLOAT, false, stride, 0)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        } else {
            val buf = mesh.vertexBuffer
            buf.position(0)
            GLES20.glEnableVertexAttribArray(sPos)
            GLES20.glVertexAttribPointer(sPos, 3, GLES20.GL_FLOAT, false, stride, buf)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
        }
    }

    private fun drawMesh(mesh: SimpleMesh, r: Float, g: Float, b: Float) {
        if (mesh.vertexCount <= 0) return
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
        GLES20.glUniform3f(uTint, r, g, b)

        val stride = SimpleMesh.STRIDE_BYTES
        val vbo = mesh.ensureUploaded(glContextEpoch)
        if (vbo != 0) {
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo)
            GLES20.glEnableVertexAttribArray(aPos)
            GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, stride, 0)
            GLES20.glEnableVertexAttribArray(aNorm)
            GLES20.glVertexAttribPointer(aNorm, 3, GLES20.GL_FLOAT, false, stride, 12)
            GLES20.glEnableVertexAttribArray(aUv)
            GLES20.glVertexAttribPointer(aUv, 2, GLES20.GL_FLOAT, false, stride, 24)
            GLES20.glEnableVertexAttribArray(aCol)
            GLES20.glVertexAttribPointer(aCol, 3, GLES20.GL_FLOAT, false, stride, 32)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        } else {
            val buf = mesh.vertexBuffer
            buf.position(0)
            GLES20.glEnableVertexAttribArray(aPos)
            GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, stride, buf)

            buf.position(3)
            GLES20.glEnableVertexAttribArray(aNorm)
            GLES20.glVertexAttribPointer(aNorm, 3, GLES20.GL_FLOAT, false, stride, buf)

            buf.position(6)
            GLES20.glEnableVertexAttribArray(aUv)
            GLES20.glVertexAttribPointer(aUv, 2, GLES20.GL_FLOAT, false, stride, buf)

            buf.position(8)
            GLES20.glEnableVertexAttribArray(aCol)
            GLES20.glVertexAttribPointer(aCol, 3, GLES20.GL_FLOAT, false, stride, buf)

            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
        }
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            val log = GLES20.glGetShaderInfoLog(shader)
            CrashDiagnostics.recordError("GL_SHADER_COMPILE", IllegalStateException(log), "type=$type")
            GLES20.glDeleteShader(shader)
            return 0
        }
        return shader
    }

    private fun linkProgram(vertSrc: String, fragSrc: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertSrc)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragSrc)
        if (vs == 0 || fs == 0) return 0
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vs)
        GLES20.glAttachShader(prog, fs)
        GLES20.glLinkProgram(prog)
        val status = IntArray(1)
        GLES20.glGetProgramiv(prog, GLES20.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            val log = GLES20.glGetProgramInfoLog(prog)
            CrashDiagnostics.recordError("GL_PROGRAM_LINK", IllegalStateException(log))
            GLES20.glDeleteProgram(prog)
            return 0
        }
        return prog
    }
}
