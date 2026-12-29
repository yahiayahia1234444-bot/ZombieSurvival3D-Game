extends Node
## 7-Stage, 18-Step Free Fire & FIFA-inspired Interactive Tutorial Manager (Godot 4.3).
## Enforces real action gates, real UI target IDs, 3D beacon guidance, auto-advance feedback,
## permanent hiding after completion, and a strict one-time reward gate.

signal step_changed(step: Dictionary, index: int, total: int, ready: bool)
signal action_completed(step: Dictionary, index: int)
signal tutorial_finished(reward_granted: bool, is_replay: bool)
signal tutorial_visibility_changed(visible: bool)
signal request_close_modals
signal request_training_prep(prep_kind: String)

const REWARD_CASH := 500
const REWARD_GEMS := 10
const AUTO_ADVANCE_DELAY := 0.55

const STAGES := [
	{"id": 1, "ar": "القوائم", "en": "Menus"},
	{"id": 2, "ar": "المتجر والسلاح", "en": "Shop & Gun"},
	{"id": 3, "ar": "الحركة والكاميرا", "en": "Move & Look"},
	{"id": 4, "ar": "التصويب والنار", "en": "Aim & Fire"},
	{"id": 5, "ar": "الحقيبة والموارد", "en": "Bag & Craft"},
	{"id": 6, "ar": "القتال والزومبي", "en": "Combat"}
]

