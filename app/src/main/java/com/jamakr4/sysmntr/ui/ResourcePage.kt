package com.jamakr4.sysmntr.ui

import android.content.Context
import android.os.Build
import com.jamakr4.sysmntr.R
import com.jamakr4.sysmntr.metrics.GpuMetrics
import com.jamakr4.sysmntr.metrics.History
import com.jamakr4.sysmntr.metrics.NetworkMetrics
import com.jamakr4.sysmntr.metrics.Series
import com.jamakr4.sysmntr.metrics.Snapshot
import com.jamakr4.sysmntr.vehicle.MobileState
import java.util.Locale

enum class Resource { CPU, MEMORY, STORAGE, MOBILE, WIFI, GPU }

class Chart(
    val label: String,
    val maxLabel: String,
    val max: Float,
    val values: FloatArray,
    val dashed: FloatArray? = null,
    val weight: Float = 1f,
    val rows: Int = 10,
)

enum class Mark { NONE, SOLID, DASHED }
class Stat(val label: String, val value: String, val mark: Mark = Mark.NONE)
class Composition(val used: Float, val cache: Float)

/** Everything one resource shows: its tile on the left and its detail page on the right. */
class ResourcePage(
    val resource: Resource,
    val title: String,
    val model: String,
    val summary: String,
    val color: Int,
    val tile: Chart,
    val charts: List<Chart>,
    val stats: List<Stat>,
    val specs: List<Stat>,
    val coreCharts: List<Chart> = emptyList(),
    val composition: Composition? = null,
)

/** Turns measurements into pages. A new resource only needs one more function here. */
class ResourcePages(private val context: Context) {
    private val locale: Locale = context.resources.configuration.locales[0]
    private val format = Format(locale)

    fun build(snapshot: Snapshot, history: History, mobile: MobileState): List<ResourcePage> = listOfNotNull(
        cpu(snapshot, history),
        memory(snapshot, history),
        storage(snapshot, history),
        network(
            Resource.MOBILE, R.string.mobile, R.color.graph_mobile, text(R.string.t_box), snapshot.mobile,
            history.mobileReceived, history.mobileSent,
            // The interface can be up without reception; only the T-Box itself knows whether there is a network.
            connection = mobile.type ?: if (mobile.noService) text(R.string.no_service) else Format.NONE,
        ),
        network(
            Resource.WIFI, R.string.wifi, R.color.graph_wifi, null, snapshot.wifi, history.wifiReceived, history.wifiSent,
            connection = when (snapshot.wifi.connected) {
                true -> text(R.string.connected)
                false -> text(R.string.not_connected)
                null -> Format.NONE
            },
        ),
        // No public API: the tile only exists if the system reveals at least one value.
        if (snapshot.gpu != GpuMetrics()) gpu(snapshot, history) else null,
    )

    private fun cpu(snapshot: Snapshot, history: History): ResourcePage {
        val cpu = snapshot.cpu
        val chart = percentChart(R.string.usage_percent, history.cpu.values)
        return ResourcePage(
            Resource.CPU, text(R.string.cpu), Build.HARDWARE.uppercase(Locale.ROOT),
            join(format.percent(cpu.usage), cpu.clockMhz?.let(format::gigahertz)),
            context.getColor(R.color.graph_cpu), chart, listOf(chart),
            listOf(
                Stat(text(R.string.usage), format.percent(cpu.usage)),
                Stat(text(R.string.clock), format.gigahertz(cpu.clockMhz)),
                Stat(text(R.string.temperature), format.celsius(cpu.temperature)),
                Stat(text(R.string.load), format.decimal(cpu.load1, 2, "").trim(Format.NBSP)),
                Stat(text(R.string.threads), format.count(cpu.threads)),
                Stat(text(R.string.uptime), format.duration(snapshot.uptimeMs)),
            ),
            listOf(
                Stat(text(R.string.cores), format.count(cpu.cores.size)),
                Stat(text(R.string.max_clock), format.gigahertz(cpu.maxClockMhz)),
                Stat(text(R.string.system), "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"),
            ),
            coreCharts = history.cores.mapIndexed { index, series ->
                Chart(context.getString(R.string.core, index), format.percent(cpu.cores.getOrNull(index)), 100f, series.values, rows = 4)
            },
        )
    }

    private fun memory(snapshot: Snapshot, history: History): ResourcePage {
        val memory = snapshot.memory
        val total = memory.totalBytes
        val used = memory.usedBytes
        val chart = Chart(text(R.string.memory_usage), format.bytes(total), 100f, history.memory.values)
        return ResourcePage(
            Resource.MEMORY, text(R.string.memory), format.bytes(total),
            "${format.bytes(used)} (${format.percent(memory.usedPercent)})",
            context.getColor(R.color.graph_memory), chart, listOf(chart),
            listOf(
                Stat(text(R.string.in_use), format.bytes(used)),
                Stat(text(R.string.available), format.bytes(memory.availableBytes)),
                Stat(text(R.string.cache), format.bytes(memory.cacheBytes)),
                Stat(text(R.string.free), format.bytes(memory.freeBytes)),
                Stat(text(R.string.zram_used), format.bytes(memory.swapUsedBytes)),
                Stat(text(R.string.memory_pressure), when (memory.low) {
                    true -> text(R.string.pressure_high)
                    false -> text(R.string.pressure_normal)
                    null -> Format.NONE
                }),
            ),
            listOf(
                Stat(text(R.string.usable), format.bytes(total)),
                Stat(text(R.string.zram_size), format.bytes(memory.swapTotalBytes)),
            ),
            composition = memory.cacheBytes?.let { cache ->
                if (total != null && used != null) Composition(used.toFloat() / total, cache.toFloat() / total) else null
            },
        )
    }

