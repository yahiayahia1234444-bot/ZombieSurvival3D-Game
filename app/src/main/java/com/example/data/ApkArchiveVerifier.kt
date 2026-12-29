package com.example.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.annotation.Keep
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

@Keep
sealed class ApkArchiveVerificationResult {
    data class Valid(
        val packageName: String,
        val versionCode: Long,
        val versionName: String,
        val signerSha256s: Set<String>
    ) : ApkArchiveVerificationResult()

    data class Invalid(
        val reasonCode: String,
        val messageAr: String,
        val messageEn: String
    ) : ApkArchiveVerificationResult()
}

/**
 * Verifies a downloaded APK's package name, version code, structure, and signing certificate
 * compatibility against the currently installed application before launching Android's installer.
 */
interface ApkArchiveVerifier {
    fun verify(
        apkFile: File,
        expectedPackageName: String,
        currentVersionCode: Long,
        currentVersionName: String,
        remoteVersionName: String
    ): ApkArchiveVerificationResult
}

/**
 * Production Android verifier backed by [PackageManager.getPackageArchiveInfo].
 * Supports API 24–37+ including API 28+ signing certificate history rotation.
 */
class AndroidApkArchiveVerifier(
    private val context: Context
) : ApkArchiveVerifier {

    @Suppress("DEPRECATION")
    override fun verify(
        apkFile: File,
        expectedPackageName: String,
        currentVersionCode: Long,
        currentVersionName: String,
        remoteVersionName: String
    ): ApkArchiveVerificationResult {
        if (!apkFile.exists() || apkFile.length() <= 0L) {
            return ApkArchiveVerificationResult.Invalid(
                reasonCode = "APK_MISSING",
                messageAr = "ملف التحديث غير موجود أو فارغ.",
                messageEn = "Downloaded APK file is missing or empty."
            )
        }

        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }

        val archiveInfo: PackageInfo = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(
                    apkFile.absolutePath,
                    PackageManager.PackageInfoFlags.of(flags.toLong())
                )
            } else {
                pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
            }
        } catch (_: Exception) {
            null
        } ?: return ApkArchiveVerificationResult.Invalid(
            reasonCode = "CORRUPT_APK_ARCHIVE",
            messageAr = "تعذر قراءة حزمة التحديث APK — الملف تالف أو غير مكتمل.",
            messageEn = "Could not parse downloaded APK archive — file is corrupt or incomplete."
        )

        val targetPackage = expectedPackageName.ifBlank { context.packageName }
        if (archiveInfo.packageName != targetPackage) {
            return ApkArchiveVerificationResult.Invalid(
                reasonCode = "PACKAGE_NAME_MISMATCH",
                messageAr = "معرّف الحزمة غير مطابق (${archiveInfo.packageName}) — تم رفض الملف لحماية اللعبة.",
                messageEn = "Application ID mismatch (${archiveInfo.packageName}) — rejected for safety."
            )
        }

        val archiveVersionCode = extractVersionCode(archiveInfo)
        val archiveVersionName = archiveInfo.versionName.orEmpty().trim()
        val versionIsNewer = archiveVersionCode > currentVersionCode ||
            (archiveVersionCode == currentVersionCode && isSemverNewer(archiveVersionName, currentVersionName))

        if (!versionIsNewer) {
            return ApkArchiveVerificationResult.Invalid(
                reasonCode = "VERSION_NOT_NEWER",
                messageAr = "إصدار ملف APK (${archiveVersionName.ifBlank { archiveVersionCode.toString() }}) ليس أحدث من الإصدار المثبت ($currentVersionName).",
                messageEn = "APK version (${archiveVersionName.ifBlank { archiveVersionCode.toString() }}) is not newer than installed ($currentVersionName)."
            )
        }

        val archiveSigners = extractSignerSha256s(archiveInfo)
        if (archiveSigners.isEmpty()) {
            return ApkArchiveVerificationResult.Invalid(
                reasonCode = "MISSING_ARCHIVE_SIGNATURE",
                messageAr = "ملف APK غير موقّع أو تعذر قراءة شهادة التوقيع — تم رفض التثبيت.",
                messageEn = "Downloaded APK is unsigned or its certificate could not be read."
            )
        }

        val installedSigners = readInstalledSignerSha256s(pm, targetPackage, flags)
        if (installedSigners.isNotEmpty() && archiveSigners.intersect(installedSigners).isEmpty()) {
            return ApkArchiveVerificationResult.Invalid(
                reasonCode = "SIGNATURE_MISMATCH",
                messageAr = "شهادة توقيع التحديث لا تطابق النسخة المثبتة — لا يمكن التحديث فوق اللعبة دون حذف البيانات، لذلك تم إيقاف التثبيت.",
                messageEn = "APK signing certificate does not match the installed app — aborted to protect your data."
            )
        }

        return ApkArchiveVerificationResult.Valid(
            packageName = archiveInfo.packageName,
            versionCode = archiveVersionCode,
            versionName = archiveVersionName.ifBlank { remoteVersionName },
            signerSha256s = archiveSigners
        )
    }

    @Suppress("DEPRECATION")
    private fun extractVersionCode(info: PackageInfo): Long {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            info.versionCode.toLong()
        }
    }

    private fun isSemverNewer(candidate: String, baseline: String): Boolean {
        val c = ReleaseVersion.parse(candidate) ?: return false
        val b = ReleaseVersion.parse(baseline) ?: return false
        return c > b
    }

    @Suppress("DEPRECATION")
    private fun readInstalledSignerSha256s(
        pm: PackageManager,
        packageName: String,
        flags: Int
    ): Set<String> {
        return runCatching {
            val installedInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                pm.getPackageInfo(packageName, flags)
            }
            extractSignerSha256s(installedInfo)
        }.getOrDefault(emptySet())
    }

    @Suppress("DEPRECATION")
    private fun extractSignerSha256s(info: PackageInfo): Set<String> {
        val out = linkedSetOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = info.signingInfo
            if (signingInfo != null) {
                signingInfo.apkContentsSigners?.forEach { sig ->
                    out.add(sha256Hex(sig.toByteArray()))
                }
                if (signingInfo.hasMultipleSigners()) {
                    // Multi-signer apps already list all current signers in apkContentsSigners
                } else {
                    signingInfo.signingCertificateHistory?.forEach { sig ->
                        out.add(sha256Hex(sig.toByteArray()))
                    }
                }
            }
        } else {
            info.signatures?.forEach { sig ->
                out.add(sha256Hex(sig.toByteArray()))
            }
        }
        return out
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}

