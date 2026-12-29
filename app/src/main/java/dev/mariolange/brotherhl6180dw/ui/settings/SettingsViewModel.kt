package dev.mariolange.brotherhl6180dw.ui.settings

import android.app.Application
import android.os.Build
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.mariolange.brotherhl6180dw.R
import dev.mariolange.brotherhl6180dw.data.DuplexMode
import dev.mariolange.brotherhl6180dw.data.PaperTray
import dev.mariolange.brotherhl6180dw.data.PrintQuality
import dev.mariolange.brotherhl6180dw.data.PrinterSettings
import dev.mariolange.brotherhl6180dw.data.PrinterSettingsRepository
import dev.mariolange.brotherhl6180dw.data.TonerDensity
import dev.mariolange.brotherhl6180dw.ipp.IppClient
import dev.mariolange.brotherhl6180dw.network.DiscoveredPrinter
import dev.mariolange.brotherhl6180dw.network.NetworkUtils
import dev.mariolange.brotherhl6180dw.network.SubnetScanner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * State holder for the printer configuration and diagnostics screen.
 *
 * Keeps network I/O, subnet discovery, and persistence out of Compose UI components and
 * avoids redundant requests during text editing.
 */
class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = PrinterSettingsRepository(application)

    private val _uiState = MutableStateFlow(loadInitialState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<SettingsEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<SettingsEvent> = _events.asSharedFlow()

    private var refreshJob: Job? = null
    private var scanJob: Job? = null

    init {
        if (_uiState.value.ipAddress.isNotBlank()) {
            refreshPrinterInfo()
        }
    }

    fun onIpAddressChanged(value: String) {
        _uiState.update {
            it.copy(ipAddress = value, connectionTestState = ConnectionTestState.IDLE)
        }
    }

    fun onPortChanged(value: String) {
        val digitsOnly = value.filter { it.isDigit() }.take(5)
        _uiState.update {
            it.copy(port = digitsOnly, connectionTestState = ConnectionTestState.IDLE)
        }
    }

    fun onDuplexChanged(mode: DuplexMode) {
        _uiState.update { it.copy(defaultDuplex = mode) }
    }

    fun onTrayChanged(tray: PaperTray) {
        _uiState.update { it.copy(defaultTray = tray) }
    }

    fun onQualityChanged(quality: PrintQuality) {
        _uiState.update { it.copy(defaultQuality = quality) }
    }

    fun onDensityChanged(density: TonerDensity) {
        _uiState.update { it.copy(defaultDensity = density) }
    }

    /** Persists the current settings and refreshes live printer status. */
    fun saveSettings() {
        val settings = _uiState.value.toPrinterSettings()
        repository.save(settings)
        _uiState.update {
            it.copy(
                ipAddress = settings.sanitizedHost,
                port = settings.port.toString()
            )
        }
        _events.tryEmit(SettingsEvent.SettingsSaved)
        if (settings.isConfigured) {
            refreshPrinterInfo()
        }
    }

    /** Fetches live IPP attributes from the currently entered printer host/port. */
    fun refreshPrinterInfo() {
        val state = _uiState.value
        val host = PrinterSettings.sanitizeHost(state.ipAddress)
        if (host.isBlank()) {
            _uiState.update { it.copy(printerInfo = null, isFetchingInfo = false) }
            return
        }

        val port = PrinterSettings.parsePort(state.port)
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            _uiState.update { it.copy(isFetchingInfo = true) }
            val info = IppClient.getPrinterAttributes(getApplication(), host, port)
            _uiState.update { it.copy(printerInfo = info, isFetchingInfo = false) }
        }
    }

    /**
     * Verifies reachability of the configured printer in a single pass.
     *
     * For IPP ports (80, 631, 443), performs `Get-Printer-Attributes` (updating the live
     * status card simultaneously). For RAW/LPD ports, verifies TCP connectivity.
     */
    fun testConnection() {
        val state = _uiState.value
        val host = PrinterSettings.sanitizeHost(state.ipAddress)
        if (host.isBlank()) {
            _events.tryEmit(SettingsEvent.MissingIpAddress)
            return
        }

        val port = PrinterSettings.parsePort(state.port)
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            val app = getApplication<Application>()
            val wifiNetwork = NetworkUtils.getWifiNetwork(app)
            val localIp = NetworkUtils.getLocalIpv4Address(app)
            Log.d(
                TAG,
                "Testing connection to $host:$port (Device=${Build.MODEL}, LocalIP=$localIp, WiFi=${wifiNetwork != null})"
            )

            _uiState.update {
                it.copy(
                    connectionTestState = ConnectionTestState.TESTING,
                    isFetchingInfo = true
                )
            }

            if (PrinterSettings.isIppPort(port)) {
                val info = IppClient.getPrinterAttributes(app, host, port)
                val succeeded = info != null && info.isValid
                _uiState.update {
                    it.copy(
                        printerInfo = info ?: it.printerInfo,
                        isFetchingInfo = false,
                        connectionTestState = if (succeeded) {
                            ConnectionTestState.SUCCESS
                        } else {
                            ConnectionTestState.FAILED
                        }
                    )
                }
            } else {
                val tcpReachable = withContext(Dispatchers.IO) {
                    NetworkUtils.isPortOpen(wifiNetwork, host, port, TCP_TEST_TIMEOUT_MS)
                }
                _uiState.update {
                    it.copy(
                        isFetchingInfo = false,
                        connectionTestState = if (tcpReachable) {
                            ConnectionTestState.SUCCESS
                        } else {
                            ConnectionTestState.FAILED
                        }
                    )
                }
            }
        }
    }

    /** Sends a plain-text diagnostic test page via IPP. */
    fun printTestPage() {
        val state = _uiState.value
        val host = PrinterSettings.sanitizeHost(state.ipAddress)
        if (host.isBlank()) {
            _events.tryEmit(SettingsEvent.MissingIpAddress)
            return
        }

        val port = PrinterSettings.parsePort(state.port)
        val app = getApplication<Application>()

        viewModelScope.launch {
            _uiState.update { it.copy(isPrintingTestPage = true) }
            val result = IppClient.sendTestPage(
                context = app,
                host = host,
                port = port,
                jobName = app.getString(R.string.print_test_page),
                textPayload = app.getString(R.string.test_page_text)
            )
            _uiState.update { it.copy(isPrintingTestPage = false) }

            result.fold(
                onSuccess = { code -> _events.tryEmit(SettingsEvent.TestPrintSuccess(code)) },
                onFailure = { error ->
                    _events.tryEmit(
                        SettingsEvent.TestPrintFailure(
                            error.message ?: app.getString(R.string.error_unknown)
                        )
                    )
                }
            )
        }
    }

    /** Scans the local Wi-Fi `/24` subnet for responsive printers. */
    fun scanSubnet() {
        if (_uiState.value.isScanning) return

        val preferredPort = PrinterSettings.parsePort(_uiState.value.port)
        scanJob?.cancel()
        scanJob = viewModelScope.launch {
            _uiState.update { it.copy(isScanning = true) }
            val results = SubnetScanner.scanSubnet(getApplication(), preferredPort)
            _uiState.update {
                it.copy(
                    isScanning = false,
                    hasScanned = true,
                    scanResults = results
                )
            }
        }
    }

    /** Applies a printer chosen from the subnet scan list and refreshes its live status. */
    fun onDiscoveredPrinterSelected(printer: DiscoveredPrinter) {
        _uiState.update {
            it.copy(
                ipAddress = printer.ipAddress,
                port = printer.port.toString(),
                connectionTestState = ConnectionTestState.IDLE
            )
        }
        refreshPrinterInfo()
    }

    private fun loadInitialState(): SettingsUiState {
        val saved = repository.load()
        return SettingsUiState(
            ipAddress = saved.ipAddress,
            port = saved.port.toString(),
            defaultDuplex = saved.defaultDuplex,
            defaultTray = saved.defaultTray,
            defaultQuality = saved.defaultQuality,
            defaultDensity = saved.defaultDensity
        )
    }

    companion object {
        private const val TAG = "SettingsViewModel"
        private const val TCP_TEST_TIMEOUT_MS = 5_000
    }
}
