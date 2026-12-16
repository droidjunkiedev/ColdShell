package com.droidjunkie.multitool.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HideImage
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.droidjunkie.multitool.data.ToolDestination

data class FeatureGuideEntry(
    val title: String,
    val icon: ImageVector,
    val whatItDoes: String,
    val howToUseSteps: List<String>,
    val permissionBadge: String,
    val permissionDetails: String
)

/**
 * Central plain-English Feature Guide Registry covering Command Center and every module screen.
 */
object FeatureGuideRegistry {

    fun guideFor(destination: ToolDestination): FeatureGuideEntry = when (destination) {
        ToolDestination.HOME -> FeatureGuideEntry(
            title = "Command Center",
            icon = Icons.Filled.Home,
            whatItDoes = "Your offline control dashboard uniting live hardware telemetry, instant tool launchpad tiles, and a universal Command Palette search bar.",
            howToUseSteps = listOf(
                "Tap any Bento tile once to jump straight into that tool.",
                "Long-press and drag any tile to swap positions live; resize tiles between 1×1 and 2×1 inside Customization Studio > Home Layout.",
                "Use the top pill search bar for tool shortcuts ('adb', 'exif', 'fft', 'obd', 'totp'), inline math ('14.7 * 1.25'), unit conversions ('68F to C'), and offline vault search.",
                "The compact status pill shows your live offline sandbox, OS/GrapheneOS status, SoC family, locked display Hz, and free storage."
            ),
            permissionBadge = "100% Unprivileged • Zero Network",
            permissionDetails = "Runs completely offline with INTERNET permission stripped. Reads local storage stats and battery telemetry safely."
        )

        ToolDestination.RECEIPTS_DOCS -> FeatureGuideEntry(
            title = "Receipts & Docs",
            icon = Icons.AutoMirrored.Filled.ReceiptLong,
            whatItDoes = "Extracts merchant, total, and date locally via on-device ML Kit OCR, indexes documents into private SQLite, merges multi-page PDFs, and answers keyword questions across local manuals.",
            howToUseSteps = listOf(
                "Receipt Vault: Snap or import a receipt to auto-extract fields, set a return-window reminder, and save the image inside private filesDir/receipts/.",
                "PDF Scanner & Merger: Import or photograph multiple pages, apply B&W high-contrast filtering, reorder pages, and export a single PDF to filesDir/pdfs/.",
                "Library Q&A & Bundles: Import local .txt manuals or view auto-grouped Automotive/Warranty/Tax bundles and export batch barcode CSVs."
            ),
            permissionBadge = "Optional Camera • Private Storage",
            permissionDetails = "Uses Camera only when capturing a new receipt or page. All OCR and PDF generation run 100% on-device."
        )

        ToolDestination.MEDIA_FILE_READER -> FeatureGuideEntry(
            title = "Media & File Reader",
            icon = Icons.Filled.PlayCircle,
            whatItDoes = "Built-in offline player and inspector for video, audio, high-resolution images with EXIF tags, OLED dark-mode PDFs, syntax-highlighted code/JSON/XML, and CSV/TSV tables.",
            howToUseSteps = listOf(
                "Video & Audio: Double-tap left/right to seek ±10s, pinch to zoom video, change speed (0.5x–2.0x), or set A–B loop points.",
                "Image & EXIF: Pinch up to 8× zoom and inspect embedded camera/GPS EXIF metadata, or tap Scrub EXIF to strip it.",
                "PDF & Code/CSV: Toggle OLED Dark Invert on PDFs, switch .csv/.tsv files into grid view, or edit & save local text copies."
            ),
            permissionBadge = "100% Unprivileged • SAF Picker",
            permissionDetails = "Reads only files you tap in File Explorer or pick via Android's Storage Access Framework."
        )

        ToolDestination.MEDIA_SCRUBBER -> FeatureGuideEntry(
            title = "Media Scrubber & .djproof Notary",
            icon = Icons.Filled.Shield,
            whatItDoes = "Permanently strips hidden GPS, camera, and software EXIF tags from photos, strips audio/metadata from MP4 videos, redacts sensitive regions at full resolution, and creates cryptographic .djproof certificates.",
            howToUseSteps = listOf(
                "EXIF & Gallery: Pick an image, choose Wipe-All or Selective mode and JPEG/PNG/WebP quality, then share clean files from your private Scrubbed Gallery.",
                "Video & Audio Stripper: Mute video audio tracks, extract .m4a audio, or remux container metadata offline via MediaExtractor + MediaMuxer.",
                "Redact & Notary: Drag rectangles over sensitive details (faces, plates, VINs) using Solid Blackout or Mosaic Blur, then tap Save & Stamp .djproof to sign the SHA-256 hash with your device Ed25519 key."
            ),
            permissionBadge = "100% Unprivileged • Private Storage",
            permissionDetails = "Saves flattened EXIF-free media into filesDir/cleaned/ and Ed25519 certificates into filesDir/notary/ without network access."
        )

        ToolDestination.CLEANLINK_QR -> FeatureGuideEntry(
            title = "CleanLink & QR",
            icon = Icons.Filled.Link,
            whatItDoes = "Removes tracking parameters (utm_*, fbclid, gclid, si, igshid) and redirect wrappers from shared URLs, generates offline QR codes, scans barcodes/QRs safely, and streams chunked animated QRs.",
            howToUseSteps = listOf(
                "Link Sanitizer & QR: Paste or share any URL to strip trackers, optionally rewrite social domains, copy the clean URL, or render an offline QR.",
                "Safe QR Scanner: Inspect QR/barcode payloads offline before opening; tracking parameters are automatically stripped from scanned URLs.",
                "Optical QR Transfer: Split long text or encrypted payloads into numbered animated QR frames for air-gapped camera-to-camera transfer."
            ),
            permissionBadge = "Optional Camera (QR Scanner)",
            permissionDetails = "Camera is requested only when launching live QR scanning. Link sanitization and QR generation require zero permissions."
        )

        ToolDestination.ALERT_CLIP_CATCHER -> FeatureGuideEntry(
            title = "Alert & Clip Catcher",
            icon = Icons.Filled.Notifications,
            whatItDoes = "Maintains an offline log of incoming and dismissed notifications, extracts OTPs via custom regex, ranks noisy apps on a spam leaderboard, and expands clipboard snippet macros.",
            howToUseSteps = listOf(
                "On Android 13–18+ sideloaded installs, tap Open App Info > ⋮ top-right > Allow restricted settings first, then enable Notification Access.",
                "Toggle Armed/Paused anytime from the top switch, Quick Settings tile, or Home Screen widget.",
                "Use Clipboard Snapper to archive copied items locally, or Spam & Macros to create ;vin / ;date / ;sig text expanders."
            ),
            permissionBadge = "Notification Listener Access",
            permissionDetails = "Requires OS Notification Access (strictly local SQLite storage; pauses immediately when disarmed)."
        )

        ToolDestination.SYSTEM_FILES -> FeatureGuideEntry(
            title = "Storage & File Explorer",
            icon = Icons.Filled.FolderOpen,
            whatItDoes = "Full local file manager with direct tap-to-open/play in the built-in reader, SHA-256 checksum verification, irreversible 3-pass file shredding, AES-256-GCM archive vaulting, duplicate/cache sweepers, and UFS speed benchmarks.",
            howToUseSteps = listOf(
                "Tap any video, audio, image, PDF, CSV, or code file once to open it directly in the built-in Media & File Reader.",
                "Tap the row ⋮ menu for SHA-256 Hash, Scrub EXIF, Open With External App, Share, AES .djzip encrypt, or irreversible 3-Pass Secure Shred.",
                "Use Clear Temp Cache to reclaim scratch space, Sweep Dups/Empty to locate redundant files, or UFS Speed Bench to test sequential & 4K storage throughput."
            ),
            permissionBadge = "Optional All Files Access",
            permissionDetails = "Granting All Files Access unlocks /storage/emulated/0 browsing. APK Inspector, Hasher, and PDF Reader also work with SAF."
        )

        ToolDestination.HARDWARE_SENSORS -> FeatureGuideEntry(
            title = "CPU, Display, Battery & Sensors",
            icon = Icons.Filled.DeveloperBoard,
            whatItDoes = "Real-time hardware workbench covering battery mA/wattage curves, per-core CPU/ZRAM telemetry, 120Hz LTPO display & touch tests, Camera2 lens specs, audio FFT, barometer, Geiger magnetometer, gamepad HID, and Tensor SoC diagnostics.",
            howToUseSteps = listOf(
                "Battery & Power: Monitor live mA current, voltage, temperature, and configure custom charge/thermal guard chimes.",
                "CPU & Memory: Inspect per-core clocks, ZRAM swap, and thermal zones (shows calm Kernel Protected / Hardened badges on GrapheneOS or restricted kernels).",
                "Display, Camera2 & Bench: Test 120Hz Choreographer jitter, OLED uniformity, dead pixels, 3-minute thermal throttling, or enable the floating FPS/°C/W HUD."
            ),
            permissionBadge = "Optional Mic (FFT) & Overlay (HUD)",
            permissionDetails = "All live polling pauses automatically in the background (ON_PAUSE). Missing sensors show a Sensor Not Present badge without errors."
        )

        ToolDestination.NETWORK_DEV_LAB -> FeatureGuideEntry(
            title = "Network & Cellular Lab",
            icon = Icons.Filled.Router,
            whatItDoes = "Inspects 5G NR/LTE tower bands (PCI, ARFCN, RSRP, SINR), Wi-Fi/VPN interfaces, USB OTG & Bluetooth peripherals, USB/Wireless ADB & Developer Options status, boot.img headers, APK trackers/.so libraries, and a sandboxed local terminal.",
            howToUseSteps = listOf(
                "Cellular & LAN: View active 5G/LTE bands, verify boot.img SHA-256/magic headers, or check local Wi-Fi File Drop sandbox capability.",
                "ADB & Intents: Check multi-fallback USB/Wireless ADB & Developer Options status and jump straight to system Developer Options, App Ops, or Default Apps.",
                "Terminal & Forensics: Execute sandboxed local shell commands/saved scripts and scan installed APKs for tracker SDKs or native .so ABIs."
            ),
            permissionBadge = "Optional Location, Phone & Bluetooth",
            permissionDetails = "Location and Phone State are used solely to read local cell tower & Wi-Fi SSID info; zero data leaves your device."
        )

        ToolDestination.PIXEL_TENSOR_LAB -> FeatureGuideEntry(
            title = "Pixel & Tensor Lab",
            icon = Icons.Filled.Memory,
            whatItDoes = "Hardware-calibrated suite auto-unlocked on Google Tensor devices for cluster telemetry, AICore/Pixel storage inspection, Shannon modem shortcuts, and optional root HBM / charge-stop controls.",
            howToUseSteps = listOf(
                "Review live Tensor core clocks, thermal zones, and true battery cycle count when exposed by the kernel.",
                "Inspect AICore / Android System Intelligence storage footprint with one-tap jumps to App Info.",
                "On rooted devices, toggle outdoor High-Brightness Mode (HBM) or battery charge-stop limits safely."
            ),
            permissionBadge = "Unprivileged Read • Optional Root",
            permissionDetails = "Read-only telemetry requires no root; sysfs write toggles remain locked unless root is explicitly authorized."
        )

        ToolDestination.ROOT_WORKBENCH -> FeatureGuideEntry(
            title = "Root & Boot Workbench",
            icon = Icons.Filled.Terminal,
            whatItDoes = "Unified libsu-powered root & boot manager for Magisk, KernelSU, APatch, or Legacy su: module flashing & live toggle/removal, stock boot/init_boot/vendor_boot backup & dd flashing with OLED console streaming, Zygisk/DenyList/mount namespace policies, System App Debloater, and 6-way reboot controls.",
            howToUseSteps = listOf(
                "Review the live telemetry header for your detected root provider, active A/B slot, tappable SELinux mode, and Zygisk state.",
                "Use Flasher & Partition Tools to dump a stock partition backup to /sdcard/Download/ before flashing any module .zip or boot .img.",
                "Manage installed /data/adb/modules live with enable/disable switches and reboot-removal flags, or open System App Debloater & Freezer."
            ),
            permissionBadge = "Optional Root (libsu on-demand)",
            permissionDetails = "Gracefully stays in zero-panic read-only mode on unrooted devices and GrapheneOS with destructive controls disabled."
        )

        ToolDestination.PRIVACY_TEXT_LAB -> FeatureGuideEntry(
            title = "Privacy, 2FA & Crypto",
            icon = Icons.Filled.HideImage,
            whatItDoes = "Offline RFC 6238 TOTP 2FA authenticator, biometric-locked Password & 12/24-Word Recovery Seed Vault, Ed25519/RSA keypair & signature studio, AES LSB PNG steganography, and JWT/Base64/JSON/Diff tools.",
            howToUseSteps = listOf(
                "2FA & Keys: Add otpauth:// URIs or Base32 secrets for live 30-second codes, or generate and verify Ed25519/RSA digital signatures.",
                "Passwords & Seeds: Generate Diceware passphrases and copy secrets with automatic 30-second clipboard clearing.",
                "Stego PNG & Text Lab: Hide AES-encrypted notes inside lossless PNGs or decode JWTs, Unix epochs, Base64, and line diffs offline."
            ),
            permissionBadge = "100% Unprivileged • Local Vault",
            permissionDetails = "All keys, 2FA seeds, and passwords stay strictly inside local Room SQLite; combine with Biometric/Duress PIN lock and .amtbackup exports."
        )

        ToolDestination.ACOUSTIC_VOICE_BENCH -> FeatureGuideEntry(
            title = "Acoustic & Voice Bench",
            icon = Icons.Filled.GraphicEq,
            whatItDoes = "Synthesizes 165Hz water/dust-eject pulses and sweeps, runs a live chromatic pitch tuner (A4=440Hz), generates mathematical White/Pink/Brown noise, records private .m4a voice memos, and transmits air-gap FSK audio chirps.",
            howToUseSteps = listOf(
                "Speaker Cleaner: Run the 165Hz eject pulse or test L/R stereo balance with custom tone sweeps.",
                "Tuner, Noise & FSK: Start the mic pitch tuner, stream offline Pink/Brown focus noise, or encode short text into audible/ultrasonic FSK chirps.",
                "Voice Vault: Record and replay encrypted-backup-ready private .m4a voice memos stored inside filesDir/audio/."
            ),
            permissionBadge = "Optional Microphone",
            permissionDetails = "Microphone permission is used only for the live Pitch Tuner and private Voice Vault recordings; audio is never uploaded."
        )

        ToolDestination.GPS_COMPASS -> FeatureGuideEntry(
            title = "Pocket Field Tools",
            icon = Icons.Filled.Explore,
            whatItDoes = "Zero-map-tile GNSS satellite lock & waypoint bearing compass, encrypted AES-GCM off-grid mesh packet studio, astronomical Sun/Moon shadow compass, hardware step pedometer, seismograph perimeter tamper alarm, and dead-man's switch siren.",
            howToUseSteps = listOf(
                "GPS & Waypoints: Save offline pins ('Parked Car', 'Trailhead') and follow live distance + bearing arrows with zero map tiles.",
                "Mesh, Celestial & Perimeter: Check Sun/Moon azimuth and shadow compass, arm the flat-surface seismograph tamper alarm, or encrypt DJMESH1 packets with a shared squad key."
            ),
            permissionBadge = "Optional Location & Sensors",
            permissionDetails = "Uses raw local GNSS hardware and device accelerometers/magnetometers with zero map SDKs or internet."
        )

        ToolDestination.FIELD_REFERENCE -> FeatureGuideEntry(
            title = "Field Reference & OBD-II",
            icon = Icons.AutoMirrored.Filled.MenuBook,
            whatItDoes = "Searchable offline reference handbook featuring OBD-II P0xxx automotive fault codes, Morse & NATO phonetic charts, 4-band resistor color decoder, 12V wire voltage drop & fuse sizing, gear/tire RPM, solar/LiFePO4 runtime, knots, first aid, and FRS/GMRS/NOAA radio frequencies.",
            howToUseSteps = listOf(
                "Use the top pill tabs to switch between OBD-II Codes, Morse/NATO, Resistor Color, Field Calculators, 12V/Gear/Solar, and Knots/Aid/Radio.",
                "Search any P0xxx code directly here or right from the Command Center search bar."
            ),
            permissionBadge = "100% Unprivileged • Zero Permissions",
            permissionDetails = "Pure offline reference tables and mathematical calculators requiring zero permissions."
        )

        ToolDestination.INTERVALS_BENCH -> FeatureGuideEntry(
            title = "Intervals & Pocket Bench",
            icon = Icons.Filled.Timer,
            whatItDoes = "Tracks recurring maintenance intervals (oil changes, filter swaps, backups) with progress bars and one-tap resets, plus a Keep-Screen-On toggle, offline unit converter, and lap stopwatch.",
            howToUseSteps = listOf(
                "Intervals: Add custom day-count timers with notes and tap Reset whenever maintenance is completed.",
                "Pocket Bench: Toggle Keep Screen On while working at a bench, run lap timings, or convert units offline."
            ),
            permissionBadge = "100% Unprivileged • Zero Permissions",
            permissionDetails = "All timers are stored locally in Room SQLite with zero background network activity."
        )

        ToolDestination.OFFLINE_LEDGER -> FeatureGuideEntry(
            title = "Offline Ledger",
            icon = Icons.Filled.Calculate,
            whatItDoes = "Quick split-bill & tip calculator, tax/discount calculator, and local scratchpad expense tally stored offline.",
            howToUseSteps = listOf(
                "Enter a bill amount, adjust tip % and split count, or compute tax/discounts instantly.",
                "Log ad-hoc offline expenses to your local tally and clear them anytime."
            ),
            permissionBadge = "100% Unprivileged • Local SQLite",
            permissionDetails = "Requires zero permissions and never syncs financial notes anywhere."
        )

        ToolDestination.TORCH_BEACON -> FeatureGuideEntry(
            title = "Torch & Beacon",
            icon = Icons.Filled.FlashlightOn,
            whatItDoes = "Controls the rear camera flash for instant illumination, transmits custom text in Morse code via the flashlight, runs an adjustable-speed SOS strobe, and displays full-screen colored emergency beacons.",
            howToUseSteps = listOf(
                "Tap the main Torch toggle for instant light, or type any message and tap Transmit Morse to blink it automatically.",
                "Use the SOS strobe speed slider or launch the full-screen high-visibility emergency beacon."
            ),
            permissionBadge = "Camera Flash Hardware",
            permissionDetails = "Uses CameraManager.setTorchMode locally; never captures or saves camera frames."
        )

        ToolDestination.CUSTOMIZATION_STUDIO -> FeatureGuideEntry(
            title = "Customization Studio",
            icon = Icons.Filled.Palette,
            whatItDoes = "Controls OLED/Dark/Light surface modes, Material You Dynamic vs. Custom RGB/Gradient accents, LTPO highest refresh rate locking, 10 offline app languages, launcher icons, 3 configurable Quick Settings tiles, Home Bento layout, and inline feature guides.",
            howToUseSteps = listOf(
                "Theme & RGB: Pick OLED Black, dial exact RGB hex values, toggle LTPO max-Hz lock, and toggle Show Inline Feature Explanations.",
                "Language & Icons: Switch between 10 bundled offline languages (including Arabic RTL), change launcher icons, and assign Quick Settings tiles.",
                "Home Layout: Use drag handles, 1×1 / 2×1 segmented pills, and switches to tailor your Command Center."
            ),
            permissionBadge = "100% Unprivileged • Local Prefs",
            permissionDetails = "All preferences persist immediately on-device via SharedPreferences and DataStore."
        )

        ToolDestination.DAILY_FIELD -> FeatureGuideEntry(
            title = "Daily & Field",
            icon = Icons.Filled.FolderOpen,
            whatItDoes = "Organizes everyday personal privacy, media hygiene, offline document/receipt vault, and pocket field utilities into three clean collapsible sections.",
            howToUseSteps = listOf(
                "Privacy & Media Hygiene: Scrub photo EXIF/GPS metadata, clean tracking links, and access offline 2FA & encryption.",
                "Vault & Capture: Scan receipts, read local PDFs & media in one unified viewer, and manage alerts or offline expenses.",
                "Pocket & Field Kit: Use interval timers, compass, bubble level, decibel meter, unit converters, and SOS torch."
            ),
            permissionBadge = "100% Unprivileged • Offline",
            permissionDetails = "All lifestyle tools run locally with zero network access and request optional hardware permissions only on demand."
        )

        ToolDestination.SYSTEM_LAB -> FeatureGuideEntry(
            title = "System & Lab",
            icon = Icons.Filled.DeveloperBoard,
            whatItDoes = "Pairs a live hardware telemetry strip with three engineering workbenches: the 6-deck Built-In Wireless ADB Command Console (first for locked bootloaders), read-only Hardware/Radio diagnostics, and root-gated Kernel & USB-C OTG rescue.",
            howToUseSteps = listOf(
                "Start in Wireless ADB Command Console for beginner-friendly tweak cards, auto-snapshot rollback, OEM debloating, 0.75x animations, 15s DPI guard, logcat/macros, and DeviceConfig Feature Flags.",
                "Use Hardware, Radio & Diagnostics for live CPU, display, 5G/LTE, Wi-Fi 6E/7, and OBD-II readouts.",
                "Expand Root, Kernel & Boot only on rooted devices or when rescuing a secondary phone over USB-C OTG."
            ),
            permissionBadge = "Adaptive (Read-Only / Wireless ADB / Root)",
            permissionDetails = "Read-only telemetry works without privileges; write operations route safely through Root (UID 0) or Built-In Wireless ADB (UID 2000) with confirmation gates."
        )

        ToolDestination.TOOLKIT -> FeatureGuideEntry(
            title = "Toolkit Directory",
            icon = Icons.Filled.FolderOpen,
            whatItDoes = "Organizes every offline tool across Non-Root/ADB, Root & Kernel, Privacy & Network, and Utilities & APK behind instant filter chips and natural-language search.",
            howToUseSteps = listOf(
                "Type an outcome like 'faster animations' or 'remove bloat' into the top search bar.",
                "Tap any category chip to filter modules, or pin your 4 favorite tools to the Command tab."
            ),
            permissionBadge = "100% Unprivileged • Offline",
            permissionDetails = "Runs locally with zero network access; individual tools request optional permissions only when used."
        )

        ToolDestination.NON_ROOT_WORKBENCH -> FeatureGuideEntry(
            title = "Wireless ADB Command Console (UID 2000)",
            icon = Icons.Filled.DeveloperBoard,
            whatItDoes = "Self-contained 6-deck locked-bootloader workbench running over a persistent 127.0.0.1 Wireless ADB shell: UI/display speed, OEM debloater & cache/ART tools, Doze & AppOps, Private DNS & privacy switches, filtered logcat & Shell Macros, and Feature Flags / DeviceConfig Explorer.",
            howToUseSteps = listOf(
                "Tap Launch Pairing Helper to pair once via 6-digit Wireless Debugging code; saved RSA keys reconnect in one tap after reboots.",
                "Every tweak card includes a plain-English hint, Risk Badge, expandable Command Preview, and automatic before-value Revert snapshot."
            ),
            permissionBadge = "Built-In Wireless ADB (UID 2000)",
            permissionDetails = "Zero third-party manager apps required. Auto-grants WRITE_SECURE_SETTINGS once connected so tweaks persist across reboots."
        )

        ToolDestination.USB_OTG_RESCUE -> FeatureGuideEntry(
            title = "USB-C OTG Phone-to-Phone Rescue",
            icon = Icons.Filled.Router,
            whatItDoes = "Turns this Android device into a pocket USB-C host rescue station to push APKs, run non-root debloat commands, or send fastboot queries and reboots to a second Android phone over a USB-C cable.",
            howToUseSteps = listOf(
                "Connect a secondary Android phone via USB-C to USB-C (or OTG adapter) and tap Scan USB Bus.",
                "Approve Android's USB Host permission prompt, then run Fastboot getvar/reboot or ADB bulk commands."
            ),
            permissionBadge = "USB Host (On-Demand)",
            permissionDetails = "Uses Android UsbManager bulk endpoints locally over USB-C; never touches the network."
        )

        ToolDestination.PROFILES_ENCYCLOPEDIA -> FeatureGuideEntry(
            title = "Profiles & Tweak Encyclopedia",
            icon = Icons.AutoMirrored.Filled.MenuBook,
            whatItDoes = "Imports and exports versioned .amtprofile JSON packs via Storage Access Framework and includes a searchable offline encyclopedia explaining sysfs nodes, AppOps, and kernel governors in plain English.",
            howToUseSteps = listOf(
                "Export your current animation, DPI, debloat, and rule setup as an .amtprofile file or import a shared pack with Dry-Run Preview.",
                "Search any sysfs path, governor name, or AppOp to understand what it controls before changing it."
            ),
            permissionBadge = "100% Unprivileged • SAF Local",
            permissionDetails = "Reads and writes .amtprofile files solely through user-approved Storage Access Framework pickers."
        )

        ToolDestination.SETTINGS_SECURITY_HUB -> FeatureGuideEntry(
            title = "Settings & Security",
            icon = Icons.Filled.Security,
            whatItDoes = "Centralizes Biometric/PIN & Duress Decoy PIN vault locking, FLAG_SECURE screenshot blocking, USB intrusion alerts, storage retention & Panic Wipe, AES-256-GCM .amtbackup export/restore, local automation, live Logcat, and hardware diagnostic reports.",
            howToUseSteps = listOf(
                "Security & Lock: Enable Biometric/PIN lock, set a separate Duress Decoy PIN that opens an empty vault, or trigger double-confirmed Panic Wipe.",
                "Encrypted Backup: Export or import a single portable AES-256-GCM .amtbackup file via Storage Access Framework.",
                "Diagnostics & Logs: Copy a privacy-safe Hardware & SoC Diagnostic Report, pull live Logcat, or email local crash logs."
            ),
            permissionBadge = "Optional Biometric Hardware",
            permissionDetails = "Biometrics and encryption execute strictly on-device via Android BiometricPrompt and standard JCA AES-256-GCM."
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeatureGuideBottomSheet(
    destination: ToolDestination,
    showInlineGuides: Boolean,
    onToggleInlineGuides: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val entry = FeatureGuideRegistry.guideFor(destination)
    val primary = MaterialTheme.colorScheme.primary

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header: 40dp tinted squircle icon badge + Title + quick Inline Guides toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    PixelIconBadge(icon = entry.icon, tint = primary)
                    Column {
                        Text(
                            text = entry.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Module Guide & Privileges",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Inline",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Switch(
                        checked = showInlineGuides,
                        onCheckedChange = onToggleInlineGuides
                    )
                }
            }

            HorizontalDivider()

            // Section 1: What It Does
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "What It Does",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = primary
                )
                Text(
                    text = entry.whatItDoes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            // Section 2: How to Use It
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "How to Use It",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = primary
                )
                entry.howToUseSteps.forEach { step ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = "•",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = primary
                        )
                        Text(
                            text = step,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Section 3: Permissions & Kernel Access Status Pill
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.06f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VerifiedUser,
                            contentDescription = null,
                            tint = primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Permissions & Kernel Access",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = primary.copy(alpha = 0.15f)
                    ) {
                        Text(
                            text = entry.permissionBadge,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Text(
                        text = entry.permissionDetails,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Button(
                onClick = onDismiss,
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Got It")
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}
