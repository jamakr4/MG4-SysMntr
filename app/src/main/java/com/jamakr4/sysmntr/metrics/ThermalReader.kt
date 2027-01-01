package com.jamakr4.sysmntr.metrics

import android.content.Context
import android.os.HardwarePropertiesManager
import java.util.Locale

object ThermalMath {
    /** Content of a thermal zone's `temp` file in °C; null for unused or bogus zones. */
    fun parseCelsius(raw: String?): Float? {
        val value = raw?.trim()?.toFloatOrNull() ?: return null
        return plausible(if (value >= 1000f || value <= -1000f) value / 1000f else value)
    }

    fun plausible(celsius: Float): Float? = celsius.takeIf { it in -40f..125f && it != 0f }

    /** 3 = CPU, 2 = SoC, 1 = unknown zone, 0 = unrelated sensor. */
    fun cpuPriority(type: String?): Int {
        val name = type?.trim()?.lowercase(Locale.US).orEmpty()
        return when {
            name.isEmpty() -> 1
            UNRELATED.any { it in name } -> 0
            "cpu" in name -> 3
            name == "ap" || listOf("soc", "tsap", "tsall", "die").any { it in name } -> 2
            "gpu" in name -> 0
            else -> 1
        }
    }

    private val UNRELATED = listOf(
        "batt", "pmic", "charg", "wmt", "wifi", "modem", "abb", "btsmdpa", "tspa", "usb", "skin", "ambient",
    )
}

/** CPU and GPU temperature: thermal HAL first, then the Linux thermal zones. */
class ThermalReader(context: Context) {
    private class Zone(val path: String, val type: String?)

    private val hardware = context.getSystemService(HardwarePropertiesManager::class.java)
    private var halDenied = false
    private val zones: List<Zone> by lazy {
        listNames(ROOT).filter { it.startsWith("thermal_zone") }
            .map { Zone("$ROOT/$it/temp", readFile("$ROOT/$it/type")?.trim()) }
    }
    private var cpuSource = "none"

    fun cpu(): Float? {
        hal(HardwarePropertiesManager.DEVICE_TEMPERATURE_CPU)?.let { cpuSource = "thermal HAL"; return it }
        for (priority in 3 downTo 1) {
            val hottest = zones.filter { ThermalMath.cpuPriority(it.type) == priority }
                .mapNotNull { zone -> ThermalMath.parseCelsius(readFile(zone.path))?.let { zone to it } }
                .maxByOrNull { it.second } ?: continue
            cpuSource = "sysfs ${hottest.first.type}"
            return hottest.second
        }
        cpuSource = "none"
        return null
    }

    fun gpu(): Float? = hal(HardwarePropertiesManager.DEVICE_TEMPERATURE_GPU)
        ?: zones.filter { it.type?.contains("gpu", ignoreCase = true) == true }
            .mapNotNull { ThermalMath.parseCelsius(readFile(it.path)) }.maxOrNull()

    private fun hal(type: Int): Float? {
        if (halDenied || hardware == null) return null
        return try {
            hardware.getDeviceTemperatures(type, HardwarePropertiesManager.TEMPERATURE_CURRENT)
                .toList().mapNotNull(ThermalMath::plausible).maxOrNull()
        } catch (_: SecurityException) {
            halDenied = true
            null
        } catch (_: Exception) {
            null
        }
    }

    fun diagnostics() = buildString {
        appendLine("CPU temperature: ${cpu()} °C from $cpuSource, GPU: ${gpu()} °C, HAL denied: $halDenied")
        if (zones.isEmpty()) appendLine("no thermal zones in $ROOT")
        zones.forEach { appendLine("${it.type}: ${readFile(it.path)?.trim()}") }
    }

    private companion object {
        const val ROOT = "/sys/class/thermal"
    }
}
