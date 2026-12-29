class_name LobbyAndRoomsUI
extends PanelContainer
## Complete Free Fire-style Online Hub for Godot 4.3 (Android + Windows):
## Tabs: Lobby | Open Room Browser | Create Room | Active Room | Friends & Invites | Missions & Locker
## Zero fake bots, zero fake rooms — connects directly to server/index.js via NetworkClient.

signal character_selected(char_id: String)
signal toast_requested(msg: String)

var _content: VBoxContainer
var _status_lbl: Label
var _active_tab: String = "LOBBY"
var _filter_mode: String = "ALL"
var _filter_fmt: String = "ALL"
var _search_q: String = ""
var _server_input: LineEdit

func _init() -> void:
	visible = false
	custom_minimum_size = Vector2(760, 480)
	var s := StyleBoxFlat.new()
	s.bg_color = Color(0.04, 0.08, 0.10, 0.97)
	s.border_color = Color(0.14, 0.88, 0.96, 0.90)
	s.set_border_width_all(2)
	s.set_corner_radius_all(16)
	s.set_content_margin_all(12)
	add_theme_stylebox_override("panel", s)
	_build_shell()

func _ready() -> void:
	NetworkClient.connected_changed.connect(func(_c): _refresh())
	NetworkClient.rooms_updated.connect(func(_r): if visible and _active_tab == "BROWSER": _refresh())
	NetworkClient.room_snapshot_received.connect(func(snap):
		if not snap.is_empty():
			_active_tab = "ROOM"
		_refresh()
	)
	NetworkClient.friends_updated.connect(func(_f): if visible and _active_tab in ["FRIENDS", "ROOM"]: _refresh())
	NetworkClient.invite_received.connect(func(inv):
		toast_requested.emit(("دعوة غرفة من %s!" % str(inv.get("fromName", "Friend"))) if GameState.language == "AR" else ("Room invite from %s!" % str(inv.get("fromName", "Friend"))))
		if visible: _refresh()
	)
	NetworkClient.server_message.connect(func(msg):
		if str(msg.get("type", "")) == "error":
			toast_requested.emit(str(msg.get("message", "Server error")))
		elif str(msg.get("type", "")) == "tx_rejected":
			toast_requested.emit(str(msg.get("reason", "Rejected")))
	)

func open_tab(tab_name: String = "LOBBY") -> void:
	_active_tab = tab_name
	visible = true
	if NetworkClient.is_open:
		if tab_name == "BROWSER":
			NetworkClient.list_rooms(_filter_mode, _filter_fmt, _search_q)
		elif tab_name == "FRIENDS":
			NetworkClient.list_friends()
	_refresh()

func _build_shell() -> void:
	var root := VBoxContainer.new()
	root.add_theme_constant_override("separation", 8)

	var hdr := HBoxContainer.new()
	hdr.add_theme_constant_override("separation", 8)
	var title := Label.new()
	title.text = "🌐 اللوبي والغرف / Online Hub"
	title.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	title.add_theme_font_size_override("font_size", 18)
	title.add_theme_color_override("font_color", Color(0.18, 0.94, 0.96))
	_status_lbl = Label.new()
	_status_lbl.add_theme_font_size_override("font_size", 13)
	var close_b := Button.new()
	close_b.text = "✕"
	close_b.custom_minimum_size = Vector2(36, 32)
	close_b.pressed.connect(func(): visible = false)
	hdr.add_child(title)
	hdr.add_child(_status_lbl)
	hdr.add_child(close_b)
	root.add_child(hdr)

	var tabs := HBoxContainer.new()
	tabs.add_theme_constant_override("separation", 5)
	for pair in [["LOBBY", "اللوبي"], ["BROWSER", "الغرف المفتوحة"], ["CREATE", "إنشاء غرفة"], ["ROOM", "الغرفة"], ["FRIENDS", "الأصدقاء"], ["MISSIONS", "المهام والتخصيص"]]:
		var tb := Button.new()
		tb.text = pair[1]
		tb.size_flags_horizontal = Control.SIZE_EXPAND_FILL
		var t_id: String = pair[0]
		tb.pressed.connect(func(): open_tab(t_id))
		tabs.add_child(tb)
	root.add_child(tabs)

	var scroll := ScrollContainer.new()
	scroll.size_flags_vertical = Control.SIZE_EXPAND_FILL
	_content = VBoxContainer.new()
	_content.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	_content.add_theme_constant_override("separation", 8)
	scroll.add_child(_content)
	root.add_child(scroll)
	add_child(root)

