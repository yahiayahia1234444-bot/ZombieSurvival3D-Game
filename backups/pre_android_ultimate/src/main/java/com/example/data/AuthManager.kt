package com.example.data

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.facebook.AccessToken
import com.facebook.CallbackManager
import com.facebook.FacebookCallback
import com.facebook.FacebookException
import com.facebook.FacebookSdk
import com.facebook.login.LoginManager
import com.facebook.login.LoginResult
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FacebookAuthProvider
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.OAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.security.MessageDigest

/** Public APK signing key hash hint for Meta Developers Console diagnostics (not a secret). */
const val ANDROID_DEBUG_KEY_HASH_HINT = "w4Lp3ISFojXibQYPLY0dYd2tAlE="

/**
 * Pure Kotlin mapper for Firebase Auth & OAuth (Facebook/Apple/Google) error codes and messages.
 * Produces clear, actionable Arabic/English messages with zero Android/Firebase runtime dependency.
 */
object AuthErrorMapper {
    fun map(
        provider: String,
        errorCode: String?,
        rawMessage: String?,
        linkToCurrentUser: Boolean = false,
        isArabic: Boolean = true
    ): AuthMappedError {
        val code = errorCode.orEmpty().trim().uppercase()
        val msg = rawMessage.orEmpty().trim()
        val lower = msg.lowercase()
        val prov = provider.lowercase()

        if (code == "ERROR_WEB_CONTEXT_CANCELED" ||
            "cancel" in lower ||
            "dismiss" in lower ||
            "user canceled" in lower
        ) {
            return AuthMappedError(
                cancelled = true,
                code = code.ifBlank { "CANCELLED" },
                message = if (isArabic) "تم إلغاء تسجيل الدخول." else "Sign-in cancelled."
            )
        }

        if (code == "ERROR_PROVIDER_ALREADY_LINKED") {
            return AuthMappedError(
                cancelled = false,
                code = code,
                message = when {
                    prov == "facebook" && isArabic -> "حساب Facebook مرتبط بالفعل بحسابك الحالي."
                    prov == "apple" && isArabic -> "حساب Apple مرتبط بالفعل بحسابك الحالي."
                    isArabic -> "طريقة تسجيل الدخول هذه مرتبطة بالفعل بحسابك."
                    else -> "This sign-in provider is already linked to your account."
                }
            )
        }

        if (code == "ERROR_CREDENTIAL_ALREADY_IN_USE") {
            return AuthMappedError(
                cancelled = false,
                code = code,
                message = when {
                    prov == "facebook" && isArabic ->
                        "حساب Facebook هذا مرتبط بالفعل بلاعب آخر. لا يمكن إنشاء حسابات مكررة."
                    prov == "apple" && isArabic ->
                        "حساب Apple هذا مرتبط بالفعل بلاعب آخر. لا يمكن إنشاء حسابات مكررة."
                    isArabic -> "هذا الحساب مرتبط بالفعل بلاعب آخر."
                    else -> "This provider account is already linked to another player."
                }
            )
        }

        if (code == "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL") {
            return AuthMappedError(
                cancelled = false,
                code = code,
                message = when {
                    linkToCurrentUser && isArabic ->
                        "هذا البريد مرتبط بحساب آخر. سجّل الدخول بالحساب الأساسي أو استخدم رمز الربط (Link Code) لدمج الحسابين."
                    prov == "facebook" && isArabic ->
                        "هذا البريد مرتبط بحساب Google أو البريد مسجّل مسبقاً. سجّل الدخول به أولاً ثم اربط Facebook من الإعدادات للحفاظ على نفس Player ID."
                    prov == "apple" && isArabic ->
                        "هذا البريد مرتبط بحساب آخر. سجّل الدخول به أولاً ثم اربط Apple من الإعدادات للحفاظ على نفس Player ID."
                    isArabic ->
                        "هذا البريد مرتبط بطريقة دخول أخرى. سجّل الدخول بها أولاً ثم اربط الحساب من الإعدادات."
                    else ->
                        "This email is already linked to another sign-in method. Sign in with it first, then link this provider in Settings."
                }
            )
        }

        if (prov == "facebook") {
            if ("key hash" in lower || "invalid key" in lower) {
                return AuthMappedError(
                    cancelled = false,
                    code = "FB_KEY_HASH_MISMATCH",
                    message = if (isArabic) {
                        "توقيع Android Key Hash غير مسجّل في Meta Developers Console. أضف المفتاح: $ANDROID_DEBUG_KEY_HASH_HINT"
                    } else {
                        "Android Key Hash is missing in Meta Developers Console. Add: $ANDROID_DEBUG_KEY_HASH_HINT"
                    }
                )
            }
            if ("app not set up" in lower || "not configured" in lower || "development mode" in lower || "not active" in lower) {
                return AuthMappedError(
                    cancelled = false,
                    code = "FB_APP_MODE_RESTRICTED",
                    message = if (isArabic) {
                        "تطبيق Meta في وضع التطوير أو غير مكتمل الإعداد. أضف حسابك كـ Tester أو فعّل الوضع المباشر (Live) في Meta Developers Console."
                    } else {
                        "Meta app is in Development Mode or incomplete. Add your account as a Tester or switch the app to Live mode."
                    }
                )
            }
            if ("client token" in lower || "application id" in lower || "invalid app id" in lower) {
                return AuthMappedError(
                    cancelled = false,
                    code = "FB_BAD_CONFIG",
                    message = if (isArabic) {
                        "بيانات Meta غير صالحة (facebook_app_id أو facebook_client_token). راجعها في Meta Developers Console وأعد البناء."
                    } else {
                        "Invalid Meta configuration (facebook_app_id or facebook_client_token). Verify in Meta Developers Console and rebuild."
                    }
                )
            }
        }

        return when {
            code == "ERROR_OPERATION_NOT_ALLOWED" || "operation-not-allowed" in lower || "not enabled" in lower ->
                AuthMappedError(
                    cancelled = false,
                    code = code.ifBlank { "ERROR_OPERATION_NOT_ALLOWED" },
                    message = when {
                        prov == "facebook" && isArabic ->
                            "مزود Facebook غير مفعّل في Firebase Console. فعّل Facebook وأضف App ID وApp Secret وRedirect URI: https://gen-lang-client-0983327498.firebaseapp.com/__/auth/handler"
                        prov == "apple" && isArabic ->
                            "مزود Apple غير مفعّل في Firebase Console. يتطلب حساب Apple Developer مدفوعاً (Service ID وTeam ID ومفتاح .p8)."
                        isArabic -> "طريقة تسجيل الدخول هذه غير مفعّلة حالياً في Firebase Console."
                        else -> "This sign-in provider is not enabled in Firebase Console."
                    }
                )
            code == "ERROR_WEB_CONTEXT_ALREADY_PRESENTED" ->
                AuthMappedError(
                    cancelled = false,
                    code = code,
                    message = if (isArabic) "نافذة تسجيل الدخول مفتوحة بالفعل. أغلقها وحاول مجدداً." else "A sign-in window is already open. Close it and retry."
                )
            code == "ERROR_WEB_INTERNAL_ERROR" ->
                AuthMappedError(
                    cancelled = false,
                    code = code,
                    message = when {
                        prov == "apple" && isArabic ->
                            "تعذر إتمام مصادقة Apple عبر المتصفح. تأكد من تفعيل Apple Provider ووجود Redirect URI الصحيح في Firebase وApple Developer."
                        isArabic -> "حدث خطأ داخلي أثناء فتح نافذة تسجيل الدخول. حاول مجدداً."
                        else -> "Internal web auth error. Check OAuth provider configuration and try again."
                    }
                )
            code == "ERROR_REQUIRES_RECENT_LOGIN" ->
                AuthMappedError(
                    cancelled = false,
                    code = code,
                    message = if (isArabic) "لأسباب أمنية، سجّل خروجك ثم أعد الدخول قبل ربط هذا الحساب." else "For security, please sign in again before linking this account."
                )
            code == "ERROR_USER_DISABLED" ->
                AuthMappedError(
                    cancelled = false,
                    code = code,
                    message = if (isArabic) "تم تعطيل هذا الحساب. تواصل مع الدعم الفني." else "This account has been disabled."
                )
            code == "ERROR_INVALID_CREDENTIAL" || code == "ERROR_WRONG_PASSWORD" || code == "ERROR_USER_NOT_FOUND" ||
                "invalid-credential" in lower || "wrong-password" in lower || "user-not-found" in lower ->
                AuthMappedError(
                    cancelled = false,
                    code = code.ifBlank { "ERROR_INVALID_CREDENTIAL" },
                    message = when {
                        prov == "facebook" && isArabic ->
                            "بيانات اعتماد Facebook غير صالحة أو منتهية. تأكد من تطابق App ID وApp Secret بين Meta وFirebase."
                        prov == "apple" && isArabic ->
                            "بيانات اعتماد Apple غير صالحة أو منتهية. راجع إعدادات Service ID ومفتاح .p8 في Firebase."
                        isArabic -> "البريد الإلكتروني أو كلمة المرور غير صحيحة."
                        else -> "Invalid credentials. Please try again."
                    }
                )
            code == "ERROR_EMAIL_ALREADY_IN_USE" || "email-already-in-use" in lower ->
                AuthMappedError(
                    cancelled = false,
                    code = code.ifBlank { "ERROR_EMAIL_ALREADY_IN_USE" },
                    message = if (isArabic) "هذا البريد الإلكتروني مستخدم بالفعل. جرّب تسجيل الدخول." else "This email is already in use. Try signing in."
                )
            code == "ERROR_WEAK_PASSWORD" || "weak-password" in lower ->
                AuthMappedError(
                    cancelled = false,
                    code = code.ifBlank { "ERROR_WEAK_PASSWORD" },
                    message = if (isArabic) "كلمة المرور ضعيفة جداً. استخدم 6 أحرف على الأقل." else "Password is too weak (minimum 6 characters)."
                )
            code == "ERROR_INVALID_EMAIL" || "invalid-email" in lower ->
                AuthMappedError(
                    cancelled = false,
                    code = code.ifBlank { "ERROR_INVALID_EMAIL" },
                    message = if (isArabic) "صيغة البريد الإلكتروني غير صحيحة." else "Invalid email address format."
                )
            code == "ERROR_TOO_MANY_REQUESTS" || "too-many-requests" in lower ->
                AuthMappedError(
                    cancelled = false,
                    code = code.ifBlank { "ERROR_TOO_MANY_REQUESTS" },
                    message = if (isArabic) "محاولات كثيرة متتالية. انتظر قليلاً ثم حاول مجدداً." else "Too many attempts. Please wait a moment and try again."
                )
            code == "ERROR_NETWORK_REQUEST_FAILED" || "network" in lower || "timeout" in lower ->
                AuthMappedError(
                    cancelled = false,
                    code = code.ifBlank { "ERROR_NETWORK_REQUEST_FAILED" },
                    message = if (isArabic) "تعذر الاتصال بالخادم. تحقق من الإنترنت وحاول مجدداً." else "Network error. Check your connection and try again."
                )
            else ->
                AuthMappedError(
                    cancelled = false,
                    code = code.ifBlank { "AUTH_ERROR" },
                    message = msg.ifBlank {
                        when (prov) {
                            "facebook" -> if (isArabic) "فشل تسجيل الدخول باستخدام Facebook." else "Facebook sign-in failed."
                            "apple" -> if (isArabic) "تعذر إتمام تسجيل الدخول عبر Apple." else "Apple sign-in failed."
                            "google" -> if (isArabic) "فشل تسجيل الدخول عبر Google." else "Google sign-in failed."
                            else -> if (isArabic) "فشل تسجيل الدخول." else "Sign-in failed."
                        }
                    }
                )
        }
    }
}

