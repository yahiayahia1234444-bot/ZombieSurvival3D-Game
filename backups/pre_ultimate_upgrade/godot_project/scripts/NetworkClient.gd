extends Node
## WebSocket client connecting Godot 4.3 edition to the shared Zombie Survival 3D Node.js server.
## Server URL is configurable at runtime via set_server_url(); never stores hardcoded secrets.

signal connected_changed(is_connected: bool)
signal server_message(msg: Dictionary)

var server_url: String = ""
var ws: WebSocketPeer = WebSocketPeer.new()
var is_open: bool = false

func set_server_url(url: String) -> void:
	server_url = url.strip_edges()
	if server_url.is_empty():
		return
	var err := ws.connect_to_url(server_url)
	if err != OK:
		push_warning("NetworkClient connect failed: %s" % err)

func _process(_delta: float) -> void:
	if server_url.is_empty():
		return
	ws.poll()
	var state := ws.get_ready_state()
	if state == WebSocketPeer.STATE_OPEN:
		if not is_open:
			is_open = true
			connected_changed.emit(true)
			send_json({"type": "auth", "uid": GameState.player_id})
		while ws.get_available_packet_count() > 0:
			var raw := ws.get_packet().get_string_from_utf8()
			var parsed = JSON.parse_string(raw)
			if typeof(parsed) == TYPE_DICTIONARY:
				server_message.emit(parsed)
	elif state == WebSocketPeer.STATE_CLOSED and is_open:
		is_open = false
		connected_changed.emit(false)

func send_json(data: Dictionary) -> void:
	if ws.get_ready_state() == WebSocketPeer.STATE_OPEN:
		ws.send_text(JSON.stringify(data))

func claim_tutorial_reward() -> void:
	var tx_id := "godot_tut_%d" % Time.get_unix_time_from_system()
	send_json({"type": "claim_tutorial_reward", "txId": tx_id})
