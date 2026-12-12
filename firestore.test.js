const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_creator_01";
const BOB_UID = "bob_creator_02";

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

test("Unauthenticated user cannot read or write any creator collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("saved_guides").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("scheduled_posts").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("saved_guides").doc("g1").set({
      userId: ALICE_UID,
      guideKey: "gta6_leak_01",
      title: "Leonida Key Map Update",
      category: "LEAK",
      sourceName: "Vice Intel",
      summary: "Breakdown of coastal highway.",
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("SavedGuide: owner create, partial update, cross-user denial, and @DocumentId guard", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("saved_guides").doc("guide_1").set({
      userId: ALICE_UID,
      guideKey: "cayo_stealth_2026",
      title: "Cayo Perico Solo Elite Route",
      category: "STRATEGY",
      sourceName: "TGG Tactical",
      summary: "Drainage tunnel stealth path under 8 mins.",
      videoUrl: "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
      createdAt: past,
      updatedAt: past,
    })
  );

  // List subcollection succeeds for owner
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("saved_guides").get()
  );

  // Partial update preserving createdAt succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("saved_guides").doc("guide_1").update({
      summary: "Updated stealth path after weekly hotfix.",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("saved_guides").doc("guide_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject extra @DocumentId 'id' field on create
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("saved_guides").doc("guide_2").set({
      id: "guide_2",
      userId: ALICE_UID,
      guideKey: "key_2",
      title: "Invalid ID payload",
      category: "UPDATE",
      sourceName: "Newswire",
      summary: "Should fail.",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Cross-user read & write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("saved_guides").doc("guide_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("saved_guides").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("saved_guides").doc("guide_1").delete());
});

test("RemixPreset: owner create, bounds check, and update", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("remix_presets").doc("preset_shorts").set({
      userId: ALICE_UID,
      name: "Shorts Clean Voiceover",
      platform: "YOUTUBE_SHORTS",
      aspectRatio: "RATIO_9_16",
      captionMode: "REMOVE_BLUR_MASK",
      watermarkMode: "CUSTOM_HANDLE",
      watermarkHandle: "@ViceCreator",
      watermarkPosition: "BOTTOM_RIGHT",
      voiceoverMixPercent: 90,
      originalAudioPercent: 25,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Reject out-of-range voiceover mix
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("remix_presets").doc("preset_bad").set({
      userId: ALICE_UID,
      name: "Bad Mix",
      platform: "TIKTOK",
      aspectRatio: "RATIO_9_16",
      captionMode: "REMOVE_CROP",
      watermarkMode: "REMOVED",
      watermarkHandle: "",
      watermarkPosition: "TOP_LEFT",
      voiceoverMixPercent: 150,
      originalAudioPercent: 20,
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("ScheduledPost: owner lifecycle, terminal PUBLISHED lock, and validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("scheduled_posts").doc("post_1").set({
      userId: ALICE_UID,
      title: "GTA Online Weekly Money Guide",
      caption: "2x Salvage Yard + Voiceover breakdown!",
      hashtags: "#GTAOnline #GTAShorts #Gaming",
      platforms: ["YOUTUBE_SHORTS", "TIKTOK", "INSTAGRAM_REELS", "FACEBOOK_REELS"],
      aspectRatio: "RATIO_9_16",
      scheduledAtMillis: Date.now() + 3600000,
      status: "SCHEDULED",
      hasVoiceoverRemix: true,
      captionsRemoved: true,
      watermarkHandle: "@ViceStudio",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Reject ghost field on create
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("scheduled_posts").doc("post_ghost").set({
      userId: ALICE_UID,
      title: "Ghost Post",
      caption: "Test",
      hashtags: "#GTA",
      platforms: ["TIKTOK"],
      aspectRatio: "RATIO_9_16",
      scheduledAtMillis: Date.now() + 3600000,
      status: "SCHEDULED",
      hasVoiceoverRemix: false,
      captionsRemoved: true,
      watermarkHandle: "",
      isVerified: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Transition SCHEDULED -> PUBLISHED
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("scheduled_posts").doc("post_1").update({
      status: "PUBLISHED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state lock: cannot edit once PUBLISHED
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("scheduled_posts").doc("post_1").update({
      title: "Mutated after publish",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user cannot read or tamper
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("scheduled_posts").doc("post_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("scheduled_posts").doc("post_1").delete());
});