data class AuthMappedError(
    val cancelled: Boolean,
    val code: String,
    val message: String
)

object FacebookAuthBridge {
    val callbackManager: CallbackManager = CallbackManager.Factory.create()
    @Volatile var lastAccessToken: String = ""
    @Volatile var lastAccessTokenExpiresAtMs: Long = 0L

    /** Stores a verified Facebook user token alongside its expiry timestamp (never logged). */
    fun storeVerifiedToken(token: String, expiresAtMs: Long) {
        if (token.isBlank()) {
            clear()
            return
        }
        lastAccessToken = token
        lastAccessTokenExpiresAtMs = expiresAtMs
    }

    /** Returns an active non-expired Facebook OAuth user token, or empty string if missing/expired. */
    fun currentActiveToken(nowMs: Long = System.currentTimeMillis()): String {
        val sdkToken = runCatching {
            if (FacebookSdk.isInitialized()) AccessToken.getCurrentAccessToken() else null
        }.getOrNull()
        if (sdkToken != null) {
            if (sdkToken.isExpired) {
                clear()
                return ""
            }
            return sdkToken.token
        }
        if (lastAccessToken.isBlank()) return ""
        if (lastAccessTokenExpiresAtMs > 0L && nowMs >= lastAccessTokenExpiresAtMs) {
            clear()
            return ""
        }
        return lastAccessToken
    }

