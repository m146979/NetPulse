package com.example.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "netpulse_history",
    indices = [Index(value = ["timestamp"])]
)
data class NetPulseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val connectionType: String,
    val networkName: String,
    val pingMs: Double,
    val jitterMs: Double,
    val downloadMbps: Double,
    val uploadMbps: Double,
    val qualityLevel: String,
    val signalLevel: Int,
    val isMetered: Boolean,
    val packetLossPercent: Double = 0.0,
    val ipAddress: String = ""
)

data class NetPulseStats(
    val avgPing: Double,
    val minPing: Double,
    val maxPing: Double,
    val avgDownload: Double,
    val maxDownload: Double,
    val avgUpload: Double,
    val maxUpload: Double,
    val avgJitter: Double,
    val sampleCount: Int
)
