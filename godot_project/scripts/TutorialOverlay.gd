class_name TutorialOverlay
extends CanvasLayer
## Free Fire & FIFA-inspired Interactive Tutorial Overlay for Godot 4.3 (Android + Windows).
## Features:
## - True rounded-rect/circle shader spotlight cutout over REAL registered Control nodes
## - Click/touch pass-through via _has_point() so players interact directly with the real button
## - Animated pulsing rings, smart auto-positioned bouncing arrow, and gesture motion cues
## - Real 3D world waypoint marker + live distance meter (on-screen & off-screen clamped)
## - Top 7-stage progress bar + floating instruction card + Skip confirmation + Reward popup

const DIM_SHADER_CODE := """
shader_type canvas_item;

uniform vec2 cutout_center = vec2(640.0, 360.0);
uniform vec2 cutout_half_size = vec2(72.0, 72.0);
uniform vec2 vp_size = vec2(1280.0, 720.0);
uniform float corner_radius = 24.0;
uniform float dim_alpha = 0.68;
uniform vec4 glow_color : source_color = vec4(0.13, 0.90, 0.96, 1.0);
uniform float pulse = 0.0;
uniform float cutout_enabled = 1.0;

float sd_round_box(vec2 p, vec2 b, float r) {
	vec2 q = abs(p) - b + vec2(r);
	return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

void fragment() {
	if (cutout_enabled < 0.5) {
		COLOR = vec4(0.02, 0.05, 0.06, dim_alpha);
	} else {
		vec2 px = UV * vp_size;
		float d = sd_round_box(px - cutout_center, cutout_half_size, corner_radius);
		float mask = smoothstep(-2.0, 4.0, d);
		float ring_w = 5.0 + pulse * 3.0;
		float glow = (1.0 - smoothstep(0.0, ring_w, abs(d))) * (0.72 + 0.28 * pulse);
		float halo = exp(-max(d, 0.0) * 0.075) * (0.28 + 0.14 * pulse);
		vec3 col = mix(vec3(0.02, 0.05, 0.06), glow_color.rgb, clamp(glow + halo, 0.0, 1.0));
		float alpha = clamp(dim_alpha * mask + glow * 0.92 + halo * 0.55, 0.0, 0.95);
		COLOR = vec4(col, alpha);
	}
}
"""

class SpotlightDimMask extends Control:
	var shader_mat: ShaderMaterial
	var cutout_enabled: bool = false
	var passthrough_rect: Rect2 = Rect2()
	var secondary_rect: Rect2 = Rect2()
	var allow_all_input: bool = false

	func _init() -> void:
		set_anchors_preset(Control.PRESET_FULL_RECT)
		mouse_filter = Control.MOUSE_FILTER_STOP
		var sh := Shader.new()
		sh.code = DIM_SHADER_CODE
		shader_mat = ShaderMaterial.new()
		shader_mat.shader = sh
		material = shader_mat

	func _draw() -> void:
		draw_rect(Rect2(Vector2.ZERO, size), Color.WHITE, true)

	func _has_point(point: Vector2) -> bool:
		if allow_all_input:
			return false
		if cutout_enabled and passthrough_rect.has_point(point):
			return false
		if secondary_rect.size.x > 0.0 and secondary_rect.has_point(point):
			return false
		return Rect2(Vector2.ZERO, size).has_point(point)

