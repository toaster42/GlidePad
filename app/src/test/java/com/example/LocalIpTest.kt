package com.example

import com.example.service.localWifiIpv4
import org.junit.Assert.assertEquals
import org.junit.Test
import java.net.InetAddress

class LocalIpTest {
    @Test
    fun selectsFirstAssignedIpv4() {
        val addresses = listOf("2001:db8::1", "127.0.0.1", "0.0.0.0", "192.168.1.7", "10.0.0.2")
            .map(InetAddress::getByName)
        assertEquals("192.168.1.7", localWifiIpv4(addresses))
    }

    @Test
    fun ignoresIpv6AndLoopback() {
        for (ip in listOf("2001:db8::1", "127.0.0.2", "0.0.0.0")) {
            assertEquals("Wi-Fi not connected", localWifiIpv4(listOf(InetAddress.getByName(ip))))
        }
    }

    @Test
    fun disconnectedOrEmptyWifiHasNoAddress() {
        assertEquals("Wi-Fi not connected", localWifiIpv4(null))
        assertEquals("Wi-Fi not connected", localWifiIpv4(emptyList()))
    }
}
