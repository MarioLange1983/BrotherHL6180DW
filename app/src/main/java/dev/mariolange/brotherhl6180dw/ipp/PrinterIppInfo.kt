package dev.mariolange.brotherhl6180dw.ipp

/**
 * Standard RFC 8011 `printer-state` enum values.
 */
enum class PrinterState(val ippCode: Int) {
    IDLE(3),
    PROCESSING(4),
    STOPPED(5),
    UNKNOWN(0);

    companion object {
        fun fromIppCode(code: Int): PrinterState =
            entries.firstOrNull { it.ippCode == code } ?: UNKNOWN
    }
}

/**
 * Structured snapshot of printer capabilities and live status parsed from an IPP
 * `Get-Printer-Attributes` response.
 *
 * @property makeAndModel Reported hardware model (e.g. `"Brother HL-6180DW series"`).
 * @property printerName Administrative printer name from `printer-name`.
 * @property state Typed RFC 8011 printer state (localized in the UI layer).
 * @property tonerLevel Remaining toner percentage (`0..100`), or `null` if unknown/unreported.
 * @property tonerName Human-readable consumable name from `marker-names`.
 * @property acceptingJobs Whether the printer is currently accepting new jobs.
 * @property queuedJobs Number of active/pending jobs in the printer queue.
 * @property speedPpm Rated print speed in pages per minute.
 * @property supportedResolutions Advertised resolutions (e.g. `["300dpi", "600dpi", "1200dpi"]`).
 * @property supportedTrays Advertised input trays from `media-source-supported`.
 * @property supportedMediaTypes Advertised media types from `media-type-supported`.
 */
data class PrinterIppInfo(
    val makeAndModel: String = "",
    val printerName: String = "",
    val state: PrinterState = PrinterState.UNKNOWN,
    val tonerLevel: Int? = null,
    val tonerName: String = "",
    val acceptingJobs: Boolean = true,
    val queuedJobs: Int = 0,
    val speedPpm: Int = 40,
    val supportedResolutions: List<String> = emptyList(),
    val supportedTrays: List<String> = emptyList(),
    val supportedMediaTypes: List<String> = emptyList()
) {
    /** `true` if the response contained valid printer identity data. */
    val isValid: Boolean
        get() = makeAndModel.isNotBlank()
}