func _clear() -> void:
	for c in _content.get_children():
		c.queue_free()

func _refresh() -> void:
	if not _content:
		return
	var is_ar := GameState.language == "AR"
	var is_fr := GameState.language == "FR"
	if _status_lbl:
		_status_lbl.text = "● ONLINE" if NetworkClient.is_open else "● OFFLINE"
		_status_lbl.add_theme_color_override("font_color", Color(0.14, 0.94, 0.56) if NetworkClient.is_open else Color(0.98, 0.62, 0.18))
	_clear()
	match _active_tab:
		"LOBBY": _render_lobby(is_ar, is_fr)
		"BROWSER": _render_browser(is_ar, is_fr)
		"CREATE": _render_create_room(is_ar, is_fr)
		"ROOM": _render_active_room(is_ar, is_fr)
		"FRIENDS": _render_friends(is_ar, is_fr)
		"MISSIONS": _render_missions_and_locker(is_ar, is_fr)

func _render_lobby(is_ar: bool, _is_fr: bool) -> void:
	var back_w := GameState.get_back_weapon()
	var info := Label.new()
	info.text_direction = Control.TEXT_DIRECTION_AUTO
	info.text = ("اللاعب: %s  |  ID: %s  |  المرحلة: %d\nالسلاح باليد: %s  |  على الظهر: %s\nالمباريات: %d  |  انتصارات PVP: %d  |  Co-op: %d" % [
		GameState.display_name, GameState.player_id, GameState.highest_stage,
		GameState.equipped_weapon, back_w if not back_w.is_empty() else "لا يوجد",
		GameState.matches_played, GameState.pvp_wins, GameState.coop_clears
	]) if is_ar else ("Player: %s  |  ID: %s  |  Stage: %d\nActive: %s  |  On Back: %s\nMatches: %d  |  PVP Wins: %d  |  Co-op: %d" % [
		GameState.display_name, GameState.player_id, GameState.highest_stage,
		GameState.equipped_weapon, back_w if not back_w.is_empty() else "None",
		GameState.matches_played, GameState.pvp_wins, GameState.coop_clears
	])
	_content.add_child(info)

	# Server URL Connect row (zero hardcoded keys!)
	var srv_row := HBoxContainer.new()
	_server_input = LineEdit.new()
	_server_input.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	_server_input.placeholder_text = "ws://YOUR-SERVER-IP:8090 or wss://..."
	_server_input.text = NetworkClient.server_url
	var conn_b := Button.new()
	conn_b.text = "اتصال بالخادم" if is_ar else "Connect"
	conn_b.pressed.connect(func():
		var u := _server_input.text.strip_edges()
		NetworkClient.set_server_url(u)
		if u.begins_with("ws"):
			var http_u := u.replace("wss://", "https://").replace("ws://", "http://")
			GameState.voice_ai_server_url = http_u
			GameState.save_game()
		toast_requested.emit("جاري الاتصال..." if is_ar else "Connecting...")
	)
	srv_row.add_child(_server_input)
	srv_row.add_child(conn_b)
	_content.add_child(srv_row)

	var actions := HBoxContainer.new()
	actions.add_theme_constant_override("separation", 8)
	var b1 := Button.new()
	b1.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	b1.text = "تصفح الغرف المفتوحة" if is_ar else "Browse Open Rooms"
	b1.pressed.connect(func(): open_tab("BROWSER"))
	var b2 := Button.new()
	b2.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	b2.text = "إنشاء غرفة PVP / Co-op" if is_ar else "Create PVP / Co-op Room"
	b2.pressed.connect(func(): open_tab("CREATE"))
	var b3 := Button.new()
	b3.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	b3.text = "الأصدقاء والدعوات (%d)" % NetworkClient.pending_invites.size()
	b3.pressed.connect(func(): open_tab("FRIENDS"))
	actions.add_child(b1)
	actions.add_child(b2)
	actions.add_child(b3)
	_content.add_child(actions)

