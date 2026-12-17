package com.droidjunkie.multitool.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.MessageDigest

enum class SurfaceMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
    OLED_BLACK("OLED Black")
}

enum class ThemePreset(val label: String, val subtitle: String) {
    PURE_OLED_STEALTH("Pure OLED Stealth", "#000000 + Phosphor Emerald & Electric Cyan"),
    MATERIAL_YOU_DYNAMIC("Material You Dynamic", "Android 12+ wallpaper dynamic colors"),
    GRAPHENE_MONOCHROME("Graphene Monochrome", "High-contrast slate, silver & pure white")
}

enum class CommandCenterPreset(val label: String, val subtitle: String) {
    DAILY_DRIVER("Daily Driver", "Storage, Catcher, Receipts, Media Scrubber, CleanLink & Intervals"),
    NON_ROOT_POWER("Non-Root Power User", "Wireless ADB Debloat, File Explorer, Battery, CPU & Radio Diagnostics"),
    ROOT_ENGINEER("Root & Kernel Engineer", "Root Workbench, Tensor Lab, Battery, Storage, Network & File Explorer"),
    PRIVACY_DIAGNOSTICS("Privacy & Diagnostics", "Media Scrubber, 2FA/Crypto, Catcher, CleanLink, Battery & Sensors")
}

enum class AccentSource(val label: String) {
    WALLPAPER_DYNAMIC("Wallpaper Dynamic"),
    CUSTOM_RGB("Custom RGB"),
    GRADIENT_ACCENT("Gradient Accent")
}

enum class AppIconVariant(val label: String, val aliasClassName: String) {
    DEFAULT("Default", "com.droidjunkie.multitool.MainActivityAliasDefault"),
    STEALTH_BLACK("Stealth Black", "com.droidjunkie.multitool.MainActivityAliasStealth"),
    TERMINAL_GREEN("Terminal Green", "com.droidjunkie.multitool.MainActivityAliasTerminal")
}

enum class LockTimeout(val label: String, val millis: Long) {
    IMMEDIATE("Immediate", 0L),
    ONE_MIN("1 minute", 60_000L),
    FIVE_MIN("5 minutes", 300_000L)
}

enum class RetentionPeriod(val label: String, val millis: Long?) {
    NEVER("Never", null),
    HOURS_24("24 hours", 24L * 60L * 60L * 1000L),
    DAYS_7("7 days", 7L * 24L * 60L * 60L * 1000L),
    DAYS_30("30 days", 30L * 24L * 60L * 60L * 1000L),
    DAYS_90("90 days", 90L * 24L * 60L * 60L * 1000L)
}

enum class NotificationFilterMode(val label: String) {
    ALL("All Apps"),
    ALLOWLIST("Allowlist Only"),
    BLOCKLIST("Blocklist")
}

enum class DrawerSection(val title: String) {
    HOME("Command Center"),
    DAILY_VAULT("Daily Vault"),
    SYSTEM_HARDWARE("System & Hardware"),
    SECURITY_FIELD("Security & Field Tools"),
    HUBS("Control Hubs")
}

enum class ToolDestination(
    val id: String,
    val title: String,
    val group: DrawerSection,
    val canHide: Boolean = true
) {
    // Pillar 1: Command Center & Primary 4-Tab Hubs
    HOME("home", "Command", DrawerSection.HOME, canHide = false),
    DAILY_FIELD("daily_field", "Daily & Field", DrawerSection.HOME, canHide = false),
    SYSTEM_LAB("system_lab", "System & Lab", DrawerSection.HOME, canHide = false),
    TOOLKIT("toolkit", "Toolkit", DrawerSection.HOME, canHide = false),

    // Pillar 2: Daily Vault
    RECEIPTS_DOCS("receipts_docs", "Receipts & Docs", DrawerSection.DAILY_VAULT),
    MEDIA_FILE_READER("media_file_reader", "Media & File Reader", DrawerSection.DAILY_VAULT),
    MEDIA_SCRUBBER("media_scrubber", "Media Scrubber", DrawerSection.DAILY_VAULT),
    CLEANLINK_QR("cleanlink_qr", "CleanLink & QR", DrawerSection.DAILY_VAULT),
    ALERT_CLIP_CATCHER("alert_clip_catcher", "Alert & Clip Catcher", DrawerSection.DAILY_VAULT),

    // Pillar 3: System & Hardware
    NON_ROOT_WORKBENCH("non_root_workbench", "Non-Root Workbench", DrawerSection.SYSTEM_HARDWARE),
    SYSTEM_FILES("system_files", "Storage & File Explorer", DrawerSection.SYSTEM_HARDWARE),
    HARDWARE_SENSORS("hardware_sensors", "CPU, Display & Sensors", DrawerSection.SYSTEM_HARDWARE),
    NETWORK_DEV_LAB("network_dev_lab", "Network & Cellular Lab", DrawerSection.SYSTEM_HARDWARE),
    PIXEL_TENSOR_LAB("pixel_tensor_lab", "Pixel & Tensor Lab", DrawerSection.SYSTEM_HARDWARE),
    ROOT_WORKBENCH("root_workbench", "Root & Boot Workbench", DrawerSection.SYSTEM_HARDWARE),
    USB_OTG_RESCUE("usb_otg_rescue", "USB-C OTG Rescue", DrawerSection.SYSTEM_HARDWARE),

    // Pillar 4: Security & Field Tools
    PROFILES_ENCYCLOPEDIA("profiles_encyclopedia", "Profiles & Encyclopedia", DrawerSection.SECURITY_FIELD),
    PRIVACY_TEXT_LAB("privacy_text_lab", "Privacy, 2FA & Crypto", DrawerSection.SECURITY_FIELD),
    ACOUSTIC_VOICE_BENCH("acoustic_voice_bench", "Acoustic & Voice Bench", DrawerSection.SECURITY_FIELD),
    GPS_COMPASS("gps_compass", "Pocket Field Tools", DrawerSection.SECURITY_FIELD),
    FIELD_REFERENCE("field_reference", "Field Reference & OBD-II", DrawerSection.SECURITY_FIELD),
    INTERVALS_BENCH("intervals_bench", "Intervals & Bench", DrawerSection.SECURITY_FIELD),
    OFFLINE_LEDGER("offline_ledger", "Offline Ledger", DrawerSection.SECURITY_FIELD),
    TORCH_BEACON("torch_beacon", "Torch & Beacon", DrawerSection.SECURITY_FIELD),

    // Consolidated Top-Bar & Drawer-Pill Hubs
    CUSTOMIZATION_STUDIO("customization_studio", "Customization Studio", DrawerSection.HUBS, canHide = false),
    SETTINGS_SECURITY_HUB("settings_security_hub", "Security & Settings", DrawerSection.HUBS, canHide = false);

    companion object {
        fun fromIdOrDefault(id: String?, default: ToolDestination = HOME): ToolDestination {
            if (id.isNullOrBlank()) return default
            return entries.firstOrNull { it.id == id } ?: default
        }
    }
}

