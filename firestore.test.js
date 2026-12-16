const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfilePayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 5000);
  return {
    userId: uid,
    displayName: "Prism Player",
    email: "player@example.com",
    coins: 250,
    highScore: 0,
    gamesPlayed: 0,
    linesCleared: 0,
    bestCombo: 0,
    dailyStreak: 0,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validLeaderboardPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 5000);
  return {
    userId: uid,
    displayName: "Prism Player",
    highScore: 1200,
    bestCombo: 3,
    linesCleared: 14,
    createdAt: now,
    updatedAt: now,
    ...overrides,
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

test("Unauthenticated user: denied all reads and writes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .set(validProfilePayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("leaderboard").where("highScore", ">=", 0).get()
  );
});

test("User profile: owner create, game sync, power-up spend, and daily claim succeed; tampering fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const aliceRef = aliceDb.collection("users").doc(ALICE_UID);

  // Reject profile creation with inflated starter coins or extra @DocumentId field
  await assertFails(
    aliceRef.set(validProfilePayload(ALICE_UID, { coins: 99999 }))
  );
  await assertFails(
    aliceRef.set(validProfilePayload(ALICE_UID, { id: ALICE_UID }))
  );

  // Valid initial profile creation
  await assertSucceeds(aliceRef.set(validProfilePayload(ALICE_UID)));

  // Reject listing /users collection (PII protection)
  await assertFails(aliceDb.collection("users").get());

  // Valid game progress sync (bounded coin reward)
  await assertSucceeds(
    aliceRef.update({
      highScore: 1500,
      gamesPlayed: 1,
      linesCleared: 12,
      bestCombo: 4,
      coins: 320,
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Reject tampered coin injection > 500 on game sync
  await assertFails(
    aliceRef.update({
      highScore: 2000,
      gamesPlayed: 2,
      linesCleared: 20,
      bestCombo: 5,
      coins: 50000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Valid power-up spend
  await assertSucceeds(
    aliceRef.update({
      coins: 270,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Valid first daily reward claim
  await assertSucceeds(
    aliceRef.update({
      coins: 370,
      dailyStreak: 1,
      lastDailyClaimAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immediate second daily claim within 20h cooldown must fail
  await assertFails(
    aliceRef.update({
      coins: 520,
      dailyStreak: 2,
      lastDailyClaimAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("User isolation: Bob cannot read or mutate Alice profile or purchases", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("users")
      .doc(ALICE_UID)
      .set(validProfilePayload(ALICE_UID));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .update({ coins: 10, updatedAt: new Date(Date.now() - 1000) })
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("purchases")
      .doc("tok_abc1234567890123")
      .set({
        userId: ALICE_UID,
        productId: "prism_coins_100",
        orderId: "GPA.1234",
        purchaseTokenHash: "abcdef0123456789abcdef",
        coinsGranted: 500,
        priceTierUsd: "$1.00",
        createdAt: new Date(Date.now() - 1000),
      })
  );
});

test("Purchases subcollection: valid immutable Play purchase succeeds; update/delete/invalid product fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const purchaseRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("purchases")
    .doc("tok_abc1234567890123");

  // Unknown productId must fail
  await assertFails(
    purchaseRef.set({
      userId: ALICE_UID,
      productId: "fake_product",
      orderId: "GPA.1234-5678",
      purchaseTokenHash: "abcdef0123456789abcdef",
      coinsGranted: 500,
      priceTierUsd: "$1.00",
      createdAt: new Date(Date.now() - 1000),
    })
  );

  // Valid purchase record succeeds
  await assertSucceeds(
    purchaseRef.set({
      userId: ALICE_UID,
      productId: "prism_coins_421",
      orderId: "GPA.1234-5678",
      purchaseTokenHash: "abcdef0123456789abcdef",
      coinsGranted: 3200,
      priceTierUsd: "$4.21",
      createdAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable: updates and deletes must fail
  await assertFails(purchaseRef.update({ coinsGranted: 99999 }));
  await assertFails(purchaseRef.delete());
});

test("Leaderboard: signed-in query with highScore >= 0 succeeds; unfiltered query or score downgrade fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb
      .collection("leaderboard")
      .doc(ALICE_UID)
      .set(validLeaderboardPayload(ALICE_UID))
  );

  // Matches Kotlin query: whereGreaterThanOrEqualTo("highScore", 0).orderBy("highScore", DESC).limit(50)
  await assertSucceeds(
    bobDb
      .collection("leaderboard")
      .where("highScore", ">=", 0)
      .orderBy("highScore", "desc")
      .limit(50)
      .get()
  );

  // Unfiltered list query without highScore >= 0 constraint must fail
  await assertFails(bobDb.collection("leaderboard").get());

  // Bob cannot overwrite Alice's leaderboard entry
  await assertFails(
    bobDb
      .collection("leaderboard")
      .doc(ALICE_UID)
      .update({
        highScore: 999999,
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  // Alice cannot downgrade her own highScore
  await assertFails(
    aliceDb
      .collection("leaderboard")
      .doc(ALICE_UID)
      .update({
        highScore: 100,
        updatedAt: new Date(Date.now() - 1000),
      })
  );
});

test("User identity update: owner can customize username and email within bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const aliceRef = aliceDb.collection("users").doc(ALICE_UID);
  const leaderRef = aliceDb.collection("leaderboard").doc(ALICE_UID);

  await assertSucceeds(aliceRef.set(validProfilePayload(ALICE_UID)));
  await assertSucceeds(leaderRef.set(validLeaderboardPayload(ALICE_UID)));

  await assertSucceeds(
    aliceRef.update({
      displayName: "CrystalMaster99",
      email: "mdalamin20w@gmail.com",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    leaderRef.update({
      displayName: "CrystalMaster99",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Oversized username (>50 chars) must fail
  await assertFails(
    aliceRef.update({
      displayName: "x".repeat(55),
      email: "mdalamin20w@gmail.com",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

