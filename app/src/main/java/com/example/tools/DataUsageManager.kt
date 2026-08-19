package com.example.tools

import android.app.AppOpsManager
import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.os.Build
import android.os.Process
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar

data class AppDataUsage(
    val packageName: String,
    val appName: String,
    val wifiBytes: Long,
    val mobileBytes: Long,
    val totalBytes: Long,
    val formattedTotal: String
)

data class DataCapStatus(
    val usedBytes: Long,
    val capBytes: Long,
    val percentageUsed: Float,
    val isOverCap: Boolean,
    val remainingBytes: Long,
    val cycleStartDate: Long,
    val cycleEndDate: Long,
    val formattedUsed: String,
    val formattedCap: String,
    val formattedRemaining: String
)

class DataUsageManager(private val context: Context) {

    fun hasUsageStatsPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    suspend fun getMonthlyDataCapStatus(capGb: Float, billingDay: Int): DataCapStatus = withContext(Dispatchers.IO) {
        val calendar = Calendar.getInstance()
        val currentDay = calendar.get(Calendar.DAY_OF_MONTH)

        val cycleStart = Calendar.getInstance().apply {
            if (currentDay < billingDay) {
                add(Calendar.MONTH, -1)
            }
            set(Calendar.DAY_OF_MONTH, minOf(billingDay, getActualMaximum(Calendar.DAY_OF_MONTH)))
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val cycleEnd = (cycleStart.clone() as Calendar).apply {
            add(Calendar.MONTH, 1)
        }

        var totalMobileBytes = 0L
        var totalWifiBytes = 0L

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && hasUsageStatsPermission()) {
            val networkStatsManager = context.getSystemService(Context.NETWORK_STATS_SERVICE) as? NetworkStatsManager
            if (networkStatsManager != null) {
                try {
                    val mobileBucket = networkStatsManager.querySummaryForDevice(
                        ConnectivityManager.TYPE_MOBILE,
                        null,
                        cycleStart.timeInMillis,
                        System.currentTimeMillis()
                    )
                    totalMobileBytes = mobileBucket.rxBytes + mobileBucket.txBytes
                } catch (e: Exception) {}

                try {
                    val wifiBucket = networkStatsManager.querySummaryForDevice(
                        ConnectivityManager.TYPE_WIFI,
                        null,
                        cycleStart.timeInMillis,
                        System.currentTimeMillis()
                    )
                    totalWifiBytes = wifiBucket.rxBytes + wifiBucket.txBytes
                } catch (e: Exception) {}
            }
        }

        val totalUsedBytes = totalMobileBytes
        val capBytes = (capGb * 1024L * 1024L * 1024L).toLong()
        val percentage = if (capBytes > 0) (totalUsedBytes.toFloat() / capBytes.toFloat()) * 100f else 0f
        val remaining = maxOf(0L, capBytes - totalUsedBytes)

        DataCapStatus(
            usedBytes = totalUsedBytes,
            capBytes = capBytes,
            percentageUsed = percentage.coerceIn(0f, 150f),
            isOverCap = totalUsedBytes >= capBytes,
            remainingBytes = remaining,
            cycleStartDate = cycleStart.timeInMillis,
            cycleEndDate = cycleEnd.timeInMillis,
            formattedUsed = formatBytes(totalUsedBytes),
            formattedCap = "${capGb.toInt()} GB",
            formattedRemaining = formatBytes(remaining)
        )
    }

    suspend fun getPerAppDataUsage(billingDay: Int): List<AppDataUsage> = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M || !hasUsageStatsPermission()) {
            return@withContext emptyList()
        }

        val networkStatsManager = context.getSystemService(Context.NETWORK_STATS_SERVICE) as? NetworkStatsManager
            ?: return@withContext emptyList()
        val packageManager = context.packageManager

        val calendar = Calendar.getInstance()
        val currentDay = calendar.get(Calendar.DAY_OF_MONTH)

        val cycleStart = Calendar.getInstance().apply {
            if (currentDay < billingDay) {
                add(Calendar.MONTH, -1)
            }
            set(Calendar.DAY_OF_MONTH, minOf(billingDay, getActualMaximum(Calendar.DAY_OF_MONTH)))
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val startTime = cycleStart.timeInMillis
        val endTime = System.currentTimeMillis()

        val usageMap = mutableMapOf<Int, Pair<Long, Long>>() // uid -> Pair(wifiBytes, mobileBytes)

        try {
            // Query Mobile stats per UID
            val mobileStats = networkStatsManager.querySummary(
                ConnectivityManager.TYPE_MOBILE,
                null,
                startTime,
                endTime
            )
            val bucket = NetworkStats.Bucket()
            while (mobileStats.hasNextBucket()) {
                mobileStats.getNextBucket(bucket)
                val uid = bucket.uid
                val current = usageMap.getOrDefault(uid, Pair(0L, 0L))
                usageMap[uid] = Pair(current.first, current.second + bucket.rxBytes + bucket.txBytes)
            }
            mobileStats.close()
        } catch (e: Exception) {}

        try {
            // Query Wi-Fi stats per UID
            val wifiStats = networkStatsManager.querySummary(
                ConnectivityManager.TYPE_WIFI,
                null,
                startTime,
                endTime
            )
            val bucket = NetworkStats.Bucket()
            while (wifiStats.hasNextBucket()) {
                wifiStats.getNextBucket(bucket)
                val uid = bucket.uid
                val current = usageMap.getOrDefault(uid, Pair(0L, 0L))
                usageMap[uid] = Pair(current.first + bucket.rxBytes + bucket.txBytes, current.second)
            }
            wifiStats.close()
        } catch (e: Exception) {}

        val installedApps = packageManager.getInstalledApplications(PackageManager.GET_META_DATA)
        val resultList = mutableListOf<AppDataUsage>()

        for (appInfo in installedApps) {
            val uid = appInfo.uid
            val usage = usageMap[uid] ?: continue
            val totalBytes = usage.first + usage.second
            if (totalBytes > 100_000) { // filter out negligible usage (<100KB)
                val appName = try {
                    packageManager.getApplicationLabel(appInfo).toString()
                } catch (e: Exception) {
                    appInfo.packageName
                }

                resultList.add(
                    AppDataUsage(
                        packageName = appInfo.packageName,
                        appName = appName,
                        wifiBytes = usage.first,
                        mobileBytes = usage.second,
                        totalBytes = totalBytes,
                        formattedTotal = formatBytes(totalBytes)
                    )
                )
            }
        }

        resultList.sortedByDescending { it.totalBytes }
    }

    private fun formatBytes(bytes: Long): String {
        return when {
            bytes >= 1024L * 1024L * 1024L -> "%.2f GB".format(bytes / (1024.0 * 1024.0 * 1024.0))
            bytes >= 1024L * 1024L -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
            bytes >= 1024L -> "%.0f KB".format(bytes / 1024.0)
            else -> "$bytes B"
        }
    }
}
