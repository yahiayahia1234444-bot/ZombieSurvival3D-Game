const test = require("node:test");
const assert = require("node:assert/strict");
const WebSocket = require("ws");
const { createServerApp } = require("../index");

function waitForMsg(ws, predicate, timeoutMs = 4000) {
  return new Promise((resolve, reject) => {
    const timer = setTimeout(() => {
      ws.off("message", onMsg);
      reject(new Error("Timed out waiting for WS message"));
    }, timeoutMs);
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

async function openAuthed(wsUrl, uid, displayName, extra = {}) {
  const ws = new WebSocket(wsUrl);
  await new Promise((r) => ws.once("open", r));
  const authP = waitForMsg(ws, (m) => m.type === "auth_ok");
  ws.send(JSON.stringify({ type: "auth", uid, displayName, ...extra }));
  const auth = await authP;
  return { ws, auth };
}

test("public room browser, live broadcasts, search filters, private PIN & invite-only rooms", async (t) => {
  const app = createServerApp({ persist: false, tickIntervalMs: 120, disconnectGraceMs: 400 });
  await new Promise((resolve) => app.httpServer.listen(0, "127.0.0.1", resolve));
  const port = app.httpServer.address().port;
  const baseUrl = `http://127.0.0.1:${port}`;
  const wsUrl = `ws://127.0.0.1:${port}`;
  const clients = [];
  t.after(async () => {
    clients.forEach((c) => { try { c.ws.terminate(); } catch {} });
    app.httpServer.closeAllConnections?.();
    await app.close();
  });

  const host = await openAuthed(wsUrl, "ub_host", "HostHero");
  const browser = await openAuthed(wsUrl, "ub_browser", "ScoutViewer");
  const outsider = await openAuthed(wsUrl, "ub_outsider", "Outsider");
  const invited = await openAuthed(wsUrl, "ub_invited", "InvitedPal");
  clients.push(host, browser, outsider, invited);

  // Add friend so invite works
  const fAddP = waitForMsg(host.ws, (m) => m.type === "friend_added");
  host.ws.send(JSON.stringify({ type: "add_friend", friendCode: invited.auth.friendCode }));
  await fAddP;

  // 1. Create public PVP 2v2 room -> browser receives live rooms_list_updated
  const livePubP = waitForMsg(browser.ws, (m) => m.type === "rooms_list_updated" && m.rooms.some((r) => r.roomName === "Alpha Arena"));
  const pubRoomP = waitForMsg(host.ws, (m) => m.type === "room_snapshot" && m.roomName === "Alpha Arena");
  host.ws.send(JSON.stringify({
    type: "create_room",
    roomName: "Alpha Arena",
    region: "eu-west",
    mode: "PVP",
    pvpFormat: "2V2",
    isPublic: true,
    minPlayersToStart: 2,
  }));
  const [pubRoom] = await Promise.all([pubRoomP, livePubP]);
  assert.equal(pubRoom.maxPlayers, 4);
  assert.equal(pubRoom.minPlayersToStart, 2);
  assert.equal(pubRoom.hasPassword, false);

  // HTTP GET /api/rooms filters work
  const allHttp = await fetch(`${baseUrl}/api/rooms`).then((r) => r.json());
  assert.equal(allHttp.rooms.length, 1);
  assert.equal(allHttp.rooms[0].roomName, "Alpha Arena");
  assert.equal("accessCodeHash" in allHttp.rooms[0], false);
  const filteredEmpty = await fetch(`${baseUrl}/api/rooms?mode=COOP`).then((r) => r.json());
  assert.equal(filteredEmpty.rooms.length, 0);
  const filteredHit = await fetch(`${baseUrl}/api/rooms?mode=PVP&format=2V2&q=alpha`).then((r) => r.json());
  assert.equal(filteredHit.rooms.length, 1);

  // 2. Host creates private PIN + INVITE_ONLY room (leaves public room)
  const privRoomP = waitForMsg(host.ws, (m) => m.type === "room_snapshot" && m.roomName === "Secret Squad");
  host.ws.send(JSON.stringify({
    type: "create_room",
    roomName: "Secret Squad",
    region: "eu-west",
    mode: "COOP",
    isPublic: false,
    joinPolicy: "INVITE_ONLY",
    password: "4321",
    minPlayersToStart: 1,
  }));
  const privRoom = await privRoomP;
  assert.equal(privRoom.hasPassword, true);
  assert.equal(privRoom.joinPolicy, "INVITE_ONLY");
  assert.equal("accessCodeHash" in privRoom, false);

  // Outsider must NOT see private room in HTTP or WS list_rooms
  const outHttp = await fetch(`${baseUrl}/api/rooms`).then((r) => r.json());
  assert.equal(outHttp.rooms.some((r) => r.roomId === privRoom.roomId), false);
  const outListP = waitForMsg(outsider.ws, (m) => m.type === "rooms_list");
  outsider.ws.send(JSON.stringify({ type: "list_rooms", mode: "ALL" }));
  const outList = await outListP;
  assert.equal(outList.rooms.some((r) => r.roomId === privRoom.roomId), false);

  // Outsider attempting to join by roomId without invite -> INVITE_ONLY
  const invOnlyErrP = waitForMsg(outsider.ws, (m) => m.type === "error" && m.code === "INVITE_ONLY");
  outsider.ws.send(JSON.stringify({ type: "join_room", roomId: privRoom.roomId, name: "Outsider" }));
  await invOnlyErrP;

  // Outsider attempting with inviteCode but WRONG PIN -> WRONG_PASSWORD
  const wrongPinP = waitForMsg(outsider.ws, (m) => m.type === "error" && m.code === "WRONG_PASSWORD");
  outsider.ws.send(JSON.stringify({ type: "join_room", inviteCode: privRoom.inviteCode, password: "0000" }));
  await wrongPinP;

  // Outsider with inviteCode + RIGHT PIN -> joins cleanly
  const okJoinP = waitForMsg(outsider.ws, (m) => m.type === "room_snapshot" && m.players.length === 2);
  outsider.ws.send(JSON.stringify({ type: "join_room", inviteCode: privRoom.inviteCode, password: "4321" }));
  await okJoinP;

  // Host invites friend directly -> friend accepts via respond_invite & bypasses PIN
  const invRecvP = waitForMsg(invited.ws, (m) => m.type === "room_invite_received");
  host.ws.send(JSON.stringify({ type: "invite_friend", targetUid: "ub_invited" }));
  const invMsg = await invRecvP;

  const invJoinP = waitForMsg(invited.ws, (m) => m.type === "room_snapshot" && m.players.length === 3);
  invited.ws.send(JSON.stringify({ type: "respond_invite", inviteId: invMsg.inviteId, accept: true }));
  await invJoinP;
});

test("PVP 2v2 manual switch_team preserved, start before full with zero bots, sync & reconnect", async (t) => {
  const app = createServerApp({ persist: false, tickIntervalMs: 120, disconnectGraceMs: 800 });
  await new Promise((resolve) => app.httpServer.listen(0, "127.0.0.1", resolve));
  const wsUrl = `ws://127.0.0.1:${app.httpServer.address().port}`;
  const clients = [];
  t.after(async () => {
    clients.forEach((c) => { try { c.ws.terminate(); } catch {} });
    app.httpServer.closeAllConnections?.();
    await app.close();
  });

  const p1 = await openAuthed(wsUrl, "sync_p1", "P1", { selectedCharacter: "CYBER_VANGUARD" });
  const p2 = await openAuthed(wsUrl, "sync_p2", "P2", { selectedCharacter: "KAREEM_SWAT" });
  const p3 = await openAuthed(wsUrl, "sync_p3", "P3", { selectedCharacter: "TARIQ_MEDIC" });
  clients.push(p1, p2, p3);

  // Give p1 cash & buy SHOTGUN for back-weapon sync test
  const clrP = waitForMsg(p1.ws, (m) => m.type === "stage_reward");
  p1.ws.send(JSON.stringify({ type: "stage_clear", stage: 1 }));
  await clrP;
  const buyP = waitForMsg(p1.ws, (m) => m.type === "tx_ok" && m.action === "buy_weapon");
  p1.ws.send(JSON.stringify({ type: "buy_weapon", weaponId: "SHOTGUN", specialOffer: true }));
  await buyP;

  // Create PVP 2v2 room with minPlayersToStart = 2
  const r1P = waitForMsg(p1.ws, (m) => m.type === "room_snapshot");
  p1.ws.send(JSON.stringify({
    type: "create_room",
    roomName: "Tactical 2v2",
    mode: "PVP",
    pvpFormat: "2V2",
    minPlayersToStart: 2,
  }));
  const room = await r1P;

  // Cannot start with only 1 player -> MIN_PLAYERS_NOT_MET
  const minErrP = waitForMsg(p1.ws, (m) => m.type === "error" && m.code === "MIN_PLAYERS_NOT_MET");
  p1.ws.send(JSON.stringify({ type: "start_room" }));
  await minErrP;

  // Join P2 and P3 (room has 3/4 players — NOT full!)
  const j2P = waitForMsg(p2.ws, (m) => m.type === "room_snapshot" && m.players.length === 2);
  p2.ws.send(JSON.stringify({ type: "join_room", inviteCode: room.inviteCode }));
  await j2P;
  const j3P = waitForMsg(p3.ws, (m) => m.type === "room_snapshot" && m.players.length === 3);
  p3.ws.send(JSON.stringify({ type: "join_room", inviteCode: room.inviteCode }));
  const snap3 = await j3P;

  // Team A currently has [sync_p1, sync_p3] (FULL at 2/2) and Team B has [sync_p2] (1/2)
  // Verify TEAM_FULL rejection when p2 attempts to switch into full Team A
  const fullTeamErrP = waitForMsg(p2.ws, (m) => m.type === "error" && m.code === "TEAM_FULL");
  p2.ws.send(JSON.stringify({ type: "switch_team", team: "A" }));
  await fullTeamErrP;

  // Now move p1 to Team B (open slot) -> Team A: [p3], Team B: [p1, p2]
  const swP1 = waitForMsg(p1.ws, (m) => m.type === "room_snapshot" && m.players.find((p) => p.uid === "sync_p1")?.team === "B");
  p1.ws.send(JSON.stringify({ type: "switch_team", team: "B" }));
  await swP1;

  // Toggle ready on P2 (true -> false)
  const rTrue = waitForMsg(p1.ws, (m) => m.type === "room_snapshot" && m.players.find((p) => p.uid === "sync_p2")?.ready === true);
  p2.ws.send(JSON.stringify({ type: "set_ready", ready: true }));
  await rTrue;
  const rFalse = waitForMsg(p1.ws, (m) => m.type === "room_snapshot" && m.players.find((p) => p.uid === "sync_p2")?.ready === false);
  p2.ws.send(JSON.stringify({ type: "set_ready", ready: false }));
  await rFalse;

  // Start match BEFORE room is full (3/4 players, 0 fake bots, preserves manual team choices!)
  const startP = waitForMsg(p1.ws, (m) => m.type === "room_snapshot" && m.status === "PLAYING");
  p1.ws.send(JSON.stringify({ type: "start_room" }));
  const started = await startP;
  assert.equal(started.players.length, 3);
  assert.equal(started.zombies.length, 0);
  assert.equal(started.players.find((p) => p.uid === "sync_p1").team, "B");
  assert.equal(started.players.find((p) => p.uid === "sync_p2").team, "B");
  assert.equal(started.players.find((p) => p.uid === "sync_p3").team, "A");

  // Sync player_state (pos, yaw, hp, primary + secondary back weapon, animState)
  const movedP = waitForMsg(p2.ws, (m) => m.type === "player_moved" && m.uid === "sync_p1");
  p1.ws.send(JSON.stringify({
    type: "player_state",
    x: 4.5,
    y: 0.2,
    z: -6.25,
    yaw: 90,
    hp: 87,
    weaponId: "SHOTGUN",
    secondaryWeaponSlot: "RED9",
    animState: "CROUCH",
  }));
  const moved = await movedP;
  assert.equal(moved.x, 4.5);
  assert.equal(moved.z, -6.25);
  assert.equal(moved.hp, 87);
  assert.equal(moved.weaponId, "SHOTGUN");
  assert.equal(moved.secondaryWeaponSlot, "RED9");
  assert.equal(moved.animState, "CROUCH");
  assert.equal(moved.characterId, "CYBER_VANGUARD");

  // Reconnect P1 within grace period -> preserves state & HP & position with NO duplicate
  const discP = waitForMsg(p2.ws, (m) => m.type === "player_disconnected" && m.uid === "sync_p1");
  p1.ws.close();
  await discP;

  const p1Re = await openAuthed(wsUrl, "sync_p1", "P1", { sessionToken: p1.auth.sessionToken });
  clients.push(p1Re);
  const reJoinP = waitForMsg(p1Re.ws, (m) => m.type === "room_snapshot");
  p1Re.ws.send(JSON.stringify({ type: "join_room", inviteCode: room.inviteCode }));
  const reSnap = await reJoinP;
  assert.equal(reSnap.players.length, 3);
  const me = reSnap.players.find((p) => p.uid === "sync_p1");
  assert.equal(me.connected, true);
  assert.equal(me.hp, 87);
  assert.equal(me.x, 4.5);
  assert.equal(me.secondaryWeaponSlot, "RED9");
});

test("POST /api/ai-voice handles unconfigured 503, empty 400, Gemini AR/FR/EN, and OpenAI key", async (t) => {
  const prevG = process.env.GEMINI_API_KEY;
  const prevO = process.env.OPENAI_API_KEY;
  t.after(() => {
    if (prevG === undefined) delete process.env.GEMINI_API_KEY; else process.env.GEMINI_API_KEY = prevG;
    if (prevO === undefined) delete process.env.OPENAI_API_KEY; else process.env.OPENAI_API_KEY = prevO;
  });

  const calls = [];
  const mockFetch = async (url, opts) => {
    calls.push({ url, body: opts?.body ? JSON.parse(opts.body) : null });
    if (url.includes("generativelanguage.googleapis.com")) {
      return {
        ok: true,
        json: async () => ({
          candidates: [{ content: { parts: [{ text: "Gemini OK reply" }] } }],
        }),
      };
    }
    if (url.includes("api.openai.com")) {
      return {
        ok: true,
        json: async () => ({
          choices: [{ message: { content: "OpenAI OK reply" } }],
        }),
      };
    }
    return { ok: false, json: async () => ({}) };
  };

  const app = createServerApp({ persist: false, fetchFn: mockFetch });
  await new Promise((resolve) => app.httpServer.listen(0, "127.0.0.1", resolve));
  const baseUrl = `http://127.0.0.1:${app.httpServer.address().port}`;
  t.after(async () => {
    app.httpServer.closeAllConnections?.();
    await app.close();
  });

  // 1. No keys -> 503 clean fallback signal
  delete process.env.GEMINI_API_KEY;
  delete process.env.OPENAI_API_KEY;
  const r503 = await fetch(`${baseUrl}/api/ai-voice`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ query: "مرحباً", lang: "AR" }),
  });
  assert.equal(r503.status, 503);
  const j503 = await r503.json();
  assert.equal(j503.code, "AI_VOICE_NOT_CONFIGURED");

  // 2. Gemini key -> AR, FR, EN routed to Gemini
  process.env.GEMINI_API_KEY = "test_gemini_key_unit";
  const r400 = await fetch(`${baseUrl}/api/ai-voice`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ query: "   ", lang: "EN" }),
  });
  assert.equal(r400.status, 400);

  for (const [lang, query] of [["AR", "كيف أشتري سلاح؟"], ["FR", "Comment recharger ?"], ["EN", "How do I heal?"]]) {
    const r = await fetch(`${baseUrl}/api/ai-voice`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ query, lang, context: { hp: 80 } }),
    });
    assert.equal(r.status, 200);
    const j = await r.json();
    assert.equal(j.ok, true);
    assert.equal(j.lang, lang);
    assert.equal(j.source, "ONLINE_AI");
    assert.equal(j.reply, "Gemini OK reply");
  }
  assert.ok(calls.filter((c) => c.url.includes("generativelanguage")).length === 3);

  // 3. Only OPENAI_API_KEY -> routed to OpenAI endpoint
  delete process.env.GEMINI_API_KEY;
  process.env.OPENAI_API_KEY = "test_openai_key_unit";
  const rOai = await fetch(`${baseUrl}/api/ai-voice`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ query: "Hello!", lang: "EN" }),
  });
  assert.equal(rOai.status, 200);
  const jOai = await rOai.json();
  assert.equal(jOai.reply, "OpenAI OK reply");
  assert.ok(calls.some((c) => c.url.includes("api.openai.com")));
});