func _render_browser(is_ar: bool, _is_fr: bool) -> void:
	var frow := HBoxContainer.new()
	frow.add_theme_constant_override("separation", 6)
	var se := LineEdit.new()
	se.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	se.placeholder_text = "بحث باسم الغرفة أو صاحبها..." if is_ar else "Search room or host..."
	se.text = _search_q
	se.text_submitted.connect(func(txt):
		_search_q = txt
		NetworkClient.list_rooms(_filter_mode, _filter_fmt, _search_q)
	)
	var ref_b := Button.new()
	ref_b.text = "تحديث" if is_ar else "Refresh"
	ref_b.pressed.connect(func():
		_search_q = se.text
		NetworkClient.list_rooms(_filter_mode, _filter_fmt, _search_q)
	)
	frow.add_child(se)
	frow.add_child(ref_b)
	_content.add_child(frow)

	var pills := HBoxContainer.new()
	pills.add_theme_constant_override("separation", 4)
	for spec in [["ALL", "ALL", "الكل"], ["COOP", "ALL", "Co-op"], ["PVP", "1V1", "1v1"], ["PVP", "2V2", "2v2"], ["PVP", "3V3", "3v3"], ["PVP", "4V4", "4v4"]]:
		var pb := Button.new()
		pb.text = spec[2]
		var pm: String = spec[0]; var pf: String = spec[1]
		pb.pressed.connect(func():
			_filter_mode = pm; _filter_fmt = pf
			NetworkClient.list_rooms(_filter_mode, _filter_fmt, _search_q)
		)
		pills.add_child(pb)
	_content.add_child(pills)

	if not NetworkClient.is_open:
		var warn := Label.new()
		warn.text = "اتصل بالخادم من تبويب «اللوبي» لعرض جميع الغرف العامة النشطة." if is_ar else "Connect to your server in Lobby to view all live public rooms."
		warn.autowrap_mode = TextServer.AUTOWRAP_WORD
		_content.add_child(warn)
		return

	if NetworkClient.public_rooms.is_empty():
		var empty := Label.new()
		empty.text = "لا توجد غرف عامة مفتوحة حالياً. أنشئ غرفة الآن!" if is_ar else "No open public rooms right now. Create one!"
		_content.add_child(empty)
		return

	for r in NetworkClient.public_rooms:
		var row := HBoxContainer.new()
		row.add_theme_constant_override("separation", 8)
		var lbl := Label.new()
		lbl.size_flags_horizontal = Control.SIZE_EXPAND_FILL
		var fmt_txt := str(r.get("pvpFormat", "")) if str(r.get("mode", "")) == "PVP" else "Co-op"
		var lock := "🔒 " if bool(r.get("hasPassword", false)) else ""
		lbl.text = "%s%s | %s | المضيف: %s | %d/%d | %s" % [
			lock, str(r.get("roomName", "Room")), fmt_txt, str(r.get("hostName", "?")),
			int(r.get("playerCount", 0)), int(r.get("maxPlayers", 4)), str(r.get("status", "WAITING"))
		]
		var join_b := Button.new()
		join_b.text = "انضمام" if is_ar else "Join"
		var rid := str(r.get("roomId", ""))
		join_b.disabled = int(r.get("availableSlots", 0)) <= 0
		join_b.pressed.connect(func(): NetworkClient.join_room(rid))
		row.add_child(lbl)
		row.add_child(join_b)
		_content.add_child(row)

