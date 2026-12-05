package com.example.core

/**
 * Comprehensive India-law-aligned Legal Document Package, DPDP Data Retention Matrix,
 * Data Access Matrix, Applicable Statutory Register, and 6-Phase Pre-Launch Compliance Audit
 * tailored specifically for the Hire Advocate Android platform (India).
 */

data class LegalDocumentItem(
    val id: String,
    val number: Int,
    val title: String,
    val shortTitle: String,
    val category: String,
    val applicableLaws: List<String>,
    val version: String = INDIA_LEGAL_POLICY_VERSION,
    val effectiveDate: String = INDIA_LEGAL_EFFECTIVE_DATE,
    val summary: String,
    val sections: List<Pair<String, String>>
)

data class DataRetentionRow(
    val category: String,
    val purpose: String,
    val storageControl: String,
    val clientAccess: String,
    val advocateAccess: String,
    val adminAccess: String,
    val retentionPeriod: String
)

data class IndianStatuteEntry(
    val statute: String,
    val applicability: String,
    val statusNote: String
)

data class ComplianceAuditItem(
    val phase: String,
    val title: String,
    val priority: String,
    val implementedInApp: Boolean,
    val guidance: String
)

const val INDIA_LEGAL_POLICY_VERSION = "v2026.12-IN"
const val INDIA_LEGAL_EFFECTIVE_DATE = "December 2026"
const val GRIEVANCE_OFFICER_NAME = "Designated Grievance & Privacy Officer, Hire Advocate"
const val GRIEVANCE_OFFICER_EMAIL = "marutinandancheritabletrustb@gmail.com"
const val GRIEVANCE_OFFICE_JURISDICTION = "Surat, Gujarat, India"
const val CERT_IN_REPORTING_WINDOW = "Within 6 hours of noticing a reportable cyber security incident (CERT-In Directions, 2022)"

object IndiaLegalDocuments {

