package com.jamakr4.sysmntr

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.jamakr4.sysmntr.metrics.History
import com.jamakr4.sysmntr.metrics.MetricsSampler
import com.jamakr4.sysmntr.metrics.ProcessMetrics
import com.jamakr4.sysmntr.metrics.Snapshot
import com.jamakr4.sysmntr.ui.Resource
import com.jamakr4.sysmntr.ui.Sort
import com.jamakr4.sysmntr.ui.SortColumn
import com.jamakr4.sysmntr.vehicle.StatusState

enum class Tab { PROCESSES, PERFORMANCE, DIAGNOSTICS }

/** Screen state. Survives the switch between day and night mode. Main thread only. */
class MonitorViewModel(application: Application) : AndroidViewModel(application) {
    var tab = Tab.PERFORMANCE; private set
    var resource = Resource.CPU; private set
    var coresShown = false; private set
    var sort = Sort(); private set
    var snapshot = Snapshot(); private set
    var processes: List<ProcessMetrics>? = null; private set
    var status = StatusState(); private set
    var diagnostics: String? = null; private set
    val history = History()

    /** Set by the visible activity; called after every change. */
    var onChange: (() -> Unit)? = null

    private val sampler = MetricsSampler(Sources.metrics(application)) { next ->
        snapshot = next
        history.add(next)
        next.processes?.let { processes = it }
        changed()
    }
    private val statusSource = Sources.status(application) { status = it; changed() }
    private var running = false

    /** Nothing is measured in the background: the monitor must not be part of the load it shows. */
    fun start() {
        if (running) return
        running = true
        history.clear()
        processes = null
        sampler.setProcessesWanted(tab == Tab.PROCESSES)
        sampler.start()
        statusSource.start()
        if (tab == Tab.DIAGNOSTICS) openDiagnostics()
    }

    fun stop() {
        if (!running) return
        running = false
        sampler.stop()
        statusSource.stop()
        status = StatusState() // old values must not look current after coming back
    }

    fun selectTab(next: Tab) {
        tab = next
        if (next != Tab.PROCESSES) processes = null
        sampler.setProcessesWanted(next == Tab.PROCESSES)
        changed()
    }

    /** Hidden page for checking in the car which sources are readable, since ADB is locked there. */
    fun openDiagnostics() {
        diagnostics = null
        selectTab(Tab.DIAGNOSTICS)
        sampler.requestDiagnostics { diagnostics = it; changed() }
    }

    fun selectResource(next: Resource) { resource = next; changed() }
    fun showCores(show: Boolean) { coresShown = show; changed() }
    fun sortBy(column: SortColumn) { sort = sort.toggle(column); changed() }

    override fun onCleared() = stop()

    private fun changed() { onChange?.invoke() }
}
