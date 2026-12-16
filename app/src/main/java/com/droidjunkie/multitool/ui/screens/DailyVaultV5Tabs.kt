package com.droidjunkie.multitool.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint as AndroidPaint
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.droidjunkie.multitool.core.CrashLogger
import com.droidjunkie.multitool.core.ExifScrubber
import com.droidjunkie.multitool.core.NotaryProofEngine
import com.droidjunkie.multitool.core.QrGenerator
import com.droidjunkie.multitool.core.VaultSemanticIndexer
import com.droidjunkie.multitool.data.MultiToolDatabase
import com.droidjunkie.multitool.data.ReferenceDocEntity
import com.droidjunkie.multitool.data.TextMacroEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// =================================================================================================
// 1. RECEIPTS & DOCS ADDON: Reference Library Q&A, Asset Bundles & Batch Barcode CSV Export
// =================================================================================================

@Composable
fun ReferenceLibraryAndBundlesTab(
    database: MultiToolDatabase,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val docs by remember(database) { database.referenceDocDao().observeAll() }.collectAsStateWithLifecycle(emptyList())
    val receipts by remember(database) { database.receiptDao().observeAll() }.collectAsStateWithLifecycle(emptyList())
    val bundles = remember(receipts, docs) { VaultSemanticIndexer.buildAssetBundles(receipts, docs) }

    var qaQuery by remember { mutableStateOf("") }
    var docTitle by remember { mutableStateOf("") }
    var docBody by remember { mutableStateOf("") }
    var batchScanEntry by remember { mutableStateOf("") }
    val batchItems = remember { mutableStateListOf<String>() }

    val textImporter = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                runCatching {
                    val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText().take(80_000) }.orEmpty()
                    val name = uri.lastPathSegment?.substringAfterLast('/') ?: "Imported Manual"
                    if (content.isNotBlank()) {
                        database.referenceDocDao().insert(ReferenceDocEntity(title = name, sourcePath = uri.toString(), content = content))
                        withContext(Dispatchers.Main) { onShowMessage("Indexed '$name' offline") }
                    }
                }.onFailure {
                    withContext(Dispatchers.Main) { onShowMessage("Import failed: ${it.message}") }
                }
            }
        }
    }

    val qaMatches = remember(qaQuery, docs) {
        val terms = qaQuery.lowercase(Locale.US).split(Regex("\\s+")).filter { it.length >= 2 }
        if (terms.isEmpty()) emptyList()
        else docs.flatMap { doc ->
            doc.content.split(Regex("\\n\\s*\\n")).mapNotNull { para ->
                val lower = para.lowercase(Locale.US)
                val hits = terms.count { lower.contains(it) }
                if (hits > 0) Triple(doc.title, para.trim(), hits) else null
            }
        }.sortedByDescending { it.third }.take(6)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            HeroWorkbenchCard {
                Text("Offline Reference Library Q&A", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "Import local .txt/manual files or paste notes and search matching paragraphs instantly without cloud AI.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = qaQuery,
                    onValueChange = { qaQuery = it },
                    label = { Text("Ask your offline manuals (e.g. torque spec, warranty, fuse)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { textImporter.launch(arrayOf("text/*", "application/json", "*/*")) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Import Manual")
                    }
                }
            }
        }

        if (qaMatches.isNotEmpty()) {
            item { SectionHeader("Top Paragraph Matches (${qaMatches.size})") }
            items(qaMatches) { (title, para, score) ->
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("$title • $score keyword hit(s)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        Text(para.take(420), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Quick-Add Reference Note", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = docTitle, onValueChange = { docTitle = it }, label = { Text("Document Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = docBody, onValueChange = { docBody = it }, label = { Text("Manual text / specs") }, minLines = 3, maxLines = 6, modifier = Modifier.fillMaxWidth())
                    FilledTonalButton(
                        onClick = {
                            if (docTitle.isNotBlank() && docBody.isNotBlank()) {
                                scope.launch(Dispatchers.IO) {
                                    database.referenceDocDao().insert(ReferenceDocEntity(title = docTitle.trim(), content = docBody.trim()))
                                }
                                docTitle = ""
                                docBody = ""
                                onShowMessage("Indexed reference note offline")
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Index Offline") }
                }
            }
        }

        item { SectionHeader("Auto-Grouped Project & Asset Bundles (${bundles.size})") }
        if (bundles.isEmpty()) {
            item { EmptyStateCard("Save receipts or manuals to auto-group them into Automotive, Warranty, Tax, and Personal bundles.") }
        } else {
            items(bundles, key = { it.bundleName }) { b ->
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(b.bundleName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("${b.itemCount} items", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        Text(
                            "${b.category} • Value: $${String.format(Locale.US, "%.2f", b.totalValue)} • ${b.previewTitles.joinToString(", ")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Batch Barcode / Serial Queue & CSV Export", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = batchScanEntry,
                            onValueChange = { batchScanEntry = it },
                            label = { Text("Barcode / Serial / SKU") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(
                            onClick = {
                                if (batchScanEntry.isNotBlank()) {
                                    batchItems += batchScanEntry.trim()
                                    batchScanEntry = ""
                                }
                            }
                        ) { Icon(Icons.Filled.Add, contentDescription = "Add") }
                    }
                    if (batchItems.isNotEmpty()) {
                        Text("Queued: ${batchItems.size} item(s) — ${batchItems.takeLast(3).joinToString(" | ")}", style = MaterialTheme.typography.labelSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    scope.launch(Dispatchers.IO) {
                                        val dir = File(context.filesDir, "shared").apply { mkdirs() }
                                        val csv = File(dir, "barcode_batch_${System.currentTimeMillis()}.csv")
                                        val body = buildString {
                                            appendLine("index,code,timestamp")
                                            val ts = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
                                            batchItems.forEachIndexed { idx, code ->
                                                appendLine("${idx + 1},\"${code.replace("\"", "\"\"")}\",$ts")
                                            }
                                        }
                                        csv.writeText(body)
                                        withContext(Dispatchers.Main) {
                                            onShowMessage("Exported ${batchItems.size} codes to filesDir/shared/${csv.name}")
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Export CSV")
                            }
                            OutlinedButton(onClick = { batchItems.clear() }) { Text("Clear") }
                        }
                    }
                }
            }
        }
    }
}

// =================================================================================================
// 2. CLEANLINK & QR ADDON: Chunked Animated QR Optical Transfer & vCard/Wi-Fi QR
// =================================================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OpticalQrTransferTab(
    onShowMessage: (String) -> Unit
) {
    var payloadText by rememberSaveable { mutableStateOf("ColdShell Air-Gapped Optical Transfer Payload") }
    var chunkSize by rememberSaveable { mutableFloatStateOf(120f) }
    var fps by rememberSaveable { mutableFloatStateOf(2f) }
    var playing by remember { mutableStateOf(false) }
    var frameIndex by remember { mutableIntStateOf(0) }

    val chunks = remember(payloadText, chunkSize) {
        val size = chunkSize.toInt().coerceIn(40, 280)
        val raw = payloadText.ifBlank { "EMPTY" }
        val parts = raw.chunked(size)
        parts.mapIndexed { idx, p -> "DJQR|${idx + 1}/${parts.size}|$p" }
    }

    LaunchedEffect(playing, chunks, fps) {
        if (playing && chunks.isNotEmpty()) {
            while (isActive) {
                delay((1000L / fps.coerceIn(0.5f, 5f)).toLong())
                frameIndex = (frameIndex + 1) % chunks.size
            }
        }
    }

    val activeChunk = chunks.getOrElse(frameIndex % chunks.size.coerceAtLeast(1)) { "" }
    val qrBitmap = remember(activeChunk) {
        runCatching { QrGenerator.generateQrBitmap(activeChunk, 512) }.getOrNull()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            HeroWorkbenchCard {
                Text("Air-Gapped Chunked Animated QR Transfer", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "Transmits notes, configs, or encrypted packets optically across air-gapped devices using numbered QR frames.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = payloadText,
                    onValueChange = {
                        payloadText = it
                        frameIndex = 0
                    },
                    label = { Text("Payload to broadcast optically") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = false,
                        onClick = {
                            payloadText = "BEGIN:VCARD\nVERSION:3.0\nFN:Droid Junky\nTEL:+10005550199\nEND:VCARD"
                            onShowMessage("Loaded vCard template")
                        },
                        label = { Text("vCard Template") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = {
                            payloadText = "WIFI:T:WPA;S:OfflineBench;P:SecurePass123;;"
                            onShowMessage("Loaded Wi-Fi QR template")
                        },
                        label = { Text("Wi-Fi QR Template") }
                    )
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    qrBitmap?.let { bmp ->
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Animated QR Frame",
                            modifier = Modifier
                                .size(256.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White)
                                .padding(8.dp)
                        )
                    }
                    Text(
                        text = "Frame ${(frameIndex % chunks.size.coerceAtLeast(1)) + 1} / ${chunks.size}  •  ${String.format(Locale.US, "%.1f fps", fps)}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { playing = !playing }) {
                            Icon(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (playing) "Pause Loop" else "Play Optical Loop")
                        }
                        OutlinedButton(onClick = { frameIndex = (frameIndex + 1) % chunks.size.coerceAtLeast(1) }) {
                            Icon(Icons.Filled.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Next")
                        }
                    }
                    Text("Speed: ${String.format(Locale.US, "%.1f", fps)} frames/sec", style = MaterialTheme.typography.labelSmall)
                    Slider(value = fps, onValueChange = { fps = it }, valueRange = 0.5f..4.0f)
                    Text("Chunk Size: ${chunkSize.toInt()} chars/frame", style = MaterialTheme.typography.labelSmall)
                    Slider(value = chunkSize, onValueChange = { chunkSize = it; frameIndex = 0 }, valueRange = 40f..240f)
                }
            }
        }
    }
}

// =================================================================================================
// 3. MEDIA SCRUBBER ADDON: Finger-Paint Redaction Brush + Ed25519 Notary Proof (.djproof)
// =================================================================================================

private data class NormalizedRedactionRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
)

@Composable
fun RedactAndNotaryTab(
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var imageBoxSize by remember { mutableStateOf(IntSize.Zero) }
    val normalizedBoxes = remember { mutableStateListOf<NormalizedRedactionRect>() }
    var activeDragStart by remember { mutableStateOf<Offset?>(null) }
    var activeDragCurrent by remember { mutableStateOf<Offset?>(null) }
    var pixelateMode by remember { mutableStateOf(false) }
    var notaryNote by remember { mutableStateOf("") }
    var savedProofs by remember { mutableStateOf<List<File>>(emptyList()) }

    LaunchedEffect(Unit) {
        savedProofs = withContext(Dispatchers.IO) { NotaryProofEngine.listProofs(context) }
    }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val bmp = runCatching {
                    decodeSampledBitmapFromUri(context, uri, 1440)
                }.getOrNull()
                withContext(Dispatchers.Main) {
                    selectedImageUri = uri
                    previewBitmap = bmp
                    normalizedBoxes.clear()
                    if (bmp == null) onShowMessage("Could not decode selected image")
                }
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
                Text("Finger-Paint Redaction & Ed25519 Notary", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                InlineFeatureGuideNote(
                    "EXIF Scrub strips hidden GPS/camera tags without altering pixels; Redaction permanently flattens black/mosaic boxes onto the full-resolution bitmap; .djproof signs the SHA-256 hash with your local Ed25519 key."
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { imagePicker.launch(arrayOf("image/*")) }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.Brush, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Pick Photo")
                    }
                    FilterChip(
                        selected = pixelateMode,
                        onClick = { pixelateMode = !pixelateMode },
                        label = { Text(if (pixelateMode) "Mosaic Blur" else "Solid Blackout") }
                    )
                }
            }
        }

        if (previewBitmap == null) {
            item {
                PixelTonalEmptyState(
                    icon = Icons.Filled.Brush,
                    title = "No Photo Loaded for Redaction",
                    subtitle = "Pick a portrait screenshot or landscape photo to redact sensitive regions without distortion.",
                    actionLabel = "Pick Photo",
                    onAction = { imagePicker.launch(arrayOf("image/*")) }
                )
            }
        } else {
            val bmp = previewBitmap!!
            val aspectRatio = (bmp.width.toFloat() / bmp.height.toFloat()).coerceIn(0.35f, 3.0f)
            item {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 460.dp)
                            .aspectRatio(aspectRatio, matchHeightConstraintsFirst = aspectRatio < 1f)
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color.Black)
                            .onSizeChanged { imageBoxSize = it }
                            .pointerInput(bmp) {
                                detectDragGestures(
                                    onDragStart = { start ->
                                        activeDragStart = start
                                        activeDragCurrent = start
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        activeDragCurrent = change.position
                                    },
                                    onDragEnd = {
                                        val s = activeDragStart
                                        val e = activeDragCurrent
                                        val w = imageBoxSize.width.toFloat()
                                        val h = imageBoxSize.height.toFloat()
                                        if (s != null && e != null && w > 0f && h > 0f) {
                                            normalizedBoxes += NormalizedRedactionRect(
                                                left = (minOf(s.x, e.x) / w).coerceIn(0f, 1f),
                                                top = (minOf(s.y, e.y) / h).coerceIn(0f, 1f),
                                                right = (maxOf(s.x, e.x) / w).coerceIn(0f, 1f),
                                                bottom = (maxOf(s.y, e.y) / h).coerceIn(0f, 1f)
                                            )
                                        }
                                        activeDragStart = null
                                        activeDragCurrent = null
                                    },
                                    onDragCancel = {
                                        activeDragStart = null
                                        activeDragCurrent = null
                                    }
                                )
                            }
                    ) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Redaction canvas",
                            contentScale = ContentScale.Fit,
                            filterQuality = FilterQuality.High,
                            modifier = Modifier.fillMaxSize()
                        )
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val color = if (pixelateMode) Color(0xCC334155) else Color.Black
                            normalizedBoxes.forEach { nr ->
                                val l = nr.left * size.width
                                val t = nr.top * size.height
                                val r = nr.right * size.width
                                val b = nr.bottom * size.height
                                drawRect(color = color, topLeft = Offset(l, t), size = Size(r - l, b - t))
                            }
                            val s = activeDragStart
                            val e = activeDragCurrent
                            if (s != null && e != null) {
                                drawRect(
                                    color = Color(0x8800E5A0),
                                    topLeft = Offset(minOf(s.x, e.x), minOf(s.y, e.y)),
                                    size = Size(kotlin.math.abs(e.x - s.x), kotlin.math.abs(e.y - s.y))
                                )
                            }
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = notaryNote,
                    onValueChange = { notaryNote = it },
                    label = { Text("Optional Notary Evidence Note") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { normalizedBoxes.clear() }) { Text("Reset (${normalizedBoxes.size})") }
                    Button(
                        onClick = {
                            scope.launch(Dispatchers.IO) {
                                try {
                                    // Re-decode full-resolution original ARGB_8888 bitmap for lossless redaction
                                    val fullOrig = selectedImageUri?.let { uri ->
                                        val opts = BitmapFactory.Options().apply {
                                            inPreferredConfig = Bitmap.Config.ARGB_8888
                                            inMutable = true
                                        }
                                        context.contentResolver.openInputStream(uri)?.use {
                                            BitmapFactory.decodeStream(it, null, opts)
                                        }
                                    } ?: bmp.copy(Bitmap.Config.ARGB_8888, true)

                                    val mutable = if (fullOrig.isMutable && fullOrig.config == Bitmap.Config.ARGB_8888) {
                                        fullOrig
                                    } else {
                                        fullOrig.copy(Bitmap.Config.ARGB_8888, true).also {
                                            if (fullOrig !== bmp) fullOrig.recycle()
                                        }
                                    }

                                    try {
                                        val canvas = AndroidCanvas(mutable)
                                        val paint = AndroidPaint().apply {
                                            color = if (pixelateMode) android.graphics.Color.DKGRAY else android.graphics.Color.BLACK
                                            style = AndroidPaint.Style.FILL
                                        }
                                        normalizedBoxes.forEach { nr ->
                                            val left = (nr.left * mutable.width).coerceIn(0f, mutable.width.toFloat())
                                            val top = (nr.top * mutable.height).coerceIn(0f, mutable.height.toFloat())
                                            val right = (nr.right * mutable.width).coerceIn(0f, mutable.width.toFloat())
                                            val bottom = (nr.bottom * mutable.height).coerceIn(0f, mutable.height.toFloat())
                                            if (pixelateMode && right - left > 12f && bottom - top > 12f) {
                                                val block = (minOf(mutable.width, mutable.height) / 48).coerceIn(16, 48)
                                                var py = top.toInt()
                                                while (py < bottom.toInt()) {
                                                    var px = left.toInt()
                                                    while (px < right.toInt()) {
                                                        val sx = px.coerceIn(0, mutable.width - 1)
                                                        val sy = py.coerceIn(0, mutable.height - 1)
                                                        paint.color = mutable.getPixel(sx, sy)
                                                        canvas.drawRect(
                                                            px.toFloat(),
                                                            py.toFloat(),
                                                            minOf(px + block, right.toInt()).toFloat(),
                                                            minOf(py + block, bottom.toInt()).toFloat(),
                                                            paint
                                                        )
                                                        px += block
                                                    }
                                                    py += block
                                                }
                                            } else {
                                                canvas.drawRect(left, top, right, bottom, paint)
                                            }
                                        }
                                        val outDir = ExifScrubber.cleanedDirectory(context).apply { mkdirs() }
                                        val outFile = File(outDir, "redacted_${System.currentTimeMillis()}.jpg")
                                        FileOutputStream(outFile).use { mutable.compress(Bitmap.CompressFormat.JPEG, 96, it) }

                                        val proof = NotaryProofEngine.createProof(
                                            context = context,
                                            targetFile = outFile,
                                            note = notaryNote
                                        )
                                        val updated = NotaryProofEngine.listProofs(context)
                                        withContext(Dispatchers.Main) {
                                            savedProofs = updated
                                            onShowMessage("Saved full-res ${mutable.width}×${mutable.height} JPEG + .djproof (${proof.proofFile.name})")
                                        }
                                    } finally {
                                        if (mutable !== bmp) mutable.recycle()
                                    }
                                } catch (e: Exception) {
                                    CrashLogger.logError("RedactNotary", "Redaction/Notary save failed", e)
                                    withContext(Dispatchers.Main) { onShowMessage("Failed: ${e.message}") }
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save & Stamp .djproof")
                    }
                }
            }
        }

        item { SectionHeader("Tamper-Evident .djproof Certificates (${savedProofs.size})") }
        if (savedProofs.isEmpty()) {
            item {
                PixelTonalEmptyState(
                    icon = Icons.Filled.VerifiedUser,
                    title = "No .djproof Certificates Yet",
                    subtitle = "Pick a photo above and tap Save & Stamp .djproof to generate an Ed25519 proof."
                )
            }
        } else {
            items(savedProofs, key = { it.absolutePath }) { pf ->
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(pf.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("Signed Ed25519 / ECDSA • ${pf.length()} B", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(
                            onClick = {
                                scope.launch(Dispatchers.IO) {
                                    val ok = NotaryProofEngine.verifyProofText(pf.readText())
                                    withContext(Dispatchers.Main) {
                                        onShowMessage(if (ok) "Signature VALID ✓" else "Signature TAMPERED ✗")
                                    }
                                }
                            }
                        ) { Text("Verify") }
                    }
                }
            }
        }
    }
}

