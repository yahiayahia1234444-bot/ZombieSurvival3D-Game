class_name PlayerController
extends CharacterBody3D
## Desktop (WASD + Mouse + Shift + Space + R + F11) & Mobile touch controller for Godot 4.3.
## Emits real gameplay actions directly to TutorialManager and syncs weapon stats from GameState.

signal fired_shot(origin: Vector3, dir: Vector3, damage: float)
signal reloaded
signal aim_changed(is_aiming: bool)
signal sprint_changed(is_sprinting: bool)

@export var walk_speed: float = 6.5
@export var sprint_speed: float = 10.2
@export var jump_velocity: float = 7.4
@export var base_fov: float = 70.0
@export var aim_fov: float = 46.0

var gravity: float = ProjectSettings.get_setting("physics/3d/default_gravity")
var yaw: float = 0.0
var pitch: float = -0.14
var mag_ammo: int = 12
var mag_size: int = 12
var weapon_damage: float = 28.0
var move_input_touch: Vector2 = Vector2.ZERO
var look_accum: float = 0.0
var move_accum: float = 0.0
var sprint_active: bool = false
var sprint_touch: bool = false
var aiming: bool = false

@onready var cam_pivot: Node3D = $CamPivot
@onready var camera: Camera3D = $CamPivot/Camera3D
@onready var model_root: Node3D = $ModelRoot

func _ready() -> void:
	sync_weapon_stats(true)
	if camera:
		camera.fov = base_fov
	if not OS.has_feature("mobile"):
		Input.mouse_mode = Input.MOUSE_MODE_VISIBLE

func sync_weapon_stats(refill: bool = true) -> void:
	var spec: Dictionary = GameState.WEAPON_CATALOG.get(GameState.equipped_weapon, GameState.WEAPON_CATALOG["RED9"])
	mag_size = int(spec.get("mag", 12))
	weapon_damage = float(spec.get("dmg", 28))
	if refill:
		mag_ammo = mag_size
	else:
		mag_ammo = clampi(mag_ammo, 0, mag_size)

func prepare_for_reload_training() -> void:
	if mag_ammo >= mag_size:
		mag_ammo = maxi(0, mag_size - 2)
		if int(GameState.ammo_reserve.get(GameState.equipped_weapon, 0)) < 4:
			GameState.ammo_reserve[GameState.equipped_weapon] = 12

func rotate_camera(delta_vec: Vector2, scale: float = 1.0) -> void:
	var sens := GameState.mouse_sensitivity * scale
	yaw -= delta_vec.x * sens
	pitch = clampf(pitch - delta_vec.y * sens, -0.75, 0.55)
	rotation.y = yaw
	if cam_pivot:
		cam_pivot.rotation.x = pitch
	look_accum += absf(delta_vec.x) + absf(delta_vec.y)
	if look_accum > 38.0:
		TutorialManager.report_action("LOOK")

func set_aiming(active: bool) -> void:
	if aiming == active:
		return
	aiming = active
	aim_changed.emit(aiming)
	if aiming:
		TutorialManager.report_action("AIM")

func toggle_aim() -> void:
	set_aiming(not aiming)
	if not aiming:
		TutorialManager.report_action("AIM")

func set_sprint_touch(active: bool) -> void:
	sprint_touch = active
	sprint_changed.emit(active)
	if active:
		TutorialManager.report_action("SPRINT")

func toggle_sprint_touch() -> void:
	set_sprint_touch(not sprint_touch)

func trigger_jump() -> void:
	if is_on_floor():
		velocity.y = jump_velocity
		TutorialManager.report_action("JUMP")

func _unhandled_input(event: InputEvent) -> void:
	if event is InputEventMouseMotion and Input.is_mouse_button_pressed(MOUSE_BUTTON_RIGHT):
		rotate_camera(event.relative, 1.0)
	elif event is InputEventScreenDrag:
		rotate_camera(event.relative, 1.25)
	if event.is_action_pressed("reload"):
		do_reload()
	elif event.is_action_pressed("toggle_fullscreen"):
		GraphicsSettings.toggle_fullscreen()
	elif event.is_action_pressed("fire"):
		if not TutorialManager.active or TutorialManager.current_action_name() in ["FIRE", "KILL"]:
			do_fire()

func do_reload() -> void:
	var reserve := int(GameState.ammo_reserve.get(GameState.equipped_weapon, 0))
	var need := mag_size - mag_ammo
	if need <= 0 or reserve <= 0:
		return
	var take := min(need, reserve)
	mag_ammo += take
	GameState.ammo_reserve[GameState.equipped_weapon] = reserve - take
	GameState.save_game()
	reloaded.emit()
	TutorialManager.report_action("RELOAD")

func do_fire() -> void:
	if mag_ammo <= 0:
		do_reload()
		return
	mag_ammo -= 1
	var origin := camera.global_position
	var dir := -camera.global_transform.basis.z.normalized()
	fired_shot.emit(origin, dir, weapon_damage)
	TutorialManager.report_action("FIRE")

func _physics_process(delta: float) -> void:
	if not is_on_floor():
		velocity.y -= gravity * delta
	if Input.is_action_just_pressed("jump"):
		trigger_jump()

	if camera:
		var target_fov := aim_fov if aiming else (base_fov + 6.0 if sprint_active else base_fov)
		camera.fov = lerpf(camera.fov, target_fov, minf(1.0, delta * 10.0))

	var input_vec := Input.get_vector("move_left", "move_right", "move_forward", "move_back")
	if move_input_touch.length() > 0.05:
		input_vec = move_input_touch
	var dir := (transform.basis * Vector3(input_vec.x, 0, input_vec.y)).normalized()
	sprint_active = (Input.is_action_pressed("sprint") or sprint_touch)
	var spd := sprint_speed if sprint_active else walk_speed
	if aiming:
		spd *= 0.65
	if dir.length() > 0.01:
		velocity.x = dir.x * spd
		velocity.z = dir.z * spd
		move_accum += spd * delta
		if move_accum >= 1.5:
			TutorialManager.report_action("MOVE")
		if sprint_active:
			TutorialManager.report_action("SPRINT")
	else:
		velocity.x = move_toward(velocity.x, 0, spd * 6.0 * delta)
		velocity.z = move_toward(velocity.z, 0, spd * 6.0 * delta)
	move_and_slide()
