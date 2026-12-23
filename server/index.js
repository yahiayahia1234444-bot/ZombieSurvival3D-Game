/**
 * Zombie Survival 3D — Authoritative Multiplayer WebSocket Server (Co-op & PvP)
 *
 * Features:
 * - All 50 weapons & 6 characters matching Android GameModels.kt
 * - Server-authoritative economy, weapon ownership, upgrades, and replay 0-reward rule
 * - Multi-region rooms (eu-west, us-east, me-central, ap-south), invite codes, and friend codes
 * - Server-authoritative zombie spawning, movement ticks, HP/damage validation & hit sync
 * - HMAC-SHA256 session tokens (SESSION_SECRET env var) + optional Firebase ID token check
 * - Rate limiting, strict input/bounds sanitization, anti-cheat speed/HP checks
 * - Disconnect grace period (20s) with seamless token reconnect
 * - Path-confined JSON persistence under DATA_DIR
 *
 * Local Run:
 *   cd server && npm install && npm start
 */
const http = require("http");
const fs = require("fs");
const path = require("path");
const crypto = require("crypto");
const { WebSocketServer } = require("ws");

const PORT = parseInt(process.env.PORT || "8090", 10);
const HOST = process.env.HOST || "0.0.0.0";
const SESSION_SECRET = process.env.SESSION_SECRET || crypto.randomBytes(32).toString("hex");
const ALLOWED_ORIGIN = process.env.ALLOWED_ORIGIN || "*";
const DATA_DIR = path.resolve(process.env.DATA_DIR || path.join(__dirname, "data"));
const STATE_FILE = path.resolve(DATA_DIR, "state.json");
const DISCONNECT_GRACE_MS = parseInt(process.env.DISCONNECT_GRACE_MS || "20000", 10);
const TICK_INTERVAL_MS = parseInt(process.env.TICK_INTERVAL_MS || "250", 10);
const FACEBOOK_APP_ID = (process.env.FACEBOOK_APP_ID || "").trim();
const FACEBOOK_APP_SECRET = (process.env.FACEBOOK_APP_SECRET || "").trim();
const RATE_LIMIT_WINDOW_MS = 1000;
const RATE_LIMIT_MAX_MSGS = 45;
const WORLD_MIN_X = -320;
const WORLD_MAX_X = 440;
const WORLD_MIN_Z = -320;
const WORLD_MAX_Z = 320;
const MAX_ROOM_PLAYERS = 4;
const MAX_STAGE = 400;

const REGIONS = ["eu-west", "us-east", "me-central", "ap-south"];

const WEAPON_PRICES = {
  RED9: 0,
  SMG: 750,
  SHOTGUN: 950,
  MAGNUM: 1200,
  ASSAULT_RIFLE: 1550,
  TACTICAL_SHOTGUN: 1750,
  MACHINE_GUN: 1850,
  SNIPER: 2400,
  PLASMA_RIFLE: 3400,
  BAZOOKA: 4200,
  GLOCK_19: 350,
  BERETTA_M9: 520,
  USP_TACTICAL: 880,
  P226_VIPER: 1100,
  DESERT_EAGLE: 1650,
  DUAL_HAWK: 1950,
  UZI_PRO: 840,
  MP5_K: 920,
  UMP_45: 1150,
  BIZON_PP: 1340,
  P90_CORPS: 1480,
  SCORPION_EVO: 1620,
  VECTOR_45: 1820,
  AK_47: 1450,
  FAMAS_G2: 1680,
  AK_74M: 1780,
  GALIL_ACE: 1850,
  AUG_A3: 1920,
  G36_COMBAT: 2050,
  HK_416: 2100,
  SCAR_H: 2250,
  GROZA_X: 2850,
  KAR98K: 1850,
  DRAGUNOV_SVD: 2200,
  VSS_VINTOREZ: 2650,
  AWM_ARCTIC: 3600,
  BARRETT_M82: 4400,
  DOUBLE_BARREL: 1250,
  BENELLI_M4: 1980,
  SPAS_12: 2150,
  AA_12: 2950,
  PKM_HEAVY: 2900,
  M249_SAW: 3100,
  GRENADE_LAUNCHER: 3850,
  MINIGUN_X: 5200,
  CROSSBOW_TACTICAL: 2100,
  CRYO_BLASTER: 3650,
  FLAME_PULSE: 3900,
  TESLA_CARBINE: 4100,
  RAILGUN_MK2: 5600,
};

const UPGRADE_BASE_COSTS = {
  RED9: 140,
  SMG: 220,
  SHOTGUN: 260,
  MAGNUM: 300,
  ASSAULT_RIFLE: 340,
  TACTICAL_SHOTGUN: 360,
  MACHINE_GUN: 390,
  SNIPER: 500,
  PLASMA_RIFLE: 620,
  BAZOOKA: 760,
  GLOCK_19: 160,
  BERETTA_M9: 180,
  USP_TACTICAL: 220,
  P226_VIPER: 260,
  DESERT_EAGLE: 350,
  DUAL_HAWK: 380,
  UZI_PRO: 230,
  MP5_K: 240,
  UMP_45: 270,
  BIZON_PP: 290,
  P90_CORPS: 320,
  SCORPION_EVO: 340,
  VECTOR_45: 380,
  AK_47: 320,
  FAMAS_G2: 350,
  AK_74M: 360,
  GALIL_ACE: 380,
  AUG_A3: 390,
  G36_COMBAT: 410,
  HK_416: 430,
  SCAR_H: 450,
  GROZA_X: 520,
  KAR98K: 380,
  DRAGUNOV_SVD: 440,
  VSS_VINTOREZ: 490,
  AWM_ARCTIC: 600,
  BARRETT_M82: 700,
  DOUBLE_BARREL: 280,
  BENELLI_M4: 390,
  SPAS_12: 420,
  AA_12: 520,
  PKM_HEAVY: 510,
  M249_SAW: 540,
  GRENADE_LAUNCHER: 660,
  MINIGUN_X: 820,
  CROSSBOW_TACTICAL: 400,
  CRYO_BLASTER: 640,
  FLAME_PULSE: 670,
  TESLA_CARBINE: 700,
  RAILGUN_MK2: 900,
};

const VALID_CHARACTERS = new Set([
  "FARES_TACTICAL",
  "SALMA_SURVIVOR",
  "KAREEM_SWAT",
  "NADA_RECON",
  "OMAR_SCOUT",
  "CYBER_VANGUARD",
  "TARIQ_MEDIC",
  "YOUSSEF_ENGINEER",
  "RAMI_SNIPER",
  "ZAYD_HEAVY",
  "HASSAN_DESERT",
  "AMIRA_SCIENTIST",
  "RIMA_WINTER",
  "DANA_SHADOW",
  "YASMIN_CAPTAIN",
]);

const VALID_STATS = new Set(["DAMAGE", "FIRE_RATE", "MAG_SIZE", "RELOAD_SPEED"]);

const ZOMBIE_TYPES = [
  { type: "NORMAL", hp: 64, speed: 4.0, damage: 10 },
  { type: "FAST", hp: 42, speed: 6.2, damage: 8 },
  { type: "STRONG", hp: 125, speed: 3.6, damage: 15 },
  { type: "BIOME", hp: 92, speed: 4.7, damage: 12 },
  { type: "HAZARD", hp: 110, speed: 3.9, damage: 14 },
  { type: "ARMORED", hp: 190, speed: 3.3, damage: 17 },
  { type: "MUTANT", hp: 140, speed: 5.8, damage: 16 },
  { type: "RANGED", hp: 78, speed: 3.7, damage: 11 },
  { type: "GIANT", hp: 260, speed: 3.0, damage: 22 },
];

function isPathInside(parentDir, targetPath) {
  const rel = path.relative(parentDir, targetPath);
  return rel && !rel.startsWith("..") && !path.isAbsolute(rel);
}

function clamp(val, min, max) {
  const n = Number(val);
  if (!Number.isFinite(n)) return min;
  return Math.max(min, Math.min(max, n));
}

function sanitizeText(raw, fallback, maxLen = 32) {
  if (typeof raw !== "string") return fallback;
  const cleaned = raw.replace(/[\x00-\x1f\x7f<>]/g, "").trim().slice(0, maxLen);
  return cleaned || fallback;
}

