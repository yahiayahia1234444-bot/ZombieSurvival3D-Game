package com.example.game.model

import androidx.annotation.Keep

/**
 * Ported directly from Unity's SurvivalStatsSystem.cs & QuestSystem.cs so the native Android APK
 * maintains full gameplay parity with the Unity project.
 */
@Keep
data class SurvivalVitalsState(
    val hunger: Float = 100f,
    val thirst: Float = 100f,
    val energy: Float = 100f,
    val stamina: Float = 100f,
    val foodRations: Int = 3,
    val waterBottles: Int = 3
) {
    val isWellFed: Boolean get() = hunger > 25f && thirst > 25f
    val canSprint: Boolean get() = stamina > 6f

    fun tick(
        deltaSeconds: Float,
        isSprinting: Boolean,
        isMoving: Boolean,
        generatorLevel: Int = 1
    ): SurvivalVitalsState {
        val dt = deltaSeconds.coerceIn(0f, 1f)
        val genBonus = 1f + (generatorLevel - 1).coerceAtLeast(0) * 0.1f
        val newHunger = (hunger - 0.09f * dt).coerceIn(0f, 100f)
        val newThirst = (thirst - 0.14f * dt).coerceIn(0f, 100f)
        val fed = newHunger > 25f && newThirst > 25f
        val targetEnergy = if (fed) 100f else 55f
        val newEnergy = when {
            energy < targetEnergy -> (energy + 2.5f * genBonus * dt).coerceAtMost(targetEnergy)
            energy > targetEnergy -> (energy - 1.5f * dt).coerceAtLeast(targetEnergy)
            else -> energy
        }
        val newStamina = if (isSprinting && isMoving) {
            (stamina - 18f * dt).coerceIn(0f, 100f)
        } else {
            val regen = 14f * (if (fed) 1f else 0.45f) * genBonus
            (stamina + regen * dt).coerceIn(0f, newEnergy)
        }
        return copy(hunger = newHunger, thirst = newThirst, energy = newEnergy, stamina = newStamina)
    }

    fun consumeFood(): SurvivalVitalsState? {
        if (foodRations <= 0) return null
        return copy(
            foodRations = foodRations - 1,
            hunger = (hunger + 38f).coerceAtMost(100f),
            energy = (energy + 18f).coerceAtMost(100f)
        )
    }

    fun consumeWater(): SurvivalVitalsState? {
        if (waterBottles <= 0) return null
        return copy(
            waterBottles = waterBottles - 1,
            thirst = (thirst + 44f).coerceAtMost(100f),
            stamina = (stamina + 25f).coerceAtMost(100f)
        )
    }
}

@Keep
data class StageQuestSpec(
    val questId: String,
    val titleAr: String,
    val titleEn: String,
    val titleFr: String,
    val isSideQuest: Boolean,
    val targetCount: Int,
    val currentCount: Int = 0,
    val rewardCash: Int,
    val rewardGems: Int = 0,
    val completed: Boolean = false,
    val rewardClaimed: Boolean = false
)

object StageQuestCatalog {
    fun buildForStage(stageNumber: Int, claimedQuestIds: Set<String> = emptySet()): List<StageQuestSpec> {
        val spec = CampaignCatalog.stage(stageNumber)
        val mainId = "MAIN_STG_$stageNumber"
        val sideId = "SIDE_CRATE_$stageNumber"
        val mainDone = claimedQuestIds.contains(mainId)
        val sideDone = claimedQuestIds.contains(sideId)
        val mainTarget = spec.targetCount.coerceAtLeast(4)
        return listOf(
            StageQuestSpec(
                questId = mainId,
                titleAr = if (spec.isBossStage) "اهزم زعيم المرحلة $stageNumber" else "اقضِ على $mainTarget زومبي",
                titleEn = if (spec.isBossStage) "Defeat Stage $stageNumber Boss" else "Eliminate $mainTarget Infected",
                titleFr = if (spec.isBossStage) "Vaincre le boss du niveau $stageNumber" else "Eliminer $mainTarget infectes",
                isSideQuest = false,
                targetCount = mainTarget,
                currentCount = if (mainDone) mainTarget else 0,
                rewardCash = spec.rewardCash,
                rewardGems = spec.rewardGems,
                completed = mainDone,
                rewardClaimed = mainDone
            ),
            StageQuestSpec(
                questId = sideId,
                titleAr = "افتح صندوق الإمدادات",
                titleEn = "Open Supply Crate",
                titleFr = "Ouvrir la caisse de ravitaillement",
                isSideQuest = true,
                targetCount = 1,
                currentCount = if (sideDone) 1 else 0,
                rewardCash = 35 + stageNumber * 4,
                rewardGems = 0,
                completed = sideDone,
                rewardClaimed = sideDone
            )
        )
    }

