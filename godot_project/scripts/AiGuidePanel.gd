class_name AiGuidePanel
extends PanelContainer
## Standalone responsive AI Guide UI panel for Godot 4.3 with animated character expressions,
## live GameState telemetry bar, quick topic chips, text chat, native TTS voice output,
## explicit Open/Close buttons, and saved preferences in user://ai_guide_prefs.json.

class CharacterCanvas extends Control:
	var mood: String = "IDLE"
	var is_speaking: bool = false
	var t: float = 0.0

	func _init() -> void:
		custom_minimum_size = Vector2(54, 54)

	func _process(delta: float) -> void:
		t += delta
		queue_redraw()

	func _draw() -> void:
		var c := size * 0.5
		var bob := sin(t * 2.8) * 2.0
		c.y += bob
		var r := minf(size.x, size.y) * 0.42
		var accent := Color(0.13, 0.83, 0.93) # SignalCyan
		if mood == "ALERT":
			accent = Color(0.94, 0.27, 0.27)
		elif mood == "HAPPY":
			accent = Color(0.06, 0.73, 0.51)
		elif mood == "TIP":
			accent = Color(0.96, 0.62, 0.04)

		# Halo ring + orbiting dot
		draw_arc(c, r * 1.05, 0.0, TAU, 32, Color(accent.r, accent.g, accent.b, 0.65), 2.0)
		var dot := c + Vector2(cos(t * 1.4), sin(t * 1.4)) * r * 1.05
		draw_circle(dot, 2.8, accent)

		# Helmet + dark visor
		var rect := Rect2(c - Vector2(r * 0.74, r * 0.62), Vector2(r * 1.48, r * 1.24))
		draw_rect(rect, Color(0.08, 0.14, 0.13), true)
		draw_rect(rect, accent, false, 1.8)
		var visor := Rect2(c - Vector2(r * 0.56, r * 0.34), Vector2(r * 1.12, r * 0.72))
		draw_rect(visor, Color(0.03, 0.07, 0.06), true)

		# Blinking eyes
		var blinking := fmod(t, 3.6) > 3.42 and mood != "ALERT"
		var ey := c.y - r * 0.08
		if blinking:
			draw_line(Vector2(c.x - r * 0.34, ey), Vector2(c.x - r * 0.14, ey), accent, 2.0)
			draw_line(Vector2(c.x + r * 0.14, ey), Vector2(c.x + r * 0.34, ey), accent, 2.0)
		else:
			draw_circle(Vector2(c.x - r * 0.24, ey), r * 0.11, accent)
			draw_circle(Vector2(c.x + r * 0.24, ey), r * 0.11, accent)

		# Animated mouth / speaking equalizer
		var my := c.y + r * 0.18
		if is_speaking:
			for i in range(5):
				var bx := c.x + (i - 2) * r * 0.16
				var bh := (0.3 + 0.7 * absf(sin(t * 11.0 + i * 0.9))) * r * 0.22
				draw_line(Vector2(bx, my - bh * 0.5), Vector2(bx, my + bh * 0.5), accent, 2.2)
		elif mood == "HAPPY":
			draw_arc(Vector2(c.x, my - 2.0), r * 0.20, 0.2, PI - 0.2, 16, accent, 2.0)
		elif mood == "ALERT":
			draw_arc(Vector2(c.x, my + 4.0), r * 0.18, PI + 0.2, TAU - 0.2, 16, accent, 2.0)
		else:
			draw_line(Vector2(c.x - r * 0.16, my), Vector2(c.x + r * 0.16, my), accent, 2.0)

var prefs: Dictionary = {}
var avatar: CharacterCanvas
var title_lbl: Label
var status_lbl: Label
var telemetry_lbl: Label
var log_box: VBoxContainer
var input_edit: LineEdit
var lang_btn: Button
var voice_btn: Button
var speak_timer: float = 0.0
var mag_ammo_provider: Callable

func _init(ammo_cb: Callable = Callable()) -> void:
	mag_ammo_provider = ammo_cb
	prefs = AiGuideEngine.load_prefs()
	visible = false
	custom_minimum_size = Vector2(460, 310)
	var style := StyleBoxFlat.new()
	style.bg_color = Color(0.06, 0.10, 0.09, 0.96)
	style.border_color = Color(0.13, 0.83, 0.93, 0.85)
	style.set_border_width_all(2)
	style.set_corner_radius_all(12)
	style.set_content_margin_all(10)
	add_theme_stylebox_override("panel", style)
	_build_ui()

