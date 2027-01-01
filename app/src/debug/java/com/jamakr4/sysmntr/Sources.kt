package com.jamakr4.sysmntr

import android.content.Context
import com.jamakr4.sysmntr.metrics.*
import com.jamakr4.sysmntr.vehicle.*
import kotlin.math.sin
import kotlin.random.Random

/** Debug: made-up values, because the emulator has no SAIC services and hides most system values. */
object Sources {
    fun metrics(context: Context): MetricsSource = DemoMetricsSource(LiveMetricsSource(context))

    fun status(context: Context, onState: (StatusState) -> Unit): StatusSource = object : StatusSource {
        override fun start() = onState(StatusState(12f, Link.CONNECTED, Link.CONNECTED, MobileState("4G", 3)))
        override fun stop() = Unit
    }
}

private class DemoMetricsSource(private val live: MetricsSource) : MetricsSource {
    private val random = Random(7)
    private val startedAt = System.currentTimeMillis()
    private var n = 0

    override fun sample(slow: Boolean, withProcesses: Boolean): Snapshot {
        n++
        val cpu = (24 + 8 * sin(n / 6f) + noise(5f) + if (n % 23 < 3) 25f else 0f).coerceIn(1f, 100f)
        val burst = if (n % 19 < 4) 14f + noise(16f) else 0f
        val total = 3_970_000_000L
        val available = total * (39 - noise(2f)).toInt() / 100
        return Snapshot(
            cpu = CpuMetrics(
                usage = cpu,
                cores = List(6) { (cpu * (if (it < 2) 1.35f else .82f) * (.65f + noise(.7f))).coerceIn(0f, 100f) },
                clockMhz = (600 + cpu * 10).toInt(), maxClockMhz = 1600,
                temperature = 52 + cpu / 8, load1 = cpu / 16, threads = 1942,
            ),
            memory = MemoryMetrics(total, available, total * 15 / 100, 1_000_000_000, 312_000_000, false),
            storage = StorageMetrics(
                24_300_000_000, 5_900_000_000, (noise(1f) + burst / 2) * 1e6f, (noise(.6f) + burst) * 1e6f,
                (2 + burst * 2 + noise(3f)).coerceIn(0f, 100f), 1.2f + burst / 10, "mmcblk0", 31_000_000_000,
            ),
            mobile = NetworkMetrics(
                true, false, "tbox0", "192.168.225.47", (.3f + noise(.5f)) * 125_000, (.1f + noise(.2f)) * 125_000,
                37_000_000L + n * 60_000, 9_000_000L + n * 25_000, DataUsage(1_180_000_000, 164_000_000),
            ),
            wifi = NetworkMetrics(
                true, true, "wlan0", "192.168.43.21", (4 + noise(3f)) * 125_000, (.6f + noise(.6f)) * 125_000,
                84_000_000L + n * 600_000, 11_000_000L + n * 90_000, DataUsage(3_420_000_000, 410_000_000),
            ),
            gpu = GpuMetrics((24 + 9 * sin(n / 5f) + noise(10f)).coerceIn(0f, 100f), 450, 54f),
            uptimeMs = 10_020_000 + System.currentTimeMillis() - startedAt,
            processes = if (withProcesses) processes() else null,
        )
    }

    override fun diagnostics() = "DEMO VALUES (debug build). Real sources on this device:\n" + live.diagnostics()

    private fun processes() = DEMO.mapIndexed { index, (label, name, memory) ->
        ProcessMetrics(100 + index, label, name, index > 2, noise(if (index < 5) 8f else 2f), memory * 1_048_576L)
    }

    private fun noise(range: Float) = random.nextFloat() * range

    private companion object {
        val DEMO = listOf(
            Triple("ABettrLnchr", "com.jamakr4.abettrlnchr", 212),
            Triple("SysMntr", "com.jamakr4.sysmntr", 64),
            Triple("MG4Link", "com.allgo.app.androidauto", 178),
            Triple("Android-System", "system_server", 286),
            Triple("surfaceflinger", "surfaceflinger", 48),
            Triple("System-UI", "com.android.systemui", 134),
            Triple("Car service", "com.android.car", 72),
            Triple("Bluetooth", "com.android.bluetooth", 41),
            Triple("audioserver", "audioserver", 29),
            Triple("mediaserver", "mediaserver", 33),
            Triple("cameraserver", "cameraserver", 18),
            Triple("zygote64", "zygote64", 58),
        )
    }
}