function sanitizeUid(raw) {
  if (typeof raw !== "string") return null;
  const s = raw.trim();
  if (s.length < 3 || s.length > 128) return null;
  if (!/^[a-zA-Z0-9._:-]+$/.test(s)) return null;
  return s;
}

function signSessionToken(uid) {
  const payload = Buffer.from(JSON.stringify({ uid, iat: Date.now() })).toString("base64url");
  const sig = crypto.createHmac("sha256", SESSION_SECRET).update(payload).digest("base64url");
  return `${payload}.${sig}`;
}

function verifySessionToken(token) {
  if (typeof token !== "string" || !token.includes(".")) return null;
  const [payload, sig] = token.split(".");
  if (!payload || !sig) return null;
  const expected = crypto.createHmac("sha256", SESSION_SECRET).update(payload).digest("base64url");
  const a = Buffer.from(sig);
  const b = Buffer.from(expected);
  if (a.length !== b.length || !crypto.timingSafeEqual(a, b)) return null;
  try {
    const data = JSON.parse(Buffer.from(payload, "base64url").toString("utf8"));
    return sanitizeUid(data.uid);
  } catch {
    return null;
  }
}

function makeCode(len = 6) {
  const chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
  const bytes = crypto.randomBytes(len);
  let out = "";
  for (let i = 0; i < len; i++) out += chars[bytes[i] % chars.length];
  return out;
}

function generateStablePlayerId(seed) {
  const digest = crypto.createHash("sha256").update(String(seed), "utf8").digest();
  const chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
  let out = "ZS-";
  for (let i = 0; i < 8; i++) {
    out += chars[digest[i] % chars.length];
  }
  return out;
}

function sanitizePhotoUrl(raw) {
  if (typeof raw !== "string") return "";
  const trimmed = raw.trim().slice(0, 500);
  if (!trimmed) return "";
  return /^https:\/\/[^\s<>]+$/i.test(trimmed) ? trimmed : "";
}

/**
 * Verifies a Meta Facebook OAuth user access token strictly server-side using
 * Graph API `debug_token` and `/me`. Requires FACEBOOK_APP_ID and FACEBOOK_APP_SECRET
 * in environment variables (never hardcoded or shipped to client apps).
 */
async function verifyFacebookAccessToken(accessToken, fetchFn, appId, appSecret) {
  if (!appId || !appSecret) {
    return {
      ok: false,
      code: "FB_NOT_CONFIGURED",
      message: "Server FACEBOOK_APP_ID / FACEBOOK_APP_SECRET are not configured.",
    };
  }
  if (typeof accessToken !== "string" || accessToken.trim().length < 20) {
    return { ok: false, code: "FB_INVALID_TOKEN", message: "Invalid Facebook access token." };
  }
  if (typeof fetchFn !== "function") {
    return { ok: false, code: "FB_FETCH_UNAVAILABLE", message: "HTTP fetch unavailable on server runtime." };
  }
  const controller = typeof AbortController !== "undefined" ? new AbortController() : null;
  const timeoutId = controller ? setTimeout(() => controller.abort(), 8000) : null;
  if (timeoutId && typeof timeoutId.unref === "function") timeoutId.unref();
  try {
    const appAccessToken = `${appId}|${appSecret}`;
    const timeoutOpt = controller ? { signal: controller.signal } : {};
    const debugUrl =
      `https://graph.facebook.com/debug_token?input_token=${encodeURIComponent(accessToken.trim())}` +
      `&access_token=${encodeURIComponent(appAccessToken)}`;
    const debugRes = await fetchFn(debugUrl, timeoutOpt);
    if (!debugRes || !debugRes.ok) {
      return { ok: false, code: "FB_VERIFY_FAILED", message: "Meta debug_token verification failed." };
    }
    const debugJson = await debugRes.json();
    const debugData = debugJson && debugJson.data;
    if (!debugData || !debugData.is_valid || String(debugData.app_id) !== String(appId)) {
      return { ok: false, code: "FB_TOKEN_INVALID", message: "Facebook token is invalid, expired, or for a different app." };
    }
    if (typeof debugData.expires_at === "number" && debugData.expires_at > 0 && debugData.expires_at * 1000 < Date.now()) {
      return { ok: false, code: "FB_TOKEN_EXPIRED", message: "Facebook access token has expired. Please sign in again." };
    }
    const fbUserId = sanitizeText(String(debugData.user_id || ""), "", 64);
    if (!fbUserId || !/^[0-9]+$/.test(fbUserId)) {
      return { ok: false, code: "FB_BAD_USER_ID", message: "Invalid Facebook user ID returned by Meta." };
    }

    const meUrl =
      `https://graph.facebook.com/me?fields=id,name,picture.type(large)` +
      `&access_token=${encodeURIComponent(accessToken.trim())}`;
    const meRes = await fetchFn(meUrl, timeoutOpt);
    if (!meRes || !meRes.ok) {
      return { ok: false, code: "FB_PROFILE_FAILED", message: "Could not read authorized Facebook profile." };
    }
    const meJson = await meRes.json();
    if (String(meJson.id || "") !== fbUserId) {
      return { ok: false, code: "FB_USER_MISMATCH", message: "Facebook token user mismatch." };
    }
    const name = sanitizeText(meJson.name, "Survivor", 40);
    const photoUrl = sanitizePhotoUrl(meJson.picture && meJson.picture.data && meJson.picture.data.url);
    return { ok: true, facebookId: fbUserId, name, photoUrl };
  } catch (err) {
    return { ok: false, code: "FB_VERIFY_ERROR", message: err.message || "Facebook verification error." };
  } finally {
    if (timeoutId) clearTimeout(timeoutId);
  }
}

