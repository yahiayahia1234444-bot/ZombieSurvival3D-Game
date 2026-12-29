package com.example.lastdawn.engine

import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.engine.GlbModelLoader
import com.example.engine.MeshBuilder
import com.example.engine.ProceduralTextures
import com.example.engine.SimpleMesh
import com.example.game.model.GraphicsTier
import com.example.lastdawn.model.DoorLockType
import com.example.lastdawn.model.EnterableBuildingDef
import com.example.lastdawn.model.LastDawnStoryCatalog
import com.example.lastdawn.model.LastDawnSurvivalCatalog
import com.example.lastdawn.model.LastDawnVehicleKind
import com.example.lastdawn.model.LastDawnWeather
import com.example.lastdawn.model.LastDawnWorldCatalog
import com.example.lastdawn.model.LastDawnZombieType
import com.example.lastdawn.model.QuestStatus
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * Real-time OpenGL ES 2.0 renderer for THE LAST DAWN – OPEN WORLD SURVIVAL.
 * Uses camera-relative coordinates (subtracting player worldX/worldZ on CPU) to guarantee
 * rock-solid precision across the full 300,000 × 300,000 sector-streaming coordinate space.
 * Loads real bundled .glb character/zombie/weapon/chest models and PBR textures from assets/.
 */
