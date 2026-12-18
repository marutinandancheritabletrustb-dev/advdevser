package com.example

import com.example.core.CourtTier
import com.example.core.IndianCaseTypeCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IndianCaseTypeCatalogTest {

    @Test
    fun catalog_allCourtTiersPopulatedAndFirestoreRulesSafe() {
        val tiers = CourtTier.entries.filter { it != CourtTier.ALL }
        for (tier in tiers) {
            val count = IndianCaseTypeCatalog.countForTier(tier)
            assertTrue("Tier ${tier.name} should have case types", count > 0)
        }
        assertTrue("Expected 65+ official case types", IndianCaseTypeCatalog.totalCount >= 65)

        val codes = IndianCaseTypeCatalog.allCaseTypes.map { it.code.lowercase() }
        assertEquals("Duplicate case type codes found", codes.size, codes.distinct().size)

        for (ct in IndianCaseTypeCatalog.allCaseTypes) {
            assertTrue(
                "storedValue out of Firestore bounds (2..80) for ${ct.code}: '${ct.storedValue}' (${ct.storedValue.length})",
                ct.storedValue.length in 2..80
            )
            assertTrue("parentDomain blank for ${ct.code}", ct.parentDomain.isNotBlank())
            assertTrue("statutoryRef blank for ${ct.code}", ct.statutoryRef.isNotBlank())
        }
    }

    @Test
    fun search_findsCodesTitlesActsAndEverydayKeywords() {
        assertTrue(IndianCaseTypeCatalog.filterCaseTypes("slp").any { it.code == "SLP(C)" })
        assertTrue(IndianCaseTypeCatalog.filterCaseTypes("article 136").any { it.code == "SLP(Crl.)" })
        assertTrue(IndianCaseTypeCatalog.filterCaseTypes("divorce").any { it.code == "HMA" })
        assertTrue(IndianCaseTypeCatalog.filterCaseTypes("cheque bounce").any { it.code == "NI 138" })
        assertTrue(IndianCaseTypeCatalog.filterCaseTypes("builder delay").any { it.code == "RERA" })
        assertTrue(IndianCaseTypeCatalog.filterCaseTypes("quashing").any { it.code == "CR.MA" })
        assertTrue(IndianCaseTypeCatalog.filterCaseTypes("darkhast").any { it.code == "EP / Darkhast" })
        assertTrue(IndianCaseTypeCatalog.filterCaseTypes("bnss").isNotEmpty())
        assertTrue(IndianCaseTypeCatalog.filterCaseTypes("nclt", CourtTier.TRIBUNALS).any { it.code == "CP(IB) / NCLT" })
    }

    @Test
    fun multiSelectMatching_supportsExactCodesAndLegacyDomains() {
        // Legacy advocate with ["Family"] matches user searching HMA
        assertTrue(
            IndianCaseTypeCatalog.matchesAnySelection(
                advocateAreas = listOf("Family"),
                selectedFilters = setOf("HMA — Divorce & Hindu Marriage (HMA)")
            )
        )
        // Modern advocate with granular case type matches user picking parent domain OR exact code
        assertTrue(
            IndianCaseTypeCatalog.matchesAnySelection(
                advocateAreas = listOf("NI 138 — Cheque Bounce Case (Sec. 138)"),
                selectedFilters = setOf("Criminal")
            )
        )
        assertTrue(
            IndianCaseTypeCatalog.matchesAnySelection(
                advocateAreas = listOf("SLP(C) — Special Leave Petition (Civil)"),
                selectedFilters = setOf("HMA", "SLP(C)")
            )
        )
        assertFalse(
            IndianCaseTypeCatalog.matchesAnySelection(
                advocateAreas = listOf("Tax"),
                selectedFilters = setOf("HMA", "NI 138")
            )
        )
        // Empty selection matches all
        assertTrue(
            IndianCaseTypeCatalog.matchesAnySelection(
                advocateAreas = listOf("Tax"),
                selectedFilters = emptySet()
            )
        )
    }
}
