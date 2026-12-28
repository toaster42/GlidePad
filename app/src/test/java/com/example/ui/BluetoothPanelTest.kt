package com.example.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.model.ConnectionStatus
import com.example.model.DiagnosticStats
import com.example.service.HidPanelState
import com.example.service.HidSession.Phase
import com.example.service.readBondedHosts
import com.example.ui.components.ConnectionHeader
import com.example.ui.dialogs.BluetoothPanel
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w600dp-h800dp")
class BluetoothPanelTest {
    @get:Rule val rule = createComposeRule()

    @Test fun refreshReplacesEmptyListWithoutConnectingAndRetryUsesIdentity() {
        val hosts = requireNotNull(readBondedHosts({ linkedSetOf(1, 2) }) { "PC" })
        val state = mutableStateOf(HidPanelState<Int>(phase = Phase.IDLE))
        val calls = mutableListOf<Int>()
        rule.setContent {
            MyApplicationTheme {
                AlertDialog(
                    onDismissRequest = {},
                    confirmButton = {},
                    text = {
                        BluetoothPanel(state.value, "Bluetooth", {
                            state.value = HidPanelState(hosts, Phase.IDLE)
                        }, { calls.add(it) }, {})
                    }
                )
            }
        }
        rule.onNodeWithText("No paired devices", substring = true).assertIsDisplayed()
        rule.onNodeWithText("Refresh").performClick()
        rule.onNodeWithText("PC (2)").assertIsDisplayed().performClick()
        assertEquals(listOf(2), calls)
        state.value = HidPanelState(hosts, Phase.CONNECTING, selected = 2)
        rule.onNodeWithText("PC (1)").assertIsNotEnabled()
        rule.onNodeWithText("Cancel").assertIsEnabled()
        state.value = HidPanelState(hosts, Phase.FAILED, selected = 2)
        rule.onNodeWithText("Retry").performClick()
        assertEquals(listOf(2, 2), calls)
        state.value = HidPanelState(mapOf(1 to "PC"), Phase.FAILED, selected = 2)
        rule.onNodeWithText("Retry").assertDoesNotExist()
    }

    @Test fun headerAndDialogAgreeAndDisconnectDisablesOldHost() {
        val active = mutableStateOf(true)
        rule.setContent {
            MyApplicationTheme {
                val name = if (active.value) "Work PC" else "Bluetooth permission required"
                val stats = DiagnosticStats(connectedDeviceName = name,
                    connectionStatus = if (active.value) ConnectionStatus.CONNECTED else ConnectionStatus.DISCONNECTED)
                Column {
                    ConnectionHeader(stats, {}, {})
                    BluetoothPanel(
                        if (active.value) HidPanelState(mapOf(1 to name), Phase.CONNECTED, 1, 1)
                        else HidPanelState<Int>(),
                        name, {}, {}, { active.value = false }
                    )
                }
            }
        }
        rule.onNode(hasText("Work PC") and hasAnyAncestor(hasTestTag("connection_header"))).assertExists()
        rule.onNodeWithText("Connected").assertIsNotEnabled()
        rule.onNodeWithText("Disconnect").performClick()
        rule.onNodeWithText("Connected").assertDoesNotExist()
        rule.onAllNodesWithText("Bluetooth permission required").assertCountEquals(2)
        rule.onNodeWithText("No paired devices", substring = true).assertDoesNotExist()
    }

    @Test fun revocationDuringEnumerationDoesNotReturnPartialResults() {
        assertNull(readBondedHosts({ linkedSetOf(1, 2) }) {
            if (it == 2) throw SecurityException()
            "PC"
        })
        assertNull(readBondedHosts<Int>({ throw SecurityException() }) { "PC" })
        assertEquals(emptyMap<Int, String>(), readBondedHosts<Int>({ emptySet() }) { "PC" })
    }

    @Test fun profileErrorsAreDistinctFromEmptyListAndDisableHostSelection() {
        val message = mutableStateOf("Bluetooth off")
        rule.setContent {
            MyApplicationTheme {
                BluetoothPanel(HidPanelState(mapOf(1 to "PC")), message.value, {}, {}, {})
            }
        }
        for (reason in listOf("Bluetooth off", "Bluetooth HID unavailable", "HID registration failed")) {
            message.value = reason
            rule.onNodeWithText(reason).assertIsDisplayed()
            rule.onNodeWithText("PC").assertIsNotEnabled()
            rule.onNodeWithText("No paired devices", substring = true).assertDoesNotExist()
        }
    }
}