    fun clear() {
        lastAccessToken = ""
        lastAccessTokenExpiresAtMs = 0L
    }
}

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** Deterministic, collision-resistant, immutable Player ID derived once from Firebase UID. */
fun generateStablePlayerId(uid: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(uid.toByteArray(Charsets.UTF_8))
    val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    val sb = StringBuilder("ZS-")
    for (i in 0 until 8) {
        sb.append(chars[(digest[i].toInt() and 0xFF) % chars.length])
    }
    return sb.toString()
}

fun isNetworkAvailable(context: Context): Boolean {
    return try {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    } catch (_: Exception) {
        true
    }
}

fun facebookMissingConfigKeys(context: Context): List<String> {
    val missing = mutableListOf<String>()
    val appId = runCatching { context.getString(R.string.facebook_app_id).trim() }.getOrDefault("")
    val clientToken = runCatching { context.getString(R.string.facebook_client_token).trim() }.getOrDefault("")
    val scheme = runCatching { context.getString(R.string.fb_login_protocol_scheme).trim() }.getOrDefault("")
    if (appId.length < 10 || !appId.all { it.isDigit() }) missing.add("facebook_app_id")
    if (clientToken.length < 16) missing.add("facebook_client_token")
    if (scheme.isBlank() || scheme == "fb000000000000000" || (appId.isNotBlank() && scheme != "fb$appId")) {
        missing.add("fb_login_protocol_scheme")
    }
    return missing
}

