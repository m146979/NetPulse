package com.example.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.example.R
import com.example.data.preferences.AppSettings
import com.example.data.repository.NetPulseRepository
import com.example.model.QualityLevel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class GamingOverlayService : Service() {

    private val scope = CoroutineScope(Dispatchers.Main + Job())
    private lateinit var windowManager: WindowManager
    private var overlayView: View? = null
    private lateinit var repository: NetPulseRepository
    private lateinit var appSettings: AppSettings

    override fun onCreate() {
        super.onCreate()
        repository = NetPulseRepository.getInstance(this)
        appSettings = AppSettings.getInstance(this)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        // Foreground service so the HUD survives backgrounding (previously the overlay
        // silently disappeared when the process was killed).
        startAsForeground()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && Settings.canDrawOverlays(this)) {
            showFloatingOverlay()
            observeMetrics()
        } else {
            // No overlay permission: do not silently keep a pointless foreground service.
            stopForeground(STOP_FOREGROUND_REMOVE)
            appSettings.updateGamingOverlay(false)
            stopSelf()
        }
    }

    private fun startAsForeground() {
        createNotificationChannel()
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_good)
            .setContentTitle(getString(R.string.dashboard_hud_title))
            .setContentText(getString(R.string.dashboard_hud_desc))
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.dashboard_hud_title),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.dashboard_hud_desc)
                setShowBadge(false)
                enableVibration(false)
                setSound(null, null)
            }
            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(channel)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun showFloatingOverlay() {
        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 100
            y = 200
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(24, 16, 24, 16)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#E60F172A"))
                cornerRadius = 32f
                setStroke(3, Color.parseColor("#6600E5FF"))
            }
            elevation = 16f
        }

        val dotView = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(18, 18).apply {
                gravity = Gravity.CENTER_VERTICAL
                marginEnd = 16
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#00E676"))
            }
            id = View.generateViewId()
        }

        val pingTextView = TextView(this).apply {
            text = "24 ms"
            setTextColor(Color.parseColor("#00E5FF"))
            textSize = 15f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER_VERTICAL
            id = View.generateViewId()
        }

        val jitterTextView = TextView(this).apply {
            text = " • Jitter: 2 ms"
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 11f
            gravity = Gravity.CENTER_VERTICAL
            id = View.generateViewId()
        }

        val closeButton = TextView(this).apply {
            text = " \u2715 "
            setTextColor(Color.parseColor("#64748B"))
            textSize = 13f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER_VERTICAL
            setPadding(12, 0, 0, 0)
            setOnClickListener {
                appSettings.updateGamingOverlay(false)
                stopSelf()
            }
        }

        container.addView(dotView)
        container.addView(pingTextView)
        container.addView(jitterTextView)
        container.addView(closeButton)

        // Dragging gesture (clamped to screen bounds so the HUD can't be lost off-screen)
        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f

        container.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val displayMetrics = resources.displayMetrics
                    val maxX = (displayMetrics.widthPixels - container.width).coerceAtLeast(0)
                    val maxY = (displayMetrics.heightPixels - container.height).coerceAtLeast(0)
                    params.x = (initialX + (event.rawX - initialTouchX).toInt()).coerceIn(0, maxX)
                    params.y = (initialY + (event.rawY - initialTouchY).toInt()).coerceIn(0, maxY)
                    windowManager.updateViewLayout(container, params)
                    true
                }
                else -> false
            }
        }

        overlayView = container
        windowManager.addView(container, params)
    }

    private fun observeMetrics() {
        scope.launch {
            repository.latestMetrics.collect { metrics ->
                val container = overlayView as? LinearLayout ?: return@collect
                val dot = container.getChildAt(0)
                val ping = container.getChildAt(1) as? TextView
                val jitter = container.getChildAt(2) as? TextView

                val qualityColor = when (metrics.qualityLevel) {
                    QualityLevel.EXCELLENT -> Color.parseColor("#00E676")
                    QualityLevel.GOOD -> Color.parseColor("#00E5FF")
                    QualityLevel.FAIR -> Color.parseColor("#FFD600")
                    QualityLevel.POOR -> Color.parseColor("#FF5252")
                    QualityLevel.OFFLINE -> Color.parseColor("#78909C")
                }

                val usePersianDigits = appSettings.settingsFlow.value.usePersianDigits
                (dot?.background as? GradientDrawable)?.setColor(qualityColor)
                val pingStr = com.example.util.NumberFormatterHelper.formatNumber(metrics.pingMs.toInt(), usePersianDigits)
                val jitterStr = com.example.util.NumberFormatterHelper.formatNumber(metrics.jitterMs.toInt(), usePersianDigits)
                ping?.text = "$pingStr ms"
                ping?.setTextColor(qualityColor)
                jitter?.text = " \u2022 Jitter: $jitterStr ms"
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
        overlayView?.let {
            try {
                windowManager.removeView(it)
            } catch (e: Exception) {}
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val CHANNEL_ID = "netpulse_gaming_overlay_channel"
        const val NOTIFICATION_ID = 1002

        fun start(context: Context) {
            val intent = Intent(context, GamingOverlayService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, GamingOverlayService::class.java)
            context.stopService(intent)
        }
    }
}
