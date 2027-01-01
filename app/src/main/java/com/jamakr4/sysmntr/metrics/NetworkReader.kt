package com.jamakr4.sysmntr.metrics

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.os.SystemClock
import java.net.Inet4Address

object NetworkMath {
    /** Interface -> received and sent bytes since boot. */
    fun parseNetDev(text: String): Map<String, Pair<Long, Long>> = text.lineSequence().mapNotNull { line ->
        if (':' !in line) return@mapNotNull null
        val fields = line.substringAfter(':').trim().split(Regex("\\s+"))
        val received = fields.getOrNull(0)?.toLongOrNull() ?: return@mapNotNull null
        val sent = fields.getOrNull(8)?.toLongOrNull() ?: return@mapNotNull null
        line.substringBefore(':').trim() to (received to sent)
    }.toMap()
}

/** Traffic of the network the system currently uses, whether that is Wi-Fi or the car's mobile connection. */
class NetworkReader(context: Context) {
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)
    private var previous: Pair<Long, Long>? = null
    private var previousKey: String? = null
    private var previousAt = 0L

    fun read(): NetworkMetrics {
        val network = try { connectivity.activeNetwork } catch (_: Exception) { null }
        val capabilities = network?.let { connectivity.getNetworkCapabilities(it) }
        val link = network?.let { connectivity.getLinkProperties(it) }
        val perInterface = link?.interfaceName?.let { name ->
            readFile("/proc/net/dev")?.let(NetworkMath::parseNetDev)?.get(name)
        }
        // Without access to the interface counters, fall back to the total of all networks.
        val current = perInterface ?: totals()
        val key = if (perInterface != null) link?.interfaceName else "total"
        val now = SystemClock.elapsedRealtime()
        val before = previous.takeIf { previousKey == key }
        val elapsed = now - previousAt
        previous = current
        previousKey = key
        previousAt = now
        val comparable = before != null && current != null && elapsed > 0
        return NetworkMetrics(
            transport = when {
                capabilities == null -> Transport.NONE
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> Transport.WIFI
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> Transport.MOBILE
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> Transport.ETHERNET
                else -> Transport.OTHER
            },
            interfaceName = link?.interfaceName,
            address = link?.linkAddresses?.firstOrNull { it.address is Inet4Address }?.address?.hostAddress,
            receivedBytesPerSecond = if (comparable) rate(before!!.first, current!!.first, elapsed) else null,
            sentBytesPerSecond = if (comparable) rate(before!!.second, current!!.second, elapsed) else null,
            receivedBytes = current?.first,
            sentBytes = current?.second,
        )
    }

    private fun totals(): Pair<Long, Long>? {
        val received = TrafficStats.getTotalRxBytes()
        val sent = TrafficStats.getTotalTxBytes()
        return if (received < 0 || sent < 0) null else received to sent
    }

    private fun rate(before: Long, now: Long, elapsedMs: Long) = (now - before).coerceAtLeast(0) * 1000f / elapsedMs

    fun diagnostics() = buildString {
        val interfaces = readFile("/proc/net/dev")?.let(NetworkMath::parseNetDev)
        appendLine("active: ${read().let { "${it.transport} ${it.interfaceName}" }}, counters from: $previousKey")
        appendLine("/proc/net/dev: ${interfaces?.keys ?: "not readable"}")
    }
}
