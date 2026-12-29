class_name PlayerController
extends CharacterBody3D
## Upgraded 3rd-person controller for Godot 4.3 (Android Touch + Windows Keyboard/Mouse):
## - Smooth SpringArm3D camera anti-clipping + configurable FOV + ADS zoom
## - Walk, Sprint (with Stamina), Jump, Crouch, Aim, Fire, Reload, Interact
## - Procedural breathing/stride/crouch animation + automatic AnimationPlayer binding
## - WeaponAttachmentSystem (active weapon in hand + secondary weapon on back)
## - Surface-aware footstep & weapon audio hooks via AudioManager3D

signal fired_shot(origin: Vector3, dir: Vector3, damage: float)
signal reloaded
signal aim_changed(is_aiming: bool)
signal sprint_changed(is_sprinting: bool)
signal crouch_changed(is_crouching: bool)
signal interacted

@export var walk_speed: float = 6.5
@export var sprint_speed: float = 10.2
@export var crouch_speed: float = 3.8
@export var jump_velocity: float = 7.4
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
var crouching: bool = false
var anim_state: String = "IDLE"
var _anim_player: AnimationPlayer = null
var _stride_t: float = 0.0
var _net_sync_t: float = 0.0

var weapon_sys: WeaponAttachmentSystem
var audio_mgr: AudioManager3D

@onready var cam_pivot: Node3D = $CamPivot
@onready var camera: Camera3D = $CamPivot/SpringArm3D/Camera3D if has_node("CamPivot/SpringArm3D/Camera3D") else $CamPivot/Camera3D
@onready var model_root: Node3D = $ModelRoot

func _ready() -> void:
	weapon_sys = WeaponAttachmentSystem.new()
	add_child(weapon_sys)
	weapon_sys.try_bind_to_skeleton(model_root)
	_anim_player = _find_anim_player(model_root)
	sync_weapon_stats(true)
	if camera:
		camera.fov = GameState.fov_setting
	if not OS.has_feature("mobile"):
		Input.mouse_mode = Input.MOUSE_MODE_VISIBLE

func _find_anim_player(node: Node) -> AnimationPlayer:
	if node == null:
		return null
	if node is AnimationPlayer:
		return node
	for c in node.get_children():
		var f := _find_anim_player(c)
		if f:
			return f
	return null

func swap_character_model(char_id: String) -> void:
	if model_root == null:
		return
	for c in model_root.get_children():
		c.queue_free()
	var spec: Dictionary = GameState.CHARACTER_CATALOG.get(char_id, GameState.CHARACTER_CATALOG["MALE_TACTICAL"])
	var p := str(spec.get("model", ""))
	if ResourceLoader.exists(p):
		model_root.add_child(load(p).instantiate())
	_anim_player = _find_anim_player(model_root)
	if weapon_sys:
		weapon_sys.try_bind_to_skeleton(model_root)
		weapon_sys.sync_loadout(GameState.equipped_weapon, GameState.get_back_weapon())

func sync_weapon_stats(refill: bool = true) -> void:
	var spec: Dictionary = GameState.WEAPON_CATALOG.get(GameState.equipped_weapon, GameState.WEAPON_CATALOG["RED9"])
	mag_size = int(spec.get("mag", 12))
	weapon_damage = float(spec.get("dmg", 28))
	if refill:
		mag_ammo = mag_size
	else:
		mag_ammo = clampi(mag_ammo, 0, mag_size)
	if weapon_sys:
		weapon_sys.sync_loadout(GameState.equipped_weapon, GameState.get_back_weapon())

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
	if weapon_sys:
		weapon_sys.set_aiming(aiming)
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

func toggle_crouch() -> void:
	crouching = not crouching
	crouch_changed.emit(crouching)

func trigger_jump() -> void:
	if is_on_floor():
		crouching = false
		velocity.y = jump_velocity
		TutorialManager.report_action("JUMP")

func trigger_interact() -> void:
	interacted.emit()

