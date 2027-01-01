package com.jamakr4.sysmntr.vehicle

import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.Parcel

object MobileMath {
    private val STEPS = intArrayOf(0, 3, 5, 8, 12)
    private val NO_SERVICE = MobileState(noService = true)

    /** Same rules as the car's own status bar. */
    fun map(standard: Int, strength: String?, tbox: Int): MobileState {
        val value = strength?.trim()?.toIntOrNull()
        if (tbox <= 0 || value == null || value == 99) return NO_SERVICE
        val type = when (standard) {
            1, 3 -> "2G"
            2, 4, 5 -> "3G"
            6 -> "4G"
            else -> return NO_SERVICE
        }
        return MobileState(type, STEPS.indexOfLast { value >= it }.coerceAtLeast(0))
    }
}

/** Reads the status bar values every three seconds. See docs/misc.md and docs/tbox.md for the SAIC contracts. */
class LiveStatusSource(context: Context, private val onState: (StatusState) -> Unit) : StatusSource {
    private val app = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private val vehicle = SaicService(app, Intent("com.saicmotor.service.vehicle.VehicleService")
        .setClassName("com.saicmotor.service.vehicle", "com.saicmotor.service.vehicle.VehicleService"))
    private val engineering = SaicService(app, Intent("com.saicmotor.service.engmode.EngineeringModeService")
        .setPackage("com.saicmotor.service.engmode"))
    private var thread: HandlerThread? = null
    private var session = 0 // main thread

    // Worker thread only.
    private var climate: SaicBinder? = null
    private var hardware: SaicBinder? = null

    override fun start() {
        if (thread != null) return
        val current = ++session
        vehicle.start()
        engineering.start()
        val next = HandlerThread("status").apply { start() }
        thread = next
        val worker = Handler(next.looper)
        worker.post(object : Runnable {
            override fun run() {
                val state = StatusState(outsideTemperature(), bluetooth(), wifi(), mobile())
                main.post { if (current == session) onState(state) }
                worker.postDelayed(this, INTERVAL_MS)
            }
        })
    }

    override fun stop() {
        session++
        thread?.quit()
        thread = null
        vehicle.stop()
        engineering.stop()
    }

    private fun outsideTemperature(): Float? = try {
        val service = climate?.takeIf { it.alive }
            ?: vehicle.binder()?.let { SaicBinder(it, "$VEHICLE_SDK.IHubService") }
                ?.service("aircondition", "$VEHICLE_SDK.IAirConditionService")
        climate = service
        // -10000 = no value, <= -39.5 = firmware placeholder
        service?.call(GET_OUTSIDE_TEMPERATURE) { it.readFloat() }?.takeIf { it > -39.5f && it < 100f }
    } catch (_: Exception) {
        climate = null
        null
    }

    private fun mobile(): MobileState = try {
        val service = hardware?.takeIf { it.alive }
            ?: engineering.binder()?.let { SaicBinder(it, "$ENGINEERING_SDK.IEngineeringMode") }
                ?.service("system_hardware", "$ENGINEERING_SDK.ISystemHardwareManager")
        hardware = service
        service?.call(GET_MOBILE_NETWORK) { if (it.readInt() != 0) readMobile(it) else null } ?: MobileState()
    } catch (_: Exception) {
        hardware = null
        MobileState()
    }

    private fun readMobile(reply: Parcel): MobileState {
        reply.readString() // operator
        val standard = reply.readInt()
        val strength = reply.readString()
        reply.readInt() // area code
        reply.readString() // IMSI: only skipped, never kept
        reply.readInt() // roaming
        return MobileMath.map(standard, strength, reply.readInt())
    }

    private fun bluetooth(): Link = try {
        val adapter = app.getSystemService(BluetoothManager::class.java)?.adapter
        when {
            adapter == null -> Link.UNKNOWN
            !adapter.isEnabled -> Link.OFF
            PROFILES.any { adapter.getProfileConnectionState(it) == BluetoothProfile.STATE_CONNECTED } -> Link.CONNECTED
            else -> Link.DISCONNECTED
        }
    } catch (_: Exception) {
        Link.UNKNOWN
    }

    private fun wifi(): Link = try {
        val connectivity = app.getSystemService(ConnectivityManager::class.java)
        val capabilities = connectivity.activeNetwork?.let { connectivity.getNetworkCapabilities(it) }
        when {
            !app.getSystemService(WifiManager::class.java).isWifiEnabled -> Link.OFF
            capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) != true -> Link.DISCONNECTED
            capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true -> Link.CONNECTED
            else -> Link.NO_INTERNET
        }
    } catch (_: Exception) {
        Link.UNKNOWN
    }

    private companion object {
        const val INTERVAL_MS = 3_000L
        const val VEHICLE_SDK = "com.saicmotor.sdk.vehiclesettings"
        const val ENGINEERING_SDK = "com.saicmotor.sdk.engmode"
        const val GET_OUTSIDE_TEMPERATURE = 88
        const val GET_MOBILE_NETWORK = 3
        val PROFILES = intArrayOf(BluetoothProfile.HEADSET, BluetoothProfile.A2DP)
    }
}
