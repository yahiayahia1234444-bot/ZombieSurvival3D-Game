extends Node
## Persistent game state, dual-weapon loadout, trilingual locale (AR/FR/EN), missions, stats,
## audio channel volumes, HUD layout customization, and backup-safe persistence (Godot 4.3).

signal state_changed
signal mission_completed(mission_id: String, title: String)

const SAVE_PATH := "user://zs3d_save.json"
const SAVE_BAK_PATH := "user://zs3d_save.json.bak"

var player_id: String = ""
var display_name: String = "Survivor"
var language: String = "AR" # "AR", "FR", "EN" (auto-detected from OS locale on first launch)
var language_auto_initialized: bool = false

var cash: int = 600
var gems: int = 8
var highest_stage: int = 1
var cleared_stages: Array = []
var total_kills: int = 0
var matches_played: int = 0
var pvp_wins: int = 0
var coop_clears: int = 0
var hp: int = 100
var max_hp: int = 100
var stamina: float = 100.0
var max_stamina: float = 100.0

var selected_character: String = "MALE_TACTICAL"
const CHARACTER_CATALOG := {
	"MALE_TACTICAL": {"name_ar": "مقاتل تكتيكي", "name_en": "Tactical Fighter", "name_fr": "Combattant Tactique", "model": "res://assets/models/survivor_male_tactical.glb"},
	"FEMALE_RANGER": {"name_ar": "حارسة الميدان", "name_en": "Field Ranger", "name_fr": "Rôdeuse", "model": "res://assets/models/survivor_female_ranger.glb"},
	"DESERT_RAIDER": {"name_ar": "مغير الصحراء", "name_en": "Desert Raider", "name_fr": "Pilleur du Désert", "model": "res://assets/models/survivor_desert_raider.glb"},
	"MEDIC_FIELD": {"name_ar": "مسعف ميداني", "name_en": "Field Medic", "name_fr": "Médecin de Terrain", "model": "res://assets/models/survivor_medic_field.glb"},
	"HEAVY_JUGGERNAUT": {"name_ar": "جندي مدرع", "name_en": "Heavy Trooper", "name_fr": "Soldat Lourd", "model": "res://assets/models/survivor_heavy_juggernaut.glb"}
}

var backpack_tier: int = 1
var medkits: int = 3
var grenades: int = 2
var food_rations: int = 3
var water_bottles: int = 3
var owned_weapons: Array = ["RED9"]
var equipped_weapon: String = "RED9"
var primary_weapon_slot: String = "RED9"
var secondary_weapon_slot: String = ""
var active_slot: int = 1 # 1 = primary in hand (secondary on back), 2 = secondary in hand (primary on back)
var ammo_reserve: Dictionary = {"RED9": 84, "SHOTGUN": 24, "AK47": 90, "MP5": 120, "AWM": 20}
var scrap: int = 8
var gunpowder: int = 6
var herbs: int = 5

const WEAPON_CATALOG := {
	"RED9": {"name_ar": "مسدس RED9", "name_en": "RED9 Pistol", "name_fr": "Pistolet RED9", "cost_cash": 0, "cost_gems": 0, "mag": 12, "dmg": 28, "model": "res://assets/models/wpn_pistol_red9.glb", "icon": "res://assets/ui/ic_wpn_red9.png"},
	"SHOTGUN": {"name_ar": "بندقية تكتيكية", "name_en": "Tactical Shotgun", "name_fr": "Fusil à Pompe", "cost_cash": 450, "cost_gems": 0, "mag": 8, "dmg": 65, "model": "res://assets/models/wpn_shotgun_tactical.glb", "icon": "res://assets/ui/ic_wpn_tactical_shotgun.png"},
	"MP5": {"name_ar": "رشاش MP5", "name_en": "MP5 SMG", "name_fr": "PM MP5", "cost_cash": 800, "cost_gems": 0, "mag": 30, "dmg": 24, "model": "res://assets/models/wpn_smg_mp5.glb", "icon": "res://assets/ui/ic_wpn_smg.png"},
	"AK47": {"name_ar": "بندقية AK-47", "name_en": "AK-47 Rifle", "name_fr": "Fusil AK-47", "cost_cash": 1350, "cost_gems": 0, "mag": 30, "dmg": 38, "model": "res://assets/models/wpn_rifle_ak47.glb", "icon": "res://assets/ui/ic_wpn_rifle.png"},
	"AWM": {"name_ar": "قناصة AWM", "name_en": "AWM Sniper", "name_fr": "Sniper AWM", "cost_cash": 2600, "cost_gems": 8, "mag": 5, "dmg": 120, "model": "res://assets/models/wpn_sniper_awm.glb", "icon": "res://assets/ui/ic_wpn_sniper.png"}
}

