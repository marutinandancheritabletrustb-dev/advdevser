package com.example

import com.example.core.IndiaLegalDirectoryData
import com.example.core.IndiaLocationDirectory
import com.example.core.StateFilterMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IndiaLocationDirectoryTest {

    @Test
    fun directory_containsAll28StatesAnd8UnionTerritories() {
        assertEquals(28, IndiaLocationDirectory.statesOnly.size)
        assertEquals(8, IndiaLocationDirectory.unionTerritoriesOnly.size)
        assertEquals(36, IndiaLocationDirectory.statesAndUts.size)

        val names = IndiaLocationDirectory.allStateNames
        assertEquals(names.size, names.map { it.lowercase() }.distinct().size)

        val codes = IndiaLocationDirectory.statesAndUts.map { it.code }
        assertEquals(codes.size, codes.distinct().size)
    }

    @Test
    fun directory_everyStateAndUtHasUniqueValidDistrictsAndBounds() {
        for (state in IndiaLocationDirectory.statesAndUts) {
            assertTrue("${state.name} should have at least 1 district", state.districts.isNotEmpty())
            val distNames = state.districts.map { it.name.lowercase() }
            assertEquals(
                "Duplicate district names found in ${state.name}",
                distNames.size,
                distNames.distinct().size
            )
            for (dist in state.districts) {
                assertTrue(
                    "Invalid PIN '${dist.pinCode}' for ${dist.name}, ${state.name}",
                    dist.pinCode.matches(Regex("^\\d{6}$"))
                )
                assertTrue(
                    "Latitude out of India range (${dist.latitude}) for ${dist.name}, ${state.name}",
                    dist.latitude in 6.0..37.5
                )
                assertTrue(
                    "Longitude out of India range (${dist.longitude}) for ${dist.name}, ${state.name}",
                    dist.longitude in 68.0..97.5
                )
            }
        }
        assertTrue(
            "Expected 700+ districts across India, got ${IndiaLocationDirectory.totalDistrictCount()}",
            IndiaLocationDirectory.totalDistrictCount() >= 700
        )
    }

    @Test
    fun cascadingDistrictLookup_returnsOnlySelectedStateDistricts() {
        val gujarat = IndiaLocationDirectory.districtsForState("Gujarat")
        assertEquals(33, gujarat.size)
        assertTrue(gujarat.any { it.city == "Surat" })
        assertTrue(gujarat.any { it.city == "Ahmedabad" })
        assertTrue(gujarat.any { it.city == "Vadodara" })
        assertTrue(gujarat.any { it.city == "Rajkot" })
        assertTrue(gujarat.any { it.city == "Gandhinagar" })
        assertFalse(gujarat.any { it.city == "Mumbai" })

        val maharashtra = IndiaLocationDirectory.districtsForState("Maharashtra")
        assertEquals(36, maharashtra.size)
        assertTrue(maharashtra.any { it.city == "Mumbai" })
        assertTrue(maharashtra.any { it.city == "Pune" })
        assertTrue(maharashtra.any { it.city == "Nagpur" })
        assertFalse(maharashtra.any { it.city == "Surat" })

        val delhi = IndiaLocationDirectory.districtsForState("Delhi")
        assertEquals(11, delhi.size)
        assertTrue(delhi.any { it.city == "New Delhi" })

        val up = IndiaLocationDirectory.districtsForState("Uttar Pradesh")
        assertEquals(75, up.size)

        assertTrue(IndiaLocationDirectory.isValidDistrictForState("Gujarat", "Surat"))
        assertTrue(IndiaLocationDirectory.isValidDistrictForState("Gujarat", "Vapi")) // alias of Valsad
        assertFalse(IndiaLocationDirectory.isValidDistrictForState("Maharashtra", "Surat"))
    }

    @Test
    fun searchAndFilter_matchCitiesAliasesPinsAndFilterModes() {
        assertEquals(28, IndiaLocationDirectory.filterStates("", StateFilterMode.STATES_ONLY).size)
        assertEquals(8, IndiaLocationDirectory.filterStates("", StateFilterMode.UTS_ONLY).size)
        assertEquals(36, IndiaLocationDirectory.filterStates("", StateFilterMode.ALL).size)

        assertTrue(IndiaLocationDirectory.searchLocations("395001").any { it.city == "Surat" && it.state == "Gujarat" })
        assertTrue(IndiaLocationDirectory.searchLocations("Kochi").any { it.city == "Ernakulam" && it.state == "Kerala" })
        assertTrue(IndiaLocationDirectory.searchLocations("Port Blair").any { it.state == "Andaman and Nicobar Islands" })
        assertTrue(IndiaLocationDirectory.searchLocations("Leh").any { it.city == "Leh" && it.state == "Ladakh" })
        assertTrue(IndiaLocationDirectory.searchLocations("Noida").any { it.city == "Gautam Buddha Nagar" && it.state == "Uttar Pradesh" })
        assertTrue(IndiaLocationDirectory.filterStates("Silvassa").any { it.name == "Dadra and Nagar Haveli and Daman and Diu" })
    }

    @Test
    fun resolveCityCoords_resolvesDuplicateDistrictNamesByStateAndLegacyCities() {
        // Bilaspur exists in both Chhattisgarh and Himachal Pradesh
        val (cgLat, _) = IndiaLegalDirectoryData.resolveCityCoords("Bilaspur", "Chhattisgarh")
        val (hpLat, _) = IndiaLegalDirectoryData.resolveCityCoords("Bilaspur", "Himachal Pradesh")
        assertEquals(22.0797, cgLat, 0.05)
        assertEquals(31.3340, hpLat, 0.05)

        val resolved = IndiaLocationDirectory.resolveLocation("Bengaluru", "Karnataka")
        assertNotNull(resolved)
        assertEquals(12.9716, resolved!!.latitude, 0.01)
        assertEquals(77.5946, resolved.longitude, 0.01)
    }
}
