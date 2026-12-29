package dev.mariolange.brotherhl6180dw.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

/**
 * Single source of truth for reading and persisting [PrinterSettings] in [SharedPreferences].
 */
class PrinterSettingsRepository(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** Loads the current [PrinterSettings] snapshot from persistent storage. */
    fun load(): PrinterSettings = PrinterSettings(
        ipAddress = prefs.getString(KEY_IP_ADDRESS, "") ?: "",
        port = prefs.getInt(KEY_PORT, PrinterSettings.DEFAULT_PORT),
        defaultDuplex = DuplexMode.fromIppValue(prefs.getString(KEY_DEFAULT_DUPLEX, null)),
        defaultTray = PaperTray.fromIppValue(prefs.getString(KEY_DEFAULT_TRAY, null)),
        defaultQuality = PrintQuality.fromId(prefs.getString(KEY_DEFAULT_QUALITY, null)),
        defaultDensity = TonerDensity.fromPrefValue(prefs.getString(KEY_DEFAULT_DENSITY, null))
    )

    /** Persists [settings] asynchronously to [SharedPreferences]. */
    fun save(settings: PrinterSettings) {
        prefs.edit {
            putString(KEY_IP_ADDRESS, settings.sanitizedHost)
            putInt(KEY_PORT, settings.port)
            putString(KEY_DEFAULT_DUPLEX, settings.defaultDuplex.ippValue)
            putString(KEY_DEFAULT_TRAY, settings.defaultTray.ippValue)
            putString(KEY_DEFAULT_QUALITY, settings.defaultQuality.id)
            putString(KEY_DEFAULT_DENSITY, settings.defaultDensity.prefValue)
        }
    }

    companion object {
        const val PREFS_NAME = "printer_settings"

        private const val KEY_IP_ADDRESS = "ip_address"
        private const val KEY_PORT = "port"
        private const val KEY_DEFAULT_DUPLEX = "default_duplex"
        private const val KEY_DEFAULT_TRAY = "default_tray"
        private const val KEY_DEFAULT_QUALITY = "default_quality"
        private const val KEY_DEFAULT_DENSITY = "default_density"
    }
}
