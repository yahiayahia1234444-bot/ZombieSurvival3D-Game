package com.example.data

import androidx.annotation.Keep
import org.json.JSONArray
import org.json.JSONObject

@Keep
enum class UpdateType {
    NONE,
    OTA,
    APK
}

@Keep
enum class ReleaseSource {
    GITHUB_RELEASES,
    GITHUB_OTA_MANIFEST,
    SERVER_MANIFEST
}

@Keep
enum class UpdateDialogPhase {
    IDLE,
    DOWNLOADING,
    VERIFYING,
    READY_TO_INSTALL,
    NEEDS_INSTALL_PERMISSION,
    INSTALLING,
    APPLIED,
    ERROR
}

/**
 * Semantic version helper for comparing GitHub Release tags (e.g. "3.0.0", "v3.1.2", "3.1.0-beta").
 */
@Keep
data class ReleaseVersion(
    val major: Int,
    val minor: Int,
    val patch: Int
) : Comparable<ReleaseVersion> {
    override fun compareTo(other: ReleaseVersion): Int {
        if (major != other.major) return major.compareTo(other.major)
        if (minor != other.minor) return minor.compareTo(other.minor)
        return patch.compareTo(other.patch)
    }

    override fun toString(): String = "$major.$minor.$patch"

    companion object {
        private val SEMVER_REGEX = Regex("""^v?(\d+)(?:\.(\d+))?(?:\.(\d+))?""")

        fun parse(raw: String): ReleaseVersion? {
            val cleaned = raw.trim()
            val match = SEMVER_REGEX.find(cleaned) ?: return null
            val major = match.groupValues.getOrNull(1)?.toIntOrNull() ?: return null
            val minor = match.groupValues.getOrNull(2)?.toIntOrNull() ?: 0
            val patch = match.groupValues.getOrNull(3)?.toIntOrNull() ?: 0
            return ReleaseVersion(major, minor, patch)
        }
    }
}

@Keep
data class OtaFileEntry(
    val name: String,
    val url: String,
    val sizeBytes: Long,
    val sha256: String
)

@Keep
data class ParsedGitHubRelease(
    val tagName: String,
    val releaseName: String,
    val htmlUrl: String,
    val publishedAt: String,
    val body: String,
    val isDraft: Boolean,
    val isPrerelease: Boolean,
    val apkAssetName: String,
    val apkDownloadUrl: String,
    val apkSizeBytes: Long,
    val apkSha256: String,
    val manifestAssetUrl: String
)

