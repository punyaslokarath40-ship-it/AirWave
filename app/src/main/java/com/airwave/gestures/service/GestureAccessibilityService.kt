package com.airwave.gestures.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.graphics.Path
import android.media.AudioManager
import android.os.Build
import android.os.SystemClock
import android.view.KeyEvent
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import com.airwave.gestures.data.TrackingStateBus
import com.airwave.gestures.model.PhoneAction

/**
 * Performs system-wide phone control actions requested by [HandTrackingService].
 * Never reads screen content (`canRetrieveWindowContent="false"`).
 */
class GestureAccessibilityService : AccessibilityService() {

    private val audioManager: AudioManager by lazy {
        getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        TrackingStateBus.setAccessibilityConnected(true)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Intentionally unused — AirWave only dispatches gestures & global actions.
    }

    override fun onInterrupt() {
        // Nothing to interrupt.
    }

    override fun onDestroy() {
        super.onDestroy()
        if (instance === this) {
            instance = null
        }
        TrackingStateBus.setAccessibilityConnected(false)
    }

    fun executeAction(action: PhoneAction): Boolean {
        return when (action) {
            PhoneAction.NONE -> false
            PhoneAction.SCROLL_DOWN -> performScroll(scrollDown = true)
            PhoneAction.SCROLL_UP -> performScroll(scrollDown = false)
            PhoneAction.SWIPE_LEFT -> performHorizontalSwipe(toLeft = true)
            PhoneAction.SWIPE_RIGHT -> performHorizontalSwipe(toLeft = false)
            PhoneAction.BACK -> performGlobalAction(GLOBAL_ACTION_BACK)
            PhoneAction.HOME -> performGlobalAction(GLOBAL_ACTION_HOME)
            PhoneAction.RECENTS -> performGlobalAction(GLOBAL_ACTION_RECENTS)
            PhoneAction.NOTIFICATIONS -> performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
            PhoneAction.QUICK_SETTINGS -> performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)
            PhoneAction.TAKE_SCREENSHOT -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
                } else {
                    false
                }
            }
            PhoneAction.LOCK_SCREEN -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
                } else {
                    false
                }
            }
            PhoneAction.MEDIA_PLAY_PAUSE -> dispatchPlayPause(audioManager)
            PhoneAction.VOLUME_UP -> adjustVolume(audioManager, AudioManager.ADJUST_RAISE)
            PhoneAction.VOLUME_DOWN -> adjustVolume(audioManager, AudioManager.ADJUST_LOWER)
        }
    }

    fun performTap(normalizedX: Float, normalizedY: Float): Boolean {
        val (width, height) = screenSize()
        val x = (normalizedX.coerceIn(0.02f, 0.98f) * width)
        val y = (normalizedY.coerceIn(0.02f, 0.98f) * height)
        val path = Path().apply {
            moveTo(x, y)
            lineTo(x + 1f, y + 1f)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 65L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
    }

    private fun performScroll(scrollDown: Boolean): Boolean {
        val (width, height) = screenSize()
        val x = width * 0.5f
        val startY = if (scrollDown) height * 0.76f else height * 0.28f
        val endY = if (scrollDown) height * 0.24f else height * 0.76f
        val path = Path().apply {
            moveTo(x, startY)
            lineTo(x, endY)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 320L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
    }

    private fun performHorizontalSwipe(toLeft: Boolean): Boolean {
        val (width, height) = screenSize()
        val y = height * 0.5f
        val startX = if (toLeft) width * 0.82f else width * 0.18f
        val endX = if (toLeft) width * 0.18f else width * 0.82f
        val path = Path().apply {
            moveTo(startX, y)
            lineTo(endX, y)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 260L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
    }

    private fun screenSize(): Pair<Int, Int> {
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = wm.currentWindowMetrics.bounds
            bounds.width().coerceAtLeast(1) to bounds.height().coerceAtLeast(1)
        } else {
            val dm = resources.displayMetrics
            dm.widthPixels.coerceAtLeast(1) to dm.heightPixels.coerceAtLeast(1)
        }
    }

    companion object {
        @Volatile
        var instance: GestureAccessibilityService? = null
            private set

        fun dispatchPlayPause(audioManager: AudioManager): Boolean {
            return runCatching {
                val now = SystemClock.uptimeMillis()
                audioManager.dispatchMediaKeyEvent(
                    KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, 0)
                )
                audioManager.dispatchMediaKeyEvent(
                    KeyEvent(now, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, 0)
                )
                true
            }.getOrDefault(false)
        }

        fun adjustVolume(audioManager: AudioManager, direction: Int): Boolean {
            return runCatching {
                audioManager.adjustStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    direction,
                    AudioManager.FLAG_SHOW_UI
                )
                true
            }.getOrDefault(false)
        }
    }
}
