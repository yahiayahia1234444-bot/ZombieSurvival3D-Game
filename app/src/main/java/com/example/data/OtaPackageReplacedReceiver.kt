package com.example.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.BuildConfig
import java.io.File

/**
 * Receives [Intent.ACTION_MY_PACKAGE_REPLACED] after Android installs an update over the existing
 * app version. Cleans up cached installer APKs, records a one-time post-update notice (without
 * touching any player save data), and attempts to reopen the updated game where Android allows it.
 */
class OtaPackageReplacedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_MY_PACKAGE_REPLACED) return

        val appCtx = context.applicationContext
        // 1) Remove downloaded installer APK cache to free device storage
        OtaInstallHelpers.clearDownloadedApkCache(appCtx)

        // 2) Clear dismissed-version prompt state for superseded releases
        runCatching {
            File(appCtx.filesDir, "ota/ota_prompt_state.json").delete()
        }

        // 3) Save one-time update completion notice (separate from player saves)
        OtaInstallHelpers.saveJustUpdatedFlag(
            context = appCtx,
            versionName = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE
        )

        // 4) Attempt best-effort relaunch (Android 10+/14+ may restrict background starts depending on OS)
        runCatching {
            val launchIntent = appCtx.packageManager.getLaunchIntentForPackage(appCtx.packageName)
            if (launchIntent != null) {
                launchIntent.addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                )
                appCtx.startActivity(launchIntent)
            }
        }
    }
}
