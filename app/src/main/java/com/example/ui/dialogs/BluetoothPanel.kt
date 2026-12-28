package com.example.ui.dialogs

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.service.HidPanelState
import com.example.service.HidSession
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
internal fun <H : Any> BluetoothPanel(
    panel: HidPanelState<H>,
    status: String,
    refresh: () -> Unit,
    connect: (H) -> Unit,
    disconnect: () -> Unit
) {
    Column(Modifier.fillMaxWidth().testTag("bluetooth_panel")) {
        Text(status, color = TextPrimary)
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = refresh) { Text("Refresh", color = NeonCyan) }
            if (panel.active != null || panel.busy) {
                TextButton(onClick = disconnect, enabled = panel.selected != null) {
                    Text(if (panel.active != null) "Disconnect" else "Cancel")
                }
            }
        }
        panel.retry?.let { host ->
            TextButton(onClick = { connect(host) }) {
                Text("Retry")
                Spacer(Modifier.width(8.dp))
                Text(panel.hosts.getValue(host), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (panel.phase == null) {
            Text("Check Bluetooth and Nearby devices access in Android settings, then refresh.", color = TextSecondary)
        } else if (panel.hosts.isEmpty()) {
            Text("No paired devices. Pair a computer in Android Bluetooth settings, then return here.", color = TextSecondary)
        } else {
            Text("Paired devices", color = TextSecondary)
        }
        panel.hosts.forEach { (host, label) ->
            val active = panel.active == host
            TextButton(
                modifier = Modifier.fillMaxWidth(),
                enabled = panel.phase != null && !panel.busy && !active,
                onClick = { connect(host) }
            ) {
                Text(label, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.width(8.dp))
                Text(when {
                    active -> "Connected"
                    panel.selected == host && panel.phase == HidSession.Phase.CONNECTING -> "Connecting"
                    else -> "Connect"
                })
            }
        }
    }
}
