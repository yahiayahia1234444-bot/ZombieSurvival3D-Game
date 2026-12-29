class_name SmartVoiceAI
extends Node
## Trilingual (AR / FR / EN) Smart Voice AI controller with:
## - Auto-detection of device language AND per-utterance speaker language (speaker wins!)
## - Online mode via server-side /api/ai-voice proxy (NO API keys embedded in APK/client!)
## - Independent Offline trilingual engine reading live GameState telemetry
## - Seamless Online <-> Offline fallback without repeating active sentences or cutting speech
## - Optional local pre-recorded instruction clip playback (res://assets/audio/voice/<lang>/<key>.ogg)
## - Clean VoiceBus channel routed through AudioManager3D

signal reply_ready(text: String, lang: String, source: String, mood: String)
signal status_changed(online_mode: bool, detected_lang: String)
signal speaking_changed(is_speaking: bool)

var is_online: bool = false
var detected_lang: String = "AR"
var conversation_history: Array = [] # last 8 turns
var _pending_request: HTTPRequest = null
var _last_reply_hash: String = ""
var _voice_player: AudioStreamPlayer = null
var _speaking: bool = false

func _ready() -> void:
	detected_lang = GameState.language if GameState.language in ["AR", "FR", "EN"] else GameState.detect_device_language()
	var bus_idx := AudioServer.get_bus_index("VoiceAI")
	if bus_idx == -1:
		bus_idx = AudioServer.bus_count
		AudioServer.add_bus(bus_idx)
		AudioServer.set_bus_name(bus_idx, "VoiceAI")
	_voice_player = AudioStreamPlayer.new()
	_voice_player.bus = "VoiceAI"
	_voice_player.finished.connect(func():
		if not DisplayServer.tts_is_speaking():
			_speaking = false
			speaking_changed.emit(false)
	)
	add_child(_voice_player)
	status_changed.emit(is_online, detected_lang)

func _process(_delta: float) -> void:
	if _speaking:
		var player_active := (_voice_player != null and _voice_player.playing)
		if not player_active and not DisplayServer.tts_is_speaking():
			_speaking = false
			speaking_changed.emit(false)

func detect_utterance_language(text: String) -> String:
	var q := text.strip_edges().to_lower()
	if q.is_empty():
		return GameState.language if GameState.language in ["AR", "FR", "EN"] else GameState.detect_device_language()
	# 1. Arabic script check
	for i in range(q.length()):
		var cp := q.unicode_at(i)
		if cp >= 0x0600 and cp <= 0x06FF:
			if q in ["هلو", "هيلو", "هاي"]:
				return "EN"
			return "AR"
	# 2. French diacritics & common tokens
	var fr_marks := ["é", "è", "ê", "à", "ç", "ù", "ô", "î", "œ"]
	for ch in fr_marks:
		if q.contains(ch):
			return "FR"
	var fr_words := ["bonjour", "salut", "merci", "comment", "arme", "armes", "sac", "boutique", "salle", "amis", "mission", "aide", "santé", "munition"]
	for w in fr_words:
		if q.contains(w):
			return "FR"
	# 3. Default to English for Latin text, else device/UI language
	for i in range(q.length()):
		var c := q.unicode_at(i)
		if (c >= 65 and c <= 90) or (c >= 97 and c <= 122):
			return "EN"
	return GameState.language

func ask(query: String, mag_ammo: int = 12, speak_out: bool = true) -> void:
	if not GameState.voice_ai_enabled:
		return
	var lang := detect_utterance_language(query)
	detected_lang = lang
	status_changed.emit(is_online, detected_lang)

	var trimmed := query.strip_edges()
	if not trimmed.is_empty():
		conversation_history.append({"role": "user", "text": trimmed, "lang": lang})
		if conversation_history.size() > 8:
			conversation_history.pop_front()

	# Try Online server proxy ONLY if user configured server URL (zero API keys in APK!)
	var base := GameState.voice_ai_server_url.strip_edges().trim_suffix("/")
	if not base.is_empty():
		_try_online_query(base, trimmed, lang, mag_ammo, speak_out)
	else:
		_respond_offline(trimmed, lang, mag_ammo, speak_out)

