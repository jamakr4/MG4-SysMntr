package com.jamakr4.sysmntr.ui

import android.annotation.SuppressLint
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import com.jamakr4.sysmntr.R
import com.jamakr4.sysmntr.metrics.ProcessMetrics
import com.jamakr4.sysmntr.metrics.Snapshot

enum class SortColumn(val label: Int) {
    NAME(R.string.name), TYPE(R.string.type), CPU(R.string.cpu), MEMORY(R.string.memory)
}

data class Sort(val column: SortColumn = SortColumn.CPU, val descending: Boolean = true) {
    /** Tapping the same column reverses it; numbers start with the largest value. */
    fun toggle(next: SortColumn) =
        if (next == column) copy(descending = !descending) else Sort(next, next == SortColumn.CPU || next == SortColumn.MEMORY)

    fun apply(items: List<ProcessMetrics>): List<ProcessMetrics> {
        val byName = compareBy(String.CASE_INSENSITIVE_ORDER, ProcessMetrics::label)
        val order: Comparator<ProcessMetrics> = when (column) {
            SortColumn.NAME -> byName
            SortColumn.TYPE -> compareBy { it.system }
            SortColumn.CPU -> compareBy { it.cpuPercent ?: -1f }
            SortColumn.MEMORY -> compareBy { it.memoryBytes ?: -1L }
        }
        return items.sortedWith((if (descending) order.reversed() else order).then(byName))
    }
}

/** Table of running processes. The list only changes every five seconds, so rows do not jump while reading. */
@SuppressLint("ViewConstructor")
class ProcessesView(private val ui: Ui, private val onSort: (SortColumn) -> Unit) : LinearLayout(ui.context) {
    private val format = Format(resources.configuration.locales[0])
    private val headers = SortColumn.entries.map { Header(it) }
    private val empty = ui.text(22, R.color.text_secondary).apply { setText(R.string.measuring); gravity = Gravity.CENTER }
    private val rows = Rows()
    private val list = ListView(context).apply {
        divider = null
        selector = ui.round(R.color.transparent, 0)
        isVerticalScrollBarEnabled = false
        adapter = rows
    }
    private var shown: List<ProcessMetrics>? = null
    private var shownSort: Sort? = null

    init {
        orientation = VERTICAL
        addView(LinearLayout(context).apply {
            headers.forEach { addView(it, ui.lp(0, Ui.FILL, WEIGHTS[it.column.ordinal])) }
        }, ui.lp(Ui.FILL, 76))
        addView(line(), ui.lp(Ui.FILL, 1))
        addView(empty, ui.lp(Ui.FILL, 0, 1f))
        addView(list, ui.lp(Ui.FILL, 0, 1f))
    }

    fun render(processes: List<ProcessMetrics>?, sort: Sort, snapshot: Snapshot) {
        headers.forEach { it.render(sort, snapshot) }
        empty.visible(processes == null)
        list.visible(processes != null)
        if (processes == null || (processes === shown && sort == shownSort)) return
        shown = processes
        shownSort = sort
        rows.items = sort.apply(processes)
        rows.notifyDataSetChanged()
    }

    private fun line() = View(context).apply { setBackgroundColor(ui.color(R.color.line)) }

    private inner class Header(val column: SortColumn) : LinearLayout(context) {
        private val total = ui.text(26)
        private val label = ui.text(19)

        init {
            orientation = VERTICAL
            gravity = Gravity.CENTER_VERTICAL or if (column.ordinal >= NUMERIC) Gravity.END else Gravity.START
            setPadding(ui.px(20), 0, ui.px(20), 0)
            isFocusable = true
            setOnClickListener { onSort(column) }
            addView(total, ui.lp(Ui.WRAP, Ui.WRAP))
            addView(label, ui.lp(Ui.WRAP, Ui.WRAP, top = 4))
        }

        fun render(sort: Sort, snapshot: Snapshot) {
            val active = sort.column == column
            total.show(when (column) {
                SortColumn.CPU -> format.percent(snapshot.cpu.usage)
                SortColumn.MEMORY -> format.percent(snapshot.memory.usedPercent)
                else -> ""
            })
            val arrow = if (!active) "" else if (sort.descending) "  ↓" else "  ↑"
            label.show(context.getString(column.label) + arrow)
            label.setTextColor(ui.color(if (active) R.color.text else R.color.text_secondary))
        }
    }

    private inner class Rows : BaseAdapter() {
        var items = emptyList<ProcessMetrics>()
        override fun getCount() = items.size
        override fun getItem(position: Int) = items[position]
        override fun getItemId(position: Int) = items[position].pid.toLong()
        override fun isEnabled(position: Int) = false
        override fun getView(position: Int, recycled: View?, parent: ViewGroup): View =
            (recycled as? Row ?: Row()).apply { render(items[position]) }
    }

    private inner class Row : LinearLayout(context) {
        private val name = ui.text(22)
        private val process = ui.text(18, R.color.text_secondary)
        private val type = cell(R.color.text_secondary, Gravity.START)
        private val cpu = cell(R.color.text, Gravity.END)
        private val memory = cell(R.color.text, Gravity.END)

        init {
            orientation = VERTICAL
            addView(LinearLayout(context).apply {
                addView(ui.row().apply {
                    setPadding(ui.px(20), 0, ui.px(20), 0)
                    addView(name)
                    addView(process, ui.lp(Ui.WRAP, Ui.WRAP, start = 16))
                }, ui.lp(0, Ui.FILL, WEIGHTS[0]))
                listOf(type, cpu, memory).forEachIndexed { index, view -> addView(view, ui.lp(0, Ui.FILL, WEIGHTS[index + 1])) }
            }, ui.lp(Ui.FILL, 63))
            addView(line(), ui.lp(Ui.FILL, 1))
        }

        private fun cell(color: Int, side: Int) = ui.text(22, color).apply {
            gravity = Gravity.CENTER_VERTICAL or side
            setPadding(ui.px(20), 0, ui.px(20), 0)
        }

        fun render(item: ProcessMetrics) {
            name.show(item.label)
            process.show(if (item.processName == item.label) "" else item.processName)
            type.setText(if (item.system) R.string.type_system else R.string.type_app)
            cpu.show(format.decimal(item.cpuPercent, 1, "%"))
            memory.show(format.bytes(item.memoryBytes))
            heat(cpu, (item.cpuPercent ?: 0f) / 14f)
            heat(memory, (item.memoryBytes ?: 0L).toFloat() / (300 * Format.MB))
        }

        /** The busier, the stronger the cell is coloured. */
        private fun heat(cell: TextView, share: Float) {
            val base = ui.color(R.color.graph_cpu)
            val alpha = (255 * (.05f + .33f * share.coerceIn(0f, 1f))).toInt()
            cell.setBackgroundColor(Color.argb(alpha, Color.red(base), Color.green(base), Color.blue(base)))
        }
    }

    private companion object {
        val WEIGHTS = floatArrayOf(50f, 14f, 17f, 19f)
        const val NUMERIC = 2 // columns from here on are right-aligned
    }
}