class ArrowCanvas extends Control:
	var has_target: bool = false
	var target_rect: Rect2 = Rect2()
	var is_circle: bool = true
	var gesture: String = "TAP"
	var accent: Color = Color(0.13, 0.90, 0.96)
	var success_flash: float = 0.0
	var anim_t: float = 0.0
	var world_active: bool = false
	var world_screen_pos: Vector2 = Vector2.ZERO
	var world_offscreen: bool = false
	var world_label: String = ""
	var world_color: Color = Color(0.98, 0.78, 0.16)

	func _init() -> void:
		set_anchors_preset(Control.PRESET_FULL_RECT)
		mouse_filter = Control.MOUSE_FILTER_IGNORE

	func _draw() -> void:
		var draw_col := accent.lerp(Color(0.12, 0.95, 0.56), clampf(success_flash, 0.0, 1.0))

		# 1. Animated spotlight sonar rings & pointing arrow toward the REAL button
		if has_target and target_rect.size.x > 4.0 and target_rect.size.y > 4.0:
			var c := target_rect.get_center()
			var rx := target_rect.size.x * 0.5
			var ry := target_rect.size.y * 0.5
			var base_r := maxf(rx, ry)

			# Sonar expanding ring
			if is_circle:
				for k in range(2):
					var phase := fmod(anim_t * 0.95 + k * 0.5, 1.0)
					var ring_r := base_r + phase * 30.0
					var ring_a := (1.0 - phase) * 0.55
					draw_arc(c, ring_r, 0.0, TAU, 48, Color(draw_col.r, draw_col.g, draw_col.b, ring_a), 2.5, true)
			else:
				var pad := 4.0 + sin(anim_t * 6.0) * 3.0
				var box := target_rect.grow(pad)
				draw_rect(box, Color(draw_col.r, draw_col.g, draw_col.b, 0.85), false, 3.0)

			# Gesture motion hints
			if gesture == "JOYSTICK":
				var orbit_r := minf(rx, ry) * 0.52
				var gp := c + Vector2(cos(anim_t * 3.2), sin(anim_t * 3.2)) * orbit_r
				draw_circle(gp, 12.0, Color(1.0, 1.0, 1.0, 0.35))
				draw_arc(gp, 12.0, 0.0, TAU, 24, Color.WHITE, 2.0, true)
			elif gesture == "SWIPE":
				var sx := c.x + sin(anim_t * 3.6) * minf(90.0, rx * 0.55)
				var sy := c.y
				draw_line(Vector2(c.x - 56.0, sy), Vector2(c.x + 56.0, sy), Color(draw_col.r, draw_col.g, draw_col.b, 0.45), 3.0, true)
				draw_circle(Vector2(sx, sy), 11.0, Color(1.0, 1.0, 1.0, 0.65))
				draw_arc(Vector2(sx, sy), 16.0, 0.0, TAU, 24, draw_col, 2.2, true)
				_draw_chevron(Vector2(c.x - 68.0, sy), Vector2.LEFT, draw_col, 10.0)
				_draw_chevron(Vector2(c.x + 68.0, sy), Vector2.RIGHT, draw_col, 10.0)

			# Smart auto-side animated bouncing arrow (never off-screen!)
			var bounce := sin(anim_t * 6.5) * 9.0
			var arrow_dir := Vector2.DOWN # arrow points DOWN onto target from above by default
			var tip := Vector2(c.x, target_rect.position.y - 12.0 - bounce)
			if target_rect.position.y < 140.0:
				arrow_dir = Vector2.UP # target near top -> arrow sits below pointing UP
				tip = Vector2(c.x, target_rect.end.y + 12.0 + bounce)
			elif target_rect.end.y > size.y - 110.0 and target_rect.position.x > size.x * 0.68:
				arrow_dir = Vector2.RIGHT # bottom-right -> arrow sits left pointing RIGHT
				tip = Vector2(target_rect.position.x - 14.0 - bounce, c.y)
			elif target_rect.end.y > size.y - 110.0 and target_rect.end.x < size.x * 0.32:
				arrow_dir = Vector2.LEFT # bottom-left -> arrow sits right pointing LEFT
				tip = Vector2(target_rect.end.x + 14.0 + bounce, c.y)

			_draw_bouncing_arrow(tip, arrow_dir, draw_col)

			# Checkmark burst when action succeeds!
			if success_flash > 0.05:
				var a := clampf(success_flash, 0.0, 1.0)
				var col_ok := Color(0.10, 0.96, 0.56, a)
				draw_circle(c, 26.0, Color(0.03, 0.16, 0.10, a * 0.88))
				draw_arc(c, 26.0, 0.0, TAU, 32, col_ok, 3.2, true)
				draw_line(c + Vector2(-11, 1), c + Vector2(-3, 10), col_ok, 4.0, true)
				draw_line(c + Vector2(-3, 10), c + Vector2(12, -8), col_ok, 4.0, true)

		# 2. Screen-space 3D World Waypoint Indicator + Distance Badge
		if world_active:
			var wp := world_screen_pos
			var bob := sin(anim_t * 5.2) * 5.0
			draw_circle(wp + Vector2(0, bob), 14.0, Color(0.03, 0.06, 0.07, 0.78))
			draw_arc(wp + Vector2(0, bob), 14.0, 0.0, TAU, 24, world_color, 2.6, true)
			var pts := PackedVector2Array([
				wp + Vector2(0, bob - 8),
				wp + Vector2(7, bob),
				wp + Vector2(0, bob + 8),
				wp + Vector2(-7, bob)
			])
			draw_colored_polygon(pts, world_color)
			if world_offscreen:
				var dir_c := (wp - size * 0.5).normalized()
				_draw_chevron(wp + dir_c * 21.0, dir_c, world_color, 8.0)

	func _draw_chevron(pos: Vector2, dir: Vector2, col: Color, sz: float) -> void:
		var perp := Vector2(-dir.y, dir.x)
		var back := pos - dir * sz
		draw_line(back + perp * sz * 0.75, pos, col, 3.0, true)
		draw_line(back - perp * sz * 0.75, pos, col, 3.0, true)

	func _draw_bouncing_arrow(tip: Vector2, dir: Vector2, col: Color) -> void:
		var perp := Vector2(-dir.y, dir.x)
		var head_base := tip - dir * 24.0
		var tail_end := tip - dir * 48.0
		var pts := PackedVector2Array([
			tip,
			head_base + perp * 16.0,
			head_base + perp * 6.0,
			tail_end + perp * 6.0,
			tail_end - perp * 6.0,
			head_base - perp * 6.0,
			head_base - perp * 16.0
		])
		# Dark outline shadow for contrast on bright skies
		var shadow_pts := PackedVector2Array()
		for p in pts:
			shadow_pts.append(p + Vector2(0, 2))
		draw_colored_polygon(shadow_pts, Color(0, 0, 0, 0.55))
		draw_colored_polygon(pts, col)
		var outline: PackedVector2Array = pts.duplicate()
		outline.append(tip)
		draw_polyline(outline, Color.WHITE, 1.8, true)