fun isFacebookConfigured(context: Context): Boolean = facebookMissingConfigKeys(context).isEmpty()

@Suppress("DEPRECATION")
private fun ensureFacebookSdkReady(context: Context): Boolean {
    if (!isFacebookConfigured(context)) return false
    return try {
        if (!FacebookSdk.isInitialized()) {
            FacebookSdk.setApplicationId(context.getString(R.string.facebook_app_id).trim())
            FacebookSdk.setClientToken(context.getString(R.string.facebook_client_token).trim())
            FacebookSdk.sdkInitialize(context.applicationContext)
        }
        true
    } catch (e: Exception) {
        Log.e("Auth", "Facebook SDK init failed", e)
        false
    }
}

fun currentProviderIds(user: FirebaseUser?): List<String> =
    user?.providerData?.map { it.providerId }?.filter { it != "firebase" && it.isNotBlank() }?.distinct().orEmpty()

fun currentFacebookId(user: FirebaseUser?): String =
    user?.providerData?.firstOrNull { it.providerId == FacebookAuthProvider.PROVIDER_ID }?.uid.orEmpty()

fun currentAppleId(user: FirebaseUser?): String =
    user?.providerData?.firstOrNull { it.providerId == "apple.com" }?.uid.orEmpty()

/**
 * Recovers an in-flight Firebase OAuthProvider flow (e.g. Sign in with Apple) if Android
 * recreated the Activity during the browser Custom Tab roundtrip.
 */
