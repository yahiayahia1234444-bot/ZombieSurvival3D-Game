package com.example.game.inventory

import com.example.engine.SimMatchSummary
import com.example.game.model.AppLanguage
import com.example.game.model.BackpackTier
import com.example.game.model.CampaignCatalog
import com.example.game.model.CraftRecipeId
import com.example.game.model.EquipmentCategory
import com.example.game.model.EquipmentId
import com.example.game.model.GameCatalog
import com.example.game.model.PlayerProfile
import com.example.game.model.TreasureId
import com.example.game.model.WeaponCategory
import com.example.game.model.WeaponId

/** Sorting modes for the unified Free Fire-style Survival Backpack slot grid. */
enum class InventorySortMode(val labelAr: String, val labelEn: String, val labelFr: String) {
    CATEGORY("الفئة", "Category", "Catégorie"),
    NAME("الاسم", "Name", "Nom"),
    QUANTITY_DESC("الكمية", "Qty", "Qté"),
    RARITY_DESC("الندرة", "Rarity", "Rareté"),
    WEIGHT_DESC("الوزن", "Weight", "Poids");

    fun label(lang: AppLanguage): String = when (lang) {
        AppLanguage.AR -> labelAr
        AppLanguage.FR -> labelFr
        AppLanguage.EN -> labelEn
    }

    fun next(): InventorySortMode {
        val list = entries
        return list[(ordinal + 1) % list.size]
    }
}

/** Category filter for the unified slot grid inside both Lobby and In-Match backpacks. */
enum class InventoryGridCategory(val tag: String, val labelAr: String, val labelEn: String, val labelFr: String) {
    ALL("all", "الكل", "All", "Tout"),
    WEAPONS("weapons", "أسلحة", "Weapons", "Armes"),
    AMMO("ammo", "ذخيرة", "Ammo", "Munitions"),
    MEDICAL("medical", "علاج", "Meds", "Soin"),
    GRENADES("grenades", "قنابل", "Grenades", "Grenades"),
    FOOD_WATER("food_water", "طعام/ماء", "Food/Water", "Vivres"),
    RESOURCES("resources", "موارد", "Resources", "Ressources"),
    GEAR("gear", "معدات", "Gear", "Équip.");

    fun label(lang: AppLanguage): String = when (lang) {
        AppLanguage.AR -> labelAr
        AppLanguage.FR -> labelFr
        AppLanguage.EN -> labelEn
    }
}

/** A single stacked tile in the unified Free Fire-style backpack grid. */
data class InventoryGridItem(
    val id: String,
    val itemKey: String,
    val category: InventoryGridCategory,
    val nameAr: String,
    val nameEn: String,
    val nameFr: String,
    val descriptionAr: String,
    val descriptionEn: String,
    val descriptionFr: String,
    val quantity: Int,
    val stackLimit: Int,
    val slotCost: Int,
    val unitWeightKg: Float,
    val totalWeightKg: Float,
    val rarityRank: Int,
    val rarityColorHex: Long,
    val droppable: Boolean,
    val splittable: Boolean,
    val usable: Boolean,
    val weaponId: WeaponId? = null,
    val equipmentId: EquipmentId? = null,
    val treasureId: TreasureId? = null,
    val equippedSlot: Int = 0
) {
    fun title(lang: AppLanguage): String = when (lang) {
        AppLanguage.AR -> nameAr
        AppLanguage.FR -> nameFr
        AppLanguage.EN -> nameEn
    }

    fun description(lang: AppLanguage): String = when (lang) {
        AppLanguage.AR -> descriptionAr
        AppLanguage.FR -> descriptionFr
        AppLanguage.EN -> descriptionEn
    }
}

/** Conservative stack split outcome guaranteeing kept + split == original (zero dup/loss). */
data class StackSplitResult(
    val originalTotal: Int,
    val keptInSource: Int,
    val movedToTarget: Int
)

/**
 * Exact 3D backpack silhouette parameters linked directly to [BackpackTier].
 * Both in-game [com.example.engine.ZombieGlRenderer] and the 360° turntable
 * [com.example.engine.CharacterPreviewSurface] render from this single spec.
 */
data class Backpack3dSpec(
    val tier: BackpackTier,
    val width: Float,
    val height: Float,
    val depth: Float,
    val offsetBack: Float,
    val offsetY: Float,
    val hasSidePouches: Boolean,
    val hasTopBedroll: Boolean,
    val hasRadioAntenna: Boolean,
    val hasExoFrame: Boolean,
    val hasSideCanisters: Boolean,
    val hasGlowStrip: Boolean,
    val packR: Float,
    val packG: Float,
    val packB: Float,
    val accentR: Float,
    val accentG: Float,
    val accentB: Float
)

/** Unified read-only inventory snapshot exposed to UI, Gameplay HUD, and 3D renderer. */
data class InventorySnapshot(
    val backpackTier: BackpackTier,
    val usedSlots: Int,
    val maxSlots: Int,
    val remainingSlots: Int,
    val usedWeightKg: Float,
    val maxWeightKg: Float,
    val remainingWeightKg: Float,
    val isOverSlots: Boolean,
    val isOverWeight: Boolean,
    val isOverCapacity: Boolean,
    val weaponSlots: Int,
    val ammoSlots: Int,
    val consumableSlots: Int,
    val materialSlots: Int,
    val treasureSlots: Int,
    val slot1: WeaponId?,
    val slot2: WeaponId?,
    val activeSlot: Int,
    val orderedWeapons: List<WeaponId>,
    val ammoByCategory: Map<WeaponCategory, Int>,
    val ownedEquipment: List<EquipmentId>,
    val ownedTreasures: List<TreasureId>,
    val visualSpec: Backpack3dSpec
)

enum class InventoryErrorCode {
    INSUFFICIENT_CASH,
    BACKPACK_FULL_SLOTS,
    BACKPACK_OVERWEIGHT,
    ALREADY_OWNED,
    NOT_OWNED,
    INVALID_QTY,
    INSUFFICIENT_MATERIALS,
    OUT_OF_STOCK,
    LOWER_TIER,
    INVALID_ITEM,
    DUPLICATE_TX
}

sealed class InventoryResult {
    data class Success(
        val profile: PlayerProfile,
        val operation: String,
        val messageAr: String,
        val messageEn: String
    ) : InventoryResult()

    data class Error(
        val code: InventoryErrorCode,
        val messageAr: String,
        val messageEn: String
    ) : InventoryResult()
}

/**
 * Central single source of truth for Zombie Survival 3D's Inventory System.
 * All backpack UI actions, Shop purchases, Crafting recipes, Gameplay match reconciliation,
 * persistence sanitization, capacity/weight enforcement, and 3D backpack meshes flow through here.
 */
object InventoryManager {

    const val WEAPON_SLOT_COST = 2
    const val WEAPON_WEIGHT_KG = 2.0f
    const val MEDKIT_WEIGHT_KG = 0.25f
    const val GRENADE_WEIGHT_KG = 0.35f
    const val FOOD_WEIGHT_KG = 0.20f
    const val WATER_WEIGHT_KG = 0.30f
    const val MATERIAL_WEIGHT_KG = 0.05f
    const val TREASURE_WEIGHT_KG = 0.50f

