package com.jamakr4.sysmntr

import android.content.Context
import com.jamakr4.sysmntr.metrics.LiveMetricsSource
import com.jamakr4.sysmntr.metrics.MetricsSource
import com.jamakr4.sysmntr.vehicle.LiveStatusSource
import com.jamakr4.sysmntr.vehicle.StatusSource
import com.jamakr4.sysmntr.vehicle.StatusState

/** Release: real values. */
object Sources {
    fun metrics(context: Context): MetricsSource = LiveMetricsSource(context)
    fun status(context: Context, onState: (StatusState) -> Unit): StatusSource = LiveStatusSource(context, onState)
}
