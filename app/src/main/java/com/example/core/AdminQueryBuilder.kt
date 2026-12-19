package com.example.core

import com.example.data.EnquiryStatus
import com.example.data.LegalEnquiry
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

enum class QueryCaseDomain(val label: String) {
    CIVIL("Civil"),
    CRIMINAL("Criminal"),
    BOTH("Both")
}

enum class QueryCaseStatus(val label: String) {
    PENDING("Pending"),
    DISPOSAL("Disposal"),
    ALL("All")
}

enum class DateFilterOperator(val label: String, val requiresFrom: Boolean, val requiresTo: Boolean) {
    ANY("Any Date", false, false),
    BETWEEN("Between Dates", true, true),
    ON("On Date", true, false),
    BEFORE("Before Date", true, false),
    AFTER("After Date", true, false)
}

data class AdminQueryFilter(
    val caseDomain: QueryCaseDomain = QueryCaseDomain.BOTH,
    val caseType: String = "",
    val caseStatus: QueryCaseStatus = QueryCaseStatus.PENDING,
    val district: String = "",
    val policeStation: String = "",
    val purpose: String = "",
    val subPurpose: String = "",
    val courtName: String = "",
    val lowerCourtName: String = "",
    val act: String = "",
    val advocateQuery: String = "",
    val includePartyDetails: Boolean = false,
    val delayReason: String = "",
    val filingDateOp: DateFilterOperator = DateFilterOperator.ANY,
    val filingFromIso: String = "",
    val filingToIso: String = "",
    val registrationDateOp: DateFilterOperator = DateFilterOperator.ANY,
    val registrationFromIso: String = "",
    val registrationToIso: String = "",
    val reportTitle: String = ""
)

data class AdminQueryValidationResult(
    val isValid: Boolean,
    val titleError: String? = null,
    val filingDateError: String? = null,
    val registrationDateError: String? = null
)

data class AdminQueryReportRow(
    val enquiryId: String,
    val title: String,
    val domainLabel: String,
    val caseType: String,
    val statusLabel: String,
    val rawStatusLabel: String,
    val courtName: String,
    val cnrNumber: String,
    val sciBadge: String,
    val purposeLabel: String,
    val actHint: String,
    val advocateName: String,
    val clientName: String,
    val conflictParty: String,
    val location: String,
    val filingDateIso: String,
    val registrationDateIso: String,
    val nextHearingDateIso: String,
    val delayReasonTag: String,
    val feeEstimateInr: Long
)

data class AdminQueryReportResult(
    val reportTitle: String,
    val generatedAtLabel: String,
    val filterSummary: String,
    val activeFilterChips: List<String>,
    val includePartyDetails: Boolean,
    val totalMatches: Int,
    val pendingCount: Int,
    val disposedCount: Int,
    val civilCount: Int,
    val criminalCount: Int,
    val delayedCount: Int,
    val totalFeeEstimateInr: Long,
    val rows: List<AdminQueryReportRow>,
    val columns: List<String>,
    val tableRows: List<List<String>>
)

/**
 * Pure Kotlin eCourts / CIS-style Query Builder engine for Admin Reports.
 * Filters strictly over Admin-accessible platform LegalEnquiry records
 * (never touches private advocate-only case_diary records).
 */
object AdminQueryBuilder {

    private val isoFormatter: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    val purposeToSubPurposes: Map<String, List<String>> = linkedMapOf(
        "Admission / Filing" to listOf("New Filing", "Office Objection", "Registration Check", "Notice / Summons"),
        "Pre-Trial / Appearance" to listOf("Appearance", "Written Statement", "Reply / Counter", "Vakalatnama"),
        "Evidence / Trial" to listOf("Chief Examination", "Cross Examination", "Document Marking", "Witness Summons"),
        "Arguments / Hearing" to listOf("Interim Relief / Stay", "Bail Hearing", "Final Arguments", "Rejoinder"),
        "Settlement / ADR" to listOf("Mediation", "Lok Adalat", "Scope & Terms", "Compromise Decree"),
        "Orders / Disposal" to listOf("Reserved for Orders", "Pronouncement", "Decree / Compliance", "Execution / Closed")
    )

    val purposeOptions: List<String> get() = purposeToSubPurposes.keys.toList()

    fun subPurposeOptionsFor(purpose: String): List<String> {
        if (purpose.isBlank()) return emptyList()
        return purposeToSubPurposes[purpose].orEmpty()
    }

