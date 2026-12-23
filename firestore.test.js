const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE = "alice_123";
const BOB = "bob_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules, host: emulatorHost, port: emulatorPort },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write profiles or documents", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE).get());
  await assertFails(db.collection("users").doc(ALICE).collection("documents").get());
  await assertFails(db.collection("leaderboard").get());
});

test("Owner can create and update their profile; cross-user access denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).set({
      userId: ALICE,
      displayName: "Alice",
      photoUrl: "",
      totalXp: 0,
      level: 1,
      coins: 60,
      currentStreak: 0,
      longestStreak: 0,
      lastStudyDate: "",
      hearts: 5,
      lastHeartRefillAt: now,
      dailyQuestDate: "2026-12-22",
      dailyQuestDone: false,
      dailyChestClaimedDate: "",
      dailyQuestionCount: 5,
      difficultyPref: "MEDIUM",
      darkModePref: "SYSTEM",
      profilePublic: true,
      aiCallsToday: 0,
      aiCallsDateKey: "2026-12-22",
      extraCallPurchasedDateKey: "",
      isMasterMode: false,
      totalQuizzesCompleted: 0,
      totalQuestionsAnswered: 0,
      totalCorrectAnswers: 0,
      totalLearningSeconds: 0,
      bossesDefeated: 0,
      unlockedAchievements: [],
      equippedSkin: "skin_warm",
      equippedHair: "hair_scout",
      equippedOutfit: "outfit_emerald",
      equippedAccessory: "acc_none",
      equippedBackground: "bg_twilight",
      ownedCosmetics: ["skin_warm", "hair_scout"],
      streakHistory: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Partial update allowed including AI quota, extra call purchase, and Master Mode
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).update({
      totalXp: 120,
      level: 2,
      aiCallsToday: 3,
      aiCallsDateKey: "2026-12-22",
      extraCallPurchasedDateKey: "2026-12-22",
      isMasterMode: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Invalid types for new AI settings fields rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE).update({
      isMasterMode: "yes",
      updatedAt: new Date(Date.now() - 800),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE).update({
      aiCallsToday: -1,
      updatedAt: new Date(Date.now() - 700),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE).update({
      extraCallPurchasedDateKey: "2026-12-22-extra-too-long-string",
      updatedAt: new Date(Date.now() - 600),
    })
  );

  // Immutable createdAt mutation rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user read & write rejected
  await assertFails(bobDb.collection("users").doc(ALICE).get());
  await assertFails(bobDb.collection("users").doc(ALICE).update({ totalXp: 9999 }));
});

test("Study documents isolated per user; ghost fields rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("documents").doc("doc_1").set({
      userId: ALICE,
      title: "Physics Chapter 1",
      fileName: "physics.pdf",
      collectionName: "Physics",
      pageCount: 12,
      wordCount: 3400,
      status: "READY",
      extractedText: "Physical quantities and units.",
      summary: "Intro to measurements.",
      chapters: ["Units"],
      detectedTopics: ["SI Units", "Dimensional Analysis"],
      selectedTopics: ["SI Units"],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Query owner's documents succeeds
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).collection("documents").get());
  // Cross-user list denied
  await assertFails(bobDb.collection("users").doc(ALICE).collection("documents").get());

  // Extra @DocumentId `id` field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE).collection("documents").doc("doc_2").set({
      id: "doc_2",
      userId: ALICE,
      title: "Ghost",
      fileName: "g.pdf",
      status: "READY",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Quiz sessions and XP transactions are immutable once created", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("xpTransactions").doc("quiz_s1").set({
      userId: ALICE,
      sourceId: "s1",
      reason: "Daily Quest",
      amount: 100,
      createdAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE).collection("xpTransactions").doc("quiz_s1").update({
      amount: 999,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE).collection("xpTransactions").doc("quiz_s1").delete()
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("quizSessions").doc("s1").set({
      userId: ALICE,
      mode: "DAILY_QUEST",
      title: "Daily Quest",
      difficulty: "MEDIUM",
      topicNames: ["SI Units"],
      totalQuestions: 5,
      correctCount: 4,
      xpAwarded: 108,
      durationSeconds: 90,
      bossName: "",
      bossDefeated: false,
      weakTopics: [],
      strongTopics: ["SI Units"],
      claimed: true,
      createdAt: now,
    })
  );
  // Cannot mutate claimed session
  await assertFails(
    aliceDb.collection("users").doc(ALICE).collection("quizSessions").doc("s1").update({
      xpAwarded: 999,
    })
  );
});

test("Public leaderboard allows signed-in reads and owner-only writes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("leaderboard").doc(ALICE).set({
      userId: ALICE,
      displayName: "Alice",
      weeklyXp: 350,
      level: 3,
      currentStreak: 4,
      equippedOutfit: "outfit_emerald",
      equippedAccessory: "acc_none",
      equippedBackground: "bg_twilight",
      updatedAt: now,
    })
  );
  await assertSucceeds(bobDb.collection("leaderboard").get());
  await assertFails(bobDb.collection("leaderboard").doc(ALICE).update({ weeklyXp: 0 }));
});
