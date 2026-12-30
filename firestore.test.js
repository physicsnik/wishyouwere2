const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_001";
const BOB_UID = "bob_uid_002";
const MALLORY_UID = "mallory_uid_003";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfile(uid, ts) {
  return {
    userId: uid,
    travelerName: "Alice Explorer",
    passportNumber: "WYW-8492-1234",
    streakFreezes: 1,
    bonusTriviaPoints: 100,
    favoriteCardIds: ["pt-lisbon-alfama-tram-01"],
    cartoonStreakCount: 3,
    cartoonLastCompletedDate: "2026-12-30",
    wikimediaStreakCount: 1,
    useMiles: false,
    soundEnabled: true,
    themeStyleKey: "parchment",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validStamp(uid, cardId, modeKey, ts) {
  return {
    userId: uid,
    cardId,
    modeKey,
    bestScore: 950,
    bestDistanceKm: 42.5,
    lastPlayedDate: "2026-12-30",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validRoom(hostUid, ts) {
  return {
    hostId: hostUid,
    modeKey: "cartoon",
    seedCode: "AB12CD",
    status: "LOBBY",
    memberUids: [hostUid],
    players: {
      [hostUid]: {
        playerName: "Alice",
        hostRole: true,
        ready: true,
        finished: false,
        cardsCompleted: 0,
        totalScore: 0,
        avgDistanceKm: 0.0,
      },
    },
    createdAt: ts,
    updatedAt: ts,
  };
}

function validLeaderboardEntry(uid, boardKey, ts) {
  return {
    userId: uid,
    boardKey,
    displayName: "Alice Explorer",
    modeKey: "cartoon",
    issueNumber: 6,
    dateIso: "2026-12-30",
    totalScore: 4650,
    avgDistanceKm: 120.4,
    visibility: "public",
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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users are denied across all collections", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 2000);

  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, now)));
  await assertFails(db.collection("rooms").doc("4829").get());
  await assertFails(db.collection("rooms").doc("4829").set(validRoom(ALICE_UID, now)));
  await assertFails(
    db.collection("daily_leaderboards").doc("2026-12-30_cartoon").collection("entries")
      .where("visibility", "==", "public").get()
  );
});

test("UserProfile and Stamps: owner CRUD succeeds, cross-user and shadow fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, created)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Partial update allowed
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      travelerName: "Captain Alice",
      streakFreezes: 2,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable createdAt mutation fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Future timestamp fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Shadow field injection fails
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      ...validProfile(BOB_UID, created),
      isAdmin: true,
    })
  );

  // Cross-user profile access denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ travelerName: "Hacked" }));

  // Stamps subcollection
  const stampId = "cartoon_pt-lisbon-alfama-tram-01";
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("stamps").doc(stampId)
      .set(validStamp(ALICE_UID, "pt-lisbon-alfama-tram-01", "cartoon", created))
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("stamps").get()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("stamps").doc(stampId).update({
      bestScore: 990,
      bestDistanceKm: 12.0,
      lastPlayedDate: "2026-12-30",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("stamps").get()
  );
});

