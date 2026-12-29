package com.example.ui.components

import android.media.MediaPlayer
import android.net.Uri
import android.widget.VideoView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.game.model.GraphicsTier
import com.example.ui.theme.EmeraldBio
import com.example.ui.theme.HazardAmber
import com.example.ui.theme.ObsidianNight
import kotlin.math.cos
import kotlin.math.sin

/**
 * Animated Home screen backdrop (strictly Home-only, never mounted during gameplay):
 * - Auto-plays muted seamless looping `res/raw/home_bg.mp4` when bundled.
 * - Falls back to a GPU-light animated Ken Burns + drifting fog + embers + tactical searchlight scene.
 * - Uses static image fallback on Low-end devices (`GraphicsTier.SMOOTH`) or when disabled in Settings.
 */
@Composable
fun HomeAnimatedBackdrop(
    enabled: Boolean,
    graphicsTier: GraphicsTier,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val rawVideoResId = remember(context) {
        context.resources.getIdentifier("home_bg", "raw", context.packageName)
    }
    val allowAnimation = enabled && graphicsTier != GraphicsTier.SMOOTH

    Box(modifier = modifier.background(ObsidianNight)) {
        if (allowAnimation && rawVideoResId != 0) {
            val videoUri = remember(context.packageName, rawVideoResId) {
                Uri.parse("android.resource://${context.packageName}/$rawVideoResId")
            }
            AndroidView(
                factory = { ctx ->
                    VideoView(ctx).apply {
                        setVideoURI(videoUri)
                        setOnPreparedListener { mp: MediaPlayer ->
                            mp.isLooping = true
                            mp.setVolume(0f, 0f)
                            mp.setVideoScalingMode(MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING)
                            start()
                        }
                        setOnErrorListener { _, _, _ -> true }
                    }
                },
                onRelease = { view ->
                    runCatching { view.stopPlayback() }
                },
                modifier = Modifier.fillMaxSize()
            )
        } else if (allowAnimation) {
            val transition = rememberInfiniteTransition(label = "home_live_backdrop")
            val pan by transition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 18000, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "home_pan"
            )
            val drift by transition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 11000, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "home_drift"
            )
            val scale = 1.04f + pan * 0.08f
            val tx = (pan - 0.5f) * 26f
            val ty = (0.5f - pan) * 10f

            Image(
                painter = painterResource(id = R.drawable.img_hero_survival_1797803489731),
                contentDescription = "Survival Animated Backdrop",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = tx
                        translationY = ty
                    }
            )

            // Subtle live fog wisps, floating embers, and tactical searchlight cone
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val angle = drift * 6.283185f

                // Sweeping overhead searchlight beam
                val beamX = w * (0.28f + 0.44f * (0.5f + 0.5f * sin(angle * 0.5f)))
                val beamPath = Path().apply {
                    moveTo(beamX - w * 0.04f, -20f)
                    lineTo(beamX + w * 0.04f, -20f)
                    lineTo(beamX + w * 0.24f, h * 0.85f)
                    lineTo(beamX - w * 0.16f, h * 0.85f)
                    close()
                }
                drawPath(
                    path = beamPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            EmeraldBio.copy(alpha = 0.14f),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = h * 0.82f
                    )
                )

                // Drifting low atmospheric fog banks
                for (i in 0..2) {
                    val fx = ((drift * w * 0.65f + i * w * 0.42f) % (w * 1.4f)) - w * 0.2f
                    val fy = h * (0.62f + i * 0.11f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0x2A7DA39D),
                                Color.Transparent
                            ),
                            center = Offset(fx, fy),
                            radius = w * 0.28f
                        ),
                        center = Offset(fx, fy),
                        radius = w * 0.28f
                    )
                }

                // Floating warm survival embers (10 lightweight particles)
                for (i in 0 until 10) {
                    val seed = i * 1.73f
                    val p = (drift + i * 0.13f) % 1f
                    val ex = w * (((i * 0.17f + 0.08f) + sin(angle + seed) * 0.035f).coerceIn(0.02f, 0.98f))
                    val ey = h * (1.0f - p)
                    val radius = (1.6f + (i % 3) * 1.1f).dp.toPx()
                    val alpha = (sin(p * 3.14159f) * 0.65f).coerceIn(0f, 0.65f)
                    drawCircle(
                        color = if (i % 3 == 0) EmeraldBio.copy(alpha = alpha * 0.7f) else HazardAmber.copy(alpha = alpha),
                        radius = radius,
                        center = Offset(ex, ey)
                    )
                    // Secondary micro-glint
                    if (i % 4 == 0) {
                        val gx = ex + cos(angle + seed) * 6f
                        drawCircle(
                            color = Color.White.copy(alpha = alpha * 0.35f),
                            radius = radius * 0.5f,
                            center = Offset(gx, ey - 3f)
                        )
                    }
                }
            }
        } else {
            // Static image fallback (Low graphics tier or user disabled animated backdrop)
            Image(
                painter = painterResource(id = R.drawable.img_hero_survival_1797803489731),
                contentDescription = "Survival Backdrop",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Readable dark survival vignette over video / live canvas / static image
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0x280A0F0E), Color(0x9E0A0F0E), Color(0xF00A0F0E))
                    )
                )
        )
    }
}