var targets: Dictionary = {}
var dim_mask: SpotlightDimMask
var arrow_canvas: ArrowCanvas
var world_badge: Label

var header_panel: PanelContainer
var stage_label: Label
var step_counter_label: Label
var progress_bar: ProgressBar
var stage_dots: Array = []

var card_panel: PanelContainer
var card_stage_chip: Label
var card_title: Label
var card_body: Label
var card_status: Label
var card_next_btn: Button
var card_skip_btn: Button
var card_ai_btn: Button

var skip_confirm_panel: PanelContainer
var reward_panel: PanelContainer
var reward_title: Label
var reward_body: Label
var reward_ok_btn: Button

var _anim_t: float = 0.0
var _success_flash: float = 0.0
var _current_step: Dictionary = {}
var _current_index: int = 0
var _current_total: int = 1
var _current_ready: bool = false
var _camera_ref: Camera3D = null
var _player_ref: Node3D = null
var _world_target_active: bool = false
var _world_target_pos: Vector3 = Vector3.ZERO
var _world_target_color: Color = Color(0.98, 0.78, 0.16)
var _world_target_label_ar: String = ""
var _world_target_label_en: String = ""
var _on_ai_guide_cb: Callable = Callable()

func _ready() -> void:
	layer = 50
	dim_mask = SpotlightDimMask.new()
	add_child(dim_mask)

	arrow_canvas = ArrowCanvas.new()
	add_child(arrow_canvas)

	world_badge = Label.new()
	world_badge.visible = false
	world_badge.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	world_badge.add_theme_font_size_override("font_size", 14)
	world_badge.add_theme_color_override("font_color", Color.WHITE)
	world_badge.add_theme_color_override("font_outline_color", Color(0, 0, 0, 0.9))
	world_badge.add_theme_constant_override("outline_size", 4)
	add_child(world_badge)

	_build_header_bar()
	_build_instruction_card()
	_build_skip_confirm()
	_build_reward_popup()

	TutorialManager.step_changed.connect(_on_step_changed)
	TutorialManager.action_completed.connect(_on_action_completed)
	TutorialManager.tutorial_visibility_changed.connect(_on_visibility_changed)
	TutorialManager.tutorial_finished.connect(_on_tutorial_finished)

	if TutorialManager.active:
		_on_visibility_changed(true)
		_on_step_changed(TutorialManager.current_step(), TutorialManager.current_index, TutorialManager.STEPS.size(), TutorialManager.step_ready)
	else:
		_on_visibility_changed(false)

