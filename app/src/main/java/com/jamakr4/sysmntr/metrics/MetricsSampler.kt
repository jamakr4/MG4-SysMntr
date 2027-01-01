package com.jamakr4.sysmntr.metrics

import android.os.Handler
import android.os.HandlerThread
import android.os.Looper

/** Measures once per second on its own thread while started. Results arrive on the main thread. */
class MetricsSampler(private val source: MetricsSource, private val onSnapshot: (Snapshot) -> Unit) {
    private val main = Handler(Looper.getMainLooper())
    private var thread: HandlerThread? = null
    private var worker: Handler? = null

    /** Main thread only; drops results that arrive after [stop]. */
    private var session = 0

    @Volatile private var processesWanted = false
    private var round = 0 // worker thread

    fun start() {
        if (thread != null) return
        val current = ++session
        val next = HandlerThread("metrics").apply { start() }
        val handler = Handler(next.looper)
        thread = next
        worker = handler
        handler.post { round = 0 } // read the slow values right away
        handler.post(object : Runnable {
            override fun run() {
                val slow = round++ % SLOW_EVERY == 0
                val snapshot = source.sample(slow, processesWanted && slow)
                main.post { if (current == session) onSnapshot(snapshot) }
                handler.postDelayed(this, INTERVAL_MS)
            }
        })
    }

    fun stop() {
        session++
        worker?.removeCallbacksAndMessages(null)
        thread?.quit()
        thread = null
        worker = null
    }

    fun setProcessesWanted(wanted: Boolean) {
        if (wanted == processesWanted) return
        processesWanted = wanted
        if (wanted) worker?.post { round = 0 } // measure them in the next round
    }

    fun requestDiagnostics(onText: (String) -> Unit) {
        val current = session
        worker?.post {
            val text = source.diagnostics()
            main.post { if (current == session) onText(text) }
        }
    }

    private companion object {
        const val INTERVAL_MS = 1_000L
        const val SLOW_EVERY = 5
    }
}
