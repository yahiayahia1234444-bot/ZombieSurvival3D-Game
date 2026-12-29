package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.OtaUpdateManager
import com.example.data.UpdateCheckResult
import com.example.data.UpdateProgress
import com.example.data.UpdateType
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.EmeraldBio
import com.example.ui.theme.HazardAmber
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.SignalCyan

@Composable
fun UpdateModalDialog(
    result: UpdateCheckResult,
    currentVersionName: String,
    isAr: Boolean,
    isApplying: Boolean = false,
    progress: UpdateProgress = UpdateProgress(),
    errorMessage: String? = null,
    appliedSuccess: Boolean = false,
    onStartUpdate: () -> Unit,
    onRetryCheck: () -> Unit,
    onDismiss: () -> Unit
) {
    val isMandatory = result is UpdateCheckResult.Available && result.isMandatoryEffective
    Dialog(
        onDismissRequest = { if (!isMandatory && !isApplying) onDismiss() },
        properties = DialogProperties(
            dismissOnBackPress = !isMandatory && !isApplying,
            dismissOnClickOutside = !isMandatory && !isApplying
        )
    ) {
        Surface(
            color = Color(0xFF10181B),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.5.dp, if (isMandatory) AlertCrimson else EmeraldBio.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
                .testTag("update_modal_dialog")
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Image(
                        painter = painterResource(R.drawable.app_icon_zombie_1797803489297),
                        contentDescription = "Zombie Survival 3D",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, HazardAmber, RoundedCornerShape(12.dp))
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Zombie Survival 3D",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            color = Color.White
                        )
                        Text(
                            text = if (isAr) "مركز التحديثات الذكي (OTA + APK)" else "Smart Update Center (OTA + APK)",
                            style = MaterialTheme.typography.labelSmall,
                            color = SignalCyan
                        )
                    }
                    if (isMandatory) {
                        Surface(
                            color = AlertCrimson.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.border(1.dp, AlertCrimson, RoundedCornerShape(8.dp))
                        ) {
                            Text(
                                text = if (isAr) "إلزامي" else "Required",
                                style = MaterialTheme.typography.labelSmall,
                                color = AlertCrimson,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                when (result) {
                    is UpdateCheckResult.UpToDate -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.CheckCircle, null, tint = EmeraldBio)
                            Text(
                                text = if (isAr) "أنت على آخر إصدار متاح (v$currentVersionName)."
                                else "You're on the latest version (v$currentVersionName).",
                                color = Color.White,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            Button(
                                onClick = onDismiss,
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldBio, contentColor = ObsidianNight),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text(if (isAr) "حسناً" else "OK")
                            }
                        }
                    }
                    is UpdateCheckResult.ServerUnavailable -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.CloudOff, null, tint = HazardAmber)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isAr) "خدمة التحديث غير متاحة حالياً" else "Update service unavailable",
                                    color = HazardAmber,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (isAr) "لم تتأثر بياناتك أو ملفات اللعبة المحلية. يمكنك المتابعة أو إعادة المحاولة. (${result.detail})"
                                    else "Your local data and saves are safe. (${result.detail})",
                                    color = Color(0xFFCFD8DC),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = onRetryCheck, modifier = Modifier.weight(1f).height(48.dp)) {
                                Icon(Icons.Default.Refresh, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isAr) "إعادة المحاولة" else "Retry")
                            }
                            Button(onClick = onDismiss, modifier = Modifier.weight(1f).height(48.dp)) {
                                Text(if (isAr) "متابعة اللعب" else "Continue")
                            }
                        }
                    }
                    is UpdateCheckResult.NetworkError -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.CloudOff, null, tint = AlertCrimson)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isAr) "تعذر الاتصال بخادم التحديثات" else "Could not reach update server",
                                    color = Color.White,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = result.detail,
                                    color = Color(0xFFFFCDD2),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = onRetryCheck, modifier = Modifier.weight(1f).height(48.dp)) {
                                Text(if (isAr) "إعادة المحاولة" else "Retry")
                            }
                            Button(onClick = onDismiss, modifier = Modifier.weight(1f).height(48.dp)) {
                                Text(if (isAr) "إغلاق" else "Close")
                            }
                        }
                    }
                    is UpdateCheckResult.Available -> {
                        val m = result.manifest
                        Surface(
                            color = Color(0xFF172327),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = if (isAr) "الإصدار الحالي: v$currentVersionName" else "Current: v$currentVersionName",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFB0BEC5)
                                    )
                                    Text(
                                        text = if (isAr) "الجديد: v${m.versionName}" else "New: v${m.versionName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldBio,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = if (isAr) "الحجم: ${OtaUpdateManager.formatBytes(result.pendingBytes)}"
                                        else "Size: ${OtaUpdateManager.formatBytes(result.pendingBytes)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = HazardAmber
                                    )
                                    if (m.releaseDate.isNotBlank()) {
                                        Text(
                                            text = m.releaseDate,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFF90A4AE)
                                        )
                                    }
                                }
                                Text(
                                    text = if (m.updateType == UpdateType.APK) {
                                        if (isAr) "النوع: تحديث التطبيق الرسمي (APK)" else "Type: Official App Update (APK)"
                                    } else {
                                        if (isAr) "النوع: تحديث موارد داخل اللعبة (OTA • ${result.pendingFiles.size} ملفات)"
                                        else "Type: In-Game Content Update (OTA • ${result.pendingFiles.size} files)"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SignalCyan
                                )
                            }
                        }
                        if (m.description.isNotBlank()) {
                            Text(m.description, style = MaterialTheme.typography.bodySmall, color = Color.White)
                        }
                        if (m.changelog.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    if (isAr) "التغييرات:" else "Changelog:",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = HazardAmber,
                                    fontWeight = FontWeight.Bold
                                )
                                m.changelog.take(6).forEach { line ->
                                    Text("• $line", style = MaterialTheme.typography.bodySmall, color = Color(0xFFECEFF1))
                                }
                            }
                        }
                        if (appliedSuccess) {
                            Text(
                                if (isAr) "تم تطبيق التحديث والتحقق من SHA-256 بنجاح!" else "Update verified (SHA-256) and applied!",
                                color = EmeraldBio,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (!errorMessage.isNullOrBlank()) {
                            Text(
                                errorMessage,
                                color = AlertCrimson,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        if (isApplying) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(
                                        if (isAr) progress.phaseAr else progress.phaseEn,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        maxLines = 1,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text("${progress.percent}%", style = MaterialTheme.typography.labelMedium, color = EmeraldBio, fontWeight = FontWeight.Bold)
                                }
                                LinearProgressIndicator(
                                    progress = { (progress.percent / 100f).coerceIn(0f, 1f) },
                                    color = EmeraldBio,
                                    trackColor = Color(0xFF223036),
                                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(6.dp))
                                )
                                val speedTxt = if (progress.speedBytesPerSec > 0L) {
                                    "${OtaUpdateManager.formatBytes(progress.speedBytesPerSec)}/s"
                                } else ""
                                val etaTxt = progress.etaSeconds?.let { if (isAr) "المتبقي ~${it}ث" else "ETA ~${it}s" }.orEmpty()
                                Text(
                                    listOf(
                                        "${OtaUpdateManager.formatBytes(progress.downloadedBytes)} / ${OtaUpdateManager.formatBytes(progress.totalBytes)}",
                                        speedTxt,
                                        etaTxt
                                    ).filter { it.isNotBlank() }.joinToString(" • "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFB0BEC5)
                                )
                            }
                        } else {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (!isMandatory) {
                                    OutlinedButton(
                                        onClick = onDismiss,
                                        modifier = Modifier.weight(1f).height(48.dp).testTag("update_later_button")
                                    ) {
                                        Text(if (appliedSuccess) (if (isAr) "إغلاق" else "Close") else (if (isAr) "لاحقاً" else "Later"))
                                    }
                                }
                                if (!appliedSuccess) {
                                    Button(
                                        onClick = onStartUpdate,
                                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldBio, contentColor = ObsidianNight),
                                        modifier = Modifier.weight(1.3f).height(48.dp).testTag("update_now_button")
                                    ) {
                                        Icon(
                                            if (m.updateType == UpdateType.APK) Icons.Default.SystemUpdate else Icons.Default.Download,
                                            null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (isAr) "تحديث الآن" else "Update Now", fontWeight = FontWeight.Bold)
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