func setup_refs(cam: Camera3D, player: Node3D, ai_guide_cb: Callable) -> void:
	_camera_ref = cam
	_player_ref = player
	_on_ai_guide_cb = ai_guide_cb

func register_target(id: String, ctrl: Control) -> void:
	if ctrl != null:
		targets[id] = ctrl

func unregister_target(id: String) -> void:
	targets.erase(id)

func set_world_target(active_flag: bool, pos: Vector3, label_ar: String, label_en: String, col: Color) -> void:
	_world_target_active = active_flag
	_world_target_pos = pos
	_world_target_label_ar = label_ar
	_world_target_label_en = label_en
	_world_target_color = col

func refresh_language() -> void:
	if TutorialManager.active:
		_on_step_changed(_current_step, _current_index, _current_total, _current_ready)

func _build_style(bg: Color, border: Color, radius: int = 14, pad: int = 12) -> StyleBoxFlat:
	var s := StyleBoxFlat.new()
	s.bg_color = bg
	s.border_color = border
	s.set_border_width_all(2)
	s.set_corner_radius_all(radius)
	s.set_content_margin_all(pad)
	return s

func _build_header_bar() -> void:
	header_panel = PanelContainer.new()
	header_panel.add_theme_stylebox_override("panel", _build_style(Color(0.04, 0.09, 0.10, 0.90), Color(0.13, 0.88, 0.95, 0.80), 12, 8))
	header_panel.custom_minimum_size = Vector2(460, 56)

	var vb := VBoxContainer.new()
	vb.add_theme_constant_override("separation", 4)

	var top := HBoxContainer.new()
	top.add_theme_constant_override("separation", 8)
	stage_label = Label.new()
	stage_label.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	stage_label.text_direction = Control.TEXT_DIRECTION_AUTO
	stage_label.add_theme_font_size_override("font_size", 14)
	stage_label.add_theme_color_override("font_color", Color(0.18, 0.94, 0.96))

	step_counter_label = Label.new()
	step_counter_label.add_theme_font_size_override("font_size", 13)
	step_counter_label.add_theme_color_override("font_color", Color(0.88, 0.95, 0.95))

	var top_skip := Button.new()
	top_skip.text = "تخطي"
	top_skip.custom_minimum_size = Vector2(68, 26)
	top_skip.pressed.connect(func(): skip_confirm_panel.visible = true)

	top.add_child(stage_label)
	top.add_child(step_counter_label)
	top.add_child(top_skip)

	var dots_row := HBoxContainer.new()
	dots_row.add_theme_constant_override("separation", 4)
	stage_dots.clear()
	for i in range(TutorialManager.STAGES.size()):
		var seg := ColorRect.new()
		seg.custom_minimum_size = Vector2(0, 5)
		seg.size_flags_horizontal = Control.SIZE_EXPAND_FILL
		seg.color = Color(0.20, 0.28, 0.30, 0.85)
		dots_row.add_child(seg)
		stage_dots.append(seg)

	progress_bar = ProgressBar.new()
	progress_bar.max_value = 100
	progress_bar.show_percentage = false
	progress_bar.custom_minimum_size = Vector2(0, 6)

	vb.add_child(top)
	vb.add_child(dots_row)
	vb.add_child(progress_bar)
	header_panel.add_child(vb)
	add_child(header_panel)

