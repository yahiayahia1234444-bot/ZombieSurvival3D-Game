class_name AiGuideEngine
extends RefCounted
## Smart offline-first, live-context AI Guide engine (AR & EN) for Zombie Survival 3D (Godot 4.3).
## Mirrors the Android SmartAiGuideEngine: reads real GameState stats, returns text + mood,
## saves preferences to user://ai_guide_prefs.json, and wraps Godot 4.3 native TTS safely.

const PREFS_PATH := "user://ai_guide_prefs.json"

static func default_prefs() -> Dictionary:
	return {
		"lang_mode": "AUTO", # "AUTO", "AR", "EN"
		"voice_enabled": true,
		"speech_rate": 1.0,
		"auto_tips": false
	}

static func load_prefs() -> Dictionary:
	var prefs := default_prefs()
	if not FileAccess.file_exists(PREFS_PATH):
		return prefs
	var txt := FileAccess.get_file_as_string(PREFS_PATH)
	var parsed = JSON.parse_string(txt)
	if typeof(parsed) == TYPE_DICTIONARY:
		prefs["lang_mode"] = str(parsed.get("lang_mode", "AUTO"))
		prefs["voice_enabled"] = bool(parsed.get("voice_enabled", true))
		prefs["speech_rate"] = clampf(float(parsed.get("speech_rate", 1.0)), 0.75, 1.35)
		prefs["auto_tips"] = bool(parsed.get("auto_tips", false))
	return prefs

static func save_prefs(prefs: Dictionary) -> void:
	var f := FileAccess.open(PREFS_PATH, FileAccess.WRITE)
	if f:
		f.store_string(JSON.stringify(prefs))
		f.close()

static func contains_arabic(text: String) -> bool:
	for i in range(text.length()):
		var cp := text.unicode_at(i)
		if cp >= 0x0600 and cp <= 0x06FF:
			return true
	return false

static func resolve_is_ar(query: String, lang_mode: String, game_is_ar: bool) -> bool:
	if lang_mode == "AR":
		return true
	if lang_mode == "EN":
		return false
	var q := query.strip_edges().to_lower()
	if q.is_empty():
		return game_is_ar
	if q in ["hello", "hi", "hey", "هلو", "هيلو", "هاي"]:
		return false
	if contains_arabic(q):
		return true
	for i in range(q.length()):
		var c := q.unicode_at(i)
		if (c >= 65 and c <= 90) or (c >= 97 and c <= 122):
			return false
	return game_is_ar

static func build_context(mag_ammo: int = 12) -> Dictionary:
	var eq := GameState.equipped_weapon
	var spec: Dictionary = GameState.WEAPON_CATALOG.get(eq, {})
	var cap := int(GameState.BACKPACK_CAPACITIES.get(GameState.backpack_tier, 35))
	var next_weapon := ""
	var next_weapon_cost := 999999
	for wid in GameState.WEAPON_CATALOG.keys():
		if not GameState.owned_weapons.has(wid):
			var ws: Dictionary = GameState.WEAPON_CATALOG[wid]
			var cost := int(ws.get("cost_cash", 0))
			if cost > 0 and cost <= GameState.cash and int(ws.get("cost_gems", 0)) <= GameState.gems and cost < next_weapon_cost:
				next_weapon = wid
				next_weapon_cost = cost
	return {
		"player_name": GameState.display_name,
		"player_id": GameState.player_id,
		"stage": GameState.highest_stage,
		"hp": GameState.hp,
		"max_hp": GameState.max_hp,
		"cash": GameState.cash,
		"gems": GameState.gems,
		"kills": GameState.total_kills,
		"equipped": eq,
		"weapon_ar": str(spec.get("name_ar", eq)),
		"weapon_en": str(spec.get("name_en", eq)),
		"weapon_dmg": int(spec.get("dmg", 0)),
		"mag_ammo": mag_ammo,
		"reserve_ammo": int(GameState.ammo_reserve.get(eq, 0)),
		"owned_count": GameState.owned_weapons.size(),
		"bag_tier": GameState.backpack_tier,
		"bag_cap": cap,
		"medkits": GameState.medkits,
		"grenades": GameState.grenades,
		"food": GameState.food_rations,
		"water": GameState.water_bottles,
		"scrap": GameState.scrap,
		"gunpowder": GameState.gunpowder,
		"herbs": GameState.herbs,
		"next_weapon": next_weapon
	}

