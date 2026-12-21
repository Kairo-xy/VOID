package com.voidexplorer.app.ui.screens

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.voidexplorer.app.core.model.VoidFileCategory
import com.voidexplorer.app.core.model.VoidFileNode
import com.voidexplorer.app.core.util.FileSizeFormatter
import com.voidexplorer.app.data.archive.ArchiveInspectionResult
import com.voidexplorer.app.data.archive.VoidArchiveEngine
import com.voidexplorer.app.data.storage.StorageRepository
import com.voidexplorer.app.ui.theme.VoidThemeTokens
import com.voidexplorer.app.ui.theme.tabular
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun FilePreviewDialog(
    node: VoidFileNode,
    storageRepository: StorageRepository,
    archiveEngine: VoidArchiveEngine,
    onShare: () -> Unit,
    onOpenWith: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = VoidThemeTokens.palette
    val category = remember(node) {
        FileSizeFormatter.classifyCategory(node.extension, node.mimeType, node.relativePath)
    }
    val isText = node.extension.lowercase() in FileSizeFormatter.TEXT_PREVIEW_EXTS || node.mimeType.startsWith("text/")
    val isPdf = node.extension.equals("pdf", ignoreCase = true) || node.mimeType == "application/pdf"
    val isZip = node.extension.equals("zip", ignoreCase = true) || node.mimeType.contains("zip")

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = palette.canvas,
            modifier = Modifier.fillMaxSize()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close preview", tint = palette.primaryText)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            node.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "${FileSizeFormatter.formatBytes(node.sizeBytes)} · ${node.mimeType}",
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            color = palette.tertiaryText,
                            maxLines = 1
                        )
                    }
                    IconButton(onClick = onShare) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share", tint = palette.secondaryText)
                    }
                    IconButton(onClick = onOpenWith) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Open with", tint = palette.accent)
                    }
                }

                // Body
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(palette.secondaryCanvas)
                ) {
                    when {
                        category == VoidFileCategory.IMAGES -> ZoomableImagePreview(node.uri)
                        isPdf -> PdfPagePreview(Uri.parse(node.uri))
                        isZip -> ZipListingPreview(Uri.parse(node.uri), archiveEngine)
                        isText -> TextHeadPreview(Uri.parse(node.uri), storageRepository)
                        else -> GenericMetadataPreview(node = node, onOpenWith = onOpenWith)
                    }
                }
            }
        }
    }
}

@Composable
private fun ZoomableImagePreview(uri: String) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val newScale = (scale * zoom).coerceIn(1f, 5f)
                    scale = newScale
                    offset = if (newScale > 1f) offset + pan else Offset.Zero
                }
            },
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = uri,
            contentDescription = "Image preview",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(
                    scaleX = scale,
                    scaleY = scale,
                    translationX = offset.x,
                    translationY = offset.y
                )
        )
    }
}

@Composable
private fun TextHeadPreview(uri: Uri, storageRepository: StorageRepository) {
    val palette = VoidThemeTokens.palette
    var text by remember { mutableStateOf<String?>(null) }
    var truncated by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(uri) {
        val result = storageRepository.readTextHead(uri, maxChars = 64_000)
        result.onSuccess { (body, isTrunc) ->
            text = body
            truncated = isTrunc
        }.onFailure {
            error = it.message ?: "Unable to read text"
        }
    }

    when {
        error != null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(error ?: "", color = palette.danger)
        }
        text == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = palette.accent)
        }
        else -> Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            if (truncated) {
                Text(
                    "Showing first 64 KB (streaming head preview)",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.accent,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }
            Text(
                text = text.orEmpty(),
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                color = palette.primaryText
            )
        }
    }
}

