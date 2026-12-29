package com.example.engine

import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.view.MotionEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.game.inventory.InventoryManager
import com.example.game.model.BackpackTier
import com.example.game.model.CharacterPreset
import com.example.game.model.WeaponId
import com.example.game.model.ZombieType
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.sin

enum class PreviewAnimState(val labelAr: String, val labelEn: String) {
    IDLE("وقوف", "Idle"),
    WALK("مشي", "Walk"),
    RUN("جري", "Run"),
    JUMP("قفز", "Jump"),
    CROUCH("انحناء", "Crouch"),
    AIM("تصويب", "Aim"),
    SHOOT("إطلاق", "Shoot"),
    RELOAD("تلقيم", "Reload")
}

/**
 * Real OpenGL ES 2.0 interactive 360° turntable viewer rendering the exact
 * CharacterMeshLibrary survivor + WeaponMeshLibrary weapon OR any of the 11 zombie/boss meshes.
 */
@Composable
fun CharacterPreviewSurface(
    characterPreset: CharacterPreset,
    equippedWeapon: WeaponId,
    zombieType: ZombieType?,
    animState: PreviewAnimState,
    modifier: Modifier = Modifier,
    backpackTier: BackpackTier = BackpackTier.STARTER
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val renderer = remember { CharacterPreviewRenderer() }

    LaunchedEffect(characterPreset, equippedWeapon, zombieType, animState, backpackTier) {
        renderer.setTarget(characterPreset, equippedWeapon, zombieType, animState, backpackTier)
    }

    val surfaceHolder = remember { arrayOfNulls<GLSurfaceView>(1) }

    AndroidView(
        modifier = modifier,
        factory = { ctx: Context ->
            object : GLSurfaceView(ctx) {
                private var lastTouchX = 0f

                init {
                    setEGLContextClientVersion(2)
                    preserveEGLContextOnPause = true
                    setRenderer(renderer)
                    renderMode = RENDERMODE_CONTINUOUSLY
                }

                override fun onTouchEvent(event: MotionEvent): Boolean {
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            lastTouchX = event.x
                            renderer.dragging = true
                            parent?.requestDisallowInterceptTouchEvent(true)
                            return true
                        }
                        MotionEvent.ACTION_MOVE -> {
                            val dx = event.x - lastTouchX
                            lastTouchX = event.x
                            renderer.rotateBy(dx * 0.55f)
                            return true
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            renderer.dragging = false
                            parent?.requestDisallowInterceptTouchEvent(false)
                            return true
                        }
                    }
                    return super.onTouchEvent(event)
                }
            }.also { surfaceHolder[0] = it }
        }
    )

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> surfaceHolder[0]?.onResume()
                Lifecycle.Event.ON_PAUSE -> surfaceHolder[0]?.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            surfaceHolder[0]?.onPause()
        }
    }
}

private class CharacterPreviewRenderer : GLSurfaceView.Renderer {
    @Volatile var preset: CharacterPreset = CharacterPreset.FARES_TACTICAL
    @Volatile var weapon: WeaponId = WeaponId.RED9
    @Volatile var zombie: ZombieType? = null
    @Volatile var anim: PreviewAnimState = PreviewAnimState.IDLE
    @Volatile var backpackTier: BackpackTier = BackpackTier.STARTER
    @Volatile var dragging: Boolean = false
    @Volatile private var yawDeg: Float = 22f

    private var program = 0
    private var aPos = 0
    private var aNorm = 0
    private var aCol = 0
    private var uMvp = 0
    private var uModel = 0
    private var uTint = 0
    private var uEmissive = 0

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    private var pedestalMesh: SimpleMesh? = null
    private var pedestalRingMesh: SimpleMesh? = null
    private var muzzleBoxMesh: SimpleMesh? = null
    private var lastFrameNs = 0L
    private var animTime = 0f

