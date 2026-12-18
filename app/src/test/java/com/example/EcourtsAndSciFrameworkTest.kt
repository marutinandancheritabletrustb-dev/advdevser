package com.example

import com.example.core.EcourtsAndSciFramework
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EcourtsAndSciFrameworkTest {

    @Test
    fun parseCnr_decodesValidHighCourtCnr() {
        val info = EcourtsAndSciFramework.parseCnr("GJHC240012342025")
        assertTrue(info.isValid)
        assertEquals("GJHC240012342025", info.rawNormalized)
        assertEquals("GJ", info.stateCode)
        assertEquals("Gujarat", info.stateName)
        assertTrue(info.isHighCourt)
        assertEquals("HC", info.courtCode)
        assertEquals("24", info.establishmentCode)
        assertEquals("001234", info.sequenceNumber)
        assertEquals(2025, info.filingYear)
        assertNull(info.errorMessage)
        assertTrue(info.summaryLabel.contains("High Court"))
    }

    @Test
    fun parseCnr_decodesValidDistrictCourtCnr_andNormalizesInput() {
        val info = EcourtsAndSciFramework.parseCnr("  gjsr-01 004567-2025 ")
        assertTrue(info.isValid)
        assertEquals("GJSR010045672025", info.rawNormalized)
        assertEquals("Gujarat", info.stateName)
        assertFalse(info.isHighCourt)
        assertEquals("SR", info.courtCode)
        assertEquals("01", info.establishmentCode)
        assertEquals("004567", info.sequenceNumber)
        assertEquals(2025, info.filingYear)
        assertTrue(info.summaryLabel.contains("District/Taluka Court"))
    }

    @Test
    fun parseCnr_rejectsInvalidInputs() {
        assertFalse(EcourtsAndSciFramework.parseCnr("").isValid)
        assertFalse(EcourtsAndSciFramework.parseCnr("GJHC2025").isValid) // wrong length
        assertFalse(EcourtsAndSciFramework.parseCnr("ZZHC240012342025").isValid) // unknown state code
        assertFalse(EcourtsAndSciFramework.parseCnr("GJHC240012341900").isValid) // out of range year
        assertFalse(EcourtsAndSciFramework.parseCnr("GJHC24ABCDEF2025").isValid) // non-digit sequence
    }

    @Test
    fun sciSubjectCategories_haveUniqueCodes_andPilSuffix() {
        val categories = EcourtsAndSciFramework.sciSubjectCategories
        assertEquals(18, categories.size)
        val codes = categories.map { it.code }.toSet()
        assertEquals(18, codes.size)

        val arb = EcourtsAndSciFramework.findSciCategory("03")
        assertNotNull(arb)
        assertEquals("03P", arb?.pilCode)
        assertEquals("03P", arb?.formattedCode(isPil = true))
        assertEquals("03", arb?.formattedCode(isPil = false))

        val fromPil = EcourtsAndSciFramework.findSciCategory("18P")
        assertEquals("18", fromPil?.code)

        val badge = EcourtsAndSciFramework.formatSciBadge("18", isPil = true)
        assertEquals("SC-18P • Constitutional & Rights", badge)

        assertEquals("PIL", EcourtsAndSciFramework.formatSciBadge(null, isPil = true))
        assertNull(EcourtsAndSciFramework.formatSciBadge(null, isPil = false))
    }

    @Test
    fun criminalLawMappings_searchAcrossNewAndLegacySections() {
        val sec482 = EcourtsAndSciFramework.searchCriminalLawMappings("482")
        assertTrue(sec482.any { it.newLaw.contains("482 BNSS") }) // Anticipatory bail
        assertTrue(sec482.any { it.legacyLaw.contains("482 CrPC") }) // Quashing (528 BNSS)

        val dowry = EcourtsAndSciFramework.searchCriminalLawMappings("498a")
        assertEquals(1, dowry.size)
        assertTrue(dowry.first().newLaw.contains("85 BNS"))

        val digital = EcourtsAndSciFramework.searchCriminalLawMappings("65b")
        assertEquals(1, digital.size)
        assertTrue(digital.first().newLaw.contains("63 BSA"))

        val bailBnss = EcourtsAndSciFramework.searchCriminalLawMappings("bail", actFilter = "BNSS")
        assertTrue(bailBnss.isNotEmpty())
        assertTrue(bailBnss.all { it.actGroup == "BNSS" })

        val bsaOnly = EcourtsAndSciFramework.searchCriminalLawMappings("", actFilter = "BSA")
        assertTrue(bsaOnly.all { it.actGroup == "BSA" })
    }

    @Test
    fun courtCodesForState_returnsCorrectHighCourtAndFallback() {
        val gujarat = EcourtsAndSciFramework.courtCodesForState("Gujarat")
        assertEquals("Gujarat High Court", gujarat.courtName)
        assertTrue(gujarat.codes.any { it.first == "SCA" })

        val maharashtra = EcourtsAndSciFramework.courtCodesForState("Maharashtra")
        assertEquals("Bombay High Court", maharashtra.courtName)
        assertTrue(maharashtra.codes.any { it.first == "ABA" })

        val delhi = EcourtsAndSciFramework.courtCodesForState("NCT of Delhi")
        assertEquals("Delhi High Court", delhi.courtName)
        assertTrue(delhi.codes.any { it.first == "W.P.(C)" })

        val fallback = EcourtsAndSciFramework.courtCodesForState("Unknown Territory")
        assertEquals("Supreme Court of India", fallback.courtName)
        assertTrue(fallback.codes.any { it.first == "SLP(C)" })
    }
}
