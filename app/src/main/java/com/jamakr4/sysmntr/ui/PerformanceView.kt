package com.jamakr4.sysmntr.ui

import android.annotation.SuppressLint
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import com.jamakr4.sysmntr.R

/** Resource list on the left, details of the selected resource on the right. */
@SuppressLint("ViewConstructor")
class PerformanceView(private val ui: Ui, private val onSelect: (Resource) -> Unit, onShowCores: (Boolean) -> Unit) :
    LinearLayout(ui.context) {
    private val list = ui.column()
    private val detail = ResourceDetailView(ui, onShowCores)

    init {
        addView(list, ui.lp(400, Ui.FILL))
        addView(detail, ui.lp(0, Ui.FILL, 1f, start = 32))
    }

    fun render(pages: List<ResourcePage>, selected: Resource, showCores: Boolean, ticks: Int) {
        val page = pages.firstOrNull { it.resource == selected } ?: pages.firstOrNull() ?: return
        list.fit(pages.size) { index ->
            list.addView(ResourceTile(ui), ui.lp(Ui.FILL, 0, 1f, top = if (index > 0) 8 else 0))
        }
        pages.forEachIndexed { index, item ->
            val tile = list.getChildAt(index) as ResourceTile
            tile.setOnClickListener { onSelect(item.resource) }
            tile.render(item, item === page, ticks)
        }
        detail.render(page, showCores, ticks)
    }
}

/** Adds or removes children until there are [count]. */
private fun ViewGroup.fit(count: Int, add: (Int) -> Unit) {
    while (childCount > count) removeViewAt(childCount - 1)
    while (childCount < count) add(childCount)
}

@SuppressLint("ViewConstructor")
private class ResourceTile(private val ui: Ui) : LinearLayout(ui.context) {
    private val graph = GraphView(ui, grid = false, radius = 8)
    private val title = ui.text(24)
    private val summary = ui.text(19, R.color.text_secondary)

    init {
        gravity = Gravity.CENTER_VERTICAL
        setPadding(ui.px(16), 0, ui.px(12), 0)
        isFocusable = true
        addView(graph, ui.lp(108, 70))
        addView(ui.column().apply {
            addView(title)
            addView(summary, ui.lp(Ui.WRAP, Ui.WRAP, top = 7))
        }, ui.lp(0, Ui.WRAP, 1f, start = 18))
    }

    fun render(page: ResourcePage, selected: Boolean, ticks: Int) {
        if (background == null || isSelected != selected) {
            isSelected = selected
            background = ui.round(if (selected) R.color.control else R.color.transparent, 16)
        }
        title.show(page.title)
        summary.show(page.summary)
        graph.render(page.color, page.tile.values, null, page.tile.max, 1, ticks)
    }
}

@SuppressLint("ViewConstructor")
private class ResourceDetailView(private val ui: Ui, onShowCores: (Boolean) -> Unit) : LinearLayout(ui.context) {
    private val title = ui.text(38)
    private val model = ui.text(22, R.color.text_secondary)
    private val coreSwitch = SegmentBar(ui, listOf(R.string.total, R.string.core_view), 19, 4, 16) { onShowCores(it == 1) }
    private val charts = ui.column()
    private val compositionLabel = ui.text(18, R.color.text_secondary)
    private val composition = CompositionView(ui)
    private val stats = ui.column()
    private val specs = ui.column()

    init {
        orientation = VERTICAL
        addView(ui.row().apply {
            addView(title)
            addView(coreSwitch, ui.lp(244, 52, start = 24))
            addView(View(context), ui.lp(0, 1, 1f))
            addView(model)
        }, ui.lp(Ui.FILL, 52))
        addView(charts, ui.lp(Ui.FILL, 0, 1f, top = 12))
        addView(compositionLabel, ui.lp(Ui.FILL, Ui.WRAP, top = 10))
        addView(composition, ui.lp(Ui.FILL, 44, top = 5))
        addView(LinearLayout(context).apply {
            addView(stats, ui.lp(0, Ui.WRAP, 1f))
            addView(specs, ui.lp(500, Ui.WRAP, start = 48))
        }, ui.lp(Ui.FILL, 136, top = 14))
        compositionLabel.setText(R.string.composition)
    }

