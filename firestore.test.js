const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const CLIENT_UID = "client_user_001";
const ADVOCATE_UID = "advocate_user_002";
const AGENT_UID = "agent_user_003";
const OTHER_UID = "other_user_004";
const ADMIN_UID = "admin_user_999";
const ADMIN_EMAIL = "marutinandancheritabletrustb@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

function makeUserPayload(uid, role = "CLIENT", overrides = {}) {
  const now = pastDate();
  return {
    userId: uid,
    displayName: "Aarav Patel",
    email: `${uid}@example.com`,
    phone: "+919876543210",
    role,
    accountStatus: "ACTIVE",
    preferredLanguage: "EN",
    city: "Surat",
    district: "Surat",
    state: "Gujarat",
    consentAccepted: true,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function makeAdvocatePayload(uid, overrides = {}) {
  const now = pastDate();
  return {
    userId: uid,
    fullName: "Adv. Meera Desai",
    enrollmentNumber: "G/1482/2016",
    enrollmentDate: "2016-07-15",
    stateBarCouncil: "Bar Council of Gujarat",
    barAssociation: "Surat District Bar Association",
    qualifications: "B.A. LL.B. (Hons.), LL.M.",
    professionalQualifications: "Advocate-on-Record Practice",
    practiceAreas: ["Civil", "Property", "Family"],
    courts: ["Surat District Court", "Gujarat High Court"],
    languages: ["English", "Gujarati", "Hindi"],
    officeAddress: "402 Justice Chambers, Athwalines, Surat",
    chamberAddress: "Chamber 18, District Court Complex, Surat",
    city: "Surat",
    district: "Surat",
    state: "Gujarat",
    pinCode: "395001",
    latitude: 21.1702,
    longitude: 72.8311,
    workingLocations: ["Surat", "Navsari", "Bharuch"],
    availabilityStatus: "AVAILABLE",
    workingHours: "Mon-Sat, 10:00 AM - 6:30 PM",
    professionalContact: "chambers@meeradesai.in",
    yearsOfPractice: 10,
    bioSummary: "Practising before District & Sessions Court Surat and High Court of Gujarat.",
    verificationStatus: "PENDING",
    listedPublicly: true,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function makeEnquiryPayload(overrides = {}) {
  const now = pastDate();
  return {
    clientId: CLIENT_UID,
    clientName: "Aarav Patel",
    advocateId: ADVOCATE_UID,
    advocateName: "Adv. Meera Desai",
    subject: "Property title verification for Surat plot",
    practiceArea: "Property",
    description: "Need legal consultation regarding ancestral land title deed verification in Athwalines, Surat.",
    state: "Gujarat",
    district: "Surat",
    courtName: "Surat District Court",
    conflictParty: "Shree Builders Pvt Ltd",
    preferredChannel: "IN_APP_CHAT",
    attachmentNames: ["sale_deed_scan.pdf"],
    status: "SUBMITTED",
    consentDeclared: true,
    participantUids: [CLIENT_UID, ADVOCATE_UID],
    createdAt: now,
    updatedAt: now,
    ...overrides,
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

// ==================== 1. UNAUTHENTICATED ACCESS ====================

test("Unauthenticated users are denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(CLIENT_UID).get());
  await assertFails(unauthDb.collection("advocates").where("listedPublicly", "==", true).get());
  await assertFails(unauthDb.collection("enquiries").where("participantUids", "array-contains", CLIENT_UID).get());
  await assertFails(unauthDb.collection("payments").where("participantUids", "array-contains", CLIENT_UID).get());
  await assertFails(unauthDb.collection("complaints").where("reporterId", "==", CLIENT_UID).get());
  await assertFails(unauthDb.collection("audit_logs").get());
  await assertFails(unauthDb.collection("consents").get());
  await assertFails(unauthDb.collection("notifications").get());
  await assertFails(unauthDb.collection("payout_methods").get());
  await assertFails(unauthDb.collection("withdrawals").get());
  await assertFails(unauthDb.collection("platform_config").doc("compliance").get());
});

// ==================== 2. USER PII ISOLATION & ROLE SECURITY ====================

test("Users can manage own profile but cannot escalate role, suspend self, read others, or spoof admin", async () => {
  const clientDb = testEnv.authenticatedContext(CLIENT_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();

  // Valid create
  await assertSucceeds(clientDb.collection("users").doc(CLIENT_UID).set(makeUserPayload(CLIENT_UID, "CLIENT")));

  // Reject role escalation to ADMIN on create
  await assertFails(
    otherDb.collection("users").doc(OTHER_UID).set(makeUserPayload(OTHER_UID, "ADMIN"))
  );

  // Reject ghost field (Shadow Update Test)
  await assertFails(
    otherDb.collection("users").doc(OTHER_UID).set({
      ...makeUserPayload(OTHER_UID, "CLIENT"),
      isSuperAdmin: true,
    })
  );

  // Reject @DocumentId 'id' in document body
  await assertFails(
    otherDb.collection("users").doc(OTHER_UID).set({
      ...makeUserPayload(OTHER_UID, "CLIENT"),
      id: OTHER_UID,
    })
  );

  // Valid partial update of own language and phone
  await assertSucceeds(
    clientDb.collection("users").doc(CLIENT_UID).update({
      preferredLanguage: "GU",
      phone: "+919900112233",
      updatedAt: pastDate(1000),
    })
  );

  // User cannot change own accountStatus
  await assertFails(
    clientDb.collection("users").doc(CLIENT_UID).update({
      accountStatus: "SUSPENDED",
      updatedAt: pastDate(1000),
    })
  );

  // PII Isolation: other user cannot read or list users
  await assertFails(otherDb.collection("users").doc(CLIENT_UID).get());
  await assertFails(otherDb.collection("users").get());

  // Email spoofing test: unverified admin email is rejected
  const spoofAdminDb = testEnv
    .authenticatedContext("spoof_uid", { email: ADMIN_EMAIL, email_verified: false })
    .firestore();
  await assertFails(spoofAdminDb.collection("users").get());

  // Verified bootstrapped Super Admin can list & suspend users
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  await assertSucceeds(adminDb.collection("users").get());
  await assertSucceeds(
    adminDb.collection("users").doc(CLIENT_UID).update({
      accountStatus: "SUSPENDED",
      updatedAt: pastDate(500),
    })
  );
});

// ==================== 3. ADVOCATE PROFILE & VERIFICATION DOCS ====================

test("Advocate self-registration blocks self-verification, enforces query filter, and isolates verification docs", async () => {
  const advDb = testEnv.authenticatedContext(ADVOCATE_UID).firestore();
  const clientDb = testEnv.authenticatedContext(CLIENT_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();

  // Advocate cannot self-verify on create
  await assertFails(
    advDb.collection("advocates").doc(ADVOCATE_UID).set(
      makeAdvocatePayload(ADVOCATE_UID, { verificationStatus: "VERIFIED" })
    )
  );

  // Valid PENDING create succeeds
  await assertSucceeds(
    advDb.collection("advocates").doc(ADVOCATE_UID).set(makeAdvocatePayload(ADVOCATE_UID))
  );

  // Advocate cannot self-verify on update
  await assertFails(
    advDb.collection("advocates").doc(ADVOCATE_UID).update({
      verificationStatus: "VERIFIED",
      updatedAt: pastDate(1000),
    })
  );

  // Advocate can update own availability & workingHours
  await assertSucceeds(
    advDb.collection("advocates").doc(ADVOCATE_UID).update({
      availabilityStatus: "IN_COURT",
      workingHours: "Mon-Fri, 10:30 AM - 5:30 PM",
      updatedAt: pastDate(1000),
    })
  );

  // Client directory query with listedPublicly == true succeeds; unfiltered list fails
  await assertSucceeds(
    clientDb.collection("advocates").where("listedPublicly", "==", true).get()
  );
  await assertFails(clientDb.collection("advocates").get());

  // Private verification document subcollection
  const docNow = pastDate();
  await assertSucceeds(
    advDb
      .collection("advocates")
      .doc(ADVOCATE_UID)
      .collection("verification_docs")
      .doc("doc_enroll_1")
      .set({
        advocateId: ADVOCATE_UID,
        documentTitle: "Bar Council of Gujarat Enrollment Certificate",
        documentType: "ENROLLMENT_CERTIFICATE",
        fileName: "bcg_enrollment_2016.pdf",
        enrollmentReference: "G/1482/2016",
        mimeType: "application/pdf",
        reviewStatus: "SUBMITTED",
        createdAt: docNow,
        updatedAt: docNow,
      })
  );

  // Client cannot read private verification documents
  await assertFails(
    clientDb
      .collection("advocates")
      .doc(ADVOCATE_UID)
      .collection("verification_docs")
      .get()
  );

  // Super Admin can read docs and verify advocate
  await assertSucceeds(
    adminDb
      .collection("advocates")
      .doc(ADVOCATE_UID)
      .collection("verification_docs")
      .get()
  );
  await assertSucceeds(
    adminDb.collection("advocates").doc(ADVOCATE_UID).update({
      verificationStatus: "VERIFIED",
      verificationNote: "Enrollment number G/1482/2016 verified against BCG roll.",
      updatedAt: pastDate(500),
    })
  );
});

// ==================== 4. ENQUIRIES, WORKFLOW, TERMINAL LOCK & MESSAGES ====================

test("Legal enquiries enforce participant isolation, terminal lock, and parent-gated messages", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("advocates")
      .doc(ADVOCATE_UID)
      .set(makeAdvocatePayload(ADVOCATE_UID, { verificationStatus: "VERIFIED" }));
  });

  const clientDb = testEnv.authenticatedContext(CLIENT_UID).firestore();
  const advDb = testEnv.authenticatedContext(ADVOCATE_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();

  // Valid enquiry create
  await assertSucceeds(
    clientDb.collection("enquiries").doc("enq_001").set(makeEnquiryPayload())
  );

  // Scoped list query succeeds for client & advocate; unfiltered fails
  await assertSucceeds(
    clientDb.collection("enquiries").where("participantUids", "array-contains", CLIENT_UID).get()
  );
  await assertSucceeds(
    advDb.collection("enquiries").where("participantUids", "array-contains", ADVOCATE_UID).get()
  );
  await assertFails(clientDb.collection("enquiries").get());
  await assertFails(otherDb.collection("enquiries").doc("enq_001").get());

  // Advocate responds and moves status forward
  await assertSucceeds(
    advDb.collection("enquiries").doc("enq_001").update({
      status: "RESPONSE_RECEIVED",
      advocateResponse: "I can review the title deed and revenue records. Let us discuss via chat.",
      milestoneSummary: "Step 1: Initial deed review",
      feeEstimateInr: 7500,
      updatedAt: pastDate(2000),
    })
  );

  // Messaging subcollection (Parent-gated create + participant list)
  await assertSucceeds(
    clientDb
      .collection("enquiries")
      .doc("enq_001")
      .collection("messages")
      .doc("msg_001")
      .set({
        enquiryId: "enq_001",
        senderId: CLIENT_UID,
        senderName: "Aarav Patel",
        senderRole: "CLIENT",
        body: "Sharing the index-2 extract and 7/12 document.",
        attachmentName: "extract_7_12.pdf",
        attachmentType: "PDF",
        readByRecipient: false,
        participantUids: [CLIENT_UID, ADVOCATE_UID],
        createdAt: pastDate(1500),
      })
  );

  // Non-participant cannot send or read message
  await assertFails(
    otherDb
      .collection("enquiries")
      .doc("enq_001")
      .collection("messages")
      .doc("msg_002")
      .set({
        enquiryId: "enq_001",
        senderId: OTHER_UID,
        senderName: "Intruder",
        senderRole: "CLIENT",
        body: "Unauthorized message",
        attachmentType: "NONE",
        readByRecipient: false,
        participantUids: [CLIENT_UID, ADVOCATE_UID],
        createdAt: pastDate(1200),
      })
  );
  await assertFails(
    otherDb
      .collection("enquiries")
      .doc("enq_001")
      .collection("messages")
      .doc("msg_001")
      .get()
  );

  // Recipient can mark readByRecipient == true
  await assertSucceeds(
    advDb
      .collection("enquiries")
      .doc("enq_001")
      .collection("messages")
      .doc("msg_001")
      .update({ readByRecipient: true })
  );

  // Terminal state lock: once COMPLETED, client/advocate cannot mutate, but Admin can
  await assertSucceeds(
    advDb.collection("enquiries").doc("enq_001").update({
      status: "COMPLETED",
      milestoneSummary: "Title report delivered and closed.",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    clientDb.collection("enquiries").doc("enq_001").update({
      status: "IN_PROGRESS",
      updatedAt: pastDate(500),
    })
  );
  await assertSucceeds(
    adminDb.collection("enquiries").doc("enq_001").update({
      status: "CLOSED",
      updatedAt: pastDate(400),
    })
  );
});

// ==================== 5. PAYMENTS, COMPLAINTS, AUDIT LOGS & COMPLIANCE ====================

test("Payments, complaints, immutable audit logs, and compliance config enforce zero-trust rules", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("advocates").doc(ADVOCATE_UID).set(makeAdvocatePayload(ADVOCATE_UID));
    await ctx.firestore().collection("enquiries").doc("enq_pay_1").set(makeEnquiryPayload());
  });

  const clientDb = testEnv.authenticatedContext(CLIENT_UID).firestore();
  const advDb = testEnv.authenticatedContext(ADVOCATE_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();

  // Payment creation & dispute resolution by Admin
  const now = pastDate(4000);
  await assertSucceeds(
    advDb.collection("payments").doc("pay_001").set({
      enquiryId: "enq_pay_1",
      clientId: CLIENT_UID,
      clientName: "Aarav Patel",
      advocateId: ADVOCATE_UID,
      advocateName: "Adv. Meera Desai",
      invoiceNumber: "INV-2026-001",
      amountInr: 7500,
      description: "Title verification legal opinion fee",
      status: "PENDING",
      participantUids: [CLIENT_UID, ADVOCATE_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Client raises payment dispute issue
  await assertSucceeds(
    clientDb.collection("payments").doc("pay_001").update({
      status: "DISPUTED",
      issueNote: "Duplicate invoice amount discrepancy",
      updatedAt: pastDate(2000),
    })
  );

  // Other user cannot view payment
  await assertFails(otherDb.collection("payments").doc("pay_001").get());

  // Super Admin resolves payment dispute
  await assertSucceeds(
    adminDb.collection("payments").doc("pay_001").update({
      status: "RESOLVED",
      adminResolutionNote: "Verified receipt and adjusted ledger.",
      updatedAt: pastDate(1000),
    })
  );

  // Complaints: user can file OPEN complaint; only Admin can resolve
  await assertSucceeds(
    clientDb.collection("complaints").doc("cmp_001").set({
      reporterId: CLIENT_UID,
      reporterName: "Aarav Patel",
      targetUserId: ADVOCATE_UID,
      targetName: "Adv. Meera Desai",
      category: "PAYMENT_ISSUE",
      description: "Need invoice breakdown clarification.",
      status: "OPEN",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    clientDb.collection("complaints").doc("cmp_001").update({
      status: "RESOLVED",
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    adminDb.collection("complaints").doc("cmp_001").update({
      status: "RESOLVED",
      adminNote: "Clarified with both parties.",
      updatedAt: pastDate(500),
    })
  );

  // Audit logs: signed-in user can append own log, CANNOT read/update/delete; only Admin reads
  await assertSucceeds(
    clientDb.collection("audit_logs").doc("log_001").set({
      actorId: CLIENT_UID,
      actorEmail: "client@example.com",
      actorRole: "CLIENT",
      action: "ENQUIRY_SUBMITTED",
      category: "ENQUIRY",
      severity: "INFO",
      targetId: "enq_pay_1",
      details: "Submitted legal enquiry for Property law",
      createdAt: pastDate(1000),
    })
  );
  await assertFails(clientDb.collection("audit_logs").get());
  await assertFails(clientDb.collection("audit_logs").doc("log_001").delete());
  await assertFails(
    adminDb.collection("audit_logs").doc("log_001").update({ details: "Tampered log" })
  );
  await assertSucceeds(adminDb.collection("audit_logs").get());
  // Super Admin can delete audit_logs during Dynamic DB Reset maintenance
  await assertSucceeds(adminDb.collection("audit_logs").doc("log_001").delete());

  // Reject tampered future timestamp on audit_logs
  await assertFails(
    clientDb.collection("audit_logs").doc("log_future").set({
      actorId: CLIENT_UID,
      actorEmail: "client@example.com",
      actorRole: "CLIENT",
      action: "TAMPERED_TIME",
      category: "SECURITY",
      severity: "HIGH",
      details: "Future timestamp attack",
      createdAt: new Date(Date.now() + 60000),
    })
  );

  // Platform compliance config: only Admin writes; signed-in users can read compliance doc
  await assertFails(
    clientDb.collection("platform_config").doc("compliance").set({
      marketplaceProposalsEnabled: true,
      paymentsModuleEnabled: true,
      paidRankingEnabled: true,
      publicRatingsEnabled: true,
      agentCommissionEnabled: true,
      advocatePhotosPublic: true,
      updatedBy: CLIENT_UID,
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    adminDb.collection("platform_config").doc("compliance").set({
      marketplaceProposalsEnabled: true,
      paymentsModuleEnabled: true,
      paidRankingEnabled: false,
      publicRatingsEnabled: false,
      agentCommissionEnabled: false,
      advocatePhotosPublic: false,
      complianceNotice: "BCI Rule 36 compliant mode active.",
      updatedBy: ADMIN_EMAIL,
      createdAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(clientDb.collection("platform_config").doc("compliance").get());
});

// ==================== 6. FREELANCING MILESTONES & DUAL-SIGNED DIGITAL AGREEMENT ====================

test("Freelancing milestones enforce role locks, bounded revisions, and dual-signed agreement anti-forgery", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("advocates").doc(ADVOCATE_UID).set(makeAdvocatePayload(ADVOCATE_UID));
    await ctx.firestore().collection("enquiries").doc("enq_work_1").set(makeEnquiryPayload());
  });

  const clientDb = testEnv.authenticatedContext(CLIENT_UID).firestore();
  const advDb = testEnv.authenticatedContext(ADVOCATE_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();

  const now = pastDate(5000);
  const milestonePayload = {
    enquiryId: "enq_work_1",
    clientId: CLIENT_UID,
    advocateId: ADVOCATE_UID,
    orderIndex: 1,
    title: "Title Deed Audit & Legal Opinion",
    scopeDescription: "Review 30-year revenue records, 7/12 extracts, and deliver written title search opinion.",
    amountInr: 10000,
    dueLabel: "5 days",
    status: "PROPOSED",
    revisionsUsed: 0,
    maxRevisions: 1,
    participantUids: [CLIENT_UID, ADVOCATE_UID],
    createdAt: now,
    updatedAt: now,
  };

  // Client cannot create advocate milestone proposals directly
  await assertFails(
    clientDb.collection("enquiries").doc("enq_work_1").collection("milestones").doc("ms_001").set(milestonePayload)
  );

  // Advocate creates PROPOSED milestone
  await assertSucceeds(
    advDb.collection("enquiries").doc("enq_work_1").collection("milestones").doc("ms_001").set(milestonePayload)
  );

  // Scoped participant query succeeds; outsider denied
  await assertSucceeds(
    clientDb
      .collection("enquiries")
      .doc("enq_work_1")
      .collection("milestones")
      .where("participantUids", "array-contains", CLIENT_UID)
      .get()
  );
  await assertFails(
    otherDb.collection("enquiries").doc("enq_work_1").collection("milestones").doc("ms_001").get()
  );

  // Client funds milestone into ESCROW_FUNDED (amount immutable)
  await assertFails(
    clientDb.collection("enquiries").doc("enq_work_1").collection("milestones").doc("ms_001").update({
      status: "ESCROW_FUNDED",
      amountInr: 500, // tampered!
      paymentId: "pay_ms_001",
      updatedAt: pastDate(4000),
    })
  );
  await assertSucceeds(
    clientDb.collection("enquiries").doc("enq_work_1").collection("milestones").doc("ms_001").update({
      status: "ESCROW_FUNDED",
      paymentId: "pay_ms_001",
      updatedAt: pastDate(4000),
    })
  );

  // Advocate CANNOT self-approve or alter amount after funding
  await assertFails(
    advDb.collection("enquiries").doc("enq_work_1").collection("milestones").doc("ms_001").update({
      status: "APPROVED",
      updatedAt: pastDate(3500),
    })
  );
  await assertFails(
    advDb.collection("enquiries").doc("enq_work_1").collection("milestones").doc("ms_001").update({
      status: "DELIVERED",
      amountInr: 25000,
      updatedAt: pastDate(3500),
    })
  );

  // Advocate submits deliverable
  await assertSucceeds(
    advDb.collection("enquiries").doc("enq_work_1").collection("milestones").doc("ms_001").update({
      status: "DELIVERED",
      deliverableNote: "Completed 30-year title audit report with encumbrance findings.",
      deliverableFileName: "title_opinion_v1.pdf",
      updatedAt: pastDate(3000),
    })
  );

  // Client requests revision #1 (within maxRevisions == 1)
  await assertSucceeds(
    clientDb.collection("enquiries").doc("enq_work_1").collection("milestones").doc("ms_001").update({
      status: "REVISION_REQUESTED",
      revisionsUsed: 1,
      revisionFeedback: "Please also verify mutation entry #412.",
      updatedAt: pastDate(2500),
    })
  );

  // Advocate re-delivers
  await assertSucceeds(
    advDb.collection("enquiries").doc("enq_work_1").collection("milestones").doc("ms_001").update({
      status: "DELIVERED",
      deliverableNote: "Updated opinion with mutation entry #412 verification.",
      deliverableFileName: "title_opinion_v2.pdf",
      updatedAt: pastDate(2000),
    })
  );

  // Client exceeding maxRevisions cap (revisionsUsed = 2 > maxRevisions = 1) is DENIED
  await assertFails(
    clientDb.collection("enquiries").doc("enq_work_1").collection("milestones").doc("ms_001").update({
      status: "REVISION_REQUESTED",
      revisionsUsed: 2,
      revisionFeedback: "Second revision beyond cap.",
      updatedAt: pastDate(1500),
    })
  );

  // Client approves milestone
  await assertSucceeds(
    clientDb.collection("enquiries").doc("enq_work_1").collection("milestones").doc("ms_001").update({
      status: "APPROVED",
      updatedAt: pastDate(1200),
    })
  );

  // Dual-signed Digital Agreement: Advocate cannot forge clientSignedAt
  await assertFails(
    advDb.collection("enquiries").doc("enq_work_1").update({
      agreementStatus: "DUAL_SIGNED",
      advocateSignedAt: pastDate(1100),
      clientSignedAt: pastDate(1100),
      updatedAt: pastDate(1100),
    })
  );
  await assertSucceeds(
    advDb.collection("enquiries").doc("enq_work_1").update({
      agreementStatus: "ADVOCATE_SIGNED",
      agreementTerms: "Scope: Title audit. Max revisions: 1.",
      agreementHash: "a".repeat(64),
      maxRevisions: 1,
      advocateSignedAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  // Client cannot forge advocateSignedAt, but CAN counter-sign clientSignedAt -> DUAL_SIGNED
  await assertFails(
    clientDb.collection("enquiries").doc("enq_work_1").update({
      agreementStatus: "DUAL_SIGNED",
      advocateSignedAt: pastDate(800),
      clientSignedAt: pastDate(800),
      updatedAt: pastDate(800),
    })
  );
  await assertSucceeds(
    clientDb.collection("enquiries").doc("enq_work_1").update({
      agreementStatus: "DUAL_SIGNED",
      agreementHash: "b".repeat(64),
      clientSignedAt: pastDate(700),
      updatedAt: pastDate(700),
    })
  );
});

// ==================== 7. TWO-WAY SANDBOX ESCROW VAULT & ANTI-TAMPERING ====================

test("Two-way escrow vault enforces exact milestone funding, blocks self-release/self-refund/tampering, and supports refunds & arbitration", async () => {
  const seedNow = pastDate(6000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("advocates").doc(ADVOCATE_UID).set(makeAdvocatePayload(ADVOCATE_UID));
    await ctx.firestore().collection("enquiries").doc("enq_esc_1").set(makeEnquiryPayload());
    await ctx.firestore().collection("enquiries").doc("enq_esc_1").collection("milestones").doc("ms_esc_1").set({
      enquiryId: "enq_esc_1",
      clientId: CLIENT_UID,
      advocateId: ADVOCATE_UID,
      orderIndex: 1,
      title: "Drafting Bail Application",
      scopeDescription: "Draft and finalize bail petition with annexures.",
      amountInr: 10000,
      status: "PROPOSED",
      revisionsUsed: 0,
      maxRevisions: 2,
      participantUids: [CLIENT_UID, ADVOCATE_UID],
      createdAt: seedNow,
      updatedAt: seedNow,
    });
  });

  const clientDb = testEnv.authenticatedContext(CLIENT_UID).firestore();
  const advDb = testEnv.authenticatedContext(ADVOCATE_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();

  const now = pastDate(5000);
  const validEscrowPayment = {
    enquiryId: "enq_esc_1",
    milestoneId: "ms_esc_1",
    milestoneTitle: "Drafting Bail Application",
    clientId: CLIENT_UID,
    clientName: "Aarav Patel",
    advocateId: ADVOCATE_UID,
    advocateName: "Adv. Meera Desai",
    invoiceNumber: "INV-2026-ESC01",
    amountInr: 11800,
    baseAmountInr: 10000,
    gstRatePercent: 18,
    gstAmountInr: 1800,
    totalAmountInr: 11800,
    refundedAmountInr: 0,
    direction: "CLIENT_TO_ADVOCATE",
    paymentMethod: "SANDBOX_UPI",
    sandboxMode: true,
    paymentReference: "SBX-UPI-123456",
    description: "Milestone 1: Drafting Bail Application",
    status: "ESCROW_FUNDED",
    ledgerHash: "c".repeat(64),
    previousLedgerHash: "GENESIS",
    lastActorUid: CLIENT_UID,
    escrowFundedAt: now,
    participantUids: [CLIENT_UID, ADVOCATE_UID],
    createdAt: now,
    updatedAt: now,
  };

  // Client funding with mismatched baseAmountInr vs milestone.amountInr is DENIED
  await assertFails(
    clientDb.collection("payments").doc("pay_esc_bad").set({
      ...validEscrowPayment,
      baseAmountInr: 100,
      totalAmountInr: 118,
      amountInr: 118,
    })
  );

  // Client directly funding exact milestone amount into ESCROW_FUNDED SUCCEEDS
  await assertSucceeds(
    clientDb.collection("payments").doc("pay_esc_1").set(validEscrowPayment)
  );

  // Advocate CANNOT self-release Escrow funds to themselves
  await assertFails(
    advDb.collection("payments").doc("pay_esc_1").update({
      status: "RELEASED",
      releasedAt: pastDate(4000),
      updatedAt: pastDate(4000),
    })
  );

  // Client CANNOT tamper totalAmountInr when releasing Escrow
  await assertFails(
    clientDb.collection("payments").doc("pay_esc_1").update({
      status: "RELEASED",
      amountInr: 1,
      totalAmountInr: 1,
      releasedAt: pastDate(4000),
      updatedAt: pastDate(4000),
    })
  );

  // Client CANNOT self-refund directly without Advocate or Admin
  await assertFails(
    clientDb.collection("payments").doc("pay_esc_1").update({
      status: "REFUNDED",
      refundedAmountInr: 11800,
      updatedAt: pastDate(4000),
    })
  );

  // Client releases Escrow to Advocate (Client -> Advocate)
  await assertSucceeds(
    clientDb.collection("payments").doc("pay_esc_1").update({
      status: "RELEASED",
      releasedAt: pastDate(3500),
      ledgerHash: "d".repeat(64),
      previousLedgerHash: "c".repeat(64),
      lastActorUid: CLIENT_UID,
      updatedAt: pastDate(3500),
    })
  );

  // Advocate refund exceeding totalAmountInr (15000 > 11800) is DENIED
  await assertFails(
    advDb.collection("payments").doc("pay_esc_1").update({
      status: "REFUNDED",
      direction: "ADVOCATE_TO_CLIENT",
      refundedAmountInr: 15000,
      refundReason: "Over-refund attack",
      creditNoteNumber: "CN-2026-BAD",
      paymentMethod: "SANDBOX_ESCROW_REFUND",
      refundedAt: pastDate(3000),
      updatedAt: pastDate(3000),
    })
  );

  // Advocate issues valid Partial Refund back to Client with Credit Note (Advocate -> Client)
  await assertSucceeds(
    advDb.collection("payments").doc("pay_esc_1").update({
      status: "PARTIALLY_REFUNDED",
      direction: "ADVOCATE_TO_CLIENT",
      refundedAmountInr: 4000,
      refundReason: "Court filing waived; partial fee returned.",
      creditNoteNumber: "CN-2026-001",
      paymentMethod: "SANDBOX_ESCROW_REFUND",
      refundedAt: pastDate(2500),
      ledgerHash: "e".repeat(64),
      previousLedgerHash: "d".repeat(64),
      lastActorUid: ADVOCATE_UID,
      updatedAt: pastDate(2500),
    })
  );

  // Client opens dispute; Super Admin arbitrates full refund and seals terminal status
  await assertSucceeds(
    clientDb.collection("payments").doc("pay_esc_1").update({
      status: "DISPUTED",
      issueNote: "Requesting review of remaining balance.",
      updatedAt: pastDate(2000),
    })
  );
  await assertSucceeds(
    adminDb.collection("payments").doc("pay_esc_1").update({
      status: "REFUNDED",
      direction: "ADVOCATE_TO_CLIENT",
      refundedAmountInr: 11800,
      refundReason: "Super Admin arbitration award",
      creditNoteNumber: "CN-2026-ARB1",
      adminResolutionNote: "Full refund awarded after deliverable audit.",
      refundedAt: pastDate(1000),
      ledgerHash: "f".repeat(64),
      previousLedgerHash: "e".repeat(64),
      lastActorUid: ADMIN_UID,
      updatedAt: pastDate(1000),
    })
  );

  // Terminal REFUNDED lock: neither client nor advocate can mutate afterwards
  await assertFails(
    advDb.collection("payments").doc("pay_esc_1").update({
      status: "PARTIALLY_REFUNDED",
      refundedAmountInr: 1000,
      updatedAt: pastDate(500),
    })
  );
});

// ==================== 8. PROFILE PHOTOS, FAVORITES, CHAT BLOCKING, CASE DOCS & REVIEWS ====================

test("Profile photos, favorite advocates, chat block freeze, real attachments, case docs vault, and post-completion reviews enforce zero-trust rules", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(CLIENT_UID).set(makeUserPayload(CLIENT_UID, "CLIENT"));
    await db.collection("advocates").doc(ADVOCATE_UID).set(makeAdvocatePayload(ADVOCATE_UID, { verificationStatus: "VERIFIED" }));
    await db.collection("enquiries").doc("enq_feat_1").set(makeEnquiryPayload());
  });

  const clientDb = testEnv.authenticatedContext(CLIENT_UID).firestore();
  const advDb = testEnv.authenticatedContext(ADVOCATE_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();

  // 1) Profile photos & favorite advocates bookmarking
  const fakeAvatarDataUri = "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQAAAQABAAD/";
  await assertSucceeds(
    clientDb.collection("users").doc(CLIENT_UID).update({
      photoUrl: fakeAvatarDataUri,
      favoriteAdvocateIds: [ADVOCATE_UID],
      updatedAt: pastDate(4500),
    })
  );
  await assertSucceeds(
    advDb.collection("advocates").doc(ADVOCATE_UID).update({
      photoUrl: fakeAvatarDataUri,
      updatedAt: pastDate(4400),
    })
  );

  // 2) Two-way chat blocking & unblocking + real attachment payload
  // Participant blocks thread -> messages create is DENIED server-side
  await assertSucceeds(
    clientDb.collection("enquiries").doc("enq_feat_1").update({
      blockedByUids: [CLIENT_UID],
      updatedAt: pastDate(4000),
    })
  );
  await assertFails(
    advDb.collection("enquiries").doc("enq_feat_1").collection("messages").doc("msg_blocked").set({
      enquiryId: "enq_feat_1",
      senderId: ADVOCATE_UID,
      senderName: "Adv. Meera Desai",
      senderRole: "ADVOCATE",
      senderPhotoUrl: fakeAvatarDataUri,
      body: "Trying to message while blocked",
      attachmentType: "NONE",
      readByRecipient: false,
      participantUids: [CLIENT_UID, ADVOCATE_UID],
      createdAt: pastDate(3800),
    })
  );
  // Outsider cannot tamper blockedByUids
  await assertFails(
    otherDb.collection("enquiries").doc("enq_feat_1").update({
      blockedByUids: [],
      updatedAt: pastDate(3700),
    })
  );
  // Client unblocks thread -> sending message with real PDF attachment SUCCEEDS
  await assertSucceeds(
    clientDb.collection("enquiries").doc("enq_feat_1").update({
      blockedByUids: [],
      updatedAt: pastDate(3500),
    })
  );
  await assertSucceeds(
    clientDb.collection("enquiries").doc("enq_feat_1").collection("messages").doc("msg_att_1").set({
      enquiryId: "enq_feat_1",
      senderId: CLIENT_UID,
      senderName: "Aarav Patel",
      senderRole: "CLIENT",
      senderPhotoUrl: fakeAvatarDataUri,
      body: "Attached sale deed PDF for review.",
      attachmentName: "sale_deed.pdf",
      attachmentType: "PDF",
      attachmentMimeType: "application/pdf",
      attachmentData: "JVBERi0xLjQKMSAwIG9iago=",
      attachmentSizeBytes: 24576,
      readByRecipient: false,
      participantUids: [CLIENT_UID, ADVOCATE_UID],
      createdAt: pastDate(3200),
    })
  );

  // 3) Case Documents Vault (enquiries/{id}/documents/{docId})
  const validCaseDoc = {
    enquiryId: "enq_feat_1",
    uploaderId: CLIENT_UID,
    uploaderName: "Aarav Patel",
    uploaderRole: "CLIENT",
    uploaderPhotoUrl: fakeAvatarDataUri,
    title: "Original Sale Deed Copy",
    category: "EVIDENCE",
    fileName: "sale_deed_2018.pdf",
    mimeType: "application/pdf",
    fileType: "PDF",
    sizeBytes: 32768,
    fileData: "JVBERi0xLjQKMSAwIG9iago=",
    notes: "Registered at Surat Sub-Registrar office.",
    participantUids: [CLIENT_UID, ADVOCATE_UID],
    createdAt: pastDate(3000),
  };
  await assertSucceeds(
    clientDb.collection("enquiries").doc("enq_feat_1").collection("documents").doc("doc_case_1").set(validCaseDoc)
  );
  // Scoped list query succeeds for advocate; outsider get & create denied
  await assertSucceeds(
    advDb.collection("enquiries").doc("enq_feat_1").collection("documents")
      .where("participantUids", "array-contains", ADVOCATE_UID)
      .get()
  );
  await assertFails(
    otherDb.collection("enquiries").doc("enq_feat_1").collection("documents").doc("doc_case_1").get()
  );
  await assertFails(
    otherDb.collection("enquiries").doc("enq_feat_1").collection("documents").doc("doc_intruder").set({
      ...validCaseDoc,
      uploaderId: OTHER_UID,
    })
  );
  // Case documents are immutable (update denied); non-uploader cannot delete; uploader CAN delete
  await assertFails(
    clientDb.collection("enquiries").doc("enq_feat_1").collection("documents").doc("doc_case_1").update({
      title: "Tampered title",
    })
  );
  await assertFails(
    advDb.collection("enquiries").doc("enq_feat_1").collection("documents").doc("doc_case_1").delete()
  );
  await assertSucceeds(
    clientDb.collection("enquiries").doc("enq_feat_1").collection("documents").doc("doc_case_1").delete()
  );

  // 4) Post-Completion Reviews (/reviews/rev_{enquiryId})
  const reviewNow = pastDate(2000);
  const validReview = {
    enquiryId: "enq_feat_1",
    advocateId: ADVOCATE_UID,
    advocateName: "Adv. Meera Desai",
    clientId: CLIENT_UID,
    clientName: "Aarav Patel",
    clientPhotoUrl: fakeAvatarDataUri,
    practiceArea: "Property",
    rating: 5,
    comment: "Thorough title verification and timely legal opinion.",
    createdAt: reviewNow,
    updatedAt: reviewNow,
  };
  // Review create DENIED while enquiry is still SUBMITTED (not COMPLETED/CLOSED)
  await assertFails(
    clientDb.collection("reviews").doc("rev_enq_feat_1").set(validReview)
  );
  // Complete the enquiry
  await assertSucceeds(
    advDb.collection("enquiries").doc("enq_feat_1").update({
      status: "COMPLETED",
      milestoneSummary: "Final legal opinion delivered.",
      updatedAt: pastDate(1800),
    })
  );
  // Wrong doc ID or wrong user (advocate/outsider) DENIED
  await assertFails(
    clientDb.collection("reviews").doc("custom_id").set(validReview)
  );
  await assertFails(
    advDb.collection("reviews").doc("rev_enq_feat_1").set({
      ...validReview,
      clientId: ADVOCATE_UID,
    })
  );
  // Client creates valid post-completion review -> SUCCEEDS
  await assertSucceeds(
    clientDb.collection("reviews").doc("rev_enq_feat_1").set(validReview)
  );
  // Client updates rating and clears optional comment -> SUCCEEDS
  await assertSucceeds(
    clientDb.collection("reviews").doc("rev_enq_feat_1").update({
      rating: 4,
      comment: "",
      updatedAt: pastDate(1000),
    })
  );
  // Signed-in users can read/list reviews
  await assertSucceeds(otherDb.collection("reviews").get());
  await assertSucceeds(advDb.collection("reviews").doc("rev_enq_feat_1").get());
});

// ==================== 9. INDIA LEGAL COMPLIANCE: DPDP CONSENTS, BSA PRIVILEGE & 3-TRACK GRIEVANCES ====================

test("India legal compliance enforces DPDP consent ledger, BSA s.132 privilege isolation from Admin, and 3-track statutory grievances", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("advocates").doc(ADVOCATE_UID).set(makeAdvocatePayload(ADVOCATE_UID, { verificationStatus: "VERIFIED" }));
    await db.collection("enquiries").doc("enq_priv_1").set(makeEnquiryPayload());
  });

  const clientDb = testEnv.authenticatedContext(CLIENT_UID).firestore();
  const advDb = testEnv.authenticatedContext(ADVOCATE_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();

  // 1) DPDP Act 2023 Consent Ledger (/consents/{consentId})
  const now = pastDate(5000);
  const validConsent = {
    userId: CLIENT_UID,
    policyVersion: "v2026.12-IN",
    consentScope: "CORE_PLATFORM_AND_DPDP",
    languageCode: "EN",
    status: "ACCEPTED",
    acceptedAt: now,
  };
  await assertSucceeds(clientDb.collection("consents").doc("cns_001").set(validConsent));

  // Owner can list own consents; other user is DENIED get & update; nobody can delete
  await assertSucceeds(clientDb.collection("consents").where("userId", "==", CLIENT_UID).get());
  await assertFails(otherDb.collection("consents").doc("cns_001").get());
  await assertFails(
    otherDb.collection("consents").doc("cns_001").update({
      status: "WITHDRAWN",
      withdrawnAt: pastDate(4000),
    })
  );
  await assertFails(clientDb.collection("consents").doc("cns_001").delete());

  // Owner can withdraw consent under DPDP Act Section 6(4)
  await assertSucceeds(
    clientDb.collection("consents").doc("cns_001").update({
      status: "WITHDRAWN",
      withdrawnAt: pastDate(3500),
    })
  );
  // Admin can read consents for DPDP compliance auditing and delete during Dynamic DB Reset
  await assertSucceeds(adminDb.collection("consents").get());
  await assertSucceeds(adminDb.collection("consents").doc("cns_001").delete());

  // 2) Attorney-Client Privilege (BSA s.132 / DPDP): Admin is DENIED reading private chats & case docs
  await assertSucceeds(
    clientDb.collection("enquiries").doc("enq_priv_1").collection("messages").doc("msg_priv_1").set({
      enquiryId: "enq_priv_1",
      senderId: CLIENT_UID,
      senderName: "Aarav Patel",
      senderRole: "CLIENT",
      body: "Privileged legal instruction regarding court defense.",
      attachmentType: "NONE",
      readByRecipient: false,
      participantUids: [CLIENT_UID, ADVOCATE_UID],
      createdAt: pastDate(3000),
    })
  );
  await assertSucceeds(
    clientDb.collection("enquiries").doc("enq_priv_1").collection("documents").doc("doc_priv_1").set({
      enquiryId: "enq_priv_1",
      uploaderId: CLIENT_UID,
      uploaderName: "Aarav Patel",
      uploaderRole: "CLIENT",
      title: "Privileged Court Filing Draft",
      category: "PLEADING",
      fileName: "defense_brief.pdf",
      mimeType: "application/pdf",
      fileType: "PDF",
      sizeBytes: 10240,
      fileData: "JVBERi0xLjQKMSAwIG9iago=",
      participantUids: [CLIENT_UID, ADVOCATE_UID],
      createdAt: pastDate(2800),
    })
  );

  // Participants succeed reading privileged chat & document
  await assertSucceeds(
    advDb.collection("enquiries").doc("enq_priv_1").collection("messages").doc("msg_priv_1").get()
  );
  await assertSucceeds(
    advDb.collection("enquiries").doc("enq_priv_1").collection("documents").doc("doc_priv_1").get()
  );

  // Super Admin (not a party to the legal matter) is DENIED default blanket read on private chats & case docs
  await assertFails(
    adminDb.collection("enquiries").doc("enq_priv_1").collection("messages").doc("msg_priv_1").get()
  );
  await assertFails(
    adminDb.collection("enquiries").doc("enq_priv_1").collection("messages").get()
  );
  await assertFails(
    adminDb.collection("enquiries").doc("enq_priv_1").collection("documents").doc("doc_priv_1").get()
  );
  await assertFails(
    adminDb.collection("enquiries").doc("enq_priv_1").collection("documents").get()
  );

  // 3) 3-Track Statutory Grievance Redressal (IT Rules 2026 & Consumer E-Commerce Rules)
  const grvNow = pastDate(2000);
  await assertSucceeds(
    clientDb.collection("complaints").doc("GRV_2026_TEST01").set({
      reporterId: CLIENT_UID,
      reporterName: "Aarav Patel",
      targetUserId: "platform",
      targetName: "Hire Advocate Platform",
      grievanceTrack: "DATA_PRIVACY_SECURITY",
      category: "DATA_PRIVACY_SECURITY",
      description: "Requesting DPDP Section 11 data access summary and verification of privilege controls.",
      status: "OPEN",
      assignedOfficer: "Hire Advocate Designated Grievance Officer",
      slaAcknowledgementTarget: "Within 24 Hours (IT Rules 2026 / CERT-In)",
      slaResolutionTarget: "Within 7-15 Days (Priority Privacy/Security)",
      createdAt: grvNow,
      updatedAt: grvNow,
    })
  );

  // Reporter can read/list own grievance tickets; cannot self-resolve
  await assertSucceeds(
    clientDb.collection("complaints").where("reporterId", "==", CLIENT_UID).get()
  );
  await assertFails(
    clientDb.collection("complaints").doc("GRV_2026_TEST01").update({
      status: "RESOLVED",
      updatedAt: pastDate(1500),
    })
  );

  // Designated Grievance Officer (Admin) acknowledges & resolves with actionTaken
  await assertSucceeds(
    adminDb.collection("complaints").doc("GRV_2026_TEST01").update({
      status: "INVESTIGATING",
      adminNote: "Ticket acknowledged within 24h statutory window.",
      actionTaken: "Audited DPDP consent ledger and BSA privilege isolation logs.",
      assignedOfficer: "Designated Grievance & Privacy Officer",
      acknowledgedAt: pastDate(1200),
      updatedAt: pastDate(1200),
    })
  );
  await assertSucceeds(
    adminDb.collection("complaints").doc("GRV_2026_TEST01").update({
      status: "RESOLVED",
      adminNote: "Summary dispatched to user email.",
      actionTaken: "Confirmed participant-only encryption & rules isolation; exported DPDP summary.",
      resolvedAt: pastDate(800),
      updatedAt: pastDate(800),
    })
  );
});

// ==================== 10. REAL-TIME NOTIFICATIONS & CLIENT-FIRST / AGENT DIGITAL AGREEMENT SIGNING ====================

test("Real-time notifications enforce recipient/admin isolation and digital agreements support Client-first, Agent, and Advocate-first signing", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("advocates").doc(ADVOCATE_UID).set(makeAdvocatePayload(ADVOCATE_UID, { verificationStatus: "VERIFIED" }));
    // Enquiry where Client signs FIRST (legacy short description + optional fields unset)
    await db.collection("enquiries").doc("enq_sign_client_first").set(
      makeEnquiryPayload({ description: "Short brief" })
    );
    // Enquiry coordinated by an Agent
    await db.collection("enquiries").doc("enq_sign_agent").set(
      makeEnquiryPayload({
        clientId: CLIENT_UID,
        agentId: AGENT_UID,
        agentName: "Gujarat Legal Desk",
        participantUids: [CLIENT_UID, AGENT_UID, ADVOCATE_UID],
      })
    );
  });

  const clientDb = testEnv.authenticatedContext(CLIENT_UID).firestore();
  const advDb = testEnv.authenticatedContext(ADVOCATE_UID).firestore();
  const agentDb = testEnv.authenticatedContext(AGENT_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();

  // --- A) Real-time /notifications/{notificationId} ---
  const now = pastDate(5000);
  const paymentDemandNotif = {
    recipientId: CLIENT_UID,
    recipientRole: "CLIENT",
    senderId: ADVOCATE_UID,
    senderName: "Adv. Meera Desai",
    category: "PAYMENT",
    title: "Payment Demand: ₹11800",
    body: "Adv. Meera Desai requested ₹11800 (Invoice INV-2026-901) for Bail Petition drafting.",
    enquiryId: "enq_sign_client_first",
    paymentId: "pay_901",
    read: false,
    createdAt: now,
  };

  // Advocate sends payment demand notification to Client -> SUCCEEDS
  await assertSucceeds(advDb.collection("notifications").doc("ntf_pay_1").set(paymentDemandNotif));

  // Forged senderId != auth.uid or pre-marked read: true on create -> DENIED
  await assertFails(
    advDb.collection("notifications").doc("ntf_forged").set({
      ...paymentDemandNotif,
      senderId: CLIENT_UID,
    })
  );
  await assertFails(
    advDb.collection("notifications").doc("ntf_preread").set({
      ...paymentDemandNotif,
      read: true,
    })
  );

  // Client can read/list own notifications, mark as read, and delete
  await assertSucceeds(clientDb.collection("notifications").where("recipientId", "==", CLIENT_UID).get());
  await assertSucceeds(clientDb.collection("notifications").doc("ntf_pay_1").get());
  await assertSucceeds(
    clientDb.collection("notifications").doc("ntf_pay_1").update({
      read: true,
      readAt: pastDate(3000),
    })
  );

  // Outsider cannot read, list, update, or delete Client's notifications
  await assertFails(otherDb.collection("notifications").doc("ntf_pay_1").get());
  await assertFails(
    otherDb.collection("notifications").doc("ntf_pay_1").update({ read: true, readAt: pastDate(2500) })
  );
  await assertFails(otherDb.collection("notifications").doc("ntf_pay_1").delete());

  // Client deletes own notification -> SUCCEEDS
  await assertSucceeds(clientDb.collection("notifications").doc("ntf_pay_1").delete());

  // Admin Broadcast notifications: any signed-in user can create for ADMIN_BROADCAST, ONLY Admin can read/update
  await assertSucceeds(
    clientDb.collection("notifications").doc("ntf_admin_1").set({
      recipientId: "ADMIN_BROADCAST",
      recipientRole: "ADMIN",
      senderId: CLIENT_UID,
      senderName: "Aarav Patel",
      category: "PAYMENT",
      title: "Payment Dispute Escalated",
      body: "Client escalated payment INV-2026-901 for Super Admin arbitration.",
      paymentId: "pay_901",
      read: false,
      createdAt: pastDate(2000),
    })
  );
  await assertFails(clientDb.collection("notifications").doc("ntf_admin_1").get());
  await assertFails(
    otherDb.collection("notifications").where("recipientId", "==", "ADMIN_BROADCAST").get()
  );
  await assertSucceeds(
    adminDb.collection("notifications").where("recipientId", "==", "ADMIN_BROADCAST").get()
  );
  await assertSucceeds(
    adminDb.collection("notifications").doc("ntf_admin_1").update({
      read: true,
      readAt: pastDate(1500),
    })
  );

  // --- B) Client-First Digital Agreement Signing & Advocate Counter-Sign ---
  // Client signs FIRST with agreementTerms, maxRevisions, agreementHash, clientSignedAt -> SUCCEEDS
  await assertSucceeds(
    clientDb.collection("enquiries").doc("enq_sign_client_first").update({
      agreementStatus: "CLIENT_SIGNED",
      agreementTerms: "DIGITAL LEGAL ENGAGEMENT AGREEMENT (IT Act 2000) — Scope & Milestones",
      agreementHash: "1".repeat(64),
      maxRevisions: 2,
      clientSignedAt: pastDate(1800),
      updatedAt: pastDate(1800),
    })
  );
  // Client STILL cannot forge advocateSignedAt
  await assertFails(
    clientDb.collection("enquiries").doc("enq_sign_client_first").update({
      agreementStatus: "DUAL_SIGNED",
      advocateSignedAt: pastDate(1600),
      updatedAt: pastDate(1600),
    })
  );
  // Advocate counter-signs -> DUAL_SIGNED SUCCEEDS
  await assertSucceeds(
    advDb.collection("enquiries").doc("enq_sign_client_first").update({
      agreementStatus: "DUAL_SIGNED",
      agreementTerms: "DIGITAL LEGAL ENGAGEMENT AGREEMENT (IT Act 2000) — Scope & Milestones",
      agreementHash: "2".repeat(64),
      maxRevisions: 2,
      advocateSignedAt: pastDate(1200),
      updatedAt: pastDate(1200),
    })
  );

  // --- C) Agent Signing on Behalf of Client ---
  await assertSucceeds(
    agentDb.collection("enquiries").doc("enq_sign_agent").update({
      agreementStatus: "CLIENT_SIGNED",
      agreementTerms: "Agent-coordinated legal engagement terms",
      agreementHash: "3".repeat(64),
      maxRevisions: 1,
      clientSignedAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );
});

// ==================== 11. ADVOCATE PAYOUT METHODS, WITHDRAWALS & 3-DAY CLEARING OVERRIDE ====================

test("Advocate payout methods, withdrawals (min Rs.500, zero fee, Admin UTR settlement), and Admin clearing override enforce zero-trust rules", async () => {
  const seedNow = pastDate(10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("advocates").doc(ADVOCATE_UID).set(makeAdvocatePayload(ADVOCATE_UID, { verificationStatus: "VERIFIED" }));
    await db.collection("enquiries").doc("enq_wd_1").set(makeEnquiryPayload());
    await db.collection("payments").doc("pay_wd_1").set({
      enquiryId: "enq_wd_1",
      clientId: CLIENT_UID,
      clientName: "Aarav Patel",
      advocateId: ADVOCATE_UID,
      advocateName: "Adv. Meera Desai",
      invoiceNumber: "INV-2026-WD01",
      amountInr: 5000,
      baseAmountInr: 5000,
      gstRatePercent: 0,
      gstAmountInr: 0,
      totalAmountInr: 5000,
      refundedAmountInr: 0,
      direction: "CLIENT_TO_ADVOCATE",
      paymentMethod: "SANDBOX_UPI",
      sandboxMode: true,
      description: "Civil Suit Consultation & Drafting",
      status: "RELEASED",
      ledgerHash: "a".repeat(64),
      previousLedgerHash: "GENESIS",
      lastActorUid: CLIENT_UID,
      releasedAt: seedNow,
      participantUids: [CLIENT_UID, ADVOCATE_UID],
      createdAt: seedNow,
      updatedAt: seedNow,
    });
  });

  const clientDb = testEnv.authenticatedContext(CLIENT_UID).firestore();
  const advDb = testEnv.authenticatedContext(ADVOCATE_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();

  const now = pastDate(5000);

  // --- A) /payout_methods/{methodId} ---
  const validBankMethod = {
    advocateId: ADVOCATE_UID,
    methodType: "BANK_ACCOUNT",
    accountHolderName: "Adv. Meera Desai",
    bankName: "State Bank of India",
    accountNumberMasked: "XXXX-XXXX-4321",
    accountNumberLast4: "4321",
    ifscCode: "SBIN0001234",
    accountType: "SAVINGS",
    defaultMethod: true,
    verifiedByAdmin: false,
    createdAt: now,
    updatedAt: now,
  };
  const validUpiMethod = {
    advocateId: ADVOCATE_UID,
    methodType: "UPI",
    accountHolderName: "Adv. Meera Desai",
    upiId: "meeradesai@oksbi",
    defaultMethod: false,
    verifiedByAdmin: false,
    createdAt: now,
    updatedAt: now,
  };

  // Advocate cannot self-verify payout method
  await assertFails(
    advDb.collection("payout_methods").doc("pm_bad_ver").set({
      ...validBankMethod,
      verifiedByAdmin: true,
    })
  );

  // Advocate adds Bank (IFSC) & UPI methods -> SUCCEEDS
  await assertSucceeds(advDb.collection("payout_methods").doc("pm_bank_1").set(validBankMethod));
  await assertSucceeds(advDb.collection("payout_methods").doc("pm_upi_1").set(validUpiMethod));

  // Owner lists own methods; Client & Outsider DENIED reading/updating/deleting sensitive bank/UPI details
  await assertSucceeds(advDb.collection("payout_methods").where("advocateId", "==", ADVOCATE_UID).get());
  await assertFails(clientDb.collection("payout_methods").doc("pm_bank_1").get());
  await assertFails(otherDb.collection("payout_methods").doc("pm_bank_1").get());
  await assertFails(clientDb.collection("payout_methods").doc("pm_bank_1").delete());

  // Admin can read & verify payout method
  await assertSucceeds(adminDb.collection("payout_methods").doc("pm_bank_1").get());
  await assertSucceeds(
    adminDb.collection("payout_methods").doc("pm_bank_1").update({
      verifiedByAdmin: true,
      updatedAt: pastDate(4500),
    })
  );

  // --- B) /withdrawals/{withdrawalId} ---
  const validWithdrawal = {
    advocateId: ADVOCATE_UID,
    advocateName: "Adv. Meera Desai",
    payoutMethodId: "pm_bank_1",
    methodType: "BANK_ACCOUNT",
    destinationLabel: "State Bank of India •••• 4321 (SBIN0001234)",
    accountHolderName: "Adv. Meera Desai",
    ifscCode: "SBIN0001234",
    amountInr: 2000,
    platformFeeInr: 0,
    netPayoutInr: 2000,
    status: "REQUESTED",
    sandboxMode: true,
    ledgerHash: "1".repeat(64),
    previousLedgerHash: "GENESIS",
    lastActorUid: ADVOCATE_UID,
    requestedAt: pastDate(4000),
    updatedAt: pastDate(4000),
  };

  // Under minimum ₹500 (₹400) -> DENIED
  await assertFails(
    advDb.collection("withdrawals").doc("wd_small").set({
      ...validWithdrawal,
      amountInr: 400,
      netPayoutInr: 400,
    })
  );

  // Non-zero platform commission (BCI Rule 36 breach) -> DENIED
  await assertFails(
    advDb.collection("withdrawals").doc("wd_fee").set({
      ...validWithdrawal,
      platformFeeInr: 100,
      netPayoutInr: 1900,
    })
  );

  // Advocate attempting to create pre-SETTLED withdrawal -> DENIED
  await assertFails(
    advDb.collection("withdrawals").doc("wd_self_settle").set({
      ...validWithdrawal,
      status: "SETTLED",
      utrNumber: "FAKE-UTR-999",
    })
  );

  // Valid withdrawal create -> SUCCEEDS
  await assertSucceeds(advDb.collection("withdrawals").doc("wd_001").set(validWithdrawal));
  // Withdrawal to UNVERIFIED UPI method (pm_upi_1) -> DENIED
  await assertFails(
    advDb.collection("withdrawals").doc("wd_002_unverified").set({
      ...validWithdrawal,
      payoutMethodId: "pm_upi_1",
      methodType: "UPI",
      destinationLabel: "meeradesai@oksbi",
      upiId: "meeradesai@oksbi",
      ifscCode: null,
      amountInr: 1500,
      netPayoutInr: 1500,
    })
  );

  // Admin verifies pm_upi_1 -> withdrawal now SUCCEEDS
  await assertSucceeds(
    adminDb.collection("payout_methods").doc("pm_upi_1").update({
      verifiedByAdmin: true,
      verificationStatus: "VERIFIED",
      updatedAt: pastDate(4200),
    })
  );
  await assertSucceeds(
    advDb.collection("withdrawals").doc("wd_002").set({
      ...validWithdrawal,
      payoutMethodId: "pm_upi_1",
      methodType: "UPI",
      destinationLabel: "meeradesai@oksbi",
      upiId: "meeradesai@oksbi",
      ifscCode: null,
      amountInr: 1500,
      netPayoutInr: 1500,
    })
  );

  // Client & Outsider CANNOT read Advocate's withdrawals
  await assertFails(clientDb.collection("withdrawals").doc("wd_001").get());
  await assertFails(otherDb.collection("withdrawals").doc("wd_001").get());

  // Advocate CANNOT self-settle own withdrawal
  await assertFails(
    advDb.collection("withdrawals").doc("wd_001").update({
      status: "SETTLED",
      utrNumber: "FAKE-UTR-111",
      updatedAt: pastDate(3000),
    })
  );

  // Advocate CAN cancel own REQUESTED withdrawal (wd_002)
  await assertSucceeds(
    advDb.collection("withdrawals").doc("wd_002").update({
      status: "CANCELLED",
      ledgerHash: "2".repeat(64),
      previousLedgerHash: "1".repeat(64),
      updatedAt: pastDate(3000),
    })
  );

  // Super Admin transitions wd_001: REQUESTED -> PROCESSING -> SETTLED with UTR
  await assertSucceeds(
    adminDb.collection("withdrawals").doc("wd_001").update({
      status: "PROCESSING",
      adminNote: "Queued for NEFT/IMPS batch.",
      ledgerHash: "3".repeat(64),
      previousLedgerHash: "1".repeat(64),
      processedAt: pastDate(2500),
      updatedAt: pastDate(2500),
    })
  );
  await assertSucceeds(
    adminDb.collection("withdrawals").doc("wd_001").update({
      status: "SETTLED",
      utrNumber: "SBX-UTR-20260001",
      adminNote: "Settled via Sandbox Bank transfer.",
      ledgerHash: "4".repeat(64),
      previousLedgerHash: "3".repeat(64),
      settledAt: pastDate(2000),
      updatedAt: pastDate(2000),
    })
  );

  // Terminal state lock: once SETTLED, neither Admin nor Advocate can alter; Advocate cannot delete; Super Admin can delete for DB maintenance
  await assertFails(
    adminDb.collection("withdrawals").doc("wd_001").update({
      status: "REJECTED",
      rejectionReason: "Attempted post-settlement reversal",
      updatedAt: pastDate(1500),
    })
  );
  await assertFails(advDb.collection("withdrawals").doc("wd_001").delete());
  await assertSucceeds(adminDb.collection("withdrawals").doc("wd_001").delete());

  // --- C) Admin-Only Sandbox 3-Day Clearing Fast-Forward on /payments ---
  // Advocate CANNOT self-bypass 3-day clearing hold
  await assertFails(
    advDb.collection("payments").doc("pay_wd_1").update({
      clearingReleasedEarly: true,
      updatedAt: pastDate(1200),
    })
  );
  // Super Admin CAN unlock 3-day clearing hold early for Sandbox testing
  await assertSucceeds(
    adminDb.collection("payments").doc("pay_wd_1").update({
      clearingReleasedEarly: true,
      adminResolutionNote: "Sandbox 3-day clearing unlocked early.",
      updatedAt: pastDate(1000),
    })
  );
});

// ==================== 12. CHAMBER LOGO, AGREEMENT BRANDING, ADMIN FULL CRUD & DYNAMIC DB RESET ====================
test("12. Chamber Logo, Formal Agreement Branding, Admin Full CRUD, Hardened Rules & Dynamic DB Reset", async () => {
  const clientDb = testEnv.authenticatedContext(CLIENT_UID).firestore();
  const advDb = testEnv.authenticatedContext(ADVOCATE_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  const now = pastDate(8000);
  const deleteSentinel =
    advDb.app && advDb.app.firebase_ && advDb.app.firebase_.firestore && advDb.app.firebase_.firestore.FieldValue
      ? advDb.app.firebase_.firestore.FieldValue.delete()
      : null;

  // Seed base users & advocate
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(CLIENT_UID).set(makeUserPayload(CLIENT_UID, "CLIENT"));
    await db.collection("users").doc(ADVOCATE_UID).set(makeUserPayload(ADVOCATE_UID, "ADVOCATE"));
    await db.collection("advocates").doc(ADVOCATE_UID).set(makeAdvocatePayload(ADVOCATE_UID));
  });

  // A) Advocate chamber logo set & delete + audit log parity ("VERIFICATION" category allowed, invalid "PROFILE" denied)
  const sampleLogoUri = "data:image/png;base64," + "A".repeat(120);
  await assertSucceeds(
    advDb.collection("advocates").doc(ADVOCATE_UID).update({
      chamberLogoUrl: sampleLogoUri,
      updatedAt: pastDate(7000),
    })
  );
  await assertSucceeds(
    advDb.collection("audit_logs").doc("log_logo_ok").set({
      actorId: ADVOCATE_UID,
      actorEmail: "adv@example.com",
      actorRole: "ADVOCATE",
      action: "ADVOCATE_CHAMBER_LOGO_UPDATED",
      category: "VERIFICATION",
      severity: "INFO",
      targetId: ADVOCATE_UID,
      details: "Advocate updated official chamber logo for legal agreements.",
      createdAt: pastDate(6900),
    })
  );
  await assertFails(
    advDb.collection("audit_logs").doc("log_logo_bad_cat").set({
      actorId: ADVOCATE_UID,
      actorEmail: "adv@example.com",
      actorRole: "ADVOCATE",
      action: "ADVOCATE_CHAMBER_LOGO_UPDATED",
      category: "PROFILE",
      severity: "INFO",
      targetId: ADVOCATE_UID,
      details: "Invalid category must be rejected.",
      createdAt: pastDate(6800),
    })
  );
  await assertSucceeds(
    advDb.collection("advocates").doc(ADVOCATE_UID).update({
      chamberLogoUrl: deleteSentinel,
      updatedAt: pastDate(6500),
    })
  );
  // Other user CANNOT alter advocate's chamberLogoUrl
  await assertFails(
    otherDb.collection("advocates").doc(ADVOCATE_UID).update({
      chamberLogoUrl: sampleLogoUri,
      updatedAt: pastDate(6400),
    })
  );

  // B) Super Admin Full CRUD on /users + hardened docId == userId check
  await assertSucceeds(
    adminDb.collection("users").doc("usr_admin_new_1").set(
      makeUserPayload("usr_admin_new_1", "CLIENT", {
        displayName: "Rajesh Shah",
        email: "rajesh@example.com",
        accountStatus: "ACTIVE",
      })
    )
  );
  // Mismatched userId vs docId rejected even for Super Admin
  await assertFails(
    adminDb.collection("users").doc("usr_mismatch").set(
      makeUserPayload("different_uid", "CLIENT")
    )
  );
  await assertSucceeds(
    adminDb.collection("users").doc("usr_admin_new_1").update({
      displayName: "Rajesh K. Shah",
      role: "AGENT",
      accountStatus: "SUSPENDED",
      city: "Ahmedabad",
      updatedAt: pastDate(6000),
    })
  );
  // Non-admin CANNOT delete another user
  await assertFails(clientDb.collection("users").doc("usr_admin_new_1").delete());
  await assertSucceeds(adminDb.collection("users").doc("usr_admin_new_1").delete());

  // C) Super Admin Full CRUD on /advocates + hardened docId == userId check
  await assertFails(
    adminDb.collection("advocates").doc("adv_mismatch").set(
      makeAdvocatePayload("different_adv_uid")
    )
  );
  await assertSucceeds(
    adminDb.collection("advocates").doc("adv_admin_new_1").set(
      makeAdvocatePayload("adv_admin_new_1", { verificationStatus: "VERIFIED" })
    )
  );
  await assertFails(clientDb.collection("advocates").doc("adv_admin_new_1").delete());
  await assertSucceeds(adminDb.collection("advocates").doc("adv_admin_new_1").delete());

  // D) Super Admin Full CRUD on /enquiries + Agreement Logo & 5000-char Terms + hardened validation
  // Missing clientId in participantUids rejected even for Admin
  await assertFails(
    adminDb.collection("enquiries").doc("enq_bad_part").set({
      clientId: CLIENT_UID,
      clientName: "Aarav Patel",
      advocateId: ADVOCATE_UID,
      advocateName: "Adv. Meera Desai",
      subject: "Title Verification Matter",
      practiceArea: "Property",
      description: "Comprehensive property title verification across revenue records.",
      state: "Gujarat",
      district: "Surat",
      preferredChannel: "IN_APP_CHAT",
      status: "SUBMITTED",
      consentDeclared: true,
      participantUids: [ADVOCATE_UID],
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    adminDb.collection("enquiries").doc("enq_admin_1").set({
      clientId: CLIENT_UID,
      clientName: "Aarav Patel",
      advocateId: ADVOCATE_UID,
      advocateName: "Adv. Meera Desai",
      subject: "Commercial Lease Drafting",
      practiceArea: "Corporate",
      description: "Draft and register 5-year commercial lease deed in Surat.",
      state: "Gujarat",
      district: "Surat",
      preferredChannel: "IN_APP_CHAT",
      status: "SUBMITTED",
      agreementStatus: "DRAFT",
      consentDeclared: true,
      participantUids: [CLIENT_UID, ADVOCATE_UID],
      createdAt: now,
      updatedAt: now,
    })
  );
  // Advocate updates agreementLogoUrl, includeAdvocateLogo, and long formal 4500-char legal agreementTerms
  await assertSucceeds(
    advDb.collection("enquiries").doc("enq_admin_1").update({
      includeAdvocateLogo: true,
      agreementLogoUrl: sampleLogoUri,
      agreementTerms: "FORMAL LEGAL ENGAGEMENT AGREEMENT. " + "X".repeat(4400),
      agreementStatus: "ADVOCATE_SIGNED",
      advocateSignedAt: pastDate(5500),
      updatedAt: pastDate(5500),
    })
  );
  // Advocate toggles logo off and deletes agreementLogoUrl
  await assertSucceeds(
    advDb.collection("enquiries").doc("enq_admin_1").update({
      includeAdvocateLogo: false,
      agreementLogoUrl: deleteSentinel,
      updatedAt: pastDate(5200),
    })
  );
  // Admin enquiry update with invalid 1-char subject MUST be rejected by hardened isValidLegalEnquiry
  await assertFails(
    adminDb.collection("enquiries").doc("enq_admin_1").update({
      subject: "A",
      updatedAt: pastDate(5000),
    })
  );
  // Valid Admin enquiry update succeeds
  await assertSucceeds(
    adminDb.collection("enquiries").doc("enq_admin_1").update({
      subject: "Commercial Lease Deed & Registration",
      practiceArea: "Corporate",
      status: "IN_PROGRESS",
      feeEstimateInr: 25000,
      updatedAt: pastDate(4900),
    })
  );

  // E) Super Admin Full CRUD on /payments + hardened bounds & escrowFundedAt validation
  await assertSucceeds(
    adminDb.collection("payments").doc("pay_admin_1").set({
      enquiryId: "enq_admin_1",
      clientId: CLIENT_UID,
      clientName: "Aarav Patel",
      advocateId: ADVOCATE_UID,
      advocateName: "Adv. Meera Desai",
      invoiceNumber: "INV-900101",
      amountInr: 11800,
      baseAmountInr: 10000,
      gstRatePercent: 18,
      gstAmountInr: 1800,
      totalAmountInr: 11800,
      refundedAmountInr: 0,
      direction: "CLIENT_TO_ADVOCATE",
      description: "Legal drafting fee with 18% GST",
      status: "PENDING",
      sandboxMode: true,
      participantUids: [CLIENT_UID, ADVOCATE_UID],
      createdAt: pastDate(4800),
      updatedAt: pastDate(4800),
    })
  );
  // Hardened payment update rejects invalid GST rate (e.g., 28%) or refundedAmountInr > totalAmountInr
  await assertFails(
    adminDb.collection("payments").doc("pay_admin_1").update({
      gstRatePercent: 28,
      updatedAt: pastDate(4500),
    })
  );
  await assertFails(
    adminDb.collection("payments").doc("pay_admin_1").update({
      refundedAmountInr: 99999,
      updatedAt: pastDate(4400),
    })
  );
  // Hardened payment update allows Admin to set escrowFundedAt and adjust base/GST/total
  await assertSucceeds(
    adminDb.collection("payments").doc("pay_admin_1").update({
      description: "Revised drafting fee with 18% GST",
      amountInr: 17700,
      baseAmountInr: 15000,
      gstRatePercent: 18,
      gstAmountInr: 2700,
      totalAmountInr: 17700,
      status: "ESCROW_FUNDED",
      escrowFundedAt: pastDate(4200),
      updatedAt: pastDate(4200),
    })
  );
  // Non-admin CANNOT delete payment or enquiry; Super Admin CAN (Dynamic DB Reset)
  await assertFails(clientDb.collection("payments").doc("pay_admin_1").delete());
  await assertFails(advDb.collection("enquiries").doc("enq_admin_1").delete());
  await assertSucceeds(adminDb.collection("payments").doc("pay_admin_1").delete());
  await assertSucceeds(adminDb.collection("enquiries").doc("enq_admin_1").delete());

  // F) Non-admin cannot inject adminNote on complaint create
  await assertFails(
    clientDb.collection("complaints").doc("cmp_inject_1").set({
      reporterId: CLIENT_UID,
      reporterName: "Aarav Patel",
      targetUserId: ADVOCATE_UID,
      targetName: "Adv. Meera Desai",
      category: "CONDUCT",
      description: "Attempting to forge admin resolution note on create.",
      status: "OPEN",
      adminNote: "Forged approval",
      createdAt: pastDate(4000),
      updatedAt: pastDate(4000),
    })
  );
  // Super Admin can delete complaint during CRUD / DB Reset, while users remain intact
  await assertSucceeds(
    clientDb.collection("complaints").doc("cmp_clean_1").set({
      reporterId: CLIENT_UID,
      reporterName: "Aarav Patel",
      targetUserId: ADVOCATE_UID,
      targetName: "Adv. Meera Desai",
      category: "CONDUCT",
      description: "Valid complaint filed for review.",
      status: "OPEN",
      createdAt: pastDate(3800),
      updatedAt: pastDate(3800),
    })
  );
  await assertFails(clientDb.collection("complaints").doc("cmp_clean_1").delete());
  await assertSucceeds(adminDb.collection("complaints").doc("cmp_clean_1").delete());

  // Verify users table remains intact after truncating operational tables
  const clientSnap = await assertSucceeds(adminDb.collection("users").doc(CLIENT_UID).get());
  if (!clientSnap.exists) {
    throw new Error("Expected users table record to remain preserved intact.");
  }
});

// ==================== 13. ADMIN BACKUP SUITE, SCHEDULE CONFIG, PAYMENT GATEWAY METADATA & GST MATH PARITY ====================
test("13. Admin Backup Snapshots, Schedule Config, Payment Gateway Metadata & GST Math Parity", async () => {
  const clientDb = testEnv.authenticatedContext(CLIENT_UID).firestore();
  const advDb = testEnv.authenticatedContext(ADVOCATE_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  const now = pastDate(8000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("advocates").doc(ADVOCATE_UID).set(makeAdvocatePayload(ADVOCATE_UID));
    await db.collection("enquiries").doc("enq_gw_1").set(makeEnquiryPayload());
  });

  // A) /backup_snapshots/{id} — strictly Super Admin only + SHA-256 64-char validation
  const validSnapshot = {
    label: "Daily Scheduled Vault",
    backupType: "SCHEDULED_DAILY",
    storageMode: "CLOUD_AND_LOCAL",
    includedTables: ["users", "advocates", "enquiries", "payments"],
    totalRecords: 42,
    tableCountsSummary: "users:10, advocates:5, enquiries:12, payments:15",
    payloadSizeBytes: 8192,
    checksumSha256: "a".repeat(64),
    encryptionFormat: "JSON_SHA256_V1",
    payloadJson: "{\"formatVersion\":\"1.0\"}",
    localFileName: "hire_advocate_backup_20261208.json",
    createdByUid: ADMIN_UID,
    createdByEmail: ADMIN_EMAIL,
    status: "COMPLETED",
    notes: "Automated daily snapshot.",
    createdAt: now,
  };

  // Non-admin create/read/list/delete DENIED
  await assertFails(
    clientDb.collection("backup_snapshots").doc("bkp_client").set({
      ...validSnapshot,
      createdByUid: CLIENT_UID,
      createdByEmail: "client@example.com",
    })
  );
  await assertFails(clientDb.collection("backup_snapshots").get());

  // Invalid checksum length (< 64 chars) DENIED even for Super Admin
  await assertFails(
    adminDb.collection("backup_snapshots").doc("bkp_bad_hash").set({
      ...validSnapshot,
      checksumSha256: "short_hash",
    })
  );

  // Super Admin create, get, list, status update (VERIFIED), and delete SUCCEED
  await assertSucceeds(adminDb.collection("backup_snapshots").doc("bkp_001").set(validSnapshot));
  await assertSucceeds(adminDb.collection("backup_snapshots").doc("bkp_001").get());
  await assertSucceeds(adminDb.collection("backup_snapshots").get());
  await assertFails(clientDb.collection("backup_snapshots").doc("bkp_001").get());
  await assertSucceeds(
    adminDb.collection("backup_snapshots").doc("bkp_001").update({
      status: "VERIFIED",
      notes: "SHA-256 verified clean.",
    })
  );
  // Checksum immutability on update: tampering checksumSha256 is DENIED
  await assertFails(
    adminDb.collection("backup_snapshots").doc("bkp_001").update({
      checksumSha256: "b".repeat(64),
    })
  );
  await assertFails(clientDb.collection("backup_snapshots").doc("bkp_001").delete());
  await assertSucceeds(adminDb.collection("backup_snapshots").doc("bkp_001").delete());

  // B) /platform_config/backup_schedule — strictly Super Admin read/write, never deletable
  const validSchedule = {
    enabled: true,
    frequency: "DAILY",
    scheduledHour24: 2,
    scheduledMinute: 0,
    retentionCount: 7,
    includedTables: ["users", "advocates", "enquiries", "payments"],
    autoBackupBeforeReset: true,
    autoSaveLocalCopy: true,
    nextScheduledAtMillis: Date.now() + 86400000,
    lastStatus: "NEVER_RUN",
    updatedBy: ADMIN_EMAIL,
    updatedAt: now,
  };
  await assertFails(clientDb.collection("platform_config").doc("backup_schedule").set(validSchedule));
  await assertSucceeds(adminDb.collection("platform_config").doc("backup_schedule").set(validSchedule));
  await assertSucceeds(adminDb.collection("platform_config").doc("backup_schedule").get());
  await assertFails(clientDb.collection("platform_config").doc("backup_schedule").get());
  await assertSucceeds(
    adminDb.collection("platform_config").doc("backup_schedule").update({
      frequency: "EVERY_12_HOURS",
      retentionCount: 14,
      lastStatus: "OK",
      lastRunAt: pastDate(2000),
      updatedAt: pastDate(2000),
    })
  );
  await assertFails(adminDb.collection("platform_config").doc("backup_schedule").delete());

  // C) /platform_config/compliance — gateway readiness fields & PIN requirement
  await assertSucceeds(
    adminDb.collection("platform_config").doc("compliance").set({
      marketplaceProposalsEnabled: true,
      paymentsModuleEnabled: true,
      paidRankingEnabled: false,
      publicRatingsEnabled: false,
      agentCommissionEnabled: false,
      advocatePhotosPublic: false,
      paymentEnvironment: "SANDBOX_TESTING",
      paymentGatewayProvider: "RAZORPAY",
      requirePaymentPinForAll: true,
      complianceNotice: "Sandbox testing mode locked.",
      updatedBy: ADMIN_EMAIL,
      createdAt: now,
      updatedAt: now,
    })
  );

  // D) /payments — GST mathematical parity check & gateway metadata on client funding
  // GST math tampering on create (base 10000 + gst 1800 != total 500) is DENIED
  await assertFails(
    advDb.collection("payments").doc("pay_bad_gst").set({
      enquiryId: "enq_gw_1",
      clientId: CLIENT_UID,
      clientName: "Aarav Patel",
      advocateId: ADVOCATE_UID,
      advocateName: "Adv. Meera Desai",
      invoiceNumber: "INV-2026-BADGST",
      amountInr: 500,
      baseAmountInr: 10000,
      gstRatePercent: 18,
      gstAmountInr: 1800,
      totalAmountInr: 500,
      refundedAmountInr: 0,
      direction: "CLIENT_TO_ADVOCATE",
      description: "Tampered GST math invoice",
      status: "PENDING",
      sandboxMode: true,
      participantUids: [CLIENT_UID, ADVOCATE_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid PENDING invoice with exact GST parity SUCCEEDS
  await assertSucceeds(
    advDb.collection("payments").doc("pay_gw_1").set({
      enquiryId: "enq_gw_1",
      clientId: CLIENT_UID,
      clientName: "Aarav Patel",
      advocateId: ADVOCATE_UID,
      advocateName: "Adv. Meera Desai",
      invoiceNumber: "INV-2026-GW01",
      amountInr: 11800,
      baseAmountInr: 10000,
      gstRatePercent: 18,
      gstAmountInr: 1800,
      totalAmountInr: 11800,
      refundedAmountInr: 0,
      direction: "CLIENT_TO_ADVOCATE",
      description: "Drafting commercial agreement with 18% GST",
      status: "PENDING",
      sandboxMode: true,
      gatewayProvider: "RAZORPAY",
      participantUids: [CLIENT_UID, ADVOCATE_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Client funds PENDING -> ESCROW_FUNDED with full gateway order/txn/signature/idempotency metadata
  await assertSucceeds(
    clientDb.collection("payments").doc("pay_gw_1").update({
      status: "ESCROW_FUNDED",
      paymentMethod: "SANDBOX_UPI",
      sandboxMode: true,
      paymentReference: "SBX-UPI-998877",
      gatewayProvider: "RAZORPAY",
      gatewayOrderId: "ord_sbx_20261208_001",
      gatewayTransactionId: "pay_sbx_20261208_001",
      gatewaySignature: "e".repeat(64),
      idempotencyKey: "IDEM-20261208-ABCD1234",
      escrowFundedAt: pastDate(2000),
      ledgerHash: "f".repeat(64),
      previousLedgerHash: "GENESIS",
      lastActorUid: CLIENT_UID,
      updatedAt: pastDate(2000),
    })
  );

  // Invalid gatewayProvider enum is DENIED
  await assertFails(
    adminDb.collection("payments").doc("pay_gw_1").update({
      gatewayProvider: "UNKNOWN_UNSUPPORTED_GW",
      updatedAt: pastDate(1000),
    })
  );
});

// ==================== 14. 4-STAGE PRIVILEGE-SAFE ESCROW DISPUTE CENTER ====================

test("4-Stage Escrow Dispute Center enforces BCI Rule 36 Rs.0 fee, BSA s.132 evidence lock, split parity, and zero-trust roles", async () => {
  const now = pastDate(8000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("advocates").doc(ADVOCATE_UID).set(makeAdvocatePayload(ADVOCATE_UID));
    await ctx.firestore().collection("enquiries").doc("enq_dsp_1").set(makeEnquiryPayload());
    await ctx.firestore().collection("payments").doc("pay_dsp_1").set({
      enquiryId: "enq_dsp_1",
      clientId: CLIENT_UID,
      clientName: "Aarav Patel",
      advocateId: ADVOCATE_UID,
      advocateName: "Adv. Meera Desai",
      invoiceNumber: "INV-2026-DSP01",
      amountInr: 11800,
      baseAmountInr: 10000,
      gstRatePercent: 18,
      gstAmountInr: 1800,
      totalAmountInr: 11800,
      refundedAmountInr: 0,
      direction: "CLIENT_TO_ADVOCATE",
      description: "Milestone 1 writ drafting escrow",
      status: "ESCROW_FUNDED",
      sandboxMode: true,
      participantUids: [CLIENT_UID, ADVOCATE_UID],
      createdAt: now,
      updatedAt: now,
    });
  });

  const clientDb = testEnv.authenticatedContext(CLIENT_UID).firestore();
  const advDb = testEnv.authenticatedContext(ADVOCATE_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();

  const makeDisputePayload = (overrides = {}) => ({
    caseNumber: "DSP-2026-1001",
    paymentId: "pay_dsp_1",
    enquiryId: "enq_dsp_1",
    matterTitle: "High Court Writ Petition",
    clientId: CLIENT_UID,
    clientName: "Aarav Patel",
    advocateId: ADVOCATE_UID,
    advocateName: "Adv. Meera Desai",
    participantUids: [CLIENT_UID, ADVOCATE_UID],
    filedByUid: CLIENT_UID,
    filedByRole: "CLIENT",
    filedByName: "Aarav Patel",
    reasonCategory: "DELIVERABLE_NOT_RECEIVED",
    issueSummary: "Milestone 1 draft not received within agreed 7-day timeline.",
    stage: "STAGE_1_FILED",
    disputedTotalInr: 11800,
    disputedBaseFeeInr: 10000,
    disputedGstInr: 1800,
    proposedClientRefundInr: 11800,
    proposedAdvocateReleaseInr: 0,
    lastOfferByUid: CLIENT_UID,
    lastOfferByRole: "CLIENT",
    offerCount: 1,
    arbitrationFeeInr: 0,
    responseDeadlineMillis: Date.now() + 7 * 86400000,
    evidenceCutoffMillis: 0,
    coolingOffUntilMillis: 0,
    adjournmentUsed: false,
    evidenceLocked: false,
    chargebackHold: false,
    privilegeRedactionConfirmed: true,
    statutoryRightsPreserved: true,
    finalClientRefundInr: 0,
    finalAdvocateReleaseInr: 0,
    sandboxMode: true,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  });

  // 1) BCI Rule 36: non-zero arbitrationFeeInr is DENIED
  await assertFails(
    clientDb.collection("disputes").doc("dsp_bad_fee").set(makeDisputePayload({ arbitrationFeeInr: 380 }))
  );

  // 2) Exact split math violation (5000 + 5000 != 11800) is DENIED
  await assertFails(
    clientDb.collection("disputes").doc("dsp_bad_split").set(
      makeDisputePayload({ proposedClientRefundInr: 5000, proposedAdvocateReleaseInr: 5000 })
    )
  );

  // 3) Outsider cannot create dispute
  await assertFails(
    otherDb.collection("disputes").doc("dsp_intruder").set(makeDisputePayload({ filedByUid: OTHER_UID }))
  );

  // 4) Client validly opens Stage 1 dispute (Rs.0 fee)
  await assertSucceeds(clientDb.collection("disputes").doc("dsp_001").set(makeDisputePayload()));

  // 5) Outsider cannot read dispute
  await assertFails(otherDb.collection("disputes").doc("dsp_001").get());

  // 6) Client cannot self-accept their own initial offer
  await assertFails(
    clientDb.collection("disputes").doc("dsp_001").update({
      stage: "RESOLVED_MUTUAL",
      finalClientRefundInr: 11800,
      finalAdvocateReleaseInr: 0,
      updatedAt: pastDate(6000),
    })
  );

  // 7) Advocate submits Stage 2 Counter-Offer (partial split Rs.4000 Client / Rs.7800 Advocate)
  await assertSucceeds(
    advDb.collection("disputes").doc("dsp_001").update({
      stage: "STAGE_2_NEGOTIATION",
      proposedClientRefundInr: 4000,
      proposedAdvocateReleaseInr: 7800,
      lastOfferByUid: ADVOCATE_UID,
      lastOfferByRole: "ADVOCATE",
      offerCount: 2,
      updatedAt: pastDate(5500),
    })
  );

  // 8) Advocate adds redacted evidence (BSA s.132 attestation = true SUCCEEDS; false DENIED)
  await assertFails(
    advDb.collection("disputes").doc("dsp_001").collection("entries").doc("ent_bad_priv").set({
      disputeId: "dsp_001",
      authorUid: ADVOCATE_UID,
      authorName: "Adv. Meera Desai",
      authorRole: "ADVOCATE",
      entryType: "EVIDENCE",
      title: "Unredacted Draft",
      body: "Missing redaction attestation.",
      privilegeRedactionConfirmed: false,
      participantUids: [CLIENT_UID, ADVOCATE_UID],
      createdAt: pastDate(5200),
    })
  );
  await assertSucceeds(
    advDb.collection("disputes").doc("dsp_001").collection("entries").doc("ent_ev_1").set({
      disputeId: "dsp_001",
      authorUid: ADVOCATE_UID,
      authorName: "Adv. Meera Desai",
      authorRole: "ADVOCATE",
      entryType: "EVIDENCE",
      evidenceCategory: "COURT_CAUSE_LIST",
      title: "High Court Cause List Confirmation",
      body: "Redacted cause list timestamp confirming hearing appearance on schedule.",
      privilegeRedactionConfirmed: true,
      participantUids: [CLIENT_UID, ADVOCATE_UID],
      createdAt: pastDate(5000),
    })
  );

  // 9) Entries are append-only: Advocate cannot edit or delete entry
  await assertFails(
    advDb.collection("disputes").doc("dsp_001").collection("entries").doc("ent_ev_1").update({
      body: "Tampered body",
    })
  );
  await assertFails(
    advDb.collection("disputes").doc("dsp_001").collection("entries").doc("ent_ev_1").delete()
  );

  // 10) Advocate cannot forge Stage 4 Admin Determination or toggle chargebackHold
  await assertFails(
    advDb.collection("disputes").doc("dsp_001").update({
      stage: "RESOLVED_ESCROW_ORDER",
      updatedAt: pastDate(4800),
    })
  );
  await assertFails(
    advDb.collection("disputes").doc("dsp_001").update({
      chargebackHold: true,
      updatedAt: pastDate(4700),
    })
  );

  // 11) Client escalates to Stage 4 Escrow Review & locks Evidence Vault
  await assertSucceeds(
    clientDb.collection("disputes").doc("dsp_001").update({
      stage: "STAGE_4_ESCROW_REVIEW",
      evidenceLocked: true,
      updatedAt: pastDate(4000),
    })
  );

  // 12) Once evidenceLocked == true at Stage 4, participant CANNOT inject new EVIDENCE
  await assertFails(
    advDb.collection("disputes").doc("dsp_001").collection("entries").doc("ent_late_ev").set({
      disputeId: "dsp_001",
      authorUid: ADVOCATE_UID,
      authorName: "Adv. Meera Desai",
      authorRole: "ADVOCATE",
      entryType: "EVIDENCE",
      title: "Late Evidence Injection Attempt",
      body: "Attempting to sneak evidence after Stage 4 lock.",
      privilegeRedactionConfirmed: true,
      participantUids: [CLIENT_UID, ADVOCATE_UID],
      createdAt: pastDate(3500),
    })
  );

  // 13) Super Admin issues Stage 4 Contractual Escrow Order & logs ESCROW_DETERMINATION entry
  await assertSucceeds(
    adminDb.collection("disputes").doc("dsp_001").update({
      stage: "RESOLVED_ESCROW_ORDER",
      finalClientRefundInr: 3800,
      finalAdvocateReleaseInr: 8000,
      proposedClientRefundInr: 3800,
      proposedAdvocateReleaseInr: 8000,
      resolutionSummary: "Based strictly on redacted vault timeline, ordered Rs.3800 client refund and Rs.8000 advocate release. Statutory legal rights preserved.",
      resolvedByRole: "ADMIN",
      creditNoteNumber: "CN-DSP-2026-1001",
      coolingOffUntilMillis: Date.now() + 86400000,
      resolvedAt: pastDate(2000),
      updatedAt: pastDate(2000),
    })
  );
  await assertSucceeds(
    adminDb.collection("disputes").doc("dsp_001").collection("entries").doc("ent_admin_order").set({
      disputeId: "dsp_001",
      authorUid: ADMIN_UID,
      authorName: "Escrow Review Desk (Super Admin)",
      authorRole: "ADMIN",
      entryType: "ESCROW_DETERMINATION",
      title: "Stage 4 Contractual Escrow Order: Client ₹3800 / Advocate ₹8000",
      body: "Statutory non-waiver notice attached per Indian Contract Act s.28.",
      privilegeRedactionConfirmed: true,
      participantUids: [CLIENT_UID, ADVOCATE_UID],
      createdAt: pastDate(1900),
    })
  );

  // 14) DISPUTE notification category is permitted
  await assertSucceeds(
    adminDb.collection("notifications").doc("ntf_dsp_001").set({
      recipientId: CLIENT_UID,
      recipientRole: "CLIENT",
      senderId: ADMIN_UID,
      senderName: "Escrow Review Desk",
      category: "DISPUTE",
      title: "Escrow Determination Order: DSP-2026-1001",
      body: "Stage 4 Escrow Order issued. Statutory legal rights remain fully preserved.",
      paymentId: "pay_dsp_1",
      read: false,
      createdAt: pastDate(1800),
    })
  );
});

// ==================== 15. WORK COMPLETION LOCKS & EMAIL MANAGEMENT (/email_settings + /mail) ====================

test("Work completion locks chat/docs/milestones/invoices AND Email Management (/email_settings + /mail) enforces zero-trust rules", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(CLIENT_UID).set(makeUserPayload(CLIENT_UID, "CLIENT"));
    await db.collection("advocates").doc(ADVOCATE_UID).set(makeAdvocatePayload(ADVOCATE_UID, { verificationStatus: "VERIFIED" }));
    await db.collection("enquiries").doc("enq_lock_1").set(makeEnquiryPayload({ status: "IN_PROGRESS" }));
    await db.collection("enquiries").doc("enq_lock_1").collection("documents").doc("doc_before_close").set({
      enquiryId: "enq_lock_1",
      uploaderId: CLIENT_UID,
      uploaderName: "Aarav Patel",
      uploaderRole: "CLIENT",
      title: "Sale Deed Copy",
      category: "EVIDENCE",
      fileName: "sale_deed.pdf",
      mimeType: "application/pdf",
      fileType: "PDF",
      sizeBytes: 2048,
      fileData: "JVBERi0xLjQK",
      participantUids: [CLIENT_UID, ADVOCATE_UID],
      createdAt: pastDate(10000),
    });
  });

  const clientDb = testEnv.authenticatedContext(CLIENT_UID).firestore();
  const advDb = testEnv.authenticatedContext(ADVOCATE_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();

  // 1) Client completes / closes the work
  await assertSucceeds(
    clientDb.collection("enquiries").doc("enq_lock_1").update({
      status: "COMPLETED",
      updatedAt: pastDate(9000),
    })
  );

  // 2) Chat message creation is DENIED after work completion
  await assertFails(
    clientDb.collection("enquiries").doc("enq_lock_1").collection("messages").doc("msg_after_close").set({
      enquiryId: "enq_lock_1",
      senderId: CLIENT_UID,
      senderName: "Aarav Patel",
      senderRole: "CLIENT",
      body: "Message after completion must fail",
      attachmentType: "NONE",
      readByRecipient: false,
      participantUids: [CLIENT_UID, ADVOCATE_UID],
      createdAt: pastDate(8500),
    })
  );

  // 3) Case document upload is DENIED after work completion
  await assertFails(
    clientDb.collection("enquiries").doc("enq_lock_1").collection("documents").doc("doc_after_close").set({
      enquiryId: "enq_lock_1",
      uploaderId: CLIENT_UID,
      uploaderName: "Aarav Patel",
      uploaderRole: "CLIENT",
      title: "Late Upload",
      category: "OTHER",
      fileName: "late.pdf",
      mimeType: "application/pdf",
      fileType: "PDF",
      sizeBytes: 1024,
      fileData: "JVBERi0xLjQK",
      participantUids: [CLIENT_UID, ADVOCATE_UID],
      createdAt: pastDate(8000),
    })
  );

  // 4) Case document DELETE by uploader is DENIED after work completion (read-only archive!)
  await assertFails(
    clientDb.collection("enquiries").doc("enq_lock_1").collection("documents").doc("doc_before_close").delete()
  );

  // 5) Reading archived document STILL SUCCEEDS for participants
  await assertSucceeds(
    advDb.collection("enquiries").doc("enq_lock_1").collection("documents").doc("doc_before_close").get()
  );

  // 6) Advocate CANNOT propose a new milestone or issue a new invoice after work completion
  await assertFails(
    advDb.collection("enquiries").doc("enq_lock_1").collection("milestones").doc("ms_after_close").set({
      enquiryId: "enq_lock_1",
      clientId: CLIENT_UID,
      advocateId: ADVOCATE_UID,
      orderIndex: 1,
      title: "Late Milestone",
      scopeDescription: "Should not be allowed after matter completion",
      amountInr: 5000,
      status: "PROPOSED",
      revisionsUsed: 0,
      maxRevisions: 2,
      participantUids: [CLIENT_UID, ADVOCATE_UID],
      createdAt: pastDate(7500),
      updatedAt: pastDate(7500),
    })
  );
  await assertFails(
    advDb.collection("payments").doc("pay_after_close").set({
      enquiryId: "enq_lock_1",
      clientId: CLIENT_UID,
      clientName: "Aarav Patel",
      advocateId: ADVOCATE_UID,
      advocateName: "Adv. Meera Desai",
      invoiceNumber: "INV-LATE-01",
      amountInr: 5000,
      description: "Invoice after completion must fail",
      status: "PENDING",
      participantUids: [CLIENT_UID, ADVOCATE_UID],
      createdAt: pastDate(7000),
      updatedAt: pastDate(7000),
    })
  );

  // 7) Email Settings: Only Admin can write /email_settings/global; signed-in users can read
  const emailCfg = {
    masterEmailEnabled: true,
    sandboxHoldMode: true,
    senderName: "Hire Advocate Legal Escrow",
    senderEmail: "no-reply@hireadvocate.in",
    replyToEmail: "support@hireadvocate.in",
    smtpProviderLabel: "Firebase Trigger Email Extension (SMTP Ready)",
    footerLegalText: "Automated transactional alert. Zero privileged legal chat content included (BSA 2023 s.132).",
    enabledEvents: ["PAYMENT_FUNDED", "PAYMENT_RELEASED", "WITHDRAWAL_SETTLED", "WITHDRAWAL_FAILED", "MATTER_COMPLETED_CLOSED"],
    updatedBy: ADMIN_EMAIL,
    updatedAt: pastDate(6000),
  };
  await assertFails(clientDb.collection("email_settings").doc("global").set(emailCfg));
  await assertSucceeds(adminDb.collection("email_settings").doc("global").set(emailCfg));
  await assertSucceeds(clientDb.collection("email_settings").doc("global").get());

  // 8) Transactional Email Outbox (/mail/{mailId}): valid user queue succeeds, status spoof fails, cross-user read denied
  const validMail = {
    to: ["aarav.client@example.com"],
    replyTo: "support@hireadvocate.in",
    message: {
      subject: "[Hire Advocate] Escrow Payment Confirmed — INV-2026-001",
      text: "Your sandbox escrow payment of Rs. 11,800 is confirmed.",
      html: "<html><body><p>Your sandbox escrow payment of Rs. 11,800 is confirmed.</p></body></html>",
    },
    eventType: "PAYMENT_FUNDED",
    recipientUid: CLIENT_UID,
    recipientName: "Aarav Patel",
    recipientRole: "CLIENT",
    recipientEmail: "aarav.client@example.com",
    subjectPreview: "[Hire Advocate] Escrow Payment Confirmed — INV-2026-001",
    summaryPreview: "Escrow payment of Rs. 11,800 funded in Sandbox Vault.",
    status: "SANDBOX_QUEUED",
    deliveryMode: "SANDBOX_OUTBOX",
    referenceId: "pay_001",
    triggeredByUid: CLIENT_UID,
    sandboxMode: true,
    createdAt: pastDate(5000),
    updatedAt: pastDate(5000),
  };
  // Non-admin cannot forge status == SENT
  await assertFails(clientDb.collection("mail").doc("mail_spoof").set({ ...validMail, status: "SENT" }));
  // Valid queue succeeds
  await assertSucceeds(clientDb.collection("mail").doc("mail_001").set(validMail));
  // Recipient can read own email record; outsider DENIED; Admin can read & update status to SENT
  await assertSucceeds(clientDb.collection("mail").doc("mail_001").get());
  await assertFails(otherDb.collection("mail").doc("mail_001").get());
  await assertSucceeds(adminDb.collection("mail").doc("mail_001").update({
    ...validMail,
    status: "SENT",
    updatedAt: pastDate(4000),
  }));

  // 9) Dispute Acceptance (DISPUTED -> RELEASED) & Withdrawal (DISPUTED -> ESCROW_FUNDED) Rules Parity
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("enquiries").doc("enq_disp_sync").set({
      clientId: CLIENT_UID,
      clientName: "Aarav Patel",
      advocateId: ADVOCATE_UID,
      advocateName: "Adv. Meera Desai",
      subject: "Dispute Sync Contract",
      practiceArea: "Civil",
      description: "Milestone escrow dispute recovery test",
      state: "Gujarat",
      district: "Surat",
      preferredChannel: "IN_APP_CHAT",
      status: "ACCEPTED",
      participantUids: [CLIENT_UID, ADVOCATE_UID],
      createdAt: pastDate(50000),
      updatedAt: pastDate(40000),
    });
    await db.collection("enquiries").doc("enq_disp_sync").collection("milestones").doc("ms_disp_1").set({
      enquiryId: "enq_disp_sync",
      clientId: CLIENT_UID,
      advocateId: ADVOCATE_UID,
      orderIndex: 1,
      title: "Drafting Petition",
      scopeDescription: "Draft and file",
      amountInr: 10000,
      status: "DISPUTED",
      revisionsUsed: 0,
      maxRevisions: 2,
      participantUids: [CLIENT_UID, ADVOCATE_UID],
      createdAt: pastDate(45000),
      updatedAt: pastDate(35000),
    });
    await db.collection("payments").doc("pay_disp_withdraw").set({
      enquiryId: "enq_disp_sync",
      milestoneId: "ms_disp_1",
      clientId: CLIENT_UID,
      clientName: "Aarav Patel",
      advocateId: ADVOCATE_UID,
      advocateName: "Adv. Meera Desai",
      invoiceNumber: "INV-DISP-WD",
      amountInr: 10000,
      baseAmountInr: 10000,
      gstRatePercent: 0,
      gstAmountInr: 0,
      totalAmountInr: 10000,
      refundedAmountInr: 0,
      description: "Escrow Dispute Withdrawal Test",
      status: "DISPUTED",
      escrowFundedAt: pastDate(44000),
      participantUids: [CLIENT_UID, ADVOCATE_UID],
      createdAt: pastDate(45000),
      updatedAt: pastDate(35000),
    });
    await db.collection("payments").doc("pay_disp_release").set({
      enquiryId: "enq_disp_sync",
      milestoneId: "ms_disp_1",
      clientId: CLIENT_UID,
      clientName: "Aarav Patel",
      advocateId: ADVOCATE_UID,
      advocateName: "Adv. Meera Desai",
      invoiceNumber: "INV-DISP-REL",
      amountInr: 10000,
      baseAmountInr: 10000,
      gstRatePercent: 0,
      gstAmountInr: 0,
      totalAmountInr: 10000,
      refundedAmountInr: 0,
      description: "Escrow Dispute Mutual Release Test",
      status: "DISPUTED",
      escrowFundedAt: pastDate(44000),
      participantUids: [CLIENT_UID, ADVOCATE_UID],
      createdAt: pastDate(45000),
      updatedAt: pastDate(35000),
    });
  });

  // Client can restore DISPUTED payment back to ESCROW_FUNDED on dispute withdrawal
  await assertSucceeds(
    clientDb.collection("payments").doc("pay_disp_withdraw").update({
      status: "ESCROW_FUNDED",
      issueNote: "Dispute withdrawn by client",
      updatedAt: pastDate(3000),
    })
  );

  // Client can release DISPUTED payment to RELEASED upon accepting full-release mutual settlement
  await assertSucceeds(
    clientDb.collection("payments").doc("pay_disp_release").update({
      status: "RELEASED",
      releasedAt: pastDate(2500),
      updatedAt: pastDate(2500),
    })
  );

  // Client can approve DISPUTED milestone upon release, and restore DISPUTED -> DELIVERED upon withdrawal
  await assertSucceeds(
    clientDb.collection("enquiries").doc("enq_disp_sync").collection("milestones").doc("ms_disp_1").update({
      status: "DELIVERED",
      revisionFeedback: "Dispute withdrawn by client",
      updatedAt: pastDate(2000),
    })
  );
  await assertSucceeds(
    clientDb.collection("enquiries").doc("enq_disp_sync").collection("milestones").doc("ms_disp_1").update({
      status: "APPROVED",
      updatedAt: pastDate(1500),
    })
  );
});

// ==================== 13. CASE MARKET: REQUIREMENTS, SEALED BID ISOLATION, VERIFIED GATE & ATOMIC AWARD ====================
test("13. Case Market enforces verified-advocate bidding gate, sealed-bid isolation, atomic workspace creation, and admin moderation", async () => {
  const COMPETING_ADV_UID = "advocate_competitor_2";
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("advocates").doc(ADVOCATE_UID).set(
      makeAdvocatePayload(ADVOCATE_UID, { verificationStatus: "PENDING" })
    );
    await db.collection("advocates").doc(COMPETING_ADV_UID).set(
      makeAdvocatePayload(COMPETING_ADV_UID, {
        fullName: "Adv. Vikram Rathore",
        verificationStatus: "VERIFIED",
      })
    );
  });

  const clientDb = testEnv.authenticatedContext(CLIENT_UID).firestore();
  const advDb = testEnv.authenticatedContext(ADVOCATE_UID).firestore();
  const competitorDb = testEnv.authenticatedContext(COMPETING_ADV_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();

  const now = pastDate(8000);
  const validReq = {
    clientId: CLIENT_UID,
    clientDisplayName: "Aarav Patel",
    postedByRole: "CLIENT",
    title: "Commercial Lease Breach & Eviction Suit — Surat",
    practiceArea: "Property",
    courtType: "Surat District & Sessions Court",
    description: "Need representation for commercial shop lease termination notice and possession recovery suit.",
    urgency: "PRIORITY",
    budgetType: "RANGE",
    budgetMinInr: 15000,
    budgetMaxInr: 35000,
    city: "Surat",
    district: "Surat",
    state: "Gujarat",
    latitude: 21.1702,
    longitude: 72.8311,
    sealAllBids: false,
    status: "OPEN",
    bidCount: 0,
    createdAt: now,
    updatedAt: now,
  };

  // Client cannot forge bidCount != 0 or pre-AWARDED status on create
  await assertFails(
    clientDb.collection("case_requirements").doc("req_bad").set({ ...validReq, bidCount: 3 })
  );
  await assertSucceeds(clientDb.collection("case_requirements").doc("req_001").set(validReq));

  const validBidUnverified = {
    requirementId: "req_001",
    clientId: CLIENT_UID,
    advocateId: ADVOCATE_UID,
    advocateName: "Adv. Meera Desai",
    advocateEnrollmentNumber: "G/1234/2018",
    advocateRating: 4.8,
    advocateTotalReviews: 12,
    advocateVerified: false,
    advocateChamberAddress: "402, Nyay Mandir Chambers, Nanpura, Surat",
    advocateCity: "Surat",
    advocateDistrict: "Surat",
    advocateState: "Gujarat",
    advocateLatitude: 21.1862,
    advocateLongitude: 72.8111,
    advocateContactPhone: "+91 98250 11223",
    advocateContactEmail: "meera.desai@example.com",
    distanceKmSnapshot: 2.7,
    proposedFeeInr: 22000,
    estimatedDays: 14,
    proposalSummary: "Complete title review, legal notice under Transfer of Property Act, and plaint drafting.",
    proposedMilestones: [
      {
        orderIndex: 1,
        title: "Notice & Lease Audit",
        scopeDescription: "Audit registered lease deed and serve statutory quit notice.",
        amountInr: 8000,
        dueLabel: "5 days",
      },
      {
        orderIndex: 2,
        title: "Civil Suit Filing",
        scopeDescription: "Draft and file civil recovery suit before Surat District Court.",
        amountInr: 14000,
        dueLabel: "14 days",
      },
    ],
    isSealed: true,
    status: "PENDING",
    createdAt: pastDate(7000),
    updatedAt: pastDate(7000),
  };

  // Unverified advocate BLOCKED while default requireVerifiedAdvocateToBid = true
  await assertFails(advDb.collection("case_bids").doc("bid_unver").set(validBidUnverified));

  // Verified competitor advocate CAN submit a sealed bid & increment bidCount
  const validCompetitorBid = {
    ...validBidUnverified,
    advocateId: COMPETING_ADV_UID,
    advocateName: "Adv. Vikram Rathore",
    advocateVerified: true,
    proposedFeeInr: 24000,
  };
  await assertSucceeds(competitorDb.collection("case_bids").doc("bid_comp_1").set(validCompetitorBid));
  await assertSucceeds(
    competitorDb.collection("case_requirements").doc("req_001").update({
      bidCount: 1,
      updatedAt: pastDate(6800),
    })
  );

  // Strict Sealed-Bid Read Isolation: ADVOCATE_UID CANNOT read COMPETING_ADV_UID's bid!
  await assertFails(advDb.collection("case_bids").doc("bid_comp_1").get());
  // Owner Client and Admin CAN read the bid
  await assertSucceeds(clientDb.collection("case_bids").doc("bid_comp_1").get());
  await assertSucceeds(adminDb.collection("case_bids").doc("bid_comp_1").get());

  // Super Admin toggles requireVerifiedAdvocateToBid = false -> now pending advocate CAN bid!
  await assertSucceeds(
    adminDb.collection("platform_config").doc("compliance").set({
      marketplaceProposalsEnabled: true,
      paymentsModuleEnabled: true,
      paidRankingEnabled: false,
      publicRatingsEnabled: true,
      agentCommissionEnabled: false,
      advocatePhotosPublic: false,
      caseMarketEnabled: true,
      requireVerifiedAdvocateToBid: false,
      sealedBidsEnabled: true,
      revealBidderContactBeforeAward: true,
      maxOpenRequirementsPerClient: 10,
      maxActiveBidsPerAdvocate: 25,
      updatedBy: ADMIN_EMAIL,
      createdAt: pastDate(6500),
      updatedAt: pastDate(6500),
    })
  );
  await assertSucceeds(advDb.collection("case_bids").doc("bid_adv_1").set(validBidUnverified));

  // Client CANNOT tamper with advocate's proposedFeeInr when shortlisting
  await assertFails(
    clientDb.collection("case_bids").doc("bid_comp_1").update({
      proposedFeeInr: 1000,
      status: "SHORTLISTED",
      updatedAt: pastDate(6000),
    })
  );

  // Client shortlists competitor bid
  await assertSucceeds(
    clientDb.collection("case_bids").doc("bid_comp_1").update({
      status: "SHORTLISTED",
      clientNote: "Nearest to Nanpura court & clear milestone split.",
      updatedAt: pastDate(6000),
    })
  );

  // Atomic Award Batch: marks req_001 AWARDED, bid_comp_1 AWARDED, creates CONFIRMED enquiry + milestone together
  const batch = clientDb.batch();
  const awardTime = pastDate(5000);
  batch.set(clientDb.collection("enquiries").doc("enq_award_1"), {
    clientId: CLIENT_UID,
    clientName: "Aarav Patel",
    advocateId: COMPETING_ADV_UID,
    advocateName: "Adv. Vikram Rathore",
    subject: "Commercial Lease Breach & Eviction Suit — Surat",
    practiceArea: "Property",
    description: "Awarded via Case Market bid",
    state: "Gujarat",
    district: "Surat",
    courtName: "Surat District & Sessions Court",
    preferredChannel: "IN_APP_CHAT",
    status: "CONFIRMED",
    feeEstimateInr: 24000,
    milestoneSummary: "2 proposed milestone(s) auto-created from awarded Case Market bid.",
    agreementStatus: "DRAFT",
    consentDeclared: true,
    participantUids: [CLIENT_UID, COMPETING_ADV_UID],
    sourceRequirementId: "req_001",
    sourceBidId: "bid_comp_1",
    createdAt: awardTime,
    updatedAt: awardTime,
  });
  batch.set(
    clientDb.collection("enquiries").doc("enq_award_1").collection("milestones").doc("ms_award_1"),
    {
      enquiryId: "enq_award_1",
      clientId: CLIENT_UID,
      advocateId: COMPETING_ADV_UID,
      orderIndex: 1,
      title: "Notice & Lease Audit",
      scopeDescription: "Audit registered lease deed and serve statutory quit notice.",
      amountInr: 8000,
      dueLabel: "5 days",
      status: "PROPOSED",
      revisionsUsed: 0,
      maxRevisions: 2,
      participantUids: [CLIENT_UID, COMPETING_ADV_UID],
      createdAt: awardTime,
      updatedAt: awardTime,
    }
  );
  batch.update(clientDb.collection("case_bids").doc("bid_comp_1"), {
    status: "AWARDED",
    updatedAt: awardTime,
  });
  batch.update(clientDb.collection("case_bids").doc("bid_adv_1"), {
    status: "NOT_SELECTED",
    updatedAt: awardTime,
  });
  batch.update(clientDb.collection("case_requirements").doc("req_001"), {
    status: "AWARDED",
    awardedBidId: "bid_comp_1",
    awardedAdvocateId: COMPETING_ADV_UID,
    linkedEnquiryId: "enq_award_1",
    updatedAt: awardTime,
  });
  await assertSucceeds(batch.commit());

  // Super Admin can moderate a requirement & non-admin cannot delete other's requirement
  await assertSucceeds(
    clientDb.collection("case_requirements").doc("req_002").set({
      ...validReq,
      title: "Tax Appeal Petition — Gujarat High Court",
    })
  );
  await assertFails(advDb.collection("case_requirements").doc("req_002").delete());
  await assertSucceeds(
    adminDb.collection("case_requirements").doc("req_002").update({
      status: "MODERATED_REMOVED",
      moderationReason: "Duplicate listing flagged by Admin review.",
      updatedAt: pastDate(4000),
    })
  );

  // Non-admin Advocate CANNOT submit a new bid onto an AWARDED requirement (req_001)
  await assertFails(
    advDb.collection("case_bids").doc("bid_late_after_award").set({
      ...validBidUnverified,
      requirementId: "req_001",
    })
  );

  // Super Admin backup restore CAN create/restore a bid on an AWARDED requirement
  await assertSucceeds(
    adminDb.collection("case_bids").doc("bid_restored_1").set({
      ...validCompetitorBid,
      requirementId: "req_001",
      status: "AWARDED",
    })
  );

  // Agent can post a Case Market requirement (postedByRole=AGENT, agentId=AGENT_UID), receive bids, shortlist, & award
  const AGENT_UID = "agent_market_01";
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(AGENT_UID).set({
      userId: AGENT_UID,
      displayName: "Karan Legal Desk",
      email: "karan.agent@example.com",
      role: "AGENT",
      accountStatus: "ACTIVE",
      preferredLanguage: "EN",
      agencyName: "Karan Paralegal Services",
      consentAccepted: true,
      createdAt: pastDate(20000),
      updatedAt: pastDate(20000),
    });
  });
  const agentDb = testEnv.authenticatedContext(AGENT_UID).firestore();
  const agentReq = {
    ...validReq,
    clientId: AGENT_UID,
    clientDisplayName: "Karan Legal Desk",
    postedByRole: "AGENT",
    agentId: AGENT_UID,
    agentName: "Karan Paralegal Services",
    title: "Agent Brief: NCLT Insolvency Filing — Ahmedabad",
  };
  await assertSucceeds(agentDb.collection("case_requirements").doc("req_agent_1").set(agentReq));
  await assertSucceeds(
    competitorDb.collection("case_bids").doc("bid_agent_1").set({
      ...validCompetitorBid,
      requirementId: "req_agent_1",
      clientId: AGENT_UID,
    })
  );
  await assertSucceeds(
    agentDb.collection("case_bids").doc("bid_agent_1").update({
      status: "SHORTLISTED",
      updatedAt: pastDate(3000),
    })
  );
});

test("13b. Case Market allows fee snapshot fields on create/update and unverified bid withdrawal decrement", async () => {
  const COMPETING_ADV_UID = "advocate_fee_comp_01";
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("advocates").doc(ADVOCATE_UID).set(
      makeAdvocatePayload(ADVOCATE_UID, { verificationStatus: "VERIFIED" })
    );
    await db.collection("advocates").doc(COMPETING_ADV_UID).set(
      makeAdvocatePayload(COMPETING_ADV_UID, {
        fullName: "Adv. Priya Shah",
        verificationStatus: "PENDING",
      })
    );
    await db.collection("platform_config").doc("compliance").set({
      marketplaceProposalsEnabled: true,
      paymentsModuleEnabled: true,
      paidRankingEnabled: false,
      publicRatingsEnabled: true,
      agentCommissionEnabled: false,
      advocatePhotosPublic: false,
      caseMarketEnabled: true,
      requireVerifiedAdvocateToBid: true,
      sealedBidsEnabled: true,
      revealBidderContactBeforeAward: true,
      maxOpenRequirementsPerClient: 10,
      maxActiveBidsPerAdvocate: 25,
      updatedBy: ADMIN_EMAIL,
      createdAt: pastDate(20000),
      updatedAt: pastDate(20000),
    });
  });

  const clientDb = testEnv.authenticatedContext(CLIENT_UID).firestore();
  const advDb = testEnv.authenticatedContext(ADVOCATE_UID).firestore();
  const unverifiedAdvDb = testEnv.authenticatedContext(COMPETING_ADV_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();

  const now = pastDate(8000);
  const reqWithFee = {
    clientId: CLIENT_UID,
    clientDisplayName: "Aarav Patel",
    postedByRole: "CLIENT",
    title: "Cheque Bounce NI Act Sec 138 — Vadodara",
    practiceArea: "Criminal",
    courtType: "Vadodara District Court",
    description: "Need representation for Sec 138 complaint filing and summons stage.",
    urgency: "STANDARD",
    budgetType: "FIXED",
    budgetMinInr: 12000,
    budgetMaxInr: 12000,
    platformPostingFeeInr: 0,
    city: "Vadodara",
    district: "Vadodara",
    state: "Gujarat",
    latitude: 22.3072,
    longitude: 73.1812,
    sealAllBids: true,
    status: "OPEN",
    bidCount: 0,
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(clientDb.collection("case_requirements").doc("req_fee_1").set(reqWithFee));

  // Reject out-of-range platformPostingFeeInr
  await assertFails(
    clientDb.collection("case_requirements").doc("req_fee_bad").set({
      ...reqWithFee,
      platformPostingFeeInr: 999999,
    })
  );

  const bidWithFee = {
    requirementId: "req_fee_1",
    clientId: CLIENT_UID,
    advocateId: ADVOCATE_UID,
    advocateName: "Adv. Meera Desai",
    advocateEnrollmentNumber: "G/1482/2016",
    advocateRating: 4.9,
    advocateTotalReviews: 18,
    advocateVerified: true,
    advocateChamberAddress: "Chamber 18, District Court Complex, Surat",
    advocateCity: "Surat",
    advocateDistrict: "Surat",
    advocateState: "Gujarat",
    advocateLatitude: 21.1702,
    advocateLongitude: 72.8311,
    advocateContactPhone: "+919876543210",
    advocateContactEmail: "meera@example.com",
    distanceKmSnapshot: 120.5,
    proposedFeeInr: 12000,
    platformBidFeeInr: 0,
    platformFeePercentSnapshot: 5.0,
    estimatedDays: 10,
    proposalSummary: "Statutory notice verification, complaint drafting, and filing.",
    proposedMilestones: [
      {
        orderIndex: 1,
        title: "Filing & Verification",
        scopeDescription: "Draft and file NI Act Sec 138 complaint.",
        amountInr: 12000,
        dueLabel: "10 days",
      },
    ],
    isSealed: true,
    status: "PENDING",
    createdAt: pastDate(6000),
    updatedAt: pastDate(6000),
  };

  // Unverified advocate STILL cannot bid or increment bidCount while toggle is ON
  await assertFails(
    unverifiedAdvDb.collection("case_bids").doc("bid_fee_unver").set({
      ...bidWithFee,
      advocateId: COMPETING_ADV_UID,
      advocateName: "Adv. Priya Shah",
      advocateVerified: false,
    })
  );
  await assertFails(
    unverifiedAdvDb.collection("case_requirements").doc("req_fee_1").update({
      bidCount: 1,
      updatedAt: pastDate(5900),
    })
  );

  // Verified advocate CAN create bid with fee snapshot fields and increment bidCount
  await assertSucceeds(advDb.collection("case_bids").doc("bid_fee_1").set(bidWithFee));
  await assertSucceeds(
    advDb.collection("case_requirements").doc("req_fee_1").update({
      bidCount: 1,
      updatedAt: pastDate(5800),
    })
  );

  // Competing advocate CANNOT read sealed bid
  await assertFails(unverifiedAdvDb.collection("case_bids").doc("bid_fee_1").get());

  // Verified advocate CAN update bid including platformBidFeeInr and platformFeePercentSnapshot
  await assertSucceeds(
    advDb.collection("case_bids").doc("bid_fee_1").update({
      proposedFeeInr: 11500,
      platformBidFeeInr: 100,
      platformFeePercentSnapshot: 7.5,
      updatedAt: pastDate(5000),
    })
  );

  // Reject out-of-range platformFeePercentSnapshot
  await assertFails(
    advDb.collection("case_bids").doc("bid_fee_1").update({
      platformFeePercentSnapshot: 30.0,
      updatedAt: pastDate(4900),
    })
  );

  // Admin changes ADVOCATE_UID to PENDING while requireVerifiedAdvocateToBid remains true
  await assertSucceeds(
    adminDb.collection("advocates").doc(ADVOCATE_UID).update({
      verificationStatus: "PENDING",
      updatedAt: pastDate(4500),
    })
  );

  // Advocate can STILL withdraw their existing bid and decrement bidCount!
  await assertSucceeds(
    advDb.collection("case_bids").doc("bid_fee_1").update({
      status: "WITHDRAWN",
      updatedAt: pastDate(4000),
    })
  );
  await assertSucceeds(
    advDb.collection("case_requirements").doc("req_fee_1").update({
      bidCount: 0,
      updatedAt: pastDate(4000),
    })
  );
});

test("13c. New advocate bid transaction avoids non-existent case_bids get() PERMISSION_DENIED and Admin can save fee config", async () => {
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  const clientDb = testEnv.authenticatedContext(CLIENT_UID).firestore();
  const advDb = testEnv.authenticatedContext(ADVOCATE_UID).firestore();

  const ts = pastDate(9000);
  // 1) Admin can save compliance config including Case Market fee fields
  await assertSucceeds(
    adminDb.collection("platform_config").doc("compliance").set({
      marketplaceProposalsEnabled: true,
      paymentsModuleEnabled: true,
      paidRankingEnabled: false,
      publicRatingsEnabled: true,
      agentCommissionEnabled: true,
      advocatePhotosPublic: true,
      paymentEnvironment: "SANDBOX_TESTING",
      paymentGatewayProvider: "SANDBOX_SIMULATOR",
      requirePaymentPinForAll: false,
      complianceNotice: "BCI Rule 36 notice.",
      caseMarketEnabled: true,
      requireVerifiedAdvocateToBid: true,
      sealedBidsEnabled: true,
      revealBidderContactBeforeAward: false,
      maxOpenRequirementsPerClient: 10,
      maxActiveBidsPerAdvocate: 15,
      caseMarketPostingFeeInr: 0,
      caseMarketBidFeeInr: 0,
      caseMarketSealedBidFeeInr: 0,
      caseMarketPlatformFeePercent: 0.0,
      updatedBy: ADMIN_EMAIL,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    adminDb.collection("platform_config").doc("compliance").update({
      caseMarketBidFeeInr: 25,
      caseMarketPlatformFeePercent: 2.5,
      updatedBy: ADMIN_EMAIL,
      updatedAt: pastDate(8000),
    })
  );

  // 2) Verified advocate profile + open client requirement
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("advocates").doc(ADVOCATE_UID).set(
      makeAdvocatePayload(ADVOCATE_UID, { verificationStatus: "VERIFIED", listedPublicly: true })
    );
  });
  await assertSucceeds(
    clientDb.collection("case_requirements").doc("req_tx_1").set({
      clientId: CLIENT_UID,
      clientDisplayName: "Verified Client",
      postedByRole: "CLIENT",
      title: "kk/987654/2025",
      practiceArea: "Corporate",
      description: "this is client2 testing requirement brief",
      urgency: "URGENT",
      budgetType: "FIXED",
      budgetMinInr: 20000,
      budgetMaxInr: 20000,
      city: "Rajkot",
      district: "Rajkot",
      state: "Gujarat",
      latitude: 22.3039,
      longitude: 70.8022,
      sealAllBids: false,
      status: "OPEN",
      bidCount: 0,
      platformPostingFeeInr: 0,
      createdAt: pastDate(7000),
      updatedAt: pastDate(7000),
    })
  );

  // 3) Reading a non-existent case_bids/{id} MUST fail (sealed-bid isolation preserved!)
  await assertFails(advDb.collection("case_bids").doc("bid_tx_new_001").get());

  // 4) Submitting a new bid via transaction WITHOUT reading the non-existent bidRef MUST succeed
  await assertSucceeds(
    advDb.runTransaction(async (tx) => {
      const reqRef = advDb.collection("case_requirements").doc("req_tx_1");
      const bidRef = advDb.collection("case_bids").doc("bid_tx_new_001");
      const reqSnap = await tx.get(reqRef);
      const count = reqSnap.data().bidCount;
      tx.set(bidRef, {
        requirementId: "req_tx_1",
        clientId: CLIENT_UID,
        advocateId: ADVOCATE_UID,
        advocateName: "Adv. R. Patel",
        advocateEnrollmentNumber: "G/1234/2018",
        advocateRating: 4.8,
        advocateTotalReviews: 10,
        advocateVerified: true,
        advocateChamberAddress: "Court Road, Surat, Gujarat",
        advocateCity: "Surat",
        advocateDistrict: "Surat",
        advocateState: "Gujarat",
        advocateLatitude: 21.1702,
        advocateLongitude: 72.8311,
        distanceKmSnapshot: 244.0,
        proposedFeeInr: 18000,
        estimatedDays: 14,
        proposalSummary: "Complete representation with milestone strategy.",
        proposedMilestones: [
          {
            orderIndex: 1,
            title: "Initial Filing",
            scopeDescription: "Draft and file reply.",
            amountInr: 18000,
            dueLabel: "14 days",
          },
        ],
        isSealed: false,
        status: "PENDING",
        platformBidFeeInr: 25,
        platformFeePercentSnapshot: 2.5,
        createdAt: pastDate(6000),
        updatedAt: pastDate(6000),
      });
      tx.update(reqRef, {
        bidCount: count + 1,
        updatedAt: pastDate(6000),
      });
    })
  );

  // 5) Once created, owner advocate CAN read & update it inside a transaction
  await assertSucceeds(advDb.collection("case_bids").doc("bid_tx_new_001").get());
  await assertSucceeds(
    advDb.runTransaction(async (tx) => {
      const reqRef = advDb.collection("case_requirements").doc("req_tx_1");
      const bidRef = advDb.collection("case_bids").doc("bid_tx_new_001");
      await tx.get(reqRef);
      const bidSnap = await tx.get(bidRef);
      if (bidSnap.exists) {
        tx.update(bidRef, {
          proposedFeeInr: 17500,
          updatedAt: pastDate(5000),
        });
      }
    })
  );
});

test("13d. Freelancer-parity bid lifecycle: edit, preserve shortlist, withdraw, re-bid, decline, reopen, and strict post-award lock", async () => {
  const clientDb = testEnv.authenticatedContext(CLIENT_UID).firestore();
  const advDb = testEnv.authenticatedContext(ADVOCATE_UID).firestore();
  const compDb = testEnv.authenticatedContext(OTHER_UID).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("advocates").doc(ADVOCATE_UID).set(
      makeAdvocatePayload(ADVOCATE_UID, { verificationStatus: "VERIFIED", listedPublicly: true })
    );
    await db.collection("advocates").doc(OTHER_UID).set(
      makeAdvocatePayload(OTHER_UID, { verificationStatus: "VERIFIED", listedPublicly: true })
    );
  });

  const ts = pastDate(9000);
  await assertSucceeds(
    clientDb.collection("case_requirements").doc("req_lc_1").set({
      clientId: CLIENT_UID,
      clientDisplayName: "Client Owner",
      postedByRole: "CLIENT",
      title: "Property Title Dispute Brief",
      practiceArea: "Property",
      description: "Need detailed title search and injunction filing.",
      urgency: "STANDARD",
      budgetType: "RANGE",
      budgetMinInr: 15000,
      budgetMaxInr: 30000,
      city: "Surat",
      district: "Surat",
      state: "Gujarat",
      latitude: 21.1702,
      longitude: 72.8311,
      sealAllBids: false,
      status: "OPEN",
      bidCount: 0,
      platformPostingFeeInr: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Close & Reopen CLOSED -> OPEN, Cancel & Reopen CANCELLED -> OPEN
  await assertSucceeds(
    clientDb.collection("case_requirements").doc("req_lc_1").update({ status: "CLOSED", updatedAt: pastDate(8500) })
  );
  await assertSucceeds(
    clientDb.collection("case_requirements").doc("req_lc_1").update({ status: "OPEN", updatedAt: pastDate(8400) })
  );
  await assertSucceeds(
    clientDb.collection("case_requirements").doc("req_lc_1").update({ status: "CANCELLED", updatedAt: pastDate(8300) })
  );
  await assertSucceeds(
    clientDb.collection("case_requirements").doc("req_lc_1").update({ status: "OPEN", updatedAt: pastDate(8200) })
  );

  const makeBid = (advUid, fee) => ({
    requirementId: "req_lc_1",
    clientId: CLIENT_UID,
    advocateId: advUid,
    advocateName: "Adv. Lifecycle",
    advocateEnrollmentNumber: "G/2222/2019",
    advocateRating: 4.9,
    advocateTotalReviews: 6,
    advocateVerified: true,
    advocateChamberAddress: "District Court, Surat, Gujarat",
    advocateCity: "Surat",
    advocateDistrict: "Surat",
    advocateState: "Gujarat",
    advocateLatitude: 21.1702,
    advocateLongitude: 72.8311,
    distanceKmSnapshot: 1.5,
    proposedFeeInr: fee,
    estimatedDays: 10,
    proposalSummary: "Structured title verification and filing plan.",
    proposedMilestones: [
      { orderIndex: 1, title: "Title Search", scopeDescription: "Verify 30 years records.", amountInr: fee, dueLabel: "10 days" },
    ],
    isSealed: false,
    status: "PENDING",
    platformBidFeeInr: 0,
    platformFeePercentSnapshot: 0.0,
    createdAt: pastDate(8000),
    updatedAt: pastDate(8000),
  });

  // Two advocates bid (in the app, the bidding Advocate updates bidCount atomically)
  await assertSucceeds(advDb.collection("case_bids").doc("bid_lc_a").set(makeBid(ADVOCATE_UID, 20000)));
  await assertSucceeds(advDb.collection("case_requirements").doc("req_lc_1").update({ bidCount: 1, updatedAt: pastDate(7900) }));
  await assertSucceeds(compDb.collection("case_bids").doc("bid_lc_b").set(makeBid(OTHER_UID, 24000)));
  await assertSucceeds(compDb.collection("case_requirements").doc("req_lc_1").update({ bidCount: 2, updatedAt: pastDate(7800) }));

  // Advocate edits PENDING bid while OPEN
  await assertSucceeds(
    advDb.collection("case_bids").doc("bid_lc_a").update({ proposedFeeInr: 18500, estimatedDays: 8, updatedAt: pastDate(7700) })
  );

  // Client shortlists; Advocate edits while preserving SHORTLISTED
  await assertSucceeds(
    clientDb.collection("case_bids").doc("bid_lc_a").update({ status: "SHORTLISTED", clientNote: "Strong experience", updatedAt: pastDate(7600) })
  );
  await assertSucceeds(
    advDb.collection("case_bids").doc("bid_lc_a").update({ proposedFeeInr: 18000, status: "SHORTLISTED", updatedAt: pastDate(7500) })
  );

  // Advocate withdraws while OPEN (decrements bidCount) then re-bids (increments bidCount)
  await assertSucceeds(
    advDb.collection("case_bids").doc("bid_lc_a").update({ status: "WITHDRAWN", updatedAt: pastDate(7400) })
  );
  await assertSucceeds(
    advDb.collection("case_requirements").doc("req_lc_1").update({ bidCount: 1, updatedAt: pastDate(7400) })
  );
  await assertSucceeds(
    advDb.collection("case_bids").doc("bid_lc_a").update({ status: "PENDING", proposedFeeInr: 19000, updatedAt: pastDate(7300) })
  );
  await assertSucceeds(
    advDb.collection("case_requirements").doc("req_lc_1").update({ bidCount: 2, updatedAt: pastDate(7300) })
  );

  // Client declines competitor bid with note while requirement remains OPEN
  await assertSucceeds(
    clientDb.collection("case_bids").doc("bid_lc_b").update({ status: "NOT_SELECTED", clientNote: "Fee above budget", updatedAt: pastDate(7200) })
  );
  // Declined advocate CANNOT edit their declined bid
  await assertFails(
    compDb.collection("case_bids").doc("bid_lc_b").update({ proposedFeeInr: 16000, status: "PENDING", updatedAt: pastDate(7100) })
  );

  // Award bid_lc_a & mark requirement AWARDED
  await assertSucceeds(
    clientDb.collection("case_bids").doc("bid_lc_a").update({ status: "AWARDED", updatedAt: pastDate(7000) })
  );
  await assertSucceeds(
    clientDb.collection("case_requirements").doc("req_lc_1").update({
      status: "AWARDED",
      awardedBidId: "bid_lc_a",
      awardedAdvocateId: ADVOCATE_UID,
      updatedAt: pastDate(7000),
    })
  );

  // Post-award strict lock: Advocate CANNOT edit or withdraw, Client CANNOT reopen AWARDED brief
  await assertFails(
    advDb.collection("case_bids").doc("bid_lc_a").update({ status: "WITHDRAWN", updatedAt: pastDate(6900) })
  );
  await assertFails(
    advDb.collection("case_bids").doc("bid_lc_a").update({ proposedFeeInr: 25000, updatedAt: pastDate(6900) })
  );
  await assertFails(
    clientDb.collection("case_requirements").doc("req_lc_1").update({ status: "OPEN", updatedAt: pastDate(6900) })
  );
});

// ==================== 13. ADMIN PROFILE, VERIFIED EMAIL SYNC, ADMIN INVITES & PRE-REGISTERED USERS ====================

test("Admin profile editing, verified email sync, invite claiming, pre-registered onboarding, and primary admin protections", async () => {
  const CO_ADMIN_UID = "co_admin_01";
  const CO_ADMIN_EMAIL = "co.admin@example.com";
  const PRE_USER_UID = "pre_user_01";
  const PRE_USER_EMAIL = "pre.adv@example.com";

  const primaryAdminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  const coAdminUnverifiedDb = testEnv
    .authenticatedContext(CO_ADMIN_UID, { email: CO_ADMIN_EMAIL, email_verified: false })
    .firestore();
  const coAdminVerifiedDb = testEnv
    .authenticatedContext(CO_ADMIN_UID, { email: CO_ADMIN_EMAIL, email_verified: true })
    .firestore();
  const preUserVerifiedDb = testEnv
    .authenticatedContext(PRE_USER_UID, { email: PRE_USER_EMAIL, email_verified: true })
    .firestore();
  const outsiderDb = testEnv
    .authenticatedContext(OTHER_UID, { email: "outsider@example.com", email_verified: true })
    .firestore();

  const now = pastDate(8000);

  // 1) Primary Admin seeds own /admins doc & /users doc and updates profile fields
  await assertSucceeds(
    primaryAdminDb.collection("admins").doc(ADMIN_UID).set({
      userId: ADMIN_UID,
      email: ADMIN_EMAIL,
      displayName: "Primary Legal Admin",
      designation: "Primary Super Administrator",
      isPrimary: true,
      city: "Surat",
      district: "Surat",
      state: "Gujarat",
      grantedBy: ADMIN_EMAIL,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    primaryAdminDb.collection("users").doc(ADMIN_UID).set(
      makeUserPayload(ADMIN_UID, "ADMIN", { email: ADMIN_EMAIL, displayName: "Primary Legal Admin" })
    )
  );
  await assertSucceeds(
    primaryAdminDb.collection("admins").doc(ADMIN_UID).update({
      displayName: "Dr. Primary Super Admin",
      phone: "+919825000001",
      bio: "Governing Bar compliance and Escrow arbitration.",
      alertEmail: "alerts@example.com",
      updatedAt: pastDate(7000),
    })
  );

  // 2) Non-admin CANNOT forge /admins doc directly or escalate role
  await assertFails(
    outsiderDb.collection("admins").doc(OTHER_UID).set({
      userId: OTHER_UID,
      email: "outsider@example.com",
      displayName: "Spoof Admin",
      designation: "Admin",
      isPrimary: false,
      grantedBy: "self",
      createdAt: now,
      updatedAt: now,
    })
  );

  // 3) Admin creates an invite for CO_ADMIN_EMAIL + a pre-registration for PRE_USER_EMAIL
  await assertFails(
    outsiderDb.collection("admin_invites").doc("inv_bad").set({
      email: CO_ADMIN_EMAIL,
      displayName: "Fake",
      designation: "Admin",
      onboardingMode: "GOOGLE_PRE_REG",
      status: "PENDING",
      grantedByUid: OTHER_UID,
      grantedByEmail: "outsider@example.com",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    primaryAdminDb.collection("admin_invites").doc("inv_co_01").set({
      email: CO_ADMIN_EMAIL,
      displayName: "Riya Mehta",
      designation: "Compliance Co-Admin",
      onboardingMode: "GOOGLE_PRE_REG",
      status: "PENDING",
      grantedByUid: ADMIN_UID,
      grantedByEmail: ADMIN_EMAIL,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    primaryAdminDb.collection("pre_registered_users").doc("pre_01").set({
      email: PRE_USER_EMAIL,
      displayName: "Adv. Harsh Joshi",
      phone: "+919879111222",
      role: "ADVOCATE",
      accountStatus: "ACTIVE",
      preferredLanguage: "GU",
      city: "Ahmedabad",
      district: "Ahmedabad",
      state: "Gujarat",
      onboardingMode: "GOOGLE_PRE_REG",
      status: "PENDING",
      createdByUid: ADMIN_UID,
      createdByEmail: ADMIN_EMAIL,
      createdAt: now,
      updatedAt: now,
    })
  );

  // 4) Outsider & unverified co-admin CANNOT read or claim invite/pre-registration
  await assertFails(outsiderDb.collection("admin_invites").doc("inv_co_01").get());
  await assertFails(outsiderDb.collection("pre_registered_users").doc("pre_01").get());
  await assertFails(
    coAdminUnverifiedDb.collection("admin_invites").where("email", "==", CO_ADMIN_EMAIL).where("status", "==", "PENDING").get()
  );
  await assertFails(
    coAdminUnverifiedDb.collection("admins").doc(CO_ADMIN_UID).set({
      userId: CO_ADMIN_UID,
      email: CO_ADMIN_EMAIL,
      displayName: "Riya Mehta",
      designation: "Compliance Co-Admin",
      isPrimary: false,
      inviteId: "inv_co_01",
      grantedBy: ADMIN_EMAIL,
      createdAt: now,
      updatedAt: now,
    })
  );

  // 5) Verified invited Co-Admin CAN read invite, claim /admins/{uid} with inviteId, and mark invite CLAIMED
  await assertSucceeds(
    coAdminVerifiedDb.collection("admin_invites").where("email", "==", CO_ADMIN_EMAIL).where("status", "==", "PENDING").get()
  );
  await assertSucceeds(
    coAdminVerifiedDb.collection("admins").doc(CO_ADMIN_UID).set({
      userId: CO_ADMIN_UID,
      email: CO_ADMIN_EMAIL,
      displayName: "Riya Mehta",
      designation: "Compliance Co-Admin",
      isPrimary: false,
      inviteId: "inv_co_01",
      grantedBy: ADMIN_EMAIL,
      createdAt: pastDate(6000),
      updatedAt: pastDate(6000),
    })
  );
  await assertSucceeds(
    coAdminVerifiedDb.collection("admin_invites").doc("inv_co_01").update({
      status: "CLAIMED",
      claimedUid: CO_ADMIN_UID,
      claimedAt: pastDate(5500),
      updatedAt: pastDate(5500),
    })
  );
  // Co-Admin now passes isAdmin() checks (can read audit_logs / users)
  await assertSucceeds(coAdminVerifiedDb.collection("users").get());

  // 6) Verified Pre-Registered user CAN read/claim pre_registered_users doc & create profile, but CANNOT self-assign ADMIN
  await assertSucceeds(
    preUserVerifiedDb.collection("pre_registered_users").where("email", "==", PRE_USER_EMAIL).where("status", "==", "PENDING").get()
  );
  await assertSucceeds(
    preUserVerifiedDb.collection("users").doc(PRE_USER_UID).set(
      makeUserPayload(PRE_USER_UID, "ADVOCATE", { email: PRE_USER_EMAIL, displayName: "Adv. Harsh Joshi" })
    )
  );
  await assertSucceeds(
    preUserVerifiedDb.collection("pre_registered_users").doc("pre_01").update({
      status: "CLAIMED",
      claimedUid: PRE_USER_UID,
      claimedAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );
  // Verified Email Sync test: pre-user with newly verified token email can sync their /users email
  const preUserUpdatedTokenDb = testEnv
    .authenticatedContext(PRE_USER_UID, { email: "harsh.updated@example.com", email_verified: true })
    .firestore();
  await assertSucceeds(
    preUserUpdatedTokenDb.collection("users").doc(PRE_USER_UID).update({
      email: "harsh.updated@example.com",
      updatedAt: pastDate(4500),
    })
  );
  // Cannot sync to an arbitrary email not matching verified Auth token
  await assertFails(
    preUserUpdatedTokenDb.collection("users").doc(PRE_USER_UID).update({
      email: "someone.else@example.com",
      updatedAt: pastDate(4400),
    })
  );

  // 7) Primary Admin protection & Co-Admin revocation
  // Co-Admin CANNOT delete self or Primary Admin
  await assertFails(coAdminVerifiedDb.collection("admins").doc(CO_ADMIN_UID).delete());
  await assertFails(coAdminVerifiedDb.collection("admins").doc(ADMIN_UID).delete());
  await assertFails(primaryAdminDb.collection("admins").doc(ADMIN_UID).delete());
  await assertFails(
    coAdminVerifiedDb.collection("users").doc(ADMIN_UID).update({
      accountStatus: "SUSPENDED",
      updatedAt: pastDate(4000),
    })
  );
  await assertFails(
    coAdminVerifiedDb.collection("users").doc(ADMIN_UID).update({
      role: "CLIENT",
      updatedAt: pastDate(4000),
    })
  );
  // Primary Admin CAN revoke Co-Admin
  await assertSucceeds(primaryAdminDb.collection("admins").doc(CO_ADMIN_UID).delete());
});

test("Private Advocate Case Diary: strict owner isolation & validation + synced enquiry nextHearingDate", async () => {
  const advDb = testEnv.authenticatedContext(ADVOCATE_UID).firestore();
  const otherAdvDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const clientDb = testEnv.authenticatedContext(CLIENT_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = pastDate(3000);

  const validDiary = {
    advocateId: ADVOCATE_UID,
    sourceType: "EXTERNAL",
    caseTitle: "Patel v. State of Gujarat",
    petitioner: "R. Patel",
    respondent: "State of Gujarat",
    cnrNumber: "GJHC240012342025",
    practiceArea: "Criminal Misc. Application (Cr.MA)",
    state: "Gujarat",
    district: "Ahmedabad",
    courtComplex: "Gujarat High Court",
    courtHall: "3",
    itemNumber: "14",
    pilMatter: false,
    caseStatus: "PENDING",
    caseStage: "Admission / Filing Scrutiny",
    nextHearingDate: "2026-12-22",
    orderLinks: [{ title: "Interim Order", orderDate: "2026-12-10", url: "https://services.ecourts.gov.in/" }],
    privateNotes: "Verify affidavit copy",
    hearingHistory: [{ hearingDate: "2026-12-10", businessOnDate: "Notice issued", stage: "Notice / Summons", nextDateSet: "2026-12-22" }],
    createdAt: now,
    updatedAt: now,
  };

  // Owner can create, get, list, update
  await assertSucceeds(advDb.collection("case_diary").doc("diary_001").set(validDiary));
  await assertSucceeds(advDb.collection("case_diary").doc("diary_001").get());
  await assertSucceeds(advDb.collection("case_diary").where("advocateId", "==", ADVOCATE_UID).get());
  await assertSucceeds(
    advDb.collection("case_diary").doc("diary_001").update({
      nextHearingDate: "2026-12-29",
      itemNumber: "21",
      updatedAt: pastDate(1000),
    })
  );

  // Unauthenticated, client, and other advocate CANNOT read/write/delete
  await assertFails(unauthDb.collection("case_diary").doc("diary_001").get());
  await assertFails(clientDb.collection("case_diary").doc("diary_001").get());
  await assertFails(otherAdvDb.collection("case_diary").doc("diary_001").get());
  await assertFails(otherAdvDb.collection("case_diary").doc("diary_001").update({ nextHearingDate: "2027-01-01", updatedAt: pastDate(500) }));
  await assertFails(otherAdvDb.collection("case_diary").doc("diary_001").delete());
  await assertFails(otherAdvDb.collection("case_diary").doc("diary_forged").set({ ...validDiary, advocateId: ADVOCATE_UID }));

  // Reject invalid status
  await assertFails(advDb.collection("case_diary").doc("diary_bad").set({ ...validDiary, caseStatus: "INVALID_STATUS" }));

  // Reject unknown field injection
  await assertFails(advDb.collection("case_diary").doc("diary_extra").set({ ...validDiary, rogueField: "hack" }));

  // Synced nextHearingDate on enquiries: advocate can update on open matter, client CANNOT spoof
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("enquiries").doc("enq_sync_001").set(makeEnquiryPayload({ status: "CONFIRMED" }));
  });
  await assertSucceeds(
    advDb.collection("enquiries").doc("enq_sync_001").update({
      nextHearingDate: "2026-12-29",
      nextHearingStage: "Arguments",
      nextHearingItemNo: "21",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    clientDb.collection("enquiries").doc("enq_sync_001").update({
      nextHearingDate: "2027-05-01",
      updatedAt: pastDate(500),
    })
  );

  // Owner can delete own diary record
  await assertSucceeds(advDb.collection("case_diary").doc("diary_001").delete());
});

test("Deep Payment Security Audit: blocks GST math tampering, forged Razorpay proofs, invoice inflation+PAID, refund rollback, payout badge takeover, non-sandbox withdrawals, SSRF worker URL, and dispute split spoofing", async () => {
  const clientDb = testEnv.authenticatedContext(CLIENT_UID).firestore();
  const advDb = testEnv.authenticatedContext(ADVOCATE_UID).firestore();
  const agentDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: "marutinandancheritabletrustb@gmail.com", email_verified: true }).firestore();
  const now = pastDate(5000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("enquiries").doc("enq_sec_pay").set(makeEnquiryPayload({ status: "CONFIRMED" }));
    await db.collection("enquiries").doc("enq_sec_pay").collection("milestones").doc("ms_sec_1").set({
      enquiryId: "enq_sec_pay",
      clientId: CLIENT_UID,
      advocateId: ADVOCATE_UID,
      orderIndex: 1,
      title: "Drafting Petition",
      scopeDescription: "Draft and review civil petition",
      amountInr: 10000,
      status: "PROPOSED",
      revisionsUsed: 0,
      maxRevisions: 2,
      participantUids: [CLIENT_UID, ADVOCATE_UID],
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("enquiries").doc("enq_sec_pay").collection("milestones").doc("ms_sec_funded").set({
      enquiryId: "enq_sec_pay",
      clientId: CLIENT_UID,
      advocateId: ADVOCATE_UID,
      orderIndex: 2,
      title: "Already Funded Stage",
      scopeDescription: "Already funded milestone stage",
      amountInr: 5000,
      status: "ESCROW_FUNDED",
      revisionsUsed: 0,
      maxRevisions: 2,
      participantUids: [CLIENT_UID, ADVOCATE_UID],
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("payout_methods").doc("pm_sec_verified").set({
      advocateId: ADVOCATE_UID,
      methodType: "BANK_ACCOUNT",
      accountHolderName: "Adv. Meera Desai",
      bankName: "State Bank of India",
      accountNumberMasked: "XXXX-XXXX-1234",
      accountNumberLast4: "1234",
      ifscCode: "SBIN0001234",
      accountType: "SAVINGS",
      defaultMethod: true,
      verifiedByAdmin: true,
      createdAt: now,
      updatedAt: now,
    });
  });

  const baseInv = {
    enquiryId: "enq_sec_pay",
    clientId: CLIENT_UID,
    clientName: "Aarav Patel",
    advocateId: ADVOCATE_UID,
    advocateName: "Adv. Meera Desai",
    invoiceNumber: "INV-SEC-001",
    amountInr: 11800,
    baseAmountInr: 10000,
    gstRatePercent: 18,
    gstAmountInr: 1800,
    totalAmountInr: 11800,
    refundedAmountInr: 0,
    direction: "CLIENT_TO_ADVOCATE",
    description: "Drafting Petition Fee",
    status: "PENDING",
    sandboxMode: true,
    lastActorUid: ADVOCATE_UID,
    participantUids: [CLIENT_UID, ADVOCATE_UID],
    createdAt: now,
    updatedAt: now,
  };

  // 1. GST math tampering blocked (18% rate with ₹0 GST)
  await assertFails(
    advDb.collection("payments").doc("pay_sec_bad_gst").set({
      ...baseInv,
      gstAmountInr: 0,
      totalAmountInr: 10000,
      amountInr: 10000,
    })
  );
  // Spoofed lastActorUid blocked
  await assertFails(
    advDb.collection("payments").doc("pay_sec_spoof_actor").set({
      ...baseInv,
      lastActorUid: CLIENT_UID,
    })
  );
  // Valid invoice SUCCEEDS
  await assertSucceeds(advDb.collection("payments").doc("pay_sec_1").set(baseInv));

  // 2. Advocate CANNOT inflate amount AND mark PAID in the same write
  await assertFails(
    advDb.collection("payments").doc("pay_sec_1").update({
      amountInr: 23600,
      baseAmountInr: 20000,
      gstAmountInr: 3600,
      totalAmountInr: 23600,
      status: "PAID",
      lastActorUid: ADVOCATE_UID,
      updatedAt: pastDate(3000),
    })
  );

  // 3. Client CANNOT fund already-funded milestone or spoof Razorpay live proof
  await assertFails(
    clientDb.collection("payments").doc("pay_sec_ms_reuse").set({
      ...baseInv,
      status: "ESCROW_FUNDED",
      milestoneId: "ms_sec_funded",
      baseAmountInr: 5000,
      gstRatePercent: 0,
      gstAmountInr: 0,
      totalAmountInr: 5000,
      amountInr: 5000,
      lastActorUid: CLIENT_UID,
    })
  );
  await assertFails(
    clientDb.collection("payments").doc("pay_sec_1").update({
      status: "ESCROW_FUNDED",
      gatewayProvider: "RAZORPAY",
      sandboxMode: false,
      gatewayOrderId: "order_FAKE123",
      gatewayTransactionId: "pay_FAKE123",
      gatewaySignature: "not-a-valid-hex-sig",
      lastActorUid: CLIENT_UID,
      updatedAt: pastDate(2000),
    })
  );
  // Valid Razorpay test proof (order_ / pay_ / 64-hex) SUCCEEDS
  await assertSucceeds(
    clientDb.collection("payments").doc("pay_sec_1").update({
      status: "ESCROW_FUNDED",
      gatewayProvider: "RAZORPAY",
      sandboxMode: true,
      gatewayOrderId: "order_TestValid12345",
      gatewayTransactionId: "pay_TestValid67890",
      gatewaySignature: "a".repeat(64),
      escrowFundedAt: pastDate(2000),
      lastActorUid: CLIENT_UID,
      updatedAt: pastDate(2000),
    })
  );

  // 4. Agent (non-participant) CANNOT mutate or read payment
  await assertFails(agentDb.collection("payments").doc("pay_sec_1").get());
  await assertFails(
    agentDb.collection("payments").doc("pay_sec_1").update({
      status: "RELEASED",
      lastActorUid: OTHER_UID,
      updatedAt: pastDate(1500),
    })
  );

  // 5. Refund parity & monotonic increase checks
  // Full amount marked PARTIALLY_REFUNDED DENIED
  await assertFails(
    advDb.collection("payments").doc("pay_sec_1").update({
      status: "PARTIALLY_REFUNDED",
      refundedAmountInr: 11800,
      refundReason: "Full refund wrong status",
      lastActorUid: ADVOCATE_UID,
      updatedAt: pastDate(1400),
    })
  );
  // Partial refund marked REFUNDED DENIED
  await assertFails(
    advDb.collection("payments").doc("pay_sec_1").update({
      status: "REFUNDED",
      refundedAmountInr: 5000,
      refundReason: "Partial refund wrong status",
      lastActorUid: ADVOCATE_UID,
      updatedAt: pastDate(1400),
    })
  );
  // Valid partial refund SUCCEEDS
  await assertSucceeds(
    advDb.collection("payments").doc("pay_sec_1").update({
      status: "PARTIALLY_REFUNDED",
      direction: "ADVOCATE_TO_CLIENT",
      refundedAmountInr: 5000,
      refundReason: "Agreed partial adjustment",
      creditNoteNumber: "CN-123456",
      lastActorUid: ADVOCATE_UID,
      updatedAt: pastDate(1300),
    })
  );
  // Refund rollback (5000 -> 3000) DENIED
  await assertFails(
    advDb.collection("payments").doc("pay_sec_1").update({
      status: "PARTIALLY_REFUNDED",
      refundedAmountInr: 3000,
      refundReason: "Attempting rollback",
      lastActorUid: ADVOCATE_UID,
      updatedAt: pastDate(1200),
    })
  );

  // 6. Payout method verified-badge takeover BLOCKED
  await assertFails(
    advDb.collection("payout_methods").doc("pm_sec_verified").update({
      ifscCode: "HDFC0009999",
      accountNumberLast4: "9999",
      accountNumberMasked: "XXXX-XXXX-9999",
      verifiedByAdmin: true,
      updatedAt: pastDate(1000),
    })
  );
  // Toggling defaultMethod keeps verifiedByAdmin=true
  await assertSucceeds(
    advDb.collection("payout_methods").doc("pm_sec_verified").update({
      defaultMethod: false,
      updatedAt: pastDate(900),
    })
  );
  // Editing bank details WITH verifiedByAdmin=false SUCCEEDS (re-triggers Admin review)
  await assertSucceeds(
    advDb.collection("payout_methods").doc("pm_sec_verified").update({
      ifscCode: "HDFC0009999",
      accountNumberLast4: "9999",
      accountNumberMasked: "XXXX-XXXX-9999",
      verifiedByAdmin: false,
      updatedAt: pastDate(800),
    })
  );

  // 7. Invalid IFSC and non-sandbox withdrawal creation BLOCKED
  await assertFails(
    advDb.collection("payout_methods").doc("pm_sec_bad_ifsc").set({
      advocateId: ADVOCATE_UID,
      methodType: "BANK_ACCOUNT",
      accountHolderName: "Adv. Meera Desai",
      bankName: "Fake Bank",
      accountNumberMasked: "XXXX-XXXX-1111",
      accountNumberLast4: "1111",
      ifscCode: "BAD12345678",
      defaultMethod: false,
      verifiedByAdmin: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    advDb.collection("withdrawals").doc("wdr_sec_live").set({
      advocateId: ADVOCATE_UID,
      advocateName: "Adv. Meera Desai",
      payoutMethodId: "pm_sec_verified",
      methodType: "BANK_ACCOUNT",
      destinationLabel: "SBI •••• 9999",
      accountHolderName: "Adv. Meera Desai",
      ifscCode: "HDFC0009999",
      amountInr: 1000,
      platformFeeInr: 0,
      netPayoutInr: 1000,
      status: "REQUESTED",
      sandboxMode: false,
      lastActorUid: ADVOCATE_UID,
      requestedAt: now,
      updatedAt: now,
    })
  );

  // 8. Admin SSRF razorpayWorkerUrl BLOCKED, valid HTTPS Worker domain SUCCEEDS
  await assertFails(
    adminDb.collection("platform_config").doc("compliance").set({
      marketplaceProposalsEnabled: true,
      paymentsModuleEnabled: true,
      paidRankingEnabled: false,
      publicRatingsEnabled: true,
      agentCommissionEnabled: false,
      advocatePhotosPublic: true,
      paymentGatewayProvider: "RAZORPAY",
      razorpayWorkerUrl: "https://127.0.0.1:8080/internal",
      updatedBy: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    adminDb.collection("platform_config").doc("compliance").set({
      marketplaceProposalsEnabled: true,
      paymentsModuleEnabled: true,
      paidRankingEnabled: false,
      publicRatingsEnabled: true,
      agentCommissionEnabled: false,
      advocatePhotosPublic: true,
      paymentGatewayProvider: "RAZORPAY",
      razorpayWorkerUrl: "https://hire-advocate-razorpay.rinammakwana.workers.dev",
      updatedBy: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // 9. Dispute immutable field & mutual split tamper BLOCKED
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("disputes").doc("dsp_sec_1").set({
      caseNumber: "DSP-2026-SEC1",
      paymentId: "pay_sec_1",
      enquiryId: "enq_sec_pay",
      matterTitle: "Bail Drafting Dispute",
      clientId: CLIENT_UID,
      advocateId: ADVOCATE_UID,
      participantUids: [CLIENT_UID, ADVOCATE_UID],
      filedByUid: CLIENT_UID,
      filedByRole: "CLIENT",
      reasonCategory: "FEE_BILLING_MISMATCH",
      issueSummary: "Disputing milestone drafting deliverables for review.",
      stage: "STAGE_2_NEGOTIATION",
      disputedTotalInr: 11800,
      proposedClientRefundInr: 4000,
      proposedAdvocateReleaseInr: 7800,
      lastOfferByUid: ADVOCATE_UID,
      arbitrationFeeInr: 0,
      evidenceLocked: false,
      chargebackHold: false,
      privilegeRedactionConfirmed: true,
      statutoryRightsPreserved: true,
      sandboxMode: true,
      createdAt: now,
      updatedAt: now,
    });
  });
  await assertFails(
    clientDb.collection("disputes").doc("dsp_sec_1").update({
      stage: "RESOLVED_MUTUAL",
      finalClientRefundInr: 10000,
      finalAdvocateReleaseInr: 1800,
      updatedAt: pastDate(500),
    })
  );
  await assertSucceeds(
    clientDb.collection("disputes").doc("dsp_sec_1").update({
      stage: "RESOLVED_MUTUAL",
      finalClientRefundInr: 4000,
      finalAdvocateReleaseInr: 7800,
      updatedAt: pastDate(400),
    })
  );
});

// ==================== 23. CROSS-ROLE BANK & UPI VAULT + ADMIN VERIFICATION ====================

test("Cross-role Bank/UPI vault supports Client, Agent, Advocate CRUD, blocks self-verification & ownerRole tampering, resets verification on edit, and enforces Admin parity", async () => {
  const clientDb = testEnv.authenticatedContext(CLIENT_UID).firestore();
  const agentDb = testEnv.authenticatedContext("agent_vault_uid").firestore();
  const advDb = testEnv.authenticatedContext(ADVOCATE_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();

  const now = pastDate(5000);
  const fpA = "1".repeat(64);
  const fpB = "2".repeat(64);
  const seal1 = "a".repeat(64);
  const seal2 = "b".repeat(64);
  const seal3 = "c".repeat(64);
  const seal4 = "d".repeat(64);

  // 1. Client creates UPI method (PENDING, sealed) -> SUCCEEDS
  await assertSucceeds(
    clientDb.collection("payout_methods").doc("pm_cli_upi_1").set({
      advocateId: CLIENT_UID,
      ownerRole: "CLIENT",
      ownerName: "Aarav Patel",
      methodType: "UPI",
      accountHolderName: "Aarav Patel",
      upiId: "aarav.patel@okicici",
      defaultMethod: true,
      verifiedByAdmin: false,
      verificationStatus: "PENDING",
      accountFingerprint: fpA,
      securitySeal: seal1,
      lastActorUid: CLIENT_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // 2. Agent creates Bank method (masked + IFSC + PENDING + sealed) -> SUCCEEDS
  await assertSucceeds(
    agentDb.collection("payout_methods").doc("pm_agt_bank_1").set({
      advocateId: "agent_vault_uid",
      ownerRole: "AGENT",
      ownerName: "Kiran Legal Agency",
      methodType: "BANK_ACCOUNT",
      accountHolderName: "Kiran Legal Agency",
      bankName: "HDFC Bank",
      accountNumberMasked: "XXXX-XXXX-4321",
      accountNumberLast4: "4321",
      ifscCode: "HDFC0001234",
      accountType: "CURRENT",
      defaultMethod: true,
      verifiedByAdmin: false,
      verificationStatus: "PENDING",
      accountFingerprint: fpB,
      securitySeal: seal2,
      lastActorUid: "agent_vault_uid",
      createdAt: now,
      updatedAt: now,
    })
  );

  // 3. Advocate creates UPI method -> SUCCEEDS
  await assertSucceeds(
    advDb.collection("payout_methods").doc("pm_adv_upi_1").set({
      advocateId: ADVOCATE_UID,
      ownerRole: "ADVOCATE",
      ownerName: "Adv. Meera Desai",
      methodType: "UPI",
      accountHolderName: "Meera Desai",
      upiId: "meera.adv@oksbi",
      defaultMethod: true,
      verifiedByAdmin: false,
      verificationStatus: "PENDING",
      accountFingerprint: "3".repeat(64),
      securitySeal: seal3,
      lastActorUid: ADVOCATE_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // 4. Self-verification on create (verifiedByAdmin=true OR verificationStatus="VERIFIED") -> BLOCKED
  await assertFails(
    clientDb.collection("payout_methods").doc("pm_cli_fake_ver").set({
      advocateId: CLIENT_UID,
      ownerRole: "CLIENT",
      ownerName: "Aarav Patel",
      methodType: "UPI",
      accountHolderName: "Aarav Patel",
      upiId: "fake@okicici",
      defaultMethod: false,
      verifiedByAdmin: true,
      verificationStatus: "VERIFIED",
      accountFingerprint: fpA,
      securitySeal: seal1,
      lastActorUid: CLIENT_UID,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    clientDb.collection("payout_methods").doc("pm_cli_fake_ver2").set({
      advocateId: CLIENT_UID,
      ownerRole: "CLIENT",
      ownerName: "Aarav Patel",
      methodType: "UPI",
      accountHolderName: "Aarav Patel",
      upiId: "fake2@okicici",
      defaultMethod: false,
      verifiedByAdmin: false,
      verificationStatus: "VERIFIED",
      accountFingerprint: fpA,
      securitySeal: seal1,
      lastActorUid: CLIENT_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // 5. Cross-user read / update / delete -> BLOCKED
  await assertFails(otherDb.collection("payout_methods").doc("pm_cli_upi_1").get());
  await assertFails(
    otherDb.collection("payout_methods").doc("pm_cli_upi_1").update({
      defaultMethod: false,
      updatedAt: pastDate(4000),
    })
  );
  await assertFails(otherDb.collection("payout_methods").doc("pm_cli_upi_1").delete());

  // 6. Admin parity check: VERIFIED with verifiedByAdmin=false -> BLOCKED
  await assertFails(
    adminDb.collection("payout_methods").doc("pm_cli_upi_1").update({
      verifiedByAdmin: false,
      verificationStatus: "VERIFIED",
      verifiedAt: pastDate(3500),
      verifiedByUid: ADMIN_UID,
      verifiedByName: "Super Admin",
      securitySeal: seal4,
      lastActorUid: ADMIN_UID,
      updatedAt: pastDate(3500),
    })
  );

  // 7. Admin Verify Client UPI (exact 9 keys, parity valid) -> SUCCEEDS
  await assertSucceeds(
    adminDb.collection("payout_methods").doc("pm_cli_upi_1").update({
      verifiedByAdmin: true,
      verificationStatus: "VERIFIED",
      rejectionReason: null,
      verifiedAt: pastDate(3400),
      verifiedByUid: ADMIN_UID,
      verifiedByName: "Super Admin",
      securitySeal: seal4,
      lastActorUid: ADMIN_UID,
      updatedAt: pastDate(3400),
    })
  );

  // 8. Admin Reject Agent Bank with reason -> SUCCEEDS
  await assertSucceeds(
    adminDb.collection("payout_methods").doc("pm_agt_bank_1").update({
      verifiedByAdmin: false,
      verificationStatus: "REJECTED",
      rejectionReason: "IFSC does not match holder bank.",
      verifiedAt: null,
      verifiedByUid: ADMIN_UID,
      verifiedByName: "Super Admin",
      securitySeal: seal4,
      lastActorUid: ADMIN_UID,
      updatedAt: pastDate(3300),
    })
  );

  // 9. Owner mutating ownerRole -> BLOCKED
  await assertFails(
    clientDb.collection("payout_methods").doc("pm_cli_upi_1").update({
      ownerRole: "ADVOCATE",
      updatedAt: pastDate(3200),
    })
  );

  // 10. Owner toggling defaultMethod keeps VERIFIED status -> SUCCEEDS
  await assertSucceeds(
    clientDb.collection("payout_methods").doc("pm_cli_upi_1").update({
      defaultMethod: false,
      updatedAt: pastDate(3100),
    })
  );

  // 11. Owner editing UPI details WITHOUT clearing verification -> BLOCKED
  await assertFails(
    clientDb.collection("payout_methods").doc("pm_cli_upi_1").update({
      upiId: "aarav.new@okaxis",
      defaultMethod: true,
      verifiedByAdmin: true,
      verificationStatus: "VERIFIED",
      lastActorUid: CLIENT_UID,
      updatedAt: pastDate(3000),
    })
  );

  // 12. Owner editing UPI details WITH full verification reset -> SUCCEEDS
  await assertSucceeds(
    clientDb.collection("payout_methods").doc("pm_cli_upi_1").update({
      ownerName: "Aarav Patel",
      accountHolderName: "Aarav Patel",
      upiId: "aarav.new@okaxis",
      defaultMethod: true,
      verifiedByAdmin: false,
      verificationStatus: "PENDING",
      verifiedAt: null,
      verifiedByUid: null,
      verifiedByName: null,
      rejectionReason: null,
      accountFingerprint: "4".repeat(64),
      securitySeal: "e".repeat(64),
      lastActorUid: CLIENT_UID,
      updatedAt: pastDate(2900),
    })
  );

  // 13. Admin Revoke to PENDING -> SUCCEEDS
  await assertSucceeds(
    adminDb.collection("payout_methods").doc("pm_adv_upi_1").update({
      verifiedByAdmin: false,
      verificationStatus: "PENDING",
      rejectionReason: "Periodic KYC refresh required.",
      verifiedAt: null,
      verifiedByUid: null,
      verifiedByName: null,
      securitySeal: seal4,
      lastActorUid: ADMIN_UID,
      updatedAt: pastDate(2800),
    })
  );

  // 14. Owner delete & Admin delete -> SUCCEED
  await assertSucceeds(clientDb.collection("payout_methods").doc("pm_cli_upi_1").delete());
  await assertSucceeds(adminDb.collection("payout_methods").doc("pm_agt_bank_1").delete());
});

test("24. Admin Personal Wallet ledger & ADMIN treasury Bank/UPI vault enforce strict zero-trust rules", async () => {
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  const clientDb = testEnv.authenticatedContext(CLIENT_UID).firestore();
  const advDb = testEnv.authenticatedContext(ADVOCATE_UID).firestore();
  const agentDb = testEnv.authenticatedContext(OTHER_UID).firestore();

  const hashA = "a".repeat(64);
  const hashB = "b".repeat(64);

  const validDeposit = {
    entryType: "DEPOSIT",
    direction: "CREDIT",
    amountInr: 25000,
    feeCategory: "TREASURY_DEPOSIT",
    bankAccountId: "pm_admin_bank_1",
    bankAccountLabel: "HDFC Bank •••• 9876 (HDFC0001234)",
    referenceUtr: "UTR20261225001",
    note: "Initial treasury capital",
    status: "COMPLETED",
    actorUid: ADMIN_UID,
    actorName: "Super Admin",
    sandboxMode: true,
    ledgerHash: hashA,
    createdAt: pastDate(2000),
    updatedAt: pastDate(2000),
  };

  // 1. Admin creates DEPOSIT, FEE_SETTLEMENT & PENDING WITHDRAWAL -> SUCCEEDS
  await assertSucceeds(adminDb.collection("admin_wallet_transactions").doc("aw_dep_1").set(validDeposit));
  await assertSucceeds(
    adminDb.collection("admin_wallet_transactions").doc("aw_fee_1").set({
      ...validDeposit,
      entryType: "FEE_SETTLEMENT",
      direction: "CREDIT",
      amountInr: 5000,
      feeCategory: "ALL_PLATFORM_FEES",
      ledgerHash: hashB,
      previousLedgerHash: hashA,
      createdAt: pastDate(1800),
      updatedAt: pastDate(1800),
    })
  );
  await assertSucceeds(
    adminDb.collection("admin_wallet_transactions").doc("aw_wd_1").set({
      ...validDeposit,
      entryType: "WITHDRAWAL",
      direction: "DEBIT",
      amountInr: 10000,
      feeCategory: "TREASURY_WITHDRAWAL",
      status: "PENDING",
      referenceUtr: null,
      ledgerHash: "c".repeat(64),
      previousLedgerHash: hashB,
      createdAt: pastDate(1500),
      updatedAt: pastDate(1500),
    })
  );

  // 2. Non-admin roles (Client, Advocate, Agent) are COMPLETELY DENIED get/list/create/update/delete
  for (const db of [clientDb, advDb, agentDb]) {
    await assertFails(db.collection("admin_wallet_transactions").doc("aw_dep_1").get());
    await assertFails(db.collection("admin_wallet_transactions").get());
    await assertFails(db.collection("admin_wallet_transactions").doc("aw_hack").set(validDeposit));
    await assertFails(db.collection("admin_wallet_transactions").doc("aw_wd_1").update({ status: "COMPLETED", updatedAt: pastDate(1000) }));
    await assertFails(db.collection("admin_wallet_transactions").doc("aw_dep_1").delete());
  }

  // 3. Invalid amount (0 / negative), sandboxMode:false, bad hash -> BLOCKED even for Admin
  await assertFails(adminDb.collection("admin_wallet_transactions").doc("aw_bad_amt").set({ ...validDeposit, amountInr: 0 }));
  await assertFails(adminDb.collection("admin_wallet_transactions").doc("aw_neg_amt").set({ ...validDeposit, amountInr: -500 }));
  await assertFails(adminDb.collection("admin_wallet_transactions").doc("aw_live_flag").set({ ...validDeposit, sandboxMode: false }));
  await assertFails(adminDb.collection("admin_wallet_transactions").doc("aw_bad_hash").set({ ...validDeposit, ledgerHash: "short" }));

  // 4. Immutable fields cannot be tampered on update (amountInr / direction / ledgerHash)
  await assertFails(
    adminDb.collection("admin_wallet_transactions").doc("aw_wd_1").update({
      amountInr: 999999,
      updatedAt: pastDate(1200),
    })
  );
  await assertFails(
    adminDb.collection("admin_wallet_transactions").doc("aw_wd_1").update({
      direction: "CREDIT",
      updatedAt: pastDate(1200),
    })
  );
  await assertFails(
    adminDb.collection("admin_wallet_transactions").doc("aw_wd_1").update({
      ledgerHash: "d".repeat(64),
      updatedAt: pastDate(1200),
    })
  );

  // 5. Valid PENDING -> COMPLETED transition with UTR -> SUCCEEDS
  await assertSucceeds(
    adminDb.collection("admin_wallet_transactions").doc("aw_wd_1").update({
      status: "COMPLETED",
      referenceUtr: "UTR20261225999",
      note: "Transferred to HDFC treasury bank",
      updatedAt: pastDate(1000),
    })
  );

  // 6. COMPLETED entry cannot transition back to PENDING -> BLOCKED
  await assertFails(
    adminDb.collection("admin_wallet_transactions").doc("aw_wd_1").update({
      status: "PENDING",
      updatedAt: pastDate(900),
    })
  );

  // 7. Admin treasury Bank Account (ownerRole: ADMIN) create & read & delete -> SUCCEEDS
  await assertSucceeds(
    adminDb.collection("payout_methods").doc("pm_admin_bank_1").set({
      advocateId: ADMIN_UID,
      ownerRole: "ADMIN",
      ownerName: "Super Admin",
      methodType: "BANK_ACCOUNT",
      accountHolderName: "Hire Advocate Treasury",
      bankName: "HDFC Bank",
      accountNumberMasked: "XXXXXXXX9876",
      accountNumberLast4: "9876",
      ifscCode: "HDFC0001234",
      accountType: "CURRENT",
      defaultMethod: true,
      verifiedByAdmin: true,
      verificationStatus: "VERIFIED",
      verifiedAt: pastDate(2000),
      verifiedByUid: ADMIN_UID,
      verifiedByName: "Super Admin",
      accountFingerprint: "f".repeat(64),
      securitySeal: "e".repeat(64),
      lastActorUid: ADMIN_UID,
      createdAt: pastDate(2000),
      updatedAt: pastDate(2000),
    })
  );
  // Client cannot read Admin treasury bank account
  await assertFails(clientDb.collection("payout_methods").doc("pm_admin_bank_1").get());
  await assertSucceeds(adminDb.collection("admin_wallet_transactions").doc("aw_fee_1").delete());
  await assertSucceeds(adminDb.collection("payout_methods").doc("pm_admin_bank_1").delete());
});

test("25. Split dispute settlements, Admin-verified withdrawal gating, and role-based withdrawal minimums enforce zero-trust rules", async () => {
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  const clientDb = testEnv.authenticatedContext(CLIENT_UID).firestore();
  const advDb = testEnv.authenticatedContext(ADVOCATE_UID).firestore();

  const now = pastDate(4000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("payout_methods").doc("pm_cli_pending").set({
      advocateId: CLIENT_UID,
      ownerRole: "CLIENT",
      ownerName: "Aarav Patel",
      methodType: "UPI",
      accountHolderName: "Aarav Patel",
      upiId: "aarav@okaxis",
      defaultMethod: false,
      verifiedByAdmin: false,
      verificationStatus: "PENDING",
      accountFingerprint: "1".repeat(64),
      securitySeal: "2".repeat(64),
      lastActorUid: CLIENT_UID,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("payout_methods").doc("pm_cli_rejected").set({
      advocateId: CLIENT_UID,
      ownerRole: "CLIENT",
      ownerName: "Aarav Patel",
      methodType: "UPI",
      accountHolderName: "Aarav Patel",
      upiId: "aaravrej@okaxis",
      defaultMethod: false,
      verifiedByAdmin: false,
      verificationStatus: "REJECTED",
      rejectionReason: "Name mismatch",
      accountFingerprint: "3".repeat(64),
      securitySeal: "4".repeat(64),
      lastActorUid: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("payout_methods").doc("pm_cli_verified").set({
      advocateId: CLIENT_UID,
      ownerRole: "CLIENT",
      ownerName: "Aarav Patel",
      methodType: "UPI",
      accountHolderName: "Aarav Patel",
      upiId: "aaravok@okaxis",
      defaultMethod: true,
      verifiedByAdmin: true,
      verificationStatus: "VERIFIED",
      verifiedAt: now,
      verifiedByUid: ADMIN_UID,
      verifiedByName: "Super Admin",
      accountFingerprint: "5".repeat(64),
      securitySeal: "6".repeat(64),
      lastActorUid: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("payout_methods").doc("pm_adv_verified").set({
      advocateId: ADVOCATE_UID,
      ownerRole: "ADVOCATE",
      ownerName: "Adv. Meera Desai",
      methodType: "BANK_ACCOUNT",
      accountHolderName: "Meera Desai",
      bankName: "HDFC Bank",
      accountNumberMasked: "XXXXXXXX4321",
      accountNumberLast4: "4321",
      ifscCode: "HDFC0001234",
      accountType: "SAVINGS",
      defaultMethod: true,
      verifiedByAdmin: true,
      verificationStatus: "VERIFIED",
      verifiedAt: now,
      verifiedByUid: ADMIN_UID,
      verifiedByName: "Super Admin",
      accountFingerprint: "7".repeat(64),
      securitySeal: "8".repeat(64),
      lastActorUid: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("payments").doc("pay_split_1").set({
      enquiryId: "enq_split_1",
      clientId: CLIENT_UID,
      clientName: "Aarav Patel",
      advocateId: ADVOCATE_UID,
      advocateName: "Adv. Meera Desai",
      invoiceNumber: "INV-2026-SPLIT1",
      amountInr: 11800,
      baseAmountInr: 10000,
      gstRatePercent: 18,
      gstAmountInr: 1800,
      totalAmountInr: 11800,
      refundedAmountInr: 0,
      direction: "CLIENT_TO_ADVOCATE",
      paymentMethod: "SANDBOX_UPI",
      sandboxMode: true,
      paymentReference: "SBX-SPLIT-1",
      description: "Milestone split test",
      status: "DISPUTED",
      ledgerHash: "a".repeat(64),
      previousLedgerHash: "GENESIS",
      lastActorUid: CLIENT_UID,
      escrowFundedAt: now,
      participantUids: [CLIENT_UID, ADVOCATE_UID],
      createdAt: now,
      updatedAt: now,
    });
  });

  // 1. Admin records SPLIT_SETTLEMENT on PARTIALLY_REFUNDED payment -> SUCCEEDS
  await assertSucceeds(
    adminDb.collection("payments").doc("pay_split_1").update({
      status: "PARTIALLY_REFUNDED",
      direction: "SPLIT_SETTLEMENT",
      refundedAmountInr: 5900,
      refundReason: "50-50 Stage 4 Escrow Order",
      creditNoteNumber: "CN-2026-SPLIT1",
      releasedAt: pastDate(2000),
      refundedAt: pastDate(2000),
      ledgerHash: "b".repeat(64),
      previousLedgerHash: "a".repeat(64),
      lastActorUid: ADMIN_UID,
      updatedAt: pastDate(2000),
    })
  );

  const baseCliWd = {
    advocateId: CLIENT_UID,
    advocateName: "Aarav Patel",
    ownerRole: "CLIENT",
    withdrawalSource: "DISPUTE_REFUND",
    payoutMethodId: "pm_cli_verified",
    methodType: "UPI",
    destinationLabel: "aaravok@okaxis",
    accountHolderName: "Aarav Patel",
    upiId: "aaravok@okaxis",
    amountInr: 250,
    platformFeeInr: 0,
    netPayoutInr: 250,
    status: "REQUESTED",
    sandboxMode: true,
    ledgerHash: "c".repeat(64),
    previousLedgerHash: "GENESIS",
    lastActorUid: CLIENT_UID,
    requestedAt: pastDate(1500),
    updatedAt: pastDate(1500),
  };

  // 2. Withdrawal to PENDING or REJECTED Bank/UPI method -> BLOCKED
  await assertFails(
    clientDb.collection("withdrawals").doc("wd_cli_pending").set({
      ...baseCliWd,
      payoutMethodId: "pm_cli_pending",
      destinationLabel: "aarav@okaxis",
      upiId: "aarav@okaxis",
    })
  );
  await assertFails(
    clientDb.collection("withdrawals").doc("wd_cli_rejected").set({
      ...baseCliWd,
      payoutMethodId: "pm_cli_rejected",
      destinationLabel: "aaravrej@okaxis",
      upiId: "aaravrej@okaxis",
    })
  );

  // 3. Client DISPUTE_REFUND withdrawal under ₹500 (₹250) to VERIFIED account -> SUCCEEDS
  await assertSucceeds(clientDb.collection("withdrawals").doc("wd_cli_ok").set(baseCliWd));

  // 4. Advocate FEE_EARNINGS withdrawal under ₹500 (₹400) -> BLOCKED
  const baseAdvWd = {
    advocateId: ADVOCATE_UID,
    advocateName: "Adv. Meera Desai",
    ownerRole: "ADVOCATE",
    withdrawalSource: "FEE_EARNINGS",
    payoutMethodId: "pm_adv_verified",
    methodType: "BANK_ACCOUNT",
    destinationLabel: "HDFC Bank •••• 4321",
    accountHolderName: "Meera Desai",
    ifscCode: "HDFC0001234",
    amountInr: 400,
    platformFeeInr: 0,
    netPayoutInr: 400,
    status: "REQUESTED",
    sandboxMode: true,
    ledgerHash: "d".repeat(64),
    previousLedgerHash: "GENESIS",
    lastActorUid: ADVOCATE_UID,
    requestedAt: pastDate(1400),
    updatedAt: pastDate(1400),
  };
  await assertFails(advDb.collection("withdrawals").doc("wd_adv_too_small").set(baseAdvWd));

  // 5. Advocate FEE_EARNINGS withdrawal >= ₹500 (₹500) to VERIFIED account -> SUCCEEDS
  await assertSucceeds(
    advDb.collection("withdrawals").doc("wd_adv_ok").set({
      ...baseAdvWd,
      amountInr: 500,
      netPayoutInr: 500,
    })
  );

  // 6. Tampering with ownerRole or withdrawalSource on update -> BLOCKED
  await assertFails(
    clientDb.collection("withdrawals").doc("wd_cli_ok").update({
      ownerRole: "ADVOCATE",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    clientDb.collection("withdrawals").doc("wd_cli_ok").update({
      withdrawalSource: "FEE_EARNINGS",
      updatedAt: pastDate(1000),
    })
  );
});

// ==================== 26. BAR COUNCIL VERIFICATION DOC LIFECYCLE & LOCKING ====================

test("Bar Council verification_docs supports inline image/PDF, pre-approval edit & withdraw, Admin revision request, resubmission, and strict post-approval lock", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("advocates").doc(ADVOCATE_UID).set(makeAdvocatePayload(ADVOCATE_UID));
  });

  const advDb = testEnv.authenticatedContext(ADVOCATE_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  const deleteSentinel =
    advDb.app && advDb.app.firebase_ && advDb.app.firebase_.firestore && advDb.app.firebase_.firestore.FieldValue
      ? advDb.app.firebase_.firestore.FieldValue.delete()
      : null;

  const docsCol = advDb.collection("advocates").doc(ADVOCATE_UID).collection("verification_docs");
  const adminDocsCol = adminDb.collection("advocates").doc(ADVOCATE_UID).collection("verification_docs");
  const otherDocsCol = otherDb.collection("advocates").doc(ADVOCATE_UID).collection("verification_docs");

  const validCert = {
    advocateId: ADVOCATE_UID,
    documentTitle: "State Bar Council Enrollment Certificate",
    documentType: "ENROLLMENT_CERTIFICATE",
    fileName: "bar_cert.jpg",
    enrollmentReference: "G/1234/2018",
    mimeType: "image/jpeg",
    attachmentType: "IMAGE",
    fileSizeBytes: 120400,
    base64Data: "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==",
    reviewStatus: "SUBMITTED",
    revisionCount: 0,
    createdAt: pastDate(5000),
    updatedAt: pastDate(5000),
  };

  // 1. Advocate cannot self-approve or inject reviewerNote or exceed 524288 bytes
  await assertFails(
    docsCol.doc("doc_self_approve").set({ ...validCert, reviewStatus: "APPROVED" })
  );
  await assertFails(
    docsCol.doc("doc_with_note").set({ ...validCert, reviewerNote: "Fake approved" })
  );
  await assertFails(
    docsCol.doc("doc_too_big").set({ ...validCert, fileSizeBytes: 600000 })
  );

  // 2. Outsider cannot create, read, edit, or delete advocate's verification doc
  await assertFails(otherDocsCol.doc("doc_other").set(validCert));

  // 3. Valid inline image cert creation succeeds
  await assertSucceeds(docsCol.doc("doc_cert_1").set(validCert));
  await assertFails(otherDocsCol.doc("doc_cert_1").get());

  // 4. Advocate can edit/replace before approval
  await assertSucceeds(
    docsCol.doc("doc_cert_1").update({
      documentTitle: "Gujarat Bar Council Certificate (Clear)",
      fileName: "bar_cert_clear.pdf",
      mimeType: "application/pdf",
      attachmentType: "PDF",
      fileSizeBytes: 210000,
      updatedAt: pastDate(4500),
    })
  );

  // 5. Advocate can withdraw (delete) a SUBMITTED doc before approval
  await assertSucceeds(docsCol.doc("doc_cert_temp").set({ ...validCert, fileName: "temp_bar_id.jpg" }));
  await assertSucceeds(docsCol.doc("doc_cert_temp").delete());

  // 6. Admin requests revision with one-tap reason chips + custom note
  await assertSucceeds(
    adminDocsCol.doc("doc_cert_1").update({
      reviewStatus: "REVISION_REQUESTED",
      revisionReasons: ["Blurry or low quality", "Enrollment number unreadable"],
      reviewerNote: "Please upload a brighter scan where the G/ number is legible.",
      updatedAt: pastDate(4000),
    })
  );

  // 7. Advocate cannot tamper reviewerNote or self-approve when resubmitting
  await assertFails(
    docsCol.doc("doc_cert_1").update({
      reviewStatus: "APPROVED",
      updatedAt: pastDate(3500),
    })
  );
  await assertFails(
    docsCol.doc("doc_cert_1").update({
      reviewStatus: "SUBMITTED",
      reviewerNote: "Keep old note",
      updatedAt: pastDate(3500),
    })
  );

  // 8. Advocate resubmits after REVISION_REQUESTED (clears old note/reasons, increments revisionCount)
  await assertSucceeds(
    docsCol.doc("doc_cert_1").update({
      fileName: "bar_cert_hd.pdf",
      mimeType: "application/pdf",
      attachmentType: "PDF",
      fileSizeBytes: 245000,
      reviewStatus: "SUBMITTED",
      reviewerNote: deleteSentinel,
      revisionReasons: deleteSentinel,
      revisionCount: 1,
      updatedAt: pastDate(3000),
    })
  );

  // 9. Admin approves certificate
  await assertSucceeds(
    adminDocsCol.doc("doc_cert_1").update({
      reviewStatus: "APPROVED",
      reviewerNote: "Verified enrollment number clearly.",
      revisionReasons: [],
      updatedAt: pastDate(2000),
    })
  );

  // 10. Post-approval lock: Advocate CANNOT edit OR delete approved certificate
  await assertFails(
    docsCol.doc("doc_cert_1").update({
      documentTitle: "Tampered Title",
      reviewStatus: "SUBMITTED",
      reviewerNote: deleteSentinel,
      revisionReasons: deleteSentinel,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(docsCol.doc("doc_cert_1").delete());

  // 11. Admin retains read & delete authority
  await assertSucceeds(adminDocsCol.doc("doc_cert_1").get());
  await assertSucceeds(adminDocsCol.doc("doc_cert_1").delete());
});




