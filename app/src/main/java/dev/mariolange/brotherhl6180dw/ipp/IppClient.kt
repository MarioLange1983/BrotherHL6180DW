package dev.mariolange.brotherhl6180dw.ipp

import android.content.Context
import android.net.Network
import android.util.Log
import dev.mariolange.brotherhl6180dw.data.PrinterSettings
import dev.mariolange.brotherhl6180dw.network.NetworkUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.IOException
import java.io.OutputStream
import java.net.HttpURLConnection

/**
 * Unified IPP/1.1 HTTP transport client.
 *
 * Centralizes all IPP communication (`Get-Printer-Attributes`, fast discovery probes,
 * connectivity tests, and `Print-Job` streaming) with Wi-Fi network binding, connection
 * lifecycle cleanup, and automatic port-80 fallback for Brother HL-6180DW firmware.
 */
object IppClient {

    private const val TAG = "IppClient"
    private const val STATUS_TIMEOUT_MS = 4_000
    private const val PRINT_TIMEOUT_MS = 30_000
    private const val BUFFER_SIZE = 16_384

    /**
     * Queries live status and capabilities from the printer via `Get-Printer-Attributes`.
     *
     * Automatically retries on port 80 if a non-80 IPP port (e.g. 631) fails.
     */
    suspend fun getPrinterAttributes(
        context: Context,
        host: String,
        port: Int
    ): PrinterIppInfo? = withContext(Dispatchers.IO) {
        val cleanHost = PrinterSettings.sanitizeHost(host)
        if (cleanHost.isBlank()) return@withContext null

        val wifiNetwork = NetworkUtils.getWifiNetwork(context)
        fetchAttributesOnce(wifiNetwork, cleanHost, port)
            ?: if (port != PrinterSettings.DEFAULT_PORT) {
                Log.d(TAG, "Get-Printer-Attributes failed on port $port, trying port 80 fallback")
                fetchAttributesOnce(wifiNetwork, cleanHost, PrinterSettings.DEFAULT_PORT)
            } else {
                null
            }
    }

    /**
     * Performs a lightweight IPP discovery probe against [host]:[port].
     *
     * Designed for subnet scanning with a tight timeout.
     */
    fun probePrinter(
        network: Network?,
        host: String,
        port: Int,
        timeoutMs: Int
    ): Boolean {
        var connection: HttpURLConnection? = null
        return try {
            connection = openIppConnection(network, host, port, timeoutMs, chunked = false)
            connection.outputStream.use { os ->
                IppEncoder.writeMinimalProbeRequest(os)
                os.flush()
            }
            connection.responseCode in 200..299
        } catch (_: Exception) {
            false
        } finally {
            connection?.disconnect()
        }
    }

    /**
     * Sends an IPP `Print-Job` request with the given [attributes] and streams document data
     * provided by [writeDocument].
     *
     * @return The HTTP response status code (2xx on success).
     * @throws IOException If the printer rejects the job or cannot be reached.
     */
    @Throws(IOException::class)
    fun sendPrintJob(
        context: Context,
        host: String,
        port: Int,
        jobName: String,
        attributes: IppPrintJobAttributes?,
        writeDocument: (OutputStream) -> Unit
    ): Int {
        val cleanHost = PrinterSettings.sanitizeHost(host)
        val wifiNetwork = NetworkUtils.getWifiNetwork(context)
        return sendPrintJobOnce(wifiNetwork, cleanHost, port, jobName, attributes, writeDocument)
    }