fun checkPendingOAuthResult(
    scope: CoroutineScope,
    onAuthSuccess: (providerId: String) -> Unit,
    onAuthError: (String) -> Unit,
    onAuthCancelled: () -> Unit = {},
    onNoPending: () -> Unit = {}
) {
    val pending = runCatching { Firebase.auth.pendingAuthResult }.getOrNull()
    if (pending == null) {
        onNoPending()
        return
    }
    scope.launch {
        try {
            val result = pending.await()
            val pid = result.credential?.provider ?: result.additionalUserInfo?.providerId ?: "apple.com"
            onAuthSuccess(pid)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val mapped = AuthErrorMapper.map(
                provider = "apple",
                errorCode = (e as? FirebaseAuthException)?.errorCode,
                rawMessage = e.localizedMessage
            )
            if (mapped.cancelled) onAuthCancelled() else onAuthError(mapped.message)
        }
    }
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    onAuthCancelled: () -> Unit = {}
) {
    if (!isNetworkAvailable(context)) {
        onAuthError("لا يوجد اتصال بالإنترنت. تحقق من الشبكة وحاول مجدداً.")
        return
    }
    val activity = context.findActivity() ?: run {
        onAuthError("تعذر تشغيل تسجيل الدخول بدون نشاط Android.")
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("إعداد Google Sign-In مفقود (default_web_client_id).")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onAuthError("نوع بيانات اعتماد غير متوقع.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onAuthError(e.localizedMessage ?: "فشل تسجيل الدخول عبر Google.")
        }
    }
}

/**
 * Official Meta Facebook Login OAuth flow via `com.facebook.android:facebook-login`.
 * Supports either signing in (`linkToCurrentUser = false`) or linking to the existing
 * Google/Firebase account (`linkToCurrentUser = true`) while keeping the same Player ID.
 */
fun onFacebookSignInClicked(
    context: Context,
    scope: CoroutineScope,
    linkToCurrentUser: Boolean = false,
    onAuthSuccess: (accessToken: String) -> Unit,
    onAuthError: (String) -> Unit,
    onAuthCancelled: () -> Unit = {}
) {
    if (!isNetworkAvailable(context)) {
        onAuthError("لا يوجد اتصال بالإنترنت. تحقق من الشبكة وحاول مجدداً.")
        return
    }
    val activity = context.findActivity() ?: run {
        onAuthError("تعذر فتح نافذة Facebook Login بدون نشاط Android.")
        return
    }
    if (!ensureFacebookSdkReady(context)) {
        val missing = facebookMissingConfigKeys(context).joinToString(", ")
        onAuthError(
            "إعداد Meta Facebook Login غير مكتمل بعد (مفقود: $missing). أضف facebook_app_id و facebook_client_token الحقيقيين من Meta Developers Console ثم أعد البناء."
        )
        return
    }
    if (linkToCurrentUser) {
        val current = Firebase.auth.currentUser
        if (current == null) {
            onAuthError("سجّل الدخول بحساب سحابي أولاً قبل ربط حساب Facebook.")
            return
        }
        if (current.providerData.any { it.providerId == FacebookAuthProvider.PROVIDER_ID }) {
            onAuthError("حساب Facebook مرتبط بالفعل بحسابك الحالي.")
            return
        }
    }
    val loginManager = LoginManager.getInstance()
    loginManager.registerCallback(
        FacebookAuthBridge.callbackManager,
        object : FacebookCallback<LoginResult> {
            override fun onSuccess(result: LoginResult) {
                val accessToken = result.accessToken
                val fbToken = accessToken.token
                if (accessToken.isExpired || fbToken.isBlank()) {
                    FacebookAuthBridge.clear()
                    onAuthError("انتهت صلاحية جلسة Facebook. حاول تسجيل الدخول مجدداً.")
                    return
                }
                val expiresAtMs = accessToken.expires?.time ?: 0L
                scope.launch {
                    try {
                        val credential = FacebookAuthProvider.getCredential(fbToken)
                        if (linkToCurrentUser) {
                            val current = Firebase.auth.currentUser
                                ?: throw IllegalStateException("سجّل الدخول أولاً قبل ربط حساب Facebook.")
                            current.linkWithCredential(credential).await()
                        } else {
                            Firebase.auth.signInWithCredential(credential).await()
                        }
                        // Store only after Firebase verifies the credential (never logged)
                        FacebookAuthBridge.storeVerifiedToken(fbToken, expiresAtMs)
                        onAuthSuccess(fbToken)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        FacebookAuthBridge.clear()
                        val code = (e as? FirebaseAuthException)?.errorCode
                        Log.w("Auth", "Firebase Facebook auth failed: ${code ?: e.javaClass.simpleName}")
                        val mapped = AuthErrorMapper.map(
                            provider = "facebook",
                            errorCode = code,
                            rawMessage = e.localizedMessage,
                            linkToCurrentUser = linkToCurrentUser
                        )
                        if (mapped.cancelled) onAuthCancelled() else onAuthError(mapped.message)
                    }
                }
            }

            override fun onCancel() {
                onAuthCancelled()
            }

            override fun onError(error: FacebookException) {
                Log.w("Auth", "Facebook OAuth error: ${error.javaClass.simpleName}")
                val mapped = AuthErrorMapper.map(
                    provider = "facebook",
                    errorCode = null,
                    rawMessage = error.localizedMessage,
                    linkToCurrentUser = linkToCurrentUser
                )
                if (mapped.cancelled) onAuthCancelled() else onAuthError(mapped.message)
            }
        }
    )
    try {
        loginManager.logInWithReadPermissions(activity, listOf("public_profile", "email"))
    } catch (e: Exception) {
        Log.e("Auth", "Unable to start Facebook Login", e)
        val mapped = AuthErrorMapper.map(
            provider = "facebook",
            errorCode = null,
            rawMessage = e.localizedMessage,
            linkToCurrentUser = linkToCurrentUser
        )
        if (mapped.cancelled) onAuthCancelled() else onAuthError(mapped.message)
    }
}

