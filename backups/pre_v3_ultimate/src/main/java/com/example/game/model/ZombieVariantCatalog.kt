package com.example.game.model

import androidx.annotation.Keep
import kotlin.math.abs

/**
 * 300 distinct zombie gameplay/visual variants built atop the 11 articulated 3D zombie rigs & AI behaviors.
 * Each variant carries its own unique ID, localized AR/EN name, biome/chapter affinity, RGB color tint,
 * emissive glow color, scale multiplier, and combat stat multipliers (HP, speed, damage).
 */
@Keep
enum class ZombieAttachmentStyle {
    NONE,
    SHOULDER_PAULDRONS,
    SPINE_SPIKES,
    HORNS,
    TOXIC_TANK,
    ENERGY_CORE,
    CREST,
    HAZARD_PACK,
    FLAME_SAC,
    MUTANT_CRYSTALS
}

@Keep
data class ZombieVariantSpec(
    val id: String,
    val index: Int,
    val baseType: ZombieType,
    val chapter: Int,
    val nameAr: String,
    val nameEn: String,
    val tintR: Float,
    val tintG: Float,
    val tintB: Float,
    val glowR: Float,
    val glowG: Float,
    val glowB: Float,
    val scaleMul: Float,
    val hpMul: Float,
    val speedMul: Float,
    val damageMul: Float,
    val attachmentStyle: ZombieAttachmentStyle = ZombieAttachmentStyle.NONE
)

object ZombieVariantCatalog {
    const val TOTAL_VARIANTS = 350

    private val prefixes = listOf(
        Triple("متعفن", "Rotting", floatArrayOf(0.86f, 0.90f, 0.78f)),
        Triple("مشعّ", "Irradiated", floatArrayOf(0.72f, 1.08f, 0.64f)),
        Triple("محترق", "Charred", floatArrayOf(0.68f, 0.62f, 0.58f)),
        Triple("متجمد", "Frostbitten", floatArrayOf(0.74f, 0.96f, 1.14f)),
        Triple("رملي", "Dune-Scarred", floatArrayOf(1.06f, 0.92f, 0.70f)),
        Triple("سام", "Venomous", floatArrayOf(0.76f, 1.04f, 0.56f)),
        Triple("فولاذي", "Ironclad", floatArrayOf(0.78f, 0.84f, 0.92f)),
        Triple("قرمزي", "Crimson", floatArrayOf(1.12f, 0.66f, 0.66f)),
        Triple("ليلي", "Nocturnal", floatArrayOf(0.68f, 0.72f, 0.96f)),
        Triple("طفيلي", "Parasitic", floatArrayOf(0.96f, 0.72f, 1.04f))
    )

    private val suffixes = listOf(
        Pair("الشوارع", "Street"),
        Pair("المختبر", "Lab"),
        Pair("الثكنة", "Barracks"),
        Pair("المستشفى", "Clinic"),
        Pair("المصنع", "Foundry"),
        Pair("القرية", "Village"),
        Pair("الصحراء", "Wasteland"),
        Pair("الميناء", "Harbor"),
        Pair("الجبل", "Highland"),
        Pair("الظل", "Abyss"),
        Pair("الجليد", "Tundra"),
        Pair("النار", "Ember"),
        Pair("الغبار", "Ash"),
        Pair("العاصفة", "Storm"),
        Pair("السموم", "Blight"),
        Pair("الصدأ", "Rust"),
        Pair("الأطلال", "Ruins"),
        Pair("المقبرة", "Crypt"),
        Pair("المجاري", "Sewer"),
        Pair("النفق", "Metro"),
        Pair("القمة", "Summit"),
        Pair("الساحل", "Coast"),
        Pair("الوادي", "Canyon"),
        Pair("القاعدة", "Bunker"),
        Pair("الحصار", "Siege"),
        Pair("الوباء", "Plague"),
        Pair("العظم", "Bone"),
        Pair("الحديد", "Steel"),
        Pair("الدم", "Blood"),
        Pair("النواة", "Core")
    )

    private val baseTypesOrdered = listOf(
        ZombieType.NORMAL,
        ZombieType.FAST,
        ZombieType.STRONG,
        ZombieType.EXPLOSIVE,
        ZombieType.BIOME,
        ZombieType.HAZARD,
        ZombieType.ARMORED,
        ZombieType.MUTANT,
        ZombieType.RANGED,
        ZombieType.GIANT,
        ZombieType.HAZMAT_RUNNER,
        ZombieType.BOSS,
        ZombieType.COLOSSUS_BOSS
    )

