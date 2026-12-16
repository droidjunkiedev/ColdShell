package com.droidjunkie.multitool.ui.screens

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.droidjunkie.multitool.core.CatcherStateManager
import com.droidjunkie.multitool.core.CatcherToggleResult
import com.droidjunkie.multitool.core.CleanOutputFormat
import com.droidjunkie.multitool.core.DownscalePreset
import com.droidjunkie.multitool.core.ExifReport
import com.droidjunkie.multitool.core.ExifScrubber
import com.droidjunkie.multitool.core.LinkSanitizer
import com.droidjunkie.multitool.core.MediaStripAction
import com.droidjunkie.multitool.core.MediaStripper
import com.droidjunkie.multitool.core.PdfPageDraft
import com.droidjunkie.multitool.core.PdfScanner
import com.droidjunkie.multitool.core.QrGenerator
import com.droidjunkie.multitool.core.ReceiptParser
import com.droidjunkie.multitool.core.SanitizeOptions
import com.droidjunkie.multitool.core.SanitizeResult
import com.droidjunkie.multitool.core.ScannedBarcodeResult
import com.droidjunkie.multitool.core.ScrubMode
import com.droidjunkie.multitool.core.ScrubOptions
import com.droidjunkie.multitool.core.SelectiveTagOptions
import com.droidjunkie.multitool.core.StorageManager
import com.droidjunkie.multitool.widget.CatcherToggleWidget
import com.droidjunkie.multitool.data.AppPreferences
import com.droidjunkie.multitool.data.ClipboardSnapEntity
import com.droidjunkie.multitool.data.MultiToolDatabase
import com.droidjunkie.multitool.data.NotificationFilterMode
import com.droidjunkie.multitool.data.NotificationLogEntity
import com.droidjunkie.multitool.data.PreferencesManager
import com.droidjunkie.multitool.data.QrHistoryEntity
import com.droidjunkie.multitool.data.ReceiptEntity
import com.droidjunkie.multitool.data.SanitizedLinkEntity
import com.droidjunkie.multitool.service.MultiToolNotificationListener
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

// =================================================================================================
// 1. RECEIPTS & DOCS (Sub-Tabs: Receipt Vault | PDF Scanner & Merger)
// =================================================================================================

