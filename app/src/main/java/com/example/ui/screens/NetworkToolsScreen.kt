package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.db.RoomMeasurementEntity
import com.example.data.preferences.AppSettingsData
import com.example.tools.CurrentWifiSignal
import com.example.tools.DnsProvider
import com.example.tools.LanDevice
import com.example.tools.SpeedTestState
import com.example.ui.components.SpeedometerGauge
import com.example.ui.theme.BorderGlass
import com.example.ui.theme.CardGlass
import com.example.ui.theme.CyanBright
import com.example.ui.theme.CyanNeon
import com.example.ui.theme.GreenExcellent
import com.example.ui.theme.OrangeFair
import com.example.ui.theme.RedPoor
import com.example.util.NumberFormatterHelper

@Composable
fun NetworkToolsScreen(
    speedTestState: SpeedTestState,
    lanDevices: List<LanDevice>,
    isLanScanning: Boolean,
    lanScanProgress: Float,
    dnsProviders: List<DnsProvider>,
    isDnsBenchmarking: Boolean,
    dnsBenchmarkProgress: Float,
    currentWifiSignal: CurrentWifiSignal,
    roomMeasurements: List<RoomMeasurementEntity>,
    settings: AppSettingsData,
    onStartSpeedTest: () -> Unit,
    onStartLanScan: () -> Unit,
    onStartDnsBenchmark: () -> Unit,
    onRefreshWifiSignal: () -> Unit,
    onSaveRoomSurvey: (String) -> Unit,
    onDeleteRoomSurvey: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedToolTabIndex by remember { mutableIntStateOf(0) }
    val toolTabs = listOf(
        stringResource(R.string.tools_tab_speedtest),
        stringResource(R.string.tools_tab_lan),
        stringResource(R.string.tools_tab_wifi_survey),
        stringResource(R.string.tools_tab_dns)
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        ScrollableTabRow(
            selectedTabIndex = selectedToolTabIndex,
            containerColor = Color.Transparent,
            contentColor = CyanNeon,
            edgePadding = 0.dp,
            divider = {}
        ) {
            toolTabs.forEachIndexed { index, title ->
                val isSelected = selectedToolTabIndex == index
                Tab(
                    selected = isSelected,
                    onClick = { selectedToolTabIndex = index },
                    text = {
                        Text(
                            text = title,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) CyanNeon else Color(0xFF94A3B8)
                        )
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        when (selectedToolTabIndex) {
            0 -> {
                SpeedometerGauge(
                    state = speedTestState,
                    settings = settings,
                    onStartTest = onStartSpeedTest
                )
            }

            1 -> {
                LanScannerSection(
                    devices = lanDevices,
                    isScanning = isLanScanning,
                    progress = lanScanProgress,
                    settings = settings,
                    onScan = onStartLanScan
                )
            }

            2 -> {
                WifiSurveySection(
                    currentSignal = currentWifiSignal,
                    roomMeasurements = roomMeasurements,
                    settings = settings,
                    onRefresh = onRefreshWifiSignal,
                    onSaveRoom = onSaveRoomSurvey,
                    onDeleteRoom = onDeleteRoomSurvey
                )
            }

            3 -> {
                DnsBenchmarkSection(
                    providers = dnsProviders,
                    isBenchmarking = isDnsBenchmarking,
                    progress = dnsBenchmarkProgress,
                    settings = settings,
                    onBenchmark = onStartDnsBenchmark
                )
            }
        }
    }
}

@Composable
private fun LanScannerSection(
    devices: List<LanDevice>,
    isScanning: Boolean,
    progress: Float,
    settings: AppSettingsData,
    onScan: () -> Unit
) {
    val usePersianDigits = settings.usePersianDigits

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = CardGlass),
                border = androidx.compose.foundation.BorderStroke(1.dp, BorderGlass)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.tools_lan_title),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.tools_lan_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Button(
                            onClick = onScan,
                            enabled = !isScanning,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CyanNeon,
                                contentColor = Color.Black
                            ),
                            modifier = Modifier.testTag("start_lan_scan_button")
                        ) {
                            if (isScanning) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.Black, strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.tools_lan_scanning), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            } else {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(R.string.tools_lan_scan_button), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }

                    if (isScanning) {
                        Spacer(modifier = Modifier.height(12.dp))
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = CyanNeon,
                            trackColor = Color(0xFF334155)
                        )
                    }
                }
            }
        }

        item {
            val devCountStr = NumberFormatterHelper.formatNumber(devices.size, usePersianDigits)
            Text(
                text = stringResource(R.string.tools_lan_discovered_title, devCountStr),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp)
            )
        }

        if (devices.isEmpty() && !isScanning) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(stringResource(R.string.tools_lan_empty), color = Color(0xFF94A3B8))
                }
            }
        }

        items(devices) { device ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
                border = androidx.compose.foundation.BorderStroke(1.dp, BorderGlass.copy(alpha = 0.3f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF0F172A)),
                        contentAlignment = Alignment.Center
                    ) {
                        val icon = when {
                            device.deviceType.contains("Router", true) -> Icons.Default.Router
                            device.deviceType.contains("Mobile", true) -> Icons.Default.PhoneAndroid
                            device.deviceType.contains("TV", true) -> Icons.Default.Tv
                            else -> Icons.Default.Computer
                        }
                        Icon(icon, contentDescription = null, tint = CyanNeon, modifier = Modifier.size(22.dp))
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = device.hostname.ifBlank { device.ipAddress },
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                            if (device.isGateway) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(CyanNeon.copy(alpha = 0.2f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(stringResource(R.string.tools_lan_gateway), style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold), color = CyanNeon)
                                }
                            }
                        }
                        Text(
                            text = "${device.ipAddress} • ${device.deviceType}",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = Color(0xFF94A3B8)
                        )
                        if (device.openPorts.isNotEmpty()) {
                            Text(
                                text = "Open ports: ${device.openPorts.joinToString(", ")}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = CyanBright
                            )
                        }
                    }

                    val latencyText = if (device.latencyMs > 0) {
                        "${NumberFormatterHelper.formatNumber(device.latencyMs, usePersianDigits)} ms"
                    } else "<1 ms"

                    Text(
                        text = latencyText,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = if (device.latencyMs < 50) GreenExcellent else OrangeFair
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun WifiSurveySection(
    currentSignal: CurrentWifiSignal,
    roomMeasurements: List<RoomMeasurementEntity>,
    settings: AppSettingsData,
    onRefresh: () -> Unit,
    onSaveRoom: (String) -> Unit,
    onDeleteRoom: (Long) -> Unit
) {
    val usePersianDigits = settings.usePersianDigits
    var roomInput by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = CardGlass),
                border = androidx.compose.foundation.BorderStroke(1.dp, BorderGlass)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Wifi, contentDescription = null, tint = CyanNeon)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.tools_wifi_live_title),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(onClick = onRefresh) {
                            Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.action_refresh), tint = CyanNeon)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(stringResource(R.string.tools_wifi_rssi), style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
                            val rssiStr = "${NumberFormatterHelper.formatNumber(currentSignal.rssiDbm, usePersianDigits)} dBm"
                            Text(
                                text = rssiStr,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = if (currentSignal.rssiDbm > -65) GreenExcellent else if (currentSignal.rssiDbm > -80) OrangeFair else RedPoor
                                )
                            )
                        }
                        Column {
                            Text(stringResource(R.string.tools_wifi_link_speed), style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
                            val speedStr = "${NumberFormatterHelper.formatNumber(currentSignal.linkSpeedMbps, usePersianDigits)} Mbps"
                            Text(
                                text = speedStr,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = CyanBright
                            )
                        }
                        Column {
                            Text(stringResource(R.string.tools_wifi_band), style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
                            Text(
                                text = currentSignal.bandName,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Tag Current Room Form
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = roomInput,
                            onValueChange = { roomInput = it },
                            placeholder = { Text(stringResource(R.string.tools_wifi_room_hint)) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("room_name_input"),
                            shape = RoundedCornerShape(12.dp),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = CyanNeon,
                                unfocusedBorderColor = Color(0xFF475569)
                            )
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (roomInput.isNotBlank()) {
                                    onSaveRoom(roomInput.trim())
                                    roomInput = ""
                                }
                            },
                            enabled = roomInput.isNotBlank(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = CyanNeon, contentColor = Color.Black),
                            modifier = Modifier.testTag("tag_room_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.tools_wifi_tag_button))
                        }
                    }
                }
            }
        }

        item {
            val pointCount = NumberFormatterHelper.formatNumber(roomMeasurements.size, usePersianDigits)
            Text(
                text = stringResource(R.string.tools_wifi_survey_title, pointCount),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        items(roomMeasurements) { measurement ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
                border = androidx.compose.foundation.BorderStroke(1.dp, BorderGlass.copy(alpha = 0.3f))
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
                            text = measurement.roomName,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                        val rssiText = "${NumberFormatterHelper.formatNumber(measurement.rssiDbm, usePersianDigits)} dBm"
                        val freqText = "${NumberFormatterHelper.formatNumber(measurement.frequencyMhz, usePersianDigits)} MHz"
                        val pingText = "${NumberFormatterHelper.formatNumber(measurement.pingMs.toInt(), usePersianDigits)} ms"
                        Text(
                            text = "$rssiText • $freqText • $pingText",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = if (measurement.rssiDbm > -65) GreenExcellent else if (measurement.rssiDbm > -80) OrangeFair else RedPoor
                        )
                    }

                    IconButton(onClick = { onDeleteRoom(measurement.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.action_delete), tint = Color(0xFF94A3B8))
                    }
                }
            }
        }
    }
}

