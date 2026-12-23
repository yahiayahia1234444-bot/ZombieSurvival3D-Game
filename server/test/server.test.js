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
