package com.example.engine

import com.example.data.CrashDiagnostics
import com.example.game.model.BiomeFamily
import java.util.concurrent.atomic.AtomicBoolean
import com.example.game.model.BossArchetype
import com.example.game.model.CampaignCatalog
import com.example.game.model.CharacterPreset
import com.example.game.model.ControlAndGraphicsSettings
import com.example.game.model.GraphicsQuality
import com.example.game.model.GraphicsTier
import com.example.game.model.PlayerProfile
import com.example.game.model.RoomPlayerState
import com.example.game.model.StageEnvironmentCatalog
import com.example.game.model.StageEnvironmentSpec
import com.example.game.model.StageQuestCatalog
import com.example.game.model.StageQuestSpec
import com.example.game.model.SurvivalVitalsState
import com.example.game.model.SurvivorGender
import com.example.game.model.TreasureId
import com.example.game.model.UpgradeStat
import com.example.game.model.WeaponId
import com.example.game.model.ZombieAttachmentStyle
import com.example.game.model.ZombieType
import com.example.game.model.ZombieVariantCatalog
import com.example.game.model.ZoneId
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

enum class ZombieAiState {
    PATROL, CHASE, SPRINT_RUSH, ATTACK_WINDUP, STAGGER
}

data class SimZombie(
    val id: Int,
    val type: ZombieType,
    val bossArchetype: BossArchetype? = null,
    val zone: ZoneId,
    var x: Float,
    var z: Float,
    var y: Float = 0f,
    var yaw: Float = 0f,
    var hp: Float,
    val maxHp: Float,
    val speed: Float,
    val damage: Float,
    val radius: Float,
    val scale: Float,
    var attackCooldown: Float = 0f,
    var specialCooldown: Float = 4f,
    var walkPhase: Float = Random.nextFloat() * 6.28f,
    var hitFlash: Float = 0f,
    var aiState: ZombieAiState = ZombieAiState.CHASE,
    var windupTimer: Float = 0f,
    var staggerTimer: Float = 0f,
    val variantId: String = "",
    val variantNameAr: String = "",
    val variantNameEn: String = "",
    val tintR: Float = 1f,
    val tintG: Float = 1f,
    val tintB: Float = 1f,
    val glowR: Float = 1f,
    val glowG: Float = 0.4f,
    val glowB: Float = 0.2f,
    val attachmentStyle: ZombieAttachmentStyle = ZombieAttachmentStyle.NONE
)

data class FallenZombie(
    val type: ZombieType,
    val bossArchetype: BossArchetype?,
    val zone: ZoneId,
    val x: Float,
    val z: Float,
    val yaw: Float,
    val scale: Float,
    var life: Float = 0.78f,
    val maxLife: Float = 0.78f
)

data class SimLoot(
    val id: Int,
    val kind: LootKind,
    val x: Float,
    val z: Float,
    val amount: Int,
    val treasureId: TreasureId? = null,
    var bobPhase: Float = Random.nextFloat() * 6.28f
)

enum class LootKind {
    AMMO, CASH, GRENADE, SCRAP, GUNPOWDER, HERBS, ELECTRONICS, TREASURE_CHEST, RARE_PARTS
}

data class SimProjectile(
    var x: Float,
    var y: Float,
    var z: Float,
    var vx: Float,
    var vy: Float,
    var vz: Float,
    val explosiveRadius: Float,
    val damage: Float,
    val isGrenade: Boolean,
    var life: Float = 2.8f,
    val isEnemyAcid: Boolean = false
)

data class SimEffect(
    val x: Float,
    val y: Float,
    val z: Float,
    val colorR: Float,
    val colorG: Float,
    val colorB: Float,
    var life: Float,
    val maxLife: Float,
    val maxScale: Float
)

data class SimTracer(
    val x0: Float,
    val y0: Float,
    val z0: Float,
    val x1: Float,
    val y1: Float,
    val z1: Float,
    val colorR: Float,
    val colorG: Float,
    val colorB: Float,
    var life: Float = 0.08f,
    val maxLife: Float = 0.08f
)

data class RemotePlayerHud(
    val userId: String,
    val displayName: String,
    val team: String,
    val hp: Int,
    val maxHp: Int,
    val score: Int,
    val alive: Boolean
)

data class SimMatchSummary(
    val victory: Boolean,
    val stage: Int,
    val isReplay: Boolean,
    val isBossStage: Boolean,
    val bossDefeated: Boolean,
    val kills: Int,
    val cashEarned: Int,
    val gemsEarned: Int,
    val scrapEarned: Int,
    val gunpowderEarned: Int,
    val herbsEarned: Int,
    val electronicsEarned: Int,
    val rarePartsEarned: Int,
    val treasuresFound: Map<String, Int>,
    val ammoRemaining: Map<String, Int>,
    val grenadesRemaining: Int,
    val foodRationsRemaining: Int = 3,
    val waterBottlesRemaining: Int = 3,
    val medkitsRemaining: Int,
    val score: Int
)

data class HudSnapshot(
    val hp: Int = 100,
    val maxHp: Int = 100,
    val stamina: Float = 1f,
    val stage: Int = 1,
    val isReplay: Boolean = false,
    val zone: ZoneId = ZoneId.ABANDONED_CITY,
    val wave: Int = 1,
    val totalWaves: Int = 3,
    val zombiesRemaining: Int = 0,
    val equippedWeapon: WeaponId = WeaponId.RED9,
    val ammoInMag: Int = 12,
    val ammoMaxMag: Int = 12,
    val ammoReserve: Int = 84,
    val reloading: Boolean = false,
    val reloadProgress: Float = 0f,
    val grenades: Int = 2,
    val medkits: Int = 3,
    val kills: Int = 0,
    val score: Int = 0,
    val cashSession: Int = 0,
    val bossActive: Boolean = false,
    val bossNameAr: String = "",
    val bossNameEn: String = "",
    val bossHp: Float = 0f,
    val bossMaxHp: Float = 1f,
    val interactPromptVisible: Boolean = false,
    val playerX: Float = 0f,
    val playerZ: Float = 0f,
    val playerYaw: Float = 0f,
    val characterBodyYaw: Float = 0f,
    val radarZombies: List<Triple<Float, Float, Boolean>> = emptyList(),
    val radarLoot: List<Pair<Float, Float>> = emptyList(),
    val radarAllies: List<Pair<Float, Float>> = emptyList(),
    val fps: Int = 60,
    val bannerMessageAr: String = "",
    val bannerMessageEn: String = "",
    val paused: Boolean = false,
    val finishedSummary: SimMatchSummary? = null,
    val ownedWeapons: List<WeaponId> = listOf(WeaponId.RED9),
    val isOnlineRoom: Boolean = false,
    val isPvpMode: Boolean = false,
    val isCoopMode: Boolean = false,
    val localTeam: String = "A",
    val remoteHud: List<RemotePlayerHud> = emptyList(),
    val isAiming: Boolean = false,
    val aimBlend: Float = 0f,
    val isSprinting: Boolean = false,
    val isMoving: Boolean = false,
    val isJumping: Boolean = false,
    val isCrouching: Boolean = false,
    val isFiring: Boolean = false,
    val hitMarkerActive: Boolean = false,
    val hitMarkerHeadshot: Boolean = false,
    val targetLocked: Boolean = false,
    val headshotBannerActive: Boolean = false,
    val targetFps: Int = 60,
    val graphicsTier: GraphicsTier = GraphicsTier.STANDARD,
    val bagUsedSlots: Int = 0,
    val bagCapacity: Int = 35,
    val scrapSession: Int = 0,
    val gunpowderSession: Int = 0,
    val herbsSession: Int = 0,
    val electronicsSession: Int = 0,
    val rarePartsSession: Int = 0,
    val treasuresCount: Int = 0,
    val totalKillsTarget: Int = 0,
    val weaponAmmoPairs: Map<WeaponId, Pair<Int, Int>> = emptyMap(),
    val cameraPitch: Float = 0f,
    val hunger: Float = 100f,
    val thirst: Float = 100f,
    val energy: Float = 100f,
    val foodRations: Int = 3,
    val waterBottles: Int = 3,
    val activeQuestsCount: Int = 0,
    val completedQuestsCount: Int = 0
)