func _render_create_room(is_ar: bool, _is_fr: bool) -> void:
	var name_in := LineEdit.new()
	name_in.placeholder_text = "اسم الغرفة..." if is_ar else "Room Name..."
	name_in.text = "%s's Room" % GameState.display_name
	_content.add_child(name_in)

	var mode_opt := OptionButton.new()
	mode_opt.add_item("Co-op (مواجهة الزومبي)" if is_ar else "Co-op (Zombies)", 0)
	mode_opt.add_item("PVP 1v1", 1)
	mode_opt.add_item("PVP 2v2", 2)
	mode_opt.add_item("PVP 3v3", 3)
	mode_opt.add_item("PVP 4v4", 4)
	_content.add_child(mode_opt)

	var pub_chk := CheckBox.new()
	pub_chk.button_pressed = true
	pub_chk.text = "غرفة عامة (تظهر في قائمة الغرف المفتوحة)" if is_ar else "Public Room (visible in Room Browser)"
	_content.add_child(pub_chk)

	var inv_chk := CheckBox.new()
	inv_chk.text = "بالدعوة فقط" if is_ar else "Invite-Only"
	_content.add_child(inv_chk)

	var pin_in := LineEdit.new()
	pin_in.placeholder_text = "رمز دخول اختياري (للغرف الخاصة)" if is_ar else "Optional PIN code (private rooms)"
	_content.add_child(pin_in)

	var min_lbl := Label.new()
	min_lbl.text = "الحد الأدنى لبدء المباراة (يمكن البدء قبل اكتمال العدد!): 1" if is_ar else "Min players to start (can start before full!): 1"
	_content.add_child(min_lbl)
	var min_spin := SpinBox.new()
	min_spin.min_value = 1; min_spin.max_value = 8; min_spin.value = 1
	_content.add_child(min_spin)

	var create_b := Button.new()
	create_b.custom_minimum_size = Vector2(0, 44)
	create_b.text = "إنشاء الغرفة الآن" if is_ar else "Create Room Now"
	create_b.pressed.connect(func():
		if not NetworkClient.is_open:
			toast_requested.emit("اتصل بالخادم أولاً!" if is_ar else "Connect to server first!")
			return
		var idx := mode_opt.selected
		var mode := "COOP" if idx == 0 else "PVP"
		var fmt := "SOLO"
		if idx == 1: fmt = "1V1"
		elif idx == 2: fmt = "2V2"
		elif idx == 3: fmt = "3V3"
		elif idx == 4: fmt = "4V4"
		NetworkClient.create_room(name_in.text, mode, fmt, pub_chk.button_pressed, inv_chk.button_pressed, pin_in.text, int(min_spin.value), GameState.highest_stage)
	)
	_content.add_child(create_b)

