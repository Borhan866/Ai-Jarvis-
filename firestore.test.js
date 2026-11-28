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

function validModulePayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    userId: uid,
    name: "Focus Timer",
    intentKey: "set_focus_timer",
    description: "Starts a countdown focus timer for deep work sessions.",
    triggerPhrases: ["start a timer", "focus session"],
    slotNames: ["duration_minutes", "label"],
    actionType: "SET_ALARM_TIMER",
    responseTemplate: "Confirm timer start concisely.",
    enabled: true,
    priorityWeight: 8,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validLogPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    userId: uid,
    transcript: "Start a 25 minute focus timer",
    inputSource: "VOICE",
    matchedModuleId: "mod_timer",
    matchedModuleName: "Focus Timer",
    matchedIntentKey: "set_focus_timer",
    confidenceScore: 0.94,
    extractedSlotsJson: "{\"duration_minutes\":\"25\"}",
    assistantReply: "Starting a 25-minute focus timer now.",
    latencyMs: 420,
    createdAt: now,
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

test("Unauthenticated user cannot read or write intentModules or commandLogs", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/intentModules`).get());
  await assertFails(
    unauthDb.collection(`users/${ALICE_UID}/intentModules`).doc("mod_1").set(validModulePayload(ALICE_UID))
  );
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/commandLogs`).get());
  await assertFails(
    unauthDb.collection(`users/${ALICE_UID}/commandLogs`).doc("log_1").set(validLogPayload(ALICE_UID))
  );
});

test("Owner can create, list, toggle, update, and delete intentModules with Kotlin-mirrored payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const colRef = aliceDb.collection(`users/${ALICE_UID}/intentModules`);

  await assertSucceeds(colRef.doc("mod_timer").set(validModulePayload(ALICE_UID)));
  await assertSucceeds(colRef.get());

  // Toggle enabled branch
  await assertSucceeds(
    colRef.doc("mod_timer").update({
      enabled: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Full edit branch with new actionType
  await assertSucceeds(
    colRef.doc("mod_timer").update({
      name: "Mobile Controller",
      intentKey: "mobile_device_control",
      description: "Controls flashlight, volume, Wi-Fi, Bluetooth, and device intents.",
      triggerPhrases: ["turn on flashlight", "open wifi"],
      slotNames: ["command_action", "target_value"],
      actionType: "DEVICE_CONTROL",
      responseTemplate: "Confirm device control action.",
      enabled: true,
      priorityWeight: 9,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Create CODE_STUDIO and DESIGN_STUDIO modules
  await assertSucceeds(
    colRef.doc("mod_code").set(validModulePayload(ALICE_UID, {
      name: "Code Architect",
      intentKey: "coding_assistant",
      actionType: "CODE_STUDIO",
    }))
  );
  await assertSucceeds(
    colRef.doc("mod_design").set(validModulePayload(ALICE_UID, {
      name: "Design Studio",
      intentKey: "ui_design_architect",
      actionType: "DESIGN_STUDIO",
    }))
  );

  // Reject ghost field or @DocumentId 'id' injection
  await assertFails(
    colRef.doc("mod_ghost").set(validModulePayload(ALICE_UID, { id: "mod_ghost" }))
  );

  // Reject immutable createdAt mutation
  await assertFails(
    colRef.doc("mod_timer").update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Reject invalid intentKey format
  await assertFails(
    colRef.doc("mod_bad_key").set(validModulePayload(ALICE_UID, { intentKey: "Invalid Key!" }))
  );

  // Reject future timestamp
  await assertFails(
    colRef.doc("mod_future").set(validModulePayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );

  await assertSucceeds(colRef.doc("mod_timer").delete());
});

test("Owner can create, list, and delete commandLogs; updates are rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const logsRef = aliceDb.collection(`users/${ALICE_UID}/commandLogs`);

  await assertSucceeds(logsRef.doc("log_1").set(validLogPayload(ALICE_UID)));
  await assertSucceeds(logsRef.get());

  // Confidence integer 1.0/0.0 edge case
  await assertSucceeds(logsRef.doc("log_2").set(validLogPayload(ALICE_UID, { confidenceScore: 1 })));

  // Reject updates to immutable logs
  await assertFails(logsRef.doc("log_1").update({ transcript: "Tampered" }));

  // Reject out-of-range confidence
  await assertFails(logsRef.doc("log_bad").set(validLogPayload(ALICE_UID, { confidenceScore: 1.5 })));

  await assertSucceeds(logsRef.doc("log_1").delete());
});

test("Cross-user access to intentModules and commandLogs is strictly denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection(`users/${BOB_UID}/intentModules`).doc("bob_mod").set(validModulePayload(BOB_UID));
    await db.collection(`users/${BOB_UID}/commandLogs`).doc("bob_log").set(validLogPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection(`users/${BOB_UID}/intentModules`).get());
  await assertFails(aliceDb.collection(`users/${BOB_UID}/intentModules`).doc("bob_mod").get());
  await assertFails(
    aliceDb.collection(`users/${BOB_UID}/intentModules`).doc("bob_mod").update({ enabled: false, updatedAt: new Date(Date.now() - 500) })
  );
  await assertFails(aliceDb.collection(`users/${BOB_UID}/intentModules`).doc("bob_mod").delete());
  await assertFails(aliceDb.collection(`users/${BOB_UID}/commandLogs`).get());
  await assertFails(aliceDb.collection(`users/${BOB_UID}/commandLogs`).doc("bob_log").delete());
});