    val delayReasonOptions: List<String> = listOf(
        "Overdue Hearing Date",
        "Awaiting Documents / Evidence",
        "Adjourned by Party",
        "Counsel Unavailable",
        "Stay Order / Pending Appeal",
        "Pending Verification / Agreement",
        "No Active Response",
        "Court / Judge on Leave"
    )

    val commonActs: List<String> = listOf(
        "BNS 2023 (Bharatiya Nyaya Sanhita)",
        "BNSS 2023 (Bharatiya Nagarik Suraksha Sanhita)",
        "BSA 2023 (Bharatiya Sakshya Adhiniyam)",
        "IPC (Indian Penal Code)",
        "CrPC (Code of Criminal Procedure)",
        "CPC (Code of Civil Procedure)",
        "Negotiable Instruments Act (Sec. 138)",
        "Hindu Marriage Act (HMA)",
        "Domestic Violence Act (DV Act)",
        "Arbitration & Conciliation Act",
        "Insolvency & Bankruptcy Code (IBC)",
        "Consumer Protection Act",
        "RERA (Real Estate Act)",
        "SARFAESI / Recovery of Debts Act",
        "Transfer of Property Act",
        "Specific Relief Act",
        "Motor Vehicles Act (MACT)",
        "Income Tax Act / GST Act",
        "IT Act & Cyber Laws",
        "NDPS / PMLA / POCSO Act",
        "Constitution of India (Art. 32 / 226)"
    )

    private val defaultCourts: List<String> = listOf(
        "Supreme Court of India",
        "Gujarat High Court",
        "Bombay High Court",
        "Delhi High Court",
        "Karnataka High Court",
        "Madras High Court",
        "Allahabad High Court",
        "District & Sessions Court",
        "City Civil Court",
        "Family Court",
        "Commercial Court",
        "Magistrate / JMFC Court",
        "NCLT / NCLAT",
        "DRT / DRAT",
        "Consumer Commission (DCDRC/SCDRC/NCDRC)",
        "RERA Authority / Tribunal",
        "Motor Accident Claims Tribunal (MACT)"
    )

    private val criminalKeywords = listOf(
        "criminal", "crl", "bail", "anticipatory", "fir", "quash", "bns", "bnss",
        "ipc", "crpc", "ni 138", "138", "cheque bounce", "ndps", "pmla", "pocso",
        "murder", "cheating", "498a", "sessions", "jmfc", "magistrate", "trial"
    )

    private val actKeywordMap: Map<String, List<String>> = mapOf(
        "BNS 2023" to listOf("bns", "103", "318", "316", "351", "85 bns", "ipc"),
        "BNSS 2023" to listOf("bnss", "480", "482", "483", "528", "144 bnss", "crpc"),
        "BSA 2023" to listOf("bsa", "63 bsa", "65b", "evidence act", "iea"),
        "IPC" to listOf("ipc", "302", "420", "406", "498a", "506", "120b"),
        "CrPC" to listOf("crpc", "437", "438", "439", "482", "125 crpc", "154"),
        "CPC" to listOf("cpc", "rcs", "scs", "order 39", "injunction", "sec 100", "civil suit"),
        "Negotiable Instruments" to listOf("ni 138", "138", "cheque", "negotiable"),
        "Hindu Marriage" to listOf("hma", "divorce", "matrimonial", "hindu marriage", "custody"),
        "Domestic Violence" to listOf("dv act", "domestic violence", "pwdva"),
        "Arbitration" to listOf("arbitrat", "adr", "mediation", "sec 11", "sec 34", "award"),
        "Insolvency" to listOf("ibc", "nclt", "nclat", "insolvency", "cirp"),
        "Consumer" to listOf("consumer", "dcdrc", "scdrc", "ncdrc", "deficiency"),
        "RERA" to listOf("rera", "builder", "flat", "real estate"),
        "SARFAESI" to listOf("sarfaesi", "drt", "drat", "npa", "bank loan"),
        "Transfer of Property" to listOf("property", "sale deed", "partition", "title", "land", "eviction"),
        "Specific Relief" to listOf("specific performance", "specific relief", "declaration", "injunction"),
        "Motor Vehicles" to listOf("mact", "macp", "motor accident", "road accident", "accident claim"),
        "Income Tax" to listOf("income tax", "gst", "itat", "gstat", "cestat", "tax", "customs"),
        "IT Act" to listOf("it act", "cyber", "online fraud", "data protection", "electronic"),
        "NDPS" to listOf("ndps", "pmla", "pocso", "narcotic", "money laundering"),
        "Constitution" to listOf("article 32", "article 226", "article 227", "writ", "pil", "habeas", "mandamus")
    )

