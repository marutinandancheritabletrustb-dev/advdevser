package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

import com.example.core.BackupEngine
import com.example.data.BackupTableOption
import com.google.firebase.Timestamp
import org.junit.Assert.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read app name from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Hire Advocate", appName)
  }

  @Test
  fun `main activity launches without crashing`() {
    val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
    assertNotNull(controller.get())
  }

  @Test
  fun `backupEngine round-trip preserves case market collections and verifies sha256`() {
    val collections = mapOf(
      BackupTableOption.CASE_REQUIREMENTS.collectionName to mapOf(
        "req_unit_1" to mapOf(
          "clientId" to "u_client",
          "title" to "Title Check",
          "budgetMinInr" to 15000L,
          "createdAt" to Timestamp(1_700_000_000L, 0)
        )
      ),
      BackupTableOption.CASE_BIDS.collectionName to mapOf(
        "bid_unit_1" to mapOf(
          "requirementId" to "req_unit_1",
          "proposedFeeInr" to 12500L,
          "isSealed" to true
        )
      )
    )
    val (json, sha256) = BackupEngine.buildBackupArchiveJson(
      label = "Unit Test Snapshot",
      backupType = "MANUAL",
      createdByEmail = "admin@example.com",
      includedTables = listOf("case_requirements", "case_bids"),
      collections = collections,
      verificationDocsByAdvocate = emptyMap(),
      milestonesByEnquiry = emptyMap()
    )
    assertEquals(64, sha256.length)

    val parsed = BackupEngine.parseAndVerifyBackupArchive(json).getOrThrow()
    assertTrue(parsed.checksumVerified)
    assertEquals(2, parsed.totalRecords)
    val restoredReq = parsed.collections["case_requirements"]?.get("req_unit_1")
    assertTrue(restoredReq?.get("createdAt") is Timestamp)
    assertEquals(15000L, restoredReq?.get("budgetMinInr"))
    assertEquals(true, parsed.collections["case_bids"]?.get("bid_unit_1")?.get("isSealed"))
  }
}
