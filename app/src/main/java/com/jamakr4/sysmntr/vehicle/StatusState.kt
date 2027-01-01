package com.jamakr4.sysmntr.vehicle

/** Status bar content. Unknown is distinct from off, disconnected and no reception. */
data class StatusState(
    val outsideTemperature: Float? = null,
    val bluetooth: Link = Link.UNKNOWN,
    val wifi: Link = Link.UNKNOWN,
    val mobile: MobileState = MobileState(),
)

enum class Link { UNKNOWN, OFF, DISCONNECTED, CONNECTED, NO_INTERNET }

data class MobileState(
    /** "2G", "3G" or "4G"; null without a network. */
    val type: String? = null,
    /** 0..4 bars. */
    val level: Int? = null,
    /** Confirmed: the car has no network. False while the state is unknown. */
    val noService: Boolean = false,
)

interface StatusSource {
    fun start()
    fun stop()
}
