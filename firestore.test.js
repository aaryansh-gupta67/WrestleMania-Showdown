const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_wrestler_123";
const BOB_UID = "bob_rival_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfilePayload(uid, timestamp = new Date(Date.now() - 1000)) {
  return {
    userId: uid,
    displayName: "Apex Predator",
    favoriteSuperstarId: "apex",
    matchesPlayed: 0,
    wins: 0,
    losses: 0,
    pinfallWins: 0,
    knockoutWins: 0,
    bestCombo: 0,
    totalDamageDealt: 0,
    currentWinStreak: 0,
    bestWinStreak: 0,
    createdAt: timestamp,
    updatedAt: timestamp,
  };
}

function validMatchPayload(timestamp = new Date(Date.now() - 1000)) {
  return {
    playerName: "APEX TITAN",
    opponentName: "KANE CORBIN",
    difficulty: "CONTENDER",
    playerWon: true,
    winMethod: "3-COUNT PINFALL",
    durationSeconds: 74,
    playerDamageDealt: 245,
    aiDamageDealt: 130,
    maxCombo: 4,
    nearFalls: 1,
    createdAt: timestamp,
    updatedAt: timestamp,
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

test("Unauthenticated user: denied all reads and writes on users and matches", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  await assertFails(unauthDb.collection("users").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("matches").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("matches")
      .doc("match_001")
      .set(validMatchPayload())
  );
});

test("Owner: create, partial update, and read UserCareerProfile succeeds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const profileRef = aliceDb.collection("users").doc(ALICE_UID);

  // Create without @DocumentId `id` field
  await assertSucceeds(profileRef.set(validProfilePayload(ALICE_UID, created)));
  await assertSucceeds(profileRef.get());

  // Partial update mirroring CareerRepository.recordCompletedMatch / updateFavoriteSuperstar
  await assertSucceeds(
    profileRef.update({
      favoriteSuperstarId: "spectre",
      matchesPlayed: 1,
      wins: 1,
      pinfallWins: 1,
      bestCombo: 4,
      totalDamageDealt: 245,
      currentWinStreak: 1,
      bestWinStreak: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Owner: profile validation blocks extra fields, immutable mutations, invalid enums, and future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const profileRef = aliceDb.collection("users").doc(ALICE_UID);

  // Reject `@DocumentId` id leak on create
  await assertFails(
    profileRef.set({
      ...validProfilePayload(ALICE_UID, created),
      id: ALICE_UID,
    })
  );

  // Reject mismatched userId
  await assertFails(
    profileRef.set({
      ...validProfilePayload(BOB_UID, created),
    })
  );

  // Reject unknown superstar ID
  await assertFails(
    profileRef.set({
      ...validProfilePayload(ALICE_UID, created),
      favoriteSuperstarId: "unknown_star",
    })
  );

  // Reject future createdAt timestamp
  await assertFails(
    profileRef.set(validProfilePayload(ALICE_UID, new Date(Date.now() + 60000)))
  );

  // Seed valid profile for update checks
  await assertSucceeds(profileRef.set(validProfilePayload(ALICE_UID, created)));

  // Reject immutable createdAt modification
  await assertFails(
    profileRef.update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable userId modification
  await assertFails(
    profileRef.update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field on update
  await assertFails(
    profileRef.update({
      adminFlag: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject oversized displayName (> 40 chars)
  await assertFails(
    profileRef.update({
      displayName: "X".repeat(41),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject negative wins
  await assertFails(
    profileRef.update({
      wins: -1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner: create match record, query matches subcollection, and update aiBreakdown succeeds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const matchesCol = aliceDb.collection("users").doc(ALICE_UID).collection("matches");

  // Query on empty subcollection must succeed (no `existing()` in `allow list`)
  await assertSucceeds(matchesCol.orderBy("createdAt", "desc").limit(20).get());

  // Create without optional aiBreakdown (omitted, not null) and without `id`
  const matchRef = matchesCol.doc("match_001");
  await assertSucceeds(matchRef.set(validMatchPayload(created)));

  // Partial update to attach Gemini Ringside Breakdown
  await assertSucceeds(
    matchRef.update({
      aiBreakdown: "Clinical grappling setup sealed the 3-count pinfall in 74s.",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Query chronological match history matching Kotlin CareerRepository.observeRecentMatches
  await assertSucceeds(matchesCol.orderBy("createdAt", "desc").limit(20).get());
});

test("MatchRecord validation rejects invalid fields, extra keys, and non-breakdown mutations", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const matchesCol = aliceDb.collection("users").doc(ALICE_UID).collection("matches");

  // Reject `@DocumentId` id field
  await assertFails(
    matchesCol.doc("match_bad_id").set({
      ...validMatchPayload(created),
      id: "match_bad_id",
    })
  );

  // Reject null aiBreakdown (Kotlin omits null optional fields)
  await assertFails(
    matchesCol.doc("match_null_ai").set({
      ...validMatchPayload(created),
      aiBreakdown: null,
    })
  );

  // Reject invalid difficulty enum
  await assertFails(
    matchesCol.doc("match_bad_diff").set({
      ...validMatchPayload(created),
      difficulty: "IMPOSSIBLE",
    })
  );

  // Reject invalid winMethod
  await assertFails(
    matchesCol.doc("match_bad_win").set({
      ...validMatchPayload(created),
      winMethod: "SUBMISSION",
    })
  );

  // Seed valid match for update checks
  const matchRef = matchesCol.doc("match_002");
  await assertSucceeds(matchRef.set(validMatchPayload(created)));

  // Reject tampering with score/win telemetry on update
  await assertFails(
    matchRef.update({
      playerWon: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject oversized aiBreakdown (> 1500 chars)
  await assertFails(
    matchRef.update({
      aiBreakdown: "A".repeat(1501),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user isolation: Alice cannot read, list, create, update, or delete Bob's data", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const adminDb = context.firestore();
    const ts = new Date(Date.now() - 10000);
    await adminDb.collection("users").doc(BOB_UID).set(validProfilePayload(BOB_UID, ts));
    await adminDb
      .collection("users")
      .doc(BOB_UID)
      .collection("matches")
      .doc("bob_match_1")
      .set(validMatchPayload(ts));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Top-level users listing must fail even for authenticated users
  await assertFails(aliceDb.collection("users").get());

  // Cross-user profile read/write/delete
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).set(validProfilePayload(BOB_UID))
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).update({
      displayName: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(aliceDb.collection("users").doc(BOB_UID).delete());

  // Cross-user matches subcollection read/list/write/delete
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("matches").get());
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("matches")
      .doc("bob_match_1")
      .get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("matches")
      .doc("alice_injected")
      .set(validMatchPayload())
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("matches")
      .doc("bob_match_1")
      .delete()
  );
});