    /** Returns the distinct 3D mesh specification for each [BackpackTier]. */
    fun visualSpecFor(tier: BackpackTier): Backpack3dSpec = when (tier) {
        BackpackTier.STARTER -> Backpack3dSpec(
            tier = tier,
            width = 0.25f,
            height = 0.28f,
            depth = 0.11f,
            offsetBack = 0.20f,
            offsetY = -0.02f,
            hasSidePouches = false,
            hasTopBedroll = false,
            hasRadioAntenna = false,
            hasExoFrame = false,
            hasSideCanisters = false,
            hasGlowStrip = false,
            packR = tier.packR, packG = tier.packG, packB = tier.packB,
            accentR = tier.accentR, accentG = tier.accentG, accentB = tier.accentB
        )
        BackpackTier.TACTICAL -> Backpack3dSpec(
            tier = tier,
            width = 0.32f,
            height = 0.36f,
            depth = 0.15f,
            offsetBack = 0.22f,
            offsetY = 0.01f,
            hasSidePouches = true,
            hasTopBedroll = false,
            hasRadioAntenna = false,
            hasExoFrame = false,
            hasSideCanisters = false,
            hasGlowStrip = true,
            packR = tier.packR, packG = tier.packG, packB = tier.packB,
            accentR = tier.accentR, accentG = tier.accentG, accentB = tier.accentB
        )
        BackpackTier.MILITARY -> Backpack3dSpec(
            tier = tier,
            width = 0.38f,
            height = 0.44f,
            depth = 0.19f,
            offsetBack = 0.24f,
            offsetY = 0.03f,
            hasSidePouches = true,
            hasTopBedroll = true,
            hasRadioAntenna = true,
            hasExoFrame = false,
            hasSideCanisters = false,
            hasGlowStrip = true,
            packR = tier.packR, packG = tier.packG, packB = tier.packB,
            accentR = tier.accentR, accentG = tier.accentG, accentB = tier.accentB
        )
        BackpackTier.VAULT -> Backpack3dSpec(
            tier = tier,
            width = 0.44f,
            height = 0.50f,
            depth = 0.23f,
            offsetBack = 0.26f,
            offsetY = 0.05f,
            hasSidePouches = true,
            hasTopBedroll = true,
            hasRadioAntenna = true,
            hasExoFrame = true,
            hasSideCanisters = true,
            hasGlowStrip = true,
            packR = tier.packR, packG = tier.packG, packB = tier.packB,
            accentR = tier.accentR, accentG = tier.accentG, accentB = tier.accentB
        )
        BackpackTier.ADVANCED -> Backpack3dSpec(
            tier = tier,
            width = 0.47f,
            height = 0.53f,
            depth = 0.24f,
            offsetBack = 0.27f,
            offsetY = 0.06f,
            hasSidePouches = true,
            hasTopBedroll = true,
            hasRadioAntenna = true,
            hasExoFrame = true,
            hasSideCanisters = true,
            hasGlowStrip = true,
            packR = tier.packR, packG = tier.packG, packB = tier.packB,
            accentR = tier.accentR, accentG = tier.accentG, accentB = tier.accentB
        )
        BackpackTier.ELITE -> Backpack3dSpec(
            tier = tier,
            width = 0.50f,
            height = 0.56f,
            depth = 0.26f,
            offsetBack = 0.28f,
            offsetY = 0.07f,
            hasSidePouches = true,
            hasTopBedroll = true,
            hasRadioAntenna = true,
            hasExoFrame = true,
            hasSideCanisters = true,
            hasGlowStrip = true,
            packR = tier.packR, packG = tier.packG, packB = tier.packB,
            accentR = tier.accentR, accentG = tier.accentG, accentB = tier.accentB
        )
    }

    /** Equipment utility bonus to carry weight (keeps armor/gear meaningfully tied to weight). */
    fun maxWeightKgFor(profile: PlayerProfile): Float {
        val gearBonusKg = profile.ownedEquipment
            .mapNotNull { EquipmentId.fromName(it) }
            .sumOf { (it.bagBonus * 0.75).toDouble() }
            .toFloat()
        return profile.backpack().maxWeightKg + gearBonusKg
    }

    fun snapshot(profile: PlayerProfile): InventorySnapshot {
        val clean = sanitize(profile)
        val tier = clean.backpack()
        val maxSlots = clean.effectiveBackpackCapacity().coerceAtLeast(1)
        val usedSlots = clean.usedBackpackSlots()
        val maxKg = maxWeightKgFor(clean).coerceAtLeast(1f)
        val usedKg = clean.totalBagWeightKg().coerceAtLeast(0f)
        val overSlots = usedSlots > maxSlots
        val overWeight = usedKg > maxKg
        return InventorySnapshot(
            backpackTier = tier,
            usedSlots = usedSlots,
            maxSlots = maxSlots,
            remainingSlots = (maxSlots - usedSlots).coerceAtLeast(0),
            usedWeightKg = usedKg,
            maxWeightKg = maxKg,
            remainingWeightKg = (maxKg - usedKg).coerceAtLeast(0f),
            isOverSlots = overSlots,
            isOverWeight = overWeight,
            isOverCapacity = overSlots || overWeight,
            weaponSlots = clean.weaponUsedSlots(),
            ammoSlots = clean.ammoUsedSlots(),
            consumableSlots = clean.consumableUsedSlots(),
            materialSlots = clean.materialUsedSlots(),
            treasureSlots = clean.treasureUsedSlots(),
            slot1 = clean.slotWeapon(1),
            slot2 = clean.slotWeapon(2),
            activeSlot = clean.activeSlot.coerceIn(1, 2),
            orderedWeapons = clean.orderedOwnedWeapons(),
            ammoByCategory = clean.ammoByCategory(),
            ownedEquipment = EquipmentId.entries.filter { clean.ownsEquipment(it) },
            ownedTreasures = TreasureId.entries.filter { clean.treasureCount(it) > 0 },
            visualSpec = visualSpecFor(tier)
        )
    }

    /** Deduplicates weapons, equipment, bag order, clamps negative quantities, and repairs orphaned slots. */
    fun sanitize(profile: PlayerProfile): PlayerProfile {
        val validWeaponNames = WeaponId.entries.map { it.name }.toSet()
        val validEquipmentNames = EquipmentId.entries.map { it.name }.toSet()
        val dedupWeapons = profile.ownedWeapons
            .filter { it in validWeaponNames }
            .distinct()
            .ifEmpty { listOf(WeaponId.RED9.name) }
        val ownedSet = dedupWeapons.toSet()
        val dedupOrder = buildList {
            profile.weaponBagOrder.forEach { if (it in ownedSet && !contains(it)) add(it) }
            dedupWeapons.forEach { if (!contains(it)) add(it) }
        }
        val primary = profile.primaryWeaponSlot.takeIf { it in ownedSet }
            ?: profile.equippedWeapon.takeIf { it in ownedSet }
            ?: dedupWeapons.first()
        val secondary = profile.secondaryWeaponSlot.takeIf { it in ownedSet && it != primary }.orEmpty()
        val activeSlot = if (profile.activeSlot == 2 && secondary.isNotBlank()) 2 else 1
        val equipped = if (activeSlot == 2 && secondary.isNotBlank()) secondary else primary

        val cleanAmmo = linkedMapOf<String, Long>()
        profile.ammoReserve.forEach { (k, v) ->
            if (k in validWeaponNames && v > 0L) cleanAmmo[k] = v
        }
        val cleanEq = profile.ownedEquipment.filter { it in validEquipmentNames }.distinct()
        val cleanTreasures = linkedMapOf<String, Long>()
        profile.treasures.forEach { (k, v) ->
            if (v > 0L) cleanTreasures[k] = v
        }
        return profile.copy(
            ownedWeapons = dedupWeapons,
            weaponBagOrder = dedupOrder,
            primaryWeaponSlot = primary,
            secondaryWeaponSlot = secondary,
            activeSlot = activeSlot,
            equippedWeapon = equipped,
            ownedEquipment = cleanEq,
            equippedHelmet = profile.equippedHelmet.takeIf { it in cleanEq }.orEmpty(),
            equippedArmor = profile.equippedArmor.takeIf { it in cleanEq }.orEmpty(),
            equippedUtility = profile.equippedUtility.takeIf { it in cleanEq }.orEmpty(),
            backpackTier = profile.backpackTier.coerceIn(1L, 6L),
            medkits = profile.medkits.coerceAtLeast(0L),
            grenades = profile.grenades.coerceAtLeast(0L),
            foodRations = profile.foodRations.coerceAtLeast(0L),
            waterBottles = profile.waterBottles.coerceAtLeast(0L),
            scrap = profile.scrap.coerceAtLeast(0L),
            gunpowder = profile.gunpowder.coerceAtLeast(0L),
            herbs = profile.herbs.coerceAtLeast(0L),
            electronics = profile.electronics.coerceAtLeast(0L),
            rareParts = profile.rareParts.coerceAtLeast(0L),
            ammoReserve = cleanAmmo,
            treasures = cleanTreasures
        )
    }

