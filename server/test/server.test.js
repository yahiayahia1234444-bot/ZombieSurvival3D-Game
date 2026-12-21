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

test("multiplayer server auth, economy, invite rooms, zombie sync & replay rule", async () => {
  const app = createServerApp({ persist: false, tickIntervalMs: 80, disconnectGraceMs: 250 });
  await new Promise((resolve) => app.httpServer.listen(0, "127.0.0.1", resolve));
  const addr = app.httpServer.address();
  const baseUrl = `http://127.0.0.1:${addr.port}`;
  const wsUrl = `ws://127.0.0.1:${addr.port}`;

  // Health & regions HTTP endpoints
  const health = await fetch(`${baseUrl}/health`).then((r) => r.json());
  assert.equal(health.ok, true);
  assert.deepEqual(health.regions, REGIONS);
  assert.equal(Object.keys(WEAPON_PRICES).length, 10);

  const ws1 = new WebSocket(wsUrl);
  const ws2 = new WebSocket(wsUrl);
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

  ws1.close();
  ws2.close();
  await app.close();
});