const BACKPACK_CAPACITIES := {1: 35, 2: 45, 3: 58, 4: 72, 5: 90, 6: 120}

var tutorial_step: int = 0
var tutorial_completed: bool = false
var tutorial_skipped: bool = false
var tutorial_reward_claimed: bool = false

# Controls, Audio, Graphics & Voice AI settings
var mouse_sensitivity: float = 0.0028
var fov_setting: float = 70.0
var weather_pref: String = "AUTO" # "AUTO", "CLEAR", "FOG", "RAIN", "STORM"
var sfx_volume: float = 0.85
var ambient_volume: float = 0.65
var voice_ai_volume: float = 0.90
var voice_ai_rate: float = 1.0
var voice_ai_enabled: bool = true
var voice_ai_allow_mic: bool = true
var voice_ai_server_url: String = "" # e.g. "https://your-server.example.com" (no API keys stored here!)
var hud_layout: Dictionary = {} # custom button scales & offsets saved by player
var daily_event_claimed: bool = false

# Real tracked daily/weekly missions
var missions: Array = [
	{"id": "m_kill_3", "type": "DAILY", "title_ar": "اقضِ على 3 زومبي", "title_en": "Defeat 3 Zombies", "title_fr": "Éliminer 3 zombies", "goal": 3, "progress": 0, "reward_cash": 200, "reward_gems": 2, "claimed": false},
	{"id": "m_craft_1", "type": "DAILY", "title_ar": "اصنع ذخيرة مرة واحدة", "title_en": "Craft Ammo Once", "title_fr": "Fabriquer des munitions", "goal": 1, "progress": 0, "reward_cash": 120, "reward_gems": 1, "claimed": false},
	{"id": "m_loot_1", "type": "DAILY", "title_ar": "اجمع صندوق إمداد", "title_en": "Collect a Supply Crate", "title_fr": "Collecter une caisse", "goal": 1, "progress": 0, "reward_cash": 100, "reward_gems": 1, "claimed": false},
	{"id": "m_wpn_2", "type": "WEEKLY", "title_ar": "امتلك سلاحين على الأقل", "title_en": "Own 2+ Weapons", "title_fr": "Posséder 2 armes ou plus", "goal": 2, "progress": 1, "reward_cash": 350, "reward_gems": 5, "claimed": false}
]

func _ready() -> void:
	load_save()
	if not language_auto_initialized:
		language = detect_device_language()
		language_auto_initialized = true
	if player_id.is_empty():
		player_id = "ZS-%06d" % (randi() % 900000 + 100000)
	_sync_active_slot()
	save_game()

func detect_device_language() -> String:
	var loc := OS.get_locale_language().to_lower()
	if loc.begins_with("ar"):
		return "AR"
	if loc.begins_with("fr"):
		return "FR"
	return "EN"

func is_veteran_profile() -> bool:
	return highest_stage > 1 or cleared_stages.size() > 0 or total_kills > 0 or owned_weapons.size() > 1 or backpack_tier > 1

func has_extra_weapon() -> bool:
	return owned_weapons.size() > 1

func get_used_slots() -> int:
	return medkits + grenades + food_rations + water_bottles + int(ceil(float(scrap + gunpowder + herbs) / 5.0))

func get_back_weapon() -> String:
	if active_slot == 1:
		return secondary_weapon_slot
	return primary_weapon_slot

