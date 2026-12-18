package com.example

import com.example.core.CaseDiaryHelper
import com.example.core.DiaryFilterBucket
import com.example.data.CaseDiaryEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CaseDiaryHelperTest {

    private val today = LocalDate.of(2026, 12, 18)

    private fun sampleCases(): List<CaseDiaryEntry> = listOf(
        CaseDiaryEntry(
            id = "c1",
            caseTitle = "Patel v. State of Gujarat",
            cnrNumber = "GJHC240012342025",
            courtComplex = "Gujarat High Court",
            courtHall = "3",
            itemNumber = "14",
            nextHearingDate = "2026-12-18",
            actsAndSections = "Sec. 482 BNSS"
        ),
        CaseDiaryEntry(
            id = "c2",
            caseTitle = "Shah Enterprises v. Desai",
            registrationNumber = "SCS 44",
            registrationYear = "2025",
            courtComplex = "Gujarat High Court",
            courtHall = "3",
            itemNumber = "4A",
            nextHearingDate = "2026-12-18",
            actsAndSections = "Order 39 CPC"
        ),
        CaseDiaryEntry(
            id = "c3",
            caseTitle = "Mehta v. Mehta",
            courtComplex = "Surat Family Court",
            courtHall = "2",
            itemNumber = "7",
            nextHearingDate = "2026-12-19",
            caseStage = "Notice / Summons"
        ),
        CaseDiaryEntry(
            id = "c4",
            caseTitle = "State v. Parmar",
            policeStation = "Adajan",
            firNumber = "112",
            firYear = "2024",
            nextHearingDate = "2026-12-22"
        ),
        CaseDiaryEntry(
            id = "c5",
            caseTitle = "Verma v. Bank of Baroda",
            nextHearingDate = "2026-12-15"
        ),
        CaseDiaryEntry(
            id = "c6",
            caseTitle = "Joshi v. Joshi",
            caseStatus = "DISPOSED",
            decisionDate = "2026-11-30"
        )
    )

    @Test
    fun computeCounts_bucketsAllCaseTypesAccurately() {
        val counts = CaseDiaryHelper.computeCounts(sampleCases(), today)
        assertEquals(2, counts.today)
        assertEquals(1, counts.tomorrow)
        assertEquals(2, counts.upcoming) // tomorrow + 4 days ahead
        assertEquals(1, counts.overdue)
        assertEquals(5, counts.allActive)
        assertEquals(1, counts.disposed)
    }

    @Test
    fun filterAndSort_todayGroupsByCourtAndSortsByNumericItemNumber() {
        val todayCases = CaseDiaryHelper.filterAndSort(sampleCases(), DiaryFilterBucket.TODAY, "", today)
        assertEquals(2, todayCases.size)
        // Item #4A must appear before Item #14 (numeric sort, not string sort!)
        assertEquals("c2", todayCases[0].id)
        assertEquals("c1", todayCases[1].id)

        val grouped = CaseDiaryHelper.groupCauseListByCourt(todayCases)
        assertEquals(1, grouped.size)
        assertTrue(grouped.keys.first().contains("Hall 3"))
    }

    @Test
    fun filterAndSort_multiFieldSearchMatchesCnrFirAndAct() {
        val byCnr = CaseDiaryHelper.filterAndSort(sampleCases(), DiaryFilterBucket.ALL, "gjhc2400", today)
        assertEquals(listOf("c1"), byCnr.map { it.id })

        val byFir = CaseDiaryHelper.filterAndSort(sampleCases(), DiaryFilterBucket.ALL, "adajan", today)
        assertEquals(listOf("c4"), byFir.map { it.id })

        val byAct = CaseDiaryHelper.filterAndSort(sampleCases(), DiaryFilterBucket.ALL, "482 bnss", today)
        assertEquals(listOf("c1"), byAct.map { it.id })
    }

    @Test
    fun relativeDayLabel_andPlusDaysIso_workAccurately() {
        assertEquals("Today", CaseDiaryHelper.relativeDayLabel("2026-12-18", today))
        assertEquals("Tomorrow", CaseDiaryHelper.relativeDayLabel("2026-12-19", today))
        assertEquals("In 4 days", CaseDiaryHelper.relativeDayLabel("2026-12-22", today))
        assertEquals("3 days overdue", CaseDiaryHelper.relativeDayLabel("2026-12-15", today))
        assertEquals("2027-01-01", CaseDiaryHelper.plusDaysIso("2026-12-18", 14, today))
    }

    @Test
    fun isValidOrderUrl_validatesSafeSchemes() {
        assertTrue(CaseDiaryHelper.isValidOrderUrl("https://services.ecourts.gov.in/order.pdf"))
        assertTrue(CaseDiaryHelper.isValidOrderUrl("http://gujarathighcourt.nic.in/order/1"))
        assertFalse(CaseDiaryHelper.isValidOrderUrl("javascript:alert(1)"))
        assertFalse(CaseDiaryHelper.isValidOrderUrl("https://bad url with spaces.com"))
        assertFalse(CaseDiaryHelper.isValidOrderUrl(""))
    }

    @Test
    fun buildShareSummary_includesKeyCourtFields() {
        val summary = CaseDiaryHelper.buildShareSummary(sampleCases()[0])
        assertTrue(summary.contains("Patel v. State of Gujarat"))
        assertTrue(summary.contains("GJHC240012342025"))
        assertTrue(summary.contains("Item #14"))
        assertTrue(summary.contains("18 Dec 2026"))
    }
}
