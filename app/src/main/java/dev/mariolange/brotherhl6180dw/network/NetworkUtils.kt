package dev.mariolange.brotherhl6180dw.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import java.io.IOException
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.Socket
import java.net.URL

/**
 * Low-level networking helpers that bind local printer traffic explicitly to the active
 * Wi-Fi [Network] (bypassing cellular routing and system HTTP proxies).
 */
object NetworkUtils {

    /**
     * Returns an active Wi-Fi [Network] if connected, or `null` otherwise.
     *
     * Checks [ConnectivityManager.getActiveNetwork] first, then falls back to inspecting all
     * connected networks so LAN-only Wi-Fi networks (without internet capability) are still found
     * when mobile data is active.
     */
    fun getWifiNetwork(context: Context): Network? {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

        cm.activeNetwork?.let { active ->
            if (isWifiNetwork(cm, active)) return active
        }

        @Suppress("DEPRECATION")
        return cm.allNetworks.firstOrNull { isWifiNetwork(cm, it) }
    }

    /**
     * Returns the device's local IPv4 address on the Wi-Fi network (or active network),
     * or `null` if unavailable.
     */
    fun getLocalIpv4Address(context: Context): String? {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = getWifiNetwork(context) ?: cm.activeNetwork ?: return null
        val linkProperties = cm.getLinkProperties(network) ?: return null

        return linkProperties.linkAddresses
            .asSequence()
            .map { it.address }
            .filterIsInstance<Inet4Address>()
            .firstOrNull { !it.isLoopbackAddress }
            ?.hostAddress
    }

    /**
     * Opens an [HttpURLConnection] bound to [network] (when non-null) with [Proxy.NO_PROXY]
     * and the given timeouts.
     */
    @Throws(IOException::class)
    fun openHttpConnection(
        network: Network?,
        urlString: String,
        connectTimeoutMs: Int,
        readTimeoutMs: Int
    ): HttpURLConnection {
        val url = URL(urlString)
        val connection = if (network != null) {
            network.openConnection(url, Proxy.NO_PROXY) as HttpURLConnection
        } else {
            url.openConnection(Proxy.NO_PROXY) as HttpURLConnection
        }
        connection.connectTimeout = connectTimeoutMs
        connection.readTimeout = readTimeoutMs
        return connection
    }

    /**
     * Creates and connects a TCP [Socket] bound to [network] (when non-null) with [Proxy.NO_PROXY].
     * Caller is responsible for closing the returned socket.
     */
    @Throws(IOException::class)
    fun openSocket(
        network: Network?,
        host: String,
        port: Int,
        timeoutMs: Int
    ): Socket {
        val socket = Socket(Proxy.NO_PROXY)
        try {
            network?.bindSocket(socket)
            socket.connect(InetSocketAddress(host, port), timeoutMs)
            return socket
        } catch (e: IOException) {
            runCatching { socket.close() }
            throw e
        }
    }

    /**
     * Tests whether TCP [host]:[port] accepts connections within [timeoutMs].
     */
    fun isPortOpen(
        network: Network?,
        host: String,
        port: Int,
        timeoutMs: Int
    ): Boolean {
        return try {
            openSocket(network, host, port, timeoutMs).use { true }
        } catch (_: Exception) {
            false
        }
    }

    private fun isWifiNetwork(cm: ConnectivityManager, network: Network): Boolean {
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }
}
