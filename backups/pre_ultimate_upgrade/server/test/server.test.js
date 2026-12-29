const test = require("node:test");
const assert = require("node:assert/strict");
const WebSocket = require("ws");
const { createServerApp, WEAPON_PRICES, REGIONS } = require("../index");

function waitForMsg(ws, predicate) {
  return new Promise((resolve, reject) => {
    const timer = setTimeout(() => reject(new Error("Timed out waiting for WS message")), 4000);
    const onMsg = (buf) => {
      const data = JSON.parse(buf.toString("utf8"));
      if (predicate(data)) {
        clearTimeout(timer);
        ws.off("message", onMsg);
        resolve(data);
      }
    };
    ws.on("message", onMsg);
  });
}

test("multiplayer server auth, economy, invite rooms, zombie sync & replay rule", async (t) => {
  const app = createServerApp({ persist: false, tickIntervalMs: 80, disconnectGraceMs: 250 });
  await new Promise((resolve) => app.httpServer.listen(0, "127.0.0.1", resolve));
  const openSockets = [];
  t.after(async () => {
    openSockets.forEach((s) => { try { s.close(); } catch {} });
    await app.close();
  });
  const addr = app.httpServer.address();
  const baseUrl = `http://127.0.0.1:${addr.port}`;
  const wsUrl = `ws://127.0.0.1:${addr.port}`;

  // Health & regions HTTP endpoints
  const health = await fetch(`${baseUrl}/health`).then((r) => r.json());
  assert.equal(health.ok, true);
  assert.deepEqual(health.regions, REGIONS);
  assert.equal(Object.keys(WEAPON_PRICES).length, 50);

  const ws1 = new WebSocket(wsUrl);
  const ws2 = new WebSocket(wsUrl);
  openSockets.push(ws1, ws2);
  await Promise.all([
    new Promise((r) => ws1.once("open", r)),
    new Promise((r) => ws2.once("open", r)),
  ]);

  // Auth both players with session tokens & friend codes
  const auth1P = waitForMsg(ws1, (m) => m.type === "auth_ok");
  ws1.send(JSON.stringify({ type: "auth", uid: "player_one_01", selectedCharacter: "CYBER_VANGUARD" }));
  const auth1 = await auth1P;
  assert.equal(auth1.selectedCharacter, "CYBER_VANGUARD");
  assert.ok(auth1.sessionToken);
  assert.ok(auth1.friendCode);

  const auth2P = waitForMsg(ws2, (m) => m.type === "auth_ok");
  ws2.send(JSON.stringify({ type: "auth", uid: "player_two_02" }));
  const auth2 = await auth2P;

  // Add friend via friend code
  const friendP = waitForMsg(ws2, (m) => m.type === "friend_added");
  ws2.send(JSON.stringify({ type: "add_friend", friendCode: auth1.friendCode }));
  const friendRes = await friendP;
  assert.equal(friendRes.friendUid, "player_one_01");

  // Stage clear awards cash, replay awards 0
  const clear1P = waitForMsg(ws1, (m) => m.type === "stage_reward");
  ws1.send(JSON.stringify({ type: "stage_clear", stage: 5 }));
  const clear1 = await clear1P;
  assert.equal(clear1.replay, false);
  assert.ok(clear1.cashAdded > 0);

  const replayP = waitForMsg(ws1, (m) => m.type === "stage_reward");
  ws1.send(JSON.stringify({ type: "stage_clear", stage: 5 }));
  const replay = await replayP;
  assert.equal(replay.replay, true);
  assert.equal(replay.cashAdded, 0);

  // Buy weapon with server-authoritative balance
  const buyP = waitForMsg(ws1, (m) => m.type === "tx_ok");
  ws1.send(JSON.stringify({ type: "buy_weapon", weaponId: "SMG" }));
  const buy = await buyP;
  assert.ok(buy.ownedWeapons.includes("SMG"));

  // Create Co-op room with invite code & join from ws2
  const createP = waitForMsg(ws1, (m) => m.type === "room_snapshot");
  ws1.send(JSON.stringify({ type: "create_room", region: "eu-west", mode: "COOP", stage: 5 }));
  const roomSnap1 = await createP;
  assert.ok(roomSnap1.inviteCode);
  assert.equal(roomSnap1.region, "eu-west");

  const joinP = waitForMsg(ws2, (m) => m.type === "room_snapshot" && m.players.length === 2);
  ws2.send(JSON.stringify({ type: "join_room", inviteCode: roomSnap1.inviteCode, name: "Salma" }));
  const roomSnap2 = await joinP;
  assert.equal(roomSnap2.players.length, 2);

  // Start match and receive zombie sync
  const startP = waitForMsg(ws1, (m) => m.type === "room_snapshot" && m.status === "PLAYING");
  ws1.send(JSON.stringify({ type: "start_room" }));
  const started = await startP;
  assert.ok(started.zombies.length >= 1);

  const syncP = waitForMsg(ws2, (m) => m.type === "zombie_sync");
  const sync = await syncP;
  assert.ok(Array.isArray(sync.zombies) && sync.zombies.length >= 1);

  // Gift sync
  const giftP = waitForMsg(ws2, (m) => m.type === "gift_received");
  ws1.send(JSON.stringify({ type: "gift", kind: "HEAL", amount: 25 }));
  const gift = await giftP;
  assert.equal(gift.kind, "HEAL");
  assert.equal(gift.amount, 25);

});

test("facebook login verifies token, keeps immutable playerId, restores progress, and prevents duplicates", async (t) => {
  const mockFetch = async (url) => {
    if (url.includes("debug_token")) {
      const valid = url.includes("valid_fb_token_1234567890");
      return {
        ok: true,
        json: async () => ({
          data: valid
            ? { is_valid: true, app_id: "123456789012345", user_id: "9988776655" }
            : { is_valid: false },
        }),
      };
    }
    return {
      ok: true,
      json: async () => ({
        id: "9988776655",
        name: "Fares Meta",
        picture: { data: { url: "https://graph.facebook.com/9988776655/picture?type=large" } },
      }),
    };
  };

  const app = createServerApp({
    persist: false,
    fetchFn: mockFetch,
    facebookAppId: "123456789012345",
    facebookAppSecret: "server_only_test_secret",
  });
  await new Promise((resolve) => app.httpServer.listen(0, "127.0.0.1", resolve));
  const openSockets = [];
  t.after(async () => {
    openSockets.forEach((s) => { try { s.close(); } catch {} });
    await app.close();
  });
  const wsUrl = `ws://127.0.0.1:${app.httpServer.address().port}`;

  const wsA = new WebSocket(wsUrl);
  openSockets.push(wsA);
  await new Promise((r) => wsA.once("open", r));
  const auth1P = waitForMsg(wsA, (m) => m.type === "auth_ok");
  wsA.send(JSON.stringify({ type: "auth_facebook", accessToken: "valid_fb_token_1234567890" }));
  const auth1 = await auth1P;
  assert.equal(auth1.isNewAccount, true);
  assert.match(auth1.playerId, /^ZS-[A-Z2-9]{8}$/);
  assert.equal(auth1.facebookId, "9988776655");

  // Progress update on first login
  const clearP = waitForMsg(wsA, (m) => m.type === "stage_reward");
  wsA.send(JSON.stringify({ type: "stage_clear", stage: 1 }));
  const cleared = await clearP;
  assert.equal(cleared.replay, false);
  wsA.close();

  // Repeat login restores exact same playerId and progress without duplicates
  const wsB = new WebSocket(wsUrl);
  openSockets.push(wsB);
  await new Promise((r) => wsB.once("open", r));
  const auth2P = waitForMsg(wsB, (m) => m.type === "auth_ok");
  wsB.send(JSON.stringify({ type: "auth_facebook", accessToken: "valid_fb_token_1234567890" }));
  const auth2 = await auth2P;
  assert.equal(auth2.isNewAccount, false);
  assert.equal(auth2.playerId, auth1.playerId);
  assert.equal(auth2.cash, cleared.cash);
  wsB.close();

  // Different player trying to link already-bound Facebook account is rejected
  const wsC = new WebSocket(wsUrl);
  openSockets.push(wsC);
  await new Promise((r) => wsC.once("open", r));
  const authCP = waitForMsg(wsC, (m) => m.type === "auth_ok");
  wsC.send(JSON.stringify({ type: "auth", uid: "google_other_user" }));
  await authCP;
  const linkErrP = waitForMsg(wsC, (m) => m.type === "tx_rejected");
  wsC.send(JSON.stringify({ type: "link_facebook", accessToken: "valid_fb_token_1234567890" }));
  const linkErr = await linkErrP;
  assert.equal(linkErr.code, "FB_ALREADY_LINKED");
});

