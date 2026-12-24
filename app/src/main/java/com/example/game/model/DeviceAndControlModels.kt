package com.example.game.model

import android.app.ActivityManager
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.view.Display
import android.view.WindowManager
import androidx.annotation.Keep
import kotlin.math.roundToInt

/**
 * 4 real graphics quality tiers controlling render resolution, procedural texture size,
 * shadow mode, lighting features, reflections, draw distance, grass/tree density,
 * FX richness, active zombie cap, and zone chunk radius.
 */
@Keep
enum class GraphicsTier(
    val orderIndex: Int,
    val nameAr: String,
    val nameEn: String,
    val subtitleAr: String,
    val subtitleEn: String,
    val renderScale: Float,
    val textureSize: Int,
    val useMipmaps: Boolean,
    val shadowQuality: Int, // 0=none, 1=soft blob, 2=directional projected, 3=high directional+ao
    val detailDensity: Float,
    val drawDistance: Float,
    val fogDensity: Float,
    val vegetationDensity: Float,
    val fxQuality: Float,
    val reflections: Boolean,
    val specularAndRim: Boolean,
    val maxActiveZombies: Int,
    val chunkRadius: Int,
    val cloudFallback: GraphicsQuality
) {
    ULTRA(
        orderIndex = 4,
        nameAr = "فائقة",
        nameEn = "Ultra",
        subtitleAr = "خامات 1024px وظلال متقدمة وانعكاسات ومدى رؤية كامل",
        subtitleEn = "1024px textures, advanced shadows, reflections & max view",
        renderScale = 1.0f,
        textureSize = 1024,
        useMipmaps = true,
        shadowQuality = 3,
        detailDensity = 1.0f,
        drawDistance = 260f,
        fogDensity = 0.0068f,
        vegetationDensity = 1.0f,
        fxQuality = 1.45f,
        reflections = true,
        specularAndRim = true,
        maxActiveZombies = 28,
        chunkRadius = 2,
        cloudFallback = GraphicsQuality.MEDIUM
    ),
    SMOOTH(
        orderIndex = 1,
        nameAr = "منخفضة",
        nameEn = "Low",
        subtitleAr = "خامات 128px وأداء سريع للأجهزة الاقتصادية (72% دقة)",
        subtitleEn = "Fast mode with 128px textures (72% res)",
        renderScale = 0.72f,
        textureSize = 128,
        useMipmaps = false,
        shadowQuality = 0,
        detailDensity = 0.45f,
        drawDistance = 115f,
        fogDensity = 0.0155f,
        vegetationDensity = 0.30f,
        fxQuality = 0.40f,
        reflections = false,
        specularAndRim = false,
        maxActiveZombies = 10,
        chunkRadius = 1,
        cloudFallback = GraphicsQuality.LOW
    ),
    STANDARD(
        orderIndex = 2,
        nameAr = "متوسطة",
        nameEn = "Medium",
        subtitleAr = "متوازن بخامات 256px وظلال ناعمة (88% دقة)",
        subtitleEn = "Balanced 256px textures & soft shadows (88% res)",
        renderScale = 0.88f,
        textureSize = 256,
        useMipmaps = true,
        shadowQuality = 1,
        detailDensity = 0.75f,
        drawDistance = 155f,
        fogDensity = 0.0110f,
        vegetationDensity = 0.65f,
        fxQuality = 0.80f,
        reflections = false,
        specularAndRim = true,
        maxActiveZombies = 16,
        chunkRadius = 1,
        cloudFallback = GraphicsQuality.MEDIUM
    ),
    HIGH(
        orderIndex = 3,
        nameAr = "عالية",
        nameEn = "High",
        subtitleAr = "دقة كاملة 100% وخامات 512px وظلال واضحة",
        subtitleEn = "Native 100% res, 512px textures & sharp shadows",
        renderScale = 1.0f,
        textureSize = 512,
        useMipmaps = true,
        shadowQuality = 2,
        detailDensity = 0.95f,
        drawDistance = 205f,
        fogDensity = 0.0085f,
        vegetationDensity = 0.90f,
        fxQuality = 1.15f,
        reflections = true,
        specularAndRim = true,
        maxActiveZombies = 22,
        chunkRadius = 2,
        cloudFallback = GraphicsQuality.MEDIUM
    );

    fun title(lang: AppLanguage): String = if (lang == AppLanguage.AR) nameAr else nameEn
    fun subtitle(lang: AppLanguage): String = if (lang == AppLanguage.AR) subtitleAr else subtitleEn

    companion object {
        val displayOrder: List<GraphicsTier> = listOf(SMOOTH, STANDARD, HIGH, ULTRA)
        fun fromName(raw: String?): GraphicsTier = entries.firstOrNull { it.name == raw } ?: STANDARD
    }
}

