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

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfilePayload(uid, now = new Date(Date.now() - 5000)) {
  return {
    userId: uid,
    displayName: "NovaPlayer",
    highScore: 0,
    bestWave: 1,
    gems: 100,
    totalBlocksBroken: 0,
    gamesPlayed: 0,
    proPass: false,
    selectedSkin: "cyan",
    unlockedSkins: ["cyan"],
    dailyClaimCount: 0,
    lastDailyClaimEpochDay: 0,
    claimedQuests: [],
    createdAt: now,
    updatedAt: now,
  };
}

function validRunPayload(uid, now = new Date(Date.now() - 2000)) {
  return {
    userId: uid,
    score: 2450,
    wave: 12,
    blocksBroken: 64,
    maxCombo: 9,
    gemsEarned: 28,
    skinUsed: "cyan",
    createdAt: now,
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

test("Unauthenticated user cannot read or write profiles or runs", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("runs").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("runs")
      .doc("run_1")
      .set(validRunPayload(ALICE_UID))
  );
});

test("Owner can create, read, and partially update own profile", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const profileRef = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(profileRef.set(validProfilePayload(ALICE_UID)));
  await assertSucceeds(profileRef.get());

  await assertSucceeds(
    profileRef.update({
      highScore: 3500,
      bestWave: 14,
      gems: 160,
      totalBlocksBroken: 80,
      gamesPlayed: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    profileRef.update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field / shadow update
  await assertFails(
    profileRef.update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject @DocumentId `id` field inside payload
  await assertFails(
    aliceDb
      .collection("users")
      .doc("alice_other")
      .set({
        id: "alice_other",
        ...validProfilePayload("alice_other"),
      })
  );
});

test("Cross-user isolation: Bob cannot read or modify Alice profile or runs", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const adminDb = context.firestore();
    await adminDb
      .collection("users")
      .doc(ALICE_UID)
      .set(validProfilePayload(ALICE_UID));
    await adminDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("runs")
      .doc("run_1")
      .set(validRunPayload(ALICE_UID));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      gems: 99999,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("runs").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("runs")
      .doc("run_2")
      .set(validRunPayload(BOB_UID))
  );
});

test("Owner can create and list runs, cannot mutate runs or inject invalid types/skins", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const runsRef = aliceDb.collection("users").doc(ALICE_UID).collection("runs");

  await assertSucceeds(runsRef.doc("run_1").set(validRunPayload(ALICE_UID)));
  await assertSucceeds(runsRef.orderBy("createdAt", "desc").limit(20).get());

  // Runs are immutable once recorded
  await assertFails(runsRef.doc("run_1").update({ score: 999999 }));

  // Invalid skin enum must fail
  await assertFails(
    runsRef.doc("run_2").set({
      ...validRunPayload(ALICE_UID),
      skinUsed: "rainbow_hack",
    })
  );

  // Future timestamp must fail
  await assertFails(
    runsRef
      .doc("run_3")
      .set(validRunPayload(ALICE_UID, new Date(Date.now() + 60000)))
  );
});

test("Profile rejects negative gems, invalid skin, and listing users collection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").get());
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      ...validProfilePayload(ALICE_UID),
      gems: -10,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      ...validProfilePayload(ALICE_UID),
      selectedSkin: "hacked_skin",
    })
  );
});