func _build_ui() -> void:
	var root := VBoxContainer.new()
	root.add_theme_constant_override("separation", 6)

	# Header
	var hdr := HBoxContainer.new()
	hdr.add_theme_constant_override("separation", 8)
	avatar = CharacterCanvas.new()
	hdr.add_child(avatar)
	var tbox := VBoxContainer.new()
	tbox.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	title_lbl = Label.new()
	title_lbl.text = "Tactical AI Guide / المرشد الذكي"
	status_lbl = Label.new()
	status_lbl.text = "Offline • Live-Synced"
	tbox.add_child(title_lbl)
	tbox.add_child(status_lbl)
	hdr.add_child(tbox)

	lang_btn = Button.new()
	lang_btn.text = str(prefs["lang_mode"])
	lang_btn.pressed.connect(_cycle_lang)
	hdr.add_child(lang_btn)

	voice_btn = Button.new()
	voice_btn.text = "TTS ON" if bool(prefs["voice_enabled"]) else "TTS OFF"
	voice_btn.pressed.connect(_toggle_voice)
	hdr.add_child(voice_btn)

	var close_btn := Button.new()
	close_btn.text = "X"
	close_btn.pressed.connect(close_panel)
	hdr.add_child(close_btn)
	root.add_child(hdr)

	# Live telemetry bar
	telemetry_lbl = Label.new()
	telemetry_lbl.autowrap_mode = TextServer.AUTOWRAP_WORD
	root.add_child(telemetry_lbl)

	# Quick contextual buttons
	var chips := HBoxContainer.new()
	chips.add_theme_constant_override("separation", 4)
	for pair in [["Status", "وضعي الحالي"], ["Weapons", "سلاحي والذخيرة"], ["Zombies", "الزومبي"], ["Bag", "الحقيبة"], ["Shop", "المتجر"], ["Stage", "خطة المرحلة"]]:
		var b := Button.new()
		b.text = pair[0]
		var q_ar: String = pair[1]
		var q_en: String = pair[0]
		b.pressed.connect(func():
			var is_ar := _ui_is_ar()
			_submit_query(q_ar if is_ar else q_en)
		)
		chips.add_child(b)
	root.add_child(chips)

	# Chat scroll history
	var scroll := ScrollContainer.new()
	scroll.custom_minimum_size = Vector2(0, 140)
	scroll.size_flags_vertical = Control.SIZE_EXPAND_FILL
	log_box = VBoxContainer.new()
	log_box.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	scroll.add_child(log_box)
	root.add_child(scroll)

	# Input row
	var irow := HBoxContainer.new()
	irow.add_theme_constant_override("separation", 6)
	input_edit = LineEdit.new()
	input_edit.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	input_edit.placeholder_text = "Type question / اكتب سؤالك..."
	input_edit.text_submitted.connect(func(txt): _submit_query(txt))
	var send_btn := Button.new()
	send_btn.text = "Send / إرسال"
	send_btn.pressed.connect(func(): _submit_query(input_edit.text))
	var stop_btn := Button.new()
	stop_btn.text = "Stop"
	stop_btn.pressed.connect(func():
		DisplayServer.tts_stop()
		speak_timer = 0.0
		avatar.is_speaking = false
	)
	irow.add_child(input_edit)
	irow.add_child(stop_btn)
	irow.add_child(send_btn)
	root.add_child(irow)

	add_child(root)

func toggle_panel() -> void:
	if visible:
		close_panel()
	else:
		open_panel()

func open_panel() -> void:
	visible = true
	_refresh_telemetry()
	if log_box.get_child_count() == 0:
		var ctx := _current_ctx()
		var w := AiGuideEngine.welcome_reply(ctx, _ui_is_ar())
		avatar.mood = str(w["mood"])
		_append_msg(false, str(w["text"]))

var _smart_voice: SmartVoiceAI = null

