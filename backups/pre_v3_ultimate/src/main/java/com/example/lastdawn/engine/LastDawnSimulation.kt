package com.example.lastdawn.engine

import com.example.engine.Math3D
import com.example.engine.SoundEngine
import com.example.game.model.BackpackTier
import com.example.game.model.CharacterPreset
import com.example.game.model.WeaponId
import com.example.lastdawn.data.LastDawnSaveData
import com.example.lastdawn.model.LastDawnWeaponBridge
import com.example.lastdawn.model.BuildingKind
import com.example.lastdawn.model.CompanionDef
import com.example.lastdawn.model.CompanionOrder
import com.example.lastdawn.model.DialogueChoiceDef
import com.example.lastdawn.model.DoorLockType
import com.example.lastdawn.model.DynamicWorldEvent
import com.example.lastdawn.model.EnterableBuildingDef
import com.example.lastdawn.model.LastDawnEnding
import com.example.lastdawn.model.LastDawnQuestDef
import com.example.lastdawn.model.LastDawnSkill
import com.example.lastdawn.model.LastDawnStoryCatalog
import com.example.lastdawn.model.LastDawnSurvivalCatalog
import com.example.lastdawn.model.LastDawnVehicleState
import com.example.lastdawn.model.LastDawnWeather
import com.example.lastdawn.model.LastDawnWorldBounds
import com.example.lastdawn.model.LastDawnWorldCatalog
import com.example.lastdawn.model.LastDawnZombieType
import com.example.lastdawn.model.LootContainerDef
import com.example.lastdawn.model.NpcDef
import com.example.lastdawn.model.QuestStatus
import com.example.lastdawn.model.SettlementFacility
import com.example.lastdawn.model.WildlifeDef
import com.example.lastdawn.model.WorldPropInstance
import com.example.lastdawn.model.WorldSecretDef
import com.example.lastdawn.model.ZombieAiState
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/** Lightweight pooled zombie runtime entity inside the active streaming neighborhood. */
data class RuntimeZombie(
    val id: Int,
    val type: LastDawnZombieType,
    var x: Float,
    var z: Float,
    var yaw: Float,
    var hp: Int,
    var maxHp: Int,
    var aiState: ZombieAiState = ZombieAiState.IDLE_PATROL,
    var targetX: Float = x,
    var targetZ: Float = z,
    var searchTimer: Float = 0f,
    var attackCooldown: Float = 0f,
    var insideBuildingId: String? = null,
    var floor: Int = 0,
    var animPhase: Float = 0f,
    var bossPhase: Int = 1
)

data class RuntimeTracer(
    val x1: Float, val y1: Float, val z1: Float,
    val x2: Float, val y2: Float, val z2: Float,
    var life: Float,
    val isPlasma: Boolean = false
)

data class RuntimeExplosion(
    val x: Float,
    val y: Float,
    val z: Float,
    var life: Float,
    val maxLife: Float,
    val radius: Float
)

enum class InteractPromptKind {
    NONE,
    ENTER_BUILDING,
    EXIT_BUILDING,
    USE_STAIRS,
    LOOT_CONTAINER,
    TALK_NPC,
    MOUNT_VEHICLE,
    COLLECT_SECRET,
    RESOLVE_EVENT
}

data class InteractPrompt(
    val kind: InteractPromptKind = InteractPromptKind.NONE,
    val targetId: String = "",
    val labelAr: String = "",
    val labelEn: String = "",
    val lockedReasonAr: String? = null,
    val lockedReasonEn: String? = null
)

data class LastDawnHudSnapshot(
    val worldX: Float = LastDawnWorldBounds.ORIGIN_X,
    val worldZ: Float = LastDawnWorldBounds.ORIGIN_Z,
    val yaw: Float = 0f,
    val sectorLabel: String = "250,250",
    val activeSectorCount: Int = 9,
    val regionId: String = "new_dawn",
    val regionNameAr: String = "مستوطنة الفجر الجديد",
    val regionNameEn: String = "New Dawn Settlement",
    val dangerLevel: Int = 1,
    val insideBuildingId: String? = null,
    val insideBuildingNameAr: String? = null,
    val insideBuildingNameEn: String? = null,
    val currentFloor: Int = 0,
    val hp: Float = 100f,
    val maxHp: Float = 100f,
    val stamina: Float = 100f,
    val hunger: Float = 100f,
    val thirst: Float = 100f,
    val cash: Int = 350,
    val level: Int = 1,
    val xp: Int = 0,
    val nextLevelXp: Int = 180,
    val skillPoints: Int = 1,
    val ammoInMag: Int = 12,
    val magSize: Int = 12,
    val ammoReserve: Int = 60,
    val equippedWeaponId: String = "w_red9",
    val isCrouching: Boolean = false,
    val isSprinting: Boolean = false,
    val mountedVehicleId: String? = null,
    val mountedVehicleFuel: Float = 0f,
    val mountedVehicleMaxFuel: Float = 100f,
    val mountedVehicleDurability: Float = 0f,
    val mountedVehicleMaxDurability: Float = 100f,
    val mountedVehicleEngineOn: Boolean = false,
    val mountedVehicleSpeedKmh: Int = 0,
    val timeOfDayHours: Float = 8.5f,
    val dayNumber: Int = 1,
    val weather: LastDawnWeather = LastDawnWeather.CLEAR,
    val activeZombieCount: Int = 0,
    val nearbyBossNameAr: String? = null,
    val nearbyBossNameEn: String? = null,
    val nearbyBossHp: Int = 0,
    val nearbyBossMaxHp: Int = 1,
    val nearbyBossPhase: Int = 1,
    val interactPrompt: InteractPrompt = InteractPrompt(),
    val activeQuestTitleAr: String = "",
    val activeQuestTitleEn: String = "",
    val activeQuestProgress: String = "",
    val activeEvent: DynamicWorldEvent? = null,
    val toastAr: String? = null,
    val toastEn: String? = null,
    val activeCompanionId: String? = "comp_layla",
    val companionOrder: CompanionOrder = CompanionOrder.FOLLOW,
    val playerY: Float = 0f,
    val headlightsOn: Boolean = false,
    val zombiesKilled: Int = 0,
    val achievedEnding: LastDawnEnding? = null,
    // v2.7.0 Overhaul HUD fields
    val fps: Int = 60,
    val isAiming: Boolean = false,
    val isPaused: Boolean = false,
    val equippedWeaponNameAr: String = "بندقية AK-47",
    val equippedWeaponNameEn: String = "AK-47 Rifle",
    val secondaryWeaponId: String = "w_red9",
    val secondaryAmmoInMag: Int = 12,
    val secondaryAmmoReserve: Int = 60,
    val medkitCount: Int = 2,
    val foodCount: Int = 4,
    val waterCount: Int = 4,
    val grenadeCount: Int = 4,
    val totalBagItems: Int = 0,
    val bagCapacity: Int = 32,
    val zombiesRemaining: Int = 0,
    val cameraAngleMode: Int = 0,
    val recoilKick: Float = 0f,
    val muzzleFlashActive: Boolean = false,
    val activeQuestDescAr: String = "",
    val activeQuestDescEn: String = "",
    val stageCode: String = "STG 1 - W1/2",
    // v2.8.0 Classic-Synced Character, Weapons & Aiming
    val activeCharacterPreset: CharacterPreset = CharacterPreset.FARES_TACTICAL,
    val activeBackpackTier: BackpackTier = BackpackTier.STARTER,
    val equippedClassicWeapon: WeaponId = WeaponId.AK_47,
    val secondaryClassicWeapon: WeaponId = WeaponId.RED9,
    val activeWeaponSlot: Int = 1,
    val cameraPitchDeg: Float = 0f,
    val reloadProgress: Float = 0f
)

/**
 * Real-time simulation engine for THE LAST DAWN – OPEN WORLD SURVIVAL.
 * Handles 300,000 × 300,000 sector streaming, enterable building interiors, doors/keys/quests,
 * vehicle driving/fuel/repair/trunk, noise-aware zombie AI, companion AI, wildlife,
 * day/night + weather, crafting, skills, settlement builder, LIVING WORLD, and WORLD SECRETS.
 */
