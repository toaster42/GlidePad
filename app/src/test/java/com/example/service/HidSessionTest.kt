package com.example.service

import org.junit.Assert.*
import org.junit.Test

class HidSessionTest {
    private var now = 0L
    private var accept = true
    private var release = true
    private val calls = mutableListOf<String>()
    private val session = HidSession<String>(
        now = { now },
        connect = { calls.add("connect $it"); accept },
        disconnect = { calls.add("disconnect $it"); release }
    )

    @Test fun rejectionDoesNotStartTimeoutOrAcceptLateSuccess() {
        accept = false
        session.select("A")
        assertEquals(HidSession.Phase.FAILED, session.phase)
        session.connected("A", true)
        assertNull(session.output)
        accept = true
        session.retry()
        session.retry()
        assertEquals(listOf("connect A", "connect A"), calls)
    }

    @Test fun timeoutUsesMonotonicDeadlineAndRequiresExplicitRetry() {
        session.select("A")
        now = 14999
        session.tick()
        assertEquals(HidSession.Phase.CONNECTING, session.phase)
        now++
        session.tick()
        assertEquals(HidSession.Phase.FAILED, session.phase)
        session.connected("A", true)
        assertNull(session.output)
        session.disconnected("A", true)
        session.retry()
        session.connected("A", false)
        assertNull(session.output)
        session.connected("A", true)
        assertEquals("A", session.output)
    }

    @Test fun switchBlocksReportsAndWaitsForConfirmedDisconnect() {
        session.select("A")
        session.connected("A", true)
        session.select("B")
        session.select("B")
        session.disconnected("A", false)
        assertNull(session.output)
        assertEquals(listOf("connect A", "disconnect A"), calls)
        session.disconnected("A", true)
        session.connected("B", true)
        session.disconnected("A", true)
        session.connected("A", true)
        assertEquals("B", session.output)
        assertEquals("connect B", calls.last())
    }

    @Test fun failedReleaseBlocksEvenWhenCallbackArrivesLate() {
        session.select("A")
        session.connected("A", true)
        release = false
        session.select("B")
        assertNull(session.output)
        session.disconnected("A", true)
        assertEquals(HidSession.Phase.FAILED, session.phase)
        assertFalse(calls.contains("connect B"))
        session.retry()
        assertEquals("connect B", calls.last())
    }

    @Test fun cancellationInvalidatesSelectionAndRetry() {
        session.select("A")
        session.cancel()
        session.connected("A", true)
        session.disconnected("A", true)
        session.retry()
        assertNull(session.output)
        assertEquals(listOf("connect A", "disconnect A"), calls)
    }
}
