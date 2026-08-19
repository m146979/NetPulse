package com.example.tools

import android.content.Context
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import com.example.data.db.AppDatabase
import com.example.data.db.RoomMeasurementEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

data class CurrentWifiSignal(
    val rssiDbm: Int = -60,
    val signalLevel: Int = 3, // 0..4
    val linkSpeedMbps: Int = 144,
    val frequencyMhz: Int = 5180,
    val bandName: String = "5 GHz",
    val qualityScore: Int = 85
)

class WifiHeatmapManager(private val context: Context) {

    private val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    private val appDatabase = AppDatabase.getInstance(context)

    fun getCurrentSignal(): CurrentWifiSignal {
        val info: WifiInfo? = wifiManager?.connectionInfo
        if (info == null || info.networkId == -1) {
            return CurrentWifiSignal(rssiDbm = -90, signalLevel = 0, linkSpeedMbps = 0, bandName = "Disconnected", qualityScore = 0)
        }

        val rssi = info.rssi
        val level = WifiManager.calculateSignalLevel(rssi, 5)
        val speed = info.linkSpeed
        val freq = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) info.frequency else 2412
        val band = when {
            freq >= 5925 -> "6 GHz (Wi-Fi 6E/7)"
            freq >= 4900 -> "5 GHz"
            else -> "2.4 GHz"
        }

        // Quality score: -30dBm = 100%, -90dBm = 0%
        val score = ((rssi - (-90)) * 100 / 60).coerceIn(0, 100)

        return CurrentWifiSignal(
            rssiDbm = rssi,
            signalLevel = level,
            linkSpeedMbps = speed,
            frequencyMhz = freq,
            bandName = band,
            qualityScore = score
        )
    }

    suspend fun saveRoomMeasurement(roomName: String, pingMs: Double, speedMbps: Double) = withContext(Dispatchers.IO) {
        val signal = getCurrentSignal()
        val entity = RoomMeasurementEntity(
            roomName = roomName,
            rssiDbm = signal.rssiDbm,
            signalLevel = signal.signalLevel,
            frequencyMhz = signal.frequencyMhz,
            speedMbps = speedMbps,
            pingMs = pingMs,
            timestamp = System.currentTimeMillis()
        )
        appDatabase.netPulseDao().insertRoomMeasurement(entity)
    }

    fun getAllMeasurements(): Flow<List<RoomMeasurementEntity>> {
        return appDatabase.netPulseDao().getAllRoomMeasurements()
    }

    suspend fun deleteMeasurement(id: Long) = withContext(Dispatchers.IO) {
        appDatabase.netPulseDao().deleteRoomMeasurement(id)
    }

    suspend fun clearAll() = withContext(Dispatchers.IO) {
        appDatabase.netPulseDao().clearAllRoomMeasurements()
    }
}
