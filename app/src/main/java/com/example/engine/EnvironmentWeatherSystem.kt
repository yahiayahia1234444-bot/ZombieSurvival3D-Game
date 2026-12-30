package com.example.engine

import com.example.game.model.BiomeFamily
import com.example.game.model.StageEnvironmentSpec
import com.example.game.model.ZoneId
import com.example.game.model.ZoneWeather
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Computed atmospheric state for dynamic day/night sky cycle (sunrise, noon, sunset, dusk, night).
 */
data class DayNightState(
    val hourOfDay: Float,
    val dayFactor: Float,       // 0 = deep night, 1 = bright noon
    val sunsetFactor: Float,    // peaks at dawn (6h) and dusk (18h)
    val starVisibility: Float,  // 0 in day, 1 at night
    val moonElevation: Float,   // -1..1
    val sunDirX: Float,
    val sunDirY: Float,
    val sunDirZ: Float,
    val skyHorizonR: Float,
    val skyHorizonG: Float,
    val skyHorizonB: Float,
    val skyZenithR: Float,
    val skyZenithG: Float,
    val skyZenithB: Float,
    val lightR: Float,
    val lightG: Float,
    val lightB: Float,
    val fogR: Float,
    val fogG: Float,
    val fogB: Float,
    val lampIntensity: Float    // streetlamp & indoor light glow strength
)

/**
 * Real-time biome weather parameters including wind sway, wetness, rain/storm lightning,
 * desert sandstorm dust, and wave amplitude.
 */
data class WeatherState(
    val weather: ZoneWeather,
    val windStrength: Float,    // 0.15 (calm) .. 1.85 (storm/sandstorm)
    val windDirX: Float,
    val windDirZ: Float,
    val wetness: Float,         // 0 = dry, 1 = soaked wet asphalt & puddles
    val fogMultiplier: Float,
    val lightningFlash: Float,  // 0..1 brief flash during rainstorms
    val waveAmplitude: Float,
    val cloudDarkness: Float
)

data class WaterBody(
    val id: String,
    val zone: ZoneId,
    val centerX: Float,
    val centerZ: Float,
    val halfW: Float,
    val halfD: Float,
    val surfaceY: Float = 0.03f,
    val isPuddle: Boolean = false
) {
    fun contains(x: Float, z: Float): Boolean =
        x in (centerX - halfW)..(centerX + halfW) && z in (centerZ - halfD)..(centerZ + halfD)
}

/**
 * Dynamic sky/weather/water simulation driving OpenGL ES 2.0 uniforms:
 * - Sunrise / daytime / golden sunset / night cycle with moon & twinkling stars
 * - Rain storms with periodic lightning flashes, desert sandstorms, snow, spores, ash
 * - Wind vertex sway for trees/grass/foliage
 * - Animated water ripples, Fresnel reflections, depth absorption & player splash detection
 */
object EnvironmentWeatherSystem {

    private var lightningTimer = 7.5f
    private var lightningIntensity = 0f
    private val waterByZone: Map<ZoneId, List<WaterBody>> by lazy {
        ZoneId.entries.associateWith { buildWaterBodiesForZone(it) }
    }

