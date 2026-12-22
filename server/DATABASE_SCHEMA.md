# Zombie Survival 3D — Normalized Database Schema

This schema maps the live Firebase Firestore collections (`firestore.rules`) and the dedicated Node.js WebSocket server (`server/index.js`) persistence model to a normalized relational/document structure.

## 1. `accounts`
- `uid` (PK, string): Firebase Auth UID or server-verified provider UID (`fb_<id>`).
- `player_id` (UNIQUE, immutable, string): Stable format `ZS-XXXXXXXX` generated once on account creation.
- `auth_providers` (array/table): `google.com`, `facebook.com`, etc.
- `facebook_id` (UNIQUE nullable, string): Verified strictly server-side via Meta Graph API `debug_token`.
- `created_at` (timestamp), `updated_at` (timestamp).

## 2. `player_profiles`
- `uid` (PK/FK -> `accounts.uid`).
- `display_name` (string, max 40), `photo_url` (https URL, max 500).
- `selected_gender` (`BOY` | `GIRL`), `selected_character` (`CharacterPreset`).
- `cash` (int >= 0), `gems` (int >= 0), `highest_stage` (int 1..400).
- `primary_weapon_slot` (enum `WeaponId`), `secondary_weapon_slot` (nullable enum `WeaponId`), `active_slot` (int 1..2).
- `backpack_tier` (int 1..4), `daily_streak` (int), `last_daily_claim_day` (long).
- `total_kills`, `bosses_defeated`, `pvp_wins`, `pvp_score`.
- `graphics_quality` (`LOW` | `MEDIUM`), `sound_enabled` (bool), `vibration_enabled` (bool), `language` (`AR` | `EN`).

## 3. `stage_progress`
- Composite PK: `(uid, stage_number)` where `stage_number` in `1..400`.
- `chapter_number` (1..8), `first_cleared_at` (timestamp), `boss_defeated` (bool).
- Represented in Firestore as bounded lists `clearedStages` (max 400) and `bossDefeatedStages` (max 80).

## 4. `replay_reward_locks`
- Composite PK: `(uid, stage_number)`.
- Enforces the **0-reward replay rule**: once a stage is recorded here, clearing it again returns `replay = true, cashAdded = 0, gemsAdded = 0`.
- Offline-to-cloud merge (`LocalSaveStore.mergeOfflineAndCloud`) performs a duplicate-free set union on cleared stages so rewards are never duplicated.

## 5. `inventory`
- `uid` (PK/FK -> `accounts.uid`).
- `owned_weapons` (set of `WeaponId`), `weapon_upgrades` (map `weapon -> { DAMAGE, FIRE_RATE, MAG_SIZE, RELOAD_SPEED }` levels 1..8).
- `ammo_reserve` (map `weapon -> count`).
- `medkits`, `grenades`, `scrap`, `gunpowder`, `herbs`, `electronics`, `rare_parts`, `treasures`.
- **Non-destructive overflow rule**: if `used_slots > backpack_capacity`, no items are ever automatically deleted. New loot is blocked until space is freed or the backpack is upgraded.

## 6. `friends`
- Composite PK: `(uid, friend_uid)` (bidirectional accepted relationship).
- `created_at` (timestamp).
- Presence (`ONLINE`, `IN_ROOM`, `IN_MATCH`, `OFFLINE`) is derived from live active WebSocket sockets — never hardcoded or simulated.

## 7. `friend_requests`
- Composite PK: `(from_uid, to_uid)`.
- `status` (`PENDING` | `ACCEPTED` | `REJECTED`), `created_at` (timestamp).
- Lookup supported by immutable `player_id` (`ZS-XXXXXXXX`) or `friend_code`.

## 8. `room_invites`
- `invite_id` (PK, string).
- `from_uid`, `to_uid`, `room_id`, `invite_code`, `mode` (`COOP` | `PVP`), `stage` (1..400), `created_at`.
- Rejects cleanly with `FRIEND_OFFLINE` when target socket is not connected.

## 9. `match_results`
- `match_id` (PK, string), `mode` (`COOP` | `PVP`), `pvp_format` (`SOLO` | `TEAM`), `stage` (1..400).
- `member_uids` (list, max 4), `winner_uid` (nullable), `shared_score` (int).
- **Rule**: `PVP` matches strictly spawn **0 zombies**.
