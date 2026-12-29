package dev.mariolange.brotherhl6180dw.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.mariolange.brotherhl6180dw.R
import dev.mariolange.brotherhl6180dw.data.DuplexMode
import dev.mariolange.brotherhl6180dw.data.PaperTray
import dev.mariolange.brotherhl6180dw.data.PrintQuality
import dev.mariolange.brotherhl6180dw.data.TonerDensity
import dev.mariolange.brotherhl6180dw.ipp.PrinterIppInfo
import dev.mariolange.brotherhl6180dw.ipp.PrinterState
import dev.mariolange.brotherhl6180dw.network.DiscoveredPrinter
import dev.mariolange.brotherhl6180dw.ui.theme.BrotherTheme
import dev.mariolange.brotherhl6180dw.ui.theme.StatusColors

/**
 * Stateless root composable for configuring and diagnosing the Brother HL-6180DW printer.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onIpAddressChanged: (String) -> Unit,
    onPortChanged: (String) -> Unit,
    onDuplexChanged: (DuplexMode) -> Unit,
    onTrayChanged: (PaperTray) -> Unit,
    onQualityChanged: (PrintQuality) -> Unit,
    onDensityChanged: (TonerDensity) -> Unit,
    onSaveClick: () -> Unit,
    onTestConnectionClick: () -> Unit,
    onRefreshStatusClick: () -> Unit,
    onPrintTestPageClick: () -> Unit,
    onOpenWebInterfaceClick: () -> Unit,
    onScanSubnetClick: () -> Unit,
    onDiscoveredPrinterClick: (DiscoveredPrinter) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_print),
                        contentDescription = null,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .padding(16.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            PrinterStatusCard(
                ipAddress = uiState.ipAddress,
                printerInfo = uiState.printerInfo,
                isFetching = uiState.isFetchingInfo,
                onRefreshClick = onRefreshStatusClick
            )

            ConnectionCard(
                ipAddress = uiState.ipAddress,
                port = uiState.port,
                connectionTestState = uiState.connectionTestState,
                onIpAddressChanged = onIpAddressChanged,
                onPortChanged = onPortChanged,
                onSaveClick = onSaveClick,
                onTestConnectionClick = onTestConnectionClick
            )

            DefaultPrintOptionsCard(
                duplex = uiState.defaultDuplex,
                tray = uiState.defaultTray,
                quality = uiState.defaultQuality,
                density = uiState.defaultDensity,
                onDuplexChanged = onDuplexChanged,
                onTrayChanged = onTrayChanged,
                onQualityChanged = onQualityChanged,
                onDensityChanged = onDensityChanged
            )

            ToolsDiagnosticsCard(
                hasIpAddress = uiState.ipAddress.isNotBlank(),
                isPrintingTestPage = uiState.isPrintingTestPage,
                isScanning = uiState.isScanning,
                hasScanned = uiState.hasScanned,
                scanResults = uiState.scanResults,
                onPrintTestPageClick = onPrintTestPageClick,
                onOpenWebInterfaceClick = onOpenWebInterfaceClick,
                onScanSubnetClick = onScanSubnetClick,
                onDiscoveredPrinterClick = onDiscoveredPrinterClick
            )
        }
    }
}

@Composable
private fun PrinterStatusCard(
    ipAddress: String,
    printerInfo: PrinterIppInfo?,
    isFetching: Boolean,
    onRefreshClick: () -> Unit
) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.section_printer_status),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.tertiary
                )
                IconButton(
                    onClick = onRefreshClick,
                    enabled = !isFetching && ipAddress.isNotBlank()
                ) {
                    if (isFetching) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            painter = painterResource(R.drawable.ic_refresh),
                            contentDescription = stringResource(R.string.btn_refresh_status)
                        )
                    }
                }
            }

            if (printerInfo != null && printerInfo.isValid) {
                Text(
                    text = printerInfo.makeAndModel,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )

                val stateColor = when (printerInfo.state) {
                    PrinterState.IDLE -> StatusColors.Ready
                    PrinterState.PROCESSING -> StatusColors.Busy
                    PrinterState.STOPPED, PrinterState.UNKNOWN -> MaterialTheme.colorScheme.error
                }
                val stateLabel = when (printerInfo.state) {
                    PrinterState.IDLE -> stringResource(R.string.printer_state_idle)
                    PrinterState.PROCESSING -> stringResource(R.string.printer_state_processing)
                    PrinterState.STOPPED -> stringResource(R.string.printer_state_stopped)
                    PrinterState.UNKNOWN -> stringResource(R.string.printer_state_unknown)
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.status_state, stateLabel),
                        fontWeight = FontWeight.SemiBold,
                        color = stateColor
                    )
                    Text("•", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = stringResource(R.string.status_speed, printerInfo.speedPpm),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                printerInfo.tonerLevel?.let { level ->
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.status_toner, level, printerInfo.tonerName),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    LinearProgressIndicator(
                        progress = { (level / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp),
                        color = if (level < 15) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.tertiary
                        },
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }

                val acceptText = stringResource(
                    if (printerInfo.acceptingJobs) R.string.yes else R.string.no
                )
                Text(
                    text = stringResource(R.string.status_queue, printerInfo.queuedJobs, acceptText),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    text = stringResource(
                        if (ipAddress.isBlank()) {
                            R.string.status_no_ip
                        } else {
                            R.string.status_loading_or_offline
                        }
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ConnectionCard(
    ipAddress: String,
    port: String,
    connectionTestState: ConnectionTestState,
    onIpAddressChanged: (String) -> Unit,
    onPortChanged: (String) -> Unit,
    onSaveClick: () -> Unit,
    onTestConnectionClick: () -> Unit
) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.section_connection),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.tertiary
            )

            OutlinedTextField(
                value = ipAddress,
                onValueChange = onIpAddressChanged,
                label = { Text(stringResource(R.string.ip_address_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri)
            )

            OutlinedTextField(
                value = port,
                onValueChange = onPortChanged,
                label = { Text(stringResource(R.string.port_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onSaveClick,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.save_settings))
                }

                Button(
                    onClick = onTestConnectionClick,
                    enabled = connectionTestState != ConnectionTestState.TESTING,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.test_connection))
                }
            }

            when (connectionTestState) {
                ConnectionTestState.IDLE -> Unit
                ConnectionTestState.TESTING -> Text(
                    text = stringResource(R.string.testing),
                    modifier = Modifier.padding(top = 4.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ConnectionTestState.SUCCESS -> Text(
                    text = stringResource(R.string.connection_success),
                    modifier = Modifier.padding(top = 4.dp),
                    color = StatusColors.Ready
                )
                ConnectionTestState.FAILED -> Text(
                    text = stringResource(R.string.connection_failed),
                    modifier = Modifier.padding(top = 4.dp),
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun DefaultPrintOptionsCard(
    duplex: DuplexMode,
    tray: PaperTray,
    quality: PrintQuality,
    density: TonerDensity,
    onDuplexChanged: (DuplexMode) -> Unit,
    onTrayChanged: (PaperTray) -> Unit,
    onQualityChanged: (PrintQuality) -> Unit,
    onDensityChanged: (TonerDensity) -> Unit
) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.section_default_settings),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.tertiary
            )

            DropdownSetting(
                label = stringResource(R.string.label_duplex),
                selectedValue = duplex,
                options = listOf(
                    DuplexMode.ONE_SIDED to stringResource(R.string.duplex_off),
                    DuplexMode.LONG_EDGE to stringResource(R.string.duplex_long_edge),
                    DuplexMode.SHORT_EDGE to stringResource(R.string.duplex_short_edge)
                ),
                onSelected = onDuplexChanged
            )

            DropdownSetting(
                label = stringResource(R.string.label_tray),
                selectedValue = tray,
                options = listOf(
                    PaperTray.AUTO to stringResource(R.string.tray_auto),
                    PaperTray.TRAY_1 to stringResource(R.string.tray_1),
                    PaperTray.TRAY_2 to stringResource(R.string.tray_2),
                    PaperTray.MANUAL to stringResource(R.string.tray_manual)
                ),
                onSelected = onTrayChanged
            )

            DropdownSetting(
                label = stringResource(R.string.label_quality),
                selectedValue = quality,
                options = listOf(
                    PrintQuality.ECO_300 to stringResource(R.string.quality_eco),
                    PrintQuality.NORMAL_600 to stringResource(R.string.quality_normal),
                    PrintQuality.HIGH_1200 to stringResource(R.string.quality_high)
                ),
                onSelected = onQualityChanged
            )

            DropdownSetting(
                label = stringResource(R.string.label_density),
                selectedValue = density,
                options = listOf(
                    TonerDensity.LIGHT to stringResource(R.string.density_light),
                    TonerDensity.MEDIUM to stringResource(R.string.density_medium),
                    TonerDensity.DARK to stringResource(R.string.density_dark)
                ),
                onSelected = onDensityChanged
            )
        }
    }
}

@Composable
private fun ToolsDiagnosticsCard(
    hasIpAddress: Boolean,
    isPrintingTestPage: Boolean,
    isScanning: Boolean,
    hasScanned: Boolean,
    scanResults: List<DiscoveredPrinter>,
    onPrintTestPageClick: () -> Unit,
    onOpenWebInterfaceClick: () -> Unit,
    onScanSubnetClick: () -> Unit,
    onDiscoveredPrinterClick: (DiscoveredPrinter) -> Unit
) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.section_tools),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.tertiary
            )

            Button(
                onClick = onPrintTestPageClick,
                enabled = hasIpAddress && !isPrintingTestPage,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary)
            ) {
                if (isPrintingTestPage) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onTertiary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        painter = painterResource(R.drawable.ic_print),
                        contentDescription = null
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.print_test_page))
            }

            Button(
                onClick = onOpenWebInterfaceClick,
                enabled = hasIpAddress,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
            ) {
                Text(stringResource(R.string.open_web_interface))
            }

            Button(
                onClick = onScanSubnetClick,
                modifier = Modifier.fillMaxWidth(),
                enabled = !isScanning,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                if (isScanning) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.scanning))
                } else {
                    Icon(
                        painter = painterResource(R.drawable.ic_refresh),
                        contentDescription = null
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.scan_subnet))
                }
            }

            if (scanResults.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.found_printers),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 8.dp)
                )
                scanResults.forEach { printer ->
                    ListItem(
                        headlineContent = { Text(printer.ipAddress) },
                        supportingContent = {
                            Text(stringResource(R.string.found_printer_port, printer.port))
                        },
                        modifier = Modifier.clickable { onDiscoveredPrinterClick(printer) }
                    )
                }
            } else if (hasScanned && !isScanning) {
                Text(
                    text = stringResource(R.string.no_devices_found),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}

/**
 * Type-safe Material 3 exposed dropdown selector.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> DropdownSetting(
    label: String,
    selectedValue: T,
    options: List<Pair<T, String>>,
    onSelected: (T) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val currentDisplay = options.firstOrNull { it.first == selectedValue }?.second ?: ""

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
        modifier = Modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            value = currentDisplay,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth()
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { (value, display) ->
                DropdownMenuItem(
                    text = { Text(display) },
                    onClick = {
                        onSelected(value)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun SettingsScreenPreview() {
    BrotherTheme {
        SettingsScreen(
            uiState = SettingsUiState(
                ipAddress = "192.168.10.160",
                port = "80",
                printerInfo = PrinterIppInfo(
                    makeAndModel = "Brother HL-6180DW series",
                    state = PrinterState.IDLE,
                    tonerLevel = 72,
                    tonerName = "Black Toner Cartridge",
                    acceptingJobs = true,
                    queuedJobs = 0,
                    speedPpm = 40
                )
            ),
            onIpAddressChanged = {},
            onPortChanged = {},
            onDuplexChanged = {},
            onTrayChanged = {},
            onQualityChanged = {},
            onDensityChanged = {},
            onSaveClick = {},
            onTestConnectionClick = {},
            onRefreshStatusClick = {},
            onPrintTestPageClick = {},
            onOpenWebInterfaceClick = {},
            onScanSubnetClick = {},
            onDiscoveredPrinterClick = {}
        )
    }
}
