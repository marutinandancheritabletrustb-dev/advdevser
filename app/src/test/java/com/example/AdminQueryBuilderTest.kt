package com.example

import com.example.core.AdminQueryBuilder
import com.example.core.AdminQueryFilter
import com.example.core.DateFilterOperator
import com.example.core.QueryCaseDomain
import com.example.core.QueryCaseStatus
import com.example.data.LegalEnquiry
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Date

class AdminQueryBuilderTest {

    private val utc: ZoneOffset = ZoneOffset.UTC

    private fun ts(year: Int, month: Int, day: Int): Timestamp {
        val instant = LocalDate.of(year, month, day).atStartOfDay(utc).toInstant()
        return Timestamp(Date.from(instant))
    }

    private fun sampleEnquiries(): List<LegalEnquiry> = listOf(
        LegalEnquiry(
            id = "e1",
            subject = "Regular Civil Suit — Title Declaration",
            practiceArea = "RCS — Regular Civil Suit",
            courtName = "District & Sessions Court, Surat",
            cnrNumber = "GJSR010012342026",
            advocateName = "Adv. Ramesh Patel",
            clientName = "Meera Shah",
            conflictParty = "Sunrise Developers",
            district = "Surat",
            state = "Gujarat",
            status = "IN_PROGRESS",
            nextHearingDate = "2026-12-01",
            nextHearingStage = "Arguments / Hearing",
            createdAt = ts(2026, 10, 10),
            advocateSignedAt = ts(2026, 10, 15)
        ),
        LegalEnquiry(
            id = "e2",
            subject = "Anticipatory Bail Application u/s 482 BNSS",
            practiceArea = "ABA — Anticipatory Bail Application",
            courtName = "Gujarat High Court",
            cnrNumber = "GJHC240099992026",
            advocateName = "Adv. Priya Desai",
            clientName = "Karan Mehta",
            conflictParty = "State of Gujarat",
            district = "Ahmedabad",
            state = "Gujarat",
            status = "SUBMITTED",
            description = "Urgent anticipatory bail application under BNS / BNSS.",
            createdAt = ts(2026, 12, 5),
            updatedAt = ts(2026, 12, 6)
        ),
        LegalEnquiry(
            id = "e3",
            subject = "Cheque Bounce Complaint, \"Urgent\"",
            practiceArea = "NI 138 — Cheque Bounce",
            courtName = "JMFC Court, Rajkot",
            advocateName = "Adv. Ramesh Patel",
            clientName = "Vikram Joshi",
            conflictParty = "Apex Traders Pvt Ltd",
            district = "Rajkot",
            state = "Gujarat",
            status = "COMPLETED",
            description = "Disposed via compromise decree under NI 138.",
            createdAt = ts(2026, 8, 1),
            advocateSignedAt = ts(2026, 8, 10)
        )
    )

    @Test
    fun validate_requiresReportTitle_andChecksInvertedDateRanges() {
        val missingTitle = AdminQueryBuilder.validate(AdminQueryFilter(reportTitle = "   "))
        assertFalse(missingTitle.isValid)
        assertNotNull(missingTitle.titleError)

        val inverted = AdminQueryBuilder.validate(
            AdminQueryFilter(
                reportTitle = "Test Report",
                filingDateOp = DateFilterOperator.BETWEEN,
                filingFromIso = "2026-12-20",
                filingToIso = "2026-12-10"
            )
        )
        assertFalse(inverted.isValid)
        assertNotNull(inverted.filingDateError)

        val valid = AdminQueryBuilder.validate(
            AdminQueryFilter(
                reportTitle = "Monthly Report",
                filingDateOp = DateFilterOperator.BETWEEN,
                filingFromIso = "2026-10-01",
                filingToIso = "2026-12-31"
            )
        )
        assertTrue(valid.isValid)
    }

    @Test
    fun executeQuery_filtersByDomainAndStatus() {
        val data = sampleEnquiries()
        val today = LocalDate.of(2026, 12, 19)

        val civilPending = AdminQueryBuilder.executeQuery(
            enquiries = data,
            filter = AdminQueryFilter(
                reportTitle = "Civil Pending",
                caseDomain = QueryCaseDomain.CIVIL,
                caseStatus = QueryCaseStatus.PENDING
            ),
            today = today,
            zoneId = utc
        )
        assertEquals(1, civilPending.totalMatches)
        assertEquals("e1", civilPending.rows.first().enquiryId)
        assertEquals(1, civilPending.delayedCount) // overdue nextHearingDate

        val criminalDisposed = AdminQueryBuilder.executeQuery(
            enquiries = data,
            filter = AdminQueryFilter(
                reportTitle = "Criminal Disposed",
                caseDomain = QueryCaseDomain.CRIMINAL,
                caseStatus = QueryCaseStatus.DISPOSAL
            ),
            today = today,
            zoneId = utc
        )
        assertEquals(1, criminalDisposed.totalMatches)
        assertEquals("e3", criminalDisposed.rows.first().enquiryId)

        val bothAll = AdminQueryBuilder.executeQuery(
            enquiries = data,
            filter = AdminQueryFilter(
                reportTitle = "All Matters",
                caseDomain = QueryCaseDomain.BOTH,
                caseStatus = QueryCaseStatus.ALL
            ),
            today = today,
            zoneId = utc
        )
        assertEquals(3, bothAll.totalMatches)
        assertEquals(1, bothAll.civilCount)
        assertEquals(2, bothAll.criminalCount)
        assertEquals(2, bothAll.pendingCount)
        assertEquals(1, bothAll.disposedCount)
    }

