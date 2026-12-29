package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.automirrored.filled.MergeType
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.checkPendingOAuthResult
import com.example.data.onAppleSignInClicked
import com.example.data.onFacebookSignInClicked
import com.example.game.model.PlayerProfile
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.BunkerCardHigh
import com.example.ui.theme.BunkerOutline
import com.example.ui.theme.EmeraldBio
import com.example.ui.theme.HazardAmber
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun AccountLinkingCard(
    profile: PlayerProfile,
    isAr: Boolean,
    offlineMode: Boolean,
    serverConnected: Boolean,
    activeLinkCode: String,
    linkCodeError: String?,
    onFacebookLinked: (String) -> Unit,
    onAppleLinked: () -> Unit,
    onCreateLinkCode: () -> Unit,
    onRedeemLinkCode: (String) -> Unit,
    onMigrateGuest: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var linkingFb by remember { mutableStateOf(false) }
    var linkingApple by remember { mutableStateOf(false) }
    var linkError by remember { mutableStateOf<String?>(null) }
    var linkSuccess by remember { mutableStateOf<String?>(null) }
    var codeInput by remember { mutableStateOf("") }

    val fbLinked = profile.authProviders.contains("facebook.com") || profile.facebookId.isNotBlank()
    val googleLinked = profile.authProviders.contains("google.com")
    val appleLinked = profile.authProviders.contains("apple.com")
    val emailLinked = profile.authProviders.contains("password")

    LaunchedEffect(offlineMode) {
        if (!offlineMode) {
            checkPendingOAuthResult(
                scope = scope,
                onAuthSuccess = { pid ->
                    if (pid.contains("apple")) {
                        linkSuccess = if (isAr) "تم ربط Apple بنفس المعرّف." else "Apple linked."
                        onAppleLinked()
                    }
                },
                onAuthError = { msg -> linkError = msg }
            )
        }
    }

    val providersSummary = listOfNotNull(
        if (googleLinked) "Google" else null,
        if (fbLinked) "Facebook" else null,
        if (appleLinked) "Apple" else null,
        if (emailLinked) (if (isAr) "البريد" else "Email") else null,
        if (offlineMode) (if (isAr) "ضيف محلي" else "Guest") else null
    ).ifEmpty { listOf("Firebase") }.joinToString(" • ")

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, SignalCyan.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.Badge, null, tint = SignalCyan, modifier = Modifier.size(18.dp))
                Text(
                    if (isAr) "هوية اللاعب وربط الأجهزة" else "Player ID & Cross-Device Link",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                "Player ID: ${profile.playerId.ifBlank { "—" }}",
                color = EmeraldBio,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.testTag("settings_player_id")
            )
            Text(
                if (isAr) "الحسابات المرتبطة: $providersSummary" else "Linked: $providersSummary",
                color = TextSecondary,
                style = MaterialTheme.typography.bodySmall
            )

            if (linkError != null) {
                Text(
                    text = linkError ?: "",
                    color = AlertCrimson,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.testTag("settings_link_error")
                )
            }
            if (linkSuccess != null) {
                Text(
                    text = linkSuccess ?: "",
                    color = EmeraldBio,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            if (!offlineMode) {
                if (!fbLinked) {
                    Button(
                        onClick = {
                            linkError = null
                            linkSuccess = null
                            linkingFb = true
                            onFacebookSignInClicked(
                                context = context,
                                scope = scope,
                                linkToCurrentUser = true,
                                onAuthSuccess = { fbToken ->
                                    linkingFb = false
                                    linkSuccess = if (isAr) "تم ربط Facebook بنفس المعرّف." else "Facebook linked."
                                    onFacebookLinked(fbToken)
                                },
                                onAuthError = { msg ->
                                    linkingFb = false
                                    linkError = msg
                                },
                                onAuthCancelled = { linkingFb = false }
                            )
                        },
                        enabled = !linkingFb && !linkingApple,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF1877F2),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("link_facebook_button")
                    ) {
                        Icon(Icons.Default.Link, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            when {
                                linkingFb -> if (isAr) "جاري الربط..." else "Linking..."
                                isAr -> "ربط حساب Facebook"
                                else -> "Link Facebook"
                            }
                        )
                    }
                }

                if (!appleLinked) {
                    OutlinedButton(
                        onClick = {
                            linkError = null
                            linkSuccess = null
                            linkingApple = true
                            onAppleSignInClicked(
                                context = context,
                                scope = scope,
                                linkToCurrentUser = true,
                                onAuthSuccess = {
                                    linkingApple = false
                                    linkSuccess = if (isAr) "تم ربط Apple بنفس المعرّف." else "Apple linked."
                                    onAppleLinked()
                                },
                                onAuthError = { msg ->
                                    linkingApple = false
                                    linkError = msg
                                },
                                onAuthCancelled = { linkingApple = false }
                            )
                        },
                        enabled = !linkingApple && !linkingFb,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("link_apple_button")
                    ) {
                        Icon(Icons.Default.AccountCircle, null, tint = TextPrimary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (linkingApple) {
                                if (isAr) "جاري ربط Apple..." else "Linking Apple..."
                            } else {
                                if (isAr) "ربط حساب Apple (iOS/Android)" else "Link Apple Account"
                            },
                            color = TextPrimary
                        )
                    }
                }

                OutlinedButton(
                    onClick = onMigrateGuest,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("migrate_guest_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.MergeType, null, tint = HazardAmber, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (isAr) "دمج حفظ الضيف المحلي (إن وُجد)" else "Merge Local Guest Save",
                        color = HazardAmber,
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                // Cross-device Link Code section (e.g. Android Google <-> iPhone Apple)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(BunkerCardHigh, RoundedCornerShape(12.dp))
                        .border(1.dp, EmeraldBio.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Devices, null, tint = EmeraldBio, modifier = Modifier.size(16.dp))
                        Text(
                            if (isAr) "رمز ربط جهاز آخر (Link Code)" else "Cross-Device Link Code",
                            style = MaterialTheme.typography.labelLarge,
                            color = EmeraldBio,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        if (isAr) {
                            "أنشئ رمزاً صالحاً لمرة واحدة (10 دقائق) وأدخله على الجهاز الآخر لدمج الحسابين تحت نفس Player ID."
                        } else {
                            "Generate a one-time 10-min code and enter it on another device to keep the same Player ID."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    if (activeLinkCode.isNotBlank()) {
                        Text(
                            text = activeLinkCode,
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            color = HazardAmber,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(ObsidianNight, RoundedCornerShape(8.dp))
                                .padding(vertical = 8.dp, horizontal = 12.dp)
                                .testTag("active_link_code_text")
                        )
                    }
                    Button(
                        onClick = onCreateLinkCode,
                        enabled = serverConnected,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldBio, contentColor = ObsidianNight),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("create_link_code_button")
                    ) {
                        Icon(Icons.Default.QrCode2, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (serverConnected) {
                                if (isAr) "إنشاء رمز ربط (8 خانات)" else "Generate Link Code"
                            } else {
                                if (isAr) "اتصل بالخادم لإنشاء رمز" else "Connect Server First"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                    SafeOutlinedTextField(
                        value = codeInput,
                        onValueChange = { codeInput = it },
                        maxLength = 8,
                        transform = { s -> s.uppercase() },
                        label = { Text(if (isAr) "أدخل رمز الربط من جهاز آخر" else "Enter 8-char Link Code") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = SignalCyan,
                            unfocusedBorderColor = BunkerOutline,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().testTag("redeem_link_code_input")
                    )
                    OutlinedButton(
                        onClick = {
                            onRedeemLinkCode(codeInput)
                            codeInput = ""
                        },
                        enabled = serverConnected && codeInput.length == 8,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("redeem_link_code_button")
                    ) {
                        Text(
                            if (isAr) "ربط ودمج الحساب الآن" else "Redeem & Merge Account",
                            color = if (serverConnected && codeInput.length == 8) SignalCyan else TextSecondary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (!linkCodeError.isNullOrBlank()) {
                        Text(
                            text = linkCodeError,
                            color = AlertCrimson,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            } else {
                Text(
                    if (isAr) {
                        "أنت تلعب حالياً في وضع الضيف المحلي. سجّل خروجك ثم ادخل بـ Google أو البريد لربط حسابك سحابياً."
                    } else {
                        "You are in local Guest mode. Sign out and choose Google/Email to cloud-sync & link devices."
                    },
                    color = HazardAmber,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}
