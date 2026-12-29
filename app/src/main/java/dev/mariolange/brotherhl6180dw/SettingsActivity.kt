package dev.mariolange.brotherhl6180dw

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.mariolange.brotherhl6180dw.data.PrinterSettings
import dev.mariolange.brotherhl6180dw.ui.settings.SettingsEvent
import dev.mariolange.brotherhl6180dw.ui.settings.SettingsScreen
import dev.mariolange.brotherhl6180dw.ui.settings.SettingsViewModel
import dev.mariolange.brotherhl6180dw.ui.theme.BrotherTheme
import dev.mariolange.brotherhl6180dw.ui.theme.LocalBrotherColors

/**
 * Configuration and diagnostics Activity launched from Android's system Printing settings.
 *
 * Kept intentionally thin: enables dark edge-to-edge system bars, checks missing Wi-Fi
 * permissions, opens the printer web console, and bridges [SettingsViewModel] to Compose.
 */
class SettingsActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        requestMissingNetworkPermissions()

        setContent {
            val viewModel: SettingsViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsState()

            LaunchedEffect(viewModel) {
                viewModel.events.collect { event ->
                    when (event) {
                        SettingsEvent.SettingsSaved -> showToast(getString(R.string.settings_saved))
                        SettingsEvent.MissingIpAddress -> showToast(getString(R.string.error_enter_ip))
                        is SettingsEvent.TestPrintSuccess -> showToast(
                            getString(R.string.test_print_result, event.httpStatusCode)
                        )
                        is SettingsEvent.TestPrintFailure -> showToast(
                            getString(R.string.test_print_error, event.errorMessage),
                            Toast.LENGTH_LONG
                        )
                    }
                }
            }

            BrotherTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = LocalBrotherColors.current.chassis
                ) {
                    SettingsScreen(
                        uiState = uiState,
                        onIpAddressChanged = viewModel::onIpAddressChanged,
                        onPortChanged = viewModel::onPortChanged,
                        onDuplexChanged = viewModel::onDuplexChanged,
                        onTrayChanged = viewModel::onTrayChanged,
                        onQualityChanged = viewModel::onQualityChanged,
                        onDensityChanged = viewModel::onDensityChanged,
                        onSaveClick = viewModel::saveSettings,
                        onTestConnectionClick = viewModel::testConnection,
                        onRefreshStatusClick = viewModel::refreshPrinterInfo,
                        onPrintTestPageClick = viewModel::printTestPage,
                        onOpenWebInterfaceClick = { openPrinterWebInterface(uiState.ipAddress) },
                        onScanSubnetClick = viewModel::scanSubnet,
                        onDiscoveredPrinterClick = viewModel::onDiscoveredPrinterSelected
                    )
                }
            }
        }
    }

    private fun requestMissingNetworkPermissions() {
        val required = buildList {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.NEARBY_WIFI_DEVICES)
            }
        }
        val missing = required.filter { permission ->
            ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            requestPermissions(missing.toTypedArray(), REQUEST_CODE_PERMISSIONS)
        }
    }

    private fun openPrinterWebInterface(rawHost: String) {
        val host = PrinterSettings.sanitizeHost(rawHost)
        if (host.isBlank()) {
            showToast(getString(R.string.error_enter_ip))
            return
        }
        try {
            startActivity(Intent(Intent.ACTION_VIEW, "http://$host".toUri()))
        } catch (_: ActivityNotFoundException) {
            showToast(getString(R.string.connection_failed))
        }
    }

    private fun showToast(message: String, duration: Int = Toast.LENGTH_SHORT) {
        Toast.makeText(this, message, duration).show()
    }

    companion object {
        private const val REQUEST_CODE_PERMISSIONS = 100
    }
}
