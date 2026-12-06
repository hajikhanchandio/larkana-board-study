const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_student_01";
const BOB_UID = "bob_student_02";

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

function validProfilePayload(uid, now = new Date(Date.now() - 2000)) {
  return {
    userId: uid,
    displayName: "Ayesha Bhutto",
    email: "ayesha@example.com",
    selectedClass: "11",
    academicGroup: "PRE_MEDICAL",
    district: "Larkana",
    dailyGoalMcqs: 20,
    streakDays: 1,
    totalMcqsSolved: 0,
    totalCorrectMcqs: 0,
    totalTestsTaken: 0,
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated user cannot read or write profiles, quizzes, bookmarks, or goals", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("quizAttempts").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("bookmarks").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("studyGoals").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("tutorChats").get()
  );
});

test("Student profile: owner create, partial update, cross-user denial, and ghost field rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Valid create
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID))
  );

  // Valid partial update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      selectedClass: "12",
      totalMcqsSolved: 10,
      totalCorrectMcqs: 8,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user read & write blocked
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field / shadow update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Future",
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject @DocumentId "id" key on create
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      id: BOB_UID,
      ...validProfilePayload(BOB_UID),
    })
  );
});

test("Quiz attempts: owner create/list succeed; update rejected; invalid score rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const attemptRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("quizAttempts")
    .doc("att_001");

  await assertSucceeds(
    attemptRef.set({
      userId: ALICE_UID,
      subjectId: "physics_11",
      subjectName: "Physics",
      chapterTitle: "Vectors & Equilibrium",
      classLevel: "11",
      mode: "PRACTICE",
      score: 9,
      totalQuestions: 10,
      durationSeconds: 185,
      createdAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("quizAttempts").get()
  );

  // Immutable attempts cannot be updated
  await assertFails(attemptRef.update({ score: 10 }));

  // Bob cannot read Alice's quiz attempts
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("quizAttempts").get()
  );

  // Invalid score > totalQuestions rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("quizAttempts")
      .doc("att_bad")
      .set({
        userId: ALICE_UID,
        subjectId: "physics_11",
        subjectName: "Physics",
        chapterTitle: "Kinematics",
        classLevel: "11",
        mode: "MONTHLY_TEST",
        score: 25,
        totalQuestions: 20,
        durationSeconds: 300,
        createdAt: new Date(Date.now() - 1000),
      })
  );
});

test("Bookmarks & Exam Prep Tasks: owner CRUD and isolation verified", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1500);

  const bmRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("bookmarks")
    .doc("bm_01");

  await assertSucceeds(
    bmRef.set({
      userId: ALICE_UID,
      itemType: "NOTE",
      title: "Newton's Second Law",
      subtitle: "Class 9 Physics • Ch 3",
      content: "F = ma. Force is directly proportional to rate of change of momentum.",
      subjectId: "physics_9",
      classLevel: "9",
      createdAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("bookmarks").get()
  );
  await assertFails(bmRef.update({ title: "Edited" }));
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("bookmarks").doc("bm_01").delete()
  );
  await assertSucceeds(bmRef.delete());

  const goalRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("studyGoals")
    .doc("goal_01");

  await assertSucceeds(
    goalRef.set({
      userId: ALICE_UID,
      title: "Revise Chemical Bonding Past Paper Qs",
      subjectName: "Chemistry",
      classLevel: "11",
      done: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    goalRef.update({
      done: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    goalRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Tutor chats: owner save, rename, update, list, delete succeed; cross-user and tampered writes fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  const chatRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("tutorChats")
    .doc("chat_01");

  await assertSucceeds(
    chatRef.set({
      userId: ALICE_UID,
      title: "Newton's Second Law",
      subjectId: "phy_9",
      subjectName: "Physics",
      preferredLanguage: "en",
      preview: "F = ma relates force, mass, and acceleration.",
      messageCount: 2,
      messages: [
        { id: "m1", role: "user", text: "Explain Newton's 2nd law", timestampMs: 1700000000000 },
        { id: "m2", role: "assistant", text: "F = ma relates force, mass, and acceleration.", timestampMs: 1700000001000 }
      ],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Rename chat (partial update)
  await assertSucceeds(
    chatRef.update({
      title: "Dynamics Formulas",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // List own chats (matches observeTutorChats query)
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("tutorChats")
      .orderBy("updatedAt", "desc")
      .limit(40)
      .get()
  );

  // Cross-user isolation
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("tutorChats").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("tutorChats").doc("chat_01").update({
      title: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("tutorChats").doc("chat_01").delete()
  );

  // Immutable createdAt and ghost-field guards
  await assertFails(
    chatRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    chatRef.update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Owner delete
  await assertSucceeds(chatRef.delete());
});
