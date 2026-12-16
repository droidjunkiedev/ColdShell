package com.droidjunkie.multitool.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NavigateBefore
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.ZoomOutMap
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.droidjunkie.multitool.core.CrashLogger
import com.droidjunkie.multitool.core.PdfScanner
import com.droidjunkie.multitool.core.StorageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PdfReaderScreen(
    externalPdfUri: Uri?,
    onConsumedExternalPdf: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var activeUri by remember { mutableStateOf<Uri?>(null) }
    var pageCount by remember { mutableIntStateOf(0) }
    var currentPage by rememberSaveable { mutableIntStateOf(0) }
    var renderedPage by remember { mutableStateOf<Bitmap?>(null) }
    var oledInvert by rememberSaveable { mutableStateOf(false) }
    var scale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var vaultPdfs by remember { mutableStateOf<List<File>>(emptyList()) }
    var showExtractDialog by remember { mutableStateOf(false) }
    var extractStartText by remember { mutableStateOf("1") }
    var extractEndText by remember { mutableStateOf("1") }
    var extractRotation by remember { mutableIntStateOf(0) }
    var extractName by remember { mutableStateOf("extracted_pages") }

    var pfd by remember { mutableStateOf<ParcelFileDescriptor?>(null) }
    var renderer by remember { mutableStateOf<PdfRenderer?>(null) }

    val invertFilter = remember {
        ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    -1f, 0f, 0f, 0f, 255f,
                    0f, -1f, 0f, 0f, 255f,
                    0f, 0f, -1f, 0f, 255f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
    }

    fun closeRenderer() {
        runCatching { renderer?.close() }
        runCatching { pfd?.close() }
        renderer = null
        pfd = null
        pageCount = 0
        renderedPage = null
    }

    fun renderPageAt(index: Int) {
        val r = renderer ?: return
        if (r.pageCount <= 0) return
        val safeIdx = index.coerceIn(0, r.pageCount - 1)
        scope.launch {
            val bmp = withContext(Dispatchers.IO) {
                runCatching {
                    r.openPage(safeIdx).use { page ->
                        val targetW = (page.width * 2).coerceIn(720, 2200)
                        val targetH = (page.height * (targetW.toFloat() / page.width.coerceAtLeast(1))).toInt()
                            .coerceIn(720, 3200)
                        val bitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                        Canvas(bitmap).drawColor(AndroidColor.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmap
                    }
                }.onFailure {
                    CrashLogger.logError("PdfReaderScreen", "Failed rendering PDF page $safeIdx", it)
                }.getOrNull()
            }
            renderedPage = bmp
            currentPage = safeIdx
            scale = 1f
            panOffset = Offset.Zero
        }
    }

    fun openPdfUri(uri: Uri) {
        closeRenderer()
        activeUri = uri
        scope.launch {
            val opened = withContext(Dispatchers.IO) {
                runCatching {
                    val descriptor = context.contentResolver.openFileDescriptor(uri, "r")
                        ?: throw IllegalStateException("Cannot open PDF file descriptor")
                    val pdfRenderer = PdfRenderer(descriptor)
                    descriptor to pdfRenderer
                }.onFailure {
                    CrashLogger.logError("PdfReaderScreen", "Failed opening PDF URI", it)
                }.getOrNull()
            }
            if (opened != null) {
                pfd = opened.first
                renderer = opened.second
                pageCount = opened.second.pageCount
                renderPageAt(0)
            } else {
                onShowMessage("Unable to open PDF document")
            }
        }
    }

    fun refreshVaultPdfs() {
        scope.launch {
            vaultPdfs = withContext(Dispatchers.IO) { PdfScanner.listSavedPdfs(context) }
        }
    }

    LaunchedEffect(Unit) { refreshVaultPdfs() }

    LaunchedEffect(externalPdfUri) {
        if (externalPdfUri != null) {
            openPdfUri(externalPdfUri)
            onConsumedExternalPdf()
        }
    }

    DisposableEffect(Unit) {
        onDispose { closeRenderer() }
    }

    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) openPdfUri(uri)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Controls header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Filled.FolderOpen, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Open PDF")
            }

            FilterChip(
                selected = oledInvert,
                onClick = { oledInvert = !oledInvert },
                leadingIcon = { Icon(Icons.Filled.DarkMode, contentDescription = null) },
                label = { Text("OLED Invert") }
            )

            Spacer(Modifier.weight(1f))

            if (activeUri != null) {
                IconButton(onClick = {
                    scale = 1f
                    panOffset = Offset.Zero
                }) {
                    Icon(Icons.Filled.ZoomOutMap, contentDescription = "Reset zoom")
                }
            }
        }

        if (renderedPage != null && pageCount > 0) {
            // Interactive pinch-to-zoom viewport
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(if (oledInvert) Color.Black else MaterialTheme.colorScheme.surfaceContainerLowest)
                    .clipToBounds()
                    .pointerInput(currentPage) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val newScale = (scale * zoom).coerceIn(1f, 4f)
                            scale = newScale
                            panOffset = if (newScale > 1.05f) {
                                Offset(
                                    x = (panOffset.x + pan.x).coerceIn(-800f * newScale, 800f * newScale),
                                    y = (panOffset.y + pan.y).coerceIn(-1200f * newScale, 1200f * newScale)
                                )
                            } else {
                                Offset.Zero
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                renderedPage?.let { bmp ->
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "PDF Page ${currentPage + 1}",
                        contentScale = ContentScale.Fit,
                        colorFilter = if (oledInvert) invertFilter else null,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(
                                scaleX = scale,
                                scaleY = scale,
                                translationX = panOffset.x,
                                translationY = panOffset.y
                            )
                    )
                }
            }

            // Page jump slider & Save Copy to Vault
            ElevatedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(
                            enabled = currentPage > 0,
                            onClick = { renderPageAt(currentPage - 1) }
                        ) { Icon(Icons.AutoMirrored.Filled.NavigateBefore, contentDescription = "Previous page") }

                        Text(
                            text = "Page ${currentPage + 1} / $pageCount  •  ${String.format(Locale.US, "%.1fx", scale)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )

                        IconButton(
                            enabled = currentPage < pageCount - 1,
                            onClick = { renderPageAt(currentPage + 1) }
                        ) { Icon(Icons.AutoMirrored.Filled.NavigateNext, contentDescription = "Next page") }
                    }

                    if (pageCount > 1) {
                        Slider(
                            value = currentPage.toFloat(),
                            onValueChange = { renderPageAt(it.toInt()) },
                            valueRange = 0f..(pageCount - 1).toFloat()
                        )
                    }

                    val uriToSave = activeUri
                    if (uriToSave != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(
                                onClick = {
                                    scope.launch {
                                        runCatching {
                                            withContext(Dispatchers.IO) {
                                                val dir = PdfScanner.pdfsDirectory(context).apply { mkdirs() }
                                                val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                                                val dest = File(dir, "vault_$stamp.pdf")
                                                context.contentResolver.openInputStream(uriToSave)?.use { input ->
                                                    FileOutputStream(dest).use { output -> input.copyTo(output) }
                                                } ?: throw IllegalStateException("Cannot read source PDF")
                                                dest
                                            }
                                        }.onSuccess { saved ->
                                            refreshVaultPdfs()
                                            onShowMessage("Saved copy to vault: ${saved.name}")
                                        }.onFailure {
                                            CrashLogger.logError("PdfReaderScreen", "Save copy to vault failed", it)
                                            onShowMessage("Save failed: ${it.message}")
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Save, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("Save Vault")
                            }
                            OutlinedButton(
                                onClick = {
                                    extractStartText = (currentPage + 1).toString()
                                    extractEndText = pageCount.toString()
                                    showExtractDialog = true
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.RotateRight, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("Extract/Rotate")
                            }
                        }
                    }
                }
            }
        } else {
            // Empty viewer state + quick open from private vault
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    EmptyStateCard(
                        "Open any PDF from your device, set ColdShell as your system PDF viewer, or tap a private vault PDF below."
                    )
                }
                if (vaultPdfs.isNotEmpty()) {
                    item { SectionHeader(title = "Private Vault PDFs (${vaultPdfs.size})") }
                    items(vaultPdfs, key = { it.absolutePath }) { pdf ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { openPdfUri(PdfScanner.getShareUri(context, pdf)) }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.PictureAsPdf, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(pdf.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${StorageManager.formatBytes(pdf.length())} • ${formatTimestamp(pdf.lastModified())}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showExtractDialog && activeUri != null) {
        val src = activeUri!!
        AlertDialog(
            onDismissRequest = { showExtractDialog = false },
            title = { Text("Extract & Rotate PDF Pages") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = extractStartText,
                            onValueChange = { extractStartText = it.filter { c -> c.isDigit() } },
                            label = { Text("From page") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = extractEndText,
                            onValueChange = { extractEndText = it.filter { c -> c.isDigit() } },
                            label = { Text("To page (max $pageCount)") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0, 90, 180, 270).forEach { deg ->
                            FilterChip(
                                selected = extractRotation == deg,
                                onClick = { extractRotation = deg },
                                label = { Text("${deg}°") }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = extractName,
                        onValueChange = { extractName = it },
                        label = { Text("Output filename") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val s = (extractStartText.toIntOrNull() ?: 1).coerceIn(1, pageCount)
                    val e = (extractEndText.toIntOrNull() ?: pageCount).coerceIn(s, pageCount)
                    showExtractDialog = false
                    scope.launch {
                        runCatching {
                            PdfScanner.extractAndRotatePdfPages(context, src, s, e, extractRotation, extractName)
                        }.onSuccess { out ->
                            refreshVaultPdfs()
                            onShowMessage("Saved ${out.name} to filesDir/pdfs/")
                        }.onFailure {
                            onShowMessage("Extract failed: ${it.message}")
                        }
                    }
                }) { Text("Export") }
            },
            dismissButton = { TextButton(onClick = { showExtractDialog = false }) { Text("Cancel") } }
        )
    }
}
