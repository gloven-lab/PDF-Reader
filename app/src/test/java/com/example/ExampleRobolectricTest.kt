package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.PdfPreferencesRepository
import com.example.data.RecentPdfDocument
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read app name from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Good kids PDF Viewer", appName)
        assertEquals("com.GoodkidsPDFViewer.pdfmobile", context.packageName)
    }

    @Test
    fun `recent documents serialize and parse with bookmarks`() {
        val sample = listOf(
            RecentPdfDocument(
                uriString = "content://com.android.providers.downloads.documents/document/42",
                displayName = "Bedtime Stories.pdf",
                pageCount = 18,
                lastOpenedEpochMs = 1700000000000L,
                lastReadPage = 5,
                bookmarks = listOf(1, 5, 12),
            )
        )
        val encoded = PdfPreferencesRepository.serializeRecentDocuments(sample)
        val decoded = PdfPreferencesRepository.parseRecentDocuments(encoded)
        assertEquals(1, decoded.size)
        assertEquals("Bedtime Stories.pdf", decoded.first().displayName)
        assertEquals(5, decoded.first().lastReadPage)
        assertEquals(listOf(1, 5, 12), decoded.first().bookmarks)
        assertTrue(decoded.first().uriString.startsWith("content://"))
    }
}
