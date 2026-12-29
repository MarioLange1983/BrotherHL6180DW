package dev.mariolange.brotherhl6180dw.data

import android.print.PrintAttributes

/**
 * Strongly typed representation of all persisted printer connection and default print settings.
 *
 * All enum values map directly to their RFC 8011 IPP wire representations and legacy
 * `SharedPreferences` values to guarantee seamless upgrades.
 */
data class PrinterSettings(
    val ipAddress: String = "",
    val port: Int = DEFAULT_PORT,
    val defaultDuplex: DuplexMode = DuplexMode.ONE_SIDED,
    val defaultTray: PaperTray = PaperTray.AUTO,
    val defaultQuality: PrintQuality = PrintQuality.NORMAL_600,
    val defaultDensity: TonerDensity = TonerDensity.MEDIUM
) {
    /** Returns the normalized hostname/IP stripped of URL scheme, path, and whitespace. */
    val sanitizedHost: String
        get() = sanitizeHost(ipAddress)

    /** `true` if a non-blank host/IP has been configured. */
    val isConfigured: Boolean
        get() = sanitizedHost.isNotBlank()

    companion object {
        const val DEFAULT_PORT: Int = 80
        const val IPP_PORT: Int = 631
        const val HTTPS_PORT: Int = 443
        const val RAW_PORT: Int = 9100
        const val LPD_PORT: Int = 515

        /**
         * Strips optional URL schemes (`http://`, `https://`, `ipp://`), trailing paths,
         * and surrounding whitespace from a user-entered printer address.
         *
         * Also strips a trailing `:port` suffix if the user pasted `host:port`.
         */
        fun sanitizeHost(raw: String): String {
            val cleaned = raw.trim()
                .removePrefix("http://")
                .removePrefix("https://")
                .removePrefix("ipp://")
                .substringBefore("/")
                .trim()
            return if (cleaned.count { it == ':' } == 1) {
                cleaned.substringBefore(":")
            } else {
                cleaned
            }
        }

        /** Parses a port string safely, falling back to [fallback] if invalid or out of range. */
        fun parsePort(raw: String, fallback: Int = DEFAULT_PORT): Int {
            val parsed = raw.trim().toIntOrNull() ?: return fallback
            return if (parsed in 1..65535) parsed else fallback
        }

        /** Returns `true` if [port] should use HTTP/HTTPS IPP transport rather than RAW PCL TCP. */
        fun isIppPort(port: Int): Boolean =
            port == DEFAULT_PORT || port == IPP_PORT || port == HTTPS_PORT
    }
}

/**
 * Supported duplex (two-sided) printing modes mapped to IPP `sides` keywords.
 */
enum class DuplexMode(
    val ippValue: String,
    val androidMode: Int
) {
    ONE_SIDED("one-sided", PrintAttributes.DUPLEX_MODE_NONE),
    LONG_EDGE("two-sided-long-edge", PrintAttributes.DUPLEX_MODE_LONG_EDGE),
    SHORT_EDGE("two-sided-short-edge", PrintAttributes.DUPLEX_MODE_SHORT_EDGE);

    companion object {
        fun fromIppValue(value: String?): DuplexMode =
            entries.firstOrNull { it.ippValue == value } ?: ONE_SIDED

        fun fromAndroidMode(mode: Int, fallback: DuplexMode): DuplexMode = when (mode) {
            PrintAttributes.DUPLEX_MODE_LONG_EDGE -> LONG_EDGE
            PrintAttributes.DUPLEX_MODE_SHORT_EDGE -> SHORT_EDGE
            PrintAttributes.DUPLEX_MODE_NONE -> ONE_SIDED
            else -> fallback
        }
    }
}

/**
 * Paper input trays supported by the Brother HL-6180DW, mapped to IPP `media-source` keywords.
 */
enum class PaperTray(val ippValue: String) {
    AUTO("auto"),
    TRAY_1("tray-1"),
    TRAY_2("tray-2"),
    MANUAL("by-pass-tray");

    companion object {
        fun fromIppValue(value: String?): PaperTray =
            entries.firstOrNull { it.ippValue == value } ?: AUTO
    }
}

/**
 * Print resolution and IPP `print-quality` presets supported by the Brother HL-6180DW.
 *
 * @property id Stable identifier used in both Android `PrintAttributes.Resolution` and preferences.
 * @property dpi Horizontal and vertical dots-per-inch.
 * @property ippQualityEnum RFC 8011 `print-quality` enum value (3=draft, 4=normal, 5=high).
 */
enum class PrintQuality(
    val id: String,
    val dpi: Int,
    val ippQualityEnum: Int
) {
    ECO_300("300dpi", 300, 3),
    NORMAL_600("600dpi", 600, 4),
    HIGH_1200("1200dpi", 1200, 5);

    companion object {
        fun fromId(id: String?): PrintQuality =
            entries.firstOrNull { it.id == id } ?: NORMAL_600
    }
}

/**
 * Toner darkness / density presets mapped to IPP `print-darkness` and `toner-save-mode`.
 *
 * @property prefValue Stored preference value.
 * @property darknessPercent IPP `print-darkness` integer value (1..100).
 * @property tonerSaveMode IPP `toner-save-mode` keyword (`"on"` or `"off"`).
 */
enum class TonerDensity(
    val prefValue: String,
    val darknessPercent: Int,
    val tonerSaveMode: String
) {
    LIGHT("light", 30, "on"),
    MEDIUM("medium", 50, "off"),
    DARK("dark", 80, "off");

    companion object {
        fun fromPrefValue(value: String?): TonerDensity =
            entries.firstOrNull { it.prefValue == value } ?: MEDIUM
    }
}
