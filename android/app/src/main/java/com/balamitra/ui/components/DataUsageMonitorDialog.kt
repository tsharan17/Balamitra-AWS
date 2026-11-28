package com.balamitra.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.balamitra.ui.state.BalamitraUiState
import com.balamitra.ui.state.BalamitraViewModel
import java.util.Locale

fun formatBytes(b: Long): String = when {
    b < 1024 -> "$b B"
    b < 1024 * 1024 -> String.format(Locale.US, "%.1f KB", b / 1024.0)
    else -> String.format(Locale.US, "%.2f MB", b / (1024.0 * 1024.0))
}

/** Network use and sync status, measured by the app's own API client. No estimates. */
@Composable
fun DataUsageMonitorDialog(
    state: BalamitraUiState,
    viewModel: BalamitraViewModel
) {
    if (!state.isDataMonitorDialogOpen) return
    AlertDialog(
        onDismissRequest = { viewModel.closeDataMonitorDialog() },
        title = { Text("Data and sync", fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Text("Network: ${if (state.isOfflineProofActive) "offline" else "online"}${if (state.forceOffline) " (forced offline for the demo)" else ""}", fontSize = 13.sp)
                Text("Data used today: ${formatBytes(state.dataUsedTodayBytes)} in ${state.cloudCallsToday} cloud calls (measured, incl. approx. headers)", fontSize = 13.sp)
                Spacer(modifier = Modifier.height(8.dp))
                Text("What is sent", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text("To the cloud model: de-identified note text, <CHILD>, a random id, age in months and sex. To the dashboard: this month's counts for the whole centre. Nothing else.", fontSize = 12.sp)
                Spacer(modifier = Modifier.height(8.dp))
                Text("Last sync", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(state.syncMessage, fontSize = 12.sp)
                if (!state.isWorkerSignedIn) {
                    Text("Sync needs a worker account (sign out and sign in with one). Demo mode alone works fully offline.", fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            Button(onClick = { viewModel.syncNow() }, enabled = state.isWorkerSignedIn) { Text("Sync centre counts now") }
        },
        dismissButton = {
            OutlinedButton(onClick = { viewModel.closeDataMonitorDialog() }) { Text("Close") }
        }
    )
}
