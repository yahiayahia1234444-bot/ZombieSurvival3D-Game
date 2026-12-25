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
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.LocalSaveStore
import com.example.data.OnlineRoomRepository
import com.example.data.PlayerRepository
import com.example.data.currentFacebookId
import com.example.data.currentProviderIds
import com.example.data.signOutUser
import com.example.game.model.AppLanguage
import com.example.game.model.DeviceSettingsStore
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
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

@Composable
fun AppNavigation() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var offlineSession by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser != null) offlineSession = false
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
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
                }
            )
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
                        initialFacebookId = initialFacebookId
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
                        initialFacebookId = initialFacebookId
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

    var currentTab by remember { mutableStateOf(MainTab.HOME) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(toast) {
        val t = toast ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(t.message)
        vm.dismissToast()
    }

    val loadedProfile = (profileState as? UiState.Success)?.data
    val lang = loadedProfile?.languageEnum() ?: AppLanguage.AR
    val layoutDir = if (lang == AppLanguage.AR) LayoutDirection.Rtl else LayoutDirection.Ltr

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
                onUpdateButtonScale = vm::updateButtonScale,
                onResetHudLayout = vm::resetHudLayout,
                onSendHealGift = vm::sendAllyHealGift,
                onSendAmmoGift = vm::sendAllyAmmoGift,
                onHudTick = vm::onHudTick,
                onTogglePause = vm::togglePause,
                onExitMatch = vm::exitMatch
            )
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
                        onClick = { currentTab = tab },
                        icon = { Icon(icon, contentDescription = label) },
                        label = { Text(label, maxLines = 1, style = MaterialTheme.typography.labelSmall) },
                        alwaysShowLabel = false
                    )
                }
                androidx.compose.foundation.layout.Spacer(modifier = Modifier.weight(1f))
            }

            Scaffold(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                containerColor = ObsidianNight,
                snackbarHost = {
                    SnackbarHost(snackbarHostState) { data ->
                        Snackbar(snackbarData = data)
                    }
                }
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
                                    onUseMedkit = vm::useMedkitFromBag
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
                                    onAcceptFriendRequest = vm::acceptFriendRequest,
                                    onRejectFriendRequest = vm::rejectFriendRequest,
                                    onRemoveFriend = vm::removeFriend,
                                    onInviteFriend = vm::inviteFriendToRoom,
                                    onRespondInvite = vm::respondRoomInvite,
                                    onMatchmake = vm::requestMatchmake,
                                    onJoinInviteCode = vm::joinServerByInviteCode,
                                    onSetSquadReady = vm::setSquadReady,
                                    onKickMember = vm::kickSquadMember,
                                    onTransferLeader = vm::transferSquadLeader,
                                    onStartServerRoom = vm::startServerRoom,
                                    onLeaveServerRoom = vm::leaveServerRoom,
                                    onCreateServerRoom = vm::createServerRoom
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
                                    onToggleSound = vm::toggleSound,
                                    onToggleVibration = vm::toggleVibration,
                                    onLanguageChanged = vm::setLanguage,
                                    onFacebookLinked = { fbToken ->
                                        val u = Firebase.auth.currentUser
                                        if (u != null) {
                                            vm.syncLinkedAccount(
                                                displayName = u.displayName ?: p.displayName,
                                                photoUrl = u.photoUrl?.toString().orEmpty(),
                                                providers = currentProviderIds(u),
                                                facebookId = currentFacebookId(u),
                                                fbAccessToken = fbToken
                                            )
                                        }
                                    },
                                    onSignOut = {
                                        if (offlineMode) onSignedOut()
                                        else signOutUser(credentialManager, scope, onSignedOut)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
