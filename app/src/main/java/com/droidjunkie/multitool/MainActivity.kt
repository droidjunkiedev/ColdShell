package com.droidjunkie.multitool

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.display.DisplayManager
import android.hardware.usb.UsbManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.droidjunkie.multitool.core.CatcherStateManager
import com.droidjunkie.multitool.core.CpuMemoryLab
import com.droidjunkie.multitool.core.CrashLogger
import com.droidjunkie.multitool.core.DeviceHardwareProfile
import com.droidjunkie.multitool.core.DeviceProfileManager
import com.droidjunkie.multitool.core.LocaleHelper
import com.droidjunkie.multitool.core.RetentionWorker
import com.droidjunkie.multitool.core.SensitiveScreenController
import com.droidjunkie.multitool.core.StorageManager
import com.droidjunkie.multitool.data.PreferencesManager
import com.droidjunkie.multitool.service.QuickTileActions
import com.droidjunkie.multitool.ui.screens.BrandSplashOverlay
import com.droidjunkie.multitool.ui.screens.FirstLaunchWelcomeWizard
import com.droidjunkie.multitool.ui.screens.IncomingAction
import com.droidjunkie.multitool.ui.screens.MultiToolApp
import com.droidjunkie.multitool.ui.theme.AndroidMultiToolTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    private lateinit var preferencesManager: PreferencesManager
    private var incomingAction by mutableStateOf<IncomingAction?>(null)
    private var isLocked by mutableStateOf(false)
    private var isDecoyMode by mutableStateOf(false)
    private var keepScreenOn by mutableStateOf(false)
    private var hardwareProfile by mutableStateOf<DeviceHardwareProfile?>(null)
    private var showBrandSplash by mutableStateOf(true)
    private var lastBackgroundedMillis: Long = 0L
    private var usbReceiverRegistered = false
    private var displayListenerRegistered = false

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = Unit
        override fun onDisplayRemoved(displayId: Int) = Unit
        override fun onDisplayChanged(displayId: Int) {
            if (displayId == Display.DEFAULT_DISPLAY && ::preferencesManager.isInitialized) {
                DeviceProfileManager.applyPreferredMaxRefreshRate(
                    this@MainActivity,
                    preferencesManager.current.lockMaxRefreshRate
                )
                hardwareProfile = DeviceProfileManager.refreshDisplayCapabilities(this@MainActivity)
            }
        }
    }

    private val usbIntrusionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (!::preferencesManager.isInitialized) return
            val prefs = preferencesManager.current
            if (!prefs.usbIntrusionAlertEnabled) return

            val triggered = when (intent.action) {
                UsbManager.ACTION_USB_DEVICE_ATTACHED -> true
                ACTION_USB_STATE -> intent.getBooleanExtra("connected", false)
                else -> false
            }
            if (!triggered) return

            runCatching {
                val tg = ToneGenerator(AudioManager.STREAM_ALARM, 90)
                tg.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 350)
            }
            Toast.makeText(
                this@MainActivity,
                "USB Intrusion Alert: USB connection detected!",
                Toast.LENGTH_LONG
            ).show()
            if (prefs.biometricLockEnabled) {
                isDecoyMode = false
                isLocked = true
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        CrashLogger.init(this)
        CatcherStateManager.syncState(this)
        enableEdgeToEdge()

        preferencesManager = PreferencesManager.getInstance(this)
        val initialPrefs = preferencesManager.current
        if (initialPrefs.appLanguageTag.isNotBlank()) {
            LocaleHelper.applyLanguageTag(initialPrefs.appLanguageTag)
        } else if (!initialPrefs.onboardingCompleted) {
            val detected = LocaleHelper.detectSystemLanguage()
            preferencesManager.update { it.copy(appLanguageTag = detected.tag) }
            LocaleHelper.applyLanguageTag(detected.tag)
        }

        // Auto-lock highest compatible refresh rate (e.g., 120Hz/144Hz/165Hz) before UI renders
        DeviceProfileManager.applyPreferredMaxRefreshRate(this, initialPrefs.lockMaxRefreshRate)
        val detectedProfile = DeviceProfileManager.ensureInitialized(this)
        hardwareProfile = detectedProfile

        lifecycleScope.launch(Dispatchers.IO) {
            StorageManager.purgeOldCacheFiles(applicationContext)
        }

        RetentionWorker.schedulePeriodic(this)
        handleIncomingIntent(intent)

        if (initialPrefs.onboardingCompleted && initialPrefs.biometricLockEnabled) {
            isLocked = true
        }

        registerUsbReceiverIfNeeded()
        registerDisplayListenerIfNeeded()

        setContent {
            val prefs by preferencesManager.state.collectAsStateWithLifecycle()
            val sensitiveVisible by SensitiveScreenController.isSensitiveVisible.collectAsStateWithLifecycle()
            val activeProfile = hardwareProfile ?: DeviceProfileManager.ensureInitialized(this@MainActivity)

            LaunchedEffect(Unit) {
                delay(420L)
                showBrandSplash = false
            }
            LaunchedEffect(prefs.lockMaxRefreshRate) {
                DeviceProfileManager.applyPreferredMaxRefreshRate(this@MainActivity, prefs.lockMaxRefreshRate)
            }
            // Dynamic FLAG_SECURE: only active when user explicitly disables screenshots, or while lock/sensitive overlay is visible.
            LaunchedEffect(prefs.allowScreenshots, isLocked, sensitiveVisible) {
                applyFlagSecure(!prefs.allowScreenshots || isLocked || sensitiveVisible)
            }
            LaunchedEffect(keepScreenOn) {
                applyKeepScreenOn(keepScreenOn)
            }
            LaunchedEffect(isLocked, showBrandSplash, prefs.onboardingCompleted) {
                if (isLocked && !showBrandSplash && prefs.onboardingCompleted) {
                    promptBiometricUnlock()
                }
            }

            AndroidMultiToolTheme(preferences = prefs) {
                when {
                    showBrandSplash -> BrandSplashOverlay()

                    !prefs.onboardingCompleted -> FirstLaunchWelcomeWizard(
                        preferencesManager = preferencesManager,
                        preferences = prefs,
                        hardwareProfile = activeProfile,
                        onCompleted = {
                            isLocked = false
                        }
                    )

                    else -> MultiToolApp(
                        preferencesManager = preferencesManager,
                        preferences = prefs,
                        hardwareProfile = activeProfile,
                        onHardwareRescanned = { updated -> hardwareProfile = updated },
                        isLocked = isLocked,
                        isDecoyMode = isDecoyMode,
                        onRequestBiometricUnlock = { promptBiometricUnlock() },
                        onUnlockVaultNormal = {
                            isDecoyMode = false
                            isLocked = false
                            lastBackgroundedMillis = 0L
                        },
                        onUnlockAsDecoy = {
                            isDecoyMode = true
                            isLocked = false
                            lastBackgroundedMillis = 0L
                        },
                        keepScreenOn = keepScreenOn,
                        onToggleKeepScreenOn = { keepScreenOn = it },
                        incomingAction = incomingAction,
                        onConsumeIncomingAction = { incomingAction = null }
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val prefs = preferencesManager.current
        if (prefs.onboardingCompleted && prefs.biometricLockEnabled && lastBackgroundedMillis > 0L) {
            val elapsed = System.currentTimeMillis() - lastBackgroundedMillis
            if (elapsed >= prefs.lockTimeout.millis) {
                isLocked = true
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::preferencesManager.isInitialized) {
            DeviceProfileManager.applyPreferredMaxRefreshRate(
                this,
                preferencesManager.current.lockMaxRefreshRate
            )
            hardwareProfile = DeviceProfileManager.refreshDisplayCapabilities(this)
        }
    }

    override fun onStop() {
        super.onStop()
        lastBackgroundedMillis = System.currentTimeMillis()
    }

    override fun onDestroy() {
        if (usbReceiverRegistered) {
            runCatching { unregisterReceiver(usbIntrusionReceiver) }
            usbReceiverRegistered = false
        }
        if (displayListenerRegistered) {
            runCatching {
                val dm = getSystemService(DISPLAY_SERVICE) as? DisplayManager
                dm?.unregisterDisplayListener(displayListener)
            }
            displayListenerRegistered = false
        }
        super.onDestroy()
    }

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (::preferencesManager.isInitialized &&
            preferencesManager.current.autoTrimOnLowRam &&
            level >= TRIM_MEMORY_BACKGROUND
        ) {
            CpuMemoryLab.triggerLocalMemoryTrim()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun registerUsbReceiverIfNeeded() {
        if (usbReceiverRegistered) return
        runCatching {
            val filter = IntentFilter().apply {
                addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
                addAction(ACTION_USB_STATE)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(usbIntrusionReceiver, filter, RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                registerReceiver(usbIntrusionReceiver, filter)
            }
            usbReceiverRegistered = true
        }.onFailure {
            CrashLogger.logError("UsbIntrusion", "Failed to register USB receiver", it)
        }
    }

    private fun registerDisplayListenerIfNeeded() {
        if (displayListenerRegistered) return
        runCatching {
            val dm = getSystemService(DISPLAY_SERVICE) as? DisplayManager ?: return
            dm.registerDisplayListener(displayListener, Handler(Looper.getMainLooper()))
            displayListenerRegistered = true
        }.onFailure {
            CrashLogger.logError("DisplayListener", "Failed to register display listener", it)
        }
    }

    private fun applyFlagSecure(enabled: Boolean) {
        if (enabled) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    private fun applyKeepScreenOn(enabled: Boolean) {
        if (enabled) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    private fun promptBiometricUnlock() {
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_WEAK or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        val status = BiometricManager.from(this).canAuthenticate(authenticators)
        if (status != BiometricManager.BIOMETRIC_SUCCESS) {
            if (preferencesManager.current.vaultPinHash.isEmpty()) {
                isDecoyMode = false
                isLocked = false
            }
            return
        }

        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    isDecoyMode = false
                    isLocked = false
                    lastBackgroundedMillis = 0L
                }
            }
        )

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock ColdShell")
            .setSubtitle("Verify identity to open your offline privacy workbench")
            .setAllowedAuthenticators(authenticators)
            .build()

        prompt.authenticate(promptInfo)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return

        val tileAction = intent.getStringExtra(QuickTileActions.EXTRA_TILE_ACTION)
        if (!tileAction.isNullOrBlank()) {
            incomingAction = IncomingAction.QuickTile(tileAction)
            return
        }

        val shortcutAction = intent.getStringExtra(EXTRA_SHORTCUT_ACTION)
        if (!shortcutAction.isNullOrBlank()) {
            incomingAction = IncomingAction.LauncherShortcut(shortcutAction)
            return
        }

        if (intent.action == Intent.ACTION_VIEW) {
            val dataUri = intent.data
            if (dataUri != null) {
                incomingAction = IncomingAction.ViewMediaOrFile(dataUri, intent.type)
                return
            }
        }

        if (intent.action != Intent.ACTION_SEND) return
        val mimeType = intent.type ?: return

        when {
            mimeType.startsWith("text/") -> {
                val text = intent.getStringExtra(Intent.EXTRA_TEXT)
                if (!text.isNullOrBlank()) {
                    incomingAction = IncomingAction.SharedText(text)
                }
            }

            mimeType.startsWith("image/") -> {
                val uri = IntentCompat.getParcelableExtra(
                    intent,
                    Intent.EXTRA_STREAM,
                    Uri::class.java
                )
                if (uri != null) {
                    incomingAction = IncomingAction.SharedImage(uri)
                }
            }
        }
    }

    companion object {
        const val EXTRA_SHORTCUT_ACTION = "com.droidjunkie.multitool.EXTRA_SHORTCUT_ACTION"
        private const val ACTION_USB_STATE = "android.hardware.usb.action.USB_STATE"
    }
}