class LastDawnGlRenderer(
    private val context: Context,
    private val simulation: LastDawnSimulation,
    private val onHudSnapshot: (LastDawnHudSnapshot) -> Unit
) : GLSurfaceView.Renderer {

    @Volatile var graphicsTier: GraphicsTier = GraphicsTier.STANDARD
    @Volatile var dayNightEnabled: Boolean = true
    @Volatile var cameraPitchDeg: Float = 18f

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
    private var uAmbient = 0
    private var uFogColor = 0
    private var uFogDensity = 0
    private var uEmissive = 0

    private val textures = ProceduralTextures()
    private val glbCache = HashMap<String, GlbModelLoader.LoadedGlbAsset?>()

    // Reusable procedural meshes (vehicles, props, walls, ground, beacons)
    private lateinit var unitBox: SimpleMesh
    private lateinit var unitGround: SimpleMesh
    private lateinit var treeTrunk: SimpleMesh
    private lateinit var treeCanopy: SimpleMesh
    private lateinit var pineCanopy: SimpleMesh
    private lateinit var shadowDisc: SimpleMesh
    private lateinit var beaconPillar: SimpleMesh

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    private var lastFrameNs = System.nanoTime()
    private var hudAccum = 0f
    private var elapsed = 0f
    private val rng = Random(99)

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
        uAmbient = GLES20.glGetUniformLocation(program, "uAmbient")
        uFogColor = GLES20.glGetUniformLocation(program, "uFogColor")
        uFogDensity = GLES20.glGetUniformLocation(program, "uFogDensity")
        uEmissive = GLES20.glGetUniformLocation(program, "uEmissive")

        textures.ensureBuilt(graphicsTier.textureSize.coerceAtMost(512), graphicsTier.useMipmaps, context)
        buildCoreMeshes()
        preloadGlbAssets()
        lastFrameNs = System.nanoTime()
    }

    private fun buildCoreMeshes() {
        unitBox = MeshBuilder(128).apply {
            addBox(0f, 0.5f, 0f, 1f, 1f, 1f, 1f, 1f, 1f, uvScale = 0.8f, topTint = 1.0f, sideTint = 0.9f)
        }.build()
        unitGround = MeshBuilder(128).apply {
            addTiledGround(0f, 0f, 0f, 260f, 260f, 28f, 28f, 1f, 1f, 1f)
        }.build()
        treeTrunk = MeshBuilder(128).apply {
            addTaperedCylinderY(0f, 0f, 0f, 0.34f, 0.22f, 3.4f, 8, 1f, 1f, 1f)
        }.build()
        treeCanopy = MeshBuilder(256).apply {
            addEllipsoid(0f, 4.4f, 0f, 2.3f, 2.0f, 2.3f, 10, 7, 1f, 1f, 1f)
        }.build()
        pineCanopy = MeshBuilder(192).apply {
            addPyramid(0f, 2.2f, 0f, 2.0f, 2.8f, 6, 1f, 1f, 1f)
            addPyramid(0f, 4.0f, 0f, 1.55f, 2.6f, 6, 1f, 1f, 1f)
        }.build()
        shadowDisc = MeshBuilder(64).apply {
            addQuad(-0.75f, 0.03f, -0.75f, 0f, 0f, 0.75f, 0.03f, -0.75f, 1f, 0f, 0.75f, 0.03f, 0.75f, 1f, 1f, -0.75f, 0.03f, 0.75f, 0f, 1f, 0f, 1f, 0f, 0f, 0f, 0f)
        }.build()
        beaconPillar = MeshBuilder(64).apply {
            addTaperedCylinderY(0f, 0f, 0f, 0.35f, 0.08f, 10f, 6, 1f, 1f, 1f)
        }.build()
    }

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
        val aspect = width.toFloat() / height.coerceAtLeast(1).toFloat()
        Matrix.perspectiveM(projMatrix, 0, 56f, aspect, 0.25f, graphicsTier.drawDistance.coerceAtLeast(120f))
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNs) / 1_000_000_000.0).toFloat().coerceIn(0.001f, 0.05f)
        lastFrameNs = now
        elapsed += dt

        val snap = simulation.step(dt)
        hudAccum += dt
        if (hudAccum >= 0.10f) {
            hudAccum = 0f
            onHudSnapshot(snap)
        }

        val state = simulation.state
        val px = state.worldX
        val pz = state.worldZ
        val insideBldg = state.insideBuildingId?.let { LastDawnWorldCatalog.buildingById(it) }
        val reg = LastDawnWorldCatalog.regionAt(px, pz)
        val weather = simulation.weatherOverride ?: state.weather

        // Day/night solar curve
        val hour = if (dayNightEnabled) state.timeOfDayHours else 12f
        val sunElev = sin(((hour - 6f) / 12f) * PI).toFloat().coerceIn(-0.4f, 1.0f)
        val dayFactor = ((sunElev + 0.15f) / 1.15f).coerceIn(0f, 1f)
        val stormFlash = if (weather == LastDawnWeather.STORM && sin(elapsed * 2.7f) > 0.992f) 0.55f else 0f

        val skyR: Float
        val skyG: Float
        val skyB: Float
        val fogDensity: Float
        if (insideBldg != null) {
            skyR = 0.08f; skyG = 0.09f; skyB = 0.11f
            fogDensity = 0.015f
        } else {
            val duskBoost = (1f - abs(sunElev) * 2.4f).coerceIn(0f, 1f)
            val overcast = if (weather == LastDawnWeather.RAIN || weather == LastDawnWeather.STORM || weather == LastDawnWeather.FOG) 0.65f else 1f
            skyR = (reg.biome.fogR * (0.22f + 0.78f * dayFactor) * overcast + duskBoost * 0.22f + stormFlash).coerceIn(0f, 1f)
            skyG = (reg.biome.fogG * (0.24f + 0.76f * dayFactor) * overcast + duskBoost * 0.10f + stormFlash).coerceIn(0f, 1f)
            skyB = (reg.biome.fogB * (0.30f + 0.70f * dayFactor) * overcast + stormFlash).coerceIn(0f, 1f)
            fogDensity = when (weather) {
                LastDawnWeather.FOG -> 0.022f
                LastDawnWeather.STORM -> 0.018f
                LastDawnWeather.RAIN -> 0.014f
                LastDawnWeather.CLOUDY -> 0.011f
                LastDawnWeather.CLEAR -> 0.0082f
            }
        }

        GLES20.glClearColor(skyR, skyG, skyB, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        GLES20.glUseProgram(program)

        // Camera (3rd person chase behind player or vehicle with player-controlled zoom)
        val mounted = state.mountedVehicleId != null
        val userZoom = state.cameraDistance.coerceIn(5.2f, 14.5f)
        val camDist = if (insideBldg != null) (userZoom * 0.88f).coerceAtMost(9.5f) else if (mounted) userZoom + 2.4f else userZoom
        val camH = if (insideBldg != null) 5.2f else if (mounted) 4.9f else (3.3f + simulation.playerY * 0.4f + (userZoom - 8.2f) * 0.16f).coerceIn(2.6f, 6.2f)
        val yawRad = Math.toRadians(state.yaw.toDouble()).toFloat()
        val fwdX = sin(yawRad)
        val fwdZ = -cos(yawRad)
        val eyeX = -fwdX * camDist
        val eyeZ = -fwdZ * camDist
        Matrix.setLookAtM(viewMatrix, 0, eyeX, camH, eyeZ, fwdX * 4f, 1.35f + simulation.playerY * 0.5f, fwdZ * 4f, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        // Set global lighting & fog uniforms
        val amb = if (insideBldg != null) 0.56f else (0.28f + dayFactor * 0.36f + stormFlash * 0.25f)
        val lR = if (insideBldg != null) 0.96f else (0.55f + dayFactor * 0.45f)
        val lG = if (insideBldg != null) 0.92f else (0.52f + dayFactor * 0.42f)
        val lB = if (insideBldg != null) 0.85f else (0.62f + dayFactor * 0.28f)
        GLES20.glUniform3f(uLightDir, 0.42f, (0.35f + sunElev * 0.65f).coerceAtLeast(0.25f), 0.32f)
        GLES20.glUniform3f(uLightColor, lR, lG, lB)
        GLES20.glUniform1f(uAmbient, amb)
        GLES20.glUniform3f(uFogColor, skyR, skyG, skyB)
        GLES20.glUniform1f(uFogDensity, fogDensity)

        if (insideBldg != null) {
            renderInterior(insideBldg, state.currentFloor, px, pz)
        } else {
            renderExterior(px, pz, reg.biome.pbrGround, reg.biome.pbrRoad, reg.biome.groundR, reg.biome.groundG, reg.biome.groundB, dayFactor)
        }

        // Render player character (with live jump height & crouch scaling!)
        if (!mounted) {
            val bob = if (simulation.playerY <= 0.02f && hypot(simulation.moveX, simulation.moveY) > 0.1f) abs(sin(simulation.playerAnimPhase)) * 0.09f else 0f
            val py = simulation.playerY + bob
            val crouchScale = if (simulation.crouching) 0.80f else 1.0f
            drawGlbOrBox("survivor_male_tactical.glb", 0f, py, 0f, state.yaw + 180f, crouchScale, 0.35f, 0.72f, 0.62f)
            val weapon = LastDawnSurvivalCatalog.weaponById(state.equippedWeaponId)
            if (!weapon.isMelee) {
                val wx = sin(yawRad) * 0.45f + cos(yawRad) * 0.34f
                val wz = -cos(yawRad) * 0.45f + sin(yawRad) * 0.34f
                drawGlbOrBox(weapon.glbAsset, wx, py + 1.15f * crouchScale, wz, state.yaw, 0.95f, 0.75f, 0.78f, 0.82f)
            }
            if (simulation.muzzleFlashTimer > 0f) {
                drawBox(sin(yawRad) * 1.1f, py + 1.25f, -cos(yawRad) * 1.1f, 0f, 0.36f, 0.36f, 0.36f, 1f, 0.88f, 0.35f, textures.whiteTex, emissive = 1.0f)
            }
        }

        // Render active companion
        state.activeCompanionId?.let { cid ->
            LastDawnStoryCatalog.companionById(cid)?.let { comp ->
                val cx = simulation.companionX - px
                val cz = simulation.companionZ - pz
                if (hypot(cx, cz) < 85f) {
                    drawGlbOrBox(comp.glbAsset, cx, 0f, cz, simulation.companionYaw + 180f, 0.98f, 0.25f, 0.75f, 0.92f)
                }
            }
        }

        // Render active zombies on same interior/floor
        val curIn = state.insideBuildingId
        val curFloor = state.currentFloor
        for (z in simulation.zombies) {
            if (z.insideBuildingId != curIn || z.floor != curFloor) continue
            val rx = z.x - px
            val rz = z.z - pz
            if (hypot(rx, rz) > graphicsTier.drawDistance) continue
            val sway = abs(sin(z.animPhase)) * 0.08f
            val r = if (z.type == LastDawnZombieType.MUTANT) 0.45f else if (z.type.isBoss) 0.95f else 0.78f
            val g = if (z.type == LastDawnZombieType.MUTANT) 0.92f else if (z.type.isBoss) 0.32f else 0.82f
            val b = if (z.type.isBoss) 0.28f else 0.76f
            drawGlbOrBox(z.type.glbAsset, rx, sway, rz, z.yaw + 180f, z.type.scale, r, g, b)
            // Boss phase visual aura (Phase 2 = amber, Phase 3 = crimson pulse)
            if (z.type.isBoss && z.bossPhase >= 2) {
                val pulse = 1.0f + sin(elapsed * 6f) * 0.2f
                val ar = if (z.bossPhase >= 3) 1.0f else 1.0f
                val ag = if (z.bossPhase >= 3) 0.16f else 0.68f
                val ab = if (z.bossPhase >= 3) 0.14f else 0.12f
                drawBox(rx, 0.08f, rz, elapsed * 50f, 2.2f * pulse, 0.12f, 2.2f * pulse, ar, ag, ab, textures.whiteTex, emissive = 0.85f)
            }
            // HP bar floating above damaged zombies/bosses
            if (z.hp < z.maxHp || z.type.isBoss) {
                val ratio = (z.hp.toFloat() / z.maxHp.coerceAtLeast(1)).coerceIn(0f, 1f)
                drawBox(rx, z.type.scale * 2.25f, rz, 0f, 1.15f * ratio, 0.14f, 0.14f, 0.96f, 0.24f, 0.20f, textures.whiteTex, emissive = 0.85f)
            }
        }

        // Render tracers
        for (t in simulation.tracers) {
            val mx = ((t.x1 + t.x2) * 0.5f) - px
            val mz = ((t.z1 + t.z2) * 0.5f) - pz
            val len = hypot(t.x2 - t.x1, t.z2 - t.z1).coerceAtLeast(0.5f)
            val ang = Math.toDegrees(atan2((t.x2 - t.x1).toDouble(), (-(t.z2 - t.z1)).toDouble())).toFloat()
            val tr = if (t.isPlasma) 0.25f else 1.0f
            val tg = if (t.isPlasma) 0.92f else 0.85f
            val tb = if (t.isPlasma) 1.0f else 0.32f
            drawBox(mx, 1.28f, mz, ang, 0.10f, 0.10f, len, tr, tg, tb, textures.whiteTex, emissive = 1.0f)
        }

        // Render rain streaks outdoors
        if (insideBldg == null && (weather == LastDawnWeather.RAIN || weather == LastDawnWeather.STORM)) {
            val drops = when (graphicsTier) {
                GraphicsTier.SMOOTH -> 22
                GraphicsTier.STANDARD -> 38
                else -> 58
            }
            for (i in 0 until drops) {
                val rx = sin(i * 12.7f + elapsed * 0.3f) * 24f
                val rz = cos(i * 9.3f + elapsed * 0.2f) * 24f
                val ry = ((18f - ((elapsed * 22f + i * 3.1f) % 18f)))
                drawBox(rx, ry, rz, 0f, 0.05f, 1.25f, 0.05f, 0.72f, 0.84f, 0.98f, textures.whiteTex, emissive = 0.45f)
            }
        }
    }

    private fun renderExterior(px: Float, pz: Float, pbrGround: String, pbrRoad: String, gr: Float, gg: Float, gb: Float, dayFactor: Float) {
        val gPair = textures.pair(pbrGround)
        val rPair = textures.pair(pbrRoad)
        val cPair = textures.pair("concrete")
        val bPair = textures.pair("bark")
        val fPair = textures.pair("foliage")
        val mPair = textures.pair("metal_rusted")
        val fabricPair = textures.pair("tactical_fabric")

        // Ground sheet following camera cleanly (albedo + normal map!)
        drawMesh(unitGround, 0f, 0f, 0f, 0f, 1f, 1f, 1f, gr, gg, gb, gPair.albedo, normalTexId = gPair.normal)

        // Water bodies (Whisper River & Crystal Lake with subtle animated shimmer)
        for (wb in LastDawnWorldCatalog.waterBodies) {
            val wx = wb.centerX - px
            val wz = wb.centerZ - pz
            if (hypot(wx, wz) > maxOf(wb.width, wb.depth) * 0.6f + graphicsTier.drawDistance) continue
            val wave = 0.04f * sin(elapsed * 2.1f)
            drawBox(wx, 0.02f + wave, wz, 0f, wb.width, 0.08f, wb.depth, 0.14f, 0.44f, 0.58f, rPair.albedo, emissive = 0.16f, normalTexId = rPair.normal)
        }

        // Bridges spanning Whisper River (steel deck + guard rails)
        for (br in LastDawnWorldCatalog.bridges) {
            val mx = ((br.x1 + br.x2) * 0.5f) - px
            val mz = ((br.z1 + br.z2) * 0.5f) - pz
            val len = hypot(br.x2 - br.x1, br.z2 - br.z1)
            if (hypot(mx, mz) > len * 0.6f + graphicsTier.drawDistance) continue
            val yaw = Math.toDegrees(atan2((br.x2 - br.x1).toDouble(), (-(br.z2 - br.z1)).toDouble())).toFloat()
            drawBox(mx, 0.65f, mz, yaw, br.width, 0.55f, len, 0.56f, 0.58f, 0.60f, cPair.albedo, normalTexId = cPair.normal)
            drawBox(mx, 1.35f, mz - br.width * 0.46f, yaw, 0.35f, 1.1f, len, 0.42f, 0.45f, 0.48f, mPair.albedo, normalTexId = mPair.normal)
            drawBox(mx, 1.35f, mz + br.width * 0.46f, yaw, 0.35f, 1.1f, len, 0.42f, 0.45f, 0.48f, mPair.albedo, normalTexId = mPair.normal)
        }

        // Tunnel arch portals
        for (tn in LastDawnWorldCatalog.tunnels) {
            val tx = tn.worldX - px
            val tz = tn.worldZ - pz
            if (hypot(tx, tz) > graphicsTier.drawDistance + 24f) continue
            drawBox(tx - tn.width * 0.45f, 0f, tz, tn.yaw, 2.2f, 5.8f, 6.5f, 0.34f, 0.36f, 0.38f, cPair.albedo, normalTexId = cPair.normal)
            drawBox(tx + tn.width * 0.45f, 0f, tz, tn.yaw, 2.2f, 5.8f, 6.5f, 0.34f, 0.36f, 0.38f, cPair.albedo, normalTexId = cPair.normal)
            drawBox(tx, 5.6f, tz, tn.yaw, tn.width + 2.4f, 1.4f, 6.5f, 0.30f, 0.32f, 0.34f, mPair.albedo, normalTexId = mPair.normal)
        }

        // Connected roads (albedo + normal map!)
        for (rd in LastDawnWorldCatalog.roads) {
            val mx = ((rd.x1 + rd.x2) * 0.5f) - px
            val mz = ((rd.z1 + rd.z2) * 0.5f) - pz
            val len = hypot(rd.x2 - rd.x1, rd.z2 - rd.z1)
            if (hypot(mx, mz) > len * 0.5f + graphicsTier.drawDistance) continue
            val yaw = Math.toDegrees(atan2((rd.x2 - rd.x1).toDouble(), (-(rd.z2 - rd.z1)).toDouble())).toFloat()
            drawBox(mx, 0.01f, mz, yaw, rd.width, 0.08f, len, 0.78f, 0.78f, 0.80f, rPair.albedo, normalTexId = rPair.normal)
        }

        // Smoke plumes, fires & campfires (plus tactical fabric shelter tarps!)
        for (em in LastDawnWorldCatalog.smokeAndFires) {
            val ex = em.worldX - px
            val ez = em.worldZ - pz
            if (hypot(ex, ez) > graphicsTier.drawDistance) continue
            if (em.kind == "CAMPFIRE") {
                drawBox(ex, 0f, ez, 0f, 1.1f, 0.25f, 1.1f, 0.42f, 0.28f, 0.16f, bPair.albedo, normalTexId = bPair.normal)
                drawBox(ex + 2.2f, 0f, ez - 1.6f, 20f, 2.8f, 0.14f, 2.2f, 0.38f, 0.46f, 0.36f, fabricPair.albedo, normalTexId = fabricPair.normal)
                val fl = 0.55f + abs(sin(elapsed * 7.5f)) * 0.35f
                drawBox(ex, 0.28f, ez, elapsed * 35f, fl, fl * 1.4f, fl, 1.0f, 0.58f, 0.12f, textures.whiteTex, emissive = 1.0f)
            }
            val puffCount = if (em.kind == "SMOKE") 4 else 2
            for (i in 0 until puffCount) {
                val pPhase = ((elapsed * 0.9f + i * 0.65f) % 2.4f)
                val py = 0.8f + pPhase * 2.8f
                val sc = 0.6f + pPhase * 0.85f
                val shade = if (em.kind == "FIRE") 0.35f else 0.68f
                drawBox(ex + sin(elapsed + i) * 0.35f, py, ez, i * 32f, sc, sc, sc, shade, shade, shade + 0.04f, textures.whiteTex)
            }
        }

        // Enterable multi-story buildings with door lock beacons (PBR albedo + normal!)
        val st = simulation.state
        for (b in LastDawnWorldCatalog.buildings) {
            val bx = b.worldX - px
            val bz = b.worldZ - pz
            if (hypot(bx, bz) > graphicsTier.drawDistance + 24f) continue
            val h = b.floors * 4.4f
            val wallPair = textures.pair(b.kind.pbrWall)
            drawBox(bx, 0f, bz, 0f, b.width, h, b.depth, b.wallR, b.wallG, b.wallB, wallPair.albedo, normalTexId = wallPair.normal)
            // Roof overhang
            drawBox(bx, h, bz, 0f, b.width + 0.8f, 0.45f, b.depth + 0.8f, b.wallR * 0.6f, b.wallG * 0.6f, b.wallB * 0.6f, cPair.albedo, normalTexId = cPair.normal)
            // Door frame + glow beacon (Emerald=open, Amber=locked)
            val isOpen = b.id in st.unlockedDoors || b.lockType == DoorLockType.OPEN ||
                (b.lockType == DoorLockType.LOCKED_KEY && b.requiredKeyId in st.keysOwned) ||
                (b.lockType == DoorLockType.LOCKED_QUEST && st.questStatuses[b.requiredQuestId] == QuestStatus.COMPLETED)
            val dr = if (isOpen) 0.14f else 0.96f
            val dg = if (isOpen) 0.92f else 0.68f
            val db = if (isOpen) 0.56f else 0.12f
            drawBox(bx, 0f, bz + b.depth * 0.5f + 0.12f, 0f, 2.6f, 3.0f, 0.35f, dr, dg, db, textures.whiteTex, emissive = 0.72f)
        }

        // Streamed props (trees, pines, lamps, barricades, rocks, crates, wrecked cars)
        val propLimitDist = graphicsTier.drawDistance * 0.88f
        var drawn = 0
        val maxProps = when (graphicsTier) {
            GraphicsTier.SMOOTH -> 45
            GraphicsTier.STANDARD -> 75
            GraphicsTier.HIGH -> 110
            GraphicsTier.ULTRA -> 140
        }
        for (p in simulation.streamedProps) {
            if (drawn >= maxProps) break
            val rx = p.x - px
            val rz = p.z - pz
            if (hypot(rx, rz) > propLimitDist) continue
            drawn++
            when (p.kind) {
                "TREE" -> {
                    drawMesh(treeTrunk, rx, 0f, rz, p.yaw, p.scale, p.scale, p.scale, 0.62f, 0.48f, 0.34f, bPair.albedo, normalTexId = bPair.normal)
                    drawMesh(treeCanopy, rx, 0f, rz, p.yaw, p.scale, p.scale, p.scale, 0.34f, 0.62f, 0.30f, fPair.albedo, normalTexId = fPair.normal)
                }
                "PINE" -> {
                    drawMesh(treeTrunk, rx, 0f, rz, p.yaw, p.scale, p.scale * 1.15f, p.scale, 0.50f, 0.38f, 0.28f, bPair.albedo, normalTexId = bPair.normal)
                    drawMesh(pineCanopy, rx, 0f, rz, p.yaw, p.scale, p.scale * 1.15f, p.scale, 0.22f, 0.48f, 0.28f, fPair.albedo, normalTexId = fPair.normal)
                }
                "LAMP" -> {
                    drawBox(rx, 0f, rz, 0f, 0.28f, 6.2f, 0.28f, 0.38f, 0.40f, 0.44f, mPair.albedo, normalTexId = mPair.normal)
                    drawBox(rx, 6.1f, rz, 0f, 0.85f, 0.32f, 0.85f, 1.0f, 0.90f, 0.60f, textures.whiteTex, emissive = if (dayFactor < 0.55f) 1.0f else 0.2f)
                }
                "ROCK" -> drawBox(rx, 0f, rz, p.yaw, 2.2f * p.scale, 1.3f * p.scale, 1.9f * p.scale, 0.55f, 0.56f, 0.58f, cPair.albedo, normalTexId = cPair.normal)
                "BARRICADE" -> {
                    val hz = textures.pair("industrial_hazard")
                    drawBox(rx, 0f, rz, p.yaw, 3.6f, 1.15f, 0.65f, 0.78f, 0.56f, 0.24f, hz.albedo, normalTexId = hz.normal)
                }
                "CRATE" -> {
                    val wc = textures.pair("wood_crate")
                    drawBox(rx, 0f, rz, p.yaw, 1.4f, 1.2f, 1.4f, 0.74f, 0.56f, 0.34f, wc.albedo, normalTexId = wc.normal)
                }
                "CAR_WRECK" -> drawBox(rx, 0f, rz, p.yaw, 2.0f, 1.25f, 4.1f, 0.46f, 0.32f, 0.28f, mPair.albedo, normalTexId = mPair.normal)
            }
        }

        // Driveable Vehicles (multi-part chassis + cabin + hood + 4 wheels + headlights + brake lights!)
        for (v in st.vehicles) {
            val vx = v.worldX - px
            val vz = v.worldZ - pz
            if (hypot(vx, vz) > graphicsTier.drawDistance) continue
            val k = v.kind
            val rad = Math.toRadians(v.yaw.toDouble()).toFloat()
            val fwdX = sin(rad)
            val fwdZ = -cos(rad)
            val rightX = cos(rad)
            val rightZ = sin(rad)
            // Body chassis
            drawBox(vx, 0.38f, vz, v.yaw, k.width, k.height * 0.52f, k.length, k.bodyR, k.bodyG, k.bodyB, mPair.albedo, normalTexId = mPair.normal)
            if (k != LastDawnVehicleKind.BIKE) {
                drawBox(vx, 0.38f + k.height * 0.50f, vz, v.yaw, k.width * 0.84f, k.height * 0.40f, k.length * 0.52f, 0.78f, 0.86f, 0.94f, cPair.albedo, normalTexId = cPair.normal)
                // 4 Wheels
                val wxOff = k.width * 0.50f
                val wzOff = k.length * 0.32f
                val wOffsets = listOf(-wxOff to -wzOff, wxOff to -wzOff, -wxOff to wzOff, wxOff to wzOff)
                for ((ox, oz) in wOffsets) {
                    drawBox(vx + rightX * ox + fwdX * oz, 0.0f, vz + rightZ * ox + fwdZ * oz, v.yaw, 0.34f, 0.66f, 0.68f, 0.14f, 0.15f, 0.17f, rPair.albedo)
                }
            } else {
                drawBox(vx + fwdX * 0.8f, 0.0f, vz + fwdZ * 0.8f, v.yaw, 0.24f, 0.62f, 0.62f, 0.14f, 0.15f, 0.17f, rPair.albedo)
                drawBox(vx - fwdX * 0.8f, 0.0f, vz - fwdZ * 0.8f, v.yaw, 0.24f, 0.62f, 0.62f, 0.14f, 0.15f, 0.17f, rPair.albedo)
            }
            // Headlights
            val fx = fwdX * (k.length * 0.51f)
            val fz = fwdZ * (k.length * 0.51f)
            val hGlow = if (v.engineOn || st.headlightsOn || dayFactor < 0.55f) 1.0f else 0.18f
            drawBox(vx + fx, 0.68f, vz + fz, v.yaw, k.width * 0.65f, 0.20f, 0.20f, 1f, 0.96f, 0.72f, textures.whiteTex, emissive = hGlow)
            // Brake lights (glow bright crimson when braking!)
            val bGlow = if (v.id == st.mountedVehicleId && simulation.brakeHeld) 1.0f else 0.22f
            drawBox(vx - fx, 0.68f, vz - fz, v.yaw, k.width * 0.60f, 0.18f, 0.18f, 1.0f, 0.14f, 0.14f, textures.whiteTex, emissive = bGlow)
        }

        // Wildlife (deer / birds)
        for (w in simulation.wildlife) {
            val wx = w.x - px
            val wz = w.z - pz
            if (hypot(wx, wz) > 110f) continue
            if (w.kind == "BIRD") {
                drawBox(wx, 7.5f + sin(elapsed * 4f) * 0.6f, wz, 0f, 0.9f, 0.16f, 0.45f, 0.88f, 0.90f, 0.94f, textures.whiteTex)
            } else {
                drawBox(wx, 0.4f, wz, 0f, 0.65f, 0.75f, 1.45f, 0.62f, 0.44f, 0.26f, bPair.albedo, normalTexId = bPair.normal)
            }
        }

        // NPCs with teal beacon rings
        for (npc in LastDawnStoryCatalog.npcs) {
            val nx = npc.worldX - px
            val nz = npc.worldZ - pz
            if (hypot(nx, nz) > graphicsTier.drawDistance) continue
            drawGlbOrBox(npc.glbAsset, nx, 0f, nz, 180f, 1.0f, 0.28f, 0.82f, 0.94f)
            drawBox(nx, 2.75f + sin(elapsed * 3f) * 0.15f, nz, 0f, 0.35f, 0.35f, 0.35f, 0.14f, 0.92f, 0.98f, textures.whiteTex, emissive = 1.0f)
        }

        // Undiscovered World Secret beacons (subtle violet shimmer)
        for (sec in LastDawnStoryCatalog.secrets) {
            if (sec.id in st.discoveredSecrets) continue
            val sx = sec.worldX - px
            val sz = sec.worldZ - pz
            if (hypot(sx, sz) > graphicsTier.drawDistance) continue
            drawMesh(beaconPillar, sx, 0f, sz, 0f, 0.7f, 0.45f, 0.7f, 0.76f, 0.34f, 0.98f, textures.whiteTex, emissive = 0.75f)
        }

        // Active Dynamic World Event beacon (pulsing amber)
        st.activeEvent?.let { ev ->
            val ex = ev.worldX - px
            val ez = ev.worldZ - pz
            if (hypot(ex, ez) < graphicsTier.drawDistance * 1.4f) {
                val pulse = 0.85f + sin(elapsed * 5f) * 0.25f
                drawMesh(beaconPillar, ex, 0f, ez, 0f, pulse, 1.5f, pulse, 0.98f, 0.68f, 0.12f, textures.whiteTex, emissive = 0.95f)
            }
        }
    }

    private fun renderInterior(b: EnterableBuildingDef, floor: Int, px: Float, pz: Float) {
        val floorPair = textures.pair(b.kind.pbrFloor)
        val wallPair = textures.pair(b.kind.pbrWall)
        val woodTex = textures.pair("wood_crate").albedo
        val bx = b.worldX - px
        val bz = b.worldZ - pz

        // Room floor & perimeter walls (open roof cutaway for clear visibility, PBR normal-mapped!)
        drawBox(bx, -0.15f, bz, 0f, b.width, 0.2f, b.depth, 0.86f, 0.84f, 0.80f, floorPair.albedo, normalTexId = floorPair.normal)
        val wallH = 3.2f
        drawBox(bx, 0f, bz - b.depth * 0.5f, 0f, b.width, wallH, 0.45f, b.wallR, b.wallG, b.wallB, wallPair.albedo, normalTexId = wallPair.normal)
        drawBox(bx, 0f, bz + b.depth * 0.5f, 0f, b.width, wallH, 0.45f, b.wallR, b.wallG, b.wallB, wallPair.albedo, normalTexId = wallPair.normal)
        drawBox(bx - b.width * 0.5f, 0f, bz, 0f, 0.45f, wallH, b.depth, b.wallR, b.wallG, b.wallB, wallPair.albedo, normalTexId = wallPair.normal)
        drawBox(bx + b.width * 0.5f, 0f, bz, 0f, 0.45f, wallH, b.depth, b.wallR, b.wallG, b.wallB, wallPair.albedo, normalTexId = wallPair.normal)

        // Exit door marker
        drawBox(bx, 0f, bz + b.depth * 0.5f - 0.35f, 0f, 2.4f, 2.6f, 0.35f, 0.14f, 0.95f, 0.55f, textures.whiteTex, emissive = 0.85f)

        // Stairs to Floor 2 / Floor 1
        if (b.hasStairs) {
            val sx = bx - b.width * 0.34f
            val sz = bz + b.depth * 0.25f
            for (step in 0..4) {
                drawBox(sx, step * 0.45f, sz - step * 0.45f, 0f, 2.2f, 0.42f, 0.55f, 0.68f, 0.58f, 0.42f, woodTex)
            }
            drawBox(sx, 2.5f, sz, 0f, 0.55f, 0.55f, 0.55f, 0.22f, 0.85f, 0.98f, textures.whiteTex, emissive = 0.8f)
        }

        // Interior rooms & furniture
        for (room in b.rooms.filter { it.floor == floor }) {
            val rx = bx + room.relX
            val rz = bz + room.relZ
            val accentR = if (room.isSecretRoom) 0.72f else 0.62f
            val accentG = if (room.isSecretRoom) 0.34f else 0.52f
            val accentB = if (room.isSecretRoom) 0.92f else 0.38f
            when (room.furnitureKind) {
                "BED" -> drawBox(rx, 0f, rz, 0f, 2.1f, 0.75f, 2.8f, 0.68f, 0.34f, 0.34f, woodTex)
                "MED_TABLE" -> drawBox(rx, 0f, rz, 0f, 2.2f, 0.95f, 1.3f, 0.86f, 0.90f, 0.92f, textures.pair("hospital_tile").albedo)
                "CONSOLE" -> drawBox(rx, 0f, rz, 0f, 2.6f, 1.45f, 1.1f, 0.22f, 0.68f, 0.78f, textures.pair("metal_rusted").albedo, emissive = 0.25f)
                else -> drawBox(rx, 0f, rz, 0f, 2.4f, 1.05f, 1.1f, accentR, accentG, accentB, woodTex)
            }
        }

        // Loot containers using real GLB treasure chest!
        val looted = simulation.state.lootedContainers
        for (c in b.containers.filter { it.floor == floor }) {
            val cx = bx + c.relX
            val cz = bz + c.relZ
            val isLooted = c.id in looted
            drawGlbOrBox("prop_treasure_chest.glb", cx, 0f, cz, 0f, 1.15f, if (isLooted) 0.42f else 1.0f, if (isLooted) 0.42f else 0.85f, if (isLooted) 0.42f else 0.28f)
            if (!isLooted) {
                drawBox(cx, 1.65f + sin(elapsed * 4f) * 0.14f, cz, 0f, 0.35f, 0.35f, 0.35f, 0.98f, 0.82f, 0.18f, textures.whiteTex, emissive = 1.0f)
            }
        }
    }

    private fun drawGlbOrBox(asset: String, x: Float, y: Float, z: Float, yaw: Float, scale: Float, r: Float, g: Float, b: Float) {
        drawMesh(shadowDisc, x, 0f, z, 0f, scale, 1f, scale, 0f, 0f, 0f, textures.shadowTex)
        val loaded = glbCache[asset]
        if (loaded != null && loaded.mesh.vertexCount > 0) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, x, y, z)
            Matrix.rotateM(modelMatrix, 0, yaw, 0f, 1f, 0f)
            Matrix.scaleM(modelMatrix, 0, scale, scale, scale)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            val texId = if (loaded.textureId != 0) loaded.textureId else textures.whiteTex
            bindAndDraw(loaded.mesh, texId, r, g, b, 0f)
        } else {
            drawBox(x, y, z, yaw, 0.9f * scale, 1.75f * scale, 0.65f * scale, r, g, b, textures.whiteTex)
        }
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

        val useNorm = normalTexId != 0 && normalTexId != textures.flatNormalTex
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
            varying vec2 vUv;
            varying vec3 vColor;
            varying float vDist;
            void main() {
                vec4 worldPos = uModel * vec4(aPos, 1.0);
                vec4 pos = uMvp * vec4(aPos, 1.0);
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
            uniform float uAmbient;
            uniform vec3 uFogColor;
            uniform float uFogDensity;
            uniform float uEmissive;
            varying vec3 vNormal;
            varying vec2 vUv;
            varying vec3 vColor;
            varying float vDist;
            void main() {
                vec4 tex = texture2D(uTex, vUv);
                if (tex.a < 0.08) discard;
                vec3 n = normalize(vNormal);
                if (uUseNormal > 0.5) {
                    vec3 nm = texture2D(uNormalTex, vUv).rgb * 2.0 - 1.0;
                    n = normalize(n + vec3(nm.x, nm.z * 0.25, nm.y) * 0.55);
                }
                float diff = max(dot(n, normalize(uLightDir)), 0.0);
                vec3 lit = tex.rgb * vColor * uTint * (uAmbient + diff * uLightColor);
                vec3 col = mix(lit, uTint * vColor, uEmissive);
                float fog = clamp(1.0 - exp(-uFogDensity * uFogDensity * vDist * vDist), 0.0, 1.0);
                gl_FragColor = vec4(mix(col, uFogColor, fog), tex.a);
            }
        """
    }
}
