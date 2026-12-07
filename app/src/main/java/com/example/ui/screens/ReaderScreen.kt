package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.ReaderUiState
import com.example.ui.theme.ReaderDarkDesk
import com.example.ui.theme.ReaderLightDesk
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    readerState: ReaderUiState,
    isDarkReaderBackground: Boolean,
    renderPage: suspend (uriString: String, pageIndex: Int, targetWidthPx: Int) -> Bitmap?,
    onPageSelected: (Int) -> Unit,
    onToggleBookmark: (Int) -> Unit,
    onToggleDarkReaderBackground: () -> Unit,
    onPickAnotherPdf: () -> Unit,
    onBackClick: () -> Unit,
) {
    BackHandler {
        onBackClick()
    }

    val deskColor by animateColorAsState(
        targetValue = if (isDarkReaderBackground) ReaderDarkDesk else ReaderLightDesk,
        animationSpec = tween(durationMillis = 240),
        label = "reader_desk_color",
    )
    val hudContainerColor by animateColorAsState(
        targetValue = if (isDarkReaderBackground) Color(0xEC1B1E25) else Color(0xF0FFFFFF),
        animationSpec = tween(durationMillis = 240),
        label = "reader_hud_bg",
    )
    val hudContentColor by animateColorAsState(
        targetValue = if (isDarkReaderBackground) Color(0xFFF1F3F7) else Color(0xFF1A1D24),
        animationSpec = tween(durationMillis = 240),
        label = "reader_hud_fg",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(deskColor),
    ) {
        when (readerState) {
            is ReaderUiState.Idle,
            is ReaderUiState.Loading,
            -> {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = stringResource(R.string.loading_pdf),
                        style = MaterialTheme.typography.bodyLarge,
                        color = hudContentColor,
                    )
                }
            }

            is ReaderUiState.Error -> {
                ReaderErrorContent(
                    textColor = hudContentColor,
                    onPickAnotherPdf = onPickAnotherPdf,
                    onBackClick = onBackClick,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                )
            }

            is ReaderUiState.Loaded -> {
                LoadedPdfReaderContent(
                    state = readerState,
                    isDarkReaderBackground = isDarkReaderBackground,
                    hudContainerColor = hudContainerColor,
                    hudContentColor = hudContentColor,
                    renderPage = renderPage,
                    onPageSelected = onPageSelected,
                    onToggleBookmark = onToggleBookmark,
                    onToggleDarkReaderBackground = onToggleDarkReaderBackground,
                    onBackClick = onBackClick,
                )
            }
        }
    }
}

