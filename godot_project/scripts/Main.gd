extends Node3D
## Root scene builder for Zombie Survival 3D (Godot 4.3 — Android + Windows).
## Dynamically loads REAL reused .glb models, PBR .png textures, and UI icons from res://assets/.
## Integrates full Free Fire/FIFA-style TutorialOverlay, VirtualJoystick, WorldBeacon3D,
## real Menus (Main Menu, Events, Settings, Shop, Backpack, Online), and standalone AiGuidePanel.

var player: PlayerController
var sun: DirectionalLight3D
var env: Environment
var env_builder: EnvironmentBuilder
var weather_sys: WeatherAndDayNight
var audio_mgr: AudioManager3D
var smart_voice: SmartVoiceAI
var lobby_ui: LobbyAndRoomsUI
var remote_players: Dictionary = {} # uid -> RemotePlayerVisual
var loot_node: Node3D
var loot_collected: bool = false
var zombies: Array = []
var world_beacon: WorldBeacon3D
var tutorial_overlay: TutorialOverlay
var ai_guide_panel: AiGuidePanel

var canvas: CanvasLayer
var look_area: Control

var player_info_panel: PanelContainer
var hud_name_lbl: Label
var hud_stats_lbl: Label
var hud_hp_bar: ProgressBar
var hud_stamina_bar: ProgressBar
var hud_ammo_lbl: Label
var crosshair: Control
var _hit_flash: float = 0.0
var toast_label: Label
var _toast_timer: float = 0.0

var joystick: VirtualJoystick
var weapon_slots_panel: PanelContainer
var weapon_slots_box: HBoxContainer

var btn_main_menu: Button
var btn_events: Button
var btn_settings: Button
var btn_ai_guide: Button
var btn_bag: Button
var btn_shop: Button
var btn_online: Button
var btn_sprint: Button
var btn_jump: Button
var btn_aim: Button
var btn_fire: Button
var btn_reload: Button

var modal_panel: PanelContainer
var modal_title: Label
var modal_body: VBoxContainer

const ZOMBIE_MODELS := [
	"res://assets/models/zombie_walker.glb",
	"res://assets/models/zombie_hazmat_runner.glb",
	"res://assets/models/zombie_armored_guard.glb"
]

class CrosshairWidget extends Control:
	var spread: float = 10.0
	var hit_flash: float = 0.0

	func _init() -> void:
		custom_minimum_size = Vector2(56, 56)
		mouse_filter = Control.MOUSE_FILTER_IGNORE

	func _draw() -> void:
		var c := size * 0.5
		var col := Color(0.18, 0.96, 0.88, 0.92)
		var g := spread
		draw_line(c + Vector2(-g - 9, 0), c + Vector2(-g, 0), col, 2.2, true)
		draw_line(c + Vector2(g, 0), c + Vector2(g + 9, 0), col, 2.2, true)
		draw_line(c + Vector2(0, -g - 9), c + Vector2(0, -g), col, 2.2, true)
		draw_line(c + Vector2(0, g), c + Vector2(0, g + 9), col, 2.2, true)
		draw_circle(c, 2.2, Color.WHITE)
		if hit_flash > 0.05:
			var hc := Color(1.0, 0.25, 0.25, clampf(hit_flash, 0.0, 1.0))
			draw_line(c + Vector2(-10, -10), c + Vector2(-4, -4), hc, 2.6, true)
			draw_line(c + Vector2(10, -10), c + Vector2(4, -4), hc, 2.6, true)
			draw_line(c + Vector2(-10, 10), c + Vector2(-4, 4), hc, 2.6, true)
			draw_line(c + Vector2(10, 10), c + Vector2(4, 4), hc, 2.6, true)

class CameraLookZone extends Control:
	var on_drag: Callable
	var _touch_idx: int = -1
	var _mouse_dragging: bool = false

	func _init(drag_cb: Callable) -> void:
		on_drag = drag_cb
		mouse_filter = Control.MOUSE_FILTER_PASS

	func _gui_input(event: InputEvent) -> void:
		if event is InputEventScreenTouch:
			if event.pressed and _touch_idx == -1:
				_touch_idx = event.index
			elif not event.pressed and event.index == _touch_idx:
				_touch_idx = -1
		elif event is InputEventScreenDrag and event.index == _touch_idx:
			if on_drag.is_valid():
				on_drag.call(event.relative, 1.3)
		elif event is InputEventMouseButton and event.button_index == MOUSE_BUTTON_LEFT:
			_mouse_dragging = event.pressed
		elif event is InputEventMouseMotion and _mouse_dragging:
			if on_drag.is_valid():
				on_drag.call(event.relative, 1.0)

func _ready() -> void:
	audio_mgr = AudioManager3D.new()
	add_child(audio_mgr)
	smart_voice = SmartVoiceAI.new()
	add_child(smart_voice)

	_build_environment()
	env_builder = EnvironmentBuilder.new()
	add_child(env_builder)
	env_builder.build_world()

	weather_sys = WeatherAndDayNight.new()
	add_child(weather_sys)
	weather_sys.setup(env, sun, env_builder.ground_mat, env_builder.street_lights, env_builder.sway_trees, env_builder.puddle_mats, audio_mgr)

	_spawn_player()
	_spawn_loot_crate()
	_spawn_initial_zombies()

	world_beacon = WorldBeacon3D.new()
	add_child(world_beacon)

	_build_hud()
	_setup_tutorial_overlay()
	_wire_network_sync()

	GraphicsSettings.apply_preset(GraphicsSettings.Tier.AUTO, env, sun)
	GameState.state_changed.connect(_refresh_hud_text)
	GameState.mission_completed.connect(func(_mid: String, mtitle: String):
		_show_toast(("🏆 اكتملت المهمة: %s" % mtitle) if GameState.language == "AR" else ("🏆 Mission Complete: %s" % mtitle), 3.0)
	)
	TutorialManager.request_close_modals.connect(_close_modal)
	TutorialManager.request_training_prep.connect(_handle_training_prep)
	TutorialManager.tutorial_finished.connect(_on_tutorial_done)
	_refresh_hud_text()
	_rebuild_weapon_slots()

func _wire_network_sync() -> void:
	NetworkClient.room_snapshot_received.connect(func(snap: Dictionary):
		if snap.is_empty():
			for rp in remote_players.values():
				if is_instance_valid(rp): rp.queue_free()
			remote_players.clear()
			return
		var seen := {}
		for p in snap.get("players", []):
			var puid := str(p.get("uid", ""))
			if puid.is_empty() or puid == NetworkClient.session_uid:
				continue
			seen[puid] = true
			if not remote_players.has(puid):
				var rpv := RemotePlayerVisual.new()
				add_child(rpv)
				rpv.setup(p)
				remote_players[puid] = rpv
			else:
				(remote_players[puid] as RemotePlayerVisual).apply_network_update(p)
		for existing_uid in remote_players.keys():
			if not seen.has(existing_uid):
				if is_instance_valid(remote_players[existing_uid]):
					remote_players[existing_uid].queue_free()
				remote_players.erase(existing_uid)
	)
	NetworkClient.player_moved_remote.connect(func(msg: Dictionary):
		var puid := str(msg.get("uid", ""))
		if remote_players.has(puid) and is_instance_valid(remote_players[puid]):
			(remote_players[puid] as RemotePlayerVisual).apply_network_update(msg)
	)
	NetworkClient.player_left_remote.connect(func(puid: String):
		if remote_players.has(puid):
			if is_instance_valid(remote_players[puid]):
				remote_players[puid].queue_free()
			remote_players.erase(puid)
	)

func _unhandled_input(event: InputEvent) -> void:
	if event.is_action_pressed("toggle_bag"):
		_open_bag_panel()

