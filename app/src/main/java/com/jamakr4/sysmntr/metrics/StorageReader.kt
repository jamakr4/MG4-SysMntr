package com.jamakr4.sysmntr.metrics

import android.os.Environment
import android.os.StatFs
import android.os.SystemClock

data class DiskCounters(
    val device: String,
    val operations: Long,
    val readBytes: Long,
    val writtenBytes: Long,
    /** Summed duration of all requests. */
    val requestMs: Long,
    /** Time with at least one request in flight. */
    val busyMs: Long,
)

object DiskMath {
    private val WHITESPACE = Regex("\\s+")
    private const val SECTOR = 512L // /proc/diskstats always counts in 512-byte sectors

    /** The internal chip: eMMC if present, else the first SCSI disk (UFS). Partitions are skipped. */
    fun parseDiskstats(text: String): DiskCounters? {
        val rows = text.lineSequence().map { it.trim().split(WHITESPACE) }.filter { it.size >= 13 }.associateBy { it[2] }
        val fields = rows["mmcblk0"] ?: rows["sda"] ?: return null
        val n = fields.drop(3).map { it.toLongOrNull() ?: return null }
        return DiskCounters(
            device = fields[2],
            operations = n[0] + n[4],
            readBytes = n[2] * SECTOR,
            writtenBytes = n[6] * SECTOR,
            requestMs = n[3] + n[7],
            busyMs = n[9],
        )
    }
}

class StorageReader {
    private var previous: DiskCounters? = null
    private var previousAt = 0L

    fun read(): StorageMetrics {
        val stat = try { StatFs(Environment.getDataDirectory().path) } catch (_: Exception) { null }
        val current = readFile("/proc/diskstats")?.let(DiskMath::parseDiskstats)
        val now = SystemClock.elapsedRealtime()
        val before = previous.takeIf { it?.device == current?.device }
        val elapsed = now - previousAt
        previous = current
        previousAt = now
        val base = StorageMetrics(
            totalBytes = stat?.totalBytes,
            freeBytes = stat?.availableBytes,
            device = current?.device,
            deviceBytes = current?.let { readLong("/sys/block/${it.device}/size") }?.times(512),
        )
        if (before == null || current == null || elapsed <= 0) return base
        val operations = current.operations - before.operations
        return base.copy(
            readBytesPerSecond = (current.readBytes - before.readBytes).coerceAtLeast(0) * 1000f / elapsed,
            writeBytesPerSecond = (current.writtenBytes - before.writtenBytes).coerceAtLeast(0) * 1000f / elapsed,
            activePercent = ((current.busyMs - before.busyMs) * 100f / elapsed).coerceIn(0f, 100f),
            responseMs = if (operations > 0) (current.requestMs - before.requestMs).toFloat() / operations else null,
        )
    }

    fun diagnostics() = buildString {
        appendLine("/proc/diskstats readable: ${readFile("/proc/diskstats") != null}, device: ${previous?.device}")
        // Possible replacements if /proc/diskstats is blocked
        for (path in listOf("/sys/block/mmcblk0/stat", "/sys/block/sda/stat", "/proc/vmstat")) {
            appendLine("$path readable: ${readFile(path) != null}")
        }
        appendLine("block devices: ${listNames("/sys/block").filterNot { it.startsWith("loop") || it.startsWith("ram") }}")
    }
}
