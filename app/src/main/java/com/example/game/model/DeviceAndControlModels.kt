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
        subtitleAr = "خامات 512-1024px وظلال متقدمة وأداء مستقر 60 FPS",
        subtitleEn = "High-res textures, advanced shadows & smooth 60 FPS tuning",
        renderScale = 0.92f,
        textureSize = 512,
        useMipmaps = true,
        shadowQuality = 3,
        detailDensity = 0.95f,
        drawDistance = 200f,
        fogDensity = 0.0080f,
        vegetationDensity = 0.85f,
        fxQuality = 1.15f,
        reflections = true,
        specularAndRim = true,
        maxActiveZombies = 22,
        chunkRadius = 2,
        cloudFallback = GraphicsQuality.MEDIUM
    ),
    SMOOTH(
        orderIndex = 1,
        nameAr = "منخفضة",
        nameEn = "Low",
        subtitleAr = "خامات 128px وأداء سريع للأجهزة الاقتصادية (65% دقة)",
        subtitleEn = "Fast mode with 128px textures (65% res)",
        renderScale = 0.65f,
        textureSize = 128,
        useMipmaps = false,
        shadowQuality = 0,
        detailDensity = 0.40f,
        drawDistance = 95f,
        fogDensity = 0.0175f,
        vegetationDensity = 0.25f,
        fxQuality = 0.35f,
        reflections = false,
        specularAndRim = false,
        maxActiveZombies = 9,
        chunkRadius = 1,
        cloudFallback = GraphicsQuality.LOW
    ),
    STANDARD(
        orderIndex = 2,
        nameAr = "متوسطة",
        nameEn = "Medium",
        subtitleAr = "متوازن بخامات 256px وظلال ناعمة (78% دقة)",
        subtitleEn = "Balanced 256px textures & soft shadows (78% res)",
        renderScale = 0.78f,
        textureSize = 256,
        useMipmaps = true,
        shadowQuality = 1,
        detailDensity = 0.70f,
        drawDistance = 135f,
        fogDensity = 0.0122f,
        vegetationDensity = 0.55f,
        fxQuality = 0.70f,
        reflections = false,
        specularAndRim = true,
        maxActiveZombies = 14,
        chunkRadius = 1,
        cloudFallback = GraphicsQuality.MEDIUM
    ),
    HIGH(
        orderIndex = 3,
        nameAr = "عالية",
        nameEn = "High",
        subtitleAr = "خامات 512px وظلال واضحة (88% دقة) لاستقرار FPS",
        subtitleEn = "512px textures & sharp shadows (88% res) for high FPS",
        renderScale = 0.88f,
        textureSize = 512,
        useMipmaps = true,
        shadowQuality = 2,
        detailDensity = 0.88f,
        drawDistance = 170f,
        fogDensity = 0.0098f,
        vegetationDensity = 0.75f,
        fxQuality = 0.95f,
        reflections = true,
        specularAndRim = true,
        maxActiveZombies = 18,
        chunkRadius = 1,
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

            // Detect real display supported refresh rates via DisplayManager (safe on Application contexts API 24-37+)
            val display: Display? = runCatching {
                val dm = context.getSystemService(android.hardware.display.DisplayManager::class.java)
                dm?.getDisplay(Display.DEFAULT_DISPLAY)
            }.getOrNull()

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
    INTERACT("تفاعل", "Loot"),
    BAG("الحقيبة", "Bag"),
    CROUCH("انحناء", "Crouch");

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.AR) labelAr else labelEn
}

@Keep
data class HudButtonOffset(val xDp: Float = 0f, val yDp: Float = 0f)

@Keep
data class HudButtonStyle(
    val scale: Float = 1.0f,     // 0.7..1.5
    val alpha: Float = 1.0f,     // 0.35..1.0
    val iconScale: Float = 1.0f  // 0.7..1.4
)

