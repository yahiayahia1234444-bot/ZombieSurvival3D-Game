package com.example.engine

import kotlin.math.max
import kotlin.math.min

/**
 * Pure-JVM mirror of the GLSL fragment shader PBR detail-modulation & lighting math used in
 * [ZombieGlRenderer]. Keeps runtime GPU shading and automated unit-test luminance audits 100%
 * identical so double-darkening black-character regressions can never slip back in.
 */
object PbrShadingMath {
    const val DETAIL_STRENGTH_SKIN = 0.20f
    const val DETAIL_STRENGTH_CHARACTER = 0.42f
    const val DETAIL_STRENGTH_WEAPON = 0.48f
    const val DETAIL_STRENGTH_WORLD = 0.65f
    const val NORMAL_MAP_STRENGTH = 0.42f
    const val NORMAL_MAP_STRENGTH_HIGH = 0.56f
    const val MIN_SAFE_AVG_LUM = 0.20f

    fun luminance(r: Float, g: Float, b: Float): Float =
        0.299f * r + 0.587f * g + 0.114f * b

    fun modulateAlbedo(
        vertexR: Float,
        vertexG: Float,
        vertexB: Float,
        tintR: Float,
        tintG: Float,
        tintB: Float,
        texR: Float,
        texG: Float,
        texB: Float,
        texAvgLum: Float,
        detailMode: Boolean,
        detailStrength: Float
    ): FloatArray {
        val dr: Float
        val dg: Float
        val db: Float
        if (detailMode) {
            val safeLum = max(texAvgLum, MIN_SAFE_AVG_LUM)
            val s = detailStrength.coerceIn(0f, 1f)
            val nr = (texR / safeLum).coerceIn(0.58f, 1.48f)
            val ng = (texG / safeLum).coerceIn(0.58f, 1.48f)
            val nb = (texB / safeLum).coerceIn(0.58f, 1.48f)
            dr = 1f + (nr - 1f) * s
            dg = 1f + (ng - 1f) * s
            db = 1f + (nb - 1f) * s
        } else {
            dr = texR
            dg = texG
            db = texB
        }
        return floatArrayOf(
            (vertexR * tintR * dr).coerceIn(0f, 2f),
            (vertexG * tintG * dg).coerceIn(0f, 2f),
            (vertexB * tintB * db).coerceIn(0f, 2f)
        )
    }

    fun shadeLitPixel(
        baseRgb: FloatArray,
        normalY: Float,
        nDotL: Float,
        lightR: Float,
        lightG: Float,
        lightB: Float,
        rimTerm: Float = 0.04f,
        aoStrength: Float = 1f
    ): FloatArray {
        val wrap = max((nDotL + 0.44f) / 1.44f, 0f)
        val hemi = 0.52f + 0.28f * normalY.coerceIn(-1f, 1f)
        val giBounce = max(-normalY, 0f) * 0.14f * aoStrength.coerceIn(0.35f, 1f)
        val lr = hemi + wrap * 0.92f * lightR + giBounce * lightR
        val lg = hemi + wrap * 0.92f * lightG + giBounce * lightG
        val lb = hemi + wrap * 0.92f * lightB + giBounce * lightB
        return floatArrayOf(
            min(baseRgb[0] * lr + rimTerm, 1f),
            min(baseRgb[1] * lg + rimTerm, 1f),
            min(baseRgb[2] * lb + rimTerm, 1f)
        )
    }
}