private fun validateEmailAndPassword(email: String, password: String): String? {
    val cleanEmail = email.trim()
    if (cleanEmail.isBlank() || !cleanEmail.contains("@") || !cleanEmail.contains(".")) {
        return "أدخل بريداً إلكترونياً صالحاً."
    }
    if (password.length < 6) {
        return "يجب أن تتكون كلمة المرور من 6 أحرف على الأقل."
    }
    return null
}

/** Signs in with real Firebase Email & Password authentication. */
fun onEmailSignInClicked(
    context: Context,
    email: String,
    password: String,
    scope: CoroutineScope,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit
) {
    if (!isNetworkAvailable(context)) {
        onAuthError("لا يوجد اتصال بالإنترنت. تحقق من الشبكة وحاول مجدداً.")
        return
    }
    validateEmailAndPassword(email, password)?.let { onAuthError(it); return }
    val cleanEmail = email.trim()
    scope.launch {
        try {
            Firebase.auth.signInWithEmailAndPassword(cleanEmail, password).await()
            onAuthSuccess()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Auth", "Email sign-in failed: ${e.message}")
            onAuthError(friendlyFirebaseAuthError(e, "فشل تسجيل الدخول بالبريد الإلكتروني."))
        }
    }
}

/** Registers a new Firebase Email & Password account. */
fun onEmailRegisterClicked(
    context: Context,
    email: String,
    password: String,
    scope: CoroutineScope,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit
) {
    if (!isNetworkAvailable(context)) {
        onAuthError("لا يوجد اتصال بالإنترنت. تحقق من الشبكة وحاول مجدداً.")
        return
    }
    validateEmailAndPassword(email, password)?.let { onAuthError(it); return }
    val cleanEmail = email.trim()
    scope.launch {
        try {
            Firebase.auth.createUserWithEmailAndPassword(cleanEmail, password).await()
            onAuthSuccess()
        } catch (e: FirebaseAuthUserCollisionException) {
            onAuthError("هذا البريد الإلكتروني مسجّل بالفعل. استخدم تسجيل الدخول أو اربطه من الإعدادات.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Auth", "Email registration failed: ${e.message}")
            onAuthError(friendlyFirebaseAuthError(e, "تعذر إنشاء الحساب بالبريد الإلكتروني."))
        }
    }
}

/** Sends a real Firebase password-reset email. */
fun onEmailPasswordResetClicked(
    context: Context,
    email: String,
    scope: CoroutineScope,
    onSuccess: (String) -> Unit,
    onError: (String) -> Unit
) {
    if (!isNetworkAvailable(context)) {
        onError("لا يوجد اتصال بالإنترنت. تحقق من الشبكة وحاول مجدداً.")
        return
    }
    val cleanEmail = email.trim()
    if (cleanEmail.isBlank() || !cleanEmail.contains("@") || !cleanEmail.contains(".")) {
        onError("أدخل بريداً إلكترونياً صالحاً لإرسال رابط استعادة كلمة المرور.")
        return
    }
    scope.launch {
        try {
            Firebase.auth.sendPasswordResetEmail(cleanEmail).await()
            onSuccess("تم إرسال رابط إعادة تعيين كلمة المرور إلى $cleanEmail")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            onError(friendlyFirebaseAuthError(e, "تعذر إرسال رابط إعادة تعيين كلمة المرور."))
        }
    }
}

