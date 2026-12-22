package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.onFacebookSignInClicked
import com.example.game.model.AppLanguage
import com.example.game.model.ControlAndGraphicsSettings
import com.example.game.model.DeviceCapabilities
import com.example.game.model.GameCatalog
import com.example.game.model.GraphicsTier
import com.example.game.model.PlayerProfile
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.EmeraldBio
import com.example.ui.theme.HazardAmber
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.SignalCyan

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsAndAchievementsScreen(
    profile: PlayerProfile,
    capabilities: DeviceCapabilities,
    settings: ControlAndGraphicsSettings,
    onGraphicsTierChanged: (GraphicsTier) -> Unit,
    onTargetFpsChanged: (Int) -> Unit,
    onPerformanceModeChanged: (Boolean) -> Unit,
    onApplyRecommended: () -> Unit,
    onCameraSensitivityChanged: (Float) -> Unit,
    onMoveSpeedChanged: (Float) -> Unit,
    onButtonScaleChanged: (Float) -> Unit,
    onResetHudLayout: () -> Unit,
    onShadowQualityChanged: (Int) -> Unit,
    onTextureQualityChanged: (Int) -> Unit,
    onDrawDistanceChanged: (Float) -> Unit,
    onFxQualityChanged: (Float) -> Unit,
    onLightingQualityChanged: (Int) -> Unit,
    onToggleSound: (Boolean) -> Unit,
    onToggleVibration: (Boolean) -> Unit,
    onLanguageChanged: (AppLanguage) -> Unit,
    onFacebookLinked: (String) -> Unit = {},
    onSignOut: () -> Unit
) {
    val lang = profile.languageEnum()
    val isAr = lang == AppLanguage.AR
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var linkingFb by remember { mutableStateOf(false) }
    var linkError by remember { mutableStateOf<String?>(null) }
    val fbLinked = profile.authProviders.contains("facebook.com") || profile.facebookId.isNotBlank()
    val googleLinked = profile.authProviders.contains("google.com")

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianNight)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Left Column: Device Detection + 4 Graphics Tiers + Independent FPS + Controls
        LazyColumn(
            modifier = Modifier
                .weight(1.15f)
                .fillMaxHeight(),
            contentPadding = PaddingValues(bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Text(
                    if (isAr) "الرسومات والأداء والتحكم" else "Graphics, FPS & Controls",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }

            // Auto-Detected Device Capabilities Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, SignalCyan.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.Memory, null, tint = SignalCyan, modifier = Modifier.size(18.dp))
                                Text(
                                    capabilities.deviceLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                            Text(
                                "${capabilities.tierClassLabel(lang)} • RAM ${capabilities.totalRamGbText} • ${capabilities.cpuCores} Cores • ${capabilities.maxDisplayHz}Hz",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                if (isAr) "المقترح لجهازك: ${capabilities.recommendedTier.nameAr} • ${capabilities.recommendedFps} FPS"
                                else "Recommended: ${capabilities.recommendedTier.nameEn} • ${capabilities.recommendedFps} FPS",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldBio
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = onApplyRecommended,
                            colors = ButtonDefaults.buttonColors(containerColor = SignalCyan, contentColor = ObsidianNight),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier.height(48.dp).testTag("apply_recommended_preset")
                        ) {
                            Icon(Icons.Default.AutoAwesome, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isAr) "تلقائي" else "Auto", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            // 4 Real Graphics Quality Tiers
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            if (isAr) "جودة الرسومات (4 مستويات فعلية)" else "Graphics Quality (4 Real Tiers)",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        GraphicsTier.displayOrder.chunked(2).forEach { pair ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                pair.forEach { tier ->
                                    val selected = settings.graphicsTier == tier
                                    val isRec = capabilities.recommendedTier == tier
                                    Surface(
                                        color = if (selected) EmeraldBio.copy(alpha = 0.20f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .border(
                                                if (selected) 1.8.dp else 1.dp,
                                                if (selected) EmeraldBio else MaterialTheme.colorScheme.outline,
                                                RoundedCornerShape(12.dp)
                                            )
                                            .clickable { onGraphicsTierChanged(tier) }
                                            .padding(10.dp)
                                            .testTag("graphics_tier_${tier.name.lowercase()}")
                                    ) {
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    "${tier.orderIndex}. ${tier.title(lang)}",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = if (selected) EmeraldBio else Color.White,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                if (isRec) {
                                                    Text(
                                                        if (isAr) "مقترح" else "REC",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = HazardAmber
                                                    )
                                                }
                                            }
                                            Text(
                                                tier.subtitle(lang),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Independent FPS Selector (only exposes refresh rates genuinely supported by device display!)
                        Spacer(Modifier.height(2.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Speed, null, tint = HazardAmber, modifier = Modifier.size(18.dp))
                            Text(
                                if (isAr) "معدل الإطارات المستقل (FPS) — شاشة ${capabilities.maxDisplayHz}Hz"
                                else "Independent Frame Rate (FPS) — ${capabilities.maxDisplayHz}Hz Display",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            capabilities.supportedFpsOptions.forEach { opt ->
                                FilterChip(
                                    selected = settings.targetFps == opt.fps,
                                    onClick = { onTargetFpsChanged(opt.fps) },
                                    label = { Text(opt.label(lang), style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag("fps_option_${opt.fps}")
                                )
                            }
                        }

                        // Weak-device safety warning if picking HIGH/ULTRA on low-RAM phone
                        val isWeakDevice = capabilities.totalRamMb <= 4300
                        if (isWeakDevice && (settings.graphicsTier == GraphicsTier.HIGH || settings.graphicsTier == GraphicsTier.ULTRA)) {
                            Surface(
                                color = HazardAmber.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, HazardAmber.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                            ) {
                                Text(
                                    if (isAr) "تحذير: جهازك بذاكرة محدودة. قد تنخفض الإطارات في الجودة العالية — فعّل وضع تحسين الأداء."
                                    else "Heads up: limited RAM detected. Consider enabling Performance Mode for smoother FPS.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = HazardAmber,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }

                        // Performance Mode toggle
                        Surface(
                            color = if (settings.performanceMode) EmeraldBio.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.dp,
                                    if (settings.performanceMode) EmeraldBio else MaterialTheme.colorScheme.outline,
                                    RoundedCornerShape(10.dp)
                                )
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        if (isAr) "وضع تحسين الأداء" else "Performance Mode",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (settings.performanceMode) EmeraldBio else Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        if (isAr) "يقلل الظلال والمؤثرات والدقة الداخلية لزيادة السلاسة"
                                        else "Lowers shadows, VFX & render scale for smoother FPS",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = settings.performanceMode,
                                    onCheckedChange = onPerformanceModeChanged,
                                    modifier = Modifier.testTag("performance_mode_switch")
                                )
                            }
                        }
                    }
                }
            }

            // Granular Independent Graphics Overrides Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.AutoAwesome, null, tint = SignalCyan, modifier = Modifier.size(18.dp))
                            Text(
                                if (isAr) "إعدادات الرسومات المتقدمة" else "Advanced Graphics",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        // Shadows
                        Text(
                            if (isAr) "جودة الظلال" else "Shadow Quality",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            val shadowOptions = listOf(
                                -1 to (if (isAr) "تلقائي" else "Auto"),
                                0 to (if (isAr) "إيقاف" else "Off"),
                                1 to (if (isAr) "منخفضة" else "Low"),
                                2 to (if (isAr) "متوسطة" else "Medium"),
                                3 to (if (isAr) "عالية" else "High")
                            )
                            shadowOptions.forEach { (value, label) ->
                                FilterChip(
                                    selected = settings.shadowQualityOverride == value,
                                    onClick = { onShadowQualityChanged(value) },
                                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag("shadow_quality_$value")
                                )
                            }
                        }

                        // Textures
                        Text(
                            if (isAr) "دقة الخامات" else "Texture Quality",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            val texOptions = listOf(
                                -1 to (if (isAr) "تلقائي" else "Auto"),
                                0 to "128px",
                                1 to "256px",
                                2 to "512px",
                                3 to "1024px"
                            )
                            texOptions.forEach { (value, label) ->
                                FilterChip(
                                    selected = settings.textureQualityOverride == value,
                                    onClick = { onTextureQualityChanged(value) },
                                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag("texture_quality_$value")
                                )
                            }
                        }

                        // Lighting & Reflections
                        Text(
                            if (isAr) "الإضاءة والانعكاسات" else "Lighting & Reflections",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            val lightOptions = listOf(
                                -1 to (if (isAr) "تلقائي" else "Auto"),
                                0 to (if (isAr) "أساسية" else "Basic"),
                                1 to (if (isAr) "قياسية" else "Standard"),
                                2 to (if (isAr) "فائقة" else "Enhanced")
                            )
                            lightOptions.forEach { (value, label) ->
                                FilterChip(
                                    selected = settings.lightingQuality == value,
                                    onClick = { onLightingQualityChanged(value) },
                                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag("lighting_quality_$value")
                                )
                            }
                        }

                        SettingSliderRow(
                            label = if (isAr) "مدى الرؤية" else "Draw Distance",
                            valueText = "${settings.effectiveDrawDistance().toInt()}m (${(settings.drawDistanceScale * 100).toInt()}%)",
                            value = settings.drawDistanceScale,
                            range = 0.6f..1.35f,
                            onChange = onDrawDistanceChanged,
                            sliderTag = "draw_distance_slider"
                        )
                        SettingSliderRow(
                            label = if (isAr) "جودة المؤثرات البصرية" else "VFX Quality",
                            valueText = "${(settings.fxQualityScale * 100).toInt()}%",
                            value = settings.fxQualityScale,
                            range = 0.25f..1.5f,
                            onChange = onFxQualityChanged,
                            sliderTag = "fx_quality_slider"
                        )
                    }
                }
            }

            // Pro Controls Customization Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.Tune, null, tint = EmeraldBio, modifier = Modifier.size(18.dp))
                                Text(
                                    if (isAr) "تخصيص التحكم والأزرار" else "Controls Customization",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            OutlinedButton(
                                onClick = onResetHudLayout,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Default.RestartAlt, null, modifier = Modifier.size(16.dp))
                                Text(if (isAr) "إعادة ضبط" else "Reset", style = MaterialTheme.typography.labelSmall)
                            }
                        }

                        SettingSliderRow(
                            label = if (isAr) "حساسية الكاميرا" else "Camera Sensitivity",
                            valueText = "%.1fx".format(settings.cameraSensitivity),
                            value = settings.cameraSensitivity,
                            range = 0.4f..2.2f,
                            onChange = onCameraSensitivityChanged
                        )
                        SettingSliderRow(
                            label = if (isAr) "سرعة الحركة" else "Movement Speed",
                            valueText = "%.1fx".format(settings.moveSpeedScale),
                            value = settings.moveSpeedScale,
                            range = 0.7f..1.3f,
                            onChange = onMoveSpeedChanged
                        )
                        SettingSliderRow(
                            label = if (isAr) "حجم الأزرار" else "Button Size",
                            valueText = "${(settings.buttonScale * 100).toInt()}%",
                            value = settings.buttonScale,
                            range = 0.75f..1.35f,
                            onChange = onButtonScaleChanged
                        )
                        Text(
                            if (isAr) "يمكنك سحب وتغيير مكان أي زر أثناء اللعب بالضغط على أيقونة التعديل أعلى اليمين أو من قائمة الإيقاف المؤقت."
                            else "Reposition any button during gameplay using the layout icon in the top-right corner or the Pause menu.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Right Column: Language, Audio, Vibration, Sign Out + Achievements
        LazyColumn(
            modifier = Modifier
                .weight(0.85f)
                .fillMaxHeight(),
            contentPadding = PaddingValues(bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, SignalCyan.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Badge, null, tint = SignalCyan, modifier = Modifier.size(18.dp))
                            Text(
                                if (isAr) "هوية اللاعب والحساب المرتبط" else "Player Identity & Linked Account",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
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
                            if (isAr) {
                                "الحسابات المرتبطة: " + listOfNotNull(
                                    if (googleLinked) "Google" else null,
                                    if (fbLinked) "Facebook" else null
                                ).ifEmpty { listOf("Firebase") }.joinToString(" • ")
                            } else {
                                "Linked: " + listOfNotNull(
                                    if (googleLinked) "Google" else null,
                                    if (fbLinked) "Facebook" else null
                                ).ifEmpty { listOf("Firebase") }.joinToString(" • ")
                            },
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (linkError != null) {
                            Text(
                                text = linkError ?: "",
                                color = AlertCrimson,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        if (!fbLinked) {
                            Button(
                                onClick = {
                                    linkError = null
                                    linkingFb = true
                                    onFacebookSignInClicked(
                                        context = context,
                                        scope = scope,
                                        linkToCurrentUser = true,
                                        onAuthSuccess = { fbToken ->
                                            linkingFb = false
                                            onFacebookLinked(fbToken)
                                        },
                                        onAuthError = { msg ->
                                            linkingFb = false
                                            linkError = msg
                                        },
                                        onAuthCancelled = {
                                            linkingFb = false
                                        }
                                    )
                                },
                                enabled = !linkingFb,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF1877F2),
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("link_facebook_button")
                            ) {
                                Icon(Icons.Default.Link, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    when {
                                        linkingFb -> if (isAr) "جاري الربط..." else "Linking..."
                                        isAr -> "ربط حساب Facebook"
                                        else -> "Link Facebook Account"
                                    }
                                )
                            }
                        } else {
                            Text(
                                if (isAr) "تم ربط حساب Facebook بنفس معرّف اللاعب."
                                else "Facebook account is linked to this Player ID.",
                                color = EmeraldBio,
                                style = MaterialTheme.typography.labelSmall
                            )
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
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(if (isAr) "اللغة والصوت" else "Language & Audio", style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = isAr,
                                onClick = { onLanguageChanged(AppLanguage.AR) },
                                label = { Text("العربية (RTL)") }
                            )
                            FilterChip(
                                selected = !isAr,
                                onClick = { onLanguageChanged(AppLanguage.EN) },
                                label = { Text("English (LTR)") }
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(if (isAr) "المؤثرات الصوتية" else "Sound Effects", color = Color.White, style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = profile.soundEnabled, onCheckedChange = onToggleSound)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(if (isAr) "الاهتزاز" else "Vibration", color = Color.White, style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = profile.vibrationEnabled, onCheckedChange = onToggleVibration)
                        }
                        Button(
                            onClick = onSignOut,
                            colors = ButtonDefaults.buttonColors(containerColor = AlertCrimson.copy(alpha = 0.2f), contentColor = AlertCrimson),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sign_out_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (isAr) "تسجيل الخروج" else "Sign Out")
                        }
                    }
                }
            }

            item {
                Text(
                    if (isAr) "الإنجازات (${profile.achievements.size}/${GameCatalog.achievements.size})"
                    else "Achievements (${profile.achievements.size}/${GameCatalog.achievements.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
            items(GameCatalog.achievements) { ach ->
                val unlocked = profile.achievements.contains(ach.id)
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            if (unlocked) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (unlocked) EmeraldBio else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ach.title(lang), style = MaterialTheme.typography.labelLarge, color = if (unlocked) EmeraldBio else Color.White)
                            Text(ach.desc(lang), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        }
                        Text("+${ach.rewardCash}$", style = MaterialTheme.typography.labelSmall, color = HazardAmber)
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
    sliderTag: String? = null
) {
    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = Color.White, style = MaterialTheme.typography.labelMedium)
            Text(valueText, color = EmeraldBio, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        }
        val baseMod = Modifier.fillMaxWidth()
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            modifier = if (sliderTag != null) baseMod.testTag(sliderTag) else baseMod
        )
    }
}