func _render_active_room(is_ar: bool, _is_fr: bool) -> void:
	var room := NetworkClient.current_room
	if room.is_empty():
		var lbl := Label.new()
		lbl.text = "أنت لست داخل غرفة حالياً. أنشئ غرفة أو انضم من قائمة الغرف المفتوحة." if is_ar else "Not inside a room. Create one or join from Room Browser."
		_content.add_child(lbl)
		return

	var hdr := Label.new()
	hdr.text = "%s | كود: %s | %s %s | %d/%d | الحالة: %s" % [
		str(room.get("roomName", "Room")), str(room.get("inviteCode", "")),
		str(room.get("mode", "COOP")), str(room.get("pvpFormat", "")),
		int(room.get("playerCount", 0)), int(room.get("maxPlayers", 4)), str(room.get("status", "WAITING"))
	]
	_content.add_child(hdr)

	var am_host := (str(room.get("hostUid", "")) == NetworkClient.session_uid)
	for p in room.get("players", []):
		var pr := HBoxContainer.new()
		var pl := Label.new()
		pl.size_flags_horizontal = Control.SIZE_EXPAND_FILL
		var rdy := "✓ جاهز" if bool(p.get("ready", false)) else "انتظار"
		pl.text = "[Team %s] %s (Lv.%d) — %s — %s" % [str(p.get("team", "A")), str(p.get("name", "?")), int(p.get("level", 1)), rdy, "Online" if bool(p.get("connected", true)) else "Offline"]
		pr.add_child(pl)
		if am_host and str(p.get("uid", "")) != NetworkClient.session_uid:
			var kick_b := Button.new()
			kick_b.text = "طرد" if is_ar else "Kick"
			var t_uid := str(p.get("uid", ""))
			kick_b.pressed.connect(func(): NetworkClient.kick_member(t_uid))
			pr.add_child(kick_b)
		_content.add_child(pr)

	var my_team: String = "A"
	var my_ready: bool = false
	for p in room.get("players", []):
		if str(p.get("uid", "")) == NetworkClient.session_uid:
			my_team = str(p.get("team", "A"))
			my_ready = bool(p.get("ready", false))
			break

	var ctrl_row := HBoxContainer.new()
	ctrl_row.add_theme_constant_override("separation", 6)
	var ready_b := Button.new()
	ready_b.text = ("إلغاء الاستعداد" if my_ready else "استعداد") if is_ar else ("Unready" if my_ready else "Ready")
	ready_b.pressed.connect(func(): NetworkClient.set_ready(not my_ready))
	ctrl_row.add_child(ready_b)
	if str(room.get("mode", "")) == "PVP":
		var sw_b := Button.new()
		var target_team: String = "B" if my_team == "A" else "A"
		sw_b.text = ("تبديل إلى الفريق %s" % target_team) if is_ar else ("Switch to Team %s" % target_team)
		sw_b.pressed.connect(func(): NetworkClient.switch_team(target_team))
		ctrl_row.add_child(sw_b)
	var inv_b := Button.new()
	inv_b.text = "دعوة صديق" if is_ar else "Invite Friends"
	inv_b.pressed.connect(func(): open_tab("FRIENDS"))
	ctrl_row.add_child(inv_b)
	if am_host:
		var start_b := Button.new()
		start_b.text = "بدء المباراة الآن!" if is_ar else "Start Match!"
		start_b.pressed.connect(func(): NetworkClient.start_room())
		ctrl_row.add_child(start_b)
	var leave_b := Button.new()
	leave_b.text = "مغادرة" if is_ar else "Leave"
	leave_b.pressed.connect(func(): NetworkClient.leave_room())
	ctrl_row.add_child(leave_b)
	_content.add_child(ctrl_row)