@Composable
private fun DnsBenchmarkSection(
    providers: List<DnsProvider>,
    isBenchmarking: Boolean,
    progress: Float,
    settings: AppSettingsData,
    onBenchmark: () -> Unit
) {
    val usePersianDigits = settings.usePersianDigits
    val fastestDns = providers.filter { it.avgLatencyMs in 1.0..499.0 }.minByOrNull { it.avgLatencyMs }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = CardGlass),
                border = androidx.compose.foundation.BorderStroke(1.dp, BorderGlass)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.tools_dns_title),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.tools_dns_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Button(
                            onClick = onBenchmark,
                            enabled = !isBenchmarking,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CyanNeon,
                                contentColor = Color.Black
                            ),
                            modifier = Modifier.testTag("start_dns_benchmark_button")
                        ) {
                            if (isBenchmarking) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.Black, strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.tools_dns_benchmarking), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            } else {
                                Text(stringResource(R.string.tools_dns_run_test), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }

                    if (isBenchmarking) {
                        Spacer(modifier = Modifier.height(12.dp))
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = CyanNeon,
                            trackColor = Color(0xFF334155)
                        )
                    }

                    if (fastestDns != null && !isBenchmarking) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(GreenExcellent.copy(alpha = 0.15f))
                                .border(1.dp, GreenExcellent.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                                .padding(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = GreenExcellent)
                                Spacer(modifier = Modifier.width(8.dp))
                                val pingStr = NumberFormatterHelper.formatNumber(fastestDns.avgLatencyMs.toInt(), usePersianDigits)
                                Text(
                                    text = stringResource(R.string.tools_dns_fastest_label, fastestDns.name, pingStr),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    color = GreenExcellent
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = stringResource(R.string.tools_dns_providers_title),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp)
            )
        }

        items(providers) { provider ->
            val isFastest = fastestDns?.primaryIp == provider.primaryIp && provider.avgLatencyMs in 1.0..499.0
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = if (isFastest) GreenExcellent.copy(alpha = 0.1f) else Color(0xFF1E293B)),
                border = androidx.compose.foundation.BorderStroke(1.dp, if (isFastest) GreenExcellent else BorderGlass.copy(alpha = 0.3f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF0F172A)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Dns, contentDescription = null, tint = if (isFastest) GreenExcellent else CyanNeon)
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column {
                            Text(
                                text = provider.name,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                            Text(
                                text = "${provider.primaryIp} • ${provider.features}",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = Color(0xFF94A3B8)
                            )
                        }
                    }

                    val latencyText = if (provider.avgLatencyMs in 1.0..499.0 || provider.status == "Completed") {
                        "${NumberFormatterHelper.formatNumber(provider.avgLatencyMs.toInt(), usePersianDigits)} ms"
                    } else "--"

                    Text(
                        text = latencyText,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = if (isFastest) GreenExcellent else if (provider.avgLatencyMs < 50) CyanNeon else OrangeFair
                        )
                    )
                }
            }
        }
    }
}
