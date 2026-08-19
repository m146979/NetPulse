package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.SignalCellular4Bar
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.example.R
import com.example.data.db.CustomPingTargetEntity
import com.example.data.preferences.AppSettingsData
import com.example.model.ConnectionType
import com.example.model.NetworkStatus
import com.example.model.QualityLevel
import com.example.model.QualityMetrics
import com.example.ui.components.MetricCard
import com.example.ui.components.PulseRadarIndicator
import com.example.ui.components.QualityBadge
import com.example.ui.theme.BorderGlass
import com.example.ui.theme.CardGlass
import com.example.ui.theme.CyanBright
import com.example.ui.theme.CyanNeon
import com.example.ui.theme.QualityExcellent
import com.example.ui.theme.QualityGood
import com.example.util.NumberFormatterHelper

@Composable
fun DashboardScreen(
    status: NetworkStatus,
    metrics: QualityMetrics,
    isTesting: Boolean,
    testProgress: Float,
    publicIp: String?,
    settings: AppSettingsData,
    customPingTargets: List<CustomPingTargetEntity>,
    hasOverlayPermission: Boolean,
    onRunTest: () -> Unit,
    onRefreshPublicIp: () -> Unit,
    onSetActivePingTarget: (CustomPingTargetEntity) -> Unit,
    onAddPingTarget: (name: String, host: String, category: String) -> Unit,
    onToggleGamingOverlay: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    var showTargetMenu by remember { mutableStateOf(false) }
    var showAddTargetDialog by remember { mutableStateOf(false) }

    val usePersianDigits = settings.usePersianDigits

    val qualityDesc = when (metrics.qualityLevel) {
        QualityLevel.EXCELLENT -> stringResource(R.string.quality_desc_excellent)
        QualityLevel.GOOD -> stringResource(R.string.quality_desc_good)
        QualityLevel.FAIR -> stringResource(R.string.quality_desc_fair)
        QualityLevel.POOR -> stringResource(R.string.quality_desc_poor)
        QualityLevel.OFFLINE -> stringResource(R.string.quality_desc_offline)
    }

    val connName = when (status.connectionType) {
        ConnectionType.WIFI -> stringResource(R.string.conn_wifi)
        ConnectionType.CELLULAR -> stringResource(R.string.conn_cellular)
        ConnectionType.ETHERNET -> stringResource(R.string.conn_ethernet)
        ConnectionType.VPN -> stringResource(R.string.conn_vpn)
        ConnectionType.OTHER -> stringResource(R.string.conn_other)
        ConnectionType.OFFLINE -> stringResource(R.string.conn_offline)
    }

    val connSubtitle = if (status.isConnected) {
        stringResource(R.string.dashboard_connected_status, connName, status.networkName)
    } else {
        stringResource(R.string.dashboard_disconnected_status)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Gaming Mode & Custom Target Bar
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = CardGlass),
            border = androidx.compose.foundation.BorderStroke(1.dp, BorderGlass)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Ping Target Selector
                Box {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF1E293B))
                            .clickable { showTargetMenu = true }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Dns,
                            contentDescription = null,
                            tint = CyanNeon,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.dashboard_target_server),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = Color(0xFF94A3B8)
                            )
                            Text(
                                text = settings.activePingTargetName.ifBlank { "Cloudflare DNS" },
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = showTargetMenu,
                        onDismissRequest = { showTargetMenu = false }
                    ) {
                        customPingTargets.forEach { target ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(target.name, fontWeight = FontWeight.Bold)
                                        Text("${target.host} • ${target.category}", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                    }
                                },
                                onClick = {
                                    onSetActivePingTarget(target)
                                    showTargetMenu = false
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(R.string.dashboard_add_target),
                                    color = CyanNeon,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            onClick = {
                                showTargetMenu = false
                                showAddTargetDialog = true
                            }
                        )
                    }
                }

                // Gaming HUD Overlay Toggle
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Gamepad,
                        contentDescription = null,
                        tint = if (settings.gamingOverlayEnabled) CyanNeon else Color(0xFF94A3B8),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.dashboard_hud_title),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (settings.gamingOverlayEnabled) CyanNeon else Color(0xFF94A3B8)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Switch(
                        checked = settings.gamingOverlayEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled && !hasOverlayPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                                val intent = Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:${context.packageName}")
                                ).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }
                                context.startActivity(intent)
                            } else {
                                onToggleGamingOverlay(enabled)
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = CyanNeon,
                            checkedTrackColor = CyanNeon.copy(alpha = 0.3f)
                        ),
                        modifier = Modifier.testTag("gaming_hud_switch")
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Hero Card with Pulse Radar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("dashboard_hero_card")
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.95f)
                        )
                    )
                )
                .border(1.dp, BorderGlass.copy(alpha = 0.35f), RoundedCornerShape(24.dp))
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = status.networkName,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = connSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    QualityBadge(qualityLevel = metrics.qualityLevel)
                }

                Spacer(modifier = Modifier.height(16.dp))

                PulseRadarIndicator(
                    isConnected = status.isConnected,
                    connectionType = status.connectionType,
                    qualityLevel = metrics.qualityLevel,
                    pingMs = metrics.pingMs
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = qualityDesc,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Test Now Button
                Button(
                    onClick = onRunTest,
                    enabled = !isTesting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("run_speed_test_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyanNeon,
                        contentColor = Color.Black,
                        disabledContainerColor = CyanNeon.copy(alpha = 0.4f),
                        disabledContentColor = Color.Black.copy(alpha = 0.6f)
                    ),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    if (isTesting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Color.Black,
                            strokeWidth = 2.5.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.dashboard_probe_measuring),
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = stringResource(R.string.dashboard_probe_button),
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.dashboard_probe_button),
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                }

                AnimatedVisibility(visible = isTesting) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                    ) {
                        LinearProgressIndicator(
                            progress = { testProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp)),
                            color = CyanNeon,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Real-Time Metric Cards Grid (2x2)
        Row(modifier = Modifier.fillMaxWidth()) {
            val pingVal = if (status.isConnected) NumberFormatterHelper.formatNumber(metrics.pingMs.toInt(), usePersianDigits) else "--"
            val jitterVal = NumberFormatterHelper.formatNumber(metrics.jitterMs.toInt(), usePersianDigits)
            MetricCard(
                title = stringResource(R.string.metric_latency_title),
                value = pingVal,
                unit = "ms",
                icon = Icons.Default.Speed,
                accentColor = metrics.qualityLevel.toComposeColor(),
                subtitle = stringResource(R.string.metric_jitter_subtitle, jitterVal),
                modifier = Modifier.weight(1f),
                testTag = "metric_ping"
            )
            Spacer(modifier = Modifier.width(12.dp))
            val dlVal = if (status.isConnected) NumberFormatterHelper.formatNumber(metrics.downloadMbps, usePersianDigits) else "--"
            MetricCard(
                title = stringResource(R.string.metric_download_title),
                value = dlVal,
                unit = "Mbps",
                icon = Icons.Default.ArrowDownward,
                accentColor = CyanBright,
                subtitle = stringResource(R.string.metric_download_subtitle, dlVal),
                modifier = Modifier.weight(1f),
                testTag = "metric_download"
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(modifier = Modifier.fillMaxWidth()) {
            val upVal = if (status.isConnected) NumberFormatterHelper.formatNumber(metrics.uploadMbps, usePersianDigits) else "--"
            MetricCard(
                title = stringResource(R.string.metric_upload_title),
                value = upVal,
                unit = "Mbps",
                icon = Icons.Default.ArrowUpward,
                accentColor = QualityGood,
                subtitle = stringResource(R.string.metric_upload_subtitle, upVal),
                modifier = Modifier.weight(1f),
                testTag = "metric_upload"
            )
            Spacer(modifier = Modifier.width(12.dp))
            val signalVal = if (status.signalStrengthDbm != null) {
                NumberFormatterHelper.formatNumber(status.signalStrengthDbm, usePersianDigits)
            } else {
                NumberFormatterHelper.formatNumber(status.signalLevel * 25, usePersianDigits)
            }
            val signalDbmStr = if (status.signalStrengthDbm != null) NumberFormatterHelper.formatNumber(status.signalStrengthDbm, usePersianDigits) else "--"
            MetricCard(
                title = stringResource(R.string.metric_signal_title),
                value = signalVal,
                unit = if (status.signalStrengthDbm != null) "dBm" else "%",
                icon = if (status.connectionType == ConnectionType.WIFI) Icons.Default.Wifi else Icons.Default.SignalCellular4Bar,
                accentColor = QualityExcellent,
                subtitle = stringResource(R.string.metric_signal_bars, status.signalLevel, signalDbmStr),
                modifier = Modifier.weight(1f),
                testTag = "metric_signal"
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Network Interface Info Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("network_details_card")
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                .border(1.dp, BorderGlass.copy(alpha = 0.15f), RoundedCornerShape(20.dp))
                .padding(16.dp)
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Router,
                            contentDescription = null,
                            tint = CyanNeon,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.dashboard_network_details_title),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    IconButton(
                        onClick = onRefreshPublicIp,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = stringResource(R.string.action_refresh),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                DetailItemRow(label = stringResource(R.string.detail_local_ip), value = status.ipAddress, icon = Icons.Default.Fingerprint)
                DetailItemRow(label = stringResource(R.string.detail_public_ip), value = publicIp ?: stringResource(R.string.detail_resolving), icon = Icons.Default.Public)
                if (status.gateway != null) {
                    DetailItemRow(label = stringResource(R.string.detail_gateway), value = status.gateway, icon = Icons.Default.Router)
                }
                if (status.dnsServers.isNotEmpty()) {
                    DetailItemRow(label = stringResource(R.string.detail_dns), value = status.dnsServers.joinToString(", "), icon = Icons.Default.Dns)
                }
                if (status.frequencyMhz != null && status.frequencyMhz > 0) {
                    val bandStr = if (status.frequencyMhz > 4900) "5 GHz (${status.frequencyMhz} MHz)" else "2.4 GHz (${status.frequencyMhz} MHz)"
                    DetailItemRow(label = stringResource(R.string.detail_wifi_freq), value = bandStr, icon = Icons.Default.Wifi)
                }
                val downBand = NumberFormatterHelper.formatNumber(status.linkDownstreamBandwidthKbps / 1000, usePersianDigits)
                val upBand = NumberFormatterHelper.formatNumber(status.linkUpstreamBandwidthKbps / 1000, usePersianDigits)
                DetailItemRow(
                    label = stringResource(R.string.detail_link_bandwidth),
                    value = "$downBand Mbps down / $upBand Mbps up",
                    icon = Icons.Default.Bolt
                )
                if (status.isVpn) {
                    DetailItemRow(label = stringResource(R.string.detail_security), value = stringResource(R.string.detail_vpn_active), icon = Icons.Default.VpnKey)
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }

    // Add Custom Ping Target Dialog
    if (showAddTargetDialog) {
        var nameInput by remember { mutableStateOf("") }
        var hostInput by remember { mutableStateOf("") }
        var categoryInput by remember { mutableStateOf("GAMING") }

        AlertDialog(
            onDismissRequest = { showAddTargetDialog = false },
            title = { Text(stringResource(R.string.dialog_add_target_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text(stringResource(R.string.dialog_add_target_name_hint)) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = CyanNeon)
                    )
                    OutlinedTextField(
                        value = hostInput,
                        onValueChange = { hostInput = it },
                        label = { Text(stringResource(R.string.dialog_add_target_host_hint)) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = CyanNeon)
                    )
                    OutlinedTextField(
                        value = categoryInput,
                        onValueChange = { categoryInput = it },
                        label = { Text(stringResource(R.string.dialog_add_target_cat_hint)) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = CyanNeon)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (nameInput.isNotBlank() && hostInput.isNotBlank()) {
                            onAddPingTarget(nameInput.trim(), hostInput.trim(), categoryInput.trim())
                            showAddTargetDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CyanNeon, contentColor = Color.Black)
                ) {
                    Text(stringResource(R.string.dashboard_add_target))
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddTargetDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun DetailItemRow(
    label: String,
    value: String,
    icon: ImageVector
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
    }
}
