package com.jamakr4.sysmntr.metrics

import android.app.ActivityManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Process
import android.os.SystemClock
import android.system.Os
import android.system.OsConstants

object ProcessMath {
    /** CPU ticks (user + system) and start time from /proc/<pid>/stat; the name may contain spaces and brackets. */
    fun parseStat(text: String): Pair<Long, Long>? {
        val fields = text.substringAfterLast(')').trim().split(' ')
        val user = fields.getOrNull(11)?.toLongOrNull() ?: return null
        val system = fields.getOrNull(12)?.toLongOrNull() ?: return null
        val start = fields.getOrNull(19)?.toLongOrNull() ?: return null
        return user + system to start
    }
}

/** Running processes. Read only: nothing is ever stopped from here. */
class ProcessReader(context: Context) {
    private class App(val label: String, val system: Boolean)
    private class Ticks(val ticks: Long, val start: Long)
    private class Memory(val bytes: Long, val at: Long)

    private val activityManager = context.getSystemService(ActivityManager::class.java)
    private val packages = context.packageManager
    private val cores = Runtime.getRuntime().availableProcessors()
    private val ticksPerSecond = Os.sysconf(OsConstants._SC_CLK_TCK).takeIf { it > 0 } ?: 100L
    private val apps = HashMap<String, App?>()
    private var previous = emptyMap<Int, Ticks>()
    private var previousAt = 0L
    private val memory = HashMap<Int, Memory>()

    fun read(): List<ProcessMetrics> {
        // pid -> process name; native processes come from /proc, if the system lets us see them.
        val names = LinkedHashMap<Int, String>()
        val owners = HashMap<Int, String>()
        activityManager.runningAppProcesses.orEmpty().forEach {
            names[it.pid] = it.processName
            it.pkgList?.firstOrNull()?.let { owner -> owners[it.pid] = owner }
        }
        for (pid in visiblePids()) {
            if (pid in names) continue
            // Kernel threads have an empty command line.
            val command = readFile("/proc/$pid/cmdline")?.substringBefore('\u0000')?.trim().orEmpty()
            if (command.isNotEmpty()) names[pid] = command.substringAfterLast('/')
        }

        val now = SystemClock.elapsedRealtime()
        val current = HashMap<Int, Ticks>()
        for (pid in names.keys) {
            readFile("/proc/$pid/stat")?.let(ProcessMath::parseStat)?.let { current[pid] = Ticks(it.first, it.second) }
        }
        val capacityTicks = (now - previousAt) * ticksPerSecond * cores / 1000f
        refreshMemory(names.keys, now)

        val result = names.map { (pid, name) ->
            val app = app(owners[pid] ?: name.substringBefore(':'))
            val before = previous[pid]
            val after = current[pid]
            val cpu = if (before != null && after != null && before.start == after.start && capacityTicks > 0) {
                ((after.ticks - before.ticks) * 100f / capacityTicks).coerceIn(0f, 100f)
            } else null
            ProcessMetrics(pid, app?.label ?: name, name, app?.system ?: true, cpu, memory[pid]?.bytes)
        }
        previous = current
        previousAt = now
        return result
    }

    /** PSS is expensive, so each round refreshes only the processes that waited longest. */
    private fun refreshMemory(pids: Set<Int>, now: Long) {
        memory.keys.retainAll(pids)
        val due = pids.sortedBy { memory[it]?.at ?: 0L }.take(MEMORY_PER_ROUND).toIntArray()
        if (due.isEmpty()) return
        try {
            activityManager.getProcessMemoryInfo(due).forEachIndexed { index, info ->
                if (info.totalPss > 0) {
                    memory[due[index]] = Memory(info.totalPss * 1024L, now)
                } else {
                    memory.remove(due[index])
                }
            }
        } catch (_: Exception) {
            // stays unknown
        }
    }

    private fun app(packageName: String): App? = apps.getOrPut(packageName) {
        try {
            val info = packages.getApplicationInfo(packageName, 0)
            App(info.loadLabel(packages).toString(), info.flags and ApplicationInfo.FLAG_SYSTEM != 0)
        } catch (_: PackageManager.NameNotFoundException) {
            null
        }
    }

    private fun visiblePids(): List<Int> = listNames("/proc").mapNotNull { it.toIntOrNull() }

    fun diagnostics() = buildString {
        val running = activityManager.runningAppProcesses.orEmpty().map { it.pid }
        val foreign = running.filter { it != Process.myPid() }
        appendLine("uid: ${Process.myUid()}, apps from ActivityManager: ${running.size}, pids in /proc: ${visiblePids().size}")
        appendLine("readable /proc/<pid>/stat of other apps: ${foreign.count { readFile("/proc/$it/stat") != null }} of ${foreign.size}")
        appendLine("readable /proc/<pid>/io of other apps: ${foreign.count { readFile("/proc/$it/io") != null }} of ${foreign.size}")
    }

    private companion object {
        const val MEMORY_PER_ROUND = 24
    }
}