    fun buildCourtOptions(enquiries: List<LegalEnquiry>): List<String> {
        val dynamic = enquiries.mapNotNull { it.courtName?.trim()?.takeIf(String::isNotBlank) }
        return (dynamic + defaultCourts)
            .distinctBy { it.lowercase() }
            .sortedWith(compareBy { it.lowercase() })
    }

    fun buildLowerCourtOptions(enquiries: List<LegalEnquiry>): List<String> {
        val districts = enquiries.mapNotNull { e ->
            e.district.trim().takeIf(String::isNotBlank)?.let { "District Court — $it" }
        }
        val base = listOf(
            "Trial Court / Civil Judge (Jr. Div.)",
            "Senior Civil Judge Court",
            "JMFC / Metropolitan Magistrate Court",
            "Family Court",
            "Sessions Court",
            "District Court",
            "Labour / Industrial Court",
            "Consumer District Commission"
        )
        return (districts + base)
            .distinctBy { it.lowercase() }
            .sortedWith(compareBy { it.lowercase() })
    }

    /**
     * Returns all 33 official Gujarat districts followed by any extra non-Gujarat districts
     * present in existing platform enquiries.
     */
    fun buildCriminalDistrictOptions(enquiries: List<LegalEnquiry>): List<String> {
        val gujaratSet = GujaratPoliceStationDirectory.districts.map { it.lowercase(Locale.ENGLISH) }.toSet()
        val extra = enquiries.mapNotNull { e ->
            val raw = e.district.trim()
            if (raw.isEmpty()) return@mapNotNull null
            if (GujaratPoliceStationDirectory.matchDistrict(raw) != null) return@mapNotNull null
            raw.takeIf { it.lowercase(Locale.ENGLISH) !in gujaratSet }
        }.distinctBy { it.lowercase(Locale.ENGLISH) }.sortedWith(compareBy { it.lowercase(Locale.ENGLISH) })
        return GujaratPoliceStationDirectory.districts + extra
    }

