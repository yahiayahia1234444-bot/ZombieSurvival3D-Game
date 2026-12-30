package com.example.engine

import com.example.data.CrashDiagnostics
import com.example.game.inventory.InventoryManager
import com.example.game.model.BackpackTier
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
import com.example.game.tutorial.TutorialTargetKind
import com.example.game.tutorial.TutorialWorldTarget
import kotlin.math.abs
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
    var amount: Int,
    val treasureId: TreasureId? = null,
    val weaponId: WeaponId? = null,
    var pickupCooldown: Float = 0f,
    val isPlayerDropped: Boolean = false,
    var bobPhase: Float = Random.nextFloat() * 6.28f
)

enum class LootKind {
    AMMO, CASH, GRENADE, MEDKIT, FOOD, WATER, SCRAP, GUNPOWDER, HERBS, ELECTRONICS, TREASURE_CHEST, RARE_PARTS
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
    val score: Int,
    val scrapDelta: Int = 0,
    val gunpowderDelta: Int = 0,
    val herbsDelta: Int = 0,
    val electronicsDelta: Int = 0,
    val rarePartsDelta: Int = 0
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
    val interactPromptAr: String = "تفاعل / كنز",
    val interactPromptEn: String = "Interact / Loot",
    val inWater: Boolean = false,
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
    val bagTier: BackpackTier = BackpackTier.STARTER,
    val bagUsedSlots: Int = 0,
    val bagCapacity: Int = 35,
    val bagWeightKg: Float = 0f,
    val bagMaxWeightKg: Float = 28f,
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
    val scrapInBag: Int = 0,
    val gunpowderInBag: Int = 0,
    val herbsInBag: Int = 0,
    val electronicsInBag: Int = 0,
    val rarePartsInBag: Int = 0,
    val droppedLootCount: Int = 0,
    val activeQuestsCount: Int = 0,
    val completedQuestsCount: Int = 0,
    val tutMovedDistance: Float = 0f,
    val tutCameraTurnedDeg: Float = 0f,
    val tutSprinted: Boolean = false,
    val tutJumped: Boolean = false,
    val tutFiredCount: Int = 0,
    val tutReloaded: Boolean = false,
    val tutUsedMedkit: Boolean = false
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
    @Volatile var isCustomGraphics: Boolean = false
    @Volatile var renderScaleOverride: Float = -1f
    @Volatile var aoEnabled: Boolean = true
    @Volatile var antiAliasingEnabled: Boolean = true
    @Volatile var lodScale: Float = 1.0f
    @Volatile var fogQualityOverride: Int = -1
    @Volatile var isMovingNow: Boolean = false
    @Volatile var tutorialTargetKindName: String = ""
    @Volatile var tutMovedDistance: Float = 0f
    @Volatile var tutCameraTurnedDeg: Float = 0f
    @Volatile var tutSprinted: Boolean = false
    @Volatile var tutJumped: Boolean = false
    @Volatile var tutFiredCount: Int = 0
    @Volatile var tutReloaded: Boolean = false
    @Volatile var tutUsedMedkit: Boolean = false
    var isBossStage: Boolean = false
        private set

    var playerGender: SurvivorGender = SurvivorGender.BOY
    var playerCharacter: CharacterPreset = CharacterPreset.FARES_TACTICAL
    @Volatile var equippedBackpackTier: BackpackTier = BackpackTier.STARTER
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
    @Volatile var playerGroundY: Float = 0f
    @Volatile var inWaterNow: Boolean = false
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
    var scrapDelta: Int = 0
    var gunpowderDelta: Int = 0
    var herbsDelta: Int = 0
    var electronicsDelta: Int = 0
    var rarePartsDelta: Int = 0
    private var bagFullBannerCooldown: Float = 0f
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
    private var worldDetailObstaclesByZone = mutableMapOf<ZoneId, List<AabbObstacle>>()
    var onZoneMeshRequested: ((ZoneId) -> Unit)? = null
    var onHapticFeedback: ((Int) -> Unit)? = null
    var onPvpHit: ((targetUid: String, damage: Int) -> Unit)? = null
    private var lastSummary: SimMatchSummary? = null

    private fun findClearGroundPos(x: Float, z: Float, radius: Float, zone: ZoneId = activeZone): Pair<Float, Float> {
        val obs = obstaclesByZone[zone] ?: return x to z
        if (obs.none { it.overlapsCircle(x, z, radius) }) return x to z
        for (ring in 1..6) {
            val dist = ring * 1.4f
            for (step in 0 until 8) {
                val ang = step * (Math.PI.toFloat() * 0.25f) + ring * 0.35f
                val cx = x + cos(ang) * dist
                val cz = z + sin(ang) * dist
                if (obs.none { it.overlapsCircle(cx, cz, radius) }) {
                    return cx to cz
                }
            }
        }
        return x to z
    }

    fun setZoneObstacles(zone: ZoneId, obs: List<AabbObstacle>) {
        synchronized(lock) {
            obstaclesByZone[zone] = obs
            // Push any already-spawned loot or chests cleanly out of vehicles/walls/props
            for (i in lootItems.indices) {
                val loot = lootItems[i]
                val pad = if (loot.kind == LootKind.TREASURE_CHEST) 1.2f else 0.75f
                if (Math3D.dist2D(loot.x, loot.z, zone.centerX, zone.centerZ) <= 130f &&
                    obs.any { it.overlapsCircle(loot.x, loot.z, pad) }
                ) {
                    val (cx, cz) = findClearGroundPos(loot.x, loot.z, pad, zone)
                    lootItems[i] = loot.copy(x = cx, z = cz)
                }
            }
        }
    }

