package dev.mariolange.brotherhl6180dw.ui.settings

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.mariolange.brotherhl6180dw.R
import dev.mariolange.brotherhl6180dw.data.DuplexMode
import dev.mariolange.brotherhl6180dw.data.PaperTray
import dev.mariolange.brotherhl6180dw.data.PrintQuality
import dev.mariolange.brotherhl6180dw.data.PrinterSettings
import dev.mariolange.brotherhl6180dw.data.TonerDensity
import dev.mariolange.brotherhl6180dw.ipp.PrinterIppInfo
import dev.mariolange.brotherhl6180dw.ipp.PrinterState
import dev.mariolange.brotherhl6180dw.network.DiscoveredPrinter
import dev.mariolange.brotherhl6180dw.ui.theme.BrotherTheme
import dev.mariolange.brotherhl6180dw.ui.theme.LocalBrotherColors
import dev.mariolange.brotherhl6180dw.ui.theme.TabularHeroMetricStyle
import dev.mariolange.brotherhl6180dw.ui.theme.TabularMetricStyle

private val HardwarePanelShape = RoundedCornerShape(12.dp)
private val HardwareControlShape = RoundedCornerShape(8.dp)
private val SegmentShape = RoundedCornerShape(6.dp)

/**
 * Hardware-utility settings screen modeled around the Brother HL-6180DW physical front panel.
 *
 * Hierarchy:
 * 1. **Front Panel Console** (sole framed hero surface: live LED status, 10-segment toner gauge,
 *    3-column telemetry strip).
 * 2. **Flat hairline-structured sections** below (Connection, Print defaults with one-tap tactile
 *    segmented controls, and quiet Diagnostics rows).
 */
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
    val palette = LocalBrotherColors.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.chassis)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        // Minimal top identity bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_print),
                contentDescription = null,
                tint = palette.cobalt,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineSmall,
                color = palette.paperInk
            )
        }

        // Hero Element: Recessed Hardware Front Panel
        PrinterFrontPanel(
            ipAddress = uiState.ipAddress,
            printerInfo = uiState.printerInfo,
            isFetching = uiState.isFetchingInfo,
            onRefreshClick = onRefreshStatusClick
        )

        // Section 1: Connection (inline IP + Port, Save & Test)
        ConnectionSection(
            ipAddress = uiState.ipAddress,
            port = uiState.port,
            connectionTestState = uiState.connectionTestState,
            onIpAddressChanged = onIpAddressChanged,
            onPortChanged = onPortChanged,
            onSaveClick = onSaveClick,
            onTestConnectionClick = onTestConnectionClick
        )

        HorizontalDivider(thickness = 1.dp, color = palette.bezel)

        // Section 2: Print defaults (tactile one-tap segmented controls)
        PrintDefaultsSection(
            duplex = uiState.defaultDuplex,
            tray = uiState.defaultTray,
            quality = uiState.defaultQuality,
            density = uiState.defaultDensity,
            onDuplexChanged = onDuplexChanged,
            onTrayChanged = onTrayChanged,
            onQualityChanged = onQualityChanged,
            onDensityChanged = onDensityChanged
        )

        HorizontalDivider(thickness = 1.dp, color = palette.bezel)

        // Section 3: Quiet diagnostic utility rows
        DiagnosticsSection(
            rawHost = uiState.ipAddress,
            isPrintingTestPage = uiState.isPrintingTestPage,
            isScanning = uiState.isScanning,
            hasScanned = uiState.hasScanned,
            scanResults = uiState.scanResults,
            onPrintTestPageClick = onPrintTestPageClick,
            onOpenWebInterfaceClick = onOpenWebInterfaceClick,
            onScanSubnetClick = onScanSubnetClick,
            onDiscoveredPrinterClick = onDiscoveredPrinterClick
        )

        Spacer(modifier = Modifier.height(12.dp))
    }
}

/**
 * Framed hardware instrument console echoing the physical Brother HL-6180DW LCD & LED panel.
 */