    val allDocuments: List<LegalDocumentItem> = listOf(
        LegalDocumentItem(
            id = "privacy_policy",
            number = 1,
            title = "Privacy Policy & DPDP Notice",
            shortTitle = "Privacy Policy",
            category = "Data Protection",
            applicableLaws = listOf(
                "Digital Personal Data Protection Act, 2023 (DPDP Act)",
                "DPDP Rules, 2025 (Phased enforcement: 13 Nov 2025, 13 Nov 2026, 13 May 2027)",
                "Information Technology Act, 2000 & IT (SPDI) Rules, 2011",
                "Google Play User Data Policy"
            ),
            summary = "Explains the exact 8 personal data categories processed by Hire Advocate, lawful purposes, zero card/UPI PIN storage, retention schedule, and your DPDP rights.",
            sections = listOf(
                "1. Data Fiduciary Identity & Scope" to
                    "Hire Advocate operates as an India-focused legal professional facilitation and matter-collaboration platform. For personal data processed through this application, the platform operator acts as the Data Fiduciary under the Digital Personal Data Protection Act, 2023 (DPDP Act) and as a body corporate subject to reasonable security practices under Section 43A of the Information Technology Act, 2000 and the IT (SPDI) Rules, 2011 while DPDP Rules, 2025 complete phased implementation through 13 May 2027.",
                "2. Exact 8 Categories of Personal Data Collected" to
                    "We strictly follow data minimization and collect ONLY what is required for platform functionality:\n" +
                    "• Mobile Number: Account contact & optional coordination.\n" +
                    "• Verified Email Address: Authentication via Google Sign-In / Firebase Authentication and official notices.\n" +
                    "• Location (Approximate / Manual City or When-In-Use GPS): Discovering nearby advocates by city, district, and state. Background / 'Always Allow' location is NEVER requested.\n" +
                    "• Case Documents (PDF, Images, Pleadings): Confidentially scoped strictly to the client and assigned advocate inside each matter workspace.\n" +
                    "• Private Chat Messages: 1-to-1 access-controlled legal discussions between matter participants.\n" +
                    "• Profile Photo: Optional user/advocate avatar selected via the zero-permission Android Photo Picker.\n" +
                    "• Payment & Invoice Metadata: Invoice numbers, SAC 998211 GST calculations, escrow state, and sandbox/gateway transaction references. We NEVER collect or store debit/credit card numbers, CVV, bank passwords, or UPI PINs.\n" +
                    "• Advocate Verification Documents: State Bar Council enrollment number, Bar ID, and degree references strictly for factual credential verification. Unnecessary Aadhaar numbers are NOT collected.",
                "3. Legal Privilege & Strict Confidentiality" to
                    "Attorney–client communications and uploaded Case Documents are protected under Section 132 of the Bharatiya Sakshya Adhiniyam, 2023 (formerly Section 126, Indian Evidence Act, 1872). Firestore Security Rules restrict read access to private chat messages and case documents strictly to authorized matter participants. Platform Administrators do NOT have default read access to private client–advocate chats or uploaded case files.",
                "4. Data Retention & Deletion Schedule" to
                    "• Profile, Favorites & Preferences: Retained while account is active; erased immediately upon in-app Account Deletion.\n" +
                    "• Case Documents & Private Chats: Retained while matter is active or until deleted by the uploader / erasure request, subject to legal hold.\n" +
                    "• Verification Documents: Retained during active directory listing and for 180 days post-deactivation for Bar Council compliance.\n" +
                    "• Payment Invoices, Credit Notes & ICT Security Audit Logs: Retained for minimum 180 days under CERT-In Directions, 2022 and up to 8 financial years where required under the GST Act, 2017 and Income Tax Act, 1961.",
                "5. Your Rights under DPDP Act, 2023" to
                    "You have the right to: (a) Access a summary of your personal data and processing activities; (b) Correct, complete, or update inaccurate profile details; (c) Withdraw consent via the in-app Consent Manager; (d) Erase your account and personal profile via Settings -> Delete Account Data or by emailing our Grievance Officer; and (e) File a privacy grievance with our Designated Grievance Officer with statutory SLA tracking."
            )
        ),
        LegalDocumentItem(
            id = "terms_conditions",
            number = 2,
            title = "Terms & Conditions",
            shortTitle = "Terms & Rules",
            category = "Platform Governance",
            applicableLaws = listOf(
                "Indian Contract Act, 1872",
                "Information Technology Act, 2000",
                "IT (Intermediary Guidelines & Digital Media Ethics Code) Rules, 2021 (as amended 2026)",
                "Consumer Protection Act, 2019"
            ),
            summary = "Master agreement governing eligibility, account security, lawful usage, intellectual property, and dispute jurisdiction under Indian law.",
            sections = listOf(
                "1. Acceptance & Capacity to Contract" to
                    "By creating an account or accessing Hire Advocate, you confirm that you are at least 18 years of age and competent to contract under Section 11 of the Indian Contract Act, 1872. If you register on behalf of an organization or legal chambers, you represent that you hold valid authority.",
                "2. Nature of Platform" to
                    "Hire Advocate is a neutral technology facilitation platform enabling users in India to locate factual, Bar Council-permitted information about enrolled Advocates, exchange confidential legal enquiries, manage milestone scopes and case files, and maintain transparent fee records. Hire Advocate is NOT a law firm and does not render legal representation or legal opinions.",
                "3. Account Security & Prohibitions" to
                    "Users must authenticate via verified Google accounts, safeguard their App Vault PIN and Payment Confirmation PIN, and immediately report unauthorized access. Impersonation, scraping of advocate directories, fraudulent payment references, or uploading malware or unlawful content under Section 66/67 of the IT Act, 2000 will result in immediate account suspension and audit logging.",
                "4. Governing Law & Jurisdiction" to
                    "These Terms are governed by the laws of the Republic of India. Subject to statutory consumer forum rights, courts in Gujarat, India shall have jurisdiction over platform-level disputes."
            )
        ),
        LegalDocumentItem(
            id = "advocate_terms",
            number = 3,
            title = "Advocate Registration & Ethics Terms",
            shortTitle = "Advocate Terms",
            category = "BCI Compliance",
            applicableLaws = listOf(
                "Advocates Act, 1961",
                "Bar Council of India (BCI) Rules, 1975 — Part VI, Chapter II, Section IV, Rule 36",
                "Bharatiya Sakshya Adhiniyam, 2023 (Section 132 Privilege)"
            ),
            summary = "Mandatory ethical undertakings for Advocates enrolling on Hire Advocate in strict compliance with BCI Rule 36 and the Advocates Act, 1961.",
            sections = listOf(
                "1. Mandatory Bar Council Enrollment" to
                    "Only Advocates holding a valid, active enrollment certificate issued by a State Bar Council under the Advocates Act, 1961 (and valid Certificate of Practice where applicable) may register as an Advocate. Enrollment details are subject to factual verification by Platform Administration prior to displaying a 'Credentials Checked' badge.",
                "2. Strict Compliance with BCI Rule 36 (No Advertising or Solicitation)" to
                    "Under Rule 36 of the Bar Council of India Rules (reaffirmed by the Ministry of Law & Justice on 9 August 2024), Advocates are strictly prohibited from soliciting work or advertising directly or indirectly. Accordingly, your profile on Hire Advocate MUST remain strictly limited to factual particulars permitted by BCI guidelines: full name, State Bar Council enrollment number & date, academic & professional qualifications, practice areas, courts/tribunals of practice, languages, chamber/office address, and working hours.",
                "3. Strictly Prohibited Conduct" to
                    "Advocates shall NOT: (a) claim guaranteed case outcomes or win percentages; (b) pay for sponsored placement, priority ranking, or lead buying; (c) share fees or pay referral commissions to agents or non-advocates; (d) publish misleading claims, comparative superiority, or solicited testimonials; or (e) breach client confidentiality.",
                "4. Independent Professional Relationship" to
                    "All legal advice, Vakalatnama execution, court appearances, conflict-of-interest checks, and fiduciary duties exist directly and exclusively between the Advocate and the Client. The platform does not interfere with independent legal judgment."
            )
        ),
        LegalDocumentItem(
            id = "client_terms",
            number = 4,
            title = "Client Engagement & Consultation Terms",
            shortTitle = "Client Terms",
            category = "Client Protection",
            applicableLaws = listOf(
                "Indian Contract Act, 1872",
                "Consumer Protection Act, 2019",
                "Consumer Protection (E-Commerce) Rules, 2020"
            ),
            summary = "Outlines how clients initiate enquiries, review scope milestones, execute dual-signed digital agreements, and request revisions.",
            sections = listOf(
                "1. Voluntary Client-Initiated Enquiries" to
                    "All legal enquiries on Hire Advocate are strictly initiated by the Client (or an explicitly authorized coordinator) of their own free will after reviewing factual advocate information. Submitting an enquiry does not automatically create an Advocate–Client relationship until the Advocate conducts a conflict check and both parties confirm engagement.",
                "2. Milestones, Deliverables & Bounded Revisions" to
                    "Clients and Advocates may structure legal work into clear milestones with defined scope descriptions, timelines, deliverables, and revision caps. Both parties may digitally sign the Engagement Agreement (sealed with SHA-256 hash) before work commences.",
                "3. Truthful Disclosures & Document Accuracy" to
                    "Clients must provide accurate matter facts, opposing-party names for conflict checks, and lawful documents. Clients must not upload forged documents or third-party personal data without legal basis.",
                "4. Respectful Conduct & Blocking Controls" to
                    "Clients may block an account or report misconduct, unauthorized solicitation, or fee issues at any time directly from chat or the Grievance Redressal Center."
            )
        ),
        LegalDocumentItem(
            id = "legal_disclaimer",
            number = 5,
            title = "Legal & BCI Rule 36 Disclaimer",
            shortTitle = "Disclaimer",
            category = "BCI Compliance",
            applicableLaws = listOf(
                "Bar Council of India Rules, 1975 (Rule 36)",
                "Advocates Act, 1961",
                "Information Technology Act, 2000 (Section 79 Safe Harbour)"
            ),
            summary = "Clarifies platform neutrality, factual verification badge limits, and absence of solicitation or guaranteed legal results.",
            sections = listOf(
                "1. No Advertisement or Solicitation" to
                    "Hire Advocate does not advertise, promote, endorse, rank for payment, or solicit work on behalf of any Advocate. Any directory listing is strictly informational and user-requested in alignment with Bar Council of India Rule 36 principles.",
                "2. Not a Law Firm & No Legal Advice" to
                    "Information displayed within this app, including checklists, templates, or compliance summaries, is for general facilitation only and does NOT constitute legal advice. Hire Advocate does not guarantee the outcome of any litigation, drafting, or legal matter.",
                "3. Scope of 'Credentials Checked' Badge" to
                    "A verification badge solely indicates that the Advocate submitted State Bar Council enrollment particulars that were checked against stated details at onboarding. Clients should independently verify active standing and suitability prior to signing a Vakalatnama or paying fees.",
                "4. Pre-Launch Legal Opinion Notice" to
                    "Before transitioning from testing/pilot stage to commercial production in India, operators should obtain a formal written legal opinion from an Advocate specializing in Bar Council ethics, RBI Payment Aggregator compliance, and DPDP governance."
            )
        ),
        LegalDocumentItem(
            id = "refund_policy",
            number = 6,
            title = "Refund & Dispute Resolution Policy",
            shortTitle = "Refund Policy",
            category = "Payments & Escrow",
            applicableLaws = listOf(
                "Consumer Protection Act, 2019",
                "Consumer Protection (E-Commerce) Rules, 2020",
                "RBI Payment Aggregator Master Directions (Nov 2026 Update)"
            ),
            summary = "Covers sandbox testing clarity, escrow release conditions, Advocate-to-Client partial/full refunds with Credit Notes, and Admin dispute arbitration.",
            sections = listOf(
                "1. Current Testing / Sandbox Mode Disclosure" to
                    "During the current testing and evaluation stage, Hire Advocate operates in Sandbox Test Mode with ₹0 real-money charges. Simulated UPI, Card, and NetBanking references test milestone escrow, GST invoicing, and refund workflows safely without collecting real user funds.",
                "2. Refund Eligibility" to
                    "Where real payments are enabled via an RBI-authorized Payment Aggregator, refunds apply when: (a) an Advocate declines a matter due to conflict of interest after milestone funding; (b) agreed deliverables are not provided within the stipulated period; (c) an Advocate voluntarily issues a full or partial refund with a GST Credit Note; or (d) an escalated escrow dispute is resolved in favor of a full or split refund.",
                "3. Processing & Credit Notes" to
                    "Approved refunds generate an auditable Credit Note (CN-*) linked to the original invoice and SHA-256 ledger chain. In live gateway mode, refunds are credited back strictly to the original payment source within 5–7 business days per RBI norms.",
                "4. Dispute Arbitration" to
                    "If a Client and Advocate disagree over a deliverable, either party may flag the milestone as Disputed. Escrow funds remain frozen until mutual settlement or documented dispute resolution."
            )
        ),
        LegalDocumentItem(
            id = "cancellation_policy",
            number = 7,
            title = "Booking & Matter Cancellation Policy",
            shortTitle = "Cancellation Policy",
            category = "Payments & Escrow",
            applicableLaws = listOf(
                "Indian Contract Act, 1872",
                "Consumer Protection (E-Commerce) Rules, 2020"
            ),
            summary = "Defines cancellation rights before confirmation, during active milestones, and upon conflict of interest.",
            sections = listOf(
                "1. Cancellation Before Confirmation" to
                    "A Client may close or withdraw a legal enquiry at any time before an Engagement Agreement is signed or a milestone is funded, with zero cancellation fee.",
                "2. Cancellation Due to Conflict of Interest" to
                    "If an Advocate identifies an ethical conflict of interest under BCI Rules after reviewing matter particulars, the engagement must be declined immediately and any funded unstarted milestone refunded in full.",
                "3. Cancellation of In-Progress Milestones" to
                    "If a Client terminates an ongoing engagement after substantive legal drafting, research, or court appearance has occurred, compensation for completed work is settled transparently based on milestone progress, with any unearned balance returned via Credit Note."
            )
        ),
        LegalDocumentItem(
            id = "data_deletion_policy",
            number = 8,
            title = "Account & Data Deletion Policy",
            shortTitle = "Data Deletion",
            category = "Data Protection",
            applicableLaws = listOf(
                "Digital Personal Data Protection Act, 2023 (Section 12 Right to Erasure)",
                "DPDP Rules, 2025",
                "Google Play Account Deletion Policy",
                "CERT-In Directions, 2022 & GST Act, 2017"
            ),
            summary = "Step-by-step in-app and out-of-app account deletion procedure, data erased immediately, and statutory retention exceptions.",
            sections = listOf(
                "1. In-App Instant Account Deletion" to
                    "Open Profile & Settings -> Support, Safety & DPDP Data Rights -> 'Delete Account Data (DPDP Act)'. Upon confirmation, the app immediately deletes your private user profile (/users/{uid}), removes any public Advocate directory profile (/advocates/{uid}), records consent withdrawal, and signs you out.",
                "2. External / Web Account Deletion Request (Google Play Compliant)" to
                    "If you have uninstalled the app and wish to request deletion from outside the app, email our Grievance & Privacy Officer at $GRIEVANCE_OFFICER_EMAIL from your registered email address with the subject 'DPDP Account Deletion Request'. Verified requests are completed within 7 working days.",
                "3. Statutory Retention Exceptions (Indian Law)" to
                    "Consistent with Section 12(3) of the DPDP Act, 2023, minimal non-PII or legally mandated records cannot be prematurely destroyed where retention is required by law: (a) GST tax invoices and credit notes (GST Act, 2017); (b) ICT security & incident audit logs for minimum 180 days (CERT-In Directions, 2022); and (c) records subject to an active court order or regulatory dispute."
            )
        ),
        LegalDocumentItem(
            id = "consent_policy",
            number = 9,
            title = "DPDP Notice & Consent Management Policy",
            shortTitle = "Consent Policy",
            category = "Data Protection",
            applicableLaws = listOf(
                "Digital Personal Data Protection Act, 2023 (Sections 5, 6 & 7)",
                "DPDP Rules, 2025 (Itemised Consent Notice)"
            ),
            summary = "Details how free, specific, informed, unconditional, and unambiguous consent is captured, versioned in Firestore, and withdrawn at any time.",
            sections = listOf(
                "1. Itemised & Unambiguous Consent" to
                    "Before processing personal data, Hire Advocate presents a clear itemized notice detailing the exact data categories, purposes, and how to exercise withdrawal and grievance rights. Every consent acceptance is durably logged in Firestore (/consents) with policy version ($INDIA_LEGAL_POLICY_VERSION), language code, and server timestamp.",
                "2. Runtime Device Permissions" to
                    "• Location: Requested only while using the app (When-In-Use) or bypassed completely via Manual City Picker.\n" +
                    "• Photos & Case Files: Uses Android Photo Picker and Storage Access Framework (OpenDocument) — ZERO broad gallery or external storage permissions.\n" +
                    "• Biometrics: Optional local device authentication for App Vault Lock; biometric templates never leave your Android hardware keystore.",
                "3. Right to Withdraw Consent" to
                    "Under Section 6(4) of the DPDP Act, 2023, withdrawing consent is as easy as giving it. Visit Legal & Privacy Center -> Consent Manager at any time to review or withdraw consent. Withdrawal does not affect the legality of processing performed prior to withdrawal."
            )
        ),
        LegalDocumentItem(
            id = "grievance_policy",
            number = 10,
            title = "Grievance Redressal Policy",
            shortTitle = "Grievance Policy",
            category = "Consumer & IT Rules",
            applicableLaws = listOf(
                "IT (Intermediary Guidelines & Digital Media Ethics Code) Rules, 2021 (2026 Amendments)",
                "Consumer Protection (E-Commerce) Rules, 2020",
                "Digital Personal Data Protection Act, 2023 (Section 13)"
            ),
            summary = "Three-track grievance mechanism (Client, Advocate, Data Privacy/Security) with statutory 24h/48h acknowledgement and 7d/30d resolution SLAs.",
            sections = listOf(
                "1. Designated Grievance & Privacy Officer" to
                    "Officer: $GRIEVANCE_OFFICER_NAME\nEmail: $GRIEVANCE_OFFICER_EMAIL\nJurisdiction: $GRIEVANCE_OFFICE_JURISDICTION\nAvailability: Monday to Saturday, 10:00 AM – 6:30 PM IST",
                "2. Three Dedicated Grievance Tracks" to
                    "• Track 1 — Client Complaint: Fee disputes, advocate conduct, BCI Rule 36 solicitation reports, or service grievances.\n" +
                    "• Track 2 — Advocate Complaint: Enrollment verification appeals, client misuse, harassment, or payment settlement issues.\n" +
                    "• Track 3 — Data Privacy & Cyber Security Complaint: DPDP data rights, unauthorized access reports, account deletion, or CERT-In security incident alerts.",
                "3. Statutory Response & Resolution Timelines (SLAs)" to
                    "• IT Intermediary Rules (2026 Amended): Acknowledgement within 24 hours; final resolution within 7 days (urgent security/unlawful content actioned faster as mandated).\n" +
                    "• Consumer Protection (E-Commerce) Rules, 2020: Acknowledgement with unique Ticket/Complaint ID within 48 hours; complete redressal within 30 days.\n" +
                    "• CERT-In Cyber Security Incidents: Escalated internally immediately for assessment within the mandatory 6-hour CERT-In reporting window.",
                "4. Escalation to Statutory Authorities" to
                    "If a DPDP data privacy grievance remains unresolved, you retain the right to approach the Data Protection Board of India once operational, or relevant State Bar Council / Consumer Disputes Redressal Commission as applicable."
            )
        ),
        LegalDocumentItem(
            id = "payment_policy",
            number = 11,
            title = "Payment, Escrow & GST Policy",
            shortTitle = "Payment Policy",
            category = "Payments & Escrow",
            applicableLaws = listOf(
                "RBI Master Directions on Payment Aggregators (including Nov 2026 Update)",
                "Central Goods and Services Tax (CGST) Act, 2017 (SAC 998211)",
                "Google Play Payments Policy (Real-World Professional Services)"
            ),
            summary = "Explains RBI-compliant payment gateway architecture, prohibition on holding client funds without RBI PA authorization, GST SAC 998211, and Google Play Billing scope.",
            sections = listOf(
                "1. Sandbox Testing vs. Live RBI Payment Aggregator Flow" to
                    "Hire Advocate currently runs in Sandbox Testing Mode (no real funds debited). For live commercial production, Hire Advocate does NOT act as an unregulated Payment Aggregator and does NOT pool or hold user money directly. Live payments MUST route through an RBI-authorized Payment Aggregator (e.g., Razorpay / Cashfree / PayU Escrow/Route) using server-side order creation, idempotency keys, and cryptographically verified server webhooks.",
                "2. Zero Storage of Sensitive Payment Credentials" to
                    "Under IT SPDI Rules, 2011 and RBI Tokenisation guidelines, Hire Advocate NEVER stores raw credit/debit card numbers, CVV, expiry dates, netbanking credentials, or UPI PINs in Firebase or on-device storage.",
                "3. GST & Accounting Compliance (SAC 998211)" to
                    "Legal services fall under SAC 998211. Where applicable (e.g., business entities or forward/reverse charge regimes per GST Council notifications), 18% GST or 0% RCM/exempt handling is transparently itemized on each generated tax invoice and credit note. Advocates and operators must consult a Chartered Accountant for GST registration and TDS compliance.",
                "4. Google Play Billing Boundary" to
                    "One-to-one real-world legal consultations and professional advocacy services delivered outside the digital app ecosystem follow Google Play's real-world services policy. Any optional digital-only app features or digital subscriptions, if ever introduced, will strictly use Google Play Billing."
            )
        ),
        LegalDocumentItem(
            id = "community_guidelines",
            number = 12,
            title = "Community Safety & Professional Conduct Guidelines",
            shortTitle = "Community Rules",
            category = "Trust & Safety",
            applicableLaws = listOf(
                "IT (Intermediary Guidelines) Rules, 2021 (Rule 3(1)(b))",
                "Bharatiya Nyaya Sanhita, 2023",
                "Bar Council of India Rules, 1975"
            ),
            summary = "Zero-tolerance standards against fraud, fake reviews, solicitation, harassment, forged court orders, and privacy violations.",
            sections = listOf(
                "1. Zero Tolerance for Fraud & Impersonation" to
                    "Impersonating a registered Advocate, uploading forged Bar Council IDs, court orders, or fake payment receipts is a criminal offense and triggers immediate account suspension and audit preservation.",
                "2. No Fake Reviews, Solicitation, or Guaranteed Outcomes" to
                    "Solicited testimonials, paid ratings, bulk messaging, lead selling, or promising guaranteed bail/verdict outcomes are strictly prohibited.",
                "3. Confidentiality & Anti-Harassment" to
                    "Do not screenshot, leak, or distribute confidential case files or private chat transcripts. Built-in Screenshot Shield (FLAG_SECURE), two-way user blocking, and one-tap reporting protect both Clients and Advocates.",
                "4. Enforcement Actions" to
                    "Verified violations may result in content removal, temporary restriction, permanent account suspension, and where legally required, reporting to the concerned State Bar Council or law enforcement agencies."
            )
        )
    )

