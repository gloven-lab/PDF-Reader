package com.example.data

data class RecentPdfDocument(
    val uriString: String,
    val displayName: String,
    val pageCount: Int,
    val lastOpenedEpochMs: Long,
    val lastReadPage: Int = 0,
    val bookmarks: List<Int> = emptyList(),
)

data class PdfReaderPreferences(
    val isDarkReaderBackground: Boolean = false,
    val recentDocuments: List<RecentPdfDocument> = emptyList(),
)