@Composable
private fun PrinterFrontPanel(
    ipAddress: String,
    printerInfo: PrinterIppInfo?,
    isFetching: Boolean,
    onRefreshClick: () -> Unit
) {
    val palette = LocalBrotherColors.current
    val sanitizedHost = PrinterSettings.sanitizeHost(ipAddress)
    val isOnline = printerInfo != null && printerInfo.isValid

    val ledColor = when {
        !isOnline -> palette.mutedSteel.copy(alpha = 0.45f)
        printerInfo.state == PrinterState.IDLE -> palette.ledReady
        printerInfo.state == PrinterState.PROCESSING -> palette.ledBusy
        else -> palette.ledFault
    }

    val stateLabel = when {
        !isOnline -> null
        printerInfo.state == PrinterState.IDLE -> stringResource(R.string.printer_state_idle)
        printerInfo.state == PrinterState.PROCESSING -> stringResource(R.string.printer_state_processing)
        printerInfo.state == PrinterState.STOPPED -> stringResource(R.string.printer_state_stopped)
        else -> stringResource(R.string.printer_state_unknown)
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = HardwarePanelShape,
        color = palette.panel,
        border = BorderStroke(1.dp, palette.bezel)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            // Header: Status LED + Model / State + Refresh button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatusLed(color = ledColor, glowing = isOnline)
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = when {
                                isOnline -> printerInfo.makeAndModel
                                sanitizedHost.isBlank() -> stringResource(R.string.status_no_ip_title)
                                isFetching -> stringResource(R.string.status_loading_title)
                                else -> stringResource(R.string.status_offline_title)
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.paperInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (stateLabel != null) {
                            Text(
                                text = stateLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = ledColor
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onRefreshClick,
                    enabled = !isFetching && sanitizedHost.isNotBlank(),
                    modifier = Modifier.size(48.dp)
                ) {
                    if (isFetching) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = palette.cobalt
                        )
                    } else {
                        Icon(
                            painter = painterResource(R.drawable.ic_refresh),
                            contentDescription = stringResource(R.string.btn_refresh_status),
                            tint = if (sanitizedHost.isNotBlank()) palette.paperInk else palette.mutedSteel.copy(alpha = 0.4f)
                        )
                    }
                }
            }

            if (isOnline) {
                val info = printerInfo

                // 10-segment physical toner gauge
                info.tonerLevel?.let { level ->
                    Spacer(modifier = Modifier.height(18.dp))
                    TonerLevelGauge(
                        levelPercent = level,
                        cartridgeName = info.tonerName
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))
                HorizontalDivider(thickness = 1.dp, color = palette.bezel)
                Spacer(modifier = Modifier.height(14.dp))

                // 3-column hardware telemetry strip (replaces middle-dot meta string)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TelemetryCell(
                        label = stringResource(R.string.metric_queue_label),
                        value = stringResource(R.string.metric_queue_value, info.queuedJobs),
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryCell(
                        label = stringResource(R.string.metric_speed_label),
                        value = stringResource(R.string.metric_speed_value, info.speedPpm),
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryCell(
                        label = stringResource(R.string.metric_accepting_label),
                        value = stringResource(if (info.acceptingJobs) R.string.yes else R.string.no),
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = if (sanitizedHost.isBlank()) {
                        stringResource(R.string.status_no_ip)
                    } else {
                        stringResource(R.string.status_loading_or_offline, sanitizedHost)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.mutedSteel
                )
            }
        }
    }
}

/**
 * Physical-style printer indicator LED with a soft translucent halo when active.
 */
@Composable
private fun StatusLed(color: Color, glowing: Boolean) {
    Box(
        modifier = Modifier.size(18.dp),
        contentAlignment = Alignment.Center
    ) {
        if (glowing) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.22f))
            )
        }
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
    }
}

/**
 * 10-segment toner cartridge meter inspired by Brother hardware readouts.
 * Animates smoothly once when live IPP toner level arrives.
 */
@Composable
private fun TonerLevelGauge(
    levelPercent: Int,
    cartridgeName: String
) {
    val palette = LocalBrotherColors.current
    val clamped = levelPercent.coerceIn(0, 100)
    val animatedFraction by animateFloatAsState(
        targetValue = clamped / 100f,
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "tonerGauge"
    )
    val activeFillColor = if (clamped < 15) palette.ledFault else palette.paperInk
    val segmentCount = 10

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = cartridgeName,
                style = MaterialTheme.typography.bodySmall,
                color = palette.mutedSteel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.toner_percent, clamped),
                style = TabularHeroMetricStyle,
                color = if (clamped < 15) palette.ledFault else palette.paperInk
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            for (index in 0 until segmentCount) {
                val segmentStart = index / segmentCount.toFloat()
                val segmentEnd = (index + 1) / segmentCount.toFloat()
                val segmentFill = ((animatedFraction - segmentStart) / (segmentEnd - segmentStart))
                    .coerceIn(0f, 1f)

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(9.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(palette.controlWell)
                ) {
                    if (segmentFill > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(segmentFill)
                                .height(9.dp)
                                .background(activeFillColor)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalBrotherColors.current
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = palette.mutedSteel
        )
        Text(
            text = value,
            style = TabularMetricStyle,
            color = palette.paperInk
        )
    }
}

