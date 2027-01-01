package com.jamakr4.sysmntr.vehicle

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock

/**
 * Keeps one SAIC service bound while started and reconnects after a restart. If the service dies three times
 * within a minute right after connecting, it is left alone, so the car's own service stays alive.
 */
class SaicService(private val context: Context, private val intent: Intent) {
    private val main = Handler(Looper.getMainLooper())
    private val rebind = Runnable { bind() }

    // Main thread only.
    private var wanted = false
    private var bound = false
    private var connectedAt = 0L
    private var quickDeaths = 0
    private var firstQuickDeath = 0L
    private var givenUp = false

    @Volatile private var live: IBinder? = null

    /** The alive binder, or null. Any thread. */
    fun binder(): IBinder? = live?.takeIf { it.isBinderAlive }

    fun start() {
        if (wanted || givenUp) return
        wanted = true
        bind()
    }

    fun stop() {
        wanted = false
        main.removeCallbacks(rebind)
        unbind()
    }

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, service: IBinder) {
            if (!wanted) return
            live = service
            connectedAt = SystemClock.uptimeMillis()
        }

        override fun onServiceDisconnected(name: ComponentName) = onLost()
        override fun onBindingDied(name: ComponentName) = onLost()
        override fun onNullBinding(name: ComponentName) = stop()
    }

    private fun bind() {
        if (!wanted || bound) return
        bound = try {
            context.bindService(intent, connection, Context.BIND_AUTO_CREATE)
        } catch (_: Exception) {
            false
        }
        if (!bound) {
            // A failed bindService still has to be released.
            runCatching { context.unbindService(connection) }
            main.postDelayed(rebind, RETRY_MS)
        }
    }

    private fun unbind() {
        live = null
        if (bound) runCatching { context.unbindService(connection) }
        bound = false
    }

    private fun onLost() {
        if (!bound) return
        val now = SystemClock.uptimeMillis()
        if (live != null && now - connectedAt < QUICK_MS) {
            if (quickDeaths == 0 || now - firstQuickDeath > WINDOW_MS) {
                quickDeaths = 0
                firstQuickDeath = now
            }
            if (++quickDeaths >= MAX_DEATHS) givenUp = true
        }
        unbind()
        if (givenUp) wanted = false
        if (wanted) main.postDelayed(rebind, RETRY_MS)
    }

    private companion object {
        const val RETRY_MS = 3_000L
        const val QUICK_MS = 6_000L
        const val WINDOW_MS = 60_000L
        const val MAX_DEATHS = 3
    }
}
