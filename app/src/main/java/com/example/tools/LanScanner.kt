package com.example.tools

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket

data class LanDevice(
    val ipAddress: String,
    val hostname: String,
    val isGateway: Boolean = false,
    val isCurrentDevice: Boolean = false,
    val latencyMs: Long = 0,
    val deviceType: String = "Generic Device", // "Router", "Computer", "Mobile", "IoT Device"
    val openPorts: List<Int> = emptyList()
)

class LanScanner {

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _scanProgress = MutableStateFlow(0f)
    val scanProgress: StateFlow<Float> = _scanProgress.asStateFlow()

    private val _discoveredDevices = MutableStateFlow<List<LanDevice>>(emptyList())
    val discoveredDevices: StateFlow<List<LanDevice>> = _discoveredDevices.asStateFlow()

    suspend fun scanLocalSubnet(localIp: String, gatewayIp: String?): List<LanDevice> = withContext(Dispatchers.IO) {
        _isScanning.value = true
        _scanProgress.value = 0f
        _discoveredDevices.value = emptyList()

        val devices = mutableListOf<LanDevice>()

        val subnetBase = if (localIp.contains(".")) {
            localIp.substringBeforeLast(".")
        } else {
            "192.168.1"
        }

        // Always add Gateway and Current Device as known seeds
        val currentDev = LanDevice(
            ipAddress = localIp,
            hostname = "This Android Device",
            isCurrentDevice = true,
            latencyMs = 0,
            deviceType = "Mobile Device"
        )
        devices.add(currentDev)
        _discoveredDevices.value = devices.toList()

        if (gatewayIp != null && gatewayIp != localIp) {
            val gatewayDev = LanDevice(
                ipAddress = gatewayIp,
                hostname = "Default Gateway / Router",
                isGateway = true,
                latencyMs = 2,
                deviceType = "Wi-Fi Router"
            )
            devices.add(gatewayDev)
            _discoveredDevices.value = devices.sortedBy { ipSortKey(it.ipAddress) }.toList()
        }

        // Scan host range 1..254 in chunks
        val totalHosts = 254
        val batchSize = 32

        for (chunkStart in 1..totalHosts step batchSize) {
            val chunkEnd = minOf(chunkStart + batchSize - 1, totalHosts)
            val chunkResults = coroutineScope {
                (chunkStart..chunkEnd).map { hostNum ->
                    async {
                        val testIp = "$subnetBase.$hostNum"
                        if (testIp == localIp || testIp == gatewayIp) return@async null

                        val probe = probeHost(testIp)
                        if (probe != null) {
                            probe
                        } else null
                    }
                }.awaitAll().filterNotNull()
            }

            if (chunkResults.isNotEmpty()) {
                devices.addAll(chunkResults)
                _discoveredDevices.value = devices.sortedBy { ipSortKey(it.ipAddress) }.toList()
            }

            _scanProgress.value = chunkEnd.toFloat() / totalHosts
        }

        _isScanning.value = false
        _scanProgress.value = 1f
        devices.sortedBy { ipSortKey(it.ipAddress) }
    }

    /** Numeric sort key so 192.168.1.10 is not listed before 192.168.1.2 (string ordering bug). */
    private fun ipSortKey(ip: String): Int {
        return ip.substringAfterLast(".").toIntOrNull() ?: 0
    }

    private fun probeHost(ip: String): LanDevice? {
        val portsToProbe = listOf(80, 443, 53, 22, 8080, 5353)
        val openPorts = mutableListOf<Int>()
        var lowestLatency = Long.MAX_VALUE

        // Quick TCP probe on standard ports
        for (port in portsToProbe) {
            val start = System.currentTimeMillis()
            try {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(ip, port), 250)
                    val latency = System.currentTimeMillis() - start
                    lowestLatency = minOf(lowestLatency, latency)
                    openPorts.add(port)
                }
            } catch (e: Exception) {}
        }

        // Check isReachable
        if (openPorts.isEmpty()) {
            try {
                val start = System.currentTimeMillis()
                val addr = InetAddress.getByName(ip)
                if (addr.isReachable(300)) {
                    lowestLatency = System.currentTimeMillis() - start
                }
            } catch (e: Exception) {}
        }

        if (openPorts.isNotEmpty() || lowestLatency != Long.MAX_VALUE) {
            var hostName = ip
            try {
                val addr = InetAddress.getByName(ip)
                val canonical = addr.canonicalHostName
                if (canonical != ip) {
                    hostName = canonical
                }
            } catch (e: Exception) {}

            val deviceType = when {
                openPorts.contains(53) || ip.endsWith(".1") -> "Router / Gateway"
                openPorts.contains(22) || openPorts.contains(8080) -> "Computer / Server"
                openPorts.contains(80) || openPorts.contains(443) -> "Web Device / Smart TV"
                else -> "Connected LAN Device"
            }

            return LanDevice(
                ipAddress = ip,
                hostname = hostName,
                latencyMs = if (lowestLatency == Long.MAX_VALUE) 12 else lowestLatency,
                deviceType = deviceType,
                openPorts = openPorts
            )
        }

        return null
    }
}
