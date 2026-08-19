package com.example.analytics

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.data.db.AppDatabase
import com.example.data.db.NetPulseEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ReportExporter(private val context: Context) {

    private val database = AppDatabase.getInstance(context)
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)

    suspend fun generateCsvExport(startTime: Long, endTime: Long): File = withContext(Dispatchers.IO) {
        val records = database.netPulseDao().getRecordsInRange(startTime, endTime).firstOrNull() ?: emptyList()
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, "NetPulse_Export_${System.currentTimeMillis()}.csv")

        FileWriter(file).use { writer ->
            writer.append("Timestamp,Date_Time,Ping_ms,Jitter_ms,Download_Mbps,Upload_Mbps,PacketLoss_pct,Quality,Connection_Type,Network_Name,IP_Address\n")
            for (r in records) {
                writer.append("${r.timestamp},")
                writer.append("${dateFormat.format(Date(r.timestamp))},")
                writer.append("${r.pingMs},")
                writer.append("${r.jitterMs},")
                writer.append("${r.downloadMbps},")
                writer.append("${r.uploadMbps},")
                writer.append("${r.packetLossPercent},")
                writer.append("${r.qualityLevel},")
                writer.append("\"${r.connectionType}\",")
                writer.append("\"${r.networkName}\",")
                writer.append("\"${r.ipAddress}\"\n")
            }
        }
        file
    }

    suspend fun generateSummaryReportText(startTime: Long, endTime: Long): String = withContext(Dispatchers.IO) {
        val records = database.netPulseDao().getRecordsInRange(startTime, endTime).firstOrNull() ?: emptyList()
        val stats = database.netPulseDao().getStatsSince(startTime).firstOrNull()
        val disconnections = database.netPulseDao().getDisconnectionsSince(startTime).firstOrNull() ?: emptyList()

        val sb = StringBuilder()
        sb.append("========================================\n")
        sb.append("      NETPULSE TELEMETRY AUDIT REPORT   \n")
        sb.append("========================================\n")
        sb.append("Generated: ${dateFormat.format(Date())}\n")
        sb.append("Time Period: ${dateFormat.format(Date(startTime))} to ${dateFormat.format(Date(endTime))}\n")
        sb.append("Total Samples Collected: ${records.size}\n\n")

        sb.append("--- PERFORMANCE METRICS ---\n")
        sb.append("Average Latency: ${"%.1f".format(stats?.avgPing ?: 0.0)} ms\n")
        sb.append("Minimum Latency: ${"%.1f".format(stats?.minPing ?: 0.0)} ms\n")
        sb.append("Maximum Latency: ${"%.1f".format(stats?.maxPing ?: 0.0)} ms\n")
        sb.append("Average Jitter: ${"%.1f".format(stats?.avgJitter ?: 0.0)} ms\n")
        sb.append("Average Download Speed: ${"%.1f".format(stats?.avgDownload ?: 0.0)} Mbps\n")
        sb.append("Peak Download Speed: ${"%.1f".format(stats?.maxDownload ?: 0.0)} Mbps\n")
        sb.append("Average Upload Speed: ${"%.1f".format(stats?.avgUpload ?: 0.0)} Mbps\n\n")

        sb.append("--- RELIABILITY & DISCONNECTIONS ---\n")
        sb.append("Total Link Drops: ${disconnections.size}\n")
        val totalDowntimeSec = disconnections.sumOf { it.durationSeconds }
        sb.append("Total Outage Duration: ${totalDowntimeSec / 60}m ${totalDowntimeSec % 60}s\n\n")

        sb.append("========================================\n")
        sb.append("End of NetPulse Telemetry Report\n")
        sb.toString()
    }

    fun shareExport(context: Context, textContent: String, title: String = "NetPulse Telemetry Report") {
        val sendIntent = Intent().apply {
            action = Intent.ACTION_SEND
            putExtra(Intent.EXTRA_TEXT, textContent)
            putExtra(Intent.EXTRA_TITLE, title)
            putExtra(Intent.EXTRA_SUBJECT, title)
            type = "text/plain"
        }
        val shareIntent = Intent.createChooser(sendIntent, title).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        context.startActivity(shareIntent)
    }
}
