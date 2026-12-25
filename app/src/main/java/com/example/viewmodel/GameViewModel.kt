package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.GameServerClient
import com.example.data.LocalSaveStore
import com.example.data.OnlineRoomRepository
import com.example.data.PlayerRepository
import com.example.data.ServerInventorySnapshot
import com.example.data.generateStablePlayerId
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import com.example.engine.GameSimulation
import com.example.engine.HudSnapshot
import com.example.engine.SimMatchSummary
import com.example.engine.SoundEngine
import com.example.game.model.AppLanguage
import com.example.game.model.BackpackTier
import com.example.game.model.CampaignCatalog
import com.example.game.model.CharacterPreset
import com.example.game.model.ControlAndGraphicsSettings
import com.example.game.model.CraftRecipeId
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
    initialFacebookId: String = ""
) : ViewModel() {

    val deviceCapabilities: DeviceCapabilities = deviceSettingsStore.capabilities
    private val _controlSettings = MutableStateFlow(deviceSettingsStore.load())
    val controlSettings: StateFlow<ControlAndGraphicsSettings> = _controlSettings.asStateFlow()

    val soundEngine = SoundEngine()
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

    private val purchaseLock = Any()
    private val inFlightPurchaseKeys = mutableSetOf<String>()
    private val inFlightTxIds = ConcurrentHashMap<String, String>()
    private val _purchaseInProgress = MutableStateFlow(false)
    val purchaseInProgress: StateFlow<Boolean> = _purchaseInProgress.asStateFlow()
    @Volatile private var initialServerSyncSent = false

    val gameServerClient = GameServerClient(
        onGiftReceived = { kind, amount ->
            if (kind == "AMMO") simulation.applyIncomingAmmo(amount)
            else simulation.applyIncomingHeal(amount)
        },
        onPvpDamage = { dmg -> simulation.applyIncomingPvpDamage(dmg) },
        onInventoryRestored = { snap -> handleServerInventoryRestored(snap) },
        onPurchaseConfirmed = { txId, snap, duplicate -> handleServerPurchaseConfirmed(txId, snap, duplicate) },
        onPurchaseRejected = { txId, reason -> handleServerPurchaseRejected(txId, reason) }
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
                val pending = localSaveStore?.hasPendingSync(currentUserId) == true
                val inFlight = hasInFlightPurchases()
                val resolved = if (pending || inFlight) {
                    LocalSaveStore.mergeOfflineAndCloud(localProf, cloudProf, preferLocalBalances = true)
                } else {
                    LocalSaveStore.mergeOfflineAndCloud(localProf, cloudProf, preferLocalBalances = false)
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
                    val localPending = localSaveStore?.takeIf { it.hasPendingSync(currentUserId) }?.load(currentUserId)
                    if (localPending != null) {
                        val merged = LocalSaveStore.mergeOfflineAndCloud(localPending, cloud, preferLocalBalances = true)
                        latestProfile = merged
                        localSaveStore.save(merged, pendingSync = true)
                        _offlineProfileState.value = UiState.Success(merged)
                        playerRepo.updateProfile(merged).onSuccess {
                            if (!hasInFlightPurchases()) localSaveStore.markSynced(currentUserId)
                        }
                    } else {
                        val merged = LocalSaveStore.mergeOfflineAndCloud(latestProfile, cloud, preferLocalBalances = hasInFlightPurchases())
                        latestProfile = merged
                        localSaveStore?.save(merged, pendingSync = hasInFlightPurchases())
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
                }.onFailure {
                    emitToast("تعذر مزامنة الملف السحابي — يعمل بالحفظ المحلي مؤقتاً", isError = true)
                }
            }
            observeWaitingRooms()
        }
        viewModelScope.launch {
            gameServerClient.state.collect { s ->
                _onlineState.update { it.copy(serverState = s) }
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
    }

    fun dismissToast() {
        _toast.value = null
    }

    private fun emitToast(msg: String, isError: Boolean = false) {
        _toast.value = GameFeedbackToast(msg, isError, System.nanoTime())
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
            backpackTier = maxOf(base.backpackTier, snap.backpackTier).coerceIn(1L, 4L),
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
            operationLog = (base.operationLog + snap.operationLog).distinct().takeLast(PlayerProfile.MAX_OPERATION_LOG_ENTRIES)
        )
        return LocalSaveStore.mergeOfflineAndCloud(
            local = base,
            cloud = snapProfile,
            preferLocalBalances = !authoritativeBalances
        )
    }

    private fun handleServerInventoryRestored(snap: ServerInventorySnapshot) {
        val pendingLocal = localSaveStore?.hasPendingSync(currentUserId) == true || hasInFlightPurchases()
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
            else -> if (ar()) "تعذر إتمام الشراء ($reason)" else "Purchase rejected ($reason)"
        }
        emitToast(msg, isError = true)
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
                preferLocalBalances = localSaveStore.hasPendingSync(currentUserId)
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
                    val merged = LocalSaveStore.mergeOfflineAndCloud(latestProfile, cloud, preferLocalBalances = false)
                    latestProfile = merged
                    localSaveStore?.save(merged, pendingSync = false)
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
                    if (!hasInFlightPurchases()) {
                        localSaveStore?.markSynced(currentUserId)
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
        val updatedAmmo = p.ammoReserve.toMutableMap()
        summary.ammoRemaining.forEach { (k, v) -> updatedAmmo[k] = v.toLong().coerceAtLeast(0L) }

        val updatedCleared = if (summary.victory) {
            (p.clearedStages + summary.stage.toLong()).distinct().sorted()
        } else p.clearedStages

        val updatedBosses = if (summary.victory && summary.isBossStage && summary.bossDefeated) {
            (p.bossDefeatedStages + summary.stage.toLong()).distinct().sorted()
        } else p.bossDefeatedStages

        val nextHighest = if (summary.victory && !summary.isReplay && summary.stage >= p.highestStage.toInt()) {
            val canAdvance = !summary.isBossStage || summary.bossDefeated
            if (canAdvance) (summary.stage + 1L).coerceAtMost(CampaignCatalog.TOTAL_STAGES.toLong()) else p.highestStage
        } else p.highestStage

        val updatedTreasures = p.treasures.toMutableMap()
        if (!summary.isReplay) {
            summary.treasuresFound.forEach { (k, v) ->
                updatedTreasures[k] = (updatedTreasures[k] ?: 0L) + v.toLong()
            }
        }

        val totalKills = p.totalKills + summary.kills.toLong()
        val bossesDefeated = p.bossesDefeated + (if (summary.bossDefeated && !summary.isReplay) 1L else 0L)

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

        var next = p.copy(
            cash = p.cash + (if (summary.isReplay) 0L else summary.cashEarned.toLong()),
            gems = p.gems + (if (summary.isReplay) 0L else summary.gemsEarned.toLong()),
            highestStage = nextHighest,
            clearedStages = updatedCleared,
            bossDefeatedStages = updatedBosses,
            ammoReserve = updatedAmmo,
            medkits = summary.medkitsRemaining.toLong().coerceAtLeast(0L),
            grenades = summary.grenadesRemaining.toLong().coerceAtLeast(0L),
            foodRations = summary.foodRationsRemaining.toLong().coerceAtLeast(0L),
            waterBottles = summary.waterBottlesRemaining.toLong().coerceAtLeast(0L),
            scrap = p.scrap + (if (summary.isReplay) 0L else summary.scrapEarned.toLong()),
            gunpowder = p.gunpowder + (if (summary.isReplay) 0L else summary.gunpowderEarned.toLong()),
            herbs = p.herbs + (if (summary.isReplay) 0L else summary.herbsEarned.toLong()),
            electronics = p.electronics + (if (summary.isReplay) 0L else summary.electronicsEarned.toLong()),
            rareParts = p.rareParts + (if (summary.isReplay) 0L else summary.rarePartsEarned.toLong()),
            treasures = updatedTreasures,
            totalKills = totalKills,
            bossesDefeated = bossesDefeated,
            pvpWins = p.pvpWins + pvpWinInc,
            pvpScore = p.pvpScore + pvpScoreInc
        )
        next = checkAchievements(next).withOperation(
            if (summary.victory) "STAGE_CLEAR:${summary.stage}:H${next.highestStage}" else "STAGE_END:${summary.stage}"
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
        saveDeviceSettings(_controlSettings.value.copy(graphicsTier = tier))
        persist(
            latestProfile.copy(graphicsQuality = tier.cloudFallback.name, graphicsTier = tier.name),
            "تم تطبيق جودة الرسوم: ${tier.nameAr}",
            "Graphics set to: ${tier.nameEn}"
        )
    }

    fun updateTargetFps(fps: Int) {
        val supported = deviceCapabilities.supportedFpsOptions.firstOrNull { it.fps == fps }?.fps ?: 60
        saveDeviceSettings(_controlSettings.value.copy(targetFps = supported))
        emitToast(if (ar()) "معدل الإطارات المستهدف: $supported FPS" else "Target FPS set to $supported")
    }

    fun applyRecommendedPreset() {
        val next = _controlSettings.value.copy(
            graphicsTier = deviceCapabilities.recommendedTier,
            targetFps = deviceCapabilities.recommendedFps
        )
        saveDeviceSettings(next)
        persist(
            latestProfile.copy(graphicsQuality = next.graphicsTier.cloudFallback.name),
            "تم تطبيق الإعداد المقترح: ${next.graphicsTier.nameAr} • ${next.targetFps} FPS",
            "Applied recommended: ${next.graphicsTier.nameEn} • ${next.targetFps} FPS"
        )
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

    fun resetHudLayout() {
        saveDeviceSettings(_controlSettings.value.copy(buttonOffsets = emptyMap(), buttonScale = 1.0f))
        emitToast(if (ar()) "تم إعادة تعيين أماكن الأزرار" else "HUD layout reset to default")
    }

    fun updateShadowQuality(level: Int) {
        saveDeviceSettings(_controlSettings.value.copy(shadowQualityOverride = level.coerceIn(-1, 3)))
    }

    fun updateTextureQuality(level: Int) {
        saveDeviceSettings(_controlSettings.value.copy(textureQualityOverride = level.coerceIn(-1, 3)))
    }

    fun updateDrawDistanceScale(scale: Float) {
        saveDeviceSettings(_controlSettings.value.copy(drawDistanceScale = scale.coerceIn(0.6f, 1.35f)))
    }

    fun updateFxQualityScale(scale: Float) {
        saveDeviceSettings(_controlSettings.value.copy(fxQualityScale = scale.coerceIn(0.25f, 1.5f)))
    }

    fun updateLightingQuality(level: Int) {
        saveDeviceSettings(_controlSettings.value.copy(lightingQuality = level.coerceIn(-1, 2)))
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

    // --- Weapons, Upgrades, Shop & Backpacks ---
    fun buyWeapon(weapon: WeaponId, specialOffer: Boolean = false) {
        val p = latestProfile
        if (p.ownsWeapon(weapon)) return
        if (p.remainingBackpackSlots() < 2) {
            emitToast(if (ar()) "الحقيبة ممتلئة! قم بترقيتها أولاً" else "Backpack full! Upgrade it first", true)
            return
        }
        val useOffer = specialOffer && weapon == GameCatalog.specialOfferWeapon
        val price = if (useOffer) GameCatalog.SPECIAL_OFFER_DISCOUNT_PRICE else weapon.price
        if (p.cash < price) {
            emitToast(if (ar()) "رصيد النقود غير كافٍ" else "Insufficient cash", true)
            return
        }
        val txId = tryAcquirePurchaseLock("weapon:${weapon.name}") ?: return
        val nextWeapons = (p.ownedWeapons + weapon.name).distinct()
        val nextOrder = (p.weaponBagOrder + nextWeapons).distinct()
        val nextUpgrades = p.weaponUpgrades.toMutableMap().apply { put(weapon.name, PlayerProfile.defaultStatMap()) }
        val nextAmmo = p.ammoReserve.toMutableMap().apply { put(weapon.name, weapon.startingReserve.toLong()) }
        val now = maxOf(System.currentTimeMillis(), p.loadoutModifiedAt + 1L)
        val fillSecondary = p.secondaryWeaponSlot.isBlank() && p.primaryWeaponSlot != weapon.name
        val next = checkAchievements(
            p.copy(
                cash = p.cash - price,
                ownedWeapons = nextWeapons,
                equippedWeapon = weapon.name,
                primaryWeaponSlot = if (fillSecondary) p.primaryWeaponSlot.ifBlank { p.equippedWeapon } else weapon.name,
                secondaryWeaponSlot = if (fillSecondary) weapon.name else p.secondaryWeaponSlot,
                activeSlot = if (fillSecondary) 2 else 1,
                weaponBagOrder = nextOrder,
                loadoutModifiedAt = now,
                weaponUpgrades = nextUpgrades,
                ammoReserve = nextAmmo
            )
        ).withOperation("BUY_WEAPON:${weapon.name}:$price")
        persist(next, "تم شراء ${weapon.nameAr} وحفظه (${next.playerId})!", "Purchased & saved ${weapon.nameEn} (${next.playerId})!")
        if (gameServerClient.state.value.connected) {
            gameServerClient.buyWeapon(txId, weapon.name, useOffer)
            gameServerClient.equipWeapon(weapon.name, next.activeSlot, now)
            scheduleLockSafetyRelease(txId)
        } else {
            releasePurchaseLock(txId)
        }
    }

    fun equipWeapon(weapon: WeaponId) {
        equipWeaponInSlot(weapon, latestProfile.activeSlot)
    }

    /** Strictly enforces a 2-weapon combat loadout (Slot 1 & Slot 2 only; never a 3rd). */
    fun equipWeaponInSlot(weapon: WeaponId, slot: Int) {
        val p = latestProfile
        if (!p.ownsWeapon(weapon)) {
            emitToast(if (ar()) "يجب شراء السلاح أولاً" else "Buy this weapon first", true)
            return
        }
        val targetSlot = slot.coerceIn(1, 2)
        val curPrimary = p.primaryWeaponSlot.ifBlank { p.equippedWeapon }
        val curSecondary = p.secondaryWeaponSlot
        val nextPrimary: String
        val nextSecondary: String
        if (targetSlot == 1) {
            nextPrimary = weapon.name
            nextSecondary = if (curSecondary == weapon.name) curPrimary.takeIf { it != weapon.name }.orEmpty() else curSecondary
        } else {
            nextPrimary = if (curPrimary == weapon.name) curSecondary.ifBlank { weapon.name } else curPrimary
            nextSecondary = if (nextPrimary == weapon.name) "" else weapon.name
        }
        val now = maxOf(System.currentTimeMillis(), p.loadoutModifiedAt + 1L)
        val nextOrder = p.orderedOwnedWeapons().map { it.name }
        val updated = p.copy(
            equippedWeapon = weapon.name,
            primaryWeaponSlot = nextPrimary,
            secondaryWeaponSlot = nextSecondary,
            activeSlot = targetSlot,
            weaponBagOrder = nextOrder,
            loadoutModifiedAt = now
        )
        persist(
            updated,
            "تم تجهيز ${weapon.nameAr} في الخانة $targetSlot",
            "Equipped ${weapon.nameEn} in Slot $targetSlot"
        )
        gameServerClient.equipWeapon(weapon.name, targetSlot, now)
    }

    /** Directly swaps the weapons inside Slot 1 and Slot 2 and persists immediately. */
    fun swapEquippedSlots() {
        val p = latestProfile
        val s1 = p.slotWeapon(1) ?: return
        val s2 = p.slotWeapon(2) ?: run {
            swapActiveWeaponSlot()
            return
        }
        val now = maxOf(System.currentTimeMillis(), p.loadoutModifiedAt + 1L)
        val nextEquipped = if (p.activeSlot == 1) s2.name else s1.name
        val nextOrder = p.orderedOwnedWeapons().map { it.name }.toMutableList()
        val i1 = nextOrder.indexOf(s1.name)
        val i2 = nextOrder.indexOf(s2.name)
        if (i1 >= 0 && i2 >= 0) {
            nextOrder[i1] = s2.name
            nextOrder[i2] = s1.name
        }
        val updated = p.copy(
            primaryWeaponSlot = s2.name,
            secondaryWeaponSlot = s1.name,
            equippedWeapon = nextEquipped,
            weaponBagOrder = nextOrder,
            loadoutModifiedAt = now
        )
        persist(
            updated,
            "تم تبديل موضعي الخانة 1 و 2",
            "Swapped Slot 1 & Slot 2 weapons"
        )
        gameServerClient.swapWeaponSlots(now)
    }

    fun swapActiveWeaponSlot() {
        val p = latestProfile
        val nextSlot = if (p.activeSlot == 1) 2 else 1
        val resolvedSlot = if (p.slotWeapon(nextSlot) != null) nextSlot else 1
        val target = p.slotWeapon(resolvedSlot) ?: p.slotWeapon(1) ?: return
        val now = maxOf(System.currentTimeMillis(), p.loadoutModifiedAt + 1L)
        persist(
            p.copy(
                equippedWeapon = target.name,
                activeSlot = resolvedSlot,
                loadoutModifiedAt = now
            ),
            "تم التبديل إلى ${target.nameAr}",
            "Switched to ${target.nameEn}"
        )
        gameServerClient.equipWeapon(target.name, resolvedSlot, now)
    }

    /** Reorders owned weapons inside the backpack without dropping or duplicating any weapon. */
    fun reorderWeaponBag(newOrder: List<WeaponId>) {
        val p = latestProfile
        val ownedSet = p.ownedWeapons.toSet()
        val sanitized = buildList {
            newOrder.forEach { if (it.name in ownedSet && !contains(it.name)) add(it.name) }
            p.ownedWeapons.forEach { if (it in ownedSet && !contains(it)) add(it) }
        }
        if (sanitized == p.orderedOwnedWeapons().map { it.name }) return
        val now = maxOf(System.currentTimeMillis(), p.loadoutModifiedAt + 1L)
        persist(
            p.copy(weaponBagOrder = sanitized, loadoutModifiedAt = now),
            "تم حفظ ترتيب الأسلحة",
            "Saved weapon order"
        )
        gameServerClient.reorderWeaponBag(sanitized, now)
    }

    fun moveWeaponInBag(weapon: WeaponId, delta: Int) {
        val current = latestProfile.orderedOwnedWeapons().toMutableList()
        val idx = current.indexOf(weapon)
        if (idx < 0) return
        val targetIdx = (idx + delta).coerceIn(0, current.lastIndex)
        if (targetIdx == idx) return
        val item = current.removeAt(idx)
        current.add(targetIdx, item)
        reorderWeaponBag(current)
    }

    fun dropAmmo(weapon: WeaponId, amount: Int) {
        val p = latestProfile
        val have = p.ammoFor(weapon)
        val dropQty = amount.coerceIn(0, have)
        if (dropQty <= 0) return
        val nextAmmo = p.ammoReserve.toMutableMap().apply {
            val left = (have - dropQty).toLong().coerceAtLeast(0L)
            if (left > 0L) put(weapon.name, left) else remove(weapon.name)
        }
        persist(
            p.copy(ammoReserve = nextAmmo),
            "تم إسقاط $dropQty طلقة (${weapon.nameAr})",
            "Dropped $dropQty ${weapon.nameEn} rounds"
        )
    }

    fun splitAmmo(weapon: WeaponId, splitAmount: Int): Int {
        val p = latestProfile
        val have = p.ammoFor(weapon)
        if (have < 2) return 0
        val dropQty = splitAmount.coerceIn(1, have - 1)
        dropAmmo(weapon, dropQty)
        return have - dropQty
    }

    fun splitGrenades(splitAmount: Int): Int {
        val p = latestProfile
        val have = p.grenades.toInt()
        if (have < 2) return 0
        val dropQty = splitAmount.coerceIn(1, have - 1)
        discardItem("GRENADE", dropQty)
        return have - dropQty
    }

    fun discardItem(itemKey: String, amount: Int = 1) {
        val p = latestProfile
        val qty = amount.coerceAtLeast(1).toLong()
        val next = when (itemKey) {
            "MEDKIT" -> p.copy(medkits = (p.medkits - qty).coerceAtLeast(0L))
            "GRENADE" -> p.copy(grenades = (p.grenades - qty).coerceAtLeast(0L))
            "FOOD" -> p.copy(foodRations = (p.foodRations - qty).coerceAtLeast(0L))
            "WATER" -> p.copy(waterBottles = (p.waterBottles - qty).coerceAtLeast(0L))
            "SCRAP" -> p.copy(scrap = (p.scrap - qty).coerceAtLeast(0L))
            "GUNPOWDER" -> p.copy(gunpowder = (p.gunpowder - qty).coerceAtLeast(0L))
            "HERBS" -> p.copy(herbs = (p.herbs - qty).coerceAtLeast(0L))
            "ELECTRONICS" -> p.copy(electronics = (p.electronics - qty).coerceAtLeast(0L))
            "RARE_PARTS" -> p.copy(rareParts = (p.rareParts - qty).coerceAtLeast(0L))
            else -> return
        }.withOperation("DROP:$itemKey:$qty")
        persist(next, "تم التخلص من $qty عنصر", "Discarded $qty item(s)")
    }

    fun consumeFoodFromBag() {
        val p = latestProfile
        if (p.foodRations <= 0L) return
        val next = p.copy(foodRations = (p.foodRations - 1L).coerceAtLeast(0L)).withOperation("USE_FOOD:1")
        persist(next, "تم تناول حصة طعام (المتبقي ${next.foodRations})", "Used food ration (${next.foodRations} left)")
    }

    fun consumeWaterFromBag() {
        val p = latestProfile
        if (p.waterBottles <= 0L) return
        val next = p.copy(waterBottles = (p.waterBottles - 1L).coerceAtLeast(0L)).withOperation("USE_WATER:1")
        persist(next, "تم شرب زجاجة ماء (المتبقي ${next.waterBottles})", "Used water bottle (${next.waterBottles} left)")
    }

    fun useMedkitFromBag() {
        val p = latestProfile
        if (p.medkits <= 0L) return
        val next = p.copy(medkits = (p.medkits - 1L).coerceAtLeast(0L)).withOperation("USE_MEDKIT:1")
        persist(next, "تم استخدام حقيبة إسعافات (المتبقي ${next.medkits})", "Used medkit (${next.medkits} left)")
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
        val p = latestProfile
        if (tier.tier <= p.backpackTier.toInt()) return
        if (p.cash < tier.price) {
            emitToast(if (ar()) "رصيد النقود غير كافٍ" else "Insufficient cash", true)
            return
        }
        val txId = tryAcquirePurchaseLock("backpack:${tier.tier}") ?: return
        val next = checkAchievements(p.copy(cash = p.cash - tier.price, backpackTier = tier.tier.toLong()))
        persist(next, "تم ترقية الحقيبة إلى ${tier.nameAr}", "Upgraded to ${tier.nameEn}")
        if (gameServerClient.state.value.connected) {
            gameServerClient.buyBackpack(txId, tier.tier)
            scheduleLockSafetyRelease(txId)
        } else {
            releasePurchaseLock(txId)
        }
    }

    fun buyEquipment(item: EquipmentId) {
        val p = latestProfile
        if (p.ownsEquipment(item)) {
            equipEquipment(item)
            return
        }
        if (p.cash < item.price) {
            emitToast(if (ar()) "رصيد النقود غير كافٍ" else "Insufficient cash", true)
            return
        }
        val txId = tryAcquirePurchaseLock("eq:${item.name}") ?: return
        val nextOwned = (p.ownedEquipment + item.name).distinct()
        val updated = when (item.category) {
            EquipmentCategory.HELMET -> p.copy(cash = p.cash - item.price, ownedEquipment = nextOwned, equippedHelmet = item.name)
            EquipmentCategory.ARMOR -> p.copy(cash = p.cash - item.price, ownedEquipment = nextOwned, equippedArmor = item.name)
            EquipmentCategory.UTILITY -> p.copy(cash = p.cash - item.price, ownedEquipment = nextOwned, equippedUtility = item.name)
            else -> p.copy(cash = p.cash - item.price, ownedEquipment = nextOwned)
        }
        persist(updated, "تم شراء وتجهيز ${item.nameAr}!", "Purchased ${item.nameEn}!")
        if (gameServerClient.state.value.connected) {
            gameServerClient.buyEquipment(txId, item.name)
            scheduleLockSafetyRelease(txId)
        } else {
            releasePurchaseLock(txId)
        }
    }

    fun equipEquipment(item: EquipmentId) {
        val p = latestProfile
        if (!p.ownsEquipment(item)) return
        val updated = when (item.category) {
            EquipmentCategory.HELMET -> p.copy(equippedHelmet = item.name)
            EquipmentCategory.ARMOR -> p.copy(equippedArmor = item.name)
            EquipmentCategory.UTILITY -> p.copy(equippedUtility = item.name)
            else -> return
        }
        persist(updated, "تم تجهيز ${item.nameAr}", "Equipped ${item.nameEn}")
        gameServerClient.equipEquipment(item.name)
    }

    fun buyMedkit() {
        val p = latestProfile
        if (p.remainingBackpackSlots() < 1) {
            emitToast(if (ar()) "الحقيبة ممتلئة" else "Backpack is full", true); return
        }
        if (p.cash < GameCatalog.MEDKIT_PRICE) {
            emitToast(if (ar()) "رصيد غير كافٍ" else "Not enough cash", true); return
        }
        val txId = tryAcquirePurchaseLock("supply:MEDKIT") ?: return
        persist(p.copy(cash = p.cash - GameCatalog.MEDKIT_PRICE, medkits = p.medkits + 1), "تم شراء علاج", "Bought medkit")
        if (gameServerClient.state.value.connected) {
            gameServerClient.buySupply(txId, "MEDKIT")
            scheduleLockSafetyRelease(txId)
        } else {
            releasePurchaseLock(txId)
        }
    }

    fun buyGrenade() {
        val p = latestProfile
        if (p.remainingBackpackSlots() < 1) {
            emitToast(if (ar()) "الحقيبة ممتلئة" else "Backpack is full", true); return
        }
        if (p.cash < GameCatalog.GRENADE_PRICE) {
            emitToast(if (ar()) "رصيد غير كافٍ" else "Not enough cash", true); return
        }
        val txId = tryAcquirePurchaseLock("supply:GRENADE") ?: return
        persist(p.copy(cash = p.cash - GameCatalog.GRENADE_PRICE, grenades = p.grenades + 1), "تم شراء قنبلة", "Bought grenade")
        if (gameServerClient.state.value.connected) {
            gameServerClient.buySupply(txId, "GRENADE")
            scheduleLockSafetyRelease(txId)
        } else {
            releasePurchaseLock(txId)
        }
    }

    fun buyAmmoBundle(weapon: WeaponId) {
        val p = latestProfile
        if (!p.ownsWeapon(weapon)) return
        if (p.cash < GameCatalog.AMMO_BUNDLE_PRICE) {
            emitToast(if (ar()) "رصيد غير كافٍ" else "Not enough cash", true); return
        }
        val txId = tryAcquirePurchaseLock("ammo:${weapon.name}") ?: return
        val add = if (weapon == WeaponId.BAZOOKA) 3 else 24
        val nextAmmo = p.ammoReserve.toMutableMap().apply { put(weapon.name, (this[weapon.name] ?: 0L) + add) }
        persist(p.copy(cash = p.cash - GameCatalog.AMMO_BUNDLE_PRICE, ammoReserve = nextAmmo), "تم شراء +$add ذخيرة", "Bought +$add ammo")
        if (gameServerClient.state.value.connected) {
            gameServerClient.buyAmmo(txId, weapon.name)
            scheduleLockSafetyRelease(txId)
        } else {
            releasePurchaseLock(txId)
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
        val p = latestProfile
        val cnt = p.treasureCount(t)
        if (cnt <= 0) return
        val nextT = p.treasures.toMutableMap().apply {
            if (cnt - 1 <= 0) remove(t.name) else put(t.name, (cnt - 1).toLong())
        }
        persist(p.copy(cash = p.cash + t.sellPrice, treasures = nextT), "تم بيع ${t.nameAr} +${t.sellPrice}$", "Sold ${t.nameEn} +$${t.sellPrice}")
    }

    // --- Crafting (consumes real materials) ---
    fun craft(recipe: CraftRecipeId) {
        val p = latestProfile
        if (p.scrap < recipe.scrapCost || p.gunpowder < recipe.gunpowderCost ||
            p.herbs < recipe.herbCost || p.electronics < recipe.electronicsCost
        ) {
            emitToast(if (ar()) "مواد التصنيع غير كافية" else "Not enough crafting materials", true)
            return
        }
        val txId = tryAcquirePurchaseLock("craft:${recipe.name}") ?: return
        val base = p.copy(
            scrap = p.scrap - recipe.scrapCost,
            gunpowder = p.gunpowder - recipe.gunpowderCost,
            herbs = p.herbs - recipe.herbCost,
            electronics = p.electronics - recipe.electronicsCost
        )
        val next = when (recipe) {
            CraftRecipeId.CRAFT_AMMO -> {
                val w = p.weaponEnum()
                val nextAmmo = base.ammoReserve.toMutableMap().apply { put(w.name, (this[w.name] ?: 0L) + 18L) }
                base.copy(ammoReserve = nextAmmo)
            }
            CraftRecipeId.CRAFT_GRENADE -> base.copy(grenades = base.grenades + 1)
            CraftRecipeId.CRAFT_MEDKIT -> base.copy(medkits = base.medkits + 1)
        }
        persist(next, "تم التصنيع بنجاح!", "Crafted successfully!")
        if (gameServerClient.state.value.connected) {
            gameServerClient.craftItem(txId, recipe.name)
            scheduleLockSafetyRelease(txId)
        } else {
            releasePurchaseLock(txId)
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
            emitToast(if (ar()) "تم استلام مكافأة اليوم بالفعل" else "Daily reward already claimed", true)
            return
        }
        val streak = if (today == p.lastDailyClaimDay + 1L) p.dailyStreak + 1L else 1L
        val cashBonus = 150L + (streak.coerceAtMost(7L) * 40L)
        val gemBonus = if (streak % 3L == 0L) 3L else 1L
        persist(
            p.copy(
                cash = p.cash + cashBonus,
                gems = p.gems + gemBonus,
                dailyStreak = streak,
                lastDailyClaimDay = today,
                scrap = p.scrap + 2
            ),
            "مكافأة اليوم #$streak: +$cashBonus$ و+$gemBonus جواهر",
            "Day $streak Reward: +$$cashBonus & +$gemBonus gems"
        )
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
        fbAccessToken: String = ""
    ) {
        val p = latestProfile
        val mergedProviders = (p.authProviders + providers).filter { it.isNotBlank() }.distinct().take(6)
        val mergedFbId = p.facebookId.ifBlank { facebookId.trim().take(64) }
        val mergedPhoto = p.photoUrl.ifBlank { photoUrl.trim().take(500) }
        val mergedName = if (p.displayName.isBlank() || p.displayName == "Survivor") {
            displayName.trim().ifBlank { "Survivor" }.take(40)
        } else p.displayName
        persist(
            p.copy(
                displayName = mergedName,
                photoUrl = mergedPhoto,
                facebookId = mergedFbId,
                authProviders = mergedProviders
            ),
            "تم ربط حساب Facebook بنفس معرّف اللاعب!",
            "Facebook account linked to your Player ID!"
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

    fun joinServerByInviteCode(code: String) {
        gameServerClient.joinByInviteCode(code, latestProfile.equippedWeapon, latestProfile.displayName)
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
        if (!gameServerClient.state.value.connected) {
            emitToast(
                if (ar()) "جارٍ الاتصال باللعب الجماعي، حاول بعد لحظة" else "Connecting to online play, please try again shortly",
                isError = true
            )
            return
        }
        gameServerClient.createServerRoom(mode, pvpFormat, stage, latestProfile.equippedWeapon, latestProfile.displayName)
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
        gameServerClient.release()
        soundEngine.release()
    }

    companion object {
        private const val TAG = "GameViewModel"
    }
}
