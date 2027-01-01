package com.jamakr4.sysmntr.ui

import java.util.Locale

/** Number formatting; unreadable values become a dash. */
class Format(private val locale: Locale) {
    fun decimal(value: Float?, digits: Int, unit: String): String =
        if (value == null || !value.isFinite()) NONE else String.format(locale, "%.${digits}f", value) + NBSP + unit

    fun percent(value: Float?): String = decimal(value, 0, "%")
    fun celsius(value: Float?): String = decimal(value, 0, "°C")
    fun gigahertz(mhz: Int?): String = decimal(mhz?.div(1000f), 2, "GHz")

    fun bytes(value: Long?): String = when {
        value == null -> NONE
        value >= GB -> decimal(value.toFloat() / GB, 1, "GB")
        else -> decimal(value.toFloat() / MB, 0, "MB")
    }

    fun megabytesPerSecond(bytes: Float?): String = decimal(bytes?.div(MB), 1, "MB/s")
    fun megabitsPerSecond(bytes: Float?): String = decimal(bytes?.times(8 / 1e6f), 1, "Mbit/s")
    fun count(value: Int?): String = if (value == null) NONE else String.format(locale, "%,d", value)

    fun duration(ms: Long): String {
        val seconds = ms / 1000
        return String.format(locale, "%d:%02d:%02d:%02d", seconds / 86400, seconds / 3600 % 24, seconds / 60 % 60, seconds % 60)
    }

    companion object {
        const val NONE = "–"
        const val NBSP = '\u00a0'
        const val MB = 1024L * 1024
        const val GB = 1024L * 1024 * 1024

        /** Smallest of 1, 2, 5, 10, 20, 50 ... that holds the largest value, but at least [minimum]. */
        fun axisMax(minimum: Float, vararg series: FloatArray): Float {
            val largest = series.maxOf { values -> values.maxOf { if (it.isNaN()) 0f else it } }
            var step = minimum
            while (true) {
                for (factor in floatArrayOf(1f, 2f, 5f)) if (step * factor >= largest) return step * factor
                step *= 10
            }
        }
    }
}
