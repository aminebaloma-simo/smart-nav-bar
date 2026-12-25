package com.smartnavbar.app

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.ImageButton
import android.widget.LinearLayout
import androidx.core.content.ContextCompat

/**
 * Displays a customizable bottom bar overlay using TYPE_ACCESSIBILITY_OVERLAY
 * (no separate SYSTEM_ALERT_WINDOW permission needed) with Home, Back, Recents,
 * Volume Down, and Volume Up actions.
 *
 * Includes self-healing window attachment so closing MainActivity, unlocking the screen,
 * or transient WindowManager errors never leave the bar permanently hidden.
 */
class NavBarAccessibilityService : AccessibilityService(),
    SharedPreferences.OnSharedPreferenceChangeListener {

    private lateinit var windowManager: WindowManager
    private lateinit var audioManager: AudioManager
    private lateinit var prefs: NavBarPrefs

    private var overlayView: View? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var isOverlayAttached = false
    private var isCollapsed = false
    private var isReceiverRegistered = false
    private var addRetryCount = 0

    private val handler = Handler(Looper.getMainLooper())
    private var activeRepeatRunnable: Runnable? = null
    private var pendingRetryRunnable: Runnable? = null

    private val systemStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_ON,
                Intent.ACTION_USER_PRESENT,
                ACTION_ENSURE_OVERLAY -> {
                    handler.postDelayed({ ensureOverlayState() }, 150L)
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        prefs = NavBarPrefs(this)
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        isServiceRunning = true
        addRetryCount = 0
        prefs.prefs.registerOnSharedPreferenceChangeListener(this)
        registerSystemReceiver()
        ensureOverlayState()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Intentionally empty to keep battery usage near zero.
    }

    override fun onInterrupt() {
        stopVolumeRepeat()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        // Ensure the bar stays visible even if the user closes MainActivity from Recents.
        handler.postDelayed({ ensureOverlayState() }, 250L)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val view = overlayView
        if (view != null && isOverlayAttached) {
            NavBarStyler.applyStyle(this, view, prefs, isPreview = false)
            updateWindowLayout()
        } else {
            ensureOverlayState()
        }
    }

    override fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences?, key: String?) {
        if (key == NavBarPrefs.KEY_BAR_ENABLED) {
            isCollapsed = false
            ensureOverlayState()
            return
        }
        val view = overlayView
        if (view != null && isOverlayAttached) {
            if (!prefs.showCollapseButton && isCollapsed) {
                isCollapsed = false
                applyCollapseState(view)
            }
            NavBarStyler.applyStyle(this, view, prefs, isPreview = false)
            updateWindowLayout()
        } else {
            ensureOverlayState()
        }
    }

    override fun onUnbind(intent: Intent?): Boolean {
        cleanupServiceState()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        super.onDestroy()
        cleanupServiceState()
    }

    private fun cleanupServiceState() {
        isServiceRunning = false
        stopVolumeRepeat()
        cancelPendingRetry()
        unregisterSystemReceiver()
        try {
            prefs.prefs.unregisterOnSharedPreferenceChangeListener(this)
        } catch (_: Exception) {
            // Safe cleanup if service failed to connect
        }
        removeOverlay()
    }

    private fun registerSystemReceiver() {
        if (isReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(ACTION_ENSURE_OVERLAY)
        }
        try {
            ContextCompat.registerReceiver(
                this,
                systemStateReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            isReceiverRegistered = true
        } catch (_: Exception) {
            // Fallback safe ignore
        }
    }

    private fun unregisterSystemReceiver() {
        if (!isReceiverRegistered) return
        try {
            unregisterReceiver(systemStateReceiver)
        } catch (_: Exception) {
            // Already unregistered
        } finally {
            isReceiverRegistered = false
        }
    }

    private fun ensureOverlayState() {
        if (!isServiceRunning) return
        if (prefs.isBarEnabled) {
            val view = overlayView
            if (view == null || !isOverlayAttached) {
                removeOverlay()
                showOverlay()
            } else {
                NavBarStyler.applyStyle(this, view, prefs, isPreview = false)
                applyCollapseState(view)
                updateWindowLayout()
            }
        } else {
            cancelPendingRetry()
            stopVolumeRepeat()
            removeOverlay()
        }
    }

    @SuppressLint("InflateParams")
    private fun showOverlay() {
        val view = LayoutInflater.from(this).inflate(R.layout.overlay_navbar, null, false)
        overlayView = view

        view.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {
                if (v === overlayView) {
                    isOverlayAttached = true
                    addRetryCount = 0
                }
            }

            override fun onViewDetachedFromWindow(v: View) {
                if (v === overlayView) {
                    isOverlayAttached = false
                    if (isServiceRunning && prefs.isBarEnabled) {
                        scheduleRetry()
                    }
                }
            }
        })

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        }
        layoutParams = params

        wireButtons(view)
        NavBarStyler.applyStyle(this, view, prefs, isPreview = false)
        applyCollapseState(view)

        try {
            windowManager.addView(view, params)
            isOverlayAttached = true
            addRetryCount = 0
            cancelPendingRetry()
        } catch (_: Exception) {
            overlayView = null
            layoutParams = null
            isOverlayAttached = false
            scheduleRetry()
        }
    }

    private fun scheduleRetry() {
        if (!isServiceRunning || !prefs.isBarEnabled || addRetryCount >= MAX_ADD_RETRIES) return
        cancelPendingRetry()
        addRetryCount++
        val delayMs = 300L * addRetryCount
        val runnable = Runnable {
            pendingRetryRunnable = null
            if (isServiceRunning && prefs.isBarEnabled && !isOverlayAttached) {
                ensureOverlayState()
            }
        }
        pendingRetryRunnable = runnable
        handler.postDelayed(runnable, delayMs)
    }

    private fun cancelPendingRetry() {
        pendingRetryRunnable?.let { handler.removeCallbacks(it) }
        pendingRetryRunnable = null
    }

    private fun wireButtons(view: View) {
        val btnHome = view.findViewById<LinearLayout>(R.id.btnHome)
        val btnBack = view.findViewById<LinearLayout>(R.id.btnBack)
        val btnRecents = view.findViewById<LinearLayout>(R.id.btnRecents)
        val btnVolDown = view.findViewById<LinearLayout>(R.id.btnVolDown)
        val btnVolUp = view.findViewById<LinearLayout>(R.id.btnVolUp)
        val btnCollapse = view.findViewById<ImageButton>(R.id.btnCollapse)
        val btnExpand = view.findViewById<ImageButton>(R.id.btnExpand)

        btnHome.setOnClickListener { v ->
            triggerHaptic(v)
            performGlobalAction(GLOBAL_ACTION_HOME)
        }

        btnBack.setOnClickListener { v ->
            triggerHaptic(v)
            performGlobalAction(GLOBAL_ACTION_BACK)
        }

        btnRecents.setOnClickListener { v ->
            triggerHaptic(v)
            performGlobalAction(GLOBAL_ACTION_RECENTS)
        }

        setupVolumeButton(btnVolDown, AudioManager.ADJUST_LOWER)
        setupVolumeButton(btnVolUp, AudioManager.ADJUST_RAISE)

        btnCollapse.setOnClickListener { v ->
            triggerHaptic(v)
            isCollapsed = true
            applyCollapseState(view)
            updateWindowLayout()
        }

        btnExpand.setOnClickListener { v ->
            triggerHaptic(v)
            isCollapsed = false
            applyCollapseState(view)
            updateWindowLayout()
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupVolumeButton(button: View, direction: Int) {
        button.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.isPressed = true
                    triggerHaptic(v)
                    adjustVolume(direction)
                    startVolumeRepeat(direction)
                    true
                }

                MotionEvent.ACTION_UP -> {
                    v.isPressed = false
                    stopVolumeRepeat()
                    v.performClick()
                    true
                }

                MotionEvent.ACTION_CANCEL -> {
                    v.isPressed = false
                    stopVolumeRepeat()
                    true
                }

                else -> false
            }
        }
        button.setOnClickListener { /* Handled on touch down with repeat support */ }
    }

    private fun startVolumeRepeat(direction: Int) {
        stopVolumeRepeat()
        val runnable = object : Runnable {
            override fun run() {
                adjustVolume(direction)
                handler.postDelayed(this, VOLUME_REPEAT_INTERVAL_MS)
            }
        }
        activeRepeatRunnable = runnable
        handler.postDelayed(runnable, VOLUME_INITIAL_REPEAT_DELAY_MS)
    }

    private fun stopVolumeRepeat() {
        activeRepeatRunnable?.let { handler.removeCallbacks(it) }
        activeRepeatRunnable = null
    }

    private fun adjustVolume(direction: Int) {
        val stream = when (prefs.volumeStreamMode) {
            NavBarPrefs.STREAM_AUTO -> AudioManager.USE_DEFAULT_STREAM_TYPE
            NavBarPrefs.STREAM_RING -> AudioManager.STREAM_RING
            else -> AudioManager.STREAM_MUSIC
        }
        try {
            audioManager.adjustStreamVolume(stream, direction, AudioManager.FLAG_SHOW_UI)
        } catch (_: SecurityException) {
            // Device may block changing ring volume during Do Not Disturb mode
        }
    }

    private fun applyCollapseState(view: View) {
        val barContainer = view.findViewById<LinearLayout>(R.id.barContainer)
        val btnExpand = view.findViewById<ImageButton>(R.id.btnExpand)
        if (isCollapsed) {
            barContainer.visibility = View.GONE
            btnExpand.visibility = View.VISIBLE
        } else {
            barContainer.visibility = View.VISIBLE
            btnExpand.visibility = View.GONE
        }
    }

    private fun updateWindowLayout() {
        val view = overlayView ?: return
        val params = layoutParams ?: return
        if (!isOverlayAttached) return
        try {
            params.width = if (isCollapsed) {
                WindowManager.LayoutParams.WRAP_CONTENT
            } else {
                WindowManager.LayoutParams.MATCH_PARENT
            }
            windowManager.updateViewLayout(view, params)
        } catch (_: Exception) {
            isOverlayAttached = false
            scheduleRetry()
        }
    }

    private fun removeOverlay() {
        val view = overlayView ?: run {
            isOverlayAttached = false
            layoutParams = null
            return
        }
        try {
            windowManager.removeView(view)
        } catch (_: Exception) {
            // Already removed
        } finally {
            overlayView = null
            layoutParams = null
            isOverlayAttached = false
        }
    }

    private fun triggerHaptic(view: View) {
        if (prefs.isHapticEnabled) {
            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        }
    }

    companion object {
        const val ACTION_ENSURE_OVERLAY = "com.smartnavbar.app.ACTION_ENSURE_OVERLAY"

        private const val VOLUME_INITIAL_REPEAT_DELAY_MS = 400L
        private const val VOLUME_REPEAT_INTERVAL_MS = 120L
        private const val MAX_ADD_RETRIES = 4

        @Volatile
        var isServiceRunning: Boolean = false
            private set
    }
}