test("friend requests by Player ID, real presence, offline invite rejection, matchmaking, and PvP zero zombies", async (t) => {
  const app = createServerApp({ persist: false, tickIntervalMs: 80, disconnectGraceMs: 250 });
  await new Promise((resolve) => app.httpServer.listen(0, "127.0.0.1", resolve));
  const openSockets = [];
  t.after(async () => {
    openSockets.forEach((s) => { try { s.close(); } catch {} });
    await app.close();
  });
  const wsUrl = `ws://127.0.0.1:${app.httpServer.address().port}`;

  const ws1 = new WebSocket(wsUrl);
  const ws2 = new WebSocket(wsUrl);
  openSockets.push(ws1, ws2);
  await Promise.all([
    new Promise((r) => ws1.once("open", r)),
    new Promise((r) => ws2.once("open", r)),
  ]);

  const auth1P = waitForMsg(ws1, (m) => m.type === "auth_ok");
  ws1.send(JSON.stringify({ type: "auth", uid: "friend_a_01", displayName: "Fares" }));
  const auth1 = await auth1P;

  const auth2P = waitForMsg(ws2, (m) => m.type === "auth_ok");
  ws2.send(JSON.stringify({ type: "auth", uid: "friend_b_02", displayName: "Salma" }));
  const auth2 = await auth2P;

  // Send friend request by Player ID & accept
  const reqSentP = waitForMsg(ws1, (m) => m.type === "friend_request_sent");
  const reqRecvP = waitForMsg(ws2, (m) => m.type === "friends_update" && m.incomingRequests.length === 1);
  ws1.send(JSON.stringify({ type: "send_friend_request", targetPlayerId: auth2.playerId }));
  await Promise.all([reqSentP, reqRecvP]);

  const accept1P = waitForMsg(ws1, (m) => m.type === "friends_update" && m.friends.length === 1);
  const accept2P = waitForMsg(ws2, (m) => m.type === "friends_update" && m.friends.length === 1);
  ws2.send(JSON.stringify({ type: "accept_friend_request", fromUid: "friend_a_01" }));
  const [f1] = await Promise.all([accept1P, accept2P]);
  assert.equal(f1.friends[0].status, "ONLINE");

  // PvP matchmaking matches both players with ZERO zombies
  const qP = waitForMsg(ws1, (m) => m.type === "matchmake_status" && m.status === "QUEUED");
  ws1.send(JSON.stringify({ type: "matchmake", mode: "PVP", stage: 1 }));
  await qP;

  const matchSnap1P = waitForMsg(ws1, (m) => m.type === "room_snapshot" && m.mode === "PVP" && m.players.length === 2);
  const matchSnap2P = waitForMsg(ws2, (m) => m.type === "room_snapshot" && m.mode === "PVP" && m.players.length === 2);
  ws2.send(JSON.stringify({ type: "matchmake", mode: "PVP", stage: 1 }));
  const [pvpSnap] = await Promise.all([matchSnap1P, matchSnap2P]);
  assert.equal(pvpSnap.status, "PLAYING");
  assert.equal(pvpSnap.zombies.length, 0);

  // Verify queued player (ws1) can act inside matchmade PvP room (tests active room lookup fix)
  const pvpDmgP = waitForMsg(ws2, (m) => m.type === "pvp_damage" && m.fromUid === "friend_a_01");
  ws1.send(JSON.stringify({ type: "pvp_hit", targetUid: "friend_b_02", damage: 20 }));
  const pvpDmg = await pvpDmgP;
  assert.equal(pvpDmg.hp, 80);

  // Offline friend presence update + explicit invite rejection (never faked)
  const offlinePresenceP = waitForMsg(
    ws1,
    (m) => m.type === "friends_update" && m.friends.some((f) => f.uid === "friend_b_02" && f.status === "OFFLINE")
  );
  ws2.close();
  await offlinePresenceP;

  const invErrP = waitForMsg(ws1, (m) => m.type === "tx_rejected" && m.code === "FRIEND_OFFLINE");
  ws1.send(JSON.stringify({ type: "invite_friend", targetUid: "friend_b_02" }));
  await invErrP;

  // Stage 400 validation works
  const clear400P = waitForMsg(ws1, (m) => m.type === "stage_reward" && m.stage === 400);
  ws1.send(JSON.stringify({ type: "stage_clear", stage: 400 }));
  const cleared400 = await clear400P;
  assert.equal(cleared400.replay, false);
});

test("squad lobby enforces max 4 players, ready toggle, leader transfer, and kick", async (t) => {
  const app = createServerApp({ persist: false, tickIntervalMs: 120, disconnectGraceMs: 250 });
  await new Promise((resolve) => app.httpServer.listen(0, "127.0.0.1", resolve));
  const sockets = [];
  t.after(async () => {
    sockets.forEach((s) => { try { s.close(); } catch {} });
    await app.close();
  });
  const wsUrl = `ws://127.0.0.1:${app.httpServer.address().port}`;
  for (let i = 1; i <= 5; i++) {
    const ws = new WebSocket(wsUrl);
    await new Promise((r) => ws.once("open", r));
    const authP = waitForMsg(ws, (m) => m.type === "auth_ok");
    ws.send(JSON.stringify({ type: "auth", uid: `squad_u_${i}`, displayName: `P${i}` }));
    await authP;
    sockets.push(ws);
  }

  const createP = waitForMsg(sockets[0], (m) => m.type === "room_snapshot");
  sockets[0].send(JSON.stringify({ type: "create_room", region: "eu-west", mode: "COOP", stage: 2 }));
  const room = await createP;

  for (let i = 1; i < 4; i++) {
    const jP = waitForMsg(sockets[i], (m) => m.type === "room_snapshot" && m.players.length === i + 1);
    sockets[i].send(JSON.stringify({ type: "join_room", inviteCode: room.inviteCode, name: `P${i + 1}` }));
    await jP;
  }

  // 5th player must be rejected
  const fullP = waitForMsg(sockets[4], (m) => m.type === "error");
  sockets[4].send(JSON.stringify({ type: "join_room", inviteCode: room.inviteCode, name: "P5" }));
  const fullErr = await fullP;
  assert.match(fullErr.message, /full/i);

  // Ready toggle
  const rdyP = waitForMsg(sockets[0], (m) => m.type === "room_snapshot" && m.players.some((p) => p.uid === "squad_u_2" && p.ready === true));
  sockets[1].send(JSON.stringify({ type: "set_ready", ready: true }));
  await rdyP;

  // Transfer leader to P2
  const trP = waitForMsg(sockets[1], (m) => m.type === "room_snapshot" && m.hostUid === "squad_u_2");
  sockets[0].send(JSON.stringify({ type: "transfer_leader", newHostUid: "squad_u_2" }));
  await trP;

  // New leader kicks P4
  const kickedP = waitForMsg(sockets[3], (m) => m.type === "kicked_from_room");
  const snapAfterKickP = waitForMsg(sockets[1], (m) => m.type === "room_snapshot" && m.players.length === 3);
  sockets[1].send(JSON.stringify({ type: "kick_member", targetUid: "squad_u_4" }));
  await Promise.all([kickedP, snapAfterKickP]);

});

test("PvP 4v4 supports 8 balanced players, rejects 9th, and reconnects without duplicate", async (t) => {
  const app = createServerApp({ persist: false, tickIntervalMs: 120, disconnectGraceMs: 1000 });
  await new Promise((resolve) => app.httpServer.listen(0, "127.0.0.1", resolve));
  const sockets = [];
  t.after(async () => {
    sockets.forEach((s) => { try { s.close(); } catch {} });
    await app.close();
  });
  const wsUrl = `ws://127.0.0.1:${app.httpServer.address().port}`;
  const tokens = {};
  for (let i = 1; i <= 9; i++) {
    const ws = new WebSocket(wsUrl);
    await new Promise((r) => ws.once("open", r));
    const authP = waitForMsg(ws, (m) => m.type === "auth_ok");
    ws.send(JSON.stringify({
      type: "auth",
      uid: `pvp4v4_u_${i}`,
      displayName: `Fighter${i}`,
      selectedCharacter: i % 2 === 0 ? "CYBER_VANGUARD" : "KAREEM_SWAT",
    }));
    const auth = await authP;
    tokens[i] = auth.sessionToken;
    sockets.push(ws);
  }

  const createP = waitForMsg(sockets[0], (m) => m.type === "room_snapshot");
  sockets[0].send(JSON.stringify({ type: "create_room", region: "eu-west", mode: "PVP", pvpFormat: "4V4", stage: 1 }));
  const room = await createP;
  assert.equal(room.maxPlayers, 8);
  assert.equal(room.pvpFormat, "4V4");

  let lastSnap = room;
  for (let i = 1; i < 8; i++) {
    const jP = waitForMsg(sockets[i], (m) => m.type === "room_snapshot" && m.players.length === i + 1);
    sockets[i].send(JSON.stringify({ type: "join_room", inviteCode: room.inviteCode, name: `Fighter${i + 1}` }));
    lastSnap = await jP;
  }
  assert.equal(lastSnap.players.length, 8);
  assert.equal(lastSnap.players.filter((p) => p.team === "A").length, 4);
  assert.equal(lastSnap.players.filter((p) => p.team === "B").length, 4);
  assert.ok(lastSnap.players.some((p) => p.characterId === "CYBER_VANGUARD"));
  assert.ok(lastSnap.players.some((p) => p.characterId === "KAREEM_SWAT"));

  // 9th player rejected
  const fullP = waitForMsg(sockets[8], (m) => m.type === "error");
  sockets[8].send(JSON.stringify({ type: "join_room", inviteCode: room.inviteCode, name: "Fighter9" }));
  const fullErr = await fullP;
  assert.match(fullErr.message, /full/i);

  // Drop player 1 and reconnect within grace window using sessionToken — no duplicate
  const discP = waitForMsg(sockets[1], (m) => m.type === "player_disconnected" && m.uid === "pvp4v4_u_1");
  sockets[0].close();
  await discP;

  const wsRe = new WebSocket(wsUrl);
  sockets.push(wsRe);
  await new Promise((r) => wsRe.once("open", r));
  const reAuthP = waitForMsg(wsRe, (m) => m.type === "auth_ok");
  wsRe.send(JSON.stringify({ type: "auth", uid: "pvp4v4_u_1", sessionToken: tokens[1] }));
  const reAuth = await reAuthP;
  assert.equal(reAuth.uid, "pvp4v4_u_1");

  const reJoinP = waitForMsg(wsRe, (m) => m.type === "room_snapshot");
  wsRe.send(JSON.stringify({ type: "join_room", inviteCode: room.inviteCode, name: "Fighter1" }));
  const reSnap = await reJoinP;
  assert.equal(reSnap.players.length, 8);
  assert.equal(reSnap.players.filter((p) => p.uid === "pvp4v4_u_1").length, 1);
  assert.equal(reSnap.players.find((p) => p.uid === "pvp4v4_u_1").connected, true);

  // Verify new character presets (total 15) accepted by server
  const selP = waitForMsg(wsRe, (m) => m.type === "tx_ok" && m.selectedCharacter === "TARIQ_MEDIC");
  wsRe.send(JSON.stringify({ type: "select_character", characterId: "TARIQ_MEDIC" }));
  await selP;
  const sel2P = waitForMsg(wsRe, (m) => m.type === "tx_ok" && m.selectedCharacter === "DANA_SHADOW");
  wsRe.send(JSON.stringify({ type: "select_character", characterId: "DANA_SHADOW" }));
  await sel2P;
});

