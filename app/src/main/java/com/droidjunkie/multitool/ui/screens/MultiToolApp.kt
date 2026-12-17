package com.droidjunkie.multitool.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HideImage
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Workspaces
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.droidjunkie.multitool.BuildConfig
import com.droidjunkie.multitool.R
import com.droidjunkie.multitool.core.CatcherStateManager
import com.droidjunkie.multitool.core.CatcherToggleResult
import com.droidjunkie.multitool.core.CrashLogger
import com.droidjunkie.multitool.core.DeviceHardwareProfile
import com.droidjunkie.multitool.core.LinkSanitizer
import com.droidjunkie.multitool.core.SetupChecklistStore
import com.droidjunkie.multitool.core.StorageManager
import com.droidjunkie.multitool.data.AppPreferences
import com.droidjunkie.multitool.data.DrawerSection
import com.droidjunkie.multitool.data.MultiToolDatabase
import com.droidjunkie.multitool.data.PreferencesManager
import com.droidjunkie.multitool.data.ToolDestination
import com.droidjunkie.multitool.service.QuickTileActions
import com.droidjunkie.multitool.shell.ShellBackend
import com.droidjunkie.multitool.shell.UnifiedShellRouter
import com.droidjunkie.multitool.ui.components.GlobalToolSearchEntry
import com.droidjunkie.multitool.ui.components.PixelAmber
import com.droidjunkie.multitool.ui.components.PixelEmerald
import com.droidjunkie.multitool.ui.nonroot.NonRootWorkbenchScreen
import com.droidjunkie.multitool.ui.root.RootWorkbenchScreen as UnifiedRootBootWorkbenchScreen
import com.droidjunkie.multitool.ui.tools.ProfilesAndEncyclopediaScreen
import com.droidjunkie.multitool.ui.tools.UsbOtgRescueScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

sealed interface IncomingAction {
    data class SharedText(val text: String) : IncomingAction
    data class SharedImage(val uri: Uri) : IncomingAction
    data class ViewMediaOrFile(val uri: Uri, val mimeType: String?) : IncomingAction
    data class QuickTile(val tileAction: String) : IncomingAction
    data class LauncherShortcut(val shortcutAction: String) : IncomingAction
}