func _build_instruction_card() -> void:
	card_panel = PanelContainer.new()
	card_panel.add_theme_stylebox_override("panel", _build_style(Color(0.05, 0.10, 0.11, 0.95), Color(0.13, 0.90, 0.96, 0.92), 14, 12))
	card_panel.custom_minimum_size = Vector2(360, 146)

	var vb := VBoxContainer.new()
	vb.add_theme_constant_override("separation", 6)

	var hdr := HBoxContainer.new()
	card_stage_chip = Label.new()
	card_stage_chip.add_theme_font_size_override("font_size", 12)
	card_stage_chip.add_theme_color_override("font_color", Color(0.98, 0.78, 0.18))
	card_stage_chip.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	card_stage_chip.text_direction = Control.TEXT_DIRECTION_AUTO

	card_status = Label.new()
	card_status.add_theme_font_size_override("font_size", 12)
	card_status.text_direction = Control.TEXT_DIRECTION_AUTO
	hdr.add_child(card_stage_chip)
	hdr.add_child(card_status)

	card_title = Label.new()
	card_title.add_theme_font_size_override("font_size", 18)
	card_title.add_theme_color_override("font_color", Color.WHITE)
	card_title.text_direction = Control.TEXT_DIRECTION_AUTO

	card_body = Label.new()
	card_body.autowrap_mode = TextServer.AUTOWRAP_WORD
	card_body.add_theme_font_size_override("font_size", 14)
	card_body.add_theme_color_override("font_color", Color(0.84, 0.93, 0.94))
	card_body.text_direction = Control.TEXT_DIRECTION_AUTO
	card_body.custom_minimum_size = Vector2(330, 0)

	var btn_row := HBoxContainer.new()
	btn_row.add_theme_constant_override("separation", 8)

	card_skip_btn = Button.new()
	card_skip_btn.text = "تخطي"
	card_skip_btn.pressed.connect(func(): skip_confirm_panel.visible = true)

	card_ai_btn = Button.new()
	card_ai_btn.text = "المرشد الذكي"
	card_ai_btn.pressed.connect(func():
		if _on_ai_guide_cb.is_valid():
			_on_ai_guide_cb.call()
	)

	card_next_btn = Button.new()
	card_next_btn.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	card_next_btn.text = "التالي"
	card_next_btn.pressed.connect(TutorialManager.next_step)

	btn_row.add_child(card_skip_btn)
	btn_row.add_child(card_ai_btn)
	btn_row.add_child(card_next_btn)

	vb.add_child(hdr)
	vb.add_child(card_title)
	vb.add_child(card_body)
	vb.add_child(btn_row)
	card_panel.add_child(vb)
	add_child(card_panel)

func _build_skip_confirm() -> void:
	skip_confirm_panel = PanelContainer.new()
	skip_confirm_panel.visible = false
	skip_confirm_panel.add_theme_stylebox_override("panel", _build_style(Color(0.08, 0.08, 0.10, 0.97), Color(0.96, 0.62, 0.10, 0.92), 14, 16))
	skip_confirm_panel.custom_minimum_size = Vector2(380, 140)
	var vb := VBoxContainer.new()
	vb.add_theme_constant_override("separation", 10)
	var t := Label.new()
	t.text = "تخطي التدريب؟ / Skip Tutorial?"
	t.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	t.add_theme_font_size_override("font_size", 17)
	t.add_theme_color_override("font_color", Color(0.98, 0.78, 0.18))
	var d := Label.new()
	d.autowrap_mode = TextServer.AUTOWRAP_WORD
	d.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	d.text = "يمكنك إعادة التدريب لاحقاً من الإعدادات أو القائمة الرئيسية دون الحصول على المكافأة."
	d.text_direction = Control.TEXT_DIRECTION_AUTO
	var hb := HBoxContainer.new()
	hb.add_theme_constant_override("separation", 10)
	var cancel_b := Button.new()
	cancel_b.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	cancel_b.text = "متابعة التدريب"
	cancel_b.pressed.connect(func(): skip_confirm_panel.visible = false)
	var confirm_b := Button.new()
	confirm_b.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	confirm_b.text = "نعم، تخطي"
	confirm_b.pressed.connect(func():
		skip_confirm_panel.visible = false
		TutorialManager.skip_tutorial()
	)
	hb.add_child(cancel_b)
	hb.add_child(confirm_b)
	vb.add_child(t)
	vb.add_child(d)
	vb.add_child(hb)
	skip_confirm_panel.add_child(vb)
	add_child(skip_confirm_panel)