    private fun checkCapacity(profile: PlayerProfile, addSlots: Int, addWeightKg: Float): InventoryResult.Error? {
        val snap = snapshot(profile)
        if (snap.usedSlots + addSlots > snap.maxSlots) {
            return InventoryResult.Error(
                InventoryErrorCode.BACKPACK_FULL_SLOTS,
                "الحقيبة ممتلئة (${snap.usedSlots}/${snap.maxSlots})! رقِّ الحقيبة أو أسقط عناصر",
                "Backpack full (${snap.usedSlots}/${snap.maxSlots})! Upgrade or drop items"
            )
        }
        if (snap.usedWeightKg + addWeightKg > snap.maxWeightKg + 0.01f) {
            return InventoryResult.Error(
                InventoryErrorCode.BACKPACK_OVERWEIGHT,
                "تجاوزت الحد الأقصى للوزن (${String.format("%.1f", snap.usedWeightKg)}/${String.format("%.0f", snap.maxWeightKg)}kg)!",
                "Over max carry weight (${String.format("%.1f", snap.usedWeightKg)}/${String.format("%.0f", snap.maxWeightKg)}kg)!"
            )
        }
        return null
    }

    fun buyWeapon(profile: PlayerProfile, weapon: WeaponId, specialOffer: Boolean = false, nowMs: Long = System.currentTimeMillis()): InventoryResult {
        val p = sanitize(profile)
        if (p.ownsWeapon(weapon)) {
            return InventoryResult.Error(InventoryErrorCode.ALREADY_OWNED, "السلاح مملوك بالفعل", "Weapon already owned")
        }
        val ammoStart = weapon.startingReserve.toLong()
        val addSlots = WEAPON_SLOT_COST + ((ammoStart + 59L) / 60L).toInt()
        val addWeight = WEAPON_WEIGHT_KG + ammoStart * weapon.ammoWeight
        checkCapacity(p, addSlots, addWeight)?.let { return it }

        val useOffer = specialOffer && weapon == GameCatalog.specialOfferWeapon
        val price = if (useOffer) GameCatalog.SPECIAL_OFFER_DISCOUNT_PRICE else weapon.price
        if (p.cash < price) {
            return InventoryResult.Error(InventoryErrorCode.INSUFFICIENT_CASH, "رصيد النقود غير كافٍ", "Insufficient cash")
        }
        val nextWeapons = (p.ownedWeapons + weapon.name).distinct()
        val nextOrder = (p.weaponBagOrder + nextWeapons).distinct()
        val nextUpgrades = p.weaponUpgrades.toMutableMap().apply { put(weapon.name, PlayerProfile.defaultStatMap()) }
        val nextAmmo = p.ammoReserve.toMutableMap().apply { put(weapon.name, ammoStart) }
        val stamp = maxOf(nowMs, p.loadoutModifiedAt + 1L)
        val fillSecondary = p.secondaryWeaponSlot.isBlank() && p.primaryWeaponSlot != weapon.name
        val updated = p.copy(
            cash = p.cash - price,
            ownedWeapons = nextWeapons,
            equippedWeapon = weapon.name,
            primaryWeaponSlot = if (fillSecondary) p.primaryWeaponSlot.ifBlank { p.equippedWeapon } else weapon.name,
            secondaryWeaponSlot = if (fillSecondary) weapon.name else p.secondaryWeaponSlot,
            activeSlot = if (fillSecondary) 2 else 1,
            weaponBagOrder = nextOrder,
            loadoutModifiedAt = stamp,
            weaponUpgrades = nextUpgrades,
            ammoReserve = nextAmmo
        ).withOperation("BUY_WEAPON:${weapon.name}:$price")
        return InventoryResult.Success(
            profile = sanitize(updated),
            operation = "BUY_WEAPON:${weapon.name}",
            messageAr = "تم شراء ${weapon.nameAr} وحفظه في الحقيبة!",
            messageEn = "Purchased & stored ${weapon.nameEn}!"
        )
    }

    fun buyBackpack(profile: PlayerProfile, tier: BackpackTier): InventoryResult {
        val p = sanitize(profile)
        if (tier.tier <= p.backpackTier.toInt()) {
            return InventoryResult.Error(InventoryErrorCode.LOWER_TIER, "تمتلك هذه الحقيبة أو أعلى منها", "Already own this tier or higher")
        }
        if (p.cash < tier.price) {
            return InventoryResult.Error(InventoryErrorCode.INSUFFICIENT_CASH, "رصيد النقود غير كافٍ", "Insufficient cash")
        }
        val updated = p.copy(
            cash = p.cash - tier.price,
            backpackTier = tier.tier.toLong()
        ).withOperation("BUY_BACKPACK:T${tier.tier}:${tier.price}")
        return InventoryResult.Success(
            profile = sanitize(updated),
            operation = "BUY_BACKPACK:${tier.tier}",
            messageAr = "تم تجهيز ${tier.nameAr} (${tier.capacity} خانة • ${tier.maxWeightKg.toInt()}kg)!",
            messageEn = "Equipped ${tier.nameEn} (${tier.capacity} slots • ${tier.maxWeightKg.toInt()}kg)!"
        )
    }

    fun buyEquipment(profile: PlayerProfile, item: EquipmentId): InventoryResult {
        val p = sanitize(profile)
        if (p.ownsEquipment(item)) return equipEquipment(p, item)
        if (p.cash < item.price) {
            return InventoryResult.Error(InventoryErrorCode.INSUFFICIENT_CASH, "رصيد النقود غير كافٍ", "Insufficient cash")
        }
        val nextOwned = (p.ownedEquipment + item.name).distinct()
        val updated = when (item.category) {
            EquipmentCategory.HELMET -> p.copy(cash = p.cash - item.price, ownedEquipment = nextOwned, equippedHelmet = item.name)
            EquipmentCategory.ARMOR -> p.copy(cash = p.cash - item.price, ownedEquipment = nextOwned, equippedArmor = item.name)
            EquipmentCategory.UTILITY -> p.copy(cash = p.cash - item.price, ownedEquipment = nextOwned, equippedUtility = item.name)
            else -> p.copy(cash = p.cash - item.price, ownedEquipment = nextOwned)
        }.withOperation("BUY_EQ:${item.name}:${item.price}")
        return InventoryResult.Success(
            profile = sanitize(updated),
            operation = "BUY_EQ:${item.name}",
            messageAr = "تم شراء وتجهيز ${item.nameAr}!",
            messageEn = "Purchased & equipped ${item.nameEn}!"
        )
    }

