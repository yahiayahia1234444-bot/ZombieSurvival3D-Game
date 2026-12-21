package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.game.model.AppLanguage
import com.example.game.model.OnlineRoom
import com.example.game.model.PlayerProfile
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
    onJoinInviteCode: (String) -> Unit = {}
) {
    val lang = profile.languageEnum()
    val isAr = lang == AppLanguage.AR
    var selectedMode by remember { mutableStateOf("COOP") }
    var selectedPvpFormat by remember { mutableStateOf("SOLO") }
    var serverUrlInput by remember { mutableStateOf(onlineState.serverState.serverUrl) }
    var friendCodeInput by remember { mutableStateOf("") }
    var inviteCodeInput by remember { mutableStateOf("") }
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
                                if (onlineState.connected) {
                                    if (isAr) "متصل بالخادم السحابي (Firestore Live)" else "Connected to Cloud Server (Live)"
                                } else {
                                    if (isAr) "غير متصل بالخادم — الأونلاين متوقف مؤقتاً" else "Disconnected — Online Unavailable"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = if (onlineState.connected) EmeraldBio else AlertCrimson
                            )
                            Text(
                                onlineState.error ?: if (isAr) {
                                    "الغرف المباشرة تعمل عبر Firestore Real-Time. خادم WebSocket المستقل (server/index.js) مرفق للتشغيل الذاتي."
                                } else {
                                    "Live rooms sync via Firestore Real-Time. Optional WebSocket server (server/index.js) included."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2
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
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = selectedPvpFormat == "SOLO",
                                        onClick = { selectedPvpFormat = "SOLO" },
                                        label = { Text(if (isAr) "فردي" else "Solo") }
                                    )
                                    FilterChip(
                                        selected = selectedPvpFormat == "TEAM",
                                        onClick = { selectedPvpFormat = "TEAM" },
                                        label = { Text(if (isAr) "جماعي" else "Team") }
                                    )
                                }
                            }
                            Text(
                                if (isAr) "ستدخل بسلاحك المملوك وتطويراتك الحالية فقط: ${profile.weaponEnum().nameAr}"
                                else "You enter with owned weapon & upgrades only: ${profile.weaponEnum().nameEn}",
                                style = MaterialTheme.typography.bodySmall,
                                color = HazardAmber
                            )
                            Button(
                                onClick = { onCreateRoom(selectedMode, selectedPvpFormat, profile.highestStage.toInt()) },
                                enabled = onlineState.connected,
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
                            if (srv.connected) {
                                if (isAr) "متصل • بنغ: ${srv.pingMs}ms • كود الصديق: ${srv.friendCode}"
                                else "Connected • Ping: ${srv.pingMs}ms • Friend Code: ${srv.friendCode}"
                            } else {
                                srv.lastError ?: if (isAr) "أدخل رابط خادم wss:// من Render/Fly.io أو استمر على Firestore Live"
                                else "Enter a deployed wss:// URL (Render/Fly.io) or use Firestore Live"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (srv.connected) EmeraldBio else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = serverUrlInput,
                            onValueChange = { serverUrlInput = it },
                            singleLine = true,
                            label = { Text("wss://your-server.example") },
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

        // Right column: Available Waiting Rooms
        LazyColumn(
            modifier = Modifier
                .weight(1.05f)
                .fillMaxHeight(),
            contentPadding = PaddingValues(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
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
