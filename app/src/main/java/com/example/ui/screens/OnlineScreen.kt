package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import com.example.ui.components.CharacterAvatarBadge
import com.example.ui.components.SafeOutlinedTextField
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ConnectionStatus
import com.example.game.model.AppLanguage
import com.example.game.model.CharacterPreset
import com.example.game.model.OnlineRoom
import com.example.game.model.PlayerProfile
import com.example.game.model.SurvivorGender
import com.example.ui.AssetIcons
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.EmeraldBio
import com.example.ui.theme.HazardAmber
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.SignalCyan
import com.example.viewmodel.OnlineLobbyState

@Composable
fun OnlineScreen(
    profile: PlayerProfile,
    onlineState: OnlineLobbyState,
    currentUserId: String,
    offlineMode: Boolean = false,
    onCreateRoom: (mode: String, pvpFormat: String, stage: Int) -> Unit,
    onJoinRoom: (OnlineRoom) -> Unit,
    onLeaveRoom: () -> Unit,
    onStartRoom: () -> Unit,
    onSendHealGift: () -> Unit,
    onSendAmmoGift: () -> Unit,
    onConnectServer: (String) -> Unit = {},
    onDisconnectServer: () -> Unit = {},
    onSelectRegion: (String) -> Unit = {},
    onAddFriendCode: (String) -> Unit = {},
    onSendFriendRequest: (String) -> Unit = {},
    onSearchPlayers: (String) -> Unit = {},
    onClearPlayerSearch: () -> Unit = {},
    onAcceptFriendRequest: (String) -> Unit = {},
    onRejectFriendRequest: (String) -> Unit = {},
    onRemoveFriend: (String) -> Unit = {},
    onInviteFriend: (String) -> Unit = {},
    onRespondInvite: (String, Boolean) -> Unit = { _, _ -> },
    onMatchmake: (String, Boolean) -> Unit = { _, _ -> },
    onJoinInviteCode: (String) -> Unit = {},
    onSetSquadReady: (Boolean) -> Unit = {},
    onKickMember: (String) -> Unit = {},
    onTransferLeader: (String) -> Unit = {},
    onStartServerRoom: () -> Unit = {},
    onLeaveServerRoom: () -> Unit = {},
    onCreateServerRoom: (mode: String, pvpFormat: String, stage: Int) -> Unit = { _, _, _ -> },
    onSwitchTeam: (String) -> Unit = {},
    onRefreshPublicRooms: (mode: String, pvpFormat: String, query: String) -> Unit = { _, _, _ -> },
    onJoinPublicRoom: (roomId: String, password: String) -> Unit = { _, _ -> },
    onCreateAdvancedServerRoom: (
        mode: String,
        pvpFormat: String,
        stage: Int,
        roomName: String,
        isPublic: Boolean,
        joinPolicy: String,
        password: String,
        minPlayersToStart: Int
    ) -> Unit = { _, _, _, _, _, _, _, _ -> }
) {
    val lang = profile.languageEnum()
    val isAr = lang == AppLanguage.AR
    val clipboard = LocalClipboardManager.current
    var selectedMode by remember { mutableStateOf("COOP") }
    var selectedPvpFormat by remember { mutableStateOf("1V1") }
    var friendCodeInput by remember { mutableStateOf("") }
    var inviteCodeInput by remember { mutableStateOf("") }
    var copiedId by remember { mutableStateOf(false) }
    var roomNameInput by remember { mutableStateOf("") }
    var roomIsPublic by remember { mutableStateOf(true) }
    var roomInviteOnly by remember { mutableStateOf(false) }
    var roomPinInput by remember { mutableStateOf("") }
    var roomMinPlayers by remember { mutableStateOf(1) }
    var browserSearch by remember { mutableStateOf("") }
    var browserMode by remember { mutableStateOf("ALL") }
    var pinDialogRoomId by remember { mutableStateOf<String?>(null) }
    var pinDialogValue by remember { mutableStateOf("") }
    val active = onlineState.activeRoom
    val srv = onlineState.serverState

    val connStatus = when {
        offlineMode -> ConnectionStatus.OFFLINE
        srv.connected -> ConnectionStatus.CONNECTED
        srv.status == ConnectionStatus.RECONNECTING -> ConnectionStatus.RECONNECTING
        srv.status == ConnectionStatus.CONNECTING -> ConnectionStatus.CONNECTING
        onlineState.connected -> ConnectionStatus.CONNECTED
        else -> ConnectionStatus.OFFLINE
    }
    val statusColor = when (connStatus) {
        ConnectionStatus.CONNECTED -> EmeraldBio
        ConnectionStatus.CONNECTING -> SignalCyan
        ConnectionStatus.RECONNECTING -> HazardAmber
        ConnectionStatus.OFFLINE -> AlertCrimson
    }
    val statusLabel = when (connStatus) {
        ConnectionStatus.CONNECTED -> if (isAr) "متصل" else "Connected"
        ConnectionStatus.CONNECTING -> if (isAr) "جارٍ الاتصال" else "Connecting..."
        ConnectionStatus.RECONNECTING -> if (isAr) "إعادة الاتصال" else "Reconnecting..."
        ConnectionStatus.OFFLINE -> if (isAr) "غير متصل" else "Offline"
    }
    val statusSubtitle = when {
        offlineMode -> if (isAr) "وضع اللعب الفردي بدون إنترنت" else "Solo offline mode"
        connStatus == ConnectionStatus.CONNECTED -> if (isAr) "اللعب الجماعي والأصدقاء والغرف جاهزة" else "Squad, friends, and rooms are ready"
        connStatus == ConnectionStatus.RECONNECTING -> if (isAr) "تم فقدان الاتصال، تتم إعادة المحاولة تلقائياً" else "Connection lost, reconnecting automatically"
        connStatus == ConnectionStatus.CONNECTING -> if (isAr) "يتم التجهيز تلقائياً في الخلفية" else "Setting up automatically in the background"
        else -> if (isAr) "بانتظار توفر الإنترنت للعب الجماعي" else "Waiting for internet connection"
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianNight)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Left column: Clean Status Badge + Squad Lobby + Create/Join Room
        LazyColumn(
            modifier = Modifier
                .weight(0.95f)
                .fillMaxHeight(),
            contentPadding = PaddingValues(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Surface(
                    color = statusColor.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, statusColor.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                        .testTag("online_status_badge")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(statusColor)
                                )
                                Icon(
                                    if (connStatus == ConnectionStatus.CONNECTED) Icons.Default.CloudDone else Icons.Default.CloudOff,
                                    contentDescription = null,
                                    tint = statusColor,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = statusLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = statusColor,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (srv.connected && srv.pingMs > 0) {
                                Surface(
                                    color = ObsidianNight.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "${srv.pingMs} ms",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (srv.pingMs < 120) EmeraldBio else HazardAmber,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = statusSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2
                        )
                        if (profile.playerId.isNotBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Player ID: ${profile.playerId}" + if (copiedId) (if (isAr) " (تم النسخ)" else " (Copied)") else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SignalCyan,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.testTag("online_player_id")
                                )
                                IconButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(profile.playerId))
                                        copiedId = true
                                    },
                                    modifier = Modifier.testTag("copy_player_id_button")
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy Player ID", tint = SignalCyan, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }

            // Dedicated 4-Slot Team Lobby (Real squad members only — zero bots or fake teammates)
            item {
                val isServerSquad = srv.connected && srv.squadMembers.isNotEmpty()
                val amLeader = isServerSquad && srv.serverRoomHostUid == currentUserId
                val myMember = srv.squadMembers.firstOrNull { it.uid == currentUserId }
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.5.dp, if (isServerSquad) SignalCyan else MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                        .testTag("team_lobby_card")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                if (isAr) "لوبي الفريق (4 لاعبين كحد أقصى)" else "Team Lobby (Max 4 Players)",
                                style = MaterialTheme.typography.titleSmall,
                                color = SignalCyan,
                                fontWeight = FontWeight.Bold
                            )
                            if (isServerSquad && srv.activeInviteCode.isNotBlank()) {
                                Surface(
                                    color = HazardAmber.copy(alpha = 0.2f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        "${if (isAr) "كود:" else "Code:"} ${srv.activeInviteCode}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = HazardAmber,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        for (rowStart in 0..2 step 2) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                for (slotIdx in rowStart..rowStart + 1) {
                                    val member = srv.squadMembers.getOrNull(slotIdx)
                                    Surface(
                                        color = if (member != null) ObsidianNight.copy(alpha = 0.85f) else ObsidianNight.copy(alpha = 0.35f),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .border(
                                                1.dp,
                                                when {
                                                    member == null -> MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                                                    member.ready -> EmeraldBio
                                                    else -> SignalCyan.copy(alpha = 0.55f)
                                                },
                                                RoundedCornerShape(10.dp)
                                            )
                                    ) {
                                        if (member == null) {
                                            Box(
                                                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 8.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    if (isAr) "خانة فارغة #${slotIdx + 1}" else "Empty Slot #${slotIdx + 1}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        } else {
                                            val preset = CharacterPreset.fromName(member.characterId, SurvivorGender.BOY)
                                            val isLeader = member.uid == srv.serverRoomHostUid
                                            Column(
                                                modifier = Modifier.padding(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    CharacterAvatarBadge(
                                                        preset = preset,
                                                        contentDesc = member.name,
                                                        modifier = Modifier.size(32.dp),
                                                        cornerRadius = 7.dp
                                                    )
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                                            if (isLeader) {
                                                                Icon(Icons.Default.Star, contentDescription = "Leader", tint = HazardAmber, modifier = Modifier.size(13.dp))
                                                            }
                                                            Text(member.name, style = MaterialTheme.typography.labelMedium, color = Color.White, maxLines = 1)
                                                        }
                                                        Text(
                                                            "Lv.${member.level} • ${member.playerId.ifBlank { member.uid.take(6) }}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1
                                                        )
                                                    }
                                                }
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        if (member.ready) (if (isAr) "جاهز" else "READY") else (if (isAr) "ينتظر" else "NOT READY"),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (member.ready) EmeraldBio else HazardAmber,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    if (amLeader && member.uid != currentUserId) {
                                                        Row {
                                                            IconButton(onClick = { onTransferLeader(member.uid) }) {
                                                                Icon(Icons.Default.SwapHoriz, contentDescription = "Make Leader", tint = HazardAmber, modifier = Modifier.size(16.dp))
                                                            }
                                                            IconButton(onClick = { onKickMember(member.uid) }) {
                                                                Icon(Icons.Default.Close, contentDescription = "Kick Member", tint = AlertCrimson, modifier = Modifier.size(16.dp))
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (isServerSquad) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Button(
                                    onClick = { onSetSquadReady(!(myMember?.ready ?: false)) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (myMember?.ready == true) HazardAmber else EmeraldBio,
                                        contentColor = ObsidianNight
                                    ),
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("squad_ready_button")
                                ) {
                                    Text(
                                        if (myMember?.ready == true) (if (isAr) "إلغاء الاستعداد" else "Unready")
                                        else (if (isAr) "جاهز" else "Ready"),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                                if (srv.serverRoomMode == "PVP" && srv.serverRoomStatus == "WAITING") {
                                    val targetTeam = if (myMember?.team == "A") "B" else "A"
                                    OutlinedButton(
                                        onClick = { onSwitchTeam(targetTeam) },
                                        modifier = Modifier.height(48.dp).testTag("squad_switch_team_button")
                                    ) {
                                        Text(
                                            if (isAr) "فريق $targetTeam" else "Team $targetTeam",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                                if (amLeader && srv.serverRoomStatus == "WAITING") {
                                    Button(
                                        onClick = onStartServerRoom,
                                        colors = ButtonDefaults.buttonColors(containerColor = SignalCyan, contentColor = ObsidianNight),
                                        modifier = Modifier.weight(1f).height(48.dp).testTag("squad_start_button")
                                    ) {
                                        Text(if (isAr) "بدء الفريق" else "Start Squad", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                OutlinedButton(
                                    onClick = onLeaveServerRoom,
                                    modifier = Modifier.height(48.dp).testTag("squad_leave_button")
                                ) {
                                    Text(if (isAr) "مغادرة" else "Leave", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        } else if (srv.connected) {
                            SafeOutlinedTextField(
                                value = roomNameInput,
                                onValueChange = { roomNameInput = it },
                                maxLength = 28,
                                singleLine = true,
                                label = { Text(if (isAr) "اسم الغرفة (اختياري)" else "Room name (optional)") },
                                modifier = Modifier.fillMaxWidth().testTag("create_room_name_input")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FilterChip(
                                    selected = roomIsPublic,
                                    onClick = { roomIsPublic = !roomIsPublic },
                                    label = { Text(if (roomIsPublic) (if (isAr) "عامة" else "Public") else (if (isAr) "خاصة" else "Private")) },
                                    modifier = Modifier.testTag("create_room_visibility_chip")
                                )
                                FilterChip(
                                    selected = roomInviteOnly,
                                    onClick = { roomInviteOnly = !roomInviteOnly },
                                    label = { Text(if (roomInviteOnly) (if (isAr) "بدعوة فقط" else "Invite Only") else (if (isAr) "مفتوحة" else "Open")) },
                                    modifier = Modifier.testTag("create_room_policy_chip")
                                )
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        val cap = if (selectedMode == "PVP") {
                                            when (selectedPvpFormat) { "4V4" -> 8; "3V3" -> 6; "2V2" -> 4; else -> 2 }
                                        } else 4
                                        roomMinPlayers = if (roomMinPlayers >= cap) 1 else roomMinPlayers + 1
                                    },
                                    label = { Text(if (isAr) "الحد الأدنى: $roomMinPlayers" else "Min: $roomMinPlayers") },
                                    modifier = Modifier.testTag("create_room_min_players_chip")
                                )
                            }
                            if (!roomIsPublic) {
                                SafeOutlinedTextField(
                                    value = roomPinInput,
                                    onValueChange = { roomPinInput = it },
                                    maxLength = 8,
                                    transform = { s -> s.filter(Char::isDigit) },
                                    singleLine = true,
                                    label = { Text(if (isAr) "رمز PIN للغرفة الخاصة (اختياري)" else "Private PIN (optional)") },
                                    modifier = Modifier.fillMaxWidth().testTag("create_room_pin_input")
                                )
                            }
                            Button(
                                onClick = {
                                    onCreateAdvancedServerRoom(
                                        selectedMode,
                                        selectedPvpFormat,
                                        profile.highestStage.toInt(),
                                        roomNameInput.trim(),
                                        roomIsPublic,
                                        if (roomInviteOnly) "INVITE_ONLY" else "OPEN",
                                        roomPinInput.trim(),
                                        roomMinPlayers.coerceAtLeast(if (selectedMode == "PVP") 2 else 1)
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = SignalCyan, contentColor = ObsidianNight),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("create_squad_room_button")
                            ) {
                                Icon(Icons.Default.Groups, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (isAr) "إنشاء غرفة فريق" else "Create Squad Lobby")
                            }
                        } else {
                            Text(
                                when (connStatus) {
                                    ConnectionStatus.RECONNECTING -> if (isAr) "تتم إعادة الاتصال تلقائياً لتفعيل غرفة الفريق..." else "Reconnecting automatically to enable squad lobby..."
                                    ConnectionStatus.CONNECTING -> if (isAr) "جارٍ الاتصال لتفعيل غرفة الفريق ودعوة الأصدقاء..." else "Connecting automatically to enable squad lobby and invites..."
                                    else -> if (isAr) "يتطلب الاتصال بالإنترنت لإنشاء فريق حقيقي ودعوة الأصدقاء." else "Internet connection is required to form a real squad and invite friends."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (srv.connected) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("public_room_browser_card")
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    if (isAr) "متصفح الغرف العامة المباشر (${srv.publicRooms.size})" else "Live Public Room Browser (${srv.publicRooms.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = SignalCyan
                                )
                                TextButton(
                                    onClick = { onRefreshPublicRooms(browserMode, "ALL", browserSearch) },
                                    modifier = Modifier.height(48.dp).testTag("refresh_public_rooms_button")
                                ) {
                                    Text(if (isAr) "تحديث" else "Refresh")
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("ALL", "COOP", "PVP").forEach { m ->
                                    FilterChip(
                                        selected = browserMode == m,
                                        onClick = {
                                            browserMode = m
                                            onRefreshPublicRooms(m, "ALL", browserSearch)
                                        },
                                        label = { Text(m) },
                                        modifier = Modifier.testTag("browser_filter_${m.lowercase()}")
                                    )
                                }
                            }
                            SafeOutlinedTextField(
                                value = browserSearch,
                                onValueChange = { browserSearch = it },
                                maxLength = 28,
                                singleLine = true,
                                label = { Text(if (isAr) "بحث باسم الغرفة أو المضيف..." else "Search room or host...") },
                                modifier = Modifier.fillMaxWidth().testTag("browser_search_input")
                            )
                            if (srv.publicRooms.isEmpty()) {
                                Text(
                                    if (isAr) "لا توجد غرف عامة حالياً — أنشئ غرفة أو اضغط تحديث." else "No public rooms yet — create one or tap Refresh.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                srv.publicRooms.forEach { room ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            val lock = if (room.hasPassword) "🔒 " else ""
                                            val fmt = if (room.mode == "PVP") "PVP ${room.pvpFormat}" else "Co-op"
                                            Text("$lock${room.roomName} — $fmt", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                                            Text(
                                                "${room.hostName} • ${room.playerCount}/${room.maxPlayers} • ${room.status}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Button(
                                            onClick = {
                                                if (room.hasPassword) {
                                                    pinDialogRoomId = room.roomId
                                                    pinDialogValue = ""
                                                } else {
                                                    onJoinPublicRoom(room.roomId, "")
                                                }
                                            },
                                            enabled = room.availableSlots > 0,
                                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldBio, contentColor = ObsidianNight),
                                            modifier = Modifier.height(48.dp).testTag("join_public_room_${room.roomId}")
                                        ) {
                                            Text(if (isAr) "انضمام" else "Join", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (pinDialogRoomId != null) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = ObsidianNight),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().border(1.dp, HazardAmber, RoundedCornerShape(12.dp))
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(if (isAr) "أدخل رمز PIN للانضمام" else "Enter Room PIN to Join", color = HazardAmber, style = MaterialTheme.typography.labelLarge)
                            SafeOutlinedTextField(
                                value = pinDialogValue,
                                onValueChange = { pinDialogValue = it },
                                maxLength = 8,
                                transform = { s -> s.filter(Char::isDigit) },
                                singleLine = true,
                                label = { Text("PIN") },
                                modifier = Modifier.fillMaxWidth().testTag("join_pin_input")
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        val rid = pinDialogRoomId
                                        if (rid != null) onJoinPublicRoom(rid, pinDialogValue)
                                        pinDialogRoomId = null
                                    },
                                    modifier = Modifier.height(48.dp).testTag("join_pin_confirm_button")
                                ) { Text(if (isAr) "تأكيد" else "Confirm") }
                                OutlinedButton(
                                    onClick = { pinDialogRoomId = null },
                                    modifier = Modifier.height(48.dp)
                                ) { Text(if (isAr) "إلغاء" else "Cancel") }
                            }
                        }
                    }
                }
            }

            if (active != null) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.5.dp, SignalCyan, RoundedCornerShape(14.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "${active.mode} • ${active.pvpFormat} • ${if (isAr) "مرحلة" else "Stage"} ${active.stageNumber}",
                                style = MaterialTheme.typography.titleMedium,
                                color = SignalCyan,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                if (isAr) "اللاعبون (${active.memberUids.size}/${active.maxPlayers})" else "Players (${active.memberUids.size}/${active.maxPlayers})",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White
                            )
                            active.memberUids.forEach { uid ->
                                val name = active.memberNames[uid] ?: uid.take(8)
                                Text(
                                    "• $name ${if (uid == active.hostId) (if (isAr) "(المضيف)" else "(Host)") else ""}",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (active.hostId == currentUserId && active.status == "WAITING") {
                                    Button(
                                        onClick = onStartRoom,
                                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldBio, contentColor = ObsidianNight),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                        modifier = Modifier.weight(1f).height(48.dp).testTag("start_online_room_button")
                                    ) {
                                        Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(18.dp))
                                        Text(if (isAr) "ابدأ المباراة" else "Start Match")
                                    }
                                }
                                if (active.mode == "COOP") {
                                    OutlinedButton(
                                        onClick = onSendHealGift,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Icon(Icons.Default.Favorite, null, tint = AlertCrimson, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(3.dp))
                                        Text(if (isAr) "علاج" else "Heal")
                                    }
                                    OutlinedButton(
                                        onClick = onSendAmmoGift,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text(if (isAr) "ذخيرة" else "Ammo", color = SignalCyan)
                                    }
                                }
                                OutlinedButton(
                                    onClick = onLeaveRoom,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text(if (isAr) "مغادرة" else "Leave")
                                }
                            }
                        }
                    }
                }
            } else {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                if (isAr) "إنشاء غرفة جديدة" else "Create New Room",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = selectedMode == "COOP",
                                    onClick = { selectedMode = "COOP" },
                                    label = { Text(if (isAr) "تعاوني Co-op" else "Co-op") },
                                    leadingIcon = { Icon(Icons.Default.Groups, null, modifier = Modifier.size(18.dp)) }
                                )
                                FilterChip(
                                    selected = selectedMode == "PVP",
                                    onClick = { selectedMode = "PVP" },
                                    label = { Text(if (isAr) "مواجهة PvP" else "PvP") },
                                    leadingIcon = { Icon(Icons.Default.SportsEsports, null, modifier = Modifier.size(18.dp)) }
                                )
                            }
                            if (selectedMode == "PVP") {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(
                                        "1V1" to (if (isAr) "1v1" else "1v1"),
                                        "2V2" to (if (isAr) "2v2" else "2v2"),
                                        "3V3" to (if (isAr) "3v3*" else "3v3*"),
                                        "4V4" to (if (isAr) "4v4*" else "4v4*")
                                    ).forEach { (fmt, label) ->
                                        FilterChip(
                                            selected = selectedPvpFormat == fmt,
                                            onClick = { selectedPvpFormat = fmt },
                                            label = { Text(label) },
                                            modifier = Modifier.testTag("pvp_format_${fmt.lowercase()}")
                                        )
                                    }
                                }
                                Text(
                                    if (isAr) "مواجهات فرق حتى 8 لاعبين بدون زومبي."
                                    else "Team matches up to 8 players, zero zombies.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SignalCyan
                                )
                            }
                            Text(
                                if (isAr) "تجهيزك الحالي (خانتان كحد أقصى): ${profile.weaponEnum().nameAr}"
                                else "Active loadout (max 2 slots): ${profile.weaponEnum().nameEn}",
                                style = MaterialTheme.typography.bodySmall,
                                color = HazardAmber
                            )
                            Button(
                                onClick = {
                                    val needsDedicated = selectedMode == "PVP" && (selectedPvpFormat == "3V3" || selectedPvpFormat == "4V4")
                                    if (needsDedicated && srv.connected) {
                                        onCreateServerRoom(selectedMode, selectedPvpFormat, 1)
                                    } else {
                                        val cloudFmt = if (selectedPvpFormat == "1V1" || selectedPvpFormat == "SOLO") "SOLO" else "TEAM"
                                        onCreateRoom(selectedMode, cloudFmt, profile.highestStage.toInt())
                                    }
                                },
                                enabled = (onlineState.connected && !offlineMode) || (srv.connected && selectedMode == "PVP" && (selectedPvpFormat == "3V3" || selectedPvpFormat == "4V4")),
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldBio, contentColor = ObsidianNight),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("create_room_button")
                            ) {
                                Icon(Icons.Default.Add, null)
                                Spacer(Modifier.width(6.dp))
                                Text(if (isAr) "إنشاء الغرفة" else "Create Room")
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                val isQueuedCoop = srv.matchmakingStatus == "QUEUED" && srv.matchmakingMode == "COOP"
                                val isQueuedPvp = srv.matchmakingStatus == "QUEUED" && srv.matchmakingMode == "PVP"
                                OutlinedButton(
                                    onClick = { onMatchmake("COOP", isQueuedCoop) },
                                    enabled = srv.connected,
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("matchmake_coop_button")
                                ) {
                                    Text(
                                        if (isQueuedCoop) (if (isAr) "إلغاء البحث..." else "Cancel Co-op")
                                        else (if (isAr) "بحث Co-op" else "Find Co-op"),
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                }
                                OutlinedButton(
                                    onClick = { onMatchmake("PVP", isQueuedPvp) },
                                    enabled = srv.connected,
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("matchmake_pvp_button")
                                ) {
                                    Text(
                                        if (isQueuedPvp) (if (isAr) "إلغاء PvP..." else "Cancel PvP")
                                        else (if (isAr) "بحث PvP 1v1" else "Find PvP 1v1"),
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                if (srv.connected) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                if (isAr) "الانضمام عبر كود الغرفة" else "Join by Room Code",
                                style = MaterialTheme.typography.titleSmall,
                                color = SignalCyan,
                                fontWeight = FontWeight.Bold
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SafeOutlinedTextField(
                                    value = inviteCodeInput,
                                    onValueChange = { inviteCodeInput = it },
                                    maxLength = 8,
                                    transform = { s -> s.uppercase() },
                                    singleLine = true,
                                    label = { Text(if (isAr) "كود الغرفة" else "Room Code") },
                                    modifier = Modifier.weight(1f).testTag("invite_code_input")
                                )
                                Button(
                                    onClick = { onJoinInviteCode(inviteCodeInput); inviteCodeInput = "" },
                                    enabled = inviteCodeInput.length >= 4,
                                    modifier = Modifier.height(48.dp).testTag("join_invite_code_button")
                                ) {
                                    Text(if (isAr) "انضمام" else "Join")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Right column: Friends System (Real Presence + Requests + Invites) & Available Waiting Rooms
        LazyColumn(
            modifier = Modifier
                .weight(1.05f)
                .fillMaxHeight(),
            contentPadding = PaddingValues(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            if (isAr) "الأصدقاء والطلبات (Player ID)" else "Friends & Requests (Player ID)",
                            style = MaterialTheme.typography.titleMedium,
                            color = SignalCyan,
                            fontWeight = FontWeight.Bold
                        )
                        if (!srv.connected) {
                            Text(
                                when (connStatus) {
                                    ConnectionStatus.RECONNECTING -> if (isAr) "تتم إعادة الاتصال تلقائياً لتحميل قائمة الأصدقاء والطلبات..." else "Reconnecting automatically to load friends and requests..."
                                    ConnectionStatus.CONNECTING -> if (isAr) "جارٍ الاتصال لتحميل قائمة الأصدقاء والطلبات..." else "Connecting automatically to load friends and requests..."
                                    else -> if (isAr) "الأصدقاء والطلبات تتوفر فور الاتصال بالإنترنت." else "Friends and requests become available when online."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                SafeOutlinedTextField(
                                    value = friendCodeInput,
                                    onValueChange = { friendCodeInput = it },
                                    maxLength = 28,
                                    singleLine = true,
                                    label = { Text(if (isAr) "بحث بالاسم أو Player ID" else "Name or Player ID") },
                                    modifier = Modifier.weight(1f).testTag("friend_player_id_input")
                                )
                                IconButton(
                                    onClick = { onSearchPlayers(friendCodeInput.trim()) },
                                    enabled = friendCodeInput.trim().length >= 2,
                                    modifier = Modifier.size(48.dp).testTag("search_players_button")
                                ) {
                                    Icon(Icons.Default.Search, contentDescription = if (isAr) "بحث" else "Search", tint = SignalCyan)
                                }
                                Button(
                                    onClick = {
                                        onSendFriendRequest(friendCodeInput.trim())
                                        friendCodeInput = ""
                                        onClearPlayerSearch()
                                    },
                                    enabled = friendCodeInput.trim().length >= 2,
                                    modifier = Modifier.height(48.dp).testTag("send_friend_request_button")
                                ) {
                                    Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isAr) "طلب" else "Add")
                                }
                            }
                            if (srv.searchResults.isNotEmpty()) {
                                Surface(
                                    color = ObsidianNight.copy(alpha = 0.65f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, SignalCyan.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                        .testTag("player_search_results")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                if (isAr) "نتائج البحث (${srv.searchResults.size})" else "Search Results (${srv.searchResults.size})",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = SignalCyan
                                            )
                                            IconButton(onClick = onClearPlayerSearch, modifier = Modifier.size(48.dp)) {
                                                Icon(Icons.Default.Close, contentDescription = "Clear Search", tint = Color.Gray, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                        srv.searchResults.forEach { res ->
                                            val rColor = when (res.status) {
                                                "ONLINE" -> EmeraldBio
                                                "IN_ROOM", "IN_MATCH" -> HazardAmber
                                                else -> Color.Gray
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Row(
                                                    modifier = Modifier.weight(1f),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    val preset = CharacterPreset.fromName(res.selectedCharacter, SurvivorGender.BOY)
                                                    CharacterAvatarBadge(preset = preset, contentDesc = res.displayName, modifier = Modifier.size(30.dp), cornerRadius = 6.dp)
                                                    Column {
                                                        Text(
                                                            "${res.displayName} • Lv.${res.level}",
                                                            color = Color.White,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            maxLines = 1
                                                        )
                                                        Text(
                                                            "${res.playerId} • ${formatPresenceLabel(res.status, res.lastSeen, isAr)}",
                                                            color = rColor,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            maxLines = 1
                                                        )
                                                    }
                                                }
                                                when {
                                                    res.isFriend -> Text(if (isAr) "صديق" else "Friend", color = EmeraldBio, style = MaterialTheme.typography.labelSmall)
                                                    res.requestSent -> Text(if (isAr) "تم الإرسال" else "Pending", color = HazardAmber, style = MaterialTheme.typography.labelSmall)
                                                    res.requestReceived -> OutlinedButton(
                                                        onClick = { onAcceptFriendRequest(res.uid); onClearPlayerSearch() },
                                                        modifier = Modifier.height(48.dp)
                                                    ) { Text(if (isAr) "قبول" else "Accept", style = MaterialTheme.typography.labelSmall) }
                                                    else -> Button(
                                                        onClick = { onSendFriendRequest(res.playerId); onClearPlayerSearch() },
                                                        colors = ButtonDefaults.buttonColors(containerColor = SignalCyan, contentColor = ObsidianNight),
                                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                                        modifier = Modifier.height(48.dp)
                                                    ) { Text(if (isAr) "إضافة" else "Add", style = MaterialTheme.typography.labelSmall) }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            if (srv.incomingRequests.isNotEmpty()) {
                                Text(
                                    if (isAr) "طلبات واردة (${srv.incomingRequests.size})" else "Incoming (${srv.incomingRequests.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = HazardAmber
                                )
                                srv.incomingRequests.forEach { req ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("${req.displayName} (${req.playerId})", color = Color.White, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                        Row {
                                            IconButton(onClick = { onAcceptFriendRequest(req.uid) }) {
                                                Icon(Icons.Default.Check, contentDescription = "Accept", tint = EmeraldBio)
                                            }
                                            IconButton(onClick = { onRejectFriendRequest(req.uid) }) {
                                                Icon(Icons.Default.Close, contentDescription = "Reject", tint = AlertCrimson)
                                            }
                                        }
                                    }
                                }
                            }
                            if (srv.pendingInvites.isNotEmpty()) {
                                Text(
                                    if (isAr) "دعوات الغرف (${srv.pendingInvites.size})" else "Room Invites (${srv.pendingInvites.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = EmeraldBio
                                )
                                srv.pendingInvites.forEach { inv ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("${inv.fromName} • ${inv.mode} S${inv.stage}", color = Color.White, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                        Row {
                                            IconButton(onClick = { onRespondInvite(inv.inviteId, true) }) {
                                                Icon(Icons.Default.Check, contentDescription = "Accept Invite", tint = EmeraldBio)
                                            }
                                            IconButton(onClick = { onRespondInvite(inv.inviteId, false) }) {
                                                Icon(Icons.Default.Close, contentDescription = "Decline Invite", tint = AlertCrimson)
                                            }
                                        }
                                    }
                                }
                            }
                            if (srv.friendsList.isEmpty()) {
                                Text(
                                    if (isAr) "لا يوجد أصدقاء بعد." else "No friends yet.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                srv.friendsList.forEach { fr ->
                                    val statusColor = when (fr.status) {
                                        "ONLINE" -> EmeraldBio
                                        "IN_ROOM", "IN_MATCH" -> HazardAmber
                                        else -> Color.Gray
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${fr.displayName} (${fr.playerId})", color = Color.White, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                                            Text(formatPresenceLabel(fr.status, fr.lastSeen, isAr), color = statusColor, style = MaterialTheme.typography.labelSmall)
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                            OutlinedButton(
                                                onClick = { onInviteFriend(fr.uid) },
                                                enabled = fr.status == "ONLINE" && srv.activeInviteCode.isNotBlank(),
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                                modifier = Modifier.height(48.dp)
                                            ) {
                                                Text(if (isAr) "دعوة" else "Invite", style = MaterialTheme.typography.labelSmall)
                                            }
                                            IconButton(onClick = { onRemoveFriend(fr.uid) }) {
                                                Icon(Icons.Default.DeleteOutline, contentDescription = "Remove Friend", tint = AlertCrimson, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    if (isAr) "الغرف المتاحة الآن (${onlineState.waitingRooms.size})" else "Available Rooms (${onlineState.waitingRooms.size})",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }

            if (onlineState.waitingRooms.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            if (isAr) "لا توجد غرف مفتوحة حالياً. أنشئ غرفة لبدء اللعب مع أصدقائك!"
                            else "No waiting rooms right now. Create one to play with friends!",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(18.dp)
                        )
                    }
                }
            } else {
                items(onlineState.waitingRooms, key = { it.id }) { room ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "${room.mode} • ${room.hostName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "${if (isAr) "المرحلة" else "Stage"} ${room.stageNumber} • ${room.memberUids.size}/${room.maxPlayers}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Button(
                                onClick = { onJoinRoom(room) },
                                enabled = onlineState.connected && active == null,
                                colors = ButtonDefaults.buttonColors(containerColor = SignalCyan, contentColor = ObsidianNight),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text(if (isAr) "انضمام" else "Join")
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatPresenceLabel(status: String, lastSeenMs: Long, isAr: Boolean): String {
    return when (status) {
        "ONLINE" -> if (isAr) "متصل الآن" else "Online"
        "IN_ROOM" -> if (isAr) "في الغرفة" else "In Lobby"
        "IN_MATCH" -> if (isAr) "داخل مباراة" else "In Match"
        else -> {
            if (lastSeenMs <= 0L) return if (isAr) "غير متصل" else "Offline"
            val diffSec = ((System.currentTimeMillis() - lastSeenMs) / 1000L).coerceAtLeast(0L)
            val ago = when {
                diffSec < 60L -> if (isAr) "منذ لحظات" else "just now"
                diffSec < 3600L -> {
                    val m = diffSec / 60L
                    if (isAr) "منذ $m د" else "${m}m ago"
                }
                diffSec < 86400L -> {
                    val h = diffSec / 3600L
                    if (isAr) "منذ $h س" else "${h}h ago"
                }
                else -> {
                    val d = diffSec / 86400L
                    if (isAr) "منذ $d ي" else "${d}d ago"
                }
            }
            if (isAr) "غير متصل • آخر ظهور $ago" else "Offline • Seen $ago"
        }
    }
}

