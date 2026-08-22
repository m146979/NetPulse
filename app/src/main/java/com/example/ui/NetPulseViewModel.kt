package com.example.ui

import android.app.Application
import android.content.Context
import android.os.Build
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.analytics.DowntimeSummary
import com.example.analytics.HourlyPerformance
import com.example.analytics.NetworkComparison
import com.example.data.db.CustomPingTargetEntity
import com.example.data.db.DisconnectionEventEntity
import com.example.data.db.NetPulseEntity
import com.example.data.db.NetPulseStats
import com.example.data.db.RoomMeasurementEntity
import com.example.data.preferences.AppSettingsData
import com.example.data.repository.NetPulseRepository
import com.example.model.DnsLookupResult
import com.example.model.NetworkStatus
import com.example.model.PingResult
import com.example.model.QualityMetrics
import com.example.receiver.DailySummaryScheduler
import com.example.service.GamingOverlayService
import com.example.service.NetPulseMonitorService
import com.example.tools.AppDataUsage
import com.example.tools.CurrentWifiSignal
import com.example.tools.DataCapStatus
import com.example.tools.DnsProvider
import com.example.tools.LanDevice
import com.example.tools.SpeedTestState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class TimeRange(val label: String, val durationMillis: Long) {
    HOUR_1("1 Hour", 60L * 60L * 1000L),
    HOURS_24("24 Hours", 24L * 60L * 60L * 1000L),
    DAYS_7("7 Days", 7L * 24L * 60L * 60L * 1000L),
    DAYS_30("30 Days", 30L * 24L * 60L * 60L * 1000L),
    ALL("All", 365L * 24L * 60L * 60L * 1000L)
}

enum class ChartType(val label: String) {
    PING("Latency (ms)"),
    SPEED("Speed (Mbps)")
}

class NetPulseViewModel(application: Application) : AndroidViewModel(application) {

    val repository = NetPulseRepository.getInstance(application)

    val networkStatus: StateFlow<NetworkStatus> = repository.networkMonitor.networkStatus
    val latestMetrics: StateFlow<QualityMetrics> = repository.latestMetrics
    val isTesting: StateFlow<Boolean> = repository.isTesting
    val testProgress: StateFlow<Float> = repository.testProgress
    val appSettings: StateFlow<AppSettingsData> = repository.appSettings.settingsFlow

    // Time & Chart Filters
    private val _selectedTimeRange = MutableStateFlow(TimeRange.HOUR_1)
    val selectedTimeRange: StateFlow<TimeRange> = _selectedTimeRange.asStateFlow()