    /** Advances matching quests and returns (updatedList, cashEarnedOnce, gemsEarnedOnce, newlyCompletedIds). */
    fun advance(
        quests: List<StageQuestSpec>,
        isSideQuest: Boolean,
        delta: Int,
        alreadyClaimedIds: Set<String>
    ): QuestAdvanceResult {
        var cashEarned = 0
        var gemsEarned = 0
        val newlyClaimed = mutableListOf<String>()
        val updated = quests.map { q ->
            if (q.isSideQuest != isSideQuest || q.completed) {
                q
            } else {
                val next = (q.currentCount + delta).coerceAtMost(q.targetCount)
                val done = next >= q.targetCount
                var claimed = q.rewardClaimed
                if (done && !claimed && !alreadyClaimedIds.contains(q.questId)) {
                    claimed = true
                    cashEarned += q.rewardCash
                    gemsEarned += q.rewardGems
                    newlyClaimed.add(q.questId)
                }
                q.copy(currentCount = next, completed = done, rewardClaimed = claimed)
            }
        }
        return QuestAdvanceResult(updated, cashEarned, gemsEarned, newlyClaimed)
    }
}

@Keep
data class QuestAdvanceResult(
    val quests: List<StageQuestSpec>,
    val cashEarned: Int,
    val gemsEarned: Int,
    val newlyClaimedQuestIds: List<String>
)

/**
 * Full catalogue of the 21 bundled glTF 2.0 (.glb) 3D assets packaged inside app/src/main/assets/models/.
 */
object BundledGlbCatalog {
    fun modelPathForCharacter(preset: CharacterPreset): String = when (preset) {
        CharacterPreset.TARIQ_MEDIC, CharacterPreset.AMIRA_SCIENTIST, CharacterPreset.FARAH_BIOCHEM, CharacterPreset.SAMI_HAZMAT ->
            "models/survivor_medic_field.glb"
        CharacterPreset.RAMI_SNIPER, CharacterPreset.HASSAN_DESERT, CharacterPreset.NOUR_SHARPSHOOTER ->
            "models/survivor_desert_raider.glb"
        CharacterPreset.KAREEM_SWAT, CharacterPreset.ZAYD_HEAVY, CharacterPreset.ADEL_BREACHER ->
            "models/survivor_heavy_juggernaut.glb"
        else -> if (preset.gender == SurvivorGender.GIRL) {
            "models/survivor_female_ranger.glb"
        } else {
            "models/survivor_male_tactical.glb"
        }
    }

    fun modelPathForZombie(type: ZombieType): String = when (type) {
        ZombieType.COLOSSUS_BOSS -> "models/zombie_boss_colossus.glb"
        ZombieType.BOSS -> "models/zombie_boss_tyrant.glb"
        ZombieType.HAZMAT_RUNNER -> "models/zombie_hazmat_runner.glb"
        ZombieType.GIANT, ZombieType.STRONG -> "models/zombie_brute_giant.glb"
        ZombieType.ARMORED -> "models/zombie_armored_guard.glb"
        ZombieType.MUTANT, ZombieType.RANGED, ZombieType.HAZARD -> "models/zombie_spitter_mutant.glb"
        else -> "models/zombie_walker.glb"
    }

    fun modelPathForWeapon(weaponId: WeaponId): String = when {
        weaponId.name.contains("MINIGUN") || weaponId.name.contains("PKM") || weaponId.name.contains("M249") -> "models/wpn_minigun_heavy.glb"
        weaponId.name.contains("PLASMA") || weaponId.name.contains("CRYO") || weaponId.name.contains("TESLA") || weaponId.name.contains("RAILGUN") || weaponId.name.contains("FLAME") -> "models/wpn_plasma_rifle.glb"
        weaponId.name.contains("BAZOOKA") || weaponId.name.contains("LAUNCHER") -> "models/wpn_heavy_bazooka.glb"
        weaponId.name.contains("SNIPER") || weaponId.name.contains("AWM") || weaponId.name.contains("KAR98") || weaponId.name.contains("DRAGUNOV") || weaponId.name.contains("BARRETT") || weaponId.name.contains("VSS") -> "models/wpn_sniper_awm.glb"
        weaponId.name.contains("SHOTGUN") || weaponId.name.contains("SPAS") || weaponId.name.contains("BENELLI") || weaponId.name.contains("AA_12") || weaponId.name.contains("BARREL") -> "models/wpn_shotgun_tactical.glb"
        weaponId.name.contains("SMG") || weaponId.name.contains("MP5") || weaponId.name.contains("UZI") || weaponId.name.contains("UMP") || weaponId.name.contains("P90") || weaponId.name.contains("BIZON") || weaponId.name.contains("VECTOR") || weaponId.name.contains("SCORPION") -> "models/wpn_smg_mp5.glb"
        weaponId.name.contains("RED9") || weaponId.name.contains("GLOCK") || weaponId.name.contains("BERETTA") || weaponId.name.contains("USP") || weaponId.name.contains("P226") || weaponId.name.contains("DESERT") || weaponId.name.contains("MAGNUM") || weaponId.name.contains("HAWK") -> "models/wpn_pistol_red9.glb"
        else -> "models/wpn_rifle_ak47.glb"
    }
}
