package com.example.ui

import android.app.Application
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.MainViewModel
import com.example.model.TouchpadSettings
import com.example.data.repository.CloudAccount
import com.example.data.repository.CloudCollectionState
import com.example.data.repository.CloudSnapshot
import com.example.ui.components.CloudSyncStatus
import com.example.ui.screens.MacrosScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w640dp-h980dp")
class CloudSyncStatusTest {
    @get:Rule val rule = createComposeRule()

    @Test fun collectionViewsDistinguishCachedEmptyAndServerEmptyAndExposeRetry() {
        val account = CloudAccount("A")
        val state = mutableStateOf(CloudCollectionState<String>())
        var readRetries = 0
        var writeRetries = 0
        rule.setContent {
            MyApplicationTheme { CloudSyncStatus(state.value, { readRetries++ }, { writeRetries++ }) }
        }
        rule.onNodeWithText("Sign in to sync").assertIsDisplayed()
        state.value = CloudCollectionState(account = account)
        rule.onNodeWithText("Loading from cloud…").assertIsDisplayed()
        state.value = state.value.copy(snapshot = CloudSnapshot.Data(emptyList(), cached = true, pending = false))
        rule.onNodeWithText("No cloud data available offline").assertIsDisplayed()
        rule.onNodeWithText("No items saved").assertDoesNotExist()
        state.value = state.value.copy(snapshot = CloudSnapshot.Data(emptyList(), cached = false, pending = false))
        rule.onNodeWithText("No items saved").assertIsDisplayed()
        state.value = state.value.copy(snapshot = CloudSnapshot.Data(listOf("PC"), cached = true, pending = true), pendingWrites = 1)
        rule.onNodeWithText("Showing cached data").assertIsDisplayed()
        rule.onNodeWithText("Changes waiting to sync (1)").assertIsDisplayed()
        state.value = state.value.copy(pendingWrites = 0)
        rule.onNodeWithText("Showing cached data").assertIsDisplayed()
        rule.onNodeWithText("Changes waiting to sync").assertIsDisplayed()
        state.value = state.value.copy(snapshot = CloudSnapshot.Data(emptyList(), cached = false, pending = true))
        rule.onNodeWithText("Showing local changes").assertIsDisplayed()
        rule.onNodeWithText("No items saved").assertDoesNotExist()
        rule.onNodeWithText("Changes waiting to sync").assertIsDisplayed()
        state.value = state.value.copy(error = CloudSnapshot.Error(false), pendingWrites = 0, failedWrites = 1)
        rule.onNodeWithText("Refresh cloud data").performClick()
        rule.onNodeWithText("Retry failed changes (1)").performClick()
        assertEquals(1, readRetries)
        assertEquals(1, writeRetries)
    }

    @Test fun signedOutScreensRetainBuiltInMacrosAndDeviceSettings() {
        val showSettings = mutableStateOf(false)
        rule.setContent {
            val model = androidx.compose.runtime.remember {
                MainViewModel(ApplicationProvider.getApplicationContext<Application>())
            }
            MyApplicationTheme {
                if (showSettings.value) SettingsScreen(model, TouchpadSettings()) else MacrosScreen(model)
            }
        }
        rule.onNodeWithText("Desktop Shortcuts").performClick()
        rule.onNodeWithText("Sign in to sync").assertIsDisplayed()
        rule.onNodeWithText("Copy").assertIsDisplayed()
        showSettings.value = true
        rule.onNodeWithText("Cloud Sync & Profiles").assertIsDisplayed()
        rule.onNodeWithText("Pointer Sensitivity").assertIsDisplayed()
        rule.onNodeWithText("Synced").assertDoesNotExist()
    }
}
