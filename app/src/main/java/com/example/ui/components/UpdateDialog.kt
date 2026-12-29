package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoubleArrow
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.OtaUpdateManager
import com.example.data.UpdateCheckResult
import com.example.data.UpdateDialogPhase
import com.example.data.UpdateProgress
import com.example.data.UpdateType

private val NeonUpdateGreen = Color(0xFF2BF05C)
private val NeonUpdateGreenDark = Color(0xFF0E8F2E)
private val FrameSteelBlue = Color(0xFF2B6F99)
private val PanelDeepBg = Color(0xFF0B1218)
private val CardDarkBg = Color(0xFF101C26)
private val CrimsonHeaderStart = Color(0xFFCC1E2C)
private val CrimsonHeaderEnd = Color(0xFF470B12)
private val InfoCyan = Color(0xFF38BDF8)
private val GoldStar = Color(0xFFFFC107)

@Composable
fun UpdateModalDialog(
    result: UpdateCheckResult.Available,
    currentVersionName: String,
    isAr: Boolean,
    phase: UpdateDialogPhase = UpdateDialogPhase.IDLE,
    progress: UpdateProgress = UpdateProgress(),
    errorMessage: String? = null,
    onStartUpdate: () -> Unit,
    onCancelDownload: () -> Unit,
    onInstallReadyApk: () -> Unit,
    onOpenInstallPermission: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val m = result.manifest
    val isMandatory = result.isMandatoryEffective
    val busy = phase == UpdateDialogPhase.DOWNLOADING || phase == UpdateDialogPhase.VERIFYING
    val canDismiss = !isMandatory && !busy

    val displayTotalBytes = when {
        progress.totalBytes > 0L && (busy || phase == UpdateDialogPhase.READY_TO_INSTALL ||
            phase == UpdateDialogPhase.NEEDS_INSTALL_PERMISSION || phase == UpdateDialogPhase.INSTALLING ||
            phase == UpdateDialogPhase.APPLIED) ->
            progress.totalBytes
        result.pendingBytes > 0L -> result.pendingBytes
        else -> m.totalSizeBytes
    }
    val displayPercent = when (phase) {
        UpdateDialogPhase.IDLE -> 0
        UpdateDialogPhase.READY_TO_INSTALL,
        UpdateDialogPhase.NEEDS_INSTALL_PERMISSION,
        UpdateDialogPhase.INSTALLING,
        UpdateDialogPhase.APPLIED -> 100
        UpdateDialogPhase.VERIFYING -> 100
        UpdateDialogPhase.DOWNLOADING -> progress.percent
        UpdateDialogPhase.ERROR -> progress.percent
    }
    val etaLabel = if (phase == UpdateDialogPhase.DOWNLOADING) {
        OtaUpdateManager.formatEta(progress.etaSeconds, isAr)
    } else ""
    val speedLabel = when (phase) {
        UpdateDialogPhase.DOWNLOADING -> if (progress.speedBytesPerSec > 0L) {
            "${OtaUpdateManager.formatBytes(progress.speedBytesPerSec)}/s"
        } else {
            if (isAr) "جارٍ القياس..." else "Measuring..."
        }
        UpdateDialogPhase.VERIFYING -> if (isAr) "فحص SHA-256" else "SHA-256 Check"
        UpdateDialogPhase.READY_TO_INSTALL, UpdateDialogPhase.INSTALLING -> if (isAr) "مكتمل" else "Complete"
        UpdateDialogPhase.NEEDS_INSTALL_PERMISSION -> if (isAr) "بانتظار الإذن" else "Permission"
        UpdateDialogPhase.APPLIED -> if (isAr) "مُطبّق" else "Applied"
        else -> "—"
    }

    val statusText = when (phase) {
        UpdateDialogPhase.IDLE -> if (m.updateType == UpdateType.APK) {
            if (isAr) "يتوفر تحديث رسمي جديد عبر GitHub Releases" else "Official update available via GitHub Releases"
        } else {
            if (isAr) "تحديث موارد داخل اللعبة (${result.pendingFiles.size} ملفات متغيرة)" else "In-game resource patch (${result.pendingFiles.size} changed files)"
        }
        UpdateDialogPhase.DOWNLOADING -> {
            val base = if (isAr) progress.phaseAr.ifBlank { "جارٍ تنزيل التحديث..." } else progress.phaseEn.ifBlank { "Downloading update..." }
            if (etaLabel.isNotBlank()) "$base • $etaLabel" else base
        }
        UpdateDialogPhase.VERIFYING -> if (isAr) "جارٍ التحقق من SHA-256 والحزمة والتوقيع..." else "Verifying SHA-256, package ID & signature..."
        UpdateDialogPhase.READY_TO_INSTALL -> if (isAr) "التحديث جاهز للتثبيت — جميع بياناتك محفوظة بالكامل!" else "Update ready to install — all your data is preserved!"
        UpdateDialogPhase.NEEDS_INSTALL_PERMISSION -> if (isAr) "يلزم السماح بتثبيت التطبيقات من هذا المصدر لإكمال التحديث." else "Allow installing apps from this source to complete the update."
        UpdateDialogPhase.INSTALLING -> if (isAr) "تم فتح مثبت Android الرسمي — وافق على التثبيت فوق النسخة الحالية." else "Android installer opened — approve to update in place."
        UpdateDialogPhase.APPLIED -> if (isAr) "تم تطبيق موارد التحديث بنجاح وأمان!" else "OTA resources verified and applied!"
        UpdateDialogPhase.ERROR -> errorMessage?.takeIf { it.isNotBlank() }
            ?: if (isAr) "تعذر إكمال التحديث — يمكنك إعادة المحاولة." else "Update failed — tap Retry to try again."
    }

    Dialog(
        onDismissRequest = { if (canDismiss) onDismiss() },
        properties = DialogProperties(
            dismissOnBackPress = canDismiss,
            dismissOnClickOutside = canDismiss,
            usePlatformDefaultWidth = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 820.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF13202B), PanelDeepBg, Color(0xFF070C10))
                        )
                    )
                    .border(
                        width = 2.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                if (isMandatory) CrimsonHeaderStart else InfoCyan,
                                FrameSteelBlue,
                                Color(0xFF1E3A52),
                                if (phase == UpdateDialogPhase.READY_TO_INSTALL) NeonUpdateGreen else CrimsonHeaderStart
                            )
                        ),
                        shape = RoundedCornerShape(18.dp)
                    )
                    .testTag("update_modal_dialog")
            ) {
                // Top metallic crimson banner header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(CrimsonHeaderStart, CrimsonHeaderEnd, Color(0xFF0F1B24))
                            )
                        )
                        .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.Black.copy(alpha = 0.35f))
                            .border(1.dp, Color.White.copy(alpha = 0.45f), RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = when (phase) {
                                UpdateDialogPhase.READY_TO_INSTALL, UpdateDialogPhase.APPLIED -> Icons.Default.CheckCircle
                                UpdateDialogPhase.VERIFYING, UpdateDialogPhase.NEEDS_INSTALL_PERMISSION -> Icons.Default.VerifiedUser
                                UpdateDialogPhase.INSTALLING -> Icons.Default.SystemUpdate
                                else -> Icons.Default.Download
                            },
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when (phase) {
                                UpdateDialogPhase.READY_TO_INSTALL -> if (isAr) "التحديث جاهز للتثبيت!" else "Update Ready to Install!"
                                UpdateDialogPhase.NEEDS_INSTALL_PERMISSION -> if (isAr) "مطلوب إذن التثبيت" else "Install Permission Required"
                                UpdateDialogPhase.INSTALLING -> if (isAr) "جارٍ التثبيت عبر Android" else "Installing via Android"
                                UpdateDialogPhase.APPLIED -> if (isAr) "تم التحديث بنجاح!" else "Update Complete!"
                                else -> if (isAr) "تحديث جديد متوفر!" else "New Update Available!"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val subtitle = buildString {
                            if (m.description.isNotBlank()) append(m.description)
                            if (m.releaseDate.isNotBlank()) {
                                if (isNotEmpty()) append(" • ")
                                append(if (isAr) "الإصدار: ${m.releaseDate}" else "Released: ${m.releaseDate}")
                            }
                        }
                        if (subtitle.isNotBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFFFE4E6),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("update_release_date")
                            )
                        }
                    }
                    if (isMandatory) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.4f),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.border(1.dp, Color(0xFFFF8A80), RoundedCornerShape(6.dp))
                        ) {
                            Text(
                                text = if (isAr) "إلزامي" else "Required",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFFFCDD2),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    if (canDismiss) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("update_close_button")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(CrimsonHeaderStart.copy(alpha = 0.85f))
                                    .border(1.dp, Color.White.copy(alpha = 0.55f), RoundedCornerShape(8.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = if (isAr) "إغلاق" else "Close",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                // Main content: Artwork & Logo + Update Info Cards
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Artwork Side
                    Box(
                        modifier = Modifier
                            .weight(0.45f)
                            .height(212.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, FrameSteelBlue.copy(alpha = 0.85f), RoundedCornerShape(12.dp))
                    ) {
                        Image(
                            painter = painterResource(R.drawable.img_hero_survival_1797803489731),
                            contentDescription = "Zombie Survival 3D",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Black.copy(alpha = 0.55f),
                                            Color.Transparent,
                                            Color.Black.copy(alpha = 0.8f)
                                        )
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 10.dp, start = 10.dp, end = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.app_icon_zombie_1797803489297),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(7.dp))
                                        .border(1.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(7.dp))
                                )
                                Text(
                                    text = "ZOMBIE",
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White,
                                    letterSpacing = 1.5.sp
                                )
                            }
                            Text(
                                text = "SURVIVAL 3D",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Black,
                                color = Color(0xFFFF3B47),
                                letterSpacing = 1.2.sp
                            )
                        }
                        if (m.apkSha256.length == 64 && m.updateType == UpdateType.APK) {
                            Surface(
                                color = Color.Black.copy(alpha = 0.72f),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(8.dp)
                                    .border(1.dp, NeonUpdateGreen.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Default.VerifiedUser,
                                        contentDescription = null,
                                        tint = NeonUpdateGreen,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "SHA-256 ${m.apkSha256.take(10)}…",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NeonUpdateGreen,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    // Info & Changelog Side
                    Column(
                        modifier = Modifier
                            .weight(0.55f)
                            .height(212.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        // Version Diff Card
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(CardDarkBg)
                                .border(1.2.dp, FrameSteelBlue, RoundedCornerShape(10.dp))
                                .padding(horizontal = 14.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceAround
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = if (isAr) "الإصدار الحالي" else "Current",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFB0BEC5)
                                )
                                Text(
                                    text = currentVersionName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White,
                                    modifier = Modifier.testTag("update_current_version")
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.DoubleArrow,
                                contentDescription = null,
                                tint = NeonUpdateGreen,
                                modifier = Modifier.size(26.dp)
                            )
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = if (isAr) "الإصدار الجديد" else "New Version",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NeonUpdateGreen.copy(alpha = 0.85f)
                                )
                                Text(
                                    text = m.versionName,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Black,
                                    color = NeonUpdateGreen,
                                    modifier = Modifier.testTag("update_new_version")
                                )
                            }
                        }

                        // Changelog Card ("مميزات التحديث")
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(CardDarkBg)
                                .border(1.2.dp, FrameSteelBlue, RoundedCornerShape(10.dp))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xFF132D42))
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    Icons.Default.Star,
                                    contentDescription = null,
                                    tint = GoldStar,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = if (isAr) "مميزات التحديث" else "Update Highlights",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = GoldStar
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                val items = if (m.changelog.isNotEmpty()) {
                                    m.changelog
                                } else {
                                    listOf(
                                        if (isAr) "تحديث رسمي موثوق عبر GitHub Releases" else "Verified official release via GitHub Releases"
                                    )
                                }
                                items.forEach { line ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = NeonUpdateGreen,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = line,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFFECEFF1),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        // Size & Speed Tiles
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            UpdateStatTile(
                                icon = {
                                    Icon(Icons.Default.Storage, null, tint = Color(0xFFCFD8DC), modifier = Modifier.size(18.dp))
                                },
                                label = if (isAr) "حجم الملف" else "File Size",
                                value = if (displayTotalBytes > 0L) OtaUpdateManager.formatBytes(displayTotalBytes) else "—",
                                modifier = Modifier.weight(1f)
                            )
                            UpdateStatTile(
                                icon = {
                                    Icon(Icons.Default.Speed, null, tint = InfoCyan, modifier = Modifier.size(18.dp))
                                },
                                label = if (isAr) "سرعة التنزيل" else "Download Speed",
                                value = speedLabel,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Bottom Real Progress + Status + Action Strip
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF080E14))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelMedium,
                                color = when (phase) {
                                    UpdateDialogPhase.ERROR -> Color(0xFFFF8A80)
                                    UpdateDialogPhase.READY_TO_INSTALL, UpdateDialogPhase.APPLIED -> NeonUpdateGreen
                                    else -> Color.White
                                },
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("update_status_text")
                            )
                            // Glowing real progress bar (never timer-based!)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(12.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFF1A252E))
                                    .border(1.dp, Color(0xFF394D5C), RoundedCornerShape(6.dp))
                            ) {
                                val fraction = (displayPercent / 100f).coerceIn(0f, 1f)
                                if (fraction > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .fillMaxWidth(fraction)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(
                                                Brush.horizontalGradient(
                                                    colors = if (phase == UpdateDialogPhase.ERROR) {
                                                        listOf(CrimsonHeaderStart, Color(0xFFFF5252))
                                                    } else {
                                                        listOf(NeonUpdateGreenDark, NeonUpdateGreen)
                                                    }
                                                )
                                            )
                                    )
                                }
                            }
                        }
                        Text(
                            text = "$displayPercent%",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            color = if (phase == UpdateDialogPhase.READY_TO_INSTALL) NeonUpdateGreen else Color.White,
                            modifier = Modifier.testTag("update_percent_text")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Info / Caution Pill
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF101C26))
                                .border(1.dp, FrameSteelBlue.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .border(1.5.dp, InfoCyan, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.Info,
                                    contentDescription = null,
                                    tint = InfoCyan,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                            Text(
                                text = when {
                                    busy -> if (isAr) "يرجى عدم إغلاق اللعبة أثناء التحديث" else "Please do not close the game during update"
                                    phase == UpdateDialogPhase.READY_TO_INSTALL ->
                                        if (isAr) "سيفتح مثبت Android الرسمي للتثبيت فوق النسخة الحالية (اضغط «فتح» بعد التثبيت إن لم تُعد اللعبة تلقائياً)"
                                        else "Official Android installer will update in place (tap Open afterward if auto-relaunch is blocked)"
                                    phase == UpdateDialogPhase.NEEDS_INSTALL_PERMISSION ->
                                        if (isAr) "افتح إعدادات Android وفعّل «السماح من هذا المصدر» ثم ارجع لإكمال التثبيت"
                                        else "Enable 'Allow from this source' in Android Settings, then return to install"
                                    phase == UpdateDialogPhase.INSTALLING ->
                                        if (isAr) "وافق على التثبيت في نافذة Android — ستُحفظ جميع بياناتك بالكامل"
                                        else "Approve installation in Android — all player data is preserved"
                                    phase == UpdateDialogPhase.APPLIED ->
                                        if (isAr) "تم تنزيل: ${OtaUpdateManager.formatBytes(displayTotalBytes)} من ${OtaUpdateManager.formatBytes(displayTotalBytes)}"
                                        else "Downloaded: ${OtaUpdateManager.formatBytes(displayTotalBytes)} / ${OtaUpdateManager.formatBytes(displayTotalBytes)}"
                                    progress.downloadedBytes > 0L && displayTotalBytes > 0L ->
                                        if (isAr) "تم تنزيل: ${OtaUpdateManager.formatBytes(progress.downloadedBytes)} من ${OtaUpdateManager.formatBytes(displayTotalBytes)}"
                                        else "Downloaded: ${OtaUpdateManager.formatBytes(progress.downloadedBytes)} / ${OtaUpdateManager.formatBytes(displayTotalBytes)}"
                                    else ->
                                        if (isAr) "مصدر التحديث الرسمي: GitHub Releases • حفظ كامل للبيانات"
                                        else "Official source: GitHub Releases • All data preserved"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFDDE7EE),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Optional "Later" button
                        if (canDismiss && (phase == UpdateDialogPhase.IDLE ||
                                phase == UpdateDialogPhase.READY_TO_INSTALL ||
                                phase == UpdateDialogPhase.NEEDS_INSTALL_PERMISSION ||
                                phase == UpdateDialogPhase.ERROR)
                        ) {
                            GlowingUpdateButton(
                                text = if (isAr) "لاحقاً" else "Later",
                                icon = { Icon(Icons.Default.Close, null, modifier = Modifier.size(16.dp)) },
                                containerColor = Color(0xFF1F2D3A),
                                borderColor = FrameSteelBlue,
                                minWidth = 104.dp,
                                onClick = onDismiss,
                                testTag = "update_later_button"
                            )
                        }

                        // Primary Action Button
                        when (phase) {
                            UpdateDialogPhase.IDLE -> {
                                GlowingUpdateButton(
                                    text = if (isAr) "تحديث الآن" else "Update Now",
                                    icon = { Icon(Icons.Default.Download, null, modifier = Modifier.size(18.dp)) },
                                    containerColor = NeonUpdateGreenDark,
                                    borderColor = NeonUpdateGreen,
                                    onClick = onStartUpdate,
                                    testTag = "update_download_button"
                                )
                            }
                            UpdateDialogPhase.DOWNLOADING -> {
                                GlowingUpdateButton(
                                    text = if (isAr) "إلغاء التحديث" else "Cancel Update",
                                    icon = { Icon(Icons.Default.Close, null, modifier = Modifier.size(18.dp)) },
                                    containerColor = Color(0xFF0E6D28),
                                    borderColor = NeonUpdateGreen,
                                    onClick = onCancelDownload,
                                    testTag = "update_cancel_button"
                                )
                            }
                            UpdateDialogPhase.VERIFYING -> {
                                GlowingUpdateButton(
                                    text = if (isAr) "جارٍ التحقق..." else "Verifying...",
                                    icon = {
                                        CircularProgressIndicator(
                                            color = Color.White,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    containerColor = Color(0xFF1A4E6E),
                                    borderColor = InfoCyan,
                                    enabled = false,
                                    onClick = {},
                                    testTag = "update_verifying_button"
                                )
                            }
                            UpdateDialogPhase.READY_TO_INSTALL -> {
                                GlowingUpdateButton(
                                    text = if (isAr) "تثبيت التحديث" else "Install Update",
                                    icon = { Icon(Icons.Default.SystemUpdate, null, modifier = Modifier.size(18.dp)) },
                                    containerColor = NeonUpdateGreenDark,
                                    borderColor = NeonUpdateGreen,
                                    onClick = onInstallReadyApk,
                                    testTag = "update_install_button"
                                )
                            }
                            UpdateDialogPhase.NEEDS_INSTALL_PERMISSION -> {
                                GlowingUpdateButton(
                                    text = if (isAr) "السماح بالتثبيت" else "Allow Install",
                                    icon = { Icon(Icons.Default.VerifiedUser, null, modifier = Modifier.size(18.dp)) },
                                    containerColor = Color(0xFFB45309),
                                    borderColor = GoldStar,
                                    onClick = onOpenInstallPermission,
                                    testTag = "update_permission_button"
                                )
                            }
                            UpdateDialogPhase.INSTALLING -> {
                                GlowingUpdateButton(
                                    text = if (isAr) "فتح المثبت مجدداً" else "Open Installer",
                                    icon = { Icon(Icons.Default.SystemUpdate, null, modifier = Modifier.size(18.dp)) },
                                    containerColor = Color(0xFF1A4E6E),
                                    borderColor = InfoCyan,
                                    onClick = onInstallReadyApk,
                                    testTag = "update_install_button"
                                )
                            }
                            UpdateDialogPhase.APPLIED -> {
                                GlowingUpdateButton(
                                    text = if (isAr) "إغلاق" else "Close",
                                    icon = { Icon(Icons.Default.CheckCircle, null, modifier = Modifier.size(18.dp)) },
                                    containerColor = NeonUpdateGreenDark,
                                    borderColor = NeonUpdateGreen,
                                    onClick = onDismiss,
                                    testTag = "update_done_button"
                                )
                            }
                            UpdateDialogPhase.ERROR -> {
                                GlowingUpdateButton(
                                    text = if (isAr) "إعادة المحاولة" else "Retry",
                                    icon = { Icon(Icons.Default.Refresh, null, modifier = Modifier.size(18.dp)) },
                                    containerColor = CrimsonHeaderStart,
                                    borderColor = Color(0xFFFF8A80),
                                    onClick = onStartUpdate,
                                    testTag = "update_retry_button"
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UpdateStatTile(
    icon: @Composable () -> Unit,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(CardDarkBg)
            .border(1.dp, FrameSteelBlue.copy(alpha = 0.8f), RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        icon()
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF9FB2C0),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun GlowingUpdateButton(
    text: String,
    icon: @Composable () -> Unit,
    containerColor: Color,
    borderColor: Color,
    enabled: Boolean = true,
    minWidth: androidx.compose.ui.unit.Dp = 152.dp,
    onClick: () -> Unit,
    testTag: String
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = Color.White,
            disabledContainerColor = containerColor.copy(alpha = 0.65f),
            disabledContentColor = Color.White
        ),
        modifier = Modifier
            .height(48.dp)
            .widthIn(min = minWidth)
            .border(1.5.dp, borderColor, RoundedCornerShape(10.dp))
            .testTag(testTag)
    ) {
        icon()
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Black,
            maxLines = 1
        )
    }
}
