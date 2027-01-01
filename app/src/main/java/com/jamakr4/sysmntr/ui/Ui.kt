package com.jamakr4.sysmntr.ui

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.DisplayMetrics
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import com.jamakr4.sysmntr.R

/** Shared sizes and building blocks. All sizes are given for the car's 1920 px wide display and scaled elsewhere. */
class Ui(val context: Context) {
    private val scale: Float = DisplayMetrics().let { metrics ->
        @Suppress("DEPRECATION")
        context.getSystemService(WindowManager::class.java).defaultDisplay.getRealMetrics(metrics)
        metrics.widthPixels / 1920f
    }

    fun px(size: Number): Int = (size.toFloat() * scale + .5f).toInt()
    fun pxf(size: Number): Float = size.toFloat() * scale
    fun color(id: Int): Int = context.getColor(id)

    fun text(size: Number, colorId: Int = R.color.text, medium: Boolean = false) = TextView(context).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_PX, pxf(size))
        setTextColor(color(colorId))
        includeFontPadding = false
        maxLines = 1
        // Equal digit widths, so changing values do not shift the text.
        fontFeatureSettings = "tnum"
        if (medium) typeface = MEDIUM
    }

    fun round(colorId: Int, radius: Number) = GradientDrawable().also {
        it.setColor(color(colorId))
        it.cornerRadius = pxf(radius)
    }

    fun row() = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
    fun column() = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

    /** Sizes in design pixels; [FILL] and [WRAP] are passed through. */
    fun lp(width: Int, height: Int, weight: Float = 0f, start: Int = 0, top: Int = 0) =
        LinearLayout.LayoutParams(size(width), size(height), weight).apply {
            marginStart = px(start)
            topMargin = px(top)
        }

    private fun size(value: Int) = if (value < 0) value else px(value)

    companion object {
        const val FILL = ViewGroup.LayoutParams.MATCH_PARENT
        const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
        private val MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
}

/** Changing text only when needed avoids a layout pass every second. */
fun TextView.show(value: String) {
    if (text.toString() != value) text = value
}

fun View.visible(visible: Boolean) {
    visibility = if (visible) View.VISIBLE else View.GONE
}