    private fun storage(snapshot: Snapshot, history: History): ResourcePage {
        val storage = snapshot.storage
        val read = history.storageRead.values
        val write = history.storageWrite.values
        val max = Format.axisMax(10f * Format.MB, read, write)
        val active = percentChart(R.string.active_time, history.storageActive.values, weight = 1.3f)
        val used = if (storage.totalBytes != null && storage.freeBytes != null) storage.totalBytes - storage.freeBytes else null
        val type = when {
            storage.device == null -> null
            storage.device.startsWith("mmcblk") -> "eMMC"
            else -> "UFS"
        }
        return ResourcePage(
            Resource.STORAGE, text(R.string.storage), join(text(R.string.internal_storage), type),
            if (storage.activePercent != null) join(type, format.percent(storage.activePercent))
            else context.getString(R.string.free_format, format.bytes(storage.freeBytes)),
            context.getColor(R.color.graph_storage), active,
            listOf(active, Chart(text(R.string.transfer_rate), format.decimal(max / Format.MB, 0, "MB/s"), max, read, write, rows = 4)),
            listOf(
                Stat(text(R.string.read), format.megabytesPerSecond(storage.readBytesPerSecond), Mark.SOLID),
                Stat(text(R.string.write), format.megabytesPerSecond(storage.writeBytesPerSecond), Mark.DASHED),
                Stat(text(R.string.response_time), format.decimal(storage.responseMs, 1, "ms")),
                Stat(text(R.string.used), format.bytes(used)),
                Stat(text(R.string.free), format.bytes(storage.freeBytes)),
            ),
            listOf(
                Stat(text(R.string.capacity), format.bytes(storage.deviceBytes)),
                Stat(text(R.string.data_partition), format.bytes(storage.totalBytes)),
                Stat(text(R.string.type), type ?: Format.NONE),
            ),
        )
    }

    private fun network(
        resource: Resource, title: Int, color: Int, device: String?, network: NetworkMetrics,
        receivedSeries: Series, sentSeries: Series, connection: String,
    ): ResourcePage {
        val received = receivedSeries.values
        val sent = sentSeries.values
        // The graph holds bytes per second; the axis steps are in Mbit/s.
        val max = Format.axisMax(125_000f, received, sent)
        val chart = Chart(text(R.string.throughput), format.decimal(max * 8 / 1e6f, 0, "Mbit/s"), max, received, sent)
        return ResourcePage(
            resource, text(title), join(device, network.interfaceName),
            if (resource == Resource.WIFI && network.connected == false) connection
            else "↓${Format.NBSP}${format.decimal(network.receivedBytesPerSecond?.times(8 / 1e6f), 1, "")}" +
                "↑${Format.NBSP}${format.megabitsPerSecond(network.sentBytesPerSecond)}",
            context.getColor(color), chart, listOf(chart),
            listOf(
                Stat(text(R.string.receive), format.megabitsPerSecond(network.receivedBytesPerSecond), Mark.SOLID),
                Stat(text(R.string.send), format.megabitsPerSecond(network.sentBytesPerSecond), Mark.DASHED),
                Stat(text(R.string.connection), connection),
                Stat(text(R.string.this_month), format.bytes(network.month?.let { it.received + it.sent })),
                Stat(text(R.string.since_start), format.bytes(sum(network.receivedBytes, network.sentBytes))),
                Stat(text(R.string.used_for_internet), when (network.active) {
                    true -> text(R.string.yes)
                    false -> text(R.string.no)
                    null -> Format.NONE
                }),
            ),
            listOf(
                Stat(text(R.string.adapter), network.interfaceName ?: Format.NONE),
                Stat(text(R.string.ipv4), network.address ?: Format.NONE),
                Stat(text(R.string.month_received), format.bytes(network.month?.received)),
                Stat(text(R.string.month_sent), format.bytes(network.month?.sent)),
            ),
        )
    }

    private fun gpu(snapshot: Snapshot, history: History): ResourcePage {
        val gpu = snapshot.gpu
        val chart = if (gpu.usage != null) percentChart(R.string.usage_percent, history.gpu.values)
        else Chart(text(R.string.temperature), format.celsius(100f), 100f, history.gpuTemperature.values)
        return ResourcePage(
            Resource.GPU, text(R.string.gpu), "Mali-T880 MP4",
            join(gpu.usage?.let(format::percent), gpu.clockMhz?.let(format::gigahertz), gpu.temperature?.let(format::celsius)),
            context.getColor(R.color.graph_gpu), chart, listOf(chart),
            listOf(
                Stat(text(R.string.usage), format.percent(gpu.usage)),
                Stat(text(R.string.clock), format.gigahertz(gpu.clockMhz)),
                Stat(text(R.string.temperature), format.celsius(gpu.temperature)),
            ),
            emptyList(),
        )
    }

    private fun percentChart(label: Int, values: FloatArray, weight: Float = 1f) =
        Chart(text(label), format.percent(100f), 100f, values, weight = weight)

    private fun sum(a: Long?, b: Long?): Long? = if (a == null || b == null) null else a + b
    private fun join(vararg parts: String?) = parts.filterNotNull().joinToString(" · ")
    private fun text(id: Int) = context.getString(id)
}