    fun setWorldDetailObstacles(zone: ZoneId, obs: List<AabbObstacle>) {
        synchronized(lock) {
            worldDetailObstaclesByZone[zone] = obs
        }
    }

    fun getActiveObstacles(): List<AabbObstacle> {
        synchronized(lock) {
            val base = obstaclesByZone[activeZone] ?: emptyList()
            val extra = worldDetailObstaclesByZone[activeZone] ?: emptyList()
            return if (extra.isEmpty()) base else base + extra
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
            isCustomGraphics = settings.isCustomGraphics
            renderScaleOverride = settings.renderScaleOverride
            aoEnabled = settings.aoEnabled
            antiAliasingEnabled = settings.antiAliasingEnabled
            lodScale = settings.lodScale.coerceIn(0.5f, 1.35f)
            fogQualityOverride = settings.fogQualityOverride.coerceIn(-1, 2)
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
            EnterableBuildingSystem.getOrCreate(activeZone, graphicsTier)
            EnterableBuildingSystem.resetInteractiveState(activeZone)
            activeEnvironment = StageEnvironmentCatalog.forStage(stageNumber)
            dayTimeHours = activeEnvironment.timeOfDayStart
            playerCharacter = p.characterPreset()
            playerGender = playerCharacter.gender
            equippedBackpackTier = p.backpack()
            playerX = activeZone.centerX
            playerZ = activeZone.centerZ + 4f
            playerY = 0f
            playerGroundY = 0f
            inWaterNow = false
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
            tutMovedDistance = 0f
            tutCameraTurnedDeg = 0f
            tutSprinted = false
            tutJumped = false
            tutFiredCount = 0
            tutReloaded = false
            tutUsedMedkit = false
            score = 0
            cashEarned = 0
            gemsEarned = 0
            scrapEarned = 0
            gunpowderEarned = 0
            herbsEarned = 0
            electronicsEarned = 0
            rarePartsEarned = 0
            scrapDelta = 0
            gunpowderDelta = 0
            herbsDelta = 0
            electronicsDelta = 0
            rarePartsDelta = 0
            bagFullBannerCooldown = 0f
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
            tutCameraTurnedDeg += (abs(dxDeg) + abs(dyDeg)) * sens
        }
    }