    @Test
    fun executeQuery_filtersByDatesAdvocateAndAct() {
        val data = sampleEnquiries()
        val today = LocalDate.of(2026, 12, 19)

        val betweenFiling = AdminQueryBuilder.executeQuery(
            enquiries = data,
            filter = AdminQueryFilter(
                reportTitle = "Oct Filing",
                caseDomain = QueryCaseDomain.BOTH,
                caseStatus = QueryCaseStatus.ALL,
                filingDateOp = DateFilterOperator.BETWEEN,
                filingFromIso = "2026-10-01",
                filingToIso = "2026-10-31"
            ),
            today = today,
            zoneId = utc
        )
        assertEquals(listOf("e1"), betweenFiling.rows.map { it.enquiryId })

        val regAfter = AdminQueryBuilder.executeQuery(
            enquiries = data,
            filter = AdminQueryFilter(
                reportTitle = "Dec Reg",
                caseDomain = QueryCaseDomain.BOTH,
                caseStatus = QueryCaseStatus.ALL,
                registrationDateOp = DateFilterOperator.AFTER,
                registrationFromIso = "2026-11-30"
            ),
            today = today,
            zoneId = utc
        )
        assertEquals(listOf("e2"), regAfter.rows.map { it.enquiryId })

        val byAdvocateAndAct = AdminQueryBuilder.executeQuery(
            enquiries = data,
            filter = AdminQueryFilter(
                reportTitle = "Ramesh NI 138",
                caseDomain = QueryCaseDomain.BOTH,
                caseStatus = QueryCaseStatus.ALL,
                advocateQuery = "ramesh",
                act = "Negotiable Instruments Act (Sec. 138)"
            ),
            today = today,
            zoneId = utc
        )
        assertEquals(listOf("e3"), byAdvocateAndAct.rows.map { it.enquiryId })
    }

    @Test
    fun partyDetailsToggle_andCsvEscapingWorkCorrectly() {
        val data = sampleEnquiries()
        val today = LocalDate.of(2026, 12, 19)

        val withoutParties = AdminQueryBuilder.executeQuery(
            enquiries = data,
            filter = AdminQueryFilter(
                reportTitle = "No Parties",
                caseDomain = QueryCaseDomain.BOTH,
                caseStatus = QueryCaseStatus.ALL,
                includePartyDetails = false
            ),
            today = today,
            zoneId = utc
        )
        assertFalse(withoutParties.columns.contains("Petitioner / Client"))
        assertFalse(withoutParties.columns.contains("Respondent / Opp. Party"))

        val withParties = AdminQueryBuilder.executeQuery(
            enquiries = data,
            filter = AdminQueryFilter(
                reportTitle = "With Parties",
                caseDomain = QueryCaseDomain.BOTH,
                caseStatus = QueryCaseStatus.ALL,
                includePartyDetails = true
            ),
            today = today,
            zoneId = utc
        )
        assertTrue(withParties.columns.contains("Petitioner / Client"))
        assertTrue(withParties.columns.contains("Respondent / Opp. Party"))

        val csv = AdminQueryBuilder.buildCsvExport(withParties, "Admin")
        assertTrue(csv.contains("Petitioner / Client,Respondent / Opp. Party"))
        // RFC-4180 escaping for comma + quotes inside "Cheque Bounce Complaint, \"Urgent\""
        assertTrue(csv.contains("\"Cheque Bounce Complaint, \"\"Urgent\"\"\""))

        val summary = AdminQueryBuilder.buildShareSummary(withParties, "Admin")
        assertTrue(summary.contains("Meera Shah vs Sunrise Developers"))
    }

    @Test
    fun classifyDomain_andFilters_avoidFalsePositiveSubstrings() {
        val firstAppeal = LegalEnquiry(
            id = "fp1",
            subject = "First Appeal regarding property confirmation",
            practiceArea = "Civil",
            description = "Affidavit filed for industrial land dispute, plot no. 420138.",
            status = "IN_PROGRESS",
            createdAt = ts(2026, 12, 1)
        )
        assertEquals(QueryCaseDomain.CIVIL, AdminQueryBuilder.classifyDomain(firstAppeal))

        val noNi138 = AdminQueryBuilder.executeQuery(
            enquiries = listOf(firstAppeal),
            filter = AdminQueryFilter(
                reportTitle = "NI 138 Check",
                caseDomain = QueryCaseDomain.BOTH,
                caseStatus = QueryCaseStatus.ALL,
                act = "Negotiable Instruments Act (Sec. 138)"
            ),
            today = LocalDate.of(2026, 12, 19),
            zoneId = utc
        )
        assertEquals(0, noNi138.totalMatches)

        val noCaMatch = AdminQueryBuilder.executeQuery(
            enquiries = listOf(firstAppeal),
            filter = AdminQueryFilter(
                reportTitle = "CA Code Check",
                caseDomain = QueryCaseDomain.BOTH,
                caseStatus = QueryCaseStatus.ALL,
                caseType = "CA — Civil Appeal"
            ),
            today = LocalDate.of(2026, 12, 19),
            zoneId = utc
        )
        assertEquals(0, noCaMatch.totalMatches)
    }
}
