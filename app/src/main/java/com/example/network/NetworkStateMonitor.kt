package com.example.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.telephony.TelephonyManager
import com.example.model.ConnectionType
import com.example.model.NetworkStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.NetworkInterface

class NetworkStateMonitor(private val context: Context) {

    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private val _networkStatus = MutableStateFlow(NetworkStatus())
    val networkStatus: StateFlow<NetworkStatus> = _networkStatus.asStateFlow()

    private var isRegistered = false

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            updateNetworkState(network)
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            updateNetworkState(network, networkCapabilities)
        }

        override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) {
            updateNetworkState(network, linkProperties = linkProperties)
        }

        override fun onLost(network: Network) {
            val activeNetwork = connectivityManager.activeNetwork
            if (activeNetwork == null) {
                _networkStatus.value = NetworkStatus(
                    isConnected = false,
                    connectionType = ConnectionType.OFFLINE,
                    networkName = "Disconnected",
                    ipAddress = "0.0.0.0"
                )
            } else {
                updateNetworkState(activeNetwork)
            }
        }
    }

    init {
        // Initial state load
        val activeNetwork = connectivityManager.activeNetwork
        if (activeNetwork != null) {
            updateNetworkState(activeNetwork)
        }
    }

    fun startMonitoring() {
        if (isRegistered) return
        try {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            connectivityManager.registerNetworkCallback(request, networkCallback)
            isRegistered = true
            connectivityManager.activeNetwork?.let { updateNetworkState(it) }
        } catch (e: Exception) {
            try {
                connectivityManager.registerDefaultNetworkCallback(networkCallback)
                isRegistered = true
            } catch (e2: Exception) {
                // Fallback
            }
        }
    }

    fun stopMonitoring() {
        if (!isRegistered) return
        try {
            connectivityManager.unregisterNetworkCallback(networkCallback)
            isRegistered = false
        } catch (e: Exception) {
            // Ignore unregister errors
        }
    }

    fun refreshState() {
        connectivityManager.activeNetwork?.let { updateNetworkState(it) }
    }

    private fun updateNetworkState(
        network: Network,
        caps: NetworkCapabilities? = null,
        linkProperties: LinkProperties? = null
    ) {
        val capabilities = caps ?: connectivityManager.getNetworkCapabilities(network)
        val properties = linkProperties ?: connectivityManager.getLinkProperties(network)

        val isConnected = capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true

        var connectionType = ConnectionType.OFFLINE
        var networkName = "Disconnected"
        var signalLevel = 0
        var signalDbm: Int? = null
        var frequencyMhz: Int? = null
        val isVpn = capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true

        if (capabilities != null) {
            when {
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> {
                    connectionType = ConnectionType.WIFI
                    val wifiDetails = extractWifiDetails()
                    networkName = wifiDetails.ssid.ifEmpty { "Wi-Fi Network" }
                    // WifiManager uses -127 as "unknown" RSSI; do not display it as real value.
                    signalDbm = if (wifiDetails.rssi > -127) wifiDetails.rssi else null
                    signalLevel = wifiDetails.signalLevel
                    frequencyMhz = if (wifiDetails.frequency > 0) wifiDetails.frequency else null
                }
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> {
                    connectionType = ConnectionType.CELLULAR
                    val carrier = extractCarrierName()
                    networkName = carrier.ifEmpty { "Cellular Data" }
                    signalLevel = 3 // Standard cellular estimate
                }
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> {
                    connectionType = ConnectionType.ETHERNET
                    networkName = "Ethernet"
                    signalLevel = 4
                }
                isVpn -> {
                    connectionType = ConnectionType.VPN
                    networkName = "VPN Active"
                    signalLevel = 4
                }
                else -> {
                    if (isConnected) {
                        connectionType = ConnectionType.OTHER
                        networkName = "Connected"
                        signalLevel = 3
                    }
                }
            }
        }

        val downstreamKbps = capabilities?.linkDownstreamBandwidthKbps ?: 0
        val upstreamKbps = capabilities?.linkUpstreamBandwidthKbps ?: 0
        val isMetered = capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) == false

        // Extract IP and DNS
        val (ipv4, ipv6) = extractIpAddresses(properties)
        val dnsList = properties?.dnsServers?.map { it.hostAddress ?: "" }?.filter { it.isNotEmpty() } ?: emptyList()
        val gateway = properties?.routes?.firstOrNull { it.isDefaultRoute }?.gateway?.hostAddress

        _networkStatus.value = NetworkStatus(
            isConnected = isConnected,
            connectionType = connectionType,
            networkName = networkName,
            ipAddress = ipv4.ifEmpty { "0.0.0.0" },
            ipv6Address = ipv6,
            gateway = gateway,
            dnsServers = dnsList,
            linkDownstreamBandwidthKbps = downstreamKbps,
            linkUpstreamBandwidthKbps = upstreamKbps,
            signalStrengthDbm = signalDbm,
            signalLevel = signalLevel,
            frequencyMhz = frequencyMhz,
            isMetered = isMetered,
            isVpn = isVpn,
            interfaceName = properties?.interfaceName ?: "wlan0"
        )
    }

    private data class WifiInfoDetails(
        val ssid: String,
        val rssi: Int,
        val signalLevel: Int,
        val frequency: Int
    )

    private fun extractWifiDetails(): WifiInfoDetails {
        return try {
            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            val connectionInfo: WifiInfo? = wifiManager?.connectionInfo
            if (connectionInfo != null) {
                var ssid = connectionInfo.ssid ?: ""
                if (ssid.startsWith("\"") && ssid.endsWith("\"") && ssid.length > 1) {
                    ssid = ssid.substring(1, ssid.length - 1)
                }
                if (ssid == "<unknown ssid>") {
                    ssid = "" // Signal that the SSID could not be read (no location permission)
                }
                val rssi = connectionInfo.rssi
                val level = if (rssi in -127..-1) WifiManager.calculateSignalLevel(rssi, 5) else 0
                val freq = connectionInfo.frequency
                WifiInfoDetails(ssid = ssid, rssi = rssi, signalLevel = level.coerceIn(0, 4), frequency = freq)
            } else {
                // No real measurement available: report empty values instead of fake -65 dBm
                WifiInfoDetails(ssid = "", rssi = -127, signalLevel = 0, frequency = 0)
            }
        } catch (e: Exception) {
            WifiInfoDetails(ssid = "", rssi = -127, signalLevel = 0, frequency = 0)
        }
    }

    private fun extractCarrierName(): String {
        return try {
            val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            val simOperator = tm?.simOperatorName
            val networkOperator = tm?.networkOperatorName
            when {
                !networkOperator.isNullOrEmpty() -> networkOperator
                !simOperator.isNullOrEmpty() -> simOperator
                else -> "Mobile Network"
            }
        } catch (e: Exception) {
            "Mobile Network"
        }
    }
        var ipv4 = ""
        var ipv6: String? = null

        if (linkProperties != null) {
            for (linkAddress in linkProperties.linkAddresses) {
                val address = linkAddress.address
                if (address is Inet4Address && !address.isLoopbackAddress) {
                    if (ipv4.isEmpty()) ipv4 = address.hostAddress ?: ""
                } else if (address is Inet6Address && !address.isLoopbackAddress) {
                    if (ipv6 == null) ipv6 = address.hostAddress
                }
            }
        }

        if (ipv4.isEmpty()) {
            try {
                val interfaces = NetworkInterface.getNetworkInterfaces()
                while (interfaces.hasMoreElements()) {
                    val intf = interfaces.nextElement()
                    val addrs = intf.inetAddresses
                    while (addrs.hasMoreElements()) {
                        val addr = addrs.nextElement()
                        if (!addr.isLoopbackAddress && addr is Inet4Address) {
                            ipv4 = addr.hostAddress ?: ""
                            break
                        }
                    }
                    if (ipv4.isNotEmpty()) break
                }
            } catch (e: Exception) {
                // Ignore
            }
        }

        return Pair(ipv4, ipv6)
    }

    companion object {
        @Volatile
        private var INSTANCE: NetworkStateMonitor? = null

        fun getInstance(context: Context): NetworkStateMonitor {
            return INSTANCE ?: synchronized(this) {
                val instance = NetworkStateMonitor(context.applicationContext)
                INSTANCE = instance
                instance
            }
        }
    }
}
