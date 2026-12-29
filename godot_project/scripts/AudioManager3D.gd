class_name AudioManager3D
extends Node
## Independent 3-channel audio mixer for Godot 4.3:
## - SFX (footsteps, shots, reload, doors, hits)
## - Ambient (wind, rain, thunder, indoor muffled attenuation)
## - VoiceAI (SmartVoiceAI channel)

var sfx_bus: int = -1
var ambient_bus: int = -1
var voice_bus: int = -1
var is_indoor: bool = false
var _step_timer: float = 0.0
var _thunder_player: AudioStreamPlayer
var _ambient_player: AudioStreamPlayer
var _sfx_player: AudioStreamPlayer

func _ready() -> void:
	sfx_bus = _ensure_bus("SFX")
	ambient_bus = _ensure_bus("Ambient")
	voice_bus = _ensure_bus("VoiceAI")

	_ambient_player = AudioStreamPlayer.new()
	_ambient_player.bus = "Ambient"
	add_child(_ambient_player)

	_sfx_player = AudioStreamPlayer.new()
	_sfx_player.bus = "SFX"
	add_child(_sfx_player)

	_thunder_player = AudioStreamPlayer.new()
	_thunder_player.bus = "Ambient"
	add_child(_thunder_player)

	apply_volumes()

func _ensure_bus(bus_name: String) -> int:
	var idx := AudioServer.get_bus_index(bus_name)
	if idx == -1:
		idx = AudioServer.bus_count
		AudioServer.add_bus(idx)
		AudioServer.set_bus_name(idx, bus_name)
	return idx

func apply_volumes() -> void:
	if sfx_bus >= 0:
		AudioServer.set_bus_volume_db(sfx_bus, linear_to_db(maxf(0.001, GameState.sfx_volume)))
	if ambient_bus >= 0:
		var amb := GameState.ambient_volume * (0.45 if is_indoor else 1.0)
		AudioServer.set_bus_volume_db(ambient_bus, linear_to_db(maxf(0.001, amb)))
	if voice_bus >= 0:
		AudioServer.set_bus_volume_db(voice_bus, linear_to_db(maxf(0.001, GameState.voice_ai_volume)))

func set_indoor(indoor_flag: bool) -> void:
	if is_indoor == indoor_flag:
		return
	is_indoor = indoor_flag
	apply_volumes()

func play_tone(freq: float, duration: float = 0.09, gain: float = 0.16, bus_name: String = "SFX") -> void:
	# Lightweight procedural synthesis fallback when external .wav/.ogg assets aren't present
	var rate := 22050
	var samples := int(rate * duration)
	var data := PackedByteArray()
	data.resize(samples * 2)
	for i in range(samples):
		var t := float(i) / float(rate)
		var env := 1.0 - (float(i) / float(max(1, samples)))
		var val := sin(TAU * freq * t) * gain * env
		var s := clampi(int(val * 32767.0), -32767, 32767)
		data.encode_s16(i * 2, s)
	var wav := AudioStreamWAV.new()
	wav.format = AudioStreamWAV.FORMAT_16_BITS
	wav.mix_rate = rate
	wav.data = data
	var p := _sfx_player if bus_name == "SFX" else _thunder_player
	if p:
		p.stream = wav
		p.play()

func play_footstep(surface: String = "ASPHALT", is_sprinting: bool = false) -> void:
	var freq := 95.0
	if surface == "WOOD":
		freq = 145.0
	elif surface == "METAL":
		freq = 240.0
	elif surface == "GRASS":
		freq = 72.0
	play_tone(freq + randf_range(-8.0, 10.0), 0.06, 0.11 if is_sprinting else 0.07, "SFX")

func play_gunshot(weapon_id: String) -> void:
	var freq := 130.0
	if weapon_id == "SHOTGUN":
		freq = 78.0
	elif weapon_id == "AWM":
		freq = 64.0
	elif weapon_id == "MP5":
		freq = 175.0
	play_tone(freq, 0.10, 0.24, "SFX")

func play_reload() -> void:
	play_tone(320.0, 0.06, 0.10, "SFX")

func play_door_toggle() -> void:
	play_tone(180.0, 0.12, 0.14, "SFX")

func play_thunder() -> void:
	play_tone(48.0, 0.45, 0.22, "Ambient")

func tick_footsteps(delta: float, moving: bool, is_sprinting: bool, surface: String = "ASPHALT") -> void:
	if not moving:
		_step_timer = 0.0
		return
	_step_timer -= delta
	if _step_timer <= 0.0:
		_step_timer = 0.28 if is_sprinting else 0.44
		play_footstep(surface, is_sprinting)
