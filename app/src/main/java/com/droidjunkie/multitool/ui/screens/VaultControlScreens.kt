package com.droidjunkie.multitool.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPasteOff
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import kotlin.math.roundToInt
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.droidjunkie.multitool.BuildConfig
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.droidjunkie.multitool.core.AmtBackupManager
import com.droidjunkie.multitool.core.AmtRestoreSummary
import com.droidjunkie.multitool.core.CommandSnapshotStore
import com.droidjunkie.multitool.shell.ShellBackend
import com.droidjunkie.multitool.shell.UnifiedShellRouter
import com.droidjunkie.multitool.ui.components.PixelAmber
import com.droidjunkie.multitool.ui.components.PixelBlue
import com.droidjunkie.multitool.ui.components.PixelEmerald
import com.droidjunkie.multitool.ui.components.PixelFlatToolRow
import com.droidjunkie.multitool.ui.components.PixelIndigo
import com.droidjunkie.multitool.ui.components.PixelOrange
import com.droidjunkie.multitool.ui.components.PixelPurple
import com.droidjunkie.multitool.ui.components.PixelSectionHeader
import com.droidjunkie.multitool.ui.components.PixelTeal
import com.droidjunkie.multitool.core.AppIconManager
import com.droidjunkie.multitool.security.SigningIntegrity
import com.droidjunkie.multitool.core.CrashLogger
import com.droidjunkie.multitool.core.DeviceHardwareProfile
import com.droidjunkie.multitool.core.DeviceProfileManager
import com.droidjunkie.multitool.core.LocaleHelper
import com.droidjunkie.multitool.core.LogcatReader
import com.droidjunkie.multitool.core.ProtectSensitiveContent
import com.droidjunkie.multitool.core.SetupChecklistStore
import com.droidjunkie.multitool.core.StorageManager
import com.droidjunkie.multitool.core.StorageSnapshot
import com.droidjunkie.multitool.core.VaultBackupManager
import com.droidjunkie.multitool.core.VaultRestoreMode
import com.droidjunkie.multitool.core.VaultSelection
import com.droidjunkie.multitool.service.QuickTileActions
import com.droidjunkie.multitool.data.AccentSource
import com.droidjunkie.multitool.data.AppIconVariant
import com.droidjunkie.multitool.data.AppPreferences
import com.droidjunkie.multitool.data.CommandCenterPreset
import com.droidjunkie.multitool.data.LockTimeout
import com.droidjunkie.multitool.data.PreferencesManager
import com.droidjunkie.multitool.data.RetentionPeriod
import com.droidjunkie.multitool.data.RgbColor
import com.droidjunkie.multitool.core.TesterModePackager
import com.droidjunkie.multitool.data.SurfaceMode
import com.droidjunkie.multitool.data.ThemePreset
import com.droidjunkie.multitool.data.ToolDestination
import com.droidjunkie.multitool.ui.components.StatusPill
import com.droidjunkie.multitool.ui.theme.BadgeHardened
import com.droidjunkie.multitool.ui.tools.LocalRuleAutomationCard
import com.droidjunkie.multitool.ui.theme.PresetRgbSwatches
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// =================================================================================================
// UNIFIED HUB 1: CUSTOMIZATION STUDIO (Theme & RGB | App Icons | Home Tiles | Drawer & Start Screen)
// =================================================================================================

@Composable
fun CustomizationStudioScreen(
    preferencesManager: PreferencesManager,
    preferences: AppPreferences,
    hardwareProfile: DeviceHardwareProfile,
    initialTab: Int = 0,
    onShowMessage: (String) -> Unit
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(initialTab) }

    LaunchedEffect(initialTab) {
        if (initialTab in 0..3) selectedTab = initialTab
    }

    Column(modifier = Modifier.fillMaxSize()) {
        WorkbenchSubTabs(
            tabs = listOf("Theme & RGB", "Language & Icons", "Home Layout", "Drawer & Start Screen"),
            selectedIndex = selectedTab,
            onSelect = { selectedTab = it }
        )
        when (selectedTab) {
            0 -> ThemeRgbTab(preferencesManager, preferences, hardwareProfile)
            1 -> AppIconsTab(preferencesManager, preferences, onShowMessage)
            2 -> HomeTilesManagerTab(preferencesManager, preferences, onShowMessage)
            else -> CustomizeMenuScreen(preferencesManager, preferences)
        }
    }
}

// =================================================================================================
// UNIFIED HUB 2: SETTINGS & SECURITY
// (Security & Lock | Storage & Retention | Encrypted Backup | Local Automation | Diagnostics & Logs)
// =================================================================================================

@Composable
fun SettingsSecurityHubScreen(
    preferencesManager: PreferencesManager,
    preferences: AppPreferences,
    hardwareProfile: DeviceHardwareProfile,
    initialTab: Int = 0,
    onTestBiometricUnlock: () -> Unit,
    onPanicWiped: () -> Unit,
    onHardwareRescanned: (DeviceHardwareProfile) -> Unit,
    onLaunchEmailLog: (File) -> Unit,
    onOpenAppearance: () -> Unit = {},
    onShowMessage: (String) -> Unit
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(initialTab) }

    LaunchedEffect(initialTab) {
        if (initialTab in 0..4) selectedTab = initialTab
    }

    Column(modifier = Modifier.fillMaxSize()) {
        WorkbenchSubTabs(
            tabs = listOf(
                "Security & Settings",
                "Storage & Retention",
                "Encrypted Backup",
                "Local Automation",
                "Bug Report & Logs"
            ),
            selectedIndex = selectedTab,
            onSelect = { selectedTab = it }
        )
        when (selectedTab) {
            0 -> SecurityLockScreen(
                preferencesManager = preferencesManager,
                preferences = preferences,
                onTestBiometricUnlock = onTestBiometricUnlock,
                onPanicWiped = onPanicWiped,
                onJumpToBackup = { selectedTab = 2 },
                onJumpToBugReport = { selectedTab = 4 },
                onOpenAppearance = onOpenAppearance,
                onShowMessage = onShowMessage
            )
            1 -> StorageRetentionScreen(preferencesManager, preferences, onShowMessage)
            2 -> EncryptedBackupScreen(onShowMessage)
            3 -> LocalAutomationTab(preferencesManager, preferences, onShowMessage)
            else -> DiagnosticsLogsScreen(
                preferencesManager = preferencesManager,
                preferences = preferences,
                hardwareProfile = hardwareProfile,
                onHardwareRescanned = onHardwareRescanned,
                onLaunchEmailLog = onLaunchEmailLog,
                onShowMessage = onShowMessage
            )
        }
    }
}

