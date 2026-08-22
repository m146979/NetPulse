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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.preferences.AppSettingsData
import com.example.ui.components.BatteryOptimizationDialog
import com.example.ui.theme.BorderGlass
import com.example.ui.theme.CardGlass
import com.example.ui.theme.CyanNeon
import com.example.ui.theme.OrangeFair

@Composable
fun SettingsScreen(
    settings: AppSettingsData,
    onUpdateLanguage: (String) -> Unit,
    onUpdatePersianDigits: (Boolean) -> Unit,
    onUpdateCalendarType: (String) -> Unit,
    onUpdateSamplingInterval: (Int) -> Unit,
    onUpdateBackgroundMonitoring: (Boolean) -> Unit,
    onUpdateAutoStartOnBoot: (Boolean) -> Unit,
    onUpdateNotificationDetailed: (Boolean) -> Unit,
    onUpdateLowPowerAdaptive: (Boolean) -> Unit,
    onUpdateDataRetention: (Int) -> Unit,
    onUpdateThemeMode: (String) -> Unit,
    onUpdateAlertThresholds: (latencyMs: Int, packetLoss: Int, disconnect: Boolean, summary: Boolean) -> Unit,
    onClearAllHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    var showBatteryDialog by remember { mutableStateOf(false) }
    var showClearConfirmDialog by remember { mutableStateOf(false) }

    val intervalOptions = listOf(
        Pair(5, stringResource(R.string.settings_sample_5s)),
        Pair(15, stringResource(R.string.settings_sample_15s)),
        Pair(30, stringResource(R.string.settings_sample_30s)),
        Pair(60, stringResource(R.string.settings_sample_1m)),
        Pair(300, stringResource(R.string.settings_sample_5m))
    )

    val latencyAlertOptions = listOf(
        Pair(100, "100ms"),
        Pair(150, "150ms"),
        Pair(200, "200ms"),
        Pair(300, "300ms"),
        Pair(0, stringResource(R.string.settings_alert_off))
    )

    val retentionOptions = listOf(
        Pair(1, stringResource(R.string.settings_retention_24h)),
        Pair(7, stringResource(R.string.settings_retention_7d)),
        Pair(30, stringResource(R.string.settings_retention_30d)),
        Pair(0, stringResource(R.string.settings_retention_forever))
    )

    val themeOptions = listOf(
        Pair("DARK", stringResource(R.string.settings_theme_dark)),
        Pair("AMOLED", stringResource(R.string.settings_theme_amoled)),
        Pair("LIGHT", stringResource(R.string.settings_theme_light)),
        Pair("SYSTEM", stringResource(R.string.settings_theme_system))
    )

    val languageOptions = listOf(
        Pair("SYSTEM", stringResource(R.string.settings_lang_system)),
        Pair("en", stringResource(R.string.settings_lang_en)),
        Pair("fa", stringResource(R.string.settings_lang_fa))
    )

    val calendarOptions = listOf(
        Pair("GREGORIAN", stringResource(R.string.settings_calendar_gregorian)),
        Pair("JALALI", stringResource(R.string.settings_calendar_jalali))
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header
        Column {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.settings_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Language & Regional Settings
        SettingsCard(
            title = stringResource(R.string.settings_section_language),
            icon = Icons.Default.Language
        ) {
            Text(
                text = stringResource(R.string.settings_language_label),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                languageOptions.forEach { (code, label) ->
                    val isSelected = settings.appLanguage == code
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) CyanNeon else MaterialTheme.colorScheme.surface.copy(alpha = 0.6f))
                            .border(1.dp, if (isSelected) CyanNeon else BorderGlass.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                            .clickable { onUpdateLanguage(code) }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 11.sp
                            ),
                            color = if (isSelected) Color.Black else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Persian Digits Toggle
            SettingToggleRow(
                title = stringResource(R.string.settings_persian_digits_title),
                subtitle = stringResource(R.string.settings_persian_digits_subtitle),
                checked = settings.usePersianDigits,
                onCheckedChange = onUpdatePersianDigits,
                testTag = "toggle_persian_digits"
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Calendar Selection
            Text(
                text = stringResource(R.string.settings_calendar_title),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                calendarOptions.forEach { (type, label) ->
                    val isSelected = settings.calendarType == type
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) CyanNeon else MaterialTheme.colorScheme.surface.copy(alpha = 0.6f))
                            .border(1.dp, if (isSelected) CyanNeon else BorderGlass.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                            .clickable { onUpdateCalendarType(type) }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 11.sp
                            ),
                            color = if (isSelected) Color.Black else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Smart Alert Rules Card
        SettingsCard(
            title = stringResource(R.string.settings_section_alerts),
            icon = Icons.Default.Warning
        ) {
            Text(
                text = stringResource(R.string.settings_latency_threshold_title),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                latencyAlertOptions.forEach { (ms, label) ->
                    val isSelected = settings.latencyAlertThresholdMs == ms
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) OrangeFair else MaterialTheme.colorScheme.surface.copy(alpha = 0.6f))
                            .border(1.dp, if (isSelected) OrangeFair else BorderGlass.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                            .clickable {
                                onUpdateAlertThresholds(
                                    ms,
                                    settings.packetLossAlertThresholdPercent,
                                    settings.disconnectAlertEnabled,
                                    settings.dailySummaryAlertEnabled
                                )
                            }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 10.sp
                            ),
                            color = if (isSelected) Color.Black else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            SettingToggleRow(
                title = stringResource(R.string.settings_disconnect_alert_title),
                subtitle = stringResource(R.string.settings_disconnect_alert_subtitle),
                checked = settings.disconnectAlertEnabled,
                onCheckedChange = {
                    onUpdateAlertThresholds(
                        settings.latencyAlertThresholdMs,
                        settings.packetLossAlertThresholdPercent,
                        it,
                        settings.dailySummaryAlertEnabled
                    )
                },
                testTag = "toggle_disconnect_alert"
            )

            Spacer(modifier = Modifier.height(12.dp))

            SettingToggleRow(
                title = stringResource(R.string.settings_daily_summary_title),
                subtitle = stringResource(R.string.settings_daily_summary_subtitle),
                checked = settings.dailySummaryAlertEnabled,
                onCheckedChange = {
                    onUpdateAlertThresholds(
                        settings.latencyAlertThresholdMs,
                        settings.packetLossAlertThresholdPercent,
                        settings.disconnectAlertEnabled,
                        it
                    )
                },
                testTag = "toggle_daily_summary"
            )
        }

        // Sampling Rate Card
        SettingsCard(
            title = stringResource(R.string.settings_section_sampling),
            icon = Icons.Default.Timer
        ) {
            Text(
                text = stringResource(R.string.settings_sampling_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                intervalOptions.forEach { (seconds, label) ->
                    val isSelected = settings.samplingIntervalSeconds == seconds
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) CyanNeon else MaterialTheme.colorScheme.surface.copy(alpha = 0.6f))
                            .border(1.dp, if (isSelected) CyanNeon else BorderGlass.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                            .clickable { onUpdateSamplingInterval(seconds) }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 10.sp
                            ),
                            color = if (isSelected) Color.Black else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Background Service & Notifications
        SettingsCard(
            title = stringResource(R.string.settings_section_power),
            icon = Icons.Default.NotificationsActive
        ) {
            SettingToggleRow(
                title = stringResource(R.string.settings_bg_monitoring_title),
                subtitle = stringResource(R.string.settings_bg_monitoring_subtitle),
                checked = settings.backgroundMonitoringEnabled,
                onCheckedChange = onUpdateBackgroundMonitoring,
                testTag = "toggle_bg_monitoring"
            )

            Spacer(modifier = Modifier.height(12.dp))

            SettingToggleRow(
                title = stringResource(R.string.settings_boot_start_title),
                subtitle = stringResource(R.string.settings_boot_start_subtitle),
                checked = settings.autoStartOnBoot,
                onCheckedChange = onUpdateAutoStartOnBoot,
                testTag = "toggle_boot_start"
            )

            Spacer(modifier = Modifier.height(12.dp))

            SettingToggleRow(
                title = stringResource(R.string.settings_notif_detailed_title),
                subtitle = stringResource(R.string.settings_notif_detailed_subtitle),
                checked = settings.notificationDetailed,
                onCheckedChange = onUpdateNotificationDetailed,
                testTag = "toggle_notif_detailed"
            )

            Spacer(modifier = Modifier.height(12.dp))

            SettingToggleRow(
                title = stringResource(R.string.settings_low_power_title),
                subtitle = stringResource(R.string.settings_low_power_subtitle),
                checked = settings.lowPowerAdaptive,
                onCheckedChange = onUpdateLowPowerAdaptive,
                testTag = "toggle_low_power"
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Battery Optimization Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF0F172A))
                    .border(1.dp, BorderGlass, RoundedCornerShape(12.dp))
                    .clickable { showBatteryDialog = true }
                    .padding(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.BatteryAlert, contentDescription = null, tint = CyanNeon)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.settings_battery_whitelist_title),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.settings_battery_whitelist_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // Theme Appearance
        SettingsCard(
            title = stringResource(R.string.settings_section_appearance),
            icon = Icons.Default.DarkMode
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                themeOptions.forEach { (themeCode, label) ->
                    val isSelected = settings.themeMode == themeCode
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) CyanNeon else MaterialTheme.colorScheme.surface.copy(alpha = 0.6f))
                            .border(1.dp, if (isSelected) CyanNeon else BorderGlass.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                            .clickable { onUpdateThemeMode(themeCode) }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 10.sp
                            ),
                            color = if (isSelected) Color.Black else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Local Data Retention
        SettingsCard(
            title = stringResource(R.string.settings_section_retention),
            icon = Icons.Default.Restore
        ) {
            Text(
                text = stringResource(R.string.settings_retention_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                retentionOptions.forEach { (days, label) ->
                    val isSelected = settings.dataRetentionDays == days
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) CyanNeon else MaterialTheme.colorScheme.surface.copy(alpha = 0.6f))
                            .border(1.dp, if (isSelected) CyanNeon else BorderGlass.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                            .clickable { onUpdateDataRetention(days) }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 10.sp
                            ),
                            color = if (isSelected) Color.Black else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = { showClearConfirmDialog = true },
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFEF4444).copy(alpha = 0.15f),
                    contentColor = Color(0xFFEF4444)
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("clear_history_settings_button")
            ) {
                Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.settings_clear_history_button),
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }
        }
    }

    if (showBatteryDialog) {
        BatteryOptimizationDialog(onDismiss = { showBatteryDialog = false })
    }

    if (showClearConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showClearConfirmDialog = false },
            title = { Text(stringResource(R.string.settings_clear_dialog_title), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.settings_clear_dialog_desc)) },
            confirmButton = {
                Button(
                    onClick = {
                        onClearAllHistory()
                        showClearConfirmDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444))
                ) {
                    Text(stringResource(R.string.action_clear_all), color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirmDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(CardGlass)
            .border(1.dp, BorderGlass, RoundedCornerShape(20.dp))
            .padding(16.dp)
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(icon, contentDescription = null, tint = CyanNeon, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    ),
                    color = CyanNeon
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            content()
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.Black,
                checkedTrackColor = CyanNeon,
                uncheckedTrackColor = Color(0xFF334155),
                uncheckedThumbColor = Color(0xFF94A3B8)
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}
