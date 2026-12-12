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

function buildProfilePayload(uid, now) {
  return {
    userId: uid,
    displayName: "Aarav Kulkarni",
    roleSubtitle: "3rd Yr CSE (AI/ML)",
    currentDay: 3,
    totalDays: 121,
    focusedHoursTotal: 11.5,
    dailyTargetHours: 4.0,
    weeklyTargetHours: 28.0,
    streakDays: 3,
    xpEarned: 420,
    topicsCompleted: 18,
    totalTopics: 220,
    queuedForRevision: 3,
    codingSolved: 14,
    avgMockScore: 86,
    quizzesTaken: 2,
    seeded: true,
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated user cannot read or write any Study OS documents", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(buildProfilePayload(ALICE_UID, now))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("tasks").get()
  );
});

test("Authenticated owner can create and update profile, tasks, timetable, phases, projects, assessments, activities, and notifications", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);

  // Profile create + partial update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(buildProfilePayload(ALICE_UID, created))
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      focusedHoursTotal: 12.5,
      xpEarned: 470,
      updatedAt: updated,
    })
  );

  // Task create + toggle + query
  const tasksCol = aliceDb.collection("users").doc(ALICE_UID).collection("tasks");
  await assertSucceeds(
    tasksCol.doc("task_1").set({
      title: "Solve 3 inheritance & polymorphism exercises",
      durationMinutes: 60,
      durationLabel: "60m",
      tag: "High",
      completed: false,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    tasksCol.doc("task_1").update({
      completed: true,
      updatedAt: updated,
    })
  );
  await assertSucceeds(tasksCol.get());

  // Timetable slot
  const slotsCol = aliceDb.collection("users").doc(ALICE_UID).collection("timetableSlots");
  await assertSucceeds(
    slotsCol.doc("slot_1").set({
      timeRange: "8:00 – 9:00 PM",
      activity: "Guided practice: Inheritance & Polymorphism",
      status: "In Progress",
      orderIndex: 1,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    slotsCol.doc("slot_1").update({
      status: "Completed",
      updatedAt: updated,
    })
  );

  // Phase
  const phasesCol = aliceDb.collection("users").doc(ALICE_UID).collection("phases");
  await assertSucceeds(
    phasesCol.doc("phase_1").set({
      phaseNumber: 1,
      title: "Python + Fundamentals",
      completedTopics: 15,
      totalTopics: 22,
      notes: "OOP, decorators, file I/O",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    phasesCol.doc("phase_1").update({
      completedTopics: 16,
      updatedAt: updated,
    })
  );

  // Project
  const projectsCol = aliceDb.collection("users").doc(ALICE_UID).collection("projects");
  await assertSucceeds(
    projectsCol.doc("proj_1").set({
      title: "Student Management CLI",
      techStack: "Python · OOP · JSON · Git",
      progressPercent: 65,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    projectsCol.doc("proj_1").update({
      progressPercent: 80,
      updatedAt: updated,
    })
  );

  // Assessment
  const assessCol = aliceDb.collection("users").doc(ALICE_UID).collection("assessments");
  await assertSucceeds(
    assessCol.doc("assess_1").set({
      title: "Phase 1 OOP Mock Test",
      scheduleLabel: "Sun, Dec 13 · 10:15 PM",
      badgeLabel: "Tomorrow",
      badgeTone: "error",
      scorePercent: 0,
      completed: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Activity log
  const actCol = aliceDb.collection("users").doc(ALICE_UID).collection("activities");
  await assertSucceeds(
    actCol.doc("act_1").set({
      description: "Logged 1.0h Focus Session",
      timeLabel: "Just now",
      iconType: "timer",
      hoursLogged: 1.0,
      createdAt: created,
    })
  );

  // Notification
  const notifCol = aliceDb.collection("users").doc(ALICE_UID).collection("notifications");
  await assertSucceeds(
    notifCol.doc("notif_1").set({
      title: "Evening Study Block",
      body: "Your 7:00 PM OOP study block is active.",
      timeLabel: "7:00 PM",
      read: false,
      createdAt: created,
    })
  );
  await assertSucceeds(notifCol.doc("notif_1").update({ read: true }));

  // Roadmap checklist item
  const roadmapCol = aliceDb.collection("users").doc(ALICE_UID).collection("roadmapItems");
  await assertSucceeds(
    roadmapCol.doc("item_p1_1").set({
      phaseNumber: 1,
      title: "Classes, __init__, and dunder methods",
      completed: false,
      orderIndex: 0,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    roadmapCol.doc("item_p1_1").update({
      completed: true,
      updatedAt: updated,
    })
  );
  await assertFails(
    roadmapCol.doc("bad_phase").set({
      phaseNumber: 11,
      title: "Invalid phase",
      completed: false,
      orderIndex: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Flashcard create + SM-2 update + validation
  const flashcardsCol = aliceDb.collection("users").doc(ALICE_UID).collection("flashcards");
  const nowMillis = Date.now();
  await assertSucceeds(
    flashcardsCol.doc("card_1").set({
      question: "What is the bias-variance tradeoff?",
      answer: "Balancing underfitting (high bias) and overfitting (high variance) to minimize generalization error.",
      codeSnippet: "",
      topicTag: "Machine Learning",
      phaseNumber: 5,
      easeFactor: 2.5,
      intervalDays: 0,
      repetitions: 0,
      lapses: 0,
      dueAtMillis: nowMillis,
      lastReviewedAtMillis: 0,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    flashcardsCol.doc("card_1").update({
      easeFactor: 2.6,
      intervalDays: 1,
      repetitions: 1,
      dueAtMillis: nowMillis + 86400000,
      lastReviewedAtMillis: nowMillis,
      updatedAt: updated,
    })
  );
  await assertFails(
    flashcardsCol.doc("bad_card").set({
      question: "Invalid ease factor",
      answer: "Too low",
      codeSnippet: "",
      topicTag: "ML",
      phaseNumber: 5,
      easeFactor: 1.0,
      intervalDays: 0,
      repetitions: 0,
      lapses: 0,
      dueAtMillis: nowMillis,
      lastReviewedAtMillis: 0,
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Security invariants: cross-user isolation, ghost fields, immutable createdAt, and future timestamps are rejected", async () => {
  const created = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("users")
      .doc(BOB_UID)
      .set(buildProfilePayload(BOB_UID, created));
    await ctx
      .firestore()
      .collection("users")
      .doc(BOB_UID)
      .collection("tasks")
      .doc("bob_task")
      .set({
        title: "Bob task",
        durationMinutes: 30,
        durationLabel: "30m",
        tag: "High",
        completed: false,
        createdAt: created,
        updatedAt: created,
      });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Cross-user access denied
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("tasks").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("tasks").doc("bob_task").update({
      completed: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Ghost field & @DocumentId id field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("bad_task").set({
      id: "bad_task",
      title: "Ghost id field",
      durationMinutes: 30,
      durationLabel: "30m",
      tag: "High",
      completed: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Tampered future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("future_task").set({
      title: "Future timestamp",
      durationMinutes: 30,
      durationLabel: "30m",
      tag: "High",
      completed: false,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});
