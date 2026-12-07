package com.example.ui

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.PdfPreferencesRepository
import com.example.data.PdfReaderPreferences
import com.example.data.RecentPdfDocument
import com.example.pdf.PdfDocumentController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ReaderUiState {
    data object Idle : ReaderUiState
    data class Loading(val uriString: String) : ReaderUiState
    data class Loaded(
        val uriString: String,
        val displayName: String,
        val pageCount: Int,
        val currentPage: Int,
        val bookmarks: List<Int>,
    ) : ReaderUiState

    data class Error(val uriString: String) : ReaderUiState
}

data class PdfAppUiState(
    val preferences: PdfReaderPreferences = PdfReaderPreferences(),
    val readerState: ReaderUiState = ReaderUiState.Idle,
)

class PdfViewerViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = PdfPreferencesRepository(application.applicationContext)
    private val pdfController = PdfDocumentController()

    private val _readerState = MutableStateFlow<ReaderUiState>(ReaderUiState.Idle)

    val uiState: StateFlow<PdfAppUiState> = combine(
        repository.preferencesFlow,
        _readerState,
    ) { prefs, reader ->
        val syncedReader = if (reader is ReaderUiState.Loaded) {
            val matchingDoc = prefs.recentDocuments.firstOrNull { it.uriString == reader.uriString }
            if (matchingDoc != null) {
                reader.copy(bookmarks = matchingDoc.bookmarks)
            } else {
                reader
            }
        } else {
            reader
        }
        PdfAppUiState(
            preferences = prefs,
            readerState = syncedReader,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PdfAppUiState(),
    )

    private val _transientMessage = MutableStateFlow<String?>(null)
    val transientMessage: StateFlow<String?> = _transientMessage.asStateFlow()

    fun openPdfUri(uri: Uri, persistPermission: Boolean = true, initialPageOverride: Int? = null) {
        val appContext = getApplication<Application>().applicationContext
        val uriString = uri.toString()

        viewModelScope.launch {
            _readerState.value = ReaderUiState.Loading(uriString)

            if (persistPermission) {
                runCatching {
                    appContext.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION,
                    )
                }
            }

            try {
                val metadata = pdfController.openDocument(appContext, uri)
                val prefs = repository.preferencesFlow.first()
                val existingDoc = prefs.recentDocuments.firstOrNull { it.uriString == metadata.uriString }
                val targetPage = (initialPageOverride ?: existingDoc?.lastReadPage ?: 0)
                    .coerceIn(0, (metadata.pageCount - 1).coerceAtLeast(0))

                val savedDoc = repository.upsertRecentDocument(
                    uriString = metadata.uriString,
                    displayName = metadata.displayName,
                    pageCount = metadata.pageCount,
                    initialPageOverride = targetPage,
                )

                _readerState.value = ReaderUiState.Loaded(
                    uriString = savedDoc.uriString,
                    displayName = savedDoc.displayName,
                    pageCount = savedDoc.pageCount,
                    currentPage = savedDoc.lastReadPage,
                    bookmarks = savedDoc.bookmarks,
                )
            } catch (_: Exception) {
                _readerState.value = ReaderUiState.Error(uriString)
            }
        }
    }

    suspend fun renderPage(uriString: String, pageIndex: Int, targetWidthPx: Int): Bitmap? {
        return pdfController.renderPage(
            uriString = uriString,
            pageIndex = pageIndex,
            targetWidthPx = targetWidthPx,
        )
    }

    fun onPageSelected(pageIndex: Int) {
        val current = _readerState.value as? ReaderUiState.Loaded ?: return
        val clamped = pageIndex.coerceIn(0, (current.pageCount - 1).coerceAtLeast(0))
        if (current.currentPage == clamped) return

        _readerState.value = current.copy(currentPage = clamped)
        viewModelScope.launch {
            repository.updateLastReadPage(current.uriString, clamped)
        }
    }

    fun toggleBookmark(pageIndex: Int) {
        val current = _readerState.value as? ReaderUiState.Loaded ?: return
        viewModelScope.launch {
            val updated = repository.toggleBookmark(current.uriString, pageIndex)
            val latest = _readerState.value as? ReaderUiState.Loaded
            if (latest != null && latest.uriString == current.uriString) {
                _readerState.value = latest.copy(bookmarks = updated)
            }
        }
    }

    fun toggleDarkReaderBackground() {
        val nextValue = !uiState.value.preferences.isDarkReaderBackground
        viewModelScope.launch {
            repository.setDarkReaderBackground(nextValue)
        }
    }

    fun removeRecentDocument(doc: RecentPdfDocument) {
        val appContext = getApplication<Application>().applicationContext
        viewModelScope.launch {
            runCatching {
                appContext.contentResolver.releasePersistableUriPermission(
                    Uri.parse(doc.uriString),
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            repository.removeRecentDocument(doc.uriString)
        }
    }

    fun clearAllLocalData(message: String) {
        val appContext = getApplication<Application>().applicationContext
        viewModelScope.launch {
            val docs = uiState.value.preferences.recentDocuments
            docs.forEach { doc ->
                runCatching {
                    appContext.contentResolver.releasePersistableUriPermission(
                        Uri.parse(doc.uriString),
                        Intent.FLAG_GRANT_READ_URI_PERMISSION,
                    )
                }
            }
            repository.clearAllHistoryAndBookmarks()
            pdfController.close()
            _readerState.value = ReaderUiState.Idle
            _transientMessage.value = message
        }
    }

    fun closeReader() {
        viewModelScope.launch {
            pdfController.close()
            _readerState.value = ReaderUiState.Idle
        }
    }

    fun consumeTransientMessage() {
        _transientMessage.value = null
    }

    override fun onCleared() {
        super.onCleared()
        viewModelScope.launch {
            pdfController.close()
        }
    }
}