test("facebook status, privacy/deletion pages, and expired token rejection work securely", async (t) => {
  const expiredFetch = async (url) => {
    if (url.includes("debug_token")) {
      return {
        ok: true,
        json: async () => ({
          data: {
            is_valid: true,
            app_id: "123456789012345",
            user_id: "99887766554433",
            expires_at: Math.floor(Date.now() / 1000) - 3600,
          },
        }),
      };
    }
    return { ok: false, json: async () => ({}) };
  };
  const http = require("http");
  const getText = (url) => new Promise((resolve, reject) => {
    http.get(url, (res) => {
      let body = "";
      res.on("data", (c) => { body += c; });
      res.on("end", () => resolve({ status: res.statusCode, body }));
    }).on("error", reject);
  });

  const app = createServerApp({ persist: false, tickIntervalMs: 120, fetchFn: expiredFetch });
  await new Promise((resolve) => app.httpServer.listen(0, "127.0.0.1", resolve));
  const base = `http://127.0.0.1:${app.httpServer.address().port}`;
  try {
    const statusRes = await getText(`${base}/auth/facebook/status`);
    assert.equal(statusRes.status, 200);
    const statusJson = JSON.parse(statusRes.body);
    assert.equal(statusJson.configured, false);
    assert.equal(statusJson.errorCode, "FB_NOT_CONFIGURED");
    assert.equal(statusJson.androidPackage, "com.aistudio.zombiesurvival3d.kqzmpw");
    assert.ok(!("appSecret" in statusJson));

    const policyRes = await getText(`${base}/privacy-policy`);
    assert.equal(policyRes.status, 200);
    assert.match(policyRes.body, /com\.aistudio\.zombiesurvival3d\.kqzmpw/);

    const delRes = await getText(`${base}/data-deletion`);
    assert.equal(delRes.status, 200);
    assert.match(delRes.body, /Player ID/);
  } finally {
    app.httpServer.closeAllConnections?.();
    await app.close();
  }

  const expiredApp = createServerApp({
    persist: false,
    tickIntervalMs: 120,
    facebookAppId: "123456789012345",
    facebookAppSecret: "dummy_unit_test_secret_only",
    fetchFn: expiredFetch,
  });
  await new Promise((resolve) => expiredApp.httpServer.listen(0, "127.0.0.1", resolve));
  const ws = new WebSocket(`ws://127.0.0.1:${expiredApp.httpServer.address().port}`);
  try {
    await new Promise((r) => ws.once("open", r));
    const errP = waitForMsg(ws, (m) => m.type === "auth_error");
    ws.send(JSON.stringify({ type: "auth_facebook", accessToken: "expired_test_token_value_1234567890" }));
    const errMsg = await errP;
    assert.equal(errMsg.code, "FB_TOKEN_EXPIRED");
  } finally {
    ws.terminate();
    expiredApp.httpServer.closeAllConnections?.();
    await expiredApp.close();
  }
});

test("durable purchases persist across server restart and deduplicate repeated txId", async (t) => {
  const fs = require("node:fs");
  const os = require("node:os");
  const path = require("node:path");
  const tmpDir = fs.mkdtempSync(path.join(os.tmpdir(), "zs3d-persist-test-"));
  t.after(() => {
    try { fs.rmSync(tmpDir, { recursive: true, force: true }); } catch {}
  });

  // Instance #1: authenticate, earn cash, buy items/upgrades/equipment/backpack/ammo/supply/craft, replay txId
  const app1 = createServerApp({ persist: true, dataDir: tmpDir, tickIntervalMs: 120 });
  await new Promise((resolve) => app1.httpServer.listen(0, "127.0.0.1", resolve));
  const ws1 = new WebSocket(`ws://127.0.0.1:${app1.httpServer.address().port}`);
  t.after(async () => {
    try { ws1.terminate(); } catch {}
    try { app1.httpServer.closeAllConnections?.(); await app1.close(); } catch {}
  });
  await new Promise((r) => ws1.once("open", r));

  const auth1P = waitForMsg(ws1, (m) => m.type === "auth_ok");
  ws1.send(JSON.stringify({ type: "auth", uid: "persist_buyer_01", displayName: "PersistTester" }));
  const auth1 = await auth1P;
  assert.ok(auth1.playerId);

  // Clear several stages so buyer has plenty of server-authoritative cash
  let lastCash = auth1.cash;
  for (const st of [1, 2, 3, 4, 5, 6, 7, 8, 9, 10]) {
    const rwP = waitForMsg(ws1, (m) => m.type === "stage_reward" && m.stage === st);
    ws1.send(JSON.stringify({ type: "stage_clear", stage: st }));
    const rw = await rwP;
    lastCash = rw.cash;
  }

  // Buy special offer SHOTGUN with idempotent txId
  const buyTxId = "tx-shotgun-unique-001";
  const buy1P = waitForMsg(ws1, (m) => m.type === "tx_ok" && m.txId === buyTxId);
  ws1.send(JSON.stringify({ type: "buy_weapon", txId: buyTxId, weaponId: "SHOTGUN", specialOffer: true }));
  const buy1 = await buy1P;
  assert.ok(buy1.ownedWeapons.includes("SHOTGUN"));
  const cashAfterShotgun = buy1.cash;
  assert.equal(cashAfterShotgun, lastCash - 650);

  // Replay exact same txId -> must return duplicate: true with ZERO extra deduction
  const dupP = waitForMsg(ws1, (m) => m.type === "tx_ok" && m.txId === buyTxId);
  ws1.send(JSON.stringify({ type: "buy_weapon", txId: buyTxId, weaponId: "SHOTGUN", specialOffer: true }));
  const dup = await dupP;
  assert.equal(dup.duplicate, true);
  assert.equal(dup.cash, cashAfterShotgun);

  // Buy SWAT_HELMET equipment
  const eqTxId = "tx-helmet-001";
  const eqP = waitForMsg(ws1, (m) => m.type === "tx_ok" && m.txId === eqTxId);
  ws1.send(JSON.stringify({ type: "buy_equipment", txId: eqTxId, equipmentId: "SWAT_HELMET" }));
  const eqRes = await eqP;
  assert.ok(eqRes.ownedEquipment.includes("SWAT_HELMET"));
  assert.equal(eqRes.equippedHelmet, "SWAT_HELMET");

  // Upgrade SHOTGUN DAMAGE stat
  const upgTxId = "tx-upg-001";
  const upgP = waitForMsg(ws1, (m) => m.type === "tx_ok" && m.txId === upgTxId);
  ws1.send(JSON.stringify({ type: "upgrade_weapon", txId: upgTxId, weaponId: "SHOTGUN", stat: "DAMAGE" }));
  const upgRes = await upgP;
  assert.equal(upgRes.upgrades.SHOTGUN.DAMAGE, 2);

  // Buy backpack tier 2
  const bpTxId = "tx-bp-001";
  const bpP = waitForMsg(ws1, (m) => m.type === "tx_ok" && m.txId === bpTxId);
  ws1.send(JSON.stringify({ type: "buy_backpack", txId: bpTxId, tier: 2 }));
  const bpRes = await bpP;
  assert.equal(bpRes.backpackTier, 2);

  // Buy supply MEDKIT + ammo + craft ammo
  const medP = waitForMsg(ws1, (m) => m.type === "tx_ok" && m.txId === "tx-med-001");
  ws1.send(JSON.stringify({ type: "buy_supply", txId: "tx-med-001", kind: "MEDKIT" }));
  const medRes = await medP;
  assert.equal(medRes.medkits, auth1.medkits + 1);

  const ammoP = waitForMsg(ws1, (m) => m.type === "tx_ok" && m.txId === "tx-ammo-001");
  ws1.send(JSON.stringify({ type: "buy_ammo", txId: "tx-ammo-001", weaponId: "SHOTGUN" }));
  const ammoRes = await ammoP;
  const shotgunAmmoBeforeCraft = ammoRes.ammoReserve.SHOTGUN;

  const craftP = waitForMsg(ws1, (m) => m.type === "tx_ok" && m.txId === "tx-craft-001");
  ws1.send(JSON.stringify({ type: "craft", txId: "tx-craft-001", recipeId: "CRAFT_AMMO" }));
  const craftRes = await craftP;
  assert.ok(craftRes.ammoReserve.SHOTGUN >= shotgunAmmoBeforeCraft + 18 || craftRes.ammoReserve[craftRes.equippedWeapon] >= 18);

  const finalCashBeforeRestart = craftRes.cash;
  const finalWeapons = craftRes.ownedWeapons;
  const finalEquipment = craftRes.ownedEquipment;

  ws1.terminate();
  app1.httpServer.closeAllConnections?.();
  await app1.close();

  // Instance #2: completely fresh server pointing at same DATA_DIR -> restore everything!
  const app2 = createServerApp({ persist: true, dataDir: tmpDir, tickIntervalMs: 120 });
  await new Promise((resolve) => app2.httpServer.listen(0, "127.0.0.1", resolve));
  const ws2 = new WebSocket(`ws://127.0.0.1:${app2.httpServer.address().port}`);
  t.after(async () => {
    ws2.terminate();
    app2.httpServer.closeAllConnections?.();
    await app2.close();
  });
  await new Promise((r) => ws2.once("open", r));

  const auth2P = waitForMsg(ws2, (m) => m.type === "auth_ok");
  ws2.send(JSON.stringify({ type: "auth", uid: "persist_buyer_01" }));
  const auth2 = await auth2P;
  assert.equal(auth2.playerId, auth1.playerId);
  assert.equal(auth2.cash, finalCashBeforeRestart);
  assert.deepEqual(auth2.ownedWeapons, finalWeapons);
  assert.deepEqual(auth2.ownedEquipment, finalEquipment);
  assert.equal(auth2.equippedHelmet, "SWAT_HELMET");
  assert.equal(auth2.backpackTier, 2);
  assert.equal(auth2.upgrades.SHOTGUN.DAMAGE, 2);
  assert.equal(auth2.medkits, auth1.medkits + 1);

  const restoreP = waitForMsg(ws2, (m) => m.type === "inventory_restored");
  ws2.send(JSON.stringify({ type: "restore_inventory" }));
  const restored = await restoreP;
  assert.equal(restored.playerId, auth1.playerId);
  assert.equal(restored.cash, finalCashBeforeRestart);
  assert.ok(restored.ownedWeapons.includes("SHOTGUN"));
  assert.ok(restored.ownedEquipment.includes("SWAT_HELMET"));

  // Replaying old txId after restart STILL deduplicates!
  const dupAfterRestartP = waitForMsg(ws2, (m) => m.type === "tx_ok" && m.txId === buyTxId);
  ws2.send(JSON.stringify({ type: "buy_weapon", txId: buyTxId, weaponId: "SHOTGUN", specialOffer: true }));
  const dupAfterRestart = await dupAfterRestartP;
  assert.equal(dupAfterRestart.duplicate, true);
  assert.equal(dupAfterRestart.cash, finalCashBeforeRestart);
});

