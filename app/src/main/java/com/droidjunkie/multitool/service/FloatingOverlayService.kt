package com.droidjunkie.multitool.service

import android.annotation.SuppressLint
import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Choreographer
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import com.droidjunkie.multitool.core.CpuMemoryLab
import com.droidjunkie.multitool.core.CrashLogger
import com.droidjunkie.multitool.core.DeviceDiagnostics
import com.droidjunkie.multitool.diagnostics.DeepDiagnosticsEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import kotlin.math.abs

/**
 * Draggable Floating Live Telemetry HUD & Broken-Button Rescue Overlay.
 * Displays live Choreographer Hz, peak CPU cluster MHz, charging wattage, battery temp,
 * and 5G/LTE band, with tap-to-toggle quick rescue controls (Home, Vol+, Vol-, Close).
 */
class FloatingOverlayService : Service() {

    private var windowManager: WindowManager? = null
    private var rootContainer: LinearLayout? = null
    private var hudTextView: TextView? = null
    private var rescueBar: LinearLayout? = null
    private val handler = Handler(Looper.getMainLooper())

    private var frameCount = 0
    private var lastFpsWindowNanos = 0L
    private var currentFps = 0

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!runningFlow.value) return
            if (lastFpsWindowNanos == 0L) lastFpsWindowNanos = frameTimeNanos
            frameCount++
            val elapsed = frameTimeNanos - lastFpsWindowNanos
            if (elapsed >= 1_000_000_000L) {
                currentFps = ((frameCount * 1_000_000_000L) / elapsed).toInt().coerceAtLeast(1)
                frameCount = 0
                lastFpsWindowNanos = frameTimeNanos
            }
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    private val telemetryRunnable = object : Runnable {
        override fun run() {
            if (!runningFlow.value) return
            runCatching {
                val battery = DeviceDiagnostics.readBatteryTelemetry(applicationContext)
                val watts = (battery.voltageMv / 1000.0) * (abs(battery.currentMa) / 1000.0)
                val sign = if (battery.currentMa >= 0f) "+" else "-"
                val peakMhz = CpuMemoryLab.readPerCoreClocks().maxOfOrNull { it.currentMhz } ?: 0
                val cpuStr = if (peakMhz > 0) "${peakMhz}MHz" else "Protected"
                val radio = DeepDiagnosticsEngine.readCellularRadioSnapshot(applicationContext)
                val radioTag = when {
                    radio.networkType.contains("5G") -> "5G"
                    radio.networkType.contains("LTE") -> "LTE"
                    else -> "OFFLINE"
                }

                hudTextView?.text = String.format(
                    Locale.US,
                    "%dHz | %s | %.1f°C | %s%.1fW | %s",
                    currentFps,
                    cpuStr,
                    battery.tempCelsius,
                    sign,
                    watts,
                    radioTag
                )
            }.onFailure {
                CrashLogger.logError("TelemetryHud", "HUD telemetry tick failed", it)
            }
            handler.postDelayed(this, 1200L)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate() {
        super.onCreate()
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        try {
            val wm = getSystemService(WINDOW_SERVICE) as WindowManager
            windowManager = wm

            val bg = GradientDrawable().apply {
                setColor(Color.parseColor("#EB070A0F"))
                cornerRadius = 36f
                setStroke(2, Color.parseColor("#00E676"))
            }

            val container = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = bg
                setPadding(24, 14, 24, 14)
            }

            val tv = TextView(this).apply {
                text = "HUD Ready"
                setTextColor(Color.parseColor("#00E676"))
                textSize = 11f
                typeface = Typeface.MONOSPACE
            }

            val actionsRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                visibility = View.GONE
                setPadding(0, 10, 0, 0)
            }

            fun makeChip(label: String, onClick: () -> Unit): TextView {
                return TextView(this).apply {
                    text = label
                    setTextColor(Color.parseColor("#F1F5F9"))
                    textSize = 10.5f
                    typeface = Typeface.MONOSPACE
                    setPadding(16, 8, 16, 8)
                    val chipBg = GradientDrawable().apply {
                        setColor(Color.parseColor("#19202C"))
                        cornerRadius = 20f
                    }
                    background = chipBg
                    setOnClickListener { runCatching { onClick() } }
                }
            }

            val audioMgr = getSystemService(AUDIO_SERVICE) as? AudioManager
            actionsRow.addView(makeChip("HOME") {
                startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            })
            actionsRow.addView(makeChip("VOL+") {
                audioMgr?.adjustVolume(AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
            })
            actionsRow.addView(makeChip("VOL-") {
                audioMgr?.adjustVolume(AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
            })
            actionsRow.addView(makeChip("CLOSE") { stopSelf() })

            container.addView(tv)
            container.addView(actionsRow)

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = 24
                y = 140
            }

            var startX = 0
            var startY = 0
            var touchX = 0f
            var touchY = 0f
            var moved = false
            tv.setOnTouchListener { _, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        startX = params.x
                        startY = params.y
                        touchX = event.rawX
                        touchY = event.rawY
                        moved = false
                        true
                    }

                    MotionEvent.ACTION_MOVE -> {
                        val dx = (event.rawX - touchX).toInt()
                        val dy = (event.rawY - touchY).toInt()
                        if (abs(dx) > 6 || abs(dy) > 6) moved = true
                        params.x = startX + dx
                        params.y = startY + dy
                        runCatching { wm.updateViewLayout(container, params) }
                        true
                    }

                    MotionEvent.ACTION_UP -> {
                        if (!moved) {
                            actionsRow.visibility = if (actionsRow.visibility == View.VISIBLE) View.GONE else View.VISIBLE
                            runCatching { wm.updateViewLayout(container, params) }
                        }
                        true
                    }

                    else -> false
                }
            }

            wm.addView(container, params)
            rootContainer = container
            hudTextView = tv
            rescueBar = actionsRow
            _running.value = true
            Choreographer.getInstance().postFrameCallback(frameCallback)
            handler.post(telemetryRunnable)
        } catch (e: Exception) {
            CrashLogger.logError("TelemetryHud", "Failed to start floating HUD", e)
            stopSelf()
        }
    }

    override fun onDestroy() {
        _running.value = false
        handler.removeCallbacks(telemetryRunnable)
        runCatching { Choreographer.getInstance().removeFrameCallback(frameCallback) }
        rootContainer?.let { v -> runCatching { windowManager?.removeView(v) } }
        rootContainer = null
        hudTextView = null
        rescueBar = null
        super.onDestroy()
    }

    companion object {
        private val _running = MutableStateFlow(false)
        val runningFlow: StateFlow<Boolean> = _running.asStateFlow()

        fun start(context: android.content.Context) {
            runCatching {
                context.startService(Intent(context, FloatingOverlayService::class.java))
            }
        }

        fun stop(context: android.content.Context) {
            runCatching {
                context.stopService(Intent(context, FloatingOverlayService::class.java))
            }
        }
    }
}