    fun equipEquipment(profile: PlayerProfile, item: EquipmentId): InventoryResult {
        val p = sanitize(profile)
        if (!p.ownsEquipment(item)) {
            return InventoryResult.Error(InventoryErrorCode.NOT_OWNED, "غير مملوك", "Not owned")
        }
        val updated = when (item.category) {
            EquipmentCategory.HELMET -> p.copy(equippedHelmet = item.name)
            EquipmentCategory.ARMOR -> p.copy(equippedArmor = item.name)
            EquipmentCategory.UTILITY -> p.copy(equippedUtility = item.name)
            else -> return InventoryResult.Success(p, "NOOP", "${item.nameAr} مفعّل تلقائياً", "${item.nameEn} active passively")
        }.withOperation("EQUIP_EQ:${item.name}")
        return InventoryResult.Success(
            profile = sanitize(updated),
            operation = "EQUIP_EQ:${item.name}",
            messageAr = "تم تجهيز ${item.nameAr}",
            messageEn = "Equipped ${item.nameEn}"
        )
    }

    fun equipWeaponInSlot(profile: PlayerProfile, weapon: WeaponId, slot: Int, nowMs: Long = System.currentTimeMillis()): InventoryResult {
        val p = sanitize(profile)
        if (!p.ownsWeapon(weapon)) {
            return InventoryResult.Error(InventoryErrorCode.NOT_OWNED, "يجب شراء السلاح أولاً", "Buy this weapon first")
        }
        val targetSlot = slot.coerceIn(1, 2)
        val curPrimary = p.primaryWeaponSlot.ifBlank { p.equippedWeapon }
        val curSecondary = p.secondaryWeaponSlot
        val nextPrimary: String
        val nextSecondary: String
        if (targetSlot == 1) {
            nextPrimary = weapon.name
            nextSecondary = if (curSecondary == weapon.name) curPrimary.takeIf { it != weapon.name }.orEmpty() else curSecondary
        } else {
            nextPrimary = if (curPrimary == weapon.name) curSecondary.ifBlank { weapon.name } else curPrimary
            nextSecondary = if (nextPrimary == weapon.name) "" else weapon.name
        }
        val stamp = maxOf(nowMs, p.loadoutModifiedAt + 1L)
        val updated = p.copy(
            equippedWeapon = weapon.name,
            primaryWeaponSlot = nextPrimary,
            secondaryWeaponSlot = nextSecondary,
            activeSlot = targetSlot,
            weaponBagOrder = p.orderedOwnedWeapons().map { it.name },
            loadoutModifiedAt = stamp
        ).withOperation("EQUIP_WPN:${weapon.name}:S$targetSlot")
        return InventoryResult.Success(
            profile = sanitize(updated),
            operation = "EQUIP_WPN:${weapon.name}:S$targetSlot",
            messageAr = "تم تجهيز ${weapon.nameAr} في الخانة $targetSlot",
            messageEn = "Equipped ${weapon.nameEn} in Slot $targetSlot"
        )
    }

    fun swapEquippedSlots(profile: PlayerProfile, nowMs: Long = System.currentTimeMillis()): InventoryResult {
        val p = sanitize(profile)
        val s1 = p.slotWeapon(1) ?: return InventoryResult.Error(InventoryErrorCode.NOT_OWNED, "لا يوجد سلاح", "No weapon")
        val s2 = p.slotWeapon(2) ?: return swapActiveSlot(p, nowMs)
        val stamp = maxOf(nowMs, p.loadoutModifiedAt + 1L)
        val nextEquipped = if (p.activeSlot == 1) s2.name else s1.name
        val nextOrder = p.orderedOwnedWeapons().map { it.name }.toMutableList()
        val i1 = nextOrder.indexOf(s1.name)
        val i2 = nextOrder.indexOf(s2.name)
        if (i1 >= 0 && i2 >= 0) {
            nextOrder[i1] = s2.name
            nextOrder[i2] = s1.name
        }
        val updated = p.copy(
            primaryWeaponSlot = s2.name,
            secondaryWeaponSlot = s1.name,
            equippedWeapon = nextEquipped,
            weaponBagOrder = nextOrder,
            loadoutModifiedAt = stamp
        ).withOperation("SWAP_SLOTS:${s1.name}<>${s2.name}")
        return InventoryResult.Success(
            profile = sanitize(updated),
            operation = "SWAP_SLOTS",
            messageAr = "تم تبديل موضعي الخانة 1 و 2",
            messageEn = "Swapped Slot 1 & Slot 2 weapons"
        )
    }

    fun swapActiveSlot(profile: PlayerProfile, nowMs: Long = System.currentTimeMillis()): InventoryResult {
        val p = sanitize(profile)
        val nextSlot = if (p.activeSlot == 1) 2 else 1
        val resolvedSlot = if (p.slotWeapon(nextSlot) != null) nextSlot else 1
        val target = p.slotWeapon(resolvedSlot) ?: p.slotWeapon(1)
            ?: return InventoryResult.Error(InventoryErrorCode.NOT_OWNED, "لا يوجد سلاح", "No weapon")
        val stamp = maxOf(nowMs, p.loadoutModifiedAt + 1L)
        val updated = p.copy(
            equippedWeapon = target.name,
            activeSlot = resolvedSlot,
            loadoutModifiedAt = stamp
        )
        return InventoryResult.Success(
            profile = sanitize(updated),
            operation = "ACTIVE_SLOT:$resolvedSlot",
            messageAr = "تم التبديل إلى ${target.nameAr}",
            messageEn = "Switched to ${target.nameEn}"
        )
    }

    fun reorderWeapons(profile: PlayerProfile, newOrder: List<WeaponId>, nowMs: Long = System.currentTimeMillis()): InventoryResult {
        val p = sanitize(profile)
        val ownedSet = p.ownedWeapons.toSet()
        val sanitizedOrder = buildList {
            newOrder.forEach { if (it.name in ownedSet && !contains(it.name)) add(it.name) }
            p.ownedWeapons.forEach { if (it in ownedSet && !contains(it)) add(it) }
        }
        val stamp = maxOf(nowMs, p.loadoutModifiedAt + 1L)
        val updated = p.copy(weaponBagOrder = sanitizedOrder, loadoutModifiedAt = stamp)
            .withOperation("REORDER_BAG")
        return InventoryResult.Success(
            profile = sanitize(updated),
            operation = "REORDER_BAG",
            messageAr = "تم حفظ ترتيب الأسلحة",
            messageEn = "Saved weapon order"
        )
    }

    fun moveWeapon(profile: PlayerProfile, weapon: WeaponId, delta: Int, nowMs: Long = System.currentTimeMillis()): InventoryResult {
        val p = sanitize(profile)
        val current = p.orderedOwnedWeapons().toMutableList()
        val idx = current.indexOf(weapon)
        if (idx < 0) return InventoryResult.Error(InventoryErrorCode.NOT_OWNED, "السلاح غير موجود", "Weapon not found")
        val targetIdx = (idx + delta).coerceIn(0, current.lastIndex)
        if (targetIdx == idx) return InventoryResult.Success(p, "NOOP", "", "")
        val item = current.removeAt(idx)
        current.add(targetIdx, item)
        return reorderWeapons(p, current, nowMs)
    }