    /**
     * Normalizes a selected police station label (e.g. "Navrangpura Police Station, Ahmedabad")
     * down to its searchable core phrase (e.g. "navrangpura") for reliable matching against
     * platform matter descriptions, subjects, and court notes.
     */
    internal fun extractPoliceStationSearchTokens(policeStation: String, district: String): List<String> {
        val clean = policeStation.trim()
        if (clean.isEmpty()) return emptyList()
        val withoutDistrict = clean.substringBefore(",").trim()
        val core = withoutDistrict
            .replace(Regex("\\b(police\\s+station|p\\.?\\s*s\\.?|mahila|cyber\\s+crime)\\b", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .lowercase(Locale.ENGLISH)
        val fullName = withoutDistrict.lowercase(Locale.ENGLISH)
        val distLow = district.trim().lowercase(Locale.ENGLISH)
        return buildList {
            if (fullName.isNotBlank()) add(fullName)
            if (core.length >= 3 && core != distLow && core != fullName) add(core)
        }.distinct()
    }

    private fun matchesCriminalDistrict(enquiry: LegalEnquiry, selectedDistrict: String): Boolean {
        val target = selectedDistrict.trim()
        if (target.isEmpty()) return true
        val matchedTarget = GujaratPoliceStationDirectory.matchDistrict(target) ?: target
        val enqMatched = GujaratPoliceStationDirectory.matchDistrict(enquiry.district)
        if (enqMatched != null && enqMatched.equals(matchedTarget, ignoreCase = true)) return true
        val corpus = "${enquiry.district} ${enquiry.courtName.orEmpty()}".lowercase(Locale.ENGLISH)
        return containsToken(corpus, matchedTarget.lowercase(Locale.ENGLISH))
    }

    private fun matchesCriminalPoliceStation(
        enquiry: LegalEnquiry,
        selectedPoliceStation: String,
        selectedDistrict: String
    ): Boolean {
        val raw = selectedPoliceStation.trim()
        if (raw.isEmpty()) return true
        val corpus = buildString {
            append(enquiry.subject).append(' ')
            append(enquiry.description).append(' ')
            append(enquiry.courtName.orEmpty()).append(' ')
            append(enquiry.conflictParty.orEmpty()).append(' ')
            append(enquiry.advocateResponse.orEmpty()).append(' ')
            append(enquiry.milestoneSummary.orEmpty())
        }.lowercase(Locale.ENGLISH)
        val fullStorage = raw.lowercase(Locale.ENGLISH)
        if (corpus.contains(fullStorage)) return true
        val tokens = extractPoliceStationSearchTokens(raw, selectedDistrict)
        if (tokens.isEmpty()) return false
        val primaryName = tokens.first()
        if (corpus.contains(primaryName)) return true
        val core = tokens.getOrNull(1) ?: return false
        // Require either a police-station context marker OR exact word boundary match for distinctive names
        val hasPoliceContext = Regex("\\b(ps|p\\.s\\.?|police|station|fir|thana|chowki|cp)\\b", RegexOption.IGNORE_CASE)
            .containsMatchIn(corpus)
        return containsToken(corpus, core) && (hasPoliceContext || core.length >= 6)
    }

    fun validate(filter: AdminQueryFilter): AdminQueryValidationResult {
        val titleError = if (filter.reportTitle.trim().isBlank()) {
            "Report Title is required."
        } else null

        val filingError = validateDateRange(
            op = filter.filingDateOp,
            fromIso = filter.filingFromIso,
            toIso = filter.filingToIso,
            fieldName = "Date of Filing"
        )
        val regError = validateDateRange(
            op = filter.registrationDateOp,
            fromIso = filter.registrationFromIso,
            toIso = filter.registrationToIso,
            fieldName = "Date of Registration"
        )

        return AdminQueryValidationResult(
            isValid = titleError == null && filingError == null && regError == null,
            titleError = titleError,
            filingDateError = filingError,
            registrationDateError = regError
        )
    }

    private fun validateDateRange(
        op: DateFilterOperator,
        fromIso: String,
        toIso: String,
        fieldName: String
    ): String? {
        if (op == DateFilterOperator.ANY) return null
        val from = CaseDiaryHelper.parseIsoDate(fromIso)
        val to = CaseDiaryHelper.parseIsoDate(toIso)
        if (op.requiresFrom && from == null) return "Select From Date for $fieldName."
        if (op.requiresTo && to == null) return "Select To Date for $fieldName."
        if (op == DateFilterOperator.BETWEEN && from != null && to != null && from.isAfter(to)) {
            return "$fieldName: From Date cannot be after To Date."
        }
        return null
    }

    fun classifyDomain(enquiry: LegalEnquiry): QueryCaseDomain {
        val catalogMatch = IndianCaseTypeCatalog.findByValue(enquiry.practiceArea)
        if (catalogMatch != null) {
            return if (catalogMatch.parentDomain.equals("Criminal", ignoreCase = true) ||
                catalogMatch.tier == CourtTier.CRIMINAL_SPECIAL
            ) {
                QueryCaseDomain.CRIMINAL
            } else {
                QueryCaseDomain.CIVIL
            }
        }
        val combined = buildString {
            append(enquiry.practiceArea).append(' ')
            append(enquiry.subject).append(' ')
            append(enquiry.description).append(' ')
            append(enquiry.stateCourtCode.orEmpty())
        }.lowercase()
        return if (criminalKeywords.any { containsToken(combined, it) }) {
            QueryCaseDomain.CRIMINAL
        } else {
            QueryCaseDomain.CIVIL
        }
    }

    private fun containsToken(corpus: String, token: String): Boolean {
        val clean = token.trim().lowercase()
        if (clean.isEmpty()) return false
        val needsWordBoundary = clean.length <= 5 || clean.all { it.isDigit() || it.isWhitespace() }
        return if (needsWordBoundary) {
            Regex("(?<![a-z0-9])${Regex.escape(clean)}(?![a-z0-9])").containsMatchIn(corpus)
        } else {
            corpus.contains(clean)
        }
    }

    fun isDisposed(enquiry: LegalEnquiry): Boolean {
        return EnquiryStatus.fromWire(enquiry.status).terminal()
    }

    fun filingLocalDate(enquiry: LegalEnquiry, zoneId: ZoneId = ZoneId.systemDefault()): LocalDate? {
        return timestampToLocalDate(enquiry.createdAt, zoneId)
    }

    fun registrationLocalDate(enquiry: LegalEnquiry, zoneId: ZoneId = ZoneId.systemDefault()): LocalDate? {
        val ts = enquiry.advocateSignedAt ?: enquiry.clientSignedAt ?: enquiry.updatedAt ?: enquiry.createdAt
        return timestampToLocalDate(ts, zoneId)
    }

    private fun timestampToLocalDate(ts: Timestamp?, zoneId: ZoneId): LocalDate? {
        val millis = ts?.toDate()?.time ?: return null
        return Instant.ofEpochMilli(millis).atZone(zoneId).toLocalDate()
    }

    private fun matchesDateFilter(
        target: LocalDate?,
        op: DateFilterOperator,
        fromIso: String,
        toIso: String
    ): Boolean {
        if (op == DateFilterOperator.ANY) return true
        if (target == null) return false
        val from = CaseDiaryHelper.parseIsoDate(fromIso) ?: return false
        return when (op) {
            DateFilterOperator.ANY -> true
            DateFilterOperator.ON -> target == from
            DateFilterOperator.BEFORE -> target.isBefore(from)
            DateFilterOperator.AFTER -> target.isAfter(from)
            DateFilterOperator.BETWEEN -> {
                val to = CaseDiaryHelper.parseIsoDate(toIso) ?: return false
                !target.isBefore(from) && !target.isAfter(to)
            }
        }
    }

    private fun inferPurposeLabel(enquiry: LegalEnquiry): String {
        val stage = enquiry.nextHearingStage?.trim().orEmpty()
        if (stage.isNotBlank()) return stage
        return when (EnquiryStatus.fromWire(enquiry.status)) {
            EnquiryStatus.SUBMITTED, EnquiryStatus.UNDER_REVIEW -> "Admission / Filing"
            EnquiryStatus.MATCHING, EnquiryStatus.RESPONSE_RECEIVED -> "Pre-Trial / Appearance"
            EnquiryStatus.DISCUSSION -> "Settlement / ADR"
            EnquiryStatus.CONFIRMED -> "Pre-Trial / Appearance"
            EnquiryStatus.IN_PROGRESS -> "Arguments / Hearing"
            EnquiryStatus.COMPLETED, EnquiryStatus.CLOSED -> "Orders / Disposal"
        }
    }

    private fun inferDelayTag(enquiry: LegalEnquiry, today: LocalDate): String {
        if (isDisposed(enquiry)) return "—"
        val nextDate = CaseDiaryHelper.parseIsoDate(enquiry.nextHearingDate)
        if (nextDate != null && nextDate.isBefore(today)) return "Overdue Hearing Date"
        val corpus = "${enquiry.advocateResponse.orEmpty()} ${enquiry.milestoneSummary.orEmpty()} ${enquiry.description}".lowercase()
        return when {
            containsToken(corpus, "stay") -> "Stay Order / Pending Appeal"
            corpus.contains("adjourn") -> "Adjourned by Party"
            containsToken(corpus, "leave") -> "Court / Judge on Leave"
            corpus.contains("document") || corpus.contains("evidence") -> "Awaiting Documents / Evidence"
            corpus.contains("unavailable") -> "Counsel Unavailable"
            EnquiryStatus.fromWire(enquiry.status) == EnquiryStatus.SUBMITTED &&
                enquiry.advocateResponse.isNullOrBlank() -> "No Active Response"
            EnquiryStatus.fromWire(enquiry.status) in setOf(EnquiryStatus.UNDER_REVIEW, EnquiryStatus.DISCUSSION) ->
                "Pending Verification / Agreement"
            else -> "—"
        }
    }

    private fun inferActHint(enquiry: LegalEnquiry): String {
        val corpus = "${enquiry.practiceArea} ${enquiry.subject} ${enquiry.description} ${enquiry.stateCourtCode.orEmpty()}".lowercase()
        for ((actLabel, keywords) in actKeywordMap) {
            if (keywords.any { containsToken(corpus, it) }) return actLabel
        }
        return if (classifyDomain(enquiry) == QueryCaseDomain.CRIMINAL) "BNS / BNSS" else "CPC / Civil"
    }

    private fun matchesActFilter(enquiry: LegalEnquiry, selectedAct: String): Boolean {
        if (selectedAct.isBlank()) return true
        val normAct = selectedAct.trim().lowercase()
        val corpus = "${enquiry.practiceArea} ${enquiry.subject} ${enquiry.description} ${enquiry.stateCourtCode.orEmpty()} ${enquiry.sciCategoryCode.orEmpty()}".lowercase()
        val primary = normAct.substringBefore(" (").trim()
        if (primary.isNotEmpty() && containsToken(corpus, primary)) return true
        val mapped = actKeywordMap.entries.firstOrNull { (k, _) ->
            normAct.contains(k.lowercase())
        }?.value
        return mapped?.any { containsToken(corpus, it) } ?: false
    }

    fun executeQuery(
        enquiries: List<LegalEnquiry>,
        filter: AdminQueryFilter,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): AdminQueryReportResult {
        val applyCriminalJurisdiction = filter.caseDomain == QueryCaseDomain.CRIMINAL
        val activeChips = mutableListOf<String>()
        if (filter.caseDomain != QueryCaseDomain.BOTH) activeChips += "Type: ${filter.caseDomain.label}"
        if (applyCriminalJurisdiction && filter.district.isNotBlank()) activeChips += "District: ${filter.district.trim()}"
        if (applyCriminalJurisdiction && filter.policeStation.isNotBlank()) {
            activeChips += "Police Stn: ${filter.policeStation.substringBefore(",").trim().take(28)}"
        }
        if (filter.caseType.isNotBlank()) activeChips += "Case Type: ${filter.caseType.take(28)}"
        if (filter.caseStatus != QueryCaseStatus.ALL) activeChips += "Status: ${filter.caseStatus.label}"
        if (filter.purpose.isNotBlank()) activeChips += "Purpose: ${filter.purpose}"
        if (filter.subPurpose.isNotBlank()) activeChips += "Sub: ${filter.subPurpose}"
        if (filter.courtName.isNotBlank()) activeChips += "Court: ${filter.courtName.take(26)}"
        if (filter.lowerCourtName.isNotBlank()) activeChips += "Lower Court: ${filter.lowerCourtName.take(24)}"
        if (filter.act.isNotBlank()) activeChips += "Act: ${filter.act.substringBefore(" (")}"
        if (filter.advocateQuery.isNotBlank()) activeChips += "Advocate: ${filter.advocateQuery.trim()}"
        if (filter.includePartyDetails) activeChips += "Party Details: ON"
        if (filter.delayReason.isNotBlank()) activeChips += "Delay: ${filter.delayReason}"
        if (filter.filingDateOp != DateFilterOperator.ANY) {
            val range = if (filter.filingDateOp == DateFilterOperator.BETWEEN) {
                "${filter.filingFromIso} → ${filter.filingToIso}"
            } else {
                filter.filingFromIso
            }
            activeChips += "Filing (${filter.filingDateOp.label}): $range"
        }
        if (filter.registrationDateOp != DateFilterOperator.ANY) {
            val range = if (filter.registrationDateOp == DateFilterOperator.BETWEEN) {
                "${filter.registrationFromIso} → ${filter.registrationToIso}"
            } else {
                filter.registrationFromIso
            }
            activeChips += "Reg. (${filter.registrationDateOp.label}): $range"
        }

        val matchingEnquiries = enquiries.filter { e ->
            val domain = classifyDomain(e)
            val disposed = isDisposed(e)

            val okDomain = filter.caseDomain == QueryCaseDomain.BOTH || domain == filter.caseDomain
            val okStatus = when (filter.caseStatus) {
                QueryCaseStatus.ALL -> true
                QueryCaseStatus.PENDING -> !disposed
                QueryCaseStatus.DISPOSAL -> disposed
            }
            val okCaseType = if (filter.caseType.isBlank()) true else {
                val targetCode = filter.caseType.substringBefore(" —").trim().lowercase()
                val pa = e.practiceArea.lowercase()
                pa.contains(filter.caseType.trim().lowercase()) ||
                    (targetCode.isNotBlank() && containsToken(pa, targetCode)) ||
                    (targetCode.isNotBlank() && containsToken(e.subject.lowercase(), targetCode))
            }
            val purposeInferred = inferPurposeLabel(e)
            val okPurpose = if (filter.purpose.isBlank()) true else {
                val pLow = filter.purpose.lowercase()
                purposeInferred.lowercase().contains(pLow.substringBefore(" /")) ||
                    (e.nextHearingStage?.lowercase()?.contains(pLow.substringBefore(" /")) == true) ||
                    e.subject.lowercase().contains(pLow.substringBefore(" /"))
            }
            val okSubPurpose = if (filter.subPurpose.isBlank()) true else {
                val spLow = filter.subPurpose.lowercase()
                val corpus = "${e.nextHearingStage.orEmpty()} ${e.subject} ${e.description} ${e.milestoneSummary.orEmpty()} ${EnquiryStatus.fromWire(e.status).label}".lowercase()
                corpus.contains(spLow.substringBefore(" /"))
            }
            val okCourt = if (filter.courtName.isBlank()) true else {
                val cLow = filter.courtName.trim().lowercase()
                val enqCourt = e.courtName.orEmpty().trim().lowercase()
                enqCourt.contains(cLow) ||
                    (enqCourt.length >= 8 && cLow.contains(enqCourt)) ||
                    e.description.lowercase().contains(cLow)
            }
            val okDistrict = !applyCriminalJurisdiction || matchesCriminalDistrict(e, filter.district)
            val okPoliceStation = !applyCriminalJurisdiction || matchesCriminalPoliceStation(
                enquiry = e,
                selectedPoliceStation = filter.policeStation,
                selectedDistrict = filter.district
            )
            val okLowerCourt = if (filter.lowerCourtName.isBlank()) true else {
                val lcLow = filter.lowerCourtName.lowercase()
                val distToken = lcLow.substringAfter("— ", "").trim()
                val corpus = "${e.courtName.orEmpty()} ${e.district} ${e.state} ${e.description}".lowercase()
                corpus.contains(lcLow) || (distToken.isNotBlank() && corpus.contains(distToken))
            }
            val okAct = matchesActFilter(e, filter.act)
            val okAdvocate = if (filter.advocateQuery.isBlank()) true else {
                e.advocateName.lowercase().contains(filter.advocateQuery.trim().lowercase())
            }
            val delayTag = inferDelayTag(e, today)
            val okDelay = if (filter.delayReason.isBlank()) true else {
                delayTag.equals(filter.delayReason, ignoreCase = true) ||
                    e.description.lowercase().contains(filter.delayReason.lowercase().substringBefore(" /")) ||
                    e.advocateResponse.orEmpty().lowercase().contains(filter.delayReason.lowercase().substringBefore(" /"))
            }
            val filingDate = filingLocalDate(e, zoneId)
            val regDate = registrationLocalDate(e, zoneId)
            val okFiling = matchesDateFilter(filingDate, filter.filingDateOp, filter.filingFromIso, filter.filingToIso)
            val okReg = matchesDateFilter(regDate, filter.registrationDateOp, filter.registrationFromIso, filter.registrationToIso)

            okDomain && okStatus && okDistrict && okPoliceStation && okCaseType && okPurpose && okSubPurpose &&
                okCourt && okLowerCourt && okAct && okAdvocate && okDelay && okFiling && okReg
        }

        val rows = matchingEnquiries
            .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            .map { e ->
                val domain = classifyDomain(e)
                val disposed = isDisposed(e)
                val filingIso = filingLocalDate(e, zoneId)?.format(isoFormatter).orEmpty()
                val regIso = registrationLocalDate(e, zoneId)?.format(isoFormatter).orEmpty()
                val loc = listOf(e.district.trim(), e.state.trim()).filter { it.isNotBlank() }.joinToString(", ")
                AdminQueryReportRow(
                    enquiryId = e.id,
                    title = e.subject.ifBlank { "Untitled Matter" },
                    domainLabel = domain.label,
                    caseType = e.practiceArea.ifBlank { "General" },
                    statusLabel = if (disposed) "Disposal" else "Pending",
                    rawStatusLabel = EnquiryStatus.fromWire(e.status).label,
                    courtName = e.courtName?.ifBlank { "—" } ?: "—",
                    cnrNumber = e.cnrNumber?.ifBlank { "—" } ?: "—",
                    sciBadge = EcourtsAndSciFramework.formatSciBadge(e.sciCategoryCode, e.isPil) ?: "—",
                    purposeLabel = inferPurposeLabel(e),
                    actHint = inferActHint(e),
                    advocateName = e.advocateName.ifBlank { "Unassigned" },
                    clientName = e.clientName.ifBlank { "—" },
                    conflictParty = e.conflictParty?.ifBlank { "—" } ?: "—",
                    location = loc.ifBlank { "—" },
                    filingDateIso = filingIso.ifBlank { "—" },
                    registrationDateIso = regIso.ifBlank { "—" },
                    nextHearingDateIso = e.nextHearingDate?.ifBlank { "—" } ?: "—",
                    delayReasonTag = inferDelayTag(e, today),
                    feeEstimateInr = e.feeEstimateInr ?: 0L
                )
            }

        val columns = buildList {
            add("Matter / Subject")
            add("Type")
            add("Case Type")
            add("Status")
            add("Court / CNR")
            add("Location")
            add("Purpose")
            add("Act")
            add("Advocate")
            if (filter.includePartyDetails) {
                add("Petitioner / Client")
                add("Respondent / Opp. Party")
            }
            add("Filing Date")
            add("Reg. Date")
            add("Next Hearing")
            add("Delay Reason")
        }

        val tableRows = rows.map { r ->
            buildList {
                add(r.title)
                add(r.domainLabel)
                add(r.caseType)
                add("${r.statusLabel} (${r.rawStatusLabel})")
                add(if (r.cnrNumber != "—") "${r.courtName} • CNR: ${r.cnrNumber}" else r.courtName)
                add(r.location)
                add(r.purposeLabel)
                add(r.actHint)
                add(r.advocateName)
                if (filter.includePartyDetails) {
                    add(r.clientName)
                    add(r.conflictParty)
                }
                add(r.filingDateIso)
                add(r.registrationDateIso)
                add(r.nextHearingDateIso)
                add(r.delayReasonTag)
            }
        }

        val pendingCount = rows.count { it.statusLabel == "Pending" }
        val disposedCount = rows.count { it.statusLabel == "Disposal" }
        val civilCount = rows.count { it.domainLabel == "Civil" }
        val criminalCount = rows.count { it.domainLabel == "Criminal" }
        val delayedCount = rows.count { it.delayReasonTag != "—" }
        val totalFees = rows.sumOf { it.feeEstimateInr }

        val generatedAt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH).format(Date())
        val summary = if (activeChips.isEmpty()) "All Platform Matters" else activeChips.joinToString(" • ")

        return AdminQueryReportResult(
            reportTitle = filter.reportTitle.trim(),
            generatedAtLabel = generatedAt,
            filterSummary = summary,
            activeFilterChips = activeChips,
            includePartyDetails = filter.includePartyDetails,
            totalMatches = rows.size,
            pendingCount = pendingCount,
            disposedCount = disposedCount,
            civilCount = civilCount,
            criminalCount = criminalCount,
            delayedCount = delayedCount,
            totalFeeEstimateInr = totalFees,
            rows = rows,
            columns = columns,
            tableRows = tableRows
        )
    }

    fun escapeCsvCell(value: String): String {
        val cleaned = value.replace("\r\n", " ").replace("\n", " ").replace("\r", " ")
        return if (cleaned.contains(',') || cleaned.contains('"')) {
            "\"${cleaned.replace("\"", "\"\"")}\""
        } else {
            cleaned
        }
    }