func _build_style(bg: Color, border: Color, radius: int = 12, pad: int = 8) -> StyleBoxFlat:
	var s := StyleBoxFlat.new()
	s.bg_color = bg
	s.border_color = border
	s.set_border_width_all(1)
	s.set_corner_radius_all(radius)
	s.set_content_margin_all(pad)
	return s

func _load_tex(path: String) -> Texture2D:
	if ResourceLoader.exists(path):
		return load(path)
	return null

func _show_toast(msg: String, duration: float = 2.4) -> void:
	if toast_label:
		toast_label.text = msg
		toast_label.visible = true
		_toast_timer = duration

func _build_environment() -> void:
	var we := WorldEnvironment.new()
	env = Environment.new()
	env.background_mode = Environment.BG_SKY
	var sky := Sky.new()
	sky.sky_material = ProceduralSkyMaterial.new()
	env.sky = sky
	env.tonemap_mode = Environment.TONE_MAPPER_ACES
	env.fog_enabled = true
	env.fog_density = 0.011
	env.fog_light_color = Color(0.55, 0.62, 0.68)
	we.environment = env
	add_child(we)

	sun = DirectionalLight3D.new()
	sun.rotation_degrees = Vector3(-48, -32, 0)
	sun.light_color = Color(1.0, 0.94, 0.84)
	sun.light_energy = 1.65
	sun.shadow_enabled = true
	add_child(sun)

func _build_ground() -> void:
	var body := StaticBody3D.new()
	var col := CollisionShape3D.new()
	var shape := BoxShape3D.new()
	shape.size = Vector3(120, 1, 120)
	col.shape = shape
	col.position = Vector3(0, -0.5, 0)
	body.add_child(col)

	var mi := MeshInstance3D.new()
	var plane := PlaneMesh.new()
	plane.size = Vector2(120, 120)
	mi.mesh = plane
	var mat := StandardMaterial3D.new()
	if ResourceLoader.exists("res://assets/textures/pbr/asphalt_albedo.png"):
		mat.albedo_texture = load("res://assets/textures/pbr/asphalt_albedo.png")
	if ResourceLoader.exists("res://assets/textures/pbr/asphalt_normal.png"):
		mat.normal_enabled = true
		mat.normal_texture = load("res://assets/textures/pbr/asphalt_normal.png")
	mat.uv1_scale = Vector3(18, 18, 1)
	mat.roughness = 0.65
	mi.material_override = mat
	body.add_child(mi)
	add_child(body)

func _spawn_player() -> void:
	player = PlayerController.new()
	player.position = Vector3(0, 0.2, 6)
	player.audio_mgr = audio_mgr
	var cs := CollisionShape3D.new()
	var cap := CapsuleShape3D.new()
	cap.radius = 0.45
	cap.height = 1.8
	cs.shape = cap
	cs.position = Vector3(0, 0.9, 0)
	player.add_child(cs)

	var model_root := Node3D.new()
	model_root.name = "ModelRoot"
	var char_spec: Dictionary = GameState.CHARACTER_CATALOG.get(GameState.selected_character, GameState.CHARACTER_CATALOG["MALE_TACTICAL"])
	var p_path: String = str(char_spec.get("model", "res://assets/models/survivor_male_tactical.glb"))
	if ResourceLoader.exists(p_path):
		model_root.add_child(load(p_path).instantiate())
	player.add_child(model_root)

	var pivot := Node3D.new()
	pivot.name = "CamPivot"
	pivot.position = Vector3(0, 2.2, 0)
	var arm := SpringArm3D.new()
	arm.name = "SpringArm3D"
	arm.spring_length = 4.35
	arm.collision_mask = 1
	arm.position = Vector3(0.62, 0.38, 0.0)
	var cam := Camera3D.new()
	cam.name = "Camera3D"
	cam.current = true
	arm.add_child(cam)
	pivot.add_child(arm)
	player.add_child(pivot)
	player.fired_shot.connect(_on_player_fire)
	player.reloaded.connect(func(): _show_toast("تمت إعادة التلقيم!" if GameState.language == "AR" else "Reloaded!"))
	player.interacted.connect(func():
		if env_builder and env_builder.toggle_nearest_door(player.global_position):
			if audio_mgr: audio_mgr.play_door_toggle()
			_show_toast("تم فتح/إغلاق الباب" if GameState.language == "AR" else "Door toggled")
	)
	add_child(player)

func _spawn_loot_crate() -> void:
	loot_node = Node3D.new()
	loot_node.position = Vector3(-3.5, 0, -2.5)
	if ResourceLoader.exists("res://assets/models/prop_treasure_chest.glb"):
		loot_node.add_child(load("res://assets/models/prop_treasure_chest.glb").instantiate())
	add_child(loot_node)

func _spawn_zombie(pos: Vector3, model_idx: int = 0) -> ZombieAI:
	var z := ZombieAI.new()
	z.configure(model_idx % 5)
	z.position = pos
	z.target = player
	var cs := CollisionShape3D.new()
	var cap := CapsuleShape3D.new()
	cap.radius = 0.48
	cap.height = 1.85
	cs.shape = cap
	cs.position = Vector3(0, 0.92, 0)
	z.add_child(cs)
	var z_models := [
		"res://assets/models/zombie_walker.glb",
		"res://assets/models/zombie_hazmat_runner.glb",
		"res://assets/models/zombie_brute_giant.glb",
		"res://assets/models/zombie_spitter_mutant.glb",
		"res://assets/models/zombie_armored_guard.glb"
	]
	var z_path: String = z_models[model_idx % z_models.size()]
	if ResourceLoader.exists(z_path):
		z.add_child(load(z_path).instantiate())
	z.hit_taken.connect(func(_zb, _hp):
		_hit_flash = 1.0
	)
	z.died.connect(func(dead):
		zombies.erase(dead)
		_show_toast("قضيت على الزومبي! +$35" if GameState.language == "AR" else "Zombie Eliminated! +$35")
	)
	zombies.append(z)
	add_child(z)
	return z

func _spawn_initial_zombies() -> void:
	for i in range(5):
		_spawn_zombie(Vector3(-6.0 + i * 3.6, 0, -12.5 - i * 2.2), i)

func _make_action_btn(text_val: String, min_sz: Vector2, bg: Color, border: Color, radius: int = 12) -> Button:
	var b := Button.new()
	b.text = text_val
	b.custom_minimum_size = min_sz
	b.text_direction = Control.TEXT_DIRECTION_AUTO
	b.add_theme_stylebox_override("normal", _build_style(bg, border, radius, 6))
	b.add_theme_stylebox_override("hover", _build_style(bg.lightened(0.14), border.lightened(0.12), radius, 6))
	b.add_theme_stylebox_override("pressed", _build_style(bg.darkened(0.15), Color.WHITE, radius, 6))
	return b

