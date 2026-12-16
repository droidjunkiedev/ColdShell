package com.droidjunkie.multitool.core

import android.app.Activity
import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.provider.Settings
import android.view.Display
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.Locale

enum class SocFamily(val displayName: String) {
    TENSOR("Google Tensor"),
    SNAPDRAGON("Qualcomm Snapdragon"),
    MEDIATEK("MediaTek Dimensity/Helio"),
    EXYNOS("Samsung Exynos"),
    UNISOC("Unisoc"),
    GENERIC_ARM("Generic ARM")
}

enum class DeviceSkin(val displayName: String) {
    PIXEL_UI("Pixel UI"),
    SAMSUNG_ONE_UI("Samsung One UI"),
    ONEPLUS_OXYGEN_OS("OnePlus OxygenOS"),
    GRAPHENE_OS("GrapheneOS"),
    STOCK_AOSP("Stock Android / AOSP")
}

data class DeviceHardwareProfile(
    val socFamily: SocFamily,
    val deviceSkin: DeviceSkin = DeviceSkin.STOCK_AOSP,
    val socModelLabel: String,
    val manufacturer: String,
    val model: String,
    val deviceDisplayName: String,
    val isGrapheneOS: Boolean = false,
    val osLabel: String = "Android ${Build.VERSION.RELEASE}",
    val hardware: String,
    val boardPlatform: String,
    val cpuPolicies: List<String>,
    val primaryBlockDevice: String,
    val abSlotSuffix: String,
    val usesInitBoot: Boolean,
    val maxRefreshRateHz: Float,
    val hasBatteryCycleSysfs: Boolean,
    val hasChargeStopSysfs: Boolean,
    val hasHbmSysfs: Boolean,
    val modemBoard: String,
    val basebandVersion: String,
    val scannedAtMillis: Long
) {
    val isGoogleTensor: Boolean
        get() = socFamily == SocFamily.TENSOR

    val activeBootPartitionName: String
        get() = if (usesInitBoot) "init_boot" else "boot"
}

object DeviceProfileManager {
    private const val PREFS_NAME = "device_hardware_profile"
    private const val KEY_SCANNED = "scanned"
    private const val KEY_SOC_FAMILY = "soc_family"
    private const val KEY_SOC_MODEL = "soc_model"
    private const val KEY_PLATFORM = "board_platform"
    private const val KEY_POLICIES = "cpu_policies"
    private const val KEY_BLOCK_DEV = "primary_block_dev"
    private const val KEY_SLOT = "ab_slot"
    private const val KEY_INIT_BOOT = "uses_init_boot"
    private const val KEY_MAX_HZ = "max_refresh_rate_hz"
    private const val KEY_DISPLAY_NAME = "device_display_name"
    private const val KEY_IS_GRAPHENE = "is_graphene_os"
    private const val KEY_DEVICE_SKIN = "device_skin"
    private const val KEY_OS_LABEL = "os_label"
    private const val KEY_CYCLE_SYSFS = "has_cycle_sysfs"
    private const val KEY_STOP_SYSFS = "has_stop_sysfs"
    private const val KEY_HBM_SYSFS = "has_hbm_sysfs"
    private const val KEY_MODEM = "modem_board"
    private const val KEY_BASEBAND = "baseband"
    private const val KEY_SCANNED_AT = "scanned_at"

    private val _profile = MutableStateFlow<DeviceHardwareProfile?>(null)
    val profile: StateFlow<DeviceHardwareProfile?> = _profile.asStateFlow()