@Composable
private fun ReaderErrorContent(
    textColor: Color,
    onPickAnotherPdf: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.ErrorOutline,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(56.dp),
        )
        Text(
            text = stringResource(R.string.pdf_error_title),
            style = MaterialTheme.typography.headlineMedium,
            color = textColor,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.pdf_error_body),
            style = MaterialTheme.typography.bodyMedium,
            color = textColor.copy(alpha = 0.8f),
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TextButton(onClick = onBackClick) {
                Text(stringResource(R.string.back_to_library))
            }
            Button(onClick = onPickAnotherPdf) {
                Icon(
                    imageVector = Icons.Rounded.FolderOpen,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.pick_another_pdf))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LoadedPdfReaderContent(
    state: ReaderUiState.Loaded,
    isDarkReaderBackground: Boolean,
    hudContainerColor: Color,
    hudContentColor: Color,
    renderPage: suspend (uriString: String, pageIndex: Int, targetWidthPx: Int) -> Bitmap?,
    onPageSelected: (Int) -> Unit,
    onToggleBookmark: (Int) -> Unit,
    onToggleDarkReaderBackground: () -> Unit,
    onBackClick: () -> Unit,
) {
    val coroutineScope = rememberCoroutineScope()
    val pagerState = rememberPagerState(
        initialPage = state.currentPage.coerceIn(0, (state.pageCount - 1).coerceAtLeast(0)),
        pageCount = { state.pageCount },
    )

    var showControls by remember { mutableStateOf(true) }
    var showJumpDialog by remember { mutableStateOf(false) }
    var showBookmarksSheet by remember { mutableStateOf(false) }
    var activePageScale by remember { mutableFloatStateOf(1f) }
    var zoomResetTrigger by remember { mutableIntStateOf(0) }
    var zoomDeltaRequest by remember { mutableStateOf<Pair<Int, Float>?>(null) }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }
            .distinctUntilChanged()
            .collect { page ->
                activePageScale = 1f
                onPageSelected(page)
            }
    }

    LaunchedEffect(state.uriString) {
        val target = state.currentPage.coerceIn(0, (state.pageCount - 1).coerceAtLeast(0))
        if (pagerState.currentPage != target) {
            pagerState.scrollToPage(target)
        }
    }

    val isCurrentPageBookmarked = state.bookmarks.contains(pagerState.currentPage)

    Box(modifier = Modifier.fillMaxSize()) {
        HorizontalPager(
            state = pagerState,
            userScrollEnabled = activePageScale <= 1.04f,
            beyondViewportPageCount = 1,
            modifier = Modifier.fillMaxSize(),
        ) { pageIndex ->
            val isCurrent = pagerState.currentPage == pageIndex
            ZoomablePdfPage(
                uriString = state.uriString,
                pageIndex = pageIndex,
                isCurrentPage = isCurrent,
                zoomResetTrigger = if (isCurrent) zoomResetTrigger else 0,
                zoomDeltaRequest = if (isCurrent) zoomDeltaRequest else null,
                renderPage = renderPage,
                onScaleChanged = { newScale ->
                    if (isCurrent) {
                        activePageScale = newScale
                    }
                },
                onSingleTap = { showControls = !showControls },
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Top Floating Reader Bar
        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn(tween(180)) + slideInVertically { -it },
            exit = fadeOut(tween(180)) + slideOutVertically { -it },
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Surface(
                color = hudContainerColor,
                contentColor = hudContentColor,
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("reader_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.back_to_library),
                        )
                    }

                    Text(
                        text = state.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp),
                    )

                    IconButton(
                        onClick = { onToggleBookmark(pagerState.currentPage) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("bookmark_toggle_button"),
                    ) {
                        Icon(
                            imageVector = if (isCurrentPageBookmarked) {
                                Icons.Rounded.Bookmark
                            } else {
                                Icons.Outlined.BookmarkBorder
                            },
                            contentDescription = stringResource(
                                if (isCurrentPageBookmarked) {
                                    R.string.bookmark_remove
                                } else {
                                    R.string.bookmark_add
                                },
                            ),
                            tint = if (isCurrentPageBookmarked) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                hudContentColor
                            },
                        )
                    }

                    IconButton(
                        onClick = { showBookmarksSheet = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("bookmarks_list_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bookmarks,
                            contentDescription = stringResource(R.string.bookmarks_sheet_title),
                        )
                    }

                    IconButton(
                        onClick = onToggleDarkReaderBackground,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("reader_theme_toggle_button"),
                    ) {
                        Icon(
                            imageVector = if (isDarkReaderBackground) {
                                Icons.Rounded.LightMode
                            } else {
                                Icons.Rounded.DarkMode
                            },
                            contentDescription = stringResource(
                                if (isDarkReaderBackground) {
                                    R.string.reader_bg_light
                                } else {
                                    R.string.reader_bg_dark
                                },
                            ),
                        )
                    }
                }
            }
        }

        // Bottom Floating Page & Zoom Control Dock
        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn(tween(180)) + slideInVertically { it },
            exit = fadeOut(tween(180)) + slideOutVertically { it },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Surface(
                color = hudContainerColor,
                contentColor = hudContentColor,
                shadowElevation = 6.dp,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    // Page Prev / Pill / Next
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                val target = (pagerState.currentPage - 1).coerceAtLeast(0)
                                coroutineScope.launch { pagerState.animateScrollToPage(target) }
                            },
                            enabled = pagerState.currentPage > 0,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("prev_page_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.NavigateBefore,
                                contentDescription = stringResource(R.string.previous_page),
                            )
                        }

                        Surface(
                            onClick = { showJumpDialog = true },
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            shape = CircleShape,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("page_indicator_button"),
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.page_indicator_format,
                                    pagerState.currentPage + 1,
                                    state.pageCount,
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            )
                        }

                        IconButton(
                            onClick = {
                                val target = (pagerState.currentPage + 1)
                                    .coerceAtMost(state.pageCount - 1)
                                coroutineScope.launch { pagerState.animateScrollToPage(target) }
                            },
                            enabled = pagerState.currentPage < state.pageCount - 1,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("next_page_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.NavigateNext,
                                contentDescription = stringResource(R.string.next_page),
                            )
                        }
                    }

                    // Zoom Controls
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                val nextStep = (zoomDeltaRequest?.first ?: 0) + 1
                                zoomDeltaRequest = nextStep to -0.5f
                            },
                            enabled = activePageScale > 1.05f,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("zoom_out_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Remove,
                                contentDescription = stringResource(R.string.zoom_out),
                            )
                        }

                        TextButton(
                            onClick = { zoomResetTrigger += 1 },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("zoom_reset_button"),
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.zoom_percent_format,
                                    (activePageScale * 100f).roundToInt(),
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = hudContentColor,
                            )
                        }

                        IconButton(
                            onClick = {
                                val nextStep = (zoomDeltaRequest?.first ?: 0) + 1
                                zoomDeltaRequest = nextStep to 0.5f
                            },
                            enabled = activePageScale < 3.9f,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("zoom_in_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.zoom_in),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showJumpDialog) {
        JumpToPageDialog(
            currentPageOneBased = pagerState.currentPage + 1,
            pageCount = state.pageCount,
            bookmarksZeroBased = state.bookmarks,
            onDismiss = { showJumpDialog = false },
            onJumpToPageOneBased = { targetOneBased ->
                showJumpDialog = false
                val zeroBased = (targetOneBased - 1).coerceIn(0, state.pageCount - 1)
                coroutineScope.launch { pagerState.scrollToPage(zeroBased) }
            },
        )
    }

    if (showBookmarksSheet) {
        ModalBottomSheet(
            onDismissRequest = { showBookmarksSheet = false },
        ) {
            BookmarksSheetContent(
                bookmarksZeroBased = state.bookmarks,
                currentPageZeroBased = pagerState.currentPage,
                onSelectPage = { zeroBased ->
                    showBookmarksSheet = false
                    coroutineScope.launch { pagerState.scrollToPage(zeroBased) }
                },
                onRemoveBookmark = { zeroBased ->
                    onToggleBookmark(zeroBased)
                },
            )
        }
    }
}