enum class BentoTileId(
    val title: String,
    val defaultWide: Boolean,
    val linkedDestination: ToolDestination
) {
    STORAGE_EXPLORER("Storage & Explorer", true, ToolDestination.SYSTEM_FILES),
    ALERT_CATCHER("Alert Catcher", false, ToolDestination.ALERT_CLIP_CATCHER),
    BATTERY_THERMAL("Battery & Thermal", false, ToolDestination.HARDWARE_SENSORS),
    CPU_WIFI_VPN("CPU & Cellular/Wi-Fi", false, ToolDestination.HARDWARE_SENSORS),
    SCAN_RECEIPT("Receipts & Docs", false, ToolDestination.RECEIPTS_DOCS),
    MEDIA_READER("Media & File Reader", false, ToolDestination.MEDIA_FILE_READER),
    PDF_READER("PDF Reader", false, ToolDestination.SYSTEM_FILES),
    CLEANLINK_QR("CleanLink & QR", false, ToolDestination.CLEANLINK_QR),
    SCRUB_MEDIA("Media Scrubber", false, ToolDestination.MEDIA_SCRUBBER),
    PRIVACY_TEXT("Privacy, 2FA & Crypto", false, ToolDestination.PRIVACY_TEXT_LAB),
    HARDWARE_FFT("Hardware & Gamepad", false, ToolDestination.HARDWARE_SENSORS),
    NETWORK_DEV("Cellular, LAN & Terminal", false, ToolDestination.NETWORK_DEV_LAB),
    PIXEL_TENSOR("Pixel & Tensor Lab", false, ToolDestination.PIXEL_TENSOR_LAB),
    ROOT_WORKBENCH("Root & Boot Workbench", false, ToolDestination.ROOT_WORKBENCH),
    SPEAKER_VOICE("Acoustic & Voice", false, ToolDestination.ACOUSTIC_VOICE_BENCH),
    GPS_FIELD("GPS, Mesh & Field", false, ToolDestination.GPS_COMPASS),
    INTERVALS("Intervals", false, ToolDestination.INTERVALS_BENCH),
    TORCH_SOS("Torch & SOS", false, ToolDestination.TORCH_BEACON)
}

data class BentoTileConfig(
    val id: BentoTileId,
    val visible: Boolean = true,
    val wide: Boolean = id.defaultWide
)

data class RgbColor(
    val r: Int,
    val g: Int,
    val b: Int
) {
    fun toArgbInt(): Int = (0xFF shl 24) or ((r and 0xFF) shl 16) or ((g and 0xFF) shl 8) or (b and 0xFF)

    fun toHexString(): String = String.format("#%02X%02X%02X", r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255))

    companion object {
        fun fromArgb(argb: Int): RgbColor = RgbColor(
            r = (argb shr 16) and 0xFF,
            g = (argb shr 8) and 0xFF,
            b = argb and 0xFF
        )

        fun parseHexOrNull(raw: String): RgbColor? {
            val cleaned = raw.trim().removePrefix("#")
            if (cleaned.length != 6) return null
            val rgb = cleaned.toIntOrNull(16) ?: return null
            return RgbColor(
                r = (rgb shr 16) and 0xFF,
                g = (rgb shr 8) and 0xFF,
                b = rgb and 0xFF
            )
        }
    }
}

