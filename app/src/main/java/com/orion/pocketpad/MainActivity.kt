package com.orion.pocketpad

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import kotlin.math.roundToInt

class MainActivity : Activity() {
    private lateinit var statusView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(28))
            setBackgroundColor(Color.rgb(8, 14, 24))
        }
        val scroll = ScrollView(this).apply { addView(page) }

        page.addView(label("POCKETPAD", 28f, Color.WHITE, true))
        page.addView(label("Геймпад поверх Car Parking Multiplayer 2", 15f, Color.LTGRAY))
        page.addView(space(18))

        statusView = label("", 14f, Color.rgb(80, 220, 190), true)
        page.addView(statusView)
        page.addView(space(10))
        page.addView(actionButton("Включить сервис управления") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })
        page.addView(space(8))
        page.addView(actionButton("ВЫКЛЮЧИТЬ геймпад") {
            PadAccessibilityService.disableFromActivity()
            refreshStatus()
        })
        page.addView(space(20))

        page.addView(label("Настройка точек касания", 19f, Color.WHITE, true))
        page.addView(label(
            "Сначала зайди в режим езды, чтобы на экране появились игровые кнопки. Затем подстрой координаты под них. На экране гаража газ, тормоз и руль игры не отображаются, поэтому в гараже проверить их нельзя.",
            13f, Color.LTGRAY
        ))
        page.addView(space(10))

        addPointEditor(page, "Центр игрового руля", "steer")
        addPointEditor(page, "A — Газ", "gas")
        addPointEditor(page, "B — Тормоз", "brake")
        addPointEditor(page, "X — Ручник", "handbrake")
        addPointEditor(page, "Y — Камера", "camera")
        addPointEditor(page, "LB — Дополнительная кнопка 1", "lights")
        addPointEditor(page, "RB — Дополнительная кнопка 2", "horn")
        addPointEditor(page, "LT — Дополнительная кнопка 3", "lt")
        addPointEditor(page, "RT — Дополнительная кнопка 4", "rt")

        page.addView(space(8))
        page.addView(actionButton("Сбросить координаты") {
            TouchMap.reset(this)
            recreate()
        })
        page.addView(space(16))
        page.addView(label(
            "Управление: нажми «−» на панели, чтобы свернуть её в маленький значок PAD. Нажми PAD, чтобы вернуть панель. Кнопка OFF полностью выключает сервис. В приложении также есть кнопка выключения.",
            13f, Color.LTGRAY
        ))
        page.addView(space(10))
        page.addView(label(
            "Приложение отправляет касания через Android Accessibility. Оно не меняет файлы игры и не является настоящим Bluetooth/Xbox-контроллером. Некоторые игровые экраны могут не принимать синтетические касания.",
            12f, Color.rgb(255, 205, 120)
        ))

        setContentView(scroll)
        refreshStatus()
    }

    override fun onResume() {
        super.onResume()
        if (::statusView.isInitialized) refreshStatus()
    }

    private fun refreshStatus() {
        val expected = ComponentName(this, PadAccessibilityService::class.java).flattenToString()
        val enabled = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        )?.split(':')?.contains(expected) == true

        statusView.text = if (enabled) {
            "● Сервис включён"
        } else {
            "○ Сервис выключен"
        }
    }

    private fun addPointEditor(parent: LinearLayout, title: String, action: String) {
        val point = TouchMap.get(this, action)
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(12))
            background = rounded(Color.rgb(18, 30, 45), dp(14))
        }
        card.addView(label(title, 15f, Color.WHITE, true))
        addAxisEditor(card, action, "X", point.x)
        addAxisEditor(card, action, "Y", point.y)
        parent.addView(card, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(10) })
    }

    private fun addAxisEditor(parent: LinearLayout, action: String, axis: String, initial: Float) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val value = label("$axis: ${(initial * 100).roundToInt()}%", 12f, Color.LTGRAY)
        row.addView(value, LinearLayout.LayoutParams(dp(54), dp(34)))
        val seek = SeekBar(this).apply {
            max = 100
            progress = (initial * 100).roundToInt()
        }
        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                value.text = "$axis: $progress%"
                if (axis == "X") TouchMap.set(this@MainActivity, action, x = progress / 100f)
                else TouchMap.set(this@MainActivity, action, y = progress / 100f)
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        })
        row.addView(seek, LinearLayout.LayoutParams(0, dp(36), 1f))
        parent.addView(row)
    }

    private fun actionButton(text: String, action: () -> Unit): Button =
        Button(this).apply {
            this.text = text
            isAllCaps = false
            textSize = 14f
            setTextColor(Color.WHITE)
            background = rounded(Color.rgb(20, 115, 150), dp(12))
            setPadding(dp(12), dp(8), dp(12), dp(8))
            setOnClickListener { action() }
        }

    private fun label(text: String, size: Float, color: Int, bold: Boolean = false) =
        TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }

    private fun space(height: Int) = View(this).apply {
        layoutParams = LinearLayout.LayoutParams(1, dp(height))
    }

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = radius.toFloat()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).roundToInt()
}
