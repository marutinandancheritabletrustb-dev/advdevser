package com.example

import com.example.core.IndiaLegalDirectoryData
import com.example.data.AdvocateProfile
import com.example.data.UserProfile
import com.example.ui.screens.AdminAdvocatesLogic
import com.example.ui.screens.AdvocateDirectoryFilter
import com.example.ui.screens.AdvocateDirectorySort
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AdminAdvocatesLogicTest {

    private fun sampleAdvocate(
        id: String,
        userId: String = id,
        name: String,
        enr: String,
        status: String = "PENDING",
        listed: Boolean = true,
        years: Long = 5L,
        city: String = "Surat",
        areas: List<String> = listOf("Civil"),
        createdSec: Long = 100L
    ) = AdvocateProfile(
        id = id,
        userId = userId,
        fullName = name,
        enrollmentNumber = enr,
        enrollmentDate = "2018-01-01",
        stateBarCouncil = "Bar Council of Gujarat",
        qualifications = "LL.B.",
        practiceAreas = areas,
        courts = listOf("District Court"),
        languages = listOf("English"),
        officeAddress = "301 Chamber Road",
        city = city,
        district = city,
        state = "Gujarat",
        pinCode = "395001",
        yearsOfPractice = years,
        verificationStatus = status,
        listedPublicly = listed,
        createdAt = Timestamp(createdSec, 0),
        updatedAt = Timestamp(createdSec, 0)
    )

    @Test
    fun summarize_countsStatusesVisibilityLinkedAccountsAndDuplicates() {
        val users = listOf(
            UserProfile(id = "u1", userId = "u1", displayName = "Adv A", email = "a@bar.in", role = "ADVOCATE"),
            UserProfile(id = "u2", userId = "u2", displayName = "Adv B", email = "b@bar.in", role = "ADVOCATE")
        )
        val usersById = users.associateBy { it.id }
        val advocates = listOf(
            sampleAdvocate(id = "u1", name = "Adv A", enr = "G/101/2018", status = "VERIFIED", listed = true),
            sampleAdvocate(id = "adv_1", name = "Adv C", enr = "G/101/2018", status = "PENDING", listed = true),
            sampleAdvocate(id = "u2", name = "Adv B", enr = "G/202/2019", status = "REJECTED", listed = false)
        )

        val summary = AdminAdvocatesLogic.summarize(advocates, usersById)
        assertEquals(3, summary.total)
        assertEquals(1, summary.pending)
        assertEquals(1, summary.verified)
        assertEquals(1, summary.rejected)
        assertEquals(2, summary.listedPublicly)
        assertEquals(1, summary.unlisted)
        assertEquals(2, summary.linkedAccounts)
        assertTrue("g/101/2018" in summary.duplicateEnrollmentKeys)
    }

    @Test
    fun findUnprofiledAdvocateUsers_detectsOnlyAdvocateAccountsWithoutProfile() {
        val users = listOf(
            UserProfile(id = "u1", userId = "u1", displayName = "Client 1", email = "c@bar.in", role = "CLIENT"),
            UserProfile(id = "u2", userId = "u2", displayName = "Adv HasProfile", email = "p@bar.in", role = "ADVOCATE"),
            UserProfile(id = "u3", userId = "u3", displayName = "Adv Missing", email = "m@bar.in", role = "ADVOCATE")
        )
        val advocates = listOf(
            sampleAdvocate(id = "u2", name = "Adv HasProfile", enr = "G/10/2020")
        )

        val missing = AdminAdvocatesLogic.findUnprofiledAdvocateUsers(users, advocates)
        assertEquals(1, missing.size)
        assertEquals("u3", missing.first().id)
    }

    @Test
    fun filterAndSort_filtersByQueryEmailAndOrdersPendingFirst() {
        val usersById = mapOf(
            "u1" to UserProfile(id = "u1", userId = "u1", displayName = "Meera", email = "meera.law@example.com", role = "ADVOCATE")
        )
        val advocates = listOf(
            sampleAdvocate(id = "u1", name = "Adv. Meera Desai", enr = "G/500/2015", status = "VERIFIED", years = 11, createdSec = 300),
            sampleAdvocate(id = "u2", name = "Adv. Aarav Shah", enr = "G/800/2021", status = "PENDING", years = 4, createdSec = 100),
            sampleAdvocate(id = "u3", name = "Adv. Kiran Patel", enr = "G/900/2019", status = "REJECTED", listed = false, years = 7, createdSec = 200)
        )

        val ordered = AdminAdvocatesLogic.filterAndSort(
            advocates = advocates,
            usersById = usersById,
            filter = AdvocateDirectoryFilter.ALL,
            sort = AdvocateDirectorySort.PENDING_FIRST,
            query = ""
        )
        assertEquals(listOf("u2", "u3", "u1"), ordered.map { it.id })

        val byEmail = AdminAdvocatesLogic.filterAndSort(
            advocates = advocates,
            usersById = usersById,
            filter = AdvocateDirectoryFilter.ALL,
            sort = AdvocateDirectorySort.NAME_ASC,
            query = "meera.law"
        )
        assertEquals(listOf("u1"), byEmail.map { it.id })

        val unlisted = AdminAdvocatesLogic.filterAndSort(
            advocates = advocates,
            usersById = usersById,
            filter = AdvocateDirectoryFilter.UNLISTED,
            sort = AdvocateDirectorySort.EXPERIENCE,
            query = ""
        )
        assertEquals(listOf("u3"), unlisted.map { it.id })
    }

    @Test
    fun resolveCityCoords_matchesExpectedCityInsteadOfSuratDefault() {
        val (lat, lng) = IndiaLegalDirectoryData.resolveCityCoords("Ahmedabad", "Gujarat")
        assertEquals(23.0225, lat, 0.01)
        assertEquals(72.5714, lng, 0.01)
    }
}
