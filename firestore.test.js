const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const STUDENT_UID = "student_rahul_1";
const OTHER_STUDENT_UID = "student_priya_2";
const TEACHER_UID = "teacher_sharma_3";
const ADMIN_UID = "super_admin_nitesh";
const ADMIN_EMAIL = "niteshkushwah0912@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 2000) {
  return new Date(Date.now() - msOffset);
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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("courses").where("published", "==", true).get()
  );
  await assertFails(unauthDb.collection("users").doc(STUDENT_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(STUDENT_UID).set({
      userId: STUDENT_UID,
      name: "Unauth",
      email: "a@b.com",
      role: "student",
      targetExam: "JEE",
      preferredLanguage: "en",
      totalPoints: 0,
      streakDays: 0,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("Student user registration prevents role escalation and isolates PII", async () => {
  const studentDb = testEnv.authenticatedContext(STUDENT_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_STUDENT_UID).firestore();

  // Student cannot self-register as teacher or super_admin
  await assertFails(
    studentDb.collection("users").doc(STUDENT_UID).set({
      userId: STUDENT_UID,
      name: "Rahul",
      email: "rahul@example.com",
      role: "super_admin",
      targetExam: "JEE",
      preferredLanguage: "en",
      totalPoints: 0,
      streakDays: 0,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );

  // Student can create own student profile
  await assertSucceeds(
    studentDb.collection("users").doc(STUDENT_UID).set({
      userId: STUDENT_UID,
      name: "Rahul Verma",
      email: "rahul@example.com",
      role: "student",
      targetExam: "JEE",
      preferredLanguage: "en",
      totalPoints: 100,
      streakDays: 1,
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );

  // Student cannot escalate role on update
  await assertFails(
    studentDb.collection("users").doc(STUDENT_UID).update({
      role: "teacher",
      updatedAt: pastDate(),
    })
  );

  // Student can update allowed profile fields
  await assertSucceeds(
    studentDb.collection("users").doc(STUDENT_UID).update({
      preferredLanguage: "hi",
      targetExam: "NEET",
      updatedAt: pastDate(),
    })
  );

  // Another student cannot read or list user profiles
  await assertFails(otherDb.collection("users").doc(STUDENT_UID).get());
  await assertFails(otherDb.collection("users").get());
});

test("Super Admin verified email can manage roles and list users, unverified spoof fails", async () => {
  const spoofAdminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: ADMIN_EMAIL,
      email_verified: false,
    })
    .firestore();
  await assertFails(spoofAdminDb.collection("users").get());

  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();

  await assertSucceeds(
    adminDb.collection("teachers").doc(TEACHER_UID).set({
      userId: TEACHER_UID,
      email: "sharma@aimclasses.in",
      grantedBy: ADMIN_UID,
      createdAt: pastDate(),
    })
  );
  await assertSucceeds(adminDb.collection("users").get());
});

test("Teacher can create courses/lessons/live classes/tests, students cannot", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("teachers").doc(TEACHER_UID).set({
      userId: TEACHER_UID,
      email: "sharma@aimclasses.in",
      grantedBy: ADMIN_UID,
      createdAt: pastDate(),
    });
  });

  const teacherDb = testEnv.authenticatedContext(TEACHER_UID).firestore();
  const studentDb = testEnv.authenticatedContext(STUDENT_UID).firestore();

  const coursePayload = {
    title: "Lakshya JEE Physics 2027",
    titleHi: "लक्ष्य JEE भौतिकी 2027",
    subtitle: "Complete Mechanics to Modern Physics",
    category: "JEE",
    batchName: "Lakshya 2027",
    teacherId: TEACHER_UID,
    teacherName: "Dr. R. K. Sharma",
    priceInr: 2499,
    originalPriceInr: 4999,
    freeCourse: false,
    published: true,
    language: "EN+HI",
    durationLabel: "12 Months",
    rating: 4.9,
    enrolledCount: 1250,
    thumbnailType: "hero",
    description: "Full JEE Main & Advanced Physics batch with DPP and live doubt solving.",
    createdAt: pastDate(5000),
    updatedAt: pastDate(5000),
  };

  await assertFails(
    studentDb.collection("courses").doc("jee_phy_1").set(coursePayload)
  );
  await assertSucceeds(
    teacherDb.collection("courses").doc("jee_phy_1").set(coursePayload)
  );

  // Student filtered published query succeeds; unfiltered list fails
  await assertSucceeds(
    studentDb.collection("courses").where("published", "==", true).get()
  );
  await assertFails(studentDb.collection("courses").get());

  // Teacher adds chapter lesson
  await assertSucceeds(
    teacherDb
      .collection("courses")
      .doc("jee_phy_1")
      .collection("lessons")
      .doc("lesson_1")
      .set({
        courseId: "jee_phy_1",
        teacherId: TEACHER_UID,
        chapterNumber: 1,
        chapterTitle: "Electrostatics",
        title: "Coulomb Law & Electric Field",
        lessonType: "video",
        videoUrl: "https://storage.googleapis.com/media-samples/sample.mp4",
        pdfUrl: "https://www.w3.org/WAI/ER/tests/xhtml/testfiles/resources/pdf/dummy.pdf",
        durationMinutes: 45,
        freePreview: true,
        published: true,
        createdAt: pastDate(),
        updatedAt: pastDate(),
      })
  );
});

test("Free course self-enrollment succeeds while paid enrollment bypass fails", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("courses").doc("free_course").set({
      title: "NCERT Foundation",
      titleHi: "NCERT फाउंडेशन",
      subtitle: "Free basics",
      category: "Foundation",
      batchName: "Aarambh",
      teacherId: TEACHER_UID,
      teacherName: "Dr. R. K. Sharma",
      priceInr: 0,
      originalPriceInr: 999,
      freeCourse: true,
      published: true,
      language: "EN+HI",
      durationLabel: "3 Months",
      rating: 4.8,
      enrolledCount: 500,
      thumbnailType: "classroom",
      description: "Free NCERT Foundation batch.",
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    });
    await db.collection("courses").doc("paid_course").set({
      title: "NEET Sankalp",
      titleHi: "NEET संकल्प",
      subtitle: "Paid batch",
      category: "NEET",
      batchName: "Sankalp",
      teacherId: TEACHER_UID,
      teacherName: "Dr. R. K. Sharma",
      priceInr: 3499,
      originalPriceInr: 5999,
      freeCourse: false,
      published: true,
      language: "EN+HI",
      durationLabel: "12 Months",
      rating: 4.9,
      enrolledCount: 900,
      thumbnailType: "hero",
      description: "Complete NEET batch.",
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    });
  });

  const studentDb = testEnv.authenticatedContext(STUDENT_UID).firestore();

  // Free enrollment succeeds
  await assertSucceeds(
    studentDb
      .collection("users")
      .doc(STUDENT_UID)
      .collection("enrollments")
      .doc("free_course")
      .set({
        userId: STUDENT_UID,
        courseId: "free_course",
        courseTitle: "NCERT Foundation",
        batchName: "Aarambh",
        paymentStatus: "FREE",
        orderId: "FREE_ENROLL",
        amountPaidInr: 0,
        completedLessonIds: [],
        progressPercent: 0,
        certificateIssued: false,
        certificateCode: "",
        createdAt: pastDate(3000),
        updatedAt: pastDate(3000),
      })
  );

  // Client cannot bypass payment to enroll in paid course
  await assertFails(
    studentDb
      .collection("users")
      .doc(STUDENT_UID)
      .collection("enrollments")
      .doc("paid_course")
      .set({
        userId: STUDENT_UID,
        courseId: "paid_course",
        courseTitle: "NEET Sankalp",
        batchName: "Sankalp",
        paymentStatus: "PAID",
        orderId: "fake_order",
        amountPaidInr: 3499,
        completedLessonIds: [],
        progressPercent: 0,
        certificateIssued: false,
        certificateCode: "",
        createdAt: pastDate(3000),
        updatedAt: pastDate(3000),
      })
  );

  // Client cannot create an order already marked PAID
  await assertFails(
    studentDb.collection("orders").doc("order_fake").set({
      userId: STUDENT_UID,
      courseIds: ["paid_course"],
      courseTitles: ["NEET Sankalp"],
      amountInr: 3499,
      razorpayOrderId: "order_123",
      razorpayPaymentId: "pay_123",
      status: "PAID",
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("Doubts, test attempts, rankings, and shadow update guards", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("teachers").doc(TEACHER_UID).set({
      userId: TEACHER_UID,
      email: "sharma@aimclasses.in",
      grantedBy: ADMIN_UID,
      createdAt: pastDate(),
    });
  });

  const studentDb = testEnv.authenticatedContext(STUDENT_UID).firestore();
  const teacherDb = testEnv.authenticatedContext(TEACHER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_STUDENT_UID).firestore();

  // Student submits doubt
  await assertSucceeds(
    studentDb.collection("doubts").doc("doubt_1").set({
      userId: STUDENT_UID,
      studentName: "Rahul",
      courseId: "jee_phy_1",
      courseTitle: "Lakshya JEE",
      subject: "Physics",
      question: "How does Gauss law apply to an infinite charged sheet?",
      replyText: "",
      repliedByName: "",
      status: "open",
      createdAt: pastDate(4000),
      updatedAt: pastDate(4000),
    })
  );

  // Shadow update with ghost field rejected
  await assertFails(
    teacherDb.collection("doubts").doc("doubt_1").update({
      replyText: "Use a cylindrical Gaussian pillbox.",
      repliedByName: "Dr. R. K. Sharma",
      status: "resolved",
      ghostField: true,
      updatedAt: pastDate(),
    })
  );

  // Teacher resolves doubt legitimately
  await assertSucceeds(
    teacherDb.collection("doubts").doc("doubt_1").update({
      replyText: "Use a cylindrical Gaussian pillbox.",
      repliedByName: "Dr. R. K. Sharma",
      status: "resolved",
      updatedAt: pastDate(),
    })
  );

  // Other student cannot read Rahul's doubt
  await assertFails(otherDb.collection("doubts").doc("doubt_1").get());

  // Student submits test attempt and updates own ranking
  await assertSucceeds(
    studentDb.collection("test_attempts").doc("att_1").set({
      userId: STUDENT_UID,
      studentName: "Rahul",
      testId: "test_1",
      testTitle: "JEE Physics Mock 1",
      score: 84.0,
      totalMarks: 100,
      correctCount: 22,
      wrongCount: 4,
      unansweredCount: 4,
      accuracyPercent: 85,
      timeTakenSeconds: 1800,
      createdAt: pastDate(),
    })
  );
  await assertSucceeds(
    studentDb.collection("rankings").doc(STUDENT_UID).set({
      userId: STUDENT_UID,
      studentName: "Rahul",
      targetExam: "JEE",
      totalPoints: 184,
      testsCompleted: 1,
      bestAccuracy: 85,
      active: true,
      updatedAt: pastDate(),
    })
  );
  await assertSucceeds(
    otherDb.collection("rankings").where("active", "==", true).get()
  );
});

test("Wishlist, video_progress, and fcm_tokens enforce strict owner-only access", async () => {
  const studentDb = testEnv.authenticatedContext(STUDENT_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_STUDENT_UID).firestore();

  await assertSucceeds(
    studentDb.collection("users").doc(STUDENT_UID).collection("wishlist").doc("jee_phy_1").set({
      userId: STUDENT_UID,
      courseId: "jee_phy_1",
      courseTitle: "Lakshya JEE Physics",
      batchName: "Lakshya 2027",
      priceInr: 2499,
      createdAt: pastDate(),
    })
  );
  await assertFails(
    otherDb.collection("users").doc(STUDENT_UID).collection("wishlist").doc("jee_phy_1").get()
  );

  await assertSucceeds(
    studentDb.collection("users").doc(STUDENT_UID).collection("video_progress").doc("lesson_1").set({
      userId: STUDENT_UID,
      courseId: "jee_phy_1",
      lessonId: "lesson_1",
      positionSeconds: 320,
      durationSeconds: 1800,
      completed: false,
      updatedAt: pastDate(),
    })
  );
  await assertFails(
    otherDb.collection("users").doc(STUDENT_UID).collection("video_progress").doc("lesson_1").set({
      userId: OTHER_STUDENT_UID,
      courseId: "jee_phy_1",
      lessonId: "lesson_1",
      positionSeconds: 100,
      durationSeconds: 1800,
      completed: false,
      updatedAt: pastDate(),
    })
  );

  await assertSucceeds(
    studentDb.collection("users").doc(STUDENT_UID).collection("fcm_tokens").doc("android_primary").set({
      userId: STUDENT_UID,
      token: "fcm_token_example_1234567890",
      platform: "android",
      updatedAt: pastDate(),
    })
  );
  await assertFails(
    otherDb.collection("users").doc(STUDENT_UID).collection("fcm_tokens").doc("android_primary").get()
  );
});

test("Bundles, coupons, assignments, submissions, and live attendance enforce RBAC", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("teachers").doc(TEACHER_UID).set({
      userId: TEACHER_UID,
      email: "sharma@aimclasses.in",
      grantedBy: ADMIN_UID,
      createdAt: pastDate(),
    });
  });

  const studentDb = testEnv.authenticatedContext(STUDENT_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_STUDENT_UID).firestore();
  const teacherDb = testEnv.authenticatedContext(TEACHER_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();

  // Bundles: teacher creates, student cannot create
  const bundlePayload = {
    title: "JEE + NEET Combo Pack",
    subtitle: "2-year mega bundle",
    courseIds: ["c1", "c2"],
    courseTitles: ["JEE", "NEET"],
    priceInr: 4499,
    originalPriceInr: 9999,
    teacherId: TEACHER_UID,
    published: true,
    createdAt: pastDate(4000),
    updatedAt: pastDate(4000),
  };
  await assertFails(studentDb.collection("bundles").doc("bundle_1").set(bundlePayload));
  await assertSucceeds(teacherDb.collection("bundles").doc("bundle_1").set(bundlePayload));

  // Coupons: Super Admin only can write; students can read active
  const couponPayload = {
    code: "AIM20",
    discountPercent: 20,
    maxDiscountInr: 500,
    minOrderInr: 999,
    active: true,
    createdBy: ADMIN_UID,
    createdAt: pastDate(4000),
    updatedAt: pastDate(4000),
  };
  await assertFails(teacherDb.collection("coupons").doc("AIM20").set(couponPayload));
  await assertSucceeds(adminDb.collection("coupons").doc("AIM20").set(couponPayload));
  await assertSucceeds(studentDb.collection("coupons").where("active", "==", true).get());

  // Assignments & submissions
  await assertSucceeds(
    teacherDb.collection("assignments").doc("asg_1").set({
      courseId: "jee_phy_1",
      courseTitle: "Lakshya JEE",
      title: "Electrostatics Sheet #1",
      instructions: "Solve all 10 problems and upload PDF.",
      attachmentUrl: "https://example.com/sheet1.pdf",
      dueDateLabel: "25 Dec 2026",
      maxMarks: 50,
      teacherId: TEACHER_UID,
      published: true,
      createdAt: pastDate(4000),
      updatedAt: pastDate(4000),
    })
  );

  // Student cannot submit pre-graded score
  await assertFails(
    studentDb.collection("assignments").doc("asg_1").collection("submissions").doc(STUDENT_UID).set({
      assignmentId: "asg_1",
      userId: STUDENT_UID,
      studentName: "Rahul",
      fileUrl: "https://storage.googleapis.com/sub.pdf",
      notes: "Done",
      status: "graded",
      score: 50,
      feedback: "",
      createdAt: pastDate(3000),
      updatedAt: pastDate(3000),
    })
  );

  // Valid student submission succeeds, teacher grades, other student cannot read
  await assertSucceeds(
    studentDb.collection("assignments").doc("asg_1").collection("submissions").doc(STUDENT_UID).set({
      assignmentId: "asg_1",
      userId: STUDENT_UID,
      studentName: "Rahul",
      fileUrl: "https://storage.googleapis.com/sub.pdf",
      notes: "All 10 solved",
      status: "submitted",
      score: 0,
      feedback: "",
      createdAt: pastDate(3000),
      updatedAt: pastDate(3000),
    })
  );
  await assertFails(
    otherDb.collection("assignments").doc("asg_1").collection("submissions").doc(STUDENT_UID).get()
  );
  await assertSucceeds(
    teacherDb.collection("assignments").doc("asg_1").collection("submissions").doc(STUDENT_UID).update({
      status: "graded",
      score: 46,
      feedback: "Great derivation steps!",
      updatedAt: pastDate(),
    })
  );

  // Live class & attendance
  await assertSucceeds(
    teacherDb.collection("live_classes").doc("live_1").set({
      courseId: "jee_phy_1",
      courseTitle: "Lakshya JEE",
      title: "Optics Live",
      teacherId: TEACHER_UID,
      teacherName: "Dr. Sharma",
      scheduledAtLabel: "LIVE",
      streamUrl: "https://example.com/stream.m3u8",
      status: "live",
      provider: "agora",
      channelName: "aim_live_1",
      recordingUrl: "",
      published: true,
      createdAt: pastDate(4000),
      updatedAt: pastDate(4000),
    })
  );
  await assertSucceeds(
    studentDb.collection("live_classes").doc("live_1").collection("attendance").doc(STUDENT_UID).set({
      userId: STUDENT_UID,
      liveClassId: "live_1",
      studentName: "Rahul",
      role: "audience",
      joinedAt: pastDate(),
    })
  );
  await assertFails(
    otherDb.collection("live_classes").doc("live_1").collection("attendance").doc(STUDENT_UID).get()
  );
});

