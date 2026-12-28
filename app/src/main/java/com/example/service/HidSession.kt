package com.example.service

/**
 * Serialized HID host selection. H is a stable host identity, never a display label.
 * The owner supplies elapsed milliseconds and nonblocking profile requests, and
 * forwards callbacks only from the current profile after checking its live state.
 */
internal class HidSession<H : Any>(
    private val now: () -> Long,
    private val connect: (H) -> Boolean,
    private val disconnect: (H) -> Boolean
) {
    enum class Phase { IDLE, CONNECTING, CONNECTED, RELEASING, FAILED }

    var phase = Phase.IDLE
        private set
    var selected: H? = null
        private set
    // Keep ownership through failure until the old host is confirmed disconnected.
    var owner: H? = null
        private set
    private var deadline = 0L

    val output: H? get() = owner.takeIf { phase == Phase.CONNECTED }
    val pendingDelay: Long? get() = when (phase) {
        Phase.CONNECTING, Phase.RELEASING -> (deadline - now()).coerceAtLeast(0)
        else -> null
    }

    fun select(host: H) {
        if (selected == host && phase != Phase.FAILED) return
        selected = host
        if (phase == Phase.RELEASING) return
        val previous = owner
        if (previous == null) start(host) else release(previous)
    }

    /** The caller must recheck bonding and permissions before retrying. */
    fun retry() {
        if (phase == Phase.FAILED) selected?.let(::select)
    }

    fun cancel() {
        selected = null
        if (phase == Phase.RELEASING) return
        val previous = owner
        if (previous == null) phase = Phase.IDLE else release(previous)
    }

    fun connected(host: H, confirmed: Boolean) {
        tick()
        if (confirmed && phase == Phase.CONNECTING && host == owner && host == selected) {
            phase = Phase.CONNECTED
        }
    }

    fun disconnected(host: H, confirmed: Boolean) {
        if (!confirmed || host != owner) return
        val handoff = phase == Phase.RELEASING && now() < deadline
        owner = null
        val next = selected
        when {
            next == null -> phase = Phase.IDLE
            handoff -> start(next)
            else -> phase = Phase.FAILED
        }
    }

    fun tick() {
        if (now() < deadline) return
        when (phase) {
            Phase.CONNECTING -> {
                phase = Phase.FAILED
                owner?.let(disconnect)
            }
            Phase.RELEASING -> phase = Phase.FAILED
            else -> Unit
        }
    }

    private fun start(host: H) {
        phase = Phase.CONNECTING
        deadline = now() + TIMEOUT_MS
        owner = host
        if (!connect(host)) {
            owner = null
            phase = Phase.FAILED
        }
    }

    private fun release(host: H) {
        phase = Phase.RELEASING
        deadline = now() + TIMEOUT_MS
        if (!disconnect(host)) phase = Phase.FAILED
    }

    private companion object {
        const val TIMEOUT_MS = 15_000L
    }
}
