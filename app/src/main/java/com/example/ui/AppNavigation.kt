package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.AiGuidePrefsStore
import com.example.data.AiGuideVoiceController
import com.example.data.LocalSaveStore
import com.example.data.OnlineRoomRepository
import com.example.data.PlayerRepository
import com.example.data.TutorialVoiceController
import com.example.data.currentFacebookId
import com.example.data.currentProviderIds
import com.example.data.signOutUser
import com.example.game.guide.AiGuideLiveContext
import com.example.game.model.AppLanguage
import com.example.game.model.DeviceSettingsStore
import com.example.game.tutorial.TutorialContext
import com.example.ui.components.AiGuideDrawerDialog
import com.example.ui.components.AiGuideFloatingButton
import com.example.ui.components.SurvivalFeedbackHost
import com.example.ui.components.TutorialCompletionDialog
import com.example.ui.components.TutorialGuideCard
import com.example.ui.components.TutorialSpotlightPointer
import com.example.ui.components.TutorialWelcomeOverlay
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CharacterAndStagesScreen
import com.example.ui.screens.GameHudScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.InventoryAndCraftScreen
import com.example.ui.screens.OnlineScreen
import com.example.ui.screens.ProfileSetupScreen
import com.example.ui.screens.SettingsAndAchievementsScreen
import com.example.ui.screens.ShopAndUpgradeScreen
import com.example.ui.theme.ObsidianNight
import com.example.viewmodel.GameViewModel
import com.example.viewmodel.MainTab
import com.example.viewmodel.UiState
import com.example.BuildConfig
import com.example.data.ApkDownloadResult
import com.example.data.NetworkMonitor
import com.example.data.OtaApplyResult
import com.example.data.OtaUpdateManager
import com.example.data.UpdateCheckResult
import com.example.data.UpdateConfig
import com.example.data.UpdateDialogPhase
import com.example.data.UpdateProgress
import com.example.data.UpdateType
import com.example.game.loading.StartupLoader
import com.example.game.loading.StartupProgressState
import com.example.game.model.CampaignCatalog
import com.example.game.model.CharacterPreset
import com.example.game.model.EquipmentId
import com.example.game.model.StageEnvironmentCatalog
import com.example.game.model.WeaponId
import com.example.game.model.ZombieVariantCatalog
import com.example.ui.components.UpdateModalDialog
import com.example.ui.screens.SplashLoadingScreen
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.OtaInstallHelpers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun AppNavigation() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var offlineSession by remember { mutableStateOf(false) }

    val otaManager = remember(context) {
        OtaUpdateManager(
            context = context,
            versionCode = BuildConfig.VERSION_CODE,
            versionName = BuildConfig.VERSION_NAME
        )
    }
    var startupState by remember { mutableStateOf(StartupProgressState()) }
    var startupAttempt by remember { mutableStateOf(0) }
    var pendingUpdateResult by remember { mutableStateOf<UpdateCheckResult.Available?>(null) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var updatePhase by remember { mutableStateOf(UpdateDialogPhase.IDLE) }
    var updateProgress by remember { mutableStateOf(UpdateProgress()) }
    var updateError by remember { mutableStateOf<String?>(null) }
    var verifiedApkFile by remember { mutableStateOf<File?>(null) }
    var downloadJob by remember { mutableStateOf<Job?>(null) }
    var activeUiIsAr by remember { mutableStateOf(true) }
    var justUpdatedNoticeVersion by remember { mutableStateOf<String?>(null) }

    val triggerInstallerLaunch: (File) -> Unit = { file ->
        if (!OtaInstallHelpers.canInstallUnknownApps(context)) {
            updatePhase = UpdateDialogPhase.NEEDS_INSTALL_PERMISSION
            updateError = null
        } else {
            val launched = OtaUpdateManager.launchOfficialApkInstaller(context, file)
            if (launched) {
                updatePhase = UpdateDialogPhase.INSTALLING
                updateError = null
            } else {
                updateError = if (activeUiIsAr) {
                    "تعذر فتح مثبت Android الرسمي — تأكد من السماح بتثبيت التطبيقات ثم اضغط تثبيت التحديث."
                } else {
                    "Could not launch Android installer — check install permissions and tap Install Update again."
                }
                updatePhase = UpdateDialogPhase.ERROR
            }
        }
    }

    val runAutoUpdateCheck: (Long) -> Unit = { minIntervalMs ->
        if (downloadJob == null && otaManager.shouldRunAutoCheck(minIntervalMs = minIntervalMs)) {
            scope.launch {
                val res = otaManager.checkForUpdates(includePrereleases = false)
                if (res is UpdateCheckResult.Available && otaManager.shouldPromptForUpdate(res)) {
                    pendingUpdateResult = res
                    updatePhase = UpdateDialogPhase.IDLE
                    updateError = null
                    updateProgress = UpdateProgress()
                    verifiedApkFile = null
                    showUpdateDialog = true
                }
                // Silent when UpToDate, offline, or already dismissed for this optional version
            }
        }
    }

    LaunchedEffect(Unit) {
        val updatedTo = OtaInstallHelpers.consumeJustUpdatedFlag(context)
        if (!updatedTo.isNullOrBlank()) {
            justUpdatedNoticeVersion = updatedTo
            delay(5000L)
            justUpdatedNoticeVersion = null
        }
    }

    // Re-check install permission automatically when the player returns from Android Settings
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, updatePhase, verifiedApkFile) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val file = verifiedApkFile
                if (updatePhase == UpdateDialogPhase.NEEDS_INSTALL_PERMISSION &&
                    file != null && file.exists() &&
                    OtaInstallHelpers.canInstallUnknownApps(context)
                ) {
                    triggerInstallerLaunch(file)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(startupAttempt) {
        // Non-blocking automatic GitHub Releases check during splash loading (0% -> 100%)
        val startupUpdateJob = launch {
            val res = otaManager.checkForUpdates(includePrereleases = false)
            if (res is UpdateCheckResult.Available && otaManager.shouldPromptForUpdate(res)) {
                pendingUpdateResult = res
                updatePhase = UpdateDialogPhase.IDLE
                updateError = null
                updateProgress = UpdateProgress()
                verifiedApkFile = null
                showUpdateDialog = true
            }
        }

        val prefs = context.getSharedPreferences("zs3d_startup_cache", android.content.Context.MODE_PRIVATE)
        val cacheKey = "verified_ver_${BuildConfig.VERSION_CODE}"
        val cacheValid = prefs.getBoolean(cacheKey, false)
        StartupLoader.runPipeline(
            executors = mapOf(
                "init_core" to { true },
                "load_save" to {
                    LocalSaveStore(context)
                    DeviceSettingsStore(context).load()
                    true
                },
                "verify_cache" to {
                    otaManager.loadInstalledHashes()
                    true
                },
                "load_campaign" to { CampaignCatalog.allStages.size == CampaignCatalog.TOTAL_STAGES },
                "load_world" to { StageEnvironmentCatalog.all.size == StageEnvironmentCatalog.TOTAL_ENVIRONMENTS },
                "load_weapons" to { WeaponId.entries.isNotEmpty() && EquipmentId.entries.isNotEmpty() },
                "load_zombies" to { ZombieVariantCatalog.all.size == ZombieVariantCatalog.TOTAL_VARIANTS },
                "load_characters" to { CharacterPreset.entries.isNotEmpty() },
                // Never block or freeze startup waiting for network — check runs asynchronously in parallel
                "check_updates" to {
                    startupUpdateJob.isActive || startupUpdateJob.isCompleted
                },
                "finalize" to {
                    prefs.edit().putBoolean(cacheKey, true).apply()
                    true
                }
            ),
            cacheAlreadyValid = cacheValid,
            onState = { st -> startupState = st }
        )
    }

    // Periodic background-friendly foreground check (every 30 min, respects GitHub API rate limit)
    LaunchedEffect(Unit) {
        while (true) {
            delay(UpdateConfig.AUTO_CHECK_INTERVAL_MS)
            runAutoUpdateCheck(UpdateConfig.AUTO_CHECK_INTERVAL_MS)
        }
    }

    // Automatically retry update check when internet connectivity returns after being offline
    DisposableEffect(context) {
        val monitor = NetworkMonitor(context) {
            runAutoUpdateCheck(
                if (otaManager.wasLastCheckOffline()) 0L else UpdateConfig.MIN_AUTO_CHECK_COOLDOWN_MS
            )
        }
        monitor.start()
        onDispose { monitor.stop() }
    }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser != null) offlineSession = false
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    if (!startupState.completed) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            SplashLoadingScreen(
                state = startupState,
                versionName = BuildConfig.VERSION_NAME,
                isAr = true,
                onRetry = { startupAttempt += 1 }
            )
        }
        return
    }

    val user = currentUser
    val activeMandatoryUpdate = pendingUpdateResult?.isMandatoryEffective == true

    if (user == null && !offlineSession) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            AuthScreen(
                onAuthSuccess = {
                    offlineSession = false
                    currentUser = Firebase.auth.currentUser
                },
                onPlayOffline = { offlineSession = true }
            )
        }
    } else if (offlineSession && user == null) {
        key(LocalSaveStore.OFFLINE_USER_ID) {
            AuthenticatedGameShell(
                currentUserId = LocalSaveStore.OFFLINE_USER_ID,
                initialDisplayName = "الناجي المحلي",
                initialPhotoUrl = "",
                initialProviders = listOf("offline"),
                initialFacebookId = "",
                offlineMode = true,
                onLanguageActive = { isAr -> activeUiIsAr = isAr },
                onSignedOut = { offlineSession = false }
            )
        }
    } else if (user != null) {
        key(user.uid) {
            AuthenticatedGameShell(
                currentUserId = user.uid,
                initialDisplayName = user.displayName ?: "Survivor",
                initialPhotoUrl = user.photoUrl?.toString().orEmpty(),
                initialProviders = currentProviderIds(user),
                initialFacebookId = currentFacebookId(user),
                offlineMode = false,
                onSignedOut = {
                    offlineSession = false
                    currentUser = null
                },
                onLanguageActive = { isAr -> activeUiIsAr = isAr }
            )
        }
    }

    if (showUpdateDialog && pendingUpdateResult != null) {
        val avail = pendingUpdateResult!!
        val layoutDir = if (activeUiIsAr) LayoutDirection.Rtl else LayoutDirection.Ltr
        CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
            UpdateModalDialog(
                result = avail,
                currentVersionName = BuildConfig.VERSION_NAME,
                isAr = activeUiIsAr,
                phase = updatePhase,
                progress = updateProgress,
                errorMessage = updateError,
                onStartUpdate = {
                    if (downloadJob != null) return@UpdateModalDialog
                    downloadJob = scope.launch {
                        updatePhase = UpdateDialogPhase.DOWNLOADING
                        updateError = null
                        updateProgress = UpdateProgress(
                            downloadedBytes = 0L,
                            totalBytes = avail.pendingBytes,
                            phase = UpdateDialogPhase.DOWNLOADING,
                            phaseAr = "جارٍ الاتصال وبدء التنزيل...",
                            phaseEn = "Connecting and starting download..."
                        )
                        try {
                            if (avail.manifest.updateType == UpdateType.APK) {
                                when (val dl = otaManager.downloadApkForInstall(avail.manifest) { p ->
                                    updateProgress = p
                                    updatePhase = p.phase
                                }) {
                                    is ApkDownloadResult.Success -> {
                                        verifiedApkFile = dl.apkFile
                                        updateProgress = UpdateProgress(
                                            downloadedBytes = dl.totalBytes,
                                            totalBytes = dl.totalBytes,
                                            phase = UpdateDialogPhase.READY_TO_INSTALL,
                                            phaseAr = "التحديث جاهز للتثبيت!",
                                            phaseEn = "Update ready to install!"
                                        )
                                        updatePhase = UpdateDialogPhase.READY_TO_INSTALL
                                    }
                                    is ApkDownloadResult.Failure -> {
                                        updateError = if (activeUiIsAr) dl.messageAr else dl.messageEn
                                        updatePhase = UpdateDialogPhase.ERROR
                                    }
                                }
                            } else {
                                when (val applyRes = otaManager.downloadAndApplyOta(avail.manifest) { p ->
                                    updateProgress = p
                                    updatePhase = p.phase
                                }) {
                                    is OtaApplyResult.Success -> {
                                        updateProgress = UpdateProgress(
                                            downloadedBytes = applyRes.totalBytes,
                                            totalBytes = applyRes.totalBytes,
                                            phase = UpdateDialogPhase.APPLIED,
                                            phaseAr = "تم تطبيق التحديث بنجاح!",
                                            phaseEn = "Update applied successfully!"
                                        )
                                        updatePhase = UpdateDialogPhase.APPLIED
                                    }
                                    is OtaApplyResult.Failure -> {
                                        updateError = if (activeUiIsAr) applyRes.messageAr else applyRes.messageEn
                                        updatePhase = UpdateDialogPhase.ERROR
                                    }
                                }
                            }
                        } catch (_: CancellationException) {
                            updateProgress = UpdateProgress()
                            updateError = null
                            updatePhase = UpdateDialogPhase.IDLE
                        } finally {
                            downloadJob = null
                        }
                    }
                },
                onCancelDownload = {
                    downloadJob?.cancel()
                    downloadJob = null
                    updateProgress = UpdateProgress()
                    updateError = null
                    updatePhase = UpdateDialogPhase.IDLE
                },
                onInstallReadyApk = {
                    val file = verifiedApkFile
                    if (file != null && file.exists()) {
                        triggerInstallerLaunch(file)
                    } else {
                        updatePhase = UpdateDialogPhase.IDLE
                    }
                },
                onOpenInstallPermission = {
                    val opened = OtaInstallHelpers.openUnknownAppSourcesSettings(context)
                    if (!opened) {
                        updateError = if (activeUiIsAr) {
                            "تعذر فتح إعدادات السماح بالتثبيت تلقائياً — افتح الإعدادات يدوياً واسمح بتثبيت التطبيقات من Zombie Survival 3D."
                        } else {
                            "Could not open Settings automatically — enable unknown app installs for Zombie Survival 3D in Settings."
                        }
                        updatePhase = UpdateDialogPhase.ERROR
                    }
                },
                onDismiss = {
                    val busy = updatePhase == UpdateDialogPhase.DOWNLOADING || updatePhase == UpdateDialogPhase.VERIFYING
                    if (!activeMandatoryUpdate && !busy) {
                        if (updatePhase == UpdateDialogPhase.IDLE ||
                            updatePhase == UpdateDialogPhase.ERROR ||
                            updatePhase == UpdateDialogPhase.READY_TO_INSTALL ||
                            updatePhase == UpdateDialogPhase.NEEDS_INSTALL_PERMISSION
                        ) {
                            otaManager.recordDismissedVersion(avail.manifest.versionName)
                        }
                        showUpdateDialog = false
                    }
                }
            )
        }
    }

    val justUpdated = justUpdatedNoticeVersion
    if (!justUpdated.isNullOrBlank()) {
        Box(modifier = Modifier.fillMaxSize()) {
            androidx.compose.material3.Surface(
                color = androidx.compose.ui.graphics.Color(0xE60E3819),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 18.dp)
            ) {
                Text(
                    text = if (activeUiIsAr) {
                        "تم التحديث بنجاح إلى الإصدار $justUpdated — تم الحفاظ على جميع بياناتك!"
                    } else {
                        "Updated to v$justUpdated — all your data was preserved!"
                    },
                    color = androidx.compose.ui.graphics.Color(0xFFB9F6CA),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedGameShell(
    currentUserId: String,
    initialDisplayName: String,
    initialPhotoUrl: String,
    initialProviders: List<String>,
    initialFacebookId: String,
    offlineMode: Boolean,
    onLanguageActive: (Boolean) -> Unit = {},
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val vm: GameViewModel = viewModel(
        key = "$currentUserId-${if (offlineMode) "offline" else "online"}",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) { "APPLICATION_KEY missing" }
                val localStore = LocalSaveStore(app)
                val voice = TutorialVoiceController(app)
                if (offlineMode) {
                    GameViewModel(
                        playerRepo = null,
                        roomRepo = null,
                        deviceSettingsStore = DeviceSettingsStore(app),
                        localSaveStore = localStore,
                        offlineMode = true,
                        currentUserId = currentUserId,
                        initialDisplayName = initialDisplayName,
                        initialPhotoUrl = initialPhotoUrl,
                        initialProviders = initialProviders,
                        initialFacebookId = initialFacebookId,
                        voiceController = voice
                    )
                } else {
                    val dbId = app.getString(R.string.firestore_database_id)
                    val db = FirebaseFirestore.getInstance(dbId)
                    GameViewModel(
                        playerRepo = PlayerRepository(db),
                        roomRepo = OnlineRoomRepository(db),
                        deviceSettingsStore = DeviceSettingsStore(app),
                        localSaveStore = localStore,
                        offlineMode = false,
                        currentUserId = currentUserId,
                        initialDisplayName = initialDisplayName,
                        initialPhotoUrl = initialPhotoUrl,
                        initialProviders = initialProviders,
                        initialFacebookId = initialFacebookId,
                        voiceController = voice
                    )
                }
            }
        }
    )

    val profileState by vm.profileState.collectAsStateWithLifecycle()
    val controlSettings by vm.controlSettings.collectAsStateWithLifecycle()
    val activeMatch by vm.activeMatch.collectAsStateWithLifecycle()
    val hudState by vm.hudState.collectAsStateWithLifecycle()
    val onlineState by vm.onlineState.collectAsStateWithLifecycle()
    val purchaseInProgress by vm.purchaseInProgress.collectAsStateWithLifecycle()
    val toast by vm.toast.collectAsStateWithLifecycle()
    val tutorialState by vm.tutorialState.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(MainTab.HOME) }
    val aiGuidePrefs = remember(context) { AiGuidePrefsStore(context) }
    var aiGuideSettings by remember { mutableStateOf(aiGuidePrefs.load()) }
    var aiGuideOpen by remember { mutableStateOf(false) }
    val aiGuideVoice = remember(context) { AiGuideVoiceController(context) }
    DisposableEffect(aiGuideVoice) {
        onDispose { aiGuideVoice.release() }
    }

    val loadedProfile = (profileState as? UiState.Success)?.data
    val lang = loadedProfile?.languageEnum() ?: AppLanguage.AR
    val isAr = lang == AppLanguage.AR
    LaunchedEffect(isAr) { onLanguageActive(isAr) }
    val layoutDir = if (isAr) LayoutDirection.Rtl else LayoutDirection.Ltr
    val liveAiContext = remember(loadedProfile, hudState, activeMatch, offlineMode, tutorialState.currentStepIndex, tutorialState.active) {
        AiGuideLiveContext.fromGameState(
            profile = loadedProfile,
            hud = if (activeMatch != null) hudState else null,
            offlineMode = offlineMode,
            tutorialStep = if (tutorialState.active) tutorialState.currentStep else null
        )
    }

    CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
        if (activeMatch != null) {
            GameHudScreen(
                simulation = vm.simulation,
                hud = hudState,
                settings = controlSettings,
                language = lang,
                soundEnabled = loadedProfile?.soundEnabled ?: true,
                vibrationEnabled = loadedProfile?.vibrationEnabled ?: true,
                onToggleSound = vm::toggleSound,
                onUpdateGraphicsTier = vm::updateGraphicsTier,
                onUpdatePerformanceMode = vm::updatePerformanceMode,
                onUpdateCameraSensitivity = vm::updateCameraSensitivity,
                onUpdateButtonOffset = vm::updateHudButtonOffset,
                onUpdateButtonStyle = vm::updateHudButtonStyle,
                onResetSingleButton = vm::resetSingleHudButton,
                onUpdateButtonScale = vm::updateButtonScale,
                onResetHudLayout = vm::resetHudLayout,
                onSendHealGift = vm::sendAllyHealGift,
                onSendAmmoGift = vm::sendAllyAmmoGift,
                onHudTick = vm::onHudTick,
                onTogglePause = vm::togglePause,
                onExitMatch = vm::exitMatch,
                tutorialState = tutorialState,
                onTutorialNext = { vm.advanceTutorialStep() },
                onTutorialSkip = vm::skipTutorial,
                onTutorialToggleVoice = vm::toggleTutorialVoice,
                onTutorialSpeak = vm::speakCurrentTutorialStep,
                onTutorialBagOpened = vm::onTutorialInMatchBagOpened,
                onTutorialCta = { step ->
                    vm.exitMatch()
                    when (step.context) {
                        TutorialContext.INVENTORY -> {
                            currentTab = MainTab.INVENTORY
                            vm.onTutorialTabVisited("INVENTORY")
                        }
                        TutorialContext.SHOP -> {
                            currentTab = MainTab.SHOP
                            vm.onTutorialTabVisited("SHOP")
                        }
                        TutorialContext.ONLINE -> {
                            currentTab = MainTab.ONLINE
                            vm.onTutorialTabVisited("ONLINE")
                        }
                        else -> currentTab = MainTab.HOME
                    }
                },
                onOpenAiGuide = { aiGuideOpen = true }
            )
            if (aiGuideOpen) {
                AiGuideDrawerDialog(
                    liveContext = liveAiContext,
                    gameIsAr = isAr,
                    settings = aiGuideSettings,
                    onUpdateSettings = { updated ->
                        aiGuideSettings = updated
                        aiGuidePrefs.save(updated)
                    },
                    voiceController = aiGuideVoice,
                    onDismiss = { aiGuideOpen = false }
                )
            }
            return@CompositionLocalProvider
        }

        if (!offlineMode && loadedProfile != null && loadedProfile.needsFirstTimeProfileSetup()) {
            ProfileSetupScreen(
                profile = loadedProfile,
                language = lang,
                onCompleteSetup = vm::completeProfileSetup
            )
            return@CompositionLocalProvider
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianNight)
                .displayCutoutPadding()
        ) {
            val isAr = lang == AppLanguage.AR
            NavigationRail(
                containerColor = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxHeight(),
                windowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0)
            ) {
                val items = listOf(
                    Triple(MainTab.HOME, Icons.Default.Home, if (isAr) "الرئيسية" else "Home"),
                    Triple(MainTab.STAGES, Icons.Default.Map, if (isAr) "المراحل" else "Stages"),
                    Triple(MainTab.SHOP, Icons.Default.Storefront, if (isAr) "المتجر" else "Shop"),
                    Triple(MainTab.INVENTORY, Icons.Default.Backpack, if (isAr) "الحقيبة" else "Bag"),
                    Triple(MainTab.ONLINE, Icons.Default.Groups, if (isAr) "أونلاين" else "Online"),
                    Triple(MainTab.SETTINGS, Icons.Default.Settings, if (isAr) "إعدادات" else "More")
                )
                androidx.compose.foundation.layout.Spacer(modifier = Modifier.weight(1f))
                items.forEach { (tab, icon, label) ->
                    NavigationRailItem(
                        selected = currentTab == tab,
                        onClick = {
                            currentTab = tab
                            vm.onTutorialTabVisited(tab.name)
                        },
                        icon = { Icon(icon, contentDescription = label) },
                        label = { Text(label, maxLines = 1, style = MaterialTheme.typography.labelSmall) },
                        alwaysShowLabel = false
                    )
                }
                androidx.compose.foundation.layout.Spacer(modifier = Modifier.weight(1f))
            }

            Scaffold(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                containerColor = ObsidianNight
            ) { innerPadding ->
                Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    when (val s = profileState) {
                        is UiState.Loading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                        is UiState.Error -> Text(
                            text = s.message,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.align(Alignment.Center)
                        )
                        is UiState.Success -> {
                            val p = s.data
                            when (currentTab) {
                                MainTab.HOME -> HomeScreen(
                                    profile = p,
                                    canClaimDaily = vm.canClaimDaily(),
                                    offlineMode = offlineMode,
                                    animatedBgEnabled = controlSettings.homeAnimatedBgEnabled,
                                    graphicsTier = controlSettings.graphicsTier,
                                    onClaimDaily = vm::claimDailyReward,
                                    onPlayCurrentStage = { vm.launchStage(p.highestStage.toInt()) },
                                    onNavigateTab = { currentTab = it }
                                )
                                MainTab.STAGES -> CharacterAndStagesScreen(
                                    profile = p,
                                    onSelectCharacter = vm::selectCharacter,
                                    onStartStage = { st -> vm.launchStage(st) }
                                )
                                MainTab.SHOP -> ShopAndUpgradeScreen(
                                    profile = p,
                                    onBuyWeapon = vm::buyWeapon,
                                    onEquipWeapon = vm::equipWeapon,
                                    onUpgradeStat = vm::upgradeWeaponStat,
                                    onBuyBackpack = vm::buyBackpack,
                                    onBuyMedkit = vm::buyMedkit,
                                    onBuyGrenade = vm::buyGrenade,
                                    onBuyAmmo = vm::buyAmmoBundle,
                                    onSellGem = vm::sellGem,
                                    onSellTreasure = vm::sellTreasure,
                                    onBuyEquipment = vm::buyEquipment,
                                    onEquipEquipment = vm::equipEquipment,
                                    purchaseInProgress = purchaseInProgress,
                                    onRestorePurchases = vm::restorePurchasesFromServer
                                )
                                MainTab.INVENTORY -> InventoryAndCraftScreen(
                                    profile = p,
                                    onCraft = vm::craft,
                                    onEquipWeaponInSlot = vm::equipWeaponInSlot,
                                    onSwapWeaponSlot = vm::swapActiveWeaponSlot,
                                    onSwapEquippedSlots = vm::swapEquippedSlots,
                                    onMoveWeaponInBag = vm::moveWeaponInBag,
                                    onDropAmmo = vm::dropAmmo,
                                    onSplitAmmo = { w, q -> vm.splitAmmo(w, q) },
                                    onSplitGrenades = { q -> vm.splitGrenades(q) },
                                    onDiscardItem = vm::discardItem,
                                    onEquipEquipment = vm::equipEquipment,
                                    onUseFood = vm::consumeFoodFromBag,
                                    onUseWater = vm::consumeWaterFromBag,
                                    onUseMedkit = vm::useMedkitFromBag,
                                    onBuyBackpack = vm::buyBackpack,
                                    onSortWeapons = vm::sortWeaponsInBag
                                )
                                MainTab.ONLINE -> OnlineScreen(
                                    profile = p,
                                    onlineState = onlineState,
                                    currentUserId = currentUserId,
                                    offlineMode = offlineMode,
                                    onCreateRoom = vm::createOnlineRoom,
                                    onJoinRoom = vm::joinOnlineRoom,
                                    onLeaveRoom = vm::leaveOnlineRoom,
                                    onStartRoom = vm::startOnlineRoom,
                                    onSendHealGift = vm::sendAllyHealGift,
                                    onSendAmmoGift = vm::sendAllyAmmoGift,
                                    onConnectServer = vm::connectGameServer,
                                    onDisconnectServer = vm::disconnectGameServer,
                                    onSelectRegion = vm::selectServerRegion,
                                    onAddFriendCode = vm::addFriendByCode,
                                    onSendFriendRequest = vm::sendFriendRequestByPlayerId,
                                    onSearchPlayers = vm::searchPlayers,
                                    onClearPlayerSearch = vm::clearPlayerSearch,
                                    onAcceptFriendRequest = vm::acceptFriendRequest,
                                    onRejectFriendRequest = vm::rejectFriendRequest,
                                    onRemoveFriend = vm::removeFriend,
                                    onInviteFriend = vm::inviteFriendToRoom,
                                    onRespondInvite = vm::respondRoomInvite,
                                    onMatchmake = vm::requestMatchmake,
                                    onJoinInviteCode = { code -> vm.joinServerByInviteCode(code) },
                                    onSetSquadReady = vm::setSquadReady,
                                    onKickMember = vm::kickSquadMember,
                                    onTransferLeader = vm::transferSquadLeader,
                                    onStartServerRoom = vm::startServerRoom,
                                    onLeaveServerRoom = vm::leaveServerRoom,
                                    onCreateServerRoom = vm::createServerRoom,
                                    onSwitchTeam = vm::switchSquadTeam,
                                    onRefreshPublicRooms = vm::refreshPublicRooms,
                                    onJoinPublicRoom = vm::joinPublicRoom,
                                    onCreateAdvancedServerRoom = vm::createAdvancedServerRoom
                                )
                                MainTab.SETTINGS -> SettingsAndAchievementsScreen(
                                    profile = p,
                                    capabilities = vm.deviceCapabilities,
                                    settings = controlSettings,
                                    onGraphicsTierChanged = vm::updateGraphicsTier,
                                    onTargetFpsChanged = vm::updateTargetFps,
                                    onPerformanceModeChanged = vm::updatePerformanceMode,
                                    onApplyRecommended = vm::applyRecommendedPreset,
                                    onCameraSensitivityChanged = vm::updateCameraSensitivity,
                                    onMoveSpeedChanged = vm::updateMoveSpeedScale,
                                    onButtonScaleChanged = vm::updateButtonScale,
                                    onResetHudLayout = vm::resetHudLayout,
                                    onShadowQualityChanged = vm::updateShadowQuality,
                                    onTextureQualityChanged = vm::updateTextureQuality,
                                    onDrawDistanceChanged = vm::updateDrawDistanceScale,
                                    onFxQualityChanged = vm::updateFxQualityScale,
                                    onLightingQualityChanged = vm::updateLightingQuality,
                                    onCustomGraphicsChanged = vm::updateCustomGraphicsEnabled,
                                    onRenderScaleChanged = vm::updateRenderScaleOverride,
                                    onAoChanged = vm::updateAoEnabled,
                                    onAntiAliasingChanged = vm::updateAntiAliasingEnabled,
                                    onLodScaleChanged = vm::updateLodScale,
                                    onFogQualityChanged = vm::updateFogQuality,
                                    onResetGraphicsDefaults = vm::resetGraphicsDefaults,
                                    onToggleSound = vm::toggleSound,
                                    onToggleVibration = vm::toggleVibration,
                                    onHomeAnimatedBgChanged = vm::updateHomeAnimatedBgEnabled,
                                    onAudioVolumesChanged = vm::updateAudioVolumes,
                                    onWeatherSettingsChanged = vm::updateWeatherSettings,
                                    onLanguageChanged = vm::setLanguage,
                                    onFacebookLinked = { fbToken ->
                                        val u = Firebase.auth.currentUser
                                        if (u != null) {
                                            vm.syncLinkedAccount(
                                                displayName = u.displayName ?: p.displayName,
                                                photoUrl = u.photoUrl?.toString().orEmpty(),
                                                providers = currentProviderIds(u),
                                                facebookId = currentFacebookId(u),
                                                fbAccessToken = fbToken,
                                                linkedProviderLabel = "Facebook"
                                            )
                                        }
                                    },
                                    onAppleLinked = {
                                        val u = Firebase.auth.currentUser
                                        if (u != null) {
                                            vm.syncLinkedAccount(
                                                displayName = u.displayName ?: p.displayName,
                                                photoUrl = u.photoUrl?.toString().orEmpty(),
                                                providers = currentProviderIds(u),
                                                facebookId = currentFacebookId(u),
                                                fbAccessToken = "",
                                                linkedProviderLabel = "Apple"
                                            )
                                        }
                                    },
                                    offlineMode = offlineMode,
                                    serverConnected = onlineState.serverState.connected,
                                    activeLinkCode = onlineState.serverState.activeLinkCode,
                                    linkCodeError = onlineState.serverState.linkCodeError,
                                    onCreateLinkCode = vm::createAccountLinkCode,
                                    onRedeemLinkCode = vm::redeemAccountLinkCode,
                                    onMigrateGuest = vm::migrateGuestLocalProgress,
                                    onReplayTutorial = {
                                        currentTab = MainTab.HOME
                                        vm.replayTutorial()
                                    },
                                    onSignOut = {
                                        if (offlineMode) onSignedOut()
                                        else signOutUser(credentialManager, scope, onSignedOut)
                                    }
                                )
                            }
                        }
                    }
                    // Spotlight pointer & non-intrusive AI Guide card during active tutorial ONLY
                    if (tutorialState.active && !tutorialState.welcomeVisible && !tutorialState.completionVisible) {
                        val step = tutorialState.currentStep
                        val pointerLabel = when (step.highlightTag) {
                            "tab_shop" -> if (isAr) "افتح المتجر" else "Open Shop"
                            "tab_online" -> if (isAr) "افتح الأونلاين" else "Open Online"
                            "hud_bag_button" -> if (isAr) "افتح الحقيبة" else "Open Bag"
                            else -> null
                        }
                        if (pointerLabel != null) {
                            TutorialSpotlightPointer(
                                label = pointerLabel,
                                arrowDown = false,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(top = 12.dp, start = 12.dp)
                            )
                        }
                        TutorialGuideCard(
                            state = tutorialState,
                            isAr = isAr,
                            compactMode = false,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(12.dp),
                            onNext = { vm.advanceTutorialStep() },
                            onSkip = vm::skipTutorial,
                            onToggleVoice = vm::toggleTutorialVoice,
                            onSpeakCurrent = vm::speakCurrentTutorialStep,
                            onCtaAction = { activeStep ->
                                when (activeStep.context) {
                                    TutorialContext.HOME, TutorialContext.IN_GAME -> {
                                        val st = loadedProfile?.highestStage?.toInt() ?: 1
                                        vm.launchStage(st)
                                    }
                                    TutorialContext.INVENTORY -> {
                                        currentTab = MainTab.INVENTORY
                                        vm.onTutorialTabVisited("INVENTORY")
                                    }
                                    TutorialContext.SHOP -> {
                                        currentTab = MainTab.SHOP
                                        vm.onTutorialTabVisited("SHOP")
                                    }
                                    TutorialContext.ONLINE -> {
                                        currentTab = MainTab.ONLINE
                                        vm.onTutorialTabVisited("ONLINE")
                                    }
                                    TutorialContext.SETTINGS -> currentTab = MainTab.SETTINGS
                                }
                            }
                        )
                    }

                    if (aiGuideSettings.showFloatingOrb &&
                        !tutorialState.active &&
                        !tutorialState.welcomeVisible &&
                        !tutorialState.completionVisible
                    ) {
                        AiGuideFloatingButton(
                            hasUrgentAlert = liveAiContext.hasUrgentAlert,
                            isAr = isAr,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 14.dp, bottom = 14.dp),
                            onClick = { aiGuideOpen = true }
                        )
                    }

                    SurvivalFeedbackHost(
                        toast = toast,
                        language = lang,
                        onDismiss = vm::dismissToast,
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }
        }

        if (aiGuideOpen) {
            AiGuideDrawerDialog(
                liveContext = liveAiContext,
                gameIsAr = isAr,
                settings = aiGuideSettings,
                onUpdateSettings = { updated ->
                    aiGuideSettings = updated
                    aiGuidePrefs.save(updated)
                },
                voiceController = aiGuideVoice,
                onDismiss = { aiGuideOpen = false }
            )
        }

        if (tutorialState.welcomeVisible) {
            TutorialWelcomeOverlay(
                isAr = isAr,
                onStart = vm::startTutorialFromWelcome,
                onSkip = vm::skipTutorial,
                onToggleLanguage = {
                    vm.setLanguage(if (isAr) AppLanguage.EN else AppLanguage.AR)
                }
            )
        }
        if (tutorialState.completionVisible) {
            TutorialCompletionDialog(
                isAr = isAr,
                rewardGranted = tutorialState.completionGrantedReward,
                isReplay = tutorialState.isReplayMode,
                onDismiss = vm::dismissTutorialCompletion
            )
        }
    }
}