    fun render(page: ResourcePage, showCores: Boolean, ticks: Int) {
        val cores = showCores && page.coreCharts.isNotEmpty()
        title.show(page.title)
        model.show(page.model)
        coreSwitch.visible(page.coreCharts.size > 1)
        coreSwitch.select(if (cores) 1 else 0)
        renderCharts(if (cores) page.coreCharts else page.charts, cores, page.color, ticks)
        compositionLabel.visible(page.composition != null)
        composition.visible(page.composition != null)
        page.composition?.let { composition.render(it, page.color) }
        renderStats(page.stats, page.color)
        specs.fit(page.specs.size) { specs.addView(SpecRow(ui), ui.lp(Ui.FILL, 32)) }
        page.specs.forEachIndexed { index, spec -> (specs.getChildAt(index) as SpecRow).render(spec) }
    }

    private fun renderCharts(items: List<Chart>, cores: Boolean, color: Int, ticks: Int) {
        val columns = if (cores) (items.size + 1) / 2 else 1
        val rows = (items.size + columns - 1) / columns
        val shape = listOf(items.size, columns, items.map { it.weight })
        if (charts.tag != shape) {
            charts.tag = shape
            charts.removeAllViews()
            for (row in 0 until rows) {
                val line = LinearLayout(context)
                for (column in 0 until columns) {
                    line.addView(ChartView(ui), ui.lp(0, Ui.FILL, 1f, start = if (column > 0) 16 else 0))
                }
                charts.addView(line, ui.lp(Ui.FILL, 0, items[row * columns].weight, top = if (row > 0) 10 else 0))
            }
        }
        for (slot in 0 until rows * columns) {
            val view = (charts.getChildAt(slot / columns) as ViewGroup).getChildAt(slot % columns) as ChartView
            val chart = items.getOrNull(slot)
            view.visibility = if (chart == null) INVISIBLE else VISIBLE
            if (chart != null) view.render(chart, color, showAxis = !cores && slot == items.lastIndex, ticks)
        }
    }

    private fun renderStats(items: List<Stat>, color: Int) {
        val rows = (items.size + STAT_COLUMNS - 1) / STAT_COLUMNS
        stats.fit(rows) { row ->
            val line = LinearLayout(context)
            repeat(STAT_COLUMNS) { line.addView(StatView(ui), ui.lp(0, Ui.FILL, 1f)) }
            stats.addView(line, ui.lp(Ui.FILL, 62, top = if (row > 0) 8 else 0))
        }
        for (slot in 0 until rows * STAT_COLUMNS) {
            val view = (stats.getChildAt(slot / STAT_COLUMNS) as ViewGroup).getChildAt(slot % STAT_COLUMNS) as StatView
            view.render(items.getOrNull(slot), color)
        }
    }

    private companion object {
        const val STAT_COLUMNS = 3
    }
}

@SuppressLint("ViewConstructor")
private class ChartView(private val ui: Ui) : LinearLayout(ui.context) {
    private val label = ui.text(18, R.color.text_secondary)
    private val max = ui.text(18, R.color.text_secondary)
    private val graph = GraphView(ui, grid = true, radius = 10)
    private val axis = ui.row()

    init {
        orientation = VERTICAL
        addView(ui.row().apply {
            addView(label, ui.lp(0, Ui.WRAP, 1f))
            addView(max)
        }, ui.lp(Ui.FILL, 22))
        addView(graph, ui.lp(Ui.FILL, 0, 1f, top = 4))
        axis.addView(ui.text(18, R.color.text_secondary).apply { setText(R.string.sixty_seconds) }, ui.lp(0, Ui.WRAP, 1f))
        axis.addView(ui.text(18, R.color.text_secondary).apply { text = "0" })
        addView(axis, ui.lp(Ui.FILL, 22, top = 4))
    }

    fun render(chart: Chart, color: Int, showAxis: Boolean, ticks: Int) {
        label.show(chart.label)
        max.show(chart.maxLabel)
        axis.visible(showAxis)
        graph.render(color, chart.values, chart.dashed, chart.max, chart.rows, ticks)
    }
}

