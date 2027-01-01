package com.jamakr4.sysmntr

import com.jamakr4.sysmntr.metrics.*
import com.jamakr4.sysmntr.ui.Format
import com.jamakr4.sysmntr.ui.Sort
import com.jamakr4.sysmntr.ui.SortColumn
import com.jamakr4.sysmntr.vehicle.MobileMath
import com.jamakr4.sysmntr.vehicle.MobileState
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MetricsMathTest {
    @Test fun cpuUsageIsTheDifferenceOfTwoSamples() {
        val before = CpuMath.parseProcStat("cpu  9 9 9 9\ncpu0 100 0 100 700 100 0 0 0 50 0\ncpu1 0 0 0 1000 0 0 0 0 0 0\nintr 5")
        val after = CpuMath.parseProcStat("cpu  9 9 9 9\ncpu0 150 0 150 750 150 0 0 0 90 0\ncpu1 0 0 0 1200 0 0 0 0 0 0\nintr 5")
        assertEquals(CpuTimes(1000, 800), before[0])
        assertEquals(50f, CpuMath.percent(before[0], after[0])!!, .01f)
        assertEquals(0f, CpuMath.percent(before[1], after[1])!!, .01f)
        assertEquals(25f, CpuMath.totalPercent(before, after)!!, .01f)
        assertNull(CpuMath.totalPercent(emptyMap(), after))
    }

    @Test fun thermalZones() {
        assertEquals(54.3f, ThermalMath.parseCelsius("54300\n")!!, .01f)
        assertEquals(54f, ThermalMath.parseCelsius("54")!!, .01f)
        listOf("-127000", "0", "", "abc", null).forEach { assertNull(ThermalMath.parseCelsius(it)) }
        assertEquals(3, ThermalMath.cpuPriority("mtktscpu"))
        assertEquals(2, ThermalMath.cpuPriority("mtktsAP"))
        assertEquals(1, ThermalMath.cpuPriority("thermal-zone7"))
        assertEquals(0, ThermalMath.cpuPriority("mtktsbattery"))
    }

    @Test fun parsesMeminfo() {
        val memory = MemoryMath.parseMeminfo("MemTotal:        3880000 kB\nSwapFree:              0 kB\nHugePages_Total:       0")
        assertEquals(3_880_000L * 1024, memory["MemTotal"])
        assertEquals(0L, memory["SwapFree"])
    }

    @Test fun diskstatsPrefersTheInternalChip() {
        val disk = DiskMath.parseDiskstats(
            "   8       0 sda 1 1 1 1 1 1 1 1 1 1 1\n" +
                " 179       0 mmcblk0 10 0 200 30 20 0 400 60 0 70 90\n" +
                " 179       1 mmcblk0p1 1 0 2 3 2 0 4 6 0 7 9",
        )
        assertEquals(DiskCounters("mmcblk0", 30L, 200L * 512, 400L * 512, 90L, 70L), disk)
        assertNull(DiskMath.parseDiskstats("7 0 loop0 1 1 1 1 1 1 1 1 1 1 1"))
    }

    @Test fun parsesNetDevAndProcessStat() {
        val net = NetworkMath.parseNetDev("Inter-| Receive\n face |bytes\n wlan0: 1000 1 0 0 0 0 0 0 2000 2 0 0 0 0 0 0")
        assertEquals(mapOf("wlan0" to (1000L to 2000L)), net)
        val stat = "123 (my (odd) name) S 1 1 0 0 -1 0 0 0 0 0 70 30 0 0 20 0 5 0 98765 1 1"
        assertEquals(100L to 98765L, ProcessMath.parseStat(stat))
    }

    @Test fun mobileNetworkLikeTheCarsStatusBar() {
        assertEquals(MobileState("4G", 3), MobileMath.map(6, "8", 1))
        assertEquals(MobileState("2G", 0), MobileMath.map(1, "2", 1))
        listOf(MobileMath.map(6, "99", 1), MobileMath.map(6, null, 1), MobileMath.map(6, "8", 0), MobileMath.map(7, "8", 1))
            .forEach { assertEquals(MobileState(noService = true), it) }
    }

    @Test fun gedFormat() {
        assertEquals(12f, GpuReader.parseGed("12 0 88\n")!!, 0f)
        assertNull(GpuReader.parseGed("gpu=12"))
    }

    @Test fun formatting() {
        val format = Format(Locale.GERMANY)
        assertEquals("–", format.percent(null))
        assertEquals("1,25\u00a0GHz", format.gigahertz(1250))
        assertEquals("0:02:47:05", format.duration(10_025_000))
        assertEquals(10f, Format.axisMax(10f, floatArrayOf(Float.NaN, 3f)), 0f)
        assertEquals(200f, Format.axisMax(10f, floatArrayOf(120f)), 0f)
    }

    @Test fun sortingPutsUnknownValuesLast() {
        val items = listOf(process("b", null), process("a", 1f), process("c", 5f))
        assertEquals(listOf("c", "a", "b"), Sort().apply(items).map { it.label })
        assertEquals(listOf("a", "b", "c"), Sort().toggle(SortColumn.NAME).apply(items).map { it.label })
    }

    private fun process(name: String, cpu: Float?) = ProcessMetrics(1, name, name, false, cpu, null)
}
