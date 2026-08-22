package com.example.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.engine.AlertsEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class DailySummaryReceiver : BroadcastReceiver() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == DailySummaryScheduler.ACTION_DAILY_SUMMARY) {
            scope.launch {
                AlertsEngine.getInstance(context).postDailySummary()
            }
        }
        // Always re-arm the next alarm (also after boot / app update).
        DailySummaryScheduler.schedule(context)
    }
}