    fun setTarget(
        p: CharacterPreset,
        w: WeaponId,
        z: ZombieType?,
        a: PreviewAnimState,
        b: BackpackTier = BackpackTier.STARTER
    ) {
        preset = p
        weapon = w
        zombie = z
        anim = a
        backpackTier = b
    }

    fun rotateBy(deltaDeg: Float) {
        yawDeg = (yawDeg + deltaDeg) % 360f
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.055f, 0.075f, 0.095f, 1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_BACK)

        val vs = """
            uniform mat4 uMvp;
            uniform mat4 uModel;
            attribute vec3 aPos;
            attribute vec3 aNorm;
            attribute vec3 aCol;
            varying vec3 vWorldNorm;
            varying vec3 vWorldPos;
            varying vec3 vCol;
            void main() {
                vec4 wp = uModel * vec4(aPos, 1.0);
                vWorldPos = wp.xyz;
                vWorldNorm = normalize((uModel * vec4(aNorm, 0.0)).xyz);
                vCol = aCol;
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """.trimIndent()

        val fs = """
            precision mediump float;
            uniform vec3 uTint;
            uniform float uEmissive;
            varying vec3 vWorldNorm;
            varying vec3 vWorldPos;
            varying vec3 vCol;
            void main() {
                vec3 base = vCol * uTint;
                if (uEmissive > 0.5) {
                    gl_FragColor = vec4(base, 1.0);
                    return;
                }
                vec3 n = normalize(vWorldNorm);
                vec3 keyDir = normalize(vec3(0.55, 0.72, 0.85));
                vec3 fillDir = normalize(vec3(-0.75, 0.25, -0.35));
                vec3 viewDir = normalize(vec3(0.0, 1.3, 4.0) - vWorldPos);
                float keyDiff = max(dot(n, keyDir), 0.0);
                float fillDiff = max(dot(n, fillDir), 0.0);
                float rim = pow(1.0 - max(dot(n, viewDir), 0.0), 2.5);
                vec3 halfVec = normalize(keyDir + viewDir);
                float spec = pow(max(dot(n, halfVec), 0.0), 20.0) * 0.22;
                vec3 lit = base * (0.34 + keyDiff * 0.78 + fillDiff * 0.28)
                         + vec3(0.18, 0.30, 0.36) * rim * 0.55
                         + vec3(spec);
                gl_FragColor = vec4(clamp(lit, 0.0, 1.0), 1.0);
            }
        """.trimIndent()

        program = createProgram(vs, fs)
        aPos = GLES20.glGetAttribLocation(program, "aPos")
        aNorm = GLES20.glGetAttribLocation(program, "aNorm")
        aCol = GLES20.glGetAttribLocation(program, "aCol")
        uMvp = GLES20.glGetUniformLocation(program, "uMvp")
        uModel = GLES20.glGetUniformLocation(program, "uModel")
        uTint = GLES20.glGetUniformLocation(program, "uTint")
        uEmissive = GLES20.glGetUniformLocation(program, "uEmissive")