function createServerApp(options = {}) {
  const persistEnabled = options.persist !== false;
  const tickIntervalMs = options.tickIntervalMs ?? TICK_INTERVAL_MS;
  const disconnectGraceMs = options.disconnectGraceMs ?? DISCONNECT_GRACE_MS;
  const fetchFn = options.fetchFn || globalThis.fetch;
  const fbAppId = options.facebookAppId ?? FACEBOOK_APP_ID;
  const fbAppSecret = options.facebookAppSecret ?? FACEBOOK_APP_SECRET;

  const rooms = new Map();
  const inviteIndex = new Map(); // inviteCode -> roomId
  const friendCodeIndex = new Map(); // friendCode -> uid
  const playerIdIndex = new Map(); // playerId -> uid
  const facebookIndex = new Map(); // facebookId -> uid
  const onlineSockets = new Map(); // uid -> ws
  const userCurrentRoom = new Map(); // uid -> roomId
  const pendingInvites = new Map(); // inviteId -> { id, fromUid, toUid, roomId, inviteCode, mode, stage, createdAt }
  const matchmakeQueues = {
    COOP: [], // [{ uid, ws, stage, weaponId, name }]
    PVP: [],
    PVP_1V1: [],
    PVP_2V2: [],
    PVP_3V3: [],
    PVP_4V4: [],
  };

  function normalizePvpFormat(raw) {
    const up = String(raw || "").toUpperCase();
    if (up === "1V1" || up === "SOLO") return "SOLO";
    if (up === "2V2") return "2V2";
    if (up === "3V3") return "3V3";
    if (up === "4V4") return "4V4";
    if (up === "TEAM") return "TEAM";
    return "SOLO";
  }

  function isTeamPvpFormat(fmt) {
    return fmt === "TEAM" || fmt === "2V2" || fmt === "3V3" || fmt === "4V4";
  }

  function maxPlayersForRoom(mode, pvpFormat) {
    if (mode !== "PVP") return MAX_ROOM_PLAYERS;
    switch (pvpFormat) {
      case "SOLO":
      case "1V1":
        return 2;
      case "2V2":
      case "TEAM":
        return 4;
      case "3V3":
        return 6;
      case "4V4":
        return 8;
      default:
        return MAX_ROOM_PLAYERS;
    }
  }
  const ledgers = new Map(); // uid -> ledger
  const disconnectTimers = new Map(); // `${roomId}:${uid}` -> Timeout
  let nextZombieId = 1;

  function ensureLedger(uid) {
    if (!ledgers.has(uid)) {
      let fc = makeCode(6);
      while (friendCodeIndex.has(fc)) fc = makeCode(6);
      friendCodeIndex.set(fc, uid);
      const pid = generateStablePlayerId(uid);
      playerIdIndex.set(pid, uid);
      ledgers.set(uid, {
        uid,
        playerId: pid,
        displayName: "Survivor",
        photoUrl: "",
        facebookId: "",
        authProviders: new Set(),
        friendCode: fc,
        friends: new Set(),
        incomingRequests: new Set(),
        outgoingRequests: new Set(),
        selectedCharacter: "FARES_TACTICAL",
        cash: 500,
        gems: 5,
        highestStage: 1,
        ownedWeapons: new Set(["RED9"]),
        upgrades: { RED9: { DAMAGE: 1, FIRE_RATE: 1, MAG_SIZE: 1, RELOAD_SPEED: 1 } },
        clearedStages: new Set(),
      });
    }
    const l = ledgers.get(uid);
    if (l.playerId && !playerIdIndex.has(l.playerId)) playerIdIndex.set(l.playerId, uid);
    return l;
  }

  function presenceStatusFor(uid) {
    if (!onlineSockets.has(uid)) return "OFFLINE";
    const rid = userCurrentRoom.get(uid);
    if (rid && rooms.has(rid)) {
      return rooms.get(rid).status === "PLAYING" ? "IN_MATCH" : "IN_ROOM";
    }
    return "ONLINE";
  }

  function buildFriendsPayload(ledger) {
    const friendsList = Array.from(ledger.friends)
      .map((fUid) => {
        const fl = ledgers.get(fUid);
        if (!fl) return null;
        return {
          uid: fl.uid,
          playerId: fl.playerId,
          displayName: fl.displayName,
          status: presenceStatusFor(fl.uid),
        };
      })
      .filter(Boolean);
    const incoming = Array.from(ledger.incomingRequests)
      .map((rUid) => {
        const rl = ledgers.get(rUid);
        if (!rl) return null;
        return { uid: rl.uid, playerId: rl.playerId, displayName: rl.displayName };
      })
      .filter(Boolean);
    const outgoing = Array.from(ledger.outgoingRequests)
      .map((rUid) => {
        const rl = ledgers.get(rUid);
        if (!rl) return null;
        return { uid: rl.uid, playerId: rl.playerId, displayName: rl.displayName };
      })
      .filter(Boolean);
    return {
      friends: friendsList,
      friendUids: Array.from(ledger.friends),
      incomingRequests: incoming,
      outgoingRequests: outgoing,
    };
  }

  function sendFriendsUpdate(uid) {
    const ws = onlineSockets.get(uid);
    const l = ledgers.get(uid);
    if (!ws || !l) return;
    send(ws, { type: "friends_update", ...buildFriendsPayload(l) });
  }

  function loadState() {
    if (!persistEnabled) return;
    try {
      if (!isPathInside(DATA_DIR, STATE_FILE) || !fs.existsSync(STATE_FILE)) return;
      const raw = JSON.parse(fs.readFileSync(STATE_FILE, "utf8"));
      for (const [uid, data] of Object.entries(raw.ledgers || {})) {
        const cleanUid = sanitizeUid(uid);
        if (!cleanUid) continue;
        const fc = sanitizeText(data.friendCode, makeCode(6), 8);
        friendCodeIndex.set(fc, cleanUid);
        const fbId = sanitizeText(data.facebookId || "", "", 64);
        if (fbId) facebookIndex.set(fbId, cleanUid);
        const pid = sanitizeText(data.playerId, generateStablePlayerId(cleanUid), 24);
        playerIdIndex.set(pid, cleanUid);
        ledgers.set(cleanUid, {
          uid: cleanUid,
          playerId: pid,
          displayName: sanitizeText(data.displayName, "Survivor", 40),
          photoUrl: sanitizePhotoUrl(data.photoUrl),
          facebookId: fbId,
          authProviders: new Set(Array.isArray(data.authProviders) ? data.authProviders.slice(0, 6) : []),
          friendCode: fc,
          friends: new Set(Array.isArray(data.friends) ? data.friends : []),
          incomingRequests: new Set(Array.isArray(data.incomingRequests) ? data.incomingRequests : []),
          outgoingRequests: new Set(Array.isArray(data.outgoingRequests) ? data.outgoingRequests : []),
          selectedCharacter: VALID_CHARACTERS.has(data.selectedCharacter) ? data.selectedCharacter : "FARES_TACTICAL",
          cash: Math.max(0, Number(data.cash) || 0),
          gems: Math.max(0, Number(data.gems) || 0),
          highestStage: clamp(data.highestStage || 1, 1, MAX_STAGE),
          ownedWeapons: new Set(
            Array.isArray(data.ownedWeapons) && data.ownedWeapons.length > 0
              ? data.ownedWeapons.filter((w) => WEAPON_PRICES[w] !== undefined)
              : ["RED9"]
          ),
          upgrades: data.upgrades && typeof data.upgrades === "object" ? data.upgrades : { RED9: { DAMAGE: 1, FIRE_RATE: 1, MAG_SIZE: 1, RELOAD_SPEED: 1 } },
          clearedStages: new Set(Array.isArray(data.clearedStages) ? data.clearedStages : []),
        });
      }
    } catch (err) {
      console.warn("Could not load state file:", err.message);
    }
  }

  let saveTimer = null;
  function scheduleSave() {
    if (!persistEnabled || saveTimer) return;
    saveTimer = setTimeout(() => {
      saveTimer = null;
      try {
        if (!isPathInside(DATA_DIR, STATE_FILE)) return;
        fs.mkdirSync(DATA_DIR, { recursive: true });
        const out = { ledgers: {} };
        for (const [uid, l] of ledgers.entries()) {
          out.ledgers[uid] = {
            playerId: l.playerId,
            displayName: l.displayName,
            photoUrl: l.photoUrl,
            facebookId: l.facebookId,
            authProviders: Array.from(l.authProviders),
            friendCode: l.friendCode,
            friends: Array.from(l.friends),
            incomingRequests: Array.from(l.incomingRequests),
            outgoingRequests: Array.from(l.outgoingRequests),
            selectedCharacter: l.selectedCharacter,
            cash: l.cash,
            gems: l.gems,
            highestStage: l.highestStage,
            ownedWeapons: Array.from(l.ownedWeapons),
            upgrades: l.upgrades,
            clearedStages: Array.from(l.clearedStages),
          };
        }
        const tmp = `${STATE_FILE}.tmp`;
        fs.writeFileSync(tmp, JSON.stringify(out, null, 2), "utf8");
        fs.renameSync(tmp, STATE_FILE);
      } catch (err) {
        console.warn("Could not persist state file:", err.message);
      }
    }, 800);
  }

  loadState();

  function send(ws, payload) {
    if (ws && ws.readyState === 1) {
      ws.send(JSON.stringify(payload));
    }
  }

  function broadcast(room, payload, excludeWs = null) {
    const raw = JSON.stringify(payload);
    for (const member of room.players.values()) {
      if (member.ws && member.ws !== excludeWs && member.ws.readyState === 1) {
        member.ws.send(raw);
      }
    }
  }

  function roomSummary(room) {
    return {
      roomId: room.id,
      inviteCode: room.inviteCode,
      region: room.region,
      mode: room.mode,
      pvpFormat: room.pvpFormat,
      stage: room.stage,
      status: room.status,
      playerCount: room.players.size,
      maxPlayers: room.maxPlayers || maxPlayersForRoom(room.mode, room.pvpFormat),
    };
  }

  function roomSnapshot(room) {
    return {
      type: "room_snapshot",
      ...roomSummary(room),
      hostUid: room.hostUid,
      players: Array.from(room.players.values()).map(({ ws: _ws, lastMoveAt: _m, ...p }) => p),
      zombies: room.zombies,
    };
  }

  function spawnRoomZombie(room, isBoss = false) {
    const stageScale = 1 + (room.stage - 1) * 0.16;
    const angle = Math.random() * Math.PI * 2;
    const dist = isBoss ? 28 : 16 + Math.random() * 14;
    const anchor = room.players.values().next().value || { x: 0, z: 0 };
    const spec = isBoss
      ? { type: "BOSS", hp: 850, speed: 4.5, damage: 22 }
      : ZOMBIE_TYPES[Math.floor(Math.random() * ZOMBIE_TYPES.length)];
    const hp = Math.round(spec.hp * stageScale);
    const z = {
      id: nextZombieId++,
      type: spec.type,
      x: clamp(anchor.x + Math.cos(angle) * dist, WORLD_MIN_X, WORLD_MAX_X),
      z: clamp(anchor.z + Math.sin(angle) * dist, WORLD_MIN_Z, WORLD_MAX_Z),
      hp,
      maxHp: hp,
      speed: spec.speed,
      damage: spec.damage,
    };
    room.zombies.push(z);
    return z;
  }

  function removePlayerFromRoom(room, uid) {
    const key = `${room.id}:${uid}`;
    if (disconnectTimers.has(key)) {
      clearTimeout(disconnectTimers.get(key));
      disconnectTimers.delete(key);
    }
    room.players.delete(uid);
    if (userCurrentRoom.get(uid) === room.id) userCurrentRoom.delete(uid);
    if (room.players.size === 0) {
      inviteIndex.delete(room.inviteCode);
      rooms.delete(room.id);
      return;
    }
    if (room.hostUid === uid) {
      room.hostUid = room.players.keys().next().value;
    }
    broadcast(room, { type: "player_left", uid, hostUid: room.hostUid });
  }

  function createRoom({ roomId, region, mode, pvpFormat, stage, hostUid }) {
    const id = sanitizeText(roomId || `room_${crypto.randomBytes(4).toString("hex")}`, "room_default", 64);
    let inviteCode = makeCode(6);
    while (inviteIndex.has(inviteCode)) inviteCode = makeCode(6);
    const reg = REGIONS.includes(region) ? region : REGIONS[0];
    const normalizedMode = mode === "PVP" ? "PVP" : "COOP";
    const normalizedFormat = normalizedMode === "PVP" ? normalizePvpFormat(pvpFormat) : "SOLO";
    const room = {
      id,
      inviteCode,
      region: reg,
      mode: normalizedMode,
      pvpFormat: normalizedFormat,
      maxPlayers: maxPlayersForRoom(normalizedMode, normalizedFormat),
      stage: clamp(parseInt(stage || "1", 10), 1, MAX_STAGE),
      status: "WAITING",
      hostUid,
      players: new Map(),
      zombies: [],
      createdAt: Date.now(),
    };
    rooms.set(id, room);
    inviteIndex.set(inviteCode, id);
    return room;
  }

  const httpServer = http.createServer((req, res) => {
    res.setHeader("Access-Control-Allow-Origin", ALLOWED_ORIGIN);
    res.setHeader("Content-Type", "application/json");
    if (req.method === "OPTIONS") {
      res.writeHead(204);
      res.end();
      return;
    }
    const urlPath = (req.url || "/").split("?")[0];
    if (urlPath === "/health") {
      res.writeHead(200);
      res.end(JSON.stringify({ ok: true, rooms: rooms.size, players: ledgers.size, regions: REGIONS, timestamp: Date.now() }));
      return;
    }
    if (urlPath === "/api/regions") {
      res.writeHead(200);
      res.end(JSON.stringify({ regions: REGIONS }));
      return;
    }
    if (urlPath === "/api/rooms") {
      const list = Array.from(rooms.values()).map(roomSummary);
      res.writeHead(200);
      res.end(JSON.stringify({ rooms: list }));
      return;
    }
    if (urlPath === "/auth/facebook/status") {
      res.writeHead(200);
      res.end(JSON.stringify({
        ok: true,
        configured: Boolean(fbAppId && fbAppSecret),
        errorCode: fbAppId && fbAppSecret ? null : "FB_NOT_CONFIGURED",
        requiredEnvVars: ["FACEBOOK_APP_ID", "FACEBOOK_APP_SECRET"],
        androidPackage: "com.aistudio.zombiesurvival3d.kqzmpw",
        firebaseProjectId: "gen-lang-client-0983327498",
        firebaseOAuthRedirectUri: "https://gen-lang-client-0983327498.firebaseapp.com/__/auth/handler",
        privacyPolicyUrl: "/privacy-policy",
        dataDeletionUrl: "/data-deletion",
      }));
      return;
    }
    if (urlPath === "/privacy-policy") {
      const policyPath = path.join(__dirname, "..", "public", "privacy-policy.html");
      const html = fs.existsSync(policyPath)
        ? fs.readFileSync(policyPath, "utf8")
        : "<!doctype html><html lang='ar' dir='rtl'><head><meta charset='utf-8'><title>Privacy Policy — Zombie Survival 3D</title></head><body style='font-family:sans-serif;background:#0a0f0e;color:#e8f1ee;padding:24px'><h1>سياسة الخصوصية — Zombie Survival 3D</h1><p>يُستخدم معرّف الحساب والاسم والصورة فقط لحفظ التقدم واللعب الجماعي داخل com.aistudio.zombiesurvival3d.kqzmpw. لا يتم تضمين App Secret في التطبيق ولا نبيع بيانات المستخدمين. لحذف البيانات تواصل عبر: yahiayahia1234444@gmail.com</p><hr><p dir='ltr'>Privacy Policy for Zombie Survival 3D (com.aistudio.zombiesurvival3d.kqzmpw). Account ID, display name, and avatar are used solely for cloud save and multiplayer. Tokens are verified server-side. Contact yahiayahia1234444@gmail.com for deletion.</p></body></html>";
      res.setHeader("Content-Type", "text/html; charset=utf-8");
      res.writeHead(200);
      res.end(html);
      return;
    }
    if (urlPath === "/data-deletion") {
      const delPath = path.join(__dirname, "..", "public", "data-deletion.html");
      const html = fs.existsSync(delPath)
        ? fs.readFileSync(delPath, "utf8")
        : "<!doctype html><html lang='ar' dir='rtl'><head><meta charset='utf-8'><title>Data Deletion — Zombie Survival 3D</title></head><body style='font-family:sans-serif;background:#0a0f0e;color:#e8f1ee;padding:24px'><h1>تعليمات حذف البيانات — Zombie Survival 3D</h1><p>أزل التطبيق من إعدادات Facebook ثم أرسل معرّف اللاعب (Player ID) إلى yahiayahia1234444@gmail.com لحذف بيانات الحساب خلال 7 أيام عمل.</p><hr><p dir='ltr'>Remove Zombie Survival 3D from Facebook Settings &gt; Apps and Websites, then email your Player ID to yahiayahia1234444@gmail.com to delete your server and Firestore records within 7 business days.</p></body></html>";
      res.setHeader("Content-Type", "text/html; charset=utf-8");
      res.writeHead(200);
      res.end(html);
      return;
    }
    res.writeHead(404);
    res.end(JSON.stringify({ error: "Not Found" }));
  });

  const wss = new WebSocketServer({ server: httpServer, maxPayload: 64 * 1024 });

  // Authoritative zombie tick loop for active Co-op/PvP rooms
  const tickTimer = setInterval(() => {
    const dt = tickIntervalMs / 1000;
    for (const room of rooms.values()) {
      if (room.status !== "PLAYING" || room.players.size === 0) continue;
      if (room.mode === "PVP") {
        // PvP matches strictly contain ZERO zombies
        if (room.zombies.length > 0) room.zombies = [];
        continue;
      }
      if (room.mode === "COOP" && room.zombies.length < 6) {
        const isBossWave = room.stage % 5 === 0 && room.zombies.length === 0;
        spawnRoomZombie(room, isBossWave);
      }
      const alivePlayers = Array.from(room.players.values()).filter((p) => p.connected && p.hp > 0);
      if (alivePlayers.length === 0) continue;
      for (const z of room.zombies) {
        let target = alivePlayers[0];
        let bestD2 = Infinity;
        for (const p of alivePlayers) {
          const d2 = (p.x - z.x) ** 2 + (p.z - z.z) ** 2;
          if (d2 < bestD2) {
            bestD2 = d2;
            target = p;
          }
        }
        const dist = Math.sqrt(bestD2) || 0.01;
        if (dist > 1.4) {
          z.x = clamp(z.x + ((target.x - z.x) / dist) * z.speed * dt, WORLD_MIN_X, WORLD_MAX_X);
          z.z = clamp(z.z + ((target.z - z.z) / dist) * z.speed * dt, WORLD_MIN_Z, WORLD_MAX_Z);
        }
      }
      broadcast(room, { type: "zombie_sync", zombies: room.zombies });
    }
  }, tickIntervalMs);
  if (tickTimer.unref) tickTimer.unref();

  wss.on("connection", (ws) => {
    let sessionUid = null;
    let currentRoomId = null;
    let msgWindowStart = Date.now();
    let msgCount = 0;

    function getActiveRoom() {
      const rid = (sessionUid ? userCurrentRoom.get(sessionUid) : null) || currentRoomId;
      if (!rid) {
        currentRoomId = null;
        return null;
      }
      const r = rooms.get(rid);
      if (!r || (sessionUid && !r.players.has(sessionUid))) {
        if (currentRoomId === rid) currentRoomId = null;
        return null;
      }
      currentRoomId = rid;
      return r;
    }

    function notifyFriendsPresence(uid) {
      const l = ledgers.get(uid);
      if (!l) return;
      for (const fUid of l.friends) {
        sendFriendsUpdate(fUid);
      }
    }

    function sendAuthOk(ws, ledger, extra = {}) {
      onlineSockets.set(ledger.uid, ws);
      notifyFriendsPresence(ledger.uid);
      const token = signSessionToken(ledger.uid);
      const friendsPayload = buildFriendsPayload(ledger);
      send(ws, {
        type: "auth_ok",
        uid: ledger.uid,
        playerId: ledger.playerId,
        displayName: ledger.displayName,
        photoUrl: ledger.photoUrl,
        facebookId: ledger.facebookId,
        authProviders: Array.from(ledger.authProviders),
        sessionToken: token,
        friendCode: ledger.friendCode,
        friends: friendsPayload.friendUids,
        friendsList: friendsPayload.friends,
        incomingRequests: friendsPayload.incomingRequests,
        outgoingRequests: friendsPayload.outgoingRequests,
        regions: REGIONS,
        selectedCharacter: ledger.selectedCharacter,
        cash: ledger.cash,
        gems: ledger.gems,
        highestStage: ledger.highestStage,
        ownedWeapons: Array.from(ledger.ownedWeapons),
        upgrades: ledger.upgrades,
        ...extra,
      });
    }

    ws.on("message", async (buffer) => {
      const now = Date.now();
      if (now - msgWindowStart > RATE_LIMIT_WINDOW_MS) {
        msgWindowStart = now;
        msgCount = 0;
      }
      msgCount++;
      if (msgCount > RATE_LIMIT_MAX_MSGS) {
        send(ws, { type: "error", message: "Rate limit exceeded" });
        return;
      }

      let msg;
      try {
        msg = JSON.parse(buffer.toString("utf8"));
      } catch {
        send(ws, { type: "error", message: "Invalid JSON" });
        return;
      }
      if (!msg || typeof msg.type !== "string") {
        send(ws, { type: "error", message: "Missing message type" });
        return;
      }

      if (msg.type === "ping") {
        send(ws, { type: "pong", clientTime: msg.clientTime || 0, serverTime: now });
        return;
      }

      if (msg.type === "auth") {
        let uid = null;
        if (msg.sessionToken) {
          uid = verifySessionToken(msg.sessionToken);
        }
        if (!uid) {
          uid = sanitizeUid(msg.uid);
        }
        if (!uid) {
          send(ws, { type: "error", message: "Invalid uid or sessionToken" });
          return;
        }
        sessionUid = uid;
        const ledger = ensureLedger(sessionUid);
        if (VALID_CHARACTERS.has(msg.selectedCharacter)) {
          ledger.selectedCharacter = msg.selectedCharacter;
        }
        if (typeof msg.displayName === "string" && msg.displayName.trim()) {
          ledger.displayName = sanitizeText(msg.displayName, ledger.displayName, 40);
        }
        if (typeof msg.photoUrl === "string" && msg.photoUrl.trim()) {
          const cleanPhoto = sanitizePhotoUrl(msg.photoUrl);
          if (cleanPhoto) ledger.photoUrl = cleanPhoto;
        }
        if (Array.isArray(msg.providers)) {
          for (const pr of msg.providers.slice(0, 6)) {
            if (typeof pr === "string" && pr.trim()) ledger.authProviders.add(pr.trim().slice(0, 32));
          }
        }
        scheduleSave();
        sendAuthOk(ws, ledger);
        return;
      }

      if (msg.type === "auth_facebook") {
        const verified = await verifyFacebookAccessToken(msg.accessToken, fetchFn, fbAppId, fbAppSecret);
        if (!verified.ok) {
          send(ws, { type: "auth_error", code: verified.code, message: verified.message });
          return;
        }
        const existingUid = facebookIndex.get(verified.facebookId);
        const uid = existingUid || sanitizeUid(`fb_${verified.facebookId}`);
        const isNewAccount = !existingUid && !ledgers.has(uid);
        sessionUid = uid;
        const ledger = ensureLedger(uid);
        ledger.facebookId = verified.facebookId;
        facebookIndex.set(verified.facebookId, uid);
        ledger.authProviders.add("facebook.com");
        if (isNewAccount || ledger.displayName === "Survivor") {
          ledger.displayName = verified.name;
        }
        if (verified.photoUrl) {
          ledger.photoUrl = verified.photoUrl;
        }
        if (VALID_CHARACTERS.has(msg.selectedCharacter)) {
          ledger.selectedCharacter = msg.selectedCharacter;
        }
        scheduleSave();
        sendAuthOk(ws, ledger, { isNewAccount });
        return;
      }

      if (!sessionUid) {
        send(ws, { type: "error", message: "Authenticate first" });
        return;
      }
      const ledger = ensureLedger(sessionUid);

      if (msg.type === "link_facebook") {
        const verified = await verifyFacebookAccessToken(msg.accessToken, fetchFn, fbAppId, fbAppSecret);
        if (!verified.ok) {
          send(ws, { type: "tx_rejected", code: verified.code, reason: verified.message });
          return;
        }
        const boundUid = facebookIndex.get(verified.facebookId);
        if (boundUid && boundUid !== sessionUid) {
          send(ws, {
            type: "tx_rejected",
            code: "FB_ALREADY_LINKED",
            reason: "This Facebook account is already linked to another player.",
          });
          return;
        }
        ledger.facebookId = verified.facebookId;
        facebookIndex.set(verified.facebookId, sessionUid);
        ledger.authProviders.add("facebook.com");
        if (ledger.displayName === "Survivor") ledger.displayName = verified.name;
        if (verified.photoUrl && !ledger.photoUrl) ledger.photoUrl = verified.photoUrl;
        scheduleSave();
        send(ws, {
          type: "account_linked",
          provider: "facebook.com",
          playerId: ledger.playerId,
          facebookId: ledger.facebookId,
          photoUrl: ledger.photoUrl,
          authProviders: Array.from(ledger.authProviders),
        });
        return;
      }

      if (msg.type === "list_rooms") {
        const regionFilter = REGIONS.includes(msg.region) ? msg.region : null;
        const list = Array.from(rooms.values())
          .filter((r) => !regionFilter || r.region === regionFilter)
          .map(roomSummary);
        send(ws, { type: "rooms_list", rooms: list });
        return;
      }

      if (msg.type === "add_friend") {
        const code = sanitizeText(msg.friendCode, "", 16).toUpperCase();
        const targetUid = friendCodeIndex.get(code) || playerIdIndex.get(code);
        if (!targetUid || targetUid === sessionUid) {
          send(ws, { type: "tx_rejected", reason: "Friend code or Player ID not found" });
          return;
        }
        ledger.friends.add(targetUid);
        ensureLedger(targetUid).friends.add(sessionUid);
        scheduleSave();
        send(ws, { type: "friend_added", friendUid: targetUid, ...buildFriendsPayload(ledger), friends: Array.from(ledger.friends) });
        sendFriendsUpdate(targetUid);
        return;
      }

      if (msg.type === "list_friends") {
        send(ws, { type: "friends_update", ...buildFriendsPayload(ledger) });
        return;
      }

      if (msg.type === "send_friend_request") {
        const pid = sanitizeText(msg.targetPlayerId || msg.playerId, "", 24).toUpperCase();
        const targetUid = playerIdIndex.get(pid) || friendCodeIndex.get(pid);
        if (!targetUid) {
          send(ws, { type: "tx_rejected", code: "PLAYER_NOT_FOUND", reason: "No player found with that Player ID" });
          return;
        }
        if (targetUid === sessionUid) {
          send(ws, { type: "tx_rejected", code: "SELF_REQUEST", reason: "Cannot send a friend request to yourself" });
          return;
        }
        if (ledger.friends.has(targetUid)) {
          send(ws, { type: "tx_rejected", code: "ALREADY_FRIENDS", reason: "Already friends" });
          return;
        }
        const targetLedger = ensureLedger(targetUid);
        ledger.outgoingRequests.add(targetUid);
        targetLedger.incomingRequests.add(sessionUid);
        scheduleSave();
        send(ws, { type: "friend_request_sent", targetPlayerId: targetLedger.playerId, ...buildFriendsPayload(ledger) });
        sendFriendsUpdate(targetUid);
        return;
      }

      if (msg.type === "accept_friend_request") {
        const targetUid = sanitizeUid(msg.fromUid) || playerIdIndex.get(sanitizeText(msg.fromPlayerId, "", 24).toUpperCase());
        if (!targetUid || !ledger.incomingRequests.has(targetUid)) {
          send(ws, { type: "tx_rejected", reason: "Friend request not found" });
          return;
        }
        const fromLedger = ensureLedger(targetUid);
        ledger.incomingRequests.delete(targetUid);
        fromLedger.outgoingRequests.delete(sessionUid);
        ledger.friends.add(targetUid);
        fromLedger.friends.add(sessionUid);
        scheduleSave();
        send(ws, { type: "friends_update", ...buildFriendsPayload(ledger) });
        sendFriendsUpdate(targetUid);
        return;
      }

      if (msg.type === "reject_friend_request") {
        const targetUid = sanitizeUid(msg.fromUid) || playerIdIndex.get(sanitizeText(msg.fromPlayerId, "", 24).toUpperCase());
        if (!targetUid || !ledger.incomingRequests.has(targetUid)) {
          send(ws, { type: "tx_rejected", reason: "Friend request not found" });
          return;
        }
        const fromLedger = ensureLedger(targetUid);
        ledger.incomingRequests.delete(targetUid);
        fromLedger.outgoingRequests.delete(sessionUid);
        scheduleSave();
        send(ws, { type: "friends_update", ...buildFriendsPayload(ledger) });
        sendFriendsUpdate(targetUid);
        return;
      }

      if (msg.type === "remove_friend") {
        const targetUid = sanitizeUid(msg.friendUid) || playerIdIndex.get(sanitizeText(msg.playerId, "", 24).toUpperCase());
        if (!targetUid || !ledger.friends.has(targetUid)) {
          send(ws, { type: "tx_rejected", reason: "Friend not found" });
          return;
        }
        ledger.friends.delete(targetUid);
        ensureLedger(targetUid).friends.delete(sessionUid);
        scheduleSave();
        send(ws, { type: "friends_update", ...buildFriendsPayload(ledger) });
        sendFriendsUpdate(targetUid);
        return;
      }

      if (msg.type === "invite_friend") {
        const targetUid = sanitizeUid(msg.targetUid) || playerIdIndex.get(sanitizeText(msg.targetPlayerId, "", 24).toUpperCase());
        if (!targetUid || !ledger.friends.has(targetUid)) {
          send(ws, { type: "tx_rejected", code: "NOT_FRIEND", reason: "Target player is not in your friends list" });
          return;
        }
        const room = getActiveRoom();
        if (!room) {
          send(ws, { type: "tx_rejected", code: "NO_ACTIVE_ROOM", reason: "Create or join a room before inviting a friend" });
          return;
        }
        const targetWs = onlineSockets.get(targetUid);
        if (!targetWs || targetWs.readyState !== 1) {
          send(ws, { type: "tx_rejected", code: "FRIEND_OFFLINE", reason: "Friend is currently offline" });
          return;
        }
        const inviteId = `inv_${crypto.randomBytes(4).toString("hex")}`;
        const invite = {
          inviteId,
          fromUid: sessionUid,
          fromPlayerId: ledger.playerId,
          fromName: ledger.displayName,
          toUid: targetUid,
          roomId: room.id,
          inviteCode: room.inviteCode,
          mode: room.mode,
          stage: room.stage,
          createdAt: now,
        };
        pendingInvites.set(inviteId, invite);
        send(targetWs, { type: "room_invite_received", ...invite });
        send(ws, { type: "invite_sent", inviteId, toPlayerId: ensureLedger(targetUid).playerId, inviteCode: room.inviteCode });
        return;
      }

      if (msg.type === "respond_invite") {
        const inviteId = sanitizeText(msg.inviteId, "", 40);
        const invite = pendingInvites.get(inviteId);
        if (!invite || invite.toUid !== sessionUid) {
          send(ws, { type: "tx_rejected", reason: "Invite not found or expired" });
          return;
        }
        pendingInvites.delete(inviteId);
        if (!msg.accept) {
          const senderWs = onlineSockets.get(invite.fromUid);
          if (senderWs) send(senderWs, { type: "invite_declined", inviteId, byName: ledger.displayName });
          send(ws, { type: "invite_response_ok", inviteId, accepted: false });
          return;
        }
        const room = rooms.get(invite.roomId);
        const cap = room ? (room.maxPlayers || maxPlayersForRoom(room.mode, room.pvpFormat)) : MAX_ROOM_PLAYERS;
        if (!room || room.players.size >= cap) {
          send(ws, { type: "tx_rejected", reason: "Room is no longer available or full" });
          return;
        }
        const prevRoom = getActiveRoom();
        if (prevRoom) {
          removePlayerFromRoom(prevRoom, sessionUid);
        }
        currentRoomId = room.id;
        userCurrentRoom.set(sessionUid, room.id);
        const weaponId = ledger.ownedWeapons.has(msg.weaponId) ? msg.weaponId : "RED9";
        const idx = room.players.size;
        room.players.set(sessionUid, {
          uid: sessionUid,
          playerId: ledger.playerId,
          name: ledger.displayName,
          photoUrl: ledger.photoUrl,
          characterId: ledger.selectedCharacter,
          level: Math.max(1, Number(ledger.highestStage || 1)),
          ready: false,
          weaponId,
          teamIndex: idx,
          team: isTeamPvpFormat(room.pvpFormat) && idx % 2 === 1 ? "B" : "A",
          x: 0, y: 0, z: 0, yaw: 0, hp: 100, score: 0, connected: true, lastMoveAt: now, ws,
        });
        broadcast(room, roomSnapshot(room));
        return;
      }

      if (msg.type === "cancel_invite") {
        const inviteId = sanitizeText(msg.inviteId, "", 40);
        const invite = pendingInvites.get(inviteId);
        if (!invite || invite.fromUid !== sessionUid) {
          send(ws, { type: "tx_rejected", reason: "Invite not found or not yours" });
          return;
        }
        pendingInvites.delete(inviteId);
        const targetWs = onlineSockets.get(invite.toUid);
        if (targetWs) send(targetWs, { type: "invite_cancelled", inviteId });
        send(ws, { type: "invite_cancelled", inviteId });
        return;
      }

      if (msg.type === "matchmake") {
        const mode = msg.mode === "PVP" ? "PVP" : "COOP";
        const requestedFormat = mode === "PVP" ? normalizePvpFormat(msg.pvpFormat) : "SOLO";
        const queueKey = mode === "PVP"
          ? (requestedFormat === "SOLO" ? "PVP" : `PVP_${requestedFormat}`)
          : "COOP";
        const queue = matchmakeQueues[queueKey] || matchmakeQueues.PVP;
        // Remove stale entries for this user
        for (let i = queue.length - 1; i >= 0; i--) {
          if (queue[i].uid === sessionUid || queue[i].ws.readyState !== 1) queue.splice(i, 1);
        }
        if (msg.cancel) {
          send(ws, { type: "matchmake_status", mode, pvpFormat: requestedFormat, status: "CANCELLED", queueSize: queue.length });
          return;
        }
        const opponent = queue.shift();
        if (opponent && opponent.uid !== sessionUid) {
          const room = createRoom({
            region: msg.region || REGIONS[0],
            mode,
            pvpFormat: requestedFormat,
            stage: mode === "PVP" ? 1 : clamp(parseInt(msg.stage || "1", 10), 1, MAX_STAGE),
            hostUid: opponent.uid,
          });
          const oppLedger = ensureLedger(opponent.uid);
          const p1Weapon = oppLedger.ownedWeapons.has(opponent.weaponId) ? opponent.weaponId : "RED9";
          const p2Weapon = ledger.ownedWeapons.has(msg.weaponId) ? msg.weaponId : "RED9";
          room.players.set(opponent.uid, {
            uid: opponent.uid,
            playerId: oppLedger.playerId,
            name: opponent.name || oppLedger.displayName,
            photoUrl: oppLedger.photoUrl,
            characterId: oppLedger.selectedCharacter,
            weaponId: p1Weapon,
            teamIndex: 0, team: "A",
            x: mode === "PVP" ? -8 : 0, y: 0, z: 0, yaw: 0, hp: 100, score: 0,
            connected: true, lastMoveAt: now, ws: opponent.ws,
          });
          room.players.set(sessionUid, {
            uid: sessionUid,
            playerId: ledger.playerId,
            name: sanitizeText(msg.name, ledger.displayName, 32),
            photoUrl: ledger.photoUrl,
            characterId: ledger.selectedCharacter,
            weaponId: p2Weapon,
            teamIndex: 1, team: mode === "PVP" ? "B" : "A",
            x: mode === "PVP" ? 8 : 2, y: 0, z: 0, yaw: 180, hp: 100, score: 0,
            connected: true, lastMoveAt: now, ws,
          });
          userCurrentRoom.set(opponent.uid, room.id);
          userCurrentRoom.set(sessionUid, room.id);
          currentRoomId = room.id;
          room.status = "PLAYING";
          if (mode === "COOP") {
            for (let i = 0; i < 4; i++) spawnRoomZombie(room, false);
          } else {
            room.zombies = [];
          }
          broadcast(room, roomSnapshot(room));
          send(opponent.ws, { type: "matchmake_status", mode, status: "MATCHED", roomId: room.id, inviteCode: room.inviteCode });
          send(ws, { type: "matchmake_status", mode, status: "MATCHED", roomId: room.id, inviteCode: room.inviteCode });
        } else {
          queue.push({
            uid: sessionUid,
            ws,
            stage: clamp(parseInt(msg.stage || "1", 10), 1, MAX_STAGE),
            weaponId: ledger.ownedWeapons.has(msg.weaponId) ? msg.weaponId : "RED9",
            name: sanitizeText(msg.name, ledger.displayName, 32),
          });
          send(ws, { type: "matchmake_status", mode, status: "QUEUED", queueSize: queue.length });
        }
        return;
      }

      if (msg.type === "buy_weapon") {
        const price = WEAPON_PRICES[msg.weaponId];
        if (price === undefined || ledger.ownedWeapons.has(msg.weaponId) || ledger.cash < price) {
          send(ws, { type: "tx_rejected", reason: "Insufficient funds or invalid weapon" });
          return;
        }
        ledger.cash -= price;
        ledger.ownedWeapons.add(msg.weaponId);
        ledger.upgrades[msg.weaponId] = { DAMAGE: 1, FIRE_RATE: 1, MAG_SIZE: 1, RELOAD_SPEED: 1 };
        scheduleSave();
        send(ws, { type: "tx_ok", cash: ledger.cash, ownedWeapons: Array.from(ledger.ownedWeapons), upgrades: ledger.upgrades });
        return;
      }

      if (msg.type === "upgrade_weapon") {
        if (!ledger.ownedWeapons.has(msg.weaponId) || !VALID_STATS.has(msg.stat)) {
          send(ws, { type: "tx_rejected", reason: "Invalid weapon or stat" });
          return;
        }
        const cur = (ledger.upgrades[msg.weaponId] || {})[msg.stat] || 1;
        if (cur >= 8) {
          send(ws, { type: "tx_rejected", reason: "Max level reached" });
          return;
        }
        const cost = Math.round((UPGRADE_BASE_COSTS[msg.weaponId] || 200) * Math.pow(1.48, cur - 1));
        if (ledger.cash < cost) {
          send(ws, { type: "tx_rejected", reason: "Insufficient cash" });
          return;
        }
        ledger.cash -= cost;
        ledger.upgrades[msg.weaponId][msg.stat] = cur + 1;
        scheduleSave();
        send(ws, { type: "tx_ok", cash: ledger.cash, upgrades: ledger.upgrades });
        return;
      }

      if (msg.type === "select_character") {
        if (!VALID_CHARACTERS.has(msg.characterId)) {
          send(ws, { type: "tx_rejected", reason: "Invalid character" });
          return;
        }
        ledger.selectedCharacter = msg.characterId;
        scheduleSave();
        send(ws, { type: "tx_ok", selectedCharacter: ledger.selectedCharacter });
        return;
      }

      if (msg.type === "create_room" || msg.type === "join_room") {
        const prevRoom = getActiveRoom();
        if (prevRoom) {
          removePlayerFromRoom(prevRoom, sessionUid);
          currentRoomId = null;
        }
        let room = null;
        if (msg.type === "create_room") {
          room = createRoom({
            roomId: msg.roomId,
            region: msg.region,
            mode: msg.mode,
            pvpFormat: msg.pvpFormat,
            stage: msg.stage,
            hostUid: sessionUid,
          });
        } else {
          const code = sanitizeText(msg.inviteCode, "", 10).toUpperCase();
          const targetId = code ? inviteIndex.get(code) : sanitizeText(msg.roomId, "", 64);
          if (targetId && rooms.has(targetId)) {
            room = rooms.get(targetId);
          } else if (msg.roomId && !code) {
            room = createRoom({
              roomId: msg.roomId,
              region: msg.region,
              mode: msg.mode,
              pvpFormat: msg.pvpFormat,
              stage: msg.stage,
              hostUid: sessionUid,
            });
          } else {
            send(ws, { type: "error", message: "Room or invite code not found" });
            return;
          }
        }
        const roomCap = room.maxPlayers || maxPlayersForRoom(room.mode, room.pvpFormat);
        if (room.players.size >= roomCap && !room.players.has(sessionUid)) {
          send(ws, { type: "error", message: "Room full" });
          return;
        }
        // Cancel pending disconnect grace timer on reconnect
        const timerKey = `${room.id}:${sessionUid}`;
        if (disconnectTimers.has(timerKey)) {
          clearTimeout(disconnectTimers.get(timerKey));
          disconnectTimers.delete(timerKey);
        }
        currentRoomId = room.id;
        userCurrentRoom.set(sessionUid, room.id);
        const existing = room.players.get(sessionUid);
        const weaponId = ledger.ownedWeapons.has(msg.weaponId) ? msg.weaponId : "RED9";
        const idx = existing ? existing.teamIndex : room.players.size;
        room.players.set(sessionUid, {
          uid: sessionUid,
          playerId: ledger.playerId,
          name: sanitizeText(msg.name, existing?.name || ledger.displayName || "Survivor", 32),
          photoUrl: ledger.photoUrl,
          characterId: ledger.selectedCharacter,
          level: Math.max(1, Number(ledger.highestStage || 1)),
          ready: existing?.ready ?? (room.hostUid === sessionUid),
          weaponId,
          teamIndex: idx,
          team: isTeamPvpFormat(room.pvpFormat) && idx % 2 === 1 ? "B" : "A",
          x: existing?.x ?? 0,
          y: existing?.y ?? 0,
          z: existing?.z ?? 0,
          yaw: existing?.yaw ?? 0,
          hp: existing?.hp ?? 100,
          score: existing?.score ?? 0,
          connected: true,
          lastMoveAt: now,
          ws,
        });
        broadcast(room, roomSnapshot(room));
        return;
      }

      if (msg.type === "set_ready") {
        const room = getActiveRoom();
        if (!room) return;
        const player = room.players.get(sessionUid);
        if (!player) return;
        player.ready = Boolean(msg.ready);
        broadcast(room, roomSnapshot(room));
        return;
      }

      if (msg.type === "kick_member") {
        const room = getActiveRoom();
        if (!room) return;
        if (room.hostUid !== sessionUid) {
          send(ws, { type: "error", message: "Only host can kick members" });
          return;
        }
        const targetUid = sanitizeUid(msg.targetUid);
        if (!targetUid || targetUid === sessionUid || !room.players.has(targetUid)) {
          send(ws, { type: "error", message: "Invalid target member" });
          return;
        }
        const target = room.players.get(targetUid);
        if (target?.ws && target.ws.readyState === 1) {
          send(target.ws, { type: "kicked_from_room", roomId: room.id });
        }
        removePlayerFromRoom(room, targetUid);
        broadcast(room, roomSnapshot(room));
        return;
      }

      if (msg.type === "transfer_leader") {
        const room = getActiveRoom();
        if (!room) return;
        if (room.hostUid !== sessionUid) {
          send(ws, { type: "error", message: "Only host can transfer leadership" });
          return;
        }
        const newHostUid = sanitizeUid(msg.newHostUid);
        if (!newHostUid || !room.players.has(newHostUid)) {
          send(ws, { type: "error", message: "Target member not in room" });
          return;
        }
        room.hostUid = newHostUid;
        broadcast(room, roomSnapshot(room));
        return;
      }

      if (msg.type === "start_room") {
        const room = getActiveRoom();
        if (!room) return;
        if (room.hostUid !== sessionUid) {
          send(ws, { type: "error", message: "Only host can start" });
          return;
        }
        room.status = "PLAYING";
        if (room.mode === "PVP") {
          room.zombies = [];
        } else if (room.mode === "COOP" && room.zombies.length === 0) {
          for (let i = 0; i < 4; i++) spawnRoomZombie(room, false);
        }
        broadcast(room, roomSnapshot(room));
        return;
      }

      if (msg.type === "leave_room") {
        const room = getActiveRoom();
        if (!room) return;
        removePlayerFromRoom(room, sessionUid);
        currentRoomId = null;
        send(ws, { type: "left_room" });
        return;
      }

      if (msg.type === "player_state") {
        const room = getActiveRoom();
        if (!room) return;
        const player = room.players.get(sessionUid);
        if (!player) return;
        const nextX = clamp(msg.x, WORLD_MIN_X, WORLD_MAX_X);
        const nextZ = clamp(msg.z, WORLD_MIN_Z, WORLD_MAX_Z);
        const elapsedSec = Math.max(0.05, (now - player.lastMoveAt) / 1000);
        const maxAllowedDist = Math.max(12, elapsedSec * 28); // generous anti-teleport check
        const moveDist = Math.hypot(nextX - player.x, nextZ - player.z);
        if (moveDist <= maxAllowedDist) {
          player.x = nextX;
          player.z = nextZ;
        }
        player.y = clamp(msg.y, -2, 35);
        player.yaw = Number.isFinite(Number(msg.yaw)) ? Number(msg.yaw) % 360 : player.yaw;
        player.hp = Math.round(clamp(msg.hp, 0, 100));
        player.weaponId = ledger.ownedWeapons.has(msg.weaponId) ? msg.weaponId : player.weaponId;
        player.lastMoveAt = now;
        broadcast(room, {
          type: "player_moved",
          uid: sessionUid,
          x: player.x,
          y: player.y,
          z: player.z,
          yaw: player.yaw,
          hp: player.hp,
          weaponId: player.weaponId,
        }, ws);
        return;
      }

      if (msg.type === "zombie_hit") {
        const room = getActiveRoom();
        if (!room) return;
        const zId = parseInt(msg.zombieId, 10);
        const dmg = clamp(msg.damage, 1, 500);
        const idx = room.zombies.findIndex((z) => z.id === zId);
        if (idx === -1) return;
        const z = room.zombies[idx];
        const effDmg = z.type === "ARMORED" && !msg.headshot ? dmg * 0.65 : dmg;
        z.hp -= effDmg;
        if (z.hp <= 0) {
          room.zombies.splice(idx, 1);
          const p = room.players.get(sessionUid);
          if (p) p.score += z.type === "BOSS" ? 600 : 60;
          broadcast(room, { type: "zombie_killed", zombieId: zId, killerUid: sessionUid });
        } else {
          broadcast(room, { type: "zombie_damaged", zombieId: zId, hp: Math.round(z.hp) });
        }
        return;
      }

      if (msg.type === "pvp_hit") {
        const room = getActiveRoom();
        if (!room) return;
        if (room.mode !== "PVP") return;
        const target = room.players.get(sanitizeUid(msg.targetUid));
        if (!target || target.uid === sessionUid) return;
        const dmg = Math.round(clamp(msg.damage, 1, 65));
        target.hp = Math.max(0, target.hp - dmg);
        send(target.ws, { type: "pvp_damage", fromUid: sessionUid, damage: dmg, hp: target.hp });
        return;
      }

      if (msg.type === "gift") {
        const room = getActiveRoom();
        if (!room) return;
        if (room.mode !== "COOP") return;
        const kind = msg.kind === "AMMO" ? "AMMO" : "HEAL";
        const amount = kind === "AMMO" ? clamp(msg.amount || 18, 1, 40) : clamp(msg.amount || 25, 1, 60);
        broadcast(room, { type: "gift_received", fromUid: sessionUid, kind, amount }, ws);
        return;
      }

      if (msg.type === "stage_clear") {
        const stage = clamp(parseInt(msg.stage || "0", 10), 1, MAX_STAGE);
        if (ledger.clearedStages.has(stage)) {
          send(ws, { type: "stage_reward", stage, replay: true, cashAdded: 0, gemsAdded: 0 });
          return;
        }
        ledger.clearedStages.add(stage);
        const isBoss = stage % 5 === 0;
        const cashAdded = 120 + stage * 45 + (isBoss ? 500 : 0);
        const gemsAdded = isBoss ? 4 : 1;
        ledger.cash += cashAdded;
        ledger.gems += gemsAdded;
        if (stage >= ledger.highestStage) ledger.highestStage = Math.min(MAX_STAGE, stage + 1);
        scheduleSave();
        send(ws, {
          type: "stage_reward",
          stage,
          replay: false,
          cashAdded,
          gemsAdded,
          cash: ledger.cash,
          gems: ledger.gems,
          highestStage: ledger.highestStage,
        });
      }
    });

    ws.on("close", () => {
      if (sessionUid && onlineSockets.get(sessionUid) === ws) {
        onlineSockets.delete(sessionUid);
        notifyFriendsPresence(sessionUid);
      }
      for (const q of Object.values(matchmakeQueues)) {
        for (let i = q.length - 1; i >= 0; i--) {
          if (q[i].ws === ws) q.splice(i, 1);
        }
      }
      const room = getActiveRoom();
      if (!room || !sessionUid) return;
      const player = room.players.get(sessionUid);
      if (!player || player.ws !== ws) return;
      player.connected = false;
      player.ws = null;
      broadcast(room, { type: "player_disconnected", uid: sessionUid, graceMs: disconnectGraceMs });
      const timerKey = `${room.id}:${sessionUid}`;
      const timer = setTimeout(() => {
        disconnectTimers.delete(timerKey);
        if (rooms.has(room.id)) {
          const cur = rooms.get(room.id).players.get(sessionUid);
          if (cur && !cur.connected) removePlayerFromRoom(rooms.get(room.id), sessionUid);
        }
      }, disconnectGraceMs);
      if (timer.unref) timer.unref();
      disconnectTimers.set(timerKey, timer);
    });
  });

  function close() {
    clearInterval(tickTimer);
    if (saveTimer) clearTimeout(saveTimer);
    for (const t of disconnectTimers.values()) clearTimeout(t);
    disconnectTimers.clear();
    return new Promise((resolve) => {
      wss.close(() => httpServer.close(resolve));
    });
  }

  return { httpServer, wss, close, rooms, ledgers };
}

if (require.main === module) {
  const app = createServerApp();
  app.httpServer.listen(PORT, HOST, () => {
    console.log(`Zombie Survival 3D WS server listening on ${HOST}:${PORT} (regions: ${REGIONS.join(", ")})`);
  });
}

module.exports = {
  createServerApp,
  verifyFacebookAccessToken,
  generateStablePlayerId,
  WEAPON_PRICES,
  UPGRADE_BASE_COSTS,
  REGIONS,
};
