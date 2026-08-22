package com.example.data.repository

import android.content.Context
import com.example.analytics.ReportExporter
import com.example.analytics.ReportsManager
import com.example.data.db.AlertRuleEntity
import com.example.data.db.AppDatabase
import com.example.data.db.CustomPingTargetEntity
import com.example.data.db.DisconnectionEventEntity
import com.example.data.db.NetPulseDao
import com.example.data.db.NetPulseEntity
import com.example.data.db.NetPulseStats
import com.example.data.db.RoomMeasurementEntity
import com.example.data.preferences.AppSettings
import com.example.engine.AlertsEngine
import com.example.model.DnsLookupResult
import com.example.model.NetworkStatus
import com.example.model.PingResult
import com.example.model.QualityLevel
import com.example.model.QualityMetrics
import com.example.network.NetworkDiagnostics
import com.example.network.NetworkStateMonitor
import com.example.network.QualitySampler
import com.example.tools.DataUsageManager
import com.example.tools.DnsBenchmark
import com.example.tools.LanScanner
import com.example.tools.SpeedTestEngine
import com.example.tools.WifiHeatmapManager
import com.example.widget.WidgetUpdateHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class NetPulseRepository private constructor(private val context: Context) {

    private val db = AppDatabase.getInstance(context)
    val dao: NetPulseDao = db.netPulseDao()
    val appSettings: AppSettings = AppSettings.getInstance(context)
    val networkMonitor: NetworkStateMonitor = NetworkStateMonitor.getInstance(context)
    private val qualitySampler = QualitySampler()
    private val diagnostics = NetworkDiagnostics()

    // Engines & Tools
    val alertsEngine = AlertsEngine.getInstance(context)
    val speedTestEngine = SpeedTestEngine()
    val lanScanner = LanScanner()
    val dnsBenchmark = DnsBenchmark()
    val dataUsageManager = DataUsageManager(context)
    val wifiHeatmapManager = WifiHeatmapManager(context)
    val reportsManager = ReportsManager(db)
    val reportExporter = ReportExporter(context)

    private val repositoryScope = CoroutineScope(Dispatchers.IO + Job())

    private val _latestMetrics = MutableStateFlow(QualityMetrics())
    val latestMetrics: StateFlow<QualityMetrics> = _latestMetrics.asStateFlow()

    private val _isTesting = MutableStateFlow(false)
    val isTesting: StateFlow<Boolean> = _isTesting.asStateFlow()

    private val _testProgress = MutableStateFlow(0f)
    val testProgress: StateFlow<Float> = _testProgress.asStateFlow()

    private var samplingJob: Job? = null

    // Last real speed measurement (from the occasional speed sample or a full test).
    // Kept separately so the dashboard shows the last known true speed while the
    // periodic sampler remains ping-only (near-zero data usage).
    private val _lastSpeed = MutableStateFlow(Pair(0.0, 0.0))

    init {
        networkMonitor.startMonitoring()
        startPeriodicSampling()
        cleanupOldDataAsync()
        seedDefaultPingTargetsIfEmpty()
    }

    fun startPeriodicSampling() {
        samplingJob?.cancel()
        samplingJob = repositoryScope.launch {
            // Speed is measured every 30 iterations (≈30 min at default 60s,
            // ≈90 min with low-power adaptive), i.e. ~96 small transfers/day.
            val speedEveryIterations = 30
            var speedTicks = speedEveryIterations // first cycle samples speed immediately
            while (isActive) {
                val settings = appSettings.settingsFlow.value
                val status = networkMonitor.networkStatus.value

                if (!settings.backgroundMonitoringEnabled) {
                    // Background monitoring is off: only resample every 5 minutes so the
                    // dashboard still shows fresh data while the app is open.
                    delay(5 * 60 * 1000L)
                    continue
                }

                if (status.isConnected && !isTesting.value) {
                    try {
                        val metrics = qualitySampler.sampleQuality(
                            isQuickProbe = true,
                            customHost = settings.activePingTargetHost
                        )

                        // Occasionally measure a real (64 KB) speed and remember it.
                        if (metrics.qualityLevel != QualityLevel.OFFLINE) {
                            speedTicks++
                            if (speedTicks >= speedEveryIterations) {
                                speedTicks = 0
                                val speed = qualitySampler.sampleSpeedQuick()
                                if (speed.first > 0) {
                                    _lastSpeed.value = speed
                                }
                            }
                        }

                        val lastSpeed = _lastSpeed.value
                        val displayed = if (lastSpeed.first > 0) {
                            metrics.copy(
                                downloadMbps = lastSpeed.first,
                                uploadMbps = lastSpeed.second,
                                qualityLevel = qualitySampler.calculateQuality(
                                    metrics.pingMs,
                                    metrics.jitterMs,
                                    lastSpeed.first,
                                    metrics.packetLossPercent
                                )
                            )
                        } else metrics

                        _latestMetrics.value = displayed
                        recordMetric(displayed, status)

                        // Trigger Alerts check & Widget updates
                        alertsEngine.onNetworkSample(status, displayed, repositoryScope)
                        WidgetUpdateHelper.updateAllWidgets(context, repositoryScope)
                    } catch (e: Exception) {
                        // Ignore sampling failure
                    }
                } else if (!status.isConnected) {
                    val offlineMetrics = QualityMetrics(
                        pingMs = 0.0,
                        jitterMs = 0.0,
                        downloadMbps = 0.0,
                        uploadMbps = 0.0,
                        packetLossPercent = 100.0,
                        qualityLevel = QualityLevel.OFFLINE,
                        timestamp = System.currentTimeMillis()
                    )
                    _latestMetrics.value = offlineMetrics
                    alertsEngine.onNetworkSample(status, offlineMetrics, repositoryScope)
                    WidgetUpdateHelper.updateAllWidgets(context, repositoryScope)
                }

                val baseInterval = settings.samplingIntervalSeconds.coerceAtLeast(5)
                // Low-power adaptive mode triples the sampling interval to save battery/data.
                val intervalSeconds = if (settings.lowPowerAdaptive) baseInterval * 3 else baseInterval
                delay(intervalSeconds * 1000L)
            }
        }
    }

    suspend fun runFullSpeedAndLatencyTest(): QualityMetrics {
        _isTesting.value = true
        _testProgress.value = 0.1f
        try {
            val status = networkMonitor.networkStatus.value
            if (!status.isConnected) {
                val offlineMetrics = QualityMetrics(
                    pingMs = 0.0,
                    jitterMs = 0.0,
                    downloadMbps = 0.0,
                    uploadMbps = 0.0,
                    packetLossPercent = 100.0,
                    qualityLevel = QualityLevel.OFFLINE,
                    timestamp = System.currentTimeMillis()
                )
                _latestMetrics.value = offlineMetrics
                return offlineMetrics
            }

            val speedResult = speedTestEngine.runFullSpeedTest()
            // Remember the real speed so periodic ping-only samples can display it.
            if (speedResult.downloadMbps > 0) {
                _lastSpeed.value = Pair(speedResult.downloadMbps, speedResult.uploadMbps)
            }
            val metrics = QualityMetrics(
                pingMs = speedResult.pingMs,
                jitterMs = speedResult.jitterMs,
                downloadMbps = speedResult.downloadMbps,
                uploadMbps = speedResult.uploadMbps,
                packetLossPercent = speedResult.packetLossPercent,
                qualityLevel = qualitySampler.calculateQuality(
                    speedResult.pingMs,
                    speedResult.jitterMs,
                    speedResult.downloadMbps,
                    speedResult.packetLossPercent
                ),
                timestamp = System.currentTimeMillis()
            )
            _latestMetrics.value = metrics
            recordMetric(metrics, status)
            return metrics
        } finally {
            _isTesting.value = false
            _testProgress.value = 1f // Leave the progress bar at 100% on completion
        }
    }

    suspend fun recordMetric(metrics: QualityMetrics, status: NetworkStatus) {
        val entity = NetPulseEntity(
            timestamp = metrics.timestamp,
            connectionType = status.connectionType.displayName,
            networkName = status.networkName,
            pingMs = metrics.pingMs,
            jitterMs = metrics.jitterMs,
            downloadMbps = metrics.downloadMbps,
            uploadMbps = metrics.uploadMbps,
            qualityLevel = metrics.qualityLevel.name,
            signalLevel = status.signalLevel,
            isMetered = status.isMetered,
            packetLossPercent = metrics.packetLossPercent,
            ipAddress = status.ipAddress
        )
        dao.insertRecord(entity)
    }

    fun getRecordsSince(sinceTimestamp: Long): Flow<List<NetPulseEntity>> {
        return dao.getRecordsSince(sinceTimestamp)
    }

    fun getRecentRecords(limit: Int = 50): Flow<List<NetPulseEntity>> {
        return dao.getRecentRecords(limit)
    }

    fun getStatsSince(sinceTimestamp: Long): Flow<NetPulseStats?> {
        return dao.getStatsSince(sinceTimestamp)
    }

    suspend fun clearHistory() {
        dao.clearAll()
    }

    private fun cleanupOldDataAsync() {
        repositoryScope.launch {
            val retentionDays = appSettings.settingsFlow.value.dataRetentionDays
            if (retentionDays > 0) {
                val cutoff = System.currentTimeMillis() - (retentionDays * 24L * 60L * 60L * 1000L)
                dao.deleteOlderThan(cutoff)
            }
        }
    }

    // Ping Targets Management
    private fun seedDefaultPingTargetsIfEmpty() {
        repositoryScope.launch {
            // Only seed once, when the table is actually empty. Previously this method
            // inserted the same 6 targets on every app start / repository creation, which
            // caused unbounded growth of the target list.
            val existing = dao.getAllCustomPingTargets().first()
            if (existing.isNotEmpty()) return@launch

            val defaults = listOf(
                CustomPingTargetEntity(name = "Cloudflare DNS", host = "1.1.1.1", category = "DNS", isDefault = true),
                CustomPingTargetEntity(name = "Google Public DNS", host = "8.8.8.8", category = "DNS", isDefault = false),
                CustomPingTargetEntity(name = "Riot Games (EU West)", host = "104.160.141.3", category = "GAMING", isDefault = false),
                CustomPingTargetEntity(name = "Steam / Valve (EU)", host = "155.133.248.50", category = "GAMING", isDefault = false),
                CustomPingTargetEntity(name = "AWS Cloud (Frankfurt)", host = "52.94.15.24", category = "CLOUD", isDefault = false),
                CustomPingTargetEntity(name = "Discord Gateway", host = "162.159.130.233", category = "GAMING", isDefault = false)
            )
            for (target in defaults) {
                dao.insertCustomPingTarget(target)
            }
        }
    }

    fun getAllCustomPingTargets(): Flow<List<CustomPingTargetEntity>> = dao.getAllCustomPingTargets()

    suspend fun addCustomPingTarget(name: String, host: String, category: String) {
        dao.insertCustomPingTarget(
            CustomPingTargetEntity(name = name, host = host, category = category)
        )
    }

    suspend fun setActivePingTarget(target: CustomPingTargetEntity) {
        dao.clearDefaultPingTargets()
        dao.setDefaultPingTarget(target.id)
        appSettings.updateActivePingTarget(target.host, target.name)
    }

    suspend fun deleteCustomPingTarget(target: CustomPingTargetEntity) {
        dao.deleteCustomPingTarget(target)
    }

    // Disconnection Events
    fun getRecentDisconnections(limit: Int = 50): Flow<List<DisconnectionEventEntity>> =
        dao.getRecentDisconnections(limit)

    suspend fun pingCustomHost(host: String): PingResult {
        return diagnostics.pingHost(host)
    }

    suspend fun testDnsResolution(domain: String): DnsLookupResult {
        return diagnostics.testDns(domain)
    }

    suspend fun fetchPublicIp(): String? {
        return diagnostics.fetchPublicIp()
    }

    fun refreshNetworkState() {
        networkMonitor.refreshState()
    }

    companion object {
        @Volatile
        private var INSTANCE: NetPulseRepository? = null

        fun getInstance(context: Context): NetPulseRepository {
            return INSTANCE ?: synchronized(this) {
                val instance = NetPulseRepository(context.applicationContext)
                INSTANCE = instance
                instance
            }
        }
    }
}
