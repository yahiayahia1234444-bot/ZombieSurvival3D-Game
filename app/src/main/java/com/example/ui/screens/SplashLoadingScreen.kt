package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.loading.StartupProgressState
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.EmeraldBio
import com.example.ui.theme.HazardAmber
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.SignalCyan

@Composable
fun SplashLoadingScreen(
    state: StartupProgressState,
    versionName: String,
    isAr: Boolean = true,
    onRetry: () -> Unit = {}
) {
    val infinite = rememberInfiniteTransition(label = "splash_motion")
    val bgScale by infinite.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 8500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bg_zoom"
    )
    val glowAlpha by infinite.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "logo_glow"
    )
    val animatedProgress by animateFloatAsState(
        targetValue = (state.percent / 100f).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "load_bar"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianNight)
            .testTag("splash_loading_screen")
    ) {
        // Cinematic backdrop matching Zombie Survival 3D world identity
        Image(
            painter = painterResource(R.drawable.img_hero_survival_1797803489731),
            contentDescription = "Zombie Survival 3D cinematic world",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .scale(bgScale)
                .alpha(0.72f)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xA6060B0C),
                            Color(0x88080E10),
                            Color(0xF5070B0C)
                        )
                    )
                )
        )

        // Top-right subtle version badge
        Surface(
            color = ObsidianNight.copy(alpha = 0.72f),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(18.dp)
                .border(1.dp, EmeraldBio.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
        ) {
            Text(
                text = "v$versionName",
                style = MaterialTheme.typography.labelMedium,
                color = EmeraldBio,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }

        // Center Official Identity (Logo + Game Name)
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(bottom = 42.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(116.dp)
                        .clip(CircleShape)
                        .border(2.dp, EmeraldBio.copy(alpha = glowAlpha), CircleShape)
                        .background(EmeraldBio.copy(alpha = glowAlpha * 0.14f))
                )
                Image(
                    painter = painterResource(R.drawable.app_icon_zombie_1797803489297),
                    contentDescription = "Zombie Survival 3D official logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(96.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .border(2.dp, HazardAmber.copy(alpha = 0.85f), RoundedCornerShape(22.dp))
                )
            }
            Text(
                text = "ZOMBIE SURVIVAL 3D",
                color = Color.White,
                fontSize = 30.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.6.sp,
                textAlign = TextAlign.Center
            )
            Surface(
                color = Color(0xCC0D181A),
                shape = RoundedCornerShape(50),
                modifier = Modifier.border(1.dp, SignalCyan.copy(alpha = 0.45f), RoundedCornerShape(50))
            ) {
                Text(
                    text = if (isAr) "8 فصول • 400 مرحلة • بقاء وتصويب ثلاثي الأبعاد"
                    else "8 Chapters • 400 Stages • 3D Survival Action",
                    style = MaterialTheme.typography.labelMedium,
                    color = HazardAmber,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                )
            }
        }

        // Bottom Real Progress Bar (0% -> 100%) or Safe Retry Card on Failure
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .padding(horizontal = 28.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (state.failed) {
                Surface(
                    color = Color(0xEE1F1012),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.5.dp, AlertCrimson, RoundedCornerShape(14.dp))
                        .testTag("splash_error_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = AlertCrimson, modifier = Modifier.size(28.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (isAr) state.messageAr else state.messageEn,
                                color = Color.White,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = (if (isAr) state.errorReasonAr else state.errorReasonEn).orEmpty(),
                                color = Color(0xFFFFCDD2),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Button(
                            onClick = onRetry,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldBio, contentColor = ObsidianNight),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.height(48.dp).testTag("splash_retry_button")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isAr) "إعادة المحاولة" else "Retry", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isAr) state.messageAr else state.messageEn,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        modifier = Modifier.weight(1f).testTag("splash_status_message")
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = "${state.percent.coerceIn(0, 100)}%",
                        style = MaterialTheme.typography.titleMedium,
                        color = EmeraldBio,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.testTag("splash_progress_percent")
                    )
                }

                // Sleek commercial bar track
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xB3151F22))
                        .border(1.dp, EmeraldBio.copy(alpha = 0.42f), RoundedCornerShape(8.dp))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedProgress)
                            .height(10.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(SignalCyan, EmeraldBio, HazardAmber)
                                )
                            )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (state.usedSmartCache) {
                            if (isAr) "تحميل ذكي من الذاكرة المؤقتة" else "Smart cache verified"
                        } else {
                            if (isAr) "تهيئة الموارد والتحقق من السلامة" else "Initializing & verifying assets"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFB0BEC5)
                    )
                    Text(
                        text = "Zombie Survival 3D",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF90A4AE)
                    )
                }
            }
        }
    }
}