static func welcome_reply(ctx: Dictionary, is_ar: bool) -> Dictionary:
	var hp_pct := int((float(ctx["hp"]) / maxf(1.0, float(ctx["max_hp"]))) * 100.0)
	var mood := "ALERT" if hp_pct <= 35 else "HAPPY"
	var text := ""
	if is_ar:
		text = "أهلاً %s! مرحلتك: %d | الصحة: %d/%d | السلاح: %s | المال: $%d | الجواهر: %d. اسألني عن الأسلحة، الزومبي، الحقيبة، المتجر، المهام، أو التحكم." % [
			ctx["player_name"], ctx["stage"], ctx["hp"], ctx["max_hp"], ctx["weapon_ar"], ctx["cash"], ctx["gems"]
		]
	else:
		text = "Hey %s! Stage %d | HP %d/%d | Weapon: %s | Cash: $%d | Gems: %d. Ask about weapons, zombies, bag, shop, quests, or controls." % [
			ctx["player_name"], ctx["stage"], ctx["hp"], ctx["max_hp"], ctx["weapon_en"], ctx["cash"], ctx["gems"]
		]
	return {"text": text, "mood": mood, "source": "OFFLINE"}

## Backwards-compatible wrapper + full live-context reply dictionary {"text", "mood", "source"}.
static func answer(query: String, is_ar: bool) -> String:
	return str(answer_with_context(query, build_context(), is_ar)["text"])

