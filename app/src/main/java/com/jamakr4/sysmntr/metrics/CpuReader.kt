package com.jamakr4.sysmntr.metrics

import android.content.Context
import android.os.HardwarePropertiesManager

/** Counters since boot of one core. */
data class CpuTimes(val total: Long, val idle: Long)

object CpuMath {
    /** Core number -> counters from the `cpuN` lines of /proc/stat. */
    fun parseProcStat(text: String): Map<Int, CpuTimes> {
        val cores = HashMap<Int, CpuTimes>()
        for (line in text.lineSequence()) {
            if (!line.startsWith("cpu")) continue
            val fields = line.trim().split(WHITESPACE)
            val core = fields[0].removePrefix("cpu").toIntOrNull() ?: continue
            // guest and guest_nice are already part of user and nice, so only sum up to steal.
            val values = fields.drop(1).take(8).map { it.toLongOrNull() ?: return emptyMap() }
            if (values.size < 4) continue
            cores[core] = CpuTimes(values.sum(), values[3] + (values.getOrNull(4) ?: 0L))
        }
        return cores
    }

    /** Usage in percent between two samples; null without a usable difference. */
    fun percent(previous: CpuTimes?, current: CpuTimes?): Float? {
        if (previous == null || current == null) return null
        return percent(current.total - previous.total, current.idle - previous.idle)
    }

    /** Usage of all cores that are present in both samples. */
    fun totalPercent(previous: Map<Int, CpuTimes>, current: Map<Int, CpuTimes>): Float? {
        var total = 0L
        var idle = 0L
        for ((core, now) in current) {
            val before = previous[core] ?: continue
            if (now.total < before.total) continue // the core was offline and its counters restarted
            total += now.total - before.total
            idle += now.idle - before.idle
        }
        return percent(total, idle)
    }

    private fun percent(total: Long, idle: Long): Float? =
        if (total <= 0) null else ((total - idle) * 100f / total).coerceIn(0f, 100f)

    private val WHITESPACE = Regex("\\s+")
}

class CpuReader(context: Context, private val thermal: ThermalReader) {
    private val hardware = context.getSystemService(HardwarePropertiesManager::class.java)
    private val coreCount = Runtime.getRuntime().availableProcessors()
        .coerceAtLeast(listNames(CPU_ROOT).count { CORE.matches(it) })

    // Each source keeps its own counters, so switching never mixes them.
    private var previousHal = emptyMap<Int, CpuTimes>()
    private var previousProc = emptyMap<Int, CpuTimes>()
    private var halDenied = false
    private var source = "none"
    private var temperature: Float? = null

    fun read(slow: Boolean): CpuMetrics {
        var previous = previousHal
        var current = readHal()
        if (current.isNotEmpty()) {
            previousHal = current
            source = "HardwarePropertiesManager"
        } else {
            previous = previousProc
            current = readFile("/proc/stat")?.let(CpuMath::parseProcStat).orEmpty()
            previousProc = current
            source = if (current.isEmpty()) "none" else "/proc/stat"
        }
        if (slow) temperature = thermal.cpu()
        val load = readFile("/proc/loadavg")?.trim()?.split(' ')
        return CpuMetrics(
            usage = CpuMath.totalPercent(previous, current),
            cores = List(coreCount) { CpuMath.percent(previous[it], current[it]) },
            clockMhz = clock("scaling_cur_freq"),
            maxClockMhz = clock("cpuinfo_max_freq"),
            temperature = temperature,
            load1 = load?.getOrNull(0)?.toFloatOrNull(),
            threads = load?.getOrNull(3)?.substringAfter('/')?.toIntOrNull(),
        )
    }

    private fun readHal(): Map<Int, CpuTimes> {
        if (halDenied || hardware == null) return emptyMap()
        return try {
            val cores = HashMap<Int, CpuTimes>()
            hardware.cpuUsages.forEachIndexed { core, usage ->
                if (usage != null && usage.total > 0 && usage.active in 0..usage.total) {
                    cores[core] = CpuTimes(usage.total, usage.total - usage.active)
                }
            }
            cores
        } catch (_: SecurityException) {
            halDenied = true // Android 9 rejects callers without system privileges
            emptyMap()
        } catch (_: Exception) {
            emptyMap()
        }
    }

    /** Highest clock of all cores in MHz. */
    private fun clock(file: String): Int? =
        (0 until coreCount).mapNotNull { readLong("$CPU_ROOT/cpu$it/cpufreq/$file") }.maxOrNull()?.let { (it / 1000).toInt() }

    fun diagnostics() = buildString {
        appendLine("cores: $coreCount, usage source: $source, HAL denied: $halDenied")
        appendLine("/proc/stat readable: ${readFile("/proc/stat") != null}")
        for (core in 0 until coreCount) {
            appendLine("cpu$core: cur ${readLong("$CPU_ROOT/cpu$core/cpufreq/scaling_cur_freq")} kHz, " +
                "max ${readLong("$CPU_ROOT/cpu$core/cpufreq/cpuinfo_max_freq")} kHz")
        }
        // 0xd08 = Cortex-A72, 0xd04 = Cortex-A35, 0xd03 = Cortex-A53
        val parts = readFile("/proc/cpuinfo")?.lineSequence()
            ?.filter { it.startsWith("CPU part") }?.map { it.substringAfter(':').trim() }?.toList()
        appendLine("CPU parts: $parts")
    }

    private companion object {
        const val CPU_ROOT = "/sys/devices/system/cpu"
        val CORE = Regex("cpu\\d+")
    }
}