test("weapon swap, bag reorder, and stale sync_inventory loadoutModifiedAt conflict resolution", async (t) => {
  const fs = require("fs");
  const os = require("os");
  const path = require("path");
  const tmpDir = fs.mkdtempSync(path.join(os.tmpdir(), "zs-loadout-"));
  const app1 = createServerApp({ persist: true, dataDir: tmpDir, tickIntervalMs: 120 });
  await new Promise((resolve) => app1.httpServer.listen(0, "127.0.0.1", resolve));
  const ws1 = new WebSocket(`ws://127.0.0.1:${app1.httpServer.address().port}`);
  await new Promise((r) => ws1.once("open", r));

  const authP = waitForMsg(ws1, (m) => m.type === "auth_ok");
  ws1.send(JSON.stringify({ type: "auth", uid: "swap_tester_01" }));
  await authP;

  // Give cash via stage clear and buy SHOTGUN so we have 2 owned weapons
  const clearP = waitForMsg(ws1, (m) => m.type === "stage_reward");
  ws1.send(JSON.stringify({ type: "stage_clear", stage: 1 }));
  await clearP;

  const buyP = waitForMsg(ws1, (m) => m.type === "tx_ok" && m.action === "buy_weapon");
  ws1.send(JSON.stringify({ type: "buy_weapon", txId: "tx-swap-buy-1", weaponId: "SHOTGUN", specialOffer: true }));
  await buyP;

  // Equip RED9 in slot 1 and SHOTGUN in slot 2
  const eq1P = waitForMsg(ws1, (m) => m.type === "tx_ok" && m.action === "equip_weapon");
  ws1.send(JSON.stringify({ type: "equip_weapon", weaponId: "RED9", slot: 1, loadoutModifiedAt: 1000 }));
  await eq1P;
  const eq2P = waitForMsg(ws1, (m) => m.type === "tx_ok" && m.action === "equip_weapon");
  ws1.send(JSON.stringify({ type: "equip_weapon", weaponId: "SHOTGUN", slot: 2, loadoutModifiedAt: 2000 }));
  const eq2 = await eq2P;
  assert.equal(eq2.primaryWeaponSlot, "RED9");
  assert.equal(eq2.secondaryWeaponSlot, "SHOTGUN");

  // Swap Slot 1 <-> Slot 2 directly
  const swapP = waitForMsg(ws1, (m) => m.type === "tx_ok" && m.action === "swap_weapon_slots");
  ws1.send(JSON.stringify({ type: "swap_weapon_slots", loadoutModifiedAt: 3000 }));
  const swapped = await swapP;
  assert.equal(swapped.primaryWeaponSlot, "SHOTGUN");
  assert.equal(swapped.secondaryWeaponSlot, "RED9");
  assert.ok(swapped.loadoutModifiedAt >= 3000);

  // Reorder backpack weapons
  const orderP = waitForMsg(ws1, (m) => m.type === "tx_ok" && m.action === "reorder_weapon_bag");
  ws1.send(JSON.stringify({ type: "reorder_weapon_bag", weaponBagOrder: ["SHOTGUN", "RED9"], loadoutModifiedAt: 4000 }));
  const reordered = await orderP;
  assert.deepEqual(reordered.weaponBagOrder, ["SHOTGUN", "RED9"]);

  // Stale sync_inventory with older loadoutModifiedAt MUST NOT revert swap or bag order!
  const staleSyncP = waitForMsg(ws1, (m) => m.type === "inventory_restored");
  ws1.send(JSON.stringify({
    type: "sync_inventory",
    primaryWeaponSlot: "RED9",
    secondaryWeaponSlot: "SHOTGUN",
    activeSlot: 1,
    equippedWeapon: "RED9",
    weaponBagOrder: ["RED9", "SHOTGUN"],
    loadoutModifiedAt: 500,
  }));
  const afterStale = await staleSyncP;
  assert.equal(afterStale.primaryWeaponSlot, "SHOTGUN");
  assert.equal(afterStale.secondaryWeaponSlot, "RED9");
  assert.deepEqual(afterStale.weaponBagOrder, ["SHOTGUN", "RED9"]);

  ws1.terminate();
  app1.httpServer.closeAllConnections?.();
  await app1.close();

  // Restart server and confirm swapped loadout & order survived restart
  const app2 = createServerApp({ persist: true, dataDir: tmpDir, tickIntervalMs: 120 });
  await new Promise((resolve) => app2.httpServer.listen(0, "127.0.0.1", resolve));
  const ws2 = new WebSocket(`ws://127.0.0.1:${app2.httpServer.address().port}`);
  t.after(async () => {
    ws2.terminate();
    app2.httpServer.closeAllConnections?.();
    await app2.close();
  });
  await new Promise((r) => ws2.once("open", r));
  const auth2P = waitForMsg(ws2, (m) => m.type === "auth_ok");
  ws2.send(JSON.stringify({ type: "auth", uid: "swap_tester_01" }));
  const auth2 = await auth2P;
  assert.equal(auth2.primaryWeaponSlot, "SHOTGUN");
  assert.equal(auth2.secondaryWeaponSlot, "RED9");
  assert.deepEqual(auth2.weaponBagOrder, ["SHOTGUN", "RED9"]);
});

