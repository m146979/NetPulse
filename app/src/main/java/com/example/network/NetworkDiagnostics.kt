package com.example.network

import com.example.model.DnsLookupResult
import com.example.model.PingResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.TimeUnit

class NetworkDiagnostics {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(4, TimeUnit.SECONDS)
        .build()

    suspend fun pingHost(host: String, port: Int = 80): PingResult = withContext(Dispatchers.IO) {
        val trimmedHost = host.trim().removePrefix("http://").removePrefix("https://").split("/").first()
        try {
            val startResolve = System.currentTimeMillis()
            val inetAddress = InetAddress.getByName(trimmedHost)
            val ip = inetAddress.hostAddress

            val socket = Socket()
            val startConnect = System.nanoTime()
            val targetPort = if (port > 0) port else if (trimmedHost.contains("google") || trimmedHost.contains("cloudflare")) 53 else 80
            socket.connect(InetSocketAddress(trimmedHost, targetPort), 3000)
            val latencyMs = (System.nanoTime() - startConnect) / 1_000_000
            socket.close()

            PingResult(
                host = trimmedHost,
                ipAddress = ip,
                latencyMs = latencyMs,
                isSuccess = true,
                message = "Connected in ${latencyMs}ms ($ip)"
            )
        } catch (e: Exception) {
            PingResult(
                host = trimmedHost,
                ipAddress = null,
                latencyMs = null,
                isSuccess = false,
                message = e.localizedMessage ?: "Failed to reach host"
            )
        }
    }

    suspend fun testDns(domain: String): DnsLookupResult = withContext(Dispatchers.IO) {
        val cleanDomain = domain.trim().removePrefix("http://").removePrefix("https://").split("/").first()
        val start = System.currentTimeMillis()
        try {
            val addresses = InetAddress.getAllByName(cleanDomain).map { it.hostAddress ?: "" }.filter { it.isNotEmpty() }
            val time = System.currentTimeMillis() - start
            DnsLookupResult(
                domain = cleanDomain,
                addresses = addresses,
                lookupTimeMs = time,
                isSuccess = addresses.isNotEmpty()
            )
        } catch (e: Exception) {
            val time = System.currentTimeMillis() - start
            DnsLookupResult(
                domain = cleanDomain,
                addresses = emptyList(),
                lookupTimeMs = time,
                isSuccess = false
            )
        }
    }

    suspend fun fetchPublicIp(): String? = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url("https://api.ipify.org?format=text")
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    response.body?.string()?.trim()
                } else null
            }
        } catch (e: Exception) {
            null
        }
    }
}
