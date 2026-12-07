package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

private val Context.pdfPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "good_kids_pdf_preferences"
)

class PdfPreferencesRepository(private val context: Context) {

    private object Keys {
        val DARK_READER_BG = booleanPreferencesKey("is_dark_reader_background")
        val RECENT_DOCS_JSON = stringPreferencesKey("recent_documents_json")
    }

    val preferencesFlow: Flow<PdfReaderPreferences> = context.pdfPreferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val isDark = prefs[Keys.DARK_READER_BG] ?: false
            val docsJson = prefs[Keys.RECENT_DOCS_JSON].orEmpty()
            val docs = parseRecentDocuments(docsJson)
            PdfReaderPreferences(
                isDarkReaderBackground = isDark,
                recentDocuments = docs,
            )
        }

    suspend fun setDarkReaderBackground(enabled: Boolean) {
        context.pdfPreferencesDataStore.edit { prefs ->
            prefs[Keys.DARK_READER_BG] = enabled
        }
    }

    suspend fun upsertRecentDocument(
        uriString: String,
        displayName: String,
        pageCount: Int,
        initialPageOverride: Int? = null,
    ): RecentPdfDocument {
        var resultDoc = RecentPdfDocument(
            uriString = uriString,
            displayName = displayName,
            pageCount = pageCount,
            lastOpenedEpochMs = System.currentTimeMillis(),
            lastReadPage = initialPageOverride ?: 0,
            bookmarks = emptyList(),
        )
        context.pdfPreferencesDataStore.edit { prefs ->
            val currentList = parseRecentDocuments(prefs[Keys.RECENT_DOCS_JSON].orEmpty()).toMutableList()
            val existing = currentList.firstOrNull { it.uriString == uriString }
            currentList.removeAll { it.uriString == uriString }

            val clampedPage = (initialPageOverride ?: existing?.lastReadPage ?: 0)
                .coerceIn(0, (pageCount - 1).coerceAtLeast(0))
            val validBookmarks = existing?.bookmarks
                ?.filter { it in 0 until pageCount }
                ?.distinct()
                ?.sorted()
                ?: emptyList()

            resultDoc = RecentPdfDocument(
                uriString = uriString,
                displayName = displayName,
                pageCount = pageCount,
                lastOpenedEpochMs = System.currentTimeMillis(),
                lastReadPage = clampedPage,
                bookmarks = validBookmarks,
            )
            currentList.add(0, resultDoc)
            val trimmed = currentList.take(MAX_RECENT_DOCUMENTS)
            prefs[Keys.RECENT_DOCS_JSON] = serializeRecentDocuments(trimmed)
        }
        return resultDoc
    }

    suspend fun updateLastReadPage(uriString: String, pageIndex: Int) {
        context.pdfPreferencesDataStore.edit { prefs ->
            val currentList = parseRecentDocuments(prefs[Keys.RECENT_DOCS_JSON].orEmpty()).toMutableList()
            val index = currentList.indexOfFirst { it.uriString == uriString }
            if (index >= 0) {
                val doc = currentList[index]
                val clamped = pageIndex.coerceIn(0, (doc.pageCount - 1).coerceAtLeast(0))
                if (doc.lastReadPage != clamped) {
                    currentList[index] = doc.copy(lastReadPage = clamped)
                    prefs[Keys.RECENT_DOCS_JSON] = serializeRecentDocuments(currentList)
                }
            }
        }
    }

    suspend fun toggleBookmark(uriString: String, pageIndex: Int): List<Int> {
        var updatedBookmarks: List<Int> = emptyList()
        context.pdfPreferencesDataStore.edit { prefs ->
            val currentList = parseRecentDocuments(prefs[Keys.RECENT_DOCS_JSON].orEmpty()).toMutableList()
            val index = currentList.indexOfFirst { it.uriString == uriString }
            if (index >= 0) {
                val doc = currentList[index]
                val currentBookmarks = doc.bookmarks.toMutableSet()
                if (currentBookmarks.contains(pageIndex)) {
                    currentBookmarks.remove(pageIndex)
                } else {
                    currentBookmarks.add(pageIndex)
                }
                updatedBookmarks = currentBookmarks.filter { it in 0 until doc.pageCount }.sorted()
                currentList[index] = doc.copy(bookmarks = updatedBookmarks)
                prefs[Keys.RECENT_DOCS_JSON] = serializeRecentDocuments(currentList)
            }
        }
        return updatedBookmarks
    }

    suspend fun removeRecentDocument(uriString: String) {
        context.pdfPreferencesDataStore.edit { prefs ->
            val currentList = parseRecentDocuments(prefs[Keys.RECENT_DOCS_JSON].orEmpty())
                .filterNot { it.uriString == uriString }
            prefs[Keys.RECENT_DOCS_JSON] = serializeRecentDocuments(currentList)
        }
    }

    suspend fun clearAllHistoryAndBookmarks() {
        context.pdfPreferencesDataStore.edit { prefs ->
            prefs.remove(Keys.RECENT_DOCS_JSON)
        }
    }

    internal companion object {
        private const val MAX_RECENT_DOCUMENTS = 25

        fun parseRecentDocuments(jsonString: String): List<RecentPdfDocument> {
            if (jsonString.isBlank()) return emptyList()
            return try {
                val array = JSONArray(jsonString)
                buildList {
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val uri = obj.optString("uriString", "")
                        if (uri.isBlank()) continue
                        val bookmarksArray = obj.optJSONArray("bookmarks")
                        val bookmarks = buildList {
                            if (bookmarksArray != null) {
                                for (b in 0 until bookmarksArray.length()) {
                                    add(bookmarksArray.optInt(b))
                                }
                            }
                        }.distinct().sorted()

                        add(
                            RecentPdfDocument(
                                uriString = uri,
                                displayName = obj.optString("displayName", "Document.pdf"),
                                pageCount = obj.optInt("pageCount", 0),
                                lastOpenedEpochMs = obj.optLong("lastOpenedEpochMs", 0L),
                                lastReadPage = obj.optInt("lastReadPage", 0),
                                bookmarks = bookmarks,
                            )
                        )
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }

        fun serializeRecentDocuments(documents: List<RecentPdfDocument>): String {
            val array = JSONArray()
            documents.forEach { doc ->
                val obj = JSONObject().apply {
                    put("uriString", doc.uriString)
                    put("displayName", doc.displayName)
                    put("pageCount", doc.pageCount)
                    put("lastOpenedEpochMs", doc.lastOpenedEpochMs)
                    put("lastReadPage", doc.lastReadPage)
                    put("bookmarks", JSONArray(doc.bookmarks))
                }
                array.put(obj)
            }
            return array.toString()
        }
    }
}
