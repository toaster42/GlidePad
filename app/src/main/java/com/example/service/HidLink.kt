package com.example.service

/** One registration's profile operations. Calls are serialized by BluetoothHidManager. */
internal interface HidProfile<H> {
    fun connect(host: H): Boolean
    fun disconnect(host: H): Boolean
    fun isConnected(host: H): Boolean
    fun isDisconnected(host: H): Boolean
    fun send(host: H, id: Int, data: ByteArray): Boolean
}

internal class HidLink<H : Any>(
    private val profile: HidProfile<H>,
    now: () -> Long,
    private val sent: () -> Unit
) {
    private val session = HidSession(now, profile::connect, profile::disconnect)
    val selected get() = session.selected
    val output get() = session.output
    val phase get() = session.phase
    val pendingDelay get() = session.pendingDelay

    fun select(host: H) {
        // A timed-out request can already be disconnected without a final callback.
        if (phase == HidSession.Phase.FAILED) session.owner?.let(::disconnected)
        if (host != output) releaseInput()
        session.select(host)
    }

    fun cancel() {
        releaseInput()
        session.cancel()
    }

    fun tick() = session.tick()
    fun connected(host: H) = session.connected(host, profile.isConnected(host))
    fun disconnected(host: H) = session.disconnected(host, profile.isDisconnected(host))

    private fun report(id: Byte, bytes: ByteArray) {
        val host = output ?: return
        if (profile.send(host, id.toInt(), bytes)) sent()
    }

    fun mouse(bytes: ByteArray) = report(BluetoothHidManager.REPORT_ID_MOUSE, bytes)

    fun keyboard(bytes: ByteArray) {
        report(BluetoothHidManager.REPORT_ID_KEYBOARD, bytes)
        report(BluetoothHidManager.REPORT_ID_KEYBOARD, ByteArray(8))
    }

    private fun releaseInput() {
        mouse(ByteArray(4))
        report(BluetoothHidManager.REPORT_ID_KEYBOARD, ByteArray(8))
    }
}
