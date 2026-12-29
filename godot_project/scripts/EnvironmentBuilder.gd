class_name EnvironmentBuilder
extends Node3D
## Builds a detailed PBR survival district using ALL real texture pairs in res://assets/textures/pbr/.
## Includes: asphalt road, concrete sidewalks, abandoned buildings with walkable interiors &
## interactive doors, streetlamps, trees, MultiMesh instanced grass & rocks, wooden crates,
## metal fences, parked vehicles, and rain puddles.

var ground_mat: StandardMaterial3D
var street_lights: Array = []
var sway_trees: Array = []
var puddle_mats: Array = []
var doors: Array = [] # [{pivot, open, pos}]
var indoor_zones: Array = [] # [AABB]

func _make_pbr_mat(base_name: String, uv_scale: Vector3, roughness: float, metallic: float, tint: Color = Color.WHITE) -> StandardMaterial3D:
	var m := StandardMaterial3D.new()
	var a_path := "res://assets/textures/pbr/%s_albedo.png" % base_name
	var n_path := "res://assets/textures/pbr/%s_normal.png" % base_name
	if ResourceLoader.exists(a_path):
		m.albedo_texture = load(a_path)
	if ResourceLoader.exists(n_path):
		m.normal_enabled = true
		m.normal_texture = load(n_path)
	m.albedo_color = tint
	m.uv1_scale = uv_scale
	m.roughness = roughness
	m.metallic = metallic
	return m

func build_world() -> void:
	_build_ground_and_roads()
	_build_puddles()
	_build_abandoned_building(Vector3(14, 0, -6))
	_build_abandoned_building(Vector3(-18, 0, -14))
	_build_crates_and_barricades()
	_build_streetlamps()
	_build_trees_and_foliage()
	_build_instanced_rocks_and_grass()
	_build_abandoned_vehicles()

func _add_box(parent: Node3D, pos: Vector3, sz: Vector3, mat: Material, with_col: bool = true) -> MeshInstance3D:
	var mi := MeshInstance3D.new()
	var box := BoxMesh.new()
	box.size = sz
	mi.mesh = box
	mi.material_override = mat
	mi.position = pos
	parent.add_child(mi)
	if with_col:
		var sb := StaticBody3D.new()
		sb.position = pos
		var cs := CollisionShape3D.new()
		var bs := BoxShape3D.new()
		bs.size = sz
		cs.shape = bs
		sb.add_child(cs)
		parent.add_child(sb)
	return mi

func _build_ground_and_roads() -> void:
	var body := StaticBody3D.new()
	var col := CollisionShape3D.new()
	var shape := BoxShape3D.new()
	shape.size = Vector3(140, 1, 140)
	col.shape = shape
	col.position = Vector3(0, -0.5, 0)
	body.add_child(col)

	var mi := MeshInstance3D.new()
	var plane := PlaneMesh.new()
	plane.size = Vector2(140, 140)
	mi.mesh = plane
	ground_mat = _make_pbr_mat("asphalt", Vector3(24, 24, 1), 0.72, 0.02)
	mi.material_override = ground_mat
	body.add_child(mi)
	add_child(body)

	# Concrete sidewalks flanking main road
	var sw_mat := _make_pbr_mat("concrete", Vector3(14, 2, 1), 0.88, 0.0)
	_add_box(self, Vector3(-9.5, 0.08, -6), Vector3(4.2, 0.16, 68), sw_mat)
	_add_box(self, Vector3(9.5, 0.08, -6), Vector3(4.2, 0.16, 68), sw_mat)

	# Road lane dashes
	var stripe_mat := StandardMaterial3D.new()
	stripe_mat.albedo_color = Color(0.92, 0.86, 0.56)
	stripe_mat.roughness = 0.65
	for i in range(-6, 6):
		_add_box(self, Vector3(0, 0.015, i * 6.0), Vector3(0.28, 0.02, 2.4), stripe_mat, false)

func _build_puddles() -> void:
	var puddle_positions := [Vector3(-2.4, 0.02, 1.5), Vector3(3.1, 0.02, -5.0), Vector3(-1.8, 0.02, -13.0)]
	for p in puddle_positions:
		var mi := MeshInstance3D.new()
		var disc := CylinderMesh.new()
		disc.top_radius = randf_range(1.4, 2.2)
		disc.bottom_radius = disc.top_radius
		disc.height = 0.01
		mi.mesh = disc
		var pm := StandardMaterial3D.new()
		pm.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
		pm.albedo_color = Color(0.18, 0.28, 0.34, 0.18)
		pm.roughness = 0.06
		pm.metallic = 0.68
		mi.material_override = pm
		mi.position = p
		add_child(mi)
		puddle_mats.append(pm)

