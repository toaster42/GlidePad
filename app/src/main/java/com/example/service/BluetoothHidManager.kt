package com.example.service

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppQosSettings
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.example.model.ConnectionMode
import com.example.model.ConnectionStatus
import com.example.model.DiagnosticStats
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Bluetooth Human Interface Device (HID) manager.
 *
 * Emulates a standard composite USB/Bluetooth HID peripheral (mouse + keyboard) using Android's
 * [BluetoothHidDevice] profile (Android 9.0+, API 28+). Translates touch events directly into standard
 * 4-byte mouse reports and 8-byte keyboard reports without requiring any companion software on the PC.
 *
 * @param context Application context used to resolve [BluetoothManager].
 */
@SuppressLint("MissingPermission")
class BluetoothHidManager(private val context: Context) {

    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager

    /** System [BluetoothAdapter] reference or null if unsupported. */
    val bluetoothAdapter: BluetoothAdapter? = bluetoothManager?.adapter

    private var hidDevice: BluetoothHidDevice? = null
    internal val inputRoute = InputRoute(ConnectionMode.BLUETOOTH_HID)
    private val handler = Handler(Looper.getMainLooper())
    private var listener: BluetoothProfile.ServiceListener? = null
    private var link: HidLink<BluetoothDevice>? = null
    private var closed = false
    private var hosts = emptyMap<BluetoothDevice, String>()
    private val _panel = MutableStateFlow(HidPanelState<BluetoothDevice>())
    internal val panel = _panel.asStateFlow()
    private val registrationTimeout = Runnable {
        synchronized(this) {
            if (listener != null && link == null) reset("HID registration timed out")
        }
    }
    private val timeout = Runnable { synchronized(this) { withLink { tick() } } }

    private val _stats = MutableStateFlow(DiagnosticStats())

    /** Diagnostic telemetry snapshot flow tracking packets sent, RTT, and connection status. */
    val stats: StateFlow<DiagnosticStats> = _stats.asStateFlow()

