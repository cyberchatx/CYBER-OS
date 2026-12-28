const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_cyber_01";
const BOB_UID = "bob_cyber_02";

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

test("Unauthenticated user cannot read or write update_releases or security_scans", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("update_releases").get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("update_releases").doc("rel_1").set({
      userId: ALICE_UID,
      version: "4.3.0",
      title: "30-Tage-Update",
      summary: "Test",
      cycleIndex: 1,
      newAppsCount: 2,
      patchesCount: 3,
      applied: false,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("security_scans").get());
});

test("Owner can create, list, update applied state, and delete update_releases", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("update_releases").doc("rel_430").set({
      userId: ALICE_UID,
      version: "4.3.0",
      title: "Cyber OS 4.3.0 – 30-Tage-Zyklus",
      summary: "Neue Open-Source-Apps und präventive KI-Sicherheitspatches.",
      cycleIndex: 1,
      newAppsCount: 2,
      patchesCount: 4,
      applied: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("update_releases").get());

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("update_releases").doc("rel_430").update({
      applied: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("update_releases").doc("rel_430").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("update_releases").doc("rel_bad_ts").set({
      userId: ALICE_UID,
      version: "4.4.0",
      title: "Bad TS",
      summary: "Future timestamp should fail.",
      cycleIndex: 2,
      newAppsCount: 1,
      patchesCount: 1,
      applied: false,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject shadow extra field
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("update_releases").doc("rel_shadow").set({
      userId: ALICE_UID,
      version: "4.4.0",
      title: "Shadow",
      summary: "Extra field should fail.",
      cycleIndex: 2,
      newAppsCount: 1,
      patchesCount: 1,
      applied: false,
      isAdmin: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("update_releases").doc("rel_430").delete()
  );
});

test("Cross-user isolation blocks Bob from reading or modifying Alice security_scans", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("security_scans").doc("scan_1").set({
      userId: ALICE_UID,
      riskLevel: "MITTEL",
      score: 78,
      headline: "Offene Tracker-Regeln erkannt",
      reportText: "Empfehlung: Tracker-Blocker aktivieren und unbestätigte Schlüssel prüfen.",
      findingsCount: 2,
      patched: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("security_scans").doc("scan_1").update({
      patched: true,
      score: 96,
      riskLevel: "NIEDRIG",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(bob.collection("users").doc(ALICE_UID).collection("security_scans").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("security_scans").doc("scan_1").get());
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("security_scans").doc("scan_1").update({
      patched: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Invalid riskLevel enum fails
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("security_scans").doc("scan_bad").set({
      userId: ALICE_UID,
      riskLevel: "UNKNOWN",
      score: 50,
      headline: "Bad Enum",
      reportText: "Invalid enum should fail.",
      findingsCount: 1,
      patched: false,
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("E2EE inbox enforces ciphertext-only schema, senderUid integrity, and recipient-only access", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauth = testEnv.unauthenticatedContext().firestore();
  const created = new Date(Date.now() - 2000);
  const validPubKey = "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE" + "A".repeat(48);

  const validEnvelope = {
    senderUid: BOB_UID,
    senderName: "Bob",
    senderPublicKeyBase64: validPubKey,
    senderFingerprint: "AB12-CD34-EF56",
    cipherTextBase64: "dGVzdF9jaXBoZXJ0ZXh0",
    ivBase64: "MTIzNDU2Nzg5MDEy",
    algorithm: "ECDH-P256+AES-256-GCM",
    burnAfterSeconds: 60,
    createdAt: created,
  };

  // Unauthenticated cannot send or read inbox
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("inbox").doc("msg_unauth").set(validEnvelope)
  );
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("inbox").get()
  );

  // Authenticated peer Bob can deliver ciphertext-only envelope to Alice
  await assertSucceeds(
    bob.collection("users").doc(ALICE_UID).collection("inbox").doc("msg_1").set(validEnvelope)
  );

  // Spoofed senderUid is rejected
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("inbox").doc("msg_spoof").set({
      ...validEnvelope,
      senderUid: ALICE_UID,
    })
  );

  // Plaintext shadow field is rejected
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("inbox").doc("msg_plain").set({
      ...validEnvelope,
      plaintext: "Secret leaked",
    })
  );

  // Sender/third-party cannot read or delete recipient's inbox
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("inbox").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("inbox").doc("msg_1").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("inbox").doc("msg_1").delete());

  // Recipient Alice can list, get, and delete (no update allowed)
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("inbox").get());
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("inbox").doc("msg_1").get());
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("inbox").doc("msg_1").update({
      senderName: "Tampered",
    })
  );
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("inbox").doc("msg_1").delete());
});

