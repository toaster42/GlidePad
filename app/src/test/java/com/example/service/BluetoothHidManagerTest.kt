package com.example.service

import android.Manifest
import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.model.ConnectionMode
import com.example.model.ConnectionStatus
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BluetoothHidManagerTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val manager = BluetoothHidManager(app)

    @Test fun deniedPermissionCannotStartPairingOrCountReports() {
        shadowOf(app).denyPermissions(Manifest.permission.BLUETOOTH_CONNECT)
        val host = requireNotNull(manager.bluetoothAdapter).getRemoteDevice("00:11:22:33:44:55")
        manager.connectToDevice(host)
        manager.sendMouseReport(1, 0, 0)
        manager.sendKeyboardReport(0, 4)
        val stats = manager.stats.value
        assertEquals(ConnectionStatus.DISCONNECTED, stats.connectionStatus)
        assertEquals("Bluetooth permission required", stats.connectedDeviceName)
        assertEquals(0L, stats.packetsSent)
        manager.close()
    }

    @Test fun permissionAndTeardownEventsLeaveOtherTransportsAlone() {
        shadowOf(app).denyPermissions(Manifest.permission.BLUETOOTH_CONNECT)
        manager.setWifiMode("192.0.2.1")
        val wifi = manager.stats.value
        manager.initialize()
        manager.disconnect()
        assertEquals(wifi, manager.stats.value)
        manager.setBluetoothMode()
        assertEquals(ConnectionStatus.DISCONNECTED, manager.stats.value.connectionStatus)
        manager.setSimulationMode()
        val simulation = manager.stats.value
        manager.updateWifiOnline(false, "192.0.2.1")
        manager.updateWifiLatency(88, false)
        manager.close()
        manager.close()
        manager.initialize()
        assertEquals(ConnectionMode.SIMULATION, simulation.connectionMode)
        assertEquals(simulation, manager.stats.value)
    }
}
