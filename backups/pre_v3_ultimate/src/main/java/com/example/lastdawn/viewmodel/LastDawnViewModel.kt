package com.example.lastdawn.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.example.engine.SoundEngine
import com.example.game.model.BackpackTier
import com.example.game.model.CharacterPreset
import com.example.game.model.ControlAndGraphicsSettings
import com.example.game.model.GraphicsTier
import com.example.game.model.PlayerProfile
import com.example.game.model.WeaponId
import com.example.lastdawn.data.LastDawnSaveData
import com.example.lastdawn.data.LastDawnSaveStore
import com.example.lastdawn.engine.LastDawnHudSnapshot
import com.example.lastdawn.engine.LastDawnSimulation
import com.example.lastdawn.model.DialogueChoiceDef
import com.example.lastdawn.model.LastDawnSkill
import com.example.lastdawn.model.LastDawnWeather
import com.example.lastdawn.model.NpcDef
import com.example.lastdawn.model.SettlementFacility
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class LastDawnOverlayTab {
    NONE,
    MAP,
    QUESTS,
    BAG_CRAFT,
    BASE_WORLD,
    SOCIAL_VEHICLES,
    SETTINGS
}

class LastDawnViewModel(
    application: Application,
    private val userId: String,
    initialGraphicsTier: GraphicsTier,
    initialDayNight: Boolean
) : AndroidViewModel(application) {

    private val saveStore = LastDawnSaveStore(application)
    val soundEngine = SoundEngine()
    val simulation = LastDawnSimulation(
        initialState = saveStore.load(userId),
        soundEngine = soundEngine,
        onStateChanged = { latest -> saveStore.save(userId, latest) }
    )

    private val _hud = MutableStateFlow(LastDawnHudSnapshot())
    val hud: StateFlow<LastDawnHudSnapshot> = _hud.asStateFlow()

    private val _saveState = MutableStateFlow(simulation.state)
    val saveState: StateFlow<LastDawnSaveData> = _saveState.asStateFlow()

    private val _overlayTab = MutableStateFlow(LastDawnOverlayTab.NONE)
    val overlayTab: StateFlow<LastDawnOverlayTab> = _overlayTab.asStateFlow()

    private val _activeDialogueNpc = MutableStateFlow<NpcDef?>(null)
    val activeDialogueNpc: StateFlow<NpcDef?> = _activeDialogueNpc.asStateFlow()

    private val _graphicsTier = MutableStateFlow(initialGraphicsTier)
    val graphicsTier: StateFlow<GraphicsTier> = _graphicsTier.asStateFlow()

    private val _dayNightEnabled = MutableStateFlow(initialDayNight)
    val dayNightEnabled: StateFlow<Boolean> = _dayNightEnabled.asStateFlow()

    fun onHudSnapshot(snap: LastDawnHudSnapshot) {
        _hud.value = snap
        _saveState.value = simulation.state
    }

    /** Applies the player's real classic character, backpack, weapon, and control choices read-only. */
    fun syncClassicProfile(profile: PlayerProfile?, settings: ControlAndGraphicsSettings?) {
        val preset = profile?.selectedCharacter?.let { id ->
            CharacterPreset.entries.firstOrNull { it.name == id }
        } ?: CharacterPreset.FARES_TACTICAL
        val backpack = BackpackTier.fromTier((profile?.backpackTier ?: 1L).toInt())
        val primary = profile?.primaryWeaponSlot?.let { id ->
            WeaponId.entries.firstOrNull { it.name == id }
        } ?: profile?.equippedWeapon?.let { id ->
            WeaponId.entries.firstOrNull { it.name == id }
        } ?: WeaponId.AK_47
        val secondary = profile?.secondaryWeaponSlot?.let { id ->
            WeaponId.entries.firstOrNull { it.name == id }
        } ?: WeaponId.RED9
        simulation.applyClassicPlayerPreferences(
            preset = preset,
            backpackTier = backpack,
            primaryWeapon = primary,
            secondaryWeapon = secondary,
            cameraSensitivity = settings?.cameraSensitivity ?: 1.0f,
            buttonScale = settings?.buttonScale ?: 1.0f
        )
        _saveState.value = simulation.state
    }

    fun openTab(tab: LastDawnOverlayTab) {
        _saveState.value = simulation.state
        _overlayTab.value = tab
    }

    fun closeOverlay() {
        _overlayTab.value = LastDawnOverlayTab.NONE
    }

    fun interact() {
        val npc = simulation.performInteract()
        if (npc != null) _activeDialogueNpc.value = npc
        _saveState.value = simulation.state
    }

    fun dismissDialogue() {
        _activeDialogueNpc.value = null
    }

    fun chooseDialogue(choice: DialogueChoiceDef) {
        simulation.applyDialogueChoice(choice)
        _saveState.value = simulation.state
        if (choice.nextNodeId == null) _activeDialogueNpc.value = null
    }

    fun toggleSprint() {
        simulation.sprinting = !simulation.sprinting
        if (simulation.sprinting) simulation.crouching = false
    }

    fun toggleCrouch() {
        simulation.crouching = !simulation.crouching
        if (simulation.crouching) simulation.sprinting = false
    }

    fun reload() = simulation.startReload()
    fun jump() { simulation.jump(); _saveState.value = simulation.state }
    fun swapWeapon() { simulation.swapWeapon(); _saveState.value = simulation.state }
    fun selectWeaponSlot(slot: Int) { simulation.selectWeaponSlot(slot); _saveState.value = simulation.state }
    fun toggleAim() { simulation.toggleAim() }
    fun togglePause() { simulation.togglePause() }
    fun throwGrenade() { simulation.throwGrenade(); _saveState.value = simulation.state }
    fun quickHeal() { simulation.quickHeal(); _saveState.value = simulation.state }
    fun cycleCameraAngle() { simulation.cycleCameraAngle(); _saveState.value = simulation.state }
    fun setQualityPreset(preset: String) {
        simulation.setQualityPreset(preset)
        val mapped = when (preset.uppercase()) {
            "LOW" -> GraphicsTier.SMOOTH
            "HIGH" -> GraphicsTier.HIGH
            else -> GraphicsTier.STANDARD
        }
        _graphicsTier.value = mapped
        _saveState.value = simulation.state
    }
    fun setHudButtonScale(scale: Float) { simulation.setHudControls(buttonScale = scale); _saveState.value = simulation.state }
    fun setHudOpacity(opacity: Float) { simulation.setHudControls(opacity = opacity); _saveState.value = simulation.state }
    fun setHudJoystickScale(scale: Float) { simulation.setHudControls(joystickScale = scale); _saveState.value = simulation.state }
    fun setAudioVolumes(music: Float? = null, sfx: Float? = null, ambient: Float? = null) {
        simulation.setAudioVolumes(music, sfx, ambient)
        _saveState.value = simulation.state
    }
    fun cycleCompanionOrder() { simulation.cycleCompanionOrder(); _saveState.value = simulation.state }
    fun toggleHeadlights() { simulation.toggleHeadlights(); _saveState.value = simulation.state }
    fun markIntroSeen() { simulation.markIntroSeen(); _saveState.value = simulation.state }
    fun setCameraDistance(dist: Float) { simulation.setCameraDistance(dist); _saveState.value = simulation.state }
    fun setCameraSensitivity(sens: Float) { simulation.setCameraSensitivity(sens); _saveState.value = simulation.state }
    fun dismountVehicle() { simulation.dismountVehicle(); _saveState.value = simulation.state }
    fun toggleEngine() { simulation.toggleVehicleEngine(); _saveState.value = simulation.state }
    fun refuelVehicle(id: String) { simulation.refuelVehicle(id); _saveState.value = simulation.state }
    fun repairVehicle(id: String) { simulation.repairVehicle(id); _saveState.value = simulation.state }
    fun storeInTrunk(vehicleId: String, itemId: String, qty: Int) { simulation.transferItemToTrunk(vehicleId, itemId, qty); _saveState.value = simulation.state }
    fun useItem(id: String) { simulation.useItem(id); _saveState.value = simulation.state }
    fun craft(id: String) { simulation.craftRecipe(id); _saveState.value = simulation.state }
    fun buyOrEquipWeapon(id: String) { simulation.buyOrEquipWeapon(id); _saveState.value = simulation.state }
    fun upgradeWeapon(id: String) { simulation.upgradeWeapon(id); _saveState.value = simulation.state }
    fun upgradeSkill(skill: LastDawnSkill) { simulation.upgradeSkill(skill); _saveState.value = simulation.state }
    fun upgradeFacility(facility: SettlementFacility) { simulation.upgradeSettlementFacility(facility); _saveState.value = simulation.state }
    fun activateQuest(id: String) { simulation.activateQuest(id); _saveState.value = simulation.state }
    fun selectCompanion(id: String?) { simulation.selectCompanion(id); _saveState.value = simulation.state }
    fun fastTravelHome() { simulation.fastTravelToSettlement(); _saveState.value = simulation.state }
    fun setGraphicsTier(tier: GraphicsTier) {
        _graphicsTier.value = tier
        val preset = when (tier) {
            GraphicsTier.SMOOTH -> "LOW"
            GraphicsTier.HIGH, GraphicsTier.ULTRA -> "HIGH"
            else -> "MEDIUM"
        }
        simulation.setQualityPreset(preset)
        _saveState.value = simulation.state
    }
    fun setDayNight(enabled: Boolean) { _dayNightEnabled.value = enabled }
    fun setWeatherOverride(w: LastDawnWeather?) { simulation.weatherOverride = w }

    fun saveNow() {
        val snap = simulation.exportState()
        saveStore.save(userId, snap)
        _saveState.value = snap
    }

    fun resetOpenWorldSave() {
        saveStore.deleteSave(userId)
        val fresh = LastDawnSaveData()
        simulation.loadState(fresh)
        saveStore.save(userId, fresh)
        _saveState.value = fresh
    }

    override fun onCleared() {
        saveNow()
        super.onCleared()
    }
}
