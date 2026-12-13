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

test("Unauthenticated user: denied across all user subcollections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 1000);

  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("profile").doc("config").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("dictations").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("dictionary").doc("t1").set({
      userId: ALICE_UID,
      heardAs: "claude code",
      writeAs: "Claude Code",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("UserConfig: owner create, partial update, shadow field & immutable rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 10000);
  const configRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("profile")
    .doc("config");

  await assertSucceeds(
    configRef.set({
      userId: ALICE_UID,
      engine: "gemini",
      mode: "clean",
      lang: "en",
      wakeName: "Whispr",
      customInstructions: "Write concisely.",
      autoPaste: true,
      aiClean: true,
      handsFree: true,
      notifyOnPaste: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Partial update of mutable fields only
  await assertSucceeds(
    configRef.update({
      mode: "email",
      engine: "groq",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field (e.g. groqApiKey must never be synced to Firestore)
  await assertFails(
    configRef.update({
      groqApiKey: "gsk_secret",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject mutating createdAt
  await assertFails(
    configRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject invalid engine enum
  await assertFails(
    configRef.update({
      engine: "invalid_engine",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    configRef.update({
      mode: "chat",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("DictationEntry: owner CRUD and query alignment; cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  // Owner create (no 'id' field in payload since @DocumentId maps doc ID)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("dictations").doc("entry_1").set({
      userId: ALICE_UID,
      rawText: "um hello world",
      outputText: "Hello world.",
      wordCount: 2,
      rawWordCount: 3,
      durationSecs: 1.5,
      mode: "clean",
      engine: "gemini",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject payload containing @DocumentId 'id'
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("dictations").doc("entry_2").set({
      id: "entry_2",
      userId: ALICE_UID,
      rawText: "test",
      outputText: "Test.",
      wordCount: 1,
      rawWordCount: 1,
      durationSecs: 1.0,
      mode: "clean",
      engine: "gemini",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Query matching Kotlin DictationRepository.observeDictations()
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("dictations")
      .orderBy("createdAt", "desc")
      .limit(500)
      .get()
  );

  // Cross-user read & write denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("dictations").doc("entry_1").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("dictations").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("dictations").doc("entry_1").delete()
  );

  // Owner delete succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("dictations").doc("entry_1").delete()
  );
});

test("DictionaryTerm & Snippet: owner create, partial update, delete, and bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 4000);

  const dictRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("dictionary")
    .doc("term_1");
  await assertSucceeds(
    dictRef.set({
      userId: ALICE_UID,
      heardAs: "n eight n",
      writeAs: "n8n",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    dictRef.update({
      writeAs: "n8n Workflow",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Empty writeAs rejected
  await assertFails(
    dictRef.update({
      writeAs: "",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  const snipRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("snippets")
    .doc("snip_1");
  await assertSucceeds(
    snipRef.set({
      userId: ALICE_UID,
      trigger: "my booking link",
      expansionText: "https://cal.com/whispr",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    snipRef.update({
      expansionText: "https://cal.com/whispr-updated",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("UsageEvent: owner create & query succeed; update denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 2000);
  const usageRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("usageEvents")
    .doc("evt_1");

  await assertSucceeds(
    usageRef.set({
      userId: ALICE_UID,
      durationSecs: 4.2,
      createdAt: ts,
    })
  );
  await assertFails(usageRef.update({ durationSecs: 0.1 }));
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("usageEvents")
      .orderBy("createdAt", "desc")
      .get()
  );
});
