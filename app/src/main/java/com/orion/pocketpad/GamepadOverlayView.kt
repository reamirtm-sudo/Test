package com.orion.pocketpad

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.hypot

private data class PadButton(
    val label: String,
    val action: String,
    val centerX: Float,
    val centerY: Float,
    val width: Float = 56f,
    val height: Float = 44f
)

class GamepadOverlayView(
    context: Context,
    private val service: PadAccessibilityService
) : View(context) {
    private val density = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    private var collapsed = false
    private var joystickPointerId = MotionEvent.INVALID_POINTER_ID
    private var buttonPointerId = MotionEvent.INVALID_POINTER_ID
    private var joystickX = 0f
    private var joystickY = 0f
    private var pressedButton: PadButton? = null

    private val joystickCenterX = 82f
    private val joystickRadius = 49f

    fun setCollapsed(value: Boolean) {
        collapsed = value
        releaseAll()
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.save()
        canvas.scale(density, density)

        val w = width / density
        val h = height / density

        if (collapsed) {
            drawCapsule(canvas, RectF(3f, 3f, w - 3f, h - 3f), "PAD", true)
            canvas.restore()
            return
        }

        // Dedicated lower controller zone, leaving the upper game area unobstructed.
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(242, 5, 12, 22)
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.color = Color.argb(255, 18, 139, 165)
        canvas.drawRect(0f, 0f, w, 2f, paint)

        drawText(canvas, "TOUCH CONTROLLER", 18f, 24f, 10f, Color.LTGRAY, true)
        drawCapsule(canvas, RectF(w - 106f, 7f, w - 57f, 36f), "−", false)
        drawCapsule(canvas, RectF(w - 51f, 7f, w - 5f, 36f), "OFF", false)

        val stickY = h - 76f
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(50, 28, 190, 210)
        canvas.drawCircle(joystickCenterX, stickY, joystickRadius, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        paint.color = Color.argb(220, 54, 205, 218)
        canvas.drawCircle(joystickCenterX, stickY, joystickRadius, paint)
        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(20, 185, 210)
        canvas.drawCircle(
            joystickCenterX + joystickX * 27f,
            stickY + joystickY * 27f,
            16f,
            paint
        )
        drawText(canvas, "LS", joystickCenterX, h - 8f, 9f, Color.WHITE, true)

        buttonSpecs(w, h).forEach { button ->
            val isPressed = pressedButton?.label == button.label
            val rect = RectF(
                button.centerX - button.width / 2f,
                button.centerY - button.height / 2f,
                button.centerX + button.width / 2f,
                button.centerY + button.height / 2f
            )
            paint.style = Paint.Style.FILL
            paint.color = if (isPressed) Color.argb(245, 14, 145, 178)
                else Color.argb(220, 18, 38, 55)
            canvas.drawRoundRect(rect, 13f, 13f, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.5f
            paint.color = Color.argb(220, 88, 195, 207)
            canvas.drawRoundRect(rect, 13f, 13f, paint)
            drawText(canvas, button.label, button.centerX, button.centerY + 4f,
                12f, Color.WHITE, true)
        }

        canvas.restore()
    }

    private fun buttonSpecs(w: Float, h: Float): List<PadButton> = listOf(
        PadButton("LB", "lights", w - 185f, 55f, 58f, 42f),
        PadButton("RB", "horn", w - 72f, 55f, 58f, 42f),
        PadButton("LT", "lt", w - 185f, 101f, 58f, 42f),
        PadButton("RT", "rt", w - 72f, 101f, 58f, 42f),
        PadButton("Y", "camera", w - 112f, h - 111f),
        PadButton("X", "handbrake", w - 174f, h - 65f),
        PadButton("B", "brake", w - 50f, h - 65f),
        PadButton("A", "gas", w - 112f, h - 20f)
    )

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (collapsed) {
            if (event.actionMasked == MotionEvent.ACTION_UP) service.setCollapsed(false)
            return true
        }

        val w = width / density
        val h = height / density
        val stickY = h - 76f

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val index = event.actionIndex
                val pointerId = event.getPointerId(index)
                val x = event.getX(index) / density
                val y = event.getY(index) / density

                if (pointerId == event.getPointerId(0) &&
                    hit(x, y, w - 106f, 7f, w - 57f, 36f)
                ) {
                    service.setCollapsed(true)
                    return true
                }
                if (pointerId == event.getPointerId(0) &&
                    hit(x, y, w - 51f, 7f, w - 5f, 36f)
                ) {
                    service.turnOff()
                    return true
                }
                if (pointerId == event.getPointerId(0) && x < 145f && y < 38f) {
                    service.openSettings()
                    return true
                }

                if (joystickPointerId == MotionEvent.INVALID_POINTER_ID &&
                    hypot(x - joystickCenterX, y - stickY) <= joystickRadius + 20f
                ) {
                    joystickPointerId = pointerId
                    updateStick(x, y, stickY)
                    sendControls()
                    return true
                }

                val hitButton = buttonSpecs(w, h).firstOrNull {
                    abs(x - it.centerX) <= it.width / 2f + 7f &&
                        abs(y - it.centerY) <= it.height / 2f + 7f
                }
                if (hitButton != null && buttonPointerId == MotionEvent.INVALID_POINTER_ID) {
                    buttonPointerId = pointerId
                    pressedButton = hitButton
                    sendControls()
                    invalidate()
                    return true
                }
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (joystickPointerId != MotionEvent.INVALID_POINTER_ID) {
                    val index = event.findPointerIndex(joystickPointerId)
                    if (index >= 0) {
                        updateStick(event.getX(index) / density, event.getY(index) / density, stickY)
                        sendControls()
                    }
                }
                return true
            }

            MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_UP -> {
                finishPointer(event.getPointerId(event.actionIndex))
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                releaseAll()
                return true
            }
        }
        return true
    }

    private fun finishPointer(pointerId: Int) {
        if (pointerId == joystickPointerId) {
            joystickPointerId = MotionEvent.INVALID_POINTER_ID
            joystickX = 0f
            joystickY = 0f
        }
        if (pointerId == buttonPointerId) {
            buttonPointerId = MotionEvent.INVALID_POINTER_ID
            pressedButton = null
        }
        sendControls()
        invalidate()
    }

    private fun releaseAll() {
        joystickPointerId = MotionEvent.INVALID_POINTER_ID
        buttonPointerId = MotionEvent.INVALID_POINTER_ID
        joystickX = 0f
        joystickY = 0f
        pressedButton = null
        service.applyControls(null, null, null)
        invalidate()
    }

    private fun updateStick(x: Float, y: Float, centerY: Float) {
        val maxDistance = joystickRadius - 14f
        val dx = x - joystickCenterX
        val dy = y - centerY
        val length = hypot(dx, dy)
        val scale = if (length > maxDistance) maxDistance / length else 1f
        joystickX = (dx * scale / maxDistance).coerceIn(-1f, 1f)
        joystickY = (dy * scale / maxDistance).coerceIn(-1f, 1f)
        invalidate()
    }

    private fun sendControls() {
        val hasStick = joystickPointerId != MotionEvent.INVALID_POINTER_ID
        service.applyControls(
            action = if (buttonPointerId != MotionEvent.INVALID_POINTER_ID) pressedButton?.action else null,
            steerX = if (hasStick) joystickX else null,
            steerY = if (hasStick) joystickY else null
        )
    }

    private fun hit(x: Float, y: Float, left: Float, top: Float, right: Float, bottom: Float) =
        x in left..right && y in top..bottom

    private fun drawCapsule(canvas: Canvas, rect: RectF, text: String, bright: Boolean) {
        paint.style = Paint.Style.FILL
        paint.color = if (bright) Color.argb(220, 13, 118, 148)
            else Color.argb(220, 12, 27, 40)
        canvas.drawRoundRect(rect, 12f, 12f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.3f
        paint.color = Color.argb(220, 91, 190, 205)
        canvas.drawRoundRect(rect, 12f, 12f, paint)
        drawText(canvas, text, rect.centerX(), rect.centerY() + 4f, 11f, Color.WHITE, true)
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