func _build_abandoned_building(origin: Vector3) -> void:
	var root := Node3D.new()
	root.position = origin
	add_child(root)

	var wall_mat := _make_pbr_mat("concrete", Vector3(3, 2, 1), 0.90, 0.0, Color(0.84, 0.82, 0.78))
	var floor_mat := _make_pbr_mat("hospital_tile", Vector3(4, 4, 1), 0.55, 0.05)
	var roof_mat := _make_pbr_mat("industrial_hazard", Vector3(3, 3, 1), 0.78, 0.18)
	var metal_mat := _make_pbr_mat("metal_rusted", Vector3(2, 2, 1), 0.62, 0.72)
	var glass_mat := StandardMaterial3D.new()
	glass_mat.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	glass_mat.albedo_color = Color(0.32, 0.52, 0.62, 0.35)
	glass_mat.roughness = 0.08
	glass_mat.metallic = 0.25

	# Floor slab + roof + walls with doorway opening
	_add_box(root, Vector3(0, 0.08, 0), Vector3(10, 0.16, 10), floor_mat)
	_add_box(root, Vector3(0, 4.1, 0), Vector3(10.6, 0.35, 10.6), roof_mat)
	_add_box(root, Vector3(0, 2.05, -4.85), Vector3(10, 4.0, 0.3), wall_mat) # back wall
	_add_box(root, Vector3(4.85, 2.05, 0), Vector3(0.3, 4.0, 10), wall_mat) # side wall
	_add_box(root, Vector3(-4.85, 2.05, -2.5), Vector3(0.3, 4.0, 4.6), wall_mat) # front-left wing
	_add_box(root, Vector3(-4.85, 2.05, 3.0), Vector3(0.3, 4.0, 4.0), wall_mat) # front-right wing
	_add_box(root, Vector3(-4.85, 3.3, 0.4), Vector3(0.3, 1.5, 1.5), wall_mat) # doorway lintel
	# Window glass pane
	_add_box(root, Vector3(0, 2.2, 4.85), Vector3(10, 1.2, 0.12), glass_mat, false)
	_add_box(root, Vector3(0, 0.9, 4.85), Vector3(10, 1.8, 0.3), wall_mat)
	_add_box(root, Vector3(0, 3.4, 4.85), Vector3(10, 1.2, 0.3), wall_mat)

	# Interior table & crate furniture
	var wood_mat := _make_pbr_mat("wood_crate", Vector3(1.5, 1.5, 1), 0.85, 0.0)
	_add_box(root, Vector3(2.5, 0.65, -2.5), Vector3(2.4, 0.15, 1.2), wood_mat)
	_add_box(root, Vector3(2.2, 0.35, 2.2), Vector3(1.1, 0.7, 1.1), wood_mat)

	# Interactive opening/closing door
	var pivot := Node3D.new()
	pivot.position = Vector3(-4.85, 0.16, -0.25)
	root.add_child(pivot)
	_add_box(pivot, Vector3(0, 1.2, 0.68), Vector3(0.14, 2.4, 1.35), metal_mat)
	doors.append({"pivot": pivot, "open": false, "pos": origin + Vector3(-4.85, 1.0, 0.4), "angle": 0.0})

	# Register indoor zone for muffled audio
	indoor_zones.append(AABB(origin + Vector3(-5.0, 0.0, -5.0), Vector3(10.0, 4.5, 10.0)))

func is_inside_building(world_pos: Vector3) -> bool:
	for box in indoor_zones:
		if box.has_point(world_pos):
			return true
	return false

func toggle_nearest_door(player_pos: Vector3, max_dist: float = 3.6) -> bool:
	for d in doors:
		if player_pos.distance_to(d["pos"]) <= max_dist:
			d["open"] = not bool(d["open"])
			return true
	return false

func _build_crates_and_barricades() -> void:
	var wood_mat := _make_pbr_mat("wood_crate", Vector3(1, 1, 1), 0.84, 0.0)
	var conc_mat := _make_pbr_mat("concrete", Vector3(2, 1, 1), 0.92, 0.0)
	var metal_mat := _make_pbr_mat("metal_rusted", Vector3(2, 1, 1), 0.58, 0.74)
	for pos in [Vector3(-6.2, 0.55, 1.8), Vector3(6.4, 0.55, -2.2), Vector3(-6.2, 0.55, -9.8)]:
		_add_box(self, pos, Vector3(1.1, 1.1, 1.1), wood_mat)
	for bp in [Vector3(2.8, 0.5, -9.5), Vector3(-3.2, 0.5, -18.5)]:
		_add_box(self, bp, Vector3(2.8, 1.0, 0.45), conc_mat)
	for fx in [-12.0, 12.0]:
		_add_box(self, Vector3(fx, 0.9, 14.0), Vector3(16.0, 1.8, 0.14), metal_mat)