func _render_friends(is_ar: bool, _is_fr: bool) -> void:
	# Pending room invites inbox
	for inv in NetworkClient.pending_invites:
		var ir := HBoxContainer.new()
		var il := Label.new()
		il.size_flags_horizontal = Control.SIZE_EXPAND_FILL
		il.text = "دعوة من %s → %s" % [str(inv.get("fromName", "?")), str(inv.get("roomName", "Room"))]
		var acc := Button.new(); acc.text = "قبول"
		var rej := Button.new(); rej.text = "رفض"
		var inv_id := str(inv.get("inviteId", ""))
		acc.pressed.connect(func(): NetworkClient.respond_invite(inv_id, true))
		rej.pressed.connect(func(): NetworkClient.respond_invite(inv_id, false); _refresh())
		ir.add_child(il); ir.add_child(acc); ir.add_child(rej)
		_content.add_child(ir)

	var add_row := HBoxContainer.new()
	var fid := LineEdit.new()
	fid.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	fid.placeholder_text = "أضف صديقاً بمعرّف اللاعب Player ID..." if is_ar else "Add friend by Player ID..."
	var send_b := Button.new()
	send_b.text = "إرسال طلب" if is_ar else "Add"
	send_b.pressed.connect(func():
		if not fid.text.strip_edges().is_empty():
			NetworkClient.send_friend_request(fid.text.strip_edges())
	)
	add_row.add_child(fid); add_row.add_child(send_b)
	_content.add_child(add_row)

	for f in NetworkClient.friends_data.get("friends", []):
		var fr := HBoxContainer.new()
		var fl := Label.new()
		fl.size_flags_horizontal = Control.SIZE_EXPAND_FILL
		fl.text = "%s (%s) — %s" % [str(f.get("displayName", "?")), str(f.get("playerId", "")), str(f.get("status", "OFFLINE"))]
		fr.add_child(fl)
		if not NetworkClient.current_room.is_empty() and str(f.get("status", "")) != "OFFLINE":
			var ib := Button.new()
			ib.text = "دعوة" if is_ar else "Invite"
			var fuid := str(f.get("uid", ""))
			ib.pressed.connect(func(): NetworkClient.invite_friend(fuid))
			fr.add_child(ib)
		_content.add_child(fr)

func _render_missions_and_locker(is_ar: bool, is_fr: bool) -> void:
	var m_hdr := Label.new()
	m_hdr.text = "📋 المهام اليومية والأسبوعية" if is_ar else ("📋 Missions" if not is_fr else "📋 Missions")
	m_hdr.add_theme_color_override("font_color", Color(0.98, 0.80, 0.22))
	_content.add_child(m_hdr)

	for m in GameState.missions:
		var mr := HBoxContainer.new()
		var ml := Label.new()
		ml.size_flags_horizontal = Control.SIZE_EXPAND_FILL
		var tk := "title_ar" if is_ar else ("title_fr" if is_fr else "title_en")
		var prog := int(m.get("progress", 0))
		var goal := int(m.get("goal", 1))
		ml.text = "[%s] %s (%d/%d) — +$%d / +%d💎" % [str(m.get("type", "DAILY")), str(m.get(tk, "")), prog, goal, int(m.get("reward_cash", 0)), int(m.get("reward_gems", 0))]
		var cb := Button.new()
		var claimed := bool(m.get("claimed", false))
		cb.text = "✓ تم" if claimed else ("استلام" if prog >= goal else "جارٍ...")
		cb.disabled = claimed or prog < goal
		var mid := str(m.get("id", ""))
		cb.pressed.connect(func():
			if GameState.claim_mission(mid):
				toast_requested.emit("تم استلام مكافأة المهمة!" if is_ar else "Mission Reward Claimed!")
				_refresh()
		)
		mr.add_child(ml); mr.add_child(cb)
		_content.add_child(mr)

	var c_hdr := Label.new()
	c_hdr.text = "🧍 تخصيص الشخصية (تحديث فوري 3D ومزامنة)" if is_ar else "🧍 Character Locker (Live 3D + Sync)"
	c_hdr.add_theme_color_override("font_color", Color(0.18, 0.94, 0.96))
	_content.add_child(c_hdr)
	var crow := HBoxContainer.new()
	crow.add_theme_constant_override("separation", 6)
	for cid in GameState.CHARACTER_CATALOG.keys():
		var spec: Dictionary = GameState.CHARACTER_CATALOG[cid]
		var cb := Button.new()
		var sel := (GameState.selected_character == cid)
		cb.text = ("✓ " if sel else "") + str(spec.get("name_ar" if is_ar else ("name_fr" if is_fr else "name_en"), cid))
		var c_copy: String = cid
		cb.pressed.connect(func():
			GameState.select_character(c_copy)
			character_selected.emit(c_copy)
			_refresh()
		)
		crow.add_child(cb)
	_content.add_child(crow)