data class AppPreferences(
    val onboardingCompleted: Boolean = false,
    val userExperienceMode: String = "EVERYDAY",
    val clipboardPrivacyGuardEnabled: Boolean = false,
    val appLanguageTag: String = "",
    val lockMaxRefreshRate: Boolean = true,

    val themePreset: ThemePreset = ThemePreset.PURE_OLED_STEALTH,
    val surfaceMode: SurfaceMode = SurfaceMode.OLED_BLACK,
    val accentSource: AccentSource = AccentSource.CUSTOM_RGB,
    val customRgb: RgbColor = RgbColor(0, 230, 118),
    val gradientStartRgb: RgbColor = RgbColor(0, 230, 118),
    val gradientEndRgb: RgbColor = RgbColor(56, 189, 248),
    val gradientEnabled: Boolean = true,
    val appIcon: AppIconVariant = AppIconVariant.DEFAULT,
    val testerModeEnabled: Boolean = false,
    val engineerMode: Boolean = false,
    val showcaseDemoMode: Boolean = false,
    val allowScreenshots: Boolean = true,
    val expandTechnicalProofsDefault: Boolean = false,
    val pinnedFavoriteIds: List<String> = defaultPinnedFavorites(),

    val quickTile1Action: String = "snap_clipboard",
    val quickTile2Action: String = "quick_receipt",
    val quickTile3Action: String = "torch_beacon",

    val biometricLockEnabled: Boolean = false,
    val vaultPinHash: String = "",
    val lockTimeout: LockTimeout = LockTimeout.ONE_MIN,
    val flagSecureEnabled: Boolean = false,
    val duressPinEnabled: Boolean = false,
    val duressPinHash: String = "",
    val usbIntrusionAlertEnabled: Boolean = false,

    val customTrackingParams: Set<String> = emptySet(),
    val rewriteTwitterDomain: Boolean = false,
    val rewriteRedditDomain: Boolean = false,
    val rewriteYoutubeShort: Boolean = false,
    val autoCopySanitized: Boolean = false,
    val autoSaveSanitized: Boolean = true,

    val notifFilterMode: NotificationFilterMode = NotificationFilterMode.ALL,
    val notifFilterPackages: Set<String> = emptySet(),
    val customNotifRegex: String = "\\b\\d{4,8}\\b",

    val retentionRules: Map<String, RetentionPeriod> = defaultRetentionRules(),
    val hiddenToolIds: Set<String> = emptySet(),
    val defaultStartDestinationId: String = ToolDestination.HOME.id,

    val showFeatureTour: Boolean = true,
    val bentoTiles: List<BentoTileConfig> = defaultBentoTiles(),

    val batteryGuardEnabled: Boolean = false,
    val batteryChargeThresholdPct: Int = 85,
    val thermalThresholdC: Float = 42f,

    val autoTrimOnLowRam: Boolean = false,
    val autoScrubSharedImages: Boolean = false,
    val autoScrubScreenshots: Boolean = false,
    val carModeBluetoothAuto: Boolean = false,
    val acBenchAutoProfile: Boolean = false,
    val smartClipboardChipEnabled: Boolean = true,

    val rootApplyOnBoot: Boolean = false,
    val rootBootGovernor: String = "",
    val rootBootIoScheduler: String = "",
    val rootBootTcpCongestion: String = "",
    val rootBootSwappiness: Int = -1
) {
    companion object {
        const val MODULE_NOTIFICATIONS = "notifications"
        const val MODULE_CLIPBOARD = "clipboard"
        const val MODULE_LINKS = "links"
        const val MODULE_RECEIPTS = "receipts"
        const val MODULE_CLEANED = "cleaned"
        const val MODULE_PDFS = "pdfs"
        const val MODULE_MEDIA = "media"
        const val MODULE_AUDIO = "audio"
        const val MODULE_APKS = "apks"

        val retentionModules: List<Pair<String, String>> = listOf(
            MODULE_NOTIFICATIONS to "Notification Logs",
            MODULE_CLIPBOARD to "Clipboard Snaps",
            MODULE_LINKS to "Sanitized Links",
            MODULE_RECEIPTS to "Receipt Vault",
            MODULE_CLEANED to "Scrubbed Media Gallery",
            MODULE_PDFS to "Scanned PDFs",
            MODULE_MEDIA to "Stripped Video/Audio",
            MODULE_AUDIO to "Voice Vault Audio",
            MODULE_APKS to "Extracted APKs"
        )

        fun defaultRetentionRules(): Map<String, RetentionPeriod> =
            retentionModules.associate { (key, _) -> key to RetentionPeriod.NEVER }

        fun defaultBentoTiles(): List<BentoTileConfig> =
            BentoTileId.entries.map { id ->
                BentoTileConfig(id = id, visible = true, wide = id.defaultWide)
            }

        fun defaultPinnedFavorites(): List<String> = listOf(
            ToolDestination.NON_ROOT_WORKBENCH.id,
            ToolDestination.ROOT_WORKBENCH.id,
            ToolDestination.SYSTEM_FILES.id,
            ToolDestination.MEDIA_SCRUBBER.id
        )

        fun hashPin(pin: String): String {
            if (pin.isBlank()) return ""
            val digest = MessageDigest.getInstance("SHA-256")
                .digest("droidjunkie_pin_v1:$pin".toByteArray())
            return digest.joinToString("") { "%02x".format(it) }
        }
    }
}

