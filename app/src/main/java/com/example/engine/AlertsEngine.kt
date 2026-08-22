package com.example.engine

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.db.AppDatabase
import com.example.data.db.DisconnectionEventEntity
import com.example.data.preferences.AppSettings
import com.example.model.NetworkStatus
import com.example.model.QualityMetrics
import com.example.tools.DataCapStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import java.util.Calendar

class AlertsEngine(private val context: Context) {

    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private val appDatabase = AppDatabase.getInstance(context)
    private val appSettings = AppSettings.getInstance(context)

    private var previousWasConnected = true
    private var lastHighLatencyAlertTime = 0L
    private var lastPacketLossAlertTime = 0L
    private var lastDisconnectTime = 0L

    // Data cap alert deduplication (resets when the billing cycle changes)
    private var lastDataCapAlertedPercent = -1
    private var lastDataCapCycleStart = -1L

    init {
        createAlertNotificationChannels()
    }

    private fun createAlertNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            // High Latency & Drop Alerts
            val alertsChannel = NotificationChannel(
                CHANNEL_ALERTS,
                "Quality & Disconnect Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifications for high ping, packet loss, and link drops"
                enableVibration(true)
            }

            // Data Cap Warnings
            val dataCapChannel = NotificationChannel(
                CHANNEL_DATA_CAP,
                "Data Cap Warnings",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifications when reaching 80%, 95%, or 100% of data cap"
            }

            // Daily Summary
            val summaryChannel = NotificationChannel(
                CHANNEL_DAILY_SUMMARY,
                "Daily Reliability Reports",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Daily summaries of network uptime and drop statistics"
            }

