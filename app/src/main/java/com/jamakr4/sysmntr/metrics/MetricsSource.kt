package com.jamakr4.sysmntr.metrics

/** Where the values come from: the real system, or demo values in debug builds. Called on one worker thread. */
interface MetricsSource {
    /** [slow] is true on the first and then every fifth round, for values that are expensive to read. */
    fun sample(slow: Boolean, withProcesses: Boolean): Snapshot

    /** Plain text listing which sources are readable on this device. */
    fun diagnostics(): String
}
