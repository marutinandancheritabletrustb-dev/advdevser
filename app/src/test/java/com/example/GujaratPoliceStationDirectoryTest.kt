package com.example

import com.example.core.GujaratPoliceStationDirectory
import com.example.core.PoliceStationUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GujaratPoliceStationDirectoryTest {

    @Test
    fun directory_coversAll33GujaratDistricts() {
        assertEquals(33, GujaratPoliceStationDirectory.districts.size)
        assertTrue(GujaratPoliceStationDirectory.districts.contains("Ahmedabad"))
        assertTrue(GujaratPoliceStationDirectory.districts.contains("Surat"))
        assertTrue(GujaratPoliceStationDirectory.districts.contains("Vadodara"))
        assertTrue(GujaratPoliceStationDirectory.districts.contains("Rajkot"))
        assertTrue(GujaratPoliceStationDirectory.districts.contains("Chhota Udaipur"))
        assertTrue(GujaratPoliceStationDirectory.districts.contains("Devbhumi Dwarka"))
        assertTrue(GujaratPoliceStationDirectory.districts.contains("Kutch"))
        assertTrue(GujaratPoliceStationDirectory.totalCount >= 300)
    }

    @Test
    fun matchDistrict_resolvesAliasesAndMajorCities() {
        assertEquals("Ahmedabad", GujaratPoliceStationDirectory.matchDistrict("Amdavad"))
        assertEquals("Vadodara", GujaratPoliceStationDirectory.matchDistrict("Baroda"))
        assertEquals("Kutch", GujaratPoliceStationDirectory.matchDistrict("Bhuj"))
        assertEquals("Valsad", GujaratPoliceStationDirectory.matchDistrict("Vapi"))
        assertEquals("Gir Somnath", GujaratPoliceStationDirectory.matchDistrict("Veraval"))
        assertEquals("Sabarkantha", GujaratPoliceStationDirectory.matchDistrict("Himmatnagar"))
        assertEquals("Devbhumi Dwarka", GujaratPoliceStationDirectory.matchDistrict("Khambhalia"))
    }

    @Test
    fun search_filtersByDistrictUnitAndKeyword() {
        val suratCity = GujaratPoliceStationDirectory.search(
            query = "Athwalines",
            district = "Surat",
            unit = PoliceStationUnit.CITY
        )
        assertTrue(suratCity.any { it.name.contains("Athwalines", ignoreCase = true) })

        val cyberAcrossGj = GujaratPoliceStationDirectory.search(
            query = "",
            unit = PoliceStationUnit.CYBER
        )
        assertTrue(cyberAcrossGj.size >= 33)

        val mahilaInRajkot = GujaratPoliceStationDirectory.search(
            query = "",
            district = "Rajkot",
            unit = PoliceStationUnit.MAHILA
        )
        assertTrue(mahilaInRajkot.isNotEmpty())
        assertTrue(mahilaInRajkot.all { it.district == "Rajkot" })
    }

    @Test
    fun everyDistrict_hasMahilaAndCyberCrimeStations() {
        GujaratPoliceStationDirectory.districts.forEach { dist ->
            val stations = GujaratPoliceStationDirectory.stationsForDistrict(dist)
            assertTrue("Missing Mahila station for $dist", stations.any { it.unit == PoliceStationUnit.MAHILA })
            assertTrue("Missing Cyber station for $dist", stations.any { it.unit == PoliceStationUnit.CYBER })
            assertTrue("Missing base stations for $dist", stations.size >= 5)
        }
    }

    @Test
    fun search_supportsMultiWordDistrictAlias() {
        val barodaGotri = GujaratPoliceStationDirectory.search(query = "baroda gotri")
        assertTrue(barodaGotri.any { it.name.contains("Gotri", ignoreCase = true) && it.district == "Vadodara" })
    }
}