func _build_reward_popup() -> void:
	reward_panel = PanelContainer.new()
	reward_panel.visible = false
	reward_panel.add_theme_stylebox_override("panel", _build_style(Color(0.05, 0.12, 0.10, 0.98), Color(0.98, 0.78, 0.18, 0.96), 18, 22))
	reward_panel.custom_minimum_size = Vector2(420, 210)
	var vb := VBoxContainer.new()
	vb.add_theme_constant_override("separation", 12)
	vb.alignment = BoxContainer.ALIGNMENT_CENTER

	reward_title = Label.new()
	reward_title.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	reward_title.add_theme_font_size_override("font_size", 22)
	reward_title.add_theme_color_override("font_color", Color(0.99, 0.84, 0.24))
	reward_title.text_direction = Control.TEXT_DIRECTION_AUTO

	reward_body = Label.new()
	reward_body.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	reward_body.autowrap_mode = TextServer.AUTOWRAP_WORD
	reward_body.add_theme_font_size_override("font_size", 16)
	reward_body.add_theme_color_override("font_color", Color.WHITE)
	reward_body.text_direction = Control.TEXT_DIRECTION_AUTO

	reward_ok_btn = Button.new()
	reward_ok_btn.text = "ابدأ اللعب! / Play Now"
	reward_ok_btn.custom_minimum_size = Vector2(200, 44)
	reward_ok_btn.pressed.connect(func(): reward_panel.visible = false)

	vb.add_child(reward_title)
	vb.add_child(reward_body)
	vb.add_child(reward_ok_btn)
	reward_panel.add_child(vb)
	add_child(reward_panel)

func _on_visibility_changed(vis: bool) -> void:
	dim_mask.visible = vis
	arrow_canvas.visible = vis
	header_panel.visible = vis
	card_panel.visible = vis
	if not vis:
		world_badge.visible = false
		skip_confirm_panel.visible = false

func _on_action_completed(_step: Dictionary, _idx: int) -> void:
	_success_flash = 1.0

func _on_step_changed(step: Dictionary, idx: int, total: int, ready: bool) -> void:
	_current_step = step
	_current_index = idx
	_current_total = max(1, total)
	_current_ready = ready
	var is_ar := GameState.language == "AR"
	var st_info := TutorialManager.current_stage_info()
	var st_id := int(st_info["id"])

	stage_label.text = ("المرحلة %d/%d • %s" % [st_id, TutorialManager.STAGES.size(), st_info["ar"]]) if is_ar else ("Stage %d/%d • %s" % [st_id, TutorialManager.STAGES.size(), st_info["en"]])
	step_counter_label.text = "%d / %d" % [idx + 1, total]
	progress_bar.value = (float(idx + (1 if ready else 0)) / float(_current_total)) * 100.0

	for i in range(stage_dots.size()):
		var seg: ColorRect = stage_dots[i]
		if i + 1 < st_id:
			seg.color = Color(0.10, 0.88, 0.56)
		elif i + 1 == st_id:
			seg.color = Color(0.13, 0.90, 0.96)
		else:
			seg.color = Color(0.20, 0.28, 0.30, 0.78)

	card_stage_chip.text = ("⚡ %s" % st_info["ar"]) if is_ar else ("⚡ %s" % st_info["en"])
	card_title.text = str(step.get("title_ar" if is_ar else "title_en", ""))
	card_body.text = str(step.get("desc_ar" if is_ar else "desc_en", ""))

	if str(step.get("action", "")) == "CONFIRM":
		card_status.text = "جاهز للبدء" if is_ar else "Ready"
		card_status.add_theme_color_override("font_color", Color(0.18, 0.94, 0.96))
		card_next_btn.text = "ابدأ التدريب" if is_ar else "Start Training"
		card_next_btn.disabled = false
	elif ready:
		card_status.text = "✓ أحسنت!" if is_ar else "✓ Great!"
		card_status.add_theme_color_override("font_color", Color(0.12, 0.96, 0.56))
		card_next_btn.text = "التالي" if is_ar else "Next"
		card_next_btn.disabled = false
	else:
		card_status.text = "● نفّذ الحركة" if is_ar else "● Action required"
		card_status.add_theme_color_override("font_color", Color(0.98, 0.76, 0.18))
		card_next_btn.text = "بانتظار التنفيذ" if is_ar else "Waiting..."
		card_next_btn.disabled = true

	card_skip_btn.text = "تخطي" if is_ar else "Skip"
	card_ai_btn.text = "المرشد الذكي" if is_ar else "AI Guide"

