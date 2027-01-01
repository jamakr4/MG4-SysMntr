package com.jamakr4.sysmntr.ui

import android.annotation.SuppressLint
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View

/** One graph: frame, moving grid, filled line and optionally a dashed second line. Newest value on the right. */
@SuppressLint("ViewConstructor")
class GraphView(private val ui: Ui, private val grid: Boolean, radius: Int) : View(ui.context) {
    private val radius = ui.pxf(radius)
    private val inset = ui.pxf(1.5f) / 2
    private val frame = RectF()
    private val outline = Path()
    private val path = Path()
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeWidth = ui.pxf(if (grid) 2.5f else 2f)
    }
    private val dashedLine = Paint(line).apply { pathEffect = DashPathEffect(floatArrayOf(ui.pxf(7), ui.pxf(5)), 0f) }
    private val thin = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = ui.pxf(1) }
    private val border = Paint(thin).apply { strokeWidth = ui.pxf(1.5f) }

    private var values = FloatArray(0)
    private var dashed: FloatArray? = null
    private var max = 1f
    private var rows = 10
    private var ticks = 0

    fun render(color: Int, values: FloatArray, dashed: FloatArray?, max: Float, rows: Int, ticks: Int) {
        this.values = values
        this.dashed = dashed
        this.max = max
        this.rows = rows
        this.ticks = ticks
        fill.color = color; fill.alpha = 46
        line.color = color
        dashedLine.color = color
        thin.color = color; thin.alpha = 51
        border.color = color
        invalidate()
    }

    override fun onSizeChanged(width: Int, height: Int, oldWidth: Int, oldHeight: Int) {
        frame.set(inset, inset, width - inset, height - inset)
        outline.reset()
        outline.addRoundRect(frame, radius, radius, Path.Direction.CW)
    }

    override fun onDraw(canvas: Canvas) {
        if (values.size < 2) return
        val checkpoint = canvas.save()
        canvas.clipPath(outline)
        if (grid) drawGrid(canvas)
        drawSeries(canvas, values, true, line)
        dashed?.let { drawSeries(canvas, it, false, dashedLine) }
        canvas.restoreToCount(checkpoint)
        canvas.drawPath(outline, border)
    }

    private fun drawGrid(canvas: Canvas) {
        for (row in 1 until rows) {
            val y = frame.top + frame.height() * row / rows
            canvas.drawLine(frame.left, y, frame.right, y, thin)
        }
        val step = frame.width() / (values.size - 1)
        var slot = GRID_SECONDS - ticks % GRID_SECONDS
        while (slot < values.size) {
            val x = frame.left + slot * step
            canvas.drawLine(x, frame.top, x, frame.bottom, thin)
            slot += GRID_SECONDS
        }
    }

    /** NaN interrupts the line: a missing reading is a gap, not zero. */
    private fun drawSeries(canvas: Canvas, data: FloatArray, filled: Boolean, paint: Paint) {
        var start = 0
        while (start < data.size) {
            if (data[start].isNaN()) { start++; continue }
            var end = start
            while (end + 1 < data.size && !data[end + 1].isNaN()) end++
            path.reset()
            path.moveTo(x(start), y(data[start]))
            // A single reading would be invisible as a line, so give it half a second of width.
            if (end == start) path.lineTo(x(start) - frame.width() / data.size / 2, y(data[start]))
            for (i in start + 1..end) path.lineTo(x(i), y(data[i]))
            canvas.drawPath(path, paint)
            if (filled && end > start) {
                path.lineTo(x(end), frame.bottom)
                path.lineTo(x(start), frame.bottom)
                path.close()
                canvas.drawPath(path, fill)
            }
            start = end + 1
        }
    }

    private fun x(index: Int) = frame.left + frame.width() * index / (values.size - 1)
    private fun y(value: Float) = frame.bottom - inset - (frame.height() - 4 * inset) * (value / max).coerceIn(0f, 1f)

    private companion object {
        const val GRID_SECONDS = 6
    }
}
