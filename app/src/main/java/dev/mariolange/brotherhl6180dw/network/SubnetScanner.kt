package dev.mariolange.brotherhl6180dw.network

import android.content.Context
import android.util.Log
import dev.mariolange.brotherhl6180dw.data.PrinterSettings
import dev.mariolange.brotherhl6180dw.ipp.IppClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/**
 * A printer endpoint discovered during local subnet scanning.
 *
 * @property ipAddress IPv4 address of the discovered host.
 * @property port First responsive printer port detected on that host.
 */
data class DiscoveredPrinter(
    val ipAddress: String,
    val port: Int
)

/**
 * Concurrency-bounded `/24` LAN scanner for discovering Brother / IPP / RAW printers.
 *
 * Uses a [Semaphore] to cap parallel socket/HTTP probes and prevent file-descriptor exhaustion
 * or Wi-Fi radio congestion on mobile devices.
 */
object SubnetScanner {

    private const val TAG = "SubnetScanner"
    private const val MAX_CONCURRENT_PROBES = 32
    private const val PROBE_TIMEOUT_MS = 350

    /**
     * Scans the local IPv4 `/24` subnet for responsive printers, prioritizing [preferredPort]
     * followed by standard IPP, RAW, and LPD printer ports.
     *
     * Skips the device's own IP address and returns matches sorted by host octet.
     */
    suspend fun scanSubnet(
        context: Context,
        preferredPort: Int = PrinterSettings.DEFAULT_PORT
    ): List<DiscoveredPrinter> = withContext(Dispatchers.IO) {
        val wifiNetwork = NetworkUtils.getWifiNetwork(context)
        val localIp = NetworkUtils.getLocalIpv4Address(context) ?: return@withContext emptyList()
        val subnetPrefix = localIp.substringBeforeLast(".")
        val localOctet = localIp.substringAfterLast(".").toIntOrNull()

        val portsToProbe = listOf(
            preferredPort,
            PrinterSettings.DEFAULT_PORT,
            PrinterSettings.IPP_PORT,
            PrinterSettings.RAW_PORT,
            PrinterSettings.LPD_PORT
        ).distinct()

        Log.d(
            TAG,
            "Scanning $subnetPrefix.1-254 on ports $portsToProbe (WiFi bound: ${wifiNetwork != null})"
        )

        val semaphore = Semaphore(MAX_CONCURRENT_PROBES)

        (1..254)
            .filter { it != localOctet }
            .map { hostOctet ->
                async {
                    semaphore.withPermit {
                        val host = "$subnetPrefix.$hostOctet"
                        val matchedPort = portsToProbe.firstOrNull { port ->
                            if (PrinterSettings.isIppPort(port)) {
                                IppClient.probePrinter(wifiNetwork, host, port, PROBE_TIMEOUT_MS)
                            } else {
                                NetworkUtils.isPortOpen(wifiNetwork, host, port, PROBE_TIMEOUT_MS)
                            }
                        }
                        matchedPort?.let { hostOctet to DiscoveredPrinter(host, it) }
                    }
                }
            }
            .awaitAll()
            .filterNotNull()
            .sortedBy { it.first }
            .map { it.second }
    }
}
