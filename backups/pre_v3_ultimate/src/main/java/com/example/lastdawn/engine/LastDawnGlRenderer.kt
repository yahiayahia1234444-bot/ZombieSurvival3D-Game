package com.example.lastdawn.engine

import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.engine.CharacterBackProp
import com.example.engine.CharacterDetailSpec
import com.example.engine.CharacterHeadgear
import com.example.engine.CharacterMeshLibrary
import com.example.engine.CharacterRigAndWeaponAttachment
import com.example.engine.GlbModelLoader
import com.example.engine.Math3D
import com.example.engine.MeshBuilder
import com.example.engine.ParsedGlbPart
import com.example.engine.ProceduralTextures
import com.example.engine.SimpleMesh
import com.example.engine.WeaponMeshLibrary
import com.example.game.model.BackpackTier
import com.example.game.model.BundledGlbCatalog
import com.example.game.model.GraphicsTier
import com.example.lastdawn.model.BuildingKind
import com.example.lastdawn.model.CityParkedCar
import com.example.lastdawn.model.CitySceneryBuilding
import com.example.lastdawn.model.CityTrafficLight
import com.example.lastdawn.model.DoorLockType
import com.example.lastdawn.model.EnterableBuildingDef
import com.example.lastdawn.model.LastDawnStoryCatalog
import com.example.lastdawn.model.LastDawnSurvivalCatalog
import com.example.lastdawn.model.LastDawnVehicleKind
import com.example.lastdawn.model.LastDawnWeaponBridge
import com.example.lastdawn.model.LastDawnWeather
import com.example.lastdawn.model.LastDawnWorldBounds
import com.example.lastdawn.model.LastDawnWorldCatalog
import com.example.lastdawn.model.LastDawnZombieType
import com.example.lastdawn.model.QuestStatus
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Upgraded OpenGL ES 2.0 renderer for THE LAST DAWN – OPEN WORLD SURVIVAL (v2.7.0).
 * Features:
 * - Procedural golden-sunset Sky Dome with sun halo & drifting cloud layers
 * - Filmic ACES-inspired tone mapping, hemisphere ambient, Blinn-Phong specular, rim lighting, active normal maps
 * - Heroic Over-the-Shoulder TPS camera with ADS zoom, 3 angles & live recoil kick
 * - Soft radial alpha-blended billboards (uSoftDisc) for smoke, fire, explosions, light pools & ground halos (no cubes!)
 * - Articulated limb swing animation on bundled .glb characters & zombies with neutral tint
 * - Multi-part architecture (windows, parapets, AC units, hospital cross, police beacon, water tower)
 * - Sidewalks, road centerlines, crosswalks, streetlights with ground pools, detailed vehicles incl. yellow Evac Bus
 * - 3 explicit quality presets: LOW / MEDIUM / HIGH
 */
