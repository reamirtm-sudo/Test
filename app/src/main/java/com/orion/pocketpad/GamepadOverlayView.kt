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
    val width: Float = 50f,
    val height: Float = 40f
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

    private val joystickCenterX = 72f
    private val joystickRadius = 46f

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

        // A very light tint, instead of the opaque full-width panel in v1.
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(42, 4, 12, 22)
        canvas.drawRoundRect(RectF(3f, 3f, w - 3f, h - 3f), 18f, 18f, paint)

        drawText(canvas, "POCKETPAD", 68f, 23f, 10f, Color.WHITE, true)
        drawCapsule(canvas, RectF(w - 103f, 7f, w - 56f, 37f), "−", false)
        drawCapsule(canvas, RectF(w - 51f, 7f, w - 5f, 37f), "OFF", false)

        val stickY = h - 66f
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(45, 28, 190, 210)
        canvas.drawCircle(joystickCenterX, stickY, joystickRadius, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        paint.color = Color.argb(210, 54, 205, 218)
        canvas.drawCircle(joystickCenterX, stickY, joystickRadius, paint)
        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(20, 185, 210)
        canvas.drawCircle(
            joystickCenterX + joystickX * 25f,
            stickY + joystickY * 25f,
            15f,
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
            paint.color = if (isPressed) Color.argb(225, 14, 145, 178)
                else Color.argb(125, 18, 38, 55)
            canvas.drawRoundRect(rect, 12f, 12f, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.3f
            paint.color = Color.argb(190, 88, 195, 207)
            canvas.drawRoundRect(rect, 12f, 12f, paint)
            drawText(
                canvas, button.label, button.centerX, button.centerY + 4f,
                12f, Color.WHITE, true
            )
        }

        canvas.restore()
    }

    private fun buttonSpecs(w: Float, h: Float): List<PadButton> = listOf(
        PadButton("LB", "lights", w - 174f, 58f, 48f, 34f),
        PadButton("RB", "horn", w - 65f, 58f, 48f, 34f),
        PadButton("LT", "lt", w - 174f, 101f, 48f, 34f),
        PadButton("RT", "rt", w - 65f, 101f, 48f, 34f),
        PadButton("Y", "camera", w - 92f, h - 126f),
        PadButton("X", "handbrake", w - 148f, h - 73f),
        PadButton("B", "brake", w - 36f, h - 73f),
        PadButton("A", "gas", w - 92f, h - 24f)
    )

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (collapsed) {
            if (event.actionMasked == MotionEvent.ACTION_UP) {
                service.setCollapsed(false)
            }
            return true
        }

        val w = width / density
        val h = height / density
        val stickY = h - 66f

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val index = event.actionIndex
                val pointerId = event.getPointerId(index)
                val x = event.getX(index) / density
                val y = event.getY(index) / density

                // Header actions are checked before the in-game controls.
                if (pointerId == event.getPointerId(0) && hit(x, y, w - 103f, 7f, w - 56f, 37f)) {
                    service.setCollapsed(true)
                    return true
                }
                if (pointerId == event.getPointerId(0) && hit(x, y, w - 51f, 7f, w - 5f, 37f)) {
                    service.turnOff()
                    return true
                }
                if (pointerId == event.getPointerId(0) && x < 120f && y < 42f) {
                    service.openSettings()
                    return true
                }

                if (joystickPointerId == MotionEvent.INVALID_POINTER_ID &&
                    hypot(x - joystickCenterX, y - stickY) <= joystickRadius + 18f
                ) {
                    joystickPointerId = pointerId
                    updateStick(x, y, stickY)
                    sendControls()
                    return true
                }

                val hitButton = buttonSpecs(w, h).firstOrNull {
                    abs(x - it.centerX) <= it.width / 2f + 6f &&
                        abs(y - it.centerY) <= it.height / 2f + 6f
                }
                if (hitButton != null && buttonPointerId == MotionEvent.INVALID_POINTER_ID) {
                    buttonPointerId = pointerId
                    pressedButton = hitButton
                    sendControls()
                    invalidate()
                    return true
                }
                return false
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
                val pointerId = event.getPointerId(event.actionIndex)
                finishPointer(pointerId)
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                releaseAll()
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
        paint.color = if (bright) Color.argb(190, 13, 118, 148)
            else Color.argb(175, 12, 27, 40)
        canvas.drawRoundRect(rect, 12f, 12f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.2f
        paint.color = Color.argb(190, 91, 190, 205)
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