/** Links Email & Password credentials to the current signed-in Firebase account (keeps same Player ID). */
fun linkEmailToCurrentUser(
    context: Context,
    email: String,
    password: String,
    scope: CoroutineScope,
    onSuccess: () -> Unit,
    onError: (String) -> Unit
) {
    if (!isNetworkAvailable(context)) {
        onError("لا يوجد اتصال بالإنترنت. تحقق من الشبكة وحاول مجدداً.")
        return
    }
    validateEmailAndPassword(email, password)?.let { onError(it); return }
    val current = Firebase.auth.currentUser ?: run {
        onError("سجّل الدخول بحساب سحابي أولاً قبل ربط البريد الإلكتروني.")
        return
    }
    scope.launch {
        try {
            val cred = com.google.firebase.auth.EmailAuthProvider.getCredential(email.trim(), password)
            current.linkWithCredential(cred).await()
            onSuccess()
        } catch (e: FirebaseAuthUserCollisionException) {
            onError("هذا البريد الإلكتروني مرتبط بحساب آخر بالفعل.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            onError(friendlyFirebaseAuthError(e, "تعذر ربط البريد الإلكتروني بالحساب الحالي."))
        }
    }
}

/**
 * Initiates Sign in with Apple via Firebase OAuthProvider("apple.com").
 * Fails honestly with clear guidance if Apple provider/Service ID is not yet enabled in Firebase Console.
 */
fun onAppleSignInClicked(
    context: Context,
    scope: CoroutineScope,
    linkToCurrentUser: Boolean = false,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    onAuthCancelled: () -> Unit = {}
) {
    if (!isNetworkAvailable(context)) {
        onAuthError("لا يوجد اتصال بالإنترنت. تحقق من الشبكة وحاول مجدداً.")
        return
    }
    val activity = context.findActivity() ?: run {
        onAuthError("تعذر فتح تسجيل الدخول عبر Apple بدون نشاط Android.")
        return
    }
    val auth = Firebase.auth
    if (linkToCurrentUser) {
        val current = auth.currentUser
        if (current == null) {
            onAuthError("سجّل الدخول بحساب سحابي أولاً قبل ربط حساب Apple.")
            return
        }
        if (current.providerData.any { it.providerId == "apple.com" }) {
            onAuthError("حساب Apple مرتبط بالفعل بحسابك الحالي.")
            return
        }
    }
    val provider = OAuthProvider.newBuilder("apple.com").apply {
        scopes = listOf("email", "name")
    }.build()
    scope.launch {
        try {
            // Check pending OAuth result first in case Android recreated the Activity during Custom Tab return.
            val pending = runCatching { auth.pendingAuthResult }.getOrNull()
            if (pending != null) {
                pending.await()
            } else if (linkToCurrentUser) {
                val user = auth.currentUser
                    ?: throw IllegalStateException("سجّل الدخول أولاً قبل ربط حساب Apple.")
                user.startActivityForLinkWithProvider(activity, provider).await()
            } else {
                auth.startActivityForSignInWithProvider(activity, provider).await()
            }
            onAuthSuccess()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val code = (e as? FirebaseAuthException)?.errorCode
            Log.w("Auth", "Apple OAuth failed: ${code ?: e.javaClass.simpleName}")
            val mapped = AuthErrorMapper.map(
                provider = "apple",
                errorCode = code,
                rawMessage = e.localizedMessage,
                linkToCurrentUser = linkToCurrentUser
            )
            if (mapped.cancelled) onAuthCancelled() else onAuthError(mapped.message)
        }
    }
}

private fun friendlyFirebaseAuthError(e: Exception, fallback: String): String {
    val mapped = AuthErrorMapper.map(
        provider = "email",
        errorCode = (e as? FirebaseAuthException)?.errorCode,
        rawMessage = e.localizedMessage
    )
    return mapped.message.ifBlank { fallback }
}

fun signOutUser(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            }
            try {
                if (FacebookSdk.isInitialized()) {
                    LoginManager.getInstance().logOut()
                }
                FacebookAuthBridge.clear()
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear Facebook session: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}
