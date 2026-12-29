package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.GameServerClient
import com.example.data.LocalSaveStore
import com.example.data.OnlineRoomRepository
import com.example.data.PlayerRepository
import com.example.data.ServerInventorySnapshot
import com.example.data.TutorialVoiceController
import com.example.data.generateStablePlayerId
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import com.example.engine.GameSimulation
import com.example.engine.HudSnapshot
import com.example.engine.SimMatchSummary
import com.example.engine.SoundEngine
import com.example.game.inventory.InventoryManager
import com.example.game.inventory.InventoryResult
import com.example.game.model.AppLanguage
import com.example.game.model.BackpackTier
import com.example.game.model.CampaignCatalog
import com.example.game.model.CharacterPreset
import com.example.game.model.ControlAndGraphicsSettings
import com.example.game.model.CraftRecipeId
import com.example.game.tutorial.TutorialActionType
import com.example.game.tutorial.TutorialCatalog
import com.example.game.tutorial.TutorialPersistence
import com.example.game.tutorial.TutorialProgressState
import com.example.game.tutorial.TutorialRewards
import com.example.game.tutorial.TutorialStepDef
import com.example.game.model.DeviceCapabilities
import com.example.game.model.DeviceSettingsStore
import com.example.game.model.EquipmentCategory
import com.example.game.model.EquipmentId
import com.example.game.model.GameCatalog
import com.example.game.model.GraphicsQuality
import com.example.game.model.GraphicsTier
import com.example.game.model.HudButtonOffset
import com.example.game.model.HudControlId
import com.example.game.model.OnlineRoom
import com.example.game.model.PlayerProfile
import com.example.game.model.RoomPlayerState
import com.example.game.model.SurvivorGender
import com.example.game.model.TreasureId
import com.example.game.model.UpgradeStat
import com.example.game.model.WeaponId
import com.example.game.model.ZoneId
import com.example.ui.components.classifyFeedbackToast
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class GameViewModel(
    private val playerRepo: PlayerRepository?,
    private val roomRepo: OnlineRoomRepository?,
    private val deviceSettingsStore: DeviceSettingsStore,
    private val localSaveStore: LocalSaveStore? = null,
    val offlineMode: Boolean = false,
    val currentUserId: String,
    initialDisplayName: String,
    initialPhotoUrl: String = "",
    initialProviders: List<String> = emptyList(),
    initialFacebookId: String = "",
    private val voiceController: TutorialVoiceController? = null
) : ViewModel() {

    val deviceCapabilities: DeviceCapabilities = deviceSettingsStore.capabilities
    private val _controlSettings = MutableStateFlow(deviceSettingsStore.load())
    val controlSettings: StateFlow<ControlAndGraphicsSettings> = _controlSettings.asStateFlow()

    val soundEngine = SoundEngine().apply {
        val cs = _controlSettings.value
        sfxVolume = cs.sfxVolume
        ambientVolume = cs.ambientVolume
        voiceAiVolume = cs.voiceAiVolume
    }
    val simulation = GameSimulation(
        soundEngine = soundEngine,
        onSummaryReady = { summary -> handleMatchSummary(summary) }
    ).apply {
        applyDeviceSettings(_controlSettings.value)
    }

    private val _hudState = MutableStateFlow(HudSnapshot())
    val hudState: StateFlow<HudSnapshot> = _hudState.asStateFlow()

    private val _activeMatch = MutableStateFlow<ActiveMatchConfig?>(null)
    val activeMatch: StateFlow<ActiveMatchConfig?> = _activeMatch.asStateFlow()

    private val _toast = MutableStateFlow<GameFeedbackToast?>(null)
    val toast: StateFlow<GameFeedbackToast?> = _toast.asStateFlow()

    private val _onlineState = MutableStateFlow(OnlineLobbyState())
    val onlineState: StateFlow<OnlineLobbyState> = _onlineState.asStateFlow()

    private val _tutorialState = MutableStateFlow(TutorialProgressState())
    val tutorialState: StateFlow<TutorialProgressState> = _tutorialState.asStateFlow()
    private var tutMatchStartKills: Int = 0
    private var tutMatchStartLootCount: Int = 0
    private var tutInitialInitialized: Boolean = false

    private val purchaseLock = Any()
    private val inFlightPurchaseKeys = mutableSetOf<String>()
    private val inFlightTxIds = ConcurrentHashMap<String, String>()
    private val _purchaseInProgress = MutableStateFlow(false)
    val purchaseInProgress: StateFlow<Boolean> = _purchaseInProgress.asStateFlow()
    @Volatile private var initialServerSyncSent = false
    @Volatile private var localMutationSeq: Long = localSaveStore?.getLocalRevision(currentUserId) ?: 0L
    @Volatile private var lastSyncedSeq: Long = localMutationSeq

    val gameServerClient = GameServerClient(
        onGiftReceived = { kind, amount ->
            if (kind == "AMMO") simulation.applyIncomingAmmo(amount)
            else simulation.applyIncomingHeal(amount)
        },
        onPvpDamage = { dmg -> simulation.applyIncomingPvpDamage(dmg) },
        onInventoryRestored = { snap -> handleServerInventoryRestored(snap) },
        onPurchaseConfirmed = { txId, snap, duplicate -> handleServerPurchaseConfirmed(txId, snap, duplicate) },
        onPurchaseRejected = { txId, reason -> handleServerPurchaseRejected(txId, reason) },
        onAccountLinkSuccess = { snap -> handleAccountLinkSuccess(snap) }
    )

    private var activeRoomJob: Job? = null
    private var roomSyncJob: Job? = null
    private var lastProcessedEventIds = mutableSetOf<String>()
    @Volatile
    private var latestProfile: PlayerProfile = (localSaveStore?.load(currentUserId) ?: PlayerProfile(
        userId = currentUserId,
        playerId = generateStablePlayerId(currentUserId),
        displayName = initialDisplayName,
        photoUrl = initialPhotoUrl,
        facebookId = initialFacebookId,
        authProviders = initialProviders
    )).let { loaded ->
        if (loaded.playerId.isBlank()) loaded.copy(playerId = generateStablePlayerId(currentUserId)) else loaded
    }

    private val _offlineProfileState = MutableStateFlow<UiState<PlayerProfile>>(UiState.Success(latestProfile))

    val profileState: StateFlow<UiState<PlayerProfile>> = if (offlineMode || playerRepo == null) {
        _offlineProfileState.asStateFlow()
    } else {
        combine(
            playerRepo.observeProfile(currentUserId)
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    Log.w(TAG, "Profile observe error (falling back to local save)", fsError ?: error)
                    emit(null)
                },
            _offlineProfileState
        ) { cloudProf, localState ->
            val localProf = (localState as? UiState.Success)?.data ?: latestProfile
            if (cloudProf != null) {
                val pending = localSaveStore?.hasUnsyncedRevision(currentUserId) == true ||
                    localMutationSeq > lastSyncedSeq
                val inFlight = hasInFlightPurchases()
                val resolved = if (pending || inFlight) {
                    LocalSaveStore.mergeOfflineAndCloud(localProf, cloudProf, preferLocalBalances = true)
                } else {
                    LocalSaveStore.mergeOfflineAndCloud(localProf, cloudProf, preferLocalBalances = false, authoritativeCloud = true)
                }
                latestProfile = resolved
                localSaveStore?.save(resolved, pendingSync = pending || inFlight)
                soundEngine.enabled = resolved.soundEnabled
                UiState.Success(resolved)
            } else {
                soundEngine.enabled = localProf.soundEnabled
                UiState.Success(localProf)
            }
        }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Success(latestProfile)
            )
    }

    init {
        simulation.onPvpHit = { targetUid, damage ->
            val room = _onlineState.value.activeRoom
            if (room != null && room.mode == "PVP" && roomRepo != null) {
                viewModelScope.launch {
                    roomRepo.sendRoomEvent(room, "PVP_HIT", targetUid, damage)
                }
            }
        }
        if (offlineMode || playerRepo == null) {
            localSaveStore?.save(latestProfile, pendingSync = true)
            soundEngine.enabled = latestProfile.soundEnabled
            _onlineState.update {
                it.copy(connected = false, error = "وضع اللعب الفردي بدون إنترنت (Solo Offline)")
            }
            initTutorialState(latestProfile)
        } else {
            autoConnectGameServer()
            val initialConnectSnapshot = Triple(latestProfile.displayName, latestProfile.selectedCharacter, latestProfile.photoUrl)
            viewModelScope.launch {
                val res = playerRepo.ensureProfile(
                    userId = currentUserId,
                    defaultName = initialDisplayName,
                    defaultPhotoUrl = initialPhotoUrl,
                    providers = initialProviders,
                    facebookId = initialFacebookId
                )
                res.onSuccess { cloud ->
                    val localPending = localSaveStore?.takeIf { it.hasUnsyncedRevision(currentUserId) }?.load(currentUserId)
                    if (localPending != null) {
                        val merged = LocalSaveStore.mergeOfflineAndCloud(localPending, cloud, preferLocalBalances = true)
                        latestProfile = merged
                        localSaveStore.save(merged, pendingSync = true)
                        _offlineProfileState.value = UiState.Success(merged)
                        val rev = localSaveStore.getLocalRevision(currentUserId)
                        playerRepo.updateProfile(merged).onSuccess {
                            if (rev >= localMutationSeq && !hasInFlightPurchases()) {
                                lastSyncedSeq = maxOf(lastSyncedSeq, rev)
                                localSaveStore.markSyncedIfRevision(currentUserId, rev)
                            }
                        }
                    } else {
                        val inFlight = hasInFlightPurchases() || localMutationSeq > lastSyncedSeq
                        val merged = LocalSaveStore.mergeOfflineAndCloud(
                            local = latestProfile,
                            cloud = cloud,
                            preferLocalBalances = inFlight,
                            authoritativeCloud = !inFlight
                        )
                        latestProfile = merged
                        localSaveStore?.save(merged, pendingSync = inFlight)
                        _offlineProfileState.value = UiState.Success(merged)
                    }
                    if (gameServerClient.state.value.connected) {
                        gameServerClient.syncInventory(latestProfile, initialSeed = true)
                    }
                    val updatedSnapshot = Triple(latestProfile.displayName, latestProfile.selectedCharacter, latestProfile.photoUrl)
                    val curState = gameServerClient.state.value
                    if (updatedSnapshot != initialConnectSnapshot && !curState.connected && !curState.connecting) {
                        autoConnectGameServer()
                    }
                    initTutorialState(latestProfile)
                }.onFailure {
                    emitToast("تعذر مزامنة الملف السحابي — يعمل بالحفظ المحلي مؤقتاً", isError = true)
                    initTutorialState(latestProfile)
                }
            }
            observeWaitingRooms()
        }
        viewModelScope.launch {
            var wasConnected = false
            var lastLinkErr: String? = null
            gameServerClient.state.collect { s ->
                _onlineState.update { it.copy(serverState = s) }
                if (wasConnected && !s.connected && hasInFlightPurchases()) {
                    releaseAllPurchaseLocks()
                    emitToast(
                        msg = if (ar()) "انقطع الاتصال أثناء العملية — تم الحفظ محلياً مؤقتاً" else "Disconnected during action — saved locally",
                        isError = true,
                        title = if (ar()) "تعذر الاتصال بالخادم" else "Server Disconnected",
                        severity = FeedbackSeverity.WARNING,
                        onRetry = { autoConnectGameServer() }
                    )
                }
                if (s.linkCodeError != null && s.linkCodeError != lastLinkErr) {
                    emitToast(
                        msg = formatLinkCodeError(s.linkCodeError),
                        isError = true,
                        title = if (ar()) "تعذر ربط الحساب" else "Account Link Failed",
                        severity = FeedbackSeverity.ERROR
                    )
                }
                lastLinkErr = s.linkCodeError
                wasConnected = s.connected
            }
        }
    }

    private fun observeWaitingRooms() {
        val repo = roomRepo ?: return
        viewModelScope.launch {
            repo.observeWaitingRooms()
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    _onlineState.update {
                        it.copy(
                            connected = false,
                            error = (fsError ?: error).localizedMessage ?: "Offline"
                        )
                    }
                }
                .collect { list ->
                    _onlineState.update { it.copy(connected = true, waitingRooms = list, error = null) }
                }
        }
    }

    fun onHudTick(snap: HudSnapshot) {
        _hudState.value = snap
        evaluateTutorialHudTelemetry(snap)
    }

    // --- Interactive Onboarding Tutorial & Smart AI Guide ---
    private fun initTutorialState(
        profile: PlayerProfile,
        serverStep: Int = 0,
        serverCompleted: Boolean = false,
        serverSkipped: Boolean = false,
        serverRewardClaimed: Boolean = false
    ) {
        val localTut = localSaveStore?.loadTutorialState(currentUserId) ?: _tutorialState.value
        val merged = TutorialPersistence.mergeState(
            local = localTut,
            cloudOpLog = profile.operationLog,
            serverStep = serverStep,
            serverCompleted = serverCompleted,
            serverSkipped = serverSkipped,
            serverRewardClaimed = serverRewardClaimed
        )
        voiceController?.setMuted(!merged.voiceEnabled)
        if (!tutInitialInitialized) {
            tutInitialInitialized = true
            if (TutorialPersistence.shouldAutoStart(profile, merged)) {
                val showWelcome = merged.currentStepIndex == 0
                val ready = merged.copy(
                    active = true,
                    welcomeVisible = showWelcome,
                    isReplayMode = false
                )
                _tutorialState.value = ready
                syncSimTutorialTarget(ready)
                if (!showWelcome) speakCurrentTutorialStep()
                return
            }
        }
        _tutorialState.value = merged
        syncSimTutorialTarget(merged)
        localSaveStore?.saveTutorialState(currentUserId, merged)
    }

    private fun syncSimTutorialTarget(state: TutorialProgressState) {
        simulation.tutorialTargetKindName = if (state.active && !state.welcomeVisible && !state.completionVisible) {
            state.currentStep.navKind?.name.orEmpty()
        } else {
            ""
        }
    }

    private fun persistTutorialMarker(state: TutorialProgressState) {
        localSaveStore?.saveTutorialState(currentUserId, state)
        val updatedLog = TutorialPersistence.applyMarkersToOperationLog(
            existingLog = latestProfile.operationLog,
            stepIndex = state.currentStepIndex,
            completed = state.completed,
            skipped = state.skipped,
            rewardClaimed = state.rewardClaimed
        )
        if (updatedLog != latestProfile.operationLog) {
            val updated = latestProfile.copy(operationLog = updatedLog)
            latestProfile = updated
            localSaveStore?.save(updated, pendingSync = true)
            _offlineProfileState.value = UiState.Success(updated)
            if (!offlineMode && playerRepo != null) {
                viewModelScope.launch { playerRepo.updateProfile(updated) }
            }
        }
        if (gameServerClient.state.value.connected) {
            gameServerClient.updateTutorialProgress(
                step = state.currentStepIndex,
                completed = state.completed,
                skipped = state.skipped
            )
        }
    }

    fun startTutorialFromWelcome() {
        val next = _tutorialState.value.copy(
            active = true,
            welcomeVisible = false,
            currentStepProgress = 0f,
            currentStepReady = true // step 0 is intro overview
        )
        _tutorialState.value = next
        syncSimTutorialTarget(next)
        persistTutorialMarker(next)
        speakCurrentTutorialStep()
    }

    fun skipTutorial() {
        voiceController?.stop()
        val cur = _tutorialState.value
        val next = cur.copy(
            active = false,
            welcomeVisible = false,
            completionVisible = false,
            skipped = true,
            isReplayMode = false,
            currentStepProgress = 0f,
            currentStepReady = false
        )
        _tutorialState.value = next
        simulation.tutorialTargetKindName = ""
        if (!cur.isReplayMode) {
            persistTutorialMarker(next)
        }
    }

    fun replayTutorial() {
        val cur = _tutorialState.value
        val next = cur.copy(
            active = true,
            welcomeVisible = true,
            completionVisible = false,
            completionGrantedReward = false,
            currentStepIndex = 0,
            isReplayMode = true,
            currentStepProgress = 0f,
            currentStepReady = true
        )
        _tutorialState.value = next
        syncSimTutorialTarget(next)
    }

    fun dismissTutorialCompletion() {
        voiceController?.stop()
        val next = _tutorialState.value.copy(
            completionVisible = false,
            active = false,
            isReplayMode = false
        )
        _tutorialState.value = next
        simulation.tutorialTargetKindName = ""
    }

    fun toggleTutorialVoice() {
        val nextEnabled = !_tutorialState.value.voiceEnabled
        val next = _tutorialState.value.copy(voiceEnabled = nextEnabled)
        _tutorialState.value = next
        voiceController?.setMuted(!nextEnabled)
        localSaveStore?.saveTutorialState(currentUserId, next)
        if (nextEnabled) speakCurrentTutorialStep()
    }

    fun speakCurrentTutorialStep() {
        val s = _tutorialState.value
        if (!s.voiceEnabled || !s.active || s.welcomeVisible || s.completionVisible) return
        val step = s.currentStep
        voiceController?.speak(if (ar()) step.voiceAr else step.voiceEn, isAr = ar())
    }

    fun advanceTutorialStep(forceSkipCheck: Boolean = false) {
        val cur = _tutorialState.value
        if (!cur.active) return
        val step = cur.currentStep
        if (!forceSkipCheck && !cur.currentStepReady && step.index != 0 && step.index != TutorialCatalog.steps.lastIndex) {
            return
        }
        val nextIdx = cur.currentStepIndex + 1
        if (nextIdx >= TutorialCatalog.totalSteps) {
            completeTutorial()
            return
        }
        val next = cur.copy(
            currentStepIndex = nextIdx,
            currentStepProgress = 0f,
            currentStepReady = nextIdx == 0
        )
        _tutorialState.value = next
        syncSimTutorialTarget(next)
        if (!cur.isReplayMode) persistTutorialMarker(next)
        tutMatchStartKills = _hudState.value.kills
        tutMatchStartLootCount = _hudState.value.scrapSession + _hudState.value.gunpowderSession +
            _hudState.value.herbsSession + _hudState.value.electronicsSession
        speakCurrentTutorialStep()
    }

    private fun completeTutorial() {
        voiceController?.stop()
        val cur = _tutorialState.value
        val canGrantReward = !cur.isReplayMode && !cur.rewardClaimed &&
            !TutorialPersistence.hasRewardMarker(latestProfile.operationLog)
        var grantedNow = false
        var updatedProfile = latestProfile
        if (canGrantReward) {
            grantedNow = true
            val nextLog = TutorialPersistence.applyMarkersToOperationLog(
                existingLog = updatedProfile.operationLog,
                stepIndex = TutorialCatalog.steps.lastIndex,
                completed = true,
                skipped = false,
                rewardClaimed = true
            )
            updatedProfile = updatedProfile.copy(
                cash = updatedProfile.cash + TutorialRewards.REWARD_CASH,
                gems = updatedProfile.gems + TutorialRewards.REWARD_GEMS,
                operationLog = nextLog
            )
            latestProfile = updatedProfile
            localSaveStore?.save(updatedProfile, pendingSync = true)
            _offlineProfileState.value = UiState.Success(updatedProfile)
            if (!offlineMode && playerRepo != null) {
                viewModelScope.launch { playerRepo.updateProfile(updatedProfile) }
            }
            if (gameServerClient.state.value.connected) {
                val txId = "tut_reward_${UUID.randomUUID().toString().take(12)}"
                gameServerClient.claimTutorialReward(txId)
            }
        }
        val finished = cur.copy(
            active = false,
            welcomeVisible = false,
            completionVisible = true,
            completionGrantedReward = grantedNow,
            completed = true,
            rewardClaimed = cur.rewardClaimed || grantedNow,
            isReplayMode = false,
            currentStepProgress = 1f,
            currentStepReady = true
        )
        _tutorialState.value = finished
        simulation.tutorialTargetKindName = ""
        if (!cur.isReplayMode) {
            localSaveStore?.saveTutorialState(currentUserId, finished)
            if (!grantedNow) persistTutorialMarker(finished)
        }
    }

    fun onTutorialTabVisited(tabName: String) {
        val cur = _tutorialState.value
        if (!cur.active || cur.welcomeVisible || cur.completionVisible) return
        val step = cur.currentStep
        val matches = when (step.actionType) {
            TutorialActionType.OPEN_BACKPACK -> tabName == "INVENTORY"
            TutorialActionType.OPEN_SHOP -> tabName == "SHOP"
            TutorialActionType.OPEN_ONLINE -> tabName == "ONLINE"
            else -> false
        }
        if (matches && !cur.currentStepReady) {
            _tutorialState.value = cur.copy(currentStepProgress = 1f, currentStepReady = true)
        }
    }

    fun onTutorialBagAction() {
        val cur = _tutorialState.value
        if (!cur.active || cur.welcomeVisible || cur.completionVisible) return
        if (cur.currentStep.actionType == TutorialActionType.BAG_OR_LOOT_ACTION && !cur.currentStepReady) {
            _tutorialState.value = cur.copy(currentStepProgress = 1f, currentStepReady = true)
        }
    }

    fun onTutorialInMatchBagOpened() {
        val cur = _tutorialState.value
        if (!cur.active || cur.welcomeVisible || cur.completionVisible) return
        if (cur.currentStep.actionType == TutorialActionType.OPEN_BACKPACK && !cur.currentStepReady) {
            _tutorialState.value = cur.copy(currentStepProgress = 1f, currentStepReady = true)
        }
    }

    private fun evaluateTutorialHudTelemetry(snap: HudSnapshot) {
        val cur = _tutorialState.value
        if (!cur.active || cur.welcomeVisible || cur.completionVisible) return
        val step = cur.currentStep
        val (progress, ready) = when (step.actionType) {
            TutorialActionType.MOVE_DISTANCE -> {
                val p = (snap.tutMovedDistance / step.targetThreshold).coerceIn(0f, 1f)
                p to (snap.tutMovedDistance >= step.targetThreshold)
            }
            TutorialActionType.TURN_CAMERA -> {
                val p = (snap.tutCameraTurnedDeg / step.targetThreshold).coerceIn(0f, 1f)
                p to (snap.tutCameraTurnedDeg >= step.targetThreshold)
            }
            TutorialActionType.SPRINT_OR_JUMP -> {
                val ok = snap.tutSprinted || snap.tutJumped
                (if (ok) 1f else 0f) to ok
            }
            TutorialActionType.FIRE_WEAPON -> {
                val ok = snap.tutFiredCount >= 1
                (if (ok) 1f else 0f) to ok
            }
            TutorialActionType.RELOAD_WEAPON -> {
                val ok = snap.tutReloaded
                (if (ok) 1f else 0f) to ok
            }
            TutorialActionType.BAG_OR_LOOT_ACTION -> {
                val curLoot = snap.scrapSession + snap.gunpowderSession + snap.herbsSession + snap.electronicsSession
                val ok = snap.tutUsedMedkit || curLoot > tutMatchStartLootCount || cur.currentStepReady
                (if (ok) 1f else cur.currentStepProgress) to ok
            }
            TutorialActionType.KILL_ZOMBIE -> {
                val ok = snap.kills > tutMatchStartKills || snap.kills >= 1
                (if (ok) 1f else 0f) to ok
            }
            else -> return
        }
        if (progress != cur.currentStepProgress || ready != cur.currentStepReady) {
            _tutorialState.value = cur.copy(currentStepProgress = progress, currentStepReady = ready)
        }
    }

    fun dismissToast() {
        _toast.value = null
    }

    private fun emitToast(
        msg: String,
        isError: Boolean = false,
        title: String = "",
        severity: FeedbackSeverity? = null,
        onRetry: (() -> Unit)? = null
    ) {
        _toast.value = classifyFeedbackToast(
            message = msg,
            isError = isError,
            language = latestProfile.languageEnum(),
            explicitTitle = title,
            explicitSeverity = severity,
            retryAction = onRetry
        )
    }

    private fun releaseAllPurchaseLocks() {
        synchronized(purchaseLock) {
            inFlightTxIds.clear()
            inFlightPurchaseKeys.clear()
            _purchaseInProgress.value = false
        }
    }

    private fun formatLinkCodeError(code: String): String = when (code) {
        "SERVER_OFFLINE" -> if (ar()) "يجب الاتصال بالخادم أولاً لاستخدام رمز الربط." else "Connect to the online server first to use Link Codes."
        "INVALID_LINK_CODE" -> if (ar()) "رمز الربط يجب أن يتكون من 8 أحرف أو أرقام." else "Link code must be 8 letters/numbers."
        else -> code
    }

    private fun handleAccountLinkSuccess(snap: ServerInventorySnapshot) {
        val merged = mergeServerSnapshot(latestProfile, snap, authoritativeBalances = true)
        latestProfile = merged
        localSaveStore?.save(merged, pendingSync = false)
        _offlineProfileState.value = UiState.Success(merged)
        if (!offlineMode && playerRepo != null) {
            viewModelScope.launch { playerRepo.updateProfile(merged) }
        }
        emitToast(
            msg = if (ar()) "تم ربط الحساب ودمج التقدم بنفس المعرّف (${merged.playerId})"
            else "Account linked & merged under Player ID (${merged.playerId})",
            title = if (ar()) "تم ربط الحساب بنجاح" else "Account Linked",
            severity = FeedbackSeverity.SUCCESS
        )
    }

    private fun ar(): Boolean = latestProfile.languageEnum() == AppLanguage.AR

    private fun hasInFlightPurchases(): Boolean = synchronized(purchaseLock) {
        inFlightPurchaseKeys.isNotEmpty()
    }

    private fun tryAcquirePurchaseLock(itemKey: String): String? {
        val txId = UUID.randomUUID().toString()
        val acquired = synchronized(purchaseLock) {
            if (!inFlightPurchaseKeys.add(itemKey)) {
                false
            } else {
                inFlightTxIds[txId] = itemKey
                _purchaseInProgress.value = true
                true
            }
        }
        return if (acquired) txId else null
    }

    private fun releasePurchaseLock(txId: String) {
        synchronized(purchaseLock) {
            val key = inFlightTxIds.remove(txId)
            if (key != null) {
                inFlightPurchaseKeys.remove(key)
            }
            _purchaseInProgress.value = inFlightPurchaseKeys.isNotEmpty()
        }
    }

    private fun scheduleLockSafetyRelease(txId: String) {
        viewModelScope.launch {
            delay(4000L)
            releasePurchaseLock(txId)
        }
    }

    private fun mergeServerSnapshot(base: PlayerProfile, snap: ServerInventorySnapshot, authoritativeBalances: Boolean): PlayerProfile {
        val snapProfile = base.copy(
            playerId = snap.playerId.ifBlank { base.playerId },
            cash = snap.cash,
            gems = snap.gems,
            highestStage = maxOf(base.highestStage, snap.highestStage).coerceIn(1L, 400L),
            clearedStages = (base.clearedStages + snap.clearedStages).distinct().sorted(),
            selectedCharacter = snap.selectedCharacter.ifBlank { base.selectedCharacter },
            ownedWeapons = (base.ownedWeapons + snap.ownedWeapons).distinct().ifEmpty { listOf("RED9") },
            ownedEquipment = (base.ownedEquipment + snap.ownedEquipment).distinct(),
            equippedHelmet = snap.equippedHelmet.ifBlank { base.equippedHelmet },
            equippedArmor = snap.equippedArmor.ifBlank { base.equippedArmor },
            equippedUtility = snap.equippedUtility.ifBlank { base.equippedUtility },
            equippedWeapon = snap.equippedWeapon.ifBlank { base.equippedWeapon },
            primaryWeaponSlot = snap.primaryWeaponSlot.ifBlank { base.primaryWeaponSlot },
            secondaryWeaponSlot = snap.secondaryWeaponSlot,
            activeSlot = snap.activeSlot.coerceIn(1, 2),
            weaponBagOrder = snap.weaponBagOrder.ifEmpty { base.weaponBagOrder },
            loadoutModifiedAt = snap.loadoutModifiedAt,
            weaponUpgrades = snap.upgrades.ifEmpty { base.weaponUpgrades },
            backpackTier = maxOf(base.backpackTier, snap.backpackTier).coerceIn(1L, 6L),
            medkits = snap.medkits,
            grenades = snap.grenades,
            foodRations = snap.foodRations,
            waterBottles = snap.waterBottles,
            ammoReserve = snap.ammoReserve.ifEmpty { base.ammoReserve },
            scrap = snap.scrap,
            gunpowder = snap.gunpowder,
            herbs = snap.herbs,
            electronics = snap.electronics,
            rareParts = snap.rareParts,
            treasures = snap.treasures.ifEmpty { base.treasures },
            displayName = snap.displayName.ifBlank { base.displayName },
            ageGroup = snap.ageGroup.ifBlank { base.ageGroup },
            profileCompleted = snap.profileCompleted || base.profileCompleted,
            saveVersion = maxOf(base.saveVersion, snap.saveVersion),
            dailyStreak = maxOf(base.dailyStreak, snap.dailyStreak),
            lastDailyClaimDay = maxOf(base.lastDailyClaimDay, snap.lastDailyClaimDay),
            operationLog = (base.operationLog + snap.operationLog).distinct().takeLast(PlayerProfile.MAX_OPERATION_LOG_ENTRIES)
        )
        return LocalSaveStore.mergeOfflineAndCloud(
            local = base,
            cloud = snapProfile,
            preferLocalBalances = !authoritativeBalances,
            authoritativeCloud = authoritativeBalances
        )
    }

    private fun handleServerInventoryRestored(snap: ServerInventorySnapshot) {
        val pendingLocal = localSaveStore?.hasUnsyncedRevision(currentUserId) == true ||
            localMutationSeq > lastSyncedSeq ||
            hasInFlightPurchases()
        val shouldSeedServer = !initialServerSyncSent
        initialServerSyncSent = true
        val merged = mergeServerSnapshot(
            base = latestProfile,
            snap = snap,
            authoritativeBalances = !pendingLocal && snap.inventoryVersion > 0L
        )
        latestProfile = merged
        localSaveStore?.save(merged, pendingSync = pendingLocal)
        _offlineProfileState.value = UiState.Success(merged)
        if (shouldSeedServer && gameServerClient.state.value.connected) {
            gameServerClient.syncInventory(merged, initialSeed = snap.inventoryVersion == 0L)
        }
        if (!offlineMode && playerRepo != null && !pendingLocal) {
            viewModelScope.launch {
                playerRepo.updateProfile(merged)
            }
        }
        initTutorialState(
            profile = merged,
            serverStep = snap.tutorialStep,
            serverCompleted = snap.tutorialCompleted,
            serverSkipped = snap.tutorialSkipped,
            serverRewardClaimed = snap.tutorialRewardClaimed
        )
    }

    private fun handleServerPurchaseConfirmed(txId: String, snap: ServerInventorySnapshot, duplicate: Boolean) {
        releasePurchaseLock(txId)
        val merged = mergeServerSnapshot(latestProfile, snap, authoritativeBalances = true)
        val stillPending = hasInFlightPurchases()
        latestProfile = merged
        localSaveStore?.save(merged, pendingSync = stillPending)
        _offlineProfileState.value = UiState.Success(merged)
        if (!offlineMode && playerRepo != null) {
            viewModelScope.launch {
                playerRepo.updateProfile(merged).onSuccess {
                    if (!hasInFlightPurchases()) localSaveStore?.markSynced(currentUserId)
                }
            }
        }
        if (!duplicate) {
            val pid = merged.playerId.ifBlank { currentUserId.take(8) }
            emitToast(
                if (ar()) "تم تأكيد الشراء وحفظه في حسابك ($pid)"
                else "Purchase confirmed & saved ($pid)"
            )
        }
    }

    private fun handleServerPurchaseRejected(txId: String, reason: String) {
        releasePurchaseLock(txId)
        val msg = when (reason) {
            "INSUFFICIENT_FUNDS" -> if (ar()) "الرصيد غير كافٍ على الخادم" else "Insufficient funds on server"
            "ALREADY_OWNED" -> if (ar()) "هذا العنصر مملوك بالفعل" else "Item already owned"
            "INSUFFICIENT_MATERIALS" -> if (ar()) "مواد التصنيع غير كافية" else "Insufficient crafting materials"
            "ALREADY_CLAIMED" -> if (ar()) "تم استلام مكافأة اليوم بالفعل على الخادم" else "Daily reward already claimed on server"
            "TUTORIAL_REWARD_ALREADY_CLAIMED" -> if (ar()) "تم استلام مكافأة التدريب مرة واحدة مسبقاً" else "Tutorial reward was already claimed once"
            else -> if (ar()) "تعذر إتمام الشراء ($reason)" else "Purchase rejected ($reason)"
        }
        emitToast(
            msg = msg,
            isError = true,
            title = if (ar()) "تعذر إتمام الشراء" else "Purchase Rejected",
            severity = FeedbackSeverity.ERROR,
            onRetry = if (reason != "ALREADY_OWNED" && reason != "INSUFFICIENT_FUNDS") {
                { restorePurchasesFromServer() }
            } else null
        )
        if (gameServerClient.state.value.connected) {
            gameServerClient.restoreInventory()
        }
    }

    fun restorePurchasesFromServer() {
        val localSaved = localSaveStore?.load(currentUserId)
        if (localSaved != null) {
            latestProfile = LocalSaveStore.mergeOfflineAndCloud(
                local = localSaved,
                cloud = latestProfile,
                preferLocalBalances = localSaveStore.hasUnsyncedRevision(currentUserId) || localMutationSeq > lastSyncedSeq
            )
            _offlineProfileState.value = UiState.Success(latestProfile)
        }
        if (gameServerClient.state.value.connected) {
            gameServerClient.restoreInventory()
            emitToast(if (ar()) "جارٍ استعادة المشتريات..." else "Restoring purchases...")
        } else if (!offlineMode && playerRepo != null) {
            viewModelScope.launch {
                playerRepo.ensureProfile(
                    userId = currentUserId,
                    defaultName = latestProfile.displayName,
                    defaultPhotoUrl = latestProfile.photoUrl,
                    providers = latestProfile.authProviders,
                    facebookId = latestProfile.facebookId
                ).onSuccess { cloud ->
                    val pendingLocal = localSaveStore?.hasUnsyncedRevision(currentUserId) == true ||
                        localMutationSeq > lastSyncedSeq ||
                        hasInFlightPurchases()
                    val merged = LocalSaveStore.mergeOfflineAndCloud(
                        local = latestProfile,
                        cloud = cloud,
                        preferLocalBalances = pendingLocal,
                        authoritativeCloud = !pendingLocal
                    )
                    latestProfile = merged
                    localSaveStore?.save(merged, pendingSync = pendingLocal)
                    _offlineProfileState.value = UiState.Success(merged)
                    emitToast(if (ar()) "تمت استعادة المشتريات (${merged.playerId})" else "Purchases restored (${merged.playerId})")
                }.onFailure {
                    emitToast(if (ar()) "تم تحميل المشتريات المحفوظة محلياً" else "Loaded locally saved purchases")
                }
            }
        } else {
            emitToast(if (ar()) "تم تحديث المشتريات المحفوظة على الجهاز" else "Refreshed local saved purchases")
        }
    }

    private fun persist(next: PlayerProfile, okMsgAr: String? = null, okMsgEn: String? = null) {
        val revision = localSaveStore?.bumpLocalRevision(currentUserId) ?: (localMutationSeq + 1L)
        localMutationSeq = maxOf(localMutationSeq, revision)
        latestProfile = next
        localSaveStore?.save(next, pendingSync = true)
        _offlineProfileState.value = UiState.Success(next)
        if (offlineMode || playerRepo == null) {
            val m = if (ar()) okMsgAr else okMsgEn
            if (!m.isNullOrBlank()) emitToast(m)
            return
        }
        viewModelScope.launch {
            playerRepo.updateProfile(next)
                .onSuccess {
                    if (revision >= localMutationSeq && !hasInFlightPurchases()) {
                        lastSyncedSeq = maxOf(lastSyncedSeq, revision)
                        localSaveStore?.markSyncedIfRevision(currentUserId, revision)
                    }
                    val m = if (ar()) okMsgAr else okMsgEn
                    if (!m.isNullOrBlank()) emitToast(m)
                }
                .onFailure {
                    emitToast(
                        if (ar()) "تم الحفظ محلياً (تعذرت المزامنة السحابية الآن)" else "Saved locally (cloud sync pending)",
                        isError = false
                    )
                }
        }
    }

    // --- Stage & Match Control ---
    fun launchStage(stage: Int, roomId: String? = null) {
        val p = latestProfile
        if (!p.isStageUnlocked(stage) && roomId == null) {
            emitToast(
                if (ar()) "يجب هزيمة الزعيم أولاً لفتح هذه المرحلة" else "Defeat the Boss first to unlock this stage",
                isError = true
            )
            return
        }
        val replay = p.isStageCleared(stage)
        val room = if (roomId != null) _onlineState.value.activeRoom else null
        val isPvp = room?.mode == "PVP"
        val pvpFmt = room?.pvpFormat ?: "SOLO"
        val idx = room?.memberUids?.indexOf(currentUserId)?.coerceAtLeast(0) ?: 0
        val team = if (pvpFmt == "TEAM" && idx % 2 == 1) "B" else "A"
        simulation.startSession(
            p = p,
            stage = stage,
            replay = replay,
            onlineRoom = room != null,
            pvpMode = isPvp,
            pvpFmt = pvpFmt,
            team = team
        )
        _hudState.value = simulation.snapshot(60)
        _activeMatch.value = ActiveMatchConfig(stage = stage, isReplay = replay, roomId = roomId)
        if (roomId != null) startRoomSyncLoop()
    }

    fun exitMatch() {
        simulation.paused = true
        roomSyncJob?.cancel()
        _activeMatch.value = null
    }

    fun togglePause() {
        simulation.paused = !simulation.paused
        _hudState.value = simulation.snapshot(_hudState.value.fps)
    }

    private fun handleMatchSummary(summary: SimMatchSummary) {
        val p = latestProfile
        val activeRoom = _onlineState.value.activeRoom
        var pvpWinInc = 0L
        var pvpScoreInc = 0L
        var computedWinnerUid = ""
        var computedSharedScore = summary.score.toLong()

        if (activeRoom != null) {
            val allStates = _onlineState.value.roomStates
            val myIdx = activeRoom.memberUids.indexOf(currentUserId).coerceAtLeast(0)
            val isTeamFmt = com.example.game.model.isTeamPvpFormat(activeRoom.pvpFormat)
            val myTeam = if (isTeamFmt && myIdx % 2 == 1) "B" else "A"

            if (activeRoom.mode == "PVP") {
                pvpScoreInc = summary.score.toLong().coerceAtLeast(0L)
                val opponents = allStates.filter { it.userId != currentUserId }
                if (isTeamFmt) {
                    val myTeamScore = summary.score.toLong() + opponents.filter { it.team == myTeam }.sumOf { it.score }
                    val enemyTeamScore = opponents.filter { it.team != myTeam }.sumOf { it.score }
                    val myWon = myTeamScore >= enemyTeamScore && opponents.isNotEmpty()
                    computedWinnerUid = if (myWon) currentUserId else (opponents.filter { it.team != myTeam }.maxByOrNull { it.score }?.userId ?: currentUserId)
                    computedSharedScore = maxOf(myTeamScore, enemyTeamScore)
                    if (myWon) pvpWinInc = 1L
                } else {
                    val bestOpponent = opponents.maxByOrNull { it.score }
                    val myWon = bestOpponent != null && (summary.victory && (!bestOpponent.alive || summary.score.toLong() >= bestOpponent.score))
                    computedWinnerUid = if (bestOpponent == null || myWon) currentUserId else bestOpponent.userId
                    computedSharedScore = maxOf(summary.score.toLong(), bestOpponent?.score ?: 0L)
                    if (myWon) pvpWinInc = 1L
                }
            } else {
                computedSharedScore = summary.score.toLong() + allStates.filter { it.userId != currentUserId }.sumOf { it.score }
                computedWinnerUid = if (summary.victory) currentUserId else (allStates.maxByOrNull { it.score }?.userId ?: "")
            }
        }

        val settled = InventoryManager.recordStageCompletion(p, summary)
        val next = checkAchievements(
            settled.copy(
                pvpWins = settled.pvpWins + pvpWinInc,
                pvpScore = settled.pvpScore + pvpScoreInc
            )
        )
        persist(next)
        activeRoom?.let { room ->
            roomRepo?.let { repo ->
                viewModelScope.launch {
                    repo.finishRoomMatch(room.id, computedWinnerUid, computedSharedScore)
                }
            }
        }
    }

    private fun checkAchievements(p: PlayerProfile): PlayerProfile {
        val unlocked = p.achievements.toMutableSet()
        var cash = p.cash
        var gems = p.gems
        fun unlock(id: String) {
            if (unlocked.add(id)) {
                val def = GameCatalog.achievements.firstOrNull { it.id == id }
                if (def != null) {
                    cash += def.rewardCash
                    gems += def.rewardGems
                }
            }
        }
        if (p.totalKills >= 10) unlock("first_blood")
        if (p.totalKills >= 50) unlock("slayer_50")
        if (p.bossesDefeated >= 1) unlock("boss_1")
        if (p.ownedWeapons.size >= 3) unlock("arsenal_3")
        if (p.backpackTier >= 2) unlock("backpack_2")
        if (p.pvpWins >= 1) unlock("pvp_win")
        return p.copy(achievements = unlocked.toList(), cash = cash, gems = gems)
    }

    // --- Character & Settings ---
    fun selectGender(gender: SurvivorGender) {
        val preset = if (gender == SurvivorGender.GIRL) CharacterPreset.SALMA_SURVIVOR else CharacterPreset.FARES_TACTICAL
        selectCharacter(preset)
    }

    fun selectCharacter(preset: CharacterPreset) {
        persist(
            latestProfile.copy(
                selectedCharacter = preset.name,
                selectedGender = preset.gender.name
            ),
            "تم اختيار ${preset.nameAr} (${preset.roleAr})",
            "Selected ${preset.nameEn} (${preset.roleEn})"
        )
        gameServerClient.selectCharacter(preset.name)
    }

    fun updatePerformanceMode(enabled: Boolean) {
        saveDeviceSettings(_controlSettings.value.copy(performanceMode = enabled))
        emitToast(
            if (ar()) {
                if (enabled) "تم تفعيل وضع تحسين الأداء للأجهزة الضعيفة" else "تم إيقاف وضع تحسين الأداء"
            } else {
                if (enabled) "Performance Mode enabled" else "Performance Mode disabled"
            }
        )
    }

    fun updateGraphics(q: GraphicsQuality) {
        val mapped = if (q == GraphicsQuality.LOW) GraphicsTier.SMOOTH else GraphicsTier.HIGH
        updateGraphicsTier(mapped)
    }

    private fun saveDeviceSettings(next: ControlAndGraphicsSettings) {
        _controlSettings.value = next
        simulation.applyDeviceSettings(next)
        deviceSettingsStore.save(next)
    }

    fun updateGraphicsTier(tier: GraphicsTier) {
        saveDeviceSettings(_controlSettings.value.copy(graphicsTier = tier, isCustomGraphics = false))
        persist(
            latestProfile.copy(graphicsQuality = tier.cloudFallback.name, graphicsTier = tier.name),
            "تم تطبيق جودة الرسوم: ${tier.nameAr}",
            "Graphics set to: ${tier.nameEn}"
        )
    }

    fun updateCustomGraphicsEnabled(enabled: Boolean) {
        saveDeviceSettings(_controlSettings.value.copy(isCustomGraphics = enabled))
    }

    fun updateTargetFps(fps: Int) {
        val supported = deviceCapabilities.supportedFpsOptions.firstOrNull { it.fps == fps }?.fps ?: 60
        saveDeviceSettings(_controlSettings.value.copy(targetFps = supported))
        emitToast(if (ar()) "معدل الإطارات المستهدف: $supported FPS" else "Target FPS set to $supported")
    }

    fun applyRecommendedPreset() {
        val next = _controlSettings.value.resetGraphicsDefaults(
            tier = deviceCapabilities.recommendedTier,
            fps = deviceCapabilities.recommendedFps
        )
        saveDeviceSettings(next)
        persist(
            latestProfile.copy(graphicsQuality = next.graphicsTier.cloudFallback.name),
            "تم تطبيق الإعداد المقترح: ${next.graphicsTier.nameAr} • ${next.targetFps} FPS",
            "Applied recommended: ${next.graphicsTier.nameEn} • ${next.targetFps} FPS"
        )
    }

    fun resetGraphicsDefaults() {
        val next = _controlSettings.value.resetGraphicsDefaults(
            tier = deviceCapabilities.recommendedTier,
            fps = deviceCapabilities.recommendedFps
        )
        saveDeviceSettings(next)
        emitToast(if (ar()) "تمت إعادة تعيين إعدادات الرسومات للوضع الافتراضي" else "Graphics settings reset to defaults")
    }

    fun updateCameraSensitivity(sens: Float) {
        saveDeviceSettings(_controlSettings.value.copy(cameraSensitivity = sens.coerceIn(0.4f, 2.2f)))
    }

    fun updateMoveSpeedScale(scale: Float) {
        saveDeviceSettings(_controlSettings.value.copy(moveSpeedScale = scale.coerceIn(0.7f, 1.3f)))
    }

    fun updateButtonScale(scale: Float) {
        saveDeviceSettings(_controlSettings.value.copy(buttonScale = scale.coerceIn(0.75f, 1.35f)))
    }

    fun updateHudButtonOffset(id: HudControlId, offset: HudButtonOffset) {
        val map = _controlSettings.value.buttonOffsets.toMutableMap().apply {
            put(id, HudButtonOffset(offset.xDp.coerceIn(-220f, 220f), offset.yDp.coerceIn(-160f, 160f)))
        }
        saveDeviceSettings(_controlSettings.value.copy(buttonOffsets = map))
    }

    fun updateHudButtonStyle(id: HudControlId, style: com.example.game.model.HudButtonStyle) {
        val map = _controlSettings.value.buttonStyles.toMutableMap().apply {
            put(
                id,
                com.example.game.model.HudButtonStyle(
                    scale = style.scale.coerceIn(0.7f, 1.5f),
                    alpha = style.alpha.coerceIn(0.35f, 1.0f),
                    iconScale = style.iconScale.coerceIn(0.7f, 1.4f)
                )
            )
        }
        saveDeviceSettings(_controlSettings.value.copy(buttonStyles = map))
    }

    fun resetSingleHudButton(id: HudControlId) {
        val offsets = _controlSettings.value.buttonOffsets.toMutableMap().apply { remove(id) }
        val styles = _controlSettings.value.buttonStyles.toMutableMap().apply { remove(id) }
        saveDeviceSettings(_controlSettings.value.copy(buttonOffsets = offsets, buttonStyles = styles))
    }

    fun resetHudLayout() {
        saveDeviceSettings(_controlSettings.value.copy(buttonOffsets = emptyMap(), buttonStyles = emptyMap(), buttonScale = 1.0f))
        emitToast(if (ar()) "تم إعادة تعيين أماكن وحجم الأزرار" else "HUD layout reset to default")
    }

    fun updateHomeAnimatedBgEnabled(enabled: Boolean) {
        saveDeviceSettings(_controlSettings.value.copy(homeAnimatedBgEnabled = enabled))
    }

    fun updateShadowQuality(level: Int) {
        saveDeviceSettings(_controlSettings.value.copy(shadowQualityOverride = level.coerceIn(-1, 3), isCustomGraphics = true))
    }

    fun updateTextureQuality(level: Int) {
        saveDeviceSettings(_controlSettings.value.copy(textureQualityOverride = level.coerceIn(-1, 3), isCustomGraphics = true))
    }

    fun updateDrawDistanceScale(scale: Float) {
        saveDeviceSettings(_controlSettings.value.copy(drawDistanceScale = scale.coerceIn(0.6f, 1.35f), isCustomGraphics = true))
    }

    fun updateFxQualityScale(scale: Float) {
        saveDeviceSettings(_controlSettings.value.copy(fxQualityScale = scale.coerceIn(0.25f, 1.5f), isCustomGraphics = true))
    }

    fun updateLightingQuality(level: Int) {
        saveDeviceSettings(_controlSettings.value.copy(lightingQuality = level.coerceIn(-1, 2), isCustomGraphics = true))
    }

    fun updateRenderScaleOverride(scale: Float) {
        val clamped = if (scale < 0f) -1f else scale.coerceIn(0.60f, 1.0f)
        saveDeviceSettings(_controlSettings.value.copy(renderScaleOverride = clamped, isCustomGraphics = true))
    }

    fun updateAoEnabled(enabled: Boolean) {
        saveDeviceSettings(_controlSettings.value.copy(aoEnabled = enabled, isCustomGraphics = true))
    }

    fun updateAntiAliasingEnabled(enabled: Boolean) {
        saveDeviceSettings(_controlSettings.value.copy(antiAliasingEnabled = enabled, isCustomGraphics = true))
    }

    fun updateLodScale(scale: Float) {
        saveDeviceSettings(_controlSettings.value.copy(lodScale = scale.coerceIn(0.5f, 1.35f), isCustomGraphics = true))
    }

    fun updateFogQuality(level: Int) {
        saveDeviceSettings(_controlSettings.value.copy(fogQualityOverride = level.coerceIn(-1, 2), isCustomGraphics = true))
    }

    fun toggleSound(enabled: Boolean) {
        soundEngine.enabled = enabled
        persist(latestProfile.copy(soundEnabled = enabled))
    }

    fun toggleVibration(enabled: Boolean) {
        persist(latestProfile.copy(vibrationEnabled = enabled))
    }

    fun setLanguage(lang: AppLanguage) {
        persist(latestProfile.copy(language = lang.name))
    }

    // --- Weapons, Upgrades, Shop & Backpacks (All routed through InventoryManager) ---
    fun buyWeapon(weapon: WeaponId, specialOffer: Boolean = false) {
        val useOffer = specialOffer && weapon == GameCatalog.specialOfferWeapon
        val txId = tryAcquirePurchaseLock("weapon:${weapon.name}") ?: return
        when (val res = InventoryManager.buyWeapon(latestProfile, weapon, useOffer)) {
            is InventoryResult.Error -> {
                releasePurchaseLock(txId)
                emitToast(if (ar()) res.messageAr else res.messageEn, true)
            }
            is InventoryResult.Success -> {
                val next = checkAchievements(res.profile)
                if (gameServerClient.state.value.connected) {
                    persist(next, null, null)
                    emitToast(
                        msg = if (ar()) "جارٍ التحقق من شراء ${weapon.title(AppLanguage.AR)} على الخادم..." else "Verifying ${weapon.title(AppLanguage.EN)} purchase...",
                        title = if (ar()) "جارٍ التحقق" else "Verifying",
                        severity = FeedbackSeverity.INFO
                    )
                    gameServerClient.buyWeapon(txId, weapon.name, useOffer)
                    gameServerClient.equipWeapon(weapon.name, next.activeSlot, next.loadoutModifiedAt)
                    scheduleLockSafetyRelease(txId)
                } else {
                    persist(next, "${res.messageAr} (${next.playerId})", "${res.messageEn} (${next.playerId})")
                    releasePurchaseLock(txId)
                }
            }
        }
    }

    fun equipWeapon(weapon: WeaponId) {
        equipWeaponInSlot(weapon, latestProfile.activeSlot)
    }

    /** Strictly enforces a 2-weapon combat loadout (Slot 1 & Slot 2 only; never a 3rd). */
    fun equipWeaponInSlot(weapon: WeaponId, slot: Int) {
        when (val res = InventoryManager.equipWeaponInSlot(latestProfile, weapon, slot)) {
            is InventoryResult.Error -> emitToast(if (ar()) res.messageAr else res.messageEn, true)
            is InventoryResult.Success -> {
                persist(res.profile, res.messageAr, res.messageEn)
                gameServerClient.equipWeapon(weapon.name, res.profile.activeSlot, res.profile.loadoutModifiedAt)
            }
        }
    }

    /** Directly swaps the weapons inside Slot 1 and Slot 2 and persists immediately. */
    fun swapEquippedSlots() {
        when (val res = InventoryManager.swapEquippedSlots(latestProfile)) {
            is InventoryResult.Error -> emitToast(if (ar()) res.messageAr else res.messageEn, true)
            is InventoryResult.Success -> {
                persist(res.profile, res.messageAr, res.messageEn)
                gameServerClient.swapWeaponSlots(res.profile.loadoutModifiedAt)
            }
        }
    }

    fun swapActiveWeaponSlot() {
        when (val res = InventoryManager.swapActiveSlot(latestProfile)) {
            is InventoryResult.Error -> return
            is InventoryResult.Success -> {
                persist(res.profile, res.messageAr, res.messageEn)
                gameServerClient.equipWeapon(res.profile.equippedWeapon, res.profile.activeSlot, res.profile.loadoutModifiedAt)
            }
        }
    }

    /** Reorders owned weapons inside the backpack without dropping or duplicating any weapon. */
    fun reorderWeaponBag(newOrder: List<WeaponId>) {
        when (val res = InventoryManager.reorderWeapons(latestProfile, newOrder)) {
            is InventoryResult.Error -> return
            is InventoryResult.Success -> {
                persist(res.profile, res.messageAr, res.messageEn)
                gameServerClient.reorderWeaponBag(res.profile.weaponBagOrder, res.profile.loadoutModifiedAt)
            }
        }
    }

    fun moveWeaponInBag(weapon: WeaponId, delta: Int) {
        when (val res = InventoryManager.moveWeapon(latestProfile, weapon, delta)) {
            is InventoryResult.Error -> return
            is InventoryResult.Success -> {
                if (res.operation == "NOOP") return
                persist(res.profile, res.messageAr, res.messageEn)
                gameServerClient.reorderWeaponBag(res.profile.weaponBagOrder, res.profile.loadoutModifiedAt)
            }
        }
    }

    fun sortWeaponsInBag(mode: com.example.game.inventory.InventorySortMode) {
        when (val res = InventoryManager.sortWeapons(latestProfile, mode)) {
            is InventoryResult.Error -> emitToast(if (ar()) res.messageAr else res.messageEn, true)
            is InventoryResult.Success -> {
                persist(res.profile, "تم الترتيب: ${mode.labelAr}", "Sorted by ${mode.labelEn}")
                gameServerClient.reorderWeaponBag(res.profile.weaponBagOrder, res.profile.loadoutModifiedAt)
                onTutorialBagAction()
            }
        }
    }

    fun dropAmmo(weapon: WeaponId, amount: Int) {
        when (val res = InventoryManager.dropAmmo(latestProfile, weapon, amount)) {
            is InventoryResult.Error -> return
            is InventoryResult.Success -> persist(res.profile, res.messageAr, res.messageEn)
        }
    }

    fun splitAmmo(weapon: WeaponId, splitAmount: Int): Int {
        val have = latestProfile.ammoFor(weapon)
        val split = InventoryManager.splitStack(have, splitAmount)
        if (split.movedToTarget <= 0) return 0
        dropAmmo(weapon, split.movedToTarget)
        return split.keptInSource
    }

    fun splitGrenades(splitAmount: Int): Int {
        val have = latestProfile.grenades.toInt()
        val split = InventoryManager.splitStack(have, splitAmount)
        if (split.movedToTarget <= 0) return 0
        discardItem("GRENADE", split.movedToTarget)
        return split.keptInSource
    }

    fun discardItem(itemKey: String, amount: Int = 1) {
        when (val res = InventoryManager.discardItem(latestProfile, itemKey, amount)) {
            is InventoryResult.Error -> emitToast(if (ar()) res.messageAr else res.messageEn, true)
            is InventoryResult.Success -> persist(res.profile, res.messageAr, res.messageEn)
        }
    }

    fun consumeFoodFromBag() {
        when (val res = InventoryManager.useFood(latestProfile)) {
            is InventoryResult.Error -> emitToast(if (ar()) res.messageAr else res.messageEn, true)
            is InventoryResult.Success -> {
                persist(res.profile, res.messageAr, res.messageEn)
                onTutorialBagAction()
            }
        }
    }

    fun consumeWaterFromBag() {
        when (val res = InventoryManager.useWater(latestProfile)) {
            is InventoryResult.Error -> emitToast(if (ar()) res.messageAr else res.messageEn, true)
            is InventoryResult.Success -> {
                persist(res.profile, res.messageAr, res.messageEn)
                onTutorialBagAction()
            }
        }
    }

    fun useMedkitFromBag() {
        when (val res = InventoryManager.useMedkit(latestProfile)) {
            is InventoryResult.Error -> emitToast(if (ar()) res.messageAr else res.messageEn, true)
            is InventoryResult.Success -> {
                persist(res.profile, res.messageAr, res.messageEn)
                onTutorialBagAction()
            }
        }
    }

    fun completeProfileSetup(
        nickname: String,
        ageGroup: com.example.game.model.AgeGroup,
        character: CharacterPreset
    ) {
        val cleanName = nickname.trim().ifBlank { "Survivor" }.take(24)
        val p = latestProfile
        val updated = p.copy(
            displayName = cleanName,
            ageGroup = ageGroup.name,
            selectedCharacter = character.name,
            selectedGender = character.gender.name,
            profileCompleted = true,
            saveVersion = PlayerProfile.CURRENT_SAVE_VERSION
        ).withOperation("PROFILE_SETUP:$cleanName")
        persist(
            updated,
            "مرحباً $cleanName! تم حفظ ملفك الشخصي بنجاح",
            "Welcome $cleanName! Profile saved"
        )
        if (gameServerClient.state.value.connected) {
            gameServerClient.updateProfileSetup(cleanName, ageGroup.name, character.name)
        }
    }

    fun upgradeWeaponStat(weapon: WeaponId, stat: UpgradeStat) {
        val p = latestProfile
        if (!p.ownsWeapon(weapon)) return
        val lvl = p.upgradeLevel(weapon, stat)
        if (lvl >= UpgradeStat.MAX_LEVEL) {
            emitToast(if (ar()) "وصلت لأقصى مستوى" else "Max level reached", true)
            return
        }
        val cost = weapon.upgradeCost(lvl)
        if (p.cash < cost) {
            emitToast(if (ar()) "تحتاج $cost$ للتطوير" else "Need $$cost to upgrade", true)
            return
        }
        val txId = tryAcquirePurchaseLock("upgrade:${weapon.name}:${stat.name}") ?: return
        val wMap = (p.weaponUpgrades[weapon.name] ?: PlayerProfile.defaultStatMap()).toMutableMap()
        wMap[stat.name] = (lvl + 1).toLong()
        val all = p.weaponUpgrades.toMutableMap().apply { put(weapon.name, wMap) }
        persist(
            p.copy(cash = p.cash - cost, weaponUpgrades = all),
            "تم تطوير ${stat.nameAr} للمستوى ${lvl + 1}",
            "Upgraded ${stat.nameEn} to Lv.${lvl + 1}"
        )
        if (gameServerClient.state.value.connected) {
            gameServerClient.upgradeWeapon(txId, weapon.name, stat.name)
            scheduleLockSafetyRelease(txId)
        } else {
            releasePurchaseLock(txId)
        }
    }

    fun buyBackpack(tier: BackpackTier) {
        val txId = tryAcquirePurchaseLock("backpack:${tier.tier}") ?: return
        when (val res = InventoryManager.buyBackpack(latestProfile, tier)) {
            is InventoryResult.Error -> {
                releasePurchaseLock(txId)
                emitToast(if (ar()) res.messageAr else res.messageEn, true)
            }
            is InventoryResult.Success -> {
                val next = checkAchievements(res.profile)
                if (gameServerClient.state.value.connected) {
                    persist(next, null, null)
                    emitToast(
                        msg = if (ar()) "جارٍ التحقق من ترقية الحقيبة..." else "Verifying backpack purchase...",
                        title = if (ar()) "جارٍ التحقق" else "Verifying",
                        severity = FeedbackSeverity.INFO
                    )
                    gameServerClient.buyBackpack(txId, tier.tier)
                    scheduleLockSafetyRelease(txId)
                } else {
                    persist(next, res.messageAr, res.messageEn)
                    releasePurchaseLock(txId)
                }
            }
        }
    }

    fun buyEquipment(item: EquipmentId) {
        val p = latestProfile
        if (p.ownsEquipment(item)) {
            equipEquipment(item)
            return
        }
        val txId = tryAcquirePurchaseLock("eq:${item.name}") ?: return
        when (val res = InventoryManager.buyEquipment(p, item)) {
            is InventoryResult.Error -> {
                releasePurchaseLock(txId)
                emitToast(if (ar()) res.messageAr else res.messageEn, true)
            }
            is InventoryResult.Success -> {
                if (gameServerClient.state.value.connected) {
                    persist(res.profile, null, null)
                    emitToast(
                        msg = if (ar()) "جارٍ التحقق من شراء ${item.title(AppLanguage.AR)}..." else "Verifying ${item.title(AppLanguage.EN)}...",
                        title = if (ar()) "جارٍ التحقق" else "Verifying",
                        severity = FeedbackSeverity.INFO
                    )
                    gameServerClient.buyEquipment(txId, item.name)
                    scheduleLockSafetyRelease(txId)
                } else {
                    persist(res.profile, res.messageAr, res.messageEn)
                    releasePurchaseLock(txId)
                }
            }
        }
    }

    fun equipEquipment(item: EquipmentId) {
        when (val res = InventoryManager.equipEquipment(latestProfile, item)) {
            is InventoryResult.Error -> return
            is InventoryResult.Success -> {
                persist(res.profile, res.messageAr, res.messageEn)
                gameServerClient.equipEquipment(item.name)
            }
        }
    }

    fun buyMedkit() {
        val txId = tryAcquirePurchaseLock("supply:MEDKIT") ?: return
        when (val res = InventoryManager.buyMedkit(latestProfile)) {
            is InventoryResult.Error -> {
                releasePurchaseLock(txId)
                emitToast(if (ar()) res.messageAr else res.messageEn, true)
            }
            is InventoryResult.Success -> {
                if (gameServerClient.state.value.connected) {
                    persist(res.profile, null, null)
                    emitToast(if (ar()) "جارٍ التحقق من شراء الإسعاف..." else "Verifying medkit purchase...", title = if (ar()) "جارٍ التحقق" else "Verifying", severity = FeedbackSeverity.INFO)
                    gameServerClient.buySupply(txId, "MEDKIT")
                    scheduleLockSafetyRelease(txId)
                } else {
                    persist(res.profile, res.messageAr, res.messageEn)
                    releasePurchaseLock(txId)
                }
            }
        }
    }

    fun buyGrenade() {
        val txId = tryAcquirePurchaseLock("supply:GRENADE") ?: return
        when (val res = InventoryManager.buyGrenade(latestProfile)) {
            is InventoryResult.Error -> {
                releasePurchaseLock(txId)
                emitToast(if (ar()) res.messageAr else res.messageEn, true)
            }
            is InventoryResult.Success -> {
                if (gameServerClient.state.value.connected) {
                    persist(res.profile, null, null)
                    emitToast(if (ar()) "جارٍ التحقق من شراء القنبلة..." else "Verifying grenade purchase...", title = if (ar()) "جارٍ التحقق" else "Verifying", severity = FeedbackSeverity.INFO)
                    gameServerClient.buySupply(txId, "GRENADE")
                    scheduleLockSafetyRelease(txId)
                } else {
                    persist(res.profile, res.messageAr, res.messageEn)
                    releasePurchaseLock(txId)
                }
            }
        }
    }

    fun buyAmmoBundle(weapon: WeaponId) {
        val txId = tryAcquirePurchaseLock("ammo:${weapon.name}") ?: return
        when (val res = InventoryManager.buyAmmoBundle(latestProfile, weapon)) {
            is InventoryResult.Error -> {
                releasePurchaseLock(txId)
                emitToast(if (ar()) res.messageAr else res.messageEn, true)
            }
            is InventoryResult.Success -> {
                if (gameServerClient.state.value.connected) {
                    persist(res.profile, null, null)
                    emitToast(if (ar()) "جارٍ التحقق من شراء الذخيرة..." else "Verifying ammo purchase...", title = if (ar()) "جارٍ التحقق" else "Verifying", severity = FeedbackSeverity.INFO)
                    gameServerClient.buyAmmo(txId, weapon.name)
                    scheduleLockSafetyRelease(txId)
                } else {
                    persist(res.profile, res.messageAr, res.messageEn)
                    releasePurchaseLock(txId)
                }
            }
        }
    }

    fun sellGem() {
        val p = latestProfile
        if (p.gems <= 0) {
            emitToast(if (ar()) "لا تملك جواهر للبيع" else "No gems to sell", true); return
        }
        val txId = tryAcquirePurchaseLock("sell:GEM") ?: return
        persist(p.copy(gems = p.gems - 1, cash = p.cash + GameCatalog.GEM_SELL_PRICE), "تم بيع جوهرة +${GameCatalog.GEM_SELL_PRICE}$", "Sold 1 gem +$${GameCatalog.GEM_SELL_PRICE}")
        if (gameServerClient.state.value.connected) {
            gameServerClient.sellGem(txId)
            scheduleLockSafetyRelease(txId)
        } else {
            releasePurchaseLock(txId)
        }
    }

    fun sellTreasure(t: TreasureId) {
        when (val res = InventoryManager.sellTreasure(latestProfile, t)) {
            is InventoryResult.Error -> return
            is InventoryResult.Success -> persist(res.profile, res.messageAr, res.messageEn)
        }
    }

    // --- Crafting (consumes real materials & enforces backpack limits) ---
    fun craft(recipe: CraftRecipeId) {
        val txId = tryAcquirePurchaseLock("craft:${recipe.name}") ?: return
        when (val res = InventoryManager.craft(latestProfile, recipe)) {
            is InventoryResult.Error -> {
                releasePurchaseLock(txId)
                emitToast(if (ar()) res.messageAr else res.messageEn, true)
            }
            is InventoryResult.Success -> {
                persist(res.profile, res.messageAr, res.messageEn)
                if (gameServerClient.state.value.connected) {
                    gameServerClient.craftItem(txId, recipe.name)
                    scheduleLockSafetyRelease(txId)
                } else {
                    releasePurchaseLock(txId)
                }
            }
        }
    }

    // --- Daily Reward ---
    fun canClaimDaily(): Boolean {
        val today = System.currentTimeMillis() / 86_400_000L
        return today > latestProfile.lastDailyClaimDay
    }

    fun claimDailyReward() {
        val today = System.currentTimeMillis() / 86_400_000L
        val p = latestProfile
        if (today <= p.lastDailyClaimDay) {
            emitToast(
                msg = if (ar()) "تم استلام مكافأة اليوم بالفعل" else "Daily reward already claimed",
                isError = false,
                title = if (ar()) "المكافأة اليومية" else "Daily Reward",
                severity = FeedbackSeverity.INFO
            )
            return
        }
        val txId = tryAcquirePurchaseLock("daily:$today") ?: return
        val streak = if (today == p.lastDailyClaimDay + 1L) p.dailyStreak + 1L else 1L
        val cashBonus = 150L + (streak.coerceAtMost(7L) * 40L)
        val gemBonus = if (streak % 3L == 0L) 3L else 1L
        if (gameServerClient.state.value.connected) {
            // Atomic server-authoritative claim: success toast fires only on tx_ok confirmation!
            gameServerClient.claimDailyReward(txId)
            scheduleLockSafetyRelease(txId)
            emitToast(
                msg = if (ar()) "جارٍ استلام وتأكيد المكافأة اليومية..." else "Confirming daily reward...",
                isError = false,
                title = if (ar()) "المكافأة اليومية" else "Daily Reward",
                severity = FeedbackSeverity.INFO
            )
        } else {
            // Offline atomic commit to durable local save store with pendingSync = true
            val updated = p.copy(
                cash = p.cash + cashBonus,
                gems = p.gems + gemBonus,
                dailyStreak = streak,
                lastDailyClaimDay = today,
                scrap = p.scrap + 2L
            ).withOperation("DAILY_REWARD:D$today:S$streak:+$cashBonus")
            latestProfile = updated
            localSaveStore?.save(updated, pendingSync = true)
            _offlineProfileState.value = UiState.Success(updated)
            releasePurchaseLock(txId)
            emitToast(
                msg = if (ar()) "مكافأة اليوم #$streak: +$cashBonus$ و+$gemBonus جواهر (+2 خردة)"
                else "Day $streak Reward: +$$cashBonus, +$gemBonus gems (+2 scrap)",
                isError = false,
                title = if (ar()) "تم استلام المكافأة" else "Reward Claimed",
                severity = FeedbackSeverity.SUCCESS
            )
        }
    }

    // --- Online Co-op & PvP ---
    fun createOnlineRoom(mode: String, pvpFormat: String, stage: Int) {
        val repo = roomRepo ?: run {
            emitToast(if (ar()) "سجّل الدخول أو اتصل بالإنترنت لإنشاء غرفة" else "Sign in to create an online room", true)
            return
        }
        val zone = ZoneId.forStage(stage)
        viewModelScope.launch {
            repo.createRoom(latestProfile.displayName, mode, pvpFormat, stage, zone, 4)
                .onSuccess { roomId ->
                    attachRoom(roomId)
                    emitToast(if (ar()) "تم إنشاء الغرفة" else "Room created")
                }
                .onFailure {
                    emitToast(if (ar()) "فشل إنشاء الغرفة: ${it.localizedMessage}" else "Create failed: ${it.localizedMessage}", true)
                }
        }
    }

    fun joinOnlineRoom(room: OnlineRoom) {
        val repo = roomRepo ?: return
        viewModelScope.launch {
            repo.joinRoom(room, latestProfile.displayName)
                .onSuccess {
                    attachRoom(room.id)
                    emitToast(if (ar()) "تم الانضمام للغرفة" else "Joined room")
                }
                .onFailure {
                    emitToast(if (ar()) "فشل الانضمام: ${it.localizedMessage}" else "Join failed: ${it.localizedMessage}", true)
                }
        }
    }

    fun leaveOnlineRoom() {
        val room = _onlineState.value.activeRoom ?: return
        val repo = roomRepo ?: return
        activeRoomJob?.cancel()
        roomSyncJob?.cancel()
        viewModelScope.launch {
            repo.leaveRoom(room)
            _onlineState.update { it.copy(activeRoom = null, roomStates = emptyList(), roomEvents = emptyList()) }
        }
    }

    fun startOnlineRoom() {
        val room = _onlineState.value.activeRoom ?: return
        val repo = roomRepo ?: return
        viewModelScope.launch {
            repo.startRoomMatch(room.id).onSuccess {
                launchStage(room.stageNumber.toInt(), roomId = room.id)
            }
        }
    }

    fun sendAllyHealGift() {
        val room = _onlineState.value.activeRoom ?: return
        val repo = roomRepo ?: return
        if (latestProfile.medkits <= 0) {
            emitToast(if (ar()) "لا تملك علاجاً للإرسال" else "No medkits to gift", true); return
        }
        persist(latestProfile.copy(medkits = latestProfile.medkits - 1))
        viewModelScope.launch {
            repo.sendRoomEvent(room, "HEAL_GIFT", "", 40)
                .onSuccess { emitToast(if (ar()) "تم إرسال العلاج للفريق!" else "Heal sent to squad!") }
        }
    }

    fun sendAllyAmmoGift() {
        val room = _onlineState.value.activeRoom ?: return
        val repo = roomRepo ?: return
        val w = latestProfile.weaponEnum()
        val curAmmo = latestProfile.ammoFor(w)
        if (curAmmo < 12) {
            emitToast(if (ar()) "تحتاج 12 طلقة على الأقل للإرسال" else "Need at least 12 ammo to gift", true); return
        }
        val nextAmmo = latestProfile.ammoReserve.toMutableMap().apply {
            put(w.name, (curAmmo - 12).toLong().coerceAtLeast(0L))
        }
        persist(latestProfile.copy(ammoReserve = nextAmmo))
        viewModelScope.launch {
            repo.sendRoomEvent(room, "AMMO_GIFT", "", 12)
                .onSuccess { emitToast(if (ar()) "تم إرسال +12 ذخيرة للفريق!" else "Sent +12 ammo to squad!") }
        }
    }

    fun syncLinkedAccount(
        displayName: String,
        photoUrl: String,
        providers: List<String>,
        facebookId: String,
        fbAccessToken: String = "",
        linkedProviderLabel: String = ""
    ) {
        val p = latestProfile
        val mergedProviders = (p.authProviders + providers).filter { it.isNotBlank() }.distinct().take(6)
        val mergedFbId = p.facebookId.ifBlank { facebookId.trim().take(64) }
        val mergedPhoto = p.photoUrl.ifBlank { photoUrl.trim().take(500) }
        val mergedName = if (p.displayName.isBlank() || p.displayName == "Survivor") {
            displayName.trim().ifBlank { "Survivor" }.take(40)
        } else p.displayName
        val label = when {
            linkedProviderLabel.isNotBlank() -> linkedProviderLabel
            fbAccessToken.isNotBlank() || providers.contains("facebook.com") -> "Facebook"
            providers.contains("apple.com") -> "Apple"
            providers.contains("google.com") -> "Google"
            else -> "Account"
        }
        persist(
            p.copy(
                displayName = mergedName,
                photoUrl = mergedPhoto,
                facebookId = mergedFbId,
                authProviders = mergedProviders
            ),
            "تم ربط حساب $label بنفس معرّف اللاعب!",
            "$label account linked to your Player ID!"
        )
        if (fbAccessToken.isNotBlank()) {
            gameServerClient.linkFacebook(fbAccessToken)
        }
    }

    // --- Silent Automatic Online Connection ---
    fun autoConnectGameServer() {
        if (offlineMode) return
        val p = latestProfile
        gameServerClient.autoConnect(
            uid = currentUserId,
            selectedCharacter = p.selectedCharacter,
            displayName = p.displayName,
            photoUrl = p.photoUrl,
            providers = p.authProviders,
            fbAccessToken = com.example.data.FacebookAuthBridge.currentActiveToken()
        )
    }

    fun connectGameServer(url: String) {
        val p = latestProfile
        gameServerClient.connect(
            rawUrl = url,
            uid = currentUserId,
            selectedCharacter = p.selectedCharacter,
            displayName = p.displayName,
            photoUrl = p.photoUrl,
            providers = p.authProviders,
            fbAccessToken = com.example.data.FacebookAuthBridge.currentActiveToken()
        )
    }

    fun disconnectGameServer() {
        gameServerClient.disconnect()
    }

    fun createAccountLinkCode() {
        gameServerClient.createAccountLinkCode()
    }

    fun redeemAccountLinkCode(code: String) {
        gameServerClient.redeemAccountLinkCode(code)
    }

    fun clearLinkCodeFeedback() {
        gameServerClient.clearLinkCodeFeedback()
    }

    fun migrateGuestLocalProgress() {
        if (offlineMode) {
            emitToast(
                msg = if (ar()) "سجّل الدخول بحساب سحابي أولاً لنقل حفظ الضيف." else "Sign in with a cloud account first to merge Guest progress.",
                isError = true,
                title = if (ar()) "وضع الضيف" else "Guest Mode",
                severity = FeedbackSeverity.WARNING
            )
            return
        }
        val guest = localSaveStore?.load(LocalSaveStore.OFFLINE_USER_ID)
        if (guest == null) {
            emitToast(
                msg = if (ar()) "لا يوجد حفظ ضيف محلي يحتاج للدمج." else "No local Guest progress found to merge.",
                title = if (ar()) "معلومة" else "Info",
                severity = FeedbackSeverity.INFO
            )
            return
        }
        val merged = LocalSaveStore.mergeOfflineAndCloud(
            local = guest.copy(userId = currentUserId, playerId = latestProfile.playerId),
            cloud = latestProfile,
            preferLocalBalances = false
        ).copy(
            ownedWeapons = (latestProfile.ownedWeapons + guest.ownedWeapons).distinct().ifEmpty { listOf("RED9") },
            ownedEquipment = (latestProfile.ownedEquipment + guest.ownedEquipment).distinct(),
            clearedStages = (latestProfile.clearedStages + guest.clearedStages).distinct().sorted(),
            highestStage = maxOf(latestProfile.highestStage, guest.highestStage).coerceIn(1L, 400L),
            backpackTier = maxOf(latestProfile.backpackTier, guest.backpackTier).coerceIn(1L, 6L)
        )
        persist(
            merged,
            okMsgAr = "تم دمج حفظ الضيف المحلي في حسابك (${merged.playerId}) بدون تكرار!",
            okMsgEn = "Merged local Guest progress into ${merged.playerId} with zero duplicates!"
        )
        if (gameServerClient.state.value.connected) {
            gameServerClient.syncInventory(merged, initialSeed = false)
        }
    }

    fun selectServerRegion(region: String) {
        gameServerClient.selectRegion(region)
    }

    fun addFriendByCode(code: String) {
        gameServerClient.addFriendByCode(code)
    }

    fun sendFriendRequestByPlayerId(targetPlayerId: String) {
        if (!gameServerClient.state.value.connected) {
            emitToast(
                if (ar()) "جارٍ الاتصال باللعب الجماعي، حاول بعد لحظة" else "Connecting to online play, please try again shortly",
                isError = true
            )
            return
        }
        gameServerClient.sendFriendRequestByPlayerId(targetPlayerId)
    }

    fun searchPlayers(query: String) {
        if (!gameServerClient.state.value.connected) return
        gameServerClient.searchPlayers(query)
    }

    fun clearPlayerSearch() {
        gameServerClient.clearPlayerSearch()
    }

    fun acceptFriendRequest(fromUid: String) {
        gameServerClient.acceptFriendRequest(fromUid)
    }

    fun rejectFriendRequest(fromUid: String) {
        gameServerClient.rejectFriendRequest(fromUid)
    }

    fun removeFriend(friendUid: String) {
        gameServerClient.removeFriend(friendUid)
    }

    fun inviteFriendToRoom(targetUid: String) {
        gameServerClient.inviteFriend(targetUid)
    }

    fun respondRoomInvite(inviteId: String, accept: Boolean) {
        gameServerClient.respondInvite(inviteId, accept, latestProfile.equippedWeapon)
    }

    fun requestMatchmake(mode: String, cancel: Boolean = false) {
        if (!gameServerClient.state.value.connected) {
            emitToast(
                if (ar()) "جارٍ الاتصال باللعب الجماعي، حاول بعد لحظة" else "Connecting to online play, please try again shortly",
                isError = true
            )
            return
        }
        gameServerClient.requestMatchmake(
            mode = mode,
            stage = latestProfile.highestStage.toInt(),
            weaponId = latestProfile.equippedWeapon,
            name = latestProfile.displayName,
            cancel = cancel
        )
    }

    fun joinServerByInviteCode(code: String, password: String = "") {
        gameServerClient.joinByInviteCode(code, latestProfile.equippedWeapon, latestProfile.displayName, password)
    }

    fun joinPublicRoom(roomId: String, password: String = "") {
        gameServerClient.joinPublicRoom(roomId, latestProfile.equippedWeapon, latestProfile.displayName, password)
    }

    fun refreshPublicRooms(mode: String = "ALL", pvpFormat: String = "ALL", query: String = "") {
        gameServerClient.listRooms(mode = mode, pvpFormat = pvpFormat, query = query)
    }

    fun switchSquadTeam(team: String) {
        gameServerClient.switchTeam(team)
    }

    fun setSquadReady(ready: Boolean) {
        gameServerClient.setReady(ready)
    }

    fun kickSquadMember(targetUid: String) {
        gameServerClient.kickMember(targetUid)
    }

    fun transferSquadLeader(newHostUid: String) {
        gameServerClient.transferLeader(newHostUid)
    }

    fun startServerRoom() {
        gameServerClient.startServerRoom()
    }

    fun leaveServerRoom() {
        gameServerClient.leaveServerRoom()
    }

    fun createServerRoom(mode: String, pvpFormat: String, stage: Int) {
        createAdvancedServerRoom(
            mode = mode,
            pvpFormat = pvpFormat,
            stage = stage,
            roomName = "",
            isPublic = true,
            joinPolicy = "OPEN",
            password = "",
            minPlayersToStart = if (mode == "PVP") 2 else 1
        )
    }

    fun createAdvancedServerRoom(
        mode: String,
        pvpFormat: String,
        stage: Int,
        roomName: String,
        isPublic: Boolean,
        joinPolicy: String,
        password: String,
        minPlayersToStart: Int
    ) {
        if (!gameServerClient.state.value.connected) {
            emitToast(
                if (ar()) "جارٍ الاتصال باللعب الجماعي، حاول بعد لحظة" else "Connecting to online play, please try again shortly",
                isError = true
            )
            return
        }
        gameServerClient.createServerRoom(
            mode = mode,
            pvpFormat = pvpFormat,
            stage = stage,
            weaponId = latestProfile.equippedWeapon,
            name = latestProfile.displayName,
            roomName = roomName,
            isPublic = isPublic,
            joinPolicy = joinPolicy,
            password = password,
            minPlayersToStart = minPlayersToStart
        )
    }

    fun askOnlineAiVoice(
        query: String,
        langCode: String,
        contextJson: org.json.JSONObject,
        onResult: (reply: String?, errorCode: String?) -> Unit
    ) {
        gameServerClient.askOnlineAiVoice(query, langCode, contextJson, onResult)
    }

    fun updateAudioVolumes(sfx: Float, ambient: Float, voiceAi: Float) {
        val next = _controlSettings.value.copy(
            sfxVolume = sfx.coerceIn(0f, 1f),
            ambientVolume = ambient.coerceIn(0f, 1f),
            voiceAiVolume = voiceAi.coerceIn(0f, 1f)
        )
        soundEngine.sfxVolume = next.sfxVolume
        soundEngine.ambientVolume = next.ambientVolume
        soundEngine.voiceAiVolume = next.voiceAiVolume
        saveDeviceSettings(next)
    }

    fun updateWeatherSettings(weatherPref: String, dayNightEnabled: Boolean) {
        val normalized = weatherPref.uppercase().takeIf { it in setOf("AUTO", "CLEAR", "RAIN", "FOG", "STORM") } ?: "AUTO"
        saveDeviceSettings(_controlSettings.value.copy(weatherPreference = normalized, dayNightEnabled = dayNightEnabled))
    }

    private fun attachRoom(roomId: String) {
        val repo = roomRepo ?: return
        activeRoomJob?.cancel()
        lastProcessedEventIds.clear()
        activeRoomJob = viewModelScope.launch {
            launch {
                repo.observeRoom(roomId)
                    .catch { Log.w(TAG, "room observe err", it) }
                    .collect { r ->
                        _onlineState.update { it.copy(activeRoom = r) }
                        if (r != null && r.status == "PLAYING" && _activeMatch.value == null) {
                            launchStage(r.stageNumber.toInt(), roomId = r.id)
                        }
                    }
            }
            launch {
                repo.observeRoomStates(roomId, currentUserId)
                    .catch { Log.w(TAG, "room states err", it) }
                    .collect { states ->
                        _onlineState.update { it.copy(roomStates = states) }
                        simulation.updateRemotePlayers(states, currentUserId)
                    }
            }
            launch {
                repo.observeRoomEvents(roomId, currentUserId)
                    .catch { Log.w(TAG, "room events err", it) }
                    .collect { events ->
                        _onlineState.update { it.copy(roomEvents = events) }
                        events.forEach { ev ->
                            if (ev.senderId != currentUserId && lastProcessedEventIds.add(ev.id)) {
                                when (ev.kind) {
                                    "HEAL_GIFT" -> simulation.applyIncomingHeal(ev.amount.toInt())
                                    "AMMO_GIFT" -> simulation.applyIncomingAmmo(ev.amount.toInt())
                                    "PVP_HIT" -> if (ev.targetId == currentUserId) {
                                        simulation.applyIncomingPvpDamage(ev.amount.toInt())
                                    }
                                }
                            }
                        }
                    }
            }
        }
    }

    private fun startRoomSyncLoop() {
        val repo = roomRepo ?: return
        roomSyncJob?.cancel()
        roomSyncJob = viewModelScope.launch {
            while (true) {
                delay(700L)
                val room = _onlineState.value.activeRoom ?: break
                val snap = _hudState.value
                val idx = room.memberUids.indexOf(currentUserId).coerceAtLeast(0)
                val team = if (com.example.game.model.isTeamPvpFormat(room.pvpFormat) && idx % 2 == 1) "B" else "A"
                repo.syncPlayerState(
                    room,
                    RoomPlayerState(
                        userId = currentUserId,
                        memberUids = room.memberUids,
                        displayName = latestProfile.displayName,
                        gender = latestProfile.selectedGender,
                        selectedCharacter = latestProfile.selectedCharacter,
                        equippedWeapon = snap.equippedWeapon.name,
                        team = team,
                        x = snap.playerX.toDouble(),
                        y = 0.0,
                        z = snap.playerZ.toDouble(),
                        yaw = snap.playerYaw.toDouble(),
                        hp = snap.hp.toLong(),
                        maxHp = snap.maxHp.toLong(),
                        score = snap.score.toLong(),
                        kills = snap.kills.toLong(),
                        alive = snap.hp > 0
                    )
                )
                gameServerClient.syncPlayerState(
                    x = snap.playerX, y = 0f, z = snap.playerZ,
                    yaw = snap.playerYaw, hp = snap.hp, weaponId = snap.equippedWeapon.name
                )
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        activeRoomJob?.cancel()
        roomSyncJob?.cancel()
        voiceController?.release()
        gameServerClient.release()
        soundEngine.release()
    }

    companion object {
        private const val TAG = "GameViewModel"
    }
}
