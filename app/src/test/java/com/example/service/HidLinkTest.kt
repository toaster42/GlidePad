package com.example.service

import org.junit.Assert.*
import org.junit.Test

class HidLinkTest {
    private data class Host(val id: Int, val name: String = "PC")
    private val a = Host(1)
    private val b = Host(2)
    private var now = 0L
    private var actual: Host? = null
    private var accepted = true
    private var sent = 0
    private val calls = mutableListOf<String>()
    private val profile = object : HidProfile<Host> {
        override fun connect(host: Host) = calls.add("connect ${host.id}")
        override fun disconnect(host: Host) = calls.add("disconnect ${host.id}")
        override fun isConnected(host: Host) = actual == host
        override fun isDisconnected(host: Host) = actual != host
        override fun send(host: Host, id: Int, data: ByteArray): Boolean {
            calls.add("${host.id} $id ${data.toList()}")
            return accepted
        }
    }
    private val link = HidLink(profile, { now }) { sent++ }

    private fun start() {
        link.select(a)
        actual = a
        link.connected(a)
        calls.clear()
    }

    @Test fun switchingReleasesOldHostBeforeDisconnectAndSuppressesHandoffInput() {
        start()
        link.select(b)
        link.mouse(byteArrayOf(1, 2, 3, 4))
        link.keyboard(ByteArray(8))
        link.disconnected(a)
        assertEquals(listOf("1 1 [0, 0, 0, 0]", "1 2 [0, 0, 0, 0, 0, 0, 0, 0]", "disconnect 1"), calls)
        actual = null
        link.disconnected(a)
        assertEquals("connect 2", calls.last())
        actual = b
        link.connected(b)
        link.disconnected(a)
        link.mouse(byteArrayOf(1, 2, 3, 4))
        assertEquals("2 1 [1, 2, 3, 4]", calls.last())
        assertEquals(3, sent)
    }

    @Test fun rejectedReportsDoNotCountAndKeyUpIsAttempted() {
        start()
        accepted = false
        link.keyboard(byteArrayOf(1, 0, 4, 0, 0, 0, 0, 0))
        assertEquals(listOf("1 2 [1, 0, 4, 0, 0, 0, 0, 0]", "1 2 [0, 0, 0, 0, 0, 0, 0, 0]"), calls)
        assertEquals(0, sent)
    }

    @Test fun unconfirmedSuccessDoesNotExtendDeadlineOrPermitInput() {
        link.select(a)
        now = 14999
        link.connected(a)
        assertEquals(1L, link.pendingDelay)
        now++
        link.tick()
        actual = a
        link.connected(a)
        link.mouse(ByteArray(4))
        assertNull(link.pendingDelay)
        assertEquals(listOf("connect 1", "disconnect 1"), calls)
    }

    @Test fun retryAfterTimeoutRechecksReleaseWhenCallbackNeverArrives() {
        link.select(a)
        now = 15000
        link.tick()
        link.select(a)
        link.select(a)
        assertEquals(listOf("connect 1", "disconnect 1", "connect 1"), calls)
        assertNull(link.output)
    }

    @Test fun cancelDuringSwitchPreventsNewHostAndDropsLateInput() {
        start()
        link.select(b)
        link.cancel()
        actual = null
        link.disconnected(a)
        actual = b
        link.connected(b)
        link.mouse(ByteArray(4))
        assertEquals("disconnect 1", calls.last())
        assertNull(link.output)
    }
}
