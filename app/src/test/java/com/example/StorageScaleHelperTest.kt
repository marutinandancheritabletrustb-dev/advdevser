package com.example

import com.example.core.StorageScaleHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StorageScaleHelperTest {

    @Test
    fun classifyMediaSource_detectsHttpsDataAndBase64() {
        assertEquals(
            StorageScaleHelper.MediaSourceType.REMOTE_HTTPS_URL,
            StorageScaleHelper.classifyMediaSource("https://firebasestorage.googleapis.com/v0/b/demo/o/doc.pdf")
        )
        assertEquals(
            StorageScaleHelper.MediaSourceType.INLINE_DATA_URI,
            StorageScaleHelper.classifyMediaSource("data:image/jpeg;base64,/9j/4AAQ")
        )
        assertEquals(
            StorageScaleHelper.MediaSourceType.INLINE_BASE64,
            StorageScaleHelper.classifyMediaSource("JVBERi0xLjQK")
        )
        assertEquals(
            StorageScaleHelper.MediaSourceType.EMPTY,
            StorageScaleHelper.classifyMediaSource("   ")
        )
    }

    @Test
    fun checkInlineFileBudget_blocksOversizedAndEmptyPayloads() {
        assertTrue(StorageScaleHelper.checkInlineFileBudget(0L) is StorageScaleHelper.PayloadBudgetCheck.TooLarge)
        assertTrue(StorageScaleHelper.checkInlineFileBudget(250_000L) is StorageScaleHelper.PayloadBudgetCheck.Ok)
        assertTrue(StorageScaleHelper.checkInlineFileBudget(900_000L) is StorageScaleHelper.PayloadBudgetCheck.TooLarge)
    }

    @Test
    fun buildStoragePath_sanitizesPathComponents() {
        val path = StorageScaleHelper.buildStoragePath(
            folder = "/enquiries/",
            ownerOrParentId = "enq 123/abc",
            documentId = "doc:01",
            fileName = "stay order (final).pdf"
        )
        assertEquals("enquiries/enq_123_abc/doc_01_stay_order__final_.pdf", path)
    }
}