@Composable
private fun ConnectionSection(
    ipAddress: String,
    port: String,
    connectionTestState: ConnectionTestState,
    onIpAddressChanged: (String) -> Unit,
    onPortChanged: (String) -> Unit,
    onSaveClick: () -> Unit,
    onTestConnectionClick: () -> Unit
) {
    val palette = LocalBrotherColors.current
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = palette.controlWell,
        unfocusedContainerColor = palette.controlWell,
        focusedBorderColor = palette.cobalt,
        unfocusedBorderColor = palette.bezel,
        focusedTextColor = palette.paperInk,
        unfocusedTextColor = palette.paperInk,
        focusedLabelColor = palette.cobalt,
        unfocusedLabelColor = palette.mutedSteel,
        cursorColor = palette.cobalt
    )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = stringResource(R.string.section_connection),
            style = MaterialTheme.typography.titleMedium,
            color = palette.paperInk
        )

        // Inline IP + Port row for immediate host:port readability
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = ipAddress,
                onValueChange = onIpAddressChanged,
                label = { Text(stringResource(R.string.ip_address_hint)) },
                placeholder = {
                    Text(
                        text = stringResource(R.string.ip_address_placeholder),
                        color = palette.mutedSteel.copy(alpha = 0.55f)
                    )
                },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"),
                shape = HardwareControlShape,
                colors = fieldColors,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.weight(0.68f)
            )

            OutlinedTextField(
                value = port,
                onValueChange = onPortChanged,
                label = { Text(stringResource(R.string.port_hint)) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"),
                shape = HardwareControlShape,
                colors = fieldColors,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(0.32f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onSaveClick,
                shape = HardwareControlShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.cobalt,
                    contentColor = palette.onAccent
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Text(
                    text = stringResource(R.string.save_settings),
                    style = MaterialTheme.typography.labelLarge
                )
            }

            OutlinedButton(
                onClick = onTestConnectionClick,
                enabled = connectionTestState != ConnectionTestState.TESTING,
                shape = HardwareControlShape,
                border = BorderStroke(1.dp, palette.bezel),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = palette.paperInk,
                    disabledContentColor = palette.mutedSteel
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Text(
                    text = stringResource(R.string.test_connection),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }

        AnimatedVisibility(
            visible = connectionTestState != ConnectionTestState.IDLE,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            val (message, color) = when (connectionTestState) {
                ConnectionTestState.TESTING -> stringResource(R.string.testing) to palette.mutedSteel
                ConnectionTestState.SUCCESS -> stringResource(R.string.connection_success) to palette.ledReady
                ConnectionTestState.FAILED -> stringResource(R.string.connection_failed) to palette.ledFault
                ConnectionTestState.IDLE -> "" to palette.mutedSteel
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 2.dp)
            ) {
                if (connectionTestState == ConnectionTestState.TESTING) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = palette.cobalt
                    )
                } else if (connectionTestState == ConnectionTestState.SUCCESS) {
                    Icon(
                        painter = painterResource(R.drawable.ic_check),
                        contentDescription = null,
                        tint = color,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = color
                )
            }
        }
    }
}

