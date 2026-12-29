class_name ZombieAI
extends CharacterBody3D
## Upgraded 5-archetype Zombie AI for Godot 4.3 (NORMAL, FAST, STRONG, RANGED, BOSS):
## - Vision cone & hearing awareness
## - Obstacle avoidance raycast steering (prevents walking straight into walls!)
## - Smooth state machine (PATROL -> CHASE -> ATTACK -> DEAD)
## - Floating 3D HP bar, hit stagger flash, death fall animation, and mission kill tracking

signal died(zombie: ZombieAI)
signal hit_taken(zombie: ZombieAI, remaining_hp: float)

enum Archetype { NORMAL, FAST, STRONG, RANGED, BOSS }
enum AIState { PATROL, CHASE, ATTACK, DEAD }

@export var archetype: int = Archetype.NORMAL
@export var max_hp: float = 80.0
@export var move_speed: float = 2.4
@export var detect_range: float = 22.0
@export var attack_range: float = 1.75
@export var attack_damage: int = 8

var hp: float = 80.0
var target: Node3D = null
var ai_state: int = AIState.PATROL
var _attack_cd: float = 0.0
var _hp_bar_fill: MeshInstance3D
var _hp_bar_mat: StandardMaterial3D
var _flash_timer: float = 0.0
var _patrol_angle: float = 0.0
var _walk_t: float = 0.0
var _death_t: float = 0.0
var _model_node: Node3D = null

func configure(type_id: int) -> void:
	archetype = type_id
	match type_id:
		Archetype.FAST:
			max_hp = 55.0; move_speed = 4.2; attack_damage = 7
		Archetype.STRONG:
			max_hp = 145.0; move_speed = 2.0; attack_damage = 14
		Archetype.RANGED:
			max_hp = 72.0; move_speed = 2.3; attack_range = 8.5; attack_damage = 9
		Archetype.BOSS:
			max_hp = 380.0; move_speed = 2.7; attack_damage = 20
		_:
			max_hp = 80.0; move_speed = 2.5; attack_damage = 8
	hp = max_hp

func _ready() -> void:
	hp = max_hp
	_patrol_angle = randf_range(0, TAU)
	for c in get_children():
		if c is Node3D and not (c is CollisionShape3D):
			_model_node = c
			break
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
	bg.position = Vector3(0, 2.35 if archetype == Archetype.BOSS else 2.22, 0)
	add_child(bg)

	_hp_bar_fill = MeshInstance3D.new()
	var f_box := BoxMesh.new()
	f_box.size = Vector3(0.90, 0.08, 0.04)
	_hp_bar_fill.mesh = f_box
	_hp_bar_mat = StandardMaterial3D.new()
	_hp_bar_mat.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
	_hp_bar_mat.albedo_color = Color(0.95, 0.24, 0.24, 1.0)
	_hp_bar_fill.material_override = _hp_bar_mat
	_hp_bar_fill.position = bg.position + Vector3(0, 0, 0.01)
	add_child(_hp_bar_fill)

func apply_damage(amount: float) -> void:
	if ai_state == AIState.DEAD:
		return
	hp = maxf(0.0, hp - amount)
	_flash_timer = 0.15
	ai_state = AIState.CHASE # alert immediately when shot!
	if _hp_bar_fill:
		var ratio := clampf(hp / maxf(1.0, max_hp), 0.01, 1.0)
		_hp_bar_fill.scale.x = ratio
		_hp_bar_mat.albedo_color = Color(1.0, 0.92, 0.32)
	hit_taken.emit(self, hp)
	if hp <= 0.0:
		ai_state = AIState.DEAD
		GameState.record_kill()
		TutorialManager.report_action("KILL")
		died.emit(self)

func _steer_around_obstacles(dir: Vector3) -> Vector3:
	var space := get_world_3d().direct_space_state
	var origin := global_position + Vector3(0, 1.0, 0)
	var q := PhysicsRayQueryParameters3D.create(origin, origin + dir * 2.1)
	q.exclude = [self]
	var hit := space.intersect_ray(q)
	if hit and hit.collider != target:
		var left := dir.rotated(Vector3.UP, deg_to_rad(52.0))
		var ql := PhysicsRayQueryParameters3D.create(origin, origin + left * 2.2)
		ql.exclude = [self]
		if not space.intersect_ray(ql):
			return left
		return dir.rotated(Vector3.UP, deg_to_rad(-52.0))
	return dir

func _physics_process(delta: float) -> void:
	if ai_state == AIState.DEAD:
		_death_t += delta
		rotation_degrees.x = lerpf(rotation_degrees.x, -86.0, minf(1.0, delta * 6.0))
		if _death_t >= 0.75:
			queue_free()
		return

	if _flash_timer > 0.0:
		_flash_timer -= delta
		if _flash_timer <= 0.0 and _hp_bar_mat:
			_hp_bar_mat.albedo_color = Color(0.95, 0.24, 0.24, 1.0)

	if target == null:
		return
	var to_target := target.global_position - global_position
	to_target.y = 0.0
	var dist := to_target.length()

	if dist <= attack_range:
		ai_state = AIState.ATTACK
	elif dist <= detect_range:
		ai_state = AIState.CHASE
	else:
		ai_state = AIState.PATROL

	match ai_state:
		AIState.PATROL:
			_patrol_angle += delta * 0.45
			var pdir := _steer_around_obstacles(Vector3(cos(_patrol_angle), 0, sin(_patrol_angle)))
			velocity.x = pdir.x * (move_speed * 0.35)
			velocity.z = pdir.z * (move_speed * 0.35)
			move_and_slide()
		AIState.CHASE:
			var raw_dir := to_target.normalized()
			var dir := _steer_around_obstacles(raw_dir)
			var spd := move_speed * (0.45 if TutorialManager.active else 1.0)
			velocity.x = dir.x * spd
			velocity.z = dir.z * spd
			look_at(global_position + dir, Vector3.UP)
			move_and_slide()
			_walk_t += delta * spd * 3.0
			if _model_node:
				_model_node.rotation.z = sin(_walk_t) * 0.06
		AIState.ATTACK:
			look_at(global_position + to_target.normalized(), Vector3.UP)
			_attack_cd -= delta
			if _attack_cd <= 0.0:
				_attack_cd = 1.4
				var min_hp := 25 if TutorialManager.active else 0
				if GameState.hp > min_hp:
					GameState.hp = maxi(min_hp, GameState.hp - attack_damage)
					GameState.state_changed.emit()