@Composable
fun ReceiptsDocsScreen(
    database: MultiToolDatabase,
    triggerQuickScan: Boolean,
    onConsumedQuickScan: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(triggerQuickScan) {
        if (triggerQuickScan) {
            selectedTab = 0
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        WorkbenchSubTabs(
            tabs = listOf("Receipt Vault", "PDF Scanner & Merger", "Media & File Viewer", "Library Q&A & Bundles"),
            selectedIndex = selectedTab,
            onSelect = { selectedTab = it }
        )
        when (selectedTab) {
            0 -> ReceiptVaultTab(
                database = database,
                triggerQuickScan = triggerQuickScan,
                onConsumedQuickScan = onConsumedQuickScan,
                onShowMessage = onShowMessage
            )

            1 -> PdfScannerTab(onShowMessage = onShowMessage)

            2 -> MediaFileReaderScreen(onShowMessage = onShowMessage)

            else -> ReferenceLibraryAndBundlesTab(
                database = database,
                onShowMessage = onShowMessage
            )
        }
    }
}

@Composable
private fun ReceiptVaultTab(
    database: MultiToolDatabase,
    triggerQuickScan: Boolean,
    onConsumedQuickScan: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = remember(database) { database.receiptDao() }
    val savedReceipts by dao.observeAll().collectAsStateWithLifecycle(initialValue = emptyList())

    var editingId by remember { mutableStateOf<Long?>(null) }
    var merchant by rememberSaveable { mutableStateOf("") }
    var date by rememberSaveable {
        mutableStateOf(SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()))
    }
    var totalText by rememberSaveable { mutableStateOf("") }
    var currency by rememberSaveable { mutableStateOf("$") }
    var returnWindowText by rememberSaveable { mutableStateOf("30") }
    var notes by rememberSaveable { mutableStateOf("") }
    var rawText by rememberSaveable { mutableStateOf("") }
    var photoPath by rememberSaveable { mutableStateOf("") }
    var itemCount by rememberSaveable { mutableIntStateOf(0) }
    var isScanning by remember { mutableStateOf(false) }
    var pendingCaptureUri by remember { mutableStateOf<Uri?>(null) }
    var previewPhotoFile by remember { mutableStateOf<File?>(null) }

    fun scanReceiptImage(uri: Uri) {
        scope.launch {
            isScanning = true
            runCatching {
                val savedFile = ReceiptParser.saveReceiptPhotoToVault(context, uri)
                val parsed = ReceiptParser.recognizeAndParse(context, uri)
                savedFile to parsed
            }.onSuccess { (file, parsed) ->
                photoPath = file.absolutePath
                merchant = parsed.merchant
                date = parsed.date
                totalText = String.format(Locale.US, "%.2f", parsed.total)
                currency = parsed.currency
                rawText = parsed.rawText
                itemCount = parsed.lineItems.size
                onShowMessage("OCR complete — review & save to Receipt Vault")
            }.onFailure {
                onShowMessage("Receipt scan failed: ${it.message}")
            }
            isScanning = false
        }
    }

    val galleryPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) scanReceiptImage(uri) }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { ok ->
        val uri = pendingCaptureUri
        if (ok && uri != null) scanReceiptImage(uri)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val uri = createTempCaptureUri(context, "receipt")
            pendingCaptureUri = uri
            cameraLauncher.launch(uri)
        } else {
            onShowMessage("Camera permission denied — use Gallery instead")
        }
    }

    fun launchCameraScan() {
        val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            val uri = createTempCaptureUri(context, "receipt")
            pendingCaptureUri = uri
            cameraLauncher.launch(uri)
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    LaunchedEffect(triggerQuickScan) {
        if (triggerQuickScan) {
            onConsumedQuickScan()
            launchCameraScan()
        }
    }

    fun resetEditor() {
        editingId = null
        merchant = ""
        date = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        totalText = ""
        currency = "$"
        returnWindowText = "30"
        notes = ""
        rawText = ""
        photoPath = ""
        itemCount = 0
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            HeroWorkbenchCard {
                Text(
                    text = "Offline Receipt Vault",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Capture or import receipts for on-device ML Kit OCR. Photos stay privately in filesDir/receipts/.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { launchCameraScan() },
                        enabled = !isScanning,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.CameraAlt, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Camera Scan")
                    }
                    FilledTonalButton(
                        onClick = {
                            galleryPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !isScanning,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Import Photo")
                    }
                }
            }
        }

        if (isScanning) {
            item {
                Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (editingId != null) "Edit Saved Receipt" else "Receipt Editor",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (editingId != null || merchant.isNotBlank() || photoPath.isNotBlank()) {
                            TextButton(onClick = { resetEditor() }) { Text("Clear Form") }
                        }
                    }

                    if (photoPath.isNotBlank()) {
                        val file = remember(photoPath) { File(photoPath) }
                        val thumb by produceState<Bitmap?>(null, photoPath) {
                            value = withContext(Dispatchers.IO) { decodeSampledBitmap(file, 480) }
                        }
                        thumb?.let { bmp ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { previewPhotoFile = file }
                            ) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Receipt photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = merchant,
                        onValueChange = { merchant = it },
                        label = { Text("Store / Merchant") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = totalText,
                            onValueChange = { totalText = it },
                            label = { Text("Total ($currency)") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = date,
                            onValueChange = { date = it },
                            label = { Text("Date") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = returnWindowText,
                            onValueChange = { returnWindowText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Return Window (days)") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = currency,
                            onValueChange = { if (it.length <= 3) currency = it.ifEmpty { "$" } },
                            label = { Text("Currency") },
                            modifier = Modifier.width(104.dp),
                            singleLine = true
                        )
                    }

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notes / Warranty / Order #") },
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 2
                    )

                    OutlinedTextField(
                        value = rawText,
                        onValueChange = { rawText = it },
                        label = { Text("OCR / Pasted Receipt Text") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        maxLines = 4
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                if (rawText.isNotBlank()) {
                                    val parsed = ReceiptParser.parseText(rawText)
                                    merchant = parsed.merchant
                                    date = parsed.date
                                    totalText = String.format(Locale.US, "%.2f", parsed.total)
                                    currency = parsed.currency
                                    itemCount = parsed.lineItems.size
                                }
                            },
                            enabled = rawText.isNotBlank()
                        ) {
                            Text("Re-Parse OCR")
                        }

                        Button(
                            onClick = {
                                val parsedTotal = totalText.trim().toDoubleOrNull() ?: 0.0
                                val window = returnWindowText.toIntOrNull() ?: 30
                                val entity = ReceiptEntity(
                                    id = editingId ?: 0L,
                                    merchant = merchant.trim().ifBlank { "Unnamed Merchant" },
                                    date = date.trim().ifBlank { "Undated" },
                                    totalAmount = parsedTotal,
                                    currency = currency.ifBlank { "$" },
                                    returnWindowDays = window,
                                    notes = notes.trim(),
                                    photoPath = photoPath,
                                    itemCount = itemCount,
                                    rawText = rawText
                                )
                                scope.launch {
                                    if (editingId != null) dao.update(entity) else dao.insert(entity)
                                    onShowMessage(if (editingId != null) "Updated receipt" else "Saved to Receipt Vault")
                                    resetEditor()
                                }
                            },
                            enabled = merchant.isNotBlank() || totalText.isNotBlank(),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Save, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (editingId != null) "Update Receipt" else "Save Receipt")
                        }
                    }
                }
            }
        }

        item {
            val totalSpent = savedReceipts.sumOf { it.totalAmount }
            val sym = savedReceipts.firstOrNull()?.currency ?: "$"
            SectionHeader(
                title = "Vault (${savedReceipts.size} • ${formatCurrency(sym, totalSpent)})",
                showClear = savedReceipts.isNotEmpty(),
                onClear = {
                    scope.launch {
                        savedReceipts.forEach { ReceiptParser.deleteReceiptPhoto(it.photoPath) }
                        dao.clearAll()
                        onShowMessage("Cleared Receipt Vault")
                    }
                }
            )
        }

        if (savedReceipts.isEmpty()) {
            item {
                EmptyStateCard("No receipts saved yet. Scan with camera, import a photo, or enter manually above.")
            }
        } else {
            items(savedReceipts, key = { it.id }) { receipt ->
                val daysElapsed = TimeUnit.MILLISECONDS.toDays(
                    (System.currentTimeMillis() - receipt.timestamp).coerceAtLeast(0L)
                ).toInt()
                val daysLeft = (receipt.returnWindowDays - daysElapsed).coerceAtLeast(0)

                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = receipt.merchant,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${receipt.date} • Return: ${daysLeft}d left (${receipt.returnWindowDays}d)",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (daysLeft <= 3 && receipt.returnWindowDays > 0) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                            if (receipt.notes.isNotBlank()) {
                                Text(
                                    text = receipt.notes,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Text(
                            text = formatCurrency(receipt.currency, receipt.totalAmount),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (receipt.photoPath.isNotBlank() && File(receipt.photoPath).exists()) {
                            IconButton(onClick = { previewPhotoFile = File(receipt.photoPath) }) {
                                Icon(Icons.Filled.Image, contentDescription = "View receipt photo")
                            }
                        }
                        IconButton(
                            onClick = {
                                editingId = receipt.id
                                merchant = receipt.merchant
                                date = receipt.date
                                totalText = String.format(Locale.US, "%.2f", receipt.totalAmount)
                                currency = receipt.currency
                                returnWindowText = receipt.returnWindowDays.toString()
                                notes = receipt.notes
                                rawText = receipt.rawText
                                photoPath = receipt.photoPath
                                itemCount = receipt.itemCount
                            }
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = "Edit receipt")
                        }
                        IconButton(
                            onClick = {
                                scope.launch {
                                    ReceiptParser.deleteReceiptPhoto(receipt.photoPath)
                                    dao.deleteById(receipt.id)
                                }
                            }
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete receipt")
                        }
                    }
                }
            }
        }
    }

    previewPhotoFile?.let { file ->
        FullScreenFilePreviewDialog(
            file = file,
            subtitle = "Private receipt photo",
            onDismiss = { previewPhotoFile = null },
            onShare = {
                val uri = ExifScrubber.getShareUri(context, file)
                shareFileUri(context, uri, "image/jpeg", "Share receipt photo")
            },
            onDelete = null
        )
    }
}

