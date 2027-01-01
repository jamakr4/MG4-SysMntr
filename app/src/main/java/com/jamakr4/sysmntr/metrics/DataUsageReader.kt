package com.jamakr4.sysmntr.metrics

import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.net.ConnectivityManager
import java.lang.reflect.Method
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/** Received and sent bytes. */
data class DataUsage(val received: Long, val sent: Long)

/**
 * Data used since the first of the month, from the statistics Android keeps itself. They survive restarts and
 * only cover the head unit, not what the T-Box transmits on its own.
 */
class DataUsageReader(context: Context) {
    private val statistics = context.getSystemService(NetworkStatsManager::class.java)

    // The public API only knows mobile and Wi-Fi, but the T-Box is an Ethernet network.
    private val ethernet: Any? = attempt {
        Class.forName("android.net.NetworkTemplate").getMethod("buildTemplateEthernet").invoke(null)
    }
    private val queryTemplate: Method? = attempt {
        NetworkStatsManager::class.java.getMethod(
            "querySummaryForDevice", Class.forName("android.net.NetworkTemplate"),
            Long::class.javaPrimitiveType, Long::class.javaPrimitiveType,
        )
    }

    fun mobile(): DataUsage? = attempt {
        if (ethernet == null) null
        else usage(queryTemplate?.invoke(statistics, ethernet, monthStart(), System.currentTimeMillis()) as? NetworkStats.Bucket)
    }

    fun wifi(): DataUsage? = attempt {
        usage(statistics.querySummaryForDevice(ConnectivityManager.TYPE_WIFI, null, monthStart(), System.currentTimeMillis()))
    }

    private fun usage(bucket: NetworkStats.Bucket?): DataUsage? = bucket?.let { DataUsage(it.rxBytes, it.txBytes) }

    private fun monthStart(): Long =
        ZonedDateTime.now().withDayOfMonth(1).truncatedTo(ChronoUnit.DAYS).toInstant().toEpochMilli()

    private fun <T> attempt(read: () -> T?): T? = try { read() } catch (_: Exception) { null }

    fun diagnostics() = "data usage this month: T-Box ${mobile()}, Wi-Fi ${wifi()}, Ethernet query available: " +
        "${ethernet != null && queryTemplate != null}\n"
}