// =================================================================================================
// 4. ALERT & CLIP CATCHER ADDON: Notification Spam Leaderboard & Clipboard Text Expander Macros
// =================================================================================================

@Composable
fun SpamLeaderboardAndMacrosTab(
    database: MultiToolDatabase,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val notifications by remember(database) { database.notificationLogDao().observeAll() }.collectAsStateWithLifecycle(emptyList())
    val macros by remember(database) { database.textMacroDao().observeAll() }.collectAsStateWithLifecycle(emptyList())

    var triggerKey by remember { mutableStateOf(";sig") }
    var expansionText by remember { mutableStateOf("") }

    val leaderboard = remember(notifications) {
        notifications.groupingBy { it.appName.ifBlank { it.packageName } }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(10)
    }
    val maxCount = leaderboard.firstOrNull()?.value?.coerceAtLeast(1) ?: 1

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            HeroWorkbenchCard {
                Text("Notification Spam Leaderboard", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "Ranks the noisiest apps captured offline so you know which channels to mute.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (leaderboard.isEmpty()) {
                    Text("No captured notifications yet.", style = MaterialTheme.typography.bodySmall)
                } else {
                    leaderboard.forEach { (app, count) ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(app, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("$count alerts", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                            LinearProgressIndicator(
                                progress = { count.toFloat() / maxCount.toFloat() },
                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(4.dp))
                            )
                        }
                    }
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Offline Clipboard Text Expander & Macros", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "Create instant local snippets (e.g. ;vin, ;date, ;sig) and tap to expand & copy to clipboard.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = triggerKey,
                        onValueChange = { triggerKey = it },
                        label = { Text("Shortcut Trigger (e.g. ;vin, ;addr)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = expansionText,
                        onValueChange = { expansionText = it },
                        label = { Text("Expanded Text (supports {{DATE}} token)") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            if (triggerKey.isNotBlank() && expansionText.isNotBlank()) {
                                scope.launch(Dispatchers.IO) {
                                    database.textMacroDao().insert(
                                        TextMacroEntity(
                                            shortcutKey = triggerKey.trim(),
                                            expansion = expansionText.trim()
                                        )
                                    )
                                }
                                triggerKey = ";"
                                expansionText = ""
                                onShowMessage("Saved offline macro")
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save Macro")
                    }
                }
            }
        }

        item { SectionHeader("Saved Macros (${macros.size})") }
        items(macros, key = { it.id }) { m ->
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(m.shortcutKey, style = MaterialTheme.typography.titleSmall, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Text(m.expansion, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(
                        onClick = {
                            val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                            val expanded = m.expansion.replace("{{DATE}}", today)
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Macro", expanded))
                            onShowMessage("Expanded ${m.shortcutKey} to clipboard")
                        }
                    ) { Icon(Icons.Filled.ContentCopy, contentDescription = "Expand & copy") }
                    IconButton(
                        onClick = {
                            scope.launch(Dispatchers.IO) { database.textMacroDao().deleteById(m.id) }
                        }
                    ) { Icon(Icons.Filled.Delete, contentDescription = "Delete") }
                }
            }
        }
    }
}