const STEPS := [
	# Stage 1 — Menus & Orientation
	{
		"id": "s1_welcome", "stage": 1, "action": "CONFIRM", "target": "hud_player_info", "fallback": "",
		"nav": "", "gesture": "TAP", "shape": "ROUND_RECT", "light_dim": false, "close_modals": true, "prep": "",
		"title_ar": "أهلاً بك في التدريب الاحترافي", "title_en": "Welcome to Training",
		"desc_ar": "هنا ترى الصحة والذخيرة والكاش والجواهر. اضغط «ابدأ التدريب» للانطلاق!",
		"desc_en": "Here you see HP, Ammo, Cash, and Gems. Tap Start Training to begin!"
	},
	{
		"id": "s1_menu", "stage": 1, "action": "OPEN_MENU", "target": "btn_main_menu", "fallback": "",
		"nav": "", "gesture": "TAP", "shape": "CIRCLE", "light_dim": false, "close_modals": true, "prep": "",
		"title_ar": "القائمة الرئيسية", "title_en": "Main Menu",
		"desc_ar": "اضغط على زر القائمة لفتح الملف الشخصي وخيارات اللعب السريع.",
		"desc_en": "Tap Menu to access your profile and quick game options."
	},
	{
		"id": "s1_events", "stage": 1, "action": "OPEN_EVENTS", "target": "btn_events", "fallback": "",
		"nav": "", "gesture": "TAP", "shape": "CIRCLE", "light_dim": false, "close_modals": true, "prep": "",
		"title_ar": "الأحداث والفعاليات", "title_en": "Events & Daily",
		"desc_ar": "اضغط زر الأحداث لاكتشاف التحديات والمكافآت اليومية.",
		"desc_en": "Tap Events to explore active challenges and daily supplies."
	},
	{
		"id": "s1_settings", "stage": 1, "action": "OPEN_SETTINGS", "target": "btn_settings", "fallback": "",
		"nav": "", "gesture": "TAP", "shape": "CIRCLE", "light_dim": false, "close_modals": true, "prep": "",
		"title_ar": "الإعدادات والرسومات", "title_en": "Settings & Graphics",
		"desc_ar": "اضغط الإعدادات لضبط جودة الرسومات واللغة وحساسية التحكم.",
		"desc_en": "Tap Settings to adjust graphics quality, language, and sensitivity."
	},
	# Stage 2 — Shop & First Weapon
	{
		"id": "s2_open_shop", "stage": 2, "action": "OPEN_SHOP", "target": "btn_shop", "fallback": "",
		"nav": "", "gesture": "TAP", "shape": "ROUND_RECT", "light_dim": false, "close_modals": true, "prep": "",
		"title_ar": "افتح المتجر", "title_en": "Open Shop",
		"desc_ar": "اضغط على المتجر لتصفح الأسلحة وشراء سلاحك الأول.",
		"desc_en": "Tap Shop to browse weapons and buy your first upgrade."
	},
	{
		"id": "s2_buy_weapon", "stage": 2, "action": "BUY_OR_EQUIP_WEAPON", "target": "btn_shop_first_buy", "fallback": "btn_shop",
		"nav": "", "gesture": "TAP", "shape": "ROUND_RECT", "light_dim": false, "close_modals": false, "prep": "",
		"title_ar": "اشترِ وجهّز أول سلاح", "title_en": "Buy & Equip Weapon",
		"desc_ar": "اضغط زر الشراء أو التجهيز للحصول على البندقية التكتيكية!",
		"desc_en": "Tap Buy or Equip to unlock and equip the Tactical Shotgun!"
	},
	# Stage 3 — Movement, Camera, Sprint, Jump
	{
		"id": "s3_move", "stage": 3, "action": "MOVE", "target": "hud_joystick", "fallback": "",
		"nav": "LOOT", "gesture": "JOYSTICK", "shape": "CIRCLE", "light_dim": true, "close_modals": true, "prep": "RESET_LOOT",
		"title_ar": "الحركة بعصا التحكم", "title_en": "Move with Joystick",
		"desc_ar": "اسحب عصا التحكم (أو WASD) وتوجّه نحو صندوق الإمداد المضيء.",
		"desc_en": "Drag the joystick (or WASD) and move toward the glowing supply crate."
	},
	{
		"id": "s3_look", "stage": 3, "action": "LOOK", "target": "hud_look_area", "fallback": "",
		"nav": "", "gesture": "SWIPE", "shape": "ROUND_RECT", "light_dim": true, "close_modals": true, "prep": "",
		"title_ar": "تحريك الكاميرا", "title_en": "Rotate Camera",
		"desc_ar": "اسحب يمين الشاشة (أو بالزر الأيمن للفأرة) لتدوير الكاميرا.",
		"desc_en": "Swipe the right side (or hold Right-Click) to look around."
	},
	{
		"id": "s3_sprint", "stage": 3, "action": "SPRINT", "target": "btn_sprint", "fallback": "",
		"nav": "LOOT", "gesture": "TAP", "shape": "CIRCLE", "light_dim": true, "close_modals": true, "prep": "",
		"title_ar": "الركض السريع", "title_en": "Sprint Boost",
		"desc_ar": "اضغط زر الركض (أو Shift) مع الحركة للانطلاق بسرعة!",
		"desc_en": "Tap Sprint (or hold Shift) while moving to dash faster!"
	},
	{
		"id": "s3_jump", "stage": 3, "action": "JUMP", "target": "btn_jump", "fallback": "",
		"nav": "", "gesture": "TAP", "shape": "CIRCLE", "light_dim": true, "close_modals": true, "prep": "",
		"title_ar": "القفز", "title_en": "Jump",
		"desc_ar": "اضغط زر القفز (أو Space) لتجاوز العوائق بسهولة.",
		"desc_en": "Tap Jump (or press Space) to leap over obstacles."
	},
	# Stage 4 — Aim, Fire, Reload
	{
		"id": "s4_aim", "stage": 4, "action": "AIM", "target": "btn_aim", "fallback": "",
		"nav": "ZOMBIE", "gesture": "TAP", "shape": "CIRCLE", "light_dim": true, "close_modals": true, "prep": "ENSURE_ZOMBIE",
		"title_ar": "التصويب (ADS)", "title_en": "Aim Down Sights",
		"desc_ar": "اضغط زر التصويب لتقريب المنظار نحو الزومبي المضيء.",
		"desc_en": "Tap Aim to zoom in and steady your reticle on the zombie."
	},
	{
		"id": "s4_fire", "stage": 4, "action": "FIRE", "target": "btn_fire", "fallback": "",
		"nav": "ZOMBIE", "gesture": "TAP", "shape": "CIRCLE", "light_dim": true, "close_modals": true, "prep": "ENSURE_ZOMBIE",
		"title_ar": "إطلاق النار", "title_en": "Fire Weapon",
		"desc_ar": "وجّه نحو الهدف واضغط زر الإطلاق (أو النقر الأيسر)!",
		"desc_en": "Aim at the target and tap Fire (or Left-Click)!"
	},
	{
		"id": "s4_reload", "stage": 4, "action": "RELOAD", "target": "btn_reload", "fallback": "",
		"nav": "", "gesture": "TAP", "shape": "CIRCLE", "light_dim": true, "close_modals": true, "prep": "ENSURE_NEED_RELOAD",
		"title_ar": "إعادة التلقيم", "title_en": "Reload Magazine",
		"desc_ar": "اضغط زر التلقيم (أو R) لتعبئة مخزن سلاحك فوراً.",
		"desc_en": "Tap Reload (or press R) to refill your magazine."
	},
	# Stage 5 — Backpack, Medkits, Ammo, Resources
	{
		"id": "s5_open_bag", "stage": 5, "action": "OPEN_BAG", "target": "btn_bag", "fallback": "",
		"nav": "", "gesture": "TAP", "shape": "ROUND_RECT", "light_dim": false, "close_modals": true, "prep": "PREP_MEDKIT",
		"title_ar": "افتح الحقيبة", "title_en": "Open Backpack",
		"desc_ar": "اضغط الحقيبة (أو B) لاستخدام الأدوية والذخيرة والموارد.",
		"desc_en": "Tap Bag (or press B) to manage medkits, ammo, and resources."
	},
	{
		"id": "s5_medkit", "stage": 5, "action": "USE_MEDKIT", "target": "btn_bag_medkit", "fallback": "btn_bag",
		"nav": "", "gesture": "TAP", "shape": "ROUND_RECT", "light_dim": false, "close_modals": false, "prep": "PREP_MEDKIT",
		"title_ar": "استخدام الإسعافات", "title_en": "Use Medkit",
		"desc_ar": "انخفضت صحتك للتدريب! اضغط «استخدام الإسعاف» لاستعادتها.",
		"desc_en": "Your HP dropped for practice! Tap Use Medkit to heal up."
	},
	{
		"id": "s5_craft_ammo", "stage": 5, "action": "CRAFT_AMMO", "target": "btn_bag_craft_ammo", "fallback": "btn_bag",
		"nav": "", "gesture": "TAP", "shape": "ROUND_RECT", "light_dim": false, "close_modals": false, "prep": "PREP_CRAFT",
		"title_ar": "الذخيرة والموارد", "title_en": "Craft Ammo from Loot",
		"desc_ar": "استخدم الخردة والبارود واضغط «صناعة ذخيرة» لتزويد سلاحك!",
		"desc_en": "Use Scrap & Gunpowder: tap Craft Ammo to resupply your gun!"
	},
	# Stage 6 — Combat & Weapon Switching
	{
		"id": "s6_switch_wpn", "stage": 6, "action": "SWITCH_WEAPON", "target": "hud_weapon_slots", "fallback": "",
		"nav": "ZOMBIE", "gesture": "TAP", "shape": "ROUND_RECT", "light_dim": true, "close_modals": true, "prep": "ENSURE_ZOMBIE",
		"title_ar": "تبديل الأسلحة", "title_en": "Switch Weapons",
		"desc_ar": "اضغط على سلاح آخر في شريط الأسلحة لاختيار السلاح المناسب للقتال.",
		"desc_en": "Tap a weapon slot below to switch weapons during combat."
	},
	{
		"id": "s6_kill_zombie", "stage": 6, "action": "KILL", "target": "btn_fire", "fallback": "",
		"nav": "ZOMBIE", "gesture": "COMBAT", "shape": "CIRCLE", "light_dim": true, "close_modals": true, "prep": "ENSURE_ZOMBIE",
		"title_ar": "اقضِ على الزومبي!", "title_en": "Defeat the Zombie!",
		"desc_ar": "واجه الزومبي المضيء واقضِ عليه لإتمام التدريب واستلام المكافأة!",
		"desc_en": "Eliminate the glowing zombie to complete training & claim your reward!"
	}
]

