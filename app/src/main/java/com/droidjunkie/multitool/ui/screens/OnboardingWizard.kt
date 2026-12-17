package com.droidjunkie.multitool.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.droidjunkie.multitool.BuildConfig
import com.droidjunkie.multitool.R
import com.droidjunkie.multitool.core.DeviceHardwareProfile
import com.droidjunkie.multitool.core.LocaleHelper
import com.droidjunkie.multitool.data.AccentSource
import com.droidjunkie.multitool.data.AppPreferences
import com.droidjunkie.multitool.data.PreferencesManager
import com.droidjunkie.multitool.data.RgbColor
import com.droidjunkie.multitool.data.SurfaceMode
import java.util.Locale

@Composable
fun BrandSplashOverlay() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(32.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.splash_brand_hero),
                contentDescription = stringResource(R.string.brand_title),
                modifier = Modifier.size(180.dp)
            )
            Text(
                text = stringResource(R.string.brand_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                text = "${stringResource(R.string.brand_subtitle)}  •  v${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.labelLarge,
                color = Color(0xFF00E5A0)
            )
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                modifier = Modifier
                    .width(160.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = Color(0xFF00E5A0),
                trackColor = Color(0xFF1A252C)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FirstLaunchWelcomeWizard(
    preferencesManager: PreferencesManager,
    preferences: AppPreferences,
    hardwareProfile: DeviceHardwareProfile,
    onCompleted: () -> Unit
) {
    var showIntroCarousel by rememberSaveable { mutableStateOf(true) }
    var introCardIndex by rememberSaveable { mutableIntStateOf(0) }
    var step by rememberSaveable { mutableIntStateOf(0) }
    var showLanguageDialog by remember { mutableStateOf(false) }

    // Step 2 security setup states (screenshots allowed by default for beta testers)
    var enableBiometric by rememberSaveable { mutableStateOf(false) }
    var enableFlagSecure by rememberSaveable { mutableStateOf(false) }
    var customPin by rememberSaveable { mutableStateOf("") }
    var enableDuress by rememberSaveable { mutableStateOf(false) }
    var duressPin by rememberSaveable { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }

    val activeLanguage = remember(preferences.appLanguageTag) {
        LocaleHelper.resolveLanguage(preferences.appLanguageTag)
    }

    if (showIntroCarousel) {
        val cards = listOf(
            Triple(
                "Zero-Cloud Offline Sandbox",
                "INTERNET and network-tracking permissions are stripped at manifest level. Your receipts, 2FA seeds, scrubbed photos, and logs stay strictly on-device.",
                Icons.Filled.VerifiedUser
            ),
            Triple(
                "Hardware & Skin Auto-Calibration",
                "Detected ${hardwareProfile.deviceSkin.displayName} on ${hardwareProfile.socFamily.displayName}. OEM debloat profiles, LTPO ${hardwareProfile.maxRefreshRateHz.toInt()}Hz locking, and hardened fallbacks adapt automatically.",
                Icons.Filled.Memory
            ),
            Triple(
                "Single-Tap Root & Built-In Wireless ADB",
                "Run reversible debloat profiles with automatic before-value snapshots, 0.75x animations, 15s auto-revert DPI tuning, and 3-tier Safe / Caution / Critical warnings.",
                Icons.Filled.Security
            )
        )
        val (cardTitle, cardDesc, cardIcon) = cards[introCardIndex.coerceIn(0, cards.lastIndex)]
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(24.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ColdShell • v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    TextButton(onClick = { showIntroCarousel = false }) {
                        Text("Skip")
                    }
                }

                Card(
                    shape = RoundedCornerShape(26.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Icon(
                            imageVector = cardIcon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(56.dp)
                        )
                        Text(
                            text = cardTitle,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = cardDesc,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )

                        if (introCardIndex == cards.lastIndex) {
                            HorizontalDivider()
                            Text(
                                text = "Choose Your Mode",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            val isPower = preferences.userExperienceMode == "POWER"
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    onClick = {
                                        preferencesManager.update {
                                            it.copy(
                                                userExperienceMode = "EVERYDAY",
                                                pinnedFavoriteIds = listOf(
                                                    com.droidjunkie.multitool.data.ToolDestination.CLEANLINK_QR.id,
                                                    com.droidjunkie.multitool.data.ToolDestination.MEDIA_SCRUBBER.id,
                                                    com.droidjunkie.multitool.data.ToolDestination.RECEIPTS_DOCS.id,
                                                    com.droidjunkie.multitool.data.ToolDestination.ALERT_CLIP_CATCHER.id
                                                )
                                            )
                                        }
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (!isPower) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("Everyday Privacy", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                        Text("No Setup Required", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Surface(
                                    onClick = {
                                        preferencesManager.update {
                                            it.copy(
                                                userExperienceMode = "POWER",
                                                pinnedFavoriteIds = listOf(
                                                    com.droidjunkie.multitool.data.ToolDestination.NON_ROOT_WORKBENCH.id,
                                                    com.droidjunkie.multitool.data.ToolDestination.MEDIA_SCRUBBER.id,
                                                    com.droidjunkie.multitool.data.ToolDestination.HARDWARE_SENSORS.id,
                                                    com.droidjunkie.multitool.data.ToolDestination.SYSTEM_FILES.id
                                                )
                                            )
                                        }
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isPower) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("Power User", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                        Text("Wireless ADB / Root", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }

                        Text(
                            text = "Card ${introCardIndex + 1} of ${cards.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (introCardIndex > 0) {
                        OutlinedButton(
                            onClick = { introCardIndex-- },
                            modifier = Modifier.weight(1f)
                        ) { Text("Back") }
                    }
                    Button(
                        onClick = {
                            if (introCardIndex < cards.lastIndex) introCardIndex++
                            else showIntroCarousel = false
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (introCardIndex < cards.lastIndex) "Next" else "Continue to Setup")
                    }
                }
            }
        }
        return
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top step indicator
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_launcher_emblem),
                            contentDescription = null,
                            modifier = Modifier.size(34.dp)
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.brand_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${stringResource(R.string.brand_subtitle)} • v${BuildConfig.VERSION_NAME}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Text(
                        text = "${step + 1} / 3",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
                LinearProgressIndicator(
                    progress = { (step + 1) / 3f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(4.dp))
                )
            }

            // Center step content
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                when (step) {
                    0 -> {
                        // Step 1: Language & OLED Theme
                        Icon(
                            imageVector = Icons.Filled.Palette,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = stringResource(R.string.wizard_welcome_title),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.wizard_welcome_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        // Detected Language Pill
                        AssistChip(
                            onClick = { showLanguageDialog = true },
                            leadingIcon = { Icon(Icons.Filled.Language, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            label = {
                                Text(stringResource(R.string.wizard_detected_language, activeLanguage.nativeLabel))
                            }
                        )

                        HorizontalDivider()

                        Text(
                            text = "OLED Surface & Signature Palette",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = preferences.surfaceMode == SurfaceMode.OLED_BLACK &&
                                    preferences.customRgb == RgbColor(0, 229, 160),
                                onClick = {
                                    preferencesManager.update {
                                        it.copy(
                                            surfaceMode = SurfaceMode.OLED_BLACK,
                                            accentSource = AccentSource.CUSTOM_RGB,
                                            customRgb = RgbColor(0, 229, 160),
                                            gradientStartRgb = RgbColor(0, 229, 160),
                                            gradientEndRgb = RgbColor(34, 211, 238),
                                            gradientEnabled = true
                                        )
                                    }
                                },
                                label = { Text("Pitch-Black AMOLED") }
                            )
                            FilterChip(
                                selected = preferences.surfaceMode == SurfaceMode.DARK &&
                                    preferences.customRgb == RgbColor(96, 165, 250),
                                onClick = {
                                    preferencesManager.update {
                                        it.copy(
                                            surfaceMode = SurfaceMode.DARK,
                                            accentSource = AccentSource.CUSTOM_RGB,
                                            customRgb = RgbColor(96, 165, 250),
                                            gradientStartRgb = RgbColor(96, 165, 250),
                                            gradientEndRgb = RgbColor(129, 140, 248),
                                            gradientEnabled = true
                                        )
                                    }
                                },
                                label = { Text("Graphene Slate") }
                            )
                            FilterChip(
                                selected = preferences.surfaceMode == SurfaceMode.OLED_BLACK &&
                                    preferences.customRgb == RgbColor(34, 197, 94),
                                onClick = {
                                    preferencesManager.update {
                                        it.copy(
                                            surfaceMode = SurfaceMode.OLED_BLACK,
                                            accentSource = AccentSource.CUSTOM_RGB,
                                            customRgb = RgbColor(34, 197, 94),
                                            gradientStartRgb = RgbColor(34, 197, 94),
                                            gradientEndRgb = RgbColor(16, 185, 129),
                                            gradientEnabled = true
                                        )
                                    }
                                },
                                label = { Text("Terminal Matrix Green") }
                            )
                            FilterChip(
                                selected = preferences.accentSource == AccentSource.WALLPAPER_DYNAMIC,
                                onClick = {
                                    preferencesManager.update {
                                        it.copy(
                                            surfaceMode = SurfaceMode.SYSTEM,
                                            accentSource = AccentSource.WALLPAPER_DYNAMIC
                                        )
                                    }
                                },
                                label = { Text("Material You Dynamic") }
                            )
                        }

                        // Compact live RGB customizer right in Step 1
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Custom Accent RGB", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color(preferences.customRgb.toArgbInt()))
                                    )
                                }
                                Text("R ${preferences.customRgb.r}  •  G ${preferences.customRgb.g}  •  B ${preferences.customRgb.b} (${preferences.customRgb.toHexString()})", style = MaterialTheme.typography.labelSmall)
                                Slider(
                                    value = preferences.customRgb.r.toFloat(),
                                    onValueChange = { r ->
                                        preferencesManager.update {
                                            it.copy(
                                                accentSource = AccentSource.CUSTOM_RGB,
                                                customRgb = it.customRgb.copy(r = r.toInt())
                                            )
                                        }
                                    },
                                    valueRange = 0f..255f
                                )
                                Slider(
                                    value = preferences.customRgb.g.toFloat(),
                                    onValueChange = { g ->
                                        preferencesManager.update {
                                            it.copy(
                                                accentSource = AccentSource.CUSTOM_RGB,
                                                customRgb = it.customRgb.copy(g = g.toInt())
                                            )
                                        }
                                    },
                                    valueRange = 0f..255f
                                )
                                Slider(
                                    value = preferences.customRgb.b.toFloat(),
                                    onValueChange = { b ->
                                        preferencesManager.update {
                                            it.copy(
                                                accentSource = AccentSource.CUSTOM_RGB,
                                                customRgb = it.customRgb.copy(b = b.toInt())
                                            )
                                        }
                                    },
                                    valueRange = 0f..255f
                                )
                            }
                        }
                    }

                    1 -> {
                        // Step 2: Prominent Security & Privacy Lock
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                                            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.25f)
                                        )
                                    )
                                )
                                .border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
                        }

                        Text(
                            text = stringResource(R.string.wizard_security_title),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.wizard_security_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Card {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Biometric / Device Credential Lock", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        Text("Require fingerprint, face, or PIN on app launch", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Switch(checked = enableBiometric, onCheckedChange = { enableBiometric = it })
                                }

                                HorizontalDivider()

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Screenshot & Recents Blocker (FLAG_SECURE)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        Text("Blocks screenshots & hides app preview in switcher", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Switch(checked = enableFlagSecure, onCheckedChange = { enableFlagSecure = it })
                                }

                                HorizontalDivider()

                                OutlinedTextField(
                                    value = customPin,
                                    onValueChange = {
                                        customPin = it.filter(Char::isDigit).take(8)
                                        pinError = null
                                    },
                                    label = { Text("Custom 4–8 Digit Fallback PIN (Optional)") },
                                    singleLine = true,
                                    visualTransformation = PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Duress Decoy PIN Mode", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        Text("Entering this alternate PIN opens an empty decoy vault", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Switch(checked = enableDuress, onCheckedChange = { enableDuress = it })
                                }

                                if (enableDuress) {
                                    OutlinedTextField(
                                        value = duressPin,
                                        onValueChange = {
                                            duressPin = it.filter(Char::isDigit).take(8)
                                            pinError = null
                                        },
                                        label = { Text("Duress Decoy PIN (4–8 digits)") },
                                        singleLine = true,
                                        visualTransformation = PasswordVisualTransformation(),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                pinError?.let { err ->
                                    Text(err, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }

                    else -> {
                        // Step 3: Hardware Profile Summary
                        Icon(
                            imageVector = Icons.Filled.Memory,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(38.dp)
                        )
                        Text(
                            text = stringResource(R.string.wizard_hardware_title),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "First-launch SoC auto-profiler calibrated your local workbench safely with zero network access.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Card {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                ProfileRow("Device", hardwareProfile.deviceDisplayName)
                                ProfileRow("Detected SoC", "${hardwareProfile.socFamily.displayName} (${hardwareProfile.socModelLabel})")
                                ProfileRow(
                                    "Display Refresh Lock",
                                    String.format(Locale.US, "%.0f Hz Max (Auto-Locked)", hardwareProfile.maxRefreshRateHz)
                                )
                                ProfileRow("CPU Policies", hardwareProfile.cpuPolicies.ifEmpty { listOf("Generic") }.joinToString(", "))
                                ProfileRow("Boot Partition", "${hardwareProfile.activeBootPartitionName}${hardwareProfile.abSlotSuffix}")
                                ProfileRow("Primary Storage", hardwareProfile.primaryBlockDevice)
                                ProfileRow("Pixel & Tensor Lab", if (hardwareProfile.isGoogleTensor) "Auto-Unlocked" else "Standby (Non-Tensor)")
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f))
                                .padding(12.dp)
                        ) {
                            Icon(Icons.Filled.Speed, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "120Hz+ off-main-thread telemetry & zero-cloud sandbox active.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }

            // Bottom Navigation Buttons
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when (step) {
                    0 -> {
                        Button(
                            onClick = { step = 1 },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Continue to Security Setup")
                        }
                    }

                    1 -> {
                        Button(
                            onClick = {
                                if (customPin.isNotEmpty() && customPin.length < 4) {
                                    pinError = "Custom PIN must be 4–8 digits (or leave empty)."
                                    return@Button
                                }
                                if (enableDuress && duressPin.length < 4) {
                                    pinError = "Duress Decoy PIN must be 4–8 digits."
                                    return@Button
                                }
                                if (enableDuress && customPin.isNotEmpty() && duressPin == customPin) {
                                    pinError = "Duress Decoy PIN must differ from your primary PIN."
                                    return@Button
                                }
                                preferencesManager.update {
                                    it.copy(
                                        biometricLockEnabled = enableBiometric || customPin.length >= 4,
                                        flagSecureEnabled = enableFlagSecure,
                                        vaultPinHash = if (customPin.length >= 4) AppPreferences.hashPin(customPin) else it.vaultPinHash,
                                        duressPinEnabled = enableDuress && duressPin.length >= 4,
                                        duressPinHash = if (enableDuress && duressPin.length >= 4) AppPreferences.hashPin(duressPin) else it.duressPinHash
                                    )
                                }
                                step = 2
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.wizard_configure_now))
                        }
                        TextButton(
                            onClick = { step = 2 },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.wizard_skip_for_now),
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    else -> {
                        Button(
                            onClick = {
                                preferencesManager.update { it.copy(onboardingCompleted = true) }
                                onCompleted()
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.wizard_enter_command_center))
                        }
                        OutlinedButton(
                            onClick = { step = 1 },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Back to Security Setup")
                        }
                    }
                }
            }
        }
    }

    if (showLanguageDialog) {
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            title = { Text("Select Offline App Language") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    LocaleHelper.supportedLanguages.forEach { lang ->
                        val selected = activeLanguage.tag == lang.tag
                        TextButton(
                            onClick = {
                                preferencesManager.update { it.copy(appLanguageTag = lang.tag) }
                                LocaleHelper.applyLanguageTag(lang.tag)
                                showLanguageDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("${lang.nativeLabel} (${lang.englishLabel})")
                                if (selected) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLanguageDialog = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun ProfileRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End)
    }
}
