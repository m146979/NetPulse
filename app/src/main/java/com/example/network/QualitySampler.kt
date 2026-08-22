package com.example.network

import com.example.model.QualityLevel
import com.example.model.QualityMetrics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.TimeUnit
import kotlin.math.abs

class QualitySampler {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .writeTimeout(3, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .build()

    suspend fun sampleQuality(isQuickProbe: Boolean = false, customHost: String = "1.1.1.1"): QualityMetrics = withContext(Dispatchers.IO) {
        val pingSamples = mutableListOf<Double>()
        var successPings = 0
        val totalAttempts = if (isQuickProbe) 3 else 5

        // Use custom target host if specified, else top hosts
        val probeHosts = if (customHost.isNotBlank()) {
            listOf(
                Pair(customHost, 53),
                Pair(customHost, 80),
                Pair(customHost, 443)
            )
        } else {
            listOf(
                Pair("1.1.1.1", 53),
                Pair("8.8.8.8", 53),
                Pair("208.67.222.222", 53)
            )
        }

        for (i in 0 until totalAttempts) {
            val target = probeHosts[i % probeHosts.size]
            val latency = measureSocketLatency(target.first, target.second)
            if (latency != null && latency > 0) {
                pingSamples.add(latency)
                successPings++
            }
        }

        // If socket latency failed entirely, try a lightweight HTTP HEAD probe
        if (pingSamples.isEmpty()) {
            val httpLatency = measureHttpHeadLatency("https://www.google.com/generate_204")
            if (httpLatency != null) {
                pingSamples.add(httpLatency)
                successPings++
            }
        }

        if (pingSamples.isEmpty()) {
            return@withContext QualityMetrics(
                pingMs = 0.0,
                jitterMs = 0.0,
                downloadMbps = 0.0,
                uploadMbps = 0.0,
                packetLossPercent = 100.0,
                qualityLevel = QualityLevel.OFFLINE,
                timestamp = System.currentTimeMillis()
            )
        }

        val avgPing = pingSamples.average()
        val jitter = calculateJitter(pingSamples)
        val packetLoss = ((totalAttempts - successPings).toDouble() / totalAttempts.toDouble()) * 100.0

        // Quick probes are ping-only to keep data/battery usage near zero.
        // Speeds are measured separately by sampleSpeedQuick() and only occasionally
        // in the repository loop (and in full manual tests).
        val quality = evaluateQuality(avgPing, jitter, 0.0, packetLoss)

        QualityMetrics(
            pingMs = (avgPing * 10).toInt() / 10.0,
            jitterMs = (jitter * 10).toInt() / 10.0,
            downloadMbps = 0.0,
            uploadMbps = 0.0,
            packetLossPercent = packetLoss,
            qualityLevel = quality,
            timestamp = System.currentTimeMillis()
        )
    }

    /**
     * Real, tiny speed measurement (64 KB download) used occasionally by the
     * periodic sampler. Returns (downloadMbps, 0.0) and 0.0 on failure.
     */
    suspend fun sampleSpeedQuick(): Pair<Double, Double> = withContext(Dispatchers.IO) {
        val download = sampleDownloadSpeed(65536)
        download to 0.0
    }

    fun calculateQuality(ping: Double, jitter: Double, download: Double, packetLoss: Double): QualityLevel {
        return evaluateQuality(ping, jitter, download, packetLoss)
    }

    private fun measureSocketLatency(host: String, port: Int): Double? {
        val socket = Socket()
        val start = System.nanoTime()
        return try {
            socket.connect(InetSocketAddress(host, port), 2000)
            val elapsedMs = (System.nanoTime() - start) / 1_000_000.0
            socket.close()
            elapsedMs
        } catch (e: Exception) {
            try { socket.close() } catch (ignored: Exception) {}
            null
        }
    }

    private fun measureHttpHeadLatency(url: String): Double? {
        val start = System.nanoTime()
        return try {
            val request = Request.Builder()
                .url(url)
                .head()
                .build()
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful || response.code == 204) {
                    (System.nanoTime() - start) / 1_000_000.0
                } else null
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun calculateJitter(samples: List<Double>): Double {
        if (samples.size < 2) return 1.0
        var totalDiff = 0.0
        for (i in 0 until samples.size - 1) {
            totalDiff += abs(samples[i] - samples[i + 1])
        }
        return totalDiff / (samples.size - 1)
    }

    private fun sampleDownloadSpeed(bytes: Int): Double {
        val testUrl = "https://speed.cloudflare.com/__down?bytes=$bytes"
        return try {
            val request = Request.Builder()
                .url(testUrl)
                .header("User-Agent", "NetPulse/1.0")
                .build()
            val start = System.nanoTime()
            client.newCall(request).execute().use { response ->
                val body = response.body
                if (body != null && response.isSuccessful) {
                    val loaded = body.bytes()
                    val durationSec = (System.nanoTime() - start) / 1_000_000_000.0
                    if (durationSec > 0.05 && loaded.size > 0) {
                        val bits = loaded.size * 8.0
                        // Small payloads (quick probe) saturate at the connection's slow-start
                        // ceiling; still a real measurement.
                        val mbps = (bits / 1_000_000.0) / durationSec
                        mbps.coerceIn(0.5, 950.0)
                    } else 0.0
                } else 0.0
            }
        } catch (e: Exception) {
            0.0 // Honest failure value instead of a fabricated speed
        }
    }

    private fun sampleUploadSpeed(): Double {
        val testUrl = "https://speed.cloudflare.com/__up"
        return try {
            val payload = ByteArray(150000)
            val requestBody = payload.toRequestBody("application/octet-stream".toMediaTypeOrNull())
            val request = Request.Builder()
                .url(testUrl)
                .post(requestBody)
                .header("User-Agent", "NetPulse/1.0")
                .build()
            val start = System.nanoTime()
            client.newCall(request).execute().use { response ->
                val durationSec = (System.nanoTime() - start) / 1_000_000_000.0
                if (response.isSuccessful && durationSec > 0.05) {
                    val bits = payload.size * 8.0
                    val mbps = (bits / 1_000_000.0) / durationSec
                    mbps.coerceIn(0.5, 450.0)
                } else 0.0
            }
        } catch (e: Exception) {
            0.0 // Honest failure value instead of a fabricated speed
        }
    }

    fun evaluateQuality(
        ping: Double,
        jitter: Double,
        download: Double,
        packetLoss: Double
    ): QualityLevel {
        if (packetLoss > 40.0) return QualityLevel.POOR
        if (packetLoss > 0 && packetLoss >= 15.0) return QualityLevel.POOR
        if (packetLoss > 0 && packetLoss >= 5.0) return QualityLevel.FAIR

        // When no speed measurement is available (e.g. quick probe speed failed),
        // grade by latency/jitter only but never claim EXCELLENT.
        if (download <= 0.5) {
            return when {
                ping < 45.0 && jitter < 8.0 -> QualityLevel.GOOD
                ping < 90.0 && jitter < 20.0 -> QualityLevel.FAIR
                ping < 160.0 && jitter < 40.0 -> QualityLevel.FAIR
                else -> QualityLevel.POOR
            }
        }

        return when {
            ping < 45.0 && jitter < 8.0 && download >= 30.0 -> QualityLevel.EXCELLENT
            ping < 90.0 && jitter < 20.0 && download >= 12.0 -> QualityLevel.GOOD
            ping < 160.0 && jitter < 40.0 && download >= 3.0 -> QualityLevel.FAIR
            else -> QualityLevel.POOR
        }
    }
}
