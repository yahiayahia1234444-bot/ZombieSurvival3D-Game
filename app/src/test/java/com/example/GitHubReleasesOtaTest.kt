package com.example

import com.example.data.ApkDownloadResult
import com.example.data.OtaUpdateManager
import com.example.data.ReleaseSource
import com.example.data.ReleaseVersion
import com.example.data.UpdateCheckResult
import com.example.data.UpdateConfig
import com.example.data.UpdateDialogPhase
import com.example.data.UpdateManifest
import com.example.data.UpdateType
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.net.InetSocketAddress
import java.nio.file.Files
import java.security.MessageDigest

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GitHubReleasesOtaTest {

    private fun sha256Of(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    @Test
    fun manualUpdateButtonsAreRemovedFromHomeAndSettings() {
        val home = listOf(File("src/main/java/com/example/ui/screens/HomeScreen.kt"), File("app/src/main/java/com/example/ui/screens/HomeScreen.kt")).first { it.exists() }.readText()
        val settings = listOf(File("src/main/java/com/example/ui/screens/SettingsAndAchievementsScreen.kt"), File("app/src/main/java/com/example/ui/screens/SettingsAndAchievementsScreen.kt")).first { it.exists() }.readText()
        val dialog = listOf(File("src/main/java/com/example/ui/components/UpdateDialog.kt"), File("app/src/main/java/com/example/ui/components/UpdateDialog.kt")).first { it.exists() }.readText()

        assertFalse("HomeScreen must not contain manual Updates button", home.contains("home_check_updates_button"))
        assertFalse("HomeScreen must not expose onCheckUpdates", home.contains("onCheckUpdates"))
        assertFalse("Settings must not contain manual update button", settings.contains("settings_check_updates_button"))
        assertFalse("Settings must not expose onCheckUpdates", settings.contains("onCheckUpdates"))

        // Reference-inspired dialog elements present and bound dynamically
        assertTrue(dialog.contains("update_modal_dialog"))
        assertTrue(dialog.contains("update_current_version"))
        assertTrue(dialog.contains("update_new_version"))
        assertTrue(dialog.contains("مميزات التحديث"))
        assertTrue(dialog.contains("حجم الملف"))
        assertTrue(dialog.contains("سرعة التنزيل"))
        assertTrue(dialog.contains("update_download_button"))
        assertTrue(dialog.contains("update_cancel_button"))
        assertTrue(dialog.contains("update_install_button"))
    }

    @Test
    fun releaseVersionParsesAndComparesSemantically() {
        val v300 = ReleaseVersion.parse("3.0.0")!!
        val v300Pref = ReleaseVersion.parse("v3.0.0")!!
        val v310 = ReleaseVersion.parse("v3.1.0")!!
        val v320 = ReleaseVersion.parse("3.2.0")!!
        val v299 = ReleaseVersion.parse("2.9.9")!!

        assertEquals(0, v300.compareTo(v300Pref))
        assertTrue(v310 > v300)
        assertTrue(v320 > v310)
        assertTrue(v299 < v300)
    }

    @Test
    fun parsesExactGitHubRelease300PayloadAndSha256Digest() {
        val json = """
        {
          "html_url": "https://github.com/yahiayahia1234444-bot/ZombieSurvival3D-Game/releases/tag/3.0.0",
          "tag_name": "3.0.0",
          "name": "Zombie Survival 3D - Version 3.0.0",
          "draft": false,
          "prerelease": true,
          "published_at": "2026-12-29T09:21:23Z",
          "body": "Official release of Zombie Survival 3D.\r\nVersion: 3.0.0\r\nPackage size: 37.53 MB",
          "assets": [
            {
              "name": "ZombieSurvival3D.apk",
              "state": "uploaded",
              "size": 37475934,
              "digest": "sha256:d571f7458b31f87c32da910954bef9e6f24dd2a44507a2636522427469a30ebb",
              "browser_download_url": "https://github.com/yahiayahia1234444-bot/ZombieSurvival3D-Game/releases/download/3.0.0/ZombieSurvival3D.apk"
            }
          ]
        }
        """.trimIndent()
        val parsed = UpdateManifest.parseGitHubReleaseObject(JSONObject(json))
        assertNotNull(parsed)
        assertEquals("3.0.0", parsed!!.tagName)
        assertTrue(parsed.isPrerelease)
        assertFalse(parsed.isDraft)
        assertEquals("ZombieSurvival3D.apk", parsed.apkAssetName)
        assertEquals(37475934L, parsed.apkSizeBytes)
        assertEquals("d571f7458b31f87c32da910954bef9e6f24dd2a44507a2636522427469a30ebb", parsed.apkSha256)
        assertEquals("2026-12-29", parsed.publishedAt)

        // Default stable-only selection must NOT return a prerelease
        val stableOnly = UpdateManifest.selectLatestGitHubReleaseFromArray("[$json]", includePrereleases = false)
        assertTrue("Prerelease must not be auto-selected as stable", stableOnly == null)

        // Explicit opt-in returns the prerelease
        val withPre = UpdateManifest.selectLatestGitHubReleaseFromArray("[$json]", includePrereleases = true)
        assertNotNull(withPre)
        assertEquals("3.0.0", withPre!!.tagName)
    }

    @Test
    fun githubConfigMatchesUserRepositoryAndRelease() {
        assertEquals("https://github.com/yahiayahia1234444-bot/ZombieSurvival3D-Game", UpdateConfig.GITHUB_REPO_URL)
        assertEquals(
            "https://github.com/yahiayahia1234444-bot/ZombieSurvival3D-Game/releases/tag/3.0.0",
            UpdateConfig.GITHUB_CURRENT_RELEASE_URL
        )
        assertEquals("ZombieSurvival3D.apk", UpdateConfig.TARGET_APK_ASSET_NAME)
        assertTrue(UpdateConfig.AUTO_CHECK_INTERVAL_MS >= 10L * 60L * 1000L)
    }

    @Test
    fun automaticOtaLifecycleCoversStableOnlyNoDuplicateCancelSha256OtaAssetAndRateLimit() = runTest {
        val tmpDir = Files.createTempDirectory("zs_auto_ota_test").toFile()
        try {
            val fakeApkBytes = byteArrayOf(0x50, 0x4B, 0x03, 0x04) + "mock-apk-payload-320".toByteArray()
            val fakeApkSha = sha256Of(fakeApkBytes)
            val badHeaderBytes = "NOT-AN-APK-FILE".toByteArray()

            val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
            val port = server.address.port
            var latestCode = 404
            var latestBody = """{"message":"Not Found"}"""
            var listBody = "[]"

            server.createContext("/releases/latest") { ex ->
                val out = latestBody.toByteArray()
                ex.sendResponseHeaders(latestCode, out.size.toLong())
                ex.responseBody.use { it.write(out) }
            }
            server.createContext("/releases") { ex ->
                val out = listBody.toByteArray()
                ex.sendResponseHeaders(200, out.size.toLong())
                ex.responseBody.use { it.write(out) }
            }
            server.createContext("/assets/ZombieSurvival3D.apk") { ex ->
                ex.sendResponseHeaders(200, fakeApkBytes.size.toLong())
                ex.responseBody.use { it.write(fakeApkBytes) }
            }
            server.createContext("/assets/slow.apk") { ex ->
                val chunk = ByteArray(1024) { 0x50 }
                ex.sendResponseHeaders(200, 1024L * 20L)
                ex.responseBody.use { out ->
                    repeat(20) {
                        runCatching {
                            out.write(chunk)
                            out.flush()
                            Thread.sleep(60)
                        }
                    }
                }
            }
            server.createContext("/assets/bad.apk") { ex ->
                ex.sendResponseHeaders(200, badHeaderBytes.size.toLong())
                ex.responseBody.use { it.write(badHeaderBytes) }
            }
            server.createContext("/assets/update.json") { ex ->
                val body = """
                {
                  "versionCode": 12,
                  "versionName": "3.2.0",
                  "minSupportedVersionCode": 11,
                  "updateType": "OTA",
                  "mandatory": false,
                  "releaseDate": "2026-12-30",
                  "description": "Content patch via GitHub asset",
                  "files": [
                    {
                      "name": "cfg.json",
                      "url": "http://127.0.0.1:$port/assets/cfg.json",
                      "sizeBytes": 11,
                      "sha256": "${sha256Of("""{"ok":true}""".toByteArray())}"
                    }
                  ]
                }
                """.trimIndent().toByteArray()
                ex.sendResponseHeaders(200, body.size.toLong())
                ex.responseBody.use { it.write(body) }
            }
            server.start()

            try {
                val mgr = OtaUpdateManager(
                    baseDir = tmpDir,
                    apkCacheDir = tmpDir.resolve("cache_updates"),
                    githubLatestApiUrl = "http://127.0.0.1:$port/releases/latest",
                    githubReleasesListApiUrl = "http://127.0.0.1:$port/releases",
                    currentVersionCode = 11,
                    currentVersionName = "3.1.0",
                    allowInsecureForTests = true,
                    requireTrustedSha256 = true
                )

                // 1) Before any check, shouldRunAutoCheck is true
                assertTrue(mgr.shouldRunAutoCheck())

                // 2) Live-like stable-only check when /latest returns 404 (only prerelease exists) -> silent UpToDate!
                val resNoStable = mgr.checkForUpdates(includePrereleases = false)
                assertTrue(resNoStable is UpdateCheckResult.UpToDate)
                assertTrue(mgr.loadLastCheckTimestamp() > 0L)
                // Cooldown prevents spamming GitHub API right after a check
                assertFalse(mgr.shouldRunAutoCheck(minIntervalMs = 60_000L))

                // 3) Newer stable release marked prerelease:true is STILL ignored in stable mode
                latestCode = 200
                latestBody = """
                {
                  "tag_name": "3.2.0",
                  "name": "Beta 3.2.0",
                  "html_url": "https://github.com/yahiayahia1234444-bot/ZombieSurvival3D-Game/releases/tag/3.2.0",
                  "draft": false,
                  "prerelease": true,
                  "published_at": "2026-12-30T10:00:00Z",
                  "assets": []
                }
                """.trimIndent()
                assertTrue(mgr.checkForUpdates(includePrereleases = false) is UpdateCheckResult.UpToDate)

                // 4) Newer stable release 3.2.0 WITHOUT trusted SHA-256 MUST be blocked safely
                latestBody = """
                {
                  "tag_name": "3.2.0",
                  "name": "Zombie Survival 3D v3.2.0",
                  "html_url": "https://github.com/yahiayahia1234444-bot/ZombieSurvival3D-Game/releases/tag/3.2.0",
                  "draft": false,
                  "prerelease": false,
                  "published_at": "2026-12-30T10:00:00Z",
                  "body": "- No digest",
                  "assets": [
                    {
                      "name": "ZombieSurvival3D.apk",
                      "state": "uploaded",
                      "size": ${fakeApkBytes.size},
                      "browser_download_url": "http://127.0.0.1:$port/assets/ZombieSurvival3D.apk"
                    }
                  ]
                }
                """.trimIndent()
                val resMissingSha = mgr.checkForUpdates(includePrereleases = false)
                assertTrue(resMissingSha is UpdateCheckResult.ServerUnavailable)
                assertEquals(422, (resMissingSha as UpdateCheckResult.ServerUnavailable).httpCode)

                // 5) Newer stable release 3.2.0 WITH trusted SHA-256 -> Available
                latestBody = """
                {
                  "tag_name": "3.2.0",
                  "name": "Zombie Survival 3D v3.2.0",
                  "html_url": "https://github.com/yahiayahia1234444-bot/ZombieSurvival3D-Game/releases/tag/3.2.0",
                  "draft": false,
                  "prerelease": false,
                  "published_at": "2026-12-30T10:00:00Z",
                  "body": "- Performance boost\n- New weapons",
                  "assets": [
                    {
                      "name": "ZombieSurvival3D.apk",
                      "state": "uploaded",
                      "size": ${fakeApkBytes.size},
                      "digest": "sha256:$fakeApkSha",
                      "browser_download_url": "http://127.0.0.1:$port/assets/ZombieSurvival3D.apk"
                    }
                  ]
                }
                """.trimIndent()
                val resNew = mgr.checkForUpdates(includePrereleases = false)
                assertTrue(resNew is UpdateCheckResult.Available)
                val avail = resNew as UpdateCheckResult.Available
                assertEquals("3.2.0", avail.manifest.versionName)
                assertEquals(UpdateType.APK, avail.manifest.updateType)
                assertEquals(ReleaseSource.GITHUB_RELEASES, avail.manifest.source)
                assertFalse(avail.isMandatoryEffective)

                // 6) Duplicate-prompt suppression for dismissed optional version
                assertTrue(mgr.shouldPromptForUpdate(avail))
                mgr.recordDismissedVersion("3.2.0")
                assertFalse(mgr.shouldPromptForUpdate(avail))
                // Mandatory update or newer version still prompts!
                assertTrue(mgr.shouldPromptForUpdate(avail.copy(isMandatoryEffective = true)))
                assertTrue(mgr.shouldPromptForUpdate(avail.copy(manifest = avail.manifest.copy(versionName = "3.3.0"))))

                // 7) Verified APK download emits DOWNLOADING -> VERIFYING -> READY_TO_INSTALL
                val phases = mutableSetOf<UpdateDialogPhase>()
                val dlOk = mgr.downloadApkForInstall(avail.manifest) { phases.add(it.phase) }
                assertTrue(dlOk is ApkDownloadResult.Success)
                assertEquals(fakeApkSha, (dlOk as ApkDownloadResult.Success).sha256)
                assertTrue(phases.contains(UpdateDialogPhase.DOWNLOADING))
                assertTrue(phases.contains(UpdateDialogPhase.VERIFYING))
                assertTrue(phases.contains(UpdateDialogPhase.READY_TO_INSTALL))

                // 8) Tampered SHA-256, invalid header, and untrusted host rejected
                assertEquals(
                    "SHA256_MISMATCH",
                    (mgr.downloadApkForInstall(avail.manifest.copy(apkSha256 = "0".repeat(64))) as ApkDownloadResult.Failure).reasonCode
                )
                assertEquals(
                    "INVALID_APK_HEADER",
                    (mgr.downloadApkForInstall(
                        avail.manifest.copy(
                            apkUrl = "http://127.0.0.1:$port/assets/bad.apk",
                            totalSizeBytes = badHeaderBytes.size.toLong(),
                            apkSha256 = sha256Of(badHeaderBytes)
                        )
                    ) as ApkDownloadResult.Failure).reasonCode
                )
                assertEquals(
                    "UNTRUSTED_APK_URL",
                    (mgr.downloadApkForInstall(avail.manifest.copy(apkUrl = "https://evil.example.com/ZombieSurvival3D.apk")) as ApkDownloadResult.Failure).reasonCode
                )

                // 9) Cooperative cancellation cleans up partial .part file
                val slowManifest = avail.manifest.copy(
                    apkAssetName = "SlowTest.apk",
                    apkUrl = "http://127.0.0.1:$port/assets/slow.apk",
                    totalSizeBytes = 1024L * 20L,
                    apkSha256 = "a".repeat(64)
                )
                val job = async {
                    try {
                        mgr.downloadApkForInstall(slowManifest)
                        false
                    } catch (_: CancellationException) {
                        true
                    }
                }
                delay(120)
                job.cancel()
                job.join()
                assertFalse(tmpDir.resolve("cache_updates/SlowTest.apk.part").exists())

                // 10) Attached update.json routes to incremental GITHUB_OTA_MANIFEST
                latestBody = """
                {
                  "tag_name": "3.2.0",
                  "name": "Zombie Survival 3D v3.2.0",
                  "html_url": "https://github.com/yahiayahia1234444-bot/ZombieSurvival3D-Game/releases/tag/3.2.0",
                  "draft": false,
                  "prerelease": false,
                  "published_at": "2026-12-30T10:00:00Z",
                  "assets": [
                    {
                      "name": "update.json",
                      "state": "uploaded",
                      "size": 100,
                      "browser_download_url": "http://127.0.0.1:$port/assets/update.json"
                    }
                  ]
                }
                """.trimIndent()
                val resOta = mgr.checkForUpdates(includePrereleases = false)
                assertTrue(resOta is UpdateCheckResult.Available)
                assertEquals(ReleaseSource.GITHUB_OTA_MANIFEST, (resOta as UpdateCheckResult.Available).manifest.source)
                assertEquals(UpdateType.OTA, resOta.manifest.updateType)

                // 11) Rate limit HTTP 403 handled cleanly
                latestCode = 403
                val resLimit = mgr.checkForUpdates(includePrereleases = false)
                assertTrue(resLimit is UpdateCheckResult.ServerUnavailable)
                assertEquals(403, (resLimit as UpdateCheckResult.ServerUnavailable).httpCode)
            } finally {
                server.stop(0)
            }
        } finally {
            tmpDir.deleteRecursively()
        }
    }
}