    fun evaluateDayNight(hourRaw: Float, env: StageEnvironmentSpec): DayNightState {
        val hour = ((hourRaw % 24f) + 24f) % 24f
        val sunAngle = ((hour - 6f) / 12f) * PI.toFloat() // 0=dawn, PI/2=noon, PI=dusk
        val sunSin = sin(sunAngle)
        val dayFactor = ((sunSin + 0.18f) / 1.18f).coerceIn(0f, 1f)
        val duskPeak = (1f - abs(sunSin) * 3.1f).coerceIn(0f, 1f)
        val starVis = (1f - dayFactor * 2.1f).coerceIn(0f, 1f)
        val moonElev = (-sunSin).coerceIn(-1f, 1f)

        val sunDirX = cos(sunAngle) * 0.68f
        val sunDirY = sunSin.coerceAtLeast(0.18f).coerceAtMost(0.95f)
        val sunDirZ = 0.42f

        val nightScale = 0.34f + 0.66f * dayFactor
        val duskR = 0.28f * duskPeak
        val duskG = 0.10f * duskPeak
        val duskB = -0.06f * duskPeak

        val hR = (env.skyHorizon[0] * nightScale + duskR).coerceIn(0.05f, 1f)
        val hG = (env.skyHorizon[1] * nightScale + duskG).coerceIn(0.06f, 1f)
        val hB = (env.skyHorizon[2] * (0.48f + 0.52f * dayFactor) + duskB).coerceIn(0.10f, 1f)

        val zR = (env.skyZenith[0] * (0.28f + 0.72f * dayFactor) + duskR * 0.35f).coerceIn(0.03f, 1f)
        val zG = (env.skyZenith[1] * (0.30f + 0.70f * dayFactor) + duskG * 0.25f).coerceIn(0.04f, 1f)
        val zB = (env.skyZenith[2] * (0.44f + 0.56f * dayFactor)).coerceIn(0.08f, 1f)

        val lR = (env.lightColor[0] * (0.48f + 0.52f * dayFactor) + duskPeak * 0.22f).coerceIn(0.28f, 1f)
        val lG = (env.lightColor[1] * (0.50f + 0.50f * dayFactor) + duskPeak * 0.06f).coerceIn(0.28f, 1f)
        val lB = (env.lightColor[2] * (0.62f + 0.38f * dayFactor) - duskPeak * 0.10f).coerceIn(0.32f, 1f)

        val fR = (env.fogColor[0] * nightScale + duskR * 0.45f).coerceIn(0.05f, 1f)
        val fG = (env.fogColor[1] * nightScale + duskG * 0.35f).coerceIn(0.06f, 1f)
        val fB = (env.fogColor[2] * (0.50f + 0.50f * dayFactor)).coerceIn(0.09f, 1f)

        val lamp = (1.15f - dayFactor * 0.90f).coerceIn(0.20f, 1.15f)
        return DayNightState(
            hourOfDay = hour,
            dayFactor = dayFactor,
            sunsetFactor = duskPeak,
            starVisibility = starVis,
            moonElevation = moonElev,
            sunDirX = sunDirX,
            sunDirY = sunDirY,
            sunDirZ = sunDirZ,
            skyHorizonR = hR,
            skyHorizonG = hG,
            skyHorizonB = hB,
            skyZenithR = zR,
            skyZenithG = zG,
            skyZenithB = zB,
            lightR = lR,
            lightG = lG,
            lightB = lB,
            fogR = fR,
            fogG = fG,
            fogB = fB,
            lampIntensity = lamp
        )
    }

    fun stepWeather(dt: Float, weather: ZoneWeather): WeatherState {
        val isStorm = weather == ZoneWeather.RAIN
        if (isStorm) {
            lightningTimer -= dt
            if (lightningTimer <= 0f) {
                lightningIntensity = 1.0f
                lightningTimer = 6.5f + ((abs(sin(dt * 1234.5f)) * 7.5f))
            }
        }
        if (lightningIntensity > 0f) {
            lightningIntensity = (lightningIntensity - dt * 3.8f).coerceAtLeast(0f)
        }
        val p = when (weather) {
            ZoneWeather.RAIN -> floatArrayOf(1.35f, 0.85f, 0.52f, 0.95f, 1.32f, 1.65f, 0.58f)
            ZoneWeather.SANDSTORM -> floatArrayOf(1.80f, 0.96f, 0.28f, 0.0f, 1.75f, 1.50f, 0.78f)
            ZoneWeather.SNOW -> floatArrayOf(0.85f, 0.64f, 0.76f, 0.25f, 1.24f, 0.65f, 0.76f)
            ZoneWeather.FOG -> floatArrayOf(0.32f, 0.72f, 0.68f, 0.35f, 1.52f, 0.55f, 0.72f)
            ZoneWeather.ASH -> floatArrayOf(0.75f, 0.60f, 0.80f, 0.08f, 1.38f, 0.80f, 0.62f)
            ZoneWeather.SPORES -> floatArrayOf(0.45f, 0.55f, 0.82f, 0.22f, 1.28f, 0.72f, 0.74f)
            ZoneWeather.CLEAR -> floatArrayOf(0.28f, 0.78f, 0.62f, 0.12f, 1.00f, 0.85f, 1.00f)
        }
        return WeatherState(
            weather = weather,
            windStrength = p[0],
            windDirX = p[1],
            windDirZ = p[2],
            wetness = p[3],
            fogMultiplier = p[4],
            lightningFlash = if (isStorm) lightningIntensity else 0f,
            waveAmplitude = p[5],
            cloudDarkness = p[6]
        )
    }

    fun waterBodiesFor(zone: ZoneId): List<WaterBody> = waterByZone[zone] ?: emptyList()

    fun isInWater(zone: ZoneId, x: Float, z: Float): WaterBody? =
        waterBodiesFor(zone).firstOrNull { it.contains(x, z) }