test("v2.3.0: all 20 characters accepted, update_profile keeps ageGroup strictly private, and state.json.bak recovers corrupt state", async (t) => {
  const fs = require("node:fs");
  const os = require("node:os");
  const path = require("node:path");
  const tmpDir = fs.mkdtempSync(path.join(os.tmpdir(), "zs3d-v230-test-"));
  t.after(() => {
    try { fs.rmSync(tmpDir, { recursive: true, force: true }); } catch {}
  });

  const app1 = createServerApp({ persist: true, dataDir: tmpDir, tickIntervalMs: 100 });
  await new Promise((resolve) => app1.httpServer.listen(0, "127.0.0.1", resolve));
  const wsUrl1 = `ws://127.0.0.1:${app1.httpServer.address().port}`;
  const ws1 = new WebSocket(wsUrl1);
  const ws2 = new WebSocket(wsUrl1);
  t.after(async () => {
    try { ws1.terminate(); } catch {}
    try { ws2.terminate(); } catch {}
    try { app1.httpServer.closeAllConnections?.(); await app1.close(); } catch {}
  });
  await Promise.all([
    new Promise((r) => ws1.once("open", r)),
    new Promise((r) => ws2.once("open", r)),
  ]);

  const a1P = waitForMsg(ws1, (m) => m.type === "auth_ok");
  ws1.send(JSON.stringify({ type: "auth", uid: "v230_owner", displayName: "NewPlayer" }));
  const a1 = await a1P;
  const a2P = waitForMsg(ws2, (m) => m.type === "auth_ok");
  ws2.send(JSON.stringify({ type: "auth", uid: "v230_friend", displayName: "Friend" }));
  const a2 = await a2P;

  // Verify ALL 20 characters (specifically the 5 previously rejected ones!) are accepted
  const fiveNewChars = ["BILAL_PILOT", "FARAH_BIOCHEM", "ADEL_BREACHER", "NOUR_SHARPSHOOTER", "SAMI_HAZMAT"];
  for (const cid of fiveNewChars) {
    const selP = waitForMsg(ws1, (m) => m.type === "tx_ok" && m.action === "select_character" && m.selectedCharacter === cid);
    ws1.send(JSON.stringify({ type: "select_character", characterId: cid }));
    await selP;
  }

  // First-time profile setup stores nickname + private ageGroup + profileCompleted
  const profP = waitForMsg(ws1, (m) => m.type === "tx_ok" && m.action === "update_profile");
  ws1.send(JSON.stringify({
    type: "update_profile",
    displayName: "SamiHero",
    ageGroup: "TEEN_13_15",
    selectedCharacter: "SAMI_HAZMAT",
  }));
  const prof = await profP;
  assert.equal(prof.displayName, "SamiHero");
  assert.equal(prof.ageGroup, "TEEN_13_15");
  assert.equal(prof.profileCompleted, true);
  assert.equal(prof.selectedCharacter, "SAMI_HAZMAT");

  // Friend list & room broadcasts MUST NEVER leak ageGroup to other players!
  const addFP = waitForMsg(ws2, (m) => m.type === "friend_added");
  ws2.send(JSON.stringify({ type: "add_friend", friendCode: a1.friendCode }));
  const addedF = await addFP;
  assert.equal(addedF.ageGroup, undefined);

  const crP = waitForMsg(ws1, (m) => m.type === "room_snapshot");
  ws1.send(JSON.stringify({ type: "create_room", region: "eu-west", mode: "COOP", stage: 1 }));
  const room = await crP;
  const joinP = waitForMsg(ws2, (m) => m.type === "room_snapshot" && m.players.length === 2);
  ws2.send(JSON.stringify({ type: "join_room", inviteCode: room.inviteCode, name: "Friend" }));
  const joined = await joinP;
  assert.equal(joined.players.every((p) => !("ageGroup" in p)), true);

  // Trigger another write so state.json.bak is populated atomically
  const rwP = waitForMsg(ws1, (m) => m.type === "stage_reward" && m.stage === 1);
  ws1.send(JSON.stringify({ type: "stage_clear", stage: 1 }));
  await rwP;

  ws1.terminate();
  ws2.terminate();
  app1.httpServer.closeAllConnections?.();
  await app1.close();

  const statePath = path.join(tmpDir, "state.json");
  const bakPath = path.join(tmpDir, "state.json.bak");
  assert.equal(fs.existsSync(statePath), true);
  assert.equal(fs.existsSync(bakPath), true);

  // Corrupt primary state.json and prove server recovers from state.json.bak!
  fs.writeFileSync(statePath, "{CORRUPTED_JSON_BOOM", "utf8");
  const app2 = createServerApp({ persist: true, dataDir: tmpDir, tickIntervalMs: 100 });
  await new Promise((resolve) => app2.httpServer.listen(0, "127.0.0.1", resolve));
  const wsRecover = new WebSocket(`ws://127.0.0.1:${app2.httpServer.address().port}`);
  t.after(async () => {
    wsRecover.terminate();
    app2.httpServer.closeAllConnections?.();
    await app2.close();
  });
  await new Promise((r) => wsRecover.once("open", r));
  const recP = waitForMsg(wsRecover, (m) => m.type === "auth_ok");
  wsRecover.send(JSON.stringify({ type: "auth", uid: "v230_owner" }));
  const rec = await recP;
  assert.equal(rec.displayName, "SamiHero");
  assert.equal(rec.selectedCharacter, "SAMI_HAZMAT");
  assert.equal(rec.profileCompleted, true);
  assert.equal(rec.ageGroup, "TEEN_13_15");
});

test("search_players finds by displayName and Player ID, hides ageGroup, and tracks real lastSeen on disconnect", async (t) => {
  const app = createServerApp({ persist: false, tickIntervalMs: 120 });
  await new Promise((resolve) => app.httpServer.listen(0, "127.0.0.1", resolve));
  const ws1 = new WebSocket(`ws://127.0.0.1:${app.httpServer.address().port}`);
  const ws2 = new WebSocket(`ws://127.0.0.1:${app.httpServer.address().port}`);
  t.after(async () => {
    try { ws1.terminate(); } catch {}
    try { ws2.terminate(); } catch {}
    app.httpServer.closeAllConnections?.();
    await app.close();
  });
  await Promise.all([
    new Promise((r) => ws1.once("open", r)),
    new Promise((r) => ws2.once("open", r)),
  ]);

  const a1P = waitForMsg(ws1, (m) => m.type === "auth_ok");
  const a2P = waitForMsg(ws2, (m) => m.type === "auth_ok");
  ws1.send(JSON.stringify({ type: "auth", uid: "search_u_1", displayName: "AlphaHunter" }));
  ws2.send(JSON.stringify({ type: "auth", uid: "search_u_2", displayName: "LaylaScout" }));
  const [a1, a2] = await Promise.all([a1P, a2P]);

  // Set private ageGroup on player 2 to verify search_players strictly omits it
  const profP = waitForMsg(ws2, (m) => m.type === "tx_ok" && m.action === "update_profile");
  ws2.send(JSON.stringify({ type: "update_profile", displayName: "LaylaScout", ageGroup: "TEEN_13_15", selectedCharacter: "SALMA_SURVIVOR" }));
  await profP;

  // Search by partial displayName
  const byNameP = waitForMsg(ws1, (m) => m.type === "search_players_result" && m.query === "layla");
  ws1.send(JSON.stringify({ type: "search_players", query: "layla" }));
  const byName = await byNameP;
  assert.equal(byName.results.length, 1);
  assert.equal(byName.results[0].playerId, a2.playerId);
  assert.equal(byName.results[0].status, "ONLINE");
  assert.equal(byName.results[0].lastSeen, null);
  assert.equal("ageGroup" in byName.results[0], false);

  // Search by exact Player ID
  const byIdP = waitForMsg(ws1, (m) => m.type === "search_players_result" && m.query === a2.playerId);
  ws1.send(JSON.stringify({ type: "search_players", query: a2.playerId }));
  const byId = await byIdP;
  assert.equal(byId.results.length, 1);
  assert.equal(byId.results[0].displayName, "LaylaScout");

  // Send friend request by unique displayName & accept
  const sentP = waitForMsg(ws1, (m) => m.type === "friend_request_sent" && m.targetPlayerId === a2.playerId);
  const recvP = waitForMsg(ws2, (m) => m.type === "friends_update" && m.incomingRequests.some((r) => r.uid === a1.uid));
  ws1.send(JSON.stringify({ type: "send_friend_request", targetPlayerId: "LaylaScout" }));
  await Promise.all([sentP, recvP]);

  const accP = waitForMsg(ws1, (m) => m.type === "friends_update" && m.friends.some((f) => f.uid === a2.uid && f.status === "ONLINE"));
  ws2.send(JSON.stringify({ type: "accept_friend_request", fromUid: a1.uid }));
  await accP;

  // Disconnect friend -> offline presence update MUST contain a real numeric lastSeen timestamp
  const beforeClose = Date.now();
  const offlineP = waitForMsg(ws1, (m) => m.type === "friends_update" && m.friends.some((f) => f.uid === a2.uid && f.status === "OFFLINE"));
  ws2.close();
  const offlineMsg = await offlineP;
  const fEntry = offlineMsg.friends.find((f) => f.uid === a2.uid);
  assert.ok(typeof fEntry.lastSeen === "number" && fEntry.lastSeen >= beforeClose - 50, `Expected real lastSeen >= ${beforeClose}, got ${fEntry.lastSeen}`);
});