/**
 * Helper utilities for official Android APK installation permissions and post-update housekeeping.
 * Never touches player save data or SharedPreferences.
 */
object OtaInstallHelpers {
    private const val JUST_UPDATED_FILE = "just_updated_version.json"

    fun canInstallUnknownApps(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(false)
        } else {
            true
        }
    }

    fun createUnknownAppSourcesIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
    }

    fun openUnknownAppSourcesSettings(context: Context): Boolean {
        return runCatching {
            val intent = createUnknownAppSourcesIntent(context)
            context.startActivity(intent)
            true
        }.getOrElse {
            runCatching {
                val fallback = Intent(Settings.ACTION_SECURITY_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallback)
                true
            }.getOrDefault(false)
        }
    }

    fun clearDownloadedApkCache(context: Context) {
        runCatching {
            val dir = File(context.applicationContext.cacheDir, "updates")
            if (dir.exists()) {
                dir.listFiles()?.forEach { file ->
                    if (file.isFile && (file.name.endsWith(".apk", ignoreCase = true) || file.name.endsWith(".part", ignoreCase = true))) {
                        file.delete()
                    }
                }
            }
        }
    }

    fun saveJustUpdatedFlag(context: Context, versionName: String, versionCode: Int) {
        runCatching {
            val otaDir = File(context.applicationContext.filesDir, "ota").apply { mkdirs() }
            val obj = JSONObject().apply {
                put("versionName", versionName)
                put("versionCode", versionCode)
                put("updatedAt", System.currentTimeMillis())
            }
            val tmp = File(otaDir, "$JUST_UPDATED_FILE.tmp")
            val target = File(otaDir, JUST_UPDATED_FILE)
            tmp.writeText(obj.toString())
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
        }
    }

    fun consumeJustUpdatedFlag(context: Context): String? {
        return runCatching {
            val target = File(context.applicationContext.filesDir, "ota/$JUST_UPDATED_FILE")
            if (!target.exists()) return@runCatching null
            val text = target.readText()
            target.delete()
            val obj = JSONObject(text)
            obj.optString("versionName", "").trim().takeIf { it.isNotEmpty() }
        }.getOrNull()
    }
}