test("Refund requests, integration configs, audit_logs, and error_logs protect admin ops", async () => {
  const studentDb = testEnv.authenticatedContext(STUDENT_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_STUDENT_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();

  // Refund request: student cannot self-approve
  await assertFails(
    studentDb.collection("refund_requests").doc("ref_1").set({
      userId: STUDENT_UID,
      orderId: "ord_1",
      razorpayOrderId: "order_123",
      amountInr: 2499,
      reason: "Accidental duplicate order",
      status: "APPROVED",
      refundReferenceId: "",
      createdAt: pastDate(3000),
      updatedAt: pastDate(3000),
    })
  );
  await assertSucceeds(
    studentDb.collection("refund_requests").doc("ref_1").set({
      userId: STUDENT_UID,
      orderId: "ord_1",
      razorpayOrderId: "order_123",
      amountInr: 2499,
      reason: "Accidental duplicate order",
      status: "REQUESTED",
      refundReferenceId: "",
      createdAt: pastDate(3000),
      updatedAt: pastDate(3000),
    })
  );
  await assertFails(otherDb.collection("refund_requests").doc("ref_1").get());
  await assertSucceeds(
    adminDb.collection("refund_requests").doc("ref_1").update({
      status: "PROCESSED",
      refundReferenceId: "rfnd_987",
      updatedAt: pastDate(),
    })
  );

  // Integration configs: admin only writes
  const cfgPayload = {
    providerId: "razorpay",
    enabled: true,
    providerName: "Razorpay",
    environmentMode: "test",
    notes: "Key ID configured in BuildConfig",
    updatedBy: ADMIN_UID,
    updatedAt: pastDate(),
  };
  await assertFails(studentDb.collection("integration_configs").doc("razorpay").set(cfgPayload));
  await assertSucceeds(adminDb.collection("integration_configs").doc("razorpay").set(cfgPayload));
  await assertSucceeds(studentDb.collection("integration_configs").get());

  // Audit & Error logs: anyone signed-in can append own actorId, only Super Admin can read
  await assertSucceeds(
    studentDb.collection("audit_logs").doc("aud_1").set({
      actorId: STUDENT_UID,
      actorRole: "student",
      action: "JOIN_LIVE",
      targetPath: "live_classes/live_1",
      summary: "Joined Optics Live",
      status: "success",
      createdAt: pastDate(),
    })
  );
  await assertFails(studentDb.collection("audit_logs").get());
  await assertSucceeds(adminDb.collection("audit_logs").get());

  await assertSucceeds(
    studentDb.collection("error_logs").doc("err_1").set({
      actorId: STUDENT_UID,
      source: "VideoPlayer",
      message: "Signed URL not configured for Mux asset",
      createdAt: pastDate(),
    })
  );
  await assertFails(studentDb.collection("error_logs").get());
  await assertSucceeds(adminDb.collection("error_logs").get());
});

