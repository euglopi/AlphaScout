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

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

function validWatchlistPayload(uid) {
  const now = new Date(Date.now() - 1000);
  return {
    userId: uid,
    ticker: "RGTI",
    companyName: "Rigetti Computing",
    sector: "QUANTUM_COMPUTING",
    stage: "SMALL_CAP",
    convictionScore: 82,
    latestExcitementScore: 76,
    latestSentimentLabel: "Bullish",
    thesisNote: "Modular superconducting chiplets approaching inflection.",
    createdAt: now,
    updatedAt: now,
  };
}

function validAnalysisPayload(uid) {
  const now = new Date(Date.now() - 1000);
  return {
    userId: uid,
    ticker: "RGTI",
    companyName: "Rigetti Computing",
    sector: "Quantum Computing",
    analysisType: "SENTIMENT",
    excitementScore: 78,
    fundamentalScore: 0,
    sentimentLabel: "Bullish",
    summary: "Strong research velocity on arXiv paired with active developer discussion.",
    newsScore: 72,
    researchScore: 86,
    socialScore: 74,
    sourceCount: 14,
    catalysts: ["Ankaa chiplet milestone", "DARPA contract expansion"],
    risks: ["Dilution risk", "Qubit error-rate execution"],
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated user cannot read or write watchlist or analyses", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("watchlist").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("watchlist").doc("item_1").set(validWatchlistPayload(ALICE_UID))
  );
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("analyses").get());
});

test("Owner can create, list, partially update, and delete watchlist items matching Kotlin payload", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("watchlist").doc("rgti_1");

  await assertSucceeds(ref.set(validWatchlistPayload(ALICE_UID)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("watchlist").get());

  await assertSucceeds(
    ref.update({
      stage: "SMALL_CAP",
      convictionScore: 90,
      latestExcitementScore: 84,
      latestSentimentLabel: "Euphoric",
      thesisNote: "Updated after Ankaa-3 benchmark.",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    ref.update({
      createdAt: new Date(Date.now() - 200),
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Reject ghost field / @DocumentId id field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("watchlist").doc("rgti_2").set({
      ...validWatchlistPayload(ALICE_UID),
      id: "rgti_2",
    })
  );

  await assertSucceeds(ref.delete());
});

test("Owner can create, list, and delete saved analyses", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("analyses").doc("rep_1");

  await assertSucceeds(ref.set(validAnalysisPayload(ALICE_UID)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("analyses").get());

  // Analyses are immutable snapshots (update denied)
  await assertFails(ref.update({ summary: "Tampered" }));

  await assertSucceeds(ref.delete());
});

test("Cross-user isolation blocks Bob from reading or writing Alice's watchlist and analyses", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).collection("watchlist").doc("alice_1").set(validWatchlistPayload(ALICE_UID));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("watchlist").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("watchlist").doc("alice_1").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("watchlist").doc("alice_1").update({
      convictionScore: 10,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("analyses").doc("bob_inject").set(validAnalysisPayload(BOB_UID))
  );
});
