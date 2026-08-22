package com.example.tools

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

data class DnsProvider(
    val name: String,
    val primaryIp: String,
    val secondaryIp: String,
    val features: String, // "Fast & Private", "Malware Blocking", "Family Safe"
    val avgLatencyMs: Double = 0.0,
    val minLatencyMs: Double = 0.0,
    val maxLatencyMs: Double = 0.0,
    val isFastest: Boolean = false,
    val status: String = "Pending"
)

class DnsBenchmark {

    private val _isBenchmarking = MutableStateFlow(false)
    val isBenchmarking: StateFlow<Boolean> = _isBenchmarking.asStateFlow()

    private val _benchmarkProgress = MutableStateFlow(0f)
    val benchmarkProgress: StateFlow<Float> = _benchmarkProgress.asStateFlow()

    private val _dnsResults = MutableStateFlow<List<DnsProvider>>(getDefaultProviders())
    val dnsResults: StateFlow<List<DnsProvider>> = _dnsResults.asStateFlow()

    fun getDefaultProviders(): List<DnsProvider> = listOf(
        DnsProvider("Cloudflare DNS", "1.1.1.1", "1.0.0.1", "Fastest & Zero-Log Privacy"),
        DnsProvider("Google Public DNS", "8.8.8.8", "8.8.4.4", "Global Reliability & Anycast"),
        DnsProvider("Quad9 DNS", "9.9.9.9", "149.112.112.112", "Built-in Malware & Phishing Defense"),
        DnsProvider("OpenDNS (Cisco)", "208.67.222.222", "208.67.220.220", "Enterprise Security & Phishing Protection"),
        DnsProvider("AdGuard DNS", "94.140.14.14", "94.140.15.15", "Ad & Tracker Blocking"),
        DnsProvider("CleanBrowsing", "185.228.168.9", "185.228.169.9", "Family & Adult Content Filtering")
    )

    suspend fun runBenchmark(): List<DnsProvider> = withContext(Dispatchers.IO) {
        _isBenchmarking.value = true
        _benchmarkProgress.value = 0f

        val providers = getDefaultProviders()
        val results = mutableListOf<DnsProvider>()

        val total = providers.size
        for ((index, provider) in providers.withIndex()) {
            val latencySamples = mutableListOf<Double>()
            // Test 4 passes for each provider
            for (pass in 1..4) {
                val latency = measureDnsLatency(provider.primaryIp)
                if (latency > 0) {
                    latencySamples.add(latency)
                }
            }

            val testedProvider = if (latencySamples.isNotEmpty()) {
                val avg = (latencySamples.average() * 10).toInt() / 10.0
                val min = (latencySamples.minOrNull() ?: avg * 10).toInt() / 10.0
                val max = (latencySamples.maxOrNull() ?: avg * 10).toInt() / 10.0
                provider.copy(
                    avgLatencyMs = avg,
                    minLatencyMs = min,
                    maxLatencyMs = max,
                    status = "Completed"
                )
            } else {
                provider.copy(
                    avgLatencyMs = 999.0,
                    status = "Unreachable"
                )
            }
            results.add(testedProvider)
            _benchmarkProgress.value = (index + 1).toFloat() / total
            _dnsResults.value = results.sortedBy { if (it.avgLatencyMs == 0.0) 999.0 else it.avgLatencyMs }.toList()
        }

        // Mark the fastest
        val sorted = results.sortedBy { if (it.avgLatencyMs == 0.0) 999.0 else it.avgLatencyMs }
        val finalResults = sorted.mapIndexed { idx, p ->
            p.copy(isFastest = (idx == 0 && p.avgLatencyMs < 500))
        }

        _dnsResults.value = finalResults
        _isBenchmarking.value = false
        _benchmarkProgress.value = 1f
        finalResults
    }

    /**
     * Performs a REAL DNS query (UDP, type A, "one.one.one.one") against the resolver
     * instead of a plain TCP connect to port 53, so the reported "DNS latency" is honest.
     */
    private fun measureDnsLatency(dnsIp: String): Double {
        val start = System.nanoTime()
        return try {
            DatagramSocket().use { socket ->
                socket.soTimeout = 2000
                val id = (System.nanoTime() and 0xFFFF).toInt()
                val query = buildDnsQuery("one.one.one.one", id)
                socket.send(DatagramPacket(query, query.size, InetAddress.getByName(dnsIp), 53))

                val buf = ByteArray(512)
                val response = DatagramPacket(buf, buf.size)
                socket.receive(response)

                if (response.length > 12) {
                    val responseId = ((buf[0].toInt() and 0xFF) shl 8) or (buf[1].toInt() and 0xFF)
                    val rcode = buf[3].toInt() and 0x0F
                    // Valid DNS response: matching transaction id and a known RCODE
                    // (0 = NOERROR, 3 = NXDOMAIN — both prove the resolver answered).
                    if (responseId == id && rcode in 0..3) {
                        (System.nanoTime() - start) / 1_000_000.0
                    } else -1.0
                } else -1.0
            }
        } catch (e: Exception) {
            -1.0
        }
    }

    private fun buildDnsQuery(name: String, id: Int): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(id shr 8)
        out.write(id and 0xFF)
        out.write(0x01) // flags high: RD=1
        out.write(0x00) // flags low
        out.write(0x00)
        out.write(0x01) // QDCOUNT = 1
        out.write(0x00)
        out.write(0x00)
        out.write(0x00)
        out.write(0x00)
        out.write(0x00)
        out.write(0x00)
        out.write(0x00)
        out.write(0x00)
        for (label in name.split(".")) {
            out.write(label.length)
            out.write(label.toByteArray(Charsets.US_ASCII))
        }
        out.write(0x00) // root label
        out.write(0x00)
        out.write(0x01) // QTYPE = A
        out.write(0x00)
        out.write(0x01) // QCLASS = IN
        return out.toByteArray()
    }
}