func _sync_active_slot() -> void:
	if not owned_weapons.has(primary_weapon_slot):
		primary_weapon_slot = owned_weapons[0] if owned_weapons.size() > 0 else "RED9"
	if not secondary_weapon_slot.is_empty() and (not owned_weapons.has(secondary_weapon_slot) or secondary_weapon_slot == primary_weapon_slot):
		secondary_weapon_slot = ""
	if secondary_weapon_slot.is_empty() and owned_weapons.size() > 1:
		for w in owned_weapons:
			if w != primary_weapon_slot:
				secondary_weapon_slot = w
				break
	if active_slot == 2 and not secondary_weapon_slot.is_empty():
		equipped_weapon = secondary_weapon_slot
	else:
		active_slot = 1
		equipped_weapon = primary_weapon_slot

func buy_weapon(weapon_id: String) -> Dictionary:
	if not WEAPON_CATALOG.has(weapon_id):
		return {"ok": false, "reason": "INVALID_WEAPON"}
	var newly_bought := false
	if not owned_weapons.has(weapon_id):
		var spec: Dictionary = WEAPON_CATALOG[weapon_id]
		if cash < spec["cost_cash"] or gems < spec["cost_gems"]:
			return {"ok": false, "reason": "INSUFFICIENT_FUNDS"}
		cash -= spec["cost_cash"]
		gems -= spec["cost_gems"]
		owned_weapons.append(weapon_id)
		newly_bought = true
		advance_mission("m_wpn_2", owned_weapons.size(), true)
	# Place nicely into dual-slot loadout so first extra weapon rides on the back!
	if weapon_id == primary_weapon_slot:
		active_slot = 1
	elif weapon_id == secondary_weapon_slot:
		active_slot = 2
	elif secondary_weapon_slot.is_empty():
		secondary_weapon_slot = weapon_id
		active_slot = 2
	else:
		if active_slot == 1:
			primary_weapon_slot = weapon_id
		else:
			secondary_weapon_slot = weapon_id
	_sync_active_slot()
	save_game()
	state_changed.emit()
	return {"ok": true, "equipped": true, "purchased": newly_bought}

func equip_weapon(weapon_id: String) -> bool:
	if not owned_weapons.has(weapon_id):
		return false
	if weapon_id == primary_weapon_slot:
		active_slot = 1
	elif weapon_id == secondary_weapon_slot:
		active_slot = 2
	else:
		if secondary_weapon_slot.is_empty():
			secondary_weapon_slot = weapon_id
			active_slot = 2
		else:
			primary_weapon_slot = weapon_id
			active_slot = 1
	_sync_active_slot()
	save_game()
	state_changed.emit()
	return true

func swap_weapon_slots() -> bool:
	if secondary_weapon_slot.is_empty():
		return false
	active_slot = 2 if active_slot == 1 else 1
	_sync_active_slot()
	save_game()
	state_changed.emit()
	return true

func select_character(char_id: String) -> bool:
	if not CHARACTER_CATALOG.has(char_id):
		return false
	selected_character = char_id
	save_game()
	state_changed.emit()
	return true

func use_medkit() -> bool:
	if medkits <= 0 or hp >= max_hp:
		return false
	medkits -= 1
	hp = min(max_hp, hp + 55)
	save_game()
	state_changed.emit()
	return true

func use_food() -> bool:
	if food_rations <= 0:
		return false
	food_rations -= 1
	hp = min(max_hp, hp + 15)
	stamina = minf(max_stamina, stamina + 35.0)
	save_game()
	state_changed.emit()
	return true

func use_water() -> bool:
	if water_bottles <= 0:
		return false
	water_bottles -= 1
	hp = min(max_hp, hp + 10)
	stamina = max_stamina
	save_game()
	state_changed.emit()
	return true

func craft_ammo_for_equipped() -> Dictionary:
	if scrap < 2 or gunpowder < 1:
		return {"ok": false, "reason": "INSUFFICIENT_RESOURCES"}
	scrap -= 2
	gunpowder -= 1
	var amount := 12
	var cur := int(ammo_reserve.get(equipped_weapon, 0))
	ammo_reserve[equipped_weapon] = cur + amount
	advance_mission("m_craft_1", 1, false)
	save_game()
	state_changed.emit()
	return {"ok": true, "amount": amount, "weapon": equipped_weapon}

