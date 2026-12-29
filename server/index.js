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
const APPLE_CLIENT_ID = (process.env.APPLE_CLIENT_ID || "").trim();
const LINK_CODE_TTL_MS = Math.max(60_000, parseInt(process.env.LINK_CODE_TTL_MS || "600000", 10));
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
  "BILAL_PILOT",
  "FARAH_BIOCHEM",
  "ADEL_BREACHER",
  "NOUR_SHARPSHOOTER",
  "SAMI_HAZMAT",
]);

const VALID_AGE_GROUPS = new Set([
  "",
  "TEEN_13_15",
  "YOUNG_16_17",
  "ADULT_18_PLUS",
  "PREFER_NOT_TO_SAY",
]);

const CURRENT_SAVE_VERSION = 3;
const MAX_OPERATION_LOG = 40;

const VALID_STATS = new Set(["DAMAGE", "FIRE_RATE", "MAG_SIZE", "RELOAD_SPEED"]);

const EQUIPMENT_PRICES = {
  SCOUT_HELMET: { price: 420, slot: "HELMET" },
  SWAT_HELMET: { price: 980, slot: "HELMET" },
  TITAN_HELMET: { price: 1950, slot: "HELMET" },
  KEVLAR_VEST: { price: 650, slot: "ARMOR" },
  MILITARY_PLATE: { price: 1480, slot: "ARMOR" },
  EXO_ARMOR: { price: 2850, slot: "ARMOR" },
  RIOT_SHIELD_RIG: { price: 2150, slot: "ARMOR" },
  UTILITY_POUCH: { price: 480, slot: "" },
  FIELD_RUCKSACK: { price: 1250, slot: "" },
  TRAUMA_KIT: { price: 540, slot: "" },
  NANO_MED_RIG: { price: 1650, slot: "" },
  HYDRATION_PACK: { price: 580, slot: "" },
  SURVIVAL_RATION_BELT: { price: 890, slot: "" },
  RECON_COMPASS: { price: 720, slot: "" },
  HAZARD_FILTER: { price: 1120, slot: "" },
  FAST_MAG_RIG: { price: 940, slot: "UTILITY" },
  TACTICAL_GLOVES: { price: 560, slot: "UTILITY" },
  SQUAD_RADIO: { price: 820, slot: "" },
  ENGINEER_TOOLKIT: { price: 1180, slot: "" },
  COMBAT_BOOTS: { price: 520, slot: "" },
  ASSAULT_GREAVES: { price: 1340, slot: "" },
};

const BACKPACK_PRICES = {
  1: 0,
  2: 750,
  3: 1800,
  4: 3600,
  5: 6200,
  6: 9500,
};

const SPECIAL_OFFER_WEAPON = "SHOTGUN";
const SPECIAL_OFFER_DISCOUNT_PRICE = 650;
const MEDKIT_PRICE = 140;
const GRENADE_PRICE = 110;
const AMMO_BUNDLE_PRICE = 95;
const GEM_SELL_PRICE = 90;
const MAX_PROCESSED_TX_IDS = 200;

const CRAFT_RECIPES = {
  CRAFT_AMMO: { scrap: 3, gunpowder: 2, herbs: 0, electronics: 0 },
  CRAFT_GRENADE: { scrap: 2, gunpowder: 3, herbs: 0, electronics: 1 },
  CRAFT_MEDKIT: { scrap: 1, gunpowder: 0, herbs: 3, electronics: 0 },
};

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

const APPLE_JWKS_URL = "https://appleid.apple.com/auth/keys";
const APPLE_ISSUER = "https://appleid.apple.com";
const APPLE_JWKS_CACHE_MS = 60 * 60 * 1000;

function decodeBase64UrlJson(segment) {
  if (typeof segment !== "string" || !segment) return null;
  try {
    return JSON.parse(Buffer.from(segment, "base64url").toString("utf8"));
  } catch {
    return null;
  }
}

/**
 * Verifies a Sign in with Apple RS256 identity token (JWT) strictly server-side using
 * Apple's public JWKS keys and Node's built-in crypto module (zero external dependencies).
 * Fails closed whenever APPLE_CLIENT_ID is empty or any claim/signature check fails.
 */
function createAppleTokenVerifier(defaultFetchFn) {
  let cachedKeys = [];
  let cachedAtMs = 0;

  async function fetchAppleKeys(fetchFn, forceRefresh = false) {
    const now = Date.now();
    if (!forceRefresh && cachedKeys.length > 0 && now - cachedAtMs < APPLE_JWKS_CACHE_MS) {
      return cachedKeys;
    }
    const controller = typeof AbortController !== "undefined" ? new AbortController() : null;
    const timeoutId = controller ? setTimeout(() => controller.abort(), 8000) : null;
    if (timeoutId && typeof timeoutId.unref === "function") timeoutId.unref();
    try {
      const res = await fetchFn(APPLE_JWKS_URL, controller ? { signal: controller.signal } : {});
      if (!res || !res.ok) return null;
      const body = await res.json();
      if (!body || !Array.isArray(body.keys)) return null;
      cachedKeys = body.keys.filter((k) => k && k.kty === "RSA" && k.kid && k.n && k.e);
      cachedAtMs = Date.now();
      return cachedKeys;
    } catch {
      return null;
    } finally {
      if (timeoutId) clearTimeout(timeoutId);
    }
  }

  return async function verifyAppleIdentityToken(idToken, appleClientId, overrideFetchFn) {
    const allowedAudiences = String(appleClientId || "")
      .split(",")
      .map((s) => s.trim())
      .filter(Boolean);
    if (allowedAudiences.length === 0) {
      return {
        ok: false,
        code: "APPLE_NOT_CONFIGURED",
        message: "Server APPLE_CLIENT_ID is not configured. Add Apple Developer Service ID credentials to server .env to enable Sign in with Apple.",
      };
    }
    if (typeof idToken !== "string") {
      return { ok: false, code: "APPLE_INVALID_TOKEN", message: "Invalid Sign in with Apple identity token format." };
    }
    const parts = idToken.trim().split(".");
    if (parts.length !== 3 || !parts[0] || !parts[1] || !parts[2]) {
      return { ok: false, code: "APPLE_INVALID_TOKEN", message: "Invalid Sign in with Apple identity token format." };
    }
    const header = decodeBase64UrlJson(parts[0]);
    const payload = decodeBase64UrlJson(parts[1]);
    if (!header || !payload) {
      return { ok: false, code: "APPLE_INVALID_TOKEN", message: "Malformed Sign in with Apple JWT payload." };
    }
    if (header.alg !== "RS256" || typeof header.kid !== "string" || !header.kid.trim()) {
      return { ok: false, code: "APPLE_UNSUPPORTED_ALG", message: "Apple identity token must use RS256 with a valid key ID." };
    }
    const fetchFn = overrideFetchFn || defaultFetchFn;
    if (typeof fetchFn !== "function") {
      return { ok: false, code: "APPLE_FETCH_UNAVAILABLE", message: "HTTP fetch unavailable on server runtime." };
    }

    let keys = await fetchAppleKeys(fetchFn, false);
    if (!keys) {
      return { ok: false, code: "APPLE_JWKS_UNAVAILABLE", message: "Could not fetch Apple public signing keys." };
    }
    let jwk = keys.find((k) => k.kid === header.kid);
    if (!jwk) {
      keys = await fetchAppleKeys(fetchFn, true);
      if (!keys) {
        return { ok: false, code: "APPLE_JWKS_UNAVAILABLE", message: "Could not refresh Apple public signing keys." };
      }
      jwk = keys.find((k) => k.kid === header.kid);
    }
    if (!jwk) {
      return { ok: false, code: "APPLE_KEY_NOT_FOUND", message: "Matching Apple signing key not found." };
    }

    let signatureOk = false;
    try {
      const publicKey = crypto.createPublicKey({ key: jwk, format: "jwk" });
      const signingInput = Buffer.from(`${parts[0]}.${parts[1]}`, "utf8");
      const signature = Buffer.from(parts[2], "base64url");
      signatureOk = crypto.verify("RSA-SHA256", signingInput, publicKey, signature);
    } catch {
      signatureOk = false;
    }
    if (!signatureOk) {
      return { ok: false, code: "APPLE_SIGNATURE_INVALID", message: "Apple identity token signature verification failed." };
    }

    const nowSec = Math.floor(Date.now() / 1000);
    if (payload.iss !== APPLE_ISSUER) {
      return { ok: false, code: "APPLE_ISS_MISMATCH", message: "Invalid Apple token issuer." };
    }
    const aud = typeof payload.aud === "string" ? payload.aud : "";
    if (!aud || !allowedAudiences.includes(aud)) {
      return { ok: false, code: "APPLE_AUD_MISMATCH", message: "Apple token audience does not match configured APPLE_CLIENT_ID." };
    }
    if (typeof payload.exp !== "number" || !Number.isFinite(payload.exp) || payload.exp + 60 < nowSec) {
      return { ok: false, code: "APPLE_TOKEN_EXPIRED", message: "Apple identity token has expired. Please sign in again." };
    }
    if (typeof payload.iat === "number" && payload.iat > nowSec + 300) {
      return { ok: false, code: "APPLE_TOKEN_FUTURE", message: "Apple identity token issued-at timestamp is invalid." };
    }
    const appleSub = sanitizeText(String(payload.sub || ""), "", 128);
    if (!appleSub || appleSub.length < 3) {
      return { ok: false, code: "APPLE_BAD_SUB", message: "Missing Apple user identifier (sub)." };
    }
    const email = typeof payload.email === "string" ? sanitizeText(payload.email, "", 120) : "";
    return {
      ok: true,
      appleId: appleSub,
      email,
      emailVerified: payload.email_verified === true || payload.email_verified === "true",
    };
  };
}

function makeAppleUid(appleSub) {
  const hash = crypto.createHash("sha256").update(String(appleSub), "utf8").digest("hex").slice(0, 20);
  return sanitizeUid(`ap_${hash}`);
}

const verifyAppleIdentityToken = createAppleTokenVerifier(globalThis.fetch);

