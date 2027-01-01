package com.jamakr4.sysmntr.metrics

import android.app.ActivityManager
import android.content.Context

object MemoryMath {
    /** Field name -> bytes. */
    fun parseMeminfo(text: String): Map<String, Long> = text.lineSequence().mapNotNull { line ->
        val kilobytes = line.substringAfter(':', "").trim().substringBefore(' ').toLongOrNull()
        kilobytes?.let { line.substringBefore(':') to it * 1024 }
    }.toMap()
}

class MemoryReader(context: Context) {
    private val activityManager = context.getSystemService(ActivityManager::class.java)

    fun read(): MemoryMetrics {
        val info = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(info)
        val valid = info.totalMem > 0 && info.availMem in 0..info.totalMem
        val meminfo = readFile("/proc/meminfo")?.let(MemoryMath::parseMeminfo).orEmpty()
        val swapTotal = meminfo["SwapTotal"]
        val swapFree = meminfo["SwapFree"]
        return MemoryMetrics(
            totalBytes = info.totalMem.takeIf { valid },
            availableBytes = info.availMem.takeIf { valid },
            freeBytes = meminfo["MemFree"],
            swapTotalBytes = swapTotal,
            swapUsedBytes = if (swapTotal != null && swapFree != null) swapTotal - swapFree else null,
            low = info.lowMemory.takeIf { valid },
        )
    }

    fun diagnostics() = buildString {
        appendLine(read().toString())
        appendLine("/proc/meminfo readable: ${readFile("/proc/meminfo") != null}")
    }
}
