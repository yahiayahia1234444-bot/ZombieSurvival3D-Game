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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.GameServerClient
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
    onCreateServerRoom: (mode: String, pvpFormat: String, stage: Int) -> Unit = { _, _, _ -> }
) {
    val lang = profile.languageEnum()
    val isAr = lang == AppLanguage.AR
    val clipboard = LocalClipboardManager.current
    var selectedMode by remember { mutableStateOf("COOP") }
    var selectedPvpFormat by remember { mutableStateOf("1V1") }
    var serverUrlInput by remember {
        mutableStateOf(onlineState.serverState.serverUrl.ifBlank { GameServerClient.DEFAULT_PUBLIC_SERVER_URL })
    }
    var friendCodeInput by remember { mutableStateOf("") }
    var inviteCodeInput by remember { mutableStateOf("") }
    var copiedId by remember { mutableStateOf(false) }
    val active = onlineState.activeRoom
    val srv = onlineState.serverState

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianNight)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Left column: Connection Banner + Active Lobby or Create Room
        LazyColumn(
            modifier = Modifier
                .weight(0.95f)
                .fillMaxHeight(),
            contentPadding = PaddingValues(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Surface(
                    color = if (onlineState.connected) EmeraldBio.copy(alpha = 0.16f) else AlertCrimson.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            if (onlineState.connected) EmeraldBio else AlertCrimson,
                            RoundedCornerShape(12.dp)
                        )
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            if (onlineState.connected) Icons.Default.CloudDone else Icons.Default.CloudOff,
                            contentDescription = null,
                            tint = if (onlineState.connected) EmeraldBio else AlertCrimson
                        )
                        Column {
                            Text(
                                when {
                                    offlineMode -> if (isAr) "وضع اللعب الفردي بدون إنترنت — الأونلاين متوقف" else "Solo Offline Mode — Online Disabled"
                                    onlineState.connected -> if (isAr) "متصل بالخادم السحابي (Firestore Live)" else "Connected to Cloud Server (Live)"
                                    else -> if (isAr) "غير متصل بالخادم — الأونلاين متوقف مؤقتاً" else "Disconnected — Online Unavailable"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = if (onlineState.connected && !offlineMode) EmeraldBio else AlertCrimson
                            )
                            Text(
                                onlineState.error ?: if (isAr) {
                                    "الغرف المباشرة تعمل عبر Firestore Real-Time. خادم WebSocket المستقل (server/index.js) يوفر الأصدقاء والبحث العشوائي."
                                } else {
                                    "Live rooms sync via Firestore Real-Time. Dedicated WebSocket server (server/index.js) provides Friends & Matchmaking."
                                },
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
                            Button(
                                onClick = { onCreateServerRoom(selectedMode, selectedPvpFormat, profile.highestStage.toInt()) },
                                colors = ButtonDefaults.buttonColors(containerColor = SignalCyan, contentColor = ObsidianNight),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("create_squad_room_button")
                            ) {
                                Icon(Icons.Default.Groups, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (isAr) "إنشاء غرفة فريق على الخادم" else "Create Squad Lobby on Server")
                            }
                        } else {
                            Text(
                                if (isAr) "اتصل بخادم اللعب الجماعي (wss://) لإنشاء فريق حقيقي ودعوة الأصدقاء (لا يوجد أعضاء وهميون أو بوتات)."
                                else "Connect to the dedicated WebSocket server (wss://) to form a real squad and invite friends (zero fake teammates or bots).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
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
                                    if (isAr) "* صيغ 3v3 و4v4 تعمل على خادم WebSocket المخصص (wss://) حتى 8 لاعبين بدون زومبي."
                                    else "* 3v3 & 4v4 run on the dedicated wss:// server (up to 8 players, zero zombies).",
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
                            if (isAr) "خادم اللعب الجماعي المخصص (اختياري)" else "Dedicated Server (Optional)",
                            style = MaterialTheme.typography.titleSmall,
                            color = SignalCyan,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            when {
                                srv.connected -> {
                                    if (isAr) "متصل بالخادم المنشور • بنغ: ${srv.pingMs}ms • كود الصديق: ${srv.friendCode}"
                                    else "Connected to live server • Ping: ${srv.pingMs}ms • Friend Code: ${srv.friendCode}"
                                }
                                srv.reconnectAttempt > 0 -> {
                                    if (isAr) "جاري إعادة الاتصال تلقائياً (محاولة ${srv.reconnectAttempt}/5)..."
                                    else "Auto-reconnecting (attempt ${srv.reconnectAttempt}/5)..."
                                }
                                else -> {
                                    srv.lastError ?: if (isAr) "متجهز للاتصال بخادم Render المنشور (wss://)"
                                    else "Ready to connect to live Render server (wss://)"
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = when {
                                srv.connected -> EmeraldBio
                                srv.reconnectAttempt > 0 -> HazardAmber
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        OutlinedTextField(
                            value = serverUrlInput,
                            onValueChange = { serverUrlInput = it },
                            singleLine = true,
                            label = { Text("wss://zombie-survival-3d-server.onrender.com") },
                            modifier = Modifier.fillMaxWidth().testTag("server_url_input")
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            srv.regions.forEach { reg ->
                                FilterChip(
                                    selected = srv.selectedRegion == reg,
                                    onClick = { onSelectRegion(reg) },
                                    label = { Text(reg, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { if (srv.connected) onDisconnectServer() else onConnectServer(serverUrlInput) },
                                enabled = srv.connected || serverUrlInput.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (srv.connected) AlertCrimson else SignalCyan,
                                    contentColor = ObsidianNight
                                ),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("connect_server_button")
                            ) {
                                Text(
                                    when {
                                        srv.connected -> if (isAr) "قطع الاتصال" else "Disconnect"
                                        srv.connecting -> if (isAr) "جاري الاتصال..." else "Connecting..."
                                        else -> if (isAr) "اتصال بالخادم" else "Connect"
                                    }
                                )
                            }
                        }
                        if (srv.connected) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = friendCodeInput,
                                    onValueChange = { friendCodeInput = it.uppercase().take(8) },
                                    singleLine = true,
                                    label = { Text(if (isAr) "كود صديق" else "Friend Code") },
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = { onAddFriendCode(friendCodeInput); friendCodeInput = "" },
                                    modifier = Modifier.height(48.dp)
                                ) { Text(if (isAr) "إضافة" else "Add") }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = inviteCodeInput,
                                    onValueChange = { inviteCodeInput = it.uppercase().take(8) },
                                    singleLine = true,
                                    label = { Text(if (isAr) "كود دعوة الغرفة" else "Invite Code") },
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = { onJoinInviteCode(inviteCodeInput); inviteCodeInput = "" },
                                    modifier = Modifier.height(48.dp)
                                ) { Text(if (isAr) "انضمام" else "Join") }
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
                                if (isAr) "اتصل بخادم اللعب الجماعي (wss://) لإرسال طلبات الصداقة الحقيقية ومعرفة حالة الاتصال. لا يتم عرض أي أصدقاء وهميين."
                                else "Connect to the dedicated WebSocket server (wss://) for real friend requests and live presence. No fake friends are shown.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = friendCodeInput,
                                    onValueChange = { friendCodeInput = it.uppercase().take(16) },
                                    singleLine = true,
                                    label = { Text(if (isAr) "Player ID (مثل ZS-XXXX)" else "Player ID (ZS-XXXX)") },
                                    modifier = Modifier.weight(1f).testTag("friend_player_id_input")
                                )
                                Button(
                                    onClick = { onSendFriendRequest(friendCodeInput); friendCodeInput = "" },
                                    enabled = friendCodeInput.length >= 4,
                                    modifier = Modifier.height(48.dp).testTag("send_friend_request_button")
                                ) {
                                    Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isAr) "طلب" else "Add")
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
                                            Text(fr.status, color = statusColor, style = MaterialTheme.typography.labelSmall)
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