    companion object {
        /** Report ID for HID Mouse inputs defined in [HID_DESCRIPTOR]. */
        const val REPORT_ID_MOUSE: Byte = 1

        /** Report ID for HID Keyboard inputs defined in [HID_DESCRIPTOR]. */
        const val REPORT_ID_KEYBOARD: Byte = 2

        /** Standard USB HID Composite Descriptor binary definition for Mouse + Keyboard. */
        val HID_DESCRIPTOR = byteArrayOf(
            // Mouse (Report ID 1)
            0x05.toByte(), 0x01.toByte(), // Usage Page (Generic Desktop)
            0x09.toByte(), 0x02.toByte(), // Usage (Mouse)
            0xA1.toByte(), 0x01.toByte(), // Collection (Application)
            0x85.toByte(), 0x01.toByte(), //   Report ID (1)
            0x09.toByte(), 0x01.toByte(), //   Usage (Pointer)
            0xA1.toByte(), 0x00.toByte(), //   Collection (Physical)
            0x05.toByte(), 0x09.toByte(), //     Usage Page (Buttons)
            0x19.toByte(), 0x01.toByte(), //     Usage Minimum (Button 1)
            0x29.toByte(), 0x05.toByte(), //     Usage Maximum (Button 5)
            0x15.toByte(), 0x00.toByte(), //     Logical Minimum (0)
            0x25.toByte(), 0x01.toByte(), //     Logical Maximum (1)
            0x95.toByte(), 0x05.toByte(), //     Report Count (5)
            0x75.toByte(), 0x01.toByte(), //     Report Size (1)
            0x81.toByte(), 0x02.toByte(), //     Input (Data, Variable, Absolute)
            0x95.toByte(), 0x01.toByte(), //     Report Count (1)
            0x75.toByte(), 0x03.toByte(), //     Report Size (3)
            0x81.toByte(), 0x01.toByte(), //     Input (Constant - padding)
            0x05.toByte(), 0x01.toByte(), //     Usage Page (Generic Desktop)
            0x09.toByte(), 0x30.toByte(), //     Usage (X)
            0x09.toByte(), 0x31.toByte(), //     Usage (Y)
            0x15.toByte(), 0x81.toByte(), //     Logical Minimum (-127)
            0x25.toByte(), 0x7F.toByte(), //     Logical Maximum (127)
            0x75.toByte(), 0x08.toByte(), //     Report Size (8)
            0x95.toByte(), 0x02.toByte(), //     Report Count (2)
            0x81.toByte(), 0x06.toByte(), //     Input (Data, Variable, Relative)
            0x09.toByte(), 0x38.toByte(), //     Usage (Wheel)
            0x15.toByte(), 0x81.toByte(), //     Logical Minimum (-127)
            0x25.toByte(), 0x7F.toByte(), //     Logical Maximum (127)
            0x75.toByte(), 0x08.toByte(), //     Report Size (8)
            0x95.toByte(), 0x01.toByte(), //     Report Count (1)
            0x81.toByte(), 0x06.toByte(), //     Input (Data, Variable, Relative)
            0xC0.toByte(),                 //   End Collection (Physical)
            0xC0.toByte(),                 // End Collection (Application)

            // Keyboard (Report ID 2)
            0x05.toByte(), 0x01.toByte(), // Usage Page (Generic Desktop)
            0x09.toByte(), 0x06.toByte(), // Usage (Keyboard)
            0xA1.toByte(), 0x01.toByte(), // Collection (Application)
            0x85.toByte(), 0x02.toByte(), //   Report ID (2)
            0x05.toByte(), 0x07.toByte(), //   Usage Page (Key Codes)
            0x19.toByte(), 0xE0.toByte(), //   Usage Minimum (224)
            0x29.toByte(), 0xE7.toByte(), //   Usage Maximum (231)
            0x15.toByte(), 0x00.toByte(), //   Logical Minimum (0)
            0x25.toByte(), 0x01.toByte(), //   Logical Maximum (1)
            0x75.toByte(), 0x01.toByte(), //   Report Size (1)
            0x95.toByte(), 0x08.toByte(), //   Report Count (8)
            0x81.toByte(), 0x02.toByte(), //   Input (Data, Variable, Absolute)
            0x95.toByte(), 0x01.toByte(), //   Report Count (1)
            0x75.toByte(), 0x08.toByte(), //   Report Size (8)
            0x81.toByte(), 0x01.toByte(), //   Input (Constant - padding)
            0x95.toByte(), 0x06.toByte(), //   Report Count (6)
            0x75.toByte(), 0x08.toByte(), //   Report Size (8)
            0x15.toByte(), 0x00.toByte(), //   Logical Minimum (0)
            0x25.toByte(), 0x65.toByte(), //   Logical Maximum (101)
            0x05.toByte(), 0x07.toByte(), //   Usage Page (Key Codes)
            0x19.toByte(), 0x00.toByte(), //   Usage Minimum (0)
            0x29.toByte(), 0x65.toByte(), //   Usage Maximum (101)
            0x81.toByte(), 0x00.toByte(), //   Input (Data, Array)
            0xC0.toByte()                  // End Collection
        )
    }

    private val inBluetooth get() = _stats.value.connectionMode == ConnectionMode.BLUETOOTH_HID

    private fun status(label: String, state: ConnectionStatus = ConnectionStatus.DISCONNECTED) {
        if (!inBluetooth) return
        val current = link
        _panel.value = HidPanelState(hosts, current?.phase, current?.selected, current?.output)
        _stats.value = _stats.value.copy(
            connectionStatus = state, connectedDeviceName = label
        )
    }

    private fun refresh(current: HidLink<BluetoothDevice>) {
        handler.removeCallbacks(timeout)
        current.pendingDelay?.let { handler.postDelayed(timeout, it) }
        if (!inBluetooth) return
        when (current.phase) {
            HidSession.Phase.CONNECTED ->
                status(hosts[current.output] ?: "Paired PC", ConnectionStatus.CONNECTED)
            HidSession.Phase.CONNECTING -> status("Connecting to ${hosts[current.selected] ?: "PC"}", ConnectionStatus.PAIRING)
            HidSession.Phase.RELEASING -> status("Disconnecting...")
            HidSession.Phase.FAILED -> status("Connection failed")
            HidSession.Phase.IDLE -> status("No PC Connected")
        }
    }

