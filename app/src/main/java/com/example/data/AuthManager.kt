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
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.security.MessageDigest

object FacebookAuthBridge {
    val callbackManager: CallbackManager = CallbackManager.Factory.create()
    @Volatile var lastAccessToken: String = ""

    /** Returns an active non-expired Facebook OAuth user token, or empty string if missing/expired. */
    fun currentActiveToken(): String {
        val sdkToken = runCatching {
            if (FacebookSdk.isInitialized()) AccessToken.getCurrentAccessToken() else null
        }.getOrNull()
        if (sdkToken != null) {
            if (sdkToken.isExpired) {
                lastAccessToken = ""
                return ""
            }
            return sdkToken.token
        }
        return lastAccessToken
    }

    fun clear() {
        lastAccessToken = ""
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
        onAuthError(
            "إعداد Meta Facebook Login غير مكتمل بعد: أضف facebook_app_id و facebook_client_token الحقيقيين من Meta Developers Console ثم أعد البناء."
        )
        return
    }
    val loginManager = LoginManager.getInstance()
    loginManager.registerCallback(
        FacebookAuthBridge.callbackManager,
        object : FacebookCallback<LoginResult> {
            override fun onSuccess(result: LoginResult) {
                val fbToken = result.accessToken.token
                if (result.accessToken.isExpired || fbToken.isBlank()) {
                    FacebookAuthBridge.clear()
                    onAuthError("انتهت صلاحية جلسة Facebook. حاول تسجيل الدخول مجدداً.")
                    return
                }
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
                        FacebookAuthBridge.lastAccessToken = fbToken
                        onAuthSuccess(fbToken)
                    } catch (e: FirebaseAuthUserCollisionException) {
                        FacebookAuthBridge.clear()
                        Log.w("Auth", "Facebook account collision")
                        onAuthError(
                            if (linkToCurrentUser) {
                                "حساب Facebook هذا مرتبط بالفعل بلاعب آخر. لا يمكن إنشاء حسابات مكررة."
                            } else {
                                "هذا البريد مرتبط بحساب Google مسجّل مسبقاً. سجّل الدخول عبر Google أولاً ثم اربط حساب Facebook من الإعدادات."
                            }
                        )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.e("Auth", "Firebase Facebook auth failed", e)
                        onAuthError(e.localizedMessage ?: "فشل التحقق من حساب Facebook عبر Firebase.")
                    }
                }
            }

            override fun onCancel() {
                onAuthCancelled()
            }

            override fun onError(error: FacebookException) {
                Log.e("Auth", "Facebook OAuth error", error)
                onAuthError(error.localizedMessage ?: "فشل تسجيل الدخول باستخدام Facebook.")
            }
        }
    )
    try {
        loginManager.logInWithReadPermissions(activity, listOf("public_profile", "email"))
    } catch (e: Exception) {
        Log.e("Auth", "Unable to start Facebook Login", e)
        onAuthError(e.localizedMessage ?: "تعذر بدء تسجيل الدخول باستخدام Facebook.")
    }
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
