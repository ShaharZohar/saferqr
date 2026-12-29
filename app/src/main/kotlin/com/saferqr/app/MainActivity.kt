package com.saferqr.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.saferqr.app.ui.InspectorViewModel
import com.saferqr.app.ui.components.PayloadInspectorSheet
import com.saferqr.app.ui.screens.ScannerScreen
import com.saferqr.app.ui.screens.HistoryScreen
import com.saferqr.app.ui.theme.SaferQrTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as SaferQrApplication
        setContent {
            SaferQrTheme {
                val vm: InspectorViewModel = viewModel(
                    factory = InspectorViewModel.Factory(app.historyRepository),
                )
                SaferQrApp(vm)
            }
        }
    }
}

@Composable
private fun SaferQrApp(vm: InspectorViewModel) {
    val uiState by vm.uiState.collectAsState()
    val historyItems by vm.filteredHistory.collectAsState()
    var selectedTab by remember { mutableIntStateOf(0) }
    var showManualDialog by remember { mutableStateOf(false) }

    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.QrCodeScanner, contentDescription = "Scanner") },
                    label = { Text("Scanner") },
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.History, contentDescription = "Scan History") },
                    label = { Text("History") },
                )
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding()),
        ) {
            if (selectedTab == 0) {
                ScannerScreen(
                    isPaused = uiState.activeInspection != null,
                    isTorchEnabled = uiState.isTorchEnabled,
                    statusBanner = uiState.statusBanner,
                    onToggleTorch = vm::toggleTorch,
                    onBarcodeDetected = vm::onBarcodeDetected,
                    onOpenManualDialog = { showManualDialog = true },
                    onImageScanError = vm::showBanner,
                )
            } else {
                HistoryScreen(
                    items = historyItems,
                    searchQuery = uiState.searchQuery,
                    selectedCategory = uiState.selectedCategory,
                    pinnedOnly = uiState.pinnedOnly,
                    onSearchChange = vm::updateSearchQuery,
                    onCategorySelected = vm::selectCategory,
                    onTogglePinnedOnly = vm::togglePinnedOnly,
                    onOpenItem = vm::openFromHistory,
                    onTogglePin = vm::togglePinned,
                    onDeleteItem = vm::deleteEntry,
                    onClearUnpinned = vm::clearUnpinned,
                )
            }
        }
    }

    uiState.activeInspection?.let { inspection ->
        PayloadInspectorSheet(
            inspection = inspection,
            savedTitle = uiState.activeTitle,
            savedNotes = uiState.activeNotes,
            isUnrolling = uiState.isUnrolling,
            onUnrollUrl = vm::unrollCurrentUrl,
            onUpdateMetadata = vm::updateActiveMetadata,
            onDismiss = vm::dismissInspector,
        )
    }

    if (showManualDialog) {
        ManualInspectDialog(
            onInspect = { raw ->
                showManualDialog = false
                vm.inspectManualPayload(raw)
            },
            onDismiss = { showManualDialog = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ManualInspectDialog(
    onInspect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var input by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Inspect Raw Payload") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text("Paste URL, WIFI:, vCard, or barcode") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AssistChip(
                        onClick = { input = "https://bit.ly/3example?utm_source=qr&fbclid=abc123" },
                        label = { Text("Sample Short URL") },
                    )
                    AssistChip(
                        onClick = { input = "WIFI:T:WPA;S:CafeGuest_5G;P:Espresso2026!;H:false;;" },
                        label = { Text("Sample Wi-Fi") },
                    )
                    AssistChip(
                        onClick = {
                            input = "BEGIN:VCARD\nVERSION:3.0\nFN:Alex Rivera\nORG:SecOps Labs\nTEL:+1-555-0199\nEMAIL:alex@secops.example\nEND:VCARD"
                        },
                        label = { Text("Sample vCard") },
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onInspect(input) },
                enabled = input.isNotBlank(),
            ) {
                Text("Inspect")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