func _on_tutorial_finished(granted: bool, _is_replay: bool) -> void:
	var is_ar := GameState.language == "AR"
	if granted:
		reward_title.text = "🏆 اكتمل التدريب الاحترافي!" if is_ar else "🏆 Training Complete!"
		reward_body.text = ("حصلت على مكافأة التدريب لمرة واحدة:\n+$%d كاش  •  +%d جواهر\nيمكنك إعادة التدريب لاحقاً من الإعدادات دون مكافأة مكررة." % [
			TutorialManager.REWARD_CASH, TutorialManager.REWARD_GEMS
		]) if is_ar else ("One-time training reward granted:\n+$%d Cash  •  +%d Gems\nYou can replay anytime from Settings without extra rewards." % [
			TutorialManager.REWARD_CASH, TutorialManager.REWARD_GEMS
		])
	else:
		reward_title.text = "✓ تمت إعادة التدريب" if is_ar else "✓ Training Replayed"
		reward_body.text = "أحسنت! تم استعراض جميع المهارات بنجاح.\n(المكافأة تُمنح مرة واحدة فقط وقد تم استلامها مسبقاً)." if is_ar else "Great job reviewing all skills!\n(The completion reward is strictly one-time only.)"
	reward_ok_btn.text = "ابدأ اللعب!" if is_ar else "Play Now!"
	reward_panel.visible = true

func _resolve_target_control() -> Control:
	var tid := str(_current_step.get("target", ""))
	if not tid.is_empty() and targets.has(tid):
		var c: Control = targets[tid]
		if is_instance_valid(c) and c.is_visible_in_tree() and c.size.x > 4.0 and c.size.y > 4.0:
			return c
	var fid := str(_current_step.get("fallback", ""))
	if not fid.is_empty() and targets.has(fid):
		var fc: Control = targets[fid]
		if is_instance_valid(fc) and fc.is_visible_in_tree() and fc.size.x > 4.0 and fc.size.y > 4.0:
			return fc
	return null

