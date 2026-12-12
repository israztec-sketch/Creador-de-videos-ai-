const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_creator_1";
const BOB_UID = "bob_creator_2";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProjectPayload(uid, timestamp = new Date(Date.now() - 2000)) {
  return {
    userId: uid,
    title: "5 Secretos de la Inteligencia Artificial",
    script: "Hola creadores, hoy descubriremos cinco secretos fascinantes de la inteligencia artificial.",
    aspectRatio: "LANDSCAPE_16_9",
    visualStyle: "Cinematográfico",
    avatarId: "avatar_sofia",
    avatarLayout: "PIP_CORNER",
    voiceName: "Kore",
    voiceEngine: "GEMINI_AI",
    voiceEmotion: "Entusiasta",
    voiceSpeed: 1.0,
    voicePitch: 1.0,
    youtubeDescription: "Descubre los 5 secretos más impactantes de la IA moderna.",
    youtubeTags: ["IA", "YouTube", "Tecnologia"],
    scenes: [
      {
        index: 0,
        narration: "Hola creadores, hoy descubriremos cinco secretos.",
        visualPrompt: "Futuristic cinema studio with glowing holographic neural network",
        caption: "5 Secretos de la IA",
        emotion: "Entusiasta",
        cameraMotion: "ZOOM_IN",
        durationSec: 6
      }
    ],
    status: "READY",
    createdAt: timestamp,
    updatedAt: timestamp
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

test("Unauthenticated user cannot list, read, or write projects", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("projects").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").set(
      validProjectPayload(ALICE_UID)
    )
  );
});

test("Authenticated owner can create, list, update, and delete their own video project", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Empty list query succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").get()
  );

  // Create succeeds (no `id` field matching @DocumentId)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").set(
      validProjectPayload(ALICE_UID, created)
    )
  );

  // Partial update preserving createdAt succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").update({
      title: "5 Secretos de la IA (Edición 2026)",
      voiceEmotion: "Misterioso",
      voiceSpeed: 1.15,
      voicePitch: 0.92,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // List query matching repository succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").get()
  );

  // Delete succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").delete()
  );
});

test("Owner cannot inject ghost fields, @DocumentId id, future timestamps, or mutate immutable fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").set(
      validProjectPayload(ALICE_UID, created)
    )
  );

  // Reject ghost field on create
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_ghost").set({
      ...validProjectPayload(ALICE_UID, created),
      isAdmin: true
    })
  );

  // Reject @DocumentId `id` field on create
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_with_id").set({
      ...validProjectPayload(ALICE_UID, created),
      id: "proj_with_id"
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_future").set(
      validProjectPayload(ALICE_UID, new Date(Date.now() + 60000))
    )
  );

  // Reject out-of-bounds speed/pitch
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").update({
      voiceSpeed: 5.0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject mutating immutable createdAt
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user isolation: Bob cannot read, list, update, or delete Alice's projects", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore()
      .collection("users").doc(ALICE_UID).collection("projects").doc("proj_alice")
      .set(validProjectPayload(ALICE_UID));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("projects").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_alice").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_alice").update({
      title: "Hijacked",
      updatedAt: new Date(Date.now() - 1000)
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_alice").delete()
  );
});
