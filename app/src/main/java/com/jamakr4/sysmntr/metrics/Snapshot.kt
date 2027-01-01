package com.jamakr4.sysmntr.metrics

/** One measurement round. `null` always means "not readable", never zero. */
data class Snapshot(
    val cpu: CpuMetrics = CpuMetrics(),
    val memory: MemoryMetrics = MemoryMetrics(),
    val storage: StorageMetrics = StorageMetrics(),
    val mobile: NetworkMetrics = NetworkMetrics(),
    val wifi: NetworkMetrics = NetworkMetrics(),
    val gpu: GpuMetrics = GpuMetrics(),
    val uptimeMs: Long = 0,
    /** Only filled while the processes tab is open; null = not measured in this round. */
    val processes: List<ProcessMetrics>? = null,
)

data class CpuMetrics(
    val usage: Float? = null,
    /** One entry per core, null for a core that is offline or not readable. */
    val cores: List<Float?> = emptyList(),
    val clockMhz: Int? = null,
    val maxClockMhz: Int? = null,
    val temperature: Float? = null,
    val load1: Float? = null,
    val threads: Int? = null,
)

data class MemoryMetrics(
    val totalBytes: Long? = null,
    val availableBytes: Long? = null,
    val freeBytes: Long? = null,
    val swapTotalBytes: Long? = null,
    val swapUsedBytes: Long? = null,
    val low: Boolean? = null,
) {
    val usedBytes: Long? get() = if (totalBytes != null && availableBytes != null) totalBytes - availableBytes else null

    /** Available memory that is filled with reusable data. */
    val cacheBytes: Long?
        get() = if (availableBytes != null && freeBytes != null) (availableBytes - freeBytes).coerceAtLeast(0) else null
    val usedPercent: Float?
        get() = usedBytes?.let { used -> totalBytes?.takeIf { it > 0 }?.let { used * 100f / it } }
}

data class StorageMetrics(
    val totalBytes: Long? = null,
    val freeBytes: Long? = null,
    val readBytesPerSecond: Float? = null,
    val writeBytesPerSecond: Float? = null,
    val activePercent: Float? = null,
    val responseMs: Float? = null,
    val device: String? = null,
    val deviceBytes: Long? = null,
)

data class NetworkMetrics(
    val connected: Boolean? = null,
    /** The system currently uses this network for internet traffic. */
    val active: Boolean? = null,
    val interfaceName: String? = null,
    val address: String? = null,
    val receivedBytesPerSecond: Float? = null,
    val sentBytesPerSecond: Float? = null,
    /** Since the last restart. */
    val receivedBytes: Long? = null,
    val sentBytes: Long? = null,
    /** Since the first of the month. */
    val month: DataUsage? = null,
)

data class GpuMetrics(
    val usage: Float? = null,
    val clockMhz: Int? = null,
    val temperature: Float? = null,
)

data class ProcessMetrics(
    val pid: Int,
    val label: String,
    val processName: String,
    val system: Boolean,
    val cpuPercent: Float?,
    val memoryBytes: Long?,
)
