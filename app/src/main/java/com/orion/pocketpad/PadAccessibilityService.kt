package com.orion.pocketpad

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent

class PadAccessibilityService : AccessibilityService() {
    private var windowManager: WindowManager? = null
    private var padView: GamepadOverlayView? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        showPad()
    }

    private fun showPad() {
        if (padView != null) return
        val view = GamepadOverlayView(this, this)
        val height = (250 * resources.displayMetrics.density).toInt()
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            height,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            x = 0
            y = 0
        }

        try {
            windowManager?.addView(view, params)
            padView = view
        } catch (_: Exception) {
            padView = null
        }
    }

    fun tapAction(action: String) {
        val metrics = displayMetrics()
        val point = TouchMap.get(this, action)
        dispatchLine(
            point.x * metrics.widthPixels,
            point.y * metrics.heightPixels,
            point.x * metrics.widthPixels,
            point.y * metrics.heightPixels,
            65L
        )
    }

    fun steer(dx: Float, dy: Float) {
        val metrics = displayMetrics()
        val centerX = metrics.widthPixels * 0.15f
        val centerY = metrics.heightPixels * 0.82f
        val radius = minOf(metrics.widthPixels, metrics.heightPixels) * 0.075f
        dispatchLine(
            centerX,
            centerY,
            centerX + dx.coerceIn(-1f, 1f) * radius,
            centerY + dy.coerceIn(-1f, 1f) * radius,
            100L
        )
    }

    private fun displayMetrics(): DisplayMetrics = resources.displayMetrics

    private fun dispatchLine(x1: Float, y1: Float, x2: Float, y2: Float, duration: Long) {
        val path = Path().apply {
            moveTo(x1, y1)
            lineTo(x2, y2)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0, duration)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        dispatchGesture(gesture, null, Handler(Looper.getMainLooper()))
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        padView?.let { view ->
            try {
                windowManager?.removeView(view)
            } catch (_: Exception) {
                // The system may already have removed the accessibility overlay.
            }
        }
        padView = null
        super.onDestroy()
    }
}
