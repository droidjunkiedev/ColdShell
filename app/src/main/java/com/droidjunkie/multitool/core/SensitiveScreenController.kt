package com.droidjunkie.multitool.core

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicInteger

/**
 * Reference-counted tracker for temporarily sensitive overlays (unmasked keybox.xml,
 * .amtbackup passphrase dialogs, PIN prompts) so MainActivity applies FLAG_SECURE only while
 * a sensitive view is actively visible and clears it immediately afterwards.
 */
object SensitiveScreenController {
    private val activeCount = AtomicInteger(0)
    private val _isSensitiveVisible = MutableStateFlow(false)
    val isSensitiveVisible: StateFlow<Boolean> = _isSensitiveVisible.asStateFlow()

    fun acquire() {
        val count = activeCount.incrementAndGet()
        _isSensitiveVisible.value = count > 0
    }

    fun release() {
        val count = activeCount.updateAndGet { cur -> (cur - 1).coerceAtLeast(0) }
        _isSensitiveVisible.value = count > 0
    }
}

@Composable
fun ProtectSensitiveContent(active: Boolean = true) {
    DisposableEffect(active) {
        if (active) SensitiveScreenController.acquire()
        onDispose {
            if (active) SensitiveScreenController.release()
        }
    }
}
