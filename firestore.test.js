const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_goat_123";
const BOB_UID = "bob_goat_456";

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

function pastDate(offsetMs = 2000) {
  return new Date(Date.now() - offsetMs);
}

test("Unauthenticated users cannot read or write any Goat Account path", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = pastDate();

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("sessions").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("sessions").doc("sess_1").set({
      userId: ALICE_UID,
      appType: "GOAT_ACCOUNT",
      deviceName: "Unauthorized Phone",
      deviceId: "dev_123",
      platform: "Android 15",
      authMethod: "GOOGLE_SSO",
      status: "ACTIVE",
      lastActiveAt: now,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("UserProfile: numeric userNumber immutable, bio/phone editable, cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      userNumber: 4829103745,
      displayName: "Alex Rivera",
      email: "alex@example.com",
      goatHandle: "@alexrivera",
      biometricEnabled: true,
      biometricScope: "ALL_APPS",
      requireBiometricForPairing: true,
      browserLinked: true,
      tvLinked: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject out-of-range userNumber on create
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      userNumber: 123,
      displayName: "Bob",
      goatHandle: "@bob",
      biometricEnabled: false,
      biometricScope: "ALL_APPS",
      requireBiometricForPairing: true,
      browserLinked: true,
      tvLinked: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Owner edits displayName, handle, bio, and phoneNumber
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alex M. Rivera",
      goatHandle: "@alexm",
      bio: "Syncing my Goat Account across devices",
      phoneNumber: "+1 555 010 9999",
      updatedAt: pastDate(1000),
    })
  );

  // Reject mutating numeric userNumber once assigned
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      userNumber: 9999999999,
      updatedAt: pastDate(500),
    })
  );

  // Reject immutable createdAt tamper
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(100),
      updatedAt: pastDate(100),
    })
  );

  // Reject extra @DocumentId id key
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      id: ALICE_UID,
      updatedAt: pastDate(500),
    })
  );

  // Cross-user read & write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: pastDate(500),
    })
  );

  // Blanket users collection list forbidden
  await assertFails(aliceDb.collection("users").get());
});

test("UserProfile legacy doc can backfill userNumber once", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Legacy User",
      goatHandle: "@legacy",
      biometricEnabled: false,
      biometricScope: "ALL_APPS",
      requireBiometricForPairing: true,
      browserLinked: true,
      tvLinked: true,
      createdAt: pastDate(10000),
      updatedAt: pastDate(10000),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      userNumber: 7391042856,
      updatedAt: pastDate(2000),
    })
  );

  // Second attempt to change userNumber must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      userNumber: 1234567890,
      updatedAt: pastDate(500),
    })
  );
});

test("DeviceSession & SecurityEvent: lifecycle, revoke, terminal lock, PROFILE_UPDATED", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(10000);
  const sessRef = aliceDb.collection("users").doc(ALICE_UID).collection("sessions").doc("acct_dev1");

  await assertSucceeds(
    sessRef.set({
      userId: ALICE_UID,
      appType: "GOAT_ACCOUNT",
      deviceName: "Pixel 9",
      deviceId: "dev_pixel9",
      platform: "Android 15",
      authMethod: "GOOGLE_SSO",
      locationLabel: "This Device",
      status: "ACTIVE",
      lastActiveAt: created,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Remote revoke transitions ACTIVE -> REVOKED
  await assertSucceeds(
    sessRef.update({
      status: "REVOKED",
      revokedReason: "Revoked remotely from Goat Account",
      revokedAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  // Terminal state lock: cannot reactivate
  await assertFails(
    sessRef.update({
      status: "ACTIVE",
      lastActiveAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Owner can delete revoked record
  await assertSucceeds(sessRef.delete());

  // PROFILE_UPDATED audit event allowed, update/delete denied
  const eventRef = aliceDb.collection("users").doc(ALICE_UID).collection("securityEvents").doc("evt_prof");
  await assertSucceeds(
    eventRef.set({
      userId: ALICE_UID,
      eventType: "PROFILE_UPDATED",
      appType: "GOAT_ACCOUNT",
      summary: "Updated profile information for Alex M. Rivera",
      createdAt: created,
    })
  );
  await assertFails(eventRef.update({ summary: "Tampered" }));
  await assertFails(eventRef.delete());
});

test("CONNECTED_APP auto-detected app session supports packageName, appLabel, heartbeat, and revoke", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(8000);
  const appRef = aliceDb.collection("users").doc(ALICE_UID).collection("sessions").doc("app_abcdef123456");

  await assertSucceeds(
    appRef.set({
      userId: ALICE_UID,
      appType: "CONNECTED_APP",
      deviceName: "Sample Reader",
      appLabel: "Sample Reader",
      packageName: "com.example.reader",
      deviceId: "pkg_abcdef123456",
      platform: "Android App",
      authMethod: "AUTO_DETECTED",
      locationLabel: "Detected automatically",
      status: "ACTIVE",
      lastActiveAt: created,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject oversized packageName
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("sessions").doc("app_bad").set({
      userId: ALICE_UID,
      appType: "CONNECTED_APP",
      deviceName: "Bad App",
      packageName: "a".repeat(140),
      deviceId: "pkg_bad",
      platform: "Android App",
      authMethod: "AUTO_DETECTED",
      status: "ACTIVE",
      lastActiveAt: created,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Heartbeat update on ACTIVE connected app succeeds
  await assertSucceeds(
    appRef.update({
      appLabel: "Sample Reader Pro",
      deviceName: "Sample Reader Pro",
      lastActiveAt: pastDate(2000),
      updatedAt: pastDate(2000),
    })
  );

  // Revoke transitions ACTIVE -> REVOKED
  await assertSucceeds(
    appRef.update({
      status: "REVOKED",
      revokedReason: "Revoked from Goat Account",
      revokedAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );
});

