package com.orion.pocketpad

import android.content.Context
import android.graphics.PointF

object TouchMap {
    private const val PREFS = "touch_map"

    private val defaults = mapOf(
        "gas" to PointF(0.92f, 0.82f),
        "brake" to PointF(0.80f, 0.82f),
        "handbrake" to PointF(0.70f, 0.82f),
        "camera" to PointF(0.92f, 0.68f),
        "lights" to PointF(0.72f, 0.68f),
        "horn" to PointF(0.84f, 0.68f),
        "lt" to PointF(0.70f, 0.92f),
        "rt" to PointF(0.84f, 0.92f),
        "back" to PointF(0.48f, 0.92f),
        "start" to PointF(0.56f, 0.92f)
    )

    fun get(context: Context, action: String): PointF {
        val fallback = defaults[action] ?: PointF(0.5f, 0.5f)
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return PointF(
            prefs.getFloat("${action}_x", fallback.x).coerceIn(0f, 1f),
            prefs.getFloat("${action}_y", fallback.y).coerceIn(0f, 1f)
        )
    }

    fun set(context: Context, action: String, x: Float? = null, y: Float? = null) {
        val current = get(context, action)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().apply {
            if (x != null) putFloat("${action}_x", x.coerceIn(0f, 1f))
            if (y != null) putFloat("${action}_y", y.coerceIn(0f, 1f))
        }.apply()
    }

    fun reset(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    }

    fun default(action: String): PointF =
        (defaults[action] ?: PointF(0.5f, 0.5f)).let { PointF(it.x, it.y) }
}
