package com.example.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class FriendSummary(
    val uid: String,
    val playerId: String,
    val displayName: String,
    val status: String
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
    val connected: Boolean
)

data class ServerConnectionState(
    val serverUrl: String = "",
    val connected: Boolean = false,
    val connecting: Boolean = false,
    val pingMs: Int = -1,
    val sessionToken: String = "",
    val playerId: String = "",
    val photoUrl: String = "",
    val facebookId: String = "",
    val authProviders: List<String> = emptyList(),
    val friendCode: String = "",
    val friends: List<String> = emptyList(),
    val friendsList: List<FriendSummary> = emptyList(),
    val incomingRequests: List<FriendRequestSummary> = emptyList(),
    val outgoingRequests: List<FriendRequestSummary> = emptyList(),
    val pendingInvites: List<RoomInviteSummary> = emptyList(),
    val squadMembers: List<SquadMemberSummary> = emptyList(),
    val serverRoomId: String = "",
    val serverRoomHostUid: String = "",
    val serverRoomMode: String = "COOP",
    val serverRoomStage: Int = 1,
    val serverRoomStatus: String = "",
    val matchmakingStatus: String = "",
    val matchmakingMode: String = "",
    val regions: List<String> = listOf("eu-west", "us-east", "me-central", "ap-south"),
    val selectedRegion: String = "eu-west",
    val activeInviteCode: String = "",
    val lastError: String? = null
)

/**
 * Real OkHttp WebSocket client for the optional self-hosted Node.js server (`server/index.js`).
 * By default `serverUrl` is empty and multiplayer runs via Firebase Firestore Real-Time.
 * When a user enters or configures a deployed `wss://` endpoint, this client connects directly.
 */
