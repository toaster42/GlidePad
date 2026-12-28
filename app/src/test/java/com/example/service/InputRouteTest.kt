package com.example.service

import com.example.model.ConnectionMode.*
import org.junit.Assert.*
import org.junit.Test

class InputRouteTest {
    @Test fun keysAndQueuedPacketsCannotReachThePreviousReceiver() {
        val route = InputRoute(LOCAL_WIFI)
        val calls = mutableListOf<String>()
        fun key() = route.key({ calls.add("hid") }, { calls.add("wifi") })
        val queued = requireNotNull(route.wifiPermit())
        key()
        route.select(BLUETOOTH_HID)
        key()
        assertNull(route.wifiPermit())
        route.select(SIMULATION)
        key()
        assertNull(route.wifiPermit())
        route.select(LOCAL_WIFI)
        assertFalse(queued())
        assertTrue(requireNotNull(route.wifiPermit())())
        assertEquals(listOf("wifi", "hid"), calls)
    }
}