class LastDawnSimulation(
    initialState: LastDawnSaveData = LastDawnSaveData(),
    private val soundEngine: SoundEngine? = null,
    var onToast: ((ar: String, en: String) -> Unit)? = null,
    var onStateChanged: ((LastDawnSaveData) -> Unit)? = null
) {
    @Volatile var state: LastDawnSaveData = initialState
        private set

    // Input state written by Compose touch HUD and read by GL/sim thread
    @Volatile var moveX: Float = 0f
    @Volatile var moveY: Float = 0f
    @Volatile var lookYawDelta: Float = 0f
    @Volatile var sprinting: Boolean = false
    @Volatile var crouching: Boolean = false
    @Volatile var firingHeld: Boolean = false
    @Volatile var pedalThrottle: Float = 0f
    @Volatile var pedalSteer: Float = 0f
    @Volatile var brakeHeld: Boolean = false
    @Volatile var weatherOverride: LastDawnWeather? = null
    @Volatile var isArabic: Boolean = true
    @Volatile var isAiming: Boolean = false
    @Volatile var isPaused: Boolean = false
    @Volatile var fps: Int = 60

    // v2.8.0 Classic profile choices (read-only sync; never modifies classic save or Firestore!)
    @Volatile var activeCharacterPreset: CharacterPreset = CharacterPreset.FARES_TACTICAL
    @Volatile var activeBackpackTier: BackpackTier = BackpackTier.STARTER
    @Volatile var primaryClassicWeapon: WeaponId = LastDawnWeaponBridge.toClassicWeaponId(initialState.equippedWeaponId)
    @Volatile var secondaryClassicWeapon: WeaponId = LastDawnWeaponBridge.toClassicWeaponId(initialState.secondaryWeaponId)
    @Volatile var activeWeaponSlot: Int = 1
    @Volatile var cameraPitchDeg: Float = 0f
    @Volatile var lastMuzzleWorldX: Float = initialState.worldX
    @Volatile var lastMuzzleWorldY: Float = 1.38f
    @Volatile var lastMuzzleWorldZ: Float = initialState.worldZ
    @Volatile var hasMuzzleSample: Boolean = false
    private var classicProfileSyncedOnce: Boolean = false

    // Live runtime world entities (managed per streaming neighborhood)
    val zombies = ArrayList<RuntimeZombie>(32)
    val tracers = ArrayList<RuntimeTracer>(12)
    val explosions = ArrayList<RuntimeExplosion>(8)
    val wildlife = ArrayList<WildlifeDef>(10)
    val streamedProps = ArrayList<WorldPropInstance>(240)
    private val loadedSectorKeys = HashSet<String>()
    private var lastCenterSectorKey = ""
    private var nextZombieId = 1

    // Combat & timers
    var ammoInMag: Int = LastDawnSurvivalCatalog.weaponById(initialState.equippedWeaponId).magSize
        private set
    var secondaryAmmoInMag: Int = LastDawnSurvivalCatalog.weaponById(initialState.secondaryWeaponId).magSize
        private set
    var recoilKick: Float = 0f
        private set
    private var fireCooldown = 0f
    private var reloadTimer = 0f
    val currentReloadProgress: Float
        get() = if (reloadTimer > 0f) (1f - (reloadTimer / 1.25f)).coerceIn(0f, 1f) else 0f
    private var footstepTimer = 0f
    private var rainSoundTimer = 0f
    private var companionHealTimer = 10f
    private var companionAttackTimer = 1.5f
    private var companionScavengeTimer = 14f
    private var passiveBaseTimer = 25f
    private var eventSpawnTimer = 18f
    private var vehicleSpeed = 0f
    private var toastTimer = 0f
    private var lastToastAr: String? = null
    private var lastToastEn: String? = null
    var playerY: Float = 0f
        private set
    private var playerVy: Float = 0f
    var playerAnimPhase: Float = 0f
        private set
    var muzzleFlashTimer: Float = 0f
        private set

    var companionX: Float = initialState.worldX - 2.4f
        private set
    var companionZ: Float = initialState.worldZ - 1.8f
        private set
    var companionYaw: Float = initialState.yaw
        private set

    private val rng = Random(2026)

    init {
        val weapon = LastDawnSurvivalCatalog.weaponById(state.equippedWeaponId)
        ammoInMag = weapon.magSize.coerceAtMost(maxOf(weapon.magSize, state.inventory["ammo"] ?: weapon.magSize))
        ensureStreamingAroundPlayer(force = true)
        spawnInitialWildlife()
    }

    fun loadState(data: LastDawnSaveData) {
        synchronized(this) {
            state = data
            val weapon = LastDawnSurvivalCatalog.weaponById(data.equippedWeaponId)
            val secWeapon = LastDawnSurvivalCatalog.weaponById(data.secondaryWeaponId)
            ammoInMag = weapon.magSize.coerceAtMost(maxOf(1, data.inventory["ammo"] ?: weapon.magSize))
            secondaryAmmoInMag = secWeapon.magSize.coerceAtMost(maxOf(1, data.inventory["ammo"] ?: secWeapon.magSize))
            companionX = data.worldX - 2.4f
            companionZ = data.worldZ - 1.8f
            vehicleSpeed = 0f
            recoilKick = 0f
            explosions.clear()
            zombies.clear()
            ensureStreamingAroundPlayer(force = true)
            soundEngine?.isIndoor = data.insideBuildingId != null
        }
    }

    fun exportState(): LastDawnSaveData = synchronized(this) { state }

    private fun pushToast(ar: String, en: String) {
        lastToastAr = ar
        lastToastEn = en
        toastTimer = 3.2f
        onToast?.invoke(ar, en)
    }

    private fun addLivingLog(entry: String) {
        val nextLog = (state.livingWorldLog + entry).takeLast(35)
        state = state.copy(livingWorldLog = nextLog)
    }

    fun step(dtRaw: Float): LastDawnHudSnapshot = synchronized(this) {
        val dt = dtRaw.coerceIn(0.001f, 0.05f)
        if (toastTimer > 0f) {
            toastTimer = (toastTimer - dt).coerceAtLeast(0f)
            if (toastTimer == 0f) { lastToastAr = null; lastToastEn = null }
        }
        if (isPaused) {
            val curRegion = LastDawnWorldCatalog.regionAt(state.worldX, state.worldZ)
            return@synchronized buildHudSnapshot(curRegion)
        }
        if (muzzleFlashTimer > 0f) muzzleFlashTimer = (muzzleFlashTimer - dt).coerceAtLeast(0f)
        if (recoilKick > 0f) recoilKick = (recoilKick - dt * 5.2f).coerceAtLeast(0f)
        if (fireCooldown > 0f) fireCooldown -= dt
        if (reloadTimer > 0f) {
            reloadTimer -= dt
            if (reloadTimer <= 0f) finishReload()
        }

        // Camera rotation
        if (abs(lookYawDelta) > 0.0001f) {
            state = state.copy(yaw = (state.yaw + lookYawDelta) % 360f)
            lookYawDelta = 0f
        }

        // Day/night cycle (1 game hour ≈ 45 real seconds) + weather
        updateTimeAndWeather(dt)

        // Survival vitals & movement (on foot vs inside vehicle)
        val mountedId = state.mountedVehicleId
        if (mountedId != null) {
            stepVehicleDriving(dt, mountedId)
        } else {
            stepPlayerOnFoot(dt)
        }

        // Streaming 3×3 sectors in 300,000 × 300,000 grid
        ensureStreamingAroundPlayer(force = false)

        // Check region discovery + objective progress
        val curRegion = LastDawnWorldCatalog.regionAt(state.worldX, state.worldZ)
        if (curRegion.id !in state.discoveredRegions) {
            state = state.copy(discoveredRegions = state.discoveredRegions + curRegion.id)
            addLivingLog("Discovered region: ${curRegion.nameEn}")
            gainXp(45)
            pushToast("اكتشفت منطقة جديدة: ${curRegion.nameAr} (+45 XP)", "Discovered: ${curRegion.nameEn} (+45 XP)")
            advanceObjective("REACH_REGION", curRegion.id, 1)
        }

        // Weapon firing
        if (firingHeld && mountedId == null) {
            tryFireWeapon()
        }

        // Zombie AI, Companion AI, Wildlife, Dynamic Events, Settlement passive yield
        stepZombies(dt)
        stepCompanion(dt)
        stepWildlife(dt)
        stepTracers(dt)
        stepExplosions(dt)
        stepDynamicEvents(dt)
        stepSettlementPassive(dt)

        // Update indoor audio attenuation
        soundEngine?.isIndoor = state.insideBuildingId != null

        buildHudSnapshot(curRegion)
    }

    private fun updateTimeAndWeather(dt: Float) {
        var nextHour = state.timeOfDayHours + dt * (1f / 45f)
        var nextDay = state.dayNumber
        if (nextHour >= 24f) {
            nextHour -= 24f
            nextDay += 1
        }
        val activeWeather = weatherOverride ?: state.weather
        if (activeWeather == LastDawnWeather.RAIN || activeWeather == LastDawnWeather.STORM) {
            rainSoundTimer -= dt
            if (rainSoundTimer <= 0f) {
                soundEngine?.playRainPulse()
                if (activeWeather == LastDawnWeather.STORM && rng.nextFloat() < 0.25f) {
                    soundEngine?.playThunder()
                }
                rainSoundTimer = 1.6f
            }
        }
        if (weatherOverride == null && nextDay != state.dayNumber) {
            val roll = LastDawnWeather.entries.random(rng)
            state = state.copy(timeOfDayHours = nextHour, dayNumber = nextDay, weather = roll)
        } else {
            state = state.copy(timeOfDayHours = nextHour, dayNumber = nextDay)
        }
    }

    private fun stepPlayerOnFoot(dt: Float) {
        val len = hypot(moveX, moveY)
        val wantMove = len > 0.08f
        val effectiveSprint = sprinting && wantMove && !crouching && state.stamina > 4f
        val speed = when {
            crouching -> 3.6f
            effectiveSprint -> 8.8f
            else -> 6.0f
        }
        val yawRad = Math.toRadians(state.yaw.toDouble()).toFloat()
        val fwdX = sin(yawRad)
        val fwdZ = -cos(yawRad)
        val rightX = cos(yawRad)
        val rightZ = sin(yawRad)
        var nextX = state.worldX
        var nextZ = state.worldZ
        if (wantMove) {
            val nx = (moveX / len.coerceAtLeast(1f))
            val ny = (moveY / len.coerceAtLeast(1f))
            nextX += (fwdX * ny + rightX * nx) * speed * dt
            nextZ += (fwdZ * ny + rightZ * nx) * speed * dt
            playerAnimPhase += dt * (if (effectiveSprint) 11f else 7f)
            footstepTimer -= dt
            if (footstepTimer <= 0f) {
                soundEngine?.playFootstep(if (state.insideBuildingId != null) "CONCRETE" else "GRASS", effectiveSprint)
                footstepTimer = if (effectiveSprint) 0.28f else if (crouching) 0.56f else 0.42f
                val stealthLvl = state.skillLevels[LastDawnSkill.STEALTH.name] ?: 1
                val stepNoise = (if (effectiveSprint) 18f else if (crouching) 4f else 10f) * (1f - (stealthLvl - 1) * 0.12f).coerceAtLeast(0.4f)
                alertZombiesByNoise(nextX, nextZ, stepNoise)
            }
        }

        // Constrain inside current building walls if indoors!
        val insideId = state.insideBuildingId
        if (insideId != null) {
            val b = LastDawnWorldCatalog.buildingById(insideId)
            if (b != null) {
                val minX = b.worldX - b.width * 0.5f + 0.9f
                val maxX = b.worldX + b.width * 0.5f - 0.9f
                val minZ = b.worldZ - b.depth * 0.5f + 0.9f
                val maxZ = b.worldZ + b.depth * 0.5f - 0.9f
                nextX = nextX.coerceIn(minX, maxX)
                nextZ = nextZ.coerceIn(minZ, maxZ)
            }
        } else {
            nextX = LastDawnWorldBounds.clampWorld(nextX)
            nextZ = LastDawnWorldBounds.clampWorld(nextZ)
        }

        // Vertical jump physics (gravity + clean ground clamp)
        if (playerY > 0f || playerVy > 0f) {
            playerY += playerVy * dt
            playerVy -= 21f * dt
            if (playerY <= 0f) {
                playerY = 0f
                playerVy = 0f
                soundEngine?.playFootstep(if (state.insideBuildingId != null) "CONCRETE" else "GRASS", false)
            }
        }

        val nextStamina = when {
            effectiveSprint -> (state.stamina - 14f * dt).coerceAtLeast(0f)
            else -> (state.stamina + 11f * dt).coerceAtMost(100f)
        }
        val nextHunger = (state.hunger - 0.08f * dt * (if (effectiveSprint) 1.5f else 1f)).coerceAtLeast(0f)
        val nextThirst = (state.thirst - 0.11f * dt * (if (effectiveSprint) 1.5f else 1f)).coerceAtLeast(0f)
        var nextHp = state.hp
        if (nextHunger <= 0f || nextThirst <= 0f) {
            nextHp = (nextHp - 1.2f * dt).coerceAtLeast(1f)
        } else if (state.insideBuildingId == null && LastDawnWorldCatalog.regionAt(nextX, nextZ).id == "new_dawn") {
            val infirmaryLvl = state.settlementLevels[SettlementFacility.INFIRMARY.id] ?: 1
            if (nextHp < state.maxHp) nextHp = (nextHp + (0.6f + infirmaryLvl * 0.45f) * dt).coerceAtMost(state.maxHp)
        }
        state = state.copy(worldX = nextX, worldZ = nextZ, stamina = nextStamina, hunger = nextHunger, thirst = nextThirst, hp = nextHp)
    }

    fun jump(): Boolean = synchronized(this) {
        if (state.mountedVehicleId != null || playerY > 0.02f || state.stamina < 8f) return false
        playerVy = 7.8f
        crouching = false
        state = state.copy(stamina = (state.stamina - 8f).coerceAtLeast(0f))
        return true
    }

    fun swapWeapon(): String = synchronized(this) {
        val list = LastDawnSurvivalCatalog.weapons.map { it.id }.filter { it in state.ownedWeapons }
        if (list.size <= 1) return state.equippedWeaponId
        val curIdx = list.indexOf(state.equippedWeaponId).coerceAtLeast(0)
        val nextId = list[(curIdx + 1) % list.size]
        buyOrEquipWeapon(nextId)
        val w = LastDawnSurvivalCatalog.weaponById(nextId)
        pushToast("تم التبديل إلى: ${w.nameAr}", "Switched to: ${w.nameEn}")
        return nextId
    }

    fun cycleCompanionOrder(): CompanionOrder = synchronized(this) {
        val current = runCatching { CompanionOrder.valueOf(state.companionOrder) }.getOrDefault(CompanionOrder.FOLLOW)
        val next = CompanionOrder.entries[(current.ordinal + 1) % CompanionOrder.entries.size]
        state = state.copy(companionOrder = next.name)
        pushToast("أمر الرفيق: ${next.labelAr}", "Companion Order: ${next.labelEn}")
        onStateChanged?.invoke(state)
        return next
    }

    fun toggleHeadlights() = synchronized(this) {
        state = state.copy(headlightsOn = !state.headlightsOn)
        onStateChanged?.invoke(state)
    }

    fun markIntroSeen() = synchronized(this) {
        if (!state.introSeen) {
            state = state.copy(introSeen = true)
            onStateChanged?.invoke(state)
        }
    }

    fun setCameraDistance(dist: Float) = synchronized(this) {
        state = state.copy(cameraDistance = dist.coerceIn(3.2f, 14.5f))
        onStateChanged?.invoke(state)
    }

    fun setCameraSensitivity(sens: Float) = synchronized(this) {
        state = state.copy(cameraSensitivity = sens.coerceIn(0.08f, 0.55f))
        onStateChanged?.invoke(state)
    }

    /** Matches classic mode's exact touch camera rotation (drag UP -> look UP / +pitchDeg, drag RIGHT -> turn RIGHT / +simYaw). */
    fun rotateCamera(dxPx: Float, dyPx: Float) = synchronized(this) {
        val sensScale = (state.cameraSensitivity / 0.22f).coerceIn(0.4f, 2.2f)
        val baseSens = if (isAiming) 0.16f else 0.26f
        val sens = baseSens * sensScale
        state = state.copy(yaw = (state.yaw + dxPx * sens) % 360f)
        cameraPitchDeg = Math3D.clamp(cameraPitchDeg - dyPx * (sens * 0.62f), -26f, 34f)
    }

    /**
     * Reads the player's actual selections from the classic profile & control settings without
     * mutating or overwriting the classic profile, economy, or open-world progression.
     */
    fun applyClassicPlayerPreferences(
        preset: CharacterPreset,
        backpackTier: BackpackTier,
        primaryWeapon: WeaponId,
        secondaryWeapon: WeaponId,
        cameraSensitivity: Float,
        buttonScale: Float
    ) = synchronized(this) {
        activeCharacterPreset = preset
        activeBackpackTier = backpackTier
        state = state.copy(
            cameraSensitivity = (cameraSensitivity * 0.22f).coerceIn(0.08f, 0.55f),
            hudButtonScale = buttonScale.coerceIn(0.75f, 1.35f)
        )
        if (!classicProfileSyncedOnce) {
            classicProfileSyncedOnce = true
            primaryClassicWeapon = primaryWeapon
            secondaryClassicWeapon = secondaryWeapon
            val mappedPrimary = LastDawnWeaponBridge.fromClassicWeaponId(primaryWeapon)
            val mappedSecondary = LastDawnWeaponBridge.fromClassicWeaponId(secondaryWeapon)
            val owned = (state.ownedWeapons + mappedPrimary + mappedSecondary).toSet()
            val primaryDef = LastDawnSurvivalCatalog.weaponById(mappedPrimary)
            val secDef = LastDawnSurvivalCatalog.weaponById(mappedSecondary)
            state = state.copy(
                ownedWeapons = owned,
                equippedWeaponId = mappedPrimary,
                secondaryWeaponId = mappedSecondary
            )
            ammoInMag = primaryDef.magSize
            secondaryAmmoInMag = secDef.magSize
            activeWeaponSlot = 1
        }
    }

    fun toggleAim() = synchronized(this) {
        isAiming = !isAiming
    }

    fun togglePause() = synchronized(this) {
        isPaused = !isPaused
        if (isPaused) {
            firingHeld = false
            moveX = 0f
            moveY = 0f
            pedalThrottle = 0f
            pedalSteer = 0f
            brakeHeld = false
        }
    }

    fun cycleCameraAngle(): Int = synchronized(this) {
        val next = (state.cameraAngleMode + 1) % 3
        state = state.copy(cameraAngleMode = next)
        val labelAr = when (next) { 0 -> "كتف سينمائي"; 1 -> "منظور قريب"; else -> "منظور واسع" }
        val labelEn = when (next) { 0 -> "Over-Shoulder"; 1 -> "Close Combat"; else -> "Wide Tactical" }
        pushToast("زاوية الكاميرا: $labelAr", "Camera: $labelEn")
        onStateChanged?.invoke(state)
        next
    }

    fun setQualityPreset(preset: String) = synchronized(this) {
        val norm = when (preset.uppercase()) {
            "LOW", "SMOOTH" -> "LOW"
            "HIGH", "ULTRA" -> "HIGH"
            else -> "MEDIUM"
        }
        state = state.copy(qualityPreset = norm)
        onStateChanged?.invoke(state)
    }

    fun setHudControls(buttonScale: Float? = null, opacity: Float? = null, joystickScale: Float? = null) = synchronized(this) {
        state = state.copy(
            hudButtonScale = (buttonScale ?: state.hudButtonScale).coerceIn(0.75f, 1.35f),
            hudOpacity = (opacity ?: state.hudOpacity).coerceIn(0.45f, 1.0f),
            hudJoystickScale = (joystickScale ?: state.hudJoystickScale).coerceIn(0.75f, 1.35f)
        )
        onStateChanged?.invoke(state)
    }

    fun setAudioVolumes(music: Float? = null, sfx: Float? = null, ambient: Float? = null) = synchronized(this) {
        state = state.copy(
            musicVolume = (music ?: state.musicVolume).coerceIn(0f, 1f),
            sfxVolume = (sfx ?: state.sfxVolume).coerceIn(0f, 1f),
            ambientVolume = (ambient ?: state.ambientVolume).coerceIn(0f, 1f)
        )
        onStateChanged?.invoke(state)
    }

    /** Switches directly between Slot 1 (primary) and Slot 2 (secondary) weapon. */
    fun selectWeaponSlot(slot: Int): String = synchronized(this) {
        if (slot == 2 && state.secondaryWeaponId != state.equippedWeaponId && state.secondaryWeaponId in state.ownedWeapons) {
            val oldPrimary = state.equippedWeaponId
            val oldAmmo = ammoInMag
            val oldClassic = primaryClassicWeapon
            val nextPrimary = state.secondaryWeaponId
            val nextAmmo = secondaryAmmoInMag
            val nextClassic = secondaryClassicWeapon
            state = state.copy(equippedWeaponId = nextPrimary, secondaryWeaponId = oldPrimary)
            ammoInMag = nextAmmo
            secondaryAmmoInMag = oldAmmo
            primaryClassicWeapon = nextClassic
            secondaryClassicWeapon = oldClassic
            activeWeaponSlot = 1
            reloadTimer = 0f
            val w = LastDawnSurvivalCatalog.weaponById(nextPrimary)
            pushToast("سلاح #1: ${w.nameAr}", "Equipped: ${w.nameEn}")
            onStateChanged?.invoke(state)
            return nextPrimary
        }
        activeWeaponSlot = 1
        return state.equippedWeaponId
    }

    /** Quick-heals using a medkit (+55 HP) or bandage (+25 HP) without opening the bag. */
    fun quickHeal(): Boolean = synchronized(this) {
        if (state.hp >= state.maxHp) {
            pushToast("صحتك ممتلئة بالفعل!", "Health is already full!")
            return false
        }
        val med = state.inventory["medkit"] ?: 0
        val bnd = state.inventory["bandage"] ?: 0
        return when {
            med > 0 -> {
                useItem("medkit")
                pushToast("تم استخدام حقيبة إسعاف (+55 HP)", "Used Medkit (+55 HP)")
                true
            }
            bnd > 0 -> {
                useItem("bandage")
                pushToast("تم استخدام ضمادة (+25 HP)", "Used Bandage (+25 HP)")
                true
            }
            else -> {
                pushToast("لا توجد أدوات إسعاف!", "No healing items left!")
                false
            }
        }
    }

    /** Throws a fiery Molotov/grenade straight ahead with AoE explosion FX and zombie damage. */
    fun throwGrenade(): Boolean = synchronized(this) {
        val count = state.inventory["grenade"] ?: 0
        if (count <= 0) {
            pushToast("لا توجد قنابل حارقة! اصنع المزيد من الحقيبة.", "No Molotovs left! Craft more in Bag.")
            return false
        }
        val rad = Math.toRadians(state.yaw.toDouble()).toFloat()
        val tx = LastDawnWorldBounds.clampWorld(state.worldX + sin(rad) * 11f)
        val tz = LastDawnWorldBounds.clampWorld(state.worldZ - cos(rad) * 11f)
        val inv = state.inventory.toMutableMap().apply { put("grenade", count - 1) }
        state = state.copy(inventory = inv)

        explosions.add(RuntimeExplosion(tx, 0.4f, tz, life = 1.45f, maxLife = 1.45f, radius = 10f))
        recoilKick = (recoilKick + 0.45f).coerceAtMost(1.2f)
        soundEngine?.playThunder()
        alertZombiesByNoise(tx, tz, 55f)

        var hits = 0
        val it = zombies.iterator()
        while (it.hasNext()) {
            val z = it.next()
            if (z.insideBuildingId != state.insideBuildingId || z.floor != state.currentFloor) continue
            val d = hypot(z.x - tx, z.z - tz)
            if (d <= 10.5f) {
                val falloff = (1f - (d / 12f)).coerceIn(0.35f, 1f)
                z.hp -= (135 * falloff).toInt()
                z.aiState = ZombieAiState.CHASE
                z.targetX = state.worldX
                z.targetZ = state.worldZ
                updateBossPhaseIfNeeded(z)
                hits++
                if (z.hp <= 0) {
                    onZombieKilled(z)
                    it.remove()
                }
            }
        }
        pushToast("🔥 انفجار حارق! ($hits إصابات)", "🔥 Fireball blast! ($hits hits)")
        onStateChanged?.invoke(state)
        return true
    }

    private fun stepVehicleDriving(dt: Float, vehicleId: String) {
        val idx = state.vehicles.indexOfFirst { it.id == vehicleId }
        if (idx < 0) {
            state = state.copy(mountedVehicleId = null)
            return
        }
        val v = state.vehicles[idx]
        var nextFuel = v.fuel
        var nextYaw = v.yaw
        var nextX = v.worldX
        var nextZ = v.worldZ
        var engineOn = v.engineOn

        if (engineOn && v.fuel > 0f && v.durability > 5f) {
            val rawThrottle = if (abs(pedalThrottle) > 0.05f) pedalThrottle else moveY
            val rawSteer = if (abs(pedalSteer) > 0.05f) pedalSteer else moveX
            val throttle = (if (brakeHeld) -0.45f else rawThrottle).coerceIn(-0.6f, 1f)
            val steer = rawSteer.coerceIn(-1f, 1f)
            val targetSpd = if (brakeHeld && vehicleSpeed > 1f) 0f else throttle * v.kind.maxSpeed
            vehicleSpeed += (targetSpd - vehicleSpeed) * ((if (brakeHeld) 28f else v.kind.accel) * dt * 0.25f).coerceIn(0f, 1f)
            if (abs(vehicleSpeed) > 0.4f) {
                nextYaw += steer * 95f * dt * (if (vehicleSpeed >= 0f) 1f else -1f)
                val rad = Math.toRadians(nextYaw.toDouble()).toFloat()
                nextX = LastDawnWorldBounds.clampWorld(nextX + sin(rad) * vehicleSpeed * dt)
                nextZ = LastDawnWorldBounds.clampWorld(nextZ - cos(rad) * vehicleSpeed * dt)
                val driveLvl = state.skillLevels[LastDawnSkill.DRIVING.name] ?: 1
                val fuelMult = (1f - (driveLvl - 1) * 0.12f).coerceAtLeast(0.45f)
                nextFuel = (nextFuel - v.kind.fuelBurnRate * abs(throttle) * dt * fuelMult).coerceAtLeast(0f)
                if (nextFuel <= 0f) {
                    engineOn = false
                    vehicleSpeed = 0f
                    pushToast("نفد وقود المركبة! أعد التزويد بالوقود.", "Out of fuel! Refuel your vehicle.")
                }
                footstepTimer -= dt
                if (footstepTimer <= 0f) {
                    soundEngine?.playEnginePulse(abs(vehicleSpeed) / v.kind.maxSpeed)
                    alertZombiesByNoise(nextX, nextZ, 36f)
                    footstepTimer = 0.28f
                }
            }
        } else {
            vehicleSpeed *= (1f - 5f * dt).coerceAtLeast(0f)
        }

        val updatedV = v.copy(worldX = nextX, worldZ = nextZ, yaw = nextYaw, fuel = nextFuel, engineOn = engineOn)
        val nextList = state.vehicles.toMutableList().apply { set(idx, updatedV) }
        state = state.copy(vehicles = nextList, worldX = nextX, worldZ = nextZ, yaw = nextYaw)
    }

    private fun ensureStreamingAroundPlayer(force: Boolean) {
        val sx = LastDawnWorldBounds.sectorX(state.worldX)
        val sz = LastDawnWorldBounds.sectorZ(state.worldZ)
        val centerKey = LastDawnWorldBounds.sectorKey(sx, sz)
        if (!force && centerKey == lastCenterSectorKey) return
        lastCenterSectorKey = centerKey

        val needed = HashSet<String>()
        for (dx in -1..1) {
            for (dz in -1..1) {
                needed.add(LastDawnWorldBounds.sectorKey((sx + dx).coerceIn(0, LastDawnWorldBounds.GRID_DIM - 1), (sz + dz).coerceIn(0, LastDawnWorldBounds.GRID_DIM - 1)))
            }
        }
        if (force || needed != loadedSectorKeys) {
            loadedSectorKeys.clear()
            loadedSectorKeys.addAll(needed)
            streamedProps.clear()
            for (dx in -1..1) {
                for (dz in -1..1) {
                    val nx = (sx + dx).coerceIn(0, LastDawnWorldBounds.GRID_DIM - 1)
                    val nz = (sz + dz).coerceIn(0, LastDawnWorldBounds.GRID_DIM - 1)
                    streamedProps.addAll(LastDawnWorldCatalog.generateSectorProps(nx, nz))
                }
            }
        }

        // Remove far-away zombies to protect RAM & maintain FPS
        zombies.removeAll { it.insideBuildingId == null && hypot(it.x - state.worldX, it.z - state.worldZ) > 220f }

        val reg = LastDawnWorldCatalog.regionAt(state.worldX, state.worldZ)
        val targetOutdoor = if (state.insideBuildingId != null) 0 else reg.zombieDensity.coerceIn(2, 14)
        var currentOutdoor = zombies.count { it.insideBuildingId == null }
        while (currentOutdoor < targetOutdoor) {
            val angle = rng.nextFloat() * Math.PI.toFloat() * 2f
            val dist = 28f + rng.nextFloat() * 75f
            val zx = LastDawnWorldBounds.clampWorld(state.worldX + cos(angle) * dist)
            val zz = LastDawnWorldBounds.clampWorld(state.worldZ + sin(angle) * dist)
            // Keep safe center inside New Dawn calm unless player pulls zombies
            val type = pickZombieForRegion(reg.dangerLevel)
            zombies.add(
                RuntimeZombie(
                    id = nextZombieId++,
                    type = type,
                    x = zx,
                    z = zz,
                    yaw = rng.nextFloat() * 360f,
                    hp = type.maxHp,
                    maxHp = type.maxHp
                )
            )
            currentOutdoor++
        }

        // Seed immediate downtown street zombies along Central Blvd ahead of spawn (facing player)
        if (state.insideBuildingId == null && zombies.size < 4 &&
            hypot(state.worldX - LastDawnWorldBounds.ORIGIN_X, state.worldZ - LastDawnWorldBounds.ORIGIN_Z) < 45f
        ) {
            val ox = LastDawnWorldBounds.ORIGIN_X
            val oz = LastDawnWorldBounds.ORIGIN_Z
            val streetSpawns = listOf(
                Triple(ox - 1.4f, oz - 22f, LastDawnZombieType.WALKER),
                Triple(ox + 2.2f, oz - 30f, LastDawnZombieType.RUNNER),
                Triple(ox - 3.0f, oz - 38f, LastDawnZombieType.WALKER)
            )
            for ((sxZ, szZ, stType) in streetSpawns) {
                zombies.add(RuntimeZombie(nextZombieId++, stType, sxZ, szZ, 180f, stType.maxHp, stType.maxHp))
            }
        }

        // Ensure unique region bosses spawn in Fort Iron & HELIX Lab
        if (reg.id == "iron_base" && zombies.none { it.type == LastDawnZombieType.BOSS_TYRANT }) {
            zombies.add(RuntimeZombie(nextZombieId++, LastDawnZombieType.BOSS_TYRANT, reg.centerX + 12f, reg.centerZ - 8f, 0f, LastDawnZombieType.BOSS_TYRANT.maxHp, LastDawnZombieType.BOSS_TYRANT.maxHp))
        }
        if (reg.id == "helix_lab" && state.insideBuildingId == "bldg_helix_lab" && zombies.none { it.type == LastDawnZombieType.BOSS_COLOSSUS }) {
            zombies.add(RuntimeZombie(nextZombieId++, LastDawnZombieType.BOSS_COLOSSUS, reg.centerX, reg.centerZ - 3f, 0f, LastDawnZombieType.BOSS_COLOSSUS.maxHp, LastDawnZombieType.BOSS_COLOSSUS.maxHp, insideBuildingId = "bldg_helix_lab", floor = 0))
        }
    }

    private fun pickZombieForRegion(danger: Int): LastDawnZombieType {
        val r = rng.nextFloat()
        return when {
            danger >= 5 -> when {
                r < 0.25f -> LastDawnZombieType.ARMORED
                r < 0.50f -> LastDawnZombieType.MUTANT
                r < 0.72f -> LastDawnZombieType.BRUTE
                else -> LastDawnZombieType.RUNNER
            }
            danger >= 3 -> when {
                r < 0.28f -> LastDawnZombieType.RUNNER
                r < 0.45f -> LastDawnZombieType.ARMORED
                r < 0.60f -> LastDawnZombieType.MUTANT
                r < 0.74f -> LastDawnZombieType.BRUTE
                else -> LastDawnZombieType.WALKER
            }
            danger == 2 -> if (r < 0.30f) LastDawnZombieType.RUNNER else LastDawnZombieType.WALKER
            else -> if (r < 0.14f) LastDawnZombieType.RUNNER else LastDawnZombieType.WALKER
        }
    }

    private fun spawnInitialWildlife() {
        wildlife.clear()
        val ox = LastDawnWorldBounds.ORIGIN_X
        val oz = LastDawnWorldBounds.ORIGIN_Z
        repeat(8) { i ->
            val kind = if (i % 3 == 0) "BIRD" else "DEER"
            wildlife.add(
                WildlifeDef(
                    id = "wl_$i", kind = kind,
                    x = ox + (i - 4) * 38f,
                    z = oz + ((i % 2) * 2 - 1) * 44f,
                    vx = (rng.nextFloat() - 0.5f) * 2.2f,
                    vz = (rng.nextFloat() - 0.5f) * 2.2f
                )
            )
        }
    }

    private fun stepWildlife(dt: Float) {
        for (i in wildlife.indices) {
            val w = wildlife[i]
            var nx = w.x + w.vx * dt
            var nz = w.z + w.vz * dt
            if (hypot(nx - state.worldX, nz - state.worldZ) > 170f) {
                nx = state.worldX + (rng.nextFloat() - 0.5f) * 90f
                nz = state.worldZ + (rng.nextFloat() - 0.5f) * 90f
            }
            wildlife[i] = w.copy(x = nx, z = nz)
        }
    }

    private fun stepZombies(dt: Float) {
        val px = state.worldX
        val pz = state.worldZ
        val inBldg = state.insideBuildingId
        val pFloor = state.currentFloor
        val isNight = state.timeOfDayHours >= 20f || state.timeOfDayHours < 5.5f
        val stealthLvl = state.skillLevels[LastDawnSkill.STEALTH.name] ?: 1
        val detectMult = (if (crouching) 0.55f else 1.0f) * (if (isNight) 1.25f else 1.0f) * (1f - (stealthLvl - 1) * 0.10f).coerceAtLeast(0.5f)

        val it = zombies.iterator()
        while (it.hasNext()) {
            val z = it.next()
            if (z.insideBuildingId != inBldg || z.floor != pFloor) continue
            if (z.attackCooldown > 0f) z.attackCooldown -= dt
            val dx = px - z.x
            val dz = pz - z.z
            val dist = hypot(dx, dz)

            when {
                dist <= (if (z.type.isRanged) 14f else 2.2f) && state.mountedVehicleId == null -> {
                    z.aiState = ZombieAiState.ATTACK
                    if (z.attackCooldown <= 0f) {
                        damagePlayer(z.type.damage.toFloat())
                        z.attackCooldown = if (z.type.isRanged) 2.2f else 1.25f
                    }
                }
                dist <= z.type.aggroRange * detectMult -> {
                    z.aiState = ZombieAiState.CHASE
                    z.targetX = px
                    z.targetZ = pz
                    z.searchTimer = 4.0f
                }
                z.aiState == ZombieAiState.CHASE -> {
                    z.aiState = ZombieAiState.SEARCH_LAST_SEEN
                }
                z.aiState == ZombieAiState.INVESTIGATE_NOISE || z.aiState == ZombieAiState.SEARCH_LAST_SEEN -> {
                    z.searchTimer -= dt
                    if (z.searchTimer <= 0f) z.aiState = ZombieAiState.IDLE_PATROL
                }
            }

            if (z.aiState == ZombieAiState.CHASE || z.aiState == ZombieAiState.INVESTIGATE_NOISE || z.aiState == ZombieAiState.SEARCH_LAST_SEEN) {
                val tx = z.targetX - z.x
                val tz = z.targetZ - z.z
                val td = hypot(tx, tz)
                if (td > 1.2f) {
                    val phaseMult = if (z.type.isBoss) (1f + (z.bossPhase - 1) * 0.28f) else 1f
                    val spd = z.type.speed * phaseMult * (if (isNight) 1.15f else 1.0f) * (if (z.aiState == ZombieAiState.CHASE) 1.0f else 0.65f)
                    z.x += (tx / td) * spd * dt
                    z.z += (tz / td) * spd * dt
                    z.yaw = Math.toDegrees(atan2(tx.toDouble(), (-tz).toDouble())).toFloat()
                    z.animPhase += dt * (spd * 2.4f)
                }
            } else if (z.aiState == ZombieAiState.IDLE_PATROL) {
                val rad = Math.toRadians(z.yaw.toDouble()).toFloat()
                z.x += sin(rad) * z.type.speed * 0.24f * dt
                z.z -= cos(rad) * z.type.speed * 0.24f * dt
                z.animPhase += dt * 2.4f
                if (rng.nextFloat() < 0.01f) z.yaw = (z.yaw + rng.nextInt(-60, 60)) % 360f
            }

            // Roadkill damage when driving fast!
            if (state.mountedVehicleId != null && dist < 2.6f && abs(vehicleSpeed) > 8f) {
                z.hp -= 90
                val vIdx = state.vehicles.indexOfFirst { v -> v.id == state.mountedVehicleId }
                if (vIdx >= 0) {
                    val v = state.vehicles[vIdx]
                    val nextList = state.vehicles.toMutableList().apply {
                        set(vIdx, v.copy(durability = (v.durability - 4f).coerceAtLeast(0f)))
                    }
                    state = state.copy(vehicles = nextList)
                }
                if (z.hp <= 0) {
                    onZombieKilled(z)
                    it.remove()
                }
            }
        }
    }

    private fun alertZombiesByNoise(nx: Float, nz: Float, radius: Float) {
        for (z in zombies) {
            if (z.insideBuildingId != state.insideBuildingId) continue
            val d = hypot(z.x - nx, z.z - nz)
            if (d <= radius && d <= z.type.hearingRange * 1.4f) {
                if (z.aiState == ZombieAiState.IDLE_PATROL || z.aiState == ZombieAiState.SEARCH_LAST_SEEN) {
                    z.aiState = ZombieAiState.INVESTIGATE_NOISE
                    z.targetX = nx
                    z.targetZ = nz
                    z.searchTimer = 6.0f
                }
            }
        }
    }

    private fun damagePlayer(amount: Float) {
        if (state.hp <= 0f) return
        val wallBonus = if (state.insideBuildingId == null && LastDawnWorldCatalog.regionAt(state.worldX, state.worldZ).id == "new_dawn") {
            ((state.settlementLevels[SettlementFacility.WALLS.id] ?: 1) - 1) * 0.1f
        } else 0f
        val nextHp = (state.hp - amount * (1f - wallBonus)).coerceAtLeast(0f)
        if (nextHp <= 0f) {
            // Safe respawn back at New Dawn Settlement keeping all quests, inventory & story progress!
            state = state.copy(
                worldX = LastDawnWorldBounds.ORIGIN_X,
                worldZ = LastDawnWorldBounds.ORIGIN_Z,
                insideBuildingId = null,
                currentFloor = 0,
                mountedVehicleId = null,
                hp = state.maxHp * 0.7f,
                hunger = maxOf(state.hunger, 60f),
                thirst = maxOf(state.thirst, 60f)
            )
            pushToast("سقطت! تم إنقاذك إلى مستوطنة الفجر الجديد مع الاحتفاظ بتقدمك.", "Downed! Rescued to New Dawn Settlement. Progress preserved.")
        } else {
            state = state.copy(hp = nextHp)
        }
    }

    private fun stepCompanion(dt: Float) {
        val compId = state.activeCompanionId ?: return
        val comp = LastDawnStoryCatalog.companionById(compId) ?: return
        val order = runCatching { CompanionOrder.valueOf(state.companionOrder) }.getOrDefault(CompanionOrder.FOLLOW)
        when (order) {
            CompanionOrder.HOLD -> Unit
            CompanionOrder.ATTACK -> {
                val chaseTarget = zombies.filter {
                    it.insideBuildingId == state.insideBuildingId && it.floor == state.currentFloor && hypot(it.x - state.worldX, it.z - state.worldZ) <= 45f
                }.minByOrNull { hypot(it.x - companionX, it.z - companionZ) }
                val tx = if (chaseTarget != null) chaseTarget.x - 3.5f else state.worldX - 2.3f
                val tz = if (chaseTarget != null) chaseTarget.z - 2.5f else state.worldZ - 1.8f
                val dx = tx - companionX
                val dz = tz - companionZ
                val d = hypot(dx, dz)
                if (d > 2.4f) {
                    companionX += (dx / d) * 7.2f * dt
                    companionZ += (dz / d) * 7.2f * dt
                    companionYaw = Math.toDegrees(atan2(dx.toDouble(), (-dz).toDouble())).toFloat()
                }
            }
            CompanionOrder.SCAVENGE -> {
                val dx = (state.worldX + 2.6f) - companionX
                val dz = (state.worldZ + 1.8f) - companionZ
                val d = hypot(dx, dz)
                if (d > 3.0f) {
                    companionX += (dx / d) * 5.8f * dt
                    companionZ += (dz / d) * 5.8f * dt
                    companionYaw = Math.toDegrees(atan2(dx.toDouble(), (-dz).toDouble())).toFloat()
                }
                companionScavengeTimer -= dt
                if (companionScavengeTimer <= 0f) {
                    companionScavengeTimer = 24f
                    val inv = state.inventory.toMutableMap()
                    val foundItem = if (rng.nextBoolean()) "scrap" else "ammo"
                    val qty = if (foundItem == "ammo") 6 else 2
                    inv[foundItem] = (inv[foundItem] ?: 0) + qty
                    state = state.copy(inventory = inv, cash = state.cash + 12)
                    pushToast("${comp.nameAr} جمع $qty $foundItem (+$12)", "${comp.nameEn} scavenged $qty $foundItem (+$12)")
                }
            }
            CompanionOrder.FOLLOW -> {
                val dx = (state.worldX - 2.3f) - companionX
                val dz = (state.worldZ - 1.8f) - companionZ
                val d = hypot(dx, dz)
                if (d > 2.2f) {
                    companionX += (dx / d) * 6.2f * dt
                    companionZ += (dz / d) * 6.2f * dt
                    companionYaw = Math.toDegrees(atan2(dx.toDouble(), (-dz).toDouble())).toFloat()
                }
            }
        }
        // Medic heal assist
        companionHealTimer -= dt
        if (companionHealTimer <= 0f && state.hp < state.maxHp * 0.65f) {
            val leadLvl = state.skillLevels[LastDawnSkill.LEADERSHIP.name] ?: 1
            val healAmt = 14f + leadLvl * 4f
            state = state.copy(hp = (state.hp + healAmt).coerceAtMost(state.maxHp))
            companionHealTimer = comp.healCooldownSec
            pushToast("${comp.nameAr} عالجك (+${healAmt.toInt()} HP)", "${comp.nameEn} healed you (+${healAmt.toInt()} HP)")
        }
        // Fire support (stronger & farther in ATTACK mode)
        companionAttackTimer -= dt
        val attackRange = if (order == CompanionOrder.ATTACK) 36f else 22f
        val dmgBonus = if (order == CompanionOrder.ATTACK) 10 else 0
        if (companionAttackTimer <= 0f) {
            val target = zombies.firstOrNull {
                it.insideBuildingId == state.insideBuildingId && it.floor == state.currentFloor && hypot(it.x - companionX, it.z - companionZ) <= attackRange
            }
            if (target != null) {
                val leadLvl = state.skillLevels[LastDawnSkill.LEADERSHIP.name] ?: 1
                target.hp -= comp.baseDamage + dmgBonus + (leadLvl - 1) * 4
                updateBossPhaseIfNeeded(target)
                tracers.add(RuntimeTracer(companionX, 1.35f, companionZ, target.x, 1.2f, target.z, 0.14f))
                if (target.hp <= 0) {
                    onZombieKilled(target)
                    zombies.remove(target)
                }
                companionAttackTimer = if (order == CompanionOrder.ATTACK) 1.05f else 1.65f
            }
        }
    }

    private fun updateBossPhaseIfNeeded(z: RuntimeZombie) {
        if (!z.type.isBoss || z.hp <= 0) return
        val ratio = z.hp.toFloat() / z.maxHp.coerceAtLeast(1)
        val nextPhase = when {
            ratio <= 0.35f -> 3
            ratio <= 0.65f -> 2
            else -> 1
        }
        if (nextPhase > z.bossPhase) {
            z.bossPhase = nextPhase
            pushToast(
                "⚠ ${z.type.labelAr} دخل المرحلة $nextPhase! احذر هجماته السريعة!",
                "⚠ ${z.type.labelEn} entered Phase $nextPhase!"
            )
        }
    }

    private fun stepTracers(dt: Float) {
        val it = tracers.iterator()
        while (it.hasNext()) {
            val t = it.next()
            t.life -= dt
            if (t.life <= 0f) it.remove()
        }
    }

    private fun stepExplosions(dt: Float) {
        val it = explosions.iterator()
        while (it.hasNext()) {
            val e = it.next()
            e.life -= dt
            if (e.life <= 0f) it.remove()
        }
    }

    private fun stepDynamicEvents(dt: Float) {
        val ev = state.activeEvent
        if (ev != null) {
            val rem = ev.remainingSec - dt
            if (rem <= 0f) {
                // LIVING WORLD: Ignoring distress call updates log!
                addLivingLog("Missed event: ${ev.titleEn}")
                state = state.copy(activeEvent = null)
                pushToast("انتهى حدث: ${ev.titleAr} دون تدخل!", "Event expired: ${ev.titleEn}")
            } else {
                state = state.copy(activeEvent = ev.copy(remainingSec = rem))
            }
            return
        }
        eventSpawnTimer -= dt
        if (eventSpawnTimer <= 0f) {
            val radioLvl = state.settlementLevels[SettlementFacility.RADIO_TOWER.id] ?: 1
            val angle = rng.nextFloat() * Math.PI.toFloat() * 2f
            val dist = 55f + rng.nextFloat() * 85f
            val ex = LastDawnWorldBounds.clampWorld(state.worldX + cos(angle) * dist)
            val ez = LastDawnWorldBounds.clampWorld(state.worldZ + sin(angle) * dist)
            val template = when (rng.nextInt(4)) {
                0 -> DynamicWorldEvent("ev_${System.currentTimeMillis()}", "DISTRESS", "إشارة استغاثة", "Distress Signal", "ناجٍ محاصر يطلب مساعدة عاجلة قبل نفاد الوقت.", "A stranded survivor calls for urgent help!", ex, ez, 150f, 180, mapOf("medkit" to 1, "food" to 2))
                1 -> DynamicWorldEvent("ev_${System.currentTimeMillis()}", "BROKEN_CAR", "سيارة معطلة", "Broken Vehicle", "قطع غيار ووقود متروكة قرب مركبة محطمة.", "Spare parts and fuel left beside a stalled car.", ex, ez, 180f, 130, mapOf("fuel" to 2, "scrap" to 6))
                2 -> DynamicWorldEvent("ev_${System.currentTimeMillis()}", "TRADER", "تاجر متنقل", "Wandering Trader", "تاجر رحّال يعرض إمدادات نادرة لفترة محدودة.", "A roving trader offers rare supplies.", ex, ez, 190f, 160, mapOf("ammo" to 28, "repair_kit" to 1))
                else -> DynamicWorldEvent("ev_${System.currentTimeMillis()}", "HORDE", "حشد زومبي متنقل", "Roaming Horde", "تحذير: موجة زومبي تتحرك في القطاع المجاور.", "Alert: zombie pack spotted nearby.", ex, ez, 140f, 220, mapOf("gunpowder" to 5, "electronics" to 2))
            }
            state = state.copy(activeEvent = template)
            eventSpawnTimer = (90f - radioLvl * 8f).coerceAtLeast(45f)
            pushToast("حدث عالمي جديد: ${template.titleAr}", "World Event: ${template.titleEn}")
        }
    }

    private fun stepSettlementPassive(dt: Float) {
        passiveBaseTimer -= dt
        if (passiveBaseTimer <= 0f) {
            passiveBaseTimer = 60f
            val farmLvl = state.settlementLevels[SettlementFacility.FARM.id] ?: 1
            val infLvl = state.settlementLevels[SettlementFacility.INFIRMARY.id] ?: 1
            val workLvl = state.settlementLevels[SettlementFacility.WORKSHOP.id] ?: 1
            val inv = state.inventory.toMutableMap()
            inv["food"] = (inv["food"] ?: 0) + (farmLvl / 2).coerceAtLeast(1)
            inv["water"] = (inv["water"] ?: 0) + (farmLvl / 2).coerceAtLeast(1)
            if (infLvl >= 2) inv["bandage"] = (inv["bandage"] ?: 0) + 1
            if (workLvl >= 2) inv["scrap"] = (inv["scrap"] ?: 0) + 2
            state = state.copy(inventory = inv)
        }
    }

    fun tryFireWeapon(): Boolean {
        val weapon = LastDawnSurvivalCatalog.weaponById(state.equippedWeaponId)
        if (fireCooldown > 0f || reloadTimer > 0f) return false
        if (!weapon.isMelee && ammoInMag <= 0) {
            startReload()
            return false
        }
        fireCooldown = weapon.fireRateSec
        if (!weapon.isMelee) {
            ammoInMag -= 1
            muzzleFlashTimer = 0.085f
            recoilKick = (recoilKick + if (isAiming) 0.16f else 0.30f).coerceAtMost(1.0f)
            soundEngine?.playReload()
            soundEngine?.playWeaponFire(com.example.game.model.WeaponId.RED9)
            alertZombiesByNoise(state.worldX, state.worldZ, weapon.noiseRadius)
        }
        val aimDir = LastDawnWeaponBridge.aimDirection(state.yaw, cameraPitchDeg)
        val dxRay = aimDir[0]
        val dyRay = aimDir[1]
        val dzRay = aimDir[2]
        val classicYaw = LastDawnWeaponBridge.toClassicYawDeg(state.yaw)
        val rx = Math3D.rightX(classicYaw)
        val rz = Math3D.rightZ(classicYaw)
        val originX = if (hasMuzzleSample) lastMuzzleWorldX else state.worldX + rx * 0.24f + dxRay * 0.55f
        val originY = if (hasMuzzleSample) lastMuzzleWorldY else (if (crouching) 1.08f else 1.44f) + playerY
        val originZ = if (hasMuzzleSample) lastMuzzleWorldZ else state.worldZ + rz * 0.24f + dzRay * 0.55f
        val combatLvl = state.skillLevels[LastDawnSkill.COMBAT.name] ?: 1
        val upgLvl = state.weaponUpgrades[weapon.id] ?: 1
        val dmg = (weapon.damage * (1f + (combatLvl - 1) * 0.08f + (upgLvl - 1) * 0.14f)).toInt()

        var best: RuntimeZombie? = null
        var bestDist = weapon.range
        var bestHitX = originX + dxRay * weapon.range
        var bestHitY = originY + dyRay * weapon.range
        var bestHitZ = originZ + dzRay * weapon.range
        var isHeadshot = false

        for (z in zombies) {
            if (z.insideBuildingId != state.insideBuildingId || z.floor != state.currentFloor) continue
            if (weapon.isMelee) {
                val dx = z.x - state.worldX
                val dz = z.z - state.worldZ
                val d = hypot(dx, dz)
                if (d > weapon.range || d < 0.1f) continue
                val dot = (dx / d) * dxRay + (dz / d) * dzRay
                if (dot >= 0.35f && d < bestDist) {
                    bestDist = d
                    best = z
                    bestHitX = z.x
                    bestHitY = 1.15f
                    bestHitZ = z.z
                }
            } else {
                val zRadius = if (z.type.isBoss) 1.15f else 0.72f
                val zHeight = if (z.type.isBoss) 2.95f else 1.92f
                val hit = Math3D.rayCylinderHit3D(
                    ox = originX, oy = originY, oz = originZ,
                    dx = dxRay, dy = dyRay, dz = dzRay,
                    cx = z.x, baseY = 0f, cz = z.z,
                    radius = zRadius, height = zHeight, maxDist = bestDist
                )
                if (hit != null && hit.distance < bestDist) {
                    bestDist = hit.distance
                    best = z
                    bestHitX = hit.hitX
                    bestHitY = hit.hitY
                    bestHitZ = hit.hitZ
                    isHeadshot = hit.isHeadshot
                }
            }
        }

        if (!weapon.isMelee) {
            tracers.add(RuntimeTracer(originX, originY, originZ, bestHitX, bestHitY, bestHitZ, 0.10f, isPlasma = weapon.id == "w_plasma"))
        }
        if (best != null) {
            val hsMult = if (isHeadshot) 1.55f else 1.0f
            val applied = (dmg * hsMult * best.type.armorFactor).toInt().coerceAtLeast(4)
            best.hp -= applied
            best.aiState = ZombieAiState.CHASE
            best.targetX = state.worldX
            best.targetZ = state.worldZ
            updateBossPhaseIfNeeded(best)
            if (best.hp <= 0) {
                onZombieKilled(best)
                zombies.remove(best)
            }
        }
        if (!weapon.isMelee && ammoInMag == 0) startReload()
        return true
    }

    fun startReload() {
        val weapon = LastDawnSurvivalCatalog.weaponById(state.equippedWeaponId)
        if (weapon.isMelee || reloadTimer > 0f) return
        if ((state.inventory["ammo"] ?: 0) <= 0 || ammoInMag >= weapon.magSize) return
        reloadTimer = 1.25f
        soundEngine?.playReload()
    }

    private fun finishReload() {
        val weapon = LastDawnSurvivalCatalog.weaponById(state.equippedWeaponId)
        val reserve = state.inventory["ammo"] ?: 0
        val need = (weapon.magSize - ammoInMag).coerceAtLeast(0)
        val take = minOf(need, reserve)
        ammoInMag += take
        val inv = state.inventory.toMutableMap().apply { put("ammo", reserve - take) }
        state = state.copy(inventory = inv)
    }

    private fun onZombieKilled(z: RuntimeZombie) {
        val scavLvl = state.skillLevels[LastDawnSkill.SCAVENGING.name] ?: 1
        val cashGain = ((16 + z.type.xpReward / 2) * (1f + (scavLvl - 1) * 0.12f)).toInt()
        state = state.copy(
            cash = state.cash + cashGain,
            zombiesKilled = state.zombiesKilled + 1,
            bossesKilled = state.bossesKilled + (if (z.type.isBoss) 1 else 0)
        )
        gainXp(z.type.xpReward)
        advanceObjective("KILL_ZOMBIE", "ANY", 1)
        if (z.type.isBoss) {
            advanceObjective("KILL_BOSS", z.type.name, 1)
            if (z.type == LastDawnZombieType.BOSS_TYRANT) {
                val updated = state.vehicles.map { if (it.id == "veh_jeep_base") it.copy(unlocked = true) else it }
                state = state.copy(vehicles = updated)
                addLivingLog("Defeated Tyrant Boss at Fort Iron — Tactical Jeep unlocked!")
                pushToast("هزمت الطاغية! تم فتح الجيب التكتيكي.", "Tyrant defeated! Tactical Jeep unlocked.")
            } else if (z.type == LastDawnZombieType.BOSS_COLOSSUS) {
                addLivingLog("Defeated Bio-Colossus inside HELIX Lab!")
                pushToast("تم القضاء على العملاق البيولوجي!", "Bio-Colossus eliminated!")
            }
        }
    }

    fun gainXp(amount: Int) {
        var xp = state.xp + amount
        var lvl = state.level
        var pts = state.skillPoints
        var needed = 180 + (lvl - 1) * 110
        while (xp >= needed) {
            xp -= needed
            lvl++
            pts++
            needed = 180 + (lvl - 1) * 110
            pushToast("ارتقيت إلى المستوى $lvl (+1 نقطة مهارة)!", "Level Up! Level $lvl (+1 Skill Pt)")
        }
        state = state.copy(xp = xp, level = lvl, skillPoints = pts, maxHp = 100f + (lvl - 1) * 8f)
    }

    fun upgradeSkill(skill: LastDawnSkill): Boolean {
        if (state.skillPoints <= 0) return false
        val cur = state.skillLevels[skill.name] ?: 1
        if (cur >= 5) return false
        val next = state.skillLevels.toMutableMap().apply { put(skill.name, cur + 1) }
        state = state.copy(skillPoints = state.skillPoints - 1, skillLevels = next)
        onStateChanged?.invoke(state)
        return true
    }

    fun computeInteractPrompt(): InteractPrompt {
        if (state.mountedVehicleId != null) return InteractPrompt()
        val px = state.worldX
        val pz = state.worldZ
        val inId = state.insideBuildingId

        if (inId != null) {
            val b = LastDawnWorldCatalog.buildingById(inId) ?: return InteractPrompt()
            // Check loot containers on same floor
            val container = b.containers.firstOrNull { c ->
                c.floor == state.currentFloor && c.id !in state.lootedContainers &&
                    hypot(px - (b.worldX + c.relX), pz - (b.worldZ + c.relZ)) <= 3.6f
            }
            if (container != null) {
                return InteractPrompt(InteractPromptKind.LOOT_CONTAINER, container.id, "فتح ${container.labelAr}", "Loot ${container.labelEn}")
            }
            // Check stairs
            if (b.hasStairs && hypot(px - (b.worldX - b.width * 0.34f), pz - (b.worldZ + b.depth * 0.25f)) <= 3.8f) {
                val targetFloor = if (state.currentFloor == 0) 1 else 0
                return InteractPrompt(InteractPromptKind.USE_STAIRS, b.id, "صعود/نزول للطابق ${targetFloor + 1}", "Use Stairs (Floor ${targetFloor + 1})")
            }
            // Exit door
            if (hypot(px - b.worldX, pz - (b.worldZ + b.depth * 0.5f - 1.2f)) <= 4.2f) {
                return InteractPrompt(InteractPromptKind.EXIT_BUILDING, b.id, "خروج من ${b.nameAr}", "Exit ${b.nameEn}")
            }
            return InteractPrompt()
        }

        // Dynamic World Event nearby
        state.activeEvent?.let { ev ->
            if (hypot(px - ev.worldX, pz - ev.worldZ) <= 9f) {
                return InteractPrompt(InteractPromptKind.RESOLVE_EVENT, ev.id, "تنفيذ: ${ev.titleAr}", "Resolve: ${ev.titleEn}")
            }
        }
        // Hidden secret nearby
        LastDawnStoryCatalog.secrets.firstOrNull { it.id !in state.discoveredSecrets && hypot(px - it.worldX, pz - it.worldZ) <= 6.5f }?.let { sec ->
            return InteractPrompt(InteractPromptKind.COLLECT_SECRET, sec.id, "اكتشاف سر: ${sec.titleAr}", "Secret: ${sec.titleEn}")
        }
        // NPC nearby
        LastDawnStoryCatalog.npcs.firstOrNull { hypot(px - it.worldX, pz - it.worldZ) <= 5.5f }?.let { npc ->
            return InteractPrompt(InteractPromptKind.TALK_NPC, npc.id, "تحدث مع ${npc.nameAr}", "Talk to ${npc.nameEn}")
        }
        // Vehicle nearby
        state.vehicles.firstOrNull { hypot(px - it.worldX, pz - it.worldZ) <= 5.0f }?.let { v ->
            val lock = if (!v.unlocked) ("مقفلة — اهزم زعيم القاعدة" to "Locked — defeat Fort Iron boss") else (null to null)
            return InteractPrompt(InteractPromptKind.MOUNT_VEHICLE, v.id, "ركوب ${v.kind.labelAr}", "Drive ${v.kind.labelEn}", lock.first, lock.second)
        }
        // Building entrance door nearby
        LastDawnWorldCatalog.buildings.firstOrNull { b ->
            hypot(px - b.worldX, pz - (b.worldZ + b.depth * 0.5f + 2.2f)) <= 5.5f
        }?.let { b ->
            val unlocked = b.id in state.unlockedDoors || b.lockType == DoorLockType.OPEN
            val lockReasonAr: String?
            val lockReasonEn: String?
            if (unlocked) {
                lockReasonAr = null; lockReasonEn = null
            } else if (b.lockType == DoorLockType.LOCKED_KEY && b.requiredKeyId != null && b.requiredKeyId !in state.keysOwned) {
                val kn = LastDawnSurvivalCatalog.keyNames[b.requiredKeyId]
                lockReasonAr = "يحتاج ${kn?.first ?: "مفتاحاً"}"
                lockReasonEn = "Requires ${kn?.second ?: "a key"}"
            } else if (b.lockType == DoorLockType.LOCKED_QUEST && b.requiredQuestId != null && state.questStatuses[b.requiredQuestId] != QuestStatus.COMPLETED) {
                val q = LastDawnStoryCatalog.questById(b.requiredQuestId)
                lockReasonAr = "يحتاج مهمة: ${q?.titleAr ?: b.requiredQuestId}"
                lockReasonEn = "Requires quest: ${q?.titleEn ?: b.requiredQuestId}"
            } else {
                lockReasonAr = null; lockReasonEn = null
            }
            return InteractPrompt(InteractPromptKind.ENTER_BUILDING, b.id, "دخول ${b.nameAr}", "Enter ${b.nameEn}", lockReasonAr, lockReasonEn)
        }
        return InteractPrompt()
    }

    /** Executes the current world interaction (or a specific NPC/Building action from UI). */
    fun performInteract(): NpcDef? {
        val prompt = computeInteractPrompt()
        return when (prompt.kind) {
            InteractPromptKind.ENTER_BUILDING -> {
                enterBuilding(prompt.targetId)
                null
            }
            InteractPromptKind.EXIT_BUILDING -> {
                exitBuilding()
                null
            }
            InteractPromptKind.USE_STAIRS -> {
                val nextFloor = if (state.currentFloor == 0) 1 else 0
                state = state.copy(currentFloor = nextFloor)
                soundEngine?.playFootstep("CONCRETE", false)
                pushToast("انتقلت إلى الطابق ${nextFloor + 1}", "Moved to Floor ${nextFloor + 1}")
                onStateChanged?.invoke(state)
                null
            }
            InteractPromptKind.LOOT_CONTAINER -> {
                val b = state.insideBuildingId?.let { LastDawnWorldCatalog.buildingById(it) }
                val c = b?.containers?.firstOrNull { it.id == prompt.targetId }
                if (c != null) lootContainer(c)
                null
            }
            InteractPromptKind.TALK_NPC -> LastDawnStoryCatalog.npcById(prompt.targetId)
            InteractPromptKind.MOUNT_VEHICLE -> {
                mountVehicle(prompt.targetId)
                null
            }
            InteractPromptKind.COLLECT_SECRET -> {
                discoverSecret(prompt.targetId)
                null
            }
            InteractPromptKind.RESOLVE_EVENT -> {
                resolveActiveEvent()
                null
            }
            InteractPromptKind.NONE -> null
        }
    }

    fun enterBuilding(buildingId: String): Boolean {
        val b = LastDawnWorldCatalog.buildingById(buildingId) ?: return false
        val alreadyOpen = b.id in state.unlockedDoors || b.lockType == DoorLockType.OPEN
        if (!alreadyOpen) {
            when (b.lockType) {
                DoorLockType.LOCKED_KEY -> {
                    if (b.requiredKeyId == null || b.requiredKeyId !in state.keysOwned) {
                        val kn = LastDawnSurvivalCatalog.keyNames[b.requiredKeyId]
                        pushToast("الباب مغلق! تحتاج ${kn?.first ?: "مفتاحاً"}.", "Locked! Requires ${kn?.second ?: "key"}.")
                        return false
                    }
                }
                DoorLockType.LOCKED_QUEST -> {
                    if (b.requiredQuestId == null || state.questStatuses[b.requiredQuestId] != QuestStatus.COMPLETED) {
                        pushToast("الباب مغلق حتى تكمل المهمة المطلوبة.", "Locked until the required quest is completed.")
                        return false
                    }
                }
                DoorLockType.OPEN -> Unit
            }
        }
        state = state.copy(
            insideBuildingId = b.id,
            currentFloor = 0,
            worldX = b.worldX,
            worldZ = b.worldZ + b.depth * 0.5f - 2.0f,
            mountedVehicleId = null,
            unlockedDoors = state.unlockedDoors + b.id
        )
        soundEngine?.playDoorToggle()
        soundEngine?.isIndoor = true
        // Spawn indoor zombies once per building visit if none active inside
        if (b.indoorZombies > 0 && zombies.none { it.insideBuildingId == b.id }) {
            repeat(b.indoorZombies) { idx ->
                val type = if (b.kind == BuildingKind.LAB && idx == 0) LastDawnZombieType.MUTANT else LastDawnZombieType.WALKER
                zombies.add(
                    RuntimeZombie(
                        id = nextZombieId++,
                        type = type,
                        x = b.worldX + (idx - 1) * 2.8f,
                        z = b.worldZ - 1.5f - (idx % 2) * 2f,
                        yaw = 0f,
                        hp = type.maxHp,
                        maxHp = type.maxHp,
                        insideBuildingId = b.id,
                        floor = if (b.floors > 1 && idx % 2 == 1) 1 else 0
                    )
                )
            }
        }
        advanceObjective("ENTER_BUILDING", b.id, 1)
        pushToast("دخلت ${b.nameAr}", "Entered ${b.nameEn}")
        onStateChanged?.invoke(state)
        return true
    }

    fun exitBuilding() {
        val b = state.insideBuildingId?.let { LastDawnWorldCatalog.buildingById(it) } ?: return
        state = state.copy(
            insideBuildingId = null,
            currentFloor = 0,
            worldX = b.worldX,
            worldZ = b.worldZ + b.depth * 0.5f + 3.2f
        )
        soundEngine?.playDoorToggle()
        soundEngine?.isIndoor = false
        onStateChanged?.invoke(state)
    }

    fun lootContainer(c: LootContainerDef): Boolean {
        if (c.id in state.lootedContainers) return false
        val inv = state.inventory.toMutableMap()
        c.items.forEach { (id, qty) -> inv[id] = (inv[id] ?: 0) + qty }
        val keys = if (c.grantsKeyId != null) state.keysOwned + c.grantsKeyId else state.keysOwned
        val docs = if (c.grantsDocId != null) state.documentsOwned + c.grantsDocId else state.documentsOwned
        state = state.copy(
            inventory = inv,
            cash = state.cash + c.cashReward,
            keysOwned = keys,
            documentsOwned = docs,
            lootedContainers = state.lootedContainers + c.id
        )
        if (c.grantsDocId != null) advanceObjective("LOOT_DOC", c.grantsDocId, 1)
        if (c.unlocksSecretId != null) discoverSecret(c.unlocksSecretId)
        c.items.keys.forEach { itemId ->
            if (itemId == "scrap" || itemId == "medkit") {
                advanceObjective("COLLECT_ITEM", itemId, inv[itemId] ?: 0, absolute = true)
            }
        }
        gainXp(35)
        pushToast("غنائم من ${c.labelAr} (+$${c.cashReward})", "Looted ${c.labelEn} (+$${c.cashReward})")
        onStateChanged?.invoke(state)
        return true
    }

    fun discoverSecret(secretId: String): Boolean {
        val sec = LastDawnStoryCatalog.secrets.firstOrNull { it.id == secretId } ?: return false
        if (secretId in state.discoveredSecrets) return false
        state = state.copy(discoveredSecrets = state.discoveredSecrets + secretId)
        advanceObjective("UNLOCK_SECRET", secretId, 1)
        if (sec.unlocksQuestId != null && state.questStatuses[sec.unlocksQuestId] == null) {
            state = state.copy(questStatuses = state.questStatuses.toMutableMap().apply { put(sec.unlocksQuestId, QuestStatus.ACTIVE) })
        }
        addLivingLog("Discovered World Secret: ${sec.titleEn}")
        gainXp(90)
        pushToast("اكتشفت سراً مخفياً: ${sec.titleAr}!", "World Secret Found: ${sec.titleEn}!")
        onStateChanged?.invoke(state)
        return true
    }

    fun resolveActiveEvent(): Boolean {
        val ev = state.activeEvent ?: return false
        val inv = state.inventory.toMutableMap()
        ev.rewardItems.forEach { (id, qty) -> inv[id] = (inv[id] ?: 0) + qty }
        state = state.copy(inventory = inv, cash = state.cash + ev.rewardCash, activeEvent = null)
        addLivingLog("Resolved world event: ${ev.titleEn}")
        gainXp(85)
        pushToast("أتممت الحدث: ${ev.titleAr} (+$${ev.rewardCash})", "Completed: ${ev.titleEn} (+$${ev.rewardCash})")
        onStateChanged?.invoke(state)
        return true
    }

    fun mountVehicle(vehicleId: String): Boolean {
        val v = state.vehicles.firstOrNull { it.id == vehicleId } ?: return false
        if (!v.unlocked) {
            pushToast("المركبة مقفلة حالياً.", "Vehicle is locked.")
            return false
        }
        state = state.copy(mountedVehicleId = v.id, worldX = v.worldX, worldZ = v.worldZ, insideBuildingId = null)
        toggleVehicleEngine(true)
        onStateChanged?.invoke(state)
        return true
    }

    fun dismountVehicle() {
        val v = state.vehicles.firstOrNull { it.id == state.mountedVehicleId } ?: return
        vehicleSpeed = 0f
        state = state.copy(mountedVehicleId = null, worldX = v.worldX + 2.4f, worldZ = v.worldZ)
        onStateChanged?.invoke(state)
    }

    fun toggleVehicleEngine(forceState: Boolean? = null) {
        val id = state.mountedVehicleId ?: return
        val next = state.vehicles.map { v ->
            if (v.id == id) v.copy(engineOn = forceState ?: !v.engineOn) else v
        }
        state = state.copy(vehicles = next)
    }

    fun refuelVehicle(vehicleId: String): Boolean {
        val fuelCans = state.inventory["fuel"] ?: 0
        if (fuelCans <= 0) {
            pushToast("لا تملك عبوات وقود!", "No fuel cans available!")
            return false
        }
        val nextV = state.vehicles.map {
            if (it.id == vehicleId) it.copy(fuel = (it.fuel + 45f).coerceAtMost(it.kind.maxFuel)) else it
        }
        val inv = state.inventory.toMutableMap().apply { put("fuel", fuelCans - 1) }
        state = state.copy(vehicles = nextV, inventory = inv)
        pushToast("تم تزويد المركبة بالوقود.", "Vehicle refueled.")
        onStateChanged?.invoke(state)
        return true
    }

    fun repairVehicle(vehicleId: String): Boolean {
        val kits = state.inventory["repair_kit"] ?: 0
        if (kits <= 0) {
            pushToast("تحتاج عدة تصليح!", "Need a Repair Kit!")
            return false
        }
        val nextV = state.vehicles.map {
            if (it.id == vehicleId) it.copy(durability = (it.durability + 65f).coerceAtMost(it.kind.maxDurability)) else it
        }
        val inv = state.inventory.toMutableMap().apply { put("repair_kit", kits - 1) }
        state = state.copy(vehicles = nextV, inventory = inv)
        pushToast("تم إصلاح المركبة.", "Vehicle repaired.")
        onStateChanged?.invoke(state)
        return true
    }

    fun transferItemToTrunk(vehicleId: String, itemId: String, qty: Int): Boolean {
        val owned = state.inventory[itemId] ?: 0
        val v = state.vehicles.firstOrNull { it.id == vehicleId } ?: return false
        val used = v.trunkItems.values.sum()
        if (owned < qty || used + qty > v.kind.trunkCapacity || qty <= 0) return false
        val inv = state.inventory.toMutableMap().apply { put(itemId, owned - qty) }
        val nextV = state.vehicles.map {
            if (it.id == vehicleId) it.copy(trunkItems = it.trunkItems.toMutableMap().apply { put(itemId, (get(itemId) ?: 0) + qty) }) else it
        }
        state = state.copy(inventory = inv, vehicles = nextV)
        onStateChanged?.invoke(state)
        return true
    }

    fun useItem(itemId: String): Boolean {
        val count = state.inventory[itemId] ?: 0
        if (count <= 0) return false
        val inv = state.inventory.toMutableMap()
        when (itemId) {
            "medkit" -> state = state.copy(hp = (state.hp + 55f).coerceAtMost(state.maxHp))
            "bandage" -> state = state.copy(hp = (state.hp + 25f).coerceAtMost(state.maxHp))
            "food" -> state = state.copy(hunger = (state.hunger + 40f).coerceAtMost(100f))
            "water" -> state = state.copy(thirst = (state.thirst + 45f).coerceAtMost(100f))
            else -> return false
        }
        inv[itemId] = count - 1
        state = state.copy(inventory = inv)
        onStateChanged?.invoke(state)
        return true
    }

    fun craftRecipe(recipeId: String): Boolean {
        val rec = LastDawnSurvivalCatalog.recipes.firstOrNull { it.id == recipeId } ?: return false
        val inv = state.inventory.toMutableMap()
        if (rec.inputs.any { (id, qty) -> (inv[id] ?: 0) < qty }) {
            pushToast("الموارد غير كافية للتصنيع.", "Not enough materials to craft.")
            return false
        }
        rec.inputs.forEach { (id, qty) -> inv[id] = (inv[id] ?: 0) - qty }
        if (rec.outputItemId == "bag_upgrade") {
            state = state.copy(inventory = inv, bagCapacity = state.bagCapacity + 10)
            pushToast("تم توسيع الحقيبة (+10)!", "Backpack upgraded (+10 slots)!")
        } else {
            inv[rec.outputItemId] = (inv[rec.outputItemId] ?: 0) + rec.outputQty
            state = state.copy(inventory = inv)
            pushToast("تم تصنيع ${rec.labelAr}!", "Crafted ${rec.labelEn}!")
        }
        gainXp(25)
        onStateChanged?.invoke(state)
        return true
    }

    fun buyOrEquipWeapon(weaponId: String): Boolean {
        val w = LastDawnSurvivalCatalog.weaponById(weaponId)
        if (weaponId in state.ownedWeapons) {
            state = state.copy(equippedWeaponId = weaponId)
            primaryClassicWeapon = LastDawnWeaponBridge.toClassicWeaponId(weaponId)
            ammoInMag = w.magSize.coerceAtMost(maxOf(w.magSize, state.inventory["ammo"] ?: w.magSize))
            onStateChanged?.invoke(state)
            return true
        }
        if (state.cash < w.unlockCost) {
            pushToast("النقود غير كافية (${w.unlockCost}$)", "Need $${w.unlockCost}")
            return false
        }
        state = state.copy(
            cash = state.cash - w.unlockCost,
            ownedWeapons = state.ownedWeapons + weaponId,
            equippedWeaponId = weaponId,
            weaponUpgrades = state.weaponUpgrades.toMutableMap().apply { put(weaponId, 1) }
        )
        primaryClassicWeapon = LastDawnWeaponBridge.toClassicWeaponId(weaponId)
        ammoInMag = w.magSize
        pushToast("تم شراء وتجهيز ${w.nameAr}", "Purchased & equipped ${w.nameEn}")
        onStateChanged?.invoke(state)
        return true
    }

    fun upgradeWeapon(weaponId: String): Boolean {
        if (weaponId !in state.ownedWeapons) return false
        val cur = state.weaponUpgrades[weaponId] ?: 1
        if (cur >= 5) return false
        val workLvl = state.settlementLevels[SettlementFacility.WORKSHOP.id] ?: 1
        val costCash = (180 * cur * (1f - (workLvl - 1) * 0.1f)).toInt()
        val costScrap = 4 * cur
        val scrapNow = state.inventory["scrap"] ?: 0
        if (state.cash < costCash || scrapNow < costScrap) {
            pushToast("تحتاج $$costCash و $costScrap خردة", "Need $$costCash and $costScrap scrap")
            return false
        }
        val inv = state.inventory.toMutableMap().apply { put("scrap", scrapNow - costScrap) }
        val upg = state.weaponUpgrades.toMutableMap().apply { put(weaponId, cur + 1) }
        state = state.copy(cash = state.cash - costCash, inventory = inv, weaponUpgrades = upg)
        pushToast("تم تطوير السلاح إلى Lv.${cur + 1}", "Weapon upgraded to Lv.${cur + 1}")
        onStateChanged?.invoke(state)
        return true
    }

    fun upgradeSettlementFacility(facility: SettlementFacility): Boolean {
        val cur = state.settlementLevels[facility.id] ?: 1
        if (cur >= facility.maxLevel) return false
        val costScrap = facility.baseScrap * cur
        val costWood = facility.baseWood * cur
        val costCash = facility.baseCash * cur
        val inv = state.inventory.toMutableMap()
        if ((inv["scrap"] ?: 0) < costScrap || (inv["wood"] ?: 0) < costWood || state.cash < costCash) {
            pushToast("الموارد غير كافية لتطوير ${facility.labelAr}", "Not enough resources for ${facility.labelEn}")
            return false
        }
        inv["scrap"] = (inv["scrap"] ?: 0) - costScrap
        inv["wood"] = (inv["wood"] ?: 0) - costWood
        val levels = state.settlementLevels.toMutableMap().apply { put(facility.id, cur + 1) }
        val bagBonus = if (facility == SettlementFacility.STORAGE) 8 else 0
        state = state.copy(cash = state.cash - costCash, inventory = inv, settlementLevels = levels, bagCapacity = state.bagCapacity + bagBonus)
        addLivingLog("Upgraded New Dawn ${facility.labelEn} to Lv.${cur + 1}")
        advanceObjective("UPGRADE_FACILITY", facility.id, cur + 1, absolute = true)
        gainXp(65)
        pushToast("تم تطوير ${facility.labelAr} إلى Lv.${cur + 1}", "Upgraded ${facility.labelEn} to Lv.${cur + 1}")
        onStateChanged?.invoke(state)
        return true
    }

    fun applyDialogueChoice(choice: DialogueChoiceDef) {
        val reps = state.factionReps.toMutableMap()
        if (choice.factionId != null) {
            reps[choice.factionId] = ((reps[choice.factionId] ?: 0) + choice.repDelta).coerceIn(-100, 100)
        }
        val trust = state.companionTrust.toMutableMap()
        if (choice.companionId != null) {
            trust[choice.companionId] = ((trust[choice.companionId] ?: 0) + choice.trustDelta).coerceIn(0, 100)
        }
        val flags = if (choice.setsChoiceFlag != null) state.choiceFlags + choice.setsChoiceFlag else state.choiceFlags
        val rescued = if (choice.rescuesNpcId != null) state.rescuedNpcs + choice.rescuesNpcId else state.rescuedNpcs
        val qs = state.questStatuses.toMutableMap()
        if (choice.startsQuestId != null && qs[choice.startsQuestId] != QuestStatus.COMPLETED) {
            qs[choice.startsQuestId] = QuestStatus.ACTIVE
        }
        val ending = when (choice.setsChoiceFlag) {
            "ending_hope" -> LastDawnEnding.DAWN_OF_HOPE
            "ending_iron" -> LastDawnEnding.IRON_ORDER
            "ending_shadow" -> LastDawnEnding.SHADOW_SURVIVOR
            else -> state.achievedEnding
        }
        // Handle Trader NPC cash purchases cleanly!
        val inv = state.inventory.toMutableMap()
        var cashAfter = state.cash
        when (choice.setsChoiceFlag) {
            "trade_buy_ammo" -> if (cashAfter >= 60) { cashAfter -= 60; inv["ammo"] = (inv["ammo"] ?: 0) + 30; pushToast("تم شراء 30 طلقة ذخيرة", "Bought 30 Ammo") } else pushToast("تحتاج $60", "Need $60")
            "trade_buy_fuel" -> if (cashAfter >= 75) { cashAfter -= 75; inv["fuel"] = (inv["fuel"] ?: 0) + 1; pushToast("تم شراء عبوة وقود", "Bought 1 Fuel Can") } else pushToast("تحتاج $75", "Need $75")
            "trade_buy_medkit" -> if (cashAfter >= 85) { cashAfter -= 85; inv["medkit"] = (inv["medkit"] ?: 0) + 1; pushToast("تم شراء حقيبة إسعاف", "Bought 1 Medkit") } else pushToast("تحتاج $85", "Need $85")
            "trade_buy_repair" -> if (cashAfter >= 90) { cashAfter -= 90; inv["repair_kit"] = (inv["repair_kit"] ?: 0) + 1; pushToast("تم شراء عدة تصليح", "Bought 1 Repair Kit") } else pushToast("تحتاج $90", "Need $90")
        }
        val rescuedCount = if (choice.rescuesNpcId != null && choice.rescuesNpcId !in state.rescuedNpcs) state.settlementRescuedCount + 1 else state.settlementRescuedCount
        state = state.copy(
            cash = cashAfter,
            inventory = inv,
            factionReps = reps,
            companionTrust = trust,
            choiceFlags = flags,
            rescuedNpcs = rescued,
            settlementRescuedCount = rescuedCount,
            questStatuses = qs,
            achievedEnding = ending
        )
        if (choice.setsChoiceFlag != null) addLivingLog("Choice made: ${choice.setsChoiceFlag}")
        if (ending != null) {
            addLivingLog("Ending achieved: ${ending.titleEn}")
            pushToast("النهاية: ${ending.titleAr}!", "Ending reached: ${ending.titleEn}!")
        }
        onStateChanged?.invoke(state)
    }

    fun selectCompanion(companionId: String?): Boolean {
        if (companionId != null && companionId !in state.unlockedCompanions) return false
        state = state.copy(activeCompanionId = companionId)
        onStateChanged?.invoke(state)
        return true
    }

    fun activateQuest(questId: String): Boolean {
        val q = LastDawnStoryCatalog.questById(questId) ?: return false
        val st = state.questStatuses[questId] ?: QuestStatus.AVAILABLE
        if (st == QuestStatus.COMPLETED) return false
        val qs = state.questStatuses.toMutableMap().apply { put(questId, QuestStatus.ACTIVE) }
        state = state.copy(questStatuses = qs)
        onStateChanged?.invoke(state)
        return true
    }

    fun advanceObjective(kind: String, targetId: String, delta: Int, absolute: Boolean = false) {
        val prog = state.questProgress.toMutableMap()
        val qs = state.questStatuses.toMutableMap()
        val newlyCompleted = mutableListOf<LastDawnQuestDef>()

        for (q in LastDawnStoryCatalog.quests) {
            val status = qs[q.id] ?: continue
            if (status != QuestStatus.ACTIVE && status != QuestStatus.AVAILABLE) continue
            var changed = false
            for (obj in q.objectives) {
                if (obj.kind == kind && (obj.targetId == targetId || obj.targetId == "ANY")) {
                    val key = "${q.id}:${obj.id}"
                    val cur = prog[key] ?: 0
                    val next = if (absolute) maxOf(cur, delta) else cur + delta
                    prog[key] = next.coerceAtMost(obj.requiredCount)
                    changed = true
                }
            }
            if (changed && q.objectives.all { (prog["${q.id}:${it.id}"] ?: 0) >= it.requiredCount }) {
                qs[q.id] = QuestStatus.COMPLETED
                newlyCompleted.add(q)
            }
        }
        state = state.copy(questProgress = prog, questStatuses = qs)

        for (q in newlyCompleted) {
            val inv = state.inventory.toMutableMap()
            q.rewardItems.forEach { (id, qty) -> inv[id] = (inv[id] ?: 0) + qty }
            val reps = state.factionReps.toMutableMap()
            if (q.rewardFactionId != null) reps[q.rewardFactionId] = ((reps[q.rewardFactionId] ?: 0) + q.rewardReputation).coerceIn(-100, 100)
            val comps = if (q.unlocksCompanionId != null) state.unlockedCompanions + q.unlocksCompanionId else state.unlockedCompanions
            val flags = if (q.livingWorldFlag != null) state.livingWorldFlags + q.livingWorldFlag else state.livingWorldFlags
            val nextQs = state.questStatuses.toMutableMap()
            // Unlock downstream quests whose prereq just completed
            LastDawnStoryCatalog.quests.filter { it.prereqQuestId == q.id }.forEach { child ->
                if (nextQs[child.id] == null) nextQs[child.id] = QuestStatus.ACTIVE
            }
            val nextTerritories = state.territoryControl.toMutableMap()
            if (q.id == "in_03_police_armory") nextTerritories["west_police"] = "dawnkeepers"
            if (q.id == "fc_03_syndicate_territory") nextTerritories["harbor_docks"] = "red_horizon"
            if (q.id == "bh_01_fort_tyrant") nextTerritories["iron_base"] = "dawnkeepers"
            if (q.id == "mq_06_last_dawn_finale") nextTerritories["helix_lab"] = "dawnkeepers"
            state = state.copy(
                cash = state.cash + q.rewardCash,
                inventory = inv,
                factionReps = reps,
                unlockedCompanions = comps,
                livingWorldFlags = flags,
                territoryControl = nextTerritories,
                questStatuses = nextQs
            )
            gainXp(q.rewardXp)
            if (q.livingWorldFlag != null) addLivingLog("LIVING WORLD: ${q.livingWorldFlag} (from ${q.titleEn})")
            pushToast("اكتملت المهمة: ${q.titleAr} (+$${q.rewardCash})", "Quest Complete: ${q.titleEn} (+$${q.rewardCash})")
        }
    }

    /** Real geographic teleport ONLY for returning to New Dawn or debugging inside tests — normal travel is real walking/driving! */
    fun fastTravelToSettlement() {
        state = state.copy(
            worldX = LastDawnWorldBounds.ORIGIN_X,
            worldZ = LastDawnWorldBounds.ORIGIN_Z,
            insideBuildingId = null,
            currentFloor = 0,
            mountedVehicleId = null
        )
        ensureStreamingAroundPlayer(force = true)
        pushToast("عدت إلى مستوطنة الفجر الجديد", "Returned to New Dawn Settlement")
        onStateChanged?.invoke(state)
    }

    private fun buildHudSnapshot(curRegion: com.example.lastdawn.model.LastDawnRegionDef): LastDawnHudSnapshot {
        val weapon = LastDawnSurvivalCatalog.weaponById(state.equippedWeaponId)
        val bldg = state.insideBuildingId?.let { LastDawnWorldCatalog.buildingById(it) }
        val mounted = state.mountedVehicleId?.let { id -> state.vehicles.firstOrNull { it.id == id } }
        val activeQ = LastDawnStoryCatalog.quests.firstOrNull { state.questStatuses[it.id] == QuestStatus.ACTIVE }
        val qProgStr = activeQ?.objectives?.joinToString(" • ") { obj ->
            "${state.questProgress["${activeQ.id}:${obj.id}"] ?: 0}/${obj.requiredCount}"
        }.orEmpty()
        val boss = zombies.firstOrNull { it.type.isBoss && hypot(it.x - state.worldX, it.z - state.worldZ) <= 65f }
        val sx = LastDawnWorldBounds.sectorX(state.worldX)
        val sz = LastDawnWorldBounds.sectorZ(state.worldZ)
        return LastDawnHudSnapshot(
            worldX = state.worldX,
            worldZ = state.worldZ,
            yaw = state.yaw,
            sectorLabel = "$sx,$sz",
            activeSectorCount = loadedSectorKeys.size,
            regionId = curRegion.id,
            regionNameAr = curRegion.nameAr,
            regionNameEn = curRegion.nameEn,
            dangerLevel = curRegion.dangerLevel,
            insideBuildingId = bldg?.id,
            insideBuildingNameAr = bldg?.nameAr,
            insideBuildingNameEn = bldg?.nameEn,
            currentFloor = state.currentFloor,
            hp = state.hp,
            maxHp = state.maxHp,
            stamina = state.stamina,
            hunger = state.hunger,
            thirst = state.thirst,
            cash = state.cash,
            level = state.level,
            xp = state.xp,
            nextLevelXp = 180 + (state.level - 1) * 110,
            skillPoints = state.skillPoints,
            ammoInMag = ammoInMag,
            magSize = weapon.magSize,
            ammoReserve = state.inventory["ammo"] ?: 0,
            equippedWeaponId = weapon.id,
            isCrouching = crouching,
            isSprinting = sprinting,
            mountedVehicleId = mounted?.id,
            mountedVehicleFuel = mounted?.fuel ?: 0f,
            mountedVehicleMaxFuel = mounted?.kind?.maxFuel ?: 100f,
            mountedVehicleDurability = mounted?.durability ?: 0f,
            mountedVehicleMaxDurability = mounted?.kind?.maxDurability ?: 100f,
            mountedVehicleEngineOn = mounted?.engineOn ?: false,
            mountedVehicleSpeedKmh = (abs(vehicleSpeed) * 3.6f).toInt(),
            timeOfDayHours = state.timeOfDayHours,
            dayNumber = state.dayNumber,
            weather = weatherOverride ?: state.weather,
            activeZombieCount = zombies.size,
            nearbyBossNameAr = boss?.type?.labelAr,
            nearbyBossNameEn = boss?.type?.labelEn,
            nearbyBossHp = boss?.hp ?: 0,
            nearbyBossMaxHp = boss?.maxHp ?: 1,
            nearbyBossPhase = boss?.bossPhase ?: 1,
            interactPrompt = computeInteractPrompt(),
            activeQuestTitleAr = activeQ?.titleAr.orEmpty(),
            activeQuestTitleEn = activeQ?.titleEn.orEmpty(),
            activeQuestProgress = qProgStr,
            activeEvent = state.activeEvent,
            toastAr = lastToastAr,
            toastEn = lastToastEn,
            activeCompanionId = state.activeCompanionId,
            companionOrder = runCatching { CompanionOrder.valueOf(state.companionOrder) }.getOrDefault(CompanionOrder.FOLLOW),
            playerY = playerY,
            headlightsOn = state.headlightsOn,
            zombiesKilled = state.zombiesKilled,
            achievedEnding = state.achievedEnding,
            fps = fps,
            isAiming = isAiming,
            isPaused = isPaused,
            equippedWeaponNameAr = weapon.nameAr,
            equippedWeaponNameEn = weapon.nameEn,
            secondaryWeaponId = state.secondaryWeaponId,
            secondaryAmmoInMag = secondaryAmmoInMag,
            secondaryAmmoReserve = state.inventory["ammo"] ?: 0,
            medkitCount = (state.inventory["medkit"] ?: 0) + (state.inventory["bandage"] ?: 0),
            foodCount = state.inventory["food"] ?: 0,
            waterCount = state.inventory["water"] ?: 0,
            grenadeCount = state.inventory["grenade"] ?: 0,
            totalBagItems = state.inventory.values.sum(),
            bagCapacity = state.bagCapacity,
            zombiesRemaining = zombies.count { it.insideBuildingId == state.insideBuildingId && it.floor == state.currentFloor },
            cameraAngleMode = state.cameraAngleMode,
            recoilKick = recoilKick,
            muzzleFlashActive = muzzleFlashTimer > 0f,
            activeQuestDescAr = activeQ?.descAr.orEmpty(),
            activeQuestDescEn = activeQ?.descEn.orEmpty(),
            stageCode = "STG ${curRegion.dangerLevel} - W${state.dayNumber}/${(state.zombiesKilled % 6) + 1}",
            activeCharacterPreset = activeCharacterPreset,
            activeBackpackTier = activeBackpackTier,
            equippedClassicWeapon = primaryClassicWeapon,
            secondaryClassicWeapon = secondaryClassicWeapon,
            activeWeaponSlot = activeWeaponSlot,
            cameraPitchDeg = cameraPitchDeg,
            reloadProgress = if (reloadTimer > 0f) (1f - (reloadTimer / 1.25f)).coerceIn(0f, 1f) else 0f
        )
    }
}