            notificationManager.createNotificationChannels(
                listOf(alertsChannel, dataCapChannel, summaryChannel)
            )
        }
    }

    fun onNetworkSample(status: NetworkStatus, metrics: QualityMetrics, scope: CoroutineScope) {
        val settings = appSettings.settingsFlow.value

        // Check Connection State Transitions (Uptime / Downtime logger)
        if (previousWasConnected && !status.isConnected) {
            // Just disconnected
            previousWasConnected = false
            lastDisconnectTime = System.currentTimeMillis()

            scope.launch(Dispatchers.IO) {
                appDatabase.netPulseDao().insertDisconnectionEvent(
                    DisconnectionEventEntity(
                        disconnectedAt = lastDisconnectTime,
                        previousNetworkType = status.connectionType.displayName,
                        networkName = status.networkName,
                        reason = "Connection Lost"
                    )
                )
            }

            if (settings.disconnectAlertEnabled) {
                val title = context.getString(R.string.notif_alert_disconnect_title)
                val body = context.getString(
                    R.string.notif_alert_disconnect_body,
                    status.networkName,
                    status.connectionType.displayName
                )
                sendAlertNotification(
                    title = title,
                    message = body,
                    notificationId = NOTIF_ID_DISCONNECT
                )
            }
        } else if (!previousWasConnected && status.isConnected) {
            // Just reconnected
            previousWasConnected = true
            val reconnectedAt = System.currentTimeMillis()
            val durationSec = if (lastDisconnectTime > 0) (reconnectedAt - lastDisconnectTime) / 1000 else 0L

            scope.launch(Dispatchers.IO) {
                val activeEvent = appDatabase.netPulseDao().getActiveDisconnection()
                if (activeEvent != null) {
                    appDatabase.netPulseDao().updateDisconnectionEvent(
                        activeEvent.copy(
                            reconnectedAt = reconnectedAt,
                            durationSeconds = (reconnectedAt - activeEvent.disconnectedAt) / 1000
                        )
                    )
                }
            }

            if (settings.disconnectAlertEnabled) {
                val title = context.getString(R.string.notif_alert_reconnect_title)
                val body = context.getString(
                    R.string.notif_alert_reconnect_body,
                    status.networkName,
                    durationSec
                )
                sendAlertNotification(
                    title = title,
                    message = body,
                    notificationId = NOTIF_ID_DISCONNECT
                )
            }
        }

        // Check Latency Threshold Alert
        if (status.isConnected && settings.latencyAlertThresholdMs > 0 &&
            metrics.pingMs > settings.latencyAlertThresholdMs
        ) {
            val now = System.currentTimeMillis()
            // Cooldown of 5 minutes between high ping notifications
            if (now - lastHighLatencyAlertTime > 5 * 60 * 1000L) {
                lastHighLatencyAlertTime = now
                val title = context.getString(R.string.notif_alert_latency_title)
                val body = context.getString(
                    R.string.notif_alert_latency_body,
                    metrics.pingMs.toInt(),
                    settings.activePingTargetName,
                    settings.latencyAlertThresholdMs
                )
                sendAlertNotification(
                    title = title,
                    message = body,
                    notificationId = NOTIF_ID_HIGH_LATENCY
                )
            }
        }

        // Check Packet Loss Threshold Alert (previously unimplemented)
        if (status.isConnected && settings.packetLossAlertThresholdPercent > 0 &&
            metrics.packetLossPercent >= settings.packetLossAlertThresholdPercent
        ) {
            val now = System.currentTimeMillis()
            if (now - lastPacketLossAlertTime > 5 * 60 * 1000L) {
                lastPacketLossAlertTime = now
                val title = context.getString(R.string.notif_alert_packet_loss_title)
                val body = context.getString(
                    R.string.notif_alert_packet_loss_body,
                    metrics.packetLossPercent.toInt(),
                    settings.packetLossAlertThresholdPercent
                )
                sendAlertNotification(
                    title = title,
                    message = body,
                    notificationId = NOTIF_ID_PACKET_LOSS
                )
            }
        }
    }

    /**
     * Sends a data-cap warning when usage crosses 80%, 95% or 100% of the cap.
     * Each threshold is only notified once per billing cycle.
     */
    fun checkDataCap(status: DataCapStatus, alertsEnabled: Boolean) {
        if (!alertsEnabled) return

        if (lastDataCapCycleStart != status.cycleStartDate) {
            // New billing cycle: allow all thresholds again
            lastDataCapCycleStart = status.cycleStartDate
            lastDataCapAlertedPercent = -1
        }

        val percentage = status.percentageUsed.toInt()
        val thresholds = listOf(80, 95, 100)
        val reached = thresholds.filter { percentage >= it && it > lastDataCapAlertedPercent }
        if (reached.isNotEmpty()) {
            val threshold = reached.max()
            lastDataCapAlertedPercent = threshold
            sendDataCapAlert(threshold, status.usedBytes / (1024f * 1024f * 1024f), status.capBytes / (1024f * 1024f * 1024f))
        }
    }

    fun sendDataCapAlert(percentage: Int, usedGb: Float, capGb: Float) {
        val title = context.getString(R.string.notif_datacap_warning_title)
        val formattedUsed = "%.2f GB / %.1f GB".format(usedGb, capGb)
        val message = context.getString(R.string.notif_datacap_warning_body, percentage.toFloat(), formattedUsed)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            103,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_DATA_CAP)
            .setSmallIcon(R.drawable.ic_stat_fair)
            .setContentTitle(title)
            .setContentText(message)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        notificationManager.notify(NOTIF_ID_DATA_CAP, notification)
    }

    /**
     * Posts the daily reliability summary (previously only the channel existed).
     * Called by [com.example.receiver.DailySummaryReceiver] once per day.
     */
    suspend fun postDailySummary() {
        val settings = appSettings.settingsFlow.value
        if (!settings.dailySummaryAlertEnabled) return

        val startOfToday = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val stats = appDatabase.netPulseDao().getStatsSince(startOfToday).firstOrNull()
        val disconnections = appDatabase.netPulseDao().getDisconnectionsSince(startOfToday)
            .firstOrNull() ?: emptyList()
        val totalDowntimeSec = disconnections.sumOf { it.durationSeconds }

        val drops = disconnections.size
        val avgPing = (stats?.avgPing ?: 0.0).toInt()
        val maxDownload = stats?.maxDownload ?: 0.0
        val downtime = "${totalDowntimeSec / 60}m ${totalDowntimeSec % 60}s"

        val title = context.getString(R.string.notif_daily_summary_title)
        val message = context.getString(
            R.string.notif_daily_summary_body,
            avgPing,
            maxDownload,
            drops,
            downtime
        )

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            105,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_DAILY_SUMMARY)
            .setSmallIcon(R.drawable.ic_stat_good)
            .setContentTitle(title)
            .setContentText(message)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        notificationManager.notify(NOTIF_ID_DAILY_SUMMARY, notification)
    }

    private fun sendAlertNotification(title: String, message: String, notificationId: Int) {
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            104,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_stat_poor)
            .setContentTitle(title)
            .setContentText(message)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        notificationManager.notify(notificationId, notification)
    }

    companion object {
        const val CHANNEL_ALERTS = "netpulse_alerts_channel"
        const val CHANNEL_DATA_CAP = "netpulse_data_cap_channel"
        const val CHANNEL_DAILY_SUMMARY = "netpulse_daily_summary_channel"

        const val NOTIF_ID_DISCONNECT = 2001
        const val NOTIF_ID_HIGH_LATENCY = 2002
        const val NOTIF_ID_DATA_CAP = 2003
        const val NOTIF_ID_DAILY_SUMMARY = 2004
        const val NOTIF_ID_PACKET_LOSS = 2005

        @Volatile
        private var INSTANCE: AlertsEngine? = null

        fun getInstance(context: Context): AlertsEngine {
            return INSTANCE ?: synchronized(this) {
                val instance = AlertsEngine(context.applicationContext)
                INSTANCE = instance
                instance
            }
        }
    }
}
