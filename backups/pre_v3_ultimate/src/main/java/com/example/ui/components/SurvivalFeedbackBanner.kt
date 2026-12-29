package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.game.model.AppLanguage
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.AlertCrimsonContainer
import com.example.ui.theme.BunkerCardHigh
import com.example.ui.theme.EmeraldBio
import com.example.ui.theme.EmeraldBioContainer
import com.example.ui.theme.HazardAmber
import com.example.ui.theme.HazardAmberContainer
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalCyanContainer
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.FeedbackSeverity
import com.example.viewmodel.GameFeedbackToast
import kotlinx.coroutines.delay

/**
 * Classifies raw feedback strings into a structured dark survival notification
 * so errors never show a misleading success look or raw unstyled white bar.
 */
fun classifyFeedbackToast(
    message: String,
    isError: Boolean,
    language: AppLanguage,
    explicitTitle: String = "",
    explicitSeverity: FeedbackSeverity? = null,
    retryAction: (() -> Unit)? = null
): GameFeedbackToast {
    val isAr = language == AppLanguage.AR
    val lower = message.lowercase()
    val inferredSeverity = explicitSeverity ?: when {
        isError -> FeedbackSeverity.ERROR
        "جارٍ" in message || "verifying" in lower || "restoring" in lower || "pending" in lower || "محلياً" in message -> FeedbackSeverity.INFO
        "تعذر" in message || "ممتلئ" in message || "full" in lower || "offline" in lower || "غير كاف" in message -> FeedbackSeverity.WARNING
        else -> FeedbackSeverity.SUCCESS
    }
    val inferredTitle = explicitTitle.ifBlank {
        when {
            "جارٍ" in message || "verifying" in lower || "restoring" in lower ->
                if (isAr) "جارٍ التحقق" else "Verifying"
            "رصيد" in message || "غير كاف" in message || "insufficient" in lower || "need $" in lower || "تحتاج " in message ->
                if (isAr) "رصيد غير كافٍ" else "Insufficient Balance"
            "خادم" in message || "اتصال" in message || "server" in lower || "offline" in lower || "network" in lower || "مزامنة" in message ->
                if (isAr) "حالة الاتصال والمزامنة" else "Connection & Sync"
            "حقيبة" in message || "ممتلئ" in message || "capacity" in lower || "full" in lower || "weight" in lower || "الوزن" in message ->
                if (isAr) "سعة الحقيبة" else "Backpack Capacity"
            "حفظ" in message || "save" in lower ->
                if (inferredSeverity == FeedbackSeverity.ERROR) {
                    if (isAr) "تعذر الحفظ" else "Save Failed"
                } else {
                    if (isAr) "تم الحفظ" else "Saved"
                }
            inferredSeverity == FeedbackSeverity.ERROR ->
                if (isAr) "تعذر تنفيذ العملية" else "Action Failed"
            inferredSeverity == FeedbackSeverity.WARNING ->
                if (isAr) "تنبيه" else "Notice"
            inferredSeverity == FeedbackSeverity.INFO ->
                if (isAr) "معلومة" else "Info"
            else ->
                if (isAr) "تمت العملية بنجاح" else "Success"
        }
    }
    return GameFeedbackToast(
        message = message,
        isError = inferredSeverity == FeedbackSeverity.ERROR,
        seq = System.nanoTime(),
        title = inferredTitle,
        severity = inferredSeverity,
        retryAction = retryAction
    )
}

@Composable
fun SurvivalFeedbackHost(
    toast: GameFeedbackToast?,
    language: AppLanguage,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isAr = language == AppLanguage.AR

    LaunchedEffect(toast?.seq) {
        val current = toast ?: return@LaunchedEffect
        val timeoutMs = when (current.severity) {
            FeedbackSeverity.ERROR -> if (current.retryAction != null) 7000L else 5000L
            FeedbackSeverity.WARNING -> 5000L
            FeedbackSeverity.INFO -> 3500L
            FeedbackSeverity.SUCCESS -> 3200L
        }
        delay(timeoutMs)
        onDismiss()
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        AnimatedVisibility(
            visible = toast != null,
            enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut()
        ) {
            val active = toast ?: return@AnimatedVisibility
            SurvivalFeedbackBanner(
                toast = active,
                isAr = isAr,
                onDismiss = onDismiss
            )
        }
    }
}

@Composable
fun SurvivalFeedbackBanner(
    toast: GameFeedbackToast,
    isAr: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (accent: Color, badgeBg: Color, icon) = when (toast.severity) {
        FeedbackSeverity.SUCCESS -> Triple(EmeraldBio, EmeraldBioContainer, Icons.Default.CheckCircle)
        FeedbackSeverity.INFO -> Triple(SignalCyan, SignalCyanContainer, Icons.Default.Info)
        FeedbackSeverity.WARNING -> Triple(HazardAmber, HazardAmberContainer, Icons.Default.WarningAmber)
        FeedbackSeverity.ERROR -> Triple(AlertCrimson, AlertCrimsonContainer, Icons.Default.ErrorOutline)
    }

    Surface(
        color = BunkerCardHigh,
        contentColor = TextPrimary,
        shape = RoundedCornerShape(16.dp),
        tonalElevation = 0.dp,
        shadowElevation = 10.dp,
        modifier = modifier
            .widthIn(min = 260.dp, max = 560.dp)
            .fillMaxWidth()
            .shadow(12.dp, RoundedCornerShape(16.dp), ambientColor = accent.copy(alpha = 0.25f))
            .border(1.5.dp, accent.copy(alpha = 0.72f), RoundedCornerShape(16.dp))
            .testTag("survival_feedback_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(badgeBg.copy(alpha = 0.28f))
                .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(accent.copy(alpha = 0.18f), CircleShape)
                    .border(1.dp, accent.copy(alpha = 0.55f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = toast.severity.name,
                    tint = accent,
                    modifier = Modifier.size(19.dp)
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 34.dp),
                verticalArrangement = Arrangement.Center
            ) {
                if (toast.title.isNotBlank()) {
                    Text(
                        text = toast.title,
                        style = MaterialTheme.typography.labelLarge,
                        color = accent,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("survival_feedback_title")
                    )
                }
                Text(
                    text = toast.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("survival_feedback_message")
                )
            }

            if (toast.retryAction != null) {
                Button(
                    onClick = {
                        val action = toast.retryAction
                        onDismiss()
                        action.invoke()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = ObsidianNight
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("survival_feedback_retry")
                ) {
                    Icon(
                        Icons.Default.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (isAr) "إعادة" else "Retry",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }

            IconButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("survival_feedback_close")
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = if (isAr) "إغلاق" else "Close",
                    tint = TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
