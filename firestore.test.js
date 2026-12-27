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

  // Non-Master user cannot set hearts above 5
  await assertFails(
    aliceDb.collection("users").doc(ALICE).update({
      hearts: 500,
      updatedAt: new Date(Date.now() - 1200),
    })
  );

  // Partial update allowed including AI quota, extra call purchase, Master Mode, 500 hearts & 10M coins
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).update({
      totalXp: 120,
      level: 2,
      aiCallsToday: 3,
      aiCallsDateKey: "2026-12-22",
      extraCallPurchasedDateKey: "2026-12-22",
      isMasterMode: true,
      savedNormalHearts: 4,
      savedNormalCoins: 60,
      hearts: 500,
      coins: 10000000,
      masterHeartsDateKey: "2026-12-22",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Exiting Master Mode restores normal hearts and coins and stores weekly reward claim week
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).update({
      isMasterMode: false,
      hearts: 4,
      coins: 60,
      masterHeartsDateKey: "",
      lastLeaderboardRewardWeek: "2026_W52",
      weeklyXp: 240,
      weeklyXpWeekKey: "2026_W52",
      updatedAt: new Date(Date.now() - 900),
    })
  );

  // Overly long reward week key rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE).update({
      lastLeaderboardRewardWeek: "2026_W52_invalid_too_long_string",
      updatedAt: new Date(Date.now() - 850),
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
      weekKey: "2026_W52",
      lastWeekXp: 420,
      lastWeekKey: "2026_W51",
      level: 3,
      currentStreak: 4,
      equippedOutfit: "outfit_emerald",
      equippedAccessory: "acc_none",
      equippedBackground: "bg_twilight",
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("leaderboard").doc(ALICE).update({
      weekKey: "2026_W52_invalid_too_long_week_key",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("leaderboard").doc(ALICE).update({
      lastWeekXp: -10,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(bobDb.collection("leaderboard").get());
  await assertFails(bobDb.collection("leaderboard").doc(ALICE).update({ weeklyXp: 0 }));
});

test("Flashcards are strictly owner-only", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("flashcards").doc("c1").set({
      userId: ALICE,
      documentId: "doc_1",
      docTitle: "Physics Ch1",
      topic: "SI Units",
      front: "What is the SI unit of force?",
      back: "Newton (N = kg·m/s²)",
      hint: "Named after Sir Isaac...",
      mastered: false,
      reviewCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("flashcards").doc("c1").update({
      mastered: true,
      reviewCount: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE).collection("flashcards").get());
  await assertFails(bobDb.collection("users").doc(ALICE).collection("flashcards").doc("c1").delete());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).collection("flashcards").doc("c1").delete());
});

test("Friendships require requester PENDING create and recipient ACCEPTED update", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_789").firestore();
  const now = new Date(Date.now() - 2000);
  const pairId = `${ALICE}_${BOB}`;

  // Requester can create PENDING friendship
  await assertSucceeds(
    aliceDb.collection("friendships").doc(pairId).set({
      userIds: [ALICE, BOB],
      requesterId: ALICE,
      recipientId: BOB,
      requesterName: "Alice",
      requesterOutfit: "outfit_emerald",
      requesterAccessory: "acc_none",
      requesterBackground: "bg_twilight",
      requesterLevel: 3,
      recipientName: "Bob",
      recipientOutfit: "outfit_indigo",
      recipientAccessory: "acc_none",
      recipientBackground: "bg_meadow",
      recipientLevel: 2,
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Requester cannot self-accept
  await assertFails(
    aliceDb.collection("friendships").doc(pairId).update({
      status: "ACCEPTED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Outsider cannot read or delete
  await assertFails(charlieDb.collection("friendships").doc(pairId).get());
  await assertFails(charlieDb.collection("friendships").doc(pairId).delete());

  // Recipient can accept
  await assertSucceeds(
    bobDb.collection("friendships").doc(pairId).update({
      status: "ACCEPTED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Both participants can query their friendships via array-contains
  await assertSucceeds(aliceDb.collection("friendships").where("userIds", "array-contains", ALICE).get());
  await assertSucceeds(bobDb.collection("friendships").where("userIds", "array-contains", BOB).get());

  // Either participant can remove
  await assertSucceeds(aliceDb.collection("friendships").doc(pairId).delete());
});

test("1v1 friend battles enforce 5 questions, 50 XP stake, and participant access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_789").firestore();
  const now = new Date(Date.now() - 2000);
  const fiveQuestions = Array.from({ length: 5 }, (_, i) => ({
    id: `q_${i}`,
    type: "MULTIPLE_CHOICE",
    topic: "Physics",
    difficulty: "MEDIUM",
    prompt: `Exam Question ${i + 1}`,
    options: ["A", "B", "C", "D"],
    correctAnswer: "A",
    timeLimitSeconds: 20,
    explanation: "Because A.",
    sourceRef: "Doc 1",
  }));

  const validBattle = {
    participantIds: [ALICE, BOB],
    challengerId: ALICE,
    challengerName: "Alice",
    challengerOutfit: "outfit_emerald",
    challengerAccessory: "acc_none",
    challengerBackground: "bg_twilight",
    opponentId: BOB,
    opponentName: "Bob",
    opponentOutfit: "outfit_indigo",
    opponentAccessory: "acc_none",
    opponentBackground: "bg_meadow",
    docTitle: "Physics Ch1",
    studyDocId: "doc_1",
    studyGuide: "Key formula: F = m * a.",
    status: "LOBBY",
    challengerReady: false,
    opponentReady: false,
    challengerStudyChoice: "PENDING",
    opponentStudyChoice: "PENDING",
    questions: fiveQuestions,
    challengerAnswers: [],
    opponentAnswers: [],
    challengerScore: 0,
    challengerPoints: 0,
    challengerTotalTimeMs: 0,
    challengerFinished: false,
    challengerSettled: false,
    opponentScore: 0,
    opponentPoints: 0,
    opponentTotalTimeMs: 0,
    opponentFinished: false,
    opponentSettled: false,
    winnerId: "",
    loserId: "",
    xpStake: 50,
    createdAt: now,
    updatedAt: now,
  };

  // Reject wrong question count, wrong XP stake, or pre-ready create
  await assertFails(
    aliceDb.collection("battles").doc("bad_q").set({ ...validBattle, questions: fiveQuestions.slice(0, 4) })
  );
  await assertFails(
    aliceDb.collection("battles").doc("bad_xp").set({ ...validBattle, xpStake: 100 })
  );
  await assertFails(
    aliceDb.collection("battles").doc("bad_ready").set({ ...validBattle, challengerReady: true })
  );

  // Valid creation succeeds
  await assertSucceeds(aliceDb.collection("battles").doc("b1").set(validBattle));

  // Outsider cannot read or update
  await assertFails(charlieDb.collection("battles").doc("b1").get());
  await assertFails(charlieDb.collection("battles").doc("b1").update({ status: "IN_PROGRESS", updatedAt: now }));

  // Cannot mutate questions or exceed 50 speed points
  await assertFails(
    bobDb.collection("battles").doc("b1").update({ questions: fiveQuestions.slice(0, 3), updatedAt: new Date(Date.now() - 1000) })
  );
  await assertFails(
    aliceDb.collection("battles").doc("b1").update({ challengerPoints: 60, updatedAt: new Date(Date.now() - 1000) })
  );

  // Lobby study choice & dual-ready transition to IN_PROGRESS
  await assertSucceeds(
    aliceDb.collection("battles").doc("b1").update({
      challengerStudyChoice: "LEARN",
      challengerReady: true,
      updatedAt: new Date(Date.now() - 950),
    })
  );
  await assertSucceeds(
    bobDb.collection("battles").doc("b1").update({
      opponentStudyChoice: "SKIP",
      opponentReady: true,
      status: "IN_PROGRESS",
      updatedAt: new Date(Date.now() - 930),
    })
  );

  // Participants can submit per-question answers, speed points, and complete battle
  const sampleAnswers = [
    { correct: true, timeMs: 3200 },
    { correct: true, timeMs: 4100 },
    { correct: false, timeMs: 9000 },
    { correct: true, timeMs: 2800 },
    { correct: true, timeMs: 5000 },
  ];
  await assertSucceeds(
    aliceDb.collection("battles").doc("b1").update({
      status: "IN_PROGRESS",
      challengerAnswers: sampleAnswers,
      challengerScore: 4,
      challengerTotalTimeMs: 24100,
      challengerFinished: true,
      updatedAt: new Date(Date.now() - 900),
    })
  );
  await assertSucceeds(
    bobDb.collection("battles").doc("b1").update({
      status: "COMPLETED",
      opponentAnswers: sampleAnswers,
      opponentScore: 4,
      challengerPoints: 35,
      opponentPoints: 25,
      opponentTotalTimeMs: 38000,
      opponentFinished: true,
      winnerId: ALICE,
      loserId: BOB,
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // Settlement flag update allowed
  await assertSucceeds(
    aliceDb.collection("battles").doc("b1").update({
      challengerSettled: true,
      updatedAt: new Date(Date.now() - 700),
    })
  );

  // Completed battle can be deleted by participant
  await assertSucceeds(bobDb.collection("battles").doc("b1").delete());
});