@Keep
enum class FpsOption(val fps: Int, val nameAr: String, val nameEn: String) {
    SMOOTH_30(30, "ناعم (30 FPS)", "Smooth (30 FPS)"),
    BALANCED_45(45, "محسن (45 FPS)", "Enhanced (45 FPS)"),
    HIGH_60(60, "مرتفع (60 FPS)", "High (60 FPS)"),
    ULTRA_90(90, "فائق (90 FPS)", "Ultra (90 FPS)"),
    EXTREME_120(120, "قصوى (120 FPS)", "Extreme (120 FPS)");

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.AR) nameAr else nameEn
}

@Keep
data class DeviceCapabilities(
    val totalRamMb: Int,
    val cpuCores: Int,
    val maxDisplayHz: Int,
    val supportedFpsOptions: List<FpsOption>,
    val recommendedTier: GraphicsTier,
    val recommendedFps: Int,
    val deviceLabel: String
) {
    val totalRamGbText: String get() = "%.1f GB".format(totalRamMb / 1024f)

    fun tierClassLabel(lang: AppLanguage): String = when (recommendedTier) {
        GraphicsTier.SMOOTH -> if (lang == AppLanguage.AR) "جهاز اقتصادي" else "Entry Device"
        GraphicsTier.STANDARD -> if (lang == AppLanguage.AR) "جهاز متوسط" else "Mid-Range Device"
        GraphicsTier.HIGH -> if (lang == AppLanguage.AR) "جهاز قوي" else "High-End Device"
        GraphicsTier.ULTRA -> if (lang == AppLanguage.AR) "جهاز رائد" else "Flagship Device"
    }

    companion object {
        fun detect(context: Context): DeviceCapabilities {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val memInfo = ActivityManager.MemoryInfo()
            am?.getMemoryInfo(memInfo)
            val ramMb = if (memInfo.totalMem > 0L) (memInfo.totalMem / (1024L * 1024L)).toInt() else 3072
            val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)

            // Detect real display supported refresh rates so we never expose fake 90/120 Hz options
            val display: Display? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                context.display ?: (context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)?.defaultDisplay
            } else {
                @Suppress("DEPRECATION")
                (context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)?.defaultDisplay
            }

            var maxHz = 60f
            if (display != null) {
                maxHz = maxOf(maxHz, display.refreshRate)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    display.supportedModes?.forEach { mode ->
                        if (mode.refreshRate > maxHz) maxHz = mode.refreshRate
                    }
                }
            }
            val roundedHz = maxHz.roundToInt().coerceAtLeast(60)
            val fpsList = buildList {
                add(FpsOption.SMOOTH_30)
                add(FpsOption.BALANCED_45)
                add(FpsOption.HIGH_60)
                if (roundedHz >= 89) add(FpsOption.ULTRA_90)
                if (roundedHz >= 119) add(FpsOption.EXTREME_120)
            }

            val isLowEnd = ramMb < 3800 || cores <= 4
            val isMid = !isLowEnd && ramMb < 5800
            val isHigh = !isLowEnd && !isMid && ramMb < 7800

            val recTier = when {
                isLowEnd -> GraphicsTier.SMOOTH
                isMid -> GraphicsTier.STANDARD
                isHigh -> GraphicsTier.HIGH
                else -> GraphicsTier.ULTRA
            }
            val recFps = when {
                isLowEnd -> 30
                isMid -> 45
                roundedHz >= 89 && ramMb >= 7800 -> 90
                else -> 60
            }.let { candidate ->
                fpsList.lastOrNull { it.fps <= candidate }?.fps ?: 30
            }

            val modelLabel = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}"
            return DeviceCapabilities(
                totalRamMb = ramMb,
                cpuCores = cores,
                maxDisplayHz = roundedHz,
                supportedFpsOptions = fpsList,
                recommendedTier = recTier,
                recommendedFps = recFps,
                deviceLabel = modelLabel
            )
        }
    }
}

@Keep
enum class HudControlId(val labelAr: String, val labelEn: String) {
    JOYSTICK("العصا", "Joystick"),
    FIRE("إطلاق", "Fire"),
    AIM("تصويب", "ADS"),
    JUMP("قفز", "Jump"),
    SPRINT("ركض", "Sprint"),
    RELOAD("تلقيم", "Reload"),
    SWITCH_WEAPON("تبديل", "Swap"),
    GRENADE("قنبلة", "Nade"),
    HEAL("علاج", "Heal"),
    INTERACT("تفاعل", "Loot");

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.AR) labelAr else labelEn
}

