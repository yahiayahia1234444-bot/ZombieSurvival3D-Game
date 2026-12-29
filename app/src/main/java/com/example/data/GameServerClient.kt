package com.example.data

import com.example.game.model.PlayerProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.util.TimeZone
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

enum class ConnectionStatus {
    CONNECTING,
    CONNECTED,
    RECONNECTING,
    OFFLINE
}

data class FriendSummary(
    val uid: String,
    val playerId: String,
    val displayName: String,
    val status: String,
    val lastSeen: Long = 0L
)

data class PlayerSearchResult(
    val uid: String,
    val playerId: String,
    val displayName: String,
    val status: String,
    val lastSeen: Long = 0L,
    val selectedCharacter: String = "FARES_TACTICAL",
    val level: Int = 1,
    val isFriend: Boolean = false,
    val requestSent: Boolean = false,
    val requestReceived: Boolean = false
)

data class FriendRequestSummary(
    val uid: String,
    val playerId: String,
    val displayName: String
)

data class RoomInviteSummary(
    val inviteId: String,
    val fromPlayerId: String,
    val fromName: String,
    val inviteCode: String,
    val mode: String,
    val stage: Int
)

data class SquadMemberSummary(
    val uid: String,
    val playerId: String,
    val name: String,
    val characterId: String,
    val weaponId: String,
    val level: Int,
    val ready: Boolean,
    val team: String,
    val connected: Boolean,
    val secondaryWeaponSlot: String = "",
    val animState: String = "IDLE"
)

data class PublicRoomSummary(
    val roomId: String,
    val roomName: String,
    val hostName: String,
    val region: String,
    val mode: String,
    val pvpFormat: String,
    val stage: Int,
    val playerCount: Int,
    val maxPlayers: Int,
    val minPlayersToStart: Int,
    val availableSlots: Int,
    val isPublic: Boolean,
    val joinPolicy: String,
    val hasPassword: Boolean,
    val status: String,
    val inviteCode: String = ""
)

data class ServerInventorySnapshot(
    val playerId: String,
    val inventoryVersion: Long,
    val cash: Long,
    val gems: Long,
    val highestStage: Long,
    val clearedStages: List<Long>,
    val selectedCharacter: String,
    val ownedWeapons: List<String>,
    val ownedEquipment: List<String>,
    val equippedHelmet: String,
    val equippedArmor: String,
    val equippedUtility: String,
    val equippedWeapon: String,
    val primaryWeaponSlot: String,
    val secondaryWeaponSlot: String,
    val activeSlot: Int,
    val weaponBagOrder: List<String> = emptyList(),
    val loadoutModifiedAt: Long = 0L,
    val upgrades: Map<String, Map<String, Long>>,
    val backpackTier: Long,
    val medkits: Long,
    val grenades: Long,
    val foodRations: Long = 3L,
    val waterBottles: Long = 3L,
    val ammoReserve: Map<String, Long>,
    val scrap: Long,
    val gunpowder: Long,
    val herbs: Long,
    val electronics: Long,
    val rareParts: Long,
    val treasures: Map<String, Long>,
    val displayName: String = "",
    val ageGroup: String = "",
    val profileCompleted: Boolean = false,
    val saveVersion: Long = 3L,
    val dailyStreak: Long = 0L,
    val lastDailyClaimDay: Long = 0L,
    val tutorialStep: Int = 0,
    val tutorialCompleted: Boolean = false,
    val tutorialSkipped: Boolean = false,
    val tutorialRewardClaimed: Boolean = false,
    val operationLog: List<String> = emptyList()
)

data class ServerConnectionState(
    val serverUrl: String = GameServerClient.DEFAULT_PUBLIC_SERVER_URL,
    val connected: Boolean = false,
    val connecting: Boolean = false,
    val reconnectAttempt: Int = 0,
    val pingMs: Int = -1,
    val sessionToken: String = "",
    val playerId: String = "",
    val photoUrl: String = "",
    val facebookId: String = "",
    val appleLinked: Boolean = false,
    val authProviders: List<String> = emptyList(),
    val linkAccountError: String? = null,
    val friendCode: String = "",
    val friends: List<String> = emptyList(),
    val friendsList: List<FriendSummary> = emptyList(),
    val searchResults: List<PlayerSearchResult> = emptyList(),
    val searchQuery: String = "",
    val incomingRequests: List<FriendRequestSummary> = emptyList(),
    val outgoingRequests: List<FriendRequestSummary> = emptyList(),
    val pendingInvites: List<RoomInviteSummary> = emptyList(),
    val squadMembers: List<SquadMemberSummary> = emptyList(),
    val publicRooms: List<PublicRoomSummary> = emptyList(),
    val serverRoomId: String = "",
    val serverRoomName: String = "",
    val serverRoomHostUid: String = "",
    val serverRoomMode: String = "COOP",
    val serverRoomPvpFormat: String = "SOLO",
    val serverRoomStage: Int = 1,
    val serverRoomStatus: String = "",
    val serverRoomMaxPlayers: Int = 4,
    val serverRoomMinPlayersToStart: Int = 1,
    val serverRoomIsPublic: Boolean = true,
    val serverRoomJoinPolicy: String = "OPEN",
    val serverRoomHasPassword: Boolean = false,
    val matchmakingStatus: String = "",
    val matchmakingMode: String = "",
    val regions: List<String> = listOf("eu-west", "us-east", "me-central", "ap-south"),
    val selectedRegion: String = GameServerClient.chooseBestRegion(),
    val activeInviteCode: String = "",
    val activeLinkCode: String = "",
    val activeLinkCodeExpiresAt: Long = 0L,
    val linkCodeStatus: String = "",
    val linkCodeError: String? = null,
    val lastError: String? = null
) {
    val status: ConnectionStatus
        get() = when {
            connected -> ConnectionStatus.CONNECTED
            reconnectAttempt > 0 -> ConnectionStatus.RECONNECTING
            connecting -> ConnectionStatus.CONNECTING
            else -> ConnectionStatus.OFFLINE
        }
}

/**
 * Real OkHttp WebSocket client for the live Node.js multiplayer server (`server/index.js`).
 * Defaults to the deployed Render endpoint (`wss://zombie-survival-3d-server.onrender.com`)
 * and performs automatic silent connection, regional routing, periodic health pings, and
 * exponential-backoff reconnection restoring `sessionToken` and room membership.
 */