// =================================================================================================
// THEME & RGB TAB
// =================================================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ThemeRgbTab(
    preferencesManager: PreferencesManager,
    preferences: AppPreferences,
    hardwareProfile: DeviceHardwareProfile
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            HeroWorkbenchCard {
                Text("Tactile Telemetry Theme Palette", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "Choose between Pure OLED Stealth, Android 12+ Material You Dynamic, or high-contrast Graphene Monochrome.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ThemePreset.entries.forEach { preset ->
                        FilterChip(
                            selected = preferences.themePreset == preset,
                            onClick = {
                                preferencesManager.update { p ->
                                    when (preset) {
                                        ThemePreset.PURE_OLED_STEALTH -> p.copy(
                                            themePreset = preset,
                                            surfaceMode = SurfaceMode.OLED_BLACK
                                        )
                                        ThemePreset.MATERIAL_YOU_DYNAMIC -> p.copy(
                                            themePreset = preset,
                                            accentSource = AccentSource.WALLPAPER_DYNAMIC
                                        )
                                        ThemePreset.GRAPHENE_MONOCHROME -> p.copy(
                                            themePreset = preset,
                                            surfaceMode = SurfaceMode.OLED_BLACK
                                        )
                                    }
                                }
                            },
                            label = { Text(preset.label) }
                        )
                    }
                }
                Text(
                    preferences.themePreset.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        item {
            HeroWorkbenchCard {
                Text("Surface Mode", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "Instant switching across System, Light, Dark, and pure #000000 OLED Black.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SurfaceMode.entries.forEach { mode ->
                        FilterChip(
                            selected = preferences.surfaceMode == mode,
                            onClick = { preferencesManager.update { it.copy(surfaceMode = mode) } },
                            label = { Text(mode.label) }
                        )
                    }
                }
                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Lock Highest Refresh Rate (${hardwareProfile.maxRefreshRateHz.roundToInt()}Hz)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "Locks window preferredDisplayModeId to your panel's max compatible Hz.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = preferences.lockMaxRefreshRate,
                        onCheckedChange = { enabled -> preferencesManager.update { it.copy(lockMaxRefreshRate = enabled) } }
                    )
                }
                HorizontalDivider()
                val context = LocalContext.current
                val guideScope = rememberCoroutineScope()
                val showGuides = LocalShowFeatureGuides.current
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Show Inline Feature Explanations",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "Show plain-English descriptions beneath tools and controls (always accessible via ?).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = showGuides,
                        onCheckedChange = { enabled ->
                            guideScope.launch { SetupChecklistStore.setShowFeatureGuides(context, enabled) }
                        }
                    )
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Accent Color Source", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        AccentSource.entries.forEach { src ->
                            FilterChip(
                                selected = preferences.accentSource == src,
                                onClick = { preferencesManager.update { it.copy(accentSource = src) } },
                                label = { Text(src.label) }
                            )
                        }
                    }

                    if (preferences.accentSource == AccentSource.CUSTOM_RGB) {
                        RgbColorEditor(
                            title = "Custom Primary RGB",
                            rgb = preferences.customRgb,
                            onRgbChange = { newRgb -> preferencesManager.update { it.copy(customRgb = newRgb) } }
                        )
                    }

                    if (preferences.accentSource == AccentSource.GRADIENT_ACCENT) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Render Subtle Material You Gradients", style = MaterialTheme.typography.bodyMedium)
                            Switch(
                                checked = preferences.gradientEnabled,
                                onCheckedChange = { enabled -> preferencesManager.update { it.copy(gradientEnabled = enabled) } }
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            Color(preferences.gradientStartRgb.toArgbInt()),
                                            Color(preferences.gradientEndRgb.toArgbInt())
                                        )
                                    )
                                )
                        )
                        RgbColorEditor(
                            title = "Gradient Start RGB",
                            rgb = preferences.gradientStartRgb,
                            onRgbChange = { start -> preferencesManager.update { it.copy(gradientStartRgb = start) } }
                        )
                        HorizontalDivider()
                        RgbColorEditor(
                            title = "Gradient End RGB",
                            rgb = preferences.gradientEndRgb,
                            onRgbChange = { end -> preferencesManager.update { it.copy(gradientEndRgb = end) } }
                        )
                    }
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Live Tonal Palette Preview", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PaletteChip("Primary", MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary, Modifier.weight(1f))
                        PaletteChip("Secondary", MaterialTheme.colorScheme.secondary, MaterialTheme.colorScheme.onSecondary, Modifier.weight(1f))
                        PaletteChip("Tertiary", MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.onTertiary, Modifier.weight(1f))
                    }
                    AccentProgressBar(progress = 0.75f)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppIconsTab(
    preferencesManager: PreferencesManager,
    preferences: AppPreferences,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val activeLang = remember(preferences.appLanguageTag) { LocaleHelper.resolveLanguage(preferences.appLanguageTag) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            HeroWorkbenchCard {
                Text("Offline App Language (${activeLang.nativeLabel})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "100% bundled multi-language UI (including Arabic RTL) while keeping technical keys & shell commands in canonical English.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LocaleHelper.supportedLanguages.forEach { lang ->
                        FilterChip(
                            selected = activeLang.tag == lang.tag,
                            onClick = {
                                preferencesManager.update { it.copy(appLanguageTag = lang.tag) }
                                LocaleHelper.applyLanguageTag(lang.tag)
                                onShowMessage("Language switched to ${lang.nativeLabel}")
                            },
                            label = { Text(lang.nativeLabel) }
                        )
                    }
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Launcher App Icon Switcher", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Switch between Default, Stealth Black, and Terminal Green icons using Android <activity-alias> entries.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        AppIconVariant.entries.forEach { variant ->
                            FilterChip(
                                selected = preferences.appIcon == variant,
                                onClick = {
                                    preferencesManager.update { it.copy(appIcon = variant) }
                                    val ok = AppIconManager.applyAppIcon(context, variant)
                                    onShowMessage(
                                        if (ok) "Applied '${variant.label}' app icon"
                                        else "Unable to switch icon on this launcher"
                                    )
                                },
                                label = { Text(variant.label) }
                            )
                        }
                    }
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("3 Configurable Quick Settings Tiles", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Assign custom workbench actions to Quick Settings Tile Slots 1, 2, and 3.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    QuickTileSlotSelector(
                        slotLabel = "Quick Tile 1",
                        currentAction = preferences.quickTile1Action,
                        onSelect = { act ->
                            preferencesManager.update { it.copy(quickTile1Action = act) }
                            onShowMessage("Tile 1 set to ${QuickTileActions.labelFor(act)}")
                        }
                    )
                    HorizontalDivider()
                    QuickTileSlotSelector(
                        slotLabel = "Quick Tile 2",
                        currentAction = preferences.quickTile2Action,
                        onSelect = { act ->
                            preferencesManager.update { it.copy(quickTile2Action = act) }
                            onShowMessage("Tile 2 set to ${QuickTileActions.labelFor(act)}")
                        }
                    )
                    HorizontalDivider()
                    QuickTileSlotSelector(
                        slotLabel = "Quick Tile 3",
                        currentAction = preferences.quickTile3Action,
                        onSelect = { act ->
                            preferencesManager.update { it.copy(quickTile3Action = act) }
                            onShowMessage("Tile 3 set to ${QuickTileActions.labelFor(act)}")
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickTileSlotSelector(
    slotLabel: String,
    currentAction: String,
    onSelect: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("$slotLabel: ${QuickTileActions.labelFor(currentAction)}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            QuickTileActions.allOptions.forEach { (key, label) ->
                FilterChip(
                    selected = currentAction == key,
                    onClick = { onSelect(key) },
                    label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }
    }
}

@Composable
private fun HomeTilesManagerTab(
    preferencesManager: PreferencesManager,
    preferences: AppPreferences,
    onShowMessage: (String) -> Unit
) {
    val tiles = preferences.bentoTiles

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            HeroWorkbenchCard {
                Text("Home Bento Tile Manager", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "Show/hide tiles, switch between Compact (1x1) and Wide (2x1), reorder, or long-press and drag directly on Home.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(onClick = {
                    preferencesManager.update { it.copy(bentoTiles = AppPreferences.defaultBentoTiles()) }
                    onShowMessage("Reset Bento tiles to default layout")
                }) {
                    Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Reset Default Layout")
                }
            }
        }

        items(tiles.size, key = { tiles[it].id.name }) { idx ->
            val tile = tiles[idx]
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = {
                            if (idx > 0) {
                                preferencesManager.update { p ->
                                    val list = p.bentoTiles.toMutableList()
                                    val moved = list.removeAt(idx)
                                    list.add(idx - 1, moved)
                                    p.copy(bentoTiles = list)
                                }
                            } else if (idx < tiles.lastIndex) {
                                preferencesManager.update { p ->
                                    val list = p.bentoTiles.toMutableList()
                                    val moved = list.removeAt(idx)
                                    list.add(idx + 1, moved)
                                    p.copy(bentoTiles = list)
                                }
                            }
                        },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            Icons.Filled.DragHandle,
                            contentDescription = "Reorder tile",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            tile.id.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                        Text(
                            if (tile.wide) "Wide 2×1" else "Compact 1×1",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    SingleChoiceSegmentedButtonRow {
                        SegmentedButton(
                            selected = !tile.wide,
                            onClick = {
                                preferencesManager.update { p ->
                                    p.copy(bentoTiles = p.bentoTiles.map { if (it.id == tile.id) it.copy(wide = false) else it })
                                }
                            },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            icon = {}
                        ) { Text("1×1", style = MaterialTheme.typography.labelSmall) }
                        SegmentedButton(
                            selected = tile.wide,
                            onClick = {
                                preferencesManager.update { p ->
                                    p.copy(bentoTiles = p.bentoTiles.map { if (it.id == tile.id) it.copy(wide = true) else it })
                                }
                            },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            icon = {}
                        ) { Text("2×1", style = MaterialTheme.typography.labelSmall) }
                    }

                    Switch(
                        checked = tile.visible,
                        onCheckedChange = { show ->
                            preferencesManager.update { p ->
                                p.copy(bentoTiles = p.bentoTiles.map { if (it.id == tile.id) it.copy(visible = show) else it })
                            }
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RgbColorEditor(
    title: String,
    rgb: RgbColor,
    onRgbChange: (RgbColor) -> Unit
) {
    var hexDraft by remember(rgb) { mutableStateOf(rgb.toHexString()) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(Color(rgb.toArgbInt()))
                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
            )
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PresetRgbSwatches.forEach { (_, swatch) ->
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color(swatch.toArgbInt()))
                        .border(
                            width = if (swatch == rgb) 2.5.dp else 1.dp,
                            color = if (swatch == rgb) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                            shape = CircleShape
                        )
                        .clickable { onRgbChange(swatch) }
                )
            }
        }

        OutlinedTextField(
            value = hexDraft,
            onValueChange = { input ->
                hexDraft = input.uppercase().take(7)
                RgbColor.parseHexOrNull(hexDraft)?.let(onRgbChange)
            },
            label = { Text("Hex Color (#RRGGBB)") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        RgbChannelSlider("R", rgb.r, Color(0xFFE53935)) { onRgbChange(rgb.copy(r = it)) }
        RgbChannelSlider("G", rgb.g, Color(0xFF43A047)) { onRgbChange(rgb.copy(g = it)) }
        RgbChannelSlider("B", rgb.b, Color(0xFF1E88E5)) { onRgbChange(rgb.copy(b = it)) }
    }
}

@Composable
private fun RgbChannelSlider(channel: String, value: Int, accent: Color, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            "$channel: ${value.toString().padStart(3, ' ')}",
            fontFamily = FontFamily.Monospace,
            style = MaterialTheme.typography.labelMedium,
            color = accent,
            modifier = Modifier.width(56.dp)
        )
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.toInt().coerceIn(0, 255)) },
            valueRange = 0f..255f,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun PaletteChip(label: String, bg: Color, fg: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = fg, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
    }
}

// =================================================================================================
// SECURITY & LOCK (Biometric, Duress Decoy PIN, FLAG_SECURE, USB Intrusion Alert, Panic Wipe)
// =================================================================================================

@Composable
fun SecurityLockScreen(
    preferencesManager: PreferencesManager,
    preferences: AppPreferences,
    onTestBiometricUnlock: () -> Unit,
    onPanicWiped: () -> Unit,
    onJumpToBackup: () -> Unit = {},
    onJumpToBugReport: () -> Unit = {},
    onOpenAppearance: () -> Unit = {},
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val canAuth = remember(context) {
        val bm = BiometricManager.from(context)
        bm.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        ) == BiometricManager.BIOMETRIC_SUCCESS
    }

    val snapshots by CommandSnapshotStore.snapshots.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { CommandSnapshotStore.load(context) }

    var panicStep by remember { mutableStateOf(0) }
    var wipeConfirmText by remember { mutableStateOf("") }
    var duressPinInput by rememberSaveable { mutableStateOf("") }
    var showRollbackDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showLicenseDialog by remember { mutableStateOf(false) }
    var techDetailsExpanded by rememberSaveable(preferences.expandTechnicalProofsDefault) {
        mutableStateOf(preferences.expandTechnicalProofsDefault)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Flat Pixel Pill-and-Circle Quick Sections: Protection, Appearance, Support & About
        item(key = "sec_flat_protection") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                PixelSectionHeader(
                    title = "Protection",
                    pillText = if (preferences.biometricLockEnabled) "Locked" else "Local Only",
                    pillColor = PixelEmerald
                )
                PixelFlatToolRow(
                    title = "Clipboard Privacy Guard",
                    subtitle = if (preferences.clipboardPrivacyGuardEnabled) "Auto-strip URLs active · Tap to wipe" else "Strip copied URL trackers & wipe fast",
                    icon = Icons.Filled.ContentPasteOff,
                    badgeColor = PixelTeal,
                    trailingBadge = if (preferences.clipboardPrivacyGuardEnabled) "ON" else "OFF",
                    onClick = {
                        val next = !preferences.clipboardPrivacyGuardEnabled
                        preferencesManager.update { it.copy(clipboardPrivacyGuardEnabled = next) }
                        cleanOrWipeClipboard(context, onShowMessage)
                    }
                )
                PixelFlatToolRow(
                    title = "Encrypted Local Vault Backup",
                    subtitle = "Password-protected .amtbackup export & restore",
                    icon = Icons.Filled.Backup,
                    badgeColor = PixelBlue,
                    onClick = onJumpToBackup
                )

                PixelSectionHeader(title = "Appearance")
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Surface Theme", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        val modes = listOf(
                            SurfaceMode.LIGHT to "Light",
                            SurfaceMode.DARK to "Dark",
                            SurfaceMode.OLED_BLACK to "OLED Black"
                        )
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            modes.forEachIndexed { index, (mode, label) ->
                                SegmentedButton(
                                    selected = preferences.surfaceMode == mode,
                                    onClick = { preferencesManager.update { it.copy(surfaceMode = mode) } },
                                    shape = SegmentedButtonDefaults.itemShape(index, modes.size),
                                    icon = {}
                                ) { Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                            }
                        }
                    }
                }
                PixelFlatToolRow(
                    title = "Custom RGB & App Icons",
                    subtitle = "Accent colors, gradients & stealth icons",
                    icon = Icons.Filled.Palette,
                    badgeColor = PixelPurple,
                    onClick = onOpenAppearance
                )
                PixelFlatToolRow(
                    title = "Language",
                    subtitle = preferences.appLanguageTag.ifBlank { "System default" },
                    icon = Icons.Filled.Language,
                    badgeColor = PixelIndigo,
                    onClick = { showLanguageDialog = true }
                )

                PixelSectionHeader(title = "Support & About")
                PixelFlatToolRow(
                    title = "Bug Report & Logs",
                    subtitle = "Live logcat, Flight Recorder & support email",
                    icon = Icons.Filled.BugReport,
                    badgeColor = PixelOrange,
                    onClick = onJumpToBugReport
                )
                PixelFlatToolRow(
                    title = "Rollback / Command History",
                    subtitle = if (snapshots.isEmpty()) "No ADB tweaks recorded yet" else "${snapshots.size} saved prior values ready to revert",
                    icon = Icons.Filled.History,
                    badgeColor = PixelAmber,
                    trailingBadge = if (snapshots.isNotEmpty()) "${snapshots.size}" else null,
                    onClick = { showRollbackDialog = true }
                )
                PixelFlatToolRow(
                    title = "Version (v${BuildConfig.VERSION_NAME}) & Licenses",
                    subtitle = "GNU GPLv3 · ${BuildConfig.DISTRIBUTION_CHANNEL}",
                    icon = Icons.Filled.Info,
                    badgeColor = PixelEmerald,
                    onClick = { showLicenseDialog = true }
                )
            }
        }
        item {
            HeroWorkbenchCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Zero-Cloud Privacy Hardening", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                Text(
                    "All network permissions are stripped from this app. Cloud backups are disabled, and your vaults, receipts, and backups stay encrypted locally on this device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                TextButton(
                    onClick = { techDetailsExpanded = !techDetailsExpanded },
                    contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = if (techDetailsExpanded) "Hide Technical Details ▴" else "Technical & Manifest Details ▾",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                androidx.compose.animation.AnimatedVisibility(visible = techDetailsExpanded) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = "Loopback-Only Socket Policy: INTERNET scoped strictly to 127.0.0.1 Local Wireless ADB; usesCleartextTraffic=\"false\", ACCESS_NETWORK_STATE removed, zero remote endpoints",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "System Backup Block: android:allowBackup=\"false\" & android:fullBackupContent=\"false\"",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Vault & DB Sandbox: Private app filesDir + local Room SQLite (AMT_VAULT_DB)",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Backup Cryptography: AES-256-GCM with PBKDF2WithHmacSHA256 (.amtbackup)",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "Expand Technical Proofs by Default",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = preferences.expandTechnicalProofsDefault,
                        onCheckedChange = { expand ->
                            preferencesManager.update { it.copy(expandTechnicalProofsDefault = expand) }
                            techDetailsExpanded = expand
                        }
                    )
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Interface Theme Mode", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Switch instantly between Pure OLED Stealth, Material You Dynamic, and Graphene Monochrome.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        ThemePreset.entries.forEachIndexed { idx, preset ->
                            val shortName = when (preset) {
                                ThemePreset.PURE_OLED_STEALTH -> "OLED Stealth"
                                ThemePreset.MATERIAL_YOU_DYNAMIC -> "Material You"
                                ThemePreset.GRAPHENE_MONOCHROME -> "Graphene"
                            }
                            SegmentedButton(
                                selected = preferences.themePreset == preset,
                                onClick = {
                                    preferencesManager.update { p ->
                                        when (preset) {
                                            ThemePreset.PURE_OLED_STEALTH -> p.copy(
                                                themePreset = preset,
                                                surfaceMode = SurfaceMode.OLED_BLACK
                                            )
                                            ThemePreset.MATERIAL_YOU_DYNAMIC -> p.copy(
                                                themePreset = preset,
                                                accentSource = AccentSource.WALLPAPER_DYNAMIC
                                            )
                                            ThemePreset.GRAPHENE_MONOCHROME -> p.copy(
                                                themePreset = preset,
                                                surfaceMode = SurfaceMode.OLED_BLACK
                                            )
                                        }
                                    }
                                },
                                shape = SegmentedButtonDefaults.itemShape(idx, ThemePreset.entries.size),
                                icon = {}
                            ) {
                                Text(shortName, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                        }
                    }

                    HorizontalDivider()
                    Text("Command Center Layout Presets", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Instantly arrange Command Center Bento tiles to match your workflow.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        CommandCenterPreset.entries.chunked(2).forEach { pair ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                pair.forEach { preset ->
                                    FilledTonalButton(
                                        onClick = {
                                            preferencesManager.applyCommandCenterPreset(preset)
                                            onShowMessage("Applied '${preset.label}' Command Center layout")
                                        },
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Text(preset.label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Biometric / Device PIN Lock", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                if (canAuth) "Require BiometricPrompt or device PIN on launch & resume."
                                else "Configure a device screen lock in Android Settings to enable.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = preferences.biometricLockEnabled,
                            enabled = canAuth || preferences.biometricLockEnabled,
                            onCheckedChange = { enabled ->
                                preferencesManager.update { it.copy(biometricLockEnabled = enabled) }
                                onShowMessage(if (enabled) "App Lock enabled" else "App Lock disabled")
                            }
                        )
                    }

                    if (preferences.biometricLockEnabled) {
                        HorizontalDivider()
                        Text("Lock Timeout After Backgrounding", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LockTimeout.entries.forEach { timeout ->
                                FilterChip(
                                    selected = preferences.lockTimeout == timeout,
                                    onClick = { preferencesManager.update { it.copy(lockTimeout = timeout) } },
                                    label = { Text(timeout.label) }
                                )
                            }
                        }
                        FilledTonalButton(onClick = onTestBiometricUnlock, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Filled.Fingerprint, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Test Lock Screen Now")
                        }
                    }

                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Duress Decoy PIN Mode", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text("Entering this PIN on the lock screen opens a clean decoy session without revealing private vaults.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = preferences.duressPinEnabled,
                            onCheckedChange = { enabled ->
                                if (!enabled) {
                                    preferencesManager.update { it.copy(duressPinEnabled = false, duressPinHash = "") }
                                } else {
                                    preferencesManager.update { it.copy(duressPinEnabled = true) }
                                }
                            }
                        )
                    }
                    if (preferences.duressPinEnabled) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = duressPinInput,
                                onValueChange = { duressPinInput = it.filter { c -> c.isDigit() }.take(8) },
                                label = { Text(if (preferences.duressPinHash.isNotEmpty()) "Update Duress PIN (4–8 digits)" else "Set Duress PIN (4–8 digits)") },
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                            FilledTonalButton(
                                enabled = duressPinInput.length >= 4,
                                onClick = {
                                    val hash = AppPreferences.hashPin(duressPinInput)
                                    preferencesManager.update { it.copy(duressPinHash = hash, duressPinEnabled = true) }
                                    duressPinInput = ""
                                    onShowMessage("Saved Duress Decoy PIN")
                                }
                            ) { Text("Save") }
                        }
                    }

                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Allow Screenshots", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                "Default ON across all builds. Lock screens and unmasked keybox/passphrase dialogs always remain protected.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = preferences.allowScreenshots,
                            onCheckedChange = { allow ->
                                preferencesManager.update { it.copy(allowScreenshots = allow, flagSecureEnabled = !allow) }
                            }
                        )
                    }

                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Engineer Mode Density", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                if (preferences.engineerMode) "Engineer Mode ON: exposes sysfs paths, SELinux contexts & UID tags directly on cards."
                                else "Clean Mode ON: spacious OLED cards with plain-English labels (technical paths tucked in info drawers).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = preferences.engineerMode,
                            onCheckedChange = { eng ->
                                preferencesManager.update { it.copy(engineerMode = eng) }
                                onShowMessage(if (eng) "Switched to Engineer Mode" else "Switched to Clean Mode")
                            }
                        )
                    }

                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Showcase / Demo Mode", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                "Masks real device serials, Android IDs, local IPs, and MAC addresses with placeholder telemetry for screenshots & recordings.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = preferences.showcaseDemoMode,
                            onCheckedChange = { demo ->
                                preferencesManager.update { it.copy(showcaseDemoMode = demo) }
                                onShowMessage(if (demo) "Showcase / Demo Mode enabled" else "Showcase / Demo Mode disabled")
                            }
                        )
                    }

                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("USB Intrusion Alert", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text("Triggers a local alert if a USB data cable or OTG device attaches while active.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = preferences.usbIntrusionAlertEnabled,
                            onCheckedChange = { enabled -> preferencesManager.update { it.copy(usbIntrusionAlertEnabled = enabled) } }
                        )
                    }

                    HorizontalDivider()
                    val signing = remember(context) { SigningIntegrity.inspect(context) }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("App Signing Self-Integrity", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            StatusPill(
                                text = if (signing.isReleaseSigned) "Release Signed" else "Debug Signed",
                                color = if (signing.isReleaseSigned) {
                                    com.droidjunkie.multitool.ui.theme.BadgeVerified
                                } else {
                                    BadgeHardened
                                }
                            )
                        }
                        Text(
                            text = "${signing.versionLabel} • ${signing.channel}\nSHA-256:\n${signing.sha256Formatted}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!com.droidjunkie.multitool.BuildConfig.IS_PLAY_BUILD &&
                            com.droidjunkie.multitool.BuildConfig.SUPPORT_URL.isNotBlank()
                        ) {
                            Spacer(Modifier.height(4.dp))
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(
                                            android.content.Intent(
                                                android.content.Intent.ACTION_VIEW,
                                                android.net.Uri.parse(com.droidjunkie.multitool.BuildConfig.SUPPORT_URL)
                                            ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                        )
                                    }.onFailure {
                                        onShowMessage("Open ${com.droidjunkie.multitool.BuildConfig.SUPPORT_URL}")
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Support DroidJunkie Development (FOSS)")
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Text("Panic Wipe", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer)
                    }
                    Text(
                        "Permanently destroys every Room database table and wipes every private subfolder inside filesDir.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Button(
                        onClick = { panicStep = 1 },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.DeleteForever, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Initiate Panic Wipe")
                    }
                }
            }
        }
    }

    if (showRollbackDialog) {
        AlertDialog(
            onDismissRequest = { showRollbackDialog = false },
            title = { Text("Rollback / Command History (${snapshots.size})", fontWeight = FontWeight.Bold) },
            text = {
                if (snapshots.isEmpty()) {
                    Text(
                        "ColdShell automatically records the exact previous value before running ADB settings, AppOps, or DeviceConfig tweaks so you can revert any change in one tap.",
                        style = MaterialTheme.typography.bodySmall
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        snapshots.values.sortedByDescending { it.capturedAtMs }.forEach { entry ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(entry.targetKeyOrOp, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            "Prior: ${entry.priorValue} (${entry.namespaceOrPackage})",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = FontFamily.Monospace,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    TextButton(
                                        onClick = {
                                            scope.launch {
                                                val res = CommandSnapshotStore.revertSnapshotKey(context, entry.snapshotKey)
                                                onShowMessage(if (res.success) "Reverted ${entry.targetKeyOrOp}" else res.output)
                                            }
                                        }
                                    ) { Text("Revert") }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showRollbackDialog = false }) { Text("Close") }
            }
        )
    }

    if (showLanguageDialog) {
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            title = { Text("App Language", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    LocaleHelper.supportedLanguages.forEach { lang ->
                        val selected = preferences.appLanguageTag == lang.tag
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    preferencesManager.update { it.copy(appLanguageTag = lang.tag) }
                                    LocaleHelper.applyLanguageTag(lang.tag)
                                    showLanguageDialog = false
                                    onShowMessage("Language set to ${lang.nativeLabel}")
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(lang.nativeLabel, style = MaterialTheme.typography.bodyMedium)
                            if (selected) Text("Active", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showLanguageDialog = false }) { Text("Close") } }
        )
    }

    if (showLicenseDialog) {
        AlertDialog(
            onDismissRequest = { showLicenseDialog = false },
            title = { Text("ColdShell v${BuildConfig.VERSION_NAME}", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "ColdShell v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})\n" +
                        "Channel: ${BuildConfig.DISTRIBUTION_CHANNEL}\n" +
                        "Author: DroidJunkie\n" +
                        "License: GNU General Public License v3.0 (GPLv3)\n" +
                        "Support: ${CrashLogger.SUPPORT_EMAIL}\n\n" +
                        "Open-source, zero-cloud privacy & system utility. All data stays strictly on your device.",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = { TextButton(onClick = { showLicenseDialog = false }) { Text("Close") } }
        )
    }

    if (panicStep == 1) {
        AlertDialog(
            onDismissRequest = { panicStep = 0 },
            title = { Text("Confirm Panic Wipe (1 of 2)") },
            text = { Text("This will irrecoverably delete all local databases and all private files. Continue?") },
            confirmButton = {
                Button(
                    onClick = { wipeConfirmText = ""; panicStep = 2 },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Proceed") }
            },
            dismissButton = { TextButton(onClick = { panicStep = 0 }) { Text("Cancel") } }
        )
    }

    if (panicStep == 2) {
        AlertDialog(
            onDismissRequest = { panicStep = 0 },
            title = { Text("Final Confirmation (2 of 2)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Type WIPE in all caps to permanently erase all local data.")
                    OutlinedTextField(value = wipeConfirmText, onValueChange = { wipeConfirmText = it }, label = { Text("Type WIPE") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    enabled = wipeConfirmText.trim() == "WIPE",
                    onClick = {
                        panicStep = 0
                        scope.launch {
                            StorageManager.panicWipeAll(context)
                            onPanicWiped()
                            onShowMessage("Panic Wipe completed")
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("ERASE EVERYTHING") }
            },
            dismissButton = { TextButton(onClick = { panicStep = 0 }) { Text("Cancel") } }
        )
    }
}

// =================================================================================================
// LOCAL AUTOMATION TAB
// =================================================================================================

@Composable
private fun LocalAutomationTab(
    preferencesManager: PreferencesManager,
    preferences: AppPreferences,
    onShowMessage: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LocalRuleAutomationCard(onShowMessage = onShowMessage)
        }
        item {
            HeroWorkbenchCard {
                Text("100% Local Automation Rules", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "All automation runs strictly on-device via WorkManager and local lifecycle hooks.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AutomationRow(
                        title = "Auto-Copy Sanitized Links",
                        subtitle = "Immediately copy cleaned URLs to clipboard after stripping trackers.",
                        checked = preferences.autoCopySanitized
                    ) { v -> preferencesManager.update { it.copy(autoCopySanitized = v) } }
                    HorizontalDivider()
                    AutomationRow(
                        title = "Auto-Scrub Shared Images",
                        subtitle = "Automatically inspect & prepare shared photos for private vault scrubbing.",
                        checked = preferences.autoScrubSharedImages
                    ) { v -> preferencesManager.update { it.copy(autoScrubSharedImages = v) } }
                    HorizontalDivider()
                    AutomationRow(
                        title = "Auto-Trim Heap on Low RAM",
                        subtitle = "Trigger lightweight heap GC when system memory pressure is detected.",
                        checked = preferences.autoTrimOnLowRam
                    ) { v -> preferencesManager.update { it.copy(autoTrimOnLowRam = v) } }
                    HorizontalDivider()
                    AutomationRow(
                        title = "Battery & Thermal Guard Chime",
                        subtitle = "Chime/vibrate locally at ${preferences.batteryChargeThresholdPct}% charge or ${String.format(Locale.US, "%.0f°C", preferences.thermalThresholdC)}.",
                        checked = preferences.batteryGuardEnabled
                    ) { v -> preferencesManager.update { it.copy(batteryGuardEnabled = v) } }
                    HorizontalDivider()
                    AutomationRow(
                        title = "Auto-Scrub Screenshots Watch",
                        subtitle = "Flag new un-scrubbed screenshots in the Home Smart Action Strip.",
                        checked = preferences.autoScrubScreenshots
                    ) { v -> preferencesManager.update { it.copy(autoScrubScreenshots = v) } }
                    HorizontalDivider()
                    AutomationRow(
                        title = "Bluetooth Car-Mode Auto-Profile",
                        subtitle = "Optimize Pocket Utilities & GPS compass readout when car Bluetooth connects.",
                        checked = preferences.carModeBluetoothAuto
                    ) { v -> preferencesManager.update { it.copy(carModeBluetoothAuto = v) } }
                    HorizontalDivider()
                    AutomationRow(
                        title = "AC Bench Auto-Profile",
                        subtitle = "Enable high-frequency battery/thermal curve logging while plugged into AC.",
                        checked = preferences.acBenchAutoProfile
                    ) { v -> preferencesManager.update { it.copy(acBenchAutoProfile = v) } }
                    HorizontalDivider()
                    AutomationRow(
                        title = "Smart Clipboard Action Chip",
                        subtitle = "Detect URLs, OTPs, and macros locally when opening CleanLink or Catcher.",
                        checked = preferences.smartClipboardChipEnabled
                    ) { v -> preferencesManager.update { it.copy(smartClipboardChipEnabled = v) } }
                    HorizontalDivider()
                    AutomationRow(
                        title = "Apply Root Tunables on Boot (60s Delay)",
                        subtitle = "Applies saved CPU/I/O/sysctl tunables 60 seconds after BOOT_COMPLETED.",
                        checked = preferences.rootApplyOnBoot
                    ) { v -> preferencesManager.update { it.copy(rootApplyOnBoot = v) } }
                }
            }
        }
    }
}

@Composable
private fun AutomationRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

// =================================================================================================
// STORAGE & RETENTION
// =================================================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StorageRetentionScreen(
    preferencesManager: PreferencesManager,
    preferences: AppPreferences,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var snapshot by remember { mutableStateOf<StorageSnapshot?>(null) }

    fun refresh() {
        scope.launch { snapshot = StorageManager.inspectStorage(context) }
    }

    LaunchedEffect(Unit) { refresh() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            HeroWorkbenchCard {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("Private Local Storage Footprint", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            snapshot?.let { StorageManager.formatBytes(it.totalBytes) } ?: "Calculating...",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = { refresh() }) { Icon(Icons.Filled.Refresh, contentDescription = "Refresh") }
                }
                FilledTonalButton(
                    onClick = {
                        scope.launch {
                            val removed = StorageManager.runRetentionPurge(context)
                            refresh()
                            onShowMessage("Retention sweep purged $removed expired item(s)")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.CleaningServices, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Run Retention Auto-Purge Now")
                }
            }
        }

        snapshot?.let { snap ->
            items(snap.buckets, key = { it.id }) { bucket ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(bucket.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(bucket.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${StorageManager.formatBytes(bucket.bytes)} • ${bucket.fileCount} item(s)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        if (bucket.canPurgeFiles && bucket.fileCount > 0) {
                            OutlinedButton(onClick = {
                                scope.launch {
                                    val count = StorageManager.purgeFolder(context, bucket.id)
                                    refresh()
                                    onShowMessage("Purged $count file(s)")
                                }
                            }) { Text("Purge") }
                        }
                    }
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Per-Module Auto-Purge Retention (WorkManager)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    AppPreferences.retentionModules.forEach { (moduleId, label) ->
                        val current = preferences.retentionRules[moduleId] ?: RetentionPeriod.NEVER
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                RetentionPeriod.entries.forEach { period ->
                                    FilterChip(
                                        selected = current == period,
                                        onClick = { preferencesManager.update { it.copy(retentionRules = it.retentionRules + (moduleId to period)) } },
                                        label = { Text(period.label) }
                                    )
                                }
                            }
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

// =================================================================================================
// ENCRYPTED BACKUP (.djvault)
// =================================================================================================

@Composable
fun EncryptedBackupScreen(onShowMessage: (String) -> Unit) {
    ProtectSensitiveContent(active = true)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var passphrase by rememberSaveable { mutableStateOf("") }
    var selection by remember { mutableStateOf(VaultSelection()) }
    var restoreMode by rememberSaveable { mutableStateOf(VaultRestoreMode.MERGE) }
    var isBusy by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf<String?>(null) }

    // Portable full .amtbackup state
    var amtPassphrase by rememberSaveable { mutableStateOf("") }
    var amtBusy by remember { mutableStateOf(false) }
    var amtStatus by remember { mutableStateOf<String?>(null) }
    var amtError by remember { mutableStateOf<String?>(null) }
    var pendingReloadSummary by remember { mutableStateOf<AmtRestoreSummary?>(null) }

    val amtExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                amtBusy = true
                amtError = null
                runCatching { AmtBackupManager.exportAmtBackup(context, uri, amtPassphrase) }
                    .onSuccess { sum ->
                        amtStatus = "Exported ${sum.fileCount} files (${StorageManager.formatBytes(sum.encryptedBytes)}) into AES-256-GCM .amtbackup"
                        onShowMessage("Encrypted .amtbackup exported")
                    }
                    .onFailure { err ->
                        amtError = err.message ?: "Backup export failed"
                        onShowMessage("Export failed: ${amtError}")
                    }
                amtBusy = false
            }
        }
    }

    val amtImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                amtBusy = true
                amtError = null
                runCatching { AmtBackupManager.importAmtBackup(context, uri, amtPassphrase) }
                    .onSuccess { summary ->
                        amtStatus = "Restored ${summary.restoredFiles} files (DB=${summary.databaseRestored}, Prefs=${summary.preferencesRestored})"
                        pendingReloadSummary = summary
                    }
                    .onFailure { err ->
                        amtError = err.message ?: "Incorrect passphrase or corrupted archive"
                        onShowMessage(amtError!!)
                    }
                amtBusy = false
            }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isBusy = true
                runCatching { VaultBackupManager.exportEncryptedVault(context, uri, passphrase, selection) }
                    .onSuccess { sum ->
                        statusText = "Exported .djvault: ${sum.receiptsCount} receipts, ${sum.linksCount} links, ${sum.notificationsCount} alerts, ${sum.wifiCount} Wi-Fi, ${sum.totpCount} 2FA, ${sum.waypointsCount} waypoints, ${sum.voiceMemosCount} voice memos, ${sum.rootSnippetsCount} snippets."
                        onShowMessage("Encrypted .djvault backup saved")
                    }
                    .onFailure {
                        statusText = "Export failed: ${it.message}"
                        onShowMessage("Export failed: ${it.message}")
                    }
                isBusy = false
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isBusy = true
                runCatching { VaultBackupManager.restoreEncryptedVault(context, uri, passphrase, selection, restoreMode) }
                    .onSuccess { sum ->
                        statusText = "Restored (${restoreMode.label}): ${sum.receiptsCount} receipts, ${sum.linksCount} links, ${sum.notificationsCount} alerts, ${sum.wifiCount} Wi-Fi, ${sum.totpCount} 2FA, ${sum.waypointsCount} waypoints, ${sum.voiceMemosCount} voice memos, ${sum.rootSnippetsCount} snippets."
                        onShowMessage("Vault restored successfully")
                    }
                    .onFailure {
                        statusText = "Restore failed: ${it.message}"
                        onShowMessage("Restore failed: ${it.message}")
                    }
                isBusy = false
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
                Text("Backup & Restore (.amtbackup)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                InlineFeatureGuideNote(
                    "Bundles your Room SQLite vault, DataStore settings, and private media attachments into one AES-256-GCM encrypted .amtbackup file with PBKDF2 key derivation."
                )
                OutlinedTextField(
                    value = amtPassphrase,
                    onValueChange = { amtPassphrase = it; amtError = null },
                    label = { Text("Archive Passphrase (min 6 chars)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    isError = amtError != null,
                    supportingText = amtError?.let { err -> { Text(err) } },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        enabled = amtPassphrase.length >= 6 && !amtBusy,
                        onClick = {
                            val stamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
                            amtExportLauncher.launch("android_multi_tool_$stamp.amtbackup")
                        },
                        shape = CircleShape,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export .amtbackup", maxLines = 1)
                    }
                    FilledTonalButton(
                        enabled = amtPassphrase.length >= 6 && !amtBusy,
                        onClick = { amtImportLauncher.launch(arrayOf("*/*")) },
                        shape = CircleShape,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Import .amtbackup", maxLines = 1)
                    }
                }
                if (amtBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp))
                }
                amtStatus?.let { msg ->
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        item {
            HeroWorkbenchCard {
                Text("Selective Vault Backup (.djvault)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "Encrypts selected Room tables + Voice Vault memos with PBKDF2WithHmacSHA256 + AES-256-GCM via Storage Access Framework.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    label = { Text("Vault Passphrase (min 6 chars)") },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Selective Modules", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    VaultModuleCheckbox("Receipts Vault", selection.receipts) { selection = selection.copy(receipts = it) }
                    VaultModuleCheckbox("Sanitized Links", selection.links) { selection = selection.copy(links = it) }
                    VaultModuleCheckbox("QR History", selection.qrHistory) { selection = selection.copy(qrHistory = it) }
                    VaultModuleCheckbox("Notification Logs", selection.notifications) { selection = selection.copy(notifications = it) }
                    VaultModuleCheckbox("Clipboard Snaps", selection.clipboard) { selection = selection.copy(clipboard = it) }
                    VaultModuleCheckbox("Wi-Fi Credentials Vault", selection.wifiCredentials) { selection = selection.copy(wifiCredentials = it) }
                    VaultModuleCheckbox("2FA TOTP Authenticator Vault", selection.totpAccounts) { selection = selection.copy(totpAccounts = it) }
                    VaultModuleCheckbox("Maintenance Intervals", selection.intervals) { selection = selection.copy(intervals = it) }
                    VaultModuleCheckbox("Offline Ledger", selection.ledger) { selection = selection.copy(ledger = it) }
                    VaultModuleCheckbox("GPS Waypoints", selection.waypoints) { selection = selection.copy(waypoints = it) }
                    VaultModuleCheckbox("Voice Vault Memos (.m4a)", selection.voiceMemos) { selection = selection.copy(voiceMemos = it) }
                    VaultModuleCheckbox("Root Shell Snippets", selection.rootSnippets) { selection = selection.copy(rootSnippets = it) }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    Text("Restore Strategy", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        VaultRestoreMode.entries.forEach { m ->
                            FilterChip(selected = restoreMode == m, onClick = { restoreMode = m }, label = { Text(m.label) })
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            enabled = passphrase.length >= 6 && !isBusy,
                            onClick = {
                                val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                                exportLauncher.launch("android_multi_tool_$stamp.djvault")
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Backup, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Export")
                        }
                        FilledTonalButton(
                            enabled = passphrase.length >= 6 && !isBusy,
                            onClick = { importLauncher.launch(arrayOf("*/*")) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Restore, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Restore")
                        }
                    }
                }
            }
        }

        if (isBusy) {
            item { Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
        }

        statusText?.let { msg ->
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer), modifier = Modifier.fillMaxWidth()) {
                    Text(msg, modifier = Modifier.padding(14.dp), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }

    pendingReloadSummary?.let { sum ->
        AlertDialog(
            onDismissRequest = { pendingReloadSummary = null },
            title = { Text("Backup Restored") },
            text = {
                Text(
                    "Successfully decrypted and restored ${sum.restoredFiles} vault file(s). Reload ColdShell now to apply the restored database and preferences cleanly."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingReloadSummary = null
                        (context as? android.app.Activity)?.recreate()
                        onShowMessage("Reloaded app state")
                    },
                    shape = CircleShape
                ) { Text("Reload Now") }
            },
            dismissButton = {
                TextButton(onClick = { pendingReloadSummary = null }) { Text("Later") }
            }
        )
    }
}

@Composable
private fun VaultModuleCheckbox(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().clickable { onCheckedChange(!checked) }, verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = checked, onCheckedChange = onCheckedChange)
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}

// =================================================================================================
// DIAGNOSTICS & LOGS (CrashLogger + Hardware & SoC Auto-Profiler Re-Scan)
// =================================================================================================

@Composable
fun DiagnosticsLogsScreen(
    preferencesManager: PreferencesManager,
    preferences: AppPreferences,
    hardwareProfile: DeviceHardwareProfile,
    onHardwareRescanned: (DeviceHardwareProfile) -> Unit,
    onLaunchEmailLog: (File) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var logFiles by remember { mutableStateOf<List<File>>(emptyList()) }
    var expandedPath by remember { mutableStateOf<String?>(null) }
    var expandedContent by remember { mutableStateOf("") }
    var logcatLines by remember { mutableStateOf<List<String>>(emptyList()) }
    var logcatLevel by remember { mutableStateOf("I") }
    var logcatQuery by remember { mutableStateOf("") }
    var logcatPulling by remember { mutableStateOf(false) }
    var logcatPaused by remember { mutableStateOf(false) }
    var logcatSource by remember { mutableStateOf("App-only") }
    var logcatUpdatedAt by remember { mutableStateOf("—") }
    val logcatScrollState = rememberScrollState()

    fun refreshLogs() {
        scope.launch {
            logFiles = withContext(Dispatchers.IO) { CrashLogger.listLogs(context) }
            if (logcatPaused) return@launch
            logcatPulling = true
            val backend = UnifiedShellRouter.probe(context).activeBackend
            val pulled: Pair<List<String>, String> = withContext(Dispatchers.IO) {
                if (backend == ShellBackend.ROOT || backend == ShellBackend.LOCAL_ADB) {
                    val res = UnifiedShellRouter.execute(context, "logcat -d -t 200 *:$logcatLevel")
                    if (res.success && res.output.isNotBlank()) {
                        val q = logcatQuery.trim()
                        val filtered = res.output.lines()
                            .filter { it.isNotBlank() && (q.isEmpty() || it.contains(q, ignoreCase = true)) }
                            .takeLast(200)
                        val src = if (res.backendUsed == ShellBackend.ROOT) "Root" else "ADB"
                        filtered to src
                    } else {
                        LogcatReader.readRecentLogs(maxLines = 200, minLevel = logcatLevel, filterText = logcatQuery) to "App-only"
                    }
                } else {
                    LogcatReader.readRecentLogs(maxLines = 200, minLevel = logcatLevel, filterText = logcatQuery) to "App-only"
                }
            }
            logcatLines = pulled.first.takeLast(200)
            logcatSource = pulled.second
            logcatUpdatedAt = java.text.SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
            logcatPulling = false
        }
    }

    LaunchedEffect(logcatLines.size, logcatPaused) {
        if (!logcatPaused && logcatLines.isNotEmpty()) {
            logcatScrollState.scrollTo(logcatScrollState.maxValue)
        }
    }

    LaunchedEffect(logcatLevel) { refreshLogs() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            HeroWorkbenchCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Tester Mode & Diagnostic Bundle", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Surfaces a discreet build badge and packages SoC profile + sanitized logs for supportdroidjunkie@gmail.com.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = preferences.testerModeEnabled,
                        onCheckedChange = { enabled ->
                            preferencesManager.update { it.copy(testerModeEnabled = enabled) }
                            onShowMessage(if (enabled) "Tester Mode enabled (build badge visible)" else "Tester Mode disabled")
                        }
                    )
                }
                if (preferences.testerModeEnabled) {
                    StatusPill("TESTER • v${BuildConfig.VERSION_NAME}", BadgeHardened, pulsing = true)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = {
                            scope.launch {
                                val bundle = TesterModePackager.createDiagnosticZipBundle(context, hardwareProfile)
                                onShowMessage("Saved ${bundle.zipFile.name} (${bundle.includedLogCount} logs)")
                                refreshLogs()
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Export .zip Bundle") }
                    OutlinedButton(
                        onClick = {
                            val latest = logFiles.firstOrNull()?.let { runCatching { it.readText() }.getOrDefault("") }.orEmpty()
                            val intent = TesterModePackager.buildTesterEmailDraftIntent(hardwareProfile, latest)
                            runCatching { context.startActivity(intent) }
                                .onFailure { onShowMessage("No email app installed — export .zip instead.") }
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Email Draft") }
                }
            }
        }

        item {
            HeroWorkbenchCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.DeveloperBoard, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text("Hardware & SoC Profile (v${BuildConfig.VERSION_NAME})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(hardwareProfile.deviceDisplayName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                KeyValueRow("SoC Family", hardwareProfile.socFamily.displayName)
                KeyValueRow("SoC Model / Platform", hardwareProfile.socModelLabel)
                KeyValueRow("Max Display Refresh", "${hardwareProfile.maxRefreshRateHz.roundToInt()} Hz")
                KeyValueRow("CPU Policies", hardwareProfile.cpuPolicies.joinToString(", ").ifBlank { "Auto" })
                KeyValueRow("Primary Block Device", hardwareProfile.primaryBlockDevice)
                KeyValueRow("Boot Layout", "${hardwareProfile.activeBootPartitionName}${hardwareProfile.abSlotSuffix}")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = {
                            scope.launch {
                                val fresh = withContext(Dispatchers.IO) { DeviceProfileManager.scanAndCache(context) }
                                onHardwareRescanned(fresh)
                                onShowMessage("Re-scanned hardware: ${fresh.socFamily.displayName}")
                            }
                        },
                        shape = CircleShape,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Re-Scan")
                    }
                    Button(
                        onClick = {
                            scope.launch {
                                val report = withContext(Dispatchers.IO) {
                                    DeviceProfileManager.buildDiagnosticReport(context, hardwareProfile)
                                }
                                copyToClipboard(context, "ColdShell Diagnostics", report)
                                onShowMessage("Copied Hardware & SoC Diagnostic Report to clipboard")
                            }
                        },
                        shape = CircleShape,
                        modifier = Modifier.weight(1.35f)
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Copy Diagnostic Report", maxLines = 1)
                    }
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Live Filterable Logcat Viewer", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { logcatPaused = !logcatPaused },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = if (logcatPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                                    contentDescription = if (logcatPaused) "Resume auto-scroll" else "Pause auto-scroll",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    val text = "${CrashLogger.buildDeviceHeader()}\n\n${logcatLines.joinToString("\n")}"
                                    copyToClipboard(context, "ColdShell Logcat", text)
                                    onShowMessage("Copied ${logcatLines.size} logcat lines")
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = "Copy logcat", modifier = Modifier.size(17.dp))
                            }
                            IconButton(
                                onClick = {
                                    logcatLines = emptyList()
                                    onShowMessage("Cleared logcat view")
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Filled.DeleteSweep, contentDescription = "Clear logcat", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("V", "D", "I", "W", "E").forEach { lvl ->
                            FilterChip(
                                selected = logcatLevel == lvl,
                                onClick = { logcatLevel = lvl },
                                label = { Text(lvl) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = logcatQuery,
                            onValueChange = { logcatQuery = it },
                            label = { Text("Filter logcat") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(
                            enabled = !logcatPulling,
                            onClick = {
                                logcatPaused = false
                                refreshLogs()
                            }
                        ) {
                            if (logcatPulling) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text("Pull")
                            }
                        }
                    }
                    Text(
                        text = "Updated $logcatUpdatedAt · ${logcatLines.size} lines · $logcatSource" +
                            if (logcatPaused) " · Paused" else " · Auto-scroll",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                    ) {
                        Text(
                            text = logcatLines.takeLast(200).joinToString("\n").ifBlank { "No matching logcat lines." },
                            fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier
                                .padding(8.dp)
                                .verticalScroll(logcatScrollState)
                        )
                    }
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.BugReport, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Local Crash & Error Flight Recorder", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    }
                    Text(
                        "Captures crashes locally in filesDir/logs/ without telemetry or personal data. Send only when you tap Email Log (${CrashLogger.SUPPORT_EMAIL}).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                scope.launch {
                                    val file = withContext(Dispatchers.IO) { CrashLogger.generateTestLog(context) }
                                    refreshLogs()
                                    onShowMessage("Generated ${file.name}")
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Generate Test Log") }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    val count = withContext(Dispatchers.IO) { CrashLogger.clearLogs(context) }
                                    expandedPath = null
                                    expandedContent = ""
                                    refreshLogs()
                                    onShowMessage("Cleared $count log(s)")
                                }
                            },
                            enabled = logFiles.isNotEmpty()
                        ) { Text("Clear Logs") }
                    }
                }
            }
        }

        item { SectionHeader(title = "Saved Logs (${logFiles.size})") }

        if (logFiles.isEmpty()) {
            item { EmptyStateCard("No crash or error logs recorded. Everything is running cleanly.") }
        } else {
            items(logFiles, key = { it.absolutePath }) { file ->
                val isExpanded = expandedPath == file.absolutePath
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth().clickable {
                        if (isExpanded) {
                            expandedPath = null
                            expandedContent = ""
                        } else {
                            expandedPath = file.absolutePath
                            scope.launch {
                                expandedContent = withContext(Dispatchers.IO) {
                                    runCatching { file.readText() }.getOrDefault("Unable to read file")
                                }
                            }
                        }
                    }
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(file.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text("${StorageManager.formatBytes(file.length())} • ${formatTimestamp(file.lastModified())}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            FilledTonalButton(onClick = { onLaunchEmailLog(file) }) {
                                Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Email Log")
                            }
                        }
                        if (isExpanded && expandedContent.isNotEmpty()) {
                            HorizontalDivider()
                            Text(expandedContent.take(3000), fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}

// =================================================================================================
// DRAWER & START SCREEN TAB
// =================================================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomizeMenuScreen(
    preferencesManager: PreferencesManager,
    preferences: AppPreferences
) {
    val toggleableTools = remember { ToolDestination.entries.filter { it.canHide } }
    val startScreenChoices = remember(preferences.hiddenToolIds) {
        listOf(ToolDestination.HOME) + toggleableTools.filter { it.id !in preferences.hiddenToolIds }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            HeroWorkbenchCard {
                Text("Default Start Screen", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "Choose which screen opens on a normal app launch.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    startScreenChoices.forEach { dest ->
                        FilterChip(
                            selected = preferences.defaultStartDestinationId == dest.id,
                            onClick = { preferencesManager.update { it.copy(defaultStartDestinationId = dest.id) } },
                            label = { Text(dest.title) }
                        )
                    }
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Drawer Visibility Controls", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    OutlinedButton(
                        onClick = { preferencesManager.update { it.copy(hiddenToolIds = emptySet()) } },
                        enabled = preferences.hiddenToolIds.isNotEmpty()
                    ) { Text("Show All Tools") }
                }
            }
        }

        items(toggleableTools, key = { it.id }) { tool ->
            val visible = tool.id !in preferences.hiddenToolIds
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(tool.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(tool.group.title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = visible,
                        onCheckedChange = { show ->
                            preferencesManager.update { current ->
                                val nextHidden = if (show) current.hiddenToolIds - tool.id else current.hiddenToolIds + tool.id
                                val nextDefault = if (!show && current.defaultStartDestinationId == tool.id) {
                                    ToolDestination.HOME.id
                                } else {
                                    current.defaultStartDestinationId
                                }
                                current.copy(hiddenToolIds = nextHidden, defaultStartDestinationId = nextDefault)
                            }
                        }
                    )
                }
            }
        }
    }
}
