package com.example.ui.screens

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.attemptAutoSignIn
import com.example.data.checkPendingOAuthResult
import com.example.data.isFacebookConfigured
import com.example.data.onAppleSignInClicked
import com.example.data.onEmailPasswordResetClicked
import com.example.data.onEmailRegisterClicked
import com.example.data.onEmailSignInClicked
import com.example.data.onFacebookSignInClicked
import com.example.data.onGoogleSignInClicked
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.BunkerCard
import com.example.ui.theme.BunkerCardHigh
import com.example.ui.theme.BunkerOutline
import com.example.ui.theme.EmeraldBio
import com.example.ui.theme.HazardAmber
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.SignalCyan
import com.example.ui.components.SafeOutlinedTextField
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

private val FacebookBlue = Color(0xFF1877F2)
private val AppleSurface = Color(0xFF111418)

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
    var showEmailForm by remember { mutableStateOf(false) }
    var isRegisterMode by remember { mutableStateOf(false) }
    var emailInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    val fbConfigured = remember(context) { isFacebookConfigured(context) }
    val isBusy = loadingProvider != null || autoChecking

    LaunchedEffect(Unit) {
        checkPendingOAuthResult(
            scope = scope,
            onAuthSuccess = {
                autoChecking = false
                infoMsg = if (isArabic) "تم تسجيل الدخول بنجاح!" else "Signed in successfully!"
                onAuthSuccess()
            },
            onAuthError = { msg ->
                autoChecking = false
                errorMsg = msg
            },
            onAuthCancelled = {
                autoChecking = false
                infoMsg = if (isArabic) "تم إلغاء تسجيل الدخول." else "Sign-in cancelled."
            },
            onNoPending = {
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
                                Color(0xF00A0F0E),
                                Color(0xC60A0F0E),
                                Color(0x780A0F0E)
                            )
                        )
                    )
            )

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
                    .padding(horizontal = 24.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1.1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.Center
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.88f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.border(1.dp, EmeraldBio.copy(alpha = 0.5f), RoundedCornerShape(50))
                    ) {
                        Text(
                            text = if (isArabic) {
                                "400 مرحلة • 30 منطقة • 20 شخصية • 350 زومبي • 50 سلاحاً"
                            } else {
                                "400 Stages • 30 Zones • 20 Characters • 350 Zombies • 50 Weapons"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "ZOMBIE SURVIVAL 3D",
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Black,
                        color = TextPrimary
                    )
                    Text(
                        text = if (isArabic) "نظام حساب موحّد ومتوافق عبر الأجهزة" else "Unified Cross-Device Survival Account",
                        style = MaterialTheme.typography.titleMedium,
                        color = HazardAmber,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (isArabic) {
                            "سجّل الدخول عبر Google أو Facebook أو Apple أو البريد الإلكتروني. يمكنك ربط جميع مزوّدي الدخول ونقل تقدّمك برمز ربط آمن (Link Code) بنفس معرّف اللاعب (Player ID) دون ضياع المشتريات."
                        } else {
                            "Sign in with Google, Facebook, Apple, or Email & Password. Link multiple providers and transfer progress with a one-time Link Code under the exact same Player ID."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.CloudDone, contentDescription = null, tint = EmeraldBio, modifier = Modifier.size(16.dp))
                        Text(
                            if (isArabic) "حفظ سحابي ومحلي" else "Cloud & Local Save",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                        Icon(Icons.Default.Security, contentDescription = null, tint = HazardAmber, modifier = Modifier.size(16.dp))
                        Text(
                            if (isArabic) "تشفير كامل وخصوصية العمر" else "Verified Auth & Private Age",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }

                Surface(
                    color = BunkerCard.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .weight(0.95f)
                        .widthIn(max = 390.dp)
                        .border(1.dp, EmeraldBio.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (showEmailForm) {
                                    if (isRegisterMode) {
                                        if (isArabic) "إنشاء حساب بالبريد" else "Create Email Account"
                                    } else {
                                        if (isArabic) "الدخول بالبريد الإلكتروني" else "Email Sign In"
                                    }
                                } else {
                                    if (isArabic) "جاهز للبدء؟" else "Ready to Survive?"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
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
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, AlertCrimson.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                                    .testTag("auth_error_banner")
                            ) {
                                Text(
                                    text = errorMsg ?: "",
                                    color = TextPrimary,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(10.dp),
                                    textAlign = TextAlign.Center
                                )
                            }
                        } else if (infoMsg != null) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, EmeraldBio.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                                    .testTag("auth_info_banner")
                            ) {
                                Text(
                                    text = infoMsg ?: "",
                                    color = TextPrimary,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(10.dp),
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        if (showEmailForm) {
                            val fieldColors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = EmeraldBio,
                                unfocusedBorderColor = BunkerOutline,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary,
                                focusedContainerColor = BunkerCardHigh,
                                unfocusedContainerColor = BunkerCardHigh,
                                focusedLabelColor = EmeraldBio,
                                unfocusedLabelColor = TextSecondary
                            )
                            SafeOutlinedTextField(
                                value = emailInput,
                                onValueChange = { emailInput = it },
                                label = { Text(if (isArabic) "البريد الإلكتروني" else "Email") },
                                leadingIcon = { Icon(Icons.Default.AlternateEmail, null, tint = EmeraldBio) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                colors = fieldColors,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().testTag("auth_email_input")
                            )
                            SafeOutlinedTextField(
                                value = passwordInput,
                                onValueChange = { passwordInput = it },
                                label = { Text(if (isArabic) "كلمة المرور (6+ أحرف)" else "Password (6+ chars)") },
                                leadingIcon = { Icon(Icons.Default.Lock, null, tint = HazardAmber) },
                                trailingIcon = {
                                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                        Icon(
                                            if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = if (passwordVisible) "Hide password" else "Show password",
                                            tint = TextSecondary
                                        )
                                    }
                                },
                                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                colors = fieldColors,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().testTag("auth_password_input")
                            )
                            Button(
                                onClick = {
                                    errorMsg = null
                                    infoMsg = null
                                    loadingProvider = "email"
                                    val onOk = {
                                        loadingProvider = null
                                        infoMsg = if (isArabic) "تم تسجيل الدخول بالبريد الإلكتروني!" else "Signed in with email!"
                                        onAuthSuccess()
                                    }
                                    val onErr: (String) -> Unit = { msg ->
                                        loadingProvider = null
                                        errorMsg = msg
                                    }
                                    if (isRegisterMode) {
                                        onEmailRegisterClicked(context, emailInput, passwordInput, scope, onOk, onErr)
                                    } else {
                                        onEmailSignInClicked(context, emailInput, passwordInput, scope, onOk, onErr)
                                    }
                                },
                                enabled = !isBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldBio, contentColor = ObsidianNight),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("auth_email_submit_button")
                            ) {
                                if (loadingProvider == "email") {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = ObsidianNight, strokeWidth = 2.dp)
                                } else {
                                    Text(
                                        text = if (isRegisterMode) {
                                            if (isArabic) "إنشاء الحساب" else "Create Account"
                                        } else {
                                            if (isArabic) "تسجيل الدخول" else "Sign In"
                                        },
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = { isRegisterMode = !isRegisterMode; errorMsg = null; infoMsg = null },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text(
                                        if (isRegisterMode) {
                                            if (isArabic) "لدي حساب" else "Have account?"
                                        } else {
                                            if (isArabic) "حساب جديد" else "New account?"
                                        },
                                        color = SignalCyan,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        errorMsg = null
                                        infoMsg = null
                                        onEmailPasswordResetClicked(
                                            context = context,
                                            email = emailInput,
                                            scope = scope,
                                            onSuccess = { infoMsg = it },
                                            onError = { errorMsg = it }
                                        )
                                    },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text(
                                        if (isArabic) "نسيت كلمة المرور؟" else "Reset password",
                                        color = HazardAmber,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = { showEmailForm = false; errorMsg = null; infoMsg = null },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Text(if (isArabic) "رجوع لخيارات الدخول" else "Back to providers", color = TextPrimary)
                            }
                        } else {
                            // Google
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
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldBio, contentColor = ObsidianNight),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("google_sign_in_button")
                            ) {
                                if (loadingProvider == "google" || autoChecking) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = ObsidianNight, strokeWidth = 2.5.dp)
                                } else {
                                    Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (isArabic) "تسجيل الدخول عبر Google" else "Continue with Google",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            // Facebook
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
                                colors = ButtonDefaults.buttonColors(containerColor = FacebookBlue, contentColor = Color.White),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("facebook_sign_in_button")
                            ) {
                                if (loadingProvider == "facebook") {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.5.dp)
                                } else {
                                    Icon(Icons.Default.Public, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = when {
                                            fbConfigured && isArabic -> "تسجيل الدخول عبر Facebook"
                                            fbConfigured -> "Continue with Facebook"
                                            isArabic -> "Facebook (يتطلب مفاتيح Meta)"
                                            else -> "Facebook (Meta keys pending)"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            // Apple
                            Button(
                                onClick = {
                                    errorMsg = null
                                    infoMsg = null
                                    loadingProvider = "apple"
                                    onAppleSignInClicked(
                                        context = context,
                                        scope = scope,
                                        linkToCurrentUser = false,
                                        onAuthSuccess = {
                                            loadingProvider = null
                                            infoMsg = if (isArabic) "تم تسجيل الدخول عبر Apple!" else "Signed in with Apple!"
                                            onAuthSuccess()
                                        },
                                        onAuthError = { msg ->
                                            loadingProvider = null
                                            errorMsg = msg
                                        },
                                        onAuthCancelled = {
                                            loadingProvider = null
                                            infoMsg = if (isArabic) "تم إلغاء تسجيل الدخول عبر Apple." else "Apple sign-in cancelled."
                                        }
                                    )
                                },
                                enabled = !isBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = AppleSurface, contentColor = TextPrimary),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .border(1.dp, TextSecondary.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                                    .testTag("apple_sign_in_button")
                            ) {
                                if (loadingProvider == "apple") {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = TextPrimary, strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Default.AccountCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (isArabic) "Sign in with Apple" else "Sign in with Apple",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            // Email / Password trigger
                            OutlinedButton(
                                onClick = {
                                    errorMsg = null
                                    infoMsg = null
                                    showEmailForm = true
                                },
                                enabled = !isBusy,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("email_sign_in_open_button")
                            ) {
                                Icon(Icons.Default.Email, contentDescription = null, tint = SignalCyan, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (isArabic) "الدخول بالبريد وكلمة المرور" else "Email & Password",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = SignalCyan,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            // Guest / Offline mode (local save only — no fake anonymous cloud session)
                            OutlinedButton(
                                onClick = onPlayOffline,
                                enabled = !isBusy,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("play_offline_button")
                            ) {
                                Icon(Icons.Default.WifiOff, contentDescription = null, tint = HazardAmber, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (isArabic) "دخول كضيف (حفظ محلي)" else "Play as Guest (Local Save)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = HazardAmber,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = if (isArabic) {
                                    "وضع الضيف يحفظ تقدمك محلياً ويمكنك تسجيل الدخول لاحقاً لربط وحماية حسابك سحابياً."
                                } else {
                                    "Guest mode saves locally on this device. Sign in anytime later to protect & link your progress."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}