@Composable
private fun PdfScannerTab(onShowMessage: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var pages by remember { mutableStateOf<List<PdfPageDraft>>(emptyList()) }
    var nextPageId by remember { mutableLongStateOf(1L) }
    var docTitle by rememberSaveable { mutableStateOf("document") }
    var isExporting by remember { mutableStateOf(false) }
    var savedPdfs by remember { mutableStateOf<List<File>>(emptyList()) }
    var pendingCaptureUri by remember { mutableStateOf<Uri?>(null) }

    fun refreshPdfs() {
        scope.launch {
            savedPdfs = withContext(Dispatchers.IO) { PdfScanner.listSavedPdfs(context) }
        }
    }

    LaunchedEffect(Unit) { refreshPdfs() }

    val multiPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(20)
    ) { uris ->
        if (uris.isNotEmpty()) {
            val added = uris.map { uri -> PdfPageDraft(id = nextPageId++, sourceUri = uri) }
            pages = pages + added
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { ok ->
        val uri = pendingCaptureUri
        if (ok && uri != null) {
            pages = pages + PdfPageDraft(id = nextPageId++, sourceUri = uri, highContrastBw = true)
        }
    }

    val cameraPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val uri = createTempCaptureUri(context, "pdfpage")
            pendingCaptureUri = uri
            cameraLauncher.launch(uri)
        } else {
            onShowMessage("Camera permission denied")
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            HeroWorkbenchCard {
                Text(
                    text = "Offline PDF Scanner & Merger",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Build multi-page PDFs natively with android.graphics.pdf.PdfDocument. Exported strictly to filesDir/pdfs/.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                                PackageManager.PERMISSION_GRANTED
                            ) {
                                val uri = createTempCaptureUri(context, "pdfpage")
                                pendingCaptureUri = uri
                                cameraLauncher.launch(uri)
                            } else {
                                cameraPermLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.CameraAlt, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Scan Page")
                    }
                    FilledTonalButton(
                        onClick = {
                            multiPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Add Photos")
                    }
                }
            }
        }

        if (pages.isNotEmpty()) {
            item {
                OutlinedTextField(
                    value = docTitle,
                    onValueChange = { docTitle = it },
                    label = { Text("PDF File Name") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }

            items(pages.size, key = { pages[it].id }) { index ->
                val draft = pages[index]
                val thumb by produceState<Bitmap?>(null, draft.sourceUri) {
                    value = withContext(Dispatchers.IO) {
                        decodeSampledBitmapFromUri(context, draft.sourceUri, 180)
                    }
                }
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            thumb?.let {
                                Image(
                                    bitmap = it.asImageBitmap(),
                                    contentDescription = "Page ${index + 1}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } ?: Icon(Icons.Filled.Image, contentDescription = null)
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Page ${index + 1}", fontWeight = FontWeight.Medium)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = draft.highContrastBw,
                                    onCheckedChange = { checked ->
                                        pages = pages.toMutableList().also {
                                            it[index] = draft.copy(highContrastBw = checked)
                                        }
                                    }
                                )
                                Text("B&W High-Contrast", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        IconButton(
                            enabled = index > 0,
                            onClick = {
                                val mutable = pages.toMutableList()
                                val item = mutable.removeAt(index)
                                mutable.add(index - 1, item)
                                pages = mutable
                            }
                        ) { Icon(Icons.Filled.ArrowUpward, contentDescription = "Move up") }
                        IconButton(
                            enabled = index < pages.lastIndex,
                            onClick = {
                                val mutable = pages.toMutableList()
                                val item = mutable.removeAt(index)
                                mutable.add(index + 1, item)
                                pages = mutable
                            }
                        ) { Icon(Icons.Filled.ArrowDownward, contentDescription = "Move down") }
                        IconButton(
                            onClick = { pages = pages.filterNot { it.id == draft.id } }
                        ) { Icon(Icons.Filled.Delete, contentDescription = "Remove page") }
                    }
                }
            }

            item {
                Button(
                    onClick = {
                        scope.launch {
                            isExporting = true
                            runCatching { PdfScanner.exportPagesToPdf(context, pages, docTitle) }
                                .onSuccess { file ->
                                    pages = emptyList()
                                    refreshPdfs()
                                    onShowMessage("Exported ${file.name}")
                                }
                                .onFailure { onShowMessage("PDF export failed: ${it.message}") }
                            isExporting = false
                        }
                    },
                    enabled = !isExporting,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isExporting) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Filled.PictureAsPdf, contentDescription = null)
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("Merge & Export ${pages.size}-Page PDF")
                }
            }
        }

        item {
            SectionHeader(
                title = "Saved PDFs (${savedPdfs.size})",
                showClear = savedPdfs.isNotEmpty(),
                onClear = {
                    scope.launch {
                        withContext(Dispatchers.IO) { savedPdfs.forEach { PdfScanner.deletePdf(it) } }
                        refreshPdfs()
                    }
                }
            )
        }

        if (savedPdfs.isEmpty()) {
            item { EmptyStateCard("Exported multi-page PDFs are saved privately in filesDir/pdfs/.") }
        } else {
            items(savedPdfs, key = { it.absolutePath }) { pdf ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.PictureAsPdf, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(pdf.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(
                                "${StorageManager.formatBytes(pdf.length())} • ${formatTimestamp(pdf.lastModified())}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = {
                            val uri = PdfScanner.getShareUri(context, pdf)
                            shareFileUri(context, uri, "application/pdf", "Share PDF")
                        }) { Icon(Icons.Filled.Share, contentDescription = "Share PDF") }
                        IconButton(onClick = {
                            scope.launch {
                                withContext(Dispatchers.IO) { PdfScanner.deletePdf(pdf) }
                                refreshPdfs()
                            }
                        }) { Icon(Icons.Filled.Delete, contentDescription = "Delete PDF") }
                    }
                }
            }
        }
    }
}

// =================================================================================================
// 2. CLEANLINK & QR (Sub-Tabs: Link Sanitizer | Safe QR Scanner)
// =================================================================================================