    fun buyMedkit(profile: PlayerProfile): InventoryResult {
        val p = sanitize(profile)
        val beforeSlots = ((p.medkits + 4L) / 5L).toInt()
        val afterSlots = (((p.medkits + 1L) + 4L) / 5L).toInt()
        checkCapacity(p, addSlots = (afterSlots - beforeSlots).coerceAtLeast(0), addWeightKg = MEDKIT_WEIGHT_KG)?.let { return it }
        if (p.cash < GameCatalog.MEDKIT_PRICE) {
            return InventoryResult.Error(InventoryErrorCode.INSUFFICIENT_CASH, "رصيد غير كافٍ", "Not enough cash")
        }
        val updated = p.copy(
            cash = p.cash - GameCatalog.MEDKIT_PRICE,
            medkits = p.medkits + 1L
        ).withOperation("BUY_MEDKIT:1")
        return InventoryResult.Success(sanitize(updated), "BUY_MEDKIT", "تم شراء حقيبة علاج", "Bought medkit")
    }

    fun buyGrenade(profile: PlayerProfile): InventoryResult {
        val p = sanitize(profile)
        val beforeSlots = ((p.grenades + 4L) / 5L).toInt()
        val afterSlots = (((p.grenades + 1L) + 4L) / 5L).toInt()
        checkCapacity(p, addSlots = (afterSlots - beforeSlots).coerceAtLeast(0), addWeightKg = GRENADE_WEIGHT_KG)?.let { return it }
        if (p.cash < GameCatalog.GRENADE_PRICE) {
            return InventoryResult.Error(InventoryErrorCode.INSUFFICIENT_CASH, "رصيد غير كافٍ", "Not enough cash")
        }
        val updated = p.copy(
            cash = p.cash - GameCatalog.GRENADE_PRICE,
            grenades = p.grenades + 1L
        ).withOperation("BUY_GRENADE:1")
        return InventoryResult.Success(sanitize(updated), "BUY_GRENADE", "تم شراء قنبلة", "Bought grenade")
    }

    fun buyAmmoBundle(profile: PlayerProfile, weapon: WeaponId): InventoryResult {
        val p = sanitize(profile)
        if (!p.ownsWeapon(weapon)) {
            return InventoryResult.Error(InventoryErrorCode.NOT_OWNED, "يجب شراء السلاح أولاً", "Own this weapon first")
        }
        val add = if (weapon == WeaponId.BAZOOKA) 3L else 24L
        val beforeSlots = p.ammoSlotsFor(weapon)
        val afterSlots = (((p.ammoFor(weapon).toLong() + add) + 59L) / 60L).toInt()
        checkCapacity(p, addSlots = (afterSlots - beforeSlots).coerceAtLeast(0), addWeightKg = add * weapon.ammoWeight)?.let { return it }
        if (p.cash < GameCatalog.AMMO_BUNDLE_PRICE) {
            return InventoryResult.Error(InventoryErrorCode.INSUFFICIENT_CASH, "رصيد غير كافٍ", "Not enough cash")
        }
        val nextAmmo = p.ammoReserve.toMutableMap().apply { put(weapon.name, (this[weapon.name] ?: 0L) + add) }
        val updated = p.copy(
            cash = p.cash - GameCatalog.AMMO_BUNDLE_PRICE,
            ammoReserve = nextAmmo
        ).withOperation("BUY_AMMO:${weapon.name}:$add")
        return InventoryResult.Success(sanitize(updated), "BUY_AMMO", "تم شراء +$add ذخيرة", "Bought +$add ammo")
    }

    fun dropAmmo(profile: PlayerProfile, weapon: WeaponId, amount: Int): InventoryResult {
        val p = sanitize(profile)
        val have = p.ammoFor(weapon)
        val dropQty = amount.coerceIn(0, have)
        if (dropQty <= 0) return InventoryResult.Error(InventoryErrorCode.INVALID_QTY, "الكمية غير صالحة", "Invalid quantity")
        val nextAmmo = p.ammoReserve.toMutableMap().apply {
            val left = (have - dropQty).toLong().coerceAtLeast(0L)
            if (left > 0L) put(weapon.name, left) else remove(weapon.name)
        }
        val updated = p.copy(ammoReserve = nextAmmo).withOperation("DROP_AMMO:${weapon.name}:$dropQty")
        return InventoryResult.Success(
            sanitize(updated),
            "DROP_AMMO",
            "تم إسقاط $dropQty طلقة (${weapon.nameAr})",
            "Dropped $dropQty ${weapon.nameEn} rounds"
        )
    }

    fun useFood(profile: PlayerProfile): InventoryResult {
        val p = sanitize(profile)
        if (p.foodRations <= 0L) return InventoryResult.Error(InventoryErrorCode.OUT_OF_STOCK, "لا يوجد طعام", "No food left")
        val updated = p.copy(foodRations = p.foodRations - 1L).withOperation("USE_FOOD:1")
        return InventoryResult.Success(
            sanitize(updated), "USE_FOOD",
            "تم تناول حصة طعام (المتبقي ${updated.foodRations})",
            "Used food ration (${updated.foodRations} left)"
        )
    }

    fun useWater(profile: PlayerProfile): InventoryResult {
        val p = sanitize(profile)
        if (p.waterBottles <= 0L) return InventoryResult.Error(InventoryErrorCode.OUT_OF_STOCK, "لا يوجد ماء", "No water left")
        val updated = p.copy(waterBottles = p.waterBottles - 1L).withOperation("USE_WATER:1")
        return InventoryResult.Success(
            sanitize(updated), "USE_WATER",
            "تم شرب زجاجة ماء (المتبقي ${updated.waterBottles})",
            "Used water bottle (${updated.waterBottles} left)"
        )
    }

    fun useMedkit(profile: PlayerProfile): InventoryResult {
        val p = sanitize(profile)
        if (p.medkits <= 0L) return InventoryResult.Error(InventoryErrorCode.OUT_OF_STOCK, "لا توجد حقائب علاج", "No medkits left")
        val updated = p.copy(medkits = p.medkits - 1L).withOperation("USE_MEDKIT:1")
        return InventoryResult.Success(
            sanitize(updated), "USE_MEDKIT",
            "تم استخدام حقيبة إسعافات (المتبقي ${updated.medkits})",
            "Used medkit (${updated.medkits} left)"
        )
    }

    fun discardItem(profile: PlayerProfile, itemKey: String, amount: Int): InventoryResult {
        val p = sanitize(profile)
        val qty = amount.coerceAtLeast(1).toLong()
        val updated = when (itemKey) {
            "MEDKIT" -> p.copy(medkits = (p.medkits - qty).coerceAtLeast(0L))
            "GRENADE" -> p.copy(grenades = (p.grenades - qty).coerceAtLeast(0L))
            "FOOD" -> p.copy(foodRations = (p.foodRations - qty).coerceAtLeast(0L))
            "WATER" -> p.copy(waterBottles = (p.waterBottles - qty).coerceAtLeast(0L))
            "SCRAP" -> p.copy(scrap = (p.scrap - qty).coerceAtLeast(0L))
            "GUNPOWDER" -> p.copy(gunpowder = (p.gunpowder - qty).coerceAtLeast(0L))
            "HERBS" -> p.copy(herbs = (p.herbs - qty).coerceAtLeast(0L))
            "ELECTRONICS" -> p.copy(electronics = (p.electronics - qty).coerceAtLeast(0L))
            "RARE_PARTS" -> p.copy(rareParts = (p.rareParts - qty).coerceAtLeast(0L))
            else -> return InventoryResult.Error(InventoryErrorCode.INVALID_ITEM, "عنصر غير معروف", "Unknown item")
        }.withOperation("DROP:$itemKey:$qty")
        return InventoryResult.Success(sanitize(updated), "DROP:$itemKey", "تم التخلص من $qty عنصر", "Discarded $qty item(s)")
    }