func attach_smart_voice(sv: SmartVoiceAI) -> void:
	_smart_voice = sv
	if _smart_voice:
		_smart_voice.reply_ready.connect(func(text: String, lang: String, source: String, mood: String):
			avatar.mood = mood
			avatar.is_speaking = true
			speak_timer = clampf(float(text.length()) * 0.05, 1.5, 9.0)
			if status_lbl:
				status_lbl.text = "%s • %s" % ["ONLINE AI" if source == "ONLINE_AI" else "OFFLINE", lang]
			_append_msg(false, "[%s] %s" % [lang, text])
		)
		_smart_voice.status_changed.connect(func(online: bool, lang: String):
			if status_lbl:
				status_lbl.text = "%s • %s" % ["ONLINE AI" if online else "OFFLINE", lang]
		)

func close_panel() -> void:
	if _smart_voice:
		_smart_voice.stop_voice()
	else:
		DisplayServer.tts_stop()
	speak_timer = 0.0
	if avatar:
		avatar.is_speaking = false
	visible = false

func _ui_is_ar() -> bool:
	return AiGuideEngine.resolve_is_ar("", str(prefs["lang_mode"]), GameState.language == "AR")

func _current_ctx() -> Dictionary:
	var mag := 12
	if mag_ammo_provider.is_valid():
		mag = int(mag_ammo_provider.call())
	return AiGuideEngine.build_context(mag)

func _refresh_telemetry() -> void:
	var ctx := _current_ctx()
	telemetry_lbl.text = "STG %d | HP %d/%d | %s %d/%d | $%d | Gems %d | Bag T%d" % [
		ctx["stage"], ctx["hp"], ctx["max_hp"], ctx["weapon_en"], ctx["mag_ammo"], ctx["reserve_ammo"], ctx["cash"], ctx["gems"], ctx["bag_tier"]
	]

func _submit_query(raw: String) -> void:
	var q := raw.strip_edges()
	if q.is_empty():
		return
	input_edit.text = ""
	var mag := 12
	if mag_ammo_provider.is_valid():
		mag = int(mag_ammo_provider.call())
	_refresh_telemetry()
	_append_msg(true, q)
	if _smart_voice:
		_smart_voice.ask(q, mag, bool(prefs.get("voice_enabled", true)))
		return
	var ctx := _current_ctx()
	var is_ar := AiGuideEngine.resolve_is_ar(q, str(prefs["lang_mode"]), GameState.language == "AR")
	var reply := AiGuideEngine.answer_with_context(q, ctx, is_ar)
	var text := str(reply["text"])
	avatar.mood = str(reply["mood"])
	_append_msg(false, text)
	if bool(prefs["voice_enabled"]):
		if AiGuideEngine.speak_tts(text, is_ar, float(prefs["speech_rate"])):
			avatar.is_speaking = true
			speak_timer = clampf(text.length() * 0.055, 1.5, 9.0)

func _append_msg(is_user: bool, text: String) -> void:
	var lbl := Label.new()
	lbl.autowrap_mode = TextServer.AUTOWRAP_WORD
	lbl.text_direction = Control.TEXT_DIRECTION_AUTO
	lbl.text = ("You: " if is_user else "AI: ") + text
	lbl.modulate = Color(0.75, 0.98, 0.85) if is_user else Color(1, 1, 1)
	log_box.add_child(lbl)
	if log_box.get_child_count() > 24:
		log_box.get_child(0).queue_free()

func _cycle_lang() -> void:
	var cur := str(prefs["lang_mode"])
	prefs["lang_mode"] = "AR" if cur == "AUTO" else ("FR" if cur == "AR" else ("EN" if cur == "FR" else "AUTO"))
	lang_btn.text = str(prefs["lang_mode"])
	AiGuideEngine.save_prefs(prefs)

func _toggle_voice() -> void:
	prefs["voice_enabled"] = not bool(prefs["voice_enabled"])
	GameState.voice_ai_enabled = bool(prefs["voice_enabled"])
	GameState.save_game()
	voice_btn.text = "TTS ON" if bool(prefs["voice_enabled"]) else "TTS OFF"
	if not bool(prefs["voice_enabled"]):
		if _smart_voice:
			_smart_voice.stop_voice()
		else:
			DisplayServer.tts_stop()
		speak_timer = 0.0
		avatar.is_speaking = false
	AiGuideEngine.save_prefs(prefs)

func _process(delta: float) -> void:
	if visible:
		if speak_timer > 0.0:
			speak_timer -= delta
			if speak_timer <= 0.0:
				avatar.is_speaking = false
