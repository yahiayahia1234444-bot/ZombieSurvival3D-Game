package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.game.model.CharacterPreset
import com.example.game.model.ZombieType

/**
 * Dedicated human bust portrait rendered natively via Jetpack Compose Canvas
 * for all 6 survivors (3 Male + 3 Female). Strictly separates human characters
 * from equipment icons and uses zero embedded reference collage images.
 */
@Composable
fun CharacterAvatarBadge(
    preset: CharacterPreset,
    contentDesc: String,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 10.dp,
    borderColor: Color = Color.Transparent,
    borderWidth: Dp = 0.dp
) {
    val bgTop = Color(preset.outfitColorHex).copy(alpha = 0.72f)
    val bgBot = Color(0xFF0E1419)
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .clip(shape)
            .background(Brush.verticalGradient(listOf(bgTop, bgBot)))
            .then(
                if (borderWidth > 0.dp) Modifier.border(borderWidth, borderColor, shape)
                else Modifier
            )
            .semantics { contentDescription = contentDesc }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawSurvivorBust(preset)
        }
    }
}

private fun DrawScope.drawSurvivorBust(preset: CharacterPreset) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f

    // Subtle studio rim glow behind shoulders
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0x55FFFFFF), Color.Transparent),
            center = Offset(cx, h * 0.36f),
            radius = w * 0.52f
        ),
        radius = w * 0.52f,
        center = Offset(cx, h * 0.36f)
    )

    val skin = when (preset) {
        CharacterPreset.FARES_TACTICAL -> Color(0xFFD6A888)
        CharacterPreset.KAREEM_SWAT -> Color(0xFFC79572)
        CharacterPreset.OMAR_SCOUT -> Color(0xFFD1A081)
        CharacterPreset.TARIQ_MEDIC -> Color(0xFFD8AB8C)
        CharacterPreset.YOUSSEF_ENGINEER -> Color(0xFFC6916E)
        CharacterPreset.RAMI_SNIPER -> Color(0xFFCD9B7A)
        CharacterPreset.ZAYD_HEAVY -> Color(0xFFC08A68)
        CharacterPreset.HASSAN_DESERT -> Color(0xFFC28E6C)
        CharacterPreset.SALMA_SURVIVOR -> Color(0xFFE7BEA2)
        CharacterPreset.NADA_RECON -> Color(0xFFD9A98A)
        CharacterPreset.CYBER_VANGUARD -> Color(0xFFE9C4AC)
        CharacterPreset.AMIRA_SCIENTIST -> Color(0xFFE2B89A)
        CharacterPreset.RIMA_WINTER -> Color(0xFFECC9B2)
        CharacterPreset.DANA_SHADOW -> Color(0xFFDFB5A0)
        CharacterPreset.YASMIN_CAPTAIN -> Color(0xFFE2B494)
        CharacterPreset.BILAL_PILOT -> Color(0xFFD2A180)
        CharacterPreset.FARAH_BIOCHEM -> Color(0xFFE4BC9F)
        CharacterPreset.ADEL_BREACHER -> Color(0xFFC48F6C)
        CharacterPreset.NOUR_SHARPSHOOTER -> Color(0xFFE2B595)
        CharacterPreset.SAMI_HAZMAT -> Color(0xFFD4A280)
    }
    val skinShade = skin.copy(red = (skin.red * 0.82f), green = (skin.green * 0.80f), blue = (skin.blue * 0.80f))

    // Back hair layer for females
    when (preset) {
        CharacterPreset.SALMA_SURVIVOR -> {
            // Wavy shoulder-length brown hair
            drawOval(
                color = Color(0xFF6B4C35),
                topLeft = Offset(cx - w * 0.25f, h * 0.14f),
                size = Size(w * 0.50f, h * 0.44f)
            )
        }
        CharacterPreset.NADA_RECON -> {
            // Dark ponytail off to the side
            drawOval(
                color = Color(0xFF1F2126),
                topLeft = Offset(cx + w * 0.11f, h * 0.26f),
                size = Size(w * 0.17f, h * 0.29f)
            )
        }
        CharacterPreset.CYBER_VANGUARD -> {
            // High magenta-pink ponytail accent (Layla)
            drawOval(
                color = Color(0xFFE1368E),
                topLeft = Offset(cx + w * 0.12f, h * 0.16f),
                size = Size(w * 0.18f, h * 0.34f)
            )
            drawOval(
                color = Color(0xFF17161C),
                topLeft = Offset(cx - w * 0.23f, h * 0.16f),
                size = Size(w * 0.46f, h * 0.36f)
            )
        }
        else -> Unit
    }

    // Shoulders & Tactical Jacket Torso
    val isFemale = preset.gender.name == "GIRL"
    val shoulderW = if (isFemale) w * 0.72f else w * 0.84f
    val jacketColor = when (preset) {
        CharacterPreset.FARES_TACTICAL -> Color(0xFF474E56)
        CharacterPreset.KAREEM_SWAT -> Color(0xFF212B36)
        CharacterPreset.OMAR_SCOUT -> Color(0xFF1C1E23)
        CharacterPreset.TARIQ_MEDIC -> Color(0xFFD5DEE5)
        CharacterPreset.YOUSSEF_ENGINEER -> Color(0xFFB36C29)
        CharacterPreset.RAMI_SNIPER -> Color(0xFF8C7352)
        CharacterPreset.ZAYD_HEAVY -> Color(0xFF34404C)
        CharacterPreset.HASSAN_DESERT -> Color(0xFF7D4B32)
        CharacterPreset.SALMA_SURVIVOR -> Color(0xFF565E47)
        CharacterPreset.NADA_RECON -> Color(0xFF3E4B39)
        CharacterPreset.CYBER_VANGUARD -> Color(0xFF1F1D28)
        CharacterPreset.AMIRA_SCIENTIST -> Color(0xFF287D7B)
        CharacterPreset.RIMA_WINTER -> Color(0xFFD4E2EE)
        CharacterPreset.DANA_SHADOW -> Color(0xFF22182E)
        CharacterPreset.YASMIN_CAPTAIN -> Color(0xFF7A2632)
        CharacterPreset.BILAL_PILOT -> Color(0xFF4D6147)
        CharacterPreset.FARAH_BIOCHEM -> Color(0xFFB3C7D1)
        CharacterPreset.ADEL_BREACHER -> Color(0xFF2E3338)
        CharacterPreset.NOUR_SHARPSHOOTER -> Color(0xFF9E8561)
        CharacterPreset.SAMI_HAZMAT -> Color(0xFFD6B824)
    }
    val shoulders = Path().apply {
        moveTo(cx - shoulderW * 0.5f, h * 1.04f)
        cubicTo(
            cx - shoulderW * 0.49f, h * 0.66f,
            cx - shoulderW * 0.24f, h * 0.58f,
            cx - w * 0.08f, h * 0.57f
        )
        lineTo(cx + w * 0.08f, h * 0.57f)
        cubicTo(
            cx + shoulderW * 0.24f, h * 0.58f,
            cx + shoulderW * 0.49f, h * 0.66f,
            cx + shoulderW * 0.5f, h * 1.04f
        )
        close()
    }
    drawPath(shoulders, color = jacketColor)

    // Preset-specific chest gear / collar details
    when (preset) {
        CharacterPreset.FARES_TACTICAL -> {
            // Tan tactical plate carrier + shoulder straps + 3 chest mag pouches
            drawRect(Color(0xFF8C7759), Offset(cx - w * 0.22f, h * 0.65f), Size(w * 0.44f, h * 0.35f))
            drawRect(Color(0xFF6B583F), Offset(cx - w * 0.19f, h * 0.60f), Size(w * 0.08f, h * 0.12f))
            drawRect(Color(0xFF6B583F), Offset(cx + w * 0.11f, h * 0.60f), Size(w * 0.08f, h * 0.12f))
            for (i in -1..1) {
                drawRoundRect(
                    Color(0xFFA08866),
                    Offset(cx + i * w * 0.12f - w * 0.045f, h * 0.77f),
                    Size(w * 0.09f, h * 0.16f),
                    CornerRadius(2.dp.toPx())
                )
            }
        }
        CharacterPreset.KAREEM_SWAT -> {
            // Heavy SWAT ballistic vest + cyan shoulder patch
            drawRoundRect(
                Color(0xFF13181F),
                Offset(cx - w * 0.25f, h * 0.64f),
                Size(w * 0.50f, h * 0.38f),
                CornerRadius(4.dp.toPx())
            )
            drawRect(Color(0xFF3498DB), Offset(cx - w * 0.20f, h * 0.70f), Size(w * 0.40f, h * 0.04f))
            drawRoundRect(
                Color(0xFF283442),
                Offset(cx - w * 0.17f, h * 0.79f),
                Size(w * 0.34f, h * 0.14f),
                CornerRadius(2.dp.toPx())
            )
        }
        CharacterPreset.OMAR_SCOUT -> {
            // Crimson jacket stripes + diagonal katana/blade hilt over back shoulder
            drawLine(
                color = Color(0xFF7D8591),
                start = Offset(cx + w * 0.21f, h * 0.60f),
                end = Offset(cx + w * 0.36f, h * 0.28f),
                strokeWidth = w * 0.045f
            )
            drawLine(
                color = Color(0xFFCC2B37),
                start = Offset(cx - w * 0.18f, h * 0.66f),
                end = Offset(cx - w * 0.10f, h * 0.99f),
                strokeWidth = w * 0.045f
            )
            drawLine(
                color = Color(0xFFCC2B37),
                start = Offset(cx + w * 0.18f, h * 0.66f),
                end = Offset(cx + w * 0.10f, h * 0.99f),
                strokeWidth = w * 0.045f
            )
        }
        CharacterPreset.SALMA_SURVIVOR -> {
            // Fur-lined bomber collar + green diagonal bandolier strap
            drawOval(Color(0xFFBAB6AC), Offset(cx - w * 0.23f, h * 0.54f), Size(w * 0.46f, h * 0.15f))
            drawLine(
                color = Color(0xFF6B7D48),
                start = Offset(cx - w * 0.19f, h * 0.63f),
                end = Offset(cx + w * 0.22f, h * 0.98f),
                strokeWidth = w * 0.07f
            )
            drawRect(Color(0xFFECEAE2), Offset(cx - w * 0.08f, h * 0.61f), Size(w * 0.16f, h * 0.38f))
        }
        CharacterPreset.NADA_RECON -> {
            // Green assault vest + olive shoulder straps
            drawRoundRect(
                Color(0xFF2B3529),
                Offset(cx - w * 0.20f, h * 0.64f),
                Size(w * 0.40f, h * 0.36f),
                CornerRadius(3.dp.toPx())
            )
            drawRect(Color(0xFF6B8A56), Offset(cx - w * 0.14f, h * 0.72f), Size(w * 0.28f, h * 0.05f))
            drawRect(Color(0xFF8C7759), Offset(cx - w * 0.15f, h * 0.82f), Size(w * 0.11f, h * 0.11f))
            drawRect(Color(0xFF8C7759), Offset(cx + w * 0.04f, h * 0.82f), Size(w * 0.11f, h * 0.11f))
        }
        CharacterPreset.CYBER_VANGUARD -> {
            // Cropped jacket with glowing magenta accents + comms headset around neck
            drawLine(
                color = Color(0xFFE1368E),
                start = Offset(cx - w * 0.16f, h * 0.66f),
                end = Offset(cx - w * 0.07f, h * 0.98f),
                strokeWidth = w * 0.045f
            )
            drawLine(
                color = Color(0xFFE1368E),
                start = Offset(cx + w * 0.16f, h * 0.66f),
                end = Offset(cx + w * 0.07f, h * 0.98f),
                strokeWidth = w * 0.045f
            )
            drawArc(
                color = Color(0xFF474C5A),
                startAngle = 20f,
                sweepAngle = 140f,
                useCenter = false,
                topLeft = Offset(cx - w * 0.17f, h * 0.50f),
                size = Size(w * 0.34f, h * 0.18f),
                style = Stroke(width = w * 0.04f)
            )
            drawCircle(Color(0xFFE1368E), radius = w * 0.035f, center = Offset(cx - w * 0.16f, h * 0.62f))
            drawCircle(Color(0xFFE1368E), radius = w * 0.035f, center = Offset(cx + w * 0.16f, h * 0.62f))
        }
        else -> {
            val accent = when (preset) {
                CharacterPreset.TARIQ_MEDIC -> Color(0xFFDC2626)
                CharacterPreset.YOUSSEF_ENGINEER -> Color(0xFFF5B722)
                CharacterPreset.RAMI_SNIPER -> Color(0xFF47A37A)
                CharacterPreset.ZAYD_HEAVY -> Color(0xFFF2851E)
                CharacterPreset.HASSAN_DESERT -> Color(0xFFE04238)
                CharacterPreset.AMIRA_SCIENTIST -> Color(0xFF2EEBD6)
                CharacterPreset.RIMA_WINTER -> Color(0xFF38D6FA)
                CharacterPreset.DANA_SHADOW -> Color(0xFFBC3DFC)
                else -> Color(0xFFEBC23D)
            }
            drawRoundRect(
                Color(0xFF1A2026).copy(alpha = 0.85f),
                Offset(cx - w * 0.22f, h * 0.65f),
                Size(w * 0.44f, h * 0.36f),
                CornerRadius(3.dp.toPx())
            )
            drawRect(accent, Offset(cx - w * 0.17f, h * 0.72f), Size(w * 0.34f, h * 0.055f))
            if (preset == CharacterPreset.TARIQ_MEDIC) {
                drawRect(accent, Offset(cx - w * 0.03f, h * 0.66f), Size(w * 0.06f, h * 0.18f))
            }
        }
    }

    // Neck
    drawRect(
        color = skinShade,
        topLeft = Offset(cx - w * 0.085f, h * 0.49f),
        size = Size(w * 0.17f, h * 0.14f)
    )

    // Head
    val headW = if (isFemale) w * 0.33f else w * 0.35f
    val headH = if (isFemale) h * 0.35f else h * 0.36f
    val headTop = h * 0.19f
    drawOval(
        color = skin,
        topLeft = Offset(cx - headW * 0.5f, headTop),
        size = Size(headW, headH)
    )

    // Eyes & eyebrows
    val eyeY = headTop + headH * 0.48f
    val eyeOff = headW * 0.22f
    if (preset == CharacterPreset.KAREEM_SWAT) {
        // Blue-tinted ballistic visor over eyes
        drawRoundRect(
            color = Color(0xFF1E88E5),
            topLeft = Offset(cx - headW * 0.45f, eyeY - h * 0.045f),
            size = Size(headW * 0.90f, h * 0.095f),
            cornerRadius = CornerRadius(3.dp.toPx())
        )
        drawLine(
            color = Color(0xAA90CAF9),
            start = Offset(cx - headW * 0.36f, eyeY - h * 0.025f),
            end = Offset(cx + headW * 0.18f, eyeY - h * 0.025f),
            strokeWidth = 1.5.dp.toPx()
        )
    } else {
        drawCircle(Color(0xFF1B1D20), radius = w * 0.022f, center = Offset(cx - eyeOff, eyeY))
        drawCircle(Color(0xFF1B1D20), radius = w * 0.022f, center = Offset(cx + eyeOff, eyeY))
        drawLine(
            Color(0xFF2B221C),
            Offset(cx - eyeOff - w * 0.032f, eyeY - h * 0.042f),
            Offset(cx - eyeOff + w * 0.032f, eyeY - h * 0.036f),
            strokeWidth = w * 0.018f
        )
        drawLine(
            Color(0xFF2B221C),
            Offset(cx + eyeOff - w * 0.032f, eyeY - h * 0.036f),
            Offset(cx + eyeOff + w * 0.032f, eyeY - h * 0.042f),
            strokeWidth = w * 0.018f
        )
    }

    // Mouth / tactical skull mask
    if (preset == CharacterPreset.OMAR_SCOUT) {
        val maskPath = Path().apply {
            moveTo(cx - headW * 0.46f, eyeY + h * 0.05f)
            lineTo(cx + headW * 0.46f, eyeY + h * 0.05f)
            lineTo(cx + headW * 0.34f, headTop + headH * 1.02f)
            lineTo(cx - headW * 0.34f, headTop + headH * 1.02f)
            close()
        }
        drawPath(maskPath, color = Color(0xFF141519))
        // White skull teeth bars
        for (i in -2..2) {
            drawRect(
                color = Color(0xFFDCDDE0),
                topLeft = Offset(cx + i * w * 0.036f - w * 0.01f, eyeY + h * 0.11f),
                size = Size(w * 0.02f, h * 0.055f)
            )
        }
    } else {
        drawLine(
            color = if (isFemale) Color(0xFFB56A6A) else Color(0xFF8C5D4A),
            start = Offset(cx - w * 0.045f, headTop + headH * 0.78f),
            end = Offset(cx + w * 0.045f, headTop + headH * 0.78f),
            strokeWidth = w * 0.016f
        )
    }

    // Headgear & Front Hair
    when (preset) {
        CharacterPreset.FARES_TACTICAL -> {
            // Knit dark beanie
            drawArc(
                color = Color(0xFF212429),
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = Offset(cx - headW * 0.54f, h * 0.12f),
                size = Size(headW * 1.08f, h * 0.27f)
            )
            drawRoundRect(
                Color(0xFF181A1E),
                Offset(cx - headW * 0.56f, h * 0.24f),
                Size(headW * 1.12f, h * 0.075f),
                CornerRadius(3.dp.toPx())
            )
        }
        CharacterPreset.KAREEM_SWAT -> {
            // Ballistic helmet dome
            drawArc(
                color = Color(0xFF26323D),
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = Offset(cx - headW * 0.60f, h * 0.10f),
                size = Size(headW * 1.20f, h * 0.34f)
            )
            drawRect(Color(0xFF182028), Offset(cx - headW * 0.58f, h * 0.26f), Size(headW * 1.16f, h * 0.05f))
        }
        CharacterPreset.OMAR_SCOUT -> {
            // Swept-back dark hair
            drawArc(
                color = Color(0xFF17181C),
                startAngle = 175f,
                sweepAngle = 190f,
                useCenter = true,
                topLeft = Offset(cx - headW * 0.54f, h * 0.12f),
                size = Size(headW * 1.08f, h * 0.26f)
            )
        }
        CharacterPreset.SALMA_SURVIVOR -> {
            // Wavy parted brown bangs
            drawArc(
                color = Color(0xFF7D5A3F),
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = Offset(cx - headW * 0.58f, h * 0.13f),
                size = Size(headW * 1.16f, h * 0.26f)
            )
        }
        CharacterPreset.NADA_RECON -> {
            // Tactical baseball cap + goggles resting on brim
            drawArc(
                color = Color(0xFF3E4D36),
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = Offset(cx - headW * 0.56f, h * 0.12f),
                size = Size(headW * 1.12f, h * 0.26f)
            )
            drawRoundRect(
                Color(0xFF283223),
                Offset(cx - headW * 0.58f, h * 0.25f),
                Size(headW * 1.16f, h * 0.055f),
                CornerRadius(2.dp.toPx())
            )
            drawCircle(Color(0xFF78909C), radius = w * 0.055f, center = Offset(cx - headW * 0.22f, h * 0.24f))
            drawCircle(Color(0xFF78909C), radius = w * 0.055f, center = Offset(cx + headW * 0.22f, h * 0.24f))
        }
        CharacterPreset.CYBER_VANGUARD -> {
            // Sleek dark bangs with magenta streak
            drawArc(
                color = Color(0xFF1A1821),
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = Offset(cx - headW * 0.56f, h * 0.13f),
                size = Size(headW * 1.12f, h * 0.25f)
            )
            drawLine(
                color = Color(0xFFE1368E),
                start = Offset(cx - headW * 0.25f, h * 0.21f),
                end = Offset(cx - headW * 0.36f, h * 0.37f),
                strokeWidth = w * 0.04f
            )
        }
        else -> {
            val helmColor = when (preset) {
                CharacterPreset.TARIQ_MEDIC -> Color(0xFF263038)
                CharacterPreset.YOUSSEF_ENGINEER -> Color(0xFFE09A19)
                CharacterPreset.RAMI_SNIPER -> Color(0xFF6B5B40)
                CharacterPreset.ZAYD_HEAVY -> Color(0xFF20262D)
                CharacterPreset.HASSAN_DESERT -> Color(0xFFCBB89D)
                CharacterPreset.AMIRA_SCIENTIST -> Color(0xFF2B2018)
                CharacterPreset.RIMA_WINTER -> Color(0xFFB3C7D9)
                CharacterPreset.DANA_SHADOW -> Color(0xFF1F162A)
                else -> Color(0xFF8C1D2E)
            }
            val accentColor = when (preset) {
                CharacterPreset.TARIQ_MEDIC -> Color(0xFFDC2626)
                CharacterPreset.YOUSSEF_ENGINEER -> Color(0xFFF5C542)
                CharacterPreset.RAMI_SNIPER -> Color(0xFF47A37A)
                CharacterPreset.ZAYD_HEAVY -> Color(0xFFF2851E)
                CharacterPreset.HASSAN_DESERT -> Color(0xFFE04238)
                CharacterPreset.AMIRA_SCIENTIST -> Color(0xFF2EEBD6)
                CharacterPreset.RIMA_WINTER -> Color(0xFF38D6FA)
                CharacterPreset.DANA_SHADOW -> Color(0xFFBC3DFC)
                else -> Color(0xFFEBC23D)
            }
            drawArc(
                color = helmColor,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = Offset(cx - headW * 0.56f, h * 0.11f),
                size = Size(headW * 1.12f, h * 0.30f)
            )
            drawRoundRect(
                accentColor,
                Offset(cx - headW * 0.44f, h * 0.25f),
                Size(headW * 0.88f, h * 0.065f),
                CornerRadius(2.dp.toPx())
            )
        }
    }
}

/**
 * Color accent helper for the 11 zombie/boss types displayed in the live 3D viewer selector pills.
 */
fun zombieAccentColor(type: ZombieType): Color = when (type) {
    ZombieType.NORMAL -> Color(0xFF9AA38A)
    ZombieType.FAST -> Color(0xFF64B5F6)
    ZombieType.STRONG -> Color(0xFFD4A359)
    ZombieType.EXPLOSIVE -> Color(0xFFFF6D00)
    ZombieType.BIOME -> Color(0xFF66BB6A)
    ZombieType.HAZARD -> Color(0xFF9CCC65)
    ZombieType.ARMORED -> Color(0xFF90A4AE)
    ZombieType.MUTANT -> Color(0xFFAB47BC)
    ZombieType.RANGED -> Color(0xFF26C6DA)
    ZombieType.GIANT -> Color(0xFFFF8A65)
    ZombieType.BOSS -> Color(0xFFEF5350)
    ZombieType.HAZMAT_RUNNER -> Color(0xFFCDDC39)
    ZombieType.COLOSSUS_BOSS -> Color(0xFFD50000)
}