    val dataRetentionMatrix: List<DataRetentionRow> = listOf(
        DataRetentionRow(
            category = "Mobile Number & Verified Email",
            purpose = "Account authentication, matter notifications, grievance updates",
            storageControl = "Firebase Auth + Owner-isolated /users/{uid}",
            clientAccess = "Own Only",
            advocateAccess = "Own Only",
            adminAccess = "Limited (Audited)",
            retentionPeriod = "Active account; erased on DPDP deletion"
        ),
        DataRetentionRow(
            category = "Location (Approximate / Manual)",
            purpose = "Finding nearby Advocates by city/district/state (No Always-Allow)",
            storageControl = "On-device DataStore + City/State profile fields",
            clientAccess = "Own Only",
            advocateAccess = "Office Coords Only",
            adminAccess = "Only if necessary",
            retentionPeriod = "Editable/clearable anytime; erased on deletion"
        ),
        DataRetentionRow(
            category = "Case Documents (PDF, Images, Files)",
            purpose = "Confidential legal consultation & matter collaboration",
            storageControl = "Participant-isolated /enquiries/{id}/documents",
            clientAccess = "Own Matters Only",
            advocateAccess = "Assigned Matters Only",
            adminAccess = "DENIED by default (BSA s.132 Privilege)",
            retentionPeriod = "Uploader-deletable; erased on matter closure/request"
        ),
        DataRetentionRow(
            category = "Private Chat Messages",
            purpose = "Privileged 1-to-1 Client–Advocate discussion",
            storageControl = "Participant-isolated /enquiries/{id}/messages + Block freeze",
            clientAccess = "Own Chats Only",
            advocateAccess = "Assigned Chats Only",
            adminAccess = "DENIED by default (BSA s.132 Privilege)",
            retentionPeriod = "Active matter lifecycle; protected from admin snooping"
        ),
        DataRetentionRow(
            category = "Profile Photo",
            purpose = "Account & professional identity verification",
            storageControl = "Zero-permission Photo Picker; scoped user/advocate doc",
            clientAccess = "Own Only",
            advocateAccess = "Own (Public flag controlled)",
            adminAccess = "Moderation Only",
            retentionPeriod = "Replaceable anytime; erased on account deletion"
        ),
        DataRetentionRow(
            category = "Payment Receipts & Invoices",
            purpose = "Milestone escrow ledger, GST SAC 998211 invoices, refunds (NO Card/CVV/PIN)",
            storageControl = "Participant-scoped /payments + SHA-256 tamper chain",
            clientAccess = "Own Transactions",
            advocateAccess = "Relevant Matters",
            adminAccess = "Finance / Dispute Arbitration",
            retentionPeriod = "Up to 8 financial years (GST Act, 2017)"
        ),
        DataRetentionRow(
            category = "Advocate Identity & Bar Docs",
            purpose = "State Bar Council enrollment verification (No unnecessary Aadhaar)",
            storageControl = "Restricted /advocates/{id}/verification_docs",
            clientAccess = "No Access",
            advocateAccess = "Own Docs Only",
            adminAccess = "Verification Role (Audited)",
            retentionPeriod = "Active listing + 180 days post-deactivation"
        ),
        DataRetentionRow(
            category = "DPDP Consents & ICT Audit Logs",
            purpose = "Proof of consent, grievance trail & CERT-In cyber incident compliance",
            storageControl = "Append-only /audit_logs & /consents",
            clientAccess = "Own Consents Only",
            advocateAccess = "Own Consents Only",
            adminAccess = "Compliance & CERT-In Audit",
            retentionPeriod = "Minimum 180 days (CERT-In Directions, 2022)"
        )
    )

