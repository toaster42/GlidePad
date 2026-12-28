package com.example.service

import com.example.model.ConnectionMode

/** Reselecting Wi-Fi also invalidates work queued for the previous receiver. */
internal class InputRoute(initial: ConnectionMode) {
    private class Selection(val mode: ConnectionMode)
    @Volatile private var current = Selection(initial)
    val wifiActive get() = current.mode == ConnectionMode.LOCAL_WIFI

    fun select(mode: ConnectionMode) {
        current = Selection(mode)
    }

    fun key(hid: () -> Unit, wifi: () -> Unit) {
        when (current.mode) {
            ConnectionMode.BLUETOOTH_HID -> hid()
            ConnectionMode.LOCAL_WIFI -> wifi()
            ConnectionMode.SIMULATION -> Unit
        }
    }

    fun wifiPermit(): (() -> Boolean)? {
        val selection = current
        if (selection.mode != ConnectionMode.LOCAL_WIFI) return null
        return { selection === current }
    }
}
