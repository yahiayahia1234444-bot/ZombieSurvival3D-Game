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
data class OtaFileEntry(
    val name: String,
    val url: String,
    val sizeBytes: Long,
    val sha256: String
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
    val minAndroidSdk: Int = 24,
    val compatibilityNotes: String = "",
    val files: List<OtaFileEntry> = emptyList()
) {
    companion object {
        fun parse(rawJson: String): UpdateManifest? = runCatching {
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
                minAndroidSdk = o.optInt("minAndroidSdk", 24).coerceAtLeast(21),
                compatibilityNotes = o.optString("compatibilityNotes", "").trim(),
                files = files
            )
        }.getOrNull()
    }
}

@Keep
data class UpdateProgress(
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val etaSeconds: Long? = null,
    val currentFileName: String = "",
    val phaseAr: String = "",
    val phaseEn: String = ""
) {
    val percent: Int
        get() = if (totalBytes <= 0L) 0 else ((downloadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100)
}

sealed class UpdateCheckResult {
    data class UpToDate(val currentVersionName: String) : UpdateCheckResult()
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

object UpdateConfig {
    const val GITHUB_REPO_URL = "https://github.com/yahiayahia1234444-bot/ZombieSurvival3D-Game"
    const val RENDER_SERVER_BASE_URL = "https://zombie-survival-3d-server.onrender.com"
    const val RENDER_SERVICE_ID = "srv-dclonpc0916s73a0uci0"
    const val RENDER_BLUEPRINT_ID = "exs-dolokartqb8s73eb4mh0"
    const val UPDATE_MANIFEST_URL = "$RENDER_SERVER_BASE_URL/update.json"
}
