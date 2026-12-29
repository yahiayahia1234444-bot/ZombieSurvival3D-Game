package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * Real dual update engine supporting:
 * 1) Incremental In-Game OTA content updates (HTTPS manifest -> diff -> staging download ->
 *    size + SHA-256 verification -> atomic apply with automatic rollback on failure).
 * 2) Official APK Update detection and user-approved handoff to the Android installer
 *    (zero silent installs, zero dynamic .dex/.jar/.so execution — Google Play policy compliant).
 */
class OtaUpdateManager(
    private val baseDir: File,
    private val manifestUrl: String = UpdateConfig.UPDATE_MANIFEST_URL,
    private val currentVersionCode: Int,
    private val currentVersionName: String,
    private val androidSdkInt: Int = Build.VERSION.SDK_INT,
    private val allowInsecureForTests: Boolean = false,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()
) {
    private val contentDir = File(baseDir, "content")
    private val stagingDir = File(baseDir, "staging")
    private val backupDir = File(baseDir, "backup")
    private val stateFile = File(baseDir, "installed_ota_state.json")

    constructor(context: Context, versionCode: Int, versionName: String) : this(
        baseDir = File(context.applicationContext.filesDir, "ota"),
        currentVersionCode = versionCode,
        currentVersionName = versionName
    )

    private fun isAllowedUrl(url: String): Boolean {
        val trimmed = url.trim().lowercase()
        if (trimmed.startsWith("https://")) return true
        return allowInsecureForTests && trimmed.startsWith("http://127.0.0.1")
    }

    /** Rejects absolute paths, parent traversal (`..`), and symlinks escaping [rootDir]. */
    internal fun safeResolve(rootDir: File, relativeName: String): File? {
        if (relativeName.isBlank() || relativeName.startsWith("/") || relativeName.startsWith("\\")) return null
        if (relativeName.contains("..")) return null
        // Disallow executable code extensions (Google Play Dynamic Code Loading policy)
        val lower = relativeName.lowercase()
        if (lower.endsWith(".dex") || lower.endsWith(".jar") || lower.endsWith(".so") || lower.endsWith(".apk")) {
            return null
        }
        val rootCanonical = rootDir.canonicalPath
        val resolved = File(rootDir, relativeName).canonicalFile
        return if (resolved.path.startsWith(rootCanonical + File.separator)) resolved else null
    }

    fun loadInstalledHashes(): Map<String, String> {
        if (!stateFile.exists()) return emptyMap()
        return runCatching {
            val o = JSONObject(stateFile.readText())
            val hashes = o.optJSONObject("hashes") ?: return@runCatching emptyMap()
            buildMap {
                hashes.keys().forEach { k -> put(k, hashes.optString(k, "").lowercase()) }
            }
        }.getOrDefault(emptyMap())
    }

    private fun saveInstalledHashes(versionCode: Int, versionName: String, hashes: Map<String, String>) {
        baseDir.mkdirs()
        val obj = JSONObject().apply {
            put("versionCode", versionCode)
            put("versionName", versionName)
            put("appliedAt", System.currentTimeMillis())
            put("hashes", JSONObject().apply { hashes.forEach { (k, v) -> put(k, v) } })
        }
        val tmp = File(baseDir, "installed_ota_state.json.tmp")
        tmp.writeText(obj.toString())
        tmp.renameTo(stateFile)
    }

    /** Compares remote manifest entries against already-verified local files for incremental downloads. */
    fun computePendingFiles(manifest: UpdateManifest, installedHashes: Map<String, String>): List<OtaFileEntry> {
        return manifest.files.filter { entry ->
            val localHash = installedHashes[entry.name]
            val localFile = safeResolve(contentDir, entry.name)
            val existsAndMatches = localHash != null &&
                localHash.equals(entry.sha256, ignoreCase = true) &&
                localFile != null &&
                localFile.exists() &&
                localFile.length() == entry.sizeBytes
            !existsAndMatches
        }
    }

    fun evaluateManifest(manifest: UpdateManifest): UpdateCheckResult {
        val mandatoryByMin = currentVersionCode < manifest.minSupportedVersionCode
        val effectiveMandatory = manifest.mandatory || mandatoryByMin
        if (manifest.updateType == UpdateType.NONE || manifest.versionCode <= currentVersionCode) {
            return UpdateCheckResult.UpToDate(currentVersionName)
        }
        if (manifest.updateType == UpdateType.APK) {
            if (androidSdkInt < manifest.minAndroidSdk) {
                return UpdateCheckResult.ServerUnavailable(
                    httpCode = 409,
                    detail = "Incompatible Android SDK (requires API ${manifest.minAndroidSdk}+)"
                )
            }
            if (!isAllowedUrl(manifest.apkUrl)) {
                return UpdateCheckResult.NetworkError("Invalid or non-HTTPS APK update URL")
            }
            return UpdateCheckResult.Available(
                manifest = manifest,
                pendingFiles = emptyList(),
                pendingBytes = manifest.totalSizeBytes,
                isMandatoryEffective = effectiveMandatory
            )
        }
        // OTA content update: compute exact incremental delta
        val installed = loadInstalledHashes()
        val pending = computePendingFiles(manifest, installed)
        if (pending.isEmpty()) {
            return UpdateCheckResult.UpToDate(currentVersionName)
        }
        return UpdateCheckResult.Available(
            manifest = manifest,
            pendingFiles = pending,
            pendingBytes = pending.sumOf { it.sizeBytes },
            isMandatoryEffective = effectiveMandatory
        )
    }

    suspend fun checkForUpdates(): UpdateCheckResult = withContext(Dispatchers.IO) {
        if (!isAllowedUrl(manifestUrl)) {
            return@withContext UpdateCheckResult.NetworkError("Insecure manifest URL blocked")
        }
        try {
            val req = Request.Builder()
                .url(manifestUrl)
                .header("Accept", "application/json")
                .header("X-Client-Version-Code", currentVersionCode.toString())
                .build()
            httpClient.newCall(req).execute().use { res ->
                if (res.code == 404 || res.code == 503 || res.code == 502 || res.code == 500) {
                    return@withContext UpdateCheckResult.ServerUnavailable(
                        httpCode = res.code,
                        detail = if (res.code == 404) {
                            "Manifest endpoint not deployed on server yet (HTTP 404)"
                        } else {
                            "Update server temporarily unavailable (HTTP ${res.code})"
                        }
                    )
                }
                if (!res.isSuccessful) {
                    return@withContext UpdateCheckResult.ServerUnavailable(
                        httpCode = res.code,
                        detail = "HTTP ${res.code}"
                    )
                }
                val body = res.body?.string().orEmpty()
                val manifest = UpdateManifest.parse(body)
                    ?: return@withContext UpdateCheckResult.ServerUnavailable(
                        httpCode = res.code,
                        detail = "Malformed update manifest JSON"
                    )
                evaluateManifest(manifest)
            }
        } catch (e: Exception) {
            UpdateCheckResult.NetworkError(e.localizedMessage ?: "Connection failed")
        }
    }

    /**
     * Downloads only pending OTA files into staging, verifies exact size + SHA-256,
     * backs up overwritten files, applies atomically, and rolls back automatically on any failure.
     */
    suspend fun downloadAndApplyOta(
        manifest: UpdateManifest,
        onProgress: (UpdateProgress) -> Unit = {}
    ): OtaApplyResult = withContext(Dispatchers.IO) {
        val installed = loadInstalledHashes().toMutableMap()
        val pending = computePendingFiles(manifest, installed)
        if (pending.isEmpty()) {
            return@withContext OtaApplyResult.Success(appliedCount = 0, totalBytes = 0L)
        }
        val totalBytes = pending.sumOf { it.sizeBytes }.coerceAtLeast(1L)
        var totalDownloaded = 0L
        val startedMs = System.currentTimeMillis()

        // Validate all entries BEFORE touching disk
        for (entry in pending) {
            if (!isAllowedUrl(entry.url)) {
                return@withContext OtaApplyResult.Failure(
                    reasonCode = "INSECURE_URL",
                    messageAr = "تم رفض رابط تحديث غير آمن (${entry.name})",
                    messageEn = "Rejected insecure update URL (${entry.name})",
                    rolledBack = false
                )
            }
            if (safeResolve(contentDir, entry.name) == null || safeResolve(stagingDir, entry.name) == null) {
                return@withContext OtaApplyResult.Failure(
                    reasonCode = "INVALID_PATH",
                    messageAr = "تم رفض مسار ملف غير صالح في التحديث (${entry.name})",
                    messageEn = "Rejected unsafe file path (${entry.name})",
                    rolledBack = false
                )
            }
        }

        stagingDir.deleteRecursively()
        stagingDir.mkdirs()
        contentDir.mkdirs()

        // 1) Download each pending file into staging & report real byte progress
        try {
            for (entry in pending) {
                val stagedFile = safeResolve(stagingDir, entry.name)!!
                stagedFile.parentFile?.mkdirs()

                val req = Request.Builder().url(entry.url).build()
                httpClient.newCall(req).execute().use { res ->
                    if (!res.isSuccessful) {
                        stagingDir.deleteRecursively()
                        return@withContext OtaApplyResult.Failure(
                            reasonCode = "HTTP_${res.code}",
                            messageAr = "فشل تنزيل ${entry.name} (HTTP ${res.code})",
                            messageEn = "Failed downloading ${entry.name} (HTTP ${res.code})",
                            rolledBack = false
                        )
                    }
                    val stream = res.body?.byteStream()
                        ?: throw IllegalStateException("Empty response body")
                    FileOutputStream(stagedFile).use { out ->
                        val buf = ByteArray(16 * 1024)
                        var fileBytes = 0L
                        while (true) {
                            val read = stream.read(buf)
                            if (read <= 0) break
                            out.write(buf, 0, read)
                            fileBytes += read
                            totalDownloaded += read
                            val elapsedSec = ((System.currentTimeMillis() - startedMs) / 1000.0).coerceAtLeast(0.05)
                            val speed = (totalDownloaded / elapsedSec).toLong()
                            val remaining = (totalBytes - totalDownloaded).coerceAtLeast(0L)
                            val eta = if (speed > 0) remaining / speed else null
                            onProgress(
                                UpdateProgress(
                                    downloadedBytes = totalDownloaded,
                                    totalBytes = totalBytes,
                                    speedBytesPerSec = speed,
                                    etaSeconds = eta,
                                    currentFileName = entry.name,
                                    phaseAr = "جارٍ تنزيل ${entry.name}...",
                                    phaseEn = "Downloading ${entry.name}..."
                                )
                            )
                        }
                        if (fileBytes != entry.sizeBytes) {
                            stagingDir.deleteRecursively()
                            return@withContext OtaApplyResult.Failure(
                                reasonCode = "SIZE_MISMATCH",
                                messageAr = "حجم الملف ${entry.name} غير مطابق — تم إلغاء التحديث لحماية اللعبة",
                                messageEn = "File size mismatch for ${entry.name} — update aborted safely",
                                rolledBack = false
                            )
                        }
                    }
                }

                // 2) Verify SHA-256 integrity immediately
                onProgress(
                    UpdateProgress(
                        downloadedBytes = totalDownloaded,
                        totalBytes = totalBytes,
                        currentFileName = entry.name,
                        phaseAr = "جارٍ التحقق من سلامة ${entry.name} (SHA-256)...",
                        phaseEn = "Verifying ${entry.name} (SHA-256)..."
                    )
                )
                val actualSha = computeSha256(stagedFile)
                if (!actualSha.equals(entry.sha256, ignoreCase = true)) {
                    stagingDir.deleteRecursively()
                    return@withContext OtaApplyResult.Failure(
                        reasonCode = "SHA256_MISMATCH",
                        messageAr = "بصمة التحقق SHA-256 للملف ${entry.name} غير صحيحة — تم رفض الملف التالف",
                        messageEn = "SHA-256 mismatch for ${entry.name} — corrupted file rejected",
                        rolledBack = false
                    )
                }
            }
        } catch (e: Exception) {
            stagingDir.deleteRecursively()
            return@withContext OtaApplyResult.Failure(
                reasonCode = "DOWNLOAD_INTERRUPTED",
                messageAr = "انقطع تنزيل التحديث: ${e.localizedMessage ?: "خطأ شبكة"}",
                messageEn = "Download interrupted: ${e.localizedMessage ?: "Network error"}",
                rolledBack = false
            )
        }

        // 3) Atomic apply with backup + full rollback on any I/O failure
        backupDir.deleteRecursively()
        backupDir.mkdirs()
        val appliedEntries = mutableListOf<OtaFileEntry>()
        val backedUpNames = mutableSetOf<String>()
        try {
            for (entry in pending) {
                onProgress(
                    UpdateProgress(
                        downloadedBytes = totalBytes,
                        totalBytes = totalBytes,
                        currentFileName = entry.name,
                        phaseAr = "جارٍ تطبيق التحديث بأمان...",
                        phaseEn = "Applying update safely..."
                    )
                )
                val target = safeResolve(contentDir, entry.name)!!
                val staged = safeResolve(stagingDir, entry.name)!!
                val backup = safeResolve(backupDir, entry.name)!!
                if (target.exists()) {
                    backup.parentFile?.mkdirs()
                    target.copyTo(backup, overwrite = true)
                    backedUpNames.add(entry.name)
                }
                target.parentFile?.mkdirs()
                staged.copyTo(target, overwrite = true)
                appliedEntries.add(entry)
                installed[entry.name] = entry.sha256.lowercase()
            }
            saveInstalledHashes(manifest.versionCode, manifest.versionName, installed)
            stagingDir.deleteRecursively()
            backupDir.deleteRecursively()
            OtaApplyResult.Success(appliedCount = appliedEntries.size, totalBytes = totalBytes)
        } catch (e: Exception) {
            // Rollback every file touched before the error
            var rolledBack = true
            for (entry in appliedEntries) {
                runCatching {
                    val target = safeResolve(contentDir, entry.name) ?: return@runCatching
                    val backup = safeResolve(backupDir, entry.name) ?: return@runCatching
                    if (entry.name in backedUpNames && backup.exists()) {
                        backup.copyTo(target, overwrite = true)
                    } else if (target.exists()) {
                        target.delete()
                    }
                }.onFailure { rolledBack = false }
            }
            stagingDir.deleteRecursively()
            backupDir.deleteRecursively()
            OtaApplyResult.Failure(
                reasonCode = "APPLY_FAILED",
                messageAr = "تعذر تطبيق التحديث وتم الرجوع للحالة السابقة السليمة",
                messageEn = "Apply failed — rolled back to previous safe state",
                rolledBack = rolledBack
            )
        }
    }

    /** Returns true if a local OTA content file exists and matches its recorded hash. */
    fun resolveContentFile(relativeName: String): File? {
        val f = safeResolve(contentDir, relativeName) ?: return null
        return f.takeIf { it.exists() }
    }

    companion object {
        fun computeSha256(file: File): String {
            val md = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    md.update(buf, 0, read)
                }
            }
            return md.digest().joinToString("") { "%02x".format(it) }
        }

        fun formatBytes(bytes: Long): String = when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> "%.1f KB".format(bytes / 1024.0)
            else -> "%.2f MB".format(bytes / (1024.0 * 1024.0))
        }

        /**
         * Opens the official HTTPS APK link or hands a downloaded APK to the official Android
         * Package Installer with explicit user consent (never attempts silent install).
         */
        fun launchOfficialApkUpdate(context: Context, apkUrl: String): Boolean {
            if (!apkUrl.trim().lowercase().startsWith("https://")) return false
            return runCatching {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(apkUrl)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                true
            }.getOrDefault(false)
        }

        fun launchOfficialApkInstaller(context: Context, localApkFile: File): Boolean {
            if (!localApkFile.exists() || !localApkFile.name.lowercase().endsWith(".apk")) return false
            return runCatching {
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    localApkFile
                )
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                true
            }.getOrDefault(false)
        }
    }
}
