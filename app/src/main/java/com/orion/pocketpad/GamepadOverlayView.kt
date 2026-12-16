package com.orion.pocketpad

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.hypot

private data class PadButton(
    val label: String,
    val action: String,
    val centerX: Float,
    val centerY: Float,
    val width: Float,
    val height: Float
)

class GamepadOverlayView(
    context: Context,
    private val service: PadAccessibilityService
) : View(context) {
    private val density = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val handler = Handler(Looper.getMainLooper())

    private var joystickPointerId = MotionEvent.INVALID_POINTER_ID
    private var buttonPointerId = MotionEvent.INVALID_POINTER_ID
    private var joystickX = 0f
    private var joystickY = 0f
    private var pressedButton: PadButton? = null
    private var lastControlAt = 0L

    private val joystickCenterX = 88f
    private val joystickRadius = 55f

    private val repeatControls = object : Runnable {
        override fun run() {
            if (joystickPointerId == MotionEvent.INVALID_POINTER_ID &&
                buttonPointerId == MotionEvent.INVALID_POINTER_ID
            ) return

            sendControls(force = true)
            handler.postDelayed(this, 145L)
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.save()
        canvas.scale(density, density)

        val w = width / density
        val h = height / density

        paint.style = Paint.Style.FILL
        paint.color = Color.argb(222, 7, 17, 29)
        canvas.drawRoundRect(RectF(8f, 8f, w - 8f, h - 8f), 22f, 22f, paint)

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.5f
        paint.color = Color.argb(95, 98, 208, 221)
        canvas.drawRoundRect(RectF(8f, 8f, w - 8f, h - 8f), 22f, 22f, paint)

        drawText(canvas, "POCKETPAD  •  TOUCH CONTROLLER", 22f, 28f, 9f, Color.LTGRAY)

        val stickY = h - 80f
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(42, 75, 215, 225)
        canvas.drawCircle(joystickCenterX, stickY, joystickRadius, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        paint.color = Color.argb(190, 88, 220, 226)
        canvas.drawCircle(joystickCenterX, stickY, joystickRadius, paint)
        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(20, 185, 210)
        canvas.drawCircle(
            joystickCenterX + joystickX * 30f,
            stickY + joystickY * 30f,
            18f,
            paint
        )
        drawText(canvas, "LS", joystickCenterX, h - 14f, 10f, Color.LTGRAY, true)

        buttonSpecs(w, h).forEach { button ->
            val isPressed = pressedButton?.label == button.label
            val rect = RectF(
                button.centerX - button.width / 2f,
                button.centerY - button.height / 2f,
                button.centerX + button.width / 2f,
                button.centerY + button.height / 2f
            )
            paint.style = Paint.Style.FILL
            paint.color = if (isPressed) Color.argb(220, 14, 145, 178)
                else Color.argb(175, 26, 43, 61)
            canvas.drawRoundRect(rect, 13f, 13f, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.4f
            paint.color = Color.argb(150, 88, 179, 196)
            canvas.drawRoundRect(rect, 13f, 13f, paint)
            drawText(
                canvas, button.label, button.centerX, button.centerY + 4f,
                12f, Color.WHITE, true
            )
        }

        drawText(canvas, "BACK", w * 0.43f, 66f, 9f, Color.LTGRAY, true)
        drawText(canvas, "START", w * 0.55f, 66f, 9f, Color.LTGRAY, true)
        canvas.restore()
    }

    private fun buttonSpecs(w: Float, h: Float): List<PadButton> = listOf(
        PadButton("LB", "lights", w - 205f, 48f, 54f, 34f),
        PadButton("RB", "horn", w - 85f, 48f, 54f, 34f),
        PadButton("LT", "lt", w - 205f, 91f, 54f, 34f),
        PadButton("RT", "rt", w - 85f, 91f, 54f, 34f),
        PadButton("Y", "camera", w - 86f, h - 160f, 50f, 42f),
        PadButton("X", "handbrake", w - 140f, h - 108f, 50f, 42f),
        PadButton("B", "brake", w - 32f, h - 108f, 50f, 42f),
        PadButton("A", "gas", w - 86f, h - 55f, 50f, 42f)
    )

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val w = width / density
        val h = height / density
        val stickY = h - 80f

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val index = event.actionIndex
                val pointerId = event.getPointerId(index)
                val x = event.getX(index) / density
                val y = event.getY(index) / density

                if (joystickPointerId == MotionEvent.INVALID_POINTER_ID &&
                    hypot(x - joystickCenterX, y - stickY) <= joystickRadius + 18f
                ) {
                    joystickPointerId = pointerId
                    updateStick(x, y, stickY)
                    startRepeatingControls()
                    return true
                }

                val hit = buttonSpecs(w, h).firstOrNull {
                    abs(x - it.centerX) <= it.width / 2f + 8f &&
                        abs(y - it.centerY) <= it.height / 2f + 8f
                }
                if (hit != null && buttonPointerId == MotionEvent.INVALID_POINTER_ID) {
                    buttonPointerId = pointerId
                    pressedButton = hit
                    startRepeatingControls()
                    invalidate()
                    return true
                }
                return joystickPointerId != MotionEvent.INVALID_POINTER_ID ||
                    buttonPointerId != MotionEvent.INVALID_POINTER_ID
            }

            MotionEvent.ACTION_MOVE -> {
                if (joystickPointerId != MotionEvent.INVALID_POINTER_ID) {
                    val index = event.findPointerIndex(joystickPointerId)
                    if (index >= 0) {
                        updateStick(
                            event.getX(index) / density,
                            event.getY(index) / density,
                            stickY
                        )
                        sendControls()
                    }
                }
                return joystickPointerId != MotionEvent.INVALID_POINTER_ID ||
                    buttonPointerId != MotionEvent.INVALID_POINTER_ID
            }

            MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_UP -> {
                val index = event.actionIndex
                val pointerId = event.getPointerId(index)
                finishPointer(pointerId)
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                finishAllPointers()
                return true
            }
        }
        return joystickPointerId != MotionEvent.INVALID_POINTER_ID ||
            buttonPointerId != MotionEvent.INVALID_POINTER_ID
    }

    private fun finishPointer(pointerId: Int) {
        if (pointerId == joystickPointerId) {
            joystickPointerId = MotionEvent.INVALID_POINTER_ID
            joystickX = 0f
            joystickY = 0f
            invalidate()
        }
        if (pointerId == buttonPointerId) {
            buttonPointerId = MotionEvent.INVALID_POINTER_ID
            pressedButton = null
            invalidate()
        }

        if (joystickPointerId == MotionEvent.INVALID_POINTER_ID &&
            buttonPointerId == MotionEvent.INVALID_POINTER_ID
        ) {
            handler.removeCallbacks(repeatControls)
        } else {
            sendControls(force = true)
        }
    }

    private fun finishAllPointers() {
        joystickPointerId = MotionEvent.INVALID_POINTER_ID
        buttonPointerId = MotionEvent.INVALID_POINTER_ID
        joystickX = 0f
        joystickY = 0f
        pressedButton = null
        handler.removeCallbacks(repeatControls)
        invalidate()
    }

    private fun updateStick(x: Float, y: Float, centerY: Float) {
        val maxDistance = joystickRadius - 16f
        val dx = x - joystickCenterX
        val dy = y - centerY
        val length = hypot(dx, dy)
        val scale = if (length > maxDistance) maxDistance / length else 1f
        joystickX = (dx * scale / maxDistance).coerceIn(-1f, 1f)
        joystickY = (dy * scale / maxDistance).coerceIn(-1f, 1f)
        invalidate()
    }

    private fun startRepeatingControls() {
        handler.removeCallbacks(repeatControls)
        sendControls(force = true)
        handler.postDelayed(repeatControls, 145L)
    }

    private fun sendControls(force: Boolean = false) {
        val now = SystemClock.elapsedRealtime()
        if (!force && now - lastControlAt < 70L) return
        lastControlAt = now

        val hasStick = joystickPointerId != MotionEvent.INVALID_POINTER_ID
        service.applyControls(
            action = pressedButton?.action,
            steerX = if (hasStick) joystickX else null,
            steerY = if (hasStick) joystickY else null
        )
    }

    private fun drawText(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        size: Float,
        color: Int,
        bold: Boolean = false
    ) {
        paint.style = Paint.Style.FILL
        paint.color = color
        paint.textSize = size
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = if (bold) android.graphics.Typeface.DEFAULT_BOLD
            else android.graphics.Typeface.DEFAULT
        canvas.drawText(text, x, y, paint)
    }
}
