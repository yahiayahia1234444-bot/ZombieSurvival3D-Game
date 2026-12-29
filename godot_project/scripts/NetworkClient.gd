extends Node
## Full WebSocket multiplayer client connecting Godot 4.3 (Android + Windows) to server/index.js.
## Supports: Lobby, Open Public Room Browser (live updates), Private PIN Rooms, Invites,
## PVP 1v1 / 2v2 / 3v3 / 4v4, Co-op, Start-Before-Full, Back-Weapon Sync, Friends & Auto-Reconnect.

signal connected_changed(is_connected: bool)
signal server_message(msg: Dictionary)
signal rooms_updated(rooms: Array)
signal room_snapshot_received(snap: Dictionary)
signal friends_updated(payload: Dictionary)
signal invite_received(invite: Dictionary)
signal player_moved_remote(msg: Dictionary)
signal player_left_remote(uid: String)
signal kicked(room_id: String)

var server_url: String = ""
var ws: WebSocketPeer = WebSocketPeer.new()
var is_open: bool = false
var session_token: String = ""
var session_uid: String = ""
var current_room: Dictionary = {}
var public_rooms: Array = []
var friends_data: Dictionary = {"friends": [], "incomingRequests": [], "outgoingRequests": []}
var pending_invites: Array = []

var _reconnect_timer: float = 0.0
var _reconnect_delay: float = 2.0
var _manual_disconnect: bool = false

func set_server_url(url: String) -> void:
	server_url = url.strip_edges()
	_manual_disconnect = false
	if server_url.is_empty():
		return
	ws = WebSocketPeer.new()
	var err := ws.connect_to_url(server_url)
	if err != OK:
		push_warning("NetworkClient connect failed: %s" % err)

func disconnect_server() -> void:
	_manual_disconnect = true
	is_open = false
	ws.close()
	connected_changed.emit(false)

func _process(delta: float) -> void:
	if server_url.is_empty():
		return
	ws.poll()
	var state := ws.get_ready_state()
	if state == WebSocketPeer.STATE_OPEN:
		if not is_open:
			is_open = true
			_reconnect_delay = 2.0
			connected_changed.emit(true)
			var auth_msg := {"type": "auth", "uid": GameState.player_id, "name": GameState.display_name}
			if not session_token.is_empty():
				auth_msg["token"] = session_token
			send_json(auth_msg)
			list_rooms()
			list_friends()
		while ws.get_available_packet_count() > 0:
			var raw := ws.get_packet().get_string_from_utf8()
			var parsed = JSON.parse_string(raw)
			if typeof(parsed) == TYPE_DICTIONARY:
				_handle_message(parsed)
	elif state == WebSocketPeer.STATE_CLOSED:
		if is_open:
			is_open = false
			connected_changed.emit(false)
		if not _manual_disconnect:
			_reconnect_timer += delta
			if _reconnect_timer >= _reconnect_delay:
				_reconnect_timer = 0.0
				_reconnect_delay = minf(15.0, _reconnect_delay * 1.5)
				ws = WebSocketPeer.new()
				ws.connect_to_url(server_url)

func _handle_message(msg: Dictionary) -> void:
	var t := str(msg.get("type", ""))
	match t:
		"auth_ok":
			session_token = str(msg.get("token", session_token))
			session_uid = str(msg.get("uid", GameState.player_id))
		"rooms_list", "rooms_list_updated":
			public_rooms = msg.get("rooms", [])
			rooms_updated.emit(public_rooms)
		"room_snapshot":
			current_room = msg
			room_snapshot_received.emit(msg)
		"left_room":
			current_room = {}
			room_snapshot_received.emit({})
		"kicked_from_room":
			var rid := str(msg.get("roomId", ""))
			current_room = {}
			kicked.emit(rid)
			room_snapshot_received.emit({})
		"friends_update":
			friends_data = msg
			friends_updated.emit(msg)
		"room_invite_received":
			pending_invites.append(msg)
			invite_received.emit(msg)
		"player_moved":
			player_moved_remote.emit(msg)
		"player_left":
			player_left_remote.emit(str(msg.get("uid", "")))
	server_message.emit(msg)

