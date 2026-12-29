class_name ZombieAI
extends CharacterBody3D
## Pursuer AI for Godot 4.3 with floating 3D HP bar, hit flash feedback, and safe tutorial melee ticks.

signal died(zombie: ZombieAI)
signal hit_taken(zombie: ZombieAI, remaining_hp: float)

@export var max_hp: float = 80.0
@export var move_speed: float = 2.4
var hp: float = 80.0
var target: Node3D = null
var _attack_cd: float = 0.0
var _hp_bar_fill: MeshInstance3D
var _hp_bar_mat: StandardMaterial3D
var _flash_timer: float = 0.0

func _ready() -> void:
	hp = max_hp
	_build_hp_bar()

func _build_hp_bar() -> void:
	var bg := MeshInstance3D.new()
	var bg_box := BoxMesh.new()
	bg_box.size = Vector3(0.96, 0.12, 0.03)
	bg.mesh = bg_box
	var bg_mat := StandardMaterial3D.new()
	bg_mat.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
	bg_mat.albedo_color = Color(0.05, 0.05, 0.07, 0.85)
	bg.material_override = bg_mat
	bg.position = Vector3(0, 2.25, 0)
	add_child(bg)

	_hp_bar_fill = MeshInstance3D.new()
	var f_box := BoxMesh.new()
	f_box.size = Vector3(0.90, 0.08, 0.04)
	_hp_bar_fill.mesh = f_box
	_hp_bar_mat = StandardMaterial3D.new()
	_hp_bar_mat.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
	_hp_bar_mat.albedo_color = Color(0.95, 0.24, 0.24, 1.0)
	_hp_bar_fill.material_override = _hp_bar_mat
	_hp_bar_fill.position = Vector3(0, 2.25, 0.01)
	add_child(_hp_bar_fill)

func apply_damage(amount: float) -> void:
	hp = maxf(0.0, hp - amount)
	_flash_timer = 0.14
	if _hp_bar_fill:
		var ratio := clampf(hp / maxf(1.0, max_hp), 0.01, 1.0)
		_hp_bar_fill.scale.x = ratio
		_hp_bar_mat.albedo_color = Color(1.0, 0.92, 0.32)
	hit_taken.emit(self, hp)
	if hp <= 0.0:
		GameState.total_kills += 1
		GameState.cash += 35
		GameState.save_game()
		TutorialManager.report_action("KILL")
		died.emit(self)
		queue_free()

func _physics_process(delta: float) -> void:
	if _flash_timer > 0.0:
		_flash_timer -= delta
		if _flash_timer <= 0.0 and _hp_bar_mat:
			_hp_bar_mat.albedo_color = Color(0.95, 0.24, 0.24, 1.0)

	if target == null:
		return
	var to_target := target.global_position - global_position
	to_target.y = 0.0
	var dist := to_target.length()
	if dist > 1.7:
		var dir := to_target.normalized()
		# Slightly slower while tutorial is active so new players feel empowered
		var spd := move_speed * (0.45 if TutorialManager.active else 1.0)
		velocity.x = dir.x * spd
		velocity.z = dir.z * spd
		look_at(global_position + dir, Vector3.UP)
		move_and_slide()
	else:
		_attack_cd -= delta
		if _attack_cd <= 0.0:
			_attack_cd = 1.4
			var min_hp := 25 if TutorialManager.active else 0
			if GameState.hp > min_hp:
				GameState.hp = maxi(min_hp, GameState.hp - 8)
				GameState.state_changed.emit()