test("Online Rooms: create, join, per-player progress update, start, and tamper protection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const malloryDb = testEnv.authenticatedContext(MALLORY_UID).firestore();
  const created = new Date(Date.now() - 5000);

  // Alice hosts room 4829
  await assertSucceeds(aliceDb.collection("rooms").doc("4829").set(validRoom(ALICE_UID, created)));

  // Bob looks up room by exact PIN and joins
  await assertSucceeds(bobDb.collection("rooms").doc("4829").get());
  await assertSucceeds(
    bobDb.collection("rooms").doc("4829").update({
      memberUids: [ALICE_UID, BOB_UID],
      [`players.${BOB_UID}`]: {
        playerName: "Bob",
        hostRole: false,
        ready: false,
        finished: false,
        cardsCompleted: 0,
        totalScore: 0,
        avgDistanceKm: 0.0,
      },
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Bob marks himself ready
  await assertSucceeds(
    bobDb.collection("rooms").doc("4829").update({
      [`players.${BOB_UID}`]: {
        playerName: "Bob",
        hostRole: false,
        ready: true,
        finished: false,
        cardsCompleted: 0,
        totalScore: 0,
        avgDistanceKm: 0.0,
      },
      updatedAt: new Date(Date.now() - 1500),
    })
  );

  // Bob CANNOT tamper with Alice's player entry
  await assertFails(
    bobDb.collection("rooms").doc("4829").update({
      [`players.${ALICE_UID}`]: {
        playerName: "Alice",
        hostRole: true,
        ready: true,
        finished: false,
        cardsCompleted: 5,
        totalScore: 0,
        avgDistanceKm: 9999.0,
      },
      updatedAt: new Date(Date.now() - 1200),
    })
  );

  // Bob CANNOT start the room (only host can)
  await assertFails(
    bobDb.collection("rooms").doc("4829").update({
      status: "PLAYING",
      updatedAt: new Date(Date.now() - 1200),
    })
  );

  // Host starts the room
  await assertSucceeds(
    aliceDb.collection("rooms").doc("4829").update({
      status: "PLAYING",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Mallory CANNOT join after game started
  await assertFails(
    malloryDb.collection("rooms").doc("4829").update({
      memberUids: [ALICE_UID, BOB_UID, MALLORY_UID],
      [`players.${MALLORY_UID}`]: {
        playerName: "Mallory",
        hostRole: false,
        ready: false,
        finished: false,
        cardsCompleted: 0,
        totalScore: 0,
        avgDistanceKm: 0.0,
      },
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // Bob submits his own score during PLAYING
  await assertSucceeds(
    bobDb.collection("rooms").doc("4829").update({
      [`players.${BOB_UID}`]: {
        playerName: "Bob",
        hostRole: false,
        ready: true,
        finished: true,
        cardsCompleted: 5,
        totalScore: 4120,
        avgDistanceKm: 230.5,
      },
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Unfiltered room list query rejected; member-filtered list succeeds
  await assertFails(aliceDb.collection("rooms").get());
  await assertSucceeds(
    aliceDb.collection("rooms").where("memberUids", "array-contains", ALICE_UID).get()
  );

  // Terminal FINISHED lock prevents subsequent edits
  await assertSucceeds(
    aliceDb.collection("rooms").doc("4829").update({
      status: "FINISHED",
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(
    bobDb.collection("rooms").doc("4829").update({
      [`players.${BOB_UID}`]: {
        playerName: "Bob",
        hostRole: false,
        ready: true,
        finished: true,
        cardsCompleted: 5,
        totalScore: 5000,
        avgDistanceKm: 1.0,
      },
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Daily Leaderboard: signed-in public query succeeds, owner-only write enforced", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const boardKey = "2026-12-30_cartoon";

  await assertSucceeds(
    aliceDb.collection("daily_leaderboards").doc(boardKey).collection("entries").doc(ALICE_UID)
      .set(validLeaderboardEntry(ALICE_UID, boardKey, created))
  );

  // Bob can read filtered public leaderboard
  await assertSucceeds(
    bobDb.collection("daily_leaderboards").doc(boardKey).collection("entries")
      .where("visibility", "==", "public").get()
  );

  // Unfiltered list query denied
  await assertFails(
    bobDb.collection("daily_leaderboards").doc(boardKey).collection("entries").get()
  );

  // Bob cannot overwrite Alice's score
  await assertFails(
    bobDb.collection("daily_leaderboards").doc(boardKey).collection("entries").doc(ALICE_UID)
      .update({ totalScore: 10, updatedAt: new Date(Date.now() - 1000) })
  );

  // Alice can update her own score
  await assertSucceeds(
    aliceDb.collection("daily_leaderboards").doc(boardKey).collection("entries").doc(ALICE_UID)
      .update({
        displayName: "Captain Alice",
        totalScore: 4820,
        avgDistanceKm: 88.2,
        updatedAt: new Date(Date.now() - 1000),
      })
  );
});
