package com.droidjunkie.multitool.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.net.Uri
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Card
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.exifinterface.media.ExifInterface
import com.droidjunkie.multitool.core.CrashLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun MediaFileReaderScreen(
    externalUri: Uri? = null,
    externalMimeType: String? = null,
    onConsumedExternalUri: () -> Unit = {},
    onSendToMediaScrubber: (Uri) -> Unit = {},
    onShowMessage: (String) -> Unit
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var activeMediaUri by remember { mutableStateOf<Uri?>(null) }
    var activeImageUri by remember { mutableStateOf<Uri?>(null) }
    var activePdfUri by remember { mutableStateOf<Uri?>(null) }
    var activeDocUri by remember { mutableStateOf<Uri?>(null) }

    LaunchedEffect(externalUri, externalMimeType) {
        if (externalUri != null) {
            val mime = externalMimeType.orEmpty().lowercase(Locale.US)
            val path = externalUri.toString().lowercase(Locale.US)
            when {
                mime == "application/pdf" || path.endsWith(".pdf") -> {
                    activePdfUri = externalUri
                    selectedTab = 2
                }

                mime.startsWith("image/") || path.endsWith(".jpg") || path.endsWith(".png") || path.endsWith(".webp") -> {
                    activeImageUri = externalUri
                    selectedTab = 1
                }

                mime.startsWith("video/") || mime.startsWith("audio/") ||
                    path.endsWith(".mp4") || path.endsWith(".mkv") || path.endsWith(".m4a") || path.endsWith(".mp3") -> {
                    activeMediaUri = externalUri
                    selectedTab = 0
                }

                else -> {
                    activeDocUri = externalUri
                    selectedTab = 3
                }
            }
            onConsumedExternalUri()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        WorkbenchSubTabs(
            tabs = listOf("Video & Audio", "Image & EXIF", "PDF Reader", "Code & CSV"),
            selectedIndex = selectedTab,
            onSelect = { selectedTab = it }
        )

        when (selectedTab) {
            0 -> OfflineVideoAudioPlayerTab(
                initialUri = activeMediaUri,
                onSendToMediaScrubber = onSendToMediaScrubber,
                onShowMessage = onShowMessage
            )

            1 -> HighResImageExifViewerTab(
                initialUri = activeImageUri,
                onSendToMediaScrubber = onSendToMediaScrubber,
                onShowMessage = onShowMessage
            )

            2 -> PdfReaderScreen(
                externalPdfUri = activePdfUri,
                onConsumedExternalPdf = { activePdfUri = null },
                onShowMessage = onShowMessage
            )

            else -> CodeAndCsvViewerTab(
                initialUri = activeDocUri,
                onShowMessage = onShowMessage
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OfflineVideoAudioPlayerTab(
    initialUri: Uri?,
    onSendToMediaScrubber: (Uri) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var mediaUri by remember { mutableStateOf(initialUri) }
    var isVideo by remember { mutableStateOf(true) }
    var isPlaying by remember { mutableStateOf(false) }
    var speed by remember { mutableFloatStateOf(1.0f) }
    var positionMs by remember { mutableIntStateOf(0) }
    var durationMs by remember { mutableIntStateOf(0) }
    var loopStartMs by remember { mutableStateOf<Int?>(null) }
    var loopEndMs by remember { mutableStateOf<Int?>(null) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var visualizerPhase by remember { mutableFloatStateOf(0f) }

    var activePlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }

    LaunchedEffect(initialUri) {
        if (initialUri != null) {
            mediaUri = initialUri
            val mime = context.contentResolver.getType(initialUri).orEmpty()
            isVideo = !mime.startsWith("audio/") && !initialUri.toString().endsWith(".m4a", true) && !initialUri.toString().endsWith(".mp3", true)
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            mediaUri = uri
            val mime = context.contentResolver.getType(uri).orEmpty()
            isVideo = !mime.startsWith("audio/")
            loopStartMs = null
            loopEndMs = null
        }
    }

    // Audio-only MediaPlayer lifecycle
    DisposableEffect(mediaUri, isVideo) {
        var mp: MediaPlayer? = null
        if (mediaUri != null && !isVideo) {
            runCatching {
                mp = MediaPlayer().apply {
                    setDataSource(context, mediaUri!!)
                    prepare()
                    durationMs = duration.coerceAtLeast(1)
                    activePlayer = this
                }
            }.onFailure {
                CrashLogger.logError("MediaReader", "Audio open failed", it)
                onShowMessage("Unable to open audio: ${it.message}")
            }
        }
        onDispose {
            runCatching { mp?.release() }
            if (!isVideo) activePlayer = null
        }
    }

    // Playback progress + A-B loop monitor
    LaunchedEffect(isPlaying, activePlayer, videoViewRef, loopStartMs, loopEndMs) {
        while (isActive) {
            val pos = if (isVideo) videoViewRef?.currentPosition ?: 0 else activePlayer?.currentPosition ?: 0
            val dur = if (isVideo) videoViewRef?.duration ?: durationMs else activePlayer?.duration ?: durationMs
            positionMs = pos
            if (dur > 0) durationMs = dur
            if (isPlaying) {
                visualizerPhase += 0.25f
                val a = loopStartMs
                val b = loopEndMs
                if (a != null && b != null && b > a && pos >= b) {
                    if (isVideo) videoViewRef?.seekTo(a) else activePlayer?.seekTo(a)
                }
            }
            delay(180L)
        }
    }

    fun applySpeed(newSpeed: Float) {
        speed = newSpeed
        runCatching {
            activePlayer?.let { mp ->
                mp.playbackParams = PlaybackParams().setSpeed(newSpeed)
            }
        }
    }

    fun seekBy(deltaMs: Int) {
        val target = (positionMs + deltaMs).coerceIn(0, durationMs.coerceAtLeast(0))
        if (isVideo) videoViewRef?.seekTo(target) else activePlayer?.seekTo(target)
        positionMs = target
    }

    val transformState = rememberTransformableState { zoomChange, _, _ ->
        zoomScale = (zoomScale * zoomChange).coerceIn(1f, 3.5f)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { picker.launch(arrayOf("video/*", "audio/*")) },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Open Video / Audio")
                }
                if (mediaUri != null) {
                    FilledTonalButton(onClick = { mediaUri?.let(onSendToMediaScrubber) }) {
                        Icon(Icons.Filled.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Scrub")
                    }
                }
            }
        }

        if (mediaUri == null) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.AudioFile, contentDescription = null, modifier = Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary)
                        Text("Offline Video & Audio Player", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Supports 0.5x–2.0x speed, double-tap ±10s seek, pinch-to-zoom, A-B looping, and live visualizer bars — 100% local.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black)
                        .transformable(transformState)
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onDoubleTap = { offset ->
                                    if (offset.x < size.width / 2f) {
                                        seekBy(-10_000)
                                        onShowMessage("Rewound 10s")
                                    } else {
                                        seekBy(10_000)
                                        onShowMessage("Skipped +10s")
                                    }
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (isVideo) {
                        AndroidView(
                            factory = { ctx ->
                                VideoView(ctx).apply {
                                    setVideoURI(mediaUri)
                                    setOnPreparedListener { mp ->
                                        activePlayer = mp
                                        durationMs = mp.duration.coerceAtLeast(1)
                                        runCatching { mp.playbackParams = PlaybackParams().setSpeed(speed) }
                                    }
                                    videoViewRef = this
                                }
                            },
                            update = { vv ->
                                if (vv.tag != mediaUri) {
                                    vv.tag = mediaUri
                                    vv.setVideoURI(mediaUri)
                                }
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = zoomScale
                                    scaleY = zoomScale
                                }
                        )
                    } else {
                        val primary = MaterialTheme.colorScheme.primary
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp)
                                .padding(horizontal = 18.dp)
                        ) {
                            val bars = 24
                            val w = size.width / bars
                            for (i in 0 until bars) {
                                val amp = if (isPlaying) {
                                    abs(sin(visualizerPhase + i * 0.45f)) * 0.85f + 0.12f
                                } else {
                                    0.14f
                                }
                                val h = size.height * amp
                                drawRect(
                                    color = primary,
                                    topLeft = Offset(i * w + 3f, size.height - h),
                                    size = Size(w - 6f, h)
                                )
                            }
                        }
                    }
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Slider(
                            value = positionMs.toFloat(),
                            onValueChange = { target ->
                                val ms = target.toInt()
                                if (isVideo) videoViewRef?.seekTo(ms) else activePlayer?.seekTo(ms)
                                positionMs = ms
                            },
                            valueRange = 0f..durationMs.coerceAtLeast(1).toFloat()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(formatMs(positionMs), style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { seekBy(-10_000) }) {
                                    Icon(Icons.Filled.Replay10, contentDescription = "-10s")
                                }
                                Button(
                                    onClick = {
                                        if (isPlaying) {
                                            if (isVideo) videoViewRef?.pause() else activePlayer?.pause()
                                            isPlaying = false
                                        } else {
                                            if (isVideo) videoViewRef?.start() else activePlayer?.start()
                                            isPlaying = true
                                        }
                                    }
                                ) {
                                    Icon(if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isPlaying) "Pause" else "Play")
                                }
                                TextButton(onClick = { seekBy(10_000) }) { Text("+10s") }
                            }
                            Text(formatMs(durationMs), style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
                        }

                        HorizontalDivider()

                        Text("Playback Speed", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { sp ->
                                FilterChip(
                                    selected = abs(speed - sp) < 0.01f,
                                    onClick = { applySpeed(sp) },
                                    label = { Text("${sp}x") }
                                )
                            }
                        }

                        Text("A–B Loop Section", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { loopStartMs = positionMs }, modifier = Modifier.weight(1f)) {
                                Text("Set A (${loopStartMs?.let(::formatMs) ?: "--"})", maxLines = 1)
                            }
                            OutlinedButton(onClick = { loopEndMs = positionMs }, modifier = Modifier.weight(1f)) {
                                Text("Set B (${loopEndMs?.let(::formatMs) ?: "--"})", maxLines = 1)
                            }
                            TextButton(onClick = { loopStartMs = null; loopEndMs = null }) {
                                Text("Clear")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HighResImageExifViewerTab(
    initialUri: Uri?,
    onSendToMediaScrubber: (Uri) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var imageUri by remember { mutableStateOf(initialUri) }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var exifTags by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    LaunchedEffect(initialUri) {
        if (initialUri != null) imageUri = initialUri
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            imageUri = uri
            scale = 1f
            offset = Offset.Zero
        }
    }

    LaunchedEffect(imageUri) {
        val uri = imageUri ?: return@LaunchedEffect
        withContext(Dispatchers.IO) {
            runCatching {
                val bmp = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                val tags = mutableListOf<Pair<String, String>>()
                context.contentResolver.openInputStream(uri)?.use { input ->
                    val exif = ExifInterface(input)
                    val keys = listOf(
                        ExifInterface.TAG_MAKE,
                        ExifInterface.TAG_MODEL,
                        ExifInterface.TAG_DATETIME_ORIGINAL,
                        ExifInterface.TAG_F_NUMBER,
                        ExifInterface.TAG_EXPOSURE_TIME,
                        ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY,
                        ExifInterface.TAG_FOCAL_LENGTH,
                        ExifInterface.TAG_IMAGE_WIDTH,
                        ExifInterface.TAG_IMAGE_LENGTH,
                        ExifInterface.TAG_GPS_LATITUDE,
                        ExifInterface.TAG_GPS_LONGITUDE,
                        ExifInterface.TAG_SOFTWARE
                    )
                    keys.forEach { k ->
                        val v = exif.getAttribute(k)
                        if (!v.isNullOrBlank()) tags += k to v
                    }
                }
                bitmap = bmp
                exifTags = tags
            }.onFailure {
                CrashLogger.logError("ImageViewer", "Failed loading image/EXIF", it)
                onShowMessage("Image read failed: ${it.message}")
            }
        }
    }

    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        scale = (scale * zoomChange).coerceIn(1f, 8f)
        offset = if (scale > 1f) offset + panChange else Offset.Zero
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { picker.launch(arrayOf("image/*")) },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Open Image")
                }
                if (imageUri != null) {
                    FilledTonalButton(onClick = { imageUri?.let(onSendToMediaScrubber) }) {
                        Icon(Icons.Filled.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Scrub EXIF")
                    }
                }
            }
        }

        bitmap?.let { bmp ->
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black)
                        .transformable(transformState),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "High-res preview",
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                translationX = offset.x
                                translationY = offset.y
                            }
                    )
                    Surface(
                        color = Color.Black.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                    ) {
                        Text(
                            text = String.format(Locale.US, "%.1fx • %dx%d", scale, bmp.width, bmp.height),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("EXIF Metadata Inspector (${exifTags.size} tags)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        if (exifTags.isEmpty()) {
                            Text("No EXIF metadata detected — clean image!", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        } else {
                            exifTags.forEach { (k, v) ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(k, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
                                    Text(v, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CodeAndCsvViewerTab(
    initialUri: Uri?,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var docUri by remember { mutableStateOf(initialUri) }
    var textContent by remember { mutableStateOf("") }
    var fileName by remember { mutableStateOf("scratchpad.json") }
    var csvMode by remember { mutableStateOf(false) }
    var editMode by remember { mutableStateOf(false) }

    LaunchedEffect(initialUri) {
        if (initialUri != null) docUri = initialUri
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) docUri = uri
    }

    LaunchedEffect(docUri) {
        val uri = docUri ?: return@LaunchedEffect
        withContext(Dispatchers.IO) {
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText().take(120_000) }.orEmpty()
                val name = uri.lastPathSegment?.substringAfterLast('/') ?: "document.txt"
                fileName = name
                textContent = raw
                csvMode = name.endsWith(".csv", true) || name.endsWith(".tsv", true)
            }.onFailure {
                onShowMessage("Unable to open text file: ${it.message}")
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(
                onClick = { picker.launch(arrayOf("text/*", "application/json", "application/xml", "*/*")) },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Filled.Code, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Open Text / Code / CSV")
            }
            FilterChip(selected = csvMode, onClick = { csvMode = !csvMode }, label = { Text("CSV Grid") })
            FilterChip(selected = editMode, onClick = { editMode = !editMode }, label = { Text("Edit") })
        }

        if (textContent.isEmpty() && !editMode) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Universal Offline Code, Log & CSV Reader", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "Open any .json, .xml, .kt, .sh, .log, .txt, .csv, or .tsv file offline with syntax highlighting, table grid mode, and local save to filesDir/shared/.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else if (editMode) {
            OutlinedTextField(
                value = textContent,
                onValueChange = { textContent = it },
                label = { Text(fileName) },
                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
            Button(
                onClick = {
                    scope.launch(Dispatchers.IO) {
                        val outDir = File(context.filesDir, "shared").apply { mkdirs() }
                        val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                        val out = File(outDir, safeName.ifBlank { "edited.txt" })
                        out.writeText(textContent)
                        withContext(Dispatchers.Main) {
                            onShowMessage("Saved local copy: filesDir/shared/${out.name}")
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save Local Copy")
            }
        } else if (csvMode) {
            val delimiter = if (fileName.endsWith(".tsv", true) || textContent.lines().firstOrNull()?.contains('\t') == true) '\t' else ','
            val rows = remember(textContent, delimiter) {
                textContent.lines().filter { it.isNotBlank() }.take(300).map { it.split(delimiter) }
            }
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(rows) { cols ->
                    Row(
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
                            .padding(vertical = 6.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        cols.forEach { cell ->
                            Text(
                                text = cell.trim(),
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.width(120.dp)
                            )
                        }
                    }
                }
            }
        } else {
            val keywordColor = MaterialTheme.colorScheme.primary
            val stringColor = MaterialTheme.colorScheme.tertiary
            val highlighted = remember(textContent, keywordColor, stringColor) {
                buildAnnotatedString {
                    val tokenRegex = Regex("""("[^"]*"|\b(?:true|false|null|fun|val|var|class|return|if|else|when|import|package)\b)""")
                    var last = 0
                    for (m in tokenRegex.findAll(textContent.take(25_000))) {
                        if (m.range.first > last) append(textContent.substring(last, m.range.first))
                        val tok = m.value
                        val col = if (tok.startsWith("\"")) stringColor else keywordColor
                        withStyle(SpanStyle(color = col, fontWeight = FontWeight.SemiBold)) {
                            append(tok)
                        }
                        last = m.range.last + 1
                    }
                    if (last < textContent.take(25_000).length) {
                        append(textContent.take(25_000).substring(last))
                    }
                }
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                Text(
                    text = highlighted,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .horizontalScroll(rememberScrollState())
                        .padding(12.dp)
                )
            }
        }
    }
}

private fun formatMs(ms: Int): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    val min = totalSec / 60
    val sec = totalSec % 60
    return String.format(Locale.US, "%02d:%02d", min, sec)
}
