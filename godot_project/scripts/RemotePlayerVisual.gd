class_name RemotePlayerVisual
extends Node3D
## Represents a live synced online player (Co-op teammate or PVP opponent) with
## real survivor .glb model, team/name badge, HP bar, and dual WeaponAttachmentSystem (hand + back).

var uid: String = ""
var target_pos: Vector3 = Vector3.ZERO
var target_yaw: float = 0.0
var hp: int = 100
var max_hp: int = 100
var team: String = "A"
var weapon_sys: WeaponAttachmentSystem
var _hp_bar: MeshInstance3D
var _name_lbl: Label3D
var _current_char: String = ""
var _model_root: Node3D

func setup(player_data: Dictionary) -> void:
	uid = str(player_data.get("uid", ""))
	team = str(player_data.get("team", "A"))
	hp = int(player_data.get("hp", 100))
	target_pos = Vector3(float(player_data.get("x", 0)), float(player_data.get("y", 0)), float(player_data.get("z", 0)))
	target_yaw = deg_to_rad(float(player_data.get("yaw", 0)))
	global_position = target_pos

	_model_root = Node3D.new()
	add_child(_model_root)
	_sync_character(str(player_data.get("characterId", "MALE_TACTICAL")))

	weapon_sys = WeaponAttachmentSystem.new()
	add_child(weapon_sys)
	weapon_sys.try_bind_to_skeleton(_model_root)
	weapon_sys.sync_loadout(str(player_data.get("weaponId", "RED9")), str(player_data.get("secondaryWeaponSlot", "")))

	_name_lbl = Label3D.new()
	_name_lbl.text = "[%s] %s" % [team, str(player_data.get("name", "Survivor"))]
	_name_lbl.position = Vector3(0, 2.38, 0)
	_name_lbl.billboard = BaseMaterial3D.BILLBOARD_ENABLED
	_name_lbl.modulate = Color(0.16, 0.94, 0.82) if team == "A" else Color(1.0, 0.42, 0.42)
	add_child(_name_lbl)

	_hp_bar = MeshInstance3D.new()
	var b := BoxMesh.new()
	b.size = Vector3(0.9, 0.08, 0.04)
	_hp_bar.mesh = b
	var hm := StandardMaterial3D.new()
	hm.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
	hm.albedo_color = Color(0.12, 0.94, 0.56) if team == "A" else Color(1.0, 0.28, 0.28)
	_hp_bar.material_override = hm
	_hp_bar.position = Vector3(0, 2.15, 0)
	add_child(_hp_bar)

func _sync_character(char_id: String) -> void:
	if char_id == _current_char:
		return
	_current_char = char_id
	for c in _model_root.get_children():
		c.queue_free()
	var spec: Dictionary = GameState.CHARACTER_CATALOG.get(char_id, GameState.CHARACTER_CATALOG["MALE_TACTICAL"])
	var path := str(spec.get("model", ""))
	if ResourceLoader.exists(path):
		_model_root.add_child(load(path).instantiate())

func apply_network_update(msg: Dictionary) -> void:
	target_pos = Vector3(float(msg.get("x", target_pos.x)), float(msg.get("y", target_pos.y)), float(msg.get("z", target_pos.z)))
	target_yaw = deg_to_rad(float(msg.get("yaw", 0)))
	hp = clampi(int(msg.get("hp", hp)), 0, max_hp)
	if _hp_bar:
		_hp_bar.scale.x = clampf(float(hp) / float(max(1, max_hp)), 0.01, 1.0)
	if weapon_sys:
		weapon_sys.sync_loadout(str(msg.get("weaponId", "RED9")), str(msg.get("secondaryWeaponSlot", "")))
	if msg.has("characterId"):
		_sync_character(str(msg["characterId"]))

func _process(delta: float) -> void:
	global_position = global_position.lerp(target_pos, minf(1.0, delta * 12.0))
	rotation.y = lerp_angle(rotation.y, target_yaw, minf(1.0, delta * 12.0))