    private fun buildWaterBodiesForZone(zone: ZoneId): List<WaterBody> {
        val cx = zone.centerX
        val cz = zone.centerZ
        return when (zone.biomeFamily) {
            BiomeFamily.COAST -> listOf(
                WaterBody("${zone.name}_bay", zone, cx, cz - 52f, 75f, 24f, surfaceY = 0.04f, isPuddle = false)
            )
            BiomeFamily.FOREST, BiomeFamily.VILLAGE -> listOf(
                WaterBody("${zone.name}_lake", zone, cx + 30f, cz + 26f, 16f, 11f, surfaceY = 0.04f, isPuddle = false),
                WaterBody("${zone.name}_puddle", zone, cx - 5f, cz + 14f, 4.5f, 3.0f, surfaceY = 0.025f, isPuddle = true)
            )
            BiomeFamily.DESERT -> listOf(
                WaterBody("${zone.name}_oasis", zone, cx + 26f, cz + 24f, 10.5f, 7.5f, surfaceY = 0.04f, isPuddle = false)
            )
            BiomeFamily.MOUNTAIN, BiomeFamily.SNOW -> listOf(
                WaterBody("${zone.name}_pond", zone, cx - 28f, cz + 28f, 13f, 8.5f, surfaceY = 0.04f, isPuddle = false)
            )
            else -> listOf(
                // Realistic wet rain puddles along main asphalt avenues
                WaterBody("${zone.name}_puddle1", zone, cx - 3.6f, cz + 6.5f, 3.2f, 1.9f, surfaceY = 0.025f, isPuddle = true),
                WaterBody("${zone.name}_puddle2", zone, cx + 4.0f, cz - 5.5f, 2.8f, 2.3f, surfaceY = 0.025f, isPuddle = true),
                WaterBody("${zone.name}_puddle3", zone, cx - 10.5f, cz - 1.5f, 2.6f, 1.6f, surfaceY = 0.025f, isPuddle = true)
            )
        }
    }

    /** Builds pre-tessellated water mesh quads for a zone with smooth UV scaling for dual normal ripples. */
    fun buildWaterMesh(zone: ZoneId): SimpleMesh {
        val bodies = waterBodiesFor(zone)
        if (bodies.isEmpty()) return PrimitiveMeshes.emptyMesh
        val mb = MeshBuilder(1024)
        for (wb in bodies) {
            val (r, g, b) = when {
                wb.isPuddle -> Triple(0.24f, 0.34f, 0.44f)
                zone.biomeFamily == BiomeFamily.DESERT -> Triple(0.14f, 0.56f, 0.62f)
                zone.biomeFamily == BiomeFamily.COAST -> Triple(0.10f, 0.42f, 0.64f)
                else -> Triple(0.12f, 0.44f, 0.56f)
            }
            val nx = if (wb.isPuddle) 2 else 6
            val nz = if (wb.isPuddle) 2 else 6
            val x0 = wb.centerX - wb.halfW
            val z0 = wb.centerZ - wb.halfD
            val stepX = (wb.halfW * 2f) / nx
            val stepZ = (wb.halfD * 2f) / nz
            for (ix in 0 until nx) {
                for (iz in 0 until nz) {
                    val ax = x0 + ix * stepX
                    val bx = ax + stepX
                    val az = z0 + iz * stepZ
                    val bz = az + stepZ
                    val u0 = ax * 0.22f
                    val u1 = bx * 0.22f
                    val v0 = az * 0.22f
                    val v1 = bz * 0.22f
                    mb.addQuad(
                        ax, wb.surfaceY, bz, u0, v1,
                        bx, wb.surfaceY, bz, u1, v1,
                        bx, wb.surfaceY, az, u1, v0,
                        ax, wb.surfaceY, az, u0, v0,
                        0f, 1f, 0f,
                        r, g, b
                    )
                }
            }
        }
        return mb.build()
    }

    /** Star dome mesh (tiny bright quads distributed across upper hemisphere, rendered only at dusk/night). */
    val starFieldMesh: SimpleMesh by lazy {
        val mb = MeshBuilder(2048)
        val count = 110
        for (i in 0 until count) {
            val h1 = ((i * 73856093) xor 19349663) and 0xFFFF
            val h2 = ((i * 83492791) xor 297121507) and 0xFFFF
            val az = (h1 / 65535f) * PI.toFloat() * 2f
            val el = 0.20f + (h2 / 65535f) * 1.18f
            val dist = 195f
            val sx = cos(az) * cos(el) * dist
            val sy = sin(el) * dist
            val sz = sin(az) * cos(el) * dist
            val szStar = 0.34f + (i % 4) * 0.16f
            val warm = if (i % 5 == 0) 0.94f else 1.0f
            val cool = if (i % 7 == 0) 0.88f else 1.0f
            mb.addEllipsoid(sx, sy, sz, szStar, szStar, szStar, 2, 4, warm, 0.96f, cool)
        }
        mb.build()
    }
}