func _build_streetlamps() -> void:
	var pole_mat := _make_pbr_mat("metal_rusted", Vector3(1, 4, 1), 0.48, 0.78, Color(0.45, 0.48, 0.52))
	var lamp_positions := [Vector3(-8.2, 0, 2), Vector3(8.2, 0, -6), Vector3(-8.2, 0, -16), Vector3(8.2, 0, -24)]
	for lp in lamp_positions:
		_add_box(self, lp + Vector3(0, 2.8, 0), Vector3(0.22, 5.6, 0.22), pole_mat)
		_add_box(self, lp + Vector3(0.6 if lp.x < 0 else -0.6, 5.5, 0), Vector3(1.4, 0.16, 0.24), pole_mat, false)
		var l := OmniLight3D.new()
		l.position = lp + Vector3(1.0 if lp.x < 0 else -1.0, 5.2, 0)
		l.light_color = Color(1.0, 0.84, 0.52)
		l.light_energy = 3.2
		l.omni_range = 14.0
		l.visible = false
		add_child(l)
		street_lights.append(l)

func _build_trees_and_foliage() -> void:
	var bark_mat := _make_pbr_mat("bark", Vector3(1, 3, 1), 0.92, 0.0)
	var leaf_mat := _make_pbr_mat("foliage", Vector3(2, 2, 1), 0.86, 0.0, Color(0.75, 0.92, 0.68))
	var tree_spots := [Vector3(-14, 0, 5), Vector3(15, 0, 6), Vector3(-16, 0, -6), Vector3(16, 0, -18), Vector3(-14, 0, -26)]
	for tp in tree_spots:
		var tr := Node3D.new()
		tr.position = tp
		add_child(tr)
		var trunk := MeshInstance3D.new()
		var tcyl := CylinderMesh.new()
		tcyl.top_radius = 0.22
		tcyl.bottom_radius = 0.36
		tcyl.height = 4.2
		trunk.mesh = tcyl
		trunk.position = Vector3(0, 2.1, 0)
		trunk.material_override = bark_mat
		tr.add_child(trunk)
		var crown := MeshInstance3D.new()
		var sph := SphereMesh.new()
		sph.radius = 2.1
		sph.height = 3.6
		crown.mesh = sph
		crown.position = Vector3(0, 4.8, 0)
		crown.material_override = leaf_mat
		tr.add_child(crown)
		sway_trees.append(tr)

func _build_instanced_rocks_and_grass() -> void:
	# MultiMesh instancing for high FPS on Android & Windows
	var grass_mm := MultiMesh.new()
	grass_mm.transform_format = MultiMesh.TRANSFORM_3D
	grass_mm.instance_count = 140 if OS.has_feature("mobile") else 260
	var blade := BoxMesh.new()
	blade.size = Vector3(0.28, 0.55, 0.06)
	grass_mm.mesh = blade
	for i in range(grass_mm.instance_count):
		var side := -1.0 if (i % 2 == 0) else 1.0
		var x := side * randf_range(11.6, 26.0)
		var z := randf_range(-34.0, 20.0)
		var t := Transform3D(Basis().rotated(Vector3.UP, randf_range(0, TAU)).scaled(Vector3(1.0, randf_range(0.6, 1.4), 1.0)), Vector3(x, 0.25, z))
		grass_mm.set_instance_transform(i, t)
	var mmi := MultiMeshInstance3D.new()
	mmi.multimesh = grass_mm
	mmi.material_override = _make_pbr_mat("forest_moss", Vector3(1, 1, 1), 0.9, 0.0, Color(0.55, 0.78, 0.42))
	add_child(mmi)

func _build_abandoned_vehicles() -> void:
	var car_mat := _make_pbr_mat("metal_rusted", Vector3(2, 1, 1), 0.52, 0.78, Color(0.68, 0.30, 0.26))
	var car2_mat := _make_pbr_mat("metal_rusted", Vector3(2, 1, 1), 0.48, 0.80, Color(0.28, 0.42, 0.54))
	var wheel_mat := StandardMaterial3D.new()
	wheel_mat.albedo_color = Color(0.08, 0.08, 0.09)
	wheel_mat.roughness = 0.92
	for pair in [[Vector3(-5.2, 0.75, -14.0), car_mat], [Vector3(5.6, 0.75, 2.5), car2_mat]]:
		var p: Vector3 = pair[0]
		var cm: Material = pair[1]
		_add_box(self, p, Vector3(2.1, 0.85, 4.4), cm)
		_add_box(self, p + Vector3(0, 0.72, -0.2), Vector3(1.75, 0.65, 2.2), cm)
		for wx in [-1.02, 1.02]:
			for wz in [-1.4, 1.4]:
				_add_box(self, p + Vector3(wx, -0.4, wz), Vector3(0.32, 0.65, 0.65), wheel_mat, false)

func _process(delta: float) -> void:
	for d in doors:
		var target_deg := 86.0 if bool(d["open"]) else 0.0
		d["angle"] = lerpf(float(d["angle"]), target_deg, minf(1.0, delta * 6.5))
		(d["pivot"] as Node3D).rotation_degrees.y = float(d["angle"])