static func answer_with_context(query: String, ctx: Dictionary, is_ar: bool) -> Dictionary:
	var q := query.strip_edges().to_lower()
	if q.is_empty():
		return welcome_reply(ctx, is_ar)

	var text := ""
	var mood := "SPEAKING"

	if _has(q, ["وضع", "حالت", "تقرير", "ملخص", "status", "summary", "stats"]):
		mood = "ALERT" if int(ctx["hp"]) * 100 / maxi(1, int(ctx["max_hp"])) <= 35 else "SPEAKING"
		text = ("📊 حالتك المباشرة:\n• المرحلة: %d | القتلى: %d\n• الصحة: %d/%d | إسعاف: %d\n• السلاح: %s (%d/%d طلقة)\n• الرصيد: $%d | %d جواهر\n• الحقيبة: مستوى %d (سعة %d)" % [
			ctx["stage"], ctx["kills"], ctx["hp"], ctx["max_hp"], ctx["medkits"],
			ctx["weapon_ar"], ctx["mag_ammo"], ctx["reserve_ammo"], ctx["cash"], ctx["gems"], ctx["bag_tier"], ctx["bag_cap"]
		]) if is_ar else ("📊 Live Status:\n• Stage: %d | Kills: %d\n• HP: %d/%d | Medkits: %d\n• Weapon: %s (%d/%d ammo)\n• Balance: $%d | %d Gems\n• Bag: Tier %d (Cap %d)" % [
			ctx["stage"], ctx["kills"], ctx["hp"], ctx["max_hp"], ctx["medkits"],
			ctx["weapon_en"], ctx["mag_ammo"], ctx["reserve_ammo"], ctx["cash"], ctx["gems"], ctx["bag_tier"], ctx["bag_cap"]
		])
	elif _has(q, ["صح", "علاج", "دم", "طعام", "ماء", "hp", "heal", "medkit", "food", "water"]):
		var low := int(ctx["hp"]) * 100 / maxi(1, int(ctx["max_hp"])) <= 35
		mood = "ALERT" if low else "SPEAKING"
		text = ("❤️ الصحة: %d/%d | الإسعافات: %d | الطعام: %d | الماء: %d. افتح الحقيبة (B) لاستخدام الإسعاف (+55 HP)." % [
			ctx["hp"], ctx["max_hp"], ctx["medkits"], ctx["food"], ctx["water"]
		]) if is_ar else ("❤️ HP: %d/%d | Medkits: %d | Food: %d | Water: %d. Press B to open Bag and use a medkit (+55 HP)." % [
			ctx["hp"], ctx["max_hp"], ctx["medkits"], ctx["food"], ctx["water"]
		])
	elif _has(q, ["سلاح", "أسلح", "اسلح", "ذخير", "weapon", "gun", "ammo", "reload"]):
		mood = "ALERT" if int(ctx["reserve_ammo"]) == 0 and int(ctx["mag_ammo"]) == 0 else "SPEAKING"
		var nw := str(ctx["next_weapon"])
		var rec_ar := ""
		var rec_en := ""
		if not nw.is_empty():
			var ns: Dictionary = GameState.WEAPON_CATALOG[nw]
			rec_ar = " يمكنك شراء %s الآن بـ $%d!" % [ns["name_ar"], ns["cost_cash"]]
			rec_en = " You can afford %s right now for $%d!" % [ns["name_en"], ns["cost_cash"]]
		text = ("🔫 سلاحك الحالي: %s (ضرر %d • ذخيرة %d/%d). تمتلك %d أسلحة. اضغط R لإعادة التعبئة.%s" % [
			ctx["weapon_ar"], ctx["weapon_dmg"], ctx["mag_ammo"], ctx["reserve_ammo"], ctx["owned_count"], rec_ar
		]) if is_ar else ("🔫 Equipped: %s (DMG %d • Ammo %d/%d). Owned: %d. Press R to reload.%s" % [
			ctx["weapon_en"], ctx["weapon_dmg"], ctx["mag_ammo"], ctx["reserve_ammo"], ctx["owned_count"], rec_en
		])
	elif _has(q, ["حقيب", "شنط", "مخزون", "ترتيب", "صناع", "bag", "backpack", "inventory", "craft", "scrap"]):
		text = ("🎒 حقيبتك مستوى %d (سعة %d). الموارد: خردة %d | بارود %d | أعشاب %d. اضغط B لفتح الحقيبة وإدارة مستلزماتك." % [
			ctx["bag_tier"], ctx["bag_cap"], ctx["scrap"], ctx["gunpowder"], ctx["herbs"]
		]) if is_ar else ("🎒 Backpack Tier %d (Cap %d). Materials: Scrap %d | Gunpowder %d | Herbs %d. Press B to manage gear." % [
			ctx["bag_tier"], ctx["bag_cap"], ctx["scrap"], ctx["gunpowder"], ctx["herbs"]
		])
	elif _has(q, ["متجر", "شراء", "مال", "كاش", "جواهر", "shop", "buy", "cash", "gem"]):
		var nw := str(ctx["next_weapon"])
		mood = "HAPPY" if not nw.is_empty() else "SPEAKING"
		var tip_ar := (" يمكنك شراء %s الآن!" % GameState.WEAPON_CATALOG[nw]["name_ar"]) if not nw.is_empty() else ""
		var tip_en := (" You can buy %s now!" % GameState.WEAPON_CATALOG[nw]["name_en"]) if not nw.is_empty() else ""
		text = ("🛒 رصيدك: $%d كاش و%d جواهر. افتح المتجر لشراء أسلحة أقوى وترقية ترسانتك.%s" % [
			ctx["cash"], ctx["gems"], tip_ar
		]) if is_ar else ("🛒 Balance: $%d Cash & %d Gems. Open Shop to unlock stronger weapons.%s" % [
			ctx["cash"], ctx["gems"], tip_en
		])
	elif _has(q, ["زومبي", "وحش", "بوس", "زعيم", "zombie", "boss"]):
		mood = "TIP"
		text = "🧟 استهدف الرأس لضرر أعلى! حافظ على المسافة من الزومبي السريع والعمالقة، واستخدم القنابل ضد الحشود." if is_ar else "🧟 Aim for the head for bonus damage! Kite runners and titans, and use grenades against clusters."
	elif _has(q, ["حرك", "تحكم", "كاميرا", "wasd", "move", "sprint", "jump", "control", "aim"]):
		mood = "TIP"
		text = "🎮 استخدم WASD للتحرك، Shift للركض، Space للقفز، R لإعادة التعبئة، B للحقيبة، والفأرة للتصويب والإطلاق." if is_ar else "🎮 Use WASD to move, Shift to sprint, Space to jump, R to reload, B for Bag, and Mouse to aim & fire."
	elif _has(q, ["مرحل", "مهم", "خطة", "stage", "mission", "quest", "plan"]):
		mood = "TIP"
		text = ("🎯 خطة المرحلة %d: ابقَ متحركاً، التقط صناديق الكنز والذخيرة، وراجع أسلحتك (%s) وإسعافاتك (%d)." % [
			ctx["stage"], ctx["weapon_ar"], ctx["medkits"]
		]) if is_ar else ("🎯 Stage %d Plan: Stay mobile, loot glowing supply chests, and check your %s and %d medkits." % [
			ctx["stage"], ctx["weapon_en"], ctx["medkits"]
		])
	elif _has(q, ["مكاف", "تدريب", "تعليم", "reward", "tutorial"]):
		mood = "HAPPY"
		text = "🎓 تكسب +$500 و+10 جواهر مرة واحدة فقط عند إكمال التدريب لأول مرة. الإعادة من الزر للتعلم فقط دون مكافأة مكررة." if is_ar else "🎓 Completing the tutorial awards +$500 Cash and +10 Gems once only. Replays award zero duplicates."
	elif _has(q, ["جرافيك", "graphic", "fps", "shadow", "ultra", "low"]):
		mood = "TIP"
		text = "⚙️ اختر Low أو Med أو High أو Ultra أو Auto أعلى اليمين لضبط الظلال والضباب والأداء، واضغط F11 لملء الشاشة." if is_ar else "⚙️ Use Low, Med, High, Ultra, or Auto (top-right) to tune shadows, fog, and FPS, and F11 for fullscreen."
	elif _has(q, ["مرحبا", "مرحباً", "أهلا", "اهلا", "سلام", "هلو", "هيلو", "هاي", "شكرا", "hi", "hello", "hey", "thanks"]):
		mood = "HAPPY"
		if _has(q, ["شكرا", "thanks"]):
			text = "على الرحب والسعة! أنا جاهز لمساعدتك دائماً." if is_ar else "You're welcome! I'm always here when you need help."
		else:
			text = "مرحباً! كيف يمكنني مساعدتك؟" if is_ar else "Hello! How can I help you?"
	else:
		mood = "TIP"
		text = ("أنت في المرحلة %d بسلاح %s ($%d كاش). اسألني عن: حالتي، الأسلحة، الزومبي، الحقيبة، المتجر، المهام، أو التحكم." % [
			ctx["stage"], ctx["weapon_ar"], ctx["cash"]
		]) if is_ar else ("You're in Stage %d with %s ($%d cash). Ask about: status, weapons, zombies, bag, shop, quests, or controls." % [
			ctx["stage"], ctx["weapon_en"], ctx["cash"]
		])
	return {"text": text, "mood": mood, "source": "OFFLINE"}

static func speak_tts(text: String, is_ar: bool, rate: float = 1.0) -> bool:
	var lang_prefix := "ar" if is_ar else "en"
	var voices := DisplayServer.tts_get_voices_for_language(lang_prefix)
	if voices.is_empty():
		return false
	DisplayServer.tts_stop()
	DisplayServer.tts_speak(text, voices[0], 50, 1.0, clampf(rate, 0.75, 1.35))
	return true

static func _has(q: String, words: Array) -> bool:
	for w in words:
		if q.contains(str(w)):
			return true
	return false
