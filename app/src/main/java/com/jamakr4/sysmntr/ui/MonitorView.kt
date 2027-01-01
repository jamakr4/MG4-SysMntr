package com.jamakr4.sysmntr.ui

import android.annotation.SuppressLint
import android.graphics.Typeface
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import com.jamakr4.sysmntr.MonitorViewModel
import com.jamakr4.sysmntr.R
import com.jamakr4.sysmntr.Tab

/** The whole screen: tabs, status bar and the selected page. Draws only what the view model holds. */
@SuppressLint("ViewConstructor")
class MonitorView(private val ui: Ui, private val model: MonitorViewModel) : FrameLayout(ui.context) {
    private val pages = ResourcePages(context)
    private val tabs = SegmentBar(ui, listOf(R.string.processes, R.string.performance), 22, 6, 22) {
        model.selectTab(if (it == 0) Tab.PROCESSES else Tab.PERFORMANCE)
    }
    private val status = StatusBarView(ui, onTimeLongPress = model::openDiagnostics)
    private val performance = PerformanceView(ui, model::selectResource, model::showCores)
    private val processes = ProcessesView(ui, model::sortBy)
    private val diagnosticsText = ui.text(18).apply {
        maxLines = Int.MAX_VALUE
        typeface = Typeface.MONOSPACE
    }
    private val diagnostics = ScrollView(context).apply { addView(diagnosticsText) }

    init {
        setBackgroundColor(ui.color(R.color.app_background))
        setPadding(ui.px(16), ui.px(16), ui.px(16), ui.px(16))
        addView(ui.column().apply {
            background = ui.round(R.color.panel, 20)
            setPadding(ui.px(24), ui.px(18), ui.px(24), ui.px(24))
            addView(ui.row().apply {
                addView(tabs, ui.lp(400, 68))
                addView(View(context), ui.lp(0, 1, 1f))
                addView(status, ui.lp(Ui.WRAP, 68))
            })
            addView(FrameLayout(context).apply {
                addView(performance)
                addView(processes)
                addView(diagnostics)
            }, ui.lp(Ui.FILL, 0, 1f, top = 16))
        }, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    fun render() {
        tabs.select(when (model.tab) {
            Tab.PROCESSES -> 0
            Tab.PERFORMANCE -> 1
            Tab.DIAGNOSTICS -> -1
        })
        status.render(model.status)
        performance.visible(model.tab == Tab.PERFORMANCE)
        processes.visible(model.tab == Tab.PROCESSES)
        diagnostics.visible(model.tab == Tab.DIAGNOSTICS)
        when (model.tab) {
            Tab.PERFORMANCE -> performance.render(
                pages.build(model.snapshot, model.history, model.status.mobile), model.resource, model.coresShown, model.history.ticks,
            )
            Tab.PROCESSES -> processes.render(model.processes, model.sort, model.snapshot)
            Tab.DIAGNOSTICS -> diagnosticsText.show(model.diagnostics ?: context.getString(R.string.measuring))
        }
    }
}
