package com.example.ui.screens

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.analytics.DowntimeSummary
import com.example.analytics.HourlyPerformance
import com.example.analytics.NetworkComparison
import com.example.data.db.DisconnectionEventEntity
import com.example.data.db.NetPulseEntity
import com.example.data.db.NetPulseStats
import com.example.data.preferences.AppSettingsData
import com.example.ui.ChartType
import com.example.ui.TimeRange
import com.example.ui.components.InteractiveChart
import com.example.ui.theme.BorderGlass
import com.example.ui.theme.CardGlass
import com.example.ui.theme.CyanBright
import com.example.ui.theme.CyanNeon
import com.example.ui.theme.GreenExcellent
import com.example.ui.theme.OrangeFair
import com.example.ui.theme.RedPoor
import com.example.util.JalaliCalendarHelper
import com.example.util.NumberFormatterHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AnalyticsScreen(
    records: List<NetPulseEntity>,
    stats: NetPulseStats?,
    selectedTimeRange: TimeRange,
    selectedChartType: ChartType,
    bestHours: List<HourlyPerformance>,
    networkComparison: NetworkComparison?,
    downtimeSummary: DowntimeSummary?,
    disconnectionEvents: List<DisconnectionEventEntity>,
    settings: AppSettingsData,
    onSelectTimeRange: (TimeRange) -> Unit,
    onSelectChartType: (ChartType) -> Unit,
    onExportReport: (Context) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedSection by remember { mutableIntStateOf(0) }
    var showClearDialog by remember { mutableStateOf(false) }

    val isJalali = settings.calendarType == "JALALI"
    val usePersianDigits = settings.usePersianDigits

    val sections = listOf(
        stringResource(R.string.analytics_tab_charts),
        stringResource(R.string.analytics_tab_best_hours),
        stringResource(R.string.analytics_tab_comparison),
        stringResource(R.string.analytics_tab_downtime),
        stringResource(R.string.analytics_tab_raw_logs)
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // Analytics Section Tabs
        ScrollableTabRow(
            selectedTabIndex = selectedSection,
            edgePadding = 0.dp,
            containerColor = Color.Transparent,
            contentColor = CyanNeon,
            divider = {}
        ) {
            sections.forEachIndexed { index, title ->
                Tab(
                    selected = selectedSection == index,
                    onClick = { selectedSection = index },
                    text = {
                        Text(
                            text = title,
                            fontWeight = if (selectedSection == index) FontWeight.Bold else FontWeight.Normal,
                            color = if (selectedSection == index) CyanNeon else Color(0xFF94A3B8)
                        )
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        when (selectedSection) {
            0 -> TelemetryChartsSection(
                records = records,
                stats = stats,
                selectedTimeRange = selectedTimeRange,
                selectedChartType = selectedChartType,
                settings = settings,
                onSelectTimeRange = onSelectTimeRange,
                onSelectChartType = onSelectChartType,
                onExportReport = { onExportReport(context) }
            )
            1 -> BestHoursSection(bestHours = bestHours, settings = settings)
            2 -> NetworkComparisonSection(comparison = networkComparison, settings = settings)
            3 -> DowntimeSection(
                summary = downtimeSummary,
                events = disconnectionEvents,
                isJalali = isJalali,
                usePersianDigits = usePersianDigits
            )
            4 -> MeasurementLogsSection(
                records = records,
                isJalali = isJalali,
                usePersianDigits = usePersianDigits,
                onClearClick = { showClearDialog = true }
            )
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text(stringResource(R.string.analytics_clear_confirm_title)) },
            text = { Text(stringResource(R.string.analytics_clear_confirm_desc)) },
            confirmButton = {
                Button(
                    onClick = {
                        onClearHistory()
                        showClearDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(stringResource(R.string.action_clear_all))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun TelemetryChartsSection(
    records: List<NetPulseEntity>,
    stats: NetPulseStats?,
    selectedTimeRange: TimeRange,
    selectedChartType: ChartType,
    settings: AppSettingsData,
    onSelectTimeRange: (TimeRange) -> Unit,
    onSelectChartType: (ChartType) -> Unit,
    onExportReport: () -> Unit
) {
    val usePersianDigits = settings.usePersianDigits

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            // Header Row with Export Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.analytics_charts_title),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.analytics_charts_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Button(
                    onClick = onExportReport,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CyanNeon, contentColor = Color.Black)
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.analytics_export_button), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }

        item {
            // Controls: Time Range & Chart Type Selectors
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Time Range Pills
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF1E293B))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val timeRanges = listOf(
                        Pair(TimeRange.HOUR_1, stringResource(R.string.filter_1h)),
                        Pair(TimeRange.HOURS_24, stringResource(R.string.filter_24h)),
                        Pair(TimeRange.DAYS_7, stringResource(R.string.filter_7d)),
                        Pair(TimeRange.DAYS_30, stringResource(R.string.filter_30d)),
                        Pair(TimeRange.ALL, stringResource(R.string.filter_all))
                    )

                    timeRanges.forEach { (range, label) ->
                        val isSelected = selectedTimeRange == range
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSelected) CyanNeon else Color.Transparent)
                                .clickable { onSelectTimeRange(range) }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 11.sp
                                ),
                                color = if (isSelected) Color.Black else Color(0xFF94A3B8)
                            )
                        }
                    }
                }

                // Chart Type Toggle
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF1E293B))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val chartTypes = listOf(
                        Pair(ChartType.PING, stringResource(R.string.chart_type_latency)),
                        Pair(ChartType.SPEED, stringResource(R.string.chart_type_speed))
                    )

                    chartTypes.forEach { (type, label) ->
                        val isSelected = selectedChartType == type
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSelected) CyanNeon else Color.Transparent)
                                .clickable { onSelectChartType(type) }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 11.sp
                                ),
                                color = if (isSelected) Color.Black else Color(0xFF94A3B8)
                            )
                        }
                    }
                }
            }
        }

        item {
            // Interactive Chart
            InteractiveChart(
                records = records,
                isPingChart = selectedChartType == ChartType.PING,
                primaryColor = if (selectedChartType == ChartType.PING) CyanNeon else CyanBright,
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            // Statistics Summary Card
            if (stats != null && stats.sampleCount > 0) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = CardGlass),
                    border = androidx.compose.foundation.BorderStroke(1.dp, BorderGlass)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        val sampleCountStr = NumberFormatterHelper.formatNumber(stats.sampleCount, usePersianDigits)
                        Text(
                            text = stringResource(R.string.analytics_stats_title, sampleCountStr),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(modifier = Modifier.fillMaxWidth()) {
                            val avgPingVal = "${NumberFormatterHelper.formatNumber(stats.avgPing.toInt(), usePersianDigits)} ms"
                            val minPingVal = "${NumberFormatterHelper.formatNumber(stats.minPing.toInt(), usePersianDigits)} ms"
                            val maxPingVal = "${NumberFormatterHelper.formatNumber(stats.maxPing.toInt(), usePersianDigits)} ms"

                            StatBox(label = stringResource(R.string.stats_avg_ping), value = avgPingVal, modifier = Modifier.weight(1f))
                            StatBox(label = stringResource(R.string.stats_min_ping), value = minPingVal, modifier = Modifier.weight(1f))
                            StatBox(label = stringResource(R.string.stats_max_ping), value = maxPingVal, modifier = Modifier.weight(1f))
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(modifier = Modifier.fillMaxWidth()) {
                            val avgSpeedVal = "${NumberFormatterHelper.formatNumber(stats.avgDownload, usePersianDigits)} Mbps"
                            val maxSpeedVal = "${NumberFormatterHelper.formatNumber(stats.maxDownload, usePersianDigits)} Mbps"
                            val avgJitterVal = "${NumberFormatterHelper.formatNumber(stats.avgJitter.toInt(), usePersianDigits)} ms"

                            StatBox(label = stringResource(R.string.stats_avg_speed), value = avgSpeedVal, modifier = Modifier.weight(1f))
                            StatBox(label = stringResource(R.string.stats_max_speed), value = maxSpeedVal, modifier = Modifier.weight(1f))
                            StatBox(label = stringResource(R.string.stats_avg_jitter), value = avgJitterVal, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BestHoursSection(
    bestHours: List<HourlyPerformance>,
    settings: AppSettingsData
) {
    val usePersianDigits = settings.usePersianDigits
    val bestHour = bestHours.maxByOrNull { it.avgDownloadMbps }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (bestHour != null && bestHour.sampleCount > 0) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = CyanNeon.copy(alpha = 0.12f)),
                    border = androidx.compose.foundation.BorderStroke(1.dp, CyanNeon.copy(alpha = 0.3f))
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Lightbulb, contentDescription = null, tint = CyanNeon, modifier = Modifier.size(28.dp))
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            val hourStr = NumberFormatterHelper.formatTextWithDigits(bestHour.hourLabel, usePersianDigits)
                            val speedStr = NumberFormatterHelper.formatNumber(bestHour.avgDownloadMbps, usePersianDigits)
                            val pingStr = NumberFormatterHelper.formatNumber(bestHour.avgPingMs.toInt(), usePersianDigits)

                            Text(
                                text = stringResource(R.string.analytics_best_window_title, hourStr),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = CyanNeon
                            )
                            Text(
                                text = stringResource(R.string.analytics_best_window_desc, speedStr, pingStr),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = stringResource(R.string.analytics_best_hours_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        items(bestHours) { hour ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
                border = androidx.compose.foundation.BorderStroke(1.dp, BorderGlass.copy(alpha = 0.2f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = NumberFormatterHelper.formatTextWithDigits(hour.hourLabel, usePersianDigits),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            modifier = Modifier.width(70.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        val sampleStr = NumberFormatterHelper.formatNumber(hour.sampleCount, usePersianDigits)
                        Text(
                            text = stringResource(R.string.analytics_samples_count, sampleStr),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF94A3B8)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(stringResource(R.string.metric_latency_title), style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
                            val pingDisplay = if (hour.avgPingMs > 0) "${NumberFormatterHelper.formatNumber(hour.avgPingMs.toInt(), usePersianDigits)} ms" else "--"
                            Text(
                                text = pingDisplay,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (hour.avgPingMs < 50) GreenExcellent else OrangeFair
                            )
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(stringResource(R.string.metric_download_title), style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
                            val speedDisplay = if (hour.avgDownloadMbps > 0) "${NumberFormatterHelper.formatNumber(hour.avgDownloadMbps, usePersianDigits)} Mbps" else "--"
                            Text(
                                text = speedDisplay,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = CyanBright
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NetworkComparisonSection(
    comparison: NetworkComparison?,
    settings: AppSettingsData
) {
    val usePersianDigits = settings.usePersianDigits

    if (comparison == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.analytics_collecting_comparison), color = Color(0xFF94A3B8))
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = CyanNeon.copy(alpha = 0.12f)),
                border = androidx.compose.foundation.BorderStroke(1.dp, CyanNeon.copy(alpha = 0.3f))
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.CompareArrows, contentDescription = null, tint = CyanNeon, modifier = Modifier.size(28.dp))
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.analytics_perf_recommendation),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = CyanNeon
                        )
                        Text(
                            text = comparison.recommendation,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Wi-Fi Card
                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = CardGlass),
                    border = androidx.compose.foundation.BorderStroke(1.dp, BorderGlass)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Wifi, contentDescription = null, tint = CyanNeon)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.conn_wifi), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(stringResource(R.string.stats_avg_ping), style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
                        val wifiPing = comparison.wifiStats?.avgPing?.toInt() ?: 0
                        val wifiPingText = if (wifiPing > 0) "${NumberFormatterHelper.formatNumber(wifiPing, usePersianDigits)} ms" else "--"
                        Text(wifiPingText, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = GreenExcellent)

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(stringResource(R.string.stats_avg_speed), style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
                        val wifiSpeed = comparison.wifiStats?.avgDownload ?: 0.0
                        Text("${NumberFormatterHelper.formatNumber(wifiSpeed, usePersianDigits)} Mbps", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = CyanBright)

                        Spacer(modifier = Modifier.height(6.dp))
                        val sampleCount = comparison.wifiStats?.sampleCount ?: 0
                        val sampleStr = NumberFormatterHelper.formatNumber(sampleCount, usePersianDigits)
                        Text(stringResource(R.string.analytics_samples_count, sampleStr), style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
                    }
                }

                // Cellular Card
                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = CardGlass),
                    border = androidx.compose.foundation.BorderStroke(1.dp, BorderGlass)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Smartphone, contentDescription = null, tint = OrangeFair)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.conn_cellular), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(stringResource(R.string.stats_avg_ping), style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
                        val mobilePing = comparison.mobileStats?.avgPing?.toInt() ?: 0
                        val mobilePingText = if (mobilePing > 0) "${NumberFormatterHelper.formatNumber(mobilePing, usePersianDigits)} ms" else "--"
                        Text(mobilePingText, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = OrangeFair)

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(stringResource(R.string.stats_avg_speed), style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
                        val mobileSpeed = comparison.mobileStats?.avgDownload ?: 0.0
                        Text("${NumberFormatterHelper.formatNumber(mobileSpeed, usePersianDigits)} Mbps", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = CyanBright)

                        Spacer(modifier = Modifier.height(6.dp))
                        val sampleCount = comparison.mobileStats?.sampleCount ?: 0
                        val sampleStr = NumberFormatterHelper.formatNumber(sampleCount, usePersianDigits)
                        Text(stringResource(R.string.analytics_samples_count, sampleStr), style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
                    }
                }
            }
        }
    }
}

@Composable
private fun DowntimeSection(
    summary: DowntimeSummary?,
    events: List<DisconnectionEventEntity>,
    isJalali: Boolean,
    usePersianDigits: Boolean
) {
    val gregorianFormat = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (summary != null) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = CardGlass),
                    border = androidx.compose.foundation.BorderStroke(1.dp, BorderGlass)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = stringResource(R.string.analytics_stability_today),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(stringResource(R.string.analytics_drops_today), style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
                                val dropCountText = NumberFormatterHelper.formatNumber(summary.dropCountToday, usePersianDigits)
                                Text(dropCountText, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = if (summary.dropCountToday == 0) GreenExcellent else OrangeFair)
                            }
                            Column {
                                Text(stringResource(R.string.analytics_total_downtime), style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
                                val downtimeFormatted = NumberFormatterHelper.formatTextWithDigits(summary.totalDowntimeMinutesFormatted, usePersianDigits)
                                Text(downtimeFormatted, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = Color.White)
                            }
                        }
                    }
                }
            }
        }

        item {
            val eventCountStr = NumberFormatterHelper.formatNumber(events.size, usePersianDigits)
            Text(
                text = stringResource(R.string.analytics_disconnect_log_title, eventCountStr),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (events.isEmpty()) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.analytics_no_drops), color = GreenExcellent)
                }
            }
        } else {
            items(events) { event ->
                val dateStr = if (isJalali) {
                    JalaliCalendarHelper.formatJalaliTimestamp(event.disconnectedAt, usePersianDigits)
                } else {
                    gregorianFormat.format(Date(event.disconnectedAt))
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
                    border = androidx.compose.foundation.BorderStroke(1.dp, BorderGlass.copy(alpha = 0.2f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.analytics_dropped_on, event.previousNetworkType, event.networkName),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = RedPoor
                            )
                            Text(
                                text = dateStr,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                color = Color(0xFF94A3B8)
                            )
                        }

                        val durationStr = NumberFormatterHelper.formatNumber(event.durationSeconds, usePersianDigits)
                        Text(
                            text = stringResource(R.string.analytics_seconds_down, durationStr),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = OrangeFair
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MeasurementLogsSection(
    records: List<NetPulseEntity>,
    isJalali: Boolean,
    usePersianDigits: Boolean,
    onClearClick: () -> Unit
) {
    val gregorianFormat = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val recordCountStr = NumberFormatterHelper.formatNumber(records.size, usePersianDigits)
                Text(
                    text = stringResource(R.string.analytics_raw_log_title, recordCountStr),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )

                IconButton(onClick = onClearClick) {
                    Icon(
                        Icons.Default.DeleteSweep,
                        contentDescription = stringResource(R.string.action_clear_all),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        items(records.take(50)) { record ->
            val dateStr = if (isJalali) {
                JalaliCalendarHelper.formatJalaliTimestamp(record.timestamp, usePersianDigits)
            } else {
                gregorianFormat.format(Date(record.timestamp))
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF1E293B))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${record.connectionType} • ${record.networkName}",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    Text(
                        text = dateStr,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF94A3B8)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    val pingStr = "${NumberFormatterHelper.formatNumber(record.pingMs.toInt(), usePersianDigits)} ms"
                    val speedStr = "${NumberFormatterHelper.formatNumber(record.downloadMbps, usePersianDigits)} Mbps"

                    Text(
                        text = pingStr,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        color = CyanNeon
                    )
                    Text(
                        text = speedStr,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        color = CyanBright
                    )
                }
            }
        }
    }
}

@Composable
private fun StatBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .padding(4.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.6f))
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
            color = Color.White
        )
    }
}