test("cross-device link code merges accounts under original Player ID, persists aliases, and is single-use", async (t) => {
  const fs = require("node:fs");
  const os = require("node:os");
  const path = require("node:path");
  const tmpDir = fs.mkdtempSync(path.join(os.tmpdir(), "zs3d-link-test-"));
  t.after(() => {
    try { fs.rmSync(tmpDir, { recursive: true, force: true }); } catch {}
  });

  const app = createServerApp({ persist: true, dataDir: tmpDir, tickIntervalMs: 120 });
  await new Promise((resolve) => app.httpServer.listen(0, "127.0.0.1", resolve));
  const url = `ws://127.0.0.1:${app.httpServer.address().port}`;
  const wsAndroid = new WebSocket(url);
  const wsIphone = new WebSocket(url);
  const wsThird = new WebSocket(url);
  t.after(async () => {
    for (const s of [wsAndroid, wsIphone, wsThird]) { try { s.terminate(); } catch {} }
    app.httpServer.closeAllConnections?.();
    await app.close();
  });
  await Promise.all([
    new Promise((r) => wsAndroid.once("open", r)),
    new Promise((r) => wsIphone.once("open", r)),
    new Promise((r) => wsThird.once("open", r)),
  ]);

  const a1P = waitForMsg(wsAndroid, (m) => m.type === "auth_ok");
  const a2P = waitForMsg(wsIphone, (m) => m.type === "auth_ok");
  const a3P = waitForMsg(wsThird, (m) => m.type === "auth_ok");
  wsAndroid.send(JSON.stringify({ type: "auth", uid: "android_google_1", displayName: "TariqAndroid", providers: ["google.com"] }));
  wsIphone.send(JSON.stringify({ type: "auth", uid: "iphone_apple_1", displayName: "TariqIphone", providers: ["apple.com"] }));
  wsThird.send(JSON.stringify({ type: "auth", uid: "third_attacker_1", displayName: "OtherPlayer" }));
  const [a1, a2] = await Promise.all([a1P, a2P, a3P]);

  // Android clears stage 1 & buys SMG -> owns SMG
  const st1P = waitForMsg(wsAndroid, (m) => m.type === "stage_reward" && m.stage === 1);
  wsAndroid.send(JSON.stringify({ type: "stage_clear", stage: 1 }));
  const st1 = await st1P;
  assert.ok(st1.cash >= 600);

  // Android generates single-use 8-char Link Code
  const codeP = waitForMsg(wsAndroid, (m) => m.type === "link_code_created");
  wsAndroid.send(JSON.stringify({ type: "create_link_code" }));
  const created = await codeP;
  assert.equal(created.code.length, 8);
  assert.equal(created.playerId, a1.playerId);

  // Self-redeem MUST be rejected
  const selfErrP = waitForMsg(wsAndroid, (m) => m.type === "link_code_error");
  wsAndroid.send(JSON.stringify({ type: "redeem_link_code", code: created.code }));
  const selfErr = await selfErrP;
  assert.equal(selfErr.code, "LINK_SELF_NOT_ALLOWED");

  // iPhone redeems code -> merged onto Android's exact Player ID & canonical uid!
  const linkedP = waitForMsg(wsIphone, (m) => m.type === "account_link_success");
  wsIphone.send(JSON.stringify({ type: "redeem_link_code", code: created.code }));
  const linked = await linkedP;
  assert.equal(linked.playerId, a1.playerId);
  assert.notEqual(linked.playerId, a2.playerId);
  assert.ok(linked.authProviders.includes("google.com"));
  assert.ok(linked.authProviders.includes("apple.com"));
  assert.equal(linked.cash, Math.max(st1.cash, a2.cash)); // non-duplicating max balance

  // Third user tries to reuse same code -> rejected!
  const reuseErrP = waitForMsg(wsThird, (m) => m.type === "link_code_error");
  wsThird.send(JSON.stringify({ type: "redeem_link_code", code: created.code }));
  const reuseErr = await reuseErrP;
  assert.equal(reuseErr.code, "LINK_CODE_EXPIRED_OR_NOT_FOUND");

  // Restart server -> authenticating with iphone_apple_1 MUST still resolve to Android's Player ID
  for (const s of [wsAndroid, wsIphone, wsThird]) s.terminate();
  app.httpServer.closeAllConnections?.();
  await app.close();

  const app2 = createServerApp({ persist: true, dataDir: tmpDir, tickIntervalMs: 120 });
  await new Promise((resolve) => app2.httpServer.listen(0, "127.0.0.1", resolve));
  const wsCheck = new WebSocket(`ws://127.0.0.1:${app2.httpServer.address().port}`);
  t.after(async () => {
    wsCheck.terminate();
    app2.httpServer.closeAllConnections?.();
    await app2.close();
  });
  await new Promise((r) => wsCheck.once("open", r));
  const checkAuthP = waitForMsg(wsCheck, (m) => m.type === "auth_ok");
  wsCheck.send(JSON.stringify({ type: "auth", uid: "iphone_apple_1" }));
  const checkAuth = await checkAuthP;
  assert.equal(checkAuth.playerId, a1.playerId);
  assert.equal(checkAuth.uid, "android_google_1");
});

test("auth_apple fails closed when APPLE_CLIENT_ID is not configured", async (t) => {
  const app = createServerApp({ persist: false, tickIntervalMs: 120, appleClientId: "" });
  await new Promise((resolve) => app.httpServer.listen(0, "127.0.0.1", resolve));
  const ws = new WebSocket(`ws://127.0.0.1:${app.httpServer.address().port}`);
  t.after(async () => {
    ws.terminate();
    app.httpServer.closeAllConnections?.();
    await app.close();
  });
  await new Promise((r) => ws.once("open", r));
  const errP = waitForMsg(ws, (m) => m.type === "auth_error");
  ws.send(JSON.stringify({ type: "auth_apple", idToken: "a.b.c" }));
  const err = await errP;
  assert.equal(err.code, "APPLE_NOT_CONFIGURED");
});

test("claim_daily_reward is atomic, deduplicates txId, rejects duplicate same day, and persists across restart", async (t) => {
  const fs = require("node:fs");
  const os = require("node:os");
  const path = require("node:path");
  const tmpDir = fs.mkdtempSync(path.join(os.tmpdir(), "zs3d-daily-test-"));
  t.after(() => {
    try { fs.rmSync(tmpDir, { recursive: true, force: true }); } catch {}
  });

  const app1 = createServerApp({ persist: true, dataDir: tmpDir, tickIntervalMs: 120 });
  await new Promise((resolve) => app1.httpServer.listen(0, "127.0.0.1", resolve));
  const ws1 = new WebSocket(`ws://127.0.0.1:${app1.httpServer.address().port}`);
  t.after(async () => {
    try { ws1.terminate(); } catch {}
    try { app1.httpServer.closeAllConnections?.(); await app1.close(); } catch {}
  });
  await new Promise((r) => ws1.once("open", r));

  const auth1P = waitForMsg(ws1, (m) => m.type === "auth_ok");
  ws1.send(JSON.stringify({ type: "auth", uid: "daily_tester_01", displayName: "DailyTester" }));
  const auth1 = await auth1P;
  const startCash = auth1.cash;
  const startGems = auth1.gems;

  // Claim #1 succeeds and awards Day 1 bonus (+190 cash, +1 gem, +2 scrap)
  const claim1P = waitForMsg(ws1, (m) => m.type === "tx_ok" && m.txId === "tx-daily-1");
  ws1.send(JSON.stringify({ type: "claim_daily_reward", txId: "tx-daily-1" }));
  const claim1 = await claim1P;
  assert.equal(claim1.dailyStreak, 1);
  assert.equal(claim1.cash, startCash + 190);
  assert.equal(claim1.gems, startGems + 1);
  assert.ok(claim1.lastDailyClaimDay > 0);

  // Replaying exact same txId returns duplicate: true with ZERO extra cash
  const dupTxP = waitForMsg(ws1, (m) => m.type === "tx_ok" && m.txId === "tx-daily-1");
  ws1.send(JSON.stringify({ type: "claim_daily_reward", txId: "tx-daily-1" }));
  const dupTx = await dupTxP;
  assert.equal(dupTx.duplicate, true);
  assert.equal(dupTx.cash, claim1.cash);

  // Second claim on same UTC day with a new txId is REJECTED with ALREADY_CLAIMED
  const rejP = waitForMsg(ws1, (m) => m.type === "tx_rejected" && m.txId === "tx-daily-2");
  ws1.send(JSON.stringify({ type: "claim_daily_reward", txId: "tx-daily-2" }));
  const rej = await rejP;
  assert.equal(rej.code, "ALREADY_CLAIMED");

  // Restart server and confirm claim persists & second claim is STILL blocked
  ws1.terminate();
  app1.httpServer.closeAllConnections?.();
  await app1.close();

  const app2 = createServerApp({ persist: true, dataDir: tmpDir, tickIntervalMs: 120 });
  await new Promise((resolve) => app2.httpServer.listen(0, "127.0.0.1", resolve));
  const ws2 = new WebSocket(`ws://127.0.0.1:${app2.httpServer.address().port}`);
  t.after(async () => {
    ws2.terminate();
    app2.httpServer.closeAllConnections?.();
    await app2.close();
  });
  await new Promise((r) => ws2.once("open", r));

  const auth2P = waitForMsg(ws2, (m) => m.type === "auth_ok");
  ws2.send(JSON.stringify({ type: "auth", uid: "daily_tester_01" }));
  const auth2 = await auth2P;
  assert.equal(auth2.cash, claim1.cash);
  assert.equal(auth2.gems, claim1.gems);
  assert.equal(auth2.dailyStreak, 1);
  assert.equal(auth2.lastDailyClaimDay, claim1.lastDailyClaimDay);

  const rejAfterP = waitForMsg(ws2, (m) => m.type === "tx_rejected" && m.txId === "tx-daily-3");
  ws2.send(JSON.stringify({ type: "claim_daily_reward", txId: "tx-daily-3" }));
  const rejAfter = await rejAfterP;
  assert.equal(rejAfter.code, "ALREADY_CLAIMED");
});