        pedestalMesh = MeshBuilder(512).apply {
            addTaperedCylinderY(0f, -0.14f, 0f, 1.05f, 0.96f, 0.14f, 24, 0.14f, 0.18f, 0.22f)
        }.build()
        pedestalRingMesh = MeshBuilder(512).apply {
            addTaperedCylinderY(0f, -0.02f, 0f, 1.02f, 1.02f, 0.03f, 24, 0.14f, 0.85f, 0.65f)
        }.build()
        muzzleBoxMesh = MeshBuilder(128).apply {
            addBox(0f, 0f, 0f, 0.28f, 0.28f, 0.28f, 1.0f, 0.86f, 0.28f)
        }.build()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val aspect = width.toFloat() / height.coerceAtLeast(1).toFloat()
        Matrix.perspectiveM(projMatrix, 0, 38f, aspect, 0.2f, 30f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = if (lastFrameNs == 0L) 0.016f else ((now - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNs = now
        animTime += dt
        if (!dragging) {
            yawDeg = (yawDeg + dt * 22f) % 360f
        }

        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        GLES20.glUseProgram(program)

        val zTarget = zombie
        val camDist = when (zTarget) {
            ZombieType.BOSS, ZombieType.GIANT -> 5.4f
            else -> 3.85f
        }
        val camTargetY = when (zTarget) {
            ZombieType.BOSS, ZombieType.GIANT -> 1.48f
            else -> if (anim == PreviewAnimState.CROUCH && zTarget == null) 0.82f else 1.04f
        }
        Matrix.setLookAtM(
            viewMatrix, 0,
            0f, camTargetY + 0.42f, camDist,
            0f, camTargetY, 0f,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        // Draw studio turntable pedestal
        GLES20.glUniform1f(uEmissive, 0f)
        pedestalMesh?.let { drawMeshAt(it, 0f, 0f, 0f, yawDeg, 0f, 0f, 1f, 1f, 1f, 1f) }
        val ringR = if (zTarget == ZombieType.EXPLOSIVE) 1.0f else if (zTarget == ZombieType.BOSS) 0.96f else 0.16f
        val ringG = if (zTarget == ZombieType.EXPLOSIVE) 0.44f else if (zTarget == ZombieType.BOSS) 0.25f else 0.88f
        val ringB = if (zTarget == ZombieType.EXPLOSIVE) 0.10f else if (zTarget == ZombieType.BOSS) 0.22f else 0.68f
        GLES20.glUniform1f(uEmissive, 1f)
        pedestalRingMesh?.let { drawMeshAt(it, 0f, 0f, 0f, yawDeg, 0f, 0f, 1f, ringR, ringG, ringB) }
        GLES20.glUniform1f(uEmissive, 0f)

        if (zTarget == null) {
            drawPreviewSurvivor(preset, weapon, anim, yawDeg, backpackTier)
        } else {
            drawPreviewZombie(zTarget, anim, yawDeg)
        }
    }

    private fun drawPreviewSurvivor(p: CharacterPreset, w: WeaponId, state: PreviewAnimState, yaw: Float, tier: BackpackTier) {
        val set = CharacterMeshLibrary.character(p, highLod = true)
        val spec = CharacterRigAndWeaponAttachment.detailSpecFor(p)
        val walkRate = when (state) {
            PreviewAnimState.RUN -> 11.5f
            PreviewAnimState.WALK -> 6.0f
            PreviewAnimState.CROUCH -> 3.4f
            else -> 1.8f
        }
        val phase = animTime * walkRate
        val legSwing = when (state) {
            PreviewAnimState.RUN -> sin(phase) * 40f
            PreviewAnimState.WALK -> sin(phase) * 26f
            PreviewAnimState.JUMP -> -24f
            PreviewAnimState.CROUCH -> -28f
            else -> 0f
        }
        val crouchDrop = if (state == PreviewAnimState.CROUCH) -0.28f else 0f
        val jumpY = if (state == PreviewAnimState.JUMP) abs(sin(animTime * 3.8f)) * 0.55f else 0f
        val bobY = when (state) {
            PreviewAnimState.RUN -> abs(sin(phase)) * 0.07f
            PreviewAnimState.WALK -> abs(sin(phase)) * 0.04f
            PreviewAnimState.IDLE -> sin(animTime * 2.1f) * 0.015f
            else -> 0f
        }
        val torsoLean = when (state) {
            PreviewAnimState.CROUCH -> 14f
            PreviewAnimState.RUN -> 10f
            PreviewAnimState.AIM, PreviewAnimState.SHOOT -> 4f
            else -> 0f
        }
        val reloadProgress = if (state == PreviewAnimState.RELOAD) (animTime * 1.1f) % 1f else 0f
        val recoil = if (state == PreviewAnimState.SHOOT && (animTime * 7f) % 1f < 0.25f) 1f else 0f

        val y = jumpY + bobY + crouchDrop
        val rx = Math3D.rightX(yaw); val rz = Math3D.rightZ(yaw)
        val fx = Math3D.forwardX(yaw); val fz = Math3D.forwardZ(yaw)
        val hx = set.hipOffsetX; val hy = set.hipOffsetY
        val sx = set.shoulderOffsetX; val sy = set.shoulderOffsetY

        val pose = CharacterRigAndWeaponAttachment.computeAttachedWeaponPose(
            rootX = 0f,
            rootY = y,
            rootZ = 0f,
            bodyYawDeg = yaw,
            bodyRollDeg = 0f,
            aimPitchDeg = 0f,
            shoulderPivotX = sx,
            shoulderPivotY = sy,
            shoulderPivotZ = 0f,
            localArmLength = 0.52f,
            localHandForwardBias = 0.04f,
            weapon = w,
            isAiming = state == PreviewAnimState.AIM || state == PreviewAnimState.SHOOT,
            isSprinting = state == PreviewAnimState.RUN,
            isCrouching = state == PreviewAnimState.CROUCH,
            recoil = recoil,
            reloadProgress = reloadProgress,
            walkPhase = phase
        )

        drawMeshAt(set.torso, 0f, y, 0f, yaw, torsoLean, 0f, 1f, 1f, 1f, 1f)
        set.torsoMetal?.let { drawMeshAt(it, 0f, y, 0f, yaw, torsoLean, 0f, 1f, 1f, 1f, 1f) }
        drawMeshAt(set.head, 0f, y + set.headOffsetY, 0f, yaw, torsoLean * 0.8f, 0f, 1f, 1f, 1f, 1f)

        // Character-unique visor + multi-part 3D backpack driven by InventoryManager.visualSpecFor(tier)
        val pack = InventoryManager.visualSpecFor(tier)
        muzzleBoxMesh?.let { unit ->
            if (spec.hasGlowingVisor) {
                GLES20.glUniform1f(uEmissive, 1f)
                drawMeshAt(unit, fx * 0.14f, y + set.headOffsetY + 0.14f, fz * 0.14f, yaw, 0f, 0f, 0.72f, spec.accentR, spec.accentG, spec.accentB)
                GLES20.glUniform1f(uEmissive, 0f)
            }
            val bx = -fx * pack.offsetBack
            val by = y + 1.10f + pack.offsetY
            val bz = -fz * pack.offsetBack
            // Main scaled pack body
            drawBoxScaled(unit, bx, by, bz, yaw, pack.width, pack.height, pack.depth, pack.packR, pack.packG, pack.packB)
            // Accent flap / strap band
            drawBoxScaled(unit, bx - fx * (pack.depth * 0.52f), by + pack.height * 0.16f, bz - fz * (pack.depth * 0.52f), yaw, pack.width * 0.86f, 0.06f, 0.04f, pack.accentR, pack.accentG, pack.accentB)
            if (pack.hasSidePouches) {
                val sideOff = pack.width * 0.62f
                drawBoxScaled(unit, bx - rx * sideOff, by - 0.03f, bz - rz * sideOff, yaw, 0.09f, pack.height * 0.56f, pack.depth * 0.80f, pack.packR * 0.88f, pack.packG * 0.88f, pack.packB * 0.88f)
                drawBoxScaled(unit, bx + rx * sideOff, by - 0.03f, bz + rz * sideOff, yaw, 0.09f, pack.height * 0.56f, pack.depth * 0.80f, pack.packR * 0.88f, pack.packG * 0.88f, pack.packB * 0.88f)
            }
            if (pack.hasTopBedroll) {
                drawBoxScaled(unit, bx, by + pack.height * 0.58f, bz, yaw, pack.width * 0.96f, 0.10f, pack.depth * 0.88f, pack.accentR * 0.85f, pack.accentG * 0.85f, pack.accentB * 0.85f)
            }
            if (pack.hasRadioAntenna) {
                val ax = bx + rx * (pack.width * 0.40f)
                val az = bz + rz * (pack.width * 0.40f)
                drawBoxScaled(unit, ax, by + pack.height * 0.92f, az, yaw, 0.025f, 0.44f, 0.025f, 0.25f, 0.28f, 0.32f)
                GLES20.glUniform1f(uEmissive, 1f)
                drawBoxScaled(unit, ax, by + pack.height * 1.16f + 0.16f, az, yaw, 0.05f, 0.05f, 0.05f, pack.accentR, pack.accentG, pack.accentB)
                GLES20.glUniform1f(uEmissive, 0f)
            }
            if (pack.hasExoFrame) {
                val frameOff = pack.width * 0.58f
                drawBoxScaled(unit, bx - rx * frameOff, by + 0.05f, bz - rz * frameOff, yaw, 0.045f, pack.height * 1.18f, 0.06f, 0.72f, 0.76f, 0.80f)
                drawBoxScaled(unit, bx + rx * frameOff, by + 0.05f, bz + rz * frameOff, yaw, 0.045f, pack.height * 1.18f, 0.06f, 0.72f, 0.76f, 0.80f)
                drawBoxScaled(unit, bx, by + pack.height * 0.62f, bz, yaw, pack.width * 1.24f, 0.045f, 0.06f, 0.72f, 0.76f, 0.80f)
            }
            if (pack.hasSideCanisters) {
                val canOff = pack.width * 0.72f
                drawBoxScaled(unit, bx - rx * canOff, by + 0.02f, bz - rz * canOff, yaw, 0.09f, pack.height * 0.76f, 0.09f, 0.22f, 0.26f, 0.30f)
                drawBoxScaled(unit, bx + rx * canOff, by + 0.02f, bz + rz * canOff, yaw, 0.09f, pack.height * 0.76f, 0.09f, 0.22f, 0.26f, 0.30f)
                GLES20.glUniform1f(uEmissive, 1f)
                drawBoxScaled(unit, bx - rx * canOff, by + 0.02f, bz - rz * canOff - fz * 0.04f, yaw, 0.04f, pack.height * 0.44f, 0.04f, pack.accentR, pack.accentG, pack.accentB)
                drawBoxScaled(unit, bx + rx * canOff, by + 0.02f, bz + rz * canOff - fz * 0.04f, yaw, 0.04f, pack.height * 0.44f, 0.04f, pack.accentR, pack.accentG, pack.accentB)
                GLES20.glUniform1f(uEmissive, 0f)
            }
            if (pack.hasGlowStrip) {
                GLES20.glUniform1f(uEmissive, 1f)
                drawBoxScaled(unit, bx - fx * (pack.depth * 0.56f), by - pack.height * 0.14f, bz - fz * (pack.depth * 0.56f), yaw, pack.width * 0.72f, 0.045f, 0.03f, pack.accentR, pack.accentG, pack.accentB)
                GLES20.glUniform1f(uEmissive, 0f)
            }
        }

        drawPartAt(set.legLeft, -rx * hx, y + hy, -rz * hx, yaw, legSwing, 1f, 1f, 1f, 1f)
        drawPartAt(set.legRight, rx * hx, y + hy, rz * hx, yaw, -legSwing, 1f, 1f, 1f, 1f)

        // Arms raised forward holding weapon socket (two-handed inward angle for rifles/SMGs/heavy)
        drawPartAt(set.armRight, rx * sx, y + sy, rz * sx, yaw, pose.armRightPitchDeg, 1f, 1f, 1f, 1f)
        drawPartAt(set.armLeft, -rx * (sx - 0.02f), y + sy - 0.02f, -rz * (sx - 0.02f), yaw + pose.armLeftYawInwardDeg, pose.armLeftPitchDeg, 1f, 1f, 1f, 1f)

        // Draw equipped 3D weapon anchored cleanly to the palm bone socket
        val wm = WeaponMeshLibrary.forWeapon(w)
        drawMeshAt(wm.body, pose.weaponWorldX, pose.weaponWorldY, pose.weaponWorldZ, pose.weaponYawDeg, pose.weaponPitchDeg, 0f, pose.weaponScale, 1f, 1f, 1f)
        drawMeshAt(wm.metal, pose.weaponWorldX, pose.weaponWorldY, pose.weaponWorldZ, pose.weaponYawDeg, pose.weaponPitchDeg, 0f, pose.weaponScale, 1f, 1f, 1f)
        wm.emissive?.let {
            GLES20.glUniform1f(uEmissive, 1f)
            drawMeshAt(it, pose.weaponWorldX, pose.weaponWorldY, pose.weaponWorldZ, pose.weaponYawDeg, pose.weaponPitchDeg, 0f, pose.weaponScale, 1f, 1f, 1f)
            GLES20.glUniform1f(uEmissive, 0f)
        }
        if (recoil > 0.5f) {
            GLES20.glUniform1f(uEmissive, 1f)
            muzzleBoxMesh?.let {
                drawMeshAt(it, pose.muzzleWorldX, pose.muzzleWorldY, pose.muzzleWorldZ, yaw + 45f, 0f, 0f, 0.9f, 1f, 0.88f, 0.3f)
            }
            GLES20.glUniform1f(uEmissive, 0f)
        }
    }

    private fun drawPreviewZombie(type: ZombieType, state: PreviewAnimState, yaw: Float) {
        val set = CharacterMeshLibrary.zombie(type, highLod = true)
        val baseScale = when (type) {
            ZombieType.BOSS -> 1.45f
            ZombieType.GIANT -> 1.38f
            ZombieType.STRONG -> 1.15f
            ZombieType.ARMORED -> 1.18f
            ZombieType.FAST -> 0.94f
            else -> 1.0f
        }
        val throb = if (type == ZombieType.EXPLOSIVE) 1f + sin(animTime * 8f) * 0.045f else 1f
        val s = baseScale * throb
        val speed = when (state) {
            PreviewAnimState.RUN -> 10.5f
            PreviewAnimState.WALK -> 5.2f
            else -> 2.0f
        }
        val phase = animTime * speed
        val isMoving = state == PreviewAnimState.WALK || state == PreviewAnimState.RUN
        val legSwing = if (isMoving) sin(phase) * 28f else 0f
        val lean = if (state == PreviewAnimState.SHOOT || state == PreviewAnimState.AIM) 22f else 8f
        val armPitch = when (state) {
            PreviewAnimState.SHOOT, PreviewAnimState.AIM -> -52f
            PreviewAnimState.RUN -> -28f + sin(phase) * 22f
            else -> -12f + sin(phase) * 10f
        }
        val glow = if (type == ZombieType.EXPLOSIVE) (sin(animTime * 8f) * 0.5f + 0.5f) * 0.35f else 0f
        val tr = 1f + glow
        val tg = 1f + glow * 0.45f

        val rx = Math3D.rightX(yaw); val rz = Math3D.rightZ(yaw)
        val fx = Math3D.forwardX(yaw); val fz = Math3D.forwardZ(yaw)
        val hx = set.hipOffsetX * s; val hy = set.hipOffsetY * s
        val sx = set.shoulderOffsetX * s; val sy = set.shoulderOffsetY * s

        drawMeshAt(set.torso, 0f, 0f, 0f, yaw, lean, 0f, s, tr, tg, 1f)
        set.torsoMetal?.let { drawMeshAt(it, 0f, 0f, 0f, yaw, lean, 0f, s, tr, tg, 1f) }
        drawMeshAt(set.head, fx * set.headOffsetZ * s, set.headOffsetY * s, fz * set.headOffsetZ * s, yaw, lean * 0.7f, 0f, s, tr, tg, 1f)

        drawPartAt(set.legLeft, -rx * hx, hy, -rz * hx, yaw, legSwing, s, tr, tg, 1f)
        drawPartAt(set.legRight, rx * hx, hy, rz * hx, yaw, -legSwing, s, tr, tg, 1f)
        drawPartAt(set.armLeft, -rx * sx, sy, -rz * sx, yaw, armPitch, s, tr, tg, 1f)
        set.armLeftMetal?.let { drawPartAt(it, -rx * sx, sy, -rz * sx, yaw, armPitch, s, tr, tg, 1f) }
        drawPartAt(set.armRight, rx * sx, sy, rz * sx, yaw, armPitch + 6f, s, tr, tg, 1f)
        set.armRightMetal?.let { drawPartAt(it, rx * sx, sy, rz * sx, yaw, armPitch + 6f, s, tr, tg, 1f) }
    }

    private fun drawPartAt(
        mesh: SimpleMesh, px: Float, py: Float, pz: Float,
        yaw: Float, pitch: Float, scale: Float, r: Float, g: Float, b: Float
    ) {
        drawMeshAt(mesh, px, py, pz, yaw, pitch, 0f, scale, r, g, b)
    }

    private fun drawMeshAt(
        mesh: SimpleMesh, x: Float, y: Float, z: Float,
        yaw: Float, pitch: Float, roll: Float, scale: Float,
        r: Float, g: Float, b: Float
    ) {
        if (mesh.vertexCount <= 0) return
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        if (yaw != 0f) Matrix.rotateM(modelMatrix, 0, yaw, 0f, 1f, 0f)
        if (pitch != 0f) Matrix.rotateM(modelMatrix, 0, pitch, 1f, 0f, 0f)
        if (roll != 0f) Matrix.rotateM(modelMatrix, 0, roll, 0f, 0f, 1f)
        if (scale != 1f) Matrix.scaleM(modelMatrix, 0, scale, scale, scale)

        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
        GLES20.glUniform3f(uTint, r, g, b)

        val buf = mesh.vertexBuffer
        val stride = SimpleMesh.STRIDE_BYTES
        buf.position(0)
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, stride, buf)

        buf.position(3)
        GLES20.glEnableVertexAttribArray(aNorm)
        GLES20.glVertexAttribPointer(aNorm, 3, GLES20.GL_FLOAT, false, stride, buf)

        buf.position(8)
        GLES20.glEnableVertexAttribArray(aCol)
        GLES20.glVertexAttribPointer(aCol, 3, GLES20.GL_FLOAT, false, stride, buf)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
    }

    private fun drawBoxScaled(
        unit: SimpleMesh,
        x: Float, y: Float, z: Float,
        yaw: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float
    ) {
        if (unit.vertexCount <= 0) return
        val k = 1f / 0.28f // unit muzzleBoxMesh is 0.28³
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        if (yaw != 0f) Matrix.rotateM(modelMatrix, 0, yaw, 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, sx * k, sy * k, sz * k)

        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
        GLES20.glUniform3f(uTint, r, g, b)

        val buf = unit.vertexBuffer
        val stride = SimpleMesh.STRIDE_BYTES
        buf.position(0)
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, stride, buf)

        buf.position(3)
        GLES20.glEnableVertexAttribArray(aNorm)
        GLES20.glVertexAttribPointer(aNorm, 3, GLES20.GL_FLOAT, false, stride, buf)

        buf.position(8)
        GLES20.glEnableVertexAttribArray(aCol)
        GLES20.glVertexAttribPointer(aCol, 3, GLES20.GL_FLOAT, false, stride, buf)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, unit.vertexCount)
    }

    private fun createProgram(vsSrc: String, fsSrc: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vsSrc)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fsSrc)
        val p = GLES20.glCreateProgram()
        GLES20.glAttachShader(p, vs)
        GLES20.glAttachShader(p, fs)
        GLES20.glLinkProgram(p)
        return p
    }

    private fun compileShader(type: Int, src: String): Int {
        val s = GLES20.glCreateShader(type)
        GLES20.glShaderSource(s, src)
        GLES20.glCompileShader(s)
        return s
    }
}
