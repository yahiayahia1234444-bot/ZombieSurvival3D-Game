package com.example

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.example.data.LocalSaveStore
import com.example.data.OtaApplyResult
import com.example.data.OtaFileEntry
import com.example.data.OtaUpdateManager
import com.example.data.UpdateCheckResult
import com.example.data.UpdateManifest
import com.example.data.UpdateType
import com.example.engine.GameSimulation
import com.example.game.loading.StartupLoader
import com.example.game.loading.StartupProgressState
import com.example.game.model.CampaignCatalog
import com.example.game.model.ChapterId
import com.example.game.model.PlayerProfile
import com.example.game.model.StageEnvironmentCatalog
import com.example.game.model.WeaponId
import com.example.game.model.ZombieVariantCatalog
import com.example.ui.components.TextInputSanitizer
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.net.InetSocketAddress
import java.nio.file.Files
import java.security.MessageDigest

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class V300UltimateOverhaulTest {

    private fun sha256Of(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    @Test
    fun lastDawnIsCompletelyRemovedFromProject() {
        val lastDawnDir = File("src/main/java/com/example/lastdawn")
        val altDir = File("app/src/main/java/com/example/lastdawn")
        assertFalse("lastdawn dir must be deleted", lastDawnDir.exists())
        assertFalse("app/lastdawn dir must be deleted", altDir.exists())

        val homeFile = listOf(
            File("src/main/java/com/example/ui/screens/HomeScreen.kt"),
            File("app/src/main/java/com/example/ui/screens/HomeScreen.kt")
        ).firstOrNull { it.exists() }
        assertNotNull(homeFile)
        assertFalse("HomeScreen must not reference Last Dawn", homeFile!!.readText().contains("LastDawn"))
        assertFalse("HomeScreen must not show THE LAST DAWN button", homeFile.readText().contains("THE LAST DAWN"))
    }

    @Test
    fun campaignPreserves8Chapters400Stages400EnvironmentsAnd350Zombies() {
        assertEquals(8, ChapterId.entries.size)
        assertEquals(400, CampaignCatalog.TOTAL_STAGES)
        assertEquals(400, CampaignCatalog.allStages.size)
        assertEquals(400, StageEnvironmentCatalog.all.size)
        assertEquals(350, ZombieVariantCatalog.all.size)
        assertTrue("Arsenal must have weapons", WeaponId.entries.size >= 10)
        // Each chapter has exactly 50 stages
        ChapterId.entries.forEach { ch ->
            assertEquals(50, CampaignCatalog.stagesInChapter(ch).size)
        }
    }

    @Test
    fun quickTurn180RotatesCameraAndBodyYawTogether() {
        val sim = GameSimulation(soundEngine = com.example.engine.SoundEngine(), onSummaryReady = {})
        sim.startSession(PlayerProfile(userId = "u1"), stage = 1, replay = false)
        val initialYaw = sim.playerYaw
        sim.quickTurn180()
        val expected = ((initialYaw + 180f) % 360f + 360f) % 360f
        assertEquals(expected, sim.playerYaw, 0.01f)
        assertEquals(expected, sim.characterBodyYaw, 0.01f)
    }

    @Test
    fun textInputSanitizerSupportsArabicEnglishCursorAndBackspace() {
        val arabic = TextFieldValue("مرحبا بالناجين", TextRange(5))
        val after = TextInputSanitizer.apply(arabic, maxLength = 24)
        assertEquals("مرحبا بالناجين", after.text)
        assertEquals(5, after.selection.start)

        // Mid-text backspace simulation (removed 1 char at index 4)
        val afterBackspace = TextInputSanitizer.apply(
            TextFieldValue("مرحب بالناجين", TextRange(4)),
            maxLength = 24
        )
        assertEquals("مرحب بالناجين", afterBackspace.text)
        assertEquals(4, afterBackspace.selection.start)

        // Digits filter preserves valid cursor bounds
        val pin = TextInputSanitizer.apply(
            TextFieldValue("12a34b", TextRange(6)),
            maxLength = 8,
            transform = { s -> s.filter(Char::isDigit) }
        )
        assertEquals("1234", pin.text)
        assertEquals(4, pin.selection.start)

        // External clear resets cleanly
        val cleared = TextInputSanitizer.reconcileExternal(after, "")
        assertEquals("", cleared.text)
        assertEquals(0, cleared.selection.start)
    }

    @Test
    fun shopCashDeductionDoesNotRefundOnStaleCloudSnapshotOrRestart() {
        val ctx = RuntimeEnvironment.getApplication()
        val store = LocalSaveStore(ctx)
        val uid = "shop_bug_test_user"

        // Player starts with 1000 cash, buys item costing 400 -> 600 remaining
        val afterPurchase = PlayerProfile(
            userId = uid,
            playerId = "ZS-1234",
            cash = 600L,
            gems = 5L,
            ownedWeapons = listOf("RED9", "SHOTGUN"),
            medkits = 4L
        )
        store.bumpLocalRevision(uid)
        store.save(afterPurchase, pendingSync = true)
        assertTrue(store.hasUnsyncedRevision(uid))

        // Stale cloud snapshot still claims 1000 cash & old gems
        val staleCloud = afterPurchase.copy(cash = 1000L, gems = 8L, ownedWeapons = listOf("RED9"))

        // Merging with preferLocalBalances = true MUST keep 600 cash (NOT resurrect 1000!)
        val mergedPending = LocalSaveStore.mergeOfflineAndCloud(afterPurchase, staleCloud, preferLocalBalances = true)
        assertEquals(600L, mergedPending.cash)
        assertEquals(5L, mergedPending.gems)
        assertTrue(mergedPending.ownedWeapons.contains("SHOTGUN"))

        // Merging with authoritativeCloud = true and spend (500) must NOT resurrect stale local 600!
        val authoritativeSpend = afterPurchase.copy(cash = 500L, gems = 4L)
        val mergedAuth = LocalSaveStore.mergeOfflineAndCloud(
            afterPurchase,
            authoritativeSpend,
            preferLocalBalances = false,
            authoritativeCloud = true
        )
        assertEquals(500L, mergedAuth.cash)
        assertEquals(4L, mergedAuth.gems)

        // Restart persistence check via fresh LocalSaveStore instance
        val reloaded = LocalSaveStore(ctx).load(uid)
        assertNotNull(reloaded)
        assertEquals(600L, reloaded!!.cash)
        assertEquals(5L, reloaded.gems)
        assertTrue(reloaded.ownedWeapons.contains("SHOTGUN"))
    }

    @Test
    fun startupLoaderProgresses0To100AndHaltsSafelyOnCriticalFailure() = runTest {
        val states = mutableListOf<StartupProgressState>()
        val result = StartupLoader.runPipeline(
            executors = mapOf(
                "check_updates" to { throw RuntimeException("offline ok") } // non-critical
            ),
            cacheAlreadyValid = true
        ) { states.add(it) }
        assertTrue(result.completed)
        assertFalse(result.failed)
        assertEquals(100, result.percent)
        assertTrue(result.usedSmartCache)
        assertEquals(0, states.first().percent)
        assertTrue(states.size >= StartupLoader.steps.size)

        // Critical failure MUST stop below 100% and never report completed
        val failStates = mutableListOf<StartupProgressState>()
        val failedResult = StartupLoader.runPipeline(
            executors = mapOf("load_campaign" to { false }),
            cacheAlreadyValid = false
        ) { failStates.add(it) }
        assertTrue(failedResult.failed)
        assertFalse(failedResult.completed)
        assertTrue(failedResult.percent < 100)
        assertNotNull(failedResult.errorReasonAr)
    }

    @Test
    fun otaUpdateTemplateManifestParsesCleanly() {
        val manifestFile = listOf(File("../ota/update.json"), File("ota/update.json")).firstOrNull { it.exists() }
        assertNotNull("ota/update.json template must exist", manifestFile)
        val parsed = UpdateManifest.parse(manifestFile!!.readText())
        assertNotNull(parsed)
        assertEquals(10, parsed!!.versionCode)
        assertEquals("3.0.0", parsed.versionName)
    }

    @Test
    fun otaUpdateManagerCoversNoUpdateOptionalMandatoryServerErrorsSha256IncrementalAndPathSafety() = runTest {
        val tmpDir = Files.createTempDirectory("zs_ota_test").toFile()
        try {
            val fileABytes = "alpha-environment-config-v1".toByteArray()
            val fileASha = sha256Of(fileABytes)
            val fileBBytes = "beta-audio-pack-v2".toByteArray()
            val fileBSha = sha256Of(fileBBytes)
            val corruptedBytes = "CORRUPTED!!!".toByteArray()

            val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
            val port = server.address.port
            var manifestResponseCode = 200
            var manifestBody = ""

            server.createContext("/update.json") { ex ->
                val out = manifestBody.toByteArray()
                ex.sendResponseHeaders(manifestResponseCode, out.size.toLong())
                ex.responseBody.use { it.write(out) }
            }
            server.createContext("/files/a.json") { ex ->
                ex.sendResponseHeaders(200, fileABytes.size.toLong())
                ex.responseBody.use { it.write(fileABytes) }
            }
            server.createContext("/files/b.json") { ex ->
                ex.sendResponseHeaders(200, fileBBytes.size.toLong())
                ex.responseBody.use { it.write(fileBBytes) }
            }
            server.createContext("/files/corrupt.json") { ex ->
                ex.sendResponseHeaders(200, corruptedBytes.size.toLong())
                ex.responseBody.use { it.write(corruptedBytes) }
            }
            server.start()

            try {
                val mgr = OtaUpdateManager(
                    baseDir = tmpDir,
                    manifestUrl = "http://127.0.0.1:$port/update.json",
                    currentVersionCode = 10,
                    currentVersionName = "3.0.0",
                    allowInsecureForTests = true
                )

                // 1) No update
                manifestBody = """{"versionCode":10,"versionName":"3.0.0","updateType":"NONE"}"""
                assertTrue(mgr.checkForUpdates() is UpdateCheckResult.UpToDate)

                // 2) Server unavailable (404)
                manifestResponseCode = 404
                val res404 = mgr.checkForUpdates()
                assertTrue(res404 is UpdateCheckResult.ServerUnavailable)
                assertEquals(404, (res404 as UpdateCheckResult.ServerUnavailable).httpCode)
                manifestResponseCode = 200

                // 3) Optional OTA update -> download & SHA-256 verify
                val manifestV11 = UpdateManifest(
                    versionCode = 11,
                    versionName = "3.1.0",
                    minSupportedVersionCode = 10,
                    updateType = UpdateType.OTA,
                    mandatory = false,
                    releaseDate = "2026-12-29",
                    description = "Optional patch",
                    changelog = listOf("Added biome textures"),
                    totalSizeBytes = (fileABytes.size + fileBBytes.size).toLong(),
                    files = listOf(
                        OtaFileEntry("a.json", "http://127.0.0.1:$port/files/a.json", fileABytes.size.toLong(), fileASha),
                        OtaFileEntry("b.json", "http://127.0.0.1:$port/files/b.json", fileBBytes.size.toLong(), fileBSha)
                    )
                )
                val evalOpt = mgr.evaluateManifest(manifestV11)
                assertTrue(evalOpt is UpdateCheckResult.Available)
                assertFalse((evalOpt as UpdateCheckResult.Available).isMandatoryEffective)
                assertEquals(2, evalOpt.pendingFiles.size)

                val progressEvents = mutableListOf<Int>()
                val applyOk = mgr.downloadAndApplyOta(manifestV11) { progressEvents.add(it.percent) }
                assertTrue(applyOk is OtaApplyResult.Success)
                assertEquals(2, (applyOk as OtaApplyResult.Success).appliedCount)
                assertTrue(progressEvents.any { it == 100 })
                assertEquals("alpha-environment-config-v1", mgr.resolveContentFile("a.json")!!.readText())

                // 4) Incremental update: unchanged file a.json is NOT re-downloaded!
                val fileB2 = "beta-audio-pack-v3-updated".toByteArray()
                val manifestV12 = manifestV11.copy(
                    versionCode = 12,
                    versionName = "3.2.0",
                    mandatory = true,
                    files = listOf(
                        OtaFileEntry("a.json", "http://127.0.0.1:$port/files/a.json", fileABytes.size.toLong(), fileASha),
                        OtaFileEntry("b.json", "http://127.0.0.1:$port/files/b.json", fileB2.size.toLong(), sha256Of(fileB2))
                    )
                )
                val evalInc = mgr.evaluateManifest(manifestV12) as UpdateCheckResult.Available
                assertTrue(evalInc.isMandatoryEffective)
                assertEquals(1, evalInc.pendingFiles.size)
                assertEquals("b.json", evalInc.pendingFiles.first().name)

                // 5) Corrupted / wrong SHA-256 rejected safely without touching existing healthy file!
                val badManifest = manifestV11.copy(
                    versionCode = 13,
                    versionName = "3.3.0",
                    files = listOf(
                        OtaFileEntry(
                            "a.json",
                            "http://127.0.0.1:$port/files/corrupt.json",
                            corruptedBytes.size.toLong(),
                            "0".repeat(64)
                        )
                    )
                )
                val badApply = mgr.downloadAndApplyOta(badManifest)
                assertTrue(badApply is OtaApplyResult.Failure)
                assertEquals("SHA256_MISMATCH", (badApply as OtaApplyResult.Failure).reasonCode)
                assertEquals("alpha-environment-config-v1", mgr.resolveContentFile("a.json")!!.readText())

                // 6) Truncated / size-mismatch download rejected
                val sizeMismatchManifest = manifestV11.copy(
                    versionCode = 14,
                    files = listOf(
                        OtaFileEntry("a.json", "http://127.0.0.1:$port/files/a.json", 9999L, fileASha)
                    )
                )
                val sizeFail = mgr.downloadAndApplyOta(sizeMismatchManifest)
                assertTrue(sizeFail is OtaApplyResult.Failure)
                assertEquals("SIZE_MISMATCH", (sizeFail as OtaApplyResult.Failure).reasonCode)

                // 7) Path traversal and executable extensions blocked
                assertNull(mgr.safeResolve(tmpDir, "../escape.json"))
                assertNull(mgr.safeResolve(tmpDir, "hack.dex"))
                assertNull(mgr.safeResolve(tmpDir, "libevil.so"))
                assertNull(mgr.safeResolve(tmpDir, "payload.apk"))

                // 8) Network error on closed port
                val offlineMgr = OtaUpdateManager(
                    baseDir = tmpDir,
                    manifestUrl = "http://127.0.0.1:1/update.json",
                    currentVersionCode = 10,
                    currentVersionName = "3.0.0",
                    allowInsecureForTests = true
                )
                assertTrue(offlineMgr.checkForUpdates() is UpdateCheckResult.NetworkError)
            } finally {
                server.stop(0)
            }
        } finally {
            tmpDir.deleteRecursively()
        }
    }
}
