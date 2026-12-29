extends Node
## Persistent game state & inventory for Zombie Survival 3D (Godot 4.3 standalone port).
## Saves safely to user://save.json with backup recovery and zero hardcoded secrets.

signal state_changed

const SAVE_PATH := "user://zs3d_save.json"
const SAVE_BAK_PATH := "user://zs3d_save.json.bak"

var player_id: String = ""
var display_name: String = "Survivor"
var language: String = "AR" # "AR" or "EN"

var cash: int = 600
var gems: int = 8
var highest_stage: int = 1
var cleared_stages: Array = []
var total_kills: int = 0
var hp: int = 100
var max_hp: int = 100

var backpack_tier: int = 1
var medkits: int = 3
var grenades: int = 2
var food_rations: int = 3
var water_bottles: int = 3
var owned_weapons: Array = ["RED9"]
var equipped_weapon: String = "RED9"
var ammo_reserve: Dictionary = {"RED9": 84, "SHOTGUN": 24, "AK47": 90, "MP5": 120, "AWM": 20}
var scrap: int = 8
var gunpowder: int = 6
var herbs: int = 5

const WEAPON_CATALOG := {
	"RED9": {"name_ar": "مسدس RED9", "name_en": "RED9 Pistol", "cost_cash": 0, "cost_gems": 0, "mag": 12, "dmg": 28, "model": "res://assets/models/wpn_pistol_red9.glb", "icon": "res://assets/ui/ic_wpn_red9.png"},
	"SHOTGUN": {"name_ar": "بندقية تكتيكية", "name_en": "Tactical Shotgun", "cost_cash": 450, "cost_gems": 0, "mag": 8, "dmg": 65, "model": "res://assets/models/wpn_shotgun_tactical.glb", "icon": "res://assets/ui/ic_wpn_tactical_shotgun.png"},
	"MP5": {"name_ar": "رشاش MP5", "name_en": "MP5 SMG", "cost_cash": 800, "cost_gems": 0, "mag": 30, "dmg": 24, "model": "res://assets/models/wpn_smg_mp5.glb", "icon": "res://assets/ui/ic_wpn_smg.png"},
	"AK47": {"name_ar": "بندقية AK-47", "name_en": "AK-47 Rifle", "cost_cash": 1350, "cost_gems": 0, "mag": 30, "dmg": 38, "model": "res://assets/models/wpn_rifle_ak47.glb", "icon": "res://assets/ui/ic_wpn_rifle.png"},
	"AWM": {"name_ar": "قناصة AWM", "name_en": "AWM Sniper", "cost_cash": 2600, "cost_gems": 8, "mag": 5, "dmg": 120, "model": "res://assets/models/wpn_sniper_awm.glb", "icon": "res://assets/ui/ic_wpn_sniper.png"}
}

const BACKPACK_CAPACITIES := {1: 35, 2: 45, 3: 58, 4: 72, 5: 90, 6: 120}

var tutorial_step: int = 0
var tutorial_completed: bool = false
var tutorial_skipped: bool = false
var tutorial_reward_claimed: bool = false
var mouse_sensitivity: float = 0.0028
var daily_event_claimed: bool = false

func _ready() -> void:
	load_save()
	if player_id.is_empty():
		player_id = "ZS-%06d" % (randi() % 900000 + 100000)
		save_game()

func is_veteran_profile() -> bool:
	return highest_stage > 1 or cleared_stages.size() > 0 or total_kills > 0 or owned_weapons.size() > 1 or backpack_tier > 1

func has_extra_weapon() -> bool:
	return owned_weapons.size() > 1

func get_used_slots() -> int:
	return medkits + grenades + food_rations + water_bottles + int(ceil(float(scrap + gunpowder + herbs) / 5.0))

func buy_weapon(weapon_id: String) -> Dictionary:
	if not WEAPON_CATALOG.has(weapon_id):
		return {"ok": false, "reason": "INVALID_WEAPON"}
	if owned_weapons.has(weapon_id):
		equipped_weapon = weapon_id
		save_game()
		state_changed.emit()
		return {"ok": true, "equipped": true, "purchased": false}
	var spec: Dictionary = WEAPON_CATALOG[weapon_id]
	if cash < spec["cost_cash"] or gems < spec["cost_gems"]:
		return {"ok": false, "reason": "INSUFFICIENT_FUNDS"}
	cash -= spec["cost_cash"]
	gems -= spec["cost_gems"]
	owned_weapons.append(weapon_id)
	equipped_weapon = weapon_id
	save_game()
	state_changed.emit()
	return {"ok": true, "equipped": true, "purchased": true}

func equip_weapon(weapon_id: String) -> bool:
	if not owned_weapons.has(weapon_id):
		return false
	equipped_weapon = weapon_id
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
	save_game()
	state_changed.emit()
	return true

func use_water() -> bool:
	if water_bottles <= 0:
		return false
	water_bottles -= 1
	hp = min(max_hp, hp + 10)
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
	save_game()
	state_changed.emit()
	return {"medkits": 1, "scrap": 2, "gunpowder": 1, "cash": 50}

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
		"cash": cash,
		"gems": gems,
		"highest_stage": highest_stage,
		"cleared_stages": cleared_stages,
		"total_kills": total_kills,
		"backpack_tier": backpack_tier,
		"medkits": medkits,
		"grenades": grenades,
		"food_rations": food_rations,
		"water_bottles": water_bottles,
		"owned_weapons": owned_weapons,
		"equipped_weapon": equipped_weapon,
		"ammo_reserve": ammo_reserve,
		"scrap": scrap,
		"gunpowder": gunpowder,
		"herbs": herbs,
		"tutorial_step": tutorial_step,
		"tutorial_completed": tutorial_completed,
		"tutorial_skipped": tutorial_skipped,
		"tutorial_reward_claimed": tutorial_reward_claimed,
		"mouse_sensitivity": mouse_sensitivity,
		"daily_event_claimed": daily_event_claimed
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
			cash = int(parsed.get("cash", 600))
			gems = int(parsed.get("gems", 8))
			highest_stage = max(1, int(parsed.get("highest_stage", 1)))
			cleared_stages = parsed.get("cleared_stages", [])
			total_kills = int(parsed.get("total_kills", 0))
			backpack_tier = clampi(int(parsed.get("backpack_tier", 1)), 1, 6)
			medkits = max(0, int(parsed.get("medkits", 3)))
			grenades = max(0, int(parsed.get("grenades", 2)))
			food_rations = max(0, int(parsed.get("food_rations", 3)))
			water_bottles = max(0, int(parsed.get("water_bottles", 3)))
			owned_weapons = parsed.get("owned_weapons", ["RED9"])
			equipped_weapon = str(parsed.get("equipped_weapon", "RED9"))
			ammo_reserve = parsed.get("ammo_reserve", ammo_reserve)
			scrap = max(0, int(parsed.get("scrap", 8)))
			gunpowder = max(0, int(parsed.get("gunpowder", 6)))
			herbs = max(0, int(parsed.get("herbs", 5)))
			tutorial_step = int(parsed.get("tutorial_step", 0))
			tutorial_completed = bool(parsed.get("tutorial_completed", false))
			tutorial_skipped = bool(parsed.get("tutorial_skipped", false))
			tutorial_reward_claimed = bool(parsed.get("tutorial_reward_claimed", false))
			mouse_sensitivity = clampf(float(parsed.get("mouse_sensitivity", 0.0028)), 0.001, 0.008)
			daily_event_claimed = bool(parsed.get("daily_event_claimed", false))
			return
