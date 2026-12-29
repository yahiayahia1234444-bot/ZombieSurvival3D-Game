package com.example.lastdawn.engine

import android.opengl.GLSurfaceView
import android.view.MotionEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.example.game.model.GraphicsTier

/**
 * Multi-touch OpenGL ES 2.0 viewport for THE LAST DAWN – OPEN WORLD SURVIVAL.
 * Mirrors classic `ZombieGameSurface` pointer-ID tracking so left joystick, right-side
 * camera look (`tx >= width * 0.35f`), and Fire button operate simultaneously with zero jumps.
 */
@Composable
fun LastDawnGameSurface(
    simulation: LastDawnSimulation,
    graphicsTier: GraphicsTier,
    dayNightEnabled: Boolean,
    onHudSnapshot: (LastDawnHudSnapshot) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val renderer = remember(simulation) {
        LastDawnGlRenderer(context, simulation, onHudSnapshot)
    }
    renderer.graphicsTier = graphicsTier
    renderer.dayNightEnabled = dayNightEnabled

    val glView = remember(renderer) {
        object : GLSurfaceView(context) {
            private var lookPointerId = MotionEvent.INVALID_POINTER_ID
            private var lastLookX = 0f
            private var lastLookY = 0f

            override fun onTouchEvent(event: MotionEvent): Boolean {
                if (simulation.isPaused) {
                    lookPointerId = MotionEvent.INVALID_POINTER_ID
                    return false
                }
                val lookStartX = width * 0.35f
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                        val idx = event.actionIndex
                        val tx = event.getX(idx)
                        val ty = event.getY(idx)
                        val pid = event.getPointerId(idx)
                        if (lookPointerId == MotionEvent.INVALID_POINTER_ID && tx >= lookStartX) {
                            lookPointerId = pid
                            lastLookX = tx
                            lastLookY = ty
                        }
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        if (lookPointerId != MotionEvent.INVALID_POINTER_ID) {
                            val idx = event.findPointerIndex(lookPointerId)
                            if (idx >= 0) {
                                val nx = event.getX(idx)
                                val ny = event.getY(idx)
                                val dx = nx - lastLookX
                                val dy = ny - lastLookY
                                lastLookX = nx
                                lastLookY = ny
                                simulation.rotateCamera(dx, dy)
                            }
                        }
                        return true
                    }
                    MotionEvent.ACTION_POINTER_UP -> {
                        val pid = event.getPointerId(event.actionIndex)
                        if (pid == lookPointerId) {
                            lookPointerId = MotionEvent.INVALID_POINTER_ID
                        }
                        return true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        lookPointerId = MotionEvent.INVALID_POINTER_ID
                        return true
                    }
                }
                return super.onTouchEvent(event)
            }
        }.apply {
            setEGLContextClientVersion(2)
            preserveEGLContextOnPause = true
            setRenderer(renderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }
    }

    DisposableEffect(glView) {
        glView.onResume()
        onDispose { glView.onPause() }
    }

    AndroidView(factory = { glView }, modifier = modifier)
}