func _build_hud() -> void:
	canvas = CanvasLayer.new()
	canvas.layer = 10
	add_child(canvas)

	# Transparent right-half camera drag zone (REAL control for LOOK training + normal play!)
	look_area = CameraLookZone.new(func(rel: Vector2, sc: float):
		if player:
			player.rotate_camera(rel, sc)
	)
	look_area.anchor_left = 0.42
	look_area.anchor_top = 0.14
	look_area.anchor_right = 1.0
	look_area.anchor_bottom = 0.88
	canvas.add_child(look_area)

	# Center Tactical Crosshair
	crosshair = CrosshairWidget.new()
	crosshair.anchor_left = 0.5
	crosshair.anchor_right = 0.5
	crosshair.anchor_top = 0.5
	crosshair.anchor_bottom = 0.5
	crosshair.offset_left = -28
	crosshair.offset_right = 28
	crosshair.offset_top = -28
	crosshair.offset_bottom = 28
	canvas.add_child(crosshair)

	# Top-Left: Player Info & HP Card
	player_info_panel = PanelContainer.new()
	player_info_panel.add_theme_stylebox_override("panel", _build_style(Color(0.04, 0.08, 0.09, 0.86), Color(0.13, 0.85, 0.94, 0.65), 12, 8))
	player_info_panel.position = Vector2(14, 12)
	player_info_panel.custom_minimum_size = Vector2(280, 74)
	var pvb := VBoxContainer.new()
	pvb.add_theme_constant_override("separation", 3)
	hud_name_lbl = Label.new()
	hud_name_lbl.add_theme_font_size_override("font_size", 14)
	hud_name_lbl.add_theme_color_override("font_color", Color.WHITE)
	hud_stats_lbl = Label.new()
	hud_stats_lbl.add_theme_font_size_override("font_size", 13)
	hud_stats_lbl.add_theme_color_override("font_color", Color(0.98, 0.82, 0.24))
	hud_hp_bar = ProgressBar.new()
	hud_hp_bar.max_value = 100
	hud_hp_bar.show_percentage = false
	hud_hp_bar.custom_minimum_size = Vector2(0, 8)
	var hp_fill := StyleBoxFlat.new()
	hp_fill.bg_color = Color(0.10, 0.90, 0.52)
	hp_fill.set_corner_radius_all(4)
	hud_hp_bar.add_theme_stylebox_override("fill", hp_fill)
	hud_ammo_lbl = Label.new()
	hud_ammo_lbl.add_theme_font_size_override("font_size", 12)
	hud_ammo_lbl.add_theme_color_override("font_color", Color(0.68, 0.95, 0.96))
	pvb.add_child(hud_name_lbl)
	pvb.add_child(hud_stats_lbl)
	pvb.add_child(hud_hp_bar)
	hud_stamina_bar = ProgressBar.new()
	hud_stamina_bar.max_value = 100
	hud_stamina_bar.show_percentage = false
	hud_stamina_bar.custom_minimum_size = Vector2(0, 4)
	var st_fill := StyleBoxFlat.new()
	st_fill.bg_color = Color(0.18, 0.88, 0.98)
	st_fill.set_corner_radius_all(2)
	hud_stamina_bar.add_theme_stylebox_override("fill", st_fill)
	pvb.add_child(hud_stamina_bar)
	pvb.add_child(hud_ammo_lbl)
	player_info_panel.add_child(pvb)
	canvas.add_child(player_info_panel)

	# Top-Left Utility Row (Bag, Shop, Online)
	var util_row := HBoxContainer.new()
	util_row.position = Vector2(14, 102)
	util_row.add_theme_constant_override("separation", 6)
	btn_bag = _make_action_btn("🎒 الحقيبة", Vector2(96, 36), Color(0.08, 0.16, 0.18, 0.88), Color(0.16, 0.82, 0.90, 0.72), 10)
	btn_bag.pressed.connect(_open_bag_panel)
	btn_shop = _make_action_btn("🛒 المتجر", Vector2(92, 36), Color(0.14, 0.12, 0.06, 0.88), Color(0.98, 0.74, 0.16, 0.78), 10)
	btn_shop.pressed.connect(_open_shop_panel)
	btn_online = _make_action_btn("🌐 أونلاين", Vector2(90, 36), Color(0.08, 0.12, 0.18, 0.88), Color(0.40, 0.68, 0.98, 0.70), 10)
	btn_online.pressed.connect(_open_online_panel)
	util_row.add_child(btn_bag)
	util_row.add_child(btn_shop)
	util_row.add_child(btn_online)
	canvas.add_child(util_row)

	# Top-Right Real Menu Buttons (Events, Settings, AI Guide, Main Menu)
	var top_right := HBoxContainer.new()
	top_right.anchor_left = 1.0
	top_right.anchor_right = 1.0
	top_right.offset_left = -362
	top_right.offset_right = -14
	top_right.offset_top = 12
	top_right.offset_bottom = 56
	top_right.add_theme_constant_override("separation", 6)
	top_right.alignment = BoxContainer.ALIGNMENT_END

	btn_events = _make_action_btn("🎁 الأحداث", Vector2(88, 42), Color(0.18, 0.10, 0.16, 0.88), Color(0.96, 0.45, 0.72, 0.78), 11)
	btn_events.pressed.connect(_open_events_panel)
	btn_settings = _make_action_btn("⚙️ الإعدادات", Vector2(92, 42), Color(0.09, 0.13, 0.16, 0.88), Color(0.65, 0.78, 0.88, 0.72), 11)
	btn_settings.pressed.connect(_open_settings_panel)
	btn_ai_guide = _make_action_btn("🤖 مرشد", Vector2(76, 42), Color(0.05, 0.16, 0.18, 0.90), Color(0.13, 0.88, 0.96, 0.85), 11)
	btn_ai_guide.pressed.connect(func():
		if ai_guide_panel:
			ai_guide_panel.toggle_panel()
	)
	btn_main_menu = _make_action_btn("☰ القائمة", Vector2(82, 42), Color(0.08, 0.14, 0.14, 0.90), Color(0.16, 0.90, 0.72, 0.78), 11)
	btn_main_menu.pressed.connect(_open_main_menu_panel)
	top_right.add_child(btn_events)
	top_right.add_child(btn_settings)
	top_right.add_child(btn_ai_guide)
	top_right.add_child(btn_main_menu)
	canvas.add_child(top_right)

	# Bottom-Left: Real Virtual Joystick + Sprint Button
	joystick = VirtualJoystick.new()
	joystick.anchor_top = 1.0
	joystick.anchor_bottom = 1.0
	joystick.offset_left = 26
	joystick.offset_right = 182
	joystick.offset_top = -176
	joystick.offset_bottom = -20
	joystick.moved.connect(func(d: Vector2):
		if player:
			player.move_input_touch = d
	)
	canvas.add_child(joystick)

	btn_sprint = _make_action_btn("🏃 ركض", Vector2(68, 68), Color(0.06, 0.14, 0.16, 0.82), Color(0.18, 0.90, 0.96, 0.82), 34)
	btn_sprint.anchor_top = 1.0
	btn_sprint.anchor_bottom = 1.0
	btn_sprint.offset_left = 178
	btn_sprint.offset_right = 246
	btn_sprint.offset_top = -232
	btn_sprint.offset_bottom = -164
	btn_sprint.pressed.connect(func():
		if player:
			player.toggle_sprint_touch()
	)
	canvas.add_child(btn_sprint)

	# Bottom-Center: Real Weapon Switch Slot Bar
	weapon_slots_panel = PanelContainer.new()
	weapon_slots_panel.add_theme_stylebox_override("panel", _build_style(Color(0.04, 0.08, 0.09, 0.78), Color(0.24, 0.45, 0.48, 0.60), 12, 6))
	weapon_slots_panel.anchor_left = 0.5
	weapon_slots_panel.anchor_right = 0.5
	weapon_slots_panel.anchor_top = 1.0
	weapon_slots_panel.anchor_bottom = 1.0
	weapon_slots_panel.offset_left = -165
	weapon_slots_panel.offset_right = 165
	weapon_slots_panel.offset_top = -78
	weapon_slots_panel.offset_bottom = -14
	weapon_slots_box = HBoxContainer.new()
	weapon_slots_box.alignment = BoxContainer.ALIGNMENT_CENTER
	weapon_slots_box.add_theme_constant_override("separation", 8)
	weapon_slots_panel.add_child(weapon_slots_box)
	canvas.add_child(weapon_slots_panel)

	# Bottom-Right: Free Fire-inspired Combat Cluster (Fire, Aim, Jump, Reload)
	btn_fire = _make_action_btn("🔥\nإطلاق", Vector2(96, 96), Color(0.62, 0.14, 0.14, 0.90), Color(1.0, 0.46, 0.36, 0.95), 48)
	btn_fire.anchor_left = 1.0
	btn_fire.anchor_right = 1.0
	btn_fire.anchor_top = 1.0
	btn_fire.anchor_bottom = 1.0
	btn_fire.offset_left = -126
	btn_fire.offset_right = -30
	btn_fire.offset_top = -132
	btn_fire.offset_bottom = -36
	btn_fire.pressed.connect(func():
		if player:
			player.do_fire()
	)
	canvas.add_child(btn_fire)

	btn_aim = _make_action_btn("🎯\nتصويب", Vector2(68, 68), Color(0.08, 0.15, 0.18, 0.86), Color(0.18, 0.90, 0.96, 0.84), 34)
	btn_aim.anchor_left = 1.0
	btn_aim.anchor_right = 1.0
	btn_aim.anchor_top = 1.0
	btn_aim.anchor_bottom = 1.0
	btn_aim.offset_left = -114
	btn_aim.offset_right = -46
	btn_aim.offset_top = -216
	btn_aim.offset_bottom = -148
	btn_aim.pressed.connect(func():
		if player:
			player.toggle_aim()
	)
	canvas.add_child(btn_aim)

	btn_jump = _make_action_btn("⬆\nقفز", Vector2(66, 66), Color(0.08, 0.15, 0.16, 0.86), Color(0.45, 0.92, 0.72, 0.82), 33)
	btn_jump.anchor_left = 1.0
	btn_jump.anchor_right = 1.0
	btn_jump.anchor_top = 1.0
	btn_jump.anchor_bottom = 1.0
	btn_jump.offset_left = -202
	btn_jump.offset_right = -136
	btn_jump.offset_top = -202
	btn_jump.offset_bottom = -136
	btn_jump.pressed.connect(func():
		if player:
			player.trigger_jump()
	)
	canvas.add_child(btn_jump)

	btn_reload = _make_action_btn("↻\nتلقيم", Vector2(66, 66), Color(0.16, 0.13, 0.06, 0.88), Color(0.98, 0.78, 0.22, 0.86), 33)
	btn_reload.anchor_left = 1.0
	btn_reload.anchor_right = 1.0
	btn_reload.anchor_top = 1.0
	btn_reload.anchor_bottom = 1.0
	btn_reload.offset_left = -208
	btn_reload.offset_right = -142
	btn_reload.offset_top = -112
	btn_reload.offset_bottom = -46
	btn_reload.pressed.connect(func():
		if player:
			player.do_reload()
	)
	canvas.add_child(btn_reload)

	# Toast Notification
	toast_label = Label.new()
	toast_label.visible = false
	toast_label.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	toast_label.anchor_left = 0.5
	toast_label.anchor_right = 0.5
	toast_label.offset_left = -200
	toast_label.offset_right = 200
	toast_label.offset_top = 104
	toast_label.offset_bottom = 136
	toast_label.add_theme_font_size_override("font_size", 16)
	toast_label.add_theme_color_override("font_color", Color(0.18, 0.98, 0.74))
	toast_label.add_theme_color_override("font_outline_color", Color(0, 0, 0, 0.9))
	toast_label.add_theme_constant_override("outline_size", 4)
	toast_label.text_direction = Control.TEXT_DIRECTION_AUTO
	canvas.add_child(toast_label)

	# Centered Modal Panel (Main Menu / Events / Settings / Backpack / Shop / Online)
	modal_panel = PanelContainer.new()
	modal_panel.visible = false
	modal_panel.add_theme_stylebox_override("panel", _build_style(Color(0.05, 0.09, 0.11, 0.96), Color(0.13, 0.88, 0.95, 0.86), 16, 14))
	modal_panel.custom_minimum_size = Vector2(540, 360)
	modal_panel.anchor_left = 0.5
	modal_panel.anchor_right = 0.5
	modal_panel.anchor_top = 0.5
	modal_panel.anchor_bottom = 0.5
	modal_panel.offset_left = -270
	modal_panel.offset_right = 270
	modal_panel.offset_top = -180
	modal_panel.offset_bottom = 180
	var mvb := VBoxContainer.new()
	mvb.add_theme_constant_override("separation", 8)
	var mhb := HBoxContainer.new()
	modal_title = Label.new()
	modal_title.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	modal_title.add_theme_font_size_override("font_size", 18)
	modal_title.add_theme_color_override("font_color", Color(0.18, 0.94, 0.96))
	modal_title.text_direction = Control.TEXT_DIRECTION_AUTO
	var close_m := Button.new()
	close_m.text = "✕"
	close_m.custom_minimum_size = Vector2(36, 32)
	close_m.pressed.connect(_close_modal)
	mhb.add_child(modal_title)
	mhb.add_child(close_m)
	var scroll := ScrollContainer.new()
	scroll.size_flags_vertical = Control.SIZE_EXPAND_FILL
	modal_body = VBoxContainer.new()
	modal_body.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	modal_body.add_theme_constant_override("separation", 8)
	scroll.add_child(modal_body)
	mvb.add_child(mhb)
	mvb.add_child(scroll)
	modal_panel.add_child(mvb)
	canvas.add_child(modal_panel)

	# Compact Crouch & Interact tactical buttons (Android + Windows!)
	var btn_crouch := _make_action_btn("⬇\nانحناء", Vector2(56, 56), Color(0.08, 0.14, 0.16, 0.84), Color(0.42, 0.82, 0.96, 0.78), 28)
	btn_crouch.anchor_left = 1.0
	btn_crouch.anchor_right = 1.0
	btn_crouch.anchor_top = 1.0
	btn_crouch.anchor_bottom = 1.0
	btn_crouch.offset_left = -282
	btn_crouch.offset_right = -226
	btn_crouch.offset_top = -102
	btn_crouch.offset_bottom = -46
	btn_crouch.pressed.connect(func():
		if player: player.toggle_crouch()
	)
	canvas.add_child(btn_crouch)

	var btn_interact := _make_action_btn("✋\nتفاعل", Vector2(56, 56), Color(0.14, 0.16, 0.08, 0.84), Color(0.94, 0.82, 0.28, 0.82), 28)
	btn_interact.anchor_left = 1.0
	btn_interact.anchor_right = 1.0
	btn_interact.anchor_top = 1.0
	btn_interact.anchor_bottom = 1.0
	btn_interact.offset_left = -282
	btn_interact.offset_right = -226
	btn_interact.offset_top = -172
	btn_interact.offset_bottom = -116
	btn_interact.pressed.connect(func():
		if player: player.trigger_interact()
	)
	canvas.add_child(btn_interact)

	# Standalone Smart AI Guide Panel wired to Trilingual SmartVoiceAI!
	ai_guide_panel = AiGuidePanel.new(func(): return player.mag_ammo if player else 12)
	ai_guide_panel.attach_smart_voice(smart_voice)
	ai_guide_panel.anchor_left = 1.0
	ai_guide_panel.anchor_right = 1.0
	ai_guide_panel.offset_left = -480
	ai_guide_panel.offset_right = -16
	ai_guide_panel.offset_top = 66
	ai_guide_panel.offset_bottom = 390
	canvas.add_child(ai_guide_panel)

	# Complete Free Fire-style Lobby, Room Browser, Invites, Missions & Locker Hub
	lobby_ui = LobbyAndRoomsUI.new()
	lobby_ui.anchor_left = 0.5
	lobby_ui.anchor_right = 0.5
	lobby_ui.anchor_top = 0.5
	lobby_ui.anchor_bottom = 0.5
	lobby_ui.offset_left = -380
	lobby_ui.offset_right = 380
	lobby_ui.offset_top = -240
	lobby_ui.offset_bottom = 240
	lobby_ui.character_selected.connect(func(cid: String):
		if player: player.swap_character_model(cid)
		_show_toast("تم تغيير الشخصية!" if GameState.language == "AR" else "Character updated!")
	)
	lobby_ui.toast_requested.connect(func(msg: String): _show_toast(msg))
	canvas.add_child(lobby_ui)

