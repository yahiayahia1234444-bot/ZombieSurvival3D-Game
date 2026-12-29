extends Node
## Real Godot 4.3 Graphics Presets (Low / Medium / High / Ultra / Auto) with FPS monitor
## and non-intrusive hardware suggestion (never overrides the player's manual selection!).

signal fps_updated(fps: int, suggested_tier: int)

enum Tier { AUTO, LOW, MEDIUM, HIGH, ULTRA }

var current_tier: int = Tier.AUTO
var reflections_enabled: bool = true
var shadows_enabled: bool = true
var fullscreen: bool = false
var last_fps: int = 60
var _sample_t: float = 0.0

func _process(delta: float) -> void:
	_sample_t += delta
	if _sample_t >= 2.0:
		_sample_t = 0.0
		last_fps = int(Engine.get_frames_per_second())
		var sug := Tier.HIGH
		if last_fps < 28:
			sug = Tier.LOW
		elif last_fps < 44:
			sug = Tier.MEDIUM
		elif last_fps > 56 and not OS.has_feature("mobile"):
			sug = Tier.ULTRA
		fps_updated.emit(last_fps, sug)

func apply_preset(tier: int, env: Environment = null, sun: DirectionalLight3D = null) -> void:
	current_tier = tier
	var effective := tier
	if tier == Tier.AUTO:
		effective = Tier.MEDIUM if OS.has_feature("mobile") else Tier.HIGH

	match effective:
		Tier.LOW:
			get_viewport().scaling_3d_scale = 0.72
			get_viewport().msaa_3d = Viewport.MSAA_DISABLED
			if sun: sun.shadow_enabled = false
			if env:
				env.ssao_enabled = false
				env.ssr_enabled = false
				env.glow_enabled = false
				env.volumetric_fog_enabled = false
				env.fog_enabled = true
		Tier.MEDIUM:
			get_viewport().scaling_3d_scale = 0.86
			get_viewport().msaa_3d = Viewport.MSAA_2X
			if sun: sun.shadow_enabled = shadows_enabled
			if env:
				env.ssao_enabled = false
				env.ssr_enabled = false
				env.glow_enabled = true
				env.volumetric_fog_enabled = false
				env.fog_enabled = true
		Tier.HIGH:
			get_viewport().scaling_3d_scale = 1.0
			get_viewport().msaa_3d = Viewport.MSAA_2X
			if sun: sun.shadow_enabled = shadows_enabled
			if env:
				env.ssao_enabled = not OS.has_feature("mobile")
				env.ssr_enabled = reflections_enabled and not OS.has_feature("mobile")
				env.glow_enabled = true
				env.volumetric_fog_enabled = not OS.has_feature("mobile")
				env.fog_enabled = true
		Tier.ULTRA:
			get_viewport().scaling_3d_scale = 1.0
			get_viewport().msaa_3d = Viewport.MSAA_4X
			if sun: sun.shadow_enabled = shadows_enabled
			if env:
				env.ssao_enabled = true
				env.ssr_enabled = reflections_enabled
				env.glow_enabled = true
				env.volumetric_fog_enabled = true
				env.fog_enabled = true

func toggle_fullscreen() -> void:
	fullscreen = not fullscreen
	DisplayServer.window_set_mode(DisplayServer.WINDOW_MODE_FULLSCREEN if fullscreen else DisplayServer.WINDOW_MODE_WINDOWED)

func set_resolution(w: int, h: int) -> void:
	if not fullscreen:
		DisplayServer.window_set_size(Vector2i(w, h))
