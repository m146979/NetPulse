package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.preferences.AppSettings
import com.example.data.repository.NetPulseRepository
import com.example.model.NetworkStatus
import com.example.model.QualityLevel
import com.example.model.QualityMetrics
import com.example.receiver.DailySummaryScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class NetPulseMonitorService : Service() {

    private val serviceScope = CoroutineScope(Dispatchers.Main + Job())
    private lateinit var repository: NetPulseRepository
    private lateinit var notificationManager: NotificationManager
    private lateinit var appSettings: AppSettings
    private var isPaused = false

    override fun onCreate() {
        super.onCreate()
        repository = NetPulseRepository.getInstance(this)
        appSettings = AppSettings.getInstance(this)
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        createNotificationChannel()
        startForegroundServiceWithNotification()
        observeNetworkAndQuality()
        DailySummaryScheduler.schedule(this)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "NetPulse Live Monitor",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows real-time internet connectivity, speed, and latency"
                setShowBadge(false)
                enableVibration(false)
                setSound(null, null)
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun startForegroundServiceWithNotification() {
        val initialNotification = buildNotification(
            status = repository.networkMonitor.networkStatus.value,
            metrics = repository.latestMetrics.value
        )

        // FOREGROUND_SERVICE_TYPE_SPECIAL_USE only exists on API 34+; on older
        // versions the manifest type is used when calling without an explicit type.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                initialNotification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, initialNotification)
        }
    }

    private fun observeNetworkAndQuality() {
        serviceScope.launch {
            combine(
                repository.networkMonitor.networkStatus,
                repository.latestMetrics
            ) { status, metrics ->
                Pair(status, metrics)
            }.collect { (status, metrics) ->
                if (!isPaused) {
                    val notification = buildNotification(status, metrics)
                    notificationManager.notify(NOTIFICATION_ID, notification)
                }
            }
        }
    }

    private fun buildNotification(status: NetworkStatus, metrics: QualityMetrics): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openAppPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val pauseResumeIntent = Intent(this, NetPulseMonitorService::class.java).apply {
            action = ACTION_PAUSE_RESUME
        }
        val pauseResumePendingIntent = PendingIntent.getService(
            this,
            1,
            pauseResumeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val testNowIntent = Intent(this, NetPulseMonitorService::class.java).apply {
            action = ACTION_TEST_NOW
        }
        val testNowPendingIntent = PendingIntent.getService(
            this,
            2,
            testNowIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val statusColor = when (metrics.qualityLevel) {
            QualityLevel.EXCELLENT -> 0xFF00E676.toInt()
            QualityLevel.GOOD -> 0xFF00E5FF.toInt()
            QualityLevel.FAIR -> 0xFFFFD600.toInt()
            QualityLevel.POOR -> 0xFFFF5252.toInt()
            QualityLevel.OFFLINE -> 0xFF78909C.toInt()
        }

        val statusIcon = when (metrics.qualityLevel) {
            QualityLevel.EXCELLENT -> R.drawable.ic_stat_excellent
            QualityLevel.GOOD -> R.drawable.ic_stat_good
            QualityLevel.FAIR -> R.drawable.ic_stat_fair
            QualityLevel.POOR -> R.drawable.ic_stat_poor
            QualityLevel.OFFLINE -> R.drawable.ic_stat_offline
        }

        val qualityDot = when (metrics.qualityLevel) {
            QualityLevel.EXCELLENT -> "\uD83D\uDFE2"
            QualityLevel.GOOD -> "\uD83D\uDD35"
            QualityLevel.FAIR -> "\uD83D\uDFE1"
            QualityLevel.POOR -> "\uD83D\uDD34"
            QualityLevel.OFFLINE -> "\u26AA"
        }

        val connName = when (status.connectionType) {
            com.example.model.ConnectionType.WIFI -> getString(R.string.conn_wifi)
            com.example.model.ConnectionType.CELLULAR -> getString(R.string.conn_cellular)
            com.example.model.ConnectionType.ETHERNET -> getString(R.string.conn_ethernet)
            com.example.model.ConnectionType.VPN -> getString(R.string.conn_vpn)
            com.example.model.ConnectionType.OTHER -> getString(R.string.conn_other)
            com.example.model.ConnectionType.OFFLINE -> getString(R.string.conn_offline)
        }

        val title = if (status.isConnected) {
            getString(R.string.notif_status_title, qualityDot, connName, "${metrics.pingMs.toInt()} ms")
        } else {
            "\u26AA " + getString(R.string.conn_offline)
        }

        // notificationDetailed setting is now honored: simple vs. detailed body
        val content = if (status.isConnected) {
            if (appSettings.settingsFlow.value.notificationDetailed) {
                getString(R.string.notif_status_content, metrics.pingMs.toInt(), metrics.jitterMs.toInt(), metrics.downloadMbps)
            } else {
                getString(R.string.notif_status_simple, "${metrics.pingMs.toInt()} ms", "${metrics.downloadMbps} Mbps")
            }
        } else {
            getString(R.string.notif_status_offline_content)
        }

        val pauseTitle = if (isPaused) getString(R.string.action_start) else getString(R.string.action_stop)

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(statusIcon)
            .setColor(statusColor)
            .setColorized(true)
            .setContentTitle(title)
            .setContentText(content)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openAppPendingIntent)
            .addAction(0, pauseTitle, pauseResumePendingIntent)
            .addAction(0, getString(R.string.action_run_test), testNowPendingIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_PAUSE_RESUME -> {
                isPaused = !isPaused
                val currentStatus = repository.networkMonitor.networkStatus.value
                val currentMetrics = repository.latestMetrics.value
                val notification = buildNotification(currentStatus, currentMetrics)
                notificationManager.notify(NOTIFICATION_ID, notification)
            }
            ACTION_TEST_NOW -> {
                serviceScope.launch {
                    repository.runFullSpeedAndLatencyTest()
                }
            }
        }

        // If background monitoring was switched off, never let START_STICKY revive the service.
        if (!appSettings.settingsFlow.value.backgroundMonitoringEnabled) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val CHANNEL_ID = "netpulse_live_status_channel"
        const val NOTIFICATION_ID = 1001

        const val ACTION_START = "com.example.netpulse.action.START"
        const val ACTION_STOP = "com.example.netpulse.action.STOP"
        const val ACTION_PAUSE_RESUME = "com.example.netpulse.action.PAUSE_RESUME"
        const val ACTION_TEST_NOW = "com.example.netpulse.action.TEST_NOW"

        fun startService(context: Context) {
            val intent = Intent(context, NetPulseMonitorService::class.java).apply {
                action = ACTION_START
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stopService(context: Context) {
            val intent = Intent(context, NetPulseMonitorService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
