package dev.mariolange.brotherhl6180dw

import android.os.ParcelFileDescriptor
import android.print.PrintAttributes
import android.print.PrintJobId
import android.print.PrinterCapabilitiesInfo
import android.print.PrinterId
import android.print.PrinterInfo
import android.printservice.PrintJob
import android.printservice.PrintService
import android.printservice.PrinterDiscoverySession
import android.util.Log
import dev.mariolange.brotherhl6180dw.data.DuplexMode
import dev.mariolange.brotherhl6180dw.data.PrintQuality
import dev.mariolange.brotherhl6180dw.data.PrinterSettings
import dev.mariolange.brotherhl6180dw.data.PrinterSettingsRepository
import dev.mariolange.brotherhl6180dw.ipp.IppClient
import dev.mariolange.brotherhl6180dw.ipp.IppConstants
import dev.mariolange.brotherhl6180dw.ipp.IppPrintJobAttributes
import dev.mariolange.brotherhl6180dw.network.NetworkUtils
import dev.mariolange.brotherhl6180dw.pcl.PclConverter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.FileInputStream
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/**
 * Android [PrintService] implementation for the Brother HL-6180DW monochrome laser printer.
 *
 * Bridges the Android print framework to either:
 * - **IPP/1.1** (`Port 80 / 631 / 443`) for native PDF streaming with duplex, tray,
 *   resolution, and toner-density attributes, or
 * - **RAW TCP + PCL5e** (`Port 9100`, etc.) with PackBits RLE raster compression.
 */
class Hl6180dwPrintService : PrintService() {

    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val settingsRepository by lazy { PrinterSettingsRepository(this) }
    private val activeJobs = ConcurrentHashMap<PrintJobId, Job>()

    override fun onCreatePrinterDiscoverySession(): PrinterDiscoverySession {
        return object : PrinterDiscoverySession() {
            override fun onStartPrinterDiscovery(priorityList: List<PrinterId>) {
                val settings = settingsRepository.load()
                if (!settings.isConfigured) return

                val printerId = generatePrinterId(PRINTER_LOCAL_ID)
                val printerInfo = buildPrinterInfo(printerId, settings)
                addPrinters(listOf(printerInfo))
            }

            override fun onStopPrinterDiscovery() = Unit
            override fun onValidatePrinters(printerIds: List<PrinterId>) = Unit
            override fun onStartPrinterStateTracking(printerId: PrinterId) = Unit
            override fun onStopPrinterStateTracking(printerId: PrinterId) = Unit
            override fun onDestroy() = Unit
        }
    }

    override fun onRequestCancelPrintJob(printJob: PrintJob) {
        val jobId = printJob.id
        activeJobs.remove(jobId)?.cancel()
        printJob.cancel()
    }

    override fun onPrintJobQueued(printJob: PrintJob) {
        if (!printJob.isQueued) return
        printJob.start()
        processPrintJob(printJob)
    }

    override fun onDestroy() {
        super.onDestroy()
        activeJobs.clear()
        serviceScope.cancel()
    }

    private fun buildPrinterInfo(printerId: PrinterId, settings: PrinterSettings): PrinterInfo {
        val capabilities = PrinterCapabilitiesInfo.Builder(printerId)
            .addMediaSize(PrintAttributes.MediaSize.ISO_A4, true)
            .addMediaSize(PrintAttributes.MediaSize.NA_LETTER, false)
            .addMediaSize(PrintAttributes.MediaSize.ISO_A5, false)
            .addMediaSize(PrintAttributes.MediaSize.NA_LEGAL, false)
            .addMediaSize(PrintAttributes.MediaSize.ISO_B5, false)
            .addResolution(
                PrintAttributes.Resolution(
                    PrintQuality.NORMAL_600.id,
                    getString(R.string.quality_normal),
                    PrintQuality.NORMAL_600.dpi,
                    PrintQuality.NORMAL_600.dpi
                ),
                settings.defaultQuality == PrintQuality.NORMAL_600
            )
            .addResolution(
                PrintAttributes.Resolution(
                    PrintQuality.ECO_300.id,
                    getString(R.string.quality_eco),
                    PrintQuality.ECO_300.dpi,
                    PrintQuality.ECO_300.dpi
                ),
                settings.defaultQuality == PrintQuality.ECO_300
            )
            .addResolution(
                PrintAttributes.Resolution(
                    PrintQuality.HIGH_1200.id,
                    getString(R.string.quality_high),
                    PrintQuality.HIGH_1200.dpi,
                    PrintQuality.HIGH_1200.dpi
                ),
                settings.defaultQuality == PrintQuality.HIGH_1200
            )
            .setColorModes(
                PrintAttributes.COLOR_MODE_MONOCHROME,
                PrintAttributes.COLOR_MODE_MONOCHROME
            )
            .setDuplexModes(
                PrintAttributes.DUPLEX_MODE_NONE or
                    PrintAttributes.DUPLEX_MODE_LONG_EDGE or
                    PrintAttributes.DUPLEX_MODE_SHORT_EDGE,
                settings.defaultDuplex.androidMode
            )
            .build()

        return PrinterInfo.Builder(
            printerId,
            getString(R.string.printer_name),
            PrinterInfo.STATUS_IDLE
        )
            .setDescription(getString(R.string.printer_description))
            .setCapabilities(capabilities)
            .build()
    }

