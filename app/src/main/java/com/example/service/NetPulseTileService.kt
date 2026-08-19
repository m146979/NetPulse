package com.example.service

import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.annotation.RequiresApi
import com.example.MainActivity
import com.example.R
import com.example.data.repository.NetPulseRepository
import com.example.model.QualityLevel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

@RequiresApi(Build.VERSION_CODES.N)
class NetPulseTileService : TileService() {

    private val scope = CoroutineScope(Dispatchers.Main + Job())
    private lateinit var repository: NetPulseRepository

    override fun onCreate() {
        super.onCreate()
        repository = NetPulseRepository.getInstance(this)
    }

    override fun onStartListening() {
        super.onStartListening()
        updateTileState()
    }

    override fun onClick() {
        super.onClick()
        val tile = qsTile ?: return
        if (tile.state == Tile.STATE_ACTIVE) {
            // Open main app
            val intent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val pendingIntent = android.app.PendingIntent.getActivity(
                    this,
                    0,
                    intent,
                    android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT
                )
                startActivityAndCollapse(pendingIntent)
            } else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(intent)
            }
        } else {
            // Start monitor
            NetPulseMonitorService.startService(this)
            updateTileState()
        }
    }

    private fun updateTileState() {
        val tile = qsTile ?: return
        val status = repository.networkMonitor.networkStatus.value
        val metrics = repository.latestMetrics.value

        if (status.isConnected) {
            tile.state = Tile.STATE_ACTIVE
            tile.label = "${getString(R.string.tile_label)}: ${status.networkName}"
            val qualityLabel = when (metrics.qualityLevel) {
                QualityLevel.EXCELLENT -> getString(R.string.quality_excellent)
                QualityLevel.GOOD -> getString(R.string.quality_good)
                QualityLevel.FAIR -> getString(R.string.quality_fair)
                QualityLevel.POOR -> getString(R.string.quality_poor)
                QualityLevel.OFFLINE -> getString(R.string.quality_offline)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = getString(R.string.tile_state_online, metrics.pingMs.toInt(), qualityLabel)
            }

            val iconRes = when (metrics.qualityLevel) {
                QualityLevel.EXCELLENT -> R.drawable.ic_stat_excellent
                QualityLevel.GOOD -> R.drawable.ic_stat_good
                QualityLevel.FAIR -> R.drawable.ic_stat_fair
                QualityLevel.POOR -> R.drawable.ic_stat_poor
                QualityLevel.OFFLINE -> R.drawable.ic_stat_offline
            }
            tile.icon = Icon.createWithResource(this, iconRes)
        } else {
            tile.state = Tile.STATE_INACTIVE
            tile.label = "${getString(R.string.tile_label)}: ${getString(R.string.conn_offline)}"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = getString(R.string.tile_state_offline)
            }
            tile.icon = Icon.createWithResource(this, R.drawable.ic_stat_offline)
        }

        tile.updateTile()
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
    }
}
