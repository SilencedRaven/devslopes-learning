package com.silencedraven.nightfall

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.FrameLayout
import android.widget.TextClock
import android.widget.TextView

class NightfallAccessibilityService : AccessibilityService() {
    private var overlay: FrameLayout? = null
    private val handler = Handler(Looper.getMainLooper())
    private val ticker = object : Runnable {
        override fun run() {
            updateOverlay()
            handler.postDelayed(this, 15_000L)
        }
    }
    private val manager by lazy { getSystemService(Context.WINDOW_SERVICE) as WindowManager }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        handler.removeCallbacks(ticker)
        handler.post(ticker)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        updateOverlay()
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        handler.removeCallbacks(ticker)
        removeOverlay()
        if (instance === this) instance = null
        super.onDestroy()
    }

    private fun updateOverlay() {
        if (!alarmActive && ScheduleEngine.lockedNow(NightfallPrefs(this))) showOverlay() else removeOverlay()
    }

    private fun showOverlay() {
        if (overlay != null) return
        val frame = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            isClickable = true
            isFocusable = true
        }
        val clock = TextClock(this).apply {
            format12Hour = "h:mm a"
            format24Hour = "HH:mm"
            setTextColor(Color.rgb(160, 160, 160))
            textSize = 42f
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
            gravity = Gravity.CENTER
        }
        frame.addView(clock, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            android.graphics.PixelFormat.OPAQUE
        ).apply { gravity = Gravity.TOP or Gravity.START }
        try {
            manager.addView(frame, params)
            overlay = frame
        } catch (_: Exception) {
            // A device may reject overlay display; no privileged bypass attempted.
        }
    }

    private fun removeOverlay() {
        overlay?.let {
            try { manager.removeView(it) } catch (_: Exception) { }
        }
        overlay = null
    }

    companion object {
        @Volatile private var instance: NightfallAccessibilityService? = null
        @Volatile private var alarmActive: Boolean = false
        fun setAlarmActive(active: Boolean) { alarmActive = active; refresh() }
        fun refresh() { instance?.handler?.post { instance?.updateOverlay() } }
    }
}