var active: bool = false
var is_replay: bool = false
var current_index: int = 0
var step_ready: bool = false
var _auto_timer: float = -1.0

func _ready() -> void:
	set_process(true)
	if not GameState.tutorial_completed and not GameState.tutorial_skipped and not GameState.tutorial_reward_claimed and not GameState.is_veteran_profile():
		active = true
		is_replay = false
		current_index = clampi(GameState.tutorial_step, 0, STEPS.size() - 1)
		_activate_current_step()
		tutorial_visibility_changed.emit(true)
	else:
		active = false
		tutorial_visibility_changed.emit(false)

func _process(delta: float) -> void:
	if _auto_timer > 0.0:
		_auto_timer -= delta
		if _auto_timer <= 0.0:
			_auto_timer = -1.0
			if active and step_ready:
				next_step()

func current_step() -> Dictionary:
	if current_index >= 0 and current_index < STEPS.size():
		return STEPS[current_index]
	return {}

func current_stage_info() -> Dictionary:
	var st := int(current_step().get("stage", 1))
	for info in STAGES:
		if int(info["id"]) == st:
			return info
	return STAGES[0]

func current_nav_kind() -> String:
	if not active:
		return ""
	return str(current_step().get("nav", ""))

func current_action_name() -> String:
	if not active:
		return ""
	return str(current_step().get("action", ""))