func send_json(data: Dictionary) -> void:
	if ws.get_ready_state() == WebSocketPeer.STATE_OPEN:
		ws.send_text(JSON.stringify(data))

# --- Room Browser & Creation ---
func list_rooms(mode: String = "ALL", pvp_format: String = "ALL", query: String = "") -> void:
	send_json({"type": "list_rooms", "mode": mode, "pvpFormat": pvp_format, "query": query})

func create_room(room_name: String, mode: String, pvp_format: String, is_public: bool, invite_only: bool, pin: String, min_players: int, stage: int = 1) -> void:
	send_json({
		"type": "create_room",
		"roomName": room_name,
		"mode": mode,
		"pvpFormat": pvp_format,
		"stage": stage,
		"isPublic": is_public,
		"joinPolicy": "INVITE_ONLY" if invite_only else "OPEN",
		"password": pin,
		"minPlayersToStart": min_players,
		"weaponId": GameState.equipped_weapon,
		"secondaryWeaponSlot": GameState.get_back_weapon(),
		"name": GameState.display_name
	})

func join_room(room_id: String, invite_code: String = "", pin: String = "") -> void:
	send_json({
		"type": "join_room",
		"roomId": room_id,
		"inviteCode": invite_code,
		"password": pin,
		"weaponId": GameState.equipped_weapon,
		"secondaryWeaponSlot": GameState.get_back_weapon(),
		"name": GameState.display_name
	})

func set_ready(ready: bool) -> void:
	send_json({"type": "set_ready", "ready": ready})

func switch_team(team: String) -> void:
	send_json({"type": "switch_team", "team": team})

func kick_member(target_uid: String) -> void:
	send_json({"type": "kick_member", "targetUid": target_uid})

func start_room() -> void:
	send_json({"type": "start_room"})

func leave_room() -> void:
	send_json({"type": "leave_room"})

# --- Friends & Invites ---
func list_friends() -> void:
	send_json({"type": "list_friends"})

func search_players(query: String) -> void:
	send_json({"type": "search_players", "query": query})

func send_friend_request(player_id_or_name: String) -> void:
	send_json({"type": "send_friend_request", "targetPlayerId": player_id_or_name})

func accept_friend_request(from_uid: String) -> void:
	send_json({"type": "accept_friend_request", "fromUid": from_uid})

func reject_friend_request(from_uid: String) -> void:
	send_json({"type": "reject_friend_request", "fromUid": from_uid})

func remove_friend(friend_uid: String) -> void:
	send_json({"type": "remove_friend", "friendUid": friend_uid})

func invite_friend(target_uid: String) -> void:
	send_json({"type": "invite_friend", "targetUid": target_uid})

func respond_invite(invite_id: String, accept: bool) -> void:
	for i in range(pending_invites.size() - 1, -1, -1):
		if str(pending_invites[i].get("inviteId", "")) == invite_id:
			pending_invites.remove_at(i)
	send_json({"type": "respond_invite", "inviteId": invite_id, "accept": accept, "weaponId": GameState.equipped_weapon})

# --- Gameplay Sync ---
func send_player_state(pos: Vector3, yaw_deg: float, anim_state: String) -> void:
	if current_room.is_empty():
		return
	send_json({
		"type": "player_state",
		"x": pos.x,
		"y": pos.y,
		"z": pos.z,
		"yaw": yaw_deg,
		"hp": GameState.hp,
		"weaponId": GameState.equipped_weapon,
		"secondaryWeaponSlot": GameState.get_back_weapon(),
		"animState": anim_state
	})

func send_zombie_hit(zombie_id: int, damage: float, headshot: bool = false) -> void:
	send_json({"type": "zombie_hit", "zombieId": zombie_id, "damage": damage, "headshot": headshot})

func send_pvp_hit(target_uid: String, damage: float) -> void:
	send_json({"type": "pvp_hit", "targetUid": target_uid, "damage": damage})

func claim_tutorial_reward() -> void:
	var tx_id := "godot_tut_%d" % Time.get_unix_time_from_system()
	send_json({"type": "claim_tutorial_reward", "txId": tx_id})
