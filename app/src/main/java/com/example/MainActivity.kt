package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.ui.PdfViewerViewModel
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.PrivacyScreen
import com.example.ui.screens.ReaderScreen
import com.example.ui.theme.GoodKidsPdfTheme

const val ROUTE_LIBRARY = "library"
const val ROUTE_READER = "reader"
const val ROUTE_PRIVACY = "privacy"

class MainActivity : ComponentActivity() {

    private var incomingPdfUri by mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        incomingPdfUri = extractPdfUri(intent)

        setContent {
            GoodKidsPdfTheme {
                GoodKidsPdfApp(
                    incomingPdfUri = incomingPdfUri,
                    onIncomingPdfConsumed = { incomingPdfUri = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractPdfUri(intent)?.let { uri ->
            incomingPdfUri = uri
        }
    }

    private fun extractPdfUri(intent: Intent?): Uri? {
        if (intent?.action == Intent.ACTION_VIEW) {
            return intent.data
        }
        return null
    }
}

@Composable
fun GoodKidsPdfApp(
    incomingPdfUri: Uri? = null,
    onIncomingPdfConsumed: () -> Unit = {},
    viewModel: PdfViewerViewModel = viewModel(),
) {
    val navController = rememberNavController()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val transientMessage by viewModel.transientMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val clearedMessage = stringResource(R.string.local_data_cleared)

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.openPdfUri(uri = uri, persistPermission = true)
            if (navController.currentDestination?.route != ROUTE_READER) {
                navController.navigate(ROUTE_READER) {
                    launchSingleTop = true
                }
            }
        }
    }

    LaunchedEffect(incomingPdfUri) {
        if (incomingPdfUri != null) {
            viewModel.openPdfUri(uri = incomingPdfUri, persistPermission = false)
            onIncomingPdfConsumed()
            if (navController.currentDestination?.route != ROUTE_READER) {
                navController.navigate(ROUTE_READER) {
                    launchSingleTop = true
                }
            }
        }
    }

    LaunchedEffect(transientMessage) {
        val message = transientMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            viewModel.consumeTransientMessage()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = ROUTE_LIBRARY,
        ) {
            composable(ROUTE_LIBRARY) {
                LibraryScreen(
                    recentDocuments = uiState.preferences.recentDocuments,
                    isDarkReaderBackground = uiState.preferences.isDarkReaderBackground,
                    onOpenPickerClick = {
                        openDocumentLauncher.launch(arrayOf("application/pdf"))
                    },
                    onOpenRecentClick = { doc ->
                        viewModel.openPdfUri(
                            uri = Uri.parse(doc.uriString),
                            persistPermission = true,
                            initialPageOverride = doc.lastReadPage,
                        )
                        navController.navigate(ROUTE_READER) {
                            launchSingleTop = true
                        }
                    },
                    onRemoveRecentClick = { doc ->
                        viewModel.removeRecentDocument(doc)
                    },
                    onToggleReaderThemeClick = {
                        viewModel.toggleDarkReaderBackground()
                    },
                    onPrivacyClick = {
                        navController.navigate(ROUTE_PRIVACY) {
                            launchSingleTop = true
                        }
                    },
                )
            }

            composable(ROUTE_READER) {
                ReaderScreen(
                    readerState = uiState.readerState,
                    isDarkReaderBackground = uiState.preferences.isDarkReaderBackground,
                    renderPage = { uriString, pageIndex, targetWidthPx ->
                        viewModel.renderPage(uriString, pageIndex, targetWidthPx)
                    },
                    onPageSelected = viewModel::onPageSelected,
                    onToggleBookmark = viewModel::toggleBookmark,
                    onToggleDarkReaderBackground = viewModel::toggleDarkReaderBackground,
                    onPickAnotherPdf = {
                        openDocumentLauncher.launch(arrayOf("application/pdf"))
                    },
                    onBackClick = {
                        viewModel.closeReader()
                        navController.popBackStack(ROUTE_LIBRARY, inclusive = false)
                    },
                )
            }

            composable(ROUTE_PRIVACY) {
                PrivacyScreen(
                    hasLocalData = uiState.preferences.recentDocuments.isNotEmpty(),
                    onClearLocalData = {
                        viewModel.clearAllLocalData(clearedMessage)
                    },
                    onBackClick = {
                        navController.popBackStack()
                    },
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        )
    }
}