class PreferencesManager private constructor(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(load())
    val state: StateFlow<AppPreferences> = _state.asStateFlow()

    val current: AppPreferences
        get() = _state.value

    private fun load(): AppPreferences {
        val onboardingDone = prefs.getBoolean(KEY_ONBOARDING_DONE, false)
        val userMode = prefs.getString(KEY_USER_MODE, "EVERYDAY").orEmpty().ifBlank { "EVERYDAY" }
        val clipGuard = prefs.getBoolean(KEY_CLIPBOARD_GUARD, false)
        val langTag = prefs.getString(KEY_LANGUAGE_TAG, "").orEmpty()
        val lockMaxHz = prefs.getBoolean(KEY_LOCK_MAX_HZ, true)

        val themePreset = enumValueOfOrDefault(prefs.getString(KEY_THEME_PRESET, null), ThemePreset.PURE_OLED_STEALTH)
        val surface = enumValueOfOrDefault(prefs.getString(KEY_SURFACE_MODE, null), SurfaceMode.OLED_BLACK)
        val accent = enumValueOfOrDefault(prefs.getString(KEY_ACCENT_SOURCE, null), AccentSource.CUSTOM_RGB)
        val customRgb = RgbColor.fromArgb(prefs.getInt(KEY_CUSTOM_RGB, RgbColor(0, 230, 118).toArgbInt()))
        val gradStart = RgbColor.fromArgb(prefs.getInt(KEY_GRAD_START, RgbColor(0, 230, 118).toArgbInt()))
        val gradEnd = RgbColor.fromArgb(prefs.getInt(KEY_GRAD_END, RgbColor(56, 189, 248).toArgbInt()))
        val gradEnabled = prefs.getBoolean(KEY_GRAD_ENABLED, true)
        val appIcon = enumValueOfOrDefault(prefs.getString(KEY_APP_ICON, null), AppIconVariant.DEFAULT)
        val testerMode = prefs.getBoolean(KEY_TESTER_MODE, false)
        val engineerMode = prefs.getBoolean(KEY_ENGINEER_MODE, false)
        val showcaseDemoMode = prefs.getBoolean(KEY_SHOWCASE_DEMO_MODE, false)
        // Migrated v2 key defaults to true across both fresh installs and 0.7.0-beta upgrades
        val allowScreenshots = prefs.getBoolean(KEY_ALLOW_SCREENSHOTS_V2, true)
        val expandTechProofs = prefs.getBoolean(KEY_EXPAND_TECH_PROOFS, false)
        val pinnedRaw = prefs.getString(KEY_PINNED_FAVORITES, null)
        val pinnedFavorites = if (pinnedRaw.isNullOrBlank()) {
            AppPreferences.defaultPinnedFavorites()
        } else {
            pinnedRaw.split(",").filter { it.isNotBlank() }.take(6)
                .ifEmpty { AppPreferences.defaultPinnedFavorites() }
        }

        val qt1 = prefs.getString(KEY_QT1, "snap_clipboard").orEmpty().ifBlank { "snap_clipboard" }
        val qt2 = prefs.getString(KEY_QT2, "quick_receipt").orEmpty().ifBlank { "quick_receipt" }
        val qt3 = prefs.getString(KEY_QT3, "torch_beacon").orEmpty().ifBlank { "torch_beacon" }

        val bioLock = prefs.getBoolean(KEY_BIOMETRIC_LOCK, false)
        val vaultPinHash = prefs.getString(KEY_VAULT_PIN_HASH, "").orEmpty()
        val lockTimeout = enumValueOfOrDefault(prefs.getString(KEY_LOCK_TIMEOUT, null), LockTimeout.ONE_MIN)
        val flagSecure = !allowScreenshots
        val duressEnabled = prefs.getBoolean(KEY_DURESS_ENABLED, false)
        val duressHash = prefs.getString(KEY_DURESS_HASH, "").orEmpty()
        val usbIntrusion = prefs.getBoolean(KEY_USB_INTRUSION, false)

        val customTrackers = prefs.getStringSet(KEY_CUSTOM_TRACKERS, emptySet())?.toSet() ?: emptySet()
        val rwTwitter = prefs.getBoolean(KEY_REWRITE_TWITTER, false)
        val rwReddit = prefs.getBoolean(KEY_REWRITE_REDDIT, false)
        val rwYt = prefs.getBoolean(KEY_REWRITE_YT, false)
        val autoCopy = prefs.getBoolean(KEY_AUTO_COPY, false)
        val autoSave = prefs.getBoolean(KEY_AUTO_SAVE, true)

        val notifMode = enumValueOfOrDefault(prefs.getString(KEY_NOTIF_FILTER_MODE, null), NotificationFilterMode.ALL)
        val notifPkgs = prefs.getStringSet(KEY_NOTIF_FILTER_PKGS, emptySet())?.toSet() ?: emptySet()
        val notifRegex = prefs.getString(KEY_NOTIF_REGEX, "\\b\\d{4,8}\\b") ?: "\\b\\d{4,8}\\b"

        val retention = AppPreferences.retentionModules.associate { (key, _) ->
            key to enumValueOfOrDefault(
                prefs.getString("$KEY_RETENTION_PREFIX$key", null),
                RetentionPeriod.NEVER
            )
        }
        val hiddenTools = prefs.getStringSet(KEY_HIDDEN_TOOLS, emptySet())?.toSet() ?: emptySet()
        val defaultStart = prefs.getString(KEY_DEFAULT_START, ToolDestination.HOME.id) ?: ToolDestination.HOME.id

        val showTour = prefs.getBoolean(KEY_SHOW_FEATURE_TOUR, true)
        val bentoTiles = decodeBentoTiles(prefs.getString(KEY_BENTO_TILES, null))

        val guardEnabled = prefs.getBoolean(KEY_BATTERY_GUARD_ENABLED, false)
        val guardPct = prefs.getInt(KEY_BATTERY_GUARD_PCT, 85).coerceIn(70, 95)
        val guardTemp = prefs.getFloat(KEY_THERMAL_GUARD_C, 42f).coerceIn(38f, 46f)

        val autoTrim = prefs.getBoolean(KEY_AUTO_TRIM_RAM, false)
        val autoScrub = prefs.getBoolean(KEY_AUTO_SCRUB_SHARED, false)
        val autoScrubShots = prefs.getBoolean(KEY_AUTO_SCRUB_SHOTS, false)
        val carModeBt = prefs.getBoolean(KEY_CAR_MODE_BT, false)
        val acBench = prefs.getBoolean(KEY_AC_BENCH_AUTO, false)
        val smartClipChip = prefs.getBoolean(KEY_SMART_CLIP_CHIP, true)

        val rootBoot = prefs.getBoolean(KEY_ROOT_BOOT_APPLY, false)
        val rootGov = prefs.getString(KEY_ROOT_BOOT_GOV, "").orEmpty()
        val rootIo = prefs.getString(KEY_ROOT_BOOT_IO, "").orEmpty()
        val rootTcp = prefs.getString(KEY_ROOT_BOOT_TCP, "").orEmpty()
        val rootSwap = prefs.getInt(KEY_ROOT_BOOT_SWAP, -1)

        return AppPreferences(
            onboardingCompleted = onboardingDone,
            userExperienceMode = userMode,
            clipboardPrivacyGuardEnabled = clipGuard,
            appLanguageTag = langTag,
            lockMaxRefreshRate = lockMaxHz,
            themePreset = themePreset,
            surfaceMode = surface,
            accentSource = accent,
            customRgb = customRgb,
            gradientStartRgb = gradStart,
            gradientEndRgb = gradEnd,
            gradientEnabled = gradEnabled,
            appIcon = appIcon,
            testerModeEnabled = testerMode,
            engineerMode = engineerMode,
            showcaseDemoMode = showcaseDemoMode,
            allowScreenshots = allowScreenshots,
            expandTechnicalProofsDefault = expandTechProofs,
            pinnedFavoriteIds = pinnedFavorites,
            quickTile1Action = qt1,
            quickTile2Action = qt2,
            quickTile3Action = qt3,
            biometricLockEnabled = bioLock,
            vaultPinHash = vaultPinHash,
            lockTimeout = lockTimeout,
            flagSecureEnabled = flagSecure,
            duressPinEnabled = duressEnabled,
            duressPinHash = duressHash,
            usbIntrusionAlertEnabled = usbIntrusion,
            customTrackingParams = customTrackers,
            rewriteTwitterDomain = rwTwitter,
            rewriteRedditDomain = rwReddit,
            rewriteYoutubeShort = rwYt,
            autoCopySanitized = autoCopy,
            autoSaveSanitized = autoSave,
            notifFilterMode = notifMode,
            notifFilterPackages = notifPkgs,
            customNotifRegex = notifRegex,
            retentionRules = retention,
            hiddenToolIds = hiddenTools,
            defaultStartDestinationId = defaultStart,
            showFeatureTour = showTour,
            bentoTiles = bentoTiles,
            batteryGuardEnabled = guardEnabled,
            batteryChargeThresholdPct = guardPct,
            thermalThresholdC = guardTemp,
            autoTrimOnLowRam = autoTrim,
            autoScrubSharedImages = autoScrub,
            autoScrubScreenshots = autoScrubShots,
            carModeBluetoothAuto = carModeBt,
            acBenchAutoProfile = acBench,
            smartClipboardChipEnabled = smartClipChip,
            rootApplyOnBoot = rootBoot,
            rootBootGovernor = rootGov,
            rootBootIoScheduler = rootIo,
            rootBootTcpCongestion = rootTcp,
            rootBootSwappiness = rootSwap
        )
    }

    fun update(transform: (AppPreferences) -> AppPreferences) {
        val updated = transform(_state.value)
        _state.value = updated
        persist(updated)
    }

    fun applyCommandCenterPreset(preset: CommandCenterPreset) {
        val priority: List<BentoTileId> = when (preset) {
            CommandCenterPreset.DAILY_DRIVER -> listOf(
                BentoTileId.STORAGE_EXPLORER,
                BentoTileId.ALERT_CATCHER,
                BentoTileId.SCAN_RECEIPT,
                BentoTileId.SCRUB_MEDIA,
                BentoTileId.CLEANLINK_QR,
                BentoTileId.MEDIA_READER,
                BentoTileId.INTERVALS,
                BentoTileId.TORCH_SOS
            )
            CommandCenterPreset.NON_ROOT_POWER -> listOf(
                BentoTileId.NETWORK_DEV,
                BentoTileId.STORAGE_EXPLORER,
                BentoTileId.BATTERY_THERMAL,
                BentoTileId.CPU_WIFI_VPN,
                BentoTileId.ALERT_CATCHER,
                BentoTileId.CLEANLINK_QR,
                BentoTileId.PDF_READER,
                BentoTileId.PRIVACY_TEXT
            )
            CommandCenterPreset.ROOT_ENGINEER -> listOf(
                BentoTileId.ROOT_WORKBENCH,
                BentoTileId.PIXEL_TENSOR,
                BentoTileId.BATTERY_THERMAL,
                BentoTileId.CPU_WIFI_VPN,
                BentoTileId.STORAGE_EXPLORER,
                BentoTileId.NETWORK_DEV,
                BentoTileId.PRIVACY_TEXT,
                BentoTileId.GPS_FIELD
            )
            CommandCenterPreset.PRIVACY_DIAGNOSTICS -> listOf(
                BentoTileId.SCRUB_MEDIA,
                BentoTileId.PRIVACY_TEXT,
                BentoTileId.ALERT_CATCHER,
                BentoTileId.CLEANLINK_QR,
                BentoTileId.BATTERY_THERMAL,
                BentoTileId.CPU_WIFI_VPN,
                BentoTileId.STORAGE_EXPLORER,
                BentoTileId.SPEAKER_VOICE
            )
        }
        val presetPins: List<String> = when (preset) {
            CommandCenterPreset.DAILY_DRIVER -> listOf(
                ToolDestination.MEDIA_SCRUBBER.id,
                ToolDestination.CLEANLINK_QR.id,
                ToolDestination.RECEIPTS_DOCS.id,
                ToolDestination.INTERVALS_BENCH.id
            )
            CommandCenterPreset.NON_ROOT_POWER -> listOf(
                ToolDestination.NON_ROOT_WORKBENCH.id,
                ToolDestination.SYSTEM_FILES.id,
                ToolDestination.HARDWARE_SENSORS.id,
                ToolDestination.NETWORK_DEV_LAB.id
            )
            CommandCenterPreset.ROOT_ENGINEER -> listOf(
                ToolDestination.ROOT_WORKBENCH.id,
                ToolDestination.PIXEL_TENSOR_LAB.id,
                ToolDestination.USB_OTG_RESCUE.id,
                ToolDestination.HARDWARE_SENSORS.id
            )
            CommandCenterPreset.PRIVACY_DIAGNOSTICS -> listOf(
                ToolDestination.MEDIA_SCRUBBER.id,
                ToolDestination.PRIVACY_TEXT_LAB.id,
                ToolDestination.ALERT_CLIP_CATCHER.id,
                ToolDestination.CLEANLINK_QR.id
            )
        }
        val prioritySet = priority.toSet()
        val reordered = priority.map { id ->
            BentoTileConfig(id = id, visible = true, wide = id == BentoTileId.STORAGE_EXPLORER || id == BentoTileId.ROOT_WORKBENCH)
        } + BentoTileId.entries.filter { it !in prioritySet }.map { id ->
            BentoTileConfig(id = id, visible = false, wide = id.defaultWide)
        }
        update { it.copy(bentoTiles = reordered, pinnedFavoriteIds = presetPins) }
    }

    private fun persist(p: AppPreferences) {
        prefs.edit().apply {
            putBoolean(KEY_ONBOARDING_DONE, p.onboardingCompleted)
            putString(KEY_USER_MODE, p.userExperienceMode)
            putBoolean(KEY_CLIPBOARD_GUARD, p.clipboardPrivacyGuardEnabled)
            putString(KEY_LANGUAGE_TAG, p.appLanguageTag)
            putBoolean(KEY_LOCK_MAX_HZ, p.lockMaxRefreshRate)

            putString(KEY_THEME_PRESET, p.themePreset.name)
            putString(KEY_SURFACE_MODE, p.surfaceMode.name)
            putString(KEY_ACCENT_SOURCE, p.accentSource.name)
            putInt(KEY_CUSTOM_RGB, p.customRgb.toArgbInt())
            putInt(KEY_GRAD_START, p.gradientStartRgb.toArgbInt())
            putInt(KEY_GRAD_END, p.gradientEndRgb.toArgbInt())
            putBoolean(KEY_GRAD_ENABLED, p.gradientEnabled)
            putString(KEY_APP_ICON, p.appIcon.name)
            putBoolean(KEY_TESTER_MODE, p.testerModeEnabled)
            putBoolean(KEY_ENGINEER_MODE, p.engineerMode)
            putBoolean(KEY_SHOWCASE_DEMO_MODE, p.showcaseDemoMode)
            putBoolean(KEY_ALLOW_SCREENSHOTS_V2, p.allowScreenshots)
            putBoolean(KEY_EXPAND_TECH_PROOFS, p.expandTechnicalProofsDefault)
            putString(KEY_PINNED_FAVORITES, p.pinnedFavoriteIds.take(6).joinToString(","))

            putString(KEY_QT1, p.quickTile1Action)
            putString(KEY_QT2, p.quickTile2Action)
            putString(KEY_QT3, p.quickTile3Action)

            putBoolean(KEY_BIOMETRIC_LOCK, p.biometricLockEnabled)
            putString(KEY_VAULT_PIN_HASH, p.vaultPinHash)
            putString(KEY_LOCK_TIMEOUT, p.lockTimeout.name)
            putBoolean(KEY_FLAG_SECURE, !p.allowScreenshots)
            putBoolean(KEY_DURESS_ENABLED, p.duressPinEnabled)
            putString(KEY_DURESS_HASH, p.duressPinHash)
            putBoolean(KEY_USB_INTRUSION, p.usbIntrusionAlertEnabled)

            putStringSet(KEY_CUSTOM_TRACKERS, p.customTrackingParams)
            putBoolean(KEY_REWRITE_TWITTER, p.rewriteTwitterDomain)
            putBoolean(KEY_REWRITE_REDDIT, p.rewriteRedditDomain)
            putBoolean(KEY_REWRITE_YT, p.rewriteYoutubeShort)
            putBoolean(KEY_AUTO_COPY, p.autoCopySanitized)
            putBoolean(KEY_AUTO_SAVE, p.autoSaveSanitized)

            putString(KEY_NOTIF_FILTER_MODE, p.notifFilterMode.name)
            putStringSet(KEY_NOTIF_FILTER_PKGS, p.notifFilterPackages)
            putString(KEY_NOTIF_REGEX, p.customNotifRegex)

            p.retentionRules.forEach { (key, period) ->
                putString("$KEY_RETENTION_PREFIX$key", period.name)
            }
            putStringSet(KEY_HIDDEN_TOOLS, p.hiddenToolIds)
            putString(KEY_DEFAULT_START, p.defaultStartDestinationId)

            putBoolean(KEY_SHOW_FEATURE_TOUR, p.showFeatureTour)
            putString(KEY_BENTO_TILES, encodeBentoTiles(p.bentoTiles))

            putBoolean(KEY_BATTERY_GUARD_ENABLED, p.batteryGuardEnabled)
            putInt(KEY_BATTERY_GUARD_PCT, p.batteryChargeThresholdPct)
            putFloat(KEY_THERMAL_GUARD_C, p.thermalThresholdC)

            putBoolean(KEY_AUTO_TRIM_RAM, p.autoTrimOnLowRam)
            putBoolean(KEY_AUTO_SCRUB_SHARED, p.autoScrubSharedImages)
            putBoolean(KEY_AUTO_SCRUB_SHOTS, p.autoScrubScreenshots)
            putBoolean(KEY_CAR_MODE_BT, p.carModeBluetoothAuto)
            putBoolean(KEY_AC_BENCH_AUTO, p.acBenchAutoProfile)
            putBoolean(KEY_SMART_CLIP_CHIP, p.smartClipboardChipEnabled)

            putBoolean(KEY_ROOT_BOOT_APPLY, p.rootApplyOnBoot)
            putString(KEY_ROOT_BOOT_GOV, p.rootBootGovernor)
            putString(KEY_ROOT_BOOT_IO, p.rootBootIoScheduler)
            putString(KEY_ROOT_BOOT_TCP, p.rootBootTcpCongestion)
            putInt(KEY_ROOT_BOOT_SWAP, p.rootBootSwappiness)
        }.apply()
    }

    private fun encodeBentoTiles(tiles: List<BentoTileConfig>): String {
        return tiles.joinToString(";") { t ->
            "${t.id.name},${if (t.visible) 1 else 0},${if (t.wide) 1 else 0}"
        }
    }

    private fun decodeBentoTiles(raw: String?): List<BentoTileConfig> {
        if (raw.isNullOrBlank()) return AppPreferences.defaultBentoTiles()
        val parsed = mutableListOf<BentoTileConfig>()
        val seen = mutableSetOf<BentoTileId>()
        for (entry in raw.split(";")) {
            val parts = entry.split(",")
            if (parts.size == 3) {
                val id = runCatching { BentoTileId.valueOf(parts[0]) }.getOrNull() ?: continue
                if (seen.add(id)) {
                    parsed += BentoTileConfig(
                        id = id,
                        visible = parts[1] == "1",
                        wide = parts[2] == "1"
                    )
                }
            }
        }
        for (id in BentoTileId.entries) {
            if (id !in seen) {
                parsed += BentoTileConfig(id = id, visible = true, wide = id.defaultWide)
            }
        }
        return parsed
    }

    private inline fun <reified T : Enum<T>> enumValueOfOrDefault(name: String?, default: T): T {
        if (name.isNullOrBlank()) return default
        return runCatching { enumValueOf<T>(name) }.getOrDefault(default)
    }

    companion object {
        private const val PREFS_NAME = "android_junkie_prefs"
        private const val KEY_ONBOARDING_DONE = "onboarding_completed"
        private const val KEY_LANGUAGE_TAG = "app_language_tag"
        private const val KEY_LOCK_MAX_HZ = "lock_max_refresh_rate"

        private const val KEY_THEME_PRESET = "theme_preset"
        private const val KEY_SURFACE_MODE = "surface_mode"
        private const val KEY_ACCENT_SOURCE = "accent_source"
        private const val KEY_CUSTOM_RGB = "custom_rgb"
        private const val KEY_GRAD_START = "grad_start_rgb"
        private const val KEY_GRAD_END = "grad_end_rgb"
        private const val KEY_GRAD_ENABLED = "grad_enabled"
        private const val KEY_APP_ICON = "app_icon"
        private const val KEY_TESTER_MODE = "tester_mode_enabled"
        private const val KEY_ENGINEER_MODE = "engineer_mode"
        private const val KEY_SHOWCASE_DEMO_MODE = "showcase_demo_mode"
        const val KEY_ALLOW_SCREENSHOTS_V2 = "allow_screenshots_v2"
        private const val KEY_EXPAND_TECH_PROOFS = "expand_tech_proofs_default"
        private const val KEY_PINNED_FAVORITES = "pinned_favorites_v1"

        private const val KEY_QT1 = "quick_tile_1_action"
        private const val KEY_QT2 = "quick_tile_2_action"
        private const val KEY_QT3 = "quick_tile_3_action"

        private const val KEY_BIOMETRIC_LOCK = "biometric_lock"
        private const val KEY_VAULT_PIN_HASH = "vault_pin_hash"
        private const val KEY_LOCK_TIMEOUT = "lock_timeout"
        private const val KEY_FLAG_SECURE = "flag_secure"
        private const val KEY_DURESS_ENABLED = "duress_pin_enabled"
        private const val KEY_DURESS_HASH = "duress_pin_hash"
        private const val KEY_USB_INTRUSION = "usb_intrusion_alert"

        private const val KEY_CUSTOM_TRACKERS = "custom_trackers"
        private const val KEY_REWRITE_TWITTER = "rewrite_twitter"
        private const val KEY_REWRITE_REDDIT = "rewrite_reddit"
        private const val KEY_REWRITE_YT = "rewrite_youtube"
        private const val KEY_AUTO_COPY = "auto_copy_sanitized"
        private const val KEY_AUTO_SAVE = "auto_save_sanitized"
        private const val KEY_NOTIF_FILTER_MODE = "notif_filter_mode"
        private const val KEY_NOTIF_FILTER_PKGS = "notif_filter_pkgs"
        private const val KEY_NOTIF_REGEX = "notif_custom_regex"
        private const val KEY_RETENTION_PREFIX = "retention_"
        private const val KEY_HIDDEN_TOOLS = "hidden_tools"
        private const val KEY_DEFAULT_START = "default_start_destination"
        private const val KEY_SHOW_FEATURE_TOUR = "show_feature_tour"
        private const val KEY_BENTO_TILES = "bento_tiles"
        private const val KEY_BATTERY_GUARD_ENABLED = "battery_guard_enabled"
        private const val KEY_BATTERY_GUARD_PCT = "battery_guard_pct"
        private const val KEY_THERMAL_GUARD_C = "thermal_guard_c"
        private const val KEY_AUTO_TRIM_RAM = "auto_trim_ram"
        private const val KEY_AUTO_SCRUB_SHARED = "auto_scrub_shared"
        private const val KEY_AUTO_SCRUB_SHOTS = "auto_scrub_shots"
        private const val KEY_CAR_MODE_BT = "car_mode_bt"
        private const val KEY_AC_BENCH_AUTO = "ac_bench_auto"
        private const val KEY_SMART_CLIP_CHIP = "smart_clip_chip"
        private const val KEY_ROOT_BOOT_APPLY = "root_boot_apply"
        private const val KEY_ROOT_BOOT_GOV = "root_boot_governor"
        private const val KEY_ROOT_BOOT_IO = "root_boot_io"
        private const val KEY_ROOT_BOOT_TCP = "root_boot_tcp"
        private const val KEY_ROOT_BOOT_SWAP = "root_boot_swappiness"
        private const val KEY_USER_MODE = "user_experience_mode"
        private const val KEY_CLIPBOARD_GUARD = "clipboard_privacy_guard"

        @Volatile
        private var instance: PreferencesManager? = null

        fun getInstance(context: Context): PreferencesManager {
            return instance ?: synchronized(this) {
                instance ?: PreferencesManager(context).also { instance = it }
            }
        }
    }
}
