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

test("Unauthenticated user cannot read or write any user-scoped collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 1000);
  await assertFails(db.collection(`users/${ALICE_UID}/memories`).get());
  await assertFails(
    db.doc(`users/${ALICE_UID}/profile/main`).set({
      userId: ALICE_UID,
      displayName: "Anon",
      preferredAddress: "",
      responseStyle: "balanced",
      preferredLanguage: "ar",
      goals: "",
      bio: "",
      autoExtract: true,
      includeDeviceContext: true,
      includeNotesAndTasks: true,
      includeAgentSummaries: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Owner can create, update, pin, and delete memory facts; cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);
  const later = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/memories/mem_1`).set({
      userId: ALICE_UID,
      text: "يفضّل المستخدم الردود المختصرة بالعربية",
      category: "preference",
      source: "auto",
      importance: 4,
      pinned: true,
      keywords: ["ردود", "مختصرة", "عربية"],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Partial update preserving createdAt
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/memories/mem_1`).update({
      text: "يفضّل الردود العملية والمختصرة",
      pinned: false,
      updatedAt: later,
    })
  );

  // Reject ghost field / @DocumentId field / tampered future timestamp / cross-user access
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/memories/mem_bad`).set({
      id: "mem_bad",
      userId: ALICE_UID,
      text: "invalid",
      category: "personal",
      source: "manual",
      importance: 3,
      pinned: false,
      keywords: [],
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/memories/mem_future`).set({
      userId: ALICE_UID,
      text: "future timestamp",
      category: "personal",
      source: "manual",
      importance: 3,
      pinned: false,
      keywords: [],
      createdAt: new Date(Date.now() + 60000),
      updatedAt: ts,
    })
  );
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/memories/mem_1`).update({
      createdAt: later,
      updatedAt: later,
    })
  );
  await assertFails(bobDb.collection(`users/${ALICE_UID}/memories`).get());
  await assertFails(bobDb.doc(`users/${ALICE_UID}/memories/mem_1`).delete());
  await assertSucceeds(aliceDb.doc(`users/${ALICE_UID}/memories/mem_1`).delete());
});

test("Profile, pinned context, sessions, messages, notes, and agent summaries enforce schema & isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 4000);

  // Profile main doc allowed; other docId denied
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/profile/main`).set({
      userId: ALICE_UID,
      displayName: "أحمد",
      preferredAddress: "أحمد",
      responseStyle: "concise",
      preferredLanguage: "ar",
      goals: "بناء تطبيق أندرويد ذكي",
      bio: "مطور تطبيقات",
      autoExtract: true,
      includeDeviceContext: true,
      includeNotesAndTasks: true,
      includeAgentSummaries: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(aliceDb.doc(`users/${ALICE_UID}/profile/other`).get());
  await assertFails(bobDb.doc(`users/${ALICE_UID}/profile/main`).get());

  // Session + message (optional agentRole omitted vs present)
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/sessions/sess_1`).set({
      userId: ALICE_UID,
      title: "خطة العمل الأسبوعية",
      summary: "مناقشة مهام الأسبوع",
      messageCount: 2,
      keywords: ["خطة", "أسبوع"],
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/sessions/sess_1/messages/msg_1`).set({
      userId: ALICE_UID,
      role: "USER",
      content: "رتّب مهامي",
      createdAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/sessions/sess_1/messages/msg_2`).set({
      userId: ALICE_UID,
      role: "ASSISTANT",
      content: "هذه خطتك",
      agentRole: "Gemini • عام",
      createdAt: ts,
    })
  );
  // Session messages are immutable
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/sessions/sess_1/messages/msg_1`).update({
      content: "tampered",
    })
  );

  // Notes, pinned context, agent summaries
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/notes/note_1`).set({
      userId: ALICE_UID,
      text: "ملاحظة تجريبية",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/pinned_context/ctx_1`).set({
      userId: ALICE_UID,
      title: "ملف المتطلبات",
      kind: "manual_snippet",
      content: "دعم العربية RTL أولًا",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/agent_summaries/run_1`).set({
      userId: ALICE_UID,
      goal: "فحص حالة الهاتف",
      status: "SUCCEEDED",
      summary: "تم فحص البطارية والشبكة",
      toolsUsed: ["device_info"],
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(bobDb.collection(`users/${ALICE_UID}/pinned_context`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/agent_summaries`).get());
});
