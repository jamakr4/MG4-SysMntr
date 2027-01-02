package com.jamakr4.sysmntr.metrics

/**
 * There is no public API for GPU usage. Only files with a known format are evaluated; the other candidates
 * are listed raw in the diagnostics so a parser can be added once their format on the car is known.
 */
class GpuReader(private val thermal: ThermalReader) {
    private val devfreq: String? = listNames(DEVFREQ).firstOrNull { name -> GPU_NAMES.any { it in name.lowercase() } }
    private val usageFile: String? = GED_FILES.firstOrNull { parseGed(readFile(it)) != null }
    private var temperature: Float? = null

    fun read(slow: Boolean): GpuMetrics {
        if (slow) temperature = thermal.gpu()
        return GpuMetrics(
            usage = usageFile?.let { parseGed(readFile(it)) },
            clockMhz = devfreq?.let { readLong("$DEVFREQ/$it/cur_freq") }?.let { (it / 1_000_000).toInt() },
            temperature = temperature,
        )
    }

    fun diagnostics() = buildString {
        appendLine("usage file: $usageFile, devfreq: ${listNames(DEVFREQ)}")
        for (path in DIRECTORIES) appendLine("$path: ${listNames(path).take(20)}")
        for (path in GED_FILES + RAW_CANDIDATES) {
            appendLine("$path: ${readFile(path)?.trim()?.take(160)?.replace('\n', '|') ?: "not readable"}")
        }
    }

    companion object {
        private const val DEVFREQ = "/sys/class/devfreq"
        private val GPU_NAMES = listOf("mali", "gpu", "mfg")
        private val GED_FILES = listOf(
            "/sys/kernel/ged/hal/gpu_utilization",
            "/sys/kernel/debug/ged/hal/gpu_utilization",
        )
        private val DIRECTORIES = listOf(
            "/proc/mali", "/proc/mtk_mali", "/proc/gpufreq", "/sys/kernel/ged/hal", "/sys/module/ged/parameters",
            "/sys/class/misc/mali0/device",
        )
        private val RAW_CANDIDATES = listOf(
            "/proc/gpufreq/gpufreq_var_dump",
            "/sys/module/ged/parameters/gpu_loading",
            "/proc/mali/utilization",
            "/proc/mtk_mali/utilization",
            "/sys/class/misc/mali0/device/utilization",
            "/sys/class/misc/mali0/device/gpuinfo",
        )

        /** MediaTek GED prints "load block idle" in percent. */
        fun parseGed(text: String?): Float? =
            text?.trim()?.split(Regex("\\s+"))?.takeIf { it.size == 3 }
                ?.map { it.toFloatOrNull() ?: return null }?.takeIf { it.all { v -> v in 0f..100f } }?.first()
    }
}