@Keep
data class HudButtonOffset(val xDp: Float = 0f, val yDp: Float = 0f)

@Keep
data class ControlAndGraphicsSettings(
    val graphicsTier: GraphicsTier = GraphicsTier.STANDARD,
    val targetFps: Int = 60,
    val cameraSensitivity: Float = 1.0f,
    val moveSpeedScale: Float = 1.0f,
    val buttonScale: Float = 1.0f,
    val buttonOffsets: Map<HudControlId, HudButtonOffset> = emptyMap(),
    val shadowQualityOverride: Int = -1,   // -1=auto(tier), 0=off, 1=soft, 2=medium, 3=high
    val textureQualityOverride: Int = -1,  // -1=auto(tier), 0=128, 1=256, 2=512, 3=1024
    val drawDistanceScale: Float = 1.0f,   // 0.6..1.35
    val fxQualityScale: Float = 1.0f,      // 0.25..1.5
    val lightingQuality: Int = -1,         // -1=auto(tier), 0=basic, 1=standard, 2=enhanced
    val performanceMode: Boolean = false   // Battery/FPS optimizer trimming particles, range & caps
) {
    fun offsetFor(id: HudControlId): HudButtonOffset = buttonOffsets[id] ?: HudButtonOffset()

    fun effectiveRenderScale(): Float =
        if (performanceMode) (graphicsTier.renderScale * 0.85f).coerceAtLeast(0.65f) else graphicsTier.renderScale

    fun effectiveShadowQuality(): Int =
        if (performanceMode) minOf(1, if (shadowQualityOverride in 0..3) shadowQualityOverride else graphicsTier.shadowQuality)
        else if (shadowQualityOverride in 0..3) shadowQualityOverride else graphicsTier.shadowQuality

    fun effectiveTextureSize(): Int = when (textureQualityOverride) {
        0 -> 128
        1 -> 256
        2 -> 512
        3 -> 1024
        else -> graphicsTier.textureSize
    }

    fun effectiveDrawDistance(): Float {
        val base = (graphicsTier.drawDistance * drawDistanceScale.coerceIn(0.6f, 1.35f)).coerceIn(80f, 340f)
        return if (performanceMode) (base * 0.82f).coerceAtLeast(80f) else base
    }

    fun effectiveFxQuality(): Float {
        val base = (graphicsTier.fxQuality * fxQualityScale.coerceIn(0.25f, 1.5f)).coerceIn(0.15f, 2.0f)
        return if (performanceMode) (base * 0.65f).coerceAtLeast(0.15f) else base
    }

    fun effectiveMaxActiveZombies(): Int =
        if (performanceMode) (graphicsTier.maxActiveZombies * 0.72f).toInt().coerceAtLeast(8) else graphicsTier.maxActiveZombies

    fun effectiveSpecularAndRim(): Boolean = when {
        performanceMode -> false
        lightingQuality == 0 -> false
        lightingQuality == 1 || lightingQuality == 2 -> true
        else -> graphicsTier.specularAndRim
    }

    fun effectiveReflections(): Boolean = when {
        performanceMode -> false
        lightingQuality == 0 || lightingQuality == 1 -> false
        lightingQuality == 2 -> true
        else -> graphicsTier.reflections
    }
}

class DeviceSettingsStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val capabilities: DeviceCapabilities = DeviceCapabilities.detect(context.applicationContext)

    fun load(): ControlAndGraphicsSettings {
        val initialized = prefs.getBoolean(KEY_INITIALIZED, false)
        if (!initialized) {
            val auto = ControlAndGraphicsSettings(
                graphicsTier = capabilities.recommendedTier,
                targetFps = capabilities.recommendedFps,
                cameraSensitivity = 1.0f,
                moveSpeedScale = 1.0f,
                buttonScale = 1.0f,
                buttonOffsets = emptyMap()
            )
            save(auto)
            return auto
        }
        val tier = GraphicsTier.fromName(prefs.getString(KEY_GRAPHICS_TIER, capabilities.recommendedTier.name))
        val rawFps = prefs.getInt(KEY_TARGET_FPS, capabilities.recommendedFps)
        val clampedFps = capabilities.supportedFpsOptions.firstOrNull { it.fps == rawFps }?.fps
            ?: capabilities.supportedFpsOptions.last().fps
        val sens = prefs.getFloat(KEY_CAMERA_SENS, 1.0f).coerceIn(0.4f, 2.2f)
        val moveScale = prefs.getFloat(KEY_MOVE_SPEED, 1.0f).coerceIn(0.7f, 1.3f)
        val btnScale = prefs.getFloat(KEY_BUTTON_SCALE, 1.0f).coerceIn(0.75f, 1.35f)
        val shadowOv = prefs.getInt(KEY_SHADOW_OVERRIDE, -1).coerceIn(-1, 3)
        val texOv = prefs.getInt(KEY_TEX_OVERRIDE, -1).coerceIn(-1, 3)
        val distScale = prefs.getFloat(KEY_DRAW_DIST_SCALE, 1.0f).coerceIn(0.6f, 1.35f)
        val fxScale = prefs.getFloat(KEY_FX_SCALE, 1.0f).coerceIn(0.25f, 1.5f)
        val lightOv = prefs.getInt(KEY_LIGHT_QUALITY, -1).coerceIn(-1, 2)
        val perfMode = prefs.getBoolean(KEY_PERFORMANCE_MODE, false)
        val offsets = mutableMapOf<HudControlId, HudButtonOffset>()
        HudControlId.entries.forEach { id ->
            val x = prefs.getFloat("hud_x_${id.name}", 0f)
            val y = prefs.getFloat("hud_y_${id.name}", 0f)
            if (x != 0f || y != 0f) offsets[id] = HudButtonOffset(x, y)
        }
        return ControlAndGraphicsSettings(
            graphicsTier = tier,
            targetFps = clampedFps,
            cameraSensitivity = sens,
            moveSpeedScale = moveScale,
            buttonScale = btnScale,
            buttonOffsets = offsets,
            shadowQualityOverride = shadowOv,
            textureQualityOverride = texOv,
            drawDistanceScale = distScale,
            fxQualityScale = fxScale,
            lightingQuality = lightOv,
            performanceMode = perfMode
        )
    }

    fun save(settings: ControlAndGraphicsSettings) {
        val editor = prefs.edit()
            .putBoolean(KEY_INITIALIZED, true)
            .putString(KEY_GRAPHICS_TIER, settings.graphicsTier.name)
            .putInt(KEY_TARGET_FPS, settings.targetFps)
            .putFloat(KEY_CAMERA_SENS, settings.cameraSensitivity.coerceIn(0.4f, 2.2f))
            .putFloat(KEY_MOVE_SPEED, settings.moveSpeedScale.coerceIn(0.7f, 1.3f))
            .putFloat(KEY_BUTTON_SCALE, settings.buttonScale.coerceIn(0.75f, 1.35f))
            .putInt(KEY_SHADOW_OVERRIDE, settings.shadowQualityOverride.coerceIn(-1, 3))
            .putInt(KEY_TEX_OVERRIDE, settings.textureQualityOverride.coerceIn(-1, 3))
            .putFloat(KEY_DRAW_DIST_SCALE, settings.drawDistanceScale.coerceIn(0.6f, 1.35f))
            .putFloat(KEY_FX_SCALE, settings.fxQualityScale.coerceIn(0.25f, 1.5f))
            .putInt(KEY_LIGHT_QUALITY, settings.lightingQuality.coerceIn(-1, 2))
            .putBoolean(KEY_PERFORMANCE_MODE, settings.performanceMode)
        HudControlId.entries.forEach { id ->
            val off = settings.offsetFor(id)
            editor.putFloat("hud_x_${id.name}", off.xDp.coerceIn(-220f, 220f))
            editor.putFloat("hud_y_${id.name}", off.yDp.coerceIn(-160f, 160f))
        }
        editor.apply()
    }

    companion object {
        private const val PREFS_NAME = "zombie_survival_device_prefs"
        private const val KEY_INITIALIZED = "auto_preset_initialized"
        private const val KEY_GRAPHICS_TIER = "graphics_tier"
        private const val KEY_TARGET_FPS = "target_fps"
        private const val KEY_CAMERA_SENS = "camera_sensitivity"
        private const val KEY_MOVE_SPEED = "move_speed_scale"
        private const val KEY_BUTTON_SCALE = "button_scale"
        private const val KEY_SHADOW_OVERRIDE = "shadow_override"
        private const val KEY_TEX_OVERRIDE = "texture_override"
        private const val KEY_DRAW_DIST_SCALE = "draw_dist_scale"
        private const val KEY_FX_SCALE = "fx_scale"
        private const val KEY_LIGHT_QUALITY = "lighting_quality"
        private const val KEY_PERFORMANCE_MODE = "performance_mode"
    }
}