    fun craft(profile: PlayerProfile, recipe: CraftRecipeId): InventoryResult {
        val p = sanitize(profile)
        if (p.scrap < recipe.scrapCost || p.gunpowder < recipe.gunpowderCost ||
            p.herbs < recipe.herbCost || p.electronics < recipe.electronicsCost
        ) {
            return InventoryResult.Error(InventoryErrorCode.INSUFFICIENT_MATERIALS, "مواد التصنيع غير كافية", "Not enough crafting materials")
        }
        val base = p.copy(
            scrap = p.scrap - recipe.scrapCost,
            gunpowder = p.gunpowder - recipe.gunpowderCost,
            herbs = p.herbs - recipe.herbCost,
            electronics = p.electronics - recipe.electronicsCost
        )
        val candidate = when (recipe) {
            CraftRecipeId.CRAFT_AMMO -> {
                val w = p.weaponEnum()
                val nextAmmo = base.ammoReserve.toMutableMap().apply { put(w.name, (this[w.name] ?: 0L) + 18L) }
                base.copy(ammoReserve = nextAmmo)
            }
            CraftRecipeId.CRAFT_GRENADE -> base.copy(grenades = base.grenades + 1L)
            CraftRecipeId.CRAFT_MEDKIT -> base.copy(medkits = base.medkits + 1L)
        }.withOperation("CRAFT:${recipe.name}")

        // Crafting usually frees material weight, but still block if result violates backpack limits
        val snapAfter = snapshot(candidate)
        if (snapAfter.isOverSlots && snapAfter.usedSlots > snapshot(p).usedSlots) {
            return InventoryResult.Error(InventoryErrorCode.BACKPACK_FULL_SLOTS, "الحقيبة ممتلئة", "Backpack is full")
        }
        return InventoryResult.Success(sanitize(candidate), "CRAFT:${recipe.name}", "تم التصنيع بنجاح!", "Crafted successfully!")
    }

    fun sellTreasure(profile: PlayerProfile, treasure: TreasureId): InventoryResult {
        val p = sanitize(profile)
        val cnt = p.treasureCount(treasure)
        if (cnt <= 0) return InventoryResult.Error(InventoryErrorCode.OUT_OF_STOCK, "غير متوفر", "Not in bag")
        val nextT = p.treasures.toMutableMap().apply {
            if (cnt - 1 <= 0) remove(treasure.name) else put(treasure.name, (cnt - 1).toLong())
        }
        val updated = p.copy(cash = p.cash + treasure.sellPrice, treasures = nextT)
            .withOperation("SELL_TREASURE:${treasure.name}")
        return InventoryResult.Success(
            sanitize(updated), "SELL_TREASURE",
            "تم بيع ${treasure.nameAr} +${treasure.sellPrice}$",
            "Sold ${treasure.nameEn} +$${treasure.sellPrice}"
        )
    }

