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

    /**
     * Sends the active stick and button together in one GestureDescription.
     * Android cancels a service's previous dispatched gesture when a new one
     * is submitted, so combining active controls prevents the stick and a
     * held face button from cancelling each other.
     */
    fun applyControls(action: String?, steerX: Float?, steerY: Float?) {
        val metrics = displayMetrics()
        val builder = GestureDescription.Builder()
        var strokes = 0

        if (steerX != null && steerY != null) {
            val centerX = metrics.widthPixels * 0.15f
            val centerY = metrics.heightPixels * 0.82f
            val radius = minOf(metrics.widthPixels, metrics.heightPixels) * 0.075f
            val path = Path().apply {
                moveTo(centerX, centerY)
                lineTo(
                    centerX + steerX.coerceIn(-1f, 1f) * radius,
                    centerY + steerY.coerceIn(-1f, 1f) * radius
                )
            }
            builder.addStroke(GestureDescription.StrokeDescription(path, 0, 180L))
            strokes++
        }

        if (action != null) {
            val point = TouchMap.get(this, action)
            val x = point.x * metrics.widthPixels
            val y = point.y * metrics.heightPixels
            val path = Path().apply {
                moveTo(x, y)
                lineTo(x, y)
            }
            builder.addStroke(GestureDescription.StrokeDescription(path, 0, 180L))
            strokes++
        }

        if (strokes > 0) {
            dispatchGesture(builder.build(), null, Handler(Looper.getMainLooper()))
        }
    }

    private fun displayMetrics(): DisplayMetrics = resources.displayMetrics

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
