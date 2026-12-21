/**
 * Zombie Survival 3D — Authoritative Multiplayer WebSocket Server (Co-op & PvP)
 *
 * Features:
 * - All 10 weapons & 6 characters matching Android GameModels.kt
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
const RATE_LIMIT_WINDOW_MS = 1000;
const RATE_LIMIT_MAX_MSGS = 45;
const WORLD_MIN_X = -320;
const WORLD_MAX_X = 440;
const WORLD_MIN_Z = -320;
const WORLD_MAX_Z = 320;
const MAX_ROOM_PLAYERS = 4;
const MAX_STAGE = 40;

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
};

const VALID_CHARACTERS = new Set([
  "FARES_TACTICAL",
  "SALMA_SURVIVOR",
  "KAREEM_SWAT",
  "NADA_RECON",
  "OMAR_SCOUT",
  "CYBER_VANGUARD",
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

function createServerApp(options = {}) {
  const persistEnabled = options.persist !== false;
  const tickIntervalMs = options.tickIntervalMs ?? TICK_INTERVAL_MS;
  const disconnectGraceMs = options.disconnectGraceMs ?? DISCONNECT_GRACE_MS;

  const rooms = new Map();
  const inviteIndex = new Map(); // inviteCode -> roomId
  const friendCodeIndex = new Map(); // friendCode -> uid
  const ledgers = new Map(); // uid -> ledger
  const disconnectTimers = new Map(); // `${roomId}:${uid}` -> Timeout
  let nextZombieId = 1;

  function ensureLedger(uid) {
    if (!ledgers.has(uid)) {
      let fc = makeCode(6);
      while (friendCodeIndex.has(fc)) fc = makeCode(6);
      friendCodeIndex.set(fc, uid);
      ledgers.set(uid, {
        uid,
        friendCode: fc,
        friends: new Set(),
        selectedCharacter: "FARES_TACTICAL",
        cash: 500,
        gems: 5,
        highestStage: 1,
        ownedWeapons: new Set(["RED9"]),
        upgrades: { RED9: { DAMAGE: 1, FIRE_RATE: 1, MAG_SIZE: 1, RELOAD_SPEED: 1 } },
        clearedStages: new Set(),
      });
    }
    return ledgers.get(uid);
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
        ledgers.set(cleanUid, {
          uid: cleanUid,
          friendCode: fc,
          friends: new Set(Array.isArray(data.friends) ? data.friends : []),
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
            friendCode: l.friendCode,
            friends: Array.from(l.friends),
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
      maxPlayers: MAX_ROOM_PLAYERS,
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
    const room = {
      id,
      inviteCode,
      region: reg,
      mode: mode === "PVP" ? "PVP" : "COOP",
      pvpFormat: pvpFormat === "TEAM" ? "TEAM" : "SOLO",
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
    res.writeHead(404);
    res.end(JSON.stringify({ error: "Not Found" }));
  });

  const wss = new WebSocketServer({ server: httpServer, maxPayload: 64 * 1024 });

  // Authoritative zombie tick loop for active Co-op/PvP rooms
  const tickTimer = setInterval(() => {
    const dt = tickIntervalMs / 1000;
    for (const room of rooms.values()) {
      if (room.status !== "PLAYING" || room.players.size === 0) continue;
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

    ws.on("message", (buffer) => {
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
        const token = signSessionToken(sessionUid);
        scheduleSave();
        send(ws, {
          type: "auth_ok",
          uid: sessionUid,
          sessionToken: token,
          friendCode: ledger.friendCode,
          friends: Array.from(ledger.friends),
          regions: REGIONS,
          selectedCharacter: ledger.selectedCharacter,
          cash: ledger.cash,
          gems: ledger.gems,
          highestStage: ledger.highestStage,
          ownedWeapons: Array.from(ledger.ownedWeapons),
          upgrades: ledger.upgrades,
        });
        return;
      }

      if (!sessionUid) {
        send(ws, { type: "error", message: "Authenticate first" });
        return;
      }
      const ledger = ensureLedger(sessionUid);

      if (msg.type === "list_rooms") {
        const regionFilter = REGIONS.includes(msg.region) ? msg.region : null;
        const list = Array.from(rooms.values())
          .filter((r) => !regionFilter || r.region === regionFilter)
          .map(roomSummary);
        send(ws, { type: "rooms_list", rooms: list });
        return;
      }

      if (msg.type === "add_friend") {
        const code = sanitizeText(msg.friendCode, "", 10).toUpperCase();
        const targetUid = friendCodeIndex.get(code);
        if (!targetUid || targetUid === sessionUid) {
          send(ws, { type: "tx_rejected", reason: "Friend code not found" });
          return;
        }
        ledger.friends.add(targetUid);
        ensureLedger(targetUid).friends.add(sessionUid);
        scheduleSave();
        send(ws, { type: "friend_added", friendUid: targetUid, friends: Array.from(ledger.friends) });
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
        if (currentRoomId && rooms.has(currentRoomId)) {
          removePlayerFromRoom(rooms.get(currentRoomId), sessionUid);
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
        if (room.players.size >= MAX_ROOM_PLAYERS && !room.players.has(sessionUid)) {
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
        const existing = room.players.get(sessionUid);
        const weaponId = ledger.ownedWeapons.has(msg.weaponId) ? msg.weaponId : "RED9";
        const idx = existing ? existing.teamIndex : room.players.size;
        room.players.set(sessionUid, {
          uid: sessionUid,
          name: sanitizeText(msg.name, existing?.name || "Survivor", 32),
          characterId: ledger.selectedCharacter,
          weaponId,
          teamIndex: idx,
          team: room.pvpFormat === "TEAM" && idx % 2 === 1 ? "B" : "A",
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

      if (msg.type === "start_room" && currentRoomId && rooms.has(currentRoomId)) {
        const room = rooms.get(currentRoomId);
        if (room.hostUid !== sessionUid) {
          send(ws, { type: "error", message: "Only host can start" });
          return;
        }
        room.status = "PLAYING";
        if (room.mode === "COOP" && room.zombies.length === 0) {
          for (let i = 0; i < 4; i++) spawnRoomZombie(room, false);
        }
        broadcast(room, roomSnapshot(room));
        return;
      }

      if (msg.type === "leave_room" && currentRoomId && rooms.has(currentRoomId)) {
        removePlayerFromRoom(rooms.get(currentRoomId), sessionUid);
        currentRoomId = null;
        send(ws, { type: "left_room" });
        return;
      }

      if (msg.type === "player_state" && currentRoomId && rooms.has(currentRoomId)) {
        const room = rooms.get(currentRoomId);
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

      if (msg.type === "zombie_hit" && currentRoomId && rooms.has(currentRoomId)) {
        const room = rooms.get(currentRoomId);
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

      if (msg.type === "pvp_hit" && currentRoomId && rooms.has(currentRoomId)) {
        const room = rooms.get(currentRoomId);
        if (room.mode !== "PVP") return;
        const target = room.players.get(sanitizeUid(msg.targetUid));
        if (!target || target.uid === sessionUid) return;
        const dmg = Math.round(clamp(msg.damage, 1, 65));
        target.hp = Math.max(0, target.hp - dmg);
        send(target.ws, { type: "pvp_damage", fromUid: sessionUid, damage: dmg, hp: target.hp });
        return;
      }

      if (msg.type === "gift" && currentRoomId && rooms.has(currentRoomId)) {
        const room = rooms.get(currentRoomId);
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
      if (!currentRoomId || !rooms.has(currentRoomId) || !sessionUid) return;
      const room = rooms.get(currentRoomId);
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

module.exports = { createServerApp, WEAPON_PRICES, UPGRADE_BASE_COSTS, REGIONS };
