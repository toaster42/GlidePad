package com.example.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.sp
import com.example.data.repository.CloudCollectionState
import com.example.ui.theme.TextSecondary

@Composable
internal fun CloudSyncStatus(state: CloudCollectionState<*>, retryRead: () -> Unit, retryWrites: () -> Unit) {
    val snapshot = state.snapshot
    val error = state.error
    val label = when {
        state.account == null -> "Sign in to sync"
        error?.accessDenied == true -> "Cloud access denied"
        error != null -> "Cloud sync unavailable"
        snapshot == null -> "Loading from cloud…"
        snapshot.cached && snapshot.rows.isEmpty() -> "No cloud data available offline"
        snapshot.cached -> "Showing cached data"
        snapshot.pending || state.pendingWrites > 0 -> "Showing local changes"
        snapshot.rows.isEmpty() -> "No items saved"
        else -> "Up to date"
    }
    Column {
        Text(label, color = TextSecondary, fontSize = 11.sp)
        if (state.pendingWrites > 0) {
            Text("Changes waiting to sync (${state.pendingWrites})", color = TextSecondary, fontSize = 11.sp)
        } else if (snapshot?.pending == true) {
            Text("Changes waiting to sync", color = TextSecondary, fontSize = 11.sp)
        }
        if (state.failedWrites > 0) {
            TextButton(onClick = retryWrites) { Text("Retry failed changes (${state.failedWrites})") }
        }
        if (error != null) TextButton(onClick = retryRead) { Text("Refresh cloud data") }
    }
}
