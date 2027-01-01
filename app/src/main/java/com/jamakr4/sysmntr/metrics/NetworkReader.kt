package com.jamakr4.sysmntr.metrics

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.os.SystemClock
import java.lang.reflect.Method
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

/** The head unit has two separate networks: the mobile connection of the T-Box and its own Wi-Fi. */
class Networks(val mobile: NetworkMetrics, val wifi: NetworkMetrics)

/**
 * The T-Box is attached as Ethernet interface `tbox0` (see docs/tbox.md), so Android reports the mobile
 * connection as Ethernet, not as cellular.
 */
class NetworkReader(context: Context) {
    private class Found(val network: Network, val link: LinkProperties?)
    private class Counters(val received: Long, val sent: Long, val at: Long)

    private val connectivity = context.getSystemService(ConnectivityManager::class.java)
    private val dataUsage = DataUsageReader(context)
    private val previous = HashMap<String, Counters>()
    private var monthReadAt: Long? = null
    private var mobileMonth: DataUsage? = null
    private var wifiMonth: DataUsage? = null

    // Per-interface counters of TrafficStats are not public; they help if /proc/net is blocked.
    private val receivedMethod = trafficMethod("getRxBytes")
    private val sentMethod = trafficMethod("getTxBytes")

    fun read(): Networks {
        var mobile: Found? = null
        var wifi: Found? = null
        for (network in allNetworks()) {
            val capabilities = connectivity.getNetworkCapabilities(network) ?: continue
            val found = Found(network, connectivity.getLinkProperties(network))
            if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                wifi = found
            } else if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ||
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
            ) {
                // A USB network adapter would be Ethernet as well; the T-Box takes precedence.
                if (mobile == null || found.link?.interfaceName == T_BOX) mobile = found
            }
        }
        val active = connectivity.activeNetwork
        val counters = readFile("/proc/net/dev")?.let(NetworkMath::parseNetDev).orEmpty()
        refreshMonth()
        return Networks(
            metrics(mobile, T_BOX, active, counters).copy(month = mobileMonth),
            metrics(wifi, WIFI, active, counters).copy(month = wifiMonth),
        )
    }

    /** The query makes the system collect its statistics, so once a minute is enough. */
    private fun refreshMonth() {
        val now = SystemClock.elapsedRealtime()
        if (monthReadAt?.let { now - it < MONTH_INTERVAL_MS } == true) return
        monthReadAt = now
        mobileMonth = dataUsage.mobile()
        wifiMonth = dataUsage.wifi()
    }

    private fun metrics(
        found: Found?, defaultInterface: String, active: Network?, counters: Map<String, Pair<Long, Long>>,
    ): NetworkMetrics {
        val name = found?.link?.interfaceName ?: defaultInterface
        val total = counters[name] ?: trafficStats(name)
        val now = SystemClock.elapsedRealtime()
        val before = previous[name]
        if (total != null) previous[name] = Counters(total.first, total.second, now) else previous.remove(name)
        val elapsed = if (before != null) now - before.at else 0L
        val comparable = before != null && total != null && elapsed > 0
        return NetworkMetrics(
            connected = found != null,
            active = found != null && found.network == active,
            interfaceName = name.takeIf { found != null || total != null },
            address = found?.link?.linkAddresses?.firstOrNull { it.address is Inet4Address }?.address?.hostAddress,
            receivedBytesPerSecond = if (comparable) rate(before!!.received, total!!.first, elapsed) else null,
            sentBytesPerSecond = if (comparable) rate(before!!.sent, total!!.second, elapsed) else null,
            receivedBytes = total?.first,
            sentBytes = total?.second,
        )
    }

    private fun rate(before: Long, now: Long, elapsedMs: Long) = (now - before).coerceAtLeast(0) * 1000f / elapsedMs

    @Suppress("DEPRECATION") // the callback API would only add state for a list that is read once per second
    private fun allNetworks(): Array<Network> = connectivity.allNetworks

    private fun trafficStats(name: String): Pair<Long, Long>? = try {
        val received = receivedMethod?.invoke(null, name) as? Long
        val sent = sentMethod?.invoke(null, name) as? Long
        if (received == null || sent == null || received < 0 || sent < 0) null else received to sent
    } catch (_: Exception) {
        null
    }

    private fun trafficMethod(name: String): Method? = try {
        TrafficStats::class.java.getMethod(name, String::class.java)
    } catch (_: Exception) {
        null
    }

    fun diagnostics() = buildString {
        val active = connectivity.activeNetwork
        for (network in allNetworks()) {
            val marker = if (network == active) " (active)" else ""
            appendLine("${connectivity.getLinkProperties(network)?.interfaceName}$marker: ${connectivity.getNetworkCapabilities(network)}")
        }
        val interfaces = readFile("/proc/net/dev")?.let(NetworkMath::parseNetDev)
        appendLine("/proc/net/dev: ${interfaces?.keys ?: "not readable"}")
        appendLine("TrafficStats: $T_BOX ${trafficStats(T_BOX)}, $WIFI ${trafficStats(WIFI)}, all networks ${TrafficStats.getTotalRxBytes()}")
        append(dataUsage.diagnostics())
    }

    private companion object {
        const val T_BOX = "tbox0"
        const val WIFI = "wlan0"
        const val MONTH_INTERVAL_MS = 60_000L
    }
}