    /** Builds the unified Free Fire-style slot grid for both Lobby and In-Match backpacks. */
    fun buildSlotGrid(
        profile: PlayerProfile,
        sortMode: InventorySortMode = InventorySortMode.CATEGORY,
        filter: InventoryGridCategory = InventoryGridCategory.ALL
    ): List<InventoryGridItem> {
        val p = sanitize(profile)
        val items = mutableListOf<InventoryGridItem>()
        val s1 = p.slotWeapon(1)
        val s2 = p.slotWeapon(2)

        // 1. Weapons
        p.orderedOwnedWeapons().forEach { w ->
            val slot = when (w) {
                s1 -> 1
                s2 -> 2
                else -> 0
            }
            items.add(
                InventoryGridItem(
                    id = "wpn_${w.name}",
                    itemKey = w.name,
                    category = InventoryGridCategory.WEAPONS,
                    nameAr = w.nameAr,
                    nameEn = w.nameEn,
                    nameFr = w.nameEn,
                    descriptionAr = w.descAr,
                    descriptionEn = w.descEn,
                    descriptionFr = w.descEn,
                    quantity = 1,
                    stackLimit = 1,
                    slotCost = WEAPON_SLOT_COST,
                    unitWeightKg = WEAPON_WEIGHT_KG,
                    totalWeightKg = WEAPON_WEIGHT_KG,
                    rarityRank = w.rarity.ordinal + 1,
                    rarityColorHex = w.rarity.colorHex,
                    droppable = false,
                    splittable = false,
                    usable = true,
                    weaponId = w,
                    equippedSlot = slot
                )
            )
        }

        // 2. Ammo stacks
        p.orderedOwnedWeapons().forEach { w ->
            val qty = p.ammoFor(w)
            if (qty > 0) {
                val slots = ((qty + 59) / 60)
                items.add(
                    InventoryGridItem(
                        id = "ammo_${w.name}",
                        itemKey = "AMMO:${w.name}",
                        category = InventoryGridCategory.AMMO,
                        nameAr = "ذخيرة ${w.nameAr}",
                        nameEn = "${w.nameEn} Ammo",
                        nameFr = "Mun. ${w.nameEn}",
                        descriptionAr = "طلقات خاصة بسلاح ${w.nameAr} (يمكن تقسيمها وإسقاطها)",
                        descriptionEn = "Reserve ammunition for ${w.nameEn} (splittable & droppable)",
                        descriptionFr = "Munitions pour ${w.nameEn}",
                        quantity = qty,
                        stackLimit = 999,
                        slotCost = slots,
                        unitWeightKg = w.ammoWeight,
                        totalWeightKg = qty * w.ammoWeight,
                        rarityRank = 2,
                        rarityColorHex = 0xFFFFB300,
                        droppable = true,
                        splittable = qty > 1,
                        usable = false,
                        weaponId = w
                    )
                )
            }
        }

        // 3. Consumables
        if (p.medkits > 0L) {
            val q = p.medkits.toInt()
            items.add(
                InventoryGridItem(
                    id = "cons_MEDKIT",
                    itemKey = "MEDKIT",
                    category = InventoryGridCategory.MEDICAL,
                    nameAr = "حقيبة إسعافات",
                    nameEn = "Medkit",
                    nameFr = "Kit médical",
                    descriptionAr = "تستعيد الصحة بسرعة أثناء القتال",
                    descriptionEn = "Restores HP rapidly during combat",
                    descriptionFr = "Restaure les PV rapidement",
                    quantity = q,
                    stackLimit = 99,
                    slotCost = q,
                    unitWeightKg = MEDKIT_WEIGHT_KG,
                    totalWeightKg = q * MEDKIT_WEIGHT_KG,
                    rarityRank = 3,
                    rarityColorHex = 0xFF00E676,
                    droppable = true,
                    splittable = q > 1,
                    usable = true
                )
            )
        }
        if (p.grenades > 0L) {
            val q = p.grenades.toInt()
            items.add(
                InventoryGridItem(
                    id = "cons_GRENADE",
                    itemKey = "GRENADE",
                    category = InventoryGridCategory.GRENADES,
                    nameAr = "قنبلة يدوية",
                    nameEn = "Frag Grenade",
                    nameFr = "Grenade",
                    descriptionAr = "انفجار واسع يخترق دروع الزومبي والحشود",
                    descriptionEn = "Area-of-effect explosive against hordes",
                    descriptionFr = "Explosif de zone contre les hordes",
                    quantity = q,
                    stackLimit = 99,
                    slotCost = q,
                    unitWeightKg = GRENADE_WEIGHT_KG,
                    totalWeightKg = q * GRENADE_WEIGHT_KG,
                    rarityRank = 3,
                    rarityColorHex = 0xFFFF5252,
                    droppable = true,
                    splittable = q > 1,
                    usable = false
                )
            )
        }
        if (p.foodRations > 0L) {
            val q = p.foodRations.toInt()
            items.add(
                InventoryGridItem(
                    id = "cons_FOOD",
                    itemKey = "FOOD",
                    category = InventoryGridCategory.FOOD_WATER,
                    nameAr = "حصة طعام",
                    nameEn = "Food Ration",
                    nameFr = "Ration",
                    descriptionAr = "يرفع الجوع والطاقة للبقاء على قيد الحياة",
                    descriptionEn = "Restores hunger and combat energy",
                    descriptionFr = "Restaure la faim et l'énergie",
                    quantity = q,
                    stackLimit = 99,
                    slotCost = (q + 1) / 2,
                    unitWeightKg = FOOD_WEIGHT_KG,
                    totalWeightKg = q * FOOD_WEIGHT_KG,
                    rarityRank = 1,
                    rarityColorHex = 0xFFFFCA28,
                    droppable = true,
                    splittable = q > 1,
                    usable = true
                )
            )
        }
        if (p.waterBottles > 0L) {
            val q = p.waterBottles.toInt()
            items.add(
                InventoryGridItem(
                    id = "cons_WATER",
                    itemKey = "WATER",
                    category = InventoryGridCategory.FOOD_WATER,
                    nameAr = "زجاجة ماء",
                    nameEn = "Water Bottle",
                    nameFr = "Eau",
                    descriptionAr = "يروي العطش ويعيد اللياقة والركض",
                    descriptionEn = "Restores thirst and stamina",
                    descriptionFr = "Restaure la soif et l'endurance",
                    quantity = q,
                    stackLimit = 99,
                    slotCost = (q + 1) / 2,
                    unitWeightKg = WATER_WEIGHT_KG,
                    totalWeightKg = q * WATER_WEIGHT_KG,
                    rarityRank = 1,
                    rarityColorHex = 0xFF00E5FF,
                    droppable = true,
                    splittable = q > 1,
                    usable = true
                )
            )
        }

        // 4. Crafting Resources
        val mats = listOf(
            Triple("SCRAP", p.scrap, Triple("خردة معدنية", "Scrap Metal", "Ferraille")),
            Triple("GUNPOWDER", p.gunpowder, Triple("بارود", "Gunpowder", "Poudre")),
            Triple("HERBS", p.herbs, Triple("أعشاب طبية", "Medicinal Herbs", "Herbes")),
            Triple("ELECTRONICS", p.electronics, Triple("إلكترونيات", "Electronics", "Électronique")),
            Triple("RARE_PARTS", p.rareParts, Triple("قطع نادرة", "Rare Parts", "Pièces rares"))
        )
        mats.forEach { (key, count, names) ->
            if (count > 0L) {
                val q = count.toInt()
                val rarity = if (key == "RARE_PARTS") 4 else if (key == "ELECTRONICS") 3 else 2
                val color = when (key) {
                    "RARE_PARTS" -> 0xFFB388FF
                    "ELECTRONICS" -> 0xFF00E5FF
                    "GUNPOWDER" -> 0xFFFF7043
                    "HERBS" -> 0xFF69F0AE
                    else -> 0xFF90A4AE
                }
                items.add(
                    InventoryGridItem(
                        id = "mat_$key",
                        itemKey = key,
                        category = InventoryGridCategory.RESOURCES,
                        nameAr = names.first,
                        nameEn = names.second,
                        nameFr = names.third,
                        descriptionAr = "مادة أساسية لتصنيع الذخيرة والعلاج والقنابل",
                        descriptionEn = "Crafting resource for ammo, medkits & grenades",
                        descriptionFr = "Ressource d'artisanat",
                        quantity = q,
                        stackLimit = 999,
                        slotCost = (q + 2) / 3,
                        unitWeightKg = MATERIAL_WEIGHT_KG,
                        totalWeightKg = q * MATERIAL_WEIGHT_KG,
                        rarityRank = rarity,
                        rarityColorHex = color,
                        droppable = true,
                        splittable = q > 1,
                        usable = false
                    )
                )
            }
        }

        // 5. Treasures
        TreasureId.entries.forEach { t ->
            val cnt = p.treasureCount(t)
            if (cnt > 0) {
                items.add(
                    InventoryGridItem(
                        id = "tr_${t.name}",
                        itemKey = t.name,
                        category = InventoryGridCategory.RESOURCES,
                        nameAr = t.nameAr,
                        nameEn = t.nameEn,
                        nameFr = t.nameEn,
                        descriptionAr = "كنز نادر يمكن بيعه مقابل ${t.sellPrice}$",
                        descriptionEn = "Rare relic worth $${t.sellPrice}",
                        descriptionFr = "Relique rare ($${t.sellPrice})",
                        quantity = cnt,
                        stackLimit = 99,
                        slotCost = cnt,
                        unitWeightKg = TREASURE_WEIGHT_KG,
                        totalWeightKg = cnt * TREASURE_WEIGHT_KG,
                        rarityRank = 5,
                        rarityColorHex = 0xFFD500F9,
                        droppable = false,
                        splittable = false,
                        usable = true,
                        treasureId = t
                    )
                )
            }
        }

        // 6. Equipped & Owned Gear
        EquipmentId.entries.filter { p.ownsEquipment(it) }.forEach { eq ->
            items.add(
                InventoryGridItem(
                    id = "eq_${eq.name}",
                    itemKey = eq.name,
                    category = InventoryGridCategory.GEAR,
                    nameAr = eq.nameAr,
                    nameEn = eq.nameEn,
                    nameFr = eq.nameEn,
                    descriptionAr = eq.descAr,
                    descriptionEn = eq.descEn,
                    descriptionFr = eq.descEn,
                    quantity = 1,
                    stackLimit = 1,
                    slotCost = 0,
                    unitWeightKg = 0f,
                    totalWeightKg = 0f,
                    rarityRank = 4,
                    rarityColorHex = 0xFF7C4DFF,
                    droppable = false,
                    splittable = false,
                    usable = true,
                    equipmentId = eq
                )
            )
        }

        val filtered = if (filter == InventoryGridCategory.ALL) items else items.filter { it.category == filter }
        return when (sortMode) {
            InventorySortMode.CATEGORY -> filtered.sortedWith(compareBy({ it.category.ordinal }, { -it.rarityRank }, { it.nameEn }))
            InventorySortMode.NAME -> filtered.sortedBy { it.nameEn.lowercase() }
            InventorySortMode.QUANTITY_DESC -> filtered.sortedWith(compareByDescending<InventoryGridItem> { it.quantity }.thenBy { it.nameEn })
            InventorySortMode.RARITY_DESC -> filtered.sortedWith(compareByDescending<InventoryGridItem> { it.rarityRank }.thenBy { it.nameEn })
            InventorySortMode.WEIGHT_DESC -> filtered.sortedWith(compareByDescending<InventoryGridItem> { it.totalWeightKg }.thenBy { it.nameEn })
        }
    }

