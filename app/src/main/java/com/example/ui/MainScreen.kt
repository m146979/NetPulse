package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DataUsage
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.DataUsage
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.components.NotificationPermissionCard
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DataUsageScreen
import com.example.ui.screens.NetworkToolsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.BorderGlass
import com.example.ui.theme.CyanBright
import com.example.ui.theme.CyanNeon
import com.example.util.NumberFormatterHelper

enum class MainNavigationTab(
    @StringRes val titleRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    DASHBOARD(R.string.nav_dashboard, Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    ANALYTICS(R.string.nav_analytics, Icons.Filled.Timeline, Icons.Outlined.Timeline),
    TOOLS(R.string.nav_tools, Icons.Filled.Build, Icons.Outlined.Build),
    DATA(R.string.nav_data, Icons.Filled.DataUsage, Icons.Outlined.DataUsage),
    SETTINGS(R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    viewModel: NetPulseViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableStateOf(MainNavigationTab.DASHBOARD) }

    val networkStatus by viewModel.networkStatus.collectAsStateWithLifecycle()
    val latestMetrics by viewModel.latestMetrics.collectAsStateWithLifecycle()
    val isTesting by viewModel.isTesting.collectAsStateWithLifecycle()
    val testProgress by viewModel.testProgress.collectAsStateWithLifecycle()
    val historyRecords by viewModel.historyRecords.collectAsStateWithLifecycle()
    val statsSummary by viewModel.statsSummary.collectAsStateWithLifecycle()
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
    val selectedTimeRange by viewModel.selectedTimeRange.collectAsStateWithLifecycle()
    val selectedChartType by viewModel.selectedChartType.collectAsStateWithLifecycle()
    val publicIp by viewModel.publicIp.collectAsStateWithLifecycle()

    // Tools state
    val speedTestState by viewModel.speedTestState.collectAsStateWithLifecycle()
    val lanDevices by viewModel.lanDevices.collectAsStateWithLifecycle()
    val isLanScanning by viewModel.isLanScanning.collectAsStateWithLifecycle()
    val lanScanProgress by viewModel.lanScanProgress.collectAsStateWithLifecycle()
    val dnsProviders by viewModel.dnsProviders.collectAsStateWithLifecycle()
    val isDnsBenchmarking by viewModel.isDnsBenchmarking.collectAsStateWithLifecycle()
    val dnsBenchmarkProgress by viewModel.dnsBenchmarkProgress.collectAsStateWithLifecycle()
    val currentWifiSignal by viewModel.currentWifiSignal.collectAsStateWithLifecycle()
    val roomMeasurements by viewModel.roomMeasurements.collectAsStateWithLifecycle()

    // Analytics state
    val bestHours by viewModel.bestHours.collectAsStateWithLifecycle()
    val networkComparison by viewModel.networkComparison.collectAsStateWithLifecycle()
    val downtimeSummary by viewModel.downtimeSummary.collectAsStateWithLifecycle()
    val customPingTargets by viewModel.customPingTargets.collectAsStateWithLifecycle()
    val disconnectionEvents by viewModel.disconnectionEvents.collectAsStateWithLifecycle()

    // Data Usage state
    val dataCapStatus by viewModel.dataCapStatus.collectAsStateWithLifecycle()
    val appDataList by viewModel.appDataUsageList.collectAsStateWithLifecycle()
    val hasUsagePermission = viewModel.hasUsageStatsPermission()
    val hasOverlayPermission = viewModel.hasOverlayPermission(context)

    var hasNotificationPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else true
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasNotificationPermission = isGranted
        if (isGranted && appSettings.backgroundMonitoringEnabled) {
            viewModel.updateBackgroundMonitoring(true)
        }
    }

    // Location permission is required on Android 8.1+ to read the Wi-Fi SSID/RSSI.
    var hasLocationPermission by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.M ||
                (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED)
        )
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        hasLocationPermission = grants.values.any { it }
        if (hasLocationPermission) viewModel.refreshNetworkState()
    }

    LaunchedEffect(networkStatus.connectionType, networkStatus.networkName, hasLocationPermission) {
        val ssidUnavailable = networkStatus.connectionType == com.example.model.ConnectionType.WIFI &&
            (networkStatus.networkName == "Wi-Fi Network" || networkStatus.networkName.isBlank())
        if (ssidUnavailable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !hasLocationPermission) {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.ACCESS_FINE_LOCATION
                )
            )
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(CyanNeon, CyanBright))),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black)
                            )
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        Column {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    letterSpacing = 0.5.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            val statusSubtitle = if (networkStatus.isConnected) {
                                val typeStr = when (networkStatus.connectionType) {
                                    com.example.model.ConnectionType.WIFI -> stringResource(R.string.conn_wifi)
                                    com.example.model.ConnectionType.CELLULAR -> stringResource(R.string.conn_cellular)
                                    com.example.model.ConnectionType.ETHERNET -> stringResource(R.string.conn_ethernet)
                                    else -> stringResource(R.string.conn_unknown)
                                }
                                "• $typeStr"
                            } else {
                                stringResource(R.string.conn_offline)
                            }
                            Text(
                                text = statusSubtitle,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                color = if (networkStatus.isConnected) latestMetrics.qualityLevel.toComposeColor() else MaterialTheme.colorScheme.error
                            )
                        }
                    }
                },
                actions = {
                    Box(
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                            .border(1.dp, BorderGlass.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        val pingText = if (networkStatus.isConnected) {
                            NumberFormatterHelper.formatPing(latestMetrics.pingMs, appSettings.usePersianDigits, "ms")
                        } else {
                            stringResource(R.string.quality_offline)
                        }
                        Text(
                            text = pingText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = if (networkStatus.isConnected) latestMetrics.qualityLevel.toComposeColor() else MaterialTheme.colorScheme.error
                            )
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        },
        bottomBar = {
            NavigationBar(
                modifier = Modifier
                    .testTag("bottom_navigation_bar")
                    .windowInsetsPadding(WindowInsets.navigationBars),
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp
            ) {
                MainNavigationTab.entries.forEach { tab ->
                    val isSelected = selectedTab == tab
                    val label = stringResource(tab.titleRes)
                    NavigationBarItem(
                        selected = isSelected,
                        onClick = { selectedTab = tab },
                        icon = {
                            Icon(
                                imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = label,
                                modifier = Modifier.size(24.dp)
                            )
                        },
                        label = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color.Black,
                            selectedTextColor = CyanNeon,
                            indicatorColor = CyanNeon,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        modifier = Modifier.testTag("tab_${tab.name.lowercase()}")
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                MainNavigationTab.DASHBOARD -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        if (!hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            NotificationPermissionCard(
                                onRequestPermission = {
                                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                },
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }

                        DashboardScreen(
                            status = networkStatus,
                            metrics = latestMetrics,
                            isTesting = isTesting,
                            testProgress = testProgress,
                            publicIp = publicIp,
                            settings = appSettings,
                            customPingTargets = customPingTargets,
                            hasOverlayPermission = hasOverlayPermission,
                            onRunTest = { viewModel.triggerSpeedTest() },
                            onRefreshPublicIp = { viewModel.fetchPublicIp() },
                            onSetActivePingTarget = { viewModel.setActivePingTarget(it) },
                            onAddPingTarget = { name, host, category -> viewModel.addCustomPingTarget(name, host, category) },
                            onToggleGamingOverlay = { viewModel.toggleGamingOverlay(context, it) }
                        )
                    }
                }

                MainNavigationTab.ANALYTICS -> {
                    AnalyticsScreen(
                        records = historyRecords,
                        stats = statsSummary,
                        selectedTimeRange = selectedTimeRange,
                        selectedChartType = selectedChartType,
                        bestHours = bestHours,
                        networkComparison = networkComparison,
                        downtimeSummary = downtimeSummary,
                        disconnectionEvents = disconnectionEvents,
                        settings = appSettings,
                        onSelectTimeRange = { viewModel.setTimeRange(it) },
                        onSelectChartType = { viewModel.setChartType(it) },
                        onExportReport = { viewModel.exportTelemetryCsv(it) },
                        onClearHistory = { viewModel.clearAllHistory() }
                    )
                }

                MainNavigationTab.TOOLS -> {
                    NetworkToolsScreen(
                        speedTestState = speedTestState,
                        lanDevices = lanDevices,
                        isLanScanning = isLanScanning,
                        lanScanProgress = lanScanProgress,
                        dnsProviders = dnsProviders,
                        isDnsBenchmarking = isDnsBenchmarking,
                        dnsBenchmarkProgress = dnsBenchmarkProgress,
                        currentWifiSignal = currentWifiSignal,
                        roomMeasurements = roomMeasurements,
                        settings = appSettings,
                        onStartSpeedTest = { viewModel.startManualSpeedTestGauge() },
                        onStartLanScan = { viewModel.startLanScan() },
                        onStartDnsBenchmark = { viewModel.startDnsBenchmark() },
                        onRefreshWifiSignal = { viewModel.refreshWifiSignal() },
                        onSaveRoomSurvey = { viewModel.saveRoomSurveyPoint(it) },
                        onDeleteRoomSurvey = { viewModel.deleteRoomSurveyPoint(it) }
                    )
                }

                MainNavigationTab.DATA -> {
                    DataUsageScreen(
                        dataCapStatus = dataCapStatus,
                        appDataList = appDataList,
                        hasUsagePermission = hasUsagePermission,
                        settings = appSettings,
                        onUpdateDataCap = { cap, day, alerts -> viewModel.updateDataCap(cap, day, alerts) },
                        onRefresh = { viewModel.loadDataUsageInfo() }
                    )
                }

                MainNavigationTab.SETTINGS -> {
                    SettingsScreen(
                        settings = appSettings,
                        onUpdateLanguage = { viewModel.updateLanguage(context, it) },
                        onUpdatePersianDigits = { viewModel.updatePersianDigits(it) },
                        onUpdateCalendarType = { viewModel.updateCalendarType(it) },
                        onUpdateSamplingInterval = { viewModel.updateSamplingInterval(it) },
                        onUpdateBackgroundMonitoring = { viewModel.updateBackgroundMonitoring(it) },
                        onUpdateAutoStartOnBoot = { viewModel.updateAutoStartOnBoot(it) },
                        onUpdateNotificationDetailed = { viewModel.updateNotificationDetailed(it) },
                        onUpdateLowPowerAdaptive = { viewModel.updateLowPowerAdaptive(it) },
                        onUpdateDataRetention = { viewModel.updateDataRetention(it) },
                        onUpdateThemeMode = { viewModel.updateThemeMode(it) },
                        onUpdateAlertThresholds = { latency, loss, disconnect, summary ->
                            viewModel.updateAlertThresholds(latency, loss, disconnect, summary)
                        },
                        onClearAllHistory = { viewModel.clearAllHistory() }
                    )
                }
            }
        }
    }
}
