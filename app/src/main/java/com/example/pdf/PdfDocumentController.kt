package com.example.pdf

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException

data class PdfDocumentMetadata(
    val uriString: String,
    val displayName: String,
    val pageCount: Int,
)

class PdfDocumentController {
    private val renderMutex = Mutex()
    private var fileDescriptor: ParcelFileDescriptor? = null
    private var pdfRenderer: PdfRenderer? = null
    private var activeUriString: String? = null

    private val bitmapCache: LruCache<String, Bitmap> = object : LruCache<String, Bitmap>(
        ((Runtime.getRuntime().maxMemory() / 1024L) / 8L)
            .toInt()
            .coerceIn(8 * 1024, 32 * 1024)
    ) {
        override fun sizeOf(key: String, value: Bitmap): Int {
            return (value.byteCount / 1024).coerceAtLeast(1)
        }
    }

    suspend fun openDocument(context: Context, uri: Uri): PdfDocumentMetadata =
        withContext(Dispatchers.IO) {
            renderMutex.withLock {
                closeLocked()

                val resolver = context.contentResolver
                val displayName = resolveDisplayName(resolver, uri)
                val pfd = resolver.openFileDescriptor(uri, "r")
                    ?: throw IOException("Unable to open PDF file descriptor")

                try {
                    val renderer = PdfRenderer(pfd)
                    val count = renderer.pageCount
                    if (count <= 0) {
                        renderer.close()
                        pfd.close()
                        throw IOException("PDF contains no pages")
                    }

                    fileDescriptor = pfd
                    pdfRenderer = renderer
                    activeUriString = uri.toString()

                    PdfDocumentMetadata(
                        uriString = uri.toString(),
                        displayName = displayName,
                        pageCount = count,
                    )
                } catch (e: Exception) {
                    runCatching { pfd.close() }
                    closeLocked()
                    throw e
                }
            }
        }

    suspend fun renderPage(
        uriString: String,
        pageIndex: Int,
        targetWidthPx: Int,
    ): Bitmap? = withContext(Dispatchers.IO) {
        val safeWidth = targetWidthPx.coerceIn(480, MAX_BITMAP_EDGE_PX)
        val cacheKey = "$uriString:$pageIndex:$safeWidth"
        bitmapCache.get(cacheKey)?.let { cached ->
            if (!cached.isRecycled) return@withContext cached
        }

        renderMutex.withLock {
            val renderer = pdfRenderer ?: return@withLock null
            if (activeUriString != uriString) return@withLock null
            if (pageIndex !in 0 until renderer.pageCount) return@withLock null

            bitmapCache.get(cacheKey)?.let { cached ->
                if (!cached.isRecycled) return@withLock cached
            }

            var page: PdfRenderer.Page? = null
            return@withLock try {
                page = renderer.openPage(pageIndex)
                val pageWidth = page.width.coerceAtLeast(1)
                val pageHeight = page.height.coerceAtLeast(1)
                val aspectRatio = pageHeight.toFloat() / pageWidth.toFloat()

                var renderWidth = safeWidth
                var renderHeight = (renderWidth * aspectRatio).toInt().coerceAtLeast(1)
                if (renderHeight > MAX_BITMAP_EDGE_PX) {
                    renderHeight = MAX_BITMAP_EDGE_PX
                    renderWidth = (renderHeight / aspectRatio).toInt().coerceAtLeast(1)
                }

                val bitmap = Bitmap.createBitmap(
                    renderWidth,
                    renderHeight,
                    Bitmap.Config.ARGB_8888,
                )
                bitmap.eraseColor(Color.WHITE)
                page.render(
                    bitmap,
                    null,
                    null,
                    PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY,
                )
                bitmapCache.put(cacheKey, bitmap)
                bitmap
            } catch (_: Exception) {
                null
            } finally {
                runCatching { page?.close() }
            }
        }
    }

    suspend fun close() = withContext(Dispatchers.IO) {
        renderMutex.withLock {
            closeLocked()
        }
    }

    private fun closeLocked() {
        bitmapCache.evictAll()
        runCatching { pdfRenderer?.close() }
        runCatching { fileDescriptor?.close() }
        pdfRenderer = null
        fileDescriptor = null
        activeUriString = null
    }

    private fun resolveDisplayName(resolver: ContentResolver, uri: Uri): String {
        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = cursor.getString(idx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        }
        val segment = uri.lastPathSegment?.substringAfterLast('/')
        return if (!segment.isNullOrBlank()) segment else "Document.pdf"
    }

    private companion object {
        const val MAX_BITMAP_EDGE_PX = 2400
    }
}