    private fun csvLine(cells: List<String>): String = cells.joinToString(",") { escapeCsvCell(it) }

    fun buildCsvExport(result: AdminQueryReportResult, generatedBy: String): String {
        val sb = StringBuilder()
        sb.appendLine(csvLine(listOf("Hire Advocate — Admin Query Builder Report", result.reportTitle)))
        sb.appendLine(csvLine(listOf("Generated On", result.generatedAtLabel)))
        sb.appendLine(csvLine(listOf("Authorized By", generatedBy.ifBlank { "Super Admin" })))
        sb.appendLine(csvLine(listOf("Applied Filters", result.filterSummary)))
        sb.appendLine(csvLine(listOf("Scope", "Platform Matters (Private Advocate Case Diary excluded for privacy)")))
        sb.appendLine(
            csvLine(
                listOf(
                    "Total Matches: ${result.totalMatches}",
                    "Pending: ${result.pendingCount}",
                    "Disposal: ${result.disposedCount}",
                    "Civil: ${result.civilCount}",
                    "Criminal: ${result.criminalCount}",
                    "Delayed/Flagged: ${result.delayedCount}"
                )
            )
        )
        sb.appendLine()
        sb.appendLine(csvLine(result.columns))
        result.tableRows.forEach { row ->
            sb.appendLine(csvLine(row))
        }
        return sb.toString()
    }