@Composable
private fun PrintDefaultsSection(
    duplex: DuplexMode,
    tray: PaperTray,
    quality: PrintQuality,
    density: TonerDensity,
    onDuplexChanged: (DuplexMode) -> Unit,
    onTrayChanged: (PaperTray) -> Unit,
    onQualityChanged: (PrintQuality) -> Unit,
    onDensityChanged: (TonerDensity) -> Unit
) {
    val palette = LocalBrotherColors.current

    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Text(
            text = stringResource(R.string.section_default_settings),
            style = MaterialTheme.typography.titleMedium,
            color = palette.paperInk
        )

        SegmentedSetting(
            label = stringResource(R.string.label_duplex),
            selected = duplex,
            options = listOf(
                DuplexMode.ONE_SIDED to stringResource(R.string.duplex_off),
                DuplexMode.LONG_EDGE to stringResource(R.string.duplex_long_edge),
                DuplexMode.SHORT_EDGE to stringResource(R.string.duplex_short_edge)
            ),
            onSelected = onDuplexChanged
        )

        SegmentedSetting(
            label = stringResource(R.string.label_quality),
            selected = quality,
            options = listOf(
                PrintQuality.ECO_300 to stringResource(R.string.quality_eco),
                PrintQuality.NORMAL_600 to stringResource(R.string.quality_normal),
                PrintQuality.HIGH_1200 to stringResource(R.string.quality_high)
            ),
            onSelected = onQualityChanged
        )

        SegmentedSetting(
            label = stringResource(R.string.label_density),
            selected = density,
            options = listOf(
                TonerDensity.LIGHT to stringResource(R.string.density_light),
                TonerDensity.MEDIUM to stringResource(R.string.density_medium),
                TonerDensity.DARK to stringResource(R.string.density_dark)
            ),
            onSelected = onDensityChanged
        )

        TrayGridSetting(
            label = stringResource(R.string.label_tray),
            selected = tray,
            options = listOf(
                PaperTray.AUTO to stringResource(R.string.tray_auto),
                PaperTray.TRAY_1 to stringResource(R.string.tray_1),
                PaperTray.TRAY_2 to stringResource(R.string.tray_2),
                PaperTray.MANUAL to stringResource(R.string.tray_manual)
            ),
            onSelected = onTrayChanged
        )
    }
}

/**
 * Tactile single-row segmented control with 48dp minimum touch height and recessed hardware well.
 */
@Composable
private fun <T> SegmentedSetting(
    label: String,
    selected: T,
    options: List<Pair<T, String>>,
    onSelected: (T) -> Unit
) {
    val palette = LocalBrotherColors.current

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = palette.mutedSteel
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(HardwareControlShape)
                .background(palette.controlWell)
                .border(1.dp, palette.bezel, HardwareControlShape)
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            options.forEach { (value, text) ->
                val isSelected = value == selected
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(SegmentShape)
                        .background(if (isSelected) palette.cobalt else Color.Transparent)
                        .semantics { this.selected = isSelected }
                        .clickable(role = Role.RadioButton) { onSelected(value) }
                        .padding(horizontal = 6.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = text,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isSelected) palette.onAccent else palette.mutedSteel,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * 2x2 tactile grid selector for 4-way paper tray options so German/English labels never crowd.
 */
@Composable
private fun TrayGridSetting(
    label: String,
    selected: PaperTray,
    options: List<Pair<PaperTray, String>>,
    onSelected: (PaperTray) -> Unit
) {
    val palette = LocalBrotherColors.current

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = palette.mutedSteel
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            options.chunked(2).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowItems.forEach { (tray, text) ->
                        val isSelected = tray == selected
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(HardwareControlShape)
                                .background(if (isSelected) palette.cobalt else palette.controlWell)
                                .border(
                                    width = 1.dp,
                                    color = if (isSelected) palette.cobalt else palette.bezel,
                                    shape = HardwareControlShape
                                )
                                .semantics { this.selected = isSelected }
                                .clickable(role = Role.RadioButton) { onSelected(tray) }
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                text = text,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) palette.onAccent else palette.mutedSteel,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagnosticsSection(
    rawHost: String,
    isPrintingTestPage: Boolean,
    isScanning: Boolean,
    hasScanned: Boolean,
    scanResults: List<DiscoveredPrinter>,
    onPrintTestPageClick: () -> Unit,
    onOpenWebInterfaceClick: () -> Unit,
    onScanSubnetClick: () -> Unit,
    onDiscoveredPrinterClick: (DiscoveredPrinter) -> Unit
) {
    val palette = LocalBrotherColors.current
    val host = PrinterSettings.sanitizeHost(rawHost)
    val hasHost = host.isNotBlank()

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = stringResource(R.string.section_tools),
            style = MaterialTheme.typography.titleMedium,
            color = palette.paperInk,
            modifier = Modifier.padding(bottom = 6.dp)
        )

        DiagnosticActionRow(
            iconRes = R.drawable.ic_print,
            title = stringResource(R.string.print_test_page),
            subtitle = stringResource(R.string.print_test_page_subtitle),
            enabled = hasHost && !isPrintingTestPage,
            isBusy = isPrintingTestPage,
            onClick = onPrintTestPageClick
        )

        HorizontalDivider(thickness = 1.dp, color = palette.bezel.copy(alpha = 0.6f))

        DiagnosticActionRow(
            iconRes = R.drawable.ic_network_scan,
            title = if (isScanning) stringResource(R.string.scanning) else stringResource(R.string.scan_subnet),
            subtitle = stringResource(R.string.scan_subnet_subtitle),
            enabled = !isScanning,
            isBusy = isScanning,
            onClick = onScanSubnetClick
        )

        AnimatedVisibility(
            visible = scanResults.isNotEmpty() || (hasScanned && !isScanning),
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 8.dp)
                    .clip(HardwareControlShape)
                    .background(palette.controlWell)
                    .border(1.dp, palette.bezel, HardwareControlShape)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (scanResults.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.found_printers),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.mutedSteel
                    )
                    scanResults.forEachIndexed { index, printer ->
                        if (index > 0) {
                            HorizontalDivider(thickness = 1.dp, color = palette.bezel.copy(alpha = 0.5f))
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(SegmentShape)
                                .clickable { onDiscoveredPrinterClick(printer) }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = printer.ipAddress,
                                style = TabularMetricStyle,
                                color = palette.paperInk
                            )
                            Text(
                                text = stringResource(R.string.found_printer_port, printer.port),
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = palette.cobalt
                            )
                        }
                    }
                } else {
                    Text(
                        text = stringResource(R.string.no_devices_found),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.mutedSteel
                    )
                }
            }
        }

        HorizontalDivider(thickness = 1.dp, color = palette.bezel.copy(alpha = 0.6f))

        DiagnosticActionRow(
            iconRes = R.drawable.ic_open_in_new,
            title = stringResource(R.string.open_web_interface),
            subtitle = if (hasHost) "http://$host" else stringResource(R.string.open_web_interface_subtitle),
            enabled = hasHost,
            isBusy = false,
            onClick = onOpenWebInterfaceClick
        )
    }
}