func _setup_tutorial_overlay() -> void:
	tutorial_overlay = TutorialOverlay.new()
	add_child(tutorial_overlay)
	tutorial_overlay.setup_refs(
		player.camera if player else null,
		player,
		func():
			if ai_guide_panel:
				ai_guide_panel.toggle_panel()
	)
	# Register ALL real UI controls for dynamic pixel-accurate spotlighting!
	tutorial_overlay.register_target("hud_player_info", player_info_panel)
	tutorial_overlay.register_target("btn_main_menu", btn_main_menu)
	tutorial_overlay.register_target("btn_events", btn_events)
	tutorial_overlay.register_target("btn_settings", btn_settings)
	tutorial_overlay.register_target("btn_bag", btn_bag)
	tutorial_overlay.register_target("btn_shop", btn_shop)
	tutorial_overlay.register_target("btn_online", btn_online)
	tutorial_overlay.register_target("hud_joystick", joystick)
	tutorial_overlay.register_target("hud_look_area", look_area)
	tutorial_overlay.register_target("btn_sprint", btn_sprint)
	tutorial_overlay.register_target("btn_jump", btn_jump)
	tutorial_overlay.register_target("btn_aim", btn_aim)
	tutorial_overlay.register_target("btn_fire", btn_fire)
	tutorial_overlay.register_target("btn_reload", btn_reload)
	tutorial_overlay.register_target("hud_weapon_slots", weapon_slots_panel)