    /** Auto-sorts the player's persistent weapon order cleanly. */
    fun sortWeapons(profile: PlayerProfile, sortMode: InventorySortMode, nowMs: Long = System.currentTimeMillis()): InventoryResult {
        val p = sanitize(profile)
        val weapons = p.orderedOwnedWeapons()
        val sorted = when (sortMode) {
            InventorySortMode.CATEGORY -> weapons.sortedWith(compareBy({ it.category.ordinal }, { -it.rarity.ordinal }, { it.nameEn }))
            InventorySortMode.NAME -> weapons.sortedBy { it.nameEn.lowercase() }
            InventorySortMode.QUANTITY_DESC -> weapons.sortedWith(compareByDescending<WeaponId> { p.ammoFor(it) }.thenBy { it.nameEn })
            InventorySortMode.RARITY_DESC -> weapons.sortedWith(compareByDescending<WeaponId> { it.rarity.ordinal }.thenByDescending { it.baseDamage })
            InventorySortMode.WEIGHT_DESC -> weapons.sortedWith(compareByDescending<WeaponId> { p.ammoWeightFor(it) }.thenBy { it.nameEn })
        }
        return reorderWeapons(p, sorted, nowMs)
    }

    /** Conservative stack split guaranteeing kept + moved == originalTotal (zero dup/loss). */
    fun splitStack(total: Int, requestedMove: Int): StackSplitResult {
        val safeTotal = total.coerceAtLeast(0)
        if (safeTotal <= 1) return StackSplitResult(safeTotal, safeTotal, 0)
        val move = requestedMove.coerceIn(1, safeTotal - 1)
        return StackSplitResult(
            originalTotal = safeTotal,
            keptInSource = safeTotal - move,
            movedToTarget = move
        )
    }

    /** Returns true if a transaction ID was already recorded in the persistent operation log. */
    fun hasProcessedTx(profile: PlayerProfile, txId: String): Boolean {
        if (txId.isBlank()) return false
        val marker = "TX:$txId"
        return profile.operationLog.any { it.contains(marker) }
    }

    /** Wraps any inventory mutation with local txId idempotency so retries never double-deduct or duplicate items. */
    fun applyOnce(profile: PlayerProfile, txId: String, action: (PlayerProfile) -> InventoryResult): InventoryResult {
        if (txId.isNotBlank() && hasProcessedTx(profile, txId)) {
            return InventoryResult.Error(
                InventoryErrorCode.DUPLICATE_TX,
                "تم تنفيذ هذه العملية مسبقاً (حماية من التكرار)",
                "Transaction already processed (duplicate blocked)"
            )
        }
        return when (val res = action(profile)) {
            is InventoryResult.Success -> {
                val stamped = if (txId.isNotBlank()) res.profile.withOperation("TX:$txId:${res.operation}") else res.profile
                res.copy(profile = sanitize(stamped))
            }
            is InventoryResult.Error -> res
        }
    }

    /**
     * Reconciles live gameplay consumption, signed material drop deltas, and collected loot
     * back into the persistent inventory with ZERO duplication and strict non-negative clamping.
     */
    fun reconcileAfterMatch(profile: PlayerProfile, summary: SimMatchSummary): PlayerProfile {
        val p = sanitize(profile)
        val alreadyCleared = p.clearedStages.contains(summary.stage.toLong())
        val blockRewards = summary.isReplay || alreadyCleared

        val updatedAmmo = p.ammoReserve.toMutableMap()
        summary.ammoRemaining.forEach { (weaponKey, remaining) ->
            updatedAmmo[weaponKey] = remaining.coerceAtLeast(0).toLong()
        }
        val updatedTreasures = p.treasures.toMutableMap()
        if (!blockRewards) {
            summary.treasuresFound.forEach { (treasureKey, count) ->
                if (count > 0) updatedTreasures[treasureKey] = (updatedTreasures[treasureKey] ?: 0L) + count.toLong()
            }
        }
        val merged = p.copy(
            ammoReserve = updatedAmmo,
            grenades = summary.grenadesRemaining.coerceAtLeast(0).toLong(),
            medkits = summary.medkitsRemaining.coerceAtLeast(0).toLong(),
            foodRations = summary.foodRationsRemaining.coerceAtLeast(0).toLong(),
            waterBottles = summary.waterBottlesRemaining.coerceAtLeast(0).toLong(),
            scrap = (p.scrap + summary.scrapDelta.toLong() + if (blockRewards) 0L else summary.scrapEarned.coerceAtLeast(0).toLong()).coerceAtLeast(0L),
            gunpowder = (p.gunpowder + summary.gunpowderDelta.toLong() + if (blockRewards) 0L else summary.gunpowderEarned.coerceAtLeast(0).toLong()).coerceAtLeast(0L),
            herbs = (p.herbs + summary.herbsDelta.toLong() + if (blockRewards) 0L else summary.herbsEarned.coerceAtLeast(0).toLong()).coerceAtLeast(0L),
            electronics = (p.electronics + summary.electronicsDelta.toLong() + if (blockRewards) 0L else summary.electronicsEarned.coerceAtLeast(0).toLong()).coerceAtLeast(0L),
            rareParts = (p.rareParts + summary.rarePartsDelta.toLong() + if (blockRewards) 0L else summary.rarePartsEarned.coerceAtLeast(0).toLong()).coerceAtLeast(0L),
            treasures = updatedTreasures
        ).withOperation("MATCH_SYNC:S${summary.stage}:V=${summary.victory}:R=${if (blockRewards) 1 else 0}")
        return sanitize(merged)
    }

    /**
     * Idempotent stage completion & reward settlement.
     * Replaying an already-cleared stage (even after app restart/relogin) unlocks nothing new and
     * awards ZERO duplicate cash, gems, materials, or treasures while preserving exact consumption/drops.
     */
    fun recordStageCompletion(profile: PlayerProfile, summary: SimMatchSummary): PlayerProfile {
        val p = sanitize(profile)
        val stageLong = summary.stage.toLong().coerceIn(1L, CampaignCatalog.TOTAL_STAGES.toLong())
        val alreadyCleared = p.clearedStages.contains(stageLong)
        val blockRewards = summary.isReplay || alreadyCleared

        val reconciled = reconcileAfterMatch(p, summary)
        val updatedCleared = if (summary.victory) {
            (reconciled.clearedStages + stageLong).distinct().sorted()
        } else reconciled.clearedStages

        val updatedBosses = if (summary.victory && summary.isBossStage && summary.bossDefeated) {
            (reconciled.bossDefeatedStages + stageLong).distinct().sorted()
        } else reconciled.bossDefeatedStages

        val nextHighest = if (summary.victory && !summary.isReplay && summary.stage >= reconciled.highestStage.toInt()) {
            val canAdvance = !summary.isBossStage || summary.bossDefeated
            if (canAdvance) (summary.stage + 1L).coerceAtMost(CampaignCatalog.TOTAL_STAGES.toLong()) else reconciled.highestStage
        } else reconciled.highestStage

        val addCash = if (blockRewards) 0L else summary.cashEarned.coerceAtLeast(0).toLong()
        val addGems = if (blockRewards) 0L else summary.gemsEarned.coerceAtLeast(0).toLong()
        val addBossCount = if (summary.bossDefeated && !blockRewards && !p.bossDefeatedStages.contains(stageLong)) 1L else 0L

        return sanitize(
            reconciled.copy(
                cash = reconciled.cash + addCash,
                gems = reconciled.gems + addGems,
                highestStage = nextHighest,
                clearedStages = updatedCleared,
                bossDefeatedStages = updatedBosses,
                totalKills = reconciled.totalKills + summary.kills.coerceAtLeast(0).toLong(),
                bossesDefeated = reconciled.bossesDefeated + addBossCount
            ).withOperation(
                if (summary.victory) "STAGE_CLEAR:${summary.stage}:H$nextHighest:DUP=${if (blockRewards) 1 else 0}"
                else "STAGE_END:${summary.stage}"
            )
        )
    }
}