function createServerApp(options = {}) {
  const persistEnabled = options.persist !== false;
  const dataDir = path.resolve(options.dataDir || DATA_DIR);
  const stateFile = path.resolve(dataDir, "state.json");
  const tickIntervalMs = options.tickIntervalMs ?? TICK_INTERVAL_MS;
  const disconnectGraceMs = options.disconnectGraceMs ?? DISCONNECT_GRACE_MS;
  const fetchFn = options.fetchFn || globalThis.fetch;
  const fbAppId = options.facebookAppId ?? FACEBOOK_APP_ID;
  const fbAppSecret = options.facebookAppSecret ?? FACEBOOK_APP_SECRET;
  const appleClientId = options.appleClientId ?? APPLE_CLIENT_ID;
  const linkCodeTtlMs = options.linkCodeTtlMs ?? LINK_CODE_TTL_MS;

  const rooms = new Map();
  const inviteIndex = new Map(); // inviteCode -> roomId
  const friendCodeIndex = new Map(); // friendCode -> uid
  const playerIdIndex = new Map(); // playerId -> uid
  const facebookIndex = new Map(); // facebookId -> uid
  const appleIndex = new Map(); // appleId -> uid
  const uidAliasIndex = new Map(); // linked secondary uid -> canonical primary uid
  const verifyAppleToken = createAppleTokenVerifier(fetchFn);
  const linkCodes = new Map(); // sha256(code) -> { primaryUid, expiresAt }
  const onlineSockets = new Map(); // uid -> ws
  const userCurrentRoom = new Map(); // uid -> roomId
  const pendingInvites = new Map(); // inviteId -> { id, fromUid, toUid, roomId, inviteCode, mode, stage, createdAt }

  function resolveCanonicalUid(rawUid) {
    let cur = sanitizeUid(rawUid);
    if (!cur) return null;
    const seen = new Set();
    while (uidAliasIndex.has(cur) && !seen.has(cur)) {
      seen.add(cur);
      cur = uidAliasIndex.get(cur);
    }
    return cur;
  }

  function hashLinkCode(code) {
    return crypto.createHash("sha256").update(String(code || "").trim().toUpperCase()).digest("hex");
  }

  function generateSecureLinkCode() {
    const alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    const bytes = crypto.randomBytes(8);
    let out = "";
    for (let i = 0; i < 8; i++) {
      out += alphabet[bytes[i] % alphabet.length];
    }
    return out;
  }

  function pruneExpiredLinkCodes() {
    const now = Date.now();
    for (const [k, v] of linkCodes.entries()) {
      if (!v || v.expiresAt <= now) linkCodes.delete(k);
    }
  }

  function mergeLedgersForLink(primary, secondary) {
    if (!secondary || secondary.uid === primary.uid) return primary;
    for (const w of secondary.ownedWeapons || []) primary.ownedWeapons.add(w);
    for (const e of secondary.ownedEquipment || []) primary.ownedEquipment.add(e);
    for (const s of secondary.clearedStages || []) primary.clearedStages.add(s);
    for (const p of secondary.authProviders || []) primary.authProviders.add(p);
    for (const f of secondary.friends || []) {
      if (f !== primary.uid) primary.friends.add(f);
    }
    primary.highestStage = Math.max(primary.highestStage || 1, secondary.highestStage || 1);
    primary.backpackTier = Math.max(primary.backpackTier || 1, secondary.backpackTier || 1);
    primary.tutorialStep = Math.max(primary.tutorialStep || 0, secondary.tutorialStep || 0);
    primary.tutorialCompleted = Boolean(primary.tutorialCompleted || secondary.tutorialCompleted);
    primary.tutorialSkipped = Boolean(primary.tutorialSkipped || secondary.tutorialSkipped);
    primary.tutorialRewardClaimed = Boolean(primary.tutorialRewardClaimed || secondary.tutorialRewardClaimed);
    // Keep non-duplicating max balance so repeated account links cannot mint infinite currency
    primary.cash = Math.max(primary.cash || 0, secondary.cash || 0);
    primary.gems = Math.max(primary.gems || 0, secondary.gems || 0);
    primary.medkits = Math.max(primary.medkits || 0, secondary.medkits || 0);
    primary.grenades = Math.max(primary.grenades || 0, secondary.grenades || 0);
    primary.foodRations = Math.max(primary.foodRations || 0, secondary.foodRations || 0);
    primary.waterBottles = Math.max(primary.waterBottles || 0, secondary.waterBottles || 0);
    primary.scrap = Math.max(primary.scrap || 0, secondary.scrap || 0);
    primary.gunpowder = Math.max(primary.gunpowder || 0, secondary.gunpowder || 0);
    primary.herbs = Math.max(primary.herbs || 0, secondary.herbs || 0);
    primary.electronics = Math.max(primary.electronics || 0, secondary.electronics || 0);
    primary.rareParts = Math.max(primary.rareParts || 0, secondary.rareParts || 0);
    if (secondary.upgrades && typeof secondary.upgrades === "object") {
      for (const [wId, stats] of Object.entries(secondary.upgrades)) {
        if (!stats || typeof stats !== "object") continue;
        if (!primary.upgrades[wId]) primary.upgrades[wId] = {};
        for (const [stat, lvl] of Object.entries(stats)) {
          primary.upgrades[wId][stat] = Math.max(
            Number(primary.upgrades[wId][stat]) || 1,
            Number(lvl) || 1
          );
        }
      }
    }
    if (secondary.ammoReserve && typeof secondary.ammoReserve === "object") {
      for (const [wId, qty] of Object.entries(secondary.ammoReserve)) {
        primary.ammoReserve[wId] = Math.max(
          Number(primary.ammoReserve[wId]) || 0,
          Number(qty) || 0
        );
      }
    }
    if (secondary.facebookId && !primary.facebookId) {
      primary.facebookId = secondary.facebookId;
      facebookIndex.set(secondary.facebookId, primary.uid);
    } else if (secondary.facebookId && facebookIndex.get(secondary.facebookId) === secondary.uid) {
      facebookIndex.set(secondary.facebookId, primary.uid);
    }
    if (secondary.appleId && !primary.appleId) {
      primary.appleId = secondary.appleId;
      appleIndex.set(secondary.appleId, primary.uid);
    } else if (secondary.appleId && appleIndex.get(secondary.appleId) === secondary.uid) {
      appleIndex.set(secondary.appleId, primary.uid);
    }
    for (const txId of secondary.processedTxIds || []) {
      if (!primary.processedTxIds.includes(txId)) {
        primary.processedTxIds.push(txId);
      }
    }
    if (primary.processedTxIds.length > MAX_PROCESSED_TX_IDS) {
      primary.processedTxIds = primary.processedTxIds.slice(-MAX_PROCESSED_TX_IDS);
    }
    for (const w of primary.ownedWeapons) {
      if (!primary.weaponBagOrder.includes(w)) primary.weaponBagOrder.push(w);
    }
    primary.inventoryVersion = (primary.inventoryVersion || 1) + 1;
    primary.updatedAt = Date.now();
    primary.lastSeen = Date.now();
    uidAliasIndex.set(secondary.uid, primary.uid);
    if (secondary.playerId) playerIdIndex.set(secondary.playerId, primary.uid);
    return primary;
  }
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
        appleId: "",
        authProviders: new Set(),
        friendCode: fc,
        friends: new Set(),
        incomingRequests: new Set(),
        outgoingRequests: new Set(),
        selectedCharacter: "FARES_TACTICAL",
        cash: 600,
        gems: 8,
        highestStage: 1,
        ownedWeapons: new Set(["RED9"]),
        ownedEquipment: new Set(),
        equippedHelmet: "",
        equippedArmor: "",
        equippedUtility: "",
        equippedWeapon: "RED9",
        primaryWeaponSlot: "RED9",
        secondaryWeaponSlot: "",
        activeSlot: 1,
        weaponBagOrder: ["RED9"],
        loadoutModifiedAt: 0,
        upgrades: { RED9: { DAMAGE: 1, FIRE_RATE: 1, MAG_SIZE: 1, RELOAD_SPEED: 1 } },
        clearedStages: new Set(),
        backpackTier: 1,
        medkits: 3,
        grenades: 2,
        foodRations: 3,
        waterBottles: 3,
        ammoReserve: { RED9: 84 },
        scrap: 8,
        gunpowder: 6,
        herbs: 5,
        electronics: 3,
        rareParts: 0,
        treasures: {},
        dailyStreak: 0,
        lastDailyClaimDay: 0,
        tutorialStep: 0,
        tutorialCompleted: false,
        tutorialSkipped: false,
        tutorialRewardClaimed: false,
        ageGroup: "",
        profileCompleted: false,
        saveVersion: CURRENT_SAVE_VERSION,
        operationLog: [],
        processedTxIds: [],
        inventoryVersion: 1,
        lastSeen: Date.now(),
        updatedAt: Date.now(),
      });
    }
    const l = ledgers.get(uid);
    if (!l.ownedEquipment) l.ownedEquipment = new Set();
    if (!Array.isArray(l.weaponBagOrder)) l.weaponBagOrder = Array.from(l.ownedWeapons);
    if (!Number.isFinite(l.loadoutModifiedAt)) l.loadoutModifiedAt = 0;
    if (!l.ammoReserve || typeof l.ammoReserve !== "object") l.ammoReserve = { RED9: 84 };
    if (!l.treasures || typeof l.treasures !== "object") l.treasures = {};
    if (!Array.isArray(l.processedTxIds)) l.processedTxIds = [];
    if (!Array.isArray(l.operationLog)) l.operationLog = [];
    if (typeof l.ageGroup !== "string" || !VALID_AGE_GROUPS.has(l.ageGroup)) l.ageGroup = "";
    if (typeof l.profileCompleted !== "boolean") l.profileCompleted = false;
    if (!Number.isFinite(l.saveVersion)) l.saveVersion = CURRENT_SAVE_VERSION;
    if (!Number.isFinite(l.inventoryVersion)) l.inventoryVersion = 1;
    if (!Number.isFinite(l.backpackTier)) l.backpackTier = 1;
    if (!Number.isFinite(l.dailyStreak)) l.dailyStreak = 0;
    if (!Number.isFinite(l.lastDailyClaimDay)) l.lastDailyClaimDay = 0;
    if (!Number.isFinite(l.tutorialStep)) l.tutorialStep = 0;
    if (typeof l.tutorialCompleted !== "boolean") l.tutorialCompleted = false;
    if (typeof l.tutorialSkipped !== "boolean") l.tutorialSkipped = false;
    if (typeof l.tutorialRewardClaimed !== "boolean") l.tutorialRewardClaimed = false;
    if (!Number.isFinite(l.medkits)) l.medkits = 3;
    if (!Number.isFinite(l.grenades)) l.grenades = 2;
    if (!Number.isFinite(l.foodRations)) l.foodRations = 3;
    if (!Number.isFinite(l.waterBottles)) l.waterBottles = 3;
    if (!Number.isFinite(l.scrap)) l.scrap = 8;
    if (!Number.isFinite(l.gunpowder)) l.gunpowder = 6;
    if (!Number.isFinite(l.herbs)) l.herbs = 5;
    if (!Number.isFinite(l.electronics)) l.electronics = 3;
    if (!Number.isFinite(l.rareParts)) l.rareParts = 0;
    if (l.playerId && !playerIdIndex.has(l.playerId)) playerIdIndex.set(l.playerId, uid);
    return l;
  }

  function appendOpLog(ledger, entry) {
    const clean = sanitizeText(entry, "", 120);
    if (!clean) return;
    if (!Array.isArray(ledger.operationLog)) ledger.operationLog = [];
    ledger.operationLog.push(`${Date.now()}|${clean}`);
    if (ledger.operationLog.length > MAX_OPERATION_LOG) {
      ledger.operationLog = ledger.operationLog.slice(-MAX_OPERATION_LOG);
    }
    ledger.saveVersion = CURRENT_SAVE_VERSION;
  }

  function inventoryPayload(ledger) {
    return {
      playerId: ledger.playerId,
      displayName: ledger.displayName || "Survivor",
      // Private to owner-only inventory sync; NEVER included in friends/rooms/public state
      ageGroup: VALID_AGE_GROUPS.has(ledger.ageGroup) ? ledger.ageGroup : "",
      profileCompleted: Boolean(ledger.profileCompleted),
      saveVersion: Math.max(CURRENT_SAVE_VERSION, Number(ledger.saveVersion) || CURRENT_SAVE_VERSION),
      operationLog: Array.isArray(ledger.operationLog) ? ledger.operationLog.slice(-MAX_OPERATION_LOG) : [],
      inventoryVersion: ledger.inventoryVersion || 1,
      updatedAt: ledger.updatedAt || Date.now(),
      selectedCharacter: ledger.selectedCharacter,
      cash: ledger.cash,
      gems: ledger.gems,
      highestStage: ledger.highestStage,
      clearedStages: Array.from(ledger.clearedStages),
      ownedWeapons: Array.from(ledger.ownedWeapons),
      ownedEquipment: Array.from(ledger.ownedEquipment || []),
      equippedHelmet: ledger.equippedHelmet || "",
      equippedArmor: ledger.equippedArmor || "",
      equippedUtility: ledger.equippedUtility || "",
      equippedWeapon: ledger.equippedWeapon || "RED9",
      primaryWeaponSlot: ledger.primaryWeaponSlot || ledger.equippedWeapon || "RED9",
      secondaryWeaponSlot: ledger.secondaryWeaponSlot || "",
      activeSlot: ledger.activeSlot === 2 ? 2 : 1,
      weaponBagOrder: Array.isArray(ledger.weaponBagOrder)
        ? ledger.weaponBagOrder.filter((w) => ledger.ownedWeapons.has(w))
        : Array.from(ledger.ownedWeapons),
      loadoutModifiedAt: Number(ledger.loadoutModifiedAt) || 0,
      upgrades: ledger.upgrades,
      backpackTier: clamp(ledger.backpackTier || 1, 1, 6),
      medkits: Math.max(0, Number(ledger.medkits) || 0),
      grenades: Math.max(0, Number(ledger.grenades) || 0),
      foodRations: Math.max(0, Number(ledger.foodRations ?? 3) || 0),
      waterBottles: Math.max(0, Number(ledger.waterBottles ?? 3) || 0),
      ammoReserve: ledger.ammoReserve || {},
      scrap: Math.max(0, Number(ledger.scrap) || 0),
      gunpowder: Math.max(0, Number(ledger.gunpowder) || 0),
      herbs: Math.max(0, Number(ledger.herbs) || 0),
      electronics: Math.max(0, Number(ledger.electronics) || 0),
      rareParts: Math.max(0, Number(ledger.rareParts) || 0),
      treasures: ledger.treasures || {},
      dailyStreak: Math.max(0, Number(ledger.dailyStreak) || 0),
      lastDailyClaimDay: Math.max(0, Number(ledger.lastDailyClaimDay) || 0),
      tutorialStep: Math.max(0, Number(ledger.tutorialStep) || 0),
      tutorialCompleted: Boolean(ledger.tutorialCompleted),
      tutorialSkipped: Boolean(ledger.tutorialSkipped),
      tutorialRewardClaimed: Boolean(ledger.tutorialRewardClaimed),
    };
  }

  function sanitizeTxId(raw) {
    if (typeof raw !== "string") return "";
    const s = raw.trim();
    if (s.length < 4 || s.length > 64) return "";
    return /^[a-zA-Z0-9._:-]+$/.test(s) ? s : "";
  }

  function recordTxId(ledger, txId) {
    if (!txId) return;
    if (!Array.isArray(ledger.processedTxIds)) ledger.processedTxIds = [];
    if (!ledger.processedTxIds.includes(txId)) {
      ledger.processedTxIds.push(txId);
      if (ledger.processedTxIds.length > MAX_PROCESSED_TX_IDS) {
        ledger.processedTxIds = ledger.processedTxIds.slice(-MAX_PROCESSED_TX_IDS);
      }
    }
    ledger.inventoryVersion = (ledger.inventoryVersion || 1) + 1;
    ledger.updatedAt = Date.now();
  }

  function hasProcessedTx(ledger, txId) {
    return Boolean(txId && Array.isArray(ledger.processedTxIds) && ledger.processedTxIds.includes(txId));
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
        const st = presenceStatusFor(fl.uid);
        return {
          uid: fl.uid,
          playerId: fl.playerId,
          displayName: fl.displayName,
          status: st,
          lastSeen: st === "OFFLINE" ? (Number(fl.lastSeen) || Number(fl.updatedAt) || 0) : null,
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
    const backupFile = `${stateFile}.bak`;
    const candidates = [stateFile, backupFile];
    for (const filePath of candidates) {
      try {
        if (!isPathInside(dataDir, filePath) || !fs.existsSync(filePath)) continue;
        const raw = JSON.parse(fs.readFileSync(filePath, "utf8"));
        if (raw.uidAliases && typeof raw.uidAliases === "object") {
          for (const [aliasUid, targetUid] of Object.entries(raw.uidAliases)) {
            const cAlias = sanitizeUid(aliasUid);
            const cTarget = sanitizeUid(targetUid);
            if (cAlias && cTarget && cAlias !== cTarget) {
              uidAliasIndex.set(cAlias, cTarget);
            }
          }
        }
        for (const [uid, data] of Object.entries(raw.ledgers || {})) {
          const cleanUid = sanitizeUid(uid);
          if (!cleanUid) continue;
          const fc = sanitizeText(data.friendCode, makeCode(6), 8);
          friendCodeIndex.set(fc, cleanUid);
          const fbId = sanitizeText(data.facebookId || "", "", 64);
          if (fbId) facebookIndex.set(fbId, cleanUid);
          const apId = sanitizeText(data.appleId || "", "", 128);
          if (apId) appleIndex.set(apId, cleanUid);
          const pid = sanitizeText(data.playerId, generateStablePlayerId(cleanUid), 24);
          playerIdIndex.set(pid, cleanUid);
          ledgers.set(cleanUid, {
            uid: cleanUid,
            playerId: pid,
            displayName: sanitizeText(data.displayName, "Survivor", 40),
            photoUrl: sanitizePhotoUrl(data.photoUrl),
            facebookId: fbId,
            appleId: apId,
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
            ownedEquipment: new Set(
              Array.isArray(data.ownedEquipment)
                ? data.ownedEquipment.filter((e) => EQUIPMENT_PRICES[e] !== undefined)
                : []
            ),
            equippedHelmet: EQUIPMENT_PRICES[data.equippedHelmet]?.slot === "HELMET" ? data.equippedHelmet : "",
            equippedArmor: EQUIPMENT_PRICES[data.equippedArmor]?.slot === "ARMOR" ? data.equippedArmor : "",
            equippedUtility: EQUIPMENT_PRICES[data.equippedUtility]?.slot === "UTILITY" ? data.equippedUtility : "",
            equippedWeapon: WEAPON_PRICES[data.equippedWeapon] !== undefined ? data.equippedWeapon : "RED9",
            primaryWeaponSlot: WEAPON_PRICES[data.primaryWeaponSlot] !== undefined ? data.primaryWeaponSlot : (WEAPON_PRICES[data.equippedWeapon] !== undefined ? data.equippedWeapon : "RED9"),
            secondaryWeaponSlot: WEAPON_PRICES[data.secondaryWeaponSlot] !== undefined ? data.secondaryWeaponSlot : "",
            activeSlot: data.activeSlot === 2 ? 2 : 1,
            weaponBagOrder: Array.isArray(data.weaponBagOrder)
              ? data.weaponBagOrder.filter((w) => WEAPON_PRICES[w] !== undefined)
              : [],
            loadoutModifiedAt: Math.max(0, Number(data.loadoutModifiedAt) || 0),
            upgrades: data.upgrades && typeof data.upgrades === "object" ? data.upgrades : { RED9: { DAMAGE: 1, FIRE_RATE: 1, MAG_SIZE: 1, RELOAD_SPEED: 1 } },
            clearedStages: new Set(Array.isArray(data.clearedStages) ? data.clearedStages : []),
            backpackTier: clamp(data.backpackTier || 1, 1, 6),
            medkits: Math.max(0, Number(data.medkits ?? 3) || 0),
            grenades: Math.max(0, Number(data.grenades ?? 2) || 0),
            foodRations: Math.max(0, Number(data.foodRations ?? 3) || 0),
            waterBottles: Math.max(0, Number(data.waterBottles ?? 3) || 0),
            ammoReserve: data.ammoReserve && typeof data.ammoReserve === "object" ? data.ammoReserve : { RED9: 84 },
            scrap: Math.max(0, Number(data.scrap ?? 8) || 0),
            gunpowder: Math.max(0, Number(data.gunpowder ?? 6) || 0),
            herbs: Math.max(0, Number(data.herbs ?? 5) || 0),
            electronics: Math.max(0, Number(data.electronics ?? 3) || 0),
            rareParts: Math.max(0, Number(data.rareParts ?? 0) || 0),
            treasures: data.treasures && typeof data.treasures === "object" ? data.treasures : {},
            dailyStreak: Math.max(0, Number(data.dailyStreak) || 0),
            lastDailyClaimDay: Math.max(0, Number(data.lastDailyClaimDay) || 0),
            tutorialStep: clamp(Number(data.tutorialStep) || 0, 0, 20),
            tutorialCompleted: Boolean(data.tutorialCompleted),
            tutorialSkipped: Boolean(data.tutorialSkipped),
            tutorialRewardClaimed: Boolean(data.tutorialRewardClaimed),
            ageGroup: VALID_AGE_GROUPS.has(data.ageGroup) ? data.ageGroup : "",
            profileCompleted: Boolean(data.profileCompleted),
            saveVersion: Math.max(CURRENT_SAVE_VERSION, Number(data.saveVersion) || CURRENT_SAVE_VERSION),
            operationLog: Array.isArray(data.operationLog) ? data.operationLog.slice(-MAX_OPERATION_LOG) : [],
            processedTxIds: Array.isArray(data.processedTxIds) ? data.processedTxIds.slice(-MAX_PROCESSED_TX_IDS) : [],
            inventoryVersion: Math.max(1, Number(data.inventoryVersion) || 1),
            lastSeen: Number(data.lastSeen) || Number(data.updatedAt) || Date.now(),
            updatedAt: Number(data.updatedAt) || Date.now(),
          });
        }
        return; // Loaded cleanly from primary or recovered from backup
      } catch (err) {
        console.warn(`Could not load state file ${filePath}:`, err.message);
      }
    }
  }

  let saveTimer = null;
  function saveNow() {
    if (!persistEnabled) return;
    if (saveTimer) {
      clearTimeout(saveTimer);
      saveTimer = null;
    }
    try {
      if (!isPathInside(dataDir, stateFile)) return;
      fs.mkdirSync(dataDir, { recursive: true });
      const out = {
        saveSchemaVersion: CURRENT_SAVE_VERSION,
        uidAliases: Object.fromEntries(uidAliasIndex.entries()),
        ledgers: {},
      };
      for (const [uid, l] of ledgers.entries()) {
        out.ledgers[uid] = {
          playerId: l.playerId,
          displayName: l.displayName,
          photoUrl: l.photoUrl,
          facebookId: l.facebookId,
          appleId: l.appleId || "",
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
          ownedEquipment: Array.from(l.ownedEquipment || []),
          equippedHelmet: l.equippedHelmet || "",
          equippedArmor: l.equippedArmor || "",
          equippedUtility: l.equippedUtility || "",
          equippedWeapon: l.equippedWeapon || "RED9",
          primaryWeaponSlot: l.primaryWeaponSlot || l.equippedWeapon || "RED9",
          secondaryWeaponSlot: l.secondaryWeaponSlot || "",
          activeSlot: l.activeSlot === 2 ? 2 : 1,
          weaponBagOrder: Array.isArray(l.weaponBagOrder) ? l.weaponBagOrder : Array.from(l.ownedWeapons),
          loadoutModifiedAt: Math.max(0, Number(l.loadoutModifiedAt) || 0),
          upgrades: l.upgrades,
          clearedStages: Array.from(l.clearedStages),
          backpackTier: clamp(l.backpackTier || 1, 1, 6),
          medkits: Math.max(0, Number(l.medkits) || 0),
          grenades: Math.max(0, Number(l.grenades) || 0),
          foodRations: Math.max(0, Number(l.foodRations ?? 3) || 0),
          waterBottles: Math.max(0, Number(l.waterBottles ?? 3) || 0),
          ammoReserve: l.ammoReserve || {},
          scrap: Math.max(0, Number(l.scrap) || 0),
          gunpowder: Math.max(0, Number(l.gunpowder) || 0),
          herbs: Math.max(0, Number(l.herbs) || 0),
          electronics: Math.max(0, Number(l.electronics) || 0),
          rareParts: Math.max(0, Number(l.rareParts) || 0),
          treasures: l.treasures || {},
          dailyStreak: Math.max(0, Number(l.dailyStreak) || 0),
          lastDailyClaimDay: Math.max(0, Number(l.lastDailyClaimDay) || 0),
          tutorialStep: clamp(Number(l.tutorialStep) || 0, 0, 20),
          tutorialCompleted: Boolean(l.tutorialCompleted),
          tutorialSkipped: Boolean(l.tutorialSkipped),
          tutorialRewardClaimed: Boolean(l.tutorialRewardClaimed),
          ageGroup: VALID_AGE_GROUPS.has(l.ageGroup) ? l.ageGroup : "",
          profileCompleted: Boolean(l.profileCompleted),
          saveVersion: Math.max(CURRENT_SAVE_VERSION, Number(l.saveVersion) || CURRENT_SAVE_VERSION),
          operationLog: Array.isArray(l.operationLog) ? l.operationLog.slice(-MAX_OPERATION_LOG) : [],
          processedTxIds: Array.isArray(l.processedTxIds) ? l.processedTxIds.slice(-MAX_PROCESSED_TX_IDS) : [],
          inventoryVersion: Math.max(1, Number(l.inventoryVersion) || 1),
          lastSeen: Number(l.lastSeen) || Number(l.updatedAt) || Date.now(),
          updatedAt: Number(l.updatedAt) || Date.now(),
        };
      }
      // Keep last-known-good backup before atomic replace
      const backupFile = `${stateFile}.bak`;
      if (fs.existsSync(stateFile) && isPathInside(dataDir, backupFile)) {
        try {
          fs.copyFileSync(stateFile, backupFile);
        } catch (_) {}
      }
      const tmp = `${stateFile}.tmp`;
      fs.writeFileSync(tmp, JSON.stringify(out, null, 2), "utf8");
      fs.renameSync(tmp, stateFile);
    } catch (err) {
      console.warn("Could not persist state file:", err.message);
    }
  }

  function scheduleSave() {
    if (!persistEnabled || saveTimer) return;
    saveTimer = setTimeout(() => {
      saveTimer = null;
      saveNow();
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

  function hashRoomPin(pin) {
    const clean = String(pin || "").trim();
    if (!clean) return "";
    return crypto.createHash("sha256").update(`zs3d_pin:${clean}`).digest("hex");
  }

  function verifyRoomPin(room, rawPin) {
    if (!room.accessCodeHash) return true;
    const candidate = hashRoomPin(rawPin);
    if (!candidate) return false;
    const a = Buffer.from(candidate);
    const b = Buffer.from(room.accessCodeHash);
    return a.length === b.length && crypto.timingSafeEqual(a, b);
  }

  function assignBalancedTeam(room) {
    if (!isTeamPvpFormat(room.pvpFormat)) return "A";
    let countA = 0;
    let countB = 0;
    for (const p of room.players.values()) {
      if (p.team === "B") countB++;
      else countA++;
    }
    return countB < countA ? "B" : "A";
  }

  function broadcastRoomsList() {
    const allPublic = Array.from(rooms.values())
      .filter((r) => r.isPublic !== false)
      .map(roomSummary);
    const payload = JSON.stringify({ type: "rooms_list_updated", rooms: allPublic });
    for (const sock of onlineSockets.values()) {
      if (sock && sock.readyState === 1) sock.send(payload);
    }
  }

  function roomSummary(room) {
    const maxP = room.maxPlayers || maxPlayersForRoom(room.mode, room.pvpFormat);
    const hostLedger = ledgers.get(room.hostUid);
    return {
      roomId: room.id,
      roomName: room.roomName || (room.mode === "PVP" ? `PVP ${room.pvpFormat}` : `Co-op Stage ${room.stage}`),
      hostUid: room.hostUid,
      hostName: (hostLedger && hostLedger.displayName) || room.hostName || "Survivor",
      inviteCode: room.inviteCode,
      region: room.region,
      mode: room.mode,
      pvpFormat: room.pvpFormat,
      stage: room.stage,
      status: room.status,
      isPublic: room.isPublic !== false,
      joinPolicy: room.joinPolicy === "INVITE_ONLY" ? "INVITE_ONLY" : "OPEN",
      hasPassword: Boolean(room.accessCodeHash),
      minPlayersToStart: room.minPlayersToStart || (room.mode === "PVP" ? 2 : 1),
      playerCount: room.players.size,
      maxPlayers: maxP,
      availableSlots: Math.max(0, maxP - room.players.size),
    };
  }

  function roomSnapshot(room) {
    return {
      type: "room_snapshot",
      ...roomSummary(room),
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
      broadcastRoomsList();
      return;
    }
    if (room.hostUid === uid) {
      room.hostUid = room.players.keys().next().value;
    }
    broadcast(room, { type: "player_left", uid, hostUid: room.hostUid });
    broadcastRoomsList();
  }

  function createRoom({
    roomId,
    roomName,
    region,
    mode,
    pvpFormat,
    stage,
    hostUid,
    isPublic = true,
    joinPolicy = "OPEN",
    password = "",
    minPlayersToStart,
  }) {
    const id = sanitizeText(roomId || `room_${crypto.randomBytes(4).toString("hex")}`, "room_default", 64);
    let inviteCode = makeCode(6);
    while (inviteIndex.has(inviteCode)) inviteCode = makeCode(6);
    const reg = REGIONS.includes(region) ? region : REGIONS[0];
    const normalizedMode = mode === "PVP" ? "PVP" : "COOP";
    const normalizedFormat = normalizedMode === "PVP" ? normalizePvpFormat(pvpFormat) : "SOLO";
    const maxP = maxPlayersForRoom(normalizedMode, normalizedFormat);
    const defaultMin = normalizedMode === "PVP" ? 2 : 1;
    const minP = clamp(minPlayersToStart ?? defaultMin, 1, maxP);
    const hostLedger = ledgers.get(hostUid);
    const cleanName = sanitizeText(
      roomName,
      normalizedMode === "PVP" ? `PVP ${normalizedFormat}` : `Co-op Stage ${clamp(parseInt(stage || "1", 10), 1, MAX_STAGE)}`,
      36
    );
    const room = {
      id,
      roomName: cleanName,
      hostName: (hostLedger && hostLedger.displayName) || "Survivor",
      inviteCode,
      region: reg,
      mode: normalizedMode,
      pvpFormat: normalizedFormat,
      maxPlayers: maxP,
      minPlayersToStart: minP,
      isPublic: Boolean(isPublic),
      joinPolicy: joinPolicy === "INVITE_ONLY" ? "INVITE_ONLY" : "OPEN",
      accessCodeHash: password ? hashRoomPin(sanitizeText(password, "", 16)) : "",
      invitedUids: new Set(),
      stage: clamp(parseInt(stage || "1", 10), 1, MAX_STAGE),
      status: "WAITING",
      hostUid,
      players: new Map(),
      zombies: [],
      createdAt: Date.now(),
    };
    rooms.set(id, room);
    inviteIndex.set(inviteCode, id);
    broadcastRoomsList();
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
      const qs = new URL(req.url || "/", "http://localhost").searchParams;
      const modeFilter = (qs.get("mode") || "").toUpperCase();
      const fmtFilter = (qs.get("format") || "").toUpperCase();
      const searchQ = (qs.get("q") || "").trim().toLowerCase();
      const list = Array.from(rooms.values())
        .filter((r) => r.isPublic !== false)
        .filter((r) => !modeFilter || modeFilter === "ALL" || r.mode === modeFilter)
        .filter((r) => !fmtFilter || fmtFilter === "ALL" || r.pvpFormat === fmtFilter)
        .filter((r) => !searchQ || String(r.roomName || "").toLowerCase().includes(searchQ) || String(r.hostName || "").toLowerCase().includes(searchQ))
        .map(roomSummary);
      res.writeHead(200);
      res.end(JSON.stringify({ rooms: list }));
      return;
    }
    if (urlPath === "/api/ai-voice" && req.method === "POST") {
      const geminiKey = (process.env.GEMINI_API_KEY || "").trim();
      const openaiKey = (process.env.OPENAI_API_KEY || "").trim();
      if (!geminiKey && !openaiKey) {
        res.writeHead(503);
        res.end(JSON.stringify({
          ok: false,
          code: "AI_VOICE_NOT_CONFIGURED",
          message: "Set GEMINI_API_KEY or OPENAI_API_KEY in server environment variables. Client should fall back to offline AI Guide.",
        }));
        return;
      }
      let rawBody = "";
      req.on("data", (chunk) => {
        if (rawBody.length < 16384) rawBody += chunk.toString("utf8");
      });
      req.on("end", async () => {
        try {
          const parsed = JSON.parse(rawBody || "{}");
          const prompt = sanitizeText(parsed.query || "", "", 500);
          const lang = ["AR", "FR", "EN"].includes(String(parsed.lang || "").toUpperCase()) ? String(parsed.lang).toUpperCase() : "AR";
          if (!prompt) {
            res.writeHead(400);
            res.end(JSON.stringify({ ok: false, code: "EMPTY_QUERY" }));
            return;
          }
          const sys = lang === "AR"
            ? "أنت المرشد الذكي للعبة Zombie Survival 3D. أجب بإيجاز ووضوح باللغة العربية فقط."
            : (lang === "FR"
              ? "Tu es le guide vocal IA de Zombie Survival 3D. Réponds de manière brève et claire en français."
              : "You are the tactical voice AI guide for Zombie Survival 3D. Reply briefly and clearly in English.");
          let reply = "";
          let apiRes = null;
          if (geminiKey) {
            apiRes = await fetchFn(
              `https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent?key=${encodeURIComponent(geminiKey)}`,
              {
                method: "POST",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify({
                  contents: [{ role: "user", parts: [{ text: `${sys}\n\nContext: ${JSON.stringify(parsed.context || {})}\nPlayer: ${prompt}` }] }],
                }),
              }
            );
            if (!apiRes || !apiRes.ok) {
              res.writeHead(502);
              res.end(JSON.stringify({ ok: false, code: "AI_UPSTREAM_ERROR" }));
              return;
            }
            const json = await apiRes.json();
            reply = json?.candidates?.[0]?.content?.parts?.[0]?.text || "";
          } else {
            apiRes = await fetchFn("https://api.openai.com/v1/chat/completions", {
              method: "POST",
              headers: {
                "Content-Type": "application/json",
                Authorization: `Bearer ${openaiKey}`,
              },
              body: JSON.stringify({
                model: process.env.OPENAI_MODEL || "gpt-4o-mini",
                messages: [
                  { role: "system", content: sys },
                  { role: "user", content: `Context: ${JSON.stringify(parsed.context || {})}\nPlayer: ${prompt}` },
                ],
                max_tokens: 220,
              }),
            });
            if (!apiRes || !apiRes.ok) {
              res.writeHead(502);
              res.end(JSON.stringify({ ok: false, code: "AI_UPSTREAM_ERROR" }));
              return;
            }
            const json = await apiRes.json();
            reply = json?.choices?.[0]?.message?.content || "";
          }
          res.writeHead(200);
          res.end(JSON.stringify({ ok: true, lang, reply: sanitizeText(reply, "", 600), source: "ONLINE_AI" }));
        } catch {
          res.writeHead(500);
          res.end(JSON.stringify({ ok: false, code: "AI_PROXY_FAILED" }));
        }
      });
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
    if (urlPath === "/auth/apple/status") {
      const configured = Boolean(String(appleClientId || "").trim());
      res.writeHead(200);
      res.end(JSON.stringify({
        ok: true,
        configured,
        errorCode: configured ? null : "APPLE_NOT_CONFIGURED",
        requiredEnvVars: ["APPLE_CLIENT_ID"],
        requiresPaidDeveloperAccount: true,
        androidPackage: "com.aistudio.zombiesurvival3d.kqzmpw",
        firebaseProjectId: "gen-lang-client-0983327498",
        firebaseOAuthRedirectUri: "https://gen-lang-client-0983327498.firebaseapp.com/__/auth/handler",
        freeAlternative: "Google Sign-In, Email/Password, Guest Mode, and 8-char Link Code",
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
        appleLinked: Boolean(ledger.appleId),
        authProviders: Array.from(ledger.authProviders),
        sessionToken: token,
        friendCode: ledger.friendCode,
        friends: friendsPayload.friendUids,
        friendsList: friendsPayload.friends,
        incomingRequests: friendsPayload.incomingRequests,
        outgoingRequests: friendsPayload.outgoingRequests,
        regions: REGIONS,
        ...inventoryPayload(ledger),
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
        let rawUid = null;
        if (msg.sessionToken) {
          rawUid = verifySessionToken(msg.sessionToken);
        }
        if (!rawUid) {
          rawUid = sanitizeUid(msg.uid);
        }
        const uid = resolveCanonicalUid(rawUid);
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
        const uid = resolveCanonicalUid(existingUid || sanitizeUid(`fb_${verified.facebookId}`));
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

      if (msg.type === "auth_apple") {
        const verified = await verifyAppleToken(msg.idToken, appleClientId, fetchFn);
        if (!verified.ok) {
          send(ws, { type: "auth_error", code: verified.code, message: verified.message });
          return;
        }
        const existingUid = appleIndex.get(verified.appleId);
        const uid = resolveCanonicalUid(existingUid || makeAppleUid(verified.appleId));
        const isNewAccount = !existingUid && !ledgers.has(uid);
        sessionUid = uid;
        const ledger = ensureLedger(uid);
        ledger.appleId = verified.appleId;
        appleIndex.set(verified.appleId, uid);
        ledger.authProviders.add("apple.com");
        if (isNewAccount && typeof msg.displayName === "string" && msg.displayName.trim()) {
          ledger.displayName = sanitizeText(msg.displayName, ledger.displayName, 40);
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
        const rawBound = facebookIndex.get(verified.facebookId);
        const boundUid = rawBound ? resolveCanonicalUid(rawBound) : null;
        if (boundUid && boundUid !== sessionUid) {
          send(ws, {
            type: "tx_rejected",
            code: "FB_ALREADY_LINKED",
            reason: "This Facebook account is already linked to another player.",
          });
          return;
        }
        if (ledger.facebookId && ledger.facebookId !== verified.facebookId) {
          send(ws, {
            type: "tx_rejected",
            code: "DIFFERENT_FACEBOOK_ALREADY_BOUND",
            reason: "Your player account is already linked to a different Facebook profile.",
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
          appleLinked: Boolean(ledger.appleId),
          photoUrl: ledger.photoUrl,
          authProviders: Array.from(ledger.authProviders),
        });
        return;
      }

      if (msg.type === "link_apple") {
        const verified = await verifyAppleToken(msg.idToken, appleClientId, fetchFn);
        if (!verified.ok) {
          send(ws, { type: "tx_rejected", code: verified.code, reason: verified.message });
          return;
        }
        const rawBound = appleIndex.get(verified.appleId);
        const boundUid = rawBound ? resolveCanonicalUid(rawBound) : null;
        if (boundUid && boundUid !== sessionUid) {
          send(ws, {
            type: "tx_rejected",
            code: "APPLE_ALREADY_LINKED",
            reason: "This Apple account is already linked to another player.",
          });
          return;
        }
        if (ledger.appleId && ledger.appleId !== verified.appleId) {
          send(ws, {
            type: "tx_rejected",
            code: "DIFFERENT_APPLE_ALREADY_BOUND",
            reason: "Your player account is already linked to a different Apple ID.",
          });
          return;
        }
        ledger.appleId = verified.appleId;
        appleIndex.set(verified.appleId, sessionUid);
        ledger.authProviders.add("apple.com");
        scheduleSave();
        send(ws, {
          type: "account_linked",
          provider: "apple.com",
          playerId: ledger.playerId,
          facebookId: ledger.facebookId,
          appleLinked: true,
          photoUrl: ledger.photoUrl,
          authProviders: Array.from(ledger.authProviders),
        });
        return;
      }

      if (msg.type === "create_link_code") {
        pruneExpiredLinkCodes();
        // Invalidate any prior code generated by this player
        for (const [k, v] of linkCodes.entries()) {
          if (v.primaryUid === sessionUid) linkCodes.delete(k);
        }
        let code = generateSecureLinkCode();
        let hash = hashLinkCode(code);
        while (linkCodes.has(hash)) {
          code = generateSecureLinkCode();
          hash = hashLinkCode(code);
        }
        const expiresAt = Date.now() + linkCodeTtlMs;
        linkCodes.set(hash, { primaryUid: sessionUid, expiresAt });
        send(ws, {
          type: "link_code_created",
          code,
          expiresAt,
          playerId: ledger.playerId,
        });
        return;
      }

      if (msg.type === "redeem_link_code") {
        pruneExpiredLinkCodes();
        const rawCode = typeof msg.code === "string" ? msg.code.trim().toUpperCase().replace(/[^A-Z0-9]/g, "") : "";
        if (rawCode.length !== 8) {
          send(ws, {
            type: "link_code_error",
            code: "INVALID_LINK_CODE",
            message: "Link code must be 8 characters.",
          });
          return;
        }
        const candidateHashBuf = Buffer.from(hashLinkCode(rawCode), "hex");
        let matchedKey = null;
        let matchedEntry = null;
        for (const [storedHex, entry] of linkCodes.entries()) {
          const storedBuf = Buffer.from(storedHex, "hex");
          if (storedBuf.length === candidateHashBuf.length && crypto.timingSafeEqual(storedBuf, candidateHashBuf)) {
            matchedKey = storedHex;
            matchedEntry = entry;
            break;
          }
        }
        if (!matchedKey || !matchedEntry || matchedEntry.expiresAt <= Date.now()) {
          send(ws, {
            type: "link_code_error",
            code: "LINK_CODE_EXPIRED_OR_NOT_FOUND",
            message: "Link code is invalid, already used, or expired.",
          });
          return;
        }
        const primaryUid = resolveCanonicalUid(matchedEntry.primaryUid);
        if (!primaryUid || primaryUid === sessionUid) {
          send(ws, {
            type: "link_code_error",
            code: "LINK_SELF_NOT_ALLOWED",
            message: "Cannot link an account to itself.",
          });
          return;
        }
        // Consume immediately (single-use atomic guard)
        linkCodes.delete(matchedKey);
        const primary = ensureLedger(primaryUid);
        const secondary = ensureLedger(sessionUid);
        mergeLedgersForLink(primary, secondary);
        sessionUid = primary.uid;
        scheduleSave();
        sendAuthOk(ws, primary, { linkedFromCode: true });
        send(ws, {
          type: "account_link_success",
          playerId: primary.playerId,
          authProviders: Array.from(primary.authProviders),
          ...inventoryPayload(primary),
        });
        return;
      }

      if (msg.type === "list_rooms") {
        const regionFilter = REGIONS.includes(msg.region) ? msg.region : null;
        const modeFilter = typeof msg.mode === "string" && msg.mode.toUpperCase() !== "ALL" ? msg.mode.toUpperCase() : null;
        const fmtFilter = typeof msg.pvpFormat === "string" && msg.pvpFormat.toUpperCase() !== "ALL" ? normalizePvpFormat(msg.pvpFormat) : null;
        const searchQ = sanitizeText(msg.query || "", "", 32).toLowerCase();
        const list = Array.from(rooms.values())
          .filter((r) => r.isPublic !== false || r.hostUid === sessionUid || r.players.has(sessionUid) || (r.invitedUids && r.invitedUids.has(sessionUid)))
          .filter((r) => !regionFilter || r.region === regionFilter)
          .filter((r) => !modeFilter || r.mode === modeFilter)
          .filter((r) => !fmtFilter || (r.mode === "PVP" && r.pvpFormat === fmtFilter))
          .filter((r) => !searchQ || String(r.roomName || "").toLowerCase().includes(searchQ) || String(r.hostName || "").toLowerCase().includes(searchQ))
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

      if (msg.type === "search_players") {
        const rawQuery = sanitizeText(msg.query || "", "", 32).trim();
        const qLower = rawQuery.toLowerCase();
        const qUpper = rawQuery.toUpperCase();
        if (qLower.length < 2) {
          send(ws, { type: "search_players_result", query: rawQuery, results: [] });
          return;
        }
        const results = [];
        for (const [candidateUid, cl] of ledgers.entries()) {
          if (candidateUid === sessionUid) continue;
          const pidUpper = String(cl.playerId || "").toUpperCase();
          const nameLower = String(cl.displayName || "").toLowerCase();
          const matchesId = pidUpper === qUpper || pidUpper.includes(qUpper);
          const matchesName = nameLower.includes(qLower);
          if (!matchesId && !matchesName) continue;
          const st = presenceStatusFor(candidateUid);
          // Privacy rule: strictly exclude ageGroup and auth credentials from public search results
          results.push({
            uid: cl.uid,
            playerId: cl.playerId,
            displayName: cl.displayName,
            status: st,
            lastSeen: st === "OFFLINE" ? (Number(cl.lastSeen) || Number(cl.updatedAt) || 0) : null,
            selectedCharacter: cl.selectedCharacter || "FARES_TACTICAL",
            level: Math.max(1, Math.min(400, Number(cl.highestStage) || 1)),
            isFriend: ledger.friends.has(candidateUid),
            requestSent: ledger.outgoingRequests.has(candidateUid),
            requestReceived: ledger.incomingRequests.has(candidateUid),
          });
          if (results.length >= 12) break;
        }
        results.sort((a, b) => {
          const aExact = a.playerId.toUpperCase() === qUpper || a.displayName.toLowerCase() === qLower ? 0 : 1;
          const bExact = b.playerId.toUpperCase() === qUpper || b.displayName.toLowerCase() === qLower ? 0 : 1;
          if (aExact !== bExact) return aExact - bExact;
          if ((a.status === "ONLINE") !== (b.status === "ONLINE")) return a.status === "ONLINE" ? -1 : 1;
          return a.displayName.localeCompare(b.displayName);
        });
        send(ws, { type: "search_players_result", query: rawQuery, results });
        return;
      }

      if (msg.type === "send_friend_request") {
        const rawInput = sanitizeText(msg.targetPlayerId || msg.playerId || msg.displayName || "", "", 32).trim();
        const pid = rawInput.toUpperCase();
        let targetUid = playerIdIndex.get(pid) || friendCodeIndex.get(pid);
        if (!targetUid && rawInput.length >= 2) {
          const lower = rawInput.toLowerCase();
          const nameMatches = [];
          for (const [cUid, cl] of ledgers.entries()) {
            if (cUid !== sessionUid && String(cl.displayName || "").toLowerCase() === lower) {
              nameMatches.push(cUid);
            }
          }
          if (nameMatches.length === 1) {
            targetUid = nameMatches[0];
          } else if (nameMatches.length > 1) {
            send(ws, { type: "tx_rejected", code: "AMBIGUOUS_NAME", reason: "Multiple players share this name; use Player ID or Search" });
            return;
          }
        }
        if (!targetUid) {
          send(ws, { type: "tx_rejected", code: "PLAYER_NOT_FOUND", reason: "No player found with that Player ID or name" });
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
        if (room.invitedUids) room.invitedUids.add(targetUid);
        const inviteId = `inv_${crypto.randomBytes(4).toString("hex")}`;
        const invite = {
          inviteId,
          fromUid: sessionUid,
          fromPlayerId: ledger.playerId,
          fromName: ledger.displayName,
          toUid: targetUid,
          roomId: room.id,
          roomName: room.roomName || room.id,
          inviteCode: room.inviteCode,
          mode: room.mode,
          pvpFormat: room.pvpFormat,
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
          secondaryWeaponSlot: ledger.secondaryWeaponSlot || "",
          teamIndex: idx,
          team: assignBalancedTeam(room),
          x: 0, y: 0, z: 0, yaw: 0, hp: 100, score: 0, animState: "IDLE", connected: true, lastMoveAt: now, ws,
        });
        broadcast(room, roomSnapshot(room));
        broadcastRoomsList();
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

      if (msg.type === "restore_inventory") {
        send(ws, { type: "inventory_restored", ...inventoryPayload(ledger) });
        return;
      }

      if (msg.type === "update_profile") {
        const cleanName = sanitizeText(msg.displayName, "", 40);
        if (cleanName) ledger.displayName = cleanName;
        if (VALID_AGE_GROUPS.has(msg.ageGroup)) ledger.ageGroup = msg.ageGroup;
        if (VALID_CHARACTERS.has(msg.selectedCharacter)) ledger.selectedCharacter = msg.selectedCharacter;
        ledger.profileCompleted = true;
        appendOpLog(ledger, `PROFILE_SETUP:${ledger.displayName}`);
        ledger.inventoryVersion = (ledger.inventoryVersion || 1) + 1;
        ledger.updatedAt = Date.now();
        saveNow();
        send(ws, { type: "tx_ok", action: "update_profile", ...inventoryPayload(ledger) });
        return;
      }

      if (msg.type === "sync_inventory") {
        // Safe non-destructive union merge so unsynced legitimate local items are preserved on reconnect
        if (Array.isArray(msg.ownedWeapons)) {
          for (const w of msg.ownedWeapons.slice(0, 55)) {
            if (WEAPON_PRICES[w] !== undefined) {
              ledger.ownedWeapons.add(w);
              if (!ledger.upgrades[w]) {
                ledger.upgrades[w] = { DAMAGE: 1, FIRE_RATE: 1, MAG_SIZE: 1, RELOAD_SPEED: 1 };
              }
            }
          }
        }
        if (Array.isArray(msg.ownedEquipment)) {
          for (const e of msg.ownedEquipment.slice(0, 40)) {
            if (EQUIPMENT_PRICES[e] !== undefined) ledger.ownedEquipment.add(e);
          }
        }
        if (msg.upgrades && typeof msg.upgrades === "object") {
          for (const [w, stats] of Object.entries(msg.upgrades)) {
            if (WEAPON_PRICES[w] === undefined || !stats || typeof stats !== "object") continue;
            if (!ledger.upgrades[w]) {
              ledger.upgrades[w] = { DAMAGE: 1, FIRE_RATE: 1, MAG_SIZE: 1, RELOAD_SPEED: 1 };
            }
            for (const st of VALID_STATS) {
              const incomingLvl = clamp(parseInt(stats[st] || "1", 10), 1, 8);
              const curLvl = clamp(parseInt(ledger.upgrades[w][st] || "1", 10), 1, 8);
              ledger.upgrades[w][st] = Math.max(curLvl, incomingLvl);
            }
          }
        }
        if (Array.isArray(msg.clearedStages)) {
          for (const st of msg.clearedStages.slice(0, MAX_STAGE)) {
            const n = parseInt(st, 10);
            if (n >= 1 && n <= MAX_STAGE) ledger.clearedStages.add(n);
          }
        }
        if (Number.isFinite(Number(msg.highestStage))) {
          ledger.highestStage = Math.max(ledger.highestStage, clamp(parseInt(msg.highestStage, 10), 1, MAX_STAGE));
        }
        if (Number.isFinite(Number(msg.backpackTier))) {
          ledger.backpackTier = Math.max(ledger.backpackTier, clamp(parseInt(msg.backpackTier, 10), 1, 6));
        }
        if (Number.isFinite(Number(msg.lastDailyClaimDay))) {
          const incomingDay = Math.max(0, parseInt(msg.lastDailyClaimDay, 10));
          const serverToday = Math.floor(Date.now() / 86_400_000);
          if (incomingDay <= serverToday && incomingDay > ledger.lastDailyClaimDay) {
            ledger.lastDailyClaimDay = incomingDay;
            if (Number.isFinite(Number(msg.dailyStreak))) {
              ledger.dailyStreak = Math.max(ledger.dailyStreak, clamp(parseInt(msg.dailyStreak, 10), 0, 3650));
            }
          }
        }
        const incomingLoadoutTs = Math.max(0, Number(msg.loadoutModifiedAt) || 0);
        const allowLoadoutUpdate = incomingLoadoutTs >= (Number(ledger.loadoutModifiedAt) || 0);
        if (allowLoadoutUpdate) {
          if (WEAPON_PRICES[msg.equippedWeapon] !== undefined && ledger.ownedWeapons.has(msg.equippedWeapon)) {
            ledger.equippedWeapon = msg.equippedWeapon;
          }
          if (WEAPON_PRICES[msg.primaryWeaponSlot] !== undefined && ledger.ownedWeapons.has(msg.primaryWeaponSlot)) {
            ledger.primaryWeaponSlot = msg.primaryWeaponSlot;
          }
          if (msg.secondaryWeaponSlot === "" || (WEAPON_PRICES[msg.secondaryWeaponSlot] !== undefined && ledger.ownedWeapons.has(msg.secondaryWeaponSlot))) {
            ledger.secondaryWeaponSlot = msg.secondaryWeaponSlot === ledger.primaryWeaponSlot ? "" : (msg.secondaryWeaponSlot || "");
          }
          if (msg.activeSlot === 1 || msg.activeSlot === 2) {
            ledger.activeSlot = msg.activeSlot === 2 && ledger.secondaryWeaponSlot ? 2 : 1;
          }
          if (Array.isArray(msg.weaponBagOrder)) {
            const seen = new Set();
            const clean = [];
            for (const w of msg.weaponBagOrder) {
              if (ledger.ownedWeapons.has(w) && !seen.has(w)) {
                seen.add(w);
                clean.push(w);
              }
            }
            for (const w of ledger.ownedWeapons) {
              if (!seen.has(w)) clean.push(w);
            }
            ledger.weaponBagOrder = clean;
          }
          if (incomingLoadoutTs > 0) ledger.loadoutModifiedAt = incomingLoadoutTs;
        }
        if (EQUIPMENT_PRICES[msg.equippedHelmet]?.slot === "HELMET" && ledger.ownedEquipment.has(msg.equippedHelmet)) {
          ledger.equippedHelmet = msg.equippedHelmet;
        }
        if (EQUIPMENT_PRICES[msg.equippedArmor]?.slot === "ARMOR" && ledger.ownedEquipment.has(msg.equippedArmor)) {
          ledger.equippedArmor = msg.equippedArmor;
        }
        if (EQUIPMENT_PRICES[msg.equippedUtility]?.slot === "UTILITY" && ledger.ownedEquipment.has(msg.equippedUtility)) {
          ledger.equippedUtility = msg.equippedUtility;
        }
        if (typeof msg.displayName === "string" && msg.displayName.trim() && msg.displayName.trim() !== "Survivor") {
          ledger.displayName = sanitizeText(msg.displayName, ledger.displayName, 40);
        }
        if (VALID_AGE_GROUPS.has(msg.ageGroup) && msg.ageGroup) {
          ledger.ageGroup = msg.ageGroup;
        }
        if (msg.profileCompleted === true) {
          ledger.profileCompleted = true;
        }
        if (VALID_CHARACTERS.has(msg.selectedCharacter)) {
          ledger.selectedCharacter = msg.selectedCharacter;
        }
        if (Array.isArray(msg.operationLog)) {
          const mergedLog = Array.from(new Set([...(ledger.operationLog || []), ...msg.operationLog.map((x) => sanitizeText(x, "", 140)).filter(Boolean)]));
          ledger.operationLog = mergedLog.slice(-MAX_OPERATION_LOG);
        }
        if (msg.initialSeed === true && (ledger.inventoryVersion || 1) === 1) {
          // First-time sync from a brand-new cloud profile seeds balance safely
          if (Number.isFinite(Number(msg.cash))) ledger.cash = clamp(Math.round(Number(msg.cash)), 0, 99999999);
          if (Number.isFinite(Number(msg.gems))) ledger.gems = clamp(Math.round(Number(msg.gems)), 0, 9999999);
          if (Number.isFinite(Number(msg.medkits))) ledger.medkits = clamp(Math.round(Number(msg.medkits)), 0, 500);
          if (Number.isFinite(Number(msg.grenades))) ledger.grenades = clamp(Math.round(Number(msg.grenades)), 0, 500);
          if (Number.isFinite(Number(msg.foodRations))) ledger.foodRations = clamp(Math.round(Number(msg.foodRations)), 0, 500);
          if (Number.isFinite(Number(msg.waterBottles))) ledger.waterBottles = clamp(Math.round(Number(msg.waterBottles)), 0, 500);
          if (Number.isFinite(Number(msg.scrap))) ledger.scrap = clamp(Math.round(Number(msg.scrap)), 0, 9999);
          if (Number.isFinite(Number(msg.gunpowder))) ledger.gunpowder = clamp(Math.round(Number(msg.gunpowder)), 0, 9999);
          if (Number.isFinite(Number(msg.herbs))) ledger.herbs = clamp(Math.round(Number(msg.herbs)), 0, 9999);
          if (Number.isFinite(Number(msg.electronics))) ledger.electronics = clamp(Math.round(Number(msg.electronics)), 0, 9999);
          if (Number.isFinite(Number(msg.rareParts))) ledger.rareParts = clamp(Math.round(Number(msg.rareParts)), 0, 9999);
          if (msg.ammoReserve && typeof msg.ammoReserve === "object") {
            for (const [w, amt] of Object.entries(msg.ammoReserve)) {
              if (WEAPON_PRICES[w] !== undefined) ledger.ammoReserve[w] = clamp(Math.round(Number(amt)), 0, 9999);
            }
          }
          if (msg.treasures && typeof msg.treasures === "object") {
            for (const [k, amt] of Object.entries(msg.treasures)) {
              ledger.treasures[sanitizeText(k, "ITEM", 32)] = clamp(Math.round(Number(amt)), 0, 999);
            }
          }
        }
        ledger.inventoryVersion = (ledger.inventoryVersion || 1) + 1;
        ledger.updatedAt = Date.now();
        saveNow();
        send(ws, { type: "inventory_restored", ...inventoryPayload(ledger) });
        return;
      }

      if (msg.type === "buy_weapon") {
        const txId = sanitizeTxId(msg.txId);
        if (hasProcessedTx(ledger, txId)) {
          send(ws, { type: "tx_ok", txId, duplicate: true, action: "buy_weapon", ...inventoryPayload(ledger) });
          return;
        }
        const basePrice = WEAPON_PRICES[msg.weaponId];
        if (basePrice === undefined) {
          send(ws, { type: "tx_rejected", txId, code: "INVALID_ITEM", reason: "Invalid weapon" });
          return;
        }
        if (ledger.ownedWeapons.has(msg.weaponId)) {
          send(ws, { type: "tx_ok", txId, duplicate: true, action: "buy_weapon", ...inventoryPayload(ledger) });
          return;
        }
        const price = msg.specialOffer && msg.weaponId === SPECIAL_OFFER_WEAPON
          ? SPECIAL_OFFER_DISCOUNT_PRICE
          : basePrice;
        if (ledger.cash < price) {
          send(ws, { type: "tx_rejected", txId, code: "INSUFFICIENT_FUNDS", reason: "Insufficient funds" });
          return;
        }
        ledger.cash -= price;
        ledger.ownedWeapons.add(msg.weaponId);
        if (!Array.isArray(ledger.weaponBagOrder)) ledger.weaponBagOrder = [];
        if (!ledger.weaponBagOrder.includes(msg.weaponId)) ledger.weaponBagOrder.push(msg.weaponId);
        if (!ledger.primaryWeaponSlot) ledger.primaryWeaponSlot = msg.weaponId;
        else if (!ledger.secondaryWeaponSlot && ledger.primaryWeaponSlot !== msg.weaponId) {
          ledger.secondaryWeaponSlot = msg.weaponId;
          ledger.activeSlot = 2;
        }
        ledger.equippedWeapon = msg.weaponId;
        if (!ledger.upgrades[msg.weaponId]) {
          ledger.upgrades[msg.weaponId] = { DAMAGE: 1, FIRE_RATE: 1, MAG_SIZE: 1, RELOAD_SPEED: 1 };
        }
        if (!Number.isFinite(Number(ledger.ammoReserve[msg.weaponId]))) {
          ledger.ammoReserve[msg.weaponId] = 60;
        }
        recordTxId(ledger, txId);
        saveNow();
        send(ws, { type: "tx_ok", txId, duplicate: false, action: "buy_weapon", itemId: msg.weaponId, ...inventoryPayload(ledger) });
        return;
      }

      if (msg.type === "equip_weapon") {
        const weaponId = sanitizeText(msg.weaponId, "", 32);
        if (!ledger.ownedWeapons.has(weaponId)) {
          send(ws, { type: "tx_rejected", code: "NOT_OWNED", reason: "Weapon not owned" });
          return;
        }
        const targetSlot = msg.slot === 2 ? 2 : 1;
        ledger.equippedWeapon = weaponId;
        ledger.activeSlot = targetSlot;
        if (targetSlot === 1) {
          const prevP = ledger.primaryWeaponSlot || weaponId;
          ledger.primaryWeaponSlot = weaponId;
          if (ledger.secondaryWeaponSlot === weaponId) {
            ledger.secondaryWeaponSlot = prevP !== weaponId ? prevP : "";
          }
        } else {
          if (ledger.primaryWeaponSlot === weaponId) {
            ledger.primaryWeaponSlot = ledger.secondaryWeaponSlot || weaponId;
          }
          ledger.secondaryWeaponSlot = ledger.primaryWeaponSlot === weaponId ? "" : weaponId;
        }
        const incomingTs = Math.max(0, Number(msg.loadoutModifiedAt) || 0);
        ledger.loadoutModifiedAt = Math.max(incomingTs, Date.now(), (ledger.loadoutModifiedAt || 0) + 1);
        ledger.inventoryVersion = (ledger.inventoryVersion || 1) + 1;
        ledger.updatedAt = Date.now();
        saveNow();
        send(ws, { type: "tx_ok", action: "equip_weapon", ...inventoryPayload(ledger) });
        return;
      }

      if (msg.type === "swap_weapon_slots") {
        const s1 = ledger.primaryWeaponSlot || ledger.equippedWeapon || "RED9";
        const s2 = ledger.secondaryWeaponSlot || "";
        if (s2 && ledger.ownedWeapons.has(s2)) {
          ledger.primaryWeaponSlot = s2;
          ledger.secondaryWeaponSlot = s1 !== s2 ? s1 : "";
          ledger.equippedWeapon = ledger.activeSlot === 2 ? (ledger.secondaryWeaponSlot || ledger.primaryWeaponSlot) : ledger.primaryWeaponSlot;
        }
        const incomingTs = Math.max(0, Number(msg.loadoutModifiedAt) || 0);
        ledger.loadoutModifiedAt = Math.max(incomingTs, Date.now(), (ledger.loadoutModifiedAt || 0) + 1);
        ledger.inventoryVersion = (ledger.inventoryVersion || 1) + 1;
        ledger.updatedAt = Date.now();
        saveNow();
        send(ws, { type: "tx_ok", action: "swap_weapon_slots", ...inventoryPayload(ledger) });
        return;
      }

      if (msg.type === "reorder_weapon_bag") {
        const seen = new Set();
        const clean = [];
        if (Array.isArray(msg.weaponBagOrder)) {
          for (const w of msg.weaponBagOrder) {
            const wid = sanitizeText(w, "", 32);
            if (ledger.ownedWeapons.has(wid) && !seen.has(wid)) {
              seen.add(wid);
              clean.push(wid);
            }
          }
        }
        for (const w of ledger.ownedWeapons) {
          if (!seen.has(w)) clean.push(w);
        }
        ledger.weaponBagOrder = clean;
        const incomingTs = Math.max(0, Number(msg.loadoutModifiedAt) || 0);
        ledger.loadoutModifiedAt = Math.max(incomingTs, Date.now(), (ledger.loadoutModifiedAt || 0) + 1);
        ledger.inventoryVersion = (ledger.inventoryVersion || 1) + 1;
        ledger.updatedAt = Date.now();
        saveNow();
        send(ws, { type: "tx_ok", action: "reorder_weapon_bag", ...inventoryPayload(ledger) });
        return;
      }

      if (msg.type === "upgrade_weapon") {
        const txId = sanitizeTxId(msg.txId);
        if (hasProcessedTx(ledger, txId)) {
          send(ws, { type: "tx_ok", txId, duplicate: true, action: "upgrade_weapon", ...inventoryPayload(ledger) });
          return;
        }
        if (!ledger.ownedWeapons.has(msg.weaponId) || !VALID_STATS.has(msg.stat)) {
          send(ws, { type: "tx_rejected", txId, code: "INVALID_ITEM", reason: "Invalid weapon or stat" });
          return;
        }
        if (!ledger.upgrades[msg.weaponId]) {
          ledger.upgrades[msg.weaponId] = { DAMAGE: 1, FIRE_RATE: 1, MAG_SIZE: 1, RELOAD_SPEED: 1 };
        }
        const cur = ledger.upgrades[msg.weaponId][msg.stat] || 1;
        if (cur >= 8) {
          send(ws, { type: "tx_rejected", txId, code: "MAX_LEVEL", reason: "Max level reached" });
          return;
        }
        const cost = Math.round((UPGRADE_BASE_COSTS[msg.weaponId] || 200) * Math.pow(1.48, cur - 1));
        if (ledger.cash < cost) {
          send(ws, { type: "tx_rejected", txId, code: "INSUFFICIENT_FUNDS", reason: "Insufficient cash" });
          return;
        }
        ledger.cash -= cost;
        ledger.upgrades[msg.weaponId][msg.stat] = cur + 1;
        recordTxId(ledger, txId);
        saveNow();
        send(ws, { type: "tx_ok", txId, duplicate: false, action: "upgrade_weapon", itemId: msg.weaponId, stat: msg.stat, ...inventoryPayload(ledger) });
        return;
      }

      if (msg.type === "buy_equipment") {
        const txId = sanitizeTxId(msg.txId);
        if (hasProcessedTx(ledger, txId)) {
          send(ws, { type: "tx_ok", txId, duplicate: true, action: "buy_equipment", ...inventoryPayload(ledger) });
          return;
        }
        const spec = EQUIPMENT_PRICES[msg.equipmentId];
        if (!spec) {
          send(ws, { type: "tx_rejected", txId, code: "INVALID_ITEM", reason: "Invalid equipment" });
          return;
        }
        if (ledger.ownedEquipment.has(msg.equipmentId)) {
          if (spec.slot === "HELMET") ledger.equippedHelmet = msg.equipmentId;
          if (spec.slot === "ARMOR") ledger.equippedArmor = msg.equipmentId;
          if (spec.slot === "UTILITY") ledger.equippedUtility = msg.equipmentId;
          saveNow();
          send(ws, { type: "tx_ok", txId, duplicate: true, action: "buy_equipment", itemId: msg.equipmentId, ...inventoryPayload(ledger) });
          return;
        }
        if (ledger.cash < spec.price) {
          send(ws, { type: "tx_rejected", txId, code: "INSUFFICIENT_FUNDS", reason: "Insufficient cash" });
          return;
        }
        ledger.cash -= spec.price;
        ledger.ownedEquipment.add(msg.equipmentId);
        if (spec.slot === "HELMET") ledger.equippedHelmet = msg.equipmentId;
        if (spec.slot === "ARMOR") ledger.equippedArmor = msg.equipmentId;
        if (spec.slot === "UTILITY") ledger.equippedUtility = msg.equipmentId;
        recordTxId(ledger, txId);
        saveNow();
        send(ws, { type: "tx_ok", txId, duplicate: false, action: "buy_equipment", itemId: msg.equipmentId, ...inventoryPayload(ledger) });
        return;
      }

      if (msg.type === "equip_equipment") {
        const eqId = sanitizeText(msg.equipmentId, "", 32);
        const spec = EQUIPMENT_PRICES[eqId];
        if (!spec || !ledger.ownedEquipment.has(eqId)) {
          send(ws, { type: "tx_rejected", code: "NOT_OWNED", reason: "Equipment not owned" });
          return;
        }
        if (spec.slot === "HELMET") ledger.equippedHelmet = eqId;
        if (spec.slot === "ARMOR") ledger.equippedArmor = eqId;
        if (spec.slot === "UTILITY") ledger.equippedUtility = eqId;
        ledger.inventoryVersion = (ledger.inventoryVersion || 1) + 1;
        ledger.updatedAt = Date.now();
        saveNow();
        send(ws, { type: "tx_ok", action: "equip_equipment", ...inventoryPayload(ledger) });
        return;
      }

      if (msg.type === "buy_backpack") {
        const txId = sanitizeTxId(msg.txId);
        if (hasProcessedTx(ledger, txId)) {
          send(ws, { type: "tx_ok", txId, duplicate: true, action: "buy_backpack", ...inventoryPayload(ledger) });
          return;
        }
        const tier = parseInt(msg.tier, 10);
        const price = BACKPACK_PRICES[tier];
        if (!Number.isInteger(tier) || price === undefined || tier <= 1) {
          send(ws, { type: "tx_rejected", txId, code: "INVALID_TIER", reason: "Invalid backpack tier" });
          return;
        }
        if (ledger.backpackTier >= tier) {
          send(ws, { type: "tx_ok", txId, duplicate: true, action: "buy_backpack", ...inventoryPayload(ledger) });
          return;
        }
        if (ledger.cash < price) {
          send(ws, { type: "tx_rejected", txId, code: "INSUFFICIENT_FUNDS", reason: "Insufficient cash" });
          return;
        }
        ledger.cash -= price;
        ledger.backpackTier = tier;
        recordTxId(ledger, txId);
        saveNow();
        send(ws, { type: "tx_ok", txId, duplicate: false, action: "buy_backpack", tier, ...inventoryPayload(ledger) });
        return;
      }

      if (msg.type === "buy_supply") {
        const txId = sanitizeTxId(msg.txId);
        if (hasProcessedTx(ledger, txId)) {
          send(ws, { type: "tx_ok", txId, duplicate: true, action: "buy_supply", ...inventoryPayload(ledger) });
          return;
        }
        const kind = msg.kind === "GRENADE" ? "GRENADE" : (msg.kind === "MEDKIT" ? "MEDKIT" : "");
        if (!kind) {
          send(ws, { type: "tx_rejected", txId, code: "INVALID_ITEM", reason: "Invalid supply kind" });
          return;
        }
        const price = kind === "GRENADE" ? GRENADE_PRICE : MEDKIT_PRICE;
        if (ledger.cash < price) {
          send(ws, { type: "tx_rejected", txId, code: "INSUFFICIENT_FUNDS", reason: "Insufficient cash" });
          return;
        }
        ledger.cash -= price;
        if (kind === "GRENADE") ledger.grenades += 1;
        else ledger.medkits += 1;
        recordTxId(ledger, txId);
        saveNow();
        send(ws, { type: "tx_ok", txId, duplicate: false, action: "buy_supply", kind, ...inventoryPayload(ledger) });
        return;
      }

      if (msg.type === "buy_ammo") {
        const txId = sanitizeTxId(msg.txId);
        if (hasProcessedTx(ledger, txId)) {
          send(ws, { type: "tx_ok", txId, duplicate: true, action: "buy_ammo", ...inventoryPayload(ledger) });
          return;
        }
        const weaponId = sanitizeText(msg.weaponId, "", 32);
        if (!ledger.ownedWeapons.has(weaponId)) {
          send(ws, { type: "tx_rejected", txId, code: "NOT_OWNED", reason: "Weapon not owned" });
          return;
        }
        if (ledger.cash < AMMO_BUNDLE_PRICE) {
          send(ws, { type: "tx_rejected", txId, code: "INSUFFICIENT_FUNDS", reason: "Insufficient cash" });
          return;
        }
        const add = weaponId === "BAZOOKA" ? 3 : 24;
        ledger.cash -= AMMO_BUNDLE_PRICE;
        ledger.ammoReserve[weaponId] = (Number(ledger.ammoReserve[weaponId]) || 0) + add;
        recordTxId(ledger, txId);
        saveNow();
        send(ws, { type: "tx_ok", txId, duplicate: false, action: "buy_ammo", weaponId, added: add, ...inventoryPayload(ledger) });
        return;
      }

      if (msg.type === "sell_gem") {
        const txId = sanitizeTxId(msg.txId);
        if (hasProcessedTx(ledger, txId)) {
          send(ws, { type: "tx_ok", txId, duplicate: true, action: "sell_gem", ...inventoryPayload(ledger) });
          return;
        }
        if (ledger.gems <= 0) {
          send(ws, { type: "tx_rejected", txId, code: "NO_GEMS", reason: "No gems to sell" });
          return;
        }
        ledger.gems -= 1;
        ledger.cash += GEM_SELL_PRICE;
        recordTxId(ledger, txId);
        saveNow();
        send(ws, { type: "tx_ok", txId, duplicate: false, action: "sell_gem", ...inventoryPayload(ledger) });
        return;
      }

      if (msg.type === "claim_daily_reward") {
        const txId = sanitizeTxId(msg.txId);
        if (hasProcessedTx(ledger, txId)) {
          send(ws, { type: "tx_ok", txId, duplicate: true, action: "claim_daily_reward", ...inventoryPayload(ledger) });
          return;
        }
        const today = Math.floor(Date.now() / 86_400_000);
        if (today <= (Number(ledger.lastDailyClaimDay) || 0)) {
          send(ws, {
            type: "tx_rejected",
            txId,
            code: "ALREADY_CLAIMED",
            reason: "Daily reward already claimed today",
          });
          return;
        }
        const prevDay = Number(ledger.lastDailyClaimDay) || 0;
        const streak = today === prevDay + 1 ? (Number(ledger.dailyStreak) || 0) + 1 : 1;
        const cashBonus = 150 + Math.min(streak, 7) * 40;
        const gemBonus = streak % 3 === 0 ? 3 : 1;
        ledger.cash = (Number(ledger.cash) || 0) + cashBonus;
        ledger.gems = (Number(ledger.gems) || 0) + gemBonus;
        ledger.scrap = (Number(ledger.scrap) || 0) + 2;
        ledger.dailyStreak = streak;
        ledger.lastDailyClaimDay = today;
        recordTxId(ledger, txId);
        saveNow();
        send(ws, {
          type: "tx_ok",
          txId,
          duplicate: false,
          action: "claim_daily_reward",
          streak,
          cashBonus,
          gemBonus,
          ...inventoryPayload(ledger),
        });
        return;
      }

      if (msg.type === "update_tutorial_progress") {
        const incomingStep = clamp(parseInt(msg.step, 10) || 0, 0, 20);
        if (incomingStep > (Number(ledger.tutorialStep) || 0)) {
          ledger.tutorialStep = incomingStep;
        }
        if (msg.completed === true) ledger.tutorialCompleted = true;
        if (msg.skipped === true) ledger.tutorialSkipped = true;
        ledger.updatedAt = Date.now();
        saveNow();
        send(ws, { type: "tutorial_progress_ok", ...inventoryPayload(ledger) });
        return;
      }

      if (msg.type === "claim_tutorial_reward") {
        const txId = sanitizeTxId(msg.txId);
        if (hasProcessedTx(ledger, txId)) {
          send(ws, { type: "tx_ok", txId, duplicate: true, action: "claim_tutorial_reward", ...inventoryPayload(ledger) });
          return;
        }
        if (ledger.tutorialRewardClaimed) {
          send(ws, {
            type: "tx_rejected",
            txId,
            code: "TUTORIAL_REWARD_ALREADY_CLAIMED",
            reason: "Tutorial reward can only be claimed once",
          });
          return;
        }
        const TUTORIAL_REWARD_CASH = 500;
        const TUTORIAL_REWARD_GEMS = 10;
        ledger.cash = (Number(ledger.cash) || 0) + TUTORIAL_REWARD_CASH;
        ledger.gems = (Number(ledger.gems) || 0) + TUTORIAL_REWARD_GEMS;
        ledger.tutorialCompleted = true;
        ledger.tutorialRewardClaimed = true;
        ledger.tutorialStep = Math.max(Number(ledger.tutorialStep) || 0, 10);
        appendOpLog(ledger, "TUT:DONE");
        appendOpLog(ledger, "TUT:REWARD_CLAIMED");
        recordTxId(ledger, txId);
        ledger.updatedAt = Date.now();
        saveNow();
        send(ws, {
          type: "tx_ok",
          txId,
          duplicate: false,
          action: "claim_tutorial_reward",
          cashBonus: TUTORIAL_REWARD_CASH,
          gemBonus: TUTORIAL_REWARD_GEMS,
          ...inventoryPayload(ledger),
        });
        return;
      }

      if (msg.type === "craft") {
        const txId = sanitizeTxId(msg.txId);
        if (hasProcessedTx(ledger, txId)) {
          send(ws, { type: "tx_ok", txId, duplicate: true, action: "craft", ...inventoryPayload(ledger) });
          return;
        }
        const recipe = CRAFT_RECIPES[msg.recipeId];
        if (!recipe) {
          send(ws, { type: "tx_rejected", txId, code: "INVALID_RECIPE", reason: "Invalid recipe" });
          return;
        }
        if (ledger.scrap < recipe.scrap || ledger.gunpowder < recipe.gunpowder ||
            ledger.herbs < recipe.herbs || ledger.electronics < recipe.electronics) {
          send(ws, { type: "tx_rejected", txId, code: "INSUFFICIENT_MATERIALS", reason: "Not enough materials" });
          return;
        }
        ledger.scrap -= recipe.scrap;
        ledger.gunpowder -= recipe.gunpowder;
        ledger.herbs -= recipe.herbs;
        ledger.electronics -= recipe.electronics;
        if (msg.recipeId === "CRAFT_AMMO") {
          const w = ledger.ownedWeapons.has(ledger.equippedWeapon) ? ledger.equippedWeapon : "RED9";
          ledger.ammoReserve[w] = (Number(ledger.ammoReserve[w]) || 0) + 18;
        } else if (msg.recipeId === "CRAFT_GRENADE") {
          ledger.grenades += 1;
        } else {
          ledger.medkits += 1;
        }
        recordTxId(ledger, txId);
        saveNow();
        send(ws, { type: "tx_ok", txId, duplicate: false, action: "craft", recipeId: msg.recipeId, ...inventoryPayload(ledger) });
        return;
      }

      if (msg.type === "select_character") {
        if (!VALID_CHARACTERS.has(msg.characterId)) {
          send(ws, { type: "tx_rejected", reason: "Invalid character" });
          return;
        }
        ledger.selectedCharacter = msg.characterId;
        ledger.inventoryVersion = (ledger.inventoryVersion || 1) + 1;
        ledger.updatedAt = Date.now();
        saveNow();
        send(ws, { type: "tx_ok", action: "select_character", selectedCharacter: ledger.selectedCharacter, ...inventoryPayload(ledger) });
        return;
      }

      if (msg.type === "create_room" || msg.type === "join_room") {
        const prevRoom = getActiveRoom();
        let room = null;
        if (msg.type === "create_room") {
          if (prevRoom) {
            removePlayerFromRoom(prevRoom, sessionUid);
            currentRoomId = null;
          }
          room = createRoom({
            roomId: msg.roomId,
            roomName: msg.roomName,
            region: msg.region,
            mode: msg.mode,
            pvpFormat: msg.pvpFormat,
            stage: msg.stage,
            hostUid: sessionUid,
            isPublic: msg.isPublic !== false,
            joinPolicy: msg.joinPolicy === "INVITE_ONLY" ? "INVITE_ONLY" : "OPEN",
            password: msg.password || "",
            minPlayersToStart: msg.minPlayersToStart,
          });
        } else {
          const code = sanitizeText(msg.inviteCode, "", 10).toUpperCase();
          const targetId = code ? inviteIndex.get(code) : sanitizeText(msg.roomId, "", 64);
          if (targetId && rooms.has(targetId)) {
            room = rooms.get(targetId);
          } else if (msg.roomId && !code) {
            room = createRoom({
              roomId: msg.roomId,
              roomName: msg.roomName,
              region: msg.region,
              mode: msg.mode,
              pvpFormat: msg.pvpFormat,
              stage: msg.stage,
              hostUid: sessionUid,
              isPublic: msg.isPublic !== false,
              joinPolicy: msg.joinPolicy === "INVITE_ONLY" ? "INVITE_ONLY" : "OPEN",
              password: msg.password || "",
              minPlayersToStart: msg.minPlayersToStart,
            });
          } else {
            send(ws, { type: "error", message: "Room or invite code not found" });
            return;
          }
          // Enforce private room authorization & optional PIN
          const isInvited = Boolean(room.invitedUids && room.invitedUids.has(sessionUid));
          const usedCode = Boolean(code && code === room.inviteCode);
          if (!room.players.has(sessionUid) && room.hostUid !== sessionUid) {
            if (room.joinPolicy === "INVITE_ONLY" && !isInvited && !usedCode) {
              send(ws, { type: "error", code: "INVITE_ONLY", message: "This room is invite-only" });
              return;
            }
            if (room.accessCodeHash && !isInvited && !verifyRoomPin(room, msg.password || "")) {
              send(ws, { type: "error", code: "WRONG_PASSWORD", message: "Invalid room access code" });
              return;
            }
          }
          // Only leave previous room if joining a DIFFERENT room (never wipe state on reconnect!)
          if (prevRoom && prevRoom.id !== room.id) {
            removePlayerFromRoom(prevRoom, sessionUid);
            currentRoomId = null;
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
        const weaponId = ledger.ownedWeapons.has(msg.weaponId)
          ? msg.weaponId
          : (existing?.weaponId || ledger.equippedWeapon || "RED9");
        const secWeapon = (typeof msg.secondaryWeaponSlot === "string" && (msg.secondaryWeaponSlot === "" || ledger.ownedWeapons.has(msg.secondaryWeaponSlot)))
          ? msg.secondaryWeaponSlot
          : (existing ? (existing.secondaryWeaponSlot || "") : (ledger.secondaryWeaponSlot || ""));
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
          secondaryWeaponSlot: secWeapon,
          teamIndex: idx,
          team: existing ? existing.team : assignBalancedTeam(room),
          x: existing?.x ?? 0,
          y: existing?.y ?? 0,
          z: existing?.z ?? 0,
          yaw: existing?.yaw ?? 0,
          hp: existing?.hp ?? 100,
          score: existing?.score ?? 0,
          animState: existing?.animState ?? "IDLE",
          connected: true,
          lastMoveAt: now,
          ws,
        });
        broadcast(room, roomSnapshot(room));
        broadcastRoomsList();
        return;
      }

      if (msg.type === "switch_team") {
        const room = getActiveRoom();
        if (!room || room.mode !== "PVP" || room.status === "PLAYING") return;
        const player = room.players.get(sessionUid);
        if (!player) return;
        const targetTeam = msg.team === "B" ? "B" : "A";
        const maxPerTeam = Math.max(1, Math.floor((room.maxPlayers || 2) / 2));
        let countTarget = 0;
        for (const p of room.players.values()) {
          if (p.uid !== sessionUid && p.team === targetTeam) countTarget++;
        }
        if (countTarget >= maxPerTeam) {
          send(ws, { type: "error", code: "TEAM_FULL", message: "Target team is full" });
          return;
        }
        player.team = targetTeam;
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
        const minNeeded = Math.max(1, Number(room.minPlayersToStart || (room.mode === "PVP" ? 2 : 1)));
        if (room.players.size < minNeeded) {
          send(ws, {
            type: "error",
            code: "MIN_PLAYERS_NOT_MET",
            message: `Need at least ${minNeeded} player(s) to start this match`,
          });
          return;
        }
        // Start with actual joined players only (no fake bots); preserve manual team choices unless one side is empty
        if (room.mode === "PVP" && isTeamPvpFormat(room.pvpFormat) && room.players.size >= 2) {
          let countA = 0;
          let countB = 0;
          for (const p of room.players.values()) {
            if (p.team === "B") countB++;
            else countA++;
          }
          if (countA === 0 || countB === 0) {
            let i = 0;
            for (const p of room.players.values()) {
              p.team = i % 2 === 0 ? "A" : "B";
              i++;
            }
          }
        }
        room.status = "PLAYING";
        if (room.mode === "PVP") {
          room.zombies = [];
        } else if (room.mode === "COOP" && room.zombies.length === 0) {
          for (let i = 0; i < 4; i++) spawnRoomZombie(room, false);
        }
        broadcast(room, roomSnapshot(room));
        broadcastRoomsList();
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
        if (typeof msg.secondaryWeaponSlot === "string") {
          player.secondaryWeaponSlot = ledger.ownedWeapons.has(msg.secondaryWeaponSlot) ? msg.secondaryWeaponSlot : "";
        }
        const allowedAnims = ["IDLE", "WALK", "RUN", "JUMP", "CROUCH", "AIM", "RELOAD"];
        player.animState = allowedAnims.includes(String(msg.animState || "").toUpperCase()) ? String(msg.animState).toUpperCase() : "IDLE";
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
          secondaryWeaponSlot: player.secondaryWeaponSlot || "",
          characterId: ledger.selectedCharacter,
          animState: player.animState,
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
          send(ws, { type: "stage_reward", stage, replay: true, cashAdded: 0, gemsAdded: 0, cash: ledger.cash, gems: ledger.gems, highestStage: ledger.highestStage });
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
        const l = ledgers.get(sessionUid);
        if (l) {
          l.lastSeen = Date.now();
          scheduleSave();
        }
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
    if (saveTimer) {
      clearTimeout(saveTimer);
      saveTimer = null;
      saveNow();
    }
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
  verifyAppleIdentityToken,
  generateStablePlayerId,
  WEAPON_PRICES,
  EQUIPMENT_PRICES,
  BACKPACK_PRICES,
  UPGRADE_BASE_COSTS,
  REGIONS,
};
