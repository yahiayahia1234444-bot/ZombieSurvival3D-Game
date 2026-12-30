package com.example.engine

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.opengl.GLSurfaceView
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.MotionEvent
import android.view.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

@SuppressLint("ClickableViewAccessibility")
@Composable
fun ZombieGameSurface(
    simulation: GameSimulation,
    targetFps: Int,
    vibrationEnabled: Boolean,
    onHudTick: (HudSnapshot) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val vibrator = remember(context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    DisposableEffect(simulation, vibrator, vibrationEnabled) {
        simulation.onHapticFeedback = { level ->
            if (vibrationEnabled && vibrator?.hasVibrator() == true) {
                val (durationMs, amplitude) = when (level) {
                    1 -> 18L to 80
                    2 -> 48L to 160
                    else -> 95L to 230
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createOneShot(durationMs, amplitude))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(durationMs)
                }
            }
        }
        onDispose {
            simulation.onHapticFeedback = null
        }
    }

    val glView = remember(simulation) {
        GLSurfaceView(context).apply {
            setEGLContextClientVersion(2)
            setEGLConfigChooser(8, 8, 8, 0, 16, 0)
            preserveEGLContextOnPause = true
            setRenderer(ZombieGlRenderer(simulation, onHudTick, context.applicationContext))
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY

            // Multi-touch free camera look focused on the open touch zone (preferring right side)
            var activeLookPointerId = MotionEvent.INVALID_POINTER_ID
            var lastX = 0f
            var lastY = 0f
            setOnTouchListener { view, event ->
                val lookStartX = view.width * 0.35f
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                        val idx = event.actionIndex
                        val tx = event.getX(idx)
                        if (activeLookPointerId == MotionEvent.INVALID_POINTER_ID && tx >= lookStartX) {
                            activeLookPointerId = event.getPointerId(idx)
                            lastX = tx
                            lastY = event.getY(idx)
                        }
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val idx = event.findPointerIndex(activeLookPointerId)
                        if (idx >= 0) {
                            val x = event.getX(idx)
                            val y = event.getY(idx)
                            val dx = x - lastX
                            val dy = y - lastY
                            lastX = x
                            lastY = y
                            simulation.rotateCamera(dx, dy)
                        }
                    }
                    MotionEvent.ACTION_POINTER_UP -> {
                        val idx = event.actionIndex
                        if (event.getPointerId(idx) == activeLookPointerId) {
                            activeLookPointerId = MotionEvent.INVALID_POINTER_ID
                        }
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        activeLookPointerId = MotionEvent.INVALID_POINTER_ID
                    }
                }
                true
            }
        }
    }

    // Request OS display refresh rate to match independent FPS setting (e.g. 60 / 90 / 120 Hz)
    LaunchedEffect(targetFps, glView) {
        val activity = context as? Activity
        if (activity != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val lp = activity.window.attributes
            lp.preferredRefreshRate = targetFps.toFloat()
            activity.window.attributes = lp
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                val surface = glView.holder?.surface
                if (surface != null && surface.isValid) {
                    surface.setFrameRate(
                        targetFps.toFloat(),
                        Surface.FRAME_RATE_COMPATIBILITY_FIXED_SOURCE
                    )
                }
            } catch (_: Throwable) {
            }
        }
    }

    DisposableEffect(lifecycleOwner, glView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> glView.onResume()
                Lifecycle.Event.ON_PAUSE -> glView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            glView.onPause()
        }
    }

    AndroidView(
        factory = { glView },
        modifier = modifier
    )
}

/**
 * Selects the best available OpenGL ES 2.0 EGLConfig:
 * 1) RGBA8888 + 24-bit depth + 4x/2x MSAA (when anti-aliasing enabled)
 * 2) RGBA8888 + 24-bit depth (no MSAA)
 * 3) RGBA8888 + 16-bit depth (legacy GPU fallback)
 */
private class SmartEglConfigChooser(
    private val preferMsaa: Boolean
) : GLSurfaceView.EGLConfigChooser {
    override fun chooseConfig(
        egl: javax.microedition.khronos.egl.EGL10,
        display: javax.microedition.khronos.egl.EGLDisplay
    ): javax.microedition.khronos.egl.EGLConfig {
        val attempts = buildList {
            if (preferMsaa) {
                add(attribs(depth = 24, samples = 4))
                add(attribs(depth = 24, samples = 2))
            }
            add(attribs(depth = 24, samples = 0))
            add(attribs(depth = 16, samples = 0))
        }
        val numConfigs = IntArray(1)
        val configs = arrayOfNulls<javax.microedition.khronos.egl.EGLConfig>(1)
        for (spec in attempts) {
            if (egl.eglChooseConfig(display, spec, configs, 1, numConfigs) && numConfigs[0] > 0) {
                configs[0]?.let { return it }
            }
        }
        // Final guaranteed RGB565/16-bit fallback
        val fallback = intArrayOf(
            javax.microedition.khronos.egl.EGL10.EGL_RENDERABLE_TYPE, 4,
            javax.microedition.khronos.egl.EGL10.EGL_DEPTH_SIZE, 16,
            javax.microedition.khronos.egl.EGL10.EGL_NONE
        )
        require(egl.eglChooseConfig(display, fallback, configs, 1, numConfigs) && numConfigs[0] > 0) {
            "No compatible OpenGL ES 2.0 EGLConfig found"
        }
        return requireNotNull(configs[0])
    }

    private fun attribs(depth: Int, samples: Int): IntArray {
        val base = mutableListOf(
            javax.microedition.khronos.egl.EGL10.EGL_RENDERABLE_TYPE, 4,
            javax.microedition.khronos.egl.EGL10.EGL_RED_SIZE, 8,
            javax.microedition.khronos.egl.EGL10.EGL_GREEN_SIZE, 8,
            javax.microedition.khronos.egl.EGL10.EGL_BLUE_SIZE, 8,
            javax.microedition.khronos.egl.EGL10.EGL_ALPHA_SIZE, 0,
            javax.microedition.khronos.egl.EGL10.EGL_DEPTH_SIZE, depth,
            javax.microedition.khronos.egl.EGL10.EGL_STENCIL_SIZE, 0
        )
        if (samples > 0) {
            base.add(javax.microedition.khronos.egl.EGL10.EGL_SAMPLE_BUFFERS)
            base.add(1)
            base.add(javax.microedition.khronos.egl.EGL10.EGL_SAMPLES)
            base.add(samples)
        }
        base.add(javax.microedition.khronos.egl.EGL10.EGL_NONE)
        return base.toIntArray()
    }
}

