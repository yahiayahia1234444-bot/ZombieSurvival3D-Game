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
        var lastTouchX = 0f
        object : GLSurfaceView(context) {
            override fun onTouchEvent(event: MotionEvent): Boolean {
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        lastTouchX = event.x
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = event.x - lastTouchX
                        lastTouchX = event.x
                        simulation.lookYawDelta += dx * simulation.state.cameraSensitivity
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
