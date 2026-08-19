package com.example.data.preferences

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AppSettingsData(
    val appLanguage: String = "SYSTEM", // "SYSTEM", "en", "fa"
    val usePersianDigits: Boolean = false,
    val calendarType: String = "GREGORIAN", // "GREGORIAN", "JALALI"
    val samplingIntervalSeconds: Int = 15,
    val backgroundMonitoringEnabled: Boolean = true,
    val autoStartOnBoot: Boolean = true,
    val notificationDetailed: Boolean = true,
    val lowPowerAdaptive: Boolean = true,
    val dataRetentionDays: Int = 7,
    val themeMode: String = "DARK",
    val monthlyDataCapGb: Float = 50.0f,
    val billingCycleStartDay: Int = 1,
    val dataCapAlertsEnabled: Boolean = true,
    val latencyAlertThresholdMs: Int = 200,
    val packetLossAlertThresholdPercent: Int = 5,
    val disconnectAlertEnabled: Boolean = true,
    val dailySummaryAlertEnabled: Boolean = true,
    val activePingTargetHost: String = "1.1.1.1",
    val activePingTargetName: String = "Cloudflare DNS",
    val gamingOverlayEnabled: Boolean = false
)

class AppSettings(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("netpulse_settings", Context.MODE_PRIVATE)

    private val _settingsFlow = MutableStateFlow(loadSettings())
    val settingsFlow: StateFlow<AppSettingsData> = _settingsFlow.asStateFlow()

    private fun loadSettings(): AppSettingsData {
        val lang = prefs.getString(KEY_LANGUAGE, "SYSTEM") ?: "SYSTEM"
        val defaultDigits = lang == "fa"
        val defaultCal = if (lang == "fa") "JALALI" else "GREGORIAN"

        return AppSettingsData(
            appLanguage = lang,
            usePersianDigits = prefs.getBoolean(KEY_PERSIAN_DIGITS, defaultDigits),
            calendarType = prefs.getString(KEY_CALENDAR_TYPE, defaultCal) ?: defaultCal,
            samplingIntervalSeconds = prefs.getInt(KEY_INTERVAL, 15),
            backgroundMonitoringEnabled = prefs.getBoolean(KEY_BG_MONITORING, true),
            autoStartOnBoot = prefs.getBoolean(KEY_BOOT_START, true),
            notificationDetailed = prefs.getBoolean(KEY_NOTIF_DETAILED, true),
            lowPowerAdaptive = prefs.getBoolean(KEY_LOW_POWER, true),
            dataRetentionDays = prefs.getInt(KEY_RETENTION, 7),
            themeMode = prefs.getString(KEY_THEME, "DARK") ?: "DARK",
            monthlyDataCapGb = prefs.getFloat(KEY_DATA_CAP_GB, 50.0f),
            billingCycleStartDay = prefs.getInt(KEY_BILLING_DAY, 1),
            dataCapAlertsEnabled = prefs.getBoolean(KEY_DATA_CAP_ALERTS, true),
            latencyAlertThresholdMs = prefs.getInt(KEY_LATENCY_ALERT_THRESH, 200),
            packetLossAlertThresholdPercent = prefs.getInt(KEY_PACKET_LOSS_THRESH, 5),
            disconnectAlertEnabled = prefs.getBoolean(KEY_DISCONNECT_ALERT, true),
            dailySummaryAlertEnabled = prefs.getBoolean(KEY_DAILY_SUMMARY_ALERT, true),
            activePingTargetHost = prefs.getString(KEY_ACTIVE_TARGET_HOST, "1.1.1.1") ?: "1.1.1.1",
            activePingTargetName = prefs.getString(KEY_ACTIVE_TARGET_NAME, "Cloudflare DNS") ?: "Cloudflare DNS",
            gamingOverlayEnabled = prefs.getBoolean(KEY_GAMING_OVERLAY, false)
        )
    }

    fun updateLanguage(lang: String) {
        val useDigits = if (lang == "fa") true else prefs.getBoolean(KEY_PERSIAN_DIGITS, false)
        val calType = if (lang == "fa") "JALALI" else prefs.getString(KEY_CALENDAR_TYPE, "GREGORIAN") ?: "GREGORIAN"

        prefs.edit()
            .putString(KEY_LANGUAGE, lang)
            .putBoolean(KEY_PERSIAN_DIGITS, useDigits)
            .putString(KEY_CALENDAR_TYPE, calType)
            .apply()

        _settingsFlow.value = _settingsFlow.value.copy(
            appLanguage = lang,
            usePersianDigits = useDigits,
            calendarType = calType
        )
    }

    fun updatePersianDigits(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_PERSIAN_DIGITS, enabled).apply()
        _settingsFlow.value = _settingsFlow.value.copy(usePersianDigits = enabled)
    }

    fun updateCalendarType(type: String) {
        prefs.edit().putString(KEY_CALENDAR_TYPE, type).apply()
        _settingsFlow.value = _settingsFlow.value.copy(calendarType = type)
    }

    fun updateSamplingInterval(seconds: Int) {
        prefs.edit().putInt(KEY_INTERVAL, seconds).apply()
        _settingsFlow.value = _settingsFlow.value.copy(samplingIntervalSeconds = seconds)
    }

    fun updateBackgroundMonitoring(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BG_MONITORING, enabled).apply()
        _settingsFlow.value = _settingsFlow.value.copy(backgroundMonitoringEnabled = enabled)
    }

    fun updateAutoStartOnBoot(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BOOT_START, enabled).apply()
        _settingsFlow.value = _settingsFlow.value.copy(autoStartOnBoot = enabled)
    }

    fun updateNotificationDetailed(detailed: Boolean) {
        prefs.edit().putBoolean(KEY_NOTIF_DETAILED, detailed).apply()
        _settingsFlow.value = _settingsFlow.value.copy(notificationDetailed = detailed)
    }

    fun updateLowPowerAdaptive(adaptive: Boolean) {
        prefs.edit().putBoolean(KEY_LOW_POWER, adaptive).apply()
        _settingsFlow.value = _settingsFlow.value.copy(lowPowerAdaptive = adaptive)
    }

    fun updateDataRetentionDays(days: Int) {
        prefs.edit().putInt(KEY_RETENTION, days).apply()
        _settingsFlow.value = _settingsFlow.value.copy(dataRetentionDays = days)
    }

    fun updateThemeMode(theme: String) {
        prefs.edit().putString(KEY_THEME, theme).apply()
        _settingsFlow.value = _settingsFlow.value.copy(themeMode = theme)
    }

    fun updateDataCap(capGb: Float, billingDay: Int, alertsEnabled: Boolean) {
        prefs.edit()
            .putFloat(KEY_DATA_CAP_GB, capGb)
            .putInt(KEY_BILLING_DAY, billingDay)
            .putBoolean(KEY_DATA_CAP_ALERTS, alertsEnabled)
            .apply()
        _settingsFlow.value = _settingsFlow.value.copy(
            monthlyDataCapGb = capGb,
            billingCycleStartDay = billingDay,
            dataCapAlertsEnabled = alertsEnabled
        )
    }

    fun updateAlertThresholds(latencyMs: Int, packetLossPercent: Int, disconnectAlert: Boolean, dailySummary: Boolean) {
        prefs.edit()
            .putInt(KEY_LATENCY_ALERT_THRESH, latencyMs)
            .putInt(KEY_PACKET_LOSS_THRESH, packetLossPercent)
            .putBoolean(KEY_DISCONNECT_ALERT, disconnectAlert)
            .putBoolean(KEY_DAILY_SUMMARY_ALERT, dailySummary)
            .apply()
        _settingsFlow.value = _settingsFlow.value.copy(
            latencyAlertThresholdMs = latencyMs,
            packetLossAlertThresholdPercent = packetLossPercent,
            disconnectAlertEnabled = disconnectAlert,
            dailySummaryAlertEnabled = dailySummary
        )
    }

    fun updateActivePingTarget(host: String, name: String) {
        prefs.edit()
            .putString(KEY_ACTIVE_TARGET_HOST, host)
            .putString(KEY_ACTIVE_TARGET_NAME, name)
            .apply()
        _settingsFlow.value = _settingsFlow.value.copy(
            activePingTargetHost = host,
            activePingTargetName = name
        )
    }

    fun updateGamingOverlay(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_GAMING_OVERLAY, enabled).apply()
        _settingsFlow.value = _settingsFlow.value.copy(gamingOverlayEnabled = enabled)
    }

    companion object {
        private const val KEY_LANGUAGE = "key_app_language"
        private const val KEY_PERSIAN_DIGITS = "key_persian_digits"
        private const val KEY_CALENDAR_TYPE = "key_calendar_type"
        private const val KEY_INTERVAL = "key_sampling_interval"
        private const val KEY_BG_MONITORING = "key_bg_monitoring"
        private const val KEY_BOOT_START = "key_boot_start"
        private const val KEY_NOTIF_DETAILED = "key_notif_detailed"
        private const val KEY_LOW_POWER = "key_low_power"
        private const val KEY_RETENTION = "key_retention_days"
        private const val KEY_THEME = "key_theme_mode"
        private const val KEY_DATA_CAP_GB = "key_data_cap_gb"
        private const val KEY_BILLING_DAY = "key_billing_day"
        private const val KEY_DATA_CAP_ALERTS = "key_data_cap_alerts"
        private const val KEY_LATENCY_ALERT_THRESH = "key_latency_alert_thresh"
        private const val KEY_PACKET_LOSS_THRESH = "key_packet_loss_thresh"
        private const val KEY_DISCONNECT_ALERT = "key_disconnect_alert"
        private const val KEY_DAILY_SUMMARY_ALERT = "key_daily_summary_alert"
        private const val KEY_ACTIVE_TARGET_HOST = "key_active_target_host"
        private const val KEY_ACTIVE_TARGET_NAME = "key_active_target_name"
        private const val KEY_GAMING_OVERLAY = "key_gaming_overlay"

        @Volatile
        private var INSTANCE: AppSettings? = null

        fun getInstance(context: Context): AppSettings {
            return INSTANCE ?: synchronized(this) {
                val instance = AppSettings(context.applicationContext)
                INSTANCE = instance
                instance
            }
        }
    }
}
