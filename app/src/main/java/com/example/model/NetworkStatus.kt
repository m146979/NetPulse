package com.example.model

import androidx.compose.ui.graphics.Color

enum class ConnectionType(val displayName: String) {
    WIFI("Wi-Fi"),
    CELLULAR("Mobile Data"),
    ETHERNET("Ethernet"),
    VPN("VPN"),
    OTHER("Other"),
    OFFLINE("Offline")
}

enum class QualityLevel(
    val label: String,
    val description: String,
    val colorHex: Long
) {
    EXCELLENT("Excellent", "Ideal for 4K streaming, online gaming & heavy downloads", 0xFF00E676),
    GOOD("Good", "Smooth HD streaming, video calls & fast browsing", 0xFF00E5FF),
    FAIR("Fair", "Standard browsing & audio streaming; occasional buffering", 0xFFFFD600),
    POOR("Poor", "High latency, slow load times, potential disconnects", 0xFFFF5252),
    OFFLINE("Offline", "No internet connection detected", 0xFF9E9E9E);

    fun toComposeColor(): Color = Color(colorHex)
}

data class NetworkStatus(
    val isConnected: Boolean = false,
    val connectionType: ConnectionType = ConnectionType.OFFLINE,
    val networkName: String = "Disconnected",
    val ipAddress: String = "0.0.0.0",
    val ipv6Address: String? = null,
    val gateway: String? = null,
    val dnsServers: List<String> = emptyList(),
    val linkDownstreamBandwidthKbps: Int = 0,
    val linkUpstreamBandwidthKbps: Int = 0,
    val signalStrengthDbm: Int? = null,
    val signalLevel: Int = 0, // 0 to 4
    val frequencyMhz: Int? = null,
    val isMetered: Boolean = false,
    val isVpn: Boolean = false,
    val interfaceName: String = "none"
)

data class QualityMetrics(
    val pingMs: Double = 0.0,
    val jitterMs: Double = 0.0,
    val downloadMbps: Double = 0.0,
    val uploadMbps: Double = 0.0,
    val packetLossPercent: Double = 0.0,
    val qualityLevel: QualityLevel = QualityLevel.OFFLINE,
    val timestamp: Long = System.currentTimeMillis()
)

data class PingResult(
    val host: String,
    val ipAddress: String?,
    val latencyMs: Long?,
    val isSuccess: Boolean,
    val message: String
)

data class DnsLookupResult(
    val domain: String,
    val addresses: List<String>,
    val lookupTimeMs: Long,
    val isSuccess: Boolean
)
