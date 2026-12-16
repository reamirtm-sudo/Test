package com.orion.pocketpad

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.PointF
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent

class PadAccessibilityService : AccessibilityService() {
    private var windowManager: WindowManager? = null
    private var padView: GamepadOverlayView? = null
    private var windowParams: WindowManager.LayoutParams? = null
    private var collapsed = false

    // Desired controller state. Gesture continuations keep the same virtual
    // finger down instead of cancelling and restarting it every frame.
    private var desiredAction: String? = null
    private var desiredSteerX: Float? = null
    private var desiredSteerY: Float? = null

    private var gestureInFlight = false
    private var stickStroke: GestureDescription.StrokeDescription? = null
    private var buttonStroke: GestureDescription.StrokeDescription? = null
    private var stickEnd: PointF? = null
    private var buttonEnd: PointF? = null

    private val gestureHandler = Handler(Looper.getMainLooper())
    private val segmentDuration = 160L

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        showPad()
    }

    private fun showPad() {
        if (padView != null) return
        val view = GamepadOverlayView(this, this)
        val height = (resources.displayMetrics.heightPixels * 0.44f).toInt().coerceAtLeast(dp(190)).coerceAtMost(dp(280))
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            height,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_SPLIT_TOUCH,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            x = 0
            y = 0
        }

        try {
            windowManager?.addView(view, params)
            padView = view
            windowParams = params
        } catch (_: Exception) {
            padView = null
            windowParams = null
        }
    }

    fun setCollapsed(value: Boolean) {
        if (padView == null || collapsed == value) return
        collapsed = value
        padView?.setCollapsed(value)

        val params = windowParams ?: return
        if (value) {
            params.width = dp(68)
            params.height = dp(44)
            params.gravity = Gravity.BOTTOM or Gravity.END
            params.x = dp(12)
            params.y = dp(12)
        } else {
            params.width = WindowManager.LayoutParams.MATCH_PARENT
            params.height = (resources.displayMetrics.heightPixels * 0.44f).toInt().coerceAtLeast(dp(190)).coerceAtMost(dp(280))
            params.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            params.x = 0
            params.y = 0
        }
        try {
            windowManager?.updateViewLayout(padView, params)
        } catch (_: Exception) {
            // The accessibility service may be shutting down.
        }
    }

    fun turnOff() {
        applyControls(null, null, null)
        disableSelf()
    }

    fun openSettings() {
        startActivity(
            Intent(this, MainActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            )
        )
    }

    fun applyControls(action: String?, steerX: Float?, steerY: Float?) {
        desiredAction = action
        desiredSteerX = steerX
        desiredSteerY = steerY
        dispatchNextSegment()
    }

    private fun dispatchNextSegment() {
        if (gestureInFlight) return

        val hasStick = desiredSteerX != null && desiredSteerY != null
        val hasButton = desiredAction != null
        if (!hasStick && !hasButton && stickStroke == null && buttonStroke == null) return

        val metrics = resources.displayMetrics
        val builder = GestureDescription.Builder()

        var nextStick: GestureDescription.StrokeDescription? = null
        var nextButton: GestureDescription.StrokeDescription? = null
        var nextStickEnd: PointF? = null
        var nextButtonEnd: PointF? = null
        var stickContinues = false
        var buttonContinues = false

        if (hasStick) {
            val center = TouchMap.get(this, "steer")
            val radius = minOf(metrics.widthPixels, metrics.heightPixels) * 0.075f
            val target = PointF(
                center.x * metrics.widthPixels + desiredSteerX!!.coerceIn(-1f, 1f) * radius,
                center.y * metrics.heightPixels + desiredSteerY!!.coerceIn(-1f, 1f) * radius
            )
            val start = stickEnd ?: target
            val path = Path().apply {
                moveTo(start.x, start.y)
                lineTo(target.x, target.y)
            }
            val stroke = if (stickStroke == null) {
                GestureDescription.StrokeDescription(path, 0, segmentDuration, true)
            } else {
                stickStroke!!.continueStroke(path, 0, segmentDuration, true)
            }
            nextStick = stroke
            nextStickEnd = target
            stickContinues = true
            builder.addStroke(stroke)
        } else if (stickStroke != null && stickEnd != null) {
            val pos = stickEnd!!
            val path = Path().apply {
                moveTo(pos.x, pos.y)
                lineTo(pos.x, pos.y)
            }
            val stroke = stickStroke!!.continueStroke(path, 0, 1L, false)
            nextStick = stroke
            nextStickEnd = pos
            builder.addStroke(stroke)
        }

        if (hasButton) {
            val point = TouchMap.get(this, desiredAction!!)
            val target = PointF(
                point.x * metrics.widthPixels,
                point.y * metrics.heightPixels
            )
            val start = buttonEnd ?: target
            val path = Path().apply {
                moveTo(start.x, start.y)
                lineTo(target.x, target.y)
            }
            val stroke = if (buttonStroke == null) {
                GestureDescription.StrokeDescription(path, 0, segmentDuration, true)
            } else {
                buttonStroke!!.continueStroke(path, 0, segmentDuration, true)
            }
            nextButton = stroke
            nextButtonEnd = target
            buttonContinues = true
            builder.addStroke(stroke)
        } else if (buttonStroke != null && buttonEnd != null) {
            val pos = buttonEnd!!
            val path = Path().apply {
                moveTo(pos.x, pos.y)
                lineTo(pos.x, pos.y)
            }
            val stroke = buttonStroke!!.continueStroke(path, 0, 1L, false)
            nextButton = stroke
            nextButtonEnd = pos
            builder.addStroke(stroke)
        }

        gestureInFlight = true
        val sent = dispatchGesture(
            builder.build(),
            object : GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) {
                    gestureInFlight = false
                    stickStroke = if (stickContinues) nextStick else null
                    stickEnd = if (stickContinues) nextStickEnd else null
                    buttonStroke = if (buttonContinues) nextButton else null
                    buttonEnd = if (buttonContinues) nextButtonEnd else null
                    dispatchNextSegment()
                }

                override fun onCancelled(gestureDescription: GestureDescription?) {
                    gestureInFlight = false
                    stickStroke = null
                    buttonStroke = null
                    stickEnd = null
                    buttonEnd = null
                    dispatchNextSegment()
                }
            },
            gestureHandler
        )

        if (!sent) {
            gestureInFlight = false
            stickStroke = null
            buttonStroke = null
            stickEnd = null
            buttonEnd = null
            if (desiredAction != null || desiredSteerX != null || desiredSteerY != null) {
                gestureHandler.postDelayed({ dispatchNextSegment() }, 250L)
            }
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() {
        desiredAction = null
        desiredSteerX = null
        desiredSteerY = null
        stickStroke = null
        buttonStroke = null
        stickEnd = null
        buttonEnd = null
        gestureInFlight = false
    }

    override fun onDestroy() {
        instance = null
        padView?.let { view ->
            try {
                windowManager?.removeView(view)
            } catch (_: Exception) {
                // The system may already have removed the accessibility overlay.
            }
        }
        padView = null
        windowParams = null
        super.onDestroy()
    }

    companion object {
        @Volatile
        var instance: PadAccessibilityService? = null
            private set

        fun disableFromActivity() {
            instance?.turnOff()
        }
    }
}
