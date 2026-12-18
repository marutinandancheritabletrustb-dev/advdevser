package com.example.core

/**
 * Official Supreme Court of India 2025 New Case Categorization Framework subject categories
 * (effective 21 April 2025, sci.gov.in), BNS/BNSS/BSA <-> IPC/CrPC/IEA cross-reference,
 * 16-digit eCourts CNR validator/decoder, and State-specific High Court case code directory.
 */

data class SciSubjectCategory(
    val code: String,
    val title: String,
    val shortTitle: String,
    val supportsPil: Boolean = true,
    val keywords: List<String> = emptyList()
) {
    val pilCode: String get() = "${code}P"
    fun formattedCode(isPil: Boolean): String = if (isPil && supportsPil) pilCode else code
}

data class NewCriminalLawMapping(
    val topic: String,
    val newLaw: String, // BNS / BNSS / BSA (2023)
    val legacyLaw: String, // IPC / CrPC / IEA
    val actGroup: String // "BNSS", "BNS", "BSA"
)

data class EcourtsCnrInfo(
    val rawNormalized: String,
    val isValid: Boolean,
    val stateCode: String = "",
    val stateName: String = "",
    val isHighCourt: Boolean = false,
    val courtCode: String = "",
    val establishmentCode: String = "",
    val sequenceNumber: String = "",
    val filingYear: Int = 0,
    val errorMessage: String? = null
) {
    val summaryLabel: String
        get() = if (!isValid) {
            errorMessage ?: "Invalid 16-character CNR"
        } else {
            val courtLabel = if (isHighCourt) "High Court ($stateCode$courtCode)" else "District/Taluka Court ($stateCode$courtCode)"
            "$stateName • $courtLabel • #$sequenceNumber • $filingYear"
        }
}

data class HighCourtCodeGroup(
    val courtName: String,
    val stateMatch: String,
    val codes: List<Pair<String, String>> // Code -> Full Description
)

object EcourtsAndSciFramework {

    const val ECOURTS_SERVICES_URL = "https://services.ecourts.gov.in/"
    const val SCI_CASE_STATUS_URL = "https://www.sci.gov.in/case-status-case-no/"
    const val SCI_FRAMEWORK_URL = "https://www.sci.gov.in/new-case-categorization-framework-for-the-supreme-court-of-india-2025/"

    /**
     * Broad subject category codes aligned with the Supreme Court of India 2025 framework.
     * Supports PIL suffix ("P"), e.g. 03P, 11P, 18P.
     */
    val sciSubjectCategories: List<SciSubjectCategory> = listOf(
        SciSubjectCategory("01", "Admiralty, Maritime Laws, Ports & Shipping", "Admiralty & Maritime", keywords = listOf("port", "ship", "vessel", "cargo")),
        SciSubjectCategory("02", "Appointment of Constitutional Functionaries", "Constitutional Appointments", keywords = listOf("judge", "governor", "commissioner")),
        SciSubjectCategory("03", "Arbitration Law & ADR (Mediation / Conciliation)", "Arbitration & ADR", keywords = listOf("sec 11", "sec 34", "award", "mediation")),
        SciSubjectCategory("04", "Armed Forces & Paramilitary Forces (AFT)", "Armed Forces & AFT", keywords = listOf("army", "navy", "air force", "pension", "court martial")),
        SciSubjectCategory("05", "Banking, Finance, DRT & Insolvency (IBC)", "Banking, DRT & IBC", keywords = listOf("nclt", "sarfaesi", "npa", "bank loan", "insolvency")),
        SciSubjectCategory("06", "Company Law, SEBI, Competition & Regulatory", "Corporate & Regulatory", keywords = listOf("companies act", "merger", "sebi", "cci", "nclat")),
        SciSubjectCategory("07", "Consumer Protection & RERA Real Estate", "Consumer & RERA", keywords = listOf("ncdrc", "scdrc", "builder", "flat", "deficiency")),
        SciSubjectCategory("08", "Criminal Matters (BNS/BNSS, Bail, NDPS, PMLA)", "Criminal Matters", keywords = listOf("bail", "quashing", "ndps", "pmla", "ni 138", "fir")),
        SciSubjectCategory("09", "Direct & Indirect Taxation (Income Tax, GST, Customs)", "Taxation & GST", keywords = listOf("itat", "gstat", "cestat", "income tax", "customs")),
        SciSubjectCategory("10", "Elections & Representation of the People", "Elections", keywords = listOf("election", "mla", "mp", "panchayat")),
        SciSubjectCategory("11", "Environment, Forest, Wildlife & Pollution (NGT)", "Environment & NGT", keywords = listOf("ngt", "forest", "pollution", "coastal")),
        SciSubjectCategory("12", "Family, Matrimonial, Custody & Succession", "Family & Succession", keywords = listOf("divorce", "hma", "maintenance", "dv", "custody")),
        SciSubjectCategory("13", "Labour, Industrial & Govt. Service Matters (CAT)", "Labour & Service", keywords = listOf("cat", "termination", "pension", "gratuity", "pf")),
        SciSubjectCategory("14", "Land Acquisition, Property & Rent Control", "Land & Property", keywords = listOf("lar", "eviction", "title", "sale deed", "partition")),
        SciSubjectCategory("15", "Motor Accident Compensation (MACT) & Torts", "MACT & Torts", keywords = listOf("macp", "road accident", "insurance claim")),
        SciSubjectCategory("16", "Ordinary Civil Matters (Contracts, Suits, Recovery)", "Ordinary Civil", keywords = listOf("rcs", "scs", "injunction", "recovery", "commercial")),
        SciSubjectCategory("17", "Intellectual Property Rights (IPR) & Cyber Law", "IPR & Cyber", keywords = listOf("trademark", "patent", "copyright", "it act", "cyber fraud")),
        SciSubjectCategory("18", "Constitutional, Fundamental Rights & Public Law", "Constitutional & Rights", keywords = listOf("article 32", "article 226", "habeas corpus", "mandamus", "pil"))
    )

