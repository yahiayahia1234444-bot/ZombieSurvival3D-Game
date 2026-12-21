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

data class ServerConnectionState(
    val serverUrl: String = "",
    val connected: Boolean = false,
    val connecting: Boolean = false,
    val pingMs: Int = -1,
    val sessionToken: String = "",
    val friendCode: String = "",
    val friends: List<String> = emptyList(),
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

    fun connect(rawUrl: String, uid: String, selectedCharacter: String) {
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
                _state.value = _state.value.copy(
                    connected = true,
                    connecting = false,
                    sessionToken = msg.optString("sessionToken"),
                    friendCode = msg.optString("friendCode"),
                    friends = friends,
                    regions = regions,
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
            "friend_added" -> {
                val friendsArr = msg.optJSONArray("friends") ?: JSONArray()
                val friends = (0 until friendsArr.length()).mapNotNull { friendsArr.optString(it).takeIf(String::isNotBlank) }
                _state.value = _state.value.copy(friends = friends, lastError = null)
            }
            "room_snapshot" -> {
                _state.value = _state.value.copy(
                    activeInviteCode = msg.optString("inviteCode", _state.value.activeInviteCode),
                    selectedRegion = msg.optString("region", _state.value.selectedRegion),
                    lastError = null
                )
            }
            "gift_received" -> {
                onGiftReceived(msg.optString("kind", "HEAL"), msg.optInt("amount", 20))
            }
            "pvp_damage" -> {
                onPvpDamage(msg.optInt("damage", 10))
            }
            "error", "tx_rejected" -> {
                val err = msg.optString("message").ifBlank { msg.optString("reason", "Server error") }
                _state.value = _state.value.copy(lastError = err)
            }
        }
    }

    fun release() {
        disconnect()
        httpClient.dispatcher.executorService.shutdown()
    }
}
