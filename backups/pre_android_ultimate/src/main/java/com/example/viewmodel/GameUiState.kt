package com.example.viewmodel

import com.example.data.ServerConnectionState
import com.example.game.model.OnlineRoom
import com.example.game.model.PlayerProfile
import com.example.game.model.RoomEvent
import com.example.game.model.RoomPlayerState

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class MainTab {
    HOME,
    STAGES,
    SHOP,
    INVENTORY,
    ONLINE,
    SETTINGS
}

data class ActiveMatchConfig(
    val stage: Int,
    val isReplay: Boolean,
    val roomId: String? = null
)

data class OnlineLobbyState(
    val connected: Boolean = true,
    val statusMessage: String = "",
    val waitingRooms: List<OnlineRoom> = emptyList(),
    val activeRoom: OnlineRoom? = null,
    val roomStates: List<RoomPlayerState> = emptyList(),
    val roomEvents: List<RoomEvent> = emptyList(),
    val error: String? = null,
    val serverState: ServerConnectionState = ServerConnectionState()
)

enum class FeedbackSeverity {
    SUCCESS,
    INFO,
    WARNING,
    ERROR
}

data class GameFeedbackToast(
    val message: String,
    val isError: Boolean = false,
    val seq: Long = System.currentTimeMillis(),
    val title: String = "",
    val severity: FeedbackSeverity = if (isError) FeedbackSeverity.ERROR else FeedbackSeverity.SUCCESS,
    val retryAction: (() -> Unit)? = null
)