/** Label and large value; the mark at the side is the legend for the solid and dashed line. */
@SuppressLint("ViewConstructor")
private class StatView(private val ui: Ui) : LinearLayout(ui.context) {
    private val mark = MarkView(ui)
    private val label = ui.text(18, R.color.text_secondary)
    private val value = ui.text(31)

    init {
        addView(mark, ui.lp(4, 56))
        // Takes the whole cell: with a wrapping column the label would be cut to the width of the value.
        addView(ui.column().apply {
            addView(label)
            addView(value, ui.lp(Ui.WRAP, Ui.WRAP, top = 3))
        }, ui.lp(0, Ui.WRAP, 1f))
    }

    fun render(stat: Stat?, color: Int) {
        visibility = if (stat == null) INVISIBLE else VISIBLE
        if (stat == null) return
        label.show(stat.label)
        value.show(stat.value)
        val marked = stat.mark != Mark.NONE
        mark.visible(marked)
        (label.parent as View).setPadding(if (marked) ui.px(12) else 0, 0, 0, 0)
        if (marked) mark.render(color, stat.mark == Mark.DASHED)
    }

    @SuppressLint("ViewConstructor")
    private class MarkView(private val ui: Ui) : View(ui.context) {
        private val dash = DashPathEffect(floatArrayOf(ui.pxf(6), ui.pxf(4)), 0f)
        private val paint = Paint().apply { style = Paint.Style.STROKE; strokeWidth = ui.pxf(3) }

        init {
            setLayerType(LAYER_TYPE_SOFTWARE, null) // dashed lines are not reliable on every hardware canvas
        }

        fun render(color: Int, dashed: Boolean) {
            val effect = if (dashed) dash else null
            if (paint.color == color && paint.pathEffect === effect) return
            paint.color = color
            paint.pathEffect = effect
            invalidate()
        }

        override fun onDraw(canvas: Canvas) = canvas.drawLine(width / 2f, 0f, width / 2f, height.toFloat(), paint)
    }
}

@SuppressLint("ViewConstructor")
private class SpecRow(ui: Ui) : LinearLayout(ui.context) {
    private val label = ui.text(19, R.color.text_secondary)
    private val value = ui.text(19)

    init {
        gravity = Gravity.CENTER_VERTICAL
        addView(label, ui.lp(210, Ui.WRAP))
        addView(value)
    }

    fun render(spec: Stat) {
        label.show(spec.label)
        value.show(spec.value)
    }
}

/** Bar showing how the memory is divided: in use, cache, free. */
@SuppressLint("ViewConstructor")
private class CompositionView(private val ui: Ui) : LinearLayout(ui.context) {
    private val used = part(R.string.in_use)
    private val cache = part(R.string.cache)
    private val free = part(R.string.free)

    init {
        clipToOutline = true
        listOf(used, cache, free).forEach { addView(it, ui.lp(0, Ui.FILL, 1f)) }
    }

    private fun part(label: Int) = ui.text(18).apply {
        setText(label)
        gravity = Gravity.CENTER_VERTICAL
        setPadding(ui.px(14), 0, 0, 0)
        // A narrow part stays without a label instead of showing a cut-off one.
        addOnLayoutChangeListener { view, left, _, right, _, _, _, _, _ ->
            val needed = paint.measureText(text.toString()) + 2 * view.paddingLeft
            setTextColor(ui.color(if (right - left >= needed) R.color.text else R.color.transparent))
        }
    }

    fun render(composition: Composition, color: Int) {
        if (background == null) {
            background = ui.round(R.color.transparent, 10)
            foreground = ui.round(R.color.transparent, 10).also { it.setStroke(ui.px(1.5f).coerceAtLeast(1), color) }
            used.setBackgroundColor(color and 0xFFFFFF or (0x57 shl 24))
            cache.setBackgroundColor(color and 0xFFFFFF or (0x24 shl 24))
        }
        // Whole percent steps are enough and spare a layout pass every second.
        val shares = listOf(composition.used, composition.cache, 1 - composition.used - composition.cache)
            .map { (it * 100).toInt().coerceAtLeast(0).toFloat() }
        if (tag == shares) return
        tag = shares
        shares.forEachIndexed { index, share ->
            val part = getChildAt(index)
            part.layoutParams = (part.layoutParams as LayoutParams).apply { weight = share }
        }
    }
}