class GameServerClient(
    private val onGiftReceived: (kind: String, amount: Int) -> Unit = { _, _ -> },
    private val onPvpDamage: (damage: Int) -> Unit = {},
    private val onInventoryRestored: (ServerInventorySnapshot) -> Unit = {},
    private val onPurchaseConfirmed: (txId: String, snapshot: ServerInventorySnapshot, duplicate: Boolean) -> Unit = { _, _, _ -> },
    private val onPurchaseRejected: (txId: String, reason: String) -> Unit = { _, _ -> },
    private val onAccountLinkSuccess: (ServerInventorySnapshot) -> Unit = {}
) {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    private val reconnectExecutor = Executors.newSingleThreadScheduledExecutor { r ->
        Thread(r, "zs-ws-reconnect").apply { isDaemon = true }
    }
    private var reconnectFuture: ScheduledFuture<*>? = null
    private var heartbeatFuture: ScheduledFuture<*>? = null
    @Volatile private var userRequestedDisconnect = false
    @Volatile private var reconnectAttempt = 0
    @Volatile private var lastPongReceivedMs: Long = 0L
    @Volatile private var lastAuthUrl = ""
    @Volatile private var lastAuthUid = ""
    @Volatile private var lastAuthCharacter = ""
    @Volatile private var lastAuthDisplayName = ""
    @Volatile private var lastAuthPhotoUrl = ""
    @Volatile private var lastAuthProviders: List<String> = emptyList()
    @Volatile private var lastFbAccessToken: String = ""
    @Volatile private var lastWeaponId = "RED9"

    private var webSocket: WebSocket? = null
    @Volatile private var lastPingSentMs: Long = 0L

    private val _state = MutableStateFlow(ServerConnectionState())
    val state: StateFlow<ServerConnectionState> = _state.asStateFlow()

    fun isValidServerUrl(raw: String): Boolean {
        val trimmed = raw.trim()
        return trimmed.startsWith("wss://") || trimmed.startsWith("ws://")
    }

    fun selectRegion(region: String) {
        _state.value = _state.value.copy(selectedRegion = region)
    }

    /** Automatically picks the optimal internal region and connects silently in the background. */
    fun autoConnect(
        uid: String,
        selectedCharacter: String,
        displayName: String = "",
        photoUrl: String = "",
        providers: List<String> = emptyList(),
        fbAccessToken: String = ""
    ) {
        val bestRegion = chooseBestRegion()
        _state.value = _state.value.copy(selectedRegion = bestRegion)
        connect(
            rawUrl = DEFAULT_PUBLIC_SERVER_URL,
            uid = uid,
            selectedCharacter = selectedCharacter,
            displayName = displayName,
            photoUrl = photoUrl,
            providers = providers,
            fbAccessToken = fbAccessToken
        )
    }

    fun connect(
        rawUrl: String,
        uid: String,
        selectedCharacter: String,
        displayName: String = "",
        photoUrl: String = "",
        providers: List<String> = emptyList(),
        fbAccessToken: String = ""
    ) {
        val url = rawUrl.trim().ifBlank { DEFAULT_PUBLIC_SERVER_URL }
        if (!isValidServerUrl(url)) {
            _state.value = _state.value.copy(
                connected = false,
                connecting = false,
                lastError = "Connection unavailable"
            )
            return
        }
        lastAuthUrl = url
        lastAuthUid = uid
        lastAuthCharacter = selectedCharacter
        lastAuthDisplayName = displayName
        lastAuthPhotoUrl = photoUrl
        lastAuthProviders = providers
        lastFbAccessToken = fbAccessToken
        userRequestedDisconnect = false
        reconnectAttempt = 0
        cancelScheduledReconnect()
        ensureHeartbeatStarted()
        openSocket(url, uid, selectedCharacter, displayName, photoUrl, providers, preserveRoom = false, fbAccessToken = fbAccessToken)
    }

    private fun openSocket(
        url: String,
        uid: String,
        selectedCharacter: String,
        displayName: String,
        photoUrl: String,
        providers: List<String>,
        preserveRoom: Boolean,
        fbAccessToken: String = ""
    ) {
        webSocket?.close(1000, "Replacing socket")
        webSocket = null
        val savedInvite = if (preserveRoom) _state.value.activeInviteCode else ""
        _state.value = _state.value.copy(
            serverUrl = url,
            connecting = true,
            reconnectAttempt = reconnectAttempt,
            activeInviteCode = if (preserveRoom) savedInvite else _state.value.activeInviteCode,
            lastError = null
        )
        val request = Request.Builder().url(url).build()
        webSocket = httpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                if (webSocket !== this@GameServerClient.webSocket) return
                lastPongReceivedMs = System.currentTimeMillis()
                val existingToken = _state.value.sessionToken
                val useFacebookAuth = existingToken.isBlank() &&
                    fbAccessToken.isNotBlank() &&
                    providers.any { it.contains("facebook", ignoreCase = true) }
                val authMsg = if (useFacebookAuth) {
                    JSONObject().apply {
                        put("type", "auth_facebook")
                        put("accessToken", fbAccessToken)
                        put("selectedCharacter", selectedCharacter)
                    }
                } else {
                    JSONObject().apply {
                        put("type", "auth")
                        put("uid", uid)
                        put("selectedCharacter", selectedCharacter)
                        if (displayName.isNotBlank()) put("displayName", displayName)
                        if (photoUrl.isNotBlank()) put("photoUrl", photoUrl)
                        if (providers.isNotEmpty()) put("providers", JSONArray(providers))
                        if (existingToken.isNotBlank()) put("sessionToken", existingToken)
                    }
                }
                webSocket.send(authMsg.toString())
                sendPing()
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (webSocket !== this@GameServerClient.webSocket) return
                handleMessage(text)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (webSocket !== this@GameServerClient.webSocket) return
                _state.value = _state.value.copy(
                    connected = false,
                    connecting = false,
                    lastError = t.localizedMessage ?: "Connection failed"
                )
                scheduleReconnectIfNeeded()
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (webSocket !== this@GameServerClient.webSocket) return
                _state.value = _state.value.copy(connected = false, connecting = false)
                if (code != 1000) {
                    scheduleReconnectIfNeeded()
                }
            }
        })
    }

    private fun ensureHeartbeatStarted() {
        if (heartbeatFuture?.isCancelled == false && heartbeatFuture?.isDone == false) return
        heartbeatFuture = reconnectExecutor.scheduleAtFixedRate({
            if (userRequestedDisconnect || lastAuthUrl.isBlank() || lastAuthUid.isBlank()) return@scheduleAtFixedRate
            val now = System.currentTimeMillis()
            val cur = _state.value
            if (cur.connected) {
                if (lastPongReceivedMs > 0L && now - lastPongReceivedMs > HEARTBEAT_TIMEOUT_MS) {
                    webSocket?.close(4001, "Heartbeat timeout")
                    _state.value = cur.copy(connected = false, connecting = false)
                    scheduleReconnectIfNeeded()
                } else {
                    sendPing()
                }
            } else if (!cur.connecting && (reconnectFuture == null || reconnectFuture?.isDone == true)) {
                scheduleReconnectIfNeeded()
            }
        }, HEARTBEAT_INTERVAL_MS, HEARTBEAT_INTERVAL_MS, TimeUnit.MILLISECONDS)
    }

    private fun cancelHeartbeat() {
        heartbeatFuture?.cancel(false)
        heartbeatFuture = null
    }

    private fun scheduleReconnectIfNeeded() {
        if (userRequestedDisconnect || lastAuthUrl.isBlank() || lastAuthUid.isBlank()) return
        val delayMs = BACKOFF_DELAYS_MS[reconnectAttempt.coerceAtMost(BACKOFF_DELAYS_MS.lastIndex)]
        reconnectAttempt = (reconnectAttempt + 1).coerceAtMost(MAX_RECONNECT_DISPLAY_ATTEMPTS)
        _state.value = _state.value.copy(reconnectAttempt = reconnectAttempt)
        cancelScheduledReconnect()
        reconnectFuture = reconnectExecutor.schedule({
            if (!userRequestedDisconnect && !_state.value.connected) {
                openSocket(
                    lastAuthUrl,
                    lastAuthUid,
                    lastAuthCharacter,
                    lastAuthDisplayName,
                    lastAuthPhotoUrl,
                    lastAuthProviders,
                    preserveRoom = true,
                    fbAccessToken = lastFbAccessToken
                )
            }
        }, delayMs, TimeUnit.MILLISECONDS)
    }

    private fun cancelScheduledReconnect() {
        reconnectFuture?.cancel(false)
        reconnectFuture = null
    }

    fun disconnect() {
        userRequestedDisconnect = true
        reconnectAttempt = 0
        lastFbAccessToken = ""
        lastPongReceivedMs = 0L
        cancelHeartbeat()
        cancelScheduledReconnect()
        webSocket?.close(1000, "User disconnect")
        webSocket = null
        _state.value = _state.value.copy(
            connected = false,
            connecting = false,
            reconnectAttempt = 0,
            activeInviteCode = "",
            pingMs = -1
        )
    }

    fun sendPing() {
        lastPingSentMs = System.currentTimeMillis()
        sendJson(JSONObject().put("type", "ping").put("clientTime", lastPingSentMs))
    }

    fun addFriendByCode(code: String) {
        val clean = code.trim().uppercase()
        if (clean.length < 4) return
        sendJson(JSONObject().put("type", "add_friend").put("friendCode", clean))
    }

    fun sendFriendRequestByPlayerId(targetPlayerId: String) {
        val clean = targetPlayerId.trim()
        if (clean.length < 2) return
        sendJson(JSONObject().put("type", "send_friend_request").put("targetPlayerId", clean))
    }

    fun searchPlayers(query: String) {
        val clean = query.trim()
        if (clean.length < 2) {
            _state.value = _state.value.copy(searchQuery = clean, searchResults = emptyList())
            return
        }
        _state.value = _state.value.copy(searchQuery = clean)
        sendJson(JSONObject().put("type", "search_players").put("query", clean))
    }

    fun clearPlayerSearch() {
        _state.value = _state.value.copy(searchQuery = "", searchResults = emptyList())
    }

    fun acceptFriendRequest(fromUid: String) {
        if (fromUid.isBlank()) return
        sendJson(JSONObject().put("type", "accept_friend_request").put("fromUid", fromUid))
    }

    fun rejectFriendRequest(fromUid: String) {
        if (fromUid.isBlank()) return
        sendJson(JSONObject().put("type", "reject_friend_request").put("fromUid", fromUid))
    }

    fun removeFriend(friendUid: String) {
        if (friendUid.isBlank()) return
        sendJson(JSONObject().put("type", "remove_friend").put("friendUid", friendUid))
    }

    fun refreshFriends() {
        if (!_state.value.connected) return
        sendJson(JSONObject().put("type", "list_friends"))
    }

    fun inviteFriend(targetUid: String) {
        if (!_state.value.connected || targetUid.isBlank()) return
        sendJson(JSONObject().put("type", "invite_friend").put("targetUid", targetUid))
    }

    fun respondInvite(inviteId: String, accept: Boolean, weaponId: String) {
        if (!_state.value.connected || inviteId.isBlank()) return
        sendJson(
            JSONObject()
                .put("type", "respond_invite")
                .put("inviteId", inviteId)
                .put("accept", accept)
                .put("weaponId", weaponId)
        )
        _state.value = _state.value.copy(
            pendingInvites = _state.value.pendingInvites.filterNot { it.inviteId == inviteId }
        )
    }

    fun requestMatchmake(
        mode: String,
        stage: Int,
        weaponId: String,
        name: String,
        cancel: Boolean = false,
        pvpFormat: String = "SOLO"
    ) {
        if (!_state.value.connected) return
        lastWeaponId = weaponId
        sendJson(
            JSONObject()
                .put("type", "matchmake")
                .put("mode", mode)
                .put("pvpFormat", pvpFormat)
                .put("region", _state.value.selectedRegion)
                .put("stage", stage)
                .put("weaponId", weaponId)
                .put("name", name)
                .put("cancel", cancel)
        )
    }

    /** Sends a Meta OAuth user access token to be verified strictly server-side. */
    fun authWithFacebook(accessToken: String, selectedCharacter: String) {
        if (accessToken.isBlank()) return
        sendJson(
            JSONObject()
                .put("type", "auth_facebook")
                .put("accessToken", accessToken)
                .put("selectedCharacter", selectedCharacter)
        )
    }

    /** Links a verified Meta Facebook account to the current authenticated server session. */
    fun linkFacebook(accessToken: String) {
        if (!_state.value.connected || accessToken.isBlank()) return
        _state.value = _state.value.copy(linkAccountError = null)
        sendJson(JSONObject().put("type", "link_facebook").put("accessToken", accessToken))
    }

    /** Sends a Sign in with Apple identity token (RS256 JWT) for server-side JWKS verification. */
    fun authWithApple(idToken: String, selectedCharacter: String) {
        if (idToken.isBlank()) return
        sendJson(
            JSONObject()
                .put("type", "auth_apple")
                .put("idToken", idToken)
                .put("selectedCharacter", selectedCharacter)
        )
    }

    /** Links a verified Sign in with Apple identity token to the current authenticated server session. */
    fun linkApple(idToken: String) {
        if (!_state.value.connected || idToken.isBlank()) return
        _state.value = _state.value.copy(linkAccountError = null)
        sendJson(JSONObject().put("type", "link_apple").put("idToken", idToken))
    }

    /** Generates a single-use, expiring 8-char cross-device account link code on the server. */
    fun createAccountLinkCode() {
        if (!_state.value.connected) {
            _state.value = _state.value.copy(linkCodeError = "SERVER_OFFLINE")
            return
        }
        _state.value = _state.value.copy(linkCodeError = null, linkCodeStatus = "CREATING")
        sendJson(JSONObject().put("type", "create_link_code"))
    }

    /** Redeems an 8-char link code to merge/bind this session onto the primary Player ID. */
    fun redeemAccountLinkCode(code: String) {
        val clean = code.trim().uppercase().replace(Regex("[^A-Z0-9]"), "")
        if (clean.length != 8) {
            _state.value = _state.value.copy(linkCodeError = "INVALID_LINK_CODE")
            return
        }
        if (!_state.value.connected) {
            _state.value = _state.value.copy(linkCodeError = "SERVER_OFFLINE")
            return
        }
        _state.value = _state.value.copy(linkCodeError = null, linkCodeStatus = "REDEEMING")
        sendJson(JSONObject().put("type", "redeem_link_code").put("code", clean))
    }

    fun clearLinkCodeFeedback() {
        _state.value = _state.value.copy(linkCodeError = null, linkCodeStatus = "")
    }

    fun listRooms(mode: String = "ALL", pvpFormat: String = "ALL", query: String = "", region: String = "") {
        if (!_state.value.connected) return
        val payload = JSONObject()
            .put("type", "list_rooms")
            .put("mode", mode)
            .put("pvpFormat", pvpFormat)
            .put("query", query.trim())
        if (region.isNotBlank()) payload.put("region", region)
        sendJson(payload)
    }

    fun createServerRoom(mode: String, pvpFormat: String, stage: Int, weaponId: String, name: String) {
        createServerRoom(
            mode = mode,
            pvpFormat = pvpFormat,
            stage = stage,
            weaponId = weaponId,
            name = name,
            roomName = "",
            isPublic = true,
            joinPolicy = "OPEN",
            password = "",
            minPlayersToStart = if (mode == "PVP") 2 else 1
        )
    }

    fun createServerRoom(
        mode: String,
        pvpFormat: String,
        stage: Int,
        weaponId: String,
        name: String,
        roomName: String,
        isPublic: Boolean = true,
        joinPolicy: String = "OPEN",
        password: String = "",
        minPlayersToStart: Int = if (mode == "PVP") 2 else 1
    ) {
        sendJson(
            JSONObject()
                .put("type", "create_room")
                .put("region", _state.value.selectedRegion)
                .put("mode", mode)
                .put("pvpFormat", pvpFormat)
                .put("stage", stage)
                .put("weaponId", weaponId)
                .put("name", name)
                .put("roomName", roomName.trim())
                .put("isPublic", isPublic)
                .put("joinPolicy", if (joinPolicy == "INVITE_ONLY") "INVITE_ONLY" else "OPEN")
                .put("password", password.trim())
                .put("minPlayersToStart", minPlayersToStart.coerceAtLeast(1))
        )
    }

    fun joinByInviteCode(inviteCode: String, weaponId: String, name: String, password: String = "") {
        val clean = inviteCode.trim().uppercase()
        if (clean.length < 4) return
        sendJson(
            JSONObject()
                .put("type", "join_room")
                .put("inviteCode", clean)
                .put("weaponId", weaponId)
                .put("name", name)
                .put("password", password.trim())
        )
    }

    fun joinPublicRoom(roomId: String, weaponId: String, name: String, password: String = "") {
        val clean = roomId.trim()
        if (clean.isBlank()) return
        sendJson(
            JSONObject()
                .put("type", "join_room")
                .put("roomId", clean)
                .put("weaponId", weaponId)
                .put("name", name)
                .put("password", password.trim())
        )
    }

    fun switchTeam(team: String) {
        if (!_state.value.connected) return
        val normalized = if (team.equals("B", ignoreCase = true)) "B" else "A"
        sendJson(JSONObject().put("type", "switch_team").put("team", normalized))
    }

    fun setReady(ready: Boolean) {
        if (!_state.value.connected) return
        sendJson(JSONObject().put("type", "set_ready").put("ready", ready))
    }

    fun kickMember(targetUid: String) {
        if (!_state.value.connected || targetUid.isBlank()) return
        sendJson(JSONObject().put("type", "kick_member").put("targetUid", targetUid))
    }

    fun transferLeader(newHostUid: String) {
        if (!_state.value.connected || newHostUid.isBlank()) return
        sendJson(JSONObject().put("type", "transfer_leader").put("newHostUid", newHostUid))
    }

    fun cancelInvite(inviteId: String) {
        if (!_state.value.connected || inviteId.isBlank()) return
        sendJson(JSONObject().put("type", "cancel_invite").put("inviteId", inviteId))
    }

    fun startServerRoom() {
        if (!_state.value.connected) return
        sendJson(JSONObject().put("type", "start_room"))
    }

    fun leaveServerRoom() {
        if (!_state.value.connected) return
        sendJson(JSONObject().put("type", "leave_room"))
    }

    fun syncPlayerState(
        x: Float,
        y: Float,
        z: Float,
        yaw: Float,
        hp: Int,
        weaponId: String,
        secondaryWeaponSlot: String = "",
        animState: String = "IDLE"
    ) {
        if (!_state.value.connected) return
        sendJson(
            JSONObject()
                .put("type", "player_state")
                .put("x", x.toDouble())
                .put("y", y.toDouble())
                .put("z", z.toDouble())
                .put("yaw", yaw.toDouble())
                .put("hp", hp)
                .put("weaponId", weaponId)
                .put("secondaryWeaponSlot", secondaryWeaponSlot)
                .put("animState", animState)
        )
    }

    /** Calls the server-side POST /api/ai-voice proxy (NO client API keys embedded in APK). */
    fun askOnlineAiVoice(
        query: String,
        langCode: String,
        contextJson: JSONObject = JSONObject(),
        onResult: (reply: String?, errorCode: String?) -> Unit
    ) {
        val baseWs = _state.value.serverUrl.trim().trimEnd('/')
        val baseHttp = when {
            baseWs.startsWith("wss://") -> "https://" + baseWs.removePrefix("wss://")
            baseWs.startsWith("ws://") -> "http://" + baseWs.removePrefix("ws://")
            baseWs.startsWith("https://") || baseWs.startsWith("http://") -> baseWs
            else -> {
                onResult(null, "INVALID_SERVER_URL")
                return
            }
        }
        val bodyJson = JSONObject()
            .put("query", query.trim())
            .put("lang", langCode.uppercase().takeIf { it in setOf("AR", "FR", "EN") } ?: "AR")
            .put("context", contextJson)
            .toString()
        val mediaType = "application/json; charset=utf-8".toMediaType()
        val req = Request.Builder()
            .url("$baseHttp/api/ai-voice")
            .post(bodyJson.toRequestBody(mediaType))
            .build()
        httpClient.newCall(req).enqueue(object : okhttp3.Callback {
            override fun onFailure(call: okhttp3.Call, e: java.io.IOException) {
                onResult(null, "NETWORK_ERROR")
            }

            override fun onResponse(call: okhttp3.Call, response: Response) {
                response.use { res ->
                    val raw = res.body?.string().orEmpty()
                    if (!res.isSuccessful) {
                        val code = runCatching { JSONObject(raw).optString("code", "HTTP_${res.code}") }.getOrDefault("HTTP_${res.code}")
                        onResult(null, code)
                        return
                    }
                    val parsed = runCatching { JSONObject(raw) }.getOrNull()
                    val reply = parsed?.optString("reply", "")?.trim().orEmpty()
                    if (parsed?.optBoolean("ok", false) == true && reply.isNotEmpty()) {
                        onResult(reply, null)
                    } else {
                        onResult(null, "EMPTY_REPLY")
                    }
                }
            }
        })
    }

    fun restoreInventory() {
        if (!_state.value.connected) return
        sendJson(JSONObject().put("type", "restore_inventory"))
    }

    fun syncInventory(profile: PlayerProfile, initialSeed: Boolean = false) {
        if (!_state.value.connected) return
        val upgradesObj = JSONObject().apply {
            profile.weaponUpgrades.forEach { (w, stats) ->
                put(w, JSONObject().apply { stats.forEach { (s, v) -> put(s, v) } })
            }
        }
        val ammoObj = JSONObject().apply {
            profile.ammoReserve.forEach { (w, v) -> put(w, v) }
        }
        val treasuresObj = JSONObject().apply {
            profile.treasures.forEach { (k, v) -> put(k, v) }
        }
        sendJson(
            JSONObject()
                .put("type", "sync_inventory")
                .put("initialSeed", initialSeed)
                .put("cash", profile.cash)
                .put("gems", profile.gems)
                .put("highestStage", profile.highestStage)
                .put("clearedStages", JSONArray(profile.clearedStages))
                .put("selectedCharacter", profile.selectedCharacter)
                .put("ownedWeapons", JSONArray(profile.ownedWeapons))
                .put("ownedEquipment", JSONArray(profile.ownedEquipment))
                .put("equippedHelmet", profile.equippedHelmet)
                .put("equippedArmor", profile.equippedArmor)
                .put("equippedUtility", profile.equippedUtility)
                .put("equippedWeapon", profile.equippedWeapon)
                .put("primaryWeaponSlot", profile.primaryWeaponSlot)
                .put("secondaryWeaponSlot", profile.secondaryWeaponSlot)
                .put("activeSlot", profile.activeSlot)
                .put("weaponBagOrder", JSONArray(profile.weaponBagOrder))
                .put("loadoutModifiedAt", profile.loadoutModifiedAt)
                .put("upgrades", upgradesObj)
                .put("backpackTier", profile.backpackTier)
                .put("medkits", profile.medkits)
                .put("grenades", profile.grenades)
                .put("foodRations", profile.foodRations)
                .put("waterBottles", profile.waterBottles)
                .put("ammoReserve", ammoObj)
                .put("scrap", profile.scrap)
                .put("gunpowder", profile.gunpowder)
                .put("herbs", profile.herbs)
                .put("electronics", profile.electronics)
                .put("rareParts", profile.rareParts)
                .put("treasures", treasuresObj)
                .put("displayName", profile.displayName)
                .put("ageGroup", profile.ageGroup)
                .put("profileCompleted", profile.profileCompleted)
                .put("saveVersion", profile.saveVersion)
                .put("dailyStreak", profile.dailyStreak)
                .put("lastDailyClaimDay", profile.lastDailyClaimDay)
                .put("operationLog", JSONArray(profile.operationLog.takeLast(PlayerProfile.MAX_OPERATION_LOG_ENTRIES)))
        )
    }

    fun updateProfileSetup(displayName: String, ageGroup: String, selectedCharacter: String) {
        if (!_state.value.connected) return
        sendJson(
            JSONObject()
                .put("type", "update_profile")
                .put("displayName", displayName.trim().take(40))
                .put("ageGroup", ageGroup.trim().take(32))
                .put("selectedCharacter", selectedCharacter)
                .put("profileCompleted", true)
        )
    }

    fun buyWeapon(txId: String, weaponId: String, specialOffer: Boolean = false) {
        if (!_state.value.connected) return
        sendJson(
            JSONObject()
                .put("type", "buy_weapon")
                .put("txId", txId)
                .put("weaponId", weaponId)
                .put("specialOffer", specialOffer)
        )
    }

    fun equipWeapon(weaponId: String, slot: Int = 1, loadoutModifiedAt: Long = System.currentTimeMillis()) {
        if (!_state.value.connected) return
        sendJson(
            JSONObject()
                .put("type", "equip_weapon")
                .put("weaponId", weaponId)
                .put("slot", slot)
                .put("loadoutModifiedAt", loadoutModifiedAt)
        )
    }

    fun swapWeaponSlots(loadoutModifiedAt: Long = System.currentTimeMillis()) {
        if (!_state.value.connected) return
        sendJson(
            JSONObject()
                .put("type", "swap_weapon_slots")
                .put("loadoutModifiedAt", loadoutModifiedAt)
        )
    }

    fun reorderWeaponBag(order: List<String>, loadoutModifiedAt: Long = System.currentTimeMillis()) {
        if (!_state.value.connected) return
        sendJson(
            JSONObject()
                .put("type", "reorder_weapon_bag")
                .put("weaponBagOrder", JSONArray(order))
                .put("loadoutModifiedAt", loadoutModifiedAt)
        )
    }

    fun upgradeWeapon(txId: String, weaponId: String, stat: String) {
        if (!_state.value.connected) return
        sendJson(
            JSONObject()
                .put("type", "upgrade_weapon")
                .put("txId", txId)
                .put("weaponId", weaponId)
                .put("stat", stat)
        )
    }

    fun buyEquipment(txId: String, equipmentId: String) {
        if (!_state.value.connected) return
        sendJson(
            JSONObject()
                .put("type", "buy_equipment")
                .put("txId", txId)
                .put("equipmentId", equipmentId)
        )
    }

    fun equipEquipment(equipmentId: String) {
        if (!_state.value.connected) return
        sendJson(
            JSONObject()
                .put("type", "equip_equipment")
                .put("equipmentId", equipmentId)
        )
    }

    fun buyBackpack(txId: String, tier: Int) {
        if (!_state.value.connected) return
        sendJson(
            JSONObject()
                .put("type", "buy_backpack")
                .put("txId", txId)
                .put("tier", tier)
        )
    }

    fun buySupply(txId: String, kind: String) {
        if (!_state.value.connected) return
        sendJson(
            JSONObject()
                .put("type", "buy_supply")
                .put("txId", txId)
                .put("kind", kind)
        )
    }

    fun buyAmmo(txId: String, weaponId: String) {
        if (!_state.value.connected) return
        sendJson(
            JSONObject()
                .put("type", "buy_ammo")
                .put("txId", txId)
                .put("weaponId", weaponId)
        )
    }

    fun sellGem(txId: String) {
        if (!_state.value.connected) return
        sendJson(
            JSONObject()
                .put("type", "sell_gem")
                .put("txId", txId)
        )
    }

    fun claimDailyReward(txId: String) {
        if (!_state.value.connected) return
        sendJson(
            JSONObject()
                .put("type", "claim_daily_reward")
                .put("txId", txId)
        )
    }

    fun updateTutorialProgress(step: Int, completed: Boolean, skipped: Boolean) {
        if (!_state.value.connected) return
        sendJson(
            JSONObject()
                .put("type", "update_tutorial_progress")
                .put("step", step.coerceAtLeast(0))
                .put("completed", completed)
                .put("skipped", skipped)
        )
    }

    fun claimTutorialReward(txId: String) {
        if (!_state.value.connected) return
        sendJson(
            JSONObject()
                .put("type", "claim_tutorial_reward")
                .put("txId", txId)
        )
    }

    fun craftItem(txId: String, recipeId: String) {
        if (!_state.value.connected) return
        sendJson(
            JSONObject()
                .put("type", "craft")
                .put("txId", txId)
                .put("recipeId", recipeId)
        )
    }

    fun selectCharacter(characterId: String) {
        if (!_state.value.connected) return
        sendJson(
            JSONObject()
                .put("type", "select_character")
                .put("characterId", characterId)
        )
    }

    private fun sendJson(obj: JSONObject) {
        webSocket?.send(obj.toString())
    }

    private fun handleMessage(text: String) {
        val msg = runCatching { JSONObject(text) }.getOrNull() ?: return
        when (msg.optString("type")) {
            "auth_ok" -> {
                lastPongReceivedMs = System.currentTimeMillis()
                val friendsArr = msg.optJSONArray("friends") ?: JSONArray()
                val friends = (0 until friendsArr.length()).mapNotNull { friendsArr.optString(it).takeIf(String::isNotBlank) }
                val regionsArr = msg.optJSONArray("regions")
                val regions = if (regionsArr != null && regionsArr.length() > 0) {
                    (0 until regionsArr.length()).mapNotNull { regionsArr.optString(it).takeIf(String::isNotBlank) }
                } else {
                    _state.value.regions
                }
                val providersArr = msg.optJSONArray("authProviders") ?: JSONArray()
                val providers = (0 until providersArr.length()).mapNotNull { providersArr.optString(it).takeIf(String::isNotBlank) }
                val wasReconnecting = reconnectAttempt > 0
                val inviteToRejoin = _state.value.activeInviteCode
                reconnectAttempt = 0
                _state.value = _state.value.copy(
                    connected = true,
                    connecting = false,
                    reconnectAttempt = 0,
                    sessionToken = msg.optString("sessionToken"),
                    playerId = msg.optString("playerId", _state.value.playerId),
                    photoUrl = msg.optString("photoUrl", _state.value.photoUrl),
                    facebookId = msg.optString("facebookId", _state.value.facebookId),
                    appleLinked = msg.optBoolean("appleLinked", providers.contains("apple.com") || _state.value.appleLinked),
                    authProviders = providers,
                    friendCode = msg.optString("friendCode"),
                    friends = friends,
                    friendsList = parseFriendsList(msg.optJSONArray("friendsList")),
                    incomingRequests = parseRequests(msg.optJSONArray("incomingRequests")),
                    outgoingRequests = parseRequests(msg.optJSONArray("outgoingRequests")),
                    regions = regions,
                    lastError = null
                )
                if (msg.has("ownedWeapons") || msg.has("cash")) {
                    onInventoryRestored(parseInventorySnapshot(msg))
                }
                if (wasReconnecting && inviteToRejoin.isNotBlank()) {
                    joinByInviteCode(inviteToRejoin, lastWeaponId, lastAuthDisplayName.ifBlank { "Survivor" })
                }
            }
            "inventory_restored" -> {
                onInventoryRestored(parseInventorySnapshot(msg))
            }
            "tx_ok" -> {
                val txId = msg.optString("txId")
                val duplicate = msg.optBoolean("duplicate", false)
                if (msg.has("ownedWeapons") || msg.has("cash")) {
                    onPurchaseConfirmed(txId, parseInventorySnapshot(msg), duplicate)
                }
            }
            "account_linked" -> {
                val providersArr = msg.optJSONArray("authProviders") ?: JSONArray()
                val providers = (0 until providersArr.length()).mapNotNull { providersArr.optString(it).takeIf(String::isNotBlank) }
                _state.value = _state.value.copy(
                    playerId = msg.optString("playerId", _state.value.playerId),
                    facebookId = msg.optString("facebookId", _state.value.facebookId),
                    appleLinked = msg.optBoolean("appleLinked", providers.contains("apple.com") || _state.value.appleLinked),
                    photoUrl = msg.optString("photoUrl", _state.value.photoUrl),
                    authProviders = providers,
                    linkAccountError = null,
                    lastError = null
                )
            }
            "link_code_created" -> {
                _state.value = _state.value.copy(
                    activeLinkCode = msg.optString("code"),
                    activeLinkCodeExpiresAt = msg.optLong("expiresAt", 0L),
                    linkCodeStatus = "CREATED",
                    linkCodeError = null
                )
            }
            "link_code_error" -> {
                _state.value = _state.value.copy(
                    linkCodeStatus = "",
                    linkCodeError = msg.optString("message").ifBlank { msg.optString("code", "LINK_CODE_ERROR") }
                )
            }
            "account_link_success" -> {
                val providersArr = msg.optJSONArray("authProviders") ?: JSONArray()
                val providers = (0 until providersArr.length()).mapNotNull { providersArr.optString(it).takeIf(String::isNotBlank) }
                _state.value = _state.value.copy(
                    playerId = msg.optString("playerId", _state.value.playerId),
                    authProviders = if (providers.isNotEmpty()) providers else _state.value.authProviders,
                    activeLinkCode = "",
                    activeLinkCodeExpiresAt = 0L,
                    linkCodeStatus = "LINKED",
                    linkCodeError = null,
                    lastError = null
                )
                if (msg.has("ownedWeapons") || msg.has("cash")) {
                    onAccountLinkSuccess(parseInventorySnapshot(msg))
                }
            }
            "pong" -> {
                val now = System.currentTimeMillis()
                lastPongReceivedMs = now
                val sent = msg.optLong("clientTime", lastPingSentMs)
                if (sent > 0L) {
                    val rtt = (now - sent).toInt().coerceIn(1, 9999)
                    _state.value = _state.value.copy(pingMs = rtt)
                }
            }
            "search_players_result" -> {
                _state.value = _state.value.copy(
                    searchQuery = msg.optString("query", _state.value.searchQuery),
                    searchResults = parseSearchResults(msg.optJSONArray("results")),
                    lastError = null
                )
            }
            "friend_added", "friends_update", "friend_request_sent" -> {
                val friendUidsArr = msg.optJSONArray("friendUids")
                val friendsArr = friendUidsArr ?: msg.optJSONArray("friends") ?: JSONArray()
                val uids = (0 until friendsArr.length()).mapNotNull { friendsArr.optString(it).takeIf(String::isNotBlank) }
                _state.value = _state.value.copy(
                    friends = if (uids.isNotEmpty()) uids else _state.value.friends,
                    friendsList = parseFriendsList(msg.optJSONArray("friendsList") ?: msg.optJSONArray("friends")),
                    incomingRequests = parseRequests(msg.optJSONArray("incomingRequests")),
                    outgoingRequests = parseRequests(msg.optJSONArray("outgoingRequests")),
                    lastError = null
                )
            }
            "room_invite_received" -> {
                val invite = RoomInviteSummary(
                    inviteId = msg.optString("inviteId"),
                    fromPlayerId = msg.optString("fromPlayerId"),
                    fromName = msg.optString("fromName", "Survivor"),
                    inviteCode = msg.optString("inviteCode"),
                    mode = msg.optString("mode", "COOP"),
                    stage = msg.optInt("stage", 1)
                )
                if (invite.inviteId.isNotBlank()) {
                    _state.value = _state.value.copy(
                        pendingInvites = (_state.value.pendingInvites + invite).distinctBy { it.inviteId }
                    )
                }
            }
            "matchmake_status" -> {
                _state.value = _state.value.copy(
                    matchmakingMode = msg.optString("mode", _state.value.matchmakingMode),
                    matchmakingStatus = msg.optString("status"),
                    activeInviteCode = msg.optString("inviteCode", _state.value.activeInviteCode),
                    lastError = null
                )
            }
            "rooms_list", "rooms_list_updated" -> {
                _state.value = _state.value.copy(
                    publicRooms = parsePublicRooms(msg.optJSONArray("rooms")),
                    lastError = null
                )
            }
            "room_snapshot" -> {
                _state.value = _state.value.copy(
                    serverRoomId = msg.optString("roomId", _state.value.serverRoomId),
                    serverRoomName = msg.optString("roomName", _state.value.serverRoomName),
                    serverRoomHostUid = msg.optString("hostUid", _state.value.serverRoomHostUid),
                    serverRoomMode = msg.optString("mode", _state.value.serverRoomMode),
                    serverRoomPvpFormat = msg.optString("pvpFormat", _state.value.serverRoomPvpFormat),
                    serverRoomStage = msg.optInt("stage", _state.value.serverRoomStage),
                    serverRoomStatus = msg.optString("status", _state.value.serverRoomStatus),
                    serverRoomMaxPlayers = msg.optInt("maxPlayers", _state.value.serverRoomMaxPlayers),
                    serverRoomMinPlayersToStart = msg.optInt("minPlayersToStart", _state.value.serverRoomMinPlayersToStart),
                    serverRoomIsPublic = msg.optBoolean("isPublic", _state.value.serverRoomIsPublic),
                    serverRoomJoinPolicy = msg.optString("joinPolicy", _state.value.serverRoomJoinPolicy),
                    serverRoomHasPassword = msg.optBoolean("hasPassword", _state.value.serverRoomHasPassword),
                    activeInviteCode = msg.optString("inviteCode", _state.value.activeInviteCode),
                    selectedRegion = msg.optString("region", _state.value.selectedRegion),
                    squadMembers = parseSquadMembers(msg.optJSONArray("players")),
                    lastError = null
                )
            }
            "left_room", "kicked_from_room" -> {
                _state.value = _state.value.copy(
                    serverRoomId = "",
                    serverRoomName = "",
                    serverRoomHostUid = "",
                    serverRoomStatus = "",
                    serverRoomHasPassword = false,
                    serverRoomJoinPolicy = "OPEN",
                    activeInviteCode = "",
                    squadMembers = emptyList()
                )
            }
            "invite_cancelled" -> {
                val cancelledId = msg.optString("inviteId")
                if (cancelledId.isNotBlank()) {
                    _state.value = _state.value.copy(
                        pendingInvites = _state.value.pendingInvites.filterNot { it.inviteId == cancelledId }
                    )
                }
            }
            "player_left" -> {
                val leftUid = msg.optString("uid")
                val nextHost = msg.optString("hostUid", _state.value.serverRoomHostUid)
                _state.value = _state.value.copy(
                    serverRoomHostUid = nextHost,
                    squadMembers = _state.value.squadMembers.filterNot { it.uid == leftUid }
                )
            }
            "gift_received" -> {
                onGiftReceived(msg.optString("kind", "HEAL"), msg.optInt("amount", 20))
            }
            "pvp_damage" -> {
                onPvpDamage(msg.optInt("damage", 10))
            }
            "tx_rejected" -> {
                val txId = msg.optString("txId")
                val code = msg.optString("code")
                val humanReason = msg.optString("reason").ifBlank { msg.optString("message", "PURCHASE_REJECTED") }
                if (code.startsWith("FB_") || code.startsWith("APPLE_") || code == "DIFFERENT_FACEBOOK_ALREADY_BOUND" || code == "DIFFERENT_APPLE_ALREADY_BOUND") {
                    _state.value = _state.value.copy(linkAccountError = humanReason, lastError = humanReason)
                } else {
                    _state.value = _state.value.copy(lastError = humanReason)
                    onPurchaseRejected(txId, code.ifBlank { humanReason })
                }
            }
            "error", "auth_error" -> {
                val err = msg.optString("message").ifBlank { msg.optString("reason", "Server error") }
                _state.value = _state.value.copy(lastError = err)
            }
        }
    }

    private fun parseInventorySnapshot(msg: JSONObject): ServerInventorySnapshot {
        val clearedArr = msg.optJSONArray("clearedStages") ?: JSONArray()
        val cleared = (0 until clearedArr.length()).mapNotNull { clearedArr.optLong(it).takeIf { v -> v > 0L } }
        val weaponsArr = msg.optJSONArray("ownedWeapons") ?: JSONArray()
        val ownedWeapons = (0 until weaponsArr.length()).mapNotNull { weaponsArr.optString(it).takeIf(String::isNotBlank) }
            .ifEmpty { listOf("RED9") }
        val eqArr = msg.optJSONArray("ownedEquipment") ?: JSONArray()
        val ownedEquipment = (0 until eqArr.length()).mapNotNull { eqArr.optString(it).takeIf(String::isNotBlank) }
        val upgrades = mutableMapOf<String, Map<String, Long>>()
        msg.optJSONObject("upgrades")?.let { uObj ->
            uObj.keys().forEach { w ->
                val sObj = uObj.optJSONObject(w) ?: return@forEach
                val m = mutableMapOf<String, Long>()
                sObj.keys().forEach { s -> m[s] = sObj.optLong(s, 1L) }
                upgrades[w] = m
            }
        }
        val ammo = mutableMapOf<String, Long>()
        msg.optJSONObject("ammoReserve")?.let { aObj ->
            aObj.keys().forEach { k -> ammo[k] = aObj.optLong(k, 0L) }
        }
        val treasures = mutableMapOf<String, Long>()
        msg.optJSONObject("treasures")?.let { tObj ->
            tObj.keys().forEach { k -> treasures[k] = tObj.optLong(k, 0L) }
        }
        val eqWeapon = msg.optString("equippedWeapon", "RED9").ifBlank { "RED9" }
        val orderArr = msg.optJSONArray("weaponBagOrder") ?: JSONArray()
        val bagOrder = (0 until orderArr.length()).mapNotNull { orderArr.optString(it).takeIf(String::isNotBlank) }
        return ServerInventorySnapshot(
            playerId = msg.optString("playerId", _state.value.playerId),
            inventoryVersion = msg.optLong("inventoryVersion", 0L),
            cash = msg.optLong("cash", 600L).coerceAtLeast(0L),
            gems = msg.optLong("gems", 8L).coerceAtLeast(0L),
            highestStage = msg.optLong("highestStage", 1L).coerceIn(1L, 400L),
            clearedStages = cleared,
            selectedCharacter = msg.optString("selectedCharacter", "FARES_TACTICAL"),
            ownedWeapons = ownedWeapons,
            ownedEquipment = ownedEquipment,
            equippedHelmet = msg.optString("equippedHelmet", ""),
            equippedArmor = msg.optString("equippedArmor", ""),
            equippedUtility = msg.optString("equippedUtility", ""),
            equippedWeapon = eqWeapon,
            primaryWeaponSlot = msg.optString("primaryWeaponSlot", eqWeapon).ifBlank { eqWeapon },
            secondaryWeaponSlot = msg.optString("secondaryWeaponSlot", ""),
            activeSlot = msg.optInt("activeSlot", 1).coerceIn(1, 2),
            weaponBagOrder = bagOrder,
            loadoutModifiedAt = msg.optLong("loadoutModifiedAt", 0L).coerceAtLeast(0L),
            upgrades = upgrades,
            backpackTier = msg.optLong("backpackTier", 1L).coerceIn(1L, 6L),
            medkits = msg.optLong("medkits", 3L).coerceAtLeast(0L),
            grenades = msg.optLong("grenades", 2L).coerceAtLeast(0L),
            foodRations = msg.optLong("foodRations", 3L).coerceAtLeast(0L),
            waterBottles = msg.optLong("waterBottles", 3L).coerceAtLeast(0L),
            ammoReserve = ammo,
            scrap = msg.optLong("scrap", 8L).coerceAtLeast(0L),
            gunpowder = msg.optLong("gunpowder", 6L).coerceAtLeast(0L),
            herbs = msg.optLong("herbs", 5L).coerceAtLeast(0L),
            electronics = msg.optLong("electronics", 3L).coerceAtLeast(0L),
            rareParts = msg.optLong("rareParts", 0L).coerceAtLeast(0L),
            treasures = treasures,
            displayName = msg.optString("displayName", ""),
            ageGroup = msg.optString("ageGroup", ""),
            profileCompleted = msg.optBoolean("profileCompleted", false),
            saveVersion = msg.optLong("saveVersion", 3L).coerceAtLeast(1L),
            dailyStreak = msg.optLong("dailyStreak", 0L).coerceAtLeast(0L),
            lastDailyClaimDay = msg.optLong("lastDailyClaimDay", 0L).coerceAtLeast(0L),
            tutorialStep = msg.optInt("tutorialStep", 0).coerceAtLeast(0),
            tutorialCompleted = msg.optBoolean("tutorialCompleted", false),
            tutorialSkipped = msg.optBoolean("tutorialSkipped", false),
            tutorialRewardClaimed = msg.optBoolean("tutorialRewardClaimed", false),
            operationLog = msg.optJSONArray("operationLog")?.let { arr ->
                (0 until arr.length()).mapNotNull { arr.optString(it).takeIf(String::isNotBlank) }
            }.orEmpty()
        )
    }

    private fun parseFriendsList(arr: JSONArray?): List<FriendSummary> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val obj = arr.optJSONObject(i) ?: return@mapNotNull null
            val uid = obj.optString("uid")
            if (uid.isBlank()) return@mapNotNull null
            FriendSummary(
                uid = uid,
                playerId = obj.optString("playerId"),
                displayName = obj.optString("displayName", "Survivor"),
                status = obj.optString("status", "OFFLINE"),
                lastSeen = if (obj.isNull("lastSeen")) 0L else obj.optLong("lastSeen", 0L)
            )
        }
    }

    private fun parseSearchResults(arr: JSONArray?): List<PlayerSearchResult> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val obj = arr.optJSONObject(i) ?: return@mapNotNull null
            val uid = obj.optString("uid")
            if (uid.isBlank()) return@mapNotNull null
            PlayerSearchResult(
                uid = uid,
                playerId = obj.optString("playerId"),
                displayName = obj.optString("displayName", "Survivor"),
                status = obj.optString("status", "OFFLINE"),
                lastSeen = if (obj.isNull("lastSeen")) 0L else obj.optLong("lastSeen", 0L),
                selectedCharacter = obj.optString("selectedCharacter", "FARES_TACTICAL"),
                level = obj.optInt("level", 1),
                isFriend = obj.optBoolean("isFriend", false),
                requestSent = obj.optBoolean("requestSent", false),
                requestReceived = obj.optBoolean("requestReceived", false)
            )
        }
    }

    private fun parseRequests(arr: JSONArray?): List<FriendRequestSummary> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val obj = arr.optJSONObject(i) ?: return@mapNotNull null
            val uid = obj.optString("uid")
            if (uid.isBlank()) return@mapNotNull null
            FriendRequestSummary(
                uid = uid,
                playerId = obj.optString("playerId"),
                displayName = obj.optString("displayName", "Survivor")
            )
        }
    }

    private fun parseSquadMembers(arr: JSONArray?): List<SquadMemberSummary> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val obj = arr.optJSONObject(i) ?: return@mapNotNull null
            val uid = obj.optString("uid")
            if (uid.isBlank()) return@mapNotNull null
            SquadMemberSummary(
                uid = uid,
                playerId = obj.optString("playerId"),
                name = obj.optString("name", "Survivor"),
                characterId = obj.optString("characterId", "FARES_TACTICAL"),
                weaponId = obj.optString("weaponId", "RED9"),
                level = obj.optInt("level", 1).coerceAtLeast(1),
                ready = obj.optBoolean("ready", false),
                team = obj.optString("team", "A"),
                connected = obj.optBoolean("connected", true),
                secondaryWeaponSlot = obj.optString("secondaryWeaponSlot", ""),
                animState = obj.optString("animState", "IDLE")
            )
        }
    }

    internal fun parsePublicRooms(arr: JSONArray?): List<PublicRoomSummary> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val obj = arr.optJSONObject(i) ?: return@mapNotNull null
            val roomId = obj.optString("roomId")
            if (roomId.isBlank()) return@mapNotNull null
            PublicRoomSummary(
                roomId = roomId,
                roomName = obj.optString("roomName", roomId),
                hostName = obj.optString("hostName", "Host"),
                region = obj.optString("region", "eu-west"),
                mode = obj.optString("mode", "COOP"),
                pvpFormat = obj.optString("pvpFormat", "SOLO"),
                stage = obj.optInt("stage", 1).coerceAtLeast(1),
                playerCount = obj.optInt("playerCount", 0).coerceAtLeast(0),
                maxPlayers = obj.optInt("maxPlayers", 4).coerceAtLeast(1),
                minPlayersToStart = obj.optInt("minPlayersToStart", 1).coerceAtLeast(1),
                availableSlots = obj.optInt("availableSlots", 0).coerceAtLeast(0),
                isPublic = obj.optBoolean("isPublic", true),
                joinPolicy = obj.optString("joinPolicy", "OPEN"),
                hasPassword = obj.optBoolean("hasPassword", false),
                status = obj.optString("status", "WAITING"),
                inviteCode = obj.optString("inviteCode", "")
            )
        }
    }

    fun release() {
        disconnect()
        cancelHeartbeat()
        reconnectExecutor.shutdownNow()
        httpClient.dispatcher.executorService.shutdown()
    }

    companion object {
        const val DEFAULT_PUBLIC_SERVER_URL = "wss://zombie-survival-3d-server.onrender.com"
        private const val HEARTBEAT_INTERVAL_MS = 15_000L
        private const val HEARTBEAT_TIMEOUT_MS = 40_000L
        private const val MAX_RECONNECT_DISPLAY_ATTEMPTS = 99
        private val BACKOFF_DELAYS_MS = longArrayOf(2000L, 4000L, 8000L, 15000L, 20000L)

        /**
         * Selects the closest regional multiplayer bucket strictly from device UTC offset.
         * Used internally without exposing region codes or server URLs in the player UI.
         */
        fun chooseBestRegion(rawOffsetMs: Int = TimeZone.getDefault().rawOffset): String {
            val offsetHours = rawOffsetMs / 3_600_000f
            return when {
                offsetHours <= -2.5f -> "us-east"
                offsetHours < 2.5f -> "eu-west"
                offsetHours < 5.25f -> "me-central"
                else -> "ap-south"
            }
        }
    }
}
