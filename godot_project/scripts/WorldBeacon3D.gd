class_name WorldBeacon3D
extends Node3D
## Glowing 3D world indicator (rotating ground ring + vertical light beam + bobbing arrow)
## used during tutorial navigation to mark real 3D crates and zombies.

var ring_mesh: MeshInstance3D
var beam_mesh: MeshInstance3D
var arrow_mesh: MeshInstance3D
var _ring_mat: StandardMaterial3D
var _beam_mat: StandardMaterial3D
var _arrow_mat: StandardMaterial3D
var _t: float = 0.0
var _hover_height: float = 2.4

func _ready() -> void:
	_ring_mat = StandardMaterial3D.new()
	_ring_mat.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
	_ring_mat.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	_ring_mat.albedo_color = Color(0.13, 0.92, 0.82, 0.95)

	_beam_mat = StandardMaterial3D.new()
	_beam_mat.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
	_beam_mat.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	_beam_mat.cull_mode = BaseMaterial3D.CULL_DISABLED
	_beam_mat.albedo_color = Color(0.13, 0.92, 0.82, 0.22)

	_arrow_mat = StandardMaterial3D.new()
	_arrow_mat.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
	_arrow_mat.albedo_color = Color(0.13, 0.92, 0.82, 1.0)

	ring_mesh = MeshInstance3D.new()
	var torus := TorusMesh.new()
	torus.inner_radius = 1.0
	torus.outer_radius = 1.28
	ring_mesh.mesh = torus
	ring_mesh.material_override = _ring_mat
	add_child(ring_mesh)

	beam_mesh = MeshInstance3D.new()
	var cyl := CylinderMesh.new()
	cyl.top_radius = 0.35
	cyl.bottom_radius = 0.95
	cyl.height = 5.2
	cyl.cap_top = false
	cyl.cap_bottom = false
	beam_mesh.mesh = cyl
	beam_mesh.position = Vector3(0, 2.6, 0)
	beam_mesh.material_override = _beam_mat
	add_child(beam_mesh)

	arrow_mesh = MeshInstance3D.new()
	var cone := CylinderMesh.new()
	cone.top_radius = 0.04
	cone.bottom_radius = 0.44
	cone.height = 0.95
	arrow_mesh.mesh = cone
	arrow_mesh.rotation_degrees = Vector3(180, 0, 0)
	arrow_mesh.material_override = _arrow_mat
	add_child(arrow_mesh)

	visible = false

func show_at(world_pos: Vector3, color: Color, hover_h: float = 2.4) -> void:
	visible = true
	global_position = Vector3(world_pos.x, world_pos.y + 0.08, world_pos.z)
	_hover_height = hover_h
	_ring_mat.albedo_color = Color(color.r, color.g, color.b, 0.92)
	_beam_mat.albedo_color = Color(color.r, color.g, color.b, 0.18)
	_arrow_mat.albedo_color = color

func hide_beacon() -> void:
	visible = false

func _process(delta: float) -> void:
	if not visible:
		return
	_t += delta
	var pulse := 1.0 + sin(_t * 4.2) * 0.12
	ring_mesh.scale = Vector3(pulse, 1.0, pulse)
	ring_mesh.rotation.y += delta * 1.4
	arrow_mesh.position.y = _hover_height + sin(_t * 4.5) * 0.28
	arrow_mesh.rotation.y += delta * 2.1
	_beam_mat.albedo_color.a = 0.14 + 0.08 * sin(_t * 3.5)