@Composable
fun CleanLinkQrScreen(
    database: MultiToolDatabase,
    preferencesManager: PreferencesManager,
    preferences: AppPreferences,
    initialSharedText: String?,
    onConsumedInitialText: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(initialSharedText) {
        if (!initialSharedText.isNullOrBlank()) selectedTab = 0
    }

    Column(modifier = Modifier.fillMaxSize()) {
        WorkbenchSubTabs(
            tabs = listOf("Link Sanitizer & QR", "Safe QR Scanner", "Optical QR Transfer"),
            selectedIndex = selectedTab,
            onSelect = { selectedTab = it }
        )
        when (selectedTab) {
            0 -> LinkSanitizerAndQrTab(
                database = database,
                preferencesManager = preferencesManager,
                preferences = preferences,
                initialInput = initialSharedText,
                onConsumedInitialInput = onConsumedInitialText,
                onShowMessage = onShowMessage
            )

            1 -> SafeQrScannerTab(
                database = database,
                preferences = preferences,
                onShowMessage = onShowMessage
            )

            else -> OpticalQrTransferTab(onShowMessage = onShowMessage)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LinkSanitizerAndQrTab(
    database: MultiToolDatabase,
    preferencesManager: PreferencesManager,
    preferences: AppPreferences,
    initialInput: String?,
    onConsumedInitialInput: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val linkDao = remember(database) { database.sanitizedLinkDao() }
    val qrDao = remember(database) { database.qrHistoryDao() }
    val linkHistory by linkDao.observeAll().collectAsStateWithLifecycle(emptyList())
    val qrHistory by qrDao.observeAll().collectAsStateWithLifecycle(emptyList())

    var rawInput by rememberSaveable { mutableStateOf("") }
    var customParamInput by rememberSaveable { mutableStateOf("") }
    var lastResult by remember { mutableStateOf<SanitizeResult?>(null) }
    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var qrPayload by rememberSaveable { mutableStateOf("") }

    fun buildOptions() = SanitizeOptions(
        customTrackingParams = preferences.customTrackingParams,
        rewriteTwitterDomain = preferences.rewriteTwitterDomain,
        rewriteRedditDomain = preferences.rewriteRedditDomain,
        rewriteYoutubeShort = preferences.rewriteYoutubeShort
    )

    fun runSanitize(text: String) {
        val result = LinkSanitizer.sanitize(text, buildOptions())
        lastResult = result
        if (result.cleanedUrl.isNotBlank()) {
            if (preferences.autoCopySanitized) {
                copyToClipboard(context, "Cleaned URL", result.cleanedUrl)
            }
            if (preferences.autoSaveSanitized) {
                scope.launch {
                    linkDao.insert(
                        SanitizedLinkEntity(
                            originalUrl = result.originalUrl,
                            cleanedUrl = result.cleanedUrl,
                            removedParamsCount = result.removedParams.size,
                            removedParamsSummary = result.removedParams.joinToString(", ")
                        )
                    )
                }
            }
            val msg = buildString {
                if (result.removedParams.isNotEmpty()) append("Stripped ${result.removedParams.size} tracker(s)")
                else if (result.domainRewritten || result.unwrappedRedirect) append("Rewrote/unwrapped link")
                else append("Link is clean")
                if (preferences.autoCopySanitized) append(" • Copied")
            }
            onShowMessage(msg)
        }
    }

    fun generateQr(content: String, persist: Boolean) {
        if (content.isBlank()) return
        scope.launch {
            runCatching { withContext(Dispatchers.Default) { QrGenerator.generateQrBitmap(content) } }
                .onSuccess { bmp ->
                    qrBitmap = bmp
                    qrPayload = content
                    if (persist) {
                        qrDao.insert(QrHistoryEntity(content = content, label = content.take(40)))
                    }
                }
                .onFailure { onShowMessage("QR error: ${it.message}") }
        }
    }

    LaunchedEffect(initialInput) {
        if (!initialInput.isNullOrBlank()) {
            rawInput = initialInput
            runSanitize(initialInput)
            onConsumedInitialInput()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedTextField(
                value = rawInput,
                onValueChange = { rawInput = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Paste URL or text to sanitize / encode as QR") },
                placeholder = { Text("https://x.com/user/status/123?utm_source=share&s=20") },
                minLines = 2,
                maxLines = 4
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { runSanitize(rawInput) },
                    enabled = rawInput.isNotBlank(),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.CleaningServices, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Sanitize")
                }
                FilledTonalButton(
                    onClick = {
                        val pasted = readClipboardText(context)
                        if (pasted.isNullOrBlank()) onShowMessage("Clipboard is empty")
                        else {
                            rawInput = pasted
                            runSanitize(pasted)
                        }
                    }
                ) {
                    Icon(Icons.Filled.ContentPaste, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Paste")
                }
                OutlinedButton(
                    onClick = { generateQr(rawInput.trim(), persist = true) },
                    enabled = rawInput.isNotBlank()
                ) {
                    Icon(Icons.Filled.QrCode2, contentDescription = null)
                }
            }
        }

        lastResult?.takeIf { it.cleanedUrl.isNotBlank() }?.let { result ->
            item {
                HeroWorkbenchCard {
                    Text(
                        text = if (result.wasModified) "Cleaned URL" else "Already Clean",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = result.cleanedUrl,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (result.removedParams.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            result.removedParams.forEach { param ->
                                AssistChip(onClick = {}, label = { Text("-$param") })
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = {
                            copyToClipboard(context, "Cleaned URL", result.cleanedUrl)
                            onShowMessage("Copied")
                        }) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Copy")
                        }
                        OutlinedButton(onClick = { shareText(context, result.cleanedUrl, "Share cleaned URL") }) {
                            Icon(Icons.Filled.Share, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Share")
                        }
                        OutlinedButton(onClick = { generateQr(result.cleanedUrl, persist = true) }) {
                            Icon(Icons.Filled.QrCode2, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("QR")
                        }
                    }
                }
            }
        }

        qrBitmap?.let { bmp ->
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White)
                                .padding(10.dp)
                        ) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Offline QR Code",
                                modifier = Modifier.size(200.dp)
                            )
                        }
                        Text(qrPayload, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        FilledTonalButton(onClick = {
                            scope.launch {
                                runCatching { QrGenerator.saveQrToShareUri(context, bmp) }
                                    .onSuccess { shareFileUri(context, it, "image/png", "Share QR") }
                                    .onFailure { onShowMessage("Share failed: ${it.message}") }
                            }
                        }) {
                            Icon(Icons.Filled.Share, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Share QR Image")
                        }
                    }
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Sanitizer Rules & Automation", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    ToggleSettingRow("Auto-copy cleaned URL", preferences.autoCopySanitized) { v ->
                        preferencesManager.update { it.copy(autoCopySanitized = v) }
                    }
                    ToggleSettingRow("Auto-save to Room history", preferences.autoSaveSanitized) { v ->
                        preferencesManager.update { it.copy(autoSaveSanitized = v) }
                    }
                    ToggleSettingRow("Rewrite X / Twitter -> xcancel.com", preferences.rewriteTwitterDomain) { v ->
                        preferencesManager.update { it.copy(rewriteTwitterDomain = v) }
                    }
                    ToggleSettingRow("Rewrite Reddit -> old.reddit.com", preferences.rewriteRedditDomain) { v ->
                        preferencesManager.update { it.copy(rewriteRedditDomain = v) }
                    }
                    ToggleSettingRow("Expand youtu.be -> youtube.com", preferences.rewriteYoutubeShort) { v ->
                        preferencesManager.update { it.copy(rewriteYoutubeShort = v) }
                    }

                    HorizontalDivider()
                    Text("Custom Tracking Parameters", style = MaterialTheme.typography.labelLarge)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = customParamInput,
                            onValueChange = { customParamInput = it },
                            label = { Text("Add param (e.g. promo_id)") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        FilledTonalButton(
                            onClick = {
                                val cleaned = customParamInput.trim().lowercase()
                                if (cleaned.isNotEmpty()) {
                                    preferencesManager.update {
                                        it.copy(customTrackingParams = it.customTrackingParams + cleaned)
                                    }
                                    customParamInput = ""
                                }
                            },
                            enabled = customParamInput.isNotBlank()
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Add")
                        }
                    }
                    if (preferences.customTrackingParams.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            preferences.customTrackingParams.sorted().forEach { param ->
                                AssistChip(
                                    onClick = {
                                        preferencesManager.update {
                                            it.copy(customTrackingParams = it.customTrackingParams - param)
                                        }
                                    },
                                    label = { Text("$param ×") }
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = "Link History (${linkHistory.size})",
                showClear = linkHistory.isNotEmpty(),
                onClear = { scope.launch { linkDao.clearAll() } }
            )
        }
        if (linkHistory.isEmpty()) {
            item { EmptyStateCard("Sanitized links will appear here.") }
        } else {
            items(linkHistory, key = { it.id }) { item ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            copyToClipboard(context, "Cleaned URL", item.cleanedUrl)
                            onShowMessage("Copied cleaned URL")
                        }
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.cleanedUrl, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${item.removedParamsCount} removed • ${formatTimestamp(item.timestamp)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { generateQr(item.cleanedUrl, persist = false) }) {
                            Icon(Icons.Filled.QrCode2, contentDescription = "Show QR")
                        }
                        IconButton(onClick = { scope.launch { linkDao.deleteById(item.id) } }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete")
                        }
                    }
                }
            }
        }

        if (qrHistory.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "QR History (${qrHistory.size})",
                    showClear = true,
                    onClear = { scope.launch { qrDao.clearAll() } }
                )
            }
            items(qrHistory.take(10), key = { "qr_${it.id}" }) { qr ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { generateQr(qr.content, persist = false) }
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(qr.label, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(qr.content, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { scope.launch { qrDao.deleteById(qr.id) } }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete QR")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SafeQrScannerTab(
    database: MultiToolDatabase,
    preferences: AppPreferences,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val qrDao = remember(database) { database.qrHistoryDao() }

    var results by remember { mutableStateOf<List<ScannedBarcodeResult>>(emptyList()) }
    var isScanning by remember { mutableStateOf(false) }
    var pendingCaptureUri by remember { mutableStateOf<Uri?>(null) }

    fun scanUri(uri: Uri) {
        scope.launch {
            isScanning = true
            val opts = SanitizeOptions(
                customTrackingParams = preferences.customTrackingParams,
                rewriteTwitterDomain = preferences.rewriteTwitterDomain,
                rewriteRedditDomain = preferences.rewriteRedditDomain,
                rewriteYoutubeShort = preferences.rewriteYoutubeShort
            )
            runCatching { LinkSanitizer.scanBarcodesFromUri(context, uri, opts) }
                .onSuccess { list ->
                    results = list
                    if (list.isEmpty()) {
                        onShowMessage("No QR code or barcode detected in image")
                    } else {
                        list.forEach { r ->
                            val cleanVal = r.sanitizedLink?.cleanedUrl ?: r.rawValue
                            qrDao.insert(QrHistoryEntity(content = cleanVal, label = "${r.formatLabel} (${r.valueTypeLabel})"))
                        }
                        onShowMessage("Decoded ${list.size} barcode(s) offline")
                    }
                }
                .onFailure { onShowMessage("Scan error: ${it.message}") }
            isScanning = false
        }
    }

    val galleryPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) scanUri(uri) }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { ok ->
        val uri = pendingCaptureUri
        if (ok && uri != null) scanUri(uri)
    }

    val camPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val uri = createTempCaptureUri(context, "qrscan")
            pendingCaptureUri = uri
            cameraLauncher.launch(uri)
        } else {
            onShowMessage("Camera permission denied")
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            HeroWorkbenchCard {
                Text("Safe Offline QR & Barcode Inspector", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "Inspects QR payloads offline with bundled ML Kit before anything is opened. Automatically strips tracking parameters from URLs.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                                PackageManager.PERMISSION_GRANTED
                            ) {
                                val uri = createTempCaptureUri(context, "qrscan")
                                pendingCaptureUri = uri
                                cameraLauncher.launch(uri)
                            } else {
                                camPermLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        enabled = !isScanning,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.QrCodeScanner, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Camera Scan")
                    }
                    FilledTonalButton(
                        onClick = {
                            galleryPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !isScanning,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("From Image")
                    }
                }
            }
        }

        if (isScanning) {
            item {
                Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        }

        if (results.isEmpty() && !isScanning) {
            item {
                EmptyStateCard("Scan a QR code with your camera or pick a screenshot to inspect its payload safely offline.")
            }
        } else {
            items(results) { item ->
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${item.formatLabel} • ${item.valueTypeLabel}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Text("Raw Payload:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(item.rawValue, style = MaterialTheme.typography.bodySmall)

                        item.sanitizedLink?.let { san ->
                            HorizontalDivider()
                            Text(
                                text = if (san.wasModified) "Sanitized URL (${san.removedParams.size} tracker(s) stripped):" else "Clean URL:",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(san.cleanedUrl, style = MaterialTheme.typography.bodyMedium)
                        }

                        val finalValue = item.sanitizedLink?.cleanedUrl ?: item.rawValue
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(onClick = {
                                copyToClipboard(context, "QR Payload", finalValue)
                                onShowMessage("Copied payload")
                            }) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("Copy")
                            }
                            OutlinedButton(onClick = { shareText(context, finalValue, "Share scanned payload") }) {
                                Icon(Icons.Filled.Share, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("Share")
                            }
                        }
                    }
                }
            }
        }
    }
}

