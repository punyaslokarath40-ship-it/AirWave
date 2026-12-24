package com.airwave.gestures.service

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import com.airwave.gestures.model.HandFrameState

/**
 * Manages the optional floating mini-HUD pill (draggable) and Air Cursor pointer dot
 * over other apps when `SYSTEM_ALERT_WINDOW` permission is granted.
 */
class FloatingHudController(
    private val context: Context,
    private val onTogglePause: () -> Unit,
    private val onStop: () -> Unit
) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    private var hudView: View? = null
    private var hudParams: WindowManager.LayoutParams? = null
    private var statusDot: View? = null
    private var labelView: TextView? = null
    private var holdProgressBar: ProgressBar? = null
    private var pauseButton: TextView? = null

    private var cursorView: View? = null
    private var cursorParams: WindowManager.LayoutParams? = null

    private fun dp(value: Float): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value,
        context.resources.displayMetrics
    ).toInt()

    fun canDrawOverlays(): Boolean = Settings.canDrawOverlays(context)

    fun showHud() {
        mainHandler.post {
            if (!canDrawOverlays() || hudView != null) return@post

            val container = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12f), dp(8f), dp(10f), dp(8f))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(20f).toFloat()
                    setColor(Color.parseColor("#E610161E"))
                    setStroke(dp(1f), Color.parseColor("#4D10E5A3"))
                }
                elevation = dp(8f).toFloat()
            }

            val topRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }

            val dot = View(context).apply {
                layoutParams = LinearLayout.LayoutParams(dp(9f), dp(9f)).apply {
                    marginEnd = dp(8f)
                }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#10E5A3"))
                }
            }
            statusDot = dot

            val label = TextView(context).apply {
                text = "AirWave Ready"
                setTextColor(Color.parseColor("#F1F5F9"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                maxLines = 1
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    marginEnd = dp(10f)
                }
            }
            labelView = label

            val pauseBtn = TextView(context).apply {
                text = "❚❚"
                setTextColor(Color.parseColor("#10E5A3"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                setPadding(dp(6f), dp(2f), dp(6f), dp(2f))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(8f).toFloat()
                    setColor(Color.parseColor("#2610E5A3"))
                }
                setOnClickListener { onTogglePause() }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    marginEnd = dp(6f)
                }
            }
            pauseButton = pauseBtn

            val stopBtn = TextView(context).apply {
                text = "✕"
                setTextColor(Color.parseColor("#CBD5E1"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                setPadding(dp(5f), dp(2f), dp(5f), dp(2f))
                setOnClickListener { onStop() }
            }

            topRow.addView(dot)
            topRow.addView(label)
            topRow.addView(pauseBtn)
            topRow.addView(stopBtn)

            val progress = ProgressBar(
                context,
                null,
                android.R.attr.progressBarStyleHorizontal
            ).apply {
                max = 100
                this.progress = 0
                progressDrawable?.setTint(Color.parseColor("#10E5A3"))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    dp(3f)
                ).apply {
                    topMargin = dp(5f)
                }
            }
            holdProgressBar = progress

            container.addView(topRow)
            container.addView(progress)

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = dp(16f)
                y = dp(92f)
            }

            attachDragListener(container, params)

            runCatching {
                windowManager.addView(container, params)
                hudView = container
                hudParams = params
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachDragListener(view: View, params: WindowManager.LayoutParams) {
        var initialX = 0
        var initialY = 0
        var touchX = 0f
        var touchY = 0f
        view.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    false
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = initialX + (event.rawX - touchX).toInt()
                    params.y = initialY + (event.rawY - touchY).toInt()
                    runCatching { windowManager.updateViewLayout(view, params) }
                    true
                }
                else -> false
            }
        }
    }

    fun hideHud() {
        mainHandler.post {
            hudView?.let { runCatching { windowManager.removeView(it) } }
            hudView = null
            hudParams = null
            statusDot = null
            labelView = null
            holdProgressBar = null
            pauseButton = null
        }
    }

    fun showCursor() {
        mainHandler.post {
            if (!canDrawOverlays() || cursorView != null) return@post

            val size = dp(26f)
            val dot = View(context).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#5510E5A3"))
                    setStroke(dp(2f), Color.parseColor("#10E5A3"))
                }
            }

            val params = WindowManager.LayoutParams(
                size,
                size,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = dp(100f)
                y = dp(200f)
            }

            runCatching {
                windowManager.addView(dot, params)
                cursorView = dot
                cursorParams = params
            }
        }
    }

    fun hideCursor() {
        mainHandler.post {
            cursorView?.let { runCatching { windowManager.removeView(it) } }
            cursorView = null
            cursorParams = null
        }
    }

    fun update(state: HandFrameState, isPaused: Boolean, airCursorMode: Boolean, showHudEnabled: Boolean) {
        mainHandler.post {
            if (showHudEnabled && canDrawOverlays()) {
                if (hudView == null) showHud()
            } else {
                if (hudView != null) hideHud()
            }

            val dotColor = when {
                isPaused -> "#F59E0B"
                state.handCount > 0 -> "#10E5A3"
                else -> "#64748B"
            }
            (statusDot?.background as? GradientDrawable)?.setColor(Color.parseColor(dotColor))
            pauseButton?.text = if (isPaused) "▶" else "❚❚"

            val now = System.currentTimeMillis()
            val showRecent = state.lastGesture != null && (now - state.lastTriggeredMs) < 1200L
            labelView?.text = when {
                isPaused -> "Paused"
                showRecent -> "${state.lastGesture?.glyph} ${state.lastAction?.displayName ?: state.lastGesture?.displayName}"
                airCursorMode && state.handCount > 0 -> if (state.isPinching) "Pinch Tap!" else "Air Cursor"
                state.detectedPose != null -> "${state.detectedPose.glyph} ${state.detectedPose.displayName}"
                state.handCount > 0 -> "Hand tracked"
                else -> "Show hand…"
            }
            holdProgressBar?.progress = (state.poseHoldProgress * 100f).toInt().coerceIn(0, 100)

            // Air Cursor overlay dot
            if (airCursorMode && !isPaused && state.handCount > 0 && canDrawOverlays()) {
                if (cursorView == null) showCursor()
                val view = cursorView
                val params = cursorParams
                if (view != null && params != null) {
                    val (screenW, screenH) = screenSize()
                    val half = dp(13f)
                    params.x = (state.cursorX * screenW).toInt() - half
                    params.y = (state.cursorY * screenH).toInt() - half
                    val bg = view.background as? GradientDrawable
                    if (state.isPinching) {
                        bg?.setColor(Color.parseColor("#CC10E5A3"))
                        bg?.setStroke(dp(3f), Color.parseColor("#FFFFFF"))
                    } else {
                        bg?.setColor(Color.parseColor("#4438BDF8"))
                        bg?.setStroke(dp(2f), Color.parseColor("#38BDF8"))
                    }
                    runCatching { windowManager.updateViewLayout(view, params) }
                }
            } else if (cursorView != null) {
                hideCursor()
            }
        }
    }

    private fun screenSize(): Pair<Int, Int> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.currentWindowMetrics.bounds
            bounds.width() to bounds.height()
        } else {
            val dm = context.resources.displayMetrics
            dm.widthPixels to dm.heightPixels
        }
    }

    fun release() {
        hideHud()
        hideCursor()
    }
}