@Composable
private fun PdfPagePreview(uri: Uri) {
    val context = LocalContext.current
    val palette = VoidThemeTokens.palette
    var pageIndex by remember { mutableIntStateOf(0) }
    var pageCount by remember { mutableIntStateOf(0) }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(uri, pageIndex) {
        withContext(Dispatchers.IO) {
            runCatching {
                val pfd: ParcelFileDescriptor = context.contentResolver.openFileDescriptor(uri, "r")
                    ?: throw IllegalStateException("Cannot open PDF")
                pfd.use {
                    PdfRenderer(it).use { renderer ->
                        pageCount = renderer.pageCount
                        if (pageCount == 0) return@use
                        val safeIdx = pageIndex.coerceIn(0, pageCount - 1)
                        renderer.openPage(safeIdx).use { page ->
                            val bmp = Bitmap.createBitmap(page.width * 2, page.height * 2, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(android.graphics.Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bitmap = bmp
                        }
                    }
                }
            }.onFailure { error = it.message ?: "Unable to render PDF" }
        }
    }

    DisposableEffect(Unit) {
        onDispose { bitmap = null }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            when {
                error != null -> Text(error ?: "", color = palette.danger)
                bitmap != null -> Image(
                    bitmap = bitmap!!.asImageBitmap(),
                    contentDescription = "PDF page ${pageIndex + 1}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(12.dp)
                )
                else -> CircularProgressIndicator(color = palette.accent)
            }
        }
        if (pageCount > 1) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { if (pageIndex > 0) pageIndex-- }, enabled = pageIndex > 0) {
                    Icon(Icons.AutoMirrored.Rounded.NavigateBefore, contentDescription = "Previous page", tint = palette.primaryText)
                }
                Text(
                    "Page ${pageIndex + 1} / $pageCount",
                    style = MaterialTheme.typography.labelLarge.tabular(),
                    color = palette.primaryText
                )
                IconButton(onClick = { if (pageIndex < pageCount - 1) pageIndex++ }, enabled = pageIndex < pageCount - 1) {
                    Icon(Icons.AutoMirrored.Rounded.NavigateNext, contentDescription = "Next page", tint = palette.primaryText)
                }
            }
        }
    }
}

@Composable
private fun ZipListingPreview(uri: Uri, archiveEngine: VoidArchiveEngine) {
    val palette = VoidThemeTokens.palette
    var result by remember { mutableStateOf<ArchiveInspectionResult?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(uri) {
        archiveEngine.inspectArchive(uri)
            .onSuccess { result = it }
            .onFailure { error = it.message ?: "Could not inspect archive" }
    }

    when {
        error != null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(error ?: "", color = palette.danger)
        }
        result == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = palette.accent)
        }
        else -> {
            val info = result!!
            Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                Text(
                    "${info.entryCount} entries · ${FileSizeFormatter.formatBytes(info.totalUncompressedBytes)} uncompressed",
                    style = MaterialTheme.typography.labelLarge.tabular(),
                    color = palette.accent
                )
                if (info.isEncrypted) {
                    Text(
                        "Password-protected entries detected. Use VOID Lab → Archive to enter a password.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.warning
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(info.entries, key = { it.name }) { entry ->
                        Surface(
                            color = palette.surface,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, palette.border)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Archive, contentDescription = null, tint = palette.secondaryText, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    entry.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.primaryText,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    FileSizeFormatter.formatBytes(entry.uncompressedSize),
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    color = palette.tertiaryText
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GenericMetadataPreview(node: VoidFileNode, onOpenWith: () -> Unit) {
    val palette = VoidThemeTokens.palette
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(node.displayName, style = MaterialTheme.typography.titleLarge, color = palette.primaryText)
        Spacer(modifier = Modifier.height(8.dp))
        Text("Size: ${FileSizeFormatter.formatBytes(node.sizeBytes)} (${FileSizeFormatter.formatExactBytes(node.sizeBytes)})", style = MaterialTheme.typography.bodyMedium.tabular(), color = palette.secondaryText)
        Text("Type: ${node.mimeType}", style = MaterialTheme.typography.bodyMedium, color = palette.tertiaryText)
        Text("Modified: ${FileSizeFormatter.formatDateTime(node.lastModifiedMs)}", style = MaterialTheme.typography.bodyMedium.tabular(), color = palette.tertiaryText)
        Spacer(modifier = Modifier.height(20.dp))
        Button(
            onClick = onOpenWith,
            colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent)
        ) {
            Text("Open With System App")
        }
    }
}
