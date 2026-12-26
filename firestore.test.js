const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const SCHOOL_ID = "482915";
const ADMIN_DEV = "dev_admin_001";
const TEACHER_DEV = "dev_teacher_002";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function buildStudentPayload(schoolId, created, updated) {
  return {
    schoolId,
    createdAt: created,
    updatedAt: updated,
    studentNameEn: "Nusrat Jahan Mim",
    studentNameBn: "নুসরাত জাহান মিম",
    fatherNameEn: "Kamrul Hasan",
    motherNameEn: "Salma Begum",
    dateOfBirth: "14/03/2016",
    guardianPhone: "01711000001",
    address: "Purbo Para, Ward 3, Kachua, Chandpur",
    photoBase64: "abc123samplebase64photo",
    rollNumber: "01",
    nextYearRollNumber: "02",
    classLevel: "Class 4",
    section: "A",
    academicYear: 2026,
    totalSchoolDays: 180,
    daysPresent: 168,
    promotionStatus: "Promoted",
    customValues: { cf_brn: "20161234567890123" },
    subjectValues: { sub_bangla__f_term1: "88" },
    examResults: { exam_1__es_bangla: "85", exam_2__es_math: "92" },
    sectorNotes: { fixed_name: "Verified" },
    lastUpdatedByName: "Head Teacher Karim",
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

test("Global schools listing and legacy unauthenticated user paths are blocked", async () => {
  const teacherDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(teacherDb.collection("schools").get());
  await assertFails(teacherDb.collection("users").doc("any_uid").get());
  await assertFails(teacherDb.collection("users").doc("any_uid").collection("students").get());
});

test("Shared School ID supports multi-teacher access without login, class attendance logs, exam results, and pending confirmations", async () => {
  const adminDb = testEnv.unauthenticatedContext().firestore();
  const created = new Date(Date.now() - 10000);
  const schoolRef = adminDb.collection("schools").doc(SCHOOL_ID);

  // Direct unapproved self-creation of non-master school must be blocked
  const workspacePayload = {
    schoolId: SCHOOL_ID,
    schoolName: "Purbo Para Govt. Primary School",
    emisCode: "91020401",
    upazilaDistrict: "Sadar, Cumilla",
    defaultAcademicYear: 2026,
    lastAutoRolloverYear: 0,
    teachersPanelVersion: 2,
    adminDeviceId: ADMIN_DEV,
    adminName: "Head Teacher Karim",
    teachers: [{ deviceId: ADMIN_DEV, name: "Head Teacher Karim", phoneNumber: "+8801711000000", passwordHash: "aabbcc", role: "ADMIN", joinedAtMs: 1700000000000 }],
    examConfigs: [
      { examId: "exam_1", title: "1st Term Exam", subjects: [] },
      { examId: "exam_2", title: "2nd Term Exam", subjects: [] },
      { examId: "exam_3", title: "Final Exam", subjects: [] },
    ],
    recentMessages: [],
    createdAt: created,
    updatedAt: created,
  };
  await assertFails(schoolRef.set(workspacePayload));

  // Approved onboarding via Master Admin 5-min PIN -> atomic batch burn + workspace create
  const { serverTimestamp } = require("firebase/firestore");
  const reqRef = adminDb.collection("masterSchoolRequests").doc(`NS_${SCHOOL_ID}`);
  await assertSucceeds(
    reqRef.set({
      requestId: `NS_${SCHOOL_ID}`,
      requestType: "NEW_SCHOOL",
      schoolId: SCHOOL_ID,
      schoolName: "Purbo Para Govt. Primary School",
      adminName: "Head Teacher Karim",
      adminPhone: "+8801711000000",
      normalizedDigits: "01711000000",
      status: "PENDING",
      oneTimePinHash: "",
      oneTimePinUsed: false,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    reqRef.update({
      status: "PIN_ISSUED",
      oneTimePinHash: "f".repeat(64),
      oneTimePinUsed: false,
      pinIssuedAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  const activateBatch = adminDb.batch();
  activateBatch.update(reqRef, {
    status: "ACTIVATED",
    oneTimePinUsed: true,
    oneTimePinHash: "",
    updatedAt: serverTimestamp(),
  });
  activateBatch.set(schoolRef, workspacePayload);
  await assertSucceeds(activateBatch.commit());

  // Another teacher joins same school ID with phoneNumber & passwordHash
  await assertSucceeds(
    schoolRef.update({
      teachersPanelVersion: 2,
      teachers: [
        { deviceId: ADMIN_DEV, name: "Head Teacher Karim", phoneNumber: "+8801711000000", passwordHash: "aabbcc", role: "ADMIN", joinedAtMs: 1700000000000 },
        { deviceId: TEACHER_DEV, name: "Ayesha Khatun", phoneNumber: "+8801811000001", passwordHash: "ddeeff", role: "USER", joinedAtMs: 1700000001000 },
      ],
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Student with examResults and photoBase64
  const stuRef = schoolRef.collection("students").doc("stu_1");
  await assertSucceeds(stuRef.set(buildStudentPayload(SCHOOL_ID, created, created)));
  await assertSucceeds(
    stuRef.update({
      examResults: { exam_1__es_bangla: "91", exam_3__es_math: "96" },
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Class-separated attendance sheet log
  const attRef = schoolRef.collection("attendanceLogs").doc("2026_Class_4_2026-11-21");
  await assertSucceeds(
    attRef.set({
      schoolId: SCHOOL_ID,
      academicYear: 2026,
      classLevel: "Class 4",
      dateKey: "2026-11-21",
      monthKey: "2026-11",
      statuses: { stu_1: "P" },
      markedByName: "Head Teacher Karim",
      createdAt: created,
      updatedAt: created,
    })
  );

  // User teacher submits pending change -> Admin approves
  const pendingRef = schoolRef.collection("pendingChanges").doc("chg_1");
  await assertSucceeds(
    pendingRef.set({
      schoolId: SCHOOL_ID,
      entityType: "STUDENT_UPDATE",
      targetId: "stu_1",
      submittedByDeviceId: TEACHER_DEV,
      submittedByName: "Ayesha Khatun",
      summary: "Updated Class 4 Roll 01 marks",
      detailsText: "Bangla 1st Term = 91",
      payloadJson: '{"id":"stu_1"}',
      status: "PENDING",
      reviewedByName: "",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    pendingRef.update({
      status: "APPROVED",
      reviewedByName: "Head Teacher Karim",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // School chat message
  await assertSucceeds(
    schoolRef.collection("messages").doc("msg_1").set({
      schoolId: SCHOOL_ID,
      roomId: SCHOOL_ID,
      senderUid: TEACHER_DEV,
      senderName: "Ayesha Khatun",
      tag: "Exam / Marks",
      text: "Class 4 marks uploaded for confirmation.",
      editedFlag: false,
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Rejects oversized photoBase64, non-PENDING initial change, and cross-school writes; allows web-compatible fields", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  const created = new Date(Date.now() - 10000);
  const schoolRef = db.collection("schools").doc(SCHOOL_ID);

  // Web-style student payload (numeric rollNumber, overviewComment, LEVEL custom field, FAILED notice)
  await assertSucceeds(
    schoolRef.collection("students").doc("web_stu_1").set({
      schoolId: SCHOOL_ID,
      studentNameBn: "রহিম উদ্দিন",
      rollNumber: 5,
      classLevel: "Class 4",
      academicYear: 2026,
      overviewComment: "Good progress in Bangla reading.",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    schoolRef.collection("customFields").doc("cf_level_1").set({
      schoolId: SCHOOL_ID,
      category: "Academic",
      label: "Reading Fluently",
      fieldType: "LEVEL",
      resetsYearly: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    schoolRef.collection("parentNotices").doc("notice_failed_1").set({
      schoolId: SCHOOL_ID,
      audienceType: "FAILED",
      targetLabel: "Failed Students - Class 4",
      recipientCount: 3,
      channel: "WHATSAPP",
      messageBody: "Assalamu Alaikum/ Adab. Please meet the Headmaster.",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cross-school tampering must still fail
  const wrongSchool = buildStudentPayload("999999", created, created);
  await assertFails(schoolRef.collection("students").doc("wrong_school").set(wrongSchool));

  const oversizedPhoto = buildStudentPayload(SCHOOL_ID, created, created);
  oversizedPhoto.photoBase64 = "a".repeat(140050);
  await assertFails(schoolRef.collection("students").doc("big_photo").set(oversizedPhoto));

  // User teacher cannot self-create an already-APPROVED pending change
  await assertFails(
    schoolRef.collection("pendingChanges").doc("cheat_1").set({
      schoolId: SCHOOL_ID,
      entityType: "STUDENT_UPDATE",
      targetId: "stu_1",
      submittedByDeviceId: TEACHER_DEV,
      submittedByName: "Ayesha",
      summary: "Cheat",
      payloadJson: "{}",
      status: "APPROVED",
      reviewedByName: "Self",
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Allows chunked private APK storage under schools/{schoolId}/appReleaseChunks with strict limits", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  const created = new Date(Date.now() - 5000);
  const schoolRef = db.collection("schools").doc(SCHOOL_ID);

  await assertSucceeds(
    schoolRef.collection("appReleaseChunks").doc("v12_chunk_0").set({
      schoolId: SCHOOL_ID,
      versionCode: 12,
      versionName: "2.1",
      fileName: "My_School_v2.1.apk",
      chunkIndex: 0,
      totalChunks: 1,
      totalSizeBytes: 1024,
      dataBase64: "UEsDBBQAAAAI",
      createdAt: created,
    })
  );

  await assertSucceeds(schoolRef.collection("appReleaseChunks").get());

  // Rejects oversized dataBase64 (> 800000 chars)
  await assertFails(
    schoolRef.collection("appReleaseChunks").doc("v12_chunk_bad").set({
      schoolId: SCHOOL_ID,
      versionCode: 12,
      versionName: "2.1",
      fileName: "My_School_v2.1.apk",
      chunkIndex: 0,
      totalChunks: 1,
      totalSizeBytes: 1024,
      dataBase64: "a".repeat(800010),
      createdAt: created,
    })
  );

  // Rejects non-integer versionCode
  await assertFails(
    schoolRef.collection("appReleaseChunks").doc("v12_chunk_bad2").set({
      schoolId: SCHOOL_ID,
      versionCode: "12",
      versionName: "2.1",
      fileName: "My_School_v2.1.apk",
      chunkIndex: 0,
      totalChunks: 1,
      totalSizeBytes: 1024,
      dataBase64: "UEsDBBQAAAAI",
      createdAt: created,
    })
  );
});

test("Supports studentMarks subcollection, auditLogs, systemSnapshots, uniqueStudentId, and soft-delete without deleting students", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  const created = new Date(Date.now() - 5000);
  const schoolRef = db.collection("schools").doc(SCHOOL_ID);

  const stuRef = schoolRef.collection("students").doc("stu_preserve_1");
  await assertSucceeds(stuRef.set(buildStudentPayload(SCHOOL_ID, created, created)));

  // Partial update adding uniqueStudentId & soft delete
  await assertSucceeds(
    stuRef.update({
      uniqueStudentId: "STU_2026_001",
      isDeleted: true,
      deletedAtMs: 1730000000000,
      deletedBy: "Head Teacher Karim",
      updatedAt: created,
    })
  );

  // studentMarks subcollection create + partial update
  const markRef = schoolRef.collection("studentMarks").doc("stu_preserve_1");
  await assertSucceeds(
    markRef.set({
      schoolId: SCHOOL_ID,
      studentDocId: "stu_preserve_1",
      uniqueStudentId: "STU_2026_001",
      academicYear: 2026,
      marks: { "exam_1__b1_01_2026": "89" },
      updatedByName: "Ayesha Khatun",
      updatedAtMs: 1730000001000,
      updatedAt: created,
    })
  );
  await assertFails(markRef.delete());

  // auditLogs create + undo update (delete blocked)
  const logRef = schoolRef.collection("auditLogs").doc("log_1");
  await assertSucceeds(
    logRef.set({
      schoolId: SCHOOL_ID,
      actorName: "Ayesha Khatun",
      actorRole: "USER",
      actionType: "MARKS_SAVE",
      targetId: "stu_preserve_1",
      summary: "Saved Bangla marks",
      beforePayloadJson: "{}",
      afterPayloadJson: "{}",
      undone: false,
      createdAtMs: 1730000002000,
      createdAt: created,
    })
  );
  await assertFails(logRef.delete());

  // systemSnapshots create (delete blocked)
  const snapRef = schoolRef.collection("systemSnapshots").doc("snap_1");
  await assertSucceeds(
    snapRef.set({
      schoolId: SCHOOL_ID,
      title: "Before CSV Import",
      createdByName: "Head Teacher Karim",
      payloadJson: "[]",
      studentCount: 1,
      rolledBack: false,
      createdAtMs: 1730000003000,
      createdAt: created,
    })
  );
  await assertFails(snapRef.delete());
});

test("Supports guardianAccounts with PENDING create, Admin approval update, and strict validation", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  const created = new Date(Date.now() - 5000);
  const schoolRef = db.collection("schools").doc(SCHOOL_ID);
  const gRef = schoolRef.collection("guardianAccounts").doc("8801711000001");

  // Rejects creating pre-APPROVED guardian account directly
  await assertFails(
    gRef.set({
      schoolId: SCHOOL_ID,
      phoneNumber: "+8801711000001",
      passwordHash: "a".repeat(64),
      approvalStatus: "APPROVED",
      verifiedStudentIds: ["stu_1"],
      studentPreview: "Rahim (Roll 01)",
      requestedAtMs: 1730000000000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Rejects short/missing password hash
  await assertFails(
    gRef.set({
      schoolId: SCHOOL_ID,
      phoneNumber: "+8801711000001",
      passwordHash: "1234",
      approvalStatus: "PENDING",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid PENDING registration succeeds
  await assertSucceeds(
    gRef.set({
      schoolId: SCHOOL_ID,
      phoneNumber: "+8801711000001",
      passwordHash: "b".repeat(64),
      approvalStatus: "PENDING",
      verifiedStudentIds: ["stu_1"],
      studentPreview: "Rahim (Roll 01)",
      requestedAtMs: 1730000000000,
      reviewedAtMs: 0,
      reviewedByName: "",
      passwordResetPending: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(gRef.get());

  // Admin approval partial update succeeds
  await assertSucceeds(
    gRef.update({
      approvalStatus: "APPROVED",
      reviewedByName: "Head Teacher Karim",
      reviewedAtMs: 1730000005000,
      passwordResetPending: false,
      updatedAt: created,
    })
  );

  // Rejects invalid approvalStatus value
  await assertFails(
    gRef.update({
      approvalStatus: "SUPERUSER",
      updatedAt: created,
    })
  );

  // Admin remove works
  await assertSucceeds(gRef.delete());
});

test("Supports isolated pinAccounts subcollection for Bank-Style Admin-Issued PIN auth", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  const created = new Date(Date.now() - 5000);
  const schoolRef = db.collection("schools").doc(SCHOOL_ID);
  const pRef = schoolRef.collection("pinAccounts").doc("G_01711000001");

  // Pending Guardian request with no self-chosen PIN hash succeeds
  await assertSucceeds(
    pRef.set({
      schoolId: SCHOOL_ID,
      role: "GUARDIAN",
      isPrimaryAdmin: false,
      fullName: "Kamrul Hasan",
      phoneNumber: "+8801711000001",
      normalizedDigits: "01711000001",
      childClass: "Class 4",
      childRoll: "01",
      childPreview: "Nusrat Jahan (Class 4 • R-01)",
      verifiedStudentIds: ["stu_1"],
      approvalStatus: "PENDING",
      requestType: "NEW_ACCOUNT",
      pinHash: "",
      vaultPinProtected: "",
      requestedAtMs: 1730000000000,
      reviewedAtMs: 0,
      issuedAtMs: 0,
      issuedByName: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Admin approval issuing PIN succeeds
  await assertSucceeds(
    pRef.update({
      approvalStatus: "APPROVED",
      pinHash: "c".repeat(64),
      vaultPinProtected: "v1:aabbccdd",
      issuedByName: "Head Teacher Karim",
      issuedAtMs: 1730000005000,
      reviewedAtMs: 1730000005000,
      updatedAt: created,
    })
  );

  // Rejects cross-school pinAccount write
  await assertFails(
    schoolRef.collection("pinAccounts").doc("T_01811000001").set({
      schoolId: "999999",
      role: "TEACHER",
      approvalStatus: "PENDING",
      requestType: "NEW_ACCOUNT",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Rejects invalid role value
  await assertFails(
    pRef.update({
      role: "SUPERADMIN",
      updatedAt: created,
    })
  );
});

test("Master Control Plane enforces 139783 immutability, 5-min PIN burn/expiry, and soft-archive-before-purge", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  const { serverTimestamp } = require("firebase/firestore");
  const created = new Date(Date.now() - 10000);
  const masterRef = db.collection("schools").doc("139783");
  const masterRegRef = db.collection("masterSchoolRegistry").doc("139783");

  // Master school 139783 can be initialized as ACTIVE, never suspended/archived/deleted
  await assertSucceeds(
    masterRef.set({
      schoolId: "139783",
      schoolName: "Sreepur Masjid Bari GPS",
      schoolStatus: "ACTIVE",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(masterRef.update({ schoolStatus: "SUSPENDED", updatedAt: created }));
  await assertFails(masterRef.update({ schoolStatus: "SOFT_ARCHIVED", updatedAt: created }));
  await assertFails(masterRef.delete());

  await assertFails(
    masterRegRef.set({
      schoolId: "139783",
      schoolName: "Sreepur Masjid Bari GPS",
      schoolStatus: "SOFT_ARCHIVED",
      isMasterSchool: true,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    masterRegRef.set({
      schoolId: "139783",
      schoolName: "Sreepur Masjid Bari GPS",
      schoolStatus: "ACTIVE",
      isMasterSchool: true,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(masterRegRef.delete());

  // Cannot submit onboarding or reset request targeting Master School 139783
  await assertFails(
    db.collection("masterSchoolRequests").doc("AR_139783_01711000000").set({
      requestId: "AR_139783_01711000000",
      requestType: "ADMIN_PIN_RESET",
      schoolId: "139783",
      status: "PENDING",
      oneTimePinHash: "",
      oneTimePinUsed: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Demo school soft-archive before purge enforcement
  const demoId = "777888";
  const demoReq = db.collection("masterSchoolRequests").doc(`NS_${demoId}`);
  const demoRef = db.collection("schools").doc(demoId);
  const demoRegRef = db.collection("masterSchoolRegistry").doc(demoId);

  await assertSucceeds(
    demoReq.set({
      requestId: `NS_${demoId}`,
      requestType: "NEW_SCHOOL",
      schoolId: demoId,
      schoolName: "Demo Primary School",
      status: "PENDING",
      oneTimePinHash: "",
      oneTimePinUsed: false,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    demoReq.update({
      status: "PIN_ISSUED",
      oneTimePinHash: "e".repeat(64),
      oneTimePinUsed: false,
      pinIssuedAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  const demoBatch = db.batch();
  demoBatch.update(demoReq, {
    status: "ACTIVATED",
    oneTimePinUsed: true,
    oneTimePinHash: "",
    updatedAt: serverTimestamp(),
  });
  demoBatch.set(demoRef, {
    schoolId: demoId,
    schoolName: "Demo Primary School",
    schoolStatus: "ACTIVE",
    createdAt: created,
    updatedAt: created,
  });
  await assertSucceeds(demoBatch.commit());

  // Reusing burned PIN must fail
  await assertFails(
    demoReq.update({
      status: "ACTIVATED",
      oneTimePinUsed: true,
      oneTimePinHash: "",
      updatedAt: serverTimestamp(),
    })
  );

  // Deleting ACTIVE demo school directly must fail
  await assertFails(demoRef.delete());

  // Soft-archive demo school first, then purge succeeds
  await assertSucceeds(
    demoRegRef.set({
      schoolId: demoId,
      schoolName: "Demo Primary School",
      schoolStatus: "SOFT_ARCHIVED",
      isMasterSchool: false,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(demoRef.delete());
});