test("buy_backpack supports 6 tiers up to ADVANCED (T5) and ELITE (T6)", async (t) => {
  const app = createServerApp({ persist: false, tickIntervalMs: 120 });
  await new Promise((resolve) => app.httpServer.listen(0, "127.0.0.1", resolve));
  const ws = new WebSocket(`ws://127.0.0.1:${app.httpServer.address().port}`);
  t.after(async () => {
    ws.terminate();
    app.httpServer.closeAllConnections?.();
    await app.close();
  });
  await new Promise((r) => ws.once("open", r));

  const authP = waitForMsg(ws, (m) => m.type === "auth_ok");
  ws.send(JSON.stringify({ type: "auth", uid: "bp6_buyer", displayName: "PackTester" }));
  await authP;

  // Earn plenty of cash via stage clears
  for (let st = 1; st <= 28; st++) {
    const rwP = waitForMsg(ws, (m) => m.type === "stage_reward" && m.stage === st);
    ws.send(JSON.stringify({ type: "stage_clear", stage: st }));
    await rwP;
  }
  const t5P = waitForMsg(ws, (m) => m.type === "tx_ok" && m.txId === "tx-bp-t5");
  ws.send(JSON.stringify({ type: "buy_backpack", txId: "tx-bp-t5", tier: 5 }));
  const t5 = await t5P;
  assert.equal(t5.backpackTier, 5);

  const t6P = waitForMsg(ws, (m) => m.type === "tx_ok" && m.txId === "tx-bp-t6");
  ws.send(JSON.stringify({ type: "buy_backpack", txId: "tx-bp-t6", tier: 6 }));
  const t6 = await t6P;
  assert.equal(t6.backpackTier, 6);
});

test("auth_apple & link_apple verify real RS256 JWKS signatures, reject bad/expired tokens, prevent duplicates, and persist across restart", async (t) => {
  const crypto = require("node:crypto");
  const fs = require("node:fs");
  const os = require("node:os");
  const path = require("node:path");
  const http = require("node:http");

  const { privateKey, publicKey } = crypto.generateKeyPairSync("rsa", { modulusLength: 2048 });
  const jwk = publicKey.export({ format: "jwk" });
  jwk.kid = "apple-test-kid-1";
  jwk.alg = "RS256";
  jwk.use = "sig";

  const mockAppleFetch = async (url) => {
    if (String(url) === "https://appleid.apple.com/auth/keys") {
      return { ok: true, json: async () => ({ keys: [jwk] }) };
    }
    return { ok: false, json: async () => ({}) };
  };

  function signAppleJwt(payloadOverrides = {}, kid = "apple-test-kid-1", signingKey = privateKey) {
    const nowSec = Math.floor(Date.now() / 1000);
    const header = { alg: "RS256", kid };
    const payload = {
      iss: "https://appleid.apple.com",
      aud: "com.aistudio.zombiesurvival3d.kqzmpw.service",
      exp: nowSec + 3600,
      iat: nowSec,
      sub: "001234.abcdef1234567890.5678",
      email: "survivor@privaterelay.appleid.com",
      email_verified: true,
      ...payloadOverrides,
    };
    const h = Buffer.from(JSON.stringify(header)).toString("base64url");
    const p = Buffer.from(JSON.stringify(payload)).toString("base64url");
    const sig = crypto.sign("RSA-SHA256", Buffer.from(`${h}.${p}`, "utf8"), signingKey).toString("base64url");
    return `${h}.${p}.${sig}`;
  }

  const tmpDir = fs.mkdtempSync(path.join(os.tmpdir(), "zs3d-apple-auth-test-"));
  t.after(() => { try { fs.rmSync(tmpDir, { recursive: true, force: true }); } catch {} });

  const app = createServerApp({
    persist: true,
    dataDir: tmpDir,
    tickIntervalMs: 120,
    appleClientId: "com.aistudio.zombiesurvival3d.kqzmpw.service",
    fetchFn: mockAppleFetch,
  });
  await new Promise((resolve) => app.httpServer.listen(0, "127.0.0.1", resolve));
  const port = app.httpServer.address().port;
  const wsUrl = `ws://127.0.0.1:${port}`;
  const openSockets = [];
  t.after(async () => {
    openSockets.forEach((s) => { try { s.terminate(); } catch {} });
    app.httpServer.closeAllConnections?.();
    await app.close();
  });

  // Check /auth/apple/status endpoint never leaks secrets
  const statusBody = await new Promise((resolve, reject) => {
    http.get(`http://127.0.0.1:${port}/auth/apple/status`, (res) => {
      let d = "";
      res.on("data", (c) => { d += c; });
      res.on("end", () => resolve(JSON.parse(d)));
    }).on("error", reject);
  });
  assert.equal(statusBody.configured, true);
  assert.equal(statusBody.requiresPaidDeveloperAccount, true);
  assert.ok(!("privateKey" in statusBody));

  // 1) Valid RS256 Apple sign-in creates account with stable Player ID
  const ws1 = new WebSocket(wsUrl);
  openSockets.push(ws1);
  await new Promise((r) => ws1.once("open", r));
  const a1P = waitForMsg(ws1, (m) => m.type === "auth_ok");
  ws1.send(JSON.stringify({ type: "auth_apple", idToken: signAppleJwt(), displayName: "AppleSurvivor" }));
  const a1 = await a1P;
  assert.equal(a1.isNewAccount, true);
  assert.equal(a1.appleLinked, true);
  assert.ok(a1.authProviders.includes("apple.com"));
  assert.match(a1.playerId, /^ZS-[A-Z2-9]{8}$/);

  const clearP = waitForMsg(ws1, (m) => m.type === "stage_reward");
  ws1.send(JSON.stringify({ type: "stage_clear", stage: 1 }));
  const cleared = await clearP;

  // 2) Repeat sign-in preserves EXACT Player ID, cash, gems, and stage progress
  const wsRepeat = new WebSocket(wsUrl);
  openSockets.push(wsRepeat);
  await new Promise((r) => wsRepeat.once("open", r));
  const a2P = waitForMsg(wsRepeat, (m) => m.type === "auth_ok");
  wsRepeat.send(JSON.stringify({ type: "auth_apple", idToken: signAppleJwt() }));
  const a2 = await a2P;
  assert.equal(a2.isNewAccount, false);
  assert.equal(a2.playerId, a1.playerId);
  assert.equal(a2.cash, cleared.cash);
  assert.equal(a2.gems, cleared.gems);

  // 3) Expired JWT rejected
  const expErrP = waitForMsg(wsRepeat, (m) => m.type === "auth_error");
  wsRepeat.send(JSON.stringify({ type: "auth_apple", idToken: signAppleJwt({ exp: Math.floor(Date.now() / 1000) - 3600 }) }));
  assert.equal((await expErrP).code, "APPLE_TOKEN_EXPIRED");

  // 4) Wrong audience rejected
  const audErrP = waitForMsg(wsRepeat, (m) => m.type === "auth_error");
  wsRepeat.send(JSON.stringify({ type: "auth_apple", idToken: signAppleJwt({ aud: "com.evil.other.app" }) }));
  assert.equal((await audErrP).code, "APPLE_AUD_MISMATCH");

  // 5) Wrong issuer rejected
  const issErrP = waitForMsg(wsRepeat, (m) => m.type === "auth_error");
  wsRepeat.send(JSON.stringify({ type: "auth_apple", idToken: signAppleJwt({ iss: "https://evil.example" }) }));
  assert.equal((await issErrP).code, "APPLE_ISS_MISMATCH");

  // 6) Forged signature rejected
  const { privateKey: wrongKey } = crypto.generateKeyPairSync("rsa", { modulusLength: 2048 });
  const sigErrP = waitForMsg(wsRepeat, (m) => m.type === "auth_error");
  wsRepeat.send(JSON.stringify({ type: "auth_apple", idToken: signAppleJwt({}, "apple-test-kid-1", wrongKey) }));
  assert.equal((await sigErrP).code, "APPLE_SIGNATURE_INVALID");

  // 7) Link second Apple ID to an existing Google account under SAME Player ID
  const wsG = new WebSocket(wsUrl);
  openSockets.push(wsG);
  await new Promise((r) => wsG.once("open", r));
  const gAuthP = waitForMsg(wsG, (m) => m.type === "auth_ok");
  wsG.send(JSON.stringify({ type: "auth", uid: "google_primary_for_apple", displayName: "GooglePlayer", providers: ["google.com"] }));
  const gAuth = await gAuthP;

  const secondAppleToken = signAppleJwt({ sub: "009999.second_apple_user.1111" });
  const linkedP = waitForMsg(wsG, (m) => m.type === "account_linked");
  wsG.send(JSON.stringify({ type: "link_apple", idToken: secondAppleToken }));
  const linked = await linkedP;
  assert.equal(linked.provider, "apple.com");
  assert.equal(linked.playerId, gAuth.playerId);
  assert.equal(linked.appleLinked, true);
  assert.ok(linked.authProviders.includes("google.com"));
  assert.ok(linked.authProviders.includes("apple.com"));

  // 8) Third user trying to link already-bound Apple ID is rejected (no duplicates!)
  const wsOther = new WebSocket(wsUrl);
  openSockets.push(wsOther);
  await new Promise((r) => wsOther.once("open", r));
  const oAuthP = waitForMsg(wsOther, (m) => m.type === "auth_ok");
  wsOther.send(JSON.stringify({ type: "auth", uid: "other_user_try_steal" }));
  await oAuthP;
  const dupErrP = waitForMsg(wsOther, (m) => m.type === "tx_rejected");
  wsOther.send(JSON.stringify({ type: "link_apple", idToken: secondAppleToken }));
  assert.equal((await dupErrP).code, "APPLE_ALREADY_LINKED");

  // 9) Overwriting Google player's bound Apple ID with a DIFFERENT Apple ID is rejected
  const diffErrP = waitForMsg(wsG, (m) => m.type === "tx_rejected");
  wsG.send(JSON.stringify({ type: "link_apple", idToken: signAppleJwt({ sub: "007777.third_apple_user.2222" }) }));
  assert.equal((await diffErrP).code, "DIFFERENT_APPLE_ALREADY_BOUND");

  // 10) Restart server -> signing in with secondAppleToken STILL resolves to Google player's exact Player ID
  openSockets.forEach((s) => s.terminate());
  openSockets.length = 0;
  app.httpServer.closeAllConnections?.();
  await app.close();

  const app2 = createServerApp({
    persist: true,
    dataDir: tmpDir,
    tickIntervalMs: 120,
    appleClientId: "com.aistudio.zombiesurvival3d.kqzmpw.service",
    fetchFn: mockAppleFetch,
  });
  await new Promise((resolve) => app2.httpServer.listen(0, "127.0.0.1", resolve));
  const wsAfter = new WebSocket(`ws://127.0.0.1:${app2.httpServer.address().port}`);
  t.after(async () => {
    wsAfter.terminate();
    app2.httpServer.closeAllConnections?.();
    await app2.close();
  });
  await new Promise((r) => wsAfter.once("open", r));
  const afterP = waitForMsg(wsAfter, (m) => m.type === "auth_ok");
  wsAfter.send(JSON.stringify({ type: "auth_apple", idToken: secondAppleToken }));
  const afterAuth = await afterP;
  assert.equal(afterAuth.playerId, gAuth.playerId);
  assert.equal(afterAuth.uid, "google_primary_for_apple");
});

