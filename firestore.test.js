const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_user_1";
const BOB_UID = "bob_user_2";
const DEV_UID = "azmain_dev_uid";
const DEV_EMAIL = "azmaeenkhan478@gmail.com";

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

test("Unauthenticated users cannot read or write feedback", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("feedback").get());
  await assertFails(
    unauthDb.collection("feedback").doc("fb_1").set({
      userId: ALICE_UID,
      category: "BUG_REPORT",
      message: "Unauthenticated attempt",
      status: "OPEN",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Signed-in user can create valid feedback and read only their own feedback", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("feedback").doc("fb_alice_1").set({
      userId: ALICE_UID,
      name: "Alice",
      email: "alice@example.com",
      category: "BUG_REPORT",
      message: "RAM monitor graph flickers when switching tabs.",
      deviceModel: "Pixel 8",
      status: "OPEN",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Filtered query matching FeedbackRepository.observeMyFeedback
  await assertSucceeds(
    aliceDb.collection("feedback").where("userId", "==", ALICE_UID).get()
  );

  // Unfiltered collection list must be denied for non-developer users
  await assertFails(aliceDb.collection("feedback").get());
});

test("Rejects forged userId, ghost fields, future timestamps, and non-OPEN status", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Forged owner
  await assertFails(
    aliceDb.collection("feedback").doc("fb_bad_1").set({
      userId: BOB_UID,
      category: "OTHER",
      message: "Spoofed owner",
      status: "OPEN",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Ghost field
  await assertFails(
    aliceDb.collection("feedback").doc("fb_bad_2").set({
      userId: ALICE_UID,
      category: "SUGGESTIONS",
      message: "Ghost field payload",
      status: "OPEN",
      isAdmin: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Tampered future timestamp
  await assertFails(
    aliceDb.collection("feedback").doc("fb_bad_3").set({
      userId: ALICE_UID,
      category: "FEATURE_REQUEST",
      message: "Future timestamp check",
      status: "OPEN",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: now,
    })
  );

  // Non-OPEN initial status
  await assertFails(
    aliceDb.collection("feedback").doc("fb_bad_4").set({
      userId: ALICE_UID,
      category: "OTHER",
      message: "Trying to self-resolve",
      status: "RESOLVED",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Email spoofing attack without email_verified=true cannot access developer dashboard", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const past = new Date(Date.now() - 5000);
    await db.collection("feedback").doc("fb_alice_1").set({
      userId: ALICE_UID,
      category: "BUG_REPORT",
      message: "Private report with PII",
      email: "alice@example.com",
      status: "OPEN",
      createdAt: past,
      updatedAt: past,
    });
  });

  const spoofedDb = testEnv.authenticatedContext("spoof_uid", {
    email: DEV_EMAIL,
    email_verified: false,
  }).firestore();

  await assertFails(spoofedDb.collection("feedback").get());
  await assertFails(spoofedDb.collection("feedback").doc("fb_alice_1").get());
  await assertFails(
    spoofedDb.collection("feedback").doc("fb_alice_1").update({
      status: "RESOLVED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Verified developer Azmain Khan can list all feedback and update triage status", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const past = new Date(Date.now() - 5000);
    await db.collection("feedback").doc("fb_user_item").set({
      userId: BOB_UID,
      name: "Bob",
      category: "FEATURE_REQUEST",
      message: "Add widget for quick RAM monitor.",
      status: "OPEN",
      createdAt: past,
      updatedAt: past,
    });
  });

  const devDb = testEnv.authenticatedContext(DEV_UID, {
    email: DEV_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(devDb.collection("feedback").get());
  await assertSucceeds(
    devDb.collection("feedback").doc("fb_user_item").update({
      status: "RESOLVED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Regular user cannot update triage status
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb.collection("feedback").doc("fb_user_item").update({
      status: "OPEN",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