func _rebuild_weapon_slots() -> void:
	if not weapon_slots_box:
		return
	for c in weapon_slots_box.get_children():
		c.queue_free()
	for w_id in GameState.owned_weapons:
		var spec: Dictionary = GameState.WEAPON_CATALOG.get(w_id, {})
		var is_eq := (w_id == GameState.equipped_weapon)
		var b := _make_action_btn(
			"%s" % (spec.get("name_ar", w_id) if GameState.language == "AR" else spec.get("name_en", w_id)),
			Vector2(108, 48),
			Color(0.08, 0.22, 0.24, 0.94) if is_eq else Color(0.06, 0.10, 0.12, 0.85),
			Color(0.16, 0.94, 0.82, 0.95) if is_eq else Color(0.32, 0.42, 0.45, 0.65),
			10
		)
		var tex := _load_tex(str(spec.get("icon", "")))
		if tex:
			b.icon = tex
			b.expand_icon = true
		var wid_copy: String = w_id
		b.pressed.connect(func():
			var switched := (GameState.equipped_weapon != wid_copy)
			GameState.equip_weapon(wid_copy)
			if player:
				player.sync_weapon_stats(true)
			_rebuild_weapon_slots()
			_refresh_hud_text()
			if switched or GameState.owned_weapons.size() == 1:
				TutorialManager.report_action("SWITCH_WEAPON")
			_show_toast(("تم تجهيز: %s" % spec.get("name_ar", wid_copy)) if GameState.language == "AR" else ("Equipped: %s" % spec.get("name_en", wid_copy)))
		)
		weapon_slots_box.add_child(b)

func _refresh_hud_text() -> void:
	var is_ar := GameState.language == "AR"
	if hud_name_lbl:
		hud_name_lbl.text = "%s  •  ID: %s" % [GameState.display_name, GameState.player_id]
	if hud_stats_lbl:
		hud_stats_lbl.text = "💵 $%d   •   💎 %d   •   %s %d" % [GameState.cash, GameState.gems, "مرحلة" if is_ar else "Stage", GameState.highest_stage]
	if hud_hp_bar:
		hud_hp_bar.max_value = GameState.max_hp
		hud_hp_bar.value = GameState.hp
	if hud_ammo_lbl and player:
		var spec: Dictionary = GameState.WEAPON_CATALOG.get(GameState.equipped_weapon, {})
		var wn: String = str(spec.get("name_ar" if is_ar else "name_en", GameState.equipped_weapon))
		hud_ammo_lbl.text = "❤️ %d/%d   •   %s (%d / %d)" % [
			GameState.hp, GameState.max_hp, wn, player.mag_ammo, int(GameState.ammo_reserve.get(GameState.equipped_weapon, 0))
		]
	if btn_bag: btn_bag.text = "🎒 الحقيبة" if is_ar else "🎒 Bag (B)"
	if btn_shop: btn_shop.text = "🛒 المتجر" if is_ar else "🛒 Shop"
	if btn_online: btn_online.text = "🌐 أونلاين" if is_ar else "🌐 Online"
	if btn_events: btn_events.text = "🎁 الأحداث" if is_ar else "🎁 Events"
	if btn_settings: btn_settings.text = "⚙️ الإعدادات" if is_ar else "⚙️ Settings"
	if btn_ai_guide: btn_ai_guide.text = "🤖 مرشد" if is_ar else "🤖 AI"
	if btn_main_menu: btn_main_menu.text = "☰ القائمة" if is_ar else "☰ Menu"
	if btn_sprint: btn_sprint.text = "🏃\nركض" if is_ar else "🏃\nSprint"
	if btn_jump: btn_jump.text = "⬆\nقفز" if is_ar else "⬆\nJump"
	if btn_aim: btn_aim.text = "🎯\nتصويب" if is_ar else "🎯\nAim"
	if btn_fire: btn_fire.text = "🔥\nإطلاق" if is_ar else "🔥\nFire"
	if btn_reload: btn_reload.text = "↻\nتلقيم" if is_ar else "↻\nReload"

func _clear_modal() -> void:
	if tutorial_overlay:
		tutorial_overlay.unregister_target("btn_shop_first_buy")
		tutorial_overlay.unregister_target("btn_bag_medkit")
		tutorial_overlay.unregister_target("btn_bag_craft_ammo")
	for c in modal_body.get_children():
		c.queue_free()

func _close_modal() -> void:
	if modal_panel:
		modal_panel.visible = false
	if tutorial_overlay:
		tutorial_overlay.unregister_target("btn_shop_first_buy")
		tutorial_overlay.unregister_target("btn_bag_medkit")
		tutorial_overlay.unregister_target("btn_bag_craft_ammo")

func _handle_training_prep(prep_kind: String) -> void:
	match prep_kind:
		"RESET_LOOT":
			loot_collected = false
			if loot_node:
				loot_node.visible = true
				loot_node.global_position = Vector3(-3.5, 0, -2.5)
		"ENSURE_ZOMBIE":
			if zombies.is_empty():
				_spawn_zombie(player.global_position + (-player.global_transform.basis.z * 9.0), 0)
		"ENSURE_NEED_RELOAD":
			if player:
				player.prepare_for_reload_training()
		"PREP_MEDKIT":
			if GameState.medkits <= 0:
				GameState.medkits = 1
			GameState.apply_training_scratch()
		"PREP_CRAFT":
			if GameState.scrap < 2:
				GameState.scrap = 2
			if GameState.gunpowder < 1:
				GameState.gunpowder = 1
			GameState.state_changed.emit()