    private val _selectedChartType = MutableStateFlow(ChartType.PING)
    val selectedChartType: StateFlow<ChartType> = _selectedChartType.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val historyRecords: StateFlow<List<NetPulseEntity>> = _selectedTimeRange.flatMapLatest { range ->
        val cutoff = System.currentTimeMillis() - range.durationMillis
        repository.getRecordsSince(cutoff)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    val statsSummary: StateFlow<NetPulseStats?> = _selectedTimeRange.flatMapLatest { range ->
        val cutoff = System.currentTimeMillis() - range.durationMillis
        repository.getStatsSince(cutoff)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null
    )

    // Diagnostics State
    private val _pingResult = MutableStateFlow<PingResult?>(null)
    val pingResult: StateFlow<PingResult?> = _pingResult.asStateFlow()

    private val _dnsResult = MutableStateFlow<DnsLookupResult?>(null)
    val dnsResult: StateFlow<DnsLookupResult?> = _dnsResult.asStateFlow()

    private val _publicIp = MutableStateFlow<String?>(null)
    val publicIp: StateFlow<String?> = _publicIp.asStateFlow()

    private val _isDiagnosing = MutableStateFlow(false)
    val isDiagnosing: StateFlow<Boolean> = _isDiagnosing.asStateFlow()

    // Speed Test Tool
    val speedTestState: StateFlow<SpeedTestState> = repository.speedTestEngine.state

    // LAN Scanner Tool
    val lanDevices: StateFlow<List<LanDevice>> = repository.lanScanner.discoveredDevices
    val isLanScanning: StateFlow<Boolean> = repository.lanScanner.isScanning
    val lanScanProgress: StateFlow<Float> = repository.lanScanner.scanProgress

    // DNS Benchmark Tool
    val dnsProviders: StateFlow<List<DnsProvider>> = repository.dnsBenchmark.dnsResults
    val isDnsBenchmarking: StateFlow<Boolean> = repository.dnsBenchmark.isBenchmarking
    val dnsBenchmarkProgress: StateFlow<Float> = repository.dnsBenchmark.benchmarkProgress

    // Wi-Fi Heatmap Survey
    private val _currentWifiSignal = MutableStateFlow(repository.wifiHeatmapManager.getCurrentSignal())
    val currentWifiSignal: StateFlow<CurrentWifiSignal> = _currentWifiSignal.asStateFlow()

    val roomMeasurements: StateFlow<List<RoomMeasurementEntity>> = repository.wifiHeatmapManager.getAllMeasurements()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Data Usage & Cap
    private val _dataCapStatus = MutableStateFlow<DataCapStatus?>(null)
    val dataCapStatus: StateFlow<DataCapStatus?> = _dataCapStatus.asStateFlow()

    private val _appDataUsageList = MutableStateFlow<List<AppDataUsage>>(emptyList())
    val appDataUsageList: StateFlow<List<AppDataUsage>> = _appDataUsageList.asStateFlow()

    // Analytics & Reports
    private val _bestHours = MutableStateFlow<List<HourlyPerformance>>(emptyList())
    val bestHours: StateFlow<List<HourlyPerformance>> = _bestHours.asStateFlow()

    private val _networkComparison = MutableStateFlow<NetworkComparison?>(null)
    val networkComparison: StateFlow<NetworkComparison?> = _networkComparison.asStateFlow()

    private val _downtimeSummary = MutableStateFlow<DowntimeSummary?>(null)
    val downtimeSummary: StateFlow<DowntimeSummary?> = _downtimeSummary.asStateFlow()

    // Custom Ping Targets & Disconnections
    val customPingTargets: StateFlow<List<CustomPingTargetEntity>> = repository.getAllCustomPingTargets()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val disconnectionEvents: StateFlow<List<DisconnectionEventEntity>> = repository.getRecentDisconnections()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        // Start foreground service if enabled
        if (appSettings.value.backgroundMonitoringEnabled) {
            try {
                NetPulseMonitorService.startService(application)
            } catch (e: Exception) {}
        }
        DailySummaryScheduler.schedule(application)
        fetchPublicIp()
        loadAnalyticsData()
        loadDataUsageInfo()
    }

    fun triggerSpeedTest() {
        viewModelScope.launch {
            repository.runFullSpeedAndLatencyTest()
            loadAnalyticsData()
        }
    }

    fun startManualSpeedTestGauge() {
        viewModelScope.launch {
            repository.speedTestEngine.runFullSpeedTest()
            loadAnalyticsData()
        }
    }

    fun startLanScan() {
        viewModelScope.launch {
            val status = networkStatus.value
            repository.lanScanner.scanLocalSubnet(status.ipAddress, status.gateway)
        }
    }

    fun startDnsBenchmark() {
        viewModelScope.launch {
            repository.dnsBenchmark.runBenchmark()
        }
    }

    fun refreshWifiSignal() {
        _currentWifiSignal.value = repository.wifiHeatmapManager.getCurrentSignal()
    }

    fun saveRoomSurveyPoint(roomName: String) {
        viewModelScope.launch {
            val metrics = latestMetrics.value
            repository.wifiHeatmapManager.saveRoomMeasurement(
                roomName = roomName,
                pingMs = metrics.pingMs,
                speedMbps = metrics.downloadMbps
            )
        }
    }

    fun deleteRoomSurveyPoint(id: Long) {
        viewModelScope.launch {
            repository.wifiHeatmapManager.deleteMeasurement(id)
        }
    }

    fun clearRoomSurveyPoints() {
        viewModelScope.launch {
            repository.wifiHeatmapManager.clearAll()
        }
    }

    fun loadDataUsageInfo() {
        viewModelScope.launch {
            val settings = appSettings.value
            val status = repository.dataUsageManager.getMonthlyDataCapStatus(
                capGb = settings.monthlyDataCapGb,
                billingDay = settings.billingCycleStartDay
            )
            _dataCapStatus.value = status
            _appDataUsageList.value = repository.dataUsageManager.getPerAppDataUsage(
                billingDay = settings.billingCycleStartDay
            )
            // Data cap alerts (80% / 95% / 100%), previously wired to nothing.
            repository.alertsEngine.checkDataCap(status, settings.dataCapAlertsEnabled)
        }
    }

    fun hasUsageStatsPermission(): Boolean {
        return repository.dataUsageManager.hasUsageStatsPermission()
    }

