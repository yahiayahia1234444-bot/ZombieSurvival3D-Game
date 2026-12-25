package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.example.R
import com.example.data.attemptAutoSignIn
import com.example.data.isFacebookConfigured
import com.example.data.onFacebookSignInClicked
import com.example.data.onGoogleSignInClicked
import com.example.ui.theme.EmeraldBio
import com.example.ui.theme.HazardAmber
import com.example.ui.theme.ObsidianNight

private val FacebookBlue = Color(0xFF1877F2)

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit,
    onPlayOffline: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var loadingProvider by remember { mutableStateOf<String?>(null) }
    var autoChecking by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var infoMsg by remember { mutableStateOf<String?>(null) }
    var isArabic by remember { mutableStateOf(true) }
    val fbConfigured = remember(context) { isFacebookConfigured(context) }
    val isBusy = loadingProvider != null || autoChecking

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            scope = scope,
            onAuthSuccess = {
                autoChecking = false
                onAuthSuccess()
            },
            onUnauthenticated = {
                autoChecking = false
            }
        )
    }

    CompositionLocalProvider(LocalLayoutDirection provides if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr) {
    Box(modifier = Modifier.fillMaxSize().background(ObsidianNight)) {
        Image(
            painter = painterResource(id = R.drawable.img_hero_survival_1797803489731),
            contentDescription = "Zombie Survival 3D world artwork",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color(0xEE0A0F0E),
                            Color(0xBA0A0F0E),
                            Color(0x660A0F0E)
                        )
                    )
                )
        )

        androidx.compose.foundation.layout.Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 36.dp, vertical = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(32.dp)
        ) {
            Column(
                modifier = Modifier.weight(1.25f),
                verticalArrangement = Arrangement.Center
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.border(1.dp, EmeraldBio.copy(alpha = 0.5f), RoundedCornerShape(50))
                ) {
                    Text(
                        text = if (isArabic) {
                            "عالم مفتوح ثلاثي الأبعاد • 400 مرحلة • 30 منطقة • 20 شخصية • 350 زومبي • 50 سلاحاً"
                        } else {
                            "3D Open World • 400 Stages • 30 Zones • 20 Characters • 350 Zombies • 50 Weapons"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "ZOMBIE SURVIVAL 3D",
                    style = MaterialTheme.typography.displayLarge,
                    color = Color.White
                )
                Text(
                    text = if (isArabic) "نجاة الزومبي ثلاثية الأبعاد" else "Tactical Open-World Survival",
                    style = MaterialTheme.typography.headlineMedium,
                    color = HazardAmber
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = if (isArabic) {
                        "دخول رسمي عبر Google أو Facebook (لا نطلب كلمة المرور أبداً). يتم حفظ مشترياتك وأسلحتك ومراحل التقدم سحابياً، والفئة العمرية خاصة بك ولا تظهر لأي لاعب آخر."
                    } else {
                        "Official Google & Facebook OAuth (we never ask for passwords). All purchases, weapons, and stage progress sync safely; age group stays strictly private."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Surface(
                color = ObsidianNight.copy(alpha = 0.78f),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .weight(0.85f)
                    .widthIn(max = 360.dp)
                    .border(1.dp, EmeraldBio.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    androidx.compose.foundation.layout.Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (isArabic) "جاهز للبدء؟" else "Ready to Survive?",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        OutlinedButton(
                            onClick = { isArabic = !isArabic },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.height(48.dp).testTag("auth_language_toggle")
                        ) {
                            Text(
                                text = if (isArabic) "EN" else "عربي",
                                style = MaterialTheme.typography.labelLarge,
                                color = EmeraldBio
                            )
                        }
                    }

                    if (errorMsg != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("auth_error_banner")
                        ) {
                            Text(
                                text = errorMsg ?: "",
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(10.dp),
                                textAlign = TextAlign.Center
                            )
                        }
                    } else if (infoMsg != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("auth_info_banner")
                        ) {
                            Text(
                                text = infoMsg ?: "",
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(10.dp),
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    Button(
                        onClick = {
                            errorMsg = null
                            infoMsg = null
                            loadingProvider = "google"
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                scope = scope,
                                onAuthSuccess = {
                                    loadingProvider = null
                                    infoMsg = if (isArabic) "تم تسجيل الدخول بنجاح!" else "Signed in successfully!"
                                    onAuthSuccess()
                                },
                                onAuthError = { msg ->
                                    loadingProvider = null
                                    errorMsg = msg
                                },
                                onAuthCancelled = {
                                    loadingProvider = null
                                    infoMsg = if (isArabic) "تم إلغاء تسجيل الدخول." else "Sign-in cancelled."
                                }
                            )
                        },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldBio,
                            contentColor = ObsidianNight
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("google_sign_in_button")
                    ) {
                        if (loadingProvider == "google" || autoChecking) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = ObsidianNight,
                                strokeWidth = 2.5.dp
                            )
                        } else {
                            Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isArabic) "تسجيل الدخول بواسطة Google" else "Continue with Google",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Button(
                        onClick = {
                            errorMsg = null
                            infoMsg = null
                            loadingProvider = "facebook"
                            onFacebookSignInClicked(
                                context = context,
                                scope = scope,
                                linkToCurrentUser = false,
                                onAuthSuccess = {
                                    loadingProvider = null
                                    infoMsg = if (isArabic) "تم تسجيل الدخول عبر Facebook!" else "Signed in with Facebook!"
                                    onAuthSuccess()
                                },
                                onAuthError = { msg ->
                                    loadingProvider = null
                                    errorMsg = msg
                                },
                                onAuthCancelled = {
                                    loadingProvider = null
                                    infoMsg = if (isArabic) "تم إلغاء تسجيل الدخول عبر Facebook." else "Facebook sign-in cancelled."
                                }
                            )
                        },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = FacebookBlue,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("facebook_sign_in_button")
                    ) {
                        if (loadingProvider == "facebook") {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = Color.White,
                                strokeWidth = 2.5.dp
                            )
                        } else {
                            Icon(Icons.Default.Public, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = when {
                                    fbConfigured && isArabic -> "تسجيل الدخول باستخدام Facebook"
                                    fbConfigured -> "Continue with Facebook"
                                    isArabic -> "Facebook (بانتظار مفاتيح Meta)"
                                    else -> "Facebook (Meta keys pending)"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onPlayOffline,
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("play_offline_button")
                    ) {
                        Icon(
                            Icons.Default.WifiOff,
                            contentDescription = null,
                            tint = HazardAmber,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isArabic) "اللعب الفردي بدون إنترنت (Solo Offline)" else "Solo Offline Mode",
                            style = MaterialTheme.typography.labelLarge,
                            color = HazardAmber,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    androidx.compose.foundation.layout.Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.CloudDone, contentDescription = null, tint = EmeraldBio, modifier = Modifier.size(16.dp))
                        Text(
                            if (isArabic) "حفظ محلي وسحابي" else "Local & Cloud Save",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Icon(Icons.Default.Security, contentDescription = null, tint = HazardAmber, modifier = Modifier.size(16.dp))
                        Text(
                            if (isArabic) "حماية الحساب" else "Verified Auth",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
    }
}