@Keep
data class UpdateManifest(
    val versionCode: Int,
    val versionName: String,
    val minSupportedVersionCode: Int,
    val updateType: UpdateType,
    val mandatory: Boolean,
    val releaseDate: String,
    val description: String,
    val changelog: List<String>,
    val totalSizeBytes: Long,
    val apkUrl: String = "",
    val apkSha256: String = "",
    val apkAssetName: String = UpdateConfig.TARGET_APK_ASSET_NAME,
    val releasePageUrl: String = "",
    val manifestAssetUrl: String = "",
    val isPrerelease: Boolean = false,
    val source: ReleaseSource = ReleaseSource.SERVER_MANIFEST,
    val minAndroidSdk: Int = 24,
    val compatibilityNotes: String = "",
    val files: List<OtaFileEntry> = emptyList()
) {
    companion object {
        fun parse(
            rawJson: String,
            defaultSource: ReleaseSource = ReleaseSource.SERVER_MANIFEST,
            releasePageUrlFallback: String = ""
        ): UpdateManifest? = runCatching {
            val o = JSONObject(rawJson)
            val versionCode = o.optInt("versionCode", 0)
            val versionName = o.optString("versionName", "").trim()
            if (versionCode <= 0 || versionName.isBlank()) return@runCatching null

            val typeRaw = o.optString("updateType", "NONE").uppercase()
            val updateType = runCatching { UpdateType.valueOf(typeRaw) }.getOrDefault(UpdateType.NONE)

            val changelogArr = o.optJSONArray("changelog") ?: JSONArray()
            val changelog = (0 until changelogArr.length()).mapNotNull {
                changelogArr.optString(it).trim().takeIf(String::isNotEmpty)
            }

            val filesArr = o.optJSONArray("files") ?: JSONArray()
            val files = (0 until filesArr.length()).mapNotNull { i ->
                val f = filesArr.optJSONObject(i) ?: return@mapNotNull null
                val name = f.optString("name", "").trim()
                val url = f.optString("url", "").trim()
                val size = f.optLong("sizeBytes", -1L)
                val sha = f.optString("sha256", "").trim().lowercase()
                if (name.isBlank() || url.isBlank() || size < 0L || sha.length != 64) {
                    return@mapNotNull null
                }
                OtaFileEntry(name = name, url = url, sizeBytes = size, sha256 = sha)
            }

            val declaredSize = o.optLong("totalSizeBytes", 0L).coerceAtLeast(0L)
            val computedSize = if (declaredSize > 0L) declaredSize else files.sumOf { it.sizeBytes }

            UpdateManifest(
                versionCode = versionCode,
                versionName = versionName,
                minSupportedVersionCode = o.optInt("minSupportedVersionCode", 1).coerceAtLeast(1),
                updateType = updateType,
                mandatory = o.optBoolean("mandatory", false),
                releaseDate = o.optString("releaseDate", "").trim(),
                description = o.optString("description", "").trim(),
                changelog = changelog,
                totalSizeBytes = computedSize,
                apkUrl = o.optString("apkUrl", "").trim(),
                apkSha256 = o.optString("apkSha256", "").trim().lowercase(),
                apkAssetName = o.optString("apkAssetName", UpdateConfig.TARGET_APK_ASSET_NAME)
                    .trim()
                    .ifBlank { UpdateConfig.TARGET_APK_ASSET_NAME },
                releasePageUrl = o.optString("releasePageUrl", "").trim().ifBlank { releasePageUrlFallback },
                source = defaultSource,
                minAndroidSdk = o.optInt("minAndroidSdk", 24).coerceAtLeast(21),
                compatibilityNotes = o.optString("compatibilityNotes", "").trim(),
                files = files
            )
        }.getOrNull()

        /** Parses a single GitHub Release JSON object into [ParsedGitHubRelease]. */
        fun parseGitHubReleaseObject(
            o: JSONObject,
            targetApkAssetName: String = UpdateConfig.TARGET_APK_ASSET_NAME,
            manifestAssetName: String = UpdateConfig.OTA_MANIFEST_ASSET_NAME
        ): ParsedGitHubRelease? {
            val tagName = o.optString("tag_name", "").trim()
            if (tagName.isBlank()) return null

            val assets = o.optJSONArray("assets") ?: JSONArray()
            var exactApk: JSONObject? = null
            var fallbackApk: JSONObject? = null
            var manifestAssetUrl = ""

            for (i in 0 until assets.length()) {
                val a = assets.optJSONObject(i) ?: continue
                val state = a.optString("state", "uploaded")
                if (state.isNotBlank() && !state.equals("uploaded", ignoreCase = true)) continue
                val name = a.optString("name", "").trim()
                val downloadUrl = a.optString("browser_download_url", "").trim()
                if (name.equals(targetApkAssetName, ignoreCase = true) && downloadUrl.isNotBlank()) {
                    exactApk = a
                } else if (fallbackApk == null && name.lowercase().endsWith(".apk") && downloadUrl.isNotBlank()) {
                    fallbackApk = a
                } else if (name.equals(manifestAssetName, ignoreCase = true) && downloadUrl.isNotBlank()) {
                    manifestAssetUrl = downloadUrl
                }
            }

            val chosenApk = exactApk ?: fallbackApk
            val rawDigest = chosenApk?.optString("digest", "")?.trim().orEmpty()
            val apkSha = rawDigest
                .removePrefix("sha256:")
                .removePrefix("SHA256:")
                .trim()
                .lowercase()
                .takeIf { it.length == 64 && it.all { c -> c in '0'..'9' || c in 'a'..'f' } }
                .orEmpty()

            return ParsedGitHubRelease(
                tagName = tagName,
                releaseName = o.optString("name", "").trim().ifBlank { tagName },
                htmlUrl = o.optString("html_url", "").trim(),
                publishedAt = o.optString("published_at", "").trim().take(10),
                body = o.optString("body", "").trim(),
                isDraft = o.optBoolean("draft", false),
                isPrerelease = o.optBoolean("prerelease", false),
                apkAssetName = chosenApk?.optString("name", targetApkAssetName).orEmpty().ifBlank { targetApkAssetName },
                apkDownloadUrl = chosenApk?.optString("browser_download_url", "").orEmpty().trim(),
                apkSizeBytes = chosenApk?.optLong("size", 0L)?.coerceAtLeast(0L) ?: 0L,
                apkSha256 = apkSha,
                manifestAssetUrl = manifestAssetUrl
            )
        }

        /**
         * Selects the newest stable release from a GitHub `/releases` array.
         * Never selects drafts; only includes pre-releases when [includePrereleases] is true.
         */
        fun selectLatestGitHubReleaseFromArray(
            rawArrayJson: String,
            targetApkAssetName: String = UpdateConfig.TARGET_APK_ASSET_NAME,
            manifestAssetName: String = UpdateConfig.OTA_MANIFEST_ASSET_NAME,
            includePrereleases: Boolean = false
        ): ParsedGitHubRelease? = runCatching {
            val arr = JSONArray(rawArrayJson)
            val parsed = (0 until arr.length()).mapNotNull { i ->
                arr.optJSONObject(i)?.let {
                    parseGitHubReleaseObject(it, targetApkAssetName, manifestAssetName)
                }
            }.filterNot { it.isDraft }
                .filter { includePrereleases || !it.isPrerelease }
            if (parsed.isEmpty()) return@runCatching null

            val stable = parsed.filterNot { it.isPrerelease }
            val candidates = if (stable.isNotEmpty()) stable else parsed
            candidates.maxWithOrNull(
                compareBy<ParsedGitHubRelease>(
                    { ReleaseVersion.parse(it.tagName) ?: ReleaseVersion(0, 0, 0) },
                    { it.publishedAt }
                )
            )
        }.getOrNull()

        /** Converts a [ParsedGitHubRelease] into an [UpdateManifest]. */
        fun fromGitHubRelease(
            release: ParsedGitHubRelease,
            currentVersionCode: Int
        ): UpdateManifest {
            val versionName = release.tagName.trim().removePrefix("v").removePrefix("V")
            val bodyLines = release.body
                .lines()
                .map { it.trim().removePrefix("-").removePrefix("*").removePrefix("•").trim() }
                .filter { it.isNotBlank() }

            val isMandatory = bodyLines.any {
                it.contains("[MANDATORY]", ignoreCase = true) ||
                    it.contains("mandatory: true", ignoreCase = true) ||
                    it.contains("إلزامي", ignoreCase = true)
            }
            val minSdkLine = Regex("""minAndroidSdk\s*:\s*(\d+)""", RegexOption.IGNORE_CASE)
                .find(release.body)
                ?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 24
            val versionCodeLine = Regex("""versionCode\s*:\s*(\d+)""", RegexOption.IGNORE_CASE)
                .find(release.body)
                ?.groupValues?.getOrNull(1)?.toIntOrNull()
            val bodySha256 = Regex("""sha-?256\s*[:=]\s*([0-9a-fA-F]{64})""", RegexOption.IGNORE_CASE)
                .find(release.body)
                ?.groupValues?.getOrNull(1)?.lowercase().orEmpty()
            val resolvedSha256 = release.apkSha256.ifBlank { bodySha256 }

            // When no explicit versionCode is declared, semantic version comparison handles upgrades
            val resolvedCode = versionCodeLine ?: currentVersionCode
            val cleanChangelog = bodyLines
                .filterNot {
                    it.contains("[MANDATORY]", ignoreCase = true) ||
                        it.startsWith("minAndroidSdk:", ignoreCase = true) ||
                        it.startsWith("versionCode:", ignoreCase = true) ||
                        it.startsWith("sha256:", ignoreCase = true) ||
                        it.startsWith("sha-256:", ignoreCase = true)
                }
                .take(8)

            return UpdateManifest(
                versionCode = resolvedCode,
                versionName = versionName,
                minSupportedVersionCode = if (isMandatory) resolvedCode else 1,
                updateType = if (release.apkDownloadUrl.isNotBlank()) UpdateType.APK else UpdateType.NONE,
                mandatory = isMandatory,
                releaseDate = release.publishedAt,
                description = release.releaseName,
                changelog = cleanChangelog,
                totalSizeBytes = release.apkSizeBytes,
                apkUrl = release.apkDownloadUrl,
                apkSha256 = resolvedSha256,
                apkAssetName = release.apkAssetName,
                releasePageUrl = release.htmlUrl,
                manifestAssetUrl = release.manifestAssetUrl,
                isPrerelease = release.isPrerelease,
                source = ReleaseSource.GITHUB_RELEASES,
                minAndroidSdk = minSdkLine.coerceAtLeast(21),
                compatibilityNotes = "GitHub Releases • ${UpdateConfig.GITHUB_OWNER}/${UpdateConfig.GITHUB_REPO}"
            )
        }
    }
}