    val all: List<ZombieVariantSpec> = List(TOTAL_VARIANTS) { i ->
        val pIdx = (i / 35) % prefixes.size
        val sIdx = i % suffixes.size
        val prefix = prefixes[pIdx]
        val suffix = suffixes[sIdx]
        val baseType = if (i < 336) {
            baseTypesOrdered[i % 11]    // spread across all 11 non-boss rigs (incl. HAZMAT_RUNNER)
        } else if (i < 344) {
            ZombieType.BOSS             // 8 distinct Chapter Boss variants
        } else {
            ZombieType.COLOSSUS_BOSS    // 6 distinct Colossus Apex Boss variants
        }
        val chapter = (i % 8) + 1
        val hueShift = ((i * 19) % 21 - 10) * 0.012f
        val tintR = (prefix.third[0] + hueShift).coerceIn(0.45f, 1.25f)
        val tintG = (prefix.third[1] - hueShift * 0.6f).coerceIn(0.45f, 1.25f)
        val tintB = (prefix.third[2] + (if (i % 3 == 0) 0.08f else -0.05f)).coerceIn(0.45f, 1.25f)

        val glowBase = when (baseType) {
            ZombieType.EXPLOSIVE -> floatArrayOf(1.0f, 0.44f, 0.10f)
            ZombieType.HAZARD, ZombieType.HAZMAT_RUNNER -> floatArrayOf(0.28f, 0.96f, 0.34f)
            ZombieType.MUTANT -> floatArrayOf(0.68f, 0.28f, 0.98f)
            ZombieType.RANGED -> floatArrayOf(0.22f, 0.92f, 0.98f)
            ZombieType.BOSS, ZombieType.COLOSSUS_BOSS -> floatArrayOf(0.98f, 0.22f, 0.24f)
            else -> floatArrayOf(tintR, tintG, tintB)
        }

        val scaleMul = if (baseType == ZombieType.COLOSSUS_BOSS) {
            (1.25f + (i % 3) * 0.08f)
        } else {
            (0.90f + ((i * 7) % 19) * 0.013f).coerceIn(0.88f, 1.18f)
        }
        val hpMul = if (baseType == ZombieType.COLOSSUS_BOSS) {
            (2.2f + (chapter - 1) * 0.15f)
        } else {
            (0.88f + ((i * 11) % 23) * 0.025f + (chapter - 1) * 0.04f).coerceIn(0.85f, 1.75f)
        }
        val speedMul = if (baseType == ZombieType.HAZMAT_RUNNER) {
            (1.28f + (i % 4) * 0.05f)
        } else {
            (0.88f + ((i * 13) % 17) * 0.018f).coerceIn(0.85f, 1.22f)
        }
        val damageMul = if (baseType == ZombieType.COLOSSUS_BOSS) {
            (1.65f + (i % 3) * 0.12f)
        } else {
            (0.90f + ((i * 5) % 15) * 0.024f).coerceIn(0.88f, 1.38f)
        }

        val allStyles = ZombieAttachmentStyle.entries
        val attachmentStyle = when (baseType) {
            ZombieType.EXPLOSIVE -> ZombieAttachmentStyle.FLAME_SAC
            ZombieType.HAZARD, ZombieType.HAZMAT_RUNNER -> ZombieAttachmentStyle.TOXIC_TANK
            ZombieType.ARMORED -> ZombieAttachmentStyle.SHOULDER_PAULDRONS
            ZombieType.MUTANT -> ZombieAttachmentStyle.MUTANT_CRYSTALS
            ZombieType.RANGED -> ZombieAttachmentStyle.ENERGY_CORE
            ZombieType.BOSS, ZombieType.COLOSSUS_BOSS -> if (i % 2 == 0) ZombieAttachmentStyle.HORNS else ZombieAttachmentStyle.CREST
            else -> allStyles[(i * 7 + pIdx) % allStyles.size]
        }

        ZombieVariantSpec(
            id = "ZV_${(i + 1).toString().padStart(3, '0')}_${baseType.name}",
            index = i,
            baseType = baseType,
            chapter = chapter,
            nameAr = "${prefix.first} ${suffix.first} #${i + 1}",
            nameEn = "${prefix.second} ${suffix.second} #${i + 1}",
            tintR = tintR,
            tintG = tintG,
            tintB = tintB,
            glowR = glowBase[0],
            glowG = glowBase[1],
            glowB = glowBase[2],
            scaleMul = scaleMul,
            hpMul = hpMul,
            speedMul = speedMul,
            damageMul = damageMul,
            attachmentStyle = attachmentStyle
        )
    }

    private val byType: Map<ZombieType, List<ZombieVariantSpec>> = all.groupBy { it.baseType }
    private val byId: Map<String, ZombieVariantSpec> = all.associateBy { it.id }

    fun byId(id: String): ZombieVariantSpec? = byId[id]

    fun pickForSpawn(type: ZombieType, stageNumber: Int, seed: Int): ZombieVariantSpec {
        val pool = byType[type] ?: all
        val chapter = ((stageNumber - 1) / 50) + 1
        val chapterPool = pool.filter { it.chapter == chapter }.ifEmpty { pool }
        val idx = abs(seed * 31 + stageNumber * 7) % chapterPool.size
        return chapterPool[idx]
    }
}
