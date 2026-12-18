package com.example

import com.example.core.DisputeEngine
import com.example.core.EmailNotificationEngine
import com.example.core.IndiaLegalDirectoryData
import com.example.data.EmailEventType
import com.example.data.EmailSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CaseMarketUnitTest {

    @Test
    fun resolveCityCoords_handlesKnownCitiesStatesAndFallback() {
        val (suratLat, suratLon) = IndiaLegalDirectoryData.resolveCityCoords("Surat", "Gujarat")
        assertEquals(21.1702, suratLat, 0.001)
        assertEquals(72.8311, suratLon, 0.001)

        val (mhLat, mhLon) = IndiaLegalDirectoryData.resolveCityCoords("Nagpur", "Maharashtra")
        assertEquals(21.1458, mhLat, 0.01)
        assertEquals(79.0882, mhLon, 0.01)

        val distSuratToAhmedabad = IndiaLegalDirectoryData.calculateDistanceKm(
            21.1702, 72.8311,
            23.0225, 72.5714
        )
        assertTrue("Expected Surat-Ahmedabad distance ~200-230 km, got $distSuratToAhmedabad", distSuratToAhmedabad in 190.0..240.0)
    }

    @Test
    fun emailNotificationEngine_buildsEscapedCaseMarketHtml() {
        val settings = EmailSettings(
            masterEmailEnabled = true,
            sandboxHoldMode = true,
            senderName = "Hire Advocate Legal Escrow",
            replyToEmail = "support@hireadvocate.in"
        )
        val rendered = EmailNotificationEngine.buildEmail(
            settings = settings,
            eventType = EmailEventType.CASE_BID_AWARDED,
            recipientName = "<script>alert(1)</script>Adv. Meera",
            headline = "Bid Awarded & Workspace Created: Lease Suit",
            introLine = "Matter transitioned to Confirmed Workspace.",
            details = listOf(
                "Agreed Fee" to "Rs. 24000",
                "Matter" to "A & B <Property>"
            ),
            referenceId = "enq_mkt_123"
        )
        assertTrue(rendered.subject.startsWith("[SANDBOX TEST]"))
        assertTrue(rendered.html.contains("&lt;script&gt;alert(1)&lt;/script&gt;Adv. Meera"))
        assertTrue(rendered.html.contains("A &amp; B &lt;Property&gt;"))
        assertFalse(rendered.html.contains("<script>"))
        assertTrue(rendered.text.contains("enq_mkt_123"))
    }

    @Test
    fun disputeEngine_splitAndGstCalculationsAreExact() {
        val (refund, payout) = DisputeEngine.computeSplit(totalInr = 10_000L, clientRefundInr = 3_500L)
        assertEquals(3_500L, refund)
        assertEquals(6_500L, payout)

        val (refundBase, refundGst) = DisputeEngine.computeRefundGstPreview(
            disputedTotalInr = 11_800L,
            disputedGstInr = 1_800L,
            clientRefundInr = 5_900L
        )
        assertEquals(5_000L, refundBase)
        assertEquals(900L, refundGst)
    }
}