    /**
     * Extracts all [PrintJob] metadata synchronously on the Main Thread (as required by
     * Android's `PrintService` API), then dispatches network streaming to [Dispatchers.IO].
     */
    private fun processPrintJob(printJob: PrintJob) {
        val settings = settingsRepository.load()
        if (!settings.isConfigured) {
            printJob.fail(getString(R.string.error_ip_not_configured))
            return
        }

        val pfd = printJob.document.data ?: run {
            printJob.fail(getString(R.string.error_no_print_data))
            return
        }

        val printJobId = printJob.id
        val printJobInfo = printJob.info
        val jobName = printJobInfo.label.takeIf { it.isNotBlank() } ?: DEFAULT_JOB_NAME
        val ippAttributes = buildIppAttributes(printJobInfo.copies, printJobInfo.attributes, settings)

        Log.d(TAG, "Dispatching print job '$jobName' to ${settings.sanitizedHost}:${settings.port}")

        val job = serviceScope.launch {
            try {
                if (PrinterSettings.isIppPort(settings.port)) {
                    sendViaIppWithFallback(settings, jobName, ippAttributes, pfd)
                } else {
                    sendViaRawPcl(settings, pfd)
                }
                withContext(Dispatchers.Main) {
                    if (!printJob.isCancelled) {
                        printJob.complete()
                    }
                }
            } catch (_: CancellationException) {
                Log.i(TAG, "Print job '$jobName' cancelled by user")
            } catch (e: Exception) {
                Log.e(TAG, "Print job '$jobName' failed", e)
                withContext(Dispatchers.Main) {
                    if (!printJob.isCancelled) {
                        printJob.fail(e.message ?: getString(R.string.error_unknown))
                    }
                }
            } finally {
                activeJobs.remove(printJobId)
                runCatching { pfd.close() }
            }
        }

        activeJobs[printJobId] = job
    }

    private fun buildIppAttributes(
        copies: Int,
        attributes: PrintAttributes?,
        settings: PrinterSettings
    ): IppPrintJobAttributes {
        val duplex = if (attributes != null) {
            DuplexMode.fromAndroidMode(attributes.duplexMode, settings.defaultDuplex)
        } else {
            settings.defaultDuplex
        }

        val quality = attributes?.resolution?.id
            ?.let { id -> PrintQuality.entries.firstOrNull { it.id == id } }
            ?: settings.defaultQuality

        return IppPrintJobAttributes(
            copies = copies,
            duplex = duplex,
            mediaPwgName = mapMediaSizeToPwg(attributes?.mediaSize),
            tray = settings.defaultTray,
            quality = quality,
            density = settings.defaultDensity
        )
    }

    @Throws(IOException::class)
    private fun sendViaIppWithFallback(
        settings: PrinterSettings,
        jobName: String,
        attributes: IppPrintJobAttributes,
        pfd: ParcelFileDescriptor
    ) {
        try {
            streamPdfViaIpp(settings.sanitizedHost, settings.port, jobName, attributes, pfd)
        } catch (primaryError: Exception) {
            if (settings.port != PrinterSettings.DEFAULT_PORT) {
                Log.w(TAG, "IPP on port ${settings.port} failed, retrying on port 80", primaryError)
                // Rewind the file descriptor if seekable before retrying on the fallback port.
                runCatching { FileInputStream(pfd.fileDescriptor).channel.position(0) }
                streamPdfViaIpp(
                    settings.sanitizedHost,
                    PrinterSettings.DEFAULT_PORT,
                    jobName,
                    attributes,
                    pfd
                )
            } else {
                throw primaryError
            }
        }
    }

    @Throws(IOException::class)
    private fun streamPdfViaIpp(
        host: String,
        port: Int,
        jobName: String,
        attributes: IppPrintJobAttributes,
        pfd: ParcelFileDescriptor
    ) {
        IppClient.sendPrintJob(
            context = this,
            host = host,
            port = port,
            jobName = jobName,
            attributes = attributes
        ) { outputStream ->
            // Do not close the underlying FileDescriptor here; processPrintJob's finally block owns pfd.
            val inputStream = FileInputStream(pfd.fileDescriptor)
            val buffer = ByteArray(STREAM_BUFFER_SIZE)
            while (true) {
                val bytesRead = inputStream.read(buffer)
                if (bytesRead == -1) break
                outputStream.write(buffer, 0, bytesRead)
            }
        }
    }

    @Throws(IOException::class)
    private fun sendViaRawPcl(settings: PrinterSettings, pfd: ParcelFileDescriptor) {
        val wifiNetwork = NetworkUtils.getWifiNetwork(this)
        Log.d(
            TAG,
            "Sending job via RAW PCL to ${settings.sanitizedHost}:${settings.port} (WiFi bound: ${wifiNetwork != null})"
        )

        NetworkUtils.openSocket(
            network = wifiNetwork,
            host = settings.sanitizedHost,
            port = settings.port,
            timeoutMs = RAW_CONNECT_TIMEOUT_MS
        ).use { socket ->
            socket.getOutputStream().use { outputStream ->
                PclConverter.convertPdfToPcl(pfd, outputStream)
                outputStream.flush()
            }
        }
    }

    private fun mapMediaSizeToPwg(mediaSize: PrintAttributes.MediaSize?): String = when (mediaSize) {
        PrintAttributes.MediaSize.NA_LETTER -> "na_letter_8.5x11in"
        PrintAttributes.MediaSize.ISO_A5 -> "iso_a5_148x210mm"
        PrintAttributes.MediaSize.NA_LEGAL -> "na_legal_8.5x14in"
        PrintAttributes.MediaSize.ISO_B5 -> "iso_b5_176x250mm"
        else -> IppConstants.DEFAULT_MEDIA_A4
    }

    companion object {
        private const val TAG = "Hl6180dwPrintService"
        private const val PRINTER_LOCAL_ID = "hl6180dw_printer"
        private const val DEFAULT_JOB_NAME = "Brother Print Job"
        private const val STREAM_BUFFER_SIZE = 16_384
        private const val RAW_CONNECT_TIMEOUT_MS = 10_000
    }
}