func _open_main_menu_panel() -> void:
	TutorialManager.report_action("OPEN_MENU")
	_clear_modal()
	var is_ar := GameState.language == "AR"
	modal_title.text = "☰ القائمة الرئيسية" if is_ar else "☰ Main Menu"
	var info := Label.new()
	info.text_direction = Control.TEXT_DIRECTION_AUTO
	info.text = ("اللاعب: %s (%s)\nالمرحلة: %d | الأسلحة: %d | القتلى: %d\nالكاش: $%d | الجواهر: %d" % [
		GameState.display_name, GameState.player_id, GameState.highest_stage, GameState.owned_weapons.size(), GameState.total_kills, GameState.cash, GameState.gems
	]) if is_ar else ("Player: %s (%s)\nStage: %d | Weapons: %d | Kills: %d\nCash: $%d | Gems: %d" % [
		GameState.display_name, GameState.player_id, GameState.highest_stage, GameState.owned_weapons.size(), GameState.total_kills, GameState.cash, GameState.gems
	])
	modal_body.add_child(info)

	var cont_btn := _make_action_btn("▶ متابعة اللعب" if is_ar else "▶ Continue", Vector2(0, 42), Color(0.06, 0.28, 0.22), Color(0.14, 0.92, 0.62))
	cont_btn.pressed.connect(_close_modal)
	modal_body.add_child(cont_btn)

	var replay_btn := _make_action_btn("🎓 إعادة التدريب التفاعلي (دون مكافأة مكررة)" if is_ar else "🎓 Replay Training (No Extra Reward)", Vector2(0, 42), Color(0.06, 0.16, 0.22), Color(0.16, 0.88, 0.96))
	replay_btn.pressed.connect(func():
		_close_modal()
		TutorialManager.replay_tutorial()
	)
	modal_body.add_child(replay_btn)

	var set_btn := _make_action_btn("⚙️ الإعدادات" if is_ar else "⚙️ Settings", Vector2(0, 40), Color(0.10, 0.13, 0.16), Color(0.65, 0.78, 0.88))
	set_btn.pressed.connect(_open_settings_panel)
	modal_body.add_child(set_btn)

	var fs_btn := _make_action_btn("⛶ ملء الشاشة (F11)" if is_ar else "⛶ Fullscreen (F11)", Vector2(0, 40), Color(0.10, 0.13, 0.16), Color(0.65, 0.78, 0.88))
	fs_btn.pressed.connect(GraphicsSettings.toggle_fullscreen)
	modal_body.add_child(fs_btn)
	modal_panel.visible = true

func _open_events_panel() -> void:
	TutorialManager.report_action("OPEN_EVENTS")
	_clear_modal()
	var is_ar := GameState.language == "AR"
	modal_title.text = "🎁 الأحداث والتحديات" if is_ar else "🎁 Events & Challenges"

	# Card 1: Daily Login Supply
	var daily_card := PanelContainer.new()
	daily_card.add_theme_stylebox_override("panel", _build_style(Color(0.08, 0.14, 0.16), Color(0.98, 0.78, 0.18, 0.75), 10, 10))
	var dvb := VBoxContainer.new()
	var dl := Label.new()
	dl.text_direction = Control.TEXT_DIRECTION_AUTO
	dl.text = "إمداد اليوم: +$150 كاش و+3 خردة" if is_ar else "Daily Supply: +$150 Cash & +3 Scrap"
	var claim_b := _make_action_btn(
		("✓ تم الاستلام" if GameState.daily_event_claimed else "استلام المكافأة") if is_ar else ("✓ Claimed" if GameState.daily_event_claimed else "Claim Supply"),
		Vector2(0, 36),
		Color(0.10, 0.24, 0.14) if not GameState.daily_event_claimed else Color(0.12, 0.14, 0.15),
		Color(0.18, 0.92, 0.56)
	)
	claim_b.disabled = GameState.daily_event_claimed
	claim_b.pressed.connect(func():
		if GameState.claim_daily_event():
			_show_toast("تم استلام إمداد اليوم! +$150" if is_ar else "Daily Supply Claimed! +$150")
			_open_events_panel()
	)
	dvb.add_child(dl)
	dvb.add_child(claim_b)
	daily_card.add_child(dvb)
	modal_body.add_child(daily_card)

	# Card 2: First-Time Training Reward Status
	var tut_card := PanelContainer.new()
	tut_card.add_theme_stylebox_override("panel", _build_style(Color(0.07, 0.12, 0.18), Color(0.16, 0.88, 0.96, 0.75), 10, 10))
	var tl := Label.new()
	tl.autowrap_mode = TextServer.AUTOWRAP_WORD
	tl.text_direction = Control.TEXT_DIRECTION_AUTO
	tl.text = (("تحدي التدريب الاحترافي: +$500 و+10 جواهر — %s") % ("تم الاستلام ✓" if GameState.tutorial_reward_claimed else "متاح عند إكمال التدريب!")) if is_ar else (("Pro Training Challenge: +$500 & +10 Gems — %s") % ("Claimed ✓" if GameState.tutorial_reward_claimed else "Complete training to claim!"))
	tut_card.add_child(tl)
	modal_body.add_child(tut_card)
	modal_panel.visible = true

func _open_settings_panel() -> void:
	TutorialManager.report_action("OPEN_SETTINGS")
	_clear_modal()
	var is_ar := GameState.language == "AR"
	modal_title.text = "⚙️ الإعدادات والرسومات" if is_ar else "⚙️ Settings & Graphics"

	var g_lbl := Label.new()
	g_lbl.text = "جودة الرسومات:" if is_ar else "Graphics Preset:"
	g_lbl.text_direction = Control.TEXT_DIRECTION_AUTO
	modal_body.add_child(g_lbl)
	var row := HBoxContainer.new()
	row.add_theme_constant_override("separation", 6)
	for pair in [["Low", GraphicsSettings.Tier.LOW], ["Med", GraphicsSettings.Tier.MEDIUM], ["High", GraphicsSettings.Tier.HIGH], ["Ultra", GraphicsSettings.Tier.ULTRA], ["Auto", GraphicsSettings.Tier.AUTO]]:
		var b := _make_action_btn(pair[0], Vector2(78, 36), Color(0.08, 0.14, 0.18), Color(0.18, 0.86, 0.94))
		var t_val: int = pair[1]
		b.pressed.connect(func():
			GraphicsSettings.apply_preset(t_val, env, sun)
			_show_toast(("تم ضبط الرسومات: %s" % pair[0]) if is_ar else ("Graphics: %s" % pair[0]))
		)
		row.add_child(b)
	modal_body.add_child(row)

	var sens_lbl := Label.new()
	sens_lbl.text = ("حساسية الكاميرا: %.4f" % GameState.mouse_sensitivity) if is_ar else ("Camera Sensitivity: %.4f" % GameState.mouse_sensitivity)
	modal_body.add_child(sens_lbl)
	var sens := HSlider.new()
	sens.min_value = 0.001
	sens.max_value = 0.007
	sens.step = 0.0002
	sens.value = GameState.mouse_sensitivity
	sens.value_changed.connect(func(v: float):
		GameState.mouse_sensitivity = v
		GameState.save_game()
		sens_lbl.text = ("حساسية الكاميرا: %.4f" % v) if is_ar else ("Camera Sensitivity: %.4f" % v)
	)
	modal_body.add_child(sens)

	var w_lbl := Label.new()
	w_lbl.text = "الطقس:" if is_ar else "Weather:"
	modal_body.add_child(w_lbl)
	var w_row := HBoxContainer.new()
	w_row.add_theme_constant_override("separation", 6)
	for wm in ["AUTO", "CLEAR", "FOG", "RAIN", "STORM"]:
		var wb := _make_action_btn(wm, Vector2(76, 34), Color(0.08, 0.14, 0.18), Color(0.32, 0.78, 0.98))
		var wm_copy: String = wm
		wb.pressed.connect(func():
			GameState.weather_pref = wm_copy
			GameState.save_game()
			if weather_sys: weather_sys.apply_weather_preference(wm_copy)
		)
		w_row.add_child(wb)
	modal_body.add_child(w_row)

	var fov_lbl := Label.new()
	fov_lbl.text = "FOV: %d°" % int(GameState.fov_setting)
	modal_body.add_child(fov_lbl)
	var fov_sl := HSlider.new()
	fov_sl.min_value = 55; fov_sl.max_value = 95; fov_sl.step = 1
	fov_sl.value = GameState.fov_setting
	fov_sl.value_changed.connect(func(v: float):
		GameState.fov_setting = v
		GameState.save_game()
		fov_lbl.text = "FOV: %d°" % int(v)
	)
	modal_body.add_child(fov_sl)

	var audio_row := HBoxContainer.new()
	audio_row.add_theme_constant_override("separation", 6)
	for pair in [["SFX", "sfx_volume"], ["Ambient", "ambient_volume"], ["VoiceAI", "voice_ai_volume"]]:
		var ab := VBoxContainer.new()
		ab.size_flags_horizontal = Control.SIZE_EXPAND_FILL
		var al := Label.new()
		al.text = pair[0]
		var asl := HSlider.new()
		asl.min_value = 0.0; asl.max_value = 1.0; asl.step = 0.05
		asl.value = float(GameState.get(pair[1]))
		var prop_name: String = pair[1]
		asl.value_changed.connect(func(v: float):
			GameState.set(prop_name, v)
			GameState.save_game()
			if audio_mgr: audio_mgr.apply_volumes()
		)
		ab.add_child(al); ab.add_child(asl)
		audio_row.add_child(ab)
	modal_body.add_child(audio_row)

	var voice_test_b := _make_action_btn("🔊 اختبار الصوت الذكي (AR/FR/EN)" if is_ar else "🔊 Test Smart Voice AI", Vector2(0, 36), Color(0.06, 0.20, 0.22), Color(0.16, 0.90, 0.96))
	voice_test_b.pressed.connect(func():
		if smart_voice: smart_voice.test_voice()
	)
	modal_body.add_child(voice_test_b)

	var lang_b := _make_action_btn("🌐 اللغة / Langue / Language: %s" % GameState.language, Vector2(0, 38), Color(0.08, 0.16, 0.20), Color(0.24, 0.84, 0.92))
	lang_b.pressed.connect(func():
		GameState.language = "FR" if GameState.language == "AR" else ("EN" if GameState.language == "FR" else "AR")
		GameState.save_game()
		_refresh_hud_text()
		_rebuild_weapon_slots()
		if tutorial_overlay:
			tutorial_overlay.refresh_language()
		_open_settings_panel()
	)
	modal_body.add_child(lang_b)

	var fs_b := _make_action_btn("⛶ تبديل ملء الشاشة (F11)" if is_ar else "⛶ Toggle Fullscreen (F11)", Vector2(0, 38), Color(0.09, 0.13, 0.17), Color(0.60, 0.76, 0.86))
	fs_b.pressed.connect(GraphicsSettings.toggle_fullscreen)
	modal_body.add_child(fs_b)

	var replay_b := _make_action_btn("🎓 إعادة التدريب يدوياً (دون مكافأة)" if is_ar else "🎓 Replay Tutorial (No Reward)", Vector2(0, 40), Color(0.06, 0.18, 0.22), Color(0.16, 0.92, 0.80))
	replay_b.pressed.connect(func():
		_close_modal()
		TutorialManager.replay_tutorial()
	)
	modal_body.add_child(replay_b)
	modal_panel.visible = true