func apply_training_scratch() -> void:
	if hp >= max_hp:
		hp = maxi(40, max_hp - 30)
		state_changed.emit()

func add_supply_loot() -> Dictionary:
	medkits += 1
	scrap += 2
	gunpowder += 1
	cash += 50
	advance_mission("m_loot_1", 1, false)
	save_game()
	state_changed.emit()
	return {"medkits": 1, "scrap": 2, "gunpowder": 1, "cash": 50}

func record_kill() -> void:
	total_kills += 1
	cash += 35
	advance_mission("m_kill_3", 1, false)
	save_game()
	state_changed.emit()

func advance_mission(mission_id: String, val: int, absolute: bool = false) -> void:
	for m in missions:
		if str(m.get("id", "")) == mission_id:
			var goal := int(m.get("goal", 1))
			var prev := int(m.get("progress", 0))
			var nxt := mini(goal, val if absolute else (prev + val))
			m["progress"] = nxt
			if prev < goal and nxt >= goal and not bool(m.get("claimed", false)):
				var title_key := "title_ar" if language == "AR" else ("title_fr" if language == "FR" else "title_en")
				mission_completed.emit(mission_id, str(m.get(title_key, mission_id)))
			return

func claim_mission(mission_id: String) -> bool:
	for m in missions:
		if str(m.get("id", "")) == mission_id:
			if bool(m.get("claimed", false)) or int(m.get("progress", 0)) < int(m.get("goal", 1)):
				return false
			m["claimed"] = true
			cash += int(m.get("reward_cash", 0))
			gems += int(m.get("reward_gems", 0))
			save_game()
			state_changed.emit()
			return true
	return false

func claim_daily_event() -> bool:
	if daily_event_claimed:
		return false
	daily_event_claimed = true
	cash += 150
	scrap += 3
	save_game()
	state_changed.emit()
	return true

func save_game() -> void:
	var payload := {
		"player_id": player_id,
		"display_name": display_name,
		"language": language,
		"language_auto_initialized": language_auto_initialized,
		"selected_character": selected_character,
		"cash": cash,
		"gems": gems,
		"highest_stage": highest_stage,
		"cleared_stages": cleared_stages,
		"total_kills": total_kills,
		"matches_played": matches_played,
		"pvp_wins": pvp_wins,
		"coop_clears": coop_clears,
		"backpack_tier": backpack_tier,
		"medkits": medkits,
		"grenades": grenades,
		"food_rations": food_rations,
		"water_bottles": water_bottles,
		"owned_weapons": owned_weapons,
		"equipped_weapon": equipped_weapon,
		"primary_weapon_slot": primary_weapon_slot,
		"secondary_weapon_slot": secondary_weapon_slot,
		"active_slot": active_slot,
		"ammo_reserve": ammo_reserve,
		"scrap": scrap,
		"gunpowder": gunpowder,
		"herbs": herbs,
		"tutorial_step": tutorial_step,
		"tutorial_completed": tutorial_completed,
		"tutorial_skipped": tutorial_skipped,
		"tutorial_reward_claimed": tutorial_reward_claimed,
		"mouse_sensitivity": mouse_sensitivity,
		"fov_setting": fov_setting,
		"weather_pref": weather_pref,
		"sfx_volume": sfx_volume,
		"ambient_volume": ambient_volume,
		"voice_ai_volume": voice_ai_volume,
		"voice_ai_rate": voice_ai_rate,
		"voice_ai_enabled": voice_ai_enabled,
		"voice_ai_allow_mic": voice_ai_allow_mic,
		"voice_ai_server_url": voice_ai_server_url,
		"hud_layout": hud_layout,
		"daily_event_claimed": daily_event_claimed,
		"missions": missions
	}
	if FileAccess.file_exists(SAVE_PATH):
		var old_bytes := FileAccess.get_file_as_bytes(SAVE_PATH)
		var bak := FileAccess.open(SAVE_BAK_PATH, FileAccess.WRITE)
		if bak:
			bak.store_buffer(old_bytes)
			bak.close()
	var f := FileAccess.open(SAVE_PATH, FileAccess.WRITE)
	if f:
		f.store_string(JSON.stringify(payload))
		f.close()

