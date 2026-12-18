package com.example.core

/**
 * Court tier / judicial forum taxonomy aligned with:
 * - Supreme Court of India New Case Categorization Framework (effective 21 April 2025, sci.gov.in)
 * - eCourts India High Court & District Court case type codes (services.ecourts.gov.in)
 * - Specialized Indian Tribunals & Statutory Authorities (NCLT, DRT, RERA, Consumer, CAT, AFT, NGT)
 */
enum class CourtTier(
    val shortLabel: String,
    val displayTitle: String,
    val description: String
) {
    ALL(
        shortLabel = "All Courts",
        displayTitle = "All Indian Courts & Tribunals",
        description = "Supreme Court, High Courts, District eCourts, Family & Tribunals"
    ),
    SUPREME_COURT(
        shortLabel = "Supreme Court",
        displayTitle = "Supreme Court of India (SCI)",
        description = "SLP, Writ (Art. 32), Appeals, Transfer, Review & PIL"
    ),
    HIGH_COURT(
        shortLabel = "High Courts",
        displayTitle = "High Courts (Art. 226 / Appellate)",
        description = "Writs, First/Second Appeals, Revisions, Quashing & Original Side"
    ),
    DISTRICT_COURT(
        shortLabel = "District eCourts",
        displayTitle = "District, Civil & Commercial Courts",
        description = "RCS, Commercial Suits, Execution, Land & Rent Matters"
    ),
    CRIMINAL_SPECIAL(
        shortLabel = "Criminal (BNS/BNSS)",
        displayTitle = "Criminal, Sessions & Special Courts",
        description = "Bail, Trial, Cheque Bounce (NI 138), NDPS, PMLA, Cyber & POCSO"
    ),
    FAMILY_MACT(
        shortLabel = "Family & MACT",
        displayTitle = "Family Courts & Motor Accident Claims",
        description = "Divorce, Custody, Maintenance, DV Act & MACP Claims"
    ),
    TRIBUNALS(
        shortLabel = "Tribunals",
        displayTitle = "Specialized Tribunals & Regulatory",
        description = "NCLT/IBC, RERA, DRT, Consumer, CAT, AFT, Labour, Tax & NGT"
    )
}

/**
 * A single official Indian court case type / legal matter category.
 * [storedValue] is always kept <= 80 characters to comply with Firestore validation rules.
 */
