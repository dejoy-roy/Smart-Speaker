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

function validUserSettingsPayload(uid, created, updated) {
  return {
    userId: uid,
    displayName: "Alice Listener",
    language: "BENGALI",
    dspEngineMode: "AUTO",
    autoEqOnConnect: true,
    backgroundAutoEqEnabled: true,
    visualizerStyle: "SPECTRUM_BARS",
    createdAt: created,
    updatedAt: updated,
  };
}

function validDeviceProfilePayload(uid, created, updated) {
  return {
    userId: uid,
    deviceId: "bt:11:22:33:44:55:AA",
    deviceName: "JBL Flip 6",
    equalizerEnabled: true,
    selectedPreset: "BASS_HEAVY",
    bandLevelsMb: [900, 600, 50, 120, 260],
    bassEnabled: true,
    bassStrength: 850,
    trebleNormalized: 0.25,
    loudnessEnabled: true,
    loudnessGainMb: 700,
    limiterEnabled: true,
    limiterThresholdDb: -2.0,
    createdAt: created,
    updatedAt: updated,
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

test("Unauthenticated user: denied all reads and writes on users and device_profiles", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validUserSettingsPayload(ALICE_UID, now, now))
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("device_profiles")
      .get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("device_profiles")
      .doc("bt_11_22_33_44_55_aa")
      .set(validDeviceProfilePayload(ALICE_UID, now, now))
  );
});

test("Authenticated owner: valid UserSettings create, partial update, and get succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .set(validUserSettingsPayload(ALICE_UID, created, created))
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      language: "ENGLISH",
      visualizerStyle: "COLOR_WAVE",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Listing top-level users collection must always fail
  await assertFails(aliceDb.collection("users").get());
});

test("Authenticated owner: valid DeviceAudioProfile create, list, partial update, and delete succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const profileRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("device_profiles")
    .doc("bt_11_22_33_44_55_aa_1a2b3c4d");

  // Empty subcollection list must succeed
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("device_profiles").get()
  );

  await assertSucceeds(profileRef.set(validDeviceProfilePayload(ALICE_UID, created, created)));
  await assertSucceeds(profileRef.get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("device_profiles").get()
  );

  // Partial update matching Kotlin repository
  await assertSucceeds(
    profileRef.update({
      selectedPreset: "CUSTOM",
      bassStrength: 950,
      loudnessGainMb: 1200,
      limiterEnabled: true,
      limiterThresholdDb: -1.5,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(profileRef.delete());
});

test("Cross-user isolation: Bob cannot read, list, create, update, or delete Alice's settings or profiles", async () => {
  const created = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db
      .collection("users")
      .doc(ALICE_UID)
      .set(validUserSettingsPayload(ALICE_UID, created, created));
    await db
      .collection("users")
      .doc(ALICE_UID)
      .collection("device_profiles")
      .doc("bt_jbl_01")
      .set(validDeviceProfilePayload(ALICE_UID, created, created));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      language: "ENGLISH",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("device_profiles").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("device_profiles")
      .doc("bt_jbl_01")
      .get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("device_profiles")
      .doc("bt_jbl_01")
      .update({
        bassStrength: 100,
        updatedAt: new Date(Date.now() - 1000),
      })
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("device_profiles")
      .doc("bt_jbl_01")
      .delete()
  );
});

test("Security & Schema Red Team checks: shadow fields, @DocumentId 'id' leak, immutable fields, bounds, future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const profilesCol = aliceDb.collection("users").doc(ALICE_UID).collection("device_profiles");

  // 1. Reject @DocumentId 'id' key in payload
  await assertFails(
    profilesCol.doc("prof_with_id").set({
      id: "prof_with_id",
      ...validDeviceProfilePayload(ALICE_UID, created, created),
    })
  );

  // 2. Reject shadow/ghost field (privilege escalation / pollution)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      isAdmin: true,
      ...validUserSettingsPayload(ALICE_UID, created, created),
    })
  );

  // 3. Reject invalid document ID with colons/spaces (ID poisoning guard)
  await assertFails(
    profilesCol.doc("bt:11:22:33").set(validDeviceProfilePayload(ALICE_UID, created, created))
  );

  // 4. Reject out-of-bounds DSP values
  await assertFails(
    profilesCol.doc("prof_bad_bounds").set({
      ...validDeviceProfilePayload(ALICE_UID, created, created),
      bassStrength: 5000,
    })
  );
  await assertFails(
    profilesCol.doc("prof_bad_limiter").set({
      ...validDeviceProfilePayload(ALICE_UID, created, created),
      limiterThresholdDb: 3.0,
    })
  );

  // 5. Reject future timestamp (tampered client clock)
  await assertFails(
    profilesCol.doc("prof_future_ts").set({
      ...validDeviceProfilePayload(ALICE_UID, new Date(Date.now() + 60000), created),
    })
  );

  // 6. Reject immutable field mutation (createdAt or deviceId changed on update)
  const validDoc = profilesCol.doc("prof_valid");
  await assertSucceeds(validDoc.set(validDeviceProfilePayload(ALICE_UID, created, created)));
  await assertFails(
    validDoc.update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    validDoc.update({
      deviceId: "bt:FF:FF:FF:FF:FF:FF",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