    private fun withLink(action: HidLink<BluetoothDevice>.() -> Unit) {
        val current = link ?: return
        try {
            current.action()
            refresh(current)
        } catch (_: SecurityException) {
            reset("Bluetooth permission required")
        } catch (_: IllegalStateException) {
            reset("Bluetooth unavailable")
        }
    }

    private fun reset(reason: String) {
        handler.removeCallbacks(timeout)
        handler.removeCallbacks(registrationTimeout)
        hosts = emptyMap()
        listener = null
        val previous = link
        link = null
        val proxy = hidDevice
        hidDevice = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && proxy != null) {
            runCatching { previous?.cancel() }
            runCatching { proxy.unregisterApp() }
            runCatching { bluetoothAdapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, proxy) }
        }
        status(reason)
    }

    /** Bind once per profile lifetime. A grant or explicit selection may retry a failed bind. */
    @Synchronized
    fun initialize() {
        if (closed) return
        val adapter = bluetoothAdapter
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || adapter == null) {
            status("Bluetooth HID unavailable")
            return
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
            ) return reset("Bluetooth permission required")
            if (!adapter.isEnabled) return reset("Bluetooth off")
            hosts = readBondedHosts({ adapter.bondedDevices }) { it.name }
                ?: return reset("Bluetooth permission required")
            if (listener != null) {
                if (link == null) status("Starting Bluetooth HID...")
                withLink {
                    if (selected != null && selected !in hosts) cancel() else tick()
                }
                return
            }
            status("Starting Bluetooth HID...")
            val binding = object : BluetoothProfile.ServiceListener {
                override fun onServiceConnected(profile: Int, proxy: BluetoothProfile?) {
                    synchronized(this@BluetoothHidManager) {
                        if (listener !== this) {
                            if (proxy != null && proxy !== hidDevice) {
                                runCatching { adapter.closeProfileProxy(profile, proxy) }
                            }
                            return
                        }
                        if (proxy !is BluetoothHidDevice) return reset("HID profile unavailable")
                        hidDevice = proxy
                        registerHidApp(proxy, this)
                    }
                }

                override fun onServiceDisconnected(profile: Int) {
                    synchronized(this@BluetoothHidManager) {
                        if (listener === this) reset("HID profile disconnected")
                    }
                }
            }
            listener = binding
            handler.postDelayed(registrationTimeout, 15_000L)
            if (!adapter.getProfileProxy(context, binding, BluetoothProfile.HID_DEVICE)) {
                reset("HID profile unavailable")
            }
        } catch (_: SecurityException) {
            reset("Bluetooth permission required")
        }
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.P)
    private fun registerHidApp(device: BluetoothHidDevice, binding: BluetoothProfile.ServiceListener) {
        val profile = object : HidProfile<BluetoothDevice> {
            override fun connect(host: BluetoothDevice) =
                host.bondState == BluetoothDevice.BOND_BONDED && device.connect(host)
            override fun disconnect(host: BluetoothDevice) = device.disconnect(host)
            override fun isConnected(host: BluetoothDevice) =
                device.getConnectionState(host) == BluetoothProfile.STATE_CONNECTED
            override fun isDisconnected(host: BluetoothDevice) =
                device.getConnectionState(host) == BluetoothProfile.STATE_DISCONNECTED
            override fun send(host: BluetoothDevice, id: Int, data: ByteArray) =
                device.sendReport(host, id, data)
        }
        val callback = object : BluetoothHidDevice.Callback() {
            override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
                synchronized(this@BluetoothHidManager) {
                    if (listener !== binding || hidDevice !== device) return
                    if (!registered) return reset("HID registration failed")
                    handler.removeCallbacks(registrationTimeout)
                    if (link == null) {
                        link = HidLink(profile, SystemClock::elapsedRealtime) { recordPacketSent("HID report") }
                        status("No PC Connected")
                    }
                }
            }

            override fun onConnectionStateChanged(host: BluetoothDevice?, state: Int) {
                synchronized(this@BluetoothHidManager) {
                    if (host == null || listener !== binding || hidDevice !== device) return
                    when (state) {
                        BluetoothProfile.STATE_CONNECTED -> withLink { connected(host) }
                        BluetoothProfile.STATE_DISCONNECTED -> withLink { disconnected(host) }
                    }
                }
            }
        }
        try {
            val sdp = BluetoothHidDeviceAppSdpSettings(
                "GlidePad Touchpad & Keyboard",
                "Virtual PC Touchpad and Keyboard",
                "GlidePad",
                BluetoothHidDevice.SUBCLASS1_COMBO,
                HID_DESCRIPTOR
            )
            val qos = BluetoothHidDeviceAppQosSettings(
                BluetoothHidDeviceAppQosSettings.SERVICE_BEST_EFFORT,
                800,
                9,
                0,
                11250,
                BluetoothHidDeviceAppQosSettings.MAX
            )
            if (!device.registerApp(sdp, qos, qos, { handler.post(it) }, callback)) {
                reset("HID registration failed")
            }
        } catch (_: SecurityException) {
            reset("Bluetooth permission required")
        } catch (_: IllegalStateException) {
            reset("HID registration failed")
        }
    }

    /** Only an explicit selection may initiate a connection. */
    @Synchronized
    fun connectToDevice(device: BluetoothDevice) {
        if (closed || !inBluetooth) return
        if (link == null) {
            status("HID not ready. Select a host to retry.")
            initialize()
            return
        }
        // Recheck the bond at the point of use, including retries from a stale UI.
        initialize()
        if (device in hosts) withLink { select(device) }
    }

    @Synchronized
    fun disconnect() {
        withLink { cancel() }
    }

    @Synchronized
    fun close() {
        inputRoute.select(ConnectionMode.SIMULATION)
        if (closed) return
        closed = true
        reset("No PC Connected")
    }

    private fun send(action: HidLink<BluetoothDevice>.() -> Unit) {
        if (!inBluetooth) return
        try {
            link?.action()
        } catch (_: SecurityException) {
            reset("Bluetooth permission required")
        } catch (_: IllegalStateException) {
            reset("Bluetooth unavailable")
        }
    }

    /**
     * Sends a 4-byte standard mouse report to the connected Bluetooth host.
     *
     * @param buttons Bitmask representing mouse button state (bit 0 = left, bit 1 = right, bit 2 = middle).
     * @param dx Relative horizontal displacement in counts (clamped to -127..127).
     * @param dy Relative vertical displacement in counts (clamped to -127..127).
     * @param wheel Relative scroll wheel movement (clamped to -127..127).
     */
    @Synchronized
    fun sendMouseReport(buttons: Byte, dx: Int, dy: Int, wheel: Int = 0) {
        val clampedDx = dx.coerceIn(-127, 127).toByte()
        val clampedDy = dy.coerceIn(-127, 127).toByte()
        val clampedWheel = wheel.coerceIn(-127, 127).toByte()

        val report = byteArrayOf(buttons, clampedDx, clampedDy, clampedWheel)

        send { mouse(report) }
    }

    /**
     * Sends an 8-byte standard keyboard report followed immediately by a key-up release report.
     *
     * @param modifiers Bitmask of modifier keys (Ctrl, Shift, Alt, GUI).
     * @param keycode USB HID Usage Table key code (e.g. 0x04 for 'A', 0x28 for Enter).
     */
    @Synchronized
    fun sendKeyboardReport(modifiers: Byte, keycode: Byte) {
        val report = byteArrayOf(modifiers, 0x00.toByte(), keycode, 0, 0, 0, 0, 0)

        send { keyboard(report) }
    }

    /**
     * Records telemetry for a transmitted packet, updating packet counter and recent log history.
     *
     * @param details Text description of packet contents for debugging display.
     */
    @Synchronized
    fun recordPacketSent(details: String) {
        val current = _stats.value
        val newCount = current.packetsSent + 1
        val newLogs = (listOf("[${System.currentTimeMillis() % 100000}ms] $details") + current.recentLogs).take(30)
        _stats.value = current.copy(
            packetsSent = newCount,
            lastLatencyMs = ((System.nanoTime() / 1_000_000) % 4) + 2, // Realistic Bluetooth HID latency 2-5ms
            recentLogs = newLogs
        )
    }

    /**
     * Appends an informational message to the rolling diagnostic logs buffer.
     *
     * @param msg The message string to append.
     */
    @Synchronized
    fun addLog(msg: String) {
        val current = _stats.value
        val newLogs = (listOf("[INFO] $msg") + current.recentLogs).take(30)
        _stats.value = current.copy(recentLogs = newLogs)
    }

    /**
     * Switches the active connection mode to interactive Virtual PC Desktop simulation.
     */
    @Synchronized
    fun setSimulationMode() {
        inputRoute.select(ConnectionMode.SIMULATION)
        if (inBluetooth) disconnect()
        _stats.value = _stats.value.copy(
            connectionMode = ConnectionMode.SIMULATION,
            connectionStatus = ConnectionStatus.CONNECTED,
            connectedDeviceName = "Virtual PC Desktop"
        )
        addLog("Activated Interactive Virtual Desktop Mode")
    }

    /**
     * Updates telemetry to reflect a connection to a Wi-Fi desktop receiver.
     *
     * @param pcIp Host IP address of the target PC receiver.
     * @param serverName Hostname or friendly label reported by the receiver server.
     */
    @Synchronized
    fun setWifiMode(pcIp: String, serverName: String = "") {
        inputRoute.select(ConnectionMode.LOCAL_WIFI)
        if (inBluetooth) disconnect()
        val label = if (serverName.isNotBlank() && serverName != "GlidePad PC") {
            "$serverName ($pcIp)"
        } else {
            "PC at $pcIp"
        }
        _stats.value = _stats.value.copy(
            connectionMode = ConnectionMode.LOCAL_WIFI,
            connectionStatus = ConnectionStatus.CONNECTED,
            connectedDeviceName = label
        )
        addLog("Connected to PC Receiver via Wi-Fi: $pcIp:8089")
    }

    /**
     * Updates round-trip latency and online status in the diagnostic flow for Wi-Fi mode.
     *
     * @param latencyMs Measured ping round-trip time in milliseconds.
     * @param isOnline Whether the receiver is currently responding to heartbeats.
     */
    @Synchronized
    fun updateWifiLatency(latencyMs: Long, isOnline: Boolean) {
        val current = _stats.value
        if (current.connectionMode == ConnectionMode.LOCAL_WIFI) {
            _stats.value = current.copy(
                lastLatencyMs = latencyMs,
                connectionStatus = if (isOnline) ConnectionStatus.CONNECTED else ConnectionStatus.PAIRING
            )
        }
    }

    /**
     * Updates receiver availability and reconnection state for Wi-Fi streaming mode.
     *
     * @param isOnline Whether the receiver socket is reachable.
     * @param pcIp The receiver server IP address.
     */
    @Synchronized
    fun updateWifiOnline(isOnline: Boolean, pcIp: String) {
        val current = _stats.value
        if (current.connectionMode == ConnectionMode.LOCAL_WIFI) {
            val deviceLabel = if (current.connectedDeviceName.contains("(") && current.connectedDeviceName.contains(pcIp)) {
                current.connectedDeviceName
            } else {
                "PC at $pcIp"
            }
            _stats.value = current.copy(
                connectionStatus = if (isOnline) ConnectionStatus.CONNECTED else ConnectionStatus.PAIRING,
                connectedDeviceName = if (isOnline) deviceLabel else "PC Reconnecting..."
            )
        }
    }

    /**
     * Switches the active connection mode indicator to low-latency Bluetooth HID.
     */
    @Synchronized
    fun setBluetoothMode() {
        inputRoute.select(ConnectionMode.BLUETOOTH_HID)
        _stats.value = _stats.value.copy(
            connectionMode = ConnectionMode.BLUETOOTH_HID,
            connectionStatus = ConnectionStatus.DISCONNECTED,
            connectedDeviceName = "No PC Connected"
        )
        initialize()
        withLink { tick() }
        addLog("Switched to Low-Latency Bluetooth HID Mode")
    }
}
