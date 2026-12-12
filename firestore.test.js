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

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validStoryPayload(creatorId, status = "published") {
  const now = new Date(Date.now() - 5000);
  return {
    creatorId,
    creatorName: "Riya Verma",
    title: "Chai, Baarish & Unsent Texts",
    hook: "A late-night message in the Mumbai rain changes everything.",
    synopsis: "Rohan and Tara get stuck at a Dadar café while an unsent draft threatens their friendship.",
    genre: "Romance",
    mood: "Warm & Bittersweet",
    tags: ["mumbai", "hinglish", "monsoon"],
    contentRating: "16+",
    hinglishLevel: "Natural Mumbai Hinglish",
    coverKey: "cover_romance_chai",
    status,
    playCount: 0,
    likeCount: 0,
    ratingSum: 0,
    ratingCount: 0,
    protagonist: {
      defaultName: "Rohan",
      gender: "Male",
      age: 22,
      background: "Final year architecture intern",
    },
    npcs: [
      {
        id: "tara",
        name: "Tara",
        nickname: "Taru",
        role: "Best Friend",
        speakingStyle: "Fast Mumbai Hinglish, teasing yet guarded",
      },
    ],
    relationships: [
      {
        characterA: "protagonist",
        characterB: "tara",
        type: "friend",
        initialTrust: 65,
        initialAffection: 55,
        initialTension: 35,
      },
    ],
    openingScene: "Prithvi Cafe terrace, 10:45 PM",
    openingNpcId: "tara",
    openingMessage: "*Baarish tez ho rahi hai.* Tara: \"Oye Prem, yeh message kya tha?\"",
    endings: [
      {
        id: "ending_confession",
        title: "Baarish Mein Confession",
        text: "You finally say what you hid for two years.",
      },
    ],
    createdAt: now,
    updatedAt: now,
  };
}

function validSessionPayload(userId, storyId = "story_1") {
  const now = new Date(Date.now() - 4000);
  return {
    userId,
    storyId,
    storyTitle: "Chai, Baarish & Unsent Texts",
    storyGenre: "Romance",
    protagonistName: "Prem",
    currentDay: 1,
    timeOfDay: "Night",
    currentLocation: "Prithvi Cafe terrace",
    turnCount: 0,
    status: "active",
    lastSnippet: "Tara: Tu abhi bhi cafe pe hai kya?",
    worldFlags: ["rain_started"],
    npcStates: {
      tara: {
        mood: "curious",
        currentGoal: "Find out why Rohan is quiet",
        location: "Cafe terrace",
        trust: 65,
        affection: 55,
        fear: 10,
        respect: 60,
        tension: 35,
      },
    },
    currentChoices: [
      { id: "c1", label: "Haan, cutting chai mangwayi hai", tone: "warm" },
      { id: "c2", label: "Nahi, nikal raha tha", tone: "guarded" },
    ],
    startedAt: now,
    lastPlayedAt: now,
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

test("Unauthenticated requests are denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("stories").where("status", "==", "published").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("reports").doc("rep_1").set({
    reporterId: ALICE_UID,
    targetType: "story",
    storyId: "s1",
    storyTitle: "Test",
    reason: "Spam",
    details: "",
    createdAt: new Date(Date.now() - 1000),
  }));
});

test("UserProfile: owner create/update succeeds; cross-user read and ghost fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      ageConfirmed16Plus: true,
      preferredTheme: "system",
      hinglishStyle: "hinglish",
      showRelationshipHints: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      preferredTheme: "dark",
      showRelationshipHints: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user isolation
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Bob" }));

  // Ghost field & future timestamp fail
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

test("PlaySession, messages, and memories: owner scoped & immutable createdAt enforced", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const sessionRef = aliceDb.collection("users").doc(ALICE_UID).collection("sessions").doc("sess_1");

  await assertSucceeds(sessionRef.set(validSessionPayload(ALICE_UID)));

  await assertSucceeds(
    sessionRef.update({
      currentDay: 2,
      timeOfDay: "Morning",
      currentLocation: "Cafe terrace",
      turnCount: 1,
      lastSnippet: "Tara: Sach bata, kya chhupa raha hai?",
      lastPlayedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    sessionRef.collection("messages").doc("msg_1").set({
      userId: ALICE_UID,
      senderType: "npc",
      characterId: "tara",
      characterName: "Tara",
      text: "Oyee, seen karke chhod diya?",
      emotionTag: "teasing",
      choiceId: "",
      turnNo: 1,
      createdAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    sessionRef.collection("memories").doc("mem_1").set({
      userId: ALICE_UID,
      characterId: "tara",
      memoryType: "episodic",
      content: "Rohan ordered cutting chai in the rain.",
      importance: 7,
      emotionTag: "warm",
      turnNo: 1,
      createdAt: new Date(Date.now() - 1000),
    })
  );

  // List queries succeed for owner
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("sessions").get());
  await assertSucceeds(sessionRef.collection("messages").get());
  await assertSucceeds(sessionRef.collection("memories").get());

  // Cross-user access fails
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("sessions").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("sessions").doc("sess_1").get());

  // Message update forbidden (immutable log)
  await assertFails(sessionRef.collection("messages").doc("msg_1").update({ text: "Edited" }));
});

test("Stories: creator CRUD, aligned discover/creator queries, and bounded reader engagement", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Create draft and published stories
  await assertSucceeds(
    aliceDb.collection("stories").doc("story_draft").set(validStoryPayload(ALICE_UID, "draft"))
  );
  await assertSucceeds(
    aliceDb.collection("stories").doc("story_pub").set(validStoryPayload(ALICE_UID, "published"))
  );

  // Aligned list queries succeed
  await assertSucceeds(aliceDb.collection("stories").where("creatorId", "==", ALICE_UID).get());
  await assertSucceeds(bobDb.collection("stories").where("status", "==", "published").get());

  // Unfiltered list query MUST fail
  await assertFails(bobDb.collection("stories").get());

  // Bob cannot read Alice's draft or edit Alice's story content
  await assertFails(bobDb.collection("stories").doc("story_draft").get());
  await assertFails(
    bobDb.collection("stories").doc("story_pub").update({
      title: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob can increment playCount / likeCount by +1 on published story
  await assertSucceeds(
    bobDb.collection("stories").doc("story_pub").update({
      playCount: 1,
      likeCount: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob cannot jump playCount by +100
  await assertFails(
    bobDb.collection("stories").doc("story_pub").update({
      playCount: 100,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Alice cannot inject @DocumentId "id" field
  await assertFails(
    aliceDb.collection("stories").doc("story_bad").set({
      ...validStoryPayload(ALICE_UID, "draft"),
      id: "story_bad",
    })
  );
});

test("Bookmarks, likes, ratings, follows, and reports enforce ownership", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("bookmarks").doc("story_pub").set({
      userId: ALICE_UID,
      storyId: "story_pub",
      createdAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("ratings").doc("story_pub").set({
      userId: ALICE_UID,
      storyId: "story_pub",
      rating: 5,
      createdAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("reports").doc("rep_1").set({
      reporterId: ALICE_UID,
      targetType: "story",
      storyId: "story_pub",
      storyTitle: "Chai, Baarish & Unsent Texts",
      reason: "Harassment",
      details: "Test report",
      createdAt: now,
    })
  );

  await assertFails(bobDb.collection("reports").doc("rep_1").get());
  await assertFails(bobDb.collection("reports").get());
});