    fun findSciCategory(codeOrPil: String?): SciSubjectCategory? {
        if (codeOrPil.isNullOrBlank()) return null
        val cleaned = codeOrPil.trim().uppercase().removeSuffix("P").padStart(2, '0')
        return sciSubjectCategories.firstOrNull { it.code == cleaned }
    }

    fun formatSciBadge(code: String?, isPil: Boolean?): String? {
        val cat = findSciCategory(code) ?: return if (isPil == true) "PIL" else null
        val finalCode = cat.formattedCode(isPil == true || code?.uppercase()?.endsWith("P") == true)
        return "SC-$finalCode • ${cat.shortTitle}"
    }

    /**
     * Quick cross-reference between India's new criminal laws (BNS, BNSS, BSA 2023)
     * and legacy statutes (IPC, CrPC, IEA) for lawyers and litigants.
     */
    val criminalLawMappings: List<NewCriminalLawMapping> = listOf(
        NewCriminalLawMapping("Regular Bail (Magistrate / Sessions / HC)", "Sec. 480 / 483 BNSS", "Sec. 437 / 439 CrPC", "BNSS"),
        NewCriminalLawMapping("Anticipatory Bail (Pre-Arrest)", "Sec. 482 BNSS", "Sec. 438 CrPC", "BNSS"),
        NewCriminalLawMapping("FIR Quashing / Inherent Powers", "Sec. 528 BNSS", "Sec. 482 CrPC", "BNSS"),
        NewCriminalLawMapping("Maintenance (Spouse, Children, Parents)", "Sec. 144 BNSS", "Sec. 125 CrPC", "BNSS"),
        NewCriminalLawMapping("Zero FIR / E-FIR Registration", "Sec. 173 BNSS", "Sec. 154 CrPC", "BNSS"),
        NewCriminalLawMapping("Criminal Revision", "Sec. 438–442 BNSS", "Sec. 397–401 CrPC", "BNSS"),
        NewCriminalLawMapping("Transfer Petition (Criminal)", "Sec. 446 BNSS", "Sec. 406 CrPC", "BNSS"),
        NewCriminalLawMapping("Murder", "Sec. 103 BNS", "Sec. 302 IPC", "BNS"),
        NewCriminalLawMapping("Cheating & Financial Fraud", "Sec. 318 BNS", "Sec. 420 IPC", "BNS"),
        NewCriminalLawMapping("Cruelty / Dowry Harassment", "Sec. 85 BNS", "Sec. 498A IPC", "BNS"),
        NewCriminalLawMapping("Criminal Breach of Trust", "Sec. 316 BNS", "Sec. 406 IPC", "BNS"),
        NewCriminalLawMapping("Criminal Intimidation", "Sec. 351 BNS", "Sec. 506 IPC", "BNS"),
        NewCriminalLawMapping("Criminal Conspiracy", "Sec. 61 BNS", "Sec. 120B IPC", "BNS"),
        NewCriminalLawMapping("Defamation", "Sec. 356 BNS", "Sec. 499 / 500 IPC", "BNS"),
        NewCriminalLawMapping("Electronic / Digital Evidence Certificate", "Sec. 63 BSA", "Sec. 65B IEA", "BSA")
    )