    val applicableIndianStatutes: List<IndianStatuteEntry> = listOf(
        IndianStatuteEntry(
            statute = "DPDP Act, 2023 & DPDP Rules, 2025",
            applicability = "Client & Advocate personal data, itemized consent notice, withdrawal & erasure rights.",
            statusNote = "Phased enforcement: 13 Nov 2025 -> 13 Nov 2026 -> full processing rules on 13 May 2027."
        ),
        IndianStatuteEntry(
            statute = "IT Act, 2000 & IT (SPDI) Rules, 2011",
            applicability = "Reasonable security practices, encryption/PIN hashing, zero storage of card/UPI credentials.",
            statusNote = "Active now during DPDP transition; enforced via FLAG_SECURE, PBKDF2 PINs & Firestore Rules."
        ),
        IndianStatuteEntry(
            statute = "Advocates Act, 1961 & BCI Rules, 1975 (Rule 36)",
            applicability = "Prohibits advocate advertising, solicitation, paid rankings, lead selling & referral commissions.",
            statusNote = "P0 Launch Gate: Paid ranking, public ratings & agent commissions locked OFF by default."
        ),
        IndianStatuteEntry(
            statute = "IT Intermediary Rules, 2021 (2026 Amended)",
            applicability = "Grievance Officer appointment, 24-hour acknowledgement & 7-day complaint resolution SLA.",
            statusNote = "Implemented via 3-track Grievance Redressal Center & Admin SLA moderation."
        ),
        IndianStatuteEntry(
            statute = "Consumer Protection Act, 2019 & E-Commerce Rules, 2020",
            applicability = "Transparent fee disclosures, refund/cancellation policies, 48-hr ack & 30-day redressal.",
            statusNote = "Implemented via explicit Policies, GST Invoices, Credit Notes & Grievance Ticket IDs."
        ),
        IndianStatuteEntry(
            statute = "CERT-In Directions, 2022",
            applicability = "6-hour cyber incident reporting, 180-day ICT log retention & NTP time synchronization.",
            statusNote = "Immutable server-timestamped /audit_logs with HIGH-severity alerting & response playbook."
        ),
        IndianStatuteEntry(
            statute = "RBI Payment Aggregator Master Directions (Nov 2026)",
            applicability = "Real payments must run via RBI-authorized PA with server webhooks; no unauthorized fund pooling.",
            statusNote = "App runs in Sandbox Testing Mode (₹0 real charge) until RBI-PA backend webhook integration."
        ),
        IndianStatuteEntry(
            statute = "GST Act, 2017 (SAC 998211)",
            applicability = "Tax invoices, credit notes & marketplace tax compliance verified with a Chartered Accountant.",
            statusNote = "Itemized GST/RCM breakdown & Credit Note generation active in Escrow Payment Hub."
        )
    )

