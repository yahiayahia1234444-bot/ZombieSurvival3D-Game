class_name WeaponAttachmentSystem
extends Node3D
## Free Fire-style dual weapon attachment system (Godot 4.3).
## Mounts active weapon in hand AND secondary weapon diagonally on the character's back
## using REAL .glb weapon models from res://assets/models/, with smooth swap animation.

var hand_anchor: Node3D
var back_anchor: Node3D
var _hand_model: Node3D = null
var _back_model: Node3D = null
var _current_hand_id: String = ""
var _current_back_id: String = ""
var _swap_anim: float = 0.0
var _aiming: bool = false
var _recoil: float = 0.0

func _ready() -> void:
	hand_anchor = Node3D.new()
	hand_anchor.name = "HandWeaponAnchor"
	hand_anchor.position = Vector3(0.32, 1.24, -0.42)
	add_child(hand_anchor)

	back_anchor = Node3D.new()
	back_anchor.name = "BackWeaponAnchor"
	back_anchor.position = Vector3(-0.08, 1.38, 0.25)
	back_anchor.rotation_degrees = Vector3(12, 180, -34)
	add_child(back_anchor)

func try_bind_to_skeleton(model_root: Node3D) -> void:
	if model_root == null:
		return
	var skel := _find_skeleton(model_root)
	if skel == null:
		return
	var hand_idx := _find_bone(skel, ["RightHand", "mixamorig:RightHand", "hand.R", "Hand_R"])
	var back_idx := _find_bone(skel, ["UpperChest", "Spine2", "Spine1", "mixamorig:Spine2", "chest"])
	if hand_idx >= 0:
		var h_att := BoneAttachment3D.new()
		h_att.bone_idx = hand_idx
		skel.add_child(h_att)
		hand_anchor.reparent(h_att, false)
		hand_anchor.position = Vector3(0.02, 0.04, -0.06)
	if back_idx >= 0:
		var b_att := BoneAttachment3D.new()
		b_att.bone_idx = back_idx
		skel.add_child(b_att)
		back_anchor.reparent(b_att, false)
		back_anchor.position = Vector3(-0.06, 0.05, 0.19)
		back_anchor.rotation_degrees = Vector3(10, 180, -34)

func _find_skeleton(node: Node) -> Skeleton3D:
	if node is Skeleton3D:
		return node
	for c in node.get_children():
		var found := _find_skeleton(c)
		if found:
			return found
	return null

func _find_bone(skel: Skeleton3D, names: Array) -> int:
	for n in names:
		var idx := skel.find_bone(str(n))
		if idx >= 0:
			return idx
	return -1

func sync_loadout(active_weapon_id: String, back_weapon_id: String) -> void:
	if active_weapon_id != _current_hand_id:
		_swap_anim = 1.0
		_current_hand_id = active_weapon_id
		if _hand_model and is_instance_valid(_hand_model):
			_hand_model.queue_free()
		_hand_model = _instantiate_weapon(active_weapon_id, 0.85)
		if _hand_model:
			hand_anchor.add_child(_hand_model)

	if back_weapon_id != _current_back_id:
		_current_back_id = back_weapon_id
		if _back_model and is_instance_valid(_back_model):
			_back_model.queue_free()
		if not back_weapon_id.is_empty():
			_back_model = _instantiate_weapon(back_weapon_id, 0.82)
			if _back_model:
				back_anchor.add_child(_back_model)
		else:
			_back_model = null

func _instantiate_weapon(weapon_id: String, scl: float) -> Node3D:
	var spec: Dictionary = GameState.WEAPON_CATALOG.get(weapon_id, {})
	var path := str(spec.get("model", ""))
	if path.is_empty() or not ResourceLoader.exists(path):
		return null
	var root := Node3D.new()
	var inst = load(path).instantiate()
	if inst is Node3D:
		(inst as Node3D).scale = Vector3.ONE * scl
	root.add_child(inst)
	return root

func trigger_recoil() -> void:
	_recoil = 1.0

func set_aiming(flag: bool) -> void:
	_aiming = flag

func _process(delta: float) -> void:
	if _swap_anim > 0.0:
		_swap_anim = maxf(0.0, _swap_anim - delta * 3.8)
	if _recoil > 0.0:
		_recoil = maxf(0.0, _recoil - delta * 9.0)

	# Smooth holster/draw & ADS offset on active hand weapon
	var base_pos := Vector3(0.18, 1.32, -0.46) if _aiming else Vector3(0.32, 1.24, -0.42)
	var draw_dip := Vector3(0.0, -0.35 * _swap_anim, 0.14 * _swap_anim)
	var kick := Vector3(0.0, 0.02 * _recoil, 0.09 * _recoil)
	if hand_anchor and hand_anchor.get_parent() == self:
		hand_anchor.position = hand_anchor.position.lerp(base_pos + draw_dip + kick, minf(1.0, delta * 16.0))
		hand_anchor.rotation_degrees = Vector3(4.5 * _recoil - 18.0 * _swap_anim, 0.0, 0.0)