@Keep
data class ControlAndGraphicsSettings(
    val graphicsTier: GraphicsTier = GraphicsTier.STANDARD,
    val targetFps: Int = 60,
    val cameraSensitivity: Float = 1.0f,
    val moveSpeedScale: Float = 1.0f,
    val buttonScale: Float = 1.0f,
    val buttonOffsets: Map<HudControlId, HudButtonOffset> = emptyMap(),
    val buttonStyles: Map<HudControlId, HudButtonStyle> = emptyMap(),
    val shadowQualityOverride: Int = -1,   // -1=auto(tier), 0=off, 1=soft, 2=medium, 3=high
    val textureQualityOverride: Int = -1,  // -1=auto(tier), 0=128, 1=256, 2=512, 3=1024
    val drawDistanceScale: Float = 1.0f,   // 0.6..1.35
    val fxQualityScale: Float = 1.0f,      // 0.25..1.5
    val lightingQuality: Int = -1,         // -1=auto(tier), 0=basic, 1=standard, 2=enhanced
    val performanceMode: Boolean = false,  // Battery/FPS optimizer trimming particles, range & caps
    val isCustomGraphics: Boolean = false, // True when user activates Custom graphics profile
    val renderScaleOverride: Float = -1f,  // -1f=auto(tier), 0.60..1.0 custom internal render scale
    val aoEnabled: Boolean = true,         // Grounding / ambient occlusion cavity shading
    val antiAliasingEnabled: Boolean = true, // Smooth edge / bilinear high-quality filtering preference
    val lodScale: Float = 1.0f,            // 0.5..1.35 LOD detail distance multiplier
    val fogQualityOverride: Int = -1,      // -1=auto(tier), 0=low, 1=medium, 2=high atmospheric scatter
    val homeAnimatedBgEnabled: Boolean = true, // Auto-playing animated backdrop on Home screen only
    val sfxVolume: Float = 0.85f,          // Independent SFX channel (0f..1f)
    val ambientVolume: Float = 0.60f,      // Independent Ambient/Weather channel (0f..1f)
    val voiceAiVolume: Float = 0.90f,      // Independent Smart Voice AI channel (0f..1f)
    val weatherPreference: String = "AUTO",// AUTO, CLEAR, RAIN, FOG, STORM
    val dayNightEnabled: Boolean = true    // Dynamic Day/Night sky cycle
) {
    fun offsetFor(id: HudControlId): HudButtonOffset = buttonOffsets[id] ?: HudButtonOffset()

    fun styleFor(id: HudControlId): HudButtonStyle = buttonStyles[id] ?: HudButtonStyle()

    fun effectiveRenderScale(): Float {
        val base = if (renderScaleOverride in 0.55f..1.0f) renderScaleOverride else graphicsTier.renderScale
        return if (performanceMode) minOf(base, 0.72f).coerceAtLeast(0.60f) else base.coerceIn(0.60f, 1.0f)
    }

    fun effectiveAoEnabled(): Boolean = !performanceMode && aoEnabled

    fun effectiveAntiAliasing(): Boolean = !performanceMode && antiAliasingEnabled

    fun effectiveLodScale(): Float =
        if (performanceMode) minOf(lodScale.coerceIn(0.5f, 1.35f), 0.72f) else lodScale.coerceIn(0.5f, 1.35f)

    fun effectiveFogQuality(): Int = when {
        performanceMode -> 0
        fogQualityOverride in 0..2 -> fogQualityOverride
        graphicsTier == GraphicsTier.SMOOTH -> 0
        graphicsTier == GraphicsTier.STANDARD -> 1
        else -> 2
    }

    fun effectiveFogDensity(stageBaseFog: Float): Float {
        val mult = when (effectiveFogQuality()) {
            0 -> 1.15f
            1 -> 0.98f
            else -> 0.84f
        }
        return ((graphicsTier.fogDensity * 0.55f + stageBaseFog * 0.45f) * mult).coerceIn(0.002f, 0.032f)
    }

    fun resetGraphicsDefaults(tier: GraphicsTier = graphicsTier, fps: Int = targetFps): ControlAndGraphicsSettings =
        copy(
            graphicsTier = tier,
            targetFps = fps,
            shadowQualityOverride = -1,
            textureQualityOverride = -1,
            drawDistanceScale = 1.0f,
            fxQualityScale = 1.0f,
            lightingQuality = -1,
            performanceMode = false,
            isCustomGraphics = false,
            renderScaleOverride = -1f,
            aoEnabled = true,
            antiAliasingEnabled = true,
            lodScale = 1.0f,
            fogQualityOverride = -1
        )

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
        val customGfx = prefs.getBoolean(KEY_CUSTOM_GRAPHICS, false)
        val renderOv = prefs.getFloat(KEY_RENDER_SCALE_OVERRIDE, -1f).let { if (it in 0.55f..1.0f) it else -1f }
        val aoOn = prefs.getBoolean(KEY_AO_ENABLED, true)
        val aaOn = prefs.getBoolean(KEY_AA_ENABLED, true)
        val lodSc = prefs.getFloat(KEY_LOD_SCALE, 1.0f).coerceIn(0.5f, 1.35f)
        val fogOv = prefs.getInt(KEY_FOG_OVERRIDE, -1).coerceIn(-1, 2)
        val homeAnimBg = prefs.getBoolean(KEY_HOME_ANIMATED_BG, true)
        val sfxVol = prefs.getFloat(KEY_SFX_VOLUME, 0.85f).coerceIn(0f, 1f)
        val ambVol = prefs.getFloat(KEY_AMBIENT_VOLUME, 0.60f).coerceIn(0f, 1f)
        val voiceVol = prefs.getFloat(KEY_VOICE_AI_VOLUME, 0.90f).coerceIn(0f, 1f)
        val weatherPref = prefs.getString(KEY_WEATHER_PREF, "AUTO")?.uppercase()
            ?.takeIf { it in setOf("AUTO", "CLEAR", "RAIN", "FOG", "STORM") } ?: "AUTO"
        val dayNight = prefs.getBoolean(KEY_DAY_NIGHT, true)
        val offsets = mutableMapOf<HudControlId, HudButtonOffset>()
        val styles = mutableMapOf<HudControlId, HudButtonStyle>()
        HudControlId.entries.forEach { id ->
            val x = prefs.getFloat("hud_x_${id.name}", 0f)
            val y = prefs.getFloat("hud_y_${id.name}", 0f)
            if (x != 0f || y != 0f) offsets[id] = HudButtonOffset(x, y)
            val sc = prefs.getFloat("hud_s_${id.name}", 1.0f).coerceIn(0.7f, 1.5f)
            val al = prefs.getFloat("hud_a_${id.name}", 1.0f).coerceIn(0.35f, 1.0f)
            val ic = prefs.getFloat("hud_i_${id.name}", 1.0f).coerceIn(0.7f, 1.4f)
            if (sc != 1.0f || al != 1.0f || ic != 1.0f) {
                styles[id] = HudButtonStyle(scale = sc, alpha = al, iconScale = ic)
            }
        }
        return ControlAndGraphicsSettings(
            graphicsTier = tier,
            targetFps = clampedFps,
            cameraSensitivity = sens,
            moveSpeedScale = moveScale,
            buttonScale = btnScale,
            buttonOffsets = offsets,
            buttonStyles = styles,
            shadowQualityOverride = shadowOv,
            textureQualityOverride = texOv,
            drawDistanceScale = distScale,
            fxQualityScale = fxScale,
            lightingQuality = lightOv,
            performanceMode = perfMode,
            isCustomGraphics = customGfx,
            renderScaleOverride = renderOv,
            aoEnabled = aoOn,
            antiAliasingEnabled = aaOn,
            lodScale = lodSc,
            fogQualityOverride = fogOv,
            homeAnimatedBgEnabled = homeAnimBg,
            sfxVolume = sfxVol,
            ambientVolume = ambVol,
            voiceAiVolume = voiceVol,
            weatherPreference = weatherPref,
            dayNightEnabled = dayNight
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
            .putBoolean(KEY_CUSTOM_GRAPHICS, settings.isCustomGraphics)
            .putFloat(KEY_RENDER_SCALE_OVERRIDE, if (settings.renderScaleOverride in 0.55f..1.0f) settings.renderScaleOverride else -1f)
            .putBoolean(KEY_AO_ENABLED, settings.aoEnabled)
            .putBoolean(KEY_AA_ENABLED, settings.antiAliasingEnabled)
            .putFloat(KEY_LOD_SCALE, settings.lodScale.coerceIn(0.5f, 1.35f))
            .putInt(KEY_FOG_OVERRIDE, settings.fogQualityOverride.coerceIn(-1, 2))
            .putBoolean(KEY_HOME_ANIMATED_BG, settings.homeAnimatedBgEnabled)
            .putFloat(KEY_SFX_VOLUME, settings.sfxVolume.coerceIn(0f, 1f))
            .putFloat(KEY_AMBIENT_VOLUME, settings.ambientVolume.coerceIn(0f, 1f))
            .putFloat(KEY_VOICE_AI_VOLUME, settings.voiceAiVolume.coerceIn(0f, 1f))
            .putString(KEY_WEATHER_PREF, settings.weatherPreference.uppercase().takeIf { it in setOf("AUTO", "CLEAR", "RAIN", "FOG", "STORM") } ?: "AUTO")
            .putBoolean(KEY_DAY_NIGHT, settings.dayNightEnabled)
        HudControlId.entries.forEach { id ->
            val off = settings.offsetFor(id)
            editor.putFloat("hud_x_${id.name}", off.xDp.coerceIn(-220f, 220f))
            editor.putFloat("hud_y_${id.name}", off.yDp.coerceIn(-160f, 160f))
            val st = settings.styleFor(id)
            editor.putFloat("hud_s_${id.name}", st.scale.coerceIn(0.7f, 1.5f))
            editor.putFloat("hud_a_${id.name}", st.alpha.coerceIn(0.35f, 1.0f))
            editor.putFloat("hud_i_${id.name}", st.iconScale.coerceIn(0.7f, 1.4f))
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
        private const val KEY_CUSTOM_GRAPHICS = "custom_graphics_enabled"
        private const val KEY_RENDER_SCALE_OVERRIDE = "render_scale_override"
        private const val KEY_AO_ENABLED = "ao_enabled"
        private const val KEY_AA_ENABLED = "aa_enabled"
        private const val KEY_LOD_SCALE = "lod_scale"
        private const val KEY_FOG_OVERRIDE = "fog_override"
        private const val KEY_HOME_ANIMATED_BG = "home_animated_bg_enabled"
        private const val KEY_SFX_VOLUME = "audio_sfx_volume"
        private const val KEY_AMBIENT_VOLUME = "audio_ambient_volume"
        private const val KEY_VOICE_AI_VOLUME = "audio_voice_ai_volume"
        private const val KEY_WEATHER_PREF = "weather_preference"
        private const val KEY_DAY_NIGHT = "day_night_enabled"
    }
}
