package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.db.AppDatabase
import com.example.data.db.NetPulseEntity
import com.example.data.repository.NetPulseRepository
import com.example.model.QualityLevel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlin.math.max

object WidgetUpdateHelper {

    fun updateAllWidgets(context: Context, scope: CoroutineScope) {
        scope.launch(Dispatchers.IO) {
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val smallComponent = ComponentName(context, NetPulseSmallWidgetProvider::class.java)
            val largeComponent = ComponentName(context, NetPulseLargeWidgetProvider::class.java)

            val smallIds = appWidgetManager.getAppWidgetIds(smallComponent)
            val largeIds = appWidgetManager.getAppWidgetIds(largeComponent)

            if (smallIds.isEmpty() && largeIds.isEmpty()) return@launch

            val repository = NetPulseRepository.getInstance(context)
            val status = repository.networkMonitor.networkStatus.value
            val metrics = repository.latestMetrics.value

            val oneHourAgo = System.currentTimeMillis() - 3600 * 1000L
            val history = repository.getRecordsSince(oneHourAgo).firstOrNull() ?: emptyList()

            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                201,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val usePersianDigits = repository.appSettings.settingsFlow.value.usePersianDigits
            val qualityLabel = when (metrics.qualityLevel) {
                QualityLevel.EXCELLENT -> context.getString(R.string.quality_excellent)
                QualityLevel.GOOD -> context.getString(R.string.quality_good)
                QualityLevel.FAIR -> context.getString(R.string.quality_fair)
                QualityLevel.POOR -> context.getString(R.string.quality_poor)
                QualityLevel.OFFLINE -> context.getString(R.string.quality_offline)
            }
            val connName = when (status.connectionType) {
                com.example.model.ConnectionType.WIFI -> context.getString(R.string.conn_wifi)
                com.example.model.ConnectionType.CELLULAR -> context.getString(R.string.conn_cellular)
                com.example.model.ConnectionType.ETHERNET -> context.getString(R.string.conn_ethernet)
                com.example.model.ConnectionType.VPN -> context.getString(R.string.conn_vpn)
                com.example.model.ConnectionType.OTHER -> context.getString(R.string.conn_other)
                com.example.model.ConnectionType.OFFLINE -> context.getString(R.string.conn_offline)
            }

            val pingStr = if (status.isConnected) com.example.util.NumberFormatterHelper.formatNumber(metrics.pingMs.toInt(), usePersianDigits) else "--"
            val dlStr = com.example.util.NumberFormatterHelper.formatNumber(metrics.downloadMbps, usePersianDigits)
            val upStr = com.example.util.NumberFormatterHelper.formatNumber(metrics.uploadMbps, usePersianDigits)

            // Update Small Widgets
            for (widgetId in smallIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_netpulse_small).apply {
                    setTextViewText(R.id.widget_network_name, status.networkName)
                    setTextViewText(R.id.widget_ping_value, pingStr)
                    setTextViewText(R.id.widget_quality_badge, qualityLabel.uppercase())
                    setTextViewText(R.id.widget_speed_value, if (status.isConnected) "↓ $dlStr Mbps" else context.getString(R.string.conn_offline))
                    setImageViewResource(R.id.widget_status_icon, getStatusIcon(metrics.qualityLevel))
                    setOnClickPendingIntent(R.id.widget_small_root, pendingIntent)
                }
                appWidgetManager.updateAppWidget(widgetId, views)
            }

            // Update Large Widgets
            for (widgetId in largeIds) {
                val sparklineBitmap = generateSparklineBitmap(history, metrics.qualityLevel)
                val views = RemoteViews(context.packageName, R.layout.widget_netpulse_large).apply {
                    setTextViewText(R.id.widget_large_network_name, "${status.networkName} ($connName)")
                    setTextViewText(R.id.widget_large_ping_value, pingStr)
                    setTextViewText(R.id.widget_large_quality_badge, qualityLabel.uppercase())
                    setTextViewText(
                        R.id.widget_large_rates,
                        if (status.isConnected) "↓ $dlStr Mbps  ↑ $upStr Mbps" else context.getString(R.string.conn_offline)
                    )
                    setTextViewText(R.id.widget_large_ip, status.ipAddress)
                    setImageViewResource(R.id.widget_large_status_icon, getStatusIcon(metrics.qualityLevel))
                    if (sparklineBitmap != null) {
                        setImageViewBitmap(R.id.widget_large_sparkline, sparklineBitmap)
                    }
                    setOnClickPendingIntent(R.id.widget_large_root, pendingIntent)
                }
                appWidgetManager.updateAppWidget(widgetId, views)
            }
        }
    }

    private fun getStatusIcon(quality: QualityLevel): Int {
        return when (quality) {
            QualityLevel.EXCELLENT -> R.drawable.ic_stat_excellent
            QualityLevel.GOOD -> R.drawable.ic_stat_good
            QualityLevel.FAIR -> R.drawable.ic_stat_fair
            QualityLevel.POOR -> R.drawable.ic_stat_poor
            QualityLevel.OFFLINE -> R.drawable.ic_stat_offline
        }
    }

    private fun generateSparklineBitmap(history: List<NetPulseEntity>, quality: QualityLevel): Bitmap? {
        val width = 400
        val height = 120
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val accentColor = when (quality) {
            QualityLevel.EXCELLENT -> Color.parseColor("#00E676")
            QualityLevel.GOOD -> Color.parseColor("#00E5FF")
            QualityLevel.FAIR -> Color.parseColor("#FFD600")
            QualityLevel.POOR -> Color.parseColor("#FF5252")
            QualityLevel.OFFLINE -> Color.parseColor("#78909C")
        }

        if (history.isEmpty()) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#475569")
                strokeWidth = 2f
                style = Paint.Style.STROKE
            }
            canvas.drawLine(10f, height / 2f, width - 10f, height / 2f, paint)
            return bitmap
        }

        val values = history.map { it.pingMs }
        val maxVal = max(50.0, (values.maxOrNull() ?: 50.0) * 1.15)
        val minVal = 0.0
        val range = (maxVal - minVal).coerceAtLeast(1.0)

        val stepX = (width - 20f) / max(1, values.size - 1)
        val path = Path()
        val fillPath = Path()

        values.forEachIndexed { index, ping ->
            val x = 10f + index * stepX
            val y = height - 10f - ((ping - minVal) / range * (height - 20f)).toFloat()
            if (index == 0) {
                path.moveTo(x, y)
                fillPath.moveTo(x, height.toFloat())
                fillPath.lineTo(x, y)
            } else {
                path.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }

        fillPath.lineTo(10f + (values.size - 1) * stepX, height.toFloat())
        fillPath.close()

        // Draw Area Gradient
        val gradient = LinearGradient(
            0f, 0f, 0f, height.toFloat(),
            accentColor and 0x00FFFFFF or 0x44000000,
            0x00000000,
            Shader.TileMode.CLAMP
        )
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = gradient
            style = Paint.Style.FILL
        }
        canvas.drawPath(fillPath, fillPaint)

        // Draw Line
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            strokeWidth = 3f
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        canvas.drawPath(path, linePaint)

        return bitmap
    }
}
