package com.droidjunkie.multitool.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.EnhancedEncryption
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import java.util.Locale
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.droidjunkie.multitool.core.ExplorerCategory
import com.droidjunkie.multitool.core.FileOpsManager
import com.droidjunkie.multitool.core.FileSortMode
import com.droidjunkie.multitool.core.StorageManager
import kotlinx.coroutines.launch
import java.io.File

private val BUILT_IN_READER_EXTENSIONS = setOf(
    "mp4", "mkv", "webm", "mp3", "m4a", "wav", "ogg", "flac",
    "jpg", "jpeg", "png", "webp", "gif",
    "pdf", "txt", "md", "json", "xml", "csv", "tsv", "log", "kt", "java", "sh"
)

@Composable
fun FileExplorerScreen(
    onOpenPdfUri: (Uri) -> Unit,
    onOpenInBuiltInReader: (File, String) -> Unit,
    onSendToMediaScrubber: (File) -> Unit,
    onHashFileUri: (Uri) -> Unit,
    onInspectApkFile: (File) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val rootDir = remember { FileOpsManager.externalRoot() }

    var hasAccess by remember { mutableStateOf(FileOpsManager.hasAllFilesAccess()) }
    var storageStats by remember { mutableStateOf(FileOpsManager.readDeviceStorageStats()) }
    var tempCacheBytes by remember { mutableStateOf(StorageManager.getTempCacheBytes(context)) }
    var currentDirPath by rememberSaveable { mutableStateOf(rootDir.absolutePath) }
    var category by rememberSaveable { mutableStateOf(ExplorerCategory.ALL) }
    var sortMode by rememberSaveable { mutableStateOf(FileSortMode.NAME) }
    var entries by remember { mutableStateOf<List<File>>(emptyList()) }

    var showMkdirDialog by remember { mutableStateOf(false) }
    var mkdirName by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<File?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<File?>(null) }
    var shredTarget by remember { mutableStateOf<File?>(null) }
    var encryptTarget by remember { mutableStateOf<File?>(null) }
    var encryptPass by remember { mutableStateOf("") }
    var showWatermarkDialog by remember { mutableStateOf(false) }
    var watermarkText by rememberSaveable { mutableStateOf("COPY FOR VERIFICATION ONLY") }
    var watermarkMaxDim by rememberSaveable { mutableStateOf("1600") }

    val batchWatermarkPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(20)
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val maxPx = watermarkMaxDim.toIntOrNull() ?: 1600
                val out = FileOpsManager.batchResizeAndWatermark(context, uris, maxPx, watermarkText)
                onShowMessage("Watermarked ${out.size} image(s) into filesDir/cleaned/")
            }
        }
    }

    val currentDir = remember(currentDirPath) { File(currentDirPath) }

    fun reload() {
        hasAccess = FileOpsManager.hasAllFilesAccess()
        storageStats = FileOpsManager.readDeviceStorageStats()
        scope.launch {
            entries = FileOpsManager.listDirectory(currentDir, category, sortMode)
        }
    }

    LaunchedEffect(currentDirPath, category, sortMode, hasAccess) {
        reload()
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        reload()
    }

    val breadcrumbs = remember(currentDirPath) {
        val rootPath = rootDir.absolutePath
        val rel = currentDirPath.removePrefix(rootPath).trim('/')
        val segments = mutableListOf("Storage" to rootDir)
        if (rel.isNotEmpty()) {
            var acc = rootDir
            for (part in rel.split('/')) {
                acc = File(acc, part)
                segments += part to acc
            }
        }
        segments
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            HeroWorkbenchCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Storage, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("Internal Storage", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${StorageManager.formatBytes(storageStats.usedBytes)} used of ${StorageManager.formatBytes(storageStats.totalBytes)} • ${StorageManager.formatBytes(storageStats.freeBytes)} free",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row {
                        IconButton(onClick = { showWatermarkDialog = true }) {
                            Icon(Icons.Filled.WaterDrop, contentDescription = "Batch resize & watermark")
                        }
                        IconButton(onClick = { showMkdirDialog = true }) {
                            Icon(Icons.Filled.CreateNewFolder, contentDescription = "New folder")
                        }
                        IconButton(onClick = { reload() }) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Refresh")
                        }
                    }
                }
                AccentProgressBar(progress = storageStats.usedFraction)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "App Temp Cache: ${StorageManager.formatBytes(tempCacheBytes)}",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    androidx.compose.material3.FilledTonalButton(
                        onClick = {
                            scope.launch {
                                val freed = StorageManager.clearTempCache(context)
                                tempCacheBytes = StorageManager.getTempCacheBytes(context)
                                storageStats = FileOpsManager.readDeviceStorageStats()
                                val msg = "Cleared temp cache (freed ${StorageManager.formatBytes(freed)})"
                                android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                                onShowMessage(msg)
                            }
                        },
                        shape = androidx.compose.foundation.shape.CircleShape
                    ) { Text("Clear Temp Cache") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val (dups, empties) = FileOpsManager.scanDuplicatesAndEmptyFolders(currentDir)
                                onShowMessage("Sweep: ${dups.size} duplicate group(s), ${empties.size} empty folder(s) in ${currentDir.name}")
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Sweep Dups/Empty", maxLines = 1) }
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val target = if (currentDir.canWrite()) currentDir else context.filesDir
                                val res = FileOpsManager.runStorageSpeedBenchmark(target, sizeMb = 12)
                                onShowMessage(
                                    String.format(
                                        Locale.US,
                                        "Storage Bench: Write %.0f MB/s • Read %.0f MB/s • 4K %.1f MB/s",
                                        res.seqWriteMbPerSec,
                                        res.seqReadMbPerSec,
                                        res.random4kMbPerSec
                                    )
                                )
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("UFS Speed Bench", maxLines = 1) }
                }
                InlineFeatureGuideNote(
                    "Tap any media, PDF, or text file to open it locally. In the ⋮ menu: SHA-256 Hash verifies file integrity, 3-Pass Secure Shred irreversibly overwrites data with random bytes before deleting, and Clear Temp Cache frees scratch files."
                )
            }
        }

        if (!hasAccess && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("All Files Access Needed", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Grant MANAGE_EXTERNAL_STORAGE to browse /storage/emulated/0, create folders, rename files, and extract ZIP archives offline.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Button(onClick = {
                            val intent = Intent(
                                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                Uri.parse("package:${context.packageName}")
                            )
                            context.startActivity(intent)
                        }) {
                            Text("Grant Storage Access")
                        }
                    }
                }
            }
        }

        // Category filters
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ExplorerCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat.label) }
                    )
                }
            }
        }

        // Breadcrumbs + sort
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    breadcrumbs.forEach { (label, dir) ->
                        AssistChip(
                            onClick = {
                                category = ExplorerCategory.ALL
                                currentDirPath = dir.absolutePath
                            },
                            label = { Text(label, maxLines = 1) }
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                AssistChip(
                    onClick = {
                        val nextIdx = (sortMode.ordinal + 1) % FileSortMode.entries.size
                        sortMode = FileSortMode.entries[nextIdx]
                    },
                    label = { Text("Sort: ${sortMode.label}") }
                )
            }
        }

        if (entries.isEmpty()) {
            item {
                EmptyStateCard(
                    if (hasAccess) "No files found in ${currentDir.name}."
                    else "Grant storage access above to view files in /storage/emulated/0."
                )
            }
        } else {
            items(entries, key = { it.absolutePath }) { file ->
                val extLower = file.extension.lowercase(Locale.US)
                ExplorerRow(
                    file = file,
                    onClick = {
                        when {
                            file.isDirectory -> {
                                category = ExplorerCategory.ALL
                                currentDirPath = file.absolutePath
                            }

                            extLower in BUILT_IN_READER_EXTENSIONS -> {
                                onOpenInBuiltInReader(file, FileOpsManager.guessMimeType(file))
                            }

                            extLower == "apk" -> {
                                onInspectApkFile(file)
                            }

                            else -> {
                                runCatching { FileOpsManager.getShareUri(context, file) }
                                    .onSuccess { uri ->
                                        shareFileUri(context, uri, FileOpsManager.guessMimeType(file), "Open / Share ${file.name}")
                                    }
                                    .onFailure { onShowMessage("Cannot share: ${it.message}") }
                            }
                        }
                    },
                    onOpenExternal = {
                        runCatching {
                            val uri = FileOpsManager.getShareUri(context, file)
                            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(uri, FileOpsManager.guessMimeType(file))
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(viewIntent, "Open With"))
                        }.onFailure { onShowMessage("No external app available: ${it.message}") }
                    },
                    onScrubExif = { onSendToMediaScrubber(file) },
                    onHash = {
                        runCatching { FileOpsManager.getShareUri(context, file) }
                            .onSuccess(onHashFileUri)
                            .onFailure { onShowMessage("Cannot hash file: ${it.message}") }
                    },
                    onRename = {
                        renameTarget = file
                        renameDraft = file.name
                    },
                    onZip = {
                        scope.launch {
                            runCatching { FileOpsManager.compressToZip(file) }
                                .onSuccess { zip ->
                                    reload()
                                    onShowMessage("Compressed to ${zip.name}")
                                }
                                .onFailure { onShowMessage("ZIP failed: ${it.message}") }
                        }
                    },
                    onUnzip = {
                        scope.launch {
                            runCatching { FileOpsManager.extractZip(file) }
                                .onSuccess { dest ->
                                    reload()
                                    onShowMessage("Extracted into ${dest.name}/")
                                }
                                .onFailure { onShowMessage("Extract failed: ${it.message}") }
                        }
                    },
                    onShare = {
                        runCatching { FileOpsManager.getShareUri(context, file) }
                            .onSuccess { uri ->
                                shareFileUri(context, uri, FileOpsManager.guessMimeType(file), "Share ${file.name}")
                            }
                            .onFailure { onShowMessage("Share failed: ${it.message}") }
                    },
                    onEncryptVault = {
                        encryptTarget = file
                        encryptPass = ""
                    },
                    onShred = { shredTarget = file },
                    onDelete = { deleteTarget = file }
                )
            }
        }
    }

    if (showMkdirDialog) {
        AlertDialog(
            onDismissRequest = { showMkdirDialog = false },
            title = { Text("Create Folder") },
            text = {
                OutlinedTextField(
                    value = mkdirName,
                    onValueChange = { mkdirName = it },
                    label = { Text("Folder name") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    enabled = mkdirName.isNotBlank(),
                    onClick = {
                        val ok = FileOpsManager.createFolder(currentDir, mkdirName)
                        mkdirName = ""
                        showMkdirDialog = false
                        reload()
                        onShowMessage(if (ok) "Folder created" else "Could not create folder")
                    }
                ) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showMkdirDialog = false }) { Text("Cancel") } }
        )
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename") },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it },
                    label = { Text("New name") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    enabled = renameDraft.isNotBlank(),
                    onClick = {
                        val ok = FileOpsManager.renameFile(target, renameDraft)
                        renameTarget = null
                        reload()
                        onShowMessage(if (ok) "Renamed" else "Rename failed")
                    }
                ) { Text("Rename") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete ${if (target.isDirectory) "Folder" else "File"}?") },
            text = { Text("Permanently delete '${target.name}'? This cannot be undone.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        val ok = FileOpsManager.deleteRecursively(target)
                        deleteTarget = null
                        reload()
                        onShowMessage(if (ok) "Deleted ${target.name}" else "Delete failed")
                    }
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel") } }
        )
    }

    shredTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { shredTarget = null },
            title = { Text("3-Pass Secure Shred?") },
            text = { Text("Overwrites '${target.name}' 3 times with SecureRandom noise and fsyncs before deleting. Irrecoverable.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        shredTarget = null
                        scope.launch {
                            val ok = FileOpsManager.shredFile3Pass(target)
                            reload()
                            onShowMessage(if (ok) "Securely shredded ${target.name}" else "Shred failed")
                        }
                    }
                ) { Text("Shred 3x") }
            },
            dismissButton = { TextButton(onClick = { shredTarget = null }) { Text("Cancel") } }
        )
    }

    encryptTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { encryptTarget = null },
            title = { Text("AES-256 Archive Vault (.djzip)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Compress and encrypt '${target.name}' with PBKDF2 + AES-GCM.")
                    OutlinedTextField(
                        value = encryptPass,
                        onValueChange = { encryptPass = it },
                        label = { Text("Passphrase (min 6 chars)") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = encryptPass.length >= 6,
                    onClick = {
                        val pass = encryptPass
                        encryptTarget = null
                        scope.launch {
                            runCatching { FileOpsManager.createEncryptedArchive(target, pass) }
                                .onSuccess { f ->
                                    reload()
                                    onShowMessage("Created encrypted vault: ${f.name}")
                                }
                                .onFailure { onShowMessage("Encrypt failed: ${it.message}") }
                        }
                    }
                ) { Text("Encrypt") }
            },
            dismissButton = { TextButton(onClick = { encryptTarget = null }) { Text("Cancel") } }
        )
    }

    if (showWatermarkDialog) {
        AlertDialog(
            onDismissRequest = { showWatermarkDialog = false },
            title = { Text("Batch Image Resize & Watermark") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = watermarkText,
                        onValueChange = { watermarkText = it },
                        label = { Text("Watermark text") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = watermarkMaxDim,
                        onValueChange = { watermarkMaxDim = it.filter { c -> c.isDigit() } },
                        label = { Text("Max dimension (px)") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    showWatermarkDialog = false
                    batchWatermarkPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }) { Text("Pick Photos") }
            },
            dismissButton = { TextButton(onClick = { showWatermarkDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun ExplorerRow(
    file: File,
    onClick: () -> Unit,
    onOpenExternal: () -> Unit,
    onScrubExif: () -> Unit,
    onHash: () -> Unit,
    onRename: () -> Unit,
    onZip: () -> Unit,
    onUnzip: () -> Unit,
    onShare: () -> Unit,
    onEncryptVault: () -> Unit,
    onShred: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val ext = file.extension.lowercase()
    val icon = when {
        file.isDirectory -> Icons.Filled.Folder
        ext == "pdf" -> Icons.Filled.PictureAsPdf
        ext == "apk" -> Icons.Filled.Android
        ext in setOf("jpg", "jpeg", "png", "webp", "gif") -> Icons.Filled.Image
        ext in setOf("zip", "tar", "gz") -> Icons.Filled.Archive
        else -> Icons.Filled.Description
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (file.isDirectory) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = file.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (file.isDirectory) {
                        "Folder • ${formatTimestamp(file.lastModified())}"
                    } else {
                        "${StorageManager.formatBytes(file.length())} • ${formatTimestamp(file.lastModified())}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = { menuExpanded = true }) {
                Icon(Icons.Filled.MoreVert, contentDescription = "More actions")
            }
            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                if (!file.isDirectory) {
                    DropdownMenuItem(
                        text = { Text("Open With External App") },
                        leadingIcon = { Icon(Icons.Filled.Description, null) },
                        onClick = { menuExpanded = false; onOpenExternal() }
                    )
                    if (ext in setOf("jpg", "jpeg", "png", "webp")) {
                        DropdownMenuItem(
                            text = { Text("Scrub EXIF Metadata") },
                            leadingIcon = { Icon(Icons.Filled.Image, null) },
                            onClick = { menuExpanded = false; onScrubExif() }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("SHA-256 Hash") },
                        leadingIcon = { Icon(Icons.Filled.Fingerprint, null) },
                        onClick = { menuExpanded = false; onHash() }
                    )
                    DropdownMenuItem(
                        text = { Text("Share") },
                        leadingIcon = { Icon(Icons.Filled.Share, null) },
                        onClick = { menuExpanded = false; onShare() }
                    )
                }
                if (ext == "zip") {
                    DropdownMenuItem(
                        text = { Text("Extract ZIP") },
                        leadingIcon = { Icon(Icons.Filled.FolderZip, null) },
                        onClick = { menuExpanded = false; onUnzip() }
                    )
                } else {
                    DropdownMenuItem(
                        text = { Text("Compress to ZIP") },
                        leadingIcon = { Icon(Icons.Filled.FolderZip, null) },
                        onClick = { menuExpanded = false; onZip() }
                    )
                }
                DropdownMenuItem(
                    text = { Text("AES-Encrypted Archive (.djzip)") },
                    leadingIcon = { Icon(Icons.Filled.EnhancedEncryption, null) },
                    onClick = { menuExpanded = false; onEncryptVault() }
                )
                DropdownMenuItem(
                    text = { Text("Rename") },
                    leadingIcon = { Icon(Icons.Filled.DriveFileRenameOutline, null) },
                    onClick = { menuExpanded = false; onRename() }
                )
                DropdownMenuItem(
                    text = { Text("3-Pass Secure Shred") },
                    leadingIcon = { Icon(Icons.Filled.DeleteForever, null) },
                    onClick = { menuExpanded = false; onShred() }
                )
                DropdownMenuItem(
                    text = { Text("Delete") },
                    leadingIcon = { Icon(Icons.Filled.Delete, null) },
                    onClick = { menuExpanded = false; onDelete() }
                )
            }
        }
    }
}