@Composable
private fun DiagnosticActionRow(
    @DrawableRes iconRes: Int,
    title: String,
    subtitle: String,
    enabled: Boolean,
    isBusy: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalBrotherColors.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clip(HardwareControlShape)
            .clickable(enabled = enabled, onClick = onClick)
            .alpha(if (enabled || isBusy) 1f else 0.45f)
            .padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(HardwareControlShape)
                .background(palette.panel)
                .border(1.dp, palette.bezel, HardwareControlShape),
            contentAlignment = Alignment.Center
        ) {
            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = palette.cobalt
                )
            } else {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = palette.paperInk,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = palette.paperInk
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.mutedSteel
            )
        }
    }
}

@Preview(name = "Dark Online", showBackground = true, backgroundColor = 0xFF14171B)
@Composable
private fun SettingsScreenOnlinePreview() {
    BrotherTheme(darkTheme = true) {
        SettingsScreen(
            uiState = SettingsUiState(
                ipAddress = "192.168.10.160",
                port = "80",
                defaultDuplex = DuplexMode.LONG_EDGE,
                defaultTray = PaperTray.TRAY_1,
                defaultQuality = PrintQuality.NORMAL_600,
                defaultDensity = TonerDensity.MEDIUM,
                printerInfo = PrinterIppInfo(
                    makeAndModel = "Brother HL-6180DW series",
                    state = PrinterState.IDLE,
                    tonerLevel = 72,
                    tonerName = "Black Toner Cartridge",
                    acceptingJobs = true,
                    queuedJobs = 0,
                    speedPpm = 40
                ),
                connectionTestState = ConnectionTestState.SUCCESS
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

@Preview(name = "Light Online", showBackground = true, backgroundColor = 0xFFF2F1EC)
@Composable
private fun SettingsScreenLightPreview() {
    BrotherTheme(darkTheme = false) {
        SettingsScreen(
            uiState = SettingsUiState(
                ipAddress = "192.168.10.160",
                port = "80",
                defaultDuplex = DuplexMode.LONG_EDGE,
                defaultTray = PaperTray.TRAY_1,
                defaultQuality = PrintQuality.NORMAL_600,
                defaultDensity = TonerDensity.MEDIUM,
                printerInfo = PrinterIppInfo(
                    makeAndModel = "Brother HL-6180DW series",
                    state = PrinterState.IDLE,
                    tonerLevel = 72,
                    tonerName = "Black Toner Cartridge",
                    acceptingJobs = true,
                    queuedJobs = 0,
                    speedPpm = 40
                ),
                connectionTestState = ConnectionTestState.SUCCESS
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

@Preview(showBackground = true, backgroundColor = 0xFF14171B)
@Composable
private fun SettingsScreenEmptyPreview() {
    BrotherTheme {
        SettingsScreen(
            uiState = SettingsUiState(
                ipAddress = "",
                port = "80",
                hasScanned = true,
                scanResults = listOf(DiscoveredPrinter("192.168.10.160", 80))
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