test("link_facebook blocks overwriting a player's already-bound Facebook ID with a different Facebook profile", async (t) => {
  const mockFetch = async (url) => {
    const u = String(url);
    if (u.includes("debug_token")) {
      const fbId = u.includes("tok_fb_two") ? "2222222222" : "1111111111";
      return { ok: true, json: async () => ({ data: { is_valid: true, app_id: "123456789012345", user_id: fbId } }) };
    }
    const fbId = u.includes("tok_fb_two") ? "2222222222" : "1111111111";
    return { ok: true, json: async () => ({ id: fbId, name: `FBUser_${fbId}` }) };
  };
  const app = createServerApp({
    persist: false,
    tickIntervalMs: 120,
    facebookAppId: "123456789012345",
    facebookAppSecret: "server_only_test_secret",
    fetchFn: mockFetch,
  });
  await new Promise((resolve) => app.httpServer.listen(0, "127.0.0.1", resolve));
  const ws = new WebSocket(`ws://127.0.0.1:${app.httpServer.address().port}`);
  t.after(async () => {
    ws.terminate();
    app.httpServer.closeAllConnections?.();
    await app.close();
  });
  await new Promise((r) => ws.once("open", r));
  const authP = waitForMsg(ws, (m) => m.type === "auth_ok");
  ws.send(JSON.stringify({ type: "auth", uid: "google_with_fb_guard", providers: ["google.com"] }));
  const auth = await authP;

  const link1P = waitForMsg(ws, (m) => m.type === "account_linked");
  ws.send(JSON.stringify({ type: "link_facebook", accessToken: "tok_fb_one_123456789012345" }));
  const link1 = await link1P;
  assert.equal(link1.playerId, auth.playerId);
  assert.equal(link1.facebookId, "1111111111");

  const link2P = waitForMsg(ws, (m) => m.type === "tx_rejected");
  ws.send(JSON.stringify({ type: "link_facebook", accessToken: "tok_fb_two_123456789012345" }));
  const link2 = await link2P;
  assert.equal(link2.code, "DIFFERENT_FACEBOOK_ALREADY_BOUND");
});

test("tutorial progress persists across restart and claim_tutorial_reward is strictly one-time", async (t) => {
  const fs = require("fs");
  const os = require("os");
  const path = require("path");
  const tmpDir = fs.mkdtempSync(path.join(os.tmpdir(), "zs-tutorial-"));
  const app1 = createServerApp({ persist: true, dataDir: tmpDir, tickIntervalMs: 120 });
  await new Promise((resolve) => app1.httpServer.listen(0, "127.0.0.1", resolve));
  const ws1 = new WebSocket(`ws://127.0.0.1:${app1.httpServer.address().port}`);
  await new Promise((r) => ws1.once("open", r));

  const auth1P = waitForMsg(ws1, (m) => m.type === "auth_ok");
  ws1.send(JSON.stringify({ type: "auth", uid: "tut_new_player_01" }));
  const auth1 = await auth1P;
  assert.equal(auth1.tutorialStep, 0);
  assert.equal(auth1.tutorialCompleted, false);
  assert.equal(auth1.tutorialRewardClaimed, false);

  const progP = waitForMsg(ws1, (m) => m.type === "tutorial_progress_ok");
  ws1.send(JSON.stringify({ type: "update_tutorial_progress", step: 4, completed: false, skipped: false }));
  const prog = await progP;
  assert.equal(prog.tutorialStep, 4);

  // Attempting to regress step backwards must NOT overwrite higher progress
  const progBackP = waitForMsg(ws1, (m) => m.type === "tutorial_progress_ok");
  ws1.send(JSON.stringify({ type: "update_tutorial_progress", step: 1, completed: false, skipped: false }));
  const progBack = await progBackP;
  assert.equal(progBack.tutorialStep, 4);

  // Claim one-time tutorial reward (+500 cash / +10 gems)
  const rewardTx = "tx_tut_reward_01";
  const claim1P = waitForMsg(ws1, (m) => m.type === "tx_ok" && m.txId === rewardTx);
  ws1.send(JSON.stringify({ type: "claim_tutorial_reward", txId: rewardTx }));
  const claim1 = await claim1P;
  assert.equal(claim1.duplicate, false);
  assert.equal(claim1.cash, auth1.cash + 500);
  assert.equal(claim1.gems, auth1.gems + 10);
  assert.equal(claim1.tutorialCompleted, true);
  assert.equal(claim1.tutorialRewardClaimed, true);

  // Replaying identical txId deduplicates without minting extra currency
  const dupP = waitForMsg(ws1, (m) => m.type === "tx_ok" && m.txId === rewardTx);
  ws1.send(JSON.stringify({ type: "claim_tutorial_reward", txId: rewardTx }));
  const dup = await dupP;
  assert.equal(dup.duplicate, true);
  assert.equal(dup.cash, auth1.cash + 500);

  // Claiming again with a NEW txId is strictly rejected
  const rejP = waitForMsg(ws1, (m) => m.type === "tx_rejected" && m.txId === "tx_tut_reward_02");
  ws1.send(JSON.stringify({ type: "claim_tutorial_reward", txId: "tx_tut_reward_02" }));
  const rej = await rejP;
  assert.equal(rej.code, "TUTORIAL_REWARD_ALREADY_CLAIMED");

  ws1.terminate();
  app1.httpServer.closeAllConnections?.();
  await app1.close();

  // Restart fresh server -> verify tutorial flags & balances survive
  const app2 = createServerApp({ persist: true, dataDir: tmpDir, tickIntervalMs: 120 });
  await new Promise((resolve) => app2.httpServer.listen(0, "127.0.0.1", resolve));
  const ws2 = new WebSocket(`ws://127.0.0.1:${app2.httpServer.address().port}`);
  t.after(async () => {
    ws2.terminate();
    app2.httpServer.closeAllConnections?.();
    await app2.close();
  });
  await new Promise((r) => ws2.once("open", r));
  const auth2P = waitForMsg(ws2, (m) => m.type === "auth_ok");
  ws2.send(JSON.stringify({ type: "auth", uid: "tut_new_player_01" }));
  const auth2 = await auth2P;
  assert.equal(auth2.tutorialCompleted, true);
  assert.equal(auth2.tutorialRewardClaimed, true);
  assert.equal(auth2.cash, auth1.cash + 500);
  assert.equal(auth2.gems, auth1.gems + 10);
});