@Composable
private fun ZoomablePdfPage(
    uriString: String,
    pageIndex: Int,
    isCurrentPage: Boolean,
    zoomResetTrigger: Int,
    zoomDeltaRequest: Pair<Int, Float>?,
    renderPage: suspend (uriString: String, pageIndex: Int, targetWidthPx: Int) -> Bitmap?,
    onScaleChanged: (Float) -> Unit,
    onSingleTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    var scale by remember(uriString, pageIndex) { mutableFloatStateOf(1f) }
    var offset by remember(uriString, pageIndex) { mutableStateOf(Offset.Zero) }
    var bitmap by remember(uriString, pageIndex) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(isCurrentPage) {
        if (!isCurrentPage && scale != 1f) {
            scale = 1f
            offset = Offset.Zero
        }
    }

    LaunchedEffect(zoomResetTrigger) {
        if (zoomResetTrigger > 0) {
            scale = 1f
            offset = Offset.Zero
            onScaleChanged(1f)
        }
    }

    LaunchedEffect(zoomDeltaRequest) {
        val delta = zoomDeltaRequest?.second ?: return@LaunchedEffect
        val updated = (scale + delta).coerceIn(1f, 4f)
        scale = updated
        if (updated <= 1.02f) {
            scale = 1f
            offset = Offset.Zero
        }
        onScaleChanged(scale)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(uriString, pageIndex) {
                detectTapGestures(
                    onTap = { onSingleTap() },
                    onDoubleTap = {
                        if (scale > 1.2f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.2f
                        }
                        onScaleChanged(scale)
                    },
                )
            }
            .pointerInput(uriString, pageIndex) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var zoom = 1f
                    var pan = Offset.Zero
                    var pastTouchSlop = false
                    val touchSlop = viewConfiguration.touchSlop

                    do {
                        val event = awaitPointerEvent()
                        val pressedCount = event.changes.count { it.pressed }
                        val canceled = event.changes.any { it.isConsumed }
                        if (canceled) break

                        if (pressedCount >= 2 || scale > 1.04f) {
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()

                            if (!pastTouchSlop) {
                                zoom *= zoomChange
                                pan += panChange
                                val centroidSize = event.calculateCentroidSize(useCurrent = false)
                                val zoomMotion = abs(1 - zoom) * centroidSize
                                val panMotion = pan.getDistance()
                                if (zoomMotion > touchSlop || panMotion > touchSlop || pressedCount >= 2) {
                                    pastTouchSlop = true
                                }
                            }

                            if (pastTouchSlop) {
                                val newScale = (scale * zoomChange).coerceIn(1f, 4f)
                                if (newScale <= 1.02f) {
                                    scale = 1f
                                    offset = Offset.Zero
                                } else {
                                    scale = newScale
                                    val maxX = (size.width * (scale - 1f)) / 2f
                                    val maxY = (size.height * (scale - 1f)) / 2f
                                    val nextOffset = offset + panChange
                                    offset = Offset(
                                        x = nextOffset.x.coerceIn(-maxX, maxX),
                                        y = nextOffset.y.coerceIn(-maxY, maxY),
                                    )
                                }
                                onScaleChanged(scale)
                                event.changes.forEach {
                                    if (it.positionChanged()) it.consume()
                                }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        val baseWidthPx = with(density) { maxWidth.toPx().toInt().coerceAtLeast(720) }
        val highResTier = if (scale > 1.75f) 2 else 1
        val targetRenderWidth = (baseWidthPx * highResTier).coerceAtMost(2400)

        LaunchedEffect(uriString, pageIndex, targetRenderWidth) {
            val rendered = renderPage(uriString, pageIndex, targetRenderWidth)
            if (rendered != null) {
                bitmap = rendered
            }
        }

        val currentBitmap = bitmap
        if (currentBitmap != null && !currentBitmap.isRecycled) {
            val ratio = currentBitmap.width.toFloat() / currentBitmap.height.toFloat().coerceAtLeast(1f)
            Image(
                bitmap = currentBitmap.asImageBitmap(),
                contentDescription = stringResource(R.string.pdf_page_desc, pageIndex + 1),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 16.dp)
                    .fillMaxWidth()
                    .aspectRatio(ratio)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    }
                    .shadow(elevation = 6.dp, shape = RoundedCornerShape(6.dp))
                    .background(Color.White, RoundedCornerShape(6.dp)),
            )
        } else {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun JumpToPageDialog(
    currentPageOneBased: Int,
    pageCount: Int,
    bookmarksZeroBased: List<Int>,
    onDismiss: () -> Unit,
    onJumpToPageOneBased: (Int) -> Unit,
) {
    var sliderValue by remember { mutableFloatStateOf(currentPageOneBased.toFloat()) }
    var textValue by remember { mutableStateOf(currentPageOneBased.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.jump_to_page_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (pageCount > 1) {
                    Slider(
                        value = sliderValue,
                        onValueChange = { value ->
                            sliderValue = value
                            textValue = value.roundToInt().coerceIn(1, pageCount).toString()
                        },
                        valueRange = 1f..pageCount.toFloat(),
                        steps = (pageCount - 2).coerceIn(0, 60),
                    )
                }

                OutlinedTextField(
                    value = textValue,
                    onValueChange = { input ->
                        val digits = input.filter { it.isDigit() }
                        textValue = digits
                        digits.toIntOrNull()?.let { num ->
                            sliderValue = num.coerceIn(1, pageCount).toFloat()
                        }
                    },
                    label = { Text(stringResource(R.string.jump_to_page_hint, pageCount)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Go,
                    ),
                    keyboardActions = KeyboardActions(
                        onGo = {
                            val parsed = textValue.toIntOrNull() ?: currentPageOneBased
                            onJumpToPageOneBased(parsed.coerceIn(1, pageCount))
                        },
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("jump_page_input"),
                )

                if (bookmarksZeroBased.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        bookmarksZeroBased.forEach { zeroBased ->
                            AssistChip(
                                onClick = { onJumpToPageOneBased(zeroBased + 1) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Bookmark,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                label = { Text(stringResource(R.string.bookmark_page_label, zeroBased + 1)) },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsed = textValue.toIntOrNull() ?: sliderValue.roundToInt()
                    onJumpToPageOneBased(parsed.coerceIn(1, pageCount))
                },
                modifier = Modifier.testTag("jump_page_confirm"),
            ) {
                Text(stringResource(R.string.go))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

@Composable
private fun BookmarksSheetContent(
    bookmarksZeroBased: List<Int>,
    currentPageZeroBased: Int,
    onSelectPage: (Int) -> Unit,
    onRemoveBookmark: (Int) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
    ) {
        Text(
            text = stringResource(R.string.bookmarks_sheet_title),
            style = MaterialTheme.typography.titleLarge,
        )
        Spacer(modifier = Modifier.height(12.dp))

        if (bookmarksZeroBased.isEmpty()) {
            Text(
                text = stringResource(R.string.no_bookmarks_yet),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 16.dp),
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(bookmarksZeroBased, key = { it }) { pageZeroBased ->
                    val isCurrent = pageZeroBased == currentPageZeroBased
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isCurrent) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectPage(pageZeroBased) },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bookmark,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = stringResource(R.string.bookmark_page_label, pageZeroBased + 1),
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = { onRemoveBookmark(pageZeroBased) },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = stringResource(R.string.bookmark_remove),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