    fun searchCriminalLawMappings(query: String, actFilter: String = "ALL"): List<NewCriminalLawMapping> {
        val q = query.trim().lowercase()
        return criminalLawMappings.filter { m ->
            val matchesAct = actFilter == "ALL" || m.actGroup.equals(actFilter, ignoreCase = true)
            val matchesQuery = q.isEmpty() ||
                m.topic.lowercase().contains(q) ||
                m.newLaw.lowercase().contains(q) ||
                m.legacyLaw.lowercase().contains(q) ||
                m.actGroup.lowercase().contains(q)
            matchesAct && matchesQuery
        }
    }

    /**
     * State-specific High Court filing codes commonly used on eCourts & High Court portals.
     */
    val stateHighCourtCodes: List<HighCourtCodeGroup> = listOf(
        HighCourtCodeGroup(
            courtName = "Gujarat High Court",
            stateMatch = "Gujarat",
            codes = listOf(
                "SCA" to "Special Civil Application (Art. 226/227)",
                "SCR.A" to "Special Criminal Application",
                "CR.MA" to "Criminal Misc. Application (Bail / Quashing)",
                "CR.A" to "Criminal Appeal",
                "CR.RA" to "Criminal Revision Application",
                "FA" to "First Appeal (Civil)",
                "SA" to "Second Appeal (Sec. 100 CPC)",
                "LPA" to "Letters Patent Appeal",
                "MCA" to "Misc. Civil Application",
                "AO" to "Appeal from Order",
                "ARBI.P" to "Arbitration Petition",
                "TAXAP" to "Tax Appeal"
            )
        ),
        HighCourtCodeGroup(
            courtName = "Bombay High Court",
            stateMatch = "Maharashtra",
            codes = listOf(
                "WP" to "Writ Petition (Civil / Criminal)",
                "APEAL" to "Criminal Appeal",
                "ABA" to "Anticipatory Bail Application",
                "BA" to "Bail Application",
                "APL" to "Criminal Application (Quashing / 528 BNSS)",
                "FA" to "First Appeal",
                "SA" to "Second Appeal",
                "CARBP" to "Commercial Arbitration Petition",
                "COMS" to "Commercial Suit (Original Side)"
            )
        ),
        HighCourtCodeGroup(
            courtName = "Delhi High Court",
            stateMatch = "Delhi",
            codes = listOf(
                "W.P.(C)" to "Writ Petition (Civil)",
                "W.P.(CRL)" to "Writ Petition (Criminal)",
                "CRL.M.C." to "Criminal Misc. Case (Quashing)",
                "BAIL APPLN." to "Bail Application",
                "CS(OS)" to "Civil Suit (Original Side)",
                "CS(COMM)" to "Commercial Suit (Original Side)",
                "RFA" to "Regular First Appeal",
                "RSA" to "Regular Second Appeal",
                "ARB.P." to "Arbitration Petition (Sec. 11)",
                "O.M.P." to "Arbitration Award Challenge (Sec. 34)"
            )
        ),
        HighCourtCodeGroup(
            courtName = "Karnataka High Court",
            stateMatch = "Karnataka",
            codes = listOf(
                "WP" to "Writ Petition",
                "CRL.P" to "Criminal Petition (Bail / Quashing)",
                "RFA" to "Regular First Appeal",
                "RSA" to "Regular Second Appeal",
                "MFA" to "Misc. First Appeal (MACT)",
                "CMP" to "Civil Misc. Petition (Arbitration)"
            )
        ),
        HighCourtCodeGroup(
            courtName = "Madras High Court",
            stateMatch = "Tamil Nadu",
            codes = listOf(
                "W.P." to "Writ Petition",
                "CRL.O.P." to "Criminal Original Petition",
                "CRL.RC" to "Criminal Revision Case",
                "A.S." to "Appeal Suit",
                "S.A." to "Second Appeal",
                "C.M.A." to "Civil Misc. Appeal"
            )
        ),
        HighCourtCodeGroup(
            courtName = "Allahabad High Court",
            stateMatch = "Uttar Pradesh",
            codes = listOf(
                "WRIT-C" to "Writ Petition (Civil Misc.)",
                "A482" to "Application u/s 482 / 528 BNSS",
                "BAIL" to "Criminal Misc. Bail Application",
                "FAFO" to "First Appeal from Order",
                "SA" to "Second Appeal",
                "CRLP" to "Criminal Misc. Writ Petition"
            )
        ),
        HighCourtCodeGroup(
            courtName = "Supreme Court of India",
            stateMatch = "India",
            codes = listOf(
                "SLP(C)" to "Special Leave Petition (Civil)",
                "SLP(Crl.)" to "Special Leave Petition (Criminal)",
                "W.P.(C)" to "Writ Petition (Civil - Art. 32)",
                "W.P.(Crl.)" to "Writ Petition (Criminal)",
                "C.A." to "Civil Appeal",
                "Crl.A." to "Criminal Appeal",
                "T.P.(C)" to "Transfer Petition (Civil)",
                "R.P.(C)" to "Review Petition (Civil)"
            )
        )
    )

