package com.example.game.model

import androidx.annotation.Keep
import kotlin.math.cos
import kotlin.math.sin

/**
 * 400 unique per-stage procedural environments built across the 30 base 3D geometric zone chunks.
 * Every stage 1..400 gets its own distinct sky/zenith/fog/light RGB palette, fog density, sun angle,
 * weather preset, accent glow, starting time-of-day, sector label, and obstacle/prop layout seed.
 */
@Keep
data class StageEnvironmentSpec(
    val stageNumber: Int,
    val baseZone: ZoneId,
    val sectorNameAr: String,
    val sectorNameEn: String,
    val skyHorizon: FloatArray,
    val skyZenith: FloatArray,
    val fogColor: FloatArray,
    val lightColor: FloatArray,
    val accentColor: FloatArray,
    val fogDensity: Float,
    val sunDirX: Float,
    val sunDirY: Float,
    val sunDirZ: Float,
    val weather: ZoneWeather,
    val timeOfDayStart: Float,
    val propSeed: Int
)

object StageEnvironmentCatalog {
    const val TOTAL_ENVIRONMENTS = 400

    private val timeLabels = listOf(
        Pair("فجر", "Dawn"),
        Pair("صباح", "Morning"),
        Pair("ظهيرة", "Noon"),
        Pair("عصر", "Dusk"),
        Pair("غروب", "Sunset"),
        Pair("ليل", "Night"),
        Pair("ضباب", "Mist"),
        Pair("عاصفة", "Storm")
    )

    private val allWeathers = ZoneWeather.entries

    val all: List<StageEnvironmentSpec> = List(TOTAL_ENVIRONMENTS) { idx ->
        val stage = idx + 1
        val stageDef = CampaignCatalog.stage(stage)
        val base = stageDef.zone
        val t = idx.toFloat()

        // Smooth deterministic per-stage palette modulation so no two stages share identical lighting/fog
        val warmShift = sin(t * 0.73f) * 0.14f
        val coolShift = cos(t * 0.59f) * 0.13f
        val brightMul = (0.78f + (idx % 9) * 0.055f).coerceIn(0.72f, 1.24f)

        fun tint(src: FloatArray, rOff: Float, gOff: Float, bOff: Float, mul: Float): FloatArray = floatArrayOf(
            ((src[0] + rOff) * mul).coerceIn(0.04f, 0.98f),
            ((src[1] + gOff) * mul).coerceIn(0.04f, 0.98f),
            ((src[2] + bOff) * mul).coerceIn(0.06f, 0.99f)
        )

        val skyH = tint(base.skyColor, warmShift, (warmShift - coolShift) * 0.35f, coolShift, brightMul)
        val skyZ = tint(base.skyZenithColor, warmShift * 0.5f, coolShift * 0.3f, -warmShift * 0.3f, brightMul * 0.95f)
        val fog = tint(base.fogColor, warmShift * 0.7f, (warmShift + coolShift) * 0.25f, coolShift * 0.7f, brightMul * 0.92f)
        val light = tint(base.lightColor, warmShift * 0.45f, 0.02f * sin(t * 1.1f), coolShift * 0.4f, (0.86f + (idx % 5) * 0.04f))
        val accent = tint(base.accentColor, cos(t * 1.37f) * 0.18f, sin(t * 0.91f) * 0.15f, sin(t * 1.71f) * 0.18f, 1.0f)

        val fogDensity = (0.0085f + (idx % 11) * 0.0012f).coerceIn(0.007f, 0.022f)
        val sunAzimuth = (idx * 0.47f)
        val sunElev = 0.55f + (idx % 7) * 0.07f
        val weather = allWeathers[(idx * 3 + base.index) % allWeathers.size]
        val tod = timeLabels[idx % timeLabels.size]
        val startHour = (5f + (idx * 1.85f)) % 24f

        StageEnvironmentSpec(
            stageNumber = stage,
            baseZone = base,
            sectorNameAr = "${base.nameAr} • قطاع $stage (${tod.first})",
            sectorNameEn = "${base.nameEn} • Sector $stage (${tod.second})",
            skyHorizon = skyH,
            skyZenith = skyZ,
            fogColor = fog,
            lightColor = light,
            accentColor = accent,
            fogDensity = fogDensity,
            sunDirX = cos(sunAzimuth) * 0.7f,
            sunDirY = sunElev.coerceIn(0.45f, 0.98f),
            sunDirZ = sin(sunAzimuth) * 0.7f,
            weather = weather,
            timeOfDayStart = startHour,
            propSeed = stage * 7919 + base.index * 131
        )
    }

    fun forStage(stageNumber: Int): StageEnvironmentSpec =
        all[(stageNumber.coerceIn(1, TOTAL_ENVIRONMENTS)) - 1]
}
