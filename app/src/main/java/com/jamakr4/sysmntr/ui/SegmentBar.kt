package com.jamakr4.sysmntr.ui

import android.annotation.SuppressLint
import android.view.Gravity
import android.widget.LinearLayout
import com.jamakr4.sysmntr.R

/** Row of buttons with exactly one or no selected entry, in the launcher's segment style. */
@SuppressLint("ViewConstructor")
class SegmentBar(private val ui: Ui, labels: List<Int>, textSize: Int, padding: Int, radius: Int, onSelect: (Int) -> Unit) :
    LinearLayout(ui.context) {
    private val inner = radius - padding + 1

    init {
        background = ui.round(R.color.surface, radius)
        setPadding(ui.px(padding), ui.px(padding), ui.px(padding), ui.px(padding))
        labels.forEachIndexed { index, label ->
            addView(ui.text(textSize, medium = true).apply {
                setText(label)
                gravity = Gravity.CENTER
                isFocusable = true
                setOnClickListener { onSelect(index) }
            }, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f).apply { if (index > 0) marginStart = ui.px(padding) })
        }
    }

    fun select(selected: Int) {
        for (index in 0 until childCount) {
            val item = getChildAt(index) as android.widget.TextView
            val on = index == selected
            if (item.background != null && item.isSelected == on) continue
            item.isSelected = on
            item.setTextColor(ui.color(if (on) R.color.on_accent else R.color.text))
            item.background = ui.round(if (on) R.color.accent else R.color.transparent, inner)
        }
    }
}
