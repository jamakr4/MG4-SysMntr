package com.jamakr4.sysmntr.metrics

import android.content.Context
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import java.io.File
import java.io.FileOutputStream

/** Real values. A reader that fails must never take the others down with it. */
class LiveMetricsSource(private val context: Context) : MetricsSource {
    private val thermal = ThermalReader(context)
    private val cpu = CpuReader(context, thermal)
    private val memory = MemoryReader(context)
    private val storage = StorageReader()
    private val network = NetworkReader(context)
    private val gpu = GpuReader(thermal)
    private val processes = ProcessReader(context)

    override fun sample(slow: Boolean, withProcesses: Boolean): Snapshot {
        val networks = attempt { network.read() }
        return Snapshot(
            cpu = attempt { cpu.read(slow) } ?: CpuMetrics(),
            memory = attempt { memory.read() } ?: MemoryMetrics(),
            storage = attempt { storage.read() } ?: StorageMetrics(),
            mobile = networks?.mobile ?: NetworkMetrics(),
            wifi = networks?.wifi ?: NetworkMetrics(),
            gpu = attempt { gpu.read(slow) } ?: GpuMetrics(),
            uptimeMs = SystemClock.elapsedRealtime(),
            processes = if (withProcesses) attempt { processes.read() } else null,
        )
    }

    override fun diagnostics() = buildString {
        appendLine("Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}), ${Build.HARDWARE}, ${Build.DEVICE}, ${Build.DISPLAY}")
        section("CPU") { cpu.diagnostics() }
        section("Temperature") { thermal.diagnostics() }
        section("RAM") { memory.diagnostics() }
        section("Storage") { storage.diagnostics() }
        section("Network") { network.diagnostics() }
        section("GPU") { gpu.diagnostics() }
        section("Processes") { processes.diagnostics() }
        // Could supply load and CPU per process if /proc is blocked
        section("Service cpuinfo") { dump("cpuinfo").lineSequence().take(12).joinToString("\n", postfix = "\n") }
    }

    /** Same output as `dumpsys <service>`; needs the system UID. */
    private fun dump(service: String): String {
        val binder = Class.forName("android.os.ServiceManager").getMethod("getService", String::class.java)
            .invoke(null, service) as? IBinder ?: return "not available"
        val file = File(context.cacheDir, "dump.txt")
        FileOutputStream(file).use { binder.dump(it.fd, emptyArray()) }
        return file.readText()
    }

    private fun StringBuilder.section(title: String, text: () -> String) {
        append("\n== ").append(title).append(" ==\n")
        append(try { text() } catch (error: Exception) { "$error\n" })
    }

    private fun <T> attempt(read: () -> T): T? = try { read() } catch (_: Exception) { null }
}