    fun courtCodesForState(stateName: String): HighCourtCodeGroup {
        val norm = stateName.trim().lowercase()
        return stateHighCourtCodes.firstOrNull { norm.contains(it.stateMatch.lowercase()) }
            ?: stateHighCourtCodes.last() // Fallback to Supreme Court codes
    }

    private val ecourtsStateCodes: Map<String, String> = mapOf(
        "AN" to "Andaman & Nicobar",
        "AP" to "Andhra Pradesh",
        "AR" to "Arunachal Pradesh",
        "AS" to "Assam",
        "BR" to "Bihar",
        "CG" to "Chhattisgarh",
        "CH" to "Chandigarh",
        "DL" to "Delhi",
        "DN" to "DNH & Daman and Diu",
        "GA" to "Goa",
        "GJ" to "Gujarat",
        "HP" to "Himachal Pradesh",
        "HR" to "Haryana",
        "JH" to "Jharkhand",
        "JK" to "Jammu & Kashmir",
        "KA" to "Karnataka",
        "KL" to "Kerala",
        "LA" to "Ladakh",
        "LD" to "Lakshadweep",
        "MH" to "Maharashtra",
        "ML" to "Meghalaya",
        "MN" to "Manipur",
        "MP" to "Madhya Pradesh",
        "MZ" to "Mizoram",
        "NL" to "Nagaland",
        "OD" to "Odisha",
        "OR" to "Odisha",
        "PB" to "Punjab",
        "PY" to "Puducherry",
        "RJ" to "Rajasthan",
        "SK" to "Sikkim",
        "TG" to "Telangana",
        "TN" to "Tamil Nadu",
        "TR" to "Tripura",
        "TS" to "Telangana",
        "UK" to "Uttarakhand",
        "UP" to "Uttar Pradesh",
        "WB" to "West Bengal",
        "SC" to "Supreme Court of India"
    )

    private val cnrRegex = Regex("^([A-Z]{2})([A-Z0-9]{2})([A-Z0-9]{2})(\\d{6})(\\d{4})$")

    /**
     * Validates and decodes an official 16-character eCourts CNR number.
     * Example High Court CNR: GJHC240012342025
     * Example District Court CNR: GJSR010045672025
     */
    fun parseCnr(raw: String): EcourtsCnrInfo {
        val cleaned = raw.trim().uppercase().replace(Regex("[\\s-]"), "")
        if (cleaned.isEmpty()) {
            return EcourtsCnrInfo(cleaned, false, errorMessage = "Enter a 16-character eCourts CNR number.")
        }
        if (cleaned.length != 16) {
            return EcourtsCnrInfo(
                cleaned,
                false,
                errorMessage = "CNR must be exactly 16 characters (currently ${cleaned.length})."
            )
        }
        val match = cnrRegex.matchEntire(cleaned)
            ?: return EcourtsCnrInfo(
                cleaned,
                false,
                errorMessage = "Invalid CNR format. Example: GJHC240012342025 or GJSR010045672025"
            )

        val (stateCode, courtCode, estCode, seq, yearStr) = match.destructured
        val year = yearStr.toIntOrNull() ?: 0
        if (year !in 1950..2035) {
            return EcourtsCnrInfo(
                cleaned,
                false,
                errorMessage = "Filing year '$yearStr' in CNR must be between 1950 and 2035."
            )
        }
        val stateName = ecourtsStateCodes[stateCode]
            ?: return EcourtsCnrInfo(
                cleaned,
                false,
                errorMessage = "Unknown state prefix '$stateCode' in CNR."
            )

        return EcourtsCnrInfo(
            rawNormalized = cleaned,
            isValid = true,
            stateCode = stateCode,
            stateName = stateName,
            isHighCourt = courtCode == "HC",
            courtCode = courtCode,
            establishmentCode = estCode,
            sequenceNumber = seq,
            filingYear = year
        )
    }
}
