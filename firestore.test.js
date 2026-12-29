const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_user_001";
const BOB_UID = "bob_user_002";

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

test("Unauthenticated user cannot read or write any LUZZ AI collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("messages").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("messages").doc("msg_1").set({
      role: "user",
      text: "Halo LUZZ",
      channel: "chat",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Owner can create and partially update profile; cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Rifal",
      email: "rifal@example.com",
      aiProviderMode: "FIREBASE_GEMINI",
      preferredModel: "gemini-4-hydrogen",
      ttsEnabled: true,
      ttsSpeechRate: 1.0,
      wakePhraseEnabled: false,
      onboardingDone: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      preferredModel: "gemini-3.5-flash-lite",
      ttsSpeechRate: 1.2,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject cross-user read and write
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject unexpected shadow field and future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Future",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Owner messages CRUD & list; reject @DocumentId id field and cross-user access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 3000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("messages").doc("msg_1").set({
      role: "user",
      text: "Hai LUZZ, apa kabar?",
      channel: "voice",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("messages").doc("msg_2").set({
      role: "assistant",
      text: "Halo! Aku siap membantumu hari ini.",
      channel: "voice",
      modelUsed: "gemini-4-hydrogen",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("messages").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("messages").get());

  // Reject explicit id field inside document body
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("messages").doc("msg_3").set({
      id: "msg_3",
      role: "user",
      text: "Bad payload",
      channel: "chat",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Agent task lifecycle enforces terminal state locking", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 4000);
  const taskRef = aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1");

  await assertSucceeds(
    taskRef.set({
      title: "Buka YouTube",
      prompt: "Buka YouTube lalu cari lagu sedih",
      status: "RUNNING",
      steps: ["1. Membuka aplikasi YouTube", "2. Menyiapkan pencarian lagu sedih"],
      summary: "Sedang dijalankan...",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    taskRef.update({
      status: "COMPLETED",
      summary: "YouTube dibuka dengan hasil pencarian.",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state lock: cannot update once COMPLETED
  await assertFails(
    taskRef.update({
      status: "RUNNING",
      summary: "Retry illegal",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Delete still allowed by owner
  await assertSucceeds(taskRef.delete());
});

test("MT5 analysis creation succeeds for owner and rejects update/cross-user", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);
  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("mt5_analyses").doc("ana_1");

  await assertSucceeds(
    ref.set({
      symbol: "XAUUSD",
      timeframe: "M5",
      trend: "Bullish moderat",
      marketStructure: "Higher highs dan higher lows terdeteksi.",
      supportLevels: "2640 - 2642",
      resistanceLevels: "2655 - 2658",
      supplyDemandZones: "Demand di 2638-2641",
      liquidityNotes: "Sweep tipis di bawah 2642.",
      entryZone: "Tunggu konfirmasi di 2641-2643",
      stopLossZone: "Di bawah 2636",
      takeProfitZone: "2655",
      invalidation: "Tutup candle M5 di bawah 2636 membatalkan skenario.",
      confidence: "Sedang",
      disclaimer: "Analisis edukatif saja, bukan saran finansial otomatis.",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("mt5_analyses").get());
  await assertFails(ref.update({ trend: "Changed" }));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("mt5_analyses").doc("ana_1").get());
});