    /**
     * Convenience wrapper for printing a plain-text diagnostic test page via IPP, with
     * automatic fallback from port 631 to port 80.
     */
    suspend fun sendTestPage(
        context: Context,
        host: String,
        port: Int,
        jobName: String,
        textPayload: String
    ): Result<Int> = withContext(Dispatchers.IO) {
        val cleanHost = PrinterSettings.sanitizeHost(host)
        if (cleanHost.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Empty host"))
        }

        val wifiNetwork = NetworkUtils.getWifiNetwork(context)
        val payloadBytes = textPayload.toByteArray(Charsets.UTF_8)

        runCatching {
            try {
                sendPrintJobOnce(wifiNetwork, cleanHost, port, jobName, null) { os ->
                    os.write(payloadBytes)
                }
            } catch (primaryError: Exception) {
                if (port != PrinterSettings.DEFAULT_PORT) {
                    Log.w(TAG, "Test print on port $port failed, retrying on port 80", primaryError)
                    sendPrintJobOnce(
                        wifiNetwork,
                        cleanHost,
                        PrinterSettings.DEFAULT_PORT,
                        jobName,
                        null
                    ) { os ->
                        os.write(payloadBytes)
                    }
                } else {
                    throw primaryError
                }
            }
        }
    }

    private fun fetchAttributesOnce(
        network: Network?,
        host: String,
        port: Int
    ): PrinterIppInfo? {
        var connection: HttpURLConnection? = null
        return try {
            connection = openIppConnection(network, host, port, STATUS_TIMEOUT_MS, chunked = false)
            connection.outputStream.use { os ->
                IppEncoder.writeGetPrinterAttributesRequest(os, buildPrinterUri(host))
                os.flush()
            }
            if (connection.responseCode in 200..299) {
                connection.inputStream.use { input ->
                    IppResponseParser.parsePrinterAttributes(input)
                }
            } else {
                Log.w(TAG, "IPP Get-Printer-Attributes returned HTTP ${connection.responseCode}")
                null
            }
        } catch (e: Exception) {
            Log.d(TAG, "IPP Get-Printer-Attributes failed for $host:$port: ${e.message}")
            null
        } finally {
            connection?.disconnect()
        }
    }

    private fun sendPrintJobOnce(
        network: Network?,
        host: String,
        port: Int,
        jobName: String,
        attributes: IppPrintJobAttributes?,
        writeDocument: (OutputStream) -> Unit
    ): Int {
        var connection: HttpURLConnection? = null
        try {
            connection = openIppConnection(network, host, port, PRINT_TIMEOUT_MS, chunked = true)
            Log.d(TAG, "Sending IPP Print-Job '$jobName' to ${connection.url} (WiFi bound: ${network != null})")

            BufferedOutputStream(connection.outputStream, BUFFER_SIZE).use { bos ->
                IppEncoder.writePrintJobHeader(bos, buildPrinterUri(host), jobName, attributes)
                writeDocument(bos)
                bos.flush()
            }

            val responseCode = connection.responseCode
            Log.d(TAG, "IPP Print-Job HTTP response: $responseCode")

            if (responseCode !in 200..299) {
                val errorBody = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                Log.e(TAG, "IPP Print-Job error ($responseCode): $errorBody")
                throw IOException("IPP HTTP $responseCode${if (errorBody.isNotBlank()) ": $errorBody" else ""}")
            }
            return responseCode
        } finally {
            connection?.disconnect()
        }
    }

    private fun openIppConnection(
        network: Network?,
        host: String,
        port: Int,
        timeoutMs: Int,
        chunked: Boolean
    ): HttpURLConnection {
        val protocol = if (port == PrinterSettings.HTTPS_PORT) "https" else "http"
        val url = "$protocol://$host:$port${IppConstants.IPP_PATH}"
        return NetworkUtils.openHttpConnection(network, url, timeoutMs, timeoutMs).apply {
            requestMethod = "POST"
            doOutput = true
            if (chunked) {
                setChunkedStreamingMode(0)
            }
            setRequestProperty("Content-Type", IppConstants.MIME_TYPE_IPP)
            setRequestProperty("User-Agent", IppConstants.USER_AGENT)
            setRequestProperty("Host", host)
        }
    }

    private fun buildPrinterUri(host: String): String = "ipp://$host${IppConstants.IPP_PATH}"
}
