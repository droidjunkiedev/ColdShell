package com.droidjunkie.multitool.core

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import java.util.Locale

data class CameraLensSpec(
    val cameraId: String,
    val facingLabel: String,
    val hardwareLevel: String,
    val sensorSizeMm: String,
    val focalLengthsMm: String,
    val apertures: String,
    val supportsRawDng: Boolean,
    val hasFlash: Boolean
)

object CameraHardwareInspector {
    fun inspectAllCameras(context: Context): List<CameraLensSpec> {
        val manager = context.getSystemService(CameraManager::class.java) ?: return emptyList()
        return runCatching {
            manager.cameraIdList.map { id ->
                val chars = manager.getCameraCharacteristics(id)
                val facing = when (chars.get(CameraCharacteristics.LENS_FACING)) {
                    CameraCharacteristics.LENS_FACING_BACK -> "Rear"
                    CameraCharacteristics.LENS_FACING_FRONT -> "Front"
                    CameraCharacteristics.LENS_FACING_EXTERNAL -> "External"
                    else -> "Unknown"
                }
                val hwLevel = when (chars.get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL)) {
                    CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_3 -> "LEVEL_3"
                    CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_FULL -> "FULL"
                    CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED -> "LIMITED"
                    CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY -> "LEGACY"
                    CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_EXTERNAL -> "EXTERNAL"
                    else -> "UNKNOWN"
                }
                val physicalSize = chars.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
                val sensorMm = if (physicalSize != null) {
                    String.format(Locale.US, "%.2f × %.2f mm", physicalSize.width, physicalSize.height)
                } else {
                    "Unknown"
                }
                val focals = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
                    ?.joinToString(", ") { String.format(Locale.US, "%.2fmm", it) }
                    ?: "N/A"
                val apertures = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES)
                    ?.joinToString(", ") { String.format(Locale.US, "f/%.2f", it) }
                    ?: "N/A"
                val caps = chars.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)
                val supportsRaw = caps?.contains(CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_RAW) == true
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true

                CameraLensSpec(
                    cameraId = id,
                    facingLabel = facing,
                    hardwareLevel = hwLevel,
                    sensorSizeMm = sensorMm,
                    focalLengthsMm = focals,
                    apertures = apertures,
                    supportsRawDng = supportsRaw,
                    hasFlash = hasFlash
                )
            }
        }.onFailure {
            CrashLogger.logError("CameraHardwareInspector", "Failed reading Camera2 characteristics", it)
        }.getOrDefault(emptyList())
    }
}