func _unhandled_input(event: InputEvent) -> void:
	if event is InputEventMouseMotion and Input.is_mouse_button_pressed(MOUSE_BUTTON_RIGHT):
		rotate_camera(event.relative, 1.0)
	elif event is InputEventScreenDrag:
		rotate_camera(event.relative, 1.25)
	if event is InputEventKey and event.pressed and not event.echo:
		if event.keycode == KEY_C:
			toggle_crouch()
		elif event.keycode == KEY_E:
			trigger_interact()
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
	if audio_mgr:
		audio_mgr.play_reload()
	reloaded.emit()
	TutorialManager.report_action("RELOAD")

func do_fire() -> void:
	if mag_ammo <= 0:
		do_reload()
		return
	mag_ammo -= 1
	if weapon_sys:
		weapon_sys.trigger_recoil()
	if audio_mgr:
		audio_mgr.play_gunshot(GameState.equipped_weapon)
	var origin := camera.global_position
	var dir := -camera.global_transform.basis.z.normalized()
	fired_shot.emit(origin, dir, weapon_damage)
	TutorialManager.report_action("FIRE")

func _physics_process(delta: float) -> void:
	if not is_on_floor():
		velocity.y -= gravity * delta
	if Input.is_action_just_pressed("jump"):
		trigger_jump()

	var base_f := GameState.fov_setting
	if camera:
		var target_fov := aim_fov if aiming else (base_f + 6.0 if sprint_active else base_f)
		camera.fov = lerpf(camera.fov, target_fov, minf(1.0, delta * 10.0))

	var input_vec := Input.get_vector("move_left", "move_right", "move_forward", "move_back")
	if move_input_touch.length() > 0.05:
		input_vec = move_input_touch
	var dir := (transform.basis * Vector3(input_vec.x, 0, input_vec.y)).normalized()
	var moving := dir.length() > 0.01

	# Stamina & Sprint
	var wants_sprint := (Input.is_action_pressed("sprint") or sprint_touch) and moving and not crouching and not aiming
	if wants_sprint and GameState.stamina > 4.0:
		sprint_active = true
		GameState.stamina = maxf(0.0, GameState.stamina - delta * 16.0)
	else:
		sprint_active = false
		GameState.stamina = minf(GameState.max_stamina, GameState.stamina + delta * 11.0)

	var spd := crouch_speed if crouching else (sprint_speed if sprint_active else walk_speed)
	if aiming:
		spd *= 0.65

	if moving:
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

	# Smooth procedural stance & grounded stride (prevents floating/sliding feel)
	if model_root:
		var target_y_scale := 0.72 if crouching else 1.0
		model_root.scale.y = lerpf(model_root.scale.y, target_y_scale, minf(1.0, delta * 10.0))
		if moving and is_on_floor():
			_stride_t += delta * (11.5 if sprint_active else 7.2)
			model_root.position.y = absf(sin(_stride_t)) * (0.08 if sprint_active else 0.04)
			model_root.rotation.z = sin(_stride_t * 0.5) * 0.025
		else:
			model_root.position.y = lerpf(model_root.position.y, 0.0, minf(1.0, delta * 10.0))
			model_root.rotation.z = lerpf(model_root.rotation.z, 0.0, minf(1.0, delta * 10.0))

	if cam_pivot:
		var target_cam_y := 1.48 if crouching else 2.2
		cam_pivot.position.y = lerpf(cam_pivot.position.y, target_cam_y, minf(1.0, delta * 10.0))

	# Animation state + optional AnimationPlayer hook
	if not is_on_floor():
		anim_state = "JUMP"
	elif crouching:
		anim_state = "CROUCH"
	elif aiming:
		anim_state = "AIM"
	elif sprint_active:
		anim_state = "RUN"
	elif moving:
		anim_state = "WALK"
	else:
		anim_state = "IDLE"

	if _anim_player and _anim_player.has_animation(anim_state):
		if _anim_player.current_animation != anim_state:
			_anim_player.play(anim_state, 0.15)

	if audio_mgr:
		audio_mgr.tick_footsteps(delta, moving and is_on_floor(), sprint_active)

	# Throttled online position/back-weapon sync (10 Hz)
	_net_sync_t += delta
	if _net_sync_t >= 0.10:
		_net_sync_t = 0.0
		NetworkClient.send_player_state(global_position, rad_to_deg(yaw), anim_state)