    fun hasOverlayPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Settings.canDrawOverlays(context)
        } else true
    }

    fun toggleGamingOverlay(context: Context, enabled: Boolean) {
        if (enabled && !hasOverlayPermission(context)) {
            // Leave the setting off until the user grants the overlay permission.
            repository.appSettings.updateGamingOverlay(false)
            return
        }
        repository.appSettings.updateGamingOverlay(enabled)
        if (enabled) {
            GamingOverlayService.start(context)
        } else {
            GamingOverlayService.stop(context)
        }
    }

    fun addCustomPingTarget(name: String, host: String, category: String) {
        viewModelScope.launch {
            repository.addCustomPingTarget(name, host, category)
        }
    }

    fun setActivePingTarget(target: CustomPingTargetEntity) {
        viewModelScope.launch {
            repository.setActivePingTarget(target)
            repository.startPeriodicSampling()
        }
    }

    fun deleteCustomPingTarget(target: CustomPingTargetEntity) {
        viewModelScope.launch {
            repository.deleteCustomPingTarget(target)
        }
    }

    fun loadAnalyticsData() {
        viewModelScope.launch {
            _bestHours.value = repository.reportsManager.getBestHoursAnalysis()
            _networkComparison.value = repository.reportsManager.getNetworkComparison()
            _downtimeSummary.value = repository.reportsManager.getDowntimeSummary()
        }
    }

    fun exportTelemetryCsv(context: Context) {
        viewModelScope.launch {
            val range = selectedTimeRange.value
            val start = System.currentTimeMillis() - range.durationMillis
            val end = System.currentTimeMillis()
            val csvFile = repository.reportExporter.generateCsvExport(start, end)
            repository.reportExporter.shareExportFile(context, csvFile, "NetPulse Telemetry CSV")
        }
    }

    fun setTimeRange(range: TimeRange) {
        _selectedTimeRange.value = range
    }

    fun setChartType(type: ChartType) {
        _selectedChartType.value = type
    }

    fun runPingDiagnostic(host: String) {
        viewModelScope.launch {
            _isDiagnosing.value = true
            _pingResult.value = repository.pingCustomHost(host)
            _isDiagnosing.value = false
        }
    }

    fun runDnsDiagnostic(domain: String) {
        viewModelScope.launch {
            _isDiagnosing.value = true
            _dnsResult.value = repository.testDnsResolution(domain)
            _isDiagnosing.value = false
        }
    }

    fun fetchPublicIp() {
        viewModelScope.launch {
            _publicIp.value = repository.fetchPublicIp()
        }
    }

    fun refreshNetworkState() {
        repository.refreshNetworkState()
    }

    fun updateSamplingInterval(seconds: Int) {
        repository.appSettings.updateSamplingInterval(seconds)
        repository.startPeriodicSampling()
    }

    fun updateBackgroundMonitoring(enabled: Boolean) {
        repository.appSettings.updateBackgroundMonitoring(enabled)
        val app = getApplication<Application>()
        if (enabled) {
            NetPulseMonitorService.startService(app)
            repository.startPeriodicSampling()
        } else {
            NetPulseMonitorService.stopService(app)
        }
    }

    fun updateAutoStartOnBoot(enabled: Boolean) {
        repository.appSettings.updateAutoStartOnBoot(enabled)
    }

    fun updateNotificationDetailed(detailed: Boolean) {
        repository.appSettings.updateNotificationDetailed(detailed)
    }

    fun updateLowPowerAdaptive(adaptive: Boolean) {
        repository.appSettings.updateLowPowerAdaptive(adaptive)
    }

    fun updateDataRetention(days: Int) {
        repository.appSettings.updateDataRetentionDays(days)
    }

    fun updateThemeMode(theme: String) {
        repository.appSettings.updateThemeMode(theme)
    }

    fun updateLanguage(context: Context, lang: String) {
        repository.appSettings.updateLanguage(lang)
        com.example.util.LocaleHelper.setAppLanguage(context, lang)
    }

    fun updatePersianDigits(enabled: Boolean) {
        repository.appSettings.updatePersianDigits(enabled)
    }

    fun updateCalendarType(type: String) {
        repository.appSettings.updateCalendarType(type)
    }

    fun updateDataCap(capGb: Float, billingDay: Int, alertsEnabled: Boolean) {
        repository.appSettings.updateDataCap(capGb, billingDay, alertsEnabled)
        loadDataUsageInfo()
    }

    fun updateAlertThresholds(latencyMs: Int, packetLossPercent: Int, disconnectAlert: Boolean, dailySummary: Boolean) {
        repository.appSettings.updateAlertThresholds(latencyMs, packetLossPercent, disconnectAlert, dailySummary)
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            repository.clearHistory()
            loadAnalyticsData()
        }
    }
}
