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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.util.Calendar

class AlertsEngine(private val context: Context) {

    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private val appDatabase = AppDatabase.getInstance(context)
    private val appSettings = AppSettings.getInstance(context)

    private var previousWasConnected = true
    private var lastHighLatencyAlertTime = 0L
    private var lastDisconnectTime = 0L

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
        if (status.isConnected && metrics.pingMs > settings.latencyAlertThresholdMs) {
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
