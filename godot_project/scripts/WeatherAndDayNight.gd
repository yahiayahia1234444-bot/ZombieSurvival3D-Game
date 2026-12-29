class_name WeatherAndDayNight
extends Node3D
## Realistic dynamic Day/Night Cycle + Weather System (Clear / Fog / Rain / Storm / Auto)
## for Godot 4.3 (Android Mobile & Windows Forward Plus safe).

var env: Environment
var sun: DirectionalLight3D
var sky_mat: ProceduralSkyMaterial
var ground_mat: StandardMaterial3D
var rain_particles: CPUParticles3D
var street_lights: Array = []
var sway_trees: Array = []
var audio_mgr: AudioManager3D

var time_of_day: float = 10.5 # 0..24 hours
var cycle_speed: float = 0.08 # game hours per real second
var weather_mode: String = "CLEAR" # "CLEAR", "FOG", "RAIN", "STORM"
var _auto_timer: float = 0.0
var _lightning_timer: float = 9.0
var _lightning_flash: float = 0.0
var _wind_t: float = 0.0
var _puddle_mats: Array = []

func setup(p_env: Environment, p_sun: DirectionalLight3D, p_ground_mat: StandardMaterial3D, p_lights: Array, p_trees: Array, p_puddles: Array, p_audio: AudioManager3D) -> void:
	env = p_env
	sun = p_sun
	ground_mat = p_ground_mat
	street_lights = p_lights
	sway_trees = p_trees
	_puddle_mats = p_puddles
	audio_mgr = p_audio
	if env and env.sky and env.sky.sky_material is ProceduralSkyMaterial:
		sky_mat = env.sky.sky_material
	_build_rain_particles()
	apply_weather_preference(GameState.weather_pref)

func _build_rain_particles() -> void:
	rain_particles = CPUParticles3D.new()
	rain_particles.amount = 240 if OS.has_feature("mobile") else 520
	rain_particles.lifetime = 0.9
	rain_particles.emission_shape = CPUParticles3D.EMISSION_SHAPE_BOX
	rain_particles.emission_box_extents = Vector3(24, 0.5, 24)
	rain_particles.direction = Vector3(0.12, -1.0, 0.06)
	rain_particles.spread = 4.0
	rain_particles.initial_velocity_min = 18.0
	rain_particles.initial_velocity_max = 24.0
	rain_particles.gravity = Vector3(0, -14, 0)
	var drop := BoxMesh.new()
	drop.size = Vector3(0.03, 0.65, 0.03)
	var d_mat := StandardMaterial3D.new()
	d_mat.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
	d_mat.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	d_mat.albedo_color = Color(0.75, 0.86, 0.96, 0.55)
	drop.material = d_mat
	rain_particles.mesh = drop
	rain_particles.emitting = false
	add_child(rain_particles)

func apply_weather_preference(pref: String) -> void:
	var p := pref.to_upper()
	if p == "AUTO":
		weather_mode = "CLEAR"
		_auto_timer = 45.0
	elif p in ["CLEAR", "FOG", "RAIN", "STORM"]:
		weather_mode = p
	else:
		weather_mode = "CLEAR"
	_sync_weather_visuals()

func _sync_weather_visuals() -> void:
	var raining := (weather_mode == "RAIN" or weather_mode == "STORM")
	if rain_particles:
		rain_particles.emitting = raining
	if ground_mat:
		# Wet asphalt turns glossier during rain/storm
		ground_mat.roughness = 0.24 if raining else 0.72
		ground_mat.metallic = 0.14 if raining else 0.02
	for pm in _puddle_mats:
		if pm is StandardMaterial3D:
			(pm as StandardMaterial3D).albedo_color.a = 0.62 if raining else 0.14
			(pm as StandardMaterial3D).roughness = 0.06 if raining else 0.22
	if env:
		match weather_mode:
			"CLEAR":
				env.fog_density = 0.008
			"FOG":
				env.fog_density = 0.032
			"RAIN":
				env.fog_density = 0.020
			"STORM":
				env.fog_density = 0.036

func set_follow_target(world_pos: Vector3) -> void:
	if rain_particles:
		rain_particles.global_position = Vector3(world_pos.x, world_pos.y + 16.0, world_pos.z)

func _process(delta: float) -> void:
	_wind_t += delta
	time_of_day = fmod(time_of_day + delta * cycle_speed, 24.0)

	# Auto weather rotation
	if GameState.weather_pref == "AUTO":
		_auto_timer -= delta
		if _auto_timer <= 0.0:
			_auto_timer = 55.0
			var cycle := ["CLEAR", "FOG", "RAIN", "STORM"]
			weather_mode = cycle[(cycle.find(weather_mode) + 1) % cycle.size()]
			_sync_weather_visuals()

	# Day/night sun arc & color temperature
	var sun_phase := (time_of_day - 6.0) / 12.0 # 0 at dawn, 0.5 noon, 1.0 sunset
	var day_factor := clampf(sin(sun_phase * PI), 0.0, 1.0)
	var is_night := (day_factor < 0.18)
	var weather_dim := 0.52 if weather_mode == "STORM" else (0.72 if weather_mode == "RAIN" else 1.0)

	if sun:
		sun.rotation_degrees.x = -12.0 - day_factor * 68.0
		sun.rotation_degrees.y = -32.0 + (sun_phase - 0.5) * 80.0
		var col_day := Color(1.0, 0.96, 0.88)
		var col_dusk := Color(1.0, 0.58, 0.34)
		var col_night := Color(0.32, 0.44, 0.68)
		var sun_col := col_dusk.lerp(col_day, clampf((day_factor - 0.12) * 1.4, 0.0, 1.0)) if day_factor > 0.12 else col_night
		sun.light_color = sun_col
		sun.light_energy = (0.28 + day_factor * 1.45) * weather_dim + _lightning_flash * 2.8

	if sky_mat:
		var top_col := Color(0.03, 0.05, 0.10).lerp(Color(0.24, 0.48, 0.78), day_factor * weather_dim)
		var hor_col := Color(0.08, 0.10, 0.16).lerp(Color(0.76, 0.72, 0.64), day_factor * weather_dim)
		sky_mat.sky_top_color = top_col
		sky_mat.sky_horizon_color = hor_col
		sky_mat.ground_horizon_color = hor_col.darkened(0.35)

	if env:
		var fog_col := Color(0.08, 0.11, 0.16).lerp(Color(0.58, 0.64, 0.70), day_factor * weather_dim)
		env.fog_light_color = fog_col

	# Streetlamps turn on automatically at dusk/night or heavy storm
	var lamps_on := is_night or weather_mode == "STORM"
	for l in street_lights:
		if l is OmniLight3D:
			(l as OmniLight3D).visible = lamps_on

	# Lightning & Thunder in STORM
	if weather_mode == "STORM":
		_lightning_timer -= delta
		if _lightning_timer <= 0.0:
			_lightning_timer = randf_range(6.0, 14.0)
			_lightning_flash = 1.0
			if audio_mgr:
				audio_mgr.play_thunder()
	if _lightning_flash > 0.0:
		_lightning_flash = maxf(0.0, _lightning_flash - delta * 4.5)

	# Wind sway on foliage trees
	var wind_amp := 0.055 if weather_mode == "STORM" else (0.030 if weather_mode == "RAIN" else 0.015)
	for i in range(sway_trees.size()):
		var tr = sway_trees[i]
		if is_instance_valid(tr) and tr is Node3D:
			(tr as Node3D).rotation.z = sin(_wind_t * 1.9 + i * 0.9) * wind_amp
