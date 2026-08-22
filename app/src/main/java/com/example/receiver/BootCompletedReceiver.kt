package com.example.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.preferences.AppSettings
import com.example.service.NetPulseMonitorService

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED || intent?.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            // Re-arm the daily reliability report after boot / app update.
            DailySummaryScheduler.schedule(context)

            val settings = AppSettings.getInstance(context)
            val settingsData = settings.settingsFlow.value
            if (settingsData.autoStartOnBoot && settingsData.backgroundMonitoringEnabled) {
                NetPulseMonitorService.startService(context)
            }
        }
    }
}