func _open_bag_panel() -> void:
	TutorialManager.report_action("OPEN_BAG")
	_clear_modal()
	var is_ar := GameState.language == "AR"
	var cap := int(GameState.BACKPACK_CAPACITIES.get(GameState.backpack_tier, 35))
	modal_title.text = ("🎒 الحقيبة — مستوى %d (%d/%d)" % [GameState.backpack_tier, GameState.get_used_slots(), cap]) if is_ar else ("🎒 Backpack Tier %d (%d/%d)" % [GameState.backpack_tier, GameState.get_used_slots(), cap])

	var info := Label.new()
	info.text_direction = Control.TEXT_DIRECTION_AUTO
	info.autowrap_mode = TextServer.AUTOWRAP_WORD
	info.text = ("الصحة: %d/%d  •  إسعافات: %d  •  قنابل: %d\nطعام: %d  •  ماء: %d\nالموارد: خردة %d  |  بارود %d  |  أعشاب %d" % [
		GameState.hp, GameState.max_hp, GameState.medkits, GameState.grenades,
		GameState.food_rations, GameState.water_bottles, GameState.scrap, GameState.gunpowder, GameState.herbs
	]) if is_ar else ("HP: %d/%d  •  Medkits: %d  •  Grenades: %d\nFood: %d  •  Water: %d\nMaterials: Scrap %d  |  Gunpowder %d  |  Herbs %d" % [
		GameState.hp, GameState.max_hp, GameState.medkits, GameState.grenades,
		GameState.food_rations, GameState.water_bottles, GameState.scrap, GameState.gunpowder, GameState.herbs
	])
	modal_body.add_child(info)

	# Real Medkit Action Button (registered for Tutorial spotlight!)
	var heal_btn := _make_action_btn(
		("❤️ استخدام الإسعاف (+55 صحة) [%d]" % GameState.medkits) if is_ar else ("❤️ Use Medkit (+55 HP) [%d]" % GameState.medkits),
		Vector2(0, 44),
		Color(0.08, 0.28, 0.16),
		Color(0.16, 0.94, 0.56)
	)
	var med_tex := _load_tex("res://assets/ui/ic_item_medkit.png")
	if med_tex:
		heal_btn.icon = med_tex
		heal_btn.expand_icon = true
	heal_btn.pressed.connect(func():
		if GameState.use_medkit():
			TutorialManager.report_action("USE_MEDKIT")
			_show_toast("تم استخدام الإسعاف! +55 صحة" if is_ar else "Medkit used! +55 HP")
			_open_bag_panel()
		else:
			_show_toast("الصحة ممتلئة أو لا يوجد إسعاف!" if is_ar else "HP full or no medkits!")
	)
	modal_body.add_child(heal_btn)
	if tutorial_overlay:
		tutorial_overlay.register_target("btn_bag_medkit", heal_btn)

	# Real Craft Ammo Action Button (teaches Ammo + Resources!)
	var craft_btn := _make_action_btn(
		("🔧 صناعة ذخيرة (+12 طلقة | -2 خردة، -1 بارود)" if is_ar else "🔧 Craft Ammo (+12 rounds | -2 Scrap, -1 Powder)"),
		Vector2(0, 44),
		Color(0.18, 0.14, 0.06),
		Color(0.98, 0.76, 0.18)
	)
	var ammo_tex := _load_tex("res://assets/ui/ic_item_ammo.png")
	if ammo_tex:
		craft_btn.icon = ammo_tex
		craft_btn.expand_icon = true
	craft_btn.pressed.connect(func():
		var res := GameState.craft_ammo_for_equipped()
		if bool(res.get("ok", false)):
			TutorialManager.report_action("CRAFT_AMMO")
			_show_toast(("تمت صناعة +%d طلقة!" % int(res["amount"])) if is_ar else ("Crafted +%d ammo!" % int(res["amount"])))
			_open_bag_panel()
		else:
			_show_toast("موارد غير كافية (تحتاج 2 خردة و1 بارود)" if is_ar else "Need 2 Scrap & 1 Gunpowder")
	)
	modal_body.add_child(craft_btn)
	if tutorial_overlay:
		tutorial_overlay.register_target("btn_bag_craft_ammo", craft_btn)

	# Food & Water Row
	var fw := HBoxContainer.new()
	fw.add_theme_constant_override("separation", 8)
	var food_b := _make_action_btn(("🍖 طعام (%d)" % GameState.food_rations) if is_ar else ("🍖 Food (%d)" % GameState.food_rations), Vector2(0, 38), Color(0.16, 0.12, 0.08), Color(0.86, 0.62, 0.34))
	food_b.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	food_b.pressed.connect(func():
		if GameState.use_food():
			_open_bag_panel()
	)
	var water_b := _make_action_btn(("💧 ماء (%d)" % GameState.water_bottles) if is_ar else ("💧 Water (%d)" % GameState.water_bottles), Vector2(0, 38), Color(0.06, 0.14, 0.22), Color(0.32, 0.78, 0.98))
	water_b.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	water_b.pressed.connect(func():
		if GameState.use_water():
			_open_bag_panel()
	)
	fw.add_child(food_b)
	fw.add_child(water_b)
	modal_body.add_child(fw)
	modal_panel.visible = true