    val masterComplianceAudit: List<ComplianceAuditItem> = listOf(
        ComplianceAuditItem("Phase 1 — Business & BCI", "BCI Rule 36 Written Legal Opinion on Directory & Facilitation Model", "P0", false, "Mandatory external written opinion from Indian Advocate ethics counsel before public launch."),
        ComplianceAuditItem("Phase 1 — Business & BCI", "Paid Ranking, Sponsored Listings & Agent Commissions Disabled", "P0", true, "Enforced OFF by default in PlatformComplianceConfig and Admin Console."),
        ComplianceAuditItem("Phase 1 — Business & BCI", "Proprietorship / Entity Registration & CA GST Review", "P1", false, "Finalize legal entity name, official address, and CA review of SAC 998211 & TDS."),
        ComplianceAuditItem("Phase 2 — 12 Legal Pages", "All 12 India-Specific Legal Policies Available In-App", "P0", true, "Privacy, Terms, Advocate, Client, Disclaimer, Refund, Cancellation, Deletion, Consent, Grievance, Payment & Community Rules bundled in-app."),
        ComplianceAuditItem("Phase 3 — DPDP Protection", "Itemized Consent Ledger (/consents) & Withdrawal Controls", "P0", true, "Versioned consent records stored in Firestore with one-tap withdrawal in Consent Manager."),
        ComplianceAuditItem("Phase 3 — DPDP Protection", "Attorney–Client Chat & Case Docs Excluded from Default Admin Read", "P0", true, "Firestore Security Rules block Admin default reads on /messages and /documents."),
        ComplianceAuditItem("Phase 3 — DPDP Protection", "In-App DPDP Account Deletion + External Email Deletion Flow", "P0", true, "Instant in-app deletion in Settings plus published officer email for external requests."),
        ComplianceAuditItem("Phase 4 — Technical Security", "Zero-Trust Firestore Rules + Automated Emulator Unit Tests", "P0", true, "Default-deny rules tested across 9 security suites with participant & role isolation."),
        ComplianceAuditItem("Phase 4 — Technical Security", "Screenshot Shield (FLAG_SECURE), App Vault Lock & PBKDF2 Payment PIN", "P0", true, "Hardware-backed biometric lock, salted PBKDF2 PINs, and screenshot protection active."),
        ComplianceAuditItem("Phase 4 — Technical Security", "Zero Broad Storage Permissions (Photo Picker & SAF Only)", "P1", true, "Manifest contains no READ_EXTERNAL_STORAGE / READ_MEDIA_* / Always-Allow Location."),
        ComplianceAuditItem("Phase 5 — Payment & RBI", "Sandbox Escrow Mode (₹0 Real Charge) + SHA-256 Ledger Chain", "P0", true, "Safe testing workflow active; live payments require RBI-authorized PA + server webhook."),
        ComplianceAuditItem("Phase 5 — Payment & RBI", "RBI-Authorized Payment Aggregator & Server Webhook Verification", "P0", false, "Complete PA agreement & deploy trusted Cloud Functions webhook before accepting real INR."),
        ComplianceAuditItem("Phase 6 — Play Store & CERT-In", "3-Track Grievance Redressal Center (24h/48h Ack, 7d/30d SLA)", "P1", true, "Live ticket tracking for Client, Advocate & Data Privacy/Security grievances."),
        ComplianceAuditItem("Phase 6 — Play Store & CERT-In", "Publish Public HTTPS Privacy Policy & Account Deletion Web URLs", "P1", false, "Host exported policy text on your public HTTPS domain for Google Play Console & Data Safety Form.")
    )
}