class LastDawnGlRenderer(
    private val context: Context,
    private val simulation: LastDawnSimulation,
    private val onHudSnapshot: (LastDawnHudSnapshot) -> Unit
) : GLSurfaceView.Renderer {

    @Volatile var graphicsTier: GraphicsTier = GraphicsTier.STANDARD
    @Volatile var dayNightEnabled: Boolean = true
    @Volatile var cameraPitchDeg: Float = 11f

    private var program = 0
    private var aPos = 0
    private var aNormal = 0
    private var aUv = 0
    private var aColor = 0
    private var uMvp = 0
    private var uModel = 0
    private var uTex = 0
    private var uNormalTex = 0
    private var uUseNormal = 0
    private var uTint = 0
    private var uLightDir = 0
    private var uLightColor = 0
    private var uSkyColor = 0
    private var uGroundColor = 0
    private var uAmbient = 0
    private var uFogColor = 0
    private var uFogDensity = 0
    private var uEmissive = 0
    private var uCamPos = 0
    private var uRoughness = 0
    private var uMetallic = 0
    private var uAo = 0
    private var uAlpha = 0
    private var uSoftDisc = 0
    private var uRimStrength = 0
    private var uSpecStrength = 0
    private var uToneMap = 0

    private val textures = ProceduralTextures()
    private val glbCache = HashMap<String, GlbModelLoader.LoadedGlbAsset?>()

    // Core reusable procedural meshes
    private lateinit var unitBox: SimpleMesh
    private lateinit var unitGround: SimpleMesh
    private lateinit var flatQuadY: SimpleMesh
    private lateinit var billboardQuad: SimpleMesh
    private lateinit var wheelMesh: SimpleMesh
    private lateinit var treeTrunk: SimpleMesh
    private lateinit var treeCanopy: SimpleMesh
    private lateinit var pineCanopy: SimpleMesh
    private lateinit var shadowDisc: SimpleMesh
    private lateinit var skyDome: SimpleMesh
    private lateinit var beaconPillar: SimpleMesh

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    private var lastFrameNs = System.nanoTime()
    private var hudAccum = 0f
    private var fpsAccumTime = 0f
    private var fpsAccumFrames = 0
    private var elapsed = 0f
    private var surfaceAspect = 1.77f
    private var curCamX = 0f
    private var curCamY = 2.5f
    private var curCamZ = 4.5f
    private var allowNormalMaps = true
    private var allowSpecRim = true
    private var activeDrawDist = 170f
    private var activePropCap = 85

    // Smooth camera state
    private var smoothDist = 5.4f
    private var smoothRight = 0.56f
    private var smoothCamH = 2.0f
    private var smoothAimBlend = 0f
    private var smoothFov = 60f
    private val glbGroundOffsetCache = HashMap<String, Float>()

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        program = buildShaderProgram(VERT_SHADER, FRAG_SHADER)
        aPos = GLES20.glGetAttribLocation(program, "aPos")
        aNormal = GLES20.glGetAttribLocation(program, "aNormal")
        aUv = GLES20.glGetAttribLocation(program, "aUv")
        aColor = GLES20.glGetAttribLocation(program, "aColor")
        uMvp = GLES20.glGetUniformLocation(program, "uMvp")
        uModel = GLES20.glGetUniformLocation(program, "uModel")
        uTex = GLES20.glGetUniformLocation(program, "uTex")
        uNormalTex = GLES20.glGetUniformLocation(program, "uNormalTex")
        uUseNormal = GLES20.glGetUniformLocation(program, "uUseNormal")
        uTint = GLES20.glGetUniformLocation(program, "uTint")
        uLightDir = GLES20.glGetUniformLocation(program, "uLightDir")
        uLightColor = GLES20.glGetUniformLocation(program, "uLightColor")
        uSkyColor = GLES20.glGetUniformLocation(program, "uSkyColor")
        uGroundColor = GLES20.glGetUniformLocation(program, "uGroundColor")
        uAmbient = GLES20.glGetUniformLocation(program, "uAmbient")
        uFogColor = GLES20.glGetUniformLocation(program, "uFogColor")
        uFogDensity = GLES20.glGetUniformLocation(program, "uFogDensity")
        uEmissive = GLES20.glGetUniformLocation(program, "uEmissive")
        uCamPos = GLES20.glGetUniformLocation(program, "uCamPos")
        uRoughness = GLES20.glGetUniformLocation(program, "uRoughness")
        uMetallic = GLES20.glGetUniformLocation(program, "uMetallic")
        uAo = GLES20.glGetUniformLocation(program, "uAo")
        uAlpha = GLES20.glGetUniformLocation(program, "uAlpha")
        uSoftDisc = GLES20.glGetUniformLocation(program, "uSoftDisc")
        uRimStrength = GLES20.glGetUniformLocation(program, "uRimStrength")
        uSpecStrength = GLES20.glGetUniformLocation(program, "uSpecStrength")
        uToneMap = GLES20.glGetUniformLocation(program, "uToneMap")

        textures.ensureBuilt(graphicsTier.textureSize.coerceAtMost(512), graphicsTier.useMipmaps, context)
        buildCoreMeshes()
        preloadGlbAssets()
        lastFrameNs = System.nanoTime()
    }

    private fun buildCoreMeshes() {
        unitBox = MeshBuilder(128).apply {
            addBox(0f, 0.5f, 0f, 1f, 1f, 1f, 1f, 1f, 1f, uvScale = 0.72f, topTint = 1.06f, sideTint = 0.90f)
        }.build()
        unitGround = MeshBuilder(128).apply {
            addTiledGround(0f, 0f, 0f, 360f, 360f, 44f, 44f, 1f, 1f, 1f)
        }.build()
        flatQuadY = MeshBuilder(64).apply {
            addQuad(
                -0.5f, 0f, -0.5f, 0f, 0f,
                0.5f, 0f, -0.5f, 1f, 0f,
                0.5f, 0f, 0.5f, 1f, 1f,
                -0.5f, 0f, 0.5f, 0f, 1f,
                0f, 1f, 0f, 1f, 1f, 1f
            )
        }.build()
        billboardQuad = MeshBuilder(64).apply {
            addQuad(
                -0.5f, -0.5f, 0f, 0f, 1f,
                0.5f, -0.5f, 0f, 1f, 1f,
                0.5f, 0.5f, 0f, 1f, 0f,
                -0.5f, 0.5f, 0f, 0f, 0f,
                0f, 0f, 1f, 1f, 1f, 1f
            )
        }.build()
        wheelMesh = MeshBuilder(192).apply {
            // Rounded octagonal tire standing upright (we rotate 90° around Z when drawing)
            addTaperedCylinderY(0f, -0.5f, 0f, 0.5f, 0.5f, 1.0f, 10, 1f, 1f, 1f)
        }.build()
        treeTrunk = MeshBuilder(128).apply {
            addTaperedCylinderY(0f, 0f, 0f, 0.34f, 0.20f, 3.6f, 8, 1f, 1f, 1f)
        }.build()
        treeCanopy = MeshBuilder(256).apply {
            addEllipsoid(0f, 4.6f, 0f, 2.4f, 2.0f, 2.4f, 10, 7, 1f, 1f, 1f)
        }.build()
        pineCanopy = MeshBuilder(256).apply {
            addPyramid(0f, 2.1f, 0f, 2.1f, 2.8f, 6, 1f, 1f, 1f)
            addPyramid(0f, 3.9f, 0f, 1.6f, 2.6f, 6, 1f, 1f, 1f)
            addPyramid(0f, 5.5f, 0f, 1.05f, 2.1f, 6, 1f, 1f, 1f)
        }.build()
        shadowDisc = MeshBuilder(64).apply {
            addQuad(-0.7f, 0.03f, -0.7f, 0f, 0f, 0.7f, 0.03f, -0.7f, 1f, 0f, 0.7f, 0.03f, 0.7f, 1f, 1f, -0.7f, 0.03f, 0.7f, 0f, 1f, 0f, 1f, 0f, 1f, 1f, 1f)
        }.build()
        beaconPillar = MeshBuilder(64).apply {
            addTaperedCylinderY(0f, 0f, 0f, 0.28f, 0.06f, 8.5f, 6, 1f, 1f, 1f)
        }.build()
        skyDome = buildSunsetSkyDome(radius = 220f)
    }

    /** Procedural multi-band sky hemisphere (deep twilight zenith -> lavender mid -> glowing coral/gold horizon). */
    private fun buildSunsetSkyDome(radius: Float): SimpleMesh {
        val mb = MeshBuilder(2048)
        val rings = 8
        val slices = 16
        for (r in 0 until rings) {
            val phi0 = (r.toFloat() / rings) * (PI.toFloat() * 0.56f) - 0.08f
            val phi1 = ((r + 1).toFloat() / rings) * (PI.toFloat() * 0.56f) - 0.08f
            val y0 = sin(phi0) * radius
            val y1 = sin(phi1) * radius
            val rr0 = cos(phi0) * radius
            val rr1 = cos(phi1) * radius

            val t0 = (r.toFloat() / rings).coerceIn(0f, 1f)
            val t1 = ((r + 1).toFloat() / rings).coerceIn(0f, 1f)
            val c0 = skyBandColor(t0)
            val c1 = skyBandColor(t1)

            for (s in 0 until slices) {
                val th0 = (s.toFloat() / slices) * (PI.toFloat() * 2f)
                val th1 = ((s + 1).toFloat() / slices) * (PI.toFloat() * 2f)
                val x00 = cos(th0) * rr0; val z00 = sin(th0) * rr0
                val x01 = cos(th1) * rr0; val z01 = sin(th1) * rr0
                val x11 = cos(th1) * rr1; val z11 = sin(th1) * rr1
                val x10 = cos(th0) * rr1; val z10 = sin(th0) * rr1
                mb.vertex(x00, y0, z00, 0f, -1f, 0f, 0f, t0, c0[0], c0[1], c0[2])
                mb.vertex(x10, y1, z10, 0f, -1f, 0f, 0f, t1, c1[0], c1[1], c1[2])
                mb.vertex(x11, y1, z11, 0f, -1f, 0f, 1f, t1, c1[0], c1[1], c1[2])

                mb.vertex(x00, y0, z00, 0f, -1f, 0f, 0f, t0, c0[0], c0[1], c0[2])
                mb.vertex(x11, y1, z11, 0f, -1f, 0f, 1f, t1, c1[0], c1[1], c1[2])
                mb.vertex(x01, y0, z01, 0f, -1f, 0f, 1f, t0, c0[0], c0[1], c0[2])
            }
        }
        return mb.build()
    }

    private fun skyBandColor(t: Float): FloatArray {
        // 0 = golden coral horizon, 0.35 = warm peach/lavender dusk, 1.0 = deep twilight blue zenith
        return when {
            t < 0.25f -> {
                val k = t / 0.25f
                floatArrayOf(
                    lerp(1.00f, 0.96f, k),
                    lerp(0.62f, 0.54f, k),
                    lerp(0.32f, 0.44f, k)
                )
            }
            t < 0.62f -> {
                val k = (t - 0.25f) / 0.37f
                floatArrayOf(
                    lerp(0.96f, 0.36f, k),
                    lerp(0.54f, 0.40f, k),
                    lerp(0.44f, 0.68f, k)
                )
            }
            else -> {
                val k = (t - 0.62f) / 0.38f
                floatArrayOf(
                    lerp(0.36f, 0.14f, k),
                    lerp(0.40f, 0.24f, k),
                    lerp(0.68f, 0.52f, k)
                )
            }
        }
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t.coerceIn(0f, 1f)

    private fun preloadGlbAssets() {
        val list = listOf(
            "survivor_male_tactical.glb",
            "survivor_female_ranger.glb",
            "survivor_medic_field.glb",
            "survivor_desert_raider.glb",
            "survivor_heavy_juggernaut.glb",
            "zombie_walker.glb",
            "zombie_hazmat_runner.glb",
            "zombie_brute_giant.glb",
            "zombie_armored_guard.glb",
            "zombie_spitter_mutant.glb",
            "zombie_boss_tyrant.glb",
            "zombie_boss_colossus.glb",
            "wpn_pistol_red9.glb",
            "wpn_smg_mp5.glb",
            "wpn_shotgun_tactical.glb",
            "wpn_rifle_ak47.glb",
            "wpn_sniper_awm.glb",
            "wpn_plasma_rifle.glb",
            "wpn_heavy_bazooka.glb",
            "wpn_minigun_heavy.glb",
            "prop_treasure_chest.glb"
        )
        GlbModelLoader.clearCache()
        for (name in list) {
            glbCache[name] = GlbModelLoader.loadMultiFromAssets(context, name)
        }
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        surfaceAspect = width.toFloat() / height.coerceAtLeast(1).toFloat()
        Matrix.perspectiveM(projMatrix, 0, 58f, surfaceAspect, 0.22f, 290f)
    }

    private fun applyQualityPreset(preset: String) {
        when (preset.uppercase()) {
            "LOW" -> {
                allowNormalMaps = false
                allowSpecRim = false
                activeDrawDist = 115f
                activePropCap = 42
            }
            "HIGH" -> {
                allowNormalMaps = true
                allowSpecRim = true
                activeDrawDist = 230f
                activePropCap = 135
            }
            else -> {
                allowNormalMaps = true
                allowSpecRim = true
                activeDrawDist = 175f
                activePropCap = 85
            }
        }
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNs) / 1_000_000_000.0).toFloat().coerceIn(0.001f, 0.05f)
        lastFrameNs = now
        if (!simulation.isPaused) elapsed += dt

        // Rolling real FPS counter pushed into HUD snapshot
        fpsAccumTime += dt
        fpsAccumFrames++
        if (fpsAccumTime >= 0.35f) {
            simulation.fps = (fpsAccumFrames / fpsAccumTime).toInt().coerceIn(1, 120)
            fpsAccumTime = 0f
            fpsAccumFrames = 0
        }

        val snap = simulation.step(dt)
        hudAccum += dt
        if (hudAccum >= 0.09f) {
            hudAccum = 0f
            onHudSnapshot(snap)
        }

        val state = simulation.state
        applyQualityPreset(state.qualityPreset)
        val px = state.worldX
        val pz = state.worldZ
        val insideBldg = state.insideBuildingId?.let { LastDawnWorldCatalog.buildingById(it) }
        val reg = LastDawnWorldCatalog.regionAt(px, pz)
        val weather = simulation.weatherOverride ?: state.weather

        // Solar & golden sunset lighting curve
        val hour = if (dayNightEnabled) state.timeOfDayHours else 17.6f
        val sunElev = sin(((hour - 6f) / 12f) * PI).toFloat().coerceIn(-0.35f, 1.0f)
        val dayFactor = ((sunElev + 0.18f) / 1.18f).coerceIn(0f, 1f)
        val duskFactor = (1f - abs(sunElev - 0.14f) * 2.5f).coerceIn(0f, 1f)
        val stormFlash = if (weather == LastDawnWeather.STORM && sin(elapsed * 2.7f) > 0.992f) 0.55f else 0f

        val fogR: Float
        val fogG: Float
        val fogB: Float
        val fogDensity: Float
        if (insideBldg != null) {
            fogR = 0.09f; fogG = 0.10f; fogB = 0.13f
            fogDensity = 0.0085f
        } else {
            val overcast = if (weather == LastDawnWeather.RAIN || weather == LastDawnWeather.STORM) 0.72f else 1f
            // Warm golden-peach horizon haze (NOT flat grey pea soup!)
            fogR = ((0.46f + 0.36f * dayFactor + 0.24f * duskFactor) * overcast + stormFlash).coerceIn(0f, 1f)
            fogG = ((0.38f + 0.32f * dayFactor + 0.12f * duskFactor) * overcast + stormFlash).coerceIn(0f, 1f)
            fogB = ((0.42f + 0.24f * dayFactor - 0.06f * duskFactor) * overcast + stormFlash).coerceIn(0f, 1f)
            fogDensity = when (weather) {
                LastDawnWeather.FOG -> 0.0095f
                LastDawnWeather.STORM -> 0.0068f
                LastDawnWeather.RAIN -> 0.0052f
                LastDawnWeather.CLOUDY -> 0.0034f
                LastDawnWeather.CLEAR -> 0.0019f
            }
        }

        // Dynamic FOV tighten on ADS aim (matches classic Math3D camera)
        val aimTarget = if (simulation.isAiming && state.mountedVehicleId == null) 1f else 0f
        smoothAimBlend = lerp(smoothAimBlend, aimTarget, (dt * 11f).coerceIn(0f, 1f))
        val targetFov = lerp(60f, 42f, smoothAimBlend)
        smoothFov = lerp(smoothFov, targetFov, (dt * 10f).coerceIn(0f, 1f))
        Matrix.perspectiveM(projMatrix, 0, smoothFov, surfaceAspect, 0.22f, 290f)

        GLES20.glClearColor(fogR * 0.75f, fogG * 0.72f, fogB * 0.85f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        GLES20.glUseProgram(program)

        // Exact classic Math3D Over-the-Shoulder TPS Camera (crosshair ray == bullet trajectory!)
        val mounted = state.mountedVehicleId != null
        val classicYaw = LastDawnWeaponBridge.toClassicYawDeg(state.yaw)
        val kick = simulation.recoilKick
        val targetDist: Float
        val targetRight: Float
        when {
            mounted -> {
                targetDist = 7.6f
                targetRight = 0f
            }
            insideBldg != null -> {
                targetDist = 4.4f
                targetRight = 0.50f
            }
            state.cameraAngleMode == 1 -> {
                targetDist = 3.85f
                targetRight = 0.52f
            }
            state.cameraAngleMode == 2 -> {
                targetDist = 7.8f
                targetRight = 0.44f
            }
            else -> {
                targetDist = state.cameraDistance.coerceIn(4.6f, 6.4f)
                targetRight = 0.56f
            }
        }
        smoothDist = lerp(smoothDist, if (simulation.isAiming && !mounted) 3.45f else targetDist, (dt * 10f).coerceIn(0f, 1f))
        smoothRight = lerp(smoothRight, if (simulation.isAiming && !mounted) 0.48f else targetRight, (dt * 10f).coerceIn(0f, 1f))
        cameraPitchDeg = simulation.cameraPitchDeg

        if (mounted) {
            val yawRad = Math.toRadians(state.yaw.toDouble()).toFloat()
            val fwdX = sin(yawRad)
            val fwdZ = -cos(yawRad)
            curCamX = -fwdX * smoothDist
            curCamZ = -fwdZ * smoothDist
            curCamY = 3.45f
            Matrix.setLookAtM(viewMatrix, 0, curCamX, curCamY, curCamZ, fwdX * 14f, 1.35f, fwdZ * 14f, 0f, 1f, 0f)
        } else {
            val crouchEyeDrop = if (simulation.crouching) -0.34f else 0f
            val effectivePitch = (simulation.cameraPitchDeg + kick * 1.4f).coerceIn(-28f, 36f)
            val cam = Math3D.computeCameraEye(
                playerX = 0f,
                playerY = simulation.playerY + crouchEyeDrop,
                playerZ = 0f,
                yawDeg = classicYaw,
                pitchDeg = effectivePitch,
                aimBlend = smoothAimBlend,
                camDist = smoothDist + kick * 0.16f,
                shoulderOffset = smoothRight
            )
            curCamX = cam[0]
            curCamY = cam[1].coerceAtLeast(0.75f)
            curCamZ = cam[2]
            val lookX = curCamX + cam[3] * 18f
            val lookY = curCamY + cam[4] * 18f
            val lookZ = curCamZ + cam[5] * 18f
            Matrix.setLookAtM(viewMatrix, 0, curCamX, curCamY, curCamZ, lookX, lookY, lookZ, 0f, 1f, 0f)
        }
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        // Global Lighting Uniforms
        val sunDirX = 0.18f
        val sunDirY = (0.24f + sunElev * 0.58f).coerceAtLeast(0.18f)
        val sunDirZ = -0.92f
        val sunR = if (insideBldg != null) 0.96f else lerp(0.55f, 1.00f, dayFactor) + duskFactor * 0.24f
        val sunG = if (insideBldg != null) 0.90f else lerp(0.50f, 0.84f, dayFactor) - duskFactor * 0.06f
        val sunB = if (insideBldg != null) 0.82f else lerp(0.68f, 0.64f, dayFactor) - duskFactor * 0.14f
        val amb = if (insideBldg != null) 0.50f else (0.36f + dayFactor * 0.24f + stormFlash * 0.22f)

        GLES20.glUniform3f(uLightDir, sunDirX, sunDirY, sunDirZ)
        GLES20.glUniform3f(uLightColor, sunR.coerceIn(0f, 1.3f), sunG.coerceIn(0f, 1.2f), sunB.coerceIn(0f, 1.1f))
        GLES20.glUniform3f(uSkyColor, 0.42f + duskFactor * 0.25f, 0.48f + duskFactor * 0.08f, 0.78f - duskFactor * 0.12f)
        GLES20.glUniform3f(uGroundColor, 0.28f, 0.22f, 0.18f)
        GLES20.glUniform1f(uAmbient, amb)
        GLES20.glUniform3f(uFogColor, fogR, fogG, fogB)
        GLES20.glUniform1f(uFogDensity, fogDensity)
        GLES20.glUniform3f(uCamPos, curCamX, curCamY, curCamZ)
        GLES20.glUniform1f(uRimStrength, if (allowSpecRim) 0.45f else 0f)
        GLES20.glUniform1f(uSpecStrength, if (allowSpecRim) 0.48f else 0f)
        GLES20.glUniform1f(uToneMap, 1f)
        GLES20.glUniform1f(uAlpha, 1f)
        GLES20.glUniform1f(uSoftDisc, 0f)
        GLES20.glUniform1f(uAo, 1f)
        GLES20.glUniform1f(uRoughness, 0.65f)
        GLES20.glUniform1f(uMetallic, 0.08f)

        // 1) Draw procedural Sunset Sky Dome + Sun Halo + Cloud Bands (no depth write, no fog!)
        if (insideBldg == null) {
            renderSkyDomeAndClouds(dayFactor, duskFactor, weather, sunDirX, sunDirY, sunDirZ)
        }

        // 2) World Terrain / Dense City / Buildings / Roads / Vehicles / Interior
        if (insideBldg != null) {
            renderInterior(insideBldg, state.currentFloor, px, pz)
        } else {
            renderExterior(px, pz, reg.biome.pbrGround, reg.biome.pbrRoad, reg.biome.groundR, reg.biome.groundG, reg.biome.groundB, dayFactor, duskFactor)
        }

        // 3) Player's ACTUAL selected character + exact hand-socket weapon attachment (matches Classic Mode!)
        if (!mounted) {
            renderPlayerCharacter(px, pz, classicYaw, kick, dayFactor)
        }

        // 4) Companion (grounded, exact facing, neutral tint + emerald ring)
        state.activeCompanionId?.let { cid ->
            LastDawnStoryCatalog.companionById(cid)?.let { comp ->
                val cx = simulation.companionX - px
                val cz = simulation.companionZ - pz
                if (hypot(cx, cz) < activeDrawDist) {
                    val compYaw = LastDawnWeaponBridge.toClassicYawDeg(simulation.companionYaw)
                    drawGroundRing(cx, cz, 1.3f, 0.14f, 0.92f, 0.62f, 0.55f)
                    drawGlbArticulated(comp.glbAsset, cx, 0f, cz, compYaw, 0.98f, 1f, 1f, 1f, 0f)
                }
            }
        }

        // 5) Zombies (grounded, exact classic facing, articulated shambling arms/legs)
        val curIn = state.insideBuildingId
        val curFloor = state.currentFloor
        for (z in simulation.zombies) {
            if (z.insideBuildingId != curIn || z.floor != curFloor) continue
            val rx = z.x - px
            val rz = z.z - pz
            if (hypot(rx, rz) > activeDrawDist) continue
            val sway = abs(sin(z.animPhase)) * 0.045f
            val swing = sin(z.animPhase) * 28f
            val zYaw = LastDawnWeaponBridge.toClassicYawDeg(z.yaw)
            val r = if (z.type == LastDawnZombieType.MUTANT) 0.72f else if (z.type.isBoss) 1.08f else 0.98f
            val g = if (z.type == LastDawnZombieType.MUTANT) 1.04f else if (z.type.isBoss) 0.76f else 0.96f
            val b = if (z.type.isBoss) 0.72f else 0.92f
            drawGlbArticulated(z.type.glbAsset, rx, sway, rz, zYaw, z.type.scale, r, g, b, swing, isZombie = true)
            if (z.type.isBoss && z.bossPhase >= 2) {
                val pulse = 2.4f + sin(elapsed * 6f) * 0.35f
                if (z.bossPhase >= 3) drawGroundRing(rx, rz, pulse, 1f, 0.18f, 0.14f, 0.85f)
                else drawGroundRing(rx, rz, pulse, 1f, 0.72f, 0.12f, 0.80f)
            }
            if (z.hp < z.maxHp || z.type.isBoss) {
                val ratio = (z.hp.toFloat() / z.maxHp.coerceAtLeast(1)).coerceIn(0f, 1f)
                drawBox(rx, z.type.scale * 2.15f, rz, classicYaw, 1.05f * ratio, 0.10f, 0.08f, 0.98f, 0.22f, 0.18f, textures.whiteTex, emissive = 0.92f)
            }
        }

        // 6) True 3D sloped bullet tracers aligned with muzzle -> crosshair hit point!
        for (t in simulation.tracers) {
            val sx1 = t.x1 - px; val sy1 = t.y1; val sz1 = t.z1 - pz
            val sx2 = t.x2 - px; val sy2 = t.y2; val sz2 = t.z2 - pz
            val ddx = sx2 - sx1; val ddy = sy2 - sy1; val ddz = sz2 - sz1
            val hLen = hypot(ddx, ddz)
            val fullLen = kotlin.math.sqrt(ddx * ddx + ddy * ddy + ddz * ddz).coerceAtLeast(0.4f)
            val yawT = Math.toDegrees(atan2(ddx.toDouble(), ddz.toDouble())).toFloat()
            val pitchT = -Math.toDegrees(atan2(ddy.toDouble(), hLen.toDouble().coerceAtLeast(0.001))).toFloat()
            val tr = if (t.isPlasma) 0.22f else 1.0f
            val tg = if (t.isPlasma) 0.92f else 0.84f
            val tb = if (t.isPlasma) 1.0f else 0.34f
            drawBoxPitched((sx1 + sx2) * 0.5f, (sy1 + sy2) * 0.5f, (sz1 + sz2) * 0.5f, yawT, pitchT, 0.048f, 0.048f, fullLen, tr, tg, tb, textures.whiteTex, emissive = 1.0f)
        }

        // 7) Molotov / Grenade Fiery Explosions (soft radial billboards!)
        for (ex in simulation.explosions) {
            val rx = ex.x - px
            val rz = ex.z - pz
            val prog = (1f - (ex.life / ex.maxLife)).coerceIn(0f, 1f)
            val fade = (1f - prog).coerceIn(0f, 1f)
            drawGroundRing(rx, rz, ex.radius * (0.4f + prog * 0.9f), 1.0f, 0.45f, 0.08f, fade * 0.85f)
            drawSoftBillboard(rx, 1.2f + prog * 3.8f, rz, 4.2f + prog * 5.2f, 1.0f, 0.55f, 0.12f, alpha = fade * 0.92f)
            drawSoftBillboard(rx, 2.2f + prog * 5.6f, rz, 5.2f + prog * 6.0f, 0.25f, 0.22f, 0.20f, alpha = fade * 0.55f)
        }

        // 8) Rain Streaks Outdoors
        if (insideBldg == null && (weather == LastDawnWeather.RAIN || weather == LastDawnWeather.STORM)) {
            val drops = when (state.qualityPreset.uppercase()) {
                "LOW" -> 18
                "HIGH" -> 52
                else -> 34
            }
            for (i in 0 until drops) {
                val rx = sin(i * 12.7f + elapsed * 0.3f) * 24f
                val rz = cos(i * 9.3f + elapsed * 0.2f) * 24f
                val ry = (18f - ((elapsed * 22f + i * 3.1f) % 18f))
                drawBox(rx, ry, rz, 0f, 0.03f, 1.25f, 0.03f, 0.72f, 0.84f, 0.98f, textures.whiteTex, emissive = 0.55f)
            }
        }
    }

    private fun renderSkyDomeAndClouds(dayFactor: Float, duskFactor: Float, weather: LastDawnWeather, sunX: Float, sunY: Float, sunZ: Float) {
        GLES20.glDepthMask(false)
        GLES20.glUniform1f(uFogDensity, 0f)
        GLES20.glUniform1f(uToneMap, 0f)
        GLES20.glUniform1f(uEmissive, 1f)
        GLES20.glUniform1f(uSoftDisc, 0f)
        GLES20.glUniform1f(uAlpha, 1f)

        val skyTint = if (weather == LastDawnWeather.STORM || weather == LastDawnWeather.RAIN) 0.58f else (0.72f + 0.28f * dayFactor)
        drawMesh(skyDome, 0f, -8f, 0f, 0f, 1f, 1f, 1f, skyTint + duskFactor * 0.14f, skyTint, skyTint + 0.06f, textures.whiteTex, emissive = 1f)

        // Glowing golden sunset disc + warm outer bloom halo
        val dist = 165f
        val sx = sunX * dist
        val sy = sunY * dist
        val sz = sunZ * dist
        drawSoftBillboard(sx, sy, sz, 78f, 1.0f, 0.60f, 0.22f, alpha = 0.42f)
        drawSoftBillboard(sx, sy, sz, 34f, 1.0f, 0.82f, 0.40f, alpha = 0.78f)
        drawSoftBillboard(sx, sy, sz, 16f, 1.0f, 0.96f, 0.82f, alpha = 0.98f)

        // Layered drifting soft cloud bands (NOT cubes!)
        val cloudCount = if (simulation.state.qualityPreset.equals("LOW", true)) 5 else 10
        for (i in 0 until cloudCount) {
            val ang = i * 0.62f + elapsed * 0.008f
            val r = 110f + (i % 3) * 28f
            val cx = cos(ang) * r
            val cz = sin(ang) * r
            val cy = 36f + (i % 3) * 14f
            val cr = 0.96f
            val cg = 0.68f + (i % 2) * 0.12f
            val cb = 0.56f + (i % 2) * 0.16f
            drawSoftBillboard(cx, cy, cz, 44f + (i % 3) * 14f, cr, cg, cb, alpha = 0.26f)
        }

        GLES20.glDepthMask(true)
        GLES20.glUniform1f(uToneMap, 1f)
    }

    private fun renderExterior(px: Float, pz: Float, pbrGround: String, pbrRoad: String, gr: Float, gg: Float, gb: Float, dayFactor: Float, duskFactor: Float) {
        val gPair = textures.pair(pbrGround)
        val rPair = textures.pair(pbrRoad)
        val cPair = textures.pair("concrete")
        val bPair = textures.pair("bark")
        val fPair = textures.pair("foliage")
        val mPair = textures.pair("metal_rusted")
        val fabricPair = textures.pair("tactical_fabric")
        val hzPair = textures.pair("industrial_hazard")

        // Ground sheet
        setMaterial(roughness = 0.92f, metallic = 0.02f, ao = 0.95f)
        drawMesh(unitGround, 0f, 0f, 0f, 0f, 1f, 1f, 1f, gr * 0.92f, gg * 0.88f, gb * 0.80f, gPair.albedo, normalTexId = gPair.normal)

        // Water bodies (Whisper River & Crystal Lake with sunset reflection tint)
        setMaterial(roughness = 0.14f, metallic = 0.55f, ao = 1f)
        for (wb in LastDawnWorldCatalog.waterBodies) {
            val wx = wb.centerX - px
            val wz = wb.centerZ - pz
            if (hypot(wx, wz) > maxOf(wb.width, wb.depth) * 0.6f + activeDrawDist) continue
            val wave = 0.03f * sin(elapsed * 2.1f)
            drawBox(wx, 0.02f + wave, wz, 0f, wb.width, 0.08f, wb.depth, 0.24f + duskFactor * 0.2f, 0.44f, 0.58f, rPair.albedo, emissive = 0.20f, normalTexId = rPair.normal)
        }

        // Bridges
        setMaterial(roughness = 0.68f, metallic = 0.22f, ao = 0.96f)
        for (br in LastDawnWorldCatalog.bridges) {
            val mx = ((br.x1 + br.x2) * 0.5f) - px
            val mz = ((br.z1 + br.z2) * 0.5f) - pz
            val len = hypot(br.x2 - br.x1, br.z2 - br.z1)
            if (hypot(mx, mz) > len * 0.6f + activeDrawDist) continue
            val yaw = Math.toDegrees(atan2((br.x2 - br.x1).toDouble(), (-(br.z2 - br.z1)).toDouble())).toFloat()
            drawBox(mx, 0.62f, mz, yaw, br.width, 0.55f, len, 0.52f, 0.54f, 0.56f, cPair.albedo, normalTexId = cPair.normal)
            drawBox(mx, 1.25f, mz - br.width * 0.46f, yaw, 0.35f, 1.15f, len, 0.42f, 0.44f, 0.48f, mPair.albedo, normalTexId = mPair.normal)
            drawBox(mx, 1.25f, mz + br.width * 0.46f, yaw, 0.35f, 1.15f, len, 0.42f, 0.44f, 0.48f, mPair.albedo, normalTexId = mPair.normal)
        }

        // Tunnels
        for (tn in LastDawnWorldCatalog.tunnels) {
            val tx = tn.worldX - px
            val tz = tn.worldZ - pz
            if (hypot(tx, tz) > activeDrawDist + 24f) continue
            drawBox(tx - tn.width * 0.45f, 0f, tz, tn.yaw, 2.2f, 5.8f, 6.5f, 0.36f, 0.36f, 0.38f, cPair.albedo, normalTexId = cPair.normal)
            drawBox(tx + tn.width * 0.45f, 0f, tz, tn.yaw, 2.2f, 5.8f, 6.5f, 0.36f, 0.36f, 0.38f, cPair.albedo, normalTexId = cPair.normal)
            drawBox(tx, 5.6f, tz, tn.yaw, tn.width + 2.4f, 1.4f, 6.5f, 0.32f, 0.32f, 0.34f, mPair.albedo, normalTexId = mPair.normal)
        }

        // Roads + raised sidewalks/curbs + double yellow centerlines!
        setMaterial(roughness = 0.72f, metallic = 0.08f, ao = 0.96f)
        for (rd in LastDawnWorldCatalog.roads) {
            val mx = ((rd.x1 + rd.x2) * 0.5f) - px
            val mz = ((rd.z1 + rd.z2) * 0.5f) - pz
            val len = hypot(rd.x2 - rd.x1, rd.z2 - rd.z1)
            if (hypot(mx, mz) > len * 0.5f + activeDrawDist) continue
            val yaw = Math.toDegrees(atan2((rd.x2 - rd.x1).toDouble(), (-(rd.z2 - rd.z1)).toDouble())).toFloat()
            val rad = Math.toRadians(yaw.toDouble()).toFloat()
            val rx = cos(rad)
            val rz = sin(rad)
            // Asphalt roadbed
            drawBox(mx, 0.01f, mz, yaw, rd.width, 0.08f, len, 0.36f, 0.36f, 0.39f, rPair.albedo, normalTexId = rPair.normal)
            // Raised concrete sidewalks along both edges
            val curbOff = rd.width * 0.5f + 0.9f
            drawBox(mx + rx * curbOff, 0.04f, mz + rz * curbOff, yaw, 1.6f, 0.16f, len, 0.58f, 0.56f, 0.52f, cPair.albedo, normalTexId = cPair.normal)
            drawBox(mx - rx * curbOff, 0.04f, mz - rz * curbOff, yaw, 1.6f, 0.16f, len, 0.58f, 0.56f, 0.52f, cPair.albedo, normalTexId = cPair.normal)
            // Yellow double centerlines
            drawBox(mx + rx * 0.22f, 0.06f, mz + rz * 0.22f, yaw, 0.16f, 0.04f, len * 0.96f, 0.92f, 0.72f, 0.18f, textures.whiteTex, emissive = 0.25f)
            drawBox(mx - rx * 0.22f, 0.06f, mz - rz * 0.22f, yaw, 0.16f, 0.04f, len * 0.96f, 0.92f, 0.72f, 0.18f, textures.whiteTex, emissive = 0.25f)
        }

        // Hub zebra crosswalks, sidewalks, dense city blocks, traffic lights, parked cars & water tower!
        val ox = LastDawnWorldBounds.ORIGIN_X - px
        val oz = LastDawnWorldBounds.ORIGIN_Z - pz
        if (hypot(ox, oz) < 165f) {
            // Intersecting Main Ave & Central Blvd asphalt slabs around hub
            drawBox(ox, 0.015f, oz - 10f, 0f, 18f, 0.08f, 180f, 0.28f, 0.29f, 0.32f, rPair.albedo, normalTexId = rPair.normal)
            drawBox(ox, 0.015f, oz - 2f, 90f, 16f, 0.08f, 120f, 0.28f, 0.29f, 0.32f, rPair.albedo, normalTexId = rPair.normal)
            // Raised sidewalks bordering Central Blvd
            drawBox(ox - 10.6f, 0.04f, oz - 10f, 0f, 3.2f, 0.16f, 180f, 0.56f, 0.54f, 0.50f, cPair.albedo, normalTexId = cPair.normal)
            drawBox(ox + 10.6f, 0.04f, oz - 10f, 0f, 3.2f, 0.16f, 180f, 0.56f, 0.54f, 0.50f, cPair.albedo, normalTexId = cPair.normal)
            // Crosswalks on all 4 approaches of the central intersection
            for (s in -3..3) {
                drawBox(ox + s * 1.45f, 0.065f, oz - 11.5f, 0f, 0.68f, 0.03f, 2.8f, 0.88f, 0.86f, 0.80f, textures.whiteTex, emissive = 0.18f)
                drawBox(ox + s * 1.45f, 0.065f, oz + 7.5f, 0f, 0.68f, 0.03f, 2.8f, 0.88f, 0.86f, 0.80f, textures.whiteTex, emissive = 0.18f)
                drawBox(ox - 10.2f, 0.065f, oz - 2f + s * 1.35f, 90f, 0.62f, 0.03f, 2.8f, 0.88f, 0.86f, 0.80f, textures.whiteTex, emissive = 0.18f)
                drawBox(ox + 10.2f, 0.065f, oz - 2f + s * 1.35f, 90f, 0.62f, 0.03f, 2.8f, 0.88f, 0.86f, 0.80f, textures.whiteTex, emissive = 0.18f)
            }
            // Water Tower skyline landmark
            renderWaterTower(ox - 20f, oz - 28f, mPair.albedo, mPair.normal, cPair.albedo)
            // Dense city blocks, traffic lights, parked cars & street props
            renderDowntownCity(px, pz, cPair.albedo, cPair.normal, mPair.albedo, mPair.normal, rPair.albedo, bPair.albedo, bPair.normal, fPair.albedo, fPair.normal, hzPair.albedo, hzPair.normal, dayFactor)
        }

        // Smoke plumes, fires & campfires (SOFT translucent alpha-blended billboards — ZERO opaque cubes!)
        for (em in LastDawnWorldCatalog.smokeAndFires) {
            val ex = em.worldX - px
            val ez = em.worldZ - pz
            if (hypot(ex, ez) > activeDrawDist) continue
            if (em.kind == "CAMPFIRE") {
                drawBox(ex, 0f, ez, 0f, 1.1f, 0.22f, 1.1f, 0.42f, 0.28f, 0.16f, bPair.albedo, normalTexId = bPair.normal)
                drawBox(ex + 2.4f, 0f, ez - 1.5f, 20f, 2.8f, 0.12f, 2.2f, 0.38f, 0.46f, 0.36f, fabricPair.albedo, normalTexId = fabricPair.normal)
                drawGroundLightPool(ex, ez, 4.8f, 1.0f, 0.58f, 0.18f, 0.42f)
                val fl = 1.4f + abs(sin(elapsed * 7.5f)) * 0.55f
                drawSoftBillboard(ex, 0.65f, ez, fl, 1.0f, 0.54f, 0.10f, alpha = 0.90f)
                drawSoftBillboard(ex, 0.45f, ez, fl * 0.6f, 1.0f, 0.92f, 0.48f, alpha = 0.95f)
            }
            val puffCount = if (em.kind == "SMOKE") 6 else 4
            for (i in 0 until puffCount) {
                val pPhase = ((elapsed * 0.7f + i * (2.6f / puffCount)) % 2.6f)
                val py = 1.1f + pPhase * 3.4f
                val sc = 1.25f + pPhase * 1.45f
                val alpha = ((1f - pPhase / 2.6f) * 0.46f).coerceIn(0f, 0.5f)
                val shade = if (em.kind == "FIRE") 0.24f else 0.42f
                drawSoftBillboard(ex + sin(elapsed * 0.8f + i) * 0.65f, py, ez, sc, shade, shade * 0.96f, shade * 0.92f, alpha = alpha)
            }
        }

        // Multi-part detailed enterable buildings (foundation, windows, parapet roof, AC units, awnings, Hospital Cross, Police Beacon)
        val st = simulation.state
        for (b in LastDawnWorldCatalog.buildings) {
            val bx = b.worldX - px
            val bz = b.worldZ - pz
            if (hypot(bx, bz) > activeDrawDist + 26f) continue
            renderDetailedBuilding(b, bx, bz, st, cPair.albedo, cPair.normal, mPair.albedo, mPair.normal, dayFactor)
        }

        // Streamed props
        var drawn = 0
        for (p in simulation.streamedProps) {
            if (drawn >= activePropCap) break
            val rx = p.x - px
            val rz = p.z - pz
            if (hypot(rx, rz) > activeDrawDist * 0.88f) continue
            drawn++
            when (p.kind) {
                "TREE" -> {
                    setMaterial(roughness = 0.88f, metallic = 0f, ao = 0.92f)
                    drawMesh(treeTrunk, rx, 0f, rz, p.yaw, p.scale, p.scale, p.scale, 0.58f, 0.44f, 0.30f, bPair.albedo, normalTexId = bPair.normal)
                    drawMesh(treeCanopy, rx, 0f, rz, p.yaw, p.scale, p.scale, p.scale, 0.34f, 0.56f, 0.28f, fPair.albedo, normalTexId = fPair.normal)
                }
                "PINE" -> {
                    setMaterial(roughness = 0.88f, metallic = 0f, ao = 0.92f)
                    drawMesh(treeTrunk, rx, 0f, rz, p.yaw, p.scale, p.scale * 1.15f, p.scale, 0.48f, 0.36f, 0.26f, bPair.albedo, normalTexId = bPair.normal)
                    drawMesh(pineCanopy, rx, 0f, rz, p.yaw, p.scale, p.scale * 1.15f, p.scale, 0.24f, 0.46f, 0.26f, fPair.albedo, normalTexId = fPair.normal)
                }
                "LAMP" -> {
                    setMaterial(roughness = 0.45f, metallic = 0.65f, ao = 1f)
                    drawBox(rx, 0f, rz, 0f, 0.24f, 6.2f, 0.24f, 0.34f, 0.36f, 0.40f, mPair.albedo, normalTexId = mPair.normal)
                    drawBox(rx + 0.55f, 6.0f, rz, 0f, 1.3f, 0.16f, 0.22f, 0.34f, 0.36f, 0.40f, mPair.albedo)
                    val lampOn = dayFactor < 0.72f
                    drawSoftBillboard(rx + 1.1f, 5.85f, rz, if (lampOn) 2.6f else 0.9f, 1.0f, 0.84f, 0.42f, alpha = if (lampOn) 0.78f else 0.30f)
                    if (lampOn) drawGroundLightPool(rx + 1.1f, rz, 6.2f, 1.0f, 0.78f, 0.38f, 0.34f)
                }
                "ROCK" -> {
                    setMaterial(roughness = 0.92f, metallic = 0f, ao = 0.92f)
                    drawBox(rx, 0f, rz, p.yaw, 2.2f * p.scale, 1.3f * p.scale, 1.9f * p.scale, 0.52f, 0.52f, 0.54f, cPair.albedo, normalTexId = cPair.normal)
                }
                "BARRICADE" -> {
                    setMaterial(roughness = 0.62f, metallic = 0.12f, ao = 0.95f)
                    drawBox(rx, 0f, rz, p.yaw, 3.4f, 1.1f, 0.58f, 0.86f, 0.42f, 0.28f, hzPair.albedo, normalTexId = hzPair.normal)
                }
                "CRATE" -> {
                    val wc = textures.pair("wood_crate")
                    setMaterial(roughness = 0.78f, metallic = 0.05f, ao = 0.94f)
                    drawBox(rx, 0f, rz, p.yaw, 1.35f, 1.15f, 1.35f, 0.76f, 0.58f, 0.36f, wc.albedo, normalTexId = wc.normal)
                }
                "CAR_WRECK" -> {
                    setMaterial(roughness = 0.78f, metallic = 0.35f, ao = 0.88f)
                    drawBox(rx, 0.35f, rz, p.yaw, 2.0f, 0.75f, 4.1f, 0.46f, 0.30f, 0.22f, mPair.albedo, normalTexId = mPair.normal)
                    drawBox(rx, 1.05f, rz - 0.15f, p.yaw, 1.75f, 0.58f, 2.0f, 0.40f, 0.26f, 0.20f, mPair.albedo, normalTexId = mPair.normal)
                }
            }
        }

        // Driveable Vehicles (including detailed yellow School/Evac BUS!)
        for (v in st.vehicles) {
            val vx = v.worldX - px
            val vz = v.worldZ - pz
            if (hypot(vx, vz) > activeDrawDist) continue
            renderDetailedVehicle(v, vx, vz, st, mPair.albedo, mPair.normal, rPair.albedo, dayFactor)
        }

        // Wildlife
        for (w in simulation.wildlife) {
            val wx = w.x - px
            val wz = w.z - pz
            if (hypot(wx, wz) > 105f) continue
            if (w.kind == "BIRD") {
                drawBox(wx, 8.5f + sin(elapsed * 4f) * 0.6f, wz, 0f, 0.95f, 0.14f, 0.42f, 0.24f, 0.24f, 0.28f, textures.whiteTex)
            } else {
                drawBox(wx, 0.4f, wz, 0f, 0.65f, 0.75f, 1.45f, 0.62f, 0.44f, 0.26f, bPair.albedo, normalTexId = bPair.normal)
            }
        }

        // NPCs with neutral GLB tint & subtle glowing ground halo ring (NO floating neon cyan cubes!)
        for (npc in LastDawnStoryCatalog.npcs) {
            val nx = npc.worldX - px
            val nz = npc.worldZ - pz
            if (hypot(nx, nz) > activeDrawDist) continue
            val pulse = 1.45f + sin(elapsed * 2.8f) * 0.12f
            drawGroundRing(nx, nz, pulse, 0.16f, 0.88f, 0.96f, 0.72f)
            drawGlbArticulated(npc.glbAsset, nx, 0f, nz, 180f, 1.0f, 1f, 1f, 1f, 0f)
        }

        // Undiscovered World Secret subtle ground rings
        for (sec in LastDawnStoryCatalog.secrets) {
            if (sec.id in st.discoveredSecrets) continue
            val sx = sec.worldX - px
            val sz = sec.worldZ - pz
            if (hypot(sx, sz) > activeDrawDist) continue
            drawGroundRing(sx, sz, 1.9f, 0.76f, 0.34f, 0.98f, 0.68f)
            drawSoftBillboard(sx, 1.4f, sz, 1.1f, 0.76f, 0.34f, 0.98f, alpha = 0.55f)
        }

        // Active Dynamic World Event soft glowing pillar
        st.activeEvent?.let { ev ->
            val ex = ev.worldX - px
            val ez = ev.worldZ - pz
            if (hypot(ex, ez) < activeDrawDist * 1.4f) {
                val pulse = 2.6f + sin(elapsed * 4.5f) * 0.45f
                drawGroundRing(ex, ez, pulse, 0.98f, 0.72f, 0.16f, 0.85f)
                drawMesh(beaconPillar, ex, 0f, ez, 0f, 0.65f, 1.3f, 0.65f, 0.98f, 0.72f, 0.16f, textures.whiteTex, emissive = 0.90f)
            }
        }
    }

    private fun renderWaterTower(x: Float, z: Float, metalTex: Int, metalNorm: Int, concTex: Int) {
        setMaterial(roughness = 0.58f, metallic = 0.45f, ao = 0.95f)
        // Concrete base pad + 4 steel legs
        drawBox(x, 0f, z, 0f, 6.2f, 0.5f, 6.2f, 0.48f, 0.48f, 0.50f, concTex)
        val legOff = 1.9f
        val legs = listOf(-legOff to -legOff, legOff to -legOff, -legOff to legOff, legOff to legOff)
        for ((lx, lz) in legs) {
            drawBox(x + lx, 0.5f, z + lz, 0f, 0.45f, 13.5f, 0.45f, 0.36f, 0.36f, 0.38f, metalTex, normalTexId = metalNorm)
        }
        // Cylindrical tank + conical roof
        drawMesh(wheelMesh, x, 16.0f, z, 0f, 6.2f, 5.2f, 6.2f, 0.56f, 0.50f, 0.44f, metalTex, normalTexId = metalNorm)
        drawMesh(pineCanopy, x, 16.2f, z, 0f, 1.85f, 0.9f, 1.85f, 0.38f, 0.34f, 0.32f, metalTex)
    }

    private fun renderDetailedBuilding(
        b: EnterableBuildingDef,
        bx: Float,
        bz: Float,
        st: com.example.lastdawn.data.LastDawnSaveData,
        concTex: Int,
        concNorm: Int,
        metalTex: Int,
        metalNorm: Int,
        dayFactor: Float
    ) {
        val h = b.floors * 4.4f
        val wallPair = textures.pair(b.kind.pbrWall)
        setMaterial(roughness = 0.80f, metallic = 0.06f, ao = 0.96f)

        // Concrete foundation plinth
        drawBox(bx, 0f, bz, 0f, b.width + 0.6f, 0.55f, b.depth + 0.6f, 0.44f, 0.44f, 0.46f, concTex, normalTexId = concNorm)
        // Main walls
        drawBox(bx, 0.55f, bz, 0f, b.width, h, b.depth, b.wallR, b.wallG, b.wallB, wallPair.albedo, normalTexId = wallPair.normal)
        // Roof parapet overhang
        drawBox(bx, h + 0.55f, bz, 0f, b.width + 0.75f, 0.62f, b.depth + 0.75f, b.wallR * 0.58f, b.wallG * 0.58f, b.wallB * 0.58f, concTex, normalTexId = concNorm)
        // Rooftop AC unit detail
        drawBox(bx - b.width * 0.22f, h + 1.15f, bz - b.depth * 0.15f, 0f, 2.2f, 1.05f, 1.8f, 0.52f, 0.54f, 0.56f, metalTex, normalTexId = metalNorm)

        // Front facade window grid (reflective blue-slate or warm golden lit!)
        val cols = (b.width / 3.4f).toInt().coerceIn(2, 6)
        val rows = b.floors.coerceIn(1, 3)
        val frontZ = bz + b.depth * 0.5f + 0.06f
        for (r in 0 until rows) {
            val wy = 1.9f + r * 3.8f
            for (c in 0 until cols) {
                val wx = bx - b.width * 0.36f + (if (cols > 1) c * (b.width * 0.72f / (cols - 1)) else 0f)
                val lit = (r + c + b.id.hashCode()) % 3 == 0 && dayFactor < 0.85f
                if (lit) {
                    drawBox(wx, wy, frontZ, 0f, 1.35f, 1.55f, 0.10f, 1.0f, 0.82f, 0.44f, textures.whiteTex, emissive = 0.78f)
                } else {
                    drawBox(wx, wy, frontZ, 0f, 1.35f, 1.55f, 0.10f, 0.18f, 0.26f, 0.34f, metalTex)
                }
            }
        }

        // Entrance awning canopy
        drawBox(bx, 3.15f, bz + b.depth * 0.5f + 0.85f, 0f, 3.8f, 0.22f, 1.7f, 0.36f, 0.28f, 0.24f, metalTex, normalTexId = metalNorm)

        // Special landmarks: Hospital red cross / Police blue beacon
        if (b.kind == BuildingKind.HOSPITAL) {
            drawBox(bx, h - 1.6f, bz + b.depth * 0.5f + 0.18f, 0f, 0.75f, 2.2f, 0.16f, 0.92f, 0.14f, 0.14f, textures.whiteTex, emissive = 0.65f)
            drawBox(bx, h - 0.9f, bz + b.depth * 0.5f + 0.18f, 0f, 2.2f, 0.75f, 0.16f, 0.92f, 0.14f, 0.14f, textures.whiteTex, emissive = 0.65f)
        } else if (b.kind == BuildingKind.POLICE) {
            drawBox(bx, h - 0.8f, bz + b.depth * 0.5f + 0.14f, 0f, b.width * 0.95f, 0.65f, 0.14f, 0.12f, 0.46f, 0.95f, textures.whiteTex, emissive = 0.55f)
        }

        // Subtle glowing doorway threshold + ground ring (instead of flat floating cyan cube!)
        val isOpen = b.id in st.unlockedDoors || b.lockType == DoorLockType.OPEN ||
            (b.lockType == DoorLockType.LOCKED_KEY && b.requiredKeyId in st.keysOwned) ||
            (b.lockType == DoorLockType.LOCKED_QUEST && st.questStatuses[b.requiredQuestId] == QuestStatus.COMPLETED)
        val dr = if (isOpen) 0.16f else 0.98f
        val dg = if (isOpen) 0.92f else 0.68f
        val db = if (isOpen) 0.58f else 0.16f
        drawBox(bx, 0.55f, bz + b.depth * 0.5f + 0.08f, 0f, 2.2f, 2.55f, 0.18f, 0.14f, 0.16f, 0.18f, metalTex)
        drawGroundRing(bx, bz + b.depth * 0.5f + 1.4f, 1.9f, dr, dg, db, 0.62f)
    }

    private fun renderDetailedVehicle(
        v: com.example.lastdawn.model.LastDawnVehicleState,
        vx: Float,
        vz: Float,
        st: com.example.lastdawn.data.LastDawnSaveData,
        metalTex: Int,
        metalNorm: Int,
        roadTex: Int,
        dayFactor: Float
    ) {
        val k = v.kind
        val rad = Math.toRadians(v.yaw.toDouble()).toFloat()
        val fwdX = sin(rad)
        val fwdZ = -cos(rad)
        val rightX = cos(rad)
        val rightZ = sin(rad)
        setMaterial(roughness = 0.36f, metallic = 0.52f, ao = 0.96f)

        // Ground shadow disc
        drawMesh(shadowDisc, vx, 0.03f, vz, v.yaw, k.width * 1.15f, 1f, k.length * 0.85f, 0f, 0f, 0f, textures.shadowTex)

        if (k == LastDawnVehicleKind.BUS) {
            // Iconic yellow School/Evac Bus with side glass strip, hood, bumpers & 4 rounded wheels!
            drawBox(vx, 0.48f, vz, v.yaw, k.width, k.height * 0.56f, k.length, k.bodyR, k.bodyG, k.bodyB, metalTex, normalTexId = metalNorm)
            drawBox(vx, 0.48f + k.height * 0.55f, vz, v.yaw, k.width * 0.96f, k.height * 0.30f, k.length * 0.92f, 0.16f, 0.24f, 0.32f, metalTex)
            drawBox(vx, 0.48f + k.height * 0.84f, vz, v.yaw, k.width * 0.98f, 0.28f, k.length * 0.96f, k.bodyR, k.bodyG * 0.96f, k.bodyB, metalTex)
            // Front hood nose
            drawBox(vx + fwdX * (k.length * 0.46f), 0.48f, vz + fwdZ * (k.length * 0.46f), v.yaw, k.width * 0.92f, 1.05f, 1.35f, k.bodyR, k.bodyG, k.bodyB, metalTex)
        } else {
            // Body chassis + cabin + hood
            drawBox(vx, 0.38f, vz, v.yaw, k.width, k.height * 0.50f, k.length, k.bodyR, k.bodyG, k.bodyB, metalTex, normalTexId = metalNorm)
            if (k != LastDawnVehicleKind.BIKE) {
                drawBox(vx - fwdX * 0.15f, 0.38f + k.height * 0.49f, vz - fwdZ * 0.15f, v.yaw, k.width * 0.84f, k.height * 0.38f, k.length * 0.52f, 0.18f, 0.26f, 0.34f, metalTex)
            }
        }

        // Rounded wheels (rotated cylinders!)
        val wOffsets = if (k == LastDawnVehicleKind.BIKE) {
            listOf(0f to -0.8f, 0f to 0.8f)
        } else {
            val wxOff = k.width * 0.50f
            val wzOff = k.length * 0.31f
            listOf(-wxOff to -wzOff, wxOff to -wzOff, -wxOff to wzOff, wxOff to wzOff)
        }
        for ((ox, oz) in wOffsets) {
            val wx = vx + rightX * ox + fwdX * oz
            val wz = vz + rightZ * ox + fwdZ * oz
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, wx, 0.36f, wz)
            Matrix.rotateM(modelMatrix, 0, v.yaw, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, 90f, 0f, 0f, 1f)
            Matrix.scaleM(modelMatrix, 0, 0.72f, 0.34f, 0.72f)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            bindAndDraw(wheelMesh, roadTex, 0.14f, 0.14f, 0.16f, 0f, 0)
        }

        // Headlights + warm light beam pools on the asphalt
        val fx = fwdX * (k.length * 0.51f)
        val fz = fwdZ * (k.length * 0.51f)
        val lightsActive = v.engineOn || st.headlightsOn || dayFactor < 0.65f
        val hGlow = if (lightsActive) 1.0f else 0.18f
        drawBox(vx + fx, 0.72f, vz + fz, v.yaw, k.width * 0.68f, 0.18f, 0.18f, 1f, 0.94f, 0.68f, textures.whiteTex, emissive = hGlow)
        if (lightsActive) {
            drawGroundLightPool(vx + fwdX * (k.length * 0.5f + 4.2f), vz + fwdZ * (k.length * 0.5f + 4.2f), 5.6f, 1f, 0.92f, 0.62f, 0.32f)
        }

        // Brake lights (crimson)
        val bGlow = if (v.id == st.mountedVehicleId && simulation.brakeHeld) 1.0f else 0.25f
        drawBox(vx - fx, 0.72f, vz - fz, v.yaw, k.width * 0.62f, 0.16f, 0.16f, 1.0f, 0.12f, 0.12f, textures.whiteTex, emissive = bGlow)

        // Soft damage smoke wisps when durability < 50%
        if (v.durability < k.maxDurability * 0.5f) {
            val pPhase = (elapsed * 1.4f) % 1.6f
            drawSoftBillboard(vx + fx * 0.7f, 1.4f + pPhase * 1.6f, vz + fz * 0.7f, 1.1f + pPhase, 0.28f, 0.28f, 0.30f, alpha = (1f - pPhase / 1.6f) * 0.48f)
        }
    }

    private fun renderInterior(b: EnterableBuildingDef, floor: Int, px: Float, pz: Float) {
        val floorPair = textures.pair(b.kind.pbrFloor)
        val wallPair = textures.pair(b.kind.pbrWall)
        val woodTex = textures.pair("wood_crate").albedo
        val bx = b.worldX - px
        val bz = b.worldZ - pz

        setMaterial(roughness = 0.74f, metallic = 0.06f, ao = 0.96f)
        drawBox(bx, -0.15f, bz, 0f, b.width, 0.2f, b.depth, 0.84f, 0.82f, 0.78f, floorPair.albedo, normalTexId = floorPair.normal)
        val wallH = 3.2f
        drawBox(bx, 0f, bz - b.depth * 0.5f, 0f, b.width, wallH, 0.45f, b.wallR, b.wallG, b.wallB, wallPair.albedo, normalTexId = wallPair.normal)
        drawBox(bx, 0f, bz + b.depth * 0.5f, 0f, b.width, wallH, 0.45f, b.wallR, b.wallG, b.wallB, wallPair.albedo, normalTexId = wallPair.normal)
        drawBox(bx - b.width * 0.5f, 0f, bz, 0f, 0.45f, wallH, b.depth, b.wallR, b.wallG, b.wallB, wallPair.albedo, normalTexId = wallPair.normal)
        drawBox(bx + b.width * 0.5f, 0f, bz, 0f, 0.45f, wallH, b.depth, b.wallR, b.wallG, b.wallB, wallPair.albedo, normalTexId = wallPair.normal)

        // Exit marker ground ring
        drawGroundRing(bx, bz + b.depth * 0.5f - 1.2f, 1.8f, 0.14f, 0.95f, 0.56f, 0.78f)

        // Stairs
        if (b.hasStairs) {
            val sx = bx - b.width * 0.34f
            val sz = bz + b.depth * 0.25f
            for (step in 0..4) {
                drawBox(sx, step * 0.45f, sz - step * 0.45f, 0f, 2.2f, 0.42f, 0.55f, 0.68f, 0.58f, 0.42f, woodTex)
            }
            drawGroundRing(sx, sz, 1.5f, 0.22f, 0.85f, 0.98f, 0.72f)
        }

        // Furniture
        for (room in b.rooms.filter { it.floor == floor }) {
            val rx = bx + room.relX
            val rz = bz + room.relZ
            when (room.furnitureKind) {
                "BED" -> drawBox(rx, 0f, rz, 0f, 2.1f, 0.75f, 2.8f, 0.68f, 0.34f, 0.34f, woodTex)
                "MED_TABLE" -> drawBox(rx, 0f, rz, 0f, 2.2f, 0.95f, 1.3f, 0.86f, 0.90f, 0.92f, textures.pair("hospital_tile").albedo)
                "CONSOLE" -> drawBox(rx, 0f, rz, 0f, 2.6f, 1.45f, 1.1f, 0.22f, 0.68f, 0.78f, textures.pair("metal_rusted").albedo, emissive = 0.32f)
                else -> drawBox(rx, 0f, rz, 0f, 2.4f, 1.05f, 1.1f, 0.62f, 0.52f, 0.38f, woodTex)
            }
        }

        // Loot containers using real GLB treasure chest + subtle golden ring
        val looted = simulation.state.lootedContainers
        for (c in b.containers.filter { it.floor == floor }) {
            val cx = bx + c.relX
            val cz = bz + c.relZ
            val isLooted = c.id in looted
            if (!isLooted) drawGroundRing(cx, cz, 1.4f, 0.98f, 0.82f, 0.18f, 0.78f)
            drawGlbStatic("prop_treasure_chest.glb", cx, 0f, cz, 0f, 1.15f, if (isLooted) 0.45f else 1f, if (isLooted) 0.45f else 0.95f, if (isLooted) 0.45f else 0.82f)
        }
    }

    /** Renders the player's actual chosen CharacterPreset with classic grounding, hand-socket weapon, & accessories! */
    private fun renderPlayerCharacter(px: Float, pz: Float, classicYaw: Float, kick: Float, dayFactor: Float) {
        val preset = simulation.activeCharacterPreset
        val spec = CharacterRigAndWeaponAttachment.detailSpecFor(preset)
        val classicWeapon = simulation.primaryClassicWeapon
        val highLod = simulation.state.qualityPreset != "LOW"
        val set = CharacterMeshLibrary.character(preset, highLod)
        val assetPath = BundledGlbCatalog.modelPathForCharacter(preset).removePrefix("models/")
        val glbAsset = glbCache[assetPath]

        val isMoving = hypot(simulation.moveX, simulation.moveY) > 0.08f
        val walkPhase = simulation.playerAnimPhase
        val isAirborne = simulation.playerY > 0.03f
        val bob = if (!isAirborne && isMoving) abs(sin(walkPhase)) * (if (simulation.sprinting) 0.08f else 0.05f) else 0f
        val crouchDrop = if (simulation.crouching) -0.28f else 0f
        val groundOff = if (glbAsset != null) glbGroundOffset(assetPath, glbAsset) else 0f
        val rootY = simulation.playerY + bob + crouchDrop + groundOff
        val strideRoll = if (isMoving && !isAirborne) sin(walkPhase) * (if (simulation.sprinting) 3.2f else 1.6f) else 0f
        val legSwingDeg = if (isMoving && !isAirborne) sin(walkPhase) * (if (simulation.sprinting) 40f else 28f) else 0f
        val torsoLean = (-simulation.cameraPitchDeg * 0.16f).coerceIn(-6f, 6f) + (if (simulation.crouching) 14f else if (simulation.sprinting && isMoving) 8.5f else 0f) - kick * 2f

        val armRightPart = glbAsset?.parts?.firstOrNull { it.name.equals("Arm_R", true) || (it.name.contains("arm", true) && it.name.contains("_r", true)) }
        val headPart = glbAsset?.parts?.firstOrNull { it.name.contains("head", true) }
        val shoulderPivotX = armRightPart?.centerX ?: set.shoulderOffsetX
        val shoulderPivotY = armRightPart?.let { it.maxY - 0.06f } ?: set.shoulderOffsetY
        val shoulderPivotZ = armRightPart?.centerZ ?: 0f
        val localArmLength = armRightPart?.let { ((it.maxY - 0.06f) - (it.minY + 0.06f)).coerceIn(0.35f, 0.78f) } ?: 0.56f
        val localHandForwardBias = if (armRightPart != null) 0.055f else 0.04f

        val pose = CharacterRigAndWeaponAttachment.computeAttachedWeaponPose(
            rootX = 0f,
            rootY = rootY,
            rootZ = 0f,
            bodyYawDeg = classicYaw,
            bodyRollDeg = strideRoll * 0.5f,
            aimPitchDeg = simulation.cameraPitchDeg,
            shoulderPivotX = shoulderPivotX,
            shoulderPivotY = shoulderPivotY,
            shoulderPivotZ = shoulderPivotZ,
            localArmLength = localArmLength,
            localHandForwardBias = localHandForwardBias,
            weapon = classicWeapon,
            isAiming = simulation.isAiming,
            isSprinting = simulation.sprinting && isMoving,
            isCrouching = simulation.crouching,
            recoil = kick,
            reloadProgress = simulation.currentReloadProgress,
            walkPhase = walkPhase
        )

        // Persist exact world-space muzzle origin so bullet tracers leave the barrel tip!
        simulation.lastMuzzleWorldX = px + pose.muzzleWorldX
        simulation.lastMuzzleWorldY = pose.muzzleWorldY
        simulation.lastMuzzleWorldZ = pz + pose.muzzleWorldZ
        simulation.hasMuzzleSample = true

        // Ground shadow disc
        drawMesh(shadowDisc, 0f, 0.03f, 0f, 0f, 1.15f, 1f, 1.15f, 0f, 0f, 0f, textures.shadowTex)

        val fabricPair = textures.pair("tactical_fabric")
        val headTopY = headPart?.maxY ?: (set.headOffsetY + 0.24f)
        val headCenterY = headPart?.centerY ?: (set.headOffsetY + 0.12f)

        if (glbAsset != null && glbAsset.parts.size > 1) {
            val texId = if (glbAsset.textureId != 0) glbAsset.textureId else fabricPair.albedo
            setMaterial(roughness = 0.58f, metallic = 0.14f, ao = 1f)
            val ptr = (0.86f + spec.gearR * 0.28f).coerceIn(0.68f, 1.16f)
            val ptg = (0.86f + spec.gearG * 0.28f).coerceIn(0.68f, 1.16f)
            val ptb = (0.86f + spec.gearB * 0.28f).coerceIn(0.68f, 1.16f)
            for (part in glbAsset.parts) {
                val pName = part.name
                val pitch = when {
                    pName.equals("Arm_R", true) -> pose.armRightPitchDeg
                    pName.equals("Arm_L", true) -> pose.armLeftPitchDeg
                    pName.equals("Leg_L", true) -> legSwingDeg + (if (simulation.crouching) -26f else if (isAirborne) -18f else 0f)
                    pName.equals("Leg_R", true) -> -legSwingDeg + (if (simulation.crouching) -26f else if (isAirborne) -18f else 0f)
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
                drawGlbPartAroundPivot(
                    part = part,
                    texId = if (part.isEmissive) textures.whiteTex else texId,
                    normalTexId = if (isSkinOrHead || isHair || part.isEmissive) 0 else fabricPair.normal,
                    x = 0f, y = rootY, z = 0f,
                    yaw = classicYaw, pitchDeg = pitch, rollDeg = strideRoll * 0.5f, scale = 1f,
                    pivX = part.centerX, pivY = pivotY, pivZ = part.centerZ,
                    r = r, g = g, b = b,
                    emissive = if (part.isEmissive) 0.90f else 0f,
                    extraYawDeg = extraYaw
                )
            }
        } else {
            val rx = Math3D.rightX(classicYaw)
            val rz = Math3D.rightZ(classicYaw)
            val legBase = if (simulation.crouching) -26f else if (isAirborne) -18f else 0f
            setMaterial(roughness = 0.62f, metallic = 0.10f, ao = 1f)
            drawMeshPitched(set.torso, 0f, rootY, 0f, classicYaw, torsoLean, strideRoll, 1f, 1f, 1f, 1f, fabricPair.albedo, fabricPair.normal)
            drawMeshPitched(set.head, 0f, rootY + set.headOffsetY, 0f, classicYaw, torsoLean * 0.85f, strideRoll * 0.45f, 1f, 1f, 1f, 1f, fabricPair.albedo, 0)
            drawMeshPitched(set.legLeft, -rx * set.hipOffsetX, rootY + set.hipOffsetY, -rz * set.hipOffsetX, classicYaw, legSwingDeg + legBase, 0f, 1f, 1f, 1f, 1f, fabricPair.albedo, fabricPair.normal)
            drawMeshPitched(set.legRight, rx * set.hipOffsetX, rootY + set.hipOffsetY, rz * set.hipOffsetX, classicYaw, -legSwingDeg + legBase, 0f, 1f, 1f, 1f, 1f, fabricPair.albedo, fabricPair.normal)
            drawMeshPitched(set.armRight, rx * set.shoulderOffsetX, rootY + set.shoulderOffsetY, rz * set.shoulderOffsetX, classicYaw, pose.armRightPitchDeg, 0f, 1f, 1f, 1f, 1f, fabricPair.albedo, fabricPair.normal)
            drawMeshPitched(set.armLeft, -rx * (set.shoulderOffsetX - 0.02f), rootY + (set.shoulderOffsetY - 0.02f), -rz * (set.shoulderOffsetX - 0.02f), classicYaw, pose.armLeftPitchDeg, 0f, 1f, 1f, 1f, 1f, fabricPair.albedo, fabricPair.normal, extraYawDeg = pose.armLeftYawInwardDeg)
        }

        // Distinct 3D silhouette accessories (helmet/cap/beret/hood, visor, tiered backpack, pauldrons, chest rig, scarf, knee pads)
        drawCharacterAccessories(spec, 0f, rootY, 0f, classicYaw, headCenterY, headTopY, legSwingDeg, simulation.activeBackpackTier)

        // Weapon locked directly inside the character's right-hand palm socket!
        val metalPair = textures.pair("metal_rusted")
        setMaterial(roughness = 0.28f, metallic = 0.72f, ao = 1f)
        val wDef = LastDawnSurvivalCatalog.weaponById(simulation.state.equippedWeaponId)
        if (wDef.isMelee) {
            drawBoxPitched(pose.weaponWorldX, pose.weaponWorldY, pose.weaponWorldZ, pose.weaponYawDeg, pose.weaponPitchDeg, 0.04f, 0.06f, 0.44f, 0.84f, 0.88f, 0.94f, metalPair.albedo, emissive = 0.08f)
        } else {
            val wMesh = WeaponMeshLibrary.forWeapon(classicWeapon)
            setMaterial(roughness = 0.56f, metallic = 0.24f, ao = 1f)
            drawMeshPitched(
                wMesh.body, pose.weaponWorldX, pose.weaponWorldY, pose.weaponWorldZ,
                pose.weaponYawDeg, pose.weaponPitchDeg, 0f, pose.weaponScale,
                1f, 1f, 1f, metalPair.albedo, metalPair.normal
            )
            setMaterial(roughness = 0.24f, metallic = 0.84f, ao = 1f)
            drawMeshPitched(
                wMesh.metal, pose.weaponWorldX, pose.weaponWorldY, pose.weaponWorldZ,
                pose.weaponYawDeg, pose.weaponPitchDeg, 0f, pose.weaponScale,
                1.08f, 1.10f, 1.14f, metalPair.albedo, metalPair.normal
            )
            wMesh.emissive?.let { emMesh ->
                drawMeshPitched(
                    emMesh, pose.weaponWorldX, pose.weaponWorldY, pose.weaponWorldZ,
                    pose.weaponYawDeg, pose.weaponPitchDeg, 0f, pose.weaponScale,
                    1f, 1f, 1f, textures.whiteTex, 0
                )
            }
        }

        // Muzzle flash directly at the exact barrel tip!
        if (simulation.muzzleFlashTimer > 0f && !wDef.isMelee) {
            drawSoftBillboard(pose.muzzleWorldX, pose.muzzleWorldY, pose.muzzleWorldZ, 1.15f, 1.0f, 0.78f, 0.26f, alpha = 0.96f)
            drawSoftBillboard(pose.muzzleWorldX, pose.muzzleWorldY, pose.muzzleWorldZ, 0.52f, 1.0f, 0.98f, 0.82f, alpha = 1.0f)
        }
        // Subtle flashlight halo ahead at dusk/night
        if (dayFactor < 0.58f) {
            val fX = Math3D.forwardX(classicYaw)
            val fZ = Math3D.forwardZ(classicYaw)
            drawGroundLightPool(fX * 4.5f, fZ * 4.5f, 5.2f, 1.0f, 0.92f, 0.70f, 0.24f)
        }
    }

    private fun drawCharacterAccessories(
        spec: CharacterDetailSpec,
        x: Float, y: Float, z: Float,
        classicYaw: Float,
        headCenterY: Float,
        headTopY: Float,
        legSwingDeg: Float,
        backpackTier: BackpackTier
    ) {
        val fx = Math3D.forwardX(classicYaw)
        val fz = Math3D.forwardZ(classicYaw)
        val rx = Math3D.rightX(classicYaw)
        val rz = Math3D.rightZ(classicYaw)
        val fabric = textures.pair("tactical_fabric").albedo
        val metal = textures.pair("metal_rusted").albedo
        val gr = spec.gearR; val gg = spec.gearG; val gb = spec.gearB
        val ar = spec.accentR; val ag = spec.accentG; val ab = spec.accentB

        when (spec.headgear) {
            CharacterHeadgear.TACTICAL_HELMET, CharacterHeadgear.HEAVY_SHIELD_HELM, CharacterHeadgear.PILOT_HELMET ->
                drawBox(x, y + headTopY - 0.14f, z, classicYaw, 0.30f, 0.17f, 0.32f, gr, gg, gb, metal)
            CharacterHeadgear.CAP_VISOR -> {
                drawBox(x, y + headTopY - 0.08f, z, classicYaw, 0.28f, 0.11f, 0.28f, gr, gg, gb, fabric)
                drawBox(x + fx * 0.18f, y + headTopY - 0.10f, z + fz * 0.18f, classicYaw, 0.24f, 0.03f, 0.18f, ar, ag, ab, fabric)
            }
            CharacterHeadgear.BERET ->
                drawBox(x + rx * 0.03f, y + headTopY - 0.06f, z + rz * 0.03f, classicYaw, 0.30f, 0.09f, 0.28f, ar, ag, ab, fabric)
            CharacterHeadgear.SNIPER_HOOD, CharacterHeadgear.ARCTIC_FUR_HOOD, CharacterHeadgear.DESERT_SHEMAGH ->
                drawBox(x - fx * 0.03f, y + headTopY - 0.18f, z - fz * 0.03f, classicYaw, 0.32f, 0.28f, 0.30f, ar, ag, ab, fabric)
            else ->
                drawBox(x, y + headTopY - 0.12f, z, classicYaw, 0.29f, 0.14f, 0.29f, gr, gg, gb, metal)
        }
        if (spec.hasGlowingVisor) {
            drawBox(x + fx * 0.15f, y + headCenterY + 0.01f, z + fz * 0.15f, classicYaw, 0.22f, 0.06f, 0.06f, ar, ag, ab, textures.whiteTex, emissive = 0.92f)
        }
        // Tiered tactical backpack scaled by player's real BackpackTier!
        val packW = 0.32f + backpackTier.tier * 0.025f
        val packH = 0.42f + backpackTier.tier * 0.032f
        val packD = 0.16f + backpackTier.tier * 0.018f
        val bx = x - fx * (0.18f + packD * 0.36f)
        val bz = z - fz * (0.18f + packD * 0.36f)
        drawBox(bx, y + 0.92f, bz, classicYaw, packW, packH, packD, backpackTier.packR, backpackTier.packG, backpackTier.packB, fabric)
        drawBox(bx - fx * (packD * 0.42f), y + 0.96f, bz - fz * (packD * 0.42f), classicYaw, packW * 0.72f, 0.055f, 0.04f, backpackTier.accentR, backpackTier.accentG, backpackTier.accentB, textures.whiteTex, emissive = 0.35f)
        if (spec.backProp == CharacterBackProp.MED_CROSS_PACK) {
            val ex = bx - fx * (packD * 0.56f); val ez = bz - fz * (packD * 0.56f)
            drawBox(ex, y + 1.12f, ez, classicYaw, 0.14f, 0.045f, 0.03f, 0.96f, 0.20f, 0.20f, textures.whiteTex, emissive = 0.85f)
            drawBox(ex, y + 1.07f, ez, classicYaw, 0.045f, 0.14f, 0.03f, 0.96f, 0.20f, 0.20f, textures.whiteTex, emissive = 0.85f)
        }
        if (spec.hasShoulderPauldrons) {
            drawBox(x - rx * 0.28f, y + 1.32f, z - rz * 0.28f, classicYaw, 0.18f, 0.12f, 0.22f, gr, gg, gb, metal)
            drawBox(x + rx * 0.28f, y + 1.32f, z + rz * 0.28f, classicYaw, 0.18f, 0.12f, 0.22f, gr, gg, gb, metal)
        }
        if (spec.hasChestRig) {
            drawBox(x + fx * 0.16f, y + 1.10f, z + fz * 0.16f, classicYaw, 0.34f, 0.14f, 0.08f, ar, ag, ab, metal)
        }
        if (spec.hasScarfOrCollar) {
            drawBox(x, y + 1.39f, z, classicYaw, 0.28f, 0.08f, 0.26f, ar, ag, ab, fabric)
        }
        if (spec.hasKneePads) {
            val legFwd = sin(Math.toRadians(legSwingDeg.toDouble())).toFloat() * 0.16f
            drawBox(x - rx * 0.12f + fx * (0.09f + legFwd), y + 0.38f, z - rz * 0.12f + fz * (0.09f + legFwd), classicYaw, 0.11f, 0.11f, 0.06f, ar, ag, ab, metal)
            drawBox(x + rx * 0.12f + fx * (0.09f - legFwd), y + 0.38f, z + rz * 0.12f + fz * (0.09f - legFwd), classicYaw, 0.11f, 0.11f, 0.06f, ar, ag, ab, metal)
        }
    }

    /** Renders the dense downtown city around spawn: multi-story blocks, traffic lights, parked cars, & street props. */
    private fun renderDowntownCity(
        px: Float, pz: Float,
        concreteTex: Int, concreteNorm: Int,
        metalTex: Int, metalNorm: Int,
        roadTex: Int,
        barkTex: Int, barkNorm: Int,
        foliageTex: Int, foliageNorm: Int,
        hazardTex: Int, hazardNorm: Int,
        dayFactor: Float
    ) {
        // 1) Multi-story city buildings (facades, windows, awnings, rooftop parapets, AC units, glowing signs)
        for (cb in LastDawnWorldCatalog.citySceneryBuildings) {
            val bx = cb.worldX - px
            val bz = cb.worldZ - pz
            if (hypot(bx, bz) > activeDrawDist + 24f) continue
            renderSceneryBuilding(cb, bx, bz, concreteTex, concreteNorm, metalTex, metalNorm, dayFactor)
        }
        // 2) Cycling Traffic Lights at intersections (Red / Yellow / Green emissive lenses!)
        for (tl in LastDawnWorldCatalog.cityTrafficLights) {
            val tx = tl.worldX - px
            val tz = tl.worldZ - pz
            if (hypot(tx, tz) > activeDrawDist) continue
            renderTrafficLight(tl, tx, tz, metalTex, metalNorm)
        }
        // 3) Parked sedans, pickups, vans along curbs
        for (pc in LastDawnWorldCatalog.cityParkedCars) {
            val cx = pc.worldX - px
            val cz = pc.worldZ - pz
            if (hypot(cx, cz) > activeDrawDist) continue
            renderParkedCar(pc, cx, cz, metalTex, metalNorm, roadTex)
        }
        // 4) Streetlights, concrete Jersey barriers, boulevard trees, dumpsters, crates
        for (sp in LastDawnWorldCatalog.cityStreetProps) {
            val sx = sp.worldX - px
            val sz = sp.worldZ - pz
            if (hypot(sx, sz) > activeDrawDist) continue
            when (sp.kind) {
                "STREETLIGHT" -> {
                    val rad = Math.toRadians(sp.yaw.toDouble()).toFloat()
                    val armDx = cos(rad) * 1.15f
                    val armDz = sin(rad) * 1.15f
                    setMaterial(roughness = 0.42f, metallic = 0.65f, ao = 1f)
                    drawBox(sx, 0f, sz, sp.yaw, 0.22f, 6.4f, 0.22f, 0.30f, 0.32f, 0.36f, metalTex, normalTexId = metalNorm)
                    drawBox(sx + armDx * 0.55f, 6.2f, sz + armDz * 0.55f, sp.yaw, 1.45f, 0.14f, 0.22f, 0.30f, 0.32f, 0.36f, metalTex)
                    val lampOn = dayFactor < 0.78f
                    drawSoftBillboard(sx + armDx, 5.95f, sz + armDz, if (lampOn) 2.8f else 1.0f, 1.0f, 0.84f, 0.44f, alpha = if (lampOn) 0.82f else 0.32f)
                    if (lampOn) drawGroundLightPool(sx + armDx, sz + armDz, 6.4f, 1.0f, 0.80f, 0.40f, 0.30f)
                }
                "BARRIER" -> {
                    setMaterial(roughness = 0.68f, metallic = 0.08f, ao = 0.96f)
                    drawBox(sx, 0f, sz, sp.yaw, 3.2f, 1.05f, 0.68f, 0.72f, 0.70f, 0.66f, concreteTex, normalTexId = concreteNorm)
                    drawBox(sx, 0.58f, sz, sp.yaw, 3.24f, 0.26f, 0.72f, 0.95f, 0.32f, 0.18f, hazardTex, normalTexId = hazardNorm)
                }
                "TREE" -> {
                    setMaterial(roughness = 0.88f, metallic = 0f, ao = 0.92f)
                    drawMesh(treeTrunk, sx, 0f, sz, sp.yaw, 0.95f, 1.05f, 0.95f, 0.54f, 0.40f, 0.26f, barkTex, normalTexId = barkNorm)
                    drawMesh(treeCanopy, sx, 0f, sz, sp.yaw, 1.05f, 1.0f, 1.05f, 0.28f, 0.50f, 0.24f, foliageTex, normalTexId = foliageNorm)
                }
                "PINE" -> {
                    setMaterial(roughness = 0.88f, metallic = 0f, ao = 0.92f)
                    drawMesh(treeTrunk, sx, 0f, sz, sp.yaw, 0.95f, 1.2f, 0.95f, 0.46f, 0.34f, 0.22f, barkTex, normalTexId = barkNorm)
                    drawMesh(pineCanopy, sx, 0f, sz, sp.yaw, 1.05f, 1.15f, 1.05f, 0.20f, 0.42f, 0.22f, foliageTex, normalTexId = foliageNorm)
                }
                "DUMPSTER" -> {
                    setMaterial(roughness = 0.62f, metallic = 0.45f, ao = 0.94f)
                    drawBox(sx, 0f, sz, sp.yaw, 2.2f, 1.25f, 1.35f, 0.18f, 0.38f, 0.26f, metalTex, normalTexId = metalNorm)
                    drawBox(sx, 1.25f, sz, sp.yaw, 2.28f, 0.16f, 1.42f, 0.14f, 0.16f, 0.18f, metalTex)
                }
                "CRATE_STACK" -> {
                    val wc = textures.pair("wood_crate")
                    setMaterial(roughness = 0.78f, metallic = 0.04f, ao = 0.94f)
                    drawBox(sx, 0f, sz, sp.yaw, 1.3f, 1.1f, 1.3f, 0.74f, 0.56f, 0.34f, wc.albedo, normalTexId = wc.normal)
                    drawBox(sx + 0.35f, 1.1f, sz, sp.yaw + 22f, 0.9f, 0.85f, 0.9f, 0.68f, 0.50f, 0.30f, wc.albedo)
                }
            }
        }
    }

    private fun renderSceneryBuilding(
        cb: CitySceneryBuilding, bx: Float, bz: Float,
        concreteTex: Int, concreteNorm: Int,
        metalTex: Int, metalNorm: Int,
        dayFactor: Float
    ) {
        setMaterial(roughness = 0.80f, metallic = 0.08f, ao = 0.95f)
        // Foundation plinth + main structure
        drawBox(bx, 0f, bz, 0f, cb.width + 0.8f, 0.45f, cb.depth + 0.8f, 0.32f, 0.32f, 0.34f, concreteTex, normalTexId = concreteNorm)
        drawBox(bx, 0.45f, bz, 0f, cb.width, cb.height, cb.depth, cb.wallR, cb.wallG, cb.wallB, concreteTex, normalTexId = concreteNorm)
        // Rooftop parapet trim + AC unit
        drawBox(bx, cb.height + 0.45f, bz, 0f, cb.width + 0.5f, 0.55f, cb.depth + 0.5f, cb.wallR * 0.72f, cb.wallG * 0.72f, cb.wallB * 0.72f, concreteTex)
        drawBox(bx + cb.width * 0.2f, cb.height + 1.0f, bz, 0f, 2.2f, 1.2f, 1.8f, 0.42f, 0.44f, 0.48f, metalTex, normalTexId = metalNorm)
        // Ground-floor colorful shop awning facing street
        val awOffX = if (bx < 0f) cb.width * 0.5f + 0.6f else -(cb.width * 0.5f + 0.6f)
        drawBox(bx + awOffX, 3.0f, bz, 0f, 1.35f, 0.26f, cb.depth * 0.78f, cb.awningR, cb.awningG, cb.awningB, textures.pair("tactical_fabric").albedo)
        if (cb.hasSign) {
            drawBox(bx + awOffX * 0.88f, 4.1f, bz, 0f, 0.26f, 0.95f, cb.depth * 0.42f, cb.awningR, cb.awningG, cb.awningB, textures.whiteTex, emissive = 0.62f)
        }
        // Multi-floor window grid facing inward toward Central Blvd (warm amber sunset glow on some!)
        val winX = bx + (if (bx < 0f) cb.width * 0.5f + 0.06f else -(cb.width * 0.5f + 0.06f))
        val cols = 3
        for (fl in 1 until cb.floors) {
            val wy = 0.45f + fl * (cb.height / cb.floors) - 0.3f
            for (c in 0 until cols) {
                val wz = bz - cb.depth * 0.30f + c * (cb.depth * 0.30f)
                val lit = ((cb.id.hashCode() + fl * 31 + c * 17) and 3) == 0 && dayFactor < 0.82f
                drawBox(winX, wy, wz, 0f, 0.14f, 1.45f, 1.25f, if (lit) 1.0f else 0.18f, if (lit) 0.76f else 0.24f, if (lit) 0.36f else 0.34f, textures.whiteTex, emissive = if (lit) 0.78f else 0.08f)
            }
        }
    }

    private fun renderTrafficLight(tl: CityTrafficLight, tx: Float, tz: Float, metalTex: Int, metalNorm: Int) {
        val rad = Math.toRadians(tl.yaw.toDouble()).toFloat()
        val armX = cos(rad) * 1.4f
        val armZ = sin(rad) * 1.4f
        setMaterial(roughness = 0.40f, metallic = 0.70f, ao = 1f)
        drawBox(tx, 0f, tz, tl.yaw, 0.24f, 5.4f, 0.24f, 0.22f, 0.24f, 0.26f, metalTex, normalTexId = metalNorm)
        drawBox(tx + armX * 0.5f, 5.15f, tz + armZ * 0.5f, tl.yaw, 2.2f, 0.18f, 0.18f, 0.22f, 0.24f, 0.26f, metalTex)
        // Signal head box
        val hx = tx + armX
        val hz = tz + armZ
        drawBox(hx, 4.35f, hz, tl.yaw, 0.42f, 1.15f, 0.42f, 0.10f, 0.11f, 0.13f, metalTex)
        val cycle = ((elapsed + tl.phaseOffset) % 9f)
        val redOn = cycle < 4.0f
        val yellowOn = cycle >= 4.0f && cycle < 5.2f
        val greenOn = cycle >= 5.2f
        drawSoftBillboard(hx, 5.20f, hz, if (redOn) 0.95f else 0.35f, 1.0f, 0.16f, 0.12f, alpha = if (redOn) 0.95f else 0.22f)
        drawSoftBillboard(hx, 4.88f, hz, if (yellowOn) 0.90f else 0.32f, 1.0f, 0.80f, 0.12f, alpha = if (yellowOn) 0.95f else 0.20f)
        drawSoftBillboard(hx, 4.56f, hz, if (greenOn) 0.95f else 0.35f, 0.18f, 0.96f, 0.42f, alpha = if (greenOn) 0.95f else 0.22f)
    }

    private fun renderParkedCar(pc: CityParkedCar, cx: Float, cz: Float, metalTex: Int, metalNorm: Int, roadTex: Int) {
        val len = if (pc.isTruck) 4.9f else 4.2f
        val w = if (pc.isTruck) 2.05f else 1.88f
        val rad = Math.toRadians(pc.yaw.toDouble()).toFloat()
        val fwdX = sin(rad); val fwdZ = -cos(rad)
        val rightX = cos(rad); val rightZ = sin(rad)
        drawMesh(shadowDisc, cx, 0.03f, cz, pc.yaw, w * 1.15f, 1f, len * 0.85f, 0f, 0f, 0f, textures.shadowTex)
        setMaterial(roughness = 0.42f, metallic = 0.48f, ao = 0.96f)
        drawBox(cx, 0.34f, cz, pc.yaw, w, 0.72f, len, pc.r, pc.g, pc.b, metalTex, normalTexId = metalNorm)
        val cabZ = if (pc.isTruck) 0.35f else -0.15f
        val cabLen = if (pc.isTruck) 1.75f else 2.25f
        drawBox(cx + fwdX * cabZ, 1.04f, cz + fwdZ * cabZ, pc.yaw, w * 0.86f, 0.62f, cabLen, 0.16f, 0.22f, 0.30f, metalTex)
        // Taillights (subtle crimson)
        drawBox(cx - fwdX * (len * 0.50f), 0.62f, cz - fwdZ * (len * 0.50f), pc.yaw, w * 0.72f, 0.14f, 0.12f, 0.95f, 0.16f, 0.12f, textures.whiteTex, emissive = 0.28f)
        // 4 Rounded wheels
        for ((ox, oz) in listOf(-w * 0.48f to -len * 0.31f, w * 0.48f to -len * 0.31f, -w * 0.48f to len * 0.31f, w * 0.48f to len * 0.31f)) {
            val wx = cx + rightX * ox + fwdX * oz
            val wz = cz + rightZ * ox + fwdZ * oz
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, wx, 0.34f, wz)
            Matrix.rotateM(modelMatrix, 0, pc.yaw, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, 90f, 0f, 0f, 1f)
            Matrix.scaleM(modelMatrix, 0, 0.68f, 0.32f, 0.68f)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            bindAndDraw(wheelMesh, roadTex, 0.14f, 0.14f, 0.16f, 0f, 0)
        }
    }

    private fun glbGroundOffset(asset: String, loaded: GlbModelLoader.LoadedGlbAsset): Float =
        glbGroundOffsetCache.getOrPut(asset) {
            val minY = if (loaded.parts.isNotEmpty()) loaded.parts.minOf { it.minY } else 0f
            if (minY.isFinite() && abs(minY) < 2.0f) -minY else 0f
        }

    /** Renders a GLB character/zombie using exact classic centered shoulder/hip pivots and grounding! */
    private fun drawGlbArticulated(
        asset: String,
        x: Float, y: Float, z: Float,
        yaw: Float, scale: Float,
        r: Float, g: Float, b: Float,
        swingDeg: Float,
        isZombie: Boolean = false
    ) {
        drawMesh(shadowDisc, x, 0.03f, z, 0f, scale * 1.15f, 1f, scale * 1.15f, 0f, 0f, 0f, textures.shadowTex)
        val loaded = glbCache[asset]
        if (loaded == null || loaded.mesh.vertexCount == 0) {
            drawBox(x, y, z, yaw, 0.9f * scale, 1.75f * scale, 0.65f * scale, r, g, b, textures.whiteTex)
            return
        }
        val groundedY = y + glbGroundOffset(asset, loaded) * scale
        val texId = if (loaded.textureId != 0) loaded.textureId else textures.whiteTex
        setMaterial(roughness = 0.58f, metallic = 0.16f, ao = 1f)
        if (loaded.parts.size > 1) {
            val zArmBase = if (isZombie) -36f else 0f
            for (part in loaded.parts) {
                val lower = part.name.lowercase()
                val angle = when {
                    lower.contains("leg_l") || lower.contains("left_leg") || (lower.contains("leg") && lower.contains("_l")) -> swingDeg
                    lower.contains("leg_r") || lower.contains("right_leg") || (lower.contains("leg") && lower.contains("_r")) -> -swingDeg
                    lower.contains("arm_l") || lower.contains("left_arm") || (lower.contains("arm") && lower.contains("_l")) -> zArmBase - swingDeg * 0.68f
                    lower.contains("arm_r") || lower.contains("right_arm") || (lower.contains("arm") && lower.contains("_r")) -> zArmBase + swingDeg * 0.68f
                    else -> if (isZombie) 6f else 0f
                }
                val pivotY = when {
                    lower.contains("arm") -> part.maxY - 0.06f
                    lower.contains("leg") -> part.maxY - 0.04f
                    else -> part.minY
                }
                drawGlbPartAroundPivot(
                    part = part,
                    texId = if (part.isEmissive) textures.whiteTex else texId,
                    normalTexId = 0,
                    x = x, y = groundedY, z = z,
                    yaw = yaw, pitchDeg = angle, rollDeg = 0f, scale = scale,
                    pivX = part.centerX, pivY = pivotY, pivZ = part.centerZ,
                    r = r, g = g, b = b,
                    emissive = if (part.isEmissive) 0.85f else 0f
                )
            }
        } else {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, x, groundedY, z)
            Matrix.rotateM(modelMatrix, 0, yaw, 0f, 1f, 0f)
            Matrix.scaleM(modelMatrix, 0, scale, scale, scale)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            bindAndDraw(loaded.mesh, texId, r, g, b, 0f)
        }
    }

    /** Exact classic OpenGL transform order matching CharacterRigAndWeaponAttachment! */
    private fun drawGlbPartAroundPivot(
        part: ParsedGlbPart,
        texId: Int,
        normalTexId: Int,
        x: Float, y: Float, z: Float,
        yaw: Float, pitchDeg: Float, rollDeg: Float, scale: Float,
        pivX: Float, pivY: Float, pivZ: Float,
        r: Float, g: Float, b: Float,
        emissive: Float = 0f,
        extraYawDeg: Float = 0f
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.rotateM(modelMatrix, 0, yaw, 0f, 1f, 0f)
        if (rollDeg != 0f) Matrix.rotateM(modelMatrix, 0, rollDeg, 0f, 0f, 1f)
        Matrix.scaleM(modelMatrix, 0, scale, scale, scale)
        Matrix.translateM(modelMatrix, 0, pivX, pivY, pivZ)
        if (extraYawDeg != 0f) Matrix.rotateM(modelMatrix, 0, extraYawDeg, 0f, 1f, 0f)
        if (pitchDeg != 0f) Matrix.rotateM(modelMatrix, 0, pitchDeg, 1f, 0f, 0f)
        Matrix.translateM(modelMatrix, 0, -pivX, -pivY, -pivZ)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        bindAndDraw(part.mesh, texId, r, g, b, emissive, normalTexId)
    }

    private fun drawMeshPitched(
        mesh: SimpleMesh, x: Float, y: Float, z: Float,
        yaw: Float, pitchDeg: Float, rollDeg: Float, scale: Float,
        r: Float, g: Float, b: Float,
        texId: Int, normalTexId: Int = 0,
        extraYawDeg: Float = 0f
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.rotateM(modelMatrix, 0, yaw, 0f, 1f, 0f)
        if (extraYawDeg != 0f) Matrix.rotateM(modelMatrix, 0, extraYawDeg, 0f, 1f, 0f)
        if (rollDeg != 0f) Matrix.rotateM(modelMatrix, 0, rollDeg, 0f, 0f, 1f)
        if (pitchDeg != 0f) Matrix.rotateM(modelMatrix, 0, pitchDeg, 1f, 0f, 0f)
        Matrix.scaleM(modelMatrix, 0, scale, scale, scale)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        bindAndDraw(mesh, texId, r, g, b, 0f, normalTexId)
    }

    private fun drawBoxPitched(
        x: Float, y: Float, z: Float, yaw: Float, pitchDeg: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float,
        texId: Int, emissive: Float = 0f
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.rotateM(modelMatrix, 0, yaw, 0f, 1f, 0f)
        if (pitchDeg != 0f) Matrix.rotateM(modelMatrix, 0, pitchDeg, 1f, 0f, 0f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        bindAndDraw(unitBox, texId, r, g, b, emissive, 0)
    }

    private fun drawGlbStatic(
        asset: String, x: Float, y: Float, z: Float, yaw: Float, scale: Float,
        r: Float, g: Float, b: Float, metallic: Float = 0.25f, roughness: Float = 0.50f
    ) {
        val loaded = glbCache[asset] ?: return
        val texId = if (loaded.textureId != 0) loaded.textureId else textures.whiteTex
        setMaterial(roughness = roughness, metallic = metallic, ao = 1f)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.rotateM(modelMatrix, 0, yaw, 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, scale, scale, scale)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        bindAndDraw(loaded.mesh, texId, r, g, b, 0f)
    }

    private fun drawSoftBillboard(x: Float, y: Float, z: Float, size: Float, r: Float, g: Float, b: Float, alpha: Float) {
        GLES20.glDepthMask(false)
        val dx = curCamX - x
        val dz = curCamZ - z
        val yawDeg = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, size, size, 1f)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniform1f(uSoftDisc, 1f)
        GLES20.glUniform1f(uAlpha, alpha)
        bindAndDraw(billboardQuad, textures.whiteTex, r, g, b, 1f)
        GLES20.glUniform1f(uSoftDisc, 0f)
        GLES20.glUniform1f(uAlpha, 1f)
        GLES20.glDepthMask(true)
    }

    private fun drawGroundLightPool(x: Float, z: Float, size: Float, r: Float, g: Float, b: Float, alpha: Float) {
        GLES20.glDepthMask(false)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, 0.08f, z)
        Matrix.scaleM(modelMatrix, 0, size, 1f, size)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniform1f(uSoftDisc, 1f)
        GLES20.glUniform1f(uAlpha, alpha)
        bindAndDraw(flatQuadY, textures.whiteTex, r, g, b, 1f)
        GLES20.glUniform1f(uSoftDisc, 0f)
        GLES20.glUniform1f(uAlpha, 1f)
        GLES20.glDepthMask(true)
    }

    private fun drawGroundRing(x: Float, z: Float, size: Float, r: Float, g: Float, b: Float, alpha: Float) {
        GLES20.glDepthMask(false)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, 0.09f, z)
        Matrix.scaleM(modelMatrix, 0, size, 1f, size)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniform1f(uSoftDisc, 2f)
        GLES20.glUniform1f(uAlpha, alpha)
        bindAndDraw(flatQuadY, textures.whiteTex, r, g, b, 1f)
        GLES20.glUniform1f(uSoftDisc, 0f)
        GLES20.glUniform1f(uAlpha, 1f)
        GLES20.glDepthMask(true)
    }

    private fun setMaterial(roughness: Float, metallic: Float, ao: Float) {
        GLES20.glUniform1f(uRoughness, roughness)
        GLES20.glUniform1f(uMetallic, metallic)
        GLES20.glUniform1f(uAo, ao)
    }

    private fun drawBox(
        x: Float, y: Float, z: Float, yaw: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float,
        texId: Int, emissive: Float = 0f, normalTexId: Int = 0
    ) {
        drawMesh(unitBox, x, y, z, yaw, sx, sy, sz, r, g, b, texId, emissive, normalTexId)
    }

    private fun drawMesh(
        mesh: SimpleMesh, x: Float, y: Float, z: Float, yaw: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float,
        texId: Int, emissive: Float = 0f, normalTexId: Int = 0
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        if (yaw != 0f) Matrix.rotateM(modelMatrix, 0, yaw, 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        bindAndDraw(mesh, texId, r, g, b, emissive, normalTexId)
    }

    private fun bindAndDraw(
        mesh: SimpleMesh, texId: Int,
        r: Float, g: Float, b: Float,
        emissive: Float, normalTexId: Int = 0
    ) {
        GLES20.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
        GLES20.glUniform3f(uTint, r, g, b)
        GLES20.glUniform1f(uEmissive, emissive)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glUniform1i(uTex, 0)

        val useNorm = allowNormalMaps && normalTexId != 0 && normalTexId != textures.flatNormalTex
        GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, if (useNorm) normalTexId else textures.flatNormalTex)
        GLES20.glUniform1i(uNormalTex, 1)
        GLES20.glUniform1f(uUseNormal, if (useNorm) 1.0f else 0.0f)

        val vb = mesh.vertexBuffer
        vb.position(0)
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, SimpleMesh.STRIDE_BYTES, vb)
        vb.position(3)
        GLES20.glEnableVertexAttribArray(aNormal)
        GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, SimpleMesh.STRIDE_BYTES, vb)
        vb.position(6)
        GLES20.glEnableVertexAttribArray(aUv)
        GLES20.glVertexAttribPointer(aUv, 2, GLES20.GL_FLOAT, false, SimpleMesh.STRIDE_BYTES, vb)
        vb.position(8)
        GLES20.glEnableVertexAttribArray(aColor)
        GLES20.glVertexAttribPointer(aColor, 3, GLES20.GL_FLOAT, false, SimpleMesh.STRIDE_BYTES, vb)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
    }

    private fun buildShaderProgram(vs: String, fs: String): Int {
        fun compile(type: Int, src: String): Int {
            val sh = GLES20.glCreateShader(type)
            GLES20.glShaderSource(sh, src)
            GLES20.glCompileShader(sh)
            return sh
        }
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, compile(GLES20.GL_VERTEX_SHADER, vs))
        GLES20.glAttachShader(prog, compile(GLES20.GL_FRAGMENT_SHADER, fs))
        GLES20.glLinkProgram(prog)
        return prog
    }

    companion object {
        private const val VERT_SHADER = """
            uniform mat4 uMvp;
            uniform mat4 uModel;
            attribute vec3 aPos;
            attribute vec3 aNormal;
            attribute vec2 aUv;
            attribute vec3 aColor;
            varying vec3 vNormal;
            varying vec3 vWorldPos;
            varying vec2 vUv;
            varying vec3 vColor;
            varying float vDist;
            void main() {
                vec4 worldPos = uModel * vec4(aPos, 1.0);
                vec4 pos = uMvp * vec4(aPos, 1.0);
                vWorldPos = worldPos.xyz;
                vNormal = mat3(uModel) * aNormal;
                vUv = aUv;
                vColor = aColor;
                vDist = length(pos.xyz);
                gl_Position = pos;
            }
        """

        private const val FRAG_SHADER = """
            precision mediump float;
            uniform sampler2D uTex;
            uniform sampler2D uNormalTex;
            uniform float uUseNormal;
            uniform vec3 uTint;
            uniform vec3 uLightDir;
            uniform vec3 uLightColor;
            uniform vec3 uSkyColor;
            uniform vec3 uGroundColor;
            uniform float uAmbient;
            uniform vec3 uFogColor;
            uniform float uFogDensity;
            uniform float uEmissive;
            uniform vec3 uCamPos;
            uniform float uRoughness;
            uniform float uMetallic;
            uniform float uAo;
            uniform float uAlpha;
            uniform float uSoftDisc;
            uniform float uRimStrength;
            uniform float uSpecStrength;
            uniform float uToneMap;
            varying vec3 vNormal;
            varying vec3 vWorldPos;
            varying vec2 vUv;
            varying vec3 vColor;
            varying float vDist;
            void main() {
                if (uSoftDisc > 0.5) {
                    float d = length(vUv - vec2(0.5)) * 2.0;
                    if (uSoftDisc < 1.5) {
                        float a = smoothstep(1.0, 0.05, d) * uAlpha;
                        if (a < 0.02) discard;
                        gl_FragColor = vec4(uTint * vColor, a);
                        return;
                    } else {
                        float ring = smoothstep(0.62, 0.78, d) * smoothstep(1.0, 0.88, d);
                        float a = ring * uAlpha;
                        if (a < 0.02) discard;
                        gl_FragColor = vec4(uTint, a);
                        return;
                    }
                }
                vec4 tex = texture2D(uTex, vUv);
                if (tex.a < 0.08) discard;
                vec3 n = normalize(vNormal);
                if (uUseNormal > 0.5) {
                    vec3 nm = texture2D(uNormalTex, vUv).rgb * 2.0 - 1.0;
                    n = normalize(n + vec3(nm.x, nm.z * 0.28, nm.y) * 0.58);
                }
                vec3 L = normalize(uLightDir);
                vec3 V = normalize(uCamPos - vWorldPos);
                vec3 H = normalize(L + V);
                float diff = max(dot(n, L), 0.0);
                vec3 hemi = mix(uGroundColor, uSkyColor, n.y * 0.5 + 0.5) * uAmbient;
                float specPow = mix(96.0, 12.0, uRoughness);
                float spec = pow(max(dot(n, H), 0.0), specPow) * (1.0 - uRoughness * 0.7) * (0.28 + uMetallic * 0.9) * uSpecStrength;
                float rim = pow(1.0 - max(dot(n, V), 0.0), 3.0) * uRimStrength;
                vec3 albedo = tex.rgb * vColor * uTint;
                vec3 lit = albedo * (hemi + diff * uLightColor * 1.15) * uAo + (uLightColor * spec) + (uSkyColor * rim);
                vec3 col = mix(lit, albedo, uEmissive);
                if (uToneMap > 0.5) {
                    col = (col * (2.51 * col + 0.03)) / (col * (2.43 * col + 0.59) + 0.14);
                    float lum = dot(col, vec3(0.299, 0.587, 0.114));
                    col = mix(vec3(lum), col, 1.12);
                }
                float fog = clamp(1.0 - exp(-uFogDensity * uFogDensity * vDist * vDist), 0.0, 1.0);
                gl_FragColor = vec4(mix(col, uFogColor, fog), tex.a * uAlpha);
            }
        """
    }
}
