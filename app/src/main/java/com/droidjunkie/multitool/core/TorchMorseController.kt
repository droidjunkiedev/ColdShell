package com.droidjunkie.multitool.core

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import kotlinx.coroutines.delay

object TorchMorseController {
    private val morseMap = mapOf(
        'A' to ".-", 'B' to "-...", 'C' to "-.-.", 'D' to "-..", 'E' to ".",
        'F' to "..-.", 'G' to "--.", 'H' to "....", 'I' to "..", 'J' to ".---",
        'K' to "-.-", 'L' to ".-..", 'M' to "--", 'N' to "-.", 'O' to "---",
        'P' to ".--.", 'Q' to "--.-", 'R' to ".-.", 'S' to "...", 'T' to "-",
        'U' to "..-", 'V' to "...-", 'W' to ".--", 'X' to "-..-", 'Y' to "-.--",
        'Z' to "--..",
        '0' to "-----", '1' to ".----", '2' to "..---", '3' to "...--", '4' to "....-",
        '5' to ".....", '6' to "-....", '7' to "--...", '8' to "---..", '9' to "----."
    )

    fun textToMorse(input: String): String {
        return input.uppercase().trim().split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
            .joinToString(" / ") { word ->
                word.mapNotNull { morseMap[it] }.joinToString(" ")
            }
    }

    fun findFlashCameraId(context: Context): String? {
        val manager = context.getSystemService(CameraManager::class.java) ?: return null
        return runCatching {
            manager.cameraIdList.firstOrNull { id ->
                val chars = manager.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val isBack = chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
                hasFlash && isBack
            } ?: manager.cameraIdList.firstOrNull { id ->
                manager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull()
    }

    fun setTorch(context: Context, enabled: Boolean): Boolean {
        val manager = context.getSystemService(CameraManager::class.java) ?: return false
        val camId = findFlashCameraId(context) ?: return false
        return runCatching {
            manager.setTorchMode(camId, enabled)
            true
        }.getOrDefault(false)
    }

    /**
     * Transmits Morse text via hardware camera torch. Respects coroutine cancellation and always
     * shuts off the torch in `finally`.
     */
    suspend fun transmitMorse(
        context: Context,
        text: String,
        unitMs: Long = 160L,
        onProgressSymbol: (String) -> Unit = {}
    ) {
        val encoded = textToMorse(text)
        if (encoded.isBlank()) return
        try {
            var i = 0
            while (i < encoded.length) {
                when (val ch = encoded[i]) {
                    '.' -> {
                        onProgressSymbol("·")
                        setTorch(context, true)
                        delay(unitMs)
                        setTorch(context, false)
                        delay(unitMs)
                    }
                    '-' -> {
                        onProgressSymbol("—")
                        setTorch(context, true)
                        delay(unitMs * 3)
                        setTorch(context, false)
                        delay(unitMs)
                    }
                    '/' -> {
                        onProgressSymbol("/")
                        delay(unitMs * 4)
                    }
                    ' ' -> {
                        delay(unitMs * 2)
                    }
                    else -> Unit
                }
                i++
            }
        } finally {
            setTorch(context, false)
            onProgressSymbol("")
        }
    }
}