data class IndianCaseType(
    val code: String,
    val title: String,
    val tier: CourtTier,
    val parentDomain: String, // Maps cleanly to legacy broad practice areas ("Civil", "Criminal", etc.)
    val sciCategoryCode: String? = null, // Reference code from SCI / statutory classification
    val statutoryRef: String = "",
    val keywords: List<String> = emptyList(),
    val isPopular: Boolean = false
) {
    /** Compact canonical string stored in Firestore (strictly <= 80 chars). */
    val storedValue: String
        get() = "$code — $title".take(80)

    /** Concise single-line label for chips & pills. */
    val chipLabel: String
        get() = "$code • ${title.substringBefore(" (")}".take(34)

    fun matchesQuery(normalizedQuery: String): Boolean {
        if (normalizedQuery.isEmpty()) return true
        return code.lowercase().contains(normalizedQuery) ||
            title.lowercase().contains(normalizedQuery) ||
            parentDomain.lowercase().contains(normalizedQuery) ||
            statutoryRef.lowercase().contains(normalizedQuery) ||
            (sciCategoryCode?.lowercase()?.contains(normalizedQuery) == true) ||
            tier.shortLabel.lowercase().contains(normalizedQuery) ||
            keywords.any { it.lowercase().contains(normalizedQuery) }
    }
}

object IndianCaseTypeCatalog {

    val legacyDomains: List<String> = listOf(
        "Civil",
        "Criminal",
        "Family",
        "Property",
        "Corporate",
        "Tax",
        "Constitutional",
        "Labour & Service",
        "Consumer",
        "Arbitration"
    )

    val allCaseTypes: List<IndianCaseType> = listOf(
        // ==================== 1. SUPREME COURT OF INDIA (SCI) ====================
        IndianCaseType(
            code = "SLP(C)",
            title = "Special Leave Petition (Civil)",
            tier = CourtTier.SUPREME_COURT,
            parentDomain = "Civil",
            sciCategoryCode = "SC-SLP-C",
            statutoryRef = "Article 136, Constitution",
            keywords = listOf("supreme court", "slp", "civil appeal", "leave petition", "art 136"),
            isPopular = true
        ),
        IndianCaseType(
            code = "SLP(Crl.)",
            title = "Special Leave Petition (Criminal)",
            tier = CourtTier.SUPREME_COURT,
            parentDomain = "Criminal",
            sciCategoryCode = "SC-SLP-CR",
            statutoryRef = "Article 136, Constitution",
            keywords = listOf("supreme court", "slp", "criminal", "bail", "conviction", "art 136"),
            isPopular = true
        ),
        IndianCaseType(
            code = "WP(C)",
            title = "Writ Petition (Civil)",
            tier = CourtTier.SUPREME_COURT,
            parentDomain = "Constitutional",
            sciCategoryCode = "SC-WP-C",
            statutoryRef = "Article 32 / Article 226",
            keywords = listOf("writ", "mandamus", "certiorari", "fundamental rights", "constitutional", "pil"),
            isPopular = true
        ),
        IndianCaseType(
            code = "WP(Crl.)",
            title = "Writ Petition (Criminal)",
            tier = CourtTier.SUPREME_COURT,
            parentDomain = "Constitutional",
            sciCategoryCode = "SC-WP-CR",
            statutoryRef = "Article 32 / Habeas Corpus",
            keywords = listOf("habeas corpus", "detention", "writ criminal", "fundamental rights")
        ),
        IndianCaseType(
            code = "PIL",
            title = "Public Interest Litigation",
            tier = CourtTier.SUPREME_COURT,
            parentDomain = "Constitutional",
            sciCategoryCode = "SC-P",
            statutoryRef = "Article 32 / Article 226",
            keywords = listOf("public interest", "human rights", "governance", "environment", "social justice"),
            isPopular = true
        ),
        IndianCaseType(
            code = "CA",
            title = "Civil Appeal (Supreme Court)",
            tier = CourtTier.SUPREME_COURT,
            parentDomain = "Civil",
            sciCategoryCode = "SC-CA",
            statutoryRef = "Article 133 / Statutory Appeal",
            keywords = listOf("civil appeal", "supreme court appeal", "high court decree")
        ),
        IndianCaseType(
            code = "CRLA",
            title = "Criminal Appeal (SC / HC)",
            tier = CourtTier.SUPREME_COURT,
            parentDomain = "Criminal",
            sciCategoryCode = "SC-CRLA",
            statutoryRef = "Article 134 / BNSS",
            keywords = listOf("criminal appeal", "acquittal", "conviction", "life imprisonment")
        ),
        IndianCaseType(
            code = "TP(C)",
            title = "Transfer Petition (Civil)",
            tier = CourtTier.SUPREME_COURT,
            parentDomain = "Family",
            sciCategoryCode = "SC-TP-C",
            statutoryRef = "Art. 139A / Sec. 25 CPC",
            keywords = listOf("transfer petition", "divorce transfer", "inter state", "matrimonial transfer"),
            isPopular = true
        ),
        IndianCaseType(
            code = "TP(Crl.)",
            title = "Transfer Petition (Criminal)",
            tier = CourtTier.SUPREME_COURT,
            parentDomain = "Criminal",
            sciCategoryCode = "SC-TP-CR",
            statutoryRef = "Sec. 446 BNSS / 406 CrPC",
            keywords = listOf("transfer criminal", "trial transfer", "inter state")
        ),
        IndianCaseType(
            code = "RP(C)",
            title = "Review Petition (Civil)",
            tier = CourtTier.SUPREME_COURT,
            parentDomain = "Civil",
            sciCategoryCode = "SC-RP-C",
            statutoryRef = "Article 137, Constitution",
            keywords = listOf("review petition", "sc judgment review")
        ),
        IndianCaseType(
            code = "RP(Crl.)",
            title = "Review Petition (Criminal)",
            tier = CourtTier.SUPREME_COURT,
            parentDomain = "Criminal",
            sciCategoryCode = "SC-RP-CR",
            statutoryRef = "Article 137, Constitution",
            keywords = listOf("review criminal", "sentence review")
        ),
        IndianCaseType(
            code = "CP(C)",
            title = "Contempt Petition (Civil)",
            tier = CourtTier.SUPREME_COURT,
            parentDomain = "Constitutional",
            sciCategoryCode = "SC-CP-C",
            statutoryRef = "Art. 129/215 / Contempt Act 1971",
            keywords = listOf("contempt of court", "disobedience", "order compliance")
        ),
        IndianCaseType(
            code = "CP(Crl.)",
            title = "Contempt Petition (Criminal)",
            tier = CourtTier.SUPREME_COURT,
            parentDomain = "Criminal",
            sciCategoryCode = "SC-CP-CR",
            statutoryRef = "Contempt of Courts Act, 1971",
            keywords = listOf("criminal contempt", "court scandalising")
        ),
        IndianCaseType(
            code = "Cur.P",
            title = "Curative Petition",
            tier = CourtTier.SUPREME_COURT,
            parentDomain = "Constitutional",
            sciCategoryCode = "SC-CUR",
            statutoryRef = "SC Rules Order XLVIII",
            keywords = listOf("curative", "final remedy", "after review")
        ),
        IndianCaseType(
            code = "MA",
            title = "Miscellaneous Application (SC)",
            tier = CourtTier.SUPREME_COURT,
            parentDomain = "Civil",
            sciCategoryCode = "SC-MA",
            statutoryRef = "SC Rules / Clarification",
            keywords = listOf("clarification", "extension of time", "modification", "direction")
        ),
        IndianCaseType(
            code = "EL.P",
            title = "Election Petition",
            tier = CourtTier.SUPREME_COURT,
            parentDomain = "Constitutional",
            sciCategoryCode = "SC-EL",
            statutoryRef = "RP Act, 1951",
            keywords = listOf("election dispute", "mla", "mp", "panchayat", "disqualification")
        ),
        IndianCaseType(
            code = "ADML",
            title = "Admiralty & Maritime Suit",
            tier = CourtTier.SUPREME_COURT,
            parentDomain = "Corporate",
            sciCategoryCode = "01",
            statutoryRef = "Admiralty Act, 2017",
            keywords = listOf("shipping", "port", "vessel arrest", "cargo", "maritime")
        ),

        // ==================== 2. HIGH COURTS (ART. 226 / APPELLATE) ====================
        IndianCaseType(
            code = "SCA / WPC",
            title = "High Court Writ (Civil / Art. 226)",
            tier = CourtTier.HIGH_COURT,
            parentDomain = "Constitutional",
            sciCategoryCode = "HC-WP-C",
            statutoryRef = "Article 226 / 227 Constitution",
            keywords = listOf("sca", "special civil application", "gujarat hc", "writ", "article 226", "article 227"),
            isPopular = true
        ),
        IndianCaseType(
            code = "RFA / FA",
            title = "First Appeal (Civil)",
            tier = CourtTier.HIGH_COURT,
            parentDomain = "Civil",
            sciCategoryCode = "HC-FA",
            statutoryRef = "Sec. 96 CPC / Order XLI",
            keywords = listOf("regular first appeal", "first appeal", "civil decree", "cfa", "as")
        ),
        IndianCaseType(
            code = "RSA / SA",
            title = "Second Appeal (Civil)",
            tier = CourtTier.HIGH_COURT,
            parentDomain = "Civil",
            sciCategoryCode = "HC-SA",
            statutoryRef = "Sec. 100 CPC",
            keywords = listOf("second appeal", "substantial question of law", "rsa")
        ),
        IndianCaseType(
            code = "LPA",
            title = "Letters Patent Appeal",
            tier = CourtTier.HIGH_COURT,
            parentDomain = "Constitutional",
            sciCategoryCode = "HC-LPA",
            statutoryRef = "Division Bench Appeal",
            keywords = listOf("lpa", "division bench", "intra court appeal")
        ),
        IndianCaseType(
            code = "CRP",
            title = "Civil Revision Petition",
            tier = CourtTier.HIGH_COURT,
            parentDomain = "Civil",
            sciCategoryCode = "HC-CRP",
            statutoryRef = "Sec. 115 CPC",
            keywords = listOf("revision", "cra", "civil revision", "jurisdictional error")
        ),
        IndianCaseType(
            code = "AO",
            title = "Appeal from Order (Civil Misc.)",
            tier = CourtTier.HIGH_COURT,
            parentDomain = "Civil",
            sciCategoryCode = "HC-AO",
            statutoryRef = "Order XLIII CPC",
            keywords = listOf("injunction appeal", "stay order", "ao", "cma", "interim relief")
        ),
        IndianCaseType(
            code = "CR.MA",
            title = "FIR Quashing / Criminal Misc.",
            tier = CourtTier.HIGH_COURT,
            parentDomain = "Criminal",
            sciCategoryCode = "HC-CRMA",
            statutoryRef = "Sec. 528 BNSS / 482 CrPC",
            keywords = listOf("quashing", "482 crpc", "528 bnss", "fir quash", "consent quashing", "crma"),
            isPopular = true
        ),
        IndianCaseType(
            code = "CR.RA",
            title = "Criminal Revision Application",
            tier = CourtTier.HIGH_COURT,
            parentDomain = "Criminal",
            sciCategoryCode = "HC-CRRA",
            statutoryRef = "Sec. 438-442 BNSS / 397 CrPC",
            keywords = listOf("criminal revision", "crr", "crlrc", "discharge revision")
        ),
        IndianCaseType(
            code = "CS(OS)",
            title = "High Court Original Civil Suit",
            tier = CourtTier.HIGH_COURT,
            parentDomain = "Civil",
            sciCategoryCode = "HC-CSOS",
            statutoryRef = "HC Original Side Rules",
            keywords = listOf("original side", "delhi hc", "bombay hc", "high value suit")
        ),
        IndianCaseType(
            code = "Arb.P",
            title = "Arbitration & ADR Petition",
            tier = CourtTier.HIGH_COURT,
            parentDomain = "Arbitration",
            sciCategoryCode = "03",
            statutoryRef = "Arbitration & Conciliation Act 1996",
            keywords = listOf("arbitration", "sec 11", "sec 34", "sec 37", "sec 9", "award challenge", "mediation"),
            isPopular = true
        ),
        IndianCaseType(
            code = "TAX.A",
            title = "Tax Appeal (Income Tax / GST)",
            tier = CourtTier.HIGH_COURT,
            parentDomain = "Tax",
            sciCategoryCode = "HC-TAX",
            statutoryRef = "Sec. 260A IT Act / CGST Act",
            keywords = listOf("tax appeal", "income tax", "gst", "customs", "excise")
        ),

        // ==================== 3. DISTRICT, CIVIL & COMMERCIAL COURTS (eCourts) ====================
        IndianCaseType(
            code = "RCS / CS",
            title = "Regular Civil Suit",
            tier = CourtTier.DISTRICT_COURT,
            parentDomain = "Civil",
            sciCategoryCode = "DC-RCS",
            statutoryRef = "Civil Procedure Code (CPC)",
            keywords = listOf("civil suit", "title", "injunction", "declaration", "partition", "recovery"),
            isPopular = true
        ),
        IndianCaseType(
            code = "SCS",
            title = "Special Civil Suit",
            tier = CourtTier.DISTRICT_COURT,
            parentDomain = "Property",
            sciCategoryCode = "DC-SCS",
            statutoryRef = "Specific Relief / Civil Courts Act",
            keywords = listOf("special civil suit", "property dispute", "specific performance", "sale deed"),
            isPopular = true
        ),
        IndianCaseType(
            code = "OS",
            title = "Original Suit (Property / Money)",
            tier = CourtTier.DISTRICT_COURT,
            parentDomain = "Property",
            sciCategoryCode = "DC-OS",
            statutoryRef = "Civil Courts Act / CPC",
            keywords = listOf("original suit", "possession", "boundary", "easement", "land dispute")
        ),
        IndianCaseType(
            code = "Comm.S",
            title = "Commercial Suit",
            tier = CourtTier.DISTRICT_COURT,
            parentDomain = "Corporate",
            sciCategoryCode = "DC-COMM",
            statutoryRef = "Commercial Courts Act, 2015",
            keywords = listOf("commercial dispute", "contract breach", "partnership", "business recovery", "trade"),
            isPopular = true
        ),
        IndianCaseType(
            code = "EP / Darkhast",
            title = "Execution Petition (Decree)",
            tier = CourtTier.DISTRICT_COURT,
            parentDomain = "Civil",
            sciCategoryCode = "DC-EP",
            statutoryRef = "Order XXI CPC",
            keywords = listOf("darkhast", "execution", "decree enforcement", "attachment", "warrant")
        ),
        IndianCaseType(
            code = "LAR",
            title = "Land Acquisition Reference",
            tier = CourtTier.DISTRICT_COURT,
            parentDomain = "Property",
            sciCategoryCode = "DC-LAR",
            statutoryRef = "RFCTLARR Act, 2013",
            keywords = listOf("land acquisition", "compensation", "highway", "government land")
        ),
        IndianCaseType(
            code = "Rent Suit",
            title = "Rent Control & Eviction Suit",
            tier = CourtTier.DISTRICT_COURT,
            parentDomain = "Property",
            sciCategoryCode = "DC-RENT",
            statutoryRef = "State Rent Control / Tenancy Act",
            keywords = listOf("eviction", "landlord", "tenant", "lease", "rent dispute", "shop")
        ),
        IndianCaseType(
            code = "Probate",
            title = "Succession, Will & Probate",
            tier = CourtTier.DISTRICT_COURT,
            parentDomain = "Property",
            sciCategoryCode = "DC-PROB",
            statutoryRef = "Indian Succession Act, 1925",
            keywords = listOf("will", "probate", "succession certificate", "legal heir", "varsai", "estate")
        ),
        IndianCaseType(
            code = "Summary",
            title = "Summary Money Recovery Suit",
            tier = CourtTier.DISTRICT_COURT,
            parentDomain = "Civil",
            sciCategoryCode = "DC-SUM",
            statutoryRef = "Order XXXVII CPC",
            keywords = listOf("summary suit", "money recovery", "invoice", "loan recovery", "promissory note")
        ),
        IndianCaseType(
            code = "Caveat",
            title = "Caveat Application",
            tier = CourtTier.DISTRICT_COURT,
            parentDomain = "Civil",
            sciCategoryCode = "DC-CAV",
            statutoryRef = "Sec. 148A CPC",
            keywords = listOf("caveat", "ex parte stay", "notice before order")
        ),

        // ==================== 4. CRIMINAL, SESSIONS & SPECIAL COURTS (BNS/BNSS) ====================
        IndianCaseType(
            code = "BA",
            title = "Regular Bail Application",
            tier = CourtTier.CRIMINAL_SPECIAL,
            parentDomain = "Criminal",
            sciCategoryCode = "CR-BA",
            statutoryRef = "Sec. 480 / 483 BNSS (437/439 CrPC)",
            keywords = listOf("bail", "regular bail", "default bail", "interim bail", "custody"),
            isPopular = true
        ),
        IndianCaseType(
            code = "ABA",
            title = "Anticipatory Bail Application",
            tier = CourtTier.CRIMINAL_SPECIAL,
            parentDomain = "Criminal",
            sciCategoryCode = "CR-ABA",
            statutoryRef = "Sec. 482 BNSS (438 CrPC)",
            keywords = listOf("anticipatory bail", "pre arrest bail", "arrest protection", "aba"),
            isPopular = true
        ),
        IndianCaseType(
            code = "NI 138",
            title = "Cheque Bounce Case (Sec. 138)",
            tier = CourtTier.CRIMINAL_SPECIAL,
            parentDomain = "Criminal",
            sciCategoryCode = "CR-NI138",
            statutoryRef = "Negotiable Instruments Act, 1881",
            keywords = listOf("cheque bounce", "138", "ni act", "dishonoured cheque", "legal notice"),
            isPopular = true
        ),
        IndianCaseType(
            code = "CC",
            title = "Criminal Trial / Magistrate Case",
            tier = CourtTier.CRIMINAL_SPECIAL,
            parentDomain = "Criminal",
            sciCategoryCode = "CR-CC",
            statutoryRef = "BNS / BNSS 2023 (IPC / CrPC)",
            keywords = listOf("calendar case", "fir", "chargesheet", "jmfc", "magistrate", "trial", "bns")
        ),
        IndianCaseType(
            code = "SC",
            title = "Sessions Trial Case",
            tier = CourtTier.CRIMINAL_SPECIAL,
            parentDomain = "Criminal",
            sciCategoryCode = "CR-SC",
            statutoryRef = "Court of Session (BNSS / BNS)",
            keywords = listOf("sessions case", "serious offence", "302", "103 bns", "murder", "robbery")
        ),
        IndianCaseType(
            code = "NDPS",
            title = "NDPS Special Narcotics Case",
            tier = CourtTier.CRIMINAL_SPECIAL,
            parentDomain = "Criminal",
            sciCategoryCode = "CR-NDPS",
            statutoryRef = "NDPS Act, 1985",
            keywords = listOf("ndps", "narcotics", "drugs", "commercial quantity", "bail ndps")
        ),
        IndianCaseType(
            code = "PMLA / ED",
            title = "Money Laundering (ED / PMLA)",
            tier = CourtTier.CRIMINAL_SPECIAL,
            parentDomain = "Criminal",
            sciCategoryCode = "CR-PMLA",
            statutoryRef = "PMLA, 2002",
            keywords = listOf("pmla", "ed", "enforcement directorate", "money laundering", "attachment", "economic offence")
        ),
        IndianCaseType(
            code = "PC Act",
            title = "Anti-Corruption / CBI / ACB",
            tier = CourtTier.CRIMINAL_SPECIAL,
            parentDomain = "Criminal",
            sciCategoryCode = "CR-PCA",
            statutoryRef = "Prevention of Corruption Act, 1988",
            keywords = listOf("acb", "cbi", "bribery", "corruption", "trap case", "special judge")
        ),
        IndianCaseType(
            code = "POCSO",
            title = "POCSO Special Court Trial",
            tier = CourtTier.CRIMINAL_SPECIAL,
            parentDomain = "Criminal",
            sciCategoryCode = "CR-POCSO",
            statutoryRef = "POCSO Act, 2012",
            keywords = listOf("pocso", "child protection", "special court")
        ),
        IndianCaseType(
            code = "Cyber",
            title = "Cyber Crime & IT Act Fraud",
            tier = CourtTier.CRIMINAL_SPECIAL,
            parentDomain = "Criminal",
            sciCategoryCode = "CR-IT",
            statutoryRef = "IT Act, 2000 & BNS",
            keywords = listOf("cyber fraud", "upi scam", "bank freeze", "account unfreeze", "defamation online", "hacking"),
            isPopular = true
        ),
        IndianCaseType(
            code = "ST",
            title = "Summary Trial / E-Challan",
            tier = CourtTier.CRIMINAL_SPECIAL,
            parentDomain = "Criminal",
            sciCategoryCode = "CR-ST",
            statutoryRef = "BNSS Summary / MV Act",
            keywords = listOf("summary trial", "traffic challan", "lok adalat", "fine")
        ),

        // ==================== 5. FAMILY COURTS & MACT ====================
        IndianCaseType(
            code = "HMA",
            title = "Divorce & Hindu Marriage (HMA)",
            tier = CourtTier.FAMILY_MACT,
            parentDomain = "Family",
            sciCategoryCode = "FM-HMA",
            statutoryRef = "Hindu Marriage Act, 1955",
            keywords = listOf("divorce", "mutual divorce", "hmop", "13b", "rcr", "restitution", "matrimonial"),
            isPopular = true
        ),
        IndianCaseType(
            code = "FCA",
            title = "Family Court Appeal",
            tier = CourtTier.FAMILY_MACT,
            parentDomain = "Family",
            sciCategoryCode = "FM-FCA",
            statutoryRef = "Family Courts Act, 1984 (Sec. 19)",
            keywords = listOf("family appeal", "divorce appeal", "high court matrimonial")
        ),
        IndianCaseType(
            code = "SMA",
            title = "Special Marriage Act Petition",
            tier = CourtTier.FAMILY_MACT,
            parentDomain = "Family",
            sciCategoryCode = "FM-SMA",
            statutoryRef = "Special Marriage Act, 1954",
            keywords = listOf("inter faith", "civil marriage", "court marriage", "special marriage")
        ),
        IndianCaseType(
            code = "GW",
            title = "Child Custody & Guardianship",
            tier = CourtTier.FAMILY_MACT,
            parentDomain = "Family",
            sciCategoryCode = "FM-GW",
            statutoryRef = "Guardians & Wards Act, 1890",
            keywords = listOf("child custody", "visitation", "guardian", "minor", "parenting")
        ),
        IndianCaseType(
            code = "MC 125",
            title = "Maintenance & Alimony",
            tier = CourtTier.FAMILY_MACT,
            parentDomain = "Family",
            sciCategoryCode = "FM-MC",
            statutoryRef = "Sec. 144 BNSS / 125 CrPC",
            keywords = listOf("maintenance", "alimony", "interim maintenance", "125 crpc", "144 bnss", "parents")
        ),
        IndianCaseType(
            code = "DV Act",
            title = "Domestic Violence Petition",
            tier = CourtTier.FAMILY_MACT,
            parentDomain = "Family",
            sciCategoryCode = "FM-DV",
            statutoryRef = "PWDVA, 2005",
            keywords = listOf("domestic violence", "498a", "85 bns", "protection order", "residence order", "dowry")
        ),
        IndianCaseType(
            code = "MACP / MACT",
            title = "Motor Accident Claim Petition",
            tier = CourtTier.FAMILY_MACT,
            parentDomain = "Civil",
            sciCategoryCode = "FM-MACT",
            statutoryRef = "Motor Vehicles Act, 1988",
            keywords = listOf("accident", "mact", "macp", "insurance claim", "road accident", "compensation"),
            isPopular = true
        ),
        IndianCaseType(
            code = "Adoption",
            title = "Adoption & Family Settlement",
            tier = CourtTier.FAMILY_MACT,
            parentDomain = "Family",
            sciCategoryCode = "FM-ADOPT",
            statutoryRef = "JJ Act / HAMA",
            keywords = listOf("adoption", "cara", "family partition", "gift deed")
        ),

        // ==================== 6. TRIBUNALS, CORPORATE, TAX & REGULATORY ====================
        IndianCaseType(
            code = "CP(IB) / NCLT",
            title = "Insolvency & Bankruptcy (IBC)",
            tier = CourtTier.TRIBUNALS,
            parentDomain = "Corporate",
            sciCategoryCode = "TR-IBC",
            statutoryRef = "IBC, 2016 / NCLT & NCLAT",
            keywords = listOf("nclt", "nclat", "ibc", "cirp", "liquidation", "creditor", "insolvency"),
            isPopular = true
        ),
        IndianCaseType(
            code = "Comp.P",
            title = "Company Law, Merger & M&A",
            tier = CourtTier.TRIBUNALS,
            parentDomain = "Corporate",
            sciCategoryCode = "TR-COMP",
            statutoryRef = "Companies Act, 2013",
            keywords = listOf("company law", "oppression", "mismanagement", "merger", "startup", "incorporation", "sebi")
        ),
        IndianCaseType(
            code = "RERA",
            title = "Real Estate & Builder Complaint",
            tier = CourtTier.TRIBUNALS,
            parentDomain = "Property",
            sciCategoryCode = "TR-RERA",
            statutoryRef = "RERA Act, 2016",
            keywords = listOf("rera", "builder delay", "flat refund", "possession", "gujrera", "maharera"),
            isPopular = true
        ),
        IndianCaseType(
            code = "DRT / OA",
            title = "Debt Recovery & Bank Litigation",
            tier = CourtTier.TRIBUNALS,
            parentDomain = "Corporate",
            sciCategoryCode = "TR-DRT",
            statutoryRef = "RDB Act, 1993 / DRAT",
            keywords = listOf("drt", "drat", "npa", "bank loan", "one time settlement", "ots", "recovery")
        ),
        IndianCaseType(
            code = "SARFAESI / SA",
            title = "SARFAESI / Auction Challenge",
            tier = CourtTier.TRIBUNALS,
            parentDomain = "Property",
            sciCategoryCode = "TR-SARF",
            statutoryRef = "SARFAESI Act, 2002 (Sec. 17)",
            keywords = listOf("sarfaesi", "13(2)", "13(4)", "property auction", "possession notice", "stay auction")
        ),
        IndianCaseType(
            code = "CC (Consumer)",
            title = "Consumer Dispute Complaint",
            tier = CourtTier.TRIBUNALS,
            parentDomain = "Consumer",
            sciCategoryCode = "TR-CONS",
            statutoryRef = "Consumer Protection Act, 2019",
            keywords = listOf("consumer forum", "ncdrc", "scdrc", "medical negligence", "deficiency", "insurance claim"),
            isPopular = true
        ),
        IndianCaseType(
            code = "CAT / OA",
            title = "Govt. Service & Pension (CAT)",
            tier = CourtTier.TRIBUNALS,
            parentDomain = "Labour & Service",
            sciCategoryCode = "TR-CAT",
            statutoryRef = "Administrative Tribunals Act, 1985",
            keywords = listOf("cat", "sat", "service matter", "promotion", "suspension", "pension", "transfer")
        ),
        IndianCaseType(
            code = "AFT",
            title = "Armed Forces Tribunal",
            tier = CourtTier.TRIBUNALS,
            parentDomain = "Labour & Service",
            sciCategoryCode = "04",
            statutoryRef = "Armed Forces Tribunal Act, 2007",
            keywords = listOf("army", "navy", "air force", "pension", "disability", "court martial", "aft")
        ),
        IndianCaseType(
            code = "Labour / ID",
            title = "Labour & Industrial Dispute",
            tier = CourtTier.TRIBUNALS,
            parentDomain = "Labour & Service",
            sciCategoryCode = "TR-LAB",
            statutoryRef = "Labour Codes / ID Act",
            keywords = listOf("labour court", "termination", "gratuity", "pf", "esi", "workmen compensation", "salary")
        ),
        IndianCaseType(
            code = "ITAT / GSTAT",
            title = "Income Tax, GST & Customs",
            tier = CourtTier.TRIBUNALS,
            parentDomain = "Tax",
            sciCategoryCode = "TR-TAX",
            statutoryRef = "IT Act / CGST Act / CESTAT",
            keywords = listOf("gst notice", "itat", "gstat", "cestat", "income tax", "customs", "tax audit"),
            isPopular = true
        ),
        IndianCaseType(
            code = "NGT",
            title = "Environment & Pollution (NGT)",
            tier = CourtTier.TRIBUNALS,
            parentDomain = "Constitutional",
            sciCategoryCode = "TR-NGT",
            statutoryRef = "National Green Tribunal Act, 2010",
            keywords = listOf("ngt", "pollution", "forest", "wildlife", "coastal", "environment")
        ),
        IndianCaseType(
            code = "IPR",
            title = "Trademark, Patent & Copyright",
            tier = CourtTier.TRIBUNALS,
            parentDomain = "Corporate",
            sciCategoryCode = "TR-IPR",
            statutoryRef = "Trade Marks / Patents / Copyright Acts",
            keywords = listOf("trademark", "patent", "copyright", "ipr", "brand", "passing off", "design")
        ),
        IndianCaseType(
            code = "CCI",
            title = "Competition & Antitrust Law",
            tier = CourtTier.TRIBUNALS,
            parentDomain = "Corporate",
            sciCategoryCode = "TR-CCI",
            statutoryRef = "Competition Act, 2002",
            keywords = listOf("cci", "antitrust", "cartel", "abuse of dominance", "nclat")
        )
    )

    val popularCaseTypes: List<IndianCaseType> by lazy {
        allCaseTypes.filter { it.isPopular }
    }

    val totalCount: Int
        get() = allCaseTypes.size

    fun countForTier(tier: CourtTier): Int =
        if (tier == CourtTier.ALL) allCaseTypes.size
        else allCaseTypes.count { it.tier == tier }

    fun filterCaseTypes(
        query: String,
        tier: CourtTier = CourtTier.ALL
    ): List<IndianCaseType> {
        val base = if (tier == CourtTier.ALL) allCaseTypes else allCaseTypes.filter { it.tier == tier }
        val q = query.trim().lowercase()
        if (q.isEmpty()) return base
        return base.filter { it.matchesQuery(q) }
    }

    fun findByValue(rawValue: String): IndianCaseType? {
        val norm = rawValue.trim().lowercase()
        if (norm.isEmpty()) return null
        return allCaseTypes.firstOrNull {
            it.storedValue.lowercase() == norm ||
                it.code.lowercase() == norm ||
                it.title.lowercase() == norm
        }
    }

    fun shortLabelFor(rawValue: String): String {
        val found = findByValue(rawValue)
        if (found != null) return found.code
        // If stored as "CODE — Title", return concise CODE part
        if (rawValue.contains(" — ")) return rawValue.substringBefore(" — ").trim()
        return rawValue
    }

    /**
     * Checks whether an advocate's registered `practiceAreas` matches ANY of the user's selected
     * case types/filters. Supports exact official case-type matching as well as seamless
     * fallback to legacy broad categories (e.g., "Family" matches advocates who haven't updated
     * yet to granular "HMA" / "DV Act" codes).
     */
    fun matchesAnySelection(
        advocateAreas: List<String>,
        selectedFilters: Set<String>
    ): Boolean {
        if (selectedFilters.isEmpty()) return true
        val advLower = advocateAreas.map { it.trim().lowercase() }.toSet()
        return selectedFilters.any { filter ->
            val fLower = filter.trim().lowercase()
            if (fLower in advLower) return@any true
            val caseType = findByValue(filter)
            if (caseType != null) {
                val codeLower = caseType.code.lowercase()
                val titleLower = caseType.title.lowercase()
                val domainLower = caseType.parentDomain.lowercase()
                advLower.any { advArea ->
                    advArea == codeLower ||
                        advArea == titleLower ||
                        advArea.startsWith("$codeLower ") ||
                        advArea.startsWith("$codeLower —") ||
                        advArea == domainLower
                }
            } else {
                // Legacy domain filter selected (e.g. "Civil"): match advocates with that domain OR any case type under it
                advLower.any { advArea ->
                    if (advArea == fLower || advArea.contains(fLower)) return@any true
                    val advCaseType = findByValue(advArea)
                    advCaseType?.parentDomain?.equals(filter, ignoreCase = true) == true
                }
            }
        }
    }

    /**
     * Checks whether a single `practiceArea` string (e.g., on a Case Market requirement)
     * matches any selected filter.
     */
    fun matchesSingleArea(
        itemArea: String,
        selectedFilters: Set<String>
    ): Boolean {
        if (selectedFilters.isEmpty()) return true
        return matchesAnySelection(listOf(itemArea), selectedFilters)
    }
}