func _process(delta: float) -> void:
	_anim_t += delta
	if _success_flash > 0.0:
		_success_flash = maxf(0.0, _success_flash - delta * 1.9)

	var vp := get_viewport().get_visible_rect().size
	if reward_panel.visible:
		reward_panel.position = (vp - reward_panel.size) * 0.5
	if skip_confirm_panel.visible:
		skip_confirm_panel.position = (vp - skip_confirm_panel.size) * 0.5

	if not TutorialManager.active:
		return

	# Header pinned cleanly at top-center
	header_panel.position = Vector2((vp.x - header_panel.size.x) * 0.5, 10.0)

	# Locate REAL UI Control dynamically every frame
	var target_ctrl := _resolve_target_control()
	var pulse := 0.5 + 0.5 * sin(_anim_t * 5.2)
	var is_light := bool(_current_step.get("light_dim", false))
	var action_name := str(_current_step.get("action", ""))
	var is_circle := (str(_current_step.get("shape", "CIRCLE")) == "CIRCLE")

	dim_mask.shader_mat.set_shader_parameter("vp_size", vp)
	dim_mask.shader_mat.set_shader_parameter("pulse", pulse)
	dim_mask.shader_mat.set_shader_parameter("dim_alpha", 0.36 if is_light else 0.66)
	dim_mask.allow_all_input = (action_name == "CONFIRM")

	# Allow right-half camera drag during aiming/firing/combat
	if action_name in ["AIM", "FIRE", "KILL"] and targets.has("hud_look_area"):
		var lc: Control = targets["hud_look_area"]
		if is_instance_valid(lc) and lc.is_visible_in_tree():
			dim_mask.secondary_rect = lc.get_global_rect()
		else:
			dim_mask.secondary_rect = Rect2()
	else:
		dim_mask.secondary_rect = Rect2()

	var target_rect := Rect2()
	if target_ctrl != null:
		target_rect = target_ctrl.get_global_rect().grow(8.0)
		var half := target_rect.size * 0.5
		if is_circle:
			var rad := maxf(half.x, half.y)
			half = Vector2(rad, rad)
			target_rect = Rect2(target_ctrl.get_global_rect().get_center() - half, half * 2.0)
		var cr := minf(half.x, half.y) if is_circle else 14.0
		dim_mask.cutout_enabled = true
		dim_mask.passthrough_rect = target_rect.grow(10.0)
		dim_mask.shader_mat.set_shader_parameter("cutout_enabled", 1.0)
		dim_mask.shader_mat.set_shader_parameter("cutout_center", target_rect.get_center())
		dim_mask.shader_mat.set_shader_parameter("cutout_half_size", half)
		dim_mask.shader_mat.set_shader_parameter("corner_radius", cr)
		var glow := Color(0.10, 0.96, 0.56, 1.0) if _success_flash > 0.1 else Color(0.13, 0.90, 0.96, 1.0)
		dim_mask.shader_mat.set_shader_parameter("glow_color", glow)

		arrow_canvas.has_target = true
		arrow_canvas.target_rect = target_rect
		arrow_canvas.is_circle = is_circle
		arrow_canvas.gesture = str(_current_step.get("gesture", "TAP"))
		arrow_canvas.success_flash = _success_flash
		arrow_canvas.anim_t = _anim_t
	else:
		dim_mask.cutout_enabled = false
		dim_mask.passthrough_rect = Rect2()
		dim_mask.shader_mat.set_shader_parameter("cutout_enabled", 0.0)
		arrow_canvas.has_target = false
		arrow_canvas.anim_t = _anim_t

	# Smart card placement: NEVER cover the spotlighted target or header!
	var card_sz := card_panel.size
	var pos := Vector2((vp.x - card_sz.x) * 0.5, vp.y - card_sz.y - 24.0)
	if target_rect.size.x > 0.0:
		var tc := target_rect.get_center()
		if tc.y > vp.y * 0.55:
			# Target is low (joystick/fire/weapons) -> put card safely in upper-middle opposite X side
			var px := 28.0 if tc.x > vp.x * 0.5 else (vp.x - card_sz.x - 28.0)
			pos = Vector2(px, 108.0)
		elif tc.y < vp.y * 0.35:
			# Target is near top -> put card comfortably below top bar or bottom-center
			pos = Vector2((vp.x - card_sz.x) * 0.5, clampf(target_rect.end.y + 72.0, 130.0, vp.y - card_sz.y - 165.0))
		else:
			# Target is in middle (modal/look area) -> dock card opposite X side near bottom
			var px := 24.0 if tc.x > vp.x * 0.5 else (vp.x - card_sz.x - 24.0)
			pos = Vector2(px, clampf(vp.y - card_sz.y - 24.0, 96.0, vp.y - card_sz.y - 18.0))
	card_panel.position = Vector2(clampf(pos.x, 14.0, vp.x - card_sz.x - 14.0), clampf(pos.y, 82.0, vp.y - card_sz.y - 14.0))

	# 3D world waypoint projection + live distance meter
	if _world_target_active and is_instance_valid(_camera_ref) and is_instance_valid(_player_ref):
		var p_world := _world_target_pos + Vector3(0, 2.35, 0)
		var dist_m := int(round(_player_ref.global_position.distance_to(_world_target_pos)))
		var behind := _camera_ref.is_position_behind(p_world)
		var sp := _camera_ref.unproject_position(p_world)
		if behind:
			sp = vp - sp
		var pad := Vector2(46.0, 96.0)
		var offscreen := behind or sp.x < pad.x or sp.x > vp.x - pad.x or sp.y < pad.y or sp.y > vp.y - 46.0
		sp.x = clampf(sp.x, pad.x, vp.x - pad.x)
		sp.y = clampf(sp.y, pad.y, vp.y - 48.0)

		arrow_canvas.world_active = true
		arrow_canvas.world_screen_pos = sp
		arrow_canvas.world_offscreen = offscreen
		arrow_canvas.world_color = _world_target_color

		var is_ar := GameState.language == "AR"
		world_badge.visible = true
		world_badge.text = ("%s (%dم)" % [_world_target_label_ar, dist_m]) if is_ar else ("%s (%dm)" % [_world_target_label_en, dist_m])
		world_badge.position = Vector2(clampf(sp.x - 65.0, 10.0, vp.x - 140.0), clampf(sp.y - 42.0, 76.0, vp.y - 30.0))
	else:
		arrow_canvas.world_active = false
		world_badge.visible = false

	arrow_canvas.queue_redraw()
