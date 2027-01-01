package com.jamakr4.sysmntr.ui

import android.annotation.SuppressLint
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Paint
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import com.jamakr4.sysmntr.R
import com.jamakr4.sysmntr.vehicle.Link
import com.jamakr4.sysmntr.vehicle.StatusState
import java.text.NumberFormat
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.abs

/** Outside temperature, time, Bluetooth, Wi-Fi and mobile network, like the launcher's top bar. */
@SuppressLint("ViewConstructor")
class StatusBarView(private val ui: Ui, onTimeLongPress: () -> Unit) : LinearLayout(ui.context) {
    private val locale = resources.configuration.locales[0]
    private val timeFormat = DateTimeFormatter.ofPattern("HH:mm", locale)
    private val numberFormat = NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 1 }
    private val temperature = ui.text(27, R.color.status)
    private val time = ui.text(27, R.color.status).apply { setOnLongClickListener { onTimeLongPress(); true } }
    private val bluetooth = ImageView(context)
    private val wifi = ImageView(context)
    private val network = ui.text(22, R.color.status)
    private val signal = SignalView(ui)

    init {
        gravity = Gravity.CENTER_VERTICAL
        addView(temperature)
        addView(time.apply { gravity = Gravity.CENTER; setPadding(ui.px(28), 0, ui.px(22), 0) }, ui.lp(Ui.WRAP, Ui.FILL))
        addView(bluetooth, ui.lp(24, 24))
        addView(wifi, ui.lp(30, 30, start = 10))
        addView(network, ui.lp(Ui.WRAP, Ui.WRAP, start = 16))
        addView(signal, ui.lp(27, 27, start = 8))
    }

    fun render(state: StatusState) {
        time.show(LocalTime.now().format(timeFormat))
        val degrees = state.outsideTemperature?.let { numberFormat.format(if (abs(it) < .05f) 0f else it) } ?: Format.NONE
        temperature.show("$degrees${Format.NBSP}°C")
        bluetooth.setImageResource(if (state.bluetooth == Link.OFF) R.drawable.ic_bluetooth_off else R.drawable.ic_bluetooth)
        tint(bluetooth, state.bluetooth == Link.CONNECTED)
        // The car is hardly ever on Wi-Fi, so the icon only appears with a connection.
        wifi.visible(state.wifi == Link.CONNECTED || state.wifi == Link.NO_INTERNET)
        wifi.setImageResource(if (state.wifi == Link.NO_INTERNET) R.drawable.ic_wifi_alert else R.drawable.ic_wifi)
        tint(wifi, true)
        network.visible(state.mobile.type != null)
        network.show(state.mobile.type.orEmpty())
        signal.render(state.mobile.level, state.mobile.noService)
    }

    private fun tint(icon: ImageView, active: Boolean) {
        icon.imageTintList = ColorStateList.valueOf(ui.color(if (active) R.color.status else R.color.status_inactive))
    }

    /** Four reception bars, crossed out without service. */
    @SuppressLint("ViewConstructor")
    private class SignalView(private val ui: Ui) : View(ui.context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
        private var level = 0
        private var noService = false

        fun render(level: Int?, noService: Boolean) {
            this.level = level ?: 0
            this.noService = noService
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            val unit = width / 16f
            for (bar in 0..3) {
                paint.color = ui.color(if (bar < level) R.color.status else R.color.signal_inactive)
                val x = (1 + bar * 4) * unit
                canvas.drawRoundRect(x, (11 - bar * 3) * unit, x + 2 * unit, 14 * unit, unit / 2, unit / 2, paint)
            }
            if (noService) {
                paint.color = ui.color(R.color.status)
                paint.strokeWidth = 1.2f * unit
                canvas.drawLine(2 * unit, 2 * unit, 14 * unit, 14 * unit, paint)
            }
        }
    }
}