// =================================================================================================
// 3. MEDIA SCRUBBER (Sub-Tabs: EXIF & Gallery | Video & Audio Stripper)
// =================================================================================================

@Composable
fun MediaScrubberScreen(
    initialImageUri: Uri?,
    onConsumedInitialImage: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(initialImageUri) {
        if (initialImageUri != null) selectedTab = 0
    }

    Column(modifier = Modifier.fillMaxSize()) {
        WorkbenchSubTabs(
            tabs = listOf("EXIF & Gallery", "Video & Audio Stripper", "Redact & Notary"),
            selectedIndex = selectedTab,
            onSelect = { selectedTab = it }
        )
        when (selectedTab) {
            0 -> ExifStripTab(
                initialImageUri = initialImageUri,
                onConsumedInitialImage = onConsumedInitialImage,
                onShowMessage = onShowMessage
            )

            1 -> VideoAudioStripperTab(onShowMessage = onShowMessage)

            else -> RedactAndNotaryTab(onShowMessage = onShowMessage)
        }
    }
}

@Composable
private fun ExifStripTab(
    initialImageUri: Uri?,
    onConsumedInitialImage: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var report by remember { mutableStateOf<ExifReport?>(null) }
    var isBusy by remember { mutableStateOf(false) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var cleanedFiles by remember { mutableStateOf<List<File>>(emptyList()) }
    var previewFile by remember { mutableStateOf<File?>(null) }

    var format by rememberSaveable { mutableStateOf(CleanOutputFormat.JPEG) }
    var quality by rememberSaveable { mutableFloatStateOf(92f) }
    var downscale by rememberSaveable { mutableStateOf(DownscalePreset.ORIGINAL) }
    var mode by rememberSaveable { mutableStateOf(ScrubMode.WIPE_ALL) }
    var stripGps by rememberSaveable { mutableStateOf(true) }
    var stripCamera by rememberSaveable { mutableStateOf(true) }
    var stripTimestamps by rememberSaveable { mutableStateOf(true) }
    var stripAuthor by rememberSaveable { mutableStateOf(true) }

    fun refreshGallery() {
        scope.launch {
            cleanedFiles = withContext(Dispatchers.IO) { ExifScrubber.listCleanedFiles(context) }
        }
    }

    fun deleteFile(file: File) {
        scope.launch {
            val ok = withContext(Dispatchers.IO) { ExifScrubber.deleteCleanedFile(file) }
            if (ok) {
                if (previewFile?.absolutePath == file.absolutePath) previewFile = null
                refreshGallery()
                onShowMessage("Deleted ${file.name}")
            }
        }
    }

    fun shareFile(file: File) {
        runCatching { ExifScrubber.getShareUri(context, file) }
            .onSuccess { shareFileUri(context, it, "image/*", "Share cleaned image") }
            .onFailure { onShowMessage("Share failed: ${it.message}") }
    }

    fun inspect(uri: Uri) {
        selectedUri = uri
        statusBanner = null
        scope.launch {
            isBusy = true
            runCatching { ExifScrubber.inspectExif(context, uri) }
                .onSuccess { report = it }
                .onFailure { onShowMessage("Inspect failed: ${it.message}") }
            isBusy = false
        }
    }

    fun buildScrubOptions() = ScrubOptions(
        format = format,
        quality = quality.toInt(),
        downscale = downscale,
        mode = mode,
        selective = SelectiveTagOptions(
            stripGps = stripGps,
            stripCameraDevice = stripCamera,
            stripTimestamps = stripTimestamps,
            stripAuthorComments = stripAuthor
        )
    )

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) inspect(uri) }

    LaunchedEffect(Unit) { refreshGallery() }
    LaunchedEffect(initialImageUri) {
        if (initialImageUri != null) {
            inspect(initialImageUri)
            onConsumedInitialImage()
        }
    }

    val galleryRows = remember(cleanedFiles) { cleanedFiles.chunked(2) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            HeroWorkbenchCard {
                Text("EXIF Scrubber & Private Gallery", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "Inspect GPS/camera metadata and save clean copies permanently in private filesDir/cleaned/.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (selectedUri == null) "Select Photo" else "Select Another Photo")
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Scrub Settings", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ScrubMode.entries.forEach { m ->
                            FilterChip(
                                selected = mode == m,
                                onClick = { mode = m },
                                label = { Text(m.label) }
                            )
                        }
                    }

                    if (mode == ScrubMode.SELECTIVE) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            FilterChip(selected = stripGps, onClick = { stripGps = !stripGps }, label = { Text("GPS") })
                            FilterChip(selected = stripCamera, onClick = { stripCamera = !stripCamera }, label = { Text("Camera") })
                            FilterChip(selected = stripTimestamps, onClick = { stripTimestamps = !stripTimestamps }, label = { Text("Dates") })
                            FilterChip(selected = stripAuthor, onClick = { stripAuthor = !stripAuthor }, label = { Text("Author") })
                        }
                    }

                    Text("Format & Resolution", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CleanOutputFormat.entries.forEach { fmt ->
                            FilterChip(selected = format == fmt, onClick = { format = fmt }, label = { Text(fmt.label) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DownscalePreset.entries.forEach { preset ->
                            FilterChip(selected = downscale == preset, onClick = { downscale = preset }, label = { Text(preset.label) })
                        }
                    }

                    if (format != CleanOutputFormat.PNG) {
                        Text("Quality: ${quality.toInt()}%", style = MaterialTheme.typography.labelMedium)
                        Slider(
                            value = quality,
                            onValueChange = { quality = it },
                            valueRange = 30f..100f
                        )
                    }
                }
            }
        }

        if (isBusy) {
            item {
                Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        }

        statusBanner?.let { banner ->
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(banner, modifier = Modifier.padding(14.dp), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        val currentUri = selectedUri
        val currentReport = report
        if (currentUri != null && currentReport != null) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        enabled = !isBusy,
                        onClick = {
                            scope.launch {
                                isBusy = true
                                runCatching { ExifScrubber.scrubToPrivateVault(context, currentUri, buildScrubOptions()) }
                                    .onSuccess { res ->
                                        statusBanner = "Saved ${res.displayName} (${res.removedTagCount} tags removed)."
                                        refreshGallery()
                                        onShowMessage("Saved to Scrubbed Gallery")
                                    }
                                    .onFailure { onShowMessage("Scrub failed: ${it.message}") }
                                isBusy = false
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Scrub & Save")
                    }
                    FilledTonalButton(
                        enabled = !isBusy,
                        onClick = {
                            scope.launch {
                                isBusy = true
                                runCatching { ExifScrubber.scrubToPrivateVault(context, currentUri, buildScrubOptions()) }
                                    .onSuccess { res ->
                                        statusBanner = "Saved & ready to share (${res.removedTagCount} tags stripped)."
                                        refreshGallery()
                                        shareFileUri(context, res.outputUri, format.mimeType, "Share scrubbed image")
                                    }
                                    .onFailure { onShowMessage("Share failed: ${it.message}") }
                                isBusy = false
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Scrub & Share")
                    }
                }
            }

            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(
                                imageVector = if (currentReport.hasGpsData) Icons.Filled.Warning else Icons.Filled.Image,
                                contentDescription = null,
                                tint = if (currentReport.hasGpsData) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = when {
                                    currentReport.hasGpsData -> "GPS & ${currentReport.sensitiveCount} sensitive tag(s) detected"
                                    currentReport.entries.isNotEmpty() -> "${currentReport.entries.size} metadata tag(s) detected"
                                    else -> "No common EXIF tags detected"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (currentReport.entries.isNotEmpty()) {
                            HorizontalDivider()
                            currentReport.entries.forEach { entry ->
                                KeyValueRow(entry.label, entry.value, highlightError = entry.isSensitive)
                            }
                        }
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = "Scrubbed Gallery (${cleanedFiles.size})",
                showClear = cleanedFiles.isNotEmpty(),
                onClear = {
                    scope.launch {
                        withContext(Dispatchers.IO) { cleanedFiles.forEach { ExifScrubber.deleteCleanedFile(it) } }
                        previewFile = null
                        refreshGallery()
                        onShowMessage("Cleared Scrubbed Gallery")
                    }
                }
            )
        }

        if (cleanedFiles.isEmpty()) {
            item { EmptyStateCard("Scrubbed photos are stored permanently in private filesDir/cleaned/.") }
        } else {
            items(galleryRows, key = { row -> row.joinToString("|") { it.absolutePath } }) { rowFiles ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    rowFiles.forEach { file ->
                        ScrubbedGalleryCard(
                            file = file,
                            modifier = Modifier.weight(1f),
                            onPreview = { previewFile = file },
                            onShare = { shareFile(file) },
                            onDelete = { deleteFile(file) }
                        )
                    }
                    if (rowFiles.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }

    previewFile?.let { file ->
        FullScreenFilePreviewDialog(
            file = file,
            subtitle = "${maxOf(1L, file.length() / 1024L)} KB • Metadata stripped",
            onDismiss = { previewFile = null },
            onShare = { shareFile(file) },
            onDelete = { deleteFile(file) }
        )
    }
}

@Composable
private fun ScrubbedGalleryCard(
    file: File,
    modifier: Modifier = Modifier,
    onPreview: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    val thumb by produceState<Bitmap?>(null, file.absolutePath, file.lastModified()) {
        value = withContext(Dispatchers.IO) { decodeSampledBitmap(file, 480) }
    }
    val sizeKb = remember(file.absolutePath, file.length()) { maxOf(1L, file.length() / 1024L) }

    ElevatedCard(modifier = modifier) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable(onClick = onPreview),
                contentAlignment = Alignment.Center
            ) {
                thumb?.let { bmp ->
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = file.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } ?: Icon(Icons.Filled.Image, contentDescription = null)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$sizeKb KB",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    maxLines = 1
                )
                IconButton(onClick = onShare, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Filled.Share, contentDescription = "Share", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete", modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun VideoAudioStripperTab(onShowMessage: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var metadata by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var action by rememberSaveable { mutableStateOf(MediaStripAction.MUTE_VIDEO) }
    var isProcessing by remember { mutableStateOf(false) }
    var savedMedia by remember { mutableStateOf<List<File>>(emptyList()) }

    fun refreshMedia() {
        scope.launch {
            savedMedia = withContext(Dispatchers.IO) { MediaStripper.listMediaFiles(context) }
        }
    }

    LaunchedEffect(Unit) { refreshMedia() }

    val mediaPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            selectedUri = uri
            scope.launch {
                runCatching { MediaStripper.inspectMediaMetadata(context, uri) }
                    .onSuccess { metadata = it }
                    .onFailure { onShowMessage("Inspect error: ${it.message}") }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            HeroWorkbenchCard {
                Text("Offline Video & Audio Stripper", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "Uses native Android MediaExtractor + MediaMuxer to mute MP4 audio tracks, extract .m4a audio, or strip container tags without re-encoding.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = { mediaPicker.launch(arrayOf("video/*", "audio/*")) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Movie, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (selectedUri == null) "Pick MP4 / Audio File" else "Pick Different Media")
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Processing Mode", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    MediaStripAction.entries.forEach { opt ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { action = opt }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = action == opt,
                                onClick = { action = opt },
                                label = { Text(opt.label) }
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(opt.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    val uri = selectedUri
                    Button(
                        onClick = {
                            if (uri != null) {
                                scope.launch {
                                    isProcessing = true
                                    runCatching { MediaStripper.processMedia(context, uri, action) }
                                        .onSuccess { res ->
                                            refreshMedia()
                                            onShowMessage("Created ${res.outputFile.name}")
                                        }
                                        .onFailure { onShowMessage("Media strip failed: ${it.message}") }
                                    isProcessing = false
                                }
                            }
                        },
                        enabled = uri != null && !isProcessing,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isProcessing) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        else Text("Run ${action.label}")
                    }
                }
            }
        }

        if (metadata.isNotEmpty()) {
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Container Metadata", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        HorizontalDivider()
                        metadata.forEach { (k, v) ->
                            KeyValueRow(k, v, highlightError = k.contains("GPS", true))
                        }
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = "Processed Media (${savedMedia.size})",
                showClear = savedMedia.isNotEmpty(),
                onClear = {
                    scope.launch {
                        withContext(Dispatchers.IO) { savedMedia.forEach { MediaStripper.deleteMediaFile(it) } }
                        refreshMedia()
                    }
                }
            )
        }

        if (savedMedia.isEmpty()) {
            item { EmptyStateCard("Muted MP4s and extracted .m4a tracks are stored privately in filesDir/media/.") }
        } else {
            items(savedMedia, key = { it.absolutePath }) { file ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Movie, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(file.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(
                                "${StorageManager.formatBytes(file.length())} • ${formatTimestamp(file.lastModified())}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = {
                            val mime = if (file.extension.equals("m4a", true)) "audio/mp4" else "video/mp4"
                            shareFileUri(context, MediaStripper.getShareUri(context, file), mime, "Share media")
                        }) { Icon(Icons.Filled.Share, contentDescription = "Share") }
                        IconButton(onClick = {
                            scope.launch {
                                withContext(Dispatchers.IO) { MediaStripper.deleteMediaFile(file) }
                                refreshMedia()
                            }
                        }) { Icon(Icons.Filled.Delete, contentDescription = "Delete") }
                    }
                }
            }
        }
    }
}

// =================================================================================================
// 4. ALERT & CLIP CATCHER (Sub-Tabs: Notification Log | Clipboard Snapper)
// =================================================================================================

@Composable
fun AlertClipCatcherScreen(
    database: MultiToolDatabase,
    preferencesManager: PreferencesManager,
    preferences: AppPreferences,
    triggerClipboardSnap: Boolean,
    onConsumedClipboardSnap: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(triggerClipboardSnap) {
        if (triggerClipboardSnap) selectedTab = 1
    }

    Column(modifier = Modifier.fillMaxSize()) {
        WorkbenchSubTabs(
            tabs = listOf("Notification Catcher", "Clipboard Snapper", "Spam & Macros"),
            selectedIndex = selectedTab,
            onSelect = { selectedTab = it }
        )
        when (selectedTab) {
            0 -> NotificationCatcherTab(
                database = database,
                preferencesManager = preferencesManager,
                preferences = preferences,
                onShowMessage = onShowMessage
            )

            1 -> ClipboardSnapperTab(
                database = database,
                triggerAutoSnap = triggerClipboardSnap,
                onConsumedAutoSnap = onConsumedClipboardSnap,
                onShowMessage = onShowMessage
            )

            else -> SpamLeaderboardAndMacrosTab(
                database = database,
                onShowMessage = onShowMessage
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NotificationCatcherTab(
    database: MultiToolDatabase,
    preferencesManager: PreferencesManager,
    preferences: AppPreferences,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = remember(database) { database.notificationLogDao() }

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var dismissedOnly by rememberSaveable { mutableStateOf(false) }
    var regexDraft by rememberSaveable(preferences.customNotifRegex) {
        mutableStateOf(preferences.customNotifRegex)
    }
    var filterPkgInput by rememberSaveable { mutableStateOf("") }

    var hasAccess by remember {
        mutableStateOf(CatcherStateManager.isSystemPermissionGranted(context))
    }
    val catcherArmed by CatcherStateManager.armedFlow.collectAsStateWithLifecycle()
    val listenerConnected by MultiToolNotificationListener.isConnected.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        CatcherStateManager.syncState(context)
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        hasAccess = CatcherStateManager.isSystemPermissionGranted(context)
        CatcherStateManager.syncState(context)
        CatcherStateManager.notifyExternalSurfaces(context)
    }

    val logsFlow = remember(dao, searchQuery) {
        if (searchQuery.isBlank()) dao.observeAll() else dao.search(searchQuery.trim())
    }
    val allLogs by logsFlow.collectAsStateWithLifecycle(emptyList())
    val visibleLogs = remember(allLogs, dismissedOnly) {
        if (dismissedOnly) allLogs.filter { it.dismissed } else allLogs
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            HeroWorkbenchCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                !hasAccess -> "Alert Catcher • Setup Needed"
                                catcherArmed -> "Alert Catcher • ARMED"
                                else -> "Alert Catcher • PAUSED"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = when {
                                !hasAccess -> "Grant Notification Access to arm local logging."
                                catcherArmed && listenerConnected -> "Active • Synced with Quick Settings Tile & Home Widget"
                                catcherArmed -> "Armed • Waiting for NotificationListenerService"
                                else -> "Paused • Incoming & dismissed alerts are not logged"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = catcherArmed,
                        onCheckedChange = { enable ->
                            when (val result = CatcherStateManager.setCatcherArmed(context, enable)) {
                                CatcherToggleResult.NeedsSystemPermission -> {
                                    onShowMessage("Grant Notification Access in Android Settings")
                                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                                }

                                is CatcherToggleResult.Toggled -> {
                                    onShowMessage(
                                        if (result.armed) "Alert Catcher ARMED" else "Alert Catcher PAUSED"
                                    )
                                }
                            }
                        }
                    )
                }

                if (!hasAccess) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Sideloaded Restricted Settings Helper (Android 13+)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "1. Tap ⋮ top-right > Allow restricted settings\n2. Return and enable Notification Access",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        runCatching {
                                            val appInfoIntent = Intent(
                                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                                Uri.fromParts("package", context.packageName, null)
                                            ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                                            context.startActivity(appInfoIntent)
                                        }.onFailure {
                                            onShowMessage("Unable to open App Info: ${it.message}")
                                        }
                                    },
                                    shape = androidx.compose.foundation.shape.CircleShape,
                                    modifier = Modifier.weight(1f)
                                ) { Text("Open App Info", maxLines = 1) }

                                FilledTonalButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                }
                                            )
                                        }.onFailure {
                                            onShowMessage("Unable to open Notification Access: ${it.message}")
                                        }
                                    },
                                    shape = androidx.compose.foundation.shape.CircleShape,
                                    modifier = Modifier.weight(1f)
                                ) { Text("Notification Access", maxLines = 1) }
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = {
                            val appWidgetManager = AppWidgetManager.getInstance(context)
                            if (appWidgetManager.isRequestPinAppWidgetSupported) {
                                val provider = ComponentName(context, CatcherToggleWidget::class.java)
                                val ok = appWidgetManager.requestPinAppWidget(provider, null, null)
                                if (!ok) {
                                    onShowMessage("Launcher declined widget pin request")
                                }
                            } else {
                                onShowMessage("Add 'Alert Catcher' from your launcher's widget picker")
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.PushPin, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Pin Home Widget")
                    }
                    OutlinedButton(
                        onClick = {
                            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                        }
                    ) {
                        Icon(Icons.Filled.Settings, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Access")
                    }
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("OTP / Regex Extractor & App Filter", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = regexDraft,
                            onValueChange = { regexDraft = it },
                            label = { Text("Custom Regex (default: 4–8 digit OTP)") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        FilledTonalButton(onClick = {
                            preferencesManager.update { it.copy(customNotifRegex = regexDraft) }
                            onShowMessage("Saved regex pattern")
                        }) { Text("Apply") }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        NotificationFilterMode.entries.forEach { mode ->
                            FilterChip(
                                selected = preferences.notifFilterMode == mode,
                                onClick = { preferencesManager.update { it.copy(notifFilterMode = mode) } },
                                label = { Text(mode.label) }
                            )
                        }
                    }

                    if (preferences.notifFilterMode != NotificationFilterMode.ALL) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = filterPkgInput,
                                onValueChange = { filterPkgInput = it },
                                label = { Text("Package name (e.g. com.whatsapp)") },
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                            FilledTonalButton(
                                onClick = {
                                    val pkg = filterPkgInput.trim()
                                    if (pkg.isNotEmpty()) {
                                        preferencesManager.update { it.copy(notifFilterPackages = it.notifFilterPackages + pkg) }
                                        filterPkgInput = ""
                                    }
                                },
                                enabled = filterPkgInput.isNotBlank()
                            ) { Icon(Icons.Filled.Add, contentDescription = "Add package") }
                        }
                        if (preferences.notifFilterPackages.isNotEmpty()) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                preferences.notifFilterPackages.sorted().forEach { pkg ->
                                    AssistChip(
                                        onClick = {
                                            preferencesManager.update { it.copy(notifFilterPackages = it.notifFilterPackages - pkg) }
                                        },
                                        label = { Text("$pkg ×") }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Search alerts or OTP codes") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                FilterChip(
                    selected = dismissedOnly,
                    onClick = { dismissedOnly = !dismissedOnly },
                    label = { Text("Dismissed") }
                )
            }
        }

        item {
            SectionHeader(
                title = "Captured Alerts (${visibleLogs.size})",
                showClear = visibleLogs.isNotEmpty(),
                onClear = { scope.launch { dao.clearAll() } }
            )
        }

        if (visibleLogs.isEmpty()) {
            item { EmptyStateCard("No notifications captured yet.") }
        } else {
            items(visibleLogs, key = { it.id }) { entry ->
                NotificationCatcherCard(
                    entry = entry,
                    onCopy = { text ->
                        copyToClipboard(context, entry.title, text)
                        onShowMessage("Copied: ${text.take(24)}")
                    },
                    onAddFilter = {
                        preferencesManager.update { it.copy(notifFilterPackages = it.notifFilterPackages + entry.packageName) }
                        onShowMessage("Added ${entry.packageName} to filter list")
                    },
                    onDelete = { scope.launch { dao.deleteById(entry.id) } }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NotificationCatcherCard(
    entry: NotificationLogEntity,
    onCopy: (String) -> Unit,
    onAddFilter: () -> Unit,
    onDelete: () -> Unit
) {
    val tokens = remember(entry.extractedTokens) {
        entry.extractedTokens.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCopy("${entry.title}\n${entry.text}".trim()) }
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = buildString {
                        append(entry.appName)
                        if (entry.dismissed) append(" • Dismissed")
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(formatTimestamp(entry.timestamp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete", modifier = Modifier.size(18.dp))
                }
            }
            Text(entry.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            if (entry.text.isNotBlank()) {
                Text(entry.text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 4, overflow = TextOverflow.Ellipsis)
            }
            if (tokens.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    tokens.forEach { token ->
                        AssistChip(
                            onClick = { onCopy(token) },
                            leadingIcon = { Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp)) },
                            label = { Text(token) }
                        )
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onAddFilter) {
                    Text("Filter ${entry.packageName.substringAfterLast('.')}", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun ClipboardSnapperTab(
    database: MultiToolDatabase,
    triggerAutoSnap: Boolean,
    onConsumedAutoSnap: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = remember(database) { database.clipboardSnapDao() }
    val snaps by dao.observeAll().collectAsStateWithLifecycle(emptyList())

    fun snapNow(source: String) {
        val text = readClipboardText(context)?.trim()
        if (text.isNullOrEmpty()) {
            onShowMessage("Clipboard is empty")
        } else {
            scope.launch {
                dao.insert(ClipboardSnapEntity(content = text, source = source))
                onShowMessage("Snapped clipboard entry")
            }
        }
    }

    LaunchedEffect(triggerAutoSnap) {
        if (triggerAutoSnap) {
            onConsumedAutoSnap()
            snapNow("Quick Tile")
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            HeroWorkbenchCard {
                Text("Offline Clipboard Snapper", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "Capture clipboard snippets locally into Room SQLite, or add the 'Snap Clipboard' Quick Settings tile for one-tap capture from anywhere.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(onClick = { snapNow("Manual") }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.ContentPaste, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Snap Current Clipboard")
                }
            }
        }

        item {
            SectionHeader(
                title = "Snapped Clips (${snaps.size})",
                showClear = snaps.isNotEmpty(),
                onClear = { scope.launch { dao.clearAll() } }
            )
        }

        if (snaps.isEmpty()) {
            item { EmptyStateCard("No clipboard snaps saved yet.") }
        } else {
            items(snaps, key = { it.id }) { clip ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            copyToClipboard(context, "Snapped Clip", clip.content)
                            onShowMessage("Restored to clipboard")
                        }
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(clip.content, style = MaterialTheme.typography.bodyMedium, maxLines = 4, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "${clip.source} • ${formatTimestamp(clip.timestamp)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { shareText(context, clip.content, "Share clip") }) {
                            Icon(Icons.Filled.Share, contentDescription = "Share")
                        }
                        IconButton(onClick = { scope.launch { dao.deleteById(clip.id) } }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToggleSettingRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun FullScreenFilePreviewDialog(
    file: File,
    subtitle: String,
    onDismiss: () -> Unit,
    onShare: () -> Unit,
    onDelete: (() -> Unit)?
) {
    val bitmap by produceState<Bitmap?>(null, file.absolutePath, file.lastModified()) {
        value = withContext(Dispatchers.IO) { decodeSampledBitmap(file, 2048) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = Color.Black) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(file.name, style = MaterialTheme.typography.titleSmall, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.7f))
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.White)
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    bitmap?.let {
                        Image(
                            bitmap = it.asImageBitmap(),
                            contentDescription = file.name,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    } ?: CircularProgressIndicator(color = Color.White)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    FilledTonalButton(onClick = onShare, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.Share, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Share")
                    }
                    if (onDelete != null) {
                        OutlinedButton(onClick = onDelete, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.Delete, contentDescription = null, tint = Color.White)
                            Spacer(Modifier.width(6.dp))
                            Text("Delete", color = Color.White)
                        }
                    }
                }
            }
        }
    }
}