func _try_online_query(base_url: String, query: String, lang: String, mag_ammo: int, speak_out: bool) -> void:
	if _pending_request != null and is_instance_valid(_pending_request):
		_pending_request.queue_free()
	_pending_request = HTTPRequest.new()
	_pending_request.timeout = 4.5
	add_child(_pending_request)
	var ctx := AiGuideEngine.build_context(mag_ammo)
	var body := JSON.stringify({"query": query, "lang": lang, "context": ctx, "history": conversation_history})
	_pending_request.request_completed.connect(func(result: int, code: int, _headers: PackedStringArray, resp_body: PackedByteArray):
		var used_online := false
		if result == HTTPRequest.RESULT_SUCCESS and code == 200:
			var parsed = JSON.parse_string(resp_body.get_string_from_utf8())
			if typeof(parsed) == TYPE_DICTIONARY and bool(parsed.get("ok", false)):
				var reply_txt := str(parsed.get("reply", "")).strip_edges()
				if not reply_txt.is_empty():
					used_online = true
					is_online = true
					status_changed.emit(true, detected_lang)
					_deliver_reply(reply_txt, lang, "ONLINE_AI", "SPEAKING", speak_out)
		if not used_online:
			is_online = false
			status_changed.emit(false, detected_lang)
			_respond_offline(query, lang, mag_ammo, speak_out)
		if _pending_request:
			_pending_request.queue_free()
			_pending_request = null
	)
	var err := _pending_request.request(base_url + "/api/ai-voice", ["Content-Type: application/json"], HTTPClient.METHOD_POST, body)
	if err != OK:
		is_online = false
		status_changed.emit(false, detected_lang)
		_respond_offline(query, lang, mag_ammo, speak_out)

func _respond_offline(query: String, lang: String, mag_ammo: int, speak_out: bool) -> void:
	var ctx := AiGuideEngine.build_context(mag_ammo)
	var res := answer_offline_trilingual(query, ctx, lang)
	_deliver_reply(str(res["text"]), lang, "OFFLINE", str(res["mood"]), speak_out)

func _deliver_reply(text: String, lang: String, source: String, mood: String, speak_out: bool) -> void:
	var h := "%s|%s" % [lang, text]
	if h == _last_reply_hash:
		return # avoid repeating identical sentence during Online/Offline transition
	_last_reply_hash = h
	conversation_history.append({"role": "assistant", "text": text, "lang": lang})
	if conversation_history.size() > 8:
		conversation_history.pop_front()
	reply_ready.emit(text, lang, source, mood)
	if _speaking and not DisplayServer.tts_is_speaking() and not (_voice_player and _voice_player.playing):
		_speaking = false
		speaking_changed.emit(false)
	if speak_out:
		speak_text(text, lang)

