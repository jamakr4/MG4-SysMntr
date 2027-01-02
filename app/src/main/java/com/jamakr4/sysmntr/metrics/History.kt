package com.jamakr4.sysmntr.metrics

/** The last 60 seconds of one value, oldest first. Missing readings are NaN and leave a gap. */
class Series {
    val values = FloatArray(SIZE) { Float.NaN }

    fun add(value: Float?) {
        System.arraycopy(values, 1, values, 0, SIZE - 1)
        values[SIZE - 1] = value ?: Float.NaN
    }

    fun clear() = values.fill(Float.NaN)

    companion object {
        const val SIZE = 61
    }
}

/** Graph data of all resources. Main thread only. */
class History {
    val cpu = Series()
    val cores = ArrayList<Series>()
    val memory = Series()
    val storageActive = Series()
    val storageRead = Series()
    val storageWrite = Series()
    val mobileReceived = Series()
    val mobileSent = Series()
    val wifiReceived = Series()
    val wifiSent = Series()
    val gpu = Series()
    val gpuTemperature = Series()
    /** Rounds since the start; moves the grid along with the graph. */
    var ticks = 0
        private set

    fun add(snapshot: Snapshot) {
        ticks++
        cpu.add(snapshot.cpu.usage)
        while (cores.size < snapshot.cpu.cores.size) cores += Series()
        cores.forEachIndexed { index, series -> series.add(snapshot.cpu.cores.getOrNull(index)) }
        memory.add(snapshot.memory.usedPercent)
        storageActive.add(snapshot.storage.activePercent)
        storageRead.add(snapshot.storage.readBytesPerSecond)
        storageWrite.add(snapshot.storage.writeBytesPerSecond)
        mobileReceived.add(snapshot.mobile.receivedBytesPerSecond)
        mobileSent.add(snapshot.mobile.sentBytesPerSecond)
        wifiReceived.add(snapshot.wifi.receivedBytesPerSecond)
        wifiSent.add(snapshot.wifi.sentBytesPerSecond)
        gpu.add(snapshot.gpu.usage)
        gpuTemperature.add(snapshot.gpu.temperature)
    }

    fun clear() {
        ticks = 0
        cores.clear()
        listOf(
            cpu, memory, storageActive, storageRead, storageWrite, mobileReceived, mobileSent, wifiReceived, wifiSent, gpu,
            gpuTemperature,
        ).forEach { it.clear() }
    }
}