    fun jump() {
        synchronized(lock) {
            if (!paused && !finished && playerY <= playerGroundY + 0.08f) {
                isCrouching = false
                playerVy = 8.6f
                tutJumped = true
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
            tutReloaded = true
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
            tutUsedMedkit = true
            soundEngine.playHeal()
            showBanner("تم استخدام العلاج +55", "Medkit used +55 HP", 1.8f)
        }
    }

    fun interactNearest() {
        if (!chestOpening.compareAndSet(false, true)) return
        try {
            synchronized(lock) {
                if (paused || finished) return
                // 1) Interactive enterable building door or lootable interior container
                val bInt = EnterableBuildingSystem.findNearestInteraction(activeZone, playerX, playerZ, playerY)
                if (bInt != null) {
                    when (bInt) {
                        is BuildingInteraction.ToggleDoor -> {
                            val opened = EnterableBuildingSystem.toggleDoor(bInt.door)
                            soundEngine.playWeaponSwap()
                            showBanner(
                                if (opened) "تم فتح الباب" else "تم إغلاق الباب",
                                if (opened) "Door opened" else "Door closed",
                                1.6f
                            )
                            return
                        }
                        is BuildingInteraction.LootContainer -> {
                            val c = bInt.container
                            if (!c.looted) {
                                c.looted = true
                                val w = equippedWeapon
                                when (c.kind) {
                                    InteriorContainerKind.FRIDGE -> {
                                        vitals = vitals.copy(
                                            foodRations = vitals.foodRations + 1,
                                            waterBottles = vitals.waterBottles + 1
                                        )
                                        showBanner("وجدت طعاماً وماءً في الثلاجة!", "Found Food & Water in Fridge!", 2.2f)
                                    }
                                    InteriorContainerKind.LOCKER -> {
                                        reserveAmmo[w] = (reserveAmmo[w] ?: 0) + 24
                                        grenades += 1
                                        showBanner("وجدت ذخيرة وقنبلة في الخزانة!", "Found Ammo & Grenade in Locker!", 2.2f)
                                    }
                                    InteriorContainerKind.DESK -> {
                                        cashEarned += 85
                                        electronicsEarned += 2
                                        showBanner("وجدت نقوداً (+85$) وإلكترونيات!", "Found +\$85 & Electronics in Desk!", 2.2f)
                                    }
                                    InteriorContainerKind.CRATE -> {
                                        scrapEarned += 3
                                        gunpowderEarned += 2
                                        reserveAmmo[w] = (reserveAmmo[w] ?: 0) + 18
                                        showBanner("وجدت موارد وذخيرة في الصندوق!", "Found Supplies & Ammo in Crate!", 2.2f)
                                    }
                                    InteriorContainerKind.CABINET -> {
                                        medkits += 1
                                        herbsEarned += 2
                                        showBanner("وجدت حقيبة علاج وأعشاباً في الخزانة!", "Found Medkit & Herbs in Cabinet!", 2.2f)
                                    }
                                }
                                soundEngine.playPickup()
                                return
                            }
                        }
                    }
                }
                // 2) Nearby world treasure chest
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

    /**
     * Drops a real item out of the player's inventory onto the 3D world floor in front of the player.
     * Enforces exact quantity conservation: subtracts from live bag state and spawns a [SimLoot]
     * marked [SimLoot.isPlayerDropped] with a brief pickup cooldown so it never snaps straight back.
     */
    fun dropItem(kind: LootKind, amount: Int, weaponId: WeaponId? = null): Boolean {
        synchronized(lock) {
            if (finished || amount <= 0) return false
            val targetWeapon = weaponId ?: equippedWeapon
            val actualQty: Int = when (kind) {
                LootKind.AMMO -> {
                    val res = reserveAmmo[targetWeapon] ?: 0
                    val mag = magAmmo[targetWeapon] ?: 0
                    val have = res + mag
                    val qty = amount.coerceIn(0, have)
                    if (qty <= 0) return false
                    val fromReserve = minOf(res, qty)
                    reserveAmmo[targetWeapon] = res - fromReserve
                    val remainingFromMag = qty - fromReserve
                    if (remainingFromMag > 0) {
                        magAmmo[targetWeapon] = (mag - remainingFromMag).coerceAtLeast(0)
                    }
                    qty
                }
                LootKind.MEDKIT -> {
                    val qty = amount.coerceIn(0, medkits)
                    if (qty <= 0) return false
                    medkits -= qty
                    qty
                }
                LootKind.GRENADE -> {
                    val qty = amount.coerceIn(0, grenades)
                    if (qty <= 0) return false
                    grenades -= qty
                    qty
                }
                LootKind.FOOD -> {
                    val qty = amount.coerceIn(0, vitals.foodRations)
                    if (qty <= 0) return false
                    vitals = vitals.copy(foodRations = vitals.foodRations - qty)
                    qty
                }
                LootKind.WATER -> {
                    val qty = amount.coerceIn(0, vitals.waterBottles)
                    if (qty <= 0) return false
                    vitals = vitals.copy(waterBottles = vitals.waterBottles - qty)
                    qty
                }
                LootKind.SCRAP -> {
                    val have = liveMaterialTotal(LootKind.SCRAP)
                    val qty = amount.coerceIn(0, have)
                    if (qty <= 0) return false
                    scrapDelta -= qty
                    qty
                }
                LootKind.GUNPOWDER -> {
                    val have = liveMaterialTotal(LootKind.GUNPOWDER)
                    val qty = amount.coerceIn(0, have)
                    if (qty <= 0) return false
                    gunpowderDelta -= qty
                    qty
                }
                LootKind.HERBS -> {
                    val have = liveMaterialTotal(LootKind.HERBS)
                    val qty = amount.coerceIn(0, have)
                    if (qty <= 0) return false
                    herbsDelta -= qty
                    qty
                }
                LootKind.ELECTRONICS -> {
                    val have = liveMaterialTotal(LootKind.ELECTRONICS)
                    val qty = amount.coerceIn(0, have)
                    if (qty <= 0) return false
                    electronicsDelta -= qty
                    qty
                }
                LootKind.RARE_PARTS -> {
                    val have = liveMaterialTotal(LootKind.RARE_PARTS)
                    val qty = amount.coerceIn(0, have)
                    if (qty <= 0) return false
                    rarePartsDelta -= qty
                    qty
                }
                LootKind.CASH, LootKind.TREASURE_CHEST -> return false
            }

            val fx = Math3D.forwardX(playerYaw)
            val fz = Math3D.forwardZ(playerYaw)
            val dropDist = 2.25f
            val candX = playerX + fx * dropDist
            val candZ = playerZ + fz * dropDist
            val safeX = if (hitsObstacle(candX, candZ, 0.55f)) playerX + fx * 1.15f else candX
            val safeZ = if (hitsObstacle(candX, candZ, 0.55f)) playerZ + fz * 1.15f else candZ

            lootItems.add(
                SimLoot(
                    id = nextId++,
                    kind = kind,
                    x = safeX,
                    z = safeZ,
                    amount = actualQty,
                    weaponId = if (kind == LootKind.AMMO) targetWeapon else null,
                    pickupCooldown = 1.6f,
                    isPlayerDropped = true
                )
            )
            effects.add(SimEffect(safeX, 0.14f, safeZ, 0.15f, 0.90f, 1.0f, 0.55f, 0.55f, 1.35f))
            soundEngine.playWeaponSwap()
            val labelAr = lootLabelAr(kind, targetWeapon)
            val labelEn = lootLabelEn(kind, targetWeapon)
            showBanner("تم إسقاط $actualQty × $labelAr على الأرض", "Dropped $actualQty × $labelEn on ground", 2.2f)
            return true
        }
    }

    private fun liveMaterialTotal(kind: LootKind): Int = when (kind) {
        LootKind.SCRAP -> (profile.scrap + scrapEarned + scrapDelta).toInt().coerceAtLeast(0)
        LootKind.GUNPOWDER -> (profile.gunpowder + gunpowderEarned + gunpowderDelta).toInt().coerceAtLeast(0)
        LootKind.HERBS -> (profile.herbs + herbsEarned + herbsDelta).toInt().coerceAtLeast(0)
        LootKind.ELECTRONICS -> (profile.electronics + electronicsEarned + electronicsDelta).toInt().coerceAtLeast(0)
        LootKind.RARE_PARTS -> (profile.rareParts + rarePartsEarned + rarePartsDelta).toInt().coerceAtLeast(0)
        else -> 0
    }

    private fun lootLabelAr(kind: LootKind, w: WeaponId?): String = when (kind) {
        LootKind.AMMO -> "ذخيرة ${w?.nameAr ?: ""}".trim()
        LootKind.MEDKIT -> "حقيبة علاج"
        LootKind.GRENADE -> "قنبلة"
        LootKind.FOOD -> "طعام"
        LootKind.WATER -> "ماء"
        LootKind.SCRAP -> "خردة"
        LootKind.GUNPOWDER -> "بارود"
        LootKind.HERBS -> "أعشاب"
        LootKind.ELECTRONICS -> "إلكترونيات"
        LootKind.RARE_PARTS -> "قطع نادرة"
        LootKind.CASH -> "نقود"
        LootKind.TREASURE_CHEST -> "كنز"
    }

    private fun lootLabelEn(kind: LootKind, w: WeaponId?): String = when (kind) {
        LootKind.AMMO -> "${w?.nameEn ?: ""} Ammo".trim()
        LootKind.MEDKIT -> "Medkit"
        LootKind.GRENADE -> "Grenade"
        LootKind.FOOD -> "Food"
        LootKind.WATER -> "Water"
        LootKind.SCRAP -> "Scrap"
        LootKind.GUNPOWDER -> "Gunpowder"
        LootKind.HERBS -> "Herbs"
        LootKind.ELECTRONICS -> "Electronics"
        LootKind.RARE_PARTS -> "Rare Parts"
        LootKind.CASH -> "Cash"
        LootKind.TREASURE_CHEST -> "Treasure"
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
            if (v == 0) 0 else (v + 59) / 60
        } + magAmmo.values.sumOf {
            val v = it.coerceAtLeast(0)
            if (v == 0) 0 else (v + 59) / 60
        }
        val totalMats = liveMaterialTotal(LootKind.SCRAP) +
            liveMaterialTotal(LootKind.GUNPOWDER) +
            liveMaterialTotal(LootKind.HERBS) +
            liveMaterialTotal(LootKind.ELECTRONICS) +
            liveMaterialTotal(LootKind.RARE_PARTS)
        val matCount = if (totalMats <= 0) 0 else (totalMats + 24) / 25
        val medSlots = if (medkits <= 0) 0 else (medkits + 4) / 5
        val nadeSlots = if (grenades <= 0) 0 else (grenades + 4) / 5
        val foodWaterTotal = vitals.foodRations + vitals.waterBottles
        val foodWaterSlots = if (foodWaterTotal <= 0) 0 else (foodWaterTotal + 5) / 6
        return (ownedWeapons.size * 2) + medSlots + nadeSlots + foodWaterSlots + ammoSlots + matCount + tCount
    }

    fun currentBagWeightKg(): Float {
        val weaponKg = ownedWeapons.size * InventoryManager.WEAPON_WEIGHT_KG
        val ammoKg = (reserveAmmo.entries + magAmmo.entries).sumOf { (w, cnt) ->
            (cnt.coerceAtLeast(0) * w.ammoWeight).toDouble()
        }.toFloat()
        val consumablesKg = medkits * InventoryManager.MEDKIT_WEIGHT_KG +
            grenades * InventoryManager.GRENADE_WEIGHT_KG +
            vitals.foodRations * InventoryManager.FOOD_WEIGHT_KG +
            vitals.waterBottles * InventoryManager.WATER_WEIGHT_KG
        val matsKg = (
            liveMaterialTotal(LootKind.SCRAP) +
                liveMaterialTotal(LootKind.GUNPOWDER) +
                liveMaterialTotal(LootKind.HERBS) +
                liveMaterialTotal(LootKind.ELECTRONICS) +
                liveMaterialTotal(LootKind.RARE_PARTS)
            ) * InventoryManager.MATERIAL_WEIGHT_KG
        val treasureKg = (profile.treasures.values.sum() + treasuresFound.values.sum().toLong()) *
            InventoryManager.TREASURE_WEIGHT_KG
        return weaponKg + ammoKg + consumablesKg + matsKg + treasureKg
    }

    fun maxBagWeightKg(): Float = InventoryManager.maxWeightKgFor(profile)

    fun step(rawDt: Float) {
        val dt = rawDt.coerceIn(0.001f, 0.05f)
        synchronized(lock) {
            if (paused || finished) return

            if (bannerTimer > 0f) bannerTimer = (bannerTimer - dt).coerceAtLeast(0f)
            if (bagFullBannerCooldown > 0f) bagFullBannerCooldown = (bagFullBannerCooldown - dt).coerceAtLeast(0f)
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
                val prevX = playerX
                val prevZ = playerZ
                if (!hitsObstacle(nextX, playerZ, 0.65f, playerY)) playerX = nextX
                if (!hitsObstacle(playerX, nextZ, 0.65f, playerY)) playerZ = nextZ
                val stepDist = Math3D.dist2D(prevX, prevZ, playerX, playerZ)
                if (stepDist > 0.001f) tutMovedDistance += stepDist
                if (sprintingNow && stepDist > 0.01f) tutSprinted = true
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

            // Smooth hinged door animations inside enterable buildings
            EnterableBuildingSystem.updateDoors(activeZone, dt)

            // Floor height including multi-floor stairs and interior slabs
            playerGroundY = EnterableBuildingSystem.groundHeightAt(activeZone, playerX, playerZ, playerY)
            if (playerY > playerGroundY || playerVy != 0f) {
                playerY += playerVy * dt
                playerVy -= 22f * dt
                if (playerY <= playerGroundY) {
                    playerY = playerGroundY
                    playerVy = 0f
                }
            } else if (playerY < playerGroundY) {
                playerY = playerGroundY
            }
            inWaterNow = playerY <= playerGroundY + 0.15f &&
                EnvironmentWeatherSystem.isInWater(activeZone, playerX, playerZ) != null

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

            // 5b. Smooth Soft Collision separation (prevents zombie-zombie & zombie-player clipping without jitter)
            applySoftCollisions(dt)

            // Fallen zombies collapse animation timer
            val fzIt = fallenZombies.iterator()
            while (fzIt.hasNext()) {
                val fzItem = fzIt.next()
                fzItem.life -= dt
                if (fzItem.life <= 0f) fzIt.remove()
            }

            // 6. Auto-pickup non-chest loot (NEVER delete items left unpicked when bag is full!)
            val lootIt = lootItems.iterator()
            while (lootIt.hasNext()) {
                val l = lootIt.next()
                l.bobPhase += dt * 3.2f
                if (l.pickupCooldown > 0f) {
                    l.pickupCooldown = (l.pickupCooldown - dt).coerceAtLeast(0f)
                    continue
                }
                if (l.kind != LootKind.TREASURE_CHEST && Math3D.dist2D(playerX, playerZ, l.x, l.z) < 2.1f) {
                    if (collectLoot(l)) {
                        lootIt.remove()
                    }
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

    /**
     * Applies damped elastic radial separation so zombies never stack inside each other
     * or clip inside the player torso/camera, while keeping movement smooth and obstacle-safe.
     * Exposed internally for unit tests.
     */
    internal fun applySoftCollisions(dt: Float) {
        val count = zombies.size
        if (count == 0) return
        val stepGain = (dt * 7.5f).coerceIn(0.08f, 0.45f)
        val playerRadius = 0.56f
        val maxPushPerTick = 0.34f

        // Zombie <-> Zombie separation (Bosses & heavies carry higher mass so crowds flow around them)
        for (i in 0 until count) {
            val a = zombies[i]
            val massA = when (a.type) {
                ZombieType.BOSS -> 4.0f
                ZombieType.GIANT -> 2.8f
                ZombieType.ARMORED, ZombieType.STRONG -> 1.8f
                else -> 1.0f
            }
            for (j in i + 1 until count) {
                val b = zombies[j]
                val dx = b.x - a.x
                val dz = b.z - a.z
                val minDist = (a.radius + b.radius) * 0.92f
                val distSq = dx * dx + dz * dz
                if (distSq >= minDist * minDist) continue
                val dist = sqrt(distSq)
                val nx: Float
                val nz: Float
                if (dist > 0.0005f) {
                    nx = dx / dist
                    nz = dz / dist
                } else {
                    val angle = ((a.id * 37 + b.id * 91) % 360) * (Math.PI.toFloat() / 180f)
                    nx = cos(angle)
                    nz = sin(angle)
                }
                val overlap = (minDist - dist).coerceAtMost(minDist)
                val massB = when (b.type) {
                    ZombieType.BOSS -> 4.0f
                    ZombieType.GIANT -> 2.8f
                    ZombieType.ARMORED, ZombieType.STRONG -> 1.8f
                    else -> 1.0f
                }
                val totalMass = massA + massB
                val pushA = (overlap * (massB / totalMass) * stepGain).coerceAtMost(maxPushPerTick)
                val pushB = (overlap * (massA / totalMass) * stepGain).coerceAtMost(maxPushPerTick)

                val ax = a.x - nx * pushA
                val az = a.z - nz * pushA
                if (!hitsObstacle(ax, a.z, a.radius)) a.x = ax
                if (!hitsObstacle(a.x, az, a.radius)) a.z = az

                val bx = b.x + nx * pushB
                val bz = b.z + nz * pushB
                if (!hitsObstacle(bx, b.z, b.radius)) b.x = bx
                if (!hitsObstacle(b.x, bz, b.radius)) b.z = bz
            }
        }

        // Player <-> Zombie separation (keeps zombies right outside melee contact without sliding through player)
        for (i in 0 until count) {
            val z = zombies[i]
            val dx = z.x - playerX
            val dz = z.z - playerZ
            val minDist = z.radius + playerRadius
            val distSq = dx * dx + dz * dz
            if (distSq >= minDist * minDist) continue
            val dist = sqrt(distSq)
            val nx: Float
            val nz: Float
            if (dist > 0.0005f) {
                nx = dx / dist
                nz = dz / dist
            } else {
                nx = Math3D.forwardX(playerYaw)
                nz = Math3D.forwardZ(playerYaw)
            }
            val overlap = (minDist - dist).coerceAtMost(minDist)
            val zPush = (overlap * 0.78f * stepGain * 1.4f).coerceAtMost(maxPushPerTick)
            val pPush = (overlap * 0.22f * stepGain).coerceAtMost(0.10f)

            val zx = z.x + nx * zPush
            val zz = z.z + nz * zPush
            if (!hitsObstacle(zx, z.z, z.radius)) z.x = zx
            if (!hitsObstacle(z.x, zz, z.radius)) z.z = zz

            val px = playerX - nx * pPush
            val pz = playerZ - nz * pPush
            if (!hitsObstacle(px, playerZ, playerRadius)) playerX = px
            if (!hitsObstacle(playerX, pz, playerRadius)) playerZ = pz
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
        var best = maxDist
        val obs = obstaclesByZone[activeZone]
        if (obs != null) {
            for (i in obs.indices) {
                val d = Math3D.rayAabbIntersectDistance3D(ox, oy, oz, dx, dy, dz, obs[i], best)
                if (d != null && d < best) best = d
            }
        }
        val extra = worldDetailObstaclesByZone[activeZone]
        if (extra != null) {
            for (i in extra.indices) {
                val d = Math3D.rayAabbIntersectDistance3D(ox, oy, oz, dx, dy, dz, extra[i], best)
                if (d != null && d < best) best = d
            }
        }
        val buildingDist = EnterableBuildingSystem.nearestHitDistance(activeZone, ox, oy, oz, dx, dy, dz, best)
        if (buildingDist < best) best = buildingDist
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
        tutFiredCount++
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
        if (roll < 0.38f) return // NOTHING (not guaranteed!)
        val (cx, cz) = findClearGroundPos(x, z, 0.75f)
        when {
            roll < 0.62f -> lootItems.add(SimLoot(nextId++, LootKind.AMMO, cx, cz, 10))
            roll < 0.82f -> lootItems.add(SimLoot(nextId++, LootKind.CASH, cx, cz, 28 + stageNumber * 6))
            roll < 0.89f -> lootItems.add(SimLoot(nextId++, LootKind.GRENADE, cx, cz, 1))
            roll < 0.94f -> lootItems.add(SimLoot(nextId++, LootKind.SCRAP, cx, cz, 1))
            roll < 0.97f -> lootItems.add(SimLoot(nextId++, LootKind.GUNPOWDER, cx, cz, 1))
            else -> lootItems.add(SimLoot(nextId++, LootKind.HERBS, cx, cz, 1))
        }
    }

    private fun notifyBagFullOnce(ar: String, en: String) {
        if (bagFullBannerCooldown <= 0f) {
            showBanner(ar, en, 1.9f)
            bagFullBannerCooldown = 2.0f
        }
    }

    /**
     * Picks up [loot] respecting BOTH backpack slot capacity AND max carry weight.
     * Returns true ONLY when the entire stack was collected (safe to remove from world).
     * Partial fits decrement [loot.amount] and leave the rest untouched on the ground.
     * Player-dropped items are always recoverable even in replay stages.
     */
    private fun collectLoot(loot: SimLoot): Boolean {
        val cap = equippedBackpackTier.capacity.coerceAtLeast(1)
        val maxKg = maxBagWeightKg().coerceAtLeast(1f)
        val used = currentBagUsedSlots()
        val usedKg = currentBagWeightKg()
        val freeSlots = (cap - used).coerceAtLeast(0)
        val freeKg = (maxKg - usedKg).coerceAtLeast(0f)
        val qty = loot.amount.coerceAtLeast(0)
        if (qty <= 0) return true

        val canGainResource = !isReplay || loot.isPlayerDropped

        return when (loot.kind) {
            LootKind.AMMO -> {
                val w = loot.weaponId ?: equippedWeapon
                val maxByWeight = if (w.ammoWeight > 0f) ((freeKg + 0.01f) / w.ammoWeight).toInt().coerceAtLeast(0) else qty
                val maxBySlots = (freeSlots * 12).coerceAtLeast(0)
                val take = minOf(qty, maxBySlots, maxByWeight)
                if (take <= 0) {
                    notifyBagFullOnce("الحقيبة ممتلئة! بقيت الذخيرة على الأرض", "Backpack full! Ammo stayed on ground")
                    false
                } else {
                    reserveAmmo[w] = (reserveAmmo[w] ?: 0) + take
                    loot.amount -= take
                    soundEngine.playPickup()
                    if (loot.isPlayerDropped) {
                        showBanner("تم التقاط +$take ذخيرة (${w.nameAr})", "Picked up +$take ${w.nameEn} ammo", 1.8f)
                    }
                    loot.amount <= 0
                }
            }
            LootKind.CASH -> {
                soundEngine.playPickup()
                if (!isReplay) cashEarned += qty
                true
            }
            LootKind.MEDKIT -> {
                val maxByWeight = ((freeKg + 0.01f) / InventoryManager.MEDKIT_WEIGHT_KG).toInt().coerceAtLeast(0)
                val take = minOf(qty, freeSlots, maxByWeight)
                if (take <= 0) {
                    notifyBagFullOnce("الحقيبة ممتلئة! بقيت حقيبة العلاج على الأرض", "Backpack full! Medkit stayed on ground")
                    false
                } else {
                    medkits += take
                    loot.amount -= take
                    soundEngine.playPickup()
                    showBanner("تم التقاط +$take حقيبة علاج", "Picked up +$take Medkit", 1.8f)
                    loot.amount <= 0
                }
            }
            LootKind.GRENADE -> {
                val maxByWeight = ((freeKg + 0.01f) / InventoryManager.GRENADE_WEIGHT_KG).toInt().coerceAtLeast(0)
                val take = minOf(qty, freeSlots, maxByWeight)
                if (take <= 0) {
                    notifyBagFullOnce("الحقيبة ممتلئة! بقيت القنابل على الأرض", "Backpack full! Grenade stayed on ground")
                    false
                } else {
                    grenades += take
                    loot.amount -= take
                    soundEngine.playPickup()
                    if (loot.isPlayerDropped) {
                        showBanner("تم التقاط +$take قنبلة", "Picked up +$take Grenade", 1.8f)
                    }
                    loot.amount <= 0
                }
            }
            LootKind.FOOD -> {
                val maxByWeight = ((freeKg + 0.01f) / InventoryManager.FOOD_WEIGHT_KG).toInt().coerceAtLeast(0)
                val maxBySlots = (freeSlots * 2).coerceAtLeast(if (freeKg >= InventoryManager.FOOD_WEIGHT_KG) 1 else 0)
                val take = minOf(qty, maxBySlots, maxByWeight)
                if (take <= 0) {
                    notifyBagFullOnce("الحقيبة ممتلئة! بقي الطعام على الأرض", "Backpack full! Food stayed on ground")
                    false
                } else {
                    vitals = vitals.copy(foodRations = vitals.foodRations + take)
                    loot.amount -= take
                    soundEngine.playPickup()
                    showBanner("تم التقاط +$take طعام", "Picked up +$take Food", 1.8f)
                    loot.amount <= 0
                }
            }
            LootKind.WATER -> {
                val maxByWeight = ((freeKg + 0.01f) / InventoryManager.WATER_WEIGHT_KG).toInt().coerceAtLeast(0)
                val maxBySlots = (freeSlots * 2).coerceAtLeast(if (freeKg >= InventoryManager.WATER_WEIGHT_KG) 1 else 0)
                val take = minOf(qty, maxBySlots, maxByWeight)
                if (take <= 0) {
                    notifyBagFullOnce("الحقيبة ممتلئة! بقي الماء على الأرض", "Backpack full! Water stayed on ground")
                    false
                } else {
                    vitals = vitals.copy(waterBottles = vitals.waterBottles + take)
                    loot.amount -= take
                    soundEngine.playPickup()
                    showBanner("تم التقاط +$take ماء", "Picked up +$take Water", 1.8f)
                    loot.amount <= 0
                }
            }
            LootKind.SCRAP, LootKind.GUNPOWDER, LootKind.HERBS, LootKind.ELECTRONICS, LootKind.RARE_PARTS -> {
                if (!canGainResource) return true
                val maxByWeight = ((freeKg + 0.01f) / InventoryManager.MATERIAL_WEIGHT_KG).toInt().coerceAtLeast(0)
                val maxBySlots = (freeSlots * 3).coerceAtLeast(if (freeKg >= InventoryManager.MATERIAL_WEIGHT_KG) 1 else 0)
                val take = minOf(qty, maxBySlots, maxByWeight)
                if (take <= 0) {
                    notifyBagFullOnce("الحقيبة ممتلئة! بقيت الموارد على الأرض", "Backpack full! Resource stayed on ground")
                    false
                } else {
                    if (loot.isPlayerDropped) {
                        when (loot.kind) {
                            LootKind.SCRAP -> scrapDelta += take
                            LootKind.GUNPOWDER -> gunpowderDelta += take
                            LootKind.HERBS -> herbsDelta += take
                            LootKind.ELECTRONICS -> electronicsDelta += take
                            LootKind.RARE_PARTS -> rarePartsDelta += take
                            else -> Unit
                        }
                    } else {
                        when (loot.kind) {
                            LootKind.SCRAP -> scrapEarned += take
                            LootKind.GUNPOWDER -> gunpowderEarned += take
                            LootKind.HERBS -> herbsEarned += take
                            LootKind.ELECTRONICS -> electronicsEarned += take
                            LootKind.RARE_PARTS -> rarePartsEarned += take
                            else -> Unit
                        }
                    }
                    loot.amount -= take
                    soundEngine.playPickup()
                    if (loot.isPlayerDropped) {
                        showBanner("تم التقاط +$take ${lootLabelAr(loot.kind, null)}", "Picked up +$take ${lootLabelEn(loot.kind, null)}", 1.8f)
                    }
                    loot.amount <= 0
                }
            }
            LootKind.TREASURE_CHEST -> {
                soundEngine.playPickup()
                if (!isReplay) {
                    val tId = loot.treasureId ?: TreasureId.GOLD_WATCH
                    cashEarned += 90
                    gemsEarned += 1
                    if (freeSlots > 0 && freeKg >= InventoryManager.TREASURE_WEIGHT_KG) {
                        treasuresFound[tId.name] = (treasuresFound[tId.name] ?: 0) + 1
                        electronicsEarned += 1
                        showBanner("كنز نادر: ${tId.nameAr} (+90$)", "Rare Treasure: ${tId.nameEn} (+90$)", 2.8f)
                    } else {
                        showBanner("كنز نادر (+90$، الحقيبة ممتلئة للتحفة)", "Treasure (+$90, bag full for relic)", 2.6f)
                    }
                } else {
                    showBanner("صندوق كنز (إعادة: بدون مكافآت)", "Treasure Chest (Replay: No Rewards)", 2.2f)
                }
                true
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

    private fun hitsObstacle(cx: Float, cz: Float, r: Float, entityY: Float = 0f): Boolean {
        val list = obstaclesByZone[activeZone]
        if (list != null) {
            for (i in list.indices) {
                if (list[i].overlapsCircle(cx, cz, r)) return true
            }
        }
        val extra = worldDetailObstaclesByZone[activeZone]
        if (extra != null) {
            for (i in extra.indices) {
                if (extra[i].overlapsCircle(cx, cz, r)) return true
            }
        }
        return EnterableBuildingSystem.blocksCircle(activeZone, cx, cz, entityY, r)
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
            score = score,
            scrapDelta = scrapDelta,
            gunpowderDelta = gunpowderDelta,
            herbsDelta = herbsDelta,
            electronicsDelta = electronicsDelta,
            rarePartsDelta = rarePartsDelta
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
            val nearBuildingInt = EnterableBuildingSystem.findNearestInteraction(activeZone, playerX, playerZ, playerY)
            val promptAr = if (nearBuildingInt != null) EnterableBuildingSystem.promptLabel(nearBuildingInt, true) else "تفاعل / كنز"
            val promptEn = if (nearBuildingInt != null) EnterableBuildingSystem.promptLabel(nearBuildingInt, false) else "Interact / Loot"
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
                interactPromptVisible = nearChest || nearBuildingInt != null,
                interactPromptAr = promptAr,
                interactPromptEn = promptEn,
                inWater = inWaterNow,
                playerX = playerX,
                playerZ = playerZ,
                playerYaw = playerYaw,
                characterBodyYaw = characterBodyYaw,
                radarZombies = zombies.take(20).map { Triple(it.x - playerX, it.z - playerZ, it.type == ZombieType.BOSS) },
                radarLoot = lootItems.filter { it.kind == LootKind.TREASURE_CHEST || it.isPlayerDropped }.map { (it.x - playerX) to (it.z - playerZ) },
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
                bagTier = equippedBackpackTier,
                bagUsedSlots = currentBagUsedSlots(),
                bagCapacity = equippedBackpackTier.capacity,
                bagWeightKg = currentBagWeightKg(),
                bagMaxWeightKg = maxBagWeightKg(),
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
                scrapInBag = liveMaterialTotal(LootKind.SCRAP),
                gunpowderInBag = liveMaterialTotal(LootKind.GUNPOWDER),
                herbsInBag = liveMaterialTotal(LootKind.HERBS),
                electronicsInBag = liveMaterialTotal(LootKind.ELECTRONICS),
                rarePartsInBag = liveMaterialTotal(LootKind.RARE_PARTS),
                droppedLootCount = lootItems.count { it.isPlayerDropped },
                activeQuestsCount = activeQuests.size,
                completedQuestsCount = activeQuests.count { it.completed },
                tutMovedDistance = tutMovedDistance,
                tutCameraTurnedDeg = tutCameraTurnedDeg,
                tutSprinted = tutSprinted,
                tutJumped = tutJumped,
                tutFiredCount = tutFiredCount,
                tutReloaded = tutReloaded,
                tutUsedMedkit = tutUsedMedkit
            )
        }
    }

    private fun computeTutorialNavTargetLocked(): TutorialWorldTarget? {
        val want = tutorialTargetKindName
        if (want.isBlank() || finished) return null
        return when (want) {
            TutorialTargetKind.LOOT.name, TutorialTargetKind.WEAPON.name -> {
                val nearest = lootItems.minByOrNull { Math3D.dist2D(playerX, playerZ, it.x, it.z) }
                if (nearest != null) {
                    TutorialWorldTarget(
                        x = nearest.x,
                        z = nearest.z,
                        kind = if (want == TutorialTargetKind.WEAPON.name) TutorialTargetKind.WEAPON else TutorialTargetKind.LOOT,
                        labelAr = "هدف الموارد",
                        labelEn = "Loot Crate"
                    )
                } else {
                    TutorialWorldTarget(
                        x = activeZone.centerX,
                        z = activeZone.centerZ - 10f,
                        kind = TutorialTargetKind.OBJECTIVE,
                        labelAr = "نقطة الهدف",
                        labelEn = "Objective"
                    )
                }
            }
            TutorialTargetKind.ZOMBIE.name -> {
                val z = zombies.minByOrNull { Math3D.dist2D(playerX, playerZ, it.x, it.z) } ?: return null
                TutorialWorldTarget(
                    x = z.x,
                    z = z.z,
                    kind = TutorialTargetKind.ZOMBIE,
                    labelAr = "زومبي",
                    labelEn = "Zombie"
                )
            }
            else -> null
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
                remotePlayers = remotePlayers.toList(),
                tutorialNavTarget = computeTutorialNavTargetLocked()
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
    val remotePlayers: List<RoomPlayerState>,
    val tutorialNavTarget: TutorialWorldTarget? = null
)