private data class AppNavEntry(
    val destination: ToolDestination,
    val systemFilesTab: Int = 0,
    val hardwareTab: Int = 0,
    val customizationTab: Int = 0,
    val settingsTab: Int = 0
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MultiToolApp(
    preferencesManager: PreferencesManager,
    preferences: AppPreferences,
    hardwareProfile: DeviceHardwareProfile,
    onHardwareRescanned: (DeviceHardwareProfile) -> Unit,
    isLocked: Boolean,
    isDecoyMode: Boolean,
    onRequestBiometricUnlock: () -> Unit,
    onUnlockVaultNormal: () -> Unit,
    onUnlockAsDecoy: () -> Unit,
    keepScreenOn: Boolean,
    onToggleKeepScreenOn: (Boolean) -> Unit,
    incomingAction: IncomingAction? = null,
    onConsumeIncomingAction: () -> Unit = {}
) {
    val context = LocalContext.current
    val database = remember(context) { MultiToolDatabase.getInstance(context) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var currentDestination by rememberSaveable {
        mutableStateOf(
            ToolDestination.fromIdOrDefault(
                preferences.defaultStartDestinationId,
                ToolDestination.HOME
            )
        )
    }
    var systemFilesSubTab by rememberSaveable { mutableIntStateOf(0) }
    var hardwareSubTab by rememberSaveable { mutableIntStateOf(0) }
    var nonRootSubTab by rememberSaveable { mutableIntStateOf(0) }
    var customizationSubTab by rememberSaveable { mutableIntStateOf(0) }
    var settingsSubTab by rememberSaveable { mutableIntStateOf(0) }
    val navHistory = remember { mutableStateListOf<AppNavEntry>() }

    var showModuleGuideSheet by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var searchFocusTrigger by remember { mutableIntStateOf(0) }
    val routerStatus by UnifiedShellRouter.status.collectAsStateWithLifecycle()
    val showFeatureGuides by remember(context) {
        SetupChecklistStore.observeShowFeatureGuides(context)
    }.collectAsStateWithLifecycle(initialValue = true)

    var sharedLinkPayload by remember { mutableStateOf<String?>(null) }
    var sharedTextLabPayload by remember { mutableStateOf<String?>(null) }
    var sharedImagePayload by remember { mutableStateOf<Uri?>(null) }
    var pendingExternalPdfUri by remember { mutableStateOf<Uri?>(null) }
    var pendingReaderUri by remember { mutableStateOf<Uri?>(null) }
    var pendingReaderMime by remember { mutableStateOf<String?>(null) }
    var triggerQuickReceipt by remember { mutableStateOf(false) }
    var triggerSnapClipboard by remember { mutableStateOf(false) }

    var pendingCrashFile by remember { mutableStateOf<File?>(null) }
    var pendingCrashPreview by remember { mutableStateOf("") }
    var noEmailFallbackFile by remember { mutableStateOf<File?>(null) }

    val saveLogTxtLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri: Uri? ->
        val src = noEmailFallbackFile
        if (uri != null && src != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        val content = src.readText()
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(content.toByteArray(Charsets.UTF_8))
                        } != null
                    }.getOrDefault(false)
                }
                noEmailFallbackFile = null
                scope.launch {
                    snackbarHostState.showSnackbar(if (ok) "Saved ${src.name} as .txt" else "Failed saving log file")
                }
            }
        }
    }

    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }

    fun navigateTo(
        dest: ToolDestination,
        sysTab: Int? = null,
        hwTab: Int? = null,
        customTab: Int? = null,
        setTab: Int? = null,
        pushHistory: Boolean = true
    ) {
        if (pushHistory && (dest != currentDestination || sysTab != null || hwTab != null)) {
            val currentEntry = AppNavEntry(
                destination = currentDestination,
                systemFilesTab = systemFilesSubTab,
                hardwareTab = hardwareSubTab,
                customizationTab = customizationSubTab,
                settingsTab = settingsSubTab
            )
            if (navHistory.lastOrNull() != currentEntry) {
                navHistory.add(currentEntry)
                if (navHistory.size > 24) navHistory.removeAt(0)
            }
        }
        sysTab?.let { systemFilesSubTab = it }
        hwTab?.let { hardwareSubTab = it }
        customTab?.let { customizationSubTab = it }
        setTab?.let { settingsSubTab = it }
        currentDestination = dest
    }

    fun popBack(): Boolean {
        if (navHistory.isNotEmpty()) {
            val prev = navHistory.removeAt(navHistory.lastIndex)
            currentDestination = prev.destination
            systemFilesSubTab = prev.systemFilesTab
            hardwareSubTab = prev.hardwareTab
            customizationSubTab = prev.customizationTab
            settingsSubTab = prev.settingsTab
            return true
        }
        if (currentDestination != ToolDestination.HOME) {
            currentDestination = ToolDestination.HOME
            return true
        }
        return false
    }

    val shouldInterceptBack = showModuleGuideSheet ||
        navHistory.isNotEmpty() ||
        currentDestination != ToolDestination.HOME

    BackHandler(enabled = shouldInterceptBack) {
        when {
            showModuleGuideSheet -> showModuleGuideSheet = false
            navHistory.isNotEmpty() -> popBack()
            currentDestination != ToolDestination.HOME -> currentDestination = ToolDestination.HOME
        }
    }

    val showMessage: (String) -> Unit = { message ->
        scope.launch { snackbarHostState.showSnackbar(message) }
    }

    val showUndoableMessage: (String, () -> Unit) -> Unit = { message, undo ->
        scope.launch {
            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = "Undo",
                withDismissAction = true,
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                undo()
            }
        }
    }

    LaunchedEffect(currentDestination) {
        CrashLogger.activeModule = currentDestination.id
    }

    LaunchedEffect(isLocked) {
        if (!isLocked) {
            pinInput = ""
            pinError = null
        }
    }

    LaunchedEffect(Unit) {
        if (CrashLogger.hasUnreportedCrash(context)) {
            val file = CrashLogger.getUnreportedCrashFile(context)
            if (file != null) {
                pendingCrashPreview = withContext(Dispatchers.IO) {
                    runCatching { file.readText().take(1800) }.getOrDefault("")
                }
                pendingCrashFile = file
            }
        }
    }

    LaunchedEffect(incomingAction) {
        when (incomingAction) {
            is IncomingAction.SharedText -> {
                val txt = incomingAction.text
                if (LinkSanitizer.looksLikeUrl(txt) ||
                    txt.contains("http://", true) || txt.contains("https://", true)
                ) {
                    sharedLinkPayload = txt
                    navigateTo(ToolDestination.CLEANLINK_QR)
                } else {
                    sharedTextLabPayload = txt
                    navigateTo(ToolDestination.PRIVACY_TEXT_LAB)
                }
                onConsumeIncomingAction()
            }

            is IncomingAction.SharedImage -> {
                sharedImagePayload = incomingAction.uri
                navigateTo(ToolDestination.MEDIA_SCRUBBER)
                onConsumeIncomingAction()
            }

            is IncomingAction.ViewMediaOrFile -> {
                pendingReaderUri = incomingAction.uri
                pendingReaderMime = incomingAction.mimeType
                navigateTo(ToolDestination.MEDIA_FILE_READER)
                onConsumeIncomingAction()
            }

            is IncomingAction.QuickTile -> {
                when (incomingAction.tileAction) {
                    QuickTileActions.ACTION_SNAP_CLIPBOARD -> {
                        navigateTo(ToolDestination.ALERT_CLIP_CATCHER)
                        triggerSnapClipboard = true
                    }

                    QuickTileActions.ACTION_QUICK_RECEIPT -> {
                        navigateTo(ToolDestination.RECEIPTS_DOCS)
                        triggerQuickReceipt = true
                    }

                    QuickTileActions.ACTION_SCRUB_MEDIA -> navigateTo(ToolDestination.MEDIA_SCRUBBER)
                    QuickTileActions.ACTION_FILE_EXPLORER -> navigateTo(ToolDestination.SYSTEM_FILES, sysTab = 0)
                    QuickTileActions.ACTION_TORCH_BEACON -> navigateTo(ToolDestination.TORCH_BEACON)
                    QuickTileActions.ACTION_CLEAN_LINK -> navigateTo(ToolDestination.CLEANLINK_QR)
                    QuickTileActions.ACTION_TERMINAL -> navigateTo(ToolDestination.NETWORK_DEV_LAB)
                    QuickTileActions.ACTION_TOTP_2FA -> navigateTo(ToolDestination.PRIVACY_TEXT_LAB)
                }
                onConsumeIncomingAction()
            }

            is IncomingAction.LauncherShortcut -> {
                when (incomingAction.shortcutAction) {
                    "scan_receipt" -> {
                        navigateTo(ToolDestination.RECEIPTS_DOCS)
                        triggerQuickReceipt = true
                    }

                    "scrub_media" -> navigateTo(ToolDestination.MEDIA_SCRUBBER)
                    "file_explorer" -> navigateTo(ToolDestination.SYSTEM_FILES, sysTab = 0)
                    "clean_cache" -> {
                        scope.launch {
                            val freed = withContext(Dispatchers.IO) { StorageManager.clearTempCache(context) }
                            showMessage("Cleaned ${StorageManager.formatBytes(freed)} temp cache")
                        }
                        currentDestination = ToolDestination.HOME
                    }

                    "fast_animations" -> {
                        scope.launch {
                            val res = UnifiedShellRouter.execute(
                                context,
                                "settings put global window_animation_scale 0.75 && settings put global transition_animation_scale 0.75 && settings put global animator_duration_scale 0.75"
                            )
                            if (res.success) showMessage("Applied 0.75x tactile animations")
                            else navigateTo(ToolDestination.NON_ROOT_WORKBENCH)
                        }
                    }

                    "wireless_adb" -> navigateTo(ToolDestination.NON_ROOT_WORKBENCH)
                    "power_matrix" -> navigateTo(ToolDestination.ROOT_WORKBENCH)

                    "toggle_catcher" -> {
                        when (val res = CatcherStateManager.toggleCatcher(context)) {
                            CatcherToggleResult.NeedsSystemPermission -> {
                                runCatching {
                                    context.startActivity(
                                        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                    )
                                }
                                showMessage("Grant Notification Access to arm Alert Catcher.")
                            }

                            is CatcherToggleResult.Toggled -> {
                                showMessage(if (res.armed) "Alert Catcher ARMED" else "Alert Catcher PAUSED")
                            }
                        }
                        currentDestination = ToolDestination.HOME
                    }
                }
                onConsumeIncomingAction()
            }

            null -> Unit
        }
    }

    val launchEmailForLog: (File) -> Unit = { logFile ->
        val launched = CrashLogger.tryLaunchEmailClient(context, logFile)
        if (!launched) {
            noEmailFallbackFile = logFile
        }
    }

    val commandCenterLabel = stringResource(R.string.command_center)

    CompositionLocalProvider(LocalShowFeatureGuides provides showFeatureGuides) {
    Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = MaterialTheme.colorScheme.background,
                topBar = {
                    val isTopTab = currentDestination == ToolDestination.HOME ||
                        currentDestination == ToolDestination.DAILY_FIELD ||
                        currentDestination == ToolDestination.SYSTEM_LAB ||
                        currentDestination == ToolDestination.SETTINGS_SECURITY_HUB
                    val isHome = currentDestination == ToolDestination.HOME
                    val isDaily = currentDestination == ToolDestination.DAILY_FIELD
                    val topBarTitle = when (currentDestination) {
                        ToolDestination.HOME -> commandCenterLabel
                        ToolDestination.DAILY_FIELD -> "Daily & Field"
                        ToolDestination.SYSTEM_LAB -> "System & Lab"
                        ToolDestination.SETTINGS_SECURITY_HUB -> "Security & Settings"
                        else -> currentDestination.title
                    }
                    TopAppBar(
                        navigationIcon = {
                            if (!isTopTab) {
                                IconButton(onClick = { popBack() }) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                                }
                            }
                        },
                        title = {
                            Text(
                                text = topBarTitle,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        actions = {
                            if (isHome) {
                                val connLabel = when (routerStatus.activeBackend) {
                                    ShellBackend.ROOT -> "Root Active"
                                    ShellBackend.LOCAL_ADB -> "ADB Ready"
                                    ShellBackend.UNPRIVILEGED -> "Offline"
                                }
                                val connColor = when (routerStatus.activeBackend) {
                                    ShellBackend.ROOT -> PixelEmerald
                                    ShellBackend.LOCAL_ADB -> com.droidjunkie.multitool.ui.theme.ElectricCyan
                                    ShellBackend.UNPRIVILEGED -> PixelAmber
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = connColor.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = connLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = connColor,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                IconButton(onClick = { searchFocusTrigger++ }) {
                                    Icon(Icons.Filled.Search, contentDescription = "Search tools")
                                }
                            } else if (isDaily) {
                                Surface(
                                    shape = CircleShape,
                                    color = PixelEmerald.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = "● Offline Ready",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PixelEmerald,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            IconButton(onClick = { showModuleGuideSheet = true }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
                                    contentDescription = "Module Guide"
                                )
                            }
                            Box {
                                IconButton(onClick = { showOverflowMenu = true }) {
                                    Icon(Icons.Filled.MoreVert, contentDescription = "More actions")
                                }
                                DropdownMenu(
                                    expanded = showOverflowMenu,
                                    onDismissRequest = { showOverflowMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Bug Report") },
                                        leadingIcon = { Icon(Icons.Filled.BugReport, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                        onClick = {
                                            showOverflowMenu = false
                                            navigateTo(ToolDestination.SETTINGS_SECURITY_HUB, setTab = 4)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Appearance & Themes") },
                                        onClick = {
                                            showOverflowMenu = false
                                            navigateTo(ToolDestination.CUSTOMIZATION_STUDIO, customTab = 0)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Security & Settings") },
                                        onClick = {
                                            showOverflowMenu = false
                                            navigateTo(ToolDestination.SETTINGS_SECURITY_HUB, setTab = 0)
                                        }
                                    )
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background
                        )
                    )
                },
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    val activeBottomTab = when (currentDestination) {
                        ToolDestination.HOME -> 0
                        ToolDestination.DAILY_FIELD,
                        ToolDestination.MEDIA_SCRUBBER,
                        ToolDestination.CLEANLINK_QR,
                        ToolDestination.PRIVACY_TEXT_LAB,
                        ToolDestination.RECEIPTS_DOCS,
                        ToolDestination.MEDIA_FILE_READER,
                        ToolDestination.ALERT_CLIP_CATCHER,
                        ToolDestination.OFFLINE_LEDGER,
                        ToolDestination.INTERVALS_BENCH,
                        ToolDestination.GPS_COMPASS,
                        ToolDestination.ACOUSTIC_VOICE_BENCH,
                        ToolDestination.TORCH_BEACON -> 1

                        ToolDestination.SYSTEM_LAB,
                        ToolDestination.TOOLKIT,
                        ToolDestination.NON_ROOT_WORKBENCH,
                        ToolDestination.HARDWARE_SENSORS,
                        ToolDestination.NETWORK_DEV_LAB,
                        ToolDestination.FIELD_REFERENCE,
                        ToolDestination.PIXEL_TENSOR_LAB,
                        ToolDestination.ROOT_WORKBENCH,
                        ToolDestination.USB_OTG_RESCUE,
                        ToolDestination.SYSTEM_FILES,
                        ToolDestination.PROFILES_ENCYCLOPEDIA -> 2

                        ToolDestination.SETTINGS_SECURITY_HUB,
                        ToolDestination.CUSTOMIZATION_STUDIO -> 3
                    }
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                    ) {
                        NavigationBarItem(
                            selected = activeBottomTab == 0,
                            onClick = { navigateTo(ToolDestination.HOME, pushHistory = false) },
                            icon = { Icon(Icons.Filled.Home, contentDescription = "Command") },
                            label = { Text("Command", maxLines = 1) }
                        )
                        NavigationBarItem(
                            selected = activeBottomTab == 1,
                            onClick = { navigateTo(ToolDestination.DAILY_FIELD, pushHistory = false) },
                            icon = { Icon(Icons.Filled.Workspaces, contentDescription = "Daily & Field") },
                            label = { Text("Daily & Field", maxLines = 1) }
                        )
                        NavigationBarItem(
                            selected = activeBottomTab == 2,
                            onClick = { navigateTo(ToolDestination.SYSTEM_LAB, pushHistory = false) },
                            icon = { Icon(Icons.Filled.DeveloperBoard, contentDescription = "System & Lab") },
                            label = { Text("System & Lab", maxLines = 1) }
                        )
                        NavigationBarItem(
                            selected = activeBottomTab == 3,
                            onClick = { navigateTo(ToolDestination.SETTINGS_SECURITY_HUB, setTab = 0, pushHistory = false) },
                            icon = { Icon(Icons.Filled.Security, contentDescription = "Security") },
                            label = { Text("Security", maxLines = 1) }
                        )
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    val handleGlobalSearchHit: (GlobalToolSearchEntry) -> Unit = { hit ->
                        when {
                            hit.nonRootSubTab != null -> {
                                nonRootSubTab = hit.nonRootSubTab
                                navigateTo(ToolDestination.NON_ROOT_WORKBENCH)
                            }
                            hit.settingsSubTab != null -> {
                                navigateTo(ToolDestination.SETTINGS_SECURITY_HUB, setTab = hit.settingsSubTab)
                            }
                            else -> navigateTo(hit.destination)
                        }
                    }

                    when (currentDestination) {
                        ToolDestination.HOME -> CommandBentoHome(
                            preferencesManager = preferencesManager,
                            preferences = preferences,
                            hardwareProfile = hardwareProfile,
                            onNavigate = { dest -> navigateTo(dest) },
                            onSearchNavigate = handleGlobalSearchHit,
                            onShowMessage = showMessage,
                            onShowUndoableMessage = showUndoableMessage,
                            searchExpandedSignal = searchFocusTrigger
                        )

                        ToolDestination.DAILY_FIELD -> DailyFieldHubScreen(
                            onNavigate = { dest -> navigateTo(dest) },
                            onSearchNavigate = handleGlobalSearchHit
                        )

                        ToolDestination.SYSTEM_LAB -> SystemLabHubScreen(
                            hardwareProfile = hardwareProfile,
                            onOpenNonRootTab = { tabIdx ->
                                nonRootSubTab = tabIdx
                                navigateTo(ToolDestination.NON_ROOT_WORKBENCH)
                            },
                            onNavigate = { dest -> navigateTo(dest) },
                            onSearchNavigate = handleGlobalSearchHit,
                            onShowMessage = showMessage
                        )

                        ToolDestination.TOOLKIT -> ToolkitDirectoryScreen(
                            preferencesManager = preferencesManager,
                            preferences = preferences,
                            hardwareProfile = hardwareProfile,
                            onNavigate = { dest -> navigateTo(dest) },
                            onShowMessage = showMessage
                        )

                        ToolDestination.NON_ROOT_WORKBENCH -> NonRootWorkbenchScreen(
                            hardwareProfile = hardwareProfile,
                            engineerMode = preferences.engineerMode,
                            initialCategoryTab = nonRootSubTab,
                            onNavigate = { dest -> navigateTo(dest) },
                            onShowMessage = showMessage,
                            onShowUndoableMessage = showUndoableMessage
                        )

                        ToolDestination.USB_OTG_RESCUE -> UsbOtgRescueScreen(
                            onShowMessage = showMessage
                        )

                        ToolDestination.PROFILES_ENCYCLOPEDIA -> ProfilesAndEncyclopediaScreen(
                            hardwareProfile = hardwareProfile,
                            engineerMode = preferences.engineerMode,
                            onShowMessage = showMessage
                        )

                        ToolDestination.RECEIPTS_DOCS -> {
                            if (isDecoyMode) {
                                DecoyVaultEmptyPlaceholder("Receipts & Docs")
                            } else {
                                ReceiptsDocsScreen(
                                    database = database,
                                    triggerQuickScan = triggerQuickReceipt,
                                    onConsumedQuickScan = { triggerQuickReceipt = false },
                                    onShowMessage = showMessage
                                )
                            }
                        }

                        ToolDestination.CLEANLINK_QR -> CleanLinkQrScreen(
                            database = database,
                            preferencesManager = preferencesManager,
                            preferences = preferences,
                            initialSharedText = sharedLinkPayload,
                            onConsumedInitialText = { sharedLinkPayload = null },
                            onShowMessage = showMessage
                        )

                        ToolDestination.MEDIA_SCRUBBER -> MediaScrubberScreen(
                            initialImageUri = sharedImagePayload,
                            onConsumedInitialImage = { sharedImagePayload = null },
                            onShowMessage = showMessage
                        )

                        ToolDestination.ALERT_CLIP_CATCHER -> {
                            if (isDecoyMode) {
                                DecoyVaultEmptyPlaceholder("Alert & Clip Catcher")
                            } else {
                                AlertClipCatcherScreen(
                                    database = database,
                                    preferencesManager = preferencesManager,
                                    preferences = preferences,
                                    triggerClipboardSnap = triggerSnapClipboard,
                                    onConsumedClipboardSnap = { triggerSnapClipboard = false },
                                    onShowMessage = showMessage
                                )
                            }
                        }

                        ToolDestination.MEDIA_FILE_READER -> MediaFileReaderScreen(
                            externalUri = pendingReaderUri,
                            externalMimeType = pendingReaderMime,
                            onConsumedExternalUri = {
                                pendingReaderUri = null
                                pendingReaderMime = null
                            },
                            onSendToMediaScrubber = { uri ->
                                sharedImagePayload = uri
                                navigateTo(ToolDestination.MEDIA_SCRUBBER)
                            },
                            onShowMessage = showMessage
                        )

                        ToolDestination.HARDWARE_SENSORS -> HardwareSensorsScreen(
                            preferencesManager = preferencesManager,
                            preferences = preferences,
                            hardwareProfile = hardwareProfile,
                            initialSubTab = hardwareSubTab,
                            onShowMessage = showMessage
                        )

                        ToolDestination.SYSTEM_FILES -> SystemFilesScreen(
                            database = database,
                            initialSubTab = systemFilesSubTab,
                            externalPdfUri = pendingExternalPdfUri,
                            onConsumedExternalPdf = { pendingExternalPdfUri = null },
                            onOpenInBuiltInReader = { file, mime ->
                                val uri = runCatching {
                                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                }.getOrElse { Uri.fromFile(file) }
                                pendingReaderUri = uri
                                pendingReaderMime = mime
                                navigateTo(ToolDestination.MEDIA_FILE_READER)
                            },
                            onSendToMediaScrubber = { file ->
                                val uri = runCatching {
                                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                }.getOrElse { Uri.fromFile(file) }
                                sharedImagePayload = uri
                                navigateTo(ToolDestination.MEDIA_SCRUBBER)
                            },
                            onShowMessage = showMessage
                        )

                        ToolDestination.NETWORK_DEV_LAB -> NetworkDevLabScreen(
                            hardwareProfile = hardwareProfile,
                            onShowMessage = showMessage
                        )

                        ToolDestination.PRIVACY_TEXT_LAB -> {
                            if (isDecoyMode) {
                                DecoyVaultEmptyPlaceholder("Privacy, 2FA & Crypto")
                            } else {
                                PrivacyTextLabScreen(
                                    database = database,
                                    initialSharedText = sharedTextLabPayload,
                                    onConsumedSharedText = { sharedTextLabPayload = null },
                                    onShowMessage = showMessage
                                )
                            }
                        }

                        ToolDestination.ACOUSTIC_VOICE_BENCH -> AcousticVoiceBenchScreen(
                            onShowMessage = showMessage
                        )

                        ToolDestination.PIXEL_TENSOR_LAB -> PixelTensorLabScreen(
                            hardwareProfile = hardwareProfile,
                            onShowMessage = showMessage
                        )

                        ToolDestination.ROOT_WORKBENCH -> UnifiedRootBootWorkbenchScreen(
                            hardwareProfile = hardwareProfile,
                            onShowMessage = showMessage
                        )

                        ToolDestination.INTERVALS_BENCH -> IntervalsBenchScreen(
                            database = database,
                            keepScreenOn = keepScreenOn,
                            onToggleKeepScreenOn = onToggleKeepScreenOn,
                            onShowMessage = showMessage
                        )

                        ToolDestination.GPS_COMPASS -> GpsCompassScreen(
                            database = database,
                            onShowMessage = showMessage
                        )

                        ToolDestination.FIELD_REFERENCE -> FieldReferenceScreen()

                        ToolDestination.OFFLINE_LEDGER -> OfflineLedgerScreen(
                            database = database,
                            onShowMessage = showMessage
                        )

                        ToolDestination.TORCH_BEACON -> TorchBeaconScreen(
                            onShowMessage = showMessage
                        )

                        ToolDestination.CUSTOMIZATION_STUDIO -> CustomizationStudioScreen(
                            preferencesManager = preferencesManager,
                            preferences = preferences,
                            hardwareProfile = hardwareProfile,
                            initialTab = customizationSubTab,
                            onShowMessage = showMessage
                        )

                        ToolDestination.SETTINGS_SECURITY_HUB -> SettingsSecurityHubScreen(
                            preferencesManager = preferencesManager,
                            preferences = preferences,
                            hardwareProfile = hardwareProfile,
                            initialTab = settingsSubTab,
                            onTestBiometricUnlock = onRequestBiometricUnlock,
                            onPanicWiped = {
                                navHistory.clear()
                                currentDestination = ToolDestination.HOME
                            },
                            onHardwareRescanned = onHardwareRescanned,
                            onLaunchEmailLog = launchEmailForLog,
                            onOpenAppearance = { navigateTo(ToolDestination.CUSTOMIZATION_STUDIO, customTab = 0) },
                            onShowMessage = showMessage
                        )
                    }
                }
            }

            // Standardized Module "?" Feature Guide Bottom Sheet
            if (showModuleGuideSheet) {
                FeatureGuideBottomSheet(
                    destination = currentDestination,
                    showInlineGuides = showFeatureGuides,
                    onToggleInlineGuides = { enabled ->
                        scope.launch { SetupChecklistStore.setShowFeatureGuides(context, enabled) }
                    },
                    onDismiss = { showModuleGuideSheet = false }
                )
            }

            // Graceful No-Email-Client Fallback Dialog (Copy to Clipboard or Save as .txt)
            noEmailFallbackFile?.let { logFile ->
                AlertDialog(
                    onDismissRequest = { noEmailFallbackFile = null },
                    title = { Text("No Email App Installed") },
                    text = {
                        Text(
                            "No mail client was found to send ${logFile.name} to ${CrashLogger.SUPPORT_EMAIL}. Copy the formatted report to your clipboard or save it as a .txt file.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                val text = runCatching { logFile.readText() }.getOrDefault(logFile.name)
                                copyToClipboard(context, "ColdShell Crash Report", text)
                                noEmailFallbackFile = null
                                showMessage("Copied crash report to clipboard")
                            }
                        ) { Text("Copy to Clipboard") }
                    },
                    dismissButton = {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TextButton(
                                onClick = {
                                    saveLogTxtLauncher.launch(logFile.name)
                                }
                            ) { Text("Save as .txt") }
                            TextButton(onClick = { noEmailFallbackFile = null }) { Text("Close") }
                        }
                    }
                )
            }

            // Crash Recovery Flight Recorder AlertDialog on startup
            pendingCrashFile?.let { crashFile ->
                AlertDialog(
                    onDismissRequest = {
                        CrashLogger.markUnreportedCrashHandled(context)
                        pendingCrashFile = null
                    },
                    title = { Text("ColdShell hit a snag") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "An unexpected error was captured locally on the previous run. No personal vault contents were logged. Would you like to email the crash report to ${CrashLogger.SUPPORT_EMAIL}?",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 180.dp)
                            ) {
                                Text(
                                    text = pendingCrashPreview.ifBlank { crashFile.name },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    modifier = Modifier
                                        .verticalScroll(rememberScrollState())
                                        .padding(10.dp)
                                )
                            }
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                CrashLogger.markUnreportedCrashHandled(context)
                                pendingCrashFile = null
                                launchEmailForLog(crashFile)
                            },
                            shape = CircleShape
                        ) {
                            Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Email Crash Report")
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = {
                                CrashLogger.markUnreportedCrashHandled(context)
                                pendingCrashFile = null
                            }
                        ) {
                            Text("Dismiss")
                        }
                    }
                )
            }

        // Biometric / Custom Vault PIN / Duress Decoy PIN Lock Overlay
        if (isLocked) {
            val hasPinAuth = preferences.vaultPinHash.isNotEmpty() ||
                (preferences.duressPinEnabled && preferences.duressPinHash.isNotEmpty())
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    Spacer(Modifier.height(20.dp))
                    Text(
                        "ColdShell Locked",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Authenticate with biometrics or PIN to open your offline vault.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(24.dp))
                    Button(
                        onClick = onRequestBiometricUnlock,
                        shape = CircleShape
                    ) {
                        Icon(Icons.Filled.Fingerprint, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Unlock with Biometrics")
                    }

                    if (hasPinAuth) {
                        Spacer(Modifier.height(24.dp))
                        HorizontalDivider(modifier = Modifier.fillMaxWidth(0.75f))
                        Spacer(Modifier.height(16.dp))
                        OutlinedTextField(
                            value = pinInput,
                            onValueChange = {
                                pinInput = it.filter(Char::isDigit).take(8)
                                pinError = null
                            },
                            label = { Text("Vault PIN") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            isError = pinError != null,
                            supportingText = pinError?.let { err -> { Text(err) } },
                            modifier = Modifier.fillMaxWidth(0.75f)
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                val hashed = AppPreferences.hashPin(pinInput)
                                when {
                                    preferences.duressPinEnabled &&
                                        preferences.duressPinHash.isNotEmpty() &&
                                        hashed == preferences.duressPinHash -> {
                                        pinInput = ""
                                        pinError = null
                                        onUnlockAsDecoy()
                                    }

                                    preferences.vaultPinHash.isNotEmpty() &&
                                        hashed == preferences.vaultPinHash -> {
                                        pinInput = ""
                                        pinError = null
                                        onUnlockVaultNormal()
                                    }

                                    else -> pinError = "Invalid PIN"
                                }
                            },
                            enabled = pinInput.length >= 4,
                            shape = CircleShape
                        ) {
                            Text("Verify PIN")
                        }
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun DecoyVaultEmptyPlaceholder(moduleTitle: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        PixelTonalEmptyState(
            icon = Icons.Filled.Shield,
            title = moduleTitle,
            subtitle = "No local items stored yet."
        )
    }
}

@Composable
private fun CollapsibleDrawerSectionHeader(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Icon(
            imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
            contentDescription = if (expanded) "Collapse $title" else "Expand $title",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

private fun iconForDestination(destination: ToolDestination): ImageVector = when (destination) {
    ToolDestination.HOME -> Icons.Filled.Home
    ToolDestination.DAILY_FIELD -> Icons.Filled.Workspaces
    ToolDestination.SYSTEM_LAB -> Icons.Filled.DeveloperBoard
    ToolDestination.TOOLKIT -> Icons.Filled.Workspaces
    ToolDestination.NON_ROOT_WORKBENCH -> Icons.Filled.DeveloperBoard
    ToolDestination.USB_OTG_RESCUE -> Icons.Filled.Router
    ToolDestination.PROFILES_ENCYCLOPEDIA -> Icons.AutoMirrored.Filled.MenuBook
    ToolDestination.RECEIPTS_DOCS -> Icons.AutoMirrored.Filled.ReceiptLong
    ToolDestination.CLEANLINK_QR -> Icons.Filled.Link
    ToolDestination.MEDIA_SCRUBBER -> Icons.Filled.Shield
    ToolDestination.ALERT_CLIP_CATCHER -> Icons.Filled.Notifications
    ToolDestination.MEDIA_FILE_READER -> Icons.Filled.PlayCircle
    ToolDestination.HARDWARE_SENSORS -> Icons.Filled.DeveloperBoard
    ToolDestination.SYSTEM_FILES -> Icons.Filled.Workspaces
    ToolDestination.NETWORK_DEV_LAB -> Icons.Filled.Router
    ToolDestination.PRIVACY_TEXT_LAB -> Icons.Filled.HideImage
    ToolDestination.ACOUSTIC_VOICE_BENCH -> Icons.Filled.GraphicEq
    ToolDestination.PIXEL_TENSOR_LAB -> Icons.Filled.Memory
    ToolDestination.ROOT_WORKBENCH -> Icons.Filled.Terminal
    ToolDestination.INTERVALS_BENCH -> Icons.Filled.Timer
    ToolDestination.GPS_COMPASS -> Icons.Filled.Explore
    ToolDestination.FIELD_REFERENCE -> Icons.AutoMirrored.Filled.MenuBook
    ToolDestination.OFFLINE_LEDGER -> Icons.Filled.Calculate
    ToolDestination.TORCH_BEACON -> Icons.Filled.FlashlightOn
    ToolDestination.CUSTOMIZATION_STUDIO -> Icons.Filled.Palette
    ToolDestination.SETTINGS_SECURITY_HUB -> Icons.Filled.Security
}