func is_action_allowed_now(action_name: String) -> bool:
	if not active:
		return true
	return current_action_name() == action_name

func report_action(action_name: String) -> void:
	if not active or step_ready:
		return
	var step := current_step()
	if str(step.get("action", "")) == action_name:
		step_ready = true
		action_completed.emit(step, current_index)
		step_changed.emit(step, current_index, STEPS.size(), true)
		if action_name != "CONFIRM":
			_auto_timer = AUTO_ADVANCE_DELAY

func next_step() -> void:
	if not active:
		return
	_auto_timer = -1.0
	var step := current_step()
	if not step_ready and str(step.get("action", "")) != "CONFIRM":
		return
	current_index += 1
	if current_index >= STEPS.size():
		_complete()
		return
	if not is_replay:
		GameState.tutorial_step = max(GameState.tutorial_step, current_index)
		GameState.save_game()
	_activate_current_step()

func _activate_current_step() -> void:
	var step := current_step()
	step_ready = (str(step.get("action", "")) == "CONFIRM")
	_auto_timer = -1.0
	if bool(step.get("close_modals", false)):
		request_close_modals.emit()
	var prep := str(step.get("prep", ""))
	if not prep.is_empty():
		request_training_prep.emit(prep)
	step_changed.emit(step, current_index, STEPS.size(), step_ready)

func skip_tutorial() -> void:
	_auto_timer = -1.0
	active = false
	if not is_replay:
		GameState.tutorial_skipped = true
		GameState.save_game()
	is_replay = false
	tutorial_visibility_changed.emit(false)

func replay_tutorial() -> void:
	_auto_timer = -1.0
	active = true
	is_replay = true
	current_index = 0
	tutorial_visibility_changed.emit(true)
	_activate_current_step()

func _complete() -> void:
	_auto_timer = -1.0
	active = false
	var granted := false
	if not is_replay and not GameState.tutorial_reward_claimed:
		granted = true
		GameState.cash += REWARD_CASH
		GameState.gems += REWARD_GEMS
		GameState.tutorial_completed = true
		GameState.tutorial_reward_claimed = true
		GameState.tutorial_step = STEPS.size() - 1
		GameState.save_game()
		NetworkClient.claim_tutorial_reward()
	var replay_flag := is_replay
	is_replay = false
	tutorial_visibility_changed.emit(false)
	tutorial_finished.emit(granted, replay_flag)