    fun buildShareSummary(result: AdminQueryReportResult, generatedBy: String): String {
        return buildString {
            appendLine("*${result.reportTitle}*")
            appendLine("Hire Advocate — Admin Query Builder Report")
            appendLine("Generated: ${result.generatedAtLabel} | By: ${generatedBy.ifBlank { "Super Admin" }}")
            appendLine("Filters: ${result.filterSummary}")
            appendLine()
            appendLine(
                "Summary: ${result.totalMatches} Total • ${result.pendingCount} Pending • " +
                    "${result.disposedCount} Disposal • ${result.civilCount} Civil • ${result.criminalCount} Criminal"
            )
            if (result.delayedCount > 0) {
                appendLine("Delayed / Flagged: ${result.delayedCount}")
            }
            if (result.rows.isNotEmpty()) {
                appendLine()
                appendLine("Top Matters:")
                result.rows.take(10).forEachIndexed { idx, r ->
                    append("${idx + 1}. ${r.title} [${r.domainLabel} • ${r.statusLabel}]")
                    if (r.cnrNumber != "—") append(" CNR: ${r.cnrNumber}")
                    if (result.includePartyDetails) append(" | ${r.clientName} vs ${r.conflictParty}")
                    if (r.nextHearingDateIso != "—") append(" | Next: ${r.nextHearingDateIso}")
                    appendLine()
                }
                if (result.rows.size > 10) {
                    appendLine("...and ${result.rows.size - 10} more record(s) in full CSV/PDF export.")
                }
            }
        }
    }
}
