class_name VirtualJoystick
extends Control
## Tactical translucent virtual joystick working smoothly on BOTH Android touch
## and Windows mouse drag (even with emulate_touch_from_mouse=false).

signal moved(dir: Vector2)

@export var max_radius: float = 56.0
@export var deadzone: float = 0.12

var output: Vector2 = Vector2.ZERO
var _active: bool = false
var _touch_index: int = -1
var _knob_offset: Vector2 = Vector2.ZERO
var _pulse: float = 0.0

func _init() -> void:
	custom_minimum_size = Vector2(156, 156)
	mouse_filter = Control.MOUSE_FILTER_STOP

func _process(delta: float) -> void:
	_pulse += delta
	if not _active and _knob_offset.length() > 0.2:
		_knob_offset = _knob_offset.lerp(Vector2.ZERO, minf(1.0, delta * 14.0))
		queue_redraw()

func _gui_input(event: InputEvent) -> void:
	if event is InputEventScreenTouch:
		if event.pressed and _touch_index == -1:
			_touch_index = event.index
			_active = true
			_update_knob(event.position)
			accept_event()
		elif not event.pressed and event.index == _touch_index:
			_release()
			accept_event()
	elif event is InputEventScreenDrag:
		if _active and event.index == _touch_index:
			_update_knob(event.position)
			accept_event()
	elif event is InputEventMouseButton and event.button_index == MOUSE_BUTTON_LEFT:
		if event.pressed and _touch_index == -1:
			_active = true
			_update_knob(event.position)
			accept_event()
		elif not event.pressed and _active and _touch_index == -1:
			_release()
			accept_event()
	elif event is InputEventMouseMotion:
		if _active and _touch_index == -1:
			_update_knob(event.position)
			accept_event()

func _update_knob(local_pos: Vector2) -> void:
	var center := size * 0.5
	var delta_v := local_pos - center
	var r := minf(max_radius, minf(size.x, size.y) * 0.36)
	if delta_v.length() > r:
		delta_v = delta_v.normalized() * r
	_knob_offset = delta_v
	var norm := delta_v / maxf(1.0, r)
	if norm.length() < deadzone:
		output = Vector2.ZERO
	else:
		output = norm
	moved.emit(output)
	queue_redraw()

func _release() -> void:
	_active = false
	_touch_index = -1
	output = Vector2.ZERO
	moved.emit(Vector2.ZERO)
	queue_redraw()

func _draw() -> void:
	var c := size * 0.5
	var outer_r := minf(size.x, size.y) * 0.44
	var cyan := Color(0.13, 0.85, 0.94)
	var border_a := 0.88 if _active else 0.46

	# Outer dark translucent base
	draw_circle(c, outer_r, Color(0.04, 0.08, 0.09, 0.54))
	draw_arc(c, outer_r, 0.0, TAU, 48, Color(cyan.r, cyan.g, cyan.b, border_a), 2.6, true)
	draw_arc(c, outer_r * 0.62, 0.0, TAU, 36, Color(cyan.r, cyan.g, cyan.b, 0.22), 1.4, true)

	# Directional ticks (N/S/E/W)
	for i in range(4):
		var ang := i * PI * 0.5
		var p1 := c + Vector2(cos(ang), sin(ang)) * (outer_r * 0.72)
		var p2 := c + Vector2(cos(ang), sin(ang)) * (outer_r * 0.90)
		draw_line(p1, p2, Color(cyan.r, cyan.g, cyan.b, 0.55), 2.2, true)

	# Active direction line
	if _knob_offset.length() > 4.0:
		draw_line(c, c + _knob_offset, Color(cyan.r, cyan.g, cyan.b, 0.45), 3.0, true)

	# Thumb knob
	var knob_pos := c + _knob_offset
	var knob_r := outer_r * 0.34
	draw_circle(knob_pos, knob_r + 3.0, Color(cyan.r, cyan.g, cyan.b, 0.26 if _active else 0.14))
	draw_circle(knob_pos, knob_r, Color(0.09, 0.20, 0.22, 0.92))
	draw_arc(knob_pos, knob_r, 0.0, TAU, 32, cyan if _active else Color(0.75, 0.95, 0.98, 0.8), 2.4, true)
	draw_circle(knob_pos, knob_r * 0.38, cyan if _active else Color(0.13, 0.85, 0.94, 0.82))
