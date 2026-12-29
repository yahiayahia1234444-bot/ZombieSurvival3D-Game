package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.CrashDiagnostics
import com.example.data.onFacebookSignInClicked
import java.io.File
import java.io.FileOutputStream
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
    onCustomGraphicsChanged: (Boolean) -> Unit = {},
    onRenderScaleChanged: (Float) -> Unit = {},
    onAoChanged: (Boolean) -> Unit = {},
    onAntiAliasingChanged: (Boolean) -> Unit = {},
    onLodScaleChanged: (Float) -> Unit = {},
    onFogQualityChanged: (Int) -> Unit = {},
    onResetGraphicsDefaults: () -> Unit = {},
    onToggleSound: (Boolean) -> Unit,
    onToggleVibration: (Boolean) -> Unit,
    onHomeAnimatedBgChanged: (Boolean) -> Unit = {},
    onAudioVolumesChanged: (sfx: Float, ambient: Float, voiceAi: Float) -> Unit = { _, _, _ -> },
    onWeatherSettingsChanged: (weatherPref: String, dayNightEnabled: Boolean) -> Unit = { _, _ -> },
    onLanguageChanged: (AppLanguage) -> Unit,
    onFacebookLinked: (String) -> Unit = {},
    onAppleLinked: () -> Unit = {},
    offlineMode: Boolean = false,
    serverConnected: Boolean = false,
    activeLinkCode: String = "",
    linkCodeError: String? = null,
    onCreateLinkCode: () -> Unit = {},
    onRedeemLinkCode: (String) -> Unit = {},
    onMigrateGuest: () -> Unit = {},
    onReplayTutorial: () -> Unit = {},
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

    val refImageFile = remember(context) { File(context.filesDir, "reference_avatar.jpg") }
    var refBitmap by remember { mutableStateOf(loadReferenceBitmap(refImageFile)) }
    var refImageStatus by remember { mutableStateOf<String?>(null) }
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val saved = saveReferenceBitmap(context, uri, refImageFile)
            if (saved != null) {
                refBitmap = saved
                refImageStatus = if (isAr) "تم حفظ الصورة المرجعية محلياً." else "Reference image saved locally."
            } else {
                refImageStatus = if (isAr) "تعذر قراءة الصورة المختارة." else "Could not decode selected image."
            }
        }
    }

    var showCrashLogs by remember { mutableStateOf(false) }
    var diagRefreshKey by remember { mutableStateOf(0) }
    val diagLogs = remember(diagRefreshKey, showCrashLogs) { CrashDiagnostics.readRecentLogs(4000) }
    val diagCount = remember(diagRefreshKey) { CrashDiagnostics.logCount() }
    val ramSummary = remember(diagRefreshKey, showCrashLogs) { CrashDiagnostics.memorySummary() }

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

                        // Custom Graphics Mode chip
                        Surface(
                            color = if (settings.isCustomGraphics) SignalCyan.copy(alpha = 0.20f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    if (settings.isCustomGraphics) 1.8.dp else 1.dp,
                                    if (settings.isCustomGraphics) SignalCyan else MaterialTheme.colorScheme.outline,
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable { onCustomGraphicsChanged(!settings.isCustomGraphics) }
                                .padding(horizontal = 12.dp, vertical = 9.dp)
                                .testTag("graphics_tier_custom")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        if (isAr) "5. مخصص (Custom)" else "5. Custom Profile",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (settings.isCustomGraphics) SignalCyan else Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        if (isAr) "تحكم كامل بالدقة والظلال والضباب وAO وLOD والمؤثرات"
                                        else "Full manual control of resolution, shadows, fog, AO, LOD & FX",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (settings.isCustomGraphics) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = SignalCyan, modifier = Modifier.size(20.dp))
                                } else {
                                    Icon(Icons.Default.RadioButtonUnchecked, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(20.dp))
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
                            if (isAr) "الإضاءة والانعكاسات (Fresnel / GI)" else "Lighting & Reflections (Fresnel / GI)",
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

                        // Render Resolution (Custom)
                        val renderPct = (settings.effectiveRenderScale() * 100).toInt()
                        SettingSliderRow(
                            label = if (isAr) "دقة التصيير الداخلية" else "Render Resolution",
                            valueText = if (settings.renderScaleOverride < 0f) "${if (isAr) "تلقائي" else "Auto"} ($renderPct%)" else "$renderPct%",
                            value = if (settings.renderScaleOverride < 0f) settings.graphicsTier.renderScale else settings.renderScaleOverride,
                            range = 0.60f..1.0f,
                            onChange = onRenderScaleChanged,
                            sliderTag = "render_scale_slider"
                        )

                        // LOD Distance Multiplier
                        SettingSliderRow(
                            label = if (isAr) "تفاصيل المجسمات (LOD)" else "Model Detail (LOD)",
                            valueText = "${(settings.effectiveLodScale() * 100).toInt()}%",
                            value = settings.lodScale,
                            range = 0.50f..1.35f,
                            onChange = onLodScaleChanged,
                            sliderTag = "lod_scale_slider"
                        )

                        // Fog Quality
                        Text(
                            if (isAr) "جودة الضباب الجوي" else "Atmospheric Fog Quality",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            val fogOptions = listOf(
                                -1 to (if (isAr) "تلقائي" else "Auto"),
                                0 to (if (isAr) "خفيف" else "Low"),
                                1 to (if (isAr) "متوسط" else "Medium"),
                                2 to (if (isAr) "سينمائي" else "High")
                            )
                            fogOptions.forEach { (value, label) ->
                                FilterChip(
                                    selected = settings.fogQualityOverride == value,
                                    onClick = { onFogQualityChanged(value) },
                                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag("fog_quality_$value")
                                )
                            }
                        }

                        // AO & Anti-Aliasing Switches
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    if (isAr) "تظليل الحواف والأرضية (AO)" else "Ambient Occlusion (AO)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White
                                )
                                Text(
                                    if (isAr) "يعزز واقعية الأرضية ودمج الشخصيات" else "Adds grounded shading under models",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.aoEnabled,
                                onCheckedChange = onAoChanged,
                                modifier = Modifier.testTag("ao_enabled_switch")
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    if (isAr) "تنعيم الحواف (AA)" else "Anti-Aliasing Preference",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White
                                )
                                Text(
                                    if (isAr) "يفضّل الترشيح الناعم على الأجهزة القوية" else "Prefers smoother texture filtering on capable GPUs",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.antiAliasingEnabled,
                                onCheckedChange = onAntiAliasingChanged,
                                modifier = Modifier.testTag("aa_enabled_switch")
                            )
                        }

                        OutlinedButton(
                            onClick = onResetGraphicsDefaults,
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("reset_graphics_defaults_button")
                        ) {
                            Icon(Icons.Default.RestartAlt, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isAr) "استعادة إعدادات الرسومات الافتراضية" else "Reset Graphics Defaults")
                        }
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
                com.example.ui.components.AccountLinkingCard(
                    profile = profile,
                    isAr = isAr,
                    offlineMode = offlineMode,
                    serverConnected = serverConnected,
                    activeLinkCode = activeLinkCode,
                    linkCodeError = linkCodeError,
                    onFacebookLinked = onFacebookLinked,
                    onAppleLinked = onAppleLinked,
                    onCreateLinkCode = onCreateLinkCode,
                    onRedeemLinkCode = onRedeemLinkCode,
                    onMigrateGuest = onMigrateGuest
                )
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
                                selected = lang == AppLanguage.AR,
                                onClick = { onLanguageChanged(AppLanguage.AR) },
                                label = { Text("العربية (RTL)") }
                            )
                            FilterChip(
                                selected = lang == AppLanguage.EN,
                                onClick = { onLanguageChanged(AppLanguage.EN) },
                                label = { Text("English") }
                            )
                            FilterChip(
                                selected = lang == AppLanguage.FR,
                                onClick = { onLanguageChanged(AppLanguage.FR) },
                                label = { Text("Français") }
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(if (isAr) "المؤثرات الصوتية" else "Sound Effects", color = Color.White, style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = profile.soundEnabled, onCheckedChange = onToggleSound)
                        }
                        if (profile.soundEnabled) {
                            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    if (isAr) "قنوات الصوت المستقلة (SFX / البيئة / المرشد الصوتي)" else "Independent Audio Channels (SFX / Ambient / VoiceAI)",
                                    color = SignalCyan,
                                    style = MaterialTheme.typography.labelSmall
                                )
                                Text(
                                    "SFX: ${(settings.sfxVolume * 100).toInt()}%",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelSmall
                                )
                                Slider(
                                    value = settings.sfxVolume,
                                    onValueChange = { onAudioVolumesChanged(it, settings.ambientVolume, settings.voiceAiVolume) },
                                    valueRange = 0f..1f,
                                    modifier = Modifier.testTag("settings_sfx_volume_slider")
                                )
                                Text(
                                    (if (isAr) "الأجواء والطقس: " else "Ambient: ") + "${(settings.ambientVolume * 100).toInt()}%",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelSmall
                                )
                                Slider(
                                    value = settings.ambientVolume,
                                    onValueChange = { onAudioVolumesChanged(settings.sfxVolume, it, settings.voiceAiVolume) },
                                    valueRange = 0f..1f,
                                    modifier = Modifier.testTag("settings_ambient_volume_slider")
                                )
                                Text(
                                    "Voice AI: ${(settings.voiceAiVolume * 100).toInt()}%",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelSmall
                                )
                                Slider(
                                    value = settings.voiceAiVolume,
                                    onValueChange = { onAudioVolumesChanged(settings.sfxVolume, settings.ambientVolume, it) },
                                    valueRange = 0f..1f,
                                    modifier = Modifier.testTag("settings_voice_volume_slider")
                                )
                            }
                        }
                        Text(
                            if (isAr) "الطقس ودورة الليل والنهار" else "Weather & Day/Night Cycle",
                            color = SignalCyan,
                            style = MaterialTheme.typography.labelSmall
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("AUTO", "CLEAR", "RAIN", "FOG", "STORM").forEach { mode ->
                                FilterChip(
                                    selected = settings.weatherPreference.equals(mode, ignoreCase = true),
                                    onClick = { onWeatherSettingsChanged(mode, settings.dayNightEnabled) },
                                    label = { Text(mode) },
                                    modifier = Modifier.testTag("settings_weather_${mode.lowercase()}_chip")
                                )
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(if (isAr) "دورة الليل والنهار" else "Day/Night Cycle", color = Color.White, style = MaterialTheme.typography.bodyMedium)
                            Switch(
                                checked = settings.dayNightEnabled,
                                onCheckedChange = { onWeatherSettingsChanged(settings.weatherPreference, it) },
                                modifier = Modifier.testTag("settings_day_night_switch")
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(if (isAr) "الاهتزاز" else "Vibration", color = Color.White, style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = profile.vibrationEnabled, onCheckedChange = onToggleVibration)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    if (isAr) "خلفية الصفحة الرئيسية المتحركة" else "Animated Home Backdrop",
                                    color = Color.White,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    if (isAr) "تتوقف تلقائياً أثناء اللعب أو على الجودة المنخفضة"
                                    else "Disabled automatically during gameplay or on Low graphics",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            Switch(
                                checked = settings.homeAnimatedBgEnabled,
                                onCheckedChange = onHomeAnimatedBgChanged,
                                modifier = Modifier.testTag("settings_home_animated_bg_switch")
                            )
                        }
                        OutlinedButton(
                            onClick = onReplayTutorial,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("replay_tutorial_button")
                        ) {
                            Icon(Icons.Default.AutoAwesome, null, tint = SignalCyan, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (isAr) "إعادة التدريب التعليمي (بدون مكافأة مكررة)" else "Replay Tutorial (No Extra Reward)",
                                color = SignalCyan,
                                style = MaterialTheme.typography.labelLarge
                            )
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

            // Reference Photo Import (Zero-Permission Android Photo Picker)
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, SignalCyan.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Image, null, tint = SignalCyan, modifier = Modifier.size(18.dp))
                            Text(
                                if (isAr) "صورة مرجعية للشخصية (Photo Picker)" else "Character Reference Photo",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (refBitmap != null) {
                            Image(
                                bitmap = refBitmap!!.asImageBitmap(),
                                contentDescription = if (isAr) "الصورة المرجعية المحفوظة" else "Saved reference portrait",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(110.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, EmeraldBio, RoundedCornerShape(10.dp))
                            )
                        }
                        Text(
                            if (isAr) "صورة مرجعية ثنائية الأبعاد فقط بدون صلاحيات تخزين (لا تتحول تلقائياً إلى مجسم 3D داخل الهاتف)."
                            else "Zero-permission 2D reference image only (does not auto-generate a 3D mesh on device).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (refImageStatus != null) {
                            Text(refImageStatus ?: "", style = MaterialTheme.typography.labelSmall, color = EmeraldBio)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = SignalCyan, contentColor = ObsidianNight),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("pick_reference_photo_button")
                            ) {
                                Icon(Icons.Default.Image, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (isAr) "اختيار صورة" else "Choose Photo", style = MaterialTheme.typography.labelMedium)
                            }
                            if (refBitmap != null) {
                                OutlinedButton(
                                    onClick = {
                                        runCatching { if (refImageFile.exists()) refImageFile.delete() }
                                        refBitmap = null
                                        refImageStatus = if (isAr) "تم حذف الصورة." else "Photo removed."
                                    },
                                    modifier = Modifier.height(48.dp).testTag("remove_reference_photo_button")
                                ) {
                                    Icon(Icons.Default.Delete, null, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }

            // Crash Diagnostics & Memory Monitor
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, HazardAmber.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.BugReport, null, tint = HazardAmber, modifier = Modifier.size(18.dp))
                            Text(
                                if (isAr) "التشخيص وسجل الأعطال" else "Diagnostics & Crash Logs",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            "$ramSummary • " + (if (isAr) "أخطاء مسجلة: $diagCount" else "Recorded errors: $diagCount"),
                            style = MaterialTheme.typography.labelMedium,
                            color = EmeraldBio
                        )
                        Text(
                            if (isAr) "آخر إجراء: ${CrashDiagnostics.lastActionSnapshot()} • مرحلة: ${CrashDiagnostics.lastStageSnapshot()}"
                            else "Last action: ${CrashDiagnostics.lastActionSnapshot()} • Stage: ${CrashDiagnostics.lastStageSnapshot()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = {
                                    diagRefreshKey++
                                    showCrashLogs = !showCrashLogs
                                },
                                modifier = Modifier.weight(1f).height(48.dp).testTag("toggle_crash_logs_button")
                            ) {
                                Text(
                                    if (showCrashLogs) (if (isAr) "إخفاء السجل" else "Hide Logs")
                                    else (if (isAr) "عرض السجل" else "View Logs"),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    CrashDiagnostics.clearLogs()
                                    diagRefreshKey++
                                },
                                modifier = Modifier.height(48.dp).testTag("clear_crash_logs_button")
                            ) {
                                Icon(Icons.Default.Delete, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isAr) "مسح" else "Clear", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        if (showCrashLogs) {
                            Surface(
                                color = ObsidianNight,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                            ) {
                                Text(
                                    text = diagLogs.ifBlank {
                                        if (isAr) "لا توجد أعطال مسجلة." else "No crashes recorded."
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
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

private fun loadReferenceBitmap(file: File): Bitmap? {
    if (!file.exists()) return null
    return try {
        BitmapFactory.decodeFile(file.absolutePath)
    } catch (_: Throwable) {
        null
    }
}

private fun saveReferenceBitmap(context: android.content.Context, uri: Uri, dest: File): Bitmap? {
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        val maxDim = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
        var sample = 1
        while (maxDim / sample > 512) sample *= 2
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null
        FileOutputStream(dest).use { out ->
            bmp.compress(Bitmap.CompressFormat.JPEG, 85, out)
        }
        bmp
    } catch (t: Throwable) {
        CrashDiagnostics.recordError("REF_IMAGE_IMPORT", t)
        null
    }
}