func _open_shop_panel() -> void:
	TutorialManager.report_action("OPEN_SHOP")
	_clear_modal()
	var is_ar := GameState.language == "AR"
	modal_title.text = ("🛒 المتجر — كاش: $%d | جواهر: %d" % [GameState.cash, GameState.gems]) if is_ar else ("🛒 Shop — Cash: $%d | Gems: %d" % [GameState.cash, GameState.gems])

	var registered_buy_target := false
	for w_id in GameState.WEAPON_CATALOG.keys():
		var spec: Dictionary = GameState.WEAPON_CATALOG[w_id]
		var owned: bool = GameState.owned_weapons.has(w_id)
		var equipped: bool = (GameState.equipped_weapon == w_id)
		var label_action := ""
		if equipped:
			label_action = "مجهّز ✓" if is_ar else "Equipped ✓"
		elif owned:
			label_action = "تجهيز" if is_ar else "Equip"
		else:
			label_action = ("شراء $%d" % spec["cost_cash"]) if int(spec["cost_gems"]) == 0 else ("شراء $%d + %d💎" % [spec["cost_cash"], spec["cost_gems"]])

		var row := HBoxContainer.new()
		row.add_theme_constant_override("separation", 8)
		var b := _make_action_btn(
			"%s (ضرر %d) — %s" % [spec["name_ar" if is_ar else "name_en"], spec["dmg"], label_action],
			Vector2(0, 46),
			Color(0.08, 0.24, 0.18) if equipped else (Color(0.10, 0.16, 0.20) if owned else Color(0.18, 0.14, 0.06)),
			Color(0.16, 0.94, 0.62) if equipped else Color(0.98, 0.78, 0.18)
		)
		b.size_flags_horizontal = Control.SIZE_EXPAND_FILL
		var tex := _load_tex(str(spec.get("icon", "")))
		if tex:
			b.icon = tex
			b.expand_icon = true

		var wid_copy: String = w_id
		b.pressed.connect(func():
			var prev_eq: String = GameState.equipped_weapon
			var res: Dictionary = GameState.buy_weapon(wid_copy)
			if bool(res.get("ok", false)):
				if player:
					player.sync_weapon_stats(true)
				_rebuild_weapon_slots()
				_refresh_hud_text()
				if bool(res.get("purchased", false)) or wid_copy != prev_eq:
					TutorialManager.report_action("BUY_OR_EQUIP_WEAPON")
				_show_toast(("تم تجهيز %s!" % spec["name_ar"]) if is_ar else ("Equipped %s!" % spec["name_en"]))
				_open_shop_panel()
			else:
				_show_toast("الرصيد غير كافٍ!" if is_ar else "Insufficient funds!")
		)
		row.add_child(b)
		modal_body.add_child(row)

		# Register the real first unowned affordable weapon (or first non-equipped owned weapon) for tutorial arrow!
		var affordable: bool = (GameState.cash >= int(spec["cost_cash"]) and GameState.gems >= int(spec["cost_gems"]))
		if not registered_buy_target and ((not owned and affordable) or (GameState.has_extra_weapon() and owned and not equipped)):
			registered_buy_target = true
			if tutorial_overlay:
				tutorial_overlay.register_target("btn_shop_first_buy", b)

	modal_panel.visible = true

func _open_online_panel() -> void:
	TutorialManager.report_action("OPEN_ONLINE")
	_close_modal()
	if lobby_ui:
		lobby_ui.open_tab("LOBBY")

func _on_player_fire(origin: Vector3, dir: Vector3, dmg: float) -> void:
	var space := get_world_3d().direct_space_state
	var q := PhysicsRayQueryParameters3D.create(origin, origin + dir * 85.0)
	q.exclude = [player]
	var hit := space.intersect_ray(q)
	if hit and hit.collider is ZombieAI:
		(hit.collider as ZombieAI).apply_damage(dmg)
	_refresh_hud_text()

func _on_tutorial_done(granted: bool, _is_replay: bool) -> void:
	_refresh_hud_text()
	_rebuild_weapon_slots()
	if granted:
		_show_toast("مبروك! +$500 كاش و+10 جواهر!" if GameState.language == "AR" else "Congrats! +$500 Cash & +10 Gems!", 3.5)

func _process(delta: float) -> void:
	if _toast_timer > 0.0:
		_toast_timer -= delta
		if _toast_timer <= 0.0 and toast_label:
			toast_label.visible = false

	if _hit_flash > 0.0:
		_hit_flash = maxf(0.0, _hit_flash - delta * 5.0)
	if crosshair and player:
		crosshair.spread = lerpf(crosshair.spread, 4.5 if player.aiming else 10.5, minf(1.0, delta * 12.0))
		crosshair.hit_flash = _hit_flash
		crosshair.queue_redraw()

	# Check Supply Crate pickup
	if not loot_collected and loot_node and loot_node.visible and player:
		if player.global_position.distance_to(loot_node.global_position) < 2.6:
			loot_collected = true
			loot_node.visible = false
			GameState.add_supply_loot()
			_show_toast("تم جمع صندوق الإمداد! +1 إسعاف، +2 خردة، +$50" if GameState.language == "AR" else "Supply Collected! +1 Medkit, +2 Scrap, +$50")

	# Follow weather rain particles + indoor muffled audio zone
	if player:
		if weather_sys:
			weather_sys.set_follow_target(player.global_position)
		if audio_mgr and env_builder:
			audio_mgr.set_indoor(env_builder.is_inside_building(player.global_position))
	if hud_stamina_bar:
		hud_stamina_bar.value = GameState.stamina

	# Update real ammo counter line smoothly
	if hud_ammo_lbl and player:
		var is_ar := GameState.language == "AR"
		var spec: Dictionary = GameState.WEAPON_CATALOG.get(GameState.equipped_weapon, {})
		var wn: String = str(spec.get("name_ar" if is_ar else "name_en", GameState.equipped_weapon))
		hud_ammo_lbl.text = "❤️ %d/%d   •   %s (%d / %d)" % [
			GameState.hp, GameState.max_hp, wn, player.mag_ammo, int(GameState.ammo_reserve.get(GameState.equipped_weapon, 0))
		]

	# Sync 3D World Beacon + 2D Screen-Edge Waypoint Indicator
	var nav := TutorialManager.current_nav_kind()
	if nav == "LOOT" and loot_node and loot_node.visible:
		var c_gold := Color(0.98, 0.78, 0.16)
		world_beacon.show_at(loot_node.global_position, c_gold, 2.2)
		if tutorial_overlay:
			tutorial_overlay.set_world_target(true, loot_node.global_position, "صندوق الإمداد", "Supply Crate", c_gold)
	elif nav == "ZOMBIE" and zombies.size() > 0:
		var nearest: Node3D = zombies[0]
		var best_d: float = 99999.0
		for z in zombies:
			if is_instance_valid(z) and player:
				var d: float = player.global_position.distance_to(z.global_position)
				if d < best_d:
					best_d = d
					nearest = z
		if is_instance_valid(nearest):
			var c_red := Color(1.0, 0.28, 0.28)
			world_beacon.show_at(nearest.global_position, c_red, 2.8)
			if tutorial_overlay:
				tutorial_overlay.set_world_target(true, nearest.global_position, "زومبي مستهدف", "Target Zombie", c_red)
	else:
		world_beacon.hide_beacon()
		if tutorial_overlay:
			tutorial_overlay.set_world_target(false, Vector3.ZERO, "", "", Color.WHITE)
