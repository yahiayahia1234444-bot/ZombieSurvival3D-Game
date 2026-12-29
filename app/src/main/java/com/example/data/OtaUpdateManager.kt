package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * Automatic OTA & APK update engine connected to GitHub Releases:
 * 1) Strictly treats stable published releases (`/releases/latest`) as official updates by default
 *    (never auto-promotes drafts or pre-releases unless explicitly opted in).
 * 2) Prevents duplicate prompts for the same optional version via persisted state.
 * 3) Respects GitHub API rate limits and battery via automatic check cooldowns.
 * 4) Supports full incremental OTA content updates (`update.json` -> SHA-256 -> atomic swap -> rollback).
 * 5) Supports real cancellable APK downloads with trusted-host check, exact size check,
 *    mandatory trusted SHA-256 verification, ZIP/APK header check, and official Android
 *    Package Installer handoff (zero silent installs, zero dynamic .dex/.jar/.so execution).
 */
class OtaUpdateManager(
    private val baseDir: File,
    private val apkCacheDir: File = File(baseDir, "apk_updates"),
    private val manifestUrl: String? = null,
    private val githubLatestApiUrl: String = UpdateConfig.GITHUB_LATEST_RELEASE_API_URL,
    private val githubReleasesListApiUrl: String = UpdateConfig.GITHUB_RELEASES_LIST_API_URL,
    private val currentVersionCode: Int,
    private val currentVersionName: String,
    private val androidSdkInt: Int = Build.VERSION.SDK_INT,
    private val allowInsecureForTests: Boolean = false,
    private val requireTrustedSha256: Boolean = true,
    private val expectedPackageName: String = "",
    private val apkArchiveVerifier: ApkArchiveVerifier? = null,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
) {
    private val contentDir = File(baseDir, "content")
    private val stagingDir = File(baseDir, "staging")
    private val backupDir = File(baseDir, "backup")
    private val stateFile = File(baseDir, "installed_ota_state.json")
    private val lastCheckFile = File(baseDir, "last_release_check.json")
    private val prefsFile = File(baseDir, "ota_prompt_state.json")
    @Volatile
    private var lastCheckFailedOffline: Boolean = false

    constructor(context: Context, versionCode: Int, versionName: String) : this(
        baseDir = File(context.applicationContext.filesDir, "ota"),
        apkCacheDir = File(context.applicationContext.cacheDir, "updates"),
        currentVersionCode = versionCode,
        currentVersionName = versionName,
        expectedPackageName = context.applicationContext.packageName,
        apkArchiveVerifier = AndroidApkArchiveVerifier(context.applicationContext)
    )

    private fun isAllowedUrl(url: String): Boolean {
        val trimmed = url.trim().lowercase()
        if (trimmed.startsWith("https://")) return true
        return allowInsecureForTests && trimmed.startsWith("http://127.0.0.1")
    }

    private fun isTrustedApkUrl(url: String): Boolean {
        val trimmed = url.trim()
        if (allowInsecureForTests && trimmed.lowercase().startsWith("http://127.0.0.1")) return true
        if (!trimmed.lowercase().startsWith("https://")) return false
        val host = runCatching { java.net.URI(trimmed).host?.lowercase() }.getOrNull() ?: return false
        return UpdateConfig.TRUSTED_GITHUB_HOSTS.any { trusted ->
            host == trusted || host.endsWith(".$trusted")
        }
    }

    /** Rejects absolute paths, parent traversal (`..`), and executable extensions escaping [rootDir]. */
    internal fun safeResolve(rootDir: File, relativeName: String): File? {
        if (relativeName.isBlank() || relativeName.startsWith("/") || relativeName.startsWith("\\")) return null
        if (relativeName.contains("..")) return null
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

    fun loadLastCheckTimestamp(): Long {
        if (!lastCheckFile.exists()) return 0L
        return runCatching {
            JSONObject(lastCheckFile.readText()).optLong("checkedAt", 0L)
        }.getOrDefault(0L)
    }

    fun shouldRunAutoCheck(
        nowMs: Long = System.currentTimeMillis(),
        minIntervalMs: Long = UpdateConfig.AUTO_CHECK_INTERVAL_MS
    ): Boolean {
        if (lastCheckFailedOffline) return true
        val last = loadLastCheckTimestamp()
        if (last <= 0L) return true
        return (nowMs - last) >= minIntervalMs
    }

    fun wasLastCheckOffline(): Boolean = lastCheckFailedOffline

    fun getDismissedVersionTag(): String {
        if (!prefsFile.exists()) return ""
        return runCatching {
            JSONObject(prefsFile.readText()).optString("dismissedVersion", "").trim()
        }.getOrDefault("")
    }

    fun recordDismissedVersion(versionName: String) {
        val cleaned = versionName.trim()
        if (cleaned.isBlank()) return
        runCatching {
            baseDir.mkdirs()
            val obj = JSONObject().apply {
                put("dismissedVersion", cleaned)
                put("dismissedAt", System.currentTimeMillis())
            }
            val tmp = File(baseDir, "ota_prompt_state.json.tmp")
            tmp.writeText(obj.toString())
            tmp.renameTo(prefsFile)
        }
    }

    /** Prevents nagging the user repeatedly for the same optional version. */
    fun shouldPromptForUpdate(available: UpdateCheckResult.Available): Boolean {
        if (available.isMandatoryEffective) return true
        val dismissed = getDismissedVersionTag()
        if (dismissed.isBlank()) return true
        return !dismissed.equals(available.manifest.versionName.trim(), ignoreCase = true)
    }

    private fun saveLastCheckMeta(tagName: String, source: ReleaseSource) {
        runCatching {
            baseDir.mkdirs()
            val obj = JSONObject().apply {
                put("checkedAt", System.currentTimeMillis())
                put("latestTag", tagName)
                put("source", source.name)
            }
            val tmp = File(baseDir, "last_release_check.json.tmp")
            tmp.writeText(obj.toString())
            tmp.renameTo(lastCheckFile)
        }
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

    private fun isRemoteNewer(manifest: UpdateManifest): Boolean {
        if (manifest.versionCode > currentVersionCode) return true
        if (manifest.source == ReleaseSource.GITHUB_RELEASES && manifest.versionCode == currentVersionCode) {
            val remoteVer = ReleaseVersion.parse(manifest.versionName)
            val localVer = ReleaseVersion.parse(currentVersionName)
            if (remoteVer != null && localVer != null) {
                return remoteVer > localVer
            }
        }
        return false
    }

    fun evaluateManifest(manifest: UpdateManifest): UpdateCheckResult {
        val mandatoryByMin = currentVersionCode < manifest.minSupportedVersionCode
        val effectiveMandatory = manifest.mandatory || mandatoryByMin
        val releasePage = manifest.releasePageUrl.ifBlank { UpdateConfig.GITHUB_RELEASES_PAGE_URL }

        if (manifest.updateType == UpdateType.NONE || !isRemoteNewer(manifest)) {
            return UpdateCheckResult.UpToDate(
                currentVersionName = currentVersionName,
                latestReleaseTag = manifest.versionName,
                releasePageUrl = releasePage,
                source = manifest.source
            )
        }
        if (manifest.updateType == UpdateType.APK) {
            if (androidSdkInt < manifest.minAndroidSdk) {
                return UpdateCheckResult.ServerUnavailable(
                    httpCode = 409,
                    detail = "Incompatible Android SDK (requires API ${manifest.minAndroidSdk}+)"
                )
            }
            val urlAllowed = if (manifest.source == ReleaseSource.GITHUB_RELEASES) {
                isTrustedApkUrl(manifest.apkUrl)
            } else {
                isAllowedUrl(manifest.apkUrl)
            }
            if (!urlAllowed) {
                return UpdateCheckResult.NetworkError("Invalid or untrusted HTTPS APK update URL")
            }
            if (requireTrustedSha256 && manifest.apkSha256.length != 64) {
                return UpdateCheckResult.ServerUnavailable(
                    httpCode = 422,
                    detail = "Missing trusted SHA-256 digest in release metadata"
                )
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
            return UpdateCheckResult.UpToDate(
                currentVersionName = currentVersionName,
                latestReleaseTag = manifest.versionName,
                releasePageUrl = releasePage,
                source = manifest.source
            )
        }
        return UpdateCheckResult.Available(
            manifest = manifest,
            pendingFiles = pending,
            pendingBytes = pending.sumOf { it.sizeBytes },
            isMandatoryEffective = effectiveMandatory
        )
    }

    /**
     * Checks for updates automatically via direct manifest URL (when configured) or
     * GitHub Releases API. Strictly checks **stable** releases (`/releases/latest`)
     * unless [includePrereleases] is explicitly enabled.
     */
    suspend fun checkForUpdates(includePrereleases: Boolean = false): UpdateCheckResult = withContext(Dispatchers.IO) {
        val result = if (!manifestUrl.isNullOrBlank()) {
            checkDirectManifestUrl(manifestUrl, ReleaseSource.SERVER_MANIFEST)
        } else {
            checkGitHubReleases(includePrereleases)
        }
        lastCheckFailedOffline = result is UpdateCheckResult.NetworkError
        result
    }

    private fun checkDirectManifestUrl(
        url: String,
        source: ReleaseSource,
        releasePageUrlFallback: String = ""
    ): UpdateCheckResult {
        if (!isAllowedUrl(url)) {
            return UpdateCheckResult.NetworkError("Insecure manifest URL blocked")
        }
        return try {
            val req = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .header("User-Agent", "ZombieSurvival3D/$currentVersionName (Android)")
                .header("X-Client-Version-Code", currentVersionCode.toString())
                .build()
            httpClient.newCall(req).execute().use { res ->
                if (res.code == 404 || res.code == 503 || res.code == 502 || res.code == 500) {
                    return UpdateCheckResult.ServerUnavailable(
                        httpCode = res.code,
                        detail = if (res.code == 404) {
                            "Manifest endpoint not deployed yet (HTTP 404)"
                        } else {
                            "Update server temporarily unavailable (HTTP ${res.code})"
                        }
                    )
                }
                if (!res.isSuccessful) {
                    return UpdateCheckResult.ServerUnavailable(
                        httpCode = res.code,
                        detail = "HTTP ${res.code}"
                    )
                }
                val body = res.body?.string().orEmpty()
                val manifest = UpdateManifest.parse(body, defaultSource = source, releasePageUrlFallback = releasePageUrlFallback)
                    ?: return UpdateCheckResult.ServerUnavailable(
                        httpCode = res.code,
                        detail = "Malformed update manifest JSON"
                    )
                saveLastCheckMeta(manifest.versionName, source)
                evaluateManifest(manifest)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            UpdateCheckResult.NetworkError(e.localizedMessage ?: "Connection failed")
        }
    }

    private fun fetchGitHubReleaseFromApi(includePrereleases: Boolean): Pair<ParsedGitHubRelease?, UpdateCheckResult?> {
        if (!isAllowedUrl(githubLatestApiUrl) || !isAllowedUrl(githubReleasesListApiUrl)) {
            return null to UpdateCheckResult.NetworkError("Insecure GitHub API URL blocked")
        }
        return try {
            val latestReq = Request.Builder()
                .url(githubLatestApiUrl)
                .header("Accept", "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2022-11-28")
                .header("User-Agent", "ZombieSurvival3D/$currentVersionName (Android)")
                .build()
            httpClient.newCall(latestReq).execute().use { res ->
                when {
                    res.isSuccessful -> {
                        val raw = res.body?.string().orEmpty()
                        val parsed = runCatching {
                            UpdateManifest.parseGitHubReleaseObject(JSONObject(raw))
                        }.getOrNull()
                        if (parsed == null || parsed.isDraft || (!includePrereleases && parsed.isPrerelease)) {
                            saveLastCheckMeta(currentVersionName, ReleaseSource.GITHUB_RELEASES)
                            null to UpdateCheckResult.UpToDate(
                                currentVersionName = currentVersionName,
                                source = ReleaseSource.GITHUB_RELEASES
                            )
                        } else {
                            parsed to null
                        }
                    }
                    res.code == 404 && !includePrereleases -> {
                        // No stable release published yet (only pre-releases exist) -> silent UpToDate
                        saveLastCheckMeta(currentVersionName, ReleaseSource.GITHUB_RELEASES)
                        null to UpdateCheckResult.UpToDate(
                            currentVersionName = currentVersionName,
                            releasePageUrl = UpdateConfig.GITHUB_RELEASES_PAGE_URL,
                            source = ReleaseSource.GITHUB_RELEASES
                        )
                    }
                    res.code == 404 && includePrereleases -> {
                        val listReq = Request.Builder()
                            .url(githubReleasesListApiUrl)
                            .header("Accept", "application/vnd.github+json")
                            .header("X-GitHub-Api-Version", "2022-11-28")
                            .header("User-Agent", "ZombieSurvival3D/$currentVersionName (Android)")
                            .build()
                        httpClient.newCall(listReq).execute().use { listRes ->
                            when {
                                listRes.isSuccessful -> {
                                    val arrBody = listRes.body?.string().orEmpty()
                                    val selected = UpdateManifest.selectLatestGitHubReleaseFromArray(
                                        rawArrayJson = arrBody,
                                        includePrereleases = true
                                    )
                                    if (selected == null) {
                                        null to UpdateCheckResult.UpToDate(
                                            currentVersionName = currentVersionName,
                                            source = ReleaseSource.GITHUB_RELEASES
                                        )
                                    } else {
                                        selected to null
                                    }
                                }
                                listRes.code == 403 || listRes.code == 429 -> {
                                    null to UpdateCheckResult.ServerUnavailable(
                                        httpCode = listRes.code,
                                        detail = "GitHub API rate limit reached (HTTP ${listRes.code})"
                                    )
                                }
                                else -> {
                                    null to UpdateCheckResult.ServerUnavailable(
                                        httpCode = listRes.code,
                                        detail = "GitHub Releases unavailable (HTTP ${listRes.code})"
                                    )
                                }
                            }
                        }
                    }
                    res.code == 403 || res.code == 429 -> {
                        null to UpdateCheckResult.ServerUnavailable(
                            httpCode = res.code,
                            detail = "GitHub API rate limit reached (HTTP ${res.code})"
                        )
                    }
                    else -> {
                        null to UpdateCheckResult.ServerUnavailable(
                            httpCode = res.code,
                            detail = "GitHub Releases unavailable (HTTP ${res.code})"
                        )
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null to UpdateCheckResult.NetworkError(e.localizedMessage ?: "GitHub connection failed")
        }
    }

    private fun checkGitHubReleases(includePrereleases: Boolean): UpdateCheckResult {
        val (release, earlyResult) = fetchGitHubReleaseFromApi(includePrereleases)
        if (earlyResult != null || release == null) {
            return earlyResult ?: UpdateCheckResult.UpToDate(currentVersionName)
        }

        // If the GitHub release attaches `update.json`, prefer it for incremental OTA metadata
        if (release.manifestAssetUrl.isNotBlank() && isAllowedUrl(release.manifestAssetUrl)) {
            val otaResult = checkDirectManifestUrl(
                url = release.manifestAssetUrl,
                source = ReleaseSource.GITHUB_OTA_MANIFEST,
                releasePageUrlFallback = release.htmlUrl
            )
            if (otaResult is UpdateCheckResult.Available || otaResult is UpdateCheckResult.UpToDate) {
                return otaResult
            }
        }

        val manifest = UpdateManifest.fromGitHubRelease(release, currentVersionCode)
        saveLastCheckMeta(release.tagName, ReleaseSource.GITHUB_RELEASES)
        return evaluateManifest(manifest)
    }

    /**
     * Downloads an official APK update (`ZombieSurvival3D.apk`) from GitHub Releases into cache.
     * Supports:
     * - HTTP `Range` resume when retrying after a network interruption (`.part` preserved on disconnect)
     * - Instant cooperative cancellation (`.part` deleted on user cancel)
     * - Exact byte size validation, ZIP/APK header check, mandatory trusted SHA-256 verification
     * - Full Android archive verification: `applicationId`, newer `versionCode`, matching signing cert
     */
    suspend fun downloadApkForInstall(
        manifest: UpdateManifest,
        onProgress: (UpdateProgress) -> Unit = {}
    ): ApkDownloadResult = withContext(Dispatchers.IO) {
        val url = manifest.apkUrl.trim()
        if (!isTrustedApkUrl(url)) {
            return@withContext ApkDownloadResult.Failure(
                reasonCode = "UNTRUSTED_APK_URL",
                messageAr = "تم رفض رابط APK لأنه ليس من مصدر GitHub Releases الموثوق عبر HTTPS.",
                messageEn = "APK download blocked: URL is not a trusted HTTPS GitHub Releases link."
            )
        }
        if (requireTrustedSha256 && manifest.apkSha256.length != 64) {
            return@withContext ApkDownloadResult.Failure(
                reasonCode = "MISSING_SHA256",
                messageAr = "لا توجد بصمة SHA-256 موثوقة منشورة في بيانات الإصدار — تم إيقاف التنزيل لحمايتك.",
                messageEn = "Missing trusted SHA-256 digest in release metadata — download blocked safely."
            )
        }

        val rawName = manifest.apkAssetName.trim().ifBlank { UpdateConfig.TARGET_APK_ASSET_NAME }
        val safeFileName = rawName.substringAfterLast('/').substringAfterLast('\\')
            .takeIf { it.lowercase().endsWith(".apk") && !it.contains("..") }
            ?: UpdateConfig.TARGET_APK_ASSET_NAME

        apkCacheDir.mkdirs()
        val finalFile = File(apkCacheDir, safeFileName)
        val partFile = File(apkCacheDir, "$safeFileName.part")

        // Reuse already-verified cached APK only if size, SHA-256, header, AND archive/signer all pass
        if (finalFile.exists() && manifest.apkSha256.length == 64 &&
            (manifest.totalSizeBytes <= 0L || finalFile.length() == manifest.totalSizeBytes) &&
            computeSha256(finalFile).equals(manifest.apkSha256, ignoreCase = true) &&
            hasZipMagicBytes(finalFile)
        ) {
            val archiveCheck = apkArchiveVerifier?.verify(
                apkFile = finalFile,
                expectedPackageName = expectedPackageName,
                currentVersionCode = currentVersionCode.toLong(),
                currentVersionName = currentVersionName,
                remoteVersionName = manifest.versionName
            )
            if (archiveCheck is ApkArchiveVerificationResult.Invalid) {
                finalFile.delete()
                return@withContext ApkDownloadResult.Failure(
                    reasonCode = archiveCheck.reasonCode,
                    messageAr = archiveCheck.messageAr,
                    messageEn = archiveCheck.messageEn
                )
            }
            onProgress(
                UpdateProgress(
                    downloadedBytes = finalFile.length(),
                    totalBytes = finalFile.length(),
                    currentFileName = safeFileName,
                    phase = UpdateDialogPhase.READY_TO_INSTALL,
                    phaseAr = "التحديث جاهز للتثبيت!",
                    phaseEn = "Update ready to install!"
                )
            )
            return@withContext ApkDownloadResult.Success(finalFile, manifest.apkSha256, finalFile.length())
        }

        // Check existing partial download for safe HTTP Range resume
        if (partFile.exists() && manifest.totalSizeBytes > 0L && partFile.length() > manifest.totalSizeBytes) {
            partFile.delete()
        }
        var existingBytes = if (partFile.exists()) partFile.length().coerceAtLeast(0L) else 0L
        var retriedFreshAfter416 = false

        for (attempt in 0..1) {
            currentCoroutineContext().ensureActive()
            val reqBuilder = Request.Builder()
                .url(url)
                .header("Accept", "application/octet-stream")
                .header("User-Agent", "ZombieSurvival3D/$currentVersionName (Android)")
            if (existingBytes > 0L && (manifest.totalSizeBytes <= 0L || existingBytes < manifest.totalSizeBytes)) {
                reqBuilder.header("Range", "bytes=$existingBytes-")
            }
            val call = httpClient.newCall(reqBuilder.build())
            val sessionStartedMs = System.currentTimeMillis()
            var sessionBytes = 0L

            try {
                call.execute().use { res ->
                    if (res.code == 416 && !retriedFreshAfter416) {
                        retriedFreshAfter416 = true
                        partFile.delete()
                        existingBytes = 0L
                        return@use
                    }
                    if (!res.isSuccessful) {
                        // Keep .part only on transient 5xx errors; remove on hard 4xx errors
                        if (res.code in 400..499 && res.code != 408 && res.code != 429) {
                            partFile.delete()
                        }
                        return@withContext ApkDownloadResult.Failure(
                            reasonCode = "HTTP_${res.code}",
                            messageAr = "فشل تنزيل ملف التحديث APK (HTTP ${res.code}).",
                            messageEn = "Failed downloading APK update (HTTP ${res.code})."
                        )
                    }

                    val resumed = res.code == 206 && existingBytes > 0L
                    if (!resumed && existingBytes > 0L) {
                        // Server ignored Range and returned full content -> restart cleanly from 0
                        partFile.delete()
                        existingBytes = 0L
                    }

                    val contentLength = res.body?.contentLength()?.takeIf { it > 0L } ?: 0L
                    val totalExpected = when {
                        manifest.totalSizeBytes > 0L -> manifest.totalSizeBytes
                        resumed && contentLength > 0L -> existingBytes + contentLength
                        contentLength > 0L -> contentLength
                        else -> 0L
                    }
                    val stream = res.body?.byteStream() ?: throw IllegalStateException("Empty APK response body")

                    var downloaded = existingBytes
                    if (downloaded > 0L && resumed) {
                        onProgress(
                            UpdateProgress(
                                downloadedBytes = downloaded,
                                totalBytes = if (totalExpected > 0L) totalExpected else downloaded,
                                currentFileName = safeFileName,
                                phase = UpdateDialogPhase.DOWNLOADING,
                                phaseAr = "جارٍ استئناف التنزيل من ${formatBytes(downloaded)}...",
                                phaseEn = "Resuming download from ${formatBytes(downloaded)}..."
                            )
                        )
                    }

                    FileOutputStream(partFile, resumed).use { out ->
                        val buf = ByteArray(32 * 1024)
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = stream.read(buf)
                            if (read <= 0) break
                            out.write(buf, 0, read)
                            downloaded += read
                            sessionBytes += read
                            val elapsedSec = ((System.currentTimeMillis() - sessionStartedMs) / 1000.0).coerceAtLeast(0.05)
                            val speed = (sessionBytes / elapsedSec).toLong()
                            val remaining = (totalExpected - downloaded).coerceAtLeast(0L)
                            val eta = if (speed > 0 && totalExpected > 0L) remaining / speed else null
                            onProgress(
                                UpdateProgress(
                                    downloadedBytes = downloaded,
                                    totalBytes = if (totalExpected > 0L) totalExpected else downloaded,
                                    speedBytesPerSec = speed,
                                    etaSeconds = eta,
                                    currentFileName = safeFileName,
                                    phase = UpdateDialogPhase.DOWNLOADING,
                                    phaseAr = if (resumed) "جارٍ استئناف التنزيل..." else "جارٍ تنزيل التحديث...",
                                    phaseEn = if (resumed) "Resuming download..." else "Downloading update..."
                                )
                            )
                        }
                    }

                    if (manifest.totalSizeBytes > 0L && downloaded != manifest.totalSizeBytes) {
                        // Preserve .part if truncated mid-stream so user can resume seamlessly
                        val truncatedMidStream = downloaded < manifest.totalSizeBytes
                        if (!truncatedMidStream) {
                            partFile.delete()
                        }
                        return@withContext ApkDownloadResult.Failure(
                            reasonCode = "SIZE_MISMATCH",
                            messageAr = if (truncatedMidStream) {
                                "انقطع التنزيل عند ${formatBytes(downloaded)} من ${formatBytes(manifest.totalSizeBytes)} — اضغط إعادة المحاولة لاستئناف التنزيل."
                            } else {
                                "حجم ملف APK غير مطابق (${formatBytes(downloaded)} / ${formatBytes(manifest.totalSizeBytes)}) — تم إلغاء التحديث لحمايتك."
                            },
                            messageEn = if (truncatedMidStream) {
                                "Download stopped at ${formatBytes(downloaded)} / ${formatBytes(manifest.totalSizeBytes)} — tap Retry to resume."
                            } else {
                                "APK size mismatch (${formatBytes(downloaded)} / ${formatBytes(manifest.totalSizeBytes)}) — aborted safely."
                            }
                        )
                    }

                    onProgress(
                        UpdateProgress(
                            downloadedBytes = downloaded,
                            totalBytes = downloaded,
                            currentFileName = safeFileName,
                            phase = UpdateDialogPhase.VERIFYING,
                            phaseAr = "جارٍ التحقق من SHA-256 والحزمة والشهادة...",
                            phaseEn = "Verifying SHA-256, package ID & signature..."
                        )
                    )

                    if (!hasZipMagicBytes(partFile)) {
                        partFile.delete()
                        return@withContext ApkDownloadResult.Failure(
                            reasonCode = "INVALID_APK_HEADER",
                            messageAr = "الملف الذي تم تنزيله ليس حزمة Android APK صالحة.",
                            messageEn = "Downloaded file is not a valid Android APK archive."
                        )
                    }

                    val actualSha = computeSha256(partFile)
                    if (manifest.apkSha256.length == 64 && !actualSha.equals(manifest.apkSha256, ignoreCase = true)) {
                        partFile.delete()
                        return@withContext ApkDownloadResult.Failure(
                            reasonCode = "SHA256_MISMATCH",
                            messageAr = "بصمة SHA-256 لملف APK غير مطابقة — تم رفض الملف التالف أو المعدل.",
                            messageEn = "APK SHA-256 mismatch — corrupted or tampered file rejected."
                        )
                    }

                    val archiveCheck = apkArchiveVerifier?.verify(
                        apkFile = partFile,
                        expectedPackageName = expectedPackageName,
                        currentVersionCode = currentVersionCode.toLong(),
                        currentVersionName = currentVersionName,
                        remoteVersionName = manifest.versionName
                    )
                    if (archiveCheck is ApkArchiveVerificationResult.Invalid) {
                        partFile.delete()
                        return@withContext ApkDownloadResult.Failure(
                            reasonCode = archiveCheck.reasonCode,
                            messageAr = archiveCheck.messageAr,
                            messageEn = archiveCheck.messageEn
                        )
                    }

                    if (finalFile.exists()) finalFile.delete()
                    if (!partFile.renameTo(finalFile)) {
                        partFile.copyTo(finalFile, overwrite = true)
                        partFile.delete()
                    }
                    onProgress(
                        UpdateProgress(
                            downloadedBytes = downloaded,
                            totalBytes = downloaded,
                            currentFileName = safeFileName,
                            phase = UpdateDialogPhase.READY_TO_INSTALL,
                            phaseAr = "التحديث جاهز للتثبيت!",
                            phaseEn = "Update ready to install!"
                        )
                    )
                    return@withContext ApkDownloadResult.Success(finalFile, actualSha, downloaded)
                }
            } catch (ce: CancellationException) {
                call.cancel()
                partFile.delete()
                throw ce
            } catch (e: Exception) {
                // Keep .part on network drop so Retry resumes via HTTP Range!
                return@withContext ApkDownloadResult.Failure(
                    reasonCode = "DOWNLOAD_INTERRUPTED",
                    messageAr = "انقطع الاتصال أثناء التنزيل — تم حفظ الجزء المنزّل ويمكنك الاستئناف بالضغط على إعادة المحاولة.",
                    messageEn = "Download interrupted — partial progress kept. Tap Retry to resume."
                )
            }
        }
        ApkDownloadResult.Failure(
            reasonCode = "RANGE_RETRY_EXHAUSTED",
            messageAr = "تعذر استئناف تنزيل ملف APK — اضغط إعادة المحاولة لبدء التنزيل من جديد.",
            messageEn = "Could not resume APK download — tap Retry to start fresh."
        )
    }

    /**
     * Downloads only pending OTA files into staging, verifies exact size + SHA-256,
     * supports cooperative cancellation, backs up overwritten files, applies atomically,
     * and rolls back automatically on any I/O failure.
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

        try {
            for (entry in pending) {
                currentCoroutineContext().ensureActive()
                val stagedFile = safeResolve(stagingDir, entry.name)!!
                stagedFile.parentFile?.mkdirs()

                val req = Request.Builder()
                    .url(entry.url)
                    .header("User-Agent", "ZombieSurvival3D/$currentVersionName (Android)")
                    .build()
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
                            currentCoroutineContext().ensureActive()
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
                                    phase = UpdateDialogPhase.DOWNLOADING,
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

                onProgress(
                    UpdateProgress(
                        downloadedBytes = totalDownloaded,
                        totalBytes = totalBytes,
                        currentFileName = entry.name,
                        phase = UpdateDialogPhase.VERIFYING,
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
        } catch (ce: CancellationException) {
            stagingDir.deleteRecursively()
            throw ce
        } catch (e: Exception) {
            stagingDir.deleteRecursively()
            return@withContext OtaApplyResult.Failure(
                reasonCode = "DOWNLOAD_INTERRUPTED",
                messageAr = "انقطع تنزيل التحديث: ${e.localizedMessage ?: "خطأ شبكة"}",
                messageEn = "Download interrupted: ${e.localizedMessage ?: "Network error"}",
                rolledBack = false
            )
        }

        // Atomic apply with backup + full rollback on any I/O failure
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
                        phase = UpdateDialogPhase.VERIFYING,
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

        internal fun hasZipMagicBytes(file: File): Boolean {
            if (!file.exists() || file.length() < 4L) return false
            val header = ByteArray(4)
            return runCatching {
                FileInputStream(file).use { it.read(header) == 4 } &&
                    header[0] == 0x50.toByte() &&
                    header[1] == 0x4B.toByte() &&
                    header[2] == 0x03.toByte() &&
                    header[3] == 0x04.toByte()
            }.getOrDefault(false)
        }

        fun formatBytes(bytes: Long): String = when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> "%.1f KB".format(bytes / 1024.0)
            else -> "%.2f MB".format(bytes / (1024.0 * 1024.0))
        }

        fun formatEta(seconds: Long?, isAr: Boolean): String {
            if (seconds == null || seconds < 0L) return ""
            return when {
                seconds < 60L -> if (isAr) "متبقي ${seconds} ث" else "${seconds}s left"
                seconds < 3600L -> {
                    val m = seconds / 60L
                    val s = seconds % 60L
                    if (isAr) "متبقي %d:%02d د".format(m, s) else "%d:%02d left".format(m, s)
                }
                else -> {
                    val h = seconds / 3600L
                    val m = (seconds % 3600L) / 60L
                    if (isAr) "متبقي ${h}س ${m}د" else "${h}h ${m}m left"
                }
            }
        }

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

        /**
         * Hands a verified downloaded APK to the official Android Package Installer with explicit
         * user approval (never attempts silent install).
         */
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
