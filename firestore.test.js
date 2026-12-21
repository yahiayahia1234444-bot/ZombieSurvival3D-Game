const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";
const CHARLIE_UID = "charlie_789";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfile(uid, ts) {
  return {
    userId: uid,
    displayName: "Survivor",
    selectedGender: "BOY",
    cash: 600,
    gems: 8,
    highestStage: 1,
    clearedStages: [],
    bossDefeatedStages: [],
    ownedWeapons: ["RED9"],
    equippedWeapon: "RED9",
    weaponUpgrades: { RED9: { DAMAGE: 1, FIRE_RATE: 1, MAG_SIZE: 1, RELOAD_SPEED: 1 } },
    backpackTier: 1,
    medkits: 3,
    grenades: 2,
    ammoReserve: { RED9: 84 },
    scrap: 8,
    gunpowder: 6,
    herbs: 5,
    electronics: 3,
    rareParts: 0,
    treasures: {},
    achievements: [],
    dailyStreak: 0,
    lastDailyClaimDay: 0,
    totalKills: 0,
    bossesDefeated: 0,
    pvpWins: 0,
    pvpScore: 0,
    graphicsQuality: "MEDIUM",
    soundEnabled: true,
    vibrationEnabled: true,
    language: "AR",
    createdAt: ts,
    updatedAt: ts,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated user denied access to players and rooms", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("players").doc(ALICE_UID).get());
  await assertFails(unauth.collection("rooms").where("status", "==", "WAITING").get());
});

test("Player profile create, partial update, cross-user denial, and immutable guards", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("players").doc(ALICE_UID).set(validProfile(ALICE_UID, created))
  );

  // Cross-user read/write blocked
  await assertFails(bobDb.collection("players").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("players").doc(ALICE_UID).update({ cash: 99999 }));

  // Owner valid partial update
  await assertSucceeds(
    aliceDb.collection("players").doc(ALICE_UID).update({
      cash: 850,
      totalKills: 12,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("players").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection("players").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Online room create, list waiting, join, start, sync state, and terminal locking", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Alice creates a WAITING Co-op room
  await assertSucceeds(
    aliceDb.collection("rooms").doc("room_1").set({
      hostId: ALICE_UID,
      hostName: "Alice",
      mode: "COOP",
      pvpFormat: "SOLO",
      stageNumber: 1,
      zoneId: "ABANDONED_CITY",
      status: "WAITING",
      memberUids: [ALICE_UID],
      memberNames: { [ALICE_UID]: "Alice" },
      maxPlayers: 4,
      waveNumber: 1,
      sharedScore: 0,
      winnerUid: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Bob can list waiting rooms (aligned with Kotlin query)
  await assertSucceeds(bobDb.collection("rooms").where("status", "==", "WAITING").get());
  // Unfiltered room list must fail
  await assertFails(bobDb.collection("rooms").get());

  // Bob joins
  await assertSucceeds(
    bobDb.collection("rooms").doc("room_1").update({
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Alice starts the match
  await assertSucceeds(
    aliceDb.collection("rooms").doc("room_1").update({
      status: "PLAYING",
      updatedAt: new Date(Date.now() - 1500),
    })
  );

  // Non-member Charlie cannot read active PLAYING room
  await assertFails(charlieDb.collection("rooms").doc("room_1").get());

  // Alice writes her player state
  await assertSucceeds(
    aliceDb.collection("rooms").doc("room_1").collection("states").doc(ALICE_UID).set({
      userId: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      displayName: "Alice",
      gender: "GIRL",
      equippedWeapon: "RED9",
      team: "A",
      x: 1.5,
      y: 0.0,
      z: -3.2,
      yaw: 45.0,
      hp: 100,
      maxHp: 100,
      score: 120,
      kills: 4,
      alive: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob can query room states containing his UID
  await assertSucceeds(
    bobDb.collection("rooms").doc("room_1").collection("states")
      .where("memberUids", "array-contains", BOB_UID)
      .get()
  );

  // Charlie cannot read states
  await assertFails(
    charlieDb.collection("rooms").doc("room_1").collection("states")
      .where("memberUids", "array-contains", BOB_UID)
      .get()
  );

  // Finish match (terminal state)
  await assertSucceeds(
    aliceDb.collection("rooms").doc("room_1").update({
      status: "FINISHED",
      winnerUid: ALICE_UID,
      sharedScore: 450,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Terminal state lock prevents further updates
  await assertFails(
    aliceDb.collection("rooms").doc("room_1").update({
      sharedScore: 9999,
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Room events validate AMMO_GIFT and PVP_HIT and reject unknown kinds or non-members", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const ts = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("rooms").doc("room_pvp").collection("events").doc("ev_ammo").set({
      senderId: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      kind: "AMMO_GIFT",
      targetId: "",
      amount: 12,
      createdAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("rooms").doc("room_pvp").collection("events").doc("ev_pvp").set({
      senderId: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      kind: "PVP_HIT",
      targetId: BOB_UID,
      amount: 18,
      createdAt: ts,
    })
  );

  await assertSucceeds(
    bobDb.collection("rooms").doc("room_pvp").collection("events")
      .where("memberUids", "array-contains", BOB_UID)
      .get()
  );

  // Unknown kind rejected
  await assertFails(
    aliceDb.collection("rooms").doc("room_pvp").collection("events").doc("ev_bad").set({
      senderId: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      kind: "CHEAT_SPAWN",
      targetId: BOB_UID,
      amount: 9999,
      createdAt: ts,
    })
  );

  // Non-member cannot read events
  await assertFails(
    charlieDb.collection("rooms").doc("room_pvp").collection("events").doc("ev_pvp").get()
  );
});