class GameSimulation(
    private val soundEngine: SoundEngine,
    private val onSummaryReady: (SimMatchSummary) -> Unit
) {
    @Volatile var paused: Boolean = false
    @Volatile var inputMoveX: Float = 0f
    @Volatile var inputMoveY: Float = 0f
    @Volatile var inputSprinting: Boolean = false
    @Volatile var inputFiring: Boolean = false
    @Volatile var inputAiming: Boolean = false
    @Volatile var isCrouching: Boolean = false
        private set

    private val lock = Any()
    private val chestOpening = AtomicBoolean(false)
    private val openedChestIds = mutableSetOf<Int>()
    private var nextId = 1

    var profile: PlayerProfile = PlayerProfile()
        private set
    var stageNumber: Int = 1
        private set
    var isReplay: Boolean = false
        private set
    var vitals: SurvivalVitalsState = SurvivalVitalsState()
        private set
    var activeQuests: List<StageQuestSpec> = emptyList()
        private set
    private val claimedQuestIds = mutableSetOf<String>()
    var graphicsTier: GraphicsTier = GraphicsTier.STANDARD
        private set
    val graphicsQuality: GraphicsQuality
        get() = graphicsTier.cloudFallback
    @Volatile var shadowQualityOverride: Int = -1
    @Volatile var textureQualityOverride: Int = -1
    @Volatile var drawDistanceScale: Float = 1.0f
    @Volatile var fxQualityScale: Float = 1.0f
    @Volatile var lightingQuality: Int = -1
    @Volatile var targetFps: Int = 60
    @Volatile var cameraSensitivity: Float = 1.0f
    @Volatile var moveSpeedScale: Float = 1.0f
    @Volatile var performanceMode: Boolean = false
    @Volatile var isMovingNow: Boolean = false
    var isBossStage: Boolean = false
        private set

    var playerGender: SurvivorGender = SurvivorGender.BOY
    var playerCharacter: CharacterPreset = CharacterPreset.FARES_TACTICAL
    var playerX: Float = 0f
    var playerY: Float = 0f
    var playerZ: Float = 0f
    var playerVy: Float = 0f
    var playerYaw: Float = 0f
    var characterBodyYaw: Float = 180f
    // True shooter elevation pitch: 0 = level, >0 = looking UP, <0 = looking DOWN
    var cameraPitch: Float = -2f
    var playerHp: Float = 100f
    var playerMaxHp: Float = 100f
    var equipmentDamageReduction: Float = 0f
    var equipmentReloadBonus: Float = 0f
    var equipmentSpeedBonus: Float = 0f
    var stamina: Float = 1f
    var walkPhase: Float = 0f
    var recoilKick: Float = 0f
    var recoilPitchOffset: Float = 0f
    var muzzleFlashTimer: Float = 0f
    var damageFlashTimer: Float = 0f
    var hitMarkerTimer: Float = 0f
    var hitMarkerHeadshot: Boolean = false
    var headshotBannerTimer: Float = 0f
    var targetLocked: Boolean = false
    var aimBlend: Float = 0f
    var cameraShake: Float = 0f
    @Volatile var dayTimeHours: Float = 14.5f
    private var zombieGroanTimer: Float = 3.5f
    var isOnlineRoom: Boolean = false
        private set
    var isPvpMode: Boolean = false
        private set
    var isCoopMode: Boolean = false
        private set
    var pvpFormat: String = "SOLO"
        private set
    var localTeam: String = "A"
        private set

    var activeZone: ZoneId = ZoneId.ABANDONED_CITY
    @Volatile var activeEnvironment: StageEnvironmentSpec = StageEnvironmentCatalog.forStage(1)
    var equippedWeapon: WeaponId = WeaponId.RED9
    var ownedWeapons: List<WeaponId> = listOf(WeaponId.RED9)
    val magAmmo = mutableMapOf<WeaponId, Int>()
    val reserveAmmo = mutableMapOf<WeaponId, Int>()
    var reloading: Boolean = false
    var reloadTimer: Float = 0f
    var reloadDuration: Float = 1.4f
    var fireCooldown: Float = 0f

    var grenades: Int = 2
    var medkits: Int = 3
    var kills: Int = 0
    var score: Int = 0
    var cashEarned: Int = 0
    var gemsEarned: Int = 0
    var scrapEarned: Int = 0
    var gunpowderEarned: Int = 0
    var herbsEarned: Int = 0
    var electronicsEarned: Int = 0
    var rarePartsEarned: Int = 0
    val treasuresFound = mutableMapOf<String, Int>()

    var wave: Int = 1
    var totalWaves: Int = 3
    var pendingSpawns: Int = 0
    var spawnTimer: Float = 0.8f
    var bossSpawned: Boolean = false
    var bossDefeated: Boolean = false
    var finished: Boolean = false
    var bannerAr: String = ""
    var bannerEn: String = ""
    var bannerTimer: Float = 0f

    val zombies = mutableListOf<SimZombie>()
    val fallenZombies = mutableListOf<FallenZombie>()
    val lootItems = mutableListOf<SimLoot>()
    val projectiles = mutableListOf<SimProjectile>()
    val effects = mutableListOf<SimEffect>()
    val tracers = mutableListOf<SimTracer>()
    var remotePlayers: List<RoomPlayerState> = emptyList()

    private var obstaclesByZone = mutableMapOf<ZoneId, List<AabbObstacle>>()
    var onZoneMeshRequested: ((ZoneId) -> Unit)? = null
    var onHapticFeedback: ((Int) -> Unit)? = null
    var onPvpHit: ((targetUid: String, damage: Int) -> Unit)? = null
    private var lastSummary: SimMatchSummary? = null

    fun setZoneObstacles(zone: ZoneId, obs: List<AabbObstacle>) {
        synchronized(lock) {
            obstaclesByZone[zone] = obs
        }
    }

    fun getActiveObstacles(): List<AabbObstacle> {
        synchronized(lock) {
            return obstaclesByZone[activeZone] ?: emptyList()
        }
    }

    fun applyDeviceSettings(settings: ControlAndGraphicsSettings) {
        synchronized(lock) {
            graphicsTier = settings.graphicsTier
            targetFps = settings.targetFps
            cameraSensitivity = settings.cameraSensitivity.coerceIn(0.4f, 2.2f)
            moveSpeedScale = settings.moveSpeedScale.coerceIn(0.7f, 1.3f)
            shadowQualityOverride = settings.shadowQualityOverride
            textureQualityOverride = settings.textureQualityOverride
            drawDistanceScale = settings.drawDistanceScale.coerceIn(0.6f, 1.35f)
            fxQualityScale = settings.fxQualityScale.coerceIn(0.25f, 1.5f)
            lightingQuality = settings.lightingQuality
            performanceMode = settings.performanceMode
        }
    }

    fun effectiveShadowQuality(): Int {
        val base = if (shadowQualityOverride in 0..3) shadowQualityOverride else graphicsTier.shadowQuality
        return if (performanceMode) minOf(base, 1) else base
    }

    fun effectiveTextureSize(): Int = when (textureQualityOverride) {
        0 -> 128
        1 -> 256
        2 -> 512
        3 -> 1024
        else -> graphicsTier.textureSize
    }

    fun effectiveDrawDistance(): Float {
        val base = (graphicsTier.drawDistance * drawDistanceScale.coerceIn(0.6f, 1.35f)).coerceIn(80f, 340f)
        return if (performanceMode) minOf(base, 175f) else base
    }

    fun effectiveFxQuality(): Float {
        val base = (graphicsTier.fxQuality * fxQualityScale.coerceIn(0.25f, 1.5f)).coerceIn(0.15f, 2.0f)
        return if (performanceMode) base * 0.65f else base
    }

    fun effectiveRenderScale(): Float =
        if (performanceMode) minOf(graphicsTier.renderScale, 0.72f) else graphicsTier.renderScale

    fun effectiveMaxActiveZombies(): Int =
        if (performanceMode) (graphicsTier.maxActiveZombies * 0.72f).toInt().coerceAtLeast(6) else graphicsTier.maxActiveZombies

    fun effectiveSpecularAndRim(): Boolean {
        if (performanceMode) return false
        return when (lightingQuality) {
            0 -> false
            1, 2 -> true
            else -> graphicsTier.specularAndRim
        }
    }

    fun effectiveReflections(): Boolean {
        if (performanceMode) return false
        return when (lightingQuality) {
            0, 1 -> false
            2 -> true
            else -> graphicsTier.reflections
        }
    }

    fun startSession(
        p: PlayerProfile,
        stage: Int,
        replay: Boolean,
        onlineRoom: Boolean = false,
        pvpMode: Boolean = false,
        pvpFmt: String = "SOLO",
        team: String = "A"
    ) {
        synchronized(lock) {
            profile = p
            stageNumber = stage.coerceAtLeast(1)
            isReplay = replay
            val stageDef = CampaignCatalog.stage(stageNumber)
            isBossStage = stageDef.isBossStage
            isOnlineRoom = onlineRoom
            isPvpMode = onlineRoom && pvpMode
            isCoopMode = onlineRoom && !pvpMode
            pvpFormat = pvpFmt
            localTeam = if (team == "B") "B" else "A"
            soundEngine.enabled = p.soundEnabled

            activeZone = stageDef.zone
            activeEnvironment = StageEnvironmentCatalog.forStage(stageNumber)
            dayTimeHours = activeEnvironment.timeOfDayStart
            playerCharacter = p.characterPreset()
            playerGender = playerCharacter.gender
            playerX = activeZone.centerX
            playerZ = activeZone.centerZ + 4f
            playerY = 0f
            playerVy = 0f
            playerYaw = 180f
            characterBodyYaw = 180f
            cameraPitch = -1.5f
            equipmentDamageReduction = p.equipmentDamageReduction()
            equipmentReloadBonus = p.equipmentReloadBonus()
            equipmentSpeedBonus = p.equipmentSpeedBonus()
            playerMaxHp = 100f + p.equipmentMaxHpBonus()
            playerHp = playerMaxHp
            stamina = 1f
            walkPhase = 0f
            recoilKick = 0f
            recoilPitchOffset = 0f
            muzzleFlashTimer = 0f
            damageFlashTimer = 0f
            hitMarkerHeadshot = false
            headshotBannerTimer = 0f
            targetLocked = false

            val allOwned = p.ownedWeapons.mapNotNull { raw ->
                enumValues<WeaponId>().firstOrNull { it.name == raw }
            }.ifEmpty { listOf(WeaponId.RED9) }
            // Strict 2-weapon combat loadout (Slot 1 + Slot 2 only)
            ownedWeapons = p.loadoutWeapons().filter { allOwned.contains(it) }.take(2).ifEmpty { listOf(allOwned.first()) }
            equippedWeapon = if (p.activeSlot == 2 && ownedWeapons.size >= 2) ownedWeapons[1]
                else if (ownedWeapons.contains(p.weaponEnum())) p.weaponEnum()
                else ownedWeapons.first()

            magAmmo.clear()
            reserveAmmo.clear()
            ownedWeapons.forEach { w ->
                val magMax = w.effectiveMagSize(p.upgradeLevel(w, UpgradeStat.MAG_SIZE))
                val totalOwned = p.ammoFor(w).coerceAtLeast(0)
                // Split total owned ammo between magazine and reserve without duplicating bullets
                val inMag = minOf(magMax, totalOwned)
                magAmmo[w] = inMag
                reserveAmmo[w] = (totalOwned - inMag).coerceAtLeast(0)
            }

            grenades = p.grenades.toInt()
            medkits = p.medkits.toInt()
            kills = 0
            score = 0
            cashEarned = 0
            gemsEarned = 0
            scrapEarned = 0
            gunpowderEarned = 0
            herbsEarned = 0
            electronicsEarned = 0
            rarePartsEarned = 0
            treasuresFound.clear()

            wave = 1
            totalWaves = if (isBossStage) 3 else 2 + (stageNumber / 4).coerceAtMost(2)
            pendingSpawns = if (isPvpMode) 0 else (4 + stageNumber * 2).coerceAtMost(28)
            spawnTimer = 0.7f
            bossSpawned = false
            bossDefeated = false
            finished = false
            paused = false
            reloading = false
            reloadTimer = 0f
            fireCooldown = 0f
            lastSummary = null

            zombies.clear()
            fallenZombies.clear()
            lootItems.clear()
            openedChestIds.clear()
            chestOpening.set(false)
            projectiles.clear()
            effects.clear()
            tracers.clear()
            CrashDiagnostics.recordAction("START_STAGE", stageNumber)
            cameraShake = 0f
            hitMarkerTimer = 0f
            aimBlend = 0f
            inputAiming = false
            inputFiring = false
            inputSprinting = false
            isCrouching = false
            vitals = SurvivalVitalsState(
                foodRations = p.foodRations.toInt().coerceAtLeast(0),
                waterBottles = p.waterBottles.toInt().coerceAtLeast(0)
            )
            activeQuests = StageQuestCatalog.buildForStage(stageNumber, claimedQuestIds)

            // Place rare treasure chests across nearby zones in the open world
            ZoneId.entries.forEachIndexed { idx, z ->
                val ang = idx * 1.1f
                lootItems.add(
                    SimLoot(
                        id = nextId++,
                        kind = LootKind.TREASURE_CHEST,
                        x = z.centerX + cos(ang) * 16f,
                        z = z.centerZ + sin(ang) * 16f,
                        amount = 1,
                        treasureId = TreasureId.entries[idx % TreasureId.entries.size]
                    )
                )
            }

            showBanner(
                "${activeZone.nameAr} — المرحلة $stageNumber" + if (isReplay) " (إعادة بدون مكافآت)" else "",
                "${activeZone.nameEn} — Stage $stageNumber" + if (isReplay) " (Replay • No Rewards)" else "",
                3.2f
            )
            onZoneMeshRequested?.invoke(activeZone)
        }
    }

    fun rotateCamera(dxDeg: Float, dyDeg: Float) {
        synchronized(lock) {
            val baseSens = if (inputAiming) 0.16f else 0.26f
            val sens = baseSens * cameraSensitivity.coerceIn(0.4f, 2.2f)
            playerYaw = (playerYaw - dxDeg * sens) % 360f
            // Natural touch pitch: drag finger UP (dyDeg < 0) tilts crosshair UP (+pitch)!
            cameraPitch = Math3D.clamp(cameraPitch - dyDeg * (sens * 0.62f), -26f, 34f)
        }
    }

    fun jump() {
        synchronized(lock) {
            if (!paused && !finished && playerY <= 0.01f) {
                isCrouching = false
                playerVy = 8.6f
            }
        }
    }

    fun toggleCrouch() {
        synchronized(lock) {
            if (!paused && !finished) {
                isCrouching = !isCrouching
                if (isCrouching) inputSprinting = false
            }
        }
    }

    fun setCrouching(crouching: Boolean) {
        synchronized(lock) {
            isCrouching = crouching
            if (isCrouching) inputSprinting = false
        }
    }

    fun switchWeapon(weapon: WeaponId) {
        synchronized(lock) {
            if (ownedWeapons.contains(weapon) && weapon != equippedWeapon) {
                equippedWeapon = weapon
                reloading = false
                reloadTimer = 0f
                fireCooldown = 0.18f
                soundEngine.playWeaponSwap()
            }
        }
    }

    fun cycleWeapon() {
        synchronized(lock) {
            if (ownedWeapons.size <= 1) return
            val idx = ownedWeapons.indexOf(equippedWeapon).coerceAtLeast(0)
            val next = ownedWeapons[(idx + 1) % ownedWeapons.size]
            switchWeapon(next)
        }
    }

    fun triggerReload() {
        synchronized(lock) {
            if (reloading || paused || finished) return
            val w = equippedWeapon
            val magMax = w.effectiveMagSize(profile.upgradeLevel(w, UpgradeStat.MAG_SIZE))
            val curMag = magAmmo[w] ?: 0
            val res = reserveAmmo[w] ?: 0
            if (curMag >= magMax || res <= 0) return
            reloading = true
            reloadDuration = (w.effectiveReloadSec(profile.upgradeLevel(w, UpgradeStat.RELOAD_SPEED)) * (1f - equipmentReloadBonus)).coerceAtLeast(0.42f)
            reloadTimer = reloadDuration
            soundEngine.playReload()
        }
    }

    fun throwGrenade() {
        synchronized(lock) {
            if (paused || finished || grenades <= 0) return
            grenades--
            val effectivePitch = (cameraPitch + recoilPitchOffset).coerceIn(-28f, 38f)
            val dx = Math3D.aimDirX(playerYaw, effectivePitch)
            val dy = Math3D.aimDirY(effectivePitch)
            val dz = Math3D.aimDirZ(playerYaw, effectivePitch)
            projectiles.add(
                SimProjectile(
                    x = playerX + dx * 1.0f,
                    y = playerY + 1.6f,
                    z = playerZ + dz * 1.0f,
                    vx = dx * 16f,
                    vy = 7.2f + dy * 11f,
                    vz = dz * 16f,
                    explosiveRadius = 8.5f,
                    damage = 210f + stageNumber * 12f,
                    isGrenade = true
                )
            )
            soundEngine.playWeaponSwap()
        }
    }

    fun useMedkit() {
        synchronized(lock) {
            if (paused || finished || medkits <= 0 || playerHp >= playerMaxHp) return
            medkits--
            playerHp = (playerHp + 55f).coerceAtMost(playerMaxHp)
            soundEngine.playHeal()
            showBanner("تم استخدام العلاج +55", "Medkit used +55 HP", 1.8f)
        }
    }

    fun interactNearest() {
        if (!chestOpening.compareAndSet(false, true)) return
        try {
            synchronized(lock) {
                if (paused || finished) return
                val chest = lootItems.firstOrNull {
                    it.kind == LootKind.TREASURE_CHEST &&
                        !openedChestIds.contains(it.id) &&
                        Math3D.dist2D(playerX, playerZ, it.x, it.z) <= 5.2f
                } ?: return
                openedChestIds.add(chest.id)
                lootItems.remove(chest)
                CrashDiagnostics.recordAction("OPEN_CHEST:${chest.id}", stageNumber)
                try {
                    collectLoot(chest)
                    if (!isReplay) {
                        val qr = StageQuestCatalog.advance(activeQuests, isSideQuest = true, delta = 1, alreadyClaimedIds = claimedQuestIds)
                        activeQuests = qr.quests
                        cashEarned += qr.cashEarned
                        gemsEarned += qr.gemsEarned
                        claimedQuestIds.addAll(qr.newlyClaimedQuestIds)
                    }
                } catch (t: Throwable) {
                    CrashDiagnostics.recordError("OPEN_CHEST", t, "chestId=${chest.id}")
                    showBanner("تعذر فتح الصندوق، تم حفظ التقدم", "Crate error safely handled", 2.2f)
                }
            }
        } finally {
            chestOpening.set(false)
        }
    }

    fun consumeFood(): Boolean {
        synchronized(lock) {
            val next = vitals.consumeFood() ?: return false
            vitals = next
            showBanner("تناولت طعاماً (+جوع +طاقة)", "Food consumed (+Hunger +Energy)", 2.0f)
            return true
        }
    }

    fun consumeWater(): Boolean {
        synchronized(lock) {
            val next = vitals.consumeWater() ?: return false
            vitals = next
            showBanner("شربت ماءً (+عطش +نشاط)", "Water consumed (+Thirst +Stamina)", 2.0f)
            return true
        }
    }

    fun applyIncomingHeal(amount: Int) {
        synchronized(lock) {
            if (finished) return
            playerHp = (playerHp + amount).coerceAtMost(playerMaxHp)
            soundEngine.playHeal()
            showBanner("صديقك أرسل لك علاجاً +$amount!", "Ally healed you +$amount!", 2.4f)
        }
    }

    fun applyIncomingAmmo(amount: Int) {
        synchronized(lock) {
            if (finished) return
            val w = equippedWeapon
            reserveAmmo[w] = (reserveAmmo[w] ?: 0) + amount.coerceAtLeast(1)
            soundEngine.playPickup()
            showBanner("صديقك أرسل لك +$amount ذخيرة!", "Ally sent you +$amount ammo!", 2.4f)
        }
    }

    fun applyIncomingPvpDamage(amount: Int) {
        synchronized(lock) {
            if (finished || !isPvpMode) return
            val mitigated = (amount.coerceAtLeast(1) * (1f - equipmentDamageReduction)).coerceAtLeast(1f)
            playerHp = (playerHp - mitigated).coerceAtLeast(0f)
            damageFlashTimer = 0.28f
            cameraShake = (cameraShake + 0.45f).coerceAtMost(1.0f)
            soundEngine.playHit()
            onHapticFeedback?.invoke(2)
            showBanner("تلقيت إصابة PvP -${mitigated.toInt()}!", "Hit in PvP -${mitigated.toInt()} HP!", 1.4f)
            if (playerHp <= 0f) {
                finishMatch(victory = false)
            }
        }
    }

    fun updateRemotePlayers(states: List<RoomPlayerState>, localUid: String) {
        synchronized(lock) {
            remotePlayers = states.filter { it.userId != localUid }
        }
    }

    fun currentBagUsedSlots(): Int {
        val tCount = profile.treasures.values.sum().toInt() + treasuresFound.values.sum()
        val ammoSlots = reserveAmmo.values.sumOf {
            val v = it.coerceAtLeast(0)
            if (v == 0) 0 else (v + 11) / 12
        } + magAmmo.values.sumOf {
            val v = it.coerceAtLeast(0)
            if (v == 0) 0 else (v + 11) / 12
        }
        val matCount = ((profile.scrap + scrapEarned).toInt() +
            (profile.gunpowder + gunpowderEarned).toInt() +
            (profile.herbs + herbsEarned).toInt() +
            (profile.electronics + electronicsEarned).toInt() +
            (profile.rareParts + rarePartsEarned).toInt()) / 3
        val foodWaterSlots = (vitals.foodRations + vitals.waterBottles) / 2
        return (ownedWeapons.size * 2) + medkits + grenades + foodWaterSlots + ammoSlots + matCount + tCount
    }

    fun step(rawDt: Float) {
        val dt = rawDt.coerceIn(0.001f, 0.05f)
        synchronized(lock) {
            if (paused || finished) return

            if (bannerTimer > 0f) bannerTimer = (bannerTimer - dt).coerceAtLeast(0f)
            if (muzzleFlashTimer > 0f) muzzleFlashTimer = (muzzleFlashTimer - dt).coerceAtLeast(0f)
            if (damageFlashTimer > 0f) damageFlashTimer = (damageFlashTimer - dt).coerceAtLeast(0f)
            if (hitMarkerTimer > 0f) hitMarkerTimer = (hitMarkerTimer - dt).coerceAtLeast(0f)
            if (headshotBannerTimer > 0f) headshotBannerTimer = (headshotBannerTimer - dt).coerceAtLeast(0f)
            aimBlend = Math3D.lerp(aimBlend, if (inputAiming && !reloading) 1f else 0f, dt * 11f)
            cameraShake = (cameraShake - dt * 3.8f).coerceAtLeast(0f)
            recoilKick = Math3D.lerp(recoilKick, 0f, dt * 12f)
            recoilPitchOffset = Math3D.lerp(recoilPitchOffset, 0f, dt * 10f)
            fireCooldown = (fireCooldown - dt).coerceAtLeast(0f)
            // Compute real-time crosshair target lock over zombies or PvP rivals
            targetLocked = checkCrosshairTargetLock()
            // Ambient biome-varied zombie groans
            zombieGroanTimer -= dt
            if (zombieGroanTimer <= 0f && zombies.isNotEmpty()) {
                val nearest = zombies.minByOrNull { Math3D.dist2D(playerX, playerZ, it.x, it.z) }
                if (nearest != null && Math3D.dist2D(playerX, playerZ, nearest.x, nearest.z) < 28f) {
                    val pitch = when (nearest.type) {
                        ZombieType.BOSS, ZombieType.COLOSSUS_BOSS -> 0.58f
                        ZombieType.GIANT -> 0.68f
                        ZombieType.EXPLOSIVE -> 0.78f
                        ZombieType.STRONG -> 0.80f
                        ZombieType.FAST, ZombieType.HAZMAT_RUNNER -> 1.28f
                        else -> 0.96f
                    }
                    soundEngine.playZombieGroan(pitch)
                }
                zombieGroanTimer = 3.2f + Random.nextFloat() * 3.8f
            }

            // 1. Player Movement (Walk / Sprint / ADS Strafe / Jump / Open-World Zone Streaming)
            val fx = Math3D.forwardX(playerYaw)
            val fz = Math3D.forwardZ(playerYaw)
            val rx = Math3D.rightX(playerYaw)
            val rz = Math3D.rightZ(playerYaw)

            val moveLen = sqrt(inputMoveX * inputMoveX + inputMoveY * inputMoveY)
            isMovingNow = moveLen > 0.08f
            val sprintingNow = inputSprinting && !inputAiming && !isCrouching && moveLen > 0.2f && stamina > 0.1f
            stamina = if (sprintingNow) (stamina - dt * 0.26f).coerceAtLeast(0f) else (stamina + dt * 0.22f).coerceAtMost(1f)
            val baseSpeed = when {
                isCrouching -> 5.45f
                inputAiming -> 5.8f
                sprintingNow -> 13.8f
                else -> 8.8f
            }
            val moveSpeed = baseSpeed * moveSpeedScale.coerceIn(0.7f, 1.3f) * (1f + equipmentSpeedBonus)

            dayTimeHours = (dayTimeHours + dt * 0.045f) % 24f
            if (moveLen > 0.05f) {
                val mx = (rx * inputMoveX + fx * inputMoveY) / moveLen.coerceAtLeast(1f)
                val mz = (rz * inputMoveX + fz * inputMoveY) / moveLen.coerceAtLeast(1f)
                val nextX = Math3D.clamp(playerX + mx * moveSpeed * dt, -310f, 430f)
                val nextZ = Math3D.clamp(playerZ + mz * moveSpeed * dt, -310f, 310f)
                if (!hitsObstacle(nextX, playerZ, 0.65f)) playerX = nextX
                if (!hitsObstacle(playerX, nextZ, 0.65f)) playerZ = nextZ
                walkPhase += dt * (if (sprintingNow) 14.5f else 9.5f) * (moveLen.coerceIn(0.4f, 1f))

                // Free Fire-style 360° body rotation: face travel direction when running freely,
                // smoothly lock back to camera aim direction while aiming or firing.
                val targetBodyYaw = if (inputAiming || inputFiring) {
                    playerYaw
                } else {
                    Math.toDegrees(atan2(mx.toDouble(), mz.toDouble())).toFloat()
                }
                characterBodyYaw = Math3D.lerpAngleDeg(characterBodyYaw, targetBodyYaw, dt * (if (inputAiming || inputFiring) 18f else 13f))
            } else if (inputAiming || inputFiring) {
                characterBodyYaw = Math3D.lerpAngleDeg(characterBodyYaw, playerYaw, dt * 18f)
            }

            // Gravity & jump
            if (playerY > 0f || playerVy != 0f) {
                playerY += playerVy * dt
                playerVy -= 22f * dt
                if (playerY <= 0f) {
                    playerY = 0f
                    playerVy = 0f
                }
            }

            // Survival vitals tick (Hunger / Thirst / Energy / Stamina)
            vitals = vitals.tick(dt, inputSprinting && !inputAiming, isMovingNow)

            // Zone check for seamless open-world transition
            val nearestZone = ZoneId.nearestTo(playerX, playerZ)
            if (nearestZone != activeZone) {
                activeZone = nearestZone
                showBanner("دخلت منطقة: ${activeZone.nameAr}", "Entered: ${activeZone.nameEn}", 2.6f)
                onZoneMeshRequested?.invoke(activeZone)
            }

            // 2. Reload & Fire
            if (reloading) {
                reloadTimer -= dt
                if (reloadTimer <= 0f) {
                    reloading = false
                    val w = equippedWeapon
                    val magMax = w.effectiveMagSize(profile.upgradeLevel(w, UpgradeStat.MAG_SIZE))
                    val cur = magAmmo[w] ?: 0
                    val res = reserveAmmo[w] ?: 0
                    val need = (magMax - cur).coerceAtLeast(0)
                    val load = minOf(need, res)
                    magAmmo[w] = cur + load
                    reserveAmmo[w] = res - load
                }
            } else if (inputFiring && fireCooldown <= 0f) {
                fireEquippedWeapon()
            }

            // 3. Wave & Boss Spawning (adaptive per active GraphicsTier)
            spawnTimer -= dt
            val maxActive = effectiveMaxActiveZombies()
            if (pendingSpawns > 0 && zombies.size < maxActive && spawnTimer <= 0f) {
                spawnZombie(isBoss = false)
                pendingSpawns--
                spawnTimer = (1.6f - stageNumber * 0.04f).coerceAtLeast(0.55f)
            } else if (pendingSpawns == 0 && zombies.isEmpty()) {
                if (wave < totalWaves) {
                    wave++
                    pendingSpawns = (5 + stageNumber * 2 + wave * 2).coerceAtMost(32)
                    showBanner("الموجة $wave من $totalWaves", "Wave $wave / $totalWaves", 2.4f)
                } else if (isBossStage && !bossSpawned) {
                    spawnZombie(isBoss = true)
                    bossSpawned = true
                    val arch = BossArchetype.forBossStage(stageNumber)
                    soundEngine.playBossRoar()
                    showBanner("تحذير! ظهر الزعيم: ${arch.nameAr}", "BOSS INCOMING: ${arch.nameEn}", 3.5f)
                } else if (!isBossStage || bossDefeated) {
                    finishMatch(victory = true)
                    return
                }
            }

            // 4. Projectiles (Rockets, Grenades & Enemy Acid Spit)
            val projIt = projectiles.iterator()
            while (projIt.hasNext()) {
                val pr = projIt.next()
                pr.life -= dt
                pr.x += pr.vx * dt
                pr.y += pr.vy * dt
                pr.z += pr.vz * dt
                if (pr.isGrenade) pr.vy -= 18f * dt
                if (pr.isEnemyAcid) {
                    pr.vy -= 4.2f * dt
                    val hitPlayer = Math3D.dist2D(pr.x, pr.z, playerX, playerZ) < 1.25f && pr.y in 0f..2.2f
                    if (hitPlayer) {
                        val acidDmg = (pr.damage * (1f - equipmentDamageReduction)).coerceAtLeast(1f)
                        playerHp = (playerHp - acidDmg).coerceAtLeast(0f)
                        damageFlashTimer = 0.24f
                        cameraShake = (cameraShake + 0.25f).coerceAtMost(1.0f)
                        soundEngine.playHit()
                        onHapticFeedback?.invoke(2)
                        effects.add(SimEffect(pr.x, pr.y, pr.z, 0.36f, 0.96f, 0.24f, 0.25f, 0.25f, 1.3f))
                        projIt.remove()
                        if (playerHp <= 0f) {
                            finishMatch(victory = false)
                            return
                        }
                    } else if (pr.y <= 0.1f || pr.life <= 0f || hitsObstacle(pr.x, pr.z, 0.25f)) {
                        effects.add(SimEffect(pr.x, maxOf(0.15f, pr.y), pr.z, 0.36f, 0.96f, 0.24f, 0.22f, 0.22f, 0.95f))
                        projIt.remove()
                    }
                    continue
                }
                val hitZombie = zombies.any { Math3D.dist2D(pr.x, pr.z, it.x, it.z) < it.radius + 0.8f && pr.y < it.scale * 2.5f }
                if (pr.y <= 0.1f || pr.life <= 0f || hitZombie || hitsObstacle(pr.x, pr.z, 0.35f)) {
                    triggerExplosion(pr.x, pr.z, pr.explosiveRadius, pr.damage)
                    projIt.remove()
                }
            }

            // 5. Zombie AI State Machine (Chase, Sprint Rush, Ranged Acid Spit, Attack Windup, Stagger)
            val zIt = zombies.iterator()
            while (zIt.hasNext()) {
                val z = zIt.next()
                z.hitFlash = (z.hitFlash - dt * 5f).coerceAtLeast(0f)
                z.attackCooldown = (z.attackCooldown - dt).coerceAtLeast(0f)
                val dx = playerX - z.x
                val dz = playerZ - z.z
                val dist = sqrt(dx * dx + dz * dz).coerceAtLeast(0.01f)
                z.yaw = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()

                // Explosive zombie (Boomer) detonates when close to survivor
                if (z.type == ZombieType.EXPLOSIVE && dist < 2.35f) {
                    zIt.remove()
                    detonateExplosiveZombie(z, alreadyRemoved = true)
                    if (playerHp <= 0f) {
                        finishMatch(victory = false)
                        return
                    }
                    continue
                }

                if (z.staggerTimer > 0f) {
                    z.staggerTimer -= dt
                    z.aiState = ZombieAiState.STAGGER
                } else if (z.type == ZombieType.RANGED && dist in 7.5f..22f) {
                    z.specialCooldown -= dt
                    // Strafe slightly to keep pressure at mid-range
                    if (dist < 10.5f) {
                        val backX = z.x - (dx / dist) * z.speed * 0.55f * dt
                        val backZ = z.z - (dz / dist) * z.speed * 0.55f * dt
                        if (!hitsObstacle(backX, z.z, z.radius)) z.x = backX
                        if (!hitsObstacle(z.x, backZ, z.radius)) z.z = backZ
                    } else if (dist > 16f) {
                        val fwdX = z.x + (dx / dist) * z.speed * 0.65f * dt
                        val fwdZ = z.z + (dz / dist) * z.speed * 0.65f * dt
                        if (!hitsObstacle(fwdX, z.z, z.radius)) z.x = fwdX
                        if (!hitsObstacle(z.x, fwdZ, z.radius)) z.z = fwdZ
                    }
                    z.walkPhase += dt * z.speed * 1.1f
                    if (z.specialCooldown <= 0f) {
                        z.specialCooldown = 2.8f + Random.nextFloat() * 1.1f
                        val spd = 16.5f
                        projectiles.add(
                            SimProjectile(
                                x = z.x + (dx / dist) * 0.9f,
                                y = z.y + 1.45f * z.scale,
                                z = z.z + (dz / dist) * 0.9f,
                                vx = (dx / dist) * spd,
                                vy = 1.6f,
                                vz = (dz / dist) * spd,
                                explosiveRadius = 0f,
                                damage = z.damage,
                                isGrenade = false,
                                life = 2.4f,
                                isEnemyAcid = true
                            )
                        )
                        soundEngine.playHazardPulse()
                    }
                } else if (z.aiState == ZombieAiState.ATTACK_WINDUP) {
                    z.windupTimer -= dt
                    if (z.windupTimer <= 0f) {
                        z.aiState = ZombieAiState.CHASE
                        if (dist <= z.radius + 1.85f) {
                            val meleeDmg = (z.damage * (1f - equipmentDamageReduction)).coerceAtLeast(1f)
                            playerHp = (playerHp - meleeDmg).coerceAtLeast(0f)
                            damageFlashTimer = 0.25f
                            cameraShake = (cameraShake + 0.35f).coerceAtMost(1.0f)
                            z.attackCooldown = if (z.type == ZombieType.FAST || z.type == ZombieType.MUTANT) 0.65f else 1.15f
                            soundEngine.playHit()
                            onHapticFeedback?.invoke(2)
                            if (playerHp <= 0f) {
                                finishMatch(victory = false)
                                return
                            }
                        }
                    }
                } else if (z.type != ZombieType.BOSS && dist > 46f && z.hitFlash <= 0f) {
                    z.aiState = ZombieAiState.PATROL
                    val wanderYaw = (z.id * 47f + dayTimeHours * 24f) % 360f
                    z.yaw = wanderYaw
                    val px = z.x + Math3D.forwardX(wanderYaw) * z.speed * 0.35f * dt
                    val pz = z.z + Math3D.forwardZ(wanderYaw) * z.speed * 0.35f * dt
                    if (!hitsObstacle(px, z.z, z.radius)) z.x = px
                    if (!hitsObstacle(z.x, pz, z.radius)) z.z = pz
                    z.walkPhase += dt * z.speed * 0.9f
                } else if (dist > z.radius + 0.95f) {
                    val rushing = ((z.type == ZombieType.FAST || z.type == ZombieType.MUTANT) && dist < 14f) || (z.type == ZombieType.BOSS && dist < 11f)
                    z.aiState = if (rushing) ZombieAiState.SPRINT_RUSH else ZombieAiState.CHASE
                    val spd = if (rushing) z.speed * (if (z.type == ZombieType.MUTANT) 1.38f else 1.24f) else z.speed
                    val nx = z.x + (dx / dist) * spd * dt
                    val nz = z.z + (dz / dist) * spd * dt
                    if (!hitsObstacle(nx, z.z, z.radius)) z.x = nx
                    if (!hitsObstacle(z.x, nz, z.radius)) z.z = nz
                    z.walkPhase += dt * spd * 1.95f
                } else if (z.attackCooldown <= 0f) {
                    z.aiState = ZombieAiState.ATTACK_WINDUP
                    z.windupTimer = if (z.type == ZombieType.FAST || z.type == ZombieType.MUTANT) 0.16f else 0.28f
                }

                // Boss special pulse / summon
                if (z.type == ZombieType.BOSS) {
                    z.specialCooldown -= dt
                    if (z.specialCooldown <= 0f) {
                        z.specialCooldown = 6.5f
                        cameraShake = (cameraShake + 0.65f).coerceAtMost(1.0f)
                        onHapticFeedback?.invoke(3)
                        effects.add(SimEffect(z.x, 0.3f, z.z, 0.96f, 0.25f, 0.28f, 0.8f, 0.8f, 7.5f))
                        if (dist < 7.0f) {
                            val bossDmg = (16f * (1f - equipmentDamageReduction)).coerceAtLeast(1f)
                            playerHp = (playerHp - bossDmg).coerceAtLeast(0f)
                            damageFlashTimer = 0.3f
                        }
                        if (zombies.size < maxActive && z.hp < z.maxHp * 0.65f) {
                            spawnZombie(isBoss = false)
                        }
                    }
                } else if (z.type == ZombieType.HAZARD && dist < 8.5f) {
                    z.specialCooldown -= dt
                    if (z.specialCooldown <= 0f) {
                        z.specialCooldown = 5.2f
                        effects.add(SimEffect(z.x, 0.7f, z.z, 0.24f, 0.96f, 0.36f, 0.65f, 0.65f, 4.6f))
                        soundEngine.playHazardPulse()
                        if (dist < 4.8f) {
                            val hazardDmg = (10f * (1f - equipmentDamageReduction)).coerceAtLeast(1f)
                            playerHp = (playerHp - hazardDmg).coerceAtLeast(0f)
                            damageFlashTimer = 0.22f
                            if (playerHp <= 0f) {
                                finishMatch(victory = false)
                                return
                            }
                        }
                    }
                }
            }

            // Fallen zombies collapse animation timer
            val fzIt = fallenZombies.iterator()
            while (fzIt.hasNext()) {
                val fzItem = fzIt.next()
                fzItem.life -= dt
                if (fzItem.life <= 0f) fzIt.remove()
            }

            // 6. Auto-pickup non-chest loot
            val lootIt = lootItems.iterator()
            while (lootIt.hasNext()) {
                val l = lootIt.next()
                l.bobPhase += dt * 3.2f
                if (l.kind != LootKind.TREASURE_CHEST && Math3D.dist2D(playerX, playerZ, l.x, l.z) < 2.1f) {
                    collectLoot(l)
                    lootIt.remove()
                }
            }

            // 7. Visual effects & bullet tracers decay
            val efIt = effects.iterator()
            while (efIt.hasNext()) {
                val ef = efIt.next()
                ef.life -= dt
                if (ef.life <= 0f) efIt.remove()
            }
            val trIt = tracers.iterator()
            while (trIt.hasNext()) {
                val tr = trIt.next()
                tr.life -= dt
                if (tr.life <= 0f) trIt.remove()
            }
        }
    }

    private fun computeActiveAimRay(): FloatArray {
        val effectivePitch = (cameraPitch + recoilPitchOffset).coerceIn(-30f, 38f)
        val camDist = Math3D.lerp(Math3D.CAM_DIST_HIP, Math3D.CAM_DIST_ADS, aimBlend)
        val shoulder = Math3D.lerp(Math3D.SHOULDER_OFFSET_HIP, Math3D.SHOULDER_OFFSET_ADS, aimBlend)
        val eyeBaseY = playerY - (if (isCrouching) 0.52f else 0f)
        return Math3D.computeCameraEye(playerX, eyeBaseY, playerZ, playerYaw, effectivePitch, aimBlend, camDist, shoulder)
    }

    private fun checkCrosshairTargetLock(): Boolean {
        val range = equippedWeapon.range
        val ray = computeActiveAimRay()
        val ox = ray[0]; val oy = ray[1]; val oz = ray[2]
        val dx = ray[3]; val dy = ray[4]; val dz = ray[5]
        val camToPlayerDist = Math3D.dist2D(ox, oz, playerX, playerZ)
        val maxRayDist = range + camToPlayerDist
        val wallDist = nearestWallDistance(ox, oy, oz, dx, dy, dz, maxRayDist)

        for (i in zombies.indices) {
            val z = zombies[i]
            val h = 2.05f * z.scale
            val hit = Math3D.rayCylinderHit3D(ox, oy, oz, dx, dy, dz, z.x, z.y, z.z, z.radius + 0.35f, h, wallDist)
            if (hit != null && hit.distance >= camToPlayerDist * 0.45f) return true
        }
        if (isPvpMode) {
            for (rp in remotePlayers) {
                if (rp.alive && rp.hp > 0 && (!com.example.game.model.isTeamPvpFormat(pvpFormat) || rp.team != localTeam)) {
                    val hit = Math3D.rayCylinderHit3D(ox, oy, oz, dx, dy, dz, rp.x.toFloat(), rp.y.toFloat(), rp.z.toFloat(), 0.72f, 2.0f, wallDist)
                    if (hit != null && hit.distance >= camToPlayerDist * 0.45f) return true
                }
            }
        }
        return false
    }

    private fun nearestWallDistance(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        maxDist: Float
    ): Float {
        val obs = obstaclesByZone[activeZone] ?: return maxDist
        var best = maxDist
        for (i in obs.indices) {
            val d = Math3D.rayAabbIntersectDistance3D(ox, oy, oz, dx, dy, dz, obs[i], best)
            if (d != null && d < best) best = d
        }
        return best
    }

    private fun fireEquippedWeapon() {
        val w = equippedWeapon
        val cur = magAmmo[w] ?: 0
        if (cur <= 0) {
            soundEngine.playEmptyClick()
            triggerReload()
            return
        }
        magAmmo[w] = cur - 1
        fireCooldown = 1f / w.effectiveFireRate(profile.upgradeLevel(w, UpgradeStat.FIRE_RATE))
        recoilKick = w.recoilKick
        val dmg = w.effectiveDamage(profile.upgradeLevel(w, UpgradeStat.DAMAGE))
        val effectivePitch = (cameraPitch + recoilPitchOffset).coerceIn(-30f, 38f)
        val ray = computeActiveAimRay()
        val camX = ray[0]; val camY = ray[1]; val camZ = ray[2]
        val camDx = ray[3]; val camDy = ray[4]; val camDz = ray[5]
        val camToPlayerDist = Math3D.dist2D(camX, camZ, playerX, playerZ)

        // Apply vertical recoil kick AFTER capturing this shot's exact crosshair ray
        val crouchRecoilMult = if (isCrouching) 0.72f else 1.0f
        recoilPitchOffset = (recoilPitchOffset + w.recoilPitch * crouchRecoilMult).coerceAtMost(9f)
        cameraShake = (cameraShake + if (w == WeaponId.BAZOOKA || w == WeaponId.SHOTGUN || w == WeaponId.TACTICAL_SHOTGUN) 0.26f else if (w.isEnergy) 0.05f else 0.08f).coerceAtMost(1.0f)
        muzzleFlashTimer = 0.08f
        soundEngine.playWeaponFire(w)
        onHapticFeedback?.invoke(1)

        val fx = Math3D.forwardX(playerYaw)
        val fz = Math3D.forwardZ(playerYaw)
        val rx = Math3D.rightX(playerYaw)
        val rz = Math3D.rightZ(playerYaw)
        val muzzleX = playerX + rx * 0.42f + fx * 1.15f
        val muzzleY = playerY + (if (isCrouching) 0.96f else 1.38f) + Math3D.aimDirY(effectivePitch) * 0.4f
        val muzzleZ = playerZ + rz * 0.42f + fz * 1.15f

        if (w.explosiveRadius > 0f) {
            // Aim rocket directly toward crosshair convergence point
            val targetDist = nearestWallDistance(camX, camY, camZ, camDx, camDy, camDz, w.range + camToPlayerDist)
            val tx = camX + camDx * targetDist
            val ty = maxOf(0.4f, camY + camDy * targetDist)
            val tz = camZ + camDz * targetDist
            val vxRaw = tx - muzzleX; val vyRaw = ty - muzzleY; val vzRaw = tz - muzzleZ
            val vLen = sqrt(vxRaw * vxRaw + vyRaw * vyRaw + vzRaw * vzRaw).coerceAtLeast(0.01f)
            projectiles.add(
                SimProjectile(
                    x = muzzleX,
                    y = muzzleY,
                    z = muzzleZ,
                    vx = (vxRaw / vLen) * 30f,
                    vy = (vyRaw / vLen) * 30f,
                    vz = (vzRaw / vLen) * 30f,
                    explosiveRadius = w.explosiveRadius,
                    damage = dmg,
                    isGrenade = false
                )
            )
            return
        }

        val tracerR = if (w == WeaponId.SNIPER || w.isEnergy) 0.16f else 1.0f
        val tracerG = if (w == WeaponId.SNIPER || w.isEnergy) 0.94f else 0.85f
        val tracerB = if (w == WeaponId.SNIPER || w.isEnergy) 1.0f else 0.35f

        val crouchSpreadMult = if (isCrouching) 0.65f else 1.0f
        val effectiveSpread = w.spread * (if (inputAiming) 0.35f else 1.0f) * crouchSpreadMult
        repeat(w.pellets) {
            val yawOffset = (Random.nextFloat() * 2f - 1f) * Math.toDegrees(effectiveSpread.toDouble()).toFloat()
            val pitchOffset = (Random.nextFloat() * 2f - 1f) * Math.toDegrees(effectiveSpread.toDouble() * 0.7).toFloat()
            val shotYaw = playerYaw + yawOffset
            val shotPitch = (effectivePitch + pitchOffset).coerceIn(-34f, 40f)
            val dirX = Math3D.aimDirX(shotYaw, shotPitch)
            val dirY = Math3D.aimDirY(shotPitch)
            val dirZ = Math3D.aimDirZ(shotYaw, shotPitch)
            val maxRayDist = w.range + camToPlayerDist

            // Stop ray at solid buildings/walls/vehicles
            val wallDist = nearestWallDistance(camX, camY, camZ, dirX, dirY, dirZ, maxRayDist)

            val zombieCandidates = zombies.mapNotNull { z ->
                val height = 2.08f * z.scale
                val hit = Math3D.rayCylinderHit3D(
                    camX, camY, camZ, dirX, dirY, dirZ,
                    z.x, z.y, z.z, z.radius + 0.42f, height, wallDist
                )
                if (hit != null && hit.distance >= camToPlayerDist * 0.35f) z to hit else null
            }.sortedBy { it.second.distance }

            val pvpCandidate = if (isPvpMode) {
                remotePlayers.filter { rp ->
                    rp.alive && rp.hp > 0 && (!com.example.game.model.isTeamPvpFormat(pvpFormat) || rp.team != localTeam)
                }.mapNotNull { rp ->
                    val hit = Math3D.rayCylinderHit3D(
                        camX, camY, camZ, dirX, dirY, dirZ,
                        rp.x.toFloat(), rp.y.toFloat(), rp.z.toFloat(), 0.78f, 2.02f, wallDist
                    )
                    if (hit != null && hit.distance >= camToPlayerDist * 0.35f) rp to hit else null
                }.minByOrNull { it.second.distance }
            } else null

            val nearestZombieHit = zombieCandidates.firstOrNull()?.second
            val nearestPvpHit = pvpCandidate?.second
            val endX: Float
            val endY: Float
            val endZ: Float
            if (nearestZombieHit != null && (nearestPvpHit == null || nearestZombieHit.distance <= nearestPvpHit.distance)) {
                endX = nearestZombieHit.hitX; endY = nearestZombieHit.hitY; endZ = nearestZombieHit.hitZ
            } else if (nearestPvpHit != null) {
                endX = nearestPvpHit.hitX; endY = nearestPvpHit.hitY; endZ = nearestPvpHit.hitZ
            } else {
                endX = camX + dirX * wallDist
                endY = maxOf(0.05f, camY + dirY * wallDist)
                endZ = camZ + dirZ * wallDist
                if (wallDist < maxRayDist - 0.5f) {
                    // Wall/metal impact spark burst!
                    effects.add(SimEffect(endX, endY, endZ, 1.0f, 0.88f, 0.45f, 0.14f, 0.14f, 0.55f))
                }
            }

            tracers.add(
                SimTracer(
                    x0 = muzzleX, y0 = muzzleY, z0 = muzzleZ,
                    x1 = endX, y1 = endY, z1 = endZ,
                    colorR = tracerR, colorG = tracerG, colorB = tracerB
                )
            )

            if (pvpCandidate != null && (w.piercing || (nearestPvpHit?.distance ?: Float.MAX_VALUE) <= (nearestZombieHit?.distance ?: Float.MAX_VALUE))) {
                val (targetRp, hit) = pvpCandidate
                val mult = if (hit.isHeadshot) 1.75f else 1.0f
                val pvpDmg = (dmg * 0.45f * mult).toInt().coerceAtLeast(8)
                score += if (hit.isHeadshot) 45 else 25
                hitMarkerTimer = 0.18f
                hitMarkerHeadshot = hit.isHeadshot
                if (hit.isHeadshot) {
                    headshotBannerTimer = 0.7f
                    soundEngine.playHeadshot()
                }
                effects.add(SimEffect(hit.hitX, hit.hitY, hit.hitZ, 0.98f, if (hit.isHeadshot) 0.85f else 0.30f, 0.25f, 0.24f, 0.24f, if (hit.isHeadshot) 1.35f else 1.05f))
                onPvpHit?.invoke(targetRp.userId, pvpDmg)
            }

            val hitTargets = when {
                w.piercing -> zombieCandidates
                nearestZombieHit != null && (nearestPvpHit == null || nearestZombieHit.distance <= nearestPvpHit.distance) -> zombieCandidates.take(1)
                else -> emptyList()
            }
            for ((target, hit) in hitTargets) {
                val isCrit = hit.isHeadshot
                val finalDmg = if (isCrit) dmg * 2.0f else dmg
                hitMarkerTimer = 0.18f
                hitMarkerHeadshot = isCrit
                if (isCrit) {
                    headshotBannerTimer = 0.75f
                    score += 20
                    soundEngine.playHeadshot()
                    effects.add(SimEffect(hit.hitX, hit.hitY, hit.hitZ, 1.0f, 0.90f, 0.22f, 0.24f, 0.24f, 1.05f))
                }
                damageZombie(target, finalDmg, isHeadshot = isCrit)
            }
        }
    }

    private fun triggerExplosion(ex: Float, ez: Float, radius: Float, dmg: Float) {
        soundEngine.playExplosion()
        cameraShake = (cameraShake + 0.85f).coerceAtMost(1.0f)
        onHapticFeedback?.invoke(3)
        effects.add(SimEffect(ex, 0.4f, ez, 0.98f, 0.55f, 0.14f, 0.55f, 0.55f, radius))
        val affected = zombies.filter { Math3D.dist2D(ex, ez, it.x, it.z) <= radius + it.radius }
        affected.forEach { zombie ->
            val falloff = (1f - (Math3D.dist2D(ex, ez, zombie.x, zombie.z) / (radius + zombie.radius + 1f)) * 0.45f)
            damageZombie(zombie, dmg * falloff, isHeadshot = true)
        }
        if (isPvpMode) {
            remotePlayers.filter { rp ->
                rp.alive && rp.hp > 0 && (!com.example.game.model.isTeamPvpFormat(pvpFormat) || rp.team != localTeam)
            }.forEach { rp ->
                val d = Math3D.dist2D(ex, ez, rp.x.toFloat(), rp.z.toFloat())
                if (d <= radius + 0.8f) {
                    val falloff = (1f - (d / (radius + 1.8f)) * 0.45f)
                    val pvpDmg = (dmg * 0.35f * falloff).toInt().coerceAtLeast(10)
                    score += 30
                    onPvpHit?.invoke(rp.userId, pvpDmg)
                }
            }
        }
    }

    private fun damageZombie(z: SimZombie, dmg: Float, isHeadshot: Boolean = false) {
        // Armored zombies reduce body damage by 35%; headshots and explosives bypass armor.
        val effectiveDmg = if (z.type == ZombieType.ARMORED && !isHeadshot) dmg * 0.65f else dmg
        z.hp -= effectiveDmg
        z.hitFlash = 1f
        if (z.type != ZombieType.BOSS && z.hp > 0f) {
            z.staggerTimer = if (z.type == ZombieType.ARMORED) 0.05f else 0.12f
        }
        effects.add(SimEffect(z.x, z.scale * 1.1f, z.z, 0.98f, 0.80f, 0.25f, 0.18f, 0.18f, 0.7f))
        if (z.hp <= 0f) {
            val removed = zombies.remove(z)
            if (!removed) return
            fallenZombies.add(
                FallenZombie(
                    type = z.type,
                    bossArchetype = z.bossArchetype,
                    zone = z.zone,
                    x = z.x,
                    z = z.z,
                    yaw = z.yaw,
                    scale = z.scale
                )
            )
            kills++
            score += when (z.type) {
                ZombieType.COLOSSUS_BOSS -> 900
                ZombieType.BOSS -> 600
                ZombieType.GIANT -> 200
                ZombieType.MUTANT -> 160
                ZombieType.ARMORED -> 145
                ZombieType.HAZMAT_RUNNER -> 140
                ZombieType.EXPLOSIVE -> 135
                ZombieType.RANGED -> 130
                ZombieType.STRONG -> 110
                else -> 45
            }
            if (z.type == ZombieType.EXPLOSIVE) {
                detonateExplosiveZombie(z, alreadyRemoved = true)
            }
            if (!isReplay) {
                val qr = StageQuestCatalog.advance(activeQuests, isSideQuest = false, delta = 1, alreadyClaimedIds = claimedQuestIds)
                activeQuests = qr.quests
                cashEarned += qr.cashEarned
                gemsEarned += qr.gemsEarned
                claimedQuestIds.addAll(qr.newlyClaimedQuestIds)
            }
            if (z.type == ZombieType.BOSS || z.type == ZombieType.COLOSSUS_BOSS) {
                bossDefeated = true
                if (!isReplay) {
                    cashEarned += (if (z.type == ZombieType.COLOSSUS_BOSS) 750 else 450) + stageNumber * 35
                    gemsEarned += (if (z.type == ZombieType.COLOSSUS_BOSS) 7 else 4) + (stageNumber / 5)
                    rarePartsEarned += if (z.type == ZombieType.COLOSSUS_BOSS) 4 else 2
                }
                showBanner(
                    if (z.type == ZombieType.COLOSSUS_BOSS) "تم هزيمة الزعيم العملاق!" else "تم هزيمة الزعيم!",
                    if (z.type == ZombieType.COLOSSUS_BOSS) "COLOSSUS BOSS DEFEATED!" else "BOSS DEFEATED!",
                    3.2f
                )
                soundEngine.playVictory()
            } else {
                // Probabilistic non-guaranteed drop table (ammo / cash / grenade / material / NOTHING)
                rollZombieDrop(z.x, z.z)
            }
        }
    }

    private fun detonateExplosiveZombie(z: SimZombie, alreadyRemoved: Boolean = false) {
        if (!alreadyRemoved) {
            val removed = zombies.remove(z)
            if (!removed) return
        }
        val radius = 5.5f
        soundEngine.playExplosion()
        cameraShake = (cameraShake + 0.72f).coerceAtMost(1.0f)
        onHapticFeedback?.invoke(3)
        effects.add(SimEffect(z.x, 0.5f, z.z, 1.0f, 0.44f, 0.12f, 0.55f, 0.55f, radius))
        val pDist = Math3D.dist2D(playerX, playerZ, z.x, z.z)
        if (pDist <= radius) {
            val falloff = 1f - (pDist / (radius + 0.8f)) * 0.5f
            val blastDmg = (32f * falloff * (1f - equipmentDamageReduction)).coerceAtLeast(2f)
            playerHp = (playerHp - blastDmg).coerceAtLeast(0f)
            damageFlashTimer = 0.34f
        }
        // Chain damage to nearby zombies (copy list to avoid ConcurrentModificationException)
        val nearby = zombies.toList().filter { Math3D.dist2D(z.x, z.z, it.x, it.z) <= radius + it.radius }
        nearby.forEach { other ->
            val falloff = (1f - (Math3D.dist2D(z.x, z.z, other.x, other.z) / (radius + other.radius + 1f)) * 0.45f)
            damageZombie(other, 95f * falloff, isHeadshot = true)
        }
    }

    private fun rollZombieDrop(x: Float, z: Float) {
        if (isReplay) return // Replay awards ZERO extra economic rewards!
        val roll = Random.nextFloat()
        when {
            roll < 0.38f -> return // NOTHING (not guaranteed!)
            roll < 0.62f -> lootItems.add(SimLoot(nextId++, LootKind.AMMO, x, z, 10))
            roll < 0.82f -> lootItems.add(SimLoot(nextId++, LootKind.CASH, x, z, 28 + stageNumber * 6))
            roll < 0.89f -> lootItems.add(SimLoot(nextId++, LootKind.GRENADE, x, z, 1))
            roll < 0.94f -> lootItems.add(SimLoot(nextId++, LootKind.SCRAP, x, z, 1))
            roll < 0.97f -> lootItems.add(SimLoot(nextId++, LootKind.GUNPOWDER, x, z, 1))
            else -> lootItems.add(SimLoot(nextId++, LootKind.HERBS, x, z, 1))
        }
    }

    private fun collectLoot(loot: SimLoot) {
        val cap = profile.effectiveBackpackCapacity()
        val used = currentBagUsedSlots()
        val hasBagSpace = used < cap
        when (loot.kind) {
            LootKind.AMMO -> {
                val addedSlots = ((loot.amount.coerceAtLeast(0) + 11) / 12)
                if (used + addedSlots <= cap || hasBagSpace) {
                    soundEngine.playPickup()
                    val allowed = if (used + addedSlots <= cap) loot.amount else ((cap - used).coerceAtLeast(0) * 12).coerceAtMost(loot.amount)
                    if (allowed > 0) {
                        reserveAmmo[equippedWeapon] = (reserveAmmo[equippedWeapon] ?: 0) + allowed
                    } else {
                        showBanner("الحقيبة ممتلئة! لا يمكن حمل ذخيرة إضافية", "Backpack full! Cannot carry more ammo", 2.0f)
                    }
                } else {
                    showBanner("الحقيبة ممتلئة! لا يمكن حمل ذخيرة إضافية", "Backpack full! Cannot carry more ammo", 2.0f)
                }
                return
            }
            LootKind.CASH -> {
                soundEngine.playPickup()
                if (!isReplay) cashEarned += loot.amount
                return
            }
            LootKind.GRENADE -> {
                if (hasBagSpace) {
                    soundEngine.playPickup()
                    grenades += loot.amount
                } else {
                    showBanner("الحقيبة ممتلئة! لا يمكن حمل قنابل إضافية", "Backpack full! Cannot carry more", 2.0f)
                }
                return
            }
            else -> soundEngine.playPickup()
        }
        when (loot.kind) {
            LootKind.AMMO, LootKind.CASH, LootKind.GRENADE -> Unit
            LootKind.SCRAP -> if (!isReplay) {
                if (hasBagSpace) scrapEarned += loot.amount
                else showBanner("الحقيبة ممتلئة!", "Backpack full!", 1.8f)
            }
            LootKind.GUNPOWDER -> if (!isReplay) {
                if (hasBagSpace) gunpowderEarned += loot.amount
                else showBanner("الحقيبة ممتلئة!", "Backpack full!", 1.8f)
            }
            LootKind.HERBS -> if (!isReplay) {
                if (hasBagSpace) herbsEarned += loot.amount
                else showBanner("الحقيبة ممتلئة!", "Backpack full!", 1.8f)
            }
            LootKind.ELECTRONICS -> if (!isReplay) {
                if (hasBagSpace) electronicsEarned += loot.amount
                else showBanner("الحقيبة ممتلئة!", "Backpack full!", 1.8f)
            }
            LootKind.RARE_PARTS -> if (!isReplay) {
                if (hasBagSpace) rarePartsEarned += loot.amount
                else showBanner("الحقيبة ممتلئة!", "Backpack full!", 1.8f)
            }
            LootKind.TREASURE_CHEST -> {
                if (!isReplay) {
                    val tId = loot.treasureId ?: TreasureId.GOLD_WATCH
                    cashEarned += 90
                    gemsEarned += 1
                    if (hasBagSpace) {
                        treasuresFound[tId.name] = (treasuresFound[tId.name] ?: 0) + 1
                        electronicsEarned += 1
                        showBanner("كنز نادر: ${tId.nameAr} (+90$)", "Rare Treasure: ${tId.nameEn} (+90$)", 2.8f)
                    } else {
                        showBanner("كنز نادر (+90$، الحقيبة ممتلئة للتحفة)", "Treasure (+$90, bag full for relic)", 2.6f)
                    }
                } else {
                    showBanner("صندوق كنز (إعادة: بدون مكافآت)", "Treasure Chest (Replay: No Rewards)", 2.2f)
                }
            }
        }
    }

    private fun spawnZombie(isBoss: Boolean) {
        val clearRadius = if (isBoss) 1.6f else 1.25f
        var zx = playerX
        var zz = playerZ - 26f
        for (attempt in 0 until 12) {
            val angle = Random.nextFloat() * 6.283f
            val dist = if (isBoss) 28f else (20f + Random.nextFloat() * 20f)
            val candX = Math3D.clamp(playerX + cos(angle) * dist, -300f, 420f)
            val candZ = Math3D.clamp(playerZ + sin(angle) * dist, -300f, 300f)
            zx = candX
            zz = candZ
            if (!hitsObstacle(candX, candZ, clearRadius)) break
        }
        val stageScale = 1f + (stageNumber - 1) * 0.16f

        if (isBoss) {
            val isColossus = stageNumber >= 10 && stageNumber % 10 == 0
            val bossType = if (isColossus) ZombieType.COLOSSUS_BOSS else ZombieType.BOSS
            val arch = BossArchetype.forBossStage(stageNumber)
            val variant = ZombieVariantCatalog.pickForSpawn(bossType, stageNumber, nextId)
            val baseBossHp = if (isColossus) 1280f else 850f
            val hp = baseBossHp * stageScale * variant.hpMul
            val bossScale = (if (isColossus) 2.25f else arch.scale) * variant.scaleMul.coerceIn(0.95f, 1.12f)
            zombies.add(
                SimZombie(
                    id = nextId++, type = bossType, bossArchetype = arch, zone = activeZone,
                    x = zx, z = zz, hp = hp, maxHp = hp,
                    speed = (if (isColossus) 3.6f else 4.6f + (stageNumber * 0.06f).coerceAtMost(1.8f)) * variant.speedMul,
                    damage = (if (isColossus) 28f else 18f + stageNumber * 1.1f) * variant.damageMul,
                    radius = if (isColossus) 1.9f else 1.6f, scale = bossScale,
                    variantId = variant.id, variantNameAr = variant.nameAr, variantNameEn = variant.nameEn,
                    tintR = variant.tintR, tintG = variant.tintG, tintB = variant.tintB,
                    glowR = variant.glowR, glowG = variant.glowG, glowB = variant.glowB,
                    attachmentStyle = variant.attachmentStyle
                )
            )
            return
        }

        val r = Random.nextFloat()
        val type = when (activeZone.biomeFamily) {
            BiomeFamily.FOREST -> when {
                stageNumber >= 6 && r > 0.91f -> ZombieType.GIANT
                r > 0.78f -> ZombieType.MUTANT
                r > 0.64f -> ZombieType.BIOME
                r > 0.50f -> ZombieType.RANGED
                r > 0.26f -> ZombieType.FAST
                r > 0.12f -> ZombieType.STRONG
                else -> ZombieType.NORMAL
            }
            BiomeFamily.LAB -> when {
                stageNumber >= 5 && r > 0.88f -> ZombieType.GIANT
                r > 0.76f -> ZombieType.HAZMAT_RUNNER
                r > 0.65f -> ZombieType.MUTANT
                r > 0.55f -> ZombieType.EXPLOSIVE
                r > 0.45f -> ZombieType.RANGED
                r > 0.34f -> ZombieType.HAZARD
                r > 0.22f -> ZombieType.BIOME
                r > 0.11f -> ZombieType.ARMORED
                else -> ZombieType.FAST
            }
            BiomeFamily.MILITARY -> when {
                stageNumber >= 5 && r > 0.87f -> ZombieType.GIANT
                stageNumber >= 3 && r > 0.78f -> ZombieType.HAZMAT_RUNNER
                r > 0.64f -> ZombieType.ARMORED
                r > 0.50f -> ZombieType.EXPLOSIVE
                r > 0.36f -> ZombieType.STRONG
                r > 0.22f -> ZombieType.RANGED
                r > 0.10f -> ZombieType.FAST
                else -> ZombieType.NORMAL
            }
            BiomeFamily.HOSPITAL -> when {
                stageNumber >= 6 && r > 0.90f -> ZombieType.GIANT
                r > 0.76f -> ZombieType.HAZMAT_RUNNER
                r > 0.65f -> ZombieType.RANGED
                r > 0.54f -> ZombieType.EXPLOSIVE
                r > 0.44f -> ZombieType.HAZARD
                r > 0.32f -> ZombieType.MUTANT
                r > 0.18f -> ZombieType.FAST
                r > 0.08f -> ZombieType.STRONG
                else -> ZombieType.NORMAL
            }
            BiomeFamily.INDUSTRIAL -> when {
                stageNumber >= 4 && r > 0.86f -> ZombieType.GIANT
                r > 0.74f -> ZombieType.HAZMAT_RUNNER
                r > 0.62f -> ZombieType.ARMORED
                r > 0.50f -> ZombieType.EXPLOSIVE
                r > 0.38f -> ZombieType.HAZARD
                r > 0.26f -> ZombieType.STRONG
                r > 0.14f -> ZombieType.BIOME
                r > 0.06f -> ZombieType.FAST
                else -> ZombieType.NORMAL
            }
            BiomeFamily.VILLAGE -> when {
                stageNumber >= 6 && r > 0.90f -> ZombieType.GIANT
                r > 0.78f -> ZombieType.RANGED
                r > 0.66f -> ZombieType.EXPLOSIVE
                r > 0.52f -> ZombieType.BIOME
                r > 0.38f -> ZombieType.STRONG
                r > 0.20f -> ZombieType.FAST
                else -> ZombieType.NORMAL
            }
            BiomeFamily.RESTRICTED -> when {
                r > 0.84f -> ZombieType.GIANT
                r > 0.70f -> ZombieType.HAZMAT_RUNNER
                r > 0.58f -> ZombieType.MUTANT
                r > 0.46f -> ZombieType.EXPLOSIVE
                r > 0.34f -> ZombieType.ARMORED
                r > 0.22f -> ZombieType.RANGED
                r > 0.12f -> ZombieType.HAZARD
                else -> ZombieType.FAST
            }
            BiomeFamily.SNOW, BiomeFamily.MOUNTAIN -> when {
                stageNumber >= 5 && r > 0.88f -> ZombieType.GIANT
                r > 0.72f -> ZombieType.ARMORED
                r > 0.56f -> ZombieType.HAZARD
                r > 0.38f -> ZombieType.BIOME
                r > 0.18f -> ZombieType.FAST
                else -> ZombieType.NORMAL
            }
            BiomeFamily.DESERT, BiomeFamily.COAST -> when {
                stageNumber >= 5 && r > 0.88f -> ZombieType.GIANT
                r > 0.72f -> ZombieType.RANGED
                r > 0.54f -> ZombieType.MUTANT
                r > 0.34f -> ZombieType.STRONG
                r > 0.14f -> ZombieType.FAST
                else -> ZombieType.NORMAL
            }
            BiomeFamily.CITY, BiomeFamily.HIGHWAY -> when {
                stageNumber >= 6 && r > 0.90f -> ZombieType.GIANT
                stageNumber >= 4 && r > 0.81f -> ZombieType.HAZMAT_RUNNER
                r > 0.70f -> ZombieType.ARMORED
                r > 0.58f -> ZombieType.EXPLOSIVE
                r > 0.46f -> ZombieType.RANGED
                r > 0.34f -> ZombieType.BIOME
                r > 0.20f -> ZombieType.STRONG
                r > 0.10f -> ZombieType.FAST
                else -> ZombieType.NORMAL
            }
        }
        val (baseHp, baseSpd, baseDmg, scl) = when (type) {
            ZombieType.FAST -> listOf(42f, 6.2f, 8f, 0.92f)
            ZombieType.STRONG -> listOf(125f, 3.6f, 15f, 1.25f)
            ZombieType.EXPLOSIVE -> listOf(72f, 4.9f, 12f, 1.08f)
            ZombieType.BIOME -> listOf(92f, 4.7f, 12f, 1.08f)
            ZombieType.HAZARD -> listOf(110f, 3.9f, 14f, 1.12f)
            ZombieType.ARMORED -> listOf(190f, 3.3f, 17f, 1.32f)
            ZombieType.MUTANT -> listOf(140f, 5.8f, 16f, 1.18f)
            ZombieType.RANGED -> listOf(78f, 3.7f, 11f, 1.04f)
            ZombieType.GIANT -> listOf(260f, 3.0f, 22f, 1.72f)
            ZombieType.HAZMAT_RUNNER -> listOf(84f, 6.9f, 13f, 1.06f)
            ZombieType.COLOSSUS_BOSS -> listOf(620f, 3.1f, 34f, 2.25f)
            else -> listOf(64f, 4.0f, 10f, 1.0f)
        }
        val variant = ZombieVariantCatalog.pickForSpawn(type, stageNumber, nextId)
        val effScale = scl * variant.scaleMul
        val hp = baseHp * stageScale * variant.hpMul
        zombies.add(
            SimZombie(
                id = nextId++, type = type, zone = activeZone,
                x = zx, z = zz, hp = hp, maxHp = hp,
                speed = baseSpd * variant.speedMul,
                damage = baseDmg * variant.damageMul,
                radius = 0.65f * effScale, scale = effScale,
                variantId = variant.id, variantNameAr = variant.nameAr, variantNameEn = variant.nameEn,
                tintR = variant.tintR, tintG = variant.tintG, tintB = variant.tintB,
                glowR = variant.glowR, glowG = variant.glowG, glowB = variant.glowB,
                attachmentStyle = variant.attachmentStyle
            )
        )
    }

    private fun hitsObstacle(cx: Float, cz: Float, r: Float): Boolean {
        val list = obstaclesByZone[activeZone] ?: return false
        for (i in list.indices) {
            if (list[i].overlapsCircle(cx, cz, r)) return true
        }
        return false
    }

    private fun showBanner(ar: String, en: String, duration: Float) {
        bannerAr = ar
        bannerEn = en
        bannerTimer = duration
    }

    private fun finishMatch(victory: Boolean) {
        finished = true
        val stageCash = if (victory && !isReplay) (110 + stageNumber * 40) else 0
        val stageGems = if (victory && !isReplay) (if (isBossStage) 3 else 1) else 0
        // Conserve BOTH magazine ammo and reserve ammo so bullets are never lost on match end
        val totalAmmoLeft = ownedWeapons.associate { w ->
            w.name to ((magAmmo[w] ?: 0) + (reserveAmmo[w] ?: 0)).coerceAtLeast(0)
        }
        val summary = SimMatchSummary(
            victory = victory,
            stage = stageNumber,
            isReplay = isReplay,
            isBossStage = isBossStage,
            bossDefeated = bossDefeated,
            kills = kills,
            cashEarned = if (isReplay) 0 else (cashEarned + stageCash),
            gemsEarned = if (isReplay) 0 else (gemsEarned + stageGems),
            scrapEarned = if (isReplay) 0 else scrapEarned,
            gunpowderEarned = if (isReplay) 0 else gunpowderEarned,
            herbsEarned = if (isReplay) 0 else herbsEarned,
            electronicsEarned = if (isReplay) 0 else electronicsEarned,
            rarePartsEarned = if (isReplay) 0 else rarePartsEarned,
            treasuresFound = if (isReplay) emptyMap() else treasuresFound.toMap(),
            ammoRemaining = totalAmmoLeft,
            grenadesRemaining = grenades,
            foodRationsRemaining = vitals.foodRations,
            waterBottlesRemaining = vitals.waterBottles,
            medkitsRemaining = medkits,
            score = score
        )
        lastSummary = summary
        if (victory) soundEngine.playVictory()
        onSummaryReady(summary)
    }

    fun snapshot(fps: Int): HudSnapshot {
        synchronized(lock) {
            val w = equippedWeapon
            val boss = zombies.firstOrNull { it.type == ZombieType.BOSS }
            val nearChest = lootItems.any {
                it.kind == LootKind.TREASURE_CHEST && Math3D.dist2D(playerX, playerZ, it.x, it.z) <= 5.2f
            }
            return HudSnapshot(
                hp = playerHp.toInt(),
                maxHp = playerMaxHp.toInt(),
                stamina = stamina,
                stage = stageNumber,
                isReplay = isReplay,
                zone = activeZone,
                wave = wave,
                totalWaves = totalWaves,
                zombiesRemaining = zombies.size + pendingSpawns,
                equippedWeapon = w,
                ammoInMag = magAmmo[w] ?: 0,
                ammoMaxMag = w.effectiveMagSize(profile.upgradeLevel(w, UpgradeStat.MAG_SIZE)),
                ammoReserve = reserveAmmo[w] ?: 0,
                reloading = reloading,
                reloadProgress = if (reloading && reloadDuration > 0f) 1f - (reloadTimer / reloadDuration) else 0f,
                grenades = grenades,
                medkits = medkits,
                kills = kills,
                score = score,
                cashSession = if (isReplay) 0 else cashEarned,
                bossActive = boss != null,
                bossNameAr = boss?.bossArchetype?.nameAr ?: "",
                bossNameEn = boss?.bossArchetype?.nameEn ?: "",
                bossHp = boss?.hp ?: 0f,
                bossMaxHp = boss?.maxHp ?: 1f,
                interactPromptVisible = nearChest,
                playerX = playerX,
                playerZ = playerZ,
                playerYaw = playerYaw,
                characterBodyYaw = characterBodyYaw,
                radarZombies = zombies.take(20).map { Triple(it.x - playerX, it.z - playerZ, it.type == ZombieType.BOSS) },
                radarLoot = lootItems.filter { it.kind == LootKind.TREASURE_CHEST }.map { (it.x - playerX) to (it.z - playerZ) },
                radarAllies = remotePlayers.map { (it.x.toFloat() - playerX) to (it.z.toFloat() - playerZ) },
                fps = fps,
                bannerMessageAr = if (bannerTimer > 0f) bannerAr else "",
                bannerMessageEn = if (bannerTimer > 0f) bannerEn else "",
                paused = paused,
                finishedSummary = lastSummary,
                ownedWeapons = ownedWeapons,
                isOnlineRoom = isOnlineRoom,
                isPvpMode = isPvpMode,
                isCoopMode = isCoopMode,
                localTeam = localTeam,
                remoteHud = remotePlayers.map {
                    RemotePlayerHud(
                        userId = it.userId,
                        displayName = it.displayName,
                        team = it.team,
                        hp = it.hp.toInt(),
                        maxHp = it.maxHp.toInt().coerceAtLeast(1),
                        score = it.score.toInt(),
                        alive = it.alive
                    )
                },
                isAiming = inputAiming,
                aimBlend = aimBlend,
                isSprinting = inputSprinting,
                isMoving = isMovingNow,
                isJumping = playerY > 0.05f,
                isCrouching = isCrouching,
                isFiring = inputFiring,
                hitMarkerActive = hitMarkerTimer > 0f,
                hitMarkerHeadshot = hitMarkerHeadshot && hitMarkerTimer > 0f,
                targetLocked = targetLocked,
                headshotBannerActive = headshotBannerTimer > 0f,
                targetFps = targetFps,
                graphicsTier = graphicsTier,
                bagUsedSlots = currentBagUsedSlots(),
                bagCapacity = profile.backpack().capacity,
                scrapSession = scrapEarned,
                gunpowderSession = gunpowderEarned,
                herbsSession = herbsEarned,
                electronicsSession = electronicsEarned,
                rarePartsSession = rarePartsEarned,
                treasuresCount = treasuresFound.values.sum(),
                totalKillsTarget = kills + zombies.size + pendingSpawns,
                weaponAmmoPairs = ownedWeapons.associateWith { wp -> (magAmmo[wp] ?: 0) to (reserveAmmo[wp] ?: 0) },
                cameraPitch = cameraPitch,
                hunger = vitals.hunger,
                thirst = vitals.thirst,
                energy = vitals.energy,
                foodRations = vitals.foodRations,
                waterBottles = vitals.waterBottles,
                activeQuestsCount = activeQuests.size,
                completedQuestsCount = activeQuests.count { it.completed }
            )
        }
    }

    /** Thread-safe immutable copy of active render lists consumed exclusively by GLThread. */
    fun captureRenderSnapshot(): RenderFrameSnapshot {
        synchronized(lock) {
            return RenderFrameSnapshot(
                zombies = zombies.map { it.copy() },
                fallenZombies = fallenZombies.map { it.copy() },
                lootItems = lootItems.map { it.copy() },
                projectiles = projectiles.map { it.copy() },
                effects = effects.map { it.copy() },
                tracers = tracers.map { it.copy() },
                remotePlayers = remotePlayers.toList()
            )
        }
    }
}

data class RenderFrameSnapshot(
    val zombies: List<SimZombie>,
    val fallenZombies: List<FallenZombie>,
    val lootItems: List<SimLoot>,
    val projectiles: List<SimProjectile>,
    val effects: List<SimEffect>,
    val tracers: List<SimTracer>,
    val remotePlayers: List<RoomPlayerState>
)