    fun resolveDeviceDisplayName(context: Context): String {
        val custom = runCatching {
            Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME)
        }.getOrNull()?.trim()
        if (!custom.isNullOrBlank()) return custom
        val mfr = Build.MANUFACTURER.orEmpty().replaceFirstChar {
            if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString()
        }
        val mdl = Build.MODEL.orEmpty()
        return if (mdl.startsWith(mfr, ignoreCase = true)) mdl else "$mfr $mdl".trim()
    }

    fun detectMaxRefreshRateHz(context: Context): Float {
        return runCatching {
            val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
            val display = dm?.getDisplay(Display.DEFAULT_DISPLAY) ?: return@runCatching 60f
            display.supportedModes.maxOfOrNull { it.refreshRate } ?: display.refreshRate
        }.getOrDefault(60f)
    }

    /**
     * Refreshes the cached max refresh rate without re-running the full storage/sysfs scan.
     */
    fun refreshDisplayCapabilities(context: Context): DeviceHardwareProfile {
        val current = ensureInitialized(context)
        val freshHz = detectMaxRefreshRateHz(context)
        val freshName = resolveDeviceDisplayName(context)
        if (freshHz == current.maxRefreshRateHz && freshName == current.deviceDisplayName) {
            return current
        }
        val updated = current.copy(maxRefreshRateHz = freshHz, deviceDisplayName = freshName)
        saveToPrefs(context, updated)
        _profile.value = updated
        return updated
    }

    /**
     * Locks the Activity window to the active display's highest compatible refresh rate mode
     * (e.g., 120Hz/144Hz/165Hz on LTPO panels). On Android 15+ (API 35+), also enables
     * frameRateBoostOnTouchEnabled and preferredRefreshRate hints so LTPO stays locked at peak Hz.
     */
    fun applyPreferredMaxRefreshRate(activity: Activity, lockMax: Boolean): Float {
        return runCatching {
            val display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                activity.display
            } else {
                @Suppress("DEPRECATION")
                activity.windowManager.defaultDisplay
            } ?: return@runCatching 60f

            val allModes = display.supportedModes.toList()
            val current = display.mode
            val sameResBest = allModes
                .filter { it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight }
                .maxByOrNull { it.refreshRate }
            val overallBest = allModes.maxByOrNull { it.refreshRate }
            val bestMode = when {
                sameResBest != null && sameResBest.refreshRate > 60.5f -> sameResBest
                overallBest != null -> overallBest
                else -> sameResBest
            }

            val attrs = activity.window.attributes
            if (lockMax && bestMode != null) {
                attrs.preferredDisplayModeId = bestMode.modeId
                attrs.preferredRefreshRate = bestMode.refreshRate
            } else {
                attrs.preferredDisplayModeId = 0
                attrs.preferredRefreshRate = 0f
            }
            activity.window.attributes = attrs

            if (Build.VERSION.SDK_INT >= 35) {
                runCatching {
                    activity.window.setFrameRateBoostOnTouchEnabled(lockMax)
                }
            }

            overallBest?.refreshRate ?: bestMode?.refreshRate ?: display.refreshRate
        }.getOrElse { e ->
            CrashLogger.logError("DeviceProfileManager", "Failed to apply preferredDisplayModeId", e)
            60f
        }
    }

    /**
     * Builds a clean, privacy-safe hardware & SoC diagnostic report suitable for clipboard export.
     */
    fun buildDiagnosticReport(context: Context, profile: DeviceHardwareProfile): String {
        val socMfr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Build.SOC_MANUFACTURER.orEmpty() else "N/A"
        val socModel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Build.SOC_MODEL.orEmpty() else "N/A"
        val thermalCount = CpuMemoryLab.readThermalZones(maxZones = 64).size
        val recentLogs = CrashLogger.listLogs(context).take(5).map { it.name }
        return buildString {
            appendLine("=== ColdShell Hardware & SoC Diagnostic Report ===")
            appendLine("App Version: v${com.droidjunkie.multitool.BuildConfig.VERSION_NAME} (${com.droidjunkie.multitool.BuildConfig.VERSION_CODE})")
            appendLine("Device: ${profile.deviceDisplayName} (${profile.manufacturer} ${profile.model})")
            appendLine("OS / ROM: ${profile.osLabel} (Android ${Build.VERSION.RELEASE}, API ${Build.VERSION.SDK_INT})")
            if (profile.isGrapheneOS) {
                appendLine("Security Posture: Hardened Vault Mode (GrapheneOS detected)")
            }
            appendLine("SoC Manufacturer / Model: $socMfr / $socModel")
            appendLine("Board Platform / Hardware: ${profile.boardPlatform.ifBlank { "N/A" }} / ${profile.hardware}")
            appendLine("Classified SoC Family: ${profile.socFamily.displayName} (${profile.socModelLabel})")
            appendLine("CPU Policy Clusters: ${profile.cpuPolicies.ifEmpty { listOf("Kernel Protected") }.joinToString(", ")}")
            appendLine("Readable Thermal Zones: ${if (thermalCount == 0 && profile.isGrapheneOS) "Kernel Protected" else thermalCount.toString()}")
            appendLine("Primary Block Device: ${profile.primaryBlockDevice}")
            appendLine("A/B Slot & Boot Layout: slot='${profile.abSlotSuffix.ifBlank { "none" }}', active=${profile.activeBootPartitionName}")
            appendLine("Max Display Refresh Rate: ${kotlin.math.round(profile.maxRefreshRateHz).toInt()} Hz")
            appendLine("Recent Crash Logs: ${if (recentLogs.isEmpty()) "None" else recentLogs.joinToString(", ")}")
        }.trimEnd()
    }

    fun ensureInitialized(context: Context): DeviceHardwareProfile {
        _profile.value?.let { return it }
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_SCANNED, false)) {
            val loaded = loadFromPrefs(prefs)
            _profile.value = loaded
            return loaded
        }
        return scanAndCache(context)
    }

    fun scanAndCache(context: Context): DeviceHardwareProfile {
        return try {
            val manufacturer = Build.MANUFACTURER.orEmpty()
            val model = Build.MODEL.orEmpty()
            val hardware = Build.HARDWARE.orEmpty()
            val socMfr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Build.SOC_MANUFACTURER.orEmpty() else ""
            val socModel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Build.SOC_MODEL.orEmpty() else ""
            val platform = readProp("ro.board.platform")
            val family = classifySocFamily(manufacturer, model, hardware, socMfr, socModel, platform)
            val socLabel = socModel.ifBlank { platform.ifBlank { hardware.ifBlank { family.displayName } } }

            val policies = probeCpuPolicies()
            val blockDev = probePrimaryBlockDevice()
            val slotSuffix = readProp("ro.boot.slot_suffix")
            val usesInitBoot = detectInitBootLayout(slotSuffix)
            val hasCycleSysfs = File("/sys/class/power_supply/battery/cycle_count").exists()
            val hasStopSysfs = findFirstExistingPath(chargeStopCandidatePaths) != null
            val hasHbmSysfs = findFirstExistingPath(hbmCandidatePaths) != null
            val modemBoard = readProp("ril.modem.board").ifBlank { readProp("gsm.version.ril-impl") }.ifBlank { "Unknown" }
            val baseband = Build.getRadioVersion()?.takeIf { it.isNotBlank() } ?: readProp("gsm.version.baseband").ifBlank { "Unavailable" }
            val maxHz = detectMaxRefreshRateHz(context)
            val displayName = resolveDeviceDisplayName(context)
            val isGraphene = detectGrapheneOS(context)
            val skin = classifyDeviceSkin(
                isGrapheneOS = isGraphene,
                manufacturer = manufacturer,
                brand = Build.BRAND.orEmpty(),
                oneUiProp = readProp("ro.build.version.oneui"),
                oxygenProp = readProp("ro.oxygen.version").ifBlank { readProp("ro.oplus.version") }
            )
            val osLabel = if (isGraphene) "GrapheneOS" else "Android ${Build.VERSION.RELEASE}"

            val result = DeviceHardwareProfile(
                socFamily = family,
                deviceSkin = skin,
                socModelLabel = socLabel,
                manufacturer = manufacturer,
                model = model,
                deviceDisplayName = displayName,
                isGrapheneOS = isGraphene,
                osLabel = osLabel,
                hardware = hardware,
                boardPlatform = platform,
                cpuPolicies = policies,
                primaryBlockDevice = blockDev,
                abSlotSuffix = slotSuffix,
                usesInitBoot = usesInitBoot,
                maxRefreshRateHz = maxHz,
                hasBatteryCycleSysfs = hasCycleSysfs,
                hasChargeStopSysfs = hasStopSysfs,
                hasHbmSysfs = hasHbmSysfs,
                modemBoard = modemBoard,
                basebandVersion = baseband,
                scannedAtMillis = System.currentTimeMillis()
            )
            saveToPrefs(context, result)
            _profile.value = result
            result
        } catch (e: Exception) {
            CrashLogger.logError("DeviceProfileManager", "Hardware auto-profiler failed", e)
            val isGraphene = runCatching { detectGrapheneOS(context) }.getOrDefault(false)
            val fallbackSkin = classifyDeviceSkin(
                isGrapheneOS = isGraphene,
                manufacturer = Build.MANUFACTURER.orEmpty(),
                brand = Build.BRAND.orEmpty(),
                oneUiProp = "",
                oxygenProp = ""
            )
            val fallback = DeviceHardwareProfile(
                socFamily = SocFamily.GENERIC_ARM,
                deviceSkin = fallbackSkin,
                socModelLabel = Build.HARDWARE.orEmpty(),
                manufacturer = Build.MANUFACTURER.orEmpty(),
                model = Build.MODEL.orEmpty(),
                deviceDisplayName = resolveDeviceDisplayName(context),
                isGrapheneOS = isGraphene,
                osLabel = if (isGraphene) "GrapheneOS" else "Android ${Build.VERSION.RELEASE}",
                hardware = Build.HARDWARE.orEmpty(),
                boardPlatform = "",
                cpuPolicies = emptyList(),
                primaryBlockDevice = "sda",
                abSlotSuffix = "",
                usesInitBoot = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU,
                maxRefreshRateHz = 60f,
                hasBatteryCycleSysfs = false,
                hasChargeStopSysfs = false,
                hasHbmSysfs = false,
                modemBoard = "Unknown",
                basebandVersion = "Unavailable",
                scannedAtMillis = System.currentTimeMillis()
            )
            _profile.value = fallback
            fallback
        }
    }

    private val grapheneSystemPackages = listOf(
        "app.grapheneos.apps",
        "app.grapheneos.info",
        "app.grapheneos.networklocation",
        "app.grapheneos.gmscompat"
    )

    fun detectGrapheneOS(context: Context): Boolean {
        val display = Build.DISPLAY.orEmpty()
        val fingerprint = Build.FINGERPRINT.orEmpty()
        val propDisplay = readProp("ro.build.display.id")
        val propFlavor = readProp("ro.build.flavor")

        val installedMatches = grapheneSystemPackages.filter { pkg ->
            runCatching {
                context.packageManager.getPackageInfo(pkg, 0)
                true
            }.getOrDefault(false)
        }.toSet()

        return classifyGrapheneOsSignals(
            display = display,
            fingerprint = fingerprint,
            propDisplayId = propDisplay,
            propFlavor = propFlavor,
            presentPackages = installedMatches
        )
    }

    internal fun classifyGrapheneOsSignals(
        display: String,
        fingerprint: String,
        propDisplayId: String,
        propFlavor: String,
        presentPackages: Set<String>
    ): Boolean {
        val buildCombined = "$display $fingerprint $propDisplayId $propFlavor".lowercase(Locale.US)
        if (buildCombined.contains("grapheneos")) return true
        return presentPackages.any { it in grapheneSystemPackages }
    }

    internal fun classifyDeviceSkin(
        isGrapheneOS: Boolean,
        manufacturer: String,
        brand: String,
        oneUiProp: String,
        oxygenProp: String
    ): DeviceSkin {
        if (isGrapheneOS) return DeviceSkin.GRAPHENE_OS
        val mfr = manufacturer.lowercase(Locale.US)
        val br = brand.lowercase(Locale.US)
        return when {
            mfr.contains("samsung") || br.contains("samsung") || oneUiProp.isNotBlank() -> DeviceSkin.SAMSUNG_ONE_UI
            mfr.contains("oneplus") || br.contains("oneplus") || oxygenProp.isNotBlank() -> DeviceSkin.ONEPLUS_OXYGEN_OS
            mfr.contains("google") || br.contains("google") -> DeviceSkin.PIXEL_UI
            else -> DeviceSkin.STOCK_AOSP
        }
    }

    internal fun classifySocFamily(
        manufacturer: String,
        model: String,
        hardware: String,
        socManufacturer: String,
        socModel: String,
        boardPlatform: String
    ): SocFamily {
        val combined = listOf(manufacturer, model, hardware, socManufacturer, socModel, boardPlatform)
            .joinToString(" ")
            .lowercase()

        val platformLower = boardPlatform.lowercase()
        val socLower = socModel.lowercase()
        val socFields = "$platformLower $socLower ${hardware.lowercase()} ${socManufacturer.lowercase()}"

        val tensorTokens = listOf(
            "tensor", "gs101", "gs201", "zuma", "zumapro", "laguna",
            "oriole", "raven", "bluejay", "panther", "cheetah", "lynx",
            "shiba", "husky", "akita", "tokay", "caiman", "komodo", "comet"
        )
        if (tensorTokens.any { Regex("""\b${Regex.escape(it)}\b""").containsMatchIn(combined) } ||
            combined.contains("tensor")
        ) {
            return SocFamily.TENSOR
        }

        val snapdragonExactTokens = listOf(
            "qcom", "qualcomm", "snapdragon", "kalama", "pineapple", "sun", "taro", "lahaina", "kona"
        )
        if (snapdragonExactTokens.any { Regex("""\b${Regex.escape(it)}\b""").containsMatchIn(socFields) } ||
            Regex("""\b(?:sm|sdm|msm|apq)\d+""").containsMatchIn(socFields)
        ) {
            return SocFamily.SNAPDRAGON
        }

        if (combined.contains("mediatek") || combined.contains("dimensity") || combined.contains("helio") ||
            Regex("""\bmt\d{4}""").containsMatchIn(socFields)
        ) {
            return SocFamily.MEDIATEK
        }

        if (combined.contains("exynos") || platformLower.startsWith("s5e") ||
            platformLower.startsWith("universal") || hardware.lowercase().startsWith("samsungexynos")
        ) {
            return SocFamily.EXYNOS
        }

        if (combined.contains("unisoc") || combined.contains("spreadtrum") || platformLower.startsWith("ums")) {
            return SocFamily.UNISOC
        }

        return SocFamily.GENERIC_ARM
    }

    val chargeStopCandidatePaths = listOf(
        "/sys/devices/platform/google,charger/charge_stop_level",
        "/sys/class/power_supply/battery/charge_control_limit",
        "/sys/class/power_supply/battery/input_suspend"
    )

    val hbmCandidatePaths = listOf(
        "/sys/class/backlight/panel0-backlight/hbm_mode",
        "/sys/devices/platform/exynos-drm/primary-panel/hbm_mode",
        "/sys/class/drm/card0-DSI-1/hbm_mode"
    )

    fun readSysfsText(path: String): String? {
        return runCatching {
            val f = File(path)
            if (f.exists() && f.canRead()) f.readText().trim() else null
        }.getOrNull()
    }

    fun findFirstExistingPath(paths: List<String>): String? = paths.firstOrNull { File(it).exists() }

    private fun probeCpuPolicies(): List<String> {
        return runCatching {
            val dir = File("/sys/devices/system/cpu/cpufreq")
            dir.listFiles { f -> f.isDirectory && f.name.startsWith("policy") }
                ?.map { it.name }
                ?.sortedBy { it.removePrefix("policy").toIntOrNull() ?: 99 }
                .orEmpty()
        }.getOrDefault(emptyList())
    }

    private fun probePrimaryBlockDevice(): String {
        val candidates = listOf("sda", "nvme0n1", "mmcblk0")
        return candidates.firstOrNull { File("/sys/block/$it/queue/scheduler").exists() } ?: "sda"
    }

    private fun detectInitBootLayout(slotSuffix: String): Boolean {
        val suffix = slotSuffix.ifBlank { "" }
        val initBootNode = File("/dev/block/by-name/init_boot$suffix")
        if (initBootNode.exists()) return true
        // Android 13+ launch devices (API 33+) with GKI 2.0 use init_boot for Magisk/ramdisk
        val firstApi = readProp("ro.product.first_api_level").toIntOrNull() ?: 0
        return firstApi >= 33
    }

    private fun readProp(key: String): String {
        return runCatching {
            val cls = Class.forName("android.os.SystemProperties")
            val method = cls.getMethod("get", String::class.java)
            (method.invoke(null, key) as? String)?.trim().orEmpty()
        }.getOrDefault("")
    }

    private fun saveToPrefs(context: Context, p: DeviceHardwareProfile) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().apply {
            putBoolean(KEY_SCANNED, true)
            putString(KEY_SOC_FAMILY, p.socFamily.name)
            putString(KEY_SOC_MODEL, p.socModelLabel)
            putString(KEY_PLATFORM, p.boardPlatform)
            putString(KEY_POLICIES, p.cpuPolicies.joinToString(","))
            putString(KEY_BLOCK_DEV, p.primaryBlockDevice)
            putString(KEY_SLOT, p.abSlotSuffix)
            putBoolean(KEY_INIT_BOOT, p.usesInitBoot)
            putFloat(KEY_MAX_HZ, p.maxRefreshRateHz)
            putString(KEY_DISPLAY_NAME, p.deviceDisplayName)
            putBoolean(KEY_IS_GRAPHENE, p.isGrapheneOS)
            putString(KEY_DEVICE_SKIN, p.deviceSkin.name)
            putString(KEY_OS_LABEL, p.osLabel)
            putBoolean(KEY_CYCLE_SYSFS, p.hasBatteryCycleSysfs)
            putBoolean(KEY_STOP_SYSFS, p.hasChargeStopSysfs)
            putBoolean(KEY_HBM_SYSFS, p.hasHbmSysfs)
            putString(KEY_MODEM, p.modemBoard)
            putString(KEY_BASEBAND, p.basebandVersion)
            putLong(KEY_SCANNED_AT, p.scannedAtMillis)
        }.apply()
    }

    private fun loadFromPrefs(prefs: android.content.SharedPreferences): DeviceHardwareProfile {
        val family = runCatching {
            SocFamily.valueOf(prefs.getString(KEY_SOC_FAMILY, SocFamily.GENERIC_ARM.name) ?: SocFamily.GENERIC_ARM.name)
        }.getOrDefault(SocFamily.GENERIC_ARM)

        val fallbackName = "${Build.MANUFACTURER.orEmpty().replaceFirstChar { it.uppercase() }} ${Build.MODEL.orEmpty()}".trim()
        val isGraphene = prefs.getBoolean(KEY_IS_GRAPHENE, false)
        val skin = runCatching {
            DeviceSkin.valueOf(prefs.getString(KEY_DEVICE_SKIN, null) ?: if (isGraphene) DeviceSkin.GRAPHENE_OS.name else DeviceSkin.STOCK_AOSP.name)
        }.getOrDefault(if (isGraphene) DeviceSkin.GRAPHENE_OS else DeviceSkin.STOCK_AOSP)
        val defaultOs = if (isGraphene) "GrapheneOS" else "Android ${Build.VERSION.RELEASE}"
        return DeviceHardwareProfile(
            socFamily = family,
            deviceSkin = skin,
            socModelLabel = prefs.getString(KEY_SOC_MODEL, family.displayName) ?: family.displayName,
            manufacturer = Build.MANUFACTURER.orEmpty(),
            model = Build.MODEL.orEmpty(),
            deviceDisplayName = prefs.getString(KEY_DISPLAY_NAME, fallbackName) ?: fallbackName,
            isGrapheneOS = isGraphene,
            osLabel = prefs.getString(KEY_OS_LABEL, defaultOs) ?: defaultOs,
            hardware = Build.HARDWARE.orEmpty(),
            boardPlatform = prefs.getString(KEY_PLATFORM, "") ?: "",
            cpuPolicies = (prefs.getString(KEY_POLICIES, "") ?: "").split(",").filter { it.isNotBlank() },
            primaryBlockDevice = prefs.getString(KEY_BLOCK_DEV, "sda") ?: "sda",
            abSlotSuffix = prefs.getString(KEY_SLOT, "") ?: "",
            usesInitBoot = prefs.getBoolean(KEY_INIT_BOOT, false),
            maxRefreshRateHz = prefs.getFloat(KEY_MAX_HZ, 60f),
            hasBatteryCycleSysfs = prefs.getBoolean(KEY_CYCLE_SYSFS, false),
            hasChargeStopSysfs = prefs.getBoolean(KEY_STOP_SYSFS, false),
            hasHbmSysfs = prefs.getBoolean(KEY_HBM_SYSFS, false),
            modemBoard = prefs.getString(KEY_MODEM, "Unknown") ?: "Unknown",
            basebandVersion = prefs.getString(KEY_BASEBAND, "Unavailable") ?: "Unavailable",
            scannedAtMillis = prefs.getLong(KEY_SCANNED_AT, System.currentTimeMillis())
        )
    }
}