func load_save() -> void:
	for path in [SAVE_PATH, SAVE_BAK_PATH]:
		if not FileAccess.file_exists(path):
			continue
		var txt := FileAccess.get_file_as_string(path)
		var parsed = JSON.parse_string(txt)
		if typeof(parsed) == TYPE_DICTIONARY:
			player_id = str(parsed.get("player_id", ""))
			display_name = str(parsed.get("display_name", "Survivor"))
			language = str(parsed.get("language", "AR"))
			language_auto_initialized = bool(parsed.get("language_auto_initialized", parsed.has("language")))
			selected_character = str(parsed.get("selected_character", "MALE_TACTICAL"))
			if not CHARACTER_CATALOG.has(selected_character):
				selected_character = "MALE_TACTICAL"
			cash = int(parsed.get("cash", 600))
			gems = int(parsed.get("gems", 8))
			highest_stage = max(1, int(parsed.get("highest_stage", 1)))
			cleared_stages = parsed.get("cleared_stages", [])
			total_kills = int(parsed.get("total_kills", 0))
			matches_played = int(parsed.get("matches_played", 0))
			pvp_wins = int(parsed.get("pvp_wins", 0))
			coop_clears = int(parsed.get("coop_clears", 0))
			backpack_tier = clampi(int(parsed.get("backpack_tier", 1)), 1, 6)
			medkits = max(0, int(parsed.get("medkits", 3)))
			grenades = max(0, int(parsed.get("grenades", 2)))
			food_rations = max(0, int(parsed.get("food_rations", 3)))
			water_bottles = max(0, int(parsed.get("water_bottles", 3)))
			owned_weapons = parsed.get("owned_weapons", ["RED9"])
			equipped_weapon = str(parsed.get("equipped_weapon", "RED9"))
			primary_weapon_slot = str(parsed.get("primary_weapon_slot", equipped_weapon))
			secondary_weapon_slot = str(parsed.get("secondary_weapon_slot", ""))
			active_slot = clampi(int(parsed.get("active_slot", 1)), 1, 2)
			ammo_reserve = parsed.get("ammo_reserve", ammo_reserve)
			scrap = max(0, int(parsed.get("scrap", 8)))
			gunpowder = max(0, int(parsed.get("gunpowder", 6)))
			herbs = max(0, int(parsed.get("herbs", 5)))
			tutorial_step = int(parsed.get("tutorial_step", 0))
			tutorial_completed = bool(parsed.get("tutorial_completed", false))
			tutorial_skipped = bool(parsed.get("tutorial_skipped", false))
			tutorial_reward_claimed = bool(parsed.get("tutorial_reward_claimed", false))
			mouse_sensitivity = clampf(float(parsed.get("mouse_sensitivity", 0.0028)), 0.001, 0.008)
			fov_setting = clampf(float(parsed.get("fov_setting", 70.0)), 55.0, 95.0)
			weather_pref = str(parsed.get("weather_pref", "AUTO"))
			sfx_volume = clampf(float(parsed.get("sfx_volume", 0.85)), 0.0, 1.0)
			ambient_volume = clampf(float(parsed.get("ambient_volume", 0.65)), 0.0, 1.0)
			voice_ai_volume = clampf(float(parsed.get("voice_ai_volume", 0.90)), 0.0, 1.0)
			voice_ai_rate = clampf(float(parsed.get("voice_ai_rate", 1.0)), 0.75, 1.35)
			voice_ai_enabled = bool(parsed.get("voice_ai_enabled", true))
			voice_ai_allow_mic = bool(parsed.get("voice_ai_allow_mic", true))
			voice_ai_server_url = str(parsed.get("voice_ai_server_url", ""))
			var hl = parsed.get("hud_layout", {})
			hud_layout = hl if typeof(hl) == TYPE_DICTIONARY else {}
			daily_event_claimed = bool(parsed.get("daily_event_claimed", false))
			var saved_m = parsed.get("missions", [])
			if typeof(saved_m) == TYPE_ARRAY and saved_m.size() > 0:
				missions = saved_m
			return