func answer_offline_trilingual(query: String, ctx: Dictionary, lang: String) -> Dictionary:
	if lang == "AR" or lang == "EN":
		var q := query.strip_edges().to_lower()
		# Extra answers for new features (rooms, PVP, Co-op, back weapon, missions, weather, customization)
		if _contains_any(q, ["غرف", "لوبي", "أونلاين", "صديق", "دعو", "pvp", "co-op", "coop", "room", "lobby", "invite", "friend"]):
			var t := "🌐 افتح زر «اللوبي» لعرض الغرف العامة المفتوحة (PVP 1v1 حتى 4v4 وCo-op) أو إنشاء غرفة خاصة برمز دخول ودعوة أصدقائك، كما يمكنك البدء قبل اكتمال العدد." if lang == "AR" else "🌐 Open Lobby to browse ALL public rooms (PVP 1v1–4v4 & Co-op), create a private PIN room, invite friends, and start before the room is full."
			return {"text": t, "mood": "TIP"}
		if _contains_any(q, ["ظهر", "تبديل", "سلاحين", "back", "holster", "slot", "swap"]):
			var back_w := GameState.get_back_weapon()
			var bw_txt := back_w if not back_w.is_empty() else ("فارغ" if lang == "AR" else "Empty")
			var t := ("🔫 السلاح باليد: %s | السلاح على الظهر: %s. اضغط على شريط الأسلحة بالأسفل للتبديل بسلاسة!" % [ctx["weapon_ar"], bw_txt]) if lang == "AR" else ("🔫 Active: %s | Mounted on back: %s. Tap the weapon bar below to swap!" % [ctx["weapon_en"], bw_txt])
			return {"text": t, "mood": "SPEAKING"}
		if _contains_any(q, ["مهم", "مهام", "mission", "quest"]):
			var t := "📋 افتح قسم «المهام» داخل اللوبي لمتابعة المهام اليومية والأسبوعية واستلام مكافآت الكاش والجواهر." if lang == "AR" else "📋 Open Missions inside Lobby to track Daily/Weekly goals and claim Cash & Gem rewards."
			return {"text": t, "mood": "HAPPY"}
		if _contains_any(q, ["طقس", "مطر", "ليل", "نهار", "weather", "rain", "night", "storm"]):
			var t := "🌦️ يمكنك تغيير الطقس (صافي، ضباب، مطر، عاصفة أو تلقائي) من الإعدادات، مع دورة ليل ونهار وإنارة شوارع تلقائية." if lang == "AR" else "🌦️ Change weather (Clear, Fog, Rain, Storm, or Auto) in Settings, complete with day/night cycle and streetlamps."
			return {"text": t, "mood": "TIP"}
		return AiGuideEngine.answer_with_context(query, ctx, lang == "AR")

	# French offline brain
	var fq := query.strip_edges().to_lower()
	if _contains_any(fq, ["bonjour", "salut", "coucou", "hey"]):
		return {"text": "Bonjour ! Comment puis-je vous aider ?", "mood": "HAPPY"}
	if _contains_any(fq, ["arme", "fusil", "munition", "recharg"]):
		return {"text": "🔫 Arme active : %s (%d/%d balles). Appuyez sur R pour recharger ou sur la barre d'armes pour échanger avec l'arme dans le dos." % [ctx["weapon_en"], ctx["mag_ammo"], ctx["reserve_ammo"]], "mood": "SPEAKING"}
	if _contains_any(fq, ["sac", "soin", "santé", "ressource"]):
		return {"text": "🎒 Sac niveau %d (capacité %d). Kits de soin : %d | Ferraille : %d | Poudre : %d. Appuyez sur B pour ouvrir le sac." % [ctx["bag_tier"], ctx["bag_cap"], ctx["medkits"], ctx["scrap"], ctx["gunpowder"]], "mood": "SPEAKING"}
	if _contains_any(fq, ["boutique", "acheter", "argent", "gem"]):
		return {"text": "🛒 Solde : $%d et %d gemmes. Ouvrez la Boutique pour débloquer et équiper vos armes." % [ctx["cash"], ctx["gems"]], "mood": "HAPPY"}
	if _contains_any(fq, ["salle", "salon", "lobby", "ami", "invit", "pvp", "coop"]):
		return {"text": "🌐 Ouvrez le Lobby pour voir toutes les salles publiques (PVP 1v1 à 4v4 et Co-op), créer une salle privée et inviter vos amis.", "mood": "TIP"}
	if _contains_any(fq, ["mission", "quête"]):
		return {"text": "📋 Consultez les missions quotidiennes et hebdomadaires dans le Lobby pour gagner du cash et des gemmes.", "mood": "TIP"}
	if _contains_any(fq, ["merci"]):
		return {"text": "Avec plaisir ! Je suis toujours prêt à vous guider.", "mood": "HAPPY"}
	return {"text": "Vous êtes à l'étape %d (PV %d/%d, $%d). Demandez-moi des conseils sur les armes, le sac, les salles PVP/Co-op ou les missions !" % [ctx["stage"], ctx["hp"], ctx["max_hp"], ctx["cash"]], "mood": "TIP"}

func play_local_clip(clip_key: String, lang: String) -> bool:
	var path := "res://assets/audio/voice/%s/%s.ogg" % [lang.to_lower(), clip_key]
	if not ResourceLoader.exists(path):
		return false
	var stream := load(path)
	if stream is AudioStream and _voice_player:
		_voice_player.stream = stream
		_voice_player.volume_db = linear_to_db(maxf(0.001, GameState.voice_ai_volume))
		_voice_player.play()
		_speaking = true
		speaking_changed.emit(true)
		return true
	return false

func speak_text(text: String, lang: String) -> bool:
	if not GameState.voice_ai_enabled or text.strip_edges().is_empty():
		return false
	var prefix := "ar" if lang == "AR" else ("fr" if lang == "FR" else "en")
	var voices := DisplayServer.tts_get_voices_for_language(prefix)
	if voices.is_empty():
		return false
	DisplayServer.tts_stop()
	var vol := int(round(clampf(GameState.voice_ai_volume, 0.0, 1.0) * 100.0))
	DisplayServer.tts_speak(text, voices[0], vol, 1.0, clampf(GameState.voice_ai_rate, 0.75, 1.35))
	_speaking = true
	speaking_changed.emit(true)
	return true

func stop_voice() -> void:
	DisplayServer.tts_stop()
	if _voice_player and _voice_player.playing:
		_voice_player.stop()
	_speaking = false
	speaking_changed.emit(false)

func test_voice() -> void:
	var lang := GameState.language
	var msg := "مرحباً! نظام الصوت الذكي يعمل بنجاح." if lang == "AR" else ("Bonjour ! Le système vocal fonctionne correctement." if lang == "FR" else "Hello! The smart voice system is working clearly.")
	reply_ready.emit(msg, lang, "ONLINE_AI" if is_online else "OFFLINE", "HAPPY")
	speak_text(msg, lang)

func _contains_any(q: String, words: Array) -> bool:
	for w in words:
		if q.contains(str(w)):
			return true
	return false