class GameServerClient(
    private val onGiftReceived: (kind: String, amount: Int) -> Unit = { _, _ -> },
    private val onPvpDamage: (damage: Int) -> Unit = {}
) {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    private var webSocket: WebSocket? = null
    private var lastPingSentMs: Long = 0L

    private val _state = MutableStateFlow(ServerConnectionState())
    val state: StateFlow<ServerConnectionState> = _state.asStateFlow()

    fun isValidServerUrl(raw: String): Boolean {
        val trimmed = raw.trim()
        return trimmed.startsWith("wss://") || trimmed.startsWith("ws://")
    }

    fun selectRegion(region: String) {
        _state.value = _state.value.copy(selectedRegion = region)
    }

    fun connect(
        rawUrl: String,
        uid: String,
        selectedCharacter: String,
        displayName: String = "",
        photoUrl: String = "",
        providers: List<String> = emptyList()
    ) {
        val url = rawUrl.trim()
        if (!isValidServerUrl(url)) {
            _state.value = _state.value.copy(
                connected = false,
                connecting = false,
                lastError = "Use a valid ws:// or wss:// server URL"
            )
            return
        }
        disconnect()
        _state.value = _state.value.copy(serverUrl = url, connecting = true, lastError = null)
        val request = Request.Builder().url(url).build()
        webSocket = httpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                val authMsg = JSONObject().apply {
                    put("type", "auth")
                    put("uid", uid)
                    put("selectedCharacter", selectedCharacter)
                    if (displayName.isNotBlank()) put("displayName", displayName)
                    if (photoUrl.isNotBlank()) put("photoUrl", photoUrl)
                    if (providers.isNotEmpty()) put("providers", JSONArray(providers))
                    val existingToken = _state.value.sessionToken
                    if (existingToken.isNotBlank()) put("sessionToken", existingToken)
                }
                webSocket.send(authMsg.toString())
                sendPing()
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleMessage(text)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                _state.value = _state.value.copy(
                    connected = false,
                    connecting = false,
                    lastError = t.localizedMessage ?: "Connection failed"
                )
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                _state.value = _state.value.copy(connected = false, connecting = false)
            }
        })
    }

    fun disconnect() {
        webSocket?.close(1000, "User disconnect")
        webSocket = null
        _state.value = _state.value.copy(connected = false, connecting = false, activeInviteCode = "", pingMs = -1)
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
        val clean = targetPlayerId.trim().uppercase()
        if (clean.length < 4) return
        sendJson(JSONObject().put("type", "send_friend_request").put("targetPlayerId", clean))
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

    fun requestMatchmake(mode: String, stage: Int, weaponId: String, name: String, cancel: Boolean = false) {
        if (!_state.value.connected) return
        sendJson(
            JSONObject()
                .put("type", "matchmake")
                .put("mode", mode)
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
        sendJson(JSONObject().put("type", "link_facebook").put("accessToken", accessToken))
    }

    fun createServerRoom(mode: String, pvpFormat: String, stage: Int, weaponId: String, name: String) {
        sendJson(
            JSONObject()
                .put("type", "create_room")
                .put("region", _state.value.selectedRegion)
                .put("mode", mode)
                .put("pvpFormat", pvpFormat)
                .put("stage", stage)
                .put("weaponId", weaponId)
                .put("name", name)
        )
    }

    fun joinByInviteCode(inviteCode: String, weaponId: String, name: String) {
        val clean = inviteCode.trim().uppercase()
        if (clean.length < 4) return
        sendJson(
            JSONObject()
                .put("type", "join_room")
                .put("inviteCode", clean)
                .put("weaponId", weaponId)
                .put("name", name)
        )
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

    fun syncPlayerState(x: Float, y: Float, z: Float, yaw: Float, hp: Int, weaponId: String) {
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
        )
    }

    private fun sendJson(obj: JSONObject) {
        webSocket?.send(obj.toString())
    }

    private fun handleMessage(text: String) {
        val msg = runCatching { JSONObject(text) }.getOrNull() ?: return
        when (msg.optString("type")) {
            "auth_ok" -> {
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
                _state.value = _state.value.copy(
                    connected = true,
                    connecting = false,
                    sessionToken = msg.optString("sessionToken"),
                    playerId = msg.optString("playerId", _state.value.playerId),
                    photoUrl = msg.optString("photoUrl", _state.value.photoUrl),
                    facebookId = msg.optString("facebookId", _state.value.facebookId),
                    authProviders = providers,
                    friendCode = msg.optString("friendCode"),
                    friends = friends,
                    friendsList = parseFriendsList(msg.optJSONArray("friendsList")),
                    incomingRequests = parseRequests(msg.optJSONArray("incomingRequests")),
                    outgoingRequests = parseRequests(msg.optJSONArray("outgoingRequests")),
                    regions = regions,
                    lastError = null
                )
            }
            "account_linked" -> {
                val providersArr = msg.optJSONArray("authProviders") ?: JSONArray()
                val providers = (0 until providersArr.length()).mapNotNull { providersArr.optString(it).takeIf(String::isNotBlank) }
                _state.value = _state.value.copy(
                    playerId = msg.optString("playerId", _state.value.playerId),
                    facebookId = msg.optString("facebookId", _state.value.facebookId),
                    photoUrl = msg.optString("photoUrl", _state.value.photoUrl),
                    authProviders = providers,
                    lastError = null
                )
            }
            "pong" -> {
                val sent = msg.optLong("clientTime", lastPingSentMs)
                if (sent > 0L) {
                    val rtt = (System.currentTimeMillis() - sent).toInt().coerceIn(1, 9999)
                    _state.value = _state.value.copy(pingMs = rtt)
                }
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
            "room_snapshot" -> {
                _state.value = _state.value.copy(
                    serverRoomId = msg.optString("roomId", _state.value.serverRoomId),
                    serverRoomHostUid = msg.optString("hostUid", _state.value.serverRoomHostUid),
                    serverRoomMode = msg.optString("mode", _state.value.serverRoomMode),
                    serverRoomStage = msg.optInt("stage", _state.value.serverRoomStage),
                    serverRoomStatus = msg.optString("status", _state.value.serverRoomStatus),
                    activeInviteCode = msg.optString("inviteCode", _state.value.activeInviteCode),
                    selectedRegion = msg.optString("region", _state.value.selectedRegion),
                    squadMembers = parseSquadMembers(msg.optJSONArray("players")),
                    lastError = null
                )
            }
            "left_room", "kicked_from_room" -> {
                _state.value = _state.value.copy(
                    serverRoomId = "",
                    serverRoomHostUid = "",
                    serverRoomStatus = "",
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
            "error", "auth_error", "tx_rejected" -> {
                val err = msg.optString("message").ifBlank { msg.optString("reason", "Server error") }
                _state.value = _state.value.copy(lastError = err)
            }
        }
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
                status = obj.optString("status", "OFFLINE")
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
                connected = obj.optBoolean("connected", true)
            )
        }
    }

    fun release() {
        disconnect()
        httpClient.dispatcher.executorService.shutdown()
    }
}