@Keep
data class UpdateProgress(
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val etaSeconds: Long? = null,
    val currentFileName: String = "",
    val phase: UpdateDialogPhase = UpdateDialogPhase.DOWNLOADING,
    val phaseAr: String = "",
    val phaseEn: String = ""
) {
    val percent: Int
        get() = if (totalBytes <= 0L) 0 else ((downloadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100)
}

sealed class UpdateCheckResult {
    data class UpToDate(
        val currentVersionName: String,
        val latestReleaseTag: String = "",
        val releasePageUrl: String = UpdateConfig.GITHUB_RELEASES_PAGE_URL,
        val source: ReleaseSource = ReleaseSource.GITHUB_RELEASES
    ) : UpdateCheckResult()

    data class Available(
        val manifest: UpdateManifest,
        val pendingFiles: List<OtaFileEntry>,
        val pendingBytes: Long,
        val isMandatoryEffective: Boolean
    ) : UpdateCheckResult()

    data class ServerUnavailable(val httpCode: Int, val detail: String) : UpdateCheckResult()
    data class NetworkError(val detail: String) : UpdateCheckResult()
}

sealed class OtaApplyResult {
    data class Success(val appliedCount: Int, val totalBytes: Long) : OtaApplyResult()
    data class Failure(
        val reasonCode: String,
        val messageAr: String,
        val messageEn: String,
        val rolledBack: Boolean
    ) : OtaApplyResult()
}

sealed class ApkDownloadResult {
    data class Success(val apkFile: java.io.File, val sha256: String, val totalBytes: Long) : ApkDownloadResult()
    data class Failure(
        val reasonCode: String,
        val messageAr: String,
        val messageEn: String
    ) : ApkDownloadResult()
}

object UpdateConfig {
    const val GITHUB_OWNER = "yahiayahia1234444-bot"
    const val GITHUB_REPO = "ZombieSurvival3D-Game"
    const val GITHUB_REPO_URL = "https://github.com/$GITHUB_OWNER/$GITHUB_REPO"
    const val GITHUB_RELEASES_PAGE_URL = "$GITHUB_REPO_URL/releases"
    const val GITHUB_CURRENT_RELEASE_TAG = "3.0.0"
    const val GITHUB_CURRENT_RELEASE_URL = "$GITHUB_RELEASES_PAGE_URL/tag/$GITHUB_CURRENT_RELEASE_TAG"
    const val GITHUB_LATEST_RELEASE_API_URL =
        "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"
    const val GITHUB_RELEASES_LIST_API_URL =
        "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases?per_page=10"
    const val TARGET_APK_ASSET_NAME = "ZombieSurvival3D.apk"
    const val OTA_MANIFEST_ASSET_NAME = "update.json"

    // Automatic check intervals respecting battery, mobile data, and GitHub API rate limits (60 req/hr)
    const val AUTO_CHECK_INTERVAL_MS = 30L * 60L * 1000L
    const val MIN_AUTO_CHECK_COOLDOWN_MS = 5L * 60L * 1000L

    // Secondary optional server metadata (kept for backwards compatibility)
    const val RENDER_SERVER_BASE_URL = "https://zombie-survival-3d-server.onrender.com"
    const val RENDER_SERVICE_ID = "srv-dclonpc0916s73a0uci0"
    const val RENDER_BLUEPRINT_ID = "exs-dolokartqb8s73eb4mh0"
    const val UPDATE_MANIFEST_URL = "$RENDER_SERVER_BASE_URL/update.json"

    val TRUSTED_GITHUB_HOSTS = setOf(
        "github.com",
        "api.github.com",
        "raw.githubusercontent.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com",
        "codeload.github.com"
    )
}
