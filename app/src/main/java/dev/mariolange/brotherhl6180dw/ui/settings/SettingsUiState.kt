package dev.mariolange.brotherhl6180dw.ui.settings

import dev.mariolange.brotherhl6180dw.data.DuplexMode
import dev.mariolange.brotherhl6180dw.data.PaperTray
import dev.mariolange.brotherhl6180dw.data.PrintQuality
import dev.mariolange.brotherhl6180dw.data.PrinterSettings
import dev.mariolange.brotherhl6180dw.data.TonerDensity
import dev.mariolange.brotherhl6180dw.ipp.PrinterIppInfo
import dev.mariolange.brotherhl6180dw.network.DiscoveredPrinter

/** Represents the outcome of the manual connection test action. */
enum class ConnectionTestState {
    IDLE,
    TESTING,
    SUCCESS,
    FAILED
}

/**
 * Immutable UI state rendered by [SettingsScreen].
 */
data class SettingsUiState(
    val ipAddress: String = "",
    val port: String = PrinterSettings.DEFAULT_PORT.toString(),
    val defaultDuplex: DuplexMode = DuplexMode.ONE_SIDED,
    val defaultTray: PaperTray = PaperTray.AUTO,
    val defaultQuality: PrintQuality = PrintQuality.NORMAL_600,
    val defaultDensity: TonerDensity = TonerDensity.MEDIUM,
    val printerInfo: PrinterIppInfo? = null,
    val isFetchingInfo: Boolean = false,
    val connectionTestState: ConnectionTestState = ConnectionTestState.IDLE,
    val isScanning: Boolean = false,
    val hasScanned: Boolean = false,
    val scanResults: List<DiscoveredPrinter> = emptyList(),
    val isPrintingTestPage: Boolean = false
) {
    /** Converts the editable UI form fields into a normalized [PrinterSettings] snapshot. */
    fun toPrinterSettings(): PrinterSettings = PrinterSettings(
        ipAddress = PrinterSettings.sanitizeHost(ipAddress),
        port = PrinterSettings.parsePort(port),
        defaultDuplex = defaultDuplex,
        defaultTray = defaultTray,
        defaultQuality = defaultQuality,
        defaultDensity = defaultDensity
    )
}

/**
 * One-shot side effects emitted by [SettingsViewModel] for transient UI feedback (e.g. Toasts).
 */
sealed interface SettingsEvent {
    data object SettingsSaved : SettingsEvent
    data object MissingIpAddress : SettingsEvent
    data class TestPrintSuccess(val httpStatusCode: Int) : SettingsEvent
    data class TestPrintFailure(val errorMessage: String) : SettingsEvent
}
